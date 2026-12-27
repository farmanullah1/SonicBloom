package com.example.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.example.data.model.AudioTrack
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.FolderTreeNode
import com.example.data.model.PlaylistInfo
import com.example.data.model.QueueSnapshotSummary
import com.example.data.model.SmartPlaylistType
import com.example.playback.MediaLibraryTrackBuilder.PREFIX_ALBUM
import com.example.playback.MediaLibraryTrackBuilder.PREFIX_ARTIST
import com.example.playback.MediaLibraryTrackBuilder.PREFIX_CUSTOM_SMART
import com.example.playback.MediaLibraryTrackBuilder.PREFIX_FOLDER
import com.example.playback.MediaLibraryTrackBuilder.PREFIX_PLAY
import com.example.playback.MediaLibraryTrackBuilder.PREFIX_PLAYLIST
import com.example.playback.MediaLibraryTrackBuilder.PREFIX_SMART
import com.example.playback.MediaLibraryTrackBuilder.PREFIX_WORKSPACE
import com.example.playback.MediaLibraryTrackBuilder.buildContainerItem
import com.example.playback.MediaLibraryTrackBuilder.buildFolderSubtitle
import com.example.playback.MediaLibraryTrackBuilder.paginate
import com.example.playback.MediaLibraryTrackBuilder.smartMixTitle
import com.example.playback.MediaLibraryTrackBuilder.toBrowsableChildItem
import com.example.playback.MediaLibraryTrackBuilder.tracksForAlbum
import com.example.playback.MediaLibraryTrackBuilder.tracksForArtist
import com.example.playback.MediaLibraryTrackBuilder.tracksForSmartMix
import com.example.playback.MediaLibraryTrackBuilder.tracksForWorkspace
import com.example.playback.QueueCoordinator.Companion.toMediaItem
import com.example.ui.util.FolderTreeBuilder

data class LibraryTreeSnapshot(
    val tracks: List<AudioTrack> = emptyList(),
    val playlists: List<PlaylistInfo> = emptyList(),
    val customSmartPlaylists: List<CustomSmartPlaylist> = emptyList(),
    val queueSnapshots: List<QueueSnapshotSummary> = emptyList()
)

data class PlaybackResolution(
    val mediaItems: List<MediaItem>,
    val startIndex: Int = 0,
    val pinnedTrackIds: Set<String> = emptySet()
)

object SonicBloomMediaLibraryTree {
    const val NODE_ROOT = "sb_root"
    const val NODE_FAVORITES = "sb_favorites"
    const val NODE_ALBUMS = "sb_albums"
    const val NODE_ARTISTS = "sb_artists"
    const val NODE_FOLDERS = "sb_folders"
    const val NODE_PLAYLISTS = "sb_playlists"
    const val NODE_SMART_MIXES = "sb_smart_mixes"
    const val NODE_WORKSPACES = "sb_workspaces"
    private const val NODE_SEARCH = "sb_search"

    private class CachedSnapshotData(
        val snapshot: LibraryTreeSnapshot,
        val folderRoot: FolderTreeNode,
        val childrenCache: MutableMap<String, List<MediaItem>> = HashMap()
    )

    @Volatile
    private var snapshotCache: CachedSnapshotData? = null
    private val cacheLock = Any()

    private fun cachedDataFor(snapshot: LibraryTreeSnapshot): CachedSnapshotData {
        val current = snapshotCache
        if (current != null && current.snapshot === snapshot) return current
        synchronized(cacheLock) {
            val recheck = snapshotCache
            if (recheck != null && recheck.snapshot === snapshot) return recheck
            return CachedSnapshotData(
                snapshot = snapshot,
                folderRoot = FolderTreeBuilder.buildRoot(snapshot.tracks)
            ).also { snapshotCache = it }
        }
    }

    internal fun clearSnapshotCache() {
        synchronized(cacheLock) { snapshotCache = null }
    }

