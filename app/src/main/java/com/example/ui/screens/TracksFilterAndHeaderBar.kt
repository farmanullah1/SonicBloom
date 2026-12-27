package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackSortOption
import com.example.ui.util.formatDurationMs
import com.example.ui.viewmodel.LibraryUiState

@Composable
internal fun TracksFilterAndHeaderBar(
    libraryState: LibraryUiState,
    isSelectionMode: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onFilterOptionChange: (TrackFilterOption) -> Unit,
    onSortOptionChange: (TrackSortOption) -> Unit,
    onToggleSortDirection: () -> Unit,
    onToggleSelectMode: () -> Unit
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = libraryState.searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = {
            Text(
                text = stringResource(R.string.search_tracks_hint),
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
            if (libraryState.searchQuery.isNotEmpty()) {
                IconButton(
                    onClick = { onSearchQueryChange("") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("tracks_search_field")
    )

    Spacer(modifier = Modifier.height(6.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val filters = listOf(
            TrackFilterOption.ALL to stringResource(R.string.filter_all),
            TrackFilterOption.FAVORITES to stringResource(R.string.filter_favorites),
            TrackFilterOption.MP3 to stringResource(R.string.filter_mp3),
            TrackFilterOption.LOSSLESS to stringResource(R.string.filter_lossless),
            TrackFilterOption.IMPORTED to stringResource(R.string.filter_imported)
        )
        filters.forEach { (option, label) ->
            val selected = libraryState.filterOption == option
            FilterChip(
                selected = selected,
                onClick = { onFilterOptionChange(option) },
                leadingIcon = if (selected) {
                    {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else null,
                label = { Text(label, maxLines = 1, softWrap = false) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.82f),
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f),
                    selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
                ),
                modifier = Modifier.testTag("filter_chip_${option.name}")
            )
        }
    }

    Spacer(modifier = Modifier.height(6.dp))

    val sortOptions = listOf(
        TrackSortOption.TITLE to stringResource(R.string.sort_by_title),
        TrackSortOption.ARTIST to stringResource(R.string.sort_by_artist),
        TrackSortOption.DURATION to stringResource(R.string.sort_by_duration),
        TrackSortOption.RECENT to stringResource(R.string.sort_by_recent),
        TrackSortOption.PLAYS to stringResource(R.string.sort_by_plays)
    )
    val activeSortLabel = sortOptions.firstOrNull { it.first == libraryState.sortOption }?.second
        ?: stringResource(R.string.sort_by_title)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = CircleShape,
                onClick = { sortMenuExpanded = true },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), CircleShape)
                    .testTag("tracks_sort_menu_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Sort: $activeSortLabel",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            DropdownMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false }
            ) {
                sortOptions.forEach { (option, label) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = label,
                                color = if (option == libraryState.sortOption) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        },
                        trailingIcon = if (option == libraryState.sortOption) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else null,
                        onClick = {
                            sortMenuExpanded = false
                            onSortOptionChange(option)
                        },
                        modifier = Modifier.testTag("sort_option_${option.name}")
                    )
                }
            }
        }

        val filteredDurationMs = remember(libraryState.filteredTracks) {
            libraryState.filteredTracks.sumOf { it.durationMs }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (libraryState.filteredTracks.isNotEmpty() && filteredDurationMs > 0L) {
                Text(
                    text = "${libraryState.filteredTracks.size} • ${formatDurationMs(filteredDurationMs)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("tracks_summary_pill")
                )
            }
            if (libraryState.filteredTracks.isNotEmpty()) {
                IconButton(
                    onClick = onToggleSelectMode,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tracks_select_mode_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Checklist,
                        contentDescription = stringResource(R.string.action_select_tracks),
                        tint = if (isSelectionMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            IconButton(
                onClick = onToggleSortDirection,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("tracks_sort_direction_button")
            ) {
                Icon(
                    imageVector = if (libraryState.sortAscending) {
                        Icons.Filled.ArrowUpward
                    } else {
                        Icons.Filled.ArrowDownward
                    },
                    contentDescription = if (libraryState.sortAscending) "Ascending" else "Descending",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
internal fun AlphabetFastScrollRail(
    letters: List<Char>,
    activeLetter: Char?,
    onSelectLetter: (Char) -> Unit,
    onDragFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val latestLetters by rememberUpdatedState(letters)
    val latestSelect by rememberUpdatedState(onSelectLetter)
    val latestFinish by rememberUpdatedState(onDragFinished)
    var lastHapticLetter by remember { mutableStateOf<Char?>(null) }

    fun letterAtOffset(y: Float, height: Int): Char? {
        val list = latestLetters
        if (list.isEmpty() || height <= 0) return null
        val index = ((y / height.toFloat()) * list.size).toInt().coerceIn(0, list.lastIndex)
        return list[index]
    }

    BoxWithConstraints(
        modifier = modifier
            .width(24.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.86f))
            .pointerInput(letters) {
                detectTapGestures { offset ->
                    letterAtOffset(offset.y, size.height)?.let { chosen ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestSelect(chosen)
                        latestFinish()
                    }
                }
            }
            .pointerInput(letters) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        letterAtOffset(offset.y, size.height)?.let { chosen ->
                            lastHapticLetter = chosen
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestSelect(chosen)
                        }
                    },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        letterAtOffset(change.position.y, size.height)?.let { chosen ->
                            if (chosen != lastHapticLetter) {
                                lastHapticLetter = chosen
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestSelect(chosen)
                        }
                    },
                    onDragEnd = {
                        lastHapticLetter = null
                        latestFinish()
                    },
                    onDragCancel = {
                        lastHapticLetter = null
                        latestFinish()
                    }
                )
            }
            .padding(vertical = 4.dp)
            .testTag("tracks_fast_scroll_rail"),
        contentAlignment = Alignment.Center
    ) {
        val maxDisplaySlots = (maxHeight.value / 15f).toInt().coerceAtLeast(6)
        val displayedLetters = remember(letters, maxDisplaySlots) {
            if (letters.size <= maxDisplaySlots) {
                letters
            } else {
                val step = (letters.size - 1).toFloat() / (maxDisplaySlots - 1).coerceAtLeast(1)
                (0 until maxDisplaySlots).map { slot ->
                    letters[(slot * step).toInt().coerceIn(0, letters.lastIndex)]
                }.distinct()
            }
        }
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            displayedLetters.forEach { letter ->
                val selected = letter == activeLetter
                Text(
                    text = letter.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}
