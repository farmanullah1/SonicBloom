package com.example.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.data.model.AudioTrack
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.DuplicateGroup
import com.example.data.model.EqualizerState
import com.example.data.model.ErrorLogEntry
import com.example.data.model.ErrorLogExportFormat
import com.example.data.model.GlobalSearchResults
import com.example.data.model.withAnnotation
import com.example.playback.PlaybackHeaderState
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.BatchTagEditorDialog
import com.example.ui.components.DuplicateTracksSheet
import com.example.ui.components.EqualizerBottomSheet
import com.example.ui.components.ErrorLogSheet
import com.example.ui.components.GlobalSearchSheet
import com.example.ui.components.HomeCustomizeDialog
import com.example.ui.components.ListeningInsightsSheet
import com.example.ui.components.LyricsSyncStudioSheet
import com.example.ui.components.MultiTrackPickerDialog
import com.example.ui.components.PlaybackSpeedDialog
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.SmartPlaylistBuilderSheet
import com.example.ui.components.StudioSettingsSheet
import com.example.ui.components.TrackBookmarksSheet
import com.example.ui.components.TrackDetailsDialog
import com.example.ui.components.TrackOptionsBottomSheet
import com.example.ui.navigation.AlbumDetailRoute
import com.example.ui.navigation.ArtistDetailRoute
import com.example.ui.navigation.GenreDetailRoute
import com.example.ui.navigation.PlaylistDetailRoute
import com.example.ui.util.LyricsSyncCodec
import com.example.ui.util.SyncStudioLine
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.SonicBloomViewModel

