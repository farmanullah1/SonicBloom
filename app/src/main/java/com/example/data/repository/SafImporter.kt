package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.net.toUri
import com.example.data.local.ImportedTrackEntity
import com.example.data.local.SonicBloomDao
import com.example.data.model.AudioTrack
import com.example.data.model.ErrorSeverity
import com.example.diagnostics.AppErrorLogger
import com.example.ui.util.ArtDiskCacheManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import kotlin.coroutines.coroutineContext

internal data class SafTreeScanOutcome(
    val rootDisplayName: String?,
    val audioEntries: List<Pair<Uri, String>>,
    val sidecarLrcByAudioUri: Map<String, Uri>
)

internal class SafImporter(
    private val context: Context,
    private val dao: SonicBloomDao,
    private val artCacheDirProvider: () -> File,
    private val onArtCacheChanged: () -> Unit
) {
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
    ): Pair<String?, List<Pair<Uri, String>>> {
        val outcome = collectAudioAndLrcFromTree(treeUri, maxDepth, maxFiles)
        return outcome.rootDisplayName to outcome.audioEntries
    }

    suspend fun collectAudioAndLrcFromTree(
        treeUri: Uri,
        maxDepth: Int = 4,
        maxFiles: Int = 400
    ): SafTreeScanOutcome = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext SafTreeScanOutcome(null, emptyList(), emptyMap())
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
        val collected = mutableListOf<Triple<Uri, String, String>>()
        val lrcByKey = mutableMapOf<String, Uri>()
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
                        } else if (!name.isNullOrBlank() && name.endsWith(".lrc", ignoreCase = true)) {
                            val lrcUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                            lrcByKey[MediaStoreScanner.sidecarLrcKey(currentFolderPath, name)] = lrcUri
                        } else if (isSupportedAudioDocument(mime, name)) {
                            val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                            collected.add(Triple(fileUri, currentFolderPath, name.orEmpty()))
                        }
                    }
                }
            }.onFailure { err ->
                AppErrorLogger.logNonFatal(
                    component = "SafImporter",
                    message = err.localizedMessage ?: "Failed while scanning SAF folder tree.",
                    throwable = err,
                    severity = ErrorSeverity.WARNING
                )
            }
        }
        val sidecarMap = buildMap {
            collected.forEach { (uri, folder, name) ->
                if (name.isNotBlank()) {
                    lrcByKey[MediaStoreScanner.sidecarLrcKey(folder, name)]?.let { lrcUri ->
                        put(uri.toString(), lrcUri)
                    }
                }
            }
        }
        SafTreeScanOutcome(
            rootDisplayName = rootDisplayName,
            audioEntries = collected.map { it.first to it.second },
            sidecarLrcByAudioUri = sidecarMap
        )
    }

    suspend fun importAudioUris(
        uris: List<Uri>,
        folderOverridesByUri: Map<String, String> = emptyMap(),
        sidecarLrcByAudioUri: Map<String, Uri> = emptyMap()
    ): ImportAudioResult = withContext(Dispatchers.IO) {
        val imported = mutableListOf<AudioTrack>()
        var failedCount = 0
        var nonPersistableCount = 0
        var lastError: String? = null
        val existingLyricTrackIds = if (sidecarLrcByAudioUri.isNotEmpty()) {
            dao.getAllLyricsTrackIds().toMutableSet()
        } else {
            mutableSetOf()
        }

        for (uri in uris) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (sec: SecurityException) {
                nonPersistableCount++
                AppErrorLogger.logNonFatal(
                    component = "SafImporter",
                    message = "Could not persist read permission for imported URI; temporary grant may expire.",
                    throwable = sec,
                    severity = ErrorSeverity.WARNING
                )
            } catch (e: RuntimeException) {
                nonPersistableCount++
                AppErrorLogger.logNonFatal(
                    component = "SafImporter",
                    message = "URI permission could not be persisted.",
                    throwable = e,
                    severity = ErrorSeverity.WARNING
                )
            }

            val folderOverride = folderOverridesByUri[uri.toString()]
            val result = extractImportedEntity(uri, folderOverride)
            result.onSuccess { entity ->
                dao.insertImportedTrack(entity)
                val sidecarUri = sidecarLrcByAudioUri[uri.toString()]
                if (sidecarUri != null && !existingLyricTrackIds.contains(entity.id)) {
                    runCatching {
                        context.contentResolver.openInputStream(sidecarUri)?.bufferedReader()?.use {
                            it.readText()
                        }
                    }.getOrNull()?.takeIf { it.isNotBlank() }?.let { rawLrc ->
                        dao.insertLyricsIfMissing(
                            com.example.data.local.TrackLyricsEntity(
                                trackId = entity.id,
                                rawLyrics = rawLrc,
                                sourceLabel = "Sidecar .lrc",
                                offsetMs = 0
                            )
                        )
                        existingLyricTrackIds.add(entity.id)
                    }
                }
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
                    component = "SafImporter",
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
            nonPersistableCount = nonPersistableCount,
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
            val dir = artCacheDirProvider().apply { mkdirs() }
            val safeName = trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val file = File(dir, "$safeName.jpg")
            file.writeBytes(bytes)
            file.setLastModified(System.currentTimeMillis())
            ArtDiskCacheManager.enforceMaxCacheBytes(dir)
            onArtCacheChanged()
            Uri.fromFile(file).toString()
        }.getOrNull()
    }

    suspend fun resolveEmbeddedArtworkIfMissing(track: AudioTrack): String? = withContext(Dispatchers.IO) {
        val dir = artCacheDirProvider()
        val safeName = track.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val cachedFile = File(dir, "$safeName.jpg")
        if (cachedFile.exists() && cachedFile.length() > 0L) {
            cachedFile.setLastModified(System.currentTimeMillis())
            return@withContext Uri.fromFile(cachedFile).toString()
        }
        val uri = track.contentUri.takeIf { it.isNotBlank() }?.let { runCatching { it.toUri() }.getOrNull() }
            ?: return@withContext null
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

    suspend fun pruneStaleImportedTracks(): List<ImportedTrackEntity> = withContext(Dispatchers.IO) {
        val entities = dao.getAllImportedTracksSnapshot()
        if (entities.isEmpty()) return@withContext emptyList()
        val resolver = context.contentResolver
        val persistedReadUris = runCatching {
            resolver.persistedUriPermissions
                .filter { it.isReadPermission }
                .map { it.uri }
        }.getOrDefault(emptyList())

        val stale = mutableListOf<ImportedTrackEntity>()
        for (entity in entities) {
            coroutineContext.ensureActive()
            val uri = runCatching { entity.contentUri.toUri() }.getOrNull() ?: continue
            val isStale = try {
                val afd = resolver.openAssetFileDescriptor(uri, "r")
                if (afd != null) {
                    afd.close()
                    false
                } else {
                    false
                }
            } catch (_: FileNotFoundException) {
                true
            } catch (_: SecurityException) {
                !isCoveredByPersistedGrant(uri, persistedReadUris)
            } catch (_: Throwable) {
                // Keep entry on transient or provider-specific errors (e.g., unmounted SD card).
                false
            }
            if (isStale) {
                stale.add(entity)
            }
        }
        if (stale.isNotEmpty()) {
            dao.deleteImportedTracksByIds(stale.map { it.id })
            AppErrorLogger.logNonFatal(
                component = "SafImporter",
                message = "Pruned ${stale.size} inaccessible imported track(s) during library rescan.",
                severity = ErrorSeverity.WARNING
            )
        }
        stale
    }

    private fun isCoveredByPersistedGrant(uri: Uri, persistedUris: List<Uri>): Boolean {
        if (persistedUris.isEmpty()) return false
        val raw = uri.toString()
        val uriAuthority = uri.authority
        val uriDocId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
        return persistedUris.any { granted ->
            if (granted == uri || raw.startsWith(granted.toString())) return@any true
            if (granted.authority != uriAuthority) return@any false
            val treeId = runCatching { DocumentsContract.getTreeDocumentId(granted) }.getOrNull()
                ?: return@any false
            uriDocId != null && (uriDocId == treeId || uriDocId.startsWith("$treeId/") || uriDocId.startsWith(treeId))
        }
    }

    private companion object {
        val SUPPORTED_AUDIO_EXTENSIONS = setOf(
            "mp3", "flac", "m4a", "aac", "wav", "ogg", "opus", "wma", "aiff", "alac"
        )
    }
}
