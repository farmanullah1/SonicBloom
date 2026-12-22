package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.ErrorCause
import com.example.data.model.ErrorLogEntry
import com.example.data.model.ErrorLogExportFormat
import com.example.data.model.ErrorLogFilter
import com.example.data.model.ErrorSeverity
import com.example.data.model.ErrorStatus
import com.example.ui.util.ErrorLogExportCodec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PendingTransferMode { SHARE, SAVE }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ErrorLogSheet(
    allLogsCount: Int,
    filteredLogs: List<ErrorLogEntry>,
    unresolvedCount: Int,
    filter: ErrorLogFilter,
    onQueryChange: (String) -> Unit,
    onToggleSeverity: (ErrorSeverity) -> Unit,
    onToggleStatus: (ErrorStatus) -> Unit,
    onToggleCause: (ErrorCause) -> Unit,
    onClearFilters: () -> Unit,
    onUpdateStatus: (Long, ErrorStatus) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onClearResolved: () -> Unit,
    onClearAll: () -> Unit,
    onShareLogs: (List<ErrorLogEntry>, ErrorLogExportFormat) -> Unit,
    onExportLogs: (List<ErrorLogEntry>, ErrorLogExportFormat) -> Unit,
    onCopyLogs: (List<ErrorLogEntry>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedEntryId by remember { mutableStateOf<Long?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var pendingFormatPrompt by remember { mutableStateOf<Pair<PendingTransferMode, List<ErrorLogEntry>>?>(null) }

    val selectedEntry = remember(selectedEntryId, filteredLogs) {
        selectedEntryId?.let { id -> filteredLogs.find { it.id == id } }
    }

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
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("error_log_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.BugReport,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.error_log_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "$allLogsCount total • Offline • Max 500 / 30 days • Redacted on export",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Surface(
                    color = if (unresolvedCount > 0) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (unresolvedCount > 0) "$unresolvedCount open" else "All Clear",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (unresolvedCount > 0) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            OutlinedTextField(
                value = filter.query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.error_log_search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.query.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_clear_filters))
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("error_log_search_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ErrorSeverity.entries.forEach { sev ->
                        FilterChip(
                            selected = filter.severity == sev,
                            onClick = { onToggleSeverity(sev) },
                            label = { Text(sev.displayName) },
                            modifier = Modifier.testTag("error_filter_severity_${sev.name}")
                        )
                    }
                    ErrorStatus.entries.forEach { status ->
                        FilterChip(
                            selected = filter.status == status,
                            onClick = { onToggleStatus(status) },
                            label = { Text(status.displayName) },
                            modifier = Modifier.testTag("error_filter_status_${status.name}")
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ErrorCause.entries.forEach { cause ->
                        FilterChip(
                            selected = filter.likelyCause == cause,
                            onClick = { onToggleCause(cause) },
                            label = { Text(cause.displayName) },
                            modifier = Modifier.testTag("error_filter_cause_${cause.name}")
                        )
                    }
                    if (filter.hasActiveFilters) {
                        TextButton(
                            onClick = onClearFilters,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("error_filter_clear_button")
                        ) {
                            Text(stringResource(R.string.action_clear_filters))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { pendingFormatPrompt = PendingTransferMode.SHARE to filteredLogs },
                    enabled = filteredLogs.isNotEmpty(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("error_log_share_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.error_log_share))
                }
                OutlinedButton(
                    onClick = { pendingFormatPrompt = PendingTransferMode.SAVE to filteredLogs },
                    enabled = filteredLogs.isNotEmpty(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("error_log_export_button")
                ) {
                    Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.error_log_export))
                }
                OutlinedButton(
                    onClick = { onCopyLogs(filteredLogs) },
                    enabled = filteredLogs.isNotEmpty(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("error_log_copy_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.error_log_copy))
                }
                TextButton(
                    onClick = onClearResolved,
                    enabled = allLogsCount > 0,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("error_log_clear_resolved_button")
                ) {
                    Text(stringResource(R.string.error_log_clear_resolved))
                }
                TextButton(
                    onClick = { showClearAllDialog = true },
                    enabled = allLogsCount > 0,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("error_log_clear_all_button")
                ) {
                    Icon(
                        Icons.Filled.DeleteSweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.error_log_clear_all),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (filteredLogs.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BugReport,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (allLogsCount == 0) {
                                stringResource(R.string.error_log_empty_title)
                            } else {
                                stringResource(R.string.error_log_empty_filtered_title)
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (allLogsCount == 0) {
                                stringResource(R.string.error_log_empty_subtitle)
                            } else {
                                stringResource(R.string.error_log_empty_filtered_subtitle)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp)
                        .weight(1f, fill = false),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredLogs, key = { it.id }) { entry ->
                        ErrorLogItemCard(
                            entry = entry,
                            onClick = { selectedEntryId = entry.id },
                            onCycleStatus = { nextStatus -> onUpdateStatus(entry.id, nextStatus) }
                        )
                    }
                }
            }
        }
    }

    selectedEntry?.let { entry ->
        ErrorLogDetailDialog(
            entry = entry,
            onDismiss = { selectedEntryId = null },
            onSelectStatus = { status -> onUpdateStatus(entry.id, status) },
            onShare = { pendingFormatPrompt = PendingTransferMode.SHARE to listOf(entry) },
            onCopy = { onCopyLogs(listOf(entry)) },
            onDelete = {
                selectedEntryId = null
                onDeleteEntry(entry.id)
            }
        )
    }

    pendingFormatPrompt?.let { (mode, entries) ->
        AlertDialog(
            onDismissRequest = { pendingFormatPrompt = null },
            title = {
                Text(
                    if (mode == PendingTransferMode.SHARE) {
                        "Share Redacted Error Log"
                    } else {
                        "Save Redacted Error Log"
                    }
                )
            },
            text = {
                Text("Choose export format for ${entries.size} entry(s). File paths, URIs, device models, and identifiers stay redacted.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingFormatPrompt = null
                        if (mode == PendingTransferMode.SHARE) {
                            onShareLogs(entries, ErrorLogExportFormat.JSON)
                        } else {
                            onExportLogs(entries, ErrorLogExportFormat.JSON)
                        }
                    },
                    modifier = Modifier.testTag("error_log_format_json_button")
                ) {
                    Text(ErrorLogExportFormat.JSON.displayName)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingFormatPrompt = null
                        if (mode == PendingTransferMode.SHARE) {
                            onShareLogs(entries, ErrorLogExportFormat.TEXT)
                        } else {
                            onExportLogs(entries, ErrorLogExportFormat.TEXT)
                        }
                    },
                    modifier = Modifier.testTag("error_log_format_text_button")
                ) {
                    Text(ErrorLogExportFormat.TEXT.displayName)
                }
            }
        )
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text(stringResource(R.string.error_log_clear_confirm_title)) },
            text = {
                Text(
                    pluralStringResource(
                        R.plurals.error_log_clear_confirm_body,
                        allLogsCount,
                        allLogsCount
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearAllDialog = false
                        onClearAll()
                    },
                    modifier = Modifier.testTag("error_log_clear_confirm_button")
                ) {
                    Text(
                        text = stringResource(R.string.error_log_clear_all),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun ErrorLogItemCard(
    entry: ErrorLogEntry,
    onClick: () -> Unit,
    onCycleStatus: (ErrorStatus) -> Unit
) {
    val (sevContainer, sevOnContainer) = severityBadgeColors(entry.severity)
    val nextStatus = when (entry.status) {
        ErrorStatus.NEW -> ErrorStatus.OPEN
        ErrorStatus.OPEN -> ErrorStatus.RESOLVED
        ErrorStatus.RESOLVED -> ErrorStatus.IGNORED
        ErrorStatus.IGNORED -> ErrorStatus.NEW
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("error_log_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    LogPill(entry.severity.displayName, sevContainer, sevOnContainer)
                    LogPill(
                        entry.likelyCause.displayName,
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onCycleStatus(nextStatus) }
                        .testTag("error_log_status_pill_${entry.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = entry.status.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = "${entry.component} • ${entry.errorType}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatLocalTimestamp(entry.timestampMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${entry.stepsToReproduce.size} step(s)",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ErrorLogDetailDialog(
    entry: ErrorLogEntry,
    onDismiss: () -> Unit,
    onSelectStatus: (ErrorStatus) -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val (sevContainer, sevOnContainer) = severityBadgeColors(entry.severity)
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .testTag("error_log_detail_dialog"),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LogPill(entry.severity.displayName, sevContainer, sevOnContainer)
                    LogPill(
                        entry.likelyCause.displayName,
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Text(
                    text = "${entry.component} • ${entry.errorType}",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = entry.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ErrorStatus.entries.forEach { status ->
                        FilterChip(
                            selected = entry.status == status,
                            onClick = { onSelectStatus(status) },
                            label = { Text(status.displayName) },
                            modifier = Modifier.testTag("error_detail_status_${status.name}")
                        )
                    }
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DetailSection(title = stringResource(R.string.error_log_device_info)) {
                    Text(
                        text = "Time (UTC): ${ErrorLogExportCodec.formatTimestampUtc(entry.timestampMs)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text("App Version: ${entry.appVersion}", style = MaterialTheme.typography.bodySmall)
                    Text("Device Model: ${entry.deviceModel}", style = MaterialTheme.typography.bodySmall)
                    Text("OS Version: ${entry.osVersion}", style = MaterialTheme.typography.bodySmall)
                }

                if (entry.contextSummary.isNotBlank()) {
                    DetailSection(title = stringResource(R.string.error_log_context_title)) {
                        Text(
                            text = entry.contextSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (entry.stepsToReproduce.isNotEmpty()) {
                    DetailSection(title = stringResource(R.string.error_log_steps_title)) {
                        entry.stepsToReproduce.forEachIndexed { idx, step ->
                            Text(
                                text = "${idx + 1}. $step",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (entry.stackTrace.isNotBlank()) {
                    DetailSection(title = stringResource(R.string.error_log_stack_title)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .horizontalScroll(rememberScrollState())
                                .padding(10.dp)
                        ) {
                            Text(
                                text = entry.stackTrace,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                }
            }
        },
        confirmButton = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onShare,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("error_detail_share_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.error_log_share))
                }
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("error_detail_copy_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.error_log_copy))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("error_detail_delete_button")
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("error_detail_close_button")
                ) {
                    Text(stringResource(R.string.action_dismiss))
                }
            }
        }
    )
}

@Composable
private fun DetailSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        content()
    }
}

@Composable
private fun LogPill(label: String, container: Color, onContainer: Color) {
    Surface(
        color = container,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = onContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun severityBadgeColors(severity: ErrorSeverity): Pair<Color, Color> {
    return when (severity) {
        ErrorSeverity.FATAL -> MaterialTheme.colorScheme.error to MaterialTheme.colorScheme.onError
        ErrorSeverity.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        ErrorSeverity.WARNING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    }
}

private fun formatLocalTimestamp(timestampMs: Long): String {
    val fmt = SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault())
    return fmt.format(Date(timestampMs))
}
