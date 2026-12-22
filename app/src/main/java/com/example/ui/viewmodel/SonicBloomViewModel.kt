package com.example.ui.viewmodel

import android.app.PendingIntent
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.DailyListeningStatEntity
import com.example.data.local.PlayerPreferences
import com.example.data.local.PreferencesRepository
import com.example.data.local.SonicBloomDatabase
import com.example.data.model.ArtworkStageMode
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.BrowseTab
import com.example.data.model.CrossfadePreviewState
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
import com.example.data.model.QueueSnapshotSummary
import com.example.data.model.ReplayGainScanState
import com.example.data.model.SmartPlaylistRuleSet
import com.example.data.model.SmartPlaylistType
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.TrackAnnotation
import com.example.data.model.TrackBookmark
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackLyrics
import com.example.data.model.TrackSortOption
import com.example.data.model.AppFontPreset
import com.example.data.model.BottomNavLabelMode
import com.example.data.model.BottomNavTabConfig
import com.example.data.model.HomeCardDensity
import com.example.data.model.LyricsAlignment
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.MiniPlayerSwipeAction
import com.example.data.model.SeekBarStyle
import com.example.data.model.ThemePresetBundle
import com.example.data.model.VisualizerStyle
import com.example.data.model.WaveformData
import com.example.data.model.defaultHomeLayout
import com.example.data.repository.ErrorLogRepository
import com.example.data.repository.MusicLibraryRepository
import com.example.diagnostics.AppErrorLogger
import com.example.playback.AudioEffectManager
import com.example.playback.MiniPlayerState
import com.example.playback.PlaybackController
import com.example.playback.PlaybackHeaderState
import com.example.playback.PlaybackUiState
import com.example.playback.SonicBloomPlaybackService
import com.example.ui.util.ArtworkColorExtractor
import com.example.ui.util.DuplicateTrackFinder
import com.example.ui.util.PendingMediaStoreWriteAction
import com.example.ui.util.WaveformExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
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
            } else {
                state
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = CrossfadePreviewState()
        )
    val queueSnapshots: StateFlow<List<QueueSnapshotSummary>> = libraryRepository.queueSnapshots
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val dynamicColors: StateFlow<DynamicTrackColors> = combine(
        playbackHeaderState.map { it.currentTrack?.albumArtUri }.distinctUntilChanged(),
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
        playbackHeaderState.map { it.currentTrack }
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

    val currentTrackLyrics: StateFlow<TrackLyrics?> = playbackHeaderState
        .map { it.currentTrack }
        .distinctUntilChanged { a, b -> a?.id == b?.id && a?.contentUri == b?.contentUri }
        .flatMapLatest { track ->
            if (track == null) {
                flowOf(null)
            } else {
                libraryRepository.observeTrackLyrics(track.id).flatMapLatest { stored ->
                    if (stored != null) {
                        flowOf<TrackLyrics?>(stored)
                    } else {
                        flow {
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
        appContext = appContext,
        scope = viewModelScope,
        libraryRepository = libraryRepository,
        preferencesRepository = preferencesRepository,
        playbackController = playbackController,
        audioEffectManager = audioEffectManager,
        isAutoSwitchDeviceEq = { libraryState.value.autoSwitchDeviceEq },
        isBtAutoSwitchToastEnabled = { libraryState.value.btAutoSwitchToastEnabled },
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

    private val libraryCatalogDelegate = LibraryCatalogDelegate(
        appContext = appContext,
        scope = viewModelScope,
        libraryRepository = libraryRepository,
        preferencesRepository = preferencesRepository,
        playbackController = playbackController,
        libraryStateProvider = { libraryState.value },
        selectedTrackIdsFlow = _selectedTrackIds,
        hasPermissionFlow = hasPermissionFlow,
        hasCompletedInitialScanFlow = hasCompletedInitialScanFlow,
        libraryErrorFlow = libraryErrorFlow,
        isPreIndexingWaveformsFlow = isPreIndexingWaveformsFlow,
        isForegroundDecoding = { isForegroundDecoding },
        currentTrackProvider = { playbackHeaderState.value.currentTrack },
        currentLyricsProvider = { currentTrackLyrics.value },
        emitEvent = { event -> _events.emit(event) },
        tryEmitEvent = { event -> _events.tryEmit(event) }
    )

    val replayGainScanState: StateFlow<ReplayGainScanState> = libraryCatalogDelegate.replayGainScanState

    private val playbackCommandsDelegate = PlaybackCommandsDelegate(
        scope = viewModelScope,
        libraryRepository = libraryRepository,
        playbackController = playbackController,
        playbackStateProvider = { playbackState.value },
        libraryTracksProvider = { libraryState.value.allTracks },
        isPlaylistNameDuplicate = { name -> libraryCatalogDelegate.isPlaylistNameDuplicate(name) },
        selectedTrackIdsFlow = _selectedTrackIds,
        emitEvent = { event -> _events.emit(event) },
        tryEmitEvent = { event -> _events.tryEmit(event) }
    )

    val currentTrackBookmarks: StateFlow<List<TrackBookmark>> = playbackHeaderState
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
        playbackController.onAutoEqAutoSwitched = { deviceLabel, profileName ->
            if (libraryState.value.btAutoSwitchToastEnabled) {
                _events.tryEmit(UiEvent.ShowMessage("AutoEq switched to \"$profileName\" ($deviceLabel)"))
            }
        }
        viewModelScope.launch {
            libraryRepository.customEqPresets.collect { custom ->
                audioEffectManager.updateCustomPresets(custom)
            }
        }
        viewModelScope.launch {
            libraryRepository.autoEqProfiles.collect { profiles ->
                audioEffectManager.updateAutoEqProfiles(profiles)
            }
        }
        viewModelScope.launch {
            libraryRepository.deviceEqProfiles.collect { profiles ->
                val bindings = profiles.mapNotNull { (route, profile) ->
                    val name = profile.autoEqProfileName?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    route to name
                }.toMap()
                audioEffectManager.updateRouteAutoEqBindings(bindings)
            }
        }
        viewModelScope.launch {
            libraryRepository.bluetoothEqBindings.collect { bindings ->
                audioEffectManager.updateBluetoothEqBindings(bindings)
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
            prefs.selectedAutoEqProfileName?.let { profileName ->
                libraryRepository.getAutoEqProfile(profileName)?.let { loaded ->
                    audioEffectManager.applyAutoEqProfile(loaded)
                }
            }
        }
    }

    fun onPermissionUpdated(granted: Boolean, userInitiated: Boolean = false) =
        libraryCatalogDelegate.onPermissionUpdated(granted, userInitiated)

    fun rescanLibrary(showFeedback: Boolean = true) =
        libraryCatalogDelegate.rescanLibrary(showFeedback)

    fun dismissLibraryError() {
        libraryErrorFlow.value = null
    }

    fun importAudioFiles(uris: List<Uri>, playImmediately: Boolean = false) =
        libraryCatalogDelegate.importAudioFiles(uris, playImmediately)

    fun importAudioFolder(treeUri: Uri, playImmediately: Boolean = false) =
        libraryCatalogDelegate.importAudioFolder(treeUri, playImmediately)

    fun updateSystemDarkTheme(isSystemDark: Boolean) {
        isSystemDarkFlow.value = isSystemDark
    }

    fun setThemeMode(mode: ThemeMode) {
        themeModeFlow.value = mode
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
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
        viewModelScope.launch { preferencesRepository.setCrossfadeSeconds(seconds) }
    }

    fun setVolumeNormalizationEnabled(enabled: Boolean) {
        audioEffectManager.setNormalizationEnabled(enabled)
        viewModelScope.launch { preferencesRepository.setVolumeNormalizationEnabled(enabled) }
    }

    fun setReplayGainAlbumMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setReplayGainAlbumMode(enabled) }
    }

    fun setAutoSyncSidecarLrc(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoSyncSidecarLrc(enabled) }
    }

    fun setAmbientGlowIntensity(intensity: Float) {
        viewModelScope.launch { preferencesRepository.setAmbientGlowIntensity(intensity) }
    }

    fun setBtAutoSwitchToastEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBtAutoSwitchToastEnabled(enabled) }
    }

    fun setAudioSetupTourCompleted(completed: Boolean) {
        viewModelScope.launch { preferencesRepository.setAudioSetupTourCompleted(completed) }
    }

    private val themePresetDelegate: ThemePresetDelegate by lazy {
        ThemePresetDelegate(
            context = appContext,
            preferencesRepository = preferencesRepository,
            libraryState = libraryState,
            events = _events,
            scope = viewModelScope
        )
    }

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
    fun exportThemePresetJson(targetUri: Uri, name: String = "SonicBloom Theme") =
        themePresetDelegate.exportThemePresetJson(targetUri, name)
    fun importThemePresetJson(sourceUri: Uri) = themePresetDelegate.importThemePresetJson(sourceUri)

    fun startReplayGainScan(tracks: List<AudioTrack>, embedTags: Boolean) =
        libraryCatalogDelegate.startReplayGainScan(tracks, embedTags)

    fun scanSingleTrackReplayGain(track: AudioTrack, embedTag: Boolean = true) =
        libraryCatalogDelegate.scanSingleTrackReplayGain(track, embedTag)

    fun cancelReplayGainScan() = libraryCatalogDelegate.cancelReplayGainScan()

    fun handleVoiceSearchQuery(query: String, onMatched: () -> Unit = {}) {
        val clean = query.trim()
        val tracks = libraryState.value.allTracks
        if (clean.isEmpty()) {
            if (tracks.isNotEmpty()) {
                shuffleAll()
                onMatched()
            } else {
                _events.tryEmit(UiEvent.ShowMessage("No tracks in library to play.", isError = true))
            }
            return
        }
        val q = clean.lowercase()
        val exactOrContains = tracks.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q) ||
                it.genre.lowercase().contains(q)
        }
        if (exactOrContains.isNotEmpty()) {
            playbackController.playTracks(exactOrContains, 0)
            _events.tryEmit(UiEvent.ShowMessage("Playing \"${exactOrContains.first().title}\" for \"$clean\""))
            onMatched()
        } else {
            _events.tryEmit(UiEvent.ShowMessage("No tracks matched voice search \"$clean\".", isError = true))
        }
    }

    fun setMinTrackDurationSec(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setMinTrackDurationSec(seconds) }
    }

    fun toggleExcludedFolder(folderName: String) =
        libraryCatalogDelegate.toggleExcludedFolder(folderName)

    fun excludeFoldersBatch(folders: Set<String>) =
        libraryCatalogDelegate.excludeFoldersBatch(folders)

    fun deleteDuplicateTracks(
        tracks: List<AudioTrack>,
        onLaunchMediaStoreDelete: (PendingIntent) -> Unit
    ) = libraryCatalogDelegate.deleteDuplicateTracks(tracks, onLaunchMediaStoreDelete)

    fun onMediaStoreDuplicatesDeleted(deletedCount: Int) {
        rescanLibrary(showFeedback = false)
        _events.tryEmit(UiEvent.ShowMessage("Deleted $deletedCount duplicate file(s)."))
    }

    fun clearExcludedFolders() {
        viewModelScope.launch { preferencesRepository.setExcludedFolders(emptySet()) }
    }

    fun clearArtworkCache() {
        viewModelScope.launch {
            libraryRepository.clearArtworkCache()
            _events.emit(UiEvent.ShowMessage("Cleared artwork thumbnail and color cache."))
        }
    }

    fun setUseMaterialYou(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setUseMaterialYou(enabled) }
    }

    fun setStudioAccentPreset(preset: StudioAccentPreset) {
        viewModelScope.launch { preferencesRepository.setStudioAccentPreset(preset) }
    }

    fun setBluetoothAutoPlayEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBluetoothAutoPlayEnabled(enabled) }
    }

    fun setKeepScreenOnNowPlaying(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setKeepScreenOnNowPlaying(enabled) }
    }

    fun setArtworkStageMode(mode: ArtworkStageMode) {
        viewModelScope.launch { preferencesRepository.setArtworkStageMode(mode) }
    }

    fun setShakeToSkipEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShakeToSkipEnabled(enabled) }
    }

    fun updateGlobalSearchQuery(query: String) {
        globalSearchQueryFlow.value = query
    }

    fun commitRecentSearch(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch { preferencesRepository.addRecentSearchQuery(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { preferencesRepository.clearRecentSearchQueries() }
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
        viewModelScope.launch { preferencesRepository.setSortSettings(option, defaultAsc) }
    }

    fun toggleSortDirection() {
        val nextAsc = !sortAscendingFlow.value
        sortAscendingFlow.value = nextAsc
        viewModelScope.launch { preferencesRepository.setSortSettings(sortOptionFlow.value, nextAsc) }
    }

    fun clearTrackFilters() {
        searchQueryFlow.value = ""
        filterOptionFlow.value = TrackFilterOption.ALL
    }

    fun updateBrowseTab(tab: BrowseTab) {
        browseTabFlow.value = tab
    }

    fun playTracks(tracks: List<AudioTrack>, startIndex: Int = 0) =
        playbackCommandsDelegate.playTracks(tracks, startIndex)

    fun shuffleAll() = playbackCommandsDelegate.shuffleAll()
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

    fun onAbLoopClick() = playbackCommandsDelegate.onAbLoopClick()
    fun clearAbLoop() = playbackController.clearAbLoop()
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

    fun toggleFavorite(track: AudioTrack) = libraryCatalogDelegate.toggleFavorite(track)
    fun isPlaylistNameDuplicate(name: String, excludeId: Long? = null): Boolean =
        libraryCatalogDelegate.isPlaylistNameDuplicate(name, excludeId)
    fun createPlaylist(name: String, initialTrackId: String? = null) =
        libraryCatalogDelegate.createPlaylist(name, initialTrackId)
    fun renamePlaylist(playlistId: Long, newName: String) =
        libraryCatalogDelegate.renamePlaylist(playlistId, newName)
    fun deletePlaylist(playlistId: Long) = libraryCatalogDelegate.deletePlaylist(playlistId)
    fun addTrackToPlaylist(playlistId: Long, trackId: String) =
        libraryCatalogDelegate.addTrackToPlaylist(playlistId, trackId)
    fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) =
        libraryCatalogDelegate.addTracksToPlaylist(playlistId, trackIds)
    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) =
        libraryCatalogDelegate.removeTrackFromPlaylist(playlistId, trackId)
    fun reorderPlaylistTracks(playlistId: Long, fromIndex: Int, toIndex: Int) =
        libraryCatalogDelegate.reorderPlaylistTracks(playlistId, fromIndex, toIndex)
    fun exportTracksM3u(playlistName: String, tracks: List<AudioTrack>, targetUri: Uri) =
        libraryCatalogDelegate.exportTracksM3u(playlistName, tracks, targetUri)
    fun importPlaylistM3u(sourceUri: Uri, fallbackName: String) =
        libraryCatalogDelegate.importPlaylistM3u(sourceUri, fallbackName)
    fun saveTrackMetadataOverride(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        genre: String = "",
        year: Int = 0
    ) = libraryCatalogDelegate.saveTrackMetadataOverride(trackId, title, artist, album, genre, year)
    fun saveBatchMetadataOverrides(
        pool: List<AudioTrack>,
        artist: String?,
        album: String?,
        genre: String?,
        year: Int?
    ) = libraryCatalogDelegate.saveBatchMetadataOverrides(pool, artist, album, genre, year)
    fun applyCustomArtworkForTracks(tracks: List<AudioTrack>, sourceUri: Uri) =
        libraryCatalogDelegate.applyCustomArtworkForTracks(tracks, sourceUri)
    fun clearCustomArtwork(trackId: String) = libraryCatalogDelegate.clearCustomArtwork(trackId)
    fun clearTrackMetadataOverride(trackId: String) = libraryCatalogDelegate.clearTrackMetadataOverride(trackId)
    fun writeTrackTagsToAudioFile(
        track: AudioTrack,
        title: String,
        artist: String,
        album: String,
        genre: String,
        year: Int,
        embedCustomArt: Boolean = false,
        onLaunchWriteRequest: (PendingIntent, PendingMediaStoreWriteAction) -> Unit
    ) = libraryCatalogDelegate.writeTrackTagsToAudioFile(
        track = track,
        title = title,
        artist = artist,
        album = album,
        genre = genre,
        year = year,
        embedCustomArt = embedCustomArt,
        onLaunchWriteRequest = onLaunchWriteRequest
    )
    fun writeBatchTagsToAudioFiles(
        pool: List<AudioTrack>,
        artist: String?,
        album: String?,
        genre: String?,
        year: Int?,
        onLaunchWriteRequest: (PendingIntent, PendingMediaStoreWriteAction) -> Unit
    ) = libraryCatalogDelegate.writeBatchTagsToAudioFiles(
        pool = pool,
        artist = artist,
        album = album,
        genre = genre,
        year = year,
        onLaunchWriteRequest = onLaunchWriteRequest
    )
    fun embedLyricsInAudioFile(
        track: AudioTrack,
        rawLrc: String,
        isSynced: Boolean,
        onLaunchWriteRequest: (PendingIntent, PendingMediaStoreWriteAction) -> Unit
    ) = libraryCatalogDelegate.embedLyricsInAudioFile(
        track = track,
        rawLrc = rawLrc,
        isSynced = isSynced,
        onLaunchWriteRequest = onLaunchWriteRequest
    )
    fun saveSidecarLrcForTrack(
        track: AudioTrack,
        rawLrc: String,
        isSynced: Boolean,
        onNeedsFolderPicker: () -> Unit
    ) = libraryCatalogDelegate.saveSidecarLrcForTrack(
        track = track,
        rawLrc = rawLrc,
        isSynced = isSynced,
        onNeedsFolderPicker = onNeedsFolderPicker
    )
    fun saveSidecarLrcIntoFolder(
        treeUri: Uri,
        track: AudioTrack,
        rawLrc: String
    ) = libraryCatalogDelegate.saveSidecarLrcIntoFolder(treeUri, track, rawLrc)
    fun executePendingMediaStoreWrite(action: PendingMediaStoreWriteAction) =
        libraryCatalogDelegate.executePendingMediaStoreWrite(action)
    fun exportLibraryBackupJson(targetUri: Uri) = libraryCatalogDelegate.exportLibraryBackupJson(targetUri)
    fun importLibraryBackupJson(sourceUri: Uri) = libraryCatalogDelegate.importLibraryBackupJson(sourceUri)

    fun toggleTrackSelection(trackId: String) {
        val current = _selectedTrackIds.value
        _selectedTrackIds.value = if (current.contains(trackId)) current - trackId else current + trackId
    }

    fun selectAllTracks(tracks: List<AudioTrack>) {
        _selectedTrackIds.value = tracks.map { it.id }.toSet()
    }

    fun clearTrackSelection() {
        _selectedTrackIds.value = emptySet()
    }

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
    fun setStereoWidth(width: Float) = equalizerDelegate.setStereoWidth(width)
    fun setAutoSwitchDeviceEq(enabled: Boolean) = equalizerDelegate.setAutoSwitchDeviceEq(enabled)
    fun selectOutputProfileRoute(route: AudioOutputRoute) = equalizerDelegate.selectOutputProfileRoute(route)
    fun saveCurrentProfileForRoute(route: AudioOutputRoute) = equalizerDelegate.saveCurrentProfileForRoute(route)
    fun importAutoEqProfile(uri: Uri) = equalizerDelegate.importAutoEqProfile(uri)
    fun selectAutoEqProfile(name: String?) = equalizerDelegate.selectAutoEqProfile(name)
    fun deleteAutoEqProfile(name: String) = equalizerDelegate.deleteAutoEqProfile(name)
    fun bindAutoEqProfileToRoute(route: AudioOutputRoute, profileName: String?) =
        equalizerDelegate.bindAutoEqProfileToRoute(route, profileName)
    fun bindAutoEqProfileToBluetoothDevice(deviceLabel: String, profileName: String?) =
        equalizerDelegate.bindAutoEqProfileToBluetoothDevice(deviceLabel, profileName)
    fun removeBluetoothDeviceBinding(deviceKey: String, displayName: String) =
        equalizerDelegate.removeBluetoothDeviceBinding(deviceKey, displayName)

    fun setZeroGapAlbumMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setZeroGapAlbumMode(enabled) }
    }

    fun setSoftResumeFadeIn(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSoftResumeFadeIn(enabled) }
    }

    fun setReduceMotionEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setReduceMotionEnabled(enabled) }
    }

    fun updateHomeLayout(layout: List<HomeSectionConfig>) {
        viewModelScope.launch { preferencesRepository.setHomeLayoutConfig(layout) }
    }

    fun resetHomeLayout() = updateHomeLayout(defaultHomeLayout())

    fun restartTrackFromBeginning() = playbackController.restartTrackFromBeginning()
    fun dismissResumePrompt() = playbackController.dismissResumePrompt()
    fun jumpToHistoryTrack(track: AudioTrack) = playbackController.jumpToHistoryTrack(track)
    fun clearQueueHistory() = playbackController.clearQueueHistory()

    fun setTrackRating(trackId: String, rating: Int) = libraryCatalogDelegate.setTrackRating(trackId, rating)
    fun setTrackMoodTags(trackId: String, tags: List<String>) = libraryCatalogDelegate.setTrackMoodTags(trackId, tags)
    fun saveCustomSmartPlaylist(id: Long = 0L, name: String, ruleSet: SmartPlaylistRuleSet) =
        libraryCatalogDelegate.saveCustomSmartPlaylist(id, name, ruleSet)
    fun deleteCustomSmartPlaylist(id: Long) = libraryCatalogDelegate.deleteCustomSmartPlaylist(id)
    fun saveEditedLyrics(trackId: String, rawLrcText: String, isSynced: Boolean) =
        libraryCatalogDelegate.saveEditedLyrics(trackId, rawLrcText, isSynced)
    fun exportLyricsToUri(rawLrcText: String, targetUri: Uri) =
        libraryCatalogDelegate.exportLyricsToUri(rawLrcText, targetUri)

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

    fun getTracksForAlbum(albumKey: String): List<AudioTrack> =
        libraryCatalogDelegate.getTracksForAlbum(albumKey)
    fun getTracksForArtist(artistName: String): List<AudioTrack> =
        libraryCatalogDelegate.getTracksForArtist(artistName)
    fun getTracksForFolder(folderName: String): List<AudioTrack> =
        libraryCatalogDelegate.getTracksForFolder(folderName)
    fun getTracksForFolderPath(relativePath: String, fallbackFolderName: String = ""): List<AudioTrack> =
        libraryCatalogDelegate.getTracksForFolderPath(relativePath, fallbackFolderName)
    fun getTracksForGenre(genreName: String): List<AudioTrack> =
        libraryCatalogDelegate.getTracksForGenre(genreName)
    fun getTracksForPlaylist(playlistId: Long): List<AudioTrack> =
        libraryCatalogDelegate.getTracksForPlaylist(playlistId)
    fun getTracksForCustomSmartPlaylist(id: Long): List<AudioTrack> =
        libraryCatalogDelegate.getTracksForCustomSmartPlaylist(id)
    fun getTracksForSmartPlaylist(type: SmartPlaylistType): List<AudioTrack> =
        libraryCatalogDelegate.getTracksForSmartPlaylist(type)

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
