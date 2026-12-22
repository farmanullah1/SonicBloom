package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_tracks")
data class FavoriteTrackEntity(
    @PrimaryKey val trackId: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "play_history")
data class PlayHistoryEntity(
    @PrimaryKey val trackId: String,
    val playCount: Int = 1,
    val lastPlayedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId")]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: String,
    val position: Int,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "imported_tracks")
data class ImportedTrackEntity(
    @PrimaryKey val id: String,
    val contentUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val mimeType: String,
    val bitrateKbps: Int?,
    val sizeBytes: Long,
    val folderName: String,
    val albumArtUri: String? = null,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "track_lyrics")
data class TrackLyricsEntity(
    @PrimaryKey val trackId: String,
    val rawLyrics: String,
    val sourceLabel: String,
    val offsetMs: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "track_metadata_overrides")
data class TrackMetadataOverrideEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String = "",
    val year: Int = 0,
    val customArtUri: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_eq_presets")
data class CustomEqPresetEntity(
    @PrimaryKey val name: String,
    val bandLevelsCsv: String,
    val bassBoostStrength: Int,
    val virtualizerStrength: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "waveform_peaks")
data class WaveformPeakEntity(
    @PrimaryKey val trackId: String,
    val fileSignature: String,
    val peaksCsv: String,
    val suggestedGainDb: Float,
    val replayGainDb: Float? = null,
    val sampleRateHz: Int = 0,
    val channelCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "track_bookmarks",
    indices = [Index("trackId")]
)
data class TrackBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: String,
    val positionMs: Long,
    val label: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "track_annotations")
data class TrackAnnotationEntity(
    @PrimaryKey val trackId: String,
    val rating: Int = 0,
    val moodTagsCsv: String = "",
    val resumePositionMs: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_smart_playlists")
data class CustomSmartPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val rulesJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_listening_stats")
data class DailyListeningStatEntity(
    @PrimaryKey val epochDay: Long,
    val playCount: Int = 0,
    val listeningMs: Long = 0L
)

@Entity(tableName = "device_eq_profiles")
data class DeviceEqProfileEntity(
    @PrimaryKey val routeType: String,
    val dspBandLevelsCsv: String,
    val preampDb: Float = 0f,
    val stereoWidth: Float = 1.0f,
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val monoDownmix: Boolean = false,
    val autoEqProfileName: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "error_logs",
    indices = [
        Index("timestampMs"),
        Index("status")
    ]
)
data class ErrorLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val appVersion: String,
    val deviceModel: String,
    val osVersion: String,
    val severity: String,
    val status: String = "NEW",
    val likelyCause: String,
    val component: String,
    val errorType: String,
    val message: String,
    val stackTrace: String,
    val contextSummary: String,
    val stepsJson: String = "[]"
)

@Entity(
    tableName = "queue_entries",
    primaryKeys = ["listKind", "position"],
    indices = [Index("listKind")]
)
data class SessionQueueEntryEntity(
    val listKind: String,
    val position: Int,
    val trackId: String
)

@Entity(tableName = "queue_snapshots")
data class QueueSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val trackIdsCsv: String,
    val pinnedTrackIdsCsv: String = "",
    val currentIndex: Int = 0,
    val trackCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "autoeq_profiles")
data class AutoEqProfileEntity(
    @PrimaryKey val name: String,
    val sourceFormat: String = "ParametricEQ",
    val filtersJson: String,
    val preampDb: Float = 0f,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "bluetooth_device_eq_bindings")
data class BluetoothDeviceEqBindingEntity(
    @PrimaryKey val deviceKey: String,
    val displayName: String,
    val autoEqProfileName: String? = null,
    val dspBandLevelsCsv: String,
    val preampDb: Float = 0f,
    val stereoWidth: Float = 1.0f,
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val monoDownmix: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

