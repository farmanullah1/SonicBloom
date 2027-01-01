package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.GradientStyleConfig
import com.example.ui.theme.LocalHapticStrength
import com.example.ui.theme.performStudioHaptic
import com.example.ui.util.ThemeColorMath

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioGradientBuilderSection(
    gradient: GradientStyleConfig,
    borderThicknessDp: Float,
    swatches: List<String>,
    onUpdateGradient: (GradientStyleConfig) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val hapticStrength = LocalHapticStrength.current
    var selectedStop by remember { mutableIntStateOf(1) }
    val activeHex = when (selectedStop) {
        2 -> gradient.stop2Hex
        3 -> gradient.stop3Hex
        else -> gradient.stop1Hex
    }
    var stopHexDraft by remember(selectedStop, activeHex) { mutableStateOf(activeHex) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Custom Background Gradient", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Override backdrop with 2 or 3 angled color stops",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = gradient.enabled,
                onCheckedChange = {
                    performStudioHaptic(haptics, hapticStrength)
                    onUpdateGradient(gradient.copy(enabled = it))
                },
                modifier = Modifier.testTag("gradient_enabled_switch")
            )
        }

        if (gradient.enabled) {
            val c1 = ThemeColorMath.parseComposeColorOrNull(gradient.stop1Hex) ?: MaterialTheme.colorScheme.primary
            val c2 = ThemeColorMath.parseComposeColorOrNull(gradient.stop2Hex) ?: MaterialTheme.colorScheme.background
            val c3 = ThemeColorMath.parseComposeColorOrNull(gradient.stop3Hex) ?: MaterialTheme.colorScheme.secondary
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.horizontalGradient(
                            if (gradient.useThreeStops) listOf(c1, c2, c3) else listOf(c1, c2)
                        )
                    )
                    .border(borderThicknessDp.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .testTag("gradient_live_strip")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Use 3 color stops", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = gradient.useThreeStops,
                    onCheckedChange = { threeStops ->
                        if (!threeStops && selectedStop == 3) selectedStop = 1
                        onUpdateGradient(gradient.copy(useThreeStops = threeStops))
                    },
                    modifier = Modifier.testTag("gradient_three_stops_switch")
                )
            }

            // Stop selector pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val stopCount = if (gradient.useThreeStops) 3 else 2
                (1..stopCount).forEach { idx ->
                    val hex = when (idx) {
                        2 -> gradient.stop2Hex
                        3 -> gradient.stop3Hex
                        else -> gradient.stop1Hex
                    }
                    val dot = ThemeColorMath.parseComposeColorOrNull(hex) ?: Color.Gray
                    FilterChip(
                        selected = selectedStop == idx,
                        onClick = {
                            performStudioHaptic(haptics, hapticStrength)
                            selectedStop = idx
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(dot)
                                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            )
                        },
                        label = { Text("Stop $idx", maxLines = 1) },
                        modifier = Modifier.testTag("gradient_stop_chip_$idx")
                    )
                }
            }

            OutlinedTextField(
                value = stopHexDraft,
                onValueChange = { raw ->
                    stopHexDraft = raw.take(7)
                    ThemeColorMath.sanitizeHexColorOrNull(stopHexDraft)?.let { valid ->
                        onUpdateGradient(applyStopHex(gradient, selectedStop, valid))
                    }
                },
                label = { Text("Stop $selectedStop hex") },
                placeholder = { Text("#1B1608") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gradient_stop_hex_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                swatches.forEach { swatchHex ->
                    val c = ThemeColorMath.parseComposeColorOrNull(swatchHex) ?: Color.Gray
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(c)
                            .border(
                                width = if (activeHex.equals(swatchHex, ignoreCase = true)) 2.dp else 1.dp,
                                color = if (activeHex.equals(swatchHex, ignoreCase = true)) {
                                    MaterialTheme.colorScheme.primary
                                } else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            )
                            .clickable {
                                performStudioHaptic(haptics, hapticStrength)
                                stopHexDraft = swatchHex
                                onUpdateGradient(applyStopHex(gradient, selectedStop, swatchHex))
                            }
                            .testTag("gradient_swatch_${swatchHex.removePrefix("#").lowercase()}")
                    )
                }
            }

            StudioSliderRow(
                label = "Gradient angle",
                valueLabel = "${gradient.angleDegrees.toInt()}°",
                value = gradient.angleDegrees,
                valueRange = 0f..355f,
                testTag = "gradient_angle_slider",
                onValueChange = { onUpdateGradient(gradient.copy(angleDegrees = it)) }
            )
            StudioSliderRow(
                label = "Gradient blend",
                valueLabel = "${(gradient.softness * 100).toInt()}%",
                value = gradient.softness,
                valueRange = 0.1f..1.0f,
                testTag = "gradient_softness_slider",
                onValueChange = { onUpdateGradient(gradient.copy(softness = it)) }
            )
        }
    }
}

private fun applyStopHex(
    gradient: GradientStyleConfig,
    stopIndex: Int,
    hex: String
): GradientStyleConfig = when (stopIndex) {
    2 -> gradient.copy(stop2Hex = hex)
    3 -> gradient.copy(stop3Hex = hex)
    else -> gradient.copy(stop1Hex = hex)
}
