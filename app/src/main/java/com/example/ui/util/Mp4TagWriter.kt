package com.example.ui.util

import java.io.ByteArrayOutputStream

/**
 * Pure-Kotlin ISO-BMFF (M4A/MP4) metadata atom rewriter updating `moov/udta/meta/ilst`
 * (`©nam`, `©ART`, `©alb`, `©gen`, `©day`, `©lyr`, `covr`) and adjusting `stco`/`co64`
 * chunk offsets whenever `moov` precedes `mdat` and changes byte size.
 */
internal object Mp4TagWriter {

    private const val ATOM_MOOV = "moov"
    private const val ATOM_UDTA = "udta"
    private const val ATOM_META = "meta"
    private const val ATOM_HDLR = "hdlr"
    private const val ATOM_ILST = "ilst"
    private const val ATOM_MDAT = "mdat"
    private const val ATOM_DATA = "data"
    private const val ATOM_STCO = "stco"
    private const val ATOM_CO64 = "co64"

    private const val KEY_TITLE = "\u00A9nam"
    private const val KEY_ARTIST = "\u00A9ART"
    private const val KEY_ALBUM = "\u00A9alb"
    private const val KEY_GENRE = "\u00A9gen"
    private const val KEY_YEAR = "\u00A9day"
    private const val KEY_LYRICS = "\u00A9lyr"
    private const val KEY_COVER = "covr"
    private const val KEY_FREEFORM = "----"
    private const val RG_TRACK_NAME = "REPLAYGAIN_TRACK_GAIN"
    private const val RG_ALBUM_NAME = "REPLAYGAIN_ALBUM_GAIN"

    private val CONTAINER_TYPES_FOR_OFFSETS = setOf("moov", "trak", "mdia", "minf", "stbl")

    fun isMp4Header(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        return bytes[4] == 'f'.code.toByte() &&
            bytes[5] == 't'.code.toByte() &&
            bytes[6] == 'y'.code.toByte() &&
            bytes[7] == 'p'.code.toByte()
    }

    fun rewriteMp4Bytes(bytes: ByteArray, payload: FileTagPayload): ByteArray {
        require(isMp4Header(bytes)) { "Not a valid M4A/MP4 stream." }
        val topAtoms = parseAtoms(bytes, 0, bytes.size)
        val moovIdx = topAtoms.indexOfFirst { it.type == ATOM_MOOV }
        require(moovIdx >= 0) { "MP4 file is missing a moov atom." }

        val firstMdatIdx = topAtoms.indexOfFirst { it.type == ATOM_MDAT }
        val moovBeforeMdat = firstMdatIdx >= 0 && moovIdx < firstMdatIdx

        val moovAtom = topAtoms[moovIdx]
        val updatedMoovPayload = rewriteMoovPayload(
            bytes = bytes,
            start = moovAtom.payloadStart,
            end = moovAtom.end,
            payload = payload
        )
        val newMoovSize = 8 + updatedMoovPayload.size
        val sizeDelta = newMoovSize - moovAtom.size

        val finalMoovBytes = if (moovBeforeMdat && sizeDelta != 0) {
            val adjustedPayload = adjustChunkOffsets(updatedMoovPayload, sizeDelta.toLong())
            wrapAtom(ATOM_MOOV, adjustedPayload)
        } else {
            wrapAtom(ATOM_MOOV, updatedMoovPayload)
        }

        val out = ByteArrayOutputStream((bytes.size + sizeDelta).coerceAtLeast(16))
        topAtoms.forEachIndexed { idx, atom ->
            if (idx == moovIdx) {
                out.write(finalMoovBytes)
            } else {
                out.write(bytes, atom.start, atom.size)
            }
        }
        return out.toByteArray()
    }

    private fun rewriteMoovPayload(
        bytes: ByteArray,
        start: Int,
        end: Int,
        payload: FileTagPayload
    ): ByteArray {
        val children = parseAtoms(bytes, start, end)
        val udtaIdx = children.indexOfFirst { it.type == ATOM_UDTA }
        val out = ByteArrayOutputStream()
        if (udtaIdx >= 0) {
            children.forEachIndexed { idx, atom ->
                if (idx == udtaIdx) {
                    val newUdtaPayload = rewriteUdtaPayload(bytes, atom.payloadStart, atom.end, payload)
                    out.write(wrapAtom(ATOM_UDTA, newUdtaPayload))
                } else {
                    out.write(bytes, atom.start, atom.size)
                }
            }
        } else {
            children.forEach { atom -> out.write(bytes, atom.start, atom.size) }
            val newUdtaPayload = buildMetaAtom(emptyList(), payload)
            out.write(wrapAtom(ATOM_UDTA, newUdtaPayload))
        }
        return out.toByteArray()
    }

