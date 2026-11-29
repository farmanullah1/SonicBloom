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
    val schemaVersion: Int = 2,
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
    val deviceEqProfiles: List<BackupDeviceEqProfileEntry> = emptyList()
)

data class BackupRestoreSummary(
    val favoriteCount: Int,
    val playlistCount: Int,
    val bookmarkCount: Int,
    val overrideCount: Int,
    val lyricsCount: Int,
    val annotationCount: Int = 0,
    val smartPlaylistCount: Int = 0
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
        deviceProfiles: List<DeviceEqProfileEntity> = emptyList()
    ): SonicBloomBackupV1 {
        return SonicBloomBackupV1(
            schemaVersion = 2,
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
            }
        )
    }

    fun encode(snapshot: SonicBloomBackupV1): String = json.encodeToString(snapshot)

    fun decode(rawJson: String): Result<SonicBloomBackupV1> = runCatching {
        val parsed = json.decodeFromString<SonicBloomBackupV1>(rawJson)
        require(parsed.schemaVersion in 1..2) { "Unsupported backup schema version: ${parsed.schemaVersion}" }
        parsed
    }
}
