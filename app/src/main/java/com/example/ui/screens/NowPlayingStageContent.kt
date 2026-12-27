package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ArtworkStageMode
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioTrack
import com.example.data.model.LyricsStylingConfig
import com.example.data.model.TrackLyrics
import com.example.ui.components.LiveSpectrumStage
import com.example.ui.components.LyricsPanel
import com.example.ui.components.SpinningVinylDiscStage
import com.example.ui.components.TrackArtwork
import com.example.ui.components.studioGlassBorder
import kotlin.math.abs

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
    onShareLyricQuote: ((String) -> Unit)? = null
) {
    val dismissThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val flickMinDragPx = with(LocalDensity.current) { 24.dp.toPx() }
    val swipeSkipThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val dragLockPx = with(LocalDensity.current) { 10.dp.toPx() }
    val haptics = LocalHapticFeedback.current
    val latestOnClose by rememberUpdatedState(onClose)
    val latestOnSkipNext by rememberUpdatedState(onSkipNext)
    val latestOnSkipPrevious by rememberUpdatedState(onSkipPrevious)
    val latestArtworkSwipeEnabled by rememberUpdatedState(artworkSwipeEnabled)
    val latestDoubleTapEnabled by rememberUpdatedState(doubleTapSeekEnabled)
    val latestSeekBackSec by rememberUpdatedState(seekBackSeconds)
    val latestSeekForwardSec by rememberUpdatedState(seekForwardSeconds)
    val latestOnSeekRelative by rememberUpdatedState(onSeekRelative)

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

        val toggleFullBleedLabel = stringResource(R.string.cd_stage_fullscreen)
        val artworkStage: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationX = animatedSwipeX
                    }
                    .pointerInput(doubleTapSeekEnabled) {
                        detectTapGestures(
                            onTap = { onToggleFullBleed() },
                            onDoubleTap = if (latestDoubleTapEnabled) {
                                { offset ->
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val isLeft = offset.x < size.width / 2f
                                    if (isLeft) {
                                        latestOnSeekRelative(-latestSeekBackSec * 1000L)
                                    } else {
                                        latestOnSeekRelative(latestSeekForwardSec * 1000L)
                                    }
                                }
                            } else null
                        )
                    }
                    .pointerInput(track.id, dismissThresholdPx, swipeSkipThresholdPx, artworkSwipeEnabled) {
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
                                        if (latestArtworkSwipeEnabled) {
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
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (!crossed) {
                                        stageThresholdHapticFired = false
                                    }
                                }
                            },
                            onDragEnd = {
                                if (stageDragAxis == 1 && latestArtworkSwipeEnabled) {
                                    if (swipeDragX <= -swipeSkipThresholdPx) {
                                        latestOnSkipNext()
                                    } else if (swipeDragX >= swipeSkipThresholdPx) {
                                        latestOnSkipPrevious()
                                    }
                                } else if (stageDragAxis == 2) {
                                    val downY = swipeDragDownY.coerceAtLeast(0f)
                                    val velocityY = velocityTracker.calculateVelocity().y
                                    if (downY >= dismissThresholdPx || (velocityY >= 850f && downY >= flickMinDragPx)) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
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
                            onToggleFullBleed()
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
                            val coverShape = RoundedCornerShape(24.dp)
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
                                TrackArtwork(
                                    albumArtUri = artUri,
                                    size = artSize,
                                    shape = coverShape,
                                    modifier = Modifier
                                        .shadow(
                                            elevation = if (isPlaying) 22.dp else 12.dp,
                                            shape = coverShape,
                                            ambientColor = animatedAccent.copy(alpha = 0.42f),
                                            spotColor = animatedAccent.copy(alpha = 0.52f)
                                        )
                                        .studioGlassBorder(
                                            shape = coverShape,
                                            isDark = isDarkTheme,
                                            accentColor = animatedAccent,
                                            accentRimAlpha = if (isPlaying) 0.30f else 0.12f
                                        )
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
    }
}
