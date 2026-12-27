package com.example.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.example.data.model.AlbumTrimConfig
import com.example.data.model.BottomNavTabConfig
import com.example.data.model.HomeSectionConfig
import com.example.data.model.MAX_ALBUM_TRIMS
import com.example.data.model.MAX_AB_LOOPS_PER_TRACK
import com.example.data.model.MAX_AB_LOOP_TRACKS
import com.example.data.model.MAX_BOOKMARK_NOTES
import com.example.data.model.MAX_LINER_NOTE_LENGTH
import com.example.data.model.MAX_PLAYLIST_OVERRIDES
import com.example.data.model.MAX_TRACK_AUDIO_MEMORY_ENTRIES
import com.example.data.model.MAX_TRACK_LINER_NOTES
import com.example.data.model.PlaylistPlaybackOverride
import com.example.data.model.RouteErgonomicsProfile
import com.example.data.model.NightScheduleConfig
import com.example.data.model.NightScheduleTarget
import com.example.data.model.SavedAbLoop
import com.example.data.model.ThemePresetBundle
import com.example.data.model.TrackAudioMemory
import com.example.data.model.bookmarkNoteKey
import com.example.data.model.defaultBottomNavTabs
import com.example.data.model.defaultHomeLayout
import com.example.data.model.normalizeBottomNavTabs
import com.example.data.model.normalizeGenreKey
import com.example.data.model.sanitizeHexColorOrNull
import com.example.ui.util.ThemePresetCodec
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Pure JSON decoders and DataStore mutation helpers for Studio Customizations,
 * theme overrides, audio memory, genre EQ bindings, named A-B loops, and bookmark notes.
 */
internal object PreferencesSerialization {

    fun decodeStringSet(raw: String): Set<String> =
        if (raw.isNotBlank()) runCatching { Json.decodeFromString<List<String>>(raw).toSet() }.getOrDefault(emptySet())
        else emptySet()

