package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.PlaylistPlaybackOverride
import com.example.ui.components.PlaylistCollageArtwork
import com.example.ui.components.TrackArtwork
import com.example.ui.components.liquidGlassSurface
import com.example.ui.util.PlaylistSmartSortMode
import com.example.ui.util.formatCompactStorageSize
import com.example.ui.util.formatDurationMs

@Composable
internal fun CollectionDetailTopBar(
    title: String,
    coverArtUri: String?,
    tracks: List<AudioTrack>,
    isCollapsed: Boolean,
    showBackButton: Boolean,
    playlistContextId: Long?,
    isSelectionMode: Boolean,
    themeOverridePresetName: String?,
    playlistOverride: PlaylistPlaybackOverride?,
    onNavigateBack: () -> Unit,
    onPlayAll: () -> Unit,
    onExportM3u: (() -> Unit)?,
    onOpenThemeOverride: (() -> Unit)?,
    onOpenAudioOverride: (() -> Unit)?,
    onToggleSelectionMode: () -> Unit,
    onSmartSortPlaylist: ((PlaylistSmartSortMode) -> Unit)?,
    onOpenBatchTrackPicker: (() -> Unit)?
) {
    var showSmartSortMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBackButton) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("detail_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        } else {
            Spacer(modifier = Modifier.width(8.dp))
        }

        AnimatedVisibility(visible = isCollapsed && tracks.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrackArtwork(
                    albumArtUri = coverArtUri ?: tracks.firstNotNullOfOrNull { it.albumArtUri },
                    size = 30.dp,
                    shape = RoundedCornerShape(8.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        AnimatedVisibility(visible = isCollapsed && tracks.isNotEmpty()) {
            IconButton(
                onClick = onPlayAll,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("detail_collapsed_play")
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.action_play_all),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (tracks.isNotEmpty() && onExportM3u != null) {
            IconButton(
                onClick = onExportM3u,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("detail_export_m3u_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = stringResource(R.string.action_export_m3u),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (onOpenThemeOverride != null) {
            IconButton(
                onClick = onOpenThemeOverride,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("detail_theme_override_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = "Collection theme",
                    tint = if (!themeOverridePresetName.isNullOrBlank()) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }

        if (playlistContextId != null && onOpenAudioOverride != null) {
            val hasActiveOverride = playlistOverride != null && !playlistOverride.isDefault
            IconButton(
                onClick = onOpenAudioOverride,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("playlist_audio_override_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = "Playlist playback override",
                    tint = if (hasActiveOverride) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }

        if (tracks.isNotEmpty()) {
            IconButton(
                onClick = onToggleSelectionMode,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("detail_select_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Checklist,
                    contentDescription = stringResource(R.string.action_select_tracks),
                    tint = if (isSelectionMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (playlistContextId != null && tracks.size > 1 && onSmartSortPlaylist != null) {
            Box {
                IconButton(
                    onClick = { showSmartSortMenu = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("playlist_smart_sort_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = "Smart sort playlist",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                DropdownMenu(
                    expanded = showSmartSortMenu,
                    onDismissRequest = { showSmartSortMenu = false }
                ) {
                    PlaylistSmartSortMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(mode.label) },
                            onClick = {
                                showSmartSortMenu = false
                                onSmartSortPlaylist(mode)
                            }
                        )
                    }
                }
            }
        }
        if (playlistContextId != null && onOpenBatchTrackPicker != null) {
            IconButton(
                onClick = onOpenBatchTrackPicker,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("detail_add_tracks_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.action_add_tracks),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
internal fun CollectionDuplicateBanner(
    duplicateCount: Int,
    onDeduplicatePlaylist: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("playlist_duplicate_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$duplicateCount duplicate track(s) in this playlist",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onDeduplicatePlaylist,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("playlist_deduplicate_button")
            ) {
                Text("Remove Dupes")
            }
        }
    }
}

@Composable
internal fun CollectionDetailHeroCard(
    title: String,
    subtitle: String,
    albumYear: Int,
    coverArtUri: String?,
    tracks: List<AudioTrack>,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    albumTags: List<String> = emptyList(),
    onToggleAlbumTag: ((String) -> Unit)? = null
) {
    val totalDurationMs = remember(tracks) { tracks.sumOf { it.durationMs.coerceAtLeast(0L) } }
    val totalSizeBytes = remember(tracks) { tracks.sumOf { it.sizeBytes.coerceAtLeast(0L) } }
    val losslessPercent = remember(tracks) {
        if (tracks.isEmpty()) 0
        else (tracks.count { it.isLossless } * 100) / tracks.size
    }
    val heroGlowPrimary = MaterialTheme.colorScheme.primary
    val heroGlowSecondary = MaterialTheme.colorScheme.secondary
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val heroShape = RoundedCornerShape(24.dp)
    val distinctCovers = remember(coverArtUri, tracks) {
        val list = tracks.mapNotNull { it.albumArtUri }.distinct().take(4)
        if (list.size >= 2) list else listOfNotNull(coverArtUri ?: list.firstOrNull())
    }

    Surface(
        color = Color.Transparent,
        shape = heroShape,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .liquidGlassSurface(
                shape = heroShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.56f else 0.80f,
                accentColor = heroGlowPrimary
            )
    ) {
        Column(
            modifier = Modifier
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(heroGlowPrimary.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(size.width * 0.15f, size.height * 0.25f),
                            radius = size.maxDimension * 0.7f
                        ),
                        center = Offset(size.width * 0.15f, size.height * 0.25f),
                        radius = size.maxDimension * 0.7f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(heroGlowSecondary.copy(alpha = 0.11f), Color.Transparent),
                            center = Offset(size.width * 0.9f, size.height * 0.75f),
                            radius = size.maxDimension * 0.55f
                        ),
                        center = Offset(size.width * 0.9f, size.height * 0.75f),
                        radius = size.maxDimension * 0.55f
                    )
                }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (distinctCovers.size >= 2) {
                    PlaylistCollageArtwork(
                        artUris = distinctCovers,
                        playlistName = title,
                        size = 92.dp,
                        shape = RoundedCornerShape(18.dp)
                    )
                } else {
                    TrackArtwork(
                        albumArtUri = coverArtUri ?: tracks.firstNotNullOfOrNull { it.albumArtUri },
                        size = 92.dp,
                        shape = RoundedCornerShape(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (albumYear > 0) "$subtitle • $albumYear" else subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${tracks.size} tracks • ${formatDurationMs(totalDurationMs)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // Compact collection stats strip
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (isDark) 0.36f else 0.62f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("collection_stats_strip")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CollectionMiniStat("Runtime", formatDurationMs(totalDurationMs))
                    CollectionMiniStat("Size", formatCompactStorageSize(totalSizeBytes))
                    CollectionMiniStat("Lossless", "$losslessPercent%")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPlayAll,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_play_all")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_play_all), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                FilledTonalButton(
                    onClick = onShuffleAll,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_shuffle_all")
                ) {
                    Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_shuffle_all), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (onToggleAlbumTag != null) {
                com.example.ui.components.AlbumTagChipsRow(
                    selectedTags = albumTags,
                    onToggleTag = onToggleAlbumTag
                )
            }
        }
    }
}

@Composable
private fun CollectionMiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
