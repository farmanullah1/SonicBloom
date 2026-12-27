package com.example.ui.util

import android.util.Base64
import java.io.ByteArrayOutputStream

/**
 * Pure-Kotlin Ogg Vorbis & Opus metadata packet rewriter with spec-compliant
 * MSB-first CRC-32 (`0x04C11DB7`) recalculation, VorbisComment updates,
 * `METADATA_BLOCK_PICTURE` Base64 cover art embedding, and clean page re-sequencing.
 */
internal object OggTagWriter {

    private val VORBIS_COMMENT_PREFIX = byteArrayOf(
        0x03, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(),
        'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte()
    )
    private val OPUS_TAGS_PREFIX = "OpusTags".toByteArray(Charsets.ISO_8859_1)

    private const val MAX_SEGMENTS_PER_PAGE = 255
    private const val MAX_LACING_VALUE = 255

    private val CRC_TABLE: IntArray = IntArray(256) { index ->
        var r = index shl 24
        for (bit in 0 until 8) {
            r = if ((r and Int.MIN_VALUE) != 0) {
                (r shl 1) xor 0x04C11DB7
            } else {
                r shl 1
            }
        }
        r
    }

    fun isOggHeader(bytes: ByteArray): Boolean =
        bytes.size >= 27 &&
            bytes[0] == 'O'.code.toByte() &&
            bytes[1] == 'g'.code.toByte() &&
            bytes[2] == 'g'.code.toByte() &&
            bytes[3] == 'S'.code.toByte()

    fun rewriteOggBytes(bytes: ByteArray, payload: FileTagPayload): ByteArray {
        require(isOggHeader(bytes)) { "Not a valid Ogg stream." }
        val pages = parsePages(bytes)
        require(pages.size >= 2) { "Ogg stream has insufficient header pages." }

        val targetSerial = pages[0].serialNumber
        val commentHeaderIdx = findCommentHeaderPacketLocation(pages, targetSerial)
            ?: error("Could not locate Vorbis or Opus comment header packet.")

        val (packetPagesRange, packetPrefix, commentStartInPacket, isVorbis, packetData, trailingPackets) =
            commentHeaderIdx

        val (vendor, existingComments) = AudioTagWriter.parseVorbisCommentSlice(
            data = packetData,
            offset = commentStartInPacket
        )

        val updatedComments = AudioTagWriter.applyVorbisCommentUpdates(
            existing = existingComments,
            payload = payload,
            includeArtwork = false
        ).toMutableList()

        if (!isVorbis) {
            payload.replayGainTrackDb?.takeIf { it.isFinite() }?.let { gainDb ->
                updatedComments.removeAll { it.substringBefore('=').trim().equals("R128_TRACK_GAIN", ignoreCase = true) }
                updatedComments.add("R128_TRACK_GAIN=${replayGainDbToOpusR128Q78(gainDb)}")
            }
            payload.replayGainAlbumDb?.takeIf { it.isFinite() }?.let { gainDb ->
                updatedComments.removeAll { it.substringBefore('=').trim().equals("R128_ALBUM_GAIN", ignoreCase = true) }
                updatedComments.add("R128_ALBUM_GAIN=${replayGainDbToOpusR128Q78(gainDb)}")
            }
        }

        payload.artworkBytes?.takeIf { it.isNotEmpty() }?.let { artBytes ->
            updatedComments.removeAll { it.substringBefore('=').trim().equals("METADATA_BLOCK_PICTURE", ignoreCase = true) }
            val mime = payload.artworkMimeType?.takeIf { it.isNotBlank() } ?: "image/jpeg"
            val flacPicBlock = AudioTagWriter.encodeFlacPictureBlock(artBytes, mime)
            val encodedB64 = Base64.encodeToString(flacPicBlock, Base64.NO_WRAP)
            updatedComments.add("METADATA_BLOCK_PICTURE=$encodedB64")
        }

        val vorbisPayload = AudioTagWriter.encodeVorbisCommentBlock(vendor, updatedComments)
        val updatedCommentPacket = ByteArrayOutputStream(packetPrefix.size + vorbisPayload.size + if (isVorbis) 1 else 0).apply {
            write(packetPrefix)
            write(vorbisPayload)
            if (isVorbis) write(0x01) // framing bit required by Vorbis specification
        }.toByteArray()

        val packetsToWrite = mutableListOf(updatedCommentPacket)
        packetsToWrite.addAll(trailingPackets)

        val newHeaderPages = packPacketsIntoOggPages(
            packets = packetsToWrite,
            serialNumber = targetSerial,
            startSequence = pages[packetPagesRange.first].pageSequence,
            granulePosition = 0L
        )

        val out = ByteArrayOutputStream(bytes.size + updatedCommentPacket.size)
        for (i in 0 until packetPagesRange.first) {
            out.write(pages[i].rawPage)
        }
        newHeaderPages.forEach { out.write(it) }

        val seqShift = newHeaderPages.size - (packetPagesRange.last - packetPagesRange.first + 1)
        for (i in (packetPagesRange.last + 1) until pages.size) {
            val page = pages[i]
            if (page.serialNumber == targetSerial && seqShift != 0) {
                val patched = page.rawPage.copyOf()
                writeLeIntInPlace(patched, 18, page.pageSequence + seqShift)
                writeCrcInPlace(patched)
                out.write(patched)
            } else {
                out.write(page.rawPage)
            }
        }
        return out.toByteArray()
    }

