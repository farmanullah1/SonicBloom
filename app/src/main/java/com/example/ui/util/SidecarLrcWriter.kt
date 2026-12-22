package com.example.ui.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.net.toUri
import com.example.data.model.AudioTrack

sealed interface SidecarLrcWriteResult {
    data class Written(val uri: Uri, val fileName: String) : SidecarLrcWriteResult
    data object NeedsFolderPicker : SidecarLrcWriteResult
    data class Failed(val message: String) : SidecarLrcWriteResult
}

/**
 * Resolves and writes companion `<audio_stem>.lrc` sidecar files inside persisted
 * writable SAF folder trees without requesting broad storage permissions.
 */
object SidecarLrcWriter {

    fun sidecarFileNameForTrack(context: Context, track: AudioTrack): String {
        val displayName = runCatching {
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
        val rawStem = displayName?.substringBeforeLast('.')?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: track.title.trim().ifEmpty { "lyrics" }
        val safeStem = rawStem.replace(Regex("""[\\/:*?"<>|]+"""), "_").trim().ifEmpty { "lyrics" }
        return "$safeStem.lrc"
    }

    fun writeToMatchingPersistedTree(
        context: Context,
        track: AudioTrack,
        rawLrc: String
    ): SidecarLrcWriteResult {
        if (rawLrc.isBlank()) {
            return SidecarLrcWriteResult.Failed("Lyrics content is empty.")
        }
        val resolver = context.contentResolver
        val writableTrees = runCatching {
            resolver.persistedUriPermissions
                .filter { it.isWritePermission }
                .map { it.uri }
        }.getOrDefault(emptyList())
        if (writableTrees.isEmpty()) {
            return SidecarLrcWriteResult.NeedsFolderPicker
        }

        val trackUri = runCatching { track.contentUri.toUri() }.getOrNull()
        val trackDocId = trackUri?.let { runCatching { DocumentsContract.getDocumentId(it) }.getOrNull() }
        val matchingTree = writableTrees.firstOrNull { treeUri ->
            val treeId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            treeUri.authority == trackUri?.authority &&
                treeId != null &&
                trackDocId != null &&
                (trackDocId == treeId || trackDocId.startsWith(treeId))
        } ?: return SidecarLrcWriteResult.NeedsFolderPicker

        return writeIntoTreeDirectory(context, matchingTree, track, rawLrc)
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
        return writeIntoTreeDirectory(context, treeUri, track, rawLrc)
    }

    private fun writeIntoTreeDirectory(
        context: Context,
        treeUri: Uri,
        track: AudioTrack,
        rawLrc: String
    ): SidecarLrcWriteResult {
        val resolver = context.contentResolver
        val fileName = sidecarFileNameForTrack(context, track)
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return SidecarLrcWriteResult.Failed("Selected folder is not accessible.")
        val targetDirDocId = resolveSiblingFolderDocId(context, treeUri, rootDocId, track)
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
                if (parentId.startsWith(rootDocId)) {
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
