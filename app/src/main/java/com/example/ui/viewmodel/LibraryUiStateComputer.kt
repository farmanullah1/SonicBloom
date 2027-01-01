package com.example.ui.viewmodel

import androidx.compose.runtime.Immutable
import com.example.data.local.DailyListeningStatEntity
import com.example.data.local.PlayerPreferences
import com.example.data.model.AlbumSummary
import com.example.data.model.AlbumTrimConfig
import com.example.data.model.AppFontPreset
import com.example.data.model.ArtistSummary
import com.example.data.model.ArtworkStageMode
import com.example.data.model.AudioTrack
import com.example.data.model.BackupExportBaseline
import com.example.data.model.BottomNavLabelMode
import com.example.data.model.BottomNavTabConfig
import com.example.data.model.BrowseTab
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.EqSnapshotSlot
import com.example.data.model.FolderSummary
import com.example.data.model.FolderTreeNode
import com.example.data.model.GenreSummary
import com.example.data.model.HomeCardDensity
import com.example.data.model.HomeSectionConfig
import com.example.data.model.ListeningInsights
import com.example.data.model.LyricsAlignment
import com.example.data.model.LyricsStylingConfig
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.MiniPlayerSwipeAction
import com.example.data.model.NightScheduleConfig
import com.example.data.model.PlaylistInfo
import com.example.data.model.RouteErgonomicsProfile
import com.example.data.model.SeekBarStyle
import com.example.data.model.SpatialSoundstagePreset
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePresetBundle
import com.example.data.model.AnimationSpeedPreset
import com.example.data.model.ArtworkBorderStyle
import com.example.data.model.ArtworkShadowDepth
import com.example.data.model.ArtworkTapAction
import com.example.data.model.BackgroundStyle
import com.example.data.model.BottomNavTabKey
import com.example.data.model.FontWeightBias
import com.example.data.model.HapticStrength
import com.example.data.model.NowPlayingLayoutPreset
import com.example.data.model.PlayIconStyle
import com.example.data.model.StudioProfileBundle
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackRowLayoutStyle
import com.example.data.model.TrackRowSwipeAction
import com.example.data.model.TrackSortOption
import com.example.data.model.TransportButtonShape
import com.example.data.model.VinylLabelStyle
import com.example.data.model.VinylSpinSpeed
import com.example.data.model.VisualizerStyle
import com.example.data.model.defaultBottomNavTabs
import com.example.data.model.defaultHomeLayout
import com.example.data.model.defaultVisibleNpActions
import com.example.data.model.defaultVisibleNpBadges
import com.example.data.model.defaultVisibleTrackRowBadges
import com.example.data.model.Phase26StudioConfig
import com.example.ui.theme.StudioLiveCustomizations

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
    val studioAccentPreset: StudioAccentPreset = StudioAccentPreset.AMBER,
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
    val miniPlayerStyle: MiniPlayerStyle = MiniPlayerStyle.GLASS_PILL,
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
    val customThemePresets: List<ThemePresetBundle> = emptyList(),
    val customPrimaryHex: String? = null,
    val customSecondaryHex: String? = null,
    val nightSchedule: NightScheduleConfig = NightScheduleConfig(),
    val collectionThemeOverrides: Map<String, String> = emptyMap(),
    val collectionThemeOverridesEnabled: Boolean = true,
    val perTrackAudioMemoryEnabled: Boolean = true,
    val perTrackAudioMemory: Map<String, com.example.data.model.TrackAudioMemory> = emptyMap(),
    val autoSwitchGenreEqEnabled: Boolean = false,
    val genreEqBindings: Map<String, String> = emptyMap(),
    val crossfeedEnabled: Boolean = false,
    val crossfeedStrength: Float = 0.35f,
    val nightCompressorEnabled: Boolean = false,
    val savedAbLoops: Map<String, List<com.example.data.model.SavedAbLoop>> = emptyMap(),
    val bookmarkNotes: Map<String, String> = emptyMap(),
    val albumTrims: Map<String, AlbumTrimConfig> = emptyMap(),
    val routeErgonomicsProfiles: Map<String, RouteErgonomicsProfile> = emptyMap(),
    val playlistOverrides: Map<Long, com.example.data.model.PlaylistPlaybackOverride> = emptyMap(),
    val trackLinerNotes: Map<String, String> = emptyMap(),
    val pinnedPlaylistIds: Set<Long> = emptySet(),
    val lastBackupTimestampMs: Long = 0L,
    val crossfadeCurvePreset: com.example.data.model.CrossfadeCurvePreset = com.example.data.model.CrossfadeCurvePreset.EQUAL_POWER,
    val fadeOnPauseEnabled: Boolean = true,
    val tubeWarmthStrength: Float = 0f,
    val roomAmbienceStrength: Float = 0f,
    val albumTags: Map<String, List<String>> = emptyMap(),
    val historyTimestamps: Map<String, Long> = emptyMap(),
    val silenceAwareTransitionsEnabled: Boolean = false,
    val loudnessMatchedEqAb: Boolean = true,
    val subBassMonoCutoffHz: Int = 0,
    val spatialSoundstagePreset: SpatialSoundstagePreset = SpatialSoundstagePreset.OFF,
    val tiltEqDb: Float = 0f,
    val volumeCapDb: Float = 0f,
    val stereoSwapChannels: Boolean = false,
    val phaseInvertEnabled: Boolean = false,
    val eqSnapshotSlotA: EqSnapshotSlot? = null,
    val eqSnapshotSlotB: EqSnapshotSlot? = null,
    val radioMoodLock: String? = null,
    val radioSkippedArtists: Set<String> = emptySet(),
    val backupExportBaseline: BackupExportBaseline? = null,
    // Phase 25 Deep Customizations
    val glassIntensity: Float = 0.78f,
    val cornerScale: Float = 1.0f,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.AURA,
    val ambientSoftness: Float = 0.55f,
    val fontWeightBias: FontWeightBias = FontWeightBias.REGULAR,
    val letterSpacingSp: Float = 0f,
    val vinylSpinSpeed: VinylSpinSpeed = VinylSpinSpeed.RPM_33,
    val vinylLabelStyle: VinylLabelStyle = VinylLabelStyle.ARTWORK,
    val artworkBorderStyle: ArtworkBorderStyle = ArtworkBorderStyle.GLASS_RIM,
    val artworkShadowDepth: ArtworkShadowDepth = ArtworkShadowDepth.ELEVATED,
    val artworkTiltParallaxEnabled: Boolean = true,
    val artworkTapAction: ArtworkTapAction = ArtworkTapAction.FULL_BLEED,
    val nowPlayingLayoutPreset: NowPlayingLayoutPreset = NowPlayingLayoutPreset.CLASSIC,
    val visibleNpBadges: Set<String> = defaultVisibleNpBadges(),
    val visibleNpActions: Set<String> = defaultVisibleNpActions(),
    val transportButtonShape: TransportButtonShape = TransportButtonShape.CIRCLE,
    val playIconStyle: PlayIconStyle = PlayIconStyle.FILLED,
    val trackRowLayoutStyle: TrackRowLayoutStyle = TrackRowLayoutStyle.DETAILED,
    val visibleTrackRowBadges: Set<String> = defaultVisibleTrackRowBadges(),
    val trackRowSwipeRightAction: TrackRowSwipeAction = TrackRowSwipeAction.PLAY_NEXT,
    val trackRowSwipeLeftAction: TrackRowSwipeAction = TrackRowSwipeAction.FAVORITE,
    val customGreetingName: String = "",
    val startupTabKey: String = BottomNavTabKey.HOME.name,
    val hapticStrength: HapticStrength = HapticStrength.MEDIUM,
    val animationSpeedPreset: AnimationSpeedPreset = AnimationSpeedPreset.NORMAL,
    val customStudioProfiles: List<StudioProfileBundle> = emptyList(),
    val activeStudioProfileName: String? = null,
    // Phase 26 Extended Deep Customizations
    val studioExt: Phase26StudioConfig = Phase26StudioConfig()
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
        customPrimaryHex = customPrimaryHex,
        customSecondaryHex = customSecondaryHex,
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

    fun toStudioLiveCustomizations(): StudioLiveCustomizations = StudioLiveCustomizations(
        glassIntensity = glassIntensity,
        cornerScale = cornerScale,
        backgroundStyle = backgroundStyle,
        ambientSoftness = ambientSoftness,
        fontWeightBias = fontWeightBias,
        letterSpacingSp = letterSpacingSp,
        vinylSpinSpeed = vinylSpinSpeed,
        vinylLabelStyle = vinylLabelStyle,
        artworkBorderStyle = artworkBorderStyle,
        artworkShadowDepth = artworkShadowDepth,
        artworkTiltParallaxEnabled = artworkTiltParallaxEnabled,
        artworkTapAction = artworkTapAction,
        nowPlayingLayoutPreset = nowPlayingLayoutPreset,
        visibleNpBadges = visibleNpBadges,
        visibleNpActions = visibleNpActions,
        transportButtonShape = transportButtonShape,
        playIconStyle = playIconStyle,
        trackRowLayoutStyle = trackRowLayoutStyle,
        visibleTrackRowBadges = visibleTrackRowBadges,
        trackRowSwipeRightAction = trackRowSwipeRightAction,
        trackRowSwipeLeftAction = trackRowSwipeLeftAction,
        customGreetingName = customGreetingName,
        startupTabKey = startupTabKey,
        hapticStrength = hapticStrength,
        animationSpeedPreset = animationSpeedPreset
    )

    fun toStudioProfileBundle(name: String): StudioProfileBundle = StudioProfileBundle(
        name = name,
        isBuiltIn = false,
        themeMode = themeMode,
        amoledBlackEnabled = amoledBlackEnabled,
        highContrastEnabled = highContrastEnabled,
        studioAccentPreset = studioAccentPreset,
        appFontPreset = appFontPreset,
        glassIntensity = glassIntensity,
        cornerScale = cornerScale,
        backgroundStyle = backgroundStyle,
        ambientSoftness = ambientSoftness,
        fontWeightBias = fontWeightBias,
        letterSpacingSp = letterSpacingSp,
        vinylSpinSpeed = vinylSpinSpeed,
        vinylLabelStyle = vinylLabelStyle,
        artworkBorderStyle = artworkBorderStyle,
        artworkShadowDepth = artworkShadowDepth,
        artworkTiltParallaxEnabled = artworkTiltParallaxEnabled,
        artworkTapAction = artworkTapAction,
        nowPlayingLayoutPreset = nowPlayingLayoutPreset,
        transportButtonShape = transportButtonShape,
        playIconStyle = playIconStyle,
        trackRowLayoutStyle = trackRowLayoutStyle,
        homeCardDensity = homeCardDensity,
        hapticStrength = hapticStrength,
        animationSpeedPreset = animationSpeedPreset
    ).sanitized()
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
        TrackSortOption.TITLE -> if (sortAscending) matched.sortedBy { it.title.lowercase() } else matched.sortedByDescending { it.title.lowercase() }
        TrackSortOption.ARTIST -> if (sortAscending) matched.sortedBy { it.artist.lowercase() } else matched.sortedByDescending { it.artist.lowercase() }
        TrackSortOption.DURATION -> if (sortAscending) matched.sortedBy { it.durationMs } else matched.sortedByDescending { it.durationMs }
        TrackSortOption.RECENT -> if (sortAscending) matched.sortedBy { it.dateAddedSec } else matched.sortedByDescending { it.dateAddedSec }
        TrackSortOption.PLAYS -> if (sortAscending) matched.sortedBy { it.playCount } else matched.sortedByDescending { it.playCount }
    }

    val bq = browseQuery.trim().lowercase()
    val albums = if (bq.isEmpty()) catalog.allAlbums else catalog.allAlbums.filter {
        it.title.lowercase().contains(bq) || it.artist.lowercase().contains(bq)
    }
    val artists = if (bq.isEmpty()) catalog.allArtists else catalog.allArtists.filter { it.name.lowercase().contains(bq) }
    val folders = if (bq.isEmpty()) catalog.allFolders else catalog.allFolders.filter { it.name.lowercase().contains(bq) }
    val genres = if (bq.isEmpty()) catalog.allGenres else catalog.allGenres.filter { it.name.lowercase().contains(bq) }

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
        customThemePresets = prefs.customThemePresets,
        customPrimaryHex = prefs.customPrimaryHex,
        customSecondaryHex = prefs.customSecondaryHex,
        nightSchedule = prefs.nightSchedule,
        collectionThemeOverrides = prefs.collectionThemeOverrides,
        collectionThemeOverridesEnabled = prefs.collectionThemeOverridesEnabled,
        perTrackAudioMemoryEnabled = prefs.perTrackAudioMemoryEnabled,
        perTrackAudioMemory = prefs.perTrackAudioMemory,
        autoSwitchGenreEqEnabled = prefs.autoSwitchGenreEqEnabled,
        genreEqBindings = prefs.genreEqBindings,
        crossfeedEnabled = prefs.crossfeedEnabled,
        crossfeedStrength = prefs.crossfeedStrength,
        nightCompressorEnabled = prefs.nightCompressorEnabled,
        savedAbLoops = prefs.savedAbLoops,
        bookmarkNotes = prefs.bookmarkNotes,
        albumTrims = prefs.albumTrims,
        routeErgonomicsProfiles = prefs.routeErgonomicsProfiles,
        playlistOverrides = prefs.playlistOverrides,
        trackLinerNotes = prefs.trackLinerNotes,
        pinnedPlaylistIds = prefs.pinnedPlaylistIds,
        lastBackupTimestampMs = prefs.lastBackupTimestampMs,
        crossfadeCurvePreset = prefs.crossfadeCurvePreset,
        fadeOnPauseEnabled = prefs.fadeOnPauseEnabled,
        tubeWarmthStrength = prefs.tubeWarmthStrength,
        roomAmbienceStrength = prefs.roomAmbienceStrength,
        albumTags = prefs.albumTags,
        historyTimestamps = prefs.historyTimestamps,
        silenceAwareTransitionsEnabled = prefs.silenceAwareTransitionsEnabled,
        loudnessMatchedEqAb = prefs.loudnessMatchedEqAb,
        subBassMonoCutoffHz = prefs.subBassMonoCutoffHz,
        spatialSoundstagePreset = prefs.spatialSoundstagePreset,
        tiltEqDb = prefs.tiltEqDb,
        volumeCapDb = prefs.volumeCapDb,
        stereoSwapChannels = prefs.stereoSwapChannels,
        phaseInvertEnabled = prefs.phaseInvertEnabled,
        eqSnapshotSlotA = prefs.eqSnapshotSlotA,
        eqSnapshotSlotB = prefs.eqSnapshotSlotB,
        radioMoodLock = prefs.radioMoodLock,
        radioSkippedArtists = prefs.radioSkippedArtists,
        backupExportBaseline = prefs.backupExportBaseline,
        glassIntensity = prefs.glassIntensity,
        cornerScale = prefs.cornerScale,
        backgroundStyle = prefs.backgroundStyle,
        ambientSoftness = prefs.ambientSoftness,
        fontWeightBias = prefs.fontWeightBias,
        letterSpacingSp = prefs.letterSpacingSp,
        vinylSpinSpeed = prefs.vinylSpinSpeed,
        vinylLabelStyle = prefs.vinylLabelStyle,
        artworkBorderStyle = prefs.artworkBorderStyle,
        artworkShadowDepth = prefs.artworkShadowDepth,
        artworkTiltParallaxEnabled = prefs.artworkTiltParallaxEnabled,
        artworkTapAction = prefs.artworkTapAction,
        nowPlayingLayoutPreset = prefs.nowPlayingLayoutPreset,
        visibleNpBadges = prefs.visibleNpBadges,
        visibleNpActions = prefs.visibleNpActions,
        transportButtonShape = prefs.transportButtonShape,
        playIconStyle = prefs.playIconStyle,
        trackRowLayoutStyle = prefs.trackRowLayoutStyle,
        visibleTrackRowBadges = prefs.visibleTrackRowBadges,
        trackRowSwipeRightAction = prefs.trackRowSwipeRightAction,
        trackRowSwipeLeftAction = prefs.trackRowSwipeLeftAction,
        customGreetingName = prefs.customGreetingName,
        startupTabKey = prefs.startupTabKey,
        hapticStrength = prefs.hapticStrength,
        animationSpeedPreset = prefs.animationSpeedPreset,
        customStudioProfiles = prefs.customStudioProfiles,
        activeStudioProfileName = prefs.activeStudioProfileName,
        studioExt = prefs.studioExt
    )
}
