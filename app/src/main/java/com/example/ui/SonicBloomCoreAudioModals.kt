package com.example.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.EqualizerState
import com.example.data.model.ErrorLogEntry
import com.example.data.model.ErrorLogExportFormat
import com.example.playback.PlaybackHeaderState
import com.example.ui.components.BatchReplayGainSheet
import com.example.ui.components.EqualizerBottomSheet
import com.example.ui.components.ErrorLogSheet
import com.example.ui.components.PlaybackSpeedDialog
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.SleepTimerDialog
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.SonicBloomViewModel

/**
 * Core audio, equalizer, diagnostics, sleep timer, speed, and queue modals
 * extracted from [SonicBloomModalHost] to keep both hosts focused and concise.
 */
@Composable
internal fun SonicBloomCoreAudioModals(
    viewModel: SonicBloomViewModel,
    libraryState: LibraryUiState,
    playbackHeaderState: PlaybackHeaderState,
    equalizerState: EqualizerState,
    showBatchReplayGain: Boolean,
    onDismissBatchReplayGain: () -> Unit,
    showErrorLogSheet: Boolean,
    onDismissErrorLog: () -> Unit,
    onShareErrorLogs: (List<ErrorLogEntry>, ErrorLogExportFormat) -> Unit,
    onExportErrorLogs: (List<ErrorLogEntry>, ErrorLogExportFormat) -> Unit,
    onCopyErrorLogs: (List<ErrorLogEntry>) -> Unit,
    showEqualizer: Boolean,
    onDismissEqualizer: () -> Unit,
    onLaunchAutoEqImport: () -> Unit,
    onLaunchEqPresetJsonImport: () -> Unit,
    showSleepTimer: Boolean,
    onDismissSleepTimer: () -> Unit,
    showSpeedDialog: Boolean,
    onDismissSpeedDialog: () -> Unit,
    showQueueSheet: Boolean,
    onDismissQueueSheet: () -> Unit
) {
    if (showBatchReplayGain) {
        val replayGainScanState by viewModel.replayGainScanState.collectAsStateWithLifecycle()
        BatchReplayGainSheet(
            progress = com.example.data.model.BatchReplayGainProgress(
                isScanning = replayGainScanState.isScanning,
                completed = replayGainScanState.scannedCount,
                total = replayGainScanState.totalCount,
                currentTrackTitle = replayGainScanState.currentTrackTitle,
                updatedCount = replayGainScanState.scannedCount,
                lastCompletedSummary = replayGainScanState.lastSummary
            ),
            totalLibraryTracks = libraryState.allTracks.size,
            onStartScan = { viewModel.startReplayGainScan(libraryState.allTracks, embedTags = true) },
            onCancelScan = viewModel::cancelReplayGainScan,
            onDismiss = onDismissBatchReplayGain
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
        val eqCompareBypassActive by viewModel.eqCompareBypassActive.collectAsStateWithLifecycle()
        val abLoudnessMatchDb by viewModel.abLoudnessMatchDb.collectAsStateWithLifecycle()
        EqualizerBottomSheet(
            equalizerState = equalizerState,
            presets = viewModel.builtInEqualizerPresets,
            onDismiss = {
                viewModel.clearEqCompareBypass()
                onDismissEqualizer()
            },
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
            onImportEqPresetJson = onLaunchEqPresetJsonImport,
            tubeWarmthStrength = libraryState.tubeWarmthStrength,
            roomAmbienceStrength = libraryState.roomAmbienceStrength,
            onTubeWarmthChange = viewModel::setTubeWarmthStrength,
            onRoomAmbienceChange = viewModel::setRoomAmbienceStrength,
            compareBypassActive = eqCompareBypassActive,
            onToggleCompareBypass = viewModel::toggleEqCompareBypass,
            loudnessMatchedEqAb = libraryState.loudnessMatchedEqAb,
            abLoudnessMatchDb = abLoudnessMatchDb,
            onLoudnessMatchedEqAbChange = viewModel::setLoudnessMatchedEqAb,
            subBassMonoCutoffHz = libraryState.subBassMonoCutoffHz,
            onSubBassMonoCutoffChange = viewModel::setSubBassMonoCutoffHz,
            spatialSoundstagePreset = libraryState.spatialSoundstagePreset,
            onApplySpatialSoundstagePreset = viewModel::applySpatialSoundstagePreset,
            tiltEqDb = libraryState.tiltEqDb,
            onTiltEqDbChange = viewModel::setTiltEqDb,
            eqSnapshotSlotA = libraryState.eqSnapshotSlotA,
            eqSnapshotSlotB = libraryState.eqSnapshotSlotB,
            onSaveEqSnapshotSlot = viewModel::saveEqSnapshotSlot,
            onLoadEqSnapshotSlot = viewModel::loadEqSnapshotSlot,
            onClearEqSnapshotSlot = viewModel::clearEqSnapshotSlot,
            volumeCapDb = libraryState.volumeCapDb,
            stereoSwapChannels = libraryState.stereoSwapChannels,
            phaseInvertEnabled = libraryState.phaseInvertEnabled,
            onVolumeCapDbChange = viewModel::setVolumeCapDb,
            onStereoSwapChannelsChange = viewModel::setStereoSwapChannels,
            onPhaseInvertEnabledChange = viewModel::setPhaseInvertEnabled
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
            onDeleteQueueWorkspace = viewModel::deleteQueueWorkspace,
            radioMoodLock = libraryState.radioMoodLock,
            radioSkippedArtists = libraryState.radioSkippedArtists,
            currentArtistName = playbackHeaderState.currentTrack?.artist,
            onSetRadioMoodLock = viewModel::setRadioMoodLock,
            onToggleRadioSkippedArtist = viewModel::toggleRadioSkippedArtist,
            onClearRadioSkippedArtists = viewModel::clearRadioSkippedArtists
        )
    }
}
