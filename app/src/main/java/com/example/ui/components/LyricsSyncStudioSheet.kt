package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.contrastOnAccent
import com.example.ui.util.LyricsSyncCodec
import com.example.ui.util.SyncStudioLine
import com.example.ui.util.formatDurationMs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsSyncStudioSheet(
    trackTitle: String,
    initialRawLyrics: String,
    currentPositionMs: Long,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSaveLyrics: (rawLrc: String, isSynced: Boolean) -> Unit,
    onExportLrc: (rawLrc: String) -> Unit,
    onDismiss: () -> Unit,
    onEmbedInFile: ((rawLrc: String, isSynced: Boolean) -> Unit)? = null,
    onSaveSidecarLrc: ((rawLrc: String, isSynced: Boolean) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialLines = remember(initialRawLyrics) {
        LyricsSyncCodec.parseEditableLines(initialRawLyrics)
    }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Edit Text, 1 = Tap to Sync
    var rawText by remember(initialRawLyrics) {
        mutableStateOf(
            if (initialLines.isNotEmpty()) {
                initialLines.joinToString("\n") { it.text }
            } else {
                initialRawLyrics
            }
        )
    }
    var syncLines by remember(initialRawLyrics) {
        mutableStateOf(initialLines)
    }
    var cursorIndex by remember(initialRawLyrics) {
        mutableIntStateOf(
            initialLines.indexOfFirst { it.timestampMs == null }.let { if (it >= 0) it else 0 }
        )
    }
    val undoStack = remember { mutableStateListOf<Pair<Int, Long?>>() }

    fun rebuildSyncLinesFromRawText() {
        val existingByIndex = syncLines
        val parsed = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { idx, lineText ->
                val clean = LyricsSyncCodec.parseEditableLines(lineText).firstOrNull()?.text ?: lineText
                val existingTs = existingByIndex.getOrNull(idx)
                    ?.takeIf { it.text == clean }
                    ?.timestampMs
                    ?: LyricsSyncCodec.parseEditableLines(lineText).firstOrNull()?.timestampMs
                SyncStudioLine(text = clean, timestampMs = existingTs)
            }
        syncLines = parsed
        cursorIndex = parsed.indexOfFirst { it.timestampMs == null }.let {
            if (it >= 0) it else 0
        }.coerceIn(0, (parsed.size - 1).coerceAtLeast(0))
    }

    fun resolveEncodedPayload(): Pair<String, Boolean> {
        if (activeTab == 0) {
            rebuildSyncLinesFromRawText()
        }
        val currentLines = syncLines
        val hasTimestamps = currentLines.any { it.timestampMs != null }
        val encoded = if (hasTimestamps) {
            LyricsSyncCodec.encodeLrc(currentLines)
        } else {
            currentLines.joinToString("\n") { it.text }
        }
        return encoded to hasTimestamps
    }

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
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("lyrics_sync_studio_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lyrics,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.lyrics_studio_title),
                            style = MaterialTheme.typography.titleLarge,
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

                TextButton(
                    onClick = {
                        val (encoded, _) = resolveEncodedPayload()
                        if (encoded.isNotBlank()) onExportLrc(encoded)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("lyrics_studio_export_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.lyrics_studio_export), maxLines = 1)
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("lyrics_studio_tab_edit")
                ) {
                    Text(stringResource(R.string.lyrics_studio_tab_edit), maxLines = 1)
                }
                SegmentedButton(
                    selected = activeTab == 1,
                    onClick = {
                        rebuildSyncLinesFromRawText()
                        activeTab = 1
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("lyrics_studio_tab_sync")
                ) {
                    Text(stringResource(R.string.lyrics_studio_tab_sync), maxLines = 1)
                }
            }

            if (activeTab == 0) {
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Lyrics lines (one per line)") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lyrics_studio_text_input")
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable(onClick = onTogglePlayPause)
                                .testTag("lyrics_studio_play_pause"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = contrastOnAccent(MaterialTheme.colorScheme.primary)
                            )
                        }
                        Column {
                            Text(
                                text = formatDurationMs(currentPositionMs),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (syncLines.isEmpty()) "Add lines in Edit Text first" else "Line ${cursorIndex + 1} of ${syncLines.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            enabled = undoStack.isNotEmpty(),
                            onClick = {
                                val last = undoStack.removeAt(undoStack.lastIndex)
                                val idx = last.first
                                if (idx in syncLines.indices) {
                                    syncLines = syncLines.toMutableList().also {
                                        it[idx] = it[idx].copy(timestampMs = last.second)
                                    }
                                    cursorIndex = idx
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("lyrics_studio_undo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = stringResource(R.string.lyrics_studio_undo)
                            )
                        }

                        Button(
                            enabled = syncLines.isNotEmpty() && cursorIndex in syncLines.indices,
                            onClick = {
                                val targetIdx = cursorIndex
                                if (targetIdx in syncLines.indices) {
                                    val prev = syncLines[targetIdx].timestampMs
                                    undoStack.add(targetIdx to prev)
                                    syncLines = syncLines.toMutableList().also {
                                        it[targetIdx] = it[targetIdx].copy(timestampMs = currentPositionMs.coerceAtLeast(0L))
                                    }
                                    if (targetIdx < syncLines.lastIndex) {
                                        cursorIndex = targetIdx + 1
                                    }
                                }
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("lyrics_studio_stamp_button")
                        ) {
                            Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.lyrics_studio_stamp_next), maxLines = 1)
                        }
                    }
                }

                if (syncLines.isEmpty()) {
                    Text(
                        text = "Switch to Edit Text and paste or type lyric lines to begin timestamping.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(syncLines) { idx, line ->
                            val isSelected = idx == cursorIndex
                            val rowShape = RoundedCornerShape(12.dp)
                            Surface(
                                shape = rowShape,
                                color = Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlassSurface(
                                        shape = rowShape,
                                        isDark = isDark,
                                        baseColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                        surfaceAlpha = if (isSelected) 0.65f else if (isDark) 0.52f else 0.78f,
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        accentRimAlpha = if (isSelected) 0.30f else 0.08f
                                    )
                                    .clip(rowShape)
                                    .clickable {
                                        cursorIndex = idx
                                        line.timestampMs?.let(onSeekTo)
                                    }
                                    .testTag("lyrics_studio_line_$idx")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = line.timestampMs?.let { LyricsSyncCodec.formatLrcTimestamp(it) } ?: "[--:--.--]",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = if (line.timestampMs != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = line.text,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (onSaveSidecarLrc != null) {
                OutlinedButton(
                    onClick = {
                        val (encoded, synced) = resolveEncodedPayload()
                        if (encoded.isNotBlank()) onSaveSidecarLrc(encoded, synced)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("lyrics_studio_save_sidecar_button")
                ) {
                    Text(
                        text = stringResource(R.string.lyrics_studio_save_sidecar),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(stringResource(R.string.action_cancel), maxLines = 1)
                }
                if (onEmbedInFile != null) {
                    OutlinedButton(
                        onClick = {
                            val (encoded, synced) = resolveEncodedPayload()
                            if (encoded.isNotBlank()) {
                                onEmbedInFile(encoded, synced)
                                onDismiss()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("lyrics_studio_write_file_button")
                    ) {
                        Text(
                            text = stringResource(R.string.lyrics_studio_embed_file),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Button(
                    onClick = {
                        val (encoded, synced) = resolveEncodedPayload()
                        onSaveLyrics(encoded, synced)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("lyrics_studio_save_button")
                ) {
                    Text(stringResource(R.string.action_save), maxLines = 1)
                }
            }
        }
    }
}
