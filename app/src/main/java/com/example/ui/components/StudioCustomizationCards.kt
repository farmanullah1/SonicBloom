package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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
        // Live two-line studio lyrics preview reacting immediately to typography & styling choices
        val previewAlign = if (libraryState.lyricsAlignment == LyricsAlignment.CENTER) {
            TextAlign.Center
        } else {
            TextAlign.Start
        }
        val previewHorizAlign = if (libraryState.lyricsAlignment == LyricsAlignment.CENTER) {
            Alignment.CenterHorizontally
        } else {
            Alignment.Start
        }
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val (_, previewBodyFamily, _) = remember(libraryState.appFontPreset) {
            com.example.ui.theme.fontPairForPreset(libraryState.appFontPreset)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .studioRecessedPanel(
                    baseColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(12.dp),
                    isDark = isDark
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("settings_lyrics_live_preview")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = previewHorizAlign,
                verticalArrangement = Arrangement.spacedBy((4f * libraryState.lyricsLineSpacingScale).dp)
            ) {
                Text(
                    text = "LIVE PREVIEW",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                )
                Text(
                    text = "Golden echoes fade into the night",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = previewBodyFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (15f * libraryState.lyricsFontScale).sp,
                        lineHeight = (20f * libraryState.lyricsFontScale * libraryState.lyricsLineSpacingScale).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = previewAlign,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Every frequency aligned in time",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = previewBodyFamily,
                        fontSize = (13.5f * libraryState.lyricsFontScale).sp,
                        lineHeight = (18f * libraryState.lyricsFontScale * libraryState.lyricsLineSpacingScale).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = if (libraryState.lyricsFadeInactiveLines) 0.42f else 0.9f
                    ),
                    textAlign = previewAlign,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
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
internal fun CollapsibleStudioCard(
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
internal fun CustomizationToggleRow(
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
