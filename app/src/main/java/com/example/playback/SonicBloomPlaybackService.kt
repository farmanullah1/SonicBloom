package com.example.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.example.MainActivity
import com.example.SonicBloomApplication
import com.example.data.model.CrossfadePreviewState
import com.example.data.model.ErrorSeverity
import com.example.diagnostics.AppErrorLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Collections
import java.util.IdentityHashMap

class SonicBloomPlaybackService : MediaLibraryService() {

    private var mediaSession: MediaLibrarySession? = null
    private var activePlayer: ExoPlayer? = null
    private var stagingPlayer: ExoPlayer? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var favoriteTrackIds: Set<String> = emptySet()
    private val flags = ServicePlaybackFlags()
    private var serviceCreatedElapsedMs: Long = 0L
    private var resumeFadeJob: Job? = null
    private var silenceMonitorJob: Job? = null
    private var normalizationJob: Job? = null
    private var wasPreviouslyPaused: Boolean = false
    private var stagingAudioProcessor: StereoBalanceAudioProcessor? = null
    private val playerProcessors = IdentityHashMap<ExoPlayer, StereoBalanceAudioProcessor>()
    @Volatile
    private var latestLibrarySnapshot: LibraryTreeSnapshot = LibraryTreeSnapshot()
    private val subscribedParentIds: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    private var didAttemptBrowseScan = false

    private lateinit var crossfadeEngine: CrossfadeEngine
    private lateinit var widgetController: PlaybackServiceWidgetController
    private var routeObserver: RouteObserver? = null
    private var shakeSkipDetector: ShakeSkipDetector? = null

    private fun appContainer() = (application as? SonicBloomApplication)?.container

    private fun wrapSessionPlayer(player: ExoPlayer): CrossfadeSafeForwardingPlayer =
        CrossfadeSafeForwardingPlayer(
            wrappedPlayer = player,
            resolveCrossfade = { command ->
                if (command != CrossfadeCommand.PLAY) resumeFadeJob?.cancel()
                crossfadeEngine.resolveBeforeCommand(command)
            },
            onPauseWithFade = {
                if (flags.fadeOnPauseEnabled && !crossfadeEngine.isCrossfading && player.isPlaying) {
                    crossfadeEngine.fadeOutAndPause(player) { wasPreviouslyPaused = true }
                    true
                } else false
            }
        )

    private fun handleShakeSkipGesture() {
        val player = activePlayer ?: return
        if (!player.isPlaying) return
        val sessionPlayer = mediaSession?.player ?: return
        if (sessionPlayer.hasNextMediaItem() || crossfadeEngine.isCrossfading) {
            sessionPlayer.seekToNextMediaItem()
        } else if (sessionPlayer.mediaItemCount > 0) {
            sessionPlayer.seekTo(0, 0L)
        }
        val currentSessionPlayer = mediaSession?.player
        if (currentSessionPlayer != null) {
            if (currentSessionPlayer.playbackState == Player.STATE_IDLE) currentSessionPlayer.prepare()
            if (!currentSessionPlayer.isPlaying) currentSessionPlayer.play()
        }
        widgetController.pushWidgetUpdate()
    }

    private fun handleExternalAudioDeviceConnected() {
        serviceScope.launch {
            val player = activePlayer ?: return@launch
            if (player.isPlaying) return@launch
            if (player.mediaItemCount == 0) widgetController.restoreSavedQueueIntoPlayer(player)
            if (player.mediaItemCount > 0) {
                if (player.playbackState == Player.STATE_IDLE) player.prepare()
                player.play()
                widgetController.pushWidgetUpdate()
            }
        }
    }

