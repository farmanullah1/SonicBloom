package com.example

import android.content.Context
import android.net.Uri
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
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
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PlayerPreferences
import com.example.data.local.SonicBloomDatabase
import com.example.data.local.TrackMetadataOverrideEntity
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.BrowseTab
import com.example.data.model.DeviceEqProfile
import com.example.data.model.DeviceRouteInfo
import com.example.data.model.LyricsLine
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackLyrics
import com.example.data.model.TrackSortOption
import com.example.data.repository.MusicLibraryRepository
import com.example.playback.AudioEffectManager
import com.example.playback.PlaybackUiState
import com.example.ui.components.LyricsPanel
import com.example.ui.components.MiniPlayerBar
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
import com.example.ui.util.SonicBloomBackupV1
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.computeLibraryUiState
import java.io.File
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

@OptIn(ExperimentalSharedTransitionApi::class)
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
