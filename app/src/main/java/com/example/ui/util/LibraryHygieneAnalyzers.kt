package com.example.ui.util

import androidx.compose.runtime.Immutable
import com.example.data.model.AudioTrack

/**
 * Pure Kotlin analyzers for offline library hygiene:
 * 1. [LibraryHealthScanner] — detects broken/empty URIs, zero-byte files, and missing tags.
 * 2. [FilenameTagParser] — parses track#, artist, and title from common filename patterns.
 * 3. [TagCasingMerger] — finds inconsistent artist/album casing or extra whitespace.
 * 4. [PlaylistHygieneHelper] — detects duplicate tracks and provides smart playlist sorters.
 */
@Immutable
data class LibraryHealthReport(
    val brokenUriTracks: List<AudioTrack> = emptyList(),
    val zeroByteTracks: List<AudioTrack> = emptyList(),
    val missingArtistTracks: List<AudioTrack> = emptyList(),
    val missingAlbumTracks: List<AudioTrack> = emptyList(),
    val missingGenreTracks: List<AudioTrack> = emptyList(),
    val missingYearTracks: List<AudioTrack> = emptyList(),
    val missingArtTracks: List<AudioTrack> = emptyList()
) {
    val totalIssueCount: Int
        get() = brokenUriTracks.size + zeroByteTracks.size + missingArtistTracks.size +
            missingAlbumTracks.size + missingGenreTracks.size + missingYearTracks.size +
            missingArtTracks.size
}

object LibraryHealthScanner {
    fun scan(tracks: List<AudioTrack>): LibraryHealthReport {
        if (tracks.isEmpty()) return LibraryHealthReport()
        val broken = mutableListOf<AudioTrack>()
        val zeroByte = mutableListOf<AudioTrack>()
        val noArtist = mutableListOf<AudioTrack>()
        val noAlbum = mutableListOf<AudioTrack>()
        val noGenre = mutableListOf<AudioTrack>()
        val noYear = mutableListOf<AudioTrack>()
        val noArt = mutableListOf<AudioTrack>()

        for (t in tracks) {
            if (t.contentUri.isBlank()) broken.add(t)
            if (t.sizeBytes <= 0L) zeroByte.add(t)
            val artist = t.artist.trim()
            if (artist.isEmpty() || artist.equals("Unknown Artist", ignoreCase = true) || artist == "<unknown>") {
                noArtist.add(t)
            }
            val album = t.album.trim()
            if (album.isEmpty() || album.equals("Unknown Album", ignoreCase = true)) {
                noAlbum.add(t)
            }
            if (t.genre.isBlank()) noGenre.add(t)
            if (t.year <= 0) noYear.add(t)
            if (t.albumArtUri.isNullOrBlank()) noArt.add(t)
        }
        return LibraryHealthReport(
            brokenUriTracks = broken,
            zeroByteTracks = zeroByte,
            missingArtistTracks = noArtist,
            missingAlbumTracks = noAlbum,
            missingGenreTracks = noGenre,
            missingYearTracks = noYear,
            missingArtTracks = noArt
        )
    }
}

@Immutable
data class FilenameTagSuggestion(
    val track: AudioTrack,
    val suggestedTitle: String,
    val suggestedArtist: String,
    val suggestedTrackNumber: Int
)

object FilenameTagParser {
    private val EXT_REGEX = Regex("""\.(flac|mp3|wav|m4a|aac|ogg|opus|alac)$""", RegexOption.IGNORE_CASE)
    private val TRACK_ARTIST_TITLE = Regex("""^\s*(\d{1,3})\s*[-._)]\s*(.+?)\s+-\s+(.+?)\s*$""")
    private val ARTIST_TITLE = Regex("""^\s*(.+?)\s+-\s+(.+?)\s*$""")
    private val TRACK_TITLE = Regex("""^\s*(\d{1,3})\s*[-._)]\s*(.+?)\s*$""")

    fun parseFromName(rawName: String): Triple<Int, String, String>? {
        val cleaned = rawName.trim().replace(EXT_REGEX, "").replace('_', ' ').trim()
        if (cleaned.isEmpty()) return null

        TRACK_ARTIST_TITLE.matchEntire(cleaned)?.let { m ->
            val num = m.groupValues[1].toIntOrNull() ?: 0
            val artist = m.groupValues[2].trim()
            val title = m.groupValues[3].trim()
            if (artist.isNotEmpty() && title.isNotEmpty()) return Triple(num, artist, title)
        }
        ARTIST_TITLE.matchEntire(cleaned)?.let { m ->
            val artist = m.groupValues[1].trim()
            val title = m.groupValues[2].trim()
            if (artist.isNotEmpty() && title.isNotEmpty() && artist.all { !it.isDigit() }) {
                return Triple(0, artist, title)
            }
        }
        TRACK_TITLE.matchEntire(cleaned)?.let { m ->
            val num = m.groupValues[1].toIntOrNull() ?: 0
            val title = m.groupValues[2].trim()
            if (title.isNotEmpty()) return Triple(num, "", title)
        }
        return null
    }

