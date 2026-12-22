package com.example

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DailyListeningStatEntity
import com.example.data.local.PlayerPreferences
import com.example.data.local.SonicBloomDatabase
import com.example.data.model.AudioTrack
import com.example.data.model.BrowseTab
import com.example.data.model.SmartPlaylistRule
import com.example.data.model.SmartPlaylistRuleSet
import com.example.data.model.SmartRuleField
import com.example.data.model.ThemeMode
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackSortOption
import com.example.data.repository.MusicLibraryRepository
import com.example.ui.components.SmartPlaylistBuilderSheet
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.SmartPlaylistEvaluator
import com.example.ui.viewmodel.LibraryProjectionCache
import com.example.ui.viewmodel.computeLibraryUiState
import com.example.widget.SonicBloomWidgetProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase5ImprovementsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleTrack(
        id: String,
        title: String = "Track $id",
        artist: String = "Artist $id",
        album: String = "Album $id",
        folderName: String = "Music",
        year: Int = 2020,
        dateAddedSec: Long = 1_700_000_000L,
        playCount: Int = 0
    ) = AudioTrack(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        title = title,
        artist = artist,
        album = album,
        albumId = 10L,
        durationMs = 210_000L,
        albumArtUri = null,
        folderName = folderName,
        mimeType = "audio/flac",
        bitrateKbps = 960,
        sizeBytes = 18_000_000L,
        dateAddedSec = dateAddedSec,
        year = year,
        playCount = playCount
    )

    @Test
    fun migration7To8_andSessionQueueRepository_preserveOrderAndReplaceStaleRows() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_7_8_queue_test.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(7) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `favorite_tracks` (`trackId` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `play_history` (`trackId` TEXT NOT NULL, `playCount` INTEGER NOT NULL, `lastPlayedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `playlist_tracks` (`playlistId` INTEGER NOT NULL, `trackId` TEXT NOT NULL, `position` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`playlistId`, `trackId`), FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId` ON `playlist_tracks` (`playlistId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `imported_tracks` (`id` TEXT NOT NULL, `contentUri` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `mimeType` TEXT NOT NULL, `bitrateKbps` INTEGER, `sizeBytes` INTEGER NOT NULL, `folderName` TEXT NOT NULL, `albumArtUri` TEXT, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `track_lyrics` (`trackId` TEXT NOT NULL, `rawLyrics` TEXT NOT NULL, `sourceLabel` TEXT NOT NULL, `offsetMs` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `track_metadata_overrides` (`trackId` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `genre` TEXT NOT NULL DEFAULT '', `year` INTEGER NOT NULL DEFAULT 0, `customArtUri` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `custom_eq_presets` (`name` TEXT NOT NULL, `bandLevelsCsv` TEXT NOT NULL, `bassBoostStrength` INTEGER NOT NULL, `virtualizerStrength` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`name`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `waveform_peaks` (`trackId` TEXT NOT NULL, `fileSignature` TEXT NOT NULL, `peaksCsv` TEXT NOT NULL, `suggestedGainDb` REAL NOT NULL, `replayGainDb` REAL, `sampleRateHz` INTEGER NOT NULL DEFAULT 0, `channelCount` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `track_bookmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `trackId` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `label` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_bookmarks_trackId` ON `track_bookmarks` (`trackId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `track_annotations` (`trackId` TEXT NOT NULL, `rating` INTEGER NOT NULL DEFAULT 0, `moodTagsCsv` TEXT NOT NULL DEFAULT '', `resumePositionMs` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `custom_smart_playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `rulesJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `daily_listening_stats` (`epochDay` INTEGER NOT NULL, `playCount` INTEGER NOT NULL DEFAULT 0, `listeningMs` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`epochDay`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `device_eq_profiles` (`routeType` TEXT NOT NULL, `dspBandLevelsCsv` TEXT NOT NULL, `preampDb` REAL NOT NULL DEFAULT 0, `stereoWidth` REAL NOT NULL DEFAULT 1, `bassBoostStrength` INTEGER NOT NULL DEFAULT 0, `virtualizerStrength` INTEGER NOT NULL DEFAULT 0, `monoDownmix` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`routeType`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `error_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `timestampMs` INTEGER NOT NULL, `appVersion` TEXT NOT NULL, `deviceModel` TEXT NOT NULL, `osVersion` TEXT NOT NULL, `severity` TEXT NOT NULL, `status` TEXT NOT NULL DEFAULT 'NEW', `likelyCause` TEXT NOT NULL, `component` TEXT NOT NULL, `errorType` TEXT NOT NULL, `message` TEXT NOT NULL, `stackTrace` TEXT NOT NULL, `contextSummary` TEXT NOT NULL, `stepsJson` TEXT NOT NULL DEFAULT '[]')")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_error_logs_timestampMs` ON `error_logs` (`timestampMs`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_error_logs_status` ON `error_logs` (`status`)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()

        val roomDb = Room.databaseBuilder(context, SonicBloomDatabase::class.java, dbName)
            .addMigrations(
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
            .allowMainThreadQueries()
            .build()

        try {
            val repo = MusicLibraryRepository(context, roomDb.sonicBloomDao(), roomDb)
            repo.saveSessionQueue(
                queueTrackIds = listOf("ms_3", "ms_1", "imp_9"),
                historyTrackIds = listOf("ms_7", "ms_2")
            )
            val (firstQueue, firstHistory) = repo.getSessionQueueSnapshot()
            assertEquals(listOf("ms_3", "ms_1", "imp_9"), firstQueue)
            assertEquals(listOf("ms_7", "ms_2"), firstHistory)

            // Overwrite with smaller queue & empty history to verify stale rows are cleared cleanly
            repo.saveSessionQueue(
                queueTrackIds = listOf("ms_99"),
                historyTrackIds = emptyList()
            )
            val (secondQueue, secondHistory) = repo.getSessionQueueSnapshot()
            assertEquals(listOf("ms_99"), secondQueue)
            assertTrue(secondHistory.isEmpty())
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun smartPlaylistEvaluator_evaluatesYearRangeAndAddedWithinDays_andUiBuilderSavesRule() {
        val nowSec = 1_750_000_000L
        val tracks = listOf(
            sampleTrack(id = "t_90s_old", year = 1995, dateAddedSec = nowSec - 90L * 86_400L),
            sampleTrack(id = "t_90s_recent", year = 1999, dateAddedSec = nowSec - 5L * 86_400L),
            sampleTrack(id = "t_2022_recent", year = 2022, dateAddedSec = nowSec - 2L * 86_400L),
            sampleTrack(id = "t_2005_old", year = 2005, dateAddedSec = nowSec - 45L * 86_400L)
        )

        val ninetiesMatches = SmartPlaylistEvaluator.matchingTracks(
            tracks = tracks,
            ruleSet = SmartPlaylistRuleSet(
                matchAll = true,
                rules = listOf(SmartPlaylistRule(SmartRuleField.YEAR_RANGE, "1990-1999"))
            ),
            nowEpochSec = nowSec
        )
        assertEquals(listOf("t_90s_old", "t_90s_recent"), ninetiesMatches.map { it.id })

        // Reversed range order and single-year shorthand both behave cleanly
        val reversedMatches = SmartPlaylistEvaluator.matchingTracks(
            tracks = tracks,
            ruleSet = SmartPlaylistRuleSet(
                matchAll = true,
                rules = listOf(SmartPlaylistRule(SmartRuleField.YEAR_RANGE, "1999..1990"))
            ),
            nowEpochSec = nowSec
        )
        assertEquals(listOf("t_90s_old", "t_90s_recent"), reversedMatches.map { it.id })

        val recentMatches = SmartPlaylistEvaluator.matchingTracks(
            tracks = tracks,
            ruleSet = SmartPlaylistRuleSet(
                matchAll = true,
                rules = listOf(SmartPlaylistRule(SmartRuleField.ADDED_WITHIN_DAYS, "14"))
            ),
            nowEpochSec = nowSec
        )
        assertEquals(listOf("t_90s_recent", "t_2022_recent"), recentMatches.map { it.id })

        var savedName: String? = null
        var savedRules: SmartPlaylistRuleSet? = null
        composeTestRule.setContent {
            SonicBloomTheme {
                SmartPlaylistBuilderSheet(
                    allTracks = tracks,
                    onSave = { _, name, rules ->
                        savedName = name
                        savedRules = rules
                    },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("smart_builder_name_input").performTextInput("90s Vault")
        composeTestRule.onNodeWithTag("smart_builder_rule_field_0").performScrollTo().performClick()
        composeTestRule.onNodeWithText(SmartRuleField.YEAR_RANGE.label).performClick()
        composeTestRule.onNodeWithTag("smart_builder_save_button").performScrollTo().performClick()

        assertEquals("90s Vault", savedName)
        assertEquals(SmartRuleField.YEAR_RANGE, savedRules?.rules?.firstOrNull()?.field)
        assertEquals("2010-2024", savedRules?.rules?.firstOrNull()?.value)
    }

    @Test
    fun libraryProjectionCache_avoidsRecomputingCatalogAndInsightsAcrossQuerySortAndThemeUpdates() {
        val cache = LibraryProjectionCache()
        val tracks = listOf(
            sampleTrack(id = "t1", title = "Aurora", artist = "Solaris", album = "Dawn", folderName = "Studio", playCount = 3),
            sampleTrack(id = "t2", title = "Beacon", artist = "Kairo", album = "Dusk", folderName = "Podcasts", playCount = 1)
        )
        val initialStats = listOf(
            DailyListeningStatEntity(epochDay = 20_000L, playCount = 4, listeningMs = 420_000L)
        )
        val prefs = PlayerPreferences()

        val baseState = computeLibraryUiState(
            rawTracks = tracks,
            playlists = emptyList(),
            isScanning = false,
            query = "",
            browseQuery = "",
            filterOption = TrackFilterOption.ALL,
            sortOption = TrackSortOption.TITLE,
            sortAscending = true,
            browseTab = BrowseTab.ALBUMS,
            hasPerm = true,
            libError = null,
            themeMode = ThemeMode.DARK,
            artCacheSizeBytes = 0L,
            prefs = prefs,
            dailyStats = initialStats,
            projectionCache = cache
        )
        assertEquals(1, cache.catalogProjectionComputations)
        assertEquals(1, cache.insightsComputations)
        assertEquals(2, baseState.albums.size)

        // Mutating query, browseQuery, sort, filter, and theme must reuse both cached catalog & insights
        val filteredState = computeLibraryUiState(
            rawTracks = tracks,
            playlists = emptyList(),
            isScanning = false,
            query = "Aurora",
            browseQuery = "Dawn",
            filterOption = TrackFilterOption.LOSSLESS,
            sortOption = TrackSortOption.PLAYS,
            sortAscending = false,
            browseTab = BrowseTab.ARTISTS,
            hasPerm = true,
            libError = null,
            themeMode = ThemeMode.LIGHT,
            artCacheSizeBytes = 1024L,
            prefs = prefs,
            dailyStats = initialStats,
            projectionCache = cache
        )
        assertEquals(1, cache.catalogProjectionComputations)
        assertEquals(1, cache.insightsComputations)
        assertEquals(listOf("t1"), filteredState.filteredTracks.map { it.id })
        assertEquals(listOf("Dawn"), filteredState.albums.map { it.title })

        // Updating dailyStats only recomputes insights, keeping base catalog cached
        computeLibraryUiState(
            rawTracks = tracks,
            playlists = emptyList(),
            isScanning = false,
            query = "",
            browseQuery = "",
            filterOption = TrackFilterOption.ALL,
            sortOption = TrackSortOption.TITLE,
            sortAscending = true,
            browseTab = BrowseTab.ALBUMS,
            hasPerm = true,
            libError = null,
            themeMode = ThemeMode.DARK,
            artCacheSizeBytes = 0L,
            prefs = prefs,
            dailyStats = initialStats + DailyListeningStatEntity(epochDay = 20_001L, playCount = 2, listeningMs = 120_000L),
            projectionCache = cache
        )
        assertEquals(1, cache.catalogProjectionComputations)
        assertEquals(2, cache.insightsComputations)

        // Excluding a folder invalidates base catalog and filtered insights
        val excludedState = computeLibraryUiState(
            rawTracks = tracks,
            playlists = emptyList(),
            isScanning = false,
            query = "",
            browseQuery = "",
            filterOption = TrackFilterOption.ALL,
            sortOption = TrackSortOption.TITLE,
            sortAscending = true,
            browseTab = BrowseTab.ALBUMS,
            hasPerm = true,
            libError = null,
            themeMode = ThemeMode.DARK,
            artCacheSizeBytes = 0L,
            prefs = prefs.copy(excludedFolders = setOf("Podcasts")),
            dailyStats = initialStats,
            projectionCache = cache
        )
        assertEquals(2, cache.catalogProjectionComputations)
        assertEquals(3, cache.insightsComputations)
        assertEquals(listOf("t1"), excludedState.allTracks.map { it.id })
    }

    @Test
    fun widgetRemoteViews_showsScaledProgressWhenDurationPositive_andHidesWhenZero() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val parent = FrameLayout(context)

        val activeViews = SonicBloomWidgetProvider.buildRemoteViews(
            context = context,
            title = "Solar Echo",
            artist = "Kairo Vance",
            artUri = null,
            isPlaying = true,
            isFavorite = true,
            positionMs = 90_000L,
            durationMs = 180_000L
        )
        val inflatedActive = activeViews.apply(context, parent)
        val activeProgress = inflatedActive.findViewById<ProgressBar>(R.id.widget_progress)
        assertEquals(View.VISIBLE, activeProgress.visibility)
        assertEquals(500, activeProgress.progress)

        val idleViews = SonicBloomWidgetProvider.buildRemoteViews(
            context = context,
            title = "No Track",
            artist = "Tap to browse",
            artUri = null,
            isPlaying = false,
            isFavorite = false,
            positionMs = 0L,
            durationMs = 0L
        )
        val inflatedIdle = idleViews.apply(context, parent)
        val idleProgress = inflatedIdle.findViewById<ProgressBar>(R.id.widget_progress)
        assertEquals(View.GONE, idleProgress.visibility)
    }
}
