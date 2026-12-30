package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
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
import com.example.data.model.HomeSectionConfig
import com.example.data.model.HomeSectionKey
import com.example.data.model.defaultHomeLayout

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeCustomizeDialog(
    layoutConfig: List<HomeSectionConfig>,
    onSaveLayout: (List<HomeSectionConfig>) -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val editable = remember(layoutConfig) {
        mutableStateListOf<HomeSectionConfig>().apply {
            val base = if (layoutConfig.isEmpty()) defaultHomeLayout() else layoutConfig
            addAll(base)
            HomeSectionKey.entries.forEach { key ->
                if (none { it.key == key.name }) {
                    add(HomeSectionConfig(key = key.name, visible = true))
                }
            }
        }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dialogShape = RoundedCornerShape(28.dp)
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = dialogShape,
        modifier = Modifier
            .widthIn(max = 600.dp)
            .liquidGlassSurface(
                shape = dialogShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surface,
                surfaceAlpha = if (isDark) 0.90f else 0.95f,
                accentColor = MaterialTheme.colorScheme.primary,
                accentRimAlpha = 0.16f
            ),
        containerColor = Color.Transparent,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(
                text = stringResource(R.string.home_customize_title),
                modifier = Modifier.testTag("home_customize_dialog")
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                editable.forEachIndexed { idx, item ->
                    val label = HomeSectionKey.entries.find { it.name == item.key }?.displayName ?: item.key
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            enabled = idx > 0,
                            onClick = {
                                val moved = editable.removeAt(idx)
                                editable.add(idx - 1, moved)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_customize_up_${item.key}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ArrowUpward,
                                contentDescription = "Move section up",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            enabled = idx < editable.lastIndex,
                            onClick = {
                                val moved = editable.removeAt(idx)
                                editable.add(idx + 1, moved)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_customize_down_${item.key}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ArrowDownward,
                                contentDescription = "Move section down",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = item.visible,
                            onCheckedChange = { checked ->
                                editable[idx] = item.copy(visible = checked)
                            },
                            modifier = Modifier.testTag("home_customize_switch_${item.key}")
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSaveLayout(editable.toList())
                    onDismiss()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("home_customize_save")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = {
                        onResetDefault()
                        onDismiss()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("home_customize_reset")
                ) {
                    Text(stringResource(R.string.home_customize_reset))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}
