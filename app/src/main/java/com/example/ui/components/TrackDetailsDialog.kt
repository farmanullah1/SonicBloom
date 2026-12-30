package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.ui.util.formatDurationMs
import com.example.ui.util.formatFileSize
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackDetailsDialog(
    track: AudioTrack,
    onDismiss: () -> Unit,
    onSaveMetadataOverride: ((title: String, artist: String, album: String) -> Unit)? = null,
    onResetMetadataOverride: (() -> Unit)? = null,
    onSaveExtendedTags: ((title: String, artist: String, album: String, genre: String, year: Int) -> Unit)? = null,
    onChooseCustomArt: (() -> Unit)? = null,
    onResetCustomArt: (() -> Unit)? = null,
    onSetRating: ((Int) -> Unit)? = null,
    onSetMoodTags: ((List<String>) -> Unit)? = null,
    onWriteTagsToFile: ((title: String, artist: String, album: String, genre: String, year: Int) -> Unit)? = null,
    onWriteTagsAndArtToFile: ((title: String, artist: String, album: String, genre: String, year: Int, embedCustomArt: Boolean) -> Unit)? = null,
    onScanReplayGain: (() -> Unit)? = null,
    linerNote: String = "",
    onSaveLinerNote: ((String) -> Unit)? = null
) {
    var isEditing by remember(track.id) { mutableStateOf(false) }
    var writeToAudioFile by remember(track.id) { mutableStateOf(false) }
    var embedCustomArt by remember(track.id) { mutableStateOf(false) }
    var editTitle by remember(track.id, track.title) { mutableStateOf(track.title) }
    var editArtist by remember(track.id, track.artist) { mutableStateOf(track.artist) }
    var editAlbum by remember(track.id, track.album) { mutableStateOf(track.album) }
    var editGenre by remember(track.id, track.genre) { mutableStateOf(track.genre) }
    var editYear by remember(track.id, track.year) {
        mutableStateOf(if (track.year > 0) track.year.toString() else "")
    }
    var localRating by remember(track.id, track.rating) { mutableIntStateOf(track.rating) }
    var localMoods by remember(track.id, track.moodTags) { mutableStateOf(track.moodTags) }
    var customMoodText by remember(track.id) { mutableStateOf("") }
    var localLinerNote by remember(track.id, linerNote) { mutableStateOf(linerNote) }
    val presetMoods = listOf("Chill", "Focus", "Workout", "Late Night", "Euphoric", "Acoustic")

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dialogShape = RoundedCornerShape(28.dp)
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = dialogShape,
        modifier = Modifier.liquidGlassSurface(
            shape = dialogShape,
            isDark = isDark,
            baseColor = MaterialTheme.colorScheme.surface,
            surfaceAlpha = if (isDark) 0.90f else 0.95f,
            accentColor = MaterialTheme.colorScheme.primary,
            accentRimAlpha = 0.16f
        ),
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(
                if (isEditing) stringResource(R.string.action_edit_tags)
                else stringResource(R.string.action_track_info)
            )
        },
        text = {
            if (isEditing) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_tag_title_input")
                    )
                    OutlinedTextField(
                        value = editArtist,
                        onValueChange = { editArtist = it },
                        label = { Text("Artist") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_tag_artist_input")
                    )
                    OutlinedTextField(
                        value = editAlbum,
                        onValueChange = { editAlbum = it },
                        label = { Text("Album") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_tag_album_input")
                    )
                    OutlinedTextField(
                        value = editGenre,
                        onValueChange = { editGenre = it },
                        label = { Text("Genre") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_tag_genre_input")
                    )
                    OutlinedTextField(
                        value = editYear,
                        onValueChange = { input ->
                            editYear = input.filter { it.isDigit() }.take(4)
                        },
                        label = { Text("Release Year") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_tag_year_input")
                    )
                    if (onWriteTagsToFile != null || onWriteTagsAndArtToFile != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { writeToAudioFile = !writeToAudioFile }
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
                                checked = writeToAudioFile,
                                onCheckedChange = { writeToAudioFile = it },
                                modifier = Modifier.testTag("edit_tag_write_to_file_switch")
                            )
                        }
                        if (writeToAudioFile && track.hasCustomArtwork && onWriteTagsAndArtToFile != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { embedCustomArt = !embedCustomArt },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.action_embed_cover_art_toggle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = embedCustomArt,
                                    onCheckedChange = { embedCustomArt = it },
                                    modifier = Modifier.testTag("edit_tag_embed_art_switch")
                                )
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailRow("Title", track.title)
                    DetailRow("Artist", track.artist)
                    DetailRow("Album", track.album)
                    if (track.genre.isNotBlank()) DetailRow("Genre", track.genre)
                    if (track.year > 0) DetailRow("Year", track.year.toString())
                    track.trackAndDiscBadge?.let { DetailRow("Track #", it) }
                    DetailRow("Folder", track.folderName)
                    DetailRow("Duration", formatDurationMs(track.durationMs))
                    DetailRow("Format", track.formatLabel)
                    track.sampleRateLabel?.let { DetailRow("Sample Rate", it) }
                    track.channelLayoutLabel?.let { DetailRow("Channels", it) }
                    track.replayGainDb?.let { rg ->
                        DetailRow("ReplayGain", String.format(Locale.US, "%+.2f dB", rg))
                    }
                    DetailRow("Size", formatFileSize(track.sizeBytes))
                    DetailRow("Plays", track.playCount.toString())
                    if (track.isMetadataOverridden) {
                        Text(
                            text = "Custom local tag override active",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    if (onScanReplayGain != null) {
                        OutlinedButton(
                            onClick = onScanReplayGain,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("track_details_scan_rg_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_scan_replaygain),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (onChooseCustomArt != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onChooseCustomArt()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("track_details_choose_art_button")
                            ) {
                                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_choose_artwork),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (track.hasCustomArtwork && onResetCustomArt != null) {
                                TextButton(
                                    onClick = {
                                        onResetCustomArt()
                                        onDismiss()
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("track_details_reset_art_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_reset_artwork),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                    if (onSetRating != null || localRating > 0) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Text(
                            text = stringResource(R.string.track_rating_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            (1..5).forEach { star ->
                                val filled = star <= localRating
                                IconButton(
                                    enabled = onSetRating != null,
                                    onClick = {
                                        val next = if (localRating == star) 0 else star
                                        localRating = next
                                        onSetRating?.invoke(next)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("track_rating_star_$star")
                                ) {
                                    Icon(
                                        imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                        contentDescription = "Rate $star stars",
                                        tint = if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    if (onSetMoodTags != null || localMoods.isNotEmpty()) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Text(
                            text = stringResource(R.string.track_mood_tags_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val allMoodOptions = remember(localMoods) {
                            (presetMoods + localMoods).distinct()
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            allMoodOptions.forEach { tag ->
                                val active = localMoods.any { it.equals(tag, ignoreCase = true) }
                                FilterChip(
                                    selected = active,
                                    enabled = onSetMoodTags != null,
                                    onClick = {
                                        val next = if (active) {
                                            localMoods.filterNot { it.equals(tag, ignoreCase = true) }
                                        } else {
                                            localMoods + tag
                                        }
                                        localMoods = next
                                        onSetMoodTags?.invoke(next)
                                    },
                                    label = { Text(tag, maxLines = 1) },
                                    modifier = Modifier.testTag("track_mood_chip_$tag")
                                )
                            }
                        }
                        if (onSetMoodTags != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = customMoodText,
                                    onValueChange = { customMoodText = it },
                                    placeholder = { Text(stringResource(R.string.track_mood_custom_hint)) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("track_mood_custom_input")
                                )
                                TextButton(
                                    enabled = customMoodText.trim().isNotEmpty(),
                                    onClick = {
                                        val clean = customMoodText.trim()
                                        if (clean.isNotEmpty() && localMoods.none { it.equals(clean, ignoreCase = true) }) {
                                            val next = localMoods + clean
                                            localMoods = next
                                            onSetMoodTags.invoke(next)
                                        }
                                        customMoodText = ""
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("track_mood_add_button")
                                ) {
                                    Text("Add")
                                }
                            }
                        }
                    }
                    if (onSaveLinerNote != null || localLinerNote.isNotBlank()) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Liner Notes & Memo",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (onSaveLinerNote != null && localLinerNote.trim() != linerNote.trim()) {
                                TextButton(
                                    onClick = { onSaveLinerNote(localLinerNote.trim()) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("track_liner_notes_save_button")
                                ) {
                                    Text("Save Note")
                                }
                            }
                        }
                        OutlinedTextField(
                            value = localLinerNote,
                            onValueChange = { if (it.length <= 600) localLinerNote = it },
                            readOnly = onSaveLinerNote == null,
                            placeholder = { Text("Add session notes, credits, or memories...") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("track_liner_notes_input")
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (isEditing) {
                TextButton(
                    enabled = editTitle.trim().isNotEmpty(),
                    onClick = {
                        val parsedYear = editYear.trim().toIntOrNull()?.coerceIn(0, 2999) ?: 0
                        if (writeToAudioFile && onWriteTagsAndArtToFile != null) {
                            onWriteTagsAndArtToFile.invoke(
                                editTitle.trim(), editArtist.trim(), editAlbum.trim(),
                                editGenre.trim(), parsedYear, embedCustomArt
                            )
                        } else if (writeToAudioFile && onWriteTagsToFile != null) {
                            onWriteTagsToFile.invoke(
                                editTitle.trim(), editArtist.trim(), editAlbum.trim(),
                                editGenre.trim(), parsedYear
                            )
                        } else if (onSaveExtendedTags != null) {
                            onSaveExtendedTags.invoke(
                                editTitle.trim(), editArtist.trim(), editAlbum.trim(),
                                editGenre.trim(), parsedYear
                            )
                        } else {
                            onSaveMetadataOverride?.invoke(
                                editTitle.trim(), editArtist.trim(), editAlbum.trim()
                            )
                        }
                        onDismiss()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("track_details_save_tags_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (track.isMetadataOverridden && onResetMetadataOverride != null) {
                        TextButton(
                            onClick = {
                                onResetMetadataOverride()
                                onDismiss()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("track_details_reset_tags_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_reset_tags),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (onSaveExtendedTags != null || onSaveMetadataOverride != null || onWriteTagsToFile != null || onWriteTagsAndArtToFile != null) {
                        TextButton(
                            onClick = { isEditing = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("track_details_edit_tags_button")
                        ) {
                            Text(stringResource(R.string.action_edit_tags))
                        }
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Done")
                    }
                }
            }
        },
        dismissButton = {
            if (isEditing) {
                TextButton(
                    onClick = { isEditing = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(76.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
