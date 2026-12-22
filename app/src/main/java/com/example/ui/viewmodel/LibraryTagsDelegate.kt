package com.example.ui.viewmodel

import android.app.PendingIntent
import android.content.Context
import android.net.Uri
import com.example.data.model.AudioTrack
import com.example.data.model.ErrorSeverity
import com.example.data.repository.MusicLibraryRepository
import com.example.diagnostics.AppErrorLogger
import com.example.ui.util.AudioTagWriter
import com.example.ui.util.FileTagPayload
import com.example.ui.util.PendingMediaStoreWriteAction
import com.example.ui.util.SidecarLrcWriteResult
import com.example.ui.util.SidecarLrcWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class LibraryTagsDelegate(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val libraryRepository: MusicLibraryRepository,
    private val selectedTrackIdsFlow: MutableStateFlow<Set<String>>,
    private val emitEvent: suspend (UiEvent) -> Unit
) {
    fun saveTrackMetadataOverride(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        genre: String = "",
        year: Int = 0
    ) {
        if (title.isBlank()) return
        scope.launch {
            runCatching {
                libraryRepository.saveTrackMetadataOverride(
                    trackId = trackId,
                    title = title,
                    artist = artist.ifBlank { "Unknown Artist" },
                    album = album.ifBlank { "Single / Unknown Album" },
                    genre = genre,
                    year = year
                )
            }.onSuccess {
                emitEvent(UiEvent.ShowMessage("Updated track metadata tags."))
            }.onFailure { err ->
                AppErrorLogger.logNonFatal(
                    component = "MetadataOverride",
                    message = err.localizedMessage ?: "Failed to save tag overrides.",
                    throwable = err,
                    severity = ErrorSeverity.ERROR
                )
                emitEvent(UiEvent.ShowMessage("Failed to save tag overrides.", isError = true))
            }
        }
    }

    fun saveBatchMetadataOverrides(
        pool: List<AudioTrack>,
        artist: String?,
        album: String?,
        genre: String?,
        year: Int?
    ) {
        val selected = selectedTrackIdsFlow.value
        val targets = pool.filter { selected.contains(it.id) }
        if (targets.isEmpty()) return
        selectedTrackIdsFlow.value = emptySet()
        scope.launch {
            runCatching {
                libraryRepository.saveBatchMetadataOverrides(
                    tracks = targets,
                    artist = artist,
                    album = album,
                    genre = genre,
                    year = year
                )
            }.onSuccess {
                emitEvent(UiEvent.ShowMessage("Updated tags for ${targets.size} track(s)."))
            }.onFailure { err ->
                AppErrorLogger.logNonFatal(
                    component = "MetadataOverride",
                    message = err.localizedMessage ?: "Failed to update batch tags.",
                    throwable = err,
                    severity = ErrorSeverity.ERROR
                )
                emitEvent(UiEvent.ShowMessage("Failed to update batch tags.", isError = true))
            }
        }
    }

    fun applyCustomArtworkForTracks(tracks: List<AudioTrack>, sourceUri: Uri) {
        if (tracks.isEmpty()) return
        scope.launch {
            libraryRepository.saveCustomArtworkFromPicker(tracks, sourceUri)
                .onSuccess { emitEvent(UiEvent.ShowMessage("Updated custom cover artwork.")) }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "CustomArtwork",
                        message = err.localizedMessage ?: "Failed to load selected image.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    emitEvent(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to load selected image.", isError = true))
                }
        }
    }

    fun clearCustomArtwork(trackId: String) {
        scope.launch {
            runCatching { libraryRepository.clearCustomArtwork(trackId) }
                .onSuccess { emitEvent(UiEvent.ShowMessage("Restored original album artwork.")) }
        }
    }

    fun clearTrackMetadataOverride(trackId: String) {
        scope.launch {
            runCatching { libraryRepository.clearTrackMetadataOverride(trackId) }
                .onSuccess { emitEvent(UiEvent.ShowMessage("Restored original audio metadata.")) }
        }
    }

    fun writeTrackTagsToAudioFile(
        track: AudioTrack,
        title: String,
        artist: String,
        album: String,
        genre: String,
        year: Int,
        embedCustomArt: Boolean = false,
        onLaunchWriteRequest: (PendingIntent, PendingMediaStoreWriteAction) -> Unit
    ) {
        if (title.isBlank()) return
        scope.launch {
            val artPair = if (embedCustomArt && track.hasCustomArtwork) {
                withContext(Dispatchers.IO) {
                    AudioTagWriter.readArtworkPayload(appContext, track.albumArtUri)
                }
            } else {
                null
            }
            val payload = FileTagPayload(
                title = title.trim(),
                artist = artist.trim().ifBlank { "Unknown Artist" },
                album = album.trim().ifBlank { "Single / Unknown Album" },
                genre = genre.trim(),
                year = year,
                artworkBytes = artPair?.first,
                artworkMimeType = artPair?.second
            )
            runCatching {
                libraryRepository.saveTrackMetadataOverride(
                    trackId = track.id,
                    title = payload.title.orEmpty(),
                    artist = payload.artist.orEmpty(),
                    album = payload.album.orEmpty(),
                    genre = payload.genre.orEmpty(),
                    year = payload.year ?: 0
                )
            }
            val summary = libraryRepository.writeTagsToAudioFiles(listOf(track)) { payload }
            val intent = summary.permissionIntent
            if (summary.permissionRequiredTracks.isNotEmpty() && intent != null) {
                onLaunchWriteRequest(intent, PendingMediaStoreWriteAction.SingleTrackTags(track, payload))
            } else if (summary.writtenCount > 0) {
                val msg = if (artPair != null) {
                    "Saved tags and embedded cover art to audio file."
                } else {
                    "Saved tags to library and audio file."
                }
                emitEvent(UiEvent.ShowMessage(msg))
            } else if (summary.unsupportedCount > 0) {
                emitEvent(UiEvent.ShowMessage("Saved in library. File writeback supports MP3, FLAC, M4A, OGG, Opus & WAV."))
            } else {
                emitEvent(UiEvent.ShowMessage("Saved in library, but could not write file header.", isError = true))
            }
        }
    }

    fun writeBatchTagsToAudioFiles(
        pool: List<AudioTrack>,
        artist: String?,
        album: String?,
        genre: String?,
        year: Int?,
        onLaunchWriteRequest: (PendingIntent, PendingMediaStoreWriteAction) -> Unit
    ) {
        val selected = selectedTrackIdsFlow.value
        val targets = pool.filter { selected.contains(it.id) }
        if (targets.isEmpty()) return
        selectedTrackIdsFlow.value = emptySet()
        scope.launch {
            val previousOverrides = libraryRepository.snapshotMetadataOverrides(targets.map { it.id })
            runCatching {
                libraryRepository.saveBatchMetadataOverrides(
                    tracks = targets,
                    artist = artist,
                    album = album,
                    genre = genre,
                    year = year
                )
            }
            val summary = libraryRepository.writeTagsToAudioFiles(targets) {
                FileTagPayload(artist = artist, album = album, genre = genre, year = year)
            }
            val undoAction: () -> Unit = {
                scope.launch {
                    libraryRepository.restoreMetadataOverrides(previousOverrides)
                    emitEvent(
                        UiEvent.ShowMessage(
                            if (summary.writtenCount > 0) {
                                "Reverted library tags for ${targets.size} track(s). On-disk headers unchanged."
                            } else {
                                "Reverted library tags for ${targets.size} track(s)."
                            }
                        )
                    )
                }
            }
            val intent = summary.permissionIntent
            if (summary.permissionRequiredTracks.isNotEmpty() && intent != null) {
                onLaunchWriteRequest(
                    intent,
                    PendingMediaStoreWriteAction.BatchTrackTags(
                        tracks = summary.permissionRequiredTracks,
                        artist = artist,
                        album = album,
                        genre = genre,
                        year = year
                    )
                )
                if (summary.writtenCount > 0) {
                    emitEvent(
                        UiEvent.ShowMessage(
                            message = "Updated ${summary.writtenCount} file(s). Approve write request for remaining tracks.",
                            actionLabel = "Undo",
                            onAction = undoAction
                        )
                    )
                }
            } else {
                val note = buildString {
                    append("Updated library tags for ${targets.size} track(s)")
                    if (summary.writtenCount > 0) append(" (${summary.writtenCount} file(s) written)")
                    if (summary.unsupportedCount > 0) append(" (${summary.unsupportedCount} unsupported skipped)")
                    append(".")
                }
                emitEvent(
                    UiEvent.ShowMessage(
                        message = note,
                        actionLabel = "Undo",
                        onAction = undoAction
                    )
                )
            }
        }
    }

    fun embedLyricsInAudioFile(
        track: AudioTrack,
        rawLrc: String,
        isSynced: Boolean,
        onLaunchWriteRequest: (PendingIntent, PendingMediaStoreWriteAction) -> Unit
    ) {
        if (rawLrc.isBlank()) return
        scope.launch {
            runCatching { libraryRepository.saveEditedLyrics(track.id, rawLrc, isSynced) }
            val summary = libraryRepository.writeTagsToAudioFiles(listOf(track)) {
                FileTagPayload(lyrics = rawLrc)
            }
            val intent = summary.permissionIntent
            if (summary.permissionRequiredTracks.isNotEmpty() && intent != null) {
                onLaunchWriteRequest(intent, PendingMediaStoreWriteAction.TrackLyricsEmbed(track, rawLrc))
            } else if (summary.writtenCount > 0) {
                emitEvent(UiEvent.ShowMessage("Embedded lyrics into audio file."))
            } else if (summary.unsupportedCount > 0) {
                emitEvent(UiEvent.ShowMessage("Saved in library. Embedded lyrics writeback supports MP3, FLAC, M4A, OGG, Opus & WAV."))
            } else {
                emitEvent(UiEvent.ShowMessage("Saved in library, but could not write lyrics into audio file.", isError = true))
            }
        }
    }

    fun saveSidecarLrcForTrack(
        track: AudioTrack,
        rawLrc: String,
        isSynced: Boolean,
        onNeedsFolderPicker: () -> Unit
    ) {
        if (rawLrc.isBlank()) return
        scope.launch {
            runCatching { libraryRepository.saveEditedLyrics(track.id, rawLrc, isSynced) }
            when (val res = withContext(Dispatchers.IO) {
                SidecarLrcWriter.writeToMatchingPersistedTree(appContext, track, rawLrc)
            }) {
                is SidecarLrcWriteResult.Written ->
                    emitEvent(UiEvent.ShowMessage("Saved sidecar lyrics as ${res.fileName}."))
                SidecarLrcWriteResult.NeedsFolderPicker ->
                    onNeedsFolderPicker()
                is SidecarLrcWriteResult.Failed ->
                    emitEvent(UiEvent.ShowMessage(res.message, isError = true))
            }
        }
    }

    fun saveSidecarLrcIntoFolder(
        treeUri: Uri,
        track: AudioTrack,
        rawLrc: String
    ) {
        if (rawLrc.isBlank()) return
        scope.launch {
            when (val res = withContext(Dispatchers.IO) {
                SidecarLrcWriter.writeIntoSelectedTree(appContext, treeUri, track, rawLrc)
            }) {
                is SidecarLrcWriteResult.Written ->
                    emitEvent(UiEvent.ShowMessage("Saved sidecar lyrics as ${res.fileName}."))
                SidecarLrcWriteResult.NeedsFolderPicker ->
                    emitEvent(UiEvent.ShowMessage("Selected folder is not writable.", isError = true))
                is SidecarLrcWriteResult.Failed ->
                    emitEvent(UiEvent.ShowMessage(res.message, isError = true))
            }
        }
    }

    fun executePendingMediaStoreWrite(action: PendingMediaStoreWriteAction) {
        scope.launch {
            val summary = when (action) {
                is PendingMediaStoreWriteAction.SingleTrackTags ->
                    libraryRepository.writeTagsToAudioFiles(listOf(action.track)) { action.payload }
                is PendingMediaStoreWriteAction.BatchTrackTags ->
                    libraryRepository.writeTagsToAudioFiles(action.tracks) {
                        FileTagPayload(
                            artist = action.artist,
                            album = action.album,
                            genre = action.genre,
                            year = action.year
                        )
                    }
                is PendingMediaStoreWriteAction.TrackLyricsEmbed ->
                    libraryRepository.writeTagsToAudioFiles(listOf(action.track)) {
                        FileTagPayload(lyrics = action.rawLrc)
                    }
            }
            if (summary.writtenCount > 0) {
                emitEvent(
                    UiEvent.ShowMessage(
                        when (action) {
                            is PendingMediaStoreWriteAction.TrackLyricsEmbed -> "Embedded lyrics into audio file."
                            else -> "Wrote updated tags to ${summary.writtenCount} audio file(s)."
                        }
                    )
                )
            } else {
                emitEvent(UiEvent.ShowMessage("Could not write updates to selected audio file(s).", isError = true))
            }
        }
    }
}
