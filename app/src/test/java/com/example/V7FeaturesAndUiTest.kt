package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CustomEqPresetEntity
import com.example.data.local.CustomSmartPlaylistEntity
import com.example.data.local.DailyListeningStatEntity
import com.example.data.local.DeviceEqProfileEntity
import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.SonicBloomDatabase
import com.example.data.local.TrackAnnotationEntity
import com.example.data.local.TrackBookmarkEntity
import com.example.data.local.TrackLyricsEntity
import com.example.data.local.TrackMetadataOverrideEntity
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.BrowseTab
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.DeviceRouteInfo
import com.example.data.model.EqualizerState
import com.example.data.model.HomeSectionConfig
import com.example.data.model.HomeSectionKey
import com.example.data.model.ListeningHeatmapDay
import com.example.data.model.ListeningInsights
import com.example.data.model.SleepTimerState
import com.example.data.model.SmartPlaylistRule
import com.example.data.model.SmartPlaylistRuleSet
import com.example.data.model.SmartRuleField
import com.example.data.model.WeeklyListeningBar
import com.example.data.model.default10BandEq
import com.example.data.model.defaultHomeLayout
import com.example.playback.PlaybackController
import com.example.playback.PlaybackUiState
import com.example.playback.SonicBloomPlaybackService
import com.example.playback.StereoBalanceAudioProcessor
import com.example.ui.components.EqualizerBottomSheet
import com.example.ui.components.HomeCustomizeDialog
import com.example.ui.components.ListeningInsightsSheet
import com.example.ui.components.LyricsSyncStudioSheet
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.SmartPlaylistBuilderSheet
import com.example.ui.components.TrackDetailsDialog
import com.example.ui.screens.BrowseScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.FolderTreeBuilder
import com.example.ui.util.LibraryBackupCodec
import com.example.ui.util.ListeningAnalytics
import com.example.ui.util.LyricsSyncCodec
import com.example.ui.util.SmartPlaylistEvaluator
import com.example.ui.viewmodel.LibraryUiState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import androidx.compose.animation.ExperimentalSharedTransitionApi

@OptIn(ExperimentalSharedTransitionApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class V7FeaturesAndUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun stereoProcessor_appliesMidSideWidthAnd10BandDspFiltering() {
        val (narrowL, narrowR) = StereoBalanceAudioProcessor.applyStereoWidth(0.8f, 0.2f, 0.0f)
        assertEquals(0.5f, narrowL, 0.001f)
        assertEquals(0.5f, narrowR, 0.001f)

        val (unityL, unityR) = StereoBalanceAudioProcessor.applyStereoWidth(0.8f, 0.2f, 1.0f)
        assertEquals(0.8f, unityL, 0.001f)
        assertEquals(0.2f, unityR, 0.001f)

        val (wideL, wideR) = StereoBalanceAudioProcessor.applyStereoWidth(0.8f, 0.2f, 2.0f)
        assertTrue(wideL > 0.8f)
        assertTrue(wideR < 0.2f)

        val boostCoeffs = StereoBalanceAudioProcessor.computeBiquadCoefficients(
            sampleRateHz = 44100,
            freqHz = 1000,
            gainDb = 6.0f
        )
        assertFalse(boostCoeffs.isUnity)

        val processor = StereoBalanceAudioProcessor()
        val format = AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)
        val outFormat = processor.configure(format)
        assertEquals(2, outFormat.channelCount)
        processor.setDspBandLevelsMb(listOf(600, 300, 0, 0, 0, 400, 0, 0, 0, 0))
        processor.setStereoWidth(1.5f)
        processor.flush()

        val frames = 16
        val input = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        repeat(frames) { idx ->
            val l = if (idx % 2 == 0) (12000).toShort() else (-6000).toShort()
            val r = if (idx % 2 == 0) (4000).toShort() else (-2000).toShort()
            input.putShort(l)
            input.putShort(r)
        }
        input.flip()

        processor.queueInput(input)
        val processed = processor.output
        assertEquals(frames * 4, processed.remaining())
        assertTrue(processor.getMeterSnapshot().leftLevel > 0f)
    }

    @Test
    fun zeroGapAlbumMode_skipsCrossfadeOnlyForMatchingNamedAlbums() {
        assertTrue(
            SonicBloomPlaybackService.shouldSkipCrossfadeForAlbum(
                zeroGapAlbumMode = true,
                outgoingAlbum = "Afterglow",
                incomingAlbum = "afterglow "
            )
        )
        assertFalse(
            SonicBloomPlaybackService.shouldSkipCrossfadeForAlbum(
                zeroGapAlbumMode = false,
                outgoingAlbum = "Afterglow",
                incomingAlbum = "Afterglow"
            )
        )
        assertFalse(
            SonicBloomPlaybackService.shouldSkipCrossfadeForAlbum(
                zeroGapAlbumMode = true,
                outgoingAlbum = "Afterglow",
                incomingAlbum = "Different Album"
            )
        )
        assertFalse(
            SonicBloomPlaybackService.shouldSkipCrossfadeForAlbum(
                zeroGapAlbumMode = true,
                outgoingAlbum = "Single / Unknown Album",
                incomingAlbum = "Single / Unknown Album"
            )
        )
    }

    @Test
    fun longTrackResumeThreshold_andOutputRouteFallbackWorkAsExpected() {
        val shortTrack = sampleTrack("s1", "Short", durationMs = 240_000L, resumePositionMs = 120_000L)
        assertEquals(0L, PlaybackController.resolveLongTrackResumePosition(shortTrack))

        val longTrackSaved = sampleTrack("l1", "Live Mix", durationMs = 1_800_000L, resumePositionMs = 420_000L)
        assertEquals(420_000L, PlaybackController.resolveLongTrackResumePosition(longTrackSaved))

        val longTrackNearEnd = sampleTrack("l2", "Finished Mix", durationMs = 1_800_000L, resumePositionMs = 1_795_000L)
        assertEquals(0L, PlaybackController.resolveLongTrackResumePosition(longTrackNearEnd))

        val defaultRoute = PlaybackController.resolveOutputRoute(null)
        assertEquals(AudioOutputRoute.SPEAKER, defaultRoute.route)
    }

    @Test
    fun roomMigration5To6_createsV7TablesAndPreservesExistingData(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_v5_to_v6.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(5) {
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
                        db.execSQL("INSERT INTO `favorite_tracks` VALUES ('t1', 12345)")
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
            val dao = roomDb.sonicBloomDao()
            assertEquals(listOf("t1"), dao.observeFavorites().first().map { it.trackId })

            dao.upsertTrackAnnotation(
                TrackAnnotationEntity(
                    trackId = "t1",
                    rating = 5,
                    moodTagsCsv = "Chill,Focus",
                    resumePositionMs = 150_000L
                )
            )
            assertEquals(5, dao.getTrackAnnotation("t1")?.rating)

            val smartId = dao.upsertCustomSmartPlaylist(
                CustomSmartPlaylistEntity(
                    name = "5-Star Lossless",
                    rulesJson = "{\"matchAll\":true,\"rules\":[]}"
                )
            )
            assertTrue(smartId > 0L)

            dao.upsertDailyListeningStat(
                DailyListeningStatEntity(epochDay = 20000L, playCount = 4, listeningMs = 600_000L)
            )
            assertEquals(4, dao.getDailyListeningStat(20000L)?.playCount)

            dao.upsertDeviceEqProfile(
                DeviceEqProfileEntity(
                    routeType = AudioOutputRoute.BLUETOOTH.name,
                    dspBandLevelsCsv = "200,100,0,0,0,0,0,150,200,100",
                    preampDb = 1.5f,
                    stereoWidth = 1.25f
                )
            )
            assertEquals(1.25f, dao.getDeviceEqProfile(AudioOutputRoute.BLUETOOTH.name)?.stereoWidth ?: 0f, 0.01f)
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun smartPlaylistEvaluator_evaluatesAllAndAnyRulesCorrectly() {
        val tracks = listOf(
            sampleTrack("1", "HiFi Sunset", genre = "Electronic", rating = 5, moodTags = listOf("Chill"), mimeType = "audio/flac", playCount = 6, durationMs = 700_000L),
            sampleTrack("2", "Acoustic Morning", genre = "Indie", rating = 4, moodTags = listOf("Focus"), mimeType = "audio/mpeg", playCount = 1, durationMs = 180_000L),
            sampleTrack("3", "Unplayed Gem", genre = "Jazz", rating = 2, moodTags = listOf("Chill"), mimeType = "audio/flac", playCount = 0, durationMs = 240_000L)
        )

        val strictRules = SmartPlaylistRuleSet(
            matchAll = true,
            rules = listOf(
                SmartPlaylistRule(SmartRuleField.RATING_AT_LEAST, "4"),
                SmartPlaylistRule(SmartRuleField.LOSSLESS_ONLY, "true"),
                SmartPlaylistRule(SmartRuleField.MOOD_CONTAINS, "chill"),
                SmartPlaylistRule(SmartRuleField.MIN_DURATION_MIN, "10")
            )
        )
        assertEquals(listOf("1"), SmartPlaylistEvaluator.matchingTracks(tracks, strictRules).map { it.id })

        val anyRules = SmartPlaylistRuleSet(
            matchAll = false,
            rules = listOf(
                SmartPlaylistRule(SmartRuleField.GENRE_CONTAINS, "indie"),
                SmartPlaylistRule(SmartRuleField.MAX_PLAYS, "0")
            )
        )
        assertEquals(listOf("2", "3"), SmartPlaylistEvaluator.matchingTracks(tracks, anyRules).map { it.id })
    }

    @Test
    fun folderTreeBuilder_buildsNestedHierarchyAndCollectsRecursiveTracks() {
        val tracks = listOf(
            sampleTrack("a", "Intro", relativeFolderPath = "Music/Electronic"),
            sampleTrack("b", "Deep Set", relativeFolderPath = "Music/Electronic/Mixes"),
            sampleTrack("c", "Ballad", relativeFolderPath = "Music/Acoustic")
        )
        val root = FolderTreeBuilder.buildRoot(tracks)
        assertEquals(3, root.totalTrackCount)
        assertEquals(listOf("Music"), root.childFolders.map { it.name })

        val music = FolderTreeBuilder.findNode(root, "Music")
        assertEquals(listOf("Acoustic", "Electronic"), music.childFolders.map { it.name })

        val electronic = FolderTreeBuilder.findNode(root, "Music/Electronic")
        assertEquals(1, electronic.directTrackCount)
        assertEquals(2, electronic.totalTrackCount)
        assertEquals(setOf("a", "b"), FolderTreeBuilder.collectTracksRecursive(electronic).map { it.id }.toSet())
    }

    @Test
    fun lyricsSyncCodec_andListeningAnalytics_andBackupV2WorkCorrectly() {
        val parsed = LyricsSyncCodec.parseEditableLines("[ar:Kairo]\n[00:05.50]First line\nSecond line")
        assertEquals(2, parsed.size)
        assertEquals(5500L, parsed[0].timestampMs)
        assertEquals(null, parsed[1].timestampMs)
        val encodedLrc = LyricsSyncCodec.encodeLrc(parsed)
        assertTrue(encodedLrc.contains("[00:05.50]First line"))

        val today = 20_000L
        val summary = ListeningAnalytics.compute(
            stats = listOf(
                DailyListeningStatEntity(today - 10L, playCount = 3, listeningMs = 300_000L),
                DailyListeningStatEntity(today - 9L, playCount = 2, listeningMs = 200_000L),
                DailyListeningStatEntity(today - 8L, playCount = 1, listeningMs = 120_000L),
                DailyListeningStatEntity(today - 1L, playCount = 2, listeningMs = 180_000L),
                DailyListeningStatEntity(today, playCount = 5, listeningMs = 600_000L)
            ),
            todayEpochDay = today
        )
        assertEquals(2, summary.currentStreakDays)
        assertEquals(3, summary.longestStreakDays)
        assertEquals(7, summary.weeklyBars.size)
        assertEquals(84, summary.heatmapDays.size)
        assertEquals(10, summary.weeklyBars.last().minutes)

        val snapshot = LibraryBackupCodec.buildSnapshot(
            favorites = listOf(FavoriteTrackEntity("t1", 100L)),
            playlists = emptyList(),
            playHistory = listOf(PlayHistoryEntity("t1", 3, 200L)),
            bookmarks = emptyList(),
            overrides = emptyList(),
            lyrics = listOf(TrackLyricsEntity("t1", encodedLrc, "Synced .lrc")),
            eqPresets = emptyList(),
            annotations = listOf(TrackAnnotationEntity("t1", rating = 5, moodTagsCsv = "Chill", resumePositionMs = 45_000L)),
            smartPlaylists = listOf(CustomSmartPlaylistEntity(1L, "Chill 5s", "{\"matchAll\":true,\"rules\":[]}")),
            dailyStats = listOf(DailyListeningStatEntity(today, 5, 600_000L)),
            deviceProfiles = listOf(DeviceEqProfileEntity("BLUETOOTH", "100,0,0,0,0,0,0,0,0,0", preampDb = 2f, stereoWidth = 1.4f))
        )
        val decoded = LibraryBackupCodec.decode(LibraryBackupCodec.encode(snapshot)).getOrThrow()
        assertEquals(4, decoded.schemaVersion)
        assertEquals(5, decoded.trackAnnotations.single().rating)
        assertEquals("Chill 5s", decoded.customSmartPlaylists.single().name)
        assertEquals(1.4f, decoded.deviceEqProfiles.single().stereoWidth, 0.01f)
    }

    @Test
    fun equalizerBottomSheet_exposesV7RoutesStereoWidthAnd10BandDsp() {
        var selectedRoute: AudioOutputRoute? = null
        var savedRoute: AudioOutputRoute? = null
        var resetDsp = false

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                EqualizerBottomSheet(
                    equalizerState = EqualizerState(
                        isAvailable = true,
                        isEnabled = true,
                        dspBands = default10BandEq(),
                        stereoWidth = 1.2f,
                        activeOutputRoute = AudioOutputRoute.SPEAKER,
                        autoSwitchByOutput = true
                    ),
                    presets = listOf("Flat", "Bass Boost"),
                    onDismiss = {},
                    onToggleEnabled = {},
                    onSelectPreset = {},
                    onBandLevelChange = { _, _ -> },
                    onBassBoostChange = {},
                    onResetDspBands = { resetDsp = true },
                    onSelectOutputRoute = { selectedRoute = it },
                    onSaveCurrentProfileForRoute = { savedRoute = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_route_BLUETOOTH").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(AudioOutputRoute.BLUETOOTH, selectedRoute)
        composeTestRule.onNodeWithTag("eq_save_route_button").performScrollTo().performClick()
        assertEquals(AudioOutputRoute.SPEAKER, savedRoute)
        composeTestRule.onNodeWithTag("eq_auto_switch_route").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_stereo_width_slider").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_dsp_band_0").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_dsp_reset_button").performScrollTo().performClick()
        assertTrue(resetDsp)
    }

    @Test
    fun queueBottomSheet_togglesAndClearsSessionHistory() {
        var historyTrackClicked: String? = null
        var clearedHistory = false
        val queue = listOf(sampleTrack("q1", "Current Song"))
        val history = listOf(sampleTrack("h1", "Earlier Song"))

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                QueueBottomSheet(
                    queue = queue,
                    currentIndex = 0,
                    isPlaying = true,
                    onDismiss = {},
                    onJumpToIndex = {},
                    onMoveItem = { _, _ -> },
                    onRemoveIndex = {},
                    onClearQueue = {},
                    queueHistory = history,
                    onJumpToHistoryTrack = { historyTrackClicked = it.id },
                    onClearHistory = { clearedHistory = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("queue_history_toggle").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("queue_history_row_0").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("h1", historyTrackClicked)
        composeTestRule.onNodeWithTag("queue_history_clear").performClick()
        assertTrue(clearedHistory)
    }

    @Test
    fun trackDetailsDialog_updatesRatingsAndMoodTags() {
        var rated = 0
        var moodsSaved: List<String> = emptyList()
        val track = sampleTrack("r1", "Night Drive")

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                TrackDetailsDialog(
                    track = track,
                    onDismiss = {},
                    onSetRating = { rated = it },
                    onSetMoodTags = { moodsSaved = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("track_rating_star_4").performScrollTo().performClick()
        assertEquals(4, rated)

        composeTestRule.onNodeWithTag("track_mood_chip_Chill").performScrollTo().performClick()
        assertTrue(moodsSaved.contains("Chill"))

        composeTestRule.onNodeWithTag("track_mood_custom_input").performScrollTo().performTextReplacement("Synth")
        composeTestRule.onNodeWithTag("track_mood_add_button").performScrollTo().performClick()
        assertTrue(moodsSaved.contains("Synth"))
    }

    @Test
    fun listeningInsightsSheet_rendersStreaksWeeklyBarsAndHeatmap() {
        val today = 20_000L
        val summary = ListeningAnalytics.compute(
            listOf(DailyListeningStatEntity(today, playCount = 4, listeningMs = 420_000L)),
            todayEpochDay = today
        )
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                ListeningInsightsSheet(
                    insights = ListeningInsights(
                        totalPlays = 12,
                        totalListeningMs = 1_200_000L,
                        currentStreakDays = summary.currentStreakDays,
                        longestStreakDays = summary.longestStreakDays,
                        heatmapDays = summary.heatmapDays,
                        weeklyBars = summary.weeklyBars
                    ),
                    onDismiss = {},
                    onPlayTrack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("insights_streak_badge").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("insights_weekly_chart").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("insights_heatmap_grid").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun smartPlaylistBuilderSheet_savesCustomRuleMix() {
        var savedName = ""
        var savedRules = SmartPlaylistRuleSet()

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                SmartPlaylistBuilderSheet(
                    allTracks = listOf(
                        sampleTrack("1", "Aurora", rating = 5, mimeType = "audio/flac"),
                        sampleTrack("2", "Dust", rating = 2, mimeType = "audio/mpeg")
                    ),
                    onSave = { _, name, rules ->
                        savedName = name
                        savedRules = rules
                    },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_builder_name_input").performTextReplacement("Rated Mix")
        composeTestRule.onNodeWithTag("smart_builder_match_any").performClick()
        composeTestRule.onNodeWithTag("smart_builder_save_button").performScrollTo().performClick()

        assertEquals("Rated Mix", savedName)
        assertFalse(savedRules.matchAll)
        assertTrue(savedRules.rules.isNotEmpty())
    }

    @Test
    fun lyricsSyncStudioSheet_stampsUndoesAndSavesLrc() {
        var savedLrc = ""
        var savedIsSynced = false

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                LyricsSyncStudioSheet(
                    trackTitle = "Aurora",
                    initialRawLyrics = "Line one\nLine two",
                    currentPositionMs = 12_500L,
                    isPlaying = true,
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSaveLyrics = { raw, synced ->
                        savedLrc = raw
                        savedIsSynced = synced
                    },
                    onExportLrc = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lyrics_studio_tab_sync").performClick()
        composeTestRule.onNodeWithTag("lyrics_studio_stamp_button").performClick()
        composeTestRule.onNodeWithTag("lyrics_studio_undo_button").performClick()
        composeTestRule.onNodeWithTag("lyrics_studio_stamp_button").performClick()
        composeTestRule.onNodeWithTag("lyrics_studio_save_button").performClick()

        assertTrue(savedIsSynced)
        assertTrue(savedLrc.contains("[00:12.50]Line one"))
    }

    @Test
    fun homeCustomizeDialog_andHomeScreen_respectSectionVisibilityAndQuickResume() {
        var savedLayout: List<HomeSectionConfig> = emptyList()
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                HomeCustomizeDialog(
                    layoutConfig = defaultHomeLayout(),
                    onSaveLayout = { savedLayout = it },
                    onResetDefault = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_customize_switch_QUICK_RESUME").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("home_customize_save").performClick()
        assertFalse(savedLayout.first { it.key == HomeSectionKey.QUICK_RESUME.name }.visible)
    }

    @Test
    fun homeScreen_rendersQuickResumeCardAndCustomizeTrigger() {
        var resumedId: String? = null
        var customizeClicked = false
        val track = sampleTrack("qr1", "Long Podcast Mix", durationMs = 1_200_000L, resumePositionMs = 300_000L)

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                HomeScreen(
                    libraryState = LibraryUiState(
                        allTracks = listOf(track),
                        hasAudioPermission = true,
                        homeLayoutConfig = defaultHomeLayout()
                    ),
                    currentTrackId = track.id,
                    isPlaying = false,
                    sleepTimer = SleepTimerState(),
                    onCycleTheme = {},
                    onOpenSettings = {},
                    onRequestAudioPermission = {},
                    onOpenAppSettings = {},
                    onImportAudioFiles = {},
                    onRescanLibrary = {},
                    onDismissError = {},
                    onShuffleAll = {},
                    onOpenEqualizer = {},
                    onOpenSleepTimer = {},
                    onPlayTracks = { _, _ -> },
                    onToggleFavorite = {},
                    onTrackMoreClick = {},
                    onOpenFolder = {},
                    onNavigateToTracks = {},
                    currentTrack = track,
                    currentPositionMs = 300_000L,
                    onResumeQuickTrack = { resumedId = it.id },
                    onOpenCustomizeHome = { customizeClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_customize_button").assertIsDisplayed().performClick()
        assertTrue(customizeClicked)
        composeTestRule.onNodeWithTag("home_quick_resume_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_quick_resume_button").performClick()
        assertEquals("qr1", resumedId)
    }

    @Test
    fun browseScreen_navigatesHierarchicalFoldersAndBreadcrumbs() {
        val tracks = listOf(
            sampleTrack("f1", "Intro", relativeFolderPath = "Music"),
            sampleTrack("f2", "Mix", relativeFolderPath = "Music/Mixes")
        )
        val root = FolderTreeBuilder.buildRoot(tracks)

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                BrowseScreen(
                    libraryState = LibraryUiState(
                        allTracks = tracks,
                        browseTab = BrowseTab.FOLDERS,
                        folderTreeRoot = root
                    ),
                    onCycleTheme = {},
                    onOpenSettings = {},
                    onBrowseSearchChange = {},
                    onSelectTab = {},
                    onOpenAlbum = {},
                    onOpenArtist = {},
                    onOpenFolder = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("browse_subfolder_Music").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("browse_subfolder_Mixes").assertIsDisplayed()
        composeTestRule.onNodeWithTag("browse_folder_breadcrumb_root").performClick()
        composeTestRule.onNodeWithTag("browse_subfolder_Music").assertIsDisplayed()
    }

    @Test
    fun playlistsScreen_showsCustomSmartMixesAndOpensBuilder() {
        var newMixClicked = false
        var openedSmartId: Long? = null

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                PlaylistsScreen(
                    libraryState = LibraryUiState(
                        customSmartPlaylists = listOf(
                            CustomSmartPlaylist(
                                id = 42L,
                                name = "5-Star Chill",
                                ruleSet = SmartPlaylistRuleSet(true, listOf(SmartPlaylistRule(SmartRuleField.RATING_AT_LEAST, "5"))),
                                trackIds = listOf("t1"),
                                coverArtUri = null
                            )
                        )
                    ),
                    onCycleTheme = {},
                    onOpenSettings = {},
                    onOpenSmartPlaylist = {},
                    onOpenPlaylist = {},
                    isDuplicatePlaylistName = { _, _ -> false },
                    onCreatePlaylist = {},
                    onRenamePlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onCreateSmartMix = { newMixClicked = true },
                    onOpenCustomSmartPlaylist = { openedSmartId = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playlists_lazy_list")
            .performScrollToNode(hasTestTag("playlists_new_smart_mix_button"))
        composeTestRule.onNodeWithTag("playlists_new_smart_mix_button").assertIsDisplayed().performClick()
        assertTrue(newMixClicked)
        composeTestRule.onNodeWithTag("playlists_lazy_list")
            .performScrollToNode(hasTestTag("custom_smart_playlist_card_42"))
        composeTestRule.onNodeWithTag("custom_smart_playlist_card_42").assertIsDisplayed().performClick()
        assertEquals(42L, openedSmartId)
    }

    @Test
    fun nowPlayingScreen_supportsSwipeSkipRouteBadgeResumePromptAndFullBleedStage() {
        var skippedNext = false
        var skippedPrev = false
        var startedOver = false
        var openedEq = false
        val longTrack = sampleTrack("np1", "Deep Ambient Set", durationMs = 900_000L, resumePositionMs = 240_000L)

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                NowPlayingScreen(
                    playbackState = PlaybackUiState(
                        queue = listOf(longTrack),
                        currentIndex = 0,
                        currentTrack = longTrack,
                        durationMs = 900_000L,
                        positionMs = 240_000L,
                        activeRouteInfo = DeviceRouteInfo(AudioOutputRoute.BLUETOOTH, "Pixel Buds"),
                        pendingResumePromptTrackId = longTrack.id
                    ),
                    onClose = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSeekRelative = {},
                    onSkipNext = { skippedNext = true },
                    onSkipPrevious = { skippedPrev = true },
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onToggleFavorite = {},
                    onOpenEqualizer = { openedEq = true },
                    onOpenSleepTimer = {},
                    onOpenSpeedDialog = {},
                    onOpenQueue = {},
                    onMoreOptions = {},
                    onClearError = {},
                    onStartOver = { startedOver = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("np_output_route_badge").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(openedEq)

        composeTestRule.onNodeWithTag("np_start_over_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(startedOver)

        composeTestRule.onNodeWithTag("np_artwork_stage").performScrollTo().performTouchInput { swipeLeft() }
        assertTrue(skippedNext)

        composeTestRule.onNodeWithTag("np_artwork_stage").performTouchInput { swipeRight() }
        assertTrue(skippedPrev)

        composeTestRule.onNodeWithTag("np_fullscreen_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_collapse").assertDoesNotExist()
    }

    private fun sampleTrack(
        id: String,
        title: String,
        artist: String = "Kairo",
        album: String = "Afterglow",
        folder: String = "Studio",
        relativeFolderPath: String = folder,
        mimeType: String = "audio/mpeg",
        genre: String = "",
        bitrate: Int = 320,
        durationMs: Long = 195_000L,
        sizeBytes: Long = 6_200_000L,
        playCount: Int = 0,
        rating: Int = 0,
        moodTags: List<String> = emptyList(),
        resumePositionMs: Long = 0L
    ) = AudioTrack(
        id = id,
        contentUri = "content://media/$id",
        title = title,
        artist = artist,
        album = album,
        albumId = 1L,
        durationMs = durationMs,
        albumArtUri = null,
        folderName = folder,
        mimeType = mimeType,
        bitrateKbps = bitrate,
        sizeBytes = sizeBytes,
        dateAddedSec = 1700000000L,
        playCount = playCount,
        genre = genre,
        rating = rating,
        moodTags = moodTags,
        resumePositionMs = resumePositionMs,
        relativeFolderPath = relativeFolderPath
    )
}
