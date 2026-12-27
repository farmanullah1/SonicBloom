package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.example.data.model.EqualizerBandUi
import com.example.ui.util.formatFrequencyHz
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

@Composable
internal fun EqualizerCurvePreview(
    bands: List<EqualizerBandUi>,
    dspBands: List<EqualizerBandUi>,
    preampGainDb: Float,
    autoEqProfileName: String? = null,
    autoEqPreampDb: Float = 0f,
    isEnabled: Boolean,
    activePreset: String,
    reduceMotion: Boolean,
    onDspBandLevelChange: ((Int, Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val activeLineColor by animateColorAsState(
        targetValue = if (isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = tween(if (reduceMotion) 0 else 220),
        label = "eq_curve_color"
    )
    val secondaryLineColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val zeroLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)

    val sourceBands = dspBands.ifEmpty { bands }
    val sortedBands = remember(sourceBands) { sourceBands.sortedBy { it.centerFreqHz } }
    val isInteractiveDsp = isEnabled && dspBands.isNotEmpty() && onDspBandLevelChange != null
    var activeBandIndex by remember { mutableStateOf<Int?>(null) }
    val safePreamp = if (preampGainDb.isFinite()) preampGainDb.coerceIn(-12f, 12f) else 0f
    val combinedPreamp = if (autoEqProfileName != null && isEnabled) {
        safePreamp + autoEqPreampDb
    } else {
        safePreamp
    }
    val activeBand = activeBandIndex?.let { idx -> sortedBands.find { it.index == idx } }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val panelShape = RoundedCornerShape(18.dp)
    Surface(
        color = Color.Transparent,
        shape = panelShape,
        modifier = modifier
            .fillMaxWidth()
            .studioRecessedPanel(
                shape = panelShape,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                isDark = isDark,
                accentGlow = activeLineColor,
                glowAlpha = if (isEnabled) 0.14f else 0.0f
            )
            .testTag("eq_frequency_curve")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "RESPONSE CURVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = activeLineColor
                    )
                    Surface(
                        color = if (isEnabled) activeLineColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (isEnabled) activePreset else "Bypassed",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isEnabled) activeLineColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (!autoEqProfileName.isNullOrBlank() && isEnabled) {
                        Surface(
                            color = secondaryLineColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("eq_curve_autoeq_badge")
                        ) {
                            Text(
                                text = "AutoEq",
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryLineColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                if (activeBand != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("eq_curve_active_badge")
                    ) {
                        Text(
                            text = String.format(
                                java.util.Locale.US,
                                "%s · %+.1fdB",
                                formatFrequencyHz(activeBand.centerFreqHz),
                                activeBand.levelMb / 100f
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Text(
                        text = if (abs(combinedPreamp) >= 0.1f) {
                            String.format(java.util.Locale.US, "Pre %+.1fdB", combinedPreamp)
                        } else if (isInteractiveDsp) {
                            "Drag curve · ±15 dB"
                        } else {
                            "±15 dB"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (sourceBands.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Frequency curve ready once EQ bands initialize",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .height(104.dp)
                            .width(26.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "+15",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            maxLines = 1
                        )
                        Text(
                            text = "0",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            maxLines = 1
                        )
                        Text(
                            text = "-15",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            maxLines = 1
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(112.dp)
                        .semantics {
                            contentDescription = if (isInteractiveDsp) {
                                "Interactive 10-band equalizer response curve. Drag up or down at any frequency band to adjust gain."
                            } else {
                                "Equalizer response curve preview"
                            }
                        }
                        .pointerInput(isInteractiveDsp, sortedBands) {
                            if (!isInteractiveDsp || sortedBands.isEmpty()) return@pointerInput
                            val padH = 10f
                            val padV = 12f
                            val plotW = (size.width.toFloat() - padH * 2f).coerceAtLeast(1f)
                            val plotH = (size.height.toFloat() - padV * 2f).coerceAtLeast(1f)
                            val minHz = sortedBands.minOf { it.centerFreqHz }.coerceAtLeast(20).toFloat()
                            val maxHz = sortedBands.maxOf { it.centerFreqHz }.coerceAtLeast(minHz.toInt() + 1).toFloat()
                            val logMin = ln(minHz)
                            val logSpan = (ln(maxHz) - logMin).coerceAtLeast(0.1f)
                            val zeroY = padV + plotH * 0.5f
                            val halfPlot = (plotH * 0.48f).coerceAtLeast(1f)

                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                fun applyOffset(pos: Offset) {
                                    val target = sortedBands.minByOrNull { band ->
                                        val bx = padH + ((ln(band.centerFreqHz.coerceAtLeast(20).toFloat()) - logMin) / logSpan) * plotW
                                        abs(bx - pos.x)
                                    } ?: return
                                    val norm = ((zeroY - pos.y) / halfPlot).coerceIn(-1f, 1f)
                                    val snappedMb = (((norm * 1500f) / 25f).roundToInt() * 25).coerceIn(-1500, 1500)
                                    val prevMb = sortedBands.find { it.index == target.index }?.levelMb ?: 0
                                    if (activeBandIndex != target.index) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        activeBandIndex = target.index
                                    } else if ((prevMb < 0 && snappedMb >= 0) || (prevMb > 0 && snappedMb <= 0)) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onDspBandLevelChange?.invoke(target.index, snappedMb)
                                }

                                applyOffset(down.position)
                                down.consume()
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) break
                                    applyOffset(change.position)
                                    change.consume()
                                }
                                activeBandIndex = null
                            }
                        }
                ) {
                    val padH = 10f
                    val padV = 12f
                    val plotW = (size.width - padH * 2f).coerceAtLeast(1f)
                    val plotH = (size.height - padV * 2f).coerceAtLeast(1f)
                    val zeroY = padV + plotH * 0.5f

                    val minHz = sourceBands.minOf { it.centerFreqHz }.coerceAtLeast(20).toFloat()
                    val maxHz = sourceBands.maxOf { it.centerFreqHz }.coerceAtLeast(minHz.toInt() + 1).toFloat()
                    val logMin = ln(minHz)
                    val logSpan = (ln(maxHz) - logMin).coerceAtLeast(0.1f)

                    listOf(62f, 250f, 1000f, 4000f, 16000f).forEach { freq ->
                        if (freq in minHz..maxHz) {
                            val gx = padH + ((ln(freq) - logMin) / logSpan) * plotW
                            drawLine(
                                color = gridColor,
                                start = Offset(gx, padV),
                                end = Offset(gx, padV + plotH),
                                strokeWidth = 1.2f
                            )
                        }
                    }

                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    drawLine(
                        color = gridColor,
                        start = Offset(padH, padV),
                        end = Offset(padH + plotW, padV),
                        strokeWidth = 1f,
                        pathEffect = dashEffect
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(padH, padV + plotH),
                        end = Offset(padH + plotW, padV + plotH),
                        strokeWidth = 1f,
                        pathEffect = dashEffect
                    )
                    drawLine(
                        color = zeroLineColor,
                        start = Offset(padH, zeroY),
                        end = Offset(padH + plotW, zeroY),
                        strokeWidth = 1.6f
                    )

                    fun sampleHardwareContribution(freqHz: Int): Float {
                        if (bands.isEmpty() || sourceBands === bands) return 0f
                        val logTarget = ln(freqHz.coerceAtLeast(20).toFloat())
                        var weightedSum = 0f
                        var weightTotal = 0f
                        bands.forEach { hw ->
                            val dist = abs(ln(hw.centerFreqHz.coerceAtLeast(20).toFloat()) - logTarget)
                            val weight = 1f / (1f + dist * dist * 2.4f)
                            weightedSum += (hw.levelMb / 100f) * weight
                            weightTotal += weight
                        }
                        return if (weightTotal > 0f) weightedSum / weightTotal else 0f
                    }

                    val points = sortedBands.map { band ->
                        val x = padH + ((ln(band.centerFreqHz.coerceAtLeast(20).toFloat()) - logMin) / logSpan) * plotW
                        val primaryDb = band.levelMb / 100f
                        val hwDb = if (bands.isNotEmpty() && sourceBands !== bands) {
                            sampleHardwareContribution(band.centerFreqHz) * 0.55f
                        } else 0f
                        val combinedDb = if (isEnabled) {
                            (primaryDb + hwDb).coerceIn(-15f, 15f)
                        } else {
                            0f
                        }
                        val normalized = (combinedDb / 15f).coerceIn(-1f, 1f)
                        val y = zeroY - (normalized * (plotH * 0.48f))
                        Triple(band.index, Offset(x, y), combinedDb)
                    }

                    if (points.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(points.first().second.x, points.first().second.y)
                            for (i in 0 until points.lastIndex) {
                                val p0 = points[i].second
                                val p1 = points[i + 1].second
                                val midX = (p0.x + p1.x) * 0.5f
                                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(points.last().second.x, zeroY)
                            lineTo(points.first().second.x, zeroY)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    activeLineColor.copy(alpha = if (isEnabled) 0.28f else 0.08f),
                                    secondaryLineColor.copy(alpha = if (isEnabled) 0.10f else 0.03f)
                                )
                            )
                        )

                        // Multi-pass phosphor halo under EQ response curve
                        if (isEnabled) {
                            drawPath(
                                path = linePath,
                                color = activeLineColor.copy(alpha = 0.14f),
                                style = Stroke(
                                    width = 16f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                            drawPath(
                                path = linePath,
                                color = activeLineColor.copy(alpha = 0.28f),
                                style = Stroke(
                                    width = 8f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        drawPath(
                            path = linePath,
                            color = activeLineColor,
                            style = Stroke(
                                width = 3.5f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        points.forEach { (bandIdx, pt, db) ->
                            val isActiveNode = activeBandIndex == bandIdx
                            val isBoostedOrCut = isEnabled && abs(db) >= 0.4f
                            if (isActiveNode) {
                                drawLine(
                                    color = secondaryLineColor.copy(alpha = 0.22f),
                                    start = Offset(pt.x, padV),
                                    end = Offset(pt.x, padV + plotH),
                                    strokeWidth = 7f
                                )
                                drawLine(
                                    color = secondaryLineColor.copy(alpha = 0.72f),
                                    start = Offset(pt.x, padV),
                                    end = Offset(pt.x, padV + plotH),
                                    strokeWidth = 1.6f
                                )
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(secondaryLineColor.copy(alpha = 0.48f), Color.Transparent),
                                        center = pt,
                                        radius = 20f
                                    ),
                                    radius = 20f,
                                    center = pt
                                )
                            } else if (isBoostedOrCut) {
                                drawCircle(
                                    color = activeLineColor.copy(alpha = 0.30f),
                                    radius = 9.5f,
                                    center = pt
                                )
                            }
                            drawCircle(
                                color = if (isActiveNode || isBoostedOrCut) secondaryLineColor else activeLineColor,
                                radius = if (isActiveNode) 6f else if (isBoostedOrCut) 4.5f else 3f,
                                center = pt
                            )
                        }
                    }
                }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 32.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("31 Hz", "125 Hz", "500 Hz", "2 kHz", "16 kHz").forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
