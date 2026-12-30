package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.PlaylistInfo
import com.example.playback.PlaybackUiState
import com.example.ui.components.TrackArtwork
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AlabasterText
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateHighlight
import com.example.ui.theme.SubtleOutlineDark
import com.example.ui.theme.contrastOnAccent
import com.example.ui.components.liquidGlassSurface
import com.example.ui.util.formatDurationMs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriveModeScreen(
    playbackState: PlaybackUiState,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleFavorite: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier,
    onSeekRelative: (Long) -> Unit = {},
    playlists: List<PlaylistInfo> = emptyList(),
    onPlayFavorites: (() -> Unit)? = null,
    onSelectPlaylist: ((PlaylistInfo) -> Unit)? = null
) {
    BackHandler(onBack = onClose)

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    var showPlaylistSwitcher by remember { mutableStateOf(false) }
    val swipeThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val latestSkipNext by rememberUpdatedState(onSkipNext)
    val latestSkipPrev by rememberUpdatedState(onSkipPrevious)
    var dragAccumX by remember { mutableFloatStateOf(0f) }

    val track = playbackState.currentTrack
    val rawProgress = if (playbackState.durationMs > 0L) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat())
    } else 0f
    val progress = if (rawProgress.isFinite()) rawProgress.coerceIn(0f, 1f) else 0f

    Surface(
        color = ObsidianNight,
        contentColor = AlabasterText,
        modifier = modifier
            .fillMaxSize()
            .pointerInput(swipeThresholdPx) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumX = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragAccumX += dragAmount },
                    onDragEnd = {
                        when {
                            dragAccumX <= -swipeThresholdPx -> latestSkipNext()
                            dragAccumX >= swipeThresholdPx -> latestSkipPrev()
                        }
                        dragAccumX = 0f
                    },
                    onDragCancel = { dragAccumX = 0f }
                )
            }
            .testTag("drive_mode_screen")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter
        ) {
            val isCompactHeight = maxHeight < 640.dp
            val artSize = if (isCompactHeight) 88.dp else 152.dp
            val verticalGap = if (isCompactHeight) 8.dp else 14.dp
            val sideBtnSize = if (isCompactHeight) 56.dp else 68.dp
            val playBtnSize = if (isCompactHeight) 72.dp else 92.dp
            val outerVPadding = if (isCompactHeight) 12.dp else 20.dp

            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .heightIn(min = maxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = outerVPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Text(
                            text = stringResource(R.string.drive_mode_label).uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (onSelectPlaylist != null || onPlayFavorites != null) {
                            OutlinedButton(
                                onClick = { showPlaylistSwitcher = true },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("drive_mode_playlists_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("Mixes", modifier = Modifier.padding(start = 6.dp))
                            }
                        }

                        OutlinedButton(
                            onClick = onClose,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("drive_mode_exit")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(text = stringResource(R.string.drive_mode_exit), modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 6.dp else 12.dp))

                if (track == null) {
                    Text(
                        text = "No active track in queue",
                        style = MaterialTheme.typography.headlineMedium,
                        color = AlabasterText,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(verticalGap)
                    ) {
                        TrackArtwork(
                            albumArtUri = track.albumArtUri,
                            size = artSize,
                            shape = RoundedCornerShape(if (isCompactHeight) 18.dp else 24.dp)
                        )
                        Text(
                            text = track.title,
                            style = (if (isCompactHeight) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge)
                                .copy(fontWeight = FontWeight.Bold),
                            color = AlabasterText,
                            textAlign = TextAlign.Center,
                            maxLines = if (isCompactHeight) 1 else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = if (isCompactHeight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                            color = MutedSlate,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!isCompactHeight) {
                            Text(
                                text = "Swipe left / right to skip tracks",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSlate.copy(alpha = 0.72f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(verticalGap))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 4.dp else 8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = SlateHighlight
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatDurationMs(playbackState.positionMs),
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                color = MutedSlate
                            )
                            Text(
                                text = formatDurationMs(playbackState.durationMs),
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                color = MutedSlate
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(sideBtnSize)
                            .liquidGlassSurface(
                                shape = CircleShape,
                                isDark = true,
                                baseColor = SlateElevated,
                                surfaceAlpha = 0.66f,
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                            .clip(CircleShape)
                            .clickable(onClick = onSkipPrevious)
                            .testTag("drive_mode_prev"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.SkipPrevious,
                            contentDescription = stringResource(R.string.cd_previous_track),
                            tint = AlabasterText,
                            modifier = Modifier.size(if (isCompactHeight) 30.dp else 36.dp)
                        )
                    }

                    val primaryBg = MaterialTheme.colorScheme.primary
                    val onPrimaryTint = contrastOnAccent(primaryBg)
                    Box(
                        modifier = Modifier
                            .size(playBtnSize)
                            .clip(CircleShape)
                            .background(primaryBg)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("drive_mode_play_pause"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = onPrimaryTint,
                            modifier = Modifier.size(if (isCompactHeight) 38.dp else 46.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(sideBtnSize)
                            .liquidGlassSurface(
                                shape = CircleShape,
                                isDark = true,
                                baseColor = SlateElevated,
                                surfaceAlpha = 0.66f,
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                            .clip(CircleShape)
                            .clickable(onClick = onSkipNext)
                            .testTag("drive_mode_next"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.SkipNext,
                            contentDescription = stringResource(R.string.cd_next_track),
                            tint = AlabasterText,
                            modifier = Modifier.size(if (isCompactHeight) 30.dp else 36.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .height(if (isCompactHeight) 48.dp else 52.dp)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(999.dp),
                                isDark = true,
                                baseColor = SlateElevated,
                                surfaceAlpha = 0.62f,
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onSeekRelative(-15_000L) }
                            .testTag("drive_mode_rewind_15")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Replay10, contentDescription = "Rewind 15 seconds", tint = AlabasterText, modifier = Modifier.size(22.dp))
                            Text("-15s", style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = AlabasterText)
                        }
                    }

                    if (track != null) {
                        Box(
                            modifier = Modifier
                                .size(if (isCompactHeight) 48.dp else 56.dp)
                                .liquidGlassSurface(
                                    shape = CircleShape,
                                    isDark = true,
                                    baseColor = SlateElevated,
                                    surfaceAlpha = 0.66f,
                                    accentColor = if (track.isFavorite) MaterialTheme.colorScheme.primary else SubtleOutlineDark
                                )
                                .clip(CircleShape)
                                .clickable { onToggleFavorite(track) }
                                .testTag("drive_mode_favorite"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else AlabasterText,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .height(if (isCompactHeight) 48.dp else 52.dp)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(999.dp),
                                isDark = true,
                                baseColor = SlateElevated,
                                surfaceAlpha = 0.62f,
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onSeekRelative(15_000L) }
                            .testTag("drive_mode_forward_15")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("+15s", style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = AlabasterText)
                            Icon(Icons.Filled.Forward10, contentDescription = "Forward 15 seconds", tint = AlabasterText, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }
    }

    if (showPlaylistSwitcher) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPlaylistSwitcher = false },
            sheetState = sheetState,
            containerColor = SlateElevated,
            contentColor = AlabasterText,
            contentWindowInsets = { WindowInsets.navigationBars }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
                    .testTag("drive_mode_playlist_sheet"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Quick Switch Mix", style = MaterialTheme.typography.headlineSmall, color = AlabasterText)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onPlayFavorites != null) {
                        item {
                            Surface(
                                color = ObsidianNight,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        showPlaylistSwitcher = false
                                        onPlayFavorites()
                                    }
                                    .testTag("drive_mode_switch_favorites")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Favorites Mix", style = MaterialTheme.typography.titleMedium, color = AlabasterText)
                                }
                            }
                        }
                    }
                    items(playlists, key = { it.id }) { playlist ->
                        Surface(
                            color = ObsidianNight,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, SubtleOutlineDark.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    showPlaylistSwitcher = false
                                    onSelectPlaylist?.invoke(playlist)
                                }
                                .testTag("drive_mode_switch_playlist_${playlist.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AlabasterText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${playlist.trackIds.size}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = MutedSlate
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
