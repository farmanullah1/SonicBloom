package com.example.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.BottomNavTabKey
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.SmartPlaylistType
import com.example.playback.PlaybackHeaderState
import com.example.ui.navigation.AlbumDetailRoute
import com.example.ui.navigation.ArtistDetailRoute
import com.example.ui.navigation.BrowseRoute
import com.example.ui.navigation.CustomSmartPlaylistDetailRoute
import com.example.ui.navigation.FolderDetailRoute
import com.example.ui.navigation.GenreDetailRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.PlaylistDetailRoute
import com.example.ui.navigation.PlaylistsRoute
import com.example.ui.navigation.TracksRoute
import com.example.ui.screens.BrowseScreen
import com.example.ui.screens.CollectionDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.TracksScreen
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.SonicBloomViewModel

@Composable
internal fun SonicBloomNavGraph(
    navController: NavHostController,
    viewModel: SonicBloomViewModel,
    libraryState: LibraryUiState,
    playbackHeaderState: PlaybackHeaderState,
    selectedTrackIds: Set<String>,
    launchers: SonicBloomLaunchers,
    onNavigateTopLevel: (Any) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenDriveMode: () -> Unit,
    onOpenGlobalSearch: () -> Unit,
    onOpenCustomizeHome: () -> Unit,
    onOpenTrackSheet: (AudioTrack, Long?) -> Unit,
    onOpenBatchAddPlaylistDialog: () -> Unit,
    onOpenBatchTagPool: (List<AudioTrack>) -> Unit,
    onOpenBatchPickerPlaylist: (Long) -> Unit,
    onCreateSmartMix: () -> Unit,
    onEditSmartMix: (CustomSmartPlaylist) -> Unit,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = LocalReduceMotion.current,
    bottomOverlayPadding: Dp = 0.dp,
    onInspectSignalChain: ((AudioTrack) -> Unit)? = null,
    startupTabKey: String = BottomNavTabKey.HOME.name
) {
    val startDestination = remember {
        when (BottomNavTabKey.entries.find { it.name.equals(startupTabKey, ignoreCase = true) }) {
            BottomNavTabKey.TRACKS -> TracksRoute
            BottomNavTabKey.BROWSE -> BrowseRoute
            BottomNavTabKey.PLAYLISTS -> PlaylistsRoute
            else -> HomeRoute
        }
    }
    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            if (reduceMotion) EnterTransition.None else fadeIn(tween(220))
        },
        exitTransition = {
            if (reduceMotion) ExitTransition.None else fadeOut(tween(180))
        },
        modifier = modifier
    ) {
        composable<HomeRoute> {
            val trackAnnotations by viewModel.trackAnnotations.collectAsStateWithLifecycle()
            val dynamicColors by viewModel.dynamicColors.collectAsStateWithLifecycle()
            HomeScreen(
                libraryState = libraryState,
                trackAnnotations = trackAnnotations,
                currentTrackId = playbackHeaderState.currentTrack?.id,
                isPlaying = playbackHeaderState.isPlaying,
                sleepTimer = playbackHeaderState.sleepTimer,
                onCycleTheme = viewModel::cycleThemeMode,
                onOpenSettings = onOpenSettings,
                onRequestAudioPermission = launchers.launchPermission,
                onOpenAppSettings = launchers.openAppSettings,
                onImportAudioFiles = launchers.launchImport,
                onRescanLibrary = { viewModel.rescanLibrary(showFeedback = true) },
                onDismissError = viewModel::dismissLibraryError,
                onShuffleAll = viewModel::shuffleAll,
                onOpenEqualizer = onOpenEqualizer,
                onOpenSleepTimer = onOpenSleepTimer,
                onPlayTracks = viewModel::playTracks,
                onToggleFavorite = viewModel::toggleFavorite,
                onTrackMoreClick = { track -> onOpenTrackSheet(track, null) },
                onOpenFolder = { folder -> navController.navigate(FolderDetailRoute(folder)) },
                onNavigateToTracks = { onNavigateTopLevel(TracksRoute) },
                onOpenSmartPlaylist = { smartType ->
                    navController.navigate(PlaylistDetailRoute(smartType = smartType))
                },
                onSwipeQueueNext = viewModel::playNext,
                onOpenInsights = onOpenInsights,
                onOpenDriveMode = onOpenDriveMode,
                onOpenGlobalSearch = onOpenGlobalSearch,
                currentTrack = playbackHeaderState.currentTrack,
                dynamicColors = dynamicColors,
                onResumeQuickTrack = { track ->
                    if (playbackHeaderState.currentTrack?.id == track.id) {
                        if (!playbackHeaderState.isPlaying) viewModel.togglePlayPause()
                        onOpenNowPlaying()
                    } else {
                        viewModel.playTracks(listOf(track), 0)
                    }
                },
                onOpenCustomizeHome = onOpenCustomizeHome,
                onImportAudioFolder = launchers.launchImportFolder,
                onResetMinDuration = { viewModel.setMinTrackDurationSec(0) },
                onClearExcludedFolders = viewModel::clearExcludedFolders,
                bottomOverlayPadding = bottomOverlayPadding,
                quickResumePosition = {
                    val mini by viewModel.miniPlayerState.collectAsStateWithLifecycle()
                    mini.positionMs
                },
                onInspectSignalChain = onInspectSignalChain
            )
        }

        composable<TracksRoute> {
            val selectedAlbumMoodTag by viewModel.selectedAlbumMoodTag.collectAsStateWithLifecycle()
            TracksScreen(
                libraryState = libraryState,
                currentTrackId = playbackHeaderState.currentTrack?.id,
                isPlaying = playbackHeaderState.isPlaying,
                onCycleTheme = viewModel::cycleThemeMode,
                onOpenSettings = onOpenSettings,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onFilterOptionChange = viewModel::updateFilterOption,
                onSortOptionChange = viewModel::updateSortOption,
                onToggleSortDirection = viewModel::toggleSortDirection,
                onClearFilters = viewModel::clearTrackFilters,
                onRescanLibrary = { viewModel.rescanLibrary(showFeedback = true) },
                onDismissError = viewModel::dismissLibraryError,
                onImportAudioFiles = launchers.launchImport,
                onRequestAudioPermission = launchers.launchPermission,
                onPlayTracks = viewModel::playTracks,
                onToggleFavorite = viewModel::toggleFavorite,
                onTrackMoreClick = { track -> onOpenTrackSheet(track, null) },
                selectedTrackIds = selectedTrackIds,
                onToggleSelectTrack = viewModel::toggleTrackSelection,
                onSelectAllTracks = viewModel::selectAllTracks,
                onClearSelection = viewModel::clearTrackSelection,
                onBatchPlayNext = viewModel::batchPlayNext,
                onBatchAddToQueue = viewModel::batchAddToQueue,
                onBatchOpenPlaylistPicker = onOpenBatchAddPlaylistDialog,
                onSwipeQueueNext = viewModel::playNext,
                onSwipeToggleFavorite = viewModel::toggleFavorite,
                onOpenGlobalSearch = onOpenGlobalSearch,
                onBatchEditTags = onOpenBatchTagPool,
                onImportAudioFolder = launchers.launchImportFolder,
                onResetMinDuration = { viewModel.setMinTrackDurationSec(0) },
                onClearExcludedFolders = viewModel::clearExcludedFolders,
                bottomOverlayPadding = bottomOverlayPadding,
                onInspectSignalChain = onInspectSignalChain,
                selectedAlbumMoodTag = selectedAlbumMoodTag,
                onSelectAlbumMoodTag = viewModel::setSelectedAlbumMoodTag
            )
        }

        composable<BrowseRoute> {
            val selectedAlbumMoodTag by viewModel.selectedAlbumMoodTag.collectAsStateWithLifecycle()
            BrowseScreen(
                libraryState = libraryState,
                onCycleTheme = viewModel::cycleThemeMode,
                onOpenSettings = onOpenSettings,
                onBrowseSearchChange = viewModel::updateBrowseSearchQuery,
                onSelectTab = viewModel::updateBrowseTab,
                onOpenAlbum = { albumKey -> navController.navigate(AlbumDetailRoute(albumKey)) },
                onOpenArtist = { artistName -> navController.navigate(ArtistDetailRoute(artistName)) },
                onOpenFolder = { folderName -> navController.navigate(FolderDetailRoute(folderName)) },
                onOpenGenre = { genreName -> navController.navigate(GenreDetailRoute(genreName)) },
                currentTrackId = playbackHeaderState.currentTrack?.id,
                isPlaying = playbackHeaderState.isPlaying,
                onPlayTracks = viewModel::playTracks,
                onToggleFavorite = viewModel::toggleFavorite,
                onTrackMoreClick = onOpenTrackSheet,
                onSwipeQueueNext = viewModel::playNext,
                selectedTrackIds = selectedTrackIds,
                onToggleSelectTrack = viewModel::toggleTrackSelection,
                onSelectAllTracks = viewModel::selectAllTracks,
                onClearSelection = viewModel::clearTrackSelection,
                onBatchPlayNext = viewModel::batchPlayNext,
                onBatchAddToQueue = viewModel::batchAddToQueue,
                onBatchOpenPlaylistPicker = onOpenBatchAddPlaylistDialog,
                onOpenGlobalSearch = onOpenGlobalSearch,
                onBatchEditTags = onOpenBatchTagPool,
                onOpenFolderPath = { name, relPath ->
                    navController.navigate(FolderDetailRoute(folderName = name, relativePath = relPath))
                },
                onResetMinDuration = { viewModel.setMinTrackDurationSec(0) },
                onClearExcludedFolders = viewModel::clearExcludedFolders,
                bottomOverlayPadding = bottomOverlayPadding,
                selectedAlbumMoodTag = selectedAlbumMoodTag,
                onSelectAlbumMoodTag = viewModel::setSelectedAlbumMoodTag
            )
        }

        composable<PlaylistsRoute> {
            val trackAnnotations by viewModel.trackAnnotations.collectAsStateWithLifecycle()
            PlaylistsScreen(
                libraryState = libraryState,
                trackAnnotations = trackAnnotations,
                onCycleTheme = viewModel::cycleThemeMode,
                onOpenSettings = onOpenSettings,
                onOpenSmartPlaylist = { smartType ->
                    navController.navigate(PlaylistDetailRoute(smartType = smartType))
                },
                onOpenPlaylist = { playlistId ->
                    navController.navigate(PlaylistDetailRoute(playlistId = playlistId))
                },
                isDuplicatePlaylistName = viewModel::isPlaylistNameDuplicate,
                onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                onRenamePlaylist = viewModel::renamePlaylist,
                onDeletePlaylist = viewModel::deletePlaylist,
                onClonePlaylist = { playlistId ->
                    viewModel.clonePlaylist(playlistId) { newId ->
                        navController.navigate(PlaylistDetailRoute(playlistId = newId))
                    }
                },
                onClearHistoryTimeline = viewModel::clearHistoryTimeline,
                currentTrackId = playbackHeaderState.currentTrack?.id,
                isPlaying = playbackHeaderState.isPlaying,
                onOpenBatchTrackPicker = onOpenBatchPickerPlaylist,
                onPlayTracks = viewModel::playTracks,
                onToggleFavorite = viewModel::toggleFavorite,
                onTrackMoreClick = onOpenTrackSheet,
                onSwipeQueueNext = viewModel::playNext,
                onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                onReorderPlaylistTracks = viewModel::reorderPlaylistTracks,
                selectedTrackIds = selectedTrackIds,
                onToggleSelectTrack = viewModel::toggleTrackSelection,
                onSelectAllTracks = viewModel::selectAllTracks,
                onClearSelection = viewModel::clearTrackSelection,
                onBatchPlayNext = viewModel::batchPlayNext,
                onBatchAddToQueue = viewModel::batchAddToQueue,
                onBatchOpenPlaylistPicker = onOpenBatchAddPlaylistDialog,
                onBatchRemoveFromPlaylist = viewModel::batchRemoveFromPlaylist,
                onImportM3uClick = launchers.launchM3uImport,
                onExportPlaylistM3u = { playlist ->
                    val tracks = viewModel.getTracksForPlaylist(playlist.id)
                    launchers.launchM3uExport(playlist.name, tracks)
                },
                onOpenGlobalSearch = onOpenGlobalSearch,
                onBatchEditTags = onOpenBatchTagPool,
                onCreateSmartMix = onCreateSmartMix,
                onEditSmartMix = onEditSmartMix,
                onOpenCustomSmartPlaylist = { smartId ->
                    navController.navigate(CustomSmartPlaylistDetailRoute(smartId))
                },
                onDeduplicatePlaylist = viewModel::deduplicatePlaylist,
                onSmartSortPlaylist = viewModel::smartSortPlaylist,
                onCreateSmartMixTemplate = viewModel::createSmartMixFromTemplate,
                onBulkExportPlaylists = viewModel::exportAllPlaylistsZip,
                onTogglePinPlaylist = viewModel::togglePinnedPlaylist,
                bottomOverlayPadding = bottomOverlayPadding
            )
        }

        composable<AlbumDetailRoute> { entry ->
            val route = entry.toRoute<AlbumDetailRoute>()
            val tracks = viewModel.getTracksForAlbum(route.albumKey)
            val album = libraryState.albums.find { it.key == route.albumKey }
            CollectionDetailScreen(
                title = album?.title ?: "Album",
                subtitle = album?.artist ?: "Unknown Artist",
                coverArtUri = album?.albumArtUri,
                tracks = tracks,
                currentTrackId = playbackHeaderState.currentTrack?.id,
                isPlaying = playbackHeaderState.isPlaying,
                onNavigateBack = { navController.popBackStack() },
                onPlayTracks = viewModel::playTracks,
                onToggleFavorite = viewModel::toggleFavorite,
                onTrackMoreClick = onOpenTrackSheet,
                selectedTrackIds = selectedTrackIds,
                onToggleSelectTrack = viewModel::toggleTrackSelection,
                onSelectAllTracks = viewModel::selectAllTracks,
                onClearSelection = viewModel::clearTrackSelection,
                onBatchPlayNext = viewModel::batchPlayNext,
                onBatchAddToQueue = viewModel::batchAddToQueue,
                onBatchOpenPlaylistPicker = onOpenBatchAddPlaylistDialog,
                onSwipeQueueNext = viewModel::playNext,
                onSwipeToggleFavorite = viewModel::toggleFavorite,
                albumYear = album?.year ?: 0,
                showTrackNumbers = true,
                onBatchEditTags = onOpenBatchTagPool,
                bottomOverlayPadding = bottomOverlayPadding,
                themeOverridePresetName = album?.let {
                    libraryState.collectionThemeOverrides[
                        com.example.data.model.collectionThemeKeyForAlbum(it.title, it.artist)
                    ]
                },
                availableThemePresets = com.example.data.model.ThemePresetBundle.builtInPresets + libraryState.customThemePresets,
                onSelectThemeOverride = if (album != null) {
                    val key = com.example.data.model.collectionThemeKeyForAlbum(album.title, album.artist);
                    { presetName -> viewModel.setCollectionThemeOverride(key, presetName) }
                } else {
                    null
                },
                onInspectSignalChain = onInspectSignalChain,
                albumTags = libraryState.albumTags[route.albumKey].orEmpty(),
                onToggleAlbumTag = { tag ->
                    val current = libraryState.albumTags[route.albumKey].orEmpty()
                    val exists = current.any { it.equals(tag, ignoreCase = true) }
                    val updated = if (exists) {
                        current.filterNot { it.equals(tag, ignoreCase = true) }
                    } else {
                        current + tag
                    }
                    viewModel.setAlbumTags(route.albumKey, updated)
                }
            )
        }

        composable<ArtistDetailRoute> { entry ->
            val route = entry.toRoute<ArtistDetailRoute>()
            val tracks = viewModel.getTracksForArtist(route.artistName)
            CollectionDetailScreen(
                title = route.artistName,
                subtitle = "Artist Collection",
                coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                tracks = tracks,
                currentTrackId = playbackHeaderState.currentTrack?.id,
                isPlaying = playbackHeaderState.isPlaying,
                onNavigateBack = { navController.popBackStack() },
                onPlayTracks = viewModel::playTracks,
                onToggleFavorite = viewModel::toggleFavorite,
                onTrackMoreClick = onOpenTrackSheet,
                selectedTrackIds = selectedTrackIds,
                onToggleSelectTrack = viewModel::toggleTrackSelection,
                onSelectAllTracks = viewModel::selectAllTracks,
                onClearSelection = viewModel::clearTrackSelection,
                onBatchPlayNext = viewModel::batchPlayNext,
                onBatchAddToQueue = viewModel::batchAddToQueue,
                onBatchOpenPlaylistPicker = onOpenBatchAddPlaylistDialog,
                onSwipeQueueNext = viewModel::playNext,
                onSwipeToggleFavorite = viewModel::toggleFavorite,
                onBatchEditTags = onOpenBatchTagPool,
                bottomOverlayPadding = bottomOverlayPadding,
                onInspectSignalChain = onInspectSignalChain
            )
        }

        composable<FolderDetailRoute> { entry ->
            val route = entry.toRoute<FolderDetailRoute>()
            val tracks = viewModel.getTracksForFolderPath(route.relativePath, route.folderName)
            CollectionDetailScreen(
                title = route.folderName,
                subtitle = route.relativePath.ifBlank { "Device Folder" },
                coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                tracks = tracks,
                currentTrackId = playbackHeaderState.currentTrack?.id,
                isPlaying = playbackHeaderState.isPlaying,
                onNavigateBack = { navController.popBackStack() },
                onPlayTracks = viewModel::playTracks,
                onToggleFavorite = viewModel::toggleFavorite,
                onTrackMoreClick = onOpenTrackSheet,
                selectedTrackIds = selectedTrackIds,
                onToggleSelectTrack = viewModel::toggleTrackSelection,
                onSelectAllTracks = viewModel::selectAllTracks,
                onClearSelection = viewModel::clearTrackSelection,
                onBatchPlayNext = viewModel::batchPlayNext,
                onBatchAddToQueue = viewModel::batchAddToQueue,
                onBatchOpenPlaylistPicker = onOpenBatchAddPlaylistDialog,
                onSwipeQueueNext = viewModel::playNext,
                onSwipeToggleFavorite = viewModel::toggleFavorite,
                onBatchEditTags = onOpenBatchTagPool,
                bottomOverlayPadding = bottomOverlayPadding,
                onInspectSignalChain = onInspectSignalChain
            )
        }

        composable<GenreDetailRoute> { entry ->
            val route = entry.toRoute<GenreDetailRoute>()
            val tracks = viewModel.getTracksForGenre(route.genreName)
            CollectionDetailScreen(
                title = route.genreName,
                subtitle = "Genre Collection",
                coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                tracks = tracks,
                currentTrackId = playbackHeaderState.currentTrack?.id,
                isPlaying = playbackHeaderState.isPlaying,
                onNavigateBack = { navController.popBackStack() },
                onPlayTracks = viewModel::playTracks,
                onToggleFavorite = viewModel::toggleFavorite,
                onTrackMoreClick = onOpenTrackSheet,
                selectedTrackIds = selectedTrackIds,
                onToggleSelectTrack = viewModel::toggleTrackSelection,
                onSelectAllTracks = viewModel::selectAllTracks,
                onClearSelection = viewModel::clearTrackSelection,
                onBatchPlayNext = viewModel::batchPlayNext,
                onBatchAddToQueue = viewModel::batchAddToQueue,
                onBatchOpenPlaylistPicker = onOpenBatchAddPlaylistDialog,
                onSwipeQueueNext = viewModel::playNext,
                onSwipeToggleFavorite = viewModel::toggleFavorite,
                onBatchEditTags = onOpenBatchTagPool,
                bottomOverlayPadding = bottomOverlayPadding,
                onInspectSignalChain = onInspectSignalChain
            )
        }

        composable<PlaylistDetailRoute> { entry ->
            val route = entry.toRoute<PlaylistDetailRoute>()
            val smart = route.smartType
            val title: String
            val subtitle: String
            val tracks: List<AudioTrack>
            val contextPlaylistId: Long?

            if (smart != null) {
                contextPlaylistId = null
                tracks = viewModel.getTracksForSmartPlaylist(smart)
                title = when (smart) {
                    SmartPlaylistType.LIKED -> stringResource(R.string.playlist_liked_songs)
                    SmartPlaylistType.MOST_PLAYED -> stringResource(R.string.playlist_most_played)
                    SmartPlaylistType.RECENTLY_ADDED -> stringResource(R.string.playlist_recently_added)
                    SmartPlaylistType.LOSSLESS_VAULT -> stringResource(R.string.playlist_lossless_vault)
                    SmartPlaylistType.UNPLAYED_GEMS -> stringResource(R.string.playlist_unplayed_gems)
                }
                subtitle = "Smart Auto-Mix"
            } else {
                val playlist = libraryState.playlists.find { it.id == route.playlistId }
                contextPlaylistId = route.playlistId
                tracks = viewModel.getTracksForPlaylist(route.playlistId)
                title = playlist?.name ?: "Playlist"
                subtitle = "Custom Playlist"
            }

            CollectionDetailScreen(
                title = title,
                subtitle = subtitle,
                coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                tracks = tracks,
                currentTrackId = playbackHeaderState.currentTrack?.id,
                isPlaying = playbackHeaderState.isPlaying,
                playlistContextId = contextPlaylistId,
                onNavigateBack = { navController.popBackStack() },
                onOpenBatchTrackPicker = contextPlaylistId?.let { pid ->
                    { onOpenBatchPickerPlaylist(pid) }
                },
                onPlayTracks = { list, idx ->
                    if (contextPlaylistId != null) {
                        viewModel.playTracksFromPlaylist(contextPlaylistId, list, idx)
                    } else {
                        viewModel.playTracks(list, idx)
                    }
                },
                onToggleFavorite = viewModel::toggleFavorite,
                onTrackMoreClick = onOpenTrackSheet,
                selectedTrackIds = selectedTrackIds,
                onToggleSelectTrack = viewModel::toggleTrackSelection,
                onSelectAllTracks = viewModel::selectAllTracks,
                onClearSelection = viewModel::clearTrackSelection,
                onBatchPlayNext = viewModel::batchPlayNext,
                onBatchAddToQueue = viewModel::batchAddToQueue,
                onBatchOpenPlaylistPicker = onOpenBatchAddPlaylistDialog,
                onBatchRemoveFromPlaylist = viewModel::batchRemoveFromPlaylist,
                onSwipeQueueNext = viewModel::playNext,
                onSwipeToggleFavorite = viewModel::toggleFavorite,
                themeOverridePresetName = contextPlaylistId?.let { pid ->
                    libraryState.collectionThemeOverrides[
                        com.example.data.model.collectionThemeKeyForPlaylist(pid)
                    ]
                },
                availableThemePresets = com.example.data.model.ThemePresetBundle.builtInPresets + libraryState.customThemePresets,
                onSelectThemeOverride = if (contextPlaylistId != null) {
                    val key = com.example.data.model.collectionThemeKeyForPlaylist(contextPlaylistId);
                    { presetName -> viewModel.setCollectionThemeOverride(key, presetName) }
                } else {
                    null
                },
                onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                onReorderPlaylistTracks = viewModel::reorderPlaylistTracks,
                onExportM3u = if (tracks.isNotEmpty()) {
                    { launchers.launchM3uExport(title, tracks) }
                } else null,
                onBatchEditTags = onOpenBatchTagPool,
                onDeduplicatePlaylist = contextPlaylistId?.let { pid ->
                    { viewModel.deduplicatePlaylist(pid, tracks) }
                },
                onSmartSortPlaylist = contextPlaylistId?.let { pid ->
                    { mode -> viewModel.smartSortPlaylist(pid, tracks, mode) }
                },
                playlistOverride = contextPlaylistId?.let { libraryState.playlistOverrides[it] },
                onSavePlaylistOverride = contextPlaylistId?.let { pid ->
                    { ov -> viewModel.setPlaylistOverride(pid, ov) }
                },
                onInspectSignalChain = onInspectSignalChain,
                bottomOverlayPadding = bottomOverlayPadding
            )
        }

        composable<CustomSmartPlaylistDetailRoute> { entry ->
            val route = entry.toRoute<CustomSmartPlaylistDetailRoute>()
            val smart = libraryState.customSmartPlaylists.find { it.id == route.playlistId }
            val tracks = viewModel.getTracksForCustomSmartPlaylist(route.playlistId)
            CollectionDetailScreen(
                title = smart?.name ?: "Smart Mix",
                subtitle = "Custom Smart Mix (${smart?.ruleSet?.rules?.size ?: 0} rules)",
                coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                tracks = tracks,
                currentTrackId = playbackHeaderState.currentTrack?.id,
                isPlaying = playbackHeaderState.isPlaying,
                onNavigateBack = { navController.popBackStack() },
                onPlayTracks = viewModel::playTracks,
                onToggleFavorite = viewModel::toggleFavorite,
                onTrackMoreClick = onOpenTrackSheet,
                selectedTrackIds = selectedTrackIds,
                onToggleSelectTrack = viewModel::toggleTrackSelection,
                onSelectAllTracks = viewModel::selectAllTracks,
                onClearSelection = viewModel::clearTrackSelection,
                onBatchPlayNext = viewModel::batchPlayNext,
                onBatchAddToQueue = viewModel::batchAddToQueue,
                onBatchOpenPlaylistPicker = onOpenBatchAddPlaylistDialog,
                onSwipeQueueNext = viewModel::playNext,
                onSwipeToggleFavorite = viewModel::toggleFavorite,
                onExportM3u = if (tracks.isNotEmpty()) {
                    { launchers.launchM3uExport(smart?.name ?: "Smart Mix", tracks) }
                } else null,
                onBatchEditTags = onOpenBatchTagPool,
                onInspectSignalChain = onInspectSignalChain,
                bottomOverlayPadding = bottomOverlayPadding
            )
        }
    }
}
