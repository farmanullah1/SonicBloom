package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BackgroundStyle
import com.example.data.model.FontWeightBias
import com.example.ui.theme.LocalHapticStrength
import com.example.ui.theme.StudioHapticKind
import com.example.ui.theme.performStudioHaptic
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.Phase25Action
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun StudioSurfaceGlassCard(
    libraryState: LibraryUiState,
    onAction: (Phase25Action) -> Unit,
    initiallyExpanded: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val haptics = LocalHapticFeedback.current
    val hapticStrength = LocalHapticStrength.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val cardShape = RoundedCornerShape((18f * libraryState.cornerScale).dp)

    Surface(
        color = Color.Transparent,
        shape = cardShape,
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_surface_glass_card")
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.56f else 0.80f,
                glassIntensity = libraryState.glassIntensity
            )
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Phase25SectionHeader(
                title = "Glass, Corners & Backdrop",
                subtitle = "${libraryState.backgroundStyle.displayName} • ${(libraryState.glassIntensity * 100).roundToInt()}% frosted",
                expanded = expanded,
                resetTestTag = "reset_surface_type_button",
                onToggle = { expanded = !expanded },
                onReset = {
                    performStudioHaptic(haptics, hapticStrength, StudioHapticKind.CONFIRM)
                    onAction(Phase25Action.ResetSurfaceAndType)
                }
            )

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LabeledSliderRow(
                        label = "Frosted glass intensity",
                        valueText = "${(libraryState.glassIntensity * 100).roundToInt()}%",
                        value = libraryState.glassIntensity,
                        valueRange = 0.35f..1.0f,
                        testTag = "glass_intensity_slider",
                        onValueChange = { onAction(Phase25Action.SetGlassIntensity(it)) }
                    )
                    LabeledSliderRow(
                        label = "Corner roundness",
                        valueText = String.format(Locale.US, "%.2f×", libraryState.cornerScale),
                        value = libraryState.cornerScale,
                        valueRange = 0.4f..1.4f,
                        testTag = "corner_scale_slider",
                        onValueChange = { onAction(Phase25Action.SetCornerScale(it)) }
                    )
                    Text(
                        text = "Background style",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BackgroundStyle.entries.forEach { style ->
                            FilterChip(
                                selected = libraryState.backgroundStyle == style,
                                onClick = {
                                    performStudioHaptic(haptics, hapticStrength)
                                    onAction(Phase25Action.SetBackgroundStyle(style))
                                },
                                label = { Text(style.displayName) },
                                modifier = Modifier.testTag("bg_style_chip_${style.name.lowercase()}")
                            )
                        }
                    }
                    LabeledSliderRow(
                        label = "Ambient blur softness",
                        valueText = "${(libraryState.ambientSoftness * 100).roundToInt()}%",
                        value = libraryState.ambientSoftness,
                        valueRange = 0f..1f,
                        testTag = "ambient_softness_slider",
                        onValueChange = { onAction(Phase25Action.SetAmbientSoftness(it)) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun StudioTypographyFineTuneCard(
    libraryState: LibraryUiState,
    onAction: (Phase25Action) -> Unit,
    initiallyExpanded: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val haptics = LocalHapticFeedback.current
    val hapticStrength = LocalHapticStrength.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val cardShape = RoundedCornerShape((18f * libraryState.cornerScale).dp)

    Surface(
        color = Color.Transparent,
        shape = cardShape,
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_typography_finetune_card")
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.56f else 0.80f,
                glassIntensity = libraryState.glassIntensity
            )
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Phase25SectionHeader(
                title = "Type Weight & Spacing",
                subtitle = "${libraryState.fontWeightBias.displayName} • ${String.format(Locale.US, "%+.2f sp", libraryState.letterSpacingSp)}",
                expanded = expanded,
                onToggle = { expanded = !expanded }
            )

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FontWeightBias.entries.forEach { bias ->
                            FilterChip(
                                selected = libraryState.fontWeightBias == bias,
                                onClick = {
                                    performStudioHaptic(haptics, hapticStrength)
                                    onAction(Phase25Action.SetFontWeightBias(bias))
                                },
                                label = { Text(bias.displayName) },
                                modifier = Modifier.testTag("font_weight_chip_${bias.name.lowercase()}")
                            )
                        }
                    }
                    LabeledSliderRow(
                        label = "Letter spacing",
                        valueText = String.format(Locale.US, "%+.2f sp", libraryState.letterSpacingSp),
                        value = libraryState.letterSpacingSp,
                        valueRange = -0.5f..1.5f,
                        testTag = "letter_spacing_slider",
                        onValueChange = { onAction(Phase25Action.SetLetterSpacingSp(it)) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun Phase25SectionHeader(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    resetTestTag: String? = null,
    onReset: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (onReset != null && resetTestTag != null) {
            IconButton(onClick = onReset, modifier = Modifier.testTag(resetTestTag)) {
                Icon(
                    imageVector = Icons.Filled.Restore,
                    contentDescription = "Reset $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onToggle) {
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun LabeledSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    testTag: String,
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
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
