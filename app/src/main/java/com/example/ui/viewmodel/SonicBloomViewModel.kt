package com.example.ui.viewmodel

import android.app.PendingIntent
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.DailyListeningStatEntity
import com.example.data.local.PlayerPreferences
import com.example.data.local.PreferencesRepository
import com.example.data.local.SonicBloomDatabase
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistSummary
import com.example.data.model.ArtworkStageMode
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.BrowseTab
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.DeviceEqProfile
import com.example.data.model.DuplicateGroup
import com.example.data.model.DynamicTrackColors
import com.example.data.model.EqualizerState
import com.example.data.model.ErrorCause
import com.example.data.model.ErrorLogEntry
import com.example.data.model.ErrorLogExportFormat
import com.example.data.model.ErrorLogFilter
import com.example.data.model.ErrorSeverity
import com.example.data.model.ErrorStatus
import com.example.data.model.GlobalSearchResults
import com.example.data.model.HomeSectionConfig
import com.example.data.model.PlaylistInfo
import com.example.data.model.SmartPlaylistRuleSet
import com.example.data.model.SmartPlaylistType
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.TrackBookmark
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackLyrics
import com.example.data.model.TrackSortOption
import com.example.data.model.WaveformData
import com.example.data.model.defaultHomeLayout
import com.example.data.repository.ErrorLogRepository
import com.example.data.repository.LibraryScanResult
import com.example.data.repository.MusicLibraryRepository
import com.example.diagnostics.AppErrorLogger
import com.example.playback.AudioEffectManager
import com.example.playback.PlaybackController
import com.example.playback.PlaybackUiState
import com.example.ui.util.ArtworkColorExtractor
import com.example.ui.util.DuplicateTrackFinder
import com.example.ui.util.FolderTreeBuilder
import com.example.ui.util.WaveformExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SonicBloomViewModel(
    private val appContext: Context,
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val playbackController: PlaybackController,
    private val audioEffectManager: AudioEffectManager,
    private val errorLogRepository: ErrorLogRepository = ErrorLogRepository(
        context = appContext,
        dao = SonicBloomDatabase.getInstance(appContext).sonicBloomDao()
    )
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
    private var waveformPreIndexJob: Job? = null
    private val _selectedTrackIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedTrackIds: StateFlow<Set<String>> = _selectedTrackIds.asStateFlow()

    private val globalSearchQueryFlow = MutableStateFlow("")
    val globalSearchQuery: StateFlow<String> = globalSearchQueryFlow.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val diagnosticsDelegate = ErrorLogDiagnosticsDelegate(
        scope = viewModelScope,
        errorLogRepository = errorLogRepository,
        emitEvent = { event -> _events.emit(event) }
    )

    val errorLogFilter: StateFlow<ErrorLogFilter> = diagnosticsDelegate.errorLogFilter
    val errorLogs: StateFlow<List<ErrorLogEntry>> = diagnosticsDelegate.errorLogs
    val filteredErrorLogs: StateFlow<List<ErrorLogEntry>> = diagnosticsDelegate.filteredErrorLogs
    val unresolvedErrorCount: StateFlow<Int> = diagnosticsDelegate.unresolvedErrorCount

    val playbackState: StateFlow<PlaybackUiState> = playbackController.uiState
    val liveAudioMeter: StateFlow<AudioMeterSnapshot> = playbackController.liveAudioMeter
    val equalizerState: StateFlow<EqualizerState> = audioEffectManager.state
    val builtInEqualizerPresets: List<String> = audioEffectManager.builtInPresetNames

    val dynamicColors: StateFlow<DynamicTrackColors> = combine(
        playbackState.map { it.currentTrack?.albumArtUri }.distinctUntilChanged(),
        themeModeFlow,
        isSystemDarkFlow
    ) { artUri, mode, systemDark ->
        val isDark = when (mode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }
        artUri to isDark
    }.flatMapLatest { (artUri, isDark) ->
        flow {
            emit(ArtworkColorExtractor.extractDynamicColors(appContext, artUri, isDark))
        }
    }
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DynamicTrackColors()
        )

    val currentWaveform: StateFlow<WaveformData> = combine(
        playbackState.map { it.currentTrack }
            .distinctUntilChanged { a, b -> a?.id == b?.id && a?.sizeBytes == b?.sizeBytes },
        preferencesRepository.preferences.map { it.replayGainAlbumMode }.distinctUntilChanged()
    ) { track, albumMode ->
        track to albumMode
    }.flatMapLatest { (track, albumMode) ->
        if (track == null) {
            flowOf(WaveformData())
        } else {
            flow {
                emit(
                    WaveformData(
                        trackId = track.id,
                        amplitudes = WaveformExtractor.fallbackAmplitudes(track.id),
                        isRealPcm = false
                    )
                )
                isForegroundDecoding = true
                try {
                    val realWaveform = libraryRepository.getOrExtractWaveform(track)
                    val peerGains = if (albumMode && realWaveform.albumReplayGainDb == null && track.album.isNotBlank()) {
                        val albumTrackIds = libraryState.value.allTracks
                            .filter { it.album == track.album && it.artist == track.artist }
                            .map { it.id }
                        libraryRepository.getCachedGainsForAlbumTracks(albumTrackIds)
                    } else {
                        emptyList()
                    }
                    val effectiveGain = WaveformExtractor.resolveAlbumOrTrackGainDb(
                        trackGainDb = realWaveform.replayGainDb,
                        albumGainDb = realWaveform.albumReplayGainDb,
                        rmsSuggestedGainDb = realWaveform.suggestedGainDb,
                        peerAlbumGainsDb = peerGains,
                        albumMode = albumMode
                    )
                    audioEffectManager.updateTrackNormalizationGain(effectiveGain)
                    emit(realWaveform.copy(suggestedGainDb = effectiveGain))
                } finally {
                    isForegroundDecoding = false
                }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = WaveformData()
    )

    val currentTrackLyrics: StateFlow<TrackLyrics?> = playbackState
        .map { it.currentTrack }
        .distinctUntilChanged { a, b -> a?.id == b?.id && a?.contentUri == b?.contentUri }
        .flatMapLatest { track ->
            if (track == null) {
                flowOf(null)
            } else {
                libraryRepository.observeTrackLyrics(track.id).flatMapLatest { stored ->
                    if (stored != null) {
                        flowOf(stored)
                    } else {
                        flow<TrackLyrics?> {
                            emit(libraryRepository.loadEmbeddedLyricsIfAvailable(track))
                        }
                    }
                }
            }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    private val queryOptionsFlow = combine(
        searchQueryFlow.debounce { if (it.isBlank()) 0L else 180L },
        browseSearchQueryFlow.debounce { if (it.isBlank()) 0L else 180L },
        filterOptionFlow,
        sortOptionFlow,
        sortAscendingFlow
    ) { query, browseQuery, filter, sort, asc ->
        QueryOptions(query, browseQuery, filter, sort, asc)
    }

    private val statusOptionsFlow = combine(
        browseTabFlow,
        hasPermissionFlow,
        libraryErrorFlow,
        themeModeFlow,
        libraryRepository.artCacheSizeBytes
    ) { tab, perm, err, theme, cacheSize ->
        StatusOptions(tab, perm, err, theme, cacheSize)
    }

    private val v7LibraryExtrasFlow = combine(
        libraryRepository.customSmartPlaylists,
        libraryRepository.dailyListeningStats,
        hasCompletedInitialScanFlow
    ) { smartPlaylists, dailyStats, initialScanDone ->
        Triple(smartPlaylists, dailyStats, initialScanDone)
    }

    private val equalizerDelegate = EqualizerPreferencesDelegate(
        scope = viewModelScope,
        libraryRepository = libraryRepository,
        preferencesRepository = preferencesRepository,
        playbackController = playbackController,
        audioEffectManager = audioEffectManager,
        isAutoSwitchDeviceEq = { libraryState.value.autoSwitchDeviceEq },
        playbackStateProvider = { playbackState.value },
        emitEvent = { event -> _events.emit(event) },
        tryEmitEvent = { event -> _events.tryEmit(event) }
    )

    private val libraryProjectionCache = LibraryProjectionCache()

    val deviceEqProfiles: StateFlow<Map<AudioOutputRoute, DeviceEqProfile>> = equalizerDelegate.deviceEqProfiles

    val libraryState: StateFlow<LibraryUiState> = combine(
        libraryRepository.allTracks,
        libraryRepository.playlists,
        libraryRepository.isScanning,
        isPreIndexingWaveformsFlow,
        preferencesRepository.preferences,
        queryOptionsFlow,
        statusOptionsFlow,
        v7LibraryExtrasFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val rawTracks = values[0] as List<AudioTrack>
        @Suppress("UNCHECKED_CAST")
        val playlists = values[1] as List<PlaylistInfo>
        val isScanning = values[2] as Boolean
        val isPreIndexing = values[3] as Boolean
        val prefs = values[4] as PlayerPreferences
        val qOpts = values[5] as QueryOptions
        val sOpts = values[6] as StatusOptions
        @Suppress("UNCHECKED_CAST")
        val v7Extras = values[7] as Triple<List<CustomSmartPlaylist>, List<DailyListeningStatEntity>, Boolean>

        computeLibraryUiState(
            rawTracks = rawTracks,
            playlists = playlists,
            isScanning = isScanning,
            isPreIndexingWaveforms = isPreIndexing,
            query = qOpts.searchQuery,
            browseQuery = qOpts.browseSearchQuery,
            filterOption = qOpts.filterOption,
            sortOption = qOpts.sortOption,
            sortAscending = qOpts.sortAscending,
            browseTab = sOpts.browseTab,
            hasPerm = sOpts.hasPermission,
            hasCompletedInitialScan = v7Extras.third,
            libError = sOpts.libraryError,
            themeMode = sOpts.themeMode,
            artCacheSizeBytes = sOpts.artCacheSizeBytes,
            prefs = prefs,
            customSmartPlaylists = v7Extras.first,
            dailyStats = v7Extras.second,
            projectionCache = libraryProjectionCache
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = LibraryUiState()
        )

    val currentTrackBookmarks: StateFlow<List<TrackBookmark>> = playbackState
        .map { it.currentTrack?.id }
        .distinctUntilChanged()
        .flatMapLatest { trackId ->
            if (trackId == null) flowOf(emptyList())
            else libraryRepository.observeBookmarksForTrack(trackId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val globalSearchResults: StateFlow<GlobalSearchResults> = combine(
        globalSearchQueryFlow.debounce { if (it.isBlank()) 0L else 180L },
        libraryState
    ) { query, state ->
        computeGlobalSearchResults(query, state)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = GlobalSearchResults()
        )

    val duplicateGroups: StateFlow<List<DuplicateGroup>> = libraryState
        .map { it.allTracks }
        .distinctUntilChanged()
        .map { DuplicateTrackFinder.findDuplicates(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    init {
        playbackController.connect()
        viewModelScope.launch {
            libraryRepository.customEqPresets.collect { custom ->
                audioEffectManager.updateCustomPresets(custom)
            }
        }
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            themeModeFlow.value = prefs.themeMode
            sortOptionFlow.value = prefs.sortOption
            sortAscendingFlow.value = prefs.sortAscending
            audioEffectManager.setEnabled(prefs.eqEnabled)
            audioEffectManager.setBassBoost(prefs.bassBoostStrength)
            audioEffectManager.setVirtualizerStrength(prefs.virtualizerStrength)
            audioEffectManager.setNormalizationEnabled(prefs.volumeNormalizationEnabled)
            audioEffectManager.applyPreset(prefs.eqPresetName)
            if (prefs.eqPresetName == "Custom" || prefs.dspBandLevelsMb.any { it != 0 }) {
                audioEffectManager.setDspBandLevels(prefs.dspBandLevelsMb, prefs.eqPresetName)
            }
            audioEffectManager.setStereoWidth(prefs.stereoWidth)
            audioEffectManager.setAutoSwitchByOutput(prefs.autoSwitchDeviceEq)
        }
    }

    fun onPermissionUpdated(granted: Boolean, userInitiated: Boolean = false) {
        hasPermissionFlow.value = granted
        if (granted) {
            libraryErrorFlow.value = null
            rescanLibrary(showFeedback = userInitiated)
        } else {
            hasCompletedInitialScanFlow.value = true
            if (userInitiated) {
                libraryErrorFlow.value = "Audio storage permission is needed to scan local MP3s, or use Import MP3s."
                _events.tryEmit(
                    UiEvent.ShowMessage(
                        message = "Audio permission denied. You can still import MP3 files manually.",
                        isError = true
                    )
                )
            }
        }
    }

    fun rescanLibrary(showFeedback: Boolean = true) {
        AppErrorLogger.recordBreadcrumb("Library scan triggered (manual=$showFeedback)")
        viewModelScope.launch {
            try {
                when (val result = libraryRepository.scanDeviceMediaStore()) {
                    is LibraryScanResult.Success -> {
                        libraryErrorFlow.value = null
                        playbackController.restoreSavedSessionIfIdle()
                        scheduleIdleWaveformPreIndex()
                        if (showFeedback) {
                            _events.emit(
                                UiEvent.ShowMessage("Indexed ${result.count} audio tracks on device.")
                            )
                        }
                    }
                    LibraryScanResult.PermissionDenied -> {
                        hasPermissionFlow.value = false
                        libraryErrorFlow.value = "Audio permission required to scan device folders."
                        if (showFeedback) {
                            _events.emit(
                                UiEvent.ShowMessage(
                                    message = "Grant audio permission to scan device music.",
                                    isError = true
                                )
                            )
                        }
                    }
                    is LibraryScanResult.Failure -> {
                        libraryErrorFlow.value = result.message
                        _events.emit(
                            UiEvent.ShowMessage(
                                message = result.message,
                                isError = true
                            )
                        )
                    }
                }
            } finally {
                hasCompletedInitialScanFlow.value = true
            }
        }
    }

    fun dismissLibraryError() {
        libraryErrorFlow.value = null
    }

    fun importAudioFiles(uris: List<Uri>, playImmediately: Boolean = false) {
        if (uris.isEmpty()) return
        AppErrorLogger.recordBreadcrumb("Audio import requested (${uris.size} item(s))")
        viewModelScope.launch {
            val result = libraryRepository.importAudioUris(uris)
            if (result.importedTracks.isNotEmpty()) {
                libraryErrorFlow.value = null
                scheduleIdleWaveformPreIndex()
                if (playImmediately) {
                    playbackController.playTracks(result.importedTracks, 0)
                }
                val suffix = if (result.failedCount > 0) {
                    " (${result.failedCount} unreadable skipped)"
                } else ""
                _events.emit(
                    UiEvent.ShowMessage(
                        message = "Imported ${result.importedTracks.size} audio file(s)$suffix."
                    )
                )
            } else {
                val msg = result.errorMessage ?: "Selected files could not be read as audio."
                libraryErrorFlow.value = msg
                _events.emit(UiEvent.ShowMessage(message = msg, isError = true))
            }
        }
    }

    fun importAudioFolder(treeUri: Uri, playImmediately: Boolean = false) {
        AppErrorLogger.recordBreadcrumb("SAF music folder import requested")
        viewModelScope.launch {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    treeUri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val (rootName, collected) = libraryRepository.collectAudioUrisFromTree(treeUri)
            if (collected.isEmpty()) {
                _events.emit(
                    UiEvent.ShowMessage(
                        message = "No supported audio files found in ${rootName ?: "selected folder"}.",
                        isError = true
                    )
                )
                return@launch
            }
            val uris = collected.map { it.first }
            val folderOverrides = collected.associate { (u, folder) -> u.toString() to folder }
            val result = libraryRepository.importAudioUris(uris, folderOverrides)
            if (result.importedTracks.isNotEmpty()) {
                libraryErrorFlow.value = null
                scheduleIdleWaveformPreIndex()
                if (playImmediately) {
                    playbackController.playTracks(result.importedTracks, 0)
                }
                val folderLabel = rootName ?: "selected folder"
                val suffix = if (result.failedCount > 0) {
                    " (${result.failedCount} skipped)"
                } else ""
                _events.emit(
                    UiEvent.ShowMessage("Imported ${result.importedTracks.size} track(s) from \"$folderLabel\"$suffix.")
                )
            } else {
                val msg = result.errorMessage ?: "Selected folder audio files could not be read."
                libraryErrorFlow.value = msg
                _events.emit(UiEvent.ShowMessage(message = msg, isError = true))
            }
        }
    }

    private fun scheduleIdleWaveformPreIndex() {
        waveformPreIndexJob?.cancel()
        waveformPreIndexJob = viewModelScope.launch {
            val tracks = libraryRepository.allTracks.first()
            libraryRepository.runIdleWaveformPreIndex(
                tracks = tracks,
                shouldPause = { isForegroundDecoding || libraryState.value.isScanning },
                onStatusChanged = { running -> isPreIndexingWaveformsFlow.value = running }
            )
        }
    }

    fun updateSystemDarkTheme(isSystemDark: Boolean) {
        isSystemDarkFlow.value = isSystemDark
    }

    fun setThemeMode(mode: ThemeMode) {
        themeModeFlow.value = mode
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun cycleThemeMode() {
        val next = when (themeModeFlow.value) {
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SYSTEM
        }
        setThemeMode(next)
        val label = when (next) {
            ThemeMode.SYSTEM -> "Theme: System Auto"
            ThemeMode.LIGHT -> "Theme: Light Mode"
            ThemeMode.DARK -> "Theme: Dark Mode"
        }
        _events.tryEmit(UiEvent.ShowMessage(label))
    }

    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch {
            preferencesRepository.setCrossfadeSeconds(seconds)
        }
    }

    fun setVolumeNormalizationEnabled(enabled: Boolean) {
        audioEffectManager.setNormalizationEnabled(enabled)
        viewModelScope.launch {
            preferencesRepository.setVolumeNormalizationEnabled(enabled)
        }
    }

    fun setReplayGainAlbumMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setReplayGainAlbumMode(enabled)
        }
    }

    fun setMinTrackDurationSec(seconds: Int) {
        viewModelScope.launch {
            preferencesRepository.setMinTrackDurationSec(seconds)
        }
    }

    fun toggleExcludedFolder(folderName: String) {
        val current = libraryState.value.excludedFolders
        val next = if (current.contains(folderName)) current - folderName else current + folderName
        viewModelScope.launch {
            preferencesRepository.setExcludedFolders(next)
        }
    }

    fun excludeFoldersBatch(folders: Set<String>) {
        if (folders.isEmpty()) return
        val next = libraryState.value.excludedFolders + folders
        viewModelScope.launch {
            preferencesRepository.setExcludedFolders(next)
            _events.emit(UiEvent.ShowMessage("Excluded ${folders.size} folder(s) from library."))
        }
    }

    fun deleteDuplicateTracks(
        tracks: List<AudioTrack>,
        onLaunchMediaStoreDelete: (PendingIntent) -> Unit
    ) {
        if (tracks.isEmpty()) return
        val importedIds = tracks.filter { it.isImported }.map { it.id }
        val mediaStoreTracks = tracks.filter { !it.isImported }

        viewModelScope.launch {
            var removedImported = 0
            if (importedIds.isNotEmpty()) {
                removedImported = libraryRepository.removeImportedTracks(importedIds)
            }
            if (mediaStoreTracks.isNotEmpty()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val uris = mediaStoreTracks.mapNotNull { runCatching { Uri.parse(it.contentUri) }.getOrNull() }
                    val pendingIntent = libraryRepository.createMediaStoreDeleteRequest(uris)
                    if (pendingIntent != null) {
                        onLaunchMediaStoreDelete(pendingIntent)
                        if (removedImported > 0) {
                            _events.emit(UiEvent.ShowMessage("Removed $removedImported imported copy(ies). Confirm system trash prompt for remaining file(s)."))
                        }
                        return@launch
                    }
                }
                _events.emit(
                    UiEvent.ShowMessage(
                        if (removedImported > 0) {
                            "Removed $removedImported imported copy(ies). Use Hide Folder to exclude MediaStore duplicates on this Android version."
                        } else {
                            "Use Hide Folder to exclude duplicate MediaStore folders on this Android version."
                        }
                    )
                )
            } else if (removedImported > 0) {
                _events.emit(UiEvent.ShowMessage("Removed $removedImported duplicate imported track(s)."))
            }
        }
    }

    fun onMediaStoreDuplicatesDeleted(deletedCount: Int) {
        rescanLibrary(showFeedback = false)
        _events.tryEmit(UiEvent.ShowMessage("Deleted $deletedCount duplicate file(s)."))
    }

    fun clearExcludedFolders() {
        viewModelScope.launch {
            preferencesRepository.setExcludedFolders(emptySet())
        }
    }

    fun clearArtworkCache() {
        viewModelScope.launch {
            libraryRepository.clearArtworkCache()
            _events.emit(UiEvent.ShowMessage("Cleared artwork thumbnail and color cache."))
        }
    }

    fun setUseMaterialYou(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setUseMaterialYou(enabled)
        }
    }

    fun setStudioAccentPreset(preset: StudioAccentPreset) {
        viewModelScope.launch {
            preferencesRepository.setStudioAccentPreset(preset)
        }
    }

    fun setBluetoothAutoPlayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBluetoothAutoPlayEnabled(enabled)
        }
    }

    fun setKeepScreenOnNowPlaying(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setKeepScreenOnNowPlaying(enabled)
        }
    }

    fun setArtworkStageMode(mode: ArtworkStageMode) {
        viewModelScope.launch {
            preferencesRepository.setArtworkStageMode(mode)
        }
    }

    fun setShakeToSkipEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShakeToSkipEnabled(enabled)
        }
    }

    fun updateGlobalSearchQuery(query: String) {
        globalSearchQueryFlow.value = query
    }

    fun commitRecentSearch(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            preferencesRepository.addRecentSearchQuery(query)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            preferencesRepository.clearRecentSearchQueries()
        }
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun updateBrowseSearchQuery(query: String) {
        browseSearchQueryFlow.value = query
    }

    fun updateFilterOption(option: TrackFilterOption) {
        filterOptionFlow.value = option
    }

    fun updateSortOption(option: TrackSortOption) {
        if (sortOptionFlow.value == option) {
            toggleSortDirection()
            return
        }
        sortOptionFlow.value = option
        val defaultAsc = option == TrackSortOption.TITLE || option == TrackSortOption.ARTIST
        sortAscendingFlow.value = defaultAsc
        viewModelScope.launch {
            preferencesRepository.setSortSettings(option, defaultAsc)
        }
    }

    fun toggleSortDirection() {
        val nextAsc = !sortAscendingFlow.value
        sortAscendingFlow.value = nextAsc
        viewModelScope.launch {
            preferencesRepository.setSortSettings(sortOptionFlow.value, nextAsc)
        }
    }

    fun clearTrackFilters() {
        searchQueryFlow.value = ""
        filterOptionFlow.value = TrackFilterOption.ALL
    }

    fun updateBrowseTab(tab: BrowseTab) {
        browseTabFlow.value = tab
    }

    fun playTracks(tracks: List<AudioTrack>, startIndex: Int = 0) {
        if (tracks.isEmpty()) {
            _events.tryEmit(UiEvent.ShowMessage("No playable tracks in this selection.", isError = true))
            return
        }
        val firstMime = tracks.getOrNull(startIndex)?.mimeType ?: "audio"
        AppErrorLogger.recordBreadcrumb("Started playback (${tracks.size} track queue, $firstMime)")
        playbackController.playTracks(tracks, startIndex)
    }

    fun shuffleAll() {
        val tracks = libraryState.value.allTracks
        if (tracks.isEmpty()) {
            _events.tryEmit(UiEvent.ShowMessage("Add or scan audio tracks before shuffling.", isError = true))
            return
        }
        playbackController.playShuffled(tracks)
    }

    fun togglePlayPause() = playbackController.togglePlayPause()
    fun seekTo(ms: Long) = playbackController.seekTo(ms)
    fun seekRelative(deltaMs: Long) = playbackController.seekRelative(deltaMs)
    fun skipNext() = playbackController.skipNext()
    fun skipPrevious() = playbackController.skipPrevious()
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleRepeatMode() = playbackController.cycleRepeatMode()
    fun setPlaybackSpeed(speed: Float) = playbackController.setPlaybackSpeed(speed)
    fun setPlaybackPitch(pitch: Float) = playbackController.setPlaybackPitch(pitch)
    fun setSkipSilenceEnabled(enabled: Boolean) = playbackController.setSkipSilenceEnabled(enabled)
    fun setStereoBalance(balance: Float) = playbackController.setStereoBalance(balance)
    fun setPreampGainDb(gainDb: Float) {
        playbackController.setPreampGainDb(gainDb)
        if (libraryState.value.autoSwitchDeviceEq) {
            viewModelScope.launch {
                equalizerDelegate.persistCurrentAsRouteProfile(audioEffectManager.state.value.activeOutputRoute)
            }
        }
    }

    fun setMonoDownmixEnabled(enabled: Boolean) {
        playbackController.setMonoDownmixEnabled(enabled)
        if (libraryState.value.autoSwitchDeviceEq) {
            viewModelScope.launch {
                equalizerDelegate.persistCurrentAsRouteProfile(audioEffectManager.state.value.activeOutputRoute)
            }
        }
    }
    fun setInfiniteRadioEnabled(enabled: Boolean) = playbackController.setInfiniteRadioEnabled(enabled)
    fun setSleepTimerFadeOut(enabled: Boolean) = playbackController.setSleepTimerFadeOut(enabled)
    fun setSleepTimerAutoBookmark(enabled: Boolean) = playbackController.setSleepTimerAutoBookmark(enabled)
    fun clearPlaybackError() = playbackController.clearError()

    fun reportUiMessage(message: String, isError: Boolean = false) {
        _events.tryEmit(UiEvent.ShowMessage(message = message, isError = isError))
    }

    fun onAbLoopClick() {
        val notice = playbackController.onAbLoopClick()
        if (notice != null) {
            _events.tryEmit(UiEvent.ShowMessage(notice, isError = true))
        }
    }

    fun clearAbLoop() = playbackController.clearAbLoop()

    fun playNext(track: AudioTrack) {
        playbackController.playNext(track)
        _events.tryEmit(UiEvent.ShowMessage("Queued \"${track.title}\" to play next."))
    }

    fun addToQueue(track: AudioTrack) {
        playbackController.addToQueue(track)
        _events.tryEmit(UiEvent.ShowMessage("Added \"${track.title}\" to queue."))
    }

    fun jumpToQueueIndex(index: Int) = playbackController.jumpToQueueIndex(index)
    fun moveQueueItem(fromIndex: Int, toIndex: Int) = playbackController.moveQueueItem(fromIndex, toIndex)
    fun removeFromQueue(index: Int) {
        val snapshot = playbackState.value
        val previousQueue = snapshot.queue
        val removedTrack = previousQueue.getOrNull(index)
        val previousIndex = snapshot.currentIndex
        val previousPos = snapshot.positionMs
        val wasPlaying = snapshot.isPlaying
        val previousPinned = snapshot.pinnedTrackIds
        val wasPinned = removedTrack != null && previousPinned.contains(removedTrack.id)

        playbackController.removeFromQueue(index)

        if (removedTrack != null && playbackState.value.queue.size < previousQueue.size) {
            _events.tryEmit(
                UiEvent.ShowMessage(
                    message = "Removed \"${removedTrack.title}\" from queue.",
                    actionLabel = "Undo",
                    onAction = {
                        if (index == previousIndex || playbackState.value.queue.isEmpty()) {
                            playbackController.restoreQueueSnapshot(
                                tracks = previousQueue,
                                index = previousIndex,
                                positionMs = previousPos,
                                shouldPlay = wasPlaying,
                                pinnedTrackIds = previousPinned
                            )
                        } else {
                            playbackController.reinsertQueueTrack(
                                track = removedTrack,
                                targetIndex = index,
                                wasPinned = wasPinned
                            )
                        }
                    }
                )
            )
        }
    }

    fun togglePinQueueTrack(trackId: String) = playbackController.togglePinQueueTrack(trackId)
    fun moveQueueItemToPlayNext(index: Int) {
        playbackController.moveQueueItemToPlayNext(index)
        _events.tryEmit(UiEvent.ShowMessage("Moved track to play next."))
    }
    fun moveQueueItemToEnd(index: Int) {
        playbackController.moveQueueItemToEnd(index)
        _events.tryEmit(UiEvent.ShowMessage("Moved track to end of queue."))
    }
    fun clearUnpinnedQueue() {
        val snapshot = playbackState.value
        val previousQueue = snapshot.queue
        val previousIndex = snapshot.currentIndex
        val previousPos = snapshot.positionMs
        val wasPlaying = snapshot.isPlaying
        val previousPinned = snapshot.pinnedTrackIds

        playbackController.clearUnpinnedQueue()
        val removedCount = (previousQueue.size - playbackState.value.queue.size).coerceAtLeast(0)
        if (removedCount > 0) {
            _events.tryEmit(
                UiEvent.ShowMessage(
                    message = "Cleared $removedCount unpinned track(s) from queue.",
                    actionLabel = "Undo",
                    onAction = {
                        playbackController.restoreQueueSnapshot(
                            tracks = previousQueue,
                            index = previousIndex,
                            positionMs = previousPos,
                            shouldPlay = wasPlaying,
                            pinnedTrackIds = previousPinned
                        )
                    }
                )
            )
        } else {
            _events.tryEmit(UiEvent.ShowMessage("No unpinned tracks to clear."))
        }
    }

    fun clearQueue() {
        val snapshot = playbackState.value
        val previousQueue = snapshot.queue
        val previousIndex = snapshot.currentIndex
        val previousPos = snapshot.positionMs
        val wasPlaying = snapshot.isPlaying
        val previousPinned = snapshot.pinnedTrackIds
        playbackController.clearQueue()
        if (previousQueue.isNotEmpty()) {
            _events.tryEmit(
                UiEvent.ShowMessage(
                    message = "Cleared playback queue (${previousQueue.size} tracks).",
                    actionLabel = "Undo",
                    onAction = {
                        playbackController.restoreQueueSnapshot(
                            tracks = previousQueue,
                            index = previousIndex,
                            positionMs = previousPos,
                            shouldPlay = wasPlaying,
                            pinnedTrackIds = previousPinned
                        )
                    }
                )
            )
        } else {
            _events.tryEmit(UiEvent.ShowMessage("Playback queue cleared."))
        }
    }

    fun saveCurrentQueueAsPlaylist(name: String) {
        val trimmed = name.trim()
        val queue = playbackState.value.queue
        if (trimmed.isEmpty() || queue.isEmpty()) return
        if (isPlaylistNameDuplicate(trimmed)) {
            _events.tryEmit(UiEvent.ShowMessage("A playlist named \"$trimmed\" already exists.", isError = true))
            return
        }
        viewModelScope.launch {
            runCatching {
                val id = libraryRepository.createPlaylist(trimmed)
                libraryRepository.addTracksToPlaylist(id, queue.map { it.id })
            }.onSuccess {
                _events.emit(UiEvent.ShowMessage("Saved queue as \"$trimmed\" (${queue.size} tracks)."))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Could not save queue as playlist.", isError = true))
            }
        }
    }

    fun startSleepTimerMinutes(minutes: Int) {
        playbackController.startSleepTimerMinutes(minutes)
        _events.tryEmit(UiEvent.ShowMessage("Sleep timer set for $minutes min."))
    }

    fun startSleepAfterCurrentTrack() {
        playbackController.startSleepAfterCurrentTrack()
        _events.tryEmit(UiEvent.ShowMessage("Playback will pause after current track."))
    }

    fun cancelSleepTimer() {
        playbackController.cancelSleepTimer()
        _events.tryEmit(UiEvent.ShowMessage("Sleep timer turned off."))
    }

    fun addBookmarkForCurrentTrack(label: String) {
        val state = playbackState.value
        val track = state.currentTrack ?: return
        val posMs = state.positionMs.coerceAtLeast(0L)
        viewModelScope.launch {
            runCatching {
                libraryRepository.addTrackBookmark(track.id, posMs, label)
            }.onSuccess {
                _events.emit(UiEvent.ShowMessage("Saved bookmark at ${com.example.ui.util.formatDurationMs(posMs)}."))
            }.onFailure {
                _events.emit(UiEvent.ShowMessage("Could not save track bookmark.", isError = true))
            }
        }
    }

    fun deleteBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            runCatching { libraryRepository.deleteTrackBookmark(bookmarkId) }
                .onSuccess { _events.emit(UiEvent.ShowMessage("Removed bookmark.")) }
        }
    }

    fun toggleFavorite(track: AudioTrack) {
        viewModelScope.launch {
            runCatching {
                libraryRepository.toggleFavorite(track.id, track.isFavorite)
            }.onSuccess {
                val msg = if (track.isFavorite) "Removed from Liked Songs" else "Added to Liked Songs"
                _events.emit(UiEvent.ShowMessage(msg))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to update favorite.", isError = true))
            }
        }
    }

    fun isPlaylistNameDuplicate(name: String, excludeId: Long? = null): Boolean {
        val normalized = name.trim().lowercase()
        return libraryState.value.playlists.any {
            it.id != excludeId && it.name.trim().lowercase() == normalized
        }
    }

    fun createPlaylist(name: String, initialTrackId: String? = null) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        if (isPlaylistNameDuplicate(trimmed)) {
            _events.tryEmit(UiEvent.ShowMessage("A playlist named \"$trimmed\" already exists.", isError = true))
            return
        }
        viewModelScope.launch {
            runCatching {
                val id = libraryRepository.createPlaylist(trimmed)
                if (initialTrackId != null) {
                    libraryRepository.addTrackToPlaylist(id, initialTrackId)
                }
            }.onSuccess {
                _events.emit(UiEvent.ShowMessage("Created playlist \"$trimmed\"."))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Could not create playlist.", isError = true))
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        if (isPlaylistNameDuplicate(trimmed, excludeId = playlistId)) {
            _events.tryEmit(UiEvent.ShowMessage("A playlist named \"$trimmed\" already exists.", isError = true))
            return
        }
        viewModelScope.launch {
            runCatching { libraryRepository.renamePlaylist(playlistId, trimmed) }
                .onSuccess { _events.emit(UiEvent.ShowMessage("Renamed playlist to \"$trimmed\".")) }
                .onFailure { _events.emit(UiEvent.ShowMessage("Could not rename playlist.", isError = true)) }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        val deletedPlaylist = libraryState.value.playlists.find { it.id == playlistId }
        viewModelScope.launch {
            val trackSnapshot = libraryRepository.getPlaylistTracksSnapshot(playlistId)
            runCatching { libraryRepository.deletePlaylist(playlistId) }
                .onSuccess {
                    if (deletedPlaylist != null) {
                        _events.emit(
                            UiEvent.ShowMessage(
                                message = "Deleted playlist \"${deletedPlaylist.name}\".",
                                actionLabel = "Undo",
                                onAction = {
                                    viewModelScope.launch {
                                        val restoredId = libraryRepository.createPlaylist(deletedPlaylist.name)
                                        if (trackSnapshot.isNotEmpty()) {
                                            libraryRepository.restorePlaylistTracksSnapshot(restoredId, trackSnapshot)
                                        }
                                    }
                                }
                            )
                        )
                    } else {
                        _events.emit(UiEvent.ShowMessage("Playlist deleted."))
                    }
                }
                .onFailure { _events.emit(UiEvent.ShowMessage("Could not delete playlist.", isError = true)) }
        }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch {
            runCatching { libraryRepository.addTrackToPlaylist(playlistId, trackId) }
                .onSuccess { _events.emit(UiEvent.ShowMessage("Added track to playlist.")) }
                .onFailure { _events.emit(UiEvent.ShowMessage("Could not add track.", isError = true)) }
        }
    }

    fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) {
        if (trackIds.isEmpty()) return
        viewModelScope.launch {
            runCatching { libraryRepository.addTracksToPlaylist(playlistId, trackIds) }
                .onSuccess { _events.emit(UiEvent.ShowMessage("Added ${trackIds.size} track(s) to playlist.")) }
                .onFailure { _events.emit(UiEvent.ShowMessage("Could not add selected tracks.", isError = true)) }
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch {
            val snapshot = libraryRepository.getPlaylistTracksSnapshot(playlistId)
            runCatching { libraryRepository.removeTrackFromPlaylist(playlistId, trackId) }
                .onSuccess {
                    _events.emit(
                        UiEvent.ShowMessage(
                            message = "Removed track from playlist.",
                            actionLabel = "Undo",
                            onAction = {
                                viewModelScope.launch {
                                    libraryRepository.restorePlaylistTracksSnapshot(playlistId, snapshot)
                                }
                            }
                        )
                    )
                }
                .onFailure { _events.emit(UiEvent.ShowMessage("Could not remove track.", isError = true)) }
        }
    }

    fun reorderPlaylistTracks(playlistId: Long, fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        val currentTracks = getTracksForPlaylist(playlistId).toMutableList()
        if (fromIndex !in currentTracks.indices || toIndex !in currentTracks.indices) return
        val moved = currentTracks.removeAt(fromIndex)
        currentTracks.add(toIndex, moved)
        viewModelScope.launch {
            runCatching {
                libraryRepository.reorderPlaylistTracks(playlistId, currentTracks.map { it.id })
            }.onFailure {
                _events.emit(UiEvent.ShowMessage("Could not save playlist order.", isError = true))
            }
        }
    }

    fun exportTracksM3u(playlistName: String, tracks: List<AudioTrack>, targetUri: Uri) {
        if (tracks.isEmpty()) {
            _events.tryEmit(UiEvent.ShowMessage("No tracks to export.", isError = true))
            return
        }
        viewModelScope.launch {
            libraryRepository.exportPlaylistToM3u(targetUri, playlistName, tracks)
                .onSuccess { count ->
                    _events.emit(UiEvent.ShowMessage("Exported $count track(s) to M3U."))
                }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "M3uExport",
                        message = err.localizedMessage ?: "Failed to export M3U.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to export M3U.", isError = true))
                }
        }
    }

    fun importPlaylistM3u(sourceUri: Uri, fallbackName: String) {
        viewModelScope.launch {
            libraryRepository.importPlaylistFromM3u(sourceUri, fallbackName)
                .onSuccess { outcome ->
                    if (outcome.matchedCount > 0) {
                        val extra = if (outcome.skippedCount > 0) {
                            " (${outcome.skippedCount} not found in library)"
                        } else ""
                        _events.emit(
                            UiEvent.ShowMessage(
                                "Imported \"${outcome.playlistName}\" with ${outcome.matchedCount} track(s)$extra."
                            )
                        )
                    } else {
                        _events.emit(
                            UiEvent.ShowMessage(
                                "No tracks from this M3U matched your local library.",
                                isError = true
                            )
                        )
                    }
                }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "M3uImport",
                        message = err.localizedMessage ?: "Could not read M3U file.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Could not read M3U file.", isError = true))
                }
        }
    }

    fun saveTrackMetadataOverride(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        genre: String = "",
        year: Int = 0
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            runCatching {
                libraryRepository.saveTrackMetadataOverride(
                    trackId = trackId,
                    title = title,
                    artist = artist.ifBlank { "Unknown Artist" },
                    album = album.ifBlank { "Single / Unknown Album" },
                    genre = genre,
                    year = year
                )
            }.onSuccess {
                _events.emit(UiEvent.ShowMessage("Updated track metadata tags."))
            }.onFailure { err ->
                AppErrorLogger.logNonFatal(
                    component = "MetadataOverride",
                    message = err.localizedMessage ?: "Failed to save tag overrides.",
                    throwable = err,
                    severity = ErrorSeverity.ERROR
                )
                _events.emit(UiEvent.ShowMessage("Failed to save tag overrides.", isError = true))
            }
        }
    }

    fun saveBatchMetadataOverrides(
        pool: List<AudioTrack>,
        artist: String?,
        album: String?,
        genre: String?,
        year: Int?
    ) {
        val targets = resolveSelectedTracks(pool)
        if (targets.isEmpty()) return
        clearTrackSelection()
        viewModelScope.launch {
            runCatching {
                libraryRepository.saveBatchMetadataOverrides(
                    tracks = targets,
                    artist = artist,
                    album = album,
                    genre = genre,
                    year = year
                )
            }.onSuccess {
                _events.emit(UiEvent.ShowMessage("Updated tags for ${targets.size} track(s)."))
            }.onFailure { err ->
                AppErrorLogger.logNonFatal(
                    component = "MetadataOverride",
                    message = err.localizedMessage ?: "Failed to update batch tags.",
                    throwable = err,
                    severity = ErrorSeverity.ERROR
                )
                _events.emit(UiEvent.ShowMessage("Failed to update batch tags.", isError = true))
            }
        }
    }

    fun applyCustomArtworkForTracks(tracks: List<AudioTrack>, sourceUri: Uri) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            libraryRepository.saveCustomArtworkFromPicker(tracks, sourceUri)
                .onSuccess {
                    _events.emit(UiEvent.ShowMessage("Updated custom cover artwork."))
                }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "CustomArtwork",
                        message = err.localizedMessage ?: "Failed to load selected image.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to load selected image.", isError = true))
                }
        }
    }

    fun clearCustomArtwork(trackId: String) {
        viewModelScope.launch {
            runCatching { libraryRepository.clearCustomArtwork(trackId) }
                .onSuccess { _events.emit(UiEvent.ShowMessage("Restored original album artwork.")) }
        }
    }

    fun clearTrackMetadataOverride(trackId: String) {
        viewModelScope.launch {
            runCatching { libraryRepository.clearTrackMetadataOverride(trackId) }
                .onSuccess { _events.emit(UiEvent.ShowMessage("Restored original audio metadata.")) }
        }
    }

    fun exportLibraryBackupJson(targetUri: Uri) {
        viewModelScope.launch {
            libraryRepository.exportLibraryBackupJson(targetUri)
                .onSuccess { items ->
                    _events.emit(UiEvent.ShowMessage("Exported SonicBloom backup ($items records)."))
                }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "BackupExport",
                        message = err.localizedMessage ?: "Failed to export backup.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to export backup.", isError = true))
                }
        }
    }

    fun importLibraryBackupJson(sourceUri: Uri) {
        AppErrorLogger.recordBreadcrumb("JSON backup restore started")
        viewModelScope.launch {
            libraryRepository.importLibraryBackupJson(sourceUri)
                .onSuccess { summary ->
                    _events.emit(
                        UiEvent.ShowMessage(
                            "Restored ${summary.playlistCount} playlist(s), ${summary.favoriteCount} favorite(s), ${summary.bookmarkCount} bookmark(s)."
                        )
                    )
                }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "BackupRestore",
                        message = err.localizedMessage ?: "Could not restore backup file.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Could not restore backup file.", isError = true))
                }
        }
    }

    fun toggleTrackSelection(trackId: String) {
        val current = _selectedTrackIds.value
        _selectedTrackIds.value = if (current.contains(trackId)) {
            current - trackId
        } else {
            current + trackId
        }
    }

    fun selectAllTracks(tracks: List<AudioTrack>) {
        _selectedTrackIds.value = tracks.map { it.id }.toSet()
    }

    fun clearTrackSelection() {
        _selectedTrackIds.value = emptySet()
    }

    private fun resolveSelectedTracks(pool: List<AudioTrack>): List<AudioTrack> {
        val selected = _selectedTrackIds.value
        return pool.filter { selected.contains(it.id) }
    }

    fun batchPlayNext(pool: List<AudioTrack>) {
        val chosen = resolveSelectedTracks(pool)
        if (chosen.isEmpty()) return
        playbackController.playNextBatch(chosen)
        clearTrackSelection()
        _events.tryEmit(UiEvent.ShowMessage("Queued ${chosen.size} track(s) to play next."))
    }

    fun batchAddToQueue(pool: List<AudioTrack>) {
        val chosen = resolveSelectedTracks(pool)
        if (chosen.isEmpty()) return
        playbackController.addTracksToQueue(chosen)
        clearTrackSelection()
        _events.tryEmit(UiEvent.ShowMessage("Added ${chosen.size} track(s) to queue."))
    }

    fun batchAddToPlaylist(playlistId: Long) {
        val ids = _selectedTrackIds.value.toList()
        if (ids.isEmpty()) return
        clearTrackSelection()
        addTracksToPlaylist(playlistId, ids)
    }

    fun batchCreateAndAddToPlaylist(name: String) {
        val trimmed = name.trim()
        val ids = _selectedTrackIds.value.toList()
        if (trimmed.isEmpty() || ids.isEmpty()) return
        if (isPlaylistNameDuplicate(trimmed)) {
            _events.tryEmit(UiEvent.ShowMessage("A playlist named \"$trimmed\" already exists.", isError = true))
            return
        }
        clearTrackSelection()
        viewModelScope.launch {
            runCatching {
                val id = libraryRepository.createPlaylist(trimmed)
                libraryRepository.addTracksToPlaylist(id, ids)
            }.onSuccess {
                _events.emit(UiEvent.ShowMessage("Created \"$trimmed\" with ${ids.size} track(s)."))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Could not create playlist.", isError = true))
            }
        }
    }

    fun batchRemoveFromPlaylist(playlistId: Long) {
        val ids = _selectedTrackIds.value.toList()
        if (ids.isEmpty()) return
        clearTrackSelection()
        viewModelScope.launch {
            val snapshot = libraryRepository.getPlaylistTracksSnapshot(playlistId)
            runCatching {
                ids.forEach { libraryRepository.removeTrackFromPlaylist(playlistId, it) }
            }.onSuccess {
                _events.emit(
                    UiEvent.ShowMessage(
                        message = "Removed ${ids.size} track(s) from playlist.",
                        actionLabel = "Undo",
                        onAction = {
                            viewModelScope.launch {
                                libraryRepository.restorePlaylistTracksSnapshot(playlistId, snapshot)
                            }
                        }
                    )
                )
            }.onFailure {
                _events.emit(UiEvent.ShowMessage("Could not remove selected tracks.", isError = true))
            }
        }
    }

    fun importLyricsForCurrentTrack(uri: Uri) {
        val track = playbackState.value.currentTrack ?: return
        viewModelScope.launch {
            libraryRepository.importLyricsFile(track.id, uri)
                .onSuccess {
                    _events.emit(UiEvent.ShowMessage("Attached lyrics to \"${track.title}\"."))
                }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "LyricsImport",
                        message = err.localizedMessage ?: "Unable to read lyrics file.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Unable to read lyrics file.", isError = true))
                }
        }
    }

    fun clearLyricsForCurrentTrack() {
        val track = playbackState.value.currentTrack ?: return
        viewModelScope.launch {
            libraryRepository.clearTrackLyrics(track.id)
            _events.emit(UiEvent.ShowMessage("Cleared custom lyrics."))
        }
    }

    fun nudgeLyricsOffset(deltaMs: Int) {
        val track = playbackState.value.currentTrack ?: return
        val lyrics = currentTrackLyrics.value ?: return
        val nextOffset = (lyrics.offsetMs + deltaMs).coerceIn(-30_000, 30_000)
        viewModelScope.launch {
            libraryRepository.saveLyricsOffset(track, lyrics, nextOffset)
        }
    }

    fun resetLyricsOffset() {
        val track = playbackState.value.currentTrack ?: return
        val lyrics = currentTrackLyrics.value ?: return
        if (lyrics.offsetMs == 0) return
        viewModelScope.launch {
            libraryRepository.saveLyricsOffset(track, lyrics, 0)
        }
    }

    fun setEqEnabled(enabled: Boolean) = equalizerDelegate.setEqEnabled(enabled)
    fun applyEqPreset(preset: String) = equalizerDelegate.applyEqPreset(preset)
    fun setEqBandLevel(bandIndex: Int, levelMb: Int) = equalizerDelegate.setEqBandLevel(bandIndex, levelMb)
    fun setBassBoost(strength: Int) = equalizerDelegate.setBassBoost(strength)
    fun setVirtualizerStrength(strength: Int) = equalizerDelegate.setVirtualizerStrength(strength)
    fun saveCustomEqPreset(name: String) = equalizerDelegate.saveCustomEqPreset(name, builtInEqualizerPresets)
    fun deleteCustomEqPreset(name: String) = equalizerDelegate.deleteCustomEqPreset(name)
    fun setDspBandLevel(bandIndex: Int, levelMb: Int) = equalizerDelegate.setDspBandLevel(bandIndex, levelMb)
    fun resetDspBands() = equalizerDelegate.resetDspBands()
    fun setStereoWidth(width: Float) = equalizerDelegate.setStereoWidth(width)
    fun setAutoSwitchDeviceEq(enabled: Boolean) = equalizerDelegate.setAutoSwitchDeviceEq(enabled)
    fun selectOutputProfileRoute(route: AudioOutputRoute) = equalizerDelegate.selectOutputProfileRoute(route)
    fun saveCurrentProfileForRoute(route: AudioOutputRoute) = equalizerDelegate.saveCurrentProfileForRoute(route)

    fun setZeroGapAlbumMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setZeroGapAlbumMode(enabled)
        }
    }

    fun setSoftResumeFadeIn(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSoftResumeFadeIn(enabled)
        }
    }

    fun setReduceMotionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setReduceMotionEnabled(enabled)
        }
    }

    fun updateHomeLayout(layout: List<HomeSectionConfig>) {
        viewModelScope.launch {
            preferencesRepository.setHomeLayoutConfig(layout)
        }
    }

    fun resetHomeLayout() {
        updateHomeLayout(defaultHomeLayout())
    }

    fun restartTrackFromBeginning() = playbackController.restartTrackFromBeginning()
    fun dismissResumePrompt() = playbackController.dismissResumePrompt()
    fun jumpToHistoryTrack(track: AudioTrack) = playbackController.jumpToHistoryTrack(track)
    fun clearQueueHistory() = playbackController.clearQueueHistory()

    fun setTrackRating(trackId: String, rating: Int) {
        viewModelScope.launch {
            runCatching { libraryRepository.setTrackRating(trackId, rating) }
                .onSuccess {
                    val label = if (rating <= 0) "Cleared track rating" else "Rated $rating star(s)"
                    _events.emit(UiEvent.ShowMessage(label))
                }
        }
    }

    fun setTrackMoodTags(trackId: String, tags: List<String>) {
        viewModelScope.launch {
            runCatching { libraryRepository.setTrackMoodTags(trackId, tags) }
                .onSuccess { _events.emit(UiEvent.ShowMessage("Updated mood tags.")) }
        }
    }

    fun saveCustomSmartPlaylist(id: Long = 0L, name: String, ruleSet: SmartPlaylistRuleSet) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            runCatching { libraryRepository.saveCustomSmartPlaylist(id, cleanName, ruleSet) }
                .onSuccess { _events.emit(UiEvent.ShowMessage("Saved smart mix \"$cleanName\".")) }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "SmartMix",
                        message = err.localizedMessage ?: "Could not save smart mix.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    _events.emit(UiEvent.ShowMessage("Could not save smart mix.", isError = true))
                }
        }
    }

    fun deleteCustomSmartPlaylist(id: Long) {
        viewModelScope.launch {
            runCatching { libraryRepository.deleteCustomSmartPlaylist(id) }
                .onSuccess { _events.emit(UiEvent.ShowMessage("Deleted smart mix.")) }
        }
    }

    fun saveEditedLyrics(trackId: String, rawLrcText: String, isSynced: Boolean) {
        viewModelScope.launch {
            runCatching { libraryRepository.saveEditedLyrics(trackId, rawLrcText, isSynced) }
                .onSuccess { _events.emit(UiEvent.ShowMessage("Saved lyrics to track.")) }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "LyricsStudio",
                        message = err.localizedMessage ?: "Could not save lyrics.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    _events.emit(UiEvent.ShowMessage("Could not save lyrics.", isError = true))
                }
        }
    }

    fun exportLyricsToUri(rawLrcText: String, targetUri: Uri) {
        viewModelScope.launch {
            libraryRepository.exportLyricsToUri(rawLrcText, targetUri)
                .onSuccess { _events.emit(UiEvent.ShowMessage("Exported .lrc lyrics file.")) }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "LyricsExport",
                        message = err.localizedMessage ?: "Failed to export .lrc file.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to export .lrc file.", isError = true))
                }
        }
    }

    fun recordBreadcrumb(action: String) {
        AppErrorLogger.recordBreadcrumb(action)
    }

    fun updateErrorLogSearchQuery(query: String) = diagnosticsDelegate.updateSearchQuery(query)
    fun setErrorLogSeverityFilter(severity: ErrorSeverity?) = diagnosticsDelegate.toggleSeverityFilter(severity)
    fun setErrorLogStatusFilter(status: ErrorStatus?) = diagnosticsDelegate.toggleStatusFilter(status)
    fun setErrorLogCauseFilter(cause: ErrorCause?) = diagnosticsDelegate.toggleCauseFilter(cause)
    fun clearErrorLogFilters() = diagnosticsDelegate.clearFilters()
    fun updateErrorLogStatus(id: Long, status: ErrorStatus) = diagnosticsDelegate.updateStatus(id, status)
    fun deleteErrorLog(id: Long) = diagnosticsDelegate.deleteEntry(id)
    fun clearResolvedErrorLogs() = diagnosticsDelegate.clearResolved()
    fun clearAllErrorLogs() = diagnosticsDelegate.clearAll()
    fun formatErrorLogsForClipboard(entries: List<ErrorLogEntry>): String =
        diagnosticsDelegate.formatForClipboard(entries)
    fun exportErrorLogsToUri(
        entries: List<ErrorLogEntry>,
        format: ErrorLogExportFormat,
        targetUri: Uri
    ) = diagnosticsDelegate.exportToUri(entries, format, targetUri)
    fun prepareShareErrorLogUri(
        entries: List<ErrorLogEntry>,
        format: ErrorLogExportFormat,
        onReady: (Uri, ErrorLogExportFormat) -> Unit
    ) = diagnosticsDelegate.prepareShareUri(entries, format, onReady)

    fun getTracksForAlbum(albumKey: String): List<AudioTrack> {
        return libraryState.value.allTracks
            .filter { "${it.album}||${it.artist}" == albumKey }
            .sortedWith(
                compareBy<AudioTrack>(
                    { it.discNumber },
                    { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE },
                    { it.title.lowercase() }
                )
            )
    }

    fun getTracksForArtist(artistName: String): List<AudioTrack> {
        return libraryState.value.allTracks.filter { it.artist == artistName }
    }

    fun getTracksForFolder(folderName: String): List<AudioTrack> {
        return libraryState.value.allTracks.filter { it.folderName == folderName }
    }

    fun getTracksForFolderPath(relativePath: String, fallbackFolderName: String = ""): List<AudioTrack> {
        val norm = FolderTreeBuilder.normalizePath(relativePath)
        if (norm.isNotEmpty()) {
            val node = FolderTreeBuilder.findNode(libraryState.value.folderTreeRoot, norm)
            val recursive = FolderTreeBuilder.collectTracksRecursive(node)
            if (recursive.isNotEmpty()) return recursive
        }
        return if (fallbackFolderName.isNotBlank()) getTracksForFolder(fallbackFolderName) else emptyList()
    }

    fun getTracksForGenre(genreName: String): List<AudioTrack> {
        return libraryState.value.allTracks.filter {
            it.genre.ifBlank { "Other / Unlabeled" } == genreName
        }
    }

    fun getTracksForPlaylist(playlistId: Long): List<AudioTrack> {
        val state = libraryState.value
        val playlist = state.playlists.find { it.id == playlistId } ?: return emptyList()
        val byId = state.allTracks.associateBy { it.id }
        return playlist.trackIds.mapNotNull { byId[it] }
    }

    fun getTracksForCustomSmartPlaylist(id: Long): List<AudioTrack> {
        val state = libraryState.value
        val smart = state.customSmartPlaylists.find { it.id == id } ?: return emptyList()
        val byId = state.allTracks.associateBy { it.id }
        return smart.trackIds.mapNotNull { byId[it] }
    }

    fun getTracksForSmartPlaylist(type: SmartPlaylistType): List<AudioTrack> {
        val state = libraryState.value
        return when (type) {
            SmartPlaylistType.LIKED -> state.favoriteTracks
            SmartPlaylistType.MOST_PLAYED -> state.mostPlayedTracks
            SmartPlaylistType.RECENTLY_ADDED -> state.recentlyAddedTracks
            SmartPlaylistType.LOSSLESS_VAULT -> state.losslessVaultTracks
            SmartPlaylistType.UNPLAYED_GEMS -> state.unplayedGemsTracks
        }
    }

    companion object {
        fun provideFactory(container: AppContainer): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SonicBloomViewModel(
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
    }
}
