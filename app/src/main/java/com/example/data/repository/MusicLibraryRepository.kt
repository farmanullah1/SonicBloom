package com.example.data.repository

import android.app.PendingIntent
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.room.withTransaction
import coil.Coil
import com.example.data.local.CustomSmartPlaylistEntity
import com.example.data.local.DailyListeningStatEntity
import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.ImportedTrackEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.local.QueueSnapshotEntity
import com.example.data.local.SonicBloomDao
import com.example.data.local.SonicBloomDatabase
import com.example.data.local.TrackLyricsEntity
import com.example.data.local.TrackMetadataOverrideEntity
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.AutoEqProfile
import com.example.data.model.BluetoothDeviceEqBinding
import com.example.data.model.CustomEqPreset
import com.example.data.model.CustomEqPresetUndoSnapshot
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.DeviceEqProfile
import com.example.data.model.ErrorSeverity
import com.example.data.model.PlaylistInfo
import com.example.data.model.QueueSnapshotSummary
import com.example.data.model.SmartPlaylistRuleSet
import com.example.data.model.TrackAnnotation
import com.example.data.model.TrackBookmark
import com.example.data.model.TrackLyrics
import com.example.data.model.WaveformData
import com.example.data.repository.LibraryEqAndSessionStore.Companion.toDomainAutoEqProfile
import com.example.data.repository.LibraryEqAndSessionStore.Companion.toDomainBluetoothEqBinding
import com.example.diagnostics.AppErrorLogger
import com.example.ui.util.ArtDiskCacheManager
import com.example.ui.util.ArtworkColorExtractor
import com.example.ui.util.BackupRestoreSummary
import com.example.ui.util.BatchFileWriteSummary
import com.example.ui.util.FileTagPayload
import com.example.ui.util.SmartPlaylistEvaluator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

sealed interface LibraryScanResult {
    data class Success(val count: Int) : LibraryScanResult
    data object PermissionDenied : LibraryScanResult
    data class Failure(val message: String) : LibraryScanResult
}

data class ImportAudioResult(
    val importedTracks: List<AudioTrack>,
    val failedCount: Int,
    val errorMessage: String? = null,
    val nonPersistableCount: Int = 0
)

data class M3uImportOutcome(
    val playlistId: Long?,
    val playlistName: String,
    val matchedCount: Int,
    val skippedCount: Int
)

