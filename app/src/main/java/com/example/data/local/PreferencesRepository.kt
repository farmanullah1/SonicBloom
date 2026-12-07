package com.example.data.local

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ArtworkStageMode
import com.example.data.model.HomeSectionConfig
import com.example.data.model.RepeatModeOption
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.TrackSortOption
import com.example.data.model.defaultHomeLayout
import com.example.data.model.ErrorSeverity
import com.example.diagnostics.AppErrorLogger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.sonicBloomDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sonicbloom_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

private fun Float?.sanitizeFloat(min: Float, max: Float, fallback: Float): Float {
    val finite = this?.takeIf { it.isFinite() } ?: fallback
    return finite.coerceIn(min, max)
}

data class PlayerPreferences(
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val skipSilenceEnabled: Boolean = false,
    val stereoBalance: Float = 0.0f,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val eqEnabled: Boolean = false,
    val eqPresetName: String = "Flat",
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useMaterialYou: Boolean = false,
    val studioAccentPreset: StudioAccentPreset = StudioAccentPreset.CORAL,
    val sortOption: TrackSortOption = TrackSortOption.TITLE,
    val sortAscending: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val volumeNormalizationEnabled: Boolean = false,
    val minTrackDurationSec: Int = 0,
    val excludedFolders: Set<String> = emptySet(),
    val bluetoothAutoPlayEnabled: Boolean = false,
    val keepScreenOnNowPlaying: Boolean = false,
    val preampGainDb: Float = 0.0f,
    val monoDownmixEnabled: Boolean = false,
    val artworkStageMode: ArtworkStageMode = ArtworkStageMode.COVER,
    val sleepTimerFadeOut: Boolean = true,
    val infiniteRadioEnabled: Boolean = false,
    val shakeToSkipEnabled: Boolean = false,
    val recentSearchQueries: List<String> = emptyList(),
    val dspBandLevelsMb: List<Int> = List(10) { 0 },
    val stereoWidth: Float = 1.0f,
    val autoSwitchDeviceEq: Boolean = true,
    val zeroGapAlbumMode: Boolean = true,
    val softResumeFadeIn: Boolean = true,
    val reduceMotionEnabled: Boolean = false,
    val homeLayoutConfig: List<HomeSectionConfig> = defaultHomeLayout(),
    val sleepTimerAutoBookmark: Boolean = false,
    val replayGainAlbumMode: Boolean = false
)

