package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

@Immutable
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

@Immutable
data class AlbumSummary(
    val key: String,
    val title: String,
    val artist: String,
    val albumArtUri: String?,
    val trackCount: Int,
    val totalDurationMs: Long,
    val year: Int = 0
)

@Immutable
data class ArtistSummary(
    val name: String,
    val trackCount: Int,
    val albumCount: Int,
    val coverArtUri: String?
)

@Immutable
data class FolderSummary(
    val name: String,
    val trackCount: Int,
    val totalDurationMs: Long
)

@Immutable
data class GenreSummary(
    val name: String,
    val trackCount: Int,
    val totalDurationMs: Long,
    val coverArtUri: String?
)

@Immutable
data class FormatStat(
    val format: String,
    val trackCount: Int,
    val fraction: Float
)

@Immutable
data class ArtistPlayStat(
    val artist: String,
    val totalPlays: Int,
    val trackCount: Int
)

@Immutable
data class ListeningHeatmapDay(
    val epochDay: Long,
    val playCount: Int,
    val listeningMs: Long
)

@Immutable
data class WeeklyListeningBar(
    val dayLabel: String,
    val epochDay: Long,
    val minutes: Int
)

@Immutable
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

@Immutable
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

@Immutable
data class TrackBookmark(
    val id: Long,
    val trackId: String,
    val positionMs: Long,
    val label: String,
    val createdAt: Long
)

@Immutable
data class AudioMeterSnapshot(
    val leftLevel: Float = 0f,
    val rightLevel: Float = 0f,
    val spectrumBands: List<Float> = List(16) { 0f },
    val peakDb: Float = -60f,
    val isClipping: Boolean = false
)

@Immutable
data class DuplicateGroup(
    val key: String,
    val reason: String,
    val tracks: List<AudioTrack>
)

@Immutable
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

@Immutable
data class LyricsLine(
    val timestampMs: Long?,
    val text: String
)

@Immutable
data class TrackLyrics(
    val trackId: String,
    val lines: List<LyricsLine>,
    val isSynced: Boolean,
    val sourceLabel: String,
    val offsetMs: Int = 0
)

@Immutable
data class DynamicTrackColors(
    val accentColor: Color? = null,
    val surfaceTint: Color? = null
)

@Immutable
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

@Immutable
data class DeviceRouteInfo(
    val route: AudioOutputRoute = AudioOutputRoute.SPEAKER,
    val deviceLabel: String = "Phone Speaker"
)

@Immutable
data class DeviceEqProfile(
    val route: AudioOutputRoute,
    val dspBandLevelsMb: List<Int> = List(10) { 0 },
    val preampDb: Float = 0f,
    val stereoWidth: Float = 1.0f,
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val monoDownmix: Boolean = false,
    val autoEqProfileName: String? = null
)

@Immutable
data class BluetoothDeviceEqBinding(
    val deviceKey: String,
    val displayName: String,
    val autoEqProfileName: String? = null,
    val dspBandLevelsMb: List<Int> = List(10) { 0 },
    val preampDb: Float = 0f,
    val stereoWidth: Float = 1.0f,
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val monoDownmix: Boolean = false,
    val updatedAt: Long = 0L
) {
    companion object {
        fun normalizeDeviceKey(rawLabel: String?): String =
            rawLabel.orEmpty().trim().lowercase().replace(Regex("\\s+"), " ")
    }
}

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

@Immutable
@Serializable
data class SmartPlaylistRule(
    val field: SmartRuleField,
    val value: String = ""
)

@Immutable
@Serializable
data class SmartPlaylistRuleSet(
    val matchAll: Boolean = true,
    val rules: List<SmartPlaylistRule> = emptyList()
)

@Immutable
data class CustomSmartPlaylist(
    val id: Long,
    val name: String,
    val ruleSet: SmartPlaylistRuleSet,
    val trackIds: List<String>,
    val coverArtUri: String?
)

@Immutable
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

