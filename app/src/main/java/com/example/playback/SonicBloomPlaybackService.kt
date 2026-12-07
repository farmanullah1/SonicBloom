package com.example.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.IdentityHashMap
import kotlin.math.sqrt
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.example.SonicBloomApplication
import com.example.data.model.ErrorSeverity
import com.example.data.model.RepeatModeOption
import com.example.diagnostics.AppErrorLogger
import com.example.widget.SonicBloomWidgetProvider
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class SonicBloomPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var activePlayer: ExoPlayer? = null
    private var stagingPlayer: ExoPlayer? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var favoriteTrackIds: Set<String> = emptySet()
    private var crossfadeSeconds: Int = 0
    private var normalizationEnabled: Boolean = false
    private var skipSilenceEnabled: Boolean = false
    private var playbackSpeed: Float = 1.0f
    private var playbackPitch: Float = 1.0f
    private var bluetoothAutoPlayEnabled: Boolean = false
    private var shakeToSkipEnabled: Boolean = false
    private var zeroGapAlbumMode: Boolean = true
    private var softResumeFadeIn: Boolean = true
    private var audioManager: AudioManager? = null
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var shakeListenerRegistered: Boolean = false
    private var lastShakePeakElapsedMs: Long = 0L
    private var lastShakeSkipElapsedMs: Long = 0L
    private var serviceCreatedElapsedMs: Long = 0L
    private var crossfadeMonitorJob: Job? = null
    private var activeCrossfadeJob: Job? = null
    private var resumeFadeJob: Job? = null
    private var normalizationJob: Job? = null
    private var wasPreviouslyPaused: Boolean = false
    private var isCrossfading: Boolean = false
    private var suppressNextTransitionCancel: Boolean = false
    private var widgetForegroundActive: Boolean = false
    private var stagingAudioProcessor: StereoBalanceAudioProcessor? = null
    private val playerProcessors = IdentityHashMap<ExoPlayer, StereoBalanceAudioProcessor>()

    private val shakeListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            if (!shakeToSkipEnabled || event == null) return
            val player = activePlayer ?: return
            if (!player.isPlaying) return

            val x = event.values.getOrElse(0) { 0f }
            val y = event.values.getOrElse(1) { 0f }
            val z = event.values.getOrElse(2) { 0f }
            val magnitude = sqrt((x * x + y * y + z * z).toDouble()).toFloat()
            val netAccel = kotlin.math.abs(magnitude - SensorManager.GRAVITY_EARTH)
            if (netAccel > 14.5f) {
                val now = SystemClock.elapsedRealtime()
                if (now - lastShakeSkipElapsedMs < 1800L) return
                if (now - lastShakePeakElapsedMs in 80L..450L) {
                    lastShakeSkipElapsedMs = now
                    lastShakePeakElapsedMs = 0L
                    if (player.hasNextMediaItem()) {
                        player.seekToNextMediaItem()
                        player.prepare()
                        player.play()
                    } else if (player.mediaItemCount > 0) {
                        player.seekTo(0, 0L)
                        player.prepare()
                        player.play()
                    }
                    pushWidgetUpdate()
                } else {
                    lastShakePeakElapsedMs = now
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private fun updateShakeSensorRegistration() {
        val manager = sensorManager ?: return
        val sensor = accelerometer ?: return
        val shouldListen = shakeToSkipEnabled && activePlayer?.isPlaying == true
        if (shouldListen && !shakeListenerRegistered) {
            manager.registerListener(shakeListener, sensor, SensorManager.SENSOR_DELAY_UI)
            shakeListenerRegistered = true
        } else if (!shouldListen && shakeListenerRegistered) {
            manager.unregisterListener(shakeListener)
            shakeListenerRegistered = false
        }
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            if (!bluetoothAutoPlayEnabled || addedDevices.isNullOrEmpty()) return
            // Ignore initial callback delivery right after service startup
            if (SystemClock.elapsedRealtime() - serviceCreatedElapsedMs < 800L) return
            val hasExternalAudioSink = addedDevices.any { device ->
                device.isSink && isExternalPlaybackDeviceType(device.type)
            }
            if (!hasExternalAudioSink) return
            serviceScope.launch {
                val player = activePlayer ?: return@launch
                if (player.isPlaying) return@launch
                if (player.mediaItemCount == 0) {
                    restoreSavedQueueIntoPlayer(player)
                }
                if (player.mediaItemCount > 0) {
                    if (player.playbackState == Player.STATE_IDLE) {
                        player.prepare()
                    }
                    player.play()
                    pushWidgetUpdate()
                }
            }
        }
    }

    private fun isExternalPlaybackDeviceType(type: Int): Boolean {
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                type == AudioDeviceInfo.TYPE_USB_HEADSET)
        ) {
            return true
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        } else {
            false
        }
    }

    private val audioSessionListener = object : Player.Listener {
        @OptIn(UnstableApi::class)
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            (application as? SonicBloomApplication)?.container?.audioEffectManager
                ?.attachToAudioSession(audioSessionId)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                wasPreviouslyPaused = true
                resumeFadeJob?.cancel()
                val outgoingEndedForCrossfade = isCrossfading &&
                    activePlayer?.playbackState == Player.STATE_ENDED &&
                    stagingPlayer?.playWhenReady == true
                if (isCrossfading && !outgoingEndedForCrossfade) {
                    cancelActiveCrossfade()
                } else if (!isCrossfading) {
                    activePlayer?.volume = 1f
                }
            }
            if (isPlaying) {
                widgetForegroundActive = false
                (getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                    ?.cancel(WIDGET_FG_NOTIFICATION_ID)
                if (softResumeFadeIn && wasPreviouslyPaused && !isCrossfading) {
                    triggerSoftResumeFadeIn(activePlayer)
                }
                wasPreviouslyPaused = false
                startCrossfadeMonitor()
            } else {
                crossfadeMonitorJob?.cancel()
            }
            updateShakeSensorRegistration()
            pushWidgetUpdate()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (suppressNextTransitionCancel) {
                suppressNextTransitionCancel = false
            } else if (isCrossfading) {
                cancelActiveCrossfade()
            }
            updateTrackNormalization(mediaItem?.mediaId)
            updateCustomLayout()
            pushWidgetUpdate()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            updateCustomLayout()
        }

        override fun onPlayerError(error: PlaybackException) {
            AppErrorLogger.logNonFatal(
                component = "PlaybackService",
                message = error.localizedMessage ?: "Audio service playback error.",
                throwable = error,
                severity = ErrorSeverity.ERROR,
                errorCodeHint = error.errorCodeName
            )
            if (isCrossfading) {
                cancelActiveCrossfade()
            }
            if (activePlayer?.isPlaying != true) {
                stopWidgetForegroundIfActive()
            }
        }
    }

    private val sessionCallback = object : MediaSession.Callback {
        @OptIn(UnstableApi::class)
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(CUSTOM_CMD_TOGGLE_FAVORITE, Bundle.EMPTY))
                .add(SessionCommand(CUSTOM_CMD_CYCLE_REPEAT, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            val appContainer = (application as? SonicBloomApplication)?.container
            when (customCommand.customAction) {
                CUSTOM_CMD_TOGGLE_FAVORITE -> {
                    val trackId = session.player.currentMediaItem?.mediaId
                    if (trackId != null && appContainer != null) {
                        val currentlyFav = favoriteTrackIds.contains(trackId)
                        serviceScope.launch {
                            appContainer.musicLibraryRepository.toggleFavorite(trackId, currentlyFav)
                        }
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                CUSTOM_CMD_CYCLE_REPEAT -> {
                    val player = session.player
                    val nextRepeat = when (player.repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                    player.repeatMode = nextRepeat
                    val mapped = when (nextRepeat) {
                        Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
                        Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
                        else -> RepeatModeOption.OFF
                    }
                    if (appContainer != null) {
                        serviceScope.launch {
                            appContainer.preferencesRepository.setRepeatMode(mapped)
                        }
                    }
                    updateCustomLayout()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        serviceCreatedElapsedMs = SystemClock.elapsedRealtime()
        ensureWidgetNotificationChannel()
        audioManager = (getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.also { manager ->
            manager.registerAudioDeviceCallback(audioDeviceCallback, Handler(Looper.getMainLooper()))
        }
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        val container = (application as? SonicBloomApplication)?.container
        val primaryProcessor = container?.stereoBalanceAudioProcessor?.apply {
            isMeterPublisher = true
        }
        if (primaryProcessor != null && stagingAudioProcessor == null) {
            stagingAudioProcessor = StereoBalanceAudioProcessor(
                externalMeterRef = primaryProcessor.sharedMeterReference()
            ).apply {
                isMeterPublisher = false
                setBalance(primaryProcessor.getBalance())
                setPreampDb(primaryProcessor.getPreampDb())
                setMonoDownmix(primaryProcessor.isMonoDownmix())
                setDspEqEnabled(primaryProcessor.isDspEqEnabled())
                setDspBandLevelsMb(primaryProcessor.getDspBandLevelsMb())
                setStereoWidth(primaryProcessor.getStereoWidth())
            }
        }

        val player = buildConfiguredPlayer(
            handleAudioFocus = true,
            audioProcessor = primaryProcessor
        )
        player.addListener(audioSessionListener)
        if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            (application as? SonicBloomApplication)?.container?.audioEffectManager
                ?.attachToAudioSession(player.audioSessionId)
        }

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        activePlayer = player
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .setCallback(sessionCallback)
            .build()

        observeAppPreferencesAndFavorites()
        updateCustomLayout()
    }

    @OptIn(UnstableApi::class)
    private fun buildConfiguredPlayer(
        handleAudioFocus: Boolean = true,
        audioProcessor: StereoBalanceAudioProcessor? =
            (application as? SonicBloomApplication)?.container?.stereoBalanceAudioProcessor
    ): ExoPlayer {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                val builder = DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                if (audioProcessor != null) {
                    builder.setAudioProcessors(arrayOf(audioProcessor))
                }
                return builder.build()
            }
        }

        return ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, handleAudioFocus)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
            .apply {
                skipSilenceEnabled = this@SonicBloomPlaybackService.skipSilenceEnabled
                playbackParameters = PlaybackParameters(playbackSpeed, playbackPitch)
                if (audioProcessor != null) {
                    playerProcessors[this] = audioProcessor
                }
            }
    }

    private fun syncDspProcessorSettings(
        balance: Float,
        preampGainDb: Float,
        monoDownmix: Boolean,
        dspEqEnabled: Boolean,
        dspBandLevelsMb: List<Int>,
        stereoWidth: Float
    ) {
        val primary = (application as? SonicBloomApplication)?.container?.stereoBalanceAudioProcessor
        listOfNotNull(primary, stagingAudioProcessor).forEach { processor ->
            processor.setBalance(balance)
            processor.setPreampDb(preampGainDb)
            processor.setMonoDownmix(monoDownmix)
            processor.setDspEqEnabled(dspEqEnabled)
            processor.setDspBandLevelsMb(dspBandLevelsMb)
            processor.setStereoWidth(stereoWidth)
        }
    }

    @OptIn(UnstableApi::class)
    private fun observeAppPreferencesAndFavorites() {
        val container = (application as? SonicBloomApplication)?.container ?: return
        serviceScope.launch {
            container.musicLibraryRepository.allTracks.collect { tracks ->
                val newFavs = tracks.filter { it.isFavorite }.map { it.id }.toSet()
                if (newFavs != favoriteTrackIds) {
                    favoriteTrackIds = newFavs
                    updateCustomLayout()
                    pushWidgetUpdate()
                }
            }
        }
        serviceScope.launch {
            container.preferencesRepository.preferences.collect { prefs ->
                crossfadeSeconds = prefs.crossfadeSeconds
                normalizationEnabled = prefs.volumeNormalizationEnabled
                skipSilenceEnabled = prefs.skipSilenceEnabled
                playbackSpeed = prefs.playbackSpeed
                playbackPitch = prefs.playbackPitch
                bluetoothAutoPlayEnabled = prefs.bluetoothAutoPlayEnabled
                shakeToSkipEnabled = prefs.shakeToSkipEnabled
                zeroGapAlbumMode = prefs.zeroGapAlbumMode
                softResumeFadeIn = prefs.softResumeFadeIn

                syncDspProcessorSettings(
                    balance = prefs.stereoBalance,
                    preampGainDb = prefs.preampGainDb,
                    monoDownmix = prefs.monoDownmixEnabled,
                    dspEqEnabled = prefs.eqEnabled,
                    dspBandLevelsMb = prefs.dspBandLevelsMb,
                    stereoWidth = prefs.stereoWidth
                )
                updateShakeSensorRegistration()
                activePlayer?.let { player ->
                    player.skipSilenceEnabled = prefs.skipSilenceEnabled
                    val targetParams = PlaybackParameters(prefs.playbackSpeed, prefs.playbackPitch)
                    if (player.playbackParameters != targetParams) {
                        player.playbackParameters = targetParams
                    }
                }
                stagingPlayer?.let { staging ->
                    staging.skipSilenceEnabled = prefs.skipSilenceEnabled
                    staging.playbackParameters = PlaybackParameters(prefs.playbackSpeed, prefs.playbackPitch)
                }

                container.audioEffectManager.setNormalizationEnabled(prefs.volumeNormalizationEnabled)
                if (prefs.volumeNormalizationEnabled) {
                    updateTrackNormalization(activePlayer?.currentMediaItem?.mediaId)
                }
                if (prefs.crossfadeSeconds <= 0 && isCrossfading) {
                    cancelActiveCrossfade()
                } else if (prefs.crossfadeSeconds > 0 && activePlayer?.isPlaying == true) {
                    startCrossfadeMonitor()
                }
            }
        }
    }

    private fun updateTrackNormalization(trackId: String?) {
        normalizationJob?.cancel()
        val container = (application as? SonicBloomApplication)?.container ?: return
        if (!normalizationEnabled || trackId.isNullOrBlank()) {
            container.audioEffectManager.updateTrackNormalizationGain(0f)
            return
        }
        normalizationJob = serviceScope.launch {
            val cachedGain = container.musicLibraryRepository.getTrackNormalizationGainDb(trackId)
            if (activePlayer?.currentMediaItem?.mediaId != trackId) return@launch
            container.audioEffectManager.updateTrackNormalizationGain(cachedGain)
            if (cachedGain == 0f) {
                val track = container.musicLibraryRepository.allTracks.first().find { it.id == trackId }
                if (track != null) {
                    val waveform = container.musicLibraryRepository.getOrExtractWaveform(track)
                    if (activePlayer?.currentMediaItem?.mediaId == trackId) {
                        container.audioEffectManager.updateTrackNormalizationGain(waveform.suggestedGainDb)
                    }
                }
            }
        }
    }

    private fun triggerSoftResumeFadeIn(player: ExoPlayer?) {
        if (player == null) return
        resumeFadeJob?.cancel()
        resumeFadeJob = serviceScope.launch {
            try {
                val steps = 7
                val stepMs = 50L
                for (step in 0..steps) {
                    if (!player.isPlaying || isCrossfading) return@launch
                    val t = step.toFloat() / steps.toFloat()
                    player.volume = (0.15f + 0.85f * t).coerceIn(0.15f, 1.0f)
                    if (step < steps) delay(stepMs)
                }
            } finally {
                if (!isCrossfading) {
                    player.volume = 1.0f
                }
            }
        }
    }

    private fun startCrossfadeMonitor() {
        crossfadeMonitorJob?.cancel()
        if (crossfadeSeconds <= 0) return
        crossfadeMonitorJob = serviceScope.launch {
            while (true) {
                val player = activePlayer
                val cfSec = crossfadeSeconds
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
                            !shouldSkipCrossfadeForAlbum(zeroGapAlbumMode, outAlbum, inAlbum) &&
                            dur > cfWindowMs * 2L &&
                            (dur - pos) in 700L..cfWindowMs
                        ) {
                            beginCrossfade(
                                player,
                                nextIdx,
                                (dur - pos - 120L).coerceIn(500L, cfWindowMs)
                            )
                        }
                    }
                }
                delay(200L)
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun beginCrossfade(outgoing: ExoPlayer, nextIndex: Int, fadeDurationMs: Long) {
        if (isCrossfading) return
        resumeFadeJob?.cancel()
        isCrossfading = true
        activeCrossfadeJob?.cancel()
        activeCrossfadeJob = serviceScope.launch {
            val container = (application as? SonicBloomApplication)?.container
            val primaryProcessor = container?.stereoBalanceAudioProcessor
            val outgoingProcessor = playerProcessors[outgoing]
            val existingStaging = stagingPlayer
            val incoming: ExoPlayer
            val incomingProcessor: StereoBalanceAudioProcessor?
            if (existingStaging != null) {
                incoming = existingStaging
                incomingProcessor = playerProcessors[existingStaging]
            } else {
                incomingProcessor = if (outgoingProcessor === primaryProcessor) {
                    stagingAudioProcessor
                } else {
                    primaryProcessor
                }
                incoming = buildConfiguredPlayer(
                    handleAudioFocus = false,
                    audioProcessor = incomingProcessor
                ).also { stagingPlayer = it }
            }
            if (primaryProcessor != null && incomingProcessor != null && incomingProcessor !== primaryProcessor) {
                incomingProcessor.setBalance(primaryProcessor.getBalance())
                incomingProcessor.setPreampDb(primaryProcessor.getPreampDb())
                incomingProcessor.setMonoDownmix(primaryProcessor.isMonoDownmix())
                incomingProcessor.setDspEqEnabled(primaryProcessor.isDspEqEnabled())
                incomingProcessor.setDspBandLevelsMb(primaryProcessor.getDspBandLevelsMb())
                incomingProcessor.setStereoWidth(primaryProcessor.getStereoWidth())
            }
            var incomingError: PlaybackException? = null
            val incomingListener = object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    incomingError = error
                }
            }
            incoming.addListener(incomingListener)
            try {
                val items = (0 until outgoing.mediaItemCount).map { outgoing.getMediaItemAt(it) }
                if (nextIndex !in items.indices) {
                    isCrossfading = false
                    return@launch
                }

                // Prevent incoming player from stealing audio focus from outgoing track mid-overlap
                incoming.setAudioAttributes(incoming.audioAttributes, false)
                incoming.volume = 0f
                incoming.repeatMode = outgoing.repeatMode
                incoming.shuffleModeEnabled = outgoing.shuffleModeEnabled
                incoming.skipSilenceEnabled = skipSilenceEnabled
                incoming.playbackParameters = outgoing.playbackParameters
                incoming.setMediaItems(items, nextIndex, 0L)
                incoming.prepare()
                incoming.play()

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
                        outgoing.volume = cos(t * PI / 2.0).toFloat().coerceIn(0f, 1f)
                    }
                    incoming.volume = sin(t * PI / 2.0).toFloat().coerceIn(0f, 1f)
                    delay(stepMs)
                }
                val finalStagingErr = incomingError ?: incoming.playerError
                if (finalStagingErr != null) {
                    throw finalStagingErr
                }

                incoming.volume = 1f
                outgoing.removeListener(audioSessionListener)
                incoming.addListener(audioSessionListener)

                suppressNextTransitionCancel = true
                mediaSession?.player = incoming
                activePlayer = incoming
                stagingPlayer = outgoing
                outgoingProcessor?.isMeterPublisher = false
                incomingProcessor?.isMeterPublisher = true

                // Hand audio focus ownership cleanly from outgoing to incoming
                outgoing.setAudioAttributes(outgoing.audioAttributes, false)
                incoming.setAudioAttributes(incoming.audioAttributes, true)

                if (incoming.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    container?.audioEffectManager?.attachToAudioSession(incoming.audioSessionId)
                }
                updateTrackNormalization(incoming.currentMediaItem?.mediaId)

                outgoing.pause()
                outgoing.stop()
                outgoing.clearMediaItems()
                outgoing.volume = 1f

                updateCustomLayout()
                pushWidgetUpdate()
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
            } finally {
                incoming.removeListener(incomingListener)
                isCrossfading = false
            }
        }
    }

    private fun cancelActiveCrossfade() {
        activeCrossfadeJob?.cancel()
        activeCrossfadeJob = null
        isCrossfading = false
        activePlayer?.volume = 1f
        stagingPlayer?.let { st ->
            runCatching {
                st.stop()
                st.clearMediaItems()
                st.volume = 1f
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun updateCustomLayout() {
        val session = mediaSession ?: return
        val currentId = activePlayer?.currentMediaItem?.mediaId
        val isFav = currentId != null && favoriteTrackIds.contains(currentId)
        val favButton = CommandButton.Builder(
            if (isFav) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED
        )
            .setCustomIconResId(if (isFav) R.drawable.ic_notif_fav_filled else R.drawable.ic_notif_fav_outline)
            .setDisplayName(if (isFav) "Remove Favorite" else "Add Favorite")
            .setSessionCommand(SessionCommand(CUSTOM_CMD_TOGGLE_FAVORITE, Bundle.EMPTY))
            .build()

        val repeatMode = activePlayer?.repeatMode ?: Player.REPEAT_MODE_OFF
        val (repIconConst, repIconRes, repName) = when (repeatMode) {
            Player.REPEAT_MODE_ALL -> Triple(CommandButton.ICON_REPEAT_ALL, R.drawable.ic_notif_repeat_all, "Repeat All")
            Player.REPEAT_MODE_ONE -> Triple(CommandButton.ICON_REPEAT_ONE, R.drawable.ic_notif_repeat_one, "Repeat One")
            else -> Triple(CommandButton.ICON_REPEAT_OFF, R.drawable.ic_notif_repeat_off, "Repeat Off")
        }
        val repeatButton = CommandButton.Builder(repIconConst)
            .setCustomIconResId(repIconRes)
            .setDisplayName(repName)
            .setSessionCommand(SessionCommand(CUSTOM_CMD_CYCLE_REPEAT, Bundle.EMPTY))
            .build()

        session.setCustomLayout(listOf(favButton, repeatButton))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val isWidgetAction = action == ACTION_WIDGET_PLAY_PAUSE ||
            action == ACTION_WIDGET_NEXT ||
            action == ACTION_WIDGET_PREVIOUS ||
            action == ACTION_WIDGET_TOGGLE_FAVORITE
        if (isWidgetAction && action != null) {
            val player = activePlayer
            if (!widgetForegroundActive && (player == null || !player.isPlaying)) {
                ensureWidgetForegroundStarted()
            }
            serviceScope.launch {
                handleWidgetCommand(action, startId)
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun ensureWidgetNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (nm != null && nm.getNotificationChannel(WIDGET_FG_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    WIDGET_FG_CHANNEL_ID,
                    getString(R.string.app_name),
                    NotificationManager.IMPORTANCE_LOW
                )
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun ensureWidgetForegroundStarted() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            ensureWidgetNotificationChannel()
            val notification = NotificationCompat.Builder(this, WIDGET_FG_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_widget_play)
                .setContentTitle(getString(R.string.app_name))
                .setContentText("Preparing audio playback…")
                .setOngoing(true)
                .setSilent(true)
                .build()
            val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            ServiceCompat.startForeground(this, WIDGET_FG_NOTIFICATION_ID, notification, fgType)
            widgetForegroundActive = true
        }.onFailure { err ->
            AppErrorLogger.logNonFatal(
                component = "PlaybackService",
                message = "Failed to promote widget foreground service.",
                throwable = err,
                severity = ErrorSeverity.ERROR
            )
        }
    }

    private fun stopWidgetForegroundIfActive() {
        if (widgetForegroundActive) {
            widgetForegroundActive = false
            runCatching {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            }
        }
    }

    private suspend fun handleWidgetCommand(action: String, startId: Int) {
        val player = activePlayer
        if (player == null) {
            stopWidgetForegroundIfActive()
            stopSelf(startId)
            return
        }
        if (player.mediaItemCount == 0) {
            restoreSavedQueueIntoPlayer(player)
        }
        if (player.mediaItemCount == 0) {
            pushWidgetUpdate()
            stopWidgetForegroundIfActive()
            stopSelf(startId)
            return
        }
        when (action) {
            ACTION_WIDGET_PLAY_PAUSE -> {
                if (player.isPlaying) {
                    player.pause()
                } else {
                    if (player.playbackState == Player.STATE_IDLE) {
                        player.prepare()
                    }
                    player.play()
                }
            }
            ACTION_WIDGET_NEXT -> {
                if (player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                } else {
                    player.seekTo(0, 0L)
                }
                player.prepare()
                player.play()
            }
            ACTION_WIDGET_PREVIOUS -> {
                if (player.currentPosition > 4000L) {
                    player.seekTo(0L)
                } else if (player.hasPreviousMediaItem()) {
                    player.seekToPreviousMediaItem()
                } else {
                    player.seekTo(0L)
                }
                player.prepare()
                player.play()
            }
            ACTION_WIDGET_TOGGLE_FAVORITE -> {
                val trackId = player.currentMediaItem?.mediaId
                val container = (application as? SonicBloomApplication)?.container
                if (trackId != null && container != null) {
                    val currentlyFav = favoriteTrackIds.contains(trackId)
                    favoriteTrackIds = if (currentlyFav) {
                        favoriteTrackIds - trackId
                    } else {
                        favoriteTrackIds + trackId
                    }
                    container.musicLibraryRepository.toggleFavorite(trackId, currentlyFav)
                    updateCustomLayout()
                }
            }
        }
        pushWidgetUpdate()
        if (!player.playWhenReady) {
            stopWidgetForegroundIfActive()
        }
    }

    private suspend fun restoreSavedQueueIntoPlayer(player: ExoPlayer) {
        val container = (application as? SonicBloomApplication)?.container ?: return
        val snapshot = container.preferencesRepository.getSavedPlaybackSession()
        val (roomQueueIds, _) = container.musicLibraryRepository.getSessionQueueSnapshot()
        val effectiveQueueIds = if (roomQueueIds.isNotEmpty()) roomQueueIds else snapshot.queueTrackIds
        if (effectiveQueueIds.isEmpty()) return

        var tracks = container.musicLibraryRepository.allTracks.first()
        if (tracks.isEmpty()) {
            container.musicLibraryRepository.scanDeviceMediaStore()
            tracks = container.musicLibraryRepository.allTracks.first()
        }
        val byId = tracks.associateBy { it.id }
        val restoredQueue = effectiveQueueIds.mapNotNull { byId[it] }
        if (restoredQueue.isEmpty()) return

        val mediaItems = restoredQueue.mapNotNull { track ->
            val contentUri = runCatching {
                track.contentUri.takeIf { it.isNotBlank() }?.let(Uri::parse)
            }.getOrNull() ?: return@mapNotNull null
            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .apply {
                    val artUri = runCatching {
                        track.albumArtUri?.takeIf { it.isNotBlank() }?.let(Uri::parse)
                    }.getOrNull()
                    if (artUri != null) setArtworkUri(artUri)
                }
                .build()
            MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(contentUri)
                .setMediaMetadata(metadata)
                .build()
        }
        if (mediaItems.isEmpty()) return
        val safeIndex = snapshot.currentIndex.coerceIn(0, mediaItems.lastIndex)
        player.setMediaItems(mediaItems, safeIndex, snapshot.positionMs.coerceAtLeast(0L))
        player.prepare()
    }

    private fun pushWidgetUpdate() {
        val player = activePlayer ?: return
        val item = player.currentMediaItem
        val metadata = item?.mediaMetadata
        val isFav = item?.mediaId?.let { favoriteTrackIds.contains(it) } == true
        SonicBloomWidgetProvider.updateWidgets(
            context = this,
            title = metadata?.title?.toString(),
            artist = metadata?.artist?.toString(),
            artUri = metadata?.artworkUri?.toString(),
            isPlaying = player.isPlaying,
            isFavorite = isFav,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.coerceAtLeast(0L)
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
        audioManager = null
        if (shakeListenerRegistered) {
            sensorManager?.unregisterListener(shakeListener)
            shakeListenerRegistered = false
        }
        sensorManager = null
        accelerometer = null
        crossfadeMonitorJob?.cancel()
        activeCrossfadeJob?.cancel()
        resumeFadeJob?.cancel()
        normalizationJob?.cancel()
        serviceScope.cancel()
        (application as? SonicBloomApplication)?.container?.audioEffectManager?.releaseEffects()
        mediaSession?.run {
            player.removeListener(audioSessionListener)
            release()
        }
        activePlayer?.release()
        stagingPlayer?.release()
        playerProcessors.clear()
        mediaSession = null
        activePlayer = null
        stagingPlayer = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_WIDGET_PLAY_PAUSE = "com.example.widget.ACTION_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.example.widget.ACTION_NEXT"
        const val ACTION_WIDGET_PREVIOUS = "com.example.widget.ACTION_PREVIOUS"
        const val ACTION_WIDGET_TOGGLE_FAVORITE = "com.example.widget.ACTION_TOGGLE_FAVORITE"

        const val CUSTOM_CMD_TOGGLE_FAVORITE = "com.example.action.TOGGLE_FAVORITE"
        const val CUSTOM_CMD_CYCLE_REPEAT = "com.example.action.CYCLE_REPEAT"

        private const val WIDGET_FG_CHANNEL_ID = "sonicbloom_playback_fg"
        private const val WIDGET_FG_NOTIFICATION_ID = 1002

        fun shouldSkipCrossfadeForAlbum(
            zeroGapAlbumMode: Boolean,
            outgoingAlbum: String?,
            incomingAlbum: String?
        ): Boolean {
            if (!zeroGapAlbumMode) return false
            val outNorm = outgoingAlbum?.trim().orEmpty()
            val inNorm = incomingAlbum?.trim().orEmpty()
            if (outNorm.isEmpty() || inNorm.isEmpty()) return false
            if (outNorm.equals("Single / Unknown Album", ignoreCase = true)) return false
            return outNorm.equals(inNorm, ignoreCase = true)
        }
    }
}
