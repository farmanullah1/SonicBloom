package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

data class AudioTrack(
    val id: String,
    val contentUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val albumArtUri: String?,
    val folderName: String,
    val mimeType: String,
    val bitrateKbps: Int?,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val isImported: Boolean = false,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val isMetadataOverridden: Boolean = false,
    val genre: String = "",
    val trackNumber: Int = 0,
    val discNumber: Int = 1,
    val year: Int = 0,
    val sampleRateHz: Int? = null,
    val channelCount: Int? = null,
    val replayGainDb: Float? = null,
    val hasCustomArtwork: Boolean = false,
    val rating: Int = 0,
    val moodTags: List<String> = emptyList(),
    val resumePositionMs: Long = 0L,
    val relativeFolderPath: String = folderName
) {
    val isMp3: Boolean
        get() = mimeType.contains("mpeg", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true)

    val isLossless: Boolean
        get() = mimeType.contains("flac", ignoreCase = true) || mimeType.contains("wav", ignoreCase = true)

    val codecShortName: String
        get() = when {
            isMp3 -> "MP3"
            mimeType.contains("flac", ignoreCase = true) -> "FLAC"
            mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("m4a", ignoreCase = true) || mimeType.contains("aac", ignoreCase = true) -> "AAC"
            mimeType.contains("wav", ignoreCase = true) -> "WAV"
            mimeType.contains("ogg", ignoreCase = true) || mimeType.contains("opus", ignoreCase = true) -> "OGG"
            else -> "AUDIO"
        }

    val sampleRateLabel: String?
        get() = sampleRateHz?.takeIf { it > 0 }?.let { hz ->
            val khz = hz / 1000f
            if (khz % 1f == 0f) "${khz.toInt()} kHz"
            else String.format(java.util.Locale.US, "%.1f kHz", khz)
        }

    val channelLayoutLabel: String?
        get() = when (channelCount) {
            1 -> "Mono"
            2 -> "Stereo"
            null, 0 -> null
            else -> "${channelCount}ch"
        }

    val trackAndDiscBadge: String?
        get() = when {
            trackNumber <= 0 -> null
            discNumber > 1 -> "D$discNumber · ${trackNumber.toString().padStart(2, '0')}"
            else -> trackNumber.toString().padStart(2, '0')
        }

    val formatLabel: String
        get() {
            val parts = buildList {
                add(codecShortName)
                if (bitrateKbps != null && bitrateKbps > 0) {
                    add("$bitrateKbps kbps")
                }
                sampleRateLabel?.let { add(it) }
            }
            return parts.joinToString(" • ")
        }
}

data class AlbumSummary(
    val key: String,
    val title: String,
    val artist: String,
    val albumArtUri: String?,
    val trackCount: Int,
    val totalDurationMs: Long,
    val year: Int = 0
)

data class ArtistSummary(
    val name: String,
    val trackCount: Int,
    val albumCount: Int,
    val coverArtUri: String?
)

data class FolderSummary(
    val name: String,
    val trackCount: Int,
    val totalDurationMs: Long
)

data class GenreSummary(
    val name: String,
    val trackCount: Int,
    val totalDurationMs: Long,
    val coverArtUri: String?
)

data class FormatStat(
    val format: String,
    val trackCount: Int,
    val fraction: Float
)

data class ArtistPlayStat(
    val artist: String,
    val totalPlays: Int,
    val trackCount: Int
)

data class ListeningHeatmapDay(
    val epochDay: Long,
    val playCount: Int,
    val listeningMs: Long
)

data class WeeklyListeningBar(
    val dayLabel: String,
    val epochDay: Long,
    val minutes: Int
)