@Immutable
@Serializable
data class HomeSectionConfig(
    val key: String,
    val visible: Boolean = true
)

fun defaultHomeLayout(): List<HomeSectionConfig> = HomeSectionKey.entries.map {
    HomeSectionConfig(key = it.name, visible = true)
}

@Immutable
data class CustomEqPreset(
    val name: String,
    val bandLevelsMb: List<Int>,
    val bassBoostStrength: Int,
    val virtualizerStrength: Int
)

@Immutable
data class EqualizerBandUi(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int
)

@Keep
@Serializable
enum class AutoEqFilterType {
    PEAKING,
    LOW_SHELF,
    HIGH_SHELF
}

@Immutable
@Serializable
data class AutoEqFilterSpec(
    val enabled: Boolean = true,
    val type: AutoEqFilterType = AutoEqFilterType.PEAKING,
    val freqHz: Float,
    val gainDb: Float,
    val q: Float = 1.41f
)

@Immutable
data class AutoEqProfile(
    val name: String,
    val sourceFormat: String = "ParametricEQ",
    val preampDb: Float = 0f,
    val filters: List<AutoEqFilterSpec> = emptyList()
)

@Immutable
data class AutoEqProfileSummary(
    val name: String,
    val preampDb: Float,
    val filterCount: Int
)

@Immutable
data class TrackAnnotation(
    val trackId: String,
    val rating: Int = 0,
    val moodTags: List<String> = emptyList(),
    val resumePositionMs: Long = 0L,
    val updatedAt: Long = 0L
)

fun AudioTrack.withAnnotation(annotation: TrackAnnotation?): AudioTrack {
    if (annotation == null) return this
    return copy(
        rating = annotation.rating.coerceIn(0, 5),
        moodTags = annotation.moodTags,
        resumePositionMs = annotation.resumePositionMs.coerceAtLeast(0L)
    )
}

@Immutable
data class QueueSnapshotSummary(
    val id: Long,
    val name: String,
    val trackIds: List<String>,
    val pinnedTrackIds: Set<String> = emptySet(),
    val currentIndex: Int = 0,
    val trackCount: Int = trackIds.size,
    val updatedAt: Long = 0L
)

@Immutable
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
    val autoEqProfiles: List<AutoEqProfileSummary> = emptyList(),
    val activeAutoEqProfileName: String? = null,
    val autoEqPreampDb: Float = 0f,
    val activeOutputDeviceLabel: String = AudioOutputRoute.SPEAKER.displayName,
    val routeAutoEqBindings: Map<AudioOutputRoute, String> = emptyMap(),
    val bluetoothEqBindings: List<BluetoothDeviceEqBinding> = emptyList(),
    val statusMessage: String? = null
)

@Immutable
data class SleepTimerState(
    val remainingMs: Long = 0L,
    val stopAfterCurrentTrack: Boolean = false,
    val fadeOutEnabled: Boolean = true,
    val autoBookmarkOnSleep: Boolean = false
) {
    val isActive: Boolean
        get() = remainingMs > 0L || stopAfterCurrentTrack
}

@Immutable
data class CrossfadePreviewState(
    val isActive: Boolean = false,
    val incomingTrackId: String? = null,
    val incomingTitle: String = "",
    val incomingAmplitudes: List<Float> = emptyList(),
    val progress: Float = 0f,
    val remainingMs: Long = 0L
)

@Immutable
data class ReplayGainScanState(
    val isScanning: Boolean = false,
    val scannedCount: Int = 0,
    val totalCount: Int = 0,
    val currentTrackTitle: String = "",
    val embedTags: Boolean = false,
    val lastSummary: String? = null
)

@Immutable
data class PlaylistUndoSnapshot(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val orderedTrackIds: List<String>
)

@Immutable
data class CustomEqPresetUndoSnapshot(
    val name: String,
    val bandLevelsCsv: String,
    val bassBoostStrength: Int,
    val virtualizerStrength: Int,
    val createdAt: Long
)

