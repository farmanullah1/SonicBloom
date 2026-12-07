package com.example.data.repository

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.room.withTransaction
import com.example.data.local.CustomEqPresetEntity
import com.example.data.local.CustomSmartPlaylistEntity
import com.example.data.local.DailyListeningStatEntity
import com.example.data.local.DeviceEqProfileEntity
import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.ImportedTrackEntity
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.local.SessionQueueEntryEntity
import com.example.data.local.SonicBloomDao
import com.example.data.local.SonicBloomDatabase
import com.example.data.local.TrackAnnotationEntity
import com.example.data.local.TrackBookmarkEntity
import com.example.data.local.TrackLyricsEntity
import com.example.data.local.TrackMetadataOverrideEntity
import com.example.data.local.WaveformPeakEntity
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.CustomEqPreset
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.DeviceEqProfile
import com.example.data.model.ErrorSeverity
import com.example.data.model.PlaylistInfo
import com.example.data.model.SmartPlaylistRuleSet
import com.example.data.model.TrackBookmark
import com.example.data.model.TrackLyrics
import com.example.data.model.WaveformData
import com.example.diagnostics.AppErrorLogger
import com.example.ui.util.BackupRestoreSummary
import com.example.ui.util.LibraryBackupCodec
import com.example.ui.util.ListeningAnalytics
import com.example.ui.util.ArtDiskCacheManager
import com.example.ui.util.ArtworkColorExtractor
import com.example.ui.util.AudioTagInspector
import com.example.ui.util.LyricsParser
import com.example.ui.util.M3uPlaylistCodec
import com.example.ui.util.SmartPlaylistEvaluator
import com.example.ui.util.WaveformExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.coroutines.coroutineContext

sealed interface LibraryScanResult {
    data class Success(val count: Int) : LibraryScanResult
    data object PermissionDenied : LibraryScanResult
    data class Failure(val message: String) : LibraryScanResult
}

