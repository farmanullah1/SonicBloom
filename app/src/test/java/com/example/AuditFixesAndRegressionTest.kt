package com.example

import android.content.Context
import android.media.AudioFormat
import android.net.Uri
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DailyListeningStatEntity
import com.example.data.local.PlayerPreferences
import com.example.data.local.PreferencesRepository
import com.example.data.local.SonicBloomDatabase
import com.example.data.local.TrackMetadataOverrideEntity
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.BrowseTab
import com.example.data.model.DeviceEqProfile
import com.example.data.model.DeviceRouteInfo
import com.example.data.model.EqualizerState
import com.example.data.model.ErrorCause
import com.example.data.model.ErrorLogEntry
import com.example.data.model.ErrorLogFilter
import com.example.data.model.ErrorSeverity
import com.example.data.model.ErrorStatus
import com.example.data.model.LyricsLine
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackLyrics
import com.example.data.model.TrackSortOption
import com.example.data.model.default10BandEq
import com.example.data.repository.MusicLibraryRepository
import com.example.playback.AudioEffectManager
import com.example.playback.PlaybackUiState
import com.example.playback.StereoBalanceAudioProcessor
import com.example.ui.components.BatchSelectionBar
import com.example.ui.components.EqualizerBottomSheet
import com.example.ui.components.ErrorLogSheet
import com.example.ui.components.LyricsPanel
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.QueueBottomSheet
import com.example.ui.screens.BrowseScreen
import com.example.ui.screens.DriveModeScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.TracksScreen
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.BackupBookmarkEntry
import com.example.ui.util.BackupMetadataOverrideEntry
import com.example.ui.util.FolderTreeBuilder
import com.example.ui.util.LibraryBackupCodec
import com.example.ui.util.ListeningAnalytics
import com.example.ui.util.SonicBloomBackupV1
import com.example.ui.util.WaveformExtractor
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.computeLibraryUiState
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.TimeZone
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditFixesAndRegressionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun audioEffectManager_applyDeviceProfile_updatesPresetLabelAndDspState() {
        val manager = AudioEffectManager()
        val profile = DeviceEqProfile(
            route = AudioOutputRoute.BLUETOOTH,
            dspBandLevelsMb = listOf(450, 200, 0, -100, 150, 300, 250, 100, 50, -50),
            preampDb = 1.5f,
            stereoWidth = 1.35f,
            bassBoostStrength = 400,
            virtualizerStrength = 250,
            monoDownmix = false
        )

        manager.applyDeviceProfile(profile)

        val state = manager.state.value
        assertEquals("Device: Bluetooth", state.activePreset)
        assertEquals(AudioOutputRoute.BLUETOOTH, state.activeOutputRoute)
        assertEquals(450, state.dspBands.first().levelMb)
        assertEquals(-50, state.dspBands.last().levelMb)
        assertEquals(1.35f, state.stereoWidth, 0.001f)
        assertEquals(400, state.bassBoostStrength)
        assertEquals(250, state.virtualizerStrength)
    }

    @Test
    fun repository_importBackup_deduplicatesBookmarks_andSanitizesMissingFileUris() {
        runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SonicBloomDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.sonicBloomDao()
            val repo = MusicLibraryRepository(context, dao, db)

            val existingArt = File(context.cacheDir, "existing_art_test.jpg").apply {
                writeBytes(byteArrayOf(1, 2, 3))
            }
            val missingArtUri = Uri.fromFile(File(context.cacheDir, "does_not_exist_art.jpg")).toString()
            val existingArtUri = Uri.fromFile(existingArt).toString()

            val backup = SonicBloomBackupV1(
                bookmarks = listOf(
                    BackupBookmarkEntry(
                        trackId = "t1",
                        positionMs = 45_000L,
                        label = "Drop",
                        createdAt = 12345L
                    )
                ),
                metadataOverrides = listOf(
                    BackupMetadataOverrideEntry(
                        trackId = "t_missing",
                        title = "Missing Art Track",
                        artist = "Kairo",
                        album = "Vault",
                        customArtUri = missingArtUri
                    ),
                    BackupMetadataOverrideEntry(
                        trackId = "t_existing",
                        title = "Existing Art Track",
                        artist = "Kairo",
                        album = "Vault",
                        customArtUri = existingArtUri
                    )
                )
            )
            val backupFile = File(context.cacheDir, "audit_backup_test.json").apply {
                writeText(LibraryBackupCodec.encode(backup))
            }
            val backupUri = Uri.fromFile(backupFile)

            val firstImport = repo.importLibraryBackupJson(backupUri).getOrThrow()
            assertEquals(1, firstImport.bookmarkCount)
            assertEquals(1, dao.getAllBookmarksSnapshot().size)

            val overridesAfterFirst = dao.observeMetadataOverrides().first().associateBy { it.trackId }
            assertNull(overridesAfterFirst["t_missing"]?.customArtUri)
            assertEquals(existingArtUri, overridesAfterFirst["t_existing"]?.customArtUri)

            // Re-importing the exact same backup must not create duplicate bookmarks.
            val secondImport = repo.importLibraryBackupJson(backupUri).getOrThrow()
            assertEquals(0, secondImport.bookmarkCount)
            assertEquals(1, dao.getAllBookmarksSnapshot().size)

            existingArt.delete()
            backupFile.delete()
        } finally {
            db.close()
        }
        }
    }

    @Test
    fun repository_clearCustomArtwork_deletesOrphanedCustomArtFile() {
        runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SonicBloomDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.sonicBloomDao()
            val repo = MusicLibraryRepository(context, dao, db)

            val customDir = File(context.filesDir, "custom_artwork").apply { mkdirs() }
            val activeFile = File(customDir, "active_art_test.jpg").apply { writeBytes(byteArrayOf(7, 8)) }
            val orphanFile = File(customDir, "orphan_art_test.jpg").apply { writeBytes(byteArrayOf(9, 10)) }

            dao.upsertMetadataOverride(
                TrackMetadataOverrideEntity(
                    trackId = "t_active",
                    title = "Active",
                    artist = "A",
                    album = "B",
                    customArtUri = Uri.fromFile(activeFile).toString()
                )
            )
            dao.upsertMetadataOverride(
                TrackMetadataOverrideEntity(
                    trackId = "t_orphan",
                    title = "Orphan",
                    artist = "A",
                    album = "B",
                    customArtUri = Uri.fromFile(orphanFile).toString()
                )
            )

            repo.clearCustomArtwork("t_orphan")

            assertFalse(orphanFile.exists())
            assertTrue(activeFile.exists())
            activeFile.delete()
        } finally {
            db.close()
        }
        }
    }

    @Test
    fun computeLibraryUiState_preservesInitialScanCompletionFlag() {
        val stateBefore = computeLibraryUiState(
            rawTracks = emptyList(),
            playlists = emptyList(),
            isScanning = false,
            query = "",
            browseQuery = "",
            filterOption = TrackFilterOption.ALL,
            sortOption = TrackSortOption.TITLE,
            sortAscending = true,
            browseTab = BrowseTab.ALBUMS,
            hasPerm = true,
            hasCompletedInitialScan = false,
            libError = null,
            themeMode = com.example.data.model.ThemeMode.DARK,
            artCacheSizeBytes = 0L,
            prefs = PlayerPreferences()
        )
        val stateAfter = computeLibraryUiState(
            rawTracks = emptyList(),
            playlists = emptyList(),
            isScanning = false,
            query = "",
            browseQuery = "",
            filterOption = TrackFilterOption.ALL,
            sortOption = TrackSortOption.TITLE,
            sortAscending = true,
            browseTab = BrowseTab.ALBUMS,
            hasPerm = true,
            hasCompletedInitialScan = true,
            libError = null,
            themeMode = com.example.data.model.ThemeMode.DARK,
            artCacheSizeBytes = 0L,
            prefs = PlayerPreferences()
        )

        assertFalse(stateBefore.hasCompletedInitialScan)
        assertTrue(stateAfter.hasCompletedInitialScan)
    }

    @Test
    fun miniPlayerBar_playPauseButton_meets48dpTouchTarget() {
        val track = sampleTrack("mp1", "Midnight Horizon")
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                MiniPlayerBar(
                    playbackState = PlaybackUiState(
                        queue = listOf(track),
                        currentIndex = 0,
                        currentTrack = track,
                        isPlaying = true,
                        durationMs = track.durationMs,
                        positionMs = 30_000L
                    ),
                    onOpenNowPlaying = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onToggleFavorite = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mini_player_play_pause")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun nowPlayingScreen_resumeDismissButton_meets48dpTouchTarget() {
        val longTrack = sampleTrack("np_resume", "Deep Ambient Mix", durationMs = 900_000L, resumePositionMs = 240_000L)
        var dismissed = false
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                NowPlayingScreen(
                    playbackState = PlaybackUiState(
                        queue = listOf(longTrack),
                        currentIndex = 0,
                        currentTrack = longTrack,
                        durationMs = 900_000L,
                        positionMs = 240_000L,
                        activeRouteInfo = DeviceRouteInfo(AudioOutputRoute.BLUETOOTH, "Studio Buds"),
                        pendingResumePromptTrackId = longTrack.id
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
                    onStartOver = {},
                    onDismissResumePrompt = { dismissed = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("np_dismiss_resume_prompt")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(dismissed)
    }

    @Test
    fun browseScreen_subfolderPlayAll48dp_andBackHandlerStepsUpFolder() {
        val tracks = listOf(
            sampleTrack("b1", "Intro", relativeFolderPath = "Music"),
            sampleTrack("b2", "Subtrack", relativeFolderPath = "Music/Mixes")
        )
        val root = FolderTreeBuilder.buildRoot(tracks)
        var backDispatcher: OnBackPressedDispatcher? = null

        composeTestRule.setContent {
            backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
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
        composeTestRule.onNodeWithTag("browse_subfolder_Mixes").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("browse_folder_play_all")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        // System back from Music/Mixes should step up to Music, then to Library root.
        composeTestRule.runOnUiThread { backDispatcher?.onBackPressed() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("browse_subfolder_Mixes").assertIsDisplayed()

        composeTestRule.runOnUiThread { backDispatcher?.onBackPressed() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("browse_subfolder_Music").assertIsDisplayed()
    }

    @Test
    fun playlistsScreen_compactWidth_rendersWrappedButtonsWith48dpTargets() {
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Box(modifier = Modifier.requiredSize(width = 320.dp, height = 680.dp)) {
                    PlaylistsScreen(
                        libraryState = LibraryUiState(),
                        onCycleTheme = {},
                        onOpenSettings = {},
                        onOpenSmartPlaylist = {},
                        onOpenPlaylist = {},
                        isDuplicatePlaylistName = { _, _ -> false },
                        onCreatePlaylist = {},
                        onRenamePlaylist = { _, _ -> },
                        onDeletePlaylist = {},
                        onCreateSmartMix = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playlists_lazy_list")
            .performScrollToNode(hasTestTag("playlists_new_smart_mix_button"))
        composeTestRule.onNodeWithTag("playlists_new_smart_mix_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        composeTestRule.onNodeWithTag("playlists_lazy_list")
            .performScrollToNode(hasTestTag("create_playlist_button"))
        composeTestRule.onNodeWithTag("import_m3u_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("create_playlist_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp")
    fun driveModeScreen_tabletWidth_constrainsContentMaxWidthTo640dp() {
        val track = sampleTrack("dm1", "Highway Pulse")
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                DriveModeScreen(
                    playbackState = PlaybackUiState(
                        queue = listOf(track),
                        currentIndex = 0,
                        currentTrack = track,
                        durationMs = track.durationMs,
                        positionMs = 45_000L
                    ),
                    onClose = {},
                    onTogglePlayPause = {},
                    onSkipPrevious = {},
                    onSkipNext = {},
                    onToggleFavorite = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        val exitBounds = composeTestRule.onNodeWithTag("drive_mode_exit")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        // Inside a 1000dp container centered at x=500dp, a 640dp max-width column spans x=180dp..820dp.
        assertTrue(
            "Expected exit button right bound (${exitBounds.right}) <= 820.dp on 1000dp tablet",
            exitBounds.right <= 820.dp
        )
    }

    @Test
    fun tracksScreen_andLyricsPanel_narrowWidth_renderCleanlyWithoutClipping() {
        val lettersTracks = ('A'..'Z').mapIndexed { idx, ch ->
            sampleTrack("tr_$idx", "$ch Track")
        }
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Box(modifier = Modifier.requiredSize(width = 300.dp, height = 520.dp)) {
                    TracksScreen(
                        libraryState = LibraryUiState(
                            allTracks = lettersTracks,
                            filteredTracks = lettersTracks,
                            hasAudioPermission = true
                        ),
                        currentTrackId = null,
                        isPlaying = false,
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
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tracks_fast_scroll_rail").assertIsDisplayed()
    }

    @Test
    fun lyricsPanel_narrowWidth_displaysStudioAndImportButtonsCleanly() {
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Box(modifier = Modifier.width(290.dp).height(320.dp)) {
                    LyricsPanel(
                        trackLyrics = TrackLyrics(
                            trackId = "l1",
                            lines = listOf(LyricsLine(timestampMs = 1_000L, text = "First line")),
                            isSynced = true,
                            sourceLabel = "Synced Studio",
                            offsetMs = 500
                        ),
                        positionMs = 1_000L,
                        accentColor = Color(0xFFFF6B4A),
                        onSeekTo = {},
                        onImportLyricsFile = {},
                        onClearLyrics = {},
                        onOpenLyricsStudio = {},
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lyrics_sync_studio_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lyrics_import_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lyrics_offset_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lyrics_offset_minus")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("lyrics_offset_plus")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun listeningAnalytics_computesEpochDaysAndNarrowLabels_withoutJavaTime() {
        // 1970-01-01 was Thursday (epochDay = 0 -> "T").
        // 2026-01-04 is Sunday; epochDay(2026-01-04) = 20457 -> "S", M, T, W, T, F, S.
        val utc = TimeZone.getTimeZone("UTC")
        val day0 = ListeningAnalytics.currentEpochDay(nowMs = 1_000L, timeZone = utc)
        assertEquals(0L, day0)

        val summary = ListeningAnalytics.compute(
            stats = listOf(
                DailyListeningStatEntity(epochDay = 1L, playCount = 2, listeningMs = 120_000L),
                DailyListeningStatEntity(epochDay = 2L, playCount = 1, listeningMs = 60_000L),
                DailyListeningStatEntity(epochDay = 3L, playCount = 3, listeningMs = 180_000L)
            ),
            todayEpochDay = 3L // Sunday (1970-01-04)
        )
        assertEquals(3, summary.currentStreakDays)
        assertEquals(3, summary.longestStreakDays)
        assertEquals(7, summary.weeklyBars.size)
        // Days -3..3: Mon(1969-12-29)="M", Tue="T", Wed="W", Thu="T", Fri="F", Sat="S", Sun="S"
        assertEquals(listOf("M", "T", "W", "T", "F", "S", "S"), summary.weeklyBars.map { it.dayLabel })
        assertEquals(3, summary.weeklyBars.last().minutes)
    }

    @Test
    fun audioEffectManager_ignoresNonPositiveSessionAndSanitizesMalformedRange() {
        val manager = AudioEffectManager()
        manager.attachToAudioSession(-1)
        manager.attachToAudioSession(0)
        assertFalse(manager.state.value.isAvailable)
        assertNull(manager.state.value.statusMessage)

        assertEquals(-1500 to 1500, AudioEffectManager.sanitizeBandRange(null))
        assertEquals(-1500 to 1500, AudioEffectManager.sanitizeBandRange(shortArrayOf(0)))
        assertEquals(-1500 to 1500, AudioEffectManager.sanitizeBandRange(shortArrayOf(500, 500)))
        assertEquals(-1500 to 1500, AudioEffectManager.sanitizeBandRange(shortArrayOf(1200, -1200)))
        assertEquals(-1000 to 1000, AudioEffectManager.sanitizeBandRange(shortArrayOf(-1000, 1000)))
    }

    @Test
    fun waveformExtractor_decodesFloat16BitAnd8BitPcmSamplesAccurately() {
        val pcm16 = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(16384)
            .putShort((-16384).toShort())
            .apply { flip() }
        val stats16 = WaveformExtractor.decodePcmSamplesPeakAndSumSq(pcm16, AudioFormat.ENCODING_PCM_16BIT)
        assertEquals(2L, stats16.sampleCount)
        assertEquals(0.5f, stats16.maxAbsPeak, 0.001f)
        assertEquals(0.5, stats16.sumSq, 0.001)

        val pcmFloat = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(0.5f)
            .putFloat(-0.25f)
            .apply { flip() }
        val statsFloat = WaveformExtractor.decodePcmSamplesPeakAndSumSq(pcmFloat, AudioFormat.ENCODING_PCM_FLOAT)
        assertEquals(2L, statsFloat.sampleCount)
        assertEquals(0.5f, statsFloat.maxAbsPeak, 0.001f)
        assertEquals(0.3125, statsFloat.sumSq, 0.001)

        val pcm8 = ByteBuffer.wrap(byteArrayOf(192.toByte(), 64.toByte())) // +0.5 and -0.5
        val stats8 = WaveformExtractor.decodePcmSamplesPeakAndSumSq(pcm8, AudioFormat.ENCODING_PCM_8BIT)
        assertEquals(2L, stats8.sampleCount)
        assertEquals(0.5f, stats8.maxAbsPeak, 0.001f)
    }

    @Test
    fun nowPlayingScreen_usesSingleUnifiedWaveformScrubberWithoutDuplicateSlider() {
        val track = sampleTrack("np_wave", "Studio Pulse", durationMs = 200_000L)
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                NowPlayingScreen(
                    playbackState = PlaybackUiState(
                        queue = listOf(track),
                        currentIndex = 0,
                        currentTrack = track,
                        durationMs = 200_000L,
                        positionMs = 50_000L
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
                    onClearError = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_waveform")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_seek_slider").assertDoesNotExist()
    }

    @Test
    fun stereoProcessor_dspEqEnabledToggle_bypassesAndReenables10BandFilter() {
        val format = AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)
        val baseline = StereoBalanceAudioProcessor().apply {
            configure(format)
            flush()
        }
        val boosted = StereoBalanceAudioProcessor().apply {
            configure(format)
            setDspBandLevelsMb(listOf(0, 0, 0, 0, 0, 1200, 0, 0, 0, 0))
            setDspEqEnabled(false)
            flush()
        }

        fun makeInput(): ByteBuffer {
            val frames = 32
            return ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN).apply {
                repeat(frames) { idx ->
                    val sample = if (idx % 4 < 2) (10_000).toShort() else (-10_000).toShort()
                    putShort(sample)
                    putShort(sample)
                }
                flip()
            }
        }

        fun drainBytes(buf: ByteBuffer): ByteArray {
            val out = ByteArray(buf.remaining())
            buf.get(out)
            return out
        }

        baseline.queueInput(makeInput())
        boosted.queueInput(makeInput())
        val baseBypassed = drainBytes(baseline.output)
        val bypassedBytes = drainBytes(boosted.output)
        assertTrue(
            "Expected bypassed 10-band DSP EQ output to match flat baseline",
            baseBypassed.contentEquals(bypassedBytes)
        )

        boosted.setDspEqEnabled(true)
        baseline.flush()
        boosted.flush()
        baseline.queueInput(makeInput())
        boosted.queueInput(makeInput())
        val baseEnabled = drainBytes(baseline.output)
        val activeBytes = drainBytes(boosted.output)
        assertFalse(
            "Expected re-enabled 10-band DSP EQ output to differ from flat baseline",
            baseEnabled.contentEquals(activeBytes)
        )
    }

    @Test
    fun audioEffectManager_preservesCustomDspBandsAndPropagatesBypassToProcessor() {
        val processor = StereoBalanceAudioProcessor()
        val manager = AudioEffectManager(processor)
        manager.setDspBandLevel(bandIndex = 2, levelMb = 550)
        assertEquals(550, manager.state.value.dspBands[2].levelMb)

        manager.setEnabled(false)
        assertFalse(manager.state.value.isEnabled)
        assertFalse(processor.isDspEqEnabled())

        manager.setEnabled(true)
        assertTrue(manager.state.value.isEnabled)
        assertTrue(processor.isDspEqEnabled())
        assertEquals(550, manager.state.value.dspBands[2].levelMb)
    }

    @Test
    fun batchSelectionBar_narrow320dpWidth_displaysAllActionButtonsWith48dpTargets() {
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Box(modifier = Modifier.requiredSize(width = 320.dp, height = 220.dp)) {
                    BatchSelectionBar(
                        selectedCount = 3,
                        onSelectAll = {},
                        onPlayNext = {},
                        onAddToQueue = {},
                        onAddToPlaylist = {},
                        onRemoveFromPlaylist = {},
                        onEditTags = {},
                        onClearSelection = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        listOf(
            "batch_close_button",
            "batch_select_all_button",
            "batch_play_next_button",
            "batch_add_queue_button",
            "batch_add_playlist_button",
            "batch_edit_tags_button",
            "batch_remove_playlist_button"
        ).forEach { tag ->
            composeTestRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun equalizerBottomSheet_bypassBannerAndCustomPresetDeleteTarget48dp() {
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Box(modifier = Modifier.requiredSize(width = 320.dp, height = 640.dp)) {
                    EqualizerBottomSheet(
                        equalizerState = EqualizerState(
                            isAvailable = true,
                            isEnabled = false,
                            customPresets = listOf("Midnight"),
                            dspBands = default10BandEq()
                        ),
                        presets = listOf("Flat", "Bass Boost"),
                        onDismiss = {},
                        onToggleEnabled = {},
                        onSelectPreset = {},
                        onBandLevelChange = { _, _ -> },
                        onBassBoostChange = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_bypass_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_custom_preset_Midnight")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("eq_delete_preset_Midnight")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun queueBottomSheet_compactWidthWithDuplicateTracks_rendersActionsCleanly() {
        val trackA = sampleTrack("dup_1", "Echoes")
        val queue = listOf(trackA, sampleTrack("q_2", "Horizon"), trackA)
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Box(modifier = Modifier.requiredSize(width = 320.dp, height = 640.dp)) {
                    QueueBottomSheet(
                        queue = queue,
                        currentIndex = 0,
                        isPlaying = true,
                        onDismiss = {},
                        onJumpToIndex = {},
                        onMoveItem = { _, _ -> },
                        onRemoveIndex = {},
                        onClearQueue = {},
                        queueHistory = listOf(sampleTrack("hist_1", "Previous Pulse"))
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("queue_save_playlist_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("queue_clear_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("queue_drag_handle_0", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("queue_drag_handle_2", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("queue_history_toggle").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h680dp")
    fun nowPlayingAndTracks_320dpNarrowViewport_displayTransportDockAndUtilityActions() {
        val track = sampleTrack("narrow_1", "Nocturnal Pulse With A Very Long Track Title")
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Box(modifier = Modifier.requiredSize(width = 320.dp, height = 680.dp)) {
                    NowPlayingScreen(
                        playbackState = PlaybackUiState(
                            queue = listOf(track),
                            currentIndex = 0,
                            currentTrack = track,
                            isPlaying = true,
                            durationMs = track.durationMs,
                            positionMs = 40_000L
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
                        onClearError = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_collapse").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_play_pause").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_queue").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("np_drive_mode_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun tracksScreen_320dpNarrowViewport_exposesImportAndRescanInUtilityRow() {
        val tracks = listOf(sampleTrack("t_narrow", "Signal Drift"))
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Box(modifier = Modifier.requiredSize(width = 320.dp, height = 640.dp)) {
                    TracksScreen(
                        libraryState = LibraryUiState(
                            allTracks = tracks,
                            filteredTracks = tracks,
                            hasAudioPermission = true
                        ),
                        currentTrackId = null,
                        isPlaying = false,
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
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tracks_import_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("tracks_import_folder_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("tracks_rescan_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun preferences_andAudioEngine_sanitizeNonFiniteFloatsWithoutCrashing() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val prefsRepo = PreferencesRepository(context)
            prefsRepo.setPlaybackSpeed(Float.NaN)
            prefsRepo.setPlaybackPitch(Float.POSITIVE_INFINITY)
            prefsRepo.setStereoBalance(Float.NEGATIVE_INFINITY)
            prefsRepo.setPreampGainDb(Float.NaN)
            prefsRepo.setStereoWidth(Float.POSITIVE_INFINITY)

            val loaded = prefsRepo.preferences.first()
            assertTrue(loaded.playbackSpeed.isFinite())
            assertTrue(loaded.playbackPitch.isFinite())
            assertTrue(loaded.stereoBalance.isFinite())
            assertTrue(loaded.preampGainDb.isFinite())
            assertTrue(loaded.stereoWidth.isFinite())
        }

        val processor = StereoBalanceAudioProcessor().apply {
            configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
            setBalance(Float.NaN)
            setPreampDb(Float.POSITIVE_INFINITY)
            setStereoWidth(Float.NaN)
            flush()
        }
        assertEquals(0.0f, processor.getBalance(), 0.001f)
        assertEquals(0.0f, processor.getPreampDb(), 0.001f)
        assertEquals(1.0f, processor.getStereoWidth(), 0.001f)
        val manager = AudioEffectManager(processor)
        manager.setStereoWidth(Float.NaN)
        assertTrue(manager.state.value.stereoWidth.isFinite())
        assertEquals(1.0f, manager.state.value.stereoWidth, 0.001f)

        val gain = WaveformExtractor.resolveEffectiveGainDb(Float.NaN, Float.POSITIVE_INFINITY)
        assertTrue(gain.isFinite())
        val normalized = WaveformExtractor.normalizeBucketEnergies(listOf(Float.NaN, 0.5f, Float.POSITIVE_INFINITY, 1.0f))
        assertTrue(normalized.all { it.isFinite() && it in 0.14f..1.0f })
        val decoded = WaveformExtractor.decodePeaksCsv("0.4,NaN,Infinity,0.8")
        assertEquals(listOf(0.4f, 0.8f), decoded)
    }

    @Test
    fun driveModeScreen_shortLandscapeHeight_scrollsToControlsSafely() {
        val track = sampleTrack("dm_land", "Landscape Cruise")
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Box(modifier = Modifier.requiredSize(width = 640.dp, height = 300.dp)) {
                    DriveModeScreen(
                        playbackState = PlaybackUiState(
                            queue = listOf(track),
                            currentIndex = 0,
                            currentTrack = track,
                            durationMs = track.durationMs,
                            positionMs = 45_000L
                        ),
                        onClose = {},
                        onTogglePlayPause = {},
                        onSkipPrevious = {},
                        onSkipNext = {},
                        onToggleFavorite = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("drive_mode_next")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun browseScreen_folderBreadcrumbs_meet48dpTouchTarget() {
        val tracks = listOf(
            sampleTrack("bc1", "Intro", relativeFolderPath = "Music"),
            sampleTrack("bc2", "Subtrack", relativeFolderPath = "Music/Mixes")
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
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("browse_folder_breadcrumb_root")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("browse_folder_breadcrumb_0")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun tracksScreen_multiSelectMode_autoExitsWhenSelectionBecomesEmpty() {
        val tracks = listOf(sampleTrack("ms_1", "Afterhours"))
        var selected by mutableStateOf(emptySet<String>())
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                TracksScreen(
                    libraryState = LibraryUiState(
                        allTracks = tracks,
                        filteredTracks = tracks,
                        hasAudioPermission = true
                    ),
                    currentTrackId = null,
                    isPlaying = false,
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
                    onTrackMoreClick = {},
                    selectedTrackIds = selected,
                    onToggleSelectTrack = { id ->
                        selected = if (selected.contains(id)) selected - id else selected + id
                    },
                    onClearSelection = { selected = emptySet() }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tracks_select_mode_button").performClick()
        composeTestRule.onNodeWithTag("batch_selection_bar").assertIsDisplayed()

        // Simulate selecting then clearing selection via action (state goes non-empty -> empty).
        composeTestRule.runOnUiThread { selected = setOf("ms_1") }
        composeTestRule.waitForIdle()
        composeTestRule.runOnUiThread { selected = emptySet() }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("batch_selection_bar").assertDoesNotExist()
    }

    @Test
    fun queueBottomSheet_historyToggle_expandsWithoutClearingHistory() {
        val queue = listOf(sampleTrack("q1", "Signal"))
        val history = listOf(sampleTrack("h1", "Previous Signal"))
        var clearedHistory = false
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                QueueBottomSheet(
                    queue = queue,
                    currentIndex = 0,
                    isPlaying = false,
                    onDismiss = {},
                    onJumpToIndex = {},
                    onMoveItem = { _, _ -> },
                    onRemoveIndex = {},
                    onClearQueue = {},
                    queueHistory = history,
                    onClearHistory = { clearedHistory = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("queue_history_clear")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("queue_history_toggle")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()
        assertFalse("Toggling history panel must not trigger onClearHistory", clearedHistory)
        composeTestRule.onNodeWithTag("queue_history_row_0").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun errorLogSheet_statusPill48dp_andNarrowDetailActionsDoNotClip() {
        val entry = ErrorLogEntry(
            id = 42L,
            timestampMs = 1_750_000_000_000L,
            appVersion = "1.0",
            deviceModel = "Pixel",
            osVersion = "Android 15",
            severity = ErrorSeverity.ERROR,
            status = ErrorStatus.NEW,
            likelyCause = ErrorCause.APP,
            component = "PlaybackController",
            errorType = "IllegalStateException",
            message = "Test error for layout verification",
            stackTrace = "",
            contextSummary = "",
            stepsToReproduce = emptyList()
        )
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Box(modifier = Modifier.requiredSize(width = 320.dp, height = 640.dp)) {
                    ErrorLogSheet(
                        allLogsCount = 1,
                        filteredLogs = listOf(entry),
                        unresolvedCount = 1,
                        filter = ErrorLogFilter(),
                        onQueryChange = {},
                        onToggleSeverity = {},
                        onToggleStatus = {},
                        onToggleCause = {},
                        onClearFilters = {},
                        onUpdateStatus = { _, _ -> },
                        onDeleteEntry = {},
                        onClearResolved = {},
                        onClearAll = {},
                        onShareLogs = { _, _ -> },
                        onExportLogs = { _, _ -> },
                        onCopyLogs = {},
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("error_log_status_pill_42", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        composeTestRule.onNodeWithTag("error_log_card_42").performClick()
        composeTestRule.waitForIdle()
        listOf(
            "error_detail_share_button",
            "error_detail_copy_button",
            "error_detail_delete_button",
            "error_detail_close_button"
        ).forEach { tag ->
            composeTestRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp)
        }
    }

    private fun sampleTrack(
        id: String,
        title: String,
        artist: String = "Kairo",
        album: String = "Afterglow",
        folder: String = "Studio",
        relativeFolderPath: String = folder,
        durationMs: Long = 195_000L,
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
        mimeType = "audio/mpeg",
        bitrateKbps = 320,
        sizeBytes = 6_200_000L,
        dateAddedSec = 1700000000L,
        resumePositionMs = resumePositionMs,
        relativeFolderPath = relativeFolderPath
    )
}
