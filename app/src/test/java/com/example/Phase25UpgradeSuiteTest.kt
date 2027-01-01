package com.example

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.model.AnimationSpeedPreset
import com.example.data.model.AppFontPreset
import com.example.data.model.ArtworkBorderStyle
import com.example.data.model.ArtworkShadowDepth
import com.example.data.model.ArtworkTapAction
import com.example.data.model.BackgroundStyle
import com.example.data.model.BottomNavTabKey
import com.example.data.model.FontWeightBias
import com.example.data.model.HapticStrength
import com.example.data.model.NowPlayingLayoutPreset
import com.example.data.model.NpActionKey
import com.example.data.model.NpBadgeKey
import com.example.data.model.Phase25BackupCustomizations
import com.example.data.model.PlayIconStyle
import com.example.data.model.StudioProfileBundle
import com.example.data.model.TrackRowBadgeKey
import com.example.data.model.TrackRowLayoutStyle
import com.example.data.model.TrackRowSwipeAction
import com.example.data.model.TransportButtonShape
import com.example.data.model.VinylLabelStyle
import com.example.data.model.VinylSpinSpeed
import com.example.data.model.builtInStudioProfiles
import com.example.data.model.defaultGreetingForHour
import com.example.data.model.sanitizeAmbientSoftness
import com.example.data.model.sanitizeCornerScale
import com.example.data.model.sanitizeCustomGreeting
import com.example.data.model.sanitizeEnumKeySet
import com.example.data.model.sanitizeGlassIntensity
import com.example.data.model.sanitizeLetterSpacingSp
import com.example.ui.components.StudioFeelMotionCard
import com.example.ui.components.StudioLivePreviewCard
import com.example.ui.components.StudioNowPlayingCustomizationCard
import com.example.ui.components.StudioProfileSwitcherCard
import com.example.ui.components.StudioRowsGesturesStartupCard
import com.example.ui.components.StudioSurfaceGlassCard
import com.example.ui.components.StudioVinylArtworkCard
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.theme.buildSonicBloomShapes
import com.example.ui.theme.buildSonicBloomTypography
import com.example.ui.theme.scaledDurationMs
import com.example.ui.util.LibraryBackupCodec
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.Phase25Action
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class Phase25UpgradeSuiteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun sanitizersClampOutOfBoundsAndNaN() {
        assertEquals(0.35f, sanitizeGlassIntensity(0.01f), 0.001f)
        assertEquals(1.0f, sanitizeGlassIntensity(2.5f), 0.001f)
        assertEquals(0.78f, sanitizeGlassIntensity(Float.NaN), 0.001f)

        assertEquals(0.4f, sanitizeCornerScale(-2f), 0.001f)
        assertEquals(1.4f, sanitizeCornerScale(5f), 0.001f)
        assertEquals(1.0f, sanitizeCornerScale(Float.POSITIVE_INFINITY), 0.001f)

        assertEquals(0f, sanitizeAmbientSoftness(-0.5f), 0.001f)
        assertEquals(1f, sanitizeAmbientSoftness(1.8f), 0.001f)

        assertEquals(-0.5f, sanitizeLetterSpacingSp(-5f), 0.001f)
        assertEquals(1.5f, sanitizeLetterSpacingSp(9f), 0.001f)

        assertEquals("Good vibes", sanitizeCustomGreeting("   Good   vibes   "))
        assertEquals(32, sanitizeCustomGreeting("A".repeat(80)).length)

        val cleaned = sanitizeEnumKeySet(
            raw = setOf("FORMAT", "UNKNOWN_KEY"),
            allowed = setOf("FORMAT", "LOSSLESS"),
            fallback = setOf("LOSSLESS")
        )
        assertEquals(setOf("FORMAT"), cleaned)
    }

    @Test
    fun defaultGreetingAndVinylSpeedAndProfilesAreValid() {
        assertEquals("Good morning", defaultGreetingForHour(8))
        assertEquals("Good afternoon", defaultGreetingForHour(14))
        assertEquals("Good evening", defaultGreetingForHour(19))
        assertEquals("Late night studio", defaultGreetingForHour(2))

        assertTrue(VinylSpinSpeed.SLOW_16.rotationDurationMs > VinylSpinSpeed.RPM_33.rotationDurationMs)
        assertTrue(VinylSpinSpeed.RPM_33.rotationDurationMs > VinylSpinSpeed.RPM_45.rotationDurationMs)
        assertTrue(VinylSpinSpeed.RPM_45.rotationDurationMs > VinylSpinSpeed.RPM_78.rotationDurationMs)

        val builtIns = builtInStudioProfiles()
        assertEquals(5, builtIns.size)
        assertTrue(builtIns.all { it.isBuiltIn })
        assertEquals(5, builtIns.map { it.name }.toSet().size)

        val dirty = StudioProfileBundle(
            name = "   My Custom Studio   ",
            glassIntensity = 4f,
            cornerScale = 0.05f,
            letterSpacingSp = 99f
        ).sanitized()
        assertEquals("My Custom Studio", dirty.name)
        assertEquals(1.0f, dirty.glassIntensity, 0.001f)
        assertEquals(0.4f, dirty.cornerScale, 0.001f)
        assertEquals(1.5f, dirty.letterSpacingSp, 0.001f)
    }

    @Test
    fun typographyWeightBiasAndShapeCornerScaleApply() {
        val lightType = buildSonicBloomTypography(
            preset = AppFontPreset.MODERN_CLEAN,
            scale = 1.0f,
            weightBias = FontWeightBias.LIGHT,
            letterSpacingSp = -0.2f
        )
        val boldType = buildSonicBloomTypography(
            preset = AppFontPreset.MODERN_CLEAN,
            scale = 1.0f,
            weightBias = FontWeightBias.BOLD,
            letterSpacingSp = 0.8f
        )
        assertTrue((boldType.bodyMedium.fontWeight?.weight ?: 0) > (lightType.bodyMedium.fontWeight?.weight ?: 0))
        assertTrue(boldType.bodyMedium.letterSpacing.value > lightType.bodyMedium.letterSpacing.value)

        val sharp = buildSonicBloomShapes(0.4f)
        val pill = buildSonicBloomShapes(1.4f)
        val sharpRadius = (sharp.medium as CornerBasedShape).topStart
        val pillRadius = (pill.medium as CornerBasedShape).topStart
        assertTrue(sharpRadius != pillRadius)
        assertEquals(CornerSize(8.dp), sharpRadius)
        assertEquals(CornerSize(28.dp), pillRadius)
    }

    @Test
    fun scaledDurationHonorsSpeedAndReduceMotion() {
        assertEquals(0, scaledDurationMs(300, AnimationSpeedPreset.INSTANT, false))
        assertEquals(0, scaledDurationMs(300, AnimationSpeedPreset.NORMAL, true))
        assertEquals(180, scaledDurationMs(300, AnimationSpeedPreset.FAST, false))
        assertEquals(300, scaledDurationMs(300, AnimationSpeedPreset.NORMAL, false))
        assertEquals(420, scaledDurationMs(300, AnimationSpeedPreset.RELAXED, false))
    }

    @Test
    fun backupCodecV8RoundTripsPhase25AndReadsLegacyV1ToV7() {
        val customProfile = StudioProfileBundle(name = "Late Night Vinyl", vinylSpinSpeed = VinylSpinSpeed.SLOW_16)
        val payload = Phase25BackupCustomizations(
            glassIntensity = 0.62f,
            cornerScale = 1.25f,
            backgroundStyle = BackgroundStyle.MESH.name,
            ambientSoftness = 0.72f,
            fontWeightBias = FontWeightBias.BOLD.name,
            letterSpacingSp = 0.4f,
            vinylSpinSpeed = VinylSpinSpeed.RPM_45.name,
            vinylLabelStyle = VinylLabelStyle.CLASSIC_RING.name,
            artworkBorderStyle = ArtworkBorderStyle.ACCENT_RING.name,
            artworkShadowDepth = ArtworkShadowDepth.DRAMATIC.name,
            artworkTiltParallaxEnabled = false,
            artworkTapAction = ArtworkTapAction.TOGGLE_LYRICS.name,
            nowPlayingLayoutPreset = NowPlayingLayoutPreset.HERO.name,
            visibleNpBadges = listOf(NpBadgeKey.FORMAT.name),
            visibleNpActions = listOf(NpActionKey.BOOKMARKS.name, NpActionKey.SPEED.name),
            transportButtonShape = TransportButtonShape.SQUIRCLE.name,
            playIconStyle = PlayIconStyle.OUTLINED.name,
            trackRowLayoutStyle = TrackRowLayoutStyle.ART_FORWARD.name,
            visibleTrackRowBadges = listOf(TrackRowBadgeKey.CODEC.name, TrackRowBadgeKey.RATING.name),
            trackRowSwipeRightAction = TrackRowSwipeAction.ADD_TO_QUEUE.name,
            trackRowSwipeLeftAction = TrackRowSwipeAction.OFF.name,
            customGreetingName = "Welcome back, DJ",
            startupTabKey = BottomNavTabKey.PLAYLISTS.name,
            hapticStrength = HapticStrength.CRISP.name,
            animationSpeedPreset = AnimationSpeedPreset.FAST.name,
            customProfiles = listOf(customProfile)
        )
        val snapshot = LibraryBackupCodec.buildSnapshot(
            favorites = emptyList(),
            playlists = emptyList(),
            playHistory = emptyList(),
            bookmarks = emptyList(),
            overrides = emptyList(),
            lyrics = emptyList(),
            eqPresets = emptyList(),
            phase25Customizations = payload
        )
        assertEquals(9, snapshot.schemaVersion)
        val decoded = LibraryBackupCodec.decode(LibraryBackupCodec.encode(snapshot)).getOrThrow()
        assertEquals(9, decoded.schemaVersion)
        assertEquals(payload, decoded.phase25Customizations)
        assertTrue(LibraryBackupCodec.buildPreviewSummary(decoded).hasPhase25Customizations)

        for (legacyVersion in 1..7) {
            val legacyJson = """{"schemaVersion":$legacyVersion,"favoriteTrackIds":["t1"]}"""
            val parsed = LibraryBackupCodec.decode(legacyJson).getOrThrow()
            assertEquals(legacyVersion, parsed.schemaVersion)
            assertFalse(LibraryBackupCodec.buildPreviewSummary(parsed).hasPhase25Customizations)
        }
    }

    @Test
    fun livePreviewAndProfileSwitcherEmitActions() {
        val actions = mutableListOf<Phase25Action>()
        val state = LibraryUiState(customGreetingName = "Studio Evening", activeStudioProfileName = "Studio Dark")

        composeTestRule.setContent {
            SonicBloomTheme {
                androidx.compose.foundation.layout.Column {
                    StudioLivePreviewCard(libraryState = state)
                    StudioProfileSwitcherCard(libraryState = state, onAction = { actions.add(it) })
                }
            }
        }

        composeTestRule.onNodeWithTag("studio_live_preview_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_profile_switcher_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_profile_chip_vinyl_lounge").performClick()
        assertTrue(actions.any { it is Phase25Action.ApplyStudioProfile && it.profile.name == "Vinyl Lounge" })

        composeTestRule.onNodeWithTag("save_studio_profile_button").performClick()
        composeTestRule.onNodeWithTag("studio_profile_name_input").performTextInput("Roadtrip")
        composeTestRule.onNodeWithTag("confirm_save_studio_profile_button").performClick()
        assertTrue(
            "Expected SaveCustomProfile(Roadtrip), got $actions",
            actions.any { it is Phase25Action.SaveCustomProfile && it.name == "Roadtrip" }
        )
    }

    @Test
    fun surfaceAndNowPlayingAndRowsAndFeelCardsDispatchActions() {
        val actions = mutableListOf<Phase25Action>()
        val state = LibraryUiState()

        composeTestRule.setContent {
            SonicBloomTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        rememberScrollState()
                    )
                ) {
                    StudioSurfaceGlassCard(libraryState = state, onAction = { actions.add(it) }, initiallyExpanded = true)
                    StudioVinylArtworkCard(libraryState = state, onAction = { actions.add(it) }, initiallyExpanded = true)
                    StudioNowPlayingCustomizationCard(libraryState = state, onAction = { actions.add(it) }, initiallyExpanded = true)
                    StudioRowsGesturesStartupCard(libraryState = state, onAction = { actions.add(it) }, initiallyExpanded = true)
                    StudioFeelMotionCard(libraryState = state, onAction = { actions.add(it) }, initiallyExpanded = true)
                }
            }
        }

        composeTestRule.onNodeWithTag("bg_style_chip_mesh").performScrollTo().performClick()
        assertTrue(actions.any { it == Phase25Action.SetBackgroundStyle(BackgroundStyle.MESH) })

        composeTestRule.onNodeWithTag("reset_surface_type_button").performScrollTo().performClick()
        assertTrue(actions.any { it == Phase25Action.ResetSurfaceAndType })

        composeTestRule.onNodeWithTag("vinyl_speed_chip_rpm_45").performScrollTo().performClick()
        assertTrue(actions.any { it == Phase25Action.SetVinylSpinSpeed(VinylSpinSpeed.RPM_45) })

        composeTestRule.onNodeWithTag("np_layout_chip_hero")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(
            "Expected SetNowPlayingLayoutPreset(HERO), got $actions",
            actions.any { it == Phase25Action.SetNowPlayingLayoutPreset(NowPlayingLayoutPreset.HERO) }
        )

        composeTestRule.onNodeWithTag("reset_stage_np_button")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(actions.any { it == Phase25Action.ResetStageAndNowPlaying })

        composeTestRule.onNodeWithTag("row_layout_chip_compact")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(actions.any { it == Phase25Action.SetTrackRowLayoutStyle(TrackRowLayoutStyle.COMPACT) })

        composeTestRule.onNodeWithTag("haptic_chip_crisp")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(actions.any { it == Phase25Action.SetHapticStrength(HapticStrength.CRISP) })

        composeTestRule.onNodeWithTag("reset_rows_feel_button")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(actions.any { it == Phase25Action.ResetRowsAndFeel })
    }
}
