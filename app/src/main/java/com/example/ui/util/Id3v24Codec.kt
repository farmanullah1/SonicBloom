package com.example.ui.util

import java.io.ByteArrayOutputStream

/**
 * Pure ID3v2.4 binary frame codec extracted from [AudioTagWriter].
 */
internal object Id3v24Codec {

    private const val ID3_PADDING_BYTES = 128

    fun rewriteMp3Bytes(bytes: ByteArray, payload: FileTagPayload): ByteArray {
        val audioStartOffset = if (isId3Header(bytes)) {
            val major = bytes[3].toInt() and 0xFF
            val headerFlags = bytes[5].toInt() and 0xFF
            val tagBodySize = decodeSyncSafe(bytes, 6)
            val footerSize = if (major == 4 && (headerFlags and 0x10) != 0) 10 else 0
            (10 + tagBodySize + footerSize).coerceIn(10, bytes.size)
        } else {
            0
        }
        val existingTagBytes = if (audioStartOffset > 0) bytes.copyOfRange(0, audioStartOffset) else null
        val newTagBytes = buildId3v24TagBytes(existingTagBytes, payload)
        val out = ByteArrayOutputStream(newTagBytes.size + (bytes.size - audioStartOffset))
        out.write(newTagBytes)
        out.write(bytes, audioStartOffset, bytes.size - audioStartOffset)
        return out.toByteArray()
    }

    fun buildId3v24TagBytes(existingTagBytes: ByteArray?, payload: FileTagPayload): ByteArray {
        val replacedIds = buildSet {
            if (payload.title != null) add("TIT2")
            if (payload.artist != null) add("TPE1")
            if (payload.album != null) add("TALB")
            if (payload.genre != null) add("TCON")
            if (payload.year != null) {
                add("TDRC")
                add("TYER")
            }
            if (payload.lyrics != null) add("USLT")
            if (payload.artworkBytes != null && payload.artworkBytes.isNotEmpty()) add("APIC")
        }
        val replacedTxxxDescs = buildSet {
            if (payload.replayGainTrackDb != null) add("REPLAYGAIN_TRACK_GAIN")
            if (payload.replayGainAlbumDb != null) add("REPLAYGAIN_ALBUM_GAIN")
        }

        val preservedFrames = mutableListOf<Pair<String, ByteArray>>()
        if (existingTagBytes != null && isId3Header(existingTagBytes)) {
            val major = existingTagBytes[3].toInt() and 0xFF
            val headerFlags = existingTagBytes[5].toInt() and 0xFF
            val tagBodySize = decodeSyncSafe(existingTagBytes, 6)
            if (major in 3..4) {
                var pos = 10
                val tagLimit = (10 + tagBodySize).coerceAtMost(existingTagBytes.size)
                if ((headerFlags and 0x40) != 0 && pos + 4 <= tagLimit) {
                    pos += if (major == 4) {
                        decodeSyncSafe(existingTagBytes, pos).coerceAtLeast(4)
                    } else {
                        (readBeInt(existingTagBytes, pos) + 4).coerceAtLeast(4)
                    }
                }

                while (pos + 10 <= tagLimit) {
                    val frameId = String(existingTagBytes, pos, 4, Charsets.ISO_8859_1)
                    if (frameId.all { it == '\u0000' }) break
                    if (!isValidFrameId(frameId)) break

                    val frameSize = if (major == 4) {
                        decodeSyncSafe(existingTagBytes, pos + 4)
                    } else {
                        readBeInt(existingTagBytes, pos + 4)
                    }
                    if (frameSize <= 0 || pos + 10 + frameSize > tagLimit) break

                    val frameData = existingTagBytes.copyOfRange(pos + 10, pos + 10 + frameSize)
                    val dropTxxx = frameId == "TXXX" &&
                        replacedTxxxDescs.isNotEmpty() &&
                        extractTxxxDescription(frameData)?.uppercase() in replacedTxxxDescs

                    if (!replacedIds.contains(frameId) && !dropTxxx) {
                        preservedFrames.add(frameId to frameData)
                    }
                    pos += 10 + frameSize
                }
            }
        }

        val framesStream = ByteArrayOutputStream()
        for ((frameId, frameData) in preservedFrames) {
            writeId3v24Frame(framesStream, frameId, frameData)
        }
        payload.title?.trim()?.takeIf { it.isNotEmpty() }?.let {
            writeId3v24Frame(framesStream, "TIT2", encodeTextFramePayloadUtf8(it))
        }
        payload.artist?.trim()?.takeIf { it.isNotEmpty() }?.let {
            writeId3v24Frame(framesStream, "TPE1", encodeTextFramePayloadUtf8(it))
        }
        payload.album?.trim()?.takeIf { it.isNotEmpty() }?.let {
            writeId3v24Frame(framesStream, "TALB", encodeTextFramePayloadUtf8(it))
        }
        payload.genre?.trim()?.takeIf { it.isNotEmpty() }?.let {
            writeId3v24Frame(framesStream, "TCON", encodeTextFramePayloadUtf8(it))
        }
        payload.year?.takeIf { it > 0 }?.let { year ->
            writeId3v24Frame(framesStream, "TDRC", encodeTextFramePayloadUtf8(year.toString()))
        }
        payload.lyrics?.trim()?.takeIf { it.isNotEmpty() }?.let { lyricsText ->
            writeId3v24Frame(framesStream, "USLT", encodeUsltFramePayloadUtf8(lyricsText))
        }
        payload.replayGainTrackDb?.takeIf { it.isFinite() }?.let { gainDb ->
            writeId3v24Frame(
                framesStream,
                "TXXX",
                encodeTxxxFramePayloadUtf8("REPLAYGAIN_TRACK_GAIN", ReplayGainScanner.formatGainTag(gainDb))
            )
        }
        payload.replayGainAlbumDb?.takeIf { it.isFinite() }?.let { gainDb ->
            writeId3v24Frame(
                framesStream,
                "TXXX",
                encodeTxxxFramePayloadUtf8("REPLAYGAIN_ALBUM_GAIN", ReplayGainScanner.formatGainTag(gainDb))
            )
        }
        payload.artworkBytes?.takeIf { it.isNotEmpty() }?.let { artBytes ->
            val mime = payload.artworkMimeType?.takeIf { it.isNotBlank() } ?: "image/jpeg"
            writeId3v24Frame(framesStream, "APIC", encodeApicFramePayload(artBytes, mime))
        }

        framesStream.write(ByteArray(ID3_PADDING_BYTES))
        val tagBody = framesStream.toByteArray()

        val out = ByteArrayOutputStream(10 + tagBody.size)
        out.write('I'.code)
        out.write('D'.code)
        out.write('3'.code)
        out.write(0x04) // ID3v2.4
        out.write(0x00)
        out.write(0x00)
        out.write(encodeSyncSafe(tagBody.size))
        out.write(tagBody)
        return out.toByteArray()
    }

