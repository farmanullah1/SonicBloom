package com.example.playback

import com.example.data.local.PreferencesRepository
import com.example.data.repository.MusicLibraryRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

data class SessionCheckpointPayload(
    val queueTrackIds: List<String>,
    val historyTrackIds: List<String>,
    val currentIndex: Int,
    val positionMs: Long,
    val lastTrackTitle: String,
    val lastTrackArtist: String,
    val lastTrackArtUri: String?,
    val isPlaying: Boolean
)

/**
 * Persists playback queue snapshots and resume checkpoints strictly off the main thread using a
 * debounced IO collector plus non-blocking [flushAsync] for immediate state transitions or
 * service teardown.
 */
@OptIn(FlowPreview::class)
class SessionCheckpointStore(
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    debounceMs: Long = 1500L
) {
    private val ioScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val writeMutex = Mutex()
    private val latestSeq = AtomicLong(0L)
    private val lastPersistedSeq = AtomicLong(0L)
    private val latestPayload = AtomicReference<SessionCheckpointPayload?>(null)
    private val updates = MutableSharedFlow<Long>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    init {
        ioScope.launch {
            updates
                .debounce(debounceMs)
                .collect {
                    persistLatestIfNeeded()
                }
        }
    }

    fun schedule(payload: SessionCheckpointPayload) {
        latestPayload.set(payload)
        latestSeq.incrementAndGet()
        updates.tryEmit(latestSeq.get())
    }

    fun flushAsync(payload: SessionCheckpointPayload? = null) {
        if (payload != null) {
            latestPayload.set(payload)
            latestSeq.incrementAndGet()
        }
        ioScope.launch {
            persistLatestIfNeeded()
        }
    }

    suspend fun flushNow(payload: SessionCheckpointPayload? = null) {
        if (payload != null) {
            latestPayload.set(payload)
            latestSeq.incrementAndGet()
        }
        persistLatestIfNeeded()
    }

    private suspend fun persistLatestIfNeeded() {
        writeMutex.withLock {
            val targetSeq = latestSeq.get()
            val payload = latestPayload.get() ?: return
            if (targetSeq <= lastPersistedSeq.get()) return
            libraryRepository.saveSessionQueue(
                queueTrackIds = payload.queueTrackIds,
                historyTrackIds = payload.historyTrackIds
            )
            preferencesRepository.savePlaybackSession(
                queueTrackIds = emptyList(),
                currentIndex = payload.currentIndex,
                positionMs = payload.positionMs,
                lastTrackTitle = payload.lastTrackTitle,
                lastTrackArtist = payload.lastTrackArtist,
                lastTrackArtUri = payload.lastTrackArtUri,
                isPlaying = payload.isPlaying,
                queueHistoryIds = emptyList()
            )
            lastPersistedSeq.set(targetSeq)
        }
    }

    fun close() {
        ioScope.cancel()
    }
}
