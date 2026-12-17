package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.local.PreferencesRepository
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.DeviceEqProfile
import com.example.data.model.DeviceRouteInfo
import com.example.data.model.ErrorSeverity
import com.example.data.model.RepeatModeOption
import com.example.data.model.SleepTimerState
import com.example.data.repository.MusicLibraryRepository
import com.example.diagnostics.AppErrorLogger
import com.example.ui.util.RadioMixGenerator
import com.example.widget.SonicBloomWidgetProvider
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class PlaybackUiState(
    val queue: List<AudioTrack> = emptyList(),
    val currentIndex: Int = -1,
    val currentTrack: AudioTrack? = null,
    val queueHistory: List<AudioTrack> = emptyList(),
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val skipSilenceEnabled: Boolean = false,
    val stereoBalance: Float = 0.0f,
    val preampGainDb: Float = 0.0f,
    val monoDownmixEnabled: Boolean = false,
    val infiniteRadioEnabled: Boolean = false,
    val activeRouteInfo: DeviceRouteInfo = DeviceRouteInfo(),
    val pendingResumePromptTrackId: String? = null,
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val loopStartMs: Long? = null,
    val loopEndMs: Long? = null,
    val isReady: Boolean = false,
    val errorMessage: String? = null,
    val pinnedTrackIds: Set<String> = emptySet()
) {
    val isAbLoopActive: Boolean
        get() = loopStartMs != null && loopEndMs != null && loopEndMs > loopStartMs
}

object AbLoopCoordinator {
    const val MIN_SPAN_MS = 500L

    fun nextLoopBounds(
        currentStartMs: Long?,
        currentEndMs: Long?,
        cursorMs: Long,
        durationMs: Long
    ): Pair<Long?, Long?> {
        val safeDur = durationMs.coerceAtLeast(1L)
        val clampedCursor = cursorMs.coerceIn(0L, safeDur)
        return when {
            currentStartMs == null -> clampedCursor to null
            currentEndMs == null -> {
                if (kotlin.math.abs(clampedCursor - currentStartMs) < MIN_SPAN_MS) {
                    currentStartMs to null
                } else if (clampedCursor < currentStartMs) {
                    clampedCursor to currentStartMs
                } else {
                    currentStartMs to clampedCursor
                }
            }
            else -> null to null
        }
    }