    fun decodeStringList(raw: String): List<String> =
        if (raw.isNotBlank()) runCatching { Json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
        else emptyList()

    fun decodeDspBands(raw: String): List<Int> =
        if (raw.isNotBlank()) {
            val parsed = raw.split(',').mapNotNull { it.trim().toIntOrNull() }
            if (parsed.size == 10) parsed else List(10) { idx -> parsed.getOrElse(idx) { 0 } }
        } else List(10) { 0 }

    fun decodeHomeLayout(raw: String): List<HomeSectionConfig> =
        if (raw.isNotBlank()) {
            runCatching { Json.decodeFromString<List<HomeSectionConfig>>(raw) }
                .getOrElse { defaultHomeLayout() }
                .let { saved ->
                    val existingKeys = saved.map { it.key }.toSet()
                    val missing = defaultHomeLayout().filterNot { existingKeys.contains(it.key) }
                    (saved + missing).ifEmpty { defaultHomeLayout() }
                }
        } else defaultHomeLayout()

    fun decodeBottomNavTabs(raw: String?): List<BottomNavTabConfig> =
        raw?.takeIf { it.isNotBlank() }?.let {
            runCatching { Json.decodeFromString<List<BottomNavTabConfig>>(it) }
                .getOrDefault(defaultBottomNavTabs())
                .let { tabs -> normalizeBottomNavTabs(tabs) }
        } ?: defaultBottomNavTabs()

    fun decodeNightSchedule(raw: String?): NightScheduleConfig =
        raw?.takeIf { it.isNotBlank() }?.let {
            runCatching { Json.decodeFromString<NightScheduleConfig>(it).sanitized() }
                .getOrDefault(NightScheduleConfig())
        } ?: NightScheduleConfig()

    fun decodeStringMap(raw: String?): Map<String, String> =
        raw?.takeIf { it.isNotBlank() }?.let {
            runCatching { Json.decodeFromString<Map<String, String>>(it) }.getOrDefault(emptyMap())
        } ?: emptyMap()

    fun decodeTrackAudioMemory(raw: String?): Map<String, TrackAudioMemory> =
        raw?.takeIf { it.isNotBlank() }?.let {
            runCatching {
                Json.decodeFromString<Map<String, TrackAudioMemory>>(it)
                    .mapValues { (_, v) -> v.sanitized() }
            }.getOrDefault(emptyMap())
        } ?: emptyMap()

    fun decodeSavedAbLoops(raw: String?): Map<String, List<SavedAbLoop>> =
        raw?.takeIf { it.isNotBlank() }?.let {
            runCatching {
                Json.decodeFromString<Map<String, List<SavedAbLoop>>>(it)
                    .mapValues { (_, list) -> list.map { loop -> loop.sanitized() } }
            }.getOrDefault(emptyMap())
        } ?: emptyMap()

    fun decodeAlbumTrims(raw: String?): Map<String, AlbumTrimConfig> =
        raw?.takeIf { it.isNotBlank() }?.let {
            runCatching {
                Json.decodeFromString<Map<String, AlbumTrimConfig>>(it)
                    .mapValues { (_, cfg) -> cfg.sanitized() }
            }.getOrDefault(emptyMap())
        } ?: emptyMap()

    fun decodeRouteErgonomics(raw: String?): Map<String, RouteErgonomicsProfile> =
        raw?.takeIf { it.isNotBlank() }?.let {
            runCatching {
                Json.decodeFromString<Map<String, RouteErgonomicsProfile>>(it)
                    .mapValues { (_, cfg) -> cfg.sanitized() }
            }.getOrDefault(emptyMap())
        } ?: emptyMap()

    fun decodePlaylistOverrides(raw: String?): Map<Long, PlaylistPlaybackOverride> =
        raw?.takeIf { it.isNotBlank() }?.let {
            runCatching {
                Json.decodeFromString<Map<String, PlaylistPlaybackOverride>>(it)
                    .entries.mapNotNull { (k, v) -> k.toLongOrNull()?.let { id -> id to v.sanitized() } }
                    .toMap()
            }.getOrDefault(emptyMap())
        } ?: emptyMap()

    suspend fun saveCustomThemePreset(store: DataStore<Preferences>, bundle: ThemePresetBundle) {
        val safe = bundle.sanitized().copy(isBuiltIn = false)
        store.edit { prefs ->
            val current = ThemePresetCodec.decodeCustomPresetList(prefs[PreferencesKeys.CUSTOM_THEME_PRESETS].orEmpty())
            val updated = listOf(safe) + current.filterNot { it.name.equals(safe.name, ignoreCase = true) }
            prefs[PreferencesKeys.CUSTOM_THEME_PRESETS] = ThemePresetCodec.encodeCustomPresetList(updated)
        }
    }

    suspend fun deleteCustomThemePreset(store: DataStore<Preferences>, name: String) {
        store.edit { prefs ->
            val current = ThemePresetCodec.decodeCustomPresetList(prefs[PreferencesKeys.CUSTOM_THEME_PRESETS].orEmpty())
            val updated = current.filterNot { it.name.equals(name, ignoreCase = true) }
            prefs[PreferencesKeys.CUSTOM_THEME_PRESETS] = ThemePresetCodec.encodeCustomPresetList(updated)

            val currentOverrides = decodeStringMap(prefs[PreferencesKeys.COLLECTION_THEME_OVERRIDES_JSON])
            val pruned = currentOverrides.filterValues { !it.equals(name, ignoreCase = true) }
            if (pruned.size != currentOverrides.size) {
                prefs[PreferencesKeys.COLLECTION_THEME_OVERRIDES_JSON] = Json.encodeToString(pruned)
            }

            val currentSchedule = prefs[PreferencesKeys.NIGHT_SCHEDULE_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { Json.decodeFromString<NightScheduleConfig>(raw).sanitized() }.getOrNull()
            }
            if (currentSchedule != null && currentSchedule.presetName.equals(name, ignoreCase = true)) {
                prefs[PreferencesKeys.NIGHT_SCHEDULE_JSON] = Json.encodeToString(
                    currentSchedule.copy(target = NightScheduleTarget.AMOLED_ONLY, presetName = null)
                )
            }
        }
    }

    suspend fun applyThemePresetBundle(store: DataStore<Preferences>, bundle: ThemePresetBundle) {
        val safe = bundle.sanitized()
        val encodedTabs = Json.encodeToString(safe.bottomNavTabsConfig)
        store.edit { prefs ->
            prefs[PreferencesKeys.THEME_MODE] = safe.themeMode.name
            prefs[PreferencesKeys.USE_MATERIAL_YOU] = safe.useMaterialYou
            prefs[PreferencesKeys.STUDIO_ACCENT_PRESET] = safe.studioAccentPreset.name
            val cleanPrimary = sanitizeHexColorOrNull(safe.customPrimaryHex)
            if (cleanPrimary != null) prefs[PreferencesKeys.CUSTOM_PRIMARY_HEX] = cleanPrimary else prefs.remove(PreferencesKeys.CUSTOM_PRIMARY_HEX)
            val cleanSecondary = sanitizeHexColorOrNull(safe.customSecondaryHex)
            if (cleanSecondary != null) prefs[PreferencesKeys.CUSTOM_SECONDARY_HEX] = cleanSecondary else prefs.remove(PreferencesKeys.CUSTOM_SECONDARY_HEX)
            prefs[PreferencesKeys.AMOLED_BLACK_ENABLED] = safe.amoledBlackEnabled
            prefs[PreferencesKeys.HIGH_CONTRAST_ENABLED] = safe.highContrastEnabled
            prefs[PreferencesKeys.REDUCE_MOTION_ENABLED] = safe.reduceMotionEnabled
            prefs[PreferencesKeys.AMBIENT_GLOW_INTENSITY] = safe.ambientGlowIntensity
            prefs[PreferencesKeys.APP_FONT_PRESET] = safe.appFontPreset.name
            prefs[PreferencesKeys.UI_TEXT_SCALE] = safe.uiTextScale
            prefs[PreferencesKeys.LYRICS_FONT_SCALE] = safe.lyricsFontScale
            prefs[PreferencesKeys.LYRICS_ALIGNMENT] = safe.lyricsAlignment.name
            prefs[PreferencesKeys.LYRICS_LINE_SPACING_SCALE] = safe.lyricsLineSpacingScale
            prefs[PreferencesKeys.LYRICS_FADE_INACTIVE_LINES] = safe.lyricsFadeInactiveLines
            prefs[PreferencesKeys.SEEK_BAR_STYLE] = safe.seekBarStyle.name
            prefs[PreferencesKeys.VISUALIZER_STYLE] = safe.visualizerStyle.name
            prefs[PreferencesKeys.MINI_PLAYER_STYLE] = safe.miniPlayerStyle.name
            prefs[PreferencesKeys.MINI_PLAYER_SHOW_PROGRESS] = safe.miniPlayerShowProgress
            prefs[PreferencesKeys.MINI_PLAYER_SHOW_FAVORITE] = safe.miniPlayerShowFavorite
            prefs[PreferencesKeys.HOME_CARD_DENSITY] = safe.homeCardDensity.name
            prefs[PreferencesKeys.BOTTOM_NAV_LABEL_MODE] = safe.bottomNavLabelMode.name
            prefs[PreferencesKeys.BOTTOM_NAV_TABS_CONFIG] = encodedTabs
            prefs[PreferencesKeys.SEEK_BACK_SECONDS] = safe.seekBackSeconds
            prefs[PreferencesKeys.SEEK_FORWARD_SECONDS] = safe.seekForwardSeconds
            prefs[PreferencesKeys.MINI_PLAYER_SWIPE_ACTION] = safe.miniPlayerSwipeAction.name
            prefs[PreferencesKeys.NOW_PLAYING_ARTWORK_SWIPE] = safe.nowPlayingArtworkSwipeEnabled
            prefs[PreferencesKeys.NOW_PLAYING_DOUBLE_TAP_SEEK] = safe.nowPlayingDoubleTapSeekEnabled
        }
    }

    suspend fun saveTrackAudioMemory(store: DataStore<Preferences>, trackId: String, memory: TrackAudioMemory) {
        if (trackId.isBlank()) return
        val safe = memory.sanitized()
        store.edit { prefs ->
            val current = decodeTrackAudioMemory(prefs[PreferencesKeys.PER_TRACK_AUDIO_MEMORY_JSON])
            val updated = LinkedHashMap<String, TrackAudioMemory>(current.size + 1)
            for ((k, v) in current) {
                if (k != trackId) updated[k] = v.sanitized()
            }
            if (!safe.isDefault) updated[trackId] = safe
            while (updated.size > MAX_TRACK_AUDIO_MEMORY_ENTRIES) {
                val oldestKey = updated.keys.firstOrNull() ?: break
                updated.remove(oldestKey)
            }
            prefs[PreferencesKeys.PER_TRACK_AUDIO_MEMORY_JSON] = Json.encodeToString(updated)
        }
    }

    suspend fun setGenreEqBinding(store: DataStore<Preferences>, genre: String, presetName: String?) {
        val key = normalizeGenreKey(genre)
        if (key.isEmpty()) return
        store.edit { prefs ->
            val updated = decodeStringMap(prefs[PreferencesKeys.GENRE_EQ_BINDINGS_JSON]).toMutableMap()
            val cleanPreset = presetName?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanPreset != null) updated[key] = cleanPreset else updated.remove(key)
            prefs[PreferencesKeys.GENRE_EQ_BINDINGS_JSON] = Json.encodeToString(updated)
        }
    }

