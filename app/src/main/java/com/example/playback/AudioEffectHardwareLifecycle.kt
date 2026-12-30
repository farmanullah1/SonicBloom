package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import com.example.data.model.AudioOutputRoute
import com.example.data.model.EqualizerBandUi
import com.example.data.model.EqualizerState
import com.example.data.model.ErrorSeverity
import com.example.diagnostics.AppErrorLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.roundToInt

/**
 * Manages hardware Android audio effect lifecycle (attach, resume, release, preset sync)
 * extracted from [AudioEffectManager] to keep both classes well under 450 lines.
 */
internal class AudioEffectHardwareLifecycle(
    private val stereoProcessor: StereoBalanceAudioProcessor?,
    private val stateFlow: MutableStateFlow<EqualizerState>
) {
    var equalizer: Equalizer? = null
        private set
    var bassBoost: BassBoost? = null
        private set
    var loudnessEnhancer: LoudnessEnhancer? = null
        private set
    var currentSessionId: Int = 0
        private set
    @Volatile
    var hardwareEffectsSuspended: Boolean = false
        private set

    fun attachToAudioSession(
        audioSessionId: Int,
        normalizationEnabled: Boolean,
        currentSuggestedGainDb: Float,
        onApplyPresetIfNotCustom: (String) -> Unit
    ) {
        if (audioSessionId <= 0 || audioSessionId == currentSessionId) return
        releaseEffects()
        currentSessionId = audioSessionId

        val previousState = stateFlow.value
        val eqActive = previousState.isEnabled && !hardwareEffectsSuspended
        val eqResult = runCatching {
            Equalizer(0, audioSessionId).apply { enabled = eqActive }
        }
        val eq = eqResult.getOrNull()
        val bb = runCatching {
            BassBoost(0, audioSessionId).apply {
                enabled = eqActive
                if (strengthSupported) setStrength(previousState.bassBoostStrength.toShort())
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
        loudnessEnhancer = enhancer

        val (minMb, maxMb) = AudioEffectPresets.sanitizeBandRange(eq?.let { runCatching { it.bandLevelRange }.getOrNull() })
        val count = eq?.let { runCatching { it.numberOfBands.toInt() }.getOrNull() }?.coerceAtLeast(0) ?: 0
        val isManualOrDevicePreset = previousState.activePreset == "Custom" || previousState.activePreset.startsWith("Device:")
        val hasCustomDsp = previousState.dspBands.any { it.levelMb != 0 }
        val preserveDsp = isManualOrDevicePreset || hasCustomDsp

        val bands = if (eq != null && count > 0) {
            AudioEffectPresets.buildAttachedBands(eq, count, minMb, maxMb, isManualOrDevicePreset, previousState.bands)
        } else emptyList()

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

        stateFlow.value = previousState.copy(
            isAvailable = count > 0,
            minLevelMb = minMb,
            maxLevelMb = maxMb,
            bands = bands,
            virtualizerAvailable = stereoProcessor != null,
            normalizationAvailable = enhancer != null,
            statusMessage = eqError?.let { it.localizedMessage ?: "Hardware equalizer is unavailable on this audio output." }
        )
        stereoProcessor?.setDspEqEnabled(previousState.isEnabled)
        stereoProcessor?.setSpatialWidenerStrength(previousState.virtualizerStrength)
        if (preserveDsp) {
            stereoProcessor?.setDspBandLevelsMb(previousState.dspBands.map { it.levelMb })
            stereoProcessor?.setStereoWidth(previousState.stereoWidth)
            if (eq != null && !isManualOrDevicePreset) applyHardwarePresetOnly(eq, previousState.activePreset)
        } else {
            onApplyPresetIfNotCustom(previousState.activePreset)
        }
    }

    fun applyHardwareLevelsFromDsp(dspLevelsMb: List<Int>, route: AudioOutputRoute, label: String) {
        val eq = equalizer
        val currentBands = stateFlow.value.bands
        if (eq != null && currentBands.isNotEmpty()) {
            val updatedBands = AudioEffectPresets.applyHardwareFromDsp(
                eq, currentBands, dspLevelsMb, stateFlow.value.minLevelMb, stateFlow.value.maxLevelMb
            )
            stateFlow.value = stateFlow.value.copy(bands = updatedBands, activeOutputRoute = route, activePreset = label)
        } else {
            stateFlow.value = stateFlow.value.copy(activeOutputRoute = route, activePreset = label)
        }
    }

    fun applyHardwarePresetOnly(eq: Equalizer, presetName: String) {
        val currentBands = stateFlow.value.bands
        if (currentBands.isEmpty()) {
            stateFlow.value = stateFlow.value.copy(activePreset = presetName)
            return
        }
        val updatedBands: List<EqualizerBandUi> = AudioEffectPresets.applyHardwarePreset(
            eq, currentBands, presetName, stateFlow.value.minLevelMb, stateFlow.value.maxLevelMb
        )
        stateFlow.value = stateFlow.value.copy(bands = updatedBands, activePreset = presetName)
    }

    fun suspendHardwareEffectsForCrossfade() {
        hardwareEffectsSuspended = true
        runCatching { equalizer?.enabled = false }
        runCatching { bassBoost?.enabled = false }
        runCatching { loudnessEnhancer?.enabled = false }
    }

    fun resumeHardwareEffectsAfterCrossfade(
        audioSessionId: Int,
        normalizationEnabled: Boolean,
        onReattach: (Int) -> Unit
    ) {
        hardwareEffectsSuspended = false
        if (audioSessionId > 0 && audioSessionId != currentSessionId) {
            onReattach(audioSessionId)
            return
        }
        val eqEnabled = stateFlow.value.isEnabled
        runCatching { equalizer?.enabled = eqEnabled }.onFailure { err ->
            AppErrorLogger.logNonFatal("AudioEffectManager", "Hardware equalizer resume failed; detaching effect.", err, ErrorSeverity.WARNING)
            runCatching { equalizer?.release() }
            equalizer = null
            stateFlow.value = stateFlow.value.copy(isAvailable = false)
        }
        runCatching { bassBoost?.enabled = eqEnabled }.onFailure { err ->
            AppErrorLogger.logNonFatal("AudioEffectManager", "BassBoost resume failed; detaching effect.", err, ErrorSeverity.WARNING)
            runCatching { bassBoost?.release() }
            bassBoost = null
        }
        runCatching { loudnessEnhancer?.enabled = normalizationEnabled }.onFailure { err ->
            AppErrorLogger.logNonFatal("AudioEffectManager", "LoudnessEnhancer resume failed; detaching effect.", err, ErrorSeverity.WARNING)
            runCatching { loudnessEnhancer?.release() }
            loudnessEnhancer = null
            stateFlow.value = stateFlow.value.copy(normalizationAvailable = false)
        }
    }

    fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
        currentSessionId = 0
    }
}
