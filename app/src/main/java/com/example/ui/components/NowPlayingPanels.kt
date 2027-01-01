package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.LyricsAlignment
import com.example.data.model.LyricsBackdropMode
import com.example.data.model.LyricsHighlightStyle
import com.example.data.model.LyricsStylingConfig
import com.example.data.model.TrackLyrics
import com.example.ui.theme.LocalStudioExt
import com.example.ui.util.LyricsParser
import com.example.ui.util.formatDurationMs
import androidx.compose.foundation.background
import java.util.Locale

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
    lyricsStyling: LyricsStylingConfig = LyricsStylingConfig(),
    onShareLyricQuote: ((String) -> Unit)? = null
) {
    val ext = LocalStudioExt.current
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

    val panelBg = when (ext.lyricsBackdropMode) {
        LyricsBackdropMode.SOLID -> MaterialTheme.colorScheme.surface
        LyricsBackdropMode.GRADIENT -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f)
        LyricsBackdropMode.AURA -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.88f)
        LyricsBackdropMode.BLURRED_ART -> MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    }
    Surface(
        color = panelBg,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("now_playing_lyrics_panel")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!ext.lyricsAutoHideControls || lines.isEmpty()) {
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
                    if (onShareLyricQuote != null && lines.isNotEmpty()) {
                        val shareText = lines.getOrNull(activeIdx)?.text?.takeIf { it.isNotBlank() }
                            ?: lines.firstOrNull { it.text.isNotBlank() }?.text
                        if (!shareText.isNullOrBlank()) {
                            TextButton(
                                onClick = { onShareLyricQuote(shareText) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("lyrics_share_quote_button")
                            ) {
                                Text("Share Quote", color = accentColor)
                            }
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
            }

            if (trackLyrics?.isSynced == true && !ext.lyricsAutoHideControls) {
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
                        val highlightBg = when {
                            !isActive -> Color.Transparent
                            ext.lyricsHighlightStyle == LyricsHighlightStyle.SOFT_FILL -> accentColor.copy(alpha = 0.14f)
                            ext.lyricsHighlightStyle == LyricsHighlightStyle.GLOW && ext.lyricsActiveGlowEnabled -> accentColor.copy(alpha = 0.20f)
                            else -> Color.Transparent
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(highlightBg)
                                .then(
                                    if (seekTarget != null) {
                                        Modifier.clickable { onSeekTo(seekTarget) }
                                    } else Modifier
                                )
                                .padding(vertical = 4.dp, horizontal = 8.dp)
                        ) {
                            Text(
                                text = line.text,
                                style = scaledStyle,
                                color = textColor,
                                textAlign = resolvedAlign,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (isActive && ext.lyricsHighlightStyle == LyricsHighlightStyle.UNDERLINE) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 3.dp)
                                        .fillMaxWidth(0.32f)
                                        .height(2.5.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(accentColor)
                                        .align(
                                            if (resolvedAlign == TextAlign.Center) Alignment.CenterHorizontally
                                            else Alignment.Start
                                        )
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