    internal fun computeOggCrc32(page: ByteArray): Int {
        var crc = 0
        for (i in page.indices) {
            val b = if (i in 22..25) 0 else (page[i].toInt() and 0xFF)
            crc = (crc shl 8) xor CRC_TABLE[((crc ushr 24) xor b) and 0xFF]
        }
        return crc
    }

    /**
     * Converts ReplayGain dB (referenced to -18 LUFS) into RFC 7845 Opus R128 Q7.8 fixed-point
     * (referenced to -23 LUFS, scaled by 256).
     */
    internal fun replayGainDbToOpusR128Q78(replayGainDb: Float): Int {
        val r128Db = (replayGainDb - 5.0f).toDouble()
        return kotlin.math.round(r128Db * 256.0).toInt().coerceIn(-32768, 32767)
    }

    private data class OggPage(
        val rawPage: ByteArray,
        val headerType: Int,
        val granulePosition: Long,
        val serialNumber: Int,
        val pageSequence: Int,
        val segmentTable: ByteArray,
        val body: ByteArray
    )

    private data class CommentLocation(
        val pageRange: IntRange,
        val prefix: ByteArray,
        val commentOffset: Int,
        val isVorbis: Boolean,
        val fullPacket: ByteArray,
        val trailingPacketsOnLastPage: List<ByteArray>
    )

    private fun parsePages(bytes: ByteArray): List<OggPage> {
        val pages = mutableListOf<OggPage>()
        var pos = 0
        while (pos < bytes.size) {
            if (pos + 27 > bytes.size) error("Truncated Ogg page header.")
            if (bytes[pos] != 'O'.code.toByte() ||
                bytes[pos + 1] != 'g'.code.toByte() ||
                bytes[pos + 2] != 'g'.code.toByte() ||
                bytes[pos + 3] != 'S'.code.toByte()
            ) {
                error("Corrupted Ogg page sync pattern.")
            }
            val headerType = bytes[pos + 5].toInt() and 0xFF
            val granule = readLeLong(bytes, pos + 6)
            val serial = readLeInt(bytes, pos + 14)
            val sequence = readLeInt(bytes, pos + 18)
            val segCount = bytes[pos + 26].toInt() and 0xFF
            val bodyStart = pos + 27 + segCount
            if (bodyStart > bytes.size) error("Truncated Ogg segment table.")
            val segTable = bytes.copyOfRange(pos + 27, bodyStart)
            var bodyLen = 0
            for (s in segTable) bodyLen += (s.toInt() and 0xFF)
            val pageEnd = bodyStart + bodyLen
            if (pageEnd > bytes.size) error("Truncated Ogg page body.")
            pages.add(
                OggPage(
                    rawPage = bytes.copyOfRange(pos, pageEnd),
                    headerType = headerType,
                    granulePosition = granule,
                    serialNumber = serial,
                    pageSequence = sequence,
                    segmentTable = segTable,
                    body = bytes.copyOfRange(bodyStart, pageEnd)
                )
            )
            pos = pageEnd
        }
        return pages
    }

    private fun findCommentHeaderPacketLocation(
        pages: List<OggPage>,
        serial: Int
    ): CommentLocation? {
        var i = 1 // skip BOS page 0 (identification header)
        while (i < pages.size) {
            val startPage = pages[i]
            if (startPage.serialNumber != serial) {
                i++
                continue
            }
            val packetsOnPage = splitPageIntoPackets(startPage)
            val firstPacket = packetsOnPage.firstOrNull()?.first ?: run {
                i++
                continue
            }
            val isVorbis = startsWith(firstPacket, VORBIS_COMMENT_PREFIX)
            val isOpus = startsWith(firstPacket, OPUS_TAGS_PREFIX)
            if (!isVorbis && !isOpus) {
                i++
                continue
            }

            // Reassemble packet if it spans across continued pages.
            val combined = ByteArrayOutputStream()
            combined.write(firstPacket)
            var endIdx = i
            var finished = packetsOnPage.first().second
            var trailing = if (finished && packetsOnPage.size > 1) {
                packetsOnPage.drop(1).map { it.first }
            } else {
                emptyList()
            }
            while (!finished && endIdx + 1 < pages.size) {
                endIdx++
                val nextPage = pages[endIdx]
                if (nextPage.serialNumber != serial) break
                val nextPackets = splitPageIntoPackets(nextPage)
                if (nextPackets.isNotEmpty()) {
                    combined.write(nextPackets.first().first)
                    finished = nextPackets.first().second
                    if (finished && nextPackets.size > 1) {
                        trailing = nextPackets.drop(1).map { it.first }
                    }
                }
            }
            val prefix = if (isVorbis) VORBIS_COMMENT_PREFIX else OPUS_TAGS_PREFIX
            return CommentLocation(
                pageRange = i..endIdx,
                prefix = prefix,
                commentOffset = prefix.size,
                isVorbis = isVorbis,
                fullPacket = combined.toByteArray(),
                trailingPacketsOnLastPage = trailing
            )
        }
        return null
    }

