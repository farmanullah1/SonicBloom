package com.example.ui.viewmodel

import android.content.Context
import com.example.data.local.DailyListeningStatEntity
import com.example.data.local.PlayerPreferences
import com.example.data.local.PreferencesRepository
import com.example.data.model.AudioTrack
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.DynamicTrackColors
import com.example.data.model.EqualizerState
import com.example.data.model.PlaylistInfo
import com.example.data.model.ThemeMode
import com.example.data.model.TrackLyrics
import com.example.data.model.TrackSortOption
import com.example.data.repository.MusicLibraryRepository
import com.example.playback.AudioEffectManager
import com.example.playback.PlaybackController
import com.example.playback.PlaybackHeaderState
import com.example.playback.PlaybackUiState
import com.example.ui.util.ArtworkColorExtractor
import com.example.ui.util.WaveformExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Reactive observers, state flow builders, and initial preference hydration extracted from
 * [SonicBloomViewModel] to keep the ViewModel focused and well under 550 lines.
 */
internal fun bindSonicBloomObservers(
    scope: CoroutineScope,
    libraryRepository: MusicLibraryRepository,
    preferencesRepository: PreferencesRepository,
    playbackController: PlaybackController,
    audioEffectManager: AudioEffectManager,
    playbackHeaderState: StateFlow<PlaybackHeaderState>,
    playbackState: StateFlow<PlaybackUiState>,
    equalizerState: StateFlow<EqualizerState>,
    themeModeFlow: MutableStateFlow<ThemeMode>,
    sortOptionFlow: MutableStateFlow<TrackSortOption>,
    sortAscendingFlow: MutableStateFlow<Boolean>,
    libraryStateProvider: () -> LibraryUiState,
    audioMemoryDelegate: AudioMemoryAndGenreEqDelegate,
    phase16Delegate: Phase16FeaturesDelegate,
    events: MutableSharedFlow<UiEvent>
) {
    playbackController.connect()
    playbackController.onAutoEqAutoSwitched = { deviceLabel, profileName ->
        if (libraryStateProvider().btAutoSwitchToastEnabled) {
            events.tryEmit(UiEvent.ShowMessage("AutoEq switched to \"$profileName\" ($deviceLabel)"))
        }
    }
    scope.launch { libraryRepository.customEqPresets.collect { audioEffectManager.updateCustomPresets(it) } }
    scope.launch { libraryRepository.autoEqProfiles.collect { audioEffectManager.updateAutoEqProfiles(it) } }
    scope.launch {
        libraryRepository.deviceEqProfiles.collect { profiles ->
            val bindings = profiles.mapNotNull { (route, profile) ->
                val name = profile.autoEqProfileName?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                route to name
            }.toMap()
            audioEffectManager.updateRouteAutoEqBindings(bindings)
        }
    }
    scope.launch { libraryRepository.bluetoothEqBindings.collect { audioEffectManager.updateBluetoothEqBindings(it) } }
    scope.launch {
        playbackHeaderState.map { it.currentTrack }.distinctUntilChanged { a, b -> a?.id == b?.id }.collect { track ->
            audioMemoryDelegate.onActiveTrackChanged(track)
            phase16Delegate.onTrackChangedForTrim(track?.id)
            if (track != null) {
                preferencesRepository.recordHistoryTimestamp(track.id)
            }
        }
    }
    scope.launch {
        equalizerState.map { it.activeOutputRoute }.distinctUntilChanged().collect { route ->
            phase16Delegate.onOutputRouteChanged(route)
        }
    }
    scope.launch {
        playbackState.collect { st ->
            phase16Delegate.checkAlbumTrimDuringPlayback(st.currentTrack, st.positionMs, st.durationMs, st.isPlaying)
        }
    }
    scope.launch {
        val prefs = preferencesRepository.preferences.first()
        themeModeFlow.value = prefs.themeMode
        sortOptionFlow.value = prefs.sortOption
        sortAscendingFlow.value = prefs.sortAscending
        audioEffectManager.setEnabled(prefs.eqEnabled)
        audioEffectManager.setBassBoost(prefs.bassBoostStrength)
        audioEffectManager.setVirtualizerStrength(prefs.virtualizerStrength)
        audioEffectManager.setNormalizationEnabled(prefs.volumeNormalizationEnabled)
        audioEffectManager.setCrossfeed(prefs.crossfeedEnabled, prefs.crossfeedStrength)
        audioEffectManager.setNightCompressorEnabled(prefs.nightCompressorEnabled)
        audioEffectManager.setTubeWarmth(prefs.tubeWarmthStrength)
        audioEffectManager.setRoomAmbience(prefs.roomAmbienceStrength)
        audioEffectManager.applyPreset(prefs.eqPresetName)
        if (prefs.eqPresetName == "Custom" || prefs.dspBandLevelsMb.any { it != 0 }) {
            audioEffectManager.setDspBandLevels(prefs.dspBandLevelsMb, prefs.eqPresetName)
        }
        audioEffectManager.setStereoWidth(prefs.stereoWidth)
        audioEffectManager.setAutoSwitchByOutput(prefs.autoSwitchDeviceEq)
        prefs.selectedAutoEqProfileName?.let { name ->
            libraryRepository.getAutoEqProfile(name)?.let { audioEffectManager.applyAutoEqProfile(it) }
        }
    }
}

