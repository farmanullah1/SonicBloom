package com.example.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.data.model.AlbumTrimConfig
import com.example.data.model.AudioTrack
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.DuplicateGroup
import com.example.data.model.EqualizerState
import com.example.data.model.GlobalSearchResults
import com.example.data.model.buildAudioSignalChain
import com.example.data.model.collectionThemeKeyForAlbum
import com.example.playback.PlaybackHeaderState
import com.example.ui.components.BatchSidecarExportSheet
import com.example.ui.components.DuplicateTracksSheet
import com.example.ui.components.GlobalSearchSheet
import com.example.ui.components.HomeCustomizeDialog
import com.example.ui.components.LibraryHealthSheet
import com.example.ui.components.ListeningInsightsSheet
import com.example.ui.components.LyricsSyncStudioSheet
import com.example.ui.components.MissingCoverArtSheet
import com.example.ui.components.SavedAbLoopsSheet
import com.example.ui.components.SignalChainInspectorSheet
import com.example.ui.components.SmartPlaylistBuilderSheet
import com.example.ui.components.TrackBookmarksSheet
import com.example.ui.navigation.AlbumDetailRoute
import com.example.ui.navigation.ArtistDetailRoute
import com.example.ui.navigation.GenreDetailRoute
import com.example.ui.navigation.PlaylistDetailRoute
import com.example.ui.util.BatchTitleCleaner
import com.example.ui.util.FilenameTagParser
import com.example.ui.util.LibraryHealthScanner
import com.example.ui.util.ListeningAnalytics
import com.example.ui.util.LyricsSyncCodec
import com.example.ui.util.MissingCoverArtFinder
import com.example.ui.util.PendingMediaStoreWriteAction
import com.example.ui.util.SyncStudioLine
import com.example.ui.util.TagCasingMerger
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.SonicBloomViewModel

/**
 * Secondary tool & library curation modals extracted from [SonicBloomModalHost] to keep both
 * files focused and well under 550 lines.
 */
