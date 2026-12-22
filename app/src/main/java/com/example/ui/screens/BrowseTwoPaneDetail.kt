package com.example.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.ui.components.StudioEmptyState
import com.example.ui.util.FolderTreeBuilder
import com.example.ui.viewmodel.LibraryUiState

private data class BrowseDetailPayload(
    val title: String,
    val subtitle: String,
    val coverArtUri: String?,
    val tracks: List<AudioTrack>,
    val albumYear: Int = 0,
    val showTrackNumbers: Boolean = false
)

@Composable
internal fun BrowseTwoPaneDetail(
    activeSelection: BrowseSelection?,
    libraryState: LibraryUiState,
    currentTrackId: String?,
    isPlaying: Boolean,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit,
    onToggleFavorite: (AudioTrack) -> Unit,
    onTrackMoreClick: (AudioTrack, Long?) -> Unit,
    selectedTrackIds: Set<String>,
    onToggleSelectTrack: (String) -> Unit,
    onSelectAllTracks: (List<AudioTrack>) -> Unit,
    onClearSelection: () -> Unit,
    onBatchPlayNext: (List<AudioTrack>) -> Unit,
    onBatchAddToQueue: (List<AudioTrack>) -> Unit,
    onBatchOpenPlaylistPicker: () -> Unit,
    onBatchEditTags: ((List<AudioTrack>) -> Unit)?,
    onSwipeQueueNext: ((AudioTrack) -> Unit)?,
    bottomOverlayPadding: Dp
) {
    val detailData = when (activeSelection) {
        is BrowseSelection.Album -> {
            val tracks = libraryState.allTracks
                .filter { "${it.album}||${it.artist}" == activeSelection.key }
                .sortedWith(
                    compareBy<AudioTrack>(
                        { it.discNumber },
                        { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE },
                        { it.title.lowercase() }
                    )
                )
            val album = libraryState.albums.find { it.key == activeSelection.key }
            BrowseDetailPayload(
                title = album?.title ?: "Album",
                subtitle = album?.artist ?: "Unknown Artist",
                coverArtUri = album?.albumArtUri,
                tracks = tracks,
                albumYear = album?.year ?: 0,
                showTrackNumbers = true
            )
        }
        is BrowseSelection.Artist -> {
            val tracks = libraryState.allTracks.filter { it.artist == activeSelection.name }
            BrowseDetailPayload(
                title = activeSelection.name,
                subtitle = "Artist Collection",
                coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                tracks = tracks
            )
        }
        is BrowseSelection.Folder -> {
            val tracks = libraryState.allTracks.filter { it.folderName == activeSelection.name }
            BrowseDetailPayload(
                title = activeSelection.name,
                subtitle = "Device Folder",
                coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                tracks = tracks
            )
        }
        is BrowseSelection.FolderPath -> {
            val node = FolderTreeBuilder.findNode(libraryState.folderTreeRoot, activeSelection.relativePath)
            val tracks = FolderTreeBuilder.collectTracksRecursive(node)
            val sub = if (activeSelection.relativePath.isBlank()) "Library Root" else activeSelection.relativePath
            BrowseDetailPayload(
                title = activeSelection.label,
                subtitle = sub,
                coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                tracks = tracks
            )
        }
        is BrowseSelection.Genre -> {
            val tracks = libraryState.allTracks.filter { it.genre.ifBlank { "Other / Unlabeled" } == activeSelection.name }
            BrowseDetailPayload(
                title = activeSelection.name,
                subtitle = "Genre Collection",
                coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                tracks = tracks
            )
        }
        null -> null
    }

    if (detailData == null) {
        StudioEmptyState(
            icon = {
                Icon(
                    Icons.Filled.LibraryMusic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = "Select an album, artist, folder, or genre",
            subtitle = stringResource(R.string.empty_library_subtitle)
        )
    } else {
        CollectionDetailScreen(
            title = detailData.title,
            subtitle = detailData.subtitle,
            coverArtUri = detailData.coverArtUri,
            tracks = detailData.tracks,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            showBackButton = false,
            onNavigateBack = {},
            onPlayTracks = onPlayTracks,
            onToggleFavorite = onToggleFavorite,
            onTrackMoreClick = onTrackMoreClick,
            selectedTrackIds = selectedTrackIds,
            onToggleSelectTrack = onToggleSelectTrack,
            onSelectAllTracks = onSelectAllTracks,
            onClearSelection = onClearSelection,
            onBatchPlayNext = onBatchPlayNext,
            onBatchAddToQueue = onBatchAddToQueue,
            onBatchOpenPlaylistPicker = onBatchOpenPlaylistPicker,
            onBatchEditTags = onBatchEditTags,
            onSwipeQueueNext = onSwipeQueueNext,
            onSwipeToggleFavorite = onToggleFavorite,
            albumYear = detailData.albumYear,
            showTrackNumbers = detailData.showTrackNumbers,
            bottomOverlayPadding = bottomOverlayPadding
        )
    }
}
