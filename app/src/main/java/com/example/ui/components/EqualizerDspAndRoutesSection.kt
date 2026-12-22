package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioOutputRoute
import com.example.data.model.EqualizerState
import com.example.ui.util.formatFrequencyHz
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EqualizerOutputRoutesCard(
    equalizerState: EqualizerState,
    onSelectOutputRoute: (AudioOutputRoute) -> Unit,
    onAutoSwitchOutputChange: (Boolean) -> Unit,
    onSaveCurrentProfileForRoute: (AudioOutputRoute) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.equalizer_output_routes),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val activeBoundAutoEq = equalizerState.routeAutoEqBindings[equalizerState.activeOutputRoute]
                    if (activeBoundAutoEq != null || equalizerState.activeOutputDeviceLabel.isNotBlank()) {
                        Text(
                            text = if (activeBoundAutoEq != null) {
                                "${equalizerState.activeOutputDeviceLabel} • AutoEq: $activeBoundAutoEq"
                            } else {
                                equalizerState.activeOutputDeviceLabel
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TextButton(
                    onClick = { onSaveCurrentProfileForRoute(equalizerState.activeOutputRoute) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("eq_save_route_button")
                ) {
                    Text(stringResource(R.string.equalizer_save_route_profile))
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AudioOutputRoute.entries.forEach { route ->
                    val selected = equalizerState.activeOutputRoute == route
                    val icon = when (route) {
                        AudioOutputRoute.SPEAKER -> Icons.Filled.Speaker
                        AudioOutputRoute.WIRED -> Icons.Filled.Headphones
                        AudioOutputRoute.BLUETOOTH -> Icons.Filled.Bluetooth
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectOutputRoute(route) },
                        leadingIcon = {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(route.displayName, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier.testTag("eq_route_${route.name}")
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.equalizer_auto_switch_route),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.equalizer_auto_switch_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = equalizerState.autoSwitchByOutput,
                    onCheckedChange = onAutoSwitchOutputChange,
                    modifier = Modifier.testTag("eq_auto_switch_route")
                )
            }
        }
    }
}

@Composable
internal fun EqualizerDspBandsCard(
    equalizerState: EqualizerState,
    onDspBandLevelChange: (Int, Int) -> Unit,
    onResetDspBands: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (equalizerState.isEnabled) 1f else 0.58f)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.equalizer_10band_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.equalizer_10band_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onResetDspBands,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("eq_dsp_reset_button")
                ) {
                    Text(stringResource(R.string.equalizer_reset_dsp))
                }
            }

            equalizerState.dspBands.forEach { band ->
                val dbValue = band.levelMb / 100f
                var lastDspMb by remember(band.index) { mutableIntStateOf(band.levelMb) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatFrequencyHz(band.centerFreqHz),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(56.dp)
                    )
                    Slider(
                        value = band.levelMb.toFloat().coerceIn(-1500f, 1500f),
                        onValueChange = { raw ->
                            val nextMb = raw.roundToInt()
                            if ((lastDspMb < 0 && nextMb >= 0) || (lastDspMb > 0 && nextMb <= 0)) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            lastDspMb = nextMb
                            onDspBandLevelChange(band.index, nextMb)
                        },
                        valueRange = -1500f..1500f,
                        enabled = equalizerState.isEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.tertiary,
                            activeTrackColor = MaterialTheme.colorScheme.tertiary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("eq_dsp_band_${band.index}")
                    )
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 58.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = equalizerState.isEnabled && band.levelMb != 0) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDspBandLevelChange(band.index, 0)
                            },
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Text(
                            text = String.format(java.util.Locale.US, "%+.1fdB", dbValue),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = if (band.levelMb != 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        }
    }
}
