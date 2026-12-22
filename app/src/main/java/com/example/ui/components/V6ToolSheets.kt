package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.DuplicateGroup
import com.example.data.model.TrackBookmark
import com.example.ui.util.formatDurationMs
import com.example.ui.util.formatFileSize

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackBookmarksSheet(
    trackTitle: String,
    currentPositionMs: Long,
    bookmarks: List<TrackBookmark>,
    onAddBookmark: (String) -> Unit,
    onSeekToBookmark: (Long) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var noteInput by remember { mutableStateOf("") }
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("bookmarks_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Bookmark,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bookmarks_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = trackTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    placeholder = { Text(stringResource(R.string.bookmarks_note_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bookmark_note_input")
                )
                Button(
                    onClick = {
                        onAddBookmark(noteInput)
                        noteInput = ""
                    },
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("bookmark_add_button")
                ) {
                    Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = formatDurationMs(currentPositionMs),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            if (bookmarks.isEmpty()) {
                StudioEmptyState(
                    icon = {
                        Icon(
                            Icons.Filled.BookmarkAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    title = stringResource(R.string.bookmarks_empty_title),
                    subtitle = stringResource(R.string.bookmarks_empty_subtitle)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 100.dp, max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(bookmarks, key = { it.id }) { bm ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSeekToBookmark(bm.positionMs)
                                    onDismiss()
                                }
                                .testTag("bookmark_row_${bm.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = formatDurationMs(bm.positionMs),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = bm.label.ifBlank { "Drop marker" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onDeleteBookmark(bm.id) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("bookmark_delete_${bm.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete bookmark",
                                        tint = MaterialTheme.colorScheme.error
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

@Composable
fun BatchTagEditorDialog(
    selectedCount: Int,
    onDismiss: () -> Unit,
    onApply: (artist: String?, album: String?, genre: String?, year: Int?) -> Unit,
    onWriteToFiles: ((artist: String?, album: String?, genre: String?, year: Int?) -> Unit)? = null
) {
    var artist by remember { mutableStateOf("") }
    var album by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("") }
    var yearInput by remember { mutableStateOf("") }
    var writeToFiles by remember { mutableStateOf(false) }

    val parsedYear = yearInput.trim().toIntOrNull()?.takeIf { it > 0 }
    val hasAnyField = artist.isNotBlank() || album.isNotBlank() || genre.isNotBlank() || parsedYear != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(pluralStringResource(R.plurals.batch_edit_tags_title, selectedCount, selectedCount))
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .testTag("batch_tag_editor_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Leave any field blank to keep each track's existing tag.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Artist (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_tag_artist_input")
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text("Album (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_tag_album_input")
                )
                OutlinedTextField(
                    value = genre,
                    onValueChange = { genre = it },
                    label = { Text("Genre (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_tag_genre_input")
                )
                OutlinedTextField(
                    value = yearInput,
                    onValueChange = { raw -> yearInput = raw.filter { it.isDigit() }.take(4) },
                    label = { Text("Release Year (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_tag_year_input")
                )
                if (onWriteToFiles != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { writeToFiles = !writeToFiles }
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.action_write_to_file_toggle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = writeToFiles,
                            onCheckedChange = { writeToFiles = it },
                            modifier = Modifier.testTag("batch_tag_write_to_file_switch")
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = hasAnyField,
                onClick = {
                    val cleanArtist = artist.trim().takeIf { it.isNotEmpty() }
                    val cleanAlbum = album.trim().takeIf { it.isNotEmpty() }
                    val cleanGenre = genre.trim().takeIf { it.isNotEmpty() }
                    if (writeToFiles && onWriteToFiles != null) {
                        onWriteToFiles(cleanArtist, cleanAlbum, cleanGenre, parsedYear)
                    } else {
                        onApply(cleanArtist, cleanAlbum, cleanGenre, parsedYear)
                    }
                    onDismiss()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("batch_tag_apply_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicateTracksSheet(
    groups: List<DuplicateGroup>,
    onPlayTrack: (AudioTrack) -> Unit,
    onExcludeFolder: (String) -> Unit,
    onDismiss: () -> Unit,
    onExcludeFolders: (Set<String>) -> Unit = { folders -> folders.forEach(onExcludeFolder) },
    onDeleteDuplicateTracks: ((List<AudioTrack>) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bestIdsByGroup = remember(groups) {
        groups.associate { group ->
            val bestId = group.tracks.maxWithOrNull(
                compareBy<AudioTrack> { it.isLossless }
                    .thenBy { it.bitrateKbps ?: 0 }
                    .thenBy { it.sampleRateHz ?: 0 }
                    .thenBy { it.sizeBytes }
            )?.id
            group.key to bestId
        }
    }
    val lowerQualityTracks = remember(groups, bestIdsByGroup) {
        groups.flatMap { group ->
            val bestId = bestIdsByGroup[group.key]
            group.tracks.filter { it.id != bestId }
        }.distinctBy { it.id }
    }
    val reclaimableBytes = remember(lowerQualityTracks) {
        lowerQualityTracks.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    }
    val allTracksById = remember(groups) {
        groups.flatMap { it.tracks }.associateBy { it.id }
    }
    var selectedTrackIds by remember(groups) { mutableStateOf<Set<String>>(emptySet()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("duplicate_tracks_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.duplicates_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (groups.isNotEmpty()) {
                        Text(
                            text = "${groups.size} group(s) • ${formatFileSize(reclaimableBytes)} reclaimable",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("duplicate_summary_text")
                        )
                    }
                }
            }

            if (groups.isEmpty()) {
                StudioEmptyState(
                    icon = {
                        Icon(
                            Icons.Filled.ContentCopy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    title = stringResource(R.string.duplicates_empty_title),
                    subtitle = stringResource(R.string.duplicates_empty_subtitle)
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("duplicate_summary_bar"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedTrackIds.isNotEmpty(),
                        onClick = {
                            selectedTrackIds = if (selectedTrackIds.isEmpty()) {
                                lowerQualityTracks.map { it.id }.toSet()
                            } else {
                                emptySet()
                            }
                        },
                        leadingIcon = if (selectedTrackIds.isNotEmpty()) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else {
                            null
                        },
                        label = {
                            Text(
                                text = if (selectedTrackIds.isEmpty()) {
                                    stringResource(R.string.duplicates_select_lower_quality)
                                } else {
                                    stringResource(R.string.duplicates_clear_selection)
                                },
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("duplicate_select_lower_quality_button")
                    )
                    Text(
                        text = "${lowerQualityTracks.size} redundant",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(groups, key = { idx, g -> "${idx}_${g.key}" }) { idx, group ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                                .testTag("duplicate_group_$idx")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${group.tracks.size} copies • ${group.reason}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                val bestTrackId = bestIdsByGroup[group.key]
                                group.tracks.forEach { track ->
                                    val isBestCopy = track.id == bestTrackId
                                    val isSelected = selectedTrackIds.contains(track.id)
                                    val qualitySummary = buildString {
                                        append(track.codecShortName)
                                        track.bitrateKbps?.let { append(" ${it}kbps") }
                                        track.sampleRateHz?.takeIf { it > 0 }?.let {
                                            append(" • ${it / 1000}kHz")
                                        }
                                        append(" • ${formatFileSize(track.sizeBytes)}")
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(
                                                width = if (isBestCopy) 1.dp else 0.dp,
                                                color = if (isBestCopy) {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                                } else {
                                                    Color.Transparent
                                                },
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isSelected,
                                                onCheckedChange = { checked ->
                                                    selectedTrackIds = if (checked) {
                                                        selectedTrackIds + track.id
                                                    } else {
                                                        selectedTrackIds - track.id
                                                    }
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("duplicate_select_${track.id}")
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = track.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${track.folderName} • $qualitySummary",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (isBestCopy) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    shape = RoundedCornerShape(6.dp),
                                                    modifier = Modifier.testTag("duplicate_best_${track.id}")
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.duplicates_best_copy),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(
                                                onClick = { onPlayTrack(track) },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("duplicate_play_${track.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PlayArrow,
                                                    contentDescription = "Preview track",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { onExcludeFolder(track.folderName) },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("duplicate_exclude_${track.folderName}")
                                            ) {
                                                Text(stringResource(R.string.duplicates_exclude_folder), maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedTrackIds.isNotEmpty()) {
                    val selectedTracks = selectedTrackIds.mapNotNull { allTracksById[it] }
                    val selectedFolders = selectedTracks.map { it.folderName }.toSet()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .testTag("duplicate_batch_actions_bar"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onExcludeFolders(selectedFolders)
                                selectedTrackIds = emptySet()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("duplicate_batch_exclude_button")
                        ) {
                            Icon(Icons.Filled.FolderOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.duplicates_hide_folders_count, selectedFolders.size),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (onDeleteDuplicateTracks != null) {
                            Button(
                                onClick = { showDeleteConfirm = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("duplicate_batch_delete_button")
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.duplicates_delete_selected_count, selectedTracks.size),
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

    if (showDeleteConfirm && onDeleteDuplicateTracks != null) {
        val selectedTracks = selectedTrackIds.mapNotNull { allTracksById[it] }
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.duplicates_delete_confirm_title)) },
            text = {
                Text(pluralStringResource(R.plurals.duplicates_delete_confirm_body, selectedTracks.size, selectedTracks.size))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteDuplicateTracks(selectedTracks)
                        selectedTrackIds = emptySet()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("duplicate_delete_confirm_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            modifier = Modifier.testTag("duplicate_delete_confirm_dialog")
        )
    }
}
