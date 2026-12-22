package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.example.data.model.AudioTrack
import com.example.data.model.AutoEqProfileSummary
import com.example.data.model.DynamicTrackColors
import com.example.data.model.EqualizerBandUi
import com.example.data.model.EqualizerState
import com.example.data.model.QueueSnapshotSummary
import com.example.data.model.SleepTimerState
import com.example.data.model.ThemeMode
import com.example.data.model.TrackAnnotation
import com.example.playback.PlaybackUiState
import com.example.ui.components.EqualizerBottomSheet
import com.example.ui.components.QueueBottomSheet
import com.example.ui.screens.BrowseScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.TracksScreen
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.viewmodel.LibraryUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase8UiFeaturesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun equalizerBottomSheet_displaysCurveAndAutoEqChipsWithCallbacks() {
        var importClicked = false
        var selectedAutoEq: String? = null
        var deletedAutoEq: String? = null

        val eqState = EqualizerState(
            isEnabled = true,
            isAvailable = true,
            bands = listOf(EqualizerBandUi(0, 60, 0)),
            autoEqProfiles = listOf(
                AutoEqProfileSummary(name = "Aria", preampDb = -4.5f, filterCount = 5)
            ),
            activeAutoEqProfileName = "Aria",
            autoEqPreampDb = -4.5f
        )

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                EqualizerBottomSheet(
                    equalizerState = eqState,
                    presets = listOf("Flat", "Rock"),
                    onDismiss = {},
                    onToggleEnabled = {},
                    onSelectPreset = {},
                    onBandLevelChange = { _, _ -> },
                    onBassBoostChange = {},
                    onImportAutoEqProfile = { importClicked = true },
                    onSelectAutoEqProfile = { selectedAutoEq = it },
                    onDeleteAutoEqProfile = { deletedAutoEq = it }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_frequency_curve").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_autoeq_section").performScrollTo()
        composeTestRule.onNodeWithTag("eq_import_autoeq_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("eq_autoeq_chip_Aria").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("eq_delete_autoeq_Aria").performScrollTo().assertIsDisplayed().performClick()

        assertTrue(importClicked)
        assertEquals("Aria", selectedAutoEq)
        assertEquals("Aria", deletedAutoEq)
    }

    @Test
    fun tracksScreen_andBrowseScreen_renderFilterRecoveryChipsAndInvokeResets() {
        var tracksResetDur = false
        var tracksClearExcluded = false
        val emptyFilteredState = LibraryUiState(
            allTracks = emptyList(),
            filteredTracks = emptyList(),
            hasAudioPermission = true,
            minTrackDurationSec = 45,
            excludedFolders = setOf("VoiceNotes")
        )

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                TracksScreen(
                    libraryState = emptyFilteredState,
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
                    onResetMinDuration = { tracksResetDur = true },
                    onClearExcludedFolders = { tracksClearExcluded = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("empty_state_reset_duration_chip").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("empty_state_restore_folders_chip").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(tracksResetDur)
        assertTrue(tracksClearExcluded)
    }

    @Test
    fun browseScreen_emptyAlbumsStateDisplaysRecoveryChips() {
        var browseResetDur = false
        var browseClearExcluded = false
        val emptyState = LibraryUiState(
            allTracks = emptyList(),
            albums = emptyList(),
            hasAudioPermission = true,
            minTrackDurationSec = 30,
            excludedFolders = setOf("Recordings")
        )

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = false) {
                BrowseScreen(
                    libraryState = emptyState,
                    onCycleTheme = {},
                    onOpenSettings = {},
                    onBrowseSearchChange = {},
                    onSelectTab = {},
                    onOpenAlbum = {},
                    onOpenArtist = {},
                    onOpenFolder = {},
                    onResetMinDuration = { browseResetDur = true },
                    onClearExcludedFolders = { browseClearExcluded = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("empty_state_reset_duration_chip").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("empty_state_restore_folders_chip").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(browseResetDur)
        assertTrue(browseClearExcluded)
    }

    @Test
    fun queueBottomSheet_savesRestoresAndDeletesQueueWorkspaces() {
        var savedWorkspaceName: String? = null
        var restoredId: Long? = null
        var deletedId: Long? = null
        val t1 = sampleTrack("q1", "Neon Highway")

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                QueueBottomSheet(
                    queue = listOf(t1),
                    currentIndex = 0,
                    isPlaying = true,
                    onDismiss = {},
                    onJumpToIndex = {},
                    onMoveItem = { _, _ -> },
                    onRemoveIndex = {},
                    onClearQueue = {},
                    queueSnapshots = listOf(
                        QueueSnapshotSummary(
                            id = 5L,
                            name = "Gym Mix",
                            trackIds = listOf("q1"),
                            trackCount = 1
                        )
                    ),
                    onSaveQueueWorkspace = { savedWorkspaceName = it },
                    onRestoreQueueWorkspace = { restoredId = it },
                    onDeleteQueueWorkspace = { deletedId = it }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("queue_workspace_chip_5").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("queue_delete_workspace_5").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("queue_save_workspace_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("queue_workspace_name_input").performTextReplacement("Night Drive")
        composeTestRule.onNodeWithTag("queue_workspace_save_confirm").performClick()

        assertEquals(5L, restoredId)
        assertEquals(5L, deletedId)
        assertEquals("Night Drive", savedWorkspaceName)
    }

    @Test
    fun homeScreen_rendersQuickResumeCardWithDynamicAmbientColors() {
        val track = sampleTrack("hr1", "Nocturne Bloom")
        val state = LibraryUiState(
            allTracks = listOf(track),
            recentlyPlayed = listOf(track),
            hasAudioPermission = true
        )

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                HomeScreen(
                    libraryState = state,
                    currentTrackId = track.id,
                    isPlaying = true,
                    sleepTimer = SleepTimerState(),
                    onCycleTheme = {},
                    onOpenSettings = {},
                    onRequestAudioPermission = {},
                    trackAnnotations = mapOf(track.id to TrackAnnotation(track.id, resumePositionMs = 45_000L)),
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
                    currentPositionMs = 45_000L,
                    dynamicColors = DynamicTrackColors(
                        accentColor = Color(0xFFFF7556),
                        surfaceTint = Color(0xFF2B1C19)
                    )
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_quick_resume_card").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w960dp-h720dp")
    fun nowPlayingScreen_wideTabletViewportRendersTwoPaneLayout() {
        val track = sampleTrack("np_tab", "Wide Horizon")
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                NowPlayingScreen(
                    playbackState = PlaybackUiState(currentTrack = track, queue = listOf(track), currentIndex = 0),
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
    }

    @Test
    @Config(qualifiers = "w640dp-h400dp")
    fun nowPlayingScreen_compactLandscapeViewportRendersSplitLayout() {
        val track = sampleTrack("np_land", "Compact Stage")
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                NowPlayingScreen(
                    playbackState = PlaybackUiState(currentTrack = track, queue = listOf(track), currentIndex = 0),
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
    }

    private fun sampleTrack(id: String, title: String) = AudioTrack(
        id = id,
        contentUri = "content://media/$id",
        title = title,
        artist = "Kairo",
        album = "Afterglow",
        albumId = 1L,
        durationMs = 210_000L,
        albumArtUri = null,
        folderName = "Studio",
        mimeType = "audio/mpeg",
        bitrateKbps = 320,
        sizeBytes = 6_500_000L,
        dateAddedSec = 1700000000L
    )
}
