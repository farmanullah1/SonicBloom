package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.core.net.toUri
import com.example.data.model.AudioTrack
import com.example.ui.util.AudioTagInspector

internal data class MediaStoreScanOutcome(
    val tracks: List<AudioTrack>,
    val sidecarLrcByTrackId: Map<String, android.net.Uri>
)

internal class MediaStoreScanner(
    private val context: Context
) {
    fun queryMediaStoreAudio(): List<AudioTrack> = queryMediaStoreAudioWithSidecars().tracks

    fun queryMediaStoreAudioWithSidecars(): MediaStoreScanOutcome {
        val result = mutableListOf<AudioTrack>()
        val sidecarsByKey = querySidecarLrcUris()
        val matchedSidecars = mutableMapOf<String, android.net.Uri>()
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
                        "content://media/external/audio/albumart".toUri(),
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

                val trackId = "ms_$id"
                if (sidecarsByKey.isNotEmpty() && displayName.isNotBlank()) {
                    val key = sidecarLrcKey(relativePath, displayName)
                    sidecarsByKey[key]?.let { matchedSidecars[trackId] = it }
                }

                result.add(
                    AudioTrack(
                        id = trackId,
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
        return MediaStoreScanOutcome(
            tracks = result,
            sidecarLrcByTrackId = matchedSidecars
        )
    }

    private fun querySidecarLrcUris(): Map<String, android.net.Uri> {
        val map = mutableMapOf<String, android.net.Uri>()
        val filesUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Files.getContentUri("external")
        }
        val projection = buildList {
            add(MediaStore.Files.FileColumns._ID)
            add(MediaStore.Files.FileColumns.DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.MediaColumns.DATA)
            }
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(
                filesUri,
                projection,
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?",
                arrayOf("%.lrc"),
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                }
                if (idCol < 0 || nameCol < 0) return@use
                while (cursor.moveToNext()) {
                    val fileId = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol).orEmpty()
                    if (!displayName.endsWith(".lrc", ignoreCase = true)) continue
                    val rawPath = if (pathCol >= 0 && !cursor.isNull(pathCol)) cursor.getString(pathCol).orEmpty() else ""
                    val folderName = extractFolderName(rawPath)
                    val relPath = extractRelativeFolderPath(rawPath, folderName)
                    val lrcUri = ContentUris.withAppendedId(filesUri, fileId)
                    map[sidecarLrcKey(relPath, displayName)] = lrcUri
                }
            }
        }
        return map
    }

    internal companion object {
        fun sidecarLrcKey(folderPath: String, fileName: String): String {
            val normFolder = folderPath.trim().replace('\\', '/').trim('/').lowercase()
            val base = fileName.substringBeforeLast('.').trim().lowercase()
            return "$normFolder/$base"
        }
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
            val musicIdx = dirSegments.indexOfFirst {
                it.equals("Music", ignoreCase = true) ||
                    it.equals("Download", ignoreCase = true) ||
                    it.equals("Podcasts", ignoreCase = true)
            }
            val trimmed = if (musicIdx >= 0) dirSegments.drop(musicIdx) else dirSegments.takeLast(3)
            trimmed.joinToString("/").ifBlank { fallbackFolder }
        }
    }
}
