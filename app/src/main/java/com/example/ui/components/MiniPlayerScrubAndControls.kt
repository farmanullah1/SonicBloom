package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.MiniPlayerSwipeAction
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun MiniPlayerScrubBar(
    trackId: String,
    durationMs: Long,
    displayedProgress: Float,
    isScrubbingBar: Boolean,
    isWideMini: Boolean,
    style: MiniPlayerStyle,
    accentColor: Color,
    canScrub: Boolean,
    onSeekTo: ((Long) -> Unit)?,
    onScrubStart: (Float, Int) -> Unit,
    onScrubChange: (Float, Int) -> Unit,
    onScrubEnd: () -> Unit,
    onScrubCancel: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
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
                            onSeekTo?.invoke((clamped * durationMs).toLong())
                            true
                        }
                    }
                    .pointerInput(trackId, durationMs) {
                        detectTapGestures { offset ->
                            val w = size.width.coerceAtLeast(1)
                            val frac = (offset.x / w.toFloat()).coerceIn(0f, 1f)
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSeekTo?.invoke((frac * durationMs).toLong())
                        }
                    }
                    .pointerInput(trackId, durationMs) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val w = size.width.coerceAtLeast(1)
                                val frac = (offset.x / w.toFloat()).coerceIn(0f, 1f)
                                onScrubStart(frac, (frac * 25f).roundToInt())
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val w = size.width.coerceAtLeast(1)
                                val frac = (change.position.x / w.toFloat()).coerceIn(0f, 1f)
                                onScrubChange(frac, (frac * 25f).roundToInt())
                            },
                            onDragEnd = onScrubEnd,
                            onDragCancel = onScrubCancel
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

@Composable
internal fun MiniPlayerGestureCueOverlay(
    lockedAxis: Int,
    dragX: Float,
    dragY: Float,
    horizThresholdPx: Float,
    vertThresholdPx: Float,
    swipeAction: MiniPlayerSwipeAction,
    seekForwardSeconds: Int,
    seekBackSeconds: Int,
    accentColor: Color,
    onAccentColor: Color,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val showGestureCue = (lockedAxis == 1 && abs(dragX) > horizThresholdPx * 0.55f) ||
        (lockedAxis == 2 && dragY < -vertThresholdPx * 0.55f)

    AnimatedVisibility(
        visible = showGestureCue,
        enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(140)),
        exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120)),
        modifier = modifier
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
