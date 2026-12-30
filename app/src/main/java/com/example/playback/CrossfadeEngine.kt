package com.example.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.model.CrossfadeCurvePreset
import com.example.data.model.ErrorSeverity
import com.example.diagnostics.AppErrorLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Coordinates dual-deck equal-power crossfades and guarantees deterministic cleanup or immediate
 * deck commit whenever an asynchronous transport/seek/edit command interrupts a fade.
 */
@OptIn(UnstableApi::class)
class CrossfadeEngine(
    private val serviceScope: CoroutineScope,
    private val activePlayerProvider: () -> ExoPlayer?,
    private val stagingPlayerProvider: () -> ExoPlayer?,
    private val processorForPlayer: (ExoPlayer) -> StereoBalanceAudioProcessor?,
    private val createStagingPlayer: (outgoing: ExoPlayer) -> Pair<ExoPlayer, StereoBalanceAudioProcessor?>,
    private val syncProcessorSettings: (StereoBalanceAudioProcessor) -> Unit,
    private val audioEffectManagerProvider: () -> AudioEffectManager?,
    private val isZeroGapAlbumMode: () -> Boolean,
    private val getCrossfadeSeconds: () -> Int,
    private val getSkipSilenceEnabled: () -> Boolean,
    private val onCommitDeckSwap: (outgoing: ExoPlayer, incoming: ExoPlayer) -> Unit,
    private val onAfterCommit: (incoming: ExoPlayer) -> Unit,
    private val attachSessionListener: (ExoPlayer) -> Unit,
    private val detachSessionListener: (ExoPlayer) -> Unit,
    private val onCrossfadeProgress: (incomingTrackId: String?, incomingTitle: String, progress: Float, remainingMs: Long) -> Unit = { _, _, _, _ -> },
    private val getCrossfadeCurve: () -> CrossfadeCurvePreset = { CrossfadeCurvePreset.EQUAL_POWER }
) {
    private var crossfadeMonitorJob: Job? = null
    private var activeCrossfadeJob: Job? = null

    @Volatile
    var isCrossfading: Boolean = false
        private set

    @Volatile
    var suppressNextTransitionCancel: Boolean = false

    private var activeIncomingPlayer: ExoPlayer? = null
    private var activeIncomingListener: Player.Listener? = null
    private var hardwareEffectsSuspended = false

    fun startMonitor() {
        crossfadeMonitorJob?.cancel()
        val configuredSec = getCrossfadeSeconds()
        if (configuredSec <= 0) return
        crossfadeMonitorJob = serviceScope.launch {
            while (true) {
                val player = activePlayerProvider()
                val cfSec = getCrossfadeSeconds()
                if (player != null && cfSec > 0 && player.isPlaying && !isCrossfading) {
                    if (player.repeatMode != Player.REPEAT_MODE_ONE) {
                        val nextIdx = player.nextMediaItemIndex
                        val dur = player.duration
                        val pos = player.currentPosition
                        val cfWindowMs = cfSec * 1000L
                        val outAlbum = player.currentMediaItem?.mediaMetadata?.albumTitle?.toString()
                        val inAlbum = if (nextIdx != C.INDEX_UNSET && nextIdx in 0 until player.mediaItemCount) {
                            player.getMediaItemAt(nextIdx).mediaMetadata.albumTitle?.toString()
                        } else {
                            null
                        }
                        if (nextIdx != C.INDEX_UNSET &&
                            !SonicBloomPlaybackService.shouldSkipCrossfadeForAlbum(
                                isZeroGapAlbumMode(),
                                outAlbum,
                                inAlbum
                            ) &&
                            dur > cfWindowMs * 2L &&
                            (dur - pos) in 700L..cfWindowMs
                        ) {
                            beginCrossfade(
                                outgoing = player,
                                nextIndex = nextIdx,
                                fadeDurationMs = (dur - pos - 120L).coerceIn(500L, cfWindowMs)
                            )
                        }
                    }
                }
                delay(200L)
            }
        }
    }

    fun stopMonitor() {
        crossfadeMonitorJob?.cancel()
        crossfadeMonitorJob = null
    }

    /**
     * Resolves any in-progress crossfade synchronously on the main looper before executing
     * [command]. Returns `true` if [CrossfadeCommand.SEEK_NEXT] was fulfilled by committing the
     * already-staged incoming deck.
     */
    fun resolveBeforeCommand(command: CrossfadeCommand): Boolean {
        if (!isCrossfading) return false
        return when (command) {
            CrossfadeCommand.SEEK_NEXT -> commitActiveCrossfadeForSkip()
            CrossfadeCommand.STOP_OR_PAUSE,
            CrossfadeCommand.SEEK_OR_EDIT,
            CrossfadeCommand.PLAY -> {
                cancelActiveCrossfade()
                false
            }
        }
    }

    private fun commitActiveCrossfadeForSkip(): Boolean {
        val outgoing = activePlayerProvider()
        val incoming = activeIncomingPlayer ?: stagingPlayerProvider()
        if (outgoing == null || incoming == null || incoming.mediaItemCount == 0 || incoming.playerError != null) {
            cancelActiveCrossfade()
            return false
        }
        activeCrossfadeJob?.cancel()
        activeCrossfadeJob = null
        activeIncomingListener?.let { listener ->
            runCatching { incoming.removeListener(listener) }
        }
        activeIncomingListener = null
        activeIncomingPlayer = null

        val outgoingProcessor = processorForPlayer(outgoing)
        val incomingProcessor = processorForPlayer(incoming)

        incoming.volume = 1f
        if (incoming.playbackState == Player.STATE_IDLE) {
            incoming.prepare()
        }
        incoming.play()

        detachSessionListener(outgoing)
        attachSessionListener(incoming)

        suppressNextTransitionCancel = true
        onCommitDeckSwap(outgoing, incoming)
        outgoingProcessor?.isMeterPublisher = false
        incomingProcessor?.isMeterPublisher = true

        outgoing.setAudioAttributes(outgoing.audioAttributes, false)
        incoming.setAudioAttributes(incoming.audioAttributes, true)

        hardwareEffectsSuspended = false
        audioEffectManagerProvider()?.resumeHardwareEffectsAfterCrossfade(incoming.audioSessionId)

        outgoing.pause()
        outgoing.stop()
        outgoing.clearMediaItems()
        outgoing.volume = 1f

        isCrossfading = false
        onCrossfadeProgress(null, "", 0f, 0L)
        onAfterCommit(incoming)
        return true
    }

    fun beginCrossfade(outgoing: ExoPlayer, nextIndex: Int, fadeDurationMs: Long) {
        if (isCrossfading) return
        isCrossfading = true
        activeCrossfadeJob?.cancel()
        activeCrossfadeJob = serviceScope.launch {
            val (incoming, incomingProcessor) = createStagingPlayer(outgoing)
            val outgoingProcessor = processorForPlayer(outgoing)
            if (incomingProcessor != null && incomingProcessor !== outgoingProcessor) {
                syncProcessorSettings(incomingProcessor)
            }
            var incomingError: PlaybackException? = null
            val incomingListener = object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    incomingError = error
                }
            }
            activeIncomingPlayer = incoming
            activeIncomingListener = incomingListener
            incoming.addListener(incomingListener)

            // Suspend hardware AudioFX cleanly so dual-player handoff never clips or leaks sessions.
            audioEffectManagerProvider()?.suspendHardwareEffectsForCrossfade()
            hardwareEffectsSuspended = true

            try {
                val items = (0 until outgoing.mediaItemCount).map { outgoing.getMediaItemAt(it) }
                if (nextIndex !in items.indices) {
                    cancelActiveCrossfade()
                    return@launch
                }

                // Prevent incoming player from stealing audio focus from outgoing track mid-overlap.
                incoming.setAudioAttributes(incoming.audioAttributes, false)
                incoming.volume = 0f
                incoming.repeatMode = outgoing.repeatMode
                incoming.shuffleModeEnabled = outgoing.shuffleModeEnabled
                incoming.skipSilenceEnabled = getSkipSilenceEnabled()
                incoming.playbackParameters = outgoing.playbackParameters
                incoming.setMediaItems(items, nextIndex, 0L)
                incoming.prepare()
                incoming.play()

                val incomingItem = items[nextIndex]
                val incomingId = incomingItem.mediaId.takeIf { it.isNotBlank() }
                val incomingTitle = incomingItem.mediaMetadata.title?.toString().orEmpty()
                val curve = getCrossfadeCurve()
                val stepMs = 50L
                val steps = (fadeDurationMs / stepMs).toInt().coerceAtLeast(10)
                for (step in 1..steps) {
                    val stagingErr = incomingError ?: incoming.playerError
                    if (stagingErr != null) {
                        throw stagingErr
                    }
                    if (!incoming.playWhenReady ||
                        (!outgoing.playWhenReady && outgoing.playbackState != Player.STATE_ENDED)
                    ) {
                        cancelActiveCrossfade()
                        return@launch
                    }
                    val t = step.toFloat() / steps.toFloat()
                    if (outgoing.playbackState != Player.STATE_ENDED) {
                        outgoing.volume = curve.outgoingGain(t)
                    }
                    incoming.volume = curve.incomingGain(t)
                    val remaining = ((1f - t) * fadeDurationMs).toLong().coerceAtLeast(0L)
                    onCrossfadeProgress(incomingId, incomingTitle, t, remaining)
                    delay(stepMs)
                }
                val finalStagingErr = incomingError ?: incoming.playerError
                if (finalStagingErr != null) {
                    throw finalStagingErr
                }

                incoming.volume = 1f
                detachSessionListener(outgoing)
                attachSessionListener(incoming)

                suppressNextTransitionCancel = true
                onCommitDeckSwap(outgoing, incoming)
                outgoingProcessor?.isMeterPublisher = false
                incomingProcessor?.isMeterPublisher = true

                outgoing.setAudioAttributes(outgoing.audioAttributes, false)
                incoming.setAudioAttributes(incoming.audioAttributes, true)

                hardwareEffectsSuspended = false
                if (incoming.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    audioEffectManagerProvider()?.resumeHardwareEffectsAfterCrossfade(incoming.audioSessionId)
                }

                outgoing.pause()
                outgoing.stop()
                outgoing.clearMediaItems()
                outgoing.volume = 1f

                isCrossfading = false
                onCrossfadeProgress(null, "", 0f, 0L)
                onAfterCommit(incoming)
            } catch (err: Exception) {
                if (err is CancellationException) throw err
                AppErrorLogger.logNonFatal(
                    component = "PlaybackService",
                    message = "Crossfade transition failed; restored primary audio player.",
                    throwable = err,
                    severity = ErrorSeverity.WARNING
                )
                outgoing.volume = 1f
                outgoing.setAudioAttributes(outgoing.audioAttributes, true)
                runCatching {
                    incoming.setAudioAttributes(incoming.audioAttributes, false)
                    incoming.stop()
                    incoming.clearMediaItems()
                    incoming.volume = 1f
                }
                if (hardwareEffectsSuspended) {
                    hardwareEffectsSuspended = false
                    audioEffectManagerProvider()?.resumeHardwareEffectsAfterCrossfade(outgoing.audioSessionId)
                }
            } finally {
                incoming.removeListener(incomingListener)
                if (activeIncomingPlayer === incoming) {
                    activeIncomingPlayer = null
                    activeIncomingListener = null
                }
                isCrossfading = false
                onCrossfadeProgress(null, "", 0f, 0L)
            }
        }
    }

    fun cancelActiveCrossfade() {
        val wasCrossfading = isCrossfading
        activeCrossfadeJob?.cancel()
        activeCrossfadeJob = null
        isCrossfading = false

        val active = activePlayerProvider()
        val staging = activeIncomingPlayer ?: stagingPlayerProvider()
        activeIncomingListener?.let { listener ->
            if (staging != null) {
                runCatching { staging.removeListener(listener) }
            }
        }
        activeIncomingPlayer = null
        activeIncomingListener = null

        active?.volume = 1f
        if (wasCrossfading && active != null) {
            runCatching { active.setAudioAttributes(active.audioAttributes, true) }
        }
        staging?.let { st ->
            if (st !== active) {
                runCatching {
                    st.setAudioAttributes(st.audioAttributes, false)
                    st.pause()
                    st.stop()
                    st.clearMediaItems()
                    st.volume = 1f
                }
            }
        }
        if (hardwareEffectsSuspended && active != null) {
            hardwareEffectsSuspended = false
            audioEffectManagerProvider()?.resumeHardwareEffectsAfterCrossfade(active.audioSessionId)
        }
        onCrossfadeProgress(null, "", 0f, 0L)
    }

    fun release() {
        stopMonitor()
        activeCrossfadeJob?.cancel()
        activeCrossfadeJob = null
        activeIncomingPlayer = null
        activeIncomingListener = null
        isCrossfading = false
        hardwareEffectsSuspended = false
        onCrossfadeProgress(null, "", 0f, 0L)
    }

    fun fadeOutAndPause(player: ExoPlayer, durationMs: Long = 220L, onPaused: () -> Unit = {}) {
        val clampedMs = durationMs.coerceIn(80L, 1000L)
        serviceScope.launch {
            val startVol = player.volume.coerceIn(0f, 1f)
            val steps = (clampedMs / 25L).toInt().coerceAtLeast(4)
            try {
                for (i in 1..steps) {
                    val t = i.toFloat() / steps.toFloat()
                    player.volume = (startVol * (1f - t)).coerceIn(0f, 1f)
                    delay(25L)
                }
                player.pause()
            } finally {
                player.volume = startVol.coerceAtLeast(0.01f)
                onPaused()
            }
        }
    }

    companion object {
        fun equalPowerOutgoingGain(progress: Float): Float {
            val t = progress.coerceIn(0f, 1f)
            return cos(t * PI / 2.0).toFloat().coerceIn(0f, 1f)
        }

        fun equalPowerIncomingGain(progress: Float): Float {
            val t = progress.coerceIn(0f, 1f)
            return sin(t * PI / 2.0).toFloat().coerceIn(0f, 1f)
        }
    }
}
