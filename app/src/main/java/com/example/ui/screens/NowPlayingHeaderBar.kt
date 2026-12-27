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
import androidx.compose.material.icons.filled.Bedtime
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.playback.PlaybackUiState
import com.example.ui.components.StudioErrorBanner
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.studioGlassBorder
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.luminance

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
    onSkipNext: () -> Unit,
    activeThemeOverrideLabel: String? = null,
    liveMeter: com.example.data.model.AudioMeterSnapshot? = null,
    onOpenBedsideClock: (() -> Unit)? = null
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

                    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                    val qualityBadgeText = buildList {
                        if (track.codecShortName.isNotBlank()) add(track.codecShortName)
                        val sr = track.sampleRateLabel
                        when {
                            !sr.isNullOrBlank() -> add(sr)
                            track.bitrateKbps != null && track.bitrateKbps > 0 -> add("${track.bitrateKbps} kbps")
                        }
                    }.joinToString(" • ")

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.now_playing_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = animatedAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (qualityBadgeText.isNotBlank()) {
                                Surface(
                                    color = if (track.isLossless) {
                                        animatedAccent.copy(alpha = if (isDark) 0.16f else 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (isDark) 0.65f else 0.85f)
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .semantics(mergeDescendants = true) {}
                                        .testTag("np_quality_pill")
                                ) {
                                    Text(
                                        text = qualityBadgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (track.isLossless) FontWeight.SemiBold else FontWeight.Medium,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (track.isLossless) animatedAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 0.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = track.album,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!activeThemeOverrideLabel.isNullOrBlank()) {
                            Surface(
                                color = animatedAccent.copy(alpha = 0.16f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .testTag("np_active_override_pill")
                            ) {
                                Text(
                                    text = activeThemeOverrideLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = animatedAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .liquidGlassSurface(
                                shape = CircleShape,
                                isDark = isDark,
                                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                surfaceAlpha = if (isDark) 0.68f else 0.78f,
                                accentColor = animatedAccent,
                                accentRimAlpha = if (isDark) 0.14f else 0.10f,
                                strokeWidth = 0.75.dp
                            )
                            .clip(CircleShape)
                            .testTag("np_header_actions_capsule")
                    ) {
                        if (onOpenBedsideClock != null) {
                            IconButton(
                                onClick = onOpenBedsideClock,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("np_bedside_clock_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bedtime,
                                    contentDescription = "Open Bedside Clock mode",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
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
                                tint = if (keepScreenOn) animatedAccent else MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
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
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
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
                                    tint = if (showLyrics) animatedAccent else MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(20.dp)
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
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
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
                val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                IconButton(
                    onClick = onExitFullBleed,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                        .studioGlassBorder(shape = CircleShape, isDark = isDark, accentColor = animatedAccent, accentRimAlpha = 0.22f)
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
