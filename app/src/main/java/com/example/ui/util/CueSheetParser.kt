package com.example.ui.util

import com.example.data.model.TrackBookmark

/**
 * Parsed chapter entry from a standard `.cue` sheet (CD frames at 75 fps).
 */
data class CueChapter(
    val indexNumber: Int,
    val title: String,
    val performer: String = "",
    val positionMs: Long,
    val note: String = ""
) {
    val displayLabel: String
        get() = if (performer.isNotBlank() && !title.contains(performer, ignoreCase = true)) {
            "$performer — $title"
        } else {
            title
        }
}

object CueSheetParser {

    private val TRACK_REGEX = Regex("""^TRACK\s+(\d+)\s+\S+""", RegexOption.IGNORE_CASE)
    private val TITLE_REGEX = Regex("""^TITLE\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val PERFORMER_REGEX = Regex("""^PERFORMER\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val NOTE_REGEX = Regex("""^REM\s+NOTE\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val INDEX_01_REGEX = Regex("""^INDEX\s+0?1\s+(\d+):(\d{2}):(\d{2})$""", RegexOption.IGNORE_CASE)

    /** Converts `MM:SS:FF` (75 frames per second) into milliseconds. */
    fun cueTimestampToMs(minutes: Int, seconds: Int, frames: Int): Long {
        val safeMin = minutes.coerceAtLeast(0).toLong()
        val safeSec = seconds.coerceIn(0, 59).toLong()
        val safeFrames = frames.coerceIn(0, 74).toLong()
        return ((safeMin * 60L + safeSec) * 1000L) + ((safeFrames * 1000L) / 75L)
    }

    /** Converts milliseconds into standard CD `.cue` `MM:SS:FF` timestamp (75 fps). */
    fun msToCueTimestamp(positionMs: Long): String {
        val safeMs = positionMs.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val frames = (((safeMs % 1000L) * 75L) / 1000L).coerceIn(0L, 74L)
        return String.format(java.util.Locale.US, "%02d:%02d:%02d", minutes, seconds, frames)
    }

    /** Parses a `.cue` sheet into chronologically sorted [CueChapter] entries. */
    fun parse(rawCueText: String): List<CueChapter> {
        if (rawCueText.isBlank()) return emptyList()
        val chapters = mutableListOf<CueChapter>()
        var currentTrackNum: Int? = null
        var currentTitle: String? = null
        var currentPerformer: String? = null
        var currentNote: String? = null
        var currentIndexMs: Long? = null

        fun flushTrack() {
            val num = currentTrackNum ?: return
            val pos = currentIndexMs ?: return
            val label = currentTitle?.takeIf { it.isNotBlank() } ?: "Chapter $num"
            chapters.add(
                CueChapter(
                    indexNumber = num,
                    title = label,
                    performer = currentPerformer.orEmpty(),
                    positionMs = pos,
                    note = currentNote.orEmpty()
                )
            )
            currentTrackNum = null
            currentTitle = null
            currentPerformer = null
            currentNote = null
            currentIndexMs = null
        }

        val cleanedText = rawCueText.removePrefix("\uFEFF")
        for (rawLine in cleanedText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            TRACK_REGEX.matchEntire(line)?.let { match ->
                flushTrack()
                currentTrackNum = match.groupValues[1].toIntOrNull() ?: (chapters.size + 1)
                return@let
            }
            if (currentTrackNum == null) continue
            TITLE_REGEX.matchEntire(line)?.let { match ->
                currentTitle = unquoteCueValue(match.groupValues[1])
                return@let
            }
            PERFORMER_REGEX.matchEntire(line)?.let { match ->
                currentPerformer = unquoteCueValue(match.groupValues[1])
                return@let
            }
            NOTE_REGEX.matchEntire(line)?.let { match ->
                currentNote = unquoteCueValue(match.groupValues[1])
                return@let
            }
            INDEX_01_REGEX.matchEntire(line)?.let { match ->
                val min = match.groupValues[1].toIntOrNull() ?: 0
                val sec = match.groupValues[2].toIntOrNull() ?: 0
                val frames = match.groupValues[3].toIntOrNull() ?: 0
                currentIndexMs = cueTimestampToMs(min, sec, frames)
            }
        }
        flushTrack()
        return chapters.sortedBy { it.positionMs }
    }

    /** Exports sorted [TrackBookmark] markers and optional notes into a standard `.cue` sheet. */
    fun exportCueSheet(
        title: String,
        audioFileName: String,
        bookmarks: List<TrackBookmark>,
        notesByKey: Map<String, String> = emptyMap()
    ): String {
        val safeTitle = sanitizeCueField(title.ifBlank { "SonicBloom Mix" })
        val safeFile = sanitizeCueField(audioFileName.ifBlank { "audio.flac" })
        val sorted = bookmarks.sortedBy { it.positionMs }
        return buildString {
            appendLine("REM COMMENT \"Exported by SonicBloom\"")
            appendLine("TITLE \"$safeTitle\"")
            appendLine("FILE \"$safeFile\" WAVE")
            sorted.forEachIndexed { idx, bm ->
                val trackNum = String.format(java.util.Locale.US, "%02d", idx + 1)
                val label = sanitizeCueField(bm.label.ifBlank { "Chapter ${idx + 1}" })
                appendLine("  TRACK $trackNum AUDIO")
                appendLine("    TITLE \"$label\"")
                val note = notesByKey[com.example.data.model.bookmarkNoteKey(bm.trackId, bm.positionMs)].orEmpty().trim()
                if (note.isNotEmpty()) {
                    appendLine("    REM NOTE \"${sanitizeCueField(note)}\"")
                }
                appendLine("    INDEX 01 ${msToCueTimestamp(bm.positionMs)}")
            }
        }
    }

    private fun sanitizeCueField(raw: String): String =
        raw.replace("\"", "'").replace('\r', ' ').replace('\n', ' ').trim()

    private fun unquoteCueValue(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.length >= 2 && trimmed.startsWith('"') && trimmed.endsWith('"')) {
            trimmed.substring(1, trimmed.length - 1).trim()
        } else {
            trimmed
        }
    }
}

/**
 * Pure navigation helpers over sorted [TrackBookmark] chapter markers.
 */
object ChapterNavigator {
    private const val PREVIOUS_RESTART_THRESHOLD_MS = 2_500L

    fun activeChapterIndex(bookmarks: List<TrackBookmark>, positionMs: Long): Int {
        if (bookmarks.isEmpty()) return -1
        val sorted = bookmarks.sortedBy { it.positionMs }
        var match = -1
        for (i in sorted.indices) {
            if (sorted[i].positionMs <= positionMs) match = i else break
        }
        return match
    }

    fun previousChapterTargetMs(bookmarks: List<TrackBookmark>, positionMs: Long): Long? {
        if (bookmarks.isEmpty()) return null
        val sorted = bookmarks.sortedBy { it.positionMs }
        val activeIdx = activeChapterIndex(sorted, positionMs)
        return when {
            activeIdx < 0 -> 0L
            positionMs - sorted[activeIdx].positionMs > PREVIOUS_RESTART_THRESHOLD_MS -> sorted[activeIdx].positionMs
            activeIdx > 0 -> sorted[activeIdx - 1].positionMs
            else -> 0L
        }
    }

    fun nextChapterTargetMs(bookmarks: List<TrackBookmark>, positionMs: Long): Long? {
        if (bookmarks.isEmpty()) return null
        val sorted = bookmarks.sortedBy { it.positionMs }
        return sorted.firstOrNull { it.positionMs > positionMs + 250L }?.positionMs
    }
}
