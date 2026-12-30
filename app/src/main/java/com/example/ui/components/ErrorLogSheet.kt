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
            ErrorLogHeaderAndFilters(
                allLogsCount = allLogsCount,
                unresolvedCount = unresolvedCount,
                filter = filter,
                onQueryChange = onQueryChange,
                onToggleSeverity = onToggleSeverity,
                onToggleStatus = onToggleStatus,
                onToggleCause = onToggleCause,
                onClearFilters = onClearFilters
            )

            ErrorLogTransferBar(
                allLogsCount = allLogsCount,
                hasFilteredLogs = filteredLogs.isNotEmpty(),
                onShare = { pendingFormatPrompt = PendingTransferMode.SHARE to filteredLogs },
                onExport = { pendingFormatPrompt = PendingTransferMode.SAVE to filteredLogs },
                onCopy = { onCopyLogs(filteredLogs) },
                onClearResolved = onClearResolved,
                onClearAll = { showClearAllDialog = true }
            )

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

