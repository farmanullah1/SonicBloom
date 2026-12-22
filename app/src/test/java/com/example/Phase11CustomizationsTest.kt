package com.example

import android.content.Context
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesRepository
import com.example.data.model.AppFontPreset
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioTrack
import com.example.data.model.BottomNavLabelMode
import com.example.data.model.BottomNavTabConfig
import com.example.data.model.BottomNavTabKey
import com.example.data.model.HomeCardDensity
import com.example.data.model.LyricsAlignment
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.MiniPlayerSwipeAction
import com.example.data.model.SeekBarStyle
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePresetBundle
import com.example.data.model.VisualizerStyle
import com.example.data.model.WaveformData
import com.example.data.model.defaultBottomNavTabs
import com.example.data.model.normalizeBottomNavTabs
import com.example.data.model.sanitizeSeekIntervalSeconds
import com.example.playback.PlaybackUiState
import com.example.ui.components.InteractiveWaveformBar
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.NowPlayingVisualizerStrip
import com.example.ui.components.SettingsNavigationBarCard
import com.example.ui.components.SettingsThemePresetsCard
import com.example.ui.screens.NowPlayingTransportControls
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.theme.SyneFontFamily
import com.example.ui.theme.buildSonicBloomTypography
import com.example.ui.theme.resolveSonicBloomColorScheme
import com.example.ui.util.ThemePresetCodec
import com.example.ui.viewmodel.LibraryUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase11CustomizationsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleTrack(): AudioTrack = AudioTrack(
        id = "t1",
        contentUri = "content://media/external/audio/media/1",
        title = "Studio Echo",
        artist = "Sonic Bloom",
        album = "Sessions",
        albumId = 10L,
        durationMs = 180_000L,
        albumArtUri = null,
        folderName = "Music",
        mimeType = "audio/flac",
        bitrateKbps = 960,
        sizeBytes = 24_000_000L,
        dateAddedSec = 1_700_000_000L
    )

    @Test
    fun colorScheme_amoledOnlyInDarkAndHighContrastSharpensEdges() {
        val amoledDark = resolveSonicBloomColorScheme(
            base = darkColorScheme(),
            darkTheme = true,
            accentPreset = StudioAccentPreset.TEAL,
            amoledBlack = true,
            highContrast = false,
            isMaterialYou = false
        )
        assertEquals(Color.Black, amoledDark.background)
        assertEquals(Color.Black, amoledDark.surfaceContainerLowest)

        val lightWithAmoledFlag = resolveSonicBloomColorScheme(
            base = lightColorScheme(),
            darkTheme = false,
            accentPreset = StudioAccentPreset.CORAL,
            amoledBlack = true,
            highContrast = false,
            isMaterialYou = false
        )
        assertTrue(lightWithAmoledFlag.background != Color.Black)

        val hcDark = resolveSonicBloomColorScheme(
            base = darkColorScheme(),
            darkTheme = true,
            accentPreset = StudioAccentPreset.CORAL,
            amoledBlack = true,
            highContrast = true,
            isMaterialYou = false
        )
        assertEquals(Color.White, hcDark.onSurface)
        assertEquals(Color(0xFF8C96AA), hcDark.outline)

        val hcLight = resolveSonicBloomColorScheme(
            base = lightColorScheme(),
            darkTheme = false,
            accentPreset = StudioAccentPreset.AMBER,
            amoledBlack = false,
            highContrast = true,
            isMaterialYou = false
        )
        assertEquals(Color.Black, hcLight.onSurface)
        assertEquals(Color(0xFF474C57), hcLight.outline)
    }

    @Test
    fun typography_distinctDisplayFamiliesAndScaleClamping() {
        assertEquals(SyneFontFamily, buildSonicBloomTypography(AppFontPreset.STUDIO_SYNE).displayLarge.fontFamily)
        assertEquals(InterFontFamily, buildSonicBloomTypography(AppFontPreset.MODERN_CLEAN).displayLarge.fontFamily)
        assertEquals(LoraFontFamily, buildSonicBloomTypography(AppFontPreset.EDITORIAL_SERIF).displayLarge.fontFamily)
        assertEquals(JetBrainsMonoFamily, buildSonicBloomTypography(AppFontPreset.MONO_TECH).displayLarge.fontFamily)

        val tooSmall = buildSonicBloomTypography(AppFontPreset.STUDIO_SYNE, scale = 0.5f)
        val clampedSmall = buildSonicBloomTypography(AppFontPreset.STUDIO_SYNE, scale = 0.9f)
        assertEquals(clampedSmall.bodyLarge.fontSize, tooSmall.bodyLarge.fontSize)

        val tooLarge = buildSonicBloomTypography(AppFontPreset.STUDIO_SYNE, scale = 2.0f)
        val clampedLarge = buildSonicBloomTypography(AppFontPreset.STUDIO_SYNE, scale = 1.2f)
        assertEquals(clampedLarge.bodyLarge.fontSize, tooLarge.bodyLarge.fontSize)
    }

    @Test
    fun normalizeBottomNavTabs_pinsHomeEnforcesMinTwoDeduplicatesAndRestoresMissing() {
        val raw = listOf(
            BottomNavTabConfig(BottomNavTabKey.HOME.name, visible = false),
            BottomNavTabConfig(BottomNavTabKey.HOME.name, visible = false),
            BottomNavTabConfig(BottomNavTabKey.TRACKS.name, visible = false),
            BottomNavTabConfig("UNKNOWN_TAB", visible = true)
        )
        val normalized = normalizeBottomNavTabs(raw)
        assertEquals(BottomNavTabKey.entries.size, normalized.size)
        assertEquals(BottomNavTabKey.HOME.name, normalized.first().key)
        assertTrue(normalized.first().visible)
        assertTrue(normalized.count { it.visible } >= 2)
        assertTrue(normalized.none { it.key == "UNKNOWN_TAB" })
        assertTrue(normalized.any { it.key == BottomNavTabKey.BROWSE.name })
        assertTrue(normalized.any { it.key == BottomNavTabKey.PLAYLISTS.name })

        val allHidden = BottomNavTabKey.entries.map { BottomNavTabConfig(it.name, visible = false) }
        val recovered = normalizeBottomNavTabs(allHidden)
        assertTrue(recovered.first { it.key == BottomNavTabKey.HOME.name }.visible)
        assertEquals(2, recovered.count { it.visible })
    }

    @Test
    fun sanitizeSeekIntervalSeconds_snapsToAllowedValues() {
        assertEquals(5, sanitizeSeekIntervalSeconds(1))
        assertEquals(5, sanitizeSeekIntervalSeconds(5))
        assertEquals(10, sanitizeSeekIntervalSeconds(10))
        assertEquals(15, sanitizeSeekIntervalSeconds(14))
        assertEquals(30, sanitizeSeekIntervalSeconds(25))
        assertEquals(30, sanitizeSeekIntervalSeconds(99))
    }

    @Test
    fun themePresetCodec_roundTripValidationClampingAndBuiltIns() {
        val original = ThemePresetBundle(
            name = "My Late Studio",
            themeMode = ThemeMode.DARK,
            studioAccentPreset = StudioAccentPreset.COBALT,
            amoledBlackEnabled = true,
            highContrastEnabled = true,
            ambientGlowIntensity = 0.4f,
            appFontPreset = AppFontPreset.EDITORIAL_SERIF,
            uiTextScale = 1.05f,
            lyricsFontScale = 1.25f,
            lyricsAlignment = LyricsAlignment.LEFT,
            lyricsLineSpacingScale = 1.3f,
            lyricsFadeInactiveLines = false,
            seekBarStyle = SeekBarStyle.MIRROR_WAVE,
            visualizerStyle = VisualizerStyle.AMBIENT_PULSE,
            miniPlayerStyle = MiniPlayerStyle.GLASS_PILL,
            miniPlayerShowProgress = false,
            miniPlayerShowFavorite = false,
            homeCardDensity = HomeCardDensity.COMPACT,
            bottomNavLabelMode = BottomNavLabelMode.HIDDEN,
            bottomNavTabsConfig = listOf(
                BottomNavTabConfig(BottomNavTabKey.TRACKS.name, true),
                BottomNavTabConfig(BottomNavTabKey.HOME.name, true)
            ),
            seekBackSeconds = 5,
            seekForwardSeconds = 30,
            miniPlayerSwipeAction = MiniPlayerSwipeAction.SEEK_INTERVAL,
            nowPlayingArtworkSwipeEnabled = false,
            nowPlayingDoubleTapSeekEnabled = true
        )

        val encoded = ThemePresetCodec.encodeBundle(original)
        val decoded = ThemePresetCodec.decodeBundle(encoded).getOrThrow()
        assertEquals("My Late Studio", decoded.name)
        assertFalse(decoded.isBuiltIn)
        assertEquals(AppFontPreset.EDITORIAL_SERIF, decoded.appFontPreset)
        assertEquals(SeekBarStyle.MIRROR_WAVE, decoded.seekBarStyle)
        assertEquals(30, decoded.seekForwardSeconds)
        assertEquals(4, decoded.bottomNavTabsConfig.size)

        assertTrue(ThemePresetCodec.decodeBundle("").isFailure)
        assertTrue(ThemePresetCodec.decodeBundle("{not valid json").isFailure)
        assertTrue(ThemePresetCodec.decodeBundle("""{"version": 99, "name": "Future"}""").isFailure)

        val outOfRangeJson = """
            {
              "version": 1,
              "name": "   ",
              "ambientGlowIntensity": 9.9,
              "uiTextScale": 0.2,
              "lyricsFontScale": 5.0,
              "lyricsLineSpacingScale": 0.1,
              "seekBackSeconds": 2,
              "seekForwardSeconds": 45
            }
        """.trimIndent()
        val clamped = ThemePresetCodec.decodeBundle(outOfRangeJson).getOrThrow()
        assertEquals("Custom Studio", clamped.name)
        assertEquals(1.5f, clamped.ambientGlowIntensity, 0.001f)
        assertEquals(0.9f, clamped.uiTextScale, 0.001f)
        assertEquals(1.6f, clamped.lyricsFontScale, 0.001f)
        assertEquals(1.0f, clamped.lyricsLineSpacingScale, 0.001f)
        assertEquals(5, clamped.seekBackSeconds)
        assertEquals(30, clamped.seekForwardSeconds)

        val many = (1..15).map { ThemePresetBundle(name = "Preset $it") } + listOf(ThemePresetBundle(name = "preset 1"))
        val encodedList = ThemePresetCodec.encodeCustomPresetList(many)
        val decodedList = ThemePresetCodec.decodeCustomPresetList(encodedList)
        assertEquals(12, decodedList.size)

        val builtIns = ThemePresetBundle.builtInPresets
        assertEquals(4, builtIns.size)
        assertEquals(4, builtIns.map { it.name.lowercase() }.distinct().size)
        builtIns.forEach { preset ->
            assertEquals(preset.copy(version = ThemePresetBundle.CURRENT_VERSION), preset.sanitized())
        }
    }

    @Test
    fun preferencesRepository_persistsCustomizationsAndAppliesThemePresets() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = PreferencesRepository(context)

        val customPreset = ThemePresetBundle(
            name = "Quiet OLED",
            themeMode = ThemeMode.DARK,
            studioAccentPreset = StudioAccentPreset.TEAL,
            amoledBlackEnabled = true,
            highContrastEnabled = true,
            appFontPreset = AppFontPreset.MONO_TECH,
            uiTextScale = 1.08f,
            lyricsFontScale = 1.2f,
            lyricsAlignment = LyricsAlignment.LEFT,
            lyricsLineSpacingScale = 1.25f,
            lyricsFadeInactiveLines = false,
            seekBarStyle = SeekBarStyle.MINIMAL_LINE,
            visualizerStyle = VisualizerStyle.BARS,
            miniPlayerStyle = MiniPlayerStyle.GLASS_PILL,
            miniPlayerShowProgress = false,
            miniPlayerShowFavorite = false,
            homeCardDensity = HomeCardDensity.COMPACT,
            bottomNavLabelMode = BottomNavLabelMode.SELECTED_ONLY,
            bottomNavTabsConfig = defaultBottomNavTabs().reversed(),
            seekBackSeconds = 15,
            seekForwardSeconds = 30,
            miniPlayerSwipeAction = MiniPlayerSwipeAction.SEEK_INTERVAL,
            nowPlayingArtworkSwipeEnabled = false,
            nowPlayingDoubleTapSeekEnabled = false
        )

        repo.saveCustomThemePreset(customPreset)
        assertTrue(repo.preferences.first().customThemePresets.any { it.name == "Quiet OLED" })

        repo.applyThemePresetBundle(customPreset)
        val applied = repo.preferences.first()
        assertTrue(applied.amoledBlackEnabled)
        assertTrue(applied.highContrastEnabled)
        assertEquals(AppFontPreset.MONO_TECH, applied.appFontPreset)
        assertEquals(1.08f, applied.uiTextScale, 0.001f)
        assertEquals(LyricsAlignment.LEFT, applied.lyricsAlignment)
        assertEquals(SeekBarStyle.MINIMAL_LINE, applied.seekBarStyle)
        assertEquals(VisualizerStyle.BARS, applied.visualizerStyle)
        assertEquals(MiniPlayerStyle.GLASS_PILL, applied.miniPlayerStyle)
        assertFalse(applied.miniPlayerShowProgress)
        assertFalse(applied.miniPlayerShowFavorite)
        assertEquals(HomeCardDensity.COMPACT, applied.homeCardDensity)
        assertEquals(BottomNavLabelMode.SELECTED_ONLY, applied.bottomNavLabelMode)
        assertEquals(15, applied.seekBackSeconds)
        assertEquals(30, applied.seekForwardSeconds)
        assertEquals(MiniPlayerSwipeAction.SEEK_INTERVAL, applied.miniPlayerSwipeAction)
        assertFalse(applied.nowPlayingArtworkSwipeEnabled)
        assertFalse(applied.nowPlayingDoubleTapSeekEnabled)

        repo.deleteCustomThemePreset("Quiet OLED")
        assertTrue(repo.preferences.first().customThemePresets.none { it.name == "Quiet OLED" })

        // Reset defaults back so other Robolectric tests see clean state
        repo.applyThemePresetBundle(ThemePresetBundle(name = "Defaults"))
    }

    @Test
    fun settingsThemePresetsCard_displaysBuiltInsAndInvokesCallbacks() {
        var appliedName: String? = null
        var resetClicked = false
        var exportClicked = false
        var importClicked = false

        composeTestRule.setContent {
            SonicBloomTheme {
                SettingsThemePresetsCard(
                    libraryState = LibraryUiState(),
                    onApplyPreset = { appliedName = it.name },
                    onSaveCustomPreset = {},
                    onDeleteCustomPreset = {},
                    onExportPresetJson = { exportClicked = true },
                    onImportPresetJson = { importClicked = true },
                    onResetDefaults = { resetClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        ThemePresetBundle.builtInPresets.forEach { preset ->
            composeTestRule.onNodeWithTag("theme_preset_card_${preset.name.lowercase().replace(' ', '_')}").assertExists()
        }
        composeTestRule.onNodeWithTag("theme_preset_card_studio_minimal").performClick()
        composeTestRule.onNodeWithTag("theme_preset_export_button").performClick()
        composeTestRule.onNodeWithTag("theme_preset_import_button").performClick()
        composeTestRule.onNodeWithTag("theme_preset_reset_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("Studio Minimal", appliedName)
        assertTrue(exportClicked)
        assertTrue(importClicked)
        assertTrue(resetClicked)
    }

    @Test
    fun settingsNavigationBarCard_expandsPinsHomeAndReordersTabs() {
        var updatedTabs: List<BottomNavTabConfig>? = null
        composeTestRule.setContent {
            SonicBloomTheme {
                SettingsNavigationBarCard(
                    libraryState = LibraryUiState(),
                    onNavLabelModeChange = {},
                    onNavTabsConfigChange = { updatedTabs = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_nav_bar_card_header").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_nav_toggle_HOME").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("settings_nav_up_TRACKS").performClick()
        composeTestRule.waitForIdle()

        assertEquals(BottomNavTabKey.TRACKS.name, updatedTabs?.first()?.key)
    }

    @Test
    fun nowPlayingVisualizerStrip_rendersBarsAndPulseAndHidesWhenOff() {
        composeTestRule.setContent {
            SonicBloomTheme {
                NowPlayingVisualizerStrip(
                    style = VisualizerStyle.BARS,
                    meter = AudioMeterSnapshot(leftLevel = 0.7f, rightLevel = 0.5f),
                    isPlaying = true,
                    accentColor = Color.Cyan,
                    secondaryColor = Color.Gray,
                    reduceMotion = false
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("np_visualizer_bars").assertIsDisplayed()

        // Test AMBIENT_PULSE separately with a fresh host isn't allowed in same rule; verify non-empty semantics via testTag on new composition? Wait: use state!
    }

    @Test
    fun interactiveWaveformAndMiniPlayerAndTransport_respectCustomizationStyles() {
        val seekDeltas = mutableListOf<Long>()
        val track = sampleTrack()
        val playback = PlaybackUiState(currentTrack = track, isPlaying = true, positionMs = 45_000L, durationMs = 180_000L)

        composeTestRule.setContent {
            SonicBloomTheme {
                androidx.compose.foundation.layout.Column {
                    InteractiveWaveformBar(
                        progress = 0.4f,
                        trackKey = track.id,
                        amplitudes = List(24) { 0.5f },
                        loopStartFraction = null,
                        loopEndFraction = null,
                        activeColor = Color.White,
                        inactiveColor = Color.Gray,
                        loopColor = Color.Yellow,
                        onScrubStartOrMove = {},
                        onScrubEnd = {},
                        seekBarStyle = SeekBarStyle.MIRROR_WAVE
                    )
                    MiniPlayerBar(
                        playbackState = playback,
                        onOpenNowPlaying = {},
                        onTogglePlayPause = {},
                        onSkipNext = {},
                        onToggleFavorite = {},
                        style = MiniPlayerStyle.GLASS_PILL,
                        showProgressBar = false,
                        showFavoriteAction = false
                    )
                    NowPlayingTransportControls(
                        track = track,
                        playbackState = playback,
                        duration = 180_000L,
                        displayedFraction = 0.25f,
                        displayedPositionMs = 45_000L,
                        waveform = WaveformData(trackId = track.id, amplitudes = List(24) { 0.4f }, isRealPcm = true),
                        animatedAccent = Color.Cyan,
                        onAccentColor = Color.Black,
                        secondaryColor = Color.Gray,
                        outlineColor = Color.DarkGray,
                        isCompactHeight = false,
                        isNarrowWidth = false,
                        isFullBleedStage = false,
                        bookmarkCount = 0,
                        reduceMotion = true,
                        onScrubStartOrMove = {},
                        onScrubEnd = {},
                        onAbLoopClick = {},
                        onClearAbLoop = {},
                        onToggleShuffle = {},
                        onSkipPrevious = {},
                        onSeekRelative = { seekDeltas.add(it) },
                        onTogglePlayPause = {},
                        onSkipNext = {},
                        onCycleRepeat = {},
                        onOpenSpeedDialog = {},
                        onOpenEqualizer = {},
                        onOpenSleepTimer = {},
                        onToggleFavorite = {},
                        onOpenBookmarks = {},
                        onOpenDriveMode = {},
                        onOpenQueue = {},
                        onStartOver = null,
                        onDismissResumePrompt = null,
                        seekBarStyle = SeekBarStyle.SMOOTH_PROGRESS,
                        seekBackSeconds = 15,
                        seekForwardSeconds = 30
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("mini_player_scrub_bar").assertDoesNotExist()
        composeTestRule.onNodeWithTag("mini_player_favorite").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Rewind 15 seconds").assertExists()
        composeTestRule.onNodeWithContentDescription("Forward 30 seconds").assertExists()
        composeTestRule.onNodeWithTag("now_playing_rewind_10").performClick()
        composeTestRule.onNodeWithTag("now_playing_forward_10").performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf(-15_000L, 30_000L), seekDeltas)
    }

    @Test
    fun nowPlayingVisualizerStrip_ambientPulseAndOffModes() {
        val styleState = androidx.compose.runtime.mutableStateOf(VisualizerStyle.AMBIENT_PULSE)
        composeTestRule.setContent {
            SonicBloomTheme {
                NowPlayingVisualizerStrip(
                    style = styleState.value,
                    meter = AudioMeterSnapshot(leftLevel = 0.6f, rightLevel = 0.6f),
                    isPlaying = true,
                    accentColor = Color.Cyan,
                    secondaryColor = Color.Gray,
                    reduceMotion = false
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("np_visualizer_ambient_pulse").assertIsDisplayed()

        composeTestRule.runOnUiThread { styleState.value = VisualizerStyle.OFF }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("np_visualizer_ambient_pulse").assertDoesNotExist()
        composeTestRule.onNodeWithTag("np_visualizer_bars").assertDoesNotExist()
        composeTestRule.onNodeWithTag("np_visualizer_off").assertDoesNotExist()
    }
}
