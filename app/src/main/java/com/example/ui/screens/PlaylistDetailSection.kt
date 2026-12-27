package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.PlaylistInfo
import com.example.data.model.SmartPlaylistType
import com.example.ui.util.PlaylistSmartSortMode
import com.example.ui.viewmodel.LibraryUiState

internal sealed interface PlaylistSelection {
    data class Smart(val type: SmartPlaylistType) : PlaylistSelection
    data class Custom(val id: Long) : PlaylistSelection
    data class CustomSmart(val id: Long) : PlaylistSelection
}

@Composable
internal fun PlaylistDetailPane(
    paneSelection: PlaylistSelection,
    libraryState: LibraryUiState,
    reduceMotion: Boolean,
    currentTrackId: String?,
    isPlaying: Boolean,
    onOpenBatchTrackPicker: ((Long) -> Unit)?,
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
    onBatchRemoveFromPlaylist: ((Long) -> Unit)?,
    onSwipeQueueNext: ((AudioTrack) -> Unit)?,
    onRemoveTrackFromPlaylist: ((Long, String) -> Unit)?,
    onReorderPlaylistTracks: ((Long, Int, Int) -> Unit)?,
    onExportPlaylistM3u: ((PlaylistInfo) -> Unit)?,
    onDeduplicatePlaylist: ((Long, List<AudioTrack>) -> Unit)?,
    onSmartSortPlaylist: ((Long, List<AudioTrack>, PlaylistSmartSortMode) -> Unit)?,
    bottomOverlayPadding: Dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .testTag("playlists_detail_pane")
    ) {
        val tracksById = remember(libraryState.allTracks) {
            libraryState.allTracks.associateBy { it.id }
        }
        AnimatedContent(
            targetState = paneSelection,
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    (fadeIn(tween(190)) + slideInVertically(tween(190)) { it / 28 }) togetherWith
                        fadeOut(tween(140))
                }
            },
            label = "playlists_two_pane_detail"
        ) { active ->
            when (active) {
                is PlaylistSelection.Smart -> {
                    val tracks = when (active.type) {
                        SmartPlaylistType.LIKED -> libraryState.favoriteTracks
                        SmartPlaylistType.MOST_PLAYED -> libraryState.mostPlayedTracks
                        SmartPlaylistType.RECENTLY_ADDED -> libraryState.recentlyAddedTracks
                        SmartPlaylistType.LOSSLESS_VAULT -> libraryState.losslessVaultTracks
                        SmartPlaylistType.UNPLAYED_GEMS -> libraryState.unplayedGemsTracks
                    }
                    val title = when (active.type) {
                        SmartPlaylistType.LIKED -> stringResource(R.string.playlist_liked_songs)
                        SmartPlaylistType.MOST_PLAYED -> stringResource(R.string.playlist_most_played)
                        SmartPlaylistType.RECENTLY_ADDED -> stringResource(R.string.playlist_recently_added)
                        SmartPlaylistType.LOSSLESS_VAULT -> stringResource(R.string.playlist_lossless_vault)
                        SmartPlaylistType.UNPLAYED_GEMS -> stringResource(R.string.playlist_unplayed_gems)
                    }
                    CollectionDetailScreen(
                        title = title,
                        subtitle = "Smart Mix",
                        coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                        tracks = tracks,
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
                        bottomOverlayPadding = bottomOverlayPadding
                    )
                }
                is PlaylistSelection.Custom -> {
                    val playlist = libraryState.playlists.find { it.id == active.id }
                    val tracks = playlist?.trackIds?.mapNotNull { tracksById[it] }.orEmpty()
                    CollectionDetailScreen(
                        title = playlist?.name ?: "Playlist",
                        subtitle = "Custom Playlist",
                        coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                        tracks = tracks,
                        currentTrackId = currentTrackId,
                        isPlaying = isPlaying,
                        playlistContextId = active.id,
                        showBackButton = false,
                        onNavigateBack = {},
                        onOpenBatchTrackPicker = onOpenBatchTrackPicker?.let { fn -> { fn(active.id) } },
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
                        onBatchRemoveFromPlaylist = onBatchRemoveFromPlaylist,
                        onSwipeQueueNext = onSwipeQueueNext,
                        onSwipeToggleFavorite = onToggleFavorite,
                        onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist,
                        onReorderPlaylistTracks = onReorderPlaylistTracks,
                        onExportM3u = if (playlist != null && onExportPlaylistM3u != null && tracks.isNotEmpty()) {
                            { onExportPlaylistM3u(playlist) }
                        } else null,
                        onDeduplicatePlaylist = onDeduplicatePlaylist?.let { fn -> { fn(active.id, tracks) } },
                        onSmartSortPlaylist = onSmartSortPlaylist?.let { fn -> { mode -> fn(active.id, tracks, mode) } },
                        bottomOverlayPadding = bottomOverlayPadding
                    )
                }
                is PlaylistSelection.CustomSmart -> {
                    val smart = libraryState.customSmartPlaylists.find { it.id == active.id }
                    val tracks = smart?.trackIds?.mapNotNull { tracksById[it] }.orEmpty()
                    CollectionDetailScreen(
                        title = smart?.name ?: "Smart Mix",
                        subtitle = "Custom Smart Mix (${smart?.ruleSet?.rules?.size ?: 0} rules)",
                        coverArtUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                        tracks = tracks,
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
                        bottomOverlayPadding = bottomOverlayPadding
                    )
                }
            }
        }
    }
}
