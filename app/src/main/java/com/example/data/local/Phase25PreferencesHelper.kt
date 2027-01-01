package com.example.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.data.model.AnimationSpeedPreset
import com.example.data.model.ArtworkBorderStyle
import com.example.data.model.ArtworkShadowDepth
import com.example.data.model.ArtworkTapAction
import com.example.data.model.BackgroundStyle
import com.example.data.model.BottomNavTabKey
import com.example.data.model.FontWeightBias
import com.example.data.model.HapticStrength
import com.example.data.model.NowPlayingLayoutPreset
import com.example.data.model.NpActionKey
import com.example.data.model.NpBadgeKey
import com.example.data.model.Phase25BackupCustomizations
import com.example.data.model.PlayIconStyle
import com.example.data.model.StudioProfileBundle
import com.example.data.model.TrackRowBadgeKey
import com.example.data.model.TrackRowLayoutStyle
import com.example.data.model.TrackRowSwipeAction
import com.example.data.model.TransportButtonShape
import com.example.data.model.VinylLabelStyle
import com.example.data.model.VinylSpinSpeed
import com.example.data.model.defaultVisibleNpActions
import com.example.data.model.defaultVisibleNpBadges
import com.example.data.model.defaultVisibleTrackRowBadges
import com.example.data.model.sanitizeAmbientSoftness
import com.example.data.model.sanitizeCornerScale
import com.example.data.model.sanitizeCustomGreeting
import com.example.data.model.sanitizeEnumKeySet
import com.example.data.model.sanitizeGlassIntensity
import com.example.data.model.sanitizeLetterSpacingSp
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal object Phase25PreferencesKeys {
    val GLASS_INTENSITY = floatPreferencesKey("p25_glass_intensity")
    val CORNER_SCALE = floatPreferencesKey("p25_corner_scale")
    val BACKGROUND_STYLE = stringPreferencesKey("p25_background_style")
    val AMBIENT_SOFTNESS = floatPreferencesKey("p25_ambient_softness")
    val FONT_WEIGHT_BIAS = stringPreferencesKey("p25_font_weight_bias")
    val LETTER_SPACING_SP = floatPreferencesKey("p25_letter_spacing_sp")
    val VINYL_SPIN_SPEED = stringPreferencesKey("p25_vinyl_spin_speed")
    val VINYL_LABEL_STYLE = stringPreferencesKey("p25_vinyl_label_style")
    val ARTWORK_BORDER_STYLE = stringPreferencesKey("p25_artwork_border_style")
    val ARTWORK_SHADOW_DEPTH = stringPreferencesKey("p25_artwork_shadow_depth")
    val ARTWORK_TILT_PARALLAX = booleanPreferencesKey("p25_artwork_tilt_parallax")
    val ARTWORK_TAP_ACTION = stringPreferencesKey("p25_artwork_tap_action")
    val NP_LAYOUT_PRESET = stringPreferencesKey("p25_np_layout_preset")
    val VISIBLE_NP_BADGES_JSON = stringPreferencesKey("p25_visible_np_badges_json")
    val VISIBLE_NP_ACTIONS_JSON = stringPreferencesKey("p25_visible_np_actions_json")
    val TRANSPORT_BUTTON_SHAPE = stringPreferencesKey("p25_transport_button_shape")
    val PLAY_ICON_STYLE = stringPreferencesKey("p25_play_icon_style")
    val TRACK_ROW_LAYOUT_STYLE = stringPreferencesKey("p25_track_row_layout_style")
    val VISIBLE_TRACK_ROW_BADGES_JSON = stringPreferencesKey("p25_visible_track_row_badges_json")
    val TRACK_ROW_SWIPE_RIGHT = stringPreferencesKey("p25_track_row_swipe_right")
    val TRACK_ROW_SWIPE_LEFT = stringPreferencesKey("p25_track_row_swipe_left")
    val CUSTOM_GREETING_NAME = stringPreferencesKey("p25_custom_greeting_name")
    val STARTUP_TAB_KEY = stringPreferencesKey("p25_startup_tab_key")
    val HAPTIC_STRENGTH = stringPreferencesKey("p25_haptic_strength")
    val ANIMATION_SPEED_PRESET = stringPreferencesKey("p25_animation_speed_preset")
    val CUSTOM_PROFILES_JSON = stringPreferencesKey("p25_custom_profiles_json")
    val ACTIVE_PROFILE_NAME = stringPreferencesKey("p25_active_profile_name")
}

