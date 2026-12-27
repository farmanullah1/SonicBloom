package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.SeekBarStyle
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePresetBundle
import com.example.ui.theme.accentPreviewColor
import com.example.ui.theme.fontPairForPreset
import com.example.ui.viewmodel.LibraryUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsThemePresetsCard(
    libraryState: LibraryUiState,
    onApplyPreset: (ThemePresetBundle) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onExportPresetJson: () -> Unit,
    onImportPresetJson: () -> Unit,
    onResetDefaults: () -> Unit,
    onSharePresetJson: (ThemePresetBundle) -> Unit = {}
) {
    var showSaveDialog by remember { mutableStateOf(false) }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .studioGlassBorder(shape = RoundedCornerShape(16.dp), isDark = isDark)
            .testTag("settings_theme_presets_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.settings_theme_presets_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.settings_theme_presets_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemePresetBundle.builtInPresets.forEach { preset ->
                    ThemePresetChipCard(
                        preset = preset,
                        onApply = { onApplyPreset(preset) },
                        onDelete = null
                    )
                }
                libraryState.customThemePresets.forEach { preset ->
                    ThemePresetChipCard(
                        preset = preset,
                        onApply = { onApplyPreset(preset) },
                        onDelete = { onDeleteCustomPreset(preset.name) }
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { showSaveDialog = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("theme_preset_save_button")
                ) {
                    Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.theme_preset_save))
                }
                OutlinedButton(
                    onClick = onExportPresetJson,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("theme_preset_export_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.theme_preset_export))
                }
                OutlinedButton(
                    onClick = onImportPresetJson,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("theme_preset_import_button")
                ) {
                    Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.theme_preset_import))
                }
                OutlinedButton(
                    onClick = { onSharePresetJson(libraryState.toThemePresetBundle("SonicBloom Theme")) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("theme_preset_share_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }
                TextButton(
                    onClick = onResetDefaults,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("theme_preset_reset_button")
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.theme_preset_reset))
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveThemePresetDialog(
            onDismiss = { showSaveDialog = false },
            onSave = { name ->
                onSaveCustomPreset(name)
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun ThemePresetChipCard(
    preset: ThemePresetBundle,
    onApply: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val isLight = preset.themeMode == ThemeMode.LIGHT
    val swatchBg = when {
        isLight -> Color(0xFFF6F4EF)
        preset.amoledBlackEnabled -> Color.Black
        else -> Color(0xFF141822)
    }
    val swatchSurface = when {
        isLight -> Color(0xFFE8E3D9)
        preset.amoledBlackEnabled -> Color(0xFF101318)
        else -> Color(0xFF202636)
    }
    val swatchText = if (isLight) Color(0xFF1A1C20) else Color(0xFFF2F4F8)
    val accent = com.example.ui.util.ThemeColorMath.parseComposeColorOrNull(preset.customPrimaryHex)
        ?: accentPreviewColor(preset.studioAccentPreset)
    val (displayFamily, _, _) = remember(preset.appFontPreset) { fontPairForPreset(preset.appFontPreset) }
    val isDarkHost = MaterialTheme.colorScheme.background.luminance() < 0.5f

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .studioGlassBorder(
                shape = RoundedCornerShape(14.dp),
                isDark = isDarkHost,
                accentColor = accent,
                accentRimAlpha = 0.16f
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onApply)
            .testTag("theme_preset_card_${preset.name.lowercase().replace(' ', '_')}")
    ) {
        Column(
            modifier = Modifier
                .width(142.dp)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Live miniature preview strip driven by ThemePresetBundle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(swatchBg)
                    .border(
                        1.dp,
                        if (isLight) Color.Black.copy(alpha = 0.12f) else accent.copy(alpha = 0.28f),
                        RoundedCornerShape(9.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.26f), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.18f),
                            radius = size.maxDimension * 0.72f
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.18f),
                        radius = size.maxDimension * 0.72f
                    )
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Aa",
                            fontFamily = displayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = swatchText,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 18.dp, height = 6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(accent)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                    ) {
                        val playedFrac = 0.56f
                        when (preset.seekBarStyle) {
                            SeekBarStyle.WAVEFORM_BARS -> {
                                val heights = listOf(0.4f, 0.7f, 0.9f, 0.55f, 0.85f, 0.6f, 0.95f, 0.5f, 0.75f, 0.45f)
                                val slot = size.width / heights.size
                                val bw = (slot * 0.55f).coerceAtLeast(2f)
                                heights.forEachIndexed { idx, h ->
                                    val bh = size.height * h
                                    drawRoundRect(
                                        color = if (idx / heights.size.toFloat() <= playedFrac) accent else swatchSurface,
                                        topLeft = Offset(idx * slot, (size.height - bh) / 2f),
                                        size = Size(bw, bh),
                                        cornerRadius = CornerRadius(bw / 2f, bw / 2f)
                                    )
                                }
                            }
                            SeekBarStyle.MIRROR_WAVE -> {
                                val heights = listOf(0.35f, 0.75f, 0.95f, 0.5f, 0.85f, 0.6f, 0.9f, 0.45f, 0.7f, 0.4f)
                                val slot = size.width / heights.size
                                val bw = (slot * 0.52f).coerceAtLeast(2f)
                                val cy = size.height / 2f
                                heights.forEachIndexed { idx, h ->
                                    val bh = (size.height * 0.48f * h).coerceAtLeast(1.5f)
                                    val c = if (idx / heights.size.toFloat() <= playedFrac) accent else swatchSurface
                                    drawRoundRect(c, Offset(idx * slot, cy - bh), Size(bw, bh), CornerRadius(bw / 2f, bw / 2f))
                                    drawRoundRect(c.copy(alpha = 0.5f), Offset(idx * slot, cy + 1f), Size(bw, bh * 0.65f), CornerRadius(bw / 2f, bw / 2f))
                                }
                            }
                            SeekBarStyle.SMOOTH_PROGRESS -> {
                                val h = 4f
                                val top = (size.height - h) / 2f
                                drawRoundRect(swatchSurface, Offset(0f, top), Size(size.width, h), CornerRadius(h, h))
                                drawRoundRect(accent, Offset(0f, top), Size(size.width * playedFrac, h), CornerRadius(h, h))
                                drawCircle(accent, radius = 3.5f, center = Offset(size.width * playedFrac, size.height / 2f))
                            }
                            SeekBarStyle.MINIMAL_LINE -> {
                                val h = 2f
                                val top = (size.height - h) / 2f
                                drawRoundRect(swatchSurface, Offset(0f, top), Size(size.width, h), CornerRadius(h, h))
                                drawRoundRect(accent, Offset(0f, top), Size(size.width * playedFrac, h), CornerRadius(h, h))
                                drawCircle(accent, radius = 2.8f, center = Offset(size.width * playedFrac, size.height / 2f))
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = preset.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (preset.isBuiltIn) preset.appFontPreset.displayName else "Custom",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("theme_preset_delete_${preset.name.lowercase().replace(' ', '_')}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Delete preset ${preset.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SaveThemePresetDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.theme_preset_save_dialog_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(36) },
                label = { Text(stringResource(R.string.theme_preset_name_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_preset_name_input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.trim()) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("theme_preset_save_confirm")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
