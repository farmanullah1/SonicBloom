package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ArtworkStageMode
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioTrack
import com.example.data.model.CrossfadePreviewState
import com.example.data.model.DynamicTrackColors
import com.example.data.model.LyricsStylingConfig
import com.example.data.model.SeekBarStyle
import com.example.data.model.TrackBookmark
import com.example.data.model.TrackLyrics
import com.example.data.model.VisualizerStyle
import com.example.data.model.WaveformData
import com.example.playback.PlaybackUiState
import com.example.ui.components.ArtworkStageSwitcher
import com.example.ui.components.BlurredArtworkBackdrop
import com.example.ui.components.NowPlayingVisualizerStrip
import com.example.ui.components.StereoVuMeterStrip
import com.example.data.model.NowPlayingLayoutPreset
import com.example.ui.theme.LocalCustomizations
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.contrastOnAccent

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
    reduceMotion: Boolean = LocalReduceMotion.current,
    crossfadePreview: CrossfadePreviewState? = null,
    ambientGlowIntensity: Float = 1.0f,
    seekBarStyle: SeekBarStyle = SeekBarStyle.WAVEFORM_BARS,
    visualizerStyle: VisualizerStyle = VisualizerStyle.OFF,
    lyricsStyling: LyricsStylingConfig = LyricsStylingConfig(),
    seekBackSeconds: Int = 10,
    seekForwardSeconds: Int = 10,
    artworkSwipeEnabled: Boolean = true,
    doubleTapSeekEnabled: Boolean = true,
    bookmarks: List<TrackBookmark> = emptyList(),
    activeThemeOverrideLabel: String? = null,
    savedLoopCount: Int = 0,
    onOpenSavedAbLoops: (() -> Unit)? = null,
    onShareLyricQuote: ((String) -> Unit)? = null,
    onOpenSignalChain: (() -> Unit)? = null,
    onOpenBedsideClock: (() -> Unit)? = null,
    preampGainDb: Float = 0f,
    onAutoTrimPreamp: (() -> Unit)? = null
) {
    var isFullBleedStage by remember { mutableStateOf(false) }
    val custom = LocalCustomizations.current
    val npPreset = custom.nowPlayingLayoutPreset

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
    val haptics = LocalHapticFeedback.current
    val latestOnClose by rememberUpdatedState(onClose)

    val meterEnergy = if (playbackState.isPlaying && !reduceMotion) {
        ((liveAudioMeter.leftLevel + liveAudioMeter.rightLevel) * 0.5f)
            .takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    } else {
        0f
    }
    val safeGlowScale = ambientGlowIntensity.takeIf { it.isFinite() }?.coerceIn(0f, 1.5f) ?: 1.0f
    val ambientGlowStrength by animateFloatAsState(
        targetValue = (if (playbackState.isPlaying) 0.24f + meterEnergy * 0.14f else 0.14f) * safeGlowScale,
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "np_ambient_glow"
    )

    var headerDragY by remember { mutableFloatStateOf(0f) }
    var dismissHapticFired by remember { mutableStateOf(false) }
    val animatedHeaderOffsetY by animateFloatAsState(
        targetValue = if (reduceMotion) 0f else headerDragY.coerceIn(0f, 220f),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
        label = "np_header_dismiss_offset"
    )
    val dismissDragFraction = (animatedHeaderOffsetY / dismissThresholdPx.coerceAtLeast(1f)).coerceIn(0f, 1f)

    val headerGestureModifier = Modifier.pointerInput(dismissThresholdPx) {
        val velocityTracker = VelocityTracker()
        detectVerticalDragGestures(
            onDragStart = {
                headerDragY = 0f
                dismissHapticFired = false
                velocityTracker.resetTracking()
            },
            onVerticalDrag = { change, delta ->
                headerDragY = (headerDragY + delta).coerceAtLeast(0f)
                velocityTracker.addPosition(change.uptimeMillis, Offset(0f, headerDragY))
                if (headerDragY >= dismissThresholdPx && !dismissHapticFired) {
                    dismissHapticFired = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                } else if (headerDragY < dismissThresholdPx) {
                    dismissHapticFired = false
                }
            },
            onDragEnd = {
                val velocityY = velocityTracker.calculateVelocity().y
                if (headerDragY >= dismissThresholdPx || (velocityY >= 850f && headerDragY >= flickMinDragPx)) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    latestOnClose()
                }
                headerDragY = 0f
                dismissHapticFired = false
            },
            onDragCancel = {
                headerDragY = 0f
                dismissHapticFired = false
            }
        )
    }

    val renderHeader: @Composable (Boolean) -> Unit = { isTwoPaneMode ->
        NowPlayingHeaderBar(
            track = track,
            playbackState = playbackState,
            animatedAccent = animatedAccent,
            isTwoPaneMode = isTwoPaneMode,
            isFullBleedStage = isFullBleedStage,
            keepScreenOn = keepScreenOn,
            showLyrics = showLyrics,
            reduceMotion = reduceMotion,
            headerGestureModifier = headerGestureModifier,
            onClose = onClose,
            onToggleKeepScreenOn = onToggleKeepScreenOn,
            onToggleFullBleed = { isFullBleedStage = !isFullBleedStage },
            onExitFullBleed = { isFullBleedStage = false },
            onToggleLyrics = { showLyrics = !showLyrics },
            onMoreOptions = onMoreOptions,
            onClearError = onClearError,
            onSkipNext = onSkipNext,
            activeThemeOverrideLabel = activeThemeOverrideLabel,
            liveMeter = liveAudioMeter,
            onOpenBedsideClock = onOpenBedsideClock
        )
    }

    val renderStage: @Composable (Boolean, Boolean) -> Unit = { isTwoPaneMode, isCompactStage ->
        NowPlayingStageContent(
            track = track,
            isPlaying = playbackState.isPlaying,
            artworkStageMode = artworkStageMode,
            liveAudioMeter = liveAudioMeter,
            pulsePhase = pulsePhase,
            animatedAccent = animatedAccent,
            secondaryColor = secondaryColor,
            isFullBleedStage = isFullBleedStage,
            isTwoPaneMode = isTwoPaneMode,
            isCompactStage = isCompactStage,
            showLyrics = showLyrics,
            reduceMotion = reduceMotion,
            trackLyrics = trackLyrics,
            displayedPositionMs = displayedPositionMs,
            onToggleFullBleed = { isFullBleedStage = !isFullBleedStage },
            onSkipNext = onSkipNext,
            onSkipPrevious = onSkipPrevious,
            onClose = onClose,
            onHeaderDragUpdate = { headerDragY = it },
            onHeaderDragReset = { headerDragY = 0f },
            onSeekTo = onSeekTo,
            onImportLyricsFile = onImportLyricsFile,
            onClearLyrics = onClearLyrics,
            onNudgeLyricsOffset = onNudgeLyricsOffset,
            onResetLyricsOffset = onResetLyricsOffset,
            onOpenLyricsStudio = onOpenLyricsStudio,
            lyricsStyling = lyricsStyling,
            artworkSwipeEnabled = artworkSwipeEnabled,
            doubleTapSeekEnabled = doubleTapSeekEnabled,
            seekBackSeconds = seekBackSeconds,
            seekForwardSeconds = seekForwardSeconds,
            onSeekRelative = onSeekRelative,
            onShareLyricQuote = onShareLyricQuote,
            onToggleLyrics = { showLyrics = !showLyrics },
            onTogglePlayPause = onTogglePlayPause,
            onQuickPeek = { onMoreOptions(track) },
            onToggleFavorite = { onToggleFavorite(track) }
        )
    }

    val renderTransport: @Composable (Boolean, Boolean) -> Unit = { isCompactHeight, isNarrowWidth ->
        NowPlayingTransportControls(
            track = track,
            playbackState = playbackState,
            duration = duration,
            displayedFraction = displayedFraction,
            displayedPositionMs = displayedPositionMs,
            waveform = waveform,
            animatedAccent = animatedAccent,
            onAccentColor = onAccentColor,
            secondaryColor = secondaryColor,
            outlineColor = outlineColor,
            isCompactHeight = isCompactHeight,
            isNarrowWidth = isNarrowWidth,
            isFullBleedStage = isFullBleedStage,
            bookmarkCount = bookmarkCount,
            reduceMotion = reduceMotion,
            onScrubStartOrMove = { fraction ->
                isScrubbing = true
                scrubFraction = fraction
            },
            onScrubEnd = { fraction ->
                isScrubbing = false
                onSeekTo((fraction * duration).toLong())
            },
            onAbLoopClick = onAbLoopClick,
            onClearAbLoop = onClearAbLoop,
            onToggleShuffle = onToggleShuffle,
            onSkipPrevious = onSkipPrevious,
            onSeekRelative = onSeekRelative,
            onTogglePlayPause = onTogglePlayPause,
            onSkipNext = onSkipNext,
            onCycleRepeat = onCycleRepeat,
            onOpenSpeedDialog = onOpenSpeedDialog,
            onOpenEqualizer = onOpenEqualizer,
            onOpenSleepTimer = onOpenSleepTimer,
            onToggleFavorite = onToggleFavorite,
            onOpenBookmarks = onOpenBookmarks,
            onOpenDriveMode = onOpenDriveMode,
            onOpenQueue = onOpenQueue,
            onStartOver = onStartOver,
            onDismissResumePrompt = onDismissResumePrompt,
            crossfadePreview = crossfadePreview,
            seekBarStyle = seekBarStyle,
            seekBackSeconds = seekBackSeconds,
            seekForwardSeconds = seekForwardSeconds,
            bookmarks = bookmarks,
            onSeekTo = onSeekTo,
            savedLoopCount = savedLoopCount,
            onOpenSavedAbLoops = onOpenSavedAbLoops
        )
    }

    val controlsAndArtworkBlock: @Composable (Boolean, Boolean, Boolean) -> Unit = { isTwoPane, isCompactHeight, isNarrowWidth ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            renderHeader(isTwoPane)
            val compactLayout = isCompactHeight || npPreset == NowPlayingLayoutPreset.COMPACT
            Spacer(modifier = Modifier.height(if (compactLayout) 0.dp else 4.dp))
            if ((isTwoPane || !showLyrics) && npPreset != NowPlayingLayoutPreset.MINIMAL) {
                ArtworkStageSwitcher(
                    selectedMode = artworkStageMode,
                    onSelectMode = onSelectArtworkStageMode,
                    modifier = Modifier.fillMaxWidth(0.86f)
                )
                Spacer(modifier = Modifier.height(if (compactLayout) 2.dp else 6.dp))
            }
            renderStage(isTwoPane, compactLayout)
            Spacer(modifier = Modifier.height(if (compactLayout) 2.dp else 6.dp))
            if (visualizerStyle != VisualizerStyle.OFF && npPreset != NowPlayingLayoutPreset.MINIMAL) {
                NowPlayingVisualizerStrip(
                    style = visualizerStyle,
                    meter = liveAudioMeter,
                    isPlaying = playbackState.isPlaying,
                    accentColor = animatedAccent,
                    secondaryColor = secondaryColor,
                    reduceMotion = reduceMotion,
                    modifier = Modifier.fillMaxWidth(0.92f)
                )
                Spacer(modifier = Modifier.height(if (compactLayout) 2.dp else 4.dp))
            }
            if (onAutoTrimPreamp != null) {
                com.example.ui.components.ClippingAlertBanner(
                    meter = liveAudioMeter,
                    currentPreampDb = preampGainDb,
                    onAutoTrimPreamp = onAutoTrimPreamp,
                    modifier = Modifier.fillMaxWidth(0.92f)
                )
            }
            if (npPreset != NowPlayingLayoutPreset.MINIMAL) {
                Row(
                    modifier = Modifier.fillMaxWidth(0.92f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StereoVuMeterStrip(
                        meter = liveAudioMeter,
                        accentColor = animatedAccent,
                        secondaryColor = secondaryColor,
                        modifier = Modifier.weight(1f),
                        reduceMotion = reduceMotion
                    )
                    if (onOpenSignalChain != null && com.example.data.model.NpActionKey.SIGNAL_CHAIN.name in custom.visibleNpActions) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(
                                    onClickLabel = "Inspect audio signal chain",
                                    onClick = onOpenSignalChain
                                )
                                .testTag("np_signal_chain_badge_button")
                        ) {
                            com.example.ui.components.LivePeakHeadroomBadge(meter = liveAudioMeter)
                        }
                    } else if (com.example.data.model.NpActionKey.SIGNAL_CHAIN.name in custom.visibleNpActions) {
                        com.example.ui.components.LivePeakHeadroomBadge(meter = liveAudioMeter)
                    }
                }
            }
            Spacer(modifier = Modifier.height(if (compactLayout) 2.dp else 8.dp))
            renderTransport(compactLayout, isNarrowWidth)
        }
    }

    val isAmoledBlack = MaterialTheme.colorScheme.background == Color.Black
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                if (!reduceMotion && animatedHeaderOffsetY > 0f) {
                    translationY = animatedHeaderOffsetY
                    val scale = 1f - (dismissDragFraction * 0.04f)
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - (dismissDragFraction * 0.14f)
                }
            }
    ) {
        BlurredArtworkBackdrop(
            albumArtUri = track.albumArtUri,
            surfaceTint = topBackdropColor,
            accentColor = animatedAccent,
            ambientGlowStrength = ambientGlowStrength,
            isAmoledBlack = isAmoledBlack,
            reduceMotion = reduceMotion
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
        val useTwoPane = maxWidth >= 840.dp
        val useCompactLandscape = maxWidth >= 560.dp && maxHeight < 560.dp && !useTwoPane
        val isCompactHeight = maxHeight < 580.dp
        val isNarrowWidth = maxWidth < 360.dp

        when {
            useTwoPane -> {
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

                    NowPlayingTabletSidePane(
                        tabletSideTab = tabletSideTab, onSelectTab = { tabletSideTab = it },
                        trackLyrics = trackLyrics, displayedPositionMs = displayedPositionMs,
                        playbackState = playbackState, animatedAccent = animatedAccent,
                        onSeekTo = onSeekTo, onImportLyricsFile = onImportLyricsFile,
                        onClearLyrics = onClearLyrics, onNudgeLyricsOffset = onNudgeLyricsOffset,
                        onResetLyricsOffset = onResetLyricsOffset, onOpenLyricsStudio = onOpenLyricsStudio,
                        onJumpToQueueIndex = onJumpToQueueIndex, onOpenQueue = onOpenQueue,
                        modifier = Modifier.weight(0.46f),
                        lyricsStyling = lyricsStyling,
                        onShareLyricQuote = onShareLyricQuote
                    )
                }
            }
            useCompactLandscape -> {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp).testTag("np_compact_landscape"),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(0.42f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        if (!showLyrics) {
                            ArtworkStageSwitcher(artworkStageMode, onSelectArtworkStageMode, Modifier.fillMaxWidth())
                        }
                        renderStage(false, true)
                        StereoVuMeterStrip(liveAudioMeter, animatedAccent, secondaryColor, Modifier.fillMaxWidth(), reduceMotion)
                    }
                    Column(
                        modifier = Modifier.weight(0.58f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        renderHeader(false)
                        renderTransport(true, false)
                    }
                }
            }
            else -> {
                Box(
                    modifier = Modifier.widthIn(max = 560.dp).fillMaxHeight().align(Alignment.Center)
                        .padding(horizontal = if (isNarrowWidth) 10.dp else 20.dp, vertical = if (isCompactHeight) 4.dp else 12.dp)
                ) {
                    controlsAndArtworkBlock(false, isCompactHeight, isNarrowWidth)
                }
            }
        }
        }
    }
}

