package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.PreferencesRepository
import com.example.data.model.AudioOutputRoute
import com.example.data.model.BluetoothDeviceEqBinding
import com.example.data.model.DeviceEqProfile
import com.example.data.model.ErrorSeverity
import com.example.data.repository.MusicLibraryRepository
import com.example.diagnostics.AppErrorLogger
import com.example.playback.AudioEffectManager
import com.example.playback.PlaybackController
import com.example.playback.PlaybackUiState
import com.example.ui.util.AutoEqParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class EqualizerPreferencesDelegate(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val playbackController: PlaybackController,
    private val audioEffectManager: AudioEffectManager,
    private val isAutoSwitchDeviceEq: () -> Boolean,
    private val playbackStateProvider: () -> PlaybackUiState,
    private val emitEvent: suspend (UiEvent) -> Unit,
    private val tryEmitEvent: (UiEvent) -> Unit,
    private val isBtAutoSwitchToastEnabled: () -> Boolean = { true }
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
            val snapshot = libraryRepository.getCustomEqPresetSnapshot(name)
            val wasActive = audioEffectManager.state.value.activePreset == name
            libraryRepository.deleteCustomEqPreset(name)
            if (wasActive) {
                audioEffectManager.applyPreset("Flat")
                saveEqPrefs()
            }
            if (snapshot != null) {
                emitEvent(
                    UiEvent.ShowMessage(
                        message = "Deleted preset \"$name\".",
                        actionLabel = "Undo",
                        onAction = {
                            scope.launch {
                                libraryRepository.restoreCustomEqPreset(snapshot)
                                if (wasActive) {
                                    audioEffectManager.applyPreset(snapshot.name)
                                    saveEqPrefs()
                                }
                            }
                        }
                    )
                )
            } else {
                emitEvent(UiEvent.ShowMessage("Deleted preset \"$name\"."))
            }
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
        val existingAutoEq = libraryRepository.getDeviceEqProfile(route)?.autoEqProfileName
        libraryRepository.saveDeviceEqProfile(
            DeviceEqProfile(
                route = route,
                dspBandLevelsMb = eq.dspBands.map { it.levelMb },
                preampDb = pb.preampGainDb,
                stereoWidth = eq.stereoWidth,
                bassBoostStrength = eq.bassBoostStrength,
                virtualizerStrength = eq.virtualizerStrength,
                monoDownmix = pb.monoDownmixEnabled,
                autoEqProfileName = existingAutoEq
            )
        )
    }

    fun bindAutoEqProfileToRoute(route: AudioOutputRoute, profileName: String?) {
        val cleanName = profileName?.trim()?.takeIf { it.isNotEmpty() }
        scope.launch {
            libraryRepository.setRouteAutoEqBinding(route, cleanName)
            if (cleanName == null) {
                emitEvent(UiEvent.ShowMessage("Unbound AutoEq profile from ${route.displayName}."))
            } else {
                if (audioEffectManager.state.value.activeOutputRoute == route) {
                    audioEffectManager.applyAutoEqProfileByName(cleanName)
                }
                emitEvent(UiEvent.ShowMessage("Bound \"$cleanName\" to ${route.displayName}."))
            }
        }
    }

    fun bindAutoEqProfileToBluetoothDevice(deviceLabel: String, profileName: String?) {
        val cleanLabel = deviceLabel.trim()
        val key = BluetoothDeviceEqBinding.normalizeDeviceKey(cleanLabel)
        if (key.isEmpty()) return
        val cleanProfile = profileName?.trim()?.takeIf { it.isNotEmpty() }
        val eq = audioEffectManager.state.value
        val pb = playbackStateProvider()
        scope.launch {
            val existing = libraryRepository.getBluetoothEqBinding(cleanLabel)
            libraryRepository.saveBluetoothEqBinding(
                BluetoothDeviceEqBinding(
                    deviceKey = key,
                    displayName = cleanLabel,
                    autoEqProfileName = cleanProfile,
                    dspBandLevelsMb = existing?.dspBandLevelsMb ?: eq.dspBands.map { it.levelMb },
                    preampDb = existing?.preampDb ?: pb.preampGainDb,
                    stereoWidth = existing?.stereoWidth ?: eq.stereoWidth,
                    bassBoostStrength = existing?.bassBoostStrength ?: eq.bassBoostStrength,
                    virtualizerStrength = existing?.virtualizerStrength ?: eq.virtualizerStrength,
                    monoDownmix = existing?.monoDownmix ?: pb.monoDownmixEnabled
                )
            )
            if (cleanProfile != null &&
                eq.activeOutputRoute == AudioOutputRoute.BLUETOOTH &&
                eq.activeOutputDeviceLabel.equals(cleanLabel, ignoreCase = true)
            ) {
                audioEffectManager.applyAutoEqProfileByName(cleanProfile)
            }
            emitEvent(
                UiEvent.ShowMessage(
                    if (cleanProfile != null) {
                        "Bound \"$cleanProfile\" to $cleanLabel."
                    } else {
                        "Cleared AutoEq binding for $cleanLabel."
                    }
                )
            )
        }
    }

    fun removeBluetoothDeviceBinding(deviceKey: String, displayName: String) {
        scope.launch {
            libraryRepository.deleteBluetoothEqBinding(deviceKey)
            emitEvent(UiEvent.ShowMessage("Removed Bluetooth binding for $displayName."))
        }
    }

    fun importAutoEqProfile(uri: Uri) {
        scope.launch {
            runCatching {
                val (displayName, rawText) = withContext(Dispatchers.IO) {
                    val name = queryDisplayName(uri) ?: uri.lastPathSegment ?: "AutoEq Profile"
                    val content = appContext.contentResolver.openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                        ?.takeIf { it.isNotBlank() }
                        ?: error("Selected AutoEq file is empty or unreadable.")
                    name to content
                }
                val parsed = AutoEqParser.parse(rawText, displayName).getOrThrow()
                libraryRepository.saveAutoEqProfile(parsed)
                audioEffectManager.applyAutoEqProfile(parsed)
                preferencesRepository.setSelectedAutoEqProfileName(parsed.name)
                parsed
            }.onSuccess { profile ->
                emitEvent(
                    UiEvent.ShowMessage(
                        "Loaded AutoEq \"${profile.name}\" (${profile.filters.size} filters)."
                    )
                )
            }.onFailure { err ->
                AppErrorLogger.logNonFatal(
                    component = "AutoEqImport",
                    message = err.localizedMessage ?: "Could not parse AutoEq profile.",
                    throwable = err,
                    severity = ErrorSeverity.WARNING
                )
                emitEvent(
                    UiEvent.ShowMessage(
                        message = err.localizedMessage ?: "Could not parse AutoEq ParametricEQ file.",
                        isError = true
                    )
                )
            }
        }
    }

    fun selectAutoEqProfile(name: String?) {
        val currentActive = audioEffectManager.state.value.activeAutoEqProfileName
        val targetName = if (name == null || name == currentActive) null else name
        scope.launch {
            if (targetName == null) {
                audioEffectManager.applyAutoEqProfile(null)
                preferencesRepository.setSelectedAutoEqProfileName(null)
                emitEvent(UiEvent.ShowMessage("AutoEq profile disabled."))
            } else {
                val profile = libraryRepository.getAutoEqProfile(targetName)
                audioEffectManager.applyAutoEqProfile(profile)
                preferencesRepository.setSelectedAutoEqProfileName(profile?.name)
                if (profile != null) {
                    emitEvent(UiEvent.ShowMessage("Applied AutoEq \"${profile.name}\"."))
                }
            }
        }
    }

    fun deleteAutoEqProfile(name: String) {
        scope.launch {
            val wasActive = audioEffectManager.state.value.activeAutoEqProfileName == name
            libraryRepository.deleteAutoEqProfile(name)
            if (wasActive) {
                audioEffectManager.applyAutoEqProfile(null)
                preferencesRepository.setSelectedAutoEqProfileName(null)
            }
            emitEvent(UiEvent.ShowMessage("Removed AutoEq \"$name\"."))
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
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