internal fun resolveVoiceSearchAndPlay(
    query: String,
    tracks: List<AudioTrack>,
    playbackController: PlaybackController,
    onShuffleAll: () -> Unit,
    onMatched: () -> Unit,
    emitMessage: (String, Boolean) -> Unit
) {
    val clean = query.trim()
    if (clean.isEmpty()) {
        if (tracks.isNotEmpty()) { onShuffleAll(); onMatched() }
        else emitMessage("No tracks in library to play.", true)
        return
    }
    val q = clean.lowercase()
    val matches = tracks.filter {
        it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) ||
            it.album.lowercase().contains(q) || it.genre.lowercase().contains(q)
    }
    if (matches.isNotEmpty()) {
        playbackController.playTracks(matches, 0)
        emitMessage("Playing \"${matches.first().title}\" for \"$clean\"", false)
        onMatched()
    } else {
        emitMessage("No tracks matched voice search \"$clean\".", true)
    }
}

internal suspend fun extractTrackWaveformWithReplayGain(
    track: AudioTrack,
    albumMode: Boolean,
    allTracks: List<AudioTrack>,
    libraryRepository: MusicLibraryRepository,
    audioEffectManager: AudioEffectManager
) = libraryRepository.getOrExtractWaveform(track).let { realWaveform ->
    val peerGains = if (albumMode && realWaveform.albumReplayGainDb == null && track.album.isNotBlank()) {
        val albumTrackIds = allTracks
            .filter { it.album == track.album && it.artist == track.artist }
            .map { it.id }
        libraryRepository.getCachedGainsForAlbumTracks(albumTrackIds)
    } else emptyList()
    val effectiveGain = WaveformExtractor.resolveAlbumOrTrackGainDb(
        trackGainDb = realWaveform.replayGainDb,
        albumGainDb = realWaveform.albumReplayGainDb,
        rmsSuggestedGainDb = realWaveform.suggestedGainDb,
        peerAlbumGainsDb = peerGains,
        albumMode = albumMode
    )
    audioEffectManager.updateTrackNormalizationGain(effectiveGain)
    realWaveform.copy(suggestedGainDb = effectiveGain)
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun buildDynamicColorsFlow(
    appContext: Context,
    scope: CoroutineScope,
    playbackHeaderState: StateFlow<PlaybackHeaderState>,
    themeModeFlow: MutableStateFlow<ThemeMode>,
    isSystemDarkFlow: MutableStateFlow<Boolean>
): StateFlow<DynamicTrackColors> = combine(
    playbackHeaderState.map { it.currentTrack?.albumArtUri }.distinctUntilChanged(),
    themeModeFlow,
    isSystemDarkFlow
) { artUri, mode, systemDark ->
    artUri to when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
}.flatMapLatest { (artUri, isDark) ->
    flow { emit(ArtworkColorExtractor.extractDynamicColors(appContext, artUri, isDark)) }
}.flowOn(Dispatchers.IO)
    .stateIn(scope, SharingStarted.WhileSubscribed(5000L), DynamicTrackColors())

@OptIn(ExperimentalCoroutinesApi::class)
internal fun buildTrackLyricsFlow(
    scope: CoroutineScope,
    playbackHeaderState: StateFlow<PlaybackHeaderState>,
    libraryRepository: MusicLibraryRepository
): StateFlow<TrackLyrics?> = playbackHeaderState
    .map { it.currentTrack }
    .distinctUntilChanged { a, b -> a?.id == b?.id && a?.contentUri == b?.contentUri }
    .flatMapLatest { track ->
        if (track == null) flowOf(null)
        else libraryRepository.observeTrackLyrics(track.id).flatMapLatest { stored ->
            if (stored != null) flowOf<TrackLyrics?>(stored)
            else flow { emit(libraryRepository.loadEmbeddedLyricsIfAvailable(track)) }
        }
    }.flowOn(Dispatchers.IO)
    .stateIn(scope, SharingStarted.WhileSubscribed(5000L), null)

@Suppress("UNCHECKED_CAST")
internal fun buildLibraryUiStateFlow(
    scope: CoroutineScope,
    libraryRepository: MusicLibraryRepository,
    isPreIndexingWaveformsFlow: StateFlow<Boolean>,
    preferencesRepository: PreferencesRepository,
    queryOptionsFlow: Flow<QueryOptions>,
    statusOptionsFlow: Flow<StatusOptions>,
    v7LibraryExtrasFlow: Flow<Triple<List<CustomSmartPlaylist>, List<DailyListeningStatEntity>, Boolean>>,
    projectionCache: LibraryProjectionCache
): StateFlow<LibraryUiState> = combine(
    libraryRepository.allTracks, libraryRepository.playlists, libraryRepository.isScanning,
    isPreIndexingWaveformsFlow, preferencesRepository.preferences, queryOptionsFlow,
    statusOptionsFlow, v7LibraryExtrasFlow
) { values ->
    val qOpts = values[5] as QueryOptions
    val sOpts = values[6] as StatusOptions
    val v7Extras = values[7] as Triple<List<CustomSmartPlaylist>, List<DailyListeningStatEntity>, Boolean>
    computeLibraryUiState(
        rawTracks = values[0] as List<AudioTrack>,
        playlists = values[1] as List<PlaylistInfo>,
        isScanning = values[2] as Boolean,
        isPreIndexingWaveforms = values[3] as Boolean,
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
        prefs = values[4] as PlayerPreferences,
        customSmartPlaylists = v7Extras.first,
        dailyStats = v7Extras.second,
        projectionCache = projectionCache
    )
}.flowOn(Dispatchers.Default)
    .stateIn(scope, SharingStarted.WhileSubscribed(5000L), LibraryUiState())
