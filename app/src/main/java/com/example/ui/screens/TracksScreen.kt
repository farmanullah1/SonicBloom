package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackSortOption
import com.example.ui.components.BatchSelectionBar
import com.example.ui.components.FilterRecoveryChipsRow
import com.example.ui.components.SonicBloomTopBar
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.StudioErrorBanner
import com.example.ui.components.TrackRowItem
import com.example.ui.components.liquidGlassSurface
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import com.example.data.model.FastScrollerStyle
import com.example.data.model.LibraryViewMode
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LocalStudioExt
import com.example.ui.viewmodel.LibraryUiState
import androidx.compose.ui.graphics.luminance

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TracksScreen(
    libraryState: LibraryUiState,
    currentTrackId: String?,
    isPlaying: Boolean,
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onFilterOptionChange: (TrackFilterOption) -> Unit,
    onSortOptionChange: (TrackSortOption) -> Unit,
    onToggleSortDirection: () -> Unit,
    onClearFilters: () -> Unit,
    onRescanLibrary: () -> Unit,
    onDismissError: () -> Unit,
    onImportAudioFiles: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit,
    onToggleFavorite: (AudioTrack) -> Unit,
    onTrackMoreClick: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier,
    selectedTrackIds: Set<String> = emptySet(),
    onToggleSelectTrack: (String) -> Unit = {},
    onSelectAllTracks: (List<AudioTrack>) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onBatchPlayNext: (List<AudioTrack>) -> Unit = {},
    onBatchAddToQueue: (List<AudioTrack>) -> Unit = {},
    onBatchOpenPlaylistPicker: () -> Unit = {},
    onSwipeQueueNext: ((AudioTrack) -> Unit)? = null,
    onSwipeToggleFavorite: ((AudioTrack) -> Unit)? = null,
    onOpenGlobalSearch: (() -> Unit)? = null,
    onBatchEditTags: ((List<AudioTrack>) -> Unit)? = null,
    onImportAudioFolder: () -> Unit = {},
    onResetMinDuration: () -> Unit = {},
    onClearExcludedFolders: () -> Unit = {},
    bottomOverlayPadding: Dp = 0.dp,
    onInspectSignalChain: ((AudioTrack) -> Unit)? = null,
    selectedAlbumMoodTag: String? = null,
    onSelectAlbumMoodTag: (String?) -> Unit = {}
) {
    val reduceMotion = LocalReduceMotion.current
    val ext = LocalStudioExt.current
    var multiSelectToggle by remember { mutableStateOf(false) }
    var hadSelectedItems by remember { mutableStateOf(false) }
    LaunchedEffect(selectedTrackIds) {
        if (selectedTrackIds.isNotEmpty()) {
            hadSelectedItems = true
        } else if (hadSelectedItems) {
            hadSelectedItems = false
            multiSelectToggle = false
        }
    }
    val isSelectionMode = selectedTrackIds.isNotEmpty() || multiSelectToggle
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val availableAlbumTags = remember(libraryState.albumTags) {
        libraryState.albumTags.values.flatten().distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    }
    val displayedTracks = remember(libraryState.filteredTracks, libraryState.albumTags, selectedAlbumMoodTag) {
        if (selectedAlbumMoodTag.isNullOrBlank()) {
            libraryState.filteredTracks
        } else {
            val matchingAlbumKeys = libraryState.albumTags.entries
                .filter { (_, tags) -> tags.any { it.equals(selectedAlbumMoodTag, ignoreCase = true) } }
                .map { it.key }
                .toSet()
            libraryState.filteredTracks.filter { track -> "${track.album}||${track.artist}" in matchingAlbumKeys }
        }
    }
    val playingIndex = remember(displayedTracks, currentTrackId) {
        if (currentTrackId == null) -1
        else displayedTracks.indexOfFirst { it.id == currentTrackId }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val showInlineTopActions = maxWidth >= 520.dp

        Column(modifier = Modifier.fillMaxSize()) {
            SonicBloomTopBar(
                title = stringResource(R.string.nav_tracks),
                subtitle = "${libraryState.filteredTracks.size} of ${libraryState.allTracks.size} audio files",
                themeMode = libraryState.themeMode,
                onCycleTheme = onCycleTheme,
                onOpenSettings = onOpenSettings,
                onOpenGlobalSearch = onOpenGlobalSearch,
                trailingAction = if (showInlineTopActions) {
                    {
                        TracksInlineTopActions(
                            onImportAudioFiles = onImportAudioFiles,
                            onImportAudioFolder = onImportAudioFolder,
                            onRescanLibrary = onRescanLibrary
                        )
                    }
                } else null
            )

            if (ext.showScreenHeaderBanner && !showInlineTopActions && !isSelectionMode) {
                TracksCompactActionsRow(
                    onImportAudioFiles = onImportAudioFiles,
                    onImportAudioFolder = onImportAudioFolder,
                    onRescanLibrary = onRescanLibrary
                )
            }

        if (libraryState.isScanning) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (libraryState.libraryError != null) {
            StudioErrorBanner(
                message = libraryState.libraryError,
                actionLabel = stringResource(R.string.action_retry),
                onAction = onRescanLibrary,
                onDismiss = onDismissError
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        val filterControlsBlock: @Composable () -> Unit = {
            Column {
                TracksFilterAndHeaderBar(
                    libraryState = libraryState,
                    isSelectionMode = isSelectionMode,
                    onSearchQueryChange = onSearchQueryChange,
                    onFilterOptionChange = onFilterOptionChange,
                    onSortOptionChange = onSortOptionChange,
                    onToggleSortDirection = onToggleSortDirection,
                    onToggleSelectMode = {
                        if (isSelectionMode) {
                            multiSelectToggle = false
                            onClearSelection()
                        } else {
                            multiSelectToggle = true
                        }
                    }
                )

                if (availableAlbumTags.isNotEmpty() || !selectedAlbumMoodTag.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("tracks_mood_tag_filter_row"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!selectedAlbumMoodTag.isNullOrBlank()) {
                            FilterChip(
                                selected = true,
                                onClick = { onSelectAlbumMoodTag(null) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(selectedAlbumMoodTag, maxLines = 1, softWrap = false) },
                                shape = CircleShape,
                                modifier = Modifier.testTag("tracks_mood_tag_clear_chip")
                            )
                        }
                        availableAlbumTags.filterNot { it.equals(selectedAlbumMoodTag, ignoreCase = true) }.forEach { tag ->
                            FilterChip(
                                selected = false,
                                onClick = { onSelectAlbumMoodTag(tag) },
                                label = { Text(tag, maxLines = 1, softWrap = false) },
                                shape = CircleShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.82f)
                                ),
                                modifier = Modifier.testTag("tracks_mood_tag_chip_${tag.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }
            }
        }

        val showStickyFilters = ext.stickyFilterBarEnabled || displayedTracks.isEmpty() || isSelectionMode
        if (showStickyFilters) {
            filterControlsBlock()
        }

        AnimatedVisibility(visible = isSelectionMode && displayedTracks.isNotEmpty()) {
            BatchSelectionBar(
                selectedCount = selectedTrackIds.size,
                onSelectAll = { onSelectAllTracks(displayedTracks) },
                onPlayNext = {
                    multiSelectToggle = false
                    onBatchPlayNext(displayedTracks)
                },
                onAddToQueue = {
                    multiSelectToggle = false
                    onBatchAddToQueue(displayedTracks)
                },
                onAddToPlaylist = {
                    onBatchOpenPlaylistPicker()
                },
                onEditTags = onBatchEditTags?.let { fn ->
                    { fn(displayedTracks) }
                },
                onClearSelection = {
                    multiSelectToggle = false
                    onClearSelection()
                }
            )
        }

        if (displayedTracks.isNotEmpty() && !isSelectionMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onPlayTracks(displayedTracks, 0) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("tracks_play_all_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_play_all),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = {
                        val idx = displayedTracks.indices.random()
                        onPlayTracks(displayedTracks, idx)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("tracks_shuffle_all_button")
                ) {
                    Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_shuffle_all),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (displayedTracks.isEmpty()) {
            TracksEmptyStateSection(
                libraryState = libraryState,
                onClearFilters = {
                    onSelectAlbumMoodTag(null)
                    onClearFilters()
                },
                onResetMinDuration = onResetMinDuration,
                onClearExcludedFolders = onClearExcludedFolders,
                onRequestAudioPermission = onRequestAudioPermission,
                onImportAudioFiles = onImportAudioFiles,
                modifier = Modifier.weight(1f)
            )
        } else {
            val isGridMode = ext.tracksViewMode == LibraryViewMode.GRID_2 || ext.tracksViewMode == LibraryViewMode.GRID_3
            val showFastScroll = !isGridMode &&
                ext.fastScrollerStyle != FastScrollerStyle.OFF &&
                displayedTracks.size >= 8 &&
                (libraryState.sortOption == TrackSortOption.TITLE || libraryState.sortOption == TrackSortOption.ARTIST)
            val sectionIndexMap = remember(displayedTracks, libraryState.sortOption) {
                val map = LinkedHashMap<Char, Int>()
                displayedTracks.forEachIndexed { idx, track ->
                    val rawKey = when (libraryState.sortOption) {
                        TrackSortOption.ARTIST -> track.artist
                        else -> track.title
                    }
                    val first = rawKey.trim().firstOrNull()?.uppercaseChar()
                    val bucket = if (first != null && first in 'A'..'Z') first else '#'
                    if (!map.containsKey(bucket)) {
                        map[bucket] = idx
                    }
                }
                map
            }
            var activeScrollLetter by remember { mutableStateOf<Char?>(null) }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (isGridMode) {
                    val cols = ext.tracksViewMode.columns.coerceIn(2, 3)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        modifier = Modifier.fillMaxSize().testTag("tracks_grid_view"),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 6.dp,
                            bottom = (if (playingIndex >= 0) 84.dp else 28.dp) + bottomOverlayPadding
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!showStickyFilters) {
                            item(key = "tracks_inline_filters", span = { GridItemSpan(cols) }) {
                                filterControlsBlock()
                            }
                        }
                        gridItemsIndexed(displayedTracks, key = { _, item -> item.id }) { index, track ->
                            val isCurrent = track.id == currentTrackId
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                        else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
                                    )
                                    .clickable {
                                        if (isSelectionMode) onToggleSelectTrack(track.id)
                                        else onPlayTracks(displayedTracks, index)
                                    }
                                    .padding(8.dp)
                                    .testTag("track_grid_item_${track.id}"),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TrackArtwork(
                                    albumArtUri = track.albumArtUri,
                                    size = if (cols == 3) 88.dp else 132.dp,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                )
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 4.dp,
                            bottom = (if (playingIndex >= 0) 84.dp else 28.dp) + bottomOverlayPadding,
                            end = if (showFastScroll) 26.dp else 0.dp
                        )
                    ) {
                        if (!showStickyFilters) {
                            item(key = "tracks_inline_filters") {
                                filterControlsBlock()
                            }
                        }
                        itemsIndexed(
                            displayedTracks,
                            key = { _, item -> item.id }
                        ) { index, track ->
                            val selected = selectedTrackIds.contains(track.id)
                            TrackRowItem(
                                track = track,
                                isCurrentTrack = track.id == currentTrackId,
                                isPlaying = isPlaying && track.id == currentTrackId,
                                onClick = {
                                    if (isSelectionMode) {
                                        onToggleSelectTrack(track.id)
                                    } else {
                                        onPlayTracks(displayedTracks, index)
                                    }
                                },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onMoreClick = { onTrackMoreClick(track) },
                                modifier = if (!reduceMotion) Modifier.animateItem() else Modifier,
                                selectionMode = isSelectionMode,
                                isSelected = selected,
                                onLongPress = {
                                    multiSelectToggle = true
                                    onToggleSelectTrack(track.id)
                                },
                                onSwipeQueueNext = onSwipeQueueNext?.let { fn -> { fn(track) } },
                                onSwipeSecondaryAction = onSwipeToggleFavorite?.let { fn -> { fn(track) } },
                                onInspectSignalChain = onInspectSignalChain
                            )
                        }
                    }
                }

                if (showFastScroll && sectionIndexMap.isNotEmpty()) {
                    AlphabetFastScrollRail(
                        letters = sectionIndexMap.keys.toList(),
                        activeLetter = activeScrollLetter,
                        onSelectLetter = { letter ->
                            activeScrollLetter = letter
                            sectionIndexMap[letter]?.let { idx ->
                                coroutineScope.launch { listState.scrollToItem(idx) }
                            }
                        },
                        onDragFinished = { activeScrollLetter = null },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 2.dp, top = 8.dp, bottom = 8.dp)
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = activeScrollLetter != null && ext.fastScrollerStyle == FastScrollerStyle.BUBBLE,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 44.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = CircleShape,
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = activeScrollLetter?.toString().orEmpty(),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (playingIndex >= 0) {
                    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                    FilledTonalButton(
                        onClick = {
                            coroutineScope.launch {
                                listState.animateScrollToItem(playingIndex)
                            }
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = if (showFastScroll) 34.dp else 16.dp, bottom = 14.dp + bottomOverlayPadding)
                            .height(48.dp)
                            .liquidGlassSurface(
                                shape = CircleShape,
                                isDark = isDark,
                                baseColor = MaterialTheme.colorScheme.primaryContainer,
                                surfaceAlpha = if (isDark) 0.72f else 0.90f,
                                accentColor = MaterialTheme.colorScheme.primary,
                                accentRimAlpha = 0.30f
                            )
                            .testTag("tracks_jump_to_playing_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_jump_to_playing),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
        }
    }
}

