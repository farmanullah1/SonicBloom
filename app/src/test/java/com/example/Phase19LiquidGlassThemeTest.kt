package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.data.local.PlayerPreferences
import com.example.data.model.AudioTrack
import com.example.data.model.ListeningInsights
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePresetBundle
import com.example.playback.MiniPlayerState
import com.example.ui.components.ListeningInsightsCard
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.SonicBloomTopBar
import com.example.ui.screens.HeroStudioBanner
import com.example.ui.screens.QuickResumeCard
import com.example.ui.screens.SmartMixShowcaseBanner
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.theme.SunGoldLight
import com.example.ui.theme.SunYellowDark
import com.example.ui.theme.accentPreviewColor
import com.example.ui.theme.contrastOnAccent
import com.example.ui.viewmodel.LibraryUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class Phase19LiquidGlassThemeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleTrack = AudioTrack(
        id = "track-1",
        contentUri = "content://media/external/audio/media/1",
        title = "Sunlit Echoes",
        artist = "Sonic Studio",
        album = "Liquid Glass",
        albumId = 101L,
        durationMs = 210_000L,
        albumArtUri = null,
        folderName = "Studio",
        mimeType = "audio/flac",
        bitrateKbps = 1411,
        sizeBytes = 24_000_000L,
        dateAddedSec = 1_700_000_000L,
        resumePositionMs = 45_000L,
        relativeFolderPath = "/Music/Studio"
    )

    @Test
    fun defaultsUseYellowAmberAccentAndGlassPillMiniPlayer() {
        val prefs = PlayerPreferences()
        val uiState = LibraryUiState()
        val defaultBundle = ThemePresetBundle(name = "Fresh")
        val studioMinimal = ThemePresetBundle.builtInPresets.first { it.name == "Studio Minimal" }

        assertEquals(StudioAccentPreset.AMBER, prefs.studioAccentPreset)
        assertEquals(StudioAccentPreset.AMBER, uiState.studioAccentPreset)
        assertEquals(StudioAccentPreset.AMBER, defaultBundle.studioAccentPreset)
        assertEquals(StudioAccentPreset.AMBER, studioMinimal.studioAccentPreset)

        assertEquals(MiniPlayerStyle.GLASS_PILL, prefs.miniPlayerStyle)
        assertEquals(MiniPlayerStyle.GLASS_PILL, uiState.miniPlayerStyle)
        assertEquals(MiniPlayerStyle.GLASS_PILL, defaultBundle.miniPlayerStyle)
        assertEquals(MiniPlayerStyle.GLASS_PILL, studioMinimal.miniPlayerStyle)
        assertEquals(SunYellowDark, accentPreviewColor(StudioAccentPreset.AMBER))
    }

    @Test
    fun lightThemeUsesPureWhiteBackgroundAndReadableSunGoldPrimary() {
        var bg: Color = Color.Unspecified
        var primary: Color = Color.Unspecified
        var onPrimary: Color = Color.Unspecified

        composeRule.setContent {
            SonicBloomTheme(darkTheme = false) {
                bg = MaterialTheme.colorScheme.background
                primary = MaterialTheme.colorScheme.primary
                onPrimary = MaterialTheme.colorScheme.onPrimary
            }
        }

        assertEquals(Color.White, bg)
        assertEquals(SunGoldLight, primary)
        assertTrue(onPrimary.luminance() > 0.9f)
        assertTrue(contrastRatio(primary, bg) >= 4.2)
    }

    @Test
    fun darkThemeUsesDeepDarkBackgroundAndSunYellowPrimaryWithDarkInk() {
        var bg: Color = Color.Unspecified
        var primary: Color = Color.Unspecified
        var onPrimary: Color = Color.Unspecified

        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                bg = MaterialTheme.colorScheme.background
                primary = MaterialTheme.colorScheme.primary
                onPrimary = MaterialTheme.colorScheme.onPrimary
            }
        }

        assertTrue(bg.luminance() < 0.05f)
        assertEquals(SunYellowDark, primary)
        assertTrue(onPrimary.luminance() < 0.05f)
        assertTrue(contrastRatio(primary, bg) >= 10.0)
        assertTrue(contrastRatio(contrastOnAccent(primary), primary) >= 10.0)
    }

    @Test
    fun liquidGlassComponentsRenderInLightMode() {
        composeRule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                SonicBloomTheme(darkTheme = false) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        SonicBloomTopBar(
                            title = "SonicBloom",
                            subtitle = "12 tracks",
                            themeMode = ThemeMode.LIGHT,
                            onCycleTheme = {},
                            onOpenSettings = {},
                            onOpenGlobalSearch = {}
                        )
                        HeroStudioBanner(trackCount = 12, albumCount = 4, onShuffleAll = {})
                        QuickResumeCard(
                            track = sampleTrack,
                            savedPositionMs = 45_000L,
                            isPlaying = true,
                            onResume = {}
                        )
                        MiniPlayerBar(
                            miniPlayerState = MiniPlayerState(
                                currentTrack = sampleTrack,
                                isPlaying = true,
                                positionMs = 45_000L,
                                durationMs = 210_000L
                            ),
                            onOpenNowPlaying = {},
                            onTogglePlayPause = {},
                            onSkipNext = {},
                            onToggleFavorite = {},
                            style = MiniPlayerStyle.GLASS_PILL
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("top_bar_settings_button").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_shuffle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_quick_resume_card").assertIsDisplayed()
        composeRule.onNodeWithTag("mini_player_bar").assertIsDisplayed()
    }

    @Test
    fun insightsAndSmartMixGlassBannersRenderInDarkMode() {
        composeRule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                SonicBloomTheme(darkTheme = true) {
                    Column {
                        ListeningInsightsCard(
                            insights = ListeningInsights(
                                totalPlays = 42,
                                totalListeningMs = 5_400_000L,
                                currentStreakDays = 5,
                                dominantFormat = "FLAC"
                            ),
                            onOpenDetails = {}
                        )
                        SmartMixShowcaseBanner()
                    }
                }
            }
        }

        composeRule.onNodeWithTag("home_insights_card").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_mix_showcase_banner").assertIsDisplayed()
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val l1 = maxOf(a.luminance(), b.luminance()).toDouble()
        val l2 = minOf(a.luminance(), b.luminance()).toDouble()
        return (l1 + 0.05) / (l2 + 0.05)
    }
}
