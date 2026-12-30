package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SleepTimerState
import com.example.ui.util.formatClockEta
import com.example.ui.util.formatDurationMs

@Composable
fun SleepTimerDialog(
    sleepTimer: SleepTimerState,
    onDismiss: () -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onCancelTimer: () -> Unit,
    onToggleFadeOut: (Boolean) -> Unit = {},
    onToggleAutoBookmark: (Boolean) -> Unit = {}
) {
    val durations = listOf(15, 30, 45, 60)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dialogShape = RoundedCornerShape(28.dp)
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = dialogShape,
        modifier = Modifier
            .widthIn(max = 600.dp)
            .liquidGlassSurface(
                shape = dialogShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surface,
                surfaceAlpha = if (isDark) 0.90f else 0.95f,
                accentColor = MaterialTheme.colorScheme.primary,
                accentRimAlpha = 0.16f
            ),
        containerColor = Color.Transparent,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        icon = {
            Icon(
                Icons.Filled.Timer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(stringResource(R.string.sleep_timer_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (sleepTimer.isActive) {
                    val statusText = if (sleepTimer.stopAfterCurrentTrack) {
                        "Active: Stopping after current track"
                    } else {
                        "Active: ${formatDurationMs(sleepTimer.remainingMs)} remaining"
                    }
                    Column(
                        modifier = Modifier.padding(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        if (!sleepTimer.stopAfterCurrentTrack) {
                            Text(
                                text = "Stops around ${formatClockEta(sleepTimer.remainingMs)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("sleep_timer_eta_label")
                            )
                        }
                    }
                }

                durations.forEach { minutes ->
                    ListItem(
                        headlineContent = {
                            Text(
                                stringResource(R.string.sleep_timer_minutes, minutes),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectMinutes(minutes)
                                onDismiss()
                            }
                            .testTag("sleep_timer_${minutes}m")
                    )
                }

                ListItem(
                    headlineContent = {
                        Text(
                            stringResource(R.string.sleep_timer_end_of_track),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onSelectEndOfTrack()
                            onDismiss()
                        }
                        .testTag("sleep_timer_end_of_track")
                )

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    modifier = Modifier.padding(vertical = 6.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.sleep_timer_fade_out),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Gently lower volume over the final 15 seconds",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = sleepTimer.fadeOutEnabled,
                        onCheckedChange = onToggleFadeOut,
                        modifier = Modifier.testTag("sleep_timer_fade_switch")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.sleep_timer_auto_bookmark),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.sleep_timer_auto_bookmark_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = sleepTimer.autoBookmarkOnSleep,
                        onCheckedChange = onToggleAutoBookmark,
                        modifier = Modifier.testTag("sleep_timer_auto_bookmark_switch")
                    )
                }

                if (sleepTimer.isActive) {
                    ListItem(
                        headlineContent = {
                            Text(
                                text = stringResource(R.string.sleep_timer_off),
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onCancelTimer()
                                onDismiss()
                            }
                            .testTag("sleep_timer_cancel")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun PlaybackSpeedDialog(
    currentSpeed: Float,
    onDismiss: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    currentPitch: Float = 1.0f,
    skipSilenceEnabled: Boolean = false,
    onSelectPitch: (Float) -> Unit = {},
    onToggleSkipSilence: (Boolean) -> Unit = {},
    hasSavedTrackMemory: Boolean = false,
    savedPreampDb: Float = 0f,
    onResetTrackMemory: (() -> Unit)? = null
) {
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    val safeSpeed = if (currentSpeed.isFinite()) currentSpeed.coerceIn(0.5f, 2.0f) else 1.0f
    val safePitch = if (currentPitch.isFinite()) currentPitch.coerceIn(0.5f, 2.0f) else 1.0f
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dialogShape = RoundedCornerShape(28.dp)
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = dialogShape,
        modifier = Modifier
            .widthIn(max = 600.dp)
            .liquidGlassSurface(
                shape = dialogShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surface,
                surfaceAlpha = if (isDark) 0.90f else 0.95f,
                accentColor = MaterialTheme.colorScheme.secondary,
                accentRimAlpha = 0.16f
            ),
        containerColor = Color.Transparent,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text("Speed, Pitch & Timing") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (hasSavedTrackMemory) {
                    androidx.compose.material3.Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("track_memory_saved_badge")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val preampNote = if (kotlin.math.abs(savedPreampDb) >= 0.05f) {
                                String.format(java.util.Locale.US, " • Preamp %+.1f dB", savedPreampDb)
                            } else ""
                            Text(
                                text = "Saved for this track$preampNote",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            if (onResetTrackMemory != null) {
                                TextButton(
                                    onClick = onResetTrackMemory,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("track_memory_reset_button")
                                ) {
                                    Text("Reset")
                                }
                            }
                        }
                    }
                }
                Text(
                    text = "Playback Speed",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    speeds.forEach { speed ->
                        val selected = kotlin.math.abs(safeSpeed - speed) < 0.05f
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSpeed(speed) },
                            label = { Text("${speed}x", maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("speed_option_$speed")
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.pitch_control_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = String.format(java.util.Locale.US, "%.2fx", safePitch),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.secondary
                            )
                            if (kotlin.math.abs(safePitch - 1.0f) >= 0.03f) {
                                TextButton(
                                    onClick = { onSelectPitch(1.0f) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("pitch_reset_button")
                                ) {
                                    Text("1.0x")
                                }
                            }
                        }
                    }
                    Slider(
                        value = safePitch,
                        onValueChange = { onSelectPitch(it.coerceIn(0.5f, 2.0f)) },
                        valueRange = 0.5f..2.0f,
                        steps = 14,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.testTag("playback_pitch_slider")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.skip_silence_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Trim quiet pauses between spoken or acoustic sections",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = skipSilenceEnabled,
                        onCheckedChange = onToggleSkipSilence,
                        modifier = Modifier.testTag("skip_silence_switch")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                Text(
                    text = "Quick Mood Presets",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val moodPresets = listOf(
                        Triple("natural", "Natural", 1.0f to 1.0f),
                        Triple("slowed", "Slowed", 0.85f to 0.92f),
                        Triple("nightcore", "Nightcore", 1.25f to 1.15f),
                        Triple("podcast", "Podcast 1.5x", 1.5f to 1.0f)
                    )
                    moodPresets.forEach { (id, label, pair) ->
                        val (presetSpeed, presetPitch) = pair
                        val isMatch = kotlin.math.abs(safeSpeed - presetSpeed) < 0.03f &&
                            kotlin.math.abs(safePitch - presetPitch) < 0.03f
                        FilterChip(
                            selected = isMatch,
                            onClick = {
                                onSelectSpeed(presetSpeed)
                                onSelectPitch(presetPitch)
                            },
                            label = { Text(label, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.testTag("speed_preset_$id")
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Done")
            }
        }
    )
}
