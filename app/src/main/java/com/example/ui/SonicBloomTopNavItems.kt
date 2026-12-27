package com.example.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.R
import com.example.data.model.BottomNavTabKey
import com.example.ui.navigation.BrowseRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.PlaylistsRoute
import com.example.ui.navigation.TracksRoute

/**
 * Default catalog of top-level navigation items extracted from [SonicBloomApp].
 */
@Composable
internal fun rememberAllTopLevelNavItems(): Map<BottomNavTabKey, TopNavItem<*>> = remember {
    mapOf(
        BottomNavTabKey.HOME to TopNavItem(
            key = BottomNavTabKey.HOME,
            route = HomeRoute,
            labelRes = R.string.nav_home,
            selectedIcon = Icons.Filled.Home,
            unselectedIcon = Icons.Outlined.Home,
            testTag = "nav_home"
        ),
        BottomNavTabKey.TRACKS to TopNavItem(
            key = BottomNavTabKey.TRACKS,
            route = TracksRoute,
            labelRes = R.string.nav_tracks,
            selectedIcon = Icons.Filled.MusicNote,
            unselectedIcon = Icons.Outlined.MusicNote,
            testTag = "nav_tracks"
        ),
        BottomNavTabKey.BROWSE to TopNavItem(
            key = BottomNavTabKey.BROWSE,
            route = BrowseRoute,
            labelRes = R.string.nav_browse,
            selectedIcon = Icons.Filled.Album,
            unselectedIcon = Icons.Outlined.Album,
            testTag = "nav_browse"
        ),
        BottomNavTabKey.PLAYLISTS to TopNavItem(
            key = BottomNavTabKey.PLAYLISTS,
            route = PlaylistsRoute,
            labelRes = R.string.nav_playlists,
            selectedIcon = Icons.AutoMirrored.Filled.QueueMusic,
            unselectedIcon = Icons.AutoMirrored.Outlined.QueueMusic,
            testTag = "nav_playlists"
        )
    )
}
