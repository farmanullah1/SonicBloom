package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ALLOWED_SEEK_INTERVALS
import com.example.data.model.AppFontPreset
import com.example.data.model.BottomNavLabelMode
import com.example.data.model.BottomNavTabConfig
import com.example.data.model.BottomNavTabKey
import com.example.data.model.HomeCardDensity
import com.example.data.model.LyricsAlignment
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.MiniPlayerSwipeAction
import com.example.data.model.SeekBarStyle
import com.example.data.model.VisualizerStyle
import com.example.data.model.normalizeBottomNavTabs
import com.example.ui.viewmodel.LibraryUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsTypographyAndLyricsCard(
    libraryState: LibraryUiState,
    onFontPresetChange: (AppFontPreset) -> Unit,
    onUiTextScaleChange: (Float) -> Unit,
    onLyricsFontScaleChange: (Float) -> Unit,
    onLyricsAlignmentChange: (LyricsAlignment) -> Unit,
    onLyricsLineSpacingChange: (Float) -> Unit,
    onLyricsFadeInactiveChange: (Boolean) -> Unit
) {
    CollapsibleStudioCard(
        title = stringResource(R.string.settings_typography_lyrics_title),
        summary = "${libraryState.appFontPreset.displayName} • ${(libraryState.lyricsFontScale * 100).roundToInt()}% lyrics",
        testTag = "settings_typography_card"
    ) {
        Text(
            text = stringResource(R.string.settings_font_pairing),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AppFontPreset.entries.forEach { preset ->
                FilterChip(
                    selected = libraryState.appFontPreset == preset,
                    onClick = { onFontPresetChange(preset) },
                    label = { Text(preset.displayName, maxLines = 1) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_font_${preset.name}")
                )
            }
        }
        LabeledSliderRow(
            label = stringResource(R.string.settings_ui_text_scale),
            valueLabel = "${(libraryState.uiTextScale * 100).roundToInt()}%",
            value = libraryState.uiTextScale.coerceIn(0.9f, 1.2f),
            range = 0.9f..1.2f,
            onValueChange = onUiTextScaleChange,
            testTag = "settings_ui_text_scale_slider"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        LabeledSliderRow(
            label = stringResource(R.string.settings_lyrics_size),
            valueLabel = "${(libraryState.lyricsFontScale * 100).roundToInt()}%",
            value = libraryState.lyricsFontScale.coerceIn(0.85f, 1.6f),
            range = 0.85f..1.6f,
            onValueChange = onLyricsFontScaleChange,
            testTag = "settings_lyrics_size_slider"
        )
        Text(
            text = stringResource(R.string.settings_lyrics_alignment),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            LyricsAlignment.entries.forEachIndexed { idx, align ->
                SegmentedButton(
                    selected = libraryState.lyricsAlignment == align,
                    onClick = { onLyricsAlignmentChange(align) },
                    shape = SegmentedButtonDefaults.itemShape(idx, LyricsAlignment.entries.size),
                    modifier = Modifier.testTag("settings_lyrics_align_${align.name}")
                ) {
                    Text(align.displayName, maxLines = 1, softWrap = false)
                }
            }
        }
        LabeledSliderRow(
            label = stringResource(R.string.settings_lyrics_spacing),
            valueLabel = "${String.format(java.util.Locale.US, "%.2f", libraryState.lyricsLineSpacingScale)}×",
            value = libraryState.lyricsLineSpacingScale.coerceIn(1.0f, 1.5f),
            range = 1.0f..1.5f,
            onValueChange = onLyricsLineSpacingChange,
            testTag = "settings_lyrics_spacing_slider"
        )
        CustomizationToggleRow(
            title = stringResource(R.string.settings_lyrics_fade_inactive),
            subtitle = stringResource(R.string.settings_lyrics_fade_inactive_subtitle),
            checked = libraryState.lyricsFadeInactiveLines,
            onCheckedChange = onLyricsFadeInactiveChange,
            testTag = "settings_lyrics_fade_switch"
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsNowPlayingVisualsCard(
    libraryState: LibraryUiState,
    onSeekBarStyleChange: (SeekBarStyle) -> Unit,
    onVisualizerStyleChange: (VisualizerStyle) -> Unit
) {
    CollapsibleStudioCard(
        title = stringResource(R.string.settings_np_visuals_title),
        summary = "${libraryState.seekBarStyle.displayName} • ${libraryState.visualizerStyle.displayName}",
        testTag = "settings_np_visuals_card"
    ) {
        Text(
            text = stringResource(R.string.settings_seek_bar_style),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SeekBarStyle.entries.forEach { style ->
                FilterChip(
                    selected = libraryState.seekBarStyle == style,
                    onClick = { onSeekBarStyleChange(style) },
                    label = { Text(style.displayName, maxLines = 1) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_seekbar_${style.name}")
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Text(
            text = stringResource(R.string.settings_visualizer_style),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.settings_visualizer_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            VisualizerStyle.entries.forEachIndexed { idx, style ->
                SegmentedButton(
                    selected = libraryState.visualizerStyle == style,
                    onClick = { onVisualizerStyleChange(style) },
                    shape = SegmentedButtonDefaults.itemShape(idx, VisualizerStyle.entries.size),
                    modifier = Modifier.testTag("settings_visualizer_${style.name}")
                ) {
                    Text(style.displayName, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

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
        normalized.forEachIndexed { index, cfg ->
            val tabKey = BottomNavTabKey.entries.firstOrNull { it.name == cfg.key } ?: return@forEachIndexed
            val canToggleOff = !tabKey.pinned && (!cfg.visible || visibleCount > 2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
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
                        val mutable = normalized.toMutableList()
                        val item = mutable.removeAt(index)
                        mutable.add(index - 1, item)
                        onNavTabsConfigChange(normalizeBottomNavTabs(mutable))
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
                    enabled = index < normalized.lastIndex,
                    onClick = {
                        val mutable = normalized.toMutableList()
                        val item = mutable.removeAt(index)
                        mutable.add(index + 1, item)
                        onNavTabsConfigChange(normalizeBottomNavTabs(mutable))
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
                        val updated = normalized.map {
                            if (it.key == cfg.key) it.copy(visible = checked) else it
                        }
                        onNavTabsConfigChange(normalizeBottomNavTabs(updated))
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

@Composable
private fun CollapsibleStudioCard(
    title: String,
    summary: String,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("${testTag}_header"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
private fun LabeledSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = { onValueChange(it.coerceIn(range.start, range.endInclusive)) },
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
private fun CustomizationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
