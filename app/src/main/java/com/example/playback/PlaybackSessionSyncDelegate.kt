package com.example.playback

import android.content.Context
import androidx.media3.session.MediaController
import com.example.data.local.PreferencesRepository
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioTrack
import com.example.data.model.RepeatModeOption
import com.example.data.repository.MusicLibraryRepository
import com.example.playback.QueueCoordinator.Companion.toMediaItem
import com.example.widget.SonicBloomWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

internal class PlaybackSessionSyncDelegate(
    private val context: Context,
    private val scope: CoroutineScope,
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val stereoBalanceAudioProcessor: StereoBalanceAudioProcessor,
    private val activePlayerProvider: () -> MediaController?,
    private val rawControllerProvider: () -> MediaController?,
    private val stateProvider: () -> PlaybackUiState,
    private val updateState: ((PlaybackUiState) -> PlaybackUiState) -> Unit,
    private val liveAudioMeter: MutableStateFlow<AudioMeterSnapshot>,
    private val trackLookupProvider: () -> Map<String, AudioTrack>,
    private val hasPendingPlayRequest: () -> Boolean,
    private val setLastActiveMediaId: (String?) -> Unit,
    private val appendInfiniteRadioIfNeeded: () -> Unit
) {
    private val resolvedArtByTrackId = ConcurrentHashMap<String, String?>()
    private val checkpointStore = SessionCheckpointStore(
        libraryRepository = libraryRepository,
        preferencesRepository = preferencesRepository
    )

    private var positionTickerJob: Job? = null
    private var lastRecordedTrackId: String? = null
    var hasAttemptedSessionRestore = false
        private set
    private var isRestoringSession = false
    private var accumulatedListeningMs = 0L
    private var lastTickWallMs = 0L

    fun markTickStart() {
        lastTickWallMs = System.currentTimeMillis()
    }

    fun getResolvedArt(trackId: String): String? = resolvedArtByTrackId[trackId]

    fun startPositionTicker() {
        positionTickerJob?.cancel()
        lastTickWallMs = System.currentTimeMillis()
        positionTickerJob = scope.launch {
            var meterTicks = 0
            while (true) {
                val player = rawControllerProvider()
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

                    liveAudioMeter.value = stereoBalanceAudioProcessor.getMeterSnapshot()
                    meterTicks++
                    if (meterTicks % 3 == 0) {
                        val curState = stateProvider()
                        val dur = player.duration.takeIf { it > 0L }
                            ?: curState.currentTrack?.durationMs
                            ?: 0L
                        var pos = player.currentPosition.coerceAtLeast(0L)
                        val startMs = curState.loopStartMs
                        val endMs = curState.loopEndMs
                        if (AbLoopCoordinator.shouldWrapToLoopStart(pos, startMs, endMs) && startMs != null) {
                            player.seekTo(startMs)
                            pos = startMs
                        }
                        if (curState.infiniteRadioEnabled &&
                            curState.repeatMode == RepeatModeOption.OFF &&
                            !player.hasNextMediaItem() &&
                            dur > 10_000L &&
                            (dur - pos) in 100L..4500L
                        ) {
                            appendInfiniteRadioIfNeeded()
                        }
                        updateState { it.copy(positionMs = pos, durationMs = dur) }
                        if (meterTicks % 45 == 0) {
                            persistLongTrackResumePosition(stateProvider().currentTrack, pos, dur)
                        }
                        persistSessionSnapshot(force = false)
                    }
                }
                delay(70L)
            }
        }
    }

    fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    fun restoreSavedSessionIfIdle(autoPlayAfterRestore: Boolean = false) {
        if (isRestoringSession) return
        val initialPlayer = activePlayerProvider() ?: return
        if (initialPlayer.mediaItemCount > 0 || hasPendingPlayRequest()) return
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
                val livePlayer = activePlayerProvider() ?: return@launch
                if (livePlayer.mediaItemCount > 0 || hasPendingPlayRequest() || livePlayer.isPlaying) {
                    return@launch
                }
                hasAttemptedSessionRestore = true
                val byId = availableTracks.associateBy { it.id }
                val restoredQueue = effectiveQueueIds.mapNotNull { byId[it] }
                if (restoredQueue.isEmpty()) return@launch

                val safeIndex = snapshot.currentIndex.coerceIn(0, restoredQueue.lastIndex)
                val currentTrack = restoredQueue[safeIndex]
                val clampedPos = snapshot.positionMs.coerceIn(0L, currentTrack.durationMs.coerceAtLeast(0L))
                setLastActiveMediaId(currentTrack.id)

                livePlayer.setMediaItems(restoredQueue.map { it.toMediaItem() }, safeIndex, clampedPos)
                livePlayer.prepare()
                if (autoPlayAfterRestore) {
                    livePlayer.play()
                }
                val restoredHistory = effectiveHistoryIds.mapNotNull { byId[it] }
                updateState {
                    it.copy(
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
                }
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

    fun syncFromPlayer() {
        val player = rawControllerProvider() ?: return
        val index = player.currentMediaItemIndex
        val mediaItem = player.currentMediaItem
        val lookup = trackLookupProvider()
        val currentQueueSnapshot = stateProvider().queue
        val resolvedQueue = if (player.mediaItemCount > 0) {
            (0 until player.mediaItemCount).mapNotNull { i ->
                val item = player.getMediaItemAt(i)
                val base = lookup[item.mediaId] ?: currentQueueSnapshot.find { it.id == item.mediaId }
                if (base != null && base.albumArtUri == null && resolvedArtByTrackId[base.id] != null) {
                    base.copy(albumArtUri = resolvedArtByTrackId[base.id])
                } else base
            }
        } else {
            emptyList()
        }
        val currentTrack = mediaItem?.let { item ->
            val base = lookup[item.mediaId] ?: resolvedQueue.find { it.id == item.mediaId }
            if (base != null && base.albumArtUri == null && resolvedArtByTrackId[base.id] != null) {
                base.copy(albumArtUri = resolvedArtByTrackId[base.id])
            } else base
        }
        val dur = player.duration.takeIf { it > 0L } ?: currentTrack?.durationMs ?: 0L
        val posMs = player.currentPosition.coerceAtLeast(0L)
        updateState {
            it.copy(
                queue = resolvedQueue,
                currentIndex = index,
                currentTrack = currentTrack,
                isPlaying = player.isPlaying,
                positionMs = posMs,
                durationMs = dur
            )
        }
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

    fun resolveMissingArtworkForCurrent(track: AudioTrack) {
        if (track.albumArtUri != null || resolvedArtByTrackId.containsKey(track.id)) return
        scope.launch {
            val resolved = libraryRepository.resolveEmbeddedArtworkIfMissing(track)
            resolvedArtByTrackId[track.id] = resolved
            if (resolved != null) {
                updateState { state ->
                    val updatedQueue = state.queue.map {
                        if (it.id == track.id && it.albumArtUri == null) it.copy(albumArtUri = resolved) else it
                    }
                    val current = state.currentTrack
                    val updatedCurrent = if (current?.id == track.id && current.albumArtUri == null) {
                        current.copy(albumArtUri = resolved)
                    } else current
                    state.copy(queue = updatedQueue, currentTrack = updatedCurrent)
                }
                val snapshot = stateProvider()
                val updatedCurrent = snapshot.currentTrack
                if (updatedCurrent?.id == track.id) {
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

    private fun buildCheckpointPayload(): SessionCheckpointPayload {
        val state = stateProvider()
        val ids = state.queue.map { it.id }
        val idx = state.currentIndex.coerceAtLeast(0)
        val pos = rawControllerProvider()?.currentPosition?.coerceAtLeast(0L) ?: state.positionMs
        val cur = state.currentTrack
        val historyIds = state.queueHistory.map { it.id }
        return SessionCheckpointPayload(
            queueTrackIds = ids,
            historyTrackIds = historyIds,
            currentIndex = idx,
            positionMs = pos,
            lastTrackTitle = cur?.title.orEmpty(),
            lastTrackArtist = cur?.artist.orEmpty(),
            lastTrackArtUri = cur?.albumArtUri,
            isPlaying = state.isPlaying
        )
    }

    fun persistSessionSnapshot(force: Boolean) {
        val payload = buildCheckpointPayload()
        if (force) {
            checkpointStore.flushAsync(payload)
        } else {
            checkpointStore.schedule(payload)
        }
    }

    fun flushSessionCheckpointAsync() {
        val state = stateProvider()
        val payload = if (state.queue.isNotEmpty() || state.currentTrack != null) {
            buildCheckpointPayload()
        } else {
            null
        }
        checkpointStore.flushAsync(payload)
    }

    fun recordCurrentTrackPlay(explicitTrack: AudioTrack? = null) {
        val track = explicitTrack ?: stateProvider().currentTrack ?: return
        if (track.id == lastRecordedTrackId) return
        lastRecordedTrackId = track.id
        scope.launch {
            libraryRepository.recordPlayback(track.id)
            libraryRepository.recordDailyListening(0L, incrementPlay = true)
        }
    }

    fun flushAccumulatedListeningStats() {
        val delta = accumulatedListeningMs
        if (delta <= 0L) return
        accumulatedListeningMs = 0L
        scope.launch {
            libraryRepository.recordDailyListening(delta, incrementPlay = false)
        }
    }

    fun persistLongTrackResumePosition(
        track: AudioTrack?,
        positionMs: Long,
        durationMs: Long
    ) {
        if (track == null || durationMs < PlaybackController.LONG_TRACK_THRESHOLD_MS) return
        val saveValue = when {
            positionMs >= durationMs - 15_000L -> 0L
            positionMs > 10_000L -> positionMs
            else -> return
        }
        scope.launch {
            libraryRepository.saveTrackResumePosition(track.id, saveValue)
        }
    }
}
