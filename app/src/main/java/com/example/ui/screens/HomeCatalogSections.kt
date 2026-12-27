package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.FolderSummary
import com.example.data.model.SmartPlaylistType
import com.example.ui.components.CategoryArtType
import com.example.ui.components.CategoryArtwork
import com.example.ui.components.PlayingWaveformIndicator
import com.example.ui.components.SmartMixCoverTile
import com.example.ui.components.TrackArtwork
import com.example.ui.components.liquidGlassSurface
import com.example.ui.util.formatDurationMs
import com.example.ui.viewmodel.LibraryUiState

@Composable
internal fun SectionHeader(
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
internal fun SmartMixesSection(
    libraryState: LibraryUiState,
    useMultiColGrid: Boolean,
    onOpenSmartPlaylist: (SmartPlaylistType) -> Unit
) {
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
                    smartType = SmartPlaylistType.LOSSLESS_VAULT,
                    testTag = "home_mix_lossless",
                    onClick = { onOpenSmartPlaylist(SmartPlaylistType.LOSSLESS_VAULT) },
                    modifier = Modifier.weight(1f)
                )
                HomeMixCard(
                    title = stringResource(R.string.playlist_unplayed_gems),
                    count = libraryState.unplayedGemsTracks.size,
                    icon = Icons.Filled.AutoAwesome,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    smartType = SmartPlaylistType.UNPLAYED_GEMS,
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
                    smartType = SmartPlaylistType.MOST_PLAYED,
                    testTag = "home_mix_most_played",
                    onClick = { onOpenSmartPlaylist(SmartPlaylistType.MOST_PLAYED) },
                    modifier = Modifier.weight(1f)
                )
                HomeMixCard(
                    title = stringResource(R.string.playlist_recently_added),
                    count = libraryState.recentlyAddedTracks.size,
                    icon = Icons.Filled.History,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    smartType = SmartPlaylistType.RECENTLY_ADDED,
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
                    smartType = SmartPlaylistType.LOSSLESS_VAULT,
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
                    smartType = SmartPlaylistType.UNPLAYED_GEMS,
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
                    smartType = SmartPlaylistType.MOST_PLAYED,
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
                    smartType = SmartPlaylistType.RECENTLY_ADDED,
                    testTag = "home_mix_recent",
                    onClick = { onOpenSmartPlaylist(SmartPlaylistType.RECENTLY_ADDED) }
                )
            }
        }
    }
}

@Composable
internal fun HomeMixCard(
    title: String,
    count: Int,
    icon: ImageVector,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    smartType: SmartPlaylistType? = null
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardShape = RoundedCornerShape(22.dp)
    Surface(
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = cardShape,
        shadowElevation = if (isDark) 3.dp else 1.dp,
        modifier = modifier
            .widthIn(min = 160.dp)
            .then(if (modifier == Modifier) Modifier.width(172.dp) else Modifier)
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.78f else 0.90f,
                accentColor = accentColor,
                accentRimAlpha = if (isDark) 0.16f else 0.10f
            )
            .clip(cardShape)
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
            if (smartType != null) {
                SmartMixCoverTile(
                    type = smartType,
                    size = 38.dp,
                    accentColor = MaterialTheme.colorScheme.primary,
                    secondaryColor = MaterialTheme.colorScheme.secondary,
                    tertiaryColor = MaterialTheme.colorScheme.tertiary,
                    shape = RoundedCornerShape(10.dp)
                )
            } else {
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
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pluralStringResource(R.plurals.playlist_track_count, count, count),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun RecentTrackCard(
    track: AudioTrack,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val cardSize = when (com.example.ui.theme.LocalHomeCardDensity.current) {
        com.example.data.model.HomeCardDensity.COMFORTABLE -> 142.dp
        com.example.data.model.HomeCardDensity.BALANCED -> 128.dp
        com.example.data.model.HomeCardDensity.COMPACT -> 108.dp
    }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Column(
        modifier = Modifier
            .width(cardSize)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("recent_card_${track.id}"),
        verticalArrangement = Arrangement.spacedBy(if (cardSize <= 112.dp) 4.dp else 6.dp)
    ) {
        Box {
            TrackArtwork(
                albumArtUri = track.albumArtUri,
                size = cardSize,
                shape = RoundedCornerShape(18.dp)
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    PlayingWaveformIndicator(
                        isPlaying = true,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (track.isLossless || track.codecShortName == "MP3") {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .clip(CircleShape)
                        .background(
                            (if (isDark) Color.Black else Color.White).copy(alpha = if (isDark) 0.62f else 0.84f)
                        )
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = track.codecShortName,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (track.isLossless) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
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

@Composable
internal fun FoldersOverviewSection(
    folders: List<FolderSummary>,
    onOpenFolder: (String) -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val folderShape = RoundedCornerShape(22.dp)
    SectionHeader(title = stringResource(R.string.home_folders_overview))
    Spacer(modifier = Modifier.height(10.dp))
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(folders, key = { "folder_${it.name}" }) { folder ->
            Surface(
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = folderShape,
                shadowElevation = if (isDark) 3.dp else 1.dp,
                modifier = Modifier
                    .width(172.dp)
                    .liquidGlassSurface(
                        shape = folderShape,
                        isDark = isDark,
                        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        surfaceAlpha = if (isDark) 0.78f else 0.90f,
                        accentColor = MaterialTheme.colorScheme.primary,
                        accentRimAlpha = if (isDark) 0.14f else 0.08f
                    )
                    .clip(folderShape)
                    .clickable { onOpenFolder(folder.name) }
                    .testTag("home_folder_${folder.name}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryArtwork(
                        artUri = null,
                        categoryType = CategoryArtType.FOLDER,
                        name = folder.name,
                        size = 44.dp,
                        shape = RoundedCornerShape(12.dp)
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