    private val audioSessionListener = object : Player.Listener {
        @OptIn(UnstableApi::class)
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (!crossfadeEngine.isCrossfading) {
                appContainer()?.audioEffectManager?.attachToAudioSession(audioSessionId)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                wasPreviouslyPaused = true
                resumeFadeJob?.cancel()
                val outgoingEndedForCrossfade = crossfadeEngine.isCrossfading &&
                    activePlayer?.playbackState == Player.STATE_ENDED &&
                    stagingPlayer?.playWhenReady == true
                if (crossfadeEngine.isCrossfading && !outgoingEndedForCrossfade) {
                    crossfadeEngine.cancelActiveCrossfade()
                } else if (!crossfadeEngine.isCrossfading) {
                    activePlayer?.volume = 1f
                }
            }
            if (isPlaying) {
                widgetController.cancelWidgetNotificationIfPlaying()
                if (flags.softResumeFadeIn && wasPreviouslyPaused && !crossfadeEngine.isCrossfading) {
                    triggerSoftResumeFadeIn(activePlayer)
                }
                wasPreviouslyPaused = false
                crossfadeEngine.startMonitor()
                startSilenceTransitionMonitor()
            } else {
                crossfadeEngine.stopMonitor()
                silenceMonitorJob?.cancel()
            }
            shakeSkipDetector?.updateRegistration()
            widgetController.pushWidgetUpdate()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (crossfadeEngine.suppressNextTransitionCancel) {
                crossfadeEngine.suppressNextTransitionCancel = false
            } else if (crossfadeEngine.isCrossfading) {
                crossfadeEngine.cancelActiveCrossfade()
            }
            updateTrackNormalization(mediaItem?.mediaId)
            widgetController.updateCustomLayout()
            widgetController.pushWidgetUpdate()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            widgetController.updateCustomLayout()
        }

