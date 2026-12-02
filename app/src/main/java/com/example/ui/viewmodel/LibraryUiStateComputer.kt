package com.example.ui.viewmodel

import com.example.data.local.DailyListeningStatEntity
import com.example.data.local.PlayerPreferences
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistPlayStat
import com.example.data.model.ArtistSummary
import com.example.data.model.ArtworkStageMode
import com.example.data.model.AudioTrack
import com.example.data.model.BrowseTab
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.FolderSummary
import com.example.data.model.FolderTreeNode
import com.example.data.model.FormatStat
import com.example.data.model.GenreSummary
import com.example.data.model.GlobalSearchResults
import com.example.data.model.HomeSectionConfig
import com.example.data.model.ListeningInsights
import com.example.data.model.PlaylistInfo
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackSortOption
import com.example.data.model.defaultHomeLayout
import com.example.ui.util.FolderTreeBuilder
import com.example.ui.util.ListeningAnalytics

sealed interface UiEvent {
    data class ShowMessage(
        val message: String,
        val actionLabel: String? = null,
        val isError: Boolean = false,
        val onAction: (() -> Unit)? = null
    ) : UiEvent
}

data class LibraryUiState(
    val allTracks: List<AudioTrack> = emptyList(),
    val filteredTracks: List<AudioTrack> = emptyList(),
    val recentlyPlayed: List<AudioTrack> = emptyList(),
    val favoriteTracks: List<AudioTrack> = emptyList(),
    val mostPlayedTracks: List<AudioTrack> = emptyList(),
    val recentlyAddedTracks: List<AudioTrack> = emptyList(),
    val losslessVaultTracks: List<AudioTrack> = emptyList(),
    val unplayedGemsTracks: List<AudioTrack> = emptyList(),
    val albums: List<AlbumSummary> = emptyList(),
    val artists: List<ArtistSummary> = emptyList(),
    val folders: List<FolderSummary> = emptyList(),
    val genres: List<GenreSummary> = emptyList(),
    val playlists: List<PlaylistInfo> = emptyList(),
    val insights: ListeningInsights = ListeningInsights(),
    val searchQuery: String = "",
    val browseSearchQuery: String = "",
    val filterOption: TrackFilterOption = TrackFilterOption.ALL,
    val sortOption: TrackSortOption = TrackSortOption.TITLE,
    val sortAscending: Boolean = true,
    val browseTab: BrowseTab = BrowseTab.ALBUMS,
    val isScanning: Boolean = false,
    val isPreIndexingWaveforms: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val hasCompletedInitialScan: Boolean = false,
    val libraryError: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useMaterialYou: Boolean = false,
    val studioAccentPreset: StudioAccentPreset = StudioAccentPreset.CORAL,
    val bluetoothAutoPlayEnabled: Boolean = false,
    val keepScreenOnNowPlaying: Boolean = false,
    val artworkStageMode: ArtworkStageMode = ArtworkStageMode.COVER,
    val shakeToSkipEnabled: Boolean = false,
    val recentSearchQueries: List<String> = emptyList(),
    val totalDurationMs: Long = 0L,
    val totalSizeBytes: Long = 0L,
    val artCacheSizeBytes: Long = 0L,
    val crossfadeSeconds: Int = 0,
    val volumeNormalizationEnabled: Boolean = false,
    val minTrackDurationSec: Int = 0,
    val excludedFolders: Set<String> = emptySet(),
    val availableFolders: List<String> = emptyList(),
    val customSmartPlaylists: List<CustomSmartPlaylist> = emptyList(),
    val folderTreeRoot: FolderTreeNode = FolderTreeNode("Library", "", 0, 0, emptyList(), emptyList()),
    val zeroGapAlbumMode: Boolean = true,
    val softResumeFadeIn: Boolean = true,
    val reduceMotionEnabled: Boolean = false,
    val autoSwitchDeviceEq: Boolean = true,
    val homeLayoutConfig: List<HomeSectionConfig> = defaultHomeLayout()
) {
    val hasActiveTrackFilters: Boolean
        get() = searchQuery.isNotBlank() || filterOption != TrackFilterOption.ALL
}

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

