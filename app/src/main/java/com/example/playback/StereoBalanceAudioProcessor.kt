package com.example.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AutoEqFilterSpec
import com.example.data.model.STUDIO_10_BAND_FREQS_HZ
import com.example.data.model.sanitizeTiltEqDb
import com.example.data.model.sanitizeVolumeCapDb
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Lock-free, zero-allocation PCM audio DSP processor providing:
 * - AutoEq parametric RBJ biquad filter cascade + 10-band studio peaking biquad EQ
 * - Preamp gain (-12..+12 dB), stereo balance (-1..+1), Mid/Side width (0..2), mono downmix
 * - Bauer-inspired headphone crossfeed & late-night dynamic range leveling compressor
 * - Soft tanh limiting + live stereo VU/peak/clipping headroom metering
 *
 * Heavy biquad math lives in [BiquadDspMath] and headphone stages in [HeadphoneDspStages].
 */
@OptIn(UnstableApi::class)
class StereoBalanceAudioProcessor(
    private val externalMeterRef: AtomicReference<AudioMeterSnapshot>? = null
) : BaseAudioProcessor() {

    data class BiquadCoefficients(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double
    ) {
        val isUnity: Boolean
            get() = b0 == 1.0 && b1 == 0.0 && b2 == 0.0 && a1 == 0.0 && a2 == 0.0
    }

    data class DspConfigSnapshot(
        val balance: Float = 0.0f,
        val leftGain: Float = 1.0f,
        val rightGain: Float = 1.0f,
        val preampDb: Float = 0.0f,
        val preampLinear: Float = 1.0f,
        val monoDownmix: Boolean = false,
        val stereoWidth: Float = 1.0f,
        val spatialWidenerStrength: Int = 0,
        val dspEqEnabled: Boolean = true,
        val configuredSampleRateHz: Int = 44100,
        val dspBandLevelsMb: IntArray = IntArray(STUDIO_10_BAND_FREQS_HZ.size),
        val bandCoefficients: Array<BiquadCoefficients> = Array(STUDIO_10_BAND_FREQS_HZ.size) { BiquadDspMath.UNITY_COEFFS },
        val hasActiveEq: Boolean = false,
        val parametricFilters: List<AutoEqFilterSpec> = emptyList(),
        val parametricCoefficients: Array<BiquadCoefficients> = emptyArray(),
        val parametricPreampDb: Float = 0.0f,
        val hasActiveParametric: Boolean = false,
        val effectivePreampLinear: Float = 1.0f,
        val crossfeedEnabled: Boolean = false,
        val crossfeedStrength: Float = 0.35f,
        val nightCompressorEnabled: Boolean = false,
        val tubeWarmthStrength: Float = 0.0f,
        val roomAmbienceStrength: Float = 0.0f,
        val compareBypassActive: Boolean = false,
        val loudnessMatchedEqAb: Boolean = true,
        val subBassMonoCutoffHz: Int = 0,
        val tiltEqDb: Float = 0f,
        val volumeCapDb: Float = 0f,
        val stereoSwapChannels: Boolean = false,
        val phaseInvertEnabled: Boolean = false
    ) {
        val effectiveStereoWidth: Float
            get() = if (dspEqEnabled && !compareBypassActive && spatialWidenerStrength > 0) {
                (stereoWidth + (spatialWidenerStrength.coerceIn(0, 1000) / 1000f) * 0.65f).coerceIn(0.0f, 2.0f)
            } else {
                stereoWidth
            }

        override fun equals(other: Any?): Boolean = dSnapshotEquals(this, other)

        override fun hashCode(): Int = dSnapshotHashCode(this)
    }

    class SharedMeterSlot {
        val version = AtomicLong(0L)
        @Volatile var leftLevel: Float = 0f
        @Volatile var rightLevel: Float = 0f
        @Volatile var peakLinear: Float = 0f
        @Volatile var clipHoldFrames: Int = 0
        @Volatile var abLoudnessMatchDb: Float = 0f
        @Volatile var volumeGuardActive: Boolean = false
        val spectrumBands = FloatArray(16)

        fun reset() {
            leftLevel = 0f
            rightLevel = 0f
            peakLinear = 0f
            clipHoldFrames = 0
            abLoudnessMatchDb = 0f
            volumeGuardActive = false
            for (i in spectrumBands.indices) spectrumBands[i] = 0f
            version.incrementAndGet()
        }
    }

    private val configRef = AtomicReference(DspConfigSnapshot())
    private val leftFilters = Array(STUDIO_10_BAND_FREQS_HZ.size) { BiquadState() }
    private val rightFilters = Array(STUDIO_10_BAND_FREQS_HZ.size) { BiquadState() }
    private val leftParametricFilters = Array(MAX_PARAMETRIC_FILTERS) { BiquadState() }
    private val rightParametricFilters = Array(MAX_PARAMETRIC_FILTERS) { BiquadState() }
    private val tiltEqStage = TiltEqStage()
    private val crossfeedStage = HeadphoneCrossfeedStage()
    private val nightCompressor = NightCompressorStage()
    private val tubeWarmthStage = TubeWarmthStage()
    private val roomAmbienceStage = RoomAmbienceStage()
    private val subBassMonoStage = SubBassMonoStage()
    private val loudnessMatchTracker = LoudnessMatchTracker()
    private val hearingSafeCapStage = HearingSafeCapStage()

    @Volatile private var pendingFilterReset = false
    @Volatile var isMeterPublisher: Boolean = true
    @Volatile var externalMeterTapActive: Boolean = false

    private val meterSnapshotRef = externalMeterRef ?: AtomicReference(AudioMeterSnapshot())
    internal val meterSlot = SharedMeterSlot()
    private var lastMaterializedMeterVersion = -1L
    private val scratchBandAccum = FloatArray(16)
    private val scratchBandCounts = IntArray(16)
    private val sampleLoop = StereoProcessorSampleLoop(
        leftFilters = leftFilters,
        rightFilters = rightFilters,
        leftParametricFilters = leftParametricFilters,
        rightParametricFilters = rightParametricFilters,
        tiltEqStage = tiltEqStage,
        crossfeedStage = crossfeedStage,
        nightCompressor = nightCompressor,
        tubeWarmthStage = tubeWarmthStage,
        roomAmbienceStage = roomAmbienceStage,
        subBassMonoStage = subBassMonoStage,
        loudnessMatchTracker = loudnessMatchTracker,
        hearingSafeCapStage = hearingSafeCapStage,
        scratchBandAccum = scratchBandAccum,
        scratchBandCounts = scratchBandCounts
    )

    fun sharedMeterReference(): AtomicReference<AudioMeterSnapshot> = meterSnapshotRef

    fun createMeterTapSink(): AudioMeterTapSink = AudioMeterTapSink(
        meterSlot = meterSlot,
        meterSnapshotRef = meterSnapshotRef,
        isPublisherProvider = { isMeterPublisher }
    )

    private inline fun updateConfig(transform: (DspConfigSnapshot) -> DspConfigSnapshot) {
        while (true) {
            val current = configRef.get()
            val next = transform(current)
            if (configRef.compareAndSet(current, next)) return
        }
    }

    fun getConfigSnapshot(): DspConfigSnapshot = configRef.get()

    fun setBalance(value: Float) {
        val clamped = value.takeIf { it.isFinite() }?.coerceIn(-1.0f, 1.0f) ?: 0.0f
        val (lGain, rGain) = BiquadDspMath.computeChannelGains(clamped)
        updateConfig { it.copy(balance = clamped, leftGain = lGain, rightGain = rGain) }
    }

    fun getBalance(): Float = configRef.get().balance

    fun setPreampDb(gainDb: Float) {
        val clamped = gainDb.takeIf { it.isFinite() }?.coerceIn(-12.0f, 12.0f) ?: 0.0f
        val linear = BiquadDspMath.dbToLinear(clamped)
        updateConfig { current ->
            val paraPre = if (current.dspEqEnabled && current.hasActiveParametric) current.parametricPreampDb else 0f
            current.copy(
                preampDb = clamped,
                preampLinear = linear,
                effectivePreampLinear = BiquadDspMath.dbToLinear(clamped + paraPre, minDb = -24.0f, maxDb = 12.0f)
            )
        }
    }

    fun getPreampDb(): Float = configRef.get().preampDb

    fun setMonoDownmix(enabled: Boolean) = updateConfig { it.copy(monoDownmix = enabled) }
    fun isMonoDownmix(): Boolean = configRef.get().monoDownmix

    fun setStereoWidth(width: Float) {
        val clamped = width.takeIf { it.isFinite() }?.coerceIn(0.0f, 2.0f) ?: 1.0f
        updateConfig { it.copy(stereoWidth = clamped) }
    }

    fun getStereoWidth(): Float = configRef.get().stereoWidth

    fun setSpatialWidenerStrength(strength: Int) {
        updateConfig { it.copy(spatialWidenerStrength = strength.coerceIn(0, 1000)) }
    }

    fun getSpatialWidenerStrength(): Int = configRef.get().spatialWidenerStrength

    fun setCrossfeed(enabled: Boolean, strength: Float = configRef.get().crossfeedStrength) {
        val clamped = strength.takeIf { it.isFinite() }?.coerceIn(0.0f, 1.0f) ?: 0.35f
        updateConfig { it.copy(crossfeedEnabled = enabled, crossfeedStrength = clamped) }
        if (!enabled) pendingFilterReset = true
    }

    fun setNightCompressorEnabled(enabled: Boolean) {
        updateConfig { it.copy(nightCompressorEnabled = enabled) }
        if (!enabled) pendingFilterReset = true
    }

    fun setTubeWarmth(strength: Float) {
        val clamped = strength.takeIf { it.isFinite() }?.coerceIn(0.0f, 1.0f) ?: 0.0f
        updateConfig { it.copy(tubeWarmthStrength = clamped) }
        if (clamped < 0.005f) pendingFilterReset = true
    }

    fun setRoomAmbience(strength: Float) {
        val clamped = strength.takeIf { it.isFinite() }?.coerceIn(0.0f, 1.0f) ?: 0.0f
        updateConfig { it.copy(roomAmbienceStrength = clamped) }
        if (clamped < 0.005f) pendingFilterReset = true
    }

    fun setDspBandLevelsMb(levelsMb: List<Int>) {
        val normalized = IntArray(STUDIO_10_BAND_FREQS_HZ.size) { idx ->
            levelsMb.getOrElse(idx) { 0 }.coerceIn(-1500, 1500)
        }
        updateConfig { current ->
            val coeffs = BiquadDspMath.buildCoefficientsArray(current.configuredSampleRateHz, normalized)
            current.copy(
                dspBandLevelsMb = normalized,
                bandCoefficients = coeffs,
                hasActiveEq = current.dspEqEnabled && BiquadDspMath.hasNonUnityCoeff(coeffs)
            )
        }
    }

    fun setParametricFilters(filters: List<AutoEqFilterSpec>, preampDb: Float = 0f) {
        val bounded = filters.filter { it.enabled }.take(MAX_PARAMETRIC_FILTERS)
        val clampedPreamp = preampDb.takeIf { it.isFinite() }?.coerceIn(-24.0f, 12.0f) ?: 0.0f
        updateConfig { current ->
            val paraCoeffs = BiquadDspMath.buildParametricCoefficientsArray(current.configuredSampleRateHz, bounded)
            val activePara = current.dspEqEnabled && BiquadDspMath.hasNonUnityCoeff(paraCoeffs)
            val appliedParaPre = if (activePara) clampedPreamp else 0f
            current.copy(
                parametricFilters = bounded,
                parametricCoefficients = paraCoeffs,
                parametricPreampDb = clampedPreamp,
                hasActiveParametric = activePara,
                effectivePreampLinear = BiquadDspMath.dbToLinear(current.preampDb + appliedParaPre, minDb = -24.0f, maxDb = 12.0f)
            )
        }
        pendingFilterReset = true
    }

    fun setDspEqEnabled(enabled: Boolean) {
        var changedToDisabled = false
        updateConfig { current ->
            if (current.dspEqEnabled == enabled) return@updateConfig current
            if (!enabled) changedToDisabled = true
            val activePara = enabled && BiquadDspMath.hasNonUnityCoeff(current.parametricCoefficients)
            val appliedParaPre = if (activePara) current.parametricPreampDb else 0f
            current.copy(
                dspEqEnabled = enabled,
                hasActiveEq = enabled && BiquadDspMath.hasNonUnityCoeff(current.bandCoefficients),
                hasActiveParametric = activePara,
                effectivePreampLinear = BiquadDspMath.dbToLinear(current.preampDb + appliedParaPre, minDb = -24.0f, maxDb = 12.0f)
            )
        }
        if (changedToDisabled) pendingFilterReset = true
    }

    fun isDspEqEnabled(): Boolean = configRef.get().dspEqEnabled
    fun setCompareBypassActive(bypass: Boolean) {
        updateConfig { current ->
            if (current.compareBypassActive == bypass) current else current.copy(compareBypassActive = bypass)
        }
        pendingFilterReset = true
    }
    fun isCompareBypassActive(): Boolean = configRef.get().compareBypassActive
    fun setLoudnessMatchedEqAb(enabled: Boolean) {
        updateConfig { current ->
            if (current.loudnessMatchedEqAb == enabled) current else current.copy(loudnessMatchedEqAb = enabled)
        }
    }
    fun isLoudnessMatchedEqAb(): Boolean = configRef.get().loudnessMatchedEqAb
    fun getAbLoudnessMatchDb(): Float = meterSlot.abLoudnessMatchDb
    fun setSubBassMonoCutoffHz(cutoffHz: Int) {
        val safe = com.example.data.model.sanitizeSubBassMonoCutoffHz(cutoffHz)
        updateConfig { current ->
            if (current.subBassMonoCutoffHz == safe) current else current.copy(subBassMonoCutoffHz = safe)
        }
        if (safe == 0) pendingFilterReset = true
    }
    fun getSubBassMonoCutoffHz(): Int = configRef.get().subBassMonoCutoffHz
    fun setTiltEqDb(db: Float) {
        val safe = sanitizeTiltEqDb(db)
        updateConfig { current -> if (current.tiltEqDb == safe) current else current.copy(tiltEqDb = safe) }
        if (kotlin.math.abs(safe) < 0.05f) pendingFilterReset = true
    }
    fun getTiltEqDb(): Float = configRef.get().tiltEqDb
    fun setVolumeCapDb(db: Float) {
        val safe = sanitizeVolumeCapDb(db)
        updateConfig { current -> if (current.volumeCapDb == safe) current else current.copy(volumeCapDb = safe) }
    }
    fun getVolumeCapDb(): Float = configRef.get().volumeCapDb
    fun isVolumeGuardActive(): Boolean = meterSlot.volumeGuardActive
    fun setStereoSwapChannels(enabled: Boolean) {
        updateConfig { current -> if (current.stereoSwapChannels == enabled) current else current.copy(stereoSwapChannels = enabled) }
    }
    fun isStereoSwapChannels(): Boolean = configRef.get().stereoSwapChannels
    fun setPhaseInvertEnabled(enabled: Boolean) {
        updateConfig { current -> if (current.phaseInvertEnabled == enabled) current else current.copy(phaseInvertEnabled = enabled) }
    }
    fun isPhaseInvertEnabled(): Boolean = configRef.get().phaseInvertEnabled
    fun getDspBandLevelsMb(): List<Int> = configRef.get().dspBandLevelsMb.toList()
    fun getParametricFilters(): List<AutoEqFilterSpec> = configRef.get().parametricFilters.toList()
    fun getParametricPreampDb(): Float = configRef.get().parametricPreampDb

    fun getMeterSnapshot(): AudioMeterSnapshot {
        val currentVersion = meterSlot.version.get()
        if (isMeterPublisher && currentVersion != lastMaterializedMeterVersion && currentVersion > 0L) {
            val peak = meterSlot.peakLinear
            val built = AudioMeterSnapshot(
                leftLevel = meterSlot.leftLevel,
                rightLevel = meterSlot.rightLevel,
                spectrumBands = List(16) { idx -> meterSlot.spectrumBands[idx].coerceIn(0.05f, 1f) },
                peakDb = BiquadDspMath.linearPeakToDb(peak),
                isClipping = meterSlot.clipHoldFrames > 0 || peak >= AudioMeterTapSink.CLIP_THRESHOLD_LINEAR,
                volumeGuardActive = meterSlot.volumeGuardActive
            )
            meterSnapshotRef.set(built)
            lastMaterializedMeterVersion = currentVersion
            return built
        }
        return meterSnapshotRef.get()
    }

    fun resetMeters() {
        if (isMeterPublisher) {
            meterSlot.reset()
            lastMaterializedMeterVersion = meterSlot.version.get()
            meterSnapshotRef.set(AudioMeterSnapshot())
        }
    }

    private fun resetFilterStates() = sampleLoop.resetAll(meterSlot)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.channelCount != 2 && inputAudioFormat.channelCount != 1) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        if (inputAudioFormat.sampleRate > 0) {
            val targetRate = inputAudioFormat.sampleRate
            sampleLoop.configureSampleRate(targetRate, configRef.get())
            if (configRef.get().configuredSampleRateHz != targetRate) {
                updateConfig { current ->
                    val coeffs = BiquadDspMath.buildCoefficientsArray(targetRate, current.dspBandLevelsMb)
                    val paraCoeffs = BiquadDspMath.buildParametricCoefficientsArray(targetRate, current.parametricFilters)
                    val activePara = current.dspEqEnabled && BiquadDspMath.hasNonUnityCoeff(paraCoeffs)
                    val appliedParaPre = if (activePara) current.parametricPreampDb else 0f
                    current.copy(
                        configuredSampleRateHz = targetRate,
                        bandCoefficients = coeffs,
                        hasActiveEq = current.dspEqEnabled && BiquadDspMath.hasNonUnityCoeff(coeffs),
                        parametricCoefficients = paraCoeffs,
                        hasActiveParametric = activePara,
                        effectivePreampLinear = BiquadDspMath.dbToLinear(current.preampDb + appliedParaPre, minDb = -24.0f, maxDb = 12.0f)
                    )
                }
                pendingFilterReset = true
            }
        }
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun onFlush() {
        super.onFlush()
        resetFilterStates()
        pendingFilterReset = false
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return
        if (pendingFilterReset) { resetFilterStates(); pendingFilterReset = false }
        val outBuffer = replaceOutputBuffer(remaining)
        sampleLoop.processBuffer(
            inputBuffer = inputBuffer,
            outBuffer = outBuffer,
            config = configRef.get(),
            channels = outputAudioFormat.channelCount,
            encoding = outputAudioFormat.encoding,
            recordInlineMeters = !externalMeterTapActive && isMeterPublisher,
            meterSlot = meterSlot
        )
    }

    override fun onReset() {
        super.onReset()
        resetFilterStates()
        pendingFilterReset = false
        resetMeters()
    }

    companion object {
        const val MAX_PARAMETRIC_FILTERS = BiquadDspMath.MAX_PARAMETRIC_FILTERS
        val UNITY_COEFFS = BiquadDspMath.UNITY_COEFFS

        internal fun buildCoefficientsArray(sampleRateHz: Int, levelsMb: IntArray) =
            BiquadDspMath.buildCoefficientsArray(sampleRateHz, levelsMb)

        internal fun buildParametricCoefficientsArray(sampleRateHz: Int, filters: List<AutoEqFilterSpec>) =
            BiquadDspMath.buildParametricCoefficientsArray(sampleRateHz, filters)

        fun computeParametricBiquadCoefficients(sampleRateHz: Int, filter: AutoEqFilterSpec) =
            BiquadDspMath.computeParametricBiquadCoefficients(sampleRateHz, filter)

        fun computeBiquadCoefficients(sampleRateHz: Int, freqHz: Int, gainDb: Float, q: Double = 1.41) =
            BiquadDspMath.computeBiquadCoefficients(sampleRateHz, freqHz, gainDb, q)

        fun applyStereoWidth(left: Float, right: Float, width: Float) =
            BiquadDspMath.applyStereoWidth(left, right, width)

        fun computeChannelGains(balance: Float) = BiquadDspMath.computeChannelGains(balance)

        fun dbToLinear(gainDb: Float, minDb: Float = -12.0f, maxDb: Float = 12.0f) =
            BiquadDspMath.dbToLinear(gainDb, minDb, maxDb)

        fun softLimit(sample: Float) = BiquadDspMath.softLimit(sample)

        fun processStereoSample(
            rawLeft: Float,
            rawRight: Float,
            monoDownmix: Boolean,
            preampLinear: Float,
            leftGain: Float,
            rightGain: Float,
            stereoWidth: Float = 1.0f
        ) = BiquadDspMath.processStereoSample(rawLeft, rawRight, monoDownmix, preampLinear, leftGain, rightGain, stereoWidth)
    }
}
