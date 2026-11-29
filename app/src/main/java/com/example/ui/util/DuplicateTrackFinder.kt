package com.example.ui.util

import com.example.data.model.AudioTrack
import com.example.data.model.DuplicateGroup

object DuplicateTrackFinder {

    fun normalizeKey(value: String): String {
        return value.lowercase()
            .replace(Regex("[^a-z0-9]"), "")
            .trim()
    }

    fun findDuplicates(tracks: List<AudioTrack>): List<DuplicateGroup> {
        if (tracks.size < 2) return emptyList()

        val groups = mutableListOf<DuplicateGroup>()
        val seenTrackIds = mutableSetOf<String>()

        // 1. Group by normalized title + artist across different URIs/folders
        val byTitleArtist = tracks
            .filter { normalizeKey(it.title).isNotBlank() }
            .groupBy { "${normalizeKey(it.title)}::${normalizeKey(it.artist)}" }

        byTitleArtist.forEach { (key, bucket) ->
            if (bucket.size >= 2) {
                val sorted = bucket.sortedByDescending { it.bitrateKbps ?: 0 }
                groups.add(
                    DuplicateGroup(
                        key = "tag_$key",
                        reason = "Same title & artist across ${bucket.map { it.folderName }.distinct().size} folder(s)",
                        tracks = sorted
                    )
                )
                sorted.forEach { seenTrackIds.add(it.id) }
            }
        }

        // 2. Group remaining tracks with identical rounded duration & exact byte size
        val byDurationSize = tracks
            .filter { !seenTrackIds.contains(it.id) && it.sizeBytes > 0L && it.durationMs > 5000L }
            .groupBy { "${it.durationMs / 1000L}_${it.sizeBytes}" }

        byDurationSize.forEach { (key, bucket) ->
            if (bucket.size >= 2) {
                groups.add(
                    DuplicateGroup(
                        key = "file_$key",
                        reason = "Identical audio length & file size",
                        tracks = bucket.sortedBy { it.folderName }
                    )
                )
            }
        }

        return groups.sortedByDescending { it.tracks.size }
    }
}
