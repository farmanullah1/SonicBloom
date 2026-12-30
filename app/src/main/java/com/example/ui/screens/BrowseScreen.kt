package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.BrowseTab
import com.example.ui.components.SonicBloomTopBar
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.util.FolderTreeBuilder
import com.example.ui.viewmodel.LibraryUiState

@Composable
fun BrowseScreen(
    libraryState: LibraryUiState,
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onBrowseSearchChange: (String) -> Unit,
    onSelectTab: (BrowseTab) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenGenre: (String) -> Unit = {},
    currentTrackId: String? = null,
    isPlaying: Boolean = false,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit = { _, _ -> },
    onToggleFavorite: (AudioTrack) -> Unit = {},
    onTrackMoreClick: (AudioTrack, Long?) -> Unit = { _, _ -> },
    onSwipeQueueNext: ((AudioTrack) -> Unit)? = null,
    selectedTrackIds: Set<String> = emptySet(),
    onToggleSelectTrack: (String) -> Unit = {},
    onSelectAllTracks: (List<AudioTrack>) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onBatchPlayNext: (List<AudioTrack>) -> Unit = {},
    onBatchAddToQueue: (List<AudioTrack>) -> Unit = {},
    onBatchOpenPlaylistPicker: () -> Unit = {},
    onOpenGlobalSearch: (() -> Unit)? = null,
    onBatchEditTags: ((List<AudioTrack>) -> Unit)? = null,
    onOpenFolderPath: ((folderName: String, relativePath: String) -> Unit)? = null,
    onResetMinDuration: () -> Unit = {},
    onClearExcludedFolders: () -> Unit = {},
    bottomOverlayPadding: Dp = 0.dp,
    selectedAlbumMoodTag: String? = null,
    onSelectAlbumMoodTag: (String?) -> Unit = {}
) {
    val reduceMotion = LocalReduceMotion.current
    val activeSubtitle = "${libraryState.albums.size} albums • ${libraryState.artists.size} artists • ${libraryState.genres.size} genres"
    var paneSelection by remember { mutableStateOf<BrowseSelection?>(null) }
    var currentFolderPath by remember { mutableStateOf("") }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useTwoPane = maxWidth >= 840.dp
        val showCountsInTabs = maxWidth >= 540.dp
        val showTabCheckIcon = maxWidth >= 420.dp

        BackHandler(enabled = libraryState.browseTab == BrowseTab.FOLDERS && currentFolderPath.isNotEmpty()) {
            val parentPath = currentFolderPath.substringBeforeLast('/', "")
            currentFolderPath = parentPath
            if (useTwoPane) {
                val parentLabel = parentPath.substringAfterLast('/').ifBlank { "Library" }
                paneSelection = BrowseSelection.FolderPath(parentPath, parentLabel)
            }
        }

        val effectiveSelection: BrowseSelection? = if (useTwoPane) {
            paneSelection ?: when (libraryState.browseTab) {
                BrowseTab.ALBUMS -> libraryState.albums.firstOrNull()?.let { BrowseSelection.Album(it.key) }
                BrowseTab.ARTISTS -> libraryState.artists.firstOrNull()?.let { BrowseSelection.Artist(it.name) }
                BrowseTab.FOLDERS -> {
                    if (libraryState.folderTreeRoot.totalTrackCount > 0) {
                        val node = FolderTreeBuilder.findNode(libraryState.folderTreeRoot, currentFolderPath)
                        BrowseSelection.FolderPath(node.fullPath, node.name)
                    } else {
                        libraryState.folders.firstOrNull()?.let { BrowseSelection.Folder(it.name) }
                    }
                }
                BrowseTab.GENRES -> libraryState.genres.firstOrNull()?.let { BrowseSelection.Genre(it.name) }
            }
        } else null

        val listPaneContent: @Composable (Modifier) -> Unit = { paneModifier ->
            Column(modifier = paneModifier) {
                SonicBloomTopBar(
                    title = stringResource(R.string.nav_browse),
                    subtitle = activeSubtitle,
                    themeMode = libraryState.themeMode,
                    onCycleTheme = onCycleTheme,
                    onOpenSettings = onOpenSettings,
                    onOpenGlobalSearch = onOpenGlobalSearch
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = libraryState.browseSearchQuery,
                    onValueChange = onBrowseSearchChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_browse_hint),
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
                        if (libraryState.browseSearchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onBrowseSearchChange("") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Clear filter",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("browse_search_field")
                )

                Spacer(modifier = Modifier.height(12.dp))

                val tabs = listOf(
                    BrowseTab.ALBUMS to if (showCountsInTabs) {
                        "${stringResource(R.string.browse_tab_albums)} (${libraryState.albums.size})"
                    } else stringResource(R.string.browse_tab_albums),
                    BrowseTab.ARTISTS to if (showCountsInTabs) {
                        "${stringResource(R.string.browse_tab_artists)} (${libraryState.artists.size})"
                    } else stringResource(R.string.browse_tab_artists),
                    BrowseTab.FOLDERS to if (showCountsInTabs) {
                        "${stringResource(R.string.browse_tab_folders)} (${libraryState.folders.size})"
                    } else stringResource(R.string.browse_tab_folders),
                    BrowseTab.GENRES to if (showCountsInTabs) {
                        "${stringResource(R.string.browse_tab_genres)} (${libraryState.genres.size})"
                    } else stringResource(R.string.browse_tab_genres)
                )

                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    tabs.forEachIndexed { index, (tab, label) ->
                        SegmentedButton(
                            selected = libraryState.browseTab == tab,
                            onClick = { onSelectTab(tab) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                            icon = {
                                if (showTabCheckIcon) {
                                    SegmentedButtonDefaults.Icon(active = libraryState.browseTab == tab)
                                }
                            },
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f),
                                inactiveContentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("browse_tab_${tab.name}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (libraryState.browseTab) {
                    BrowseTab.ALBUMS -> BrowseAlbumsTab(
                        libraryState = libraryState,
                        useTwoPane = useTwoPane,
                        effectiveSelection = effectiveSelection,
                        onSelectPane = { paneSelection = it },
                        onOpenAlbum = onOpenAlbum,
                        onResetMinDuration = onResetMinDuration,
                        onClearExcludedFolders = onClearExcludedFolders,
                        bottomOverlayPadding = bottomOverlayPadding,
                        emptyModifier = Modifier.weight(1f),
                        selectedAlbumMoodTag = selectedAlbumMoodTag,
                        onSelectAlbumMoodTag = onSelectAlbumMoodTag
                    )
                    BrowseTab.ARTISTS -> BrowseArtistsTab(
                        libraryState = libraryState,
                        useTwoPane = useTwoPane,
                        effectiveSelection = effectiveSelection,
                        onSelectPane = { paneSelection = it },
                        onOpenArtist = onOpenArtist,
                        onResetMinDuration = onResetMinDuration,
                        onClearExcludedFolders = onClearExcludedFolders,
                        bottomOverlayPadding = bottomOverlayPadding,
                        emptyModifier = Modifier.weight(1f)
                    )
                    BrowseTab.FOLDERS -> BrowseFoldersTab(
                        libraryState = libraryState,
                        currentFolderPath = currentFolderPath,
                        useTwoPane = useTwoPane,
                        effectiveSelection = effectiveSelection,
                        currentTrackId = currentTrackId,
                        isPlaying = isPlaying,
                        onFolderPathChange = { currentFolderPath = it },
                        onSelectPane = { paneSelection = it },
                        onOpenFolder = onOpenFolder,
                        onOpenFolderPath = onOpenFolderPath,
                        onPlayTracks = onPlayTracks,
                        onToggleFavorite = onToggleFavorite,
                        onTrackMoreClick = onTrackMoreClick,
                        onSwipeQueueNext = onSwipeQueueNext,
                        onResetMinDuration = onResetMinDuration,
                        onClearExcludedFolders = onClearExcludedFolders,
                        bottomOverlayPadding = bottomOverlayPadding,
                        emptyModifier = Modifier.weight(1f)
                    )
                    BrowseTab.GENRES -> BrowseGenresTab(
                        libraryState = libraryState,
                        useTwoPane = useTwoPane,
                        effectiveSelection = effectiveSelection,
                        onSelectPane = { paneSelection = it },
                        onOpenGenre = onOpenGenre,
                        onResetMinDuration = onResetMinDuration,
                        onClearExcludedFolders = onClearExcludedFolders,
                        bottomOverlayPadding = bottomOverlayPadding,
                        emptyModifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (!useTwoPane) {
            listPaneContent(Modifier.fillMaxSize())
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                listPaneContent(
                    Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                )
                VerticalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    thickness = 1.dp
                )
                Box(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .testTag("browse_detail_pane"),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = effectiveSelection,
                        transitionSpec = {
                            if (reduceMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (fadeIn(tween(190)) + slideInVertically(tween(190)) { it / 28 }) togetherWith
                                    fadeOut(tween(140))
                            }
                        },
                        label = "browse_two_pane_detail"
                    ) { activeSelection ->
                        BrowseTwoPaneDetail(
                            activeSelection = activeSelection,
                            libraryState = libraryState,
                            currentTrackId = currentTrackId,
                            isPlaying = isPlaying,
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
                            bottomOverlayPadding = bottomOverlayPadding
                        )
                    }
                }
            }
        }
    }
}
