package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.DecadeBucket

/**
 * Horizontally scrollable decade ribbon with expandable per-year filter pills
 * for the Browse Albums tab.
 */
@Composable
fun BrowseDecadeTimeline(
    decades: List<DecadeBucket>,
    selectedDecadeStart: Int?,
    selectedYear: Int?,
    onSelectDecade: (Int?) -> Unit,
    onSelectYear: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (decades.isEmpty()) return
    val haptics = LocalHapticFeedback.current
    val activeDecade = decades.firstOrNull { it.decadeStart == selectedDecadeStart }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("browse_decade_timeline"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.CalendarMonth,
                contentDescription = "Filter by era",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            FilterChip(
                selected = selectedDecadeStart == null && selectedYear == null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectDecade(null)
                    onSelectYear(null)
                },
                label = { Text("All Eras", maxLines = 1, softWrap = false) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("browse_decade_all")
            )
            decades.forEach { bucket ->
                val isSelected = selectedDecadeStart == bucket.decadeStart
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isSelected) {
                            onSelectDecade(null)
                            onSelectYear(null)
                        } else {
                            onSelectDecade(bucket.decadeStart)
                            onSelectYear(null)
                        }
                    },
                    label = {
                        Text(
                            text = "${bucket.label} (${bucket.albumCount})",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.82f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("browse_decade_${bucket.decadeStart}")
                )
            }
        }

        AnimatedVisibility(
            visible = activeDecade != null && activeDecade.years.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedYear != null) {
                    FilterChip(
                        selected = true,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectYear(null)
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        label = {
                            Text(
                                text = "$selectedYear",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                maxLines = 1
                            )
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("browse_year_clear")
                    )
                }
                activeDecade?.years.orEmpty().filterNot { it.year == selectedYear }.forEach { y ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectYear(y.year)
                        },
                        label = {
                            Text(
                                text = "${y.year} · ${y.albumCount}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("browse_year_${y.year}")
                    )
                }
            }
        }
    }
}
