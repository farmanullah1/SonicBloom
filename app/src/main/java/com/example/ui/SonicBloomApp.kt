package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.MainActivity
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.CustomSmartPlaylist
import com.example.ui.components.MiniPlayerBar
import com.example.ui.navigation.BrowseRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.PlaylistsRoute
import com.example.ui.navigation.TracksRoute
import com.example.ui.screens.DriveModeScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.viewmodel.SonicBloomViewModel
import com.example.ui.viewmodel.UiEvent
import kotlinx.coroutines.launch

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
    val uiScope = rememberCoroutineScope()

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
    var showErrorLogSheet by remember { mutableStateOf(false) }

    var sheetTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var sheetPlaylistId by remember { mutableStateOf<Long?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var showBatchAddPlaylistDialog by remember { mutableStateOf(false) }
    var batchTagPool by remember { mutableStateOf<List<AudioTrack>?>(null) }
    var detailsTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var batchPickerPlaylistId by remember { mutableStateOf<Long?>(null) }

    val launchers = rememberSonicBloomLaunchers(
        context = context,
        viewModel = viewModel,
        hasCurrentTrack = { playbackState.currentTrack != null }
    )

    LaunchedEffect(systemDark) {
        viewModel.updateSystemDarkTheme(systemDark)
    }

    LaunchedEffect(Unit) {
        viewModel.onPermissionUpdated(launchers.hasAudioPermission(), userInitiated = false)
    }

    LaunchedEffect(incomingAudioUri) {
        if (incomingAudioUri != null) {
            viewModel.importAudioFiles(listOf(incomingAudioUri), playImmediately = true)
            showNowPlaying = true
            onConsumedIncomingUri()
        }
    }

    LaunchedEffect(
        incomingShortcutAction,
        libraryState.allTracks,
        libraryState.isScanning,
        libraryState.hasCompletedInitialScan
    ) {
        when (incomingShortcutAction) {
            MainActivity.SHORTCUT_DRIVE_MODE -> {
                showDriveMode = true
                onConsumedShortcutAction()
            }
            MainActivity.SHORTCUT_PLAY_FAVORITES -> {
                val settled = libraryState.hasCompletedInitialScan || libraryState.allTracks.isNotEmpty()
                if (settled && !libraryState.isScanning) {
                    val favs = libraryState.favoriteTracks
                    if (favs.isNotEmpty()) {
                        viewModel.playTracks(favs, 0)
                        showNowPlaying = true
                    } else if (libraryState.allTracks.isNotEmpty()) {
                        viewModel.playTracks(libraryState.allTracks, 0)
                        showNowPlaying = true
                    }
                    onConsumedShortcutAction()
                }
            }
            MainActivity.SHORTCUT_SHUFFLE_ALL -> {
                val settled = libraryState.hasCompletedInitialScan || libraryState.allTracks.isNotEmpty()
                if (settled && !libraryState.isScanning) {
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
        val routeName = currentDestination?.route
            ?.substringAfterLast('.')
            ?.substringBefore('/')
            ?.substringBefore('?')
        if (!routeName.isNullOrBlank()) {
            viewModel.recordBreadcrumb("Navigated to $routeName")
        }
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

    val systemReduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
    val effectiveReduceMotion = libraryState.reduceMotionEnabled || systemReduceMotion

    val sheetSlideEnter = if (effectiveReduceMotion) {
        EnterTransition.None
    } else {
        slideInVertically(
            animationSpec = spring(
                dampingRatio = 0.88f,
                stiffness = Spring.StiffnessMediumLow
            )
        ) { it } + fadeIn(tween(220))
    }
    val sheetSlideExit = if (effectiveReduceMotion) {
        ExitTransition.None
    } else {
        slideOutVertically { it } + fadeOut(tween(180))
    }

    CompositionLocalProvider(LocalReduceMotion provides effectiveReduceMotion) {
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
                                    enter = sheetSlideEnter,
                                    exit = sheetSlideExit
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
                                        onSeekTo = viewModel::seekTo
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
                            SonicBloomNavGraph(
                                navController = navController,
                                viewModel = viewModel,
                                libraryState = libraryState,
                                playbackState = playbackState,
                                selectedTrackIds = selectedTrackIds,
                                launchers = launchers,
                                onNavigateTopLevel = ::navigateTopLevel,
                                onOpenNowPlaying = { showNowPlaying = true },
                                onOpenSettings = { showSettingsSheet = true },
                                onOpenEqualizer = { showEqualizer = true },
                                onOpenSleepTimer = { showSleepTimer = true },
                                onOpenInsights = { showInsightsSheet = true },
                                onOpenDriveMode = { showDriveMode = true },
                                onOpenGlobalSearch = { showGlobalSearch = true },
                                onOpenCustomizeHome = { showCustomizeHome = true },
                                onOpenTrackSheet = { track, pid ->
                                    sheetTrack = track
                                    sheetPlaylistId = pid
                                },
                                onOpenBatchAddPlaylistDialog = { showBatchAddPlaylistDialog = true },
                                onOpenBatchTagPool = { pool -> batchTagPool = pool },
                                onOpenBatchPickerPlaylist = { pid -> batchPickerPlaylistId = pid },
                                onCreateSmartMix = {
                                    editingSmartPlaylist = null
                                    showSmartPlaylistBuilder = true
                                },
                                onEditSmartMix = { smart ->
                                    editingSmartPlaylist = smart
                                    showSmartPlaylistBuilder = true
                                },
                                reduceMotion = effectiveReduceMotion,
                                modifier = Modifier.fillMaxSize()
                            )

                            if (useRail) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = playbackState.currentTrack != null && !showNowPlaying,
                                    enter = sheetSlideEnter,
                                    exit = sheetSlideExit,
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
                                        onSeekTo = viewModel::seekTo,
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
                    enter = sheetSlideEnter,
                    exit = sheetSlideExit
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
                        onImportLyricsFile = launchers.launchLyricsImport,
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
                        animatedVisibilityScope = this,
                        reduceMotion = effectiveReduceMotion
                    )
                }

                AnimatedVisibility(
                    visible = showDriveMode,
                    enter = if (effectiveReduceMotion) EnterTransition.None else fadeIn(tween(200)),
                    exit = if (effectiveReduceMotion) ExitTransition.None else fadeOut(tween(180))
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
    }

    SonicBloomModalHost(
        viewModel = viewModel,
        navController = navController,
        libraryState = libraryState,
        playbackState = playbackState,
        equalizerState = equalizerState,
        selectedTrackIds = selectedTrackIds,
        currentTrackLyrics = currentTrackLyrics,
        globalSearchQuery = globalSearchQuery,
        globalSearchResults = globalSearchResults,
        currentTrackBookmarks = currentTrackBookmarks,
        duplicateGroups = duplicateGroups,
        sheetTrack = sheetTrack,
        sheetPlaylistId = sheetPlaylistId,
        onDismissTrackSheet = {
            sheetTrack = null
            sheetPlaylistId = null
        },
        onOpenAddToPlaylistForTrack = { track -> addToPlaylistTrack = track },
        onShowDetailsForTrack = { track -> detailsTrack = track },
        addToPlaylistTrack = addToPlaylistTrack,
        onDismissAddToPlaylist = { addToPlaylistTrack = null },
        showBatchAddPlaylistDialog = showBatchAddPlaylistDialog,
        onDismissBatchAddPlaylist = { showBatchAddPlaylistDialog = false },
        batchTagPool = batchTagPool,
        onDismissBatchTagPool = { batchTagPool = null },
        batchPickerPlaylistId = batchPickerPlaylistId,
        onDismissBatchPicker = { batchPickerPlaylistId = null },
        detailsTrack = detailsTrack,
        onDismissDetails = { detailsTrack = null },
        onChooseCustomArt = launchers.launchPhotoPickerForTrack,
        showSettingsSheet = showSettingsSheet,
        onDismissSettings = { showSettingsSheet = false },
        showEqualizer = showEqualizer,
        onOpenEqualizer = { showEqualizer = true },
        onDismissEqualizer = { showEqualizer = false },
        showSleepTimer = showSleepTimer,
        onDismissSleepTimer = { showSleepTimer = false },
        showSpeedDialog = showSpeedDialog,
        onDismissSpeedDialog = { showSpeedDialog = false },
        showQueueSheet = showQueueSheet,
        onDismissQueueSheet = { showQueueSheet = false },
        showInsightsSheet = showInsightsSheet,
        onDismissInsightsSheet = { showInsightsSheet = false },
        showGlobalSearch = showGlobalSearch,
        onDismissGlobalSearch = { showGlobalSearch = false },
        showBookmarksSheet = showBookmarksSheet,
        onDismissBookmarksSheet = { showBookmarksSheet = false },
        showDuplicateFinder = showDuplicateFinder,
        onOpenDuplicateFinder = { showDuplicateFinder = true },
        onDismissDuplicateFinder = { showDuplicateFinder = false },
        showCustomizeHome = showCustomizeHome,
        onOpenCustomizeHome = { showCustomizeHome = true },
        onDismissCustomizeHome = { showCustomizeHome = false },
        showSmartPlaylistBuilder = showSmartPlaylistBuilder,
        editingSmartPlaylist = editingSmartPlaylist,
        onDismissSmartPlaylistBuilder = {
            showSmartPlaylistBuilder = false
            editingSmartPlaylist = null
        },
        showLyricsStudio = showLyricsStudio,
        onDismissLyricsStudio = { showLyricsStudio = false },
        onLaunchImport = launchers.launchImport,
        onLaunchImportFolder = launchers.launchImportFolder,
        onLaunchJsonBackupExport = launchers.launchJsonBackupExport,
        onLaunchJsonBackupImport = launchers.launchJsonBackupImport,
        onLaunchLrcExport = launchers.launchLrcExport,
        showErrorLogSheet = showErrorLogSheet,
        onOpenErrorLog = {
            viewModel.recordBreadcrumb("Opened Diagnostics & Error Log")
            showErrorLogSheet = true
        },
        onDismissErrorLog = { showErrorLogSheet = false },
        onShareErrorLogs = { entries, format ->
            viewModel.prepareShareErrorLogUri(entries, format) { shareUri, fmt ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = fmt.mimeType
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    putExtra(Intent.EXTRA_SUBJECT, "SonicBloom Offline Diagnostics (${entries.size} entry)")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "Share Redacted Diagnostics")
                runCatching { context.startActivity(chooser) }
            }
        },
        onExportErrorLogs = launchers.launchErrorLogExport,
        onCopyErrorLogs = { entries ->
            val report = viewModel.formatErrorLogsForClipboard(entries)
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("SonicBloom Diagnostics", report))
            uiScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(context.getString(R.string.error_log_copied_toast))
            }
        },
        onDeleteDuplicateTracks = { selected ->
            viewModel.deleteDuplicateTracks(selected) { pendingIntent ->
                launchers.launchMediaStoreDelete(
                    pendingIntent.intentSender,
                    selected.count { !it.isImported }
                )
            }
        }
    )
}
