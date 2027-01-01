package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.QueueSnapshotSummary
import com.example.ui.theme.LocalStudioExt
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
    onDeleteQueueWorkspace: (Long) -> Unit = {},
    radioMoodLock: String? = null,
    radioSkippedArtists: Set<String> = emptySet(),
    currentArtistName: String? = null,
    onSetRadioMoodLock: ((String?) -> Unit)? = null,
    onToggleRadioSkippedArtist: ((String) -> Unit)? = null,
    onClearRadioSkippedArtists: (() -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    val ext = LocalStudioExt.current
    var showSavePlaylistDialog by remember { mutableStateOf(false) }
    var showSaveWorkspaceDialog by remember { mutableStateOf(false) }
    var showHistoryPanel by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val remainingDurationMs = remember(queue, currentIndex) {
        if (queue.isEmpty()) 0L
        else {
            val startIdx = currentIndex.coerceIn(0, queue.lastIndex)
            queue.subList(startIdx, queue.size).sumOf { it.durationMs.coerceAtLeast(0L) }
        }
    }
    val remainingCount = remember(queue, currentIndex) {
        if (queue.isEmpty()) 0
        else (queue.size - currentIndex.coerceIn(0, queue.lastIndex)).coerceAtLeast(0)
    }

    val indexedMatches = remember(queue, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            queue.mapIndexed { idx, track -> idx to track }
        } else {
            queue.mapIndexedNotNull { idx, track ->
                val hit = track.title.contains(q, ignoreCase = true) ||
                    track.artist.contains(q, ignoreCase = true) ||
                    track.album.contains(q, ignoreCase = true)
                if (hit) idx to track else null
            }
        }
    }
    val isFiltering = searchQuery.isNotBlank()

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.95f else 0.97f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = { WindowInsets.navigationBars }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        isDark = isDark,
                        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        surfaceAlpha = if (isDark) 0.56f else 0.80f,
                        accentColor = MaterialTheme.colorScheme.primary,
                        accentRimAlpha = 0.14f
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.up_next_label)} (${queue.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (queue.isNotEmpty() && ext.queueShowRemainingTotal) {
                        Text(
                            text = "$remainingCount left • ${formatDurationMs(remainingDurationMs)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("queue_remaining_time_label")
                        )
                    }
                }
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
                            Icon(Icons.Filled.Bookmarks, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.queue_save_workspace))
                        }
                        TextButton(
                            onClick = { showSavePlaylistDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("queue_save_playlist_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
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
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_clear_queue))
                        }
                    }
                }
            }

            if (queue.size >= 4 || isFiltering) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    placeholder = { Text("Filter queue by title, artist, or album") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear filter")
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .testTag("queue_search_input")
                )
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
            RadioSteeringSection(
                infiniteRadioEnabled = infiniteRadioEnabled,
                radioMoodLock = radioMoodLock,
                radioSkippedArtists = radioSkippedArtists,
                currentArtistName = currentArtistName,
                onSetRadioMoodLock = onSetRadioMoodLock,
                onToggleRadioSkippedArtist = onToggleRadioSkippedArtist,
                onClearRadioSkippedArtists = onClearRadioSkippedArtists
            )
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
                    icon = { Icon(Icons.Filled.Equalizer, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    title = stringResource(R.string.empty_queue_title),
                    subtitle = stringResource(R.string.empty_queue_subtitle)
                )
            } else if (indexedMatches.isEmpty()) {
                StudioEmptyState(
                    icon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    title = "No matching queued tracks",
                    subtitle = "Try a different title, artist, or album keyword."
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
                    itemsIndexed(indexedMatches, key = { _, pair -> rowKeys[pair.first] }) { _, (originalIndex, track) ->
                        QueueItemRow(
                            track = track,
                            index = originalIndex,
                            queueSize = queue.size,
                            currentIndex = currentIndex,
                            isCurrent = originalIndex == currentIndex,
                            isPlaying = isPlaying,
                            isPinned = pinnedTrackIds.contains(track.id),
                            isDragging = originalIndex == draggedIndex,
                            dragOffsetY = dragOffsetY,
                            dragEnabled = !isFiltering,
                            swipeToRemoveEnabled = ext.queueSwipeToRemoveEnabled && originalIndex != currentIndex && !pinnedTrackIds.contains(track.id),
                            rowKey = rowKeys[originalIndex],
                            rowStepPx = rowStepPx,
                            onJumpToIndex = onJumpToIndex,
                            onTogglePinTrack = onTogglePinTrack,
                            onMoveToPlayNext = onMoveToPlayNext,
                            onMoveToEnd = onMoveToEnd,
                            onMoveItem = onMoveItem,
                            onRemoveIndex = onRemoveIndex,
                            onDragStart = { startIdx ->
                                draggedIndex = startIdx
                                dragOffsetY = 0f
                                lastHapticStep = 0
                            },
                            onDragDelta = { dragAmount, stepPx ->
                                dragOffsetY += dragAmount
                                val currentStep = (dragOffsetY / stepPx).roundToInt()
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
                            Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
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
                    Column(modifier = Modifier.fillMaxWidth()) {
                        queueHistory.forEachIndexed { idx, track ->
                            QueueHistoryRow(
                                track = track,
                                index = idx,
                                onClick = {
                                    onJumpToHistoryTrack(track)
                                    onDismiss()
                                }
                            )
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
            onConfirm = onSaveQueueAsPlaylist
        )
    }

    if (showSaveWorkspaceDialog) {
        QueueWorkspaceNameDialog(
            onDismiss = { showSaveWorkspaceDialog = false },
            onConfirm = onSaveQueueWorkspace
        )
    }
}
