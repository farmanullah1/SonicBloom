package com.example.playback

import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.example.data.local.PreferencesRepository
import com.example.data.model.AudioTrack
import com.example.data.model.RepeatModeOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Handles direct transport controls, A-B loop bounds/nudging, and DSP parameter setters
 * extracted from [PlaybackController] to keep the controller concise and focused.
 */
internal class PlaybackTransportDelegate(
    private val scope: CoroutineScope,
    private val preferencesRepository: PreferencesRepository,
    private val stereoBalanceAudioProcessor: StereoBalanceAudioProcessor,
    private val activePlayerProvider: () -> MediaController?,
    private val rawControllerProvider: () -> MediaController?,
    private val stateProvider: () -> PlaybackUiState,
    private val updateState: ((PlaybackUiState) -> PlaybackUiState) -> Unit,
    private val allLibraryTracksProvider: () -> List<AudioTrack>,
    private val startPositionTicker: () -> Unit,
    private val persistSessionSnapshot: (Boolean) -> Unit,
    private val appendInfiniteRadio: (Boolean) -> Unit,
    private val onRequestConnectWithToggle: () -> Unit
) {
    fun onAbLoopClick(): String? {
        val state = stateProvider()
        val curPos = rawControllerProvider()?.currentPosition?.coerceAtLeast(0L) ?: state.positionMs
        val dur = state.durationMs.takeIf { it > 0L } ?: state.currentTrack?.durationMs ?: 0L
        if (dur <= AbLoopCoordinator.MIN_SPAN_MS) return null
        val wasWaitingB = state.loopStartMs != null && state.loopEndMs == null
        val (nextA, nextB) = AbLoopCoordinator.nextLoopBounds(state.loopStartMs, state.loopEndMs, curPos, dur)
        if (wasWaitingB && nextB == null) return "Move at least 0.5s away from point A before setting point B."
        updateState { it.copy(loopStartMs = nextA, loopEndMs = nextB) }
        if (nextA != null && nextB != null) {
            seekTo(nextA)
            if (rawControllerProvider()?.isPlaying == true) startPositionTicker()
        }
        return null
    }

    fun clearAbLoop() = updateState { it.copy(loopStartMs = null, loopEndMs = null) }

    fun setAbLoopRange(startMs: Long, endMs: Long) {
        val state = stateProvider()
        val dur = state.durationMs.takeIf { it > 0L } ?: state.currentTrack?.durationMs ?: 0L
        val safeStart = startMs.coerceAtLeast(0L)
        val safeEnd = if (dur > 0L) endMs.coerceAtMost(dur) else endMs
        if (safeEnd - safeStart < AbLoopCoordinator.MIN_SPAN_MS) return
        updateState { it.copy(loopStartMs = safeStart, loopEndMs = safeEnd) }
        if (rawControllerProvider()?.isPlaying == true) startPositionTicker()
    }

    fun nudgeAbLoopStart(deltaMs: Long) {
        val state = stateProvider()
        val curStart = state.loopStartMs ?: return
        val curEnd = state.loopEndMs
        val dur = state.durationMs.takeIf { it > 0L } ?: state.currentTrack?.durationMs ?: Long.MAX_VALUE
        val maxStart = if (curEnd != null) (curEnd - AbLoopCoordinator.MIN_SPAN_MS) else dur
        val nextStart = (curStart + deltaMs).coerceIn(0L, maxStart.coerceAtLeast(0L))
        updateState { it.copy(loopStartMs = nextStart) }
    }

    fun nudgeAbLoopEnd(deltaMs: Long) {
        val state = stateProvider()
        val curStart = state.loopStartMs ?: return
        val curEnd = state.loopEndMs ?: return
        val dur = state.durationMs.takeIf { it > 0L } ?: state.currentTrack?.durationMs ?: Long.MAX_VALUE
        val minEnd = curStart + AbLoopCoordinator.MIN_SPAN_MS
        val nextEnd = (curEnd + deltaMs).coerceIn(minEnd, dur.coerceAtLeast(minEnd))
        updateState { it.copy(loopEndMs = nextEnd) }
    }

    fun togglePlayPause() {
        val player = activePlayerProvider() ?: run {
            onRequestConnectWithToggle()
            return
        }
        updateState { it.copy(errorMessage = null) }
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) player.prepare()
            player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val player = activePlayerProvider() ?: return
        val maxDur = stateProvider().durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val clamped = positionMs.coerceIn(0L, maxDur)
        player.seekTo(clamped)
        updateState { it.copy(positionMs = clamped, pendingResumePromptTrackId = null) }
        persistSessionSnapshot(true)
    }

    fun seekRelative(deltaMs: Long) =
        seekTo((activePlayerProvider()?.currentPosition ?: stateProvider().positionMs) + deltaMs)

    fun skipNext() {
        val player = activePlayerProvider() ?: return
        updateState { it.copy(errorMessage = null, loopStartMs = null, loopEndMs = null) }
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem(); player.prepare(); player.play()
        } else if (stateProvider().infiniteRadioEnabled && allLibraryTracksProvider().isNotEmpty()) {
            appendInfiniteRadio(true)
        } else if (player.mediaItemCount > 0) {
            player.seekTo(0, 0L); player.prepare(); player.play()
        }
    }

    fun skipPrevious() {
        val player = activePlayerProvider() ?: return
        updateState { it.copy(errorMessage = null) }
        if (player.currentPosition > 4000L) {
            player.seekTo(0L)
        } else if (player.hasPreviousMediaItem()) {
            updateState { it.copy(loopStartMs = null, loopEndMs = null) }
            player.seekToPreviousMediaItem()
        } else {
            player.seekTo(0L)
        }
        player.prepare(); player.play()
    }

    fun toggleShuffle() {
        val next = !stateProvider().shuffleEnabled
        activePlayerProvider()?.shuffleModeEnabled = next
        updateState { it.copy(shuffleEnabled = next) }
        scope.launch { preferencesRepository.setShuffleEnabled(next) }
    }

    fun cycleRepeatMode() {
        val next = when (stateProvider().repeatMode) {
            RepeatModeOption.OFF -> RepeatModeOption.ALL
            RepeatModeOption.ALL -> RepeatModeOption.ONE
            RepeatModeOption.ONE -> RepeatModeOption.OFF
        }
        activePlayerProvider()?.repeatMode = when (next) {
            RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
            RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
        }
        updateState { it.copy(repeatMode = next) }
        scope.launch { preferencesRepository.setRepeatMode(next) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.0f) ?: 1.0f
        activePlayerProvider()?.playbackParameters = PlaybackParameters(clamped, stateProvider().playbackPitch)
        updateState { it.copy(playbackSpeed = clamped) }
        scope.launch { preferencesRepository.setPlaybackSpeed(clamped) }
    }

    fun setPlaybackPitch(pitch: Float) {
        val clamped = pitch.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.0f) ?: 1.0f
        activePlayerProvider()?.playbackParameters = PlaybackParameters(stateProvider().playbackSpeed, clamped)
        updateState { it.copy(playbackPitch = clamped) }
        scope.launch { preferencesRepository.setPlaybackPitch(clamped) }
    }

    fun setSkipSilenceEnabled(enabled: Boolean) {
        updateState { it.copy(skipSilenceEnabled = enabled) }
        scope.launch { preferencesRepository.setSkipSilenceEnabled(enabled) }
    }

    fun setStereoBalance(balance: Float) {
        val clamped = balance.takeIf { it.isFinite() }?.coerceIn(-1.0f, 1.0f) ?: 0.0f
        stereoBalanceAudioProcessor.setBalance(clamped)
        updateState { it.copy(stereoBalance = clamped) }
        scope.launch { preferencesRepository.setStereoBalance(clamped) }
    }

    fun setPreampGainDb(gainDb: Float) {
        val clamped = gainDb.takeIf { it.isFinite() }?.coerceIn(-12.0f, 12.0f) ?: 0.0f
        stereoBalanceAudioProcessor.setPreampDb(clamped)
        updateState { it.copy(preampGainDb = clamped) }
        scope.launch { preferencesRepository.setPreampGainDb(clamped) }
    }

    fun setMonoDownmixEnabled(enabled: Boolean) {
        stereoBalanceAudioProcessor.setMonoDownmix(enabled)
        updateState { it.copy(monoDownmixEnabled = enabled) }
        scope.launch { preferencesRepository.setMonoDownmixEnabled(enabled) }
    }

    fun setInfiniteRadioEnabled(enabled: Boolean) {
        updateState { it.copy(infiniteRadioEnabled = enabled) }
        scope.launch { preferencesRepository.setInfiniteRadioEnabled(enabled) }
    }
}
