package com.example.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

const val MAX_ALBUM_TAGS_PER_ALBUM = 8
const val MAX_ALBUM_TAG_LENGTH = 20
const val MAX_HISTORY_TIMESTAMPS = 200

/**
 * Selectable crossfade gain-envelope curves applied in [com.example.playback.CrossfadeEngine].
 */
@Serializable
enum class CrossfadeCurvePreset(val displayName: String, val subtitle: String) {
    EQUAL_POWER("Equal Power", "Constant perceived loudness"),
    LINEAR("Linear", "Gentle straight fade"),
    SMOOTH_S_CURVE("Smooth S", "Soft edge cosine glide"),
    FAST_DIP("Fast Dip", "Quick DJ-style cut");

    fun outgoingGain(progress: Float): Float {
        val t = progress.coerceIn(0f, 1f)
        return when (this) {
            EQUAL_POWER -> cos(t * PI / 2.0).toFloat()
            LINEAR -> 1f - t
            SMOOTH_S_CURVE -> ((1.0 + cos(t * PI)) * 0.5).toFloat()
            FAST_DIP -> (1f - t) * (1f - t)
        }.coerceIn(0f, 1f)
    }

    fun incomingGain(progress: Float): Float {
        val t = progress.coerceIn(0f, 1f)
        return when (this) {
            EQUAL_POWER -> sin(t * PI / 2.0).toFloat()
            LINEAR -> t
            SMOOTH_S_CURVE -> ((1.0 - cos(t * PI)) * 0.5).toFloat()
            FAST_DIP -> t * t
        }.coerceIn(0f, 1f)
    }

    companion object {
        fun fromStored(raw: String?): CrossfadeCurvePreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EQUAL_POWER
    }
}

/**
 * Live progress state for batch ReplayGain scanning across the local library.
 */
@Immutable
data class BatchReplayGainProgress(
    val isScanning: Boolean = false,
    val completed: Int = 0,
    val total: Int = 0,
    val updatedCount: Int = 0,
    val failedCount: Int = 0,
    val currentTrackTitle: String = "",
    val lastCompletedSummary: String? = null
) {
    val fraction: Float
        get() = if (total <= 0) 0f else (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}

/**
 * History-derived smart mood mix card displayed inside Playlists.
 */
@Immutable
data class HistoryMoodMix(
    val id: String,
    val title: String,
    val subtitle: String,
    val tracks: List<AudioTrack>
)

/**
 * Day-grouped playback history bucket for the Recently Played Timeline sheet.
 */
@Immutable
data class TimelineDaySection(
    val label: String,
    val entries: List<TimelineTrackEntry>
)

@Immutable
data class TimelineTrackEntry(
    val track: AudioTrack,
    val playedAtMs: Long
)

/**
 * Resolved active chapter state for the enhanced audiobook/long-form chapter progress bar.
 */
@Immutable
data class ChapterSegmentState(
    val index: Int,
    val totalChapters: Int,
    val label: String,
    val startMs: Long,
    val endMs: Long,
    val positionInChapterMs: Long,
    val remainingInChapterMs: Long,
    val progressFraction: Float,
    val prevChapterMs: Long?,
    val nextChapterMs: Long?
)

object AlbumTagPresets {
    val defaults: List<String> = listOf(
        "Reference",
        "Late Night",
        "Focus",
        "Chill",
        "Workout",
        "Vinyl Rip",
        "Live",
        "Study"
    )

    fun normalizeTag(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_ALBUM_TAG_LENGTH)

    fun sanitizeMap(raw: Map<String, List<String>>): Map<String, List<String>> =
        raw.mapValues { (_, tags) ->
            tags.map(::normalizeTag)
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }
                .take(MAX_ALBUM_TAGS_PER_ALBUM)
        }.filterValues { it.isNotEmpty() }
}

/**
 * Derives up to 4 personalized mood mixes offline purely from local listening metadata & history.
 */
