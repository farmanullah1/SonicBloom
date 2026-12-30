package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.media.AudioDeviceInfo
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.local.PreferencesRepository
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioTrack
import com.example.data.model.BluetoothDeviceEqBinding
import com.example.data.model.DeviceEqProfile
import com.example.data.model.DeviceRouteInfo
import com.example.data.model.ErrorSeverity
import com.example.data.model.RepeatModeOption
import com.example.data.repository.MusicLibraryRepository
import com.example.diagnostics.AppErrorLogger
import com.example.playback.QueueCoordinator.Companion.toMediaItem
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PlaybackController(
    private val context: Context,
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val stereoBalanceAudioProcessor: StereoBalanceAudioProcessor = StereoBalanceAudioProcessor(),
    private val audioEffectManager: AudioEffectManager? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private var pendingPlayRequest: Pair<List<AudioTrack>, Int>? = null
    private var pendingToggleAfterConnect = false
    private var pendingShuffleEnableOnConnect: Boolean? = null

    private val stateLock = Any()
    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private val _miniPlayerState = MutableStateFlow(MiniPlayerState())
    val miniPlayerState: StateFlow<MiniPlayerState> = _miniPlayerState.asStateFlow()

    private val _headerState = MutableStateFlow(PlaybackHeaderState())
    val headerState: StateFlow<PlaybackHeaderState> = _headerState.asStateFlow()

    private val _liveAudioMeter = MutableStateFlow(AudioMeterSnapshot())
    val liveAudioMeter: StateFlow<AudioMeterSnapshot> = _liveAudioMeter.asStateFlow()

    var onAutoEqAutoSwitched: ((deviceLabel: String, profileName: String) -> Unit)? = null

    private var trackLookupById: Map<String, AudioTrack> = emptyMap()
    private var allLibraryTracks: List<AudioTrack> = emptyList()
    private var lastActiveMediaId: String? = null

    private fun updateUiState(transform: (PlaybackUiState) -> PlaybackUiState) {
        synchronized(stateLock) {
            val current = _uiState.value
            val updated = transform(current)
            if (updated == current) return
            _uiState.value = updated
            val nextMini = updated.toMiniPlayerState()
            if (_miniPlayerState.value != nextMini) _miniPlayerState.value = nextMini
            val nextHeader = updated.toHeaderState()
            if (_headerState.value != nextHeader) _headerState.value = nextHeader
        }
    }

    internal fun updatePositionForTesting(positionMs: Long, durationMs: Long = _uiState.value.durationMs) {
        updateUiState { it.copy(positionMs = positionMs, durationMs = durationMs) }
    }

    private val routeDelegate = PlaybackRouteDelegate(
        context = context,
        scope = scope,
        libraryRepository = libraryRepository,
        preferencesRepository = preferencesRepository,
        stereoBalanceAudioProcessor = stereoBalanceAudioProcessor,
        audioEffectManager = audioEffectManager,
        stateProvider = { _uiState.value },
        updateState = ::updateUiState,
        onAutoEqAutoSwitchedProvider = { onAutoEqAutoSwitched }
    )

    private val sessionSyncDelegate: PlaybackSessionSyncDelegate = PlaybackSessionSyncDelegate(
        context = context,
        scope = scope,
        libraryRepository = libraryRepository,
        preferencesRepository = preferencesRepository,
        stereoBalanceAudioProcessor = stereoBalanceAudioProcessor,
        activePlayerProvider = ::activeConnectedController,
        rawControllerProvider = { controller },
        stateProvider = { _uiState.value },
        updateState = ::updateUiState,
        liveAudioMeter = _liveAudioMeter,
        trackLookupProvider = { trackLookupById },
        hasPendingPlayRequest = { pendingPlayRequest != null },
        setLastActiveMediaId = { lastActiveMediaId = it },
        appendInfiniteRadioIfNeeded = { queueCoordinator.appendInfiniteRadioMixIfNeeded(autoPlayNext = false) }
    )

    private val queueCoordinator = QueueCoordinator(
        activePlayerProvider = ::activeConnectedController,
        stateProvider = { _uiState.value },
        updateState = ::updateUiState,
        libraryTracksProvider = { allLibraryTracks },
        playTracksCallback = ::playTracks,
        syncFromPlayer = { sessionSyncDelegate.syncFromPlayer() },
        stopPositionTicker = { sessionSyncDelegate.stopPositionTicker() },
        resetActiveMediaId = { lastActiveMediaId = null },
        setLastActiveMediaId = { id -> lastActiveMediaId = id },
        persistSessionSnapshot = { force -> sessionSyncDelegate.persistSessionSnapshot(force) },
        radioMoodLockProvider = { cachedRadioMoodLock },
        radioSkippedArtistsProvider = { cachedRadioSkippedArtists },
        annotationsProvider = { libraryRepository.trackAnnotations.value }
    )
    @Volatile private var cachedRadioMoodLock: String? = null
    @Volatile private var cachedRadioSkippedArtists: Set<String> = emptySet()

    private val sleepTimerCoordinator = SleepTimerCoordinator(
        scope = scope,
        controllerProvider = { controller },
        libraryRepository = libraryRepository,
        preferencesRepository = preferencesRepository,
        stateProvider = { _uiState.value },
        updateState = ::updateUiState
    )

    private val transportDelegate = PlaybackTransportDelegate(
        scope = scope,
        preferencesRepository = preferencesRepository,
        stereoBalanceAudioProcessor = stereoBalanceAudioProcessor,
        activePlayerProvider = ::activeConnectedController,
        rawControllerProvider = { controller },
        stateProvider = { _uiState.value },
        updateState = ::updateUiState,
        allLibraryTracksProvider = { allLibraryTracks },
        startPositionTicker = { sessionSyncDelegate.startPositionTicker() },
        persistSessionSnapshot = { force -> sessionSyncDelegate.persistSessionSnapshot(force) },
        appendInfiniteRadio = { autoPlayNext -> queueCoordinator.appendInfiniteRadioMixIfNeeded(autoPlayNext) },
        onRequestConnectWithToggle = {
            pendingToggleAfterConnect = true
            connect()
        }
    )

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                stereoBalanceAudioProcessor.resetMeters()
                _liveAudioMeter.value = AudioMeterSnapshot()
                sessionSyncDelegate.flushAccumulatedListeningStats()
                val curTrack = _uiState.value.currentTrack
                val pos = controller?.currentPosition?.coerceAtLeast(0L) ?: _uiState.value.positionMs
                val dur = controller?.duration?.takeIf { it > 0L } ?: curTrack?.durationMs ?: 0L
                sessionSyncDelegate.persistLongTrackResumePosition(curTrack, pos, dur)
            } else {
                sessionSyncDelegate.markTickStart()
            }
            sessionSyncDelegate.syncFromPlayer()
            sessionSyncDelegate.persistSessionSnapshot(force = true)
            if (isPlaying) sessionSyncDelegate.startPositionTicker() else sessionSyncDelegate.stopPositionTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            sessionSyncDelegate.syncFromPlayer()
            if (playbackState == Player.STATE_ENDED &&
                _uiState.value.infiniteRadioEnabled &&
                _uiState.value.repeatMode == RepeatModeOption.OFF
            ) {
                queueCoordinator.appendInfiniteRadioMixIfNeeded(autoPlayNext = true)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val friendlyMessage = when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                    "Audio file could not be opened or was moved from storage."
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
                    "Unsupported or corrupted audio format."
                else -> error.localizedMessage ?: "Playback failed for this track."
            }
            val current = _uiState.value.currentTrack
            AppErrorLogger.logNonFatal(
                component = "PlaybackController",
                message = friendlyMessage,
                throwable = error,
                severity = ErrorSeverity.ERROR,
                contextSummary = "Playback error ${error.errorCodeName} | mime=${current?.mimeType ?: "unknown"} | route=${_uiState.value.activeRouteInfo.route.name}",
                errorCodeHint = error.errorCodeName
            )
            updateUiState { it.copy(isPlaying = false, errorMessage = friendlyMessage) }
            sessionSyncDelegate.stopPositionTicker()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                sleepTimerCoordinator.handleAutoTransitionIfArmed()
            }
            val outgoingTrack = _uiState.value.currentTrack
            val newId = mediaItem?.mediaId
            if (outgoingTrack != null && newId != null && outgoingTrack.id != newId) {
                queueCoordinator.pushTrackToHistory(outgoingTrack)
                val outDur = outgoingTrack.durationMs
                val outPos = if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) outDur else _uiState.value.positionMs
                sessionSyncDelegate.persistLongTrackResumePosition(outgoingTrack, outPos, outDur)
            }
            if (newId != lastActiveMediaId) {
                lastActiveMediaId = newId
                updateUiState {
                    it.copy(loopStartMs = null, loopEndMs = null, pendingResumePromptTrackId = null, errorMessage = null)
                }
            } else {
                updateUiState { it.copy(errorMessage = null) }
            }
            sessionSyncDelegate.syncFromPlayer()
            sessionSyncDelegate.recordCurrentTrackPlay()
            sessionSyncDelegate.persistSessionSnapshot(force = true)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            updateUiState { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val mapped = when (repeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
                Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
                else -> RepeatModeOption.OFF
            }
            updateUiState { it.copy(repeatMode = mapped) }
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            sessionSyncDelegate.syncFromPlayer()
        }
    }

    private fun mergeTrackArt(old: AudioTrack): AudioTrack {
        val merged = trackLookupById[old.id] ?: old
        val resolved = sessionSyncDelegate.getResolvedArt(merged.id)
        return if (merged.albumArtUri == null && resolved != null) merged.copy(albumArtUri = resolved) else merged
    }

    init {
        scope.launch {
            libraryRepository.allTracks.collect { tracks ->
                allLibraryTracks = tracks
                trackLookupById = tracks.associateBy { it.id }
                updateUiState { st -> st.copy(queue = st.queue.map(::mergeTrackArt), currentTrack = st.currentTrack?.let(::mergeTrackArt)) }
                if (tracks.isNotEmpty() && _uiState.value.queue.isEmpty() && !sessionSyncDelegate.hasAttemptedSessionRestore) {
                    sessionSyncDelegate.restoreSavedSessionIfIdle()
                }
            }
        }
        scope.launch {
            preferencesRepository.preferences.collect { prefs ->
                cachedRadioMoodLock = prefs.radioMoodLock
                cachedRadioSkippedArtists = prefs.radioSkippedArtists
            }
        }
    }

    private val controllerListener = object : MediaController.Listener {
        override fun onDisconnected(mediaController: MediaController) {
            handleControllerDisconnected(mediaController)
        }
    }

    private fun handleControllerDisconnected(disconnected: MediaController) {
        if (controller !== disconnected && controller != null) return
        runCatching { disconnected.removeListener(playerListener) }
        controller = null
        controllerFuture = null
        sessionSyncDelegate.stopPositionTicker()
        stereoBalanceAudioProcessor.resetMeters()
        _liveAudioMeter.value = AudioMeterSnapshot()
        updateUiState { it.copy(isPlaying = false, isReady = false) }
    }

    private fun activeConnectedController(): MediaController? {
        val current = controller ?: return null
        if (!current.isConnected) {
            handleControllerDisconnected(current)
            return null
        }
        return current
    }

    fun connect() {
        routeDelegate.registerAudioRouteObserver()
        if (controller?.isConnected == true) return
        val existingFuture = controllerFuture
        if (existingFuture != null) {
            if (!existingFuture.isDone) return
            controllerFuture = null
        }
        val sessionToken = SessionToken(context, ComponentName(context, SonicBloomPlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken)
            .setListener(controllerListener)
            .buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val mediaController = future.get()
                if (!mediaController.isConnected) {
                    controllerFuture = null
                    return@runCatching
                }
                controller = mediaController
                mediaController.addListener(playerListener)
                scope.launch {
                    val prefs = preferencesRepository.preferences.first()
                    mediaController.shuffleModeEnabled = prefs.shuffleEnabled
                    mediaController.repeatMode = when (prefs.repeatMode) {
                        RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
                        RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
                        RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
                    }
                    mediaController.playbackParameters = PlaybackParameters(prefs.playbackSpeed, prefs.playbackPitch)
                    stereoBalanceAudioProcessor.setBalance(prefs.stereoBalance)
                    stereoBalanceAudioProcessor.setPreampDb(prefs.preampGainDb)
                    stereoBalanceAudioProcessor.setMonoDownmix(prefs.monoDownmixEnabled)
                    stereoBalanceAudioProcessor.setDspEqEnabled(prefs.eqEnabled)
                    stereoBalanceAudioProcessor.setDspBandLevelsMb(prefs.dspBandLevelsMb)
                    stereoBalanceAudioProcessor.setStereoWidth(prefs.stereoWidth)
                    stereoBalanceAudioProcessor.setCrossfeed(prefs.crossfeedEnabled, prefs.crossfeedStrength)
                    stereoBalanceAudioProcessor.setNightCompressorEnabled(prefs.nightCompressorEnabled)
                    stereoBalanceAudioProcessor.setTubeWarmth(prefs.tubeWarmthStrength)
                    stereoBalanceAudioProcessor.setRoomAmbience(prefs.roomAmbienceStrength)
                    audioEffectManager?.setDspBandLevels(prefs.dspBandLevelsMb)
                    audioEffectManager?.setStereoWidth(prefs.stereoWidth)
                    audioEffectManager?.setCrossfeed(prefs.crossfeedEnabled, prefs.crossfeedStrength)
                    audioEffectManager?.setNightCompressorEnabled(prefs.nightCompressorEnabled)
                    audioEffectManager?.setTubeWarmth(prefs.tubeWarmthStrength)
                    audioEffectManager?.setRoomAmbience(prefs.roomAmbienceStrength)
                    audioEffectManager?.setAutoSwitchByOutput(prefs.autoSwitchDeviceEq)
                    routeDelegate.refreshActiveAudioRoute(allowAutoSwitch = prefs.autoSwitchDeviceEq)
                    updateUiState { current ->
                        current.copy(
                            shuffleEnabled = prefs.shuffleEnabled,
                            repeatMode = prefs.repeatMode,
                            playbackSpeed = prefs.playbackSpeed,
                            playbackPitch = prefs.playbackPitch,
                            skipSilenceEnabled = prefs.skipSilenceEnabled,
                            stereoBalance = prefs.stereoBalance,
                            preampGainDb = prefs.preampGainDb,
                            monoDownmixEnabled = prefs.monoDownmixEnabled,
                            infiniteRadioEnabled = prefs.infiniteRadioEnabled,
                            sleepTimer = current.sleepTimer.copy(
                                fadeOutEnabled = prefs.sleepTimerFadeOut,
                                autoBookmarkOnSleep = prefs.sleepTimerAutoBookmark
                            ),
                            isReady = true,
                            errorMessage = null
                        )
                    }
                    pendingShuffleEnableOnConnect?.let { enableShuffle ->
                        pendingShuffleEnableOnConnect = null
                        mediaController.shuffleModeEnabled = enableShuffle
                        updateUiState { it.copy(shuffleEnabled = enableShuffle) }
                    }
                    val pendingToggle = pendingToggleAfterConnect
                    pendingToggleAfterConnect = false
                    pendingPlayRequest?.let { (tracks, startIdx) ->
                        pendingPlayRequest = null
                        playTracks(tracks, startIdx)
                    } ?: run {
                        if (mediaController.mediaItemCount > 0) {
                            sessionSyncDelegate.syncFromPlayer()
                            if (pendingToggle) togglePlayPause()
                        } else {
                            sessionSyncDelegate.restoreSavedSessionIfIdle(autoPlayAfterRestore = pendingToggle)
                        }
                    }
                    if (mediaController.isPlaying) sessionSyncDelegate.startPositionTicker()
                }
            }.onFailure { err ->
                AppErrorLogger.logNonFatal("PlaybackController", "Audio service failed to connect.", err, ErrorSeverity.ERROR)
                controllerFuture = null
                controller = null
                pendingToggleAfterConnect = false
                updateUiState { it.copy(isReady = false, errorMessage = err.localizedMessage ?: "Audio service failed to connect.") }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun clearError() = updateUiState { it.copy(errorMessage = null) }

    fun onAbLoopClick(): String? = transportDelegate.onAbLoopClick()
    fun clearAbLoop() = transportDelegate.clearAbLoop()
    fun setAbLoopRange(startMs: Long, endMs: Long) = transportDelegate.setAbLoopRange(startMs, endMs)
    fun nudgeAbLoopStart(deltaMs: Long) = transportDelegate.nudgeAbLoopStart(deltaMs)
    fun nudgeAbLoopEnd(deltaMs: Long) = transportDelegate.nudgeAbLoopEnd(deltaMs)

    fun playShuffled(tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) return
        val startIndex = tracks.indices.random()
        val player = activeConnectedController()
        if (player == null) {
            pendingShuffleEnableOnConnect = true
            updateUiState { it.copy(shuffleEnabled = true) }
            scope.launch { preferencesRepository.setShuffleEnabled(true) }
            pendingPlayRequest = tracks to startIndex
            connect()
            return
        }
        if (!player.shuffleModeEnabled) player.shuffleModeEnabled = true
        updateUiState { it.copy(shuffleEnabled = true) }
        scope.launch { preferencesRepository.setShuffleEnabled(true) }
        playTracks(tracks, startIndex)
    }

    fun playTracks(tracks: List<AudioTrack>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val player = activeConnectedController()
        if (player == null) {
            pendingPlayRequest = tracks to startIndex
            connect()
            return
        }
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val targetTrack = tracks[safeIndex]
        val previousTrack = _uiState.value.currentTrack
        if (previousTrack != null && previousTrack.id != targetTrack.id) {
            queueCoordinator.pushTrackToHistory(previousTrack)
            sessionSyncDelegate.persistLongTrackResumePosition(previousTrack, _uiState.value.positionMs, previousTrack.durationMs)
        }
        val latestAnn = libraryRepository.getLatestTrackAnnotation(targetTrack.id)
        val resumeCandidate = if (latestAnn != null) targetTrack.copy(resumePositionMs = latestAnn.resumePositionMs) else targetTrack
        val resumeStartMs = resolveLongTrackResumePosition(resumeCandidate)
        lastActiveMediaId = targetTrack.id
        updateUiState {
            it.copy(
                queue = tracks,
                currentIndex = safeIndex,
                currentTrack = targetTrack,
                loopStartMs = null,
                loopEndMs = null,
                pendingResumePromptTrackId = if (resumeStartMs > 0L) targetTrack.id else null,
                errorMessage = null
            )
        }
        player.setMediaItems(tracks.map { it.toMediaItem() }, safeIndex, resumeStartMs)
        player.prepare()
        player.play()
        sessionSyncDelegate.recordCurrentTrackPlay(targetTrack)
        sessionSyncDelegate.resolveMissingArtworkForCurrent(targetTrack)
        sessionSyncDelegate.persistSessionSnapshot(force = true)
    }

    fun restartTrackFromBeginning() {
        val current = _uiState.value.currentTrack ?: return
        seekTo(0L)
        updateUiState { it.copy(pendingResumePromptTrackId = null) }
        scope.launch { libraryRepository.saveTrackResumePosition(current.id, 0L) }
    }

    fun dismissResumePrompt() = updateUiState { it.copy(pendingResumePromptTrackId = null) }
    fun jumpToHistoryTrack(track: AudioTrack) = queueCoordinator.jumpToHistoryTrack(track)
    fun clearQueueHistory() = queueCoordinator.clearQueueHistory()

    fun togglePlayPause() = transportDelegate.togglePlayPause()
    fun seekTo(positionMs: Long) = transportDelegate.seekTo(positionMs)
    fun seekRelative(deltaMs: Long) = transportDelegate.seekRelative(deltaMs)
    fun skipNext() = transportDelegate.skipNext()
    fun skipPrevious() = transportDelegate.skipPrevious()
    fun toggleShuffle() = transportDelegate.toggleShuffle()
    fun cycleRepeatMode() = transportDelegate.cycleRepeatMode()
    fun setPlaybackSpeed(speed: Float) = transportDelegate.setPlaybackSpeed(speed)
    fun setPlaybackPitch(pitch: Float) = transportDelegate.setPlaybackPitch(pitch)
    fun setSkipSilenceEnabled(enabled: Boolean) = transportDelegate.setSkipSilenceEnabled(enabled)
    fun setStereoBalance(balance: Float) = transportDelegate.setStereoBalance(balance)
    fun setPreampGainDb(gainDb: Float) = transportDelegate.setPreampGainDb(gainDb)
    fun setMonoDownmixEnabled(enabled: Boolean) = transportDelegate.setMonoDownmixEnabled(enabled)
    fun setInfiniteRadioEnabled(enabled: Boolean) = transportDelegate.setInfiniteRadioEnabled(enabled)

    fun playNext(track: AudioTrack) = queueCoordinator.playNext(track)
    fun playNextBatch(tracks: List<AudioTrack>) = queueCoordinator.playNextBatch(tracks)
    fun addToQueue(track: AudioTrack) = queueCoordinator.addToQueue(track)
    fun addTracksToQueue(tracks: List<AudioTrack>) = queueCoordinator.addTracksToQueue(tracks)
    fun jumpToQueueIndex(index: Int) = queueCoordinator.jumpToQueueIndex(index)
    fun moveQueueItem(fromIndex: Int, toIndex: Int) = queueCoordinator.moveQueueItem(fromIndex, toIndex)
    fun removeFromQueue(index: Int) = queueCoordinator.removeFromQueue(index)
    fun togglePinQueueTrack(trackId: String) = queueCoordinator.togglePinQueueTrack(trackId)
    fun moveQueueItemToPlayNext(index: Int) = queueCoordinator.moveQueueItemToPlayNext(index)
    fun moveQueueItemToEnd(index: Int) = queueCoordinator.moveQueueItemToEnd(index)
    fun clearUnpinnedQueue() = queueCoordinator.clearUnpinnedQueue()
    fun clearQueue() = queueCoordinator.clearQueue()
    fun restoreQueueSnapshot(
        tracks: List<AudioTrack>,
        index: Int,
        positionMs: Long,
        shouldPlay: Boolean,
        pinnedTrackIds: Set<String> = _uiState.value.pinnedTrackIds
    ) = queueCoordinator.restoreQueueSnapshot(tracks, index, positionMs, shouldPlay, pinnedTrackIds)
    fun reinsertQueueTrack(track: AudioTrack, targetIndex: Int, wasPinned: Boolean = false) =
        queueCoordinator.reinsertQueueTrack(track, targetIndex, wasPinned)

    fun startSleepTimerMinutes(minutes: Int, fadeOutEnabled: Boolean = _uiState.value.sleepTimer.fadeOutEnabled) =
        sleepTimerCoordinator.startMinutes(minutes, fadeOutEnabled)
    fun startSleepAfterCurrentTrack() = sleepTimerCoordinator.startAfterCurrentTrack()
    fun setSleepTimerFadeOut(enabled: Boolean) = sleepTimerCoordinator.setFadeOut(enabled)
    fun setSleepTimerAutoBookmark(enabled: Boolean) = sleepTimerCoordinator.setAutoBookmark(enabled)
    fun cancelSleepTimer() = sleepTimerCoordinator.cancel()

    fun restoreSavedSessionIfIdle(autoPlayAfterRestore: Boolean = false) =
        sessionSyncDelegate.restoreSavedSessionIfIdle(autoPlayAfterRestore)
    fun flushSessionCheckpointAsync() = sessionSyncDelegate.flushSessionCheckpointAsync()
    fun refreshActiveAudioRoute(allowAutoSwitch: Boolean) = routeDelegate.refreshActiveAudioRoute(allowAutoSwitch)
    fun applyBluetoothEqBinding(binding: BluetoothDeviceEqBinding) = routeDelegate.applyBluetoothEqBinding(binding)
    fun applyDeviceEqProfile(profile: DeviceEqProfile) = routeDelegate.applyDeviceEqProfile(profile)

    fun release() {
        sessionSyncDelegate.stopPositionTicker()
        sleepTimerCoordinator.release()
        sessionSyncDelegate.flushSessionCheckpointAsync()
        sessionSyncDelegate.flushAccumulatedListeningStats()
        routeDelegate.unregister()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }

    companion object {
        const val LONG_TRACK_THRESHOLD_MS = 600_000L

        fun resolveLongTrackResumePosition(track: AudioTrack): Long {
            if (track.durationMs < LONG_TRACK_THRESHOLD_MS) return 0L
            val saved = track.resumePositionMs
            return if (saved in 10_001L until (track.durationMs - 15_000L).coerceAtLeast(10_002L)) saved else 0L
        }

        fun resolveAutoEqProfileForOutput(
            bluetoothBinding: BluetoothDeviceEqBinding?,
            routeProfile: DeviceEqProfile?,
            globalFallbackName: String?
        ): String? = PlaybackRouteDelegate.resolveAutoEqProfileForOutput(bluetoothBinding, routeProfile, globalFallbackName)

        fun resolveOutputRoute(devices: Array<out AudioDeviceInfo>?): DeviceRouteInfo =
            PlaybackRouteDelegate.resolveOutputRoute(devices)
    }
}
