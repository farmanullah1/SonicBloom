package com.example.ui.viewmodel

import android.net.Uri
import com.example.data.model.AudioTrack
import com.example.data.model.ErrorSeverity
import com.example.data.model.SmartPlaylistRuleSet
import com.example.data.repository.MusicLibraryRepository
import com.example.diagnostics.AppErrorLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

internal class LibraryPlaylistsDelegate(
    private val scope: CoroutineScope,
    private val libraryRepository: MusicLibraryRepository,
    private val libraryStateProvider: () -> LibraryUiState,
    private val selectedTrackIdsFlow: MutableStateFlow<Set<String>>,
    private val getTracksForPlaylist: (Long) -> List<AudioTrack>,
    private val emitEvent: suspend (UiEvent) -> Unit,
    private val tryEmitEvent: (UiEvent) -> Unit
) {
    fun toggleFavorite(track: AudioTrack) {
        scope.launch {
            runCatching {
                libraryRepository.toggleFavorite(track.id, track.isFavorite)
            }.onSuccess {
                val msg = if (track.isFavorite) "Removed from Liked Songs" else "Added to Liked Songs"
                emitEvent(UiEvent.ShowMessage(msg))
            }.onFailure { err ->
                emitEvent(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to update favorite.", isError = true))
            }
        }
    }

    fun isPlaylistNameDuplicate(name: String, excludeId: Long? = null): Boolean {
        val normalized = name.trim().lowercase()
        return libraryStateProvider().playlists.any {
            it.id != excludeId && it.name.trim().lowercase() == normalized
        }
    }

    fun createPlaylist(name: String, initialTrackId: String? = null) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        if (isPlaylistNameDuplicate(trimmed)) {
            tryEmitEvent(UiEvent.ShowMessage("A playlist named \"$trimmed\" already exists.", isError = true))
            return
        }
        scope.launch {
            runCatching {
                val id = libraryRepository.createPlaylist(trimmed)
                if (initialTrackId != null) {
                    libraryRepository.addTrackToPlaylist(id, initialTrackId)
                }
            }.onSuccess {
                emitEvent(UiEvent.ShowMessage("Created playlist \"$trimmed\"."))
            }.onFailure { err ->
                emitEvent(UiEvent.ShowMessage(err.localizedMessage ?: "Could not create playlist.", isError = true))
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        if (isPlaylistNameDuplicate(trimmed, excludeId = playlistId)) {
            tryEmitEvent(UiEvent.ShowMessage("A playlist named \"$trimmed\" already exists.", isError = true))
            return
        }
        scope.launch {
            runCatching { libraryRepository.renamePlaylist(playlistId, trimmed) }
                .onSuccess { emitEvent(UiEvent.ShowMessage("Renamed playlist to \"$trimmed\".")) }
                .onFailure { emitEvent(UiEvent.ShowMessage("Could not rename playlist.", isError = true)) }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        val deletedPlaylist = libraryStateProvider().playlists.find { it.id == playlistId }
        scope.launch {
            val trackSnapshot = libraryRepository.getPlaylistTracksSnapshot(playlistId)
            runCatching { libraryRepository.deletePlaylist(playlistId) }
                .onSuccess {
                    if (deletedPlaylist != null) {
                        emitEvent(
                            UiEvent.ShowMessage(
                                message = "Deleted playlist \"${deletedPlaylist.name}\".",
                                actionLabel = "Undo",
                                onAction = {
                                    scope.launch {
                                        val restoredId = libraryRepository.createPlaylist(deletedPlaylist.name)
                                        if (trackSnapshot.isNotEmpty()) {
                                            libraryRepository.restorePlaylistTracksSnapshot(restoredId, trackSnapshot)
                                        }
                                    }
                                }
                            )
                        )
                    } else {
                        emitEvent(UiEvent.ShowMessage("Playlist deleted."))
                    }
                }
                .onFailure { emitEvent(UiEvent.ShowMessage("Could not delete playlist.", isError = true)) }
        }
    }

    fun clonePlaylist(playlistId: Long, onOpenPlaylist: ((Long) -> Unit)? = null) {
        val source = libraryStateProvider().playlists.find { it.id == playlistId } ?: return
        scope.launch {
            val existingNames = libraryStateProvider().playlists.map { it.name }
            val cloneName = computeClonedPlaylistName(source.name, existingNames)
            runCatching {
                val trackSnapshot = libraryRepository.getPlaylistTracksSnapshot(playlistId)
                    .sortedBy { it.position }
                    .map { it.trackId }
                val newId = libraryRepository.createPlaylist(cloneName)
                if (trackSnapshot.isNotEmpty()) {
                    libraryRepository.addTracksToPlaylist(newId, trackSnapshot)
                }
                newId
            }.onSuccess { newId ->
                emitEvent(
                    UiEvent.ShowMessage(
                        message = "Cloned \"$cloneName\".",
                        actionLabel = if (onOpenPlaylist != null) "Open" else null,
                        onAction = onOpenPlaylist?.let { cb -> { cb(newId) } }
                    )
                )
            }.onFailure { err ->
                emitEvent(
                    UiEvent.ShowMessage(
                        err.localizedMessage ?: "Could not clone playlist.",
                        isError = true
                    )
                )
            }
        }
    }

    companion object {
        fun computeClonedPlaylistName(sourceName: String, existingNames: Collection<String>): String {
            val base = sourceName.trim().ifBlank { "Playlist" }
            val taken = existingNames.map { it.trim().lowercase() }.toSet()
            val firstCandidate = "$base (Copy)"
            if (firstCandidate.lowercase() !in taken) return firstCandidate
            var index = 2
            while (true) {
                val candidate = "$base (Copy $index)"
                if (candidate.lowercase() !in taken) return candidate
                index++
            }
        }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: String) {
        scope.launch {
            runCatching { libraryRepository.addTrackToPlaylist(playlistId, trackId) }
                .onSuccess { emitEvent(UiEvent.ShowMessage("Added track to playlist.")) }
                .onFailure { emitEvent(UiEvent.ShowMessage("Could not add track.", isError = true)) }
        }
    }

    fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) {
        if (trackIds.isEmpty()) return
        scope.launch {
            runCatching { libraryRepository.addTracksToPlaylist(playlistId, trackIds) }
                .onSuccess { emitEvent(UiEvent.ShowMessage("Added ${trackIds.size} track(s) to playlist.")) }
                .onFailure { emitEvent(UiEvent.ShowMessage("Could not add selected tracks.", isError = true)) }
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        scope.launch {
            val snapshot = libraryRepository.getPlaylistTracksSnapshot(playlistId)
            runCatching { libraryRepository.removeTrackFromPlaylist(playlistId, trackId) }
                .onSuccess {
                    emitEvent(
                        UiEvent.ShowMessage(
                            message = "Removed track from playlist.",
                            actionLabel = "Undo",
                            onAction = {
                                scope.launch {
                                    libraryRepository.restorePlaylistTracksSnapshot(playlistId, snapshot)
                                }
                            }
                        )
                    )
                }
                .onFailure { emitEvent(UiEvent.ShowMessage("Could not remove track.", isError = true)) }
        }
    }

    fun reorderPlaylistTracks(playlistId: Long, fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        val currentTracks = getTracksForPlaylist(playlistId).toMutableList()
        if (fromIndex !in currentTracks.indices || toIndex !in currentTracks.indices) return
        val moved = currentTracks.removeAt(fromIndex)
        currentTracks.add(toIndex, moved)
        scope.launch {
            runCatching {
                libraryRepository.reorderPlaylistTracks(playlistId, currentTracks.map { it.id })
            }.onFailure {
                emitEvent(UiEvent.ShowMessage("Could not save playlist order.", isError = true))
            }
        }
    }

    fun exportTracksM3u(playlistName: String, tracks: List<AudioTrack>, targetUri: Uri) {
        if (tracks.isEmpty()) {
            tryEmitEvent(UiEvent.ShowMessage("No tracks to export.", isError = true))
            return
        }
        scope.launch {
            libraryRepository.exportPlaylistToM3u(targetUri, playlistName, tracks)
                .onSuccess { count ->
                    emitEvent(UiEvent.ShowMessage("Exported $count track(s) to M3U."))
                }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "M3uExport",
                        message = err.localizedMessage ?: "Failed to export M3U.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    emitEvent(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to export M3U.", isError = true))
                }
        }
    }

    fun importPlaylistM3u(sourceUri: Uri, fallbackName: String) {
        scope.launch {
            libraryRepository.importPlaylistFromM3u(sourceUri, fallbackName)
                .onSuccess { outcome ->
                    if (outcome.matchedCount > 0) {
                        val extra = if (outcome.skippedCount > 0) {
                            " (${outcome.skippedCount} not found in library)"
                        } else ""
                        emitEvent(
                            UiEvent.ShowMessage(
                                "Imported \"${outcome.playlistName}\" with ${outcome.matchedCount} track(s)$extra."
                            )
                        )
                    } else {
                        emitEvent(
                            UiEvent.ShowMessage(
                                "No tracks from this M3U matched your local library.",
                                isError = true
                            )
                        )
                    }
                }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "M3uImport",
                        message = err.localizedMessage ?: "Could not read M3U file.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    emitEvent(UiEvent.ShowMessage(err.localizedMessage ?: "Could not read M3U file.", isError = true))
                }
        }
    }

    fun exportLibraryBackupJson(targetUri: Uri) {
        scope.launch {
            libraryRepository.exportLibraryBackupJson(targetUri)
                .onSuccess { items ->
                    emitEvent(UiEvent.ShowMessage("Exported SonicBloom backup ($items records)."))
                }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "BackupExport",
                        message = err.localizedMessage ?: "Failed to export backup.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    emitEvent(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to export backup.", isError = true))
                }
        }
    }

    fun importLibraryBackupJson(sourceUri: Uri) {
        AppErrorLogger.recordBreadcrumb("JSON backup restore started")
        scope.launch {
            libraryRepository.importLibraryBackupJson(sourceUri)
                .onSuccess { summary ->
                    emitEvent(
                        UiEvent.ShowMessage(
                            "Restored ${summary.playlistCount} playlist(s), ${summary.favoriteCount} favorite(s), ${summary.bookmarkCount} bookmark(s)."
                        )
                    )
                }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "BackupRestore",
                        message = err.localizedMessage ?: "Could not restore backup file.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    emitEvent(UiEvent.ShowMessage(err.localizedMessage ?: "Could not restore backup file.", isError = true))
                }
        }
    }

    fun batchAddToPlaylist(playlistId: Long) {
        val ids = selectedTrackIdsFlow.value.toList()
        if (ids.isEmpty()) return
        selectedTrackIdsFlow.value = emptySet()
        addTracksToPlaylist(playlistId, ids)
    }

    fun batchCreateAndAddToPlaylist(name: String) {
        val trimmed = name.trim()
        val ids = selectedTrackIdsFlow.value.toList()
        if (trimmed.isEmpty() || ids.isEmpty()) return
        if (isPlaylistNameDuplicate(trimmed)) {
            tryEmitEvent(UiEvent.ShowMessage("A playlist named \"$trimmed\" already exists.", isError = true))
            return
        }
        selectedTrackIdsFlow.value = emptySet()
        scope.launch {
            runCatching {
                val id = libraryRepository.createPlaylist(trimmed)
                libraryRepository.addTracksToPlaylist(id, ids)
            }.onSuccess {
                emitEvent(UiEvent.ShowMessage("Created \"$trimmed\" with ${ids.size} track(s)."))
            }.onFailure { err ->
                emitEvent(UiEvent.ShowMessage(err.localizedMessage ?: "Could not create playlist.", isError = true))
            }
        }
    }

    fun batchRemoveFromPlaylist(playlistId: Long) {
        val ids = selectedTrackIdsFlow.value.toList()
        if (ids.isEmpty()) return
        selectedTrackIdsFlow.value = emptySet()
        scope.launch {
            val snapshot = libraryRepository.getPlaylistTracksSnapshot(playlistId)
            runCatching {
                ids.forEach { libraryRepository.removeTrackFromPlaylist(playlistId, it) }
            }.onSuccess {
                emitEvent(
                    UiEvent.ShowMessage(
                        message = "Removed ${ids.size} track(s) from playlist.",
                        actionLabel = "Undo",
                        onAction = {
                            scope.launch {
                                libraryRepository.restorePlaylistTracksSnapshot(playlistId, snapshot)
                            }
                        }
                    )
                )
            }.onFailure {
                emitEvent(UiEvent.ShowMessage("Could not remove selected tracks.", isError = true))
            }
        }
    }

    fun setTrackRating(trackId: String, rating: Int) {
        scope.launch {
            runCatching { libraryRepository.setTrackRating(trackId, rating) }
                .onSuccess {
                    val label = if (rating <= 0) "Cleared track rating" else "Rated $rating star(s)"
                    emitEvent(UiEvent.ShowMessage(label))
                }
        }
    }

    fun setTrackMoodTags(trackId: String, tags: List<String>) {
        scope.launch {
            runCatching { libraryRepository.setTrackMoodTags(trackId, tags) }
                .onSuccess { emitEvent(UiEvent.ShowMessage("Updated mood tags.")) }
        }
    }

    fun saveCustomSmartPlaylist(id: Long = 0L, name: String, ruleSet: SmartPlaylistRuleSet) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        scope.launch {
            runCatching { libraryRepository.saveCustomSmartPlaylist(id, cleanName, ruleSet) }
                .onSuccess { emitEvent(UiEvent.ShowMessage("Saved smart mix \"$cleanName\".")) }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "SmartMix",
                        message = err.localizedMessage ?: "Could not save smart mix.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    emitEvent(UiEvent.ShowMessage("Could not save smart mix.", isError = true))
                }
        }
    }

    fun deleteCustomSmartPlaylist(id: Long) {
        scope.launch {
            val snapshot = libraryRepository.getCustomSmartPlaylistSnapshot(id)
            runCatching { libraryRepository.deleteCustomSmartPlaylist(id) }
                .onSuccess {
                    if (snapshot != null) {
                        emitEvent(
                            UiEvent.ShowMessage(
                                message = "Deleted smart mix \"${snapshot.name}\".",
                                actionLabel = "Undo",
                                onAction = {
                                    scope.launch {
                                        libraryRepository.restoreCustomSmartPlaylist(snapshot)
                                        emitEvent(UiEvent.ShowMessage("Restored smart mix \"${snapshot.name}\"."))
                                    }
                                }
                            )
                        )
                    } else {
                        emitEvent(UiEvent.ShowMessage("Deleted smart mix."))
                    }
                }
        }
    }
}