class MusicLibraryRepository(
    private val context: Context,
    private val dao: SonicBloomDao,
    private val database: SonicBloomDatabase? = null,
    private val studioPreferencesSnapshotProvider: (suspend () -> com.example.data.local.PlayerPreferences)? = null,
    private val restoreStudioPreferences: (suspend (
        customThemePresets: List<com.example.data.model.ThemePresetBundle>,
        genreEqBindings: Map<String, String>,
        perTrackAudioMemory: Map<String, com.example.data.model.TrackAudioMemory>,
        collectionThemeOverrides: Map<String, String>,
        savedAbLoops: Map<String, List<com.example.data.model.SavedAbLoop>>,
        bookmarkNotes: Map<String, String>
    ) -> Unit)? = null,
    private val restorePhase18Preferences: (suspend (
        playlistOverrides: Map<Long, com.example.data.model.PlaylistPlaybackOverride>,
        trackLinerNotes: Map<String, String>,
        pinnedPlaylistIds: Set<Long>
    ) -> Unit)? = null,
    private val onBackupExported: (suspend (Long) -> Unit)? = null
) {
    private val scannedMediaStoreTracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    private val isScanningFlow = MutableStateFlow(false)
    private val _artCacheSizeBytes = MutableStateFlow(0L)
    private val repoIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val scanMutex = Mutex()

    private val mediaStoreScanner = MediaStoreScanner(context)
    private val safImporter = SafImporter(
        context = context,
        dao = dao,
        artCacheDirProvider = ::artCacheDir,
        onArtCacheChanged = ::refreshArtCacheSize
    )
    private val waveformIndexer = WaveformIndexer(context, dao)
    private val eqAndSessionStore = LibraryEqAndSessionStore(dao)
    private val metadataStore = LibraryMetadataStore(context, dao)
    private val backupManager by lazy {
        LibraryBackupManager(
            context = context,
            dao = dao,
            runInTransaction = ::runInTransaction,
            playlistsProvider = { playlists },
            allTracksProvider = { allTracks },
            createPlaylist = ::createPlaylist,
            addTracksToPlaylist = ::addTracksToPlaylist,
            studioPreferencesSnapshotProvider = studioPreferencesSnapshotProvider,
            restoreStudioPreferences = restoreStudioPreferences,
            restorePhase18Preferences = restorePhase18Preferences,
            onBackupExported = onBackupExported
        )
    }

    val isScanning: Flow<Boolean> = isScanningFlow
    val artCacheSizeBytes: StateFlow<Long> = _artCacheSizeBytes.asStateFlow()

    init {
        repoIoScope.launch { refreshArtCacheSize() }
    }

    private fun artCacheDir(): File = File(context.cacheDir, "album_art")
    private fun coilCacheDir(): File = File(context.cacheDir, "coil_image_cache")

    private fun refreshArtCacheSize() {
        _artCacheSizeBytes.value =
            ArtDiskCacheManager.computeDirectorySizeBytes(artCacheDir()) +
                ArtDiskCacheManager.computeDirectorySizeBytes(coilCacheDir())
    }

    private val baseTracksFlow: Flow<List<AudioTrack>> = combine(
        scannedMediaStoreTracks,
        dao.observeImportedTracks(),
        dao.observeFavorites(),
        dao.observePlayHistory(),
        dao.observeMetadataOverrides()
    ) { scanned, imported, favorites, history, overrides ->
        val favIds = favorites.map { it.trackId }.toSet()
        val historyMap = history.associateBy { it.trackId }
        val overrideMap = overrides.associateBy { it.trackId }
        val importedTracks = imported.map { entity ->
            AudioTrack(
                id = entity.id,
                contentUri = entity.contentUri,
                title = entity.title,
                artist = entity.artist,
                album = entity.album,
                albumId = -1L,
                durationMs = entity.durationMs,
                albumArtUri = entity.albumArtUri,
                folderName = entity.folderName,
                mimeType = entity.mimeType,
                bitrateKbps = entity.bitrateKbps,
                sizeBytes = entity.sizeBytes,
                dateAddedSec = entity.addedAt / 1000L,
                isImported = true,
                relativeFolderPath = if (entity.folderName != "Imported Files") entity.folderName else ""
            )
        }
        val merged = (scanned + importedTracks).distinctBy { it.contentUri }
        merged.map { track ->
            val hist = historyMap[track.id]
            val tagOverride = overrideMap[track.id]
            val customArt = tagOverride?.customArtUri?.takeIf { it.isNotBlank() }
            track.copy(
                title = tagOverride?.title?.takeIf { it.isNotBlank() } ?: track.title,
                artist = tagOverride?.artist?.takeIf { it.isNotBlank() } ?: track.artist,
                album = tagOverride?.album?.takeIf { it.isNotBlank() } ?: track.album,
                genre = tagOverride?.genre?.takeIf { it.isNotBlank() } ?: track.genre,
                year = tagOverride?.year?.takeIf { it > 1900 } ?: track.year,
                albumArtUri = customArt ?: track.albumArtUri,
                hasCustomArtwork = customArt != null,
                isFavorite = favIds.contains(track.id),
                playCount = hist?.playCount ?: 0,
                lastPlayedAt = hist?.lastPlayedAt ?: 0L,
                isMetadataOverridden = tagOverride != null
            )
        }
    }

    val trackAnnotations: StateFlow<Map<String, TrackAnnotation>> = dao.observeTrackAnnotations()
        .map { entities ->
            entities.associate { entity ->
                val moods = entity.moodTagsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                entity.trackId to TrackAnnotation(
                    trackId = entity.trackId,
                    rating = entity.rating.coerceIn(0, 5),
                    moodTags = moods,
                    resumePositionMs = entity.resumePositionMs.coerceAtLeast(0L),
                    updatedAt = entity.updatedAt
                )
            }
        }
        .catch { throwable ->
            if (throwable is IllegalStateException &&
                (database?.isOpen == false || throwable.message?.contains("closed", ignoreCase = true) == true)
            ) {
                emit(emptyMap())
            } else {
                throw throwable
            }
        }
        .stateIn(
            scope = repoIoScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L),
            initialValue = emptyMap()
        )

    private val smartRuleAnnotationsFlow: Flow<Map<String, TrackAnnotation>> = trackAnnotations
        .map { fullMap ->
            fullMap.mapValues { (trackId, ann) ->
                TrackAnnotation(trackId, ann.rating, ann.moodTags, 0L, 0L)
            }
        }
        .distinctUntilChanged()

    val allTracks: Flow<List<AudioTrack>> = combine(
        baseTracksFlow,
        dao.observeAllWaveformPeaks()
    ) { tracks, cachedWaveforms ->
        val wfMap = if (cachedWaveforms.isEmpty()) emptyMap() else cachedWaveforms.associateBy { it.trackId }
        if (wfMap.isEmpty()) return@combine tracks
        tracks.map { track ->
            val wf = wfMap[track.id]
            val finiteReplayGain = wf?.replayGainDb?.takeIf { it.isFinite() } ?: track.replayGainDb?.takeIf { it.isFinite() }
            track.copy(
                sampleRateHz = wf?.sampleRateHz?.takeIf { it > 0 } ?: track.sampleRateHz,
                channelCount = wf?.channelCount?.takeIf { it > 0 } ?: track.channelCount,
                replayGainDb = finiteReplayGain
            )
        }
    }

    val customSmartPlaylists: Flow<List<CustomSmartPlaylist>> = combine(
        dao.observeCustomSmartPlaylists(),
        allTracks,
        smartRuleAnnotationsFlow
    ) { entities, tracks, annotations ->
        entities.map { entity ->
            val ruleSet = runCatching {
                Json.decodeFromString<SmartPlaylistRuleSet>(entity.rulesJson)
            }.getOrDefault(SmartPlaylistRuleSet())
            val matched = SmartPlaylistEvaluator.matchingTracks(
                tracks = tracks,
                ruleSet = ruleSet,
                annotations = annotations
            )
            CustomSmartPlaylist(
                id = entity.id,
                name = entity.name,
                ruleSet = ruleSet,
                trackIds = matched.map { it.id },
                coverArtUri = matched.firstOrNull { it.albumArtUri != null }?.albumArtUri
            )
        }
    }

    val dailyListeningStats: Flow<List<DailyListeningStatEntity>> = dao.observeDailyListeningStats()

    val deviceEqProfiles: Flow<Map<AudioOutputRoute, DeviceEqProfile>> = dao.observeDeviceEqProfiles().map { entities ->
        entities.mapNotNull { e ->
            val route = runCatching { AudioOutputRoute.valueOf(e.routeType) }.getOrNull() ?: return@mapNotNull null
            val levels = e.dspBandLevelsCsv.split(',').mapNotNull { it.trim().toIntOrNull() }
            route to DeviceEqProfile(
                route = route,
                dspBandLevelsMb = List(10) { idx -> levels.getOrElse(idx) { 0 }.coerceIn(-1500, 1500) },
                preampDb = e.preampDb.takeIf { it.isFinite() }?.coerceIn(-12f, 12f) ?: 0f,
                stereoWidth = e.stereoWidth.takeIf { it.isFinite() }?.coerceIn(0f, 2f) ?: 1f,
                bassBoostStrength = e.bassBoostStrength.coerceIn(0, 1000),
                virtualizerStrength = e.virtualizerStrength.coerceIn(0, 1000),
                monoDownmix = e.monoDownmix,
                autoEqProfileName = e.autoEqProfileName?.takeIf { it.isNotBlank() }
            )
        }.toMap()
    }

    val bluetoothEqBindings: Flow<List<BluetoothDeviceEqBinding>> = dao.observeBluetoothEqBindings().map { entities ->
        entities.map { it.toDomainBluetoothEqBinding() }
    }

    val playlists: Flow<List<PlaylistInfo>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistTracks(),
        allTracks
    ) { entities, crossRefs, tracks ->
        val tracksById = tracks.associateBy { it.id }
        val refsByPlaylist = crossRefs.groupBy { it.playlistId }
        entities.map { entity ->
            val validTrackIds = refsByPlaylist[entity.id].orEmpty().mapNotNull { ref ->
                if (tracksById.containsKey(ref.trackId)) ref.trackId else null
            }
            PlaylistInfo(
                id = entity.id,
                name = entity.name,
                trackIds = validTrackIds,
                coverArtUri = validTrackIds.firstOrNull()?.let { tracksById[it]?.albumArtUri }
            )
        }
    }

    val customEqPresets: Flow<List<CustomEqPreset>> = dao.observeCustomEqPresets().map { entities ->
        entities.map { entity ->
            val levels = runCatching {
                Json.decodeFromString<List<Int>>(entity.bandLevelsCsv)
            }.getOrElse {
                entity.bandLevelsCsv.split(',').mapNotNull { it.trim().toIntOrNull() }
            }
            CustomEqPreset(entity.name, levels, entity.bassBoostStrength, entity.virtualizerStrength)
        }
    }

    val queueSnapshots: Flow<List<QueueSnapshotSummary>> = dao.observeQueueSnapshots().map { entities ->
        entities.map { entity ->
            val trackIds = entity.trackIdsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            val pinnedIds = entity.pinnedTrackIdsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            QueueSnapshotSummary(
                id = entity.id,
                name = entity.name,
                trackIds = trackIds,
                pinnedTrackIds = pinnedIds,
                currentIndex = entity.currentIndex.coerceAtLeast(0),
                trackCount = entity.trackCount.takeIf { it > 0 } ?: trackIds.size,
                updatedAt = entity.updatedAt
            )
        }
    }

    val autoEqProfiles: Flow<List<AutoEqProfile>> = dao.observeAutoEqProfiles().map { entities ->
        entities.map { entity -> entity.toDomainAutoEqProfile() }
    }

    suspend fun scanDeviceMediaStore(): LibraryScanResult = scanMutex.withLock {
        isScanningFlow.value = true
        return try {
            val outcome = withContext(Dispatchers.IO) { mediaStoreScanner.queryMediaStoreAudioWithSidecars() }
            scannedMediaStoreTracks.value = outcome.tracks
            if (outcome.sidecarLrcByTrackId.isNotEmpty()) {
                withContext(Dispatchers.IO) { indexSidecarLyricsIfMissing(outcome.sidecarLrcByTrackId) }
            }
            LibraryScanResult.Success(outcome.tracks.size)
        } catch (sec: SecurityException) {
            AppErrorLogger.logNonFatal("LibraryRepository", "Audio storage permission denied during MediaStore scan.", sec, ErrorSeverity.WARNING)
            LibraryScanResult.PermissionDenied
        } catch (e: Exception) {
            AppErrorLogger.logNonFatal("LibraryRepository", e.localizedMessage ?: "Unable to scan audio storage.", e, ErrorSeverity.ERROR)
            LibraryScanResult.Failure(e.localizedMessage ?: "Unable to scan audio storage.")
        } finally {
            isScanningFlow.value = false
        }
    }

    private suspend fun indexSidecarLyricsIfMissing(sidecars: Map<String, Uri>) {
        if (sidecars.isEmpty()) return
        val existingTrackIds = dao.getAllLyricsTrackIds().toMutableSet()
        sidecars.forEach { (trackId, lrcUri) ->
            if (!existingTrackIds.contains(trackId)) {
                val raw = runCatching {
                    context.contentResolver.openInputStream(lrcUri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()?.takeIf { it.isNotBlank() }
                if (raw != null) {
                    dao.insertLyricsIfMissing(TrackLyricsEntity(trackId, raw, "Sidecar .lrc", 0))
                    existingTrackIds.add(trackId)
                }
            }
        }
    }

    suspend fun collectAudioUrisFromTree(treeUri: Uri, maxDepth: Int = 4, maxFiles: Int = 400): Pair<String?, List<Pair<Uri, String>>> =
        safImporter.collectAudioUrisFromTree(treeUri, maxDepth, maxFiles)
    internal suspend fun collectAudioAndLrcFromTree(treeUri: Uri, maxDepth: Int = 4, maxFiles: Int = 400): SafTreeScanOutcome =
        safImporter.collectAudioAndLrcFromTree(treeUri, maxDepth, maxFiles)
    suspend fun importAudioUris(
        uris: List<Uri>,
        folderOverridesByUri: Map<String, String> = emptyMap(),
        sidecarLrcByAudioUri: Map<String, Uri> = emptyMap()
    ): ImportAudioResult = safImporter.importAudioUris(uris, folderOverridesByUri, sidecarLrcByAudioUri)
    suspend fun resolveEmbeddedArtworkIfMissing(track: AudioTrack): String? =
        safImporter.resolveEmbeddedArtworkIfMissing(track)

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    suspend fun clearArtworkCache(): Long = withContext(Dispatchers.IO) {
        val removed = ArtDiskCacheManager.clearDirectory(artCacheDir()) +
            ArtDiskCacheManager.clearDirectory(coilCacheDir())
        runCatching {
            val loader = Coil.imageLoader(context)
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        }
        ArtworkColorExtractor.clearMemoryCache()
        refreshArtCacheSize()
        removed
    }

    suspend fun getOrExtractWaveform(track: AudioTrack): WaveformData = waveformIndexer.getOrExtractWaveform(track)
    suspend fun getCachedGainsForAlbumTracks(trackIds: List<String>): List<Float> = waveformIndexer.getCachedGainsForAlbumTracks(trackIds)
    suspend fun getTrackNormalizationGainDb(trackId: String): Float = waveformIndexer.getTrackNormalizationGainDb(trackId)
    internal suspend fun getCachedWaveformTrackIds(): List<String> = withContext(Dispatchers.IO) { dao.getCachedWaveformTrackIds() }
    internal fun isBackgroundIndexingConstrained(): Boolean = waveformIndexer.isBackgroundIndexingConstrained()
    suspend fun runIdleWaveformPreIndex(
        tracks: List<AudioTrack>,
        shouldPause: () -> Boolean,
        onStatusChanged: (isRunning: Boolean) -> Unit
    ) = waveformIndexer.runIdleWaveformPreIndex(tracks, shouldPause, onStatusChanged)

    suspend fun toggleFavorite(trackId: String, currentlyFavorite: Boolean) {
        if (currentlyFavorite) dao.deleteFavorite(trackId) else dao.insertFavorite(FavoriteTrackEntity(trackId = trackId))
    }
    suspend fun recordPlayback(trackId: String) = dao.recordPlaybackTransaction(trackId, System.currentTimeMillis())
    suspend fun createPlaylist(name: String): Long = dao.insertPlaylist(PlaylistEntity(name = name.trim()))
    suspend fun renamePlaylist(playlistId: Long, newName: String) = dao.renamePlaylist(playlistId, newName.trim())
    suspend fun deletePlaylist(playlistId: Long) = dao.deletePlaylistWithTracks(playlistId)
    suspend fun addTrackToPlaylist(playlistId: Long, trackId: String) = dao.addTracksToPlaylistTransaction(playlistId, listOf(trackId))
    suspend fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) {
        if (trackIds.isEmpty()) return
        dao.addTracksToPlaylistTransaction(playlistId, trackIds)
    }
    suspend fun getPlaylistTracksSnapshot(playlistId: Long): List<PlaylistTrackCrossRef> = dao.getPlaylistTracksSnapshot(playlistId)
    suspend fun restorePlaylistTracksSnapshot(playlistId: Long, snapshot: List<PlaylistTrackCrossRef>) {
        if (snapshot.isEmpty()) return
        dao.restorePlaylistTracksTransaction(playlistId, snapshot)
    }
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) = dao.removeTrackFromPlaylist(playlistId, trackId)
    suspend fun reorderPlaylistTracks(playlistId: Long, orderedTrackIds: List<String>) {
        if (orderedTrackIds.isEmpty()) return
        dao.reorderPlaylistTracksTransaction(playlistId, orderedTrackIds)
    }

    suspend fun exportPlaylistToM3u(targetUri: Uri, playlistName: String, tracks: List<AudioTrack>): Result<Int> =
        backupManager.exportPlaylistToM3u(targetUri, playlistName, tracks)
    suspend fun importPlaylistFromM3u(sourceUri: Uri, fallbackName: String): Result<M3uImportOutcome> =
        backupManager.importPlaylistFromM3u(sourceUri, fallbackName)
    suspend fun exportLibraryBackupJson(targetUri: Uri): Result<Int> = backupManager.exportLibraryBackupJson(targetUri)
    suspend fun importLibraryBackupJson(sourceUri: Uri): Result<BackupRestoreSummary> = backupManager.importLibraryBackupJson(sourceUri)

    private suspend fun <T> runInTransaction(block: suspend () -> T): T =
        if (database != null) database.withTransaction { block() } else block()

    // Metadata, art, tags, ReplayGain, lyrics, ratings, moods, bookmarks
    suspend fun saveTrackMetadataOverride(trackId: String, title: String, artist: String, album: String, genre: String = "", year: Int = 0) =
        metadataStore.saveTrackMetadataOverride(trackId, title, artist, album, genre, year)
    suspend fun snapshotMetadataOverrides(trackIds: List<String>): Map<String, TrackMetadataOverrideEntity?> =
        metadataStore.snapshotMetadataOverrides(trackIds)
    suspend fun restoreMetadataOverrides(snapshots: Map<String, TrackMetadataOverrideEntity?>) =
        metadataStore.restoreMetadataOverrides(snapshots)
    suspend fun saveBatchMetadataOverrides(tracks: List<AudioTrack>, artist: String?, album: String?, genre: String?, year: Int?) =
        metadataStore.saveBatchMetadataOverrides(tracks, artist, album, genre, year)
    suspend fun saveCustomArtworkFromPicker(tracks: List<AudioTrack>, sourceUri: Uri): Result<String> =
        metadataStore.saveCustomArtworkFromPicker(tracks, sourceUri)
    suspend fun clearCustomArtwork(trackId: String) = metadataStore.clearCustomArtwork(trackId)
    suspend fun clearTrackMetadataOverride(trackId: String) = metadataStore.clearTrackMetadataOverride(trackId)
    suspend fun writeTagsToAudioFiles(tracks: List<AudioTrack>, payloadProvider: (AudioTrack) -> FileTagPayload): BatchFileWriteSummary =
        metadataStore.writeTagsToAudioFiles(tracks, payloadProvider)
    suspend fun saveMeasuredReplayGain(track: AudioTrack, gainDb: Float) = metadataStore.saveMeasuredReplayGain(track, gainDb)
    suspend fun getRawLyricsText(trackId: String): String? = metadataStore.getRawLyricsText(trackId)
    suspend fun getAllLyricsSnapshot(): List<TrackLyricsEntity> = withContext(Dispatchers.IO) {
        dao.getAllLyricsSnapshot()
    }
    fun observeTrackLyrics(trackId: String): Flow<TrackLyrics?> = metadataStore.observeTrackLyrics(trackId)
    suspend fun saveLyricsOffset(track: AudioTrack, currentLyrics: TrackLyrics?, offsetMs: Int) =
        metadataStore.saveLyricsOffset(track, currentLyrics, offsetMs)
    suspend fun importLyricsFile(trackId: String, uri: Uri): Result<TrackLyrics> = metadataStore.importLyricsFile(trackId, uri)
    suspend fun loadEmbeddedLyricsIfAvailable(track: AudioTrack): TrackLyrics? = metadataStore.loadEmbeddedLyricsIfAvailable(track)
    suspend fun clearTrackLyrics(trackId: String) = metadataStore.clearTrackLyrics(trackId)
    suspend fun saveEditedLyrics(trackId: String, rawLrcText: String, isSynced: Boolean) =
        metadataStore.saveEditedLyrics(trackId, rawLrcText, isSynced)
    suspend fun exportLyricsToUri(rawLrcText: String, targetUri: Uri): Result<Unit> =
        metadataStore.exportLyricsToUri(rawLrcText, targetUri)
    suspend fun setTrackRating(trackId: String, rating: Int) = metadataStore.setTrackRating(trackId, rating)
    suspend fun setTrackMoodTags(trackId: String, moodTags: List<String>) = metadataStore.setTrackMoodTags(trackId, moodTags)
    fun getLatestTrackAnnotation(trackId: String): TrackAnnotation? = trackAnnotations.value[trackId]
    suspend fun saveTrackResumePosition(trackId: String, positionMs: Long) = metadataStore.saveTrackResumePosition(trackId, positionMs)
    fun observeBookmarksForTrack(trackId: String): Flow<List<TrackBookmark>> = metadataStore.observeBookmarksForTrack(trackId)
    suspend fun addTrackBookmark(trackId: String, positionMs: Long, label: String): Long =
        metadataStore.addTrackBookmark(trackId, positionMs, label)
    suspend fun deleteTrackBookmark(bookmarkId: Long) = metadataStore.deleteTrackBookmark(bookmarkId)

    // EQ presets, AutoEq, BT/route EQ bindings, queue snapshots, session queue, smart playlists, stats
    suspend fun saveCustomEqPreset(name: String, bandLevelsMb: List<Int>, bassBoostStrength: Int, virtualizerStrength: Int) =
        eqAndSessionStore.saveCustomEqPreset(name, bandLevelsMb, bassBoostStrength, virtualizerStrength)
    suspend fun deleteCustomEqPreset(name: String) = eqAndSessionStore.deleteCustomEqPreset(name)
    suspend fun getCustomEqPresetSnapshot(name: String): CustomEqPresetUndoSnapshot? = eqAndSessionStore.getCustomEqPresetSnapshot(name)
    suspend fun restoreCustomEqPreset(snapshot: CustomEqPresetUndoSnapshot) = eqAndSessionStore.restoreCustomEqPreset(snapshot)
    suspend fun getCustomSmartPlaylistSnapshot(id: Long): CustomSmartPlaylistEntity? = eqAndSessionStore.getCustomSmartPlaylistSnapshot(id)
    suspend fun restoreCustomSmartPlaylist(entity: CustomSmartPlaylistEntity): Long = eqAndSessionStore.restoreCustomSmartPlaylist(entity)
    suspend fun saveQueueSnapshot(name: String, trackIds: List<String>, pinnedTrackIds: Set<String>, currentIndex: Int): Long =
        eqAndSessionStore.saveQueueSnapshot(name, trackIds, pinnedTrackIds, currentIndex)
    suspend fun getQueueSnapshotEntity(id: Long): QueueSnapshotEntity? = eqAndSessionStore.getQueueSnapshotEntity(id)
    suspend fun restoreQueueSnapshotEntity(entity: QueueSnapshotEntity): Long = eqAndSessionStore.restoreQueueSnapshotEntity(entity)
    suspend fun deleteQueueSnapshot(id: Long) = eqAndSessionStore.deleteQueueSnapshot(id)
    suspend fun saveAutoEqProfile(profile: AutoEqProfile) = eqAndSessionStore.saveAutoEqProfile(profile)
    suspend fun getAutoEqProfile(name: String): AutoEqProfile? = eqAndSessionStore.getAutoEqProfile(name)
    suspend fun deleteAutoEqProfile(name: String) = eqAndSessionStore.deleteAutoEqProfile(name)
    suspend fun recordDailyListening(durationMs: Long, incrementPlay: Boolean = true) =
        eqAndSessionStore.recordDailyListening(durationMs, incrementPlay)
    suspend fun saveCustomSmartPlaylist(id: Long = 0L, name: String, ruleSet: SmartPlaylistRuleSet): Long =
        eqAndSessionStore.saveCustomSmartPlaylist(id, name, ruleSet)
    suspend fun deleteCustomSmartPlaylist(id: Long) = eqAndSessionStore.deleteCustomSmartPlaylist(id)
    suspend fun getDeviceEqProfile(route: AudioOutputRoute): DeviceEqProfile? = eqAndSessionStore.getDeviceEqProfile(route)
    suspend fun saveDeviceEqProfile(profile: DeviceEqProfile) = eqAndSessionStore.saveDeviceEqProfile(profile)
    suspend fun setRouteAutoEqBinding(route: AudioOutputRoute, profileName: String?) = eqAndSessionStore.setRouteAutoEqBinding(route, profileName)
    suspend fun getBluetoothEqBinding(deviceLabel: String): BluetoothDeviceEqBinding? = eqAndSessionStore.getBluetoothEqBinding(deviceLabel)
    suspend fun saveBluetoothEqBinding(binding: BluetoothDeviceEqBinding) = eqAndSessionStore.saveBluetoothEqBinding(binding)
    suspend fun deleteBluetoothEqBinding(deviceKey: String) = eqAndSessionStore.deleteBluetoothEqBinding(deviceKey)
    suspend fun saveSessionQueue(queueTrackIds: List<String>, historyTrackIds: List<String>) =
        eqAndSessionStore.saveSessionQueue(queueTrackIds, historyTrackIds)
    suspend fun getSessionQueueSnapshot(): Pair<List<String>, List<String>> = eqAndSessionStore.getSessionQueueSnapshot()

    suspend fun removeImportedTracks(trackIds: List<String>): Int = withContext(Dispatchers.IO) {
        if (trackIds.isEmpty()) return@withContext 0
        dao.removeImportedTracksCascade(trackIds)
        trackIds.size
    }
    suspend fun pruneStaleImportedTracks(): List<ImportedTrackEntity> = safImporter.pruneStaleImportedTracks()
    suspend fun restoreImportedTracks(entities: List<ImportedTrackEntity>) = withContext(Dispatchers.IO) {
        if (entities.isEmpty()) return@withContext
        dao.insertImportedTracks(entities)
    }
    fun createMediaStoreDeleteRequest(uris: List<Uri>): PendingIntent? {
        if (uris.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return runCatching { MediaStore.createDeleteRequest(context.contentResolver, uris) }.getOrNull()
    }
}
