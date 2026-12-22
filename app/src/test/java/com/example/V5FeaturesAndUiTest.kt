package com.example

import android.content.Context
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PlayerPreferences
import com.example.data.local.SonicBloomDatabase
import com.example.data.local.TrackLyricsEntity
import com.example.data.local.WaveformPeakEntity
import com.example.data.model.AudioTrack
import com.example.data.model.BrowseTab
import com.example.data.model.EqualizerBandUi
import com.example.data.model.EqualizerState
import com.example.data.model.GenreSummary
import com.example.data.model.LyricsLine
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackLyrics
import com.example.data.model.TrackSortOption
import com.example.playback.PlaybackUiState
import com.example.playback.StereoBalanceAudioProcessor
import com.example.ui.components.EqualizerBottomSheet
import com.example.ui.components.PlaybackSpeedDialog
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.StudioSettingsSheet
import com.example.ui.screens.BrowseScreen
import com.example.ui.screens.DriveModeScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.TracksScreen
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.AudioTagInspector
import com.example.ui.util.LyricsParser
import com.example.ui.util.WaveformExtractor
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.computeLibraryUiState
import com.example.ui.viewmodel.computeListeningInsights
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

import androidx.compose.animation.ExperimentalSharedTransitionApi

@OptIn(ExperimentalSharedTransitionApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class V5FeaturesAndUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun audioTagInspector_parsesId3TxxxVorbisR128AndDiscTrackNumbers() {
        val txxxPayload = ByteArrayOutputStream().apply {
            write(0)
            write("REPLAYGAIN_TRACK_GAIN".toByteArray(Charsets.ISO_8859_1))
            write(0)
            write("-4.25 dB".toByteArray(Charsets.ISO_8859_1))
        }.toByteArray()
        val id3Stream = ByteArrayOutputStream().apply {
            write("ID3".toByteArray(Charsets.ISO_8859_1))
            write(3)
            write(0)
            write(0)
            val totalSize = 10 + txxxPayload.size
            write((totalSize shr 21) and 0x7F)
            write((totalSize shr 14) and 0x7F)
            write((totalSize shr 7) and 0x7F)
            write(totalSize and 0x7F)
            write("TXXX".toByteArray(Charsets.ISO_8859_1))
            write((txxxPayload.size shr 24) and 0xFF)
            write((txxxPayload.size shr 16) and 0xFF)
            write((txxxPayload.size shr 8) and 0xFF)
            write(txxxPayload.size and 0xFF)
            write(0)
            write(0)
            write(txxxPayload)
        }.toByteArray()

        val id3Gain = AudioTagInspector.extractReplayGainFromBytes(id3Stream)
        assertNotNull(id3Gain)
        assertEquals(-4.25f, id3Gain!!, 0.01f)

        val vorbisBytes = "OggS....REPLAYGAIN_TRACK_GAIN=+1.75 dB....".toByteArray(Charsets.ISO_8859_1)
        val vorbisGain = AudioTagInspector.extractReplayGainFromBytes(vorbisBytes)
        assertEquals(1.75f, vorbisGain!!, 0.01f)

        val opusBytes = "OpusTags....R128_TRACK_GAIN=-512....".toByteArray(Charsets.ISO_8859_1)
        val opusGain = AudioTagInspector.extractReplayGainFromBytes(opusBytes)
        assertEquals(-2.0f, opusGain!!, 0.01f)

        assertEquals(7 to 2, AudioTagInspector.parseTrackAndDiscNumber(2007, 0))
        assertEquals(11 to 3, AudioTagInspector.parseTrackAndDiscNumber(11, 3))

        assertEquals(-4.25f, WaveformExtractor.resolveEffectiveGainDb(-4.25f, 3.0f), 0.01f)
        assertEquals(3.0f, WaveformExtractor.resolveEffectiveGainDb(null, 3.0f), 0.01f)
    }

    @Test
    fun stereoBalanceProcessor_computesChannelGainsAcrossLeftCenterRight() {
        assertEquals(1.0f to 1.0f, StereoBalanceAudioProcessor.computeChannelGains(0.0f))

        val (lLeft, rLeft) = StereoBalanceAudioProcessor.computeChannelGains(-0.6f)
        assertEquals(1.0f, lLeft, 0.001f)
        assertEquals(0.4f, rLeft, 0.001f)

        val (lRight, rRight) = StereoBalanceAudioProcessor.computeChannelGains(0.75f)
        assertEquals(0.25f, lRight, 0.001f)
        assertEquals(1.0f, rRight, 0.001f)
    }

    @Test
    fun lyricsParser_appliesTimingOffsetToActiveLineAndSeekTargets() {
        val lines = listOf(
            LyricsLine(timestampMs = 5_000L, text = "First line"),
            LyricsLine(timestampMs = 10_000L, text = "Second line")
        )

        assertEquals(0, LyricsParser.findActiveLineIndex(lines, positionMs = 9_000L, offsetMs = 0))
        assertEquals(1, LyricsParser.findActiveLineIndex(lines, positionMs = 9_000L, offsetMs = -1_500))
        assertEquals(8_500L, LyricsParser.shiftedTimestampMs(10_000L, -1_500))
        assertEquals(0L, LyricsParser.shiftedTimestampMs(500L, -2_000))
    }

    @Test
    fun computeLibraryUiState_andListeningInsights_groupGenresYearsAndFormats() {
        val tracks = listOf(
            v5Track("1", "Alpha", genre = "Synthwave", year = 2022, mime = "audio/flac", playCount = 4, trackNum = 2, discNum = 1),
            v5Track("2", "Beta", genre = "Synthwave", year = 2024, mime = "audio/mpeg", playCount = 2, trackNum = 1, discNum = 1),
            v5Track("3", "Gamma", genre = "", year = 0, mime = "audio/flac", playCount = 0, trackNum = 1, discNum = 2)
        )

        val state = computeLibraryUiState(
            rawTracks = tracks,
            playlists = emptyList(),
            isScanning = false,
            isPreIndexingWaveforms = true,
            query = "",
            browseQuery = "",
            filterOption = TrackFilterOption.ALL,
            sortOption = TrackSortOption.TITLE,
            sortAscending = true,
            browseTab = BrowseTab.GENRES,
            hasPerm = true,
            libError = null,
            themeMode = ThemeMode.DARK,
            artCacheSizeBytes = 0L,
            prefs = PlayerPreferences(
                useMaterialYou = false,
                studioAccentPreset = StudioAccentPreset.TEAL
            )
        )

        assertTrue(state.isPreIndexingWaveforms)
        assertEquals(2024, state.albums.first().year)
        assertEquals(listOf("Synthwave", "Other / Unlabeled"), state.genres.map { it.name })
        assertEquals(2, state.genres.first().trackCount)
        assertEquals("FLAC", state.insights.dominantFormat)
        assertEquals(6, state.insights.totalPlays)
        assertEquals("1", state.insights.topTracks.first().id)

        val insights = computeListeningInsights(tracks)
        assertEquals(6, insights.totalPlays)
        assertEquals("FLAC", insights.dominantFormat)
        assertEquals("D2 · 01", tracks[2].trackAndDiscBadge)
    }

    @Test
    fun roomMigration3To4_upgradesSchemaAndStoresV5Columns() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "v5_migration_test.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `favorite_tracks` (`trackId` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `play_history` (`trackId` TEXT NOT NULL, `playCount` INTEGER NOT NULL, `lastPlayedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `playlist_tracks` (`playlistId` INTEGER NOT NULL, `trackId` TEXT NOT NULL, `position` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`playlistId`, `trackId`), FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId` ON `playlist_tracks` (`playlistId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `imported_tracks` (`id` TEXT NOT NULL, `contentUri` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `mimeType` TEXT NOT NULL, `bitrateKbps` INTEGER, `sizeBytes` INTEGER NOT NULL, `folderName` TEXT NOT NULL, `albumArtUri` TEXT, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `track_lyrics` (`trackId` TEXT NOT NULL, `rawLyrics` TEXT NOT NULL, `sourceLabel` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `track_metadata_overrides` (`trackId` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `custom_eq_presets` (`name` TEXT NOT NULL, `bandLevelsCsv` TEXT NOT NULL, `bassBoostStrength` INTEGER NOT NULL, `virtualizerStrength` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`name`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `waveform_peaks` (`trackId` TEXT NOT NULL, `fileSignature` TEXT NOT NULL, `peaksCsv` TEXT NOT NULL, `suggestedGainDb` REAL NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, SonicBloomDatabase::class.java, dbName)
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
            val dao = migratedDb.sonicBloomDao()
            dao.upsertLyrics(
                TrackLyricsEntity(
                    trackId = "t1",
                    rawLyrics = "[00:05.00]Hello",
                    sourceLabel = "Synced .lrc",
                    offsetMs = -500
                )
            )
            dao.upsertWaveformPeak(
                WaveformPeakEntity(
                    trackId = "t1",
                    fileSignature = "100_200",
                    peaksCsv = "0.3,0.9",
                    suggestedGainDb = -3.5f,
                    replayGainDb = -3.5f,
                    sampleRateHz = 96_000,
                    channelCount = 2
                )
            )
            val savedLyrics = dao.observeLyricsForTrack("t1").first()
            assertNotNull(savedLyrics)
            assertEquals(-500, savedLyrics!!.offsetMs)
            dao.updateLyricsOffset("t1", 750)
            assertEquals(750, dao.observeLyricsForTrack("t1").first()!!.offsetMs)
            val peak = dao.getWaveformPeak("t1")
            assertNotNull(peak)
            assertEquals(96_000, peak!!.sampleRateHz)
            assertEquals(-3.5f, peak.replayGainDb!!, 0.01f)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun driveModeScreen_rendersLargeControlsAndInvokesCallbacks() {
        val track = v5Track("dm1", "Highway Neon")
        var toggledPlay = false
        var skippedNext = false
        var exited = false

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                DriveModeScreen(
                    playbackState = PlaybackUiState(
                        currentTrack = track,
                        queue = listOf(track),
                        currentIndex = 0,
                        isPlaying = true,
                        positionMs = 45_000L,
                        durationMs = 180_000L
                    ),
                    onClose = { exited = true },
                    onTogglePlayPause = { toggledPlay = true },
                    onSkipPrevious = {},
                    onSkipNext = { skippedNext = true },
                    onToggleFavorite = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("drive_mode_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Highway Neon").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drive_mode_play_pause").performClick()
        composeTestRule.onNodeWithTag("drive_mode_next").performClick()
        composeTestRule.onNodeWithTag("drive_mode_exit").performClick()
        assertTrue(toggledPlay)
        assertTrue(skippedNext)
        assertTrue(exited)
    }

    @Test
    fun playbackSpeedDialog_exposesPitchAndSkipSilence() {
        var toggledSkipSilence = false
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                PlaybackSpeedDialog(
                    currentSpeed = 1.0f,
                    onDismiss = {},
                    onSelectSpeed = {},
                    currentPitch = 1.25f,
                    skipSilenceEnabled = false,
                    onSelectPitch = {},
                    onToggleSkipSilence = { toggledSkipSilence = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playback_pitch_slider").assertIsDisplayed()
        composeTestRule.onNodeWithTag("skip_silence_switch").performClick()
        assertTrue(toggledSkipSilence)
    }

    @Test
    fun equalizerBottomSheet_exposesStereoBalanceAndCenterReset() {
        var balanceReset = false
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                EqualizerBottomSheet(
                    equalizerState = EqualizerState(
                        isAvailable = true,
                        isEnabled = true,
                        bands = listOf(EqualizerBandUi(0, 60, 0))
                    ),
                    presets = listOf("Flat"),
                    onDismiss = {},
                    onToggleEnabled = {},
                    onSelectPreset = {},
                    onBandLevelChange = { _, _ -> },
                    onBassBoostChange = {},
                    stereoBalance = 0.5f,
                    onStereoBalanceChange = { if (it == 0f) balanceReset = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_stereo_balance_slider").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_balance_reset").performScrollTo().performClick()
        assertTrue(balanceReset)
    }

    @Test
    fun studioSettingsSheet_exposesMaterialYouAccentsAndBluetoothAutoPlay() {
        var selectedAccent: StudioAccentPreset? = null
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = false) {
                StudioSettingsSheet(
                    libraryState = LibraryUiState(
                        allTracks = listOf(v5Track("s1", "Track")),
                        studioAccentPreset = StudioAccentPreset.CORAL
                    ),
                    onDismiss = {},
                    onSelectThemeMode = {},
                    onOpenEqualizer = {},
                    onRescanLibrary = {},
                    onImportAudioFiles = {},
                    onAccentPresetChange = { selectedAccent = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            composeTestRule.onNodeWithTag("settings_material_you_switch").performScrollTo().assertIsDisplayed()
        }
        composeTestRule.onNodeWithTag("settings_amoled_black_switch").performScrollTo()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_accent_VIOLET").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(StudioAccentPreset.VIOLET, selectedAccent)
        composeTestRule.onNodeWithTag("settings_bluetooth_autoplay_switch").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun queueBottomSheet_exposesSaveAsPlaylistButton() {
        val track = v5Track("q1", "Queue Track")
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                QueueBottomSheet(
                    queue = listOf(track),
                    currentIndex = 0,
                    isPlaying = true,
                    onDismiss = {},
                    onJumpToIndex = {},
                    onMoveItem = { _, _ -> },
                    onRemoveIndex = {},
                    onClearQueue = {},
                    onSaveQueueAsPlaylist = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("queue_save_playlist_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("queue_clear_button").assertIsDisplayed()
    }

    @Test
    fun browseScreen_displaysGenresTabAndGenreCards() {
        var openedGenre: String? = null
        val t1 = v5Track("g1", "Neon Sky", genre = "Synthwave")
        val state = LibraryUiState(
            allTracks = listOf(t1),
            genres = listOf(GenreSummary("Synthwave", 1, 180_000L, null)),
            browseTab = BrowseTab.GENRES
        )
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                BrowseScreen(
                    libraryState = state,
                    onCycleTheme = {},
                    onOpenSettings = {},
                    onBrowseSearchChange = {},
                    onSelectTab = {},
                    onOpenAlbum = {},
                    onOpenArtist = {},
                    onOpenFolder = {},
                    onOpenGenre = { openedGenre = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("browse_tab_GENRES").assertIsDisplayed()
        composeTestRule.onNodeWithTag("genre_card_Synthwave").assertIsDisplayed().performClick()
        assertEquals("Synthwave", openedGenre)
    }

    @Test
    @Config(qualifiers = "w960dp-h720dp")
    fun nowPlayingScreen_tabletTwoPaneShowsLyricsOffsetNudgerAndUpNextTab() {
        val track = v5Track("np_tab", "Velvet Horizon", sampleRateHz = 96_000)
        var nudgedDelta = 0
        var keepScreenToggled = false
        val lyrics = TrackLyrics(
            trackId = track.id,
            lines = listOf(LyricsLine(2_000L, "Tablet stereo wave")),
            isSynced = true,
            sourceLabel = "Synced .lrc",
            offsetMs = 500
        )

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                NowPlayingScreen(
                    playbackState = PlaybackUiState(
                        currentTrack = track,
                        queue = listOf(track),
                        currentIndex = 0,
                        isPlaying = true,
                        positionMs = 1_500L,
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
                    trackLyrics = lyrics,
                    keepScreenOn = false,
                    onToggleKeepScreenOn = { keepScreenToggled = true },
                    onNudgeLyricsOffset = { nudgedDelta = it }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("np_tablet_two_pane").assertIsDisplayed()
        composeTestRule.onNodeWithText("FLAC • 1100 kbps • 96 kHz").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lyrics_offset_plus").performClick()
        assertEquals(500, nudgedDelta)

        composeTestRule.onNodeWithTag("np_keep_screen_on_button").performClick()
        assertTrue(keepScreenToggled)

        composeTestRule.onNodeWithTag("np_tablet_tab_queue").performClick()
        composeTestRule.onNodeWithTag("now_playing_up_next_panel").assertIsDisplayed()
    }

    @Test
    fun tracksScreen_displaysFastScrollRailAndJumpToPlaying() {
        val list = ('A'..'J').mapIndexed { idx, ch ->
            v5Track("tr_$idx", "$ch Track")
        }
        val state = LibraryUiState(
            allTracks = list,
            filteredTracks = list,
            sortOption = TrackSortOption.TITLE,
            hasAudioPermission = true
        )

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                TracksScreen(
                    libraryState = state,
                    currentTrackId = "tr_5",
                    isPlaying = true,
                    onCycleTheme = {},
                    onOpenSettings = {},
                    onSearchQueryChange = {},
                    onFilterOptionChange = {},
                    onSortOptionChange = {},
                    onToggleSortDirection = {},
                    onClearFilters = {},
                    onRescanLibrary = {},
                    onDismissError = {},
                    onImportAudioFiles = {},
                    onRequestAudioPermission = {},
                    onPlayTracks = { _, _ -> },
                    onToggleFavorite = {},
                    onTrackMoreClick = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tracks_fast_scroll_rail").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tracks_jump_to_playing_button").assertIsDisplayed().performClick()
    }

    private fun v5Track(
        id: String,
        title: String,
        genre: String = "Electronic",
        year: Int = 2024,
        mime: String = "audio/flac",
        playCount: Int = 1,
        trackNum: Int = 1,
        discNum: Int = 1,
        sampleRateHz: Int = 48_000
    ) = AudioTrack(
        id = id,
        contentUri = "content://media/$id",
        title = title,
        artist = "Kairo",
        album = "Afterglow",
        albumId = 1L,
        durationMs = 180_000L,
        albumArtUri = null,
        folderName = "Studio",
        mimeType = mime,
        bitrateKbps = 1100,
        sizeBytes = 12_000_000L,
        dateAddedSec = 1700000000L,
        playCount = playCount,
        genre = genre,
        year = year,
        trackNumber = trackNum,
        discNumber = discNum,
        sampleRateHz = sampleRateHz,
        channelCount = 2
    )
}
