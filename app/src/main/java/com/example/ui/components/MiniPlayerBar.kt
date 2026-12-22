package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.DynamicTrackColors
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.MiniPlayerSwipeAction
import com.example.playback.MiniPlayerState
import com.example.playback.PlaybackUiState
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.contrastOnAccent
import com.example.ui.util.formatDurationMs
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun MiniPlayerBar(
    playbackState: PlaybackUiState,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleFavorite: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier,
    dynamicColors: DynamicTrackColors = DynamicTrackColors(),
    onSkipPrevious: () -> Unit = {},
    onSeekTo: ((Long) -> Unit)? = null,
    onSeekRelative: ((Long) -> Unit)? = null,
    reduceMotion: Boolean = LocalReduceMotion.current,
    style: MiniPlayerStyle = MiniPlayerStyle.STANDARD,
    showProgressBar: Boolean = true,
    showFavoriteAction: Boolean = true,
    swipeAction: MiniPlayerSwipeAction = MiniPlayerSwipeAction.SKIP_TRACK,
    seekBackSeconds: Int = 10,
    seekForwardSeconds: Int = 10
) {
    MiniPlayerBar(
        miniPlayerState = MiniPlayerState(
            currentTrack = playbackState.currentTrack,
            isPlaying = playbackState.isPlaying,
            positionMs = playbackState.positionMs,
            durationMs = playbackState.durationMs
        ),
        onOpenNowPlaying = onOpenNowPlaying,
        onTogglePlayPause = onTogglePlayPause,
        onSkipNext = onSkipNext,
        onToggleFavorite = onToggleFavorite,
        modifier = modifier,
        dynamicColors = dynamicColors,
        onSkipPrevious = onSkipPrevious,
        onSeekTo = onSeekTo,
        onSeekRelative = onSeekRelative,
        reduceMotion = reduceMotion,
        style = style,
        showProgressBar = showProgressBar,
        showFavoriteAction = showFavoriteAction,
        swipeAction = swipeAction,
        seekBackSeconds = seekBackSeconds,
        seekForwardSeconds = seekForwardSeconds
    )
}

