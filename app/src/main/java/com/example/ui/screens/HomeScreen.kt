package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.HomeSectionKey
import com.example.data.model.SleepTimerState
import com.example.data.model.SmartPlaylistType
import com.example.data.model.defaultHomeLayout
import com.example.ui.components.ListeningInsightsCard
import com.example.ui.components.SonicBloomTopBar
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.StudioErrorBanner
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.AlabasterText
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SageTealSoft
import com.example.ui.theme.contrastOnAccent
import com.example.ui.util.formatDurationMs
import com.example.ui.viewmodel.LibraryUiState

@Composable
fun HomeScreen(
    libraryState: LibraryUiState,
    currentTrackId: String?,
    isPlaying: Boolean,
    sleepTimer: SleepTimerState,
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestAudioPermission: () -> Unit,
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
    onResumeQuickTrack: ((AudioTrack) -> Unit)? = null,
    onOpenCustomizeHome: (() -> Unit)? = null,
    onImportAudioFolder: () -> Unit = {},
    bottomOverlayPadding: Dp = 0.dp
) {
    val reduceMotion = LocalReduceMotion.current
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
        libraryState.recentlyPlayed
    ) {
        currentTrack
            ?: libraryState.allTracks.filter { it.resumePositionMs > 0L }.maxByOrNull { it.lastPlayedAt }
            ?: libraryState.recentlyPlayed.firstOrNull()
    }

    Column(modifier = modifier.fillMaxSize()) {
        SonicBloomTopBar(
            title = stringResource(R.string.app_name),
            subtitle = if (libraryState.allTracks.isNotEmpty()) {
                stringResource(
                    R.string.home_library_stats,
                    libraryState.allTracks.size,
                    libraryState.albums.size
                )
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
            val useMultiColGrid = maxWidth >= 600.dp
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isWideLayout) Modifier.widthIn(max = 920.dp) else Modifier)
                    .testTag("home_feed_list"),
                contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp + bottomOverlayPadding),
                verticalArrangement = Arrangement.spacedBy(20.dp)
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

            item {
                HeroStudioBanner(
                    trackCount = libraryState.allTracks.size,
                    albumCount = libraryState.albums.size,
                    onShuffleAll = onShuffleAll
                )
            }

            if (onOpenCustomizeHome != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Studio Feed",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                        onGrantAccess = onRequestAudioPermission,
                        onOpenAppSettings = onOpenAppSettings,
                        onImportFiles = onImportAudioFiles,
                        onImportFolder = onImportAudioFolder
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
                                val displayPos = if (quickResumeCandidate.id == currentTrackId && currentPositionMs > 0L) {
                                    currentPositionMs
                                } else {
                                    quickResumeCandidate.resumePositionMs
                                }
                                QuickResumeCard(
                                    track = quickResumeCandidate,
                                    savedPositionMs = displayPos,
                                    isPlaying = isPlaying && quickResumeCandidate.id == currentTrackId,
                                    onResume = {
                                        if (onResumeQuickTrack != null) {
                                            onResumeQuickTrack(quickResumeCandidate)
                                        } else {
                                            onPlayTracks(listOf(quickResumeCandidate), 0)
                                        }
                                    },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }

                    HomeSectionKey.SMART_MIXES -> {
                        if (libraryState.allTracks.isNotEmpty()) {
                            item(key = "section_smart_mixes") {
                                SectionHeader(title = "Smart Auto-Mixes")
                                Spacer(modifier = Modifier.height(10.dp))
                                if (useMultiColGrid) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            HomeMixCard(
                                                title = stringResource(R.string.playlist_lossless_vault),
                                                count = libraryState.losslessVaultTracks.size,
                                                icon = Icons.Filled.HighQuality,
                                                accentColor = MaterialTheme.colorScheme.secondary,
                                                testTag = "home_mix_lossless",
                                                onClick = { onOpenSmartPlaylist(SmartPlaylistType.LOSSLESS_VAULT) },
                                                modifier = Modifier.weight(1f)
                                            )
                                            HomeMixCard(
                                                title = stringResource(R.string.playlist_unplayed_gems),
                                                count = libraryState.unplayedGemsTracks.size,
                                                icon = Icons.Filled.AutoAwesome,
                                                accentColor = MaterialTheme.colorScheme.tertiary,
                                                testTag = "home_mix_unplayed",
                                                onClick = { onOpenSmartPlaylist(SmartPlaylistType.UNPLAYED_GEMS) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            HomeMixCard(
                                                title = stringResource(R.string.playlist_most_played),
                                                count = libraryState.mostPlayedTracks.size,
                                                icon = Icons.AutoMirrored.Filled.TrendingUp,
                                                accentColor = MaterialTheme.colorScheme.primary,
                                                testTag = "home_mix_most_played",
                                                onClick = { onOpenSmartPlaylist(SmartPlaylistType.MOST_PLAYED) },
                                                modifier = Modifier.weight(1f)
                                            )
                                            HomeMixCard(
                                                title = stringResource(R.string.playlist_recently_added),
                                                count = libraryState.recentlyAddedTracks.size,
                                                icon = Icons.Filled.History,
                                                accentColor = MaterialTheme.colorScheme.secondary,
                                                testTag = "home_mix_recent",
                                                onClick = { onOpenSmartPlaylist(SmartPlaylistType.RECENTLY_ADDED) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                } else {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        item(key = "mix_lossless") {
                                            HomeMixCard(
                                                title = stringResource(R.string.playlist_lossless_vault),
                                                count = libraryState.losslessVaultTracks.size,
                                                icon = Icons.Filled.HighQuality,
                                                accentColor = MaterialTheme.colorScheme.secondary,
                                                testTag = "home_mix_lossless",
                                                onClick = { onOpenSmartPlaylist(SmartPlaylistType.LOSSLESS_VAULT) }
                                            )
                                        }
                                        item(key = "mix_unplayed") {
                                            HomeMixCard(
                                                title = stringResource(R.string.playlist_unplayed_gems),
                                                count = libraryState.unplayedGemsTracks.size,
                                                icon = Icons.Filled.AutoAwesome,
                                                accentColor = MaterialTheme.colorScheme.tertiary,
                                                testTag = "home_mix_unplayed",
                                                onClick = { onOpenSmartPlaylist(SmartPlaylistType.UNPLAYED_GEMS) }
                                            )
                                        }
                                        item(key = "mix_most_played") {
                                            HomeMixCard(
                                                title = stringResource(R.string.playlist_most_played),
                                                count = libraryState.mostPlayedTracks.size,
                                                icon = Icons.AutoMirrored.Filled.TrendingUp,
                                                accentColor = MaterialTheme.colorScheme.primary,
                                                testTag = "home_mix_most_played",
                                                onClick = { onOpenSmartPlaylist(SmartPlaylistType.MOST_PLAYED) }
                                            )
                                        }
                                        item(key = "mix_recent") {
                                            HomeMixCard(
                                                title = stringResource(R.string.playlist_recently_added),
                                                count = libraryState.recentlyAddedTracks.size,
                                                icon = Icons.Filled.History,
                                                accentColor = MaterialTheme.colorScheme.secondary,
                                                testTag = "home_mix_recent",
                                                onClick = { onOpenSmartPlaylist(SmartPlaylistType.RECENTLY_ADDED) }
                                            )
                                        }
                                    }
                                }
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
                                    onSwipeSecondaryAction = { onToggleFavorite(track) }
                                )
                            }
                        }
                    }

                    HomeSectionKey.FOLDERS -> {
                        if (libraryState.folders.isNotEmpty()) {
                            item(key = "section_folders") {
                                SectionHeader(title = stringResource(R.string.home_folders_overview))
                                Spacer(modifier = Modifier.height(10.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(libraryState.folders, key = { "folder_${it.name}" }) { folder ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier
                                                .width(170.dp)
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                                    RoundedCornerShape(18.dp)
                                                )
                                                .clip(RoundedCornerShape(18.dp))
                                                .clickable { onOpenFolder(folder.name) }
                                                .testTag("home_folder_${folder.name}")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.FolderOpen,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.secondary
                                                )
                                                Text(
                                                    text = folder.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${folder.trackCount} tracks • ${formatDurationMs(folder.totalDurationMs)}",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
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
                        onSwipeSecondaryAction = { onToggleFavorite(track) }
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun QuickResumeCard(
    track: AudioTrack,
    savedPositionMs: Long,
    isPlaying: Boolean,
    onResume: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryGlow = MaterialTheme.colorScheme.primary
    val secondaryGlow = MaterialTheme.colorScheme.secondary
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isPlaying) MaterialTheme.colorScheme.primary.copy(alpha = 0.62f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(18.dp)
            )
            .clip(RoundedCornerShape(18.dp))
            .testTag("home_quick_resume_card")
    ) {
        val rawFraction = if (track.durationMs > 0L && savedPositionMs > 0L) {
            (savedPositionMs.toFloat() / track.durationMs.toFloat())
        } else 0f
        val resumeFraction = if (rawFraction.isFinite()) rawFraction.coerceIn(0f, 1f) else 0f
        Column(
            modifier = Modifier.drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = if (isPlaying) 0.16f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.5f),
                        radius = size.maxDimension * 0.55f
                    ),
                    center = Offset(size.width * 0.92f, size.height * 0.5f),
                    radius = size.maxDimension * 0.55f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryGlow.copy(alpha = 0.07f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.1f, size.height * 0.2f),
                        radius = size.maxDimension * 0.45f
                    ),
                    center = Offset(size.width * 0.1f, size.height * 0.2f),
                    radius = size.maxDimension * 0.45f
                )
            }
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onResume),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TrackArtwork(
                        albumArtUri = track.albumArtUri,
                        size = 56.dp,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isPlaying) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.home_quick_resume_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val posSuffix = if (savedPositionMs > 0L) {
                            " • ${formatDurationMs(savedPositionMs)} / ${formatDurationMs(track.durationMs)}"
                        } else {
                            " • ${formatDurationMs(track.durationMs)}"
                        }
                        Text(
                            text = "${track.artist}$posSuffix",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                val primaryAccent = MaterialTheme.colorScheme.primary
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(primaryAccent)
                        .clickable(onClick = onResume)
                        .testTag("home_quick_resume_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) stringResource(R.string.cd_play_pause) else "Resume",
                        tint = contrastOnAccent(primaryAccent)
                    )
                }
            }
            if (resumeFraction > 0f) {
                LinearProgressIndicator(
                    progress = { resumeFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
            }
        }
    }
}