internal fun computeLibraryUiState(
    rawTracks: List<AudioTrack>,
    playlists: List<PlaylistInfo>,
    isScanning: Boolean,
    isPreIndexingWaveforms: Boolean = false,
    query: String,
    browseQuery: String,
    filterOption: TrackFilterOption,
    sortOption: TrackSortOption,
    sortAscending: Boolean,
    browseTab: BrowseTab,
    hasPerm: Boolean,
    hasCompletedInitialScan: Boolean = false,
    libError: String?,
    themeMode: ThemeMode,
    artCacheSizeBytes: Long,
    prefs: PlayerPreferences,
    customSmartPlaylists: List<CustomSmartPlaylist> = emptyList(),
    dailyStats: List<DailyListeningStatEntity> = emptyList()
): LibraryUiState {
    val availableFolders = rawTracks.map { it.folderName }
        .distinct()
        .sortedBy { it.lowercase() }

    val minDurationMs = prefs.minTrackDurationSec * 1000L
    val tracks = rawTracks.filter { track ->
        !prefs.excludedFolders.contains(track.folderName) &&
            (minDurationMs <= 0L || track.durationMs >= minDurationMs)
    }

    val filteredByType = when (filterOption) {
        TrackFilterOption.ALL -> tracks
        TrackFilterOption.FAVORITES -> tracks.filter { it.isFavorite }
        TrackFilterOption.MP3 -> tracks.filter { it.isMp3 }
        TrackFilterOption.LOSSLESS -> tracks.filter { it.isLossless }
        TrackFilterOption.IMPORTED -> tracks.filter { it.isImported }
    }

    val trimmed = query.trim().lowercase()
    val matched = if (trimmed.isEmpty()) {
        filteredByType
    } else {
        filteredByType.filter { track ->
            track.title.lowercase().contains(trimmed) ||
                track.artist.lowercase().contains(trimmed) ||
                track.album.lowercase().contains(trimmed) ||
                track.folderName.lowercase().contains(trimmed)
        }
    }

    val sortedTracks = when (sortOption) {
        TrackSortOption.TITLE -> if (sortAscending) {
            matched.sortedBy { it.title.lowercase() }
        } else {
            matched.sortedByDescending { it.title.lowercase() }
        }
        TrackSortOption.ARTIST -> if (sortAscending) {
            matched.sortedBy { it.artist.lowercase() }
        } else {
            matched.sortedByDescending { it.artist.lowercase() }
        }
        TrackSortOption.DURATION -> if (sortAscending) {
            matched.sortedBy { it.durationMs }
        } else {
            matched.sortedByDescending { it.durationMs }
        }
        TrackSortOption.RECENT -> if (sortAscending) {
            matched.sortedBy { it.dateAddedSec }
        } else {
            matched.sortedByDescending { it.dateAddedSec }
        }
        TrackSortOption.PLAYS -> if (sortAscending) {
            matched.sortedBy { it.playCount }
        } else {
            matched.sortedByDescending { it.playCount }
        }
    }

    val recentlyPlayed = tracks
        .filter { it.lastPlayedAt > 0L }
        .sortedByDescending { it.lastPlayedAt }
        .take(15)

    val favorites = tracks.filter { it.isFavorite }
    val mostPlayed = tracks.filter { it.playCount > 0 }.sortedByDescending { it.playCount }.take(25)
    val recentlyAdded = tracks.sortedByDescending { it.dateAddedSec }.take(25)
    val losslessVault = tracks
        .filter { it.isLossless || (it.bitrateKbps ?: 0) >= 320 }
        .sortedByDescending { it.bitrateKbps ?: 0 }
        .take(30)
    val unplayedGems = tracks
        .filter { it.playCount == 0 }
        .sortedByDescending { it.dateAddedSec }
        .take(25)

    val bq = browseQuery.trim().lowercase()
    val albums = tracks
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
        .filter { bq.isEmpty() || it.title.lowercase().contains(bq) || it.artist.lowercase().contains(bq) }
        .sortedBy { it.title.lowercase() }

    val artists = tracks
        .groupBy { it.artist }
        .map { (artistName, list) ->
            ArtistSummary(
                name = artistName,
                trackCount = list.size,
                albumCount = list.map { it.album }.distinct().size,
                coverArtUri = list.firstNotNullOfOrNull { it.albumArtUri }
            )
        }
        .filter { bq.isEmpty() || it.name.lowercase().contains(bq) }
        .sortedBy { it.name.lowercase() }

    val folders = tracks
        .groupBy { it.folderName }
        .map { (folderName, list) ->
            FolderSummary(
                name = folderName,
                trackCount = list.size,
                totalDurationMs = list.sumOf { it.durationMs }
            )
        }
        .filter { bq.isEmpty() || it.name.lowercase().contains(bq) }
        .sortedBy { it.name.lowercase() }

    val genres = tracks
        .groupBy { it.genre.ifBlank { "Other / Unlabeled" } }
        .map { (genreName, list) ->
            GenreSummary(
                name = genreName,
                trackCount = list.size,
                totalDurationMs = list.sumOf { it.durationMs },
                coverArtUri = list.firstNotNullOfOrNull { it.albumArtUri }
            )
        }
        .filter { bq.isEmpty() || it.name.lowercase().contains(bq) }
        .sortedWith(
            compareBy<GenreSummary> { it.name == "Other / Unlabeled" }
                .thenBy { it.name.lowercase() }
        )

    val insights = computeListeningInsights(tracks, dailyStats)
    val folderTreeRoot = FolderTreeBuilder.buildRoot(tracks)

    return LibraryUiState(
        allTracks = tracks,
        filteredTracks = sortedTracks,
        recentlyPlayed = recentlyPlayed,
        favoriteTracks = favorites,
        mostPlayedTracks = mostPlayed,
        recentlyAddedTracks = recentlyAdded,
        losslessVaultTracks = losslessVault,
        unplayedGemsTracks = unplayedGems,
        albums = albums,
        artists = artists,
        folders = folders,
        genres = genres,
        playlists = playlists,
        insights = insights,
        searchQuery = query,
        browseSearchQuery = browseQuery,
        filterOption = filterOption,
        sortOption = sortOption,
        sortAscending = sortAscending,
        browseTab = browseTab,
        isScanning = isScanning,
        isPreIndexingWaveforms = isPreIndexingWaveforms,
        hasAudioPermission = hasPerm,
        hasCompletedInitialScan = hasCompletedInitialScan,
        libraryError = libError,
        themeMode = themeMode,
        useMaterialYou = prefs.useMaterialYou,
        studioAccentPreset = prefs.studioAccentPreset,
        bluetoothAutoPlayEnabled = prefs.bluetoothAutoPlayEnabled,
        keepScreenOnNowPlaying = prefs.keepScreenOnNowPlaying,
        artworkStageMode = prefs.artworkStageMode,
        shakeToSkipEnabled = prefs.shakeToSkipEnabled,
        recentSearchQueries = prefs.recentSearchQueries,
        totalDurationMs = tracks.sumOf { it.durationMs },
        totalSizeBytes = tracks.sumOf { it.sizeBytes },
        artCacheSizeBytes = artCacheSizeBytes,
        crossfadeSeconds = prefs.crossfadeSeconds,
        volumeNormalizationEnabled = prefs.volumeNormalizationEnabled,
        minTrackDurationSec = prefs.minTrackDurationSec,
        excludedFolders = prefs.excludedFolders,
        availableFolders = availableFolders,
        customSmartPlaylists = customSmartPlaylists,
        folderTreeRoot = folderTreeRoot,
        zeroGapAlbumMode = prefs.zeroGapAlbumMode,
        softResumeFadeIn = prefs.softResumeFadeIn,
        reduceMotionEnabled = prefs.reduceMotionEnabled,
        autoSwitchDeviceEq = prefs.autoSwitchDeviceEq,
        homeLayoutConfig = prefs.homeLayoutConfig
    )
}
