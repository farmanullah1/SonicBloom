package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ArtworkStageMode
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.DynamicTrackColors
import com.example.data.model.RepeatModeOption
import com.example.data.model.TrackLyrics
import com.example.data.model.WaveformData
import com.example.playback.PlaybackUiState
import com.example.ui.components.ArtworkStageSwitcher
import com.example.ui.components.InteractiveWaveformBar
import com.example.ui.components.LiveSpectrumStage
import com.example.ui.components.LyricsPanel
import com.example.ui.components.SpinningVinylDiscStage
import com.example.ui.components.StereoVuMeterStrip
import com.example.ui.components.StudioErrorBanner
import com.example.ui.components.TrackArtwork
import com.example.ui.components.UpNextInlinePanel
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.contrastOnAccent
import com.example.ui.util.WaveformExtractor
import com.example.ui.util.formatDurationMs
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (AudioTrack) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSpeedDialog: () -> Unit,
    onOpenQueue: () -> Unit,
    onMoreOptions: (AudioTrack) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
    dynamicColors: DynamicTrackColors = DynamicTrackColors(),
    trackLyrics: TrackLyrics? = null,
    onImportLyricsFile: () -> Unit = {},
    onClearLyrics: () -> Unit = {},
    waveform: WaveformData = WaveformData(),
    onAbLoopClick: () -> Unit = {},
    onClearAbLoop: () -> Unit = {},
    keepScreenOn: Boolean = false,
    onToggleKeepScreenOn: () -> Unit = {},
    onOpenDriveMode: () -> Unit = {},
    onNudgeLyricsOffset: (Int) -> Unit = {},
    onResetLyricsOffset: () -> Unit = {},
    onJumpToQueueIndex: (Int) -> Unit = {},
    artworkStageMode: ArtworkStageMode = ArtworkStageMode.COVER,
    onSelectArtworkStageMode: (ArtworkStageMode) -> Unit = {},
    liveAudioMeter: AudioMeterSnapshot = AudioMeterSnapshot(),
    bookmarkCount: Int = 0,
    onOpenBookmarks: () -> Unit = {},
    onOpenLyricsStudio: (() -> Unit)? = null,
    onStartOver: (() -> Unit)? = null,
    onDismissResumePrompt: (() -> Unit)? = null,
    reduceMotion: Boolean = LocalReduceMotion.current
) {
    var isFullBleedStage by remember { mutableStateOf(false) }

    BackHandler {
        if (isFullBleedStage) isFullBleedStage = false else onClose()
    }

    val view = LocalView.current
    DisposableEffect(view, keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    val track = playbackState.currentTrack ?: return
    val duration = playbackState.durationMs.coerceAtLeast(1L)

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var showLyrics by remember { mutableStateOf(false) }
    var tabletSideTab by remember { mutableIntStateOf(0) } // 0 = Lyrics, 1 = Up Next

    val rawLiveFraction = playbackState.positionMs.toFloat() / duration.toFloat()
    val liveFraction = if (rawLiveFraction.isFinite()) rawLiveFraction.coerceIn(0f, 1f) else 0f
    val displayedFraction = if (isScrubbing && scrubFraction.isFinite()) scrubFraction.coerceIn(0f, 1f) else liveFraction
    val displayedPositionMs = (displayedFraction * duration).toLong()

    val pulsePhase = if (reduceMotion || !playbackState.isPlaying) {
        0f
    } else {
        val pulseTransition = rememberInfiniteTransition(label = "bloom_pulse")
        val phase by pulseTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulse_phase"
        )
        phase
    }

    val animatedAccent by animateColorAsState(
        targetValue = dynamicColors.accentColor ?: MaterialTheme.colorScheme.primary,
        animationSpec = tween(450),
        label = "now_playing_accent"
    )
    val animatedSurfaceTint by animateColorAsState(
        targetValue = dynamicColors.surfaceTint ?: MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = tween(450),
        label = "now_playing_tint"
    )
    val onAccentColor = contrastOnAccent(animatedAccent)
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val outlineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val topBackdropColor = animatedSurfaceTint.copy(alpha = 0.52f)
        .compositeOver(MaterialTheme.colorScheme.surfaceContainerLow)

    val dismissThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val flickMinDragPx = with(LocalDensity.current) { 24.dp.toPx() }
    val swipeSkipThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val haptics = LocalHapticFeedback.current
    val latestOnClose by rememberUpdatedState(onClose)
    val latestOnSkipNext by rememberUpdatedState(onSkipNext)
    val latestOnSkipPrevious by rememberUpdatedState(onSkipPrevious)

    val controlsAndArtworkBlock: @Composable (Boolean, Boolean, Boolean) -> Unit = { isTwoPane, isCompactHeight, isNarrowWidth ->
        var headerDragY by remember { mutableFloatStateOf(0f) }
        val animatedHeaderOffsetY by animateFloatAsState(
            targetValue = headerDragY.coerceIn(0f, 180f),
            animationSpec = spring(stiffness = Spring.StiffnessMedium),
            label = "np_header_dismiss_offset"
        )
        val headerGestureModifier = Modifier.pointerInput(Unit) {
            val velocityTracker = VelocityTracker()
            detectVerticalDragGestures(
                onDragStart = {
                    headerDragY = 0f
                    velocityTracker.resetTracking()
                },
                onVerticalDrag = { change, delta ->
                    headerDragY = (headerDragY + delta).coerceAtLeast(0f)
                    velocityTracker.addPosition(change.uptimeMillis, Offset(0f, headerDragY))
                },
                onDragEnd = {
                    val velocityY = velocityTracker.calculateVelocity().y
                    if (headerDragY >= dismissThresholdPx || (velocityY >= 850f && headerDragY >= flickMinDragPx)) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestOnClose()
                    }
                    headerDragY = 0f
                },
                onDragCancel = {
                    headerDragY = 0f
                }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (!reduceMotion && animatedHeaderOffsetY > 0f) {
                        translationY = animatedHeaderOffsetY
                    }
                }
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            AnimatedVisibility(
                visible = !isFullBleedStage,
                enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
                exit = if (reduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(headerGestureModifier)
                        .testTag("now_playing_header"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("now_playing_collapse")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.now_playing_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = animatedAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.album,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onToggleKeepScreenOn,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("np_keep_screen_on_button")
                    ) {
                        Icon(
                            imageVector = if (keepScreenOn) Icons.Filled.LightMode else Icons.Outlined.LightMode,
                            contentDescription = stringResource(R.string.cd_keep_screen_on),
                            tint = if (keepScreenOn) animatedAccent else MaterialTheme.colorScheme.onBackground
                        )
                    }

                    IconButton(
                        onClick = { isFullBleedStage = !isFullBleedStage },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("np_fullscreen_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = stringResource(R.string.cd_stage_fullscreen),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    if (!isTwoPane) {
                        IconButton(
                            onClick = { showLyrics = !showLyrics },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("now_playing_lyrics_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lyrics,
                                contentDescription = stringResource(R.string.cd_lyrics),
                                tint = if (showLyrics) animatedAccent else MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    IconButton(
                        onClick = { onMoreOptions(track) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("now_playing_more")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            if (isFullBleedStage) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { isFullBleedStage = false },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("np_fullscreen_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FullscreenExit,
                            contentDescription = stringResource(R.string.cd_stage_fullscreen),
                            tint = animatedAccent
                        )
                    }
                }
            }

            if (playbackState.errorMessage != null) {
                StudioErrorBanner(
                    message = playbackState.errorMessage,
                    actionLabel = if (playbackState.queue.size > 1) "Skip" else null,
                    onAction = if (playbackState.queue.size > 1) {
                        {
                            onClearError()
                            onSkipNext()
                        }
                    } else null,
                    onDismiss = onClearError
                )
            }

            Spacer(modifier = Modifier.height(if (isCompactHeight) 2.dp else 4.dp))

            if (isTwoPane || !showLyrics) {
                ArtworkStageSwitcher(
                    selectedMode = artworkStageMode,
                    onSelectMode = onSelectArtworkStageMode,
                    modifier = Modifier.fillMaxWidth(0.86f)
                )
                Spacer(modifier = Modifier.height(if (isCompactHeight) 2.dp else 6.dp))
            }

            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val artSize = when {
                    isFullBleedStage && !isCompactHeight -> (maxWidth * 0.84f).coerceIn(210.dp, 340.dp)
                    isCompactHeight -> (maxWidth * 0.30f).coerceIn(84.dp, 124.dp)
                    else -> (maxWidth * 0.66f).coerceIn(176.dp, 264.dp)
                }
                val stageSize = artSize + if (isCompactHeight) 10.dp else 30.dp

                var swipeDragX by remember(track.id) { mutableFloatStateOf(0f) }
                val animatedSwipeX by animateFloatAsState(
                    targetValue = (swipeDragX * 0.35f).coerceIn(-64f, 64f),
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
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
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { isFullBleedStage = !isFullBleedStage }
                                )
                            }
                            .pointerInput(track.id) {
                                detectHorizontalDragGestures(
                                    onDragStart = { swipeDragX = 0f },
                                    onHorizontalDrag = { change, dragAmount ->
                                        swipeDragX += dragAmount
                                        if (kotlin.math.abs(swipeDragX) > 12f) {
                                            change.consume()
                                        }
                                    },
                                    onDragEnd = {
                                        if (swipeDragX <= -swipeSkipThresholdPx) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnSkipNext()
                                        } else if (swipeDragX >= swipeSkipThresholdPx) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnSkipPrevious()
                                        }
                                        swipeDragX = 0f
                                    },
                                    onDragCancel = { swipeDragX = 0f }
                                )
                            }
                            .semantics {
                                onClick(label = toggleFullBleedLabel) {
                                    isFullBleedStage = !isFullBleedStage
                                    true
                                }
                            }
                            .testTag("np_artwork_stage"),
                        contentAlignment = Alignment.Center
                    ) {
                        when (artworkStageMode) {
                            ArtworkStageMode.COVER -> {
                                Box(
                                    modifier = Modifier
                                        .size(stageSize)
                                        .testTag("np_cover_stage"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val center = Offset(size.width / 2f, size.height / 2f)
                                        val baseRadius = size.minDimension * 0.39f
                                        val ringExpansion = if (playbackState.isPlaying) pulsePhase * 26f else 6f
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    animatedAccent.copy(alpha = if (playbackState.isPlaying) 0.22f else 0.12f),
                                                    Color.Transparent
                                                ),
                                                center = center,
                                                radius = size.minDimension * 0.50f
                                            ),
                                            radius = size.minDimension * 0.50f,
                                            center = center
                                        )
                                        drawCircle(
                                            color = animatedAccent.copy(
                                                alpha = if (playbackState.isPlaying) (1f - pulsePhase) * 0.38f else 0.16f
                                            ),
                                            radius = baseRadius + ringExpansion,
                                            center = center,
                                            style = Stroke(width = 3f)
                                        )
                                        drawCircle(
                                            color = secondaryColor.copy(alpha = if (playbackState.isPlaying) 0.22f else 0.08f),
                                            radius = baseRadius + 12f,
                                            center = center,
                                            style = Stroke(width = 2f)
                                        )
                                    }
                                    TrackArtwork(
                                        albumArtUri = track.albumArtUri,
                                        size = artSize,
                                        shape = RoundedCornerShape(24.dp)
                                    )
                                }
                            }
                            ArtworkStageMode.VINYL -> {
                                SpinningVinylDiscStage(
                                    albumArtUri = track.albumArtUri,
                                    isPlaying = playbackState.isPlaying,
                                    accentColor = animatedAccent,
                                    stageSize = stageSize,
                                    artSize = artSize,
                                    reduceMotion = reduceMotion
                                )
                            }
                            ArtworkStageMode.SPECTRUM -> {
                                LiveSpectrumStage(
                                    meter = liveAudioMeter,
                                    isPlaying = playbackState.isPlaying,
                                    accentColor = animatedAccent,
                                    secondaryColor = secondaryColor,
                                    stageSize = stageSize,
                                    reduceMotion = reduceMotion
                                )
                            }
                        }
                    }
                }

                if (isTwoPane) {
                    artworkStage()
                } else {
                    AnimatedContent(
                        targetState = showLyrics,
                        transitionSpec = {
                            fadeIn(tween(240)) togetherWith fadeOut(tween(180))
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
                                    .height(if (isCompactHeight) 168.dp else stageSize),
                                onOpenLyricsStudio = onOpenLyricsStudio
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactHeight) 2.dp else 6.dp))

            StereoVuMeterStrip(
                meter = liveAudioMeter,
                accentColor = animatedAccent,
                secondaryColor = secondaryColor,
                modifier = Modifier.fillMaxWidth(0.92f),
                reduceMotion = reduceMotion
            )

            Spacer(modifier = Modifier.height(if (isCompactHeight) 4.dp else 8.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 2.dp else 6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isCompactHeight) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.border(1.dp, outlineColor, RoundedCornerShape(50))
                        ) {
                            Text(
                                text = track.formatLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = animatedAccent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val routeIcon = when (playbackState.activeRouteInfo.route) {
                        AudioOutputRoute.SPEAKER -> Icons.Filled.Speaker
                        AudioOutputRoute.WIRED -> Icons.Filled.Headphones
                        AudioOutputRoute.BLUETOOTH -> Icons.Filled.Bluetooth
                    }
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenEqualizer)
                            .testTag("np_output_route_badge"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.border(1.dp, outlineColor, RoundedCornerShape(50))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = routeIcon,
                                    contentDescription = stringResource(R.string.cd_output_route),
                                    tint = secondaryColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = playbackState.activeRouteInfo.deviceLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (playbackState.pendingResumePromptTrackId == track.id && onStartOver != null) {
                    Surface(
                        color = animatedAccent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .border(1.dp, animatedAccent.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .testTag("np_resume_prompt_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Replay,
                                contentDescription = null,
                                tint = animatedAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.np_resume_prompt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(
                                onClick = onStartOver,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("np_start_over_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.np_start_over),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = animatedAccent
                                )
                            }
                            if (onDismissResumePrompt != null) {
                                IconButton(
                                    onClick = onDismissResumePrompt,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("np_dismiss_resume_prompt")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.action_dismiss),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = track.title,
                    style = if (isCompactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = if (isCompactHeight) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = track.artist,
                    style = if (isCompactHeight) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(if (isCompactHeight) 4.dp else 12.dp))

            Column(modifier = Modifier.fillMaxWidth()) {
                val loopStartFraction = playbackState.loopStartMs?.let {
                    (it.toFloat() / duration.toFloat()).takeIf { f -> f.isFinite() }?.coerceIn(0f, 1f)
                }
                val loopEndFraction = playbackState.loopEndMs?.let {
                    (it.toFloat() / duration.toFloat()).takeIf { f -> f.isFinite() }?.coerceIn(0f, 1f)
                }
                val resolvedAmplitudes = remember(track.id, waveform.trackId, waveform.amplitudes) {
                    if (waveform.trackId == track.id && waveform.amplitudes.isNotEmpty()) {
                        waveform.amplitudes
                    } else {
                        WaveformExtractor.fallbackAmplitudes(track.id)
                    }
                }

                InteractiveWaveformBar(
                    progress = displayedFraction,
                    trackKey = track.id,
                    amplitudes = resolvedAmplitudes,
                    loopStartFraction = loopStartFraction,
                    loopEndFraction = loopEndFraction,
                    activeColor = animatedAccent,
                    inactiveColor = outlineColor,
                    loopColor = secondaryColor,
                    onScrubStartOrMove = { fraction ->
                        isScrubbing = true
                        scrubFraction = fraction
                    },
                    onScrubEnd = { fraction ->
                        isScrubbing = false
                        onSeekTo((fraction * duration).toLong())
                    }
                )

                Spacer(modifier = Modifier.height(if (isCompactHeight) 2.dp else 4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatDurationMs(displayedPositionMs),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val abLabel = when {
                            playbackState.loopStartMs != null && playbackState.loopEndMs != null ->
                                "A ${formatDurationMs(playbackState.loopStartMs)} – B ${formatDurationMs(playbackState.loopEndMs)}"
                            playbackState.loopStartMs != null ->
                                "A ${formatDurationMs(playbackState.loopStartMs)} • ${stringResource(R.string.ab_loop_set_b)}"
                            else -> stringResource(R.string.ab_loop_idle)
                        }
                        val abActive = playbackState.loopStartMs != null
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onAbLoopClick)
                                .testTag("now_playing_ab_loop_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = if (abActive) animatedAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.border(
                                    1.dp,
                                    if (abActive) animatedAccent else outlineColor,
                                    RoundedCornerShape(50)
                                )
                            ) {
                                Text(
                                    text = abLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (abActive) animatedAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        if (abActive) {
                            IconButton(
                                onClick = onClearAbLoop,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("now_playing_ab_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear A-B loop",
                                    tint = animatedAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = formatDurationMs(playbackState.durationMs),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactHeight) 6.dp else 10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_shuffle")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = stringResource(R.string.cd_shuffle),
                        tint = if (playbackState.shuffleEnabled) animatedAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_previous")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_track),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(
                    onClick = { onSeekRelative(-10_000L) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_rewind_10")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Replay10,
                        contentDescription = stringResource(R.string.cd_rewind_10),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(if (isNarrowWidth) 60.dp else 68.dp)
                        .clip(CircleShape)
                        .background(animatedAccent)
                        .border(1.5.dp, animatedAccent.copy(alpha = 0.45f), CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("now_playing_play_pause"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = onAccentColor,
                        modifier = Modifier.size(if (isNarrowWidth) 30.dp else 34.dp)
                    )
                }

                IconButton(
                    onClick = { onSeekRelative(10_000L) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_forward_10")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Forward10,
                        contentDescription = stringResource(R.string.cd_forward_10),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp)
                    )
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_next")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_repeat")
                ) {
                    val icon = when (playbackState.repeatMode) {
                        RepeatModeOption.ONE -> Icons.Filled.RepeatOne
                        else -> Icons.Filled.Repeat
                    }
                    val tint = when (playbackState.repeatMode) {
                        RepeatModeOption.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> animatedAccent
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = stringResource(R.string.cd_repeat),
                        tint = tint
                    )
                }
            }

            AnimatedVisibility(
                visible = !isFullBleedStage,
                enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
                exit = if (reduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 14.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, outlineColor, RoundedCornerShape(18.dp))
                    ) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = onOpenSpeedDialog,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("now_playing_speed")
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Filled.Speed,
                                        contentDescription = "Playback speed and pitch",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    val formattedSpeed = String.format(Locale.US, "%.2f", playbackState.playbackSpeed)
                                        .trimEnd('0')
                                        .trimEnd('.')
                                    Text(
                                        text = "${formattedSpeed}x",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            IconButton(
                                onClick = onOpenEqualizer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("now_playing_eq")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Equalizer,
                                    contentDescription = stringResource(R.string.cd_equalizer),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            IconButton(
                                onClick = onOpenSleepTimer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("now_playing_sleep")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = stringResource(R.string.cd_sleep_timer),
                                    tint = if (playbackState.sleepTimer.isActive) secondaryColor else MaterialTheme.colorScheme.onSurface
                                )
                            }

                            IconButton(
                                onClick = { onToggleFavorite(track) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("now_playing_favorite")
                            ) {
                                Icon(
                                    imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = stringResource(R.string.cd_favorite),
                                    tint = if (track.isFavorite) animatedAccent else MaterialTheme.colorScheme.onSurface
                                )
                            }

                            IconButton(
                                onClick = onOpenBookmarks,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("np_bookmarks_button")
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = if (bookmarkCount > 0) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = stringResource(R.string.cd_bookmarks),
                                        tint = if (bookmarkCount > 0) animatedAccent else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    if (bookmarkCount > 0) {
                                        Text(
                                            text = bookmarkCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = animatedAccent
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = onOpenDriveMode,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("np_drive_mode_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DirectionsCar,
                                    contentDescription = stringResource(R.string.cd_drive_mode),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            IconButton(
                                onClick = onOpenQueue,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("now_playing_queue")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                    contentDescription = stringResource(R.string.cd_queue),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        topBackdropColor,
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val useTwoPane = maxWidth >= 840.dp
        val isCompactHeight = maxHeight < 580.dp
        val isNarrowWidth = maxWidth < 360.dp
        if (!useTwoPane) {
            Box(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxHeight()
                    .align(Alignment.Center)
                    .padding(
                        horizontal = if (isNarrowWidth) 10.dp else 20.dp,
                        vertical = if (isCompactHeight) 4.dp else 12.dp
                    )
            ) {
                controlsAndArtworkBlock(false, isCompactHeight, isNarrowWidth)
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .testTag("np_tablet_two_pane"),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight()
                ) {
                    controlsAndArtworkBlock(true, isCompactHeight, false)
                }

                Column(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = tabletSideTab == 0,
                            onClick = { tabletSideTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("np_tablet_tab_lyrics")
                        ) {
                            Text(stringResource(R.string.lyrics_label))
                        }
                        SegmentedButton(
                            selected = tabletSideTab == 1,
                            onClick = { tabletSideTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("np_tablet_tab_queue")
                        ) {
                            Text(stringResource(R.string.up_next_label))
                        }
                    }

                    if (tabletSideTab == 0) {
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
                                .weight(1f)
                                .fillMaxWidth(),
                            onOpenLyricsStudio = onOpenLyricsStudio
                        )
                    } else {
                        UpNextInlinePanel(
                            queue = playbackState.queue,
                            currentIndex = playbackState.currentIndex,
                            isPlaying = playbackState.isPlaying,
                            accentColor = animatedAccent,
                            onJumpToIndex = onJumpToQueueIndex,
                            onOpenFullQueue = onOpenQueue,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
