package com.example.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.edit
import com.example.data.local.Phase25PreferencesHelper
import com.example.data.local.Phase25PreferencesKeys
import com.example.data.local.PreferencesRepository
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
import com.example.data.model.PlayIconStyle
import com.example.data.model.StudioProfileBundle
import com.example.data.model.TrackRowBadgeKey
import com.example.data.model.TrackRowLayoutStyle
import com.example.data.model.TrackRowSwipeAction
import com.example.data.model.TransportButtonShape
import com.example.data.model.VinylLabelStyle
import com.example.data.model.VinylSpinSpeed
import com.example.data.model.sanitizeAmbientSoftness
import com.example.data.model.sanitizeCornerScale
import com.example.data.model.sanitizeCustomGreeting
import com.example.data.model.sanitizeGlassIntensity
import com.example.data.model.sanitizeLetterSpacingSp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Immutable
sealed interface Phase25Action {
    data class SetGlassIntensity(val value: Float) : Phase25Action
    data class SetCornerScale(val value: Float) : Phase25Action
    data class SetBackgroundStyle(val style: BackgroundStyle) : Phase25Action
    data class SetAmbientSoftness(val value: Float) : Phase25Action
    data class SetFontWeightBias(val bias: FontWeightBias) : Phase25Action
    data class SetLetterSpacingSp(val sp: Float) : Phase25Action
    data class SetVinylSpinSpeed(val speed: VinylSpinSpeed) : Phase25Action
    data class SetVinylLabelStyle(val style: VinylLabelStyle) : Phase25Action
    data class SetArtworkBorderStyle(val style: ArtworkBorderStyle) : Phase25Action
    data class SetArtworkShadowDepth(val depth: ArtworkShadowDepth) : Phase25Action
    data class SetArtworkTiltParallax(val enabled: Boolean) : Phase25Action
    data class SetArtworkTapAction(val action: ArtworkTapAction) : Phase25Action
    data class SetNowPlayingLayoutPreset(val preset: NowPlayingLayoutPreset) : Phase25Action
    data class ToggleNpBadge(val key: NpBadgeKey) : Phase25Action
    data class ToggleNpAction(val key: NpActionKey) : Phase25Action
    data class SetTransportButtonShape(val shape: TransportButtonShape) : Phase25Action
    data class SetPlayIconStyle(val style: PlayIconStyle) : Phase25Action
    data class SetTrackRowLayoutStyle(val style: TrackRowLayoutStyle) : Phase25Action
    data class ToggleTrackRowBadge(val key: TrackRowBadgeKey) : Phase25Action
    data class SetTrackRowSwipeRight(val action: TrackRowSwipeAction) : Phase25Action
    data class SetTrackRowSwipeLeft(val action: TrackRowSwipeAction) : Phase25Action
    data class SetCustomGreetingName(val name: String) : Phase25Action
    data class SetStartupTabKey(val key: BottomNavTabKey) : Phase25Action
    data class SetHapticStrength(val strength: HapticStrength) : Phase25Action
    data class SetAnimationSpeed(val preset: AnimationSpeedPreset) : Phase25Action
    data class ApplyStudioProfile(val profile: StudioProfileBundle) : Phase25Action
    data class SaveCustomProfile(val name: String) : Phase25Action
    data class DeleteCustomProfile(val name: String) : Phase25Action
    data object ResetSurfaceAndType : Phase25Action
    data object ResetStageAndNowPlaying : Phase25Action
    data object ResetRowsAndFeel : Phase25Action
}

