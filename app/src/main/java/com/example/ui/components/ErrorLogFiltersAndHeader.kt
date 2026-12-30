package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ErrorCause
import com.example.data.model.ErrorLogEntry
import com.example.data.model.ErrorLogFilter
import com.example.data.model.ErrorSeverity
import com.example.data.model.ErrorStatus

@Composable
internal fun ErrorLogHeaderAndFilters(
    allLogsCount: Int,
    unresolvedCount: Int,
    filter: ErrorLogFilter,
    onQueryChange: (String) -> Unit,
    onToggleSeverity: (ErrorSeverity) -> Unit,
    onToggleStatus: (ErrorStatus) -> Unit,
    onToggleCause: (ErrorCause) -> Unit,
    onClearFilters: () -> Unit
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
            shape = CircleShape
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
        shape = CircleShape,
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
                    shape = CircleShape,
                    label = { Text(sev.displayName) },
                    modifier = Modifier.testTag("error_filter_severity_${sev.name}")
                )
            }
            ErrorStatus.entries.forEach { status ->
                FilterChip(
                    selected = filter.status == status,
                    onClick = { onToggleStatus(status) },
                    shape = CircleShape,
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
                    shape = CircleShape,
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
}

@Composable
internal fun ErrorLogTransferBar(
    allLogsCount: Int,
    hasFilteredLogs: Boolean,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onCopy: () -> Unit,
    onClearResolved: () -> Unit,
    onClearAll: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = onShare,
            enabled = hasFilteredLogs,
            shape = CircleShape,
            modifier = Modifier.heightIn(min = 48.dp).testTag("error_log_share_button")
        ) {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.error_log_share))
        }
        OutlinedButton(
            onClick = onExport,
            enabled = hasFilteredLogs,
            shape = CircleShape,
            modifier = Modifier.heightIn(min = 48.dp).testTag("error_log_export_button")
        ) {
            Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.error_log_export))
        }
        OutlinedButton(
            onClick = onCopy,
            enabled = hasFilteredLogs,
            shape = CircleShape,
            modifier = Modifier.heightIn(min = 48.dp).testTag("error_log_copy_button")
        ) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.error_log_copy))
        }
        TextButton(
            onClick = onClearResolved,
            enabled = allLogsCount > 0,
            modifier = Modifier.heightIn(min = 48.dp).testTag("error_log_clear_resolved_button")
        ) {
            Text(stringResource(R.string.error_log_clear_resolved))
        }
        TextButton(
            onClick = onClearAll,
            enabled = allLogsCount > 0,
            modifier = Modifier.heightIn(min = 48.dp).testTag("error_log_clear_all_button")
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
}

@Composable
internal fun ErrorLogItemCard(
    entry: ErrorLogEntry,
    onClick: () -> Unit,
    onCycleStatus: (ErrorStatus) -> Unit
) {
    val (sevContainer, sevOnContainer) = severityBadgeColors(entry.severity)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardShape = RoundedCornerShape(18.dp)
    val nextStatus = when (entry.status) {
        ErrorStatus.NEW -> ErrorStatus.OPEN
        ErrorStatus.OPEN -> ErrorStatus.RESOLVED
        ErrorStatus.RESOLVED -> ErrorStatus.IGNORED
        ErrorStatus.IGNORED -> ErrorStatus.NEW
    }

    Surface(
        color = Color.Transparent,
        shape = cardShape,
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.74f else 0.90f,
                accentColor = MaterialTheme.colorScheme.primary,
                accentRimAlpha = if (isDark) 0.10f else 0.06f
            )
            .clip(cardShape)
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
                        .clip(CircleShape)
                        .clickable { onCycleStatus(nextStatus) }
                        .testTag("error_log_status_pill_${entry.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = CircleShape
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
