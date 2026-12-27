package com.example.playback

import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.example.data.model.AudioTrack
import com.example.data.model.FolderTreeNode
import com.example.data.model.QueueSnapshotSummary
import com.example.data.model.SmartPlaylistType
import com.example.ui.util.FolderTreeBuilder

/**
 * Stateless helper functions that assemble Media3 browsable items, container slices,
 * and pagination windows for [SonicBloomMediaLibraryTree].
 */
internal object MediaLibraryTrackBuilder {
    const val PREFIX_ALBUM = "sb_album:"
    const val PREFIX_ARTIST = "sb_artist:"
    const val PREFIX_FOLDER = "sb_folder:"
    const val PREFIX_PLAYLIST = "sb_playlist:"
    const val PREFIX_SMART = "sb_smart:"
    const val PREFIX_CUSTOM_SMART = "sb_csmart:"
    const val PREFIX_WORKSPACE = "sb_workspace:"
    const val PREFIX_PLAY = "sb_play|"

    fun tracksForContainer(
        snapshot: LibraryTreeSnapshot,
        parentId: String,
        resolveFolderNode: (LibraryTreeSnapshot, String) -> FolderTreeNode?
    ): List<AudioTrack> {
        return when {
            parentId == SonicBloomMediaLibraryTree.NODE_FAVORITES -> snapshot.tracks
                .filter { it.isFavorite }
                .sortedBy { it.title.lowercase() }
            parentId.startsWith(PREFIX_ALBUM) -> tracksForAlbum(snapshot, parentId.removePrefix(PREFIX_ALBUM))
            parentId.startsWith(PREFIX_ARTIST) -> tracksForArtist(snapshot, parentId.removePrefix(PREFIX_ARTIST))
            parentId.startsWith(PREFIX_FOLDER) -> tracksForFolder(snapshot, parentId.removePrefix(PREFIX_FOLDER), resolveFolderNode)
            parentId.startsWith(PREFIX_PLAYLIST) -> {
                val pid = parentId.removePrefix(PREFIX_PLAYLIST).toLongOrNull() ?: return emptyList()
                val playlist = snapshot.playlists.find { it.id == pid } ?: return emptyList()
                val byId = snapshot.tracks.associateBy { it.id }
                playlist.trackIds.mapNotNull { byId[it] }
            }
            parentId.startsWith(PREFIX_SMART) -> {
                val type = runCatching {
                    SmartPlaylistType.valueOf(parentId.removePrefix(PREFIX_SMART))
                }.getOrNull() ?: return emptyList()
                tracksForSmartMix(snapshot, type)
            }
            parentId.startsWith(PREFIX_CUSTOM_SMART) -> {
                val cid = parentId.removePrefix(PREFIX_CUSTOM_SMART).toLongOrNull() ?: return emptyList()
                val custom = snapshot.customSmartPlaylists.find { it.id == cid } ?: return emptyList()
                val byId = snapshot.tracks.associateBy { it.id }
                custom.trackIds.mapNotNull { byId[it] }
            }
            parentId.startsWith(PREFIX_WORKSPACE) -> {
                val wid = parentId.removePrefix(PREFIX_WORKSPACE).toLongOrNull() ?: return emptyList()
                val workspace = snapshot.queueSnapshots.find { it.id == wid } ?: return emptyList()
                tracksForWorkspace(snapshot, workspace)
            }
            else -> emptyList()
        }
    }

    fun tracksForAlbum(snapshot: LibraryTreeSnapshot, albumKey: String): List<AudioTrack> {
        return snapshot.tracks
            .filter { "${it.album}||${it.artist}" == albumKey }
            .sortedWith(
                compareBy<AudioTrack>(
                    { it.discNumber.coerceAtLeast(1) },
                    { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE },
                    { it.title.lowercase() }
                )
            )
    }

    fun tracksForArtist(snapshot: LibraryTreeSnapshot, artist: String): List<AudioTrack> {
        return snapshot.tracks
            .filter { it.artist == artist }
            .sortedWith(
                compareBy<AudioTrack>(
                    { it.album.lowercase() },
                    { it.discNumber.coerceAtLeast(1) },
                    { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE },
                    { it.title.lowercase() }
                )
            )
    }

