package com.example.ui.viewmodel

import com.example.data.local.PreferencesRepository
import com.example.data.model.AudioOutputRoute
import com.example.data.model.DeviceEqProfile
import com.example.data.repository.MusicLibraryRepository
import com.example.playback.AudioEffectManager
import com.example.playback.PlaybackController
import com.example.playback.PlaybackUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal class EqualizerPreferencesDelegate(
    private val scope: CoroutineScope,
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val playbackController: PlaybackController,
    private val audioEffectManager: AudioEffectManager,
    private val isAutoSwitchDeviceEq: () -> Boolean,
    private val playbackStateProvider: () -> PlaybackUiState,
    private val emitEvent: suspend (UiEvent) -> Unit,
    private val tryEmitEvent: (UiEvent) -> Unit
) {
    val deviceEqProfiles: StateFlow<Map<AudioOutputRoute, DeviceEqProfile>> = libraryRepository.deviceEqProfiles
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyMap()
        )

    fun setEqEnabled(enabled: Boolean) {
        audioEffectManager.setEnabled(enabled)
        saveEqPrefs()
    }

    fun applyEqPreset(preset: String) {
        audioEffectManager.applyPreset(preset)
        saveEqPrefs()
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
        audioEffectManager.setBandLevel(bandIndex, levelMb)
        saveEqPrefs()
    }

    fun setBassBoost(strength: Int) {
        audioEffectManager.setBassBoost(strength)
        saveEqPrefs()
    }

    fun setVirtualizerStrength(strength: Int) {
        audioEffectManager.setVirtualizerStrength(strength)
        saveEqPrefs()
    }

    fun saveCustomEqPreset(name: String, builtInPresets: List<String>) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        if (builtInPresets.any { it.equals(trimmed, ignoreCase = true) }) {
            tryEmitEvent(UiEvent.ShowMessage("Choose a name distinct from built-in presets.", isError = true))
            return
        }
        val state = audioEffectManager.state.value
        scope.launch {
            libraryRepository.saveCustomEqPreset(
                name = trimmed,
                bandLevelsMb = state.bands.map { it.levelMb },
                bassBoostStrength = state.bassBoostStrength,
                virtualizerStrength = state.virtualizerStrength
            )
            audioEffectManager.applyPreset(trimmed)
            preferencesRepository.setEqSettings(
                enabled = state.isEnabled,
                presetName = trimmed,
                bassBoostStrength = state.bassBoostStrength,
                virtualizerStrength = state.virtualizerStrength
            )
            emitEvent(UiEvent.ShowMessage("Saved EQ preset \"$trimmed\"."))
        }
    }

    fun deleteCustomEqPreset(name: String) {
        scope.launch {
            libraryRepository.deleteCustomEqPreset(name)
            if (audioEffectManager.state.value.activePreset == name) {
                audioEffectManager.applyPreset("Flat")
                saveEqPrefs()
            }
            emitEvent(UiEvent.ShowMessage("Deleted preset \"$name\"."))
        }
    }

    fun setDspBandLevel(bandIndex: Int, levelMb: Int) {
        audioEffectManager.setDspBandLevel(bandIndex, levelMb)
        val levels = audioEffectManager.state.value.dspBands.map { it.levelMb }
        scope.launch {
            preferencesRepository.setDspBandLevelsMb(levels)
            if (isAutoSwitchDeviceEq()) {
                persistCurrentAsRouteProfile(audioEffectManager.state.value.activeOutputRoute)
            }
        }
    }

    fun resetDspBands() {
        audioEffectManager.resetDspBands()
        val levels = audioEffectManager.state.value.dspBands.map { it.levelMb }
        scope.launch {
            preferencesRepository.setDspBandLevelsMb(levels)
            if (isAutoSwitchDeviceEq()) {
                persistCurrentAsRouteProfile(audioEffectManager.state.value.activeOutputRoute)
            }
        }
    }

    fun setStereoWidth(width: Float) {
        audioEffectManager.setStereoWidth(width)
        val clamped = audioEffectManager.state.value.stereoWidth
        scope.launch {
            preferencesRepository.setStereoWidth(clamped)
            if (isAutoSwitchDeviceEq()) {
                persistCurrentAsRouteProfile(audioEffectManager.state.value.activeOutputRoute)
            }
        }
    }

    fun setAutoSwitchDeviceEq(enabled: Boolean) {
        audioEffectManager.setAutoSwitchByOutput(enabled)
        scope.launch {
            preferencesRepository.setAutoSwitchDeviceEq(enabled)
        }
    }

    fun selectOutputProfileRoute(route: AudioOutputRoute) {
        audioEffectManager.setActiveOutputRoute(route)
        scope.launch {
            val saved = libraryRepository.getDeviceEqProfile(route)
            if (saved != null) {
                playbackController.applyDeviceEqProfile(saved)
                emitEvent(UiEvent.ShowMessage("Loaded ${route.displayName} EQ profile."))
            } else {
                persistCurrentAsRouteProfile(route)
                emitEvent(UiEvent.ShowMessage("Assigned current DSP settings to ${route.displayName}."))
            }
        }
    }

    fun saveCurrentProfileForRoute(route: AudioOutputRoute) {
        scope.launch {
            persistCurrentAsRouteProfile(route)
            emitEvent(UiEvent.ShowMessage("Saved ${route.displayName} EQ profile."))
        }
    }

    suspend fun persistCurrentAsRouteProfile(route: AudioOutputRoute) {
        val eq = audioEffectManager.state.value
        val pb = playbackStateProvider()
        libraryRepository.saveDeviceEqProfile(
            DeviceEqProfile(
                route = route,
                dspBandLevelsMb = eq.dspBands.map { it.levelMb },
                preampDb = pb.preampGainDb,
                stereoWidth = eq.stereoWidth,
                bassBoostStrength = eq.bassBoostStrength,
                virtualizerStrength = eq.virtualizerStrength,
                monoDownmix = pb.monoDownmixEnabled
            )
        )
    }

    private fun saveEqPrefs() {
        val state = audioEffectManager.state.value
        val levels = state.dspBands.map { it.levelMb }
        scope.launch {
            preferencesRepository.setEqSettings(
                enabled = state.isEnabled,
                presetName = state.activePreset,
                bassBoostStrength = state.bassBoostStrength,
                virtualizerStrength = state.virtualizerStrength
            )
            preferencesRepository.setDspBandLevelsMb(levels)
            preferencesRepository.setStereoWidth(state.stereoWidth)
            if (isAutoSwitchDeviceEq()) {
                persistCurrentAsRouteProfile(state.activeOutputRoute)
            }
        }
    }
}
