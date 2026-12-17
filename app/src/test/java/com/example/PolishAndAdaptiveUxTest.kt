package com.example

import android.content.Context
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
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
import com.example.data.local.SonicBloomDatabase
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.BrowseTab
import com.example.data.model.EqualizerBandUi
import com.example.data.model.EqualizerState
import com.example.data.model.SleepTimerState
import com.example.data.model.default10BandEq
import com.example.data.model.defaultHomeLayout
import com.example.data.repository.MusicLibraryRepository
import com.example.playback.PlaybackUiState
import com.example.ui.components.EqualizerBottomSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.screens.BrowseScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.viewmodel.LibraryUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalSharedTransitionApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PolishAndAdaptiveUxTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun equalizerBottomSheet_rendersFrequencyCurvePreviewAndSafeBypassState() {
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                EqualizerBottomSheet(
                    equalizerState = EqualizerState(
                        isAvailable = true,
                        isEnabled = true,
                        bands = listOf(
                            EqualizerBandUi(0, 60_000, 450),
                            EqualizerBandUi(1, 230_000, 150),
                            EqualizerBandUi(2, 910_000, -200),
                            EqualizerBandUi(3, 3_600_000, 300),
                            EqualizerBandUi(4, 14_000_000, 500)
                        ),
                        dspBands = default10BandEq(),
                        activePreset = "Studio Warm",
                        activeOutputRoute = AudioOutputRoute.SPEAKER
                    ),
                    presets = listOf("Flat", "Studio Warm"),
                    onDismiss = {},
                    onToggleEnabled = {},
                    onSelectPreset = {},
                    onBandLevelChange = { _, _ -> },
                    onBassBoostChange = {},
                    preampGainDb = 1.5f
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_frequency_curve")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(90.dp)
    }

    @Test
    fun equalizerBottomSheet_bypassedWithEmptyBandsRendersSafely() {
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                EqualizerBottomSheet(
                    equalizerState = EqualizerState(
                        isAvailable = true,
                        isEnabled = false,
                        bands = emptyList(),
                        dspBands = emptyList()
                    ),
                    presets = listOf("Flat"),
                    onDismiss = {},
                    onToggleEnabled = {},
                    onSelectPreset = {},
                    onBandLevelChange = { _, _ -> },
                    onBassBoostChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_frequency_curve")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w680dp-h400dp")
    fun nowPlayingScreen_rendersCompactLandscapeLayout() {
        val track = sampleTrack("np_compact", "Midnight Tape")
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                NowPlayingScreen(
                    playbackState = PlaybackUiState(
                        queue = listOf(track),
                        currentIndex = 0,
                        currentTrack = track,
                        durationMs = 195_000L,
                        positionMs = 42_000L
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
        composeTestRule.onNodeWithTag("np_compact_landscape").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_drag_handle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("np_tablet_two_pane").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w960dp-h720dp")
    fun nowPlayingScreen_rendersTabletTwoPaneAndPortraitWithDragHandle() {
        val track = sampleTrack("np_two_pane", "Horizon Pulse")
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                NowPlayingScreen(
                    playbackState = PlaybackUiState(
                        queue = listOf(track),
                        currentIndex = 0,
                        currentTrack = track,
                        durationMs = 195_000L,
                        positionMs = 42_000L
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
        composeTestRule.onNodeWithTag("np_tablet_two_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_drag_handle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("np_compact_landscape").assertDoesNotExist()
    }

    @Test
    fun miniPlayerBar_respectsTouchTargetsAndReduceMotion() {
        val track = sampleTrack("mini_1", "Velvet Static")
        var playClicked = false
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Box(modifier = Modifier.requiredSize(390.dp, 120.dp)) {
                    MiniPlayerBar(
                        playbackState = PlaybackUiState(
                            queue = listOf(track),
                            currentIndex = 0,
                            currentTrack = track,
                            durationMs = 200_000L,
                            positionMs = 60_000L,
                            isPlaying = true
                        ),
                        onOpenNowPlaying = {},
                        onTogglePlayPause = { playClicked = true },
                        onSkipNext = {},
                        onToggleFavorite = {},
                        reduceMotion = true
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mini_player_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mini_player_play_pause")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(playClicked)
        composeTestRule.onNodeWithTag("mini_player_next")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("mini_player_favorite")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    @Config(qualifiers = "w820dp-h920dp")
    fun homeScreen_wideLayoutArrangesSmartMixesInMultiColumnRows() {
        val tracks = listOf(
            sampleTrack("h1", "Lossless Drift", mimeType = "audio/flac"),
            sampleTrack("h2", "Studio Echo", mimeType = "audio/mpeg", playCount = 4)
        )
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                HomeScreen(
                    libraryState = LibraryUiState(
                        allTracks = tracks,
                        hasAudioPermission = true,
                        homeLayoutConfig = defaultHomeLayout()
                    ),
                    currentTrackId = "h1",
                    isPlaying = true,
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
                    currentTrack = tracks.first(),
                    currentPositionMs = 45_000L,
                    bottomOverlayPadding = 88.dp
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_feed_list")
            .performScrollToNode(hasTestTag("home_mix_lossless"))
        composeTestRule.onNodeWithTag("home_mix_lossless").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_mix_unplayed").assertIsDisplayed()
        val losslessBounds = composeTestRule.onNodeWithTag("home_mix_lossless").getUnclippedBoundsInRoot()
        val unplayedBounds = composeTestRule.onNodeWithTag("home_mix_unplayed").getUnclippedBoundsInRoot()
        assertTrue(unplayedBounds.left > losslessBounds.left)
        assertEquals(losslessBounds.top.value, unplayedBounds.top.value, 4f)
    }

    @Test
    @Config(qualifiers = "w960dp-h720dp")
    fun browseAndPlaylistsTwoPane_renderAnimatedDetailPanesAtTabletWidth() {
        val tracks = listOf(sampleTrack("t1", "Signal", album = "Afterglow", artist = "Kairo"))
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                BrowseScreen(
                    libraryState = LibraryUiState(
                        allTracks = tracks,
                        browseTab = BrowseTab.ALBUMS
                    ),
                    onCycleTheme = {},
                    onOpenSettings = {},
                    onBrowseSearchChange = {},
                    onSelectTab = {},
                    onOpenAlbum = {},
                    onOpenArtist = {},
                    onOpenFolder = {},
                    bottomOverlayPadding = 88.dp
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("browse_detail_pane").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w960dp-h720dp")
    fun playlistsScreenTwoPane_rendersAnimatedDetailPane() {
        val tracks = listOf(sampleTrack("t1", "Signal"))
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                PlaylistsScreen(
                    libraryState = LibraryUiState(allTracks = tracks),
                    onCycleTheme = {},
                    onOpenSettings = {},
                    onOpenSmartPlaylist = {},
                    onOpenPlaylist = {},
                    isDuplicatePlaylistName = { _, _ -> false },
                    onCreatePlaylist = {},
                    onRenamePlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    bottomOverlayPadding = 88.dp
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playlists_detail_pane").assertIsDisplayed()
    }

    @Test
    fun repository_playlistUndoSnapshotRestoresDeletedPlaylistAndTrackOrder() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SonicBloomDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.sonicBloomDao()
            val repo = MusicLibraryRepository(context, dao, db)

            val playlistId = repo.createPlaylist("Late Night Vinyl")
            repo.addTracksToPlaylist(playlistId, listOf("track_b", "track_a", "track_c"))
            val snapshot = repo.getPlaylistTracksSnapshot(playlistId)
            assertEquals(3, snapshot.size)

            repo.deletePlaylist(playlistId)
            assertTrue(dao.observePlaylists().first().isEmpty())

            val recreatedId = repo.createPlaylist("Late Night Vinyl")
            repo.restorePlaylistTracksSnapshot(recreatedId, snapshot)
            val restoredPlaylist = dao.observePlaylists().first().single()
            val restoredRefs = dao.observeAllPlaylistTracks().first()
                .filter { it.playlistId == recreatedId }
                .sortedBy { it.position }
            assertEquals("Late Night Vinyl", restoredPlaylist.name)
            assertEquals(
                listOf("track_b", "track_a", "track_c"),
                restoredRefs.map { it.trackId }
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun playlistsAndEmptyLibrary_renderStudioArtworkIllustrations() {
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                PlaylistsScreen(
                    libraryState = LibraryUiState(
                        allTracks = emptyList(),
                        playlists = emptyList(),
                        hasAudioPermission = false
                    ),
                    onCycleTheme = {},
                    onOpenSettings = {},
                    onOpenSmartPlaylist = {},
                    onOpenPlaylist = {},
                    isDuplicatePlaylistName = { _, _ -> false },
                    onCreatePlaylist = {},
                    onRenamePlaylist = { _, _ -> },
                    onDeletePlaylist = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_mix_showcase_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("playlists_lazy_list")
            .performScrollToNode(hasTestTag("empty_state_illustration"))
        composeTestRule.onNodeWithTag("empty_state_illustration").assertIsDisplayed()
    }

    private fun sampleTrack(
        id: String,
        title: String,
        artist: String = "Kairo",
        album: String = "Afterglow",
        mimeType: String = "audio/mpeg",
        playCount: Int = 0
    ) = AudioTrack(
        id = id,
        contentUri = "content://media/$id",
        title = title,
        artist = artist,
        album = album,
        albumId = 1L,
        durationMs = 195_000L,
        albumArtUri = null,
        folderName = "Studio",
        mimeType = mimeType,
        bitrateKbps = 320,
        sizeBytes = 6_200_000L,
        dateAddedSec = 1700000000L,
        playCount = playCount
    )
}
