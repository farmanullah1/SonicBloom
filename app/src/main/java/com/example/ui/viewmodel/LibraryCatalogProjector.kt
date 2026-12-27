package com.example.ui.viewmodel

import com.example.data.local.DailyListeningStatEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistPlayStat
import com.example.data.model.ArtistSummary
import com.example.data.model.AudioTrack
import com.example.data.model.BrowseTab
import com.example.data.model.FolderSummary
import com.example.data.model.FolderTreeNode
import com.example.data.model.FormatStat
import com.example.data.model.GenreSummary
import com.example.data.model.GlobalSearchResults
import com.example.data.model.ListeningInsights
import com.example.data.model.ThemeMode
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackSortOption
import com.example.ui.util.FolderTreeBuilder
import com.example.ui.util.ListeningAnalytics

internal data class QueryOptions(
    val searchQuery: String,
    val browseSearchQuery: String,
    val filterOption: TrackFilterOption,
    val sortOption: TrackSortOption,
    val sortAscending: Boolean
)

internal data class StatusOptions(
    val browseTab: BrowseTab,
    val hasPermission: Boolean,
    val libraryError: String?,
    val themeMode: ThemeMode,
    val artCacheSizeBytes: Long
)

internal data class CachedCatalogResult(
    val availableFolders: List<String>,
    val tracks: List<AudioTrack>,
    val recentlyPlayed: List<AudioTrack>,
    val favorites: List<AudioTrack>,
    val mostPlayed: List<AudioTrack>,
    val recentlyAdded: List<AudioTrack>,
    val losslessVault: List<AudioTrack>,
    val unplayedGems: List<AudioTrack>,
    val allAlbums: List<AlbumSummary>,
    val allArtists: List<ArtistSummary>,
    val allFolders: List<FolderSummary>,
    val allGenres: List<GenreSummary>,
    val folderTreeRoot: FolderTreeNode,
    val totalDurationMs: Long,
    val totalSizeBytes: Long
)

internal fun computeListeningInsights(
    tracks: List<AudioTrack>,
    dailyStats: List<DailyListeningStatEntity> = emptyList()
): ListeningInsights {
    val calendarSummary = ListeningAnalytics.compute(dailyStats)
    if (tracks.isEmpty()) {
        return ListeningInsights(
            currentStreakDays = calendarSummary.currentStreakDays,
            longestStreakDays = calendarSummary.longestStreakDays,
            heatmapDays = calendarSummary.heatmapDays,
            weeklyBars = calendarSummary.weeklyBars
        )
    }
    val played = tracks.filter { it.playCount > 0 }
    val totalPlays = played.sumOf { it.playCount }
    val totalListeningMs = played.sumOf { it.playCount.toLong() * it.durationMs.coerceAtLeast(0L) }
    val topTracks = played
        .sortedWith(compareByDescending<AudioTrack> { it.playCount }.thenByDescending { it.lastPlayedAt })
        .take(5)
    val topArtists = played
        .groupBy { it.artist }
        .map { (artist, list) ->
            ArtistPlayStat(
                artist = artist,
                totalPlays = list.sumOf { it.playCount },
                trackCount = list.size
            )
        }
        .sortedByDescending { it.totalPlays }
        .take(5)
    val totalCount = tracks.size.coerceAtLeast(1)
    val formatBreakdown = tracks
        .groupBy { it.codecShortName }
        .map { (format, list) ->
            FormatStat(
                format = format,
                trackCount = list.size,
                fraction = list.size.toFloat() / totalCount.toFloat()
            )
        }
        .sortedByDescending { it.trackCount }
    return ListeningInsights(
        totalPlays = totalPlays,
        totalListeningMs = totalListeningMs,
        topTracks = topTracks,
        topArtists = topArtists,
        formatBreakdown = formatBreakdown,
        dominantFormat = formatBreakdown.firstOrNull()?.format ?: "AUDIO",
        currentStreakDays = calendarSummary.currentStreakDays,
        longestStreakDays = calendarSummary.longestStreakDays,
        heatmapDays = calendarSummary.heatmapDays,
        weeklyBars = calendarSummary.weeklyBars
    )
}

internal fun computeGlobalSearchResults(query: String, state: LibraryUiState): GlobalSearchResults {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return GlobalSearchResults()
    val tracks = state.allTracks.filter {
        it.title.lowercase().contains(q) ||
            it.artist.lowercase().contains(q) ||
            it.album.lowercase().contains(q) ||
            it.genre.lowercase().contains(q)
    }.take(20)
    val albums = state.albums.filter {
        it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
    }.take(12)
    val artists = state.artists.filter {
        it.name.lowercase().contains(q)
    }.take(12)
    val genres = state.genres.filter {
        it.name.lowercase().contains(q)
    }.take(10)
    val playlists = state.playlists.filter {
        it.name.lowercase().contains(q)
    }.take(10)
    return GlobalSearchResults(
        query = query,
        tracks = tracks,
        albums = albums,
        artists = artists,
        genres = genres,
        playlists = playlists
    )
}