    private fun rewriteUdtaPayload(
        bytes: ByteArray,
        start: Int,
        end: Int,
        payload: FileTagPayload
    ): ByteArray {
        val children = parseAtoms(bytes, start, end)
        val metaIdx = children.indexOfFirst { it.type == ATOM_META }
        val out = ByteArrayOutputStream()
        if (metaIdx >= 0) {
            children.forEachIndexed { idx, atom ->
                if (idx == metaIdx) {
                    out.write(rewriteMetaAtom(bytes, atom, payload))
                } else {
                    out.write(bytes, atom.start, atom.size)
                }
            }
        } else {
            children.forEach { atom -> out.write(bytes, atom.start, atom.size) }
            out.write(buildMetaAtom(emptyList(), payload))
        }
        return out.toByteArray()
    }

    private fun rewriteMetaAtom(bytes: ByteArray, metaAtom: Mp4Atom, payload: FileTagPayload): ByteArray {
        // FullBox: 4 bytes version/flags precede children.
        val versionFlagsStart = metaAtom.payloadStart
        val versionFlags = if (versionFlagsStart + 4 <= metaAtom.end) {
            bytes.copyOfRange(versionFlagsStart, versionFlagsStart + 4)
        } else {
            ByteArray(4)
        }
        val childStart = (versionFlagsStart + 4).coerceAtMost(metaAtom.end)
        val children = parseAtoms(bytes, childStart, metaAtom.end)
        val hasHdlr = children.any { it.type == ATOM_HDLR }
        val ilstIdx = children.indexOfFirst { it.type == ATOM_ILST }
        val existingIlstItems = if (ilstIdx >= 0) {
            val ilst = children[ilstIdx]
            parseAtoms(bytes, ilst.payloadStart, ilst.end).map { item ->
                item.type to bytes.copyOfRange(item.payloadStart, item.end)
            }
        } else {
            emptyList()
        }
        val newIlst = buildIlstAtom(existingIlstItems, payload)

        val metaBody = ByteArrayOutputStream()
        metaBody.write(versionFlags)
        if (!hasHdlr) {
            metaBody.write(buildMdirHdlrAtom())
        }
        var wroteIlst = false
        children.forEachIndexed { idx, atom ->
            if (idx == ilstIdx) {
                metaBody.write(newIlst)
                wroteIlst = true
            } else {
                metaBody.write(bytes, atom.start, atom.size)
            }
        }
        if (!wroteIlst) {
            metaBody.write(newIlst)
        }
        return wrapAtom(ATOM_META, metaBody.toByteArray())
    }

    private fun buildMetaAtom(existingIlstItems: List<Pair<String, ByteArray>>, payload: FileTagPayload): ByteArray {
        val body = ByteArrayOutputStream()
        body.write(ByteArray(4)) // version/flags
        body.write(buildMdirHdlrAtom())
        body.write(buildIlstAtom(existingIlstItems, payload))
        return wrapAtom(ATOM_META, body.toByteArray())
    }

