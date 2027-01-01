package com.example.data.local

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.data.model.AlbumTrimConfig
import com.example.data.model.AppFontPreset
import com.example.data.model.ArtworkStageMode
import com.example.data.model.BackupExportBaseline
import com.example.data.model.CrossfadeCurvePreset
import com.example.data.model.EqSnapshotSlot
import com.example.data.model.PlaylistPlaybackOverride
import com.example.data.model.RouteErgonomicsProfile
import com.example.data.model.BottomNavLabelMode
import com.example.data.model.BottomNavTabConfig
import com.example.data.model.HomeCardDensity
import com.example.data.model.HomeSectionConfig
import com.example.data.model.LyricsAlignment
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.MiniPlayerSwipeAction
import com.example.data.model.NightScheduleConfig
import com.example.data.model.RepeatModeOption
import com.example.data.model.SavedAbLoop
import com.example.data.model.SeekBarStyle
import com.example.data.model.SpatialSoundstagePreset
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePresetBundle
import com.example.data.model.TrackAudioMemory
import com.example.data.model.TrackSortOption
import com.example.data.model.VisualizerStyle
import com.example.data.model.AnimationSpeedPreset
import com.example.data.model.ArtworkBorderStyle
import com.example.data.model.ArtworkShadowDepth
import com.example.data.model.ArtworkTapAction
import com.example.data.model.BackgroundStyle
import com.example.data.model.BottomNavTabKey
import com.example.data.model.FontWeightBias
import com.example.data.model.HapticStrength
import com.example.data.model.NowPlayingLayoutPreset
import com.example.data.model.PlayIconStyle
import com.example.data.model.StudioProfileBundle
import com.example.data.model.TrackRowLayoutStyle
import com.example.data.model.TrackRowSwipeAction
import com.example.data.model.TransportButtonShape
import com.example.data.model.VinylLabelStyle
import com.example.data.model.VinylSpinSpeed
import com.example.data.model.defaultBottomNavTabs
import com.example.data.model.defaultHomeLayout
import com.example.data.model.defaultVisibleNpActions
import com.example.data.model.defaultVisibleNpBadges
import com.example.data.model.defaultVisibleTrackRowBadges
import com.example.data.model.Phase26StudioConfig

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
    val studioAccentPreset: StudioAccentPreset = StudioAccentPreset.AMBER,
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
    val miniPlayerStyle: MiniPlayerStyle = MiniPlayerStyle.GLASS_PILL,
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
    val customThemePresets: List<ThemePresetBundle> = emptyList(),
    // Phase 13 Customizations
    val customPrimaryHex: String? = null,
    val customSecondaryHex: String? = null,
    val nightSchedule: NightScheduleConfig = NightScheduleConfig(),
    val collectionThemeOverrides: Map<String, String> = emptyMap(),
    // Phase 14 Customizations & Audio Memory
    val collectionThemeOverridesEnabled: Boolean = true,
    val perTrackAudioMemoryEnabled: Boolean = true,
    val perTrackAudioMemory: Map<String, TrackAudioMemory> = emptyMap(),
    val autoSwitchGenreEqEnabled: Boolean = false,
    val genreEqBindings: Map<String, String> = emptyMap(),
    // Phase 15 Headphone DSP, Named Loops & Bookmark Notes
    val crossfeedEnabled: Boolean = false,
    val crossfeedStrength: Float = 0.35f,
    val nightCompressorEnabled: Boolean = false,
    val savedAbLoops: Map<String, List<SavedAbLoop>> = emptyMap(),
    val bookmarkNotes: Map<String, String> = emptyMap(),
    // Phase 16 Album Trims & Per-Route Ergonomics
    val albumTrims: Map<String, AlbumTrimConfig> = emptyMap(),
    val routeErgonomicsProfiles: Map<String, RouteErgonomicsProfile> = emptyMap(),
    // Phase 17 Playlist Overrides & Track Liner Notes
    val playlistOverrides: Map<Long, PlaylistPlaybackOverride> = emptyMap(),
    val trackLinerNotes: Map<String, String> = emptyMap(),
    // Phase 18 Pinned Playlists & Backup Freshness
    val pinnedPlaylistIds: Set<Long> = emptySet(),
    val lastBackupTimestampMs: Long = 0L,
    // Phase 21 DSP, Crossfade Curves, Album Tags & History Timeline
    val crossfadeCurvePreset: CrossfadeCurvePreset = CrossfadeCurvePreset.EQUAL_POWER,
    val fadeOnPauseEnabled: Boolean = true,
    val tubeWarmthStrength: Float = 0f,
    val roomAmbienceStrength: Float = 0f,
    val albumTags: Map<String, List<String>> = emptyMap(),
    val historyTimestamps: Map<String, Long> = emptyMap(),
    // Phase 22 Silence-Aware Transitions
    val silenceAwareTransitionsEnabled: Boolean = false,
    // Phase 23 DSP: Loudness-Matched EQ A/B, Sub-Bass Mono Maker, Spatial Soundstage Presets
    val loudnessMatchedEqAb: Boolean = true,
    val subBassMonoCutoffHz: Int = 0,
    val spatialSoundstagePreset: SpatialSoundstagePreset = SpatialSoundstagePreset.OFF,
    // Phase 24 DSP, EQ Snapshots, Smart Radio Steering & Backup Baseline
    val tiltEqDb: Float = 0f,
    val volumeCapDb: Float = 0f,
    val stereoSwapChannels: Boolean = false,
    val phaseInvertEnabled: Boolean = false,
    val eqSnapshotSlotA: EqSnapshotSlot? = null,
    val eqSnapshotSlotB: EqSnapshotSlot? = null,
    val radioMoodLock: String? = null,
    val radioSkippedArtists: Set<String> = emptySet(),
    val backupExportBaseline: BackupExportBaseline? = null,
    // Phase 25 Deep Studio Customizations
    val glassIntensity: Float = 0.78f,
    val cornerScale: Float = 1.0f,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.AURA,
    val ambientSoftness: Float = 0.55f,
    val fontWeightBias: FontWeightBias = FontWeightBias.REGULAR,
    val letterSpacingSp: Float = 0f,
    val vinylSpinSpeed: VinylSpinSpeed = VinylSpinSpeed.RPM_33,
    val vinylLabelStyle: VinylLabelStyle = VinylLabelStyle.ARTWORK,
    val artworkBorderStyle: ArtworkBorderStyle = ArtworkBorderStyle.GLASS_RIM,
    val artworkShadowDepth: ArtworkShadowDepth = ArtworkShadowDepth.ELEVATED,
    val artworkTiltParallaxEnabled: Boolean = true,
    val artworkTapAction: ArtworkTapAction = ArtworkTapAction.FULL_BLEED,
    val nowPlayingLayoutPreset: NowPlayingLayoutPreset = NowPlayingLayoutPreset.CLASSIC,
    val visibleNpBadges: Set<String> = defaultVisibleNpBadges(),
    val visibleNpActions: Set<String> = defaultVisibleNpActions(),
    val transportButtonShape: TransportButtonShape = TransportButtonShape.CIRCLE,
    val playIconStyle: PlayIconStyle = PlayIconStyle.FILLED,
    val trackRowLayoutStyle: TrackRowLayoutStyle = TrackRowLayoutStyle.DETAILED,
    val visibleTrackRowBadges: Set<String> = defaultVisibleTrackRowBadges(),
    val trackRowSwipeRightAction: TrackRowSwipeAction = TrackRowSwipeAction.PLAY_NEXT,
    val trackRowSwipeLeftAction: TrackRowSwipeAction = TrackRowSwipeAction.FAVORITE,
    val customGreetingName: String = "",
    val startupTabKey: String = BottomNavTabKey.HOME.name,
    val hapticStrength: HapticStrength = HapticStrength.MEDIUM,
    val animationSpeedPreset: AnimationSpeedPreset = AnimationSpeedPreset.NORMAL,
    val customStudioProfiles: List<StudioProfileBundle> = emptyList(),
    val activeStudioProfileName: String? = null,
    // Phase 26 Extended Deep Customizations (nested for clean state ergonomics)
    val studioExt: Phase26StudioConfig = Phase26StudioConfig()
) {
    fun toThemePresetBundle(name: String): ThemePresetBundle = ThemePresetBundle(
        name = name,
        isBuiltIn = false,
        themeMode = themeMode,
        useMaterialYou = useMaterialYou,
        studioAccentPreset = studioAccentPreset,
        customPrimaryHex = customPrimaryHex,
        customSecondaryHex = customSecondaryHex,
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

internal object PreferencesKeys {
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
    // Phase 13 Customizations
    val CUSTOM_PRIMARY_HEX = stringPreferencesKey("custom_primary_hex")
    val CUSTOM_SECONDARY_HEX = stringPreferencesKey("custom_secondary_hex")
    val NIGHT_SCHEDULE_JSON = stringPreferencesKey("night_schedule_json")
    val COLLECTION_THEME_OVERRIDES_JSON = stringPreferencesKey("collection_theme_overrides_json")
    // Phase 14 Customizations & Audio Memory
    val COLLECTION_THEME_OVERRIDES_ENABLED = booleanPreferencesKey("collection_theme_overrides_enabled")
    val PER_TRACK_AUDIO_MEMORY_ENABLED = booleanPreferencesKey("per_track_audio_memory_enabled")
    val PER_TRACK_AUDIO_MEMORY_JSON = stringPreferencesKey("per_track_audio_memory_json")
    val AUTO_SWITCH_GENRE_EQ_ENABLED = booleanPreferencesKey("auto_switch_genre_eq_enabled")
    val GENRE_EQ_BINDINGS_JSON = stringPreferencesKey("genre_eq_bindings_json")
    // Phase 15 Headphone DSP, Named Loops & Bookmark Notes
    val CROSSFEED_ENABLED = booleanPreferencesKey("crossfeed_enabled")
    val CROSSFEED_STRENGTH = floatPreferencesKey("crossfeed_strength")
    val NIGHT_COMPRESSOR_ENABLED = booleanPreferencesKey("night_compressor_enabled")
    val SAVED_AB_LOOPS_JSON = stringPreferencesKey("saved_ab_loops_json")
    val BOOKMARK_NOTES_JSON = stringPreferencesKey("bookmark_notes_json")
    // Phase 16 Album Trims & Per-Route Ergonomics
    val ALBUM_TRIMS_JSON = stringPreferencesKey("album_trims_json")
    val ROUTE_ERGONOMICS_JSON = stringPreferencesKey("route_ergonomics_json")
    // Phase 17 Playlist Overrides & Track Liner Notes
    val PLAYLIST_OVERRIDES_JSON = stringPreferencesKey("playlist_overrides_json")
    val TRACK_LINER_NOTES_JSON = stringPreferencesKey("track_liner_notes_json")
    // Phase 18 Pinned Playlists & Backup Freshness
    val PINNED_PLAYLIST_IDS_JSON = stringPreferencesKey("pinned_playlist_ids_json")
    val LAST_BACKUP_TIMESTAMP_MS = longPreferencesKey("last_backup_timestamp_ms")
    // Phase 21 DSP, Crossfade Curves, Album Tags & History Timeline
    val CROSSFADE_CURVE_PRESET = stringPreferencesKey("crossfade_curve_preset")
    val FADE_ON_PAUSE_ENABLED = booleanPreferencesKey("fade_on_pause_enabled")
    val TUBE_WARMTH_STRENGTH = floatPreferencesKey("tube_warmth_strength")
    val ROOM_AMBIENCE_STRENGTH = floatPreferencesKey("room_ambience_strength")
    val ALBUM_TAGS_JSON = stringPreferencesKey("album_tags_json")
    val HISTORY_TIMESTAMPS_JSON = stringPreferencesKey("history_timestamps_json")
    // Phase 22 Silence-Aware Transitions
    val SILENCE_AWARE_TRANSITIONS = booleanPreferencesKey("silence_aware_transitions")
    // Phase 23 DSP
    val LOUDNESS_MATCHED_EQ_AB = booleanPreferencesKey("loudness_matched_eq_ab")
    val SUB_BASS_MONO_CUTOFF_HZ = intPreferencesKey("sub_bass_mono_cutoff_hz")
    val SPATIAL_SOUNDSTAGE_PRESET = stringPreferencesKey("spatial_soundstage_preset")
    // Phase 24
    val TILT_EQ_DB = floatPreferencesKey("tilt_eq_db")
    val VOLUME_CAP_DB = floatPreferencesKey("volume_cap_db")
    val STEREO_SWAP_CHANNELS = booleanPreferencesKey("stereo_swap_channels")
    val PHASE_INVERT_ENABLED = booleanPreferencesKey("phase_invert_enabled")
    val EQ_SNAPSHOT_SLOT_A_JSON = stringPreferencesKey("eq_snapshot_slot_a_json")
    val EQ_SNAPSHOT_SLOT_B_JSON = stringPreferencesKey("eq_snapshot_slot_b_json")
    val RADIO_MOOD_LOCK = stringPreferencesKey("radio_mood_lock")
    val RADIO_SKIPPED_ARTISTS_JSON = stringPreferencesKey("radio_skipped_artists_json")
    val BACKUP_EXPORT_BASELINE_JSON = stringPreferencesKey("backup_export_baseline_json")
}
