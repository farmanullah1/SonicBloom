package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun AudioSetupTourDialog(
    onOpenEqualizer: () -> Unit,
    onDismissComplete: () -> Unit
) {
    var stepIndex by remember { mutableIntStateOf(0) }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dialogShape = RoundedCornerShape(28.dp)
    AlertDialog(
        onDismissRequest = onDismissComplete,
        shape = dialogShape,
        modifier = Modifier
            .liquidGlassSurface(
                shape = dialogShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surface,
                surfaceAlpha = if (isDark) 0.90f else 0.95f,
                accentColor = MaterialTheme.colorScheme.primary,
                accentRimAlpha = 0.18f
            )
            .testTag("audio_setup_tour_dialog"),
        containerColor = Color.Transparent,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        icon = {
            Icon(
                imageVector = if (stepIndex == 0) Icons.Filled.Equalizer else Icons.Filled.GraphicEq,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = if (stepIndex == 0) {
                    stringResource(R.string.tour_step1_title)
                } else {
                    stringResource(R.string.tour_step2_title)
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (stepIndex == 0) {
                        stringResource(R.string.tour_step1_body)
                    } else {
                        stringResource(R.string.tour_step2_body)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Step ${stepIndex + 1} of 2",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (stepIndex == 0) {
                    OutlinedButton(
                        onClick = {
                            onDismissComplete()
                            onOpenEqualizer()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("tour_open_eq_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Equalizer,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_equalizer))
                    }
                }
            }
        },
        confirmButton = {
            if (stepIndex == 0) {
                TextButton(
                    onClick = { stepIndex = 1 },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tour_next_button")
                ) {
                    Text(stringResource(R.string.tour_next))
                }
            } else {
                TextButton(
                    onClick = onDismissComplete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tour_done_button")
                ) {
                    Text(stringResource(R.string.tour_done))
                }
            }
        },
        dismissButton = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (stepIndex == 1) {
                    TextButton(
                        onClick = { stepIndex = 0 },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tour_back_button")
                    ) {
                        Text(stringResource(R.string.tour_back))
                    }
                }
                TextButton(
                    onClick = onDismissComplete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tour_skip_button")
                ) {
                    Text(stringResource(R.string.tour_skip))
                }
            }
        }
    )
}
