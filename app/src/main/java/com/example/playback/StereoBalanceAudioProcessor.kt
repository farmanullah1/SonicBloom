package com.example.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AutoEqFilterSpec
import com.example.data.model.AutoEqFilterType
import com.example.data.model.STUDIO_10_BAND_FREQS_HZ
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Lock-free, zero-allocation PCM audio DSP processor providing:
 * - 10-band studio peaking biquad EQ
 * - Preamp gain (-12..+12 dB)
 * - Stereo balance (-1..+1)
 * - Mid/Side stereo width (0..2)
 * - Mono downmix & soft tanh limiting
 *
 * Configuration updates are published via a single immutable [DspConfigSnapshot] in an
 * [AtomicReference] so the audio render thread never observes torn multi-field updates or
 * contends on locks.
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
        val dspEqEnabled: Boolean = true,
        val configuredSampleRateHz: Int = 44100,
        val dspBandLevelsMb: IntArray = IntArray(STUDIO_10_BAND_FREQS_HZ.size),
        val bandCoefficients: Array<BiquadCoefficients> = Array(STUDIO_10_BAND_FREQS_HZ.size) { UNITY_COEFFS },
        val hasActiveEq: Boolean = false,
        val parametricFilters: List<AutoEqFilterSpec> = emptyList(),
        val parametricCoefficients: Array<BiquadCoefficients> = emptyArray(),
        val parametricPreampDb: Float = 0.0f,
        val hasActiveParametric: Boolean = false,
        val effectivePreampLinear: Float = 1.0f
    ) {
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
                dspEqEnabled == other.dspEqEnabled &&
                configuredSampleRateHz == other.configuredSampleRateHz &&
                hasActiveEq == other.hasActiveEq &&
                dspBandLevelsMb.contentEquals(other.dspBandLevelsMb) &&
                bandCoefficients.contentEquals(other.bandCoefficients) &&
                parametricFilters == other.parametricFilters &&
                parametricCoefficients.contentEquals(other.parametricCoefficients) &&
                parametricPreampDb == other.parametricPreampDb &&
                hasActiveParametric == other.hasActiveParametric &&
                effectivePreampLinear == other.effectivePreampLinear
        }

        override fun hashCode(): Int {
            var result = balance.hashCode()
            result = 31 * result + preampDb.hashCode()
            result = 31 * result + parametricPreampDb.hashCode()
            result = 31 * result + monoDownmix.hashCode()
            result = 31 * result + stereoWidth.hashCode()
            result = 31 * result + dspEqEnabled.hashCode()
            result = 31 * result + configuredSampleRateHz
            result = 31 * result + dspBandLevelsMb.contentHashCode()
            result = 31 * result + parametricFilters.hashCode()
            return result
        }
    }

    /**
     * Preallocated lock-free meter state updated in-place using primitives so audio-thread
     * callbacks allocate zero objects; [getMeterSnapshot] lazily constructs [AudioMeterSnapshot]
     * at the UI polling cadence.
     */
    class SharedMeterSlot {
        val version = AtomicLong(0L)
        @Volatile var leftLevel: Float = 0f
        @Volatile var rightLevel: Float = 0f
        val spectrumBands = FloatArray(16)

        fun reset() {
            leftLevel = 0f
            rightLevel = 0f
            for (i in spectrumBands.indices) {
                spectrumBands[i] = 0f
            }
            version.incrementAndGet()
        }
    }

    private class BiquadState {
        var x1: Double = 0.0
        var x2: Double = 0.0
        var y1: Double = 0.0
        var y2: Double = 0.0

        fun reset() {
            x1 = 0.0
            x2 = 0.0
            y1 = 0.0
            y2 = 0.0
        }

        fun process(input: Double, c: BiquadCoefficients): Double {
            if (!input.isFinite()) {
                reset()
                return 0.0
            }
            if (c.isUnity) return input
            val y = c.b0 * input + c.b1 * x1 + c.b2 * x2 - c.a1 * y1 - c.a2 * y2
            if (!y.isFinite()) {
                reset()
                return input.coerceIn(-1.5, 1.5)
            }
            x2 = x1
            x1 = input
            y2 = y1
            y1 = y
            return y
        }
    }

    private val configRef = AtomicReference(DspConfigSnapshot())
    private val leftFilters = Array(STUDIO_10_BAND_FREQS_HZ.size) { BiquadState() }
    private val rightFilters = Array(STUDIO_10_BAND_FREQS_HZ.size) { BiquadState() }
    private val leftParametricFilters = Array(MAX_PARAMETRIC_FILTERS) { BiquadState() }
    private val rightParametricFilters = Array(MAX_PARAMETRIC_FILTERS) { BiquadState() }
    @Volatile
    private var pendingFilterReset = false

    @Volatile
    var isMeterPublisher: Boolean = true

    /**
     * When a [TeeAudioProcessor] carrying [AudioMeterTapSink] is attached downstream in the
     * ExoPlayer sink, metering runs strictly inside that tap so [queueInput] stays purely DSP-only.
     * Direct unit tests calling [queueInput] without a sink still compute primitive meters lazily.
     */
    @Volatile
    var externalMeterTapActive: Boolean = false

    private val meterSnapshotRef = externalMeterRef ?: AtomicReference(AudioMeterSnapshot())
    internal val meterSlot = SharedMeterSlot()
    private var lastMaterializedMeterVersion = -1L

    // Preallocated scratch accumulators for fallback metering when no TeeAudioProcessor tap is active.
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
        val leftGain = if (clamped > 0f) (1.0f - clamped).coerceIn(0f, 1f) else 1.0f
        val rightGain = if (clamped < 0f) (1.0f + clamped).coerceIn(0f, 1f) else 1.0f
        updateConfig { it.copy(balance = clamped, leftGain = leftGain, rightGain = rightGain) }
    }

    fun getBalance(): Float = configRef.get().balance

    fun setPreampDb(gainDb: Float) {
        val clamped = gainDb.takeIf { it.isFinite() }?.coerceIn(-12.0f, 12.0f) ?: 0.0f
        val linear = dbToLinear(clamped)
        updateConfig { current ->
            val paraPre = if (current.dspEqEnabled && current.hasActiveParametric) current.parametricPreampDb else 0f
            current.copy(
                preampDb = clamped,
                preampLinear = linear,
                effectivePreampLinear = dbToLinear(clamped + paraPre, minDb = -24.0f, maxDb = 12.0f)
            )
        }
    }

    fun getPreampDb(): Float = configRef.get().preampDb

    fun setMonoDownmix(enabled: Boolean) {
        updateConfig { it.copy(monoDownmix = enabled) }
    }

    fun isMonoDownmix(): Boolean = configRef.get().monoDownmix

    fun setStereoWidth(width: Float) {
        val clamped = width.takeIf { it.isFinite() }?.coerceIn(0.0f, 2.0f) ?: 1.0f
        updateConfig { it.copy(stereoWidth = clamped) }
    }

    fun getStereoWidth(): Float = configRef.get().stereoWidth

    fun setDspBandLevelsMb(levelsMb: List<Int>) {
        val normalized = IntArray(STUDIO_10_BAND_FREQS_HZ.size) { idx ->
            levelsMb.getOrElse(idx) { 0 }.coerceIn(-1500, 1500)
        }
        updateConfig { current ->
            val coeffs = buildCoefficientsArray(current.configuredSampleRateHz, normalized)
            current.copy(
                dspBandLevelsMb = normalized,
                bandCoefficients = coeffs,
                hasActiveEq = current.dspEqEnabled && hasNonUnityCoeff(coeffs)
            )
        }
    }

    fun setParametricFilters(filters: List<AutoEqFilterSpec>, preampDb: Float = 0f) {
        val bounded = filters.filter { it.enabled }.take(MAX_PARAMETRIC_FILTERS)
        val clampedPreamp = preampDb.takeIf { it.isFinite() }?.coerceIn(-24.0f, 12.0f) ?: 0.0f
        updateConfig { current ->
            val paraCoeffs = buildParametricCoefficientsArray(current.configuredSampleRateHz, bounded)
            val activePara = current.dspEqEnabled && hasNonUnityCoeff(paraCoeffs)
            val appliedParaPre = if (activePara) clampedPreamp else 0f
            current.copy(
                parametricFilters = bounded,
                parametricCoefficients = paraCoeffs,
                parametricPreampDb = clampedPreamp,
                hasActiveParametric = activePara,
                effectivePreampLinear = dbToLinear(current.preampDb + appliedParaPre, minDb = -24.0f, maxDb = 12.0f)
            )
        }
        pendingFilterReset = true
    }

    fun setDspEqEnabled(enabled: Boolean) {
        var changedToDisabled = false
        updateConfig { current ->
            if (current.dspEqEnabled == enabled) return@updateConfig current
            if (!enabled) changedToDisabled = true
            val activePara = enabled && hasNonUnityCoeff(current.parametricCoefficients)
            val appliedParaPre = if (activePara) current.parametricPreampDb else 0f
            current.copy(
                dspEqEnabled = enabled,
                hasActiveEq = enabled && hasNonUnityCoeff(current.bandCoefficients),
                hasActiveParametric = activePara,
                effectivePreampLinear = dbToLinear(current.preampDb + appliedParaPre, minDb = -24.0f, maxDb = 12.0f)
            )
        }
        if (changedToDisabled) {
            pendingFilterReset = true
        }
    }

    fun isDspEqEnabled(): Boolean = configRef.get().dspEqEnabled

    fun getDspBandLevelsMb(): List<Int> = configRef.get().dspBandLevelsMb.toList()

    fun getParametricFilters(): List<AutoEqFilterSpec> = configRef.get().parametricFilters.toList()

    fun getParametricPreampDb(): Float = configRef.get().parametricPreampDb

    fun getMeterSnapshot(): AudioMeterSnapshot {
        val currentVersion = meterSlot.version.get()
        if (isMeterPublisher && currentVersion != lastMaterializedMeterVersion && currentVersion > 0L) {
            val built = AudioMeterSnapshot(
                leftLevel = meterSlot.leftLevel,
                rightLevel = meterSlot.rightLevel,
                spectrumBands = List(16) { idx -> meterSlot.spectrumBands[idx].coerceIn(0.05f, 1f) }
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
            leftFilters[i].reset()
            rightFilters[i].reset()
        }
        for (i in leftParametricFilters.indices) {
            leftParametricFilters[i].reset()
            rightParametricFilters[i].reset()
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.channelCount != 2 && inputAudioFormat.channelCount != 1) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        if (inputAudioFormat.sampleRate > 0) {
            val targetRate = inputAudioFormat.sampleRate
            if (configRef.get().configuredSampleRateHz != targetRate) {
                updateConfig { current ->
                    val coeffs = buildCoefficientsArray(targetRate, current.dspBandLevelsMb)
                    val paraCoeffs = buildParametricCoefficientsArray(targetRate, current.parametricFilters)
                    val activePara = current.dspEqEnabled && hasNonUnityCoeff(paraCoeffs)
                    val appliedParaPre = if (activePara) current.parametricPreampDb else 0f
                    current.copy(
                        configuredSampleRateHz = targetRate,
                        bandCoefficients = coeffs,
                        hasActiveEq = current.dspEqEnabled && hasNonUnityCoeff(coeffs),
                        parametricCoefficients = paraCoeffs,
                        hasActiveParametric = activePara,
                        effectivePreampLinear = dbToLinear(current.preampDb + appliedParaPre, minDb = -24.0f, maxDb = 12.0f)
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

        if (pendingFilterReset) {
            resetFilterStates()
            pendingFilterReset = false
        }

        val outBuffer = replaceOutputBuffer(remaining)
        val config = configRef.get()
        val preampLinear = config.effectivePreampLinear
        val leftGain = config.leftGain
        val rightGain = config.rightGain
        val isMono = config.monoDownmix
        val width = config.stereoWidth
        val applyWidth = !isMono && abs(width - 1.0f) >= 0.001f
        val halfWidth = 0.5f * width
        val coeffs = config.bandCoefficients
        val hasActiveEq = config.hasActiveEq
        val paraCoeffs = config.parametricCoefficients
        val hasActiveParametric = config.hasActiveParametric
        val channels = outputAudioFormat.channelCount
        val encoding = outputAudioFormat.encoding

        val recordInlineMeters = !externalMeterTapActive && isMeterPublisher
        var sumLeftSq = 0.0
        var sumRightSq = 0.0
        var frameCount = 0
        if (recordInlineMeters) {
            for (i in 0 until 16) {
                scratchBandAccum[i] = 0f
                scratchBandCounts[i] = 0
            }
        }

        if (encoding == C.ENCODING_PCM_16BIT) {
            if (channels == 2) {
                while (inputBuffer.remaining() >= 4) {
                    var sampleL = inputBuffer.short.toFloat() / 32768f
                    var sampleR = inputBuffer.short.toFloat() / 32768f
                    if (hasActiveEq || hasActiveParametric) {
                        var eqL = sampleL.toDouble()
                        var eqR = sampleR.toDouble()
                        if (hasActiveParametric) {
                            for (p in paraCoeffs.indices) {
                                val c = paraCoeffs[p]
                                if (!c.isUnity) {
                                    eqL = leftParametricFilters[p].process(eqL, c)
                                    eqR = rightParametricFilters[p].process(eqR, c)
                                }
                            }
                        }
                        if (hasActiveEq) {
                            for (b in coeffs.indices) {
                                val c = coeffs[b]
                                if (!c.isUnity) {
                                    eqL = leftFilters[b].process(eqL, c)
                                    eqR = rightFilters[b].process(eqR, c)
                                }
                            }
                        }
                        sampleL = eqL.toFloat()
                        sampleR = eqR.toFloat()
                    }
                    val baseL: Float
                    val baseR: Float
                    if (isMono) {
                        val summed = (sampleL + sampleR) * 0.5f
                        baseL = summed
                        baseR = summed
                    } else if (applyWidth) {
                        val safeL = if (sampleL.isFinite()) sampleL else 0f
                        val safeR = if (sampleR.isFinite()) sampleR else 0f
                        val mid = (safeL + safeR) * 0.5f
                        val side = (safeL - safeR) * halfWidth
                        baseL = mid + side
                        baseR = mid - side
                    } else {
                        baseL = if (sampleL.isFinite()) sampleL else 0f
                        baseR = if (sampleR.isFinite()) sampleR else 0f
                    }
                    val procL = softLimit(baseL * preampLinear * leftGain)
                    val procR = softLimit(baseR * preampLinear * rightGain)
                    outBuffer.putShort((procL * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                    outBuffer.putShort((procR * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())

                    if (recordInlineMeters) {
                        sumLeftSq += procL * procL
                        sumRightSq += procR * procR
                        val bucket = frameCount and 15
                        scratchBandAccum[bucket] += (abs(procL) + abs(procR)) * 0.5f
                        scratchBandCounts[bucket]++
                    }
                    frameCount++
                }
            } else {
                while (inputBuffer.remaining() >= 2) {
                    var rawM = inputBuffer.short.toFloat() / 32768f
                    if (hasActiveEq || hasActiveParametric) {
                        var eqM = rawM.toDouble()
                        if (hasActiveParametric) {
                            for (p in paraCoeffs.indices) {
                                val c = paraCoeffs[p]
                                if (!c.isUnity) {
                                    eqM = leftParametricFilters[p].process(eqM, c)
                                }
                            }
                        }
                        if (hasActiveEq) {
                            for (b in coeffs.indices) {
                                val c = coeffs[b]
                                if (!c.isUnity) {
                                    eqM = leftFilters[b].process(eqM, c)
                                }
                            }
                        }
                        rawM = eqM.toFloat()
                    }
                    val proc = softLimit(rawM * preampLinear)
                    outBuffer.putShort((proc * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                    if (recordInlineMeters) {
                        sumLeftSq += proc * proc
                        sumRightSq += proc * proc
                        val bucket = frameCount and 15
                        scratchBandAccum[bucket] += abs(proc)
                        scratchBandCounts[bucket]++
                    }
                    frameCount++
                }
            }
            while (inputBuffer.hasRemaining()) {
                outBuffer.put(inputBuffer.get())
            }
        } else if (encoding == C.ENCODING_PCM_FLOAT) {
            if (channels == 2) {
                while (inputBuffer.remaining() >= 8) {
                    val rawL = inputBuffer.float
                    val rawR = inputBuffer.float
                    var sampleL = if (rawL.isFinite()) rawL else 0f
                    var sampleR = if (rawR.isFinite()) rawR else 0f
                    if (hasActiveEq || hasActiveParametric) {
                        var eqL = sampleL.toDouble()
                        var eqR = sampleR.toDouble()
                        if (hasActiveParametric) {
                            for (p in paraCoeffs.indices) {
                                val c = paraCoeffs[p]
                                if (!c.isUnity) {
                                    eqL = leftParametricFilters[p].process(eqL, c)
                                    eqR = rightParametricFilters[p].process(eqR, c)
                                }
                            }
                        }
                        if (hasActiveEq) {
                            for (b in coeffs.indices) {
                                val c = coeffs[b]
                                if (!c.isUnity) {
                                    eqL = leftFilters[b].process(eqL, c)
                                    eqR = rightFilters[b].process(eqR, c)
                                }
                            }
                        }
                        sampleL = eqL.toFloat()
                        sampleR = eqR.toFloat()
                    }
                    val baseL: Float
                    val baseR: Float
                    if (isMono) {
                        val summed = (sampleL + sampleR) * 0.5f
                        baseL = summed
                        baseR = summed
                    } else if (applyWidth) {
                        val mid = (sampleL + sampleR) * 0.5f
                        val side = (sampleL - sampleR) * halfWidth
                        baseL = mid + side
                        baseR = mid - side
                    } else {
                        baseL = sampleL
                        baseR = sampleR
                    }
                    val procL = softLimit(baseL * preampLinear * leftGain)
                    val procR = softLimit(baseR * preampLinear * rightGain)
                    outBuffer.putFloat(procL)
                    outBuffer.putFloat(procR)

                    if (recordInlineMeters) {
                        sumLeftSq += procL * procL
                        sumRightSq += procR * procR
                        val bucket = frameCount and 15
                        scratchBandAccum[bucket] += (abs(procL) + abs(procR)) * 0.5f
                        scratchBandCounts[bucket]++
                    }
                    frameCount++
                }
            } else {
                while (inputBuffer.remaining() >= 4) {
                    val raw = inputBuffer.float
                    var rawM = if (raw.isFinite()) raw else 0f
                    if (hasActiveEq || hasActiveParametric) {
                        var eqM = rawM.toDouble()
                        if (hasActiveParametric) {
                            for (p in paraCoeffs.indices) {
                                val c = paraCoeffs[p]
                                if (!c.isUnity) {
                                    eqM = leftParametricFilters[p].process(eqM, c)
                                }
                            }
                        }
                        if (hasActiveEq) {
                            for (b in coeffs.indices) {
                                val c = coeffs[b]
                                if (!c.isUnity) {
                                    eqM = leftFilters[b].process(eqM, c)
                                }
                            }
                        }
                        rawM = eqM.toFloat()
                    }
                    val proc = softLimit(rawM * preampLinear)
                    outBuffer.putFloat(proc)
                    if (recordInlineMeters) {
                        sumLeftSq += proc * proc
                        sumRightSq += proc * proc
                        val bucket = frameCount and 15
                        scratchBandAccum[bucket] += abs(proc)
                        scratchBandCounts[bucket]++
                    }
                    frameCount++
                }
            }
            while (inputBuffer.hasRemaining()) {
                outBuffer.put(inputBuffer.get())
            }
        } else {
            outBuffer.put(inputBuffer)
        }

        outBuffer.flip()

        if (recordInlineMeters && frameCount > 0) {
            publishPrimitiveMeters(sumLeftSq, sumRightSq, frameCount)
        }
    }

    private fun publishPrimitiveMeters(sumLeftSq: Double, sumRightSq: Double, frameCount: Int) {
        val rawRmsL = sqrt(sumLeftSq / frameCount).toFloat()
        val rawRmsR = sqrt(sumRightSq / frameCount).toFloat()
        val rmsL = if (rawRmsL.isFinite()) rawRmsL.coerceIn(0f, 1f) else 0f
        val rmsR = if (rawRmsR.isFinite()) rawRmsR.coerceIn(0f, 1f) else 0f
        val prevL = meterSlot.leftLevel.let { if (it.isFinite()) it else 0f }
        val prevR = meterSlot.rightLevel.let { if (it.isFinite()) it else 0f }
        meterSlot.leftLevel = (prevL * 0.45f + (rmsL * 1.85f).coerceIn(0f, 1f) * 0.55f).coerceIn(0f, 1f)
        meterSlot.rightLevel = (prevR * 0.45f + (rmsR * 1.85f).coerceIn(0f, 1f) * 0.55f).coerceIn(0f, 1f)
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
        const val MAX_PARAMETRIC_FILTERS = 24
        val UNITY_COEFFS = BiquadCoefficients(1.0, 0.0, 0.0, 0.0, 0.0)

        internal fun buildCoefficientsArray(
            sampleRateHz: Int,
            levelsMb: IntArray
        ): Array<BiquadCoefficients> {
            val safeRate = sampleRateHz.coerceAtLeast(8000)
            return Array(STUDIO_10_BAND_FREQS_HZ.size) { idx ->
                val gainDb = levelsMb.getOrElse(idx) { 0 } / 100f
                computeBiquadCoefficients(
                    sampleRateHz = safeRate,
                    freqHz = STUDIO_10_BAND_FREQS_HZ[idx],
                    gainDb = gainDb
                )
            }
        }

        internal fun buildParametricCoefficientsArray(
            sampleRateHz: Int,
            filters: List<AutoEqFilterSpec>
        ): Array<BiquadCoefficients> {
            if (filters.isEmpty()) return emptyArray()
            val safeRate = sampleRateHz.coerceAtLeast(8000)
            return Array(filters.size.coerceAtMost(MAX_PARAMETRIC_FILTERS)) { idx ->
                computeParametricBiquadCoefficients(safeRate, filters[idx])
            }
        }

        private fun hasNonUnityCoeff(coeffs: Array<BiquadCoefficients>): Boolean {
            for (i in coeffs.indices) {
                if (!coeffs[i].isUnity) return true
            }
            return false
        }

        fun computeParametricBiquadCoefficients(
            sampleRateHz: Int,
            filter: AutoEqFilterSpec
        ): BiquadCoefficients {
            if (!filter.enabled) return UNITY_COEFFS
            val clampedGainDb = filter.gainDb.takeIf { it.isFinite() }?.coerceIn(-24.0f, 24.0f) ?: 0.0f
            if (abs(clampedGainDb) < 0.01f) return UNITY_COEFFS
            val safeRate = sampleRateHz.coerceAtLeast(8000).toDouble()
            val safeFreq = filter.freqHz.takeIf { it.isFinite() }?.toDouble() ?: return UNITY_COEFFS
            if (safeFreq <= 10.0 || safeFreq >= safeRate * 0.48) return UNITY_COEFFS

            val a = 10.0.pow(clampedGainDb / 40.0)
            val w0 = 2.0 * PI * safeFreq / safeRate
            val cosW0 = cos(w0)
            val safeQ = filter.q.takeIf { it.isFinite() }?.toDouble()?.coerceIn(0.1, 20.0) ?: 1.41
            val alpha = sin(w0) / (2.0 * safeQ)

            val b0: Double
            val b1: Double
            val b2: Double
            val a0: Double
            val a1: Double
            val a2: Double
            when (filter.type) {
                AutoEqFilterType.PEAKING -> {
                    b0 = 1.0 + alpha * a
                    b1 = -2.0 * cosW0
                    b2 = 1.0 - alpha * a
                    a0 = 1.0 + alpha / a
                    a1 = -2.0 * cosW0
                    a2 = 1.0 - alpha / a
                }
                AutoEqFilterType.LOW_SHELF -> {
                    val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                    b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
                    b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
                    b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
                    a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
                    a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
                    a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
                }
                AutoEqFilterType.HIGH_SHELF -> {
                    val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                    b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
                    b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
                    b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
                    a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
                    a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
                    a2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
                }
            }

            if (!a0.isFinite() || abs(a0) < 1e-9) return UNITY_COEFFS
            return BiquadCoefficients(
                b0 = b0 / a0,
                b1 = b1 / a0,
                b2 = b2 / a0,
                a1 = a1 / a0,
                a2 = a2 / a0
            )
        }

        fun computeBiquadCoefficients(
            sampleRateHz: Int,
            freqHz: Int,
            gainDb: Float,
            q: Double = 1.41
        ): BiquadCoefficients {
            val clampedGainDb = gainDb.takeIf { it.isFinite() }?.coerceIn(-15.0f, 15.0f) ?: 0.0f
            if (abs(clampedGainDb) < 0.05f) return UNITY_COEFFS
            val safeRate = sampleRateHz.coerceAtLeast(8000).toDouble()
            val safeFreq = freqHz.toDouble()
            if (safeFreq <= 0.0 || safeFreq >= safeRate * 0.48) return UNITY_COEFFS

            val a = 10.0.pow(clampedGainDb / 40.0)
            val w0 = 2.0 * PI * safeFreq / safeRate
            val cosW0 = cos(w0)
            val safeQ = q.takeIf { it.isFinite() }?.coerceAtLeast(0.25) ?: 1.41
            val alpha = sin(w0) / (2.0 * safeQ)

            val b0 = 1.0 + alpha * a
            val b1 = -2.0 * cosW0
            val b2 = 1.0 - alpha * a
            val a0 = 1.0 + alpha / a
            if (!a0.isFinite() || abs(a0) < 1e-9) return UNITY_COEFFS
            val a1 = -2.0 * cosW0
            val a2 = 1.0 - alpha / a

            return BiquadCoefficients(
                b0 = b0 / a0,
                b1 = b1 / a0,
                b2 = b2 / a0,
                a1 = a1 / a0,
                a2 = a2 / a0
            )
        }

        fun applyStereoWidth(left: Float, right: Float, width: Float): Pair<Float, Float> {
            val safeL = left.takeIf { it.isFinite() } ?: 0f
            val safeR = right.takeIf { it.isFinite() } ?: 0f
            val w = width.takeIf { it.isFinite() }?.coerceIn(0.0f, 2.0f) ?: 1.0f
            if (abs(w - 1.0f) < 0.001f) return safeL to safeR
            val mid = (safeL + safeR) * 0.5f
            val side = (safeL - safeR) * 0.5f * w
            return (mid + side) to (mid - side)
        }

        fun computeChannelGains(balance: Float): Pair<Float, Float> {
            val clamped = balance.takeIf { it.isFinite() }?.coerceIn(-1.0f, 1.0f) ?: 0.0f
            val leftGain = if (clamped > 0f) (1.0f - clamped).coerceIn(0f, 1f) else 1.0f
            val rightGain = if (clamped < 0f) (1.0f + clamped).coerceIn(0f, 1f) else 1.0f
            return leftGain to rightGain
        }

        fun dbToLinear(
            gainDb: Float,
            minDb: Float = -12.0f,
            maxDb: Float = 12.0f
        ): Float {
            val clamped = gainDb.takeIf { it.isFinite() }?.coerceIn(minDb, maxDb) ?: 0.0f
            if (abs(clamped) < 0.01f) return 1.0f
            return 10.0.pow(clamped / 20.0).toFloat()
        }

        fun softLimit(sample: Float): Float {
            if (!sample.isFinite()) return 0f
            return if (abs(sample) <= 0.85f) {
                sample
            } else {
                tanh(sample.toDouble()).toFloat().coerceIn(-1.0f, 1.0f)
            }
        }

        fun processStereoSample(
            rawLeft: Float,
            rawRight: Float,
            monoDownmix: Boolean,
            preampLinear: Float,
            leftGain: Float,
            rightGain: Float,
            stereoWidth: Float = 1.0f
        ): Pair<Float, Float> {
            val baseL: Float
            val baseR: Float
            if (monoDownmix) {
                val summed = (rawLeft + rawRight) * 0.5f
                baseL = summed
                baseR = summed
            } else {
                val (widenedL, widenedR) = applyStereoWidth(rawLeft, rawRight, stereoWidth)
                baseL = widenedL
                baseR = widenedR
            }
            val outL = softLimit(baseL * preampLinear * leftGain)
            val outR = softLimit(baseR * preampLinear * rightGain)
            return outL to outR
        }
    }
}

/**
 * [TeeAudioProcessor.AudioBufferSink] that computes stereo VU RMS levels and a 16-band
 * logarithmic Goertzel frequency spectrum off the DSP audio processor path using strictly
 * preallocated primitive buffers.
 */
@OptIn(UnstableApi::class)
class AudioMeterTapSink(
    private val meterSlot: StereoBalanceAudioProcessor.SharedMeterSlot,
    private val meterSnapshotRef: AtomicReference<AudioMeterSnapshot>,
    private val isPublisherProvider: () -> Boolean
) : TeeAudioProcessor.AudioBufferSink {

    private var sampleRateHz: Int = 44100
    private var channelCount: Int = 2
    private var encoding: Int = C.ENCODING_PCM_16BIT

    private val goertzelCoeffs = DoubleArray(16)
    private val goertzelS1 = DoubleArray(16)
    private val goertzelS2 = DoubleArray(16)
    private val windowSamples = DoubleArray(GOERTZEL_BLOCK_SIZE)
    private var windowPos = 0

    init {
        recomputeGoertzelCoeffs(sampleRateHz)
    }

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        this.sampleRateHz = sampleRateHz.coerceAtLeast(8000)
        this.channelCount = channelCount.coerceIn(1, 2)
        this.encoding = encoding
        windowPos = 0
        recomputeGoertzelCoeffs(this.sampleRateHz)
        for (i in 0 until 16) {
            goertzelS1[i] = 0.0
            goertzelS2[i] = 0.0
        }
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        if (!isPublisherProvider() || !buffer.hasRemaining()) return
        val dup = buffer.slice().order(buffer.order())
        var sumLeftSq = 0.0
        var sumRightSq = 0.0
        var frameCount = 0

        if (encoding == C.ENCODING_PCM_16BIT) {
            if (channelCount == 2) {
                while (dup.remaining() >= 4) {
                    val l = dup.short.toFloat() / 32768f
                    val r = dup.short.toFloat() / 32768f
                    sumLeftSq += l * l
                    sumRightSq += r * r
                    pushMonoAnalysisSample((l + r) * 0.5)
                    frameCount++
                }
            } else {
                while (dup.remaining() >= 2) {
                    val m = dup.short.toFloat() / 32768f
                    sumLeftSq += m * m
                    sumRightSq += m * m
                    pushMonoAnalysisSample(m.toDouble())
                    frameCount++
                }
            }
        } else if (encoding == C.ENCODING_PCM_FLOAT) {
            if (channelCount == 2) {
                while (dup.remaining() >= 8) {
                    val rawL = dup.float
                    val rawR = dup.float
                    val l = if (rawL.isFinite()) rawL else 0f
                    val r = if (rawR.isFinite()) rawR else 0f
                    sumLeftSq += l * l
                    sumRightSq += r * r
                    pushMonoAnalysisSample((l + r) * 0.5)
                    frameCount++
                }
            } else {
                while (dup.remaining() >= 4) {
                    val rawM = dup.float
                    val m = if (rawM.isFinite()) rawM else 0f
                    sumLeftSq += m * m
                    sumRightSq += m * m
                    pushMonoAnalysisSample(m.toDouble())
                    frameCount++
                }
            }
        }

        if (frameCount > 0) {
            val rmsL = sqrt(sumLeftSq / frameCount).toFloat().let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
            val rmsR = sqrt(sumRightSq / frameCount).toFloat().let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
            val prevL = meterSlot.leftLevel.let { if (it.isFinite()) it else 0f }
            val prevR = meterSlot.rightLevel.let { if (it.isFinite()) it else 0f }
            meterSlot.leftLevel = (prevL * 0.45f + (rmsL * 1.85f).coerceIn(0f, 1f) * 0.55f).coerceIn(0f, 1f)
            meterSlot.rightLevel = (prevR * 0.45f + (rmsR * 1.85f).coerceIn(0f, 1f) * 0.55f).coerceIn(0f, 1f)
            meterSlot.version.incrementAndGet()
        }
    }

    private fun pushMonoAnalysisSample(sample: Double) {
        if (windowPos < GOERTZEL_BLOCK_SIZE) {
            windowSamples[windowPos++] = sample
        }
        if (windowPos >= GOERTZEL_BLOCK_SIZE) {
            evaluateGoertzelBlock()
            windowPos = 0
        }
    }

    private fun evaluateGoertzelBlock() {
        val invN = 2.0 / GOERTZEL_BLOCK_SIZE
        for (band in 0 until 16) {
            val coeff = goertzelCoeffs[band]
            var s1 = 0.0
            var s2 = 0.0
            for (n in 0 until GOERTZEL_BLOCK_SIZE) {
                val s0 = windowSamples[n] * HANN_WINDOW[n] + coeff * s1 - s2
                s2 = s1
                s1 = s0
            }
            val power = s1 * s1 + s2 * s2 - coeff * s1 * s2
            val magnitude = if (power > 0.0 && power.isFinite()) sqrt(power) * invN else 0.0
            val scaled = (magnitude * 2.8).toFloat().coerceIn(0f, 1f)
            val prev = meterSlot.spectrumBands[band].let { if (it.isFinite()) it else 0f }
            meterSlot.spectrumBands[band] = (prev * 0.4f + scaled * 0.6f).coerceIn(0.05f, 1f)
        }
        meterSlot.version.incrementAndGet()
    }

    private fun recomputeGoertzelCoeffs(rate: Int) {
        val safeRate = rate.coerceAtLeast(8000).toDouble()
        for (i in 0 until 16) {
            val freq = BAND_FREQS_HZ[i].coerceAtMost(safeRate * 0.45)
            val k = (GOERTZEL_BLOCK_SIZE * freq / safeRate)
            val omega = (2.0 * PI * k) / GOERTZEL_BLOCK_SIZE
            goertzelCoeffs[i] = 2.0 * cos(omega)
        }
    }

    companion object {
        private const val GOERTZEL_BLOCK_SIZE = 256
        private val BAND_FREQS_HZ = doubleArrayOf(
            32.0, 48.0, 70.0, 105.0,
            160.0, 240.0, 360.0, 540.0,
            810.0, 1200.0, 1800.0, 2700.0,
            4000.0, 6000.0, 9000.0, 14000.0
        )
        private val HANN_WINDOW = DoubleArray(GOERTZEL_BLOCK_SIZE) { n ->
            0.5 * (1.0 - cos(2.0 * PI * n / (GOERTZEL_BLOCK_SIZE - 1)))
        }
    }
}
