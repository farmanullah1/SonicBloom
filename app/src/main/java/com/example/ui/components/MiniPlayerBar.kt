package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.playback.PlaybackUiState
import com.example.ui.util.formatDurationMs
import kotlin.math.abs

@OptIn(ExperimentalSharedTransitionApi::class)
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
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onSeekTo: ((Long) -> Unit)? = null
) {
    val track = playbackState.currentTrack ?: return
    val durationMs = playbackState.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(0L)
    val progress = if (durationMs > 0L) {
        (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val accentColor by animateColorAsState(
        targetValue = dynamicColors.accentColor ?: MaterialTheme.colorScheme.primary,
        animationSpec = tween(450),
        label = "mini_accent"
    )
    val baseContainer = MaterialTheme.colorScheme.surfaceContainerHigh
    val targetSurface = dynamicColors.surfaceTint?.copy(alpha = 0.24f)?.compositeOver(baseContainer)
        ?: baseContainer
    val surfaceColor by animateColorAsState(
        targetValue = targetSurface,
        animationSpec = tween(450),
        label = "mini_surface"
    )

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val horizThresholdPx = with(density) { 64.dp.toPx() }
    val vertThresholdPx = with(density) { 48.dp.toPx() }
    val axisLockPx = with(density) { 10.dp.toPx() }

    var dragX by remember(track.id) { mutableFloatStateOf(0f) }
    var dragY by remember(track.id) { mutableFloatStateOf(0f) }
    var lockedAxis by remember(track.id) { mutableStateOf<Int>(0) } // 0=none, 1=horiz, 2=vert

    val latestOnOpen by rememberUpdatedState(onOpenNowPlaying)
    val latestOnNext by rememberUpdatedState(onSkipNext)
    val latestOnPrev by rememberUpdatedState(onSkipPrevious)
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)
    var isScrubbingBar by remember(track.id) { mutableStateOf(false) }
    var scrubBarFraction by remember(track.id) { mutableFloatStateOf(progress) }
    val displayedProgress = if (isScrubbingBar) scrubBarFraction else progress

    val containerBoundsModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "np_container"),
                animatedVisibilityScope = animatedVisibilityScope,
                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds
            )
        }
    } else Modifier

    val artworkSharedModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                state = rememberSharedContentState(key = "np_artwork"),
                animatedVisibilityScope = animatedVisibilityScope
            )
        }
    } else Modifier

    Surface(
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        color = surfaceColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .then(containerBoundsModifier)
            .graphicsLayer {
                translationX = (dragX * 0.45f).coerceIn(-48f, 48f)
                translationY = (dragY * 0.35f).coerceIn(-36f, 12f)
            }
            .border(
                width = 1.dp,
                color = accentColor.copy(alpha = 0.35f),
                shape = RoundedCornerShape(18.dp)
            )
            .clip(RoundedCornerShape(18.dp))
            .pointerInput(track.id) {
                detectDragGestures(
                    onDragStart = {
                        dragX = 0f
                        dragY = 0f
                        lockedAxis = 0
                    },
                    onDrag = { change, dragAmount ->
                        dragX += dragAmount.x
                        dragY += dragAmount.y
                        if (lockedAxis == 0) {
                            if (abs(dragX) > axisLockPx && abs(dragX) >= abs(dragY)) {
                                lockedAxis = 1
                            } else if (abs(dragY) > axisLockPx) {
                                lockedAxis = 2
                            }
                        }
                        if (lockedAxis != 0) {
                            change.consume()
                        }
                    },
                    onDragEnd = {
                        when {
                            lockedAxis == 2 && dragY <= -vertThresholdPx -> {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                latestOnOpen()
                            }
                            lockedAxis == 1 && dragX <= -horizThresholdPx -> {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestOnNext()
                            }
                            lockedAxis == 1 && dragX >= horizThresholdPx -> {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestOnPrev()
                            }
                        }
                        dragX = 0f
                        dragY = 0f
                        lockedAxis = 0
                    },
                    onDragCancel = {
                        dragX = 0f
                        dragY = 0f
                        lockedAxis = 0
                    }
                )
            }
            .clickable(onClick = onOpenNowPlaying)
            .testTag("mini_player_bar")
    ) {
        BoxWithConstraints {
            val isWideMini = maxWidth >= 500.dp
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtwork(
                        albumArtUri = track.albumArtUri,
                        size = 44.dp,
                        shape = RoundedCornerShape(10.dp),
                        modifier = artworkSharedModifier
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = track.title,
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
                                text = track.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isWideMini && durationMs > 0L) {
                                Text(
                                    text = "${formatDurationMs((displayedProgress * durationMs).toLong())} / ${formatDurationMs(durationMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                    maxLines = 1,
                                    modifier = Modifier.testTag("mini_player_time_label")
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { onToggleFavorite(track) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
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

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("mini_player_play_pause"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mini_player_next")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = stringResource(R.string.cd_next_track),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                val canScrub = latestOnSeekTo != null && durationMs > 0L
                val scrubModifier = Modifier
                    .fillMaxWidth()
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
                                        latestOnSeekTo?.invoke((frac * durationMs).toLong())
                                    }
                                }
                                .pointerInput(track.id, durationMs) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { offset ->
                                            isScrubbingBar = true
                                            val w = size.width.coerceAtLeast(1)
                                            scrubBarFraction = (offset.x / w.toFloat()).coerceIn(0f, 1f)
                                        },
                                        onHorizontalDrag = { change, _ ->
                                            change.consume()
                                            val w = size.width.coerceAtLeast(1)
                                            scrubBarFraction = (change.position.x / w.toFloat()).coerceIn(0f, 1f)
                                        },
                                        onDragEnd = {
                                            isScrubbingBar = false
                                            latestOnSeekTo?.invoke((scrubBarFraction * durationMs).toLong())
                                        },
                                        onDragCancel = {
                                            isScrubbingBar = false
                                        }
                                    )
                                }
                        } else {
                            Modifier
                        }
                    )
                    .padding(top = if (isWideMini) 4.dp else 2.dp)
                    .testTag("mini_player_scrub_bar")

                Box(modifier = scrubModifier) {
                    LinearProgressIndicator(
                        progress = { displayedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isScrubbingBar || isWideMini) 4.dp else 3.dp),
                        color = accentColor,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }

            val showGestureCue = (lockedAxis == 1 && abs(dragX) > horizThresholdPx * 0.55f) ||
                (lockedAxis == 2 && dragY < -vertThresholdPx * 0.55f)
            AnimatedVisibility(
                visible = showGestureCue,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                val cueIcon = when {
                    lockedAxis == 2 -> Icons.Filled.KeyboardArrowUp
                    dragX < 0f -> Icons.Filled.SkipNext
                    else -> Icons.Filled.SkipPrevious
                }
                val cueLabel = when {
                    lockedAxis == 2 -> "Open Player"
                    dragX < 0f -> "Next Track"
                    else -> "Previous"
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accentColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 4.dp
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
