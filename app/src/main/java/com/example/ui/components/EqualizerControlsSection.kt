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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableFloatStateOf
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
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun EqualizerHardwareCard(
    equalizerState: EqualizerState,
    onBandLevelChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!equalizerState.isAvailable || equalizerState.bands.isEmpty()) {
                Text(
                    text = stringResource(R.string.equalizer_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val safeMin = equalizerState.minLevelMb.toFloat()
                    val safeMax = equalizerState.maxLevelMb.toFloat().coerceAtLeast(safeMin + 100f)
                    equalizerState.bands.forEach { band ->
                        val dbValue = band.levelMb / 100f
                        var lastBandMb by remember(band.index) { mutableIntStateOf(band.levelMb) }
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
                                value = band.levelMb.toFloat().coerceIn(safeMin, safeMax),
                                onValueChange = { raw ->
                                    val nextMb = raw.roundToInt()
                                    if ((lastBandMb < 0 && nextMb >= 0) || (lastBandMb > 0 && nextMb <= 0)) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    lastBandMb = nextMb
                                    onBandLevelChange(band.index, nextMb)
                                },
                                valueRange = safeMin..safeMax,
                                enabled = equalizerState.isEnabled,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("eq_band_${band.index}")
                            )
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 58.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = equalizerState.isEnabled && band.levelMb != 0) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onBandLevelChange(band.index, 0)
                                    },
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Text(
                                    text = String.format(java.util.Locale.US, "%+.1fdB", dbValue),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = if (band.levelMb != 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.equalizer_bass_boost),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val safeBass = equalizerState.bassBoostStrength.coerceIn(0, 1000)
                    Text(
                        text = "${(safeBass / 10)}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = equalizerState.bassBoostStrength.coerceIn(0, 1000).toFloat(),
                    onValueChange = { onBassBoostChange(it.roundToInt()) },
                    valueRange = 0f..1000f,
                    enabled = equalizerState.isEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary
                    ),
                    modifier = Modifier.testTag("eq_bass_boost_slider")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.equalizer_virtualizer),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val safeVirt = equalizerState.virtualizerStrength.coerceIn(0, 1000)
                    Text(
                        text = "${(safeVirt / 10)}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                Slider(
                    value = equalizerState.virtualizerStrength.coerceIn(0, 1000).toFloat(),
                    onValueChange = { onVirtualizerChange(it.roundToInt()) },
                    valueRange = 0f..1000f,
                    enabled = equalizerState.isEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.tertiary,
                        activeTrackColor = MaterialTheme.colorScheme.tertiary
                    ),
                    modifier = Modifier.testTag("eq_virtualizer_slider")
                )
                if (!equalizerState.virtualizerAvailable && equalizerState.isAvailable) {
                    Text(
                        text = "Spatial virtualizer activates automatically on headphones or supported stereo routes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun EqualizerSpatialCard(
    equalizerState: EqualizerState,
    stereoBalance: Float,
    preampGainDb: Float,
    monoDownmixEnabled: Boolean,
    onStereoBalanceChange: (Float) -> Unit,
    onPreampGainChange: (Float) -> Unit,
    onStereoWidthChange: (Float) -> Unit,
    onMonoDownmixChange: (Boolean) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val safeBalance = if (stereoBalance.isFinite()) stereoBalance.coerceIn(-1f, 1f) else 0f
                var lastBalance by remember { mutableFloatStateOf(safeBalance) }
                val balanceLabel = when {
                    abs(safeBalance) < 0.03f -> "Center"
                    safeBalance < 0f -> "L ${(abs(safeBalance) * 100).roundToInt()}%"
                    else -> "R ${(safeBalance * 100).roundToInt()}%"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.equalizer_stereo_balance),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = balanceLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (abs(safeBalance) >= 0.03f) {
                            TextButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onStereoBalanceChange(0f)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("eq_balance_reset")
                            ) {
                                Text("Center")
                            }
                        }
                    }
                }
                Slider(
                    value = safeBalance,
                    onValueChange = { raw ->
                        val next = raw.coerceIn(-1f, 1f)
                        if ((lastBalance < 0f && next >= 0f) || (lastBalance > 0f && next <= 0f)) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        lastBalance = next
                        onStereoBalanceChange(next)
                    },
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("eq_stereo_balance_slider")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val clampedPreamp = if (preampGainDb.isFinite()) preampGainDb.coerceIn(-12f, 12f) else 0f
                var lastPreamp by remember { mutableFloatStateOf(clampedPreamp) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.equalizer_preamp),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = String.format(java.util.Locale.US, "%+.1f dB", clampedPreamp),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (abs(clampedPreamp) >= 0.25f) {
                            TextButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPreampGainChange(0f)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("eq_preamp_reset")
                            ) {
                                Text("0 dB")
                            }
                        }
                    }
                }
                Slider(
                    value = clampedPreamp,
                    onValueChange = { raw ->
                        val next = raw.coerceIn(-12f, 12f)
                        if ((lastPreamp < 0f && next >= 0f) || (lastPreamp > 0f && next <= 0f)) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        lastPreamp = next
                        onPreampGainChange(next)
                    },
                    valueRange = -12f..12f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("eq_preamp_slider")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val safeWidth = if (equalizerState.stereoWidth.isFinite()) equalizerState.stereoWidth.coerceIn(0f, 2f) else 1f
                var lastWidth by remember { mutableFloatStateOf(safeWidth) }
                val widthPercent = (safeWidth * 100f).roundToInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.equalizer_stereo_width),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "$widthPercent%",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.secondary
                        )
                        if (abs(safeWidth - 1.0f) >= 0.05f) {
                            TextButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onStereoWidthChange(1.0f)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("eq_stereo_width_reset")
                            ) {
                                Text("100%")
                            }
                        }
                    }
                }
                Slider(
                    value = safeWidth,
                    onValueChange = { raw ->
                        val next = raw.coerceIn(0f, 2f)
                        if ((lastWidth < 1f && next >= 1f) || (lastWidth > 1f && next <= 1f)) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        lastWidth = next
                        onStereoWidthChange(next)
                    },
                    valueRange = 0f..2f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary
                    ),
                    modifier = Modifier.testTag("eq_stereo_width_slider")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.equalizer_mono_downmix),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Sum stereo channels cleanly for single-earbud listening",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = monoDownmixEnabled,
                    onCheckedChange = onMonoDownmixChange,
                    modifier = Modifier.testTag("eq_mono_downmix_switch")
                )
            }
        }
    }
}