        override fun onPlayerError(error: PlaybackException) {
            AppErrorLogger.logNonFatal(
                component = "PlaybackService",
                message = error.localizedMessage ?: "Audio service playback error.",
                throwable = error,
                severity = ErrorSeverity.ERROR,
                errorCodeHint = error.errorCodeName
            )
            if (crossfadeEngine.isCrossfading) crossfadeEngine.cancelActiveCrossfade()
            if (activePlayer?.isPlaying != true) widgetController.stopWidgetForegroundIfActive()
        }
    }

    private fun ensureBrowseLibraryLoaded() {
        if (didAttemptBrowseScan || latestLibrarySnapshot.tracks.isNotEmpty()) return
        didAttemptBrowseScan = true
        val container = appContainer() ?: return
        serviceScope.launch {
            runCatching { container.musicLibraryRepository.scanDeviceMediaStore() }
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        serviceCreatedElapsedMs = SystemClock.elapsedRealtime()
        widgetController = PlaybackServiceWidgetController(
            service = this,
            containerProvider = ::appContainer,
            mediaSessionProvider = { mediaSession },
            activePlayerProvider = { activePlayer },
            isCrossfadingProvider = { crossfadeEngine.isCrossfading },
            favoriteTrackIdsProvider = { favoriteTrackIds },
            setFavoriteTrackIds = { favoriteTrackIds = it }
        )
        widgetController.ensureWidgetNotificationChannel()

        val container = appContainer()
        val primaryProcessor = container?.stereoBalanceAudioProcessor?.apply {
            isMeterPublisher = true
            externalMeterTapActive = true
        }
        if (primaryProcessor != null && stagingAudioProcessor == null) {
            stagingAudioProcessor = StereoBalanceAudioProcessor(
                externalMeterRef = primaryProcessor.sharedMeterReference()
            ).apply {
                isMeterPublisher = false
                externalMeterTapActive = true
                PlaybackServiceEngineHelper.syncProcessorFromPrimary(primaryProcessor, this)
            }
        }

        crossfadeEngine = CrossfadeEngine(
            serviceScope = serviceScope,
            activePlayerProvider = { activePlayer },
            stagingPlayerProvider = { stagingPlayer },
            processorForPlayer = { p -> playerProcessors[p] },
            createStagingPlayer = { outgoing ->
                val existingStaging = stagingPlayer
                if (existingStaging != null) {
                    existingStaging to playerProcessors[existingStaging]
                } else {
                    val incomingProcessor = if (playerProcessors[outgoing] === primaryProcessor) {
                        stagingAudioProcessor
                    } else {
                        primaryProcessor
                    }
                    val built = buildConfiguredPlayer(handleAudioFocus = false, audioProcessor = incomingProcessor)
                        .also { stagingPlayer = it }
                    built to incomingProcessor
                }
            },
            syncProcessorSettings = { target ->
                if (primaryProcessor != null && target !== primaryProcessor) {
                    PlaybackServiceEngineHelper.syncProcessorFromPrimary(primaryProcessor, target)
                }
            },
            audioEffectManagerProvider = { container?.audioEffectManager },
            isZeroGapAlbumMode = { flags.zeroGapAlbumMode },
            getCrossfadeSeconds = { flags.crossfadeSeconds },
            getSkipSilenceEnabled = { flags.skipSilenceEnabled },
            getCrossfadeCurve = { flags.crossfadeCurvePreset },
            onCommitDeckSwap = { outgoing, incoming ->
                mediaSession?.player = wrapSessionPlayer(incoming)
                activePlayer = incoming
                stagingPlayer = outgoing
            },
            onAfterCommit = { incoming ->
                updateTrackNormalization(incoming.currentMediaItem?.mediaId)
                widgetController.updateCustomLayout()
                widgetController.pushWidgetUpdate()
            },
            attachSessionListener = { p -> p.addListener(audioSessionListener) },
            detachSessionListener = { p -> p.removeListener(audioSessionListener) },
            onCrossfadeProgress = { incomingId, incomingTitle, progress, remainingMs ->
                _crossfadePreviewFlow.value = if (incomingId != null && progress > 0f) {
                    CrossfadePreviewState(
                        isActive = true,
                        incomingTrackId = incomingId,
                        incomingTitle = incomingTitle,
                        progress = progress,
                        remainingMs = remainingMs
                    )
                } else {
                    CrossfadePreviewState()
                }
            }
        )

        routeObserver = RouteObserver(
            context = this,
            serviceCreatedElapsedMs = serviceCreatedElapsedMs,
            isAutoPlayEnabled = { flags.bluetoothAutoPlayEnabled },
            onExternalDeviceConnected = ::handleExternalAudioDeviceConnected
        ).also { it.register() }

        shakeSkipDetector = ShakeSkipDetector(
            context = this,
            isEnabledAndPlaying = { flags.shakeToSkipEnabled && activePlayer?.isPlaying == true },
            onShakeSkipTriggered = ::handleShakeSkipGesture
        )

        val player = buildConfiguredPlayer(handleAudioFocus = true, audioProcessor = primaryProcessor)
        player.addListener(audioSessionListener)
        if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            container?.audioEffectManager?.attachToAudioSession(player.audioSessionId)
        }

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val sessionCallback = PlaybackServiceLibraryCallbacks.createSessionCallback(
            serviceScope = serviceScope,
            containerProvider = ::appContainer,
            snapshotProvider = { latestLibrarySnapshot },
            favoriteTrackIdsProvider = { favoriteTrackIds },
            subscribedParentIds = subscribedParentIds,
            ensureBrowseLibraryLoaded = ::ensureBrowseLibraryLoaded,
            updateCustomLayout = { widgetController.updateCustomLayout() }
        )

        activePlayer = player
        mediaSession = MediaLibrarySession.Builder(this, wrapSessionPlayer(player), sessionCallback)
            .setSessionActivity(sessionActivityIntent)
            .build()

        if (container != null) {
            PlaybackServiceObservers.bindAll(
                serviceScope = serviceScope,
                container = container,
                flags = flags,
                stagingAudioProcessorProvider = { stagingAudioProcessor },
                activePlayerProvider = { activePlayer },
                stagingPlayerProvider = { stagingPlayer },
                mediaSessionProvider = { mediaSession },
                subscribedParentIds = subscribedParentIds,
                favoriteTrackIdsProvider = { favoriteTrackIds },
                setFavoriteTrackIds = { favoriteTrackIds = it },
                onLibrarySnapshot = { latestLibrarySnapshot = it },
                widgetController = widgetController,
                crossfadeEngine = crossfadeEngine,
                shakeSkipDetectorProvider = { shakeSkipDetector },
                startSilenceMonitor = ::startSilenceTransitionMonitor,
                cancelSilenceMonitor = { silenceMonitorJob?.cancel() },
                updateTrackNormalization = ::updateTrackNormalization
            )
        }
        widgetController.updateCustomLayout()
    }

    private fun buildConfiguredPlayer(
        handleAudioFocus: Boolean = true,
        audioProcessor: StereoBalanceAudioProcessor? = appContainer()?.stereoBalanceAudioProcessor
    ): ExoPlayer = PlaybackServiceEngineHelper.buildConfiguredPlayer(
        context = this,
        handleAudioFocus = handleAudioFocus,
        audioProcessor = audioProcessor,
        skipSilenceEnabled = flags.skipSilenceEnabled,
        playbackSpeed = flags.playbackSpeed,
        playbackPitch = flags.playbackPitch,
        onRegisterProcessor = { player, proc -> playerProcessors[player] = proc }
    )

    private fun startSilenceTransitionMonitor() {
        silenceMonitorJob?.cancel()
        silenceMonitorJob = PlaybackServiceObservers.launchSilenceMonitor(
            serviceScope = serviceScope,
            enabledProvider = { flags.silenceAwareTransitionsEnabled },
            activePlayerProvider = { activePlayer },
            processorForPlayer = { p -> playerProcessors[p] },
            isCrossfading = { crossfadeEngine.isCrossfading }
        )
    }

    private fun updateTrackNormalization(trackId: String?) {
        normalizationJob?.cancel()
        normalizationJob = PlaybackServiceObservers.launchNormalizationUpdate(
            serviceScope, appContainer(), flags.normalizationEnabled, trackId
        ) { activePlayer }
    }

    private fun triggerSoftResumeFadeIn(player: ExoPlayer?) {
        resumeFadeJob?.cancel()
        resumeFadeJob = PlaybackServiceObservers.launchSoftResumeFadeIn(serviceScope, player) { crossfadeEngine.isCrossfading }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_WIDGET_PLAY_PAUSE || action == ACTION_WIDGET_NEXT ||
            action == ACTION_WIDGET_PREVIOUS || action == ACTION_WIDGET_TOGGLE_FAVORITE
        ) {
            val player = activePlayer
            if (!widgetController.widgetForegroundActive && (player == null || !player.isPlaying)) {
                widgetController.ensureWidgetForegroundStarted()
            }
            serviceScope.launch { widgetController.handleWidgetCommand(action, startId) }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    @OptIn(UnstableApi::class)
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        if (!isTrustedMediaController(controllerInfo, packageName)) {
            AppErrorLogger.logNonFatal("PlaybackService", "Rejected untrusted MediaSession controller: ${controllerInfo.packageName}", severity = ErrorSeverity.WARNING)
            return null
        }
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        appContainer()?.playbackController?.flushSessionCheckpointAsync()
        routeObserver?.unregister()
        routeObserver = null
        shakeSkipDetector?.release()
        shakeSkipDetector = null
        crossfadeEngine.release()
        _crossfadePreviewFlow.value = CrossfadePreviewState()
        resumeFadeJob?.cancel()
        silenceMonitorJob?.cancel()
        normalizationJob?.cancel()
        serviceScope.cancel()
        appContainer()?.audioEffectManager?.releaseEffects()
        activePlayer?.removeListener(audioSessionListener)
        stagingPlayer?.removeListener(audioSessionListener)
        mediaSession?.release()
        activePlayer?.release()
        stagingPlayer?.release()
        playerProcessors.clear()
        mediaSession = null
        activePlayer = null
        stagingPlayer = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_WIDGET_PLAY_PAUSE = "com.sonicbloom.player.widget.ACTION_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.sonicbloom.player.widget.ACTION_NEXT"
        const val ACTION_WIDGET_PREVIOUS = "com.sonicbloom.player.widget.ACTION_PREVIOUS"
        const val ACTION_WIDGET_TOGGLE_FAVORITE = "com.sonicbloom.player.widget.ACTION_TOGGLE_FAVORITE"
        const val CUSTOM_CMD_TOGGLE_FAVORITE = "com.sonicbloom.player.action.TOGGLE_FAVORITE"
        const val CUSTOM_CMD_CYCLE_REPEAT = "com.sonicbloom.player.action.CYCLE_REPEAT"
        private val _crossfadePreviewFlow = MutableStateFlow(CrossfadePreviewState())
        val crossfadePreviewFlow: StateFlow<CrossfadePreviewState> = _crossfadePreviewFlow
        @OptIn(UnstableApi::class)
        internal fun isTrustedMediaController(controllerInfo: MediaSession.ControllerInfo, selfPackage: String): Boolean =
            PlaybackServiceLibraryCallbacks.isTrustedMediaController(controllerInfo, selfPackage)
        internal fun isTrustedControllerCaller(isPlatformTrusted: Boolean, controllerPackage: String?, selfPackage: String): Boolean =
            PlaybackServiceLibraryCallbacks.isTrustedControllerCaller(isPlatformTrusted, controllerPackage, selfPackage)
        fun shouldSkipCrossfadeForAlbum(zeroGapAlbumMode: Boolean, outgoingAlbum: String?, incomingAlbum: String?): Boolean =
            PlaybackServiceEngineHelper.shouldSkipCrossfadeForAlbum(zeroGapAlbumMode, outgoingAlbum, incomingAlbum)
    }
}
