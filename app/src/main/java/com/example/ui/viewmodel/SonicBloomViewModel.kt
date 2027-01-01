package com.example.ui.viewmodel

import android.app.PendingIntent
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.repository.ErrorLogRepository
import com.example.data.repository.MusicLibraryRepository
import com.example.diagnostics.AppErrorLogger
import com.example.playback.*
import com.example.ui.util.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SonicBloomViewModel(
    private val appContext: Context,
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val playbackController: PlaybackController,
    private val audioEffectManager: AudioEffectManager,
    private val errorLogRepository: ErrorLogRepository = ErrorLogRepository(appContext, SonicBloomDatabase.getInstance(appContext).sonicBloomDao())
) : ViewModel() {

    private val searchQueryFlow = MutableStateFlow("")
    private val browseSearchQueryFlow = MutableStateFlow("")
    private val filterOptionFlow = MutableStateFlow(TrackFilterOption.ALL)
    private val sortOptionFlow = MutableStateFlow(TrackSortOption.TITLE)
    private val sortAscendingFlow = MutableStateFlow(true)
    private val browseTabFlow = MutableStateFlow(BrowseTab.ALBUMS)
    private val hasPermissionFlow = MutableStateFlow(false)
    private val hasCompletedInitialScanFlow = MutableStateFlow(false)
    private val libraryErrorFlow = MutableStateFlow<String?>(null)
    private val themeModeFlow = MutableStateFlow(ThemeMode.SYSTEM)
    private val isSystemDarkFlow = MutableStateFlow(false)
    private val isPreIndexingWaveformsFlow = MutableStateFlow(false)
    @Volatile
    private var isForegroundDecoding: Boolean = false
    private val _selectedTrackIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedTrackIds: StateFlow<Set<String>> = _selectedTrackIds.asStateFlow()
    private val globalSearchQueryFlow = MutableStateFlow("")
    val globalSearchQuery: StateFlow<String> = globalSearchQueryFlow.asStateFlow()
    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val diagnosticsDelegate = ErrorLogDiagnosticsDelegate(viewModelScope, errorLogRepository) { _events.emit(it) }
    private val libraryPrefsDelegate = LibraryPreferencesDelegate(
        viewModelScope, preferencesRepository, audioEffectManager, searchQueryFlow, browseSearchQueryFlow,
        filterOptionFlow, sortOptionFlow, sortAscendingFlow, browseTabFlow, themeModeFlow, isSystemDarkFlow
    ) { msg -> _events.tryEmit(UiEvent.ShowMessage(msg)) }

    val errorLogFilter: StateFlow<ErrorLogFilter> = diagnosticsDelegate.errorLogFilter
    val errorLogs: StateFlow<List<ErrorLogEntry>> = diagnosticsDelegate.errorLogs
    val filteredErrorLogs: StateFlow<List<ErrorLogEntry>> = diagnosticsDelegate.filteredErrorLogs
    val unresolvedErrorCount: StateFlow<Int> = diagnosticsDelegate.unresolvedErrorCount
    val playbackState: StateFlow<PlaybackUiState> = playbackController.uiState
    val miniPlayerState: StateFlow<MiniPlayerState> = playbackController.miniPlayerState
    val playbackHeaderState: StateFlow<PlaybackHeaderState> = playbackController.headerState
    val liveAudioMeter: StateFlow<AudioMeterSnapshot> = playbackController.liveAudioMeter
    val equalizerState: StateFlow<EqualizerState> = audioEffectManager.state
    val builtInEqualizerPresets: List<String> = audioEffectManager.builtInPresetNames
    val trackAnnotations: StateFlow<Map<String, TrackAnnotation>> = libraryRepository.trackAnnotations
    val crossfadePreview: StateFlow<CrossfadePreviewState> = SonicBloomPlaybackService.crossfadePreviewFlow
        .map { state ->
            if (state.isActive && state.incomingTrackId != null && state.incomingAmplitudes.isEmpty()) {
                state.copy(incomingAmplitudes = WaveformExtractor.fallbackAmplitudes(state.incomingTrackId))
            } else state
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CrossfadePreviewState())
    val queueSnapshots: StateFlow<List<QueueSnapshotSummary>> = libraryRepository.queueSnapshots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val dynamicColors: StateFlow<DynamicTrackColors> = buildDynamicColorsFlow(appContext, viewModelScope, playbackHeaderState, themeModeFlow, isSystemDarkFlow)
    val currentWaveform: StateFlow<WaveformData> = combine(
        playbackHeaderState.map { it.currentTrack }.distinctUntilChanged { a, b -> a?.id == b?.id && a?.sizeBytes == b?.sizeBytes },
        preferencesRepository.preferences.map { it.replayGainAlbumMode }.distinctUntilChanged()
    ) { track, albumMode -> track to albumMode }.flatMapLatest { (track, albumMode) ->
        if (track == null) flowOf(WaveformData()) else flow {
            emit(WaveformData(trackId = track.id, amplitudes = WaveformExtractor.fallbackAmplitudes(track.id), isRealPcm = false))
            isForegroundDecoding = true
            try { emit(extractTrackWaveformWithReplayGain(track, albumMode, libraryState.value.allTracks, libraryRepository, audioEffectManager)) }
            finally { isForegroundDecoding = false }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), WaveformData())
    val currentTrackLyrics: StateFlow<TrackLyrics?> = buildTrackLyricsFlow(viewModelScope, playbackHeaderState, libraryRepository)

    private val queryOptionsFlow = combine(
        searchQueryFlow.debounce { if (it.isBlank()) 0L else 180L },
        browseSearchQueryFlow.debounce { if (it.isBlank()) 0L else 180L },
        filterOptionFlow, sortOptionFlow, sortAscendingFlow
    ) { q, bq, f, s, asc -> QueryOptions(q, bq, f, s, asc) }
    private val statusOptionsFlow = combine(browseTabFlow, hasPermissionFlow, libraryErrorFlow, themeModeFlow, libraryRepository.artCacheSizeBytes) { tab, perm, err, theme, cache -> StatusOptions(tab, perm, err, theme, cache) }
    private val v7LibraryExtrasFlow = combine(libraryRepository.customSmartPlaylists, libraryRepository.dailyListeningStats, hasCompletedInitialScanFlow) { smart, stats, scanDone -> Triple(smart, stats, scanDone) }
    private val equalizerDelegate = EqualizerPreferencesDelegate(
        appContext, viewModelScope, libraryRepository, preferencesRepository, playbackController, audioEffectManager,
        { libraryState.value.autoSwitchDeviceEq }, { playbackState.value }, { _events.emit(it) }, { _events.tryEmit(it) }, { libraryState.value.btAutoSwitchToastEnabled }
    )
    private val libraryProjectionCache = LibraryProjectionCache()
    val deviceEqProfiles: StateFlow<Map<AudioOutputRoute, DeviceEqProfile>> = equalizerDelegate.deviceEqProfiles
    val libraryState: StateFlow<LibraryUiState> = buildLibraryUiStateFlow(viewModelScope, libraryRepository, isPreIndexingWaveformsFlow, preferencesRepository, queryOptionsFlow, statusOptionsFlow, v7LibraryExtrasFlow, libraryProjectionCache)
    private val libraryCatalogDelegate = LibraryCatalogDelegate(appContext, viewModelScope, libraryRepository, preferencesRepository, playbackController, { libraryState.value }, _selectedTrackIds, hasPermissionFlow, hasCompletedInitialScanFlow, libraryErrorFlow, isPreIndexingWaveformsFlow, { isForegroundDecoding }, { playbackHeaderState.value.currentTrack }, { currentTrackLyrics.value }, { _events.emit(it) }, { _events.tryEmit(it) })
    val replayGainScanState: StateFlow<ReplayGainScanState> = libraryCatalogDelegate.replayGainScanState
    val sidecarBatchState: StateFlow<SidecarBatchExportState> = libraryCatalogDelegate.sidecarBatchState
    private val phase23Delegate = Phase23StudioDelegate(
        viewModelScope, libraryRepository, preferencesRepository, audioEffectManager,
        { libraryState.value }, { _events.emit(it) }, { _events.tryEmit(it) },
        { uri -> libraryCatalogDelegate.importLibraryBackupJson(uri) }
    )
    val eqCompareBypassActive: StateFlow<Boolean> = phase23Delegate.eqCompareBypassActive
    val abLoudnessMatchDb: StateFlow<Float> = phase23Delegate.abLoudnessMatchDb
    val selectedAlbumMoodTag: StateFlow<String?> = phase23Delegate.selectedAlbumMoodTag
    val backupPreviewState: StateFlow<BackupPreviewState> = phase23Delegate.backupPreviewState
    private val phase24Delegate = Phase24StudioDelegate(
        viewModelScope, preferencesRepository, audioEffectManager, playbackController,
        { libraryState.value }, { _events.emit(it) }, { _events.tryEmit(it) }
    )
    private val phase25Delegate = Phase25CustomizationDelegate(
        viewModelScope, preferencesRepository, { libraryState.value }
    ) { msg -> _events.tryEmit(UiEvent.ShowMessage(msg)) }
    private val phase26Delegate = Phase26CustomizationDelegate(
        preferencesRepository, viewModelScope
    ) { msg -> _events.tryEmit(UiEvent.ShowMessage(msg)) }
    private val playbackCommandsDelegate = PlaybackCommandsDelegate(
        viewModelScope, libraryRepository, playbackController, { playbackState.value },
        { libraryState.value.allTracks }, { libraryCatalogDelegate.isPlaylistNameDuplicate(it) },
        _selectedTrackIds, { _events.emit(it) }, { _events.tryEmit(it) },
        { trackId, posMs, note -> preferencesRepository.setBookmarkNote(trackId, posMs, note) }
    )
    private val phase15Delegate = Phase15FeaturesDelegate(appContext, viewModelScope, libraryRepository, preferencesRepository, playbackController, audioEffectManager) { _events.tryEmit(UiEvent.ShowMessage(it)) }
    private val phase16Delegate = Phase16FeaturesDelegate(appContext, viewModelScope, libraryRepository, preferencesRepository, playbackController, audioEffectManager, { libraryState.value }) { _events.tryEmit(UiEvent.ShowMessage(it)) }
    private val phase17Delegate = Phase17FeaturesDelegate(appContext, viewModelScope, libraryRepository, preferencesRepository, playbackController, audioEffectManager, { libraryState.value }, { playbackState.value.preampGainDb }) { _events.tryEmit(UiEvent.ShowMessage(it)) }
    private val audioMemoryDelegate = AudioMemoryAndGenreEqDelegate(
        viewModelScope, preferencesRepository, playbackController, { libraryState.value },
        { playbackHeaderState.value.currentTrack }, { playbackState.value.playbackSpeed },
        { playbackState.value.playbackPitch }, { playbackState.value.preampGainDb },
        { equalizerDelegate.applyEqPreset(it) }, { _events.emit(it) }
    )
    val activePlaylistContextId: StateFlow<Long?> = audioMemoryDelegate.activePlaylistContextId
    val currentTrackBookmarks: StateFlow<List<TrackBookmark>> = playbackHeaderState.map { it.currentTrack?.id }.distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else libraryRepository.observeBookmarksForTrack(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val globalSearchResults: StateFlow<GlobalSearchResults> = combine(globalSearchQueryFlow.debounce { if (it.isBlank()) 0L else 180L }, libraryState) { query, state -> computeGlobalSearchResults(query, state) }
        .flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GlobalSearchResults())
    val duplicateGroups: StateFlow<List<DuplicateGroup>> = libraryState.map { it.allTracks }.distinctUntilChanged().map { DuplicateTrackFinder.findDuplicates(it) }
        .flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    private val themePresetDelegate: ThemePresetDelegate by lazy { ThemePresetDelegate(appContext, preferencesRepository, libraryState, _events, viewModelScope) }

    init { bindSonicBloomObservers(viewModelScope, libraryRepository, preferencesRepository, playbackController, audioEffectManager, playbackHeaderState, playbackState, equalizerState, themeModeFlow, sortOptionFlow, sortAscendingFlow, { libraryState.value }, audioMemoryDelegate, phase16Delegate, _events) }

    fun onPermissionUpdated(granted: Boolean, userInitiated: Boolean = false) = libraryCatalogDelegate.onPermissionUpdated(granted, userInitiated)
    fun rescanLibrary(showFeedback: Boolean = true) = libraryCatalogDelegate.rescanLibrary(showFeedback)
    fun dismissLibraryError() { libraryErrorFlow.value = null }
    fun importAudioFiles(uris: List<Uri>, playImmediately: Boolean = false) = libraryCatalogDelegate.importAudioFiles(uris, playImmediately)
    fun importAudioFolder(treeUri: Uri, playImmediately: Boolean = false) = libraryCatalogDelegate.importAudioFolder(treeUri, playImmediately)
    fun updateSystemDarkTheme(isSystemDark: Boolean) = libraryPrefsDelegate.updateSystemDarkTheme(isSystemDark)
    fun setThemeMode(mode: ThemeMode) = libraryPrefsDelegate.setThemeMode(mode)
    fun cycleThemeMode() = libraryPrefsDelegate.cycleThemeMode()
    fun setCrossfadeSeconds(seconds: Int) = libraryPrefsDelegate.setCrossfadeSeconds(seconds)
    fun setVolumeNormalizationEnabled(enabled: Boolean) = libraryPrefsDelegate.setVolumeNormalizationEnabled(enabled)
    fun setReplayGainAlbumMode(enabled: Boolean) = libraryPrefsDelegate.setReplayGainAlbumMode(enabled)
    fun setAutoSyncSidecarLrc(enabled: Boolean) = libraryPrefsDelegate.setAutoSyncSidecarLrc(enabled)
    fun setAmbientGlowIntensity(intensity: Float) = libraryPrefsDelegate.setAmbientGlowIntensity(intensity)
    fun setBtAutoSwitchToastEnabled(enabled: Boolean) = libraryPrefsDelegate.setBtAutoSwitchToastEnabled(enabled)
    fun setAudioSetupTourCompleted(completed: Boolean) = libraryPrefsDelegate.setAudioSetupTourCompleted(completed)
    fun setMinTrackDurationSec(seconds: Int) = libraryPrefsDelegate.setMinTrackDurationSec(seconds)
    fun clearExcludedFolders() = libraryPrefsDelegate.clearExcludedFolders()
    fun setUseMaterialYou(enabled: Boolean) = libraryPrefsDelegate.setUseMaterialYou(enabled)
    fun setStudioAccentPreset(preset: StudioAccentPreset) = libraryPrefsDelegate.setStudioAccentPreset(preset)
    fun setBluetoothAutoPlayEnabled(enabled: Boolean) = libraryPrefsDelegate.setBluetoothAutoPlayEnabled(enabled)
    fun setKeepScreenOnNowPlaying(enabled: Boolean) = libraryPrefsDelegate.setKeepScreenOnNowPlaying(enabled)
    fun setArtworkStageMode(mode: ArtworkStageMode) = libraryPrefsDelegate.setArtworkStageMode(mode)
    fun setShakeToSkipEnabled(enabled: Boolean) = libraryPrefsDelegate.setShakeToSkipEnabled(enabled)
    fun commitRecentSearch(query: String) = libraryPrefsDelegate.commitRecentSearch(query)
    fun clearRecentSearches() = libraryPrefsDelegate.clearRecentSearches()
    fun updateSearchQuery(query: String) = libraryPrefsDelegate.updateSearchQuery(query)
    fun updateBrowseSearchQuery(query: String) = libraryPrefsDelegate.updateBrowseSearchQuery(query)
    fun updateFilterOption(option: TrackFilterOption) = libraryPrefsDelegate.updateFilterOption(option)
    fun updateSortOption(option: TrackSortOption) = libraryPrefsDelegate.updateSortOption(option)
    fun toggleSortDirection() = libraryPrefsDelegate.toggleSortDirection()
    fun clearTrackFilters() = libraryPrefsDelegate.clearTrackFilters()
    fun updateBrowseTab(tab: BrowseTab) = libraryPrefsDelegate.updateBrowseTab(tab)
    fun setZeroGapAlbumMode(enabled: Boolean) = libraryPrefsDelegate.setZeroGapAlbumMode(enabled)
    fun setSoftResumeFadeIn(enabled: Boolean) = libraryPrefsDelegate.setSoftResumeFadeIn(enabled)
    fun setReduceMotionEnabled(enabled: Boolean) = libraryPrefsDelegate.setReduceMotionEnabled(enabled)
    fun updateHomeLayout(layout: List<HomeSectionConfig>) = libraryPrefsDelegate.updateHomeLayout(layout)
    fun resetHomeLayout() = libraryPrefsDelegate.resetHomeLayout()
    fun updateGlobalSearchQuery(query: String) { globalSearchQueryFlow.value = query }

    fun setAmoledBlackEnabled(enabled: Boolean) = themePresetDelegate.setAmoledBlackEnabled(enabled)
    fun setHighContrastEnabled(enabled: Boolean) = themePresetDelegate.setHighContrastEnabled(enabled)
    fun setAppFontPreset(preset: AppFontPreset) = themePresetDelegate.setAppFontPreset(preset)
    fun setUiTextScale(scale: Float) = themePresetDelegate.setUiTextScale(scale)
    fun setLyricsFontScale(scale: Float) = themePresetDelegate.setLyricsFontScale(scale)
    fun setLyricsAlignment(alignment: LyricsAlignment) = themePresetDelegate.setLyricsAlignment(alignment)
    fun setLyricsLineSpacingScale(scale: Float) = themePresetDelegate.setLyricsLineSpacingScale(scale)
    fun setLyricsFadeInactiveLines(enabled: Boolean) = themePresetDelegate.setLyricsFadeInactiveLines(enabled)
    fun setSeekBarStyle(style: SeekBarStyle) = themePresetDelegate.setSeekBarStyle(style)
    fun setVisualizerStyle(style: VisualizerStyle) = themePresetDelegate.setVisualizerStyle(style)
    fun setMiniPlayerStyle(style: MiniPlayerStyle) = themePresetDelegate.setMiniPlayerStyle(style)
    fun setMiniPlayerShowProgress(enabled: Boolean) = themePresetDelegate.setMiniPlayerShowProgress(enabled)
    fun setMiniPlayerShowFavorite(enabled: Boolean) = themePresetDelegate.setMiniPlayerShowFavorite(enabled)
    fun setHomeCardDensity(density: HomeCardDensity) = themePresetDelegate.setHomeCardDensity(density)
    fun setBottomNavLabelMode(mode: BottomNavLabelMode) = themePresetDelegate.setBottomNavLabelMode(mode)
    fun setBottomNavTabsConfig(tabs: List<BottomNavTabConfig>) = themePresetDelegate.setBottomNavTabsConfig(tabs)
    fun setSeekBackSeconds(seconds: Int) = themePresetDelegate.setSeekBackSeconds(seconds)
    fun setSeekForwardSeconds(seconds: Int) = themePresetDelegate.setSeekForwardSeconds(seconds)
    fun setMiniPlayerSwipeAction(action: MiniPlayerSwipeAction) = themePresetDelegate.setMiniPlayerSwipeAction(action)
    fun setNowPlayingArtworkSwipeEnabled(enabled: Boolean) = themePresetDelegate.setNowPlayingArtworkSwipeEnabled(enabled)
    fun setNowPlayingDoubleTapSeekEnabled(enabled: Boolean) = themePresetDelegate.setNowPlayingDoubleTapSeekEnabled(enabled)
    fun applyThemePreset(bundle: ThemePresetBundle) = themePresetDelegate.applyThemePreset(bundle)
    fun saveCurrentThemePreset(name: String) = themePresetDelegate.saveCurrentThemePreset(name)
    fun deleteCustomThemePreset(name: String) = themePresetDelegate.deleteCustomThemePreset(name)
    fun resetCustomizationsToDefaults() = themePresetDelegate.resetCustomizationsToDefaults()
    fun exportThemePresetJson(targetUri: Uri, name: String = "SonicBloom Theme") = themePresetDelegate.exportThemePresetJson(targetUri, name)
    fun importThemePresetJson(sourceUri: Uri) = themePresetDelegate.importThemePresetJson(sourceUri)
    fun setCustomAccentColors(primaryHex: String?, secondaryHex: String?) = themePresetDelegate.setCustomAccentColors(primaryHex, secondaryHex)
    fun setNightSchedule(config: NightScheduleConfig) = themePresetDelegate.setNightSchedule(config)
    fun setCollectionThemeOverride(collectionKey: String, presetName: String?) = themePresetDelegate.setCollectionThemeOverride(collectionKey, presetName)
    fun shareThemePresetJson(bundle: ThemePresetBundle) = themePresetDelegate.shareThemePresetJson(bundle)

    fun startReplayGainScan(tracks: List<AudioTrack>, embedTags: Boolean) = libraryCatalogDelegate.startReplayGainScan(tracks, embedTags)
    fun scanSingleTrackReplayGain(track: AudioTrack, embedTag: Boolean = true) = libraryCatalogDelegate.scanSingleTrackReplayGain(track, embedTag)
    fun cancelReplayGainScan() = libraryCatalogDelegate.cancelReplayGainScan()
    fun previewBatchSidecarExport() = libraryCatalogDelegate.previewBatchSidecarExport()
    fun startBatchSidecarExport() = libraryCatalogDelegate.startBatchSidecarExport()
    fun cancelBatchSidecarExport() = libraryCatalogDelegate.cancelBatchSidecarExport()
    fun dismissBatchSidecarReport() = libraryCatalogDelegate.dismissBatchSidecarReport()
    fun toggleExcludedFolder(folderName: String) = libraryCatalogDelegate.toggleExcludedFolder(folderName)
    fun excludeFoldersBatch(folders: Set<String>) = libraryCatalogDelegate.excludeFoldersBatch(folders)
    fun deleteDuplicateTracks(tracks: List<AudioTrack>, onLaunchMediaStoreDelete: (PendingIntent) -> Unit) = libraryCatalogDelegate.deleteDuplicateTracks(tracks, onLaunchMediaStoreDelete)
    fun onMediaStoreDuplicatesDeleted(deletedCount: Int) { rescanLibrary(showFeedback = false); _events.tryEmit(UiEvent.ShowMessage("Deleted $deletedCount duplicate file(s).")) }
    fun clearArtworkCache() { viewModelScope.launch { libraryRepository.clearArtworkCache(); _events.emit(UiEvent.ShowMessage("Cleared artwork thumbnail and color cache.")) } }
    fun handleVoiceSearchQuery(query: String, onMatched: () -> Unit = {}) = resolveVoiceSearchAndPlay(query, libraryState.value.allTracks, playbackController, ::shuffleAll, onMatched) { msg, err -> _events.tryEmit(UiEvent.ShowMessage(msg, isError = err)) }

    fun playTracks(tracks: List<AudioTrack>, startIndex: Int = 0) { audioMemoryDelegate.setActivePlaylistContext(null); playbackCommandsDelegate.playTracks(tracks, startIndex) }
    fun playTracksFromPlaylist(playlistId: Long, tracks: List<AudioTrack>, startIndex: Int = 0) { audioMemoryDelegate.setActivePlaylistContext(playlistId); phase17Delegate.applyPlaylistOverrideOnPlay(playlistId); playbackCommandsDelegate.playTracks(tracks, startIndex) }
    fun shuffleAll() { audioMemoryDelegate.setActivePlaylistContext(null); playbackCommandsDelegate.shuffleAll() }
    fun togglePlayPause() = playbackController.togglePlayPause()
    fun seekTo(ms: Long) = playbackController.seekTo(ms)
    fun seekRelative(deltaMs: Long) = playbackController.seekRelative(deltaMs)
    fun skipNext() = playbackController.skipNext()
    fun skipPrevious() = playbackController.skipPrevious()
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleRepeatMode() = playbackController.cycleRepeatMode()
    fun setPlaybackSpeed(speed: Float) { playbackController.setPlaybackSpeed(speed); audioMemoryDelegate.recordSpeedChange(speed) }
    fun setPlaybackPitch(pitch: Float) { playbackController.setPlaybackPitch(pitch); audioMemoryDelegate.recordPitchChange(pitch) }
    fun setSkipSilenceEnabled(enabled: Boolean) = playbackController.setSkipSilenceEnabled(enabled)
    fun setStereoBalance(balance: Float) = playbackController.setStereoBalance(balance)
    fun setPreampGainDb(gainDb: Float) {
        playbackController.setPreampGainDb(gainDb); audioMemoryDelegate.recordPreampChange(gainDb)
        if (libraryState.value.autoSwitchDeviceEq) viewModelScope.launch { equalizerDelegate.persistCurrentAsRouteProfile(audioEffectManager.state.value.activeOutputRoute) }
    }
    fun setMonoDownmixEnabled(enabled: Boolean) {
        playbackController.setMonoDownmixEnabled(enabled)
        if (libraryState.value.autoSwitchDeviceEq) viewModelScope.launch { equalizerDelegate.persistCurrentAsRouteProfile(audioEffectManager.state.value.activeOutputRoute) }
    }
    fun setCollectionThemeOverridesEnabled(enabled: Boolean) = audioMemoryDelegate.setCollectionThemeOverridesEnabled(enabled)
    fun setPerTrackAudioMemoryEnabled(enabled: Boolean) = audioMemoryDelegate.setPerTrackAudioMemoryEnabled(enabled)
    fun clearMemoryForCurrentTrack() = audioMemoryDelegate.clearMemoryForCurrentTrack()
    fun setAutoSwitchGenreEqEnabled(enabled: Boolean) = audioMemoryDelegate.setAutoSwitchGenreEqEnabled(enabled)
    fun setGenreEqBinding(genre: String, presetName: String?) = audioMemoryDelegate.setGenreEqBinding(genre, presetName)
    fun setInfiniteRadioEnabled(enabled: Boolean) = playbackController.setInfiniteRadioEnabled(enabled)
    fun setSleepTimerFadeOut(enabled: Boolean) = playbackController.setSleepTimerFadeOut(enabled)
    fun setSleepTimerAutoBookmark(enabled: Boolean) = playbackController.setSleepTimerAutoBookmark(enabled)
    fun clearPlaybackError() = playbackController.clearError()
    fun reportUiMessage(message: String, isError: Boolean = false) { _events.tryEmit(UiEvent.ShowMessage(message = message, isError = isError)) }
    fun onAbLoopClick() = playbackCommandsDelegate.onAbLoopClick()
    fun clearAbLoop() = playbackController.clearAbLoop()
    fun nudgeAbLoopStart(deltaMs: Long) = phase16Delegate.nudgeAbLoopStart(deltaMs)
    fun nudgeAbLoopEnd(deltaMs: Long) = phase16Delegate.nudgeAbLoopEnd(deltaMs)
    fun playNext(track: AudioTrack) = playbackCommandsDelegate.playNext(track)
    fun addToQueue(track: AudioTrack) = playbackCommandsDelegate.addToQueue(track)
    fun jumpToQueueIndex(index: Int) = playbackController.jumpToQueueIndex(index)
    fun moveQueueItem(fromIndex: Int, toIndex: Int) = playbackController.moveQueueItem(fromIndex, toIndex)
    fun removeFromQueue(index: Int) = playbackCommandsDelegate.removeFromQueue(index)
    fun togglePinQueueTrack(trackId: String) = playbackController.togglePinQueueTrack(trackId)
    fun moveQueueItemToPlayNext(index: Int) = playbackCommandsDelegate.moveQueueItemToPlayNext(index)
    fun moveQueueItemToEnd(index: Int) = playbackCommandsDelegate.moveQueueItemToEnd(index)
    fun clearUnpinnedQueue() = playbackCommandsDelegate.clearUnpinnedQueue()
    fun clearQueue() = playbackCommandsDelegate.clearQueue()
    fun saveCurrentQueueAsPlaylist(name: String) = playbackCommandsDelegate.saveCurrentQueueAsPlaylist(name)
    fun saveQueueWorkspace(name: String) = playbackCommandsDelegate.saveQueueWorkspace(name)
    fun restoreQueueWorkspace(snapshotId: Long) = playbackCommandsDelegate.restoreQueueWorkspace(snapshotId)
    fun deleteQueueWorkspace(snapshotId: Long) = playbackCommandsDelegate.deleteQueueWorkspace(snapshotId)
    fun startSleepTimerMinutes(minutes: Int) = playbackCommandsDelegate.startSleepTimerMinutes(minutes)
    fun startSleepAfterCurrentTrack() = playbackCommandsDelegate.startSleepAfterCurrentTrack()
    fun cancelSleepTimer() = playbackCommandsDelegate.cancelSleepTimer()
    fun addBookmarkForCurrentTrack(label: String) = playbackCommandsDelegate.addBookmarkForCurrentTrack(label)
    fun deleteBookmark(bookmarkId: Long) = playbackCommandsDelegate.deleteBookmark(bookmarkId)
    fun importCueChaptersForCurrentTrack(uri: Uri) = playbackCommandsDelegate.importCueChaptersForCurrentTrack(appContext, uri)
    fun restartTrackFromBeginning() = playbackController.restartTrackFromBeginning()
    fun dismissResumePrompt() = playbackController.dismissResumePrompt()
    fun jumpToHistoryTrack(track: AudioTrack) = playbackController.jumpToHistoryTrack(track)
    fun clearQueueHistory() = playbackController.clearQueueHistory()

    fun setCrossfeedEnabled(enabled: Boolean) { val s = libraryState.value.crossfeedStrength; phase15Delegate.setCrossfeedEnabled(enabled, s); phase16Delegate.saveErgonomicsForActiveRoute(enabled, s, libraryState.value.nightCompressorEnabled); phase23Delegate.syncDerivedSpatialPreset(crossfeedEnabled = enabled, crossfeedStrength = s) }
    fun setCrossfeedStrength(strength: Float) { phase15Delegate.setCrossfeedStrength(strength); phase16Delegate.saveErgonomicsForActiveRoute(true, strength, libraryState.value.nightCompressorEnabled); phase23Delegate.syncDerivedSpatialPreset(crossfeedEnabled = true, crossfeedStrength = strength) }
    fun setNightCompressorEnabled(enabled: Boolean) { phase15Delegate.setNightCompressorEnabled(enabled); phase16Delegate.saveErgonomicsForActiveRoute(libraryState.value.crossfeedEnabled, libraryState.value.crossfeedStrength, enabled) }
    fun setAlbumTrim(albumKey: String, config: AlbumTrimConfig) = phase16Delegate.setAlbumTrim(albumKey, config)
    fun applyFilenameTagSuggestions(suggestions: List<FilenameTagSuggestion>) = phase16Delegate.applyFilenameTagSuggestions(suggestions)
    fun applyCasingGroups(groups: List<TagCasingGroup>) = phase16Delegate.applyCasingGroups(groups)
    fun deduplicatePlaylist(playlistId: Long, tracks: List<AudioTrack>) = phase16Delegate.deduplicatePlaylist(playlistId, tracks)
    fun smartSortPlaylist(playlistId: Long, tracks: List<AudioTrack>, mode: PlaylistSmartSortMode) = phase16Delegate.smartSortPlaylist(playlistId, tracks, mode)
    fun shareLyricQuoteCard(quoteText: String, trackTitle: String, artistName: String, accentColorInt: Int) = phase16Delegate.shareLyricQuoteCard(quoteText, trackTitle, artistName, accentColorInt)
    fun saveActiveAbLoop(label: String) { val state = playbackState.value; val track = state.currentTrack ?: return; phase15Delegate.saveActiveAbLoop(track.id, label, state.loopStartMs ?: return, state.loopEndMs ?: return) }
    fun applySavedAbLoop(loop: SavedAbLoop) = phase15Delegate.applySavedAbLoop(loop)
    fun deleteSavedAbLoop(trackId: String, loopId: String) = phase15Delegate.deleteSavedAbLoop(trackId, loopId)
    fun saveBookmarkNote(trackId: String, positionMs: Long, note: String?) = phase15Delegate.saveBookmarkNote(trackId, positionMs, note)
    fun exportCueSheetForCurrentTrack() { val track = playbackHeaderState.value.currentTrack ?: return; phase15Delegate.exportCueSheetForTrack(track.title, currentTrackBookmarks.value, libraryState.value.bookmarkNotes) }
    fun applyMatchedCoverGroups(groups: List<MissingCoverGroup>) = phase15Delegate.applyMatchedCoverGroups(groups)
    fun shareListeningRecapCard() { val state = libraryState.value; phase15Delegate.shareListeningRecapCard(state.insights, state.allTracks, trackAnnotations.value) }
    fun setPlaylistOverride(playlistId: Long, override: PlaylistPlaybackOverride) = phase17Delegate.setPlaylistOverride(playlistId, override)
    fun setTrackLinerNote(trackId: String, note: String) = phase17Delegate.setTrackLinerNote(trackId, note)
    fun applyTitleCleanups(suggestions: List<TitleCleanupSuggestion>) = phase17Delegate.applyTitleCleanups(suggestions)
    fun createSmartMixFromTemplate(template: SmartMixTemplate) = phase17Delegate.createSmartMixFromTemplate(template)
    fun exportAllPlaylistsZip() = phase17Delegate.exportAllPlaylistsZip(libraryState.value.playlists, ::getTracksForPlaylist)
    fun shareCurrentEqPresetJson() = phase17Delegate.shareCurrentEqPresetJson()
    fun importEqPresetJson(uri: Uri) = phase17Delegate.importEqPresetJson(uri)
    fun autoTrimPreampForClipping() = phase17Delegate.autoTrimPreampForClipping()
    fun togglePinnedPlaylist(playlistId: Long) = phase17Delegate.togglePinnedPlaylist(playlistId)

    fun toggleFavorite(track: AudioTrack) = libraryCatalogDelegate.toggleFavorite(track)
    fun isPlaylistNameDuplicate(name: String, excludeId: Long? = null): Boolean = libraryCatalogDelegate.isPlaylistNameDuplicate(name, excludeId)
    fun createPlaylist(name: String, initialTrackId: String? = null) = libraryCatalogDelegate.createPlaylist(name, initialTrackId)
    fun renamePlaylist(playlistId: Long, newName: String) = libraryCatalogDelegate.renamePlaylist(playlistId, newName)
    fun deletePlaylist(playlistId: Long) = libraryCatalogDelegate.deletePlaylist(playlistId)
    fun clonePlaylist(playlistId: Long, onOpenPlaylist: ((Long) -> Unit)? = null) = libraryCatalogDelegate.clonePlaylist(playlistId, onOpenPlaylist)
    fun addTrackToPlaylist(playlistId: Long, trackId: String) = libraryCatalogDelegate.addTrackToPlaylist(playlistId, trackId)
    fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) = libraryCatalogDelegate.addTracksToPlaylist(playlistId, trackIds)
    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) = libraryCatalogDelegate.removeTrackFromPlaylist(playlistId, trackId)
    fun reorderPlaylistTracks(playlistId: Long, fromIndex: Int, toIndex: Int) = libraryCatalogDelegate.reorderPlaylistTracks(playlistId, fromIndex, toIndex)
    fun exportTracksM3u(playlistName: String, tracks: List<AudioTrack>, targetUri: Uri) = libraryCatalogDelegate.exportTracksM3u(playlistName, tracks, targetUri)
    fun importPlaylistM3u(sourceUri: Uri, fallbackName: String) = libraryCatalogDelegate.importPlaylistM3u(sourceUri, fallbackName)
    fun saveTrackMetadataOverride(trackId: String, title: String, artist: String, album: String, genre: String = "", year: Int = 0) = libraryCatalogDelegate.saveTrackMetadataOverride(trackId, title, artist, album, genre, year)
    fun saveBatchMetadataOverrides(pool: List<AudioTrack>, artist: String?, album: String?, genre: String?, year: Int?) = libraryCatalogDelegate.saveBatchMetadataOverrides(pool, artist, album, genre, year)
    fun applyCustomArtworkForTracks(tracks: List<AudioTrack>, sourceUri: Uri) = libraryCatalogDelegate.applyCustomArtworkForTracks(tracks, sourceUri)
    fun clearCustomArtwork(trackId: String) = libraryCatalogDelegate.clearCustomArtwork(trackId)
    fun clearTrackMetadataOverride(trackId: String) = libraryCatalogDelegate.clearTrackMetadataOverride(trackId)
    fun writeTrackTagsToAudioFile(track: AudioTrack, title: String, artist: String, album: String, genre: String, year: Int, embedCustomArt: Boolean = false, onLaunchWriteRequest: (PendingIntent, PendingMediaStoreWriteAction) -> Unit) = libraryCatalogDelegate.writeTrackTagsToAudioFile(track, title, artist, album, genre, year, embedCustomArt, onLaunchWriteRequest)
    fun writeBatchTagsToAudioFiles(pool: List<AudioTrack>, artist: String?, album: String?, genre: String?, year: Int?, onLaunchWriteRequest: (PendingIntent, PendingMediaStoreWriteAction) -> Unit) = libraryCatalogDelegate.writeBatchTagsToAudioFiles(pool, artist, album, genre, year, onLaunchWriteRequest)
    fun embedLyricsInAudioFile(track: AudioTrack, rawLrc: String, isSynced: Boolean, onLaunchWriteRequest: (PendingIntent, PendingMediaStoreWriteAction) -> Unit) = libraryCatalogDelegate.embedLyricsInAudioFile(track, rawLrc, isSynced, onLaunchWriteRequest)
    fun saveSidecarLrcForTrack(track: AudioTrack, rawLrc: String, isSynced: Boolean, onNeedsFolderPicker: () -> Unit) = libraryCatalogDelegate.saveSidecarLrcForTrack(track, rawLrc, isSynced, onNeedsFolderPicker)
    fun saveSidecarLrcIntoFolder(treeUri: Uri, track: AudioTrack, rawLrc: String) = libraryCatalogDelegate.saveSidecarLrcIntoFolder(treeUri, track, rawLrc)
    fun executePendingMediaStoreWrite(action: PendingMediaStoreWriteAction) = libraryCatalogDelegate.executePendingMediaStoreWrite(action)
    fun exportLibraryBackupJson(targetUri: Uri) = libraryCatalogDelegate.exportLibraryBackupJson(targetUri)
    fun inspectLibraryBackupJson(sourceUri: Uri) = phase23Delegate.inspectLibraryBackupJson(sourceUri)
    fun confirmPendingBackupRestore() = phase23Delegate.confirmPendingBackupRestore()
    fun dismissBackupPreview() = phase23Delegate.dismissBackupPreview()
    fun importLibraryBackupJson(sourceUri: Uri) = libraryCatalogDelegate.importLibraryBackupJson(sourceUri)

    fun toggleTrackSelection(trackId: String) { val current = _selectedTrackIds.value; _selectedTrackIds.value = if (current.contains(trackId)) current - trackId else current + trackId }
    fun selectAllTracks(tracks: List<AudioTrack>) { _selectedTrackIds.value = tracks.map { it.id }.toSet() }
    fun clearTrackSelection() { _selectedTrackIds.value = emptySet() }
    fun batchPlayNext(pool: List<AudioTrack>) = playbackCommandsDelegate.batchPlayNext(pool)
    fun batchAddToQueue(pool: List<AudioTrack>) = playbackCommandsDelegate.batchAddToQueue(pool)
    fun batchAddToPlaylist(playlistId: Long) = libraryCatalogDelegate.batchAddToPlaylist(playlistId)
    fun batchCreateAndAddToPlaylist(name: String) = libraryCatalogDelegate.batchCreateAndAddToPlaylist(name)
    fun batchRemoveFromPlaylist(playlistId: Long) = libraryCatalogDelegate.batchRemoveFromPlaylist(playlistId)
    fun importLyricsForCurrentTrack(uri: Uri) = libraryCatalogDelegate.importLyricsForCurrentTrack(uri)
    fun clearLyricsForCurrentTrack() = libraryCatalogDelegate.clearLyricsForCurrentTrack()
    fun nudgeLyricsOffset(deltaMs: Int) = libraryCatalogDelegate.nudgeLyricsOffset(deltaMs)
    fun resetLyricsOffset() = libraryCatalogDelegate.resetLyricsOffset()

    fun setEqEnabled(enabled: Boolean) = equalizerDelegate.setEqEnabled(enabled)
    fun applyEqPreset(preset: String) = equalizerDelegate.applyEqPreset(preset)
    fun setEqBandLevel(bandIndex: Int, levelMb: Int) = equalizerDelegate.setEqBandLevel(bandIndex, levelMb)
    fun setBassBoost(strength: Int) = equalizerDelegate.setBassBoost(strength)
    fun setVirtualizerStrength(strength: Int) = equalizerDelegate.setVirtualizerStrength(strength)
    fun saveCustomEqPreset(name: String) = equalizerDelegate.saveCustomEqPreset(name, builtInEqualizerPresets)
    fun deleteCustomEqPreset(name: String) = equalizerDelegate.deleteCustomEqPreset(name)
    fun setDspBandLevel(bandIndex: Int, levelMb: Int) = equalizerDelegate.setDspBandLevel(bandIndex, levelMb)
    fun resetDspBands() = equalizerDelegate.resetDspBands()
    fun setStereoWidth(width: Float) { equalizerDelegate.setStereoWidth(width); phase23Delegate.syncDerivedSpatialPreset(stereoWidth = width) }
    fun setAutoSwitchDeviceEq(enabled: Boolean) = equalizerDelegate.setAutoSwitchDeviceEq(enabled)
    fun selectOutputProfileRoute(route: AudioOutputRoute) = equalizerDelegate.selectOutputProfileRoute(route)
    fun saveCurrentProfileForRoute(route: AudioOutputRoute) = equalizerDelegate.saveCurrentProfileForRoute(route)
    fun importAutoEqProfile(uri: Uri) = equalizerDelegate.importAutoEqProfile(uri)
    fun selectAutoEqProfile(name: String?) = equalizerDelegate.selectAutoEqProfile(name)
    fun deleteAutoEqProfile(name: String) = equalizerDelegate.deleteAutoEqProfile(name)
    fun bindAutoEqProfileToRoute(route: AudioOutputRoute, profileName: String?) = equalizerDelegate.bindAutoEqProfileToRoute(route, profileName)
    fun bindAutoEqProfileToBluetoothDevice(deviceLabel: String, profileName: String?) = equalizerDelegate.bindAutoEqProfileToBluetoothDevice(deviceLabel, profileName)
    fun removeBluetoothDeviceBinding(deviceKey: String, displayName: String) = equalizerDelegate.removeBluetoothDeviceBinding(deviceKey, displayName)

    fun setTrackRating(trackId: String, rating: Int) = libraryCatalogDelegate.setTrackRating(trackId, rating)
    fun setTrackMoodTags(trackId: String, tags: List<String>) = libraryCatalogDelegate.setTrackMoodTags(trackId, tags)
    fun saveCustomSmartPlaylist(id: Long = 0L, name: String, ruleSet: SmartPlaylistRuleSet) = libraryCatalogDelegate.saveCustomSmartPlaylist(id, name, ruleSet)
    fun deleteCustomSmartPlaylist(id: Long) = libraryCatalogDelegate.deleteCustomSmartPlaylist(id)
    fun saveEditedLyrics(trackId: String, rawLrcText: String, isSynced: Boolean) = libraryCatalogDelegate.saveEditedLyrics(trackId, rawLrcText, isSynced)
    fun exportLyricsToUri(rawLrcText: String, targetUri: Uri) = libraryCatalogDelegate.exportLyricsToUri(rawLrcText, targetUri)
    fun recordBreadcrumb(action: String) { AppErrorLogger.recordBreadcrumb(action) }
    fun updateErrorLogSearchQuery(query: String) = diagnosticsDelegate.updateSearchQuery(query)
    fun setErrorLogSeverityFilter(severity: ErrorSeverity?) = diagnosticsDelegate.toggleSeverityFilter(severity)
    fun setErrorLogStatusFilter(status: ErrorStatus?) = diagnosticsDelegate.toggleStatusFilter(status)
    fun setErrorLogCauseFilter(cause: ErrorCause?) = diagnosticsDelegate.toggleCauseFilter(cause)
    fun clearErrorLogFilters() = diagnosticsDelegate.clearFilters()
    fun updateErrorLogStatus(id: Long, status: ErrorStatus) = diagnosticsDelegate.updateStatus(id, status)
    fun deleteErrorLog(id: Long) = diagnosticsDelegate.deleteEntry(id)
    fun clearResolvedErrorLogs() = diagnosticsDelegate.clearResolved()
    fun clearAllErrorLogs() = diagnosticsDelegate.clearAll()
    fun formatErrorLogsForClipboard(entries: List<ErrorLogEntry>): String = diagnosticsDelegate.formatForClipboard(entries)
    fun exportErrorLogsToUri(entries: List<ErrorLogEntry>, format: ErrorLogExportFormat, targetUri: Uri) = diagnosticsDelegate.exportToUri(entries, format, targetUri)
    fun prepareShareErrorLogUri(entries: List<ErrorLogEntry>, format: ErrorLogExportFormat, onReady: (Uri, ErrorLogExportFormat) -> Unit) = diagnosticsDelegate.prepareShareUri(entries, format, onReady)

    fun getTracksForAlbum(albumKey: String): List<AudioTrack> = libraryCatalogDelegate.getTracksForAlbum(albumKey)
    fun getTracksForArtist(artistName: String): List<AudioTrack> = libraryCatalogDelegate.getTracksForArtist(artistName)
    fun getTracksForFolder(folderName: String): List<AudioTrack> = libraryCatalogDelegate.getTracksForFolder(folderName)
    fun getTracksForFolderPath(relativePath: String, fallbackFolderName: String = ""): List<AudioTrack> = libraryCatalogDelegate.getTracksForFolderPath(relativePath, fallbackFolderName)
    fun getTracksForGenre(genreName: String): List<AudioTrack> = libraryCatalogDelegate.getTracksForGenre(genreName)
    fun getTracksForPlaylist(playlistId: Long): List<AudioTrack> = libraryCatalogDelegate.getTracksForPlaylist(playlistId)
    fun getTracksForCustomSmartPlaylist(id: Long): List<AudioTrack> = libraryCatalogDelegate.getTracksForCustomSmartPlaylist(id)
    fun getTracksForSmartPlaylist(type: SmartPlaylistType): List<AudioTrack> = libraryCatalogDelegate.getTracksForSmartPlaylist(type)

    fun setCrossfadeCurvePreset(preset: CrossfadeCurvePreset) = phase23Delegate.setCrossfadeCurvePreset(preset)
    fun setFadeOnPauseEnabled(enabled: Boolean) = phase23Delegate.setFadeOnPauseEnabled(enabled)
    fun setTubeWarmthStrength(strength: Float) = phase23Delegate.setTubeWarmthStrength(strength)
    fun setRoomAmbienceStrength(strength: Float) = phase23Delegate.setRoomAmbienceStrength(strength)
    fun setAlbumTags(albumKey: String, tags: List<String>) = phase23Delegate.setAlbumTags(albumKey, tags)
    fun setSilenceAwareTransitionsEnabled(enabled: Boolean) = phase23Delegate.setSilenceAwareTransitionsEnabled(enabled)
    fun setLoudnessMatchedEqAb(enabled: Boolean) = phase23Delegate.setLoudnessMatchedEqAb(enabled)
    fun setSubBassMonoCutoffHz(cutoffHz: Int) = phase23Delegate.setSubBassMonoCutoffHz(cutoffHz)
    fun applySpatialSoundstagePreset(preset: SpatialSoundstagePreset) = phase23Delegate.applySpatialSoundstagePreset(preset)
    fun toggleEqCompareBypass() = phase23Delegate.toggleEqCompareBypass()
    fun clearEqCompareBypass() = phase23Delegate.clearEqCompareBypass()
    fun setSelectedAlbumMoodTag(tag: String?) = phase23Delegate.setSelectedAlbumMoodTag(tag)
    fun clearHistoryTimeline() = phase23Delegate.clearHistoryTimeline()
    fun setTiltEqDb(db: Float) = phase24Delegate.setTiltEqDb(db)
    fun setVolumeCapDb(db: Float) = phase24Delegate.setVolumeCapDb(db)
    fun setStereoSwapChannels(enabled: Boolean) = phase24Delegate.setStereoSwapChannels(enabled)
    fun setPhaseInvertEnabled(enabled: Boolean) = phase24Delegate.setPhaseInvertEnabled(enabled)
    fun saveEqSnapshotSlot(isSlotA: Boolean) = phase24Delegate.saveEqSnapshotSlot(isSlotA)
    fun loadEqSnapshotSlot(isSlotA: Boolean) = phase24Delegate.loadEqSnapshotSlot(isSlotA)
    fun clearEqSnapshotSlot(isSlotA: Boolean) = phase24Delegate.clearEqSnapshotSlot(isSlotA)
    fun setRadioMoodLock(mood: String?) = phase24Delegate.setRadioMoodLock(mood)
    fun toggleRadioSkippedArtist(artist: String) = phase24Delegate.toggleRadioSkippedArtist(artist)
    fun clearRadioSkippedArtists() = phase24Delegate.clearRadioSkippedArtists()
    fun dispatchPhase25Action(action: Phase25Action) = phase25Delegate.dispatch(action)
    fun dispatchPhase26Action(action: Phase26Action) = phase26Delegate.dispatch(action)

    companion object {
        fun provideFactory(container: AppContainer): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = SonicBloomViewModel(
                appContext = container.appContext,
                libraryRepository = container.musicLibraryRepository,
                preferencesRepository = container.preferencesRepository,
                playbackController = container.playbackController,
                audioEffectManager = container.audioEffectManager,
                errorLogRepository = container.errorLogRepository
            ) as T
        }
    }
}