@Composable
private fun HomeMixCard(
    title: String,
    count: Int,
    icon: ImageVector,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .widthIn(min = 160.dp)
            .then(if (modifier == Modifier) Modifier.width(172.dp) else Modifier)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(18.dp)
            )
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accentColor.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.18f),
                            radius = size.maxDimension * 0.65f
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.18f),
                        radius = size.maxDimension * 0.65f
                    )
                }
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.playlist_track_count, count),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HeroStudioBanner(
    trackCount: Int,
    albumCount: Int,
    onShuffleAll: () -> Unit
) {
    val badgeAccent = if (MaterialTheme.colorScheme.secondary.luminance() > 0.35f) {
        MaterialTheme.colorScheme.secondary
    } else {
        SageTealSoft
    }
    val heroAccent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .heightIn(min = 184.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
    ) {
        Image(
            painter = painterResource(R.drawable.img_sonicbloom_hero),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            ObsidianNight.copy(alpha = 0.88f),
                            ObsidianNight.copy(alpha = 0.48f),
                            ObsidianNight.copy(alpha = 0.14f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            ObsidianNight.copy(alpha = 0.36f),
                            ObsidianNight.copy(alpha = 0.84f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 184.dp)
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = ObsidianNight.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(
                        1.dp,
                        badgeAccent.copy(alpha = 0.45f),
                        RoundedCornerShape(50)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = badgeAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.home_hero_eyebrow),
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeAccent
                        )
                    }
                }

                if (trackCount > 0) {
                    Text(
                        text = stringResource(R.string.home_library_stats, trackCount, albumCount),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = AlabasterText
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = AlabasterText
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.home_hero_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AlabasterText.copy(alpha = 0.82f)
                    )
                }

                if (trackCount > 0) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(heroAccent)
                            .clickable(onClick = onShuffleAll)
                            .testTag("hero_shuffle_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = stringResource(R.string.action_shuffle_all),
                            tint = contrastOnAccent(heroAccent)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickStudioChip(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .height(48.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun LibraryAccessCard(
    hasPermission: Boolean,
    onGrantAccess: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit = {}
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudioEmptyState(
                icon = {
                    Icon(
                        imageVector = Icons.Filled.LibraryMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                title = if (!hasPermission) {
                    "Unlock your local MP3 library"
                } else {
                    stringResource(R.string.empty_library_title)
                },
                subtitle = stringResource(R.string.empty_library_subtitle),
                illustrationResId = R.drawable.img_empty_library_art,
                illustrationContentDescription = stringResource(R.string.cd_empty_library_illustration),
                modifier = Modifier.padding(0.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!hasPermission) {
                    Button(
                        onClick = onGrantAccess,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("grant_audio_permission_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_grant_audio_access),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = onImportFiles,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("import_audio_files_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_import_audio_files),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            OutlinedButton(
                onClick = onImportFolder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("home_import_folder_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CreateNewFolder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_import_folder),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!hasPermission) {
                TextButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .minimumInteractiveComponentSize()
                        .testTag("open_app_settings_button")
                ) {
                    Text(
                        text = "Permission blocked? Open ${stringResource(R.string.action_open_app_settings)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun RecentTrackCard(
    track: AudioTrack,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(128.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("recent_card_${track.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        TrackArtwork(
            albumArtUri = track.albumArtUri,
            size = 128.dp,
            shape = RoundedCornerShape(16.dp)
        )
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleSmall,
            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
