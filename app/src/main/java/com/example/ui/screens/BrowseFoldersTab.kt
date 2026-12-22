package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.ui.components.FilterRecoveryChipsRow
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.TrackRowItem
import com.example.ui.util.FolderTreeBuilder
import com.example.ui.util.formatDurationMs
import com.example.ui.viewmodel.LibraryUiState

@Composable
internal fun BrowseFoldersTab(
    libraryState: LibraryUiState,
    currentFolderPath: String,
    useTwoPane: Boolean,
    effectiveSelection: BrowseSelection?,
    currentTrackId: String?,
    isPlaying: Boolean,
    onFolderPathChange: (String) -> Unit,
    onSelectPane: (BrowseSelection) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenFolderPath: ((folderName: String, relativePath: String) -> Unit)?,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit,
    onToggleFavorite: (AudioTrack) -> Unit,
    onTrackMoreClick: (AudioTrack, Long?) -> Unit,
    onSwipeQueueNext: ((AudioTrack) -> Unit)?,
    onResetMinDuration: () -> Unit,
    onClearExcludedFolders: () -> Unit,
    bottomOverlayPadding: Dp,
    emptyModifier: Modifier
) {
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
                                onFolderPathChange("")
                                if (useTwoPane) {
                                    onSelectPane(BrowseSelection.FolderPath("", "Library"))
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
                                    onFolderPathChange(segPath)
                                    if (useTwoPane) {
                                        onSelectPane(BrowseSelection.FolderPath(segPath, seg))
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
                    subtitle = stringResource(R.string.empty_search_subtitle),
                    recoveryContent = if (libraryState.minTrackDurationSec > 0 || libraryState.excludedFolders.isNotEmpty()) {
                        {
                            FilterRecoveryChipsRow(
                                minTrackDurationSec = libraryState.minTrackDurationSec,
                                excludedFolderCount = libraryState.excludedFolders.size,
                                onResetMinDuration = onResetMinDuration,
                                onClearExcludedFolders = onClearExcludedFolders
                            )
                        }
                    } else null,
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = bottomOverlayPadding)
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
                                    onFolderPathChange(child.fullPath)
                                    if (useTwoPane) {
                                        onSelectPane(BrowseSelection.FolderPath(child.fullPath, child.name))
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
            },
            recoveryContent = if (libraryState.minTrackDurationSec > 0 || libraryState.excludedFolders.isNotEmpty()) {
                {
                    FilterRecoveryChipsRow(
                        minTrackDurationSec = libraryState.minTrackDurationSec,
                        excludedFolderCount = libraryState.excludedFolders.size,
                        onResetMinDuration = onResetMinDuration,
                        onClearExcludedFolders = onClearExcludedFolders
                    )
                }
            } else null,
            modifier = emptyModifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = bottomOverlayPadding)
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
                                onSelectPane(BrowseSelection.Folder(folder.name))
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
