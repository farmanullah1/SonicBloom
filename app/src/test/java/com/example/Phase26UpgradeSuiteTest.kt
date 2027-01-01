package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.example.data.model.BottomBarStyle
import com.example.data.model.BottomNavTabKey
import com.example.data.model.DynamicHarmonyMode
import com.example.data.model.FastScrollerStyle
import com.example.data.model.FullPaletteOverrides
import com.example.data.model.GradientStyleConfig
import com.example.data.model.HomeHeaderStyle
import com.example.data.model.IconTintMode
import com.example.data.model.LibraryViewMode
import com.example.data.model.LyricsBackdropMode
import com.example.data.model.LyricsHighlightStyle
import com.example.data.model.MarqueeSpeed
import com.example.data.model.MiniPlayerArtworkShape
import com.example.data.model.MiniPlayerButtonKey
import com.example.data.model.MiniPlayerDockPosition
import com.example.data.model.NavIconStyle
import com.example.data.model.NavIndicatorStyle
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioTrack
import com.example.data.model.ArtworkStageMode
import com.example.data.model.NpBackdropMode
import com.example.data.model.NpGestureShortcut
import com.example.data.model.NpTitleAlignment
import com.example.data.model.Phase26StudioConfig
import com.example.data.model.PlaylistCardSize
import com.example.data.model.PlaylistCoverStyle
import com.example.data.model.QueueDensity
import com.example.data.model.SeekThumbStyle
import com.example.data.model.SettingsCategory
import com.example.data.model.TimeDisplayMode
import com.example.ui.screens.NpDoubleTapZone
import com.example.ui.screens.NowPlayingStageContent
import com.example.ui.screens.resolveDoubleTapZone
import com.example.ui.screens.resolveNpDoubleTapShortcut
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.performTouchInput
import com.example.ui.theme.LocalStudioExt
import com.example.data.model.sanitizeArtworkCornerDp
import com.example.data.model.sanitizeArtworkScale
import com.example.data.model.sanitizeBorderThicknessDp
import com.example.data.model.sanitizeGradientAngle
import com.example.data.model.sanitizeHomeGridColumns
import com.example.data.model.sanitizeMiniPlayerButtons
import com.example.data.model.sanitizeSeekThicknessDp
import com.example.data.model.sanitizeTabBarHeightDp
import com.example.data.model.sanitizeTabLabel
import com.example.ui.components.SettingsSearchAndCategoryBar
import com.example.ui.components.StudioGradientBuilderSection
import com.example.ui.components.StudioPaletteAndGradientCard
import com.example.ui.components.StudioScreenLayoutsCard
import com.example.ui.components.StudioTabsAndMiniPlayerCard
import com.example.ui.components.matchesSettingsFilter
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.LibraryBackupCodec
import com.example.ui.util.PaletteHarmonyEngine
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.Phase26Action
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class Phase26UpgradeSuiteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun phase26Sanitizers_clampBoundsAndLockPlayPause() {
        assertEquals(0f, sanitizeBorderThicknessDp(-2f), 0.001f)
        assertEquals(2.5f, sanitizeBorderThicknessDp(9f), 0.001f)
        assertEquals(45f, sanitizeGradientAngle(405f), 0.001f)
        assertEquals(315f, sanitizeGradientAngle(-45f), 0.001f)
        assertEquals(56f, sanitizeTabBarHeightDp(20f), 0.001f)
        assertEquals(88f, sanitizeTabBarHeightDp(140f), 0.001f)
        assertEquals("Home Mix", sanitizeTabLabel("   Home   Mix  "))
        assertEquals(12, sanitizeTabLabel("SuperLongCustomTabTitle").length)
        assertEquals(1, sanitizeHomeGridColumns(0))
        assertEquals(3, sanitizeHomeGridColumns(7))
        assertEquals(2f, sanitizeSeekThicknessDp(0f), 0.001f)
        assertEquals(10f, sanitizeSeekThicknessDp(22f), 0.001f)
        assertEquals(0.70f, sanitizeArtworkScale(0.2f), 0.001f)
        assertEquals(1.05f, sanitizeArtworkScale(1.8f), 0.001f)
        assertEquals(0f, sanitizeArtworkCornerDp(-5f), 0.001f)
        assertEquals(40f, sanitizeArtworkCornerDp(80f), 0.001f)

        val buttons = sanitizeMiniPlayerButtons(setOf("NEXT", "UNKNOWN_BTN"))
        assertTrue(MiniPlayerButtonKey.PLAY_PAUSE.name in buttons)
        assertTrue(MiniPlayerButtonKey.NEXT.name in buttons)
        assertFalse("UNKNOWN_BTN" in buttons)
    }

    @Test
    fun paletteHarmonyEngine_computesHarmonyAndFixesLowContrast() {
        val basePrimary = Color(0xFFD9A621)
        val artAccent = Color(0xFF2E6AF0)

        val off = PaletteHarmonyEngine.harmonizeDynamicAccent(
            basePrimary = basePrimary,
            artAccent = artAccent,
            harmonyMode = DynamicHarmonyMode.OFF,
            strength = 1f,
            isDark = true
        )
        assertEquals(basePrimary, off)

        val comp = PaletteHarmonyEngine.harmonizeDynamicAccent(
            basePrimary = basePrimary,
            artAccent = artAccent,
            harmonyMode = DynamicHarmonyMode.COMPLEMENTARY,
            strength = 1f,
            isDark = true
        )
        assertNotEquals(basePrimary, comp)

        val mono = PaletteHarmonyEngine.harmonizeDynamicAccent(
            basePrimary = basePrimary,
            artAccent = artAccent,
            harmonyMode = DynamicHarmonyMode.MONOCHROME,
            strength = 1f,
            isDark = true
        )
        assertNotEquals(artAccent, mono)

        // Deliberately unreadable dark text on dark background
        val badOverrides = FullPaletteOverrides(
            backgroundHex = "#101012",
            textHex = "#1B1B1F",
            primaryHex = "#1D1D22"
        )
        val fixed = PaletteHarmonyEngine.autoFixContrast(
            overrides = badOverrides,
            fallbackBg = Color(0xFF101012),
            fallbackText = Color(0xFFF3F3F5),
            fallbackPrimary = Color(0xFFD9A621)
        )
        val ratio = PaletteHarmonyEngine.paletteContrastRatio(
            overrides = fixed,
            fallbackBg = Color(0xFF101012),
            fallbackText = Color(0xFFF3F3F5)
        )
        assertTrue("Expected fixed contrast >= 4.5, got $ratio", ratio >= 4.5f)
    }

    @Test
    fun backupCodecV9_roundTripsPhase26AndReadsLegacyV1ToV8() {
        val ext = Phase26StudioConfig(
            fullPaletteOverrides = FullPaletteOverrides(
                backgroundHex = "#0B0C10",
                primaryHex = "#FF8C42",
                textHex = "#F7F7FA"
            ),
            gradientStyle = GradientStyleConfig(
                enabled = true,
                stop1Hex = "#1B1608",
                stop2Hex = "#0E0E12",
                stop3Hex = "#2A1F0A",
                useThreeStops = true,
                angleDegrees = 225f,
                softness = 0.8f
            ),
            dynamicHarmonyMode = DynamicHarmonyMode.TRIADIC,
            dynamicPaletteStrength = 0.75f,
            borderThicknessDp = 1.5f,
            dividerOpacity = 0.30f,
            iconTintMode = IconTintMode.ACCENT,
            bottomBarStyle = BottomBarStyle.DOCKED_BAR,
            customTabLabels = mapOf(BottomNavTabKey.HOME.name to "Studio"),
            navIconStyle = NavIconStyle.OUTLINED,
            navIndicatorStyle = NavIndicatorStyle.UNDERLINE,
            tabBarHeightDp = 72f,
            tabBarCornerScale = 0.8f,
            miniPlayerDockPosition = MiniPlayerDockPosition.FLOATING_EDGE,
            miniPlayerArtworkShape = MiniPlayerArtworkShape.VINYL_DISC,
            miniPlayerOpacity = 0.9f,
            miniPlayerButtons = setOf(
                MiniPlayerButtonKey.PREV.name,
                MiniPlayerButtonKey.PLAY_PAUSE.name,
                MiniPlayerButtonKey.QUEUE.name
            ),
            homeHeaderStyle = HomeHeaderStyle.COMPACT,
            homeGridColumns = 3,
            tracksViewMode = LibraryViewMode.GRID_2,
            browseViewMode = LibraryViewMode.GRID_3,
            fastScrollerStyle = FastScrollerStyle.BAR,
            showScreenHeaderBanner = false,
            stickyFilterBarEnabled = false,
            playlistCoverStyle = PlaylistCoverStyle.SINGLE,
            playlistCardSize = PlaylistCardSize.LARGE,
            playlistShowStats = false,
            queueShowArtwork = false,
            queueShowRemainingTotal = false,
            queueDensity = QueueDensity.AIRY,
            queueSwipeToRemoveEnabled = false,
            lyricsBackdropMode = LyricsBackdropMode.AURA,
            lyricsActiveGlowEnabled = false,
            lyricsAutoHideControls = true,
            lyricsHighlightStyle = LyricsHighlightStyle.UNDERLINE,
            npTitleAlignment = NpTitleAlignment.CENTER,
            npMarqueeSpeed = MarqueeSpeed.FAST,
            seekThumbStyle = SeekThumbStyle.DIAMOND,
            seekTrackThicknessDp = 6f,
            timeDisplayMode = TimeDisplayMode.REMAINING,
            npShowVolumeSlider = true,
            npArtworkScale = 0.92f,
            npArtworkCornerDp = 16f,
            npBackdropMode = NpBackdropMode.MESH,
            npDoubleTapLeftAction = NpGestureShortcut.SKIP_PREVIOUS,
            npDoubleTapCenterAction = NpGestureShortcut.OPEN_LYRICS,
            npDoubleTapRightAction = NpGestureShortcut.SKIP_NEXT,
            npSwipeLeftAction = NpGestureShortcut.TOGGLE_FAVORITE,
            npSwipeRightAction = NpGestureShortcut.PLAY_PAUSE
        )
        val snapshot = LibraryBackupCodec.buildSnapshot(
            favorites = emptyList(),
            playlists = emptyList(),
            playHistory = emptyList(),
            bookmarks = emptyList(),
            overrides = emptyList(),
            lyrics = emptyList(),
            eqPresets = emptyList(),
            phase26Customizations = ext
        )
        assertEquals(9, snapshot.schemaVersion)
        val decoded = LibraryBackupCodec.decode(LibraryBackupCodec.encode(snapshot)).getOrThrow()
        assertEquals(9, decoded.schemaVersion)
        assertEquals(ext, decoded.phase26Customizations)
        assertTrue(LibraryBackupCodec.buildPreviewSummary(decoded).hasPhase26Customizations)

        for (legacyVersion in 1..8) {
            val legacyJson = """{"schemaVersion":$legacyVersion,"favoriteTrackIds":["t1"]}"""
            val parsed = LibraryBackupCodec.decode(legacyJson).getOrThrow()
            assertEquals(legacyVersion, parsed.schemaVersion)
            assertFalse(LibraryBackupCodec.buildPreviewSummary(parsed).hasPhase26Customizations)
        }
    }

    @Test
    fun settingsFilter_matchesQueriesAndCategories() {
        assertTrue(matchesSettingsFilter("", SettingsCategory.ALL, setOf(SettingsCategory.COLORS), "palette"))
        assertTrue(matchesSettingsFilter("grad", SettingsCategory.COLORS, setOf(SettingsCategory.COLORS), "palette gradient builder"))
        assertFalse(matchesSettingsFilter("", SettingsCategory.TABS, setOf(SettingsCategory.COLORS), "palette"))
        assertFalse(matchesSettingsFilter("vinyl", SettingsCategory.ALL, setOf(SettingsCategory.BACKUP), "export json"))
    }

    @Test
    fun settingsSearchAndStudioCards_dispatchPhase26Actions() {
        val actions = mutableListOf<Phase26Action>()
        var query = ""
        var selectedCategory = SettingsCategory.ALL
        val state = LibraryUiState()

        composeTestRule.setContent {
            SonicBloomTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    SettingsSearchAndCategoryBar(
                        query = query,
                        onQueryChange = { query = it },
                        selectedCategory = selectedCategory,
                        onSelectCategory = { selectedCategory = it }
                    )
                    StudioPaletteAndGradientCard(
                        libraryState = state,
                        onAction = { actions.add(it) },
                        initiallyExpanded = true
                    )
                    StudioTabsAndMiniPlayerCard(
                        libraryState = state,
                        onAction = { actions.add(it) },
                        initiallyExpanded = true
                    )
                    StudioScreenLayoutsCard(
                        libraryState = state,
                        onAction = { actions.add(it) },
                        initiallyExpanded = true
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("settings_search_input").performTextInput("gradient")
        assertEquals("gradient", query)

        composeTestRule.onNodeWithTag("settings_cat_tabs")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(SettingsCategory.TABS, selectedCategory)

        composeTestRule.onNodeWithTag("harmony_chip_triadic")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(
            "Expected SetDynamicHarmonyMode(TRIADIC), got $actions",
            actions.any { it == Phase26Action.SetDynamicHarmonyMode(DynamicHarmonyMode.TRIADIC) }
        )

        composeTestRule.onNodeWithTag("bottom_bar_style_chip_docked_bar")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(actions.any { it == Phase26Action.SetBottomBarStyle(BottomBarStyle.DOCKED_BAR) })

        composeTestRule.onNodeWithTag("home_header_chip_compact")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(actions.any { it == Phase26Action.SetHomeHeaderStyle(HomeHeaderStyle.COMPACT) })

        composeTestRule.onNodeWithTag("time_mode_chip_remaining")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(actions.any { it == Phase26Action.SetTimeDisplayMode(TimeDisplayMode.REMAINING) })

        composeTestRule.onNodeWithTag("reset_palette_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun gradientBuilderSection_editsIndividualStopColors() {
        var updated = GradientStyleConfig(enabled = true, useThreeStops = true)

        composeTestRule.setContent {
            SonicBloomTheme {
                StudioGradientBuilderSection(
                    gradient = updated,
                    borderThicknessDp = 1f,
                    swatches = listOf("#FFD60A", "#2EC4B6", "#FF5978"),
                    onUpdateGradient = { updated = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("gradient_stop_chip_2").performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.onNodeWithTag("gradient_swatch_2ec4b6").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("#2EC4B6", updated.stop2Hex)

        composeTestRule.onNodeWithTag("gradient_stop_chip_3").performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.onNodeWithTag("gradient_swatch_ff5978").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("#FF5978", updated.stop3Hex)
    }

    @Test
    fun npGestureShortcuts_zoneResolutionAndLegacyDefaults() {
        assertEquals(NpGestureShortcut.OFF, NpGestureShortcut.fromStored("UNKNOWN_ACTION"))
        assertEquals(NpGestureShortcut.OPEN_LYRICS, NpGestureShortcut.fromStored("open_lyrics"))

        assertEquals(NpDoubleTapZone.LEFT, resolveDoubleTapZone(10f, 300f))
        assertEquals(NpDoubleTapZone.CENTER, resolveDoubleTapZone(150f, 300f))
        assertEquals(NpDoubleTapZone.RIGHT, resolveDoubleTapZone(250f, 300f))
        assertEquals(NpDoubleTapZone.CENTER, resolveDoubleTapZone(50f, 0f))

        // When doubleTapSeekEnabled is false, seek shortcuts disable while like/lyrics remain active
        assertEquals(
            NpGestureShortcut.OFF,
            resolveNpDoubleTapShortcut(
                zone = NpDoubleTapZone.LEFT,
                leftShortcut = NpGestureShortcut.SEEK_BACK,
                centerShortcut = NpGestureShortcut.TOGGLE_FAVORITE,
                rightShortcut = NpGestureShortcut.SEEK_FORWARD,
                doubleTapSeekEnabled = false
            )
        )
        assertEquals(
            NpGestureShortcut.TOGGLE_FAVORITE,
            resolveNpDoubleTapShortcut(
                zone = NpDoubleTapZone.CENTER,
                leftShortcut = NpGestureShortcut.SEEK_BACK,
                centerShortcut = NpGestureShortcut.TOGGLE_FAVORITE,
                rightShortcut = NpGestureShortcut.SEEK_FORWARD,
                doubleTapSeekEnabled = false
            )
        )

        // Legacy v9 JSON without the new gesture fields still decodes cleanly to defaults
        val legacyV9 = """{"schemaVersion":9,"phase26Customizations":{"npTitleAlignment":"CENTER"}}"""
        val decoded = LibraryBackupCodec.decode(legacyV9).getOrThrow()
        assertEquals(NpGestureShortcut.SEEK_BACK, decoded.phase26Customizations!!.npDoubleTapLeftAction)
        assertEquals(NpGestureShortcut.TOGGLE_FAVORITE, decoded.phase26Customizations!!.npDoubleTapCenterAction)
        assertEquals(NpGestureShortcut.SEEK_FORWARD, decoded.phase26Customizations!!.npDoubleTapRightAction)
        assertEquals(NpGestureShortcut.SKIP_NEXT, decoded.phase26Customizations!!.npSwipeLeftAction)
        assertEquals(NpGestureShortcut.SKIP_PREVIOUS, decoded.phase26Customizations!!.npSwipeRightAction)
    }

    @Test
    fun screenLayoutsCard_dispatchesGestureShortcutActions() {
        val actions = mutableListOf<Phase26Action>()
        val state = LibraryUiState()

        composeTestRule.setContent {
            SonicBloomTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    StudioScreenLayoutsCard(
                        libraryState = state,
                        onAction = { actions.add(it) },
                        initiallyExpanded = true
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("np_dt_center_chip_open_lyrics")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(
            "Expected SetNpDoubleTapCenterAction(OPEN_LYRICS), got $actions",
            actions.any { it == Phase26Action.SetNpDoubleTapCenterAction(NpGestureShortcut.OPEN_LYRICS) }
        )

        composeTestRule.onNodeWithTag("np_swipe_left_chip_toggle_favorite")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(
            "Expected SetNpSwipeLeftAction(TOGGLE_FAVORITE), got $actions",
            actions.any { it == Phase26Action.SetNpSwipeLeftAction(NpGestureShortcut.TOGGLE_FAVORITE) }
        )
    }

    @Test
    fun nowPlayingStage_doubleTapCenterTriggersConfiguredShortcutAndFeedback() {
        var likedCount = 0
        var lyricsToggledCount = 0
        val sampleTrack = AudioTrack(
            id = "42",
            contentUri = "content://media/external/audio/media/42",
            title = "Midnight Bloom",
            artist = "Sonic Artist",
            album = "Echoes",
            albumId = 10L,
            durationMs = 180_000L,
            albumArtUri = null,
            folderName = "Music",
            mimeType = "audio/mpeg",
            bitrateKbps = 320,
            sizeBytes = 1024L,
            dateAddedSec = 0L,
            isFavorite = false
        )
        val customExt = Phase26StudioConfig(
            npDoubleTapCenterAction = NpGestureShortcut.TOGGLE_FAVORITE,
            npDoubleTapRightAction = NpGestureShortcut.OPEN_LYRICS,
            npSwipeLeftAction = NpGestureShortcut.TOGGLE_FAVORITE
        )

        composeTestRule.setContent {
            SonicBloomTheme {
                CompositionLocalProvider(LocalStudioExt provides customExt) {
                    NowPlayingStageContent(
                        track = sampleTrack,
                        isPlaying = true,
                        artworkStageMode = ArtworkStageMode.COVER,
                        liveAudioMeter = AudioMeterSnapshot(),
                        pulsePhase = 0f,
                        animatedAccent = Color(0xFFD9A621),
                        secondaryColor = Color(0xFF42A5F5),
                        isFullBleedStage = false,
                        isTwoPaneMode = false,
                        isCompactStage = false,
                        showLyrics = false,
                        reduceMotion = true,
                        trackLyrics = null,
                        displayedPositionMs = 12_000L,
                        onToggleFullBleed = {},
                        onSkipNext = {},
                        onSkipPrevious = {},
                        onClose = {},
                        onHeaderDragUpdate = {},
                        onHeaderDragReset = {},
                        onSeekTo = {},
                        onImportLyricsFile = {},
                        onClearLyrics = {},
                        onNudgeLyricsOffset = {},
                        onResetLyricsOffset = {},
                        onOpenLyricsStudio = null,
                        onToggleLyrics = { lyricsToggledCount++ },
                        onToggleFavorite = { likedCount++ }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("np_artwork_stage").performTouchInput {
            doubleClick(position = center)
        }
        composeTestRule.waitForIdle()
        assertEquals(1, likedCount)
        composeTestRule.onNodeWithTag("np_gesture_feedback_badge").assertIsDisplayed()

        composeTestRule.onNodeWithTag("np_artwork_stage").performTouchInput {
            doubleClick(position = Offset(width * 0.85f, height * 0.5f))
        }
        composeTestRule.waitForIdle()
        assertEquals(1, lyricsToggledCount)

        composeTestRule.onNodeWithTag("np_artwork_stage").performTouchInput {
            down(Offset(width * 0.85f, height * 0.5f))
            moveTo(Offset(width * 0.10f, height * 0.5f))
            up()
        }
        composeTestRule.waitForIdle()
        assertEquals(2, likedCount)
    }
}
