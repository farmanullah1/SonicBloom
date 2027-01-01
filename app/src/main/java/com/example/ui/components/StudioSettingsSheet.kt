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
import com.example.data.model.SettingsCategory
import com.example.data.model.SettingsStudioPage
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePresetBundle
import com.example.data.model.VisualizerStyle
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.Phase25Action
import com.example.ui.viewmodel.Phase26Action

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
    onOpenBatchReplayGain: (() -> Unit)? = null,
    onPhase25Action: (Phase25Action) -> Unit = {},
    onPhase26Action: (Phase26Action) -> Unit = {}
) {
    var showExcludedFoldersDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(SettingsCategory.ALL) }
    var activeStudioPage by remember { mutableStateOf(SettingsStudioPage.NONE) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun showCard(cats: Set<SettingsCategory>, keywords: String): Boolean =
        matchesSettingsFilter(searchQuery, selectedCategory, cats, keywords)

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
            if (activeStudioPage != SettingsStudioPage.NONE) {
                when (activeStudioPage) {
                    SettingsStudioPage.PALETTE -> {
                        SettingsStudioSubPageHeader(
                            title = "Palette & Gradient Studio",
                            onBack = { activeStudioPage = SettingsStudioPage.NONE },
                            onReset = { onPhase26Action(Phase26Action.ResetPalette) }
                        )
                        StudioLivePreviewCard(libraryState = libraryState)
                        StudioPaletteAndGradientCard(
                            libraryState = libraryState,
                            onAction = onPhase26Action,
                            initiallyExpanded = true
                        )
                        SettingsCustomAccentHexCard(
                            libraryState = libraryState,
                            onCustomAccentColorsChange = onCustomAccentColorsChange
                        )
                        StudioSurfaceGlassCard(
                            libraryState = libraryState,
                            onAction = onPhase25Action
                        )
                    }
                    SettingsStudioPage.TABS_AND_BAR -> {
                        SettingsStudioSubPageHeader(
                            title = "Tabs & Mini-Player Studio",
                            onBack = { activeStudioPage = SettingsStudioPage.NONE },
                            onReset = { onPhase26Action(Phase26Action.ResetTabsAndMiniPlayer) }
                        )
                        StudioLivePreviewCard(libraryState = libraryState)
                        StudioTabsAndMiniPlayerCard(
                            libraryState = libraryState,
                            onAction = onPhase26Action,
                            initiallyExpanded = true
                        )
                        SettingsNavigationBarCard(
                            libraryState = libraryState,
                            onNavLabelModeChange = onNavLabelModeChange,
                            onNavTabsConfigChange = onNavTabsConfigChange
                        )
                        SettingsLayoutAndDensityCard(
                            libraryState = libraryState,
                            onMiniPlayerStyleChange = onMiniPlayerStyleChange,
                            onMiniPlayerShowProgressChange = onMiniPlayerShowProgressChange,
                            onMiniPlayerShowFavoriteChange = onMiniPlayerShowFavoriteChange,
                            onHomeCardDensityChange = onHomeCardDensityChange
                        )
                    }
                    SettingsStudioPage.SCREEN_LAYOUTS -> {
                        SettingsStudioSubPageHeader(
                            title = "Screen Layout Studio",
                            onBack = { activeStudioPage = SettingsStudioPage.NONE },
                            onReset = { onPhase26Action(Phase26Action.ResetScreenLayouts) }
                        )
                        StudioLivePreviewCard(libraryState = libraryState)
                        StudioScreenLayoutsCard(
                            libraryState = libraryState,
                            onAction = onPhase26Action,
                            initiallyExpanded = true,
                            onOpenCustomizeHome = onOpenCustomizeHome?.let { open ->
                                {
                                    onDismiss()
                                    open()
                                }
                            }
                        )
                        StudioRowsGesturesStartupCard(
                            libraryState = libraryState,
                            onAction = onPhase25Action
                        )
                    }
                    SettingsStudioPage.NONE -> Unit
                }
            } else {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                SettingsSearchAndCategoryBar(
                    query = searchQuery,
                    selectedCategory = selectedCategory,
                    onQueryChange = { searchQuery = it },
                    onSelectCategory = { selectedCategory = it }
                )

                var shownCount = 0

                if (searchQuery.isBlank() && selectedCategory in setOf(SettingsCategory.ALL, SettingsCategory.THEMES, SettingsCategory.COLORS)) {
                    StudioLivePreviewCard(libraryState = libraryState)
                    shownCount++
                }

                if (showCard(setOf(SettingsCategory.THEMES), "studio profiles preset dark amoled lounge minimal contrast")) {
                    StudioProfileSwitcherCard(
                        libraryState = libraryState,
                        onAction = onPhase25Action
                    )
                    shownCount++
                }

                if (showCard(setOf(SettingsCategory.THEMES, SettingsCategory.BACKUP), "theme preset bundle save export import share reset defaults")) {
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
                        onResetDefaults = {
                            onResetCustomizations()
                            onPhase26Action(Phase26Action.ResetAllExtended)
                        },
                        onSharePresetJson = onShareThemePresetJson
                    )
                    shownCount++
                }

                if (showCard(setOf(SettingsCategory.COLORS, SettingsCategory.THEMES), "palette color hex background surface card primary secondary accent text indicator gradient angle harmony album art border divider icon tint contrast wcag")) {
                    StudioPaletteAndGradientCard(
                        libraryState = libraryState,
                        onAction = onPhase26Action,
                        onOpenStudio = { activeStudioPage = SettingsStudioPage.PALETTE }
                    )
                    shownCount++
                }

                if (showCard(setOf(SettingsCategory.TABS), "tabs bottom bar navigation pill docked minimal icon style indicator height corner custom label mini player dock shape opacity buttons")) {
                    StudioTabsAndMiniPlayerCard(
                        libraryState = libraryState,
                        onAction = onPhase26Action,
                        onOpenStudio = { activeStudioPage = SettingsStudioPage.TABS_AND_BAR }
                    )
                    shownCount++
                }

                if (showCard(setOf(SettingsCategory.SCREENS, SettingsCategory.PLAYER), "screen layout home header grid tracks browse view mode fast scroller banner sticky playlist cover size queue density lyrics backdrop glow now playing alignment marquee seekbar thumb volume artwork scale gesture double tap swipe like favorite skip shortcut")) {
                    StudioScreenLayoutsCard(
                        libraryState = libraryState,
                        onAction = onPhase26Action,
                        onOpenStudio = { activeStudioPage = SettingsStudioPage.SCREEN_LAYOUTS },
                        onOpenCustomizeHome = onOpenCustomizeHome?.let { open ->
                            {
                                onDismiss()
                                open()
                            }
                        }
                    )
                    shownCount++
                }

            if (showCard(setOf(SettingsCategory.THEMES, SettingsCategory.COLORS), "appearance theme mode dark light system material you accent amoled contrast glow reduce motion")) {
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
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.THEMES, SettingsCategory.COLORS), "glass frosted intensity corner roundness background aura mesh gradient solid ambient softness blur")) {
                StudioSurfaceGlassCard(
                    libraryState = libraryState,
                    onAction = onPhase25Action
                )
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.COLORS), "custom hex accent primary secondary color picker")) {
                SettingsCustomAccentHexCard(
                    libraryState = libraryState,
                    onCustomAccentColorsChange = onCustomAccentColorsChange
                )
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.THEMES), "night schedule dark mode automatic clock window")) {
                SettingsNightScheduleCard(
                    libraryState = libraryState,
                    onNightScheduleChange = onNightScheduleChange
                )
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.THEMES, SettingsCategory.SCREENS), "collection theme overrides album playlist")) {
                SettingsCollectionOverridesCard(
                    libraryState = libraryState,
                    onCollectionThemeOverridesChange = onCollectionThemeOverridesChange
                )
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.THEMES, SettingsCategory.SCREENS), "font typography text scale lyrics alignment spacing fade")) {
                SettingsTypographyAndLyricsCard(
                    libraryState = libraryState,
                    onFontPresetChange = onFontPresetChange,
                    onUiTextScaleChange = onUiTextScaleChange,
                    onLyricsFontScaleChange = onLyricsFontScaleChange,
                    onLyricsAlignmentChange = onLyricsAlignmentChange,
                    onLyricsLineSpacingChange = onLyricsLineSpacingChange,
                    onLyricsFadeInactiveChange = onLyricsFadeInactiveChange
                )
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.THEMES), "font weight bias letter spacing tracking bold light")) {
                StudioTypographyFineTuneCard(
                    libraryState = libraryState,
                    onAction = onPhase25Action
                )
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.PLAYER), "seekbar waveform visualizer spectrum now playing visuals")) {
                SettingsNowPlayingVisualsCard(
                    libraryState = libraryState,
                    onSeekBarStyleChange = onSeekBarStyleChange,
                    onVisualizerStyleChange = onVisualizerStyleChange
                )
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.PLAYER), "vinyl spin speed rpm label artwork border shadow tilt parallax tap action")) {
                StudioVinylArtworkCard(
                    libraryState = libraryState,
                    onAction = onPhase25Action
                )
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.PLAYER), "now playing layout preset badges actions transport button shape play icon style")) {
                StudioNowPlayingCustomizationCard(
                    libraryState = libraryState,
                    onAction = onPhase25Action
                )
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.TABS, SettingsCategory.SCREENS), "mini player style progress favorite home card density")) {
                SettingsLayoutAndDensityCard(
                    libraryState = libraryState,
                    onMiniPlayerStyleChange = onMiniPlayerStyleChange,
                    onMiniPlayerShowProgressChange = onMiniPlayerShowProgressChange,
                    onMiniPlayerShowFavoriteChange = onMiniPlayerShowFavoriteChange,
                    onHomeCardDensityChange = onHomeCardDensityChange
                )
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.TABS), "navigation bar tabs reorder drag show hide labels")) {
                SettingsNavigationBarCard(
                    libraryState = libraryState,
                    onNavLabelModeChange = onNavLabelModeChange,
                    onNavTabsConfigChange = onNavTabsConfigChange
                )
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.PLAYER, SettingsCategory.TABS), "seek interval skip swipe gesture double tap artwork")) {
                SettingsSeekAndGesturesCard(
                    libraryState = libraryState,
                    onSeekBackSecondsChange = onSeekBackSecondsChange,
                    onSeekForwardSecondsChange = onSeekForwardSecondsChange,
                    onMiniPlayerSwipeActionChange = onMiniPlayerSwipeActionChange,
                    onArtworkSwipeEnabledChange = onArtworkSwipeEnabledChange,
                    onDoubleTapSeekEnabledChange = onDoubleTapSeekEnabledChange
                )
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.SCREENS, SettingsCategory.TABS), "track row layout badges swipe greeting startup tab")) {
                StudioRowsGesturesStartupCard(
                    libraryState = libraryState,
                    onAction = onPhase25Action
                )
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.THEMES, SettingsCategory.PLAYER), "haptics feedback vibration animation speed motion")) {
                StudioFeelMotionCard(
                    libraryState = libraryState,
                    onAction = onPhase25Action
                )
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.AUDIO), "audio crossfade replaygain normalization bluetooth radio shake gapless fade pause silence dsp")) {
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
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.LIBRARY), "library filters min duration excluded folders lrc lyrics export missing covers health")) {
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
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.BACKUP, SettingsCategory.LIBRARY), "backup json export import duplicate cache footprint storage")) {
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
                shownCount++
            }

            if (showCard(setOf(SettingsCategory.LIBRARY, SettingsCategory.AUDIO), "equalizer customize home error log rescan import files folder tour")) {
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
                shownCount++
            }

            if (shownCount == 0) {
                SettingsEmptySearchState(
                    query = searchQuery,
                    onClear = {
                        searchQuery = ""
                        selectedCategory = SettingsCategory.ALL
                    }
                )
            }
            }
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
