package com.example.ui.util

import com.example.data.local.CustomEqPresetEntity
import com.example.data.local.CustomSmartPlaylistEntity
import com.example.data.local.DailyListeningStatEntity
import com.example.data.local.DeviceEqProfileEntity
import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.TrackAnnotationEntity
import com.example.data.local.TrackBookmarkEntity
import com.example.data.local.TrackLyricsEntity
import com.example.data.local.TrackMetadataOverrideEntity
import com.example.data.model.BackupPreviewSummary
import com.example.data.model.Phase25BackupCustomizations
import com.example.data.model.Phase26StudioConfig
import com.example.data.model.PlaylistPlaybackOverride
import com.example.data.model.SavedAbLoop
import com.example.data.model.ThemePresetBundle
import com.example.data.model.TrackAudioMemory
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupPlaylistEntry(
    val name: String,
    val trackIds: List<String>
)

@Serializable
data class BackupPlayHistoryEntry(
    val trackId: String,
    val playCount: Int,
    val lastPlayedAt: Long
)

@Serializable
data class BackupBookmarkEntry(
    val trackId: String,
    val positionMs: Long,
    val label: String,
    val createdAt: Long
)

@Serializable
data class BackupMetadataOverrideEntry(
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String = "",
    val year: Int = 0,
    val customArtUri: String? = null
)

@Serializable
data class BackupLyricsEntry(
    val trackId: String,
    val rawLyrics: String,
    val sourceLabel: String,
    val offsetMs: Int = 0
)

@Serializable
data class BackupCustomEqEntry(
    val name: String,
    val bandLevelsCsv: String,
    val bassBoostStrength: Int,
    val virtualizerStrength: Int
)

@Serializable
data class BackupTrackAnnotationEntry(
    val trackId: String,
    val rating: Int = 0,
    val moodTagsCsv: String = "",
    val resumePositionMs: Long = 0L
)

@Serializable
data class BackupCustomSmartPlaylistEntry(
    val name: String,
    val rulesJson: String,
    val createdAt: Long = 0L
)

@Serializable
data class BackupDailyListeningStatEntry(
    val epochDay: Long,
    val playCount: Int = 0,
    val listeningMs: Long = 0L
)

@Serializable
data class BackupDeviceEqProfileEntry(
    val routeType: String,
    val dspBandLevelsCsv: String,
    val preampDb: Float = 0f,
    val stereoWidth: Float = 1.0f,
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val monoDownmix: Boolean = false
)

@Serializable
data class SonicBloomBackupV1(
    val schemaVersion: Int = 9,
    val exportedAt: Long = System.currentTimeMillis(),
    val favoriteTrackIds: List<String> = emptyList(),
    val playlists: List<BackupPlaylistEntry> = emptyList(),
    val playHistory: List<BackupPlayHistoryEntry> = emptyList(),
    val bookmarks: List<BackupBookmarkEntry> = emptyList(),
    val metadataOverrides: List<BackupMetadataOverrideEntry> = emptyList(),
    val lyrics: List<BackupLyricsEntry> = emptyList(),
    val customEqPresets: List<BackupCustomEqEntry> = emptyList(),
    val trackAnnotations: List<BackupTrackAnnotationEntry> = emptyList(),
    val customSmartPlaylists: List<BackupCustomSmartPlaylistEntry> = emptyList(),
    val dailyListeningStats: List<BackupDailyListeningStatEntry> = emptyList(),
    val deviceEqProfiles: List<BackupDeviceEqProfileEntry> = emptyList(),
    // Phase 15 studio & audio memory backup sections
    val customThemePresets: List<ThemePresetBundle> = emptyList(),
    val genreEqBindings: Map<String, String> = emptyMap(),
    val perTrackAudioMemory: Map<String, TrackAudioMemory> = emptyMap(),
    val collectionThemeOverrides: Map<String, String> = emptyMap(),
    val savedAbLoops: Map<String, List<SavedAbLoop>> = emptyMap(),
    val bookmarkNotes: Map<String, String> = emptyMap(),
    // Phase 18 additions (backwards-compatible with v1-v3)
    val playlistOverrides: Map<Long, PlaylistPlaybackOverride> = emptyMap(),
    val trackLinerNotes: Map<String, String> = emptyMap(),
    val pinnedPlaylistIds: Set<Long> = emptySet(),
    // Phase 22 additions (backwards-compatible with v1-v4)
    val crossfadeCurvePreset: String? = null,
    val fadeOnPauseEnabled: Boolean? = null,
    val tubeWarmthStrength: Float? = null,
    val roomAmbienceStrength: Float? = null,
    val albumTags: Map<String, List<String>> = emptyMap(),
    val historyTimestamps: Map<String, Long> = emptyMap(),
    val silenceAwareTransitionsEnabled: Boolean? = null,
    // Phase 23 additions (backwards-compatible with v1-v5)
    val loudnessMatchedEqAb: Boolean? = null,
    val subBassMonoCutoffHz: Int? = null,
    val spatialSoundstagePreset: String? = null,
    // Phase 24 additions (backwards-compatible with v1-v6)
    val tiltEqDb: Float? = null,
    val volumeCapDb: Float? = null,
    val stereoSwapChannels: Boolean? = null,
    val phaseInvertEnabled: Boolean? = null,
    val eqSnapshotSlotA: String? = null,
    val eqSnapshotSlotB: String? = null,
    val radioMoodLock: String? = null,
    val radioSkippedArtists: List<String> = emptyList(),
    // Phase 25 additions (backwards-compatible with v1-v7)
    val phase25Customizations: Phase25BackupCustomizations? = null,
    // Phase 26 additions (backwards-compatible with v1-v8)
    val phase26Customizations: Phase26StudioConfig? = null
)

