package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.QueueDensity
import com.example.ui.theme.LocalStudioExt
import com.example.ui.util.formatDurationMs
import kotlin.math.roundToInt

@Composable
internal fun QueueItemRow(
    track: AudioTrack,
    index: Int,
    queueSize: Int,
    currentIndex: Int,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isPinned: Boolean,
    isDragging: Boolean,
    dragOffsetY: Float,
    dragEnabled: Boolean,
    swipeToRemoveEnabled: Boolean = false,
    rowKey: String,
    rowStepPx: Float,
    onJumpToIndex: (Int) -> Unit,
    onTogglePinTrack: (String) -> Unit,
    onMoveToPlayNext: (Int) -> Unit,
    onMoveToEnd: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onDragStart: (Int) -> Unit,
    onDragDelta: (Float, Int) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val ext = LocalStudioExt.current
    val rowPadV = when (ext.queueDensity) {
        QueueDensity.COMPACT -> 3.dp
        QueueDensity.STANDARD -> 8.dp
        QueueDensity.AIRY -> 13.dp
    }
    val artSize = when (ext.queueDensity) {
        QueueDensity.COMPACT -> 36.dp
        QueueDensity.STANDARD -> 44.dp
        QueueDensity.AIRY -> 52.dp
    }
    val latestIndex by rememberUpdatedState(index)
    val latestQueueSize by rememberUpdatedState(queueSize)
    var showStageMenu by remember { mutableStateOf(false) }

    val rowContent: @Composable () -> Unit = {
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
            .padding(start = 12.dp, end = 6.dp, top = rowPadV, bottom = rowPadV)
            .testTag("queue_item_row_$index"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dragEnabled) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .pointerInput(rowKey) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDragStart(latestIndex)
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                onDragDelta(dragAmount, rowStepPx.roundToInt().coerceAtLeast(1))
                            },
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragCancel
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
        } else {
            Spacer(modifier = Modifier.width(8.dp))
        }

        if (ext.queueShowArtwork) {
            TrackArtwork(
                albumArtUri = track.albumArtUri,
                size = artSize,
                shape = RoundedCornerShape(10.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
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
                    enabled = index < latestQueueSize - 1,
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
                    enabled = index < latestQueueSize - 1,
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

    if (swipeToRemoveEnabled && !isDragging) {
        val latestOnRemove by rememberUpdatedState(onRemoveIndex)
        val dismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                if (value == SwipeToDismissBoxValue.EndToStart) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    latestOnRemove(latestIndex)
                    true
                } else {
                    false
                }
            }
        )
        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromStartToEnd = false,
            enableDismissFromEndToStart = true,
            backgroundContent = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .background(
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.88f),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Swipe to remove from queue",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            content = { rowContent() }
        )
    } else {
        rowContent()
    }
}

@Composable
internal fun QueueHistoryRow(
    track: AudioTrack,
    index: Int,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag("queue_history_row_$index"),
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
