package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.ListeningInsights
import com.example.ui.util.LibraryInsightsBreakdown
import com.example.ui.util.formatDurationMs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListeningInsightsCard(
    insights: ListeningInsights,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val surfaceBase = MaterialTheme.colorScheme.surfaceContainerLow
    val isDarkSurface = surfaceBase.luminance() < 0.35f
    val cardShape = RoundedCornerShape(22.dp)
    val bgRequest = remember(context) {
        ImageRequest.Builder(context)
            .data(R.drawable.img_smart_mix_studio)
            .crossfade(true)
            .build()
    }
    Surface(
        shape = cardShape,
        color = Color.Transparent,
        shadowElevation = if (isDarkSurface) 4.dp else 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDarkSurface,
                baseColor = surfaceBase,
                surfaceAlpha = if (isDarkSurface) 0.78f else 0.88f,
                accentColor = MaterialTheme.colorScheme.primary,
                accentRimAlpha = if (isDarkSurface) 0.14f else 0.10f
            )
            .clip(cardShape)
            .clickable(onClick = onOpenDetails)
            .testTag("home_insights_card")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isPreview) {
                Image(
                    painter = painterResource(R.drawable.img_smart_mix_studio),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = if (isDarkSurface) 0.24f else 0.42f,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                AsyncImage(
                    model = bgRequest,
                    placeholder = painterResource(R.drawable.img_smart_mix_studio),
                    error = painterResource(R.drawable.img_smart_mix_studio),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = if (isDarkSurface) 0.24f else 0.42f,
                    modifier = Modifier.matchParentSize()
                )
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                surfaceBase.copy(alpha = if (isDarkSurface) 0.94f else 0.92f),
                                surfaceBase.copy(alpha = if (isDarkSurface) 0.84f else 0.78f),
                                surfaceBase.copy(alpha = if (isDarkSurface) 0.48f else 0.36f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.insights_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                    TextButton(
                        onClick = onOpenDetails,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("home_insights_details_button")
                    ) {
                        Text(stringResource(R.string.insights_see_details))
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InsightMiniStat(label = "Plays", value = insights.totalPlays.toString())
                    InsightMiniStat(label = "Listening Time", value = formatDurationMs(insights.totalListeningMs))
                    InsightMiniStat(label = stringResource(R.string.insights_streak_current), value = "${insights.currentStreakDays}d")
                    InsightMiniStat(label = "Top Codec", value = insights.dominantFormat)
                }

                if (insights.formatBreakdown.isNotEmpty()) {
                    val segmentColors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.secondary,
                        MaterialTheme.colorScheme.tertiary,
                        MaterialTheme.colorScheme.outline
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                        ) {
                            insights.formatBreakdown.take(4).forEachIndexed { idx, stat ->
                                val safeFraction = if (stat.fraction.isFinite()) stat.fraction else 0f
                                Box(
                                    modifier = Modifier
                                        .weight(safeFraction.coerceAtLeast(0.05f))
                                        .fillMaxHeight()
                                        .background(segmentColors[idx % segmentColors.size])
                                )
                            }
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            insights.formatBreakdown.take(4).forEachIndexed { idx, stat ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(segmentColors[idx % segmentColors.size]))
                                    Text(
                                        text = "${stat.format} ${stat.trackCount}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                insights.topTracks.firstOrNull()?.let { top ->
                    Text(
                        text = "Most replayed: ${top.title} (${top.playCount}x)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightMiniStat(label: String, value: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ListeningInsightsSheet(
    insights: ListeningInsights,
    onDismiss: () -> Unit,
    onPlayTrack: (AudioTrack) -> Unit,
    breakdown: LibraryInsightsBreakdown? = null,
    onShareRecapCard: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = { WindowInsets.navigationBars }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.insights_title), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            }

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InsightMiniStat("Total Plays", insights.totalPlays.toString())
                InsightMiniStat("Listen Time", formatDurationMs(insights.totalListeningMs))
                InsightMiniStat("Dominant", insights.dominantFormat)
            }

            InsightsStreakBanner(insights)
            if (insights.weeklyBars.isNotEmpty()) InsightsWeeklyBarChart(insights)
            if (insights.heatmapDays.isNotEmpty()) InsightsHeatmapGrid(insights)

            Text(stringResource(R.string.insights_top_tracks), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (insights.topTracks.isEmpty()) {
                Text(
                    text = "Play tracks in your library to build personalized replay rankings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    insights.topTracks.forEachIndexed { index, track ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onPlayTrack(track)
                                    onDismiss()
                                }
                                .testTag("insight_top_track_$index")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("#${index + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(28.dp))
                                TrackArtwork(albumArtUri = track.albumArtUri, size = 40.dp, shape = RoundedCornerShape(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${track.artist} • ${track.playCount} plays",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Play track", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            if (insights.topArtists.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(stringResource(R.string.insights_top_artists), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    insights.topArtists.forEach { stat ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stat.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text("${stat.totalPlays} plays • ${stat.trackCount} tracks", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }

            if (insights.formatBreakdown.isNotEmpty()) InsightsFormatMixSection(insights)

            if (breakdown != null) {
                ListeningInsightsBreakdownSection(breakdown = breakdown, onShareRecapCard = onShareRecapCard)
            }
        }
    }
}