    private fun buildIlstAtom(existing: List<Pair<String, ByteArray>>, payload: FileTagPayload): ByteArray {
        val replaced = buildSet {
            if (payload.title != null) add(KEY_TITLE)
            if (payload.artist != null) add(KEY_ARTIST)
            if (payload.album != null) add(KEY_ALBUM)
            if (payload.genre != null) add(KEY_GENRE)
            if (payload.year != null) add(KEY_YEAR)
            if (payload.lyrics != null) add(KEY_LYRICS)
            if (payload.artworkBytes != null && payload.artworkBytes.isNotEmpty()) add(KEY_COVER)
        }
        val replacedFreeformNames = buildSet {
            if (payload.replayGainTrackDb != null) add(RG_TRACK_NAME)
            if (payload.replayGainAlbumDb != null) add(RG_ALBUM_NAME)
        }
        val ilstBody = ByteArrayOutputStream()
        existing.forEach { (type, data) ->
            val dropFreeform = type == KEY_FREEFORM &&
                replacedFreeformNames.isNotEmpty() &&
                extractFreeformName(data)?.uppercase() in replacedFreeformNames
            if (!replaced.contains(type) && !dropFreeform) {
                ilstBody.write(wrapAtom(type, data))
            }
        }
        payload.title?.trim()?.takeIf { it.isNotEmpty() }?.let {
            ilstBody.write(wrapAtom(KEY_TITLE, buildDataAtom(typeIndicator = 1, value = it.toByteArray(Charsets.UTF_8))))
        }
        payload.artist?.trim()?.takeIf { it.isNotEmpty() }?.let {
            ilstBody.write(wrapAtom(KEY_ARTIST, buildDataAtom(typeIndicator = 1, value = it.toByteArray(Charsets.UTF_8))))
        }
        payload.album?.trim()?.takeIf { it.isNotEmpty() }?.let {
            ilstBody.write(wrapAtom(KEY_ALBUM, buildDataAtom(typeIndicator = 1, value = it.toByteArray(Charsets.UTF_8))))
        }
        payload.genre?.trim()?.takeIf { it.isNotEmpty() }?.let {
            ilstBody.write(wrapAtom(KEY_GENRE, buildDataAtom(typeIndicator = 1, value = it.toByteArray(Charsets.UTF_8))))
        }
        payload.year?.takeIf { it > 0 }?.let { year ->
            ilstBody.write(wrapAtom(KEY_YEAR, buildDataAtom(typeIndicator = 1, value = year.toString().toByteArray(Charsets.UTF_8))))
        }
        payload.lyrics?.trim()?.takeIf { it.isNotEmpty() }?.let {
            ilstBody.write(wrapAtom(KEY_LYRICS, buildDataAtom(typeIndicator = 1, value = it.toByteArray(Charsets.UTF_8))))
        }
        payload.replayGainTrackDb?.takeIf { it.isFinite() }?.let { gainDb ->
            ilstBody.write(buildFreeformAtom(RG_TRACK_NAME, ReplayGainScanner.formatGainTag(gainDb)))
        }
        payload.replayGainAlbumDb?.takeIf { it.isFinite() }?.let { gainDb ->
            ilstBody.write(buildFreeformAtom(RG_ALBUM_NAME, ReplayGainScanner.formatGainTag(gainDb)))
        }
        payload.artworkBytes?.takeIf { it.isNotEmpty() }?.let { art ->
            val typeCode = if (payload.artworkMimeType?.contains("png", ignoreCase = true) == true) 14 else 13
            ilstBody.write(wrapAtom(KEY_COVER, buildDataAtom(typeIndicator = typeCode, value = art)))
        }
        return wrapAtom(ATOM_ILST, ilstBody.toByteArray())
    }

    private fun buildFreeformAtom(name: String, value: String): ByteArray {
        val meanPayload = ByteArrayOutputStream().apply {
            write(ByteArray(4))
            write("com.apple.iTunes".toByteArray(Charsets.ISO_8859_1))
        }.toByteArray()
        val namePayload = ByteArrayOutputStream().apply {
            write(ByteArray(4))
            write(name.toByteArray(Charsets.UTF_8))
        }.toByteArray()
        val body = ByteArrayOutputStream().apply {
            write(wrapAtom("mean", meanPayload))
            write(wrapAtom("name", namePayload))
            write(buildDataAtom(typeIndicator = 1, value = value.toByteArray(Charsets.UTF_8)))
        }.toByteArray()
        return wrapAtom(KEY_FREEFORM, body)
    }

    private fun extractFreeformName(freeformPayload: ByteArray): String? {
        val subAtoms = runCatching { parseAtoms(freeformPayload, 0, freeformPayload.size) }.getOrNull() ?: return null
        val nameAtom = subAtoms.firstOrNull { it.type == "name" } ?: return null
        if (nameAtom.payloadStart + 4 > nameAtom.end) return null
        return runCatching {
            String(freeformPayload, nameAtom.payloadStart + 4, nameAtom.end - (nameAtom.payloadStart + 4), Charsets.UTF_8).trim()
        }.getOrNull()
    }

    private fun buildMdirHdlrAtom(): ByteArray {
        val body = ByteArrayOutputStream()
        body.write(ByteArray(4)) // version/flags
        body.write(ByteArray(4)) // pre_defined
        body.write("mdir".toByteArray(Charsets.ISO_8859_1))
        body.write("appl".toByteArray(Charsets.ISO_8859_1))
        body.write(ByteArray(8)) // reserved
        body.write(0x00) // empty name terminator
        return wrapAtom(ATOM_HDLR, body.toByteArray())
    }

    private fun buildDataAtom(typeIndicator: Int, value: ByteArray): ByteArray {
        val body = ByteArrayOutputStream(8 + value.size)
        writeBeInt(body, typeIndicator)
        writeBeInt(body, 0) // locale
        body.write(value)
        return wrapAtom(ATOM_DATA, body.toByteArray())
    }

