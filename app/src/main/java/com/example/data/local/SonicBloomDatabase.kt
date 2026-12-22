package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FavoriteTrackEntity::class,
        PlayHistoryEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        ImportedTrackEntity::class,
        TrackLyricsEntity::class,
        TrackMetadataOverrideEntity::class,
        CustomEqPresetEntity::class,
        WaveformPeakEntity::class,
        TrackBookmarkEntity::class,
        TrackAnnotationEntity::class,
        CustomSmartPlaylistEntity::class,
        DailyListeningStatEntity::class,
        DeviceEqProfileEntity::class,
        ErrorLogEntity::class,
        SessionQueueEntryEntity::class,
        QueueSnapshotEntity::class,
        AutoEqProfileEntity::class,
        BluetoothDeviceEqBindingEntity::class
    ],
    version = 10,
    exportSchema = true
)
abstract class SonicBloomDatabase : RoomDatabase() {
    abstract fun sonicBloomDao(): SonicBloomDao

    companion object {
        @Volatile
        private var INSTANCE: SonicBloomDatabase? = null

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE imported_tracks ADD COLUMN albumArtUri TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_lyrics` (
                        `trackId` TEXT NOT NULL,
                        `rawLyrics` TEXT NOT NULL,
                        `sourceLabel` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`)
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_metadata_overrides` (
                        `trackId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_eq_presets` (
                        `name` TEXT NOT NULL,
                        `bandLevelsCsv` TEXT NOT NULL,
                        `bassBoostStrength` INTEGER NOT NULL,
                        `virtualizerStrength` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`name`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `waveform_peaks` (
                        `trackId` TEXT NOT NULL,
                        `fileSignature` TEXT NOT NULL,
                        `peaksCsv` TEXT NOT NULL,
                        `suggestedGainDb` REAL NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`)
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE track_lyrics ADD COLUMN offsetMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE waveform_peaks ADD COLUMN replayGainDb REAL")
                db.execSQL("ALTER TABLE waveform_peaks ADD COLUMN sampleRateHz INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE waveform_peaks ADD COLUMN channelCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE track_metadata_overrides ADD COLUMN genre TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE track_metadata_overrides ADD COLUMN year INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE track_metadata_overrides ADD COLUMN customArtUri TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_bookmarks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `trackId` TEXT NOT NULL,
                        `positionMs` INTEGER NOT NULL,
                        `label` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_bookmarks_trackId` ON `track_bookmarks` (`trackId`)")
            }
        }

        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_annotations` (
                        `trackId` TEXT NOT NULL,
                        `rating` INTEGER NOT NULL DEFAULT 0,
                        `moodTagsCsv` TEXT NOT NULL DEFAULT '',
                        `resumePositionMs` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_smart_playlists` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `rulesJson` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_listening_stats` (
                        `epochDay` INTEGER NOT NULL,
                        `playCount` INTEGER NOT NULL DEFAULT 0,
                        `listeningMs` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`epochDay`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `device_eq_profiles` (
                        `routeType` TEXT NOT NULL,
                        `dspBandLevelsCsv` TEXT NOT NULL,
                        `preampDb` REAL NOT NULL DEFAULT 0,
                        `stereoWidth` REAL NOT NULL DEFAULT 1,
                        `bassBoostStrength` INTEGER NOT NULL DEFAULT 0,
                        `virtualizerStrength` INTEGER NOT NULL DEFAULT 0,
                        `monoDownmix` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`routeType`)
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `error_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        `appVersion` TEXT NOT NULL,
                        `deviceModel` TEXT NOT NULL,
                        `osVersion` TEXT NOT NULL,
                        `severity` TEXT NOT NULL,
                        `status` TEXT NOT NULL DEFAULT 'NEW',
                        `likelyCause` TEXT NOT NULL,
                        `component` TEXT NOT NULL,
                        `errorType` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `stackTrace` TEXT NOT NULL,
                        `contextSummary` TEXT NOT NULL,
                        `stepsJson` TEXT NOT NULL DEFAULT '[]'
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_error_logs_timestampMs` ON `error_logs` (`timestampMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_error_logs_status` ON `error_logs` (`status`)")
            }
        }

        internal val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `queue_entries` (
                        `listKind` TEXT NOT NULL,
                        `position` INTEGER NOT NULL,
                        `trackId` TEXT NOT NULL,
                        PRIMARY KEY(`listKind`, `position`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_queue_entries_listKind` ON `queue_entries` (`listKind`)")
            }
        }

        internal val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `queue_snapshots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `trackIdsCsv` TEXT NOT NULL,
                        `pinnedTrackIdsCsv` TEXT NOT NULL DEFAULT '',
                        `currentIndex` INTEGER NOT NULL DEFAULT 0,
                        `trackCount` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `autoeq_profiles` (
                        `name` TEXT NOT NULL,
                        `sourceFormat` TEXT NOT NULL DEFAULT 'ParametricEQ',
                        `filtersJson` TEXT NOT NULL,
                        `preampDb` REAL NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`name`)
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `device_eq_profiles` ADD COLUMN `autoEqProfileName` TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bluetooth_device_eq_bindings` (
                        `deviceKey` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `autoEqProfileName` TEXT,
                        `dspBandLevelsCsv` TEXT NOT NULL,
                        `preampDb` REAL NOT NULL DEFAULT 0,
                        `stereoWidth` REAL NOT NULL DEFAULT 1,
                        `bassBoostStrength` INTEGER NOT NULL DEFAULT 0,
                        `virtualizerStrength` INTEGER NOT NULL DEFAULT 0,
                        `monoDownmix` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`deviceKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): SonicBloomDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SonicBloomDatabase::class.java,
                    "sonicbloom_library.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
