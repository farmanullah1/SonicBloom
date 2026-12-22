package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.QueueSnapshotSummary
import com.example.ui.util.formatDurationMs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QueueBottomSheet(
    queue: List<AudioTrack>,
    currentIndex: Int,
    isPlaying: Boolean,
    onDismiss: () -> Unit,
    onJumpToIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSaveQueueAsPlaylist: (String) -> Unit = {},
    isDuplicatePlaylistName: (String) -> Boolean = { false },
    infiniteRadioEnabled: Boolean = false,
    onToggleInfiniteRadio: (Boolean) -> Unit = {},
    queueHistory: List<AudioTrack> = emptyList(),
    onJumpToHistoryTrack: (AudioTrack) -> Unit = {},
    onClearHistory: () -> Unit = {},
    pinnedTrackIds: Set<String> = emptySet(),
    onTogglePinTrack: (String) -> Unit = {},
    onMoveToPlayNext: (Int) -> Unit = {},
    onMoveToEnd: (Int) -> Unit = {},
    onClearUnpinned: (() -> Unit)? = null,
    queueSnapshots: List<QueueSnapshotSummary> = emptyList(),
    onSaveQueueWorkspace: (String) -> Unit = {},
    onRestoreQueueWorkspace: (Long) -> Unit = {},
    onDeleteQueueWorkspace: (Long) -> Unit = {}
) {
    val haptics = LocalHapticFeedback.current
    var showSavePlaylistDialog by remember { mutableStateOf(false) }
    var showSaveWorkspaceDialog by remember { mutableStateOf(false) }
    var showHistoryPanel by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = { WindowInsets.navigationBars }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${stringResource(R.string.up_next_label)} (${queue.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (queue.isNotEmpty()) {
                    val hasPinned = pinnedTrackIds.any { id -> queue.any { it.id == id } }
                    val hasUnpinnedNonCurrent = queue.indices.any { idx ->
                        idx != currentIndex && !pinnedTrackIds.contains(queue[idx].id)
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (onClearUnpinned != null && hasPinned && hasUnpinnedNonCurrent) {
                            TextButton(
                                onClick = onClearUnpinned,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("queue_clear_unpinned_button")
                            ) {
                                Text(stringResource(R.string.queue_clear_unpinned))
                            }
                        }
                        TextButton(
                            onClick = { showSaveWorkspaceDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("queue_save_workspace_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bookmarks,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.queue_save_workspace))
                        }
                        TextButton(
                            onClick = { showSavePlaylistDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("queue_save_playlist_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save")
                        }
                        TextButton(
                            onClick = {
                                onClearQueue()
                                onDismiss()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("queue_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_clear_queue))
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.infinite_radio_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.infinite_radio_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = infiniteRadioEnabled,
                    onCheckedChange = onToggleInfiniteRadio,
                    modifier = Modifier.testTag("queue_infinite_radio_switch")
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            if (queueSnapshots.isNotEmpty()) {
                QueueWorkspacesStrip(
                    queueSnapshots = queueSnapshots,
                    onRestoreWorkspace = onRestoreQueueWorkspace,
                    onDeleteWorkspace = onDeleteQueueWorkspace
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            }

            if (queue.isEmpty()) {
                StudioEmptyState(
                    icon = {
                        Icon(
                            Icons.Filled.Equalizer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    title = stringResource(R.string.empty_queue_title),
                    subtitle = stringResource(R.string.empty_queue_subtitle)
                )
            } else {
                var draggedIndex by remember { mutableIntStateOf(-1) }
                var dragOffsetY by remember { mutableFloatStateOf(0f) }
                var lastHapticStep by remember { mutableIntStateOf(0) }
                val rowStepPx = with(LocalDensity.current) { 64.dp.toPx() }
                val latestQueueSize by rememberUpdatedState(queue.size)
                val latestMoveItem by rememberUpdatedState(onMoveItem)
                val rowKeys = remember(queue) {
                    val counts = HashMap<String, Int>(queue.size)
                    queue.map { track ->
                        val occ = (counts[track.id] ?: 0) + 1
                        counts[track.id] = occ
                        "${track.id}#$occ"
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 80.dp, max = 280.dp)
                ) {
                    itemsIndexed(queue, key = { index, _ -> rowKeys[index] }) { index, track ->
                        val isCurrent = index == currentIndex
                        val isPinned = pinnedTrackIds.contains(track.id)
                        val isDragging = index == draggedIndex
                        val latestIndex by rememberUpdatedState(index)
                        val rowKey = rowKeys[index]
                        var showStageMenu by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragging) 1f else 0f)
                                .graphicsLayer {
                                    translationY = if (isDragging) dragOffsetY else 0f
                                    scaleX = if (isDragging) 1.02f else 1f
                                    scaleY = if (isDragging) 1.02f else 1f
                                }
                                .background(
                                    if (isDragging) MaterialTheme.colorScheme.surfaceContainerHigh
                                    else Color.Transparent
                                )
                                .clickable { onJumpToIndex(index) }
                                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .pointerInput(rowKey) {
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                draggedIndex = latestIndex
                                                dragOffsetY = 0f
                                                lastHapticStep = 0
                                            },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetY += dragAmount
                                                val currentStep = (dragOffsetY / rowStepPx).roundToInt()
                                                if (currentStep != lastHapticStep) {
                                                    lastHapticStep = currentStep
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            },
                                            onDragEnd = {
                                                val currentPos = draggedIndex
                                                if (currentPos >= 0 && latestQueueSize > 1) {
                                                    val shift = (dragOffsetY / rowStepPx).roundToInt()
                                                    val targetPos = (currentPos + shift).coerceIn(0, latestQueueSize - 1)
                                                    if (targetPos != currentPos) {
                                                        latestMoveItem(currentPos, targetPos)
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
                                    .testTag("queue_drag_handle_$index"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DragHandle,
                                    contentDescription = "Drag to reorder",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            TrackArtwork(
                                albumArtUri = track.albumArtUri,
                                size = 44.dp,
                                shape = RoundedCornerShape(10.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isPinned) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.testTag("queue_pinned_badge_$index")
                                        ) {
                                            Text(
                                                text = stringResource(R.string.queue_pinned_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${track.artist} • ${formatDurationMs(track.durationMs)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isCurrent) {
                                PlayingWaveformIndicator(isPlaying = isPlaying)
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            IconButton(
                                onClick = { onTogglePinTrack(track.id) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("queue_pin_$index")
                            ) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = stringResource(
                                        if (isPinned) R.string.queue_unpin_track else R.string.queue_pin_track
                                    ),
                                    tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showStageMenu = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("queue_stage_menu_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = "Queue staging actions",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showStageMenu,
                                    onDismissRequest = { showStageMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.queue_move_play_next)) },
                                        enabled = index != currentIndex && currentIndex >= 0,
                                        onClick = {
                                            showStageMenu = false
                                            onMoveToPlayNext(index)
                                        },
                                        modifier = Modifier.testTag("queue_play_next_$index")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.queue_move_last)) },
                                        enabled = index < queue.lastIndex,
                                        onClick = {
                                            showStageMenu = false
                                            onMoveToEnd(index)
                                        },
                                        modifier = Modifier.testTag("queue_move_end_$index")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Move up") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.ArrowUpward,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        enabled = index > 0,
                                        onClick = {
                                            showStageMenu = false
                                            onMoveItem(index, index - 1)
                                        },
                                        modifier = Modifier.testTag("queue_move_up_$index")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Move down") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.ArrowDownward,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        enabled = index < queue.lastIndex,
                                        onClick = {
                                            showStageMenu = false
                                            onMoveItem(index, index + 1)
                                        },
                                        modifier = Modifier.testTag("queue_move_down_$index")
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onRemoveIndex(index) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("queue_remove_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Remove from queue",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (queueHistory.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showHistoryPanel = !showHistoryPanel }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("queue_history_toggle"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${stringResource(R.string.queue_history_title)} (${queueHistory.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (showHistoryPanel) "Hide" else "Show",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                    TextButton(
                        onClick = onClearHistory,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("queue_history_clear")
                    ) {
                        Text(stringResource(R.string.queue_history_clear))
                    }
                }
                if (showHistoryPanel) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        queueHistory.forEachIndexed { idx, track ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        onJumpToHistoryTrack(track)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 20.dp, vertical = 8.dp)
                                    .testTag("queue_history_row_$idx"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TrackArtwork(
                                    albumArtUri = track.albumArtUri,
                                    size = 38.dp,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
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
                    }
                }
            }
        }
    }

    if (showSavePlaylistDialog) {
        PlaylistNameDialog(
            title = stringResource(R.string.action_save_queue_playlist),
            isDuplicateName = isDuplicatePlaylistName,
            onDismiss = { showSavePlaylistDialog = false },
            onConfirm = { name ->
                onSaveQueueAsPlaylist(name)
            }
        )
    }

    if (showSaveWorkspaceDialog) {
        QueueWorkspaceNameDialog(
            onDismiss = { showSaveWorkspaceDialog = false },
            onConfirm = onSaveQueueWorkspace
        )
    }
}
