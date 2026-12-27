package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.VisualizerStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Minimal, zero-permission reactive visualizer driven strictly by SonicBloom's
 * existing playback [AudioMeterSnapshot].
 */
@Composable
fun NowPlayingVisualizerStrip(
    style: VisualizerStyle,
    meter: AudioMeterSnapshot,
    isPlaying: Boolean,
    accentColor: Color,
    secondaryColor: Color,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    if (style == VisualizerStyle.OFF) return

    val rawLeft = meter.leftLevel.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    val rawRight = meter.rightLevel.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    val targetEnergy = if (isPlaying) ((rawLeft + rawRight) * 0.5f).coerceIn(0.06f, 1f) else 0.04f

    val energy by animateFloatAsState(
        targetValue = if (reduceMotion) (if (isPlaying) 0.25f else 0.08f) else targetEnergy,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "np_viz_energy"
    )
    val leftAnim by animateFloatAsState(
        targetValue = if (reduceMotion) (if (isPlaying) 0.25f else 0.08f) else (if (isPlaying) rawLeft else 0.04f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "np_viz_left"
    )
    val rightAnim by animateFloatAsState(
        targetValue = if (reduceMotion) (if (isPlaying) 0.25f else 0.08f) else (if (isPlaying) rawRight else 0.04f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "np_viz_right"
    )

    val label = when (style) {
        VisualizerStyle.BARS -> "Audio visualizer bars"
        VisualizerStyle.AMBIENT_PULSE -> "Audio ambient pulse visualizer"
        VisualizerStyle.OFF -> ""
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(if (style == VisualizerStyle.BARS) 28.dp else 22.dp)
            .semantics { contentDescription = label }
            .testTag("np_visualizer_${style.name.lowercase()}")
    ) {
        when (style) {
            VisualizerStyle.BARS -> {
                val barCount = 24
                val gap = 4f
                val totalGap = gap * (barCount - 1)
                val barWidth = ((size.width - totalGap) / barCount.toFloat()).coerceAtLeast(2f)
                val centerIndex = (barCount - 1) / 2f
                val maxBarHeight = size.height * 0.92f
                val minBarHeight = size.height * 0.14f

                for (i in 0 until barCount) {
                    val normPos = i / (barCount - 1).toFloat()
                    val centerWeight = 1f - (abs(i - centerIndex) / centerIndex).coerceIn(0f, 1f) * 0.55f
                    val channelLevel = if (i < barCount / 2) leftAnim else rightAnim
                    val shapeBias = 0.58f + 0.42f * sin(normPos * PI.toFloat())
                    val peakLevel = maxOf(rawLeft, rawRight)
                    val harmonic = 0.72f + 0.28f * sin((i * 1.4f + peakLevel * 6f).toDouble()).toFloat()
                    val level = (channelLevel * centerWeight * shapeBias * harmonic).coerceIn(0.08f, 1f)
                    val h = (minBarHeight + (maxBarHeight - minBarHeight) * level)
                    val top = (size.height - h) / 2f
                    val barColor = if (centerWeight > 0.72f) {
                        accentColor.copy(alpha = 0.55f + 0.35f * level)
                    } else {
                        secondaryColor.copy(alpha = 0.35f + 0.30f * level)
                    }
                    val left = i * (barWidth + gap)
                    if (level > 0.14f) {
                        drawRoundRect(
                            color = barColor.copy(alpha = (0.14f + 0.14f * level)),
                            topLeft = Offset(left - 2.5f, (top - 2f).coerceAtLeast(0f)),
                            size = Size(barWidth + 5f, (h + 4f).coerceAtMost(size.height)),
                            cornerRadius = CornerRadius(barWidth, barWidth)
                        )
                    }
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }

            VisualizerStyle.AMBIENT_PULSE -> {
                val centerY = size.height / 2f
                val spreadWidth = size.width * (0.28f + 0.68f * energy)
                val startX = (size.width - spreadWidth) / 2f
                val glowAlpha = 0.24f + 0.50f * energy
                // Soft outer ambient bloom ribbon
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            secondaryColor.copy(alpha = glowAlpha * 0.24f),
                            accentColor.copy(alpha = glowAlpha * 0.34f),
                            secondaryColor.copy(alpha = glowAlpha * 0.24f),
                            Color.Transparent
                        ),
                        startX = (startX - 24f).coerceAtLeast(0f),
                        endX = (startX + spreadWidth + 24f).coerceAtMost(size.width)
                    ),
                    topLeft = Offset((startX - 24f).coerceAtLeast(0f), 0f),
                    size = Size((spreadWidth + 48f).coerceAtMost(size.width), size.height),
                    cornerRadius = CornerRadius(999f, 999f)
                )
                // Mid glow layer
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            secondaryColor.copy(alpha = glowAlpha * 0.68f),
                            accentColor.copy(alpha = glowAlpha),
                            secondaryColor.copy(alpha = glowAlpha * 0.68f),
                            Color.Transparent
                        ),
                        startX = startX,
                        endX = startX + spreadWidth
                    ),
                    topLeft = Offset(startX, centerY - (2f + 4f * energy)),
                    size = Size(spreadWidth, 4f + 8f * energy),
                    cornerRadius = CornerRadius(999f, 999f)
                )
                // Crisp luminous filament core
                drawLine(
                    color = accentColor.copy(alpha = 0.55f + 0.42f * energy),
                    start = Offset(startX + spreadWidth * 0.12f, centerY),
                    end = Offset(startX + spreadWidth * 0.88f, centerY),
                    strokeWidth = 2.2f
                )
            }

            VisualizerStyle.OFF -> Unit
        }
    }
}
