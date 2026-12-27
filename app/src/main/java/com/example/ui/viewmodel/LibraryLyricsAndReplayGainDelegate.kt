package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import com.example.data.local.PreferencesRepository
import com.example.data.model.AudioTrack
import com.example.data.model.ErrorSeverity
import com.example.data.model.ReplayGainScanState
import com.example.data.model.TrackLyrics
import com.example.data.repository.MusicLibraryRepository
import com.example.diagnostics.AppErrorLogger
import com.example.ui.util.FileTagPayload
import com.example.ui.util.LyricsSyncCodec
import com.example.ui.util.ReplayGainMeasurement
import com.example.ui.util.ReplayGainScanner
import com.example.ui.util.SidecarBatchExportState
import com.example.ui.util.SidecarLrcWriteResult
import com.example.ui.util.SidecarLrcWriter
import com.example.ui.util.SidecarMatchStatus
import com.example.ui.util.SyncStudioLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class LibraryLyricsAndReplayGainDelegate(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val libraryStateProvider: () -> LibraryUiState,
    private val currentTrackProvider: () -> AudioTrack?,
    private val currentLyricsProvider: () -> TrackLyrics?,
    private val emitEvent: suspend (UiEvent) -> Unit,
    private val tryEmitEvent: (UiEvent) -> Unit
) {
    private var replayGainScanJob: Job? = null
    private val _replayGainScanState = MutableStateFlow(ReplayGainScanState())
    val replayGainScanState: StateFlow<ReplayGainScanState> = _replayGainScanState.asStateFlow()

    private var sidecarBatchJob: Job? = null
    private val _sidecarBatchState = MutableStateFlow(SidecarBatchExportState())
    val sidecarBatchState: StateFlow<SidecarBatchExportState> = _sidecarBatchState.asStateFlow()

    fun importLyricsForCurrentTrack(uri: Uri) {
        val track = currentTrackProvider() ?: return
        scope.launch {
            libraryRepository.importLyricsFile(track.id, uri)
                .onSuccess { emitEvent(UiEvent.ShowMessage("Attached lyrics to \"${track.title}\".")) }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "LyricsImport",
                        message = err.localizedMessage ?: "Unable to read lyrics file.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    emitEvent(UiEvent.ShowMessage(err.localizedMessage ?: "Unable to read lyrics file.", isError = true))
                }
        }
    }

    fun clearLyricsForCurrentTrack() {
        val track = currentTrackProvider() ?: return
        scope.launch {
            libraryRepository.clearTrackLyrics(track.id)
            emitEvent(UiEvent.ShowMessage("Cleared custom lyrics."))
        }
    }

    fun nudgeLyricsOffset(deltaMs: Int) {
        val track = currentTrackProvider() ?: return
        val lyrics = currentLyricsProvider() ?: return
        val nextOffset = (lyrics.offsetMs + deltaMs).coerceIn(-30_000, 30_000)
        scope.launch {
            libraryRepository.saveLyricsOffset(track, lyrics, nextOffset)
            maybeAutoSyncSidecarLrc(track.id, fallbackRawLrc(lyrics, nextOffset))
        }
    }

    fun resetLyricsOffset() {
        val track = currentTrackProvider() ?: return
        val lyrics = currentLyricsProvider() ?: return
        if (lyrics.offsetMs == 0) return
        scope.launch {
            libraryRepository.saveLyricsOffset(track, lyrics, 0)
            maybeAutoSyncSidecarLrc(track.id, fallbackRawLrc(lyrics, 0))
        }
    }

    private fun fallbackRawLrc(lyrics: TrackLyrics, offsetMs: Int): String {
        val lines = lyrics.lines.map { SyncStudioLine(it.text, it.timestampMs) }
        val encoded = LyricsSyncCodec.encodeLrc(lines)
        return if (offsetMs != 0 && !encoded.contains("[offset:", ignoreCase = true)) {
            "[offset:$offsetMs]\n$encoded"
        } else {
            encoded
        }
    }

    private suspend fun maybeAutoSyncSidecarLrc(trackId: String, explicitRawLrc: String? = null) {
        val prefs = runCatching { preferencesRepository.preferences.first() }.getOrNull() ?: return
        if (!prefs.autoSyncSidecarLrc) return
        val track = libraryStateProvider().allTracks.firstOrNull { it.id == trackId }
            ?: currentTrackProvider()?.takeIf { it.id == trackId }
            ?: return
        val rawLrc = explicitRawLrc?.takeIf { it.isNotBlank() }
            ?: libraryRepository.getRawLyricsText(trackId)
            ?: return
        val result = withContext(Dispatchers.IO) {
            SidecarLrcWriter.writeToMatchingPersistedTree(appContext, track, rawLrc)
        }
        if (result is SidecarLrcWriteResult.Written) {
            emitEvent(UiEvent.ShowMessage("Auto-synced sidecar ${result.fileName}."))
        }
    }

    fun saveEditedLyrics(trackId: String, rawLrcText: String, isSynced: Boolean) {
        scope.launch {
            runCatching { libraryRepository.saveEditedLyrics(trackId, rawLrcText, isSynced) }
                .onSuccess {
                    emitEvent(UiEvent.ShowMessage("Saved lyrics to track."))
                    maybeAutoSyncSidecarLrc(trackId, rawLrcText)
                }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "LyricsStudio",
                        message = err.localizedMessage ?: "Could not save lyrics.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    emitEvent(UiEvent.ShowMessage("Could not save lyrics.", isError = true))
                }
        }
    }

    fun exportLyricsToUri(rawLrcText: String, targetUri: Uri) {
        scope.launch {
            libraryRepository.exportLyricsToUri(rawLrcText, targetUri)
                .onSuccess { emitEvent(UiEvent.ShowMessage("Exported .lrc lyrics file.")) }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "LyricsExport",
                        message = err.localizedMessage ?: "Failed to export .lrc file.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    emitEvent(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to export .lrc file.", isError = true))
                }
        }
    }

    fun startReplayGainScan(tracks: List<AudioTrack>, embedTags: Boolean) {
        if (tracks.isEmpty()) {
            tryEmitEvent(UiEvent.ShowMessage("No tracks available to scan."))
            return
        }
        replayGainScanJob?.cancel()
        replayGainScanJob = scope.launch {
            val total = tracks.size
            _replayGainScanState.value = ReplayGainScanState(
                isScanning = true,
                scannedCount = 0,
                totalCount = total,
                currentTrackTitle = tracks.first().title,
                embedTags = embedTags,
                lastSummary = null
            )
            var measuredCount = 0
            var writtenCount = 0
            var skippedCount = 0
            val albumMeasurements = mutableMapOf<String, MutableList<Pair<AudioTrack, ReplayGainMeasurement>>>()
            try {
                tracks.forEachIndexed { idx, track ->
                    _replayGainScanState.value = _replayGainScanState.value.copy(
                        scannedCount = idx,
                        currentTrackTitle = track.title
                    )
                    val uri = runCatching { track.contentUri.toUri() }.getOrNull()
                    val measurement = if (uri != null) {
                        ReplayGainScanner.scanAudioUri(appContext, uri, track.durationMs)
                    } else null
                    if (measurement != null) {
                        measuredCount++
                        libraryRepository.saveMeasuredReplayGain(track, measurement.trackGainDb)
                        val albumKey = if (track.album.isNotBlank() &&
                            !track.album.equals("Single / Unknown Album", ignoreCase = true)
                        ) {
                            "${track.album}||${track.artist}"
                        } else {
                            "__single__:${track.id}"
                        }
                        albumMeasurements.getOrPut(albumKey) { mutableListOf() }.add(track to measurement)
                    } else {
                        skippedCount++
                    }
                    _replayGainScanState.value = _replayGainScanState.value.copy(scannedCount = idx + 1)
                }

                if (embedTags && albumMeasurements.isNotEmpty()) {
                    albumMeasurements.values.forEach { entries ->
                        val albumGainDb = if (entries.size > 1) {
                            ReplayGainScanner.computeAlbumGainDb(entries.map { it.second })
                        } else {
                            entries.first().second.trackGainDb
                        }
                        entries.forEach { (track, m) ->
                            val summary = libraryRepository.writeTagsToAudioFiles(listOf(track)) {
                                FileTagPayload(
                                    replayGainTrackDb = m.trackGainDb,
                                    replayGainAlbumDb = albumGainDb
                                )
                            }
                            writtenCount += summary.writtenCount
                        }
                    }
                }

                val summaryText = buildString {
                    append("Scanned $measuredCount/$total track(s)")
                    if (embedTags) append(" • embedded $writtenCount")
                    if (skippedCount > 0) append(" • skipped $skippedCount")
                }
                _replayGainScanState.value = ReplayGainScanState(
                    isScanning = false,
                    scannedCount = total,
                    totalCount = total,
                    currentTrackTitle = "",
                    embedTags = embedTags,
                    lastSummary = summaryText
                )
                emitEvent(UiEvent.ShowMessage(summaryText))
            } catch (_: CancellationException) {
                val summaryText = "Scan cancelled after $measuredCount/$total track(s)."
                _replayGainScanState.value = ReplayGainScanState(
                    isScanning = false,
                    scannedCount = measuredCount,
                    totalCount = total,
                    currentTrackTitle = "",
                    embedTags = embedTags,
                    lastSummary = summaryText
                )
                emitEvent(UiEvent.ShowMessage(summaryText))
            }
        }
    }

    fun scanSingleTrackReplayGain(track: AudioTrack, embedTag: Boolean = true) {
        scope.launch {
            val uri = runCatching { track.contentUri.toUri() }.getOrNull() ?: run {
                emitEvent(UiEvent.ShowMessage("Invalid audio URI for ReplayGain scan.", isError = true))
                return@launch
            }
            emitEvent(UiEvent.ShowMessage("Scanning ReplayGain for \"${track.title}\"…"))
            val measurement = ReplayGainScanner.scanAudioUri(appContext, uri, track.durationMs)
            if (measurement == null) {
                emitEvent(UiEvent.ShowMessage("Could not decode audio for ReplayGain scan.", isError = true))
                return@launch
            }
            libraryRepository.saveMeasuredReplayGain(track, measurement.trackGainDb)
            val tagStr = ReplayGainScanner.formatGainTag(measurement.trackGainDb)
            if (embedTag) {
                val summary = libraryRepository.writeTagsToAudioFiles(listOf(track)) {
                    FileTagPayload(
                        replayGainTrackDb = measurement.trackGainDb,
                        replayGainAlbumDb = measurement.trackGainDb
                    )
                }
                val suffix = if (summary.writtenCount > 0) " (embedded in file)" else " (saved in library)"
                emitEvent(UiEvent.ShowMessage("ReplayGain: $tagStr$suffix"))
            } else {
                emitEvent(UiEvent.ShowMessage("ReplayGain measured: $tagStr"))
            }
        }
    }

    fun cancelReplayGainScan() {
        replayGainScanJob?.cancel()
        replayGainScanJob = null
    }

    fun previewBatchSidecarExport() {
        sidecarBatchJob?.cancel()
        sidecarBatchJob = scope.launch {
            _sidecarBatchState.value = SidecarBatchExportState(isPreviewing = true)
            val allLyrics = libraryRepository.getAllLyricsSnapshot()
            val tracksById = libraryStateProvider().allTracks.associateBy { it.id }
            val items = withContext(Dispatchers.IO) {
                allLyrics.mapNotNull { entity ->
                    val track = tracksById[entity.trackId] ?: return@mapNotNull null
                    val raw = if (entity.offsetMs != 0 && !entity.rawLyrics.contains("[offset:", ignoreCase = true)) {
                        "[offset:${entity.offsetMs}]\n${entity.rawLyrics}"
                    } else {
                        entity.rawLyrics
                    }
                    SidecarLrcWriter.diagnoseTrackMatch(appContext, track, raw)
                }
            }
            _sidecarBatchState.value = SidecarBatchExportState(
                isPreviewing = false,
                previewItems = items,
                totalToExport = items.count {
                    it.status == SidecarMatchStatus.MATCHED || it.status == SidecarMatchStatus.MATCHED_OPAQUE
                }
            )
        }
    }

    fun startBatchSidecarExport() {
        val currentItems = _sidecarBatchState.value.previewItems
        val matched = currentItems.filter {
            (it.status == SidecarMatchStatus.MATCHED || it.status == SidecarMatchStatus.MATCHED_OPAQUE) &&
                it.matchedTreeUri != null &&
                it.matchedDirDocId != null
        }
        val skipped = currentItems.size - matched.size
        if (matched.isEmpty()) {
            tryEmitEvent(UiEvent.ShowMessage("No matched lyrics files ready to export."))
            return
        }
        sidecarBatchJob?.cancel()
        sidecarBatchJob = scope.launch {
            var exported = 0
            var failed = 0
            _sidecarBatchState.value = _sidecarBatchState.value.copy(
                isExporting = true,
                exportedCount = 0,
                skippedCount = skipped,
                failedCount = 0,
                totalToExport = matched.size,
                currentTrackTitle = matched.first().track.title,
                lastSummary = null
            )
            try {
                matched.forEach { item ->
                    _sidecarBatchState.value = _sidecarBatchState.value.copy(
                        currentTrackTitle = item.track.title
                    )
                    val result = withContext(Dispatchers.IO) {
                        SidecarLrcWriter.writeIntoResolvedDir(
                            context = appContext,
                            treeUri = item.matchedTreeUri!!,
                            targetDirDocId = item.matchedDirDocId!!,
                            track = item.track,
                            rawLrc = item.rawLrc
                        )
                    }
                    if (result is SidecarLrcWriteResult.Written) {
                        exported++
                    } else {
                        failed++
                    }
                    _sidecarBatchState.value = _sidecarBatchState.value.copy(
                        exportedCount = exported,
                        failedCount = failed
                    )
                }
                val summary = buildString {
                    append("Exported $exported/${matched.size} .lrc file(s)")
                    if (skipped > 0) append(" • $skipped skipped")
                    if (failed > 0) append(" • $failed failed")
                }
                _sidecarBatchState.value = _sidecarBatchState.value.copy(
                    isExporting = false,
                    currentTrackTitle = "",
                    lastSummary = summary
                )
                emitEvent(UiEvent.ShowMessage(summary))
            } catch (_: CancellationException) {
                val summary = "Export cancelled after $exported/${matched.size} file(s)."
                _sidecarBatchState.value = _sidecarBatchState.value.copy(
                    isExporting = false,
                    currentTrackTitle = "",
                    lastSummary = summary
                )
                emitEvent(UiEvent.ShowMessage(summary))
            }
        }
    }

    fun cancelBatchSidecarExport() {
        sidecarBatchJob?.cancel()
        sidecarBatchJob = null
    }

    fun dismissBatchSidecarReport() {
        sidecarBatchJob?.cancel()
        _sidecarBatchState.value = SidecarBatchExportState()
    }
}
