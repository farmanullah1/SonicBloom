package com.example.ui.util

import com.example.data.model.AudioTrack

/**
 * Group of tracks missing artwork, paired with an optional sibling artwork URI discovered
 * within the same album or folder.
 */
data class MissingCoverGroup(
    val groupKey: String,
    val label: String,
    val tracksMissingArt: List<AudioTrack>,
    val suggestedArtUri: String?
)

/**
 * Pure Kotlin scanner identifying tracks without cover art and proposing sibling covers
 * from the same album (first priority) or folder (second priority).
 */
object MissingCoverArtFinder {

    fun scan(allTracks: List<AudioTrack>): List<MissingCoverGroup> {
        if (allTracks.isEmpty()) return emptyList()

        val artByAlbum = mutableMapOf<String, String>()
        val artByFolder = mutableMapOf<String, String>()
        for (track in allTracks) {
            val art = track.albumArtUri?.takeIf { it.isNotBlank() } ?: continue
            val albumKey = normalizeKey(track.album)
            if (albumKey.isNotEmpty() && albumKey != "unknown album") {
                artByAlbum.putIfAbsent(albumKey, art)
            }
            val folderKey = normalizeKey(track.folderName)
            if (folderKey.isNotEmpty()) {
                artByFolder.putIfAbsent(folderKey, art)
            }
        }

        val missingTracks = allTracks.filter { it.albumArtUri.isNullOrBlank() }
        if (missingTracks.isEmpty()) return emptyList()

        return missingTracks
            .groupBy { track ->
                val album = track.album.trim()
                if (album.isNotEmpty() && !album.equals("Unknown Album", ignoreCase = true)) {
                    "album:${normalizeKey(album)}" to album
                } else {
                    val folder = track.folderName.trim().ifBlank { "Root Folder" }
                    "folder:${normalizeKey(folder)}" to folder
                }
            }
            .map { (keyAndLabel, tracks) ->
                val (key, label) = keyAndLabel
                val sample = tracks.first()
                val suggested = artByAlbum[normalizeKey(sample.album)]
                    ?: artByFolder[normalizeKey(sample.folderName)]
                MissingCoverGroup(
                    groupKey = key,
                    label = label,
                    tracksMissingArt = tracks,
                    suggestedArtUri = suggested
                )
            }
            .sortedWith(
                compareByDescending<MissingCoverGroup> { it.suggestedArtUri != null }
                    .thenByDescending { it.tracksMissingArt.size }
                    .thenBy { it.label.lowercase() }
            )
    }

    private fun normalizeKey(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").lowercase()
}