    /** Returns list of (bytes, packetComplete). */
    private fun splitPageIntoPackets(page: OggPage): List<Pair<ByteArray, Boolean>> {
        val result = mutableListOf<Pair<ByteArray, Boolean>>()
        val current = ByteArrayOutputStream()
        var offset = 0
        for (seg in page.segmentTable) {
            val len = seg.toInt() and 0xFF
            if (offset + len > page.body.size) break
            current.write(page.body, offset, len)
            offset += len
            if (len < MAX_LACING_VALUE) {
                result.add(current.toByteArray() to true)
                current.reset()
            }
        }
        if (current.size() > 0) {
            result.add(current.toByteArray() to false)
        }
        return result
    }

    private fun packPacketsIntoOggPages(
        packets: List<ByteArray>,
        serialNumber: Int,
        startSequence: Int,
        granulePosition: Long
    ): List<ByteArray> {
        val pages = mutableListOf<ByteArray>()
        var seq = startSequence
        val segs = mutableListOf<Int>()
        val body = ByteArrayOutputStream()
        var pageContinuesPrevious = false

        fun flushPage() {
            if (segs.isEmpty()) return
            val pageBytes = buildOggPage(
                headerType = if (pageContinuesPrevious) 0x01 else 0x00,
                granulePosition = granulePosition,
                serialNumber = serialNumber,
                pageSequence = seq++,
                segments = segs,
                body = body.toByteArray()
            )
            pages.add(pageBytes)
            segs.clear()
            body.reset()
        }

        for (packet in packets) {
            var pos = 0
            var continuedPacket = false
            while (true) {
                val remaining = packet.size - pos
                val segLen = remaining.coerceAtMost(MAX_LACING_VALUE)
                if (segs.size >= MAX_SEGMENTS_PER_PAGE) {
                    flushPage()
                    pageContinuesPrevious = continuedPacket
                }
                if (segs.isEmpty()) {
                    pageContinuesPrevious = continuedPacket
                }
                segs.add(segLen)
                if (segLen > 0) {
                    body.write(packet, pos, segLen)
                    pos += segLen
                }
                if (segLen < MAX_LACING_VALUE) {
                    break
                } else {
                    continuedPacket = true
                }
            }
        }
        flushPage()
        return pages
    }

    private fun buildOggPage(
        headerType: Int,
        granulePosition: Long,
        serialNumber: Int,
        pageSequence: Int,
        segments: List<Int>,
        body: ByteArray
    ): ByteArray {
        val out = ByteArrayOutputStream(27 + segments.size + body.size)
        out.write('O'.code)
        out.write('g'.code)
        out.write('g'.code)
        out.write('S'.code)
        out.write(0x00) // version
        out.write(headerType and 0xFF)
        writeLeLong(out, granulePosition)
        writeLeInt(out, serialNumber)
        writeLeInt(out, pageSequence)
        writeLeInt(out, 0) // CRC placeholder
        out.write(segments.size and 0xFF)
        segments.forEach { out.write(it and 0xFF) }
        out.write(body)
        val page = out.toByteArray()
        writeCrcInPlace(page)
        return page
    }

    private fun writeCrcInPlace(page: ByteArray) {
        writeLeIntInPlace(page, 22, 0)
        val crc = computeOggCrc32(page)
        writeLeIntInPlace(page, 22, crc)
    }

    private fun startsWith(bytes: ByteArray, prefix: ByteArray): Boolean {
        if (bytes.size < prefix.size) return false
        for (i in prefix.indices) {
            if (bytes[i] != prefix[i]) return false
        }
        return true
    }

    private fun readLeInt(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    private fun readLeLong(bytes: ByteArray, offset: Int): Long {
        var result = 0L
        for (i in 0 until 8) {
            result = result or ((bytes[offset + i].toLong() and 0xFFL) shl (i * 8))
        }
        return result
    }

    private fun writeLeInt(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }

    private fun writeLeIntInPlace(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun writeLeLong(out: ByteArrayOutputStream, value: Long) {
        for (i in 0 until 8) {
            out.write(((value ushr (i * 8)) and 0xFFL).toInt())
        }
    }
}
