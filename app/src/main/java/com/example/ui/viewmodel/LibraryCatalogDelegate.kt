package com.example.ui.viewmodel

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.net.toUri
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.data.local.PreferencesRepository
import com.example.data.model.AudioTrack
import com.example.data.model.ErrorSeverity
import com.example.data.model.ReplayGainScanState
import com.example.data.model.SmartPlaylistRuleSet
import com.example.data.model.SmartPlaylistType
import com.example.data.model.TrackLyrics
import com.example.data.repository.LibraryScanResult
import com.example.data.repository.MusicLibraryRepository
import com.example.data.repository.WaveformPreIndexWorker
import com.example.diagnostics.AppErrorLogger
import com.example.playback.PlaybackController
import com.example.ui.util.FolderTreeBuilder
import com.example.ui.util.PendingMediaStoreWriteAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal class LibraryCatalogDelegate(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val playbackController: PlaybackController,
    private val libraryStateProvider: () -> LibraryUiState,
    private val selectedTrackIdsFlow: MutableStateFlow<Set<String>>,
    private val hasPermissionFlow: MutableStateFlow<Boolean>,
    private val hasCompletedInitialScanFlow: MutableStateFlow<Boolean>,
    private val libraryErrorFlow: MutableStateFlow<String?>,
    private val isPreIndexingWaveformsFlow: MutableStateFlow<Boolean>,
    private val isForegroundDecoding: () -> Boolean,
    private val currentTrackProvider: () -> AudioTrack?,
    private val currentLyricsProvider: () -> TrackLyrics?,
    private val emitEvent: suspend (UiEvent) -> Unit,
    private val tryEmitEvent: (UiEvent) -> Unit
) {
    private var waveformPreIndexJob: Job? = null
    private var waveformWorkObserverJob: Job? = null

    private val tagsDelegate = LibraryTagsDelegate(
        appContext = appContext,
        scope = scope,
        libraryRepository = libraryRepository,
        selectedTrackIdsFlow = selectedTrackIdsFlow,
        emitEvent = emitEvent
    )

    private val lyricsAndReplayGainDelegate = LibraryLyricsAndReplayGainDelegate(
        appContext = appContext,
        scope = scope,
        libraryRepository = libraryRepository,
        preferencesRepository = preferencesRepository,
        libraryStateProvider = libraryStateProvider,
        currentTrackProvider = currentTrackProvider,
        currentLyricsProvider = currentLyricsProvider,
        emitEvent = emitEvent,
        tryEmitEvent = tryEmitEvent
    )

    private val playlistsDelegate = LibraryPlaylistsDelegate(
        scope = scope,
        libraryRepository = libraryRepository,
        libraryStateProvider = libraryStateProvider,
        selectedTrackIdsFlow = selectedTrackIdsFlow,
        getTracksForPlaylist = ::getTracksForPlaylist,
        emitEvent = emitEvent,
        tryEmitEvent = tryEmitEvent
    )

    val replayGainScanState: StateFlow<ReplayGainScanState> =
        lyricsAndReplayGainDelegate.replayGainScanState

    val sidecarBatchState: StateFlow<com.example.ui.util.SidecarBatchExportState> =
        lyricsAndReplayGainDelegate.sidecarBatchState

    fun onPermissionUpdated(granted: Boolean, userInitiated: Boolean = false) {
        hasPermissionFlow.value = granted
        if (granted) {
            libraryErrorFlow.value = null
            rescanLibrary(showFeedback = userInitiated)
        } else {
            hasCompletedInitialScanFlow.value = true
            if (userInitiated) {
                libraryErrorFlow.value = "Audio storage permission is needed to scan local MP3s, or use Import MP3s."
                tryEmitEvent(
                    UiEvent.ShowMessage(
                        message = "Audio permission denied. You can still import MP3 files manually.",
                        isError = true
                    )
                )
            }
        }
    }

    fun rescanLibrary(showFeedback: Boolean = true) {
        AppErrorLogger.recordBreadcrumb("Library scan triggered (manual=$showFeedback)")
        scope.launch {
            try {
                when (val result = libraryRepository.scanDeviceMediaStore()) {
                    is LibraryScanResult.Success -> {
                        libraryErrorFlow.value = null
                        val pruned = libraryRepository.pruneStaleImportedTracks()
                        playbackController.restoreSavedSessionIfIdle()
                        scheduleIdleWaveformPreIndex()
                        if (pruned.isNotEmpty()) {
                            emitEvent(
                                UiEvent.ShowMessage(
                                    message = "Indexed ${result.count} tracks. Removed ${pruned.size} missing import(s).",
                                    actionLabel = "Undo",
                                    onAction = {
                                        scope.launch {
                                            libraryRepository.restoreImportedTracks(pruned)
                                            emitEvent(UiEvent.ShowMessage("Restored ${pruned.size} imported track(s)."))
                                        }
                                    }
                                )
                            )
                        } else if (showFeedback) {
                            emitEvent(
                                UiEvent.ShowMessage("Indexed ${result.count} audio tracks on device.")
                            )
                        }
                    }
                    LibraryScanResult.PermissionDenied -> {
                        hasPermissionFlow.value = false
                        libraryErrorFlow.value = "Audio permission required to scan device folders."
                        if (showFeedback) {
                            emitEvent(
                                UiEvent.ShowMessage(
                                    message = "Grant audio permission to scan device music.",
                                    isError = true
                                )
                            )
                        }
                    }
                    is LibraryScanResult.Failure -> {
                        libraryErrorFlow.value = result.message
                        emitEvent(
                            UiEvent.ShowMessage(
                                message = result.message,
                                isError = true
                            )
                        )
                    }
                }
            } finally {
                hasCompletedInitialScanFlow.value = true
            }
        }
    }

    fun importAudioFiles(uris: List<Uri>, playImmediately: Boolean = false) {
        if (uris.isEmpty()) return
        AppErrorLogger.recordBreadcrumb("Audio import requested (${uris.size} item(s))")
        scope.launch {
            val result = libraryRepository.importAudioUris(uris)
            if (result.importedTracks.isNotEmpty()) {
                libraryErrorFlow.value = null
                scheduleIdleWaveformPreIndex()
                if (playImmediately) {
                    playbackController.playTracks(result.importedTracks, 0)
                }
                val suffix = if (result.failedCount > 0) {
                    " (${result.failedCount} unreadable skipped)"
                } else ""
                val permissionWarning = if (result.nonPersistableCount > 0) {
                    " Persistent permission unavailable for ${result.nonPersistableCount} file(s); access may expire after reboot."
                } else ""
                emitEvent(
                    UiEvent.ShowMessage(
                        message = "Imported ${result.importedTracks.size} audio file(s)$suffix.$permissionWarning",
                        isError = result.nonPersistableCount > 0
                    )
                )
            } else {
                val msg = result.errorMessage ?: "Selected files could not be read as audio."
                libraryErrorFlow.value = msg
                emitEvent(UiEvent.ShowMessage(message = msg, isError = true))
            }
        }
    }

    fun importAudioFolder(treeUri: Uri, playImmediately: Boolean = false) {
        AppErrorLogger.recordBreadcrumb("SAF music folder import requested")
        scope.launch {
            var folderPersistDenied = false
            try {
                appContext.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (sec: SecurityException) {
                folderPersistDenied = true
                AppErrorLogger.logNonFatal(
                    component = "LibraryCatalogDelegate",
                    message = "Could not persist SAF folder read permission; temporary grant may expire.",
                    throwable = sec,
                    severity = ErrorSeverity.WARNING
                )
            } catch (e: RuntimeException) {
                folderPersistDenied = true
                AppErrorLogger.logNonFatal(
                    component = "LibraryCatalogDelegate",
                    message = "SAF folder read permission could not be persisted.",
                    throwable = e,
                    severity = ErrorSeverity.WARNING
                )
            }

            val treeOutcome = libraryRepository.collectAudioAndLrcFromTree(treeUri)
            val rootName = treeOutcome.rootDisplayName
            val collected = treeOutcome.audioEntries
            if (collected.isEmpty()) {
                emitEvent(
                    UiEvent.ShowMessage(
                        message = "No supported audio files found in ${rootName ?: "selected folder"}.",
                        isError = true
                    )
                )
                return@launch
            }
            val uris = collected.map { it.first }
            val folderOverrides = collected.associate { (u, folder) -> u.toString() to folder }
            val result = libraryRepository.importAudioUris(
                uris = uris,
                folderOverridesByUri = folderOverrides,
                sidecarLrcByAudioUri = treeOutcome.sidecarLrcByAudioUri
            )
            if (result.importedTracks.isNotEmpty()) {
                libraryErrorFlow.value = null
                scheduleIdleWaveformPreIndex()
                if (playImmediately) {
                    playbackController.playTracks(result.importedTracks, 0)
                }
                val folderLabel = rootName ?: "selected folder"
                val suffix = if (result.failedCount > 0) {
                    " (${result.failedCount} skipped)"
                } else ""
                val hasPermissionWarning = folderPersistDenied || result.nonPersistableCount > 0
                val permissionNote = if (hasPermissionWarning) {
                    " Temporary read permission may expire after reboot."
                } else ""
                emitEvent(
                    UiEvent.ShowMessage(
                        message = "Imported ${result.importedTracks.size} track(s) from \"$folderLabel\"$suffix.$permissionNote",
                        isError = hasPermissionWarning
                    )
                )
            } else {
                val msg = result.errorMessage ?: "Selected folder audio files could not be read."
                libraryErrorFlow.value = msg
                emitEvent(UiEvent.ShowMessage(message = msg, isError = true))
            }
        }
    }

    fun scheduleIdleWaveformPreIndex() {
        runCatching {
            val workManager = WorkManager.getInstance(appContext)
            workManager.enqueueUniqueWork(
                WaveformPreIndexWorker.UNIQUE_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                WaveformPreIndexWorker.buildWorkRequest()
            )
            if (waveformWorkObserverJob?.isActive != true) {
                waveformWorkObserverJob = scope.launch {
                    workManager
                        .getWorkInfosForUniqueWorkFlow(WaveformPreIndexWorker.UNIQUE_WORK_NAME)
                        .collect { infos ->
                            isPreIndexingWaveformsFlow.value = infos.any { it.state == WorkInfo.State.RUNNING }
                        }
                }
            }
        }.onFailure { err ->
            AppErrorLogger.logNonFatal(
                component = "WaveformPreIndex",
                message = "WorkManager unavailable; using bounded idle waveform pre-index fallback.",
                throwable = err,
                severity = ErrorSeverity.WARNING
            )
            waveformPreIndexJob?.cancel()
            waveformPreIndexJob = scope.launch {
                val tracks = libraryRepository.allTracks.first()
                libraryRepository.runIdleWaveformPreIndex(
                    tracks = tracks,
                    shouldPause = { isForegroundDecoding() || libraryStateProvider().isScanning },
                    onStatusChanged = { running -> isPreIndexingWaveformsFlow.value = running }
                )
            }
        }
    }

    fun toggleExcludedFolder(folderName: String) {
        val current = libraryStateProvider().excludedFolders
        val next = if (current.contains(folderName)) current - folderName else current + folderName
        scope.launch {
            preferencesRepository.setExcludedFolders(next)
        }
    }

    fun excludeFoldersBatch(folders: Set<String>) {
        if (folders.isEmpty()) return
        val previous = libraryStateProvider().excludedFolders
        val next = previous + folders
        scope.launch {
            preferencesRepository.setExcludedFolders(next)
            emitEvent(
                UiEvent.ShowMessage(
                    message = "Excluded ${folders.size} folder(s) from library.",
                    actionLabel = "Undo",
                    onAction = {
                        scope.launch {
                            preferencesRepository.setExcludedFolders(previous)
                            emitEvent(UiEvent.ShowMessage("Restored ${folders.size} excluded folder(s)."))
                        }
                    }
                )
            )
        }
    }

    fun deleteDuplicateTracks(
        tracks: List<AudioTrack>,
        onLaunchMediaStoreDelete: (PendingIntent) -> Unit
    ) {
        if (tracks.isEmpty()) return
        val importedIds = tracks.filter { it.isImported }.map { it.id }
        val mediaStoreTracks = tracks.filter { !it.isImported }

        scope.launch {
            var removedImported = 0
            if (importedIds.isNotEmpty()) {
                removedImported = libraryRepository.removeImportedTracks(importedIds)
            }
            if (mediaStoreTracks.isNotEmpty()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val uris = mediaStoreTracks.mapNotNull { runCatching { it.contentUri.toUri() }.getOrNull() }
                    val pendingIntent = libraryRepository.createMediaStoreDeleteRequest(uris)
                    if (pendingIntent != null) {
                        onLaunchMediaStoreDelete(pendingIntent)
                        if (removedImported > 0) {
                            emitEvent(UiEvent.ShowMessage("Removed $removedImported imported copy(ies). Confirm system trash prompt for remaining file(s)."))
                        }
                        return@launch
                    }
                }
                emitEvent(
                    UiEvent.ShowMessage(
                        if (removedImported > 0) {
                            "Removed $removedImported imported copy(ies). Use Hide Folder to exclude MediaStore duplicates on this Android version."
                        } else {
                            "Use Hide Folder to exclude duplicate MediaStore folders on this Android version."
                        }
                    )
                )
            } else if (removedImported > 0) {
                emitEvent(UiEvent.ShowMessage("Removed $removedImported duplicate imported track(s)."))
            }
        }
    }

    // Forwarding wrappers to playlistsDelegate
    fun toggleFavorite(track: AudioTrack) = playlistsDelegate.toggleFavorite(track)
    fun isPlaylistNameDuplicate(name: String, excludeId: Long? = null): Boolean =
        playlistsDelegate.isPlaylistNameDuplicate(name, excludeId)
    fun createPlaylist(name: String, initialTrackId: String? = null) =
        playlistsDelegate.createPlaylist(name, initialTrackId)
    fun renamePlaylist(playlistId: Long, newName: String) =
        playlistsDelegate.renamePlaylist(playlistId, newName)
    fun deletePlaylist(playlistId: Long) = playlistsDelegate.deletePlaylist(playlistId)
    fun clonePlaylist(playlistId: Long, onOpenPlaylist: ((Long) -> Unit)? = null) =
        playlistsDelegate.clonePlaylist(playlistId, onOpenPlaylist)
    fun addTrackToPlaylist(playlistId: Long, trackId: String) =
        playlistsDelegate.addTrackToPlaylist(playlistId, trackId)
    fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) =
        playlistsDelegate.addTracksToPlaylist(playlistId, trackIds)
    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) =
        playlistsDelegate.removeTrackFromPlaylist(playlistId, trackId)
    fun reorderPlaylistTracks(playlistId: Long, fromIndex: Int, toIndex: Int) =
        playlistsDelegate.reorderPlaylistTracks(playlistId, fromIndex, toIndex)
    fun exportTracksM3u(playlistName: String, tracks: List<AudioTrack>, targetUri: Uri) =
        playlistsDelegate.exportTracksM3u(playlistName, tracks, targetUri)
    fun importPlaylistM3u(sourceUri: Uri, fallbackName: String) =
        playlistsDelegate.importPlaylistM3u(sourceUri, fallbackName)
    fun exportLibraryBackupJson(targetUri: Uri) = playlistsDelegate.exportLibraryBackupJson(targetUri)
    fun importLibraryBackupJson(sourceUri: Uri) = playlistsDelegate.importLibraryBackupJson(sourceUri)
    fun batchAddToPlaylist(playlistId: Long) = playlistsDelegate.batchAddToPlaylist(playlistId)
    fun batchCreateAndAddToPlaylist(name: String) = playlistsDelegate.batchCreateAndAddToPlaylist(name)
    fun batchRemoveFromPlaylist(playlistId: Long) = playlistsDelegate.batchRemoveFromPlaylist(playlistId)
    fun setTrackRating(trackId: String, rating: Int) = playlistsDelegate.setTrackRating(trackId, rating)
    fun setTrackMoodTags(trackId: String, tags: List<String>) = playlistsDelegate.setTrackMoodTags(trackId, tags)
    fun saveCustomSmartPlaylist(id: Long = 0L, name: String, ruleSet: SmartPlaylistRuleSet) =
        playlistsDelegate.saveCustomSmartPlaylist(id, name, ruleSet)
    fun deleteCustomSmartPlaylist(id: Long) = playlistsDelegate.deleteCustomSmartPlaylist(id)

    // Forwarding wrappers to tagsDelegate
    fun saveTrackMetadataOverride(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        genre: String = "",
        year: Int = 0
    ) = tagsDelegate.saveTrackMetadataOverride(trackId, title, artist, album, genre, year)
    fun saveBatchMetadataOverrides(
        pool: List<AudioTrack>,
        artist: String?,
        album: String?,
        genre: String?,
        year: Int?
    ) = tagsDelegate.saveBatchMetadataOverrides(pool, artist, album, genre, year)
    fun applyCustomArtworkForTracks(tracks: List<AudioTrack>, sourceUri: Uri) =
        tagsDelegate.applyCustomArtworkForTracks(tracks, sourceUri)
    fun clearCustomArtwork(trackId: String) = tagsDelegate.clearCustomArtwork(trackId)
    fun clearTrackMetadataOverride(trackId: String) = tagsDelegate.clearTrackMetadataOverride(trackId)
    fun writeTrackTagsToAudioFile(
        track: AudioTrack,
        title: String,
        artist: String,
        album: String,
        genre: String,
        year: Int,
        embedCustomArt: Boolean = false,
        onLaunchWriteRequest: (PendingIntent, PendingMediaStoreWriteAction) -> Unit
    ) = tagsDelegate.writeTrackTagsToAudioFile(track, title, artist, album, genre, year, embedCustomArt, onLaunchWriteRequest)
    fun writeBatchTagsToAudioFiles(
        pool: List<AudioTrack>,
        artist: String?,
        album: String?,
        genre: String?,
        year: Int?,
        onLaunchWriteRequest: (PendingIntent, PendingMediaStoreWriteAction) -> Unit
    ) = tagsDelegate.writeBatchTagsToAudioFiles(pool, artist, album, genre, year, onLaunchWriteRequest)
    fun embedLyricsInAudioFile(
        track: AudioTrack,
        rawLrc: String,
        isSynced: Boolean,
        onLaunchWriteRequest: (PendingIntent, PendingMediaStoreWriteAction) -> Unit
    ) = tagsDelegate.embedLyricsInAudioFile(track, rawLrc, isSynced, onLaunchWriteRequest)
    fun saveSidecarLrcForTrack(
        track: AudioTrack,
        rawLrc: String,
        isSynced: Boolean,
        onNeedsFolderPicker: () -> Unit
    ) = tagsDelegate.saveSidecarLrcForTrack(track, rawLrc, isSynced, onNeedsFolderPicker)
    fun saveSidecarLrcIntoFolder(treeUri: Uri, track: AudioTrack, rawLrc: String) =
        tagsDelegate.saveSidecarLrcIntoFolder(treeUri, track, rawLrc)
    fun executePendingMediaStoreWrite(action: PendingMediaStoreWriteAction) =
        tagsDelegate.executePendingMediaStoreWrite(action)

    // Forwarding wrappers to lyricsAndReplayGainDelegate
    fun importLyricsForCurrentTrack(uri: Uri) = lyricsAndReplayGainDelegate.importLyricsForCurrentTrack(uri)
    fun clearLyricsForCurrentTrack() = lyricsAndReplayGainDelegate.clearLyricsForCurrentTrack()
    fun nudgeLyricsOffset(deltaMs: Int) = lyricsAndReplayGainDelegate.nudgeLyricsOffset(deltaMs)
    fun resetLyricsOffset() = lyricsAndReplayGainDelegate.resetLyricsOffset()
    fun saveEditedLyrics(trackId: String, rawLrcText: String, isSynced: Boolean) =
        lyricsAndReplayGainDelegate.saveEditedLyrics(trackId, rawLrcText, isSynced)
    fun exportLyricsToUri(rawLrcText: String, targetUri: Uri) =
        lyricsAndReplayGainDelegate.exportLyricsToUri(rawLrcText, targetUri)
    fun startReplayGainScan(tracks: List<AudioTrack>, embedTags: Boolean) =
        lyricsAndReplayGainDelegate.startReplayGainScan(tracks, embedTags)
    fun scanSingleTrackReplayGain(track: AudioTrack, embedTag: Boolean = true) =
        lyricsAndReplayGainDelegate.scanSingleTrackReplayGain(track, embedTag)
    fun cancelReplayGainScan() = lyricsAndReplayGainDelegate.cancelReplayGainScan()
    fun previewBatchSidecarExport() = lyricsAndReplayGainDelegate.previewBatchSidecarExport()
    fun startBatchSidecarExport() = lyricsAndReplayGainDelegate.startBatchSidecarExport()
    fun cancelBatchSidecarExport() = lyricsAndReplayGainDelegate.cancelBatchSidecarExport()
    fun dismissBatchSidecarReport() = lyricsAndReplayGainDelegate.dismissBatchSidecarReport()

    // Query helpers
    fun getTracksForAlbum(albumKey: String): List<AudioTrack> {
        return libraryStateProvider().allTracks
            .filter { "${it.album}||${it.artist}" == albumKey }
            .sortedWith(
                compareBy<AudioTrack>(
                    { it.discNumber },
                    { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE },
                    { it.title.lowercase() }
                )
            )
    }

    fun getTracksForArtist(artistName: String): List<AudioTrack> =
        libraryStateProvider().allTracks.filter { it.artist == artistName }

    fun getTracksForFolder(folderName: String): List<AudioTrack> =
        libraryStateProvider().allTracks.filter { it.folderName == folderName }

    fun getTracksForFolderPath(relativePath: String, fallbackFolderName: String = ""): List<AudioTrack> {
        val norm = FolderTreeBuilder.normalizePath(relativePath)
        if (norm.isNotEmpty()) {
            val node = FolderTreeBuilder.findNode(libraryStateProvider().folderTreeRoot, norm)
            val recursive = FolderTreeBuilder.collectTracksRecursive(node)
            if (recursive.isNotEmpty()) return recursive
        }
        return if (fallbackFolderName.isNotBlank()) getTracksForFolder(fallbackFolderName) else emptyList()
    }

    fun getTracksForGenre(genreName: String): List<AudioTrack> =
        libraryStateProvider().allTracks.filter { it.genre.ifBlank { "Other / Unlabeled" } == genreName }

    fun getTracksForPlaylist(playlistId: Long): List<AudioTrack> {
        val state = libraryStateProvider()
        val playlist = state.playlists.find { it.id == playlistId } ?: return emptyList()
        val byId = state.allTracks.associateBy { it.id }
        return playlist.trackIds.mapNotNull { byId[it] }
    }

    fun getTracksForCustomSmartPlaylist(id: Long): List<AudioTrack> {
        val state = libraryStateProvider()
        val smart = state.customSmartPlaylists.find { it.id == id } ?: return emptyList()
        val byId = state.allTracks.associateBy { it.id }
        return smart.trackIds.mapNotNull { byId[it] }
    }

    fun getTracksForSmartPlaylist(type: SmartPlaylistType): List<AudioTrack> {
        val state = libraryStateProvider()
        return when (type) {
            SmartPlaylistType.LIKED -> state.favoriteTracks
            SmartPlaylistType.MOST_PLAYED -> state.mostPlayedTracks
            SmartPlaylistType.RECENTLY_ADDED -> state.recentlyAddedTracks
            SmartPlaylistType.LOSSLESS_VAULT -> state.losslessVaultTracks
            SmartPlaylistType.UNPLAYED_GEMS -> state.unplayedGemsTracks
        }
    }
}
