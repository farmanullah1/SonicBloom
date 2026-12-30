package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CrossfadeCurvePreset
import com.example.data.model.ReplayGainScanState
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.ui.theme.accentPreviewColor
import com.example.ui.theme.contrastOnAccent
import com.example.ui.viewmodel.LibraryUiState
import kotlin.math.roundToInt

@Composable
internal fun SettingsAppearanceCard(
    libraryState: LibraryUiState,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onMaterialYouChange: (Boolean) -> Unit,
    onAccentPresetChange: (StudioAccentPreset) -> Unit,
    onReduceMotionChange: (Boolean) -> Unit,
    onAmbientGlowIntensityChange: (Float) -> Unit = {},
    onAmoledBlackChange: (Boolean) -> Unit = {},
    onHighContrastChange: (Boolean) -> Unit = {}
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val cardShape = RoundedCornerShape(18.dp)
    Surface(
        color = Color.Transparent,
        shape = cardShape,
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.56f else 0.80f,
                accentColor = MaterialTheme.colorScheme.primary
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.theme_mode_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            val modes = listOf(
                ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                ThemeMode.LIGHT to stringResource(R.string.theme_light),
                ThemeMode.DARK to stringResource(R.string.theme_dark)
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                modes.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = libraryState.themeMode == mode,
                        onClick = { onSelectThemeMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        modifier = Modifier.testTag("settings_theme_${mode.name}")
                    ) {
                        Text(label, maxLines = 1, softWrap = false)
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsToggleRow(
                    title = stringResource(R.string.settings_material_you),
                    subtitle = "Adapt UI palette to Android system wallpaper",
                    checked = libraryState.useMaterialYou,
                    onCheckedChange = onMaterialYouChange,
                    testTag = "settings_material_you_switch"
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.alpha(if (libraryState.useMaterialYou) 0.5f else 1f)
            ) {
                Text(
                    text = stringResource(R.string.settings_studio_accent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioAccentPreset.entries.forEach { preset ->
                        val selected = !libraryState.useMaterialYou && libraryState.studioAccentPreset == preset
                        val swatch = accentPreviewColor(preset)
                        val checkTint = contrastOnAccent(swatch)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !libraryState.useMaterialYou) {
                                    onAccentPresetChange(preset)
                                }
                                .testTag("settings_accent_${preset.name}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.2f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = preset.displayName,
                                        tint = checkTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            SettingsToggleRow(
                title = stringResource(R.string.settings_amoled_black),
                subtitle = stringResource(R.string.settings_amoled_black_subtitle),
                checked = libraryState.amoledBlackEnabled,
                onCheckedChange = onAmoledBlackChange,
                testTag = "settings_amoled_black_switch"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            SettingsToggleRow(
                title = stringResource(R.string.settings_high_contrast),
                subtitle = stringResource(R.string.settings_high_contrast_subtitle),
                checked = libraryState.highContrastEnabled,
                onCheckedChange = onHighContrastChange,
                testTag = "settings_high_contrast_switch"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            SettingsToggleRow(
                title = stringResource(R.string.settings_reduce_motion),
                subtitle = stringResource(R.string.settings_reduce_motion_subtitle),
                checked = libraryState.reduceMotionEnabled,
                onCheckedChange = onReduceMotionChange,
                testTag = "settings_reduce_motion_switch"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_ambient_glow),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${(libraryState.ambientGlowIntensity * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = libraryState.ambientGlowIntensity.coerceIn(0f, 1.5f),
                onValueChange = { onAmbientGlowIntensityChange(it.coerceIn(0f, 1.5f)) },
                valueRange = 0f..1.5f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ambient_glow_intensity_slider")
            )
        }
    }
}

@Composable
internal fun SettingsAudioEngineCard(
    libraryState: LibraryUiState,
    infiniteRadioEnabled: Boolean,
    onCrossfadeChange: (Int) -> Unit,
    onVolumeNormalizationChange: (Boolean) -> Unit,
    onReplayGainAlbumModeChange: (Boolean) -> Unit,
    onBluetoothAutoPlayChange: (Boolean) -> Unit,
    onInfiniteRadioChange: (Boolean) -> Unit,
    onShakeToSkipChange: (Boolean) -> Unit,
    onZeroGapAlbumModeChange: (Boolean) -> Unit,
    onSoftResumeFadeInChange: (Boolean) -> Unit,
    onBtAutoSwitchToastChange: (Boolean) -> Unit = {},
    onPerTrackAudioMemoryChange: (Boolean) -> Unit = {},
    replayGainScanState: ReplayGainScanState = ReplayGainScanState(),
    onStartReplayGainScan: (Boolean) -> Unit = {},
    onCancelReplayGainScan: () -> Unit = {},
    onSelectCrossfadeCurve: ((CrossfadeCurvePreset) -> Unit)? = null,
    onFadeOnPauseChange: ((Boolean) -> Unit)? = null,
    onSilenceAwareTransitionsChange: ((Boolean) -> Unit)? = null,
    onOpenBatchReplayGain: (() -> Unit)? = null
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val cardShape = RoundedCornerShape(18.dp)
    Surface(
        color = Color.Transparent,
        shape = cardShape,
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.56f else 0.80f,
                accentColor = MaterialTheme.colorScheme.primary
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_audio_engine),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_crossfade),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (libraryState.crossfadeSeconds == 0) "Off" else "${libraryState.crossfadeSeconds}s",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = libraryState.crossfadeSeconds.toFloat(),
                onValueChange = { onCrossfadeChange(it.roundToInt().coerceIn(0, 12)) },
                valueRange = 0f..12f,
                steps = 11,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_crossfade_slider")
            )
            if (onSelectCrossfadeCurve != null && onFadeOnPauseChange != null) {
                CrossfadeCurveControls(
                    selectedCurve = libraryState.crossfadeCurvePreset,
                    fadeOnPauseEnabled = libraryState.fadeOnPauseEnabled,
                    onSelectCurve = onSelectCrossfadeCurve,
                    onFadeOnPauseChange = onFadeOnPauseChange
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SettingsToggleRow(
                title = stringResource(R.string.settings_normalization),
                subtitle = "Prioritizes ReplayGain tags over acoustic RMS leveling",
                checked = libraryState.volumeNormalizationEnabled,
                onCheckedChange = onVolumeNormalizationChange,
                testTag = "settings_normalization_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SettingsToggleRow(
                title = stringResource(R.string.settings_replaygain_album),
                subtitle = stringResource(R.string.settings_replaygain_album_subtitle),
                checked = libraryState.replayGainAlbumMode,
                onCheckedChange = onReplayGainAlbumModeChange,
                testTag = "settings_replaygain_album_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SettingsToggleRow(
                title = stringResource(R.string.settings_bluetooth_autoplay),
                subtitle = "Resume playback when headphones or car audio connect",
                checked = libraryState.bluetoothAutoPlayEnabled,
                onCheckedChange = onBluetoothAutoPlayChange,
                testTag = "settings_bluetooth_autoplay_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SettingsToggleRow(
                title = stringResource(R.string.infinite_radio_label),
                subtitle = stringResource(R.string.infinite_radio_subtitle),
                checked = infiniteRadioEnabled,
                onCheckedChange = onInfiniteRadioChange,
                testTag = "settings_infinite_radio_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SettingsToggleRow(
                title = stringResource(R.string.shake_to_skip_label),
                subtitle = stringResource(R.string.shake_to_skip_subtitle),
                checked = libraryState.shakeToSkipEnabled,
                onCheckedChange = onShakeToSkipChange,
                testTag = "settings_shake_to_skip_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SettingsToggleRow(
                title = stringResource(R.string.settings_zero_gap_album),
                subtitle = stringResource(R.string.settings_zero_gap_subtitle),
                checked = libraryState.zeroGapAlbumMode,
                onCheckedChange = onZeroGapAlbumModeChange,
                testTag = "settings_zero_gap_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SettingsToggleRow(
                title = stringResource(R.string.settings_soft_fade_in),
                subtitle = stringResource(R.string.settings_soft_fade_subtitle),
                checked = libraryState.softResumeFadeIn,
                onCheckedChange = onSoftResumeFadeInChange,
                testTag = "settings_soft_fade_in_switch"
            )
            if (onSilenceAwareTransitionsChange != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsToggleRow(
                    title = "Silence-Aware Transitions",
                    subtitle = "Trim trailing dead air at the end of tracks before advancing",
                    checked = libraryState.silenceAwareTransitionsEnabled,
                    onCheckedChange = onSilenceAwareTransitionsChange,
                    testTag = "settings_silence_transitions_switch"
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SettingsToggleRow(
                title = stringResource(R.string.settings_bt_autoswitch_toast),
                subtitle = stringResource(R.string.settings_bt_autoswitch_toast_subtitle),
                checked = libraryState.btAutoSwitchToastEnabled,
                onCheckedChange = onBtAutoSwitchToastChange,
                testTag = "bt_autoswitch_toast_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SettingsToggleRow(
                title = "Remember Speed, Pitch & Preamp per Track",
                subtitle = "Automatically restore saved playback settings when returning to a track (up to 250 tracks)",
                checked = libraryState.perTrackAudioMemoryEnabled,
                onCheckedChange = onPerTrackAudioMemoryChange,
                testTag = "settings_per_track_memory_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ReplayGainScannerSection(
                scanState = replayGainScanState,
                onStartScan = onStartReplayGainScan,
                onCancelScan = onCancelReplayGainScan,
                onOpenDashboard = onOpenBatchReplayGain
            )
        }
    }
}

@Composable
private fun ReplayGainScannerSection(
    scanState: ReplayGainScanState,
    onStartScan: (Boolean) -> Unit,
    onCancelScan: () -> Unit,
    onOpenDashboard: (() -> Unit)? = null
) {
    var embedTags by remember { mutableStateOf(true) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rg_scanner_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_rg_scanner_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.settings_rg_scanner_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SettingsToggleRow(
            title = stringResource(R.string.settings_rg_embed_tags),
            subtitle = "Write track & album gain to MP3, FLAC, M4A, OGG, Opus & WAV",
            checked = embedTags,
            onCheckedChange = { embedTags = it },
            testTag = "rg_embed_tags_switch"
        )
        if (scanState.isScanning) {
            val progress = if (scanState.totalCount > 0) {
                (scanState.scannedCount.toFloat() / scanState.totalCount.toFloat()).coerceIn(0f, 1f)
            } else 0f
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Scanning ${scanState.scannedCount}/${scanState.totalCount}: ${scanState.currentTrackTitle}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            OutlinedButton(
                onClick = onCancelScan,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rg_cancel_scan_button")
            ) {
                Text(stringResource(R.string.settings_rg_cancel_scan))
            }
        } else {
            Button(
                onClick = { onStartScan(embedTags) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rg_scan_library_button")
            ) {
                Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.settings_rg_scan_library))
            }
        }
        if (onOpenDashboard != null) {
            OutlinedButton(
                onClick = onOpenDashboard,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rg_open_dashboard_button")
            ) {
                Text("Open Scan Dashboard")
            }
        }
        scanState.lastSummary?.let { summary ->
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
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
