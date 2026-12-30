package com.example.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.example.data.model.BackupExportBaseline
import com.example.data.model.CrossfadeCurvePreset
import com.example.data.model.EqSnapshotSlot
import com.example.data.model.PlaylistPlaybackOverride
import com.example.data.model.SavedAbLoop
import com.example.data.model.SpatialSoundstagePreset
import com.example.data.model.ThemePresetBundle
import com.example.data.model.TrackAudioMemory
import com.example.data.model.sanitizeSubBassMonoCutoffHz
import com.example.data.model.sanitizeTiltEqDb
import com.example.data.model.sanitizeVolumeCapDb
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal object PreferencesBackupRestore {

    fun decodeEqSnapshotSlot(raw: String?): EqSnapshotSlot? {
        if (raw.isNullOrBlank()) return null
        return runCatching { Json.decodeFromString<EqSnapshotSlot>(raw).sanitized() }.getOrNull()
    }

    fun decodeBackupExportBaseline(raw: String?): BackupExportBaseline? {
        if (raw.isNullOrBlank()) return null
        return runCatching { Json.decodeFromString<BackupExportBaseline>(raw) }.getOrNull()
    }

    suspend fun clearHistoryTimestamps(store: DataStore<Preferences>): Map<String, Long> {
        var snapshot: Map<String, Long> = emptyMap()
        store.edit { prefs ->
            snapshot = PreferencesSerialization.decodeHistoryTimestamps(prefs[PreferencesKeys.HISTORY_TIMESTAMPS_JSON])
            prefs.remove(PreferencesKeys.HISTORY_TIMESTAMPS_JSON)
        }
        return snapshot
    }

    suspend fun restoreHistoryTimestamps(store: DataStore<Preferences>, snapshot: Map<String, Long>) {
        if (snapshot.isEmpty()) return
        store.edit { prefs ->
            val current = PreferencesSerialization.decodeHistoryTimestamps(prefs[PreferencesKeys.HISTORY_TIMESTAMPS_JSON])
            val merged = (current + snapshot).entries.sortedByDescending { it.value }.take(400)
                .associate { it.key to it.value }
            prefs[PreferencesKeys.HISTORY_TIMESTAMPS_JSON] = Json.encodeToString(merged)
        }
    }

    suspend fun restoreStudioPreferencesFromBackup(
        store: DataStore<Preferences>,
        customThemePresets: List<ThemePresetBundle>,
        genreEqBindings: Map<String, String>,
        perTrackAudioMemory: Map<String, TrackAudioMemory>,
        collectionThemeOverrides: Map<String, String>,
        savedAbLoops: Map<String, List<SavedAbLoop>>,
        bookmarkNotes: Map<String, String>,
        playlistOverrides: Map<Long, PlaylistPlaybackOverride> = emptyMap(),
        trackLinerNotes: Map<String, String> = emptyMap(),
        pinnedPlaylistIds: Set<Long> = emptySet()
    ) {
        store.edit { prefs ->
            if (customThemePresets.isNotEmpty()) {
                val existing = com.example.ui.util.ThemePresetCodec
                    .decodeCustomPresetList(prefs[PreferencesKeys.CUSTOM_THEME_PRESETS].orEmpty())
                    .associateBy { it.name.lowercase() }
                    .toMutableMap()
                customThemePresets.forEach { preset ->
                    val s = preset.sanitized()
                    existing[s.name.lowercase()] = s
                }
                prefs[PreferencesKeys.CUSTOM_THEME_PRESETS] =
                    com.example.ui.util.ThemePresetCodec.encodeCustomPresetList(existing.values.toList())
            }
            if (genreEqBindings.isNotEmpty()) {
                val merged = PreferencesSerialization.decodeStringMap(prefs[PreferencesKeys.GENRE_EQ_BINDINGS_JSON]).toMutableMap()
                genreEqBindings.forEach { (k, v) ->
                    val ck = k.trim(); val cv = v.trim()
                    if (ck.isNotEmpty() && cv.isNotEmpty()) merged[ck] = cv
                }
                prefs[PreferencesKeys.GENRE_EQ_BINDINGS_JSON] = Json.encodeToString(merged)
            }
            if (perTrackAudioMemory.isNotEmpty()) {
                val merged = PreferencesSerialization.decodeTrackAudioMemory(prefs[PreferencesKeys.PER_TRACK_AUDIO_MEMORY_JSON]).toMutableMap()
                perTrackAudioMemory.forEach { (k, v) -> merged[k] = v.sanitized() }
                prefs[PreferencesKeys.PER_TRACK_AUDIO_MEMORY_JSON] = Json.encodeToString(merged)
            }
            if (collectionThemeOverrides.isNotEmpty()) {
                val merged = PreferencesSerialization.decodeStringMap(prefs[PreferencesKeys.COLLECTION_THEME_OVERRIDES_JSON]).toMutableMap()
                collectionThemeOverrides.forEach { (k, v) ->
                    if (k.isNotBlank() && v.isNotBlank()) merged[k] = v
                }
                prefs[PreferencesKeys.COLLECTION_THEME_OVERRIDES_JSON] = Json.encodeToString(merged)
            }
            if (savedAbLoops.isNotEmpty()) {
                val merged = PreferencesSerialization.decodeSavedAbLoops(prefs[PreferencesKeys.SAVED_AB_LOOPS_JSON]).toMutableMap()
                savedAbLoops.forEach { (trackId, loops) ->
                    val existingById = merged[trackId].orEmpty().associateBy { it.id }.toMutableMap()
                    loops.forEach { loop ->
                        val s = loop.sanitized()
                        existingById[s.id] = s
                    }
                    merged[trackId] = existingById.values.toList()
                }
                prefs[PreferencesKeys.SAVED_AB_LOOPS_JSON] = Json.encodeToString(merged)
            }
            if (bookmarkNotes.isNotEmpty()) {
                val merged = PreferencesSerialization.decodeStringMap(prefs[PreferencesKeys.BOOKMARK_NOTES_JSON]).toMutableMap()
                bookmarkNotes.forEach { (k, v) ->
                    if (k.isNotBlank() && v.isNotBlank()) merged[k] = v.trim()
                }
                prefs[PreferencesKeys.BOOKMARK_NOTES_JSON] = Json.encodeToString(merged)
            }
            if (playlistOverrides.isNotEmpty()) {
                val merged = PreferencesSerialization.decodePlaylistOverrides(prefs[PreferencesKeys.PLAYLIST_OVERRIDES_JSON]).toMutableMap()
                playlistOverrides.forEach { (k, v) -> merged[k] = v.sanitized() }
                prefs[PreferencesKeys.PLAYLIST_OVERRIDES_JSON] = Json.encodeToString(merged)
            }
            if (trackLinerNotes.isNotEmpty()) {
                val merged = PreferencesSerialization.decodeStringMap(prefs[PreferencesKeys.TRACK_LINER_NOTES_JSON]).toMutableMap()
                trackLinerNotes.forEach { (k, v) ->
                    if (k.isNotBlank() && v.isNotBlank()) merged[k] = v.trim()
                }
                prefs[PreferencesKeys.TRACK_LINER_NOTES_JSON] = Json.encodeToString(merged)
            }
            if (pinnedPlaylistIds.isNotEmpty()) {
                val merged = PreferencesSerialization.decodeLongSet(prefs[PreferencesKeys.PINNED_PLAYLIST_IDS_JSON]).toMutableSet()
                merged.addAll(pinnedPlaylistIds)
                prefs[PreferencesKeys.PINNED_PLAYLIST_IDS_JSON] = Json.encodeToString(merged.toList().sorted())
            }
        }
    }

    suspend fun restorePhase22PreferencesFromBackup(
        store: DataStore<Preferences>,
        crossfadeCurvePreset: String? = null,
        fadeOnPauseEnabled: Boolean? = null,
        tubeWarmthStrength: Float? = null,
        roomAmbienceStrength: Float? = null,
        albumTags: Map<String, List<String>> = emptyMap(),
        historyTimestamps: Map<String, Long> = emptyMap(),
        silenceAwareTransitionsEnabled: Boolean? = null
    ) {
        store.edit { prefs ->
            if (!crossfadeCurvePreset.isNullOrBlank()) {
                prefs[PreferencesKeys.CROSSFADE_CURVE_PRESET] = CrossfadeCurvePreset.fromStored(crossfadeCurvePreset).name
            }
            if (fadeOnPauseEnabled != null) prefs[PreferencesKeys.FADE_ON_PAUSE_ENABLED] = fadeOnPauseEnabled
            if (silenceAwareTransitionsEnabled != null) prefs[PreferencesKeys.SILENCE_AWARE_TRANSITIONS] = silenceAwareTransitionsEnabled
            if (tubeWarmthStrength != null && tubeWarmthStrength.isFinite()) {
                prefs[PreferencesKeys.TUBE_WARMTH_STRENGTH] = tubeWarmthStrength.coerceIn(0f, 1f)
            }
            if (roomAmbienceStrength != null && roomAmbienceStrength.isFinite()) {
                prefs[PreferencesKeys.ROOM_AMBIENCE_STRENGTH] = roomAmbienceStrength.coerceIn(0f, 1f)
            }
            if (albumTags.isNotEmpty()) {
                val merged = PreferencesSerialization.decodeAlbumTags(prefs[PreferencesKeys.ALBUM_TAGS_JSON]).toMutableMap()
                albumTags.forEach { (k, tags) ->
                    val clean = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(12)
                    if (k.isNotBlank() && clean.isNotEmpty()) merged[k] = clean
                }
                prefs[PreferencesKeys.ALBUM_TAGS_JSON] = Json.encodeToString(merged)
            }
            if (historyTimestamps.isNotEmpty()) {
                val merged = PreferencesSerialization.decodeHistoryTimestamps(prefs[PreferencesKeys.HISTORY_TIMESTAMPS_JSON]).toMutableMap()
                historyTimestamps.forEach { (id, ts) ->
                    val prev = merged[id] ?: 0L
                    if (id.isNotBlank() && ts > prev) merged[id] = ts
                }
                prefs[PreferencesKeys.HISTORY_TIMESTAMPS_JSON] = Json.encodeToString(merged)
            }
        }
    }

    suspend fun restorePhase23PreferencesFromBackup(
        store: DataStore<Preferences>,
        loudnessMatchedEqAb: Boolean? = null,
        subBassMonoCutoffHz: Int? = null,
        spatialSoundstagePreset: String? = null
    ) {
        store.edit { prefs ->
            if (loudnessMatchedEqAb != null) prefs[PreferencesKeys.LOUDNESS_MATCHED_EQ_AB] = loudnessMatchedEqAb
            if (subBassMonoCutoffHz != null) {
                prefs[PreferencesKeys.SUB_BASS_MONO_CUTOFF_HZ] = sanitizeSubBassMonoCutoffHz(subBassMonoCutoffHz)
            }
            if (!spatialSoundstagePreset.isNullOrBlank()) {
                prefs[PreferencesKeys.SPATIAL_SOUNDSTAGE_PRESET] = SpatialSoundstagePreset.fromStored(spatialSoundstagePreset).name
            }
        }
    }

    suspend fun restorePhase24PreferencesFromBackup(
        store: DataStore<Preferences>,
        tiltEqDb: Float? = null,
        volumeCapDb: Float? = null,
        stereoSwapChannels: Boolean? = null,
        phaseInvertEnabled: Boolean? = null,
        eqSnapshotSlotA: String? = null,
        eqSnapshotSlotB: String? = null,
        radioMoodLock: String? = null,
        radioSkippedArtists: List<String> = emptyList()
    ) {
        store.edit { prefs ->
            if (tiltEqDb != null) prefs[PreferencesKeys.TILT_EQ_DB] = sanitizeTiltEqDb(tiltEqDb)
            if (volumeCapDb != null) prefs[PreferencesKeys.VOLUME_CAP_DB] = sanitizeVolumeCapDb(volumeCapDb)
            if (stereoSwapChannels != null) prefs[PreferencesKeys.STEREO_SWAP_CHANNELS] = stereoSwapChannels
            if (phaseInvertEnabled != null) prefs[PreferencesKeys.PHASE_INVERT_ENABLED] = phaseInvertEnabled
            decodeEqSnapshotSlot(eqSnapshotSlotA)?.let {
                prefs[PreferencesKeys.EQ_SNAPSHOT_SLOT_A_JSON] = Json.encodeToString(it)
            }
            decodeEqSnapshotSlot(eqSnapshotSlotB)?.let {
                prefs[PreferencesKeys.EQ_SNAPSHOT_SLOT_B_JSON] = Json.encodeToString(it)
            }
            if (radioMoodLock != null) {
                val clean = radioMoodLock.trim()
                if (clean.isNotEmpty()) prefs[PreferencesKeys.RADIO_MOOD_LOCK] = clean
                else prefs.remove(PreferencesKeys.RADIO_MOOD_LOCK)
            }
            if (radioSkippedArtists.isNotEmpty()) {
                val existing = PreferencesSerialization.decodeStringSet(prefs[PreferencesKeys.RADIO_SKIPPED_ARTISTS_JSON].orEmpty())
                val merged = (existing + radioSkippedArtists.map { it.trim() }.filter { it.isNotEmpty() }).toList().sorted()
                prefs[PreferencesKeys.RADIO_SKIPPED_ARTISTS_JSON] = Json.encodeToString(merged)
            }
        }
    }
}
