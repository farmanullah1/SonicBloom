package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.FilterRecoveryChipsRow
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.liquidGlassSurface
import com.example.ui.viewmodel.LibraryUiState

@Composable
internal fun TracksInlineTopActions(
    onImportAudioFiles: () -> Unit,
    onImportAudioFolder: () -> Unit,
    onRescanLibrary: () -> Unit
) {
    Row {
        IconButton(
            onClick = onImportAudioFiles,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("tracks_import_button")
        ) {
            Icon(
                imageVector = Icons.Filled.AudioFile,
                contentDescription = stringResource(R.string.action_import_audio_files),
                tint = MaterialTheme.colorScheme.secondary
            )
        }
        IconButton(
            onClick = onImportAudioFolder,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("tracks_import_folder_button")
        ) {
            Icon(
                imageVector = Icons.Filled.CreateNewFolder,
                contentDescription = stringResource(R.string.action_import_folder),
                tint = MaterialTheme.colorScheme.secondary
            )
        }
        IconButton(
            onClick = onRescanLibrary,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("tracks_rescan_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = stringResource(R.string.action_rescan_library),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun TracksCompactActionsRow(
    onImportAudioFiles: () -> Unit,
    onImportAudioFolder: () -> Unit,
    onRescanLibrary: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val chipModifier = Modifier
        .height(48.dp)
        .liquidGlassSurface(
            shape = CircleShape,
            isDark = isDark,
            baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
            surfaceAlpha = if (isDark) 0.72f else 0.88f,
            accentColor = MaterialTheme.colorScheme.primary,
            accentRimAlpha = if (isDark) 0.12f else 0.08f
        )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = onImportAudioFiles,
            shape = CircleShape,
            border = null,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = chipModifier.testTag("tracks_import_button")
        ) {
            Icon(
                imageVector = Icons.Filled.AudioFile,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.action_import_audio_files),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
        OutlinedButton(
            onClick = onImportAudioFolder,
            shape = CircleShape,
            border = null,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = chipModifier.testTag("tracks_import_folder_button")
        ) {
            Icon(
                imageVector = Icons.Filled.CreateNewFolder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.action_import_folder),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
        OutlinedButton(
            onClick = onRescanLibrary,
            shape = CircleShape,
            border = null,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = chipModifier.testTag("tracks_rescan_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.action_rescan_library),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TracksEmptyStateSection(
    libraryState: LibraryUiState,
    onClearFilters: () -> Unit,
    onResetMinDuration: () -> Unit,
    onClearExcludedFolders: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onImportAudioFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center
    ) {
        StudioEmptyState(
            icon = {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(if (libraryState.hasActiveTrackFilters) 26.dp else 20.dp)
                )
            },
            title = if (libraryState.hasActiveTrackFilters) {
                stringResource(R.string.empty_search_title)
            } else {
                stringResource(R.string.empty_library_title)
            },
            subtitle = if (libraryState.hasActiveTrackFilters) {
                stringResource(R.string.empty_search_subtitle)
            } else {
                stringResource(R.string.empty_library_subtitle)
            },
            illustrationResId = if (!libraryState.hasActiveTrackFilters) {
                R.drawable.img_empty_library_art
            } else null,
            illustrationContentDescription = if (!libraryState.hasActiveTrackFilters) {
                stringResource(R.string.cd_empty_library_illustration)
            } else null,
            recoveryContent = if (libraryState.minTrackDurationSec > 0 || libraryState.excludedFolders.isNotEmpty()) {
                {
                    FilterRecoveryChipsRow(
                        minTrackDurationSec = libraryState.minTrackDurationSec,
                        excludedFolderCount = libraryState.excludedFolders.size,
                        onResetMinDuration = onResetMinDuration,
                        onClearExcludedFolders = onClearExcludedFolders
                    )
                }
            } else null,
            action = {
                if (libraryState.hasActiveTrackFilters) {
                    OutlinedButton(
                        onClick = onClearFilters,
                        shape = CircleShape,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("tracks_clear_filters_button")
                    ) {
                        Text(stringResource(R.string.action_clear_filters))
                    }
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!libraryState.hasAudioPermission) {
                            Button(
                                onClick = onRequestAudioPermission,
                                shape = CircleShape,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(stringResource(R.string.action_grant_audio_access))
                            }
                        }
                        OutlinedButton(
                            onClick = onImportAudioFiles,
                            shape = CircleShape,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(stringResource(R.string.action_import_audio_files))
                        }
                    }
                }
            }
        )
    }
}