    private fun adjustChunkOffsets(moovPayload: ByteArray, delta: Long): ByteArray {
        val result = moovPayload.copyOf()
        adjustContainerOffsetsInPlace(result, 0, result.size, delta)
        return result
    }

    private fun adjustContainerOffsetsInPlace(buf: ByteArray, start: Int, end: Int, delta: Long) {
        val children = runCatching { parseAtoms(buf, start, end) }.getOrNull() ?: return
        for (atom in children) {
            when (atom.type) {
                ATOM_STCO -> {
                    val countOffset = atom.payloadStart + 4
                    if (countOffset + 4 <= atom.end) {
                        val count = readBeInt(buf, countOffset).coerceAtLeast(0)
                        var pos = countOffset + 4
                        for (i in 0 until count) {
                            if (pos + 4 > atom.end) break
                            val oldOffset = readBeInt(buf, pos).toLong() and 0xFFFFFFFFL
                            val newOffset = (oldOffset + delta).coerceIn(0L, 0xFFFFFFFFL)
                            writeBeIntInPlace(buf, pos, newOffset.toInt())
                            pos += 4
                        }
                    }
                }
                ATOM_CO64 -> {
                    val countOffset = atom.payloadStart + 4
                    if (countOffset + 4 <= atom.end) {
                        val count = readBeInt(buf, countOffset).coerceAtLeast(0)
                        var pos = countOffset + 4
                        for (i in 0 until count) {
                            if (pos + 8 > atom.end) break
                            val oldOffset = readBeLong(buf, pos)
                            val newOffset = (oldOffset + delta).coerceAtLeast(0L)
                            writeBeLongInPlace(buf, pos, newOffset)
                            pos += 8
                        }
                    }
                }
                in CONTAINER_TYPES_FOR_OFFSETS -> {
                    adjustContainerOffsetsInPlace(buf, atom.payloadStart, atom.end, delta)
                }
            }
        }
    }

    private data class Mp4Atom(
        val type: String,
        val start: Int,
        val payloadStart: Int,
        val end: Int
    ) {
        val size: Int get() = end - start
    }

    private fun parseAtoms(bytes: ByteArray, rangeStart: Int, rangeEnd: Int): List<Mp4Atom> {
        val atoms = mutableListOf<Mp4Atom>()
        var pos = rangeStart
        while (pos + 8 <= rangeEnd) {
            val rawSize = readBeInt(bytes, pos).toLong() and 0xFFFFFFFFL
            val type = String(bytes, pos + 4, 4, Charsets.ISO_8859_1)
            val headerSize: Int
            val totalSize: Long
            when (rawSize) {
                0L -> {
                    headerSize = 8
                    totalSize = (rangeEnd - pos).toLong()
                }
                1L -> {
                    if (pos + 16 > rangeEnd) error("Truncated 64-bit MP4 atom header.")
                    headerSize = 16
                    totalSize = readBeLong(bytes, pos + 8)
                }
                else -> {
                    headerSize = 8
                    totalSize = rawSize
                }
            }
            if (totalSize < headerSize || pos + totalSize > rangeEnd) {
                error("Malformed MP4 atom '$type' size=$totalSize.")
            }
            val atomEnd = (pos + totalSize).toInt()
            atoms.add(Mp4Atom(type, pos, pos + headerSize, atomEnd))
            pos = atomEnd
        }
        return atoms
    }

    private fun wrapAtom(type: String, payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(8 + payload.size)
        writeBeInt(out, 8 + payload.size)
        out.write(type.toByteArray(Charsets.ISO_8859_1), 0, 4)
        out.write(payload)
        return out.toByteArray()
    }

    private fun readBeInt(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)

    private fun readBeLong(bytes: ByteArray, offset: Int): Long {
        var result = 0L
        for (i in 0 until 8) {
            result = (result shl 8) or (bytes[offset + i].toLong() and 0xFFL)
        }
        return result
    }

    private fun writeBeInt(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 24) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeBeIntInPlace(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = ((value ushr 24) and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 16) and 0xFF).toByte()
        buf[offset + 2] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 3] = (value and 0xFF).toByte()
    }

    private fun writeBeLongInPlace(buf: ByteArray, offset: Int, value: Long) {
        for (i in 0 until 8) {
            buf[offset + i] = ((value ushr (56 - i * 8)) and 0xFFL).toByte()
        }
    }
}
