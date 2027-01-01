package com.example.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.dp
import com.example.data.model.AnimationSpeedPreset
import com.example.data.model.ArtworkBorderStyle
import com.example.data.model.ArtworkShadowDepth
import com.example.data.model.ArtworkTapAction
import com.example.data.model.BackgroundStyle
import com.example.data.model.BottomNavTabKey
import com.example.data.model.FontWeightBias
import com.example.data.model.HapticStrength
import com.example.data.model.NowPlayingLayoutPreset
import com.example.data.model.PlayIconStyle
import com.example.data.model.TrackRowLayoutStyle
import com.example.data.model.TrackRowSwipeAction
import com.example.data.model.TransportButtonShape
import com.example.data.model.VinylLabelStyle
import com.example.data.model.VinylSpinSpeed
import com.example.data.model.IconTintMode
import com.example.data.model.Phase26StudioConfig
import com.example.data.model.defaultVisibleNpActions
import com.example.data.model.defaultVisibleNpBadges
import com.example.data.model.defaultVisibleTrackRowBadges

@Immutable
data class StudioLiveCustomizations(
    val glassIntensity: Float = 0.78f,
    val cornerScale: Float = 1.0f,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.AURA,
    val ambientSoftness: Float = 0.55f,
    val fontWeightBias: FontWeightBias = FontWeightBias.REGULAR,
    val letterSpacingSp: Float = 0f,
    val vinylSpinSpeed: VinylSpinSpeed = VinylSpinSpeed.RPM_33,
    val vinylLabelStyle: VinylLabelStyle = VinylLabelStyle.ARTWORK,
    val artworkBorderStyle: ArtworkBorderStyle = ArtworkBorderStyle.GLASS_RIM,
    val artworkShadowDepth: ArtworkShadowDepth = ArtworkShadowDepth.ELEVATED,
    val artworkTiltParallaxEnabled: Boolean = true,
    val artworkTapAction: ArtworkTapAction = ArtworkTapAction.FULL_BLEED,
    val nowPlayingLayoutPreset: NowPlayingLayoutPreset = NowPlayingLayoutPreset.CLASSIC,
    val visibleNpBadges: Set<String> = defaultVisibleNpBadges(),
    val visibleNpActions: Set<String> = defaultVisibleNpActions(),
    val transportButtonShape: TransportButtonShape = TransportButtonShape.CIRCLE,
    val playIconStyle: PlayIconStyle = PlayIconStyle.FILLED,
    val trackRowLayoutStyle: TrackRowLayoutStyle = TrackRowLayoutStyle.DETAILED,
    val visibleTrackRowBadges: Set<String> = defaultVisibleTrackRowBadges(),
    val trackRowSwipeRightAction: TrackRowSwipeAction = TrackRowSwipeAction.PLAY_NEXT,
    val trackRowSwipeLeftAction: TrackRowSwipeAction = TrackRowSwipeAction.FAVORITE,
    val customGreetingName: String = "",
    val startupTabKey: String = BottomNavTabKey.HOME.name,
    val hapticStrength: HapticStrength = HapticStrength.MEDIUM,
    val animationSpeedPreset: AnimationSpeedPreset = AnimationSpeedPreset.NORMAL
)

val LocalGlassIntensity = staticCompositionLocalOf { 0.78f }
val LocalCornerScale = staticCompositionLocalOf { 1.0f }
val LocalBackgroundStyle = staticCompositionLocalOf { BackgroundStyle.AURA }
val LocalAmbientSoftness = staticCompositionLocalOf { 0.55f }
val LocalHapticStrength = staticCompositionLocalOf { HapticStrength.MEDIUM }
val LocalAnimationSpeed = staticCompositionLocalOf { AnimationSpeedPreset.NORMAL }
val LocalCustomizations = staticCompositionLocalOf { StudioLiveCustomizations() }
val LocalStudioExt = staticCompositionLocalOf { Phase26StudioConfig() }
val LocalBorderThicknessDp = staticCompositionLocalOf { 1.0f }
val LocalDividerOpacity = staticCompositionLocalOf { 0.45f }
val LocalIconTintMode = staticCompositionLocalOf { IconTintMode.ADAPTIVE }

enum class StudioHapticKind {
    LIGHT_TICK,
    CONFIRM,
    STRONG
}

/**
 * Scales an animation duration honoring both the user's AnimationSpeedPreset
 * and the global reduce-motion accessibility toggle.
 */
fun scaledDurationMs(
    baseMs: Int,
    speed: AnimationSpeedPreset,
    reduceMotion: Boolean
): Int {
    if (reduceMotion || speed == AnimationSpeedPreset.INSTANT || baseMs <= 0) return 0
    return (baseMs * speed.durationMultiplier).toInt().coerceAtLeast(16)
}

/**
 * Triggers haptic feedback respecting the user's chosen HapticStrength.
 */
fun performStudioHaptic(
    haptics: HapticFeedback,
    strength: HapticStrength,
    kind: StudioHapticKind = StudioHapticKind.LIGHT_TICK
) {
    when (strength) {
        HapticStrength.OFF -> Unit
        HapticStrength.LIGHT -> {
            if (kind == StudioHapticKind.STRONG || kind == StudioHapticKind.CONFIRM) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
        HapticStrength.MEDIUM -> {
            val type = when (kind) {
                StudioHapticKind.STRONG -> HapticFeedbackType.LongPress
                else -> HapticFeedbackType.TextHandleMove
            }
            haptics.performHapticFeedback(type)
        }
        HapticStrength.CRISP -> {
            val type = when (kind) {
                StudioHapticKind.LIGHT_TICK -> HapticFeedbackType.TextHandleMove
                StudioHapticKind.CONFIRM, StudioHapticKind.STRONG -> HapticFeedbackType.LongPress
            }
            haptics.performHapticFeedback(type)
        }
    }
}

/**
 * Resolves the shape for Now Playing transport controls with cornerScale applied.
 */
fun shapeForTransportButton(
    style: TransportButtonShape,
    isPrimaryPlay: Boolean,
    cornerScale: Float = 1.0f
): Shape {
    val s = cornerScale.coerceIn(0.4f, 1.4f)
    return when (style) {
        TransportButtonShape.CIRCLE -> CircleShape
        TransportButtonShape.SQUIRCLE -> RoundedCornerShape(percent = (if (isPrimaryPlay) 34 else 32))
        TransportButtonShape.ROUNDED_TILE -> RoundedCornerShape(((if (isPrimaryPlay) 18f else 13f) * s).dp)
        TransportButtonShape.PILL -> RoundedCornerShape(percent = if (isPrimaryPlay) 42 else 50)
    }
}
