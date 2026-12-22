package com.example.playback

import androidx.media3.session.MediaController
import com.example.data.local.PreferencesRepository
import com.example.data.model.SleepTimerState
import com.example.data.repository.MusicLibraryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class SleepTimerCoordinator(
    private val scope: CoroutineScope,
    private val controllerProvider: () -> MediaController?,
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val stateProvider: () -> PlaybackUiState,
    private val updateState: ((PlaybackUiState) -> PlaybackUiState) -> Unit
) {
    private var sleepTimerJob: Job? = null

    fun startMinutes(minutes: Int, fadeOutEnabled: Boolean = stateProvider().sleepTimer.fadeOutEnabled) {
        sleepTimerJob?.cancel()
        controllerProvider()?.volume = 1f
        val totalMs = minutes * 60_000L
        val autoBookmark = stateProvider().sleepTimer.autoBookmarkOnSleep
        updateState {
            it.copy(
                sleepTimer = SleepTimerState(
                    remainingMs = totalMs,
                    stopAfterCurrentTrack = false,
                    fadeOutEnabled = fadeOutEnabled,
                    autoBookmarkOnSleep = autoBookmark
                )
            )
        }
        sleepTimerJob = scope.launch {
            var remaining = totalMs
            val fadeWindowMs = 15_000L
            while (remaining > 0L) {
                delay(500L)
                remaining = (remaining - 500L).coerceAtLeast(0L)
                val player = controllerProvider()
                if (fadeOutEnabled && remaining in 1L..fadeWindowMs) {
                    val ratio = (remaining.toFloat() / fadeWindowMs.toFloat()).coerceIn(0.05f, 1f)
                    player?.volume = ratio
                } else {
                    player?.volume = 1f
                }
                updateState { current ->
                    current.copy(
                        sleepTimer = SleepTimerState(
                            remainingMs = remaining,
                            stopAfterCurrentTrack = false,
                            fadeOutEnabled = fadeOutEnabled,
                            autoBookmarkOnSleep = current.sleepTimer.autoBookmarkOnSleep
                        )
                    )
                }
            }
            val current = stateProvider()
            if (current.sleepTimer.autoBookmarkOnSleep) {
                val curTrack = current.currentTrack
                if (curTrack != null) {
                    val posMs = controllerProvider()?.currentPosition?.coerceAtLeast(0L) ?: current.positionMs
                    libraryRepository.addTrackBookmark(curTrack.id, posMs, "Sleep Timer")
                }
            }
            controllerProvider()?.pause()
            controllerProvider()?.volume = 1f
            updateState { state ->
                state.copy(
                    sleepTimer = SleepTimerState(
                        fadeOutEnabled = fadeOutEnabled,
                        autoBookmarkOnSleep = state.sleepTimer.autoBookmarkOnSleep
                    )
                )
            }
        }
    }

    fun startAfterCurrentTrack() {
        sleepTimerJob?.cancel()
        controllerProvider()?.volume = 1f
        updateState { current ->
            current.copy(
                sleepTimer = SleepTimerState(
                    remainingMs = 0L,
                    stopAfterCurrentTrack = true,
                    fadeOutEnabled = current.sleepTimer.fadeOutEnabled,
                    autoBookmarkOnSleep = current.sleepTimer.autoBookmarkOnSleep
                )
            )
        }
    }

    fun setFadeOut(enabled: Boolean) {
        updateState { it.copy(sleepTimer = it.sleepTimer.copy(fadeOutEnabled = enabled)) }
        scope.launch { preferencesRepository.setSleepTimerFadeOut(enabled) }
    }

    fun setAutoBookmark(enabled: Boolean) {
        updateState { it.copy(sleepTimer = it.sleepTimer.copy(autoBookmarkOnSleep = enabled)) }
        scope.launch { preferencesRepository.setSleepTimerAutoBookmark(enabled) }
    }

    fun cancel() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        controllerProvider()?.volume = 1f
        updateState { current ->
            current.copy(
                sleepTimer = SleepTimerState(
                    fadeOutEnabled = current.sleepTimer.fadeOutEnabled,
                    autoBookmarkOnSleep = current.sleepTimer.autoBookmarkOnSleep
                )
            )
        }
    }

    fun handleAutoTransitionIfArmed() {
        val current = stateProvider()
        if (!current.sleepTimer.stopAfterCurrentTrack) return
        if (current.sleepTimer.autoBookmarkOnSleep) {
            val finishedTrack = current.currentTrack
            if (finishedTrack != null) {
                val posMs = current.positionMs.coerceAtLeast(0L)
                scope.launch {
                    libraryRepository.addTrackBookmark(finishedTrack.id, posMs, "Sleep Timer")
                }
            }
        }
        controllerProvider()?.pause()
        cancel()
    }

    fun release() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
    }
}
