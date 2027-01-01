package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.HistoryMoodMix
import com.example.data.model.PlaylistInfo
import com.example.data.model.SmartMixTemplate
import com.example.data.model.computeLibraryStorageStats
import com.example.ui.components.LibraryStatsSummaryCard
import com.example.ui.components.PlaylistCollageArtwork
import com.example.ui.components.liquidGlassSurface
import androidx.compose.foundation.background
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import com.example.data.model.PlaylistCardSize
import com.example.data.model.PlaylistCoverStyle
import com.example.ui.theme.LocalStudioExt
import com.example.ui.util.SmartPlaylistEvaluator

@Composable
internal fun CustomPlaylistRowCard(
    playlist: PlaylistInfo,
    isSelected: Boolean,
    isPinned: Boolean,
    onClick: () -> Unit,
    onTogglePin: (() -> Unit)?,
    onRename: () -> Unit,
    onClone: (() -> Unit)? = null,
    onExportM3u: (() -> Unit)?,
    onDelete: () -> Unit,
    coverArtUris: List<String> = emptyList()
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val ext = LocalStudioExt.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val cardShape = RoundedCornerShape(18.dp)
    val coverSize = when (ext.playlistCardSize) {
        PlaylistCardSize.COMPACT -> 44.dp
        PlaylistCardSize.BALANCED -> 54.dp
        PlaylistCardSize.LARGE -> 68.dp
    }
    val rowPad = when (ext.playlistCardSize) {
        PlaylistCardSize.COMPACT -> 8.dp
        PlaylistCardSize.BALANCED -> 12.dp
        PlaylistCardSize.LARGE -> 16.dp
    }
    val resolvedCovers = remember(coverArtUris, playlist.coverArtUri, ext.playlistCoverStyle) {
        val all = if (coverArtUris.isNotEmpty()) coverArtUris else listOfNotNull(playlist.coverArtUri)
        when (ext.playlistCoverStyle) {
            PlaylistCoverStyle.SINGLE -> all.take(1)
            PlaylistCoverStyle.MOSAIC_2X2 -> all
            PlaylistCoverStyle.GRADIENT_STAMP, PlaylistCoverStyle.MINIMAL_ICON -> emptyList()
        }
    }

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
                accentColor = if (isSelected || isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            )
            .clip(cardShape)
            .clickable(onClick = onClick)
            .testTag("playlist_card_${playlist.id}")
    ) {
        Row(
            modifier = Modifier.padding(rowPad),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (ext.playlistCoverStyle == PlaylistCoverStyle.GRADIENT_STAMP ||
                ext.playlistCoverStyle == PlaylistCoverStyle.MINIMAL_ICON
            ) {
                Box(
                    modifier = Modifier
                        .size(coverSize)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            if (ext.playlistCoverStyle == PlaylistCoverStyle.GRADIENT_STAMP) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(coverSize * 0.46f)
                    )
                }
            } else {
                PlaylistCollageArtwork(
                    artUris = resolvedCovers,
                    playlistName = playlist.name,
                    size = coverSize,
                    shape = RoundedCornerShape(13.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPinned) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("playlist_pinned_badge_${playlist.id}")
                        ) {
                            Text(
                                text = "Pinned",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (ext.playlistShowStats) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.playlist_track_count,
                            playlist.trackIds.size,
                            playlist.trackIds.size
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (onTogglePin != null) {
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("playlist_pin_${playlist.id}")
                ) {
                    Icon(
                        imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (isPinned) "Unpin playlist" else "Pin playlist",
                        tint = if (isPinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    if (onTogglePin != null) {
                        DropdownMenuItem(
                            text = { Text(if (isPinned) "Unpin from top" else "Pin to top", color = MaterialTheme.colorScheme.onSurface) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isPinned) Icons.Outlined.PushPin else Icons.Filled.PushPin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onTogglePin()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_rename), color = MaterialTheme.colorScheme.onSurface) },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    if (onClone != null) {
                        DropdownMenuItem(
                            text = { Text("Clone playlist", color = MaterialTheme.colorScheme.onSurface) },
                            leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface) },
                            onClick = {
                                menuExpanded = false
                                onClone()
                            },
                            modifier = Modifier.testTag("playlist_clone_menu_item_${playlist.id}")
                        )
                    }
                    if (onExportM3u != null && playlist.trackIds.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_export_m3u), color = MaterialTheme.colorScheme.onSurface) },
                            leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = {
                                menuExpanded = false
                                onExportM3u()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun StarterSmartMixTemplatesSection(
    allTracks: List<AudioTrack>,
    onCreateSmartMixTemplate: (SmartMixTemplate) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Starter Smart Mix Templates",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SmartMixTemplate.defaults, key = { it.id }) { template ->
                val matchCount = remember(allTracks, template.id) {
                    SmartPlaylistEvaluator.matchingTracks(allTracks, template.ruleSet).size
                }
                val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
                val cardShape = RoundedCornerShape(16.dp)
                Surface(
                    color = Color.Transparent,
                    shape = cardShape,
                    modifier = Modifier
                        .width(204.dp)
                        .liquidGlassSurface(
                            shape = cardShape,
                            isDark = isDark,
                            baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            surfaceAlpha = if (isDark) 0.52f else 0.80f,
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                        .clip(cardShape)
                        .clickable { onCreateSmartMixTemplate(template) }
                        .testTag("smart_mix_template_${template.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = template.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("smart_mix_template_count_${template.id}")
                            ) {
                                Text(
                                    text = "$matchCount",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = template.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HistoryMoodMixesSection(
    mixes: List<HistoryMoodMix>,
    onPlayMix: (List<AudioTrack>) -> Unit,
    onOpenTimeline: (() -> Unit)? = null
) {
    if (mixes.isEmpty() && onOpenTimeline == null) return
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Mood Mixes For You",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (onOpenTimeline != null) {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(999.dp),
                            isDark = isDark,
                            baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            surfaceAlpha = if (isDark) 0.56f else 0.80f,
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenTimeline)
                        .testTag("playlists_open_timeline_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Timeline",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        if (mixes.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(mixes, key = { it.id }) { mix ->
                    val covers = remember(mix.tracks) {
                        mix.tracks.mapNotNull { it.albumArtUri }.distinct().take(4)
                    }
                    val cardShape = RoundedCornerShape(18.dp)
                    Surface(
                        color = Color.Transparent,
                        shape = cardShape,
                        modifier = Modifier
                            .width(196.dp)
                            .liquidGlassSurface(
                                shape = cardShape,
                                isDark = isDark,
                                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                surfaceAlpha = if (isDark) 0.54f else 0.82f,
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                            .clip(cardShape)
                            .clickable { onPlayMix(mix.tracks) }
                            .testTag("mood_mix_card_${mix.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PlaylistCollageArtwork(
                                artUris = covers,
                                playlistName = mix.title,
                                size = 48.dp,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mix.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${mix.tracks.size} tracks • ${mix.subtitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LibraryStatsSummarySection(allTracks: List<AudioTrack>) {
    val storageStats = remember(allTracks) { computeLibraryStorageStats(allTracks) }
    LibraryStatsSummaryCard(stats = storageStats)
}
