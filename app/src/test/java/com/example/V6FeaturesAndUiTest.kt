package com.example

import android.content.ComponentName
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CustomEqPresetEntity
import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.SonicBloomDatabase
import com.example.data.local.TrackBookmarkEntity
import com.example.data.local.TrackLyricsEntity
import com.example.data.local.TrackMetadataOverrideEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistSummary
import com.example.data.model.ArtworkStageMode
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioTrack
import com.example.data.model.DuplicateGroup
import com.example.data.model.EqualizerBandUi
import com.example.data.model.EqualizerState
import com.example.data.model.GenreSummary
import com.example.data.model.PlaylistInfo
import com.example.data.model.SleepTimerState
import com.example.data.model.TrackBookmark
import com.example.playback.PlaybackUiState
import com.example.playback.SonicBloomTileService
import com.example.playback.StereoBalanceAudioProcessor
import com.example.ui.components.BatchTagEditorDialog
import com.example.ui.components.DuplicateTracksSheet
import com.example.ui.components.EqualizerBottomSheet
import com.example.ui.components.GlobalSearchSheet
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.StudioSettingsSheet
import com.example.ui.components.TrackBookmarksSheet
import com.example.ui.components.TrackDetailsDialog
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.DuplicateTrackFinder
import com.example.ui.util.LibraryBackupCodec
import com.example.ui.util.RadioMixGenerator
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.computeGlobalSearchResults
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
class V6FeaturesAndUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun stereoProcessor_appliesMonoDownmixPreampAndSoftLimiter() {
        val linearBoost = StereoBalanceAudioProcessor.dbToLinear(6.0f)
        assertTrue(linearBoost in 1.95f..2.05f)
        assertEquals(1.0f, StereoBalanceAudioProcessor.dbToLinear(0.0f), 0.001f)

        val (monoL, monoR) = StereoBalanceAudioProcessor.processStereoSample(
            rawLeft = 0.6f,
            rawRight = -0.2f,
            monoDownmix = true,
            preampLinear = 1.0f,
            leftGain = 1.0f,
            rightGain = 1.0f
        )
        assertEquals(0.2f, monoL, 0.001f)
        assertEquals(0.2f, monoR, 0.001f)