data class PlaybackSessionSnapshot(
    val queueTrackIds: List<String> = emptyList(),
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val lastTrackTitle: String = "",
    val lastTrackArtist: String = "",
    val lastTrackArtUri: String? = null,
    val lastIsPlaying: Boolean = false,
    val queueHistoryIds: List<String> = emptyList()
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val PLAYBACK_PITCH = floatPreferencesKey("playback_pitch")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence_enabled")
        val STEREO_BALANCE = floatPreferencesKey("stereo_balance")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val VIRTUALIZER_STRENGTH = intPreferencesKey("virtualizer_strength")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_MATERIAL_YOU = booleanPreferencesKey("use_material_you")
        val STUDIO_ACCENT_PRESET = stringPreferencesKey("studio_accent_preset")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val SORT_ASCENDING = booleanPreferencesKey("sort_ascending")

        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val VOLUME_NORMALIZATION = booleanPreferencesKey("volume_normalization")
        val MIN_TRACK_DURATION_SEC = intPreferencesKey("min_track_duration_sec")
        val EXCLUDED_FOLDERS = stringPreferencesKey("excluded_folders_json")
        val BLUETOOTH_AUTO_PLAY = booleanPreferencesKey("bluetooth_auto_play_enabled")
        val KEEP_SCREEN_ON_NOW_PLAYING = booleanPreferencesKey("keep_screen_on_now_playing")
        val PREAMP_GAIN_DB = floatPreferencesKey("preamp_gain_db")
        val MONO_DOWNMIX = booleanPreferencesKey("mono_downmix_enabled")
        val ARTWORK_STAGE_MODE = stringPreferencesKey("artwork_stage_mode")
        val SLEEP_TIMER_FADE_OUT = booleanPreferencesKey("sleep_timer_fade_out")
        val INFINITE_RADIO = booleanPreferencesKey("infinite_radio_enabled")
        val SHAKE_TO_SKIP = booleanPreferencesKey("shake_to_skip_enabled")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches_json")
        val DSP_BAND_LEVELS = stringPreferencesKey("dsp_band_levels_csv")
        val STEREO_WIDTH = floatPreferencesKey("stereo_width")
        val AUTO_SWITCH_DEVICE_EQ = booleanPreferencesKey("auto_switch_device_eq")
        val ZERO_GAP_ALBUM_MODE = booleanPreferencesKey("zero_gap_album_mode")
        val SOFT_RESUME_FADE_IN = booleanPreferencesKey("soft_resume_fade_in")
        val REDUCE_MOTION_ENABLED = booleanPreferencesKey("reduce_motion_enabled")
        val HOME_LAYOUT_CONFIG = stringPreferencesKey("home_layout_config_json")

        val SESSION_QUEUE_IDS = stringPreferencesKey("session_queue_ids")
        val SESSION_CURRENT_INDEX = intPreferencesKey("session_current_index")
        val SESSION_POSITION_MS = longPreferencesKey("session_position_ms")
        val SESSION_LAST_TITLE = stringPreferencesKey("session_last_title")
        val SESSION_LAST_ARTIST = stringPreferencesKey("session_last_artist")
        val SESSION_LAST_ART_URI = stringPreferencesKey("session_last_art_uri")
        val SESSION_LAST_IS_PLAYING = booleanPreferencesKey("session_last_is_playing")
        val SESSION_QUEUE_HISTORY_IDS = stringPreferencesKey("session_queue_history_ids")
        val SLEEP_TIMER_AUTO_BOOKMARK = booleanPreferencesKey("sleep_timer_auto_bookmark")
        val REPLAYGAIN_ALBUM_MODE = booleanPreferencesKey("replaygain_album_mode")
    }

    val preferences: Flow<PlayerPreferences> = context.sonicBloomDataStore.data
        .catch { exception ->
            if (exception is IOException || exception is CorruptionException) {
                AppErrorLogger.logNonFatal(
                    component = "PreferencesRepository",
                    message = "Failed to read preferences DataStore; using defaults.",
                    throwable = exception,
                    severity = ErrorSeverity.WARNING
                )
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val repeatMode = runCatching {
                RepeatModeOption.valueOf(prefs[Keys.REPEAT_MODE] ?: RepeatModeOption.OFF.name)
            }.getOrDefault(RepeatModeOption.OFF)

            val themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM)

            val sortOption = runCatching {
                TrackSortOption.valueOf(prefs[Keys.SORT_OPTION] ?: TrackSortOption.TITLE.name)
            }.getOrDefault(TrackSortOption.TITLE)

            val rawExcluded = prefs[Keys.EXCLUDED_FOLDERS].orEmpty()
            val excludedFolders = if (rawExcluded.isNotBlank()) {
                runCatching { Json.decodeFromString<List<String>>(rawExcluded).toSet() }
                    .getOrDefault(emptySet())
            } else {
                emptySet()
            }

            val accentPreset = runCatching {
                StudioAccentPreset.valueOf(prefs[Keys.STUDIO_ACCENT_PRESET] ?: StudioAccentPreset.CORAL.name)
            }.getOrDefault(StudioAccentPreset.CORAL)

            val stageMode = runCatching {
                ArtworkStageMode.valueOf(prefs[Keys.ARTWORK_STAGE_MODE] ?: ArtworkStageMode.COVER.name)
            }.getOrDefault(ArtworkStageMode.COVER)

            val rawRecentSearches = prefs[Keys.RECENT_SEARCHES].orEmpty()
            val recentSearches = if (rawRecentSearches.isNotBlank()) {
                runCatching { Json.decodeFromString<List<String>>(rawRecentSearches) }
                    .getOrDefault(emptyList())
            } else {
                emptyList()
            }

            val rawDspBands = prefs[Keys.DSP_BAND_LEVELS].orEmpty()
            val dspBands = if (rawDspBands.isNotBlank()) {
                val parsed = rawDspBands.split(',').mapNotNull { it.trim().toIntOrNull() }
                if (parsed.size == 10) parsed else List(10) { idx -> parsed.getOrElse(idx) { 0 } }
            } else {
                List(10) { 0 }
            }

            val rawHomeLayout = prefs[Keys.HOME_LAYOUT_CONFIG].orEmpty()
            val homeLayout = if (rawHomeLayout.isNotBlank()) {
                runCatching { Json.decodeFromString<List<HomeSectionConfig>>(rawHomeLayout) }
                    .getOrElse { defaultHomeLayout() }
                    .let { saved ->
                        val existingKeys = saved.map { it.key }.toSet()
                        val missing = defaultHomeLayout().filterNot { existingKeys.contains(it.key) }
                        (saved + missing).ifEmpty { defaultHomeLayout() }
                    }
            } else {
                defaultHomeLayout()
            }

            PlayerPreferences(
                playbackSpeed = prefs[Keys.PLAYBACK_SPEED].sanitizeFloat(0.5f, 2.0f, 1.0f),
                playbackPitch = prefs[Keys.PLAYBACK_PITCH].sanitizeFloat(0.5f, 2.0f, 1.0f),
                skipSilenceEnabled = prefs[Keys.SKIP_SILENCE] ?: false,
                stereoBalance = prefs[Keys.STEREO_BALANCE].sanitizeFloat(-1.0f, 1.0f, 0.0f),
                shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
                repeatMode = repeatMode,
                eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
                eqPresetName = prefs[Keys.EQ_PRESET] ?: "Flat",
                bassBoostStrength = (prefs[Keys.BASS_BOOST] ?: 0).coerceIn(0, 1000),
                virtualizerStrength = (prefs[Keys.VIRTUALIZER_STRENGTH] ?: 0).coerceIn(0, 1000),
                themeMode = themeMode,
                useMaterialYou = prefs[Keys.USE_MATERIAL_YOU] ?: false,
                studioAccentPreset = accentPreset,
                sortOption = sortOption,
                sortAscending = prefs[Keys.SORT_ASCENDING] ?: true,
                crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 12),
                volumeNormalizationEnabled = prefs[Keys.VOLUME_NORMALIZATION] ?: false,
                minTrackDurationSec = (prefs[Keys.MIN_TRACK_DURATION_SEC] ?: 0).coerceAtLeast(0),
                excludedFolders = excludedFolders,
                bluetoothAutoPlayEnabled = prefs[Keys.BLUETOOTH_AUTO_PLAY] ?: false,
                keepScreenOnNowPlaying = prefs[Keys.KEEP_SCREEN_ON_NOW_PLAYING] ?: false,
                preampGainDb = prefs[Keys.PREAMP_GAIN_DB].sanitizeFloat(-12.0f, 12.0f, 0.0f),
                monoDownmixEnabled = prefs[Keys.MONO_DOWNMIX] ?: false,
                artworkStageMode = stageMode,
                sleepTimerFadeOut = prefs[Keys.SLEEP_TIMER_FADE_OUT] ?: true,
                infiniteRadioEnabled = prefs[Keys.INFINITE_RADIO] ?: false,
                shakeToSkipEnabled = prefs[Keys.SHAKE_TO_SKIP] ?: false,
                recentSearchQueries = recentSearches,
                dspBandLevelsMb = dspBands,
                stereoWidth = prefs[Keys.STEREO_WIDTH].sanitizeFloat(0.0f, 2.0f, 1.0f),
                autoSwitchDeviceEq = prefs[Keys.AUTO_SWITCH_DEVICE_EQ] ?: true,
                zeroGapAlbumMode = prefs[Keys.ZERO_GAP_ALBUM_MODE] ?: true,
                softResumeFadeIn = prefs[Keys.SOFT_RESUME_FADE_IN] ?: true,
                reduceMotionEnabled = prefs[Keys.REDUCE_MOTION_ENABLED] ?: false,
                homeLayoutConfig = homeLayout,
                sleepTimerAutoBookmark = prefs[Keys.SLEEP_TIMER_AUTO_BOOKMARK] ?: false,
                replayGainAlbumMode = prefs[Keys.REPLAYGAIN_ALBUM_MODE] ?: false
            )
        }

    val playbackSession: Flow<PlaybackSessionSnapshot> = context.sonicBloomDataStore.data
        .catch { exception ->
            if (exception is IOException || exception is CorruptionException) {
                AppErrorLogger.logNonFatal(
                    component = "PreferencesRepository",
                    message = "Failed to read playback session DataStore.",
                    throwable = exception,
                    severity = ErrorSeverity.WARNING
                )
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val rawIds = prefs[Keys.SESSION_QUEUE_IDS].orEmpty()
            val decodedIds = if (rawIds.isNotBlank()) {
                runCatching { Json.decodeFromString<List<String>>(rawIds) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val rawHistoryIds = prefs[Keys.SESSION_QUEUE_HISTORY_IDS].orEmpty()
            val decodedHistoryIds = if (rawHistoryIds.isNotBlank()) {
                runCatching { Json.decodeFromString<List<String>>(rawHistoryIds) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            PlaybackSessionSnapshot(
                queueTrackIds = decodedIds,
                currentIndex = prefs[Keys.SESSION_CURRENT_INDEX] ?: 0,
                positionMs = (prefs[Keys.SESSION_POSITION_MS] ?: 0L).coerceAtLeast(0L),
                lastTrackTitle = prefs[Keys.SESSION_LAST_TITLE].orEmpty(),
                lastTrackArtist = prefs[Keys.SESSION_LAST_ARTIST].orEmpty(),
                lastTrackArtUri = prefs[Keys.SESSION_LAST_ART_URI]?.takeIf { it.isNotBlank() },
                lastIsPlaying = prefs[Keys.SESSION_LAST_IS_PLAYING] ?: false,
                queueHistoryIds = decodedHistoryIds
            )
        }

    suspend fun getSavedPlaybackSession(): PlaybackSessionSnapshot = playbackSession.first()

    suspend fun savePlaybackSession(
        queueTrackIds: List<String>,
        currentIndex: Int,
        positionMs: Long,
        lastTrackTitle: String,
        lastTrackArtist: String,
        lastTrackArtUri: String?,
        isPlaying: Boolean,
        queueHistoryIds: List<String> = emptyList()
    ) {
        val encodedIds = Json.encodeToString(queueTrackIds)
        val encodedHistoryIds = Json.encodeToString(queueHistoryIds)
        context.sonicBloomDataStore.edit { prefs ->
            prefs[Keys.SESSION_QUEUE_IDS] = encodedIds
            prefs[Keys.SESSION_CURRENT_INDEX] = currentIndex.coerceAtLeast(0)
            prefs[Keys.SESSION_POSITION_MS] = positionMs.coerceAtLeast(0L)
            prefs[Keys.SESSION_LAST_TITLE] = lastTrackTitle
            prefs[Keys.SESSION_LAST_ARTIST] = lastTrackArtist
            if (lastTrackArtUri != null) {
                prefs[Keys.SESSION_LAST_ART_URI] = lastTrackArtUri
            } else {
                prefs.remove(Keys.SESSION_LAST_ART_URI)
            }
            prefs[Keys.SESSION_LAST_IS_PLAYING] = isPlaying
            prefs[Keys.SESSION_QUEUE_HISTORY_IDS] = encodedHistoryIds
        }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        val safe = speed.sanitizeFloat(0.5f, 2.0f, 1.0f)
        context.sonicBloomDataStore.edit { it[Keys.PLAYBACK_SPEED] = safe }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        context.sonicBloomDataStore.edit { it[Keys.SHUFFLE_ENABLED] = enabled }
    }

    suspend fun setRepeatMode(mode: RepeatModeOption) {
        context.sonicBloomDataStore.edit { it[Keys.REPEAT_MODE] = mode.name }
    }

    suspend fun setEqSettings(
        enabled: Boolean,
        presetName: String,
        bassBoostStrength: Int,
        virtualizerStrength: Int = 0
    ) {
        context.sonicBloomDataStore.edit {
            it[Keys.EQ_ENABLED] = enabled
            it[Keys.EQ_PRESET] = presetName
            it[Keys.BASS_BOOST] = bassBoostStrength.coerceIn(0, 1000)
            it[Keys.VIRTUALIZER_STRENGTH] = virtualizerStrength.coerceIn(0, 1000)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.sonicBloomDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setSortSettings(option: TrackSortOption, ascending: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.SORT_OPTION] = option.name
            it[Keys.SORT_ASCENDING] = ascending
        }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.sonicBloomDataStore.edit {
            it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 12)
        }
    }

    suspend fun setVolumeNormalizationEnabled(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.VOLUME_NORMALIZATION] = enabled
        }
    }

    suspend fun setMinTrackDurationSec(seconds: Int) {
        context.sonicBloomDataStore.edit {
            it[Keys.MIN_TRACK_DURATION_SEC] = seconds.coerceAtLeast(0)
        }
    }

    suspend fun setExcludedFolders(folders: Set<String>) {
        val encoded = Json.encodeToString(folders.toList().sorted())
        context.sonicBloomDataStore.edit {
            it[Keys.EXCLUDED_FOLDERS] = encoded
        }
    }

    suspend fun setPlaybackPitch(pitch: Float) {
        val safe = pitch.sanitizeFloat(0.5f, 2.0f, 1.0f)
        context.sonicBloomDataStore.edit {
            it[Keys.PLAYBACK_PITCH] = safe
        }
    }

    suspend fun setSkipSilenceEnabled(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.SKIP_SILENCE] = enabled
        }
    }

    suspend fun setStereoBalance(balance: Float) {
        val safe = balance.sanitizeFloat(-1.0f, 1.0f, 0.0f)
        context.sonicBloomDataStore.edit {
            it[Keys.STEREO_BALANCE] = safe
        }
    }

    suspend fun setUseMaterialYou(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.USE_MATERIAL_YOU] = enabled
        }
    }

    suspend fun setStudioAccentPreset(preset: StudioAccentPreset) {
        context.sonicBloomDataStore.edit {
            it[Keys.STUDIO_ACCENT_PRESET] = preset.name
        }
    }

    suspend fun setBluetoothAutoPlayEnabled(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.BLUETOOTH_AUTO_PLAY] = enabled
        }
    }

    suspend fun setKeepScreenOnNowPlaying(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.KEEP_SCREEN_ON_NOW_PLAYING] = enabled
        }
    }

    suspend fun setPreampGainDb(gainDb: Float) {
        val safe = gainDb.sanitizeFloat(-12.0f, 12.0f, 0.0f)
        context.sonicBloomDataStore.edit {
            it[Keys.PREAMP_GAIN_DB] = safe
        }
    }

    suspend fun setMonoDownmixEnabled(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.MONO_DOWNMIX] = enabled
        }
    }

    suspend fun setArtworkStageMode(mode: ArtworkStageMode) {
        context.sonicBloomDataStore.edit {
            it[Keys.ARTWORK_STAGE_MODE] = mode.name
        }
    }

    suspend fun setSleepTimerFadeOut(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.SLEEP_TIMER_FADE_OUT] = enabled
        }
    }

    suspend fun setInfiniteRadioEnabled(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.INFINITE_RADIO] = enabled
        }
    }

    suspend fun setShakeToSkipEnabled(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.SHAKE_TO_SKIP] = enabled
        }
    }

    suspend fun addRecentSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        context.sonicBloomDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]?.let { raw ->
                runCatching { Json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
            }.orEmpty()
            val updated = (listOf(trimmed) + current.filterNot { it.equals(trimmed, ignoreCase = true) })
                .take(8)
            prefs[Keys.RECENT_SEARCHES] = Json.encodeToString(updated)
        }
    }

    suspend fun clearRecentSearchQueries() {
        context.sonicBloomDataStore.edit { prefs ->
            prefs.remove(Keys.RECENT_SEARCHES)
        }
    }

    suspend fun setDspBandLevelsMb(levelsMb: List<Int>) {
        val normalized = List(10) { idx -> levelsMb.getOrElse(idx) { 0 }.coerceIn(-1500, 1500) }
        context.sonicBloomDataStore.edit {
            it[Keys.DSP_BAND_LEVELS] = normalized.joinToString(",")
        }
    }

    suspend fun setStereoWidth(width: Float) {
        val safe = width.sanitizeFloat(0.0f, 2.0f, 1.0f)
        context.sonicBloomDataStore.edit {
            it[Keys.STEREO_WIDTH] = safe
        }
    }

    suspend fun setAutoSwitchDeviceEq(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.AUTO_SWITCH_DEVICE_EQ] = enabled
        }
    }

    suspend fun setZeroGapAlbumMode(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.ZERO_GAP_ALBUM_MODE] = enabled
        }
    }

    suspend fun setSoftResumeFadeIn(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.SOFT_RESUME_FADE_IN] = enabled
        }
    }

    suspend fun setReduceMotionEnabled(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.REDUCE_MOTION_ENABLED] = enabled
        }
    }

    suspend fun setHomeLayoutConfig(layout: List<HomeSectionConfig>) {
        val encoded = Json.encodeToString(layout)
        context.sonicBloomDataStore.edit {
            it[Keys.HOME_LAYOUT_CONFIG] = encoded
        }
    }

    suspend fun setSleepTimerAutoBookmark(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.SLEEP_TIMER_AUTO_BOOKMARK] = enabled
        }
    }

    suspend fun setReplayGainAlbumMode(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.REPLAYGAIN_ALBUM_MODE] = enabled
        }
    }
}
