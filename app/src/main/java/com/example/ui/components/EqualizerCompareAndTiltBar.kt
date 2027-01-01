package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EqSnapshotSlot
import com.example.data.model.TILT_EQ_MAX_DB
import com.example.data.model.TILT_EQ_MIN_DB
import java.util.Locale
import kotlin.math.abs

/**
 * Interactive EQ A/B compare banner, Match Level chip, one-knob Tilt EQ tone rail,
 * and Slot A / Slot B preset snapshot pills extracted from [StudioEffectSheets.kt].
 */
@Composable
fun EqualizerCompareAndTiltBar(
    isEqEnabled: Boolean,
    compareBypassActive: Boolean,
    loudnessMatchedEqAb: Boolean,
    abLoudnessMatchDb: Float,
    onLoudnessMatchedEqAbChange: ((Boolean) -> Unit)?,
    tiltEqDb: Float = 0f,
    onTiltEqDbChange: ((Float) -> Unit)? = null,
    eqSnapshotSlotA: EqSnapshotSlot? = null,
    eqSnapshotSlotB: EqSnapshotSlot? = null,
    onSaveEqSnapshotSlot: ((Boolean) -> Unit)? = null,
    onLoadEqSnapshotSlot: ((Boolean) -> Unit)? = null,
    onClearEqSnapshotSlot: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var lastDetentBucket by remember { mutableIntStateOf(if (abs(tiltEqDb) < 0.15f) 0 else 1) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (compareBypassActive && isEqEnabled) {
            val matchDbText = if (loudnessMatchedEqAb) {
                val sign = if (abLoudnessMatchDb >= 0f) "+" else ""
                "Level matched ($sign${String.format(Locale.US, "%.1f", abLoudnessMatchDb)} dB)"
            } else {
                "Unmatched raw level"
            }
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("eq_ab_raw_banner")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Auditioning raw unprocessed signal. Your EQ curve and analog stages stay saved — tap A/B: Raw to re-engage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = matchDbText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.testTag("eq_ab_match_db_label")
                    )
                }
            }
        }

        if (isEqEnabled && (onLoudnessMatchedEqAbChange != null || onSaveEqSnapshotSlot != null)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onLoudnessMatchedEqAbChange != null) {
                    val sign = if (abLoudnessMatchDb >= 0f) "+" else ""
                    FilterChip(
                        selected = loudnessMatchedEqAb,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onLoudnessMatchedEqAbChange(!loudnessMatchedEqAb)
                        },
                        label = {
                            Text(
                                text = if (loudnessMatchedEqAb) {
                                    "Match Level • $sign${String.format(Locale.US, "%.1f", abLoudnessMatchDb)} dB"
                                } else {
                                    "Match Level: Off"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("eq_loudness_match_chip")
                    )
                }

                if (onSaveEqSnapshotSlot != null && onLoadEqSnapshotSlot != null) {
                    EqSnapshotSlotPill(
                        slotName = "A",
                        snapshot = eqSnapshotSlotA,
                        onRecall = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (eqSnapshotSlotA != null) onLoadEqSnapshotSlot(true) else onSaveEqSnapshotSlot(true)
                        },
                        onSave = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSaveEqSnapshotSlot(true)
                        },
                        onClear = onClearEqSnapshotSlot?.let { cb ->
                            {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                cb(true)
                            }
                        },
                        tagPrefix = "eq_snapshot_slot_a"
                    )
                    EqSnapshotSlotPill(
                        slotName = "B",
                        snapshot = eqSnapshotSlotB,
                        onRecall = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (eqSnapshotSlotB != null) onLoadEqSnapshotSlot(false) else onSaveEqSnapshotSlot(false)
                        },
                        onSave = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSaveEqSnapshotSlot(false)
                        },
                        onClear = onClearEqSnapshotSlot?.let { cb ->
                            {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                cb(false)
                            }
                        },
                        tagPrefix = "eq_snapshot_slot_b"
                    )
                }
            }
        }

        if (isEqEnabled && onTiltEqDbChange != null) {
            val tiltSign = if (tiltEqDb > 0.05f) "+" else ""
            val tiltLabel = when {
                tiltEqDb <= -0.15f -> "Warm ${String.format(Locale.US, "%.1f", tiltEqDb)} dB"
                tiltEqDb >= 0.15f -> "Bright $tiltSign${String.format(Locale.US, "%.1f", tiltEqDb)} dB"
                else -> "Neutral 0.0 dB"
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Tilt EQ",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (abs(tiltEqDb) < 0.15f) MaterialTheme.colorScheme.surfaceContainerHigh
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTiltEqDbChange(0f)
                                }
                                .testTag("eq_tilt_reset_pill")
                        ) {
                            Text(
                                text = tiltLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (abs(tiltEqDb) < 0.15f) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Slider(
                        value = tiltEqDb.coerceIn(TILT_EQ_MIN_DB, TILT_EQ_MAX_DB),
                        onValueChange = { raw ->
                            val snapped = if (abs(raw) < 0.18f) 0f else (raw * 10f).toInt() / 10f
                            val nextBucket = if (snapped == 0f) 0 else 1
                            if (nextBucket == 0 && lastDetentBucket != 0) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            lastDetentBucket = nextBucket
                            onTiltEqDbChange(snapped)
                        },
                        valueRange = TILT_EQ_MIN_DB..TILT_EQ_MAX_DB,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("eq_tilt_slider")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Warm", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("1 kHz pivot", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f))
                        Text("Bright", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun EqSnapshotSlotPill(
    slotName: String,
    snapshot: EqSnapshotSlot?,
    onRecall: () -> Unit,
    onSave: () -> Unit,
    onClear: (() -> Unit)?,
    tagPrefix: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (snapshot != null) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (snapshot != null) MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        modifier = Modifier.testTag("${tagPrefix}_container")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onRecall)
                    .testTag(tagPrefix)
                    .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (snapshot != null) "Slot $slotName" else "Save $slotName",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (snapshot != null) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                if (snapshot != null) {
                    Text(
                        text = snapshot.activePreset,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onSave,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${tagPrefix}_save")
            ) {
                Icon(
                    imageVector = Icons.Filled.BookmarkAdd,
                    contentDescription = "Save current EQ to Slot $slotName",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (snapshot != null && onClear != null) {
                Spacer(modifier = Modifier.width(0.dp))
                IconButton(
                    onClick = onClear,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}_clear")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear Slot $slotName",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
