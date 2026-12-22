package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.playback.PlaybackUiState
import com.example.ui.components.StudioErrorBanner

@Composable
internal fun NowPlayingHeaderBar(
    track: AudioTrack,
    playbackState: PlaybackUiState,
    animatedAccent: Color,
    isTwoPaneMode: Boolean,
    isFullBleedStage: Boolean,
    keepScreenOn: Boolean,
    showLyrics: Boolean,
    reduceMotion: Boolean,
    headerGestureModifier: Modifier,
    onClose: () -> Unit,
    onToggleKeepScreenOn: () -> Unit,
    onToggleFullBleed: () -> Unit,
    onExitFullBleed: () -> Unit,
    onToggleLyrics: () -> Unit,
    onMoreOptions: (AudioTrack) -> Unit,
    onClearError: () -> Unit,
    onSkipNext: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        AnimatedVisibility(
            visible = !isFullBleedStage,
            enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
            exit = if (reduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(headerGestureModifier)
                    .testTag("now_playing_header"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp, bottom = 2.dp)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f))
                        .testTag("now_playing_drag_handle")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("now_playing_collapse")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.now_playing_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = animatedAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.album,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onToggleKeepScreenOn,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("np_keep_screen_on_button")
                    ) {
                        Icon(
                            imageVector = if (keepScreenOn) Icons.Filled.LightMode else Icons.Outlined.LightMode,
                            contentDescription = stringResource(R.string.cd_keep_screen_on),
                            tint = if (keepScreenOn) animatedAccent else MaterialTheme.colorScheme.onBackground
                        )
                    }

                    IconButton(
                        onClick = onToggleFullBleed,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("np_fullscreen_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = stringResource(R.string.cd_stage_fullscreen),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    if (!isTwoPaneMode) {
                        IconButton(
                            onClick = onToggleLyrics,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("now_playing_lyrics_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lyrics,
                                contentDescription = stringResource(R.string.cd_lyrics),
                                tint = if (showLyrics) animatedAccent else MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    IconButton(
                        onClick = { onMoreOptions(track) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("now_playing_more")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        if (isFullBleedStage) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onExitFullBleed,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("np_fullscreen_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Filled.FullscreenExit,
                        contentDescription = stringResource(R.string.cd_stage_fullscreen),
                        tint = animatedAccent
                    )
                }
            }
        }

        if (playbackState.errorMessage != null) {
            StudioErrorBanner(
                message = playbackState.errorMessage,
                actionLabel = if (playbackState.queue.size > 1) "Skip" else null,
                onAction = if (playbackState.queue.size > 1) {
                    {
                        onClearError()
                        onSkipNext()
                    }
                } else null,
                onDismiss = onClearError
            )
        }
    }
}