    suspend fun saveAbLoop(store: DataStore<Preferences>, trackId: String, loop: SavedAbLoop) {
        if (trackId.isBlank()) return
        val safe = loop.sanitized()
        store.edit { prefs ->
            val current = decodeSavedAbLoops(prefs[PreferencesKeys.SAVED_AB_LOOPS_JSON])
            val updatedMap = LinkedHashMap<String, List<SavedAbLoop>>(current.size + 1)
            for ((k, v) in current) {
                if (k != trackId) updatedMap[k] = v
            }
            val trackLoops = current[trackId].orEmpty().filterNot { it.id == safe.id } + safe
            updatedMap[trackId] = trackLoops.takeLast(MAX_AB_LOOPS_PER_TRACK)
            while (updatedMap.size > MAX_AB_LOOP_TRACKS) {
                val oldest = updatedMap.keys.firstOrNull() ?: break
                updatedMap.remove(oldest)
            }
            prefs[PreferencesKeys.SAVED_AB_LOOPS_JSON] = Json.encodeToString(updatedMap)
        }
    }

    suspend fun deleteAbLoop(store: DataStore<Preferences>, trackId: String, loopId: String) {
        store.edit { prefs ->
            val current = decodeSavedAbLoops(prefs[PreferencesKeys.SAVED_AB_LOOPS_JSON]).toMutableMap()
            val remaining = current[trackId].orEmpty().filterNot { it.id == loopId }
            if (remaining.isEmpty()) current.remove(trackId) else current[trackId] = remaining
            prefs[PreferencesKeys.SAVED_AB_LOOPS_JSON] = Json.encodeToString(current)
        }
    }

