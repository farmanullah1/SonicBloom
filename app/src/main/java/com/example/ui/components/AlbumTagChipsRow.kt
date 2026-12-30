package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AlbumTagPresets

/**
 * Compact horizontal custom accent tag chip selector for organizing albums.
 */
@Composable
fun AlbumTagChipsRow(
    selectedTags: List<String>,
    onToggleTag: (String) -> Unit,
    modifier: Modifier = Modifier,
    presetTags: List<String> = AlbumTagPresets.defaults
) {
    val activeLower = selectedTags.map { it.lowercase() }.toSet()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("album_tag_chips_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        presetTags.forEach { tag ->
            val selected = tag.lowercase() in activeLower
            FilterChip(
                selected = selected,
                onClick = { onToggleTag(tag) },
                leadingIcon = {
                    Icon(
                        imageVector = if (selected) Icons.Filled.Check else Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(tag, maxLines = 1, softWrap = false) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("album_tag_chip_${tag.lowercase().replace(" ", "_")}")
            )
        }
    }
}
