package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AutoEqProfile
import com.example.data.model.AutoEqProfileSummary
import com.example.data.model.BluetoothDeviceEqBinding
import com.example.data.model.CustomEqPreset
import com.example.data.model.DeviceEqProfile
import com.example.data.model.EqualizerBandUi
import com.example.data.model.EqualizerState
import com.example.data.model.ErrorSeverity
import com.example.data.model.STUDIO_10_BAND_FREQS_HZ
import com.example.diagnostics.AppErrorLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

class AudioEffectManager(
    private val stereoProcessor: StereoBalanceAudioProcessor? = null
) {

    private var normalizationEnabled: Boolean = false
    private var currentSuggestedGainDb: Float = 0f
    private var customPresetsMap: Map<String, CustomEqPreset> = emptyMap()
    private var autoEqProfilesMap: Map<String, AutoEqProfile> = emptyMap()

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()
    private val dspBridge = AudioEffectDspBridge(stereoProcessor, _state)
    private val hw = AudioEffectHardwareLifecycle(stereoProcessor, _state)

    private val equalizer: Equalizer? get() = hw.equalizer
    private val bassBoost: BassBoost? get() = hw.bassBoost
    private val loudnessEnhancer: LoudnessEnhancer? get() = hw.loudnessEnhancer
    private val hardwareEffectsSuspended: Boolean get() = hw.hardwareEffectsSuspended

    internal val isHardwareSuspended: Boolean
        get() = hw.hardwareEffectsSuspended

    val builtInPresetNames: List<String> = AudioEffectPresets.builtInNames

    val presetNames: List<String>
        get() = builtInPresetNames

    fun attachToAudioSession(audioSessionId: Int) =
        hw.attachToAudioSession(audioSessionId, normalizationEnabled, currentSuggestedGainDb, ::applyPreset)

    fun updateCustomPresets(presets: List<CustomEqPreset>) {
        val wasEmpty = customPresetsMap.isEmpty()
        customPresetsMap = presets.associateBy { it.name }
        _state.value = _state.value.copy(customPresets = presets.map { it.name })
        val active = _state.value.activePreset
        if (wasEmpty && customPresetsMap.containsKey(active)) {
            applyPreset(active)
        }
    }

    fun updateAutoEqProfiles(profiles: List<AutoEqProfile>) {
        autoEqProfilesMap = profiles.associateBy { it.name }
        val summaries = profiles.map {
            AutoEqProfileSummary(
                name = it.name,
                preampDb = it.preampDb,
                filterCount = it.filters.size
            )
        }
        val currentActive = _state.value.activeAutoEqProfileName
        val resolvedActive = if (currentActive != null && autoEqProfilesMap.containsKey(currentActive)) {
            autoEqProfilesMap[currentActive]
        } else {
            null
        }
        _state.value = _state.value.copy(
            autoEqProfiles = summaries,
            activeAutoEqProfileName = resolvedActive?.name,
            autoEqPreampDb = resolvedActive?.preampDb ?: 0f
        )
        if (currentActive != null) {
            stereoProcessor?.setParametricFilters(
                filters = resolvedActive?.filters.orEmpty(),
                preampDb = resolvedActive?.preampDb ?: 0f
            )
        }
    }

    fun applyAutoEqProfileByName(name: String?) {
        if (name.isNullOrBlank()) {
            applyAutoEqProfile(null)
            return
        }
        val profile = autoEqProfilesMap[name]
        applyAutoEqProfile(profile)
    }

    fun applyAutoEqProfile(profile: AutoEqProfile?) {
        if (profile == null) {
            stereoProcessor?.setParametricFilters(emptyList(), 0f)
            _state.value = _state.value.copy(
                activeAutoEqProfileName = null,
                autoEqPreampDb = 0f
            )
            return
        }
        stereoProcessor?.setParametricFilters(profile.filters, profile.preampDb)
        _state.value = _state.value.copy(
            activeAutoEqProfileName = profile.name,
            autoEqPreampDb = profile.preampDb
        )
    }

    fun updateRouteAutoEqBindings(bindings: Map<AudioOutputRoute, String>) {
        _state.value = _state.value.copy(routeAutoEqBindings = bindings)
    }

    fun updateBluetoothEqBindings(bindings: List<BluetoothDeviceEqBinding>) {
        _state.value = _state.value.copy(bluetoothEqBindings = bindings)
    }

    fun setEnabled(enabled: Boolean) {
        stereoProcessor?.setDspEqEnabled(enabled)
        if (!hardwareEffectsSuspended) {
            runCatching { equalizer?.enabled = enabled }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "AudioEffectManager",
                        message = "Failed to toggle hardware equalizer enabled state.",
                        throwable = err,
                        severity = ErrorSeverity.WARNING
                    )
                    _state.value = _state.value.copy(
                        statusMessage = "Could not toggle equalizer state on this device."
                    )
                }
            runCatching { bassBoost?.enabled = enabled }
        }
        _state.value = _state.value.copy(isEnabled = enabled)
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        val eq = equalizer ?: return
        val clamped = levelMb.coerceIn(_state.value.minLevelMb, _state.value.maxLevelMb)
        runCatching {
            eq.setBandLevel(bandIndex.toShort(), clamped.toShort())
        }.onFailure { err ->
            AppErrorLogger.logNonFatal(
                component = "AudioEffectManager",
                message = "Failed to set equalizer band level.",
                throwable = err,
                severity = ErrorSeverity.WARNING,
                contextSummary = "Band=$bandIndex"
            )
            _state.value = _state.value.copy(statusMessage = "Unable to adjust frequency band.")
        }
        val updatedBands = _state.value.bands.map { band ->
            if (band.index == bandIndex) band.copy(levelMb = clamped) else band
        }
        _state.value = _state.value.copy(
            bands = updatedBands,
            activePreset = "Custom"
        )
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.let { bb ->
                if (bb.strengthSupported) {
                    bb.setStrength(clamped.toShort())
                }
            }
        }.onFailure { err ->
            AppErrorLogger.logNonFatal(
                component = "AudioEffectManager",
                message = "Bass boost adjustment failed on active audio output.",
                throwable = err,
                severity = ErrorSeverity.WARNING
            )
            _state.value = _state.value.copy(statusMessage = "Bass boost adjustment unsupported on this output.")
        }
        _state.value = _state.value.copy(bassBoostStrength = clamped)
    }

    fun setVirtualizerStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        stereoProcessor?.setSpatialWidenerStrength(clamped)
        _state.value = _state.value.copy(
            virtualizerStrength = clamped,
            virtualizerAvailable = stereoProcessor != null
        )
    }

    fun setNormalizationEnabled(enabled: Boolean) {
        normalizationEnabled = enabled
        runCatching {
            loudnessEnhancer?.let { enhancer ->
                enhancer.enabled = enabled && !hardwareEffectsSuspended
                if (enabled) {
                    val safeGainDb = currentSuggestedGainDb.takeIf { it.isFinite() }?.coerceIn(-6.0f, 8.0f) ?: 0f
                    enhancer.setTargetGain((safeGainDb * 100f).roundToInt())
                }
            }
        }
    }

    fun updateTrackNormalizationGain(suggestedGainDb: Float) {
        val safeGainDb = suggestedGainDb.takeIf { it.isFinite() }?.coerceIn(-6.0f, 8.0f) ?: 0f
        currentSuggestedGainDb = safeGainDb
        if (!normalizationEnabled) return
        runCatching {
            loudnessEnhancer?.let { enhancer ->
                enhancer.enabled = true
                enhancer.setTargetGain((safeGainDb * 100f).roundToInt())
            }
        }
    }

    fun setDspBandLevel(bandIndex: Int, levelMb: Int) {
        if (bandIndex !in STUDIO_10_BAND_FREQS_HZ.indices) return
        val clamped = levelMb.coerceIn(-1500, 1500)
        val updated = _state.value.dspBands.map { band ->
            if (band.index == bandIndex) band.copy(levelMb = clamped) else band
        }
        stereoProcessor?.setDspBandLevelsMb(updated.map { it.levelMb })
        _state.value = _state.value.copy(
            dspBands = updated,
            activePreset = "Custom"
        )
    }

    fun setDspBandLevels(levelsMb: List<Int>, presetName: String? = null) {
        val updated = STUDIO_10_BAND_FREQS_HZ.mapIndexed { idx, freq ->
            EqualizerBandUi(
                index = idx,
                centerFreqHz = freq,
                levelMb = levelsMb.getOrElse(idx) { 0 }.coerceIn(-1500, 1500)
            )
        }
        stereoProcessor?.setDspBandLevelsMb(updated.map { it.levelMb })
        _state.value = _state.value.copy(
            dspBands = updated,
            activePreset = presetName ?: _state.value.activePreset
        )
    }

    fun resetDspBands() {
        setDspBandLevels(List(STUDIO_10_BAND_FREQS_HZ.size) { 0 }, presetName = "Flat")
    }

    fun setStereoWidth(width: Float) = dspBridge.setStereoWidth(width)
    fun setCrossfeed(enabled: Boolean, strength: Float) = dspBridge.setCrossfeed(enabled, strength)
    fun setNightCompressorEnabled(enabled: Boolean) = dspBridge.setNightCompressorEnabled(enabled)
    fun setTubeWarmth(strength: Float) = dspBridge.setTubeWarmth(strength)
    fun setRoomAmbience(strength: Float) = dspBridge.setRoomAmbience(strength)
    fun setCompareBypassActive(bypass: Boolean) = dspBridge.setCompareBypassActive(bypass)
    fun isCompareBypassActive(): Boolean = dspBridge.isCompareBypassActive()
    fun setLoudnessMatchedEqAb(enabled: Boolean) = dspBridge.setLoudnessMatchedEqAb(enabled)
    fun isLoudnessMatchedEqAb(): Boolean = dspBridge.isLoudnessMatchedEqAb()
    fun getAbLoudnessMatchDb(): Float = dspBridge.getAbLoudnessMatchDb()
    fun setSubBassMonoCutoffHz(cutoffHz: Int) = dspBridge.setSubBassMonoCutoffHz(cutoffHz)
    fun setTiltEqDb(db: Float) = dspBridge.setTiltEqDb(db)
    fun getTiltEqDb(): Float = dspBridge.getTiltEqDb()
    fun setVolumeCapDb(db: Float) = dspBridge.setVolumeCapDb(db)
    fun getVolumeCapDb(): Float = dspBridge.getVolumeCapDb()
    fun isVolumeGuardActive(): Boolean = dspBridge.isVolumeGuardActive()
    fun setStereoSwapChannels(enabled: Boolean) = dspBridge.setStereoSwapChannels(enabled)
    fun isStereoSwapChannels(): Boolean = dspBridge.isStereoSwapChannels()
    fun setPhaseInvertEnabled(enabled: Boolean) = dspBridge.setPhaseInvertEnabled(enabled)
    fun isPhaseInvertEnabled(): Boolean = dspBridge.isPhaseInvertEnabled()

    fun setActiveOutputRoute(
        route: AudioOutputRoute,
        deviceLabel: String = route.displayName
    ) {
        val cleanLabel = deviceLabel.trim().ifBlank { route.displayName }
        _state.value = _state.value.copy(
            activeOutputRoute = route,
            activeOutputDeviceLabel = cleanLabel
        )
    }

    fun setAutoSwitchByOutput(enabled: Boolean) {
        _state.value = _state.value.copy(autoSwitchByOutput = enabled)
    }

    fun applyBluetoothBinding(binding: BluetoothDeviceEqBinding) {
        val label = "Device: ${binding.displayName}"
        setDspBandLevels(binding.dspBandLevelsMb, presetName = label)
        setStereoWidth(binding.stereoWidth)
        setBassBoost(binding.bassBoostStrength)
        setVirtualizerStrength(binding.virtualizerStrength)
        _state.value = _state.value.copy(
            activeOutputRoute = AudioOutputRoute.BLUETOOTH,
            activeOutputDeviceLabel = binding.displayName,
            activePreset = label
        )
        applyHardwareLevelsFromDsp(binding.dspBandLevelsMb, AudioOutputRoute.BLUETOOTH, label)
    }

    fun applyDeviceProfile(profile: DeviceEqProfile) {
        val label = "Device: ${profile.route.displayName}"
        setDspBandLevels(profile.dspBandLevelsMb, presetName = label)
        setStereoWidth(profile.stereoWidth)
        setBassBoost(profile.bassBoostStrength)
        setVirtualizerStrength(profile.virtualizerStrength)
        applyHardwareLevelsFromDsp(profile.dspBandLevelsMb, profile.route, label)
    }

    private fun applyHardwareLevelsFromDsp(
        dspLevelsMb: List<Int>,
        route: AudioOutputRoute,
        label: String
    ) = hw.applyHardwareLevelsFromDsp(dspLevelsMb, route, label)

    fun applyPreset(presetName: String) {
        val custom = customPresetsMap[presetName]
        val eq = equalizer
        val currentBands = _state.value.bands

        if (custom != null) {
            if (custom.bandLevelsMb.size == STUDIO_10_BAND_FREQS_HZ.size) {
                setDspBandLevels(custom.bandLevelsMb, presetName)
            }
            if (eq != null && currentBands.isNotEmpty()) {
                val minMb = _state.value.minLevelMb
                val maxMb = _state.value.maxLevelMb
                val updatedBands = currentBands.mapIndexed { idx, band ->
                    val level = custom.bandLevelsMb.getOrElse(idx) { 0 }.coerceIn(minMb, maxMb)
                    runCatching { eq.setBandLevel(idx.toShort(), level.toShort()) }
                    band.copy(levelMb = level)
                }
                _state.value = _state.value.copy(bands = updatedBands, activePreset = presetName)
            } else {
                _state.value = _state.value.copy(activePreset = presetName)
            }
            setBassBoost(custom.bassBoostStrength)
            setVirtualizerStrength(custom.virtualizerStrength)
            return
        }

        val dspPresetMb = AudioEffectPresets.dspLevelsMbForPreset(presetName)
        setDspBandLevels(dspPresetMb, presetName)

        if (eq == null || currentBands.isEmpty()) {
            _state.value = _state.value.copy(activePreset = presetName)
            return
        }
        hw.applyHardwarePresetOnly(eq, presetName)
    }

    fun suspendHardwareEffectsForCrossfade() = hw.suspendHardwareEffectsForCrossfade()

    fun resumeHardwareEffectsAfterCrossfade(audioSessionId: Int) =
        hw.resumeHardwareEffectsAfterCrossfade(audioSessionId, normalizationEnabled, ::attachToAudioSession)

    fun releaseEffects() = hw.releaseEffects()

    companion object {
        internal fun sanitizeBandRange(rawRange: ShortArray?): Pair<Int, Int> =
            AudioEffectPresets.sanitizeBandRange(rawRange)
    }
}
