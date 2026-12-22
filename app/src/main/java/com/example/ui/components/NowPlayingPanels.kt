package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.CrossfadePreviewState
import com.example.data.model.LyricsAlignment
import com.example.data.model.LyricsStylingConfig
import com.example.data.model.SeekBarStyle
import com.example.data.model.TrackLyrics
import com.example.ui.util.LyricsParser
import com.example.ui.util.formatDurationMs
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LyricsPanel(
    trackLyrics: TrackLyrics?,
    positionMs: Long,
    accentColor: Color,
    onSeekTo: (Long) -> Unit,
    onImportLyricsFile: () -> Unit,
    onClearLyrics: () -> Unit,
    onNudgeOffset: (Int) -> Unit = {},
    onResetOffset: () -> Unit = {},
    modifier: Modifier = Modifier,
    onOpenLyricsStudio: (() -> Unit)? = null,
    lyricsStyling: LyricsStylingConfig = LyricsStylingConfig()
) {
    val listState = rememberLazyListState()
    val lines = trackLyrics?.lines.orEmpty()
    val offsetMs = trackLyrics?.offsetMs ?: 0
    val activeIdx = remember(lines, positionMs, offsetMs) {
        LyricsParser.findActiveLineIndex(lines, positionMs, offsetMs)
    }

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && activeIdx < lines.size) {
            listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("now_playing_lyrics_panel")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.lyrics_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (trackLyrics != null) {
                        Surface(
                            color = accentColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = trackLyrics.sourceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                FlowRow(
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (onOpenLyricsStudio != null) {
                        TextButton(
                            onClick = onOpenLyricsStudio,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("lyrics_sync_studio_button")
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = accentColor
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.lyrics_sync_studio), color = accentColor)
                        }
                    }
                    if (trackLyrics?.sourceLabel == "Imported .lrc" || trackLyrics?.sourceLabel == "Synced Studio") {
                        TextButton(
                            onClick = onClearLyrics,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("lyrics_clear_button")
                        ) {
                            Text("Clear", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(
                        onClick = onImportLyricsFile,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("lyrics_import_button")
                    ) {
                        Icon(
                            Icons.Filled.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = accentColor
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Import .lrc", color = accentColor)
                    }
                }
            }

            if (trackLyrics?.isSynced == true) {
                val offsetSec = offsetMs / 1000f
                val offsetText = String.format(Locale.US, "%+.1fs", offsetSec)
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${stringResource(R.string.lyrics_timing_offset)}: $offsetText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("lyrics_offset_label")
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onNudgeOffset(-500) }
                                .testTag("lyrics_offset_minus"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(50)
                                )
                            ) {
                                Text(
                                    text = "-0.5s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onNudgeOffset(500) }
                                .testTag("lyrics_offset_plus"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(50)
                                )
                            ) {
                                Text(
                                    text = "+0.5s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        if (offsetMs != 0) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onResetOffset)
                                    .testTag("lyrics_offset_reset"),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = accentColor.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.lyrics_offset_reset),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            if (lines.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.lyrics_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.lyrics_empty_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onImportLyricsFile,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("lyrics_empty_import_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.lyrics_import_lrc))
                        }
                        if (onOpenLyricsStudio != null) {
                            FilledTonalButton(
                                onClick = onOpenLyricsStudio,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("lyrics_empty_studio_button")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.lyrics_sync_studio))
                            }
                        }
                    }
                }
            } else {
                val safeFontScale = lyricsStyling.fontScale.takeIf { it.isFinite() }?.coerceIn(0.85f, 1.6f) ?: 1.0f
                val safeSpacingScale = lyricsStyling.lineSpacingScale.takeIf { it.isFinite() }?.coerceIn(1.0f, 1.5f) ?: 1.0f
                val resolvedAlign = when (lyricsStyling.alignment) {
                    LyricsAlignment.LEFT -> TextAlign.Start
                    LyricsAlignment.CENTER -> TextAlign.Center
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy((10f * safeSpacingScale).dp)
                ) {
                    itemsIndexed(lines) { index, line ->
                        val isActive = index == activeIdx
                        val inactiveColor = if (lyricsStyling.fadeInactiveLines) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.56f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val textColor by animateColorAsState(
                            targetValue = if (isActive) accentColor else inactiveColor,
                            animationSpec = tween(220),
                            label = "lyric_line_color"
                        )
                        val seekTarget = LyricsParser.shiftedTimestampMs(line.timestampMs, offsetMs)
                        val baseStyle = if (isActive) {
                            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        } else {
                            MaterialTheme.typography.bodyMedium
                        }
                        val scaledStyle = baseStyle.copy(
                            fontSize = (baseStyle.fontSize.value * safeFontScale).sp,
                            lineHeight = (baseStyle.lineHeight.value * safeFontScale * (0.95f + 0.1f * safeSpacingScale)).sp
                        )
                        Text(
                            text = line.text,
                            style = scaledStyle,
                            color = textColor,
                            textAlign = resolvedAlign,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .then(
                                    if (seekTarget != null) {
                                        Modifier.clickable { onSeekTo(seekTarget) }
                                    } else Modifier
                                )
                                .padding(vertical = 4.dp, horizontal = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UpNextInlinePanel(
    queue: List<AudioTrack>,
    currentIndex: Int,
    isPlaying: Boolean,
    accentColor: Color,
    onJumpToIndex: (Int) -> Unit,
    onOpenFullQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("now_playing_up_next_panel")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${stringResource(R.string.up_next_label)} (${queue.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = onOpenFullQueue,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("up_next_manage_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = accentColor
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit Queue", color = accentColor)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            if (queue.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.empty_queue_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(queue, key = { idx, t -> "${idx}_${t.id}" }) { index, track ->
                        val isCurrent = index == currentIndex
                        Surface(
                            color = if (isCurrent) {
                                accentColor.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onJumpToIndex(index) }
                                .testTag("np_inline_queue_item_$index")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TrackArtwork(
                                    albumArtUri = track.albumArtUri,
                                    size = 40.dp,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isCurrent) accentColor else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${track.artist} • ${formatDurationMs(track.durationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isCurrent) {
                                    PlayingWaveformIndicator(isPlaying = isPlaying, color = accentColor)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InteractiveWaveformBar(
    progress: Float,
    trackKey: String,
    amplitudes: List<Float>,
    loopStartFraction: Float?,
    loopEndFraction: Float?,
    activeColor: Color,
    inactiveColor: Color,
    loopColor: Color,
    onScrubStartOrMove: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit,
    crossfadePreview: CrossfadePreviewState? = null,
    crossfadeColor: Color = MaterialTheme.colorScheme.secondary,
    seekBarStyle: SeekBarStyle = SeekBarStyle.WAVEFORM_BARS
) {
    val haptic = LocalHapticFeedback.current
    val latestStartOrMove by rememberUpdatedState(onScrubStartOrMove)
    val latestEnd by rememberUpdatedState(onScrubEnd)
    val safeProgress = if (progress.isFinite()) progress else 0f
    var latestDragFraction by remember { mutableFloatStateOf(safeProgress) }
    var lastHapticBarIndex by remember(trackKey) { mutableIntStateOf(-1) }
    val barCount = amplitudes.size.coerceAtLeast(1)

    val clampedProgress = safeProgress.coerceIn(0f, 1f)
    val percentPlayed = (clampedProgress * 100f).toInt()

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .height(52.dp)
            .padding(horizontal = 4.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "Audio waveform scrubber, $percentPlayed percent"
                progressBarRangeInfo = ProgressBarRangeInfo(clampedProgress, 0f..1f)
                setProgress { targetValue ->
                    val clamped = targetValue.coerceIn(0f, 1f)
                    latestEnd(clamped)
                    true
                }
            }
            .pointerInput(trackKey) {
                detectTapGestures { offset ->
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    val fraction = (offset.x / width).coerceIn(0f, 1f)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestEnd(fraction)
                }
            }
            .pointerInput(trackKey, barCount) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val fraction = (offset.x / width).coerceIn(0f, 1f)
                        latestDragFraction = fraction
                        lastHapticBarIndex = (fraction * barCount).roundToInt()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestStartOrMove(fraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val fraction = (change.position.x / width).coerceIn(0f, 1f)
                        val prevFraction = latestDragFraction
                        latestDragFraction = fraction
                        val crossedLoopA = loopStartFraction != null &&
                            ((prevFraction < loopStartFraction && fraction >= loopStartFraction) ||
                                (prevFraction > loopStartFraction && fraction <= loopStartFraction))
                        val crossedLoopB = loopEndFraction != null &&
                            ((prevFraction < loopEndFraction && fraction >= loopEndFraction) ||
                                (prevFraction > loopEndFraction && fraction <= loopEndFraction))
                        val currentBarIdx = (fraction * barCount).roundToInt()
                        if (crossedLoopA || crossedLoopB) {
                            lastHapticBarIndex = currentBarIdx
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        } else if (currentBarIdx != lastHapticBarIndex) {
                            lastHapticBarIndex = currentBarIdx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        latestStartOrMove(fraction)
                    },
                    onDragEnd = {
                        lastHapticBarIndex = -1
                        latestEnd(latestDragFraction)
                    },
                    onDragCancel = {
                        lastHapticBarIndex = -1
                        latestEnd(latestDragFraction)
                    }
                )
            }
            .testTag("now_playing_waveform")
    ) {
        if (loopStartFraction != null) {
            val startX = loopStartFraction * size.width
            if (loopEndFraction != null && loopEndFraction > loopStartFraction) {
                val endX = loopEndFraction * size.width
                drawRoundRect(
                    color = loopColor.copy(alpha = 0.16f),
                    topLeft = Offset(startX, 2f),
                    size = Size((endX - startX).coerceAtLeast(4f), size.height - 4f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                drawLine(
                    color = loopColor,
                    start = Offset(endX, 0f),
                    end = Offset(endX, size.height),
                    strokeWidth = 3f
                )
            }
            drawLine(
                color = loopColor,
                start = Offset(startX, 0f),
                end = Offset(startX, size.height),
                strokeWidth = 3f
            )
        }

        val totalBars = amplitudes.size
        val step = size.width / totalBars
        val playheadX = (clampedProgress * size.width).coerceIn(2f, (size.width - 2f).coerceAtLeast(2f))
        val centerY = size.height / 2f

        when (seekBarStyle) {
            SeekBarStyle.WAVEFORM_BARS -> {
                val barWidth = (step * 0.56f).coerceAtLeast(2.5f)
                amplitudes.forEachIndexed { idx, amp ->
                    val fraction = idx.toFloat() / totalBars.toFloat()
                    val safeAmp = if (amp.isFinite()) amp.coerceIn(0.14f, 1.0f) else 0.14f
                    val barHeight = (size.height - 8f) * safeAmp
                    val top = (size.height - barHeight) / 2f
                    drawRoundRect(
                        color = if (fraction <= clampedProgress) activeColor else inactiveColor,
                        topLeft = Offset(idx * step, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }

            SeekBarStyle.MIRROR_WAVE -> {
                val barWidth = (step * 0.54f).coerceAtLeast(2f)
                val halfMax = (size.height - 10f) / 2f
                drawLine(
                    color = inactiveColor.copy(alpha = 0.45f),
                    start = Offset(0f, centerY),
                    end = Offset(size.width, centerY),
                    strokeWidth = 1.5f
                )
                amplitudes.forEachIndexed { idx, amp ->
                    val fraction = idx.toFloat() / totalBars.toFloat()
                    val safeAmp = if (amp.isFinite()) amp.coerceIn(0.14f, 1.0f) else 0.14f
                    val h = (halfMax * safeAmp).coerceAtLeast(3f)
                    val color = if (fraction <= clampedProgress) activeColor else inactiveColor
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(idx * step, centerY - h),
                        size = Size(barWidth, h - 1.5f),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                    drawRoundRect(
                        color = color.copy(alpha = if (fraction <= clampedProgress) 0.55f else 0.35f),
                        topLeft = Offset(idx * step, centerY + 1.5f),
                        size = Size(barWidth, h * 0.65f),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }

            SeekBarStyle.SMOOTH_PROGRESS -> {
                val trackH = 10f
                val top = centerY - trackH / 2f
                drawRoundRect(
                    color = inactiveColor.copy(alpha = 0.55f),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, top),
                    size = Size(playheadX.coerceAtLeast(trackH), trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
                drawCircle(
                    color = activeColor.copy(alpha = 0.25f),
                    radius = 14f,
                    center = Offset(playheadX, centerY)
                )
                drawCircle(
                    color = activeColor,
                    radius = 7f,
                    center = Offset(playheadX, centerY)
                )
            }

            SeekBarStyle.MINIMAL_LINE -> {
                val lineH = 3.5f
                drawRoundRect(
                    color = inactiveColor.copy(alpha = 0.5f),
                    topLeft = Offset(0f, centerY - lineH / 2f),
                    size = Size(size.width, lineH),
                    cornerRadius = CornerRadius(999f, 999f)
                )
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, centerY - lineH / 2f),
                    size = Size(playheadX.coerceAtLeast(lineH), lineH),
                    cornerRadius = CornerRadius(999f, 999f)
                )
                drawCircle(
                    color = activeColor,
                    radius = 5.5f,
                    center = Offset(playheadX, centerY)
                )
            }
        }

        val activeCrossfade = crossfadePreview
        val showCrossfade = activeCrossfade?.isActive == true &&
            activeCrossfade.progress > 0f &&
            activeCrossfade.incomingAmplitudes.isNotEmpty()
        if (showCrossfade) {
            val fadeProgress = activeCrossfade.progress.coerceIn(0f, 1f)
            val incomingBars = activeCrossfade.incomingAmplitudes
            val inStep = size.width / incomingBars.size.coerceAtLeast(1)
            val inBarWidth = (inStep * 0.48f).coerceAtLeast(2f)
            val blendX = fadeProgress * size.width
            drawRoundRect(
                color = crossfadeColor.copy(alpha = 0.08f + 0.06f * fadeProgress),
                topLeft = Offset(0f, 2f),
                size = Size(blendX.coerceAtLeast(2f), size.height - 4f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            incomingBars.forEachIndexed { idx, amp ->
                val x = idx * inStep
                if (x <= blendX) {
                    val safeAmp = if (amp.isFinite()) amp.coerceIn(0.14f, 1.0f) else 0.14f
                    val barHeight = (size.height - 14f) * safeAmp
                    val top = (size.height - barHeight) / 2f
                    val localFade = ((blendX - x) / (size.width * 0.25f).coerceAtLeast(1f)).coerceIn(0.25f, 1f)
                    drawRoundRect(
                        color = crossfadeColor.copy(alpha = 0.55f * fadeProgress * localFade),
                        topLeft = Offset(x + 1f, top),
                        size = Size(inBarWidth, barHeight),
                        cornerRadius = CornerRadius(inBarWidth / 2f, inBarWidth / 2f)
                    )
                }
            }
            drawLine(
                color = crossfadeColor.copy(alpha = 0.85f),
                start = Offset(blendX, 0f),
                end = Offset(blendX, size.height),
                strokeWidth = 2.5f
            )
        }

        if (seekBarStyle == SeekBarStyle.WAVEFORM_BARS || seekBarStyle == SeekBarStyle.MIRROR_WAVE) {
            drawLine(
                color = activeColor.copy(alpha = 0.35f),
                start = Offset(playheadX, 2f),
                end = Offset(playheadX, size.height - 2f),
                strokeWidth = 6f
            )
            drawLine(
                color = activeColor,
                start = Offset(playheadX, 2f),
                end = Offset(playheadX, size.height - 2f),
                strokeWidth = 2.5f
            )
            drawCircle(
                color = activeColor,
                radius = 4.5f,
                center = Offset(playheadX, 4.5f)
            )
        }
    }
}
