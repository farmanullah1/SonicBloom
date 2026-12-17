package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.BrowseTab
import com.example.ui.components.SonicBloomTopBar
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.util.FolderTreeBuilder
import com.example.ui.util.formatDurationMs
import com.example.ui.viewmodel.LibraryUiState

private sealed interface BrowseSelection {
    data class Album(val key: String) : BrowseSelection
    data class Artist(val name: String) : BrowseSelection
    data class Folder(val name: String) : BrowseSelection
    data class FolderPath(val relativePath: String, val label: String) : BrowseSelection
    data class Genre(val name: String) : BrowseSelection
}

@Composable
fun BrowseScreen(
    libraryState: LibraryUiState,
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onBrowseSearchChange: (String) -> Unit,
    onSelectTab: (BrowseTab) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenGenre: (String) -> Unit = {},
    currentTrackId: String? = null,
    isPlaying: Boolean = false,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit = { _, _ -> },
    onToggleFavorite: (AudioTrack) -> Unit = {},
    onTrackMoreClick: (AudioTrack, Long?) -> Unit = { _, _ -> },
    onSwipeQueueNext: ((AudioTrack) -> Unit)? = null,
    selectedTrackIds: Set<String> = emptySet(),
    onToggleSelectTrack: (String) -> Unit = {},
    onSelectAllTracks: (List<AudioTrack>) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onBatchPlayNext: (List<AudioTrack>) -> Unit = {},
    onBatchAddToQueue: (List<AudioTrack>) -> Unit = {},
    onBatchOpenPlaylistPicker: () -> Unit = {},
    onOpenGlobalSearch: (() -> Unit)? = null,
    onBatchEditTags: ((List<AudioTrack>) -> Unit)? = null,
    onOpenFolderPath: ((folderName: String, relativePath: String) -> Unit)? = null,
    bottomOverlayPadding: Dp = 0.dp
) {
    val reduceMotion = LocalReduceMotion.current
    val activeSubtitle = "${libraryState.albums.size} albums • ${libraryState.artists.size} artists • ${libraryState.genres.size} genres"
    var paneSelection by remember { mutableStateOf<BrowseSelection?>(null) }
    var currentFolderPath by remember { mutableStateOf("") }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useTwoPane = maxWidth >= 840.dp
        val showCountsInTabs = maxWidth >= 540.dp
        val showTabCheckIcon = maxWidth >= 420.dp

        BackHandler(enabled = libraryState.browseTab == BrowseTab.FOLDERS && currentFolderPath.isNotEmpty()) {
            val parentPath = currentFolderPath.substringBeforeLast('/', "")
            currentFolderPath = parentPath
            if (useTwoPane) {
                val parentLabel = parentPath.substringAfterLast('/').ifBlank { "Library" }
                paneSelection = BrowseSelection.FolderPath(parentPath, parentLabel)
            }
        }

        val effectiveSelection: BrowseSelection? = if (useTwoPane) {
            paneSelection ?: when (libraryState.browseTab) {
                BrowseTab.ALBUMS -> libraryState.albums.firstOrNull()?.let { BrowseSelection.Album(it.key) }
                BrowseTab.ARTISTS -> libraryState.artists.firstOrNull()?.let { BrowseSelection.Artist(it.name) }
                BrowseTab.FOLDERS -> {
                    if (libraryState.folderTreeRoot.totalTrackCount > 0) {
                        val node = FolderTreeBuilder.findNode(libraryState.folderTreeRoot, currentFolderPath)
                        BrowseSelection.FolderPath(node.fullPath, node.name)
                    } else {
                        libraryState.folders.firstOrNull()?.let { BrowseSelection.Folder(it.name) }
                    }
                }
                BrowseTab.GENRES -> libraryState.genres.firstOrNull()?.let { BrowseSelection.Genre(it.name) }
            }
        } else null

        val listPaneContent: @Composable (Modifier) -> Unit = { paneModifier ->
            Column(modifier = paneModifier) {
                SonicBloomTopBar(
                    title = stringResource(R.string.nav_browse),
                    subtitle = activeSubtitle,
                    themeMode = libraryState.themeMode,
                    onCycleTheme = onCycleTheme,
                    onOpenSettings = onOpenSettings,
                    onOpenGlobalSearch = onOpenGlobalSearch
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = libraryState.browseSearchQuery,
                    onValueChange = onBrowseSearchChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_browse_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (libraryState.browseSearchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onBrowseSearchChange("") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Clear filter",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("browse_search_field")
                )

                Spacer(modifier = Modifier.height(12.dp))

                val tabs = listOf(
                    BrowseTab.ALBUMS to if (showCountsInTabs) {
                        "${stringResource(R.string.browse_tab_albums)} (${libraryState.albums.size})"
                    } else stringResource(R.string.browse_tab_albums),
                    BrowseTab.ARTISTS to if (showCountsInTabs) {
                        "${stringResource(R.string.browse_tab_artists)} (${libraryState.artists.size})"
                    } else stringResource(R.string.browse_tab_artists),
                    BrowseTab.FOLDERS to if (showCountsInTabs) {
                        "${stringResource(R.string.browse_tab_folders)} (${libraryState.folders.size})"
                    } else stringResource(R.string.browse_tab_folders),
                    BrowseTab.GENRES to if (showCountsInTabs) {
                        "${stringResource(R.string.browse_tab_genres)} (${libraryState.genres.size})"
                    } else stringResource(R.string.browse_tab_genres)
                )

                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    tabs.forEachIndexed { index, (tab, label) ->
                        SegmentedButton(
                            selected = libraryState.browseTab == tab,
                            onClick = { onSelectTab(tab) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                            icon = {
                                if (showTabCheckIcon) {
                                    SegmentedButtonDefaults.Icon(active = libraryState.browseTab == tab)
                                }
                            },
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                inactiveContainerColor = MaterialTheme.colorScheme.surface,
                                inactiveContentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("browse_tab_${tab.name}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (libraryState.browseTab) {
                    BrowseTab.ALBUMS -> {
                        if (libraryState.albums.isEmpty()) {
                            StudioEmptyState(
                                icon = {
                                    Icon(
                                        Icons.Filled.Album,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                title = "No matching albums",
                                subtitle = if (libraryState.browseSearchQuery.isNotBlank()) {
                                    stringResource(R.string.empty_search_subtitle)
                                } else {
                                    stringResource(R.string.empty_library_subtitle)
                                }
                            )
                        } else {
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val columns = if (!useTwoPane && maxWidth >= 600.dp) 3 else 2
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(columns),
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp + bottomOverlayPadding),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(libraryState.albums, key = { it.key }) { album ->
                                        val isPaneSelected = (effectiveSelection as? BrowseSelection.Album)?.key == album.key
                                        Surface(
                                            color = if (isPaneSelected) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .border(
                                                    1.dp,
                                                    if (isPaneSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                                    RoundedCornerShape(18.dp)
                                                )
                                                .clip(RoundedCornerShape(18.dp))
                                                .clickable {
                                                    if (useTwoPane) {
                                                        paneSelection = BrowseSelection.Album(album.key)
                                                    } else {
                                                        onOpenAlbum(album.key)
                                                    }
                                                }
                                                .testTag("album_card_${album.title}")
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(1f)
                                                ) {
                                                    TrackArtwork(
                                                        albumArtUri = album.albumArtUri,
                                                        size = 220.dp,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(10.dp))
                                                Text(
                                                    text = album.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (album.year > 0) {
                                                        "${album.artist} • ${album.year} • ${album.trackCount}"
                                                    } else {
                                                        "${album.artist} • ${album.trackCount} tracks"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BrowseTab.ARTISTS -> {
                        if (libraryState.artists.isEmpty()) {
                            StudioEmptyState(
                                icon = {
                                    Icon(
                                        Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                title = "No matching artists",
                                subtitle = if (libraryState.browseSearchQuery.isNotBlank()) {
                                    stringResource(R.string.empty_search_subtitle)
                                } else {
                                    stringResource(R.string.empty_library_subtitle)
                                }
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp + bottomOverlayPadding),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(libraryState.artists, key = { it.name }) { artist ->
                                    val isPaneSelected = (effectiveSelection as? BrowseSelection.Artist)?.name == artist.name
                                    Surface(
                                        color = if (isPaneSelected) {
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
                                                if (isPaneSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                                RoundedCornerShape(16.dp)
                                            )
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                if (useTwoPane) {
                                                    paneSelection = BrowseSelection.Artist(artist.name)
                                                } else {
                                                    onOpenArtist(artist.name)
                                                }
                                            }
                                            .testTag("artist_card_${artist.name}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TrackArtwork(
                                                albumArtUri = artist.coverArtUri,
                                                size = 52.dp,
                                                shape = CircleShape
                                            )
                                            Spacer(modifier = Modifier.width(14.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = artist.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${artist.albumCount} albums • ${artist.trackCount} tracks",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BrowseTab.FOLDERS -> {
                        val hasTree = libraryState.folderTreeRoot.totalTrackCount > 0
                        if (hasTree) {
                            val currentNode = FolderTreeBuilder.findNode(libraryState.folderTreeRoot, currentFolderPath)
                            val segments = remember(currentNode.fullPath) {
                                currentNode.fullPath.split('/').filter { it.isNotBlank() }
                            }
                            val bq = libraryState.browseSearchQuery.trim().lowercase()
                            val visibleChildren = remember(currentNode.childFolders, bq) {
                                if (bq.isEmpty()) currentNode.childFolders
                                else currentNode.childFolders.filter { child ->
                                    child.name.lowercase().contains(bq) ||
                                        FolderTreeBuilder.collectTracksRecursive(child).any { t ->
                                            t.title.lowercase().contains(bq) || t.artist.lowercase().contains(bq)
                                        }
                                }
                            }
                            val visibleTracks = remember(currentNode.tracks, bq) {
                                if (bq.isEmpty()) currentNode.tracks
                                else currentNode.tracks.filter {
                                    it.title.lowercase().contains(bq) ||
                                        it.artist.lowercase().contains(bq) ||
                                        it.album.lowercase().contains(bq)
                                }
                            }
                            val recursiveTracks = remember(currentNode) {
                                FolderTreeBuilder.collectTracksRecursive(currentNode)
                            }

                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(rememberScrollState()),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable {
                                                    currentFolderPath = ""
                                                    if (useTwoPane) {
                                                        paneSelection = BrowseSelection.FolderPath("", "Library")
                                                    }
                                                }
                                                .testTag("browse_folder_breadcrumb_root"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (currentNode.fullPath.isEmpty()) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerLow
                                                }
                                            ) {
                                                Text(
                                                    text = "Library",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (currentNode.fullPath.isEmpty()) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                        segments.forEachIndexed { idx, seg ->
                                            Icon(
                                                imageVector = Icons.Filled.ChevronRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            val segPath = segments.take(idx + 1).joinToString("/")
                                            val isLast = idx == segments.lastIndex
                                            Box(
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .clickable {
                                                        currentFolderPath = segPath
                                                        if (useTwoPane) {
                                                            paneSelection = BrowseSelection.FolderPath(segPath, seg)
                                                        }
                                                    }
                                                    .testTag("browse_folder_breadcrumb_$idx"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = if (isLast) {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceContainerLow
                                                    }
                                                ) {
                                                    Text(
                                                        text = seg,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (isLast) {
                                                            MaterialTheme.colorScheme.onPrimaryContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface
                                                        },
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (recursiveTracks.isNotEmpty()) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        FilledTonalButton(
                                            onClick = { onPlayTracks(recursiveTracks, 0) },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("browse_folder_play_all")
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Play", maxLines = 1)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                if (visibleChildren.isEmpty() && visibleTracks.isEmpty()) {
                                    StudioEmptyState(
                                        icon = {
                                            Icon(
                                                Icons.Filled.FolderOpen,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        title = "No matching folders",
                                        subtitle = stringResource(R.string.empty_search_subtitle)
                                    )
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp + bottomOverlayPadding),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(visibleChildren, key = { "sub_${it.fullPath}" }) { child ->
                                            val isPaneSelected = (effectiveSelection as? BrowseSelection.FolderPath)?.relativePath == child.fullPath
                                            Surface(
                                                color = if (isPaneSelected) {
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
                                                        if (isPaneSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                                        RoundedCornerShape(16.dp)
                                                    )
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .clickable {
                                                        currentFolderPath = child.fullPath
                                                        if (useTwoPane) {
                                                            paneSelection = BrowseSelection.FolderPath(child.fullPath, child.name)
                                                        } else if (child.childFolders.isEmpty() && onOpenFolderPath != null) {
                                                            onOpenFolderPath(child.name, child.fullPath)
                                                        }
                                                    }
                                                    .testTag("browse_subfolder_${child.name}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(14.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(44.dp)
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.FolderOpen,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.secondary,
                                                            modifier = Modifier.size(24.dp)
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(14.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = child.name,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        val subLabel = if (child.childFolders.isNotEmpty()) {
                                                            "${child.childFolders.size} folders • ${child.totalTrackCount} tracks"
                                                        } else {
                                                            "${child.totalTrackCount} tracks"
                                                        }
                                                        Text(
                                                            text = subLabel,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Icon(
                                                        imageVector = Icons.Filled.ChevronRight,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }

                                        itemsIndexed(
                                            visibleTracks,
                                            key = { _, track -> "folder_track_${track.id}" }
                                        ) { index, track ->
                                            TrackRowItem(
                                                track = track,
                                                isCurrentTrack = track.id == currentTrackId,
                                                isPlaying = isPlaying && track.id == currentTrackId,
                                                onClick = { onPlayTracks(visibleTracks, index) },
                                                onToggleFavorite = { onToggleFavorite(track) },
                                                onMoreClick = { onTrackMoreClick(track, null) },
                                                onSwipeQueueNext = onSwipeQueueNext?.let { fn -> { fn(track) } },
                                                onSwipeSecondaryAction = { onToggleFavorite(track) }
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (libraryState.folders.isEmpty()) {
                            StudioEmptyState(
                                icon = {
                                    Icon(
                                        Icons.Filled.FolderOpen,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                title = "No matching folders",
                                subtitle = if (libraryState.browseSearchQuery.isNotBlank()) {
                                    stringResource(R.string.empty_search_subtitle)
                                } else {
                                    stringResource(R.string.empty_library_subtitle)
                                }
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp + bottomOverlayPadding),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(libraryState.folders, key = { it.name }) { folder ->
                                    val isPaneSelected = (effectiveSelection as? BrowseSelection.Folder)?.name == folder.name
                                    Surface(
                                        color = if (isPaneSelected) {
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
                                                if (isPaneSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                                RoundedCornerShape(16.dp)
                                            )
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                if (useTwoPane) {
                                                    paneSelection = BrowseSelection.Folder(folder.name)
                                                } else {
                                                    onOpenFolder(folder.name)
                                                }
                                            }
                                            .testTag("folder_card_${folder.name}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.FolderOpen,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(14.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = folder.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${folder.trackCount} tracks • ${formatDurationMs(folder.totalDurationMs)}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BrowseTab.GENRES -> {
                        if (libraryState.genres.isEmpty()) {
                            StudioEmptyState(
                                icon = {
                                    Icon(
                                        Icons.Filled.Category,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                title = "No matching genres",
                                subtitle = if (libraryState.browseSearchQuery.isNotBlank()) {
                                    stringResource(R.string.empty_search_subtitle)
                                } else {
                                    stringResource(R.string.empty_library_subtitle)
                                }
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp + bottomOverlayPadding),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(libraryState.genres, key = { it.name }) { genre ->
                                    val isPaneSelected = (effectiveSelection as? BrowseSelection.Genre)?.name == genre.name
                                    Surface(
                                        color = if (isPaneSelected) {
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
                                                if (isPaneSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                                RoundedCornerShape(16.dp)
                                            )
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                if (useTwoPane) {
                                                    paneSelection = BrowseSelection.Genre(genre.name)
                                                } else {
                                                    onOpenGenre(genre.name)
                                                }
                                            }
                                            .testTag("genre_card_${genre.name}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TrackArtwork(
                                                albumArtUri = genre.coverArtUri,
                                                size = 48.dp,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(14.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = genre.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${genre.trackCount} tracks • ${formatDurationMs(genre.totalDurationMs)}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
        }

        if (!useTwoPane) {
            listPaneContent(Modifier.fillMaxSize())
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                listPaneContent(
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
                        .testTag("browse_detail_pane"),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = effectiveSelection,
                        transitionSpec = {
                            if (reduceMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (fadeIn(tween(190)) + slideInVertically(tween(190)) { it / 28 }) togetherWith
                                    fadeOut(tween(140))
                            }
                        },
                        label = "browse_two_pane_detail"
                    ) { activeSelection ->
                    when (activeSelection) {
                        is BrowseSelection.Album -> {
                            val tracks = libraryState.allTracks
                                .filter { "${it.album}||${it.artist}" == activeSelection.key }
                                .sortedWith(
                                    compareBy<AudioTrack>(
                                        { it.discNumber },
                                        { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE },
                                        { it.title.lowercase() }
                                    )
                                )
                            val album = libraryState.albums.find { it.key == activeSelection.key }
                            CollectionDetailScreen(
                                title = album?.title ?: "Album",
                                subtitle = album?.artist ?: "Unknown Artist",
                                coverArtUri = album?.albumArtUri,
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
                                albumYear = album?.year ?: 0,
                                showTrackNumbers = true,
                                bottomOverlayPadding = bottomOverlayPadding
                            )
                        }
                        is BrowseSelection.Artist -> {
                            val tracks = libraryState.allTracks.filter { it.artist == activeSelection.name }
                            CollectionDetailScreen(
                                title = activeSelection.name,
                                subtitle = "Artist Collection",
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
                        is BrowseSelection.Folder -> {
                            val tracks = libraryState.allTracks.filter { it.folderName == activeSelection.name }
                            CollectionDetailScreen(
                                title = activeSelection.name,
                                subtitle = "Device Folder",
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
                        is BrowseSelection.FolderPath -> {
                            val node = FolderTreeBuilder.findNode(libraryState.folderTreeRoot, activeSelection.relativePath)
                            val tracks = FolderTreeBuilder.collectTracksRecursive(node)
                            CollectionDetailScreen(
                                title = activeSelection.label,
                                subtitle = if (activeSelection.relativePath.isBlank()) "Library Root" else activeSelection.relativePath,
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
                        is BrowseSelection.Genre -> {
                            val tracks = libraryState.allTracks.filter {
                                it.genre.ifBlank { "Other / Unlabeled" } == activeSelection.name
                            }
                            CollectionDetailScreen(
                                title = activeSelection.name,
                                subtitle = "Genre Collection",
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
                        null -> {
                            StudioEmptyState(
                                icon = {
                                    Icon(
                                        Icons.Filled.LibraryMusic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                title = "Select an album, artist, folder, or genre",
                                subtitle = stringResource(R.string.empty_library_subtitle)
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}
