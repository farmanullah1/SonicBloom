package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.PlaylistInfo
import com.example.data.model.SmartMixTemplate
import com.example.data.model.SmartPlaylistType
import com.example.data.model.TrackAnnotation
import com.example.ui.components.PlaylistNameDialog
import com.example.ui.components.SonicBloomTopBar
import com.example.ui.components.StudioEmptyState
import com.example.ui.theme.LocalReduceMotion
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.data.model.computeHistoryMoodMixes
import com.example.data.model.groupHistoryByDay
import com.example.ui.components.RecentlyPlayedTimelineSheet
import com.example.ui.components.liquidGlassSurface
import com.example.ui.theme.LocalStudioExt
import com.example.ui.util.PlaylistSmartSortMode
import com.example.ui.viewmodel.LibraryUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaylistsScreen(
    libraryState: LibraryUiState,
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSmartPlaylist: (SmartPlaylistType) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    isDuplicatePlaylistName: (String, Long?) -> Boolean,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    modifier: Modifier = Modifier,
    currentTrackId: String? = null,
    isPlaying: Boolean = false,
    onOpenBatchTrackPicker: ((Long) -> Unit)? = null,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit = { _, _ -> },
    onToggleFavorite: (AudioTrack) -> Unit = {},
    onTrackMoreClick: (AudioTrack, Long?) -> Unit = { _, _ -> },
    onSwipeQueueNext: ((AudioTrack) -> Unit)? = null,
    onRemoveTrackFromPlaylist: ((Long, String) -> Unit)? = null,
    onReorderPlaylistTracks: ((Long, Int, Int) -> Unit)? = null,
    selectedTrackIds: Set<String> = emptySet(),
    onToggleSelectTrack: (String) -> Unit = {},
    onSelectAllTracks: (List<AudioTrack>) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onBatchPlayNext: (List<AudioTrack>) -> Unit = {},
    onBatchAddToQueue: (List<AudioTrack>) -> Unit = {},
    onBatchOpenPlaylistPicker: () -> Unit = {},
    onBatchRemoveFromPlaylist: ((Long) -> Unit)? = null,
    onImportM3uClick: () -> Unit = {},
    onExportPlaylistM3u: ((PlaylistInfo) -> Unit)? = null,
    onOpenGlobalSearch: (() -> Unit)? = null,
    onBatchEditTags: ((List<AudioTrack>) -> Unit)? = null,
    onCreateSmartMix: (() -> Unit)? = null,
    onEditSmartMix: ((CustomSmartPlaylist) -> Unit)? = null,
    onOpenCustomSmartPlaylist: ((Long) -> Unit)? = null,
    onDeduplicatePlaylist: ((Long, List<AudioTrack>) -> Unit)? = null,
    onSmartSortPlaylist: ((Long, List<AudioTrack>, PlaylistSmartSortMode) -> Unit)? = null,
    onCreateSmartMixTemplate: ((SmartMixTemplate) -> Unit)? = null,
    onBulkExportPlaylists: (() -> Unit)? = null,
    onTogglePinPlaylist: ((Long) -> Unit)? = null,
    trackAnnotations: Map<String, TrackAnnotation> = emptyMap(),
    onClonePlaylist: ((Long) -> Unit)? = null,
    onClearHistoryTimeline: (() -> Unit)? = null,
    bottomOverlayPadding: Dp = 0.dp
) {
    val reduceMotion = LocalReduceMotion.current
    val ext = LocalStudioExt.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showTimelineSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistInfo?>(null) }
    var paneSelection by remember { mutableStateOf<PlaylistSelection>(PlaylistSelection.Smart(SmartPlaylistType.LIKED)) }

    val tracksById = remember(libraryState.allTracks) {
        libraryState.allTracks.associateBy { it.id }
    }
    val moodMixes = remember(libraryState.allTracks, trackAnnotations) {
        computeHistoryMoodMixes(libraryState.allTracks, annotations = trackAnnotations)
    }
    val timelineSections = remember(libraryState.allTracks, libraryState.historyTimestamps) {
        groupHistoryByDay(libraryState.allTracks, libraryState.historyTimestamps)
    }

    val sortedPlaylists = remember(libraryState.playlists, libraryState.pinnedPlaylistIds) {
        if (libraryState.pinnedPlaylistIds.isEmpty()) libraryState.playlists
        else {
            val (pinned, others) = libraryState.playlists.partition {
                libraryState.pinnedPlaylistIds.contains(it.id)
            }
            pinned + others
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useTwoPane = maxWidth >= 840.dp

        val listPane: @Composable (Modifier) -> Unit = { paneModifier ->
            Column(modifier = paneModifier) {
                SonicBloomTopBar(
                    title = stringResource(R.string.nav_playlists),
                    subtitle = "${libraryState.playlists.size} custom • 5 smart mixes",
                    themeMode = libraryState.themeMode,
                    onCycleTheme = onCycleTheme,
                    onOpenSettings = onOpenSettings,
                    onOpenGlobalSearch = onOpenGlobalSearch
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("playlists_lazy_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp + bottomOverlayPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (ext.showScreenHeaderBanner) {
                        item { SmartMixShowcaseBanner() }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val selectSmart: (SmartPlaylistType) -> Unit = { type ->
                                if (useTwoPane) paneSelection = PlaylistSelection.Smart(type)
                                else onOpenSmartPlaylist(type)
                            }
                            SmartPlaylistCard(
                                title = stringResource(R.string.playlist_liked_songs),
                                trackCount = libraryState.favoriteTracks.size,
                                icon = Icons.Filled.Favorite,
                                accentColor = MaterialTheme.colorScheme.primary,
                                smartType = SmartPlaylistType.LIKED,
                                isSelected = useTwoPane && paneSelection == PlaylistSelection.Smart(SmartPlaylistType.LIKED),
                                testTag = "smart_playlist_liked",
                                onClick = { selectSmart(SmartPlaylistType.LIKED) }
                            )
                            SmartPlaylistCard(
                                title = stringResource(R.string.playlist_lossless_vault),
                                trackCount = libraryState.losslessVaultTracks.size,
                                icon = Icons.Filled.HighQuality,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                smartType = SmartPlaylistType.LOSSLESS_VAULT,
                                isSelected = useTwoPane && paneSelection == PlaylistSelection.Smart(SmartPlaylistType.LOSSLESS_VAULT),
                                testTag = "smart_playlist_lossless_vault",
                                onClick = { selectSmart(SmartPlaylistType.LOSSLESS_VAULT) }
                            )
                            SmartPlaylistCard(
                                title = stringResource(R.string.playlist_unplayed_gems),
                                trackCount = libraryState.unplayedGemsTracks.size,
                                icon = Icons.Filled.AutoAwesome,
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                smartType = SmartPlaylistType.UNPLAYED_GEMS,
                                isSelected = useTwoPane && paneSelection == PlaylistSelection.Smart(SmartPlaylistType.UNPLAYED_GEMS),
                                testTag = "smart_playlist_unplayed_gems",
                                onClick = { selectSmart(SmartPlaylistType.UNPLAYED_GEMS) }
                            )
                            SmartPlaylistCard(
                                title = stringResource(R.string.playlist_most_played),
                                trackCount = libraryState.mostPlayedTracks.size,
                                icon = Icons.AutoMirrored.Filled.TrendingUp,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                smartType = SmartPlaylistType.MOST_PLAYED,
                                isSelected = useTwoPane && paneSelection == PlaylistSelection.Smart(SmartPlaylistType.MOST_PLAYED),
                                testTag = "smart_playlist_most_played",
                                onClick = { selectSmart(SmartPlaylistType.MOST_PLAYED) }
                            )
                            SmartPlaylistCard(
                                title = stringResource(R.string.playlist_recently_added),
                                trackCount = libraryState.recentlyAddedTracks.size,
                                icon = Icons.Filled.History,
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                smartType = SmartPlaylistType.RECENTLY_ADDED,
                                isSelected = useTwoPane && paneSelection == PlaylistSelection.Smart(SmartPlaylistType.RECENTLY_ADDED),
                                testTag = "smart_playlist_recently_added",
                                onClick = { selectSmart(SmartPlaylistType.RECENTLY_ADDED) }
                            )
                        }
                    }

                    if (onCreateSmartMix != null || libraryState.customSmartPlaylists.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Custom Smart Mixes",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                if (onCreateSmartMix != null) {
                                    FilledTonalButton(
                                        onClick = onCreateSmartMix,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("playlists_new_smart_mix_button")
                                    ) {
                                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.smart_mix_new), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }

                        items(libraryState.customSmartPlaylists, key = { "csmart_${it.id}" }) { smart ->
                            val isSelected = useTwoPane && paneSelection == PlaylistSelection.CustomSmart(smart.id)
                            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
                            val cardShape = RoundedCornerShape(18.dp)
                            Surface(
                                color = Color.Transparent,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                shape = cardShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlassSurface(
                                        shape = cardShape,
                                        isDark = isDark,
                                        baseColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                        surfaceAlpha = if (isSelected) (if (isDark) 0.42f else 0.78f) else (if (isDark) 0.52f else 0.80f),
                                        accentColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    )
                                    .clip(cardShape)
                                    .clickable {
                                        if (useTwoPane) paneSelection = PlaylistSelection.CustomSmart(smart.id)
                                        else onOpenCustomSmartPlaylist?.invoke(smart.id)
                                    }
                                    .testTag("custom_smart_playlist_card_${smart.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = smart.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${smart.trackIds.size} tracks • ${smart.ruleSet.rules.size} rule(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (onEditSmartMix != null) {
                                        IconButton(
                                            onClick = { onEditSmartMix(smart) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("custom_smart_edit_${smart.id}")
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit Smart Mix", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Custom Playlists",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (libraryState.playlists.isNotEmpty() && onBulkExportPlaylists != null) {
                                    OutlinedButton(
                                        onClick = onBulkExportPlaylists,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("playlists_bulk_export_button")
                                    ) {
                                        Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Export ZIP", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                OutlinedButton(
                                    onClick = onImportM3uClick,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("import_m3u_button")
                                ) {
                                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.action_import_m3u), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                FilledTonalButton(
                                    onClick = { showCreateDialog = true },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("create_playlist_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_create_playlist), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    if (sortedPlaylists.isEmpty()) {
                        item {
                            StudioEmptyState(
                                icon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.QueueMusic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                title = stringResource(R.string.empty_playlists_title),
                                subtitle = stringResource(R.string.empty_playlists_subtitle),
                                illustrationResId = R.drawable.img_empty_library_art,
                                illustrationContentDescription = stringResource(R.string.cd_empty_library_illustration),
                                action = {
                                    FilledTonalButton(
                                        onClick = { showCreateDialog = true },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_create_playlist))
                                    }
                                }
                            )
                        }
                    } else {
                        items(sortedPlaylists, key = { it.id }) { playlist ->
                            val covers = remember(playlist.trackIds, tracksById) {
                                playlist.trackIds.mapNotNull { tracksById[it]?.albumArtUri }.distinct().take(4)
                            }
                            CustomPlaylistRowCard(
                                playlist = playlist,
                                isSelected = useTwoPane && paneSelection == PlaylistSelection.Custom(playlist.id),
                                isPinned = libraryState.pinnedPlaylistIds.contains(playlist.id),
                                coverArtUris = covers,
                                onClick = {
                                    if (useTwoPane) paneSelection = PlaylistSelection.Custom(playlist.id)
                                    else onOpenPlaylist(playlist.id)
                                },
                                onTogglePin = onTogglePinPlaylist?.let { fn -> { fn(playlist.id) } },
                                onRename = { renameTarget = playlist },
                                onClone = onClonePlaylist?.let { fn -> { fn(playlist.id) } },
                                onExportM3u = onExportPlaylistM3u?.let { fn -> { fn(playlist) } },
                                onDelete = {
                                    if (paneSelection == PlaylistSelection.Custom(playlist.id)) {
                                        paneSelection = PlaylistSelection.Smart(SmartPlaylistType.LIKED)
                                    }
                                    onDeletePlaylist(playlist.id)
                                }
                            )
                        }
                    }

                    if (moodMixes.isNotEmpty() || timelineSections.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            HistoryMoodMixesSection(
                                mixes = moodMixes,
                                onPlayMix = { tracks -> if (tracks.isNotEmpty()) onPlayTracks(tracks, 0) },
                                onOpenTimeline = { showTimelineSheet = true }
                            )
                        }
                    }

                    if (onCreateSmartMixTemplate != null) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            StarterSmartMixTemplatesSection(
                                allTracks = libraryState.allTracks,
                                onCreateSmartMixTemplate = onCreateSmartMixTemplate
                            )
                        }
                    }

                    if (libraryState.allTracks.isNotEmpty() && ext.playlistShowStats) {
                        item {
                            LibraryStatsSummarySection(allTracks = libraryState.allTracks)
                        }
                    }
                }
            }
        }

        if (!useTwoPane) {
            listPane(Modifier.fillMaxSize())
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                listPane(Modifier.weight(0.42f).fillMaxHeight())
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), thickness = 1.dp)
                PlaylistDetailPane(
                    paneSelection = paneSelection,
                    libraryState = libraryState,
                    reduceMotion = reduceMotion,
                    currentTrackId = currentTrackId,
                    isPlaying = isPlaying,
                    onOpenBatchTrackPicker = onOpenBatchTrackPicker,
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
                    onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist,
                    onReorderPlaylistTracks = onReorderPlaylistTracks,
                    onExportPlaylistM3u = onExportPlaylistM3u,
                    onDeduplicatePlaylist = onDeduplicatePlaylist,
                    onSmartSortPlaylist = onSmartSortPlaylist,
                    bottomOverlayPadding = bottomOverlayPadding,
                    modifier = Modifier.weight(0.58f)
                )
            }
        }
    }

    if (showCreateDialog) {
        PlaylistNameDialog(
            title = stringResource(R.string.action_create_playlist),
            isDuplicateName = { name -> isDuplicatePlaylistName(name, null) },
            onDismiss = { showCreateDialog = false },
            onConfirm = onCreatePlaylist
        )
    }

    renameTarget?.let { target ->
        PlaylistNameDialog(
            title = stringResource(R.string.action_rename),
            initialName = target.name,
            isDuplicateName = { name -> isDuplicatePlaylistName(name, target.id) },
            onDismiss = { renameTarget = null },
            onConfirm = { newName -> onRenamePlaylist(target.id, newName) }
        )
    }

    if (showTimelineSheet) {
        RecentlyPlayedTimelineSheet(
            sections = timelineSections,
            onPlayTrack = { track ->
                showTimelineSheet = false
                onPlayTracks(listOf(track), 0)
            },
            onClearHistory = onClearHistoryTimeline,
            onDismiss = { showTimelineSheet = false }
        )
    }
}
