package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.example.data.model.ArtworkStageMode
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioTrack
import com.example.data.model.CrossfadePreviewState
import com.example.data.model.EqualizerBandUi
import com.example.data.model.SeekBarStyle
import com.example.data.model.SmartPlaylistType
import com.example.data.model.ThemePresetBundle
import com.example.data.model.VisualizerStyle
import com.example.data.model.WaveformData
import com.example.playback.PlaybackUiState
import com.example.ui.components.CategoryArtType
import com.example.ui.components.CategoryArtwork
import com.example.ui.components.EqualizerCurvePreview
import com.example.ui.components.InteractiveWaveformBar
import com.example.ui.components.NowPlayingVisualizerStrip
import com.example.ui.components.SettingsThemePresetsCard
import com.example.ui.components.SmartMixCoverTile
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.viewmodel.LibraryUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase12GraphicsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleTrack(): AudioTrack = AudioTrack(
        id = "g1",
        contentUri = "content://media/external/audio/media/42",
        title = "Obsidian Glow",
        artist = "Studio Signal",
        album = "Hardware Sessions",
        albumId = 42L,
        durationMs = 210_000L,
        albumArtUri = null,
        folderName = "Masters",
        mimeType = "audio/flac",
        bitrateKbps = 1411,
        sizeBytes = 38_000_000L,
        dateAddedSec = 1_700_000_000L
    )

    @Test
    fun nowPlayingScreen_rendersAllStagesAndVuMeterInAmoledDark() {
        val stageState = mutableStateOf(ArtworkStageMode.COVER)
        val track = sampleTrack()
        val playback = PlaybackUiState(
            currentTrack = track,
            isPlaying = true,
            positionMs = 60_000L,
            durationMs = 210_000L
        )
        val meter = AudioMeterSnapshot(
            leftLevel = 0.82f,
            rightLevel = 0.68f,
            spectrumBands = List(16) { idx -> 0.15f + (idx % 5) * 0.16f }
        )

        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true, amoledBlack = true) {
                NowPlayingScreen(
                    playbackState = playback,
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
                    artworkStageMode = stageState.value,
                    liveAudioMeter = meter,
                    reduceMotion = true,
                    visualizerStyle = VisualizerStyle.BARS,
                    waveform = WaveformData(trackId = track.id, amplitudes = List(32) { 0.55f }, isRealPcm = true)
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("np_cover_stage").assertIsDisplayed()
        composeTestRule.onNodeWithTag("np_live_vu_meter").assertIsDisplayed()

        composeTestRule.runOnUiThread { stageState.value = ArtworkStageMode.VINYL }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("np_vinyl_stage").assertIsDisplayed()

        composeTestRule.runOnUiThread { stageState.value = ArtworkStageMode.SPECTRUM }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("np_live_spectrum_stage").assertIsDisplayed()
    }

    @Test
    fun equalizerCurvePreview_rendersRecessedPanelDbLabelsAndAutoEqBadge() {
        val dspBands = listOf(
            EqualizerBandUi(0, 31, 300),
            EqualizerBandUi(1, 62, 150),
            EqualizerBandUi(2, 125, -100),
            EqualizerBandUi(3, 250, 0),
            EqualizerBandUi(4, 500, 200),
            EqualizerBandUi(5, 1000, -150),
            EqualizerBandUi(6, 2000, 100),
            EqualizerBandUi(7, 4000, 250),
            EqualizerBandUi(8, 8000, 400),
            EqualizerBandUi(9, 16000, 200)
        )
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                EqualizerCurvePreview(
                    bands = emptyList(),
                    dspBands = dspBands,
                    preampGainDb = -1.5f,
                    autoEqProfileName = "Sennheiser HD 600",
                    autoEqPreampDb = -2.0f,
                    isEnabled = true,
                    activePreset = "Studio Reference",
                    reduceMotion = false,
                    onDspBandLevelChange = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_frequency_curve").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_curve_autoeq_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("+15").assertIsDisplayed()
        composeTestRule.onNodeWithText("0").assertIsDisplayed()
        composeTestRule.onNodeWithText("-15").assertIsDisplayed()
    }

    @Test
    fun settingsThemePresetsCard_rendersLiveMiniPreviewsForBuiltIns() {
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                SettingsThemePresetsCard(
                    libraryState = LibraryUiState(),
                    onApplyPreset = {},
                    onSaveCustomPreset = {},
                    onDeleteCustomPreset = {},
                    onExportPresetJson = {},
                    onImportPresetJson = {},
                    onResetDefaults = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        ThemePresetBundle.builtInPresets.forEach { preset ->
            composeTestRule.onNodeWithTag("theme_preset_card_${preset.name.lowercase().replace(' ', '_')}").assertExists()
        }
    }

    @Test
    fun categoryArtworkAndSmartMixCoverTiles_renderAllFallbacksAndTypes() {
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Column {
                    Row {
                        CategoryArtwork(
                            artUri = null,
                            categoryType = CategoryArtType.ARTIST,
                            name = "Miles",
                            size = 48.dp,
                            shape = RoundedCornerShape(24.dp)
                        )
                        CategoryArtwork(
                            artUri = null,
                            categoryType = CategoryArtType.GENRE,
                            name = "Ambient",
                            size = 48.dp,
                            shape = RoundedCornerShape(12.dp)
                        )
                        CategoryArtwork(
                            artUri = null,
                            categoryType = CategoryArtType.FOLDER,
                            name = "Masters",
                            size = 48.dp,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    Row {
                        SmartPlaylistType.entries.forEach { type ->
                            SmartMixCoverTile(
                                type = type,
                                size = 44.dp,
                                accentColor = MaterialTheme.colorScheme.primary,
                                secondaryColor = MaterialTheme.colorScheme.secondary,
                                tertiaryColor = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Miles artist artwork").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Ambient genre artwork").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Masters folder artwork").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Liked Songs cover").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Lossless Vault cover").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Unplayed Gems cover").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Most Played cover").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Recently Added cover").assertIsDisplayed()
    }

    @Test
    fun interactiveWaveformAndVisualizer_renderGlowStylesWithAndWithoutReduceMotion() {
        val reduceMotionState = mutableStateOf(false)
        composeTestRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Column {
                    InteractiveWaveformBar(
                        progress = 0.5f,
                        trackKey = "wf1",
                        amplitudes = List(32) { idx -> 0.2f + (idx % 6) * 0.12f },
                        loopStartFraction = 0.2f,
                        loopEndFraction = 0.7f,
                        activeColor = Color.Cyan,
                        inactiveColor = Color.DarkGray,
                        loopColor = Color.Yellow,
                        onScrubStartOrMove = {},
                        onScrubEnd = {},
                        crossfadePreview = CrossfadePreviewState(
                            isActive = true,
                            progress = 0.4f,
                            incomingTitle = "Next",
                            incomingAmplitudes = List(24) { 0.45f }
                        ),
                        seekBarStyle = SeekBarStyle.MIRROR_WAVE
                    )
                    NowPlayingVisualizerStrip(
                        style = VisualizerStyle.AMBIENT_PULSE,
                        meter = AudioMeterSnapshot(leftLevel = 0.75f, rightLevel = 0.70f),
                        isPlaying = true,
                        accentColor = Color.Cyan,
                        secondaryColor = Color.Magenta,
                        reduceMotion = reduceMotionState.value
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_waveform").assertIsDisplayed()
        composeTestRule.onNodeWithTag("np_visualizer_ambient_pulse").assertIsDisplayed()

        composeTestRule.runOnUiThread { reduceMotionState.value = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_waveform").assertIsDisplayed()
        composeTestRule.onNodeWithTag("np_visualizer_ambient_pulse").assertIsDisplayed()
    }
}
