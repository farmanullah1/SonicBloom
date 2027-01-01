package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.model.BottomBarStyle
import com.example.data.model.BottomNavTabKey
import com.example.data.model.MiniPlayerArtworkShape
import com.example.data.model.MiniPlayerButtonKey
import com.example.data.model.MiniPlayerDockPosition
import com.example.data.model.NavIconStyle
import com.example.data.model.NavIndicatorStyle
import com.example.ui.theme.LocalHapticStrength
import com.example.ui.theme.StudioHapticKind
import com.example.ui.theme.performStudioHaptic
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.Phase26Action
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioTabsAndMiniPlayerCard(
    libraryState: LibraryUiState,
    onAction: (Phase26Action) -> Unit,
    initiallyExpanded: Boolean = false,
    onOpenStudio: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = libraryState.studioExt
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
            .testTag("studio_tabs_mini_card")
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.58f else 0.84f,
                strokeWidth = ext.borderThicknessDp.dp,
                glassIntensity = libraryState.glassIntensity
            )
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Phase25SectionHeader(
                title = "Tab Bar & Mini-Player Studio",
                subtitle = "${ext.bottomBarStyle.displayName} • ${ext.navIndicatorStyle.displayName} • ${ext.miniPlayerDockPosition.displayName}",
                expanded = expanded,
                resetTestTag = "reset_tabs_mini_button",
                onToggle = { expanded = !expanded },
                onReset = {
                    performStudioHaptic(haptics, hapticStrength, StudioHapticKind.CONFIRM)
                    onAction(Phase26Action.ResetTabsAndMiniPlayer)
                }
            )

            if (onOpenStudio != null) {
                OutlinedButton(
                    onClick = onOpenStudio,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_tabs_studio_button")
                ) {
                    Text("Open Full Tabs & Mini-Player Studio")
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ChipRowGroup(
                        label = "Bottom bar style",
                        entries = BottomBarStyle.entries,
                        selected = ext.bottomBarStyle,
                        labelOf = { it.displayName },
                        tagPrefix = "bottom_bar_style_chip"
                    ) {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetBottomBarStyle(it))
                    }
                    ChipRowGroup(
                        label = "Tab icon style",
                        entries = NavIconStyle.entries,
                        selected = ext.navIconStyle,
                        labelOf = { it.displayName },
                        tagPrefix = "nav_icon_style_chip"
                    ) {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetNavIconStyle(it))
                    }
                    ChipRowGroup(
                        label = "Active indicator shape",
                        entries = NavIndicatorStyle.entries,
                        selected = ext.navIndicatorStyle,
                        labelOf = { it.displayName },
                        tagPrefix = "nav_indicator_chip"
                    ) {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetNavIndicatorStyle(it))
                    }
                    StudioSliderRow(
                        label = "Tab bar height",
                        valueLabel = "${ext.tabBarHeightDp.toInt()} dp",
                        value = ext.tabBarHeightDp,
                        valueRange = 56f..88f,
                        testTag = "tab_bar_height_slider",
                        onValueChange = { onAction(Phase26Action.SetTabBarHeightDp(it)) }
                    )
                    StudioSliderRow(
                        label = "Tab bar corner roundness",
                        valueLabel = "${(ext.tabBarCornerScale * 100).toInt()}%",
                        value = ext.tabBarCornerScale,
                        valueRange = 0.4f..1.4f,
                        testTag = "tab_bar_corner_slider",
                        onValueChange = { onAction(Phase26Action.SetTabBarCornerScale(it)) }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = ext.dividerOpacity))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Custom tab labels", style = MaterialTheme.typography.labelLarge)
                        if (ext.customTabLabels.isNotEmpty()) {
                            TextButton(
                                onClick = { onAction(Phase26Action.ResetCustomTabLabels) },
                                modifier = Modifier.testTag("reset_tab_labels_button")
                            ) { Text("Reset all") }
                        }
                    }

                    BottomNavTabKey.entries.forEach { tab ->
                        var draft by remember(ext.customTabLabels[tab.name]) {
                            mutableStateOf(ext.customTabLabels[tab.name].orEmpty())
                        }
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { raw ->
                                draft = raw.take(12)
                                onAction(Phase26Action.SetCustomTabLabel(tab, draft))
                            },
                            label = { Text("${tab.displayName} label") },
                            placeholder = { Text(tab.displayName) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_tab_label_${tab.name.lowercase()}")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = ext.dividerOpacity))

                    ChipRowGroup(
                        label = "Mini-player dock",
                        entries = MiniPlayerDockPosition.entries,
                        selected = ext.miniPlayerDockPosition,
                        labelOf = { it.displayName },
                        tagPrefix = "mini_dock_chip"
                    ) {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetMiniPlayerDockPosition(it))
                    }
                    ChipRowGroup(
                        label = "Mini-player artwork shape",
                        entries = MiniPlayerArtworkShape.entries,
                        selected = ext.miniPlayerArtworkShape,
                        labelOf = { it.displayName },
                        tagPrefix = "mini_art_shape_chip"
                    ) {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetMiniPlayerArtworkShape(it))
                    }
                    StudioSliderRow(
                        label = "Mini-player glass opacity",
                        valueLabel = "${String.format(Locale.US, "%.0f", ext.miniPlayerOpacity * 100f)}%",
                        value = ext.miniPlayerOpacity,
                        valueRange = 0.45f..1.0f,
                        testTag = "mini_opacity_slider",
                        onValueChange = { onAction(Phase26Action.SetMiniPlayerOpacity(it)) }
                    )

                    Text("Mini-player buttons", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MiniPlayerButtonKey.entries.forEach { btn ->
                            val locked = btn == MiniPlayerButtonKey.PLAY_PAUSE
                            FilterChip(
                                selected = locked || btn.name in ext.miniPlayerButtons,
                                enabled = !locked,
                                onClick = {
                                    performStudioHaptic(haptics, hapticStrength)
                                    onAction(Phase26Action.ToggleMiniPlayerButton(btn))
                                },
                                label = { Text(if (locked) "${btn.displayName} • Locked" else btn.displayName) },
                                modifier = Modifier.testTag("mini_btn_toggle_${btn.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    }
}
