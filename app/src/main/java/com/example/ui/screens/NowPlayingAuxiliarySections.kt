package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.TrackBookmark
import com.example.data.model.TrackLyrics
import com.example.playback.PlaybackUiState
import com.example.ui.components.LyricsPanel
import com.example.ui.components.UpNextInlinePanel
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.basicMarquee
import com.example.data.model.MarqueeSpeed
import com.example.data.model.NpActionKey
import com.example.data.model.NpBadgeKey
import com.example.data.model.NpTitleAlignment
import com.example.ui.components.liquidGlassSurface
import com.example.ui.theme.LocalCustomizations
import com.example.ui.theme.LocalStudioExt
import java.util.Locale

@Composable
internal fun NowPlayingTrackMetaHeader(
    track: AudioTrack,
    playbackState: PlaybackUiState,
    animatedAccent: Color,
    secondaryColor: Color,
    outlineColor: Color,
    isCompactHeight: Boolean,
    reduceMotion: Boolean,
    onOpenEqualizer: () -> Unit,
    onStartOver: (() -> Unit)?,
    onDismissResumePrompt: (() -> Unit)?
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 2.dp else 6.dp)
    ) {
        val custom = LocalCustomizations.current
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isCompactHeight && NpBadgeKey.FORMAT.name in custom.visibleNpBadges) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(1.dp, outlineColor, RoundedCornerShape(50))
                ) {
                    Text(
                        text = track.formatLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = animatedAccent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            val routeIcon = when (playbackState.activeRouteInfo.route) {
                AudioOutputRoute.SPEAKER -> Icons.Filled.Speaker
                AudioOutputRoute.WIRED -> Icons.Filled.Headphones
                AudioOutputRoute.BLUETOOTH -> Icons.Filled.Bluetooth
            }
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenEqualizer)
                    .testTag("np_output_route_badge"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(1.dp, outlineColor, RoundedCornerShape(50))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = routeIcon,
                            contentDescription = stringResource(R.string.cd_output_route),
                            tint = secondaryColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = playbackState.activeRouteInfo.deviceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (playbackState.pendingResumePromptTrackId == track.id && onStartOver != null) {
            Surface(
                color = animatedAccent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .border(1.dp, animatedAccent.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .testTag("np_resume_prompt_banner")
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Replay,
                        contentDescription = null,
                        tint = animatedAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.np_resume_prompt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = onStartOver,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("np_start_over_button")
                    ) {
                        Text(
                            text = stringResource(R.string.np_start_over),
                            style = MaterialTheme.typography.labelSmall,
                            color = animatedAccent
                        )
                    }
                    if (onDismissResumePrompt != null) {
                        IconButton(
                            onClick = onDismissResumePrompt,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("np_dismiss_resume_prompt")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.action_dismiss),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedContent(
            targetState = track.title to track.artist,
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(150))
                }
            },
            label = "np_track_text_crossfade"
        ) { (titleText, artistText) ->
            val ext = LocalStudioExt.current
            val alignLeft = ext.npTitleAlignment == NpTitleAlignment.LEFT
            val titleHorizAlign = if (alignLeft) Alignment.Start else Alignment.CenterHorizontally
            val textAlign = if (alignLeft) TextAlign.Start else TextAlign.Center
            val marqueeModifier = if (ext.npMarqueeSpeed != MarqueeSpeed.OFF && !reduceMotion) {
                Modifier.basicMarquee(velocity = ext.npMarqueeSpeed.velocityDpPerSec.dp)
            } else Modifier
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = titleHorizAlign,
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 2.dp else 4.dp)
            ) {
                Text(
                    text = titleText,
                    style = if (isCompactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = textAlign,
                    maxLines = if (ext.npMarqueeSpeed != MarqueeSpeed.OFF) 1 else if (isCompactHeight) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = marqueeModifier
                )
                Text(
                    text = artistText,
                    style = if (isCompactHeight) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = textAlign,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NowPlayingUtilityStrip(
    track: AudioTrack,
    playbackState: PlaybackUiState,
    animatedAccent: Color,
    secondaryColor: Color,
    outlineColor: Color,
    bookmarkCount: Int,
    isFullBleedStage: Boolean,
    reduceMotion: Boolean,
    onOpenSpeedDialog: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onToggleFavorite: (AudioTrack) -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenDriveMode: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val custom = LocalCustomizations.current
    AnimatedVisibility(
        visible = !isFullBleedStage,
        enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
        exit = if (reduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
    ) {
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
        val stripShape = RoundedCornerShape(22.dp)
        Surface(
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = stripShape,
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = stripShape,
                    isDark = isDark,
                    baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    surfaceAlpha = if (isDark) 0.56f else 0.78f,
                    accentColor = animatedAccent
                )
        ) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (NpActionKey.SPEED.name in custom.visibleNpActions) {
                IconButton(
                    onClick = onOpenSpeedDialog,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_speed")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = "Playback speed and pitch",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                        val formattedSpeed = String.format(Locale.US, "%.2f", playbackState.playbackSpeed)
                            .trimEnd('0')
                            .trimEnd('.')
                        Text(
                            text = "${formattedSpeed}x",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                }

                IconButton(
                    onClick = onOpenEqualizer,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_eq")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Equalizer,
                        contentDescription = stringResource(R.string.cd_equalizer),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (NpActionKey.SLEEP_TIMER.name in custom.visibleNpActions) {
                IconButton(
                    onClick = onOpenSleepTimer,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_sleep")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = stringResource(R.string.cd_sleep_timer),
                        tint = if (playbackState.sleepTimer.isActive) secondaryColor else MaterialTheme.colorScheme.onSurface
                    )
                }
                }

                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleFavorite(track)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_favorite")
                ) {
                    Icon(
                        imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = if (track.isFavorite) animatedAccent else MaterialTheme.colorScheme.onSurface
                    )
                }

                if (NpActionKey.BOOKMARKS.name in custom.visibleNpActions) {
                IconButton(
                    onClick = onOpenBookmarks,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("np_bookmarks_button")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (bookmarkCount > 0) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = stringResource(R.string.cd_bookmarks),
                            tint = if (bookmarkCount > 0) animatedAccent else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                        if (bookmarkCount > 0) {
                            Text(
                                text = bookmarkCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = animatedAccent
                            )
                        }
                    }
                }
                }

                if (NpActionKey.DRIVE_MODE.name in custom.visibleNpActions) {
                IconButton(
                    onClick = onOpenDriveMode,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("np_drive_mode_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DirectionsCar,
                        contentDescription = stringResource(R.string.cd_drive_mode),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                }

                IconButton(
                    onClick = onOpenQueue,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_queue")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = stringResource(R.string.cd_queue),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
internal fun NowPlayingTabletSidePane(
    tabletSideTab: Int,
    onSelectTab: (Int) -> Unit,
    trackLyrics: TrackLyrics?,
    displayedPositionMs: Long,
    playbackState: PlaybackUiState,
    animatedAccent: Color,
    onSeekTo: (Long) -> Unit,
    onImportLyricsFile: () -> Unit,
    onClearLyrics: () -> Unit,
    onNudgeLyricsOffset: (Int) -> Unit,
    onResetLyricsOffset: () -> Unit,
    onOpenLyricsStudio: (() -> Unit)?,
    onJumpToQueueIndex: (Int) -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
    lyricsStyling: com.example.data.model.LyricsStylingConfig = com.example.data.model.LyricsStylingConfig(),
    onShareLyricQuote: ((String) -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = tabletSideTab == 0,
                onClick = { onSelectTab(0) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("np_tablet_tab_lyrics")
            ) {
                Text(stringResource(R.string.lyrics_label))
            }
            SegmentedButton(
                selected = tabletSideTab == 1,
                onClick = { onSelectTab(1) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("np_tablet_tab_queue")
            ) {
                Text(stringResource(R.string.up_next_label))
            }
        }

        if (tabletSideTab == 0) {
            LyricsPanel(
                trackLyrics = trackLyrics,
                positionMs = displayedPositionMs,
                accentColor = animatedAccent,
                onSeekTo = onSeekTo,
                onImportLyricsFile = onImportLyricsFile,
                onClearLyrics = onClearLyrics,
                onNudgeOffset = onNudgeLyricsOffset,
                onResetOffset = onResetLyricsOffset,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                onOpenLyricsStudio = onOpenLyricsStudio,
                lyricsStyling = lyricsStyling,
                onShareLyricQuote = onShareLyricQuote
            )
        } else {
            UpNextInlinePanel(
                queue = playbackState.queue,
                currentIndex = playbackState.currentIndex,
                isPlaying = playbackState.isPlaying,
                accentColor = animatedAccent,
                onJumpToIndex = onJumpToQueueIndex,
                onOpenFullQueue = onOpenQueue,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }
    }
}

