package com.example.ui.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.net.toUri
import com.example.data.model.AudioTrack
import java.util.ArrayDeque

enum class SidecarMatchStatus {
    MATCHED,
    MATCHED_OPAQUE,
    NEEDS_FOLDER,
    SKIPPED_EMPTY
}

data class SidecarBatchPreviewItem(
    val track: AudioTrack,
    val rawLrc: String,
    val targetFileName: String,
    val status: SidecarMatchStatus,
    val reason: String,
    val matchedTreeUri: Uri? = null,
    val matchedDirDocId: String? = null
)

data class SidecarBatchExportState(
    val isPreviewing: Boolean = false,
    val isExporting: Boolean = false,
    val previewItems: List<SidecarBatchPreviewItem> = emptyList(),
    val exportedCount: Int = 0,
    val skippedCount: Int = 0,
    val failedCount: Int = 0,
    val totalToExport: Int = 0,
    val currentTrackTitle: String = "",
    val lastSummary: String? = null
)

sealed interface SidecarLrcWriteResult {
    data class Written(val uri: Uri, val fileName: String) : SidecarLrcWriteResult
    data object NeedsFolderPicker : SidecarLrcWriteResult
    data class Failed(val message: String) : SidecarLrcWriteResult
}

/**
 * Resolves and writes companion `<audio_stem>.lrc` sidecar files inside persisted
 * writable SAF folder trees without requesting broad storage permissions.
 *
 * Includes boundary-safe `treeId` prefix matching (preventing `Music` from matching `Music2`)
 * and a bounded-depth folder/display-name lookup for opaque non-hierarchical document IDs.
 */
object SidecarLrcWriter {

    private const val MAX_OPAQUE_SEARCH_DEPTH = 3
    private const val MAX_OPAQUE_VISITED_DIRS = 120
    private const val MAX_OPAQUE_VISITED_DOCS = 400

    /**
     * Boundary-safe check confirming [docId] is equal to [treeId] or strictly nested beneath it.
     */
    internal fun isDocIdUnderTree(treeId: String, docId: String): Boolean {
        if (treeId.isEmpty() || docId.isEmpty()) return false
        if (docId == treeId) return true
        if (!docId.startsWith(treeId)) return false
        if (treeId.endsWith('/') || treeId.endsWith(':')) return true
        val boundary = docId[treeId.length]
        return boundary == '/' || boundary == ':'
    }

    internal fun isHierarchicalDocId(docId: String?): Boolean =
        !docId.isNullOrBlank() && (docId.contains('/') || docId.contains(':'))

    fun sidecarFileNameForTrack(context: Context, track: AudioTrack): String {
        val displayName = queryDisplayName(context, track)
        val rawStem = displayName?.substringBeforeLast('.')?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: track.title.trim().ifEmpty { "lyrics" }
        val safeStem = rawStem.replace(Regex("""[\\/:*?"<>|]+"""), "_").trim().ifEmpty { "lyrics" }
        return "$safeStem.lrc"
    }

