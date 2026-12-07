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
import com.example.data.model.TrackBookmark
import com.example.data.model.TrackLyrics
import com.example.playback.PlaybackUiState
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
    playbackState: PlaybackUiState,
    equalizerState: EqualizerState,
    selectedTrackIds: Set<String>,
    currentTrackLyrics: TrackLyrics?,
    globalSearchQuery: String,
    globalSearchResults: GlobalSearchResults,
    currentTrackBookmarks: List<TrackBookmark>,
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
    onDeleteDuplicateTracks: (List<AudioTrack>) -> Unit = {}
) {
    val allErrorLogs by viewModel.errorLogs.collectAsStateWithLifecycle()
    val filteredErrorLogs by viewModel.filteredErrorLogs.collectAsStateWithLifecycle()
    val errorLogFilter by viewModel.errorLogFilter.collectAsStateWithLifecycle()
    val unresolvedErrorCount by viewModel.unresolvedErrorCount.collectAsStateWithLifecycle()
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
        val latestTrack = libraryState.allTracks.find { it.id == track.id } ?: track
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
            onSetMoodTags = { tags -> viewModel.setTrackMoodTags(latestTrack.id, tags) }
        )
    }

    if (showSettingsSheet) {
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
            infiniteRadioEnabled = playbackState.infiniteRadioEnabled,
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
            onReplayGainAlbumModeChange = viewModel::setReplayGainAlbumMode
        )
    }

    if (showErrorLogSheet) {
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
        EqualizerBottomSheet(
            equalizerState = equalizerState,
            presets = viewModel.builtInEqualizerPresets,
            onDismiss = onDismissEqualizer,
            onToggleEnabled = viewModel::setEqEnabled,
            onSelectPreset = viewModel::applyEqPreset,
            onBandLevelChange = viewModel::setEqBandLevel,
            onBassBoostChange = viewModel::setBassBoost,
            onVirtualizerChange = viewModel::setVirtualizerStrength,
            stereoBalance = playbackState.stereoBalance,
            onStereoBalanceChange = viewModel::setStereoBalance,
            preampGainDb = playbackState.preampGainDb,
            onPreampGainChange = viewModel::setPreampGainDb,
            monoDownmixEnabled = playbackState.monoDownmixEnabled,
            onMonoDownmixChange = viewModel::setMonoDownmixEnabled,
            onSaveCustomPreset = viewModel::saveCustomEqPreset,
            onDeleteCustomPreset = viewModel::deleteCustomEqPreset,
            onDspBandLevelChange = viewModel::setDspBandLevel,
            onResetDspBands = viewModel::resetDspBands,
            onStereoWidthChange = viewModel::setStereoWidth,
            onSelectOutputRoute = viewModel::selectOutputProfileRoute,
            onAutoSwitchOutputChange = viewModel::setAutoSwitchDeviceEq,
            onSaveCurrentProfileForRoute = viewModel::saveCurrentProfileForRoute
        )
    }

    if (showSleepTimer) {
        SleepTimerDialog(
            sleepTimer = playbackState.sleepTimer,
            onDismiss = onDismissSleepTimer,
            onSelectMinutes = viewModel::startSleepTimerMinutes,
            onSelectEndOfTrack = viewModel::startSleepAfterCurrentTrack,
            onCancelTimer = viewModel::cancelSleepTimer,
            onToggleFadeOut = viewModel::setSleepTimerFadeOut,
            onToggleAutoBookmark = viewModel::setSleepTimerAutoBookmark
        )
    }

    if (showSpeedDialog) {
        PlaybackSpeedDialog(
            currentSpeed = playbackState.playbackSpeed,
            onDismiss = onDismissSpeedDialog,
            onSelectSpeed = viewModel::setPlaybackSpeed,
            currentPitch = playbackState.playbackPitch,
            skipSilenceEnabled = playbackState.skipSilenceEnabled,
            onSelectPitch = viewModel::setPlaybackPitch,
            onToggleSkipSilence = viewModel::setSkipSilenceEnabled
        )
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            queue = playbackState.queue,
            currentIndex = playbackState.currentIndex,
            isPlaying = playbackState.isPlaying,
            onDismiss = onDismissQueueSheet,
            onJumpToIndex = viewModel::jumpToQueueIndex,
            onMoveItem = viewModel::moveQueueItem,
            onRemoveIndex = viewModel::removeFromQueue,
            onClearQueue = viewModel::clearQueue,
            onSaveQueueAsPlaylist = viewModel::saveCurrentQueueAsPlaylist,
            isDuplicatePlaylistName = { name -> viewModel.isPlaylistNameDuplicate(name) },
            infiniteRadioEnabled = playbackState.infiniteRadioEnabled,
            onToggleInfiniteRadio = viewModel::setInfiniteRadioEnabled,
            queueHistory = playbackState.queueHistory,
            onJumpToHistoryTrack = viewModel::jumpToHistoryTrack,
            onClearHistory = viewModel::clearQueueHistory,
            pinnedTrackIds = playbackState.pinnedTrackIds,
            onTogglePinTrack = viewModel::togglePinQueueTrack,
            onMoveToPlayNext = viewModel::moveQueueItemToPlayNext,
            onMoveToEnd = viewModel::moveQueueItemToEnd,
            onClearUnpinned = viewModel::clearUnpinnedQueue
        )
    }

    if (showInsightsSheet) {
        ListeningInsightsSheet(
            insights = libraryState.insights,
            onDismiss = onDismissInsightsSheet,
            onPlayTrack = { track ->
                val idx = libraryState.allTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                val list = if (libraryState.allTracks.isNotEmpty()) libraryState.allTracks else listOf(track)
                viewModel.playTracks(list, idx)
            }
        )
    }

    if (showGlobalSearch) {
        GlobalSearchSheet(
            query = globalSearchQuery,
            results = globalSearchResults,
            recentQueries = libraryState.recentSearchQueries,
            onQueryChange = viewModel::updateGlobalSearchQuery,
            onCommitQuery = viewModel::commitRecentSearch,
            onClearRecentQueries = viewModel::clearRecentSearches,
            onDismiss = onDismissGlobalSearch,
            onPlayTrack = { track ->
                val idx = libraryState.allTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                val list = if (libraryState.allTracks.isNotEmpty()) libraryState.allTracks else listOf(track)
                viewModel.playTracks(list, idx)
            },
            onOpenAlbum = { albumKey -> navController.navigate(AlbumDetailRoute(albumKey)) },
            onOpenArtist = { artistName -> navController.navigate(ArtistDetailRoute(artistName)) },
            onOpenGenre = { genreName -> navController.navigate(GenreDetailRoute(genreName)) },
            onOpenPlaylist = { playlistId -> navController.navigate(PlaylistDetailRoute(playlistId = playlistId)) }
        )
    }

    if (showBookmarksSheet && playbackState.currentTrack != null) {
        TrackBookmarksSheet(
            trackTitle = playbackState.currentTrack?.title.orEmpty(),
            currentPositionMs = playbackState.positionMs,
            bookmarks = currentTrackBookmarks,
            onAddBookmark = viewModel::addBookmarkForCurrentTrack,
            onSeekToBookmark = viewModel::seekTo,
            onDeleteBookmark = viewModel::deleteBookmark,
            onDismiss = onDismissBookmarksSheet
        )
    }

    if (showDuplicateFinder) {
        DuplicateTracksSheet(
            groups = duplicateGroups,
            onPlayTrack = { track -> viewModel.playTracks(listOf(track), 0) },
            onExcludeFolder = { folder -> viewModel.toggleExcludedFolder(folder) },
            onDismiss = onDismissDuplicateFinder,
            onExcludeFolders = viewModel::excludeFoldersBatch,
            onDeleteDuplicateTracks = onDeleteDuplicateTracks
        )
    }

    if (showCustomizeHome) {
        HomeCustomizeDialog(
            layoutConfig = libraryState.homeLayoutConfig,
            onSaveLayout = viewModel::updateHomeLayout,
            onResetDefault = viewModel::resetHomeLayout,
            onDismiss = onDismissCustomizeHome
        )
    }

    if (showSmartPlaylistBuilder) {
        SmartPlaylistBuilderSheet(
            allTracks = libraryState.allTracks,
            initialPlaylist = editingSmartPlaylist,
            onSave = viewModel::saveCustomSmartPlaylist,
            onDelete = viewModel::deleteCustomSmartPlaylist,
            onDismiss = onDismissSmartPlaylistBuilder
        )
    }

    val activeLyricsTrack = playbackState.currentTrack
    if (showLyricsStudio && activeLyricsTrack != null) {
        val initialRaw = remember(activeLyricsTrack.id, currentTrackLyrics) {
            currentTrackLyrics?.lines?.let { lines ->
                LyricsSyncCodec.encodeLrc(lines.map { SyncStudioLine(it.text, it.timestampMs) })
            }.orEmpty()
        }
        LyricsSyncStudioSheet(
            trackTitle = activeLyricsTrack.title,
            initialRawLyrics = initialRaw,
            currentPositionMs = playbackState.positionMs,
            isPlaying = playbackState.isPlaying,
            onTogglePlayPause = viewModel::togglePlayPause,
            onSeekTo = viewModel::seekTo,
            onSaveLyrics = { rawLrc, isSynced ->
                viewModel.saveEditedLyrics(activeLyricsTrack.id, rawLrc, isSynced)
            },
            onExportLrc = { rawLrc ->
                onLaunchLrcExport(activeLyricsTrack.title, rawLrc)
            },
            onDismiss = onDismissLyricsStudio
        )
    }
}
