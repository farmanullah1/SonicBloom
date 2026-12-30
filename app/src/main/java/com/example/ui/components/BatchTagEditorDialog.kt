package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun BatchTagEditorDialog(
    selectedCount: Int,
    onDismiss: () -> Unit,
    onApply: (artist: String?, album: String?, genre: String?, year: Int?) -> Unit,
    onWriteToFiles: ((artist: String?, album: String?, genre: String?, year: Int?) -> Unit)? = null
) {
    var artist by remember { mutableStateOf("") }
    var album by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("") }
    var yearInput by remember { mutableStateOf("") }
    var writeToFiles by remember { mutableStateOf(false) }

    val parsedYear = yearInput.trim().toIntOrNull()?.takeIf { it > 0 }
    val hasAnyField = artist.isNotBlank() || album.isNotBlank() || genre.isNotBlank() || parsedYear != null
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dialogShape = RoundedCornerShape(28.dp)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = dialogShape,
        modifier = Modifier
            .widthIn(max = 600.dp)
            .liquidGlassSurface(
                shape = dialogShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surface,
                surfaceAlpha = if (isDark) 0.90f else 0.95f,
                accentColor = MaterialTheme.colorScheme.primary,
                accentRimAlpha = 0.16f
            ),
        containerColor = Color.Transparent,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(pluralStringResource(R.plurals.batch_edit_tags_title, selectedCount, selectedCount))
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .testTag("batch_tag_editor_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Leave any field blank to keep each track's existing tag.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Artist (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_tag_artist_input")
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text("Album (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_tag_album_input")
                )
                OutlinedTextField(
                    value = genre,
                    onValueChange = { genre = it },
                    label = { Text("Genre (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_tag_genre_input")
                )
                OutlinedTextField(
                    value = yearInput,
                    onValueChange = { raw -> yearInput = raw.filter { it.isDigit() }.take(4) },
                    label = { Text("Release Year (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_tag_year_input")
                )
                if (onWriteToFiles != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { writeToFiles = !writeToFiles }
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.action_write_to_file_toggle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = writeToFiles,
                            onCheckedChange = { writeToFiles = it },
                            modifier = Modifier.testTag("batch_tag_write_to_file_switch")
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = hasAnyField,
                onClick = {
                    val cleanArtist = artist.trim().takeIf { it.isNotEmpty() }
                    val cleanAlbum = album.trim().takeIf { it.isNotEmpty() }
                    val cleanGenre = genre.trim().takeIf { it.isNotEmpty() }
                    if (writeToFiles && onWriteToFiles != null) {
                        onWriteToFiles(cleanArtist, cleanAlbum, cleanGenre, parsedYear)
                    } else {
                        onApply(cleanArtist, cleanAlbum, cleanGenre, parsedYear)
                    }
                    onDismiss()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("batch_tag_apply_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