data class ImportAudioResult(
    val importedTracks: List<AudioTrack>,
    val failedCount: Int,
    val errorMessage: String? = null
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
    private val database: SonicBloomDatabase? = null
) {
    private val scannedMediaStoreTracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    private val isScanningFlow = MutableStateFlow(false)
    private val _artCacheSizeBytes = MutableStateFlow(0L)
    private val repoIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val scanMutex = Mutex()

    val isScanning: Flow<Boolean> = isScanningFlow
    val artCacheSizeBytes: StateFlow<Long> = _artCacheSizeBytes.asStateFlow()

    init {
        repoIoScope.launch {
            refreshArtCacheSize()
        }
    }

    private fun artCacheDir(): File = File(context.cacheDir, "album_art")

    private fun refreshArtCacheSize() {
        _artCacheSizeBytes.value = ArtDiskCacheManager.computeDirectorySizeBytes(artCacheDir())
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

    val allTracks: Flow<List<AudioTrack>> = combine(
        baseTracksFlow,
        dao.observeAllWaveformPeaks(),
        dao.observeTrackAnnotations()
    ) { tracks, cachedWaveforms, annotations ->
        val wfMap = if (cachedWaveforms.isEmpty()) emptyMap() else cachedWaveforms.associateBy { it.trackId }
        val annMap = if (annotations.isEmpty()) emptyMap() else annotations.associateBy { it.trackId }
        if (wfMap.isEmpty() && annMap.isEmpty()) return@combine tracks

        tracks.map { track ->
            val wf = wfMap[track.id]
            val ann = annMap[track.id]
            val moods = ann?.moodTagsCsv
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            val finiteReplayGain = wf?.replayGainDb?.takeIf { it.isFinite() } ?: track.replayGainDb?.takeIf { it.isFinite() }
            track.copy(
                sampleRateHz = wf?.sampleRateHz?.takeIf { it > 0 } ?: track.sampleRateHz,
                channelCount = wf?.channelCount?.takeIf { it > 0 } ?: track.channelCount,
                replayGainDb = finiteReplayGain,
                rating = (ann?.rating ?: 0).coerceIn(0, 5),
                moodTags = moods,
                resumePositionMs = (ann?.resumePositionMs ?: 0L).coerceAtLeast(0L)
            )
        }
    }

    val customSmartPlaylists: Flow<List<CustomSmartPlaylist>> = combine(
        dao.observeCustomSmartPlaylists(),
        allTracks
    ) { entities, tracks ->
        entities.map { entity ->
            val ruleSet = runCatching {
                Json.decodeFromString<SmartPlaylistRuleSet>(entity.rulesJson)
            }.getOrDefault(SmartPlaylistRuleSet())
            val matched = SmartPlaylistEvaluator.matchingTracks(tracks, ruleSet)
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
            val normalized = List(10) { idx -> levels.getOrElse(idx) { 0 }.coerceIn(-1500, 1500) }
            route to DeviceEqProfile(
                route = route,
                dspBandLevelsMb = normalized,
                preampDb = e.preampDb.takeIf { it.isFinite() }?.coerceIn(-12f, 12f) ?: 0f,
                stereoWidth = e.stereoWidth.takeIf { it.isFinite() }?.coerceIn(0f, 2f) ?: 1f,
                bassBoostStrength = e.bassBoostStrength.coerceIn(0, 1000),
                virtualizerStrength = e.virtualizerStrength.coerceIn(0, 1000),
                monoDownmix = e.monoDownmix
            )
        }.toMap()
    }

    val playlists: Flow<List<PlaylistInfo>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistTracks(),
        allTracks
    ) { entities, crossRefs, tracks ->
        val tracksById = tracks.associateBy { it.id }
        val refsByPlaylist = crossRefs.groupBy { it.playlistId }
        entities.map { entity ->
            val refs = refsByPlaylist[entity.id].orEmpty()
            val validTrackIds = refs.mapNotNull { ref ->
                if (tracksById.containsKey(ref.trackId)) ref.trackId else null
            }
            val cover = validTrackIds.firstOrNull()?.let { tracksById[it]?.albumArtUri }
            PlaylistInfo(
                id = entity.id,
                name = entity.name,
                trackIds = validTrackIds,
                coverArtUri = cover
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
            CustomEqPreset(
                name = entity.name,
                bandLevelsMb = levels,
                bassBoostStrength = entity.bassBoostStrength,
                virtualizerStrength = entity.virtualizerStrength
            )
        }
    }

    suspend fun scanDeviceMediaStore(): LibraryScanResult = scanMutex.withLock {
        isScanningFlow.value = true
        return try {
            val tracks = withContext(Dispatchers.IO) {
                queryMediaStoreAudio()
            }
            scannedMediaStoreTracks.value = tracks
            LibraryScanResult.Success(tracks.size)
        } catch (sec: SecurityException) {
            AppErrorLogger.logNonFatal(
                component = "LibraryRepository",
                message = "Audio storage permission denied during MediaStore scan.",
                throwable = sec,
                severity = ErrorSeverity.WARNING
            )
            LibraryScanResult.PermissionDenied
        } catch (e: Exception) {
            AppErrorLogger.logNonFatal(
                component = "LibraryRepository",
                message = e.localizedMessage ?: "Unable to scan audio storage.",
                throwable = e,
                severity = ErrorSeverity.ERROR
            )
            LibraryScanResult.Failure(
                e.localizedMessage ?: "Unable to scan audio storage."
            )
        } finally {
            isScanningFlow.value = false
        }
    }

    private fun queryMediaStoreAudio(): List<AudioTrack> {
        val result = mutableListOf<AudioTrack>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
                add(MediaStore.Audio.Media.GENRE)
                add(MediaStore.Audio.Media.DISC_NUMBER)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.MIME_TYPE} LIKE 'audio/%'"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        context.contentResolver.query(
            collection,
            projection,
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
            if (idCol < 0) return@use
            val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val dateCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val trackCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
            val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
            val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            }
            val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
            } else {
                -1
            }
            val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
            } else {
                -1
            }
            val discCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.DISC_NUMBER)
            } else {
                -1
            }

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val durationMs = if (durationCol >= 0 && !cursor.isNull(durationCol)) {
                    cursor.getLong(durationCol)
                } else 0L
                if (durationMs < 1000L) continue

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                val albumId = if (albumIdCol >= 0 && !cursor.isNull(albumIdCol)) {
                    cursor.getLong(albumIdCol)
                } else -1L
                val albumArtUri = if (albumId > 0) {
                    ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    ).toString()
                } else {
                    null
                }

                val displayName = if (displayNameCol >= 0 && !cursor.isNull(displayNameCol)) {
                    cursor.getString(displayNameCol).orEmpty()
                } else ""
                val rawTitle = if (titleCol >= 0 && !cursor.isNull(titleCol)) {
                    cursor.getString(titleCol).orEmpty()
                } else ""
                val title = rawTitle.ifBlank {
                    displayName.substringBeforeLast('.').ifBlank { "Untitled Track" }
                }
                val rawArtist = if (artistCol >= 0 && !cursor.isNull(artistCol)) {
                    cursor.getString(artistCol).orEmpty()
                } else ""
                val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist
                val rawAlbum = if (albumCol >= 0 && !cursor.isNull(albumCol)) {
                    cursor.getString(albumCol).orEmpty()
                } else ""
                val album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") "Single / Unknown Album" else rawAlbum

                val rawPath = if (pathCol >= 0 && !cursor.isNull(pathCol)) cursor.getString(pathCol).orEmpty() else ""
                val folderName = extractFolderName(rawPath)
                val relativePath = extractRelativeFolderPath(rawPath, folderName)

                val bitrateBps = if (bitrateCol >= 0 && !cursor.isNull(bitrateCol)) {
                    cursor.getInt(bitrateCol)
                } else {
                    0
                }
                val bitrateKbps = if (bitrateBps > 0) bitrateBps / 1000 else null

                val rawTrackNum = if (trackCol >= 0 && !cursor.isNull(trackCol)) cursor.getInt(trackCol) else 0
                val rawDiscNum = if (discCol >= 0 && !cursor.isNull(discCol)) cursor.getInt(discCol) else 0
                val (parsedTrack, parsedDisc) = AudioTagInspector.parseTrackAndDiscNumber(rawTrackNum, rawDiscNum)
                val year = if (yearCol >= 0 && !cursor.isNull(yearCol)) {
                    cursor.getInt(yearCol).takeIf { it > 1900 } ?: 0
                } else 0
                val rawGenre = if (genreCol >= 0 && !cursor.isNull(genreCol)) {
                    cursor.getString(genreCol).orEmpty().trim()
                } else ""
                val cleanGenre = if (rawGenre.equals("<unknown>", ignoreCase = true)) "" else rawGenre

                val mimeType = if (mimeCol >= 0 && !cursor.isNull(mimeCol)) {
                    cursor.getString(mimeCol) ?: "audio/mpeg"
                } else "audio/mpeg"
                val sizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                val dateAddedSec = if (dateCol >= 0 && !cursor.isNull(dateCol)) cursor.getLong(dateCol) else 0L

                result.add(
                    AudioTrack(
                        id = "ms_$id",
                        contentUri = contentUri.toString(),
                        title = title,
                        artist = artist,
                        album = album,
                        albumId = albumId,
                        durationMs = durationMs,
                        albumArtUri = albumArtUri,
                        folderName = folderName,
                        mimeType = mimeType,
                        bitrateKbps = bitrateKbps,
                        sizeBytes = sizeBytes,
                        dateAddedSec = dateAddedSec,
                        isImported = false,
                        genre = cleanGenre,
                        trackNumber = parsedTrack,
                        discNumber = parsedDisc,
                        year = year,
                        relativeFolderPath = relativePath
                    )
                )
            }
        }
        return result
    }

    private fun extractFolderName(rawPath: String): String {
        val cleaned = rawPath.trim('/')
        if (cleaned.isBlank()) return "Music"
        val segments = cleaned.split('/').filter { it.isNotBlank() }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            segments.lastOrNull() ?: "Music"
        } else {
            if (segments.size >= 2) segments[segments.size - 2] else "Music"
        }
    }

    private fun extractRelativeFolderPath(rawPath: String, fallbackFolder: String): String {
        val cleaned = rawPath.trim().replace('\\', '/').trim('/')
        if (cleaned.isBlank()) return fallbackFolder
        val segments = cleaned.split('/').filter { it.isNotBlank() }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            segments.joinToString("/").ifBlank { fallbackFolder }
        } else {
            val dirSegments = if (segments.size >= 2) segments.dropLast(1) else listOf(fallbackFolder)
            val musicIdx = dirSegments.indexOfFirst { it.equals("Music", ignoreCase = true) || it.equals("Download", ignoreCase = true) || it.equals("Podcasts", ignoreCase = true) }
            val trimmed = if (musicIdx >= 0) dirSegments.drop(musicIdx) else dirSegments.takeLast(3)
            trimmed.joinToString("/").ifBlank { fallbackFolder }
        }
    }

    private fun isSupportedAudioDocument(mimeType: String?, displayName: String?): Boolean {
        if (!mimeType.isNullOrBlank() && mimeType.startsWith("audio/", ignoreCase = true)) {
            return true
        }
        val ext = displayName?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return ext in SUPPORTED_AUDIO_EXTENSIONS
    }

    suspend fun collectAudioUrisFromTree(
        treeUri: Uri,
        maxDepth: Int = 4,
        maxFiles: Int = 400
    ): Pair<String?, List<Pair<Uri, String>>> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext null to emptyList()
        val rootDocUri = runCatching {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        }.getOrNull()
        val rootDisplayName = rootDocUri?.let { docUri ->
            runCatching {
                resolver.query(
                    docUri,
                    arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME, OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                            .takeIf { it >= 0 }
                            ?: cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
            }.getOrNull()
        }?.takeIf { it.isNotBlank() }
            ?: treeUri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')
                ?.takeIf { it.isNotBlank() }

        val folderLabelRoot = rootDisplayName ?: "Imported Folder"
        val collected = mutableListOf<Pair<Uri, String>>()
        val queue = ArrayDeque<Triple<String, String, Int>>()
        queue.add(Triple(rootDocId, folderLabelRoot, 0))
        val visitedDirs = mutableSetOf<String>()

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )

        while (queue.isNotEmpty() && collected.size < maxFiles) {
            coroutineContext.ensureActive()
            val (parentDocId, currentFolderPath, depth) = queue.removeFirst()
            if (!visitedDirs.add(parentDocId)) continue
            val childrenUri = runCatching {
                DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            }.getOrNull() ?: continue

            runCatching {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    while (cursor.moveToNext() && collected.size < maxFiles) {
                        val childId = if (idIdx >= 0) cursor.getString(idIdx) else null
                        if (childId.isNullOrBlank()) continue
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (depth < maxDepth) {
                                val nextPath = if (!name.isNullOrBlank()) {
                                    "$currentFolderPath/$name"
                                } else {
                                    currentFolderPath
                                }
                                queue.add(Triple(childId, nextPath, depth + 1))
                            }
                        } else if (isSupportedAudioDocument(mime, name)) {
                            val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                            collected.add(fileUri to currentFolderPath)
                        }
                    }
                }
            }.onFailure { err ->
                AppErrorLogger.logNonFatal(
                    component = "LibraryRepository",
                    message = err.localizedMessage ?: "Failed while scanning SAF folder tree.",
                    throwable = err,
                    severity = ErrorSeverity.WARNING
                )
            }
        }
        rootDisplayName to collected
    }

    suspend fun importAudioUris(
        uris: List<Uri>,
        folderOverridesByUri: Map<String, String> = emptyMap()
    ): ImportAudioResult = withContext(Dispatchers.IO) {
        val imported = mutableListOf<AudioTrack>()
        var failedCount = 0
        var lastError: String? = null

        for (uri in uris) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val folderOverride = folderOverridesByUri[uri.toString()]
            val result = extractImportedEntity(uri, folderOverride)
            result.onSuccess { entity ->
                dao.insertImportedTrack(entity)
                imported.add(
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
                )
            }.onFailure { err ->
                failedCount++
                lastError = err.localizedMessage ?: "Unsupported or unreadable audio file."
                AppErrorLogger.logNonFatal(
                    component = "LibraryRepository",
                    message = lastError ?: "Audio import failed.",
                    throwable = err,
                    severity = ErrorSeverity.WARNING,
                    contextSummary = "Import batch item failed ($failedCount failed)"
                )
            }
        }
        ImportAudioResult(
            importedTracks = imported,
            failedCount = failedCount,
            errorMessage = lastError
        )
    }

    private fun extractImportedEntity(
        uri: Uri,
        folderOverride: String? = null
    ): Result<ImportedTrackEntity> = runCatching {
        var displayName: String? = null
        var sizeBytes = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx)
                if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
            }
        }

        val uriString = uri.toString()
        val trackId = "imp_${uriString.hashCode().toUInt()}"
        val retriever = MediaMetadataRetriever()
        var title = ""
        var artist = "Unknown Artist"
        var album = "Imported Audio"
        var durationMs = 0L
        var bitrateKbps: Int? = null
        var embeddedArtUri: String? = null
        val mimeType = context.contentResolver.getType(uri) ?: "audio/mpeg"

        try {
            retriever.setDataSource(context, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty()
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() } ?: "Imported Audio"
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull()
            bitrateKbps = if (bitrateBps != null && bitrateBps > 0) bitrateBps / 1000 else null
            embeddedArtUri = saveEmbeddedArtBytes(trackId, retriever.embeddedPicture)
        } finally {
            runCatching { retriever.release() }
        }

        val finalTitle = title.ifBlank {
            displayName?.substringBeforeLast('.')?.ifBlank { "Imported Track" } ?: "Imported Track"
        }
        val finalFolder = folderOverride?.trim()?.takeIf { it.isNotEmpty() } ?: "Imported Files"
        ImportedTrackEntity(
            id = trackId,
            contentUri = uriString,
            title = finalTitle,
            artist = artist,
            album = album,
            durationMs = durationMs,
            mimeType = mimeType,
            bitrateKbps = bitrateKbps,
            sizeBytes = sizeBytes,
            folderName = finalFolder,
            albumArtUri = embeddedArtUri
        )
    }

    private fun saveEmbeddedArtBytes(trackId: String, bytes: ByteArray?): String? {
        if (bytes == null || bytes.isEmpty()) return null
        return runCatching {
            val dir = artCacheDir().apply { mkdirs() }
            val safeName = trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val file = File(dir, "$safeName.jpg")
            file.writeBytes(bytes)
            file.setLastModified(System.currentTimeMillis())
            ArtDiskCacheManager.enforceMaxCacheBytes(dir)
            refreshArtCacheSize()
            Uri.fromFile(file).toString()
        }.getOrNull()
    }

    private fun safeParseUri(raw: String?): Uri? {
        if (raw.isNullOrBlank()) return null
        return runCatching { Uri.parse(raw) }.getOrNull()
    }

    suspend fun resolveEmbeddedArtworkIfMissing(track: AudioTrack): String? = withContext(Dispatchers.IO) {
        val dir = artCacheDir()
        val safeName = track.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val cachedFile = File(dir, "$safeName.jpg")
        if (cachedFile.exists() && cachedFile.length() > 0L) {
            cachedFile.setLastModified(System.currentTimeMillis())
            return@withContext Uri.fromFile(cachedFile).toString()
        }
        val uri = safeParseUri(track.contentUri) ?: return@withContext null
        val retriever = MediaMetadataRetriever()
        return@withContext try {
            retriever.setDataSource(context, uri)
            saveEmbeddedArtBytes(track.id, retriever.embeddedPicture)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun clearArtworkCache(): Long = withContext(Dispatchers.IO) {
        val removed = ArtDiskCacheManager.clearDirectory(artCacheDir())
        ArtworkColorExtractor.clearMemoryCache()
        refreshArtCacheSize()
        removed
    }

    suspend fun getOrExtractWaveform(track: AudioTrack): WaveformData = withContext(Dispatchers.IO) {
        val signature = "${track.sizeBytes}_${track.durationMs}"
        val cached = dao.getWaveformPeak(track.id)
        val parsedUri = safeParseUri(track.contentUri)
        if (cached != null && cached.fileSignature == signature) {
            val decoded = WaveformExtractor.decodePeaksCsv(cached.peaksCsv)
            if (decoded.isNotEmpty()) {
                val albumGain = parsedUri?.let { uri ->
                    runCatching {
                        AudioTagInspector.extractReplayGainAndFormat(context, uri).albumReplayGainDb
                    }.getOrNull()
                }
                val safeReplay = cached.replayGainDb?.takeIf { it.isFinite() }
                val safeSuggested = WaveformExtractor.resolveEffectiveGainDb(
                    safeReplay,
                    cached.suggestedGainDb
                )
                return@withContext WaveformData(
                    trackId = track.id,
                    amplitudes = decoded,
                    isRealPcm = true,
                    suggestedGainDb = safeSuggested,
                    replayGainDb = safeReplay,
                    sampleRateHz = cached.sampleRateHz.takeIf { it > 0 },
                    channelCount = cached.channelCount.takeIf { it > 0 },
                    albumReplayGainDb = albumGain?.takeIf { it.isFinite() }
                )
            }
        }

        val extracted = parsedUri?.let { uri ->
            WaveformExtractor.extractFromAudioUri(
                context = context,
                uri = uri,
                durationMs = track.durationMs
            )
        }
        if (extracted != null && extracted.amplitudes.isNotEmpty()) {
            val safeGain = extracted.suggestedGainDb.takeIf { it.isFinite() } ?: 0f
            val safeReplay = extracted.replayGainDb?.takeIf { it.isFinite() }
            dao.upsertWaveformPeak(
                WaveformPeakEntity(
                    trackId = track.id,
                    fileSignature = signature,
                    peaksCsv = WaveformExtractor.encodePeaksCsv(extracted.amplitudes),
                    suggestedGainDb = safeGain,
                    replayGainDb = safeReplay,
                    sampleRateHz = extracted.sampleRateHz ?: 0,
                    channelCount = extracted.channelCount ?: 0
                )
            )
            WaveformData(
                trackId = track.id,
                amplitudes = extracted.amplitudes,
                isRealPcm = true,
                suggestedGainDb = safeGain,
                replayGainDb = safeReplay,
                sampleRateHz = extracted.sampleRateHz,
                channelCount = extracted.channelCount,
                albumReplayGainDb = extracted.albumReplayGainDb?.takeIf { it.isFinite() }
            )
        } else {
            val techInfo = parsedUri?.let { uri ->
                AudioTagInspector.extractReplayGainAndFormat(
                    context = context,
                    uri = uri
                )
            }
            val safeReplay = techInfo?.replayGainDb?.takeIf { it.isFinite() }
            WaveformData(
                trackId = track.id,
                amplitudes = WaveformExtractor.fallbackAmplitudes(track.id),
                isRealPcm = false,
                suggestedGainDb = safeReplay ?: 0f,
                replayGainDb = safeReplay,
                sampleRateHz = techInfo?.sampleRateHz,
                channelCount = techInfo?.channelCount,
                albumReplayGainDb = techInfo?.albumReplayGainDb?.takeIf { it.isFinite() }
            )
        }
    }

    suspend fun getCachedGainsForAlbumTracks(trackIds: List<String>): List<Float> = withContext(Dispatchers.IO) {
        if (trackIds.isEmpty()) return@withContext emptyList()
        trackIds.mapNotNull { id ->
            dao.getWaveformPeak(id)?.let { peak ->
                WaveformExtractor.resolveEffectiveGainDb(peak.replayGainDb, peak.suggestedGainDb)
            }
        }
    }

    suspend fun getTrackNormalizationGainDb(trackId: String): Float = withContext(Dispatchers.IO) {
        val peak = dao.getWaveformPeak(trackId) ?: return@withContext 0f
        WaveformExtractor.resolveEffectiveGainDb(peak.replayGainDb, peak.suggestedGainDb)
    }

    internal fun isBackgroundIndexingConstrained(): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        if (powerManager.isPowerSaveMode) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (powerManager.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE) {
                return true
            }
        }
        return false
    }

    suspend fun runIdleWaveformPreIndex(
        tracks: List<AudioTrack>,
        shouldPause: () -> Boolean,
        onStatusChanged: (isRunning: Boolean) -> Unit
    ) = withContext(Dispatchers.IO) {
        if (tracks.isEmpty()) return@withContext
        val cachedIds = dao.getCachedWaveformTrackIds().toSet()
        val pending = tracks.filter { !cachedIds.contains(it.id) }.take(90)
        if (pending.isEmpty()) return@withContext

        onStatusChanged(true)
        try {
            delay(1200L)
            for (track in pending) {
                coroutineContext.ensureActive()
                while (shouldPause() || isBackgroundIndexingConstrained()) {
                    coroutineContext.ensureActive()
                    delay(if (isBackgroundIndexingConstrained()) 2000L else 500L)
                }
                getOrExtractWaveform(track)
                delay(450L)
            }
        } finally {
            onStatusChanged(false)
        }
    }

    suspend fun toggleFavorite(trackId: String, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            dao.deleteFavorite(trackId)
        } else {
            dao.insertFavorite(FavoriteTrackEntity(trackId = trackId))
        }
    }

    suspend fun recordPlayback(trackId: String) {
        val existing = dao.getPlayHistoryForTrack(trackId)
        val updated = PlayHistoryEntity(
            trackId = trackId,
            playCount = (existing?.playCount ?: 0) + 1,
            lastPlayedAt = System.currentTimeMillis()
        )
        dao.upsertPlayHistory(updated)
    }

    suspend fun createPlaylist(name: String): Long {
        return dao.insertPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        dao.renamePlaylist(playlistId, newName.trim())
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: String) {
        val nextPos = dao.getMaxPlaylistPosition(playlistId) + 1
        dao.insertPlaylistTrack(
            PlaylistTrackCrossRef(
                playlistId = playlistId,
                trackId = trackId,
                position = nextPos
            )
        )
    }

    suspend fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) {
        var pos = dao.getMaxPlaylistPosition(playlistId) + 1
        for (trackId in trackIds) {
            dao.insertPlaylistTrack(
                PlaylistTrackCrossRef(
                    playlistId = playlistId,
                    trackId = trackId,
                    position = pos++
                )
            )
        }
    }

    suspend fun getPlaylistTracksSnapshot(playlistId: Long): List<PlaylistTrackCrossRef> {
        return dao.getPlaylistTracksSnapshot(playlistId)
    }

    suspend fun restorePlaylistTracksSnapshot(
        playlistId: Long,
        snapshot: List<PlaylistTrackCrossRef>
    ) {
        snapshot.forEach { ref ->
            dao.insertPlaylistTrack(
                PlaylistTrackCrossRef(
                    playlistId = playlistId,
                    trackId = ref.trackId,
                    position = ref.position,
                    addedAt = ref.addedAt
                )
            )
            dao.updatePlaylistTrackPosition(playlistId, ref.trackId, ref.position)
        }
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        dao.removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun reorderPlaylistTracks(playlistId: Long, orderedTrackIds: List<String>) {
        orderedTrackIds.forEachIndexed { index, trackId ->
            dao.updatePlaylistTrackPosition(playlistId, trackId, index)
        }
    }

    suspend fun exportPlaylistToM3u(
        targetUri: Uri,
        playlistName: String,
        tracks: List<AudioTrack>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val content = M3uPlaylistCodec.encode(playlistName, tracks)
            context.contentResolver.openOutputStream(targetUri)?.bufferedWriter()?.use { writer ->
                writer.write(content)
            } ?: error("Unable to open destination file for export.")
            tracks.size
        }
    }

    suspend fun importPlaylistFromM3u(
        sourceUri: Uri,
        fallbackName: String
    ): Result<M3uImportOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
                ?.takeIf { it.isNotBlank() }
                ?: error("Selected M3U playlist is empty or unreadable.")
            val document = M3uPlaylistCodec.parse(raw)
            val currentLibrary = allTracks.first()
            val match = M3uPlaylistCodec.matchDocument(document, currentLibrary)
            if (match.matchedTrackIds.isEmpty()) {
                return@runCatching M3uImportOutcome(
                    playlistId = null,
                    playlistName = document.playlistName ?: fallbackName,
                    matchedCount = 0,
                    skippedCount = match.skippedCount
                )
            }

            val baseName = (document.playlistName ?: fallbackName).trim().ifBlank { "Imported M3U" }
            val existingNames = playlists.first().map { it.name.trim().lowercase() }.toSet()
            var candidateName = baseName
            var suffix = 2
            while (existingNames.contains(candidateName.lowercase())) {
                candidateName = "$baseName ($suffix)"
                suffix++
            }
            val newId = createPlaylist(candidateName)
            addTracksToPlaylist(newId, match.matchedTrackIds)
            M3uImportOutcome(
                playlistId = newId,
                playlistName = candidateName,
                matchedCount = match.matchedTrackIds.size,
                skippedCount = match.skippedCount
            )
        }
    }

    suspend fun saveTrackMetadataOverride(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        genre: String = "",
        year: Int = 0
    ) {
        val existing = dao.observeMetadataOverrides().first().find { it.trackId == trackId }
        dao.upsertMetadataOverride(
            TrackMetadataOverrideEntity(
                trackId = trackId,
                title = title.trim(),
                artist = artist.trim(),
                album = album.trim(),
                genre = genre.trim(),
                year = year,
                customArtUri = existing?.customArtUri
            )
        )
    }

    suspend fun saveBatchMetadataOverrides(
        tracks: List<AudioTrack>,
        artist: String?,
        album: String?,
        genre: String?,
        year: Int?
    ) {
        val existingMap = dao.observeMetadataOverrides().first().associateBy { it.trackId }
        tracks.forEach { track ->
            val existing = existingMap[track.id]
            dao.upsertMetadataOverride(
                TrackMetadataOverrideEntity(
                    trackId = track.id,
                    title = existing?.title?.takeIf { it.isNotBlank() } ?: track.title,
                    artist = artist?.trim()?.takeIf { it.isNotBlank() } ?: existing?.artist ?: track.artist,
                    album = album?.trim()?.takeIf { it.isNotBlank() } ?: existing?.album ?: track.album,
                    genre = genre?.trim()?.takeIf { it.isNotBlank() } ?: existing?.genre ?: track.genre,
                    year = year?.takeIf { it > 1900 } ?: existing?.year ?: track.year,
                    customArtUri = existing?.customArtUri
                )
            )
        }
    }

    suspend fun saveCustomArtworkFromPicker(
        tracks: List<AudioTrack>,
        sourceUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val customDir = File(context.filesDir, "custom_artwork").apply { mkdirs() }
            val maxDim = 960
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            } ?: error("Unable to open selected image.")
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                error("Selected file is not a supported image.")
            }
            var sampleSize = 1
            val largestSide = maxOf(bounds.outWidth, bounds.outHeight)
            while (largestSide / sampleSize > maxDim * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: error("Selected file is not a supported image.")
            val scaled = if (decoded.width > maxDim || decoded.height > maxDim) {
                val ratio = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height)
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).toInt().coerceAtLeast(1),
                    (decoded.height * ratio).toInt().coerceAtLeast(1),
                    true
                ).also { if (it !== decoded) decoded.recycle() }
            } else {
                decoded
            }
            val fileName = "custom_${System.currentTimeMillis()}_${sourceUri.toString().hashCode().toUInt()}.jpg"
            val outFile = File(customDir, fileName)
            outFile.outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            scaled.recycle()
            val storedUri = Uri.fromFile(outFile).toString()

            val existingMap = dao.observeMetadataOverrides().first().associateBy { it.trackId }
            tracks.forEach { track ->
                val existing = existingMap[track.id]
                dao.upsertMetadataOverride(
                    TrackMetadataOverrideEntity(
                        trackId = track.id,
                        title = existing?.title ?: track.title,
                        artist = existing?.artist ?: track.artist,
                        album = existing?.album ?: track.album,
                        genre = existing?.genre ?: track.genre,
                        year = existing?.year ?: track.year,
                        customArtUri = storedUri
                    )
                )
            }
            cleanupOrphanedCustomArtworkFiles()
            storedUri
        }
    }

    suspend fun clearCustomArtwork(trackId: String) {
        val existing = dao.observeMetadataOverrides().first().find { it.trackId == trackId } ?: return
        if (existing.title.isBlank() && existing.artist.isBlank() && existing.album.isBlank() && existing.genre.isBlank() && existing.year <= 0) {
            dao.deleteMetadataOverride(trackId)
        } else {
            dao.upsertMetadataOverride(existing.copy(customArtUri = null))
        }
        cleanupOrphanedCustomArtworkFiles()
    }

    suspend fun clearTrackMetadataOverride(trackId: String) {
        dao.deleteMetadataOverride(trackId)
        cleanupOrphanedCustomArtworkFiles()
    }

    private suspend fun cleanupOrphanedCustomArtworkFiles() {
        val customDir = File(context.filesDir, "custom_artwork")
        if (!customDir.exists()) return
        val activePaths = dao.observeMetadataOverrides().first()
            .mapNotNull { it.customArtUri }
            .mapNotNull { uriStr ->
                when {
                    uriStr.startsWith("/") -> File(uriStr).absolutePath
                    else -> runCatching { Uri.parse(uriStr).path?.let { File(it).absolutePath } }.getOrNull()
                }
            }
            .toSet()
        customDir.listFiles()?.forEach { file ->
            if (file.isFile && !activePaths.contains(file.absolutePath)) {
                runCatching { file.delete() }
            }
        }
    }

    private fun sanitizeRestoredArtUri(uriString: String?): String? {
        if (uriString.isNullOrBlank()) return null
        if (uriString.startsWith("/")) {
            return uriString.takeIf { File(it).exists() }
        }
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        return if (uri.scheme == "file") {
            val path = uri.path
            if (path != null && File(path).exists()) uriString else null
        } else {
            uriString
        }
    }

    private suspend fun <T> runInTransaction(block: suspend () -> T): T {
        return if (database != null) {
            database.withTransaction { block() }
        } else {
            block()
        }
    }

    fun observeBookmarksForTrack(trackId: String): Flow<List<TrackBookmark>> {
        return dao.observeBookmarksForTrack(trackId).map { list ->
            list.map {
                TrackBookmark(
                    id = it.id,
                    trackId = it.trackId,
                    positionMs = it.positionMs,
                    label = it.label,
                    createdAt = it.createdAt
                )
            }
        }
    }

    suspend fun addTrackBookmark(trackId: String, positionMs: Long, label: String): Long {
        val safeLabel = label.trim().ifBlank { "Bookmark" }
        return dao.insertBookmark(
            TrackBookmarkEntity(
                trackId = trackId,
                positionMs = positionMs.coerceAtLeast(0L),
                label = safeLabel
            )
        )
    }

    suspend fun deleteTrackBookmark(bookmarkId: Long) {
        dao.deleteBookmark(bookmarkId)
    }

    suspend fun exportLibraryBackupJson(targetUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val favs = dao.observeFavorites().first()
            val playlistEntities = dao.observePlaylists().first()
            val refs = dao.observeAllPlaylistTracks().first().groupBy { it.playlistId }
            val playlistPairs = playlistEntities.map { pl ->
                pl.name to refs[pl.id].orEmpty().sortedBy { it.position }.map { it.trackId }
            }
            val history = dao.observePlayHistory().first()
            val bookmarks = dao.getAllBookmarksSnapshot()
            val overrides = dao.observeMetadataOverrides().first()
            val lyrics = dao.getAllLyricsSnapshot()
            val eqPresets = dao.observeCustomEqPresets().first()
            val annotations = dao.getAllTrackAnnotationsSnapshot()
            val smartPlaylists = dao.getAllCustomSmartPlaylistsSnapshot()
            val dailyStats = dao.getAllDailyListeningStatsSnapshot()
            val deviceProfiles = dao.getAllDeviceEqProfilesSnapshot()

            val snapshot = LibraryBackupCodec.buildSnapshot(
                favorites = favs,
                playlists = playlistPairs,
                playHistory = history,
                bookmarks = bookmarks,
                overrides = overrides,
                lyrics = lyrics,
                eqPresets = eqPresets,
                annotations = annotations,
                smartPlaylists = smartPlaylists,
                dailyStats = dailyStats,
                deviceProfiles = deviceProfiles
            )
            val encoded = LibraryBackupCodec.encode(snapshot)
            context.contentResolver.openOutputStream(targetUri)?.bufferedWriter()?.use { writer ->
                writer.write(encoded)
            } ?: error("Unable to open backup destination.")
            playlistPairs.size + favs.size + bookmarks.size + overrides.size + annotations.size + smartPlaylists.size
        }
    }

    suspend fun importLibraryBackupJson(sourceUri: Uri): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
                ?.takeIf { it.isNotBlank() }
                ?: error("Backup file is empty or unreadable.")
            val backup = LibraryBackupCodec.decode(raw).getOrThrow()

            runInTransaction {
                backup.favoriteTrackIds.forEach { trackId ->
                    dao.insertFavorite(FavoriteTrackEntity(trackId = trackId))
                }
                val existingPlaylistNames = dao.observePlaylists().first().map { it.name.trim().lowercase() }.toMutableSet()
                var importedPlaylists = 0
                backup.playlists.forEach { entry ->
                    val base = entry.name.trim().ifBlank { "Restored Playlist" }
                    var finalName = base
                    var suffix = 2
                    while (existingPlaylistNames.contains(finalName.lowercase())) {
                        finalName = "$base ($suffix)"
                        suffix++
                    }
                    existingPlaylistNames.add(finalName.lowercase())
                    val pid = dao.insertPlaylist(PlaylistEntity(name = finalName))
                    addTracksToPlaylist(pid, entry.trackIds)
                    importedPlaylists++
                }
                backup.playHistory.forEach { h ->
                    val current = dao.getPlayHistoryForTrack(h.trackId)
                    dao.upsertPlayHistory(
                        PlayHistoryEntity(
                            trackId = h.trackId,
                            playCount = maxOf(current?.playCount ?: 0, h.playCount),
                            lastPlayedAt = maxOf(current?.lastPlayedAt ?: 0L, h.lastPlayedAt)
                        )
                    )
                }
                val existingBookmarks = dao.getAllBookmarksSnapshot()
                    .map { Triple(it.trackId, it.positionMs, it.label.trim()) }
                    .toMutableSet()
                var importedBookmarks = 0
                backup.bookmarks.forEach { bm ->
                    val safeLabel = bm.label.trim().ifBlank { "Bookmark" }
                    val safePos = bm.positionMs.coerceAtLeast(0L)
                    val dedupeKey = Triple(bm.trackId, safePos, safeLabel)
                    if (existingBookmarks.add(dedupeKey)) {
                        dao.insertBookmark(
                            TrackBookmarkEntity(
                                trackId = bm.trackId,
                                positionMs = safePos,
                                label = safeLabel,
                                createdAt = bm.createdAt
                            )
                        )
                        importedBookmarks++
                    }
                }
                backup.metadataOverrides.forEach { ov ->
                    dao.upsertMetadataOverride(
                        TrackMetadataOverrideEntity(
                            trackId = ov.trackId,
                            title = ov.title,
                            artist = ov.artist,
                            album = ov.album,
                            genre = ov.genre,
                            year = ov.year,
                            customArtUri = sanitizeRestoredArtUri(ov.customArtUri)
                        )
                    )
                }
                backup.lyrics.forEach { lyr ->
                    dao.upsertLyrics(
                        TrackLyricsEntity(
                            trackId = lyr.trackId,
                            rawLyrics = lyr.rawLyrics,
                            sourceLabel = lyr.sourceLabel,
                            offsetMs = lyr.offsetMs
                        )
                    )
                }
                backup.customEqPresets.forEach { eq ->
                    dao.upsertCustomEqPreset(
                        CustomEqPresetEntity(
                            name = eq.name,
                            bandLevelsCsv = eq.bandLevelsCsv,
                            bassBoostStrength = eq.bassBoostStrength,
                            virtualizerStrength = eq.virtualizerStrength
                        )
                    )
                }
                backup.trackAnnotations.forEach { ann ->
                    dao.upsertTrackAnnotation(
                        TrackAnnotationEntity(
                            trackId = ann.trackId,
                            rating = ann.rating.coerceIn(0, 5),
                            moodTagsCsv = ann.moodTagsCsv,
                            resumePositionMs = ann.resumePositionMs.coerceAtLeast(0L)
                        )
                    )
                }
                val existingSmartNames = dao.getAllCustomSmartPlaylistsSnapshot()
                    .map { it.name.trim().lowercase() }
                    .toMutableSet()
                var importedSmartPlaylists = 0
                backup.customSmartPlaylists.forEach { sp ->
                    val base = sp.name.trim().ifBlank { "Smart Mix" }
                    var finalName = base
                    var suffix = 2
                    while (existingSmartNames.contains(finalName.lowercase())) {
                        finalName = "$base ($suffix)"
                        suffix++
                    }
                    existingSmartNames.add(finalName.lowercase())
                    dao.upsertCustomSmartPlaylist(
                        CustomSmartPlaylistEntity(
                            name = finalName,
                            rulesJson = sp.rulesJson,
                            createdAt = if (sp.createdAt > 0L) sp.createdAt else System.currentTimeMillis()
                        )
                    )
                    importedSmartPlaylists++
                }
                backup.dailyListeningStats.forEach { stat ->
                    val current = dao.getDailyListeningStat(stat.epochDay)
                    dao.upsertDailyListeningStat(
                        DailyListeningStatEntity(
                            epochDay = stat.epochDay,
                            playCount = maxOf(current?.playCount ?: 0, stat.playCount),
                            listeningMs = maxOf(current?.listeningMs ?: 0L, stat.listeningMs)
                        )
                    )
                }
                backup.deviceEqProfiles.forEach { prof ->
                    dao.upsertDeviceEqProfile(
                        DeviceEqProfileEntity(
                            routeType = prof.routeType,
                            dspBandLevelsCsv = prof.dspBandLevelsCsv,
                            preampDb = prof.preampDb,
                            stereoWidth = prof.stereoWidth,
                            bassBoostStrength = prof.bassBoostStrength,
                            virtualizerStrength = prof.virtualizerStrength,
                            monoDownmix = prof.monoDownmix
                        )
                    )
                }

                BackupRestoreSummary(
                    favoriteCount = backup.favoriteTrackIds.size,
                    playlistCount = importedPlaylists,
                    bookmarkCount = importedBookmarks,
                    overrideCount = backup.metadataOverrides.size,
                    lyricsCount = backup.lyrics.size,
                    annotationCount = backup.trackAnnotations.size,
                    smartPlaylistCount = importedSmartPlaylists
                )
            }
        }
    }

    suspend fun saveCustomEqPreset(
        name: String,
        bandLevelsMb: List<Int>,
        bassBoostStrength: Int,
        virtualizerStrength: Int
    ) {
        dao.upsertCustomEqPreset(
            CustomEqPresetEntity(
                name = name.trim(),
                bandLevelsCsv = Json.encodeToString(bandLevelsMb),
                bassBoostStrength = bassBoostStrength.coerceIn(0, 1000),
                virtualizerStrength = virtualizerStrength.coerceIn(0, 1000)
            )
        )
    }

    suspend fun deleteCustomEqPreset(name: String) {
        dao.deleteCustomEqPreset(name)
    }

    fun observeTrackLyrics(trackId: String): Flow<TrackLyrics?> {
        return dao.observeLyricsForTrack(trackId).map { entity ->
            entity?.let {
                LyricsParser.parse(
                    rawText = it.rawLyrics,
                    trackId = it.trackId,
                    sourceLabel = it.sourceLabel
                ).copy(offsetMs = it.offsetMs)
            }
        }
    }

    suspend fun saveLyricsOffset(track: AudioTrack, currentLyrics: TrackLyrics?, offsetMs: Int) {
        val clamped = offsetMs.coerceIn(-30_000, 30_000)
        val existing = dao.observeLyricsForTrack(track.id).first()
        if (existing != null) {
            dao.updateLyricsOffset(track.id, clamped)
        } else if (currentLyrics != null) {
            val raw = safeParseUri(track.contentUri)?.let { uri ->
                LyricsParser.extractEmbeddedId3Lyrics(context, uri)
            }
                ?: currentLyrics.lines.joinToString("\n") { line ->
                    val ts = line.timestampMs
                    if (ts != null) {
                        val m = ts / 60_000L
                        val s = (ts % 60_000L) / 1000L
                        val cs = (ts % 1000L) / 10L
                        String.format(java.util.Locale.US, "[%02d:%02d.%02d]%s", m, s, cs, line.text)
                    } else {
                        line.text
                    }
                }
            dao.upsertLyrics(
                TrackLyricsEntity(
                    trackId = track.id,
                    rawLyrics = raw,
                    sourceLabel = currentLyrics.sourceLabel,
                    offsetMs = clamped
                )
            )
        }
    }

    suspend fun importLyricsFile(trackId: String, uri: Uri): Result<TrackLyrics> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?.takeIf { it.isNotBlank() }
                ?: error("Selected lyrics file is empty or unreadable.")
            val parsed = LyricsParser.parse(raw, trackId, "Imported .lrc")
            dao.upsertLyrics(
                TrackLyricsEntity(
                    trackId = trackId,
                    rawLyrics = raw,
                    sourceLabel = if (parsed.isSynced) "Synced .lrc" else "Text File",
                    offsetMs = 0
                )
            )
            parsed
        }
    }

    suspend fun loadEmbeddedLyricsIfAvailable(track: AudioTrack): TrackLyrics? = withContext(Dispatchers.IO) {
        val uri = safeParseUri(track.contentUri) ?: return@withContext null
        val raw = LyricsParser.extractEmbeddedId3Lyrics(context, uri)
            ?: return@withContext null
        LyricsParser.parse(raw, track.id, "Embedded ID3")
    }

    suspend fun clearTrackLyrics(trackId: String) {
        dao.deleteLyrics(trackId)
    }

    suspend fun saveEditedLyrics(trackId: String, rawLrcText: String, isSynced: Boolean) {
        dao.upsertLyrics(
            TrackLyricsEntity(
                trackId = trackId,
                rawLyrics = rawLrcText,
                sourceLabel = if (isSynced) "Synced .lrc" else "Studio Text",
                offsetMs = 0
            )
        )
    }

    suspend fun exportLyricsToUri(rawLrcText: String, targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(targetUri)?.bufferedWriter()?.use { writer ->
                writer.write(rawLrcText)
            } ?: error("Unable to open lyrics export destination.")
        }
    }

    suspend fun setTrackRating(trackId: String, rating: Int) {
        val current = dao.getTrackAnnotation(trackId)
        dao.upsertTrackAnnotation(
            TrackAnnotationEntity(
                trackId = trackId,
                rating = rating.coerceIn(0, 5),
                moodTagsCsv = current?.moodTagsCsv.orEmpty(),
                resumePositionMs = current?.resumePositionMs ?: 0L
            )
        )
    }

    suspend fun setTrackMoodTags(trackId: String, moodTags: List<String>) {
        val current = dao.getTrackAnnotation(trackId)
        val csv = moodTags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(",")
        dao.upsertTrackAnnotation(
            TrackAnnotationEntity(
                trackId = trackId,
                rating = current?.rating ?: 0,
                moodTagsCsv = csv,
                resumePositionMs = current?.resumePositionMs ?: 0L
            )
        )
    }

    suspend fun saveTrackResumePosition(trackId: String, positionMs: Long) {
        val current = dao.getTrackAnnotation(trackId)
        dao.upsertTrackAnnotation(
            TrackAnnotationEntity(
                trackId = trackId,
                rating = current?.rating ?: 0,
                moodTagsCsv = current?.moodTagsCsv.orEmpty(),
                resumePositionMs = positionMs.coerceAtLeast(0L)
            )
        )
    }

    suspend fun recordDailyListening(durationMs: Long, incrementPlay: Boolean = true) {
        val today = ListeningAnalytics.currentEpochDay()
        val current = dao.getDailyListeningStat(today)
        dao.upsertDailyListeningStat(
            DailyListeningStatEntity(
                epochDay = today,
                playCount = (current?.playCount ?: 0) + if (incrementPlay) 1 else 0,
                listeningMs = (current?.listeningMs ?: 0L) + durationMs.coerceAtLeast(0L)
            )
        )
    }

    suspend fun saveCustomSmartPlaylist(id: Long = 0L, name: String, ruleSet: SmartPlaylistRuleSet): Long {
        val cleanName = name.trim().ifBlank { "Smart Mix" }
        val encoded = Json.encodeToString(ruleSet)
        return dao.upsertCustomSmartPlaylist(
            CustomSmartPlaylistEntity(
                id = id,
                name = cleanName,
                rulesJson = encoded
            )
        )
    }

    suspend fun deleteCustomSmartPlaylist(id: Long) {
        dao.deleteCustomSmartPlaylist(id)
    }

    suspend fun getDeviceEqProfile(route: AudioOutputRoute): DeviceEqProfile? {
        val entity = dao.getDeviceEqProfile(route.name) ?: return null
        val levels = entity.dspBandLevelsCsv.split(',').mapNotNull { it.trim().toIntOrNull() }
        return DeviceEqProfile(
            route = route,
            dspBandLevelsMb = List(10) { idx -> levels.getOrElse(idx) { 0 }.coerceIn(-1500, 1500) },
            preampDb = entity.preampDb.takeIf { it.isFinite() }?.coerceIn(-12f, 12f) ?: 0f,
            stereoWidth = entity.stereoWidth.takeIf { it.isFinite() }?.coerceIn(0f, 2f) ?: 1f,
            bassBoostStrength = entity.bassBoostStrength.coerceIn(0, 1000),
            virtualizerStrength = entity.virtualizerStrength.coerceIn(0, 1000),
            monoDownmix = entity.monoDownmix
        )
    }

    suspend fun saveDeviceEqProfile(profile: DeviceEqProfile) {
        val normalized = List(10) { idx -> profile.dspBandLevelsMb.getOrElse(idx) { 0 }.coerceIn(-1500, 1500) }
        val safePreamp = profile.preampDb.takeIf { it.isFinite() }?.coerceIn(-12f, 12f) ?: 0f
        val safeWidth = profile.stereoWidth.takeIf { it.isFinite() }?.coerceIn(0f, 2f) ?: 1f
        dao.upsertDeviceEqProfile(
            DeviceEqProfileEntity(
                routeType = profile.route.name,
                dspBandLevelsCsv = normalized.joinToString(","),
                preampDb = safePreamp,
                stereoWidth = safeWidth,
                bassBoostStrength = profile.bassBoostStrength.coerceIn(0, 1000),
                virtualizerStrength = profile.virtualizerStrength.coerceIn(0, 1000),
                monoDownmix = profile.monoDownmix
            )
        )
    }

    suspend fun saveSessionQueue(
        queueTrackIds: List<String>,
        historyTrackIds: List<String>
    ) = withContext(Dispatchers.IO) {
        runInTransaction {
            dao.clearAllSessionQueueEntries()
            val queueEntities = queueTrackIds.mapIndexed { index, id ->
                SessionQueueEntryEntity(listKind = KIND_QUEUE, position = index, trackId = id)
            }
            val historyEntities = historyTrackIds.mapIndexed { index, id ->
                SessionQueueEntryEntity(listKind = KIND_HISTORY, position = index, trackId = id)
            }
            val combined = queueEntities + historyEntities
            if (combined.isNotEmpty()) {
                dao.insertSessionQueueEntries(combined)
            }
        }
    }

    suspend fun getSessionQueueSnapshot(): Pair<List<String>, List<String>> = withContext(Dispatchers.IO) {
        val queueIds = dao.getSessionQueueEntries(KIND_QUEUE)
        val historyIds = dao.getSessionQueueEntries(KIND_HISTORY)
        queueIds to historyIds
    }

    suspend fun removeImportedTracks(trackIds: List<String>): Int = withContext(Dispatchers.IO) {
        if (trackIds.isEmpty()) return@withContext 0
        runInTransaction {
            trackIds.forEach { id ->
                dao.deleteImportedTrack(id)
                dao.removeTrackFromAllPlaylists(id)
                dao.deleteFavorite(id)
                dao.deleteMetadataOverride(id)
                dao.deleteLyrics(id)
            }
        }
        trackIds.size
    }

    fun createMediaStoreDeleteRequest(uris: List<Uri>): PendingIntent? {
        if (uris.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return runCatching {
            MediaStore.createDeleteRequest(context.contentResolver, uris)
        }.getOrNull()
    }

    private companion object {
        const val KIND_QUEUE = "QUEUE"
        const val KIND_HISTORY = "HISTORY"
        val SUPPORTED_AUDIO_EXTENSIONS = setOf(
            "mp3", "flac", "m4a", "aac", "wav", "ogg", "opus", "wma", "aiff", "alac"
        )
    }
}
