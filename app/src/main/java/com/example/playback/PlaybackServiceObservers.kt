package com.example.playback

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaLibraryService
import com.example.AppContainer
import com.example.data.local.PlayerPreferences
import com.example.data.model.CrossfadeCurvePreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal data class ServicePlaybackFlags(
    var crossfadeSeconds: Int = 0,
    var crossfadeCurvePreset: CrossfadeCurvePreset = CrossfadeCurvePreset.EQUAL_POWER,
    var normalizationEnabled: Boolean = false,
    var skipSilenceEnabled: Boolean = false,
    var playbackSpeed: Float = 1.0f,
    var playbackPitch: Float = 1.0f,
    var bluetoothAutoPlayEnabled: Boolean = false,
    var shakeToSkipEnabled: Boolean = false,
    var zeroGapAlbumMode: Boolean = true,
    var softResumeFadeIn: Boolean = true,
    var fadeOnPauseEnabled: Boolean = true,
    var silenceAwareTransitionsEnabled: Boolean = false
)

/**
 * Extracted reactive observers and background transition monitors for [SonicBloomPlaybackService].
 */
internal object PlaybackServiceObservers {

    @OptIn(UnstableApi::class)
    fun bindAll(
        serviceScope: CoroutineScope,
        container: AppContainer,
        flags: ServicePlaybackFlags,
        stagingAudioProcessorProvider: () -> StereoBalanceAudioProcessor?,
        activePlayerProvider: () -> ExoPlayer?,
        stagingPlayerProvider: () -> ExoPlayer?,
        mediaSessionProvider: () -> MediaLibraryService.MediaLibrarySession?,
        subscribedParentIds: MutableSet<String>,
        favoriteTrackIdsProvider: () -> Set<String>,
        setFavoriteTrackIds: (Set<String>) -> Unit,
        onLibrarySnapshot: (LibraryTreeSnapshot) -> Unit,
        widgetController: PlaybackServiceWidgetController,
        crossfadeEngine: CrossfadeEngine,
        shakeSkipDetectorProvider: () -> ShakeSkipDetector?,
        startSilenceMonitor: () -> Unit,
        cancelSilenceMonitor: () -> Unit,
        updateTrackNormalization: (String?) -> Unit
    ) {
        serviceScope.launch {
            combine(
                container.musicLibraryRepository.allTracks,
                container.musicLibraryRepository.playlists,
                container.musicLibraryRepository.customSmartPlaylists,
                container.musicLibraryRepository.queueSnapshots
            ) { tracks, playlists, customSmart, workspaces ->
                LibraryTreeSnapshot(tracks, playlists, customSmart, workspaces)
            }.collect { snapshot ->
                onLibrarySnapshot(snapshot)
                val newFavs = snapshot.tracks.filter { it.isFavorite }.map { it.id }.toSet()
                if (newFavs != favoriteTrackIdsProvider()) {
                    setFavoriteTrackIds(newFavs)
                    widgetController.updateCustomLayout()
                    widgetController.pushWidgetUpdate()
                }
                val session = mediaSessionProvider()
                if (session != null && subscribedParentIds.isNotEmpty()) {
                    synchronized(subscribedParentIds) { subscribedParentIds.toList() }.forEach { parentId ->
                        session.notifyChildrenChanged(
                            parentId,
                            SonicBloomMediaLibraryTree.getChildCount(snapshot, parentId),
                            null
                        )
                    }
                }
            }
        }

        serviceScope.launch {
            val primaryProcessor = container.stereoBalanceAudioProcessor
            combine(
                container.musicLibraryRepository.autoEqProfiles,
                container.preferencesRepository.preferences.map { it.selectedAutoEqProfileName }.distinctUntilChanged()
            ) { profiles, selectedName -> profiles to selectedName }
                .collect { (profiles, selectedName) ->
                    container.audioEffectManager.updateAutoEqProfiles(profiles)
                    if (selectedName != null && container.audioEffectManager.state.value.activeAutoEqProfileName != selectedName) {
                        container.audioEffectManager.applyAutoEqProfileByName(selectedName)
                    } else if (selectedName == null && container.audioEffectManager.state.value.activeAutoEqProfileName != null) {
                        container.audioEffectManager.applyAutoEqProfile(null)
                    }
                    stagingAudioProcessorProvider()?.setParametricFilters(
                        primaryProcessor.getParametricFilters(),
                        primaryProcessor.getParametricPreampDb()
                    )
                }
        }

        serviceScope.launch {
            val primary = container.stereoBalanceAudioProcessor
            container.preferencesRepository.preferences.collect { prefs ->
                applyPreferences(
                    prefs = prefs,
                    flags = flags,
                    primary = primary,
                    stagingProcessor = stagingAudioProcessorProvider(),
                    activePlayer = activePlayerProvider(),
                    stagingPlayer = stagingPlayerProvider(),
                    container = container,
                    crossfadeEngine = crossfadeEngine,
                    shakeSkipDetector = shakeSkipDetectorProvider(),
                    startSilenceMonitor = startSilenceMonitor,
                    cancelSilenceMonitor = cancelSilenceMonitor,
                    updateTrackNormalization = updateTrackNormalization
                )
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun applyPreferences(
        prefs: PlayerPreferences,
        flags: ServicePlaybackFlags,
        primary: StereoBalanceAudioProcessor,
        stagingProcessor: StereoBalanceAudioProcessor?,
        activePlayer: ExoPlayer?,
        stagingPlayer: ExoPlayer?,
        container: AppContainer,
        crossfadeEngine: CrossfadeEngine,
        shakeSkipDetector: ShakeSkipDetector?,
        startSilenceMonitor: () -> Unit,
        cancelSilenceMonitor: () -> Unit,
        updateTrackNormalization: (String?) -> Unit
    ) {
        flags.crossfadeSeconds = prefs.crossfadeSeconds
        flags.crossfadeCurvePreset = prefs.crossfadeCurvePreset
        flags.normalizationEnabled = prefs.volumeNormalizationEnabled
        flags.skipSilenceEnabled = prefs.skipSilenceEnabled
        flags.playbackSpeed = prefs.playbackSpeed
        flags.playbackPitch = prefs.playbackPitch
        flags.bluetoothAutoPlayEnabled = prefs.bluetoothAutoPlayEnabled
        flags.shakeToSkipEnabled = prefs.shakeToSkipEnabled
        flags.zeroGapAlbumMode = prefs.zeroGapAlbumMode
        flags.softResumeFadeIn = prefs.softResumeFadeIn
        flags.fadeOnPauseEnabled = prefs.fadeOnPauseEnabled
        flags.silenceAwareTransitionsEnabled = prefs.silenceAwareTransitionsEnabled

        if (flags.silenceAwareTransitionsEnabled && activePlayer?.isPlaying == true) {
            startSilenceMonitor()
        } else if (!flags.silenceAwareTransitionsEnabled) {
            cancelSilenceMonitor()
        }

        listOfNotNull(primary, stagingProcessor).forEach { processor ->
            processor.setBalance(prefs.stereoBalance)
            processor.setPreampDb(prefs.preampGainDb)
            processor.setMonoDownmix(prefs.monoDownmixEnabled)
            processor.setDspEqEnabled(prefs.eqEnabled)
            processor.setDspBandLevelsMb(prefs.dspBandLevelsMb)
            processor.setStereoWidth(prefs.stereoWidth)
            processor.setCrossfeed(prefs.crossfeedEnabled, prefs.crossfeedStrength)
            processor.setNightCompressorEnabled(prefs.nightCompressorEnabled)
            processor.setTubeWarmth(prefs.tubeWarmthStrength)
            processor.setRoomAmbience(prefs.roomAmbienceStrength)
            processor.setLoudnessMatchedEqAb(prefs.loudnessMatchedEqAb)
            processor.setSubBassMonoCutoffHz(prefs.subBassMonoCutoffHz)
            processor.setTiltEqDb(prefs.tiltEqDb)
            processor.setVolumeCapDb(prefs.volumeCapDb)
            processor.setStereoSwapChannels(prefs.stereoSwapChannels)
            processor.setPhaseInvertEnabled(prefs.phaseInvertEnabled)
        }
        stagingProcessor?.setParametricFilters(primary.getParametricFilters(), primary.getParametricPreampDb())
        shakeSkipDetector?.updateRegistration()

        val targetParams = PlaybackParameters(prefs.playbackSpeed, prefs.playbackPitch)
        activePlayer?.let { player ->
            player.skipSilenceEnabled = prefs.skipSilenceEnabled
            if (player.playbackParameters != targetParams) player.playbackParameters = targetParams
        }
        stagingPlayer?.let { staging ->
            staging.skipSilenceEnabled = prefs.skipSilenceEnabled
            staging.playbackParameters = targetParams
        }

        container.audioEffectManager.setNormalizationEnabled(prefs.volumeNormalizationEnabled)
        if (prefs.volumeNormalizationEnabled) updateTrackNormalization(activePlayer?.currentMediaItem?.mediaId)

        if (prefs.crossfadeSeconds <= 0 && crossfadeEngine.isCrossfading) {
            crossfadeEngine.cancelActiveCrossfade()
        } else if (prefs.crossfadeSeconds > 0 && activePlayer?.isPlaying == true) {
            crossfadeEngine.startMonitor()
        }
    }

    fun launchSilenceMonitor(
        serviceScope: CoroutineScope,
        enabledProvider: () -> Boolean,
        activePlayerProvider: () -> ExoPlayer?,
        processorForPlayer: (ExoPlayer) -> StereoBalanceAudioProcessor?,
        isCrossfading: () -> Boolean
    ): Job? {
        if (!enabledProvider()) return null
        return serviceScope.launch {
            while (true) {
                delay(250L)
                val player = activePlayerProvider() ?: break
                if (!player.isPlaying) break
                val duration = player.duration
                if (duration <= 0L || isCrossfading()) continue
                val remaining = duration - player.currentPosition
                val proc = processorForPlayer(player) ?: continue
                val meter = proc.meterSlot
                if (PlaybackServiceEngineHelper.shouldTriggerSilenceAwareAdvance(
                        enabled = enabledProvider(),
                        remainingMs = remaining,
                        durationMs = duration,
                        peakLinear = meter.peakLinear,
                        leftLevel = meter.leftLevel,
                        rightLevel = meter.rightLevel
                    ) && player.hasNextMediaItem()
                ) {
                    player.seekToNextMediaItem()
                    break
                }
            }
        }
    }

    fun launchNormalizationUpdate(
        serviceScope: CoroutineScope,
        container: AppContainer?,
        normalizationEnabled: Boolean,
        trackId: String?,
        activePlayerProvider: () -> ExoPlayer?
    ): Job? {
        container ?: return null
        if (!normalizationEnabled || trackId.isNullOrBlank()) {
            container.audioEffectManager.updateTrackNormalizationGain(0f)
            return null
        }
        return serviceScope.launch {
            val cachedGain = container.musicLibraryRepository.getTrackNormalizationGainDb(trackId)
            if (activePlayerProvider()?.currentMediaItem?.mediaId != trackId) return@launch
            container.audioEffectManager.updateTrackNormalizationGain(cachedGain)
            if (cachedGain == 0f) {
                val track = container.musicLibraryRepository.allTracks.first().find { it.id == trackId }
                if (track != null) {
                    val waveform = container.musicLibraryRepository.getOrExtractWaveform(track)
                    if (activePlayerProvider()?.currentMediaItem?.mediaId == trackId) {
                        container.audioEffectManager.updateTrackNormalizationGain(waveform.suggestedGainDb)
                    }
                }
            }
        }
    }

    fun launchSoftResumeFadeIn(
        serviceScope: CoroutineScope,
        player: ExoPlayer?,
        isCrossfading: () -> Boolean
    ): Job? {
        player ?: return null
        return serviceScope.launch {
            try {
                for (step in 0..7) {
                    if (!player.isPlaying || isCrossfading()) return@launch
                    player.volume = (0.15f + 0.85f * (step / 7f)).coerceIn(0.15f, 1.0f)
                    if (step < 7) delay(50L)
                }
            } finally {
                if (!isCrossfading()) player.volume = 1.0f
            }
        }
    }
}
