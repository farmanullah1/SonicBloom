package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DynamicHarmonyMode
import com.example.data.model.FullPaletteOverrides
import com.example.data.model.IconTintMode
import com.example.ui.theme.LocalHapticStrength
import com.example.ui.theme.StudioHapticKind
import com.example.ui.theme.performStudioHaptic
import com.example.ui.util.PaletteHarmonyEngine
import com.example.ui.util.ThemeColorMath
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.PaletteSlotKey
import com.example.ui.viewmodel.Phase26Action
import java.util.Locale

private val QUICK_COLOR_SWATCHES = listOf(
    "#FFD60A", "#FF8A3D", "#FF5978", "#2EC4B6",
    "#5D9BFF", "#B388FF", "#0A0D12", "#141820",
    "#1C212B", "#F6F7FA", "#182026", "#2B1E0D"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioPaletteAndGradientCard(
    libraryState: LibraryUiState,
    onAction: (Phase26Action) -> Unit,
    initiallyExpanded: Boolean = false,
    onOpenStudio: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = libraryState.studioExt
    val palette = ext.fullPaletteOverrides
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val haptics = LocalHapticFeedback.current
    val hapticStrength = LocalHapticStrength.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    var selectedSlot by remember { mutableStateOf(PaletteSlotKey.PRIMARY) }
    var hexDraft by remember(selectedSlot, palette) {
        mutableStateOf(slotValueOf(palette, selectedSlot).orEmpty())
    }

    val cardShape = RoundedCornerShape((18f * libraryState.cornerScale).dp)
    val bgFallback = MaterialTheme.colorScheme.background
    val textFallback = MaterialTheme.colorScheme.onBackground
    val primaryFallback = MaterialTheme.colorScheme.primary
    val contrastRatio = remember(palette, bgFallback, textFallback) {
        PaletteHarmonyEngine.paletteContrastRatio(palette, bgFallback, textFallback)
    }
    val contrastOk = contrastRatio >= 4.5f

    Surface(
        color = Color.Transparent,
        shape = cardShape,
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_palette_gradient_card")
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.58f else 0.84f,
                strokeWidth = ext.borderThicknessDp.dp,
                glassIntensity = libraryState.glassIntensity
            )
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Phase25SectionHeader(
                title = "Palette, Gradients & Surface Polish",
                subtitle = "${if (palette.hasAnyOverride()) "Custom palette" else "Default"} • Harmony: ${ext.dynamicHarmonyMode.displayName}",
                expanded = expanded,
                resetTestTag = "reset_palette_button",
                onToggle = { expanded = !expanded },
                onReset = {
                    performStudioHaptic(haptics, hapticStrength, StudioHapticKind.CONFIRM)
                    onAction(Phase26Action.ResetPalette)
                }
            )

            if (onOpenStudio != null) {
                OutlinedButton(
                    onClick = onOpenStudio,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_palette_studio_button")
                ) {
                    Text("Open Full Palette Studio")
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Contrast health badge + Auto-Fix
                    Surface(
                        color = if (contrastOk) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (contrastOk) Icons.Filled.Check else Icons.Filled.WarningAmber,
                                    contentDescription = null,
                                    tint = if (contrastOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Contrast ${String.format(Locale.US, "%.1f", contrastRatio)}:1 • ${if (contrastOk) "WCAG AA Pass" else "Low Readability"}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = if (contrastOk) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            if (!contrastOk) {
                                FilledTonalButton(
                                    onClick = {
                                        performStudioHaptic(haptics, hapticStrength, StudioHapticKind.CONFIRM)
                                        onAction(Phase26Action.AutoFixContrast(bgFallback, textFallback, primaryFallback))
                                    },
                                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                                    modifier = Modifier.testTag("auto_fix_contrast_button")
                                ) {
                                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Fix")
                                }
                            }
                        }
                    }

                    // 8-slot selector strip
                    Text("Color slot", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaletteSlotKey.entries.forEach { slot ->
                            val hex = slotValueOf(palette, slot)
                            val dotColor = ThemeColorMath.parseComposeColorOrNull(hex)
                                ?: fallbackForSlot(slot)
                            val isSelected = slot == selectedSlot
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .border(
                                        width = if (isSelected) 1.5.dp else 0.75.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        performStudioHaptic(haptics, hapticStrength)
                                        selectedSlot = slot
                                    }
                                    .testTag("palette_slot_${slot.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    )
                                    Text(
                                        text = slot.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Active slot hex editor + clear
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = hexDraft,
                            onValueChange = { raw ->
                                hexDraft = raw.take(7)
                                ThemeColorMath.sanitizeHexColorOrNull(hexDraft)?.let { valid ->
                                    onAction(Phase26Action.SetPaletteSlot(selectedSlot, valid))
                                }
                            },
                            label = { Text("${selectedSlot.displayName} hex") },
                            placeholder = { Text("#FFD60A") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("palette_hex_input")
                        )
                        TextButton(
                            onClick = {
                                hexDraft = ""
                                onAction(Phase26Action.SetPaletteSlot(selectedSlot, null))
                            },
                            modifier = Modifier.testTag("palette_slot_clear_button")
                        ) {
                            Text("Reset")
                        }
                    }

                    // Quick swatches
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QUICK_COLOR_SWATCHES.forEach { swatchHex ->
                            val c = ThemeColorMath.parseComposeColorOrNull(swatchHex) ?: Color.Gray
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    .clickable {
                                        performStudioHaptic(haptics, hapticStrength)
                                        hexDraft = swatchHex
                                        onAction(Phase26Action.SetPaletteSlot(selectedSlot, swatchHex))
                                    }
                                    .testTag("palette_swatch_${swatchHex.removePrefix("#").lowercase()}")
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = ext.dividerOpacity))

                    // Multi-Stop Gradient Builder with per-stop color picker
                    StudioGradientBuilderSection(
                        gradient = ext.gradientStyle,
                        borderThicknessDp = ext.borderThicknessDp,
                        swatches = QUICK_COLOR_SWATCHES,
                        onUpdateGradient = { onAction(Phase26Action.SetGradientStyle(it)) }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = ext.dividerOpacity))

                    // Album-Art Dynamic Harmony
                    ChipRowGroup(
                        label = "Album-art harmony mode",
                        entries = DynamicHarmonyMode.entries,
                        selected = ext.dynamicHarmonyMode,
                        labelOf = { it.displayName },
                        tagPrefix = "harmony_chip"
                    ) {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetDynamicHarmonyMode(it))
                    }
                    StudioSliderRow(
                        label = "Album-art blend strength",
                        valueLabel = "${(ext.dynamicPaletteStrength * 100).toInt()}%",
                        value = ext.dynamicPaletteStrength,
                        valueRange = 0f..1f,
                        testTag = "harmony_strength_slider",
                        onValueChange = { onAction(Phase26Action.SetDynamicPaletteStrength(it)) }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = ext.dividerOpacity))

                    // Border thickness, divider opacity & icon tint mode
                    StudioSliderRow(
                        label = "Border thickness",
                        valueLabel = "${String.format(Locale.US, "%.1f", ext.borderThicknessDp)} dp",
                        value = ext.borderThicknessDp,
                        valueRange = 0f..2.5f,
                        testTag = "border_thickness_slider",
                        onValueChange = { onAction(Phase26Action.SetBorderThicknessDp(it)) }
                    )
                    StudioSliderRow(
                        label = "Divider opacity",
                        valueLabel = "${(ext.dividerOpacity * 100).toInt()}%",
                        value = ext.dividerOpacity,
                        valueRange = 0f..1f,
                        testTag = "divider_opacity_slider",
                        onValueChange = { onAction(Phase26Action.SetDividerOpacity(it)) }
                    )
                    ChipRowGroup(
                        label = "Icon tint mode",
                        entries = IconTintMode.entries,
                        selected = ext.iconTintMode,
                        labelOf = { it.displayName },
                        tagPrefix = "icon_tint_chip"
                    ) {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetIconTintMode(it))
                    }
                }
            }
        }
    }
}

