package com.example.ui.util

import android.content.Context
import android.net.Uri
import com.example.data.model.LyricsLine
import com.example.data.model.TrackLyrics
import java.nio.charset.Charset

object LyricsParser {

    private val timestampRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val metadataTagRegex = Regex("""^\[(ar|ti|al|by|offset|length|re|ve):.*]$""", RegexOption.IGNORE_CASE)

    fun parse(rawText: String, trackId: String, sourceLabel: String): TrackLyrics {
        val syncedLines = mutableListOf<LyricsLine>()
        val plainLines = mutableListOf<LyricsLine>()

        rawText.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || metadataTagRegex.matches(trimmed)) return@forEach

            val matches = timestampRegex.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val lyricText = timestampRegex.replace(trimmed, "").trim()
                matches.forEach { match ->
                    val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                    val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                    val fracStr = match.groupValues[3]
                    val millis = when (fracStr.length) {
                        0 -> 0L
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                        else -> fracStr.take(3).toLongOrNull() ?: 0L
                    }
                    val totalMs = (minutes * 60_000L) + (seconds * 1_000L) + millis
                    if (lyricText.isNotEmpty()) {
                        syncedLines.add(LyricsLine(timestampMs = totalMs, text = lyricText))
                    }
                }
            } else {
                plainLines.add(LyricsLine(timestampMs = null, text = trimmed))
            }
        }

        return if (syncedLines.isNotEmpty()) {
            TrackLyrics(
                trackId = trackId,
                lines = syncedLines.sortedBy { it.timestampMs ?: 0L },
                isSynced = true,
                sourceLabel = sourceLabel
            )
        } else {
            TrackLyrics(
                trackId = trackId,
                lines = plainLines,
                isSynced = false,
                sourceLabel = sourceLabel
            )
        }
    }

    fun shiftedTimestampMs(timestampMs: Long?, offsetMs: Int): Long? {
        return timestampMs?.let { (it + offsetMs).coerceAtLeast(0L) }
    }

    fun findActiveLineIndex(
        lines: List<LyricsLine>,
        positionMs: Long,
        offsetMs: Int = 0
    ): Int {
        if (lines.isEmpty()) return -1
        var active = -1
        for (i in lines.indices) {
            val rawTs = lines[i].timestampMs ?: continue
            val ts = (rawTs + offsetMs).coerceAtLeast(0L)
            if (ts <= positionMs + 250L) {
                active = i
            } else {
                break
            }
        }
        return active
    }

    /**
     * Best-effort lightweight embedded lyrics extractor supporting MP3 ID3v2 USLT frames
     * and FLAC VORBIS_COMMENT LYRICS / UNSYNCEDLYRICS fields.
     */
    fun extractEmbeddedId3Lyrics(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(10)
                val headerRead = stream.read(header)
                if (headerRead < 4) return null
                if (header[0] == 'f'.code.toByte() &&
                    header[1] == 'L'.code.toByte() &&
                    header[2] == 'a'.code.toByte() &&
                    header[3] == 'C'.code.toByte()
                ) {
                    return extractFlacVorbisLyrics(stream, header, headerRead)
                }
                if (headerRead < 10) return null
                if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
                    return null
                }
                val majorVersion = header[3].toInt() and 0xFF
                if (majorVersion !in 3..4) return null

                val tagSize = ((header[6].toInt() and 0x7F) shl 21) or
                    ((header[7].toInt() and 0x7F) shl 14) or
                    ((header[8].toInt() and 0x7F) shl 7) or
                    (header[9].toInt() and 0x7F)

                val boundedSize = tagSize.coerceAtMost(512 * 1024)
                val tagBytes = ByteArray(boundedSize)
                var readTotal = 0
                while (readTotal < boundedSize) {
                    val count = stream.read(tagBytes, readTotal, boundedSize - readTotal)
                    if (count <= 0) break
                    readTotal += count
                }

                var pos = 0
                while (pos + 10 <= readTotal) {
                    val frameId = String(tagBytes, pos, 4, Charsets.ISO_8859_1)
                    if (frameId.all { it == '\u0000' }) break
                    val frameSize = if (majorVersion == 4) {
                        ((tagBytes[pos + 4].toInt() and 0x7F) shl 21) or
                            ((tagBytes[pos + 5].toInt() and 0x7F) shl 14) or
                            ((tagBytes[pos + 6].toInt() and 0x7F) shl 7) or
                            (tagBytes[pos + 7].toInt() and 0x7F)
                    } else {
                        ((tagBytes[pos + 4].toInt() and 0xFF) shl 24) or
                            ((tagBytes[pos + 5].toInt() and 0xFF) shl 16) or
                            ((tagBytes[pos + 6].toInt() and 0xFF) shl 8) or
                            (tagBytes[pos + 7].toInt() and 0xFF)
                    }
                    if (frameSize <= 0 || pos + 10 + frameSize > readTotal) break
                    if (frameId == "USLT") {
                        return decodeUsltFrame(tagBytes, pos + 10, frameSize)
                    }
                    pos += 10 + frameSize
                }
                null
            }
        }.getOrNull()
    }

    private fun extractFlacVorbisLyrics(
        stream: java.io.InputStream,
        initialBytes: ByteArray,
        initialCount: Int
    ): String? {
        val maxRead = 512 * 1024
        val buf = ByteArray(maxRead)
        System.arraycopy(initialBytes, 0, buf, 0, initialCount)
        var total = initialCount
        while (total < maxRead) {
            val read = stream.read(buf, total, maxRead - total)
            if (read <= 0) break
            total += read
        }
        var pos = 4
        while (pos + 4 <= total) {
            val b0 = buf[pos].toInt() and 0xFF
            val isLast = (b0 and 0x80) != 0
            val blockType = b0 and 0x7F
            val len = ((buf[pos + 1].toInt() and 0xFF) shl 16) or
                ((buf[pos + 2].toInt() and 0xFF) shl 8) or
                (buf[pos + 3].toInt() and 0xFF)
            val dataStart = pos + 4
            if (len < 0 || dataStart + len > total) break
            if (blockType == 4) {
                parseVorbisCommentLyrics(buf, dataStart, len)?.let { return it }
            }
            pos = dataStart + len
            if (isLast) break
        }
        return null
    }

    private fun parseVorbisCommentLyrics(data: ByteArray, offset: Int, length: Int): String? {
        var pos = offset
        val end = offset + length
        if (pos + 4 > end) return null
        val vendorLen = readLeInt(data, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > end) return null
        pos += vendorLen
        val count = readLeInt(data, pos)
        pos += 4
        var fallbackUnsynced: String? = null
        for (i in 0 until count.coerceIn(0, 2048)) {
            if (pos + 4 > end) break
            val itemLen = readLeInt(data, pos)
            pos += 4
            if (itemLen < 0 || pos + itemLen > end) break
            val comment = String(data, pos, itemLen, Charsets.UTF_8)
            pos += itemLen
            val eqIdx = comment.indexOf('=')
            if (eqIdx > 0) {
                val key = comment.substring(0, eqIdx).trim()
                val value = comment.substring(eqIdx + 1).trim()
                if (value.isNotEmpty()) {
                    if (key.equals("LYRICS", ignoreCase = true) || key.equals("SYNCEDLYRICS", ignoreCase = true)) {
                        return value
                    }
                    if (key.equals("UNSYNCEDLYRICS", ignoreCase = true) && fallbackUnsynced == null) {
                        fallbackUnsynced = value
                    }
                }
            }
        }
        return fallbackUnsynced
    }

    private fun readLeInt(data: ByteArray, offset: Int): Int {
        return (data[offset].toInt() and 0xFF) or
            ((data[offset + 1].toInt() and 0xFF) shl 8) or
            ((data[offset + 2].toInt() and 0xFF) shl 16) or
            ((data[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun decodeUsltFrame(data: ByteArray, offset: Int, length: Int): String? {
        if (length < 5) return null
        val encoding = data[offset].toInt() and 0xFF
        val charset: Charset = when (encoding) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        val contentStart = offset + 4 // 1 byte encoding + 3 bytes language
        var idx = contentStart
        val end = offset + length
        val isTwoByte = encoding == 1 || encoding == 2
        if (isTwoByte) {
            while (idx + 1 < end) {
                if (data[idx] == 0.toByte() && data[idx + 1] == 0.toByte()) {
                    idx += 2
                    break
                }
                idx += 2
            }
        } else {
            while (idx < end) {
                if (data[idx] == 0.toByte()) {
                    idx += 1
                    break
                }
                idx += 1
            }
        }
        if (idx >= end) idx = contentStart
        return String(data, idx, end - idx, charset)
            .replace("\u0000", "")
            .trim()
            .takeIf { it.isNotEmpty() }
    }
}