    fun shouldWrapToLoopStart(
        positionMs: Long,
        loopStartMs: Long?,
        loopEndMs: Long?
    ): Boolean {
        if (loopStartMs == null || loopEndMs == null || loopEndMs <= loopStartMs) return false
        return positionMs >= loopEndMs
    }
}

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
    private var audioManager: AudioManager? = null
    private var audioDeviceCallbackRegistered = false

    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var pendingPlayRequest: Pair<List<AudioTrack>, Int>? = null
    private var pendingToggleAfterConnect = false
    private var pendingShuffleEnableOnConnect: Boolean? = null

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private val _liveAudioMeter = MutableStateFlow(AudioMeterSnapshot())
    val liveAudioMeter: StateFlow<AudioMeterSnapshot> = _liveAudioMeter.asStateFlow()

    private var trackLookupById: Map<String, AudioTrack> = emptyMap()
    private var allLibraryTracks: List<AudioTrack> = emptyList()
    private var lastRecordedTrackId: String? = null
    private var lastActiveMediaId: String? = null
    private val resolvedArtByTrackId = ConcurrentHashMap<String, String?>()
    private var lastSessionSaveElapsedMs = 0L
    private var hasAttemptedSessionRestore = false
    private var isRestoringSession = false
    private var isExtendingRadioQueue = false
    private var accumulatedListeningMs = 0L
    private var lastTickWallMs = 0L

    private val routeCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshActiveAudioRoute(allowAutoSwitch = true)
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshActiveAudioRoute(allowAutoSwitch = true)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                stereoBalanceAudioProcessor.resetMeters()
                _liveAudioMeter.value = AudioMeterSnapshot()
                flushAccumulatedListeningStats()
                val curTrack = _uiState.value.currentTrack
                val pos = controller?.currentPosition?.coerceAtLeast(0L) ?: _uiState.value.positionMs
                val dur = controller?.duration?.takeIf { it > 0L } ?: curTrack?.durationMs ?: 0L
                persistLongTrackResumePosition(curTrack, pos, dur)
            } else {
                lastTickWallMs = System.currentTimeMillis()
            }
            syncFromPlayer()
            persistSessionSnapshot(force = true)
            if (isPlaying) startPositionTicker() else stopPositionTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromPlayer()
            if (playbackState == Player.STATE_ENDED &&
                _uiState.value.infiniteRadioEnabled &&
                _uiState.value.repeatMode == RepeatModeOption.OFF
            ) {
                appendInfiniteRadioMixIfNeeded(autoPlayNext = true)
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
                else ->
                    error.localizedMessage ?: "Playback failed for this track."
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
            _uiState.value = _uiState.value.copy(
                isPlaying = false,
                errorMessage = friendlyMessage
            )
            stopPositionTicker()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (_uiState.value.sleepTimer.stopAfterCurrentTrack &&
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
            ) {
                if (_uiState.value.sleepTimer.autoBookmarkOnSleep) {
                    val finishedTrack = _uiState.value.currentTrack
                    if (finishedTrack != null) {
                        val posMs = _uiState.value.positionMs.coerceAtLeast(0L)
                        scope.launch {
                            libraryRepository.addTrackBookmark(finishedTrack.id, posMs, "Sleep Timer")
                        }
                    }
                }
                controller?.pause()
                cancelSleepTimer()
            }
            val outgoingTrack = _uiState.value.currentTrack
            val newId = mediaItem?.mediaId
            if (outgoingTrack != null && newId != null && outgoingTrack.id != newId) {
                pushTrackToHistory(outgoingTrack)
                val outPos = _uiState.value.positionMs
                val outDur = outgoingTrack.durationMs
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    persistLongTrackResumePosition(outgoingTrack, outDur, outDur)
                } else {
                    persistLongTrackResumePosition(outgoingTrack, outPos, outDur)
                }
            }
            if (newId != lastActiveMediaId) {
                lastActiveMediaId = newId
                _uiState.value = _uiState.value.copy(
                    loopStartMs = null,
                    loopEndMs = null,
                    pendingResumePromptTrackId = null,
                    errorMessage = null
                )
            } else {
                _uiState.value = _uiState.value.copy(errorMessage = null)
            }
            syncFromPlayer()
            recordCurrentTrackPlay()
            persistSessionSnapshot(force = true)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.value = _uiState.value.copy(shuffleEnabled = shuffleModeEnabled)
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val mapped = when (repeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
                Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
                else -> RepeatModeOption.OFF
            }
            _uiState.value = _uiState.value.copy(repeatMode = mapped)
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            syncFromPlayer()
        }
    }

    init {
        scope.launch {
            libraryRepository.allTracks.collect { tracks ->
                allLibraryTracks = tracks
                trackLookupById = tracks.associateBy { it.id }
                val updatedQueue = _uiState.value.queue.map { old ->
                    val merged = trackLookupById[old.id] ?: old
                    if (merged.albumArtUri == null && resolvedArtByTrackId[merged.id] != null) {
                        merged.copy(albumArtUri = resolvedArtByTrackId[merged.id])
                    } else merged
                }
                val current = _uiState.value.currentTrack?.let { cur ->
                    val merged = trackLookupById[cur.id] ?: cur
                    if (merged.albumArtUri == null && resolvedArtByTrackId[merged.id] != null) {
                        merged.copy(albumArtUri = resolvedArtByTrackId[merged.id])
                    } else merged
                }
                _uiState.value = _uiState.value.copy(
                    queue = updatedQueue,
                    currentTrack = current
                )
                if (tracks.isNotEmpty() && _uiState.value.queue.isEmpty() && !hasAttemptedSessionRestore) {
                    restoreSavedSessionIfIdle()
                }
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
        stopPositionTicker()
        stereoBalanceAudioProcessor.resetMeters()
        _liveAudioMeter.value = AudioMeterSnapshot()
        _uiState.value = _uiState.value.copy(
            isPlaying = false,
            isReady = false
        )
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
        registerAudioRouteObserver()
        if (controller?.isConnected == true) return
        val existingFuture = controllerFuture
        if (existingFuture != null) {
            if (!existingFuture.isDone) return
            controllerFuture = null
        }
        val sessionToken = SessionToken(
            context,
            ComponentName(context, SonicBloomPlaybackService::class.java)
        )
        val future = MediaController.Builder(context, sessionToken)
            .setListener(controllerListener)
            .buildAsync()
        controllerFuture = future
        future.addListener(
            {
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
                        audioEffectManager?.setDspBandLevels(prefs.dspBandLevelsMb)
                        audioEffectManager?.setStereoWidth(prefs.stereoWidth)
                        audioEffectManager?.setAutoSwitchByOutput(prefs.autoSwitchDeviceEq)
                        refreshActiveAudioRoute(allowAutoSwitch = prefs.autoSwitchDeviceEq)
                        _uiState.value = _uiState.value.copy(
                            shuffleEnabled = prefs.shuffleEnabled,
                            repeatMode = prefs.repeatMode,
                            playbackSpeed = prefs.playbackSpeed,
                            playbackPitch = prefs.playbackPitch,
                            skipSilenceEnabled = prefs.skipSilenceEnabled,
                            stereoBalance = prefs.stereoBalance,
                            preampGainDb = prefs.preampGainDb,
                            monoDownmixEnabled = prefs.monoDownmixEnabled,
                            infiniteRadioEnabled = prefs.infiniteRadioEnabled,
                            sleepTimer = _uiState.value.sleepTimer.copy(
                                fadeOutEnabled = prefs.sleepTimerFadeOut,
                                autoBookmarkOnSleep = prefs.sleepTimerAutoBookmark
                            ),
                            isReady = true,
                            errorMessage = null
                        )
                        pendingShuffleEnableOnConnect?.let { enableShuffle ->
                            pendingShuffleEnableOnConnect = null
                            mediaController.shuffleModeEnabled = enableShuffle
                            _uiState.value = _uiState.value.copy(shuffleEnabled = enableShuffle)
                        }
                        val pendingToggle = pendingToggleAfterConnect
                        pendingToggleAfterConnect = false
                        pendingPlayRequest?.let { (tracks, startIdx) ->
                            pendingPlayRequest = null
                            playTracks(tracks, startIdx)
                        } ?: run {
                            if (mediaController.mediaItemCount > 0) {
                                syncFromPlayer()
                                if (pendingToggle) {
                                    togglePlayPause()
                                }
                            } else {
                                restoreSavedSessionIfIdle(autoPlayAfterRestore = pendingToggle)
                            }
                        }
                        if (mediaController.isPlaying) {
                            startPositionTicker()
                        }
                    }
                }.onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "PlaybackController",
                        message = "Audio service failed to connect.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    controllerFuture = null
                    controller = null
                    pendingToggleAfterConnect = false
                    _uiState.value = _uiState.value.copy(
                        isReady = false,
                        errorMessage = err.localizedMessage ?: "Audio service failed to connect."
                    )
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    fun onAbLoopClick(): String? {
        val state = _uiState.value
        val curPos = controller?.currentPosition?.coerceAtLeast(0L) ?: state.positionMs
        val dur = state.durationMs.takeIf { it > 0L } ?: state.currentTrack?.durationMs ?: 0L
        if (dur <= AbLoopCoordinator.MIN_SPAN_MS) return null

        val wasWaitingB = state.loopStartMs != null && state.loopEndMs == null
        val (nextA, nextB) = AbLoopCoordinator.nextLoopBounds(
            currentStartMs = state.loopStartMs,
            currentEndMs = state.loopEndMs,
            cursorMs = curPos,
            durationMs = dur
        )

        if (wasWaitingB && nextB == null) {
            return "Move at least 0.5s away from point A before setting point B."
        }

        _uiState.value = state.copy(loopStartMs = nextA, loopEndMs = nextB)
        if (nextA != null && nextB != null) {
            seekTo(nextA)
            if (controller?.isPlaying == true) {
                startPositionTicker()
            }
        }
        return null
    }

    fun clearAbLoop() {
        _uiState.value = _uiState.value.copy(loopStartMs = null, loopEndMs = null)
    }

    fun playShuffled(tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) return
        val startIndex = tracks.indices.random()
        val player = activeConnectedController()
        if (player == null) {
            pendingShuffleEnableOnConnect = true
            _uiState.value = _uiState.value.copy(shuffleEnabled = true)
            scope.launch { preferencesRepository.setShuffleEnabled(true) }
            pendingPlayRequest = tracks to startIndex
            connect()
            return
        }
        if (!player.shuffleModeEnabled) {
            player.shuffleModeEnabled = true
        }
        _uiState.value = _uiState.value.copy(shuffleEnabled = true)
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
            pushTrackToHistory(previousTrack)
            persistLongTrackResumePosition(previousTrack, _uiState.value.positionMs, previousTrack.durationMs)
        }
        val resumeStartMs = resolveLongTrackResumePosition(targetTrack)
        val mediaItems = tracks.map { it.toMediaItem() }
        lastActiveMediaId = targetTrack.id

        _uiState.value = _uiState.value.copy(
            queue = tracks,
            currentIndex = safeIndex,
            currentTrack = targetTrack,
            loopStartMs = null,
            loopEndMs = null,
            pendingResumePromptTrackId = if (resumeStartMs > 0L) targetTrack.id else null,
            errorMessage = null
        )

        player.setMediaItems(mediaItems, safeIndex, resumeStartMs)
        player.prepare()
        player.play()
        recordCurrentTrackPlay(targetTrack)
        resolveMissingArtworkForCurrent(targetTrack)
        persistSessionSnapshot(force = true)
    }

    fun restartTrackFromBeginning() {
        val current = _uiState.value.currentTrack ?: return
        seekTo(0L)
        _uiState.value = _uiState.value.copy(pendingResumePromptTrackId = null)
        scope.launch {
            libraryRepository.saveTrackResumePosition(current.id, 0L)
        }
    }

    fun dismissResumePrompt() {
        _uiState.value = _uiState.value.copy(pendingResumePromptTrackId = null)
    }

    fun jumpToHistoryTrack(track: AudioTrack) {
        val currentQueue = _uiState.value.queue
        val existingIdx = currentQueue.indexOfFirst { it.id == track.id }
        if (existingIdx >= 0) {
            jumpToQueueIndex(existingIdx)
        } else {
            val combined = listOf(track) + currentQueue
            playTracks(combined, 0)
        }
    }

    fun clearQueueHistory() {
        _uiState.value = _uiState.value.copy(queueHistory = emptyList())
        persistSessionSnapshot(force = true)
    }

    fun togglePlayPause() {
        val player = activeConnectedController() ?: run {
            pendingToggleAfterConnect = true
            connect()
            return
        }
        _uiState.value = _uiState.value.copy(errorMessage = null)
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) {
                player.prepare()
            }
            player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val player = activeConnectedController() ?: return
        val maxDur = _uiState.value.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val clamped = positionMs.coerceIn(0L, maxDur)
        player.seekTo(clamped)
        _uiState.value = _uiState.value.copy(
            positionMs = clamped,
            pendingResumePromptTrackId = null
        )
        persistSessionSnapshot(force = true)
    }

    fun seekRelative(deltaMs: Long) {
        val currentPos = activeConnectedController()?.currentPosition ?: _uiState.value.positionMs
        seekTo(currentPos + deltaMs)
    }

    fun skipNext() {
        val player = activeConnectedController() ?: return
        _uiState.value = _uiState.value.copy(errorMessage = null, loopStartMs = null, loopEndMs = null)
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            player.prepare()
            player.play()
        } else if (_uiState.value.infiniteRadioEnabled && allLibraryTracks.isNotEmpty()) {
            appendInfiniteRadioMixIfNeeded(autoPlayNext = true)
        } else if (player.mediaItemCount > 0) {
            player.seekTo(0, 0L)
            player.prepare()
            player.play()
        }
    }

    fun skipPrevious() {
        val player = activeConnectedController() ?: return
        _uiState.value = _uiState.value.copy(errorMessage = null)
        if (player.currentPosition > 4000L) {
            player.seekTo(0L)
        } else if (player.hasPreviousMediaItem()) {
            _uiState.value = _uiState.value.copy(loopStartMs = null, loopEndMs = null)
            player.seekToPreviousMediaItem()
        } else {
            player.seekTo(0L)
        }
        player.prepare()
        player.play()
    }

    fun toggleShuffle() {
        val next = !_uiState.value.shuffleEnabled
        activeConnectedController()?.shuffleModeEnabled = next
        _uiState.value = _uiState.value.copy(shuffleEnabled = next)
        scope.launch { preferencesRepository.setShuffleEnabled(next) }
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatModeOption.OFF -> RepeatModeOption.ALL
            RepeatModeOption.ALL -> RepeatModeOption.ONE
            RepeatModeOption.ONE -> RepeatModeOption.OFF
        }
        activeConnectedController()?.repeatMode = when (next) {
            RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
            RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
        }
        _uiState.value = _uiState.value.copy(repeatMode = next)
        scope.launch { preferencesRepository.setRepeatMode(next) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.0f) ?: 1.0f
        val currentPitch = _uiState.value.playbackPitch
        activeConnectedController()?.playbackParameters = PlaybackParameters(clamped, currentPitch)
        _uiState.value = _uiState.value.copy(playbackSpeed = clamped)
        scope.launch { preferencesRepository.setPlaybackSpeed(clamped) }
    }

    fun setPlaybackPitch(pitch: Float) {
        val clamped = pitch.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.0f) ?: 1.0f
        val currentSpeed = _uiState.value.playbackSpeed
        activeConnectedController()?.playbackParameters = PlaybackParameters(currentSpeed, clamped)
        _uiState.value = _uiState.value.copy(playbackPitch = clamped)
        scope.launch { preferencesRepository.setPlaybackPitch(clamped) }
    }

    fun setSkipSilenceEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(skipSilenceEnabled = enabled)
        scope.launch { preferencesRepository.setSkipSilenceEnabled(enabled) }
    }

    fun setStereoBalance(balance: Float) {
        val clamped = balance.takeIf { it.isFinite() }?.coerceIn(-1.0f, 1.0f) ?: 0.0f
        stereoBalanceAudioProcessor.setBalance(clamped)
        _uiState.value = _uiState.value.copy(stereoBalance = clamped)
        scope.launch { preferencesRepository.setStereoBalance(clamped) }
    }

    fun setPreampGainDb(gainDb: Float) {
        val clamped = gainDb.takeIf { it.isFinite() }?.coerceIn(-12.0f, 12.0f) ?: 0.0f
        stereoBalanceAudioProcessor.setPreampDb(clamped)
        _uiState.value = _uiState.value.copy(preampGainDb = clamped)
        scope.launch { preferencesRepository.setPreampGainDb(clamped) }
    }

    fun setMonoDownmixEnabled(enabled: Boolean) {
        stereoBalanceAudioProcessor.setMonoDownmix(enabled)
        _uiState.value = _uiState.value.copy(monoDownmixEnabled = enabled)
        scope.launch { preferencesRepository.setMonoDownmixEnabled(enabled) }
    }

    fun setInfiniteRadioEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(infiniteRadioEnabled = enabled)
        scope.launch { preferencesRepository.setInfiniteRadioEnabled(enabled) }
    }

    fun playNext(track: AudioTrack) {
        val player = activeConnectedController() ?: run {
            playTracks(listOf(track), 0)
            return
        }
        if (player.mediaItemCount == 0) {
            playTracks(listOf(track), 0)
            return
        }
        val insertIndex = (player.currentMediaItemIndex + 1).coerceAtMost(player.mediaItemCount)
        player.addMediaItem(insertIndex, track.toMediaItem())
        val currentQueue = _uiState.value.queue.toMutableList()
        currentQueue.add(insertIndex.coerceAtMost(currentQueue.size), track)
        _uiState.value = _uiState.value.copy(queue = currentQueue)
        persistSessionSnapshot(force = true)
    }

    fun playNextBatch(tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) return
        val player = activeConnectedController() ?: run {
            playTracks(tracks, 0)
            return
        }
        if (player.mediaItemCount == 0) {
            playTracks(tracks, 0)
            return
        }
        val insertIndex = (player.currentMediaItemIndex + 1).coerceAtMost(player.mediaItemCount)
        player.addMediaItems(insertIndex, tracks.map { it.toMediaItem() })
        syncFromPlayer()
        persistSessionSnapshot(force = true)
    }

    fun addToQueue(track: AudioTrack) {
        val player = activeConnectedController() ?: run {
            playTracks(listOf(track), 0)
            return
        }
        if (player.mediaItemCount == 0) {
            playTracks(listOf(track), 0)
            return
        }
        player.addMediaItem(track.toMediaItem())
        _uiState.value = _uiState.value.copy(queue = _uiState.value.queue + track)
        persistSessionSnapshot(force = true)
    }

    fun addTracksToQueue(tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) return
        val player = activeConnectedController() ?: run {
            playTracks(tracks, 0)
            return
        }
        if (player.mediaItemCount == 0) {
            playTracks(tracks, 0)
            return
        }
        player.addMediaItems(tracks.map { it.toMediaItem() })
        syncFromPlayer()
        persistSessionSnapshot(force = true)
    }

    fun jumpToQueueIndex(index: Int) {
        val player = activeConnectedController() ?: return
        if (index in 0 until player.mediaItemCount) {
            _uiState.value = _uiState.value.copy(errorMessage = null, loopStartMs = null, loopEndMs = null)
            player.seekTo(index, 0L)
            player.prepare()
            player.play()
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val player = activeConnectedController() ?: return
        if (fromIndex == toIndex) return
        if (fromIndex !in 0 until player.mediaItemCount || toIndex !in 0 until player.mediaItemCount) return
        player.moveMediaItem(fromIndex, toIndex)
        syncFromPlayer()
        persistSessionSnapshot(force = true)
    }

    fun removeFromQueue(index: Int) {
        val player = activeConnectedController() ?: return
        if (index in 0 until player.mediaItemCount) {
            player.removeMediaItem(index)
            val updated = _uiState.value.queue.toMutableList()
            if (index in updated.indices) {
                updated.removeAt(index)
                _uiState.value = _uiState.value.copy(queue = updated)
            }
            syncFromPlayer()
            persistSessionSnapshot(force = true)
        }
    }

    fun togglePinQueueTrack(trackId: String) {
        if (trackId.isBlank()) return
        val current = _uiState.value.pinnedTrackIds
        val updated = if (current.contains(trackId)) current - trackId else current + trackId
        _uiState.value = _uiState.value.copy(pinnedTrackIds = updated)
    }

    fun moveQueueItemToPlayNext(index: Int) {
        val player = activeConnectedController() ?: return
        val count = player.mediaItemCount
        if (index !in 0 until count) return
        val cur = player.currentMediaItemIndex
        if (cur < 0) {
            moveQueueItem(index, 0)
            return
        }
        if (index == cur) return
        val targetIndex = if (index > cur) (cur + 1).coerceAtMost(count - 1) else cur
        if (index != targetIndex) {
            moveQueueItem(index, targetIndex)
        }
    }

    fun moveQueueItemToEnd(index: Int) {
        val player = activeConnectedController() ?: return
        val last = player.mediaItemCount - 1
        if (index in 0 until last) {
            moveQueueItem(index, last)
        }
    }

    fun clearUnpinnedQueue() {
        val player = activeConnectedController() ?: return
        val curIdx = player.currentMediaItemIndex
        val pinned = _uiState.value.pinnedTrackIds
        var removedAny = false
        for (i in player.mediaItemCount - 1 downTo 0) {
            val mediaId = player.getMediaItemAt(i).mediaId
            if (i != curIdx && !pinned.contains(mediaId)) {
                player.removeMediaItem(i)
                removedAny = true
            }
        }
        if (removedAny) {
            syncFromPlayer()
            persistSessionSnapshot(force = true)
        }
    }

    fun clearQueue() {
        val player = activeConnectedController() ?: return
        player.stop()
        player.clearMediaItems()
        stopPositionTicker()
        lastActiveMediaId = null
        _uiState.value = _uiState.value.copy(
            queue = emptyList(),
            currentIndex = -1,
            currentTrack = null,
            isPlaying = false,
            positionMs = 0L,
            durationMs = 0L,
            loopStartMs = null,
            loopEndMs = null,
            errorMessage = null,
            pinnedTrackIds = emptySet()
        )
        persistSessionSnapshot(force = true)
    }

    fun restoreQueueSnapshot(
        tracks: List<AudioTrack>,
        index: Int,
        positionMs: Long,
        shouldPlay: Boolean,
        pinnedTrackIds: Set<String> = _uiState.value.pinnedTrackIds
    ) {
        if (tracks.isEmpty()) return
        val player = activeConnectedController() ?: return
        val safeIndex = index.coerceIn(0, tracks.lastIndex)
        val current = tracks[safeIndex]
        val clampedPos = positionMs.coerceIn(0L, current.durationMs.coerceAtLeast(0L))
        lastActiveMediaId = current.id
        player.setMediaItems(tracks.map { it.toMediaItem() }, safeIndex, clampedPos)
        player.prepare()
        if (shouldPlay) {
            player.play()
        }
        _uiState.value = _uiState.value.copy(
            queue = tracks,
            currentIndex = safeIndex,
            currentTrack = current,
            isPlaying = shouldPlay,
            positionMs = clampedPos,
            durationMs = current.durationMs,
            pinnedTrackIds = pinnedTrackIds,
            errorMessage = null
        )
        persistSessionSnapshot(force = true)
    }

    fun reinsertQueueTrack(
        track: AudioTrack,
        targetIndex: Int,
        wasPinned: Boolean = false
    ) {
        val player = activeConnectedController()
        if (player == null || player.mediaItemCount == 0) {
            val current = _uiState.value
            val updated = current.queue.toMutableList()
            val insertAt = targetIndex.coerceIn(0, updated.size)
            updated.add(insertAt, track)
            val updatedPinned = if (wasPinned) current.pinnedTrackIds + track.id else current.pinnedTrackIds
            _uiState.value = current.copy(
                queue = updated,
                pinnedTrackIds = updatedPinned
            )
            return
        }
        val insertAt = targetIndex.coerceIn(0, player.mediaItemCount)
        player.addMediaItem(insertAt, track.toMediaItem())
        if (wasPinned) {
            _uiState.value = _uiState.value.copy(
                pinnedTrackIds = _uiState.value.pinnedTrackIds + track.id
            )
        }
        syncFromPlayer()
        persistSessionSnapshot(force = true)
    }

    fun startSleepTimerMinutes(minutes: Int, fadeOutEnabled: Boolean = _uiState.value.sleepTimer.fadeOutEnabled) {
        sleepTimerJob?.cancel()
        controller?.volume = 1f
        val totalMs = minutes * 60_000L
        val autoBookmark = _uiState.value.sleepTimer.autoBookmarkOnSleep
        _uiState.value = _uiState.value.copy(
            sleepTimer = SleepTimerState(
                remainingMs = totalMs,
                stopAfterCurrentTrack = false,
                fadeOutEnabled = fadeOutEnabled,
                autoBookmarkOnSleep = autoBookmark
            )
        )
        sleepTimerJob = scope.launch {
            var remaining = totalMs
            val fadeWindowMs = 15_000L
            while (remaining > 0L) {
                delay(500L)
                remaining = (remaining - 500L).coerceAtLeast(0L)
                if (fadeOutEnabled && remaining in 1L..fadeWindowMs) {
                    val ratio = (remaining.toFloat() / fadeWindowMs.toFloat()).coerceIn(0.05f, 1f)
                    controller?.volume = ratio
                } else {
                    controller?.volume = 1f
                }
                _uiState.value = _uiState.value.copy(
                    sleepTimer = SleepTimerState(
                        remainingMs = remaining,
                        stopAfterCurrentTrack = false,
                        fadeOutEnabled = fadeOutEnabled,
                        autoBookmarkOnSleep = _uiState.value.sleepTimer.autoBookmarkOnSleep
                    )
                )
            }
            if (_uiState.value.sleepTimer.autoBookmarkOnSleep) {
                val curTrack = _uiState.value.currentTrack
                if (curTrack != null) {
                    val posMs = controller?.currentPosition?.coerceAtLeast(0L) ?: _uiState.value.positionMs
                    libraryRepository.addTrackBookmark(curTrack.id, posMs, "Sleep Timer")
                }
            }
            controller?.pause()
            controller?.volume = 1f
            _uiState.value = _uiState.value.copy(
                sleepTimer = SleepTimerState(
                    fadeOutEnabled = fadeOutEnabled,
                    autoBookmarkOnSleep = _uiState.value.sleepTimer.autoBookmarkOnSleep
                )
            )
        }
    }

    fun startSleepAfterCurrentTrack() {
        sleepTimerJob?.cancel()
        controller?.volume = 1f
        _uiState.value = _uiState.value.copy(
            sleepTimer = SleepTimerState(
                remainingMs = 0L,
                stopAfterCurrentTrack = true,
                fadeOutEnabled = _uiState.value.sleepTimer.fadeOutEnabled,
                autoBookmarkOnSleep = _uiState.value.sleepTimer.autoBookmarkOnSleep
            )
        )
    }

    fun setSleepTimerFadeOut(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(
            sleepTimer = _uiState.value.sleepTimer.copy(fadeOutEnabled = enabled)
        )
        scope.launch { preferencesRepository.setSleepTimerFadeOut(enabled) }
    }

    fun setSleepTimerAutoBookmark(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(
            sleepTimer = _uiState.value.sleepTimer.copy(autoBookmarkOnSleep = enabled)
        )
        scope.launch { preferencesRepository.setSleepTimerAutoBookmark(enabled) }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        controller?.volume = 1f
        _uiState.value = _uiState.value.copy(
            sleepTimer = SleepTimerState(
                fadeOutEnabled = _uiState.value.sleepTimer.fadeOutEnabled,
                autoBookmarkOnSleep = _uiState.value.sleepTimer.autoBookmarkOnSleep
            )
        )
    }

    private fun appendInfiniteRadioMixIfNeeded(autoPlayNext: Boolean) {
        if (isExtendingRadioQueue) return
        val player = controller ?: return
        val seed = _uiState.value.currentTrack ?: _uiState.value.queue.lastOrNull()
        val additions = RadioMixGenerator.buildContinuation(
            seedTrack = seed,
            currentQueue = _uiState.value.queue,
            library = allLibraryTracks,
            limit = 10
        )
        if (additions.isEmpty()) return
        isExtendingRadioQueue = true
        try {
            val prevCount = player.mediaItemCount
            player.addMediaItems(additions.map { it.toMediaItem() })
            if (autoPlayNext && prevCount in 0 until player.mediaItemCount) {
                player.seekTo(prevCount, 0L)
                player.prepare()
                player.play()
            }
            syncFromPlayer()
            persistSessionSnapshot(force = true)
        } finally {
            isExtendingRadioQueue = false
        }
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        lastTickWallMs = System.currentTimeMillis()
        positionTickerJob = scope.launch {
            var meterTicks = 0
            while (true) {
                val player = controller
                if (player != null && player.isPlaying) {
                    val now = System.currentTimeMillis()
                    if (lastTickWallMs > 0L) {
                        val delta = (now - lastTickWallMs).coerceIn(0L, 2000L)
                        accumulatedListeningMs += delta
                        if (accumulatedListeningMs >= 10_000L) {
                            flushAccumulatedListeningStats()
                        }
                    }
                    lastTickWallMs = now

                    _liveAudioMeter.value = stereoBalanceAudioProcessor.getMeterSnapshot()
                    meterTicks++
                    if (meterTicks % 3 == 0) {
                        val dur = player.duration.takeIf { it > 0L }
                            ?: _uiState.value.currentTrack?.durationMs
                            ?: 0L
                        var pos = player.currentPosition.coerceAtLeast(0L)
                        val startMs = _uiState.value.loopStartMs
                        val endMs = _uiState.value.loopEndMs
                        if (AbLoopCoordinator.shouldWrapToLoopStart(pos, startMs, endMs) && startMs != null) {
                            player.seekTo(startMs)
                            pos = startMs
                        }
                        if (_uiState.value.infiniteRadioEnabled &&
                            _uiState.value.repeatMode == RepeatModeOption.OFF &&
                            !player.hasNextMediaItem() &&
                            dur > 10_000L &&
                            (dur - pos) in 100L..4500L
                        ) {
                            appendInfiniteRadioMixIfNeeded(autoPlayNext = false)
                        }
                        _uiState.value = _uiState.value.copy(
                            positionMs = pos,
                            durationMs = dur
                        )
                        if (meterTicks % 45 == 0) {
                            persistLongTrackResumePosition(_uiState.value.currentTrack, pos, dur)
                        }
                        persistSessionSnapshot(force = false)
                    }
                }
                delay(70L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    fun restoreSavedSessionIfIdle(autoPlayAfterRestore: Boolean = false) {
        if (isRestoringSession) return
        val initialPlayer = activeConnectedController() ?: return
        if (initialPlayer.mediaItemCount > 0 || pendingPlayRequest != null) return
        isRestoringSession = true
        scope.launch {
            try {
                val snapshot = preferencesRepository.getSavedPlaybackSession()
                val (roomQueueIds, roomHistoryIds) = libraryRepository.getSessionQueueSnapshot()
                val effectiveQueueIds = if (roomQueueIds.isNotEmpty()) roomQueueIds else snapshot.queueTrackIds
                val effectiveHistoryIds = if (roomHistoryIds.isNotEmpty()) roomHistoryIds else snapshot.queueHistoryIds
                if (effectiveQueueIds.isEmpty()) return@launch
                val availableTracks = libraryRepository.allTracks.first()
                if (availableTracks.isEmpty()) return@launch
                val livePlayer = activeConnectedController() ?: return@launch
                if (livePlayer.mediaItemCount > 0 || pendingPlayRequest != null || livePlayer.isPlaying) {
                    return@launch
                }
                hasAttemptedSessionRestore = true
                val byId = availableTracks.associateBy { it.id }
                val restoredQueue = effectiveQueueIds.mapNotNull { byId[it] }
                if (restoredQueue.isEmpty()) return@launch

                val safeIndex = snapshot.currentIndex.coerceIn(0, restoredQueue.lastIndex)
                val currentTrack = restoredQueue[safeIndex]
                val clampedPos = snapshot.positionMs.coerceIn(0L, currentTrack.durationMs.coerceAtLeast(0L))
                lastActiveMediaId = currentTrack.id

                livePlayer.setMediaItems(restoredQueue.map { it.toMediaItem() }, safeIndex, clampedPos)
                livePlayer.prepare()
                if (autoPlayAfterRestore) {
                    livePlayer.play()
                }
                val restoredHistory = effectiveHistoryIds.mapNotNull { byId[it] }
                _uiState.value = _uiState.value.copy(
                    queue = restoredQueue,
                    currentIndex = safeIndex,
                    currentTrack = currentTrack,
                    queueHistory = restoredHistory,
                    isPlaying = autoPlayAfterRestore && livePlayer.isPlaying,
                    positionMs = clampedPos,
                    durationMs = currentTrack.durationMs,
                    loopStartMs = null,
                    loopEndMs = null,
                    errorMessage = null
                )
                resolveMissingArtworkForCurrent(currentTrack)
                SonicBloomWidgetProvider.updateWidgets(
                    context = context,
                    title = currentTrack.title,
                    artist = currentTrack.artist,
                    artUri = currentTrack.albumArtUri,
                    isPlaying = autoPlayAfterRestore,
                    isFavorite = currentTrack.isFavorite,
                    positionMs = clampedPos,
                    durationMs = currentTrack.durationMs
                )
            } finally {
                isRestoringSession = false
            }
        }
    }

    private fun syncFromPlayer() {
        val player = controller ?: return
        val index = player.currentMediaItemIndex
        val mediaItem = player.currentMediaItem
        val resolvedQueue = if (player.mediaItemCount > 0) {
            (0 until player.mediaItemCount).mapNotNull { i ->
                val item = player.getMediaItemAt(i)
                val base = trackLookupById[item.mediaId] ?: _uiState.value.queue.find { it.id == item.mediaId }
                if (base != null && base.albumArtUri == null && resolvedArtByTrackId[base.id] != null) {
                    base.copy(albumArtUri = resolvedArtByTrackId[base.id])
                } else base
            }
        } else {
            emptyList()
        }
        val currentTrack = mediaItem?.let { item ->
            val base = trackLookupById[item.mediaId] ?: resolvedQueue.find { it.id == item.mediaId }
            if (base != null && base.albumArtUri == null && resolvedArtByTrackId[base.id] != null) {
                base.copy(albumArtUri = resolvedArtByTrackId[base.id])
            } else base
        }
        val dur = player.duration.takeIf { it > 0L } ?: currentTrack?.durationMs ?: 0L

        val posMs = player.currentPosition.coerceAtLeast(0L)
        _uiState.value = _uiState.value.copy(
            queue = resolvedQueue,
            currentIndex = index,
            currentTrack = currentTrack,
            isPlaying = player.isPlaying,
            positionMs = posMs,
            durationMs = dur
        )
        if (currentTrack != null) {
            resolveMissingArtworkForCurrent(currentTrack)
        }
        SonicBloomWidgetProvider.updateWidgets(
            context = context,
            title = currentTrack?.title,
            artist = currentTrack?.artist,
            artUri = currentTrack?.albumArtUri,
            isPlaying = player.isPlaying,
            isFavorite = currentTrack?.isFavorite == true,
            positionMs = posMs,
            durationMs = dur
        )
    }

    private fun resolveMissingArtworkForCurrent(track: AudioTrack) {
        if (track.albumArtUri != null || resolvedArtByTrackId.containsKey(track.id)) return
        scope.launch {
            val resolved = libraryRepository.resolveEmbeddedArtworkIfMissing(track)
            resolvedArtByTrackId[track.id] = resolved
            if (resolved != null) {
                val updatedQueue = _uiState.value.queue.map {
                    if (it.id == track.id && it.albumArtUri == null) it.copy(albumArtUri = resolved) else it
                }
                val current = _uiState.value.currentTrack
                val updatedCurrent = if (current?.id == track.id && current.albumArtUri == null) {
                    current.copy(albumArtUri = resolved)
                } else current
                _uiState.value = _uiState.value.copy(
                    queue = updatedQueue,
                    currentTrack = updatedCurrent
                )
                if (updatedCurrent?.id == track.id) {
                    val snapshot = _uiState.value
                    SonicBloomWidgetProvider.updateWidgets(
                        context = context,
                        title = updatedCurrent.title,
                        artist = updatedCurrent.artist,
                        artUri = resolved,
                        isPlaying = snapshot.isPlaying,
                        isFavorite = updatedCurrent.isFavorite,
                        positionMs = snapshot.positionMs,
                        durationMs = snapshot.durationMs
                    )
                }
            }
        }
    }

    private fun persistSessionSnapshot(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - lastSessionSaveElapsedMs < 4000L) return
        lastSessionSaveElapsedMs = now

        val state = _uiState.value
        val ids = state.queue.map { it.id }
        val idx = state.currentIndex.coerceAtLeast(0)
        val pos = controller?.currentPosition?.coerceAtLeast(0L) ?: state.positionMs
        val cur = state.currentTrack
        val historyIds = state.queueHistory.map { it.id }
        scope.launch {
            libraryRepository.saveSessionQueue(
                queueTrackIds = ids,
                historyTrackIds = historyIds
            )
            preferencesRepository.savePlaybackSession(
                queueTrackIds = emptyList(),
                currentIndex = idx,
                positionMs = pos,
                lastTrackTitle = cur?.title.orEmpty(),
                lastTrackArtist = cur?.artist.orEmpty(),
                lastTrackArtUri = cur?.albumArtUri,
                isPlaying = state.isPlaying,
                queueHistoryIds = emptyList()
            )
        }
    }

    private fun recordCurrentTrackPlay(explicitTrack: AudioTrack? = null) {
        val track = explicitTrack ?: _uiState.value.currentTrack ?: return
        if (track.id == lastRecordedTrackId) return
        lastRecordedTrackId = track.id
        scope.launch {
            libraryRepository.recordPlayback(track.id)
            libraryRepository.recordDailyListening(0L, incrementPlay = true)
        }
    }

    private fun flushAccumulatedListeningStats() {
        val delta = accumulatedListeningMs
        if (delta <= 0L) return
        accumulatedListeningMs = 0L
        scope.launch {
            libraryRepository.recordDailyListening(delta, incrementPlay = false)
        }
    }

    private fun pushTrackToHistory(track: AudioTrack) {
        val current = _uiState.value.queueHistory
        if (current.firstOrNull()?.id == track.id) return
        val updated = (listOf(track) + current.filterNot { it.id == track.id }).take(30)
        _uiState.value = _uiState.value.copy(queueHistory = updated)
        persistSessionSnapshot(force = true)
    }

    private fun persistLongTrackResumePosition(
        track: AudioTrack?,
        positionMs: Long,
        durationMs: Long
    ) {
        if (track == null || durationMs < LONG_TRACK_THRESHOLD_MS) return
        val saveValue = when {
            positionMs >= durationMs - 15_000L -> 0L
            positionMs > 10_000L -> positionMs
            else -> return
        }
        scope.launch {
            libraryRepository.saveTrackResumePosition(track.id, saveValue)
        }
    }

    private fun registerAudioRouteObserver() {
        if (audioDeviceCallbackRegistered) return
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            audioManager = am
            am.registerAudioDeviceCallback(routeCallback, Handler(Looper.getMainLooper()))
            audioDeviceCallbackRegistered = true
        }
    }

    fun refreshActiveAudioRoute(allowAutoSwitch: Boolean) {
        val devices = runCatching { audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull()
        val info = resolveOutputRoute(devices)
        val prevRoute = _uiState.value.activeRouteInfo.route
        _uiState.value = _uiState.value.copy(activeRouteInfo = info)
        audioEffectManager?.setActiveOutputRoute(info.route)

        if (allowAutoSwitch && prevRoute != info.route) {
            scope.launch {
                val prefs = preferencesRepository.preferences.first()
                if (!prefs.autoSwitchDeviceEq) return@launch
                val saved = libraryRepository.getDeviceEqProfile(info.route) ?: return@launch
                applyDeviceEqProfile(saved)
            }
        }
    }

    fun applyDeviceEqProfile(profile: DeviceEqProfile) {
        stereoBalanceAudioProcessor.setDspBandLevelsMb(profile.dspBandLevelsMb)
        stereoBalanceAudioProcessor.setStereoWidth(profile.stereoWidth)
        stereoBalanceAudioProcessor.setPreampDb(profile.preampDb)
        stereoBalanceAudioProcessor.setMonoDownmix(profile.monoDownmix)
        audioEffectManager?.applyDeviceProfile(profile)
        _uiState.value = _uiState.value.copy(
            preampGainDb = profile.preampDb,
            monoDownmixEnabled = profile.monoDownmix
        )
        scope.launch {
            preferencesRepository.setDspBandLevelsMb(profile.dspBandLevelsMb)
            preferencesRepository.setStereoWidth(profile.stereoWidth)
            preferencesRepository.setPreampGainDb(profile.preampDb)
            preferencesRepository.setMonoDownmixEnabled(profile.monoDownmix)
            val eqState = audioEffectManager?.state?.value
            if (eqState != null) {
                preferencesRepository.setEqSettings(
                    enabled = eqState.isEnabled,
                    presetName = eqState.activePreset,
                    bassBoostStrength = profile.bassBoostStrength,
                    virtualizerStrength = profile.virtualizerStrength
                )
            }
        }
    }

    private fun AudioTrack.toMediaItem(): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
        runCatching { albumArtUri?.takeIf { it.isNotBlank() }?.let(Uri::parse) }.getOrNull()?.let { art ->
            metadataBuilder.setArtworkUri(art)
        }
        val mediaUri = runCatching { contentUri.takeIf { it.isNotBlank() }?.let(Uri::parse) }.getOrNull() ?: Uri.EMPTY
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(mediaUri)
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    fun release() {
        stopPositionTicker()
        sleepTimerJob?.cancel()
        flushAccumulatedListeningStats()
        if (audioDeviceCallbackRegistered) {
            runCatching { audioManager?.unregisterAudioDeviceCallback(routeCallback) }
            audioDeviceCallbackRegistered = false
        }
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
            return if (saved in 10_001L until (track.durationMs - 15_000L).coerceAtLeast(10_002L)) {
                saved
            } else {
                0L
            }
        }

        fun resolveOutputRoute(devices: Array<out AudioDeviceInfo>?): DeviceRouteInfo {
            if (devices.isNullOrEmpty()) return DeviceRouteInfo()
            val sinks = devices.filter { it.isSink }

            val btDevice = sinks.firstOrNull { device ->
                device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
            }
            if (btDevice != null) {
                val label = btDevice.productName?.toString()?.trim()?.takeIf { it.isNotBlank() }
                    ?: AudioOutputRoute.BLUETOOTH.displayName
                return DeviceRouteInfo(AudioOutputRoute.BLUETOOTH, label)
            }

            val wiredDevice = sinks.firstOrNull { device ->
                device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        device.type == AudioDeviceInfo.TYPE_USB_HEADSET) ||
                    device.type == AudioDeviceInfo.TYPE_USB_DEVICE
            }
            if (wiredDevice != null) {
                val label = wiredDevice.productName?.toString()?.trim()?.takeIf { it.isNotBlank() }
                    ?: AudioOutputRoute.WIRED.displayName
                return DeviceRouteInfo(AudioOutputRoute.WIRED, label)
            }

            return DeviceRouteInfo(AudioOutputRoute.SPEAKER, AudioOutputRoute.SPEAKER.displayName)
        }
    }
}
