package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ArtworkBorderStyle
import com.example.data.model.PlayIconStyle
import com.example.data.model.StudioProfileBundle
import com.example.data.model.builtInStudioProfiles
import com.example.data.model.defaultGreetingForHour
import com.example.ui.theme.LocalHapticStrength
import com.example.ui.theme.StudioHapticKind
import com.example.ui.theme.accentPreviewColor
import com.example.ui.theme.performStudioHaptic
import com.example.ui.theme.shapeForTransportButton
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.Phase25Action
import java.util.Calendar

@Composable
internal fun StudioLivePreviewCard(
    libraryState: LibraryUiState,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val cardShape = RoundedCornerShape((20f * libraryState.cornerScale).dp)
    val artShape = RoundedCornerShape((12f * libraryState.cornerScale).dp)
    val playShape = shapeForTransportButton(
        style = libraryState.transportButtonShape,
        isPrimaryPlay = true,
        cornerScale = libraryState.cornerScale
    )
    val greeting = libraryState.customGreetingName.ifBlank {
        defaultGreetingForHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_live_preview_card")
            .clip(cardShape)
    ) {
        StudioBackgroundLayer(
            backgroundStyle = libraryState.backgroundStyle,
            ambientSoftness = libraryState.ambientSoftness,
            isDark = isDark,
            isAmoled = libraryState.amoledBlackEnabled,
            modifier = Modifier.matchParentSize()
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = cardShape,
                    isDark = isDark,
                    baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    surfaceAlpha = if (isDark) 0.56f else 0.78f,
                    accentColor = MaterialTheme.colorScheme.primary,
                    accentRimAlpha = 0.22f,
                    glassIntensity = libraryState.glassIntensity
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "LIVE PREVIEW",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "${libraryState.backgroundStyle.displayName} • ${libraryState.nowPlayingLayoutPreset.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val borderModifier = when (libraryState.artworkBorderStyle) {
                    ArtworkBorderStyle.GLASS_RIM -> Modifier.studioGlassBorder(artShape, isDark)
                    ArtworkBorderStyle.ACCENT_RING -> Modifier.border(2.dp, MaterialTheme.colorScheme.primary, artShape)
                    ArtworkBorderStyle.HAIRLINE -> Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, artShape)
                    ArtworkBorderStyle.NONE -> Modifier
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(libraryState.artworkShadowDepth.elevationDp.dp.coerceAtMost(12.dp), artShape)
                        .clip(artShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .then(borderModifier),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Album,
                        contentDescription = "Preview artwork",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Studio Sample Track",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${libraryState.vinylSpinSpeed.displayName} • ${libraryState.trackRowLayoutStyle.displayName} rows",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val playContainer = when (libraryState.playIconStyle) {
                    PlayIconStyle.FILLED -> MaterialTheme.colorScheme.primary
                    PlayIconStyle.OUTLINED -> Color.Transparent
                    PlayIconStyle.TONAL -> MaterialTheme.colorScheme.primaryContainer
                }
                val playTint = when (libraryState.playIconStyle) {
                    PlayIconStyle.FILLED -> MaterialTheme.colorScheme.onPrimary
                    PlayIconStyle.OUTLINED -> MaterialTheme.colorScheme.primary
                    PlayIconStyle.TONAL -> MaterialTheme.colorScheme.onPrimaryContainer
                }
                Surface(
                    color = playContainer,
                    shape = playShape,
                    modifier = Modifier
                        .size(42.dp)
                        .then(
                            if (libraryState.playIconStyle == PlayIconStyle.OUTLINED) {
                                Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, playShape)
                            } else Modifier
                        )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (libraryState.playIconStyle == PlayIconStyle.OUTLINED) Icons.Outlined.PlayArrow else Icons.Filled.PlayArrow,
                            contentDescription = "Preview play button",
                            tint = playTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StudioProfileSwitcherCard(
    libraryState: LibraryUiState,
    onAction: (Phase25Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val haptics = LocalHapticFeedback.current
    val hapticStrength = LocalHapticStrength.current
    var showSaveDialog by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }
    val builtIns = remember { builtInStudioProfiles() }
    val cardShape = RoundedCornerShape((18f * libraryState.cornerScale).dp)

    Surface(
        color = Color.Transparent,
        shape = cardShape,
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_profile_switcher_card")
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.56f else 0.80f,
                glassIntensity = libraryState.glassIntensity
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Studio Profiles",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "One-tap look, stage, and feel presets",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = {
                        draftName = ""
                        showSaveDialog = true
                    },
                    modifier = Modifier.testTag("save_studio_profile_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (builtIns + libraryState.customStudioProfiles).forEach { profile ->
                    val selected = libraryState.activeStudioProfileName.equals(profile.name, ignoreCase = true)
                    ProfileChipItem(
                        profile = profile,
                        selected = selected,
                        onSelect = {
                            performStudioHaptic(haptics, hapticStrength, StudioHapticKind.CONFIRM)
                            onAction(Phase25Action.ApplyStudioProfile(profile))
                        },
                        onDelete = if (!profile.isBuiltIn) {
                            {
                                performStudioHaptic(haptics, hapticStrength, StudioHapticKind.STRONG)
                                onAction(Phase25Action.DeleteCustomProfile(profile.name))
                            }
                        } else null
                    )
                }
            }
            AnimatedVisibility(visible = showSaveDialog) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it.take(28) },
                        label = { Text("Profile name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_profile_name_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (draftName.isNotBlank()) {
                                    onAction(Phase25Action.SaveCustomProfile(draftName))
                                    showSaveDialog = false
                                }
                            },
                            enabled = draftName.isNotBlank(),
                            modifier = Modifier.testTag("confirm_save_studio_profile_button")
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileChipItem(
    profile: StudioProfileBundle,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val swatchColor = accentPreviewColor(profile.studioAccentPreset)
    val safeTag = profile.name.lowercase().replace(Regex("[^a-z0-9]+"), "_")
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilterChip(
            selected = selected,
            onClick = onSelect,
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                )
            },
            label = {
                Text(
                    text = profile.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            modifier = Modifier.testTag("studio_profile_chip_$safeTag")
        )
        if (onDelete != null) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_studio_profile_$safeTag")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Delete profile ${profile.name}",
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
