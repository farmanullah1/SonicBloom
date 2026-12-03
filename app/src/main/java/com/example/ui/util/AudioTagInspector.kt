package com.example.ui.util

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.example.data.model.ErrorSeverity
import com.example.diagnostics.AppErrorLogger
import java.nio.charset.Charset

data class TrackTechnicalInfo(
    val replayGainDb: Float? = null,
    val sampleRateHz: Int? = null,
    val channelCount: Int? = null,
    val albumReplayGainDb: Float? = null
)

data class ReplayGainTags(
    val trackGainDb: Float? = null,
    val albumGainDb: Float? = null
)

object AudioTagInspector {

    private val replayGainValueRegex = Regex("""([+-]?\d+(?:\.\d+)?)\s*(?:dB)?""", RegexOption.IGNORE_CASE)
    private val vorbisReplayGainRegex = Regex("""REPLAYGAIN_TRACK_GAIN\s*=\s*([+-]?\d+(?:\.\d+)?)\s*(?:dB)?""", RegexOption.IGNORE_CASE)
    private val vorbisAlbumReplayGainRegex = Regex("""REPLAYGAIN_ALBUM_GAIN\s*=\s*([+-]?\d+(?:\.\d+)?)\s*(?:dB)?""", RegexOption.IGNORE_CASE)
    private val r128GainRegex = Regex("""R128_TRACK_GAIN\s*=\s*([+-]?\d+)""", RegexOption.IGNORE_CASE)
    private val r128AlbumGainRegex = Regex("""R128_ALBUM_GAIN\s*=\s*([+-]?\d+)""", RegexOption.IGNORE_CASE)

    fun parseReplayGainDbString(raw: String?): Float? {
        if (raw.isNullOrBlank()) return null
        val match = replayGainValueRegex.find(raw.trim()) ?: return null
        val value = match.groupValues[1].toFloatOrNull() ?: return null
        return value.coerceIn(-18.0f, 12.0f)
    }

    fun parseR128GainQ78(raw: String?): Float? {
        if (raw.isNullOrBlank()) return null
        val q78 = raw.trim().toIntOrNull() ?: return null
        return (q78 / 256.0f).coerceIn(-18.0f, 12.0f)
    }

    fun parseTrackAndDiscNumber(rawTrack: Int, rawDisc: Int): Pair<Int, Int> {
        val (decodedDisc, decodedTrack) = if (rawTrack >= 1000) {
            (rawTrack / 1000).coerceAtLeast(1) to (rawTrack % 1000).coerceAtLeast(0)
        } else {
            1 to rawTrack.coerceAtLeast(0)
        }
        val finalDisc = if (rawDisc > 0) rawDisc else decodedDisc
        return decodedTrack to finalDisc.coerceAtLeast(1)
    }

    fun parseSlashFirstInt(raw: String?): Int {
        if (raw.isNullOrBlank()) return 0
        val head = raw.trim().substringBefore('/').trim()
        return head.toIntOrNull()?.coerceAtLeast(0) ?: 0
    }

    fun extractReplayGainFromBytes(bytes: ByteArray): Float? {
        return extractReplayGainSummaryFromBytes(bytes).trackGainDb
    }

    fun extractReplayGainSummaryFromBytes(bytes: ByteArray): ReplayGainTags {
        var id3Tags: ReplayGainTags? = null
        if (bytes.size >= 10 &&
            bytes[0] == 'I'.code.toByte() &&
            bytes[1] == 'D'.code.toByte() &&
            bytes[2] == '3'.code.toByte()
        ) {
            id3Tags = extractFromId3Bytes(bytes)
            if (id3Tags.trackGainDb != null && id3Tags.albumGainDb != null) {
                return id3Tags
            }
        }
        // Fallback: Vorbis / FLAC / APE / textual comment header scan
        val ascii = String(bytes, Charsets.ISO_8859_1)
        val trackGain = id3Tags?.trackGainDb
            ?: vorbisReplayGainRegex.find(ascii)?.let { match -> parseReplayGainDbString(match.groupValues[1]) }
            ?: r128GainRegex.find(ascii)?.let { match -> parseR128GainQ78(match.groupValues[1]) }
        val albumGain = id3Tags?.albumGainDb
            ?: vorbisAlbumReplayGainRegex.find(ascii)?.let { match -> parseReplayGainDbString(match.groupValues[1]) }
            ?: r128AlbumGainRegex.find(ascii)?.let { match -> parseR128GainQ78(match.groupValues[1]) }
        return ReplayGainTags(trackGainDb = trackGain, albumGainDb = albumGain)
    }

