package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.CustomSmartPlaylist
import com.example.data.model.SmartPlaylistRule
import com.example.data.model.SmartPlaylistRuleSet
import com.example.data.model.SmartRuleField
import com.example.ui.util.SmartPlaylistEvaluator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartPlaylistBuilderSheet(
    allTracks: List<AudioTrack>,
    onSave: (id: Long, name: String, ruleSet: SmartPlaylistRuleSet) -> Unit,
    onDismiss: () -> Unit,
    initialPlaylist: CustomSmartPlaylist? = null,
    onDelete: ((Long) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(initialPlaylist?.id) {
        mutableStateOf(initialPlaylist?.name ?: "")
    }
    var matchAll by remember(initialPlaylist?.id) {
        mutableStateOf(initialPlaylist?.ruleSet?.matchAll ?: true)
    }
    val rules = remember(initialPlaylist?.id) {
        mutableStateListOf<SmartPlaylistRule>().apply {
            val existing = initialPlaylist?.ruleSet?.rules.orEmpty()
            if (existing.isNotEmpty()) {
                addAll(existing)
            } else {
                add(SmartPlaylistRule(SmartRuleField.RATING_AT_LEAST, "4"))
            }
        }
    }

    val currentRuleSet = SmartPlaylistRuleSet(matchAll = matchAll, rules = rules.toList())
    val matchingCount = remember(allTracks, matchAll, rules.toList()) {
        SmartPlaylistEvaluator.matchingTracks(allTracks, currentRuleSet).size
    }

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
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally)
                .liquidGlassSurface(
                    shape = sheetShape,
                    isDark = isDark,
                    baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    surfaceAlpha = if (isDark) 0.88f else 0.95f,
                    accentColor = MaterialTheme.colorScheme.primary,
                    accentRimAlpha = 0.16f
                )
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 28.dp)
                .testTag("smart_builder_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.smart_mix_builder_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.testTag("smart_builder_match_count")
                ) {
                    Text(
                        text = "$matchingCount tracks",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.smart_mix_name_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_builder_name_input")
            )

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_builder_match_toggle")
            ) {
                SegmentedButton(
                    selected = matchAll,
                    onClick = { matchAll = true },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("smart_builder_match_all")
                ) {
                    Text(stringResource(R.string.smart_mix_match_all), maxLines = 1)
                }
                SegmentedButton(
                    selected = !matchAll,
                    onClick = { matchAll = false },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("smart_builder_match_any")
                ) {
                    Text(stringResource(R.string.smart_mix_match_any), maxLines = 1)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rules.forEachIndexed { idx, rule ->
                    var fieldMenuOpen by remember(idx, rule.field) { mutableStateOf(false) }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .testTag("smart_builder_rule_$idx")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    OutlinedButton(
                                        onClick = { fieldMenuOpen = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("smart_builder_rule_field_$idx")
                                    ) {
                                        Text(
                                            text = rule.field.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = fieldMenuOpen,
                                        onDismissRequest = { fieldMenuOpen = false }
                                    ) {
                                        SmartRuleField.entries.forEach { candidate ->
                                            DropdownMenuItem(
                                                text = { Text(candidate.label) },
                                                onClick = {
                                                    fieldMenuOpen = false
                                                    val defaultVal = when (candidate) {
                                                        SmartRuleField.RATING_AT_LEAST -> "4"
                                                        SmartRuleField.LOSSLESS_ONLY -> "true"
                                                        SmartRuleField.YEAR_AT_LEAST -> "2020"
                                                        SmartRuleField.YEAR_RANGE -> "2010-2024"
                                                        SmartRuleField.ADDED_WITHIN_DAYS -> "30"
                                                        SmartRuleField.BITRATE_AT_LEAST -> "320"
                                                        SmartRuleField.NEVER_PLAYED -> "true"
                                                        SmartRuleField.MIN_PLAYS -> "3"
                                                        SmartRuleField.MAX_PLAYS -> "0"
                                                        SmartRuleField.MIN_DURATION_MIN -> "10"
                                                        else -> ""
                                                    }
                                                    rules[idx] = SmartPlaylistRule(candidate, defaultVal)
                                                }
                                            )
                                        }
                                    }
                                }
                                if (rules.size > 1) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    IconButton(
                                        onClick = { rules.removeAt(idx) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("smart_builder_rule_remove_$idx")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove rule",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            when (rule.field) {
                                SmartRuleField.LOSSLESS_ONLY -> {
                                    val isTrue = rule.value.lowercase() != "false"
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = isTrue,
                                            onClick = { rules[idx] = rule.copy(value = "true") },
                                            label = { Text("Lossless (FLAC/WAV)") }
                                        )
                                        FilterChip(
                                            selected = !isTrue,
                                            onClick = { rules[idx] = rule.copy(value = "false") },
                                            label = { Text("Lossy (MP3/AAC)") }
                                        )
                                    }
                                }
                                SmartRuleField.NEVER_PLAYED -> {
                                    val isUnplayed = rule.value.lowercase() != "false"
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = isUnplayed,
                                            onClick = { rules[idx] = rule.copy(value = "true") },
                                            label = { Text("Unplayed only") }
                                        )
                                        FilterChip(
                                            selected = !isUnplayed,
                                            onClick = { rules[idx] = rule.copy(value = "false") },
                                            label = { Text("Played >= 1x") }
                                        )
                                    }
                                }
                                SmartRuleField.RATING_AT_LEAST -> {
                                    val stars = rule.value.toIntOrNull()?.coerceIn(1, 5) ?: 4
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState())
                                    ) {
                                        (1..5).forEach { level ->
                                            FilterChip(
                                                selected = stars == level,
                                                onClick = { rules[idx] = rule.copy(value = level.toString()) },
                                                label = { Text("$level★+") },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                                )
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    val isNumeric = rule.field == SmartRuleField.MIN_PLAYS ||
                                        rule.field == SmartRuleField.MAX_PLAYS ||
                                        rule.field == SmartRuleField.MIN_DURATION_MIN ||
                                        rule.field == SmartRuleField.YEAR_AT_LEAST ||
                                        rule.field == SmartRuleField.ADDED_WITHIN_DAYS ||
                                        rule.field == SmartRuleField.BITRATE_AT_LEAST
                                    val isYearRange = rule.field == SmartRuleField.YEAR_RANGE
                                    OutlinedTextField(
                                        value = rule.value,
                                        onValueChange = { input ->
                                            val cleaned = when {
                                                isNumeric -> input.filter { it.isDigit() }
                                                isYearRange -> input.filter { it.isDigit() || it == '-' || it == ' ' }
                                                else -> input
                                            }
                                            rules[idx] = rule.copy(value = cleaned)
                                        },
                                        label = {
                                            Text(
                                                when (rule.field) {
                                                    SmartRuleField.GENRE_CONTAINS -> "Genre keyword"
                                                    SmartRuleField.MOOD_CONTAINS -> "Mood tag (e.g. Chill)"
                                                    SmartRuleField.ARTIST_CONTAINS -> "Artist name keyword"
                                                    SmartRuleField.YEAR_AT_LEAST -> "Minimum release year (e.g. 2020)"
                                                    SmartRuleField.YEAR_RANGE -> "Year range (e.g. 1990-1999)"
                                                    SmartRuleField.ADDED_WITHIN_DAYS -> "Added within last N days"
                                                    SmartRuleField.BITRATE_AT_LEAST -> "Minimum bitrate (kbps, e.g. 320)"
                                                    SmartRuleField.MIN_PLAYS -> "Minimum plays"
                                                    SmartRuleField.MAX_PLAYS -> "Maximum plays"
                                                    SmartRuleField.MIN_DURATION_MIN -> "Minutes"
                                                    else -> "Value"
                                                }
                                            )
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = if (isNumeric) KeyboardType.Number else KeyboardType.Text
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("smart_builder_rule_value_$idx")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { rules.add(SmartPlaylistRule(SmartRuleField.GENRE_CONTAINS, "")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("smart_builder_add_rule")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.smart_mix_add_rule))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initialPlaylist != null && onDelete != null) {
                    OutlinedButton(
                        onClick = {
                            onDelete(initialPlaylist.id)
                            onDismiss()
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("smart_builder_delete_button")
                    ) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Button(
                    enabled = name.trim().isNotEmpty() && rules.isNotEmpty(),
                    onClick = {
                        onSave(initialPlaylist?.id ?: 0L, name.trim(), currentRuleSet)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("smart_builder_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}
