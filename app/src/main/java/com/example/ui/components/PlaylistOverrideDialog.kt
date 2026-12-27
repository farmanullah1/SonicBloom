package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.PlaylistPlaybackOverride
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Configures optional per-playlist crossfade duration and playback speed overrides.
 */
@Composable
fun PlaylistOverrideDialog(
    playlistName: String,
    currentOverride: PlaylistPlaybackOverride,
    onSave: (PlaylistPlaybackOverride) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var crossfadeEnabled by remember(currentOverride) {
        mutableStateOf(currentOverride.crossfadeSeconds != null)
    }
    var crossfadeSeconds by remember(currentOverride) {
        mutableFloatStateOf((currentOverride.crossfadeSeconds ?: 4).toFloat())
    }
    var speedEnabled by remember(currentOverride) {
        mutableStateOf(currentOverride.playbackSpeed != null)
    }
    var speedValue by remember(currentOverride) {
        mutableFloatStateOf(currentOverride.playbackSpeed ?: 1.0f)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("playlist_override_dialog"),
        title = { Text("Playback Override • $playlistName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Automatically applied whenever you start playing from this playlist.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Custom Crossfade", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = crossfadeEnabled,
                        onCheckedChange = { crossfadeEnabled = it },
                        modifier = Modifier.testTag("playlist_override_crossfade_switch")
                    )
                }
                if (crossfadeEnabled) {
                    Text(
                        text = "${crossfadeSeconds.roundToInt()} s",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = crossfadeSeconds,
                        onValueChange = { crossfadeSeconds = it },
                        valueRange = 0f..12f,
                        steps = 11,
                        modifier = Modifier.testTag("playlist_override_crossfade_slider")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Custom Playback Speed", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = speedEnabled,
                        onCheckedChange = { speedEnabled = it },
                        modifier = Modifier.testTag("playlist_override_speed_switch")
                    )
                }
                if (speedEnabled) {
                    val stepped = (speedValue * 20f).roundToInt() / 20f
                    Text(
                        text = "${String.format(Locale.US, "%.2f", stepped)}×",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = speedValue,
                        onValueChange = { speedValue = it },
                        valueRange = 0.5f..2.0f,
                        steps = 29,
                        modifier = Modifier.testTag("playlist_override_speed_slider")
                    )
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        onClear()
                        onDismiss()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("playlist_override_clear_button")
                ) {
                    Text("Reset")
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Cancel")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val next = PlaylistPlaybackOverride(
                        crossfadeSeconds = if (crossfadeEnabled) crossfadeSeconds.roundToInt() else null,
                        playbackSpeed = if (speedEnabled) ((speedValue * 20f).roundToInt() / 20f) else null
                    ).sanitized()
                    onSave(next)
                    onDismiss()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("playlist_override_save_button")
            ) {
                Text("Save")
            }
        }
    )
}
