package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Path
import com.example.data.model.CrossfadePreviewState
import com.example.data.model.SeekBarStyle
import com.example.data.model.SeekThumbStyle
import com.example.ui.theme.LocalStudioExt
import kotlin.math.roundToInt

@Composable
fun InteractiveWaveformBar(
    progress: Float,
    trackKey: String,
    amplitudes: List<Float>,
    loopStartFraction: Float?,
    loopEndFraction: Float?,
    activeColor: Color,
    inactiveColor: Color,
    loopColor: Color,
    onScrubStartOrMove: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit,
    crossfadePreview: CrossfadePreviewState? = null,
    crossfadeColor: Color = MaterialTheme.colorScheme.secondary,
    seekBarStyle: SeekBarStyle = SeekBarStyle.WAVEFORM_BARS,
    chapterFractions: List<Float> = emptyList(),
    chapterMarkerColor: Color = MaterialTheme.colorScheme.tertiary
) {
    val haptic = LocalHapticFeedback.current
    val ext = LocalStudioExt.current
    val thumbStyle = ext.seekThumbStyle
    val trackThicknessScale = (ext.seekTrackThicknessDp / 4f).coerceIn(0.5f, 2.5f)
    val latestStartOrMove by rememberUpdatedState(onScrubStartOrMove)
    val latestEnd by rememberUpdatedState(onScrubEnd)
    val safeProgress = if (progress.isFinite()) progress else 0f
    var latestDragFraction by remember { mutableFloatStateOf(safeProgress) }
    var lastHapticBarIndex by remember(trackKey) { mutableIntStateOf(-1) }
    val barCount = amplitudes.size.coerceAtLeast(1)

    val clampedProgress = safeProgress.coerceIn(0f, 1f)
    val percentPlayed = (clampedProgress * 100f).toInt()

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .height(52.dp)
            .padding(horizontal = 4.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "Audio waveform scrubber, $percentPlayed percent"
                progressBarRangeInfo = ProgressBarRangeInfo(clampedProgress, 0f..1f)
                setProgress { targetValue ->
                    val clamped = targetValue.coerceIn(0f, 1f)
                    latestEnd(clamped)
                    true
                }
            }
            .pointerInput(trackKey) {
                detectTapGestures { offset ->
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    val fraction = (offset.x / width).coerceIn(0f, 1f)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestEnd(fraction)
                }
            }
            .pointerInput(trackKey, barCount) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val fraction = (offset.x / width).coerceIn(0f, 1f)
                        latestDragFraction = fraction
                        lastHapticBarIndex = (fraction * barCount).roundToInt()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestStartOrMove(fraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val fraction = (change.position.x / width).coerceIn(0f, 1f)
                        val prevFraction = latestDragFraction
                        latestDragFraction = fraction
                        val crossedLoopA = loopStartFraction != null &&
                            ((prevFraction < loopStartFraction && fraction >= loopStartFraction) ||
                                (prevFraction > loopStartFraction && fraction <= loopStartFraction))
                        val crossedLoopB = loopEndFraction != null &&
                            ((prevFraction < loopEndFraction && fraction >= loopEndFraction) ||
                                (prevFraction > loopEndFraction && fraction <= loopEndFraction))
                        val currentBarIdx = (fraction * barCount).roundToInt()
                        if (crossedLoopA || crossedLoopB) {
                            lastHapticBarIndex = currentBarIdx
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        } else if (currentBarIdx != lastHapticBarIndex) {
                            lastHapticBarIndex = currentBarIdx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        latestStartOrMove(fraction)
                    },
                    onDragEnd = {
                        lastHapticBarIndex = -1
                        latestEnd(latestDragFraction)
                    },
                    onDragCancel = {
                        lastHapticBarIndex = -1
                        latestEnd(latestDragFraction)
                    }
                )
            }
            .testTag("now_playing_waveform")
    ) {
        if (loopStartFraction != null) {
            val startX = loopStartFraction * size.width
            if (loopEndFraction != null && loopEndFraction > loopStartFraction) {
                val endX = loopEndFraction * size.width
                drawRoundRect(
                    color = loopColor.copy(alpha = 0.18f),
                    topLeft = Offset(startX, 2f),
                    size = Size((endX - startX).coerceAtLeast(4f), size.height - 4f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                drawLine(
                    color = loopColor.copy(alpha = 0.30f),
                    start = Offset(endX, 0f),
                    end = Offset(endX, size.height),
                    strokeWidth = 7f
                )
                drawLine(
                    color = loopColor,
                    start = Offset(endX, 0f),
                    end = Offset(endX, size.height),
                    strokeWidth = 3f
                )
            }
            drawLine(
                color = loopColor.copy(alpha = 0.30f),
                start = Offset(startX, 0f),
                end = Offset(startX, size.height),
                strokeWidth = 7f
            )
            drawLine(
                color = loopColor,
                start = Offset(startX, 0f),
                end = Offset(startX, size.height),
                strokeWidth = 3f
            )
        }

        val totalBars = amplitudes.size
        val step = size.width / totalBars
        val playheadX = (clampedProgress * size.width).coerceIn(2f, (size.width - 2f).coerceAtLeast(2f))
        val centerY = size.height / 2f

        when (seekBarStyle) {
            SeekBarStyle.WAVEFORM_BARS -> {
                val barWidth = (step * 0.56f).coerceAtLeast(2.5f)
                amplitudes.forEachIndexed { idx, amp ->
                    val fraction = idx.toFloat() / totalBars.toFloat()
                    val safeAmp = if (amp.isFinite()) amp.coerceIn(0.14f, 1.0f) else 0.14f
                    val barHeight = (size.height - 8f) * safeAmp
                    val top = (size.height - barHeight) / 2f
                    val isPlayed = fraction <= clampedProgress
                    if (isPlayed) {
                        drawRoundRect(
                            color = activeColor.copy(alpha = 0.22f),
                            topLeft = Offset(idx * step - 1.5f, (top - 1.5f).coerceAtLeast(0f)),
                            size = Size(barWidth + 3f, (barHeight + 3f).coerceAtMost(size.height)),
                            cornerRadius = CornerRadius(barWidth, barWidth)
                        )
                    }
                    drawRoundRect(
                        color = if (isPlayed) activeColor else inactiveColor,
                        topLeft = Offset(idx * step, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }

            SeekBarStyle.MIRROR_WAVE -> {
                val barWidth = (step * 0.54f).coerceAtLeast(2f)
                val halfMax = (size.height - 10f) / 2f
                drawLine(
                    color = inactiveColor.copy(alpha = 0.45f),
                    start = Offset(0f, centerY),
                    end = Offset(size.width, centerY),
                    strokeWidth = 1.5f
                )
                amplitudes.forEachIndexed { idx, amp ->
                    val fraction = idx.toFloat() / totalBars.toFloat()
                    val safeAmp = if (amp.isFinite()) amp.coerceIn(0.14f, 1.0f) else 0.14f
                    val h = (halfMax * safeAmp).coerceAtLeast(3f)
                    val isPlayed = fraction <= clampedProgress
                    val color = if (isPlayed) activeColor else inactiveColor
                    if (isPlayed) {
                        drawRoundRect(
                            color = activeColor.copy(alpha = 0.20f),
                            topLeft = Offset(idx * step - 1.5f, (centerY - h - 1.5f).coerceAtLeast(0f)),
                            size = Size(barWidth + 3f, h + 1.5f),
                            cornerRadius = CornerRadius(barWidth, barWidth)
                        )
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(idx * step, centerY - h),
                        size = Size(barWidth, h - 1.5f),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                    drawRoundRect(
                        color = color.copy(alpha = if (isPlayed) 0.55f else 0.35f),
                        topLeft = Offset(idx * step, centerY + 1.5f),
                        size = Size(barWidth, h * 0.65f),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }

            SeekBarStyle.SMOOTH_PROGRESS -> {
                val trackH = (10f * trackThicknessScale).coerceIn(5f, 26f)
                val top = centerY - trackH / 2f
                drawRoundRect(
                    color = inactiveColor.copy(alpha = 0.55f),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
                drawRoundRect(
                    color = activeColor.copy(alpha = 0.20f),
                    topLeft = Offset(0f, top - 3f),
                    size = Size(playheadX.coerceAtLeast(trackH), trackH + 6f),
                    cornerRadius = CornerRadius(trackH, trackH)
                )
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, top),
                    size = Size(playheadX.coerceAtLeast(trackH), trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
                if (thumbStyle != SeekThumbStyle.HIDDEN) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(activeColor.copy(alpha = 0.42f), Color.Transparent),
                            center = Offset(playheadX, centerY),
                            radius = 20f
                        ),
                        radius = 20f,
                        center = Offset(playheadX, centerY)
                    )
                    when (thumbStyle) {
                        SeekThumbStyle.CIRCLE -> drawCircle(
                            color = activeColor,
                            radius = (7f * (0.75f + trackThicknessScale * 0.25f)).coerceIn(6f, 11f),
                            center = Offset(playheadX, centerY)
                        )
                        SeekThumbStyle.PILL -> drawRoundRect(
                            color = activeColor,
                            topLeft = Offset(playheadX - 4f, centerY - 12f),
                            size = Size(8f, 24f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        SeekThumbStyle.DIAMOND -> {
                            val d = 8.5f
                            val p = Path().apply {
                                moveTo(playheadX, centerY - d)
                                lineTo(playheadX + d, centerY)
                                lineTo(playheadX, centerY + d)
                                lineTo(playheadX - d, centerY)
                                close()
                            }
                            drawPath(p, color = activeColor)
                        }
                        SeekThumbStyle.HIDDEN -> Unit
                    }
                }
            }

            SeekBarStyle.MINIMAL_LINE -> {
                val lineH = (3.5f * trackThicknessScale).coerceIn(2f, 10f)
                drawRoundRect(
                    color = inactiveColor.copy(alpha = 0.5f),
                    topLeft = Offset(0f, centerY - lineH / 2f),
                    size = Size(size.width, lineH),
                    cornerRadius = CornerRadius(999f, 999f)
                )
                drawRoundRect(
                    color = activeColor.copy(alpha = 0.24f),
                    topLeft = Offset(0f, centerY - lineH * 1.4f),
                    size = Size(playheadX.coerceAtLeast(lineH), lineH * 2.8f),
                    cornerRadius = CornerRadius(999f, 999f)
                )
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, centerY - lineH / 2f),
                    size = Size(playheadX.coerceAtLeast(lineH), lineH),
                    cornerRadius = CornerRadius(999f, 999f)
                )
                if (thumbStyle != SeekThumbStyle.HIDDEN) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(activeColor.copy(alpha = 0.38f), Color.Transparent),
                            center = Offset(playheadX, centerY),
                            radius = 16f
                        ),
                        radius = 16f,
                        center = Offset(playheadX, centerY)
                    )
                    when (thumbStyle) {
                        SeekThumbStyle.CIRCLE -> drawCircle(
                            color = activeColor,
                            radius = 5.5f,
                            center = Offset(playheadX, centerY)
                        )
                        SeekThumbStyle.PILL -> drawRoundRect(
                            color = activeColor,
                            topLeft = Offset(playheadX - 3.5f, centerY - 10f),
                            size = Size(7f, 20f),
                            cornerRadius = CornerRadius(3.5f, 3.5f)
                        )
                        SeekThumbStyle.DIAMOND -> {
                            val d = 7f
                            val p = Path().apply {
                                moveTo(playheadX, centerY - d)
                                lineTo(playheadX + d, centerY)
                                lineTo(playheadX, centerY + d)
                                lineTo(playheadX - d, centerY)
                                close()
                            }
                            drawPath(p, color = activeColor)
                        }
                        SeekThumbStyle.HIDDEN -> Unit
                    }
                }
            }
        }

        // Subtle cue / chapter marker ticks along the waveform
        chapterFractions.forEach { rawFraction ->
            if (rawFraction.isFinite()) {
                val x = (rawFraction.coerceIn(0.01f, 0.99f)) * size.width
                drawLine(
                    color = chapterMarkerColor.copy(alpha = 0.72f),
                    start = Offset(x, 2f),
                    end = Offset(x, size.height - 2f),
                    strokeWidth = 2f
                )
                drawCircle(
                    color = chapterMarkerColor,
                    radius = 3.5f,
                    center = Offset(x, 4f)
                )
            }
        }

        val activeCrossfade = crossfadePreview
        val showCrossfade = activeCrossfade?.isActive == true &&
            activeCrossfade.progress > 0f &&
            activeCrossfade.incomingAmplitudes.isNotEmpty()
        if (showCrossfade) {
            val fadeProgress = activeCrossfade.progress.coerceIn(0f, 1f)
            val incomingBars = activeCrossfade.incomingAmplitudes
            val inStep = size.width / incomingBars.size.coerceAtLeast(1)
            val inBarWidth = (inStep * 0.48f).coerceAtLeast(2f)
            val blendX = fadeProgress * size.width
            drawRoundRect(
                color = crossfadeColor.copy(alpha = 0.08f + 0.06f * fadeProgress),
                topLeft = Offset(0f, 2f),
                size = Size(blendX.coerceAtLeast(2f), size.height - 4f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            incomingBars.forEachIndexed { idx, amp ->
                val x = idx * inStep
                if (x <= blendX) {
                    val safeAmp = if (amp.isFinite()) amp.coerceIn(0.14f, 1.0f) else 0.14f
                    val barHeight = (size.height - 14f) * safeAmp
                    val top = (size.height - barHeight) / 2f
                    val localFade = ((blendX - x) / (size.width * 0.25f).coerceAtLeast(1f)).coerceIn(0.25f, 1f)
                    drawRoundRect(
                        color = crossfadeColor.copy(alpha = 0.55f * fadeProgress * localFade),
                        topLeft = Offset(x + 1f, top),
                        size = Size(inBarWidth, barHeight),
                        cornerRadius = CornerRadius(inBarWidth / 2f, inBarWidth / 2f)
                    )
                }
            }
            drawLine(
                color = crossfadeColor.copy(alpha = 0.34f),
                start = Offset(blendX, 0f),
                end = Offset(blendX, size.height),
                strokeWidth = 7f
            )
            drawLine(
                color = crossfadeColor.copy(alpha = 0.90f),
                start = Offset(blendX, 0f),
                end = Offset(blendX, size.height),
                strokeWidth = 2.5f
            )
        }

        if ((seekBarStyle == SeekBarStyle.WAVEFORM_BARS || seekBarStyle == SeekBarStyle.MIRROR_WAVE) &&
            thumbStyle != SeekThumbStyle.HIDDEN
        ) {
            drawLine(
                color = activeColor.copy(alpha = 0.26f),
                start = Offset(playheadX, 0f),
                end = Offset(playheadX, size.height),
                strokeWidth = 9f
            )
            drawLine(
                color = activeColor,
                start = Offset(playheadX, 2f),
                end = Offset(playheadX, size.height - 2f),
                strokeWidth = 2.5f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(activeColor.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(playheadX, 5f),
                    radius = 12f
                ),
                radius = 12f,
                center = Offset(playheadX, 5f)
            )
            drawCircle(
                color = activeColor,
                radius = 4.5f,
                center = Offset(playheadX, 4.5f)
            )
        }
    }
}