    private fun queryDisplayName(context: Context, track: AudioTrack): String? = runCatching {
        val uri = track.contentUri.toUri()
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    fun diagnoseTrackMatch(
        context: Context,
        track: AudioTrack,
        rawLrc: String
    ): SidecarBatchPreviewItem {
        val fileName = sidecarFileNameForTrack(context, track)
        if (rawLrc.isBlank()) {
            return SidecarBatchPreviewItem(
                track = track,
                rawLrc = rawLrc,
                targetFileName = fileName,
                status = SidecarMatchStatus.SKIPPED_EMPTY,
                reason = "Lyrics content is empty."
            )
        }
        val writableTrees = getWritablePersistedTrees(context)
        if (writableTrees.isEmpty()) {
            return SidecarBatchPreviewItem(
                track = track,
                rawLrc = rawLrc,
                targetFileName = fileName,
                status = SidecarMatchStatus.NEEDS_FOLDER,
                reason = "No writable SAF folder granted yet."
            )
        }

        val resolved = resolveMatchingTreeAndDir(context, writableTrees, track)
        return if (resolved != null) {
            val (treeUri, dirDocId, viaOpaque) = resolved
            SidecarBatchPreviewItem(
                track = track,
                rawLrc = rawLrc,
                targetFileName = fileName,
                status = if (viaOpaque) SidecarMatchStatus.MATCHED_OPAQUE else SidecarMatchStatus.MATCHED,
                reason = if (viaOpaque) {
                    "Matched nested folder inside ${treeUri.lastPathSegment ?: "SAF tree"} (opaque ID)"
                } else {
                    "Ready to write beside track in ${treeUri.lastPathSegment ?: "SAF tree"}"
                },
                matchedTreeUri = treeUri,
                matchedDirDocId = dirDocId
            )
        } else {
            val trackUri = runCatching { track.contentUri.toUri() }.getOrNull()
            val trackDocId = trackUri?.let { runCatching { DocumentsContract.getDocumentId(it) }.getOrNull() }
            val hint = if (!isHierarchicalDocId(trackDocId)) {
                "Provider uses opaque document IDs; re-grant the folder or pick it manually."
            } else {
                "Track folder is outside currently granted writable SAF trees."
            }
            SidecarBatchPreviewItem(
                track = track,
                rawLrc = rawLrc,
                targetFileName = fileName,
                status = SidecarMatchStatus.NEEDS_FOLDER,
                reason = hint
            )
        }
    }

    fun writeToMatchingPersistedTree(
        context: Context,
        track: AudioTrack,
        rawLrc: String
    ): SidecarLrcWriteResult {
        if (rawLrc.isBlank()) {
            return SidecarLrcWriteResult.Failed("Lyrics content is empty.")
        }
        val writableTrees = getWritablePersistedTrees(context)
        if (writableTrees.isEmpty()) {
            return SidecarLrcWriteResult.NeedsFolderPicker
        }

        val resolved = resolveMatchingTreeAndDir(context, writableTrees, track)
            ?: return SidecarLrcWriteResult.NeedsFolderPicker

        return writeIntoResolvedDir(context, resolved.first, resolved.second, track, rawLrc)
    }

    fun writeIntoSelectedTree(
        context: Context,
        treeUri: Uri,
        track: AudioTrack,
        rawLrc: String
    ): SidecarLrcWriteResult {
        if (rawLrc.isBlank()) {
            return SidecarLrcWriteResult.Failed("Lyrics content is empty.")
        }
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return SidecarLrcWriteResult.Failed("Selected folder is not accessible.")
        val targetDirDocId = resolveSiblingFolderDocId(context, treeUri, rootDocId, track)
        return writeIntoResolvedDir(context, treeUri, targetDirDocId, track, rawLrc)
    }

    internal fun writeIntoResolvedDir(
        context: Context,
        treeUri: Uri,
        targetDirDocId: String,
        track: AudioTrack,
        rawLrc: String
    ): SidecarLrcWriteResult {
        val resolver = context.contentResolver
        val fileName = sidecarFileNameForTrack(context, track)
        val targetDirUri = runCatching {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, targetDirDocId)
        }.getOrNull() ?: return SidecarLrcWriteResult.Failed("Unable to resolve folder URI.")

        val existingUri = findExistingChildDocument(context, treeUri, targetDirDocId, fileName)
        val outputUri = existingUri ?: runCatching {
            DocumentsContract.createDocument(resolver, targetDirUri, "application/octet-stream", fileName)
        }.getOrNull() ?: return SidecarLrcWriteResult.Failed("Could not create $fileName in selected folder.")

        return runCatching {
            resolver.openOutputStream(outputUri, "wt")?.use { out ->
                out.write(rawLrc.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Output stream unavailable for $fileName.")
            SidecarLrcWriteResult.Written(outputUri, fileName)
        }.getOrElse { err ->
            SidecarLrcWriteResult.Failed(err.localizedMessage ?: "Failed writing $fileName.")
        }
    }

    private fun getWritablePersistedTrees(context: Context): List<Uri> = runCatching {
        context.contentResolver.persistedUriPermissions
            .filter { it.isWritePermission }
            .map { it.uri }
    }.getOrDefault(emptyList())

    private fun resolveMatchingTreeAndDir(
        context: Context,
        writableTrees: List<Uri>,
        track: AudioTrack
    ): Triple<Uri, String, Boolean>? {
        val trackUri = runCatching { track.contentUri.toUri() }.getOrNull()
        val trackDocId = trackUri?.let { runCatching { DocumentsContract.getDocumentId(it) }.getOrNull() }

        // Pass 1: exact boundary-safe hierarchical match (fast path).
        if (trackUri != null && !trackDocId.isNullOrBlank()) {
            val matchingTree = writableTrees.firstOrNull { treeUri ->
                val treeId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                treeUri.authority == trackUri.authority &&
                    treeId != null &&
                    isDocIdUnderTree(treeId, trackDocId)
            }
            if (matchingTree != null) {
                val rootId = runCatching { DocumentsContract.getTreeDocumentId(matchingTree) }.getOrNull()
                if (rootId != null) {
                    val dirId = resolveSiblingFolderDocId(context, matchingTree, rootId, track)
                    return Triple(matchingTree, dirId, false)
                }
            }
        }

        // Pass 2: bounded-depth opaque ID lookup by exact audio filename inside persisted trees.
        val audioDisplayName = queryDisplayName(context, track)?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null
        for (treeUri in writableTrees) {
            val rootId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: continue
            val foundParentId = findParentDirForDisplayName(
                context = context,
                treeUri = treeUri,
                rootDocId = rootId,
                targetFileName = audioDisplayName
            )
            if (foundParentId != null) {
                return Triple(treeUri, foundParentId, true)
            }
        }
        return null
    }

    private fun findParentDirForDisplayName(
        context: Context,
        treeUri: Uri,
        rootDocId: String,
        targetFileName: String
    ): String? {
        val queue = ArrayDeque<Pair<String, Int>>()
        queue.add(rootDocId to 0)
        var visitedDirs = 0
        var visitedDocs = 0
        val resolver = context.contentResolver

        while (queue.isNotEmpty() && visitedDirs < MAX_OPAQUE_VISITED_DIRS && visitedDocs < MAX_OPAQUE_VISITED_DOCS) {
            val (currentDirId, depth) = queue.removeFirst()
            visitedDirs++
            val childrenUri = runCatching {
                DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentDirId)
            }.getOrNull() ?: continue

            runCatching {
                resolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    while (cursor.moveToNext() && visitedDocs < MAX_OPAQUE_VISITED_DOCS) {
                        visitedDocs++
                        val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                        if (docId.isNullOrBlank() || name.isNullOrBlank()) continue
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (depth < MAX_OPAQUE_SEARCH_DEPTH) {
                                queue.add(docId to (depth + 1))
                            }
                        } else if (name.equals(targetFileName, ignoreCase = true)) {
                            return currentDirId
                        }
                    }
                }
            }
        }
        return null
    }

    private fun resolveSiblingFolderDocId(
        context: Context,
        treeUri: Uri,
        rootDocId: String,
        track: AudioTrack
    ): String {
        val trackUri = runCatching { track.contentUri.toUri() }.getOrNull() ?: return rootDocId
        if (trackUri.authority == treeUri.authority) {
            val docId = runCatching { DocumentsContract.getDocumentId(trackUri) }.getOrNull()
            if (docId != null && docId.contains('/')) {
                val parentId = docId.substringBeforeLast('/')
                if (isDocIdUnderTree(rootDocId, parentId)) {
                    val parentUri = runCatching {
                        DocumentsContract.buildDocumentUriUsingTree(treeUri, parentId)
                    }.getOrNull()
                    if (parentUri != null) {
                        val exists = runCatching {
                            context.contentResolver.query(
                                parentUri,
                                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                                null,
                                null,
                                null
                            )?.use { it.moveToFirst() } == true
                        }.getOrDefault(false)
                        if (exists) return parentId
                    }
                }
            }
        }
        return rootDocId
    }

    private fun findExistingChildDocument(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        fileName: String
    ): Uri? {
        val childrenUri = runCatching {
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        }.getOrNull() ?: return null
        return runCatching {
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    if (name != null && name.equals(fileName, ignoreCase = true)) {
                        val childId = if (idIdx >= 0) cursor.getString(idIdx) else null
                        if (!childId.isNullOrBlank()) {
                            return@use DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                        }
                    }
                }
                null
            }
        }.getOrNull()
    }
}
