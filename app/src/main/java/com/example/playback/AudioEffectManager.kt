package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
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

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var currentSessionId: Int = 0
    @Volatile
    private var hardwareEffectsSuspended: Boolean = false

    private var normalizationEnabled: Boolean = false
    private var currentSuggestedGainDb: Float = 0f
    private var customPresetsMap: Map<String, CustomEqPreset> = emptyMap()
    private var autoEqProfilesMap: Map<String, AutoEqProfile> = emptyMap()

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    internal val isHardwareSuspended: Boolean
        get() = hardwareEffectsSuspended

    val builtInPresetNames: List<String> = listOf(
        "Flat",
        "Bass Boost",
        "Acoustic",
        "Electronic",
        "Vocal",
        "Late Night"
    )

    val presetNames: List<String>
        get() = builtInPresetNames

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == currentSessionId) return
        releaseEffects()
        currentSessionId = audioSessionId

        val eqActive = _state.value.isEnabled && !hardwareEffectsSuspended
        val eqResult = runCatching {
            Equalizer(0, audioSessionId).apply {
                enabled = eqActive
            }
        }
        val eq = eqResult.getOrNull()
        val bb = runCatching {
            BassBoost(0, audioSessionId).apply {
                enabled = eqActive
                if (strengthSupported) {
                    setStrength(_state.value.bassBoostStrength.toShort())
                }
            }
        }.getOrNull()

        val virt = runCatching {
            Virtualizer(0, audioSessionId).apply {
                enabled = eqActive && _state.value.virtualizerStrength > 0
                if (strengthSupported) {
                    setStrength(_state.value.virtualizerStrength.toShort())
                }
            }
        }.getOrNull()

        val enhancer = runCatching {
            LoudnessEnhancer(audioSessionId).apply {
                enabled = normalizationEnabled && !hardwareEffectsSuspended
                if (normalizationEnabled) {
                    val safeGainDb = currentSuggestedGainDb.takeIf { it.isFinite() }?.coerceIn(-6.0f, 8.0f) ?: 0f
                    setTargetGain((safeGainDb * 100f).roundToInt())
                }
            }
        }.getOrNull()

        equalizer = eq
        bassBoost = bb
        virtualizer = virt
        loudnessEnhancer = enhancer

        val (minMb, maxMb) = sanitizeBandRange(eq?.let { runCatching { it.bandLevelRange }.getOrNull() })
        val count = eq?.let { runCatching { it.numberOfBands.toInt() }.getOrNull() }?.coerceAtLeast(0) ?: 0
        val previousState = _state.value
        val isManualOrDevicePreset = previousState.activePreset == "Custom" ||
            previousState.activePreset.startsWith("Device:")
        val hasCustomDsp = previousState.dspBands.any { it.levelMb != 0 }
        val preserveDsp = isManualOrDevicePreset || hasCustomDsp

        val bands = if (eq != null && count > 0) {
            if (isManualOrDevicePreset && previousState.bands.isNotEmpty()) {
                (0 until count).map { idx ->
                    val band = idx.toShort()
                    val preservedLevel = previousState.bands.getOrNull(idx)?.levelMb?.coerceIn(minMb, maxMb)
                        ?: runCatching { eq.getBandLevel(band).toInt() }.getOrDefault(0).coerceIn(minMb, maxMb)
                    runCatching { eq.setBandLevel(band, preservedLevel.toShort()) }
                    EqualizerBandUi(
                        index = idx,
                        centerFreqHz = runCatching { eq.getCenterFreq(band) / 1000 }.getOrDefault(0),
                        levelMb = preservedLevel
                    )
                }
            } else {
                (0 until count).map { idx ->
                    val band = idx.toShort()
                    EqualizerBandUi(
                        index = idx,
                        centerFreqHz = runCatching { eq.getCenterFreq(band) / 1000 }.getOrDefault(0),
                        levelMb = runCatching { eq.getBandLevel(band).toInt() }.getOrDefault(0).coerceIn(minMb, maxMb)
                    )
                }
            }
        } else {
            emptyList()
        }

        val eqError = eqResult.exceptionOrNull()
        if (eqError != null) {
            AppErrorLogger.logNonFatal(
                component = "AudioEffectManager",
                message = "Failed to attach hardware equalizer to session; using DSP equalizer fallback.",
                throwable = eqError,
                severity = ErrorSeverity.WARNING,
                contextSummary = "AudioSession=$audioSessionId"
            )
        }

        _state.value = previousState.copy(
            isAvailable = count > 0,
            minLevelMb = minMb,
            maxLevelMb = maxMb,
            bands = bands,
            virtualizerAvailable = virt != null,
            normalizationAvailable = enhancer != null,
            statusMessage = eqError?.let {
                it.localizedMessage ?: "Hardware equalizer is unavailable on this audio output."
            }
        )
        stereoProcessor?.setDspEqEnabled(previousState.isEnabled)
        if (preserveDsp) {
            stereoProcessor?.setDspBandLevelsMb(previousState.dspBands.map { it.levelMb })
            stereoProcessor?.setStereoWidth(previousState.stereoWidth)
            if (eq != null && !isManualOrDevicePreset) {
                applyHardwarePresetOnly(eq, previousState.activePreset)
            }
        } else {
            applyPreset(previousState.activePreset)
        }
    }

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
            runCatching { virtualizer?.enabled = enabled && _state.value.virtualizerStrength > 0 }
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
        runCatching {
            virtualizer?.let { virt ->
                virt.enabled = _state.value.isEnabled && clamped > 0 && !hardwareEffectsSuspended
                if (virt.strengthSupported) {
                    virt.setStrength(clamped.toShort())
                }
            }
        }.onFailure { err ->
            AppErrorLogger.logNonFatal(
                component = "AudioEffectManager",
                message = "Spatial virtualizer failed on active audio route.",
                throwable = err,
                severity = ErrorSeverity.WARNING
            )
            _state.value = _state.value.copy(statusMessage = "Spatial virtualizer unsupported on this audio route.")
        }
        _state.value = _state.value.copy(virtualizerStrength = clamped)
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

    fun setStereoWidth(width: Float) {
        val clamped = width.takeIf { it.isFinite() }?.coerceIn(0.0f, 2.0f) ?: 1.0f
        stereoProcessor?.setStereoWidth(clamped)
        _state.value = _state.value.copy(stereoWidth = clamped)
    }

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
    ) {
        val eq = equalizer
        val currentBands = _state.value.bands
        if (eq != null && currentBands.isNotEmpty()) {
            val minMb = _state.value.minLevelMb
            val maxMb = _state.value.maxLevelMb
            val updatedBands = currentBands.mapIndexed { idx, band ->
                val targetLevel = dspLevelsMb.getOrElse(idx * 2) {
                    dspLevelsMb.getOrElse(idx) { 0 }
                }.coerceIn(minMb, maxMb)
                runCatching { eq.setBandLevel(idx.toShort(), targetLevel.toShort()) }
                band.copy(levelMb = targetLevel)
            }
            _state.value = _state.value.copy(
                bands = updatedBands,
                activeOutputRoute = route,
                activePreset = label
            )
        } else {
            _state.value = _state.value.copy(
                activeOutputRoute = route,
                activePreset = label
            )
        }
    }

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
                _state.value = _state.value.copy(
                    bands = updatedBands,
                    activePreset = presetName
                )
            } else {
                _state.value = _state.value.copy(activePreset = presetName)
            }
            setBassBoost(custom.bassBoostStrength)
            setVirtualizerStrength(custom.virtualizerStrength)
            return
        }

        val dspPresetMb = when (presetName) {
            "Bass Boost" -> listOf(750, 600, 400, 150, 0, 0, 50, 100, 150, 200)
            "Acoustic" -> listOf(250, 200, 100, 150, 200, 250, 350, 450, 350, 250)
            "Electronic" -> listOf(650, 500, 250, -100, -150, 100, 300, 450, 600, 650)
            "Vocal" -> listOf(-300, -200, 50, 250, 500, 550, 450, 250, 100, -100)
            "Late Night" -> listOf(-350, -200, 100, 250, 300, 250, 150, 50, -150, -300)
            else -> List(STUDIO_10_BAND_FREQS_HZ.size) { 0 }
        }
        setDspBandLevels(dspPresetMb, presetName)

        if (eq == null || currentBands.isEmpty()) {
            _state.value = _state.value.copy(activePreset = presetName)
            return
        }
        applyHardwarePresetOnly(eq, presetName)
    }

    private fun applyHardwarePresetOnly(eq: Equalizer, presetName: String) {
        val currentBands = _state.value.bands
        if (currentBands.isEmpty()) {
            _state.value = _state.value.copy(activePreset = presetName)
            return
        }
        val minMb = _state.value.minLevelMb
        val maxMb = _state.value.maxLevelMb
        val targetNorms: List<Float> = when (presetName) {
            "Bass Boost" -> listOf(0.75f, 0.45f, 0.05f, 0.1f, 0.2f)
            "Acoustic" -> listOf(0.25f, 0.1f, 0.2f, 0.45f, 0.35f)
            "Electronic" -> listOf(0.65f, 0.25f, -0.15f, 0.35f, 0.6f)
            "Vocal" -> listOf(-0.25f, 0.1f, 0.55f, 0.45f, 0.15f)
            "Late Night" -> listOf(-0.35f, 0.15f, 0.3f, 0.2f, -0.25f)
            else -> List(currentBands.size) { 0f }
        }

        val updatedBands = currentBands.mapIndexed { idx, band ->
            val norm = targetNorms.getOrElse(idx) { 0f }.takeIf { it.isFinite() } ?: 0f
            val level = if (norm >= 0f) {
                (norm * maxMb).roundToInt()
            } else {
                (-norm * minMb).roundToInt()
            }.coerceIn(minMb, maxMb)

            runCatching { eq.setBandLevel(idx.toShort(), level.toShort()) }
            band.copy(levelMb = level)
        }

        _state.value = _state.value.copy(
            bands = updatedBands,
            activePreset = presetName
        )
    }

    fun suspendHardwareEffectsForCrossfade() {
        hardwareEffectsSuspended = true
        runCatching { equalizer?.enabled = false }
        runCatching { bassBoost?.enabled = false }
        runCatching { virtualizer?.enabled = false }
        runCatching { loudnessEnhancer?.enabled = false }
    }

    fun resumeHardwareEffectsAfterCrossfade(audioSessionId: Int) {
        hardwareEffectsSuspended = false
        if (audioSessionId > 0 && audioSessionId != currentSessionId) {
            attachToAudioSession(audioSessionId)
            return
        }
        val eqEnabled = _state.value.isEnabled
        runCatching { equalizer?.enabled = eqEnabled }.onFailure { err ->
            AppErrorLogger.logNonFatal(
                component = "AudioEffectManager",
                message = "Hardware equalizer resume failed after route/crossfade transition; detaching effect.",
                throwable = err,
                severity = ErrorSeverity.WARNING
            )
            runCatching { equalizer?.release() }
            equalizer = null
            _state.value = _state.value.copy(isAvailable = false)
        }
        runCatching { bassBoost?.enabled = eqEnabled }.onFailure { err ->
            AppErrorLogger.logNonFatal(
                component = "AudioEffectManager",
                message = "BassBoost resume failed after route/crossfade transition; detaching effect.",
                throwable = err,
                severity = ErrorSeverity.WARNING
            )
            runCatching { bassBoost?.release() }
            bassBoost = null
        }
        runCatching { virtualizer?.enabled = eqEnabled && _state.value.virtualizerStrength > 0 }.onFailure { err ->
            AppErrorLogger.logNonFatal(
                component = "AudioEffectManager",
                message = "Virtualizer resume failed after route/crossfade transition; detaching effect.",
                throwable = err,
                severity = ErrorSeverity.WARNING
            )
            runCatching { virtualizer?.release() }
            virtualizer = null
            _state.value = _state.value.copy(virtualizerAvailable = false)
        }
        runCatching { loudnessEnhancer?.enabled = normalizationEnabled }.onFailure { err ->
            AppErrorLogger.logNonFatal(
                component = "AudioEffectManager",
                message = "LoudnessEnhancer resume failed after route/crossfade transition; detaching effect.",
                throwable = err,
                severity = ErrorSeverity.WARNING
            )
            runCatching { loudnessEnhancer?.release() }
            loudnessEnhancer = null
            _state.value = _state.value.copy(normalizationAvailable = false)
        }
    }

    fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        currentSessionId = 0
    }

    companion object {
        internal fun sanitizeBandRange(rawRange: ShortArray?): Pair<Int, Int> {
            if (rawRange == null || rawRange.size < 2) return -1500 to 1500
            val rawMin = rawRange[0].toInt()
            val rawMax = rawRange[1].toInt()
            return if (rawMin < rawMax) {
                rawMin to rawMax
            } else {
                -1500 to 1500
            }
        }
    }
}