@Composable
internal fun SonicBloomModalHost(
    viewModel: SonicBloomViewModel,
    navController: NavHostController,
    libraryState: LibraryUiState,
    playbackHeaderState: PlaybackHeaderState,
    equalizerState: EqualizerState,
    selectedTrackIds: Set<String>,
    globalSearchQuery: String,
    globalSearchResults: GlobalSearchResults,
    duplicateGroups: List<DuplicateGroup>,
    sheetTrack: AudioTrack?,
    sheetPlaylistId: Long?,
    onDismissTrackSheet: () -> Unit,
    onOpenAddToPlaylistForTrack: (AudioTrack) -> Unit,
    onShowDetailsForTrack: (AudioTrack) -> Unit,
    addToPlaylistTrack: AudioTrack?,
    onDismissAddToPlaylist: () -> Unit,
    showBatchAddPlaylistDialog: Boolean,
    onDismissBatchAddPlaylist: () -> Unit,
    batchTagPool: List<AudioTrack>?,
    onDismissBatchTagPool: () -> Unit,
    batchPickerPlaylistId: Long?,
    onDismissBatchPicker: () -> Unit,
    detailsTrack: AudioTrack?,
    onDismissDetails: () -> Unit,
    onChooseCustomArt: (AudioTrack) -> Unit,
    showSettingsSheet: Boolean,
    onDismissSettings: () -> Unit,
    showEqualizer: Boolean,
    onOpenEqualizer: () -> Unit,
    onDismissEqualizer: () -> Unit,
    showSleepTimer: Boolean,
    onDismissSleepTimer: () -> Unit,
    showSpeedDialog: Boolean,
    onDismissSpeedDialog: () -> Unit,
    showQueueSheet: Boolean,
    onDismissQueueSheet: () -> Unit,
    showInsightsSheet: Boolean,
    onDismissInsightsSheet: () -> Unit,
    showGlobalSearch: Boolean,
    onDismissGlobalSearch: () -> Unit,
    showBookmarksSheet: Boolean,
    onDismissBookmarksSheet: () -> Unit,
    showDuplicateFinder: Boolean,
    onOpenDuplicateFinder: () -> Unit,
    onDismissDuplicateFinder: () -> Unit,
    showCustomizeHome: Boolean,
    onOpenCustomizeHome: () -> Unit,
    onDismissCustomizeHome: () -> Unit,
    showSmartPlaylistBuilder: Boolean,
    editingSmartPlaylist: CustomSmartPlaylist?,
    onDismissSmartPlaylistBuilder: () -> Unit,
    showLyricsStudio: Boolean,
    onDismissLyricsStudio: () -> Unit,
    onLaunchImport: () -> Unit,
    onLaunchImportFolder: () -> Unit = {},
    onLaunchJsonBackupExport: () -> Unit,
    onLaunchJsonBackupImport: () -> Unit,
    onLaunchLrcExport: (String, String) -> Unit,
    showErrorLogSheet: Boolean = false,
    onOpenErrorLog: () -> Unit = {},
    onDismissErrorLog: () -> Unit = {},
    onShareErrorLogs: (List<ErrorLogEntry>, ErrorLogExportFormat) -> Unit = { _, _ -> },
    onExportErrorLogs: (List<ErrorLogEntry>, ErrorLogExportFormat) -> Unit = { _, _ -> },
    onCopyErrorLogs: (List<ErrorLogEntry>) -> Unit = {},
    onDeleteDuplicateTracks: (List<AudioTrack>) -> Unit = {},
    onLaunchAutoEqImport: () -> Unit = {},
    onLaunchMediaStoreWrite: (android.content.IntentSender, com.example.ui.util.PendingMediaStoreWriteAction) -> Unit = { _, _ -> },
    onLaunchSidecarLrcFolderPicker: (AudioTrack, String) -> Unit = { _, _ -> },
    onReplayAudioTour: (() -> Unit)? = null,
    onLaunchThemePresetExport: () -> Unit = {},
    onLaunchThemePresetImport: () -> Unit = {},
    onLaunchCueImport: () -> Unit = {},
    showMissingCovers: Boolean = false,
    onOpenMissingCovers: () -> Unit = {},
    onDismissMissingCovers: () -> Unit = {},
    showSavedAbLoops: Boolean = false,
    onDismissSavedAbLoops: () -> Unit = {},
    showSignalChainSheet: Boolean = false,
    signalChainTrack: AudioTrack? = null,
    onDismissSignalChainSheet: () -> Unit = {},
    showLibraryHealthSheet: Boolean = false,
    onOpenLibraryHealth: () -> Unit = {},
    onDismissLibraryHealth: () -> Unit = {},
    onLaunchEqPresetJsonImport: () -> Unit = {}
) {
    sheetTrack?.let { track ->
        TrackOptionsBottomSheet(
            track = track,
            playlistContextId = sheetPlaylistId,
            onDismiss = onDismissTrackSheet,
            onPlayNext = { viewModel.playNext(track) },
            onAddToQueue = { viewModel.addToQueue(track) },
            onToggleFavorite = { viewModel.toggleFavorite(track) },
            onOpenAddToPlaylist = { onOpenAddToPlaylistForTrack(track) },
            onShowDetails = { onShowDetailsForTrack(track) },
            onRemoveFromPlaylist = sheetPlaylistId?.let { pid ->
                { viewModel.removeTrackFromPlaylist(pid, track.id) }
            }
        )
    }

    addToPlaylistTrack?.let { track ->
        AddToPlaylistDialog(
            subtitleLabel = track.title,
            playlists = libraryState.playlists,
            isDuplicateName = { name -> viewModel.isPlaylistNameDuplicate(name) },
            onDismiss = onDismissAddToPlaylist,
            onSelectPlaylist = { pid -> viewModel.addTrackToPlaylist(pid, track.id) },
            onCreateAndAdd = { newName -> viewModel.createPlaylist(newName, track.id) }
        )
    }

    if (showBatchAddPlaylistDialog && selectedTrackIds.isNotEmpty()) {
        AddToPlaylistDialog(
            subtitleLabel = "${selectedTrackIds.size} selected tracks",
            playlists = libraryState.playlists,
            isDuplicateName = { name -> viewModel.isPlaylistNameDuplicate(name) },
            onDismiss = onDismissBatchAddPlaylist,
            onSelectPlaylist = { pid ->
                onDismissBatchAddPlaylist()
                viewModel.batchAddToPlaylist(pid)
            },
            onCreateAndAdd = { newName ->
                onDismissBatchAddPlaylist()
                viewModel.batchCreateAndAddToPlaylist(newName)
            }
        )
    }

    LaunchedEffect(batchTagPool, selectedTrackIds) {
        if (batchTagPool != null && selectedTrackIds.isEmpty()) {
            onDismissBatchTagPool()
        }
    }

    batchTagPool?.let { pool ->
        if (selectedTrackIds.isNotEmpty()) {
            BatchTagEditorDialog(
                selectedCount = selectedTrackIds.size,
                onDismiss = onDismissBatchTagPool,
                onApply = { artist, album, genre, year ->
                    viewModel.saveBatchMetadataOverrides(pool, artist, album, genre, year)
                },
                onWriteToFiles = { artist, album, genre, year ->
                    viewModel.writeBatchTagsToAudioFiles(pool, artist, album, genre, year) { pi, action ->
                        onLaunchMediaStoreWrite(pi.intentSender, action)
                    }
                }
            )
        }
    }

    batchPickerPlaylistId?.let { pid ->
        val existingIds = libraryState.playlists.find { it.id == pid }?.trackIds?.toSet().orEmpty()
        MultiTrackPickerDialog(
            availableTracks = libraryState.allTracks,
            existingTrackIds = existingIds,
            onDismiss = onDismissBatchPicker,
            onAddSelected = { selected -> viewModel.addTracksToPlaylist(pid, selected) }
        )
    }

    detailsTrack?.let { track ->
        val trackAnnotations by viewModel.trackAnnotations.collectAsStateWithLifecycle()
        val baseTrack = libraryState.allTracks.find { it.id == track.id } ?: track
        val latestTrack = baseTrack.withAnnotation(trackAnnotations[baseTrack.id])
        TrackDetailsDialog(
            track = latestTrack,
            onDismiss = onDismissDetails,
            onSaveMetadataOverride = { newTitle, newArtist, newAlbum ->
                viewModel.saveTrackMetadataOverride(latestTrack.id, newTitle, newArtist, newAlbum)
            },
            onSaveExtendedTags = { newTitle, newArtist, newAlbum, newGenre, newYear ->
                viewModel.saveTrackMetadataOverride(
                    trackId = latestTrack.id,
                    title = newTitle,
                    artist = newArtist,
                    album = newAlbum,
                    genre = newGenre,
                    year = newYear
                )
            },
            onResetMetadataOverride = {
                viewModel.clearTrackMetadataOverride(latestTrack.id)
            },
            onChooseCustomArt = { onChooseCustomArt(latestTrack) },
            onResetCustomArt = { viewModel.clearCustomArtwork(latestTrack.id) },
            onSetRating = { rating -> viewModel.setTrackRating(latestTrack.id, rating) },
            onSetMoodTags = { tags -> viewModel.setTrackMoodTags(latestTrack.id, tags) },
            onWriteTagsToFile = { newTitle, newArtist, newAlbum, newGenre, newYear ->
                viewModel.writeTrackTagsToAudioFile(
                    track = latestTrack,
                    title = newTitle,
                    artist = newArtist,
                    album = newAlbum,
                    genre = newGenre,
                    year = newYear,
                    embedCustomArt = false
                ) { pi, action ->
                    onLaunchMediaStoreWrite(pi.intentSender, action)
                }
            },
            onWriteTagsAndArtToFile = { newTitle, newArtist, newAlbum, newGenre, newYear, embedArt ->
                viewModel.writeTrackTagsToAudioFile(
                    track = latestTrack,
                    title = newTitle,
                    artist = newArtist,
                    album = newAlbum,
                    genre = newGenre,
                    year = newYear,
                    embedCustomArt = embedArt
                ) { pi, action ->
                    onLaunchMediaStoreWrite(pi.intentSender, action)
                }
            },
            onScanReplayGain = {
                viewModel.scanSingleTrackReplayGain(latestTrack, embedTag = true)
            },
            linerNote = libraryState.trackLinerNotes[latestTrack.id].orEmpty(),
            onSaveLinerNote = { note -> viewModel.setTrackLinerNote(latestTrack.id, note) }
        )
    }

    if (showSettingsSheet) {
        val unresolvedErrorCount by viewModel.unresolvedErrorCount.collectAsStateWithLifecycle()
        val replayGainScanState by viewModel.replayGainScanState.collectAsStateWithLifecycle()
        StudioSettingsSheet(
            libraryState = libraryState,
            onDismiss = onDismissSettings,
            onSelectThemeMode = viewModel::setThemeMode,
            onOpenEqualizer = onOpenEqualizer,
            onRescanLibrary = { viewModel.rescanLibrary(showFeedback = true) },
            onImportAudioFiles = onLaunchImport,
            onCrossfadeChange = viewModel::setCrossfadeSeconds,
            onVolumeNormalizationChange = viewModel::setVolumeNormalizationEnabled,
            onMinDurationChange = viewModel::setMinTrackDurationSec,
            onToggleExcludedFolder = viewModel::toggleExcludedFolder,
            onClearExcludedFolders = viewModel::clearExcludedFolders,
            onClearArtworkCache = viewModel::clearArtworkCache,
            onMaterialYouChange = viewModel::setUseMaterialYou,
            onAccentPresetChange = viewModel::setStudioAccentPreset,
            onBluetoothAutoPlayChange = viewModel::setBluetoothAutoPlayEnabled,
            infiniteRadioEnabled = playbackHeaderState.infiniteRadioEnabled,
            onInfiniteRadioChange = viewModel::setInfiniteRadioEnabled,
            onShakeToSkipChange = viewModel::setShakeToSkipEnabled,
            duplicateGroupCount = duplicateGroups.size,
            onOpenDuplicateFinder = onOpenDuplicateFinder,
            onExportJsonBackup = onLaunchJsonBackupExport,
            onImportJsonBackup = onLaunchJsonBackupImport,
            onZeroGapAlbumModeChange = viewModel::setZeroGapAlbumMode,
            onSoftResumeFadeInChange = viewModel::setSoftResumeFadeIn,
            onReduceMotionChange = viewModel::setReduceMotionEnabled,
            onOpenCustomizeHome = {
                onDismissSettings()
                onOpenCustomizeHome()
            },
            unresolvedErrorCount = unresolvedErrorCount,
            onOpenErrorLog = onOpenErrorLog,
            onImportAudioFolder = onLaunchImportFolder,
            onReplayGainAlbumModeChange = viewModel::setReplayGainAlbumMode,
            onAutoSyncSidecarLrcChange = viewModel::setAutoSyncSidecarLrc,
            onAmbientGlowIntensityChange = viewModel::setAmbientGlowIntensity,
            onBtAutoSwitchToastChange = viewModel::setBtAutoSwitchToastEnabled,
            replayGainScanState = replayGainScanState,
            onStartReplayGainScan = { embedTags ->
                viewModel.startReplayGainScan(libraryState.allTracks, embedTags)
            },
            onCancelReplayGainScan = viewModel::cancelReplayGainScan,
            onReplayAudioTour = onReplayAudioTour,
            onAmoledBlackChange = viewModel::setAmoledBlackEnabled,
            onHighContrastChange = viewModel::setHighContrastEnabled,
            onFontPresetChange = viewModel::setAppFontPreset,
            onUiTextScaleChange = viewModel::setUiTextScale,
            onLyricsFontScaleChange = viewModel::setLyricsFontScale,
            onLyricsAlignmentChange = viewModel::setLyricsAlignment,
            onLyricsLineSpacingChange = viewModel::setLyricsLineSpacingScale,
            onLyricsFadeInactiveChange = viewModel::setLyricsFadeInactiveLines,
            onSeekBarStyleChange = viewModel::setSeekBarStyle,
            onVisualizerStyleChange = viewModel::setVisualizerStyle,
            onMiniPlayerStyleChange = viewModel::setMiniPlayerStyle,
            onMiniPlayerShowProgressChange = viewModel::setMiniPlayerShowProgress,
            onMiniPlayerShowFavoriteChange = viewModel::setMiniPlayerShowFavorite,
            onHomeCardDensityChange = viewModel::setHomeCardDensity,
            onNavLabelModeChange = viewModel::setBottomNavLabelMode,
            onNavTabsConfigChange = viewModel::setBottomNavTabsConfig,
            onSeekBackSecondsChange = viewModel::setSeekBackSeconds,
            onSeekForwardSecondsChange = viewModel::setSeekForwardSeconds,
            onMiniPlayerSwipeActionChange = viewModel::setMiniPlayerSwipeAction,
            onArtworkSwipeEnabledChange = viewModel::setNowPlayingArtworkSwipeEnabled,
            onDoubleTapSeekEnabledChange = viewModel::setNowPlayingDoubleTapSeekEnabled,
            onApplyThemePreset = viewModel::applyThemePreset,
            onSaveCustomThemePreset = viewModel::saveCurrentThemePreset,
            onDeleteCustomThemePreset = viewModel::deleteCustomThemePreset,
            onExportThemePresetJson = onLaunchThemePresetExport,
            onImportThemePresetJson = onLaunchThemePresetImport,
            onResetCustomizations = viewModel::resetCustomizationsToDefaults,
            onCustomAccentColorsChange = viewModel::setCustomAccentColors,
            onNightScheduleChange = viewModel::setNightSchedule,
            onShareThemePresetJson = viewModel::shareThemePresetJson,
            onBatchExportSidecarLrc = { viewModel.previewBatchSidecarExport() },
            onCollectionThemeOverridesChange = viewModel::setCollectionThemeOverridesEnabled,
            onPerTrackAudioMemoryChange = viewModel::setPerTrackAudioMemoryEnabled,
            onOpenMissingCovers = onOpenMissingCovers,
            onOpenLibraryHealth = onOpenLibraryHealth
        )
    }

    if (showErrorLogSheet) {
        val allErrorLogs by viewModel.errorLogs.collectAsStateWithLifecycle()
        val filteredErrorLogs by viewModel.filteredErrorLogs.collectAsStateWithLifecycle()
        val errorLogFilter by viewModel.errorLogFilter.collectAsStateWithLifecycle()
        val unresolvedErrorCount by viewModel.unresolvedErrorCount.collectAsStateWithLifecycle()
        ErrorLogSheet(
            allLogsCount = allErrorLogs.size,
            filteredLogs = filteredErrorLogs,
            unresolvedCount = unresolvedErrorCount,
            filter = errorLogFilter,
            onQueryChange = viewModel::updateErrorLogSearchQuery,
            onToggleSeverity = viewModel::setErrorLogSeverityFilter,
            onToggleStatus = viewModel::setErrorLogStatusFilter,
            onToggleCause = viewModel::setErrorLogCauseFilter,
            onClearFilters = viewModel::clearErrorLogFilters,
            onUpdateStatus = viewModel::updateErrorLogStatus,
            onDeleteEntry = viewModel::deleteErrorLog,
            onClearResolved = viewModel::clearResolvedErrorLogs,
            onClearAll = viewModel::clearAllErrorLogs,
            onShareLogs = onShareErrorLogs,
            onExportLogs = onExportErrorLogs,
            onCopyLogs = onCopyErrorLogs,
            onDismiss = onDismissErrorLog
        )
    }

    if (showEqualizer) {
        val liveAudioMeter by viewModel.liveAudioMeter.collectAsStateWithLifecycle()
        EqualizerBottomSheet(
            equalizerState = equalizerState,
            presets = viewModel.builtInEqualizerPresets,
            onDismiss = onDismissEqualizer,
            onToggleEnabled = viewModel::setEqEnabled,
            onSelectPreset = viewModel::applyEqPreset,
            onBandLevelChange = viewModel::setEqBandLevel,
            onBassBoostChange = viewModel::setBassBoost,
            onVirtualizerChange = viewModel::setVirtualizerStrength,
            stereoBalance = playbackHeaderState.stereoBalance,
            onStereoBalanceChange = viewModel::setStereoBalance,
            preampGainDb = playbackHeaderState.preampGainDb,
            onPreampGainChange = viewModel::setPreampGainDb,
            monoDownmixEnabled = playbackHeaderState.monoDownmixEnabled,
            onMonoDownmixChange = viewModel::setMonoDownmixEnabled,
            onSaveCustomPreset = viewModel::saveCustomEqPreset,
            onDeleteCustomPreset = viewModel::deleteCustomEqPreset,
            onDspBandLevelChange = viewModel::setDspBandLevel,
            onResetDspBands = viewModel::resetDspBands,
            onStereoWidthChange = viewModel::setStereoWidth,
            onSelectOutputRoute = viewModel::selectOutputProfileRoute,
            onAutoSwitchOutputChange = viewModel::setAutoSwitchDeviceEq,
            onSaveCurrentProfileForRoute = viewModel::saveCurrentProfileForRoute,
            onImportAutoEqProfile = onLaunchAutoEqImport,
            onSelectAutoEqProfile = viewModel::selectAutoEqProfile,
            onDeleteAutoEqProfile = viewModel::deleteAutoEqProfile,
            onBindAutoEqToRoute = viewModel::bindAutoEqProfileToRoute,
            onBindAutoEqToBluetoothDevice = viewModel::bindAutoEqProfileToBluetoothDevice,
            onRemoveBluetoothDeviceBinding = viewModel::removeBluetoothDeviceBinding,
            autoSwitchGenreEqEnabled = libraryState.autoSwitchGenreEqEnabled,
            genreEqBindings = libraryState.genreEqBindings,
            availableGenres = libraryState.genres.map { it.name },
            currentTrackGenre = playbackHeaderState.currentTrack?.genre,
            onAutoSwitchGenreEqChange = viewModel::setAutoSwitchGenreEqEnabled,
            onSetGenreEqBinding = viewModel::setGenreEqBinding,
            crossfeedEnabled = libraryState.crossfeedEnabled,
            crossfeedStrength = libraryState.crossfeedStrength,
            nightCompressorEnabled = libraryState.nightCompressorEnabled,
            liveMeter = liveAudioMeter,
            onCrossfeedEnabledChange = viewModel::setCrossfeedEnabled,
            onCrossfeedStrengthChange = viewModel::setCrossfeedStrength,
            onNightCompressorChange = viewModel::setNightCompressorEnabled,
            onShareEqPresetJson = viewModel::shareCurrentEqPresetJson,
            onImportEqPresetJson = onLaunchEqPresetJsonImport
        )
    }

    if (showSleepTimer) {
        SleepTimerDialog(
            sleepTimer = playbackHeaderState.sleepTimer,
            onDismiss = onDismissSleepTimer,
            onSelectMinutes = viewModel::startSleepTimerMinutes,
            onSelectEndOfTrack = viewModel::startSleepAfterCurrentTrack,
            onCancelTimer = viewModel::cancelSleepTimer,
            onToggleFadeOut = viewModel::setSleepTimerFadeOut,
            onToggleAutoBookmark = viewModel::setSleepTimerAutoBookmark
        )
    }

    if (showSpeedDialog) {
        val activeTrackId = playbackHeaderState.currentTrack?.id
        val savedMemory = activeTrackId?.let { libraryState.perTrackAudioMemory[it] }
        PlaybackSpeedDialog(
            currentSpeed = playbackHeaderState.playbackSpeed,
            onDismiss = onDismissSpeedDialog,
            onSelectSpeed = viewModel::setPlaybackSpeed,
            currentPitch = playbackHeaderState.playbackPitch,
            skipSilenceEnabled = playbackHeaderState.skipSilenceEnabled,
            onSelectPitch = viewModel::setPlaybackPitch,
            onToggleSkipSilence = viewModel::setSkipSilenceEnabled,
            hasSavedTrackMemory = libraryState.perTrackAudioMemoryEnabled && savedMemory != null,
            savedPreampDb = savedMemory?.preampGainDb ?: 0f,
            onResetTrackMemory = { viewModel.clearMemoryForCurrentTrack() }
        )
    }

    if (showQueueSheet) {
        val queueSnapshots by viewModel.queueSnapshots.collectAsStateWithLifecycle()
        QueueBottomSheet(
            queue = playbackHeaderState.queue,
            currentIndex = playbackHeaderState.currentIndex,
            isPlaying = playbackHeaderState.isPlaying,
            onDismiss = onDismissQueueSheet,
            onJumpToIndex = viewModel::jumpToQueueIndex,
            onMoveItem = viewModel::moveQueueItem,
            onRemoveIndex = viewModel::removeFromQueue,
            onClearQueue = viewModel::clearQueue,
            onSaveQueueAsPlaylist = viewModel::saveCurrentQueueAsPlaylist,
            isDuplicatePlaylistName = { name -> viewModel.isPlaylistNameDuplicate(name) },
            infiniteRadioEnabled = playbackHeaderState.infiniteRadioEnabled,
            onToggleInfiniteRadio = viewModel::setInfiniteRadioEnabled,
            queueHistory = playbackHeaderState.queueHistory,
            onJumpToHistoryTrack = viewModel::jumpToHistoryTrack,
            onClearHistory = viewModel::clearQueueHistory,
            pinnedTrackIds = playbackHeaderState.pinnedTrackIds,
            onTogglePinTrack = viewModel::togglePinQueueTrack,
            onMoveToPlayNext = viewModel::moveQueueItemToPlayNext,
            onMoveToEnd = viewModel::moveQueueItemToEnd,
            onClearUnpinned = viewModel::clearUnpinnedQueue,
            queueSnapshots = queueSnapshots,
            onSaveQueueWorkspace = viewModel::saveQueueWorkspace,
            onRestoreQueueWorkspace = viewModel::restoreQueueWorkspace,
            onDeleteQueueWorkspace = viewModel::deleteQueueWorkspace
        )
    }

    SonicBloomToolModals(
        viewModel = viewModel,
        navController = navController,
        libraryState = libraryState,
        playbackHeaderState = playbackHeaderState,
        equalizerState = equalizerState,
        globalSearchQuery = globalSearchQuery,
        globalSearchResults = globalSearchResults,
        duplicateGroups = duplicateGroups,
        showInsightsSheet = showInsightsSheet,
        onDismissInsightsSheet = onDismissInsightsSheet,
        showGlobalSearch = showGlobalSearch,
        onDismissGlobalSearch = onDismissGlobalSearch,
        showBookmarksSheet = showBookmarksSheet,
        onDismissBookmarksSheet = onDismissBookmarksSheet,
        showMissingCovers = showMissingCovers,
        onDismissMissingCovers = onDismissMissingCovers,
        showSavedAbLoops = showSavedAbLoops,
        onDismissSavedAbLoops = onDismissSavedAbLoops,
        showSignalChainSheet = showSignalChainSheet,
        signalChainTrack = signalChainTrack,
        onDismissSignalChainSheet = onDismissSignalChainSheet,
        onOpenEqualizerFromChain = {
            onDismissSignalChainSheet()
            onOpenEqualizer()
        },
        showLibraryHealthSheet = showLibraryHealthSheet,
        onDismissLibraryHealth = onDismissLibraryHealth,
        showDuplicateFinder = showDuplicateFinder,
        onDismissDuplicateFinder = onDismissDuplicateFinder,
        onDeleteDuplicateTracks = onDeleteDuplicateTracks,
        showCustomizeHome = showCustomizeHome,
        onDismissCustomizeHome = onDismissCustomizeHome,
        showSmartPlaylistBuilder = showSmartPlaylistBuilder,
        editingSmartPlaylist = editingSmartPlaylist,
        onDismissSmartPlaylistBuilder = onDismissSmartPlaylistBuilder,
        showLyricsStudio = showLyricsStudio,
        onDismissLyricsStudio = onDismissLyricsStudio,
        onLaunchCueImport = onLaunchCueImport,
        onLaunchLrcExport = onLaunchLrcExport,
        onLaunchMediaStoreWrite = onLaunchMediaStoreWrite,
        onLaunchSidecarLrcFolderPicker = onLaunchSidecarLrcFolderPicker
    )
}