    private fun extractFromId3Bytes(bytes: ByteArray): ReplayGainTags {
        if (bytes.size < 10) return ReplayGainTags()
        val majorVersion = bytes[3].toInt() and 0xFF
        if (majorVersion !in 3..4) return ReplayGainTags()

        val tagSize = ((bytes[6].toInt() and 0x7F) shl 21) or
            ((bytes[7].toInt() and 0x7F) shl 14) or
            ((bytes[8].toInt() and 0x7F) shl 7) or
            (bytes[9].toInt() and 0x7F)

        val limit = (10 + tagSize).coerceAtMost(bytes.size)
        var pos = 10
        var trackGain: Float? = null
        var albumGain: Float? = null
        while (pos + 10 <= limit) {
            val frameId = String(bytes, pos, 4, Charsets.ISO_8859_1)
            if (frameId.all { it == '\u0000' }) break
            val frameSize = if (majorVersion == 4) {
                ((bytes[pos + 4].toInt() and 0x7F) shl 21) or
                    ((bytes[pos + 5].toInt() and 0x7F) shl 14) or
                    ((bytes[pos + 6].toInt() and 0x7F) shl 7) or
                    (bytes[pos + 7].toInt() and 0x7F)
            } else {
                ((bytes[pos + 4].toInt() and 0xFF) shl 24) or
                    ((bytes[pos + 5].toInt() and 0xFF) shl 16) or
                    ((bytes[pos + 6].toInt() and 0xFF) shl 8) or
                    (bytes[pos + 7].toInt() and 0xFF)
            }
            if (frameSize <= 0 || pos + 10 + frameSize > limit) break
            if (frameId == "TXXX") {
                val (desc, value) = decodeTxxxFrame(bytes, pos + 10, frameSize)
                if (desc.equals("REPLAYGAIN_TRACK_GAIN", ignoreCase = true) ||
                    desc.equals("RVA2_TRACK_GAIN", ignoreCase = true)
                ) {
                    if (trackGain == null) {
                        trackGain = parseReplayGainDbString(value)
                    }
                } else if (desc.equals("REPLAYGAIN_ALBUM_GAIN", ignoreCase = true) ||
                    desc.equals("RVA2_ALBUM_GAIN", ignoreCase = true)
                ) {
                    if (albumGain == null) {
                        albumGain = parseReplayGainDbString(value)
                    }
                }
            }
            pos += 10 + frameSize
        }
        return ReplayGainTags(trackGainDb = trackGain, albumGainDb = albumGain)
    }

    private fun decodeTxxxFrame(data: ByteArray, offset: Int, length: Int): Pair<String, String> {
        if (length < 2) return "" to ""
        val encoding = data[offset].toInt() and 0xFF
        val charset: Charset = when (encoding) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        val contentStart = offset + 1
        val end = offset + length
        val isTwoByte = encoding == 1 || encoding == 2
        var splitIndex = contentStart
        var afterTerminator = contentStart
        if (isTwoByte) {
            while (splitIndex + 1 < end) {
                if (data[splitIndex] == 0.toByte() && data[splitIndex + 1] == 0.toByte()) {
                    afterTerminator = splitIndex + 2
                    break
                }
                splitIndex += 2
            }
        } else {
            while (splitIndex < end) {
                if (data[splitIndex] == 0.toByte()) {
                    afterTerminator = splitIndex + 1
                    break
                }
                splitIndex += 1
            }
        }
        if (afterTerminator <= contentStart) return "" to ""
        val desc = String(data, contentStart, splitIndex - contentStart, charset)
            .replace("\u0000", "")
            .trim()
        val valueLen = (end - afterTerminator).coerceAtLeast(0)
        val value = String(data, afterTerminator, valueLen, charset)
            .replace("\u0000", "")
            .trim()
        return desc to value
    }

    fun extractReplayGainAndFormat(context: Context, uri: Uri): TrackTechnicalInfo {
        val gainTags = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val maxHeaderBytes = 192 * 1024
                val buffer = ByteArray(maxHeaderBytes)
                var totalRead = 0
                while (totalRead < maxHeaderBytes) {
                    val count = stream.read(buffer, totalRead, maxHeaderBytes - totalRead)
                    if (count <= 0) break
                    totalRead += count
                }
                if (totalRead > 0) {
                    extractReplayGainSummaryFromBytes(buffer.copyOf(totalRead))
                } else {
                    ReplayGainTags()
                }
            }
        }.getOrNull() ?: ReplayGainTags()

        var sampleRateHz: Int? = null
        var channelCount: Int? = null
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRateHz = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).takeIf { it > 0 }
                    }
                    if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channelCount = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).takeIf { it > 0 }
                    }
                    break
                }
            }
        } catch (err: Throwable) {
            AppErrorLogger.logNonFatal(
                component = "AudioTagInspector",
                message = err.localizedMessage ?: "Unable to inspect container audio format.",
                throwable = err,
                severity = ErrorSeverity.WARNING
            )
        } finally {
            runCatching { extractor.release() }
        }

        return TrackTechnicalInfo(
            replayGainDb = gainTags.trackGainDb,
            sampleRateHz = sampleRateHz,
            channelCount = channelCount,
            albumReplayGainDb = gainTags.albumGainDb
        )
    }
}
