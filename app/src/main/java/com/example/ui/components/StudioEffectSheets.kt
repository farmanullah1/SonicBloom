package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioOutputRoute
import com.example.data.model.EqualizerState
import com.example.ui.theme.LocalReduceMotion

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EqualizerBottomSheet(
    equalizerState: EqualizerState,
    presets: List<String>,
    onDismiss: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (String) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit = {},
    stereoBalance: Float = 0.0f,
    onStereoBalanceChange: (Float) -> Unit = {},
    preampGainDb: Float = 0.0f,
    onPreampGainChange: (Float) -> Unit = {},
    monoDownmixEnabled: Boolean = false,
    onMonoDownmixChange: (Boolean) -> Unit = {},
    onSaveCustomPreset: (String) -> Unit = {},
    onDeleteCustomPreset: (String) -> Unit = {},
    onDspBandLevelChange: (Int, Int) -> Unit = { _, _ -> },
    onResetDspBands: () -> Unit = {},
    onStereoWidthChange: (Float) -> Unit = {},
    onSelectOutputRoute: (AudioOutputRoute) -> Unit = {},
    onAutoSwitchOutputChange: (Boolean) -> Unit = {},
    onSaveCurrentProfileForRoute: (AudioOutputRoute) -> Unit = {},
    onImportAutoEqProfile: () -> Unit = {},
    onSelectAutoEqProfile: (String?) -> Unit = {},
    onDeleteAutoEqProfile: (String) -> Unit = {},
    onBindAutoEqToRoute: (AudioOutputRoute, String?) -> Unit = { _, _ -> },
    onBindAutoEqToBluetoothDevice: (String, String?) -> Unit = { _, _ -> },
    onRemoveBluetoothDeviceBinding: (String, String) -> Unit = { _, _ -> },
    autoSwitchGenreEqEnabled: Boolean = false,
    genreEqBindings: Map<String, String> = emptyMap(),
    availableGenres: List<String> = emptyList(),
    currentTrackGenre: String? = null,
    onAutoSwitchGenreEqChange: (Boolean) -> Unit = {},
    onSetGenreEqBinding: (String, String?) -> Unit = { _, _ -> },
    crossfeedEnabled: Boolean = false,
    crossfeedStrength: Float = 0.35f,
    nightCompressorEnabled: Boolean = false,
    liveMeter: com.example.data.model.AudioMeterSnapshot? = null,
    onCrossfeedEnabledChange: (Boolean) -> Unit = {},
    onCrossfeedStrengthChange: (Float) -> Unit = {},
    onNightCompressorChange: (Boolean) -> Unit = {},
    onShareEqPresetJson: (() -> Unit)? = null,
    onImportEqPresetJson: (() -> Unit)? = null,
    tubeWarmthStrength: Float = 0f,
    roomAmbienceStrength: Float = 0f,
    onTubeWarmthChange: ((Float) -> Unit)? = null,
    onRoomAmbienceChange: ((Float) -> Unit)? = null,
    compareBypassActive: Boolean = false,
    onToggleCompareBypass: (() -> Unit)? = null,
    loudnessMatchedEqAb: Boolean = true,
    abLoudnessMatchDb: Float = 0f,
    onLoudnessMatchedEqAbChange: ((Boolean) -> Unit)? = null,
    subBassMonoCutoffHz: Int = 0,
    onSubBassMonoCutoffChange: ((Int) -> Unit)? = null,
    spatialSoundstagePreset: com.example.data.model.SpatialSoundstagePreset = com.example.data.model.SpatialSoundstagePreset.OFF,
    onApplySpatialSoundstagePreset: ((com.example.data.model.SpatialSoundstagePreset) -> Unit)? = null,
    tiltEqDb: Float = 0f,
    onTiltEqDbChange: ((Float) -> Unit)? = null,
    eqSnapshotSlotA: com.example.data.model.EqSnapshotSlot? = null,
    eqSnapshotSlotB: com.example.data.model.EqSnapshotSlot? = null,
    onSaveEqSnapshotSlot: ((Boolean) -> Unit)? = null,
    onLoadEqSnapshotSlot: ((Boolean) -> Unit)? = null,
    onClearEqSnapshotSlot: ((Boolean) -> Unit)? = null,
    volumeCapDb: Float = 0f,
    stereoSwapChannels: Boolean = false,
    phaseInvertEnabled: Boolean = false,
    onVolumeCapDbChange: ((Float) -> Unit)? = null,
    onStereoSwapChannelsChange: ((Boolean) -> Unit)? = null,
    onPhaseInvertEnabledChange: ((Boolean) -> Unit)? = null
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val reduceMotion = LocalReduceMotion.current

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.95f else 0.97f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = { WindowInsets.navigationBars }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 780.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Equalizer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.equalizer_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onToggleCompareBypass != null && equalizerState.isEnabled) {
                        val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (compareBypassActive) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (compareBypassActive) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                }
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    onToggleCompareBypass()
                                }
                                .testTag("eq_ab_compare_button")
                        ) {
                            Text(
                                text = if (compareBypassActive) "A/B: Raw" else "A/B: EQ",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (compareBypassActive) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    TextButton(
                        onClick = { showSaveDialog = true },
                        enabled = equalizerState.bands.isNotEmpty() || equalizerState.dspBands.isNotEmpty(),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("eq_save_preset_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.equalizer_save_preset), maxLines = 1)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Switch(
                        checked = equalizerState.isEnabled,
                        onCheckedChange = onToggleEnabled,
                        modifier = Modifier.testTag("eq_master_switch")
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!equalizerState.isEnabled) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("eq_bypass_banner")
                    ) {
                        Text(
                            text = "Studio EQ is bypassed. Toggle the master switch above to engage hardware and 10-band DSP equalization.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                EqualizerPresetRow(
                    equalizerState = equalizerState,
                    presets = presets,
                    onSelectPreset = onSelectPreset,
                    onDeleteCustomPreset = onDeleteCustomPreset
                )

                if (equalizerState.statusMessage != null) {
                    Text(
                        text = equalizerState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                EqualizerCompareAndTiltBar(
                    isEqEnabled = equalizerState.isEnabled,
                    compareBypassActive = compareBypassActive,
                    loudnessMatchedEqAb = loudnessMatchedEqAb,
                    abLoudnessMatchDb = abLoudnessMatchDb,
                    onLoudnessMatchedEqAbChange = onLoudnessMatchedEqAbChange,
                    tiltEqDb = tiltEqDb,
                    onTiltEqDbChange = onTiltEqDbChange,
                    eqSnapshotSlotA = eqSnapshotSlotA,
                    eqSnapshotSlotB = eqSnapshotSlotB,
                    onSaveEqSnapshotSlot = onSaveEqSnapshotSlot,
                    onLoadEqSnapshotSlot = onLoadEqSnapshotSlot,
                    onClearEqSnapshotSlot = onClearEqSnapshotSlot
                )

                EqualizerCurvePreview(
                    bands = equalizerState.bands,
                    dspBands = equalizerState.dspBands,
                    preampGainDb = preampGainDb,
                    autoEqProfileName = equalizerState.activeAutoEqProfileName,
                    autoEqPreampDb = equalizerState.autoEqPreampDb,
                    isEnabled = equalizerState.isEnabled && !compareBypassActive,
                    activePreset = if (compareBypassActive) "A/B: Raw" else equalizerState.activePreset,
                    reduceMotion = reduceMotion,
                    onDspBandLevelChange = onDspBandLevelChange
                )

                EqualizerAutoEqSection(
                    equalizerState = equalizerState,
                    onImportAutoEqProfile = onImportAutoEqProfile,
                    onSelectAutoEqProfile = onSelectAutoEqProfile,
                    onDeleteAutoEqProfile = onDeleteAutoEqProfile,
                    onBindAutoEqToRoute = onBindAutoEqToRoute,
                    onBindAutoEqToBluetoothDevice = onBindAutoEqToBluetoothDevice,
                    onRemoveBluetoothDeviceBinding = onRemoveBluetoothDeviceBinding
                )

                EqualizerHardwareCard(
                    equalizerState = equalizerState,
                    onBandLevelChange = onBandLevelChange,
                    onBassBoostChange = onBassBoostChange,
                    onVirtualizerChange = onVirtualizerChange
                )

                EqualizerSpatialCard(
                    equalizerState = equalizerState,
                    stereoBalance = stereoBalance,
                    preampGainDb = preampGainDb,
                    monoDownmixEnabled = monoDownmixEnabled,
                    onStereoBalanceChange = onStereoBalanceChange,
                    onPreampGainChange = onPreampGainChange,
                    onStereoWidthChange = onStereoWidthChange,
                    onMonoDownmixChange = onMonoDownmixChange
                )

                EqualizerHeadphoneErgonomicsCard(
                    crossfeedEnabled = crossfeedEnabled,
                    crossfeedStrength = crossfeedStrength,
                    nightCompressorEnabled = nightCompressorEnabled,
                    liveMeter = liveMeter,
                    onCrossfeedEnabledChange = onCrossfeedEnabledChange,
                    onCrossfeedStrengthChange = onCrossfeedStrengthChange,
                    onNightCompressorChange = onNightCompressorChange,
                    tubeWarmthStrength = tubeWarmthStrength,
                    roomAmbienceStrength = roomAmbienceStrength,
                    onTubeWarmthChange = onTubeWarmthChange,
                    onRoomAmbienceChange = onRoomAmbienceChange,
                    subBassMonoCutoffHz = subBassMonoCutoffHz,
                    onSubBassMonoCutoffChange = onSubBassMonoCutoffChange,
                    spatialSoundstagePreset = spatialSoundstagePreset,
                    onApplySpatialSoundstagePreset = onApplySpatialSoundstagePreset,
                    volumeCapDb = volumeCapDb,
                    stereoSwapChannels = stereoSwapChannels,
                    phaseInvertEnabled = phaseInvertEnabled,
                    onVolumeCapDbChange = onVolumeCapDbChange,
                    onStereoSwapChannelsChange = onStereoSwapChannelsChange,
                    onPhaseInvertEnabledChange = onPhaseInvertEnabledChange
                )

                if (onShareEqPresetJson != null && onImportEqPresetJson != null) {
                    HeadphoneDspCurveCard(
                        crossfeedEnabled = crossfeedEnabled,
                        crossfeedLevel = crossfeedStrength,
                        nightLevelingEnabled = nightCompressorEnabled,
                        nightLevelingAmount = if (nightCompressorEnabled) 0.65f else 0f,
                        onShareEqPresetJson = onShareEqPresetJson,
                        onImportEqPresetJson = onImportEqPresetJson
                    )
                }

                EqualizerOutputRoutesCard(
                    equalizerState = equalizerState,
                    onSelectOutputRoute = onSelectOutputRoute,
                    onAutoSwitchOutputChange = onAutoSwitchOutputChange,
                    onSaveCurrentProfileForRoute = onSaveCurrentProfileForRoute
                )

                val allPresetNames = remember(presets, equalizerState.customPresets) {
                    (presets + equalizerState.customPresets).distinct()
                }
                EqualizerGenreBindingsCard(
                    autoSwitchEnabled = autoSwitchGenreEqEnabled,
                    genreEqBindings = genreEqBindings,
                    availableGenres = availableGenres,
                    allPresets = allPresetNames,
                    currentTrackGenre = currentTrackGenre,
                    onToggleAutoSwitch = onAutoSwitchGenreEqChange,
                    onSetGenreBinding = onSetGenreEqBinding
                )

                EqualizerDspBandsCard(
                    equalizerState = equalizerState,
                    onDspBandLevelChange = onDspBandLevelChange,
                    onResetDspBands = onResetDspBands
                )
            }
        }
    }

    if (showSaveDialog) {
        SaveCustomEqPresetDialog(
            presets = presets,
            onDismiss = { showSaveDialog = false },
            onSave = { name ->
                onSaveCustomPreset(name)
                showSaveDialog = false
            }
        )
    }
}
