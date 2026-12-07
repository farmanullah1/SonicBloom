package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ArtworkStageMode
import com.example.data.model.AudioMeterSnapshot
import com.example.ui.theme.LocalReduceMotion
import kotlinx.coroutines.isActive

@Composable
fun ArtworkStageSwitcher(
    selectedMode: ArtworkStageMode,
    onSelectMode: (ArtworkStageMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        ArtworkStageMode.COVER to stringResource(R.string.stage_mode_cover),
        ArtworkStageMode.VINYL to stringResource(R.string.stage_mode_vinyl),
        ArtworkStageMode.SPECTRUM to stringResource(R.string.stage_mode_spectrum)
    )
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        items.forEachIndexed { index, (mode, label) ->
            SegmentedButton(
                selected = selectedMode == mode,
                onClick = { onSelectMode(mode) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = items.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    inactiveContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag("np_stage_mode_${mode.name}")
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SpinningVinylDiscStage(
    albumArtUri: String?,
    isPlaying: Boolean,
    accentColor: Color,
    stageSize: Dp,
    artSize: Dp,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = LocalReduceMotion.current
) {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(isPlaying, reduceMotion) {
        if (reduceMotion) return@LaunchedEffect
        while (isActive && isPlaying) {
            val target = rotation.value + 360f
            rotation.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = 5200, easing = LinearEasing)
            )
            if (rotation.value >= 360f) {
                rotation.snapTo(rotation.value % 360f)
            }
        }
    }

    val discBackground = MaterialTheme.colorScheme.surfaceContainerHighest
    val discInner = MaterialTheme.colorScheme.surfaceContainerLow
    val grooveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val spindleColor = MaterialTheme.colorScheme.surface

    Box(
        modifier = modifier
            .size(stageSize)
            .testTag("np_vinyl_stage"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(stageSize * 0.94f)
                .graphicsLayer { rotationZ = rotation.value },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(discInner, discBackground, discInner),
                        center = center,
                        radius = maxR
                    ),
                    radius = maxR,
                    center = center
                )
                drawCircle(
                    color = accentColor.copy(alpha = if (isPlaying) 0.45f else 0.18f),
                    radius = maxR - 2f,
                    center = center,
                    style = Stroke(width = 3f)
                )
                for (step in 1..6) {
                    val r = maxR * (0.56f + step * 0.062f)
                    if (r < maxR - 6f) {
                        drawCircle(
                            color = grooveColor,
                            radius = r,
                            center = center,
                            style = Stroke(width = 1.4f)
                        )
                    }
                }
            }

            TrackArtwork(
                albumArtUri = albumArtUri,
                size = artSize * 0.56f,
                shape = CircleShape
            )

            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(spindleColor)
                    .border(2.dp, accentColor, CircleShape)
            )
        }

        val tonearmAngle by animateFloatAsState(
            targetValue = if (isPlaying) 24f else 6f,
            animationSpec = tween(if (reduceMotion) 0 else 350),
            label = "vinyl_tonearm"
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = Offset(size.width * 0.88f, size.height * 0.14f)
            val rad = Math.toRadians((112f + tonearmAngle).toDouble())
            val armLen = size.minDimension * 0.36f
            val tip = Offset(
                x = pivot.x + (kotlin.math.cos(rad) * armLen).toFloat(),
                y = pivot.y + (kotlin.math.sin(rad) * armLen).toFloat()
            )
            drawLine(
                color = accentColor.copy(alpha = 0.82f),
                start = pivot,
                end = tip,
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = accentColor,
                radius = 9f,
                center = pivot
            )
        }
    }
}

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
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val containerColor = MaterialTheme.colorScheme.surfaceContainerLow

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(stageSize)
            .border(1.dp, outlineColor.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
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
                val rawBands = meter.spectrumBands.ifEmpty { List(16) { 0.08f } }
                val bands = if (reduceMotion) {
                    val staticCurve = listOf(0.28f, 0.42f, 0.56f, 0.64f, 0.52f, 0.46f, 0.60f, 0.72f, 0.68f, 0.54f, 0.48f, 0.62f, 0.50f, 0.40f, 0.32f, 0.24f)
                    rawBands.indices.map { idx ->
                        if (isPlaying) staticCurve[idx % staticCurve.size] else 0.12f
                    }
                } else {
                    rawBands
                }
                val count = bands.size
                val slotWidth = size.width / count.toFloat()
                val barWidth = (slotWidth * 0.62f).coerceAtLeast(4f)
                val xOffset = (slotWidth - barWidth) / 2f

                bands.forEachIndexed { idx, rawLevel ->
                    val level = if (rawLevel.isFinite()) rawLevel.coerceIn(0.05f, 1f) else 0.05f
                    val barHeight = size.height * level
                    val left = idx * slotWidth + xOffset
                    val top = size.height - barHeight
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(secondaryColor, accentColor)
                        ),
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                    drawRoundRect(
                        color = secondaryColor,
                        topLeft = Offset(left, (top - 5f).coerceAtLeast(0f)),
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
    val trackBg = MaterialTheme.colorScheme.surfaceContainerHighest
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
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
                .height(8.dp)
        ) {
            drawRoundRect(
                color = trackColor,
                size = size,
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
            )
            val fillWidth = (size.width * level).coerceAtLeast(if (level > 0.01f) 4f else 0f)
            if (fillWidth > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(accentColor, secondaryColor)),
                    size = Size(fillWidth, size.height),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                )
            }
        }
    }
}
