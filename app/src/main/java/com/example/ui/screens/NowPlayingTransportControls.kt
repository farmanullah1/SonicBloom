package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Replay30
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.CrossfadePreviewState
import com.example.data.model.RepeatModeOption
import com.example.data.model.SeekBarStyle
import com.example.data.model.TrackBookmark
import com.example.data.model.WaveformData
import com.example.data.model.resolveActiveChapter
import com.example.playback.PlaybackUiState
import com.example.ui.components.AudiobookChapterBar
import com.example.ui.components.InteractiveWaveformBar
import androidx.compose.ui.graphics.luminance
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import com.example.data.model.NpActionKey
import com.example.data.model.PlayIconStyle
import com.example.ui.components.liquidGlassSurface
import com.example.ui.theme.LocalCustomizations
import android.content.Context
import android.media.AudioManager
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.TimeDisplayMode
import com.example.ui.theme.LocalStudioExt
import com.example.ui.theme.StudioHapticKind
import com.example.ui.theme.performStudioHaptic
import com.example.ui.theme.shapeForTransportButton
import com.example.ui.util.WaveformExtractor
import com.example.ui.util.formatDurationMs

@Composable
internal fun NowPlayingTransportControls(
    track: AudioTrack,
    playbackState: PlaybackUiState,
    duration: Long,
    displayedFraction: Float,
    displayedPositionMs: Long,
    waveform: WaveformData,
    animatedAccent: Color,
    onAccentColor: Color,
    secondaryColor: Color,
    outlineColor: Color,
    isCompactHeight: Boolean,
    isNarrowWidth: Boolean,
    isFullBleedStage: Boolean,
    bookmarkCount: Int,
    reduceMotion: Boolean,
    onScrubStartOrMove: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit,
    onAbLoopClick: () -> Unit,
    onClearAbLoop: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekRelative: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenSpeedDialog: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onToggleFavorite: (AudioTrack) -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenDriveMode: () -> Unit,
    onOpenQueue: () -> Unit,
    onStartOver: (() -> Unit)?,
    onDismissResumePrompt: (() -> Unit)?,
    crossfadePreview: CrossfadePreviewState? = null,
    seekBarStyle: SeekBarStyle = SeekBarStyle.WAVEFORM_BARS,
    seekBackSeconds: Int = 10,
    seekForwardSeconds: Int = 10,
    bookmarks: List<TrackBookmark> = emptyList(),
    onSeekTo: (Long) -> Unit = {},
    savedLoopCount: Int = 0,
    onOpenSavedAbLoops: (() -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    val custom = LocalCustomizations.current
    val ext = LocalStudioExt.current
    val playInteractionSource = remember { MutableInteractionSource() }
    val isPlayPressed by playInteractionSource.collectIsPressedAsState()
    val playButtonScale by animateFloatAsState(
        targetValue = if (!reduceMotion && isPlayPressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "np_play_scale"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp)
    ) {
        NowPlayingTrackMetaHeader(
            track = track,
            playbackState = playbackState,
            animatedAccent = animatedAccent,
            secondaryColor = secondaryColor,
            outlineColor = outlineColor,
            isCompactHeight = isCompactHeight,
            reduceMotion = reduceMotion,
            onOpenEqualizer = onOpenEqualizer,
            onStartOver = onStartOver,
            onDismissResumePrompt = onDismissResumePrompt
        )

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

            val chapterFractions = remember(bookmarks, duration) {
                if (duration <= 0L) emptyList()
                else bookmarks.map { (it.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f) }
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
                onScrubStartOrMove = onScrubStartOrMove,
                onScrubEnd = onScrubEnd,
                crossfadePreview = crossfadePreview,
                crossfadeColor = secondaryColor,
                seekBarStyle = seekBarStyle,
                chapterFractions = chapterFractions,
                chapterMarkerColor = MaterialTheme.colorScheme.tertiary
            )

            if (bookmarks.isNotEmpty() && !isFullBleedStage) {
                Spacer(modifier = Modifier.height(6.dp))
                val longFormChapter = remember(duration, displayedPositionMs, bookmarks) {
                    if (duration >= 600_000L) resolveActiveChapter(duration, displayedPositionMs, bookmarks) else null
                }
                if (longFormChapter != null) {
                    AudiobookChapterBar(
                        chapter = longFormChapter,
                        onSeekTo = onSeekTo
                    )
                } else {
                    NowPlayingChapterStrip(
                        bookmarks = bookmarks,
                        positionMs = displayedPositionMs,
                        accentColor = animatedAccent,
                        outlineColor = outlineColor,
                        onSeekTo = onSeekTo,
                        onOpenBookmarks = onOpenBookmarks,
                        durationMs = duration
                    )
                }
            }

            if (crossfadePreview != null && crossfadePreview.isActive) {
                val secsRemaining = ((crossfadePreview.remainingMs + 999L) / 1000L).coerceAtLeast(1L)
                val nextTitle = crossfadePreview.incomingTitle.takeIf { it.isNotBlank() }?.let { " → $it" }.orEmpty()
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    color = secondaryColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("np_crossfade_badge")
                ) {
                    Text(
                        text = "Crossfading • ${secsRemaining}s$nextTitle",
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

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

                if (NpActionKey.AB_LOOP.name in custom.visibleNpActions) {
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
                        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
                        Surface(
                            color = Color.Transparent,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.liquidGlassSurface(
                                shape = RoundedCornerShape(50),
                                isDark = isDark,
                                baseColor = if (abActive) animatedAccent else MaterialTheme.colorScheme.surfaceContainer,
                                surfaceAlpha = if (abActive) 0.22f else (if (isDark) 0.50f else 0.78f),
                                accentColor = if (abActive) animatedAccent else outlineColor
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
                    if (onOpenSavedAbLoops != null) {
                        IconButton(
                            onClick = onOpenSavedAbLoops,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("np_saved_ab_loops_button")
                        ) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Filled.Repeat,
                                contentDescription = if (savedLoopCount > 0) "Saved A-B loops ($savedLoopCount)" else "Saved A-B loops",
                                tint = if (savedLoopCount > 0) animatedAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                }

                val rightTimeText = if (ext.timeDisplayMode == TimeDisplayMode.REMAINING) {
                    val remaining = (playbackState.durationMs - displayedPositionMs).coerceAtLeast(0L)
                    "-${formatDurationMs(remaining)}"
                } else {
                    formatDurationMs(playbackState.durationMs)
                }
                Text(
                    text = rightTimeText,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("np_time_end_label")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleShuffle()
                },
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
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSkipPrevious()
                },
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
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSeekRelative(-seekBackSeconds * 1000L)
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("now_playing_rewind_10")
            ) {
                val rewindIcon = when (seekBackSeconds) {
                    5 -> Icons.Filled.Replay5
                    10 -> Icons.Filled.Replay10
                    30 -> Icons.Filled.Replay30
                    else -> Icons.Filled.FastRewind
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = rewindIcon,
                        contentDescription = "Rewind $seekBackSeconds seconds",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(if (seekBackSeconds == 15) 20.dp else 26.dp)
                    )
                    if (seekBackSeconds == 15) {
                        Text(
                            text = "15s",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            val playShape = shapeForTransportButton(
                style = custom.transportButtonShape,
                isPrimaryPlay = true,
                cornerScale = custom.cornerScale
            )
            val playBg = when (custom.playIconStyle) {
                PlayIconStyle.FILLED -> animatedAccent
                PlayIconStyle.OUTLINED -> Color.Transparent
                PlayIconStyle.TONAL -> animatedAccent.copy(alpha = 0.22f)
            }
            val playBorder = when (custom.playIconStyle) {
                PlayIconStyle.FILLED -> animatedAccent.copy(alpha = 0.45f)
                PlayIconStyle.OUTLINED -> animatedAccent
                PlayIconStyle.TONAL -> animatedAccent.copy(alpha = 0.35f)
            }
            val playIconTint = when (custom.playIconStyle) {
                PlayIconStyle.FILLED -> onAccentColor
                PlayIconStyle.OUTLINED -> animatedAccent
                PlayIconStyle.TONAL -> animatedAccent
            }
            Box(
                modifier = Modifier
                    .size(if (isNarrowWidth) 60.dp else 68.dp)
                    .graphicsLayer {
                        scaleX = playButtonScale
                        scaleY = playButtonScale
                    }
                    .clip(playShape)
                    .background(playBg)
                    .border(if (custom.playIconStyle == PlayIconStyle.OUTLINED) 2.dp else 1.5.dp, playBorder, playShape)
                    .clickable(
                        interactionSource = playInteractionSource,
                        indication = null,
                        onClick = {
                            performStudioHaptic(haptics, custom.hapticStrength, StudioHapticKind.CONFIRM)
                            onTogglePlayPause()
                        }
                    )
                    .testTag("now_playing_play_pause"),
                contentAlignment = Alignment.Center
            ) {
                val playVec = when {
                    playbackState.isPlaying && custom.playIconStyle == PlayIconStyle.OUTLINED -> Icons.Outlined.Pause
                    playbackState.isPlaying -> Icons.Filled.Pause
                    custom.playIconStyle == PlayIconStyle.OUTLINED -> Icons.Outlined.PlayArrow
                    else -> Icons.Filled.PlayArrow
                }
                Icon(
                    imageVector = playVec,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = playIconTint,
                    modifier = Modifier.size(if (isNarrowWidth) 30.dp else 34.dp)
                )
            }

            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSeekRelative(seekForwardSeconds * 1000L)
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("now_playing_forward_10")
            ) {
                val forwardIcon = when (seekForwardSeconds) {
                    5 -> Icons.Filled.Forward5
                    10 -> Icons.Filled.Forward10
                    30 -> Icons.Filled.Forward30
                    else -> Icons.Filled.FastForward
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = forwardIcon,
                        contentDescription = "Forward $seekForwardSeconds seconds",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(if (seekForwardSeconds == 15) 20.dp else 26.dp)
                    )
                    if (seekForwardSeconds == 15) {
                        Text(
                            text = "15s",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSkipNext()
                },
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
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCycleRepeat()
                },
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

        if (ext.npShowVolumeSlider) {
            val ctx = LocalContext.current
            val audioManager = remember(ctx) {
                ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            }
            val maxVol = remember(audioManager) {
                audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
            }
            var volumeFrac by remember(audioManager, maxVol) {
                val cur = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxVol / 2)
                mutableFloatStateOf((cur.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .testTag("np_inline_volume_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Media volume",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Slider(
                    value = volumeFrac,
                    onValueChange = { next ->
                        volumeFrac = next
                        val target = (next * maxVol).toInt().coerceIn(0, maxVol)
                        runCatching { audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = animatedAccent,
                        activeTrackColor = animatedAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("np_inline_volume_slider")
                )
            }
        }

        NowPlayingUtilityStrip(
            track = track,
            playbackState = playbackState,
            animatedAccent = animatedAccent,
            secondaryColor = secondaryColor,
            outlineColor = outlineColor,
            bookmarkCount = bookmarkCount,
            isFullBleedStage = isFullBleedStage,
            reduceMotion = reduceMotion,
            onOpenSpeedDialog = onOpenSpeedDialog,
            onOpenEqualizer = onOpenEqualizer,
            onOpenSleepTimer = onOpenSleepTimer,
            onToggleFavorite = onToggleFavorite,
            onOpenBookmarks = onOpenBookmarks,
            onOpenDriveMode = onOpenDriveMode,
            onOpenQueue = onOpenQueue
        )
    }
}
