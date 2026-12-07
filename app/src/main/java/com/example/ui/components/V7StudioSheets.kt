package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.HomeSectionConfig
import com.example.data.model.HomeSectionKey
import com.example.data.model.SmartPlaylistRule
import com.example.data.model.SmartPlaylistRuleSet
import com.example.data.model.SmartRuleField
import com.example.data.model.defaultHomeLayout
import com.example.ui.theme.contrastOnAccent
import com.example.ui.util.LyricsSyncCodec
import com.example.ui.util.SmartPlaylistEvaluator
import com.example.ui.util.SyncStudioLine
import com.example.ui.util.formatDurationMs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartPlaylistBuilderSheet(
    allTracks: List<AudioTrack>,
    onSave: (id: Long, name: String, ruleSet: SmartPlaylistRuleSet) -> Unit,
    onDismiss: () -> Unit,
    initialPlaylist: CustomSmartPlaylist? = null,
    onDelete: ((Long) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(initialPlaylist?.id) {
        mutableStateOf(initialPlaylist?.name ?: "")
    }
    var matchAll by remember(initialPlaylist?.id) {
        mutableStateOf(initialPlaylist?.ruleSet?.matchAll ?: true)
    }
    val rules = remember(initialPlaylist?.id) {
        mutableStateListOf<SmartPlaylistRule>().apply {
            val existing = initialPlaylist?.ruleSet?.rules.orEmpty()
            if (existing.isNotEmpty()) {
                addAll(existing)
            } else {
                add(SmartPlaylistRule(SmartRuleField.RATING_AT_LEAST, "4"))
            }
        }
    }

    val currentRuleSet = SmartPlaylistRuleSet(matchAll = matchAll, rules = rules.toList())
    val matchingCount = remember(allTracks, matchAll, rules.toList()) {
        SmartPlaylistEvaluator.matchingTracks(allTracks, currentRuleSet).size
    }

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("smart_builder_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.smart_mix_builder_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.testTag("smart_builder_match_count")
                ) {
                    Text(
                        text = "$matchingCount tracks",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.smart_mix_name_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_builder_name_input")
            )

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_builder_match_toggle")
            ) {
                SegmentedButton(
                    selected = matchAll,
                    onClick = { matchAll = true },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("smart_builder_match_all")
                ) {
                    Text(stringResource(R.string.smart_mix_match_all), maxLines = 1)
                }
                SegmentedButton(
                    selected = !matchAll,
                    onClick = { matchAll = false },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("smart_builder_match_any")
                ) {
                    Text(stringResource(R.string.smart_mix_match_any), maxLines = 1)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rules.forEachIndexed { idx, rule ->
                    var fieldMenuOpen by remember(idx, rule.field) { mutableStateOf(false) }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .testTag("smart_builder_rule_$idx")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    OutlinedButton(
                                        onClick = { fieldMenuOpen = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("smart_builder_rule_field_$idx")
                                    ) {
                                        Text(
                                            text = rule.field.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = fieldMenuOpen,
                                        onDismissRequest = { fieldMenuOpen = false }
                                    ) {
                                        SmartRuleField.entries.forEach { candidate ->
                                            DropdownMenuItem(
                                                text = { Text(candidate.label) },
                                                onClick = {
                                                    fieldMenuOpen = false
                                                    val defaultVal = when (candidate) {
                                                        SmartRuleField.RATING_AT_LEAST -> "4"
                                                        SmartRuleField.LOSSLESS_ONLY -> "true"
                                                        SmartRuleField.YEAR_AT_LEAST -> "2020"
                                                        SmartRuleField.YEAR_RANGE -> "2010-2024"
                                                        SmartRuleField.ADDED_WITHIN_DAYS -> "30"
                                                        SmartRuleField.BITRATE_AT_LEAST -> "320"
                                                        SmartRuleField.NEVER_PLAYED -> "true"
                                                        SmartRuleField.MIN_PLAYS -> "3"
                                                        SmartRuleField.MAX_PLAYS -> "0"
                                                        SmartRuleField.MIN_DURATION_MIN -> "10"
                                                        else -> ""
                                                    }
                                                    rules[idx] = SmartPlaylistRule(candidate, defaultVal)
                                                }
                                            )
                                        }
                                    }
                                }
                                if (rules.size > 1) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    IconButton(
                                        onClick = { rules.removeAt(idx) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("smart_builder_rule_remove_$idx")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove rule",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            when (rule.field) {
                                SmartRuleField.LOSSLESS_ONLY -> {
                                    val isTrue = rule.value.lowercase() != "false"
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = isTrue,
                                            onClick = { rules[idx] = rule.copy(value = "true") },
                                            label = { Text("Lossless (FLAC/WAV)") }
                                        )
                                        FilterChip(
                                            selected = !isTrue,
                                            onClick = { rules[idx] = rule.copy(value = "false") },
                                            label = { Text("Lossy (MP3/AAC)") }
                                        )
                                    }
                                }
                                SmartRuleField.NEVER_PLAYED -> {
                                    val isUnplayed = rule.value.lowercase() != "false"
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = isUnplayed,
                                            onClick = { rules[idx] = rule.copy(value = "true") },
                                            label = { Text("Unplayed only") }
                                        )
                                        FilterChip(
                                            selected = !isUnplayed,
                                            onClick = { rules[idx] = rule.copy(value = "false") },
                                            label = { Text("Played >= 1x") }
                                        )
                                    }
                                }
                                SmartRuleField.RATING_AT_LEAST -> {
                                    val stars = rule.value.toIntOrNull()?.coerceIn(1, 5) ?: 4
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState())
                                    ) {
                                        (1..5).forEach { level ->
                                            FilterChip(
                                                selected = stars == level,
                                                onClick = { rules[idx] = rule.copy(value = level.toString()) },
                                                label = { Text("$level★+") },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                                )
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    val isNumeric = rule.field == SmartRuleField.MIN_PLAYS ||
                                        rule.field == SmartRuleField.MAX_PLAYS ||
                                        rule.field == SmartRuleField.MIN_DURATION_MIN ||
                                        rule.field == SmartRuleField.YEAR_AT_LEAST ||
                                        rule.field == SmartRuleField.ADDED_WITHIN_DAYS ||
                                        rule.field == SmartRuleField.BITRATE_AT_LEAST
                                    val isYearRange = rule.field == SmartRuleField.YEAR_RANGE
                                    OutlinedTextField(
                                        value = rule.value,
                                        onValueChange = { input ->
                                            val cleaned = when {
                                                isNumeric -> input.filter { it.isDigit() }
                                                isYearRange -> input.filter { it.isDigit() || it == '-' || it == ' ' }
                                                else -> input
                                            }
                                            rules[idx] = rule.copy(value = cleaned)
                                        },
                                        label = {
                                            Text(
                                                when (rule.field) {
                                                    SmartRuleField.GENRE_CONTAINS -> "Genre keyword"
                                                    SmartRuleField.MOOD_CONTAINS -> "Mood tag (e.g. Chill)"
                                                    SmartRuleField.ARTIST_CONTAINS -> "Artist name keyword"
                                                    SmartRuleField.YEAR_AT_LEAST -> "Minimum release year (e.g. 2020)"
                                                    SmartRuleField.YEAR_RANGE -> "Year range (e.g. 1990-1999)"
                                                    SmartRuleField.ADDED_WITHIN_DAYS -> "Added within last N days"
                                                    SmartRuleField.BITRATE_AT_LEAST -> "Minimum bitrate (kbps, e.g. 320)"
                                                    SmartRuleField.MIN_PLAYS -> "Minimum plays"
                                                    SmartRuleField.MAX_PLAYS -> "Maximum plays"
                                                    SmartRuleField.MIN_DURATION_MIN -> "Minutes"
                                                    else -> "Value"
                                                }
                                            )
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = if (isNumeric) KeyboardType.Number else KeyboardType.Text
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("smart_builder_rule_value_$idx")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { rules.add(SmartPlaylistRule(SmartRuleField.GENRE_CONTAINS, "")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("smart_builder_add_rule")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.smart_mix_add_rule))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initialPlaylist != null && onDelete != null) {
                    OutlinedButton(
                        onClick = {
                            onDelete(initialPlaylist.id)
                            onDismiss()
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("smart_builder_delete_button")
                    ) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Button(
                    enabled = name.trim().isNotEmpty() && rules.isNotEmpty(),
                    onClick = {
                        onSave(initialPlaylist?.id ?: 0L, name.trim(), currentRuleSet)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("smart_builder_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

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
    onDismiss: () -> Unit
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
                        if (encoded.isNotBlank()) {
                            onExportLrc(encoded)
                        }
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
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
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
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeCustomizeDialog(
    layoutConfig: List<HomeSectionConfig>,
    onSaveLayout: (List<HomeSectionConfig>) -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val editable = remember(layoutConfig) {
        mutableStateListOf<HomeSectionConfig>().apply {
            val base = if (layoutConfig.isEmpty()) defaultHomeLayout() else layoutConfig
            addAll(base)
            HomeSectionKey.entries.forEach { key ->
                if (none { it.key == key.name }) {
                    add(HomeSectionConfig(key = key.name, visible = true))
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(
                text = stringResource(R.string.home_customize_title),
                modifier = Modifier.testTag("home_customize_dialog")
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                editable.forEachIndexed { idx, item ->
                    val label = HomeSectionKey.entries.find { it.name == item.key }?.displayName ?: item.key
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            enabled = idx > 0,
                            onClick = {
                                val moved = editable.removeAt(idx)
                                editable.add(idx - 1, moved)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_customize_up_${item.key}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ArrowUpward,
                                contentDescription = "Move section up",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            enabled = idx < editable.lastIndex,
                            onClick = {
                                val moved = editable.removeAt(idx)
                                editable.add(idx + 1, moved)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_customize_down_${item.key}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ArrowDownward,
                                contentDescription = "Move section down",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = item.visible,
                            onCheckedChange = { checked ->
                                editable[idx] = item.copy(visible = checked)
                            },
                            modifier = Modifier.testTag("home_customize_switch_${item.key}")
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSaveLayout(editable.toList())
                    onDismiss()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("home_customize_save")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = {
                        onResetDefault()
                        onDismiss()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("home_customize_reset")
                ) {
                    Text(stringResource(R.string.home_customize_reset))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}
