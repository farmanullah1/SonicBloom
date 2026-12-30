package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationImportant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BackupDiffSummary

/**
 * Backup reminder badge and expandable export diff summary shown inside
 * the Settings Library Backup & Restore card.
 */
@Composable
fun BackupReminderDiffStrip(
    diff: BackupDiffSummary,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val badgeBg = if (diff.isReminderRecommended) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
    }
    val badgeFg = if (diff.isReminderRecommended) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    val badgeText = when {
        diff.isFirstBackup && diff.isReminderRecommended -> "Backup recommended (${diff.totalDelta} items)"
        diff.isFirstBackup -> "No backup yet"
        diff.totalDelta == 0 && !diff.isReminderRecommended -> "Up to date"
        diff.totalDelta > 0 -> "${diff.totalDelta} change${if (diff.totalDelta == 1) "" else "s"} since last backup"
        else -> "${diff.ageDays}d old — backup due"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = badgeBg,
            shape = CircleShape,
            border = BorderStroke(
                1.dp,
                if (diff.isReminderRecommended) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable(enabled = diff.changedLines.isNotEmpty()) { expanded = !expanded }
                .testTag("settings_backup_reminder_badge")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (diff.isReminderRecommended) Icons.Filled.NotificationImportant else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = badgeFg
                )
                if (diff.changedLines.isNotEmpty()) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Hide backup changes" else "Show backup changes",
                        tint = badgeFg,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = expanded && diff.changedLines.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_backup_diff_summary")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (diff.isFirstBackup) "Included in your first export:" else "Changes since last backup:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    diff.changedLines.forEach { line ->
                        val sign = if (!diff.isFirstBackup && line.delta > 0) "+" else ""
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(line.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                text = "$sign${line.delta} (${line.currentCount})",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
