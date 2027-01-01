package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.DynamicTrackColors
import com.example.data.model.MiniPlayerArtworkShape
import com.example.data.model.MiniPlayerButtonKey
import com.example.data.model.MiniPlayerDockPosition
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.MiniPlayerSwipeAction
import com.example.data.model.defaultMiniPlayerButtons
import com.example.playback.MiniPlayerState
import com.example.playback.PlaybackUiState
import com.example.ui.theme.LocalBorderThicknessDp
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.contrastOnAccent
import com.example.ui.util.formatDurationMs
import kotlin.math.abs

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
    style: MiniPlayerStyle = MiniPlayerStyle.GLASS_PILL,
    showProgressBar: Boolean = true,
    showFavoriteAction: Boolean = true,
    swipeAction: MiniPlayerSwipeAction = MiniPlayerSwipeAction.SKIP_TRACK,
    seekBackSeconds: Int = 10,
    seekForwardSeconds: Int = 10,
    dockPosition: MiniPlayerDockPosition = MiniPlayerDockPosition.ABOVE_TABS,
    artworkShapeStyle: MiniPlayerArtworkShape = MiniPlayerArtworkShape.CIRCLE,
    glassOpacityOverride: Float? = null,
    visibleButtons: Set<String> = defaultMiniPlayerButtons(),
    onOpenQueue: (() -> Unit)? = null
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
        seekForwardSeconds = seekForwardSeconds,
        dockPosition = dockPosition,
        artworkShapeStyle = artworkShapeStyle,
        glassOpacityOverride = glassOpacityOverride,
        visibleButtons = visibleButtons,
        onOpenQueue = onOpenQueue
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
    style: MiniPlayerStyle = MiniPlayerStyle.GLASS_PILL,
    showProgressBar: Boolean = true,
    showFavoriteAction: Boolean = true,
    swipeAction: MiniPlayerSwipeAction = MiniPlayerSwipeAction.SKIP_TRACK,
    seekBackSeconds: Int = 10,
    seekForwardSeconds: Int = 10,
    dockPosition: MiniPlayerDockPosition = MiniPlayerDockPosition.ABOVE_TABS,
    artworkShapeStyle: MiniPlayerArtworkShape = MiniPlayerArtworkShape.CIRCLE,
    glassOpacityOverride: Float? = null,
    visibleButtons: Set<String> = defaultMiniPlayerButtons(),
    onOpenQueue: (() -> Unit)? = null
) {
    val track = miniPlayerState.currentTrack ?: return
    val durationMs = miniPlayerState.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(0L)
    val rawProgress = if (durationMs > 0L) miniPlayerState.positionMs.toFloat() / durationMs.toFloat() else 0f
    val progress = if (rawProgress.isFinite()) rawProgress.coerceIn(0f, 1f) else 0f

    val accentColor by animateColorAsState(
        targetValue = dynamicColors.accentColor ?: MaterialTheme.colorScheme.primary,
        animationSpec = tween(if (reduceMotion) 0 else 450),
        label = "mini_accent"
    )
    val onAccentColor = contrastOnAccent(accentColor)
    val baseContainer = MaterialTheme.colorScheme.surfaceContainerHigh
    val targetSurface = dynamicColors.surfaceTint?.copy(alpha = 0.24f)?.compositeOver(baseContainer) ?: baseContainer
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
    var lockedAxis by remember(track.id) { mutableIntStateOf(0) }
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
        MiniPlayerStyle.STANDARD -> RoundedCornerShape(22.dp)
        MiniPlayerStyle.COMPACT -> RoundedCornerShape(16.dp)
        MiniPlayerStyle.GLASS_PILL -> RoundedCornerShape(999.dp)
    }
    val verticalOuterPadding = if (style == MiniPlayerStyle.COMPACT) 4.dp else 6.dp
    val rowVerticalPadding = if (style == MiniPlayerStyle.COMPACT) 4.dp else 7.dp
    val artworkSize = if (style == MiniPlayerStyle.COMPACT) 36.dp else 44.dp
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glassAlpha = glassOpacityOverride?.coerceIn(0.45f, 1.0f) ?: when (style) {
        MiniPlayerStyle.GLASS_PILL -> if (isDarkTheme) 0.78f else 0.84f
        else -> if (isDarkTheme) 0.90f else 0.94f
    }
    val horizontalOuterPadding = when (dockPosition) {
        MiniPlayerDockPosition.FLOATING_EDGE -> 24.dp
        else -> 16.dp
    }

    Surface(
        shape = containerShape,
        tonalElevation = 0.dp,
        shadowElevation = when (style) {
            MiniPlayerStyle.COMPACT -> 6.dp
            MiniPlayerStyle.GLASS_PILL -> if (isDarkTheme) 14.dp else 10.dp
            MiniPlayerStyle.STANDARD -> 8.dp
        },
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 580.dp)
            .padding(horizontal = horizontalOuterPadding, vertical = verticalOuterPadding)
            .graphicsLayer {
                translationX = animatedDragX
                translationY = animatedDragY
            }
            .liquidGlassSurface(
                shape = containerShape,
                isDark = isDarkTheme,
                baseColor = surfaceColor,
                surfaceAlpha = glassAlpha,
                accentColor = accentColor,
                accentRimAlpha = if (miniPlayerState.isPlaying) 0.34f else if (style == MiniPlayerStyle.GLASS_PILL) 0.14f else 0.16f,
                strokeWidth = LocalBorderThicknessDp.current.dp
            )
            .clip(containerShape)
            .pointerInput(track.id, swipeAction) {
                detectDragGestures(
                    onDragStart = {
                        dragX = 0f; dragY = 0f; lockedAxis = 0; thresholdHapticFired = false
                    },
                    onDrag = { change, dragAmount ->
                        dragX += dragAmount.x
                        dragY += dragAmount.y
                        if (lockedAxis == 0) {
                            if (abs(dragX) > axisLockPx && abs(dragX) >= abs(dragY)) {
                                if (latestSwipeAction != MiniPlayerSwipeAction.DISABLED) lockedAxis = 1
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
                            lockedAxis == 1 && dragX <= -horizThresholdPx -> when (latestSwipeAction) {
                                MiniPlayerSwipeAction.SKIP_TRACK -> latestOnNext()
                                MiniPlayerSwipeAction.SEEK_INTERVAL ->
                                    latestOnSeekRelative?.invoke(latestSeekForwardSec * 1000L)
                                        ?: latestOnSeekTo?.invoke((miniPlayerState.positionMs + latestSeekForwardSec * 1000L).coerceAtMost(durationMs))
                                MiniPlayerSwipeAction.DISABLED -> Unit
                            }
                            lockedAxis == 1 && dragX >= horizThresholdPx -> when (latestSwipeAction) {
                                MiniPlayerSwipeAction.SKIP_TRACK -> latestOnPrev()
                                MiniPlayerSwipeAction.SEEK_INTERVAL ->
                                    latestOnSeekRelative?.invoke(-latestSeekBackSec * 1000L)
                                        ?: latestOnSeekTo?.invoke((miniPlayerState.positionMs - latestSeekBackSec * 1000L).coerceAtLeast(0L))
                                MiniPlayerSwipeAction.DISABLED -> Unit
                            }
                        }
                        dragX = 0f; dragY = 0f; lockedAxis = 0; thresholdHapticFired = false
                    },
                    onDragCancel = {
                        dragX = 0f; dragY = 0f; lockedAxis = 0; thresholdHapticFired = false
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
                        colors = listOf(accentColor.copy(alpha = if (miniPlayerState.isPlaying) 0.16f else 0.08f), Color.Transparent),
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
                            if (reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                            else (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220)) + slideInVertically { it / 5 }) togetherWith
                                (fadeOut(tween(160)) + slideOutVertically { -it / 5 })
                        },
                        label = "mini_track_switch",
                        modifier = Modifier.weight(1f)
                    ) { activeTrack ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            val resolvedArtShape = when (artworkShapeStyle) {
                                MiniPlayerArtworkShape.CIRCLE, MiniPlayerArtworkShape.VINYL_DISC -> CircleShape
                                MiniPlayerArtworkShape.SQUARE -> RoundedCornerShape(4.dp)
                                MiniPlayerArtworkShape.SQUIRCLE -> RoundedCornerShape(12.dp)
                            }
                            Box(contentAlignment = Alignment.Center) {
                                TrackArtwork(
                                    albumArtUri = activeTrack.albumArtUri,
                                    size = artworkSize,
                                    shape = resolvedArtShape
                                )
                                if (artworkShapeStyle == MiniPlayerArtworkShape.VINYL_DISC) {
                                    Box(
                                        modifier = Modifier
                                            .size(artworkSize)
                                            .border(2.dp, Color.Black.copy(alpha = 0.65f), CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface)
                                            .border(1.dp, accentColor, CircleShape)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(if (isCompactMini) 8.dp else 12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = activeTrack.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

                    if (MiniPlayerButtonKey.PREV.name in visibleButtons) {
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSkipPrevious()
                            },
                            modifier = Modifier.size(48.dp).testTag("mini_player_prev")
                        ) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.cd_previous_track), tint = MaterialTheme.colorScheme.onSurface)
                        }
                    }

                    if (showFavoriteAction && MiniPlayerButtonKey.FAVORITE.name in visibleButtons) {
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleFavorite(track)
                            },
                            modifier = Modifier.size(48.dp).testTag("mini_player_favorite")
                        ) {
                            Icon(
                                imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (track.isFavorite) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .graphicsLayer { scaleX = playScale; scaleY = playScale }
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

                    if (MiniPlayerButtonKey.NEXT.name in visibleButtons) {
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSkipNext()
                            },
                            modifier = Modifier.size(48.dp).testTag("mini_player_next")
                        ) {
                            Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.cd_next_track), tint = MaterialTheme.colorScheme.onSurface)
                        }
                    }

                    if (MiniPlayerButtonKey.QUEUE.name in visibleButtons && onOpenQueue != null) {
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenQueue()
                            },
                            modifier = Modifier.size(48.dp).testTag("mini_player_queue")
                        ) {
                            Icon(Icons.Filled.QueueMusic, contentDescription = "Open queue", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                if (showProgressBar) {
                    MiniPlayerScrubBar(
                        trackId = track.id,
                        durationMs = durationMs,
                        displayedProgress = displayedProgress,
                        isScrubbingBar = isScrubbingBar,
                        isWideMini = isWideMini,
                        style = style,
                        accentColor = accentColor,
                        canScrub = latestOnSeekTo != null && durationMs > 0L,
                        onSeekTo = latestOnSeekTo,
                        onScrubStart = { frac, step ->
                            isScrubbingBar = true; scrubBarFraction = frac; lastScrubHapticStep = step
                        },
                        onScrubChange = { frac, step ->
                            scrubBarFraction = frac
                            if (step != lastScrubHapticStep) {
                                lastScrubHapticStep = step
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onScrubEnd = {
                            isScrubbingBar = false; lastScrubHapticStep = -1
                            latestOnSeekTo?.invoke((scrubBarFraction * durationMs).toLong())
                        },
                        onScrubCancel = { isScrubbingBar = false; lastScrubHapticStep = -1 }
                    )
                }
            }

            MiniPlayerGestureCueOverlay(
                lockedAxis = lockedAxis,
                dragX = dragX,
                dragY = dragY,
                horizThresholdPx = horizThresholdPx,
                vertThresholdPx = vertThresholdPx,
                swipeAction = swipeAction,
                seekForwardSeconds = seekForwardSeconds,
                seekBackSeconds = seekBackSeconds,
                accentColor = accentColor,
                onAccentColor = onAccentColor,
                reduceMotion = reduceMotion,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