    fun scan(tracks: List<AudioTrack>): List<FilenameTagSuggestion> {
        return tracks.mapNotNull { track ->
            val needsArtist = track.artist.isBlank() ||
                track.artist.equals("Unknown Artist", ignoreCase = true) ||
                track.artist == "<unknown>"
            val needsTitle = track.title.contains(" - ") ||
                EXT_REGEX.containsMatchIn(track.title) ||
                Regex("""^\d{1,3}\s*[-._)]""").containsMatchIn(track.title)
            if (!needsArtist && !needsTitle) return@mapNotNull null

            val parsed = parseFromName(track.title) ?: return@mapNotNull null
            val (num, parsedArtist, parsedTitle) = parsed
            val finalArtist = parsedArtist.ifBlank { track.artist }
            val changed = !parsedTitle.equals(track.title, ignoreCase = false) ||
                (finalArtist != track.artist && finalArtist.isNotBlank()) ||
                (num > 0 && num != track.trackNumber)
            if (!changed) null
            else FilenameTagSuggestion(
                track = track,
                suggestedTitle = parsedTitle,
                suggestedArtist = finalArtist,
                suggestedTrackNumber = if (num > 0) num else track.trackNumber
            )
        }
    }
}

enum class TagCasingField(val label: String) {
    ARTIST("Artist"),
    ALBUM("Album")
}

@Immutable
data class TagCasingGroup(
    val field: TagCasingField,
    val canonicalValue: String,
    val variants: List<String>,
    val affectedTracks: List<AudioTrack>
)

object TagCasingMerger {
    fun scanAll(tracks: List<AudioTrack>): List<TagCasingGroup> =
        scanField(tracks, TagCasingField.ARTIST) + scanField(tracks, TagCasingField.ALBUM)

    fun scanField(tracks: List<AudioTrack>, field: TagCasingField): List<TagCasingGroup> {
        val grouped = tracks.groupBy { track ->
            val raw = if (field == TagCasingField.ARTIST) track.artist else track.album
            raw.trim().replace(Regex("\\s+"), " ").lowercase()
        }.filterKeys { it.isNotEmpty() && it != "unknown artist" && it != "unknown album" && it != "<unknown>" }

        return grouped.values.mapNotNull { groupTracks ->
            val counts = groupTracks
                .map { if (field == TagCasingField.ARTIST) it.artist else it.album }
                .groupingBy { it }
                .eachCount()
            if (counts.size <= 1) return@mapNotNull null

            // Prefer the most frequent spelling; tie-break toward title/uppercase initials
            val canonical = counts.entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, Int>> { it.value }
                        .thenByDescending { it.key.count { ch -> ch.isUpperCase() } }
                )
                .first()
                .key
                .trim()
                .replace(Regex("\\s+"), " ")
            val variants = counts.keys.filter { it != canonical }.sorted()
            val affected = groupTracks.filter {
                val raw = if (field == TagCasingField.ARTIST) it.artist else it.album
                raw != canonical
            }
            if (affected.isEmpty()) null
            else TagCasingGroup(
                field = field,
                canonicalValue = canonical,
                variants = variants,
                affectedTracks = affected
            )
        }.sortedByDescending { it.affectedTracks.size }
    }
}

enum class PlaylistSmartSortMode(val label: String) {
    TITLE("Title A–Z"),
    ARTIST("Artist A–Z"),
    YEAR_DESC("Newest Year"),
    RATING_DESC("Top Rated"),
    DURATION_ASC("Shortest First"),
    SPREAD_ARTISTS("Spread Artists")
}

object PlaylistHygieneHelper {
    /** Returns indices of duplicate occurrences (keeping the first instance of each track ID). */
    fun findDuplicateIndices(tracks: List<AudioTrack>): List<Int> {
        val seen = HashSet<String>(tracks.size)
        val duplicates = mutableListOf<Int>()
        tracks.forEachIndexed { idx, track ->
            if (!seen.add(track.id)) {
                duplicates.add(idx)
            }
        }
        return duplicates
    }

    fun uniqueTracks(tracks: List<AudioTrack>): List<AudioTrack> = tracks.distinctBy { it.id }

    fun smartSort(tracks: List<AudioTrack>, mode: PlaylistSmartSortMode): List<AudioTrack> {
        if (tracks.size <= 1) return tracks
        return when (mode) {
            PlaylistSmartSortMode.TITLE -> tracks.sortedBy { it.title.lowercase() }
            PlaylistSmartSortMode.ARTIST -> tracks.sortedWith(compareBy({ it.artist.lowercase() }, { it.album.lowercase() }, { it.trackNumber }))
            PlaylistSmartSortMode.YEAR_DESC -> tracks.sortedWith(compareByDescending<AudioTrack> { it.year }.thenBy { it.title.lowercase() })
            PlaylistSmartSortMode.RATING_DESC -> tracks.sortedWith(compareByDescending<AudioTrack> { it.rating }.thenByDescending { it.playCount })
            PlaylistSmartSortMode.DURATION_ASC -> tracks.sortedBy { it.durationMs }
            PlaylistSmartSortMode.SPREAD_ARTISTS -> spreadArtistsRoundRobin(tracks)
        }
    }

    /** Round-robin interleaves tracks by artist so consecutive songs avoid repeating the same artist. */
    private fun spreadArtistsRoundRobin(tracks: List<AudioTrack>): List<AudioTrack> {
        val buckets = tracks
            .groupBy { it.artist.trim().lowercase().ifEmpty { "_" } }
            .values
            .map { ArrayDeque(it) }
            .sortedByDescending { it.size }
        val result = ArrayList<AudioTrack>(tracks.size)
        var addedAny = true
        while (addedAny) {
            addedAny = false
            for (bucket in buckets) {
                if (bucket.isNotEmpty()) {
                    result.add(bucket.removeFirst())
                    addedAny = true
                }
            }
        }
        return result
    }
}