        val (limitedL, _) = StereoBalanceAudioProcessor.processStereoSample(
            rawLeft = 0.9f,
            rawRight = 0.9f,
            monoDownmix = false,
            preampLinear = 3.5f,
            leftGain = 1.0f,
            rightGain = 1.0f
        )
        assertTrue(limitedL <= 1.0f && limitedL > 0.85f)
    }

    @Test
    fun duplicateTrackFinder_detectsTagAndSignatureMatches() {
        val tracks = listOf(
            sampleTrack("a1", "Midnight Bloom", artist = "Kairo", folder = "Music", bitrate = 320, durationMs = 195_000L, sizeBytes = 6_200_000L),
            sampleTrack("a2", "Midnight Bloom!", artist = "Kairo", folder = "Downloads", bitrate = 192, durationMs = 195_500L, sizeBytes = 4_100_000L),
            sampleTrack("b1", "Track 01 (Rip)", artist = "Unknown", folder = "Podcasts", bitrate = 256, durationMs = 240_100L, sizeBytes = 7_500_000L),
            sampleTrack("b2", "Different Name Copy", artist = "Other", folder = "Backup", bitrate = 256, durationMs = 240_400L, sizeBytes = 7_500_000L),
            sampleTrack("u1", "Unique Song", artist = "Sol", folder = "Music", bitrate = 320, durationMs = 120_000L, sizeBytes = 3_000_000L)
        )

        val groups = DuplicateTrackFinder.findDuplicates(tracks)
        assertEquals(2, groups.size)
        assertTrue(groups.any { g -> g.tracks.map { it.id }.containsAll(listOf("a1", "a2")) })
        assertTrue(groups.any { g -> g.tracks.map { it.id }.containsAll(listOf("b1", "b2")) })
    }

    @Test
    fun radioMixGenerator_prioritizesMatchingGenreArtistAndSkipsQueued() {
        val seed = sampleTrack("s1", "Seed", artist = "Kairo", genre = "Synthwave")
        val queued = sampleTrack("q1", "Already Queued", artist = "Kairo", genre = "Synthwave")
        val sameGenreAndArtist = sampleTrack("c1", "Best Match", artist = "Kairo", album = "Other Album", genre = "Synthwave")
        val sameGenre = sampleTrack("c2", "Genre Match", artist = "Nova", album = "B", genre = "Synthwave")
        val unrelated = sampleTrack("c3", "Rock Song", artist = "Stone", album = "C", genre = "Rock", playCount = 4)

        val mix = RadioMixGenerator.buildContinuation(
            seedTrack = seed,
            currentQueue = listOf(seed, queued),
            library = listOf(seed, queued, unrelated, sameGenre, sameGenreAndArtist),
            limit = 5
        )
        assertEquals(listOf("c1", "c2", "c3"), mix.map { it.id })
    }

    @Test
    fun libraryBackupCodec_roundTripsFullSnapshotJson() {
        val snapshot = LibraryBackupCodec.buildSnapshot(
            favorites = listOf(FavoriteTrackEntity("t1", 1000L)),
            playlists = listOf("Late Night" to listOf("t1", "t2")),
            playHistory = listOf(PlayHistoryEntity("t1", 7, 2000L)),
            bookmarks = listOf(TrackBookmarkEntity(id = 1L, trackId = "t1", positionMs = 45_000L, label = "Drop", createdAt = 3000L)),
            overrides = listOf(TrackMetadataOverrideEntity("t1", "Custom Title", "Kairo", "Vault", "Ambient", 2024, "file:///art.jpg", 4000L)),
            lyrics = listOf(TrackLyricsEntity("t1", "[00:01.00]Hello", "Synced .lrc", offsetMs = -250, updatedAt = 5000L)),
            eqPresets = listOf(CustomEqPresetEntity("Warm", "100,200,0,-100,150", 400, 250, 6000L))
        )

        val encoded = LibraryBackupCodec.encode(snapshot)
        val decoded = LibraryBackupCodec.decode(encoded).getOrThrow()

        assertEquals(listOf("t1"), decoded.favoriteTrackIds)
        assertEquals("Late Night", decoded.playlists.single().name)
        assertEquals(45_000L, decoded.bookmarks.single().positionMs)
        assertEquals("Ambient", decoded.metadataOverrides.single().genre)
        assertEquals(2024, decoded.metadataOverrides.single().year)
        assertEquals(-250, decoded.lyrics.single().offsetMs)
        assertEquals("Warm", decoded.customEqPresets.single().name)
    }

    @Test
    fun roomMigration4To5_preservesDataAndCreatesBookmarksAndTagColumns(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_v4_to_v5.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `favorite_tracks` (`trackId` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `play_history` (`trackId` TEXT NOT NULL, `playCount` INTEGER NOT NULL, `lastPlayedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `playlist_tracks` (`playlistId` INTEGER NOT NULL, `trackId` TEXT NOT NULL, `position` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`playlistId`, `trackId`), FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId` ON `playlist_tracks` (`playlistId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `imported_tracks` (`id` TEXT NOT NULL, `contentUri` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `mimeType` TEXT NOT NULL, `bitrateKbps` INTEGER, `sizeBytes` INTEGER NOT NULL, `folderName` TEXT NOT NULL, `albumArtUri` TEXT, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `track_lyrics` (`trackId` TEXT NOT NULL, `rawLyrics` TEXT NOT NULL, `sourceLabel` TEXT NOT NULL, `offsetMs` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `track_metadata_overrides` (`trackId` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `custom_eq_presets` (`name` TEXT NOT NULL, `bandLevelsCsv` TEXT NOT NULL, `bassBoostStrength` INTEGER NOT NULL, `virtualizerStrength` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`name`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `waveform_peaks` (`trackId` TEXT NOT NULL, `fileSignature` TEXT NOT NULL, `peaksCsv` TEXT NOT NULL, `suggestedGainDb` REAL NOT NULL, `replayGainDb` REAL, `sampleRateHz` INTEGER NOT NULL DEFAULT 0, `channelCount` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("INSERT INTO `track_metadata_overrides` VALUES ('t1', 'Legacy Title', 'Legacy Artist', 'Legacy Album', 100)")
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
            val overrides = dao.observeMetadataOverrides().first()
            assertEquals("Legacy Title", overrides.single().title)
            assertEquals("", overrides.single().genre)
            assertEquals(0, overrides.single().year)

            dao.insertBookmark(
                TrackBookmarkEntity(trackId = "t1", positionMs = 92_000L, label = "Bridge", createdAt = 500L)
            )
            val bookmarks = dao.observeBookmarksForTrack("t1").first()
            assertEquals(1, bookmarks.size)
            assertEquals("Bridge", bookmarks.single().label)
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun computeGlobalSearchResults_groupsTracksAlbumsArtistsGenresAndPlaylists() {
        val state = LibraryUiState(
            allTracks = listOf(sampleTrack("t1", "Solar Flare", artist = "Neon Pulse", album = "Solaris", genre = "Synthwave")),
            albums = listOf(AlbumSummary("Solaris||Neon Pulse", "Solaris", "Neon Pulse", null, 1, 180_000L, 2024)),
            artists = listOf(ArtistSummary("Solar Collective", 3, 1, null)),
            genres = listOf(GenreSummary("Solar Ambient", 2, 300_000L, null)),
            playlists = listOf(PlaylistInfo(10L, "Solar Drive Mix", listOf("t1"), null))
        )

        val results = computeGlobalSearchResults("solar", state)
        assertEquals(1, results.tracks.size)
        assertEquals(1, results.albums.size)
        assertEquals(1, results.artists.size)
        assertEquals(1, results.genres.size)
        assertEquals(1, results.playlists.size)
        assertFalse(results.isEmpty)
    }

    @Test
    fun quickSettingsTileService_isRegisteredInManifest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val serviceInfo = context.packageManager.getServiceInfo(
            ComponentName(context, SonicBloomTileService::class.java),
            0
        )
        assertNotNull(serviceInfo)
    }

    @Test
    fun equalizerBottomSheet_exposesV6PreampAndMonoControls() {
        var monoChanged = false

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                EqualizerBottomSheet(
                    equalizerState = EqualizerState(
                        isEnabled = true,
                        isAvailable = true,
                        bands = listOf(EqualizerBandUi(0, 60, 0))
                    ),
                    presets = listOf("Flat"),
                    onDismiss = {},
                    onToggleEnabled = {},
                    onSelectPreset = {},
                    onBandLevelChange = { _, _ -> },
                    onBassBoostChange = {},
                    preampGainDb = 3.5f,
                    monoDownmixEnabled = false,
                    onMonoDownmixChange = { monoChanged = it }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_preamp_slider").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_mono_downmix_switch").performScrollTo().performClick()
        assertTrue(monoChanged)
    }

    @Test
    fun sleepTimerDialog_exposesV6FadeOutOption() {
        var fadeChanged = false

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                SleepTimerDialog(
                    sleepTimer = SleepTimerState(remainingMs = 60_000L, fadeOutEnabled = false),
                    onDismiss = {},
                    onSelectMinutes = {},
                    onSelectEndOfTrack = {},
                    onCancelTimer = {},
                    onToggleFadeOut = { fadeChanged = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sleep_timer_fade_switch").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(fadeChanged)
    }

    @Test
    fun nowPlayingScreen_switchesBetweenCoverVinylAndSpectrumStages() {
        var stage = ArtworkStageMode.COVER
        val track = sampleTrack("np1", "Orbit")

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                NowPlayingScreen(
                    playbackState = PlaybackUiState(
                        currentTrack = track,
                        queue = listOf(track),
                        currentIndex = 0,
                        isPlaying = true,
                        positionMs = 15_000L,
                        durationMs = 180_000L
                    ),
                    onClose = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSeekRelative = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onToggleFavorite = {},
                    onOpenEqualizer = {},
                    onOpenSleepTimer = {},
                    onOpenSpeedDialog = {},
                    onOpenQueue = {},
                    onMoreOptions = {},
                    onClearError = {},
                    artworkStageMode = ArtworkStageMode.SPECTRUM,
                    onSelectArtworkStageMode = { stage = it },
                    liveAudioMeter = AudioMeterSnapshot(0.6f, 0.55f, List(16) { 0.4f }),
                    bookmarkCount = 2
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("np_live_spectrum_stage").assertIsDisplayed()
        composeTestRule.onNodeWithTag("np_live_vu_meter").assertIsDisplayed()
        composeTestRule.onNodeWithTag("np_stage_mode_VINYL").performScrollTo().performClick()
        assertEquals(ArtworkStageMode.VINYL, stage)
        composeTestRule.onNodeWithTag("np_bookmarks_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun trackBookmarksSheet_addsAndSeeksBookmarks() {
        var addedNote: String? = null
        var seekPos: Long? = null

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                TrackBookmarksSheet(
                    trackTitle = "Long Set Mix",
                    currentPositionMs = 125_000L,
                    bookmarks = listOf(TrackBookmark(1L, "t1", 60_000L, "Intro Drop", 10L)),
                    onAddBookmark = { addedNote = it },
                    onSeekToBookmark = { seekPos = it },
                    onDeleteBookmark = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bookmark_note_input").performTextReplacement("Peak Synth")
        composeTestRule.onNodeWithTag("bookmark_add_button").performClick()
        assertEquals("Peak Synth", addedNote)
        composeTestRule.onNodeWithTag("bookmark_row_1").performClick()
        assertEquals(60_000L, seekPos)
    }

    @Test
    fun batchTagEditorDialog_appliesGenreOverride() {
        var batchGenre: String? = null

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                BatchTagEditorDialog(
                    selectedCount = 3,
                    onDismiss = {},
                    onApply = { _, _, genre, _ -> batchGenre = genre }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("batch_tag_genre_input").performTextReplacement("Ambient")
        composeTestRule.onNodeWithTag("batch_tag_apply_button").performClick()
        assertEquals("Ambient", batchGenre)
    }

    @Test
    fun duplicateTracksSheet_rendersDuplicateGroups() {
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                DuplicateTracksSheet(
                    groups = listOf(
                        DuplicateGroup(
                            key = "g1",
                            reason = "Same title & artist",
                            tracks = listOf(sampleTrack("d1", "Echo", folder = "Downloads"))
                        )
                    ),
                    onPlayTrack = {},
                    onExcludeFolder = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("duplicate_group_0").assertIsDisplayed()
        composeTestRule.onNodeWithText("Echo").assertIsDisplayed()
    }

    @Test
    fun studioSettingsSheet_exposesV6ShakeBackupAndDuplicateControls() {
        var openedDuplicateFinder = false
        var exportedBackup = false

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                StudioSettingsSheet(
                    libraryState = LibraryUiState(shakeToSkipEnabled = true),
                    onDismiss = {},
                    onSelectThemeMode = {},
                    onOpenEqualizer = {},
                    onRescanLibrary = {},
                    onImportAudioFiles = {},
                    duplicateGroupCount = 2,
                    onOpenDuplicateFinder = { openedDuplicateFinder = true },
                    onExportJsonBackup = { exportedBackup = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_shake_to_skip_switch").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_export_json_button").performScrollTo().performClick()
        assertTrue(exportedBackup)
        composeTestRule.onNodeWithTag("settings_duplicate_finder_button").performScrollTo().performClick()
        assertTrue(openedDuplicateFinder)
    }

    @Test
    fun globalSearchSheet_rendersRecentChipsAndTriggersQueryChange() {
        var selectedRecent: String? = null

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                GlobalSearchSheet(
                    query = "",
                    results = computeGlobalSearchResults("", LibraryUiState()),
                    recentQueries = listOf("Aurora"),
                    onQueryChange = { selectedRecent = it },
                    onCommitQuery = {},
                    onClearRecentQueries = {},
                    onDismiss = {},
                    onPlayTrack = {},
                    onOpenAlbum = {},
                    onOpenArtist = {},
                    onOpenGenre = {},
                    onOpenPlaylist = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("global_search_recent_0").assertIsDisplayed().performClick()
        assertEquals("Aurora", selectedRecent)
    }

    @Test
    fun trackDetailsDialog_exposesPhotoPickerArtButtons() {
        var chooseArtClicked = false
        val track = sampleTrack("g1", "Aurora", genre = "Electronic").copy(hasCustomArtwork = true)

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                TrackDetailsDialog(
                    track = track,
                    onDismiss = {},
                    onChooseCustomArt = { chooseArtClicked = true },
                    onResetCustomArt = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("track_details_reset_art_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("track_details_choose_art_button").performScrollTo().performClick()
        assertTrue(chooseArtClicked)
    }

    private fun sampleTrack(
        id: String,
        title: String,
        artist: String = "Kairo",
        album: String = "Afterglow",
        folder: String = "Studio",
        genre: String = "",
        bitrate: Int = 320,
        durationMs: Long = 195_000L,
        sizeBytes: Long = 6_200_000L,
        playCount: Int = 0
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
        mimeType = "audio/mpeg",
        bitrateKbps = bitrate,
        sizeBytes = sizeBytes,
        dateAddedSec = 1700000000L,
        playCount = playCount,
        genre = genre
    )
}