internal class LibraryProjectionCache {
    private data class StructuralTrackKey(
        val id: String,
        val title: String,
        val artist: String,
        val album: String,
        val genre: String,
        val year: Int,
        val folderName: String,
        val relativeFolderPath: String,
        val albumArtUri: String?,
        val durationMs: Long,
        val sizeBytes: Long
    )

    private data class InsightsTrackKey(
        val id: String,
        val artist: String,
        val durationMs: Long,
        val playCount: Int,
        val lastPlayedAt: Long,
        val codecShortName: String
    )

    private data class StructuralCatalogSnapshot(
        val structuralKeys: List<StructuralTrackKey>,
        val minTrackDurationSec: Int,
        val excludedFolders: Set<String>,
        val availableFolders: List<String>,
        val allAlbums: List<AlbumSummary>,
        val allArtists: List<ArtistSummary>,
        val allFolders: List<FolderSummary>,
        val allGenres: List<GenreSummary>,
        val folderTreeRoot: FolderTreeNode,
        val totalDurationMs: Long,
        val totalSizeBytes: Long
    )

    private data class BaseSlicesSnapshot(
        val rawTracks: List<AudioTrack>,
        val minTrackDurationSec: Int,
        val excludedFolders: Set<String>,
        val filteredTracksBase: List<AudioTrack>,
        val recentlyPlayed: List<AudioTrack>,
        val favorites: List<AudioTrack>,
        val mostPlayed: List<AudioTrack>,
        val recentlyAdded: List<AudioTrack>,
        val losslessVault: List<AudioTrack>,
        val unplayedGems: List<AudioTrack>
    )

    private data class InsightsSnapshot(
        val insightsKeys: List<InsightsTrackKey>,
        val dailyStats: List<DailyListeningStatEntity>,
        val insights: ListeningInsights
    )

    private val lock = Any()
    private var structuralSnapshot: StructuralCatalogSnapshot? = null
    private var baseSlicesSnapshot: BaseSlicesSnapshot? = null
    private var insightsSnapshot: InsightsSnapshot? = null

    @Volatile
    var catalogProjectionComputations: Int = 0
        private set

    @Volatile
    var structuralGroupingComputations: Int = 0
        private set

    @Volatile
    var insightsComputations: Int = 0
        private set

