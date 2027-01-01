package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AnimationSpeedPreset
import com.example.data.model.BottomNavTabKey
import com.example.data.model.HapticStrength
import com.example.data.model.TrackRowBadgeKey
import com.example.data.model.TrackRowLayoutStyle
import com.example.data.model.TrackRowSwipeAction
import com.example.ui.theme.LocalHapticStrength
import com.example.ui.theme.StudioHapticKind
import com.example.ui.theme.performStudioHaptic
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.Phase25Action

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioRowsGesturesStartupCard(
    libraryState: LibraryUiState,
    onAction: (Phase25Action) -> Unit,
    initiallyExpanded: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val haptics = LocalHapticFeedback.current
    val hapticStrength = LocalHapticStrength.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    var greetingDraft by remember(libraryState.customGreetingName) { mutableStateOf(libraryState.customGreetingName) }
    val cardShape = RoundedCornerShape((18f * libraryState.cornerScale).dp)

    LaunchedEffect(libraryState.customGreetingName) {
        if (greetingDraft != libraryState.customGreetingName) {
            greetingDraft = libraryState.customGreetingName
        }
    }

    Surface(
        color = Color.Transparent,
        shape = cardShape,
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_rows_gestures_card")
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
                title = "Track Rows, Gestures & Startup",
                subtitle = "${libraryState.trackRowLayoutStyle.displayName} • Start: ${libraryState.startupTabKey.lowercase().replaceFirstChar { it.uppercase() }}",
                expanded = expanded,
                onToggle = { expanded = !expanded }
            )

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChipRowGroup("Track row layout", TrackRowLayoutStyle.entries, libraryState.trackRowLayoutStyle, { it.displayName }, "row_layout_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase25Action.SetTrackRowLayoutStyle(it))
                    }
                    Text("Visible row badges", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TrackRowBadgeKey.entries.forEach { key ->
                            FilterChip(
                                selected = key.name in libraryState.visibleTrackRowBadges,
                                onClick = {
                                    performStudioHaptic(haptics, hapticStrength)
                                    onAction(Phase25Action.ToggleTrackRowBadge(key))
                                },
                                label = { Text(key.displayName) },
                                modifier = Modifier.testTag("row_badge_toggle_${key.name.lowercase()}")
                            )
                        }
                    }
                    ChipRowGroup("Swipe right action", TrackRowSwipeAction.entries, libraryState.trackRowSwipeRightAction, { it.displayName }, "swipe_right_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase25Action.SetTrackRowSwipeRight(it))
                    }
                    ChipRowGroup("Swipe left action", TrackRowSwipeAction.entries, libraryState.trackRowSwipeLeftAction, { it.displayName }, "swipe_left_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase25Action.SetTrackRowSwipeLeft(it))
                    }
                    OutlinedTextField(
                        value = greetingDraft,
                        onValueChange = { raw ->
                            greetingDraft = raw.take(32)
                            onAction(Phase25Action.SetCustomGreetingName(greetingDraft))
                        },
                        label = { Text("Custom Home greeting") },
                        placeholder = { Text("Time-based default") },
                        singleLine = true,
                        supportingText = { Text("${greetingDraft.length}/32 • Blank uses time-of-day greeting") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_greeting_input")
                    )
                    val selectedTab = BottomNavTabKey.entries.find { it.name == libraryState.startupTabKey } ?: BottomNavTabKey.HOME
                    ChipRowGroup(
                        label = "Startup screen",
                        entries = BottomNavTabKey.entries,
                        selected = selectedTab,
                        labelOf = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                        tagPrefix = "startup_tab_chip"
                    ) {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase25Action.SetStartupTabKey(it))
                    }
                }
            }
        }
    }
}

@Composable
internal fun StudioFeelMotionCard(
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
            .testTag("studio_feel_motion_card")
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
                title = "Haptics & Animation Feel",
                subtitle = "Haptics: ${libraryState.hapticStrength.displayName} • Motion: ${libraryState.animationSpeedPreset.displayName}",
                expanded = expanded,
                resetTestTag = "reset_rows_feel_button",
                onToggle = { expanded = !expanded },
                onReset = {
                    performStudioHaptic(haptics, hapticStrength, StudioHapticKind.CONFIRM)
                    onAction(Phase25Action.ResetRowsAndFeel)
                }
            )

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChipRowGroup("Haptic strength", HapticStrength.entries, libraryState.hapticStrength, { it.displayName }, "haptic_chip") {
                        performStudioHaptic(haptics, it, StudioHapticKind.CONFIRM)
                        onAction(Phase25Action.SetHapticStrength(it))
                    }
                    ChipRowGroup("Animation speed", AnimationSpeedPreset.entries, libraryState.animationSpeedPreset, { it.displayName }, "anim_speed_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase25Action.SetAnimationSpeed(it))
                    }
                }
            }
        }
    }
}
