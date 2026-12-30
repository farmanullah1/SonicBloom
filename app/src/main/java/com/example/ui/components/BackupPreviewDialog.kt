package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.BackupPreviewState
import com.example.data.model.BackupPreviewSummary
import java.text.DateFormat
import java.util.Date

/**
 * Two-step backup restore preview dialog with frosted Liquid Glass styling.
 * Shows schema version, export timestamp, and itemized record counts before merging.
 */
@Composable
fun BackupPreviewDialog(
    state: BackupPreviewState,
    onConfirmRestore: () -> Unit,
    onDismiss: () -> Unit
) {
    if (state is BackupPreviewState.Idle) return
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val dialogShape = RoundedCornerShape(24.dp)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = dialogShape,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .liquidGlassSurface(
                    shape = dialogShape,
                    isDark = isDark,
                    baseColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    accentColor = if (state is BackupPreviewState.Error) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                    surfaceAlpha = if (isDark) 0.88f else 0.96f,
                    accentRimAlpha = 0.24f
                )
                .testTag("backup_preview_dialog")
        ) {
            when (state) {
                BackupPreviewState.Idle -> Unit
                BackupPreviewState.Inspecting -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(32.dp))
                        Text(
                            text = "Inspecting backup file...",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Reading schema metadata without modifying your library.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is BackupPreviewState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "Invalid backup file",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("backup_preview_error_text")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("backup_preview_close_button")
                            ) {
                                Text("Close")
                            }
                        }
                    }
                }
                is BackupPreviewState.Ready -> {
                    BackupPreviewReadyContent(
                        summary = state.summary,
                        onConfirmRestore = onConfirmRestore,
                        onDismiss = onDismiss
                    )
                }
            }
        }
    }
}

@Composable
private fun BackupPreviewReadyContent(
    summary: BackupPreviewSummary,
    onConfirmRestore: () -> Unit,
    onDismiss: () -> Unit
) {
    val formattedDate = remember(summary.exportedAtMs) {
        if (summary.exportedAtMs > 0L) {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(summary.exportedAtMs))
        } else {
            "Unknown date"
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(22.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Restore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Preview Backup Restore",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Schema v${summary.schemaVersion} • $formattedDate",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("backup_preview_schema_label")
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BackupCountRow("Playlists", summary.playlistCount)
            BackupCountRow("Liked songs", summary.favoriteCount)
            BackupCountRow("Bookmarks", summary.bookmarkCount)
            BackupCountRow("Tag overrides", summary.overrideCount)
            BackupCountRow("Lyrics entries", summary.lyricsCount)
            BackupCountRow("Ratings & moods", summary.annotationCount)
            BackupCountRow("Smart mixes", summary.smartPlaylistCount)
            if (summary.themePresetCount > 0) BackupCountRow("Theme presets", summary.themePresetCount)
            if (summary.audioMemoryCount > 0) BackupCountRow("Track audio memory", summary.audioMemoryCount)
            if (summary.genreBindingCount > 0) BackupCountRow("Genre EQ bindings", summary.genreBindingCount)
            if (summary.albumTagCount > 0) BackupCountRow("Album mood tags", summary.albumTagCount)
            if (summary.historyTimestampCount > 0) BackupCountRow("Timeline entries", summary.historyTimestampCount)
            if (summary.hasPhase23DspSettings) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Includes soundstage & EQ A/B DSP settings",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Restore safely merges records into your existing library without deleting current playlists or tracks.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("backup_preview_cancel_button")
            ) {
                Text("Cancel")
            }
            Button(
                onClick = onConfirmRestore,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("backup_preview_restore_button")
            ) {
                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Restore")
            }
        }
    }
}

@Composable
private fun BackupCountRow(label: String, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = if (count > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
