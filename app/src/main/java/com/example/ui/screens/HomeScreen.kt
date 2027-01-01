package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.DynamicTrackColors
import com.example.data.model.HomeSectionKey
import com.example.data.model.SleepTimerState
import com.example.data.model.SmartPlaylistType
import com.example.data.model.TrackAnnotation
import com.example.data.model.computeOnThisDayMemories
import com.example.data.model.defaultGreetingForHour
import com.example.data.model.defaultHomeLayout
import com.example.ui.components.ListeningInsightsCard
import com.example.ui.components.OnThisDayCard
import com.example.ui.components.SonicBloomTopBar
import com.example.ui.components.StudioErrorBanner
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.LocalCustomizations
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LocalStudioExt
import com.example.data.model.HomeHeaderStyle
import com.example.ui.util.formatDurationMs
import com.example.ui.viewmodel.LibraryUiState
import java.util.Calendar

@Composable
fun HomeScreen(
    libraryState: LibraryUiState,
    currentTrackId: String?,
    isPlaying: Boolean,
    sleepTimer: SleepTimerState,
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    trackAnnotations: Map<String, TrackAnnotation> = emptyMap(),
    onOpenAppSettings: () -> Unit,
    onImportAudioFiles: () -> Unit,
    onRescanLibrary: () -> Unit,
    onDismissError: () -> Unit,
    onShuffleAll: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit,
    onToggleFavorite: (AudioTrack) -> Unit,
    onTrackMoreClick: (AudioTrack) -> Unit,
    onOpenFolder: (String) -> Unit,
    onNavigateToTracks: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSmartPlaylist: (SmartPlaylistType) -> Unit = {},
    onSwipeQueueNext: ((AudioTrack) -> Unit)? = null,
    onOpenInsights: () -> Unit = {},
    onOpenDriveMode: () -> Unit = {},
    onOpenGlobalSearch: (() -> Unit)? = null,
    currentTrack: AudioTrack? = null,
    currentPositionMs: Long = 0L,
    dynamicColors: DynamicTrackColors = DynamicTrackColors(),
    onResumeQuickTrack: ((AudioTrack) -> Unit)? = null,
    onOpenCustomizeHome: (() -> Unit)? = null,
    onImportAudioFolder: () -> Unit = {},
    onResetMinDuration: () -> Unit = {},
    onClearExcludedFolders: () -> Unit = {},
    bottomOverlayPadding: Dp = 0.dp,
    quickResumePosition: (@Composable () -> Long)? = null,
    onInspectSignalChain: ((AudioTrack) -> Unit)? = null
) {
    val reduceMotion = LocalReduceMotion.current
    val ext = LocalStudioExt.current
    val orderedVisibleSections = remember(libraryState.homeLayoutConfig) {
        val base = if (libraryState.homeLayoutConfig.isEmpty()) {
            defaultHomeLayout()
        } else {
            libraryState.homeLayoutConfig
        }
        val merged = base.mapNotNull { cfg ->
            HomeSectionKey.entries.find { it.name == cfg.key }?.let { it to cfg.visible }
        }.toMutableList()
        HomeSectionKey.entries.forEach { key ->
            if (merged.none { it.first == key }) {
                merged.add(key to true)
            }
        }
        merged.filter { it.second }.map { it.first }
    }

    val quickResumeCandidate = remember(
        currentTrack,
        libraryState.allTracks,
        libraryState.recentlyPlayed,
        trackAnnotations
    ) {
        currentTrack
            ?: libraryState.allTracks
                .filter { (trackAnnotations[it.id]?.resumePositionMs ?: it.resumePositionMs) > 0L }
                .maxByOrNull { it.lastPlayedAt }
            ?: libraryState.recentlyPlayed.firstOrNull()
    }

    val currentEpochDay = remember { System.currentTimeMillis() / 86_400_000L }
    var dismissedThrowbackDay by rememberSaveable { mutableLongStateOf(-1L) }
    val throwbackMemory = remember(libraryState.allTracks, libraryState.historyTimestamps) {
        computeOnThisDayMemories(libraryState.allTracks, libraryState.historyTimestamps)
    }

    Column(modifier = modifier.fillMaxSize()) {
        SonicBloomTopBar(
            title = stringResource(R.string.app_name),
            subtitle = if (libraryState.allTracks.isNotEmpty()) {
                "${pluralStringResource(R.plurals.home_track_count_short, libraryState.allTracks.size, libraryState.allTracks.size)} • ${pluralStringResource(R.plurals.home_album_count_short, libraryState.albums.size, libraryState.albums.size)}"
            } else {
                stringResource(R.string.app_tagline)
            },
            themeMode = libraryState.themeMode,
            onCycleTheme = onCycleTheme,
            onOpenSettings = onOpenSettings,
            onOpenGlobalSearch = onOpenGlobalSearch
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            val isWideLayout = maxWidth >= 680.dp
            val useMultiColGrid = maxWidth >= 600.dp || ext.homeGridColumns >= 2
            val sectionGap = when (libraryState.homeCardDensity) {
                com.example.data.model.HomeCardDensity.COMFORTABLE -> 26.dp
                com.example.data.model.HomeCardDensity.BALANCED -> 20.dp
                com.example.data.model.HomeCardDensity.COMPACT -> 12.dp
            }
            val topFeedPad = when (libraryState.homeCardDensity) {
                com.example.data.model.HomeCardDensity.COMFORTABLE -> 18.dp
                com.example.data.model.HomeCardDensity.BALANCED -> 14.dp
                com.example.data.model.HomeCardDensity.COMPACT -> 8.dp
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isWideLayout) Modifier.widthIn(max = 920.dp) else Modifier)
                    .testTag("home_feed_list"),
                contentPadding = PaddingValues(top = topFeedPad, bottom = 28.dp + bottomOverlayPadding),
                verticalArrangement = Arrangement.spacedBy(sectionGap)
            ) {
                if (libraryState.libraryError != null) {
                    item {
                        StudioErrorBanner(
                            message = libraryState.libraryError,
                            actionLabel = stringResource(R.string.action_retry),
                            onAction = onRescanLibrary,
                            onDismiss = onDismissError
                        )
                    }
                }

                if (ext.homeHeaderStyle == HomeHeaderStyle.BANNER || ext.homeHeaderStyle == HomeHeaderStyle.GREETING) {
                    item {
                        HeroStudioBanner(
                            trackCount = libraryState.allTracks.size,
                            albumCount = libraryState.albums.size,
                            onShuffleAll = onShuffleAll,
                            totalDurationMs = libraryState.totalDurationMs,
                            losslessCount = libraryState.losslessVaultTracks.size,
                            isPlaying = isPlaying
                        )
                    }
                }

                if (onOpenCustomizeHome != null && ext.homeHeaderStyle != HomeHeaderStyle.HIDDEN) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = if (ext.homeHeaderStyle == HomeHeaderStyle.BANNER) {
                                Arrangement.End
                            } else {
                                Arrangement.SpaceBetween
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (ext.homeHeaderStyle != HomeHeaderStyle.BANNER) {
                                val livePrefs = LocalCustomizations.current
                                val greetingText = remember(livePrefs.customGreetingName) {
                                    livePrefs.customGreetingName.ifBlank {
                                        defaultGreetingForHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = greetingText,
                                        style = if (ext.homeHeaderStyle == HomeHeaderStyle.COMPACT) {
                                            MaterialTheme.typography.titleSmall
                                        } else {
                                            MaterialTheme.typography.titleMedium
                                        },
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("home_custom_greeting")
                                    )
                                    if (ext.homeHeaderStyle != HomeHeaderStyle.COMPACT) {
                                        Text(
                                            text = "Studio Feed",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            TextButton(
                                onClick = onOpenCustomizeHome,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("home_customize_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.home_customize_button))
                            }
                        }
                    }
                }

                if (!libraryState.hasAudioPermission || libraryState.allTracks.isEmpty()) {
                    item {
                        LibraryAccessCard(
                            hasPermission = libraryState.hasAudioPermission,
                            minTrackDurationSec = libraryState.minTrackDurationSec,
                            excludedFolderCount = libraryState.excludedFolders.size,
                            onGrantAccess = onRequestAudioPermission,
                            onOpenAppSettings = onOpenAppSettings,
                            onImportFiles = onImportAudioFiles,
                            onImportFolder = onImportAudioFolder,
                            onResetMinDuration = onResetMinDuration,
                            onClearExcludedFolders = onClearExcludedFolders
                        )
                    }
                }

                if (throwbackMemory != null && dismissedThrowbackDay != currentEpochDay) {
                    item(key = "section_on_this_day") {
                        OnThisDayCard(
                            memory = throwbackMemory,
                            onPlayMix = { onPlayTracks(throwbackMemory.tracks, 0) },
                            onDismiss = { dismissedThrowbackDay = currentEpochDay }
                        )
                    }
                }

                orderedVisibleSections.forEach { sectionKey ->
                    when (sectionKey) {
                        HomeSectionKey.QUICK_ACTIONS -> {
                            item(key = "section_quick_actions") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    QuickStudioChip(
                                        icon = Icons.Filled.Shuffle,
                                        label = stringResource(R.string.action_shuffle_all),
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        testTag = "home_chip_shuffle",
                                        onClick = onShuffleAll
                                    )
                                    QuickStudioChip(
                                        icon = Icons.Filled.AudioFile,
                                        label = stringResource(R.string.action_import_audio_files),
                                        accentColor = MaterialTheme.colorScheme.secondary,
                                        testTag = "home_chip_import",
                                        onClick = onImportAudioFiles
                                    )
                                    QuickStudioChip(
                                        icon = Icons.Filled.CreateNewFolder,
                                        label = stringResource(R.string.action_import_folder),
                                        accentColor = MaterialTheme.colorScheme.secondary,
                                        testTag = "home_chip_import_folder",
                                        onClick = onImportAudioFolder
                                    )
                                    QuickStudioChip(
                                        icon = Icons.Filled.Equalizer,
                                        label = stringResource(R.string.action_equalizer),
                                        accentColor = MaterialTheme.colorScheme.tertiary,
                                        testTag = "home_chip_eq",
                                        onClick = onOpenEqualizer
                                    )
                                    QuickStudioChip(
                                        icon = Icons.Filled.Timer,
                                        label = if (sleepTimer.isActive) {
                                            if (sleepTimer.stopAfterCurrentTrack) "End of Track"
                                            else formatDurationMs(sleepTimer.remainingMs)
                                        } else {
                                            stringResource(R.string.action_sleep_timer)
                                        },
                                        accentColor = if (sleepTimer.isActive) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        testTag = "home_chip_sleep",
                                        onClick = onOpenSleepTimer
                                    )
                                    QuickStudioChip(
                                        icon = Icons.Filled.DirectionsCar,
                                        label = stringResource(R.string.drive_mode_label),
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        testTag = "home_chip_drive_mode",
                                        onClick = onOpenDriveMode
                                    )
                                }
                            }
                        }

                        HomeSectionKey.QUICK_RESUME -> {
                            if (quickResumeCandidate != null) {
                                item(key = "section_quick_resume") {
                                    QuickResumeHost(
                                        quickResumeCandidate = quickResumeCandidate,
                                        currentTrackId = currentTrackId,
                                        isPlaying = isPlaying,
                                        fallbackPositionMs = currentPositionMs,
                                        savedResumePositionMs = trackAnnotations[quickResumeCandidate.id]?.resumePositionMs
                                            ?: quickResumeCandidate.resumePositionMs,
                                        dynamicColors = dynamicColors,
                                        quickResumePosition = quickResumePosition,
                                        onResumeQuickTrack = onResumeQuickTrack,
                                        onPlayTracks = onPlayTracks,
                                        ambientGlowIntensity = libraryState.ambientGlowIntensity
                                    )
                                }
                            }
                        }

                        HomeSectionKey.SMART_MIXES -> {
                            if (libraryState.allTracks.isNotEmpty()) {
                                item(key = "section_smart_mixes") {
                                    SmartMixesSection(
                                        libraryState = libraryState,
                                        useMultiColGrid = useMultiColGrid,
                                        gridColumns = ext.homeGridColumns.coerceIn(1, 3),
                                        onOpenSmartPlaylist = onOpenSmartPlaylist
                                    )
                                }
                            }
                        }

                        HomeSectionKey.INSIGHTS -> {
                            if (libraryState.allTracks.isNotEmpty()) {
                                item(key = "section_insights") {
                                    ListeningInsightsCard(
                                        insights = libraryState.insights,
                                        onOpenDetails = onOpenInsights,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }

                        HomeSectionKey.RECENTLY_PLAYED -> {
                            if (libraryState.recentlyPlayed.isNotEmpty()) {
                                item(key = "section_recently_played") {
                                    SectionHeader(
                                        title = stringResource(R.string.home_recently_played),
                                        actionLabel = "See All",
                                        onAction = onNavigateToTracks
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        itemsIndexed(
                                            libraryState.recentlyPlayed,
                                            key = { _, item -> "recent_${item.id}" }
                                        ) { index, track ->
                                            RecentTrackCard(
                                                track = track,
                                                isCurrent = track.id == currentTrackId,
                                                onClick = { onPlayTracks(libraryState.recentlyPlayed, index) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HomeSectionKey.FAVORITES_MIX -> {
                            if (libraryState.favoriteTracks.isNotEmpty()) {
                                item(key = "section_favorites_header") {
                                    SectionHeader(
                                        title = stringResource(R.string.home_favorites_mix),
                                        actionLabel = "${libraryState.favoriteTracks.size} tracks",
                                        onAction = { onPlayTracks(libraryState.favoriteTracks, 0) }
                                    )
                                }
                                itemsIndexed(
                                    libraryState.favoriteTracks.take(5),
                                    key = { _, item -> "fav_${item.id}" }
                                ) { index, track ->
                                    TrackRowItem(
                                        track = track,
                                        isCurrentTrack = track.id == currentTrackId,
                                        isPlaying = isPlaying && track.id == currentTrackId,
                                        onClick = { onPlayTracks(libraryState.favoriteTracks, index) },
                                        onToggleFavorite = { onToggleFavorite(track) },
                                        onMoreClick = { onTrackMoreClick(track) },
                                        modifier = if (!reduceMotion) Modifier.animateItem() else Modifier,
                                        onSwipeQueueNext = onSwipeQueueNext?.let { fn -> { fn(track) } },
                                        onSwipeSecondaryAction = { onToggleFavorite(track) },
                                        onInspectSignalChain = onInspectSignalChain
                                    )
                                }
                            }
                        }

                        HomeSectionKey.FOLDERS -> {
                            if (libraryState.folders.isNotEmpty()) {
                                item(key = "section_folders") {
                                    FoldersOverviewSection(
                                        folders = libraryState.folders,
                                        onOpenFolder = onOpenFolder
                                    )
                                }
                            }
                        }
                    }
                }

                if (libraryState.allTracks.isNotEmpty() && libraryState.recentlyPlayed.isEmpty() && libraryState.favoriteTracks.isEmpty()) {
                    item {
                        SectionHeader(
                            title = "Ready to Play",
                            actionLabel = "All Tracks",
                            onAction = onNavigateToTracks
                        )
                    }
                    itemsIndexed(
                        libraryState.allTracks.take(8),
                        key = { _, item -> "starter_${item.id}" }
                    ) { index, track ->
                        TrackRowItem(
                            track = track,
                            isCurrentTrack = track.id == currentTrackId,
                            isPlaying = isPlaying && track.id == currentTrackId,
                            onClick = { onPlayTracks(libraryState.allTracks, index) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onMoreClick = { onTrackMoreClick(track) },
                            modifier = if (!reduceMotion) Modifier.animateItem() else Modifier,
                            onSwipeQueueNext = onSwipeQueueNext?.let { fn -> { fn(track) } },
                            onSwipeSecondaryAction = { onToggleFavorite(track) },
                            onInspectSignalChain = onInspectSignalChain
                        )
                    }
                }
            }
        }
    }
}
