package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioOutputRoute
import com.example.data.model.BluetoothDeviceEqBinding
import com.example.data.model.EqualizerState

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EqualizerAutoEqSection(
    equalizerState: EqualizerState,
    onImportAutoEqProfile: () -> Unit,
    onSelectAutoEqProfile: (String?) -> Unit,
    onDeleteAutoEqProfile: (String) -> Unit,
    onBindAutoEqToRoute: (AudioOutputRoute, String?) -> Unit,
    onBindAutoEqToBluetoothDevice: (String, String?) -> Unit,
    onRemoveBluetoothDeviceBinding: (String, String) -> Unit
) {
    val activeProfile = equalizerState.activeAutoEqProfileName
    val activeRoute = equalizerState.activeOutputRoute
    val routeBoundProfile = equalizerState.routeAutoEqBindings[activeRoute]
    val isBoundToActiveRoute = activeProfile != null && routeBoundProfile == activeProfile

    val rawDeviceLabel = equalizerState.activeOutputDeviceLabel.trim()
    val hasNamedBluetoothDevice = activeRoute == AudioOutputRoute.BLUETOOTH &&
        rawDeviceLabel.isNotBlank() &&
        !rawDeviceLabel.equals(AudioOutputRoute.BLUETOOTH.displayName, ignoreCase = true)
    val btKey = BluetoothDeviceEqBinding.normalizeDeviceKey(rawDeviceLabel)
    val btExistingBinding = if (hasNamedBluetoothDevice) {
        equalizerState.bluetoothEqBindings.find { it.deviceKey == btKey }
    } else null
    val isBoundToActiveBt = activeProfile != null && btExistingBinding?.autoEqProfileName == activeProfile

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("eq_autoeq_section")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AutoEq Parametric Calibration",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val subtitle = if (activeProfile != null) {
                        String.format(
                            java.util.Locale.US,
                            "Active: %s (Preamp %+.1f dB)",
                            activeProfile,
                            equalizerState.autoEqPreampDb
                        )
                    } else {
                        "Import EqualizerAPO ParametricEQ .txt headphone curves"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onImportAutoEqProfile,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("eq_import_autoeq_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Import .txt", maxLines = 1)
                }
            }

            if (equalizerState.autoEqProfiles.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    equalizerState.autoEqProfiles.forEach { profile ->
                        val active = activeProfile == profile.name
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = BorderStroke(
                                1.dp,
                                if (active) {
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                }
                            )
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clickable { onSelectAutoEqProfile(profile.name) }
                                        .padding(start = 12.dp, end = 4.dp)
                                        .testTag("eq_autoeq_chip_${profile.name}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${profile.name} (${profile.filterCount})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (active) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteAutoEqProfile(profile.name) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("eq_delete_autoeq_${profile.name}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Delete AutoEq ${profile.name}",
                                        tint = if (active) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (activeProfile != null) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val routeIcon = when (activeRoute) {
                        AudioOutputRoute.SPEAKER -> Icons.Filled.Speaker
                        AudioOutputRoute.WIRED -> Icons.Filled.Headphones
                        AudioOutputRoute.BLUETOOTH -> Icons.Filled.Bluetooth
                    }
                    FilterChip(
                        selected = isBoundToActiveRoute,
                        onClick = {
                            onBindAutoEqToRoute(activeRoute, if (isBoundToActiveRoute) null else activeProfile)
                        },
                        leadingIcon = {
                            Icon(routeIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.eq_bind_route_label, activeRoute.displayName),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("eq_bind_route_chip")
                    )

                    if (hasNamedBluetoothDevice) {
                        FilterChip(
                            selected = isBoundToActiveBt,
                            onClick = {
                                onBindAutoEqToBluetoothDevice(
                                    rawDeviceLabel,
                                    if (isBoundToActiveBt) null else activeProfile
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.eq_bind_bt_label, rawDeviceLabel),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("eq_bind_bt_chip")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.testTag("eq_bt_bindings_card")
            ) {
                Text(
                    text = stringResource(R.string.eq_saved_bt_bindings_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (equalizerState.bluetoothEqBindings.isEmpty()) {
                    Text(
                        text = stringResource(R.string.eq_saved_bt_bindings_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    equalizerState.bluetoothEqBindings.forEach { binding ->
                        val profileLabel = binding.autoEqProfileName ?: "Custom EQ"
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bluetooth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Column {
                                        Text(
                                            text = binding.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = profileLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onRemoveBluetoothDeviceBinding(binding.deviceKey, binding.displayName) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("eq_bt_binding_remove_${binding.deviceKey}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.eq_remove_bt_binding_cd),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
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