    internal fun getOrComputeCatalogAndInsights(
        rawTracks: List<AudioTrack>,
        minTrackDurationSec: Int,
        excludedFolders: Set<String>,
        dailyStats: List<DailyListeningStatEntity>
    ): Pair<CachedCatalogResult, ListeningInsights> = synchronized(lock) {
        val currentSlices = baseSlicesSnapshot
        val resolvedSlices = if (
            currentSlices != null &&
            (currentSlices.rawTracks === rawTracks || currentSlices.rawTracks == rawTracks) &&
            currentSlices.minTrackDurationSec == minTrackDurationSec &&
            currentSlices.excludedFolders == excludedFolders
        ) {
            currentSlices
        } else {
            catalogProjectionComputations++
            val minDurationMs = minTrackDurationSec * 1000L
            val tracks = rawTracks.filter { track ->
                !excludedFolders.contains(track.folderName) &&
                    (minDurationMs <= 0L || track.durationMs >= minDurationMs)
            }

            BaseSlicesSnapshot(
                rawTracks = rawTracks,
                minTrackDurationSec = minTrackDurationSec,
                excludedFolders = excludedFolders,
                filteredTracksBase = tracks,
                recentlyPlayed = tracks
                    .filter { it.lastPlayedAt > 0L }
                    .sortedByDescending { it.lastPlayedAt }
                    .take(15),
                favorites = tracks.filter { it.isFavorite },
                mostPlayed = tracks.filter { it.playCount > 0 }.sortedByDescending { it.playCount }.take(25),
                recentlyAdded = tracks.sortedByDescending { it.dateAddedSec }.take(25),
                losslessVault = tracks
                    .filter { it.isLossless || (it.bitrateKbps ?: 0) >= 320 }
                    .sortedByDescending { it.bitrateKbps ?: 0 }
                    .take(30),
                unplayedGems = tracks
                    .filter { it.playCount == 0 }
                    .sortedByDescending { it.dateAddedSec }
                    .take(25)
            ).also { baseSlicesSnapshot = it }
        }

        val tracks = resolvedSlices.filteredTracksBase
        val structuralKeys = tracks.map {
            StructuralTrackKey(
                id = it.id,
                title = it.title,
                artist = it.artist,
                album = it.album,
                genre = it.genre,
                year = it.year,
                folderName = it.folderName,
                relativeFolderPath = it.relativeFolderPath,
                albumArtUri = it.albumArtUri,
                durationMs = it.durationMs,
                sizeBytes = it.sizeBytes
            )
        }
        val currentStructural = structuralSnapshot
        val resolvedStructural = if (
            currentStructural != null &&
            currentStructural.minTrackDurationSec == minTrackDurationSec &&
            currentStructural.excludedFolders == excludedFolders &&
            currentStructural.structuralKeys == structuralKeys
        ) {
            currentStructural
        } else {
            structuralGroupingComputations++
            val availableFolders = rawTracks.map { it.folderName }
                .distinct()
                .sortedBy { it.lowercase() }

            val allAlbums = tracks
                .groupBy { "${it.album}||${it.artist}" }
                .map { (key, list) ->
                    val first = list.first()
                    AlbumSummary(
                        key = key,
                        title = first.album,
                        artist = first.artist,
                        albumArtUri = list.firstNotNullOfOrNull { it.albumArtUri },
                        trackCount = list.size,
                        totalDurationMs = list.sumOf { it.durationMs },
                        year = list.mapNotNull { it.year.takeIf { y -> y > 0 } }.maxOrNull() ?: 0
                    )
                }
                .sortedBy { it.title.lowercase() }

            val allArtists = tracks
                .groupBy { it.artist }
                .map { (artistName, list) ->
                    ArtistSummary(
                        name = artistName,
                        trackCount = list.size,
                        albumCount = list.map { it.album }.distinct().size,
                        coverArtUri = list.firstNotNullOfOrNull { it.albumArtUri }
                    )
                }
                .sortedBy { it.name.lowercase() }

            val allFolders = tracks
                .groupBy { it.folderName }
                .map { (folderName, list) ->
                    FolderSummary(
                        name = folderName,
                        trackCount = list.size,
                        totalDurationMs = list.sumOf { it.durationMs }
                    )
                }
                .sortedBy { it.name.lowercase() }

            val allGenres = tracks
                .groupBy { it.genre.ifBlank { "Other / Unlabeled" } }
                .map { (genreName, list) ->
                    GenreSummary(
                        name = genreName,
                        trackCount = list.size,
                        totalDurationMs = list.sumOf { it.durationMs },
                        coverArtUri = list.firstNotNullOfOrNull { it.albumArtUri }
                    )
                }
                .sortedWith(
                    compareBy<GenreSummary> { it.name == "Other / Unlabeled" }
                        .thenBy { it.name.lowercase() }
                )

            val folderTreeRoot = FolderTreeBuilder.buildRoot(tracks)

            StructuralCatalogSnapshot(
                structuralKeys = structuralKeys,
                minTrackDurationSec = minTrackDurationSec,
                excludedFolders = excludedFolders,
                availableFolders = availableFolders,
                allAlbums = allAlbums,
                allArtists = allArtists,
                allFolders = allFolders,
                allGenres = allGenres,
                folderTreeRoot = folderTreeRoot,
                totalDurationMs = tracks.sumOf { it.durationMs },
                totalSizeBytes = tracks.sumOf { it.sizeBytes }
            ).also { structuralSnapshot = it }
        }

        val insightsKeys = tracks.map {
            InsightsTrackKey(
                id = it.id,
                artist = it.artist,
                durationMs = it.durationMs,
                playCount = it.playCount,
                lastPlayedAt = it.lastPlayedAt,
                codecShortName = it.codecShortName
            )
        }
        val currentInsights = insightsSnapshot
        val resolvedInsights = if (
            currentInsights != null &&
            currentInsights.insightsKeys == insightsKeys &&
            (currentInsights.dailyStats === dailyStats || currentInsights.dailyStats == dailyStats)
        ) {
            currentInsights.insights
        } else {
            insightsComputations++
            computeListeningInsights(tracks, dailyStats).also { computed ->
                insightsSnapshot = InsightsSnapshot(
                    insightsKeys = insightsKeys,
                    dailyStats = dailyStats,
                    insights = computed
                )
            }
        }

        CachedCatalogResult(
            availableFolders = resolvedStructural.availableFolders,
            tracks = tracks,
            recentlyPlayed = resolvedSlices.recentlyPlayed,
            favorites = resolvedSlices.favorites,
            mostPlayed = resolvedSlices.mostPlayed,
            recentlyAdded = resolvedSlices.recentlyAdded,
            losslessVault = resolvedSlices.losslessVault,
            unplayedGems = resolvedSlices.unplayedGems,
            allAlbums = resolvedStructural.allAlbums,
            allArtists = resolvedStructural.allArtists,
            allFolders = resolvedStructural.allFolders,
            allGenres = resolvedStructural.allGenres,
            folderTreeRoot = resolvedStructural.folderTreeRoot,
            totalDurationMs = resolvedStructural.totalDurationMs,
            totalSizeBytes = resolvedStructural.totalSizeBytes
        ) to resolvedInsights
    }
}
