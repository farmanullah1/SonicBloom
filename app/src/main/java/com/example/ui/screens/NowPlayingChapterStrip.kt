package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.TrackBookmark
import com.example.data.model.resolveActiveChapter
import com.example.ui.components.liquidGlassSurface
import com.example.ui.util.ChapterNavigator
import com.example.ui.util.formatDurationMs

@Composable
internal fun NowPlayingChapterStrip(
    bookmarks: List<TrackBookmark>,
    positionMs: Long,
    accentColor: Color,
    outlineColor: Color,
    onSeekTo: (Long) -> Unit,
    onOpenBookmarks: () -> Unit,
    modifier: Modifier = Modifier,
    durationMs: Long = 0L
) {
    if (bookmarks.isEmpty()) return
    val sorted = remember(bookmarks) {
        bookmarks.sortedBy { it.positionMs }
    }
    val activeIdx = ChapterNavigator.activeChapterIndex(sorted, positionMs)
    val activeBookmark = if (activeIdx >= 0) sorted[activeIdx] else null
    val prevTarget = ChapterNavigator.previousChapterTargetMs(sorted, positionMs)
    val nextTarget = ChapterNavigator.nextChapterTargetMs(sorted, positionMs)
    val chapterState = remember(durationMs, positionMs, sorted) {
        if (durationMs > 0L) resolveActiveChapter(durationMs, positionMs, sorted) else null
    }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val stripShape = RoundedCornerShape(16.dp)

    Surface(
        color = Color.Transparent,
        shape = stripShape,
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = stripShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.54f else 0.78f,
                accentColor = accentColor
            )
            .testTag("np_chapter_strip")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { prevTarget?.let(onSeekTo) },
                    enabled = prevTarget != null,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("np_chapter_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous chapter",
                        tint = if (prevTarget != null) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenBookmarks)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("np_chapter_active_label")
                ) {
                    val label = activeBookmark?.label?.ifBlank { "Chapter ${activeIdx + 1}" } ?: "Intro"
                    val indexBadge = if (activeIdx >= 0) "${activeIdx + 1}/${sorted.size}" else "0/${sorted.size}"
                    val timeDetail = chapterState?.let {
                        "$indexBadge • -${formatDurationMs(it.remainingInChapterMs)}"
                    } ?: "$indexBadge • ${formatDurationMs(activeBookmark?.positionMs ?: 0L)}"
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = timeDetail,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = accentColor,
                        maxLines = 1
                    )
                }

                IconButton(
                    onClick = { nextTarget?.let(onSeekTo) },
                    enabled = nextTarget != null,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("np_chapter_next_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next chapter",
                        tint = if (nextTarget != null) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
            }
            if (chapterState != null) {
                LinearProgressIndicator(
                    progress = { chapterState.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .testTag("np_chapter_progress_bar"),
                    color = accentColor,
                    trackColor = outlineColor.copy(alpha = 0.35f),
                    strokeCap = StrokeCap.Round
                )
            }
        }
    }
}
