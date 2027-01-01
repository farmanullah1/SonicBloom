package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.groupAlbumsByDecade
import com.example.ui.components.BrowseDecadeTimeline
import com.example.ui.components.CategoryArtType
import com.example.ui.components.CategoryArtwork
import com.example.ui.components.FilterRecoveryChipsRow
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.TrackArtwork
import com.example.ui.components.liquidGlassSurface
import com.example.data.model.LibraryViewMode
import com.example.ui.theme.LocalStudioExt
import com.example.ui.util.FolderTreeBuilder
import com.example.ui.util.formatDurationMs
import com.example.ui.viewmodel.LibraryUiState

internal sealed interface BrowseSelection {
    data class Album(val key: String) : BrowseSelection
    data class Artist(val name: String) : BrowseSelection
    data class Folder(val name: String) : BrowseSelection
    data class FolderPath(val relativePath: String, val label: String) : BrowseSelection
    data class Genre(val name: String) : BrowseSelection
}

@Composable
internal fun BrowseAlbumsTab(
    libraryState: LibraryUiState,
    useTwoPane: Boolean,
    effectiveSelection: BrowseSelection?,
    onSelectPane: (BrowseSelection) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onResetMinDuration: () -> Unit,
    onClearExcludedFolders: () -> Unit,
    bottomOverlayPadding: Dp,
    emptyModifier: Modifier,
    selectedAlbumMoodTag: String? = null,
    onSelectAlbumMoodTag: (String?) -> Unit = {}
) {
    val decades = remember(libraryState.albums) {
        groupAlbumsByDecade(libraryState.albums)
    }
    var selectedDecadeStart by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedYear by rememberSaveable { mutableStateOf<Int?>(null) }

    val availableMoodTags = remember(libraryState.albumTags) {
        libraryState.albumTags.values.flatten().distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    }
    val filteredAlbums = remember(
        libraryState.albums,
        libraryState.albumTags,
        selectedAlbumMoodTag,
        selectedDecadeStart,
        selectedYear
    ) {
        libraryState.albums.filter { album ->
            val moodMatch = selectedAlbumMoodTag.isNullOrBlank() ||
                libraryState.albumTags[album.key].orEmpty().any { it.equals(selectedAlbumMoodTag, ignoreCase = true) }
            val decadeMatch = when {
                selectedYear != null -> album.year == selectedYear
                selectedDecadeStart == null -> true
                selectedDecadeStart == 0 -> album.year !in 1900..2100
                else -> album.year in selectedDecadeStart!!..(selectedDecadeStart!! + 9)
            }
            moodMatch && decadeMatch
        }
    }

    if (decades.size >= 2 || (decades.size == 1 && decades.first().decadeStart > 0)) {
        BrowseDecadeTimeline(
            decades = decades,
            selectedDecadeStart = selectedDecadeStart,
            selectedYear = selectedYear,
            onSelectDecade = { selectedDecadeStart = it },
            onSelectYear = { selectedYear = it }
        )
    }

    if (availableMoodTags.isNotEmpty() || !selectedAlbumMoodTag.isNullOrBlank()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("browse_album_mood_filter_row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!selectedAlbumMoodTag.isNullOrBlank()) {
                FilterChip(
                    selected = true,
                    onClick = { onSelectAlbumMoodTag(null) },
                    leadingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(selectedAlbumMoodTag, maxLines = 1, softWrap = false) },
                    shape = CircleShape,
                    modifier = Modifier.testTag("browse_album_mood_clear_chip")
                )
            }
            availableMoodTags.filterNot { it.equals(selectedAlbumMoodTag, ignoreCase = true) }.forEach { tag ->
                FilterChip(
                    selected = false,
                    onClick = { onSelectAlbumMoodTag(tag) },
                    label = { Text(tag, maxLines = 1, softWrap = false) },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.82f)
                    ),
                    modifier = Modifier.testTag("browse_album_mood_chip_${tag.lowercase().replace(" ", "_")}")
                )
            }
        }
    }

    if (filteredAlbums.isEmpty()) {
        StudioEmptyState(
            icon = {
                Icon(
                    Icons.Filled.Album,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = "No matching albums",
            subtitle = if (!selectedAlbumMoodTag.isNullOrBlank()) {
                "No albums tagged \"$selectedAlbumMoodTag\" match right now."
            } else if (libraryState.browseSearchQuery.isNotBlank()) {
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
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val ext = LocalStudioExt.current
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val columns = when (ext.browseViewMode) {
                LibraryViewMode.GRID_3 -> 3
                LibraryViewMode.GRID_2 -> 2
                LibraryViewMode.LIST -> if (!useTwoPane && maxWidth >= 600.dp) 3 else 2
                LibraryViewMode.COMPACT -> if (!useTwoPane && maxWidth >= 600.dp) 3 else 2
            }
            val itemGap = if (ext.browseViewMode == LibraryViewMode.COMPACT) 8.dp else 12.dp
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp + bottomOverlayPadding),
                horizontalArrangement = Arrangement.spacedBy(itemGap),
                verticalArrangement = Arrangement.spacedBy(itemGap)
            ) {
                items(filteredAlbums, key = { it.key }) { album ->
                    val isPaneSelected = (effectiveSelection as? BrowseSelection.Album)?.key == album.key
                    val cardShape = RoundedCornerShape(22.dp)
                    Surface(
                        color = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = cardShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = cardShape,
                                isDark = isDark,
                                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                accentColor = MaterialTheme.colorScheme.primary,
                                surfaceAlpha = when {
                                    isPaneSelected && isDark -> 0.84f
                                    isPaneSelected -> 0.96f
                                    isDark -> 0.72f
                                    else -> 0.88f
                                },
                                accentRimAlpha = if (isPaneSelected) 0.34f else 0.08f,
                                strokeWidth = ext.borderThicknessDp.dp
                            )
                            .then(
                                if (isPaneSelected) {
                                    Modifier.background(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.24f else 0.32f),
                                        cardShape
                                    )
                                } else Modifier
                            )
                            .clip(cardShape)
                            .clickable {
                                if (useTwoPane) {
                                    onSelectPane(BrowseSelection.Album(album.key))
                                } else {
                                    onOpenAlbum(album.key)
                                }
                            }
                            .testTag("album_card_${album.title}")
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                            ) {
                                TrackArtwork(
                                    albumArtUri = album.albumArtUri,
                                    size = 220.dp,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxSize()
                                )
                                val cardMoodTags = libraryState.albumTags[album.key].orEmpty().take(2)
                                if (cardMoodTags.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp)
                                            .testTag("album_mood_badges_${album.title}"),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        cardMoodTags.forEach { tag ->
                                            Surface(
                                                color = if (isDark) Color.Black.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.86f),
                                                contentColor = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface,
                                                shape = CircleShape,
                                                modifier = Modifier.border(
                                                    0.5.dp,
                                                    MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.36f else 0.24f),
                                                    CircleShape
                                                )
                                            ) {
                                                Text(
                                                    text = tag,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (album.year > 0) {
                                    Surface(
                                        color = if (isDark) Color.Black.copy(alpha = 0.56f) else Color.White.copy(alpha = 0.84f),
                                        contentColor = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .border(
                                                0.5.dp,
                                                if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.08f),
                                                CircleShape
                                            )
                                    ) {
                                        Text(
                                            text = album.year.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = album.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${album.artist} • ${album.trackCount} ${if (album.trackCount == 1) "track" else "tracks"}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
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

@Composable
internal fun BrowseArtistsTab(
    libraryState: LibraryUiState,
    useTwoPane: Boolean,
    effectiveSelection: BrowseSelection?,
    onSelectPane: (BrowseSelection) -> Unit,
    onOpenArtist: (String) -> Unit,
    onResetMinDuration: () -> Unit,
    onClearExcludedFolders: () -> Unit,
    bottomOverlayPadding: Dp,
    emptyModifier: Modifier
) {
    if (libraryState.artists.isEmpty()) {
        StudioEmptyState(
            icon = {
                Icon(
                    Icons.Filled.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = "No matching artists",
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
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp + bottomOverlayPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(libraryState.artists, key = { it.name }) { artist ->
                val isPaneSelected = (effectiveSelection as? BrowseSelection.Artist)?.name == artist.name
                val cardShape = RoundedCornerShape(20.dp)
                Surface(
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = cardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = cardShape,
                            isDark = isDark,
                            baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            accentColor = MaterialTheme.colorScheme.primary,
                            surfaceAlpha = when {
                                isPaneSelected && isDark -> 0.84f
                                isPaneSelected -> 0.96f
                                isDark -> 0.72f
                                else -> 0.88f
                            },
                            accentRimAlpha = if (isPaneSelected) 0.34f else 0.08f
                        )
                        .then(
                            if (isPaneSelected) {
                                Modifier.background(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.24f else 0.32f),
                                    cardShape
                                )
                            } else Modifier
                        )
                        .clip(cardShape)
                        .clickable {
                            if (useTwoPane) {
                                onSelectPane(BrowseSelection.Artist(artist.name))
                            } else {
                                onOpenArtist(artist.name)
                            }
                        }
                        .testTag("artist_card_${artist.name}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryArtwork(
                            artUri = artist.coverArtUri,
                            categoryType = CategoryArtType.ARTIST,
                            name = artist.name,
                            size = 52.dp,
                            shape = CircleShape
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = artist.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${artist.albumCount} ${if (artist.albumCount == 1) "album" else "albums"} • ${artist.trackCount} ${if (artist.trackCount == 1) "track" else "tracks"}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BrowseGenresTab(
    libraryState: LibraryUiState,
    useTwoPane: Boolean,
    effectiveSelection: BrowseSelection?,
    onSelectPane: (BrowseSelection) -> Unit,
    onOpenGenre: (String) -> Unit,
    onResetMinDuration: () -> Unit,
    onClearExcludedFolders: () -> Unit,
    bottomOverlayPadding: Dp,
    emptyModifier: Modifier
) {
    if (libraryState.genres.isEmpty()) {
        StudioEmptyState(
            icon = {
                Icon(
                    Icons.Filled.Category,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = "No matching genres",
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
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp + bottomOverlayPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(libraryState.genres, key = { it.name }) { genre ->
                val isPaneSelected = (effectiveSelection as? BrowseSelection.Genre)?.name == genre.name
                val cardShape = RoundedCornerShape(20.dp)
                Surface(
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = cardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = cardShape,
                            isDark = isDark,
                            baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            accentColor = MaterialTheme.colorScheme.primary,
                            surfaceAlpha = when {
                                isPaneSelected && isDark -> 0.84f
                                isPaneSelected -> 0.96f
                                isDark -> 0.72f
                                else -> 0.88f
                            },
                            accentRimAlpha = if (isPaneSelected) 0.34f else 0.08f
                        )
                        .then(
                            if (isPaneSelected) {
                                Modifier.background(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.24f else 0.32f),
                                    cardShape
                                )
                            } else Modifier
                        )
                        .clip(cardShape)
                        .clickable {
                            if (useTwoPane) {
                                onSelectPane(BrowseSelection.Genre(genre.name))
                            } else {
                                onOpenGenre(genre.name)
                            }
                        }
                        .testTag("genre_card_${genre.name}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryArtwork(
                            artUri = genre.coverArtUri,
                            categoryType = CategoryArtType.GENRE,
                            name = genre.name,
                            size = 48.dp,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = genre.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${genre.trackCount} ${if (genre.trackCount == 1) "track" else "tracks"} • ${formatDurationMs(genre.totalDurationMs)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }
    }
}

