package com.example.ui.util

import com.example.data.model.AudioTrack

object RadioMixGenerator {

    fun buildContinuation(
        seedTrack: AudioTrack?,
        currentQueue: List<AudioTrack>,
        library: List<AudioTrack>,
        limit: Int = 10
    ): List<AudioTrack> {
        if (library.isEmpty() || limit <= 0) return emptyList()
        val existingIds = currentQueue.mapTo(mutableSetOf()) { it.id }
        seedTrack?.id?.let { existingIds.add(it) }

        val candidates = library.filterNot { existingIds.contains(it.id) }
        if (candidates.isEmpty()) return emptyList()

        val seedGenre = seedTrack?.genre?.trim().orEmpty()
        val seedArtist = seedTrack?.artist?.trim().orEmpty()
        val seedAlbum = seedTrack?.album?.trim().orEmpty()

        return candidates
            .sortedByDescending { candidate ->
                var score = 0
                if (seedGenre.isNotBlank() && candidate.genre.equals(seedGenre, ignoreCase = true)) {
                    score += 60
                }
                if (seedArtist.isNotBlank() && candidate.artist.equals(seedArtist, ignoreCase = true)) {
                    score += 40
                }
                if (seedAlbum.isNotBlank() && candidate.album.equals(seedAlbum, ignoreCase = true)) {
                    score -= 10 // prefer variety over repeating the same album back-to-back
                }
                if (candidate.isFavorite) {
                    score += 18
                }
                if (candidate.playCount == 0) {
                    score += 12 // surface fresh unplayed gems
                }
                if (candidate.isLossless) {
                    score += 6
                }
                score
            }
            .take(limit)
    }
}
