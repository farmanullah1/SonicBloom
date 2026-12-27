package com.example.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

const val MAX_PLAYLIST_OVERRIDES = 100
const val MAX_TRACK_LINER_NOTES = 500
const val MAX_LINER_NOTE_LENGTH = 600

/**
 * Per-playlist playback overrides applied automatically when launching playback from that playlist.
 */
@Immutable
@Serializable
data class PlaylistPlaybackOverride(
    val crossfadeSeconds: Int? = null,
    val playbackSpeed: Float? = null
) {
    val isDefault: Boolean
        get() = crossfadeSeconds == null && playbackSpeed == null

    fun sanitized(): PlaylistPlaybackOverride = copy(
        crossfadeSeconds = crossfadeSeconds?.coerceIn(0, 12),
        playbackSpeed = playbackSpeed?.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.0f)
    )
}

/**
 * Ready-to-use Smart Mix template offered inside Playlists for one-tap creation.
 */
@Immutable
data class SmartMixTemplate(
    val id: String,
    val name: String,
    val description: String,
    val ruleSet: SmartPlaylistRuleSet
) {
    companion object {
        val defaults: List<SmartMixTemplate> = listOf(
            SmartMixTemplate(
                id = "late_night_chill",
                name = "Late Night Chill",
                description = "Chill or Late Night mood tracks",
                ruleSet = SmartPlaylistRuleSet(
                    matchAll = false,
                    rules = listOf(
                        SmartPlaylistRule(SmartRuleField.MOOD_CONTAINS, "Late Night"),
                        SmartPlaylistRule(SmartRuleField.MOOD_CONTAINS, "Chill")
                    )
                )
            ),
            SmartMixTemplate(
                id = "lossless_showcase",
                name = "Lossless Showcase",
                description = "FLAC, WAV & ALAC tracks only",
                ruleSet = SmartPlaylistRuleSet(
                    matchAll = true,
                    rules = listOf(
                        SmartPlaylistRule(SmartRuleField.LOSSLESS_ONLY, "true")
                    )
                )
            ),
            SmartMixTemplate(
                id = "forgotten_gems",
                name = "Forgotten Gems",
                description = "Rated 4+ stars with 2 or fewer plays",
                ruleSet = SmartPlaylistRuleSet(
                    matchAll = true,
                    rules = listOf(
                        SmartPlaylistRule(SmartRuleField.RATING_AT_LEAST, "4"),
                        SmartPlaylistRule(SmartRuleField.MAX_PLAYS, "2")
                    )
                )
            ),
            SmartMixTemplate(
                id = "favorite_focus",
                name = "Focus & Acoustic",
                description = "Focus, Acoustic, or Ambient sessions",
                ruleSet = SmartPlaylistRuleSet(
                    matchAll = false,
                    rules = listOf(
                        SmartPlaylistRule(SmartRuleField.MOOD_CONTAINS, "Focus"),
                        SmartPlaylistRule(SmartRuleField.MOOD_CONTAINS, "Acoustic"),
                        SmartPlaylistRule(SmartRuleField.GENRE_CONTAINS, "Ambient")
                    )
                )
            )
        )
    }
}

@Immutable
data class FormatStorageBucket(
    val formatLabel: String,
    val trackCount: Int,
    val totalBytes: Long
)

@Immutable
data class LibraryStorageStats(
    val totalTracks: Int = 0,
    val totalBytes: Long = 0L,
    val totalDurationMs: Long = 0L,
    val losslessTracks: Int = 0,
    val losslessBytes: Long = 0L,
    val avgBitrateKbps: Int = 0,
    val formatBuckets: List<FormatStorageBucket> = emptyList()
) {
    val lossyTracks: Int get() = (totalTracks - losslessTracks).coerceAtLeast(0)
    val losslessFraction: Float get() = if (totalTracks > 0) losslessTracks.toFloat() / totalTracks.toFloat() else 0f
}

/**
 * Computes storage, duration, lossless share, and codec breakdown across the scanned library.
 */
fun computeLibraryStorageStats(tracks: List<AudioTrack>): LibraryStorageStats {
    if (tracks.isEmpty()) return LibraryStorageStats()
    var totalBytes = 0L
    var totalDuration = 0L
    var losslessCount = 0
    var losslessBytes = 0L
    var bitrateSum = 0L
    var bitrateCount = 0
    val buckets = linkedMapOf<String, Pair<Int, Long>>()

    for (t in tracks) {
        val bytes = t.sizeBytes.coerceAtLeast(0L)
        totalBytes += bytes
        totalDuration += t.durationMs.coerceAtLeast(0L)
        if (t.isLossless) {
            losslessCount++
            losslessBytes += bytes
        }
        val br = t.bitrateKbps ?: 0
        if (br > 0) {
            bitrateSum += br
            bitrateCount++
        }
        val fmt = t.codecShortName.uppercase().ifBlank { "OTHER" }
        val prev = buckets[fmt]
        buckets[fmt] = if (prev == null) 1 to bytes else (prev.first + 1) to (prev.second + bytes)
    }

    val sortedBuckets = buckets.entries
        .map { FormatStorageBucket(it.key, it.value.first, it.value.second) }
        .sortedByDescending { it.totalBytes }
        .take(5)

    return LibraryStorageStats(
        totalTracks = tracks.size,
        totalBytes = totalBytes,
        totalDurationMs = totalDuration,
        losslessTracks = losslessCount,
        losslessBytes = losslessBytes,
        avgBitrateKbps = if (bitrateCount > 0) (bitrateSum / bitrateCount).toInt() else 0,
        formatBuckets = sortedBuckets
    )
}
