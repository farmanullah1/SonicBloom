package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.MainActivity
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.SmartPlaylistType
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.BatchTagEditorDialog
import com.example.ui.components.DuplicateTracksSheet
import com.example.ui.components.EqualizerBottomSheet
import com.example.ui.components.GlobalSearchSheet
import com.example.ui.components.HomeCustomizeDialog
import com.example.ui.components.ListeningInsightsSheet
import com.example.ui.components.LyricsSyncStudioSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.MultiTrackPickerDialog
import com.example.ui.components.PlaybackSpeedDialog
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.SmartPlaylistBuilderSheet
import com.example.ui.components.StudioSettingsSheet
import com.example.ui.components.TrackBookmarksSheet
import com.example.ui.components.TrackDetailsDialog
import com.example.ui.components.TrackOptionsBottomSheet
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
import com.example.ui.screens.DriveModeScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.TracksScreen
import com.example.ui.util.LyricsSyncCodec
import com.example.ui.util.SyncStudioLine
import com.example.ui.viewmodel.SonicBloomViewModel
import com.example.ui.viewmodel.UiEvent

private data class TopNavItem<T : Any>(
    val route: T,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SonicBloomApp(
    viewModel: SonicBloomViewModel,
    incomingAudioUri: Uri? = null,
    onConsumedIncomingUri: () -> Unit = {},
    incomingShortcutAction: String? = null,
    onConsumedShortcutAction: () -> Unit = {}
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val systemDark = isSystemInDarkTheme()

    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val dynamicColors by viewModel.dynamicColors.collectAsStateWithLifecycle()
    val currentTrackLyrics by viewModel.currentTrackLyrics.collectAsStateWithLifecycle()
    val currentWaveform by viewModel.currentWaveform.collectAsStateWithLifecycle()
    val selectedTrackIds by viewModel.selectedTrackIds.collectAsStateWithLifecycle()
    val liveAudioMeter by viewModel.liveAudioMeter.collectAsStateWithLifecycle()
    val globalSearchQuery by viewModel.globalSearchQuery.collectAsStateWithLifecycle()
    val globalSearchResults by viewModel.globalSearchResults.collectAsStateWithLifecycle()
    val currentTrackBookmarks by viewModel.currentTrackBookmarks.collectAsStateWithLifecycle()
    val duplicateGroups by viewModel.duplicateGroups.collectAsStateWithLifecycle()

    var showNowPlaying by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showInsightsSheet by remember { mutableStateOf(false) }
    var showDriveMode by remember { mutableStateOf(false) }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showDuplicateFinder by remember { mutableStateOf(false) }
    var showCustomizeHome by remember { mutableStateOf(false) }
    var showSmartPlaylistBuilder by remember { mutableStateOf(false) }
    var editingSmartPlaylist by remember { mutableStateOf<CustomSmartPlaylist?>(null) }
    var showLyricsStudio by remember { mutableStateOf(false) }

    var sheetTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var sheetPlaylistId by remember { mutableStateOf<Long?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var showBatchAddPlaylistDialog by remember { mutableStateOf(false) }
    var batchTagPool by remember { mutableStateOf<List<AudioTrack>?>(null) }
    var detailsTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var batchPickerPlaylistId by remember { mutableStateOf<Long?>(null) }
    var pendingExportPayload by remember { mutableStateOf<Pair<String, List<AudioTrack>>?>(null) }
    var pendingLyricsExportPayload by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingCustomArtTracks by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }

    LaunchedEffect(systemDark) {
        viewModel.updateSystemDarkTheme(systemDark)
    }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            viewModel.onPermissionUpdated(granted, userInitiated = true)
            if (granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasNotif = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasNotif) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    )

    val safImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.importAudioFiles(uris, playImmediately = playbackState.currentTrack == null)
            }
        }
    )

    val lyricsImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.importLyricsForCurrentTrack(uri)
            }
        }
    )

    val m3uImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.importPlaylistM3u(uri, fallbackName = "Imported Mix")
            }
        }
    )

    val m3uExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl"),
        onResult = { uri ->
            val payload = pendingExportPayload
            pendingExportPayload = null
            if (uri != null && payload != null) {
                viewModel.exportTracksM3u(payload.first, payload.second, uri)
            }
        }
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            val targets = pendingCustomArtTracks
            pendingCustomArtTracks = emptyList()
            if (uri != null && targets.isNotEmpty()) {
                viewModel.applyCustomArtworkForTracks(targets, uri)
            }
        }
    )

    val jsonBackupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            if (uri != null) {
                viewModel.exportLibraryBackupJson(uri)
            }
        }
    )

    val jsonBackupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.importLibraryBackupJson(uri)
            }
        }
    )

    val lrcExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
        onResult = { uri ->
            val payload = pendingLyricsExportPayload
            pendingLyricsExportPayload = null
            if (uri != null && payload != null) {
                viewModel.exportLyricsToUri(payload.second, uri)
            }
        }
    )

    LaunchedEffect(Unit) {
        val hasAudio = ContextCompat.checkSelfPermission(
            context,
            audioPermission
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionUpdated(hasAudio, userInitiated = false)
    }

    LaunchedEffect(incomingAudioUri) {
        if (incomingAudioUri != null) {
            viewModel.importAudioFiles(listOf(incomingAudioUri), playImmediately = true)
            showNowPlaying = true
            onConsumedIncomingUri()
        }
    }

    LaunchedEffect(incomingShortcutAction, libraryState.allTracks) {
        when (incomingShortcutAction) {
            MainActivity.SHORTCUT_DRIVE_MODE -> {
                showDriveMode = true
                onConsumedShortcutAction()
            }
            MainActivity.SHORTCUT_PLAY_FAVORITES -> {
                if (!libraryState.isScanning) {
                    val favs = libraryState.favoriteTracks
                    if (favs.isNotEmpty()) {
                        viewModel.playTracks(favs, 0)
                        showNowPlaying = true
                    } else if (libraryState.allTracks.isNotEmpty()) {
                        viewModel.playTracks(libraryState.allTracks, 0)
                    }
                    onConsumedShortcutAction()
                }
            }
            MainActivity.SHORTCUT_SHUFFLE_ALL -> {
                if (!libraryState.isScanning) {
                    if (libraryState.allTracks.isNotEmpty()) {
                        viewModel.shuffleAll()
                        showNowPlaying = true
                    }
                    onConsumedShortcutAction()
                }
            }
            else -> Unit
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = event.actionLabel,
                        duration = if (event.onAction != null) SnackbarDuration.Long else SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        event.onAction?.invoke()
                    }
                }
            }
        }
    }

    LaunchedEffect(playbackState.errorMessage) {
        val err = playbackState.errorMessage
        if (err != null && !showNowPlaying) {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = err,
                duration = SnackbarDuration.Short
            )
        }
    }

    val topLevelItems = remember {
        listOf(
            TopNavItem(
                route = HomeRoute,
                labelRes = R.string.nav_home,
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home,
                testTag = "nav_home"
            ),
            TopNavItem(
                route = TracksRoute,
                labelRes = R.string.nav_tracks,
                selectedIcon = Icons.Filled.MusicNote,
                unselectedIcon = Icons.Outlined.MusicNote,
                testTag = "nav_tracks"
            ),
            TopNavItem(
                route = BrowseRoute,
                labelRes = R.string.nav_browse,
                selectedIcon = Icons.Filled.Album,
                unselectedIcon = Icons.Outlined.Album,
                testTag = "nav_browse"
            ),
            TopNavItem(
                route = PlaylistsRoute,
                labelRes = R.string.nav_playlists,
                selectedIcon = Icons.AutoMirrored.Filled.QueueMusic,
                unselectedIcon = Icons.AutoMirrored.Outlined.QueueMusic,
                testTag = "nav_playlists"
            )
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    LaunchedEffect(currentDestination?.route) {
        viewModel.clearTrackSelection()
    }

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val launchImport = {
        runCatching { safImportLauncher.launch(arrayOf("audio/*")) }
            .onFailure {
                viewModel.rescanLibrary(showFeedback = false)
            }
    }
    val launchLyricsImport = {
        runCatching { lyricsImportLauncher.launch(arrayOf("*/*")) }
    }
    val launchM3uImport = {
        runCatching {
            m3uImportLauncher.launch(
                arrayOf("audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl", "*/*")
            )
        }
    }
    val launchM3uExport: (String, List<AudioTrack>) -> Unit = { name, tracks ->
        if (tracks.isNotEmpty()) {
            pendingExportPayload = name to tracks
            val sanitized = name.replace(Regex("[^A-Za-z0-9_\\- ]"), "").trim().ifEmpty { "playlist" }
            runCatching { m3uExportLauncher.launch("$sanitized.m3u") }
        }
    }
    val launchPhotoPickerForTrack: (AudioTrack) -> Unit = { track ->
        pendingCustomArtTracks = listOf(track)
        runCatching {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }
    val launchJsonBackupExport = {
        runCatching { jsonBackupExportLauncher.launch("sonicbloom_backup.json") }
    }
    val launchJsonBackupImport = {
        runCatching { jsonBackupImportLauncher.launch(arrayOf("application/json", "*/*")) }
    }
    val launchLrcExport: (String, String) -> Unit = { title, rawLrc ->
        pendingLyricsExportPayload = title to rawLrc
        val sanitized = title.replace(Regex("[^A-Za-z0-9_\\- ]"), "").trim().ifEmpty { "lyrics" }
        runCatching { lrcExportLauncher.launch("$sanitized.lrc") }
    }
    val launchPermission = {
        audioPermissionLauncher.launch(audioPermission)
    }
    val openAppSettings = {
        runCatching {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    SharedTransitionLayout {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            actionColor = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        Column {
                            AnimatedVisibility(
                                visible = playbackState.currentTrack != null && !showNowPlaying,
                                enter = slideInVertically(
                                    animationSpec = spring(
                                        dampingRatio = 0.88f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { it } + fadeIn(tween(200)),
                                exit = slideOutVertically { it } + fadeOut(tween(150))
                            ) {
                                MiniPlayerBar(
                                    playbackState = playbackState,
                                    onOpenNowPlaying = { showNowPlaying = true },
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSkipNext = viewModel::skipNext,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    dynamicColors = dynamicColors,
                                    onSkipPrevious = viewModel::skipPrevious,
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = this
                                )
                            }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                            thickness = 1.dp
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            windowInsets = WindowInsets.navigationBars,
                            tonalElevation = 0.dp
                        ) {
                            topLevelItems.forEach { item ->
                                val selected = currentDestination?.hierarchy?.any {
                                    it.hasRoute(item.route::class)
                                } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        topLevelItems.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.hasRoute(item.route::class)
                            } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute,
                        enterTransition = { fadeIn(tween(220)) },
                        exitTransition = { fadeOut(tween(180)) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable<HomeRoute> {
                            HomeScreen(
                                libraryState = libraryState,
                                currentTrackId = playbackState.currentTrack?.id,
                                isPlaying = playbackState.isPlaying,
                                sleepTimer = playbackState.sleepTimer,
                                onCycleTheme = viewModel::cycleThemeMode,
                                onOpenSettings = { showSettingsSheet = true },
                                onRequestAudioPermission = launchPermission,
                                onOpenAppSettings = { openAppSettings() },
                                onImportAudioFiles = { launchImport() },
                                onRescanLibrary = { viewModel.rescanLibrary(showFeedback = true) },
                                onDismissError = viewModel::dismissLibraryError,
                                onShuffleAll = viewModel::shuffleAll,
                                onOpenEqualizer = { showEqualizer = true },
                                onOpenSleepTimer = { showSleepTimer = true },
                                onPlayTracks = viewModel::playTracks,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onTrackMoreClick = { track ->
                                    sheetTrack = track
                                    sheetPlaylistId = null
                                },
                                onOpenFolder = { folder ->
                                    navController.navigate(FolderDetailRoute(folder))
                                },
                                onNavigateToTracks = { navigateTopLevel(TracksRoute) },
                                onOpenSmartPlaylist = { smartType ->
                                    navController.navigate(PlaylistDetailRoute(smartType = smartType))
                                },
                                onSwipeQueueNext = viewModel::playNext,
                                onOpenInsights = { showInsightsSheet = true },
                                onOpenDriveMode = { showDriveMode = true },
                                onOpenGlobalSearch = { showGlobalSearch = true },
                                currentTrack = playbackState.currentTrack,
                                currentPositionMs = playbackState.positionMs,
                                onResumeQuickTrack = { track ->
                                    if (playbackState.currentTrack?.id == track.id) {
                                        if (!playbackState.isPlaying) viewModel.togglePlayPause()
                                        showNowPlaying = true
                                    } else {
                                        viewModel.playTracks(listOf(track), 0)
                                    }
                                },
                                onOpenCustomizeHome = { showCustomizeHome = true }
                            )
                        }

                        composable<TracksRoute> {
                            TracksScreen(
                                libraryState = libraryState,
                                currentTrackId = playbackState.currentTrack?.id,
                                isPlaying = playbackState.isPlaying,
                                onCycleTheme = viewModel::cycleThemeMode,
                                onOpenSettings = { showSettingsSheet = true },
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onFilterOptionChange = viewModel::updateFilterOption,
                                onSortOptionChange = viewModel::updateSortOption,
                                onToggleSortDirection = viewModel::toggleSortDirection,
                                onClearFilters = viewModel::clearTrackFilters,
                                onRescanLibrary = { viewModel.rescanLibrary(showFeedback = true) },
                                onDismissError = viewModel::dismissLibraryError,
                                onImportAudioFiles = { launchImport() },
                                onRequestAudioPermission = launchPermission,
                                onPlayTracks = viewModel::playTracks,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onTrackMoreClick = { track ->
                                    sheetTrack = track
                                    sheetPlaylistId = null
                                },
                                selectedTrackIds = selectedTrackIds,
                                onToggleSelectTrack = viewModel::toggleTrackSelection,
                                onSelectAllTracks = viewModel::selectAllTracks,
                                onClearSelection = viewModel::clearTrackSelection,
                                onBatchPlayNext = viewModel::batchPlayNext,
                                onBatchAddToQueue = viewModel::batchAddToQueue,
                                onBatchOpenPlaylistPicker = { showBatchAddPlaylistDialog = true },
                                onSwipeQueueNext = viewModel::playNext,
                                onSwipeToggleFavorite = viewModel::toggleFavorite,
                                onOpenGlobalSearch = { showGlobalSearch = true },
                                onBatchEditTags = { pool -> batchTagPool = pool }
                            )
                        }

                        composable<BrowseRoute> {
                            BrowseScreen(
                                libraryState = libraryState,
                                onCycleTheme = viewModel::cycleThemeMode,
                                onOpenSettings = { showSettingsSheet = true },
                                onBrowseSearchChange = viewModel::updateBrowseSearchQuery,
                                onSelectTab = viewModel::updateBrowseTab,
                                onOpenAlbum = { albumKey ->
                                    navController.navigate(AlbumDetailRoute(albumKey))
                                },
                                onOpenArtist = { artistName ->
                                    navController.navigate(ArtistDetailRoute(artistName))
                                },
                                onOpenFolder = { folderName ->
                                    navController.navigate(FolderDetailRoute(folderName))
                                },
                                onOpenGenre = { genreName ->
                                    navController.navigate(GenreDetailRoute(genreName))
                                },
                                currentTrackId = playbackState.currentTrack?.id,
                                isPlaying = playbackState.isPlaying,
                                onPlayTracks = viewModel::playTracks,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onTrackMoreClick = { track, pid ->
                                    sheetTrack = track
                                    sheetPlaylistId = pid
                                },
                                onSwipeQueueNext = viewModel::playNext,
                                selectedTrackIds = selectedTrackIds,
                                onToggleSelectTrack = viewModel::toggleTrackSelection,
                                onSelectAllTracks = viewModel::selectAllTracks,
                                onClearSelection = viewModel::clearTrackSelection,
                                onBatchPlayNext = viewModel::batchPlayNext,
                                onBatchAddToQueue = viewModel::batchAddToQueue,
                                onBatchOpenPlaylistPicker = { showBatchAddPlaylistDialog = true },
                                onOpenGlobalSearch = { showGlobalSearch = true },
                                onBatchEditTags = { pool -> batchTagPool = pool },
                                onOpenFolderPath = { name, relPath ->
                                    navController.navigate(FolderDetailRoute(folderName = name, relativePath = relPath))
                                }
                            )
                        }

                        composable<PlaylistsRoute> {
                            PlaylistsScreen(
                                libraryState = libraryState,
                                onCycleTheme = viewModel::cycleThemeMode,
                                onOpenSettings = { showSettingsSheet = true },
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
                                currentTrackId = playbackState.currentTrack?.id,
                                isPlaying = playbackState.isPlaying,
                                onOpenBatchTrackPicker = { pid -> batchPickerPlaylistId = pid },
                                onPlayTracks = viewModel::playTracks,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onTrackMoreClick = { track, pid ->
                                    sheetTrack = track
                                    sheetPlaylistId = pid
                                },
                                onSwipeQueueNext = viewModel::playNext,
                                onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                                onReorderPlaylistTracks = viewModel::reorderPlaylistTracks,
                                selectedTrackIds = selectedTrackIds,
                                onToggleSelectTrack = viewModel::toggleTrackSelection,
                                onSelectAllTracks = viewModel::selectAllTracks,
                                onClearSelection = viewModel::clearTrackSelection,
                                onBatchPlayNext = viewModel::batchPlayNext,
                                onBatchAddToQueue = viewModel::batchAddToQueue,
                                onBatchOpenPlaylistPicker = { showBatchAddPlaylistDialog = true },
                                onBatchRemoveFromPlaylist = viewModel::batchRemoveFromPlaylist,
                                onImportM3uClick = { launchM3uImport() },
                                onExportPlaylistM3u = { playlist ->
                                    val tracks = viewModel.getTracksForPlaylist(playlist.id)
                                    launchM3uExport(playlist.name, tracks)
                                },
                                onOpenGlobalSearch = { showGlobalSearch = true },
                                onBatchEditTags = { pool -> batchTagPool = pool },
                                onCreateSmartMix = {
                                    editingSmartPlaylist = null
                                    showSmartPlaylistBuilder = true
                                },
                                onEditSmartMix = { smart ->
                                    editingSmartPlaylist = smart
                                    showSmartPlaylistBuilder = true
                                },
                                onOpenCustomSmartPlaylist = { smartId ->
                                    navController.navigate(CustomSmartPlaylistDetailRoute(smartId))
                                }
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
                                currentTrackId = playbackState.currentTrack?.id,
                                isPlaying = playbackState.isPlaying,
                                onNavigateBack = { navController.popBackStack() },
                                onPlayTracks = viewModel::playTracks,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onTrackMoreClick = { track, pid ->
                                    sheetTrack = track
                                    sheetPlaylistId = pid
                                },
                                selectedTrackIds = selectedTrackIds,
                                onToggleSelectTrack = viewModel::toggleTrackSelection,
                                onSelectAllTracks = viewModel::selectAllTracks,
                                onClearSelection = viewModel::clearTrackSelection,
                                onBatchPlayNext = viewModel::batchPlayNext,
                                onBatchAddToQueue = viewModel::batchAddToQueue,
                                onBatchOpenPlaylistPicker = { showBatchAddPlaylistDialog = true },
                                onSwipeQueueNext = viewModel::playNext,
                                onSwipeToggleFavorite = viewModel::toggleFavorite,
                                albumYear = album?.year ?: 0,
                                showTrackNumbers = true,
                                onBatchEditTags = { pool -> batchTagPool = pool }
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
                                currentTrackId = playbackState.currentTrack?.id,
                                isPlaying = playbackState.isPlaying,
                                onNavigateBack = { navController.popBackStack() },
                                onPlayTracks = viewModel::playTracks,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onTrackMoreClick = { track, pid ->
                                    sheetTrack = track
                                    sheetPlaylistId = pid
                                },
                                selectedTrackIds = selectedTrackIds,
                                onToggleSelectTrack = viewModel::toggleTrackSelection,
                                onSelectAllTracks = viewModel::selectAllTracks,
                                onClearSelection = viewModel::clearTrackSelection,
                                onBatchPlayNext = viewModel::batchPlayNext,
                                onBatchAddToQueue = viewModel::batchAddToQueue,
                                onBatchOpenPlaylistPicker = { showBatchAddPlaylistDialog = true },
                                onSwipeQueueNext = viewModel::playNext,
                                onSwipeToggleFavorite = viewModel::toggleFavorite,
                                onBatchEditTags = { pool -> batchTagPool = pool }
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
                                currentTrackId = playbackState.currentTrack?.id,
                                isPlaying = playbackState.isPlaying,
                                onNavigateBack = { navController.popBackStack() },
                                onPlayTracks = viewModel::playTracks,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onTrackMoreClick = { track, pid ->
                                    sheetTrack = track
                                    sheetPlaylistId = pid
                                },
                                selectedTrackIds = selectedTrackIds,
                                onToggleSelectTrack = viewModel::toggleTrackSelection,
                                onSelectAllTracks = viewModel::selectAllTracks,
                                onClearSelection = viewModel::clearTrackSelection,
                                onBatchPlayNext = viewModel::batchPlayNext,
                                onBatchAddToQueue = viewModel::batchAddToQueue,
                                onBatchOpenPlaylistPicker = { showBatchAddPlaylistDialog = true },
                                onSwipeQueueNext = viewModel::playNext,
                                onSwipeToggleFavorite = viewModel::toggleFavorite,
                                onBatchEditTags = { pool -> batchTagPool = pool }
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
                                currentTrackId = playbackState.currentTrack?.id,
                                isPlaying = playbackState.isPlaying,
                                onNavigateBack = { navController.popBackStack() },
                                onPlayTracks = viewModel::playTracks,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onTrackMoreClick = { track, pid ->
                                    sheetTrack = track
                                    sheetPlaylistId = pid
                                },
                                selectedTrackIds = selectedTrackIds,
                                onToggleSelectTrack = viewModel::toggleTrackSelection,
                                onSelectAllTracks = viewModel::selectAllTracks,
                                onClearSelection = viewModel::clearTrackSelection,
                                onBatchPlayNext = viewModel::batchPlayNext,
                                onBatchAddToQueue = viewModel::batchAddToQueue,
                                onBatchOpenPlaylistPicker = { showBatchAddPlaylistDialog = true },
                                onSwipeQueueNext = viewModel::playNext,
                                onSwipeToggleFavorite = viewModel::toggleFavorite,
                                onBatchEditTags = { pool -> batchTagPool = pool }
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
                                currentTrackId = playbackState.currentTrack?.id,
                                isPlaying = playbackState.isPlaying,
                                playlistContextId = contextPlaylistId,
                                onNavigateBack = { navController.popBackStack() },
                                onOpenBatchTrackPicker = contextPlaylistId?.let { pid ->
                                    { batchPickerPlaylistId = pid }
                                },
                                onPlayTracks = viewModel::playTracks,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onTrackMoreClick = { track, pid ->
                                    sheetTrack = track
                                    sheetPlaylistId = pid
                                },
                                selectedTrackIds = selectedTrackIds,
                                onToggleSelectTrack = viewModel::toggleTrackSelection,
                                onSelectAllTracks = viewModel::selectAllTracks,
                                onClearSelection = viewModel::clearTrackSelection,
                                onBatchPlayNext = viewModel::batchPlayNext,
                                onBatchAddToQueue = viewModel::batchAddToQueue,
                                onBatchOpenPlaylistPicker = { showBatchAddPlaylistDialog = true },
                                onBatchRemoveFromPlaylist = viewModel::batchRemoveFromPlaylist,
                                onSwipeQueueNext = viewModel::playNext,
                                onSwipeToggleFavorite = viewModel::toggleFavorite,
                                onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                                onReorderPlaylistTracks = viewModel::reorderPlaylistTracks,
                                onExportM3u = if (tracks.isNotEmpty()) {
                                    { launchM3uExport(title, tracks) }
                                } else null,
                                onBatchEditTags = { pool -> batchTagPool = pool }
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
                                currentTrackId = playbackState.currentTrack?.id,
                                isPlaying = playbackState.isPlaying,
                                onNavigateBack = { navController.popBackStack() },
                                onPlayTracks = viewModel::playTracks,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onTrackMoreClick = { track, pid ->
                                    sheetTrack = track
                                    sheetPlaylistId = pid
                                },
                                selectedTrackIds = selectedTrackIds,
                                onToggleSelectTrack = viewModel::toggleTrackSelection,
                                onSelectAllTracks = viewModel::selectAllTracks,
                                onClearSelection = viewModel::clearTrackSelection,
                                onBatchPlayNext = viewModel::batchPlayNext,
                                onBatchAddToQueue = viewModel::batchAddToQueue,
                                onBatchOpenPlaylistPicker = { showBatchAddPlaylistDialog = true },
                                onSwipeQueueNext = viewModel::playNext,
                                onSwipeToggleFavorite = viewModel::toggleFavorite,
                                onExportM3u = if (tracks.isNotEmpty()) {
                                    { launchM3uExport(smart?.name ?: "Smart Mix", tracks) }
                                } else null,
                                onBatchEditTags = { pool -> batchTagPool = pool }
                            )
                        }
                    }

                    if (useRail) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = playbackState.currentTrack != null && !showNowPlaying,
                            enter = slideInVertically(
                                animationSpec = spring(
                                    dampingRatio = 0.88f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) { it } + fadeIn(tween(200)),
                            exit = slideOutVertically { it } + fadeOut(tween(150)),
                            modifier = Modifier.align(Alignment.BottomCenter)
                        ) {
                            MiniPlayerBar(
                                playbackState = playbackState,
                                onOpenNowPlaying = { showNowPlaying = true },
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSkipNext = viewModel::skipNext,
                                onToggleFavorite = viewModel::toggleFavorite,
                                dynamicColors = dynamicColors,
                                onSkipPrevious = viewModel::skipPrevious,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedVisibilityScope = this,
                                modifier = Modifier
                                    .navigationBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showNowPlaying && playbackState.currentTrack != null,
            enter = slideInVertically(
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) { it } + fadeIn(tween(220)),
            exit = slideOutVertically { it } + fadeOut(tween(180))
        ) {
            NowPlayingScreen(
                playbackState = playbackState,
                onClose = { showNowPlaying = false },
                onTogglePlayPause = viewModel::togglePlayPause,
                onSeekTo = viewModel::seekTo,
                onSeekRelative = viewModel::seekRelative,
                onSkipNext = viewModel::skipNext,
                onSkipPrevious = viewModel::skipPrevious,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onToggleFavorite = viewModel::toggleFavorite,
                onOpenEqualizer = { showEqualizer = true },
                onOpenSleepTimer = { showSleepTimer = true },
                onOpenSpeedDialog = { showSpeedDialog = true },
                onOpenQueue = { showQueueSheet = true },
                onMoreOptions = { track ->
                    sheetTrack = track
                    sheetPlaylistId = null
                },
                onClearError = viewModel::clearPlaybackError,
                dynamicColors = dynamicColors,
                trackLyrics = currentTrackLyrics,
                onImportLyricsFile = { launchLyricsImport() },
                onClearLyrics = viewModel::clearLyricsForCurrentTrack,
                waveform = currentWaveform,
                onAbLoopClick = viewModel::onAbLoopClick,
                onClearAbLoop = viewModel::clearAbLoop,
                keepScreenOn = libraryState.keepScreenOnNowPlaying,
                onToggleKeepScreenOn = {
                    viewModel.setKeepScreenOnNowPlaying(!libraryState.keepScreenOnNowPlaying)
                },
                onOpenDriveMode = { showDriveMode = true },
                onNudgeLyricsOffset = viewModel::nudgeLyricsOffset,
                onResetLyricsOffset = viewModel::resetLyricsOffset,
                onJumpToQueueIndex = viewModel::jumpToQueueIndex,
                artworkStageMode = libraryState.artworkStageMode,
                onSelectArtworkStageMode = viewModel::setArtworkStageMode,
                liveAudioMeter = liveAudioMeter,
                bookmarkCount = currentTrackBookmarks.size,
                onOpenBookmarks = { showBookmarksSheet = true },
                onOpenLyricsStudio = { showLyricsStudio = true },
                onStartOver = viewModel::restartTrackFromBeginning,
                onDismissResumePrompt = viewModel::dismissResumePrompt,
                sharedTransitionScope = this@SharedTransitionLayout,
                animatedVisibilityScope = this
            )
        }

        AnimatedVisibility(
            visible = showDriveMode,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180))
        ) {
            DriveModeScreen(
                playbackState = playbackState,
                onClose = { showDriveMode = false },
                onTogglePlayPause = viewModel::togglePlayPause,
                onSkipPrevious = viewModel::skipPrevious,
                onSkipNext = viewModel::skipNext,
                onToggleFavorite = viewModel::toggleFavorite
            )
        }
        }
    }

    sheetTrack?.let { track ->
        TrackOptionsBottomSheet(
            track = track,
            playlistContextId = sheetPlaylistId,
            onDismiss = {
                sheetTrack = null
                sheetPlaylistId = null
            },
            onPlayNext = { viewModel.playNext(track) },
            onAddToQueue = { viewModel.addToQueue(track) },
            onToggleFavorite = { viewModel.toggleFavorite(track) },
            onOpenAddToPlaylist = { addToPlaylistTrack = track },
            onShowDetails = { detailsTrack = track },
            onRemoveFromPlaylist = sheetPlaylistId?.let { pid ->
                { viewModel.removeTrackFromPlaylist(pid, track.id) }
            }
        )
    }

    addToPlaylistTrack?.let { track ->
        AddToPlaylistDialog(
            subtitleLabel = track.title,
            playlists = libraryState.playlists,
            isDuplicateName = { name -> viewModel.isPlaylistNameDuplicate(name) },
            onDismiss = { addToPlaylistTrack = null },
            onSelectPlaylist = { pid -> viewModel.addTrackToPlaylist(pid, track.id) },
            onCreateAndAdd = { newName -> viewModel.createPlaylist(newName, track.id) }
        )
    }

    if (showBatchAddPlaylistDialog && selectedTrackIds.isNotEmpty()) {
        AddToPlaylistDialog(
            subtitleLabel = "${selectedTrackIds.size} selected tracks",
            playlists = libraryState.playlists,
            isDuplicateName = { name -> viewModel.isPlaylistNameDuplicate(name) },
            onDismiss = { showBatchAddPlaylistDialog = false },
            onSelectPlaylist = { pid ->
                showBatchAddPlaylistDialog = false
                viewModel.batchAddToPlaylist(pid)
            },
            onCreateAndAdd = { newName ->
                showBatchAddPlaylistDialog = false
                viewModel.batchCreateAndAddToPlaylist(newName)
            }
        )
    }

    batchTagPool?.let { pool ->
        if (selectedTrackIds.isNotEmpty()) {
            BatchTagEditorDialog(
                selectedCount = selectedTrackIds.size,
                onDismiss = { batchTagPool = null },
                onApply = { artist, album, genre, year ->
                    viewModel.saveBatchMetadataOverrides(pool, artist, album, genre, year)
                }
            )
        } else {
            batchTagPool = null
        }
    }

    batchPickerPlaylistId?.let { pid ->
        val existingIds = libraryState.playlists.find { it.id == pid }?.trackIds?.toSet().orEmpty()
        MultiTrackPickerDialog(
            availableTracks = libraryState.allTracks,
            existingTrackIds = existingIds,
            onDismiss = { batchPickerPlaylistId = null },
            onAddSelected = { selected -> viewModel.addTracksToPlaylist(pid, selected) }
        )
    }

    detailsTrack?.let { track ->
        val latestTrack = libraryState.allTracks.find { it.id == track.id } ?: track
        TrackDetailsDialog(
            track = latestTrack,
            onDismiss = { detailsTrack = null },
            onSaveMetadataOverride = { newTitle, newArtist, newAlbum ->
                viewModel.saveTrackMetadataOverride(latestTrack.id, newTitle, newArtist, newAlbum)
            },
            onSaveExtendedTags = { newTitle, newArtist, newAlbum, newGenre, newYear ->
                viewModel.saveTrackMetadataOverride(
                    trackId = latestTrack.id,
                    title = newTitle,
                    artist = newArtist,
                    album = newAlbum,
                    genre = newGenre,
                    year = newYear
                )
            },
            onResetMetadataOverride = {
                viewModel.clearTrackMetadataOverride(latestTrack.id)
            },
            onChooseCustomArt = { launchPhotoPickerForTrack(latestTrack) },
            onResetCustomArt = { viewModel.clearCustomArtwork(latestTrack.id) },
            onSetRating = { rating -> viewModel.setTrackRating(latestTrack.id, rating) },
            onSetMoodTags = { tags -> viewModel.setTrackMoodTags(latestTrack.id, tags) }
        )
    }

    if (showSettingsSheet) {
        StudioSettingsSheet(
            libraryState = libraryState,
            onDismiss = { showSettingsSheet = false },
            onSelectThemeMode = viewModel::setThemeMode,
            onOpenEqualizer = { showEqualizer = true },
            onRescanLibrary = { viewModel.rescanLibrary(showFeedback = true) },
            onImportAudioFiles = { launchImport() },
            onCrossfadeChange = viewModel::setCrossfadeSeconds,
            onVolumeNormalizationChange = viewModel::setVolumeNormalizationEnabled,
            onMinDurationChange = viewModel::setMinTrackDurationSec,
            onToggleExcludedFolder = viewModel::toggleExcludedFolder,
            onClearExcludedFolders = viewModel::clearExcludedFolders,
            onClearArtworkCache = viewModel::clearArtworkCache,
            onMaterialYouChange = viewModel::setUseMaterialYou,
            onAccentPresetChange = viewModel::setStudioAccentPreset,
            onBluetoothAutoPlayChange = viewModel::setBluetoothAutoPlayEnabled,
            infiniteRadioEnabled = playbackState.infiniteRadioEnabled,
            onInfiniteRadioChange = viewModel::setInfiniteRadioEnabled,
            onShakeToSkipChange = viewModel::setShakeToSkipEnabled,
            duplicateGroupCount = duplicateGroups.size,
            onOpenDuplicateFinder = { showDuplicateFinder = true },
            onExportJsonBackup = { launchJsonBackupExport() },
            onImportJsonBackup = { launchJsonBackupImport() },
            onZeroGapAlbumModeChange = viewModel::setZeroGapAlbumMode,
            onSoftResumeFadeInChange = viewModel::setSoftResumeFadeIn,
            onOpenCustomizeHome = {
                showSettingsSheet = false
                showCustomizeHome = true
            }
        )
    }

    if (showEqualizer) {
        EqualizerBottomSheet(
            equalizerState = equalizerState,
            presets = viewModel.builtInEqualizerPresets,
            onDismiss = { showEqualizer = false },
            onToggleEnabled = viewModel::setEqEnabled,
            onSelectPreset = viewModel::applyEqPreset,
            onBandLevelChange = viewModel::setEqBandLevel,
            onBassBoostChange = viewModel::setBassBoost,
            onVirtualizerChange = viewModel::setVirtualizerStrength,
            stereoBalance = playbackState.stereoBalance,
            onStereoBalanceChange = viewModel::setStereoBalance,
            preampGainDb = playbackState.preampGainDb,
            onPreampGainChange = viewModel::setPreampGainDb,
            monoDownmixEnabled = playbackState.monoDownmixEnabled,
            onMonoDownmixChange = viewModel::setMonoDownmixEnabled,
            onSaveCustomPreset = viewModel::saveCustomEqPreset,
            onDeleteCustomPreset = viewModel::deleteCustomEqPreset,
            onDspBandLevelChange = viewModel::setDspBandLevel,
            onResetDspBands = viewModel::resetDspBands,
            onStereoWidthChange = viewModel::setStereoWidth,
            onSelectOutputRoute = viewModel::selectOutputProfileRoute,
            onAutoSwitchOutputChange = viewModel::setAutoSwitchDeviceEq,
            onSaveCurrentProfileForRoute = viewModel::saveCurrentProfileForRoute
        )
    }

    if (showSleepTimer) {
        SleepTimerDialog(
            sleepTimer = playbackState.sleepTimer,
            onDismiss = { showSleepTimer = false },
            onSelectMinutes = viewModel::startSleepTimerMinutes,
            onSelectEndOfTrack = viewModel::startSleepAfterCurrentTrack,
            onCancelTimer = viewModel::cancelSleepTimer,
            onToggleFadeOut = viewModel::setSleepTimerFadeOut
        )
    }

    if (showSpeedDialog) {
        PlaybackSpeedDialog(
            currentSpeed = playbackState.playbackSpeed,
            onDismiss = { showSpeedDialog = false },
            onSelectSpeed = viewModel::setPlaybackSpeed,
            currentPitch = playbackState.playbackPitch,
            skipSilenceEnabled = playbackState.skipSilenceEnabled,
            onSelectPitch = viewModel::setPlaybackPitch,
            onToggleSkipSilence = viewModel::setSkipSilenceEnabled
        )
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            queue = playbackState.queue,
            currentIndex = playbackState.currentIndex,
            isPlaying = playbackState.isPlaying,
            onDismiss = { showQueueSheet = false },
            onJumpToIndex = viewModel::jumpToQueueIndex,
            onMoveItem = viewModel::moveQueueItem,
            onRemoveIndex = viewModel::removeFromQueue,
            onClearQueue = viewModel::clearQueue,
            onSaveQueueAsPlaylist = viewModel::saveCurrentQueueAsPlaylist,
            isDuplicatePlaylistName = { name -> viewModel.isPlaylistNameDuplicate(name) },
            infiniteRadioEnabled = playbackState.infiniteRadioEnabled,
            onToggleInfiniteRadio = viewModel::setInfiniteRadioEnabled,
            queueHistory = playbackState.queueHistory,
            onJumpToHistoryTrack = viewModel::jumpToHistoryTrack,
            onClearHistory = viewModel::clearQueueHistory
        )
    }

    if (showInsightsSheet) {
        ListeningInsightsSheet(
            insights = libraryState.insights,
            onDismiss = { showInsightsSheet = false },
            onPlayTrack = { track ->
                val idx = libraryState.allTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                val list = if (libraryState.allTracks.isNotEmpty()) libraryState.allTracks else listOf(track)
                viewModel.playTracks(list, idx)
            }
        )
    }

    if (showGlobalSearch) {
        GlobalSearchSheet(
            query = globalSearchQuery,
            results = globalSearchResults,
            recentQueries = libraryState.recentSearchQueries,
            onQueryChange = viewModel::updateGlobalSearchQuery,
            onCommitQuery = viewModel::commitRecentSearch,
            onClearRecentQueries = viewModel::clearRecentSearches,
            onDismiss = { showGlobalSearch = false },
            onPlayTrack = { track ->
                val idx = libraryState.allTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                val list = if (libraryState.allTracks.isNotEmpty()) libraryState.allTracks else listOf(track)
                viewModel.playTracks(list, idx)
            },
            onOpenAlbum = { albumKey -> navController.navigate(AlbumDetailRoute(albumKey)) },
            onOpenArtist = { artistName -> navController.navigate(ArtistDetailRoute(artistName)) },
            onOpenGenre = { genreName -> navController.navigate(GenreDetailRoute(genreName)) },
            onOpenPlaylist = { playlistId -> navController.navigate(PlaylistDetailRoute(playlistId = playlistId)) }
        )
    }

    if (showBookmarksSheet && playbackState.currentTrack != null) {
        TrackBookmarksSheet(
            trackTitle = playbackState.currentTrack?.title.orEmpty(),
            currentPositionMs = playbackState.positionMs,
            bookmarks = currentTrackBookmarks,
            onAddBookmark = viewModel::addBookmarkForCurrentTrack,
            onSeekToBookmark = viewModel::seekTo,
            onDeleteBookmark = viewModel::deleteBookmark,
            onDismiss = { showBookmarksSheet = false }
        )
    }

    if (showDuplicateFinder) {
        DuplicateTracksSheet(
            groups = duplicateGroups,
            onPlayTrack = { track -> viewModel.playTracks(listOf(track), 0) },
            onExcludeFolder = { folder -> viewModel.toggleExcludedFolder(folder) },
            onDismiss = { showDuplicateFinder = false }
        )
    }

    if (showCustomizeHome) {
        HomeCustomizeDialog(
            layoutConfig = libraryState.homeLayoutConfig,
            onSaveLayout = viewModel::updateHomeLayout,
            onResetDefault = viewModel::resetHomeLayout,
            onDismiss = { showCustomizeHome = false }
        )
    }

    if (showSmartPlaylistBuilder) {
        SmartPlaylistBuilderSheet(
            allTracks = libraryState.allTracks,
            initialPlaylist = editingSmartPlaylist,
            onSave = viewModel::saveCustomSmartPlaylist,
            onDelete = viewModel::deleteCustomSmartPlaylist,
            onDismiss = {
                showSmartPlaylistBuilder = false
                editingSmartPlaylist = null
            }
        )
    }

    if (showLyricsStudio && playbackState.currentTrack != null) {
        val activeTrack = playbackState.currentTrack!!
        val initialRaw = remember(activeTrack.id, currentTrackLyrics) {
            currentTrackLyrics?.lines?.let { lines ->
                LyricsSyncCodec.encodeLrc(lines.map { SyncStudioLine(it.text, it.timestampMs) })
            }.orEmpty()
        }
        LyricsSyncStudioSheet(
            trackTitle = activeTrack.title,
            initialRawLyrics = initialRaw,
            currentPositionMs = playbackState.positionMs,
            isPlaying = playbackState.isPlaying,
            onTogglePlayPause = viewModel::togglePlayPause,
            onSeekTo = viewModel::seekTo,
            onSaveLyrics = { rawLrc, isSynced ->
                viewModel.saveEditedLyrics(activeTrack.id, rawLrc, isSynced)
            },
            onExportLrc = { rawLrc ->
                launchLrcExport(activeTrack.title, rawLrc)
            },
            onDismiss = { showLyricsStudio = false }
        )
    }
}