    fun rootItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle("SonicBloom")
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            .build()
        return MediaItem.Builder()
            .setMediaId(NODE_ROOT)
            .setMediaMetadata(metadata)
            .build()
    }

    fun getChildren(snapshot: LibraryTreeSnapshot, parentId: String, page: Int, pageSize: Int): List<MediaItem>? {
        val all = buildAllChildren(snapshot, parentId) ?: return null
        return paginate(all, page, pageSize)
    }

    fun getChildCount(snapshot: LibraryTreeSnapshot, parentId: String): Int =
        buildAllChildren(snapshot, parentId)?.size ?: 0

    fun getItem(snapshot: LibraryTreeSnapshot, mediaId: String): MediaItem? {
        if (mediaId == NODE_ROOT) return rootItem()
        rootCategories(snapshot).find { it.mediaId == mediaId }?.let { return it }

        parsePlayMediaId(mediaId)?.let { (parentId, trackId) ->
            return snapshot.tracks.find { it.id == trackId }?.toBrowsableChildItem(parentId)
        }

        if (mediaId.startsWith(PREFIX_ALBUM)) {
            val tracks = tracksForAlbum(snapshot, mediaId.removePrefix(PREFIX_ALBUM))
            val first = tracks.firstOrNull() ?: return null
            return buildContainerItem(mediaId, first.album, first.artist, tracks.firstNotNullOfOrNull { it.albumArtUri }, MediaMetadata.MEDIA_TYPE_ALBUM)
        }
        if (mediaId.startsWith(PREFIX_ARTIST)) {
            val artist = mediaId.removePrefix(PREFIX_ARTIST)
            val tracks = tracksForArtist(snapshot, artist)
            if (tracks.isEmpty()) return null
            return buildContainerItem(mediaId, artist, "${tracks.size} tracks", tracks.firstNotNullOfOrNull { it.albumArtUri }, MediaMetadata.MEDIA_TYPE_ARTIST)
        }
        if (mediaId.startsWith(PREFIX_FOLDER)) {
            val folderKey = mediaId.removePrefix(PREFIX_FOLDER)
            val node = resolveFolderNode(snapshot, folderKey)
            if (node != null) {
                val allTracks = FolderTreeBuilder.collectTracksRecursive(node)
                return buildContainerItem(
                    "$PREFIX_FOLDER${node.fullPath}",
                    node.name,
                    buildFolderSubtitle(node.childFolders.size, node.totalTrackCount),
                    allTracks.firstNotNullOfOrNull { it.albumArtUri },
                    MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
                )
            }
            val tracks = MediaLibraryTrackBuilder.tracksForFolder(snapshot, folderKey, ::resolveFolderNode)
            if (tracks.isEmpty()) return null
            return buildContainerItem(mediaId, folderKey.substringAfterLast('/'), "${tracks.size} tracks", tracks.firstNotNullOfOrNull { it.albumArtUri }, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
        }
        if (mediaId.startsWith(PREFIX_PLAYLIST)) {
            val pid = mediaId.removePrefix(PREFIX_PLAYLIST).toLongOrNull() ?: return null
            val playlist = snapshot.playlists.find { it.id == pid } ?: return null
            return buildContainerItem(mediaId, playlist.name, "${playlist.trackIds.size} tracks", playlist.coverArtUri, MediaMetadata.MEDIA_TYPE_PLAYLIST)
        }
        if (mediaId.startsWith(PREFIX_SMART)) {
            val type = runCatching { SmartPlaylistType.valueOf(mediaId.removePrefix(PREFIX_SMART)) }.getOrNull() ?: return null
            val tracks = tracksForSmartMix(snapshot, type)
            return buildContainerItem(mediaId, smartMixTitle(type), "${tracks.size} tracks", tracks.firstNotNullOfOrNull { it.albumArtUri }, MediaMetadata.MEDIA_TYPE_PLAYLIST)
        }
        if (mediaId.startsWith(PREFIX_CUSTOM_SMART)) {
            val cid = mediaId.removePrefix(PREFIX_CUSTOM_SMART).toLongOrNull() ?: return null
            val custom = snapshot.customSmartPlaylists.find { it.id == cid } ?: return null
            return buildContainerItem(mediaId, custom.name, "${custom.trackIds.size} tracks", custom.coverArtUri, MediaMetadata.MEDIA_TYPE_PLAYLIST)
        }
        if (mediaId.startsWith(PREFIX_WORKSPACE)) {
            val wid = mediaId.removePrefix(PREFIX_WORKSPACE).toLongOrNull() ?: return null
            val workspace = snapshot.queueSnapshots.find { it.id == wid } ?: return null
            val tracks = tracksForWorkspace(snapshot, workspace)
            return buildContainerItem(mediaId, workspace.name, "${tracks.size} tracks", tracks.firstNotNullOfOrNull { it.albumArtUri }, MediaMetadata.MEDIA_TYPE_PLAYLIST)
        }

        return snapshot.tracks.find { it.id == mediaId }?.toBrowsableChildItem(NODE_ROOT)
    }

    fun searchAll(snapshot: LibraryTreeSnapshot, query: String): List<MediaItem> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return snapshot.tracks
            .filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true) ||
                    it.genre.contains(q, ignoreCase = true)
            }
            .map { it.toBrowsableChildItem(NODE_SEARCH) }
    }

    fun search(snapshot: LibraryTreeSnapshot, query: String, page: Int, pageSize: Int): Pair<List<MediaItem>, Int> {
        val all = searchAll(snapshot, query)
        return paginate(all, page, pageSize) to all.size
    }

    fun resolvePlayableItems(
        snapshot: LibraryTreeSnapshot,
        requestedItems: List<MediaItem>,
        requestedStartIndex: Int
    ): PlaybackResolution {
        if (requestedItems.isEmpty()) return PlaybackResolution(emptyList(), 0)
        val byId = snapshot.tracks.associateBy { it.id }

        if (requestedItems.size == 1) {
            val single = requestedItems.first()
            val mediaId = single.mediaId
            parsePlayMediaId(mediaId)?.let { (parentId, trackId) ->
                val containerTracks = if (parentId.startsWith(PREFIX_FOLDER)) {
                    val folderKey = parentId.removePrefix(PREFIX_FOLDER)
                    val node = resolveFolderNode(snapshot, folderKey)
                    if (node != null) {
                        if (node.tracks.any { it.id == trackId }) node.tracks
                        else FolderTreeBuilder.collectTracksRecursive(node)
                    } else {
                        MediaLibraryTrackBuilder.tracksForFolder(snapshot, folderKey, ::resolveFolderNode)
                    }
                } else {
                    MediaLibraryTrackBuilder.tracksForContainer(snapshot, parentId, ::resolveFolderNode)
                }
                if (containerTracks.isNotEmpty()) {
                    val idx = containerTracks.indexOfFirst { it.id == trackId }.coerceAtLeast(0)
                    return PlaybackResolution(containerTracks.map { it.toMediaItem() }, idx)
                }
                byId[trackId]?.let { return PlaybackResolution(listOf(it.toMediaItem()), 0) }
            }

            if (isContainerId(mediaId)) {
                val containerTracks = MediaLibraryTrackBuilder.tracksForContainer(snapshot, mediaId, ::resolveFolderNode)
                if (containerTracks.isNotEmpty()) {
                    var startIdx = 0
                    var pinned = emptySet<String>()
                    if (mediaId.startsWith(PREFIX_WORKSPACE)) {
                        val wid = mediaId.removePrefix(PREFIX_WORKSPACE).toLongOrNull()
                        snapshot.queueSnapshots.find { it.id == wid }?.let { workspace ->
                            startIdx = workspace.currentIndex.coerceIn(0, containerTracks.lastIndex)
                            pinned = workspace.pinnedTrackIds
                        }
                    }
                    return PlaybackResolution(containerTracks.map { it.toMediaItem() }, startIdx, pinned)
                }
            }

            val voiceQuery = single.requestMetadata.searchQuery?.trim().orEmpty()
            if (voiceQuery.isNotEmpty() && single.localConfiguration == null) {
                val matches = snapshot.tracks.filter {
                    it.title.contains(voiceQuery, ignoreCase = true) ||
                        it.artist.contains(voiceQuery, ignoreCase = true) ||
                        it.album.contains(voiceQuery, ignoreCase = true)
                }
                if (matches.isNotEmpty()) {
                    return PlaybackResolution(matches.map { it.toMediaItem() }, 0)
                }
            }
        }

        val resolved = requestedItems.mapNotNull { item ->
            val extractedTrackId = parsePlayMediaId(item.mediaId)?.second ?: item.mediaId
            val foundTrack = byId[extractedTrackId]
                ?: item.localConfiguration?.uri?.toString()?.let { uri ->
                    snapshot.tracks.find { it.contentUri == uri }
                }
            foundTrack?.toMediaItem() ?: item.takeIf { it.localConfiguration != null }
        }
        val safeStart = if (resolved.isEmpty()) 0 else requestedStartIndex.coerceIn(0, resolved.lastIndex)
        return PlaybackResolution(resolved, safeStart)
    }

    private fun buildAllChildren(snapshot: LibraryTreeSnapshot, parentId: String): List<MediaItem>? {
        val cached = cachedDataFor(snapshot)
        synchronized(cacheLock) { cached.childrenCache[parentId]?.let { return it } }
        val built = computeAllChildren(snapshot, cached.folderRoot, parentId) ?: return null
        synchronized(cacheLock) { cached.childrenCache[parentId] = built }
        return built
    }

    private fun computeAllChildren(
        snapshot: LibraryTreeSnapshot,
        folderRoot: FolderTreeNode,
        parentId: String
    ): List<MediaItem>? {
        return when {
            parentId == NODE_ROOT -> rootCategories(snapshot, folderRoot)
            parentId == NODE_FAVORITES -> MediaLibraryTrackBuilder.tracksForContainer(snapshot, parentId, ::resolveFolderNode)
                .map { it.toBrowsableChildItem(parentId) }
            parentId == NODE_ALBUMS -> snapshot.tracks
                .groupBy { "${it.album}||${it.artist}" }
                .entries
                .sortedBy { it.value.first().album.lowercase() }
                .map { (albumKey, list) ->
                    val first = list.first()
                    buildContainerItem("$PREFIX_ALBUM$albumKey", first.album, first.artist, list.firstNotNullOfOrNull { it.albumArtUri }, MediaMetadata.MEDIA_TYPE_ALBUM)
                }
            parentId == NODE_ARTISTS -> snapshot.tracks
                .groupBy { it.artist }
                .entries
                .sortedBy { it.key.lowercase() }
                .map { (artist, list) ->
                    buildContainerItem("$PREFIX_ARTIST$artist", artist, "${list.size} tracks", list.firstNotNullOfOrNull { it.albumArtUri }, MediaMetadata.MEDIA_TYPE_ARTIST)
                }
            parentId == NODE_FOLDERS -> folderRoot.childFolders.map { node ->
                val allInNode = FolderTreeBuilder.collectTracksRecursive(node)
                buildContainerItem("$PREFIX_FOLDER${node.fullPath}", node.name, buildFolderSubtitle(node.childFolders.size, node.totalTrackCount), allInNode.firstNotNullOfOrNull { it.albumArtUri }, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            }
            parentId.startsWith(PREFIX_FOLDER) -> {
                val folderKey = parentId.removePrefix(PREFIX_FOLDER)
                val node = resolveFolderNode(snapshot, folderKey)
                if (node != null) {
                    buildList {
                        node.childFolders.forEach { child ->
                            val childTracks = FolderTreeBuilder.collectTracksRecursive(child)
                            add(buildContainerItem("$PREFIX_FOLDER${child.fullPath}", child.name, buildFolderSubtitle(child.childFolders.size, child.totalTrackCount), childTracks.firstNotNullOfOrNull { it.albumArtUri }, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED))
                        }
                        node.tracks.forEach { track -> add(track.toBrowsableChildItem("$PREFIX_FOLDER${node.fullPath}")) }
                    }
                } else {
                    val flat = MediaLibraryTrackBuilder.tracksForFolder(snapshot, folderKey, ::resolveFolderNode)
                    if (flat.isEmpty()) null else flat.map { it.toBrowsableChildItem(parentId) }
                }
            }
            parentId == NODE_PLAYLISTS -> snapshot.playlists.map { p ->
                buildContainerItem("$PREFIX_PLAYLIST${p.id}", p.name, "${p.trackIds.size} tracks", p.coverArtUri, MediaMetadata.MEDIA_TYPE_PLAYLIST)
            }
            parentId == NODE_SMART_MIXES -> buildList {
                SmartPlaylistType.entries.forEach { type ->
                    val mixTracks = tracksForSmartMix(snapshot, type)
                    add(buildContainerItem("$PREFIX_SMART${type.name}", smartMixTitle(type), "${mixTracks.size} tracks", mixTracks.firstNotNullOfOrNull { it.albumArtUri }, MediaMetadata.MEDIA_TYPE_PLAYLIST))
                }
                snapshot.customSmartPlaylists.forEach { custom ->
                    add(buildContainerItem("$PREFIX_CUSTOM_SMART${custom.id}", custom.name, "${custom.trackIds.size} tracks", custom.coverArtUri, MediaMetadata.MEDIA_TYPE_PLAYLIST))
                }
            }
            parentId == NODE_WORKSPACES -> snapshot.queueSnapshots.map { w ->
                val resolved = tracksForWorkspace(snapshot, w)
                buildContainerItem("$PREFIX_WORKSPACE${w.id}", w.name, "${resolved.size} tracks", resolved.firstNotNullOfOrNull { it.albumArtUri }, MediaMetadata.MEDIA_TYPE_PLAYLIST)
            }
            isContainerId(parentId) -> {
                if (!containerExists(snapshot, parentId)) return null
                MediaLibraryTrackBuilder.tracksForContainer(snapshot, parentId, ::resolveFolderNode).map { it.toBrowsableChildItem(parentId) }
            }
            else -> null
        }
    }

    private fun rootCategories(
        snapshot: LibraryTreeSnapshot,
        folderRoot: FolderTreeNode = cachedDataFor(snapshot).folderRoot
    ): List<MediaItem> {
        val favCount = snapshot.tracks.count { it.isFavorite }
        val albumCount = snapshot.tracks.map { "${it.album}||${it.artist}" }.distinct().size
        val artistCount = snapshot.tracks.map { it.artist }.distinct().size
        val folderCount = folderRoot.childFolders.size
        val mixCount = SmartPlaylistType.entries.size + snapshot.customSmartPlaylists.size
        return listOf(
            buildContainerItem(NODE_FAVORITES, "Favorites", "$favCount tracks", snapshot.tracks.firstOrNull { it.isFavorite && it.albumArtUri != null }?.albumArtUri, MediaMetadata.MEDIA_TYPE_PLAYLIST),
            buildContainerItem(NODE_ALBUMS, "Albums", "$albumCount albums", null, MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS),
            buildContainerItem(NODE_ARTISTS, "Artists", "$artistCount artists", null, MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS),
            buildContainerItem(NODE_FOLDERS, "Folders", "$folderCount folders", null, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
            buildContainerItem(NODE_PLAYLISTS, "Playlists", "${snapshot.playlists.size} playlists", snapshot.playlists.firstOrNull { it.coverArtUri != null }?.coverArtUri, MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS),
            buildContainerItem(NODE_SMART_MIXES, "Smart Mixes", "$mixCount mixes", null, MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS),
            buildContainerItem(NODE_WORKSPACES, "Queue Workspaces", "${snapshot.queueSnapshots.size} saved", null, MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
        )
    }

    private fun parsePlayMediaId(mediaId: String): Pair<String, String>? {
        if (!mediaId.startsWith(PREFIX_PLAY)) return null
        val remainder = mediaId.removePrefix(PREFIX_PLAY)
        val sep = remainder.lastIndexOf('|')
        if (sep <= 0 || sep >= remainder.lastIndex) return null
        return remainder.substring(0, sep) to remainder.substring(sep + 1)
    }

    private fun isContainerId(id: String): Boolean =
        id == NODE_FAVORITES ||
            id.startsWith(PREFIX_ALBUM) ||
            id.startsWith(PREFIX_ARTIST) ||
            id.startsWith(PREFIX_FOLDER) ||
            id.startsWith(PREFIX_PLAYLIST) ||
            id.startsWith(PREFIX_SMART) ||
            id.startsWith(PREFIX_CUSTOM_SMART) ||
            id.startsWith(PREFIX_WORKSPACE)

    private fun containerExists(snapshot: LibraryTreeSnapshot, parentId: String): Boolean = when {
        parentId == NODE_FAVORITES -> true
        parentId.startsWith(PREFIX_ALBUM) -> tracksForAlbum(snapshot, parentId.removePrefix(PREFIX_ALBUM)).isNotEmpty()
        parentId.startsWith(PREFIX_ARTIST) -> tracksForArtist(snapshot, parentId.removePrefix(PREFIX_ARTIST)).isNotEmpty()
        parentId.startsWith(PREFIX_FOLDER) -> MediaLibraryTrackBuilder.tracksForFolder(snapshot, parentId.removePrefix(PREFIX_FOLDER), ::resolveFolderNode).isNotEmpty()
        parentId.startsWith(PREFIX_PLAYLIST) -> {
            val id = parentId.removePrefix(PREFIX_PLAYLIST).toLongOrNull() ?: return false
            snapshot.playlists.any { it.id == id }
        }
        parentId.startsWith(PREFIX_SMART) -> SmartPlaylistType.entries.any { it.name == parentId.removePrefix(PREFIX_SMART) }
        parentId.startsWith(PREFIX_CUSTOM_SMART) -> {
            val id = parentId.removePrefix(PREFIX_CUSTOM_SMART).toLongOrNull() ?: return false
            snapshot.customSmartPlaylists.any { it.id == id }
        }
        parentId.startsWith(PREFIX_WORKSPACE) -> {
            val id = parentId.removePrefix(PREFIX_WORKSPACE).toLongOrNull() ?: return false
            snapshot.queueSnapshots.any { it.id == id }
        }
        else -> false
    }

    private fun resolveFolderNode(snapshot: LibraryTreeSnapshot, rawPath: String): FolderTreeNode? {
        val normalized = FolderTreeBuilder.normalizePath(rawPath)
        if (normalized.isEmpty()) return null
        val root = cachedDataFor(snapshot).folderRoot
        val found = FolderTreeBuilder.findNode(root, normalized)
        return if (found.fullPath.equals(normalized, ignoreCase = true)) found else null
    }
}
