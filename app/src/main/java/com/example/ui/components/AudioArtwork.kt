package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import android.graphics.Bitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.dynamicRangeBadgeLabel
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.util.formatDurationMs

@Composable
fun TrackArtwork(
    albumArtUri: String?,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    shape: Shape = RoundedCornerShape(12.dp),
    contentDescription: String = stringResource(R.string.cd_album_art)
) {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(1) }
    val imageRequest = androidx.compose.runtime.remember(context, albumArtUri, sizePx) {
        ImageRequest.Builder(context)
            .data(albumArtUri)
            .size(sizePx, sizePx)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .crossfade(true)
            .build()
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f), shape)
    ) {
        AsyncImage(
            model = imageRequest,
            placeholder = painterResource(R.drawable.img_vinyl_bloom_art),
            error = painterResource(R.drawable.img_vinyl_bloom_art),
            fallback = painterResource(R.drawable.img_vinyl_bloom_art),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun PlayingWaveformIndicator(
    isPlaying: Boolean,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = LocalReduceMotion.current
) {
    val heights = if (reduceMotion || !isPlaying) {
        if (isPlaying) listOf(0.55f, 0.85f, 0.45f) else listOf(0.35f, 0.55f, 0.30f)
    } else {
        val transition = rememberInfiniteTransition(label = "eq_bars")
        val bar1 by transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(420, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar1"
        )
        val bar2 by transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 0.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(360, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar2"
        )
        val bar3 by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar3"
        )
        listOf(bar1, bar2, bar3)
    }

    Canvas(modifier = modifier.size(18.dp)) {
        val barWidth = size.width / 5f
        val gap = barWidth
        heights.forEachIndexed { idx, fraction ->
            val h = size.height * fraction
            val left = idx * (barWidth + gap)
            val top = size.height - h
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TrackRowItem(
    track: AudioTrack,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    onSwipeQueueNext: (() -> Unit)? = null,
    onSwipeSecondaryAction: (() -> Unit)? = null,
    swipeSecondaryIsRemove: Boolean = false,
    showTrackNumberBadge: Boolean = false,
    dragHandle: (@Composable () -> Unit)? = null,
    onInspectSignalChain: ((AudioTrack) -> Unit)? = null
) {
    val latestSwipeQueue by rememberUpdatedState(onSwipeQueueNext)
    val latestSwipeSecondary by rememberUpdatedState(onSwipeSecondaryAction)

    val rowCard: @Composable () -> Unit = {
        val isDarkRow = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val targetContainer = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDarkRow) 0.45f else 0.58f)
            isCurrentTrack -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDarkRow) 0.30f else 0.44f)
            else -> if (isDarkRow) MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f) else Color.Transparent
        }
        val targetBorder = when {
            isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            isCurrentTrack -> MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkRow) 0.24f else 0.38f)
        }
        val containerColor by animateColorAsState(targetContainer, tween(200), label = "row_bg")
        val borderColor by animateColorAsState(targetBorder, tween(200), label = "row_border")

        val custom = com.example.ui.theme.LocalCustomizations.current
        val cardDensity = com.example.ui.theme.LocalHomeCardDensity.current
        val rowOuterVerticalPad = when {
            custom.trackRowLayoutStyle == com.example.data.model.TrackRowLayoutStyle.COMPACT -> 1.5.dp
            cardDensity == com.example.data.model.HomeCardDensity.COMFORTABLE -> 5.dp
            cardDensity == com.example.data.model.HomeCardDensity.BALANCED -> 3.dp
            else -> 2.dp
        }
        val rowInnerVerticalPad = when {
            custom.trackRowLayoutStyle == com.example.data.model.TrackRowLayoutStyle.COMPACT -> 4.dp
            custom.trackRowLayoutStyle == com.example.data.model.TrackRowLayoutStyle.ART_FORWARD -> 10.dp
            cardDensity == com.example.data.model.HomeCardDensity.COMFORTABLE -> 11.dp
            cardDensity == com.example.data.model.HomeCardDensity.BALANCED -> 8.dp
            else -> 5.dp
        }
        val rowArtSize = when {
            custom.trackRowLayoutStyle == com.example.data.model.TrackRowLayoutStyle.ART_FORWARD -> 58.dp
            custom.trackRowLayoutStyle == com.example.data.model.TrackRowLayoutStyle.COMPACT -> 38.dp
            cardDensity == com.example.data.model.HomeCardDensity.COMFORTABLE -> 54.dp
            cardDensity == com.example.data.model.HomeCardDensity.BALANCED -> 48.dp
            else -> 40.dp
        }
        val rowShape = RoundedCornerShape((18f * custom.cornerScale).dp)

        Surface(
            color = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = rowShape,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = rowOuterVerticalPad)
                .border(if (isCurrentTrack || isSelected) 1.dp else 0.75.dp, borderColor, rowShape)
                .clip(rowShape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongPress
                )
                .testTag("track_row_${track.id}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = rowInnerVerticalPad, bottom = rowInnerVerticalPad),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectionMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                        contentDescription = if (isSelected) "Selected" else "Not selected",
                        tint = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(22.dp)
                    )
                }

                Box(contentAlignment = Alignment.Center) {
                    TrackArtwork(
                        albumArtUri = track.albumArtUri,
                        size = rowArtSize,
                        shape = RoundedCornerShape(if (rowArtSize <= 42.dp) 10.dp else 12.dp),
                        modifier = if (isCurrentTrack && !selectionMode) {
                            Modifier.border(
                                1.5.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                                RoundedCornerShape(if (rowArtSize <= 42.dp) 10.dp else 12.dp)
                            )
                        } else Modifier
                    )
                    if (isCurrentTrack && !selectionMode) {
                        Box(
                            modifier = Modifier
                                .size(rowArtSize)
                                .clip(RoundedCornerShape(if (rowArtSize <= 42.dp) 10.dp else 12.dp))
                                .background(Color.Black.copy(alpha = 0.56f)),
                            contentAlignment = Alignment.Center
                        ) {
                            PlayingWaveformIndicator(
                                isPlaying = isPlaying,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (isCurrentTrack) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (showTrackNumberBadge) {
                            track.trackAndDiscBadge?.let { badge ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (com.example.data.model.TrackRowBadgeKey.DURATION.name in custom.visibleTrackRowBadges) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                            Text(
                                text = formatDurationMs(track.durationMs),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (com.example.data.model.TrackRowBadgeKey.CODEC.name in custom.visibleTrackRowBadges) {
                            val badgeLabel = remember(track.id, track.mimeType, track.bitrateKbps, track.replayGainDb) {
                                val dr = track.dynamicRangeBadgeLabel()
                                if (dr != null) "${track.codecShortName}·$dr" else track.codecShortName
                            }
                            if (onInspectSignalChain != null) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onInspectSignalChain(track) }
                                        .testTag("track_format_badge_${track.id}")
                                ) {
                                    Surface(
                                        color = if (track.isLossless) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHighest
                                        },
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = badgeLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = if (track.isLossless) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    color = if (track.isLossless) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.testTag("track_format_badge_${track.id}")
                                ) {
                                    Text(
                                        text = badgeLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = if (track.isLossless) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        if (track.rating > 0 && com.example.data.model.TrackRowBadgeKey.RATING.name in custom.visibleTrackRowBadges) {
                            Text(
                                text = "★${track.rating}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                        if (track.playCount > 0 && com.example.data.model.TrackRowBadgeKey.PLAY_COUNT.name in custom.visibleTrackRowBadges) {
                            Text(
                                text = "${track.playCount}×",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    val firstMood = track.moodTags.firstOrNull()
                    if (firstMood != null &&
                        custom.trackRowLayoutStyle != com.example.data.model.TrackRowLayoutStyle.COMPACT &&
                        com.example.data.model.TrackRowBadgeKey.MOOD.name in custom.visibleTrackRowBadges
                    ) {
                        Text(
                            text = firstMood,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (dragHandle != null && !selectionMode) {
                    dragHandle()
                }

                if (!selectionMode) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("favorite_button_${track.id}")
                    ) {
                        Icon(
                            imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = stringResource(R.string.cd_favorite),
                            tint = if (track.isFavorite) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    IconButton(
                        onClick = onMoreClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("more_button_${track.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    val haptics = LocalHapticFeedback.current
    val customSwipe = com.example.ui.theme.LocalCustomizations.current
    val allowRightSwipe = onSwipeQueueNext != null && customSwipe.trackRowSwipeRightAction != com.example.data.model.TrackRowSwipeAction.OFF
    val allowLeftSwipe = onSwipeSecondaryAction != null && customSwipe.trackRowSwipeLeftAction != com.example.data.model.TrackRowSwipeAction.OFF
    val swipeEnabled = !selectionMode && (allowRightSwipe || allowLeftSwipe)
    if (!swipeEnabled) {
        rowCard()
    } else {
        var lastHapticTarget by remember { mutableStateOf(SwipeToDismissBoxValue.Settled) }
        val dismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                when (value) {
                    SwipeToDismissBoxValue.StartToEnd -> {
                        com.example.ui.theme.performStudioHaptic(haptics, customSwipe.hapticStrength, com.example.ui.theme.StudioHapticKind.STRONG)
                        latestSwipeQueue?.invoke()
                    }
                    SwipeToDismissBoxValue.EndToStart -> {
                        com.example.ui.theme.performStudioHaptic(haptics, customSwipe.hapticStrength, com.example.ui.theme.StudioHapticKind.STRONG)
                        latestSwipeSecondary?.invoke()
                    }
                    SwipeToDismissBoxValue.Settled -> Unit
                }
                false
            }
        )

        LaunchedEffect(dismissState.targetValue) {
            val target = dismissState.targetValue
            if (target != SwipeToDismissBoxValue.Settled && target != lastHapticTarget) {
                com.example.ui.theme.performStudioHaptic(haptics, customSwipe.hapticStrength, com.example.ui.theme.StudioHapticKind.LIGHT_TICK)
            }
            lastHapticTarget = target
        }

        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromStartToEnd = allowRightSwipe,
            enableDismissFromEndToStart = allowLeftSwipe,
            backgroundContent = {
                val direction = dismissState.dismissDirection
                val isStart = direction == SwipeToDismissBoxValue.StartToEnd
                val bgColor = when {
                    isStart -> MaterialTheme.colorScheme.secondaryContainer
                    swipeSecondaryIsRemove -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.primaryContainer
                }
                val contentColor = when {
                    isStart -> MaterialTheme.colorScheme.onSecondaryContainer
                    swipeSecondaryIsRemove -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(bgColor)
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = if (isStart) Arrangement.Start else Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isStart) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                            contentDescription = null,
                            tint = contentColor
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_swipe_queue),
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor
                        )
                    } else if (direction == SwipeToDismissBoxValue.EndToStart) {
                        Text(
                            text = if (swipeSecondaryIsRemove) {
                                stringResource(R.string.action_swipe_remove)
                            } else {
                                stringResource(R.string.action_swipe_like)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = if (swipeSecondaryIsRemove) {
                                Icons.Filled.DeleteOutline
                            } else {
                                Icons.Filled.Favorite
                            },
                            contentDescription = null,
                            tint = contentColor
                        )
                    }
                }
            },
            content = { rowCard() }
        )
    }
}
