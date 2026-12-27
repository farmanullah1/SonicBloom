package com.example.ui.util

import androidx.compose.runtime.Immutable
import com.example.data.model.AudioTrack

@Immutable
data class TitleCleanupSuggestion(
    val track: AudioTrack,
    val originalTitle: String,
    val cleanedTitle: String,
    val removedTags: List<String>
)

/**
 * Pure Kotlin batch cleaner stripping common download/rip clutter from track titles
 * (e.g., `(Official Audio)`, `[320kbps]`, `[FLAC]`, leading track numbers, underscores).
 */
object BatchTitleCleaner {

    private val CLUTTER_PATTERNS = listOf(
        Regex("""\s*[\(\[]\s*official\s+(audio|video|music\s+video|lyric\s+video|visualizer|mv)\s*[\)\]]""", RegexOption.IGNORE_CASE),
        Regex("""\s*[\(\[]\s*(lyrics?|hd|4k|hq|audio|video)\s*[\)\]]""", RegexOption.IGNORE_CASE),
        Regex("""\s*[\(\[]\s*(320\s*kbps|256\s*kbps|192\s*kbps|128\s*kbps|flac|wav|alac|mp3|hi-?res|24\s*bit|16\s*bit)\s*[\)\]]""", RegexOption.IGNORE_CASE),
        Regex("""\s*[\(\[]\s*explicit\s*[\)\]]""", RegexOption.IGNORE_CASE),
        Regex("""\s*\.(flac|mp3|wav|m4a|aac|ogg|opus|alac)\s*$""", RegexOption.IGNORE_CASE)
    )
    private val LEADING_TRACK_NUM = Regex("""^\s*\d{1,3}\s*[-._)]\s+(?=\S)""")
    private val MULTI_SPACE = Regex("""\s{2,}""")

    fun cleanTitle(rawTitle: String, stripLeadingNumber: Boolean = true): Pair<String, List<String>> {
        var working = rawTitle.trim()
        val removed = mutableListOf<String>()

        if (working.contains('_') && !working.contains(' ')) {
            working = working.replace('_', ' ')
            removed.add("underscores")
        }

        CLUTTER_PATTERNS.forEach { regex ->
            val match = regex.find(working)
            if (match != null) {
                removed.add(match.value.trim())
                working = regex.replace(working, "")
            }
        }

        if (stripLeadingNumber) {
            val leadMatch = LEADING_TRACK_NUM.find(working)
            if (leadMatch != null) {
                removed.add(leadMatch.value.trim())
                working = LEADING_TRACK_NUM.replaceFirst(working, "")
            }
        }

        working = MULTI_SPACE.replace(working, " ").trim().trim('-', '_', ' ')
        return (working.ifBlank { rawTitle.trim() }) to removed
    }

    fun scan(tracks: List<AudioTrack>, stripLeadingNumber: Boolean = true): List<TitleCleanupSuggestion> =
        tracks.mapNotNull { track ->
            val (cleaned, removed) = cleanTitle(track.title, stripLeadingNumber)
            if (cleaned != track.title.trim() && cleaned.isNotBlank()) {
                TitleCleanupSuggestion(
                    track = track,
                    originalTitle = track.title,
                    cleanedTitle = cleaned,
                    removedTags = removed
                )
            } else null
        }
}
