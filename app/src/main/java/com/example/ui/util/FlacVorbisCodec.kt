package com.example.ui.util

import java.io.ByteArrayOutputStream

/**
 * Pure FLAC metadata block rewriter and Vorbis Comment / METADATA_BLOCK_PICTURE encoder
 * extracted from [AudioTagWriter] to keep container codecs modular and testable.
 */
internal object FlacVorbisCodec {

    private const val VORBIS_DEFAULT_VENDOR = "SonicBloom"
    private const val PADDING_BYTES = 128

    fun isFlacHeader(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 'f'.code.toByte() &&
            bytes[1] == 'L'.code.toByte() &&
            bytes[2] == 'a'.code.toByte() &&
            bytes[3] == 'C'.code.toByte()

    fun rewriteFlacBytes(bytes: ByteArray, payload: FileTagPayload): ByteArray {
        require(isFlacHeader(bytes)) { "Not a valid FLAC stream." }

        val nonVorbisBlocks = mutableListOf<Pair<Int, ByteArray>>()
        var vendor = VORBIS_DEFAULT_VENDOR
        val comments = mutableListOf<String>()
        var audioStartOffset = 4
        var pos = 4

        while (pos + 4 <= bytes.size) {
            val header0 = bytes[pos].toInt() and 0xFF
            val isLast = (header0 and 0x80) != 0
            val blockType = header0 and 0x7F
            val len = ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
                ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
                (bytes[pos + 3].toInt() and 0xFF)
            val dataStart = pos + 4
            if (len < 0 || dataStart + len > bytes.size) {
                error("Corrupted FLAC metadata block header.")
            }
            val blockData = bytes.copyOfRange(dataStart, dataStart + len)
            when (blockType) {
                4 -> {
                    val (parsedVendor, parsedComments) = parseVorbisCommentSlice(blockData, 0)
                    if (parsedVendor.isNotBlank()) vendor = parsedVendor
                    comments.addAll(parsedComments)
                }
                1 -> { /* omit old PADDING blocks */ }
                6 -> {
                    if (payload.artworkBytes == null || payload.artworkBytes.isEmpty()) {
                        nonVorbisBlocks.add(blockType to blockData)
                    }
                }
                else -> nonVorbisBlocks.add(blockType to blockData)
            }
            pos = dataStart + len
            audioStartOffset = pos
            if (isLast) break
        }

        val updatedComments = applyVorbisCommentUpdates(comments, payload, includeArtwork = false)
        val vorbisPayload = encodeVorbisCommentBlock(vendor, updatedComments)

        val blocksToWrite = mutableListOf<Pair<Int, ByteArray>>()
        val streamInfoIdx = nonVorbisBlocks.indexOfFirst { it.first == 0 }
        if (streamInfoIdx >= 0) {
            blocksToWrite.add(nonVorbisBlocks[streamInfoIdx])
            blocksToWrite.add(4 to vorbisPayload)
            nonVorbisBlocks.forEachIndexed { index, pair ->
                if (index != streamInfoIdx) blocksToWrite.add(pair)
            }
        } else {
            blocksToWrite.add(4 to vorbisPayload)
            blocksToWrite.addAll(nonVorbisBlocks)
        }
        payload.artworkBytes?.takeIf { it.isNotEmpty() }?.let { artBytes ->
            val mime = payload.artworkMimeType?.takeIf { it.isNotBlank() } ?: "image/jpeg"
            blocksToWrite.add(6 to encodeFlacPictureBlock(artBytes, mime))
        }
        blocksToWrite.add(1 to ByteArray(PADDING_BYTES))

        val out = ByteArrayOutputStream(bytes.size + vorbisPayload.size + PADDING_BYTES)
        out.write('f'.code); out.write('L'.code); out.write('a'.code); out.write('C'.code)

        blocksToWrite.forEachIndexed { index, (blockType, data) ->
            val isLastBit = if (index == blocksToWrite.lastIndex) 0x80 else 0x00
            val len = data.size
            out.write((blockType and 0x7F) or isLastBit)
            out.write((len ushr 16) and 0xFF)
            out.write((len ushr 8) and 0xFF)
            out.write(len and 0xFF)
            out.write(data)
        }
        out.write(bytes, audioStartOffset, bytes.size - audioStartOffset)
        return out.toByteArray()
    }

    fun applyVorbisCommentUpdates(
        existing: List<String>,
        payload: FileTagPayload,
        @Suppress("UNUSED_PARAMETER") includeArtwork: Boolean = false
    ): List<String> {
        val keysToReplace = buildSet {
            if (payload.title != null) add("TITLE")
            if (payload.artist != null) add("ARTIST")
            if (payload.album != null) add("ALBUM")
            if (payload.genre != null) add("GENRE")
            if (payload.year != null) add("DATE")
            if (payload.lyrics != null) {
                add("LYRICS")
                add("UNSYNCEDLYRICS")
            }
            if (payload.replayGainTrackDb != null) add("REPLAYGAIN_TRACK_GAIN")
            if (payload.replayGainAlbumDb != null) add("REPLAYGAIN_ALBUM_GAIN")
        }

        val result = existing.filter { comment ->
            val key = comment.substringBefore('=').trim().uppercase()
            !keysToReplace.contains(key)
        }.toMutableList()

        payload.title?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add("TITLE=$it") }
        payload.artist?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add("ARTIST=$it") }
        payload.album?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add("ALBUM=$it") }
        payload.genre?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add("GENRE=$it") }
        payload.year?.takeIf { it > 0 }?.let { result.add("DATE=$it") }
        payload.lyrics?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add("LYRICS=$it") }
        payload.replayGainTrackDb?.takeIf { it.isFinite() }?.let {
            result.add("REPLAYGAIN_TRACK_GAIN=${ReplayGainScanner.formatGainTag(it)}")
        }
        payload.replayGainAlbumDb?.takeIf { it.isFinite() }?.let {
            result.add("REPLAYGAIN_ALBUM_GAIN=${ReplayGainScanner.formatGainTag(it)}")
        }
        return result
    }

    fun parseVorbisCommentSlice(data: ByteArray, offset: Int): Pair<String, List<String>> {
        if (offset < 0 || data.size - offset < 8) return VORBIS_DEFAULT_VENDOR to emptyList()
        var pos = offset
        val vendorLen = readLeInt(data, pos); pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > data.size) return VORBIS_DEFAULT_VENDOR to emptyList()
        val vendor = String(data, pos, vendorLen, Charsets.UTF_8); pos += vendorLen
        val count = readLeInt(data, pos); pos += 4
        val comments = mutableListOf<String>()
        for (i in 0 until count.coerceIn(0, 4096)) {
            if (pos + 4 > data.size) break
            val len = readLeInt(data, pos); pos += 4
            if (len < 0 || pos + len > data.size) break
            comments.add(String(data, pos, len, Charsets.UTF_8))
            pos += len
        }
        return vendor to comments
    }

    fun encodeVorbisCommentBlock(vendor: String, comments: List<String>): ByteArray {
        val vendorBytes = vendor.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        writeLeInt(out, vendorBytes.size); out.write(vendorBytes)
        writeLeInt(out, comments.size)
        comments.forEach { entry ->
            val entryBytes = entry.toByteArray(Charsets.UTF_8)
            writeLeInt(out, entryBytes.size); out.write(entryBytes)
        }
        return out.toByteArray()
    }

    fun encodeFlacPictureBlock(imageBytes: ByteArray, mimeType: String): ByteArray {
        val mimeBytes = mimeType.toByteArray(Charsets.ISO_8859_1)
        val out = ByteArrayOutputStream(32 + mimeBytes.size + imageBytes.size)
        writeBeInt(out, 3)
        writeBeInt(out, mimeBytes.size); out.write(mimeBytes)
        writeBeInt(out, 0); writeBeInt(out, 0); writeBeInt(out, 0); writeBeInt(out, 0); writeBeInt(out, 0)
        writeBeInt(out, imageBytes.size); out.write(imageBytes)
        return out.toByteArray()
    }

    private fun writeBeInt(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 24) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun readLeInt(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    private fun writeLeInt(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }
}