    fun isId3Header(bytes: ByteArray): Boolean =
        bytes.size >= 10 &&
            bytes[0] == 'I'.code.toByte() &&
            bytes[1] == 'D'.code.toByte() &&
            bytes[2] == '3'.code.toByte()

    private fun encodeApicFramePayload(imageBytes: ByteArray, mimeType: String): ByteArray {
        val mimeBytes = mimeType.toByteArray(Charsets.ISO_8859_1)
        val out = ByteArrayOutputStream(4 + mimeBytes.size + imageBytes.size)
        out.write(0x00)
        out.write(mimeBytes)
        out.write(0x00)
        out.write(0x03)
        out.write(0x00)
        out.write(imageBytes)
        return out.toByteArray()
    }

    private fun writeId3v24Frame(out: ByteArrayOutputStream, frameId: String, payload: ByteArray) {
        val idBytes = frameId.toByteArray(Charsets.ISO_8859_1)
        if (idBytes.size != 4) return
        out.write(idBytes)
        out.write(encodeSyncSafe(payload.size))
        out.write(0x00)
        out.write(0x00)
        out.write(payload)
    }

    private fun encodeTextFramePayloadUtf8(value: String): ByteArray {
        val textBytes = value.toByteArray(Charsets.UTF_8)
        return ByteArray(1 + textBytes.size).apply {
            this[0] = 0x03
            System.arraycopy(textBytes, 0, this, 1, textBytes.size)
        }
    }

    private fun encodeUsltFramePayloadUtf8(lyrics: String): ByteArray {
        val textBytes = lyrics.toByteArray(Charsets.UTF_8)
        return ByteArray(5 + textBytes.size).apply {
            this[0] = 0x03
            this[1] = 'e'.code.toByte()
            this[2] = 'n'.code.toByte()
            this[3] = 'g'.code.toByte()
            this[4] = 0x00
            System.arraycopy(textBytes, 0, this, 5, textBytes.size)
        }
    }

    private fun encodeTxxxFramePayloadUtf8(description: String, value: String): ByteArray {
        val descBytes = description.toByteArray(Charsets.UTF_8)
        val valBytes = value.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream(2 + descBytes.size + valBytes.size)
        out.write(0x03)
        out.write(descBytes)
        out.write(0x00)
        out.write(valBytes)
        return out.toByteArray()
    }

    private fun extractTxxxDescription(frameData: ByteArray): String? {
        if (frameData.size < 2) return null
        val encoding = frameData[0].toInt() and 0xFF
        val nullPos = if (encoding == 1 || encoding == 2) {
            var idx = 1
            var found = -1
            while (idx + 1 < frameData.size) {
                if (frameData[idx] == 0.toByte() && frameData[idx + 1] == 0.toByte()) {
                    found = idx
                    break
                }
                idx += 2
            }
            found
        } else {
            (1 until frameData.size).firstOrNull { frameData[it] == 0.toByte() } ?: -1
        }
        if (nullPos <= 1) return null
        val charset = when (encoding) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        return runCatching { String(frameData, 1, nullPos - 1, charset).trim() }.getOrNull()
    }

    private fun isValidFrameId(frameId: String): Boolean =
        frameId.length == 4 && frameId.all { it in 'A'..'Z' || it in '0'..'9' }

    private fun decodeSyncSafe(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)

    private fun encodeSyncSafe(value: Int): ByteArray {
        val safe = value.coerceAtLeast(0)
        return byteArrayOf(
            ((safe ushr 21) and 0x7F).toByte(),
            ((safe ushr 14) and 0x7F).toByte(),
            ((safe ushr 7) and 0x7F).toByte(),
            (safe and 0x7F).toByte()
        )
    }

    private fun readBeInt(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
}
