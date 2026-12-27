package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.FilterRecoveryChipsRow
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.liquidGlassSurface

@Composable
internal fun QuickStudioChip(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Surface(
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = CircleShape,
        shadowElevation = if (isDark) 3.dp else 1.dp,
        modifier = Modifier
            .height(48.dp)
            .liquidGlassSurface(
                shape = CircleShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.78f else 0.88f,
                accentColor = accentColor,
                accentRimAlpha = if (isDark) 0.14f else 0.08f,
                strokeWidth = 0.75.dp
            )
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun LibraryAccessCard(
    hasPermission: Boolean,
    minTrackDurationSec: Int,
    excludedFolderCount: Int,
    onGrantAccess: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit = {},
    onResetMinDuration: () -> Unit = {},
    onClearExcludedFolders: () -> Unit = {}
) {
    val hasActiveFilterHidingLibrary = hasPermission && (minTrackDurationSec > 0 || excludedFolderCount > 0)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardShape = RoundedCornerShape(24.dp)
    Surface(
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = cardShape,
        shadowElevation = if (isDark) 4.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.80f else 0.90f,
                accentColor = MaterialTheme.colorScheme.primary,
                accentRimAlpha = if (isDark) 0.14f else 0.10f
            )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudioEmptyState(
                icon = {
                    Icon(
                        imageVector = Icons.Filled.LibraryMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                title = if (!hasPermission) {
                    "Unlock your local MP3 library"
                } else {
                    stringResource(R.string.empty_library_title)
                },
                subtitle = if (hasActiveFilterHidingLibrary) {
                    val reasons = buildList {
                        if (minTrackDurationSec > 0) add(">=${minTrackDurationSec}s")
                        if (excludedFolderCount > 0) add("$excludedFolderCount hidden folders")
                    }.joinToString(", ")
                    stringResource(R.string.home_ambient_filtered_subtitle, reasons)
                } else {
                    stringResource(R.string.empty_library_subtitle)
                },
                illustrationResId = R.drawable.img_empty_library_art,
                illustrationContentDescription = stringResource(R.string.cd_empty_library_illustration),
                recoveryContent = if (minTrackDurationSec > 0 || excludedFolderCount > 0) {
                    {
                        FilterRecoveryChipsRow(
                            minTrackDurationSec = minTrackDurationSec,
                            excludedFolderCount = excludedFolderCount,
                            onResetMinDuration = onResetMinDuration,
                            onClearExcludedFolders = onClearExcludedFolders
                        )
                    }
                } else null,
                modifier = Modifier.padding(0.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!hasPermission) {
                    Button(
                        onClick = onGrantAccess,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("grant_audio_permission_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_grant_audio_access),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = onImportFiles,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("import_audio_files_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_import_audio_files),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            OutlinedButton(
                onClick = onImportFolder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("home_import_folder_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CreateNewFolder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_import_folder),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!hasPermission) {
                TextButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .minimumInteractiveComponentSize()
                        .testTag("open_app_settings_button")
                ) {
                    Text(
                        text = "Permission blocked? Open ${stringResource(R.string.action_open_app_settings)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
