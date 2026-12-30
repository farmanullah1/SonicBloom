package com.example.ui.components

import android.content.Intent

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.util.FilenameTagSuggestion
import com.example.ui.util.LibraryHealthReport
import com.example.ui.util.LibraryHealthReportFormatter
import com.example.ui.util.TagCasingGroup
import com.example.ui.util.TitleCleanupSuggestion

/**
 * Four-tab library hygiene sheet covering health diagnostics, filename-to-tag batch parsing,
 * artist/album casing consistency merging, and batch title clutter cleanup.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryHealthSheet(
    report: LibraryHealthReport,
    tagSuggestions: List<FilenameTagSuggestion>,
    casingGroups: List<TagCasingGroup>,
    onApplyFilenameSuggestions: (List<FilenameTagSuggestion>) -> Unit,
    onApplyCasingGroup: (TagCasingGroup) -> Unit,
    onApplyAllCasingGroups: (List<TagCasingGroup>) -> Unit,
    onDismiss: () -> Unit,
    titleSuggestions: List<TitleCleanupSuggestion> = emptyList(),
    onApplyTitleCleanups: (List<TitleCleanupSuggestion>) -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Health", "Filename", "Casing", "Titles")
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("library_health_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.HealthAndSafety, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Library Health & Hygiene",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${report.totalIssueCount} check(s) • ${tagSuggestions.size} tag • ${casingGroups.size} case • ${titleSuggestions.size} title",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val context = LocalContext.current
                IconButton(
                    onClick = {
                        val reportText = LibraryHealthReportFormatter.formatText(
                            report = report,
                            tagSuggestions = tagSuggestions,
                            casingGroups = casingGroups,
                            titleSuggestions = titleSuggestions
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "SonicBloom Library Health Report")
                            putExtra(Intent.EXTRA_TEXT, reportText)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(shareIntent, "Share Library Health Report"))
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("health_share_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Share health report",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                        modifier = Modifier.testTag("health_tab_$idx")
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            when (selectedTab) {
                0 -> HealthDiagnosticsList(report)
                1 -> FilenameSuggestionsTab(tagSuggestions, onApplyFilenameSuggestions)
                2 -> CasingMergerTab(casingGroups, onApplyCasingGroup, onApplyAllCasingGroups)
                else -> TitleCleanupTab(titleSuggestions, onApplyTitleCleanups)
            }
        }
    }
}

@Composable
private fun HealthDiagnosticsList(report: LibraryHealthReport) {
    val rows = listOf(
        "Broken / empty URIs" to report.brokenUriTracks.size,
        "Zero-byte audio files" to report.zeroByteTracks.size,
        "Missing Artist tag" to report.missingArtistTracks.size,
        "Missing Album tag" to report.missingAlbumTracks.size,
        "Missing Genre tag" to report.missingGenreTracks.size,
        "Missing Year tag" to report.missingYearTracks.size,
        "Missing Cover Art" to report.missingArtTracks.size
    )
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 320.dp)
            .testTag("health_diagnostics_list"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(rows) { (label, count) ->
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            val cardShape = RoundedCornerShape(14.dp)
            Surface(
                color = Color.Transparent,
                shape = cardShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = cardShape,
                        isDark = isDark,
                        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        surfaceAlpha = if (isDark) 0.56f else 0.80f,
                        accentColor = MaterialTheme.colorScheme.primary,
                        accentRimAlpha = if (count > 0) 0.16f else 0.08f
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (count > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun FilenameSuggestionsTab(
    suggestions: List<FilenameTagSuggestion>,
    onApplyAll: (List<FilenameTagSuggestion>) -> Unit
) {
    if (suggestions.isEmpty()) {
        StudioEmptyState(
            icon = { Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = "All track names look clean",
            subtitle = "No untagged filename patterns like \"01 - Artist - Title\" were detected."
        )
        return
    }
    Button(
        onClick = { onApplyAll(suggestions) },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("health_apply_filename_tags_button")
    ) {
        Text("Apply All ${suggestions.size} Parsed Tag(s)")
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(suggestions, key = { it.track.id }) { item ->
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            val cardShape = RoundedCornerShape(14.dp)
            Surface(
                color = Color.Transparent,
                shape = cardShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = cardShape,
                        isDark = isDark,
                        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        surfaceAlpha = if (isDark) 0.56f else 0.80f,
                        accentColor = MaterialTheme.colorScheme.primary,
                        accentRimAlpha = 0.12f
                    )
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.track.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "-> ${item.suggestedArtist.ifBlank { "Unknown" }} • ${item.suggestedTitle}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CasingMergerTab(
    groups: List<TagCasingGroup>,
    onApplyGroup: (TagCasingGroup) -> Unit,
    onApplyAll: (List<TagCasingGroup>) -> Unit
) {
    if (groups.isEmpty()) {
        StudioEmptyState(
            icon = { Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = "Consistent artist & album casing",
            subtitle = "No mismatched capitalization or extra spacing variants found."
        )
        return
    }
    Button(
        onClick = { onApplyAll(groups) },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("health_apply_all_casing_button")
    ) {
        Text("Merge All ${groups.size} Casing Group(s)")
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(groups, key = { "${it.field.name}:${it.canonicalValue.lowercase()}" }) { group ->
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            val cardShape = RoundedCornerShape(14.dp)
            Surface(
                color = Color.Transparent,
                shape = cardShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = cardShape,
                        isDark = isDark,
                        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        surfaceAlpha = if (isDark) 0.56f else 0.80f,
                        accentColor = MaterialTheme.colorScheme.primary,
                        accentRimAlpha = 0.12f
                    )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${group.field.label}: ${group.canonicalValue}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Merges: ${group.variants.joinToString(", ")} (${group.affectedTracks.size} track(s))",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { onApplyGroup(group) },
                        modifier = Modifier.testTag("casing_merge_${group.canonicalValue.lowercase().replace(' ', '_')}")
                    ) {
                        Text("Merge", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun TitleCleanupTab(
    suggestions: List<TitleCleanupSuggestion>,
    onApplyAll: (List<TitleCleanupSuggestion>) -> Unit
) {
    if (suggestions.isEmpty()) {
        StudioEmptyState(
            icon = { Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = "All track titles look clean",
            subtitle = "No clutter tags like [320kbps], (Official Audio), or leading track numbers detected."
        )
        return
    }
    Button(
        onClick = { onApplyAll(suggestions) },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("health_apply_title_cleanup_button")
    ) {
        Text("Clean All ${suggestions.size} Title(s)")
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(suggestions, key = { it.track.id }) { item ->
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            val cardShape = RoundedCornerShape(14.dp)
            Surface(
                color = Color.Transparent,
                shape = cardShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = cardShape,
                        isDark = isDark,
                        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        surfaceAlpha = if (isDark) 0.56f else 0.80f,
                        accentColor = MaterialTheme.colorScheme.primary,
                        accentRimAlpha = 0.12f
                    )
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.originalTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "-> ${item.cleanedTitle}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.removedTags.isNotEmpty()) {
                        Text(
                            text = "Removed: ${item.removedTags.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

