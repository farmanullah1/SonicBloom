package com.example.ui.util

import java.util.Locale

data class SyncStudioLine(
    val text: String,
    val timestampMs: Long? = null
)

object LyricsSyncCodec {

    private val timestampPrefixRegex = Regex("^\\s*(\\[\\d{1,2}:\\d{2}(?:\\.\\d{1,3})?])+\\s*")
    private val firstTimestampRegex = Regex("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?]")

    fun parseEditableLines(rawLyrics: String): List<SyncStudioLine> {
        if (rawLyrics.isBlank()) return emptyList()
        return rawLyrics
            .lines()
            .mapNotNull { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty()) return@mapNotNull null
                // Skip pure LRC metadata tags like [ar:...], [ti:...]
                if (trimmed.startsWith("[") &&
                    !trimmed.matches(Regex("^\\[\\d{1,2}:\\d{2}.*")) &&
                    trimmed.endsWith("]")
                ) {
                    return@mapNotNull null
                }
                val match = firstTimestampRegex.find(trimmed)
                val ts = match?.let { m ->
                    val min = m.groupValues[1].toLongOrNull() ?: 0L
                    val sec = m.groupValues[2].toLongOrNull() ?: 0L
                    val fracStr = m.groupValues[3]
                    val msPart = when (fracStr.length) {
                        0 -> 0L
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                        else -> (fracStr.take(3).toLongOrNull() ?: 0L)
                    }
                    min * 60_000L + sec * 1000L + msPart
                }
                val cleanText = trimmed.replace(timestampPrefixRegex, "").trim()
                if (cleanText.isEmpty()) null else SyncStudioLine(cleanText, ts)
            }
    }

    fun formatLrcTimestamp(positionMs: Long): String {
        val safe = positionMs.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val centiseconds = (safe % 1000L) / 10L
        return String.format(Locale.US, "[%02d:%02d.%02d]", minutes, seconds, centiseconds)
    }

    fun encodeLrc(lines: List<SyncStudioLine>): String {
        return lines
            .filter { it.text.isNotBlank() }
            .joinToString("\n") { line ->
                val ts = line.timestampMs
                if (ts != null) {
                    "${formatLrcTimestamp(ts)}${line.text.trim()}"
                } else {
                    line.text.trim()
                }
            }
    }
}