    fun tracksForFolder(
        snapshot: LibraryTreeSnapshot,
        folderKey: String,
        resolveFolderNode: (LibraryTreeSnapshot, String) -> FolderTreeNode?
    ): List<AudioTrack> {
        resolveFolderNode(snapshot, folderKey)?.let { node ->
            return FolderTreeBuilder.collectTracksRecursive(node)
        }
        return snapshot.tracks
            .filter { it.folderName == folderKey }
            .sortedBy { it.title.lowercase() }
    }

    fun tracksForSmartMix(snapshot: LibraryTreeSnapshot, type: SmartPlaylistType): List<AudioTrack> {
        return when (type) {
            SmartPlaylistType.LIKED -> snapshot.tracks
                .filter { it.isFavorite }
                .sortedBy { it.title.lowercase() }
            SmartPlaylistType.MOST_PLAYED -> snapshot.tracks
                .filter { it.playCount > 0 }
                .sortedWith(compareByDescending<AudioTrack> { it.playCount }.thenBy { it.title.lowercase() })
                .take(25)
            SmartPlaylistType.RECENTLY_ADDED -> snapshot.tracks
                .sortedByDescending { it.dateAddedSec }
                .take(25)
            SmartPlaylistType.LOSSLESS_VAULT -> snapshot.tracks
                .filter { it.isLossless }
                .sortedBy { it.title.lowercase() }
            SmartPlaylistType.UNPLAYED_GEMS -> snapshot.tracks
                .filter { it.playCount == 0 }
                .sortedByDescending { it.dateAddedSec }
                .take(25)
        }
    }

    fun tracksForWorkspace(
        snapshot: LibraryTreeSnapshot,
        workspace: QueueSnapshotSummary
    ): List<AudioTrack> {
        val byId = snapshot.tracks.associateBy { it.id }
        return workspace.trackIds.mapNotNull { byId[it] }
    }

    fun buildFolderSubtitle(subFolderCount: Int, totalTrackCount: Int): String = when {
        subFolderCount > 0 -> "$subFolderCount folders • $totalTrackCount tracks"
        else -> "$totalTrackCount tracks"
    }

    fun smartMixTitle(type: SmartPlaylistType): String = when (type) {
        SmartPlaylistType.LIKED -> "Liked Songs"
        SmartPlaylistType.MOST_PLAYED -> "Most Played"
        SmartPlaylistType.RECENTLY_ADDED -> "Recently Added"
        SmartPlaylistType.LOSSLESS_VAULT -> "Lossless Studio Vault"
        SmartPlaylistType.UNPLAYED_GEMS -> "Unplayed Gems"
    }

    fun buildContainerItem(
        mediaId: String,
        title: String,
        subtitle: String,
        artUri: String?,
        mediaType: Int
    ): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(mediaType)
            .apply {
                runCatching { artUri?.takeIf { it.isNotBlank() }?.toUri() }.getOrNull()?.let {
                    setArtworkUri(it)
                }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(mediaId)
            .setMediaMetadata(metadata)
            .build()
    }

    fun AudioTrack.toBrowsableChildItem(parentId: String): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .apply {
                runCatching { albumArtUri?.takeIf { it.isNotBlank() }?.toUri() }.getOrNull()?.let {
                    setArtworkUri(it)
                }
            }
            .build()
        val mediaUri = runCatching { contentUri.takeIf { it.isNotBlank() }?.toUri() }.getOrNull() ?: Uri.EMPTY
        return MediaItem.Builder()
            .setMediaId("$PREFIX_PLAY$parentId|$id")
            .setUri(mediaUri)
            .setMediaMetadata(metadata)
            .build()
    }

    fun paginate(items: List<MediaItem>, page: Int, pageSize: Int): List<MediaItem> {
        if (page < 0 || pageSize <= 0) return emptyList()
        val from = page * pageSize
        if (from >= items.size) return emptyList()
        val to = (from + pageSize).coerceAtMost(items.size)
        return items.subList(from, to)
    }
}
