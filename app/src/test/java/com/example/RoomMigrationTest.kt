package com.example

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.local.SonicBloomDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomMigrationTest {

    private val allMigrations = arrayOf(
        SonicBloomDatabase.MIGRATION_1_2,
        SonicBloomDatabase.MIGRATION_2_3,
        SonicBloomDatabase.MIGRATION_3_4,
        SonicBloomDatabase.MIGRATION_4_5,
        SonicBloomDatabase.MIGRATION_5_6,
        SonicBloomDatabase.MIGRATION_6_7,
        SonicBloomDatabase.MIGRATION_7_8,
        SonicBloomDatabase.MIGRATION_8_9,
        SonicBloomDatabase.MIGRATION_9_10
    )

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        SonicBloomDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate1To2_preservesImportedTracksAndCreatesLyricsTable() {
        val dbName = "migration-1-2.db"
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO imported_tracks (id, contentUri, title, artist, album, durationMs, mimeType, bitrateKbps, sizeBytes, folderName, addedAt)
                VALUES ('imp_1', 'content://docs/audio/1', 'Nocturne', 'Aura', 'Midnight', 180000, 'audio/flac', 960, 22000000, 'Imports', 1700000000)
                """.trimIndent()
            )
        }
        helper.runMigrationsAndValidate(dbName, 2, true, SonicBloomDatabase.MIGRATION_1_2).use { migrated ->
            migrated.query("SELECT title, albumArtUri FROM imported_tracks WHERE id = 'imp_1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Nocturne", c.getString(0))
                assertTrue(c.isNull(1))
            }
            migrated.query("SELECT name FROM sqlite_master WHERE type='table' AND name='track_lyrics'").use { c ->
                assertTrue(c.moveToFirst())
            }
        }
    }

    @Test
    fun migrate2To3_through8To9_stepwiseValidations() {
        helper.createDatabase("migration-2-3.db", 2).close()
        helper.runMigrationsAndValidate("migration-2-3.db", 3, true, SonicBloomDatabase.MIGRATION_2_3).close()

        helper.createDatabase("migration-3-4.db", 3).close()
        helper.runMigrationsAndValidate("migration-3-4.db", 4, true, SonicBloomDatabase.MIGRATION_3_4).close()

        helper.createDatabase("migration-4-5.db", 4).close()
        helper.runMigrationsAndValidate("migration-4-5.db", 5, true, SonicBloomDatabase.MIGRATION_4_5).close()

        helper.createDatabase("migration-5-6.db", 5).close()
        helper.runMigrationsAndValidate("migration-5-6.db", 6, true, SonicBloomDatabase.MIGRATION_5_6).close()

        helper.createDatabase("migration-6-7.db", 6).close()
        helper.runMigrationsAndValidate("migration-6-7.db", 7, true, SonicBloomDatabase.MIGRATION_6_7).close()

        helper.createDatabase("migration-7-8.db", 7).close()
        helper.runMigrationsAndValidate("migration-7-8.db", 8, true, SonicBloomDatabase.MIGRATION_7_8).close()

        // 9.json was not exported separately; validate MIGRATION_8_9 + MIGRATION_9_10 end-to-end against exported 8.json and 10.json.
        helper.createDatabase("migration-8-10.db", 8).use { db ->
            db.execSQL(
                """
                INSERT INTO device_eq_profiles (routeType, dspBandLevelsCsv, preampDb, stereoWidth, bassBoostStrength, virtualizerStrength, monoDownmix, updatedAt)
                VALUES ('BLUETOOTH', '100,0,0,0,0,0,0,0,0,200', -2.5, 1.1, 200, 150, 0, 1700005000)
                """.trimIndent()
            )
        }
        helper.runMigrationsAndValidate(
            "migration-8-10.db",
            10,
            true,
            SonicBloomDatabase.MIGRATION_8_9,
            SonicBloomDatabase.MIGRATION_9_10
        ).use { db ->
            db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='queue_snapshots'").use { c ->
                assertTrue(c.moveToFirst())
            }
            db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='autoeq_profiles'").use { c ->
                assertTrue(c.moveToFirst())
            }
            db.query("SELECT routeType, preampDb, autoEqProfileName FROM device_eq_profiles WHERE routeType = 'BLUETOOTH'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("BLUETOOTH", c.getString(0))
                assertEquals(-2.5, c.getDouble(1), 0.01)
                assertTrue(c.isNull(2))
            }
            db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='bluetooth_device_eq_bindings'").use { c ->
                assertTrue(c.moveToFirst())
            }
        }
    }

    @Test
    fun migrate1To10_preservesAllSampleRowsAcrossFullChain() {
        val dbName = "migration-1-10.db"
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL("INSERT INTO favorite_tracks (trackId, addedAt) VALUES ('track_fav_1', 1700001000)")
            db.execSQL("INSERT INTO play_history (trackId, playCount, lastPlayedAt) VALUES ('track_fav_1', 7, 1700002000)")
            db.execSQL("INSERT INTO playlists (id, name, createdAt) VALUES (42, 'Late Drive', 1700003000)")
            db.execSQL("INSERT INTO playlist_tracks (playlistId, trackId, position, addedAt) VALUES (42, 'track_fav_1', 0, 1700003100)")
            db.execSQL(
                """
                INSERT INTO imported_tracks (id, contentUri, title, artist, album, durationMs, mimeType, bitrateKbps, sizeBytes, folderName, addedAt)
                VALUES ('imp_keep', 'content://docs/audio/99', 'Glass Horizon', 'Solstice', 'Tide', 240000, 'audio/mpeg', 320, 9600000, 'Vault', 1700004000)
                """.trimIndent()
            )
        }

        val migratedDb = helper.runMigrationsAndValidate(dbName, 10, true, *allMigrations)
        migratedDb.use { db ->
            db.query("SELECT trackId FROM favorite_tracks WHERE trackId = 'track_fav_1'").use { c ->
                assertTrue(c.moveToFirst())
            }
            db.query("SELECT playCount FROM play_history WHERE trackId = 'track_fav_1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(7, c.getInt(0))
            }
            db.query("SELECT name FROM playlists WHERE id = 42").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Late Drive", c.getString(0))
            }
            db.query("SELECT trackId FROM playlist_tracks WHERE playlistId = 42").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("track_fav_1", c.getString(0))
            }
            db.query("SELECT title FROM imported_tracks WHERE id = 'imp_keep'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Glass Horizon", c.getString(0))
            }
            db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='queue_snapshots'").use { c ->
                assertTrue(c.moveToFirst())
            }
            db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='autoeq_profiles'").use { c ->
                assertTrue(c.moveToFirst())
            }
            db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='bluetooth_device_eq_bindings'").use { c ->
                assertTrue(c.moveToFirst())
            }
        }
    }
}

