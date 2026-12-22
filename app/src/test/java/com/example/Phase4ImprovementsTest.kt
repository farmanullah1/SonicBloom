package com.example

import android.content.Context
import android.os.PowerManager
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesRepository
import com.example.data.local.SonicBloomDatabase
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.DeviceRouteInfo
import com.example.data.model.ErrorCause
import com.example.data.model.ErrorSeverity
import com.example.data.model.ErrorStatus
import com.example.data.repository.ErrorLogRepository
import com.example.data.repository.MusicLibraryRepository
import com.example.diagnostics.AppErrorLogger
import com.example.playback.AudioEffectManager
import com.example.playback.PlaybackController
import com.example.playback.PlaybackUiState
import com.example.ui.components.InteractiveWaveformBar
import com.example.ui.components.PlaybackSpeedDialog
import com.example.ui.components.QueueBottomSheet
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.viewmodel.ErrorLogDiagnosticsDelegate
import com.example.ui.viewmodel.EqualizerPreferencesDelegate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4ImprovementsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleTrack(id: String = "p4_1") = AudioTrack(
        id = id,
        contentUri = "content://media/external/audio/media/901",
        title = "Solar Echo",
        artist = "Kairo Vance",
        album = "Horizon",
        albumId = 44L,
        durationMs = 240_000L,
        albumArtUri = null,
        folderName = "Studio",
        mimeType = "audio/flac",
        bitrateKbps = 980,
        sizeBytes = 24_000_000L,
        dateAddedSec = 1_700_000_000L
    )

    @Test
    fun interactiveWaveformBar_has48dpHeight_andSupportsTalkBackSetProgress() {
        var scrubbedTo: Float? = null
        composeTestRule.setContent {
            SonicBloomTheme {
                InteractiveWaveformBar(
                    progress = 0.42f,
                    trackKey = "p4_wf",
                    amplitudes = listOf(0.2f, 0.6f, 0.9f, 0.4f),
                    loopStartFraction = null,
                    loopEndFraction = null,
                    activeColor = Color(0xFFFF6B4A),
                    inactiveColor = Color.Gray,
                    loopColor = Color.Cyan,
                    onScrubStartOrMove = {},
                    onScrubEnd = { scrubbedTo = it }
                )
            }
        }

        val node = composeTestRule.onNodeWithTag("now_playing_waveform")
        node.assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ProgressBarRangeInfo,
                    ProgressBarRangeInfo(0.42f, 0f..1f)
                )
            )
            .performSemanticsAction(SemanticsActions.SetProgress) { action ->
                action(0.75f)
            }

        assertEquals(0.75f, scrubbedTo ?: -1f, 0.001f)
    }

    @OptIn(ExperimentalSharedTransitionApi::class)
    @Test
    fun nowPlayingScreen_routeAndAbLoopBadgesMeet48dpTouchTargets() {
        val track = sampleTrack()
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                NowPlayingScreen(
                    playbackState = PlaybackUiState(
                        queue = listOf(track),
                        currentIndex = 0,
                        currentTrack = track,
                        durationMs = track.durationMs,
                        positionMs = 30_000L,
                        activeRouteInfo = DeviceRouteInfo(AudioOutputRoute.BLUETOOTH, "Studio Buds")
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
        composeTestRule.onNodeWithTag("np_output_route_badge")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        composeTestRule.onNodeWithTag("now_playing_ab_loop_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun musicLibraryRepository_backgroundIndexingRespectsPowerSaveMode() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SonicBloomDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MusicLibraryRepository(context, db.sonicBloomDao(), db)
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            val shadowPower = shadowOf(powerManager)

            shadowPower.setIsPowerSaveMode(false)
            assertFalse(repo.isBackgroundIndexingConstrained())

            shadowPower.setIsPowerSaveMode(true)
            assertTrue(repo.isBackgroundIndexingConstrained())
            shadowPower.setIsPowerSaveMode(false)
        } finally {
            db.close()
        }
    }

    @Test
    fun extractedQueueAndSpeedDialogs_renderAndInvokeCallbacks() {
        var selectedSpeed: Float? = null
        var jumpedIndex: Int? = null
        val track = sampleTrack()

        var showQueue by mutableStateOf(false)

        composeTestRule.setContent {
            SonicBloomTheme {
                if (!showQueue) {
                    PlaybackSpeedDialog(
                        currentSpeed = 1.0f,
                        onDismiss = {},
                        onSelectSpeed = { selectedSpeed = it }
                    )
                } else {
                    QueueBottomSheet(
                        queue = listOf(track),
                        currentIndex = 0,
                        isPlaying = true,
                        onDismiss = {},
                        onJumpToIndex = { jumpedIndex = it },
                        onMoveItem = { _, _ -> },
                        onRemoveIndex = {},
                        onClearQueue = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("speed_option_1.25").performClick()
        assertEquals(1.25f, selectedSpeed ?: -1f, 0.001f)

        composeTestRule.runOnUiThread { showQueue = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("queue_clear_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("queue_drag_handle_0", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(null, jumpedIndex)
    }

    @Test
    fun extractedDelegates_manageErrorLogFiltersAndDspPreferences() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SonicBloomDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        try {
            val dao = db.sonicBloomDao()
            val errorRepo = ErrorLogRepository(context, dao)
            val libraryRepo = MusicLibraryRepository(context, dao, db)
            val prefsRepo = PreferencesRepository(context)
            val effectManager = AudioEffectManager()
            val playbackController = PlaybackController(
                context = context,
                libraryRepository = libraryRepo,
                preferencesRepository = prefsRepo,
                audioEffectManager = effectManager
            )

            errorRepo.logEntry(
                AppErrorLogger.buildEntry(
                    severity = ErrorSeverity.ERROR,
                    component = "AudioFX",
                    message = "EQ failure",
                    likelyCauseOverride = ErrorCause.DEVICE
                )
            )

            val diagnosticsDelegate = ErrorLogDiagnosticsDelegate(
                scope = scope,
                errorLogRepository = errorRepo,
                emitEvent = {}
            )
            diagnosticsDelegate.updateSearchQuery("EQ")
            diagnosticsDelegate.toggleSeverityFilter(ErrorSeverity.ERROR)
            assertEquals("EQ", diagnosticsDelegate.errorLogFilter.value.query)
            assertEquals(ErrorSeverity.ERROR, diagnosticsDelegate.errorLogFilter.value.severity)
            assertEquals(1, errorRepo.errorLogs.first().size)
            val entryId = errorRepo.errorLogs.first().first().id
            errorRepo.updateStatus(entryId, ErrorStatus.RESOLVED)
            assertEquals(ErrorStatus.RESOLVED, errorRepo.errorLogs.first().first().status)

            val eqDelegate = EqualizerPreferencesDelegate(
                appContext = context,
                scope = scope,
                libraryRepository = libraryRepo,
                preferencesRepository = prefsRepo,
                playbackController = playbackController,
                audioEffectManager = effectManager,
                isAutoSwitchDeviceEq = { false },
                playbackStateProvider = { PlaybackUiState() },
                emitEvent = {},
                tryEmitEvent = {}
            )
            eqDelegate.setStereoWidth(1.4f)
            assertEquals(1.4f, effectManager.state.value.stereoWidth, 0.001f)
            playbackController.release()
        } finally {
            scope.cancel()
            db.close()
        }
    }
}
