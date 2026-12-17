package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioOutputRoute
import com.example.data.model.EqualizerBandUi
import com.example.data.model.EqualizerState
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.util.formatFrequencyHz
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EqualizerBottomSheet(
    equalizerState: EqualizerState,
    presets: List<String>,
    onDismiss: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (String) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit = {},
    stereoBalance: Float = 0.0f,
    onStereoBalanceChange: (Float) -> Unit = {},
    preampGainDb: Float = 0.0f,
    onPreampGainChange: (Float) -> Unit = {},
    monoDownmixEnabled: Boolean = false,
    onMonoDownmixChange: (Boolean) -> Unit = {},
    onSaveCustomPreset: (String) -> Unit = {},
    onDeleteCustomPreset: (String) -> Unit = {},
    onDspBandLevelChange: (Int, Int) -> Unit = { _, _ -> },
    onResetDspBands: () -> Unit = {},
    onStereoWidthChange: (Float) -> Unit = {},
    onSelectOutputRoute: (AudioOutputRoute) -> Unit = {},
    onAutoSwitchOutputChange: (Boolean) -> Unit = {},
    onSaveCurrentProfileForRoute: (AudioOutputRoute) -> Unit = {}
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = { WindowInsets.navigationBars }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Equalizer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.equalizer_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { showSaveDialog = true },
                        enabled = equalizerState.bands.isNotEmpty() || equalizerState.dspBands.isNotEmpty(),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("eq_save_preset_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.equalizer_save_preset), maxLines = 1)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Switch(
                        checked = equalizerState.isEnabled,
                        onCheckedChange = onToggleEnabled,
                        modifier = Modifier.testTag("eq_master_switch")
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!equalizerState.isEnabled) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("eq_bypass_banner")
                    ) {
                        Text(
                            text = "Studio EQ is bypassed. Toggle the master switch above to engage hardware and 10-band DSP equalization.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                presets.forEach { preset ->
                    val selected = equalizerState.activePreset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("eq_preset_$preset")
                    )
                }
                equalizerState.customPresets.forEach { customName ->
                    val selected = equalizerState.activePreset == customName
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) {
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            }
                        )
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable { onSelectPreset(customName) }
                                    .padding(start = 14.dp, end = 4.dp)
                                    .testTag("eq_custom_preset_$customName"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = customName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            IconButton(
                                onClick = { onDeleteCustomPreset(customName) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("eq_delete_preset_$customName")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Delete preset $customName",
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (equalizerState.statusMessage != null) {
                Text(
                    text = equalizerState.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            EqualizerCurvePreview(
                bands = equalizerState.bands,
                dspBands = equalizerState.dspBands,
                preampGainDb = preampGainDb,
                isEnabled = equalizerState.isEnabled,
                activePreset = equalizerState.activePreset,
                reduceMotion = reduceMotion
            )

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

            // V7: Per-Device Output Route Profiles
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
                        Text(
                            text = stringResource(R.string.equalizer_output_routes),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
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

            // V7: In-App 10-Band Biquad DSP Equalizer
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
        }
    }

    if (showSaveDialog) {
        var presetName by remember { mutableStateOf("") }
        val trimmed = presetName.trim()
        val invalidBuiltin = presets.any { it.equals(trimmed, ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(stringResource(R.string.equalizer_save_preset)) },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset name") },
                    isError = invalidBuiltin,
                    supportingText = if (invalidBuiltin) {
                        { Text("Built-in preset names cannot be overwritten.") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("eq_save_preset_input")
                )
            },
            confirmButton = {
                TextButton(
                    enabled = trimmed.isNotEmpty() && !invalidBuiltin,
                    onClick = {
                        onSaveCustomPreset(trimmed)
                        showSaveDialog = false
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("eq_save_preset_confirm")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSaveDialog = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun EqualizerCurvePreview(
    bands: List<EqualizerBandUi>,
    dspBands: List<EqualizerBandUi>,
    preampGainDb: Float,
    isEnabled: Boolean,
    activePreset: String,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val activeLineColor by animateColorAsState(
        targetValue = if (isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = tween(if (reduceMotion) 0 else 220),
        label = "eq_curve_color"
    )
    val secondaryLineColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val zeroLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)

    val sourceBands = dspBands.ifEmpty { bands }
    val safePreamp = if (preampGainDb.isFinite()) preampGainDb.coerceIn(-12f, 12f) else 0f

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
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
                }
                Text(
                    text = if (abs(safePreamp) >= 0.1f) {
                        String.format(java.util.Locale.US, "Pre %+.1fdB", safePreamp)
                    } else {
                        "±15 dB"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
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

                    // Vertical log grid lines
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

                    // +15dB / -15dB dashed guides + 0dB reference hairline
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

                    val points = sourceBands.sortedBy { it.centerFreqHz }.map { band ->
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
                        Offset(x, y) to combinedDb
                    }

                    if (points.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(points.first().first.x, points.first().first.y)
                            for (i in 0 until points.lastIndex) {
                                val p0 = points[i].first
                                val p1 = points[i + 1].first
                                val midX = (p0.x + p1.x) * 0.5f
                                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(points.last().first.x, zeroY)
                            lineTo(points.first().first.x, zeroY)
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

                        drawPath(
                            path = linePath,
                            color = activeLineColor,
                            style = Stroke(
                                width = 3.5f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        points.forEach { (pt, db) ->
                            val isBoostedOrCut = isEnabled && abs(db) >= 0.4f
                            if (isBoostedOrCut) {
                                drawCircle(
                                    color = activeLineColor.copy(alpha = 0.28f),
                                    radius = 8.5f,
                                    center = pt
                                )
                            }
                            drawCircle(
                                color = if (isBoostedOrCut) secondaryLineColor else activeLineColor,
                                radius = if (isBoostedOrCut) 4.5f else 3f,
                                center = pt
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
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

