package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ArtworkBorderStyle
import com.example.data.model.ArtworkShadowDepth
import com.example.data.model.ArtworkTapAction
import com.example.data.model.NowPlayingLayoutPreset
import com.example.data.model.NpActionKey
import com.example.data.model.NpBadgeKey
import com.example.data.model.PlayIconStyle
import com.example.data.model.TransportButtonShape
import com.example.data.model.VinylLabelStyle
import com.example.data.model.VinylSpinSpeed
import com.example.ui.theme.LocalHapticStrength
import com.example.ui.theme.StudioHapticKind
import com.example.ui.theme.performStudioHaptic
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.Phase25Action

@Composable
internal fun StudioVinylArtworkCard(
    libraryState: LibraryUiState,
    onAction: (Phase25Action) -> Unit,
    initiallyExpanded: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val haptics = LocalHapticFeedback.current
    val hapticStrength = LocalHapticStrength.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val cardShape = RoundedCornerShape((18f * libraryState.cornerScale).dp)

    Surface(
        color = Color.Transparent,
        shape = cardShape,
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_vinyl_artwork_card")
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.56f else 0.80f,
                glassIntensity = libraryState.glassIntensity
            )
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Phase25SectionHeader(
                title = "Vinyl & Artwork Stage",
                subtitle = "${libraryState.vinylSpinSpeed.displayName} • ${libraryState.artworkBorderStyle.displayName} • Tap: ${libraryState.artworkTapAction.displayName}",
                expanded = expanded,
                onToggle = { expanded = !expanded }
            )

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChipRowGroup("Vinyl spin speed", VinylSpinSpeed.entries, libraryState.vinylSpinSpeed, { it.displayName }, "vinyl_speed_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase25Action.SetVinylSpinSpeed(it))
                    }
                    ChipRowGroup("Center label style", VinylLabelStyle.entries, libraryState.vinylLabelStyle, { it.displayName }, "vinyl_label_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase25Action.SetVinylLabelStyle(it))
                    }
                    ChipRowGroup("Artwork border frame", ArtworkBorderStyle.entries, libraryState.artworkBorderStyle, { it.displayName }, "art_border_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase25Action.SetArtworkBorderStyle(it))
                    }
                    ChipRowGroup("Artwork shadow depth", ArtworkShadowDepth.entries, libraryState.artworkShadowDepth, { it.displayName }, "art_shadow_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase25Action.SetArtworkShadowDepth(it))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Artwork tilt parallax", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Subtle 3D tilt when dragging across album art",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = libraryState.artworkTiltParallaxEnabled,
                            onCheckedChange = {
                                performStudioHaptic(haptics, hapticStrength)
                                onAction(Phase25Action.SetArtworkTiltParallax(it))
                            },
                            modifier = Modifier.testTag("artwork_tilt_parallax_switch")
                        )
                    }
                    ChipRowGroup("Artwork tap action", ArtworkTapAction.entries, libraryState.artworkTapAction, { it.displayName }, "art_tap_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase25Action.SetArtworkTapAction(it))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioNowPlayingCustomizationCard(
    libraryState: LibraryUiState,
    onAction: (Phase25Action) -> Unit,
    initiallyExpanded: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val haptics = LocalHapticFeedback.current
    val hapticStrength = LocalHapticStrength.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val cardShape = RoundedCornerShape((18f * libraryState.cornerScale).dp)

    Surface(
        color = Color.Transparent,
        shape = cardShape,
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_now_playing_custom_card")
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.56f else 0.80f,
                glassIntensity = libraryState.glassIntensity
            )
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Phase25SectionHeader(
                title = "Now Playing Layout & Transport",
                subtitle = "${libraryState.nowPlayingLayoutPreset.displayName} • ${libraryState.transportButtonShape.displayName} • ${libraryState.playIconStyle.displayName}",
                expanded = expanded,
                resetTestTag = "reset_stage_np_button",
                onToggle = { expanded = !expanded },
                onReset = {
                    performStudioHaptic(haptics, hapticStrength, StudioHapticKind.CONFIRM)
                    onAction(Phase25Action.ResetStageAndNowPlaying)
                }
            )

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChipRowGroup("Layout preset", NowPlayingLayoutPreset.entries, libraryState.nowPlayingLayoutPreset, { it.displayName }, "np_layout_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase25Action.SetNowPlayingLayoutPreset(it))
                    }
                    ChipRowGroup("Transport button shape", TransportButtonShape.entries, libraryState.transportButtonShape, { it.displayName }, "transport_shape_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase25Action.SetTransportButtonShape(it))
                    }
                    ChipRowGroup("Play button style", PlayIconStyle.entries, libraryState.playIconStyle, { it.displayName }, "play_style_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase25Action.SetPlayIconStyle(it))
                    }
                    Text("Visible metadata badges", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        NpBadgeKey.entries.forEach { key ->
                            FilterChip(
                                selected = key.name in libraryState.visibleNpBadges,
                                onClick = {
                                    performStudioHaptic(haptics, hapticStrength)
                                    onAction(Phase25Action.ToggleNpBadge(key))
                                },
                                label = { Text(key.displayName) },
                                modifier = Modifier.testTag("np_badge_toggle_${key.name.lowercase()}")
                            )
                        }
                    }
                    Text("Visible utility actions", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        NpActionKey.entries.forEach { key ->
                            FilterChip(
                                selected = key.name in libraryState.visibleNpActions,
                                onClick = {
                                    performStudioHaptic(haptics, hapticStrength)
                                    onAction(Phase25Action.ToggleNpAction(key))
                                },
                                label = { Text(key.displayName) },
                                modifier = Modifier.testTag("np_action_toggle_${key.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun <T : Enum<T>> ChipRowGroup(
    label: String,
    entries: List<T>,
    selected: T,
    labelOf: (T) -> String,
    tagPrefix: String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            entries.forEach { item ->
                FilterChip(
                    selected = item == selected,
                    onClick = { onSelect(item) },
                    label = { Text(labelOf(item)) },
                    modifier = Modifier.testTag("${tagPrefix}_${item.name.lowercase()}")
                )
            }
        }
    }
}
