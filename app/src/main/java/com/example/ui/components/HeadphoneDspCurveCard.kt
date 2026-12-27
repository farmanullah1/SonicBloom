package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Interactive preview card plotting the headphone crossfeed 700 Hz blend response,
 * the late-night dynamic range leveling transfer curve, and JSON preset share/import actions.
 */
@Composable
fun HeadphoneDspCurveCard(
    crossfeedEnabled: Boolean,
    crossfeedLevel: Float,
    nightLevelingEnabled: Boolean,
    nightLevelingAmount: Float,
    onShareEqPresetJson: () -> Unit,
    onImportEqPresetJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val labelMuted = MaterialTheme.colorScheme.onSurfaceVariant
    val safeCrossfeed = if (crossfeedEnabled) crossfeedLevel.coerceIn(0f, 1f) else 0f
    val safeNight = if (nightLevelingEnabled) nightLevelingAmount.coerceIn(0f, 1f) else 0f

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("headphone_dsp_curve_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DSP Response Preview",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        crossfeedEnabled && nightLevelingEnabled -> "Crossfeed + Night"
                        crossfeedEnabled -> "Crossfeed 700 Hz"
                        nightLevelingEnabled -> "Night Leveler 3.5:1"
                        else -> "Bypass (Flat)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Crossfeed frequency blend preview (20 Hz -> 20 kHz)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Crossfeed Blend",
                        style = MaterialTheme.typography.labelSmall,
                        color = labelMuted
                    )
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp)
                            .semantics {
                                contentDescription = if (crossfeedEnabled) {
                                    "Crossfeed blend curve active at ${(safeCrossfeed * 100).toInt()} percent"
                                } else {
                                    "Crossfeed blend curve bypassed"
                                }
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        // Reference horizontal guides
                        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        drawLine(gridColor, Offset(0f, h * 0.25f), Offset(w, h * 0.25f), 1.dp.toPx(), pathEffect = dash)
                        drawLine(gridColor, Offset(0f, h * 0.55f), Offset(w, h * 0.55f), 1.dp.toPx())
                        drawLine(gridColor, Offset(0f, h * 0.85f), Offset(w, h * 0.85f), 1.dp.toPx(), pathEffect = dash)

                        val path = Path()
                        val minLog = ln(20.0)
                        val maxLog = ln(20_000.0)
                        val cutoffHz = 700.0
                        val steps = 40
                        for (i in 0..steps) {
                            val t = i / steps.toFloat()
                            val freq = kotlin.math.exp(minLog + (maxLog - minLog) * t)
                            // First-order low-pass bleed magnitude for opposite channel feed
                            val lpf = 1.0 / sqrt(1.0 + (freq / cutoffHz).pow(2.0))
                            val effective = safeCrossfeed * lpf.toFloat()
                            val x = w * t
                            val y = h * (0.85f - effective * 0.65f)
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = if (crossfeedEnabled) primary else gridColor,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "20 Hz      700 Hz      20 kHz",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = labelMuted,
                        maxLines = 1
                    )
                }

                // Night dynamic range compression transfer curve (-48 dB -> 0 dB)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Night Transfer",
                        style = MaterialTheme.typography.labelSmall,
                        color = labelMuted
                    )
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp)
                            .semantics {
                                contentDescription = if (nightLevelingEnabled) {
                                    "Night dynamic leveling curve active at ${(safeNight * 100).toInt()} percent"
                                } else {
                                    "Night dynamic leveling bypassed"
                                }
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        // Unity 1:1 line
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, h * 0.88f),
                            end = Offset(w, h * 0.12f),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = dash
                        )
                        val path = Path()
                        val minDb = -48f
                        val thresholdDb = -20f + (1f - safeNight) * 14f
                        val ratio = 1f + safeNight * 2.5f // up to 3.5:1
                        val makeupDb = safeNight * 4.5f
                        val steps = 32
                        for (i in 0..steps) {
                            val t = i / steps.toFloat()
                            val inDb = minDb * (1f - t)
                            val over = (inDb - thresholdDb).coerceAtLeast(0f)
                            val compressedDb = (inDb - over + (over / ratio) + makeupDb).coerceIn(minDb, 0f)
                            val yNorm = (compressedDb - minDb) / -minDb
                            val x = w * t
                            val y = h * (0.88f - yNorm * 0.76f)
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = if (nightLevelingEnabled) tertiary else gridColor,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "-48 dB      In/Out      0 dB",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = labelMuted,
                        maxLines = 1
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onShareEqPresetJson,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("eq_share_json_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("  Share JSON", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onImportEqPresetJson,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("eq_import_json_button")
                ) {
                    Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("  Import JSON", maxLines = 1)
                }
            }
        }
    }
}
