package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ArtworkBorderStyle
import com.example.data.model.ArtworkStageMode
import com.example.data.model.ArtworkTapAction
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioTrack
import com.example.data.model.LyricsStylingConfig
import com.example.data.model.NpGestureShortcut
import com.example.data.model.TrackLyrics
import com.example.ui.components.LiveSpectrumStage
import com.example.ui.components.LyricsPanel
import com.example.ui.components.SpinningVinylDiscStage
import com.example.ui.components.TrackArtwork
import com.example.ui.components.studioGlassBorder
import com.example.ui.theme.LocalCustomizations
import com.example.ui.theme.LocalHapticStrength
import com.example.ui.theme.StudioHapticKind
import com.example.ui.theme.performStudioHaptic
import kotlinx.coroutines.delay
import kotlin.math.abs

internal enum class NpDoubleTapZone { LEFT, CENTER, RIGHT }

internal fun resolveDoubleTapZone(tapX: Float, width: Float): NpDoubleTapZone {
    if (width <= 0f) return NpDoubleTapZone.CENTER
    return when {
        tapX < width / 3f -> NpDoubleTapZone.LEFT
        tapX > width * 2f / 3f -> NpDoubleTapZone.RIGHT
        else -> NpDoubleTapZone.CENTER
    }
}

internal fun resolveNpDoubleTapShortcut(
    zone: NpDoubleTapZone,
    leftShortcut: NpGestureShortcut,
    centerShortcut: NpGestureShortcut,
    rightShortcut: NpGestureShortcut,
    doubleTapSeekEnabled: Boolean
): NpGestureShortcut {
    val candidate = when (zone) {
        NpDoubleTapZone.LEFT -> leftShortcut
        NpDoubleTapZone.CENTER -> centerShortcut
        NpDoubleTapZone.RIGHT -> rightShortcut
    }
    if (!doubleTapSeekEnabled && (candidate == NpGestureShortcut.SEEK_BACK || candidate == NpGestureShortcut.SEEK_FORWARD)) {
        return NpGestureShortcut.OFF
    }
    return candidate
}

private data class NpGestureFeedback(
    val id: Int,
    val icon: ImageVector,
    val label: String
)