    suspend fun setBookmarkNote(store: DataStore<Preferences>, trackId: String, positionMs: Long, note: String?) {
        val key = bookmarkNoteKey(trackId, positionMs)
        store.edit { prefs ->
            val current = decodeStringMap(prefs[PreferencesKeys.BOOKMARK_NOTES_JSON])
            val updated = LinkedHashMap<String, String>(current.size + 1)
            for ((k, v) in current) {
                if (k != key) updated[k] = v
            }
            val clean = note?.trim()?.take(240).orEmpty()
            if (clean.isNotEmpty()) updated[key] = clean
            while (updated.size > MAX_BOOKMARK_NOTES) {
                val oldest = updated.keys.firstOrNull() ?: break
                updated.remove(oldest)
            }
            prefs[PreferencesKeys.BOOKMARK_NOTES_JSON] = Json.encodeToString(updated)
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
                val existing = ThemePresetCodec.decodeCustomPresetList(prefs[PreferencesKeys.CUSTOM_THEME_PRESETS].orEmpty())
                val mergedByName = LinkedHashMap<String, ThemePresetBundle>()
                existing.forEach { mergedByName[it.name.lowercase()] = it }
                customThemePresets.forEach { mergedByName[it.name.lowercase()] = it.sanitized().copy(isBuiltIn = false) }
                prefs[PreferencesKeys.CUSTOM_THEME_PRESETS] = ThemePresetCodec.encodeCustomPresetList(mergedByName.values.toList())
            }
            if (genreEqBindings.isNotEmpty()) {
                val merged = decodeStringMap(prefs[PreferencesKeys.GENRE_EQ_BINDINGS_JSON]).toMutableMap()
                genreEqBindings.forEach { (k, v) ->
                    val nk = normalizeGenreKey(k)
                    if (nk.isNotEmpty() && v.isNotBlank()) merged[nk] = v.trim()
                }
                prefs[PreferencesKeys.GENRE_EQ_BINDINGS_JSON] = Json.encodeToString(merged)
            }
            if (perTrackAudioMemory.isNotEmpty()) {
                val merged = decodeTrackAudioMemory(prefs[PreferencesKeys.PER_TRACK_AUDIO_MEMORY_JSON]).toMutableMap()
                perTrackAudioMemory.forEach { (k, v) ->
                    val clean = v.sanitized()
                    if (!clean.isDefault) merged[k] = clean
                }
                prefs[PreferencesKeys.PER_TRACK_AUDIO_MEMORY_JSON] = Json.encodeToString(merged.entries.take(MAX_TRACK_AUDIO_MEMORY_ENTRIES).associate { it.key to it.value })
            }
            if (collectionThemeOverrides.isNotEmpty()) {
                val merged = decodeStringMap(prefs[PreferencesKeys.COLLECTION_THEME_OVERRIDES_JSON]).toMutableMap()
                merged.putAll(collectionThemeOverrides)
                prefs[PreferencesKeys.COLLECTION_THEME_OVERRIDES_JSON] = Json.encodeToString(merged)
            }
            if (savedAbLoops.isNotEmpty()) {
                val merged = decodeSavedAbLoops(prefs[PreferencesKeys.SAVED_AB_LOOPS_JSON]).toMutableMap()
                savedAbLoops.forEach { (trackId, loops) ->
                    val combined = (merged[trackId].orEmpty() + loops.map { it.sanitized() }).distinctBy { it.id }
                    merged[trackId] = combined.takeLast(MAX_AB_LOOPS_PER_TRACK)
                }
                prefs[PreferencesKeys.SAVED_AB_LOOPS_JSON] = Json.encodeToString(merged)
            }
            if (bookmarkNotes.isNotEmpty()) {
                val merged = decodeStringMap(prefs[PreferencesKeys.BOOKMARK_NOTES_JSON]).toMutableMap()
                merged.putAll(bookmarkNotes.filterValues { it.isNotBlank() })
                prefs[PreferencesKeys.BOOKMARK_NOTES_JSON] = Json.encodeToString(merged)
            }
            if (playlistOverrides.isNotEmpty()) {
                val merged = decodePlaylistOverrides(prefs[PreferencesKeys.PLAYLIST_OVERRIDES_JSON])
                    .mapKeys { it.key.toString() }
                    .toMutableMap()
                playlistOverrides.forEach { (id, ov) ->
                    val safe = ov.sanitized()
                    if (!safe.isDefault) merged[id.toString()] = safe
                }
                prefs[PreferencesKeys.PLAYLIST_OVERRIDES_JSON] = Json.encodeToString(
                    merged.entries.take(MAX_PLAYLIST_OVERRIDES).associate { it.key to it.value }
                )
            }
            if (trackLinerNotes.isNotEmpty()) {
                val merged = decodeStringMap(prefs[PreferencesKeys.TRACK_LINER_NOTES_JSON]).toMutableMap()
                trackLinerNotes.forEach { (id, note) ->
                    val clean = note.trim().take(MAX_LINER_NOTE_LENGTH)
                    if (id.isNotBlank() && clean.isNotEmpty()) merged[id] = clean
                }
                prefs[PreferencesKeys.TRACK_LINER_NOTES_JSON] = Json.encodeToString(
                    merged.entries.take(MAX_TRACK_LINER_NOTES).associate { it.key to it.value }
                )
            }
            if (pinnedPlaylistIds.isNotEmpty()) {
                val merged = decodeLongSet(prefs[PreferencesKeys.PINNED_PLAYLIST_IDS_JSON]).toMutableSet()
                merged.addAll(pinnedPlaylistIds)
                prefs[PreferencesKeys.PINNED_PLAYLIST_IDS_JSON] = Json.encodeToString(merged.toList())
            }
        }
    }

    suspend fun setAlbumTrim(store: DataStore<Preferences>, albumKey: String, config: AlbumTrimConfig) {
        val cleanKey = albumKey.trim()
        if (cleanKey.isEmpty()) return
        val safe = config.sanitized()
        store.edit { prefs ->
            val current = decodeAlbumTrims(prefs[PreferencesKeys.ALBUM_TRIMS_JSON])
            val updated = LinkedHashMap<String, AlbumTrimConfig>(current.size + 1)
            for ((k, v) in current) {
                if (k != cleanKey) updated[k] = v
            }
            if (!safe.isDefault) updated[cleanKey] = safe
            while (updated.size > MAX_ALBUM_TRIMS) {
                val oldest = updated.keys.firstOrNull() ?: break
                updated.remove(oldest)
            }
            prefs[PreferencesKeys.ALBUM_TRIMS_JSON] = Json.encodeToString(updated)
        }
    }

    suspend fun setRouteErgonomicsProfile(
        store: DataStore<Preferences>,
        routeName: String,
        profile: RouteErgonomicsProfile
    ) {
        val cleanRoute = routeName.trim()
        if (cleanRoute.isEmpty()) return
        val safe = profile.sanitized()
        store.edit { prefs ->
            val updated = decodeRouteErgonomics(prefs[PreferencesKeys.ROUTE_ERGONOMICS_JSON]).toMutableMap()
            updated[cleanRoute] = safe
            prefs[PreferencesKeys.ROUTE_ERGONOMICS_JSON] = Json.encodeToString(updated)
        }
    }

    suspend fun setPlaylistOverride(
        store: DataStore<Preferences>,
        playlistId: Long,
        override: PlaylistPlaybackOverride
    ) {
        val safe = override.sanitized()
        store.edit { prefs ->
            val current = decodePlaylistOverrides(prefs[PreferencesKeys.PLAYLIST_OVERRIDES_JSON])
            val updated = LinkedHashMap<String, PlaylistPlaybackOverride>(current.size + 1)
            for ((k, v) in current) {
                if (k != playlistId) updated[k.toString()] = v
            }
            if (!safe.isDefault) updated[playlistId.toString()] = safe
            while (updated.size > MAX_PLAYLIST_OVERRIDES) {
                val oldest = updated.keys.firstOrNull() ?: break
                updated.remove(oldest)
            }
            prefs[PreferencesKeys.PLAYLIST_OVERRIDES_JSON] = Json.encodeToString(updated)
        }
    }

    suspend fun setTrackLinerNote(store: DataStore<Preferences>, trackId: String, note: String?) {
        if (trackId.isBlank()) return
        val clean = note?.trim()?.take(MAX_LINER_NOTE_LENGTH).orEmpty()
        store.edit { prefs ->
            val current = decodeStringMap(prefs[PreferencesKeys.TRACK_LINER_NOTES_JSON])
            val updated = LinkedHashMap<String, String>(current.size + 1)
            for ((k, v) in current) {
                if (k != trackId) updated[k] = v
            }
            if (clean.isNotEmpty()) updated[trackId] = clean
            while (updated.size > MAX_TRACK_LINER_NOTES) {
                val oldest = updated.keys.firstOrNull() ?: break
                updated.remove(oldest)
            }
            prefs[PreferencesKeys.TRACK_LINER_NOTES_JSON] = Json.encodeToString(updated)
        }
    }

    fun decodeLongSet(raw: String?): Set<Long> {
        if (raw.isNullOrBlank()) return emptySet()
        return runCatching { Json.decodeFromString<List<Long>>(raw).toSet() }.getOrDefault(emptySet())
    }

    suspend fun togglePinnedPlaylist(store: DataStore<Preferences>, playlistId: Long) {
        store.edit { prefs ->
            val current = decodeLongSet(prefs[PreferencesKeys.PINNED_PLAYLIST_IDS_JSON]).toMutableSet()
            if (!current.add(playlistId)) current.remove(playlistId)
            prefs[PreferencesKeys.PINNED_PLAYLIST_IDS_JSON] = Json.encodeToString(current.toList())
        }
    }

    suspend fun setLastBackupTimestampMs(store: DataStore<Preferences>, timestampMs: Long) {
        store.edit { prefs ->
            prefs[PreferencesKeys.LAST_BACKUP_TIMESTAMP_MS] = timestampMs.coerceAtLeast(0L)
        }
    }
}
