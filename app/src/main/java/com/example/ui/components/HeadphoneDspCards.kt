package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioMeterSnapshot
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
@Composable
fun EqualizerHeadphoneErgonomicsCard(
    crossfeedEnabled: Boolean,
    crossfeedStrength: Float,
    nightCompressorEnabled: Boolean,
    liveMeter: AudioMeterSnapshot?,
    onCrossfeedEnabledChange: (Boolean) -> Unit,
    onCrossfeedStrengthChange: (Float) -> Unit,
    onNightCompressorChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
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
        }
    }
}