@Composable
internal fun NowPlayingStageContent(
    track: AudioTrack,
    isPlaying: Boolean,
    artworkStageMode: ArtworkStageMode,
    liveAudioMeter: AudioMeterSnapshot,
    pulsePhase: Float,
    animatedAccent: Color,
    secondaryColor: Color,
    isFullBleedStage: Boolean,
    isTwoPaneMode: Boolean,
    isCompactStage: Boolean,
    showLyrics: Boolean,
    reduceMotion: Boolean,
    trackLyrics: TrackLyrics?,
    displayedPositionMs: Long,
    onToggleFullBleed: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onClose: () -> Unit,
    onHeaderDragUpdate: (Float) -> Unit,
    onHeaderDragReset: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onImportLyricsFile: () -> Unit,
    onClearLyrics: () -> Unit,
    onNudgeLyricsOffset: (Int) -> Unit,
    onResetLyricsOffset: () -> Unit,
    onOpenLyricsStudio: (() -> Unit)?,
    lyricsStyling: LyricsStylingConfig = LyricsStylingConfig(),
    artworkSwipeEnabled: Boolean = true,
    doubleTapSeekEnabled: Boolean = true,
    seekBackSeconds: Int = 10,
    seekForwardSeconds: Int = 10,
    onSeekRelative: (Long) -> Unit = {},
    onShareLyricQuote: ((String) -> Unit)? = null,
    onToggleLyrics: (() -> Unit)? = null,
    onTogglePlayPause: (() -> Unit)? = null,
    onQuickPeek: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null
) {
    val custom = LocalCustomizations.current
    val ext = com.example.ui.theme.LocalStudioExt.current
    val dismissThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val flickMinDragPx = with(LocalDensity.current) { 24.dp.toPx() }
    val swipeSkipThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val dragLockPx = with(LocalDensity.current) { 10.dp.toPx() }
    val haptics = LocalHapticFeedback.current
    val hapticStrength = LocalHapticStrength.current
    val latestOnClose by rememberUpdatedState(onClose)
    val latestOnSkipNext by rememberUpdatedState(onSkipNext)
    val latestOnSkipPrevious by rememberUpdatedState(onSkipPrevious)
    val latestArtworkSwipeEnabled by rememberUpdatedState(artworkSwipeEnabled)
    val latestDoubleTapEnabled by rememberUpdatedState(doubleTapSeekEnabled)
    val latestSeekBackSec by rememberUpdatedState(seekBackSeconds)
    val latestSeekForwardSec by rememberUpdatedState(seekForwardSeconds)
    val latestOnSeekRelative by rememberUpdatedState(onSeekRelative)
    val latestOnToggleLyrics by rememberUpdatedState(onToggleLyrics)
    val latestOnTogglePlayPause by rememberUpdatedState(onTogglePlayPause)
    val latestOnQuickPeek by rememberUpdatedState(onQuickPeek)
    val latestOnToggleFavorite by rememberUpdatedState(onToggleFavorite)
    val latestIsFavorite by rememberUpdatedState(track.isFavorite)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestExt by rememberUpdatedState(ext)

    var feedbackCounter by remember { mutableIntStateOf(0) }
    var activeFeedback by remember { mutableStateOf<NpGestureFeedback?>(null) }

    LaunchedEffect(activeFeedback?.id) {
        if (activeFeedback != null) {
            delay(850L)
            activeFeedback = null
        }
    }

    val executeShortcut: (NpGestureShortcut) -> Unit = { shortcut ->
        when (shortcut) {
            NpGestureShortcut.OFF -> Unit
            NpGestureShortcut.SEEK_BACK -> {
                performStudioHaptic(haptics, hapticStrength, StudioHapticKind.LIGHT_TICK)
                latestOnSeekRelative(-latestSeekBackSec * 1000L)
                feedbackCounter++
                activeFeedback = NpGestureFeedback(feedbackCounter, Icons.Filled.FastRewind, "-${latestSeekBackSec}s")
            }
            NpGestureShortcut.SEEK_FORWARD -> {
                performStudioHaptic(haptics, hapticStrength, StudioHapticKind.LIGHT_TICK)
                latestOnSeekRelative(latestSeekForwardSec * 1000L)
                feedbackCounter++
                activeFeedback = NpGestureFeedback(feedbackCounter, Icons.Filled.FastForward, "+${latestSeekForwardSec}s")
            }
            NpGestureShortcut.TOGGLE_FAVORITE -> {
                val cb = latestOnToggleFavorite
                if (cb != null) {
                    performStudioHaptic(haptics, hapticStrength, StudioHapticKind.CONFIRM)
                    val willLike = !latestIsFavorite
                    cb()
                    feedbackCounter++
                    activeFeedback = NpGestureFeedback(
                        feedbackCounter,
                        if (willLike) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        if (willLike) "Liked" else "Unliked"
                    )
                }
            }
            NpGestureShortcut.SKIP_NEXT -> {
                performStudioHaptic(haptics, hapticStrength, StudioHapticKind.LIGHT_TICK)
                latestOnSkipNext()
                feedbackCounter++
                activeFeedback = NpGestureFeedback(feedbackCounter, Icons.Filled.SkipNext, "Next")
            }
            NpGestureShortcut.SKIP_PREVIOUS -> {
                performStudioHaptic(haptics, hapticStrength, StudioHapticKind.LIGHT_TICK)
                latestOnSkipPrevious()
                feedbackCounter++
                activeFeedback = NpGestureFeedback(feedbackCounter, Icons.Filled.SkipPrevious, "Previous")
            }
            NpGestureShortcut.OPEN_LYRICS -> {
                val cb = latestOnToggleLyrics
                if (cb != null) {
                    performStudioHaptic(haptics, hapticStrength, StudioHapticKind.CONFIRM)
                    cb()
                    feedbackCounter++
                    activeFeedback = NpGestureFeedback(feedbackCounter, Icons.Filled.Lyrics, "Lyrics")
                }
            }
            NpGestureShortcut.PLAY_PAUSE -> {
                val cb = latestOnTogglePlayPause
                if (cb != null) {
                    performStudioHaptic(haptics, hapticStrength, StudioHapticKind.LIGHT_TICK)
                    val willPlay = !latestIsPlaying
                    cb()
                    feedbackCounter++
                    activeFeedback = NpGestureFeedback(
                        feedbackCounter,
                        if (willPlay) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        if (willPlay) "Playing" else "Paused"
                    )
                }
            }
            NpGestureShortcut.QUICK_PEEK -> {
                val cb = latestOnQuickPeek
                if (cb != null) {
                    performStudioHaptic(haptics, hapticStrength, StudioHapticKind.LIGHT_TICK)
                    cb()
                    feedbackCounter++
                    activeFeedback = NpGestureFeedback(feedbackCounter, Icons.Filled.Info, "Track Info")
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val artSize = when {
            isFullBleedStage && !isCompactStage -> (maxWidth * 0.84f).coerceIn(210.dp, 340.dp)
            isCompactStage -> (maxWidth * 0.44f).coerceIn(104.dp, 156.dp)
            else -> (maxWidth * 0.66f).coerceIn(176.dp, 264.dp)
        }
        val stageSize = artSize + if (isCompactStage) 12.dp else 30.dp

        var swipeDragX by remember(track.id) { mutableFloatStateOf(0f) }
        var swipeDragDownY by remember(track.id) { mutableFloatStateOf(0f) }
        var stageDragAxis by remember(track.id) { mutableIntStateOf(0) } // 0=none, 1=horiz, 2=vertDown
        var stageThresholdHapticFired by remember(track.id) { mutableStateOf(false) }
        val animatedSwipeX by animateFloatAsState(
            targetValue = if (reduceMotion) 0f else (swipeDragX * 0.35f).coerceIn(-68f, 68f),
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
            label = "artwork_swipe_translation"
        )

        val animatedTiltY by animateFloatAsState(
            targetValue = if (!reduceMotion && custom.artworkTiltParallaxEnabled) (swipeDragX * 0.08f).coerceIn(-8f, 8f) else 0f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
            label = "artwork_tilt_y"
        )
        val animatedTiltX by animateFloatAsState(
            targetValue = if (!reduceMotion && custom.artworkTiltParallaxEnabled) (-swipeDragDownY * 0.06f).coerceIn(-6f, 6f) else 0f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
            label = "artwork_tilt_x"
        )
        val handleArtworkTap: () -> Unit = {
            when (custom.artworkTapAction) {
                ArtworkTapAction.TOGGLE_LYRICS -> onToggleLyrics?.invoke() ?: onToggleFullBleed()
                ArtworkTapAction.FULL_BLEED -> onToggleFullBleed()
                ArtworkTapAction.PLAY_PAUSE -> onTogglePlayPause?.invoke() ?: onToggleFullBleed()
                ArtworkTapAction.QUICK_PEEK -> onQuickPeek?.invoke() ?: onToggleFullBleed()
            }
        }

        val toggleFullBleedLabel = stringResource(R.string.cd_stage_fullscreen)
        val artworkStage: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationX = animatedSwipeX
                        rotationY = animatedTiltY
                        rotationX = animatedTiltX
                        scaleX = ext.npArtworkScale
                        scaleY = ext.npArtworkScale
                        cameraDistance = 14f * density
                    }
                    .pointerInput(
                        doubleTapSeekEnabled,
                        custom.artworkTapAction,
                        ext.npDoubleTapLeftAction,
                        ext.npDoubleTapCenterAction,
                        ext.npDoubleTapRightAction
                    ) {
                        val hasAnyDoubleTap = listOf(
                            ext.npDoubleTapLeftAction,
                            ext.npDoubleTapCenterAction,
                            ext.npDoubleTapRightAction
                        ).any {
                            it != NpGestureShortcut.OFF &&
                                (doubleTapSeekEnabled || (it != NpGestureShortcut.SEEK_BACK && it != NpGestureShortcut.SEEK_FORWARD))
                        }
                        detectTapGestures(
                            onTap = { handleArtworkTap() },
                            onDoubleTap = if (hasAnyDoubleTap) {
                                { offset ->
                                    val zone = resolveDoubleTapZone(offset.x, size.width.toFloat())
                                    val shortcut = resolveNpDoubleTapShortcut(
                                        zone = zone,
                                        leftShortcut = latestExt.npDoubleTapLeftAction,
                                        centerShortcut = latestExt.npDoubleTapCenterAction,
                                        rightShortcut = latestExt.npDoubleTapRightAction,
                                        doubleTapSeekEnabled = latestDoubleTapEnabled
                                    )
                                    executeShortcut(shortcut)
                                }
                            } else null
                        )
                    }
                    .pointerInput(
                        track.id,
                        dismissThresholdPx,
                        swipeSkipThresholdPx,
                        artworkSwipeEnabled,
                        ext.npSwipeLeftAction,
                        ext.npSwipeRightAction
                    ) {
                        val velocityTracker = VelocityTracker()
                        detectDragGestures(
                            onDragStart = {
                                swipeDragX = 0f
                                swipeDragDownY = 0f
                                stageDragAxis = 0
                                stageThresholdHapticFired = false
                                velocityTracker.resetTracking()
                            },
                            onDrag = { change, dragAmount ->
                                swipeDragX += dragAmount.x
                                swipeDragDownY += dragAmount.y
                                if (stageDragAxis == 0) {
                                    if (abs(swipeDragX) > dragLockPx && abs(swipeDragX) >= abs(swipeDragDownY)) {
                                        val canSwipeHoriz = latestArtworkSwipeEnabled &&
                                            (latestExt.npSwipeLeftAction != NpGestureShortcut.OFF || latestExt.npSwipeRightAction != NpGestureShortcut.OFF)
                                        if (canSwipeHoriz) {
                                            stageDragAxis = 1
                                        }
                                    } else if (swipeDragDownY > dragLockPx && swipeDragDownY > abs(swipeDragX)) {
                                        stageDragAxis = 2
                                    }
                                }
                                if (stageDragAxis == 1) {
                                    change.consume()
                                    val crossed = abs(swipeDragX) >= swipeSkipThresholdPx
                                    if (crossed && !stageThresholdHapticFired) {
                                        stageThresholdHapticFired = true
                                        performStudioHaptic(haptics, hapticStrength, StudioHapticKind.LIGHT_TICK)
                                    } else if (!crossed) {
                                        stageThresholdHapticFired = false
                                    }
                                } else if (stageDragAxis == 2) {
                                    change.consume()
                                    val downY = swipeDragDownY.coerceAtLeast(0f)
                                    onHeaderDragUpdate(downY)
                                    velocityTracker.addPosition(change.uptimeMillis, Offset(0f, downY))
                                    val crossed = downY >= dismissThresholdPx
                                    if (crossed && !stageThresholdHapticFired) {
                                        stageThresholdHapticFired = true
                                        performStudioHaptic(haptics, hapticStrength, StudioHapticKind.LIGHT_TICK)
                                    } else if (!crossed) {
                                        stageThresholdHapticFired = false
                                    }
                                }
                            },
                            onDragEnd = {
                                if (stageDragAxis == 1 && latestArtworkSwipeEnabled) {
                                    if (swipeDragX <= -swipeSkipThresholdPx) {
                                        executeShortcut(latestExt.npSwipeLeftAction)
                                    } else if (swipeDragX >= swipeSkipThresholdPx) {
                                        executeShortcut(latestExt.npSwipeRightAction)
                                    }
                                } else if (stageDragAxis == 2) {
                                    val downY = swipeDragDownY.coerceAtLeast(0f)
                                    val velocityY = velocityTracker.calculateVelocity().y
                                    if (downY >= dismissThresholdPx || (velocityY >= 850f && downY >= flickMinDragPx)) {
                                        performStudioHaptic(haptics, hapticStrength, StudioHapticKind.STRONG)
                                        latestOnClose()
                                    }
                                }
                                swipeDragX = 0f
                                swipeDragDownY = 0f
                                stageDragAxis = 0
                                onHeaderDragReset()
                                stageThresholdHapticFired = false
                            },
                            onDragCancel = {
                                swipeDragX = 0f
                                swipeDragDownY = 0f
                                stageDragAxis = 0
                                onHeaderDragReset()
                                stageThresholdHapticFired = false
                            }
                        )
                    }
                    .semantics {
                        onClick(label = toggleFullBleedLabel) {
                            handleArtworkTap()
                            true
                        }
                    }
                    .testTag("np_artwork_stage"),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = Triple(track.id, track.albumArtUri, artworkStageMode),
                    transitionSpec = {
                        if (reduceMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260))) togetherWith fadeOut(tween(180))
                        }
                    },
                    label = "np_artwork_crossfade"
                ) { (_, artUri, mode) ->
                    when (mode) {
                        ArtworkStageMode.COVER -> {
                            val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
                            val coverShape = RoundedCornerShape(ext.npArtworkCornerDp.dp)
                            Box(
                                modifier = Modifier
                                    .size(stageSize)
                                    .testTag("np_cover_stage"),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val baseRadius = size.minDimension * 0.39f
                                    val ringExpansion = if (isPlaying) pulsePhase * 26f else 6f
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                animatedAccent.copy(alpha = if (isPlaying) 0.34f else 0.16f),
                                                secondaryColor.copy(alpha = if (isPlaying) 0.10f else 0.04f),
                                                Color.Transparent
                                            ),
                                            center = center,
                                            radius = size.minDimension * 0.52f
                                        ),
                                        radius = size.minDimension * 0.52f,
                                        center = center
                                    )
                                    drawCircle(
                                        color = animatedAccent.copy(
                                            alpha = if (isPlaying) (1f - pulsePhase) * 0.42f else 0.18f
                                        ),
                                        radius = baseRadius + ringExpansion,
                                        center = center,
                                        style = Stroke(width = 3f)
                                    )
                                    drawCircle(
                                        color = secondaryColor.copy(alpha = if (isPlaying) 0.24f else 0.10f),
                                        radius = baseRadius + 12f,
                                        center = center,
                                        style = Stroke(width = 1.8f)
                                    )
                                }
                                val artBorderMod = when (custom.artworkBorderStyle) {
                                    ArtworkBorderStyle.GLASS_RIM -> Modifier.studioGlassBorder(
                                        shape = coverShape,
                                        isDark = isDarkTheme,
                                        accentColor = animatedAccent,
                                        accentRimAlpha = if (isPlaying) 0.30f else 0.12f
                                    )
                                    ArtworkBorderStyle.ACCENT_RING -> Modifier.border(
                                        width = 2.5.dp,
                                        color = animatedAccent.copy(alpha = if (isPlaying) 0.92f else 0.58f),
                                        shape = coverShape
                                    )
                                    ArtworkBorderStyle.HAIRLINE -> Modifier.border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        shape = coverShape
                                    )
                                    ArtworkBorderStyle.NONE -> Modifier
                                }
                                val targetElevation = (custom.artworkShadowDepth.elevationDp * if (isPlaying) 1.0f else 0.6f).dp
                                TrackArtwork(
                                    albumArtUri = artUri,
                                    size = artSize,
                                    shape = coverShape,
                                    modifier = Modifier
                                        .shadow(
                                            elevation = targetElevation,
                                            shape = coverShape,
                                            ambientColor = animatedAccent.copy(alpha = 0.42f),
                                            spotColor = animatedAccent.copy(alpha = 0.52f)
                                        )
                                        .then(artBorderMod)
                                )
                            }
                        }
                        ArtworkStageMode.VINYL -> {
                            SpinningVinylDiscStage(
                                albumArtUri = artUri,
                                isPlaying = isPlaying,
                                accentColor = animatedAccent,
                                stageSize = stageSize,
                                artSize = artSize,
                                reduceMotion = reduceMotion
                            )
                        }
                        ArtworkStageMode.SPECTRUM -> {
                            LiveSpectrumStage(
                                meter = liveAudioMeter,
                                isPlaying = isPlaying,
                                accentColor = animatedAccent,
                                secondaryColor = secondaryColor,
                                stageSize = stageSize,
                                reduceMotion = reduceMotion
                            )
                        }
                    }
                }
            }
        }

        if (isTwoPaneMode) {
            artworkStage()
        } else {
            AnimatedContent(
                targetState = showLyrics,
                transitionSpec = {
                    if (reduceMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                    }
                },
                label = "now_playing_stage"
            ) { lyricsVisible ->
                if (!lyricsVisible) {
                    artworkStage()
                } else {
                    LyricsPanel(
                        trackLyrics = trackLyrics,
                        positionMs = displayedPositionMs,
                        accentColor = animatedAccent,
                        onSeekTo = onSeekTo,
                        onImportLyricsFile = onImportLyricsFile,
                        onClearLyrics = onClearLyrics,
                        onNudgeOffset = onNudgeLyricsOffset,
                        onResetOffset = onResetLyricsOffset,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isCompactStage) 168.dp else stageSize),
                        onOpenLyricsStudio = onOpenLyricsStudio,
                        lyricsStyling = lyricsStyling,
                        onShareLyricQuote = onShareLyricQuote
                    )
                }
            }
        }

        // Transient frosted-glass gesture feedback pill centered over the stage
        val feedbackItem = activeFeedback
        AnimatedVisibility(
            visible = feedbackItem != null,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(130)) + scaleIn(initialScale = 0.85f, animationSpec = tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(220)) + scaleOut(targetScale = 0.92f, animationSpec = tween(220)),
            modifier = Modifier
                .align(Alignment.Center)
                .testTag("np_gesture_feedback_badge")
        ) {
            if (feedbackItem != null) {
                val pillShape = RoundedCornerShape(999.dp)
                val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
                Surface(
                    shape = pillShape,
                    color = Color.Transparent,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (isDark) 0.84f else 0.92f),
                            shape = pillShape
                        )
                        .studioGlassBorder(
                            shape = pillShape,
                            isDark = isDark,
                            accentColor = animatedAccent,
                            strokeWidth = ext.borderThicknessDp.dp,
                            accentRimAlpha = 0.35f
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = feedbackItem.icon,
                            contentDescription = feedbackItem.label,
                            tint = animatedAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = feedbackItem.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
