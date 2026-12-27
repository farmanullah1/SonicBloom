package com.example.ui.viewmodel

import com.example.data.model.AudioTrack
import com.example.data.repository.MusicLibraryRepository
import com.example.diagnostics.AppErrorLogger
import com.example.playback.PlaybackController
import com.example.playback.PlaybackUiState
import com.example.ui.util.formatDurationMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

internal class PlaybackCommandsDelegate(
    private val scope: CoroutineScope,
    private val libraryRepository: MusicLibraryRepository,
    private val playbackController: PlaybackController,
    private val playbackStateProvider: () -> PlaybackUiState,
    private val libraryTracksProvider: () -> List<AudioTrack>,
    private val isPlaylistNameDuplicate: (String) -> Boolean,
    private val selectedTrackIdsFlow: MutableStateFlow<Set<String>>,
    private val emitEvent: suspend (UiEvent) -> Unit,
    private val tryEmitEvent: (UiEvent) -> Unit,
    private val onSaveBookmarkNote: (suspend (trackId: String, positionMs: Long, note: String?) -> Unit)? = null
) {
    fun playTracks(tracks: List<AudioTrack>, startIndex: Int = 0) {
        if (tracks.isEmpty()) {
            tryEmitEvent(UiEvent.ShowMessage("No playable tracks in this selection.", isError = true))
            return
        }
        val firstMime = tracks.getOrNull(startIndex)?.mimeType ?: "audio"
        AppErrorLogger.recordBreadcrumb("Started playback (${tracks.size} track queue, $firstMime)")
        playbackController.playTracks(tracks, startIndex)
    }

    fun shuffleAll() {
        val tracks = libraryTracksProvider()
        if (tracks.isEmpty()) {
            tryEmitEvent(UiEvent.ShowMessage("Add or scan audio tracks before shuffling.", isError = true))
            return
        }
        playbackController.playShuffled(tracks)
    }

    fun onAbLoopClick() {
        val notice = playbackController.onAbLoopClick()
        if (notice != null) {
            tryEmitEvent(UiEvent.ShowMessage(notice, isError = true))
        }
    }

    fun playNext(track: AudioTrack) {
        playbackController.playNext(track)
        tryEmitEvent(UiEvent.ShowMessage("Queued \"${track.title}\" to play next."))
    }

    fun addToQueue(track: AudioTrack) {
        playbackController.addToQueue(track)
        tryEmitEvent(UiEvent.ShowMessage("Added \"${track.title}\" to queue."))
    }

    fun removeFromQueue(index: Int) {
        val snapshot = playbackStateProvider()
        val previousQueue = snapshot.queue
        val removedTrack = previousQueue.getOrNull(index)
        val previousIndex = snapshot.currentIndex
        val previousPos = snapshot.positionMs
        val wasPlaying = snapshot.isPlaying
        val previousPinned = snapshot.pinnedTrackIds
        val wasPinned = removedTrack != null && previousPinned.contains(removedTrack.id)

        playbackController.removeFromQueue(index)

        if (removedTrack != null && playbackStateProvider().queue.size < previousQueue.size) {
            tryEmitEvent(
                UiEvent.ShowMessage(
                    message = "Removed \"${removedTrack.title}\" from queue.",
                    actionLabel = "Undo",
                    onAction = {
                        if (index == previousIndex || playbackStateProvider().queue.isEmpty()) {
                            playbackController.restoreQueueSnapshot(
                                tracks = previousQueue,
                                index = previousIndex,
                                positionMs = previousPos,
                                shouldPlay = wasPlaying,
                                pinnedTrackIds = previousPinned
                            )
                        } else {
                            playbackController.reinsertQueueTrack(
                                track = removedTrack,
                                targetIndex = index,
                                wasPinned = wasPinned
                            )
                        }
                    }
                )
            )
        }
    }

    fun moveQueueItemToPlayNext(index: Int) {
        playbackController.moveQueueItemToPlayNext(index)
        tryEmitEvent(UiEvent.ShowMessage("Moved track to play next."))
    }

    fun moveQueueItemToEnd(index: Int) {
        playbackController.moveQueueItemToEnd(index)
        tryEmitEvent(UiEvent.ShowMessage("Moved track to end of queue."))
    }

    fun clearUnpinnedQueue() {
        val snapshot = playbackStateProvider()
        val previousQueue = snapshot.queue
        val previousIndex = snapshot.currentIndex
        val previousPos = snapshot.positionMs
        val wasPlaying = snapshot.isPlaying
        val previousPinned = snapshot.pinnedTrackIds

        playbackController.clearUnpinnedQueue()
        val removedCount = (previousQueue.size - playbackStateProvider().queue.size).coerceAtLeast(0)
        if (removedCount > 0) {
            tryEmitEvent(
                UiEvent.ShowMessage(
                    message = "Cleared $removedCount unpinned track(s) from queue.",
                    actionLabel = "Undo",
                    onAction = {
                        playbackController.restoreQueueSnapshot(
                            tracks = previousQueue,
                            index = previousIndex,
                            positionMs = previousPos,
                            shouldPlay = wasPlaying,
                            pinnedTrackIds = previousPinned
                        )
                    }
                )
            )
        } else {
            tryEmitEvent(UiEvent.ShowMessage("No unpinned tracks to clear."))
        }
    }

    fun clearQueue() {
        val snapshot = playbackStateProvider()
        val previousQueue = snapshot.queue
        val previousIndex = snapshot.currentIndex
        val previousPos = snapshot.positionMs
        val wasPlaying = snapshot.isPlaying
        val previousPinned = snapshot.pinnedTrackIds
        playbackController.clearQueue()
        if (previousQueue.isNotEmpty()) {
            tryEmitEvent(
                UiEvent.ShowMessage(
                    message = "Cleared playback queue (${previousQueue.size} tracks).",
                    actionLabel = "Undo",
                    onAction = {
                        playbackController.restoreQueueSnapshot(
                            tracks = previousQueue,
                            index = previousIndex,
                            positionMs = previousPos,
                            shouldPlay = wasPlaying,
                            pinnedTrackIds = previousPinned
                        )
                    }
                )
            )
        } else {
            tryEmitEvent(UiEvent.ShowMessage("Playback queue cleared."))
        }
    }

    fun saveCurrentQueueAsPlaylist(name: String) {
        val trimmed = name.trim()
        val queue = playbackStateProvider().queue
        if (trimmed.isEmpty() || queue.isEmpty()) return
        if (isPlaylistNameDuplicate(trimmed)) {
            tryEmitEvent(UiEvent.ShowMessage("A playlist named \"$trimmed\" already exists.", isError = true))
            return
        }
        scope.launch {
            runCatching {
                val id = libraryRepository.createPlaylist(trimmed)
                libraryRepository.addTracksToPlaylist(id, queue.map { it.id })
            }.onSuccess {
                emitEvent(UiEvent.ShowMessage("Saved queue as \"$trimmed\" (${queue.size} tracks)."))
            }.onFailure { err ->
                emitEvent(UiEvent.ShowMessage(err.localizedMessage ?: "Could not save queue as playlist.", isError = true))
            }
        }
    }

    fun saveQueueWorkspace(name: String) {
        val trimmed = name.trim()
        val state = playbackStateProvider()
        if (trimmed.isEmpty() || state.queue.isEmpty()) return
        scope.launch {
            runCatching {
                libraryRepository.saveQueueSnapshot(
                    name = trimmed,
                    trackIds = state.queue.map { it.id },
                    pinnedTrackIds = state.pinnedTrackIds,
                    currentIndex = state.currentIndex
                )
            }.onSuccess {
                emitEvent(UiEvent.ShowMessage("Saved queue workspace \"$trimmed\"."))
            }.onFailure { err ->
                emitEvent(UiEvent.ShowMessage(err.localizedMessage ?: "Could not save queue workspace.", isError = true))
            }
        }
    }

    fun restoreQueueWorkspace(snapshotId: Long) {
        scope.launch {
            val entity = libraryRepository.getQueueSnapshotEntity(snapshotId)
            if (entity == null) {
                emitEvent(UiEvent.ShowMessage("Queue workspace not found.", isError = true))
                return@launch
            }
            val byId = libraryTracksProvider().associateBy { it.id }
            val rawIds = entity.trackIdsCsv
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val resolvedTracks = mutableListOf<AudioTrack>()
            var resolvedCursorIndex = 0
            rawIds.forEachIndexed { rawIdx, trackId ->
                val track = byId[trackId]
                if (track != null) {
                    if (rawIdx == entity.currentIndex) {
                        resolvedCursorIndex = resolvedTracks.size
                    }
                    resolvedTracks.add(track)
                }
            }
            if (resolvedTracks.isEmpty()) {
                emitEvent(UiEvent.ShowMessage("Tracks from workspace \"${entity.name}\" are unavailable.", isError = true))
                return@launch
            }
            val pinnedIds = entity.pinnedTrackIdsCsv
                .split(',')
                .map { it.trim() }
                .filter { id -> resolvedTracks.any { it.id == id } }
                .toSet()
            playbackController.restoreQueueSnapshot(
                tracks = resolvedTracks,
                index = resolvedCursorIndex.coerceIn(0, resolvedTracks.lastIndex),
                positionMs = 0L,
                shouldPlay = true,
                pinnedTrackIds = pinnedIds
            )
            emitEvent(UiEvent.ShowMessage("Restored workspace \"${entity.name}\" (${resolvedTracks.size} tracks)."))
        }
    }

    fun deleteQueueWorkspace(snapshotId: Long) {
        scope.launch {
            val snapshot = libraryRepository.getQueueSnapshotEntity(snapshotId) ?: return@launch
            runCatching { libraryRepository.deleteQueueSnapshot(snapshotId) }
                .onSuccess {
                    emitEvent(
                        UiEvent.ShowMessage(
                            message = "Deleted workspace \"${snapshot.name}\".",
                            actionLabel = "Undo",
                            onAction = {
                                scope.launch {
                                    libraryRepository.restoreQueueSnapshotEntity(snapshot)
                                }
                            }
                        )
                    )
                }
                .onFailure {
                    emitEvent(UiEvent.ShowMessage("Could not delete queue workspace.", isError = true))
                }
        }
    }

    fun startSleepTimerMinutes(minutes: Int) {
        playbackController.startSleepTimerMinutes(minutes)
        tryEmitEvent(UiEvent.ShowMessage("Sleep timer set for $minutes min."))
    }

    fun startSleepAfterCurrentTrack() {
        playbackController.startSleepAfterCurrentTrack()
        tryEmitEvent(UiEvent.ShowMessage("Playback will pause after current track."))
    }

    fun cancelSleepTimer() {
        playbackController.cancelSleepTimer()
        tryEmitEvent(UiEvent.ShowMessage("Sleep timer turned off."))
    }

    fun addBookmarkForCurrentTrack(label: String) {
        val state = playbackStateProvider()
        val track = state.currentTrack ?: return
        val posMs = state.positionMs.coerceAtLeast(0L)
        scope.launch {
            runCatching {
                libraryRepository.addTrackBookmark(track.id, posMs, label)
            }.onSuccess {
                emitEvent(UiEvent.ShowMessage("Saved bookmark at ${formatDurationMs(posMs)}."))
            }.onFailure {
                emitEvent(UiEvent.ShowMessage("Could not save track bookmark.", isError = true))
            }
        }
    }

    fun deleteBookmark(bookmarkId: Long) {
        scope.launch {
            runCatching { libraryRepository.deleteTrackBookmark(bookmarkId) }
                .onSuccess { emitEvent(UiEvent.ShowMessage("Removed bookmark.")) }
        }
    }

    fun importCueChaptersForCurrentTrack(context: android.content.Context, uri: android.net.Uri) {
        val track = playbackStateProvider().currentTrack ?: return
        scope.launch {
            runCatching {
                val rawText = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Could not open .cue file.")
                }
                val chapters = com.example.ui.util.CueSheetParser.parse(rawText)
                require(chapters.isNotEmpty()) { "No TRACK / INDEX 01 chapters found in .cue file." }
                chapters.forEach { chapter ->
                    val clampedPos = if (track.durationMs > 0L) {
                        chapter.positionMs.coerceIn(0L, track.durationMs)
                    } else {
                        chapter.positionMs.coerceAtLeast(0L)
                    }
                    libraryRepository.addTrackBookmark(track.id, clampedPos, chapter.displayLabel)
                    if (!chapter.note.isNullOrBlank()) {
                        onSaveBookmarkNote?.invoke(track.id, clampedPos, chapter.note)
                    }
                }
                chapters.size
            }.onSuccess { count ->
                emitEvent(UiEvent.ShowMessage("Imported $count chapter marker(s) for \"${track.title}\"."))
            }.onFailure { err ->
                emitEvent(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to import .cue sheet.", isError = true))
            }
        }
    }

    fun batchPlayNext(pool: List<AudioTrack>) {
        val selected = selectedTrackIdsFlow.value
        val chosen = pool.filter { selected.contains(it.id) }
        if (chosen.isEmpty()) return
        playbackController.playNextBatch(chosen)
        selectedTrackIdsFlow.value = emptySet()
        tryEmitEvent(UiEvent.ShowMessage("Queued ${chosen.size} track(s) to play next."))
    }

    fun batchAddToQueue(pool: List<AudioTrack>) {
        val selected = selectedTrackIdsFlow.value
        val chosen = pool.filter { selected.contains(it.id) }
        if (chosen.isEmpty()) return
        playbackController.addTracksToQueue(chosen)
        selectedTrackIdsFlow.value = emptySet()
        tryEmitEvent(UiEvent.ShowMessage("Added ${chosen.size} track(s) to queue."))
    }
}