data class BackupRestoreSummary(
    val favoriteCount: Int,
    val playlistCount: Int,
    val bookmarkCount: Int,
    val overrideCount: Int,
    val lyricsCount: Int,
    val annotationCount: Int = 0,
    val smartPlaylistCount: Int = 0,
    val themePresetCount: Int = 0,
    val audioMemoryCount: Int = 0,
    val genreBindingCount: Int = 0
)

object LibraryBackupCodec {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun buildSnapshot(
        favorites: List<FavoriteTrackEntity>,
        playlists: List<Pair<String, List<String>>>,
        playHistory: List<PlayHistoryEntity>,
        bookmarks: List<TrackBookmarkEntity>,
        overrides: List<TrackMetadataOverrideEntity>,
        lyrics: List<TrackLyricsEntity>,
        eqPresets: List<CustomEqPresetEntity>,
        annotations: List<TrackAnnotationEntity> = emptyList(),
        smartPlaylists: List<CustomSmartPlaylistEntity> = emptyList(),
        dailyStats: List<DailyListeningStatEntity> = emptyList(),
        deviceProfiles: List<DeviceEqProfileEntity> = emptyList(),
        customThemePresets: List<ThemePresetBundle> = emptyList(),
        genreEqBindings: Map<String, String> = emptyMap(),
        perTrackAudioMemory: Map<String, TrackAudioMemory> = emptyMap(),
        collectionThemeOverrides: Map<String, String> = emptyMap(),
        savedAbLoops: Map<String, List<SavedAbLoop>> = emptyMap(),
        bookmarkNotes: Map<String, String> = emptyMap(),
        playlistOverrides: Map<Long, PlaylistPlaybackOverride> = emptyMap(),
        trackLinerNotes: Map<String, String> = emptyMap(),
        pinnedPlaylistIds: Set<Long> = emptySet(),
        crossfadeCurvePreset: String? = null,
        fadeOnPauseEnabled: Boolean? = null,
        tubeWarmthStrength: Float? = null,
        roomAmbienceStrength: Float? = null,
        albumTags: Map<String, List<String>> = emptyMap(),
        historyTimestamps: Map<String, Long> = emptyMap(),
        silenceAwareTransitionsEnabled: Boolean? = null,
        loudnessMatchedEqAb: Boolean? = null,
        subBassMonoCutoffHz: Int? = null,
        spatialSoundstagePreset: String? = null,
        tiltEqDb: Float? = null,
        volumeCapDb: Float? = null,
        stereoSwapChannels: Boolean? = null,
        phaseInvertEnabled: Boolean? = null,
        eqSnapshotSlotA: String? = null,
        eqSnapshotSlotB: String? = null,
        radioMoodLock: String? = null,
        radioSkippedArtists: List<String> = emptyList(),
        phase25Customizations: Phase25BackupCustomizations? = null,
        phase26Customizations: Phase26StudioConfig? = null
    ): SonicBloomBackupV1 {
        return SonicBloomBackupV1(
            schemaVersion = 9,
            favoriteTrackIds = favorites.map { it.trackId },
            playlists = playlists.map { (name, ids) -> BackupPlaylistEntry(name, ids) },
            playHistory = playHistory.map { BackupPlayHistoryEntry(it.trackId, it.playCount, it.lastPlayedAt) },
            bookmarks = bookmarks.map { BackupBookmarkEntry(it.trackId, it.positionMs, it.label, it.createdAt) },
            metadataOverrides = overrides.map {
                BackupMetadataOverrideEntry(
                    trackId = it.trackId,
                    title = it.title,
                    artist = it.artist,
                    album = it.album,
                    genre = it.genre,
                    year = it.year,
                    customArtUri = it.customArtUri
                )
            },
            lyrics = lyrics.map {
                BackupLyricsEntry(
                    trackId = it.trackId,
                    rawLyrics = it.rawLyrics,
                    sourceLabel = it.sourceLabel,
                    offsetMs = it.offsetMs
                )
            },
            customEqPresets = eqPresets.map {
                BackupCustomEqEntry(
                    name = it.name,
                    bandLevelsCsv = it.bandLevelsCsv,
                    bassBoostStrength = it.bassBoostStrength,
                    virtualizerStrength = it.virtualizerStrength
                )
            },
            trackAnnotations = annotations.map {
                BackupTrackAnnotationEntry(
                    trackId = it.trackId,
                    rating = it.rating,
                    moodTagsCsv = it.moodTagsCsv,
                    resumePositionMs = it.resumePositionMs
                )
            },
            customSmartPlaylists = smartPlaylists.map {
                BackupCustomSmartPlaylistEntry(
                    name = it.name,
                    rulesJson = it.rulesJson,
                    createdAt = it.createdAt
                )
            },
            dailyListeningStats = dailyStats.map {
                BackupDailyListeningStatEntry(
                    epochDay = it.epochDay,
                    playCount = it.playCount,
                    listeningMs = it.listeningMs
                )
            },
            deviceEqProfiles = deviceProfiles.map {
                BackupDeviceEqProfileEntry(
                    routeType = it.routeType,
                    dspBandLevelsCsv = it.dspBandLevelsCsv,
                    preampDb = it.preampDb,
                    stereoWidth = it.stereoWidth,
                    bassBoostStrength = it.bassBoostStrength,
                    virtualizerStrength = it.virtualizerStrength,
                    monoDownmix = it.monoDownmix
                )
            },
            customThemePresets = customThemePresets,
            genreEqBindings = genreEqBindings,
            perTrackAudioMemory = perTrackAudioMemory,
            collectionThemeOverrides = collectionThemeOverrides,
            savedAbLoops = savedAbLoops,
            bookmarkNotes = bookmarkNotes,
            playlistOverrides = playlistOverrides,
            trackLinerNotes = trackLinerNotes,
            pinnedPlaylistIds = pinnedPlaylistIds,
            crossfadeCurvePreset = crossfadeCurvePreset,
            fadeOnPauseEnabled = fadeOnPauseEnabled,
            tubeWarmthStrength = tubeWarmthStrength,
            roomAmbienceStrength = roomAmbienceStrength,
            albumTags = albumTags,
            historyTimestamps = historyTimestamps,
            silenceAwareTransitionsEnabled = silenceAwareTransitionsEnabled,
            loudnessMatchedEqAb = loudnessMatchedEqAb,
            subBassMonoCutoffHz = subBassMonoCutoffHz,
            spatialSoundstagePreset = spatialSoundstagePreset,
            tiltEqDb = tiltEqDb,
            volumeCapDb = volumeCapDb,
            stereoSwapChannels = stereoSwapChannels,
            phaseInvertEnabled = phaseInvertEnabled,
            eqSnapshotSlotA = eqSnapshotSlotA,
            eqSnapshotSlotB = eqSnapshotSlotB,
            radioMoodLock = radioMoodLock,
            radioSkippedArtists = radioSkippedArtists,
            phase25Customizations = phase25Customizations,
            phase26Customizations = phase26Customizations
        )
    }