internal object Phase25PreferencesHelper {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val allowedNpBadges = NpBadgeKey.entries.map { it.name }.toSet()
    private val allowedNpActions = NpActionKey.entries.map { it.name }.toSet()
    private val allowedRowBadges = TrackRowBadgeKey.entries.map { it.name }.toSet()

    fun decodeCustomProfiles(raw: String?): List<StudioProfileBundle> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<StudioProfileBundle>>(raw).map { it.sanitized().copy(isBuiltIn = false) }
        }.getOrDefault(emptyList())
    }

    fun applyTo(prefs: Preferences, base: PlayerPreferences): PlayerPreferences {
        val rawNpBadges = prefs[Phase25PreferencesKeys.VISIBLE_NP_BADGES_JSON]
        val npBadges = if (rawNpBadges == null) defaultVisibleNpBadges() else sanitizeEnumKeySet(
            PreferencesSerialization.decodeStringSet(rawNpBadges),
            allowedNpBadges,
            emptySet()
        )
        val rawNpActions = prefs[Phase25PreferencesKeys.VISIBLE_NP_ACTIONS_JSON]
        val npActions = if (rawNpActions == null) defaultVisibleNpActions() else sanitizeEnumKeySet(
            PreferencesSerialization.decodeStringSet(rawNpActions),
            allowedNpActions,
            emptySet()
        )
        val rawRowBadges = prefs[Phase25PreferencesKeys.VISIBLE_TRACK_ROW_BADGES_JSON]
        val rowBadges = if (rawRowBadges == null) defaultVisibleTrackRowBadges() else sanitizeEnumKeySet(
            PreferencesSerialization.decodeStringSet(rawRowBadges),
            allowedRowBadges,
            emptySet()
        )
        val startupRaw = prefs[Phase25PreferencesKeys.STARTUP_TAB_KEY]
        val startupTab = BottomNavTabKey.entries.find { it.name.equals(startupRaw, ignoreCase = true) }?.name
            ?: BottomNavTabKey.HOME.name
        return base.copy(
            glassIntensity = sanitizeGlassIntensity(prefs[Phase25PreferencesKeys.GLASS_INTENSITY] ?: 0.78f),
            cornerScale = sanitizeCornerScale(prefs[Phase25PreferencesKeys.CORNER_SCALE] ?: 1.0f),
            backgroundStyle = BackgroundStyle.fromStored(prefs[Phase25PreferencesKeys.BACKGROUND_STYLE]),
            ambientSoftness = sanitizeAmbientSoftness(prefs[Phase25PreferencesKeys.AMBIENT_SOFTNESS] ?: 0.55f),
            fontWeightBias = FontWeightBias.fromStored(prefs[Phase25PreferencesKeys.FONT_WEIGHT_BIAS]),
            letterSpacingSp = sanitizeLetterSpacingSp(prefs[Phase25PreferencesKeys.LETTER_SPACING_SP] ?: 0f),
            vinylSpinSpeed = VinylSpinSpeed.fromStored(prefs[Phase25PreferencesKeys.VINYL_SPIN_SPEED]),
            vinylLabelStyle = VinylLabelStyle.fromStored(prefs[Phase25PreferencesKeys.VINYL_LABEL_STYLE]),
            artworkBorderStyle = ArtworkBorderStyle.fromStored(prefs[Phase25PreferencesKeys.ARTWORK_BORDER_STYLE]),
            artworkShadowDepth = ArtworkShadowDepth.fromStored(prefs[Phase25PreferencesKeys.ARTWORK_SHADOW_DEPTH]),
            artworkTiltParallaxEnabled = prefs[Phase25PreferencesKeys.ARTWORK_TILT_PARALLAX] ?: true,
            artworkTapAction = ArtworkTapAction.fromStored(prefs[Phase25PreferencesKeys.ARTWORK_TAP_ACTION]),
            nowPlayingLayoutPreset = NowPlayingLayoutPreset.fromStored(prefs[Phase25PreferencesKeys.NP_LAYOUT_PRESET]),
            visibleNpBadges = npBadges,
            visibleNpActions = npActions,
            transportButtonShape = TransportButtonShape.fromStored(prefs[Phase25PreferencesKeys.TRANSPORT_BUTTON_SHAPE]),
            playIconStyle = PlayIconStyle.fromStored(prefs[Phase25PreferencesKeys.PLAY_ICON_STYLE]),
            trackRowLayoutStyle = TrackRowLayoutStyle.fromStored(prefs[Phase25PreferencesKeys.TRACK_ROW_LAYOUT_STYLE]),
            visibleTrackRowBadges = rowBadges,
            trackRowSwipeRightAction = TrackRowSwipeAction.fromStored(
                prefs[Phase25PreferencesKeys.TRACK_ROW_SWIPE_RIGHT] ?: TrackRowSwipeAction.PLAY_NEXT.name
            ),
            trackRowSwipeLeftAction = TrackRowSwipeAction.fromStored(
                prefs[Phase25PreferencesKeys.TRACK_ROW_SWIPE_LEFT] ?: TrackRowSwipeAction.FAVORITE.name
            ),
            customGreetingName = sanitizeCustomGreeting(prefs[Phase25PreferencesKeys.CUSTOM_GREETING_NAME]),
            startupTabKey = startupTab,
            hapticStrength = HapticStrength.fromStored(prefs[Phase25PreferencesKeys.HAPTIC_STRENGTH]),
            animationSpeedPreset = AnimationSpeedPreset.fromStored(prefs[Phase25PreferencesKeys.ANIMATION_SPEED_PRESET]),
            customStudioProfiles = decodeCustomProfiles(prefs[Phase25PreferencesKeys.CUSTOM_PROFILES_JSON]),
            activeStudioProfileName = prefs[Phase25PreferencesKeys.ACTIVE_PROFILE_NAME]?.takeIf { it.isNotBlank() }
        )
    }

    fun toBackupPayload(p: PlayerPreferences): Phase25BackupCustomizations = Phase25BackupCustomizations(
        glassIntensity = p.glassIntensity,
        cornerScale = p.cornerScale,
        backgroundStyle = p.backgroundStyle.name,
        ambientSoftness = p.ambientSoftness,
        fontWeightBias = p.fontWeightBias.name,
        letterSpacingSp = p.letterSpacingSp,
        vinylSpinSpeed = p.vinylSpinSpeed.name,
        vinylLabelStyle = p.vinylLabelStyle.name,
        artworkBorderStyle = p.artworkBorderStyle.name,
        artworkShadowDepth = p.artworkShadowDepth.name,
        artworkTiltParallaxEnabled = p.artworkTiltParallaxEnabled,
        artworkTapAction = p.artworkTapAction.name,
        nowPlayingLayoutPreset = p.nowPlayingLayoutPreset.name,
        visibleNpBadges = p.visibleNpBadges.toList().sorted(),
        visibleNpActions = p.visibleNpActions.toList().sorted(),
        transportButtonShape = p.transportButtonShape.name,
        playIconStyle = p.playIconStyle.name,
        trackRowLayoutStyle = p.trackRowLayoutStyle.name,
        visibleTrackRowBadges = p.visibleTrackRowBadges.toList().sorted(),
        trackRowSwipeRightAction = p.trackRowSwipeRightAction.name,
        trackRowSwipeLeftAction = p.trackRowSwipeLeftAction.name,
        customGreetingName = p.customGreetingName,
        startupTabKey = p.startupTabKey,
        hapticStrength = p.hapticStrength.name,
        animationSpeedPreset = p.animationSpeedPreset.name,
        customProfiles = p.customStudioProfiles
    )

    suspend fun applyStudioProfile(store: DataStore<Preferences>, profile: StudioProfileBundle) {
        val s = profile.sanitized()
        store.edit { prefs ->
            prefs[PreferencesKeys.THEME_MODE] = s.themeMode.name
            prefs[PreferencesKeys.AMOLED_BLACK_ENABLED] = s.amoledBlackEnabled
            prefs[PreferencesKeys.HIGH_CONTRAST_ENABLED] = s.highContrastEnabled
            prefs[PreferencesKeys.STUDIO_ACCENT_PRESET] = s.studioAccentPreset.name
            prefs[PreferencesKeys.APP_FONT_PRESET] = s.appFontPreset.name
            prefs[PreferencesKeys.HOME_CARD_DENSITY] = s.homeCardDensity.name
            prefs[Phase25PreferencesKeys.GLASS_INTENSITY] = s.glassIntensity
            prefs[Phase25PreferencesKeys.CORNER_SCALE] = s.cornerScale
            prefs[Phase25PreferencesKeys.BACKGROUND_STYLE] = s.backgroundStyle.name
            prefs[Phase25PreferencesKeys.AMBIENT_SOFTNESS] = s.ambientSoftness
            prefs[Phase25PreferencesKeys.FONT_WEIGHT_BIAS] = s.fontWeightBias.name
            prefs[Phase25PreferencesKeys.LETTER_SPACING_SP] = s.letterSpacingSp
            prefs[Phase25PreferencesKeys.VINYL_SPIN_SPEED] = s.vinylSpinSpeed.name
            prefs[Phase25PreferencesKeys.VINYL_LABEL_STYLE] = s.vinylLabelStyle.name
            prefs[Phase25PreferencesKeys.ARTWORK_BORDER_STYLE] = s.artworkBorderStyle.name
            prefs[Phase25PreferencesKeys.ARTWORK_SHADOW_DEPTH] = s.artworkShadowDepth.name
            prefs[Phase25PreferencesKeys.ARTWORK_TILT_PARALLAX] = s.artworkTiltParallaxEnabled
            prefs[Phase25PreferencesKeys.ARTWORK_TAP_ACTION] = s.artworkTapAction.name
            prefs[Phase25PreferencesKeys.NP_LAYOUT_PRESET] = s.nowPlayingLayoutPreset.name
            prefs[Phase25PreferencesKeys.TRANSPORT_BUTTON_SHAPE] = s.transportButtonShape.name
            prefs[Phase25PreferencesKeys.PLAY_ICON_STYLE] = s.playIconStyle.name
            prefs[Phase25PreferencesKeys.TRACK_ROW_LAYOUT_STYLE] = s.trackRowLayoutStyle.name
            prefs[Phase25PreferencesKeys.HAPTIC_STRENGTH] = s.hapticStrength.name
            prefs[Phase25PreferencesKeys.ANIMATION_SPEED_PRESET] = s.animationSpeedPreset.name
            prefs[Phase25PreferencesKeys.ACTIVE_PROFILE_NAME] = s.name
        }
    }

    suspend fun saveCustomProfile(store: DataStore<Preferences>, profile: StudioProfileBundle) {
        val clean = profile.sanitized().copy(isBuiltIn = false)
        store.edit { prefs ->
            val current = decodeCustomProfiles(prefs[Phase25PreferencesKeys.CUSTOM_PROFILES_JSON])
                .filterNot { it.name.equals(clean.name, ignoreCase = true) }
            val updated = (current + clean).takeLast(12)
            prefs[Phase25PreferencesKeys.CUSTOM_PROFILES_JSON] = json.encodeToString(updated)
            prefs[Phase25PreferencesKeys.ACTIVE_PROFILE_NAME] = clean.name
        }
    }

    suspend fun deleteCustomProfile(store: DataStore<Preferences>, name: String) {
        store.edit { prefs ->
            val updated = decodeCustomProfiles(prefs[Phase25PreferencesKeys.CUSTOM_PROFILES_JSON])
                .filterNot { it.name.equals(name, ignoreCase = true) }
            prefs[Phase25PreferencesKeys.CUSTOM_PROFILES_JSON] = json.encodeToString(updated)
            if (prefs[Phase25PreferencesKeys.ACTIVE_PROFILE_NAME].equals(name, ignoreCase = true)) {
                prefs.remove(Phase25PreferencesKeys.ACTIVE_PROFILE_NAME)
            }
        }
    }

    suspend fun restoreFromBackup(store: DataStore<Preferences>, payload: Phase25BackupCustomizations?) {
        if (payload == null) return
        store.edit { prefs ->
            prefs[Phase25PreferencesKeys.GLASS_INTENSITY] = sanitizeGlassIntensity(payload.glassIntensity)
            prefs[Phase25PreferencesKeys.CORNER_SCALE] = sanitizeCornerScale(payload.cornerScale)
            prefs[Phase25PreferencesKeys.BACKGROUND_STYLE] = BackgroundStyle.fromStored(payload.backgroundStyle).name
            prefs[Phase25PreferencesKeys.AMBIENT_SOFTNESS] = sanitizeAmbientSoftness(payload.ambientSoftness)
            prefs[Phase25PreferencesKeys.FONT_WEIGHT_BIAS] = FontWeightBias.fromStored(payload.fontWeightBias).name
            prefs[Phase25PreferencesKeys.LETTER_SPACING_SP] = sanitizeLetterSpacingSp(payload.letterSpacingSp)
            prefs[Phase25PreferencesKeys.VINYL_SPIN_SPEED] = VinylSpinSpeed.fromStored(payload.vinylSpinSpeed).name
            prefs[Phase25PreferencesKeys.VINYL_LABEL_STYLE] = VinylLabelStyle.fromStored(payload.vinylLabelStyle).name
            prefs[Phase25PreferencesKeys.ARTWORK_BORDER_STYLE] = ArtworkBorderStyle.fromStored(payload.artworkBorderStyle).name
            prefs[Phase25PreferencesKeys.ARTWORK_SHADOW_DEPTH] = ArtworkShadowDepth.fromStored(payload.artworkShadowDepth).name
            prefs[Phase25PreferencesKeys.ARTWORK_TILT_PARALLAX] = payload.artworkTiltParallaxEnabled
            prefs[Phase25PreferencesKeys.ARTWORK_TAP_ACTION] = ArtworkTapAction.fromStored(payload.artworkTapAction).name
            prefs[Phase25PreferencesKeys.NP_LAYOUT_PRESET] = NowPlayingLayoutPreset.fromStored(payload.nowPlayingLayoutPreset).name
            prefs[Phase25PreferencesKeys.VISIBLE_NP_BADGES_JSON] = json.encodeToString(payload.visibleNpBadges.filter { it in allowedNpBadges })
            prefs[Phase25PreferencesKeys.VISIBLE_NP_ACTIONS_JSON] = json.encodeToString(payload.visibleNpActions.filter { it in allowedNpActions })
            prefs[Phase25PreferencesKeys.TRANSPORT_BUTTON_SHAPE] = TransportButtonShape.fromStored(payload.transportButtonShape).name
            prefs[Phase25PreferencesKeys.PLAY_ICON_STYLE] = PlayIconStyle.fromStored(payload.playIconStyle).name
            prefs[Phase25PreferencesKeys.TRACK_ROW_LAYOUT_STYLE] = TrackRowLayoutStyle.fromStored(payload.trackRowLayoutStyle).name
            prefs[Phase25PreferencesKeys.VISIBLE_TRACK_ROW_BADGES_JSON] = json.encodeToString(payload.visibleTrackRowBadges.filter { it in allowedRowBadges })
            prefs[Phase25PreferencesKeys.TRACK_ROW_SWIPE_RIGHT] = TrackRowSwipeAction.fromStored(payload.trackRowSwipeRightAction).name
            prefs[Phase25PreferencesKeys.TRACK_ROW_SWIPE_LEFT] = TrackRowSwipeAction.fromStored(payload.trackRowSwipeLeftAction).name
            prefs[Phase25PreferencesKeys.CUSTOM_GREETING_NAME] = sanitizeCustomGreeting(payload.customGreetingName)
            val tab = BottomNavTabKey.entries.find { it.name.equals(payload.startupTabKey, ignoreCase = true) }?.name ?: BottomNavTabKey.HOME.name
            prefs[Phase25PreferencesKeys.STARTUP_TAB_KEY] = tab
            prefs[Phase25PreferencesKeys.HAPTIC_STRENGTH] = HapticStrength.fromStored(payload.hapticStrength).name
            prefs[Phase25PreferencesKeys.ANIMATION_SPEED_PRESET] = AnimationSpeedPreset.fromStored(payload.animationSpeedPreset).name
            if (payload.customProfiles.isNotEmpty()) {
                val merged = decodeCustomProfiles(prefs[Phase25PreferencesKeys.CUSTOM_PROFILES_JSON])
                    .associateBy { it.name.lowercase() }
                    .toMutableMap()
                payload.customProfiles.forEach { p ->
                    val s = p.sanitized().copy(isBuiltIn = false)
                    merged[s.name.lowercase()] = s
                }
                prefs[Phase25PreferencesKeys.CUSTOM_PROFILES_JSON] = json.encodeToString(merged.values.toList().takeLast(12))
            }
        }
    }

    suspend fun resetSurfaceAndType(store: DataStore<Preferences>) {
        store.edit { prefs ->
            prefs.remove(Phase25PreferencesKeys.GLASS_INTENSITY)
            prefs.remove(Phase25PreferencesKeys.CORNER_SCALE)
            prefs.remove(Phase25PreferencesKeys.BACKGROUND_STYLE)
            prefs.remove(Phase25PreferencesKeys.AMBIENT_SOFTNESS)
            prefs.remove(Phase25PreferencesKeys.FONT_WEIGHT_BIAS)
            prefs.remove(Phase25PreferencesKeys.LETTER_SPACING_SP)
        }
    }

    suspend fun resetStageAndNowPlaying(store: DataStore<Preferences>) {
        store.edit { prefs ->
            prefs.remove(Phase25PreferencesKeys.VINYL_SPIN_SPEED)
            prefs.remove(Phase25PreferencesKeys.VINYL_LABEL_STYLE)
            prefs.remove(Phase25PreferencesKeys.ARTWORK_BORDER_STYLE)
            prefs.remove(Phase25PreferencesKeys.ARTWORK_SHADOW_DEPTH)
            prefs.remove(Phase25PreferencesKeys.ARTWORK_TILT_PARALLAX)
            prefs.remove(Phase25PreferencesKeys.ARTWORK_TAP_ACTION)
            prefs.remove(Phase25PreferencesKeys.NP_LAYOUT_PRESET)
            prefs.remove(Phase25PreferencesKeys.VISIBLE_NP_BADGES_JSON)
            prefs.remove(Phase25PreferencesKeys.VISIBLE_NP_ACTIONS_JSON)
            prefs.remove(Phase25PreferencesKeys.TRANSPORT_BUTTON_SHAPE)
            prefs.remove(Phase25PreferencesKeys.PLAY_ICON_STYLE)
        }
    }

    suspend fun resetRowsAndFeel(store: DataStore<Preferences>) {
        store.edit { prefs ->
            prefs.remove(Phase25PreferencesKeys.TRACK_ROW_LAYOUT_STYLE)
            prefs.remove(Phase25PreferencesKeys.VISIBLE_TRACK_ROW_BADGES_JSON)
            prefs.remove(Phase25PreferencesKeys.TRACK_ROW_SWIPE_RIGHT)
            prefs.remove(Phase25PreferencesKeys.TRACK_ROW_SWIPE_LEFT)
            prefs.remove(Phase25PreferencesKeys.CUSTOM_GREETING_NAME)
            prefs.remove(Phase25PreferencesKeys.STARTUP_TAB_KEY)
            prefs.remove(Phase25PreferencesKeys.HAPTIC_STRENGTH)
            prefs.remove(Phase25PreferencesKeys.ANIMATION_SPEED_PRESET)
        }
    }
}
