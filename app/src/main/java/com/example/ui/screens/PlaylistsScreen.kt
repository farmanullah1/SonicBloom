package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.PlaylistInfo
import com.example.data.model.SmartPlaylistType
import com.example.ui.components.PlaylistNameDialog
import com.example.ui.components.SonicBloomTopBar
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.AlabasterText
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.ObsidianNight
import com.example.ui.viewmodel.LibraryUiState

private sealed interface PlaylistSelection {
    data class Smart(val type: SmartPlaylistType) : PlaylistSelection
    data class Custom(val id: Long) : PlaylistSelection
    data class CustomSmart(val id: Long) : PlaylistSelection
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaylistsScreen(
    libraryState: LibraryUiState,
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSmartPlaylist: (SmartPlaylistType) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    isDuplicatePlaylistName: (String, Long?) -> Boolean,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    modifier: Modifier = Modifier,
    currentTrackId: String? = null,
    isPlaying: Boolean = false,
    onOpenBatchTrackPicker: ((Long) -> Unit)? = null,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit = { _, _ -> },
    onToggleFavorite: (AudioTrack) -> Unit = {},
    onTrackMoreClick: (AudioTrack, Long?) -> Unit = { _, _ -> },
    onSwipeQueueNext: ((AudioTrack) -> Unit)? = null,
    onRemoveTrackFromPlaylist: ((Long, String) -> Unit)? = null,
    onReorderPlaylistTracks: ((Long, Int, Int) -> Unit)? = null,
    selectedTrackIds: Set<String> = emptySet(),
    onToggleSelectTrack: (String) -> Unit = {},
    onSelectAllTracks: (List<AudioTrack>) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onBatchPlayNext: (List<AudioTrack>) -> Unit = {},
    onBatchAddToQueue: (List<AudioTrack>) -> Unit = {},
    onBatchOpenPlaylistPicker: () -> Unit = {},
    onBatchRemoveFromPlaylist: ((Long) -> Unit)? = null,
    onImportM3uClick: () -> Unit = {},
    onExportPlaylistM3u: ((PlaylistInfo) -> Unit)? = null,
    onOpenGlobalSearch: (() -> Unit)? = null,
    onBatchEditTags: ((List<AudioTrack>) -> Unit)? = null,
    onCreateSmartMix: (() -> Unit)? = null,
    onEditSmartMix: ((CustomSmartPlaylist) -> Unit)? = null,
    onOpenCustomSmartPlaylist: ((Long) -> Unit)? = null,
    bottomOverlayPadding: Dp = 0.dp
) {
    val reduceMotion = LocalReduceMotion.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistInfo?>(null) }
    var paneSelection by remember { mutableStateOf<PlaylistSelection>(PlaylistSelection.Smart(SmartPlaylistType.LIKED)) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useTwoPane = maxWidth >= 840.dp

        val listPane: @Composable (Modifier) -> Unit = { paneModifier ->
            Column(modifier = paneModifier) {
                SonicBloomTopBar(
                    title = stringResource(R.string.nav_playlists),
                    subtitle = "${libraryState.playlists.size} custom • 5 smart mixes",
                    themeMode = libraryState.themeMode,
                    onCycleTheme = onCycleTheme,
                    onOpenSettings = onOpenSettings,
                    onOpenGlobalSearch = onOpenGlobalSearch
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("playlists_lazy_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp + bottomOverlayPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SmartMixShowcaseBanner()
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmartPlaylistCard(
                                title = stringResource(R.string.playlist_liked_songs),
                                trackCount = libraryState.favoriteTracks.size,
                                icon = Icons.Filled.Favorite,
                                accentColor = MaterialTheme.colorScheme.primary,
                                isSelected = useTwoPane && paneSelection == PlaylistSelection.Smart(SmartPlaylistType.LIKED),
                                testTag = "smart_playlist_liked",
                                onClick = {
                                    if (useTwoPane) {
                                        paneSelection = PlaylistSelection.Smart(SmartPlaylistType.LIKED)
                                    } else {
                                        onOpenSmartPlaylist(SmartPlaylistType.LIKED)
                                    }
                                }
                            )
                            SmartPlaylistCard(
                                title = stringResource(R.string.playlist_lossless_vault),
                                trackCount = libraryState.losslessVaultTracks.size,
                                icon = Icons.Filled.HighQuality,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                isSelected = useTwoPane && paneSelection == PlaylistSelection.Smart(SmartPlaylistType.LOSSLESS_VAULT),
                                testTag = "smart_playlist_lossless_vault",
                                onClick = {
                                    if (useTwoPane) {
                                        paneSelection = PlaylistSelection.Smart(SmartPlaylistType.LOSSLESS_VAULT)
                                    } else {
                                        onOpenSmartPlaylist(SmartPlaylistType.LOSSLESS_VAULT)
                                    }
                                }
                            )
                            SmartPlaylistCard(
                                title = stringResource(R.string.playlist_unplayed_gems),
                                trackCount = libraryState.unplayedGemsTracks.size,
                                icon = Icons.Filled.AutoAwesome,
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                isSelected = useTwoPane && paneSelection == PlaylistSelection.Smart(SmartPlaylistType.UNPLAYED_GEMS),
                                testTag = "smart_playlist_unplayed_gems",
                                onClick = {
                                    if (useTwoPane) {
                                        paneSelection = PlaylistSelection.Smart(SmartPlaylistType.UNPLAYED_GEMS)
                                    } else {
                                        onOpenSmartPlaylist(SmartPlaylistType.UNPLAYED_GEMS)
                                    }
                                }
                            )
                            SmartPlaylistCard(
                                title = stringResource(R.string.playlist_most_played),
                                trackCount = libraryState.mostPlayedTracks.size,
                                icon = Icons.AutoMirrored.Filled.TrendingUp,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                isSelected = useTwoPane && paneSelection == PlaylistSelection.Smart(SmartPlaylistType.MOST_PLAYED),
                                testTag = "smart_playlist_most_played",
                                onClick = {
                                    if (useTwoPane) {
                                        paneSelection = PlaylistSelection.Smart(SmartPlaylistType.MOST_PLAYED)
                                    } else {
                                        onOpenSmartPlaylist(SmartPlaylistType.MOST_PLAYED)
                                    }
                                }
                            )
                            SmartPlaylistCard(
                                title = stringResource(R.string.playlist_recently_added),
                                trackCount = libraryState.recentlyAddedTracks.size,
                                icon = Icons.Filled.History,
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                isSelected = useTwoPane && paneSelection == PlaylistSelection.Smart(SmartPlaylistType.RECENTLY_ADDED),
                                testTag = "smart_playlist_recently_added",
                                onClick = {
                                    if (useTwoPane) {
                                        paneSelection = PlaylistSelection.Smart(SmartPlaylistType.RECENTLY_ADDED)
                                    } else {
                                        onOpenSmartPlaylist(SmartPlaylistType.RECENTLY_ADDED)
                                    }
                                }
                            )
                        }
                    }

                    if (onCreateSmartMix != null || libraryState.customSmartPlaylists.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Custom Smart Mixes",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                if (onCreateSmartMix != null) {
                                    FilledTonalButton(
                                        onClick = onCreateSmartMix,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("playlists_new_smart_mix_button")
                                    ) {
                                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.smart_mix_new),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        items(libraryState.customSmartPlaylists, key = { "csmart_${it.id}" }) { smart ->
                            val isSelected = useTwoPane && paneSelection == PlaylistSelection.CustomSmart(smart.id)
                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        if (useTwoPane) {
                                            paneSelection = PlaylistSelection.CustomSmart(smart.id)
                                        } else {
                                            onOpenCustomSmartPlaylist?.invoke(smart.id)
                                        }
                                    }
                                    .testTag("custom_smart_playlist_card_${smart.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = smart.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${smart.trackIds.size} tracks • ${smart.ruleSet.rules.size} rule(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (onEditSmartMix != null) {
                                        IconButton(
                                            onClick = { onEditSmartMix(smart) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("custom_smart_edit_${smart.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Edit Smart Mix",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Custom Playlists",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onImportM3uClick,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("import_m3u_button")
                                ) {
                                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.action_import_m3u),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { showCreateDialog = true },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("create_playlist_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.action_create_playlist),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (libraryState.playlists.isEmpty()) {
                        item {
                            StudioEmptyState(
                                icon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.QueueMusic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                title = stringResource(R.string.empty_playlists_title),
                                subtitle = stringResource(R.string.empty_playlists_subtitle),
                                illustrationResId = R.drawable.img_empty_library_art,
                                illustrationContentDescription = stringResource(R.string.cd_empty_library_illustration),
                                action = {
                                    FilledTonalButton(
                                        onClick = { showCreateDialog = true },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_create_playlist))
                                    }
                                }
                            )
                        }
                    } else {
                        items(libraryState.playlists, key = { it.id }) { playlist ->
                            var menuExpanded by remember { mutableStateOf(false) }
                            val isSelected = useTwoPane && paneSelection == PlaylistSelection.Custom(playlist.id)
                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        if (useTwoPane) {
                                            paneSelection = PlaylistSelection.Custom(playlist.id)
                                        } else {
                                            onOpenPlaylist(playlist.id)
                                        }
                                    }
                                    .testTag("playlist_card_${playlist.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TrackArtwork(
                                        albumArtUri = playlist.coverArtUri,
                                        size = 52.dp,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = playlist.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = pluralStringResource(
                                                R.plurals.playlist_track_count,
                                                playlist.trackIds.size,
                                                playlist.trackIds.size
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Box {
                                        IconButton(
                                            onClick = { menuExpanded = true },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.MoreVert,
                                                contentDescription = stringResource(R.string.cd_more_options),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = menuExpanded,
                                            onDismissRequest = { menuExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        stringResource(R.string.action_rename),
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Filled.Edit,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurface
                                                    )
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    renameTarget = playlist
                                                }
                                            )
                                            if (onExportPlaylistM3u != null && playlist.trackIds.isNotEmpty()) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            stringResource(R.string.action_export_m3u),
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Filled.Download,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    },
                                                    onClick = {
                                                        menuExpanded = false
                                                        onExportPlaylistM3u(playlist)
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = stringResource(R.string.action_delete),
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Filled.DeleteOutline,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    if (paneSelection == PlaylistSelection.Custom(playlist.id)) {
                                                        paneSelection = PlaylistSelection.Smart(SmartPlaylistType.LIKED)
                                                    }
                                                    onDeletePlaylist(playlist.id)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!useTwoPane) {
            listPane(Modifier.fillMaxSize())
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                listPane(
                    Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                )
                VerticalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    thickness = 1.dp
                )
                Box(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .testTag("playlists_detail_pane")
                ) {
                    val tracksById = remember(libraryState.allTracks) {
                        libraryState.allTracks.associateBy { it.id }
                    }
                    AnimatedContent(
                        targetState = paneSelection,
                        transitionSpec = {
                            if (reduceMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (fadeIn(tween(190)) + slideInVertically(tween(190)) { it / 28 }) togetherWith
                                    fadeOut(tween(140))
                            }
                        },
                        label = "playlists_two_pane_detail"
                    ) { active ->
                    when (active) {
                        is PlaylistSelection.Smart -> {
                            val tracks = when (active.type) {
                                SmartPlaylistType.LIKED -> libraryState.favoriteTracks
                                SmartPlaylistType.MOST_PLAYED -> libraryState.mostPlayedTracks
                                SmartPlaylistType.RECENTLY_ADDED -> libraryState.recentlyAddedTracks
                                SmartPlaylistType.LOSSLESS_VAULT -> libraryState.losslessVaultTracks
                                SmartPlaylistType.UNPLAYED_GEMS -> libraryState.unplayedGemsTracks
                            }
                            val title = when (active.type) {
                                SmartPlaylistType.LIKED -> stringResource(R.string.playlist_liked_songs)
                                SmartPlaylistType.MOST_PLAYED -> stringResource(R.string.playlist_most_played)
                                SmartPlaylistType.RECENTLY_ADDED -> stringResource(R.string.playlist_recently_added)
                                SmartPlaylistType.LOSSLESS_VAULT -> stringResource(R.string.playlist_lossless_vault)
                                SmartPlaylistType.UNPLAYED_GEMS -> stringResource(R.string.playlist_unplayed_gems)
                            }
                            CollectionDetailScreen(
                                title = title,
                                subtitle = "Smart Mix",
                                coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                                tracks = tracks,
                                currentTrackId = currentTrackId,
                                isPlaying = isPlaying,
                                showBackButton = false,
                                onNavigateBack = {},
                                onPlayTracks = onPlayTracks,
                                onToggleFavorite = onToggleFavorite,
                                onTrackMoreClick = onTrackMoreClick,
                                selectedTrackIds = selectedTrackIds,
                                onToggleSelectTrack = onToggleSelectTrack,
                                onSelectAllTracks = onSelectAllTracks,
                                onClearSelection = onClearSelection,
                                onBatchPlayNext = onBatchPlayNext,
                                onBatchAddToQueue = onBatchAddToQueue,
                                onBatchOpenPlaylistPicker = onBatchOpenPlaylistPicker,
                                onBatchEditTags = onBatchEditTags,
                                onSwipeQueueNext = onSwipeQueueNext,
                                onSwipeToggleFavorite = onToggleFavorite,
                                bottomOverlayPadding = bottomOverlayPadding
                            )
                        }
                        is PlaylistSelection.Custom -> {
                            val playlist = libraryState.playlists.find { it.id == active.id }
                            val tracks = playlist?.trackIds?.mapNotNull { tracksById[it] }.orEmpty()
                            CollectionDetailScreen(
                                title = playlist?.name ?: "Playlist",
                                subtitle = "Custom Playlist",
                                coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                                tracks = tracks,
                                currentTrackId = currentTrackId,
                                isPlaying = isPlaying,
                                playlistContextId = active.id,
                                showBackButton = false,
                                onNavigateBack = {},
                                onOpenBatchTrackPicker = onOpenBatchTrackPicker?.let { fn -> { fn(active.id) } },
                                onPlayTracks = onPlayTracks,
                                onToggleFavorite = onToggleFavorite,
                                onTrackMoreClick = onTrackMoreClick,
                                selectedTrackIds = selectedTrackIds,
                                onToggleSelectTrack = onToggleSelectTrack,
                                onSelectAllTracks = onSelectAllTracks,
                                onClearSelection = onClearSelection,
                                onBatchPlayNext = onBatchPlayNext,
                                onBatchAddToQueue = onBatchAddToQueue,
                                onBatchOpenPlaylistPicker = onBatchOpenPlaylistPicker,
                                onBatchEditTags = onBatchEditTags,
                                onBatchRemoveFromPlaylist = onBatchRemoveFromPlaylist,
                                onSwipeQueueNext = onSwipeQueueNext,
                                onSwipeToggleFavorite = onToggleFavorite,
                                onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist,
                                onReorderPlaylistTracks = onReorderPlaylistTracks,
                                onExportM3u = if (playlist != null && onExportPlaylistM3u != null && tracks.isNotEmpty()) {
                                    { onExportPlaylistM3u(playlist) }
                                } else null,
                                bottomOverlayPadding = bottomOverlayPadding
                            )
                        }
                        is PlaylistSelection.CustomSmart -> {
                            val smart = libraryState.customSmartPlaylists.find { it.id == active.id }
                            val tracks = smart?.trackIds?.mapNotNull { tracksById[it] }.orEmpty()
                            CollectionDetailScreen(
                                title = smart?.name ?: "Smart Mix",
                                subtitle = "Custom Smart Mix (${smart?.ruleSet?.rules?.size ?: 0} rules)",
                                coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                                tracks = tracks,
                                currentTrackId = currentTrackId,
                                isPlaying = isPlaying,
                                showBackButton = false,
                                onNavigateBack = {},
                                onPlayTracks = onPlayTracks,
                                onToggleFavorite = onToggleFavorite,
                                onTrackMoreClick = onTrackMoreClick,
                                selectedTrackIds = selectedTrackIds,
                                onToggleSelectTrack = onToggleSelectTrack,
                                onSelectAllTracks = onSelectAllTracks,
                                onClearSelection = onClearSelection,
                                onBatchPlayNext = onBatchPlayNext,
                                onBatchAddToQueue = onBatchAddToQueue,
                                onBatchOpenPlaylistPicker = onBatchOpenPlaylistPicker,
                                onBatchEditTags = onBatchEditTags,
                                onSwipeQueueNext = onSwipeQueueNext,
                                onSwipeToggleFavorite = onToggleFavorite,
                                bottomOverlayPadding = bottomOverlayPadding
                            )
                        }
                    }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PlaylistNameDialog(
            title = stringResource(R.string.action_create_playlist),
            isDuplicateName = { name -> isDuplicatePlaylistName(name, null) },
            onDismiss = { showCreateDialog = false },
            onConfirm = onCreatePlaylist
        )
    }

    renameTarget?.let { target ->
        PlaylistNameDialog(
            title = stringResource(R.string.action_rename),
            initialName = target.name,
            isDuplicateName = { name -> isDuplicatePlaylistName(name, target.id) },
            onDismiss = { renameTarget = null },
            onConfirm = { newName -> onRenamePlaylist(target.id, newName) }
        )
    }
}

@Composable
private fun SmartPlaylistCard(
    title: String,
    trackCount: Int,
    icon: ImageVector,
    accentColor: Color,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = pluralStringResource(R.plurals.playlist_track_count, trackCount, trackCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SmartMixShowcaseBanner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .testTag("smart_mix_showcase_banner")
    ) {
        Image(
            painter = painterResource(R.drawable.img_smart_mix_studio),
            contentDescription = stringResource(R.string.cd_smart_mix_artwork),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            ObsidianNight.copy(alpha = 0.90f),
                            ObsidianNight.copy(alpha = 0.64f),
                            ObsidianNight.copy(alpha = 0.25f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Smart Auto-Mixes",
                style = MaterialTheme.typography.titleMedium,
                color = AlabasterText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.smart_mix_showcase_title),
                style = MaterialTheme.typography.labelSmall,
                color = AlabasterText.copy(alpha = 0.80f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
