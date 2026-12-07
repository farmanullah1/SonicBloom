package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.GlobalSearchResults
import com.example.ui.util.formatDurationMs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchSheet(
    query: String,
    results: GlobalSearchResults,
    recentQueries: List<String>,
    onQueryChange: (String) -> Unit,
    onCommitQuery: (String) -> Unit,
    onClearRecentQueries: () -> Unit,
    onDismiss: () -> Unit,
    onPlayTrack: (AudioTrack) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenPlaylist: (Long) -> Unit
) {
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
                .testTag("global_search_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.global_search_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.global_search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onCommitQuery(query) }),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("global_search_input")
            )

            if (query.isBlank()) {
                if (recentQueries.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.global_search_recent),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = onClearRecentQueries,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("global_search_clear_recent")
                        ) {
                            Text(stringResource(R.string.global_search_clear_recent))
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recentQueries.forEachIndexed { idx, recent ->
                            AssistChip(
                                onClick = { onQueryChange(recent) },
                                label = { Text(recent, maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.History,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("global_search_recent_$idx")
                            )
                        }
                    }
                } else {
                    StudioEmptyState(
                        icon = {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        title = stringResource(R.string.global_search_title),
                        subtitle = stringResource(R.string.global_search_hint)
                    )
                }
            } else if (results.isEmpty) {
                StudioEmptyState(
                    icon = {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    title = stringResource(R.string.empty_search_title),
                    subtitle = stringResource(R.string.empty_search_subtitle)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 120.dp, max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (results.tracks.isNotEmpty()) {
                        item { SectionHeader("Tracks (${results.tracks.size})") }
                        items(results.tracks, key = { "tr_${it.id}" }) { track ->
                            ListItem(
                                leadingContent = {
                                    TrackArtwork(
                                        albumArtUri = track.albumArtUri,
                                        size = 44.dp,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                },
                                headlineContent = {
                                    Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                supportingContent = {
                                    Text(
                                        "${track.artist} • ${formatDurationMs(track.durationMs)}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onCommitQuery(query)
                                        onPlayTrack(track)
                                        onDismiss()
                                    }
                                    .testTag("search_result_track_${track.id}")
                            )
                        }
                    }

                    if (results.albums.isNotEmpty()) {
                        item { SectionHeader("Albums (${results.albums.size})") }
                        items(results.albums, key = { "al_${it.key}" }) { album ->
                            ListItem(
                                leadingContent = {
                                    Icon(Icons.Filled.Album, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                headlineContent = {
                                    Text(album.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                supportingContent = {
                                    Text("${album.artist} • ${album.trackCount} tracks", maxLines = 1)
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onCommitQuery(query)
                                        onOpenAlbum(album.key)
                                        onDismiss()
                                    }
                                    .testTag("search_result_album_${album.key}")
                            )
                        }
                    }

                    if (results.artists.isNotEmpty()) {
                        item { SectionHeader("Artists (${results.artists.size})") }
                        items(results.artists, key = { "ar_${it.name}" }) { artist ->
                            ListItem(
                                leadingContent = {
                                    Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                },
                                headlineContent = {
                                    Text(artist.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                supportingContent = {
                                    Text("${artist.albumCount} albums • ${artist.trackCount} tracks", maxLines = 1)
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onCommitQuery(query)
                                        onOpenArtist(artist.name)
                                        onDismiss()
                                    }
                                    .testTag("search_result_artist_${artist.name}")
                            )
                        }
                    }

                    if (results.genres.isNotEmpty()) {
                        item { SectionHeader("Genres (${results.genres.size})") }
                        items(results.genres, key = { "ge_${it.name}" }) { genre ->
                            ListItem(
                                leadingContent = {
                                    Icon(Icons.Filled.Category, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                },
                                headlineContent = {
                                    Text(genre.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                supportingContent = {
                                    Text("${genre.trackCount} tracks", maxLines = 1)
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onCommitQuery(query)
                                        onOpenGenre(genre.name)
                                        onDismiss()
                                    }
                                    .testTag("search_result_genre_${genre.name}")
                            )
                        }
                    }

                    if (results.playlists.isNotEmpty()) {
                        item { SectionHeader("Playlists (${results.playlists.size})") }
                        items(results.playlists, key = { "pl_${it.id}" }) { playlist ->
                            ListItem(
                                leadingContent = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.QueueMusic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                headlineContent = {
                                    Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                supportingContent = {
                                    Text("${playlist.trackIds.size} tracks", maxLines = 1)
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onCommitQuery(query)
                                        onOpenPlaylist(playlist.id)
                                        onDismiss()
                                    }
                                    .testTag("search_result_playlist_${playlist.id}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
    )
}