    fun buildPreviewSummary(backup: SonicBloomBackupV1): BackupPreviewSummary =
        BackupPreviewSummary(
            schemaVersion = backup.schemaVersion,
            exportedAtMs = backup.exportedAt,
            favoriteCount = backup.favoriteTrackIds.size,
            playlistCount = backup.playlists.size,
            bookmarkCount = backup.bookmarks.size,
            overrideCount = backup.metadataOverrides.size,
            lyricsCount = backup.lyrics.size,
            annotationCount = backup.trackAnnotations.size,
            smartPlaylistCount = backup.customSmartPlaylists.size,
            themePresetCount = backup.customThemePresets.size,
            audioMemoryCount = backup.perTrackAudioMemory.size,
            genreBindingCount = backup.genreEqBindings.size,
            historyTimestampCount = backup.historyTimestamps.size,
            albumTagCount = backup.albumTags.size,
            hasPhase23DspSettings = backup.loudnessMatchedEqAb != null ||
                backup.subBassMonoCutoffHz != null ||
                backup.spatialSoundstagePreset != null,
            hasPhase24DspSettings = backup.tiltEqDb != null ||
                backup.volumeCapDb != null ||
                backup.stereoSwapChannels != null ||
                backup.phaseInvertEnabled != null ||
                backup.eqSnapshotSlotA != null ||
                backup.eqSnapshotSlotB != null,
            hasRadioSettings = !backup.radioMoodLock.isNullOrBlank() ||
                backup.radioSkippedArtists.isNotEmpty(),
            hasPhase25Customizations = backup.phase25Customizations != null,
            hasPhase26Customizations = backup.phase26Customizations != null
        )

    fun encode(snapshot: SonicBloomBackupV1): String = json.encodeToString(snapshot)

    fun decode(rawJson: String): Result<SonicBloomBackupV1> = runCatching {
        val parsed = json.decodeFromString<SonicBloomBackupV1>(rawJson)
        require(parsed.schemaVersion in 1..9) { "Unsupported backup schema version: ${parsed.schemaVersion}" }
        parsed
    }
}
