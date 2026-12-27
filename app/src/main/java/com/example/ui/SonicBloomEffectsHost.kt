package com.example.ui

import android.net.Uri
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.example.MainActivity
import com.example.playback.PlaybackHeaderState
import com.example.ui.navigation.HomeRoute
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.SonicBloomViewModel
import com.example.ui.viewmodel.UiEvent

/**
 * Hosts top-level side effects (permissions, incoming intents/shortcuts/voice queries,
 * snackbar events, hidden-tab redirection, and navigation breadcrumbs) outside [SonicBloomApp].
 */
@Composable
internal fun SonicBloomEffectsHost(
    viewModel: SonicBloomViewModel,
    navController: NavHostController,
    currentDestination: NavDestination?,
    allTopLevelItems: Map<*, TopNavItem<*>>,
    topLevelItems: List<TopNavItem<*>>,
    snackbarHostState: SnackbarHostState,
    systemDark: Boolean,
    hasAudioPermission: () -> Boolean,
    libraryState: LibraryUiState,
    playbackHeaderState: PlaybackHeaderState,
    showNowPlaying: Boolean,
    incomingAudioUri: Uri?,
    onConsumedIncomingUri: () -> Unit,
    incomingShortcutAction: String?,
    onConsumedShortcutAction: () -> Unit,
    incomingVoiceSearchQuery: String?,
    onConsumedVoiceSearchQuery: () -> Unit,
    onShowNowPlaying: () -> Unit,
    onHideNowPlayingAndBedside: () -> Unit,
    onShowDriveMode: () -> Unit
) {
    LaunchedEffect(systemDark) {
        viewModel.updateSystemDarkTheme(systemDark)
    }

    LaunchedEffect(Unit) {
        viewModel.onPermissionUpdated(hasAudioPermission(), userInitiated = false)
    }

    LaunchedEffect(incomingAudioUri) {
        if (incomingAudioUri != null) {
            viewModel.importAudioFiles(listOf(incomingAudioUri), playImmediately = true)
            onShowNowPlaying()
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
                onShowDriveMode()
                onConsumedShortcutAction()
            }
            MainActivity.SHORTCUT_PLAY_FAVORITES -> {
                val settled = libraryState.hasCompletedInitialScan || libraryState.allTracks.isNotEmpty()
                if (settled && !libraryState.isScanning) {
                    val favs = libraryState.favoriteTracks
                    if (favs.isNotEmpty()) {
                        viewModel.playTracks(favs, 0)
                        onShowNowPlaying()
                    } else if (libraryState.allTracks.isNotEmpty()) {
                        viewModel.playTracks(libraryState.allTracks, 0)
                        onShowNowPlaying()
                    }
                    onConsumedShortcutAction()
                }
            }
            MainActivity.SHORTCUT_SHUFFLE_ALL -> {
                val settled = libraryState.hasCompletedInitialScan || libraryState.allTracks.isNotEmpty()
                if (settled && !libraryState.isScanning) {
                    if (libraryState.allTracks.isNotEmpty()) {
                        viewModel.shuffleAll()
                        onShowNowPlaying()
                    }
                    onConsumedShortcutAction()
                }
            }
            else -> Unit
        }
    }

    LaunchedEffect(
        incomingVoiceSearchQuery,
        libraryState.allTracks,
        libraryState.isScanning,
        libraryState.hasCompletedInitialScan
    ) {
        val query = incomingVoiceSearchQuery ?: return@LaunchedEffect
        val settled = libraryState.hasCompletedInitialScan || libraryState.allTracks.isNotEmpty()
        if (settled && !libraryState.isScanning) {
            viewModel.handleVoiceSearchQuery(query) { onShowNowPlaying() }
            onConsumedVoiceSearchQuery()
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

    LaunchedEffect(playbackHeaderState.errorMessage) {
        val err = playbackHeaderState.errorMessage
        if (err != null && !showNowPlaying) {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message = err, duration = SnackbarDuration.Short)
            viewModel.clearPlaybackError()
        }
    }

    LaunchedEffect(playbackHeaderState.currentTrack == null) {
        if (playbackHeaderState.currentTrack == null) {
            onHideNowPlayingAndBedside()
        }
    }

    LaunchedEffect(currentDestination, topLevelItems) {
        if (currentDestination != null) {
            val isOnKnownHiddenTab = allTopLevelItems.values.any { item ->
                currentDestination.hierarchy.any { it.hasRoute(item.route::class) } &&
                    topLevelItems.none { visible -> visible.key == item.key }
            }
            if (isOnKnownHiddenTab) {
                navController.navigate(HomeRoute) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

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
}
