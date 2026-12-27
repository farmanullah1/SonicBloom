package com.example.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AutoEqFilterSpec
import com.example.data.model.STUDIO_10_BAND_FREQS_HZ
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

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
        val nightCompressorEnabled: Boolean = false
    ) {
        val effectiveStereoWidth: Float
            get() = if (dspEqEnabled && spatialWidenerStrength > 0) {
                (stereoWidth + (spatialWidenerStrength.coerceIn(0, 1000) / 1000f) * 0.65f).coerceIn(0.0f, 2.0f)
            } else {
                stereoWidth
            }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is DspConfigSnapshot) return false
            return balance == other.balance &&
                leftGain == other.leftGain &&
                rightGain == other.rightGain &&
                preampDb == other.preampDb &&
                preampLinear == other.preampLinear &&
                monoDownmix == other.monoDownmix &&
                stereoWidth == other.stereoWidth &&
                spatialWidenerStrength == other.spatialWidenerStrength &&
                dspEqEnabled == other.dspEqEnabled &&
                configuredSampleRateHz == other.configuredSampleRateHz &&
                hasActiveEq == other.hasActiveEq &&
                dspBandLevelsMb.contentEquals(other.dspBandLevelsMb) &&
                bandCoefficients.contentEquals(other.bandCoefficients) &&
                parametricFilters == other.parametricFilters &&
                parametricCoefficients.contentEquals(other.parametricCoefficients) &&
                parametricPreampDb == other.parametricPreampDb &&
                hasActiveParametric == other.hasActiveParametric &&
                effectivePreampLinear == other.effectivePreampLinear &&
                crossfeedEnabled == other.crossfeedEnabled &&
                crossfeedStrength == other.crossfeedStrength &&
                nightCompressorEnabled == other.nightCompressorEnabled
        }

        override fun hashCode(): Int {
            var result = balance.hashCode()
            result = 31 * result + preampDb.hashCode()
            result = 31 * result + parametricPreampDb.hashCode()
            result = 31 * result + monoDownmix.hashCode()
            result = 31 * result + stereoWidth.hashCode()
            result = 31 * result + spatialWidenerStrength
            result = 31 * result + dspEqEnabled.hashCode()
            result = 31 * result + configuredSampleRateHz
            result = 31 * result + dspBandLevelsMb.contentHashCode()
            result = 31 * result + parametricFilters.hashCode()
            result = 31 * result + crossfeedEnabled.hashCode()
            result = 31 * result + crossfeedStrength.hashCode()
            result = 31 * result + nightCompressorEnabled.hashCode()
            return result
        }
    }

    class SharedMeterSlot {
        val version = AtomicLong(0L)
        @Volatile var leftLevel: Float = 0f
        @Volatile var rightLevel: Float = 0f
        @Volatile var peakLinear: Float = 0f
        @Volatile var clipHoldFrames: Int = 0
        val spectrumBands = FloatArray(16)

        fun reset() {
            leftLevel = 0f
            rightLevel = 0f
            peakLinear = 0f
            clipHoldFrames = 0
            for (i in spectrumBands.indices) spectrumBands[i] = 0f
            version.incrementAndGet()
        }
    }

    private class BiquadState {
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0

        fun reset() {
            x1 = 0.0; x2 = 0.0; y1 = 0.0; y2 = 0.0
        }

        fun process(input: Double, c: BiquadCoefficients): Double {
            if (!input.isFinite()) { reset(); return 0.0 }
            if (c.isUnity) return input
            val y = c.b0 * input + c.b1 * x1 + c.b2 * x2 - c.a1 * y1 - c.a2 * y2
            if (!y.isFinite()) { reset(); return input.coerceIn(-1.5, 1.5) }
            x2 = x1; x1 = input; y2 = y1; y1 = y
            return y
        }
    }

    private val configRef = AtomicReference(DspConfigSnapshot())
    private val leftFilters = Array(STUDIO_10_BAND_FREQS_HZ.size) { BiquadState() }
    private val rightFilters = Array(STUDIO_10_BAND_FREQS_HZ.size) { BiquadState() }
    private val leftParametricFilters = Array(MAX_PARAMETRIC_FILTERS) { BiquadState() }
    private val rightParametricFilters = Array(MAX_PARAMETRIC_FILTERS) { BiquadState() }
    private val crossfeedStage = HeadphoneCrossfeedStage()
    private val nightCompressor = NightCompressorStage()

    @Volatile private var pendingFilterReset = false
    @Volatile var isMeterPublisher: Boolean = true
    @Volatile var externalMeterTapActive: Boolean = false

    private val meterSnapshotRef = externalMeterRef ?: AtomicReference(AudioMeterSnapshot())
    internal val meterSlot = SharedMeterSlot()
    private var lastMaterializedMeterVersion = -1L
    private val scratchBandAccum = FloatArray(16)
    private val scratchBandCounts = IntArray(16)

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
                isClipping = meterSlot.clipHoldFrames > 0 || peak >= AudioMeterTapSink.CLIP_THRESHOLD_LINEAR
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

    private fun resetFilterStates() {
        for (i in leftFilters.indices) {
            leftFilters[i].reset(); rightFilters[i].reset()
        }
        for (i in leftParametricFilters.indices) {
            leftParametricFilters[i].reset(); rightParametricFilters[i].reset()
        }
        crossfeedStage.reset()
        nightCompressor.reset()
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.channelCount != 2 && inputAudioFormat.channelCount != 1) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        if (inputAudioFormat.sampleRate > 0) {
            val targetRate = inputAudioFormat.sampleRate
            crossfeedStage.configureSampleRate(targetRate)
            nightCompressor.configureSampleRate(targetRate)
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

    private fun applyEqStereo(inL: Float, inR: Float, config: DspConfigSnapshot): Pair<Double, Double> {
        var eqL = inL.toDouble()
        var eqR = inR.toDouble()
        if (config.hasActiveParametric) {
            val para = config.parametricCoefficients
            for (p in para.indices) {
                val c = para[p]
                if (!c.isUnity) {
                    eqL = leftParametricFilters[p].process(eqL, c)
                    eqR = rightParametricFilters[p].process(eqR, c)
                }
            }
        }
        if (config.hasActiveEq) {
            val eq = config.bandCoefficients
            for (b in eq.indices) {
                val c = eq[b]
                if (!c.isUnity) {
                    eqL = leftFilters[b].process(eqL, c)
                    eqR = rightFilters[b].process(eqR, c)
                }
            }
        }
        return eqL to eqR
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return
        if (pendingFilterReset) { resetFilterStates(); pendingFilterReset = false }

        val outBuffer = replaceOutputBuffer(remaining)
        val config = configRef.get()
        val width = config.effectiveStereoWidth
        val applyWidth = !config.monoDownmix && abs(width - 1.0f) >= 0.001f
        val halfWidth = 0.5f * width
        val useCrossfeed = !config.monoDownmix && config.crossfeedEnabled && config.crossfeedStrength > 0.005f
        val useNightComp = config.nightCompressorEnabled
        val channels = outputAudioFormat.channelCount
        val encoding = outputAudioFormat.encoding

        val recordInlineMeters = !externalMeterTapActive && isMeterPublisher
        var sumLeftSq = 0.0
        var sumRightSq = 0.0
        var blockPeak = 0f
        var frameCount = 0
        if (recordInlineMeters) {
            for (i in 0 until 16) { scratchBandAccum[i] = 0f; scratchBandCounts[i] = 0 }
        }

        val isPcm16 = encoding == C.ENCODING_PCM_16BIT
        val isPcmFloat = encoding == C.ENCODING_PCM_FLOAT
        if (!isPcm16 && !isPcmFloat) {
            outBuffer.put(inputBuffer)
            outBuffer.flip()
            return
        }
        val frameBytes = (if (isPcm16) 2 else 4) * channels

        while (inputBuffer.remaining() >= frameBytes) {
            var sampleL = if (isPcm16) inputBuffer.short.toFloat() / 32768f else inputBuffer.float.let { if (it.isFinite()) it else 0f }
            var sampleR = if (channels == 2) {
                if (isPcm16) inputBuffer.short.toFloat() / 32768f else inputBuffer.float.let { if (it.isFinite()) it else 0f }
            } else {
                sampleL
            }

            if (config.hasActiveEq || config.hasActiveParametric) {
                val (eqL, eqR) = applyEqStereo(sampleL, sampleR, config)
                sampleL = eqL.toFloat()
                sampleR = if (channels == 2) eqR.toFloat() else eqL.toFloat()
            }

            var baseL: Float
            var baseR: Float
            if (channels == 1) {
                baseL = sampleL
                baseR = sampleL
            } else if (config.monoDownmix) {
                val summed = (sampleL + sampleR) * 0.5f
                baseL = summed; baseR = summed
            } else if (applyWidth) {
                val mid = (sampleL + sampleR) * 0.5f
                val side = (sampleL - sampleR) * halfWidth
                baseL = mid + side; baseR = mid - side
            } else {
                baseL = sampleL; baseR = sampleR
            }

            if (useCrossfeed && channels == 2) {
                crossfeedStage.process(baseL, baseR, config.crossfeedStrength)
                baseL = crossfeedStage.outLeft
                baseR = crossfeedStage.outRight
            }

            val compGain = if (useNightComp) nightCompressor.computeGain(baseL, baseR) else 1.0f
            val procL = BiquadDspMath.softLimit(baseL * config.effectivePreampLinear * config.leftGain * compGain)
            val procR = if (channels == 2) {
                BiquadDspMath.softLimit(baseR * config.effectivePreampLinear * config.rightGain * compGain)
            } else {
                procL
            }

            if (isPcm16) {
                outBuffer.putShort((procL * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                if (channels == 2) {
                    outBuffer.putShort((procR * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                }
            } else {
                outBuffer.putFloat(procL)
                if (channels == 2) outBuffer.putFloat(procR)
            }

            if (recordInlineMeters) {
                sumLeftSq += procL * procL
                sumRightSq += procR * procR
                blockPeak = max(blockPeak, max(abs(procL), abs(procR)))
                val bucket = frameCount and 15
                scratchBandAccum[bucket] += (abs(procL) + abs(procR)) * 0.5f
                scratchBandCounts[bucket]++
            }
            frameCount++
        }

        while (inputBuffer.hasRemaining()) outBuffer.put(inputBuffer.get())
        outBuffer.flip()

        if (recordInlineMeters && frameCount > 0) {
            publishPrimitiveMeters(sumLeftSq, sumRightSq, blockPeak, frameCount)
        }
    }

    private fun publishPrimitiveMeters(sumLeftSq: Double, sumRightSq: Double, blockPeak: Float, frameCount: Int) {
        val rmsL = sqrt(sumLeftSq / frameCount).toFloat().let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
        val rmsR = sqrt(sumRightSq / frameCount).toFloat().let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
        val prevL = meterSlot.leftLevel.let { if (it.isFinite()) it else 0f }
        val prevR = meterSlot.rightLevel.let { if (it.isFinite()) it else 0f }
        meterSlot.leftLevel = (prevL * 0.45f + (rmsL * 1.85f).coerceIn(0f, 1f) * 0.55f).coerceIn(0f, 1f)
        meterSlot.rightLevel = (prevR * 0.45f + (rmsR * 1.85f).coerceIn(0f, 1f) * 0.55f).coerceIn(0f, 1f)
        val safePeak = if (blockPeak.isFinite()) blockPeak.coerceIn(0f, 2f) else 0f
        meterSlot.peakLinear = max(safePeak, meterSlot.peakLinear * 0.88f)
        if (safePeak >= AudioMeterTapSink.CLIP_THRESHOLD_LINEAR) {
            meterSlot.clipHoldFrames = AudioMeterTapSink.CLIP_HOLD_BLOCKS
        } else if (meterSlot.clipHoldFrames > 0) {
            meterSlot.clipHoldFrames--
        }
        for (idx in 0 until 16) {
            val count = scratchBandCounts[idx]
            val rawBand = if (count > 0) (scratchBandAccum[idx] / count) * 2.2f else 0f
            val safeRaw = if (rawBand.isFinite()) rawBand.coerceIn(0f, 1f) else 0f
            val prevVal = meterSlot.spectrumBands[idx].let { if (it.isFinite()) it else 0f }
            meterSlot.spectrumBands[idx] = (prevVal * 0.4f + safeRaw * 0.6f).coerceIn(0.05f, 1f)
        }
        meterSlot.version.incrementAndGet()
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
