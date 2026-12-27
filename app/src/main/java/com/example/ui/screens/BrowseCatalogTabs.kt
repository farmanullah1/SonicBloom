package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.ui.components.CategoryArtType
import com.example.ui.components.CategoryArtwork
import com.example.ui.components.FilterRecoveryChipsRow
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.TrackArtwork
import com.example.ui.components.liquidGlassSurface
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
    emptyModifier: Modifier
) {
    if (libraryState.albums.isEmpty()) {
        StudioEmptyState(
            icon = {
                Icon(
                    Icons.Filled.Album,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = "No matching albums",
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
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val columns = if (!useTwoPane && maxWidth >= 600.dp) 3 else 2
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp + bottomOverlayPadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(libraryState.albums, key = { it.key }) { album ->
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

