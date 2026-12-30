package com.example.playback

import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import com.example.data.model.AudioTrack
import com.example.data.model.TrackAnnotation
import com.example.data.model.normalizeArtistSkipKey
import com.example.ui.util.RadioMixGenerator

internal class QueueCoordinator(
    private val activePlayerProvider: () -> MediaController?,
    private val stateProvider: () -> PlaybackUiState,
    private val updateState: ((PlaybackUiState) -> PlaybackUiState) -> Unit,
    private val libraryTracksProvider: () -> List<AudioTrack>,
    private val playTracksCallback: (List<AudioTrack>, Int) -> Unit,
    private val syncFromPlayer: () -> Unit,
    private val stopPositionTicker: () -> Unit,
    private val resetActiveMediaId: () -> Unit,
    private val setLastActiveMediaId: (String) -> Unit,
    private val persistSessionSnapshot: (Boolean) -> Unit,
    private val radioMoodLockProvider: () -> String? = { null },
    private val radioSkippedArtistsProvider: () -> Set<String> = { emptySet() },
    private val annotationsProvider: () -> Map<String, TrackAnnotation> = { emptyMap() }
) {
    private var isExtendingRadioQueue = false

    fun jumpToHistoryTrack(track: AudioTrack) {
        val currentQueue = stateProvider().queue
        val existingIdx = currentQueue.indexOfFirst { it.id == track.id }
        if (existingIdx >= 0) {
            jumpToQueueIndex(existingIdx)
        } else {
            val combined = listOf(track) + currentQueue
            playTracksCallback(combined, 0)
        }
    }

    fun clearQueueHistory() {
        updateState { it.copy(queueHistory = emptyList()) }
        persistSessionSnapshot(true)
    }

    fun playNext(track: AudioTrack) {
        val player = activePlayerProvider() ?: run {
            playTracksCallback(listOf(track), 0)
            return
        }
        if (player.mediaItemCount == 0) {
            playTracksCallback(listOf(track), 0)
            return
        }
        val insertIndex = (player.currentMediaItemIndex + 1).coerceAtMost(player.mediaItemCount)
        player.addMediaItem(insertIndex, track.toMediaItem())
        updateState { current ->
            val currentQueue = current.queue.toMutableList()
            currentQueue.add(insertIndex.coerceAtMost(currentQueue.size), track)
            current.copy(queue = currentQueue)
        }
        persistSessionSnapshot(true)
    }

    fun playNextBatch(tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) return
        val player = activePlayerProvider() ?: run {
            playTracksCallback(tracks, 0)
            return
        }
        if (player.mediaItemCount == 0) {
            playTracksCallback(tracks, 0)
            return
        }
        val insertIndex = (player.currentMediaItemIndex + 1).coerceAtMost(player.mediaItemCount)
        player.addMediaItems(insertIndex, tracks.map { it.toMediaItem() })
        syncFromPlayer()
        persistSessionSnapshot(true)
    }

    fun addToQueue(track: AudioTrack) {
        val player = activePlayerProvider() ?: run {
            playTracksCallback(listOf(track), 0)
            return
        }
        if (player.mediaItemCount == 0) {
            playTracksCallback(listOf(track), 0)
            return
        }
        player.addMediaItem(track.toMediaItem())
        updateState { it.copy(queue = it.queue + track) }
        persistSessionSnapshot(true)
    }

    fun addTracksToQueue(tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) return
        val player = activePlayerProvider() ?: run {
            playTracksCallback(tracks, 0)
            return
        }
        if (player.mediaItemCount == 0) {
            playTracksCallback(tracks, 0)
            return
        }
        player.addMediaItems(tracks.map { it.toMediaItem() })
        syncFromPlayer()
        persistSessionSnapshot(true)
    }

    fun jumpToQueueIndex(index: Int) {
        val player = activePlayerProvider() ?: return
        if (index in 0 until player.mediaItemCount) {
            updateState { it.copy(errorMessage = null, loopStartMs = null, loopEndMs = null) }
            player.seekTo(index, 0L)
            player.prepare()
            player.play()
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val player = activePlayerProvider() ?: return
        if (fromIndex == toIndex) return
        if (fromIndex !in 0 until player.mediaItemCount || toIndex !in 0 until player.mediaItemCount) return
        player.moveMediaItem(fromIndex, toIndex)
        syncFromPlayer()
        persistSessionSnapshot(true)
    }

    fun removeFromQueue(index: Int) {
        val player = activePlayerProvider() ?: return
        if (index in 0 until player.mediaItemCount) {
            player.removeMediaItem(index)
            updateState { current ->
                val updated = current.queue.toMutableList()
                if (index in updated.indices) {
                    updated.removeAt(index)
                    current.copy(queue = updated)
                } else {
                    current
                }
            }
            syncFromPlayer()
            persistSessionSnapshot(true)
        }
    }

    fun togglePinQueueTrack(trackId: String) {
        if (trackId.isBlank()) return
        updateState { current ->
            val updated = if (current.pinnedTrackIds.contains(trackId)) {
                current.pinnedTrackIds - trackId
            } else {
                current.pinnedTrackIds + trackId
            }
            current.copy(pinnedTrackIds = updated)
        }
    }

    fun moveQueueItemToPlayNext(index: Int) {
        val player = activePlayerProvider() ?: return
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
        val player = activePlayerProvider() ?: return
        val last = player.mediaItemCount - 1
        if (index in 0 until last) {
            moveQueueItem(index, last)
        }
    }

    fun clearUnpinnedQueue() {
        val player = activePlayerProvider() ?: return
        val curIdx = player.currentMediaItemIndex
        val pinned = stateProvider().pinnedTrackIds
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
            persistSessionSnapshot(true)
        }
    }

    fun clearQueue() {
        val player = activePlayerProvider() ?: return
        player.stop()
        player.clearMediaItems()
        stopPositionTicker()
        resetActiveMediaId()
        updateState {
            it.copy(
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
        }
        persistSessionSnapshot(true)
    }

    fun restoreQueueSnapshot(
        tracks: List<AudioTrack>,
        index: Int,
        positionMs: Long,
        shouldPlay: Boolean,
        pinnedTrackIds: Set<String>
    ) {
        if (tracks.isEmpty()) return
        val safeIndex = index.coerceIn(0, tracks.lastIndex)
        val player = activePlayerProvider() ?: run {
            if (shouldPlay) {
                playTracksCallback(tracks, safeIndex)
            }
            updateState {
                val current = tracks[safeIndex]
                it.copy(
                    queue = tracks,
                    currentIndex = safeIndex,
                    currentTrack = current,
                    positionMs = positionMs.coerceIn(0L, current.durationMs.coerceAtLeast(0L)),
                    durationMs = current.durationMs,
                    pinnedTrackIds = pinnedTrackIds,
                    errorMessage = null
                )
            }
            return
        }
        val current = tracks[safeIndex]
        val clampedPos = positionMs.coerceIn(0L, current.durationMs.coerceAtLeast(0L))
        setLastActiveMediaId(current.id)
        player.setMediaItems(tracks.map { it.toMediaItem() }, safeIndex, clampedPos)
        player.prepare()
        if (shouldPlay) {
            player.play()
        }
        updateState {
            it.copy(
                queue = tracks,
                currentIndex = safeIndex,
                currentTrack = current,
                isPlaying = shouldPlay,
                positionMs = clampedPos,
                durationMs = current.durationMs,
                pinnedTrackIds = pinnedTrackIds,
                errorMessage = null
            )
        }
        persistSessionSnapshot(true)
    }

    fun reinsertQueueTrack(
        track: AudioTrack,
        targetIndex: Int,
        wasPinned: Boolean
    ) {
        val player = activePlayerProvider()
        if (player == null || player.mediaItemCount == 0) {
            updateState { current ->
                val updated = current.queue.toMutableList()
                val insertAt = targetIndex.coerceIn(0, updated.size)
                updated.add(insertAt, track)
                val updatedPinned = if (wasPinned) current.pinnedTrackIds + track.id else current.pinnedTrackIds
                current.copy(queue = updated, pinnedTrackIds = updatedPinned)
            }
            return
        }
        val insertAt = targetIndex.coerceIn(0, player.mediaItemCount)
        player.addMediaItem(insertAt, track.toMediaItem())
        if (wasPinned) {
            updateState { it.copy(pinnedTrackIds = it.pinnedTrackIds + track.id) }
        }
        syncFromPlayer()
        persistSessionSnapshot(true)
    }

    fun appendInfiniteRadioMixIfNeeded(autoPlayNext: Boolean) {
        if (isExtendingRadioQueue) return
        val player = activePlayerProvider() ?: return
        val state = stateProvider()
        val seed = state.currentTrack ?: state.queue.lastOrNull()
        val library = libraryTracksProvider()
        val skippedKeys = radioSkippedArtistsProvider().map(::normalizeArtistSkipKey).filter { it.isNotEmpty() }.toSet()
        val nonSkippedLibrary = if (skippedKeys.isEmpty()) library else {
            library.filter { normalizeArtistSkipKey(it.artist) !in skippedKeys }.ifEmpty { library }
        }
        val moodLock = radioMoodLockProvider()?.trim()?.takeIf { it.isNotEmpty() }
        val annotations = annotationsProvider()
        val steeredLibrary = if (moodLock == null) {
            nonSkippedLibrary
        } else {
            val matched = nonSkippedLibrary.filter { track ->
                annotations[track.id]?.moodTags.orEmpty().any { it.equals(moodLock, ignoreCase = true) }
            }
            if (matched.isNotEmpty()) matched else nonSkippedLibrary
        }
        val additions = RadioMixGenerator.buildContinuation(
            seedTrack = seed,
            currentQueue = state.queue,
            library = steeredLibrary,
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
            persistSessionSnapshot(true)
        } finally {
            isExtendingRadioQueue = false
        }
    }

    fun pushTrackToHistory(track: AudioTrack) {
        val current = stateProvider().queueHistory
        if (current.firstOrNull()?.id == track.id) return
        val updated = (listOf(track) + current.filterNot { it.id == track.id }).take(30)
        updateState { it.copy(queueHistory = updated) }
        persistSessionSnapshot(true)
    }

    companion object {
        fun AudioTrack.toMediaItem(): MediaItem {
            val metadataBuilder = MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
            runCatching { albumArtUri?.takeIf { it.isNotBlank() }?.toUri() }.getOrNull()?.let { art ->
                metadataBuilder.setArtworkUri(art)
            }
            val mediaUri = runCatching { contentUri.takeIf { it.isNotBlank() }?.toUri() }.getOrNull() ?: Uri.EMPTY
            return MediaItem.Builder()
                .setMediaId(id)
                .setUri(mediaUri)
                .setMediaMetadata(metadataBuilder.build())
                .build()
        }
    }
}
