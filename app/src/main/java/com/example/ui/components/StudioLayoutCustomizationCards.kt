package com.example.ui.components

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.model.ALLOWED_SEEK_INTERVALS
import com.example.data.model.BottomNavLabelMode
import com.example.data.model.BottomNavTabConfig
import com.example.data.model.BottomNavTabKey
import com.example.data.model.HomeCardDensity
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.MiniPlayerSwipeAction
import com.example.data.model.normalizeBottomNavTabs
import com.example.ui.viewmodel.LibraryUiState

@Composable
internal fun SettingsLayoutAndDensityCard(
    libraryState: LibraryUiState,
    onMiniPlayerStyleChange: (MiniPlayerStyle) -> Unit,
    onMiniPlayerShowProgressChange: (Boolean) -> Unit,
    onMiniPlayerShowFavoriteChange: (Boolean) -> Unit,
    onHomeCardDensityChange: (HomeCardDensity) -> Unit
) {
    CollapsibleStudioCard(
        title = stringResource(R.string.settings_layout_density_title),
        summary = "${libraryState.miniPlayerStyle.displayName} • ${libraryState.homeCardDensity.displayName}",
        testTag = "settings_layout_density_card"
    ) {
        Text(
            text = stringResource(R.string.settings_mini_player_style),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            MiniPlayerStyle.entries.forEachIndexed { idx, style ->
                SegmentedButton(
                    selected = libraryState.miniPlayerStyle == style,
                    onClick = { onMiniPlayerStyleChange(style) },
                    shape = SegmentedButtonDefaults.itemShape(idx, MiniPlayerStyle.entries.size),
                    modifier = Modifier.testTag("settings_mini_style_${style.name}")
                ) {
                    Text(style.displayName, maxLines = 1, softWrap = false)
                }
            }
        }
        CustomizationToggleRow(
            title = stringResource(R.string.settings_mini_show_progress),
            subtitle = "Show interactive scrub bar along the mini-player",
            checked = libraryState.miniPlayerShowProgress,
            onCheckedChange = onMiniPlayerShowProgressChange,
            testTag = "settings_mini_progress_switch"
        )
        CustomizationToggleRow(
            title = stringResource(R.string.settings_mini_show_favorite),
            subtitle = "Keep quick heart button beside Play/Pause",
            checked = libraryState.miniPlayerShowFavorite,
            onCheckedChange = onMiniPlayerShowFavoriteChange,
            testTag = "settings_mini_favorite_switch"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Text(
            text = stringResource(R.string.settings_home_density),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            HomeCardDensity.entries.forEachIndexed { idx, density ->
                SegmentedButton(
                    selected = libraryState.homeCardDensity == density,
                    onClick = { onHomeCardDensityChange(density) },
                    shape = SegmentedButtonDefaults.itemShape(idx, HomeCardDensity.entries.size),
                    modifier = Modifier.testTag("settings_density_${density.name}")
                ) {
                    Text(density.displayName, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
internal fun SettingsNavigationBarCard(
    libraryState: LibraryUiState,
    onNavLabelModeChange: (BottomNavLabelMode) -> Unit,
    onNavTabsConfigChange: (List<BottomNavTabConfig>) -> Unit
) {
    val normalized = remember(libraryState.bottomNavTabsConfig) {
        normalizeBottomNavTabs(libraryState.bottomNavTabsConfig)
    }
    val visibleCount = normalized.count { it.visible }

    CollapsibleStudioCard(
        title = stringResource(R.string.settings_nav_bar_title),
        summary = "${visibleCount} tabs • ${libraryState.bottomNavLabelMode.displayName} labels",
        testTag = "settings_nav_bar_card"
    ) {
        Text(
            text = stringResource(R.string.settings_nav_labels),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            BottomNavLabelMode.entries.forEachIndexed { idx, mode ->
                SegmentedButton(
                    selected = libraryState.bottomNavLabelMode == mode,
                    onClick = { onNavLabelModeChange(mode) },
                    shape = SegmentedButtonDefaults.itemShape(idx, BottomNavLabelMode.entries.size),
                    modifier = Modifier.testTag("settings_nav_label_${mode.name}")
                ) {
                    Text(mode.displayName, maxLines = 1, softWrap = false)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Text(
            text = stringResource(R.string.settings_nav_tabs_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        var localTabs by remember(normalized) { mutableStateOf(normalized) }
        var draggingKey by remember { mutableStateOf<String?>(null) }
        var dragOffsetPx by remember { mutableStateOf(0f) }
        val rowHeightPx = with(LocalDensity.current) { 52.dp.toPx() }
        val haptic = LocalHapticFeedback.current

        localTabs.forEachIndexed { index, cfg ->
            val tabKey = BottomNavTabKey.entries.firstOrNull { it.name == cfg.key } ?: return@forEachIndexed
            val canToggleOff = !tabKey.pinned && (!cfg.visible || visibleCount > 2)
            val isDragging = draggingKey == cfg.key
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragging) 2f else 0f)
                    .graphicsLayer {
                        translationY = if (isDragging) dragOffsetPx else 0f
                        scaleX = if (isDragging) 1.02f else 1f
                        scaleY = if (isDragging) 1.02f else 1f
                    }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = Icons.Filled.DragHandle,
                    contentDescription = "Drag to reorder ${tabKey.displayName}",
                    tint = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(22.dp)
                        .pointerInput(localTabs.size, cfg.key) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    draggingKey = cfg.key
                                    dragOffsetPx = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetPx += dragAmount
                                    val currentIdx = localTabs.indexOfFirst { it.key == cfg.key }
                                    if (currentIdx >= 0) {
                                        if (dragOffsetPx > rowHeightPx * 0.65f && currentIdx < localTabs.lastIndex) {
                                            val mutable = localTabs.toMutableList()
                                            val item = mutable.removeAt(currentIdx)
                                            mutable.add(currentIdx + 1, item)
                                            localTabs = mutable
                                            dragOffsetPx -= rowHeightPx
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else if (dragOffsetPx < -rowHeightPx * 0.65f && currentIdx > 0) {
                                            val mutable = localTabs.toMutableList()
                                            val item = mutable.removeAt(currentIdx)
                                            mutable.add(currentIdx - 1, item)
                                            localTabs = mutable
                                            dragOffsetPx += rowHeightPx
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                },
                                onDragEnd = {
                                    val finalTabs = normalizeBottomNavTabs(localTabs)
                                    localTabs = finalTabs
                                    draggingKey = null
                                    dragOffsetPx = 0f
                                    onNavTabsConfigChange(finalTabs)
                                },
                                onDragCancel = {
                                    localTabs = normalized
                                    draggingKey = null
                                    dragOffsetPx = 0f
                                }
                            )
                        }
                        .testTag("settings_nav_drag_${tabKey.name}")
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (tabKey.pinned) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Pinned",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = tabKey.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    enabled = index > 0,
                    onClick = {
                        val mutable = localTabs.toMutableList()
                        val item = mutable.removeAt(index)
                        mutable.add(index - 1, item)
                        val next = normalizeBottomNavTabs(mutable)
                        localTabs = next
                        onNavTabsConfigChange(next)
                    },
                    modifier = Modifier.testTag("settings_nav_up_${tabKey.name}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowUpward,
                        contentDescription = "Move ${tabKey.displayName} up",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    enabled = index < localTabs.lastIndex,
                    onClick = {
                        val mutable = localTabs.toMutableList()
                        val item = mutable.removeAt(index)
                        mutable.add(index + 1, item)
                        val next = normalizeBottomNavTabs(mutable)
                        localTabs = next
                        onNavTabsConfigChange(next)
                    },
                    modifier = Modifier.testTag("settings_nav_down_${tabKey.name}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowDownward,
                        contentDescription = "Move ${tabKey.displayName} down",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Switch(
                    checked = cfg.visible,
                    enabled = canToggleOff,
                    onCheckedChange = { checked ->
                        val updated = localTabs.map {
                            if (it.key == cfg.key) it.copy(visible = checked) else it
                        }
                        val next = normalizeBottomNavTabs(updated)
                        localTabs = next
                        onNavTabsConfigChange(next)
                    },
                    modifier = Modifier.testTag("settings_nav_toggle_${tabKey.name}")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsSeekAndGesturesCard(
    libraryState: LibraryUiState,
    onSeekBackSecondsChange: (Int) -> Unit,
    onSeekForwardSecondsChange: (Int) -> Unit,
    onMiniPlayerSwipeActionChange: (MiniPlayerSwipeAction) -> Unit,
    onArtworkSwipeEnabledChange: (Boolean) -> Unit,
    onDoubleTapSeekEnabledChange: (Boolean) -> Unit
) {
    CollapsibleStudioCard(
        title = stringResource(R.string.settings_seek_gestures_title),
        summary = "-${libraryState.seekBackSeconds}s / +${libraryState.seekForwardSeconds}s • ${libraryState.miniPlayerSwipeAction.displayName}",
        testTag = "settings_seek_gestures_card"
    ) {
        Text(
            text = stringResource(R.string.settings_seek_back_interval),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ALLOWED_SEEK_INTERVALS.forEach { sec ->
                FilterChip(
                    selected = libraryState.seekBackSeconds == sec,
                    onClick = { onSeekBackSecondsChange(sec) },
                    label = { Text("-${sec}s") },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_seek_back_$sec")
                )
            }
        }
        Text(
            text = stringResource(R.string.settings_seek_forward_interval),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ALLOWED_SEEK_INTERVALS.forEach { sec ->
                FilterChip(
                    selected = libraryState.seekForwardSeconds == sec,
                    onClick = { onSeekForwardSecondsChange(sec) },
                    label = { Text("+${sec}s") },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_seek_forward_$sec")
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Text(
            text = stringResource(R.string.settings_mini_swipe_action),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            MiniPlayerSwipeAction.entries.forEachIndexed { idx, action ->
                SegmentedButton(
                    selected = libraryState.miniPlayerSwipeAction == action,
                    onClick = { onMiniPlayerSwipeActionChange(action) },
                    shape = SegmentedButtonDefaults.itemShape(idx, MiniPlayerSwipeAction.entries.size),
                    modifier = Modifier.testTag("settings_mini_swipe_${action.name}")
                ) {
                    Text(action.displayName, maxLines = 1, softWrap = false)
                }
            }
        }
        CustomizationToggleRow(
            title = stringResource(R.string.settings_np_artwork_swipe),
            subtitle = "Swipe album artwork left/right to skip tracks",
            checked = libraryState.nowPlayingArtworkSwipeEnabled,
            onCheckedChange = onArtworkSwipeEnabledChange,
            testTag = "settings_np_artwork_swipe_switch"
        )
        CustomizationToggleRow(
            title = stringResource(R.string.settings_np_double_tap_seek),
            subtitle = "Double-tap left or right side of artwork to seek",
            checked = libraryState.nowPlayingDoubleTapSeekEnabled,
            onCheckedChange = onDoubleTapSeekEnabledChange,
            testTag = "settings_np_double_tap_switch"
        )
    }
}
