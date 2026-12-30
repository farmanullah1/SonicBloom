package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioTrack
import com.example.ui.util.formatDurationMs

/**
 * Frosted Liquid Glass quick-inspection bottom sheet with artwork, audio spec micro-badges,
 * rating stars, mood tags, and one-tap jumps to Album, Artist, Folder, Play Next, and Signal Chain.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickTrackPeekSheet(
    track: AudioTrack,
    onDismiss: () -> Unit,
    onGoToAlbum: () -> Unit,
    onGoToArtist: () -> Unit,
    onOpenFolder: () -> Unit,
    onPlayNext: () -> Unit,
    onOpenSignalChain: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.95f else 0.97f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = { WindowInsets.navigationBars }
    ) {
        QuickTrackPeekContent(
            track = track,
            isDark = isDark,
            onGoToAlbum = {
                onDismiss()
                onGoToAlbum()
            },
            onGoToArtist = {
                onDismiss()
                onGoToArtist()
            },
            onOpenFolder = {
                onDismiss()
                onOpenFolder()
            },
            onPlayNext = {
                onPlayNext()
                onDismiss()
            },
            onOpenSignalChain = onOpenSignalChain?.let { cb ->
                {
                    onDismiss()
                    cb()
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickTrackPeekContent(
    track: AudioTrack,
    isDark: Boolean,
    onGoToAlbum: () -> Unit,
    onGoToArtist: () -> Unit,
    onOpenFolder: () -> Unit,
    onPlayNext: () -> Unit,
    onOpenSignalChain: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val cardShape = RoundedCornerShape(22.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
            .testTag("quick_track_peek_sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            color = Color.Transparent,
            shape = cardShape,
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = cardShape,
                    isDark = isDark,
                    baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    surfaceAlpha = if (isDark) 0.60f else 0.86f,
                    accentColor = MaterialTheme.colorScheme.primary,
                    accentRimAlpha = 0.22f
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackArtwork(
                    albumArtUri = track.albumArtUri,
                    size = 84.dp,
                    shape = RoundedCornerShape(16.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(track.album)
                            if (track.year > 0) append(" • ${track.year}")
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (track.rating > 0) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("quick_peek_rating_stars")
                        ) {
                            repeat(5) { idx ->
                                Icon(
                                    imageVector = if (idx < track.rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = null,
                                    tint = if (idx < track.rating) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            PeekBadge(label = track.codecShortName, emphasized = track.isLossless)
            track.sampleRateLabel?.let { PeekBadge(label = it) }
            track.bitrateKbps?.takeIf { it > 0 }?.let { PeekBadge(label = "$it kbps") }
            track.channelLayoutLabel?.let { PeekBadge(label = it) }
            PeekBadge(label = formatDurationMs(track.durationMs))
            track.replayGainDb?.let { rg ->
                val sign = if (rg >= 0f) "+" else ""
                PeekBadge(label = "RG $sign${String.format(java.util.Locale.US, "%.1f", rg)} dB")
            }
            if (track.isLossless) {
                PeekBadge(label = "LOSSLESS", emphasized = true)
            }
            track.moodTags.take(4).forEach { tag ->
                PeekBadge(label = tag, isMood = true)
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilledTonalButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPlayNext()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_peek_play_next")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Play Next", maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onGoToAlbum()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_peek_go_album")
            ) {
                Icon(Icons.Filled.Album, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Album", maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onGoToArtist()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_peek_go_artist")
            ) {
                Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Artist", maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenFolder()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_peek_go_folder")
            ) {
                Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Folder", maxLines = 1)
            }
            if (onOpenSignalChain != null) {
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenSignalChain()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("quick_peek_signal_chain")
                ) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Signal Chain", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PeekBadge(
    label: String,
    emphasized: Boolean = false,
    isMood: Boolean = false
) {
    val bg = when {
        emphasized -> MaterialTheme.colorScheme.primaryContainer
        isMood -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = when {
        emphasized -> MaterialTheme.colorScheme.onPrimaryContainer
        isMood -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = bg,
        shape = CircleShape,
        border = BorderStroke(
            0.75.dp,
            if (emphasized) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFeatureSettings = "tnum",
                fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}
