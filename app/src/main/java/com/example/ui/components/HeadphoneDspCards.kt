package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.SUB_BASS_MONO_OPTIONS_HZ
import com.example.data.model.SpatialSoundstagePreset
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Compact live peak headroom & clipping indicator badge for Now Playing and Equalizer.
 */
@Composable
fun LivePeakHeadroomBadge(
    meter: AudioMeterSnapshot,
    modifier: Modifier = Modifier
) {
    val peakDb = meter.peakDb
    val isClipping = meter.isClipping || peakDb >= -0.35f
    val isHot = !isClipping && peakDb >= -3.0f
    val bgColor = when {
        isClipping -> MaterialTheme.colorScheme.errorContainer
        isHot -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = when {
        isClipping -> MaterialTheme.colorScheme.onErrorContainer
        isHot -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val labelText = if (isClipping) {
        "CLIP ${String.format(Locale.US, "%+.1f", peakDb)} dB"
    } else if (peakDb <= -59.5f) {
        "PK -- dB"
    } else {
        "PK ${String.format(Locale.US, "%.1f", peakDb)} dB"
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isClipping) MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = modifier.testTag("live_peak_headroom_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isClipping) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = "Audio clipping detected",
                    tint = fgColor,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = labelText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = if (isClipping) FontWeight.Bold else FontWeight.Medium
                ),
                color = fgColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Equalizer card controlling Bauer-inspired headphone crossfeed and late-night dynamic leveling.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EqualizerHeadphoneErgonomicsCard(
    crossfeedEnabled: Boolean,
    crossfeedStrength: Float,
    nightCompressorEnabled: Boolean,
    liveMeter: AudioMeterSnapshot?,
    onCrossfeedEnabledChange: (Boolean) -> Unit,
    onCrossfeedStrengthChange: (Float) -> Unit,
    onNightCompressorChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    tubeWarmthStrength: Float = 0f,
    roomAmbienceStrength: Float = 0f,
    onTubeWarmthChange: ((Float) -> Unit)? = null,
    onRoomAmbienceChange: ((Float) -> Unit)? = null,
    subBassMonoCutoffHz: Int = 0,
    onSubBassMonoCutoffChange: ((Int) -> Unit)? = null,
    spatialSoundstagePreset: SpatialSoundstagePreset = SpatialSoundstagePreset.OFF,
    onApplySpatialSoundstagePreset: ((SpatialSoundstagePreset) -> Unit)? = null,
    volumeCapDb: Float = 0f,
    stereoSwapChannels: Boolean = false,
    phaseInvertEnabled: Boolean = false,
    onVolumeCapDbChange: ((Float) -> Unit)? = null,
    onStereoSwapChannelsChange: ((Boolean) -> Unit)? = null,
    onPhaseInvertEnabledChange: ((Boolean) -> Unit)? = null
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    Surface(
        color = androidx.compose.ui.graphics.Color.Transparent,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.56f else 0.78f,
                accentColor = MaterialTheme.colorScheme.primary
            )
            .testTag("eq_headphone_ergonomics_card")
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
                    text = "Headphone Ergonomics",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (liveMeter != null) {
                    LivePeakHeadroomBadge(meter = liveMeter)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Headphones,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Headphone Crossfeed",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Soft L/R blend below 700 Hz for natural staging",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = crossfeedEnabled,
                    onCheckedChange = onCrossfeedEnabledChange,
                    modifier = Modifier.testTag("eq_crossfeed_switch")
                )
            }

            if (crossfeedEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Blend",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(48.dp)
                    )
                    Slider(
                        value = crossfeedStrength.coerceIn(0f, 1f),
                        onValueChange = onCrossfeedStrengthChange,
                        valueRange = 0f..1f,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("eq_crossfeed_slider")
                    )
                    Text(
                        text = "${(crossfeedStrength.coerceIn(0f, 1f) * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(42.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bedtime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Late-Night Leveling",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tames loud peaks and lifts quiet passages smoothly",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = nightCompressorEnabled,
                    onCheckedChange = onNightCompressorChange,
                    modifier = Modifier.testTag("eq_night_compressor_switch")
                )
            }

            if (onTubeWarmthChange != null) {
                AnalogStageSliderRow(
                    icon = Icons.Filled.Whatshot,
                    title = "Tube Warmth",
                    value = tubeWarmthStrength,
                    onValueChange = onTubeWarmthChange,
                    testTag = "eq_tube_warmth_slider"
                )
            }

            if (onRoomAmbienceChange != null) {
                AnalogStageSliderRow(
                    icon = Icons.Filled.SurroundSound,
                    title = "Room Ambience",
                    value = roomAmbienceStrength,
                    onValueChange = onRoomAmbienceChange,
                    testTag = "eq_room_ambience_slider"
                )
            }

            if (onApplySpatialSoundstagePreset != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Spatial Soundstage",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (spatialSoundstagePreset == SpatialSoundstagePreset.CUSTOM) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("eq_spatial_custom_badge")
                            ) {
                                Text(
                                    text = "Custom",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SpatialSoundstagePreset.selectablePresets.forEach { preset ->
                            FilterChip(
                                selected = spatialSoundstagePreset == preset,
                                onClick = { onApplySpatialSoundstagePreset(preset) },
                                label = { Text(preset.displayName, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("eq_spatial_preset_${preset.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (onSubBassMonoCutoffChange != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Sub-Bass Mono",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Centers low frequencies via Mid/Side high-pass",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SUB_BASS_MONO_OPTIONS_HZ.forEach { cutoffHz ->
                            FilterChip(
                                selected = subBassMonoCutoffHz == cutoffHz,
                                onClick = { onSubBassMonoCutoffChange(cutoffHz) },
                                label = {
                                    Text(
                                        text = if (cutoffHz == 0) "Off" else "$cutoffHz Hz",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        maxLines = 1
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("eq_sub_bass_mono_${cutoffHz}")
                            )
                        }
                    }
                }
            }

            StudioUtilitySafetySection(
                volumeCapDb = volumeCapDb,
                volumeGuardActive = liveMeter?.volumeGuardActive == true,
                stereoSwapChannels = stereoSwapChannels,
                phaseInvertEnabled = phaseInvertEnabled,
                onVolumeCapDbChange = onVolumeCapDbChange,
                onStereoSwapChannelsChange = onStereoSwapChannelsChange,
                onPhaseInvertEnabledChange = onPhaseInvertEnabledChange
            )
        }
    }
}

@Composable
private fun AnalogStageSliderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    val clamped = value.coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = if (clamped < 0.01f) "Off" else "${(clamped * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = if (clamped < 0.01f) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = clamped,
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
