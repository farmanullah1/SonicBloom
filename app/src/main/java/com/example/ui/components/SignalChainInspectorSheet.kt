package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AlbumTrimConfig
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.MAX_TRIM_MS
import com.example.data.model.SignalChainStage

/**
 * Live audio signal-chain inspector sheet visualizing every DSP stage in order,
 * current output route, live peak/clipping headroom, and per-album intro/outro trims.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignalChainInspectorSheet(
    track: AudioTrack?,
    activeRoute: AudioOutputRoute,
    stages: List<SignalChainStage>,
    liveMeter: AudioMeterSnapshot?,
    albumTrim: AlbumTrimConfig,
    onUpdateAlbumTrim: (AlbumTrimConfig) -> Unit,
    onOpenEqualizer: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 28.dp)
                .testTag("signal_chain_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "Audio Signal Chain",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${activeRoute.displayName} • ${track?.title ?: "Idle"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (liveMeter != null) {
                    LivePeakHeadroomBadge(meter = liveMeter)
                }
            }

            if (track != null && track.album.isNotBlank() && !track.album.equals("Unknown Album", ignoreCase = true)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("album_trim_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Album Skip Trim • ${track.album}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        TrimStepperRow(
                            label = "Skip Intro",
                            valueMs = albumTrim.skipIntroMs,
                            minusTag = "trim_intro_minus",
                            plusTag = "trim_intro_plus",
                            onDelta = { delta ->
                                onUpdateAlbumTrim(
                                    albumTrim.copy(skipIntroMs = (albumTrim.skipIntroMs + delta).coerceIn(0L, MAX_TRIM_MS))
                                )
                            }
                        )
                        TrimStepperRow(
                            label = "Skip Outro",
                            valueMs = albumTrim.skipOutroMs,
                            minusTag = "trim_outro_minus",
                            plusTag = "trim_outro_plus",
                            onDelta = { delta ->
                                onUpdateAlbumTrim(
                                    albumTrim.copy(skipOutroMs = (albumTrim.skipOutroMs + delta).coerceIn(0L, MAX_TRIM_MS))
                                )
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                stages.forEachIndexed { idx, stage ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .testTag("signal_stage_${stage.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (stage.isActive) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    )
                            )
                            if (idx < stages.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(26.dp)
                                        .background(
                                            if (stage.isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                        )
                                )
                            }
                        }
                        Surface(
                            color = if (stage.isActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (stage.isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stage.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (stage.isActive) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stage.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (stage.isActive) "ON" else "OFF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (stage.isActive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (onOpenEqualizer != null) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenEqualizer()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signal_chain_open_eq_button")
                ) {
                    Text("Tune Equalizer & Headphone DSP")
                }
            }
        }
    }
}

@Composable
private fun TrimStepperRow(
    label: String,
    valueMs: Long,
    minusTag: String,
    plusTag: String,
    onDelta: (Long) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { onDelta(-1_000L) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(minusTag)
            ) {
                Icon(Icons.Filled.Remove, contentDescription = "Decrease $label by 1 second")
            }
            Text(
                text = "${valueMs / 1000L}s",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.width(42.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            IconButton(
                onClick = { onDelta(1_000L) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(plusTag)
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Increase $label by 1 second")
            }
        }
    }
}
