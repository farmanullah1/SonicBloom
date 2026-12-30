package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.normalizeArtistSkipKey

private val DEFAULT_RADIO_MOODS = listOf("Chill", "Focus", "Energetic", "Late Night", "Workout")

/**
 * Expandable Smart Radio steering controls (Mood Lock + Artist Skip List)
 * rendered under the Infinite Radio switch inside [QueueBottomSheet].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadioSteeringSection(
    infiniteRadioEnabled: Boolean,
    radioMoodLock: String?,
    radioSkippedArtists: Set<String>,
    currentArtistName: String?,
    onSetRadioMoodLock: ((String?) -> Unit)?,
    onToggleRadioSkippedArtist: ((String) -> Unit)?,
    onClearRadioSkippedArtists: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = infiniteRadioEnabled && (onSetRadioMoodLock != null || onToggleRadioSkippedArtist != null),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        val haptics = LocalHapticFeedback.current
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .testTag("queue_radio_steering_section"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onSetRadioMoodLock != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mood,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Mood Lock",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    DEFAULT_RADIO_MOODS.forEach { mood ->
                        val selected = radioMoodLock.equals(mood, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetRadioMoodLock(if (selected) null else mood)
                            },
                            label = { Text(mood, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("queue_radio_mood_${mood.lowercase().replace(" ", "_")}")
                        )
                    }
                }
            }

            if (onToggleRadioSkippedArtist != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Artist Skip List",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (radioSkippedArtists.isNotEmpty() && onClearRadioSkippedArtists != null) {
                        TextButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onClearRadioSkippedArtists()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("queue_radio_clear_skips")
                        ) {
                            Text("Clear", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val cleanCurrent = currentArtistName?.trim()?.takeIf { it.isNotEmpty() }
                    if (cleanCurrent != null && radioSkippedArtists.none { normalizeArtistSkipKey(it) == normalizeArtistSkipKey(cleanCurrent) }) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleRadioSkippedArtist(cleanCurrent)
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(14.dp))
                            },
                            label = { Text("Skip $cleanCurrent", maxLines = 1) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("queue_radio_skip_current_artist")
                        )
                    }
                    radioSkippedArtists.sorted().forEach { artist ->
                        FilterChip(
                            selected = true,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleRadioSkippedArtist(artist)
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                            },
                            label = { Text(artist, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("queue_radio_skip_artist_${normalizeArtistSkipKey(artist).replace(" ", "_")}")
                        )
                    }
                }
            }
        }
    }
}
