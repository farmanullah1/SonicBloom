package com.example.playback

import androidx.compose.runtime.Immutable
import com.example.data.model.AudioTrack
import com.example.data.model.DeviceRouteInfo
import com.example.data.model.RepeatModeOption
import com.example.data.model.SleepTimerState
import kotlin.math.abs

@Immutable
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

@Immutable
data class MiniPlayerState(
    val currentTrack: AudioTrack? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

@Immutable
data class PlaybackHeaderState(
    val queue: List<AudioTrack> = emptyList(),
    val currentIndex: Int = -1,
    val currentTrack: AudioTrack? = null,
    val queueHistory: List<AudioTrack> = emptyList(),
    val isPlaying: Boolean = false,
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
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val loopStartMs: Long? = null,
    val loopEndMs: Long? = null,
    val isReady: Boolean = false,
    val errorMessage: String? = null,
    val pinnedTrackIds: Set<String> = emptySet()
)

internal fun PlaybackUiState.toMiniPlayerState(): MiniPlayerState = MiniPlayerState(
    currentTrack = currentTrack,
    isPlaying = isPlaying,
    positionMs = positionMs,
    durationMs = durationMs
)

internal fun PlaybackUiState.toHeaderState(): PlaybackHeaderState = PlaybackHeaderState(
    queue = queue,
    currentIndex = currentIndex,
    currentTrack = currentTrack,
    queueHistory = queueHistory,
    isPlaying = isPlaying,
    durationMs = durationMs,
    shuffleEnabled = shuffleEnabled,
    repeatMode = repeatMode,
    playbackSpeed = playbackSpeed,
    playbackPitch = playbackPitch,
    skipSilenceEnabled = skipSilenceEnabled,
    stereoBalance = stereoBalance,
    preampGainDb = preampGainDb,
    monoDownmixEnabled = monoDownmixEnabled,
    infiniteRadioEnabled = infiniteRadioEnabled,
    activeRouteInfo = activeRouteInfo,
    sleepTimer = sleepTimer,
    loopStartMs = loopStartMs,
    loopEndMs = loopEndMs,
    isReady = isReady,
    errorMessage = errorMessage,
    pinnedTrackIds = pinnedTrackIds
)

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
                if (abs(clampedCursor - currentStartMs) < MIN_SPAN_MS) {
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
