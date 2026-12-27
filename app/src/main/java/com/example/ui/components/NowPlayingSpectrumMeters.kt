package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioMeterSnapshot
import com.example.ui.theme.LocalReduceMotion

/**
 * Live PCM spectrum stage and stereo VU meter strip extracted from [NowPlayingV6Stage].
 */
@Composable
fun LiveSpectrumStage(
    meter: AudioMeterSnapshot,
    isPlaying: Boolean,
    accentColor: Color,
    secondaryColor: Color,
    stageSize: Dp,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = LocalReduceMotion.current
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.28f else 0.40f)
    val bandCount = meter.spectrumBands.size.coerceAtLeast(16)
    val peakHoldState = remember(bandCount) { mutableStateOf(FloatArray(bandCount) { 0.08f }) }

    LaunchedEffect(meter, isPlaying, reduceMotion) {
        if (reduceMotion) return@LaunchedEffect
        val currentPeaks = peakHoldState.value
        val rawBands = meter.spectrumBands.ifEmpty { List(bandCount) { 0.08f } }
        val next = FloatArray(currentPeaks.size) { idx ->
            val raw = rawBands.getOrElse(idx) { 0.06f }
            val lvl = if (raw.isFinite()) raw.coerceIn(0.05f, 1f) else 0.05f
            val prev = currentPeaks[idx]
            if (!isPlaying) {
                (prev - 0.035f).coerceAtLeast(0.08f)
            } else if (lvl >= prev) {
                lvl
            } else {
                (prev - 0.028f).coerceAtLeast(lvl)
            }
        }
        peakHoldState.value = next
    }

    val panelShape = RoundedCornerShape(24.dp)
    Surface(
        color = Color.Transparent,
        shape = panelShape,
        modifier = modifier
            .fillMaxWidth()
            .height(stageSize)
            .studioRecessedPanel(
                shape = panelShape,
                baseColor = containerColor,
                isDark = isDark,
                accentGlow = accentColor,
                glowAlpha = if (isPlaying) 0.16f else 0.06f
            )
            .testTag("np_live_spectrum_stage")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isPlaying) accentColor else MaterialTheme.colorScheme.outline)
                    )
                    Text(
                        text = when {
                            !isPlaying -> "SPECTRUM STANDBY"
                            reduceMotion -> "STATIC SPECTRUM"
                            else -> "LIVE PCM SPECTRUM"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${meter.spectrumBands.size} BANDS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp)
            ) {
                listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                    val gy = size.height * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, gy),
                        end = Offset(size.width, gy),
                        strokeWidth = 1f
                    )
                }

                val rawBands = meter.spectrumBands.ifEmpty { List(16) { 0.08f } }
                val bands = if (reduceMotion) {
                    val staticCurve = listOf(0.28f, 0.42f, 0.56f, 0.64f, 0.52f, 0.46f, 0.60f, 0.72f, 0.68f, 0.54f, 0.48f, 0.62f, 0.50f, 0.40f, 0.32f, 0.24f)
                    rawBands.indices.map { idx ->
                        if (isPlaying) staticCurve[idx % staticCurve.size] else 0.12f
                    }
                } else {
                    rawBands
                }
                val peaks = peakHoldState.value
                val count = bands.size
                val slotWidth = size.width / count.toFloat()
                val barWidth = (slotWidth * 0.60f).coerceAtLeast(4f)
                val xOffset = (slotWidth - barWidth) / 2f

                bands.forEachIndexed { idx, rawLevel ->
                    val level = if (rawLevel.isFinite()) rawLevel.coerceIn(0.05f, 1f) else 0.05f
                    val barHeight = size.height * level
                    val left = idx * slotWidth + xOffset
                    val top = size.height - barHeight

                    if (level > 0.10f) {
                        drawRoundRect(
                            color = accentColor.copy(alpha = (0.12f + 0.16f * level)),
                            topLeft = Offset(left - 3f, (top - 2f).coerceAtLeast(0f)),
                            size = Size(barWidth + 6f, (barHeight + 2f).coerceAtMost(size.height)),
                            cornerRadius = CornerRadius(barWidth, barWidth)
                        )
                    }

                    drawRoundRect(
                        brush = Brush.verticalGradient(colors = listOf(secondaryColor, accentColor)),
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )

                    val peakLevel = if (reduceMotion) level else peaks.getOrElse(idx) { level }.coerceIn(level, 1f)
                    val peakY = (size.height - size.height * peakLevel - 5f).coerceAtLeast(0f)
                    drawRoundRect(
                        color = secondaryColor.copy(alpha = 0.92f),
                        topLeft = Offset(left, peakY),
                        size = Size(barWidth, 3f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                }
            }
        }
    }
}

@Composable
fun StereoVuMeterStrip(
    meter: AudioMeterSnapshot,
    accentColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = LocalReduceMotion.current
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val trackBg = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (isDark) 0.72f else 0.9f)
    val safeLeft = if (meter.leftLevel.isFinite()) meter.leftLevel else 0f
    val safeRight = if (meter.rightLevel.isFinite()) meter.rightLevel else 0f
    val leftAnimated by animateFloatAsState(
        targetValue = if (reduceMotion) safeLeft.coerceIn(0f, 0.65f) else safeLeft.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 85),
        label = "vu_left"
    )
    val rightAnimated by animateFloatAsState(
        targetValue = if (reduceMotion) safeRight.coerceIn(0f, 0.65f) else safeRight.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 85),
        label = "vu_right"
    )

    val stripShape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .studioRecessedPanel(
                shape = stripShape,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                isDark = isDark
            )
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag("np_live_vu_meter"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ChannelMeterBar(
            label = "L",
            level = leftAnimated,
            accentColor = accentColor,
            secondaryColor = secondaryColor,
            trackColor = trackBg,
            modifier = Modifier.weight(1f)
        )
        ChannelMeterBar(
            label = "R",
            level = rightAnimated,
            accentColor = accentColor,
            secondaryColor = secondaryColor,
            trackColor = trackBg,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ChannelMeterBar(
    label: String,
    level: Float,
    accentColor: Color,
    secondaryColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(10.dp)
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(9.dp)
        ) {
            drawRoundRect(
                color = trackColor,
                size = size,
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
            )
            val fillWidth = (size.width * level).coerceAtLeast(if (level > 0.01f) 4f else 0f)
            if (fillWidth > 0f) {
                if (level > 0.72f) {
                    drawRoundRect(
                        color = secondaryColor.copy(alpha = 0.34f),
                        topLeft = Offset((fillWidth - 10f).coerceAtLeast(0f), -2f),
                        size = Size(12f, size.height + 4f),
                        cornerRadius = CornerRadius(size.height, size.height)
                    )
                }
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(accentColor, secondaryColor)),
                    size = Size(fillWidth, size.height),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                )
            }
            listOf(0.45f, 0.72f, 0.92f).forEach { tick ->
                val tx = size.width * tick
                drawLine(
                    color = tickColor,
                    start = Offset(tx, 0f),
                    end = Offset(tx, size.height),
                    strokeWidth = 1.1f
                )
            }
        }
    }
}
