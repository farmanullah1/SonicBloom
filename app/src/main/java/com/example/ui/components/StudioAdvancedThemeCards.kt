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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.NightScheduleConfig
import com.example.data.model.NightScheduleTarget
import com.example.data.model.ThemePresetBundle
import com.example.ui.theme.accentPreviewColor
import com.example.ui.util.NightScheduleEvaluator
import com.example.ui.util.ThemeColorMath
import com.example.ui.viewmodel.LibraryUiState
import java.util.Locale

private val QUICK_STUDIO_HEX_SWATCHES = listOf(
    "#FF7A59", "#4FD1C5", "#F6C445", "#69A6FF",
    "#BD93FF", "#FF6684", "#5EEAD4", "#A3E635"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsCustomAccentHexCard(
    libraryState: LibraryUiState,
    onCustomAccentColorsChange: (primaryHex: String?, secondaryHex: String?) -> Unit
) {
    var primaryInput by remember(libraryState.customPrimaryHex) {
        mutableStateOf(libraryState.customPrimaryHex.orEmpty())
    }
    var secondaryInput by remember(libraryState.customSecondaryHex) {
        mutableStateOf(libraryState.customSecondaryHex.orEmpty())
    }
    val surfaceBg = MaterialTheme.colorScheme.background
    val parsedPrimary = ThemeColorMath.parseComposeColorOrNull(primaryInput)
    val parsedSecondary = ThemeColorMath.parseComposeColorOrNull(secondaryInput)
    val primaryInvalid = primaryInput.isNotBlank() && parsedPrimary == null
    val secondaryInvalid = secondaryInput.isNotBlank() && parsedSecondary == null
    val primaryContrast = parsedPrimary?.let { ThemeColorMath.contrastRatio(it, surfaceBg) }
    val primaryAaPass = parsedPrimary?.let { ThemeColorMath.isWcagAaPass(it, surfaceBg) } ?: true

    val summary = when {
        libraryState.customPrimaryHex != null -> "Primary ${libraryState.customPrimaryHex}"
        else -> "Using ${libraryState.studioAccentPreset.displayName} preset"
    }

    CollapsibleStudioCard(
        title = "Custom Accent Hex Colors",
        summary = summary,
        testTag = "settings_custom_hex_card"
    ) {
        Text(
            text = "Override your accent palette with custom #RRGGBB hex values. Saved automatically inside custom theme presets.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(parsedPrimary ?: MaterialTheme.colorScheme.primary)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
            )
            OutlinedTextField(
                value = primaryInput,
                onValueChange = { primaryInput = it.take(7) },
                label = { Text("Primary #RRGGBB") },
                isError = primaryInvalid,
                singleLine = true,
                supportingText = {
                    when {
                        primaryInvalid -> Text("Enter 6 hex digits, e.g. #4FD1C5")
                        primaryContrast != null -> Text(
                            text = String.format(
                                Locale.US,
                                "Contrast %.1f:1 (%s)",
                                primaryContrast,
                                if (primaryAaPass) "AA Pass" else "Low Contrast"
                            ),
                            color = if (primaryAaPass) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_custom_primary_hex_input")
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QUICK_STUDIO_HEX_SWATCHES.forEach { hex ->
                val swatchColor = ThemeColorMath.parseComposeColorOrNull(hex) ?: Color.Gray
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { primaryInput = hex }
                        .testTag("settings_hex_swatch_${hex.removePrefix("#")}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (primaryInput.equals(hex, ignoreCase = true)) 2.dp else 1.dp,
                                color = if (primaryInput.equals(hex, ignoreCase = true)) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    Color.White.copy(alpha = 0.25f)
                                },
                                shape = CircleShape
                            )
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(parsedSecondary ?: MaterialTheme.colorScheme.secondary)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
            )
            OutlinedTextField(
                value = secondaryInput,
                onValueChange = { secondaryInput = it.take(7) },
                label = { Text("Secondary #RRGGBB (optional)") },
                isError = secondaryInvalid,
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_custom_secondary_hex_input")
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilledTonalButton(
                enabled = !primaryInvalid && !secondaryInvalid,
                onClick = {
                    val safePrimary = ThemeColorMath.sanitizeHexColorOrNull(primaryInput)
                    val safeSecondary = ThemeColorMath.sanitizeHexColorOrNull(secondaryInput)
                    onCustomAccentColorsChange(safePrimary, safeSecondary)
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("settings_custom_hex_apply_button")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Apply Colors")
            }
            if (parsedPrimary != null && !primaryAaPass) {
                OutlinedButton(
                    onClick = {
                        val adjusted = ThemeColorMath.autoAdjustForContrast(parsedPrimary, surfaceBg)
                        primaryInput = ThemeColorMath.colorToHex(adjusted)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_custom_hex_autocontrast_button")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Auto-Contrast")
                }
            }
            if (libraryState.customPrimaryHex != null || libraryState.customSecondaryHex != null || primaryInput.isNotEmpty() || secondaryInput.isNotEmpty()) {
                TextButton(
                    onClick = {
                        primaryInput = ""
                        secondaryInput = ""
                        onCustomAccentColorsChange(null, null)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_custom_hex_clear_button")
                ) {
                    Icon(Icons.Filled.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset")
                }
            }
        }
    }
}
