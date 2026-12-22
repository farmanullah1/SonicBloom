package com.example.ui.util

import java.io.ByteArrayOutputStream

/**
 * Pure-Kotlin RIFF WAVE metadata rewriter preserving `fmt ` and `data` PCM chunks verbatim while
 * updating both a legacy `LIST/INFO` chunk (`INAM`, `IART`, `IPRD`, `IGNR`, `ICRD`) and a trailing
 * `id3 ` chunk containing full ID3v2.4 UTF-8 frames, `USLT` lyrics, `TXXX` ReplayGain tags, and
 * embedded `APIC` cover art with spec-compliant even-byte chunk padding.
 */
internal object WavTagWriter {

    private const val CHUNK_RIFF = "RIFF"
    private const val FORM_WAVE = "WAVE"
    private const val CHUNK_LIST = "LIST"
    private const val LIST_INFO = "INFO"
    private const val CHUNK_ID3 = "id3 "
    private const val CHUNK_ID3_UPPER = "ID3 "

    fun isWavHeader(bytes: ByteArray): Boolean =
        bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'A'.code.toByte() &&
            bytes[10] == 'V'.code.toByte() &&
            bytes[11] == 'E'.code.toByte()

    fun rewriteWavBytes(bytes: ByteArray, payload: FileTagPayload): ByteArray {
        require(isWavHeader(bytes)) { "Not a valid RIFF WAVE stream." }

        val preservedChunks = mutableListOf<Pair<String, ByteArray>>()
        val existingInfoFields = LinkedHashMap<String, String>()
        var existingId3Bytes: ByteArray? = null

        var pos = 12
        while (pos + 8 <= bytes.size) {
            val chunkId = String(bytes, pos, 4, Charsets.ISO_8859_1)
            val chunkSize = readLeInt(bytes, pos + 4).toLong() and 0xFFFFFFFFL
            val dataStart = pos + 8
            val dataEndLong = dataStart.toLong() + chunkSize
            if (dataEndLong > bytes.size.toLong()) {
                error("Truncated WAV chunk '$chunkId' (size=$chunkSize).")
            }
            val dataEnd = dataEndLong.toInt()
            val paddedEnd = if ((chunkSize and 1L) != 0L && dataEnd < bytes.size) dataEnd + 1 else dataEnd

            when {
                chunkId == CHUNK_LIST && chunkSize >= 4L -> {
                    val listType = String(bytes, dataStart, 4, Charsets.ISO_8859_1)
                    if (listType == LIST_INFO) {
                        parseInfoSubChunks(bytes, dataStart + 4, dataEnd, existingInfoFields)
                    } else {
                        preservedChunks.add(chunkId to bytes.copyOfRange(dataStart, dataEnd))
                    }
                }
                chunkId == CHUNK_ID3 || chunkId == CHUNK_ID3_UPPER -> {
                    existingId3Bytes = bytes.copyOfRange(dataStart, dataEnd)
                }
                else -> {
                    preservedChunks.add(chunkId to bytes.copyOfRange(dataStart, dataEnd))
                }
            }
            pos = paddedEnd
        }

        // Update LIST/INFO fields for broad compatibility with legacy players.
        payload.title?.trim()?.takeIf { it.isNotEmpty() }?.let { existingInfoFields["INAM"] = it }
        payload.artist?.trim()?.takeIf { it.isNotEmpty() }?.let { existingInfoFields["IART"] = it }
        payload.album?.trim()?.takeIf { it.isNotEmpty() }?.let { existingInfoFields["IPRD"] = it }
        payload.genre?.trim()?.takeIf { it.isNotEmpty() }?.let { existingInfoFields["IGNR"] = it }
        payload.year?.takeIf { it > 0 }?.let { existingInfoFields["ICRD"] = it.toString() }

        val listInfoBytes = if (existingInfoFields.isNotEmpty()) {
            buildListInfoChunkData(existingInfoFields)
        } else {
            null
        }

        // Build full ID3v2.4 chunk preserving any prior non-replaced frames (incl. ReplayGain, USLT, APIC).
        val newId3Bytes = AudioTagWriter.buildId3v24TagBytes(
            existingTagBytes = existingId3Bytes,
            payload = payload
        )

        val bodyOut = ByteArrayOutputStream(bytes.size + newId3Bytes.size + (listInfoBytes?.size ?: 0))
        bodyOut.write(FORM_WAVE.toByteArray(Charsets.ISO_8859_1))

        preservedChunks.forEach { (id, data) -> writeChunk(bodyOut, id, data) }
        listInfoBytes?.let { writeChunk(bodyOut, CHUNK_LIST, it) }
        writeChunk(bodyOut, CHUNK_ID3, newId3Bytes)

        val riffBody = bodyOut.toByteArray()
        val out = ByteArrayOutputStream(8 + riffBody.size)
        out.write(CHUNK_RIFF.toByteArray(Charsets.ISO_8859_1))
        writeLeInt(out, riffBody.size)
        out.write(riffBody)
        return out.toByteArray()
    }

    private fun parseInfoSubChunks(
        bytes: ByteArray,
        start: Int,
        end: Int,
        target: MutableMap<String, String>
    ) {
        var pos = start
        while (pos + 8 <= end) {
            val id = String(bytes, pos, 4, Charsets.ISO_8859_1)
            val size = readLeInt(bytes, pos + 4).toLong() and 0xFFFFFFFFL
            val dataStart = pos + 8
            val dataEnd = (dataStart.toLong() + size).coerceAtMost(end.toLong()).toInt()
            val raw = bytes.copyOfRange(dataStart, dataEnd)
            val trimmedLen = raw.indexOfFirst { it == 0.toByte() }.let { if (it >= 0) it else raw.size }
            if (trimmedLen > 0) {
                target[id] = String(raw, 0, trimmedLen, Charsets.UTF_8)
            }
            pos = if ((size and 1L) != 0L && dataEnd < end) dataEnd + 1 else dataEnd
        }
    }

    private fun buildListInfoChunkData(fields: Map<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(LIST_INFO.toByteArray(Charsets.ISO_8859_1))
        fields.forEach { (id, value) ->
            if (id.length == 4 && value.isNotEmpty()) {
                val textBytes = value.toByteArray(Charsets.UTF_8)
                val nullTerminated = ByteArray(textBytes.size + 1)
                System.arraycopy(textBytes, 0, nullTerminated, 0, textBytes.size)
                writeChunk(out, id, nullTerminated)
            }
        }
        return out.toByteArray()
    }

    private fun writeChunk(out: ByteArrayOutputStream, id: String, data: ByteArray) {
        val idBytes = id.toByteArray(Charsets.ISO_8859_1)
        out.write(idBytes, 0, 4)
        writeLeInt(out, data.size)
        out.write(data)
        if ((data.size and 1) != 0) {
            out.write(0x00)
        }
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