fun computeHistoryMoodMixes(
    allTracks: List<AudioTrack>,
    annotations: Map<String, TrackAnnotation> = emptyMap(),
    maxTracksPerMix: Int = 25
): List<HistoryMoodMix> {
    if (allTracks.isEmpty()) return emptyList()

    val mixes = mutableListOf<HistoryMoodMix>()

    val highRotation = allTracks
        .filter { it.playCount >= 2 || it.isFavorite }
        .sortedWith(compareByDescending<AudioTrack> { it.playCount }.thenByDescending { it.isFavorite })
        .take(maxTracksPerMix)
    if (highRotation.isNotEmpty()) {
        mixes += HistoryMoodMix(
            id = "history_high_rotation",
            title = "Heavy Rotation",
            subtitle = "Top plays & favorites",
            tracks = highRotation
        )
    }

    val windDown = allTracks
        .filter { track ->
            val tags = annotations[track.id]?.moodTags.orEmpty()
            track.durationMs >= 210_000L || tags.any {
                it.contains("chill", true) || it.contains("night", true) ||
                    it.contains("calm", true) || it.contains("ambient", true)
            }
        }
        .sortedByDescending { it.durationMs }
        .take(maxTracksPerMix)
    if (windDown.isNotEmpty()) {
        mixes += HistoryMoodMix(
            id = "history_evening_wind_down",
            title = "Evening Wind-Down",
            subtitle = "Long & mellow cuts",
            tracks = windDown
        )
    }

    val deepFocus = allTracks
        .filter { it.isLossless || (it.bitrateKbps ?: 0) >= 320 }
        .sortedWith(compareByDescending<AudioTrack> { it.isLossless }.thenByDescending { it.bitrateKbps ?: 0 })
        .take(maxTracksPerMix)
    if (deepFocus.isNotEmpty()) {
        mixes += HistoryMoodMix(
            id = "history_deep_focus",
            title = "Studio Clarity",
            subtitle = "Lossless & 320k+ picks",
            tracks = deepFocus
        )
    }

    val rediscover = allTracks
        .filter { it.playCount == 0 }
        .sortedByDescending { it.dateAddedSec }
        .take(maxTracksPerMix)
    if (rediscover.isNotEmpty()) {
        mixes += HistoryMoodMix(
            id = "history_rediscover",
            title = "Fresh Rediscoveries",
            subtitle = "Unplayed library gems",
            tracks = rediscover
        )
    }

    return mixes
}

/**
 * Groups recently played tracks into day buckets (*Today*, *Yesterday*, *This Week*, *Earlier*).
 */
fun groupHistoryByDay(
    allTracks: List<AudioTrack>,
    historyTimestamps: Map<String, Long>,
    nowMs: Long = System.currentTimeMillis()
): List<TimelineDaySection> {
    if (historyTimestamps.isEmpty() || allTracks.isEmpty()) return emptyList()
    val trackById = allTracks.associateBy { it.id }
    val dayMs = 86_400_000L
    val startOfToday = (nowMs / dayMs) * dayMs
    val startOfYesterday = startOfToday - dayMs
    val startOfWeek = startOfToday - (6L * dayMs)

    val sortedEntries = historyTimestamps.entries
        .mapNotNull { (id, ts) -> trackById[id]?.let { TimelineTrackEntry(it, ts) } }
        .sortedByDescending { it.playedAtMs }

    val buckets = linkedMapOf<String, MutableList<TimelineTrackEntry>>()
    sortedEntries.forEach { entry ->
        val label = when {
            entry.playedAtMs >= startOfToday -> "Today"
            entry.playedAtMs >= startOfYesterday -> "Yesterday"
            entry.playedAtMs >= startOfWeek -> "This Week"
            else -> "Earlier"
        }
        buckets.getOrPut(label) { mutableListOf() }.add(entry)
    }
    return buckets.map { (label, list) -> TimelineDaySection(label, list) }
}

/**
 * Resolves the active chapter segment for long-form tracks / audiobooks using track bookmarks.
 */
fun resolveActiveChapter(
    durationMs: Long,
    positionMs: Long,
    bookmarks: List<TrackBookmark>
): ChapterSegmentState? {
    if (durationMs <= 0L) return null
    val sorted = bookmarks
        .filter { it.positionMs in 0L until durationMs }
        .sortedBy { it.positionMs }
        .distinctBy { it.positionMs }
    if (sorted.isEmpty()) return null

    val safePos = positionMs.coerceIn(0L, durationMs)
    val starts = buildList {
        if (sorted.first().positionMs > 1_000L) {
            add(0L to "Intro")
        }
        sorted.forEach { bm ->
            add(bm.positionMs to bm.label.ifBlank { "Chapter" })
        }
    }
    val activeIdx = starts.indexOfLast { (start, _) -> safePos >= start }.coerceAtLeast(0)
    val (startMs, label) = starts[activeIdx]
    val endMs = starts.getOrNull(activeIdx + 1)?.first ?: durationMs
    val span = (endMs - startMs).coerceAtLeast(1L)
    val inChapter = (safePos - startMs).coerceIn(0L, span)
    val remaining = (endMs - safePos).coerceAtLeast(0L)

    return ChapterSegmentState(
        index = activeIdx + 1,
        totalChapters = starts.size,
        label = label,
        startMs = startMs,
        endMs = endMs,
        positionInChapterMs = inChapter,
        remainingInChapterMs = remaining,
        progressFraction = (inChapter.toFloat() / span.toFloat()).coerceIn(0f, 1f),
        prevChapterMs = starts.getOrNull(activeIdx - 1)?.first,
        nextChapterMs = starts.getOrNull(activeIdx + 1)?.first
    )
}