@Composable
internal fun StudioSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    testTag: String,
    steps: Int = 0,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { onValueChange(it.coerceIn(valueRange.start, valueRange.endInclusive)) },
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

private fun slotValueOf(palette: FullPaletteOverrides, slot: PaletteSlotKey): String? = when (slot) {
    PaletteSlotKey.BACKGROUND -> palette.backgroundHex
    PaletteSlotKey.SURFACE -> palette.surfaceHex
    PaletteSlotKey.CARD -> palette.cardHex
    PaletteSlotKey.PRIMARY -> palette.primaryHex
    PaletteSlotKey.SECONDARY -> palette.secondaryHex
    PaletteSlotKey.ACCENT -> palette.accentHex
    PaletteSlotKey.TEXT -> palette.textHex
    PaletteSlotKey.INDICATOR -> palette.indicatorHex
}

@Composable
private fun fallbackForSlot(slot: PaletteSlotKey): Color = when (slot) {
    PaletteSlotKey.BACKGROUND -> MaterialTheme.colorScheme.background
    PaletteSlotKey.SURFACE -> MaterialTheme.colorScheme.surface
    PaletteSlotKey.CARD -> MaterialTheme.colorScheme.surfaceContainer
    PaletteSlotKey.PRIMARY -> MaterialTheme.colorScheme.primary
    PaletteSlotKey.SECONDARY -> MaterialTheme.colorScheme.secondary
    PaletteSlotKey.ACCENT -> MaterialTheme.colorScheme.tertiary
    PaletteSlotKey.TEXT -> MaterialTheme.colorScheme.onBackground
    PaletteSlotKey.INDICATOR -> MaterialTheme.colorScheme.primaryContainer
}
