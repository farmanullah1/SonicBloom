package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppFontPreset
import com.example.data.model.BottomNavLabelMode
import com.example.data.model.BottomNavTabConfig
import com.example.data.model.HomeCardDensity
import com.example.data.model.LyricsAlignment
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.MiniPlayerSwipeAction
import com.example.data.model.ReplayGainScanState
import com.example.data.model.SeekBarStyle
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePresetBundle
import com.example.data.model.VisualizerStyle
import com.example.ui.viewmodel.LibraryUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioSettingsSheet(
    libraryState: LibraryUiState,
    onDismiss: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onOpenEqualizer: () -> Unit,
    onRescanLibrary: () -> Unit,
    onImportAudioFiles: () -> Unit,
    onCrossfadeChange: (Int) -> Unit = {},
    onVolumeNormalizationChange: (Boolean) -> Unit = {},
    onMinDurationChange: (Int) -> Unit = {},
    onToggleExcludedFolder: (String) -> Unit = {},
    onClearExcludedFolders: () -> Unit = {},
    onClearArtworkCache: () -> Unit = {},
    onMaterialYouChange: (Boolean) -> Unit = {},
    onAccentPresetChange: (StudioAccentPreset) -> Unit = {},
    onBluetoothAutoPlayChange: (Boolean) -> Unit = {},
    infiniteRadioEnabled: Boolean = false,
    onInfiniteRadioChange: (Boolean) -> Unit = {},
    onShakeToSkipChange: (Boolean) -> Unit = {},
    duplicateGroupCount: Int = 0,
    onOpenDuplicateFinder: () -> Unit = {},
    onExportJsonBackup: () -> Unit = {},
    onImportJsonBackup: () -> Unit = {},
    onZeroGapAlbumModeChange: (Boolean) -> Unit = {},
    onSoftResumeFadeInChange: (Boolean) -> Unit = {},
    onReduceMotionChange: (Boolean) -> Unit = {},
    onOpenCustomizeHome: (() -> Unit)? = null,
    unresolvedErrorCount: Int = 0,
    onOpenErrorLog: (() -> Unit)? = null,
    onImportAudioFolder: () -> Unit = {},
    onReplayGainAlbumModeChange: (Boolean) -> Unit = {},
    onAutoSyncSidecarLrcChange: (Boolean) -> Unit = {},
    onAmbientGlowIntensityChange: (Float) -> Unit = {},
    onBtAutoSwitchToastChange: (Boolean) -> Unit = {},
    replayGainScanState: ReplayGainScanState = ReplayGainScanState(),
    onStartReplayGainScan: (Boolean) -> Unit = {},
    onCancelReplayGainScan: () -> Unit = {},
    onReplayAudioTour: (() -> Unit)? = null,
    // Studio Customizations & Theme Presets
    onAmoledBlackChange: (Boolean) -> Unit = {},
    onHighContrastChange: (Boolean) -> Unit = {},
    onFontPresetChange: (AppFontPreset) -> Unit = {},
    onUiTextScaleChange: (Float) -> Unit = {},
    onLyricsFontScaleChange: (Float) -> Unit = {},
    onLyricsAlignmentChange: (LyricsAlignment) -> Unit = {},
    onLyricsLineSpacingChange: (Float) -> Unit = {},
    onLyricsFadeInactiveChange: (Boolean) -> Unit = {},
    onSeekBarStyleChange: (SeekBarStyle) -> Unit = {},
    onVisualizerStyleChange: (VisualizerStyle) -> Unit = {},
    onMiniPlayerStyleChange: (MiniPlayerStyle) -> Unit = {},
    onMiniPlayerShowProgressChange: (Boolean) -> Unit = {},
    onMiniPlayerShowFavoriteChange: (Boolean) -> Unit = {},
    onHomeCardDensityChange: (HomeCardDensity) -> Unit = {},
    onNavLabelModeChange: (BottomNavLabelMode) -> Unit = {},
    onNavTabsConfigChange: (List<BottomNavTabConfig>) -> Unit = {},
    onSeekBackSecondsChange: (Int) -> Unit = {},
    onSeekForwardSecondsChange: (Int) -> Unit = {},
    onMiniPlayerSwipeActionChange: (MiniPlayerSwipeAction) -> Unit = {},
    onArtworkSwipeEnabledChange: (Boolean) -> Unit = {},
    onDoubleTapSeekEnabledChange: (Boolean) -> Unit = {},
    onApplyThemePreset: (ThemePresetBundle) -> Unit = {},
    onSaveCustomThemePreset: (String) -> Unit = {},
    onDeleteCustomThemePreset: (String) -> Unit = {},
    onExportThemePresetJson: () -> Unit = {},
    onImportThemePresetJson: () -> Unit = {},
    onResetCustomizations: () -> Unit = {},
    onCustomAccentColorsChange: (String?, String?) -> Unit = { _, _ -> },
    onNightScheduleChange: (com.example.data.model.NightScheduleConfig) -> Unit = {},
    onShareThemePresetJson: (ThemePresetBundle) -> Unit = {},
    onBatchExportSidecarLrc: () -> Unit = {},
    onCollectionThemeOverridesChange: (Boolean) -> Unit = {},
    onPerTrackAudioMemoryChange: (Boolean) -> Unit = {},
    onOpenMissingCovers: () -> Unit = {},
    onOpenLibraryHealth: () -> Unit = {},
    onSelectCrossfadeCurve: ((com.example.data.model.CrossfadeCurvePreset) -> Unit)? = null,
    onFadeOnPauseChange: ((Boolean) -> Unit)? = null,
    onSilenceAwareTransitionsChange: ((Boolean) -> Unit)? = null,
    onOpenBatchReplayGain: (() -> Unit)? = null
) {
    var showExcludedFoldersDialog by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = { WindowInsets.navigationBars }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            SettingsThemePresetsCard(
                libraryState = libraryState,
                onApplyPreset = onApplyThemePreset,
                onSaveCustomPreset = onSaveCustomThemePreset,
                onDeleteCustomPreset = onDeleteCustomThemePreset,
                onExportPresetJson = {
                    onDismiss()
                    onExportThemePresetJson()
                },
                onImportPresetJson = {
                    onDismiss()
                    onImportThemePresetJson()
                },
                onResetDefaults = onResetCustomizations,
                onSharePresetJson = onShareThemePresetJson
            )

            SettingsAppearanceCard(
                libraryState = libraryState,
                onSelectThemeMode = onSelectThemeMode,
                onMaterialYouChange = onMaterialYouChange,
                onAccentPresetChange = onAccentPresetChange,
                onReduceMotionChange = onReduceMotionChange,
                onAmbientGlowIntensityChange = onAmbientGlowIntensityChange,
                onAmoledBlackChange = onAmoledBlackChange,
                onHighContrastChange = onHighContrastChange
            )

            SettingsCustomAccentHexCard(
                libraryState = libraryState,
                onCustomAccentColorsChange = onCustomAccentColorsChange
            )

            SettingsNightScheduleCard(
                libraryState = libraryState,
                onNightScheduleChange = onNightScheduleChange
            )

            SettingsCollectionOverridesCard(
                libraryState = libraryState,
                onCollectionThemeOverridesChange = onCollectionThemeOverridesChange
            )

            SettingsTypographyAndLyricsCard(
                libraryState = libraryState,
                onFontPresetChange = onFontPresetChange,
                onUiTextScaleChange = onUiTextScaleChange,
                onLyricsFontScaleChange = onLyricsFontScaleChange,
                onLyricsAlignmentChange = onLyricsAlignmentChange,
                onLyricsLineSpacingChange = onLyricsLineSpacingChange,
                onLyricsFadeInactiveChange = onLyricsFadeInactiveChange
            )

            SettingsNowPlayingVisualsCard(
                libraryState = libraryState,
                onSeekBarStyleChange = onSeekBarStyleChange,
                onVisualizerStyleChange = onVisualizerStyleChange
            )

            SettingsLayoutAndDensityCard(
                libraryState = libraryState,
                onMiniPlayerStyleChange = onMiniPlayerStyleChange,
                onMiniPlayerShowProgressChange = onMiniPlayerShowProgressChange,
                onMiniPlayerShowFavoriteChange = onMiniPlayerShowFavoriteChange,
                onHomeCardDensityChange = onHomeCardDensityChange
            )

            SettingsNavigationBarCard(
                libraryState = libraryState,
                onNavLabelModeChange = onNavLabelModeChange,
                onNavTabsConfigChange = onNavTabsConfigChange
            )

            SettingsSeekAndGesturesCard(
                libraryState = libraryState,
                onSeekBackSecondsChange = onSeekBackSecondsChange,
                onSeekForwardSecondsChange = onSeekForwardSecondsChange,
                onMiniPlayerSwipeActionChange = onMiniPlayerSwipeActionChange,
                onArtworkSwipeEnabledChange = onArtworkSwipeEnabledChange,
                onDoubleTapSeekEnabledChange = onDoubleTapSeekEnabledChange
            )

            SettingsAudioEngineCard(
                libraryState = libraryState,
                infiniteRadioEnabled = infiniteRadioEnabled,
                onCrossfadeChange = onCrossfadeChange,
                onVolumeNormalizationChange = onVolumeNormalizationChange,
                onReplayGainAlbumModeChange = onReplayGainAlbumModeChange,
                onBluetoothAutoPlayChange = onBluetoothAutoPlayChange,
                onInfiniteRadioChange = onInfiniteRadioChange,
                onShakeToSkipChange = onShakeToSkipChange,
                onZeroGapAlbumModeChange = onZeroGapAlbumModeChange,
                onSoftResumeFadeInChange = onSoftResumeFadeInChange,
                onBtAutoSwitchToastChange = onBtAutoSwitchToastChange,
                onPerTrackAudioMemoryChange = onPerTrackAudioMemoryChange,
                replayGainScanState = replayGainScanState,
                onStartReplayGainScan = onStartReplayGainScan,
                onCancelReplayGainScan = onCancelReplayGainScan,
                onSelectCrossfadeCurve = onSelectCrossfadeCurve,
                onFadeOnPauseChange = onFadeOnPauseChange,
                onSilenceAwareTransitionsChange = onSilenceAwareTransitionsChange,
                onOpenBatchReplayGain = onOpenBatchReplayGain?.let { open ->
                    {
                        onDismiss()
                        open()
                    }
                }
            )

            SettingsLibraryFiltersCard(
                libraryState = libraryState,
                onMinDurationChange = onMinDurationChange,
                onOpenExcludedFolders = { showExcludedFoldersDialog = true },
                onAutoSyncSidecarLrcChange = onAutoSyncSidecarLrcChange,
                onBatchExportSidecarLrc = {
                    onDismiss()
                    onBatchExportSidecarLrc()
                },
                onOpenMissingCovers = {
                    onDismiss()
                    onOpenMissingCovers()
                },
                onOpenLibraryHealth = {
                    onDismiss()
                    onOpenLibraryHealth()
                }
            )

            SettingsLibraryFootprintCard(
                libraryState = libraryState,
                duplicateGroupCount = duplicateGroupCount,
                onClearArtworkCache = onClearArtworkCache,
                onOpenDuplicateFinder = {
                    onDismiss()
                    onOpenDuplicateFinder()
                },
                onExportJsonBackup = {
                    onDismiss()
                    onExportJsonBackup()
                },
                onImportJsonBackup = {
                    onDismiss()
                    onImportJsonBackup()
                }
            )

            SettingsQuickActionsSection(
                unresolvedErrorCount = unresolvedErrorCount,
                onOpenEqualizer = {
                    onDismiss()
                    onOpenEqualizer()
                },
                onOpenCustomizeHome = onOpenCustomizeHome?.let { open ->
                    {
                        onDismiss()
                        open()
                    }
                },
                onOpenErrorLog = onOpenErrorLog?.let { open ->
                    {
                        onDismiss()
                        open()
                    }
                },
                onRescanLibrary = {
                    onDismiss()
                    onRescanLibrary()
                },
                onImportAudioFiles = {
                    onDismiss()
                    onImportAudioFiles()
                },
                onImportAudioFolder = {
                    onDismiss()
                    onImportAudioFolder()
                },
                onReplayAudioTour = onReplayAudioTour?.let { replay ->
                    {
                        onDismiss()
                        replay()
                    }
                }
            )
        }
    }

    if (showExcludedFoldersDialog) {
        ExcludedFoldersDialog(
            availableFolders = libraryState.availableFolders,
            excludedFolders = libraryState.excludedFolders,
            onToggleFolder = onToggleExcludedFolder,
            onClearAll = onClearExcludedFolders,
            onDismiss = { showExcludedFoldersDialog = false }
        )
    }
}
