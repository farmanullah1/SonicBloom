package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SavedAbLoop
import com.example.ui.util.formatDurationMs

/**
 * Sheet for managing multiple named A-B loop presets per track (musicians, transcribers, mixes).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedAbLoopsSheet(
    trackTitle: String,
    activeLoopStartMs: Long?,
    activeLoopEndMs: Long?,
    savedLoops: List<SavedAbLoop>,
    onSaveActiveLoop: (String) -> Unit,
    onApplyLoop: (SavedAbLoop) -> Unit,
    onDeleteLoop: (String) -> Unit,
    onDismiss: () -> Unit,
    onNudgeStart: ((Long) -> Unit)? = null,
    onNudgeEnd: ((Long) -> Unit)? = null
) {
    var labelInput by remember { mutableStateOf("") }
    val canSaveActive = activeLoopStartMs != null && activeLoopEndMs != null && activeLoopEndMs > activeLoopStartMs
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = sheetShape,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = { WindowInsets.navigationBars }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .liquidGlassSurface(
                    shape = sheetShape,
                    isDark = isDark,
                    baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    surfaceAlpha = if (isDark) 0.88f else 0.95f,
                    accentColor = MaterialTheme.colorScheme.primary,
                    accentRimAlpha = 0.16f
                )
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 24.dp)
                .testTag("saved_ab_loops_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Saved A–B Loops",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = trackTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (canSaveActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = labelInput,
                        onValueChange = { labelInput = it.take(40) },
                        placeholder = { Text("Loop name (e.g. Guitar solo)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ab_loop_label_input")
                    )
                    Button(
                        onClick = {
                            onSaveActiveLoop(labelInput.trim().ifBlank { "Loop ${savedLoops.size + 1}" })
                            labelInput = ""
                        },
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("ab_loop_save_button")
                    ) {
                        Text("Save", maxLines = 1)
                    }
                }
                Text(
                    text = "Active range: ${formatDurationMs(activeLoopStartMs!!)} – ${formatDurationMs(activeLoopEndMs!!)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
                if (onNudgeStart != null || onNudgeEnd != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (onNudgeStart != null) {
                            androidx.compose.material3.OutlinedButton(
                                onClick = { onNudgeStart(-500L) },
                                modifier = Modifier.weight(1f).testTag("ab_nudge_a_minus")
                            ) { Text("A -0.5s", maxLines = 1) }
                            androidx.compose.material3.OutlinedButton(
                                onClick = { onNudgeStart(500L) },
                                modifier = Modifier.weight(1f).testTag("ab_nudge_a_plus")
                            ) { Text("A +0.5s", maxLines = 1) }
                        }
                        if (onNudgeEnd != null) {
                            androidx.compose.material3.OutlinedButton(
                                onClick = { onNudgeEnd(-500L) },
                                modifier = Modifier.weight(1f).testTag("ab_nudge_b_minus")
                            ) { Text("B -0.5s", maxLines = 1) }
                            androidx.compose.material3.OutlinedButton(
                                onClick = { onNudgeEnd(500L) },
                                modifier = Modifier.weight(1f).testTag("ab_nudge_b_plus")
                            ) { Text("B +0.5s", maxLines = 1) }
                        }
                    }
                }
            } else {
                Text(
                    text = "Set an A–B loop on Now Playing to save it as a named preset.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            if (savedLoops.isEmpty()) {
                StudioEmptyState(
                    icon = { Icon(Icons.Filled.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    title = "No saved loops yet",
                    subtitle = "Save sections to jump back for practice or remix study."
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 80.dp, max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(savedLoops, key = { it.id }) { loop ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onApplyLoop(loop)
                                    onDismiss()
                                }
                                .testTag("ab_loop_row_${loop.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = loop.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${formatDurationMs(loop.startMs)} – ${formatDurationMs(loop.endMs)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = { onDeleteLoop(loop.id) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("ab_loop_delete_${loop.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete saved loop",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