@Composable
fun MiniPlayerBar(
    miniPlayerState: MiniPlayerState,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleFavorite: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier,
    dynamicColors: DynamicTrackColors = DynamicTrackColors(),
    onSkipPrevious: () -> Unit = {},
    onSeekTo: ((Long) -> Unit)? = null,
    onSeekRelative: ((Long) -> Unit)? = null,
    reduceMotion: Boolean = LocalReduceMotion.current,
    style: MiniPlayerStyle = MiniPlayerStyle.STANDARD,
    showProgressBar: Boolean = true,
    showFavoriteAction: Boolean = true,
    swipeAction: MiniPlayerSwipeAction = MiniPlayerSwipeAction.SKIP_TRACK,
    seekBackSeconds: Int = 10,
    seekForwardSeconds: Int = 10
) {
    val track = miniPlayerState.currentTrack ?: return
    val durationMs = miniPlayerState.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(0L)
    val rawProgress = if (durationMs > 0L) {
        miniPlayerState.positionMs.toFloat() / durationMs.toFloat()
    } else {
        0f
    }
    val progress = if (rawProgress.isFinite()) rawProgress.coerceIn(0f, 1f) else 0f

    val accentColor by animateColorAsState(
        targetValue = dynamicColors.accentColor ?: MaterialTheme.colorScheme.primary,
        animationSpec = tween(if (reduceMotion) 0 else 450),
        label = "mini_accent"
    )
    val onAccentColor = contrastOnAccent(accentColor)
    val baseContainer = MaterialTheme.colorScheme.surfaceContainerHigh
    val targetSurface = dynamicColors.surfaceTint?.copy(alpha = 0.24f)?.compositeOver(baseContainer)
        ?: baseContainer
    val surfaceColor by animateColorAsState(
        targetValue = targetSurface,
        animationSpec = tween(if (reduceMotion) 0 else 450),
        label = "mini_surface"
    )

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val horizThresholdPx = with(density) { 64.dp.toPx() }
    val vertThresholdPx = with(density) { 48.dp.toPx() }
    val axisLockPx = with(density) { 10.dp.toPx() }

    var dragX by remember(track.id) { mutableFloatStateOf(0f) }
    var dragY by remember(track.id) { mutableFloatStateOf(0f) }
    var lockedAxis by remember(track.id) { mutableIntStateOf(0) } // 0=none, 1=horiz, 2=vert
    var thresholdHapticFired by remember(track.id) { mutableStateOf(false) }

    val animatedDragX by animateFloatAsState(
        targetValue = if (reduceMotion) 0f else (dragX * 0.45f).coerceIn(-56f, 56f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
        label = "mini_drag_x"
    )
    val animatedDragY by animateFloatAsState(
        targetValue = if (reduceMotion) 0f else (dragY * 0.35f).coerceIn(-40f, 12f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
        label = "mini_drag_y"
    )

    val latestOnOpen by rememberUpdatedState(onOpenNowPlaying)
    val latestOnNext by rememberUpdatedState(onSkipNext)
    val latestOnPrev by rememberUpdatedState(onSkipPrevious)
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)
    val latestOnSeekRelative by rememberUpdatedState(onSeekRelative)
    val latestSwipeAction by rememberUpdatedState(swipeAction)
    val latestSeekBackSec by rememberUpdatedState(seekBackSeconds)
    val latestSeekForwardSec by rememberUpdatedState(seekForwardSeconds)
    var isScrubbingBar by remember(track.id) { mutableStateOf(false) }
    var scrubBarFraction by remember(track.id) { mutableFloatStateOf(progress) }
    var lastScrubHapticStep by remember(track.id) { mutableIntStateOf(-1) }
    val displayedProgress = if (isScrubbingBar && scrubBarFraction.isFinite()) scrubBarFraction.coerceIn(0f, 1f) else progress

    val playInteractionSource = remember { MutableInteractionSource() }
    val isPlayPressed by playInteractionSource.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (!reduceMotion && isPlayPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "mini_play_scale"
    )

    val containerShape = when (style) {
        MiniPlayerStyle.STANDARD -> RoundedCornerShape(18.dp)
        MiniPlayerStyle.COMPACT -> RoundedCornerShape(14.dp)
        MiniPlayerStyle.GLASS_PILL -> RoundedCornerShape(999.dp)
    }
    val resolvedSurface = when (style) {
        MiniPlayerStyle.GLASS_PILL -> surfaceColor.copy(alpha = 0.88f)
        else -> surfaceColor
    }
    val verticalOuterPadding = if (style == MiniPlayerStyle.COMPACT) 4.dp else 8.dp
    val rowVerticalPadding = if (style == MiniPlayerStyle.COMPACT) 4.dp else 8.dp
    val artworkSize = if (style == MiniPlayerStyle.COMPACT) 36.dp else 44.dp

    Surface(
        shape = containerShape,
        tonalElevation = if (style == MiniPlayerStyle.GLASS_PILL) 1.dp else 3.dp,
        shadowElevation = if (style == MiniPlayerStyle.COMPACT) 4.dp else 8.dp,
        color = resolvedSurface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 580.dp)
            .padding(horizontal = if (style == MiniPlayerStyle.GLASS_PILL) 18.dp else 16.dp, vertical = verticalOuterPadding)
            .graphicsLayer {
                translationX = animatedDragX
                translationY = animatedDragY
            }
            .border(
                width = 1.dp,
                color = if (style == MiniPlayerStyle.GLASS_PILL) {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                } else {
                    accentColor.copy(alpha = if (miniPlayerState.isPlaying) 0.42f else 0.24f)
                },
                shape = containerShape
            )
            .clip(containerShape)
            .pointerInput(track.id, swipeAction) {
                detectDragGestures(
                    onDragStart = {
                        dragX = 0f
                        dragY = 0f
                        lockedAxis = 0
                        thresholdHapticFired = false
                    },
                    onDrag = { change, dragAmount ->
                        dragX += dragAmount.x
                        dragY += dragAmount.y
                        if (lockedAxis == 0) {
                            if (abs(dragX) > axisLockPx && abs(dragX) >= abs(dragY)) {
                                if (latestSwipeAction != MiniPlayerSwipeAction.DISABLED) {
                                    lockedAxis = 1
                                }
                            } else if (abs(dragY) > axisLockPx) {
                                lockedAxis = 2
                            }
                        }
                        if (lockedAxis != 0) {
                            change.consume()
                            val crossed = (lockedAxis == 1 && abs(dragX) >= horizThresholdPx) ||
                                (lockedAxis == 2 && dragY <= -vertThresholdPx)
                            if (crossed && !thresholdHapticFired) {
                                thresholdHapticFired = true
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } else if (!crossed) {
                                thresholdHapticFired = false
                            }
                        }
                    },
                    onDragEnd = {
                        when {
                            lockedAxis == 2 && dragY <= -vertThresholdPx -> {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                latestOnOpen()
                            }
                            lockedAxis == 1 && dragX <= -horizThresholdPx -> {
                                when (latestSwipeAction) {
                                    MiniPlayerSwipeAction.SKIP_TRACK -> latestOnNext()
                                    MiniPlayerSwipeAction.SEEK_INTERVAL ->
                                        latestOnSeekRelative?.invoke(latestSeekForwardSec * 1000L)
                                            ?: latestOnSeekTo?.invoke((miniPlayerState.positionMs + latestSeekForwardSec * 1000L).coerceAtMost(durationMs))
                                    MiniPlayerSwipeAction.DISABLED -> Unit
                                }
                            }
                            lockedAxis == 1 && dragX >= horizThresholdPx -> {
                                when (latestSwipeAction) {
                                    MiniPlayerSwipeAction.SKIP_TRACK -> latestOnPrev()
                                    MiniPlayerSwipeAction.SEEK_INTERVAL ->
                                        latestOnSeekRelative?.invoke(-latestSeekBackSec * 1000L)
                                            ?: latestOnSeekTo?.invoke((miniPlayerState.positionMs - latestSeekBackSec * 1000L).coerceAtLeast(0L))
                                    MiniPlayerSwipeAction.DISABLED -> Unit
                                }
                            }
                        }
                        dragX = 0f
                        dragY = 0f
                        lockedAxis = 0
                        thresholdHapticFired = false
                    },
                    onDragCancel = {
                        dragX = 0f
                        dragY = 0f
                        lockedAxis = 0
                        thresholdHapticFired = false
                    }
                )
            }
            .clickable(onClick = onOpenNowPlaying)
            .testTag("mini_player_bar")
    ) {
        BoxWithConstraints(
            modifier = Modifier.drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (miniPlayerState.isPlaying) 0.16f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.14f, size.height * 0.45f),
                        radius = size.width * 0.55f
                    )
                )
            }
        ) {
            val isWideMini = maxWidth >= 500.dp
            val isCompactMini = maxWidth < 332.dp
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isCompactMini) 8.dp else if (style == MiniPlayerStyle.GLASS_PILL) 14.dp else 10.dp,
                            vertical = rowVerticalPadding
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedContent(
                        targetState = track,
                        transitionSpec = {
                            if (reduceMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (fadeIn(tween(220)) + slideInVertically { it / 5 }) togetherWith
                                    (fadeOut(tween(160)) + slideOutVertically { -it / 5 })
                            }
                        },
                        label = "mini_track_switch",
                        modifier = Modifier.weight(1f)
                    ) { activeTrack ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TrackArtwork(
                                albumArtUri = activeTrack.albumArtUri,
                                size = artworkSize,
                                shape = if (style == MiniPlayerStyle.GLASS_PILL) CircleShape else RoundedCornerShape(10.dp)
                            )

                            Spacer(modifier = Modifier.width(if (isCompactMini) 8.dp else 12.dp))

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = activeTrack.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = activeTrack.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isWideMini && durationMs > 0L) {
                                        Text(
                                            text = "${formatDurationMs((displayedProgress * durationMs).toLong())} / ${formatDurationMs(durationMs)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = accentColor,
                                            maxLines = 1,
                                            modifier = Modifier.testTag("mini_player_time_label")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showFavoriteAction) {
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleFavorite(track)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("mini_player_favorite")
                        ) {
                            Icon(
                                imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (track.isFavorite) {
                                    accentColor
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .graphicsLayer {
                                scaleX = playScale
                                scaleY = playScale
                            }
                            .clip(CircleShape)
                            .background(accentColor)
                            .border(1.dp, accentColor.copy(alpha = 0.35f), CircleShape)
                            .clickable(
                                interactionSource = playInteractionSource,
                                indication = null,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTogglePlayPause()
                                }
                            )
                            .testTag("mini_player_play_pause"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (miniPlayerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = onAccentColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSkipNext()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mini_player_next")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = stringResource(R.string.cd_next_track),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (showProgressBar) {
                    val canScrub = latestOnSeekTo != null && durationMs > 0L
                    val scrubModifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (style == MiniPlayerStyle.GLASS_PILL) 18.dp else 0.dp)
                        .then(
                            if (canScrub) {
                                Modifier
                                    .semantics {
                                        progressBarRangeInfo = ProgressBarRangeInfo(displayedProgress, 0f..1f)
                                        setProgress { target ->
                                            val clamped = target.coerceIn(0f, 1f)
                                            latestOnSeekTo?.invoke((clamped * durationMs).toLong())
                                            true
                                        }
                                    }
                                    .pointerInput(track.id, durationMs) {
                                        detectTapGestures { offset ->
                                            val w = size.width.coerceAtLeast(1)
                                            val frac = (offset.x / w.toFloat()).coerceIn(0f, 1f)
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnSeekTo?.invoke((frac * durationMs).toLong())
                                        }
                                    }
                                    .pointerInput(track.id, durationMs) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { offset ->
                                                isScrubbingBar = true
                                                val w = size.width.coerceAtLeast(1)
                                                val frac = (offset.x / w.toFloat()).coerceIn(0f, 1f)
                                                scrubBarFraction = frac
                                                lastScrubHapticStep = (frac * 25f).roundToInt()
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            },
                                            onHorizontalDrag = { change, _ ->
                                                change.consume()
                                                val w = size.width.coerceAtLeast(1)
                                                val frac = (change.position.x / w.toFloat()).coerceIn(0f, 1f)
                                                scrubBarFraction = frac
                                                val step = (frac * 25f).roundToInt()
                                                if (step != lastScrubHapticStep) {
                                                    lastScrubHapticStep = step
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            },
                                            onDragEnd = {
                                                isScrubbingBar = false
                                                lastScrubHapticStep = -1
                                                latestOnSeekTo?.invoke((scrubBarFraction * durationMs).toLong())
                                            },
                                            onDragCancel = {
                                                isScrubbingBar = false
                                                lastScrubHapticStep = -1
                                            }
                                        )
                                    }
                            } else {
                                Modifier
                            }
                        )
                        .height(14.dp)
                        .testTag("mini_player_scrub_bar")

                    Box(
                        modifier = scrubModifier,
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        LinearProgressIndicator(
                            progress = { displayedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isScrubbingBar || isWideMini) 4.dp else 3.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = accentColor,
                            trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                    }
                }
            }

            val showGestureCue = (lockedAxis == 1 && abs(dragX) > horizThresholdPx * 0.55f) ||
                (lockedAxis == 2 && dragY < -vertThresholdPx * 0.55f)
            AnimatedVisibility(
                visible = showGestureCue,
                enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(140)),
                exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                val isArmed = (lockedAxis == 1 && abs(dragX) >= horizThresholdPx) ||
                    (lockedAxis == 2 && dragY <= -vertThresholdPx)
                val cueIcon = when {
                    lockedAxis == 2 -> Icons.Filled.KeyboardArrowUp
                    dragX < 0f -> Icons.Filled.SkipNext
                    else -> Icons.Filled.SkipPrevious
                }
                val cueLabel = when {
                    lockedAxis == 2 -> "Open Player"
                    swipeAction == MiniPlayerSwipeAction.SEEK_INTERVAL && dragX < 0f -> "+${seekForwardSeconds}s"
                    swipeAction == MiniPlayerSwipeAction.SEEK_INTERVAL -> "-${seekBackSeconds}s"
                    dragX < 0f -> "Next Track"
                    else -> "Previous"
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isArmed) accentColor else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (isArmed) onAccentColor else MaterialTheme.colorScheme.onSurface,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(cueIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(cueLabel, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

