package com.example.playback

import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.example.data.model.AudioTrack
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.FolderTreeNode
import com.example.data.model.PlaylistInfo
import com.example.data.model.QueueSnapshotSummary
import com.example.data.model.SmartPlaylistType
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

    private const val PREFIX_ALBUM = "sb_album:"
    private const val PREFIX_ARTIST = "sb_artist:"
    private const val PREFIX_FOLDER = "sb_folder:"
    private const val PREFIX_PLAYLIST = "sb_playlist:"
    private const val PREFIX_SMART = "sb_smart:"
    private const val PREFIX_CUSTOM_SMART = "sb_csmart:"
    private const val PREFIX_WORKSPACE = "sb_workspace:"
    private const val PREFIX_PLAY = "sb_play|"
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
            val created = CachedSnapshotData(
                snapshot = snapshot,
                folderRoot = FolderTreeBuilder.buildRoot(snapshot.tracks)
            )
            snapshotCache = created
            return created
        }
    }

    internal fun clearSnapshotCache() {
        synchronized(cacheLock) {
            snapshotCache = null
        }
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

    fun getChildren(
        snapshot: LibraryTreeSnapshot,
        parentId: String,
        page: Int,
        pageSize: Int
    ): List<MediaItem>? {
        val all = buildAllChildren(snapshot, parentId) ?: return null
        return paginate(all, page, pageSize)
    }

    fun getChildCount(snapshot: LibraryTreeSnapshot, parentId: String): Int {
        return buildAllChildren(snapshot, parentId)?.size ?: 0
    }

    fun getItem(snapshot: LibraryTreeSnapshot, mediaId: String): MediaItem? {
        if (mediaId == NODE_ROOT) return rootItem()
        rootCategories(snapshot).find { it.mediaId == mediaId }?.let { return it }

        parsePlayMediaId(mediaId)?.let { (parentId, trackId) ->
            val track = snapshot.tracks.find { it.id == trackId } ?: return null
            return track.toBrowsableChildItem(parentId)
        }

        if (mediaId.startsWith(PREFIX_ALBUM)) {
            val key = mediaId.removePrefix(PREFIX_ALBUM)
            val tracks = tracksForAlbum(snapshot, key)
            val first = tracks.firstOrNull() ?: return null
            return buildContainerItem(
                mediaId = mediaId,
                title = first.album,
                subtitle = first.artist,
                artUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                mediaType = MediaMetadata.MEDIA_TYPE_ALBUM
            )
        }
        if (mediaId.startsWith(PREFIX_ARTIST)) {
            val artist = mediaId.removePrefix(PREFIX_ARTIST)
            val tracks = tracksForArtist(snapshot, artist)
            if (tracks.isEmpty()) return null
            return buildContainerItem(
                mediaId = mediaId,
                title = artist,
                subtitle = "${tracks.size} tracks",
                artUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                mediaType = MediaMetadata.MEDIA_TYPE_ARTIST
            )
        }
        if (mediaId.startsWith(PREFIX_FOLDER)) {
            val folderKey = mediaId.removePrefix(PREFIX_FOLDER)
            val node = resolveFolderNode(snapshot, folderKey)
            if (node != null) {
                val allTracks = FolderTreeBuilder.collectTracksRecursive(node)
                val subCount = node.childFolders.size
                val subtitle = buildFolderSubtitle(subCount, node.totalTrackCount)
                return buildContainerItem(
                    mediaId = "$PREFIX_FOLDER${node.fullPath}",
                    title = node.name,
                    subtitle = subtitle,
                    artUri = allTracks.firstNotNullOfOrNull { it.albumArtUri },
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
                )
            }
            val tracks = tracksForFolder(snapshot, folderKey)
            if (tracks.isEmpty()) return null
            return buildContainerItem(
                mediaId = mediaId,
                title = folderKey.substringAfterLast('/'),
                subtitle = "${tracks.size} tracks",
                artUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
            )
        }
        if (mediaId.startsWith(PREFIX_PLAYLIST)) {
            val pid = mediaId.removePrefix(PREFIX_PLAYLIST).toLongOrNull() ?: return null
            val playlist = snapshot.playlists.find { it.id == pid } ?: return null
            return buildContainerItem(
                mediaId = mediaId,
                title = playlist.name,
                subtitle = "${playlist.trackIds.size} tracks",
                artUri = playlist.coverArtUri,
                mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST
            )
        }
        if (mediaId.startsWith(PREFIX_SMART)) {
            val typeName = mediaId.removePrefix(PREFIX_SMART)
            val type = runCatching { SmartPlaylistType.valueOf(typeName) }.getOrNull() ?: return null
            val tracks = tracksForSmartMix(snapshot, type)
            return buildContainerItem(
                mediaId = mediaId,
                title = smartMixTitle(type),
                subtitle = "${tracks.size} tracks",
                artUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST
            )
        }
        if (mediaId.startsWith(PREFIX_CUSTOM_SMART)) {
            val cid = mediaId.removePrefix(PREFIX_CUSTOM_SMART).toLongOrNull() ?: return null
            val custom = snapshot.customSmartPlaylists.find { it.id == cid } ?: return null
            return buildContainerItem(
                mediaId = mediaId,
                title = custom.name,
                subtitle = "${custom.trackIds.size} tracks",
                artUri = custom.coverArtUri,
                mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST
            )
        }
        if (mediaId.startsWith(PREFIX_WORKSPACE)) {
            val wid = mediaId.removePrefix(PREFIX_WORKSPACE).toLongOrNull() ?: return null
            val workspace = snapshot.queueSnapshots.find { it.id == wid } ?: return null
            val tracks = tracksForWorkspace(snapshot, workspace)
            return buildContainerItem(
                mediaId = mediaId,
                title = workspace.name,
                subtitle = "${tracks.size} tracks",
                artUri = tracks.firstNotNullOfOrNull { it.albumArtUri },
                mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST
            )
        }

        val directTrack = snapshot.tracks.find { it.id == mediaId }
        return directTrack?.toBrowsableChildItem(NODE_ROOT)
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

    fun search(
        snapshot: LibraryTreeSnapshot,
        query: String,
        page: Int,
        pageSize: Int
    ): Pair<List<MediaItem>, Int> {
        val all = searchAll(snapshot, query)
        return paginate(all, page, pageSize) to all.size
    }

    fun resolvePlayableItems(
        snapshot: LibraryTreeSnapshot,
        requestedItems: List<MediaItem>,
        requestedStartIndex: Int
    ): PlaybackResolution {
        if (requestedItems.isEmpty()) {
            return PlaybackResolution(emptyList(), 0)
        }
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
                        tracksForFolder(snapshot, folderKey)
                    }
                } else {
                    tracksForContainer(snapshot, parentId)
                }
                if (containerTracks.isNotEmpty()) {
                    val idx = containerTracks.indexOfFirst { it.id == trackId }.coerceAtLeast(0)
                    return PlaybackResolution(
                        mediaItems = containerTracks.map { it.toMediaItem() },
                        startIndex = idx
                    )
                }
                val fallbackTrack = byId[trackId]
                if (fallbackTrack != null) {
                    return PlaybackResolution(listOf(fallbackTrack.toMediaItem()), 0)
                }
            }

            if (isContainerId(mediaId)) {
                val containerTracks = tracksForContainer(snapshot, mediaId)
                if (containerTracks.isNotEmpty()) {
                    var startIdx = 0
                    var pinned = emptySet<String>()
                    if (mediaId.startsWith(PREFIX_WORKSPACE)) {
                        val wid = mediaId.removePrefix(PREFIX_WORKSPACE).toLongOrNull()
                        val workspace = snapshot.queueSnapshots.find { it.id == wid }
                        if (workspace != null) {
                            startIdx = workspace.currentIndex.coerceIn(0, containerTracks.lastIndex)
                            pinned = workspace.pinnedTrackIds
                        }
                    }
                    return PlaybackResolution(
                        mediaItems = containerTracks.map { it.toMediaItem() },
                        startIndex = startIdx,
                        pinnedTrackIds = pinned
                    )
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
            val rawId = item.mediaId
            val extractedTrackId = parsePlayMediaId(rawId)?.second ?: rawId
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
        synchronized(cacheLock) {
            cached.childrenCache[parentId]?.let { return it }
        }
        val built = computeAllChildren(snapshot, cached.folderRoot, parentId) ?: return null
        synchronized(cacheLock) {
            cached.childrenCache[parentId] = built
        }
        return built
    }

    private fun computeAllChildren(
        snapshot: LibraryTreeSnapshot,
        folderRoot: FolderTreeNode,
        parentId: String
    ): List<MediaItem>? {
        return when {
            parentId == NODE_ROOT -> rootCategories(snapshot, folderRoot)
            parentId == NODE_FAVORITES -> tracksForContainer(snapshot, parentId)
                .map { it.toBrowsableChildItem(parentId) }
            parentId == NODE_ALBUMS -> snapshot.tracks
                .groupBy { "${it.album}||${it.artist}" }
                .entries
                .sortedBy { it.value.first().album.lowercase() }
                .map { (albumKey, list) ->
                    val first = list.first()
                    buildContainerItem(
                        mediaId = "$PREFIX_ALBUM$albumKey",
                        title = first.album,
                        subtitle = first.artist,
                        artUri = list.firstNotNullOfOrNull { it.albumArtUri },
                        mediaType = MediaMetadata.MEDIA_TYPE_ALBUM
                    )
                }
            parentId == NODE_ARTISTS -> snapshot.tracks
                .groupBy { it.artist }
                .entries
                .sortedBy { it.key.lowercase() }
                .map { (artist, list) ->
                    buildContainerItem(
                        mediaId = "$PREFIX_ARTIST$artist",
                        title = artist,
                        subtitle = "${list.size} tracks",
                        artUri = list.firstNotNullOfOrNull { it.albumArtUri },
                        mediaType = MediaMetadata.MEDIA_TYPE_ARTIST
                    )
                }
            parentId == NODE_FOLDERS -> folderRoot.childFolders.map { node ->
                val allInNode = FolderTreeBuilder.collectTracksRecursive(node)
                buildContainerItem(
                    mediaId = "$PREFIX_FOLDER${node.fullPath}",
                    title = node.name,
                    subtitle = buildFolderSubtitle(node.childFolders.size, node.totalTrackCount),
                    artUri = allInNode.firstNotNullOfOrNull { it.albumArtUri },
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
                )
            }
            parentId.startsWith(PREFIX_FOLDER) -> {
                val folderKey = parentId.removePrefix(PREFIX_FOLDER)
                val node = resolveFolderNode(snapshot, folderKey)
                if (node != null) {
                    buildList {
                        node.childFolders.forEach { child ->
                            val childTracks = FolderTreeBuilder.collectTracksRecursive(child)
                            add(
                                buildContainerItem(
                                    mediaId = "$PREFIX_FOLDER${child.fullPath}",
                                    title = child.name,
                                    subtitle = buildFolderSubtitle(child.childFolders.size, child.totalTrackCount),
                                    artUri = childTracks.firstNotNullOfOrNull { it.albumArtUri },
                                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
                                )
                            )
                        }
                        node.tracks.forEach { track ->
                            add(track.toBrowsableChildItem("$PREFIX_FOLDER${node.fullPath}"))
                        }
                    }
                } else {
                    val flat = tracksForFolder(snapshot, folderKey)
                    if (flat.isEmpty()) null else flat.map { it.toBrowsableChildItem(parentId) }
                }
            }
            parentId == NODE_PLAYLISTS -> snapshot.playlists.map { playlist ->
                buildContainerItem(
                    mediaId = "$PREFIX_PLAYLIST${playlist.id}",
                    title = playlist.name,
                    subtitle = "${playlist.trackIds.size} tracks",
                    artUri = playlist.coverArtUri,
                    mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST
                )
            }
            parentId == NODE_SMART_MIXES -> buildList {
                SmartPlaylistType.entries.forEach { type ->
                    val mixTracks = tracksForSmartMix(snapshot, type)
                    add(
                        buildContainerItem(
                            mediaId = "$PREFIX_SMART${type.name}",
                            title = smartMixTitle(type),
                            subtitle = "${mixTracks.size} tracks",
                            artUri = mixTracks.firstNotNullOfOrNull { it.albumArtUri },
                            mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST
                        )
                    )
                }
                snapshot.customSmartPlaylists.forEach { custom ->
                    add(
                        buildContainerItem(
                            mediaId = "$PREFIX_CUSTOM_SMART${custom.id}",
                            title = custom.name,
                            subtitle = "${custom.trackIds.size} tracks",
                            artUri = custom.coverArtUri,
                            mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST
                        )
                    )
                }
            }
            parentId == NODE_WORKSPACES -> snapshot.queueSnapshots.map { workspace ->
                val resolved = tracksForWorkspace(snapshot, workspace)
                buildContainerItem(
                    mediaId = "$PREFIX_WORKSPACE${workspace.id}",
                    title = workspace.name,
                    subtitle = "${resolved.size} tracks",
                    artUri = resolved.firstNotNullOfOrNull { it.albumArtUri },
                    mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST
                )
            }
            isContainerId(parentId) -> {
                if (!containerExists(snapshot, parentId)) return null
                tracksForContainer(snapshot, parentId).map { it.toBrowsableChildItem(parentId) }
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
            buildContainerItem(
                mediaId = NODE_FAVORITES,
                title = "Favorites",
                subtitle = "$favCount tracks",
                artUri = snapshot.tracks.firstOrNull { it.isFavorite && it.albumArtUri != null }?.albumArtUri,
                mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST
            ),
            buildContainerItem(
                mediaId = NODE_ALBUMS,
                title = "Albums",
                subtitle = "$albumCount albums",
                artUri = null,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS
            ),
            buildContainerItem(
                mediaId = NODE_ARTISTS,
                title = "Artists",
                subtitle = "$artistCount artists",
                artUri = null,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS
            ),
            buildContainerItem(
                mediaId = NODE_FOLDERS,
                title = "Folders",
                subtitle = "$folderCount folders",
                artUri = null,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
            ),
            buildContainerItem(
                mediaId = NODE_PLAYLISTS,
                title = "Playlists",
                subtitle = "${snapshot.playlists.size} playlists",
                artUri = snapshot.playlists.firstOrNull { it.coverArtUri != null }?.coverArtUri,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS
            ),
            buildContainerItem(
                mediaId = NODE_SMART_MIXES,
                title = "Smart Mixes",
                subtitle = "$mixCount mixes",
                artUri = null,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS
            ),
            buildContainerItem(
                mediaId = NODE_WORKSPACES,
                title = "Queue Workspaces",
                subtitle = "${snapshot.queueSnapshots.size} saved",
                artUri = null,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS
            )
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

    private fun containerExists(snapshot: LibraryTreeSnapshot, parentId: String): Boolean {
        return when {
            parentId == NODE_FAVORITES -> true
            parentId.startsWith(PREFIX_ALBUM) -> tracksForAlbum(snapshot, parentId.removePrefix(PREFIX_ALBUM)).isNotEmpty()
            parentId.startsWith(PREFIX_ARTIST) -> tracksForArtist(snapshot, parentId.removePrefix(PREFIX_ARTIST)).isNotEmpty()
            parentId.startsWith(PREFIX_FOLDER) -> tracksForFolder(snapshot, parentId.removePrefix(PREFIX_FOLDER)).isNotEmpty()
            parentId.startsWith(PREFIX_PLAYLIST) -> {
                val id = parentId.removePrefix(PREFIX_PLAYLIST).toLongOrNull() ?: return false
                snapshot.playlists.any { it.id == id }
            }
            parentId.startsWith(PREFIX_SMART) -> {
                val name = parentId.removePrefix(PREFIX_SMART)
                SmartPlaylistType.entries.any { it.name == name }
            }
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
    }

    private fun tracksForContainer(snapshot: LibraryTreeSnapshot, parentId: String): List<AudioTrack> {
        return when {
            parentId == NODE_FAVORITES -> snapshot.tracks
                .filter { it.isFavorite }
                .sortedBy { it.title.lowercase() }
            parentId.startsWith(PREFIX_ALBUM) -> tracksForAlbum(snapshot, parentId.removePrefix(PREFIX_ALBUM))
            parentId.startsWith(PREFIX_ARTIST) -> tracksForArtist(snapshot, parentId.removePrefix(PREFIX_ARTIST))
            parentId.startsWith(PREFIX_FOLDER) -> tracksForFolder(snapshot, parentId.removePrefix(PREFIX_FOLDER))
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

    private fun tracksForAlbum(snapshot: LibraryTreeSnapshot, albumKey: String): List<AudioTrack> {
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

    private fun tracksForArtist(snapshot: LibraryTreeSnapshot, artist: String): List<AudioTrack> {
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

    private fun resolveFolderNode(snapshot: LibraryTreeSnapshot, rawPath: String): FolderTreeNode? {
        val normalized = FolderTreeBuilder.normalizePath(rawPath)
        if (normalized.isEmpty()) return null
        val root = cachedDataFor(snapshot).folderRoot
        val found = FolderTreeBuilder.findNode(root, normalized)
        return if (found.fullPath.equals(normalized, ignoreCase = true)) found else null
    }

    private fun buildFolderSubtitle(subFolderCount: Int, totalTrackCount: Int): String = when {
        subFolderCount > 0 -> "$subFolderCount folders • $totalTrackCount tracks"
        else -> "$totalTrackCount tracks"
    }

    private fun tracksForFolder(snapshot: LibraryTreeSnapshot, folderKey: String): List<AudioTrack> {
        resolveFolderNode(snapshot, folderKey)?.let { node ->
            return FolderTreeBuilder.collectTracksRecursive(node)
        }
        return snapshot.tracks
            .filter { it.folderName == folderKey }
            .sortedBy { it.title.lowercase() }
    }

    private fun tracksForSmartMix(snapshot: LibraryTreeSnapshot, type: SmartPlaylistType): List<AudioTrack> {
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

    private fun tracksForWorkspace(
        snapshot: LibraryTreeSnapshot,
        workspace: QueueSnapshotSummary
    ): List<AudioTrack> {
        val byId = snapshot.tracks.associateBy { it.id }
        return workspace.trackIds.mapNotNull { byId[it] }
    }

    private fun smartMixTitle(type: SmartPlaylistType): String = when (type) {
        SmartPlaylistType.LIKED -> "Liked Songs"
        SmartPlaylistType.MOST_PLAYED -> "Most Played"
        SmartPlaylistType.RECENTLY_ADDED -> "Recently Added"
        SmartPlaylistType.LOSSLESS_VAULT -> "Lossless Studio Vault"
        SmartPlaylistType.UNPLAYED_GEMS -> "Unplayed Gems"
    }

    private fun buildContainerItem(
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

    private fun AudioTrack.toBrowsableChildItem(parentId: String): MediaItem {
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

    private fun paginate(items: List<MediaItem>, page: Int, pageSize: Int): List<MediaItem> {
        if (page < 0 || pageSize <= 0) return emptyList()
        val from = page * pageSize
        if (from >= items.size) return emptyList()
        val to = (from + pageSize).coerceAtMost(items.size)
        return items.subList(from, to)
    }
}
