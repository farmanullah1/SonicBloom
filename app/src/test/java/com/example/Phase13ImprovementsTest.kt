package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.model.AudioTrack
import com.example.data.model.NightScheduleConfig
import com.example.data.model.NightScheduleTarget
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePresetBundle
import com.example.data.model.defaultBottomNavTabs
import com.example.playback.AudioEffectManager
import com.example.playback.StereoBalanceAudioProcessor
import com.example.ui.components.BatchSidecarExportSheet
import com.example.ui.components.CollectionThemeOverrideDialog
import com.example.ui.components.SettingsCustomAccentHexCard
import com.example.ui.components.SettingsNavigationBarCard
import com.example.ui.components.SettingsNightScheduleCard
import com.example.ui.components.SettingsTypographyAndLyricsCard
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.NightScheduleEvaluator
import com.example.ui.util.OggTagWriter
import com.example.ui.util.SidecarBatchExportState
import com.example.ui.util.SidecarBatchPreviewItem
import com.example.ui.util.SidecarLrcWriter
import com.example.ui.util.SidecarMatchStatus
import com.example.ui.util.ThemeColorMath
import com.example.ui.util.ThemePresetCodec
import com.example.ui.util.resolveEffectiveThemeAppearance
import com.example.ui.viewmodel.LibraryUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class Phase13ImprovementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun themeColorMath_validatesSanitizesAndAdjustsContrast() {
        assertEquals("#4FD1C5", ThemeColorMath.sanitizeHexColorOrNull("4fd1c5"))
        assertEquals("#FF7A59", ThemeColorMath.sanitizeHexColorOrNull(" #ff7a59 "))
        assertNull(ThemeColorMath.sanitizeHexColorOrNull("#FFF"))
        assertNull(ThemeColorMath.sanitizeHexColorOrNull("not-a-color"))
        assertNull(ThemeColorMath.sanitizeHexColorOrNull(""))

        val parsed = ThemeColorMath.parseComposeColorOrNull("#4FD1C5")
        assertNotNull(parsed)
        assertEquals("#4FD1C5", ThemeColorMath.colorToHex(parsed!!))

        val darkBg = Color(0xFF0A0D12)
        val dimColor = Color(0xFF20242A)
        assertFalse(ThemeColorMath.isWcagAaPass(dimColor, darkBg))
        val adjusted = ThemeColorMath.autoAdjustForContrast(dimColor, darkBg, targetRatio = 4.5f)
        assertTrue(ThemeColorMath.contrastRatio(adjusted, darkBg) >= 4.5f)
    }

    @Test
    fun nightScheduleEvaluator_handlesDaytimeMidnightWrapAndEqualBounds() {
        val overnight = NightScheduleConfig(
            enabled = true,
            startHour = 22,
            startMinute = 0,
            endHour = 6,
            endMinute = 30
        )
        assertTrue(NightScheduleEvaluator.isWithinNightWindow(overnight, 23, 15))
        assertTrue(NightScheduleEvaluator.isWithinNightWindow(overnight, 2, 0))
        assertTrue(NightScheduleEvaluator.isWithinNightWindow(overnight, 6, 29))
        assertFalse(NightScheduleEvaluator.isWithinNightWindow(overnight, 6, 30))
        assertFalse(NightScheduleEvaluator.isWithinNightWindow(overnight, 14, 0))

        val daytime = overnight.copy(startHour = 9, startMinute = 0, endHour = 17, endMinute = 0)
        assertTrue(NightScheduleEvaluator.isWithinNightWindow(daytime, 12, 30))
        assertFalse(NightScheduleEvaluator.isWithinNightWindow(daytime, 8, 59))
        assertFalse(NightScheduleEvaluator.isWithinNightWindow(daytime, 17, 0))

        val equalBounds = overnight.copy(startHour = 22, startMinute = 0, endHour = 22, endMinute = 0)
        assertFalse(NightScheduleEvaluator.isWithinNightWindow(equalBounds, 22, 0))

        val disabled = overnight.copy(enabled = false)
        assertFalse(NightScheduleEvaluator.isWithinNightWindow(disabled, 23, 0))
    }

    @Test
    fun resolveEffectiveThemeAppearance_appliesCollectionAndNightPrecedence() {
        val base = ThemePresetBundle(name = "Global", studioAccentPreset = StudioAccentPreset.CORAL)
        val albumPreset = ThemePresetBundle(
            name = "Album Teal",
            studioAccentPreset = StudioAccentPreset.TEAL,
            customPrimaryHex = "#4FD1C5"
        )
        val nightPreset = ThemePresetBundle(
            name = "OLED Night",
            themeMode = ThemeMode.DARK,
            amoledBlackEnabled = true,
            customPrimaryHex = "#69A6FF"
        )

        val collectionOnly = resolveEffectiveThemeAppearance(
            basePreset = base,
            collectionOverridePreset = albumPreset,
            nightScheduleActive = false,
            nightTargetPreset = nightPreset,
            nightAmoledOnly = false
        )
        assertEquals("#4FD1C5", collectionOnly.customPrimaryHex)
        assertEquals("Album Teal", collectionOnly.activeOverridePresetName)

        val nightAmoled = resolveEffectiveThemeAppearance(
            basePreset = base,
            collectionOverridePreset = albumPreset,
            nightScheduleActive = true,
            nightTargetPreset = null,
            nightAmoledOnly = true
        )
        assertTrue(nightAmoled.amoledBlackEnabled)
        assertEquals(ThemeMode.DARK, nightAmoled.themeMode)
        assertEquals("#4FD1C5", nightAmoled.customPrimaryHex)

        val nightFullPreset = resolveEffectiveThemeAppearance(
            basePreset = base,
            collectionOverridePreset = albumPreset,
            nightScheduleActive = true,
            nightTargetPreset = nightPreset,
            nightAmoledOnly = false
        )
        assertEquals("#69A6FF", nightFullPreset.customPrimaryHex)
        assertEquals("OLED Night", nightFullPreset.activeOverridePresetName)
    }

    @Test
    fun themePresetCodec_supportsV1ImportAndV2CustomHexRoundTrip() {
        val v1Json = """
            {
              "version": 1,
              "name": "Legacy Studio",
              "themeMode": "DARK",
              "studioAccentPreset": "AMBER"
            }
        """.trimIndent()
        val importedV1 = ThemePresetCodec.decodeBundle(v1Json).getOrNull()
        assertNotNull(importedV1)
        assertEquals("Legacy Studio", importedV1!!.name)
        assertNull(importedV1.customPrimaryHex)

        val v2 = ThemePresetBundle(
            name = "Neon Custom",
            customPrimaryHex = "#69a6ff",
            customSecondaryHex = "bd93ff"
        )
        val encoded = ThemePresetCodec.encodeBundle(v2)
        val decoded = ThemePresetCodec.decodeBundle(encoded).getOrNull()
        assertNotNull(decoded)
        assertEquals("#69A6FF", decoded!!.customPrimaryHex)
        assertEquals("#BD93FF", decoded.customSecondaryHex)
        assertEquals(ThemePresetBundle.CURRENT_VERSION, decoded.version)
    }

    @Test
    fun oggTagWriter_computesOpusR128Q78WithClamping() {
        // 0 dB ReplayGain -> -5.0 dB R128 offset * 256 = -1280
        assertEquals(-1280, OggTagWriter.replayGainDbToOpusR128Q78(0.0f))
        // +5 dB ReplayGain -> 0 Q7.8
        assertEquals(0, OggTagWriter.replayGainDbToOpusR128Q78(5.0f))
        // -3 dB ReplayGain -> (-3 - 5) * 256 = -2048
        assertEquals(-2048, OggTagWriter.replayGainDbToOpusR128Q78(-3.0f))
        // Clamped extremes
        assertEquals(-32768, OggTagWriter.replayGainDbToOpusR128Q78(-200.0f))
        assertEquals(32767, OggTagWriter.replayGainDbToOpusR128Q78(200.0f))
    }

    @Test
    fun sidecarLrcWriter_enforcesBoundarySafeTreeMatchingAndHierarchicalCheck() {
        assertTrue(SidecarLrcWriter.isDocIdUnderTree("primary:Music", "primary:Music"))
        assertTrue(SidecarLrcWriter.isDocIdUnderTree("primary:Music", "primary:Music/Rock"))
        assertTrue(SidecarLrcWriter.isDocIdUnderTree("primary:Music/", "primary:Music/Rock"))
        assertFalse(SidecarLrcWriter.isDocIdUnderTree("primary:Music", "primary:Music2"))
        assertFalse(SidecarLrcWriter.isDocIdUnderTree("primary:Music", "primary:Music2/Track.mp3"))
        assertFalse(SidecarLrcWriter.isDocIdUnderTree("", "primary:Music"))

        assertTrue(SidecarLrcWriter.isHierarchicalDocId("primary:Music/song.flac"))
        assertTrue(SidecarLrcWriter.isHierarchicalDocId("1234-ABCD:Audio"))
        assertFalse(SidecarLrcWriter.isHierarchicalDocId("msf_10492"))
        assertFalse(SidecarLrcWriter.isHierarchicalDocId(null))
    }

    @Test
    fun audioEffectManager_routesVirtualizerStrengthToSoftwareDspProcessor() {
        val processor = StereoBalanceAudioProcessor()
        val manager = AudioEffectManager(stereoProcessor = processor)

        manager.attachToAudioSession(0)
        manager.setVirtualizerStrength(1000)
        assertEquals(1000, processor.getSpatialWidenerStrength())
        assertEquals(1000, manager.state.value.virtualizerStrength)
        manager.setVirtualizerStrength(0)
        assertEquals(0, processor.getSpatialWidenerStrength())
    }

    @Test
    fun settingsCustomAccentHexCard_validatesAndAppliesHexColors() {
        var appliedPrimary: String? = "unset"
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true, amoledBlack = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    SettingsCustomAccentHexCard(
                        libraryState = LibraryUiState(),
                        onCustomAccentColorsChange = { p, _ -> appliedPrimary = p }
                    )
                }
            }
        }
        composeRule.onNodeWithTag("settings_custom_hex_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_custom_primary_hex_input").performScrollTo().performTextInput("ZZZZZZ")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Enter 6 hex digits, e.g. #4FD1C5").assertIsDisplayed()

        composeRule.onNodeWithTag("settings_hex_swatch_4FD1C5").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_custom_hex_apply_button")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()
        assertEquals("#4FD1C5", appliedPrimary)
    }

    @Test
    fun settingsNightScheduleCard_togglesAndStepsClock() {
        var lastConfig: NightScheduleConfig? = null
        val initial = NightScheduleConfig(enabled = false, startHour = 22, startMinute = 0, endHour = 6, endMinute = 30)
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                SettingsNightScheduleCard(
                    libraryState = LibraryUiState(nightSchedule = initial),
                    onNightScheduleChange = { lastConfig = it }
                )
            }
        }
        composeRule.onNodeWithTag("settings_night_schedule_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_night_schedule_switch").performClick()
        composeRule.waitForIdle()
        assertEquals(true, lastConfig?.enabled)
        assertEquals(NightScheduleTarget.AMOLED_ONLY, lastConfig?.target)
    }

    @Test
    fun settingsTypographyAndNavCards_exposeLivePreviewAndDragHandles() {
        val tabs = defaultBottomNavTabs()
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    SettingsTypographyAndLyricsCard(
                        libraryState = LibraryUiState(),
                        onFontPresetChange = {},
                        onUiTextScaleChange = {},
                        onLyricsFontScaleChange = {},
                        onLyricsAlignmentChange = {},
                        onLyricsLineSpacingChange = {},
                        onLyricsFadeInactiveChange = {}
                    )
                    SettingsNavigationBarCard(
                        libraryState = LibraryUiState(bottomNavTabsConfig = tabs),
                        onNavLabelModeChange = {},
                        onNavTabsConfigChange = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("settings_typography_card").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_nav_bar_card").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_lyrics_live_preview").performScrollTo().assertIsDisplayed()
        tabs.forEach { tab ->
            composeRule.onNodeWithTag("settings_nav_drag_${tab.key}").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun batchSidecarExportSheet_andCollectionOverrideDialog_renderDiagnostics() {
        val sampleTrack = AudioTrack(
            id = "t1",
            contentUri = "content://media/external/audio/media/1",
            title = "Midnight Echo",
            artist = "Nova",
            album = "Afterglow",
            albumId = 1L,
            durationMs = 210_000L,
            albumArtUri = null,
            folderName = "Music",
            mimeType = "audio/flac",
            bitrateKbps = 900,
            sizeBytes = 25_000_000L,
            dateAddedSec = 1_700_000_000L
        )
        val batchState = SidecarBatchExportState(
            isPreviewing = true,
            previewItems = listOf(
                SidecarBatchPreviewItem(
                    track = sampleTrack,
                    rawLrc = "[00:01.00]Hello",
                    targetFileName = "Midnight Echo.lrc",
                    status = SidecarMatchStatus.MATCHED_OPAQUE,
                    reason = "Matched nested folder (opaque ID)"
                )
            )
        )
        var selectedOverride: String? = "initial"
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                BatchSidecarExportSheet(
                    state = batchState,
                    onStartExport = {},
                    onCancelExport = {},
                    onDismiss = {}
                )
                CollectionThemeOverrideDialog(
                    collectionTitle = "Afterglow",
                    currentPresetName = null,
                    availablePresets = ThemePresetBundle.builtInPresets.take(2),
                    onSelectPreset = { selectedOverride = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("batch_sidecar_export_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("collection_theme_global").assertIsDisplayed()
        composeRule.onNodeWithTag("collection_theme_global").performClick()
        composeRule.waitForIdle()
        assertNull(selectedOverride)
    }
}