data class ListeningInsights(
    val totalPlays: Int = 0,
    val totalListeningMs: Long = 0L,
    val topTracks: List<AudioTrack> = emptyList(),
    val topArtists: List<ArtistPlayStat> = emptyList(),
    val formatBreakdown: List<FormatStat> = emptyList(),
    val dominantFormat: String = "AUDIO",
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val heatmapDays: List<ListeningHeatmapDay> = emptyList(),
    val weeklyBars: List<WeeklyListeningBar> = emptyList()
)

data class PlaylistInfo(
    val id: Long,
    val name: String,
    val trackIds: List<String>,
    val coverArtUri: String?
)

@Keep
@Serializable
enum class SmartPlaylistType {
    LIKED,
    MOST_PLAYED,
    RECENTLY_ADDED,
    LOSSLESS_VAULT,
    UNPLAYED_GEMS
}

enum class TrackSortOption {
    TITLE,
    ARTIST,
    DURATION,
    RECENT,
    PLAYS
}

enum class TrackFilterOption {
    ALL,
    FAVORITES,
    MP3,
    LOSSLESS,
    IMPORTED
}

enum class BrowseTab {
    ALBUMS,
    ARTISTS,
    FOLDERS,
    GENRES
}

enum class RepeatModeOption {
    OFF,
    ALL,
    ONE
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class StudioAccentPreset(val displayName: String) {
    CORAL("Electric Coral"),
    TEAL("Sage Teal"),
    AMBER("Amber Gold"),
    COBALT("Cobalt Studio"),
    VIOLET("Ultraviolet"),
    CRIMSON("Crimson Vinyl")
}

enum class ArtworkStageMode(val label: String) {
    COVER("Cover"),
    VINYL("Vinyl"),
    SPECTRUM("Spectrum")
}

data class TrackBookmark(
    val id: Long,
    val trackId: String,
    val positionMs: Long,
    val label: String,
    val createdAt: Long
)

data class AudioMeterSnapshot(
    val leftLevel: Float = 0f,
    val rightLevel: Float = 0f,
    val spectrumBands: List<Float> = List(16) { 0f }
)

data class DuplicateGroup(
    val key: String,
    val reason: String,
    val tracks: List<AudioTrack>
)

data class GlobalSearchResults(
    val query: String = "",
    val tracks: List<AudioTrack> = emptyList(),
    val albums: List<AlbumSummary> = emptyList(),
    val artists: List<ArtistSummary> = emptyList(),
    val genres: List<GenreSummary> = emptyList(),
    val playlists: List<PlaylistInfo> = emptyList()
) {
    val isEmpty: Boolean
        get() = tracks.isEmpty() && albums.isEmpty() && artists.isEmpty() && genres.isEmpty() && playlists.isEmpty()
}

data class LyricsLine(
    val timestampMs: Long?,
    val text: String
)

data class TrackLyrics(
    val trackId: String,
    val lines: List<LyricsLine>,
    val isSynced: Boolean,
    val sourceLabel: String,
    val offsetMs: Int = 0
)

data class DynamicTrackColors(
    val accentColor: Color? = null,
    val surfaceTint: Color? = null
)

data class WaveformData(
    val trackId: String = "",
    val amplitudes: List<Float> = emptyList(),
    val isRealPcm: Boolean = false,
    val suggestedGainDb: Float = 0f,
    val replayGainDb: Float? = null,
    val sampleRateHz: Int? = null,
    val channelCount: Int? = null,
    val albumReplayGainDb: Float? = null
)

val STUDIO_10_BAND_FREQS_HZ = listOf(
    31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000
)

fun default10BandEq(): List<EqualizerBandUi> = STUDIO_10_BAND_FREQS_HZ.mapIndexed { idx, freq ->
    EqualizerBandUi(index = idx, centerFreqHz = freq, levelMb = 0)
}

enum class AudioOutputRoute(val displayName: String) {
    SPEAKER("Phone Speaker"),
    WIRED("Wired / USB"),
    BLUETOOTH("Bluetooth")
}

data class DeviceRouteInfo(
    val route: AudioOutputRoute = AudioOutputRoute.SPEAKER,
    val deviceLabel: String = "Phone Speaker"
)

data class DeviceEqProfile(
    val route: AudioOutputRoute,
    val dspBandLevelsMb: List<Int> = List(10) { 0 },
    val preampDb: Float = 0f,
    val stereoWidth: Float = 1.0f,
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val monoDownmix: Boolean = false
)

@Keep
@Serializable
enum class SmartRuleField(val label: String) {
    RATING_AT_LEAST("Min Star Rating"),
    LOSSLESS_ONLY("Lossless Audio Only"),
    GENRE_CONTAINS("Genre Contains"),
    MOOD_CONTAINS("Mood Tag"),
    ARTIST_CONTAINS("Artist Contains"),
    YEAR_AT_LEAST("Release Year >="),
    YEAR_RANGE("Release Year Range"),
    ADDED_WITHIN_DAYS("Added Within (Days)"),
    BITRATE_AT_LEAST("Min Bitrate (kbps)"),
    NEVER_PLAYED("Never Played"),
    MIN_PLAYS("Minimum Plays"),
    MAX_PLAYS("Maximum Plays"),
    MIN_DURATION_MIN("Min Length (min)")
}

@Serializable
data class SmartPlaylistRule(
    val field: SmartRuleField,
    val value: String = ""
)

@Serializable
data class SmartPlaylistRuleSet(
    val matchAll: Boolean = true,
    val rules: List<SmartPlaylistRule> = emptyList()
)

data class CustomSmartPlaylist(
    val id: Long,
    val name: String,
    val ruleSet: SmartPlaylistRuleSet,
    val trackIds: List<String>,
    val coverArtUri: String?
)

data class FolderTreeNode(
    val name: String,
    val fullPath: String,
    val directTrackCount: Int,
    val totalTrackCount: Int,
    val childFolders: List<FolderTreeNode>,
    val tracks: List<AudioTrack>
)

enum class HomeSectionKey(val displayName: String) {
    QUICK_RESUME("Continue Listening"),
    INSIGHTS("Listening Insights"),
    QUICK_ACTIONS("Quick Actions"),
    SMART_MIXES("Smart Mixes"),
    RECENTLY_PLAYED("Recently Played"),
    FAVORITES_MIX("Favorites Mix"),
    FOLDERS("Audio Folders")
}

@Serializable
data class HomeSectionConfig(
    val key: String,
    val visible: Boolean = true
)

fun defaultHomeLayout(): List<HomeSectionConfig> = HomeSectionKey.entries.map {
    HomeSectionConfig(key = it.name, visible = true)
}

data class CustomEqPreset(
    val name: String,
    val bandLevelsMb: List<Int>,
    val bassBoostStrength: Int,
    val virtualizerStrength: Int
)

data class EqualizerBandUi(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int
)

data class EqualizerState(
    val isAvailable: Boolean = false,
    val isEnabled: Boolean = false,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bands: List<EqualizerBandUi> = emptyList(),
    val dspBands: List<EqualizerBandUi> = default10BandEq(),
    val stereoWidth: Float = 1.0f,
    val activeOutputRoute: AudioOutputRoute = AudioOutputRoute.SPEAKER,
    val autoSwitchByOutput: Boolean = true,
    val activePreset: String = "Flat",
    val bassBoostStrength: Int = 0,
    val virtualizerAvailable: Boolean = false,
    val virtualizerStrength: Int = 0,
    val normalizationAvailable: Boolean = true,
    val customPresets: List<String> = emptyList(),
    val statusMessage: String? = null
)

data class SleepTimerState(
    val remainingMs: Long = 0L,
    val stopAfterCurrentTrack: Boolean = false,
    val fadeOutEnabled: Boolean = true,
    val autoBookmarkOnSleep: Boolean = false
) {
    val isActive: Boolean
        get() = remainingMs > 0L || stopAfterCurrentTrack
}
