package com.example.ui.viewmodel

import androidx.compose.runtime.Immutable
import com.example.data.local.DailyListeningStatEntity
import com.example.data.local.PlayerPreferences
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistPlayStat
import com.example.data.model.ArtistSummary
import com.example.data.model.AppFontPreset
import com.example.data.model.ArtworkStageMode
import com.example.data.model.AudioTrack
import com.example.data.model.BottomNavLabelMode
import com.example.data.model.BottomNavTabConfig
import com.example.data.model.BrowseTab
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.FolderSummary
import com.example.data.model.FolderTreeNode
import com.example.data.model.FormatStat
import com.example.data.model.GenreSummary
import com.example.data.model.GlobalSearchResults
import com.example.data.model.HomeCardDensity
import com.example.data.model.HomeSectionConfig
import com.example.data.model.ListeningInsights
import com.example.data.model.LyricsAlignment
import com.example.data.model.LyricsStylingConfig
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.MiniPlayerSwipeAction
import com.example.data.model.PlaylistInfo
import com.example.data.model.SeekBarStyle
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePresetBundle
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackSortOption
import com.example.data.model.VisualizerStyle
import com.example.data.model.defaultBottomNavTabs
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

@Immutable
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
    val homeLayoutConfig: List<HomeSectionConfig> = defaultHomeLayout(),
    val replayGainAlbumMode: Boolean = false,
    val autoSyncSidecarLrc: Boolean = false,
    val ambientGlowIntensity: Float = 1.0f,
    val btAutoSwitchToastEnabled: Boolean = true,
    val audioSetupTourCompleted: Boolean = false,
    // Studio Customizations
    val amoledBlackEnabled: Boolean = false,
    val highContrastEnabled: Boolean = false,
    val appFontPreset: AppFontPreset = AppFontPreset.STUDIO_SYNE,
    val uiTextScale: Float = 1.0f,
    val lyricsFontScale: Float = 1.0f,
    val lyricsAlignment: LyricsAlignment = LyricsAlignment.CENTER,
    val lyricsLineSpacingScale: Float = 1.0f,
    val lyricsFadeInactiveLines: Boolean = true,
    val seekBarStyle: SeekBarStyle = SeekBarStyle.WAVEFORM_BARS,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.OFF,
    val miniPlayerStyle: MiniPlayerStyle = MiniPlayerStyle.STANDARD,
    val miniPlayerShowProgress: Boolean = true,
    val miniPlayerShowFavorite: Boolean = true,
    val homeCardDensity: HomeCardDensity = HomeCardDensity.BALANCED,
    val bottomNavLabelMode: BottomNavLabelMode = BottomNavLabelMode.ALWAYS,
    val bottomNavTabsConfig: List<BottomNavTabConfig> = defaultBottomNavTabs(),
    val seekBackSeconds: Int = 10,
    val seekForwardSeconds: Int = 10,
    val miniPlayerSwipeAction: MiniPlayerSwipeAction = MiniPlayerSwipeAction.SKIP_TRACK,
    val nowPlayingArtworkSwipeEnabled: Boolean = true,
    val nowPlayingDoubleTapSeekEnabled: Boolean = true,
    val customThemePresets: List<ThemePresetBundle> = emptyList()
) {
    val hasActiveTrackFilters: Boolean
        get() = searchQuery.isNotBlank() || filterOption != TrackFilterOption.ALL

    val lyricsStyling: LyricsStylingConfig
        get() = LyricsStylingConfig(
            fontScale = lyricsFontScale,
            alignment = lyricsAlignment,
            lineSpacingScale = lyricsLineSpacingScale,
            fadeInactiveLines = lyricsFadeInactiveLines
        )

    fun toThemePresetBundle(name: String): ThemePresetBundle = ThemePresetBundle(
        name = name,
        isBuiltIn = false,
        themeMode = themeMode,
        useMaterialYou = useMaterialYou,
        studioAccentPreset = studioAccentPreset,
        amoledBlackEnabled = amoledBlackEnabled,
        highContrastEnabled = highContrastEnabled,
        reduceMotionEnabled = reduceMotionEnabled,
        ambientGlowIntensity = ambientGlowIntensity,
        appFontPreset = appFontPreset,
        uiTextScale = uiTextScale,
        lyricsFontScale = lyricsFontScale,
        lyricsAlignment = lyricsAlignment,
        lyricsLineSpacingScale = lyricsLineSpacingScale,
        lyricsFadeInactiveLines = lyricsFadeInactiveLines,
        seekBarStyle = seekBarStyle,
        visualizerStyle = visualizerStyle,
        miniPlayerStyle = miniPlayerStyle,
        miniPlayerShowProgress = miniPlayerShowProgress,
        miniPlayerShowFavorite = miniPlayerShowFavorite,
        homeCardDensity = homeCardDensity,
        bottomNavLabelMode = bottomNavLabelMode,
        bottomNavTabsConfig = bottomNavTabsConfig,
        seekBackSeconds = seekBackSeconds,
        seekForwardSeconds = seekForwardSeconds,
        miniPlayerSwipeAction = miniPlayerSwipeAction,
        nowPlayingArtworkSwipeEnabled = nowPlayingArtworkSwipeEnabled,
        nowPlayingDoubleTapSeekEnabled = nowPlayingDoubleTapSeekEnabled
    ).sanitized()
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
    dailyStats: List<DailyListeningStatEntity> = emptyList(),
    projectionCache: LibraryProjectionCache? = null
): LibraryUiState {
    val activeCache = projectionCache ?: LibraryProjectionCache()
    val (catalog, insights) = activeCache.getOrComputeCatalogAndInsights(
        rawTracks = rawTracks,
        minTrackDurationSec = prefs.minTrackDurationSec,
        excludedFolders = prefs.excludedFolders,
        dailyStats = dailyStats
    )
    val tracks = catalog.tracks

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

    val bq = browseQuery.trim().lowercase()
    val albums = if (bq.isEmpty()) {
        catalog.allAlbums
    } else {
        catalog.allAlbums.filter { it.title.lowercase().contains(bq) || it.artist.lowercase().contains(bq) }
    }
    val artists = if (bq.isEmpty()) {
        catalog.allArtists
    } else {
        catalog.allArtists.filter { it.name.lowercase().contains(bq) }
    }
    val folders = if (bq.isEmpty()) {
        catalog.allFolders
    } else {
        catalog.allFolders.filter { it.name.lowercase().contains(bq) }
    }
    val genres = if (bq.isEmpty()) {
        catalog.allGenres
    } else {
        catalog.allGenres.filter { it.name.lowercase().contains(bq) }
    }

    return LibraryUiState(
        allTracks = tracks,
        filteredTracks = sortedTracks,
        recentlyPlayed = catalog.recentlyPlayed,
        favoriteTracks = catalog.favorites,
        mostPlayedTracks = catalog.mostPlayed,
        recentlyAddedTracks = catalog.recentlyAdded,
        losslessVaultTracks = catalog.losslessVault,
        unplayedGemsTracks = catalog.unplayedGems,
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
        totalDurationMs = catalog.totalDurationMs,
        totalSizeBytes = catalog.totalSizeBytes,
        artCacheSizeBytes = artCacheSizeBytes,
        crossfadeSeconds = prefs.crossfadeSeconds,
        volumeNormalizationEnabled = prefs.volumeNormalizationEnabled,
        minTrackDurationSec = prefs.minTrackDurationSec,
        excludedFolders = prefs.excludedFolders,
        availableFolders = catalog.availableFolders,
        customSmartPlaylists = customSmartPlaylists,
        folderTreeRoot = catalog.folderTreeRoot,
        zeroGapAlbumMode = prefs.zeroGapAlbumMode,
        softResumeFadeIn = prefs.softResumeFadeIn,
        reduceMotionEnabled = prefs.reduceMotionEnabled,
        autoSwitchDeviceEq = prefs.autoSwitchDeviceEq,
        homeLayoutConfig = prefs.homeLayoutConfig,
        replayGainAlbumMode = prefs.replayGainAlbumMode,
        autoSyncSidecarLrc = prefs.autoSyncSidecarLrc,
        ambientGlowIntensity = prefs.ambientGlowIntensity,
        btAutoSwitchToastEnabled = prefs.btAutoSwitchToastEnabled,
        audioSetupTourCompleted = prefs.audioSetupTourCompleted,
        amoledBlackEnabled = prefs.amoledBlackEnabled,
        highContrastEnabled = prefs.highContrastEnabled,
        appFontPreset = prefs.appFontPreset,
        uiTextScale = prefs.uiTextScale,
        lyricsFontScale = prefs.lyricsFontScale,
        lyricsAlignment = prefs.lyricsAlignment,
        lyricsLineSpacingScale = prefs.lyricsLineSpacingScale,
        lyricsFadeInactiveLines = prefs.lyricsFadeInactiveLines,
        seekBarStyle = prefs.seekBarStyle,
        visualizerStyle = prefs.visualizerStyle,
        miniPlayerStyle = prefs.miniPlayerStyle,
        miniPlayerShowProgress = prefs.miniPlayerShowProgress,
        miniPlayerShowFavorite = prefs.miniPlayerShowFavorite,
        homeCardDensity = prefs.homeCardDensity,
        bottomNavLabelMode = prefs.bottomNavLabelMode,
        bottomNavTabsConfig = prefs.bottomNavTabsConfig,
        seekBackSeconds = prefs.seekBackSeconds,
        seekForwardSeconds = prefs.seekForwardSeconds,
        miniPlayerSwipeAction = prefs.miniPlayerSwipeAction,
        nowPlayingArtworkSwipeEnabled = prefs.nowPlayingArtworkSwipeEnabled,
        nowPlayingDoubleTapSeekEnabled = prefs.nowPlayingDoubleTapSeekEnabled,
        customThemePresets = prefs.customThemePresets
    )
}
