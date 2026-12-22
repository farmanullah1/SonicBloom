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
import com.example.data.model.AppFontPreset
import com.example.data.model.ArtworkStageMode
import com.example.data.model.BottomNavLabelMode
import com.example.data.model.BottomNavTabConfig
import com.example.data.model.HomeCardDensity
import com.example.data.model.HomeSectionConfig
import com.example.data.model.LyricsAlignment
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.MiniPlayerSwipeAction
import com.example.data.model.RepeatModeOption
import com.example.data.model.SeekBarStyle
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePresetBundle
import com.example.data.model.TrackSortOption
import com.example.data.model.VisualizerStyle
import com.example.data.model.defaultBottomNavTabs
import com.example.data.model.defaultHomeLayout
import com.example.data.model.normalizeBottomNavTabs
import com.example.data.model.sanitizeSeekIntervalSeconds
import com.example.data.model.ErrorSeverity
import com.example.diagnostics.AppErrorLogger
import com.example.ui.util.ThemePresetCodec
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
    val replayGainAlbumMode: Boolean = false,
    val selectedAutoEqProfileName: String? = null,
    val autoSyncSidecarLrc: Boolean = false,
    val ambientGlowIntensity: Float = 1.0f,
    val btAutoSwitchToastEnabled: Boolean = true,
    val audioSetupTourCompleted: Boolean = false,
    // Studio Customizations
    val amoledBlackEnabled: Boolean = false,
    val highContrastEnabled: Boolean = false,
    val appFontPreset: AppFontPreset = AppFontPreset.STUDIO_SYNE,
    val uiTextScale: Float = 1.0f,
    val lyricsFontScale: Float = 1.0f,
    val lyricsAlignment: LyricsAlignment = LyricsAlignment.CENTER,
    val lyricsLineSpacingScale: Float = 1.0f,
    val lyricsFadeInactiveLines: Boolean = true,
    val seekBarStyle: SeekBarStyle = SeekBarStyle.WAVEFORM_BARS,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.OFF,
    val miniPlayerStyle: MiniPlayerStyle = MiniPlayerStyle.STANDARD,
    val miniPlayerShowProgress: Boolean = true,
    val miniPlayerShowFavorite: Boolean = true,
    val homeCardDensity: HomeCardDensity = HomeCardDensity.BALANCED,
    val bottomNavLabelMode: BottomNavLabelMode = BottomNavLabelMode.ALWAYS,
    val bottomNavTabsConfig: List<BottomNavTabConfig> = defaultBottomNavTabs(),
    val seekBackSeconds: Int = 10,
    val seekForwardSeconds: Int = 10,
    val miniPlayerSwipeAction: MiniPlayerSwipeAction = MiniPlayerSwipeAction.SKIP_TRACK,
    val nowPlayingArtworkSwipeEnabled: Boolean = true,
    val nowPlayingDoubleTapSeekEnabled: Boolean = true,
    val customThemePresets: List<ThemePresetBundle> = emptyList()
) {
    fun toThemePresetBundle(name: String): ThemePresetBundle = ThemePresetBundle(
        name = name,
        isBuiltIn = false,
        themeMode = themeMode,
        useMaterialYou = useMaterialYou,
        studioAccentPreset = studioAccentPreset,
        amoledBlackEnabled = amoledBlackEnabled,
        highContrastEnabled = highContrastEnabled,
        reduceMotionEnabled = reduceMotionEnabled,
        ambientGlowIntensity = ambientGlowIntensity,
        appFontPreset = appFontPreset,
        uiTextScale = uiTextScale,
        lyricsFontScale = lyricsFontScale,
        lyricsAlignment = lyricsAlignment,
        lyricsLineSpacingScale = lyricsLineSpacingScale,
        lyricsFadeInactiveLines = lyricsFadeInactiveLines,
        seekBarStyle = seekBarStyle,
        visualizerStyle = visualizerStyle,
        miniPlayerStyle = miniPlayerStyle,
        miniPlayerShowProgress = miniPlayerShowProgress,
        miniPlayerShowFavorite = miniPlayerShowFavorite,
        homeCardDensity = homeCardDensity,
        bottomNavLabelMode = bottomNavLabelMode,
        bottomNavTabsConfig = bottomNavTabsConfig,
        seekBackSeconds = seekBackSeconds,
        seekForwardSeconds = seekForwardSeconds,
        miniPlayerSwipeAction = miniPlayerSwipeAction,
        nowPlayingArtworkSwipeEnabled = nowPlayingArtworkSwipeEnabled,
        nowPlayingDoubleTapSeekEnabled = nowPlayingDoubleTapSeekEnabled
    ).sanitized()
}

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
        val SELECTED_AUTOEQ_PROFILE = stringPreferencesKey("selected_autoeq_profile")
        val AUTO_SYNC_SIDECAR_LRC = booleanPreferencesKey("auto_sync_sidecar_lrc")
        val AMBIENT_GLOW_INTENSITY = floatPreferencesKey("ambient_glow_intensity")
        val BT_AUTO_SWITCH_TOAST = booleanPreferencesKey("bt_auto_switch_toast")
        val AUDIO_SETUP_TOUR_COMPLETED = booleanPreferencesKey("audio_setup_tour_completed")
        // Studio Customizations
        val AMOLED_BLACK_ENABLED = booleanPreferencesKey("amoled_black_enabled")
        val HIGH_CONTRAST_ENABLED = booleanPreferencesKey("high_contrast_enabled")
        val APP_FONT_PRESET = stringPreferencesKey("app_font_preset")
        val UI_TEXT_SCALE = floatPreferencesKey("ui_text_scale")
        val LYRICS_FONT_SCALE = floatPreferencesKey("lyrics_font_scale")
        val LYRICS_ALIGNMENT = stringPreferencesKey("lyrics_alignment")
        val LYRICS_LINE_SPACING_SCALE = floatPreferencesKey("lyrics_line_spacing_scale")
        val LYRICS_FADE_INACTIVE_LINES = booleanPreferencesKey("lyrics_fade_inactive_lines")
        val SEEK_BAR_STYLE = stringPreferencesKey("seek_bar_style")
        val VISUALIZER_STYLE = stringPreferencesKey("visualizer_style")
        val MINI_PLAYER_STYLE = stringPreferencesKey("mini_player_style")
        val MINI_PLAYER_SHOW_PROGRESS = booleanPreferencesKey("mini_player_show_progress")
        val MINI_PLAYER_SHOW_FAVORITE = booleanPreferencesKey("mini_player_show_favorite")
        val HOME_CARD_DENSITY = stringPreferencesKey("home_card_density")
        val BOTTOM_NAV_LABEL_MODE = stringPreferencesKey("bottom_nav_label_mode")
        val BOTTOM_NAV_TABS_CONFIG = stringPreferencesKey("bottom_nav_tabs_config_json")
        val SEEK_BACK_SECONDS = intPreferencesKey("seek_back_seconds")
        val SEEK_FORWARD_SECONDS = intPreferencesKey("seek_forward_seconds")
        val MINI_PLAYER_SWIPE_ACTION = stringPreferencesKey("mini_player_swipe_action")
        val NOW_PLAYING_ARTWORK_SWIPE = booleanPreferencesKey("now_playing_artwork_swipe")
        val NOW_PLAYING_DOUBLE_TAP_SEEK = booleanPreferencesKey("now_playing_double_tap_seek")
        val CUSTOM_THEME_PRESETS = stringPreferencesKey("custom_theme_presets_json")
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
                replayGainAlbumMode = prefs[Keys.REPLAYGAIN_ALBUM_MODE] ?: false,
                selectedAutoEqProfileName = prefs[Keys.SELECTED_AUTOEQ_PROFILE]?.takeIf { it.isNotBlank() },
                autoSyncSidecarLrc = prefs[Keys.AUTO_SYNC_SIDECAR_LRC] ?: false,
                ambientGlowIntensity = prefs[Keys.AMBIENT_GLOW_INTENSITY].sanitizeFloat(0.0f, 1.5f, 1.0f),
                btAutoSwitchToastEnabled = prefs[Keys.BT_AUTO_SWITCH_TOAST] ?: true,
                audioSetupTourCompleted = prefs[Keys.AUDIO_SETUP_TOUR_COMPLETED] ?: false,
                amoledBlackEnabled = prefs[Keys.AMOLED_BLACK_ENABLED] ?: false,
                highContrastEnabled = prefs[Keys.HIGH_CONTRAST_ENABLED] ?: false,
                appFontPreset = runCatching {
                    AppFontPreset.valueOf(prefs[Keys.APP_FONT_PRESET] ?: AppFontPreset.STUDIO_SYNE.name)
                }.getOrDefault(AppFontPreset.STUDIO_SYNE),
                uiTextScale = prefs[Keys.UI_TEXT_SCALE].sanitizeFloat(0.9f, 1.2f, 1.0f),
                lyricsFontScale = prefs[Keys.LYRICS_FONT_SCALE].sanitizeFloat(0.85f, 1.6f, 1.0f),
                lyricsAlignment = runCatching {
                    LyricsAlignment.valueOf(prefs[Keys.LYRICS_ALIGNMENT] ?: LyricsAlignment.CENTER.name)
                }.getOrDefault(LyricsAlignment.CENTER),
                lyricsLineSpacingScale = prefs[Keys.LYRICS_LINE_SPACING_SCALE].sanitizeFloat(1.0f, 1.5f, 1.0f),
                lyricsFadeInactiveLines = prefs[Keys.LYRICS_FADE_INACTIVE_LINES] ?: true,
                seekBarStyle = runCatching {
                    SeekBarStyle.valueOf(prefs[Keys.SEEK_BAR_STYLE] ?: SeekBarStyle.WAVEFORM_BARS.name)
                }.getOrDefault(SeekBarStyle.WAVEFORM_BARS),
                visualizerStyle = runCatching {
                    VisualizerStyle.valueOf(prefs[Keys.VISUALIZER_STYLE] ?: VisualizerStyle.OFF.name)
                }.getOrDefault(VisualizerStyle.OFF),
                miniPlayerStyle = runCatching {
                    MiniPlayerStyle.valueOf(prefs[Keys.MINI_PLAYER_STYLE] ?: MiniPlayerStyle.STANDARD.name)
                }.getOrDefault(MiniPlayerStyle.STANDARD),
                miniPlayerShowProgress = prefs[Keys.MINI_PLAYER_SHOW_PROGRESS] ?: true,
                miniPlayerShowFavorite = prefs[Keys.MINI_PLAYER_SHOW_FAVORITE] ?: true,
                homeCardDensity = runCatching {
                    HomeCardDensity.valueOf(prefs[Keys.HOME_CARD_DENSITY] ?: HomeCardDensity.BALANCED.name)
                }.getOrDefault(HomeCardDensity.BALANCED),
                bottomNavLabelMode = runCatching {
                    BottomNavLabelMode.valueOf(prefs[Keys.BOTTOM_NAV_LABEL_MODE] ?: BottomNavLabelMode.ALWAYS.name)
                }.getOrDefault(BottomNavLabelMode.ALWAYS),
                bottomNavTabsConfig = prefs[Keys.BOTTOM_NAV_TABS_CONFIG]?.takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { Json.decodeFromString<List<BottomNavTabConfig>>(raw) }
                        .getOrDefault(defaultBottomNavTabs())
                        .let { normalizeBottomNavTabs(it) }
                } ?: defaultBottomNavTabs(),
                seekBackSeconds = sanitizeSeekIntervalSeconds(prefs[Keys.SEEK_BACK_SECONDS] ?: 10),
                seekForwardSeconds = sanitizeSeekIntervalSeconds(prefs[Keys.SEEK_FORWARD_SECONDS] ?: 10),
                miniPlayerSwipeAction = runCatching {
                    MiniPlayerSwipeAction.valueOf(
                        prefs[Keys.MINI_PLAYER_SWIPE_ACTION] ?: MiniPlayerSwipeAction.SKIP_TRACK.name
                    )
                }.getOrDefault(MiniPlayerSwipeAction.SKIP_TRACK),
                nowPlayingArtworkSwipeEnabled = prefs[Keys.NOW_PLAYING_ARTWORK_SWIPE] ?: true,
                nowPlayingDoubleTapSeekEnabled = prefs[Keys.NOW_PLAYING_DOUBLE_TAP_SEEK] ?: true,
                customThemePresets = ThemePresetCodec.decodeCustomPresetList(prefs[Keys.CUSTOM_THEME_PRESETS].orEmpty())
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

    suspend fun setSelectedAutoEqProfileName(name: String?) {
        val clean = name?.trim()?.takeIf { it.isNotEmpty() }
        context.sonicBloomDataStore.edit { prefs ->
            if (clean != null) {
                prefs[Keys.SELECTED_AUTOEQ_PROFILE] = clean
            } else {
                prefs.remove(Keys.SELECTED_AUTOEQ_PROFILE)
            }
        }
    }

    suspend fun setAutoSyncSidecarLrc(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.AUTO_SYNC_SIDECAR_LRC] = enabled
        }
    }

    suspend fun setAmbientGlowIntensity(intensity: Float) {
        val safe = intensity.sanitizeFloat(0.0f, 1.5f, 1.0f)
        context.sonicBloomDataStore.edit {
            it[Keys.AMBIENT_GLOW_INTENSITY] = safe
        }
    }

    suspend fun setBtAutoSwitchToastEnabled(enabled: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.BT_AUTO_SWITCH_TOAST] = enabled
        }
    }

    suspend fun setAudioSetupTourCompleted(completed: Boolean) {
        context.sonicBloomDataStore.edit {
            it[Keys.AUDIO_SETUP_TOUR_COMPLETED] = completed
        }
    }

    suspend fun setAmoledBlackEnabled(enabled: Boolean) {
        context.sonicBloomDataStore.edit { it[Keys.AMOLED_BLACK_ENABLED] = enabled }
    }

    suspend fun setHighContrastEnabled(enabled: Boolean) {
        context.sonicBloomDataStore.edit { it[Keys.HIGH_CONTRAST_ENABLED] = enabled }
    }

    suspend fun setAppFontPreset(preset: AppFontPreset) {
        context.sonicBloomDataStore.edit { it[Keys.APP_FONT_PRESET] = preset.name }
    }

    suspend fun setUiTextScale(scale: Float) {
        context.sonicBloomDataStore.edit { it[Keys.UI_TEXT_SCALE] = scale.sanitizeFloat(0.9f, 1.2f, 1.0f) }
    }

    suspend fun setLyricsFontScale(scale: Float) {
        context.sonicBloomDataStore.edit { it[Keys.LYRICS_FONT_SCALE] = scale.sanitizeFloat(0.85f, 1.6f, 1.0f) }
    }

    suspend fun setLyricsAlignment(alignment: LyricsAlignment) {
        context.sonicBloomDataStore.edit { it[Keys.LYRICS_ALIGNMENT] = alignment.name }
    }

    suspend fun setLyricsLineSpacingScale(scale: Float) {
        context.sonicBloomDataStore.edit { it[Keys.LYRICS_LINE_SPACING_SCALE] = scale.sanitizeFloat(1.0f, 1.5f, 1.0f) }
    }

    suspend fun setLyricsFadeInactiveLines(enabled: Boolean) {
        context.sonicBloomDataStore.edit { it[Keys.LYRICS_FADE_INACTIVE_LINES] = enabled }
    }

    suspend fun setSeekBarStyle(style: SeekBarStyle) {
        context.sonicBloomDataStore.edit { it[Keys.SEEK_BAR_STYLE] = style.name }
    }

    suspend fun setVisualizerStyle(style: VisualizerStyle) {
        context.sonicBloomDataStore.edit { it[Keys.VISUALIZER_STYLE] = style.name }
    }

    suspend fun setMiniPlayerStyle(style: MiniPlayerStyle) {
        context.sonicBloomDataStore.edit { it[Keys.MINI_PLAYER_STYLE] = style.name }
    }

    suspend fun setMiniPlayerShowProgress(enabled: Boolean) {
        context.sonicBloomDataStore.edit { it[Keys.MINI_PLAYER_SHOW_PROGRESS] = enabled }
    }

    suspend fun setMiniPlayerShowFavorite(enabled: Boolean) {
        context.sonicBloomDataStore.edit { it[Keys.MINI_PLAYER_SHOW_FAVORITE] = enabled }
    }

    suspend fun setHomeCardDensity(density: HomeCardDensity) {
        context.sonicBloomDataStore.edit { it[Keys.HOME_CARD_DENSITY] = density.name }
    }

    suspend fun setBottomNavLabelMode(mode: BottomNavLabelMode) {
        context.sonicBloomDataStore.edit { it[Keys.BOTTOM_NAV_LABEL_MODE] = mode.name }
    }

    suspend fun setBottomNavTabsConfig(tabs: List<BottomNavTabConfig>) {
        val encoded = Json.encodeToString(normalizeBottomNavTabs(tabs))
        context.sonicBloomDataStore.edit { it[Keys.BOTTOM_NAV_TABS_CONFIG] = encoded }
    }

    suspend fun setSeekBackSeconds(seconds: Int) {
        context.sonicBloomDataStore.edit { it[Keys.SEEK_BACK_SECONDS] = sanitizeSeekIntervalSeconds(seconds) }
    }

    suspend fun setSeekForwardSeconds(seconds: Int) {
        context.sonicBloomDataStore.edit { it[Keys.SEEK_FORWARD_SECONDS] = sanitizeSeekIntervalSeconds(seconds) }
    }

    suspend fun setMiniPlayerSwipeAction(action: MiniPlayerSwipeAction) {
        context.sonicBloomDataStore.edit { it[Keys.MINI_PLAYER_SWIPE_ACTION] = action.name }
    }

    suspend fun setNowPlayingArtworkSwipeEnabled(enabled: Boolean) {
        context.sonicBloomDataStore.edit { it[Keys.NOW_PLAYING_ARTWORK_SWIPE] = enabled }
    }

    suspend fun setNowPlayingDoubleTapSeekEnabled(enabled: Boolean) {
        context.sonicBloomDataStore.edit { it[Keys.NOW_PLAYING_DOUBLE_TAP_SEEK] = enabled }
    }

    suspend fun applyThemePresetBundle(bundle: ThemePresetBundle) {
        val safe = bundle.sanitized()
        val encodedTabs = Json.encodeToString(safe.bottomNavTabsConfig)
        context.sonicBloomDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = safe.themeMode.name
            prefs[Keys.USE_MATERIAL_YOU] = safe.useMaterialYou
            prefs[Keys.STUDIO_ACCENT_PRESET] = safe.studioAccentPreset.name
            prefs[Keys.AMOLED_BLACK_ENABLED] = safe.amoledBlackEnabled
            prefs[Keys.HIGH_CONTRAST_ENABLED] = safe.highContrastEnabled
            prefs[Keys.REDUCE_MOTION_ENABLED] = safe.reduceMotionEnabled
            prefs[Keys.AMBIENT_GLOW_INTENSITY] = safe.ambientGlowIntensity
            prefs[Keys.APP_FONT_PRESET] = safe.appFontPreset.name
            prefs[Keys.UI_TEXT_SCALE] = safe.uiTextScale
            prefs[Keys.LYRICS_FONT_SCALE] = safe.lyricsFontScale
            prefs[Keys.LYRICS_ALIGNMENT] = safe.lyricsAlignment.name
            prefs[Keys.LYRICS_LINE_SPACING_SCALE] = safe.lyricsLineSpacingScale
            prefs[Keys.LYRICS_FADE_INACTIVE_LINES] = safe.lyricsFadeInactiveLines
            prefs[Keys.SEEK_BAR_STYLE] = safe.seekBarStyle.name
            prefs[Keys.VISUALIZER_STYLE] = safe.visualizerStyle.name
            prefs[Keys.MINI_PLAYER_STYLE] = safe.miniPlayerStyle.name
            prefs[Keys.MINI_PLAYER_SHOW_PROGRESS] = safe.miniPlayerShowProgress
            prefs[Keys.MINI_PLAYER_SHOW_FAVORITE] = safe.miniPlayerShowFavorite
            prefs[Keys.HOME_CARD_DENSITY] = safe.homeCardDensity.name
            prefs[Keys.BOTTOM_NAV_LABEL_MODE] = safe.bottomNavLabelMode.name
            prefs[Keys.BOTTOM_NAV_TABS_CONFIG] = encodedTabs
            prefs[Keys.SEEK_BACK_SECONDS] = safe.seekBackSeconds
            prefs[Keys.SEEK_FORWARD_SECONDS] = safe.seekForwardSeconds
            prefs[Keys.MINI_PLAYER_SWIPE_ACTION] = safe.miniPlayerSwipeAction.name
            prefs[Keys.NOW_PLAYING_ARTWORK_SWIPE] = safe.nowPlayingArtworkSwipeEnabled
            prefs[Keys.NOW_PLAYING_DOUBLE_TAP_SEEK] = safe.nowPlayingDoubleTapSeekEnabled
        }
    }

    suspend fun saveCustomThemePreset(bundle: ThemePresetBundle) {
        val safe = bundle.sanitized().copy(isBuiltIn = false)
        context.sonicBloomDataStore.edit { prefs ->
            val current = ThemePresetCodec.decodeCustomPresetList(prefs[Keys.CUSTOM_THEME_PRESETS].orEmpty())
            val updated = listOf(safe) + current.filterNot { it.name.equals(safe.name, ignoreCase = true) }
            prefs[Keys.CUSTOM_THEME_PRESETS] = ThemePresetCodec.encodeCustomPresetList(updated)
        }
    }

    suspend fun deleteCustomThemePreset(name: String) {
        context.sonicBloomDataStore.edit { prefs ->
            val current = ThemePresetCodec.decodeCustomPresetList(prefs[Keys.CUSTOM_THEME_PRESETS].orEmpty())
            val updated = current.filterNot { it.name.equals(name, ignoreCase = true) }
            prefs[Keys.CUSTOM_THEME_PRESETS] = ThemePresetCodec.encodeCustomPresetList(updated)
        }
    }
}