@Composable
internal fun SonicBloomToolModals(
    viewModel: SonicBloomViewModel,
    navController: NavHostController,
    libraryState: LibraryUiState,
    playbackHeaderState: PlaybackHeaderState,
    equalizerState: EqualizerState,
    globalSearchQuery: String,
    globalSearchResults: GlobalSearchResults,
    duplicateGroups: List<DuplicateGroup>,
    showInsightsSheet: Boolean,
    onDismissInsightsSheet: () -> Unit,
    showGlobalSearch: Boolean,
    onDismissGlobalSearch: () -> Unit,
    showBookmarksSheet: Boolean,
    onDismissBookmarksSheet: () -> Unit,
    showMissingCovers: Boolean,
    onDismissMissingCovers: () -> Unit,
    showSavedAbLoops: Boolean,
    onDismissSavedAbLoops: () -> Unit,
    showSignalChainSheet: Boolean,
    signalChainTrack: AudioTrack?,
    onDismissSignalChainSheet: () -> Unit,
    onOpenEqualizerFromChain: () -> Unit,
    showLibraryHealthSheet: Boolean,
    onDismissLibraryHealth: () -> Unit,
    showDuplicateFinder: Boolean,
    onDismissDuplicateFinder: () -> Unit,
    onDeleteDuplicateTracks: (List<AudioTrack>) -> Unit,
    showCustomizeHome: Boolean,
    onDismissCustomizeHome: () -> Unit,
    showSmartPlaylistBuilder: Boolean,
    editingSmartPlaylist: CustomSmartPlaylist?,
    onDismissSmartPlaylistBuilder: () -> Unit,
    showLyricsStudio: Boolean,
    onDismissLyricsStudio: () -> Unit,
    onLaunchCueImport: () -> Unit,
    onLaunchLrcExport: (String, String) -> Unit,
    onLaunchMediaStoreWrite: (android.content.IntentSender, PendingMediaStoreWriteAction) -> Unit,
    onLaunchSidecarLrcFolderPicker: (AudioTrack, String) -> Unit
) {
    if (showInsightsSheet) {
        val trackAnnotations by viewModel.trackAnnotations.collectAsStateWithLifecycle()
        val breakdown = remember(libraryState.allTracks, trackAnnotations) {
            ListeningAnalytics.computeLibraryBreakdown(libraryState.allTracks, trackAnnotations)
        }
        ListeningInsightsSheet(
            insights = libraryState.insights,
            onDismiss = onDismissInsightsSheet,
            onPlayTrack = { track ->
                val idx = libraryState.allTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                val list = if (libraryState.allTracks.isNotEmpty()) libraryState.allTracks else listOf(track)
                viewModel.playTracks(list, idx)
            },
            breakdown = breakdown,
            onShareRecapCard = viewModel::shareListeningRecapCard
        )
    }

    if (showGlobalSearch) {
        GlobalSearchSheet(
            query = globalSearchQuery,
            results = globalSearchResults,
            recentQueries = libraryState.recentSearchQueries,
            onQueryChange = viewModel::updateGlobalSearchQuery,
            onCommitQuery = viewModel::commitRecentSearch,
            onClearRecentQueries = viewModel::clearRecentSearches,
            onDismiss = onDismissGlobalSearch,
            onPlayTrack = { track ->
                val idx = libraryState.allTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                val list = if (libraryState.allTracks.isNotEmpty()) libraryState.allTracks else listOf(track)
                viewModel.playTracks(list, idx)
            },
            onOpenAlbum = { albumKey -> navController.navigate(AlbumDetailRoute(albumKey)) },
            onOpenArtist = { artistName -> navController.navigate(ArtistDetailRoute(artistName)) },
            onOpenGenre = { genreName -> navController.navigate(GenreDetailRoute(genreName)) },
            onOpenPlaylist = { playlistId -> navController.navigate(PlaylistDetailRoute(playlistId = playlistId)) }
        )
    }

    val activeBookmarkTrack = playbackHeaderState.currentTrack
    if (showBookmarksSheet && activeBookmarkTrack != null) {
        val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
        val currentTrackBookmarks by viewModel.currentTrackBookmarks.collectAsStateWithLifecycle()
        TrackBookmarksSheet(
            trackTitle = activeBookmarkTrack.title,
            currentPositionMs = playbackState.positionMs,
            bookmarks = currentTrackBookmarks,
            onAddBookmark = viewModel::addBookmarkForCurrentTrack,
            onSeekToBookmark = viewModel::seekTo,
            onDeleteBookmark = viewModel::deleteBookmark,
            onDismiss = onDismissBookmarksSheet,
            onImportCueFile = onLaunchCueImport,
            onExportCueFile = viewModel::exportCueSheetForCurrentTrack,
            bookmarkNotes = libraryState.bookmarkNotes,
            onSaveBookmarkNote = viewModel::saveBookmarkNote
        )
    }

    if (showMissingCovers) {
        val missingGroups = remember(libraryState.allTracks) {
            MissingCoverArtFinder.scan(libraryState.allTracks)
        }
        MissingCoverArtSheet(
            groups = missingGroups,
            onApplyMatchedGroup = { group -> viewModel.applyMatchedCoverGroups(listOf(group)) },
            onApplyAllMatched = { matched -> viewModel.applyMatchedCoverGroups(matched) },
            onDismiss = onDismissMissingCovers
        )
    }

    val activeLoopTrack = playbackHeaderState.currentTrack
    if (showSavedAbLoops && activeLoopTrack != null) {
        val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
        val savedLoops = libraryState.savedAbLoops[activeLoopTrack.id].orEmpty()
        SavedAbLoopsSheet(
            trackTitle = activeLoopTrack.title,
            activeLoopStartMs = playbackState.loopStartMs,
            activeLoopEndMs = playbackState.loopEndMs,
            savedLoops = savedLoops,
            onSaveActiveLoop = viewModel::saveActiveAbLoop,
            onApplyLoop = { loop ->
                viewModel.applySavedAbLoop(loop)
                onDismissSavedAbLoops()
            },
            onDeleteLoop = { loopId -> viewModel.deleteSavedAbLoop(activeLoopTrack.id, loopId) },
            onDismiss = onDismissSavedAbLoops,
            onNudgeStart = viewModel::nudgeAbLoopStart,
            onNudgeEnd = viewModel::nudgeAbLoopEnd
        )
    }

    if (showSignalChainSheet) {
        val inspectedTrack = signalChainTrack ?: playbackHeaderState.currentTrack
        val liveAudioMeter by viewModel.liveAudioMeter.collectAsStateWithLifecycle()
        val albumKey = inspectedTrack?.let { collectionThemeKeyForAlbum(it.album, it.artist) }
        val albumTrim = albumKey?.let { libraryState.albumTrims[it] } ?: AlbumTrimConfig()
        val stages = remember(
            inspectedTrack?.id, equalizerState, playbackHeaderState.preampGainDb,
            playbackHeaderState.stereoBalance, playbackHeaderState.monoDownmixEnabled,
            libraryState.volumeNormalizationEnabled, libraryState.crossfeedEnabled,
            libraryState.crossfeedStrength, libraryState.nightCompressorEnabled,
            libraryState.tubeWarmthStrength, libraryState.roomAmbienceStrength, albumTrim
        ) {
            buildAudioSignalChain(
                track = inspectedTrack,
                equalizerState = equalizerState,
                preampGainDb = playbackHeaderState.preampGainDb,
                stereoBalance = playbackHeaderState.stereoBalance,
                monoDownmixEnabled = playbackHeaderState.monoDownmixEnabled,
                volumeNormalizationEnabled = libraryState.volumeNormalizationEnabled,
                crossfeedEnabled = libraryState.crossfeedEnabled,
                crossfeedStrength = libraryState.crossfeedStrength,
                nightCompressorEnabled = libraryState.nightCompressorEnabled,
                albumTrim = albumTrim,
                tubeWarmthStrength = libraryState.tubeWarmthStrength,
                roomAmbienceStrength = libraryState.roomAmbienceStrength
            )
        }
        SignalChainInspectorSheet(
            track = inspectedTrack,
            activeRoute = equalizerState.activeOutputRoute,
            stages = stages,
            liveMeter = liveAudioMeter,
            albumTrim = albumTrim,
            onUpdateAlbumTrim = { cfg -> if (albumKey != null) viewModel.setAlbumTrim(albumKey, cfg) },
            onOpenEqualizer = onOpenEqualizerFromChain,
            onDismiss = onDismissSignalChainSheet
        )
    }

    if (showLibraryHealthSheet) {
        val report = remember(libraryState.allTracks) { LibraryHealthScanner.scan(libraryState.allTracks) }
        val tagSuggestions = remember(libraryState.allTracks) { FilenameTagParser.scan(libraryState.allTracks) }
        val casingGroups = remember(libraryState.allTracks) { TagCasingMerger.scanAll(libraryState.allTracks) }
        val titleSuggestions = remember(libraryState.allTracks) { BatchTitleCleaner.scan(libraryState.allTracks) }
        LibraryHealthSheet(
            report = report,
            tagSuggestions = tagSuggestions,
            casingGroups = casingGroups,
            onApplyFilenameSuggestions = viewModel::applyFilenameTagSuggestions,
            onApplyCasingGroup = { group -> viewModel.applyCasingGroups(listOf(group)) },
            onApplyAllCasingGroups = viewModel::applyCasingGroups,
            onDismiss = onDismissLibraryHealth,
            titleSuggestions = titleSuggestions,
            onApplyTitleCleanups = viewModel::applyTitleCleanups
        )
    }

    if (showDuplicateFinder) {
        DuplicateTracksSheet(
            groups = duplicateGroups,
            onPlayTrack = { track -> viewModel.playTracks(listOf(track), 0) },
            onExcludeFolder = { folder -> viewModel.toggleExcludedFolder(folder) },
            onDismiss = onDismissDuplicateFinder,
            onExcludeFolders = viewModel::excludeFoldersBatch,
            onDeleteDuplicateTracks = onDeleteDuplicateTracks
        )
    }

    if (showCustomizeHome) {
        HomeCustomizeDialog(
            layoutConfig = libraryState.homeLayoutConfig,
            onSaveLayout = viewModel::updateHomeLayout,
            onResetDefault = viewModel::resetHomeLayout,
            onDismiss = onDismissCustomizeHome
        )
    }

    if (showSmartPlaylistBuilder) {
        SmartPlaylistBuilderSheet(
            allTracks = libraryState.allTracks,
            initialPlaylist = editingSmartPlaylist,
            onSave = viewModel::saveCustomSmartPlaylist,
            onDelete = viewModel::deleteCustomSmartPlaylist,
            onDismiss = onDismissSmartPlaylistBuilder
        )
    }

    val activeLyricsTrack = playbackHeaderState.currentTrack
    if (showLyricsStudio && activeLyricsTrack != null) {
        val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
        val currentTrackLyrics by viewModel.currentTrackLyrics.collectAsStateWithLifecycle()
        val initialRaw = remember(activeLyricsTrack.id, currentTrackLyrics) {
            currentTrackLyrics?.lines?.let { lines ->
                LyricsSyncCodec.encodeLrc(lines.map { SyncStudioLine(it.text, it.timestampMs) })
            }.orEmpty()
        }
        LyricsSyncStudioSheet(
            trackTitle = activeLyricsTrack.title,
            initialRawLyrics = initialRaw,
            currentPositionMs = playbackState.positionMs,
            isPlaying = playbackState.isPlaying,
            onTogglePlayPause = viewModel::togglePlayPause,
            onSeekTo = viewModel::seekTo,
            onSaveLyrics = { rawLrc, isSynced -> viewModel.saveEditedLyrics(activeLyricsTrack.id, rawLrc, isSynced) },
            onExportLrc = { rawLrc -> onLaunchLrcExport(activeLyricsTrack.title, rawLrc) },
            onEmbedInFile = { rawLrc, isSynced ->
                viewModel.embedLyricsInAudioFile(activeLyricsTrack, rawLrc, isSynced) { pi, action ->
                    onLaunchMediaStoreWrite(pi.intentSender, action)
                }
            },
            onSaveSidecarLrc = { rawLrc, isSynced ->
                viewModel.saveSidecarLrcForTrack(activeLyricsTrack, rawLrc, isSynced) {
                    onLaunchSidecarLrcFolderPicker(activeLyricsTrack, rawLrc)
                }
            },
            onDismiss = onDismissLyricsStudio
        )
    }

    val sidecarBatchState by viewModel.sidecarBatchState.collectAsStateWithLifecycle()
    if (sidecarBatchState.isPreviewing ||
        sidecarBatchState.isExporting ||
        sidecarBatchState.previewItems.isNotEmpty() ||
        sidecarBatchState.lastSummary != null
    ) {
        BatchSidecarExportSheet(
            state = sidecarBatchState,
            onStartExport = viewModel::startBatchSidecarExport,
            onCancelExport = viewModel::cancelBatchSidecarExport,
            onDismiss = viewModel::dismissBatchSidecarReport
        )
    }
}
