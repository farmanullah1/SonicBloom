package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.normalizeGenreKey
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EqualizerGenreBindingsCard(
    autoSwitchEnabled: Boolean,
    genreEqBindings: Map<String, String>,
    availableGenres: List<String>,
    allPresets: List<String>,
    currentTrackGenre: String? = null,
    onToggleAutoSwitch: (Boolean) -> Unit,
    onSetGenreBinding: (genre: String, presetName: String?) -> Unit
) {
    val genreChoices = remember(availableGenres, currentTrackGenre, genreEqBindings) {
        buildList {
            if (!currentTrackGenre.isNullOrBlank()) add(currentTrackGenre.trim())
            addAll(availableGenres.map { it.trim() })
            addAll(genreEqBindings.keys.map { key ->
                key.split(" ").joinToString(" ") { part ->
                    part.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString() }
                }
            })
        }
            .filter { it.isNotBlank() && !it.equals("Unknown Genre", ignoreCase = true) }
            .distinctBy { normalizeGenreKey(it) }
            .sortedBy { it.lowercase(Locale.US) }
    }

    var selectedGenre by remember(genreChoices, currentTrackGenre) {
        mutableStateOf(
            currentTrackGenre?.takeIf { g -> genreChoices.any { normalizeGenreKey(it) == normalizeGenreKey(g) } }
                ?: genreChoices.firstOrNull()
        )
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("eq_genre_bindings_card")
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LibraryMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Auto-Switch EQ by Genre",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val activeSummary = when {
                            !autoSwitchEnabled -> "Off"
                            genreEqBindings.isEmpty() -> "No genre bindings yet"
                            else -> "${genreEqBindings.size} genre${if (genreEqBindings.size == 1) "" else "s"} bound"
                        }
                        Text(
                            text = activeSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (autoSwitchEnabled && genreEqBindings.isNotEmpty()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = autoSwitchEnabled,
                    onCheckedChange = onToggleAutoSwitch,
                    modifier = Modifier.testTag("eq_auto_switch_genre_switch")
                )
            }

            AnimatedVisibility(visible = autoSwitchEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    if (genreChoices.isEmpty()) {
                        Text(
                            text = "Scan tracks with genre tags to bind custom EQ presets automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Select Genre",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            genreChoices.forEach { genre ->
                                val key = normalizeGenreKey(genre)
                                val selected = selectedGenre?.let { normalizeGenreKey(it) } == key
                                val boundPreset = genreEqBindings[key]
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedGenre = genre },
                                    label = {
                                        Text(
                                            text = if (boundPreset != null) "$genre • $boundPreset" else genre,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("eq_genre_chip_${key.replace(' ', '_')}")
                                )
                            }
                        }

                        val activeGenre = selectedGenre ?: genreChoices.first()
                        val activeKey = normalizeGenreKey(activeGenre)
                        val activePreset = genreEqBindings[activeKey]

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Preset for $activeGenre",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (activePreset != null) {
                                IconButton(
                                    onClick = { onSetGenreBinding(activeGenre, null) },
                                    modifier = Modifier.testTag("eq_genre_clear_binding_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear EQ binding for $activeGenre",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            allPresets.forEach { preset ->
                                val isBound = activePreset.equals(preset, ignoreCase = true)
                                FilterChip(
                                    selected = isBound,
                                    onClick = {
                                        onSetGenreBinding(activeGenre, if (isBound) null else preset)
                                    },
                                    label = { Text(preset, maxLines = 1, softWrap = false) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("eq_genre_preset_${preset.lowercase(Locale.US).replace(' ', '_')}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
