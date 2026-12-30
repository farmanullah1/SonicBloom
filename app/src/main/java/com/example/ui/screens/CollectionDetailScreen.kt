package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.PlaylistPlaybackOverride
import com.example.data.model.ThemePresetBundle
import com.example.ui.components.BatchSelectionBar
import com.example.ui.components.CollectionThemeOverrideDialog
import com.example.ui.components.PlaylistOverrideDialog
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.util.PlaylistHygieneHelper
import com.example.ui.util.PlaylistSmartSortMode
import kotlin.math.roundToInt

@Composable
fun CollectionDetailScreen(
    title: String,
    subtitle: String,
    coverArtUri: String?,
    tracks: List<AudioTrack>,
    currentTrackId: String?,
    isPlaying: Boolean,
    playlistContextId: Long? = null,
    onNavigateBack: () -> Unit,
    onOpenBatchTrackPicker: (() -> Unit)? = null,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit,
    onToggleFavorite: (AudioTrack) -> Unit,
    onTrackMoreClick: (AudioTrack, Long?) -> Unit,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    selectedTrackIds: Set<String> = emptySet(),
    onToggleSelectTrack: (String) -> Unit = {},
    onSelectAllTracks: (List<AudioTrack>) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onBatchPlayNext: (List<AudioTrack>) -> Unit = {},
    onBatchAddToQueue: (List<AudioTrack>) -> Unit = {},
    onBatchOpenPlaylistPicker: () -> Unit = {},
    onBatchRemoveFromPlaylist: ((Long) -> Unit)? = null,
    onSwipeQueueNext: ((AudioTrack) -> Unit)? = null,
    onSwipeToggleFavorite: ((AudioTrack) -> Unit)? = null,
    onRemoveTrackFromPlaylist: ((Long, String) -> Unit)? = null,
    onReorderPlaylistTracks: ((Long, Int, Int) -> Unit)? = null,
    onExportM3u: (() -> Unit)? = null,
    albumYear: Int = 0,
    showTrackNumbers: Boolean = false,
    onBatchEditTags: ((List<AudioTrack>) -> Unit)? = null,
    bottomOverlayPadding: Dp = 0.dp,
    themeOverridePresetName: String? = null,
    availableThemePresets: List<ThemePresetBundle> = emptyList(),
    onSelectThemeOverride: ((String?) -> Unit)? = null,
    onDeduplicatePlaylist: (() -> Unit)? = null,
    onSmartSortPlaylist: ((PlaylistSmartSortMode) -> Unit)? = null,
    onInspectSignalChain: ((AudioTrack) -> Unit)? = null,
    playlistOverride: PlaylistPlaybackOverride? = null,
    onSavePlaylistOverride: ((PlaylistPlaybackOverride) -> Unit)? = null,
    albumTags: List<String> = emptyList(),
    onToggleAlbumTag: ((String) -> Unit)? = null
) {
    val reduceMotion = LocalReduceMotion.current
    var showThemeOverrideDialog by remember { mutableStateOf(false) }
    var showAudioOverrideDialog by remember { mutableStateOf(false) }
    val duplicateCount = remember(tracks) { PlaylistHygieneHelper.findDuplicateIndices(tracks).size }
    var multiSelectToggle by remember(title, playlistContextId) { mutableStateOf(false) }
    var hadSelectedItems by remember(title, playlistContextId) { mutableStateOf(false) }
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
    val isCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 140
        }
    }
    val haptic = LocalHapticFeedback.current

    var draggedIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var lastHapticStep by remember { mutableIntStateOf(0) }
    val rowStepPx = with(LocalDensity.current) { 74.dp.toPx() }
    val latestTrackCount by rememberUpdatedState(tracks.size)
    val latestReorder by rememberUpdatedState(onReorderPlaylistTracks)

    Column(modifier = modifier.fillMaxSize()) {
        CollectionDetailTopBar(
            title = title,
            coverArtUri = coverArtUri,
            tracks = tracks,
            isCollapsed = isCollapsed,
            showBackButton = showBackButton,
            playlistContextId = playlistContextId,
            isSelectionMode = isSelectionMode,
            themeOverridePresetName = themeOverridePresetName,
            playlistOverride = playlistOverride,
            onNavigateBack = onNavigateBack,
            onPlayAll = { onPlayTracks(tracks, 0) },
            onExportM3u = onExportM3u,
            onOpenThemeOverride = onSelectThemeOverride?.let { { showThemeOverrideDialog = true } },
            onOpenAudioOverride = onSavePlaylistOverride?.let { { showAudioOverrideDialog = true } },
            onToggleSelectionMode = {
                if (isSelectionMode) {
                    multiSelectToggle = false
                    onClearSelection()
                } else {
                    multiSelectToggle = true
                }
            },
            onSmartSortPlaylist = onSmartSortPlaylist,
            onOpenBatchTrackPicker = onOpenBatchTrackPicker
        )

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            thickness = 1.dp
        )

        AnimatedVisibility(visible = isSelectionMode && tracks.isNotEmpty()) {
            BatchSelectionBar(
                selectedCount = selectedTrackIds.size,
                onSelectAll = { onSelectAllTracks(tracks) },
                onPlayNext = {
                    multiSelectToggle = false
                    onBatchPlayNext(tracks)
                },
                onAddToQueue = {
                    multiSelectToggle = false
                    onBatchAddToQueue(tracks)
                },
                onAddToPlaylist = onBatchOpenPlaylistPicker,
                onEditTags = onBatchEditTags?.let { fn -> { fn(tracks) } },
                onRemoveFromPlaylist = if (playlistContextId != null && onBatchRemoveFromPlaylist != null) {
                    {
                        multiSelectToggle = false
                        onBatchRemoveFromPlaylist(playlistContextId)
                    }
                } else null,
                onClearSelection = {
                    multiSelectToggle = false
                    onClearSelection()
                }
            )
        }

        if (playlistContextId != null && duplicateCount > 0 && onDeduplicatePlaylist != null) {
            CollectionDuplicateBanner(duplicateCount, onDeduplicatePlaylist)
        }

        if (tracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                StudioEmptyState(
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    title = "No tracks in this collection",
                    subtitle = "Add tracks from your library to start listening here.",
                    illustrationResId = R.drawable.img_empty_library_art,
                    illustrationContentDescription = stringResource(R.string.cd_empty_library_illustration),
                    action = if (playlistContextId != null && onOpenBatchTrackPicker != null) {
                        {
                            FilledTonalButton(
                                onClick = onOpenBatchTrackPicker,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("empty_detail_add_tracks")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_add_tracks))
                            }
                        }
                    } else null
                )
            }
        } else {
            val rowKeys = remember(tracks) {
                val counts = HashMap<String, Int>(tracks.size)
                tracks.map { track ->
                    val occ = (counts[track.id] ?: 0) + 1
                    counts[track.id] = occ
                    "${track.id}#$occ"
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp + bottomOverlayPadding)
            ) {
                item {
                    CollectionDetailHeroCard(
                        title = title,
                        subtitle = subtitle,
                        albumYear = albumYear,
                        coverArtUri = coverArtUri,
                        tracks = tracks,
                        onPlayAll = { onPlayTracks(tracks, 0) },
                        onShuffleAll = { onPlayTracks(tracks, tracks.indices.random()) },
                        albumTags = albumTags,
                        onToggleAlbumTag = onToggleAlbumTag
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                itemsIndexed(tracks, key = { idx, _ -> rowKeys[idx] }) { index, track ->
                    val isDragging = index == draggedIndex
                    val latestIndex by rememberUpdatedState(index)
                    val rowKey = rowKeys[index]
                    val secondaryAction: (() -> Unit)? = if (playlistContextId != null && onRemoveTrackFromPlaylist != null) {
                        { onRemoveTrackFromPlaylist(playlistContextId, track.id) }
                    } else if (onSwipeToggleFavorite != null) {
                        { onSwipeToggleFavorite(track) }
                    } else null

                    val handleComposable: (@Composable () -> Unit)? =
                        if (playlistContextId != null && onReorderPlaylistTracks != null && tracks.size > 1) {
                            {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .pointerInput(rowKey, playlistContextId) {
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    draggedIndex = latestIndex
                                                    dragOffsetY = 0f
                                                    lastHapticStep = 0
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onVerticalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetY += dragAmount
                                                    val currentStep = (dragOffsetY / rowStepPx).roundToInt()
                                                    if (currentStep != lastHapticStep) {
                                                        lastHapticStep = currentStep
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                },
                                                onDragEnd = {
                                                    val currentIdx = draggedIndex
                                                    if (currentIdx >= 0 && latestTrackCount > 1) {
                                                        val shift = (dragOffsetY / rowStepPx).roundToInt()
                                                        val targetIdx = (currentIdx + shift).coerceIn(0, latestTrackCount - 1)
                                                        if (targetIdx != currentIdx) {
                                                            latestReorder?.invoke(playlistContextId, currentIdx, targetIdx)
                                                        }
                                                    }
                                                    draggedIndex = -1
                                                    dragOffsetY = 0f
                                                    lastHapticStep = 0
                                                },
                                                onDragCancel = {
                                                    draggedIndex = -1
                                                    dragOffsetY = 0f
                                                    lastHapticStep = 0
                                                }
                                            )
                                        }
                                        .testTag("playlist_drag_handle_${track.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DragHandle,
                                        contentDescription = "Reorder track",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else null

                    TrackRowItem(
                        track = track,
                        isCurrentTrack = track.id == currentTrackId,
                        isPlaying = isPlaying && track.id == currentTrackId,
                        onClick = {
                            if (isSelectionMode) onToggleSelectTrack(track.id)
                            else onPlayTracks(tracks, index)
                        },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onMoreClick = { onTrackMoreClick(track, playlistContextId) },
                        modifier = (if (!reduceMotion && !isDragging) Modifier.animateItem() else Modifier)
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                                scaleX = if (isDragging) 1.02f else 1f
                                scaleY = if (isDragging) 1.02f else 1f
                            },
                        selectionMode = isSelectionMode,
                        isSelected = selectedTrackIds.contains(track.id),
                        onLongPress = {
                            multiSelectToggle = true
                            onToggleSelectTrack(track.id)
                        },
                        onSwipeQueueNext = onSwipeQueueNext?.let { fn -> { fn(track) } },
                        onSwipeSecondaryAction = secondaryAction,
                        swipeSecondaryIsRemove = playlistContextId != null && onRemoveTrackFromPlaylist != null,
                        showTrackNumberBadge = showTrackNumbers,
                        dragHandle = handleComposable,
                        onInspectSignalChain = onInspectSignalChain
                    )
                }
            }
        }
    }

    if (showThemeOverrideDialog && onSelectThemeOverride != null) {
        CollectionThemeOverrideDialog(
            collectionTitle = title,
            currentPresetName = themeOverridePresetName,
            availablePresets = availableThemePresets,
            onSelectPreset = onSelectThemeOverride,
            onDismiss = { showThemeOverrideDialog = false }
        )
    }

    if (showAudioOverrideDialog && playlistContextId != null && onSavePlaylistOverride != null) {
        PlaylistOverrideDialog(
            playlistName = title,
            currentOverride = playlistOverride ?: PlaylistPlaybackOverride(),
            onSave = onSavePlaylistOverride,
            onClear = { onSavePlaylistOverride(PlaylistPlaybackOverride()) },
            onDismiss = { showAudioOverrideDialog = false }
        )
    }
}