class Phase25CustomizationDelegate(
    private val scope: CoroutineScope,
    private val preferencesRepository: PreferencesRepository,
    private val libraryStateProvider: () -> LibraryUiState,
    private val showMessage: (String) -> Unit
) {
    private val store get() = preferencesRepository.dataStore
    private val json = Json { encodeDefaults = true }

    fun dispatch(action: Phase25Action) {
        scope.launch {
            when (action) {
                is Phase25Action.SetGlassIntensity ->
                    store.edit { it[Phase25PreferencesKeys.GLASS_INTENSITY] = sanitizeGlassIntensity(action.value) }
                is Phase25Action.SetCornerScale ->
                    store.edit { it[Phase25PreferencesKeys.CORNER_SCALE] = sanitizeCornerScale(action.value) }
                is Phase25Action.SetBackgroundStyle ->
                    store.edit { it[Phase25PreferencesKeys.BACKGROUND_STYLE] = action.style.name }
                is Phase25Action.SetAmbientSoftness ->
                    store.edit { it[Phase25PreferencesKeys.AMBIENT_SOFTNESS] = sanitizeAmbientSoftness(action.value) }
                is Phase25Action.SetFontWeightBias ->
                    store.edit { it[Phase25PreferencesKeys.FONT_WEIGHT_BIAS] = action.bias.name }
                is Phase25Action.SetLetterSpacingSp ->
                    store.edit { it[Phase25PreferencesKeys.LETTER_SPACING_SP] = sanitizeLetterSpacingSp(action.sp) }
                is Phase25Action.SetVinylSpinSpeed ->
                    store.edit { it[Phase25PreferencesKeys.VINYL_SPIN_SPEED] = action.speed.name }
                is Phase25Action.SetVinylLabelStyle ->
                    store.edit { it[Phase25PreferencesKeys.VINYL_LABEL_STYLE] = action.style.name }
                is Phase25Action.SetArtworkBorderStyle ->
                    store.edit { it[Phase25PreferencesKeys.ARTWORK_BORDER_STYLE] = action.style.name }
                is Phase25Action.SetArtworkShadowDepth ->
                    store.edit { it[Phase25PreferencesKeys.ARTWORK_SHADOW_DEPTH] = action.depth.name }
                is Phase25Action.SetArtworkTiltParallax ->
                    store.edit { it[Phase25PreferencesKeys.ARTWORK_TILT_PARALLAX] = action.enabled }
                is Phase25Action.SetArtworkTapAction ->
                    store.edit { it[Phase25PreferencesKeys.ARTWORK_TAP_ACTION] = action.action.name }
                is Phase25Action.SetNowPlayingLayoutPreset ->
                    store.edit { it[Phase25PreferencesKeys.NP_LAYOUT_PRESET] = action.preset.name }
                is Phase25Action.ToggleNpBadge -> {
                    val cur = libraryStateProvider().visibleNpBadges
                    val next = if (action.key.name in cur) cur - action.key.name else cur + action.key.name
                    store.edit { it[Phase25PreferencesKeys.VISIBLE_NP_BADGES_JSON] = json.encodeToString(next.toList().sorted()) }
                }
                is Phase25Action.ToggleNpAction -> {
                    val cur = libraryStateProvider().visibleNpActions
                    val next = if (action.key.name in cur) cur - action.key.name else cur + action.key.name
                    store.edit { it[Phase25PreferencesKeys.VISIBLE_NP_ACTIONS_JSON] = json.encodeToString(next.toList().sorted()) }
                }
                is Phase25Action.SetTransportButtonShape ->
                    store.edit { it[Phase25PreferencesKeys.TRANSPORT_BUTTON_SHAPE] = action.shape.name }
                is Phase25Action.SetPlayIconStyle ->
                    store.edit { it[Phase25PreferencesKeys.PLAY_ICON_STYLE] = action.style.name }
                is Phase25Action.SetTrackRowLayoutStyle ->
                    store.edit { it[Phase25PreferencesKeys.TRACK_ROW_LAYOUT_STYLE] = action.style.name }
                is Phase25Action.ToggleTrackRowBadge -> {
                    val cur = libraryStateProvider().visibleTrackRowBadges
                    val next = if (action.key.name in cur) cur - action.key.name else cur + action.key.name
                    store.edit { it[Phase25PreferencesKeys.VISIBLE_TRACK_ROW_BADGES_JSON] = json.encodeToString(next.toList().sorted()) }
                }
                is Phase25Action.SetTrackRowSwipeRight ->
                    store.edit { it[Phase25PreferencesKeys.TRACK_ROW_SWIPE_RIGHT] = action.action.name }
                is Phase25Action.SetTrackRowSwipeLeft ->
                    store.edit { it[Phase25PreferencesKeys.TRACK_ROW_SWIPE_LEFT] = action.action.name }
                is Phase25Action.SetCustomGreetingName ->
                    store.edit { it[Phase25PreferencesKeys.CUSTOM_GREETING_NAME] = sanitizeCustomGreeting(action.name) }
                is Phase25Action.SetStartupTabKey ->
                    store.edit { it[Phase25PreferencesKeys.STARTUP_TAB_KEY] = action.key.name }
                is Phase25Action.SetHapticStrength ->
                    store.edit { it[Phase25PreferencesKeys.HAPTIC_STRENGTH] = action.strength.name }
                is Phase25Action.SetAnimationSpeed ->
                    store.edit { it[Phase25PreferencesKeys.ANIMATION_SPEED_PRESET] = action.preset.name }
                is Phase25Action.ApplyStudioProfile -> {
                    Phase25PreferencesHelper.applyStudioProfile(store, action.profile)
                    showMessage("Applied profile \"${action.profile.name}\"")
                }
                is Phase25Action.SaveCustomProfile -> {
                    val cleanName = action.name.trim()
                    if (cleanName.isBlank()) return@launch
                    val state = libraryStateProvider()
                    Phase25PreferencesHelper.saveCustomProfile(store, state.toStudioProfileBundle(cleanName))
                    showMessage("Saved profile \"$cleanName\"")
                }
                is Phase25Action.DeleteCustomProfile -> {
                    Phase25PreferencesHelper.deleteCustomProfile(store, action.name)
                    showMessage("Deleted profile \"${action.name}\"")
                }
                Phase25Action.ResetSurfaceAndType -> {
                    Phase25PreferencesHelper.resetSurfaceAndType(store)
                    showMessage("Reset glass, background, and type fine-tuning.")
                }
                Phase25Action.ResetStageAndNowPlaying -> {
                    Phase25PreferencesHelper.resetStageAndNowPlaying(store)
                    showMessage("Reset vinyl, artwork, and Now Playing layout.")
                }
                Phase25Action.ResetRowsAndFeel -> {
                    Phase25PreferencesHelper.resetRowsAndFeel(store)
                    showMessage("Reset track rows, gestures, greeting, and feel.")
                }
            }
        }
    }
}
