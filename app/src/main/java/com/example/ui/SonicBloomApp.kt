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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.BottomNavTabKey
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.normalizeBottomNavTabs
import androidx.compose.ui.graphics.Color
import com.example.ui.components.AudioSetupTourDialog
import com.example.ui.components.StudioBackgroundLayer
import com.example.ui.screens.BedsideClockScreen
import com.example.ui.theme.LocalAmbientSoftness
import com.example.ui.theme.LocalAnimationSpeed
import com.example.ui.theme.LocalBackgroundStyle
import com.example.ui.theme.LocalCornerScale
import com.example.ui.theme.LocalCustomizations
import com.example.ui.theme.LocalGlassIntensity
import com.example.ui.theme.LocalHapticStrength
import com.example.ui.theme.LocalHomeCardDensity
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LocalStudioExt
import com.example.ui.theme.LocalBorderThicknessDp
import com.example.ui.theme.LocalDividerOpacity
import com.example.ui.theme.LocalIconTintMode
import com.example.data.model.MiniPlayerDockPosition
import com.example.ui.viewmodel.SonicBloomViewModel
import kotlinx.coroutines.launch


@Composable
fun SonicBloomApp(
    viewModel: SonicBloomViewModel,
    incomingAudioUri: Uri? = null,
    onConsumedIncomingUri: () -> Unit = {},
    incomingShortcutAction: String? = null,
    onConsumedShortcutAction: () -> Unit = {},
    incomingVoiceSearchQuery: String? = null,
    onConsumedVoiceSearchQuery: () -> Unit = {}
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val systemDark = isSystemInDarkTheme()
    val uiScope = rememberCoroutineScope()

    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val playbackHeaderState by viewModel.playbackHeaderState.collectAsStateWithLifecycle()
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val dynamicColors by viewModel.dynamicColors.collectAsStateWithLifecycle()
    val selectedTrackIds by viewModel.selectedTrackIds.collectAsStateWithLifecycle()
    val globalSearchQuery by viewModel.globalSearchQuery.collectAsStateWithLifecycle()
    val globalSearchResults by viewModel.globalSearchResults.collectAsStateWithLifecycle()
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
    var showReplayAudioTour by remember { mutableStateOf(false) }
    var showMissingCovers by remember { mutableStateOf(false) }
    var showSavedAbLoops by remember { mutableStateOf(false) }
    var showSignalChainSheet by remember { mutableStateOf(false) }
    var signalChainTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var showLibraryHealthSheet by remember { mutableStateOf(false) }
    var showBedsideClock by remember { mutableStateOf(false) }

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
        hasCurrentTrack = { viewModel.playbackHeaderState.value.currentTrack != null }
    )

    // Side effects are hosted after topLevelItems and currentDestination are initialized below.

    val allTopLevelItems = rememberAllTopLevelNavItems()

    val topLevelItems = remember(libraryState.bottomNavTabsConfig, allTopLevelItems) {
        normalizeBottomNavTabs(libraryState.bottomNavTabsConfig)
            .filter { it.visible }
            .mapNotNull { cfg ->
                BottomNavTabKey.entries.find { it.name == cfg.key }?.let { allTopLevelItems[it] }
            }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    SonicBloomEffectsHost(
        viewModel = viewModel,
        navController = navController,
        currentDestination = currentDestination,
        allTopLevelItems = allTopLevelItems,
        topLevelItems = topLevelItems,
        snackbarHostState = snackbarHostState,
        systemDark = systemDark,
        hasAudioPermission = launchers.hasAudioPermission,
        libraryState = libraryState,
        playbackHeaderState = playbackHeaderState,
        showNowPlaying = showNowPlaying,
        incomingAudioUri = incomingAudioUri,
        onConsumedIncomingUri = onConsumedIncomingUri,
        incomingShortcutAction = incomingShortcutAction,
        onConsumedShortcutAction = onConsumedShortcutAction,
        incomingVoiceSearchQuery = incomingVoiceSearchQuery,
        onConsumedVoiceSearchQuery = onConsumedVoiceSearchQuery,
        onShowNowPlaying = { showNowPlaying = true },
        onHideNowPlayingAndBedside = {
            showNowPlaying = false
            showBedsideClock = false
        },
        onShowDriveMode = { showDriveMode = true }
    )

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

    val liveCustomizations = remember(libraryState) { libraryState.toStudioLiveCustomizations() }
    val resolvedDark = when (libraryState.themeMode) {
        com.example.data.model.ThemeMode.SYSTEM -> systemDark
        com.example.data.model.ThemeMode.DARK -> true
        com.example.data.model.ThemeMode.LIGHT -> false
    }

    CompositionLocalProvider(
        LocalReduceMotion provides effectiveReduceMotion,
        LocalHomeCardDensity provides libraryState.homeCardDensity,
        LocalGlassIntensity provides libraryState.glassIntensity,
        LocalCornerScale provides libraryState.cornerScale,
        LocalBackgroundStyle provides libraryState.backgroundStyle,
        LocalAmbientSoftness provides libraryState.ambientSoftness,
        LocalHapticStrength provides libraryState.hapticStrength,
        LocalAnimationSpeed provides libraryState.animationSpeedPreset,
        LocalCustomizations provides liveCustomizations,
        LocalStudioExt provides libraryState.studioExt,
        LocalBorderThicknessDp provides libraryState.studioExt.borderThicknessDp,
        LocalDividerOpacity provides libraryState.studioExt.dividerOpacity,
        LocalIconTintMode provides libraryState.studioExt.iconTintMode
    ) {
        val navLabelMode = libraryState.bottomNavLabelMode
        val showMiniDock = playbackHeaderState.currentTrack != null &&
            !showNowPlaying &&
            libraryState.studioExt.miniPlayerDockPosition != MiniPlayerDockPosition.HIDDEN
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            StudioBackgroundLayer(
                backgroundStyle = libraryState.backgroundStyle,
                ambientSoftness = libraryState.ambientSoftness,
                isDark = resolvedDark,
                isAmoled = libraryState.amoledBlackEnabled,
                gradientStyle = libraryState.studioExt.gradientStyle,
                modifier = Modifier.fillMaxSize()
            )

            Scaffold(
                containerColor = Color.Transparent,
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
                        SonicBloomBottomBar(
                            viewModel = viewModel,
                            libraryState = libraryState,
                            dynamicColors = dynamicColors,
                            topLevelItems = topLevelItems,
                            currentDestination = currentDestination,
                            navLabelMode = navLabelMode,
                            showMiniPlayer = showMiniDock,
                            reduceMotion = effectiveReduceMotion,
                            sheetSlideEnter = sheetSlideEnter,
                            sheetSlideExit = sheetSlideExit,
                            onOpenNowPlaying = { showNowPlaying = true },
                            onNavigateTopLevel = ::navigateTopLevel,
                            onOpenQueue = { showQueueSheet = true }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        SonicBloomNavRail(
                            topLevelItems = topLevelItems,
                            currentDestination = currentDestination,
                            navLabelMode = navLabelMode,
                            onNavigateTopLevel = ::navigateTopLevel,
                            dynamicColors = dynamicColors,
                            highContrastEnabled = libraryState.highContrastEnabled,
                            reduceMotion = effectiveReduceMotion
                        )
                    }

                    val bottomOverlayPadding: Dp = if (useRail && showMiniDock) {
                        88.dp
                    } else {
                        0.dp
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        SonicBloomNavGraph(
                            navController = navController,
                            viewModel = viewModel,
                            libraryState = libraryState,
                            playbackHeaderState = playbackHeaderState,
                            selectedTrackIds = selectedTrackIds,
                            launchers = launchers,
                            onNavigateTopLevel = ::navigateTopLevel,
                            startupTabKey = libraryState.startupTabKey,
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
                            bottomOverlayPadding = bottomOverlayPadding,
                            onInspectSignalChain = { track ->
                                signalChainTrack = track
                                showSignalChainSheet = true
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        if (useRail) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = showMiniDock,
                                enter = sheetSlideEnter,
                                exit = sheetSlideExit,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            ) {
                                MiniPlayerHost(
                                    viewModel = viewModel,
                                    libraryState = libraryState,
                                    dynamicColors = dynamicColors,
                                    reduceMotion = effectiveReduceMotion,
                                    onOpenNowPlaying = { showNowPlaying = true },
                                    onOpenQueue = { showQueueSheet = true },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showNowPlaying && playbackHeaderState.currentTrack != null,
                enter = sheetSlideEnter,
                exit = sheetSlideExit
            ) {
                NowPlayingHost(
                    viewModel = viewModel,
                    libraryState = libraryState,
                    dynamicColors = dynamicColors,
                    keepScreenOnNowPlaying = libraryState.keepScreenOnNowPlaying,
                    artworkStageMode = libraryState.artworkStageMode,
                    reduceMotion = effectiveReduceMotion,
                    onClose = { showNowPlaying = false },
                    onOpenEqualizer = { showEqualizer = true },
                    onOpenSleepTimer = { showSleepTimer = true },
                    onOpenSpeedDialog = { showSpeedDialog = true },
                    onOpenQueue = { showQueueSheet = true },
                    onMoreOptions = { track ->
                        sheetTrack = track
                        sheetPlaylistId = null
                    },
                    onImportLyricsFile = launchers.launchLyricsImport,
                    onOpenDriveMode = { showDriveMode = true },
                    onOpenBookmarks = { showBookmarksSheet = true },
                    onOpenLyricsStudio = { showLyricsStudio = true },
                    onOpenSavedAbLoops = { showSavedAbLoops = true },
                    onOpenSignalChain = {
                        signalChainTrack = playbackHeaderState.currentTrack
                        showSignalChainSheet = true
                    },
                    onOpenBedsideClock = { showBedsideClock = true }
                )
            }

            AnimatedVisibility(
                visible = showDriveMode,
                enter = if (effectiveReduceMotion) EnterTransition.None else fadeIn(tween(200)),
                exit = if (effectiveReduceMotion) ExitTransition.None else fadeOut(tween(180))
            ) {
                DriveModeHost(
                    viewModel = viewModel,
                    onClose = { showDriveMode = false }
                )
            }

            AnimatedVisibility(
                visible = showBedsideClock && playbackHeaderState.currentTrack != null,
                enter = if (effectiveReduceMotion) EnterTransition.None else fadeIn(tween(220)),
                exit = if (effectiveReduceMotion) ExitTransition.None else fadeOut(tween(180))
            ) {
                val livePlayback by viewModel.playbackState.collectAsStateWithLifecycle()
                BedsideClockScreen(
                    playbackState = livePlayback,
                    onClose = { showBedsideClock = false },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSkipPrevious = viewModel::skipPrevious,
                    onSkipNext = viewModel::skipNext,
                    onOpenSleepTimer = { showSleepTimer = true }
                )
            }
        SonicBloomModalHost(
            viewModel = viewModel,
            navController = navController,
            libraryState = libraryState,
            playbackHeaderState = playbackHeaderState,
            equalizerState = equalizerState,
            selectedTrackIds = selectedTrackIds,
            globalSearchQuery = globalSearchQuery,
            globalSearchResults = globalSearchResults,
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
            onLaunchSidecarLrcFolderPicker = launchers.launchSidecarLrcFolderPicker,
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
            },
            onLaunchAutoEqImport = launchers.launchAutoEqImport,
            onLaunchMediaStoreWrite = launchers.launchMediaStoreWrite,
            onReplayAudioTour = { showReplayAudioTour = true },
            onLaunchThemePresetExport = launchers.launchThemePresetExport,
            onLaunchThemePresetImport = launchers.launchThemePresetImport,
            onLaunchCueImport = launchers.launchCueImport,
            showMissingCovers = showMissingCovers,
            onOpenMissingCovers = { showMissingCovers = true },
            onDismissMissingCovers = { showMissingCovers = false },
            showSavedAbLoops = showSavedAbLoops,
            onDismissSavedAbLoops = { showSavedAbLoops = false },
            showSignalChainSheet = showSignalChainSheet,
            signalChainTrack = signalChainTrack,
            onDismissSignalChainSheet = {
                showSignalChainSheet = false
                signalChainTrack = null
            },
            showLibraryHealthSheet = showLibraryHealthSheet,
            onOpenLibraryHealth = { showLibraryHealthSheet = true },
            onDismissLibraryHealth = { showLibraryHealthSheet = false },
            onLaunchEqPresetJsonImport = launchers.launchEqPresetJsonImport,
            onInspectSignalChain = { track ->
                signalChainTrack = track
                showSignalChainSheet = true
            }
        )

        val shouldShowFirstRunTour = !libraryState.audioSetupTourCompleted &&
            libraryState.hasCompletedInitialScan &&
            libraryState.allTracks.isNotEmpty()
        if (shouldShowFirstRunTour || showReplayAudioTour) {
            AudioSetupTourDialog(
                onOpenEqualizer = { showEqualizer = true },
                onDismissComplete = {
                    showReplayAudioTour = false
                    if (!libraryState.audioSetupTourCompleted) {
                        viewModel.setAudioSetupTourCompleted(true)
                    }
                }
            )
        }
        }
    }
}


