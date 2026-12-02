package com.example.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.STUDIO_10_BAND_FREQS_HZ
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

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
            if (c.isUnity) return input
            val y = c.b0 * input + c.b1 * x1 + c.b2 * x2 - c.a1 * y1 - c.a2 * y2
            x2 = x1
            x1 = input
            y2 = y1
            y1 = y
            return y
        }
    }

    @Volatile
    private var balance: Float = 0.0f

    @Volatile
    private var preampDb: Float = 0.0f

    @Volatile
    private var monoDownmix: Boolean = false

    @Volatile
    private var stereoWidth: Float = 1.0f

    @Volatile
    private var dspBandLevelsMb: IntArray = IntArray(STUDIO_10_BAND_FREQS_HZ.size)

    @Volatile
    private var configuredSampleRateHz: Int = 44100

    @Volatile
    private var bandCoefficients: Array<BiquadCoefficients> =
        Array(STUDIO_10_BAND_FREQS_HZ.size) { UNITY_COEFFS }

    private val leftFilters = Array(STUDIO_10_BAND_FREQS_HZ.size) { BiquadState() }
    private val rightFilters = Array(STUDIO_10_BAND_FREQS_HZ.size) { BiquadState() }

    @Volatile
    var isMeterPublisher: Boolean = true

    private val meterSnapshotRef = externalMeterRef ?: AtomicReference(AudioMeterSnapshot())

    fun sharedMeterReference(): AtomicReference<AudioMeterSnapshot> = meterSnapshotRef

    fun setBalance(value: Float) {
        balance = value.coerceIn(-1.0f, 1.0f)
    }

    fun getBalance(): Float = balance

    fun setPreampDb(gainDb: Float) {
        preampDb = gainDb.coerceIn(-12.0f, 12.0f)
    }

    fun getPreampDb(): Float = preampDb

    fun setMonoDownmix(enabled: Boolean) {
        monoDownmix = enabled
    }

    fun isMonoDownmix(): Boolean = monoDownmix

    fun setStereoWidth(width: Float) {
        stereoWidth = width.coerceIn(0.0f, 2.0f)
    }

    fun getStereoWidth(): Float = stereoWidth

    fun setDspBandLevelsMb(levelsMb: List<Int>) {
        val normalized = IntArray(STUDIO_10_BAND_FREQS_HZ.size) { idx ->
            levelsMb.getOrElse(idx) { 0 }.coerceIn(-1500, 1500)
        }
        dspBandLevelsMb = normalized
        recomputeAllCoefficients(configuredSampleRateHz, normalized)
    }

    fun getDspBandLevelsMb(): List<Int> = dspBandLevelsMb.toList()

    fun getMeterSnapshot(): AudioMeterSnapshot = meterSnapshotRef.get()

    fun resetMeters() {
        if (isMeterPublisher) {
            meterSnapshotRef.set(AudioMeterSnapshot())
        }
    }

    private fun recomputeAllCoefficients(sampleRateHz: Int, levelsMb: IntArray) {
        val safeRate = sampleRateHz.coerceAtLeast(8000)
        bandCoefficients = Array(STUDIO_10_BAND_FREQS_HZ.size) { idx ->
            val gainDb = levelsMb.getOrElse(idx) { 0 } / 100f
            computeBiquadCoefficients(
                sampleRateHz = safeRate,
                freqHz = STUDIO_10_BAND_FREQS_HZ[idx],
                gainDb = gainDb
            )
        }
    }

    private fun resetFilterStates() {
        leftFilters.forEach { it.reset() }
        rightFilters.forEach { it.reset() }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.channelCount != 2 && inputAudioFormat.channelCount != 1) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        if (inputAudioFormat.sampleRate > 0 && inputAudioFormat.sampleRate != configuredSampleRateHz) {
            configuredSampleRateHz = inputAudioFormat.sampleRate
            recomputeAllCoefficients(configuredSampleRateHz, dspBandLevelsMb)
            resetFilterStates()
        }
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun onFlush() {
        super.onFlush()
        resetFilterStates()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val outBuffer = replaceOutputBuffer(remaining)
        val currentBalance = balance
        val currentPreampDb = preampDb
        val preampLinear = dbToLinear(currentPreampDb)
        val isMono = monoDownmix
        val width = stereoWidth
        val coeffs = bandCoefficients
        val hasActiveEq = coeffs.any { !it.isUnity }
        val (leftGain, rightGain) = computeChannelGains(currentBalance)

        val channels = outputAudioFormat.channelCount
        val isFloat = outputAudioFormat.encoding == C.ENCODING_PCM_FLOAT

        var sumLeftSq = 0.0
        var sumRightSq = 0.0
        var frameCount = 0
        val bandAccum = FloatArray(16)
        val bandCounts = IntArray(16)

        if (!isFloat && outputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            if (channels == 2) {
                while (inputBuffer.remaining() >= 4) {
                    var sampleL = inputBuffer.short.toFloat() / 32768f
                    var sampleR = inputBuffer.short.toFloat() / 32768f
                    if (hasActiveEq) {
                        var eqL = sampleL.toDouble()
                        var eqR = sampleR.toDouble()
                        for (b in coeffs.indices) {
                            val c = coeffs[b]
                            if (!c.isUnity) {
                                eqL = leftFilters[b].process(eqL, c)
                                eqR = rightFilters[b].process(eqR, c)
                            }
                        }
                        sampleL = eqL.toFloat()
                        sampleR = eqR.toFloat()
                    }
                    val (procL, procR) = processStereoSample(
                        rawLeft = sampleL,
                        rawRight = sampleR,
                        monoDownmix = isMono,
                        preampLinear = preampLinear,
                        leftGain = leftGain,
                        rightGain = rightGain,
                        stereoWidth = width
                    )
                    outBuffer.putShort((procL * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                    outBuffer.putShort((procR * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())

                    sumLeftSq += procL * procL
                    sumRightSq += procR * procR
                    val bucket = frameCount and 15
                    bandAccum[bucket] += (abs(procL) + abs(procR)) * 0.5f
                    bandCounts[bucket]++
                    frameCount++
                }
            } else {
                while (inputBuffer.remaining() >= 2) {
                    var rawM = inputBuffer.short.toFloat() / 32768f
                    if (hasActiveEq) {
                        var eqM = rawM.toDouble()
                        for (b in coeffs.indices) {
                            val c = coeffs[b]
                            if (!c.isUnity) {
                                eqM = leftFilters[b].process(eqM, c)
                            }
                        }
                        rawM = eqM.toFloat()
                    }
                    val proc = softLimit(rawM * preampLinear)
                    outBuffer.putShort((proc * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                    sumLeftSq += proc * proc
                    sumRightSq += proc * proc
                    val bucket = frameCount and 15
                    bandAccum[bucket] += abs(proc)
                    bandCounts[bucket]++
                    frameCount++
                }
            }
            while (inputBuffer.hasRemaining()) {
                outBuffer.put(inputBuffer.get())
            }
        } else if (isFloat) {
            if (channels == 2) {
                while (inputBuffer.remaining() >= 8) {
                    var sampleL = inputBuffer.float
                    var sampleR = inputBuffer.float
                    if (hasActiveEq) {
                        var eqL = sampleL.toDouble()
                        var eqR = sampleR.toDouble()
                        for (b in coeffs.indices) {
                            val c = coeffs[b]
                            if (!c.isUnity) {
                                eqL = leftFilters[b].process(eqL, c)
                                eqR = rightFilters[b].process(eqR, c)
                            }
                        }
                        sampleL = eqL.toFloat()
                        sampleR = eqR.toFloat()
                    }
                    val (procL, procR) = processStereoSample(
                        rawLeft = sampleL,
                        rawRight = sampleR,
                        monoDownmix = isMono,
                        preampLinear = preampLinear,
                        leftGain = leftGain,
                        rightGain = rightGain,
                        stereoWidth = width
                    )
                    outBuffer.putFloat(procL)
                    outBuffer.putFloat(procR)

                    sumLeftSq += procL * procL
                    sumRightSq += procR * procR
                    val bucket = frameCount and 15
                    bandAccum[bucket] += (abs(procL) + abs(procR)) * 0.5f
                    bandCounts[bucket]++
                    frameCount++
                }
            } else {
                while (inputBuffer.remaining() >= 4) {
                    var rawM = inputBuffer.float
                    if (hasActiveEq) {
                        var eqM = rawM.toDouble()
                        for (b in coeffs.indices) {
                            val c = coeffs[b]
                            if (!c.isUnity) {
                                eqM = leftFilters[b].process(eqM, c)
                            }
                        }
                        rawM = eqM.toFloat()
                    }
                    val proc = softLimit(rawM * preampLinear)
                    outBuffer.putFloat(proc)
                    sumLeftSq += proc * proc
                    sumRightSq += proc * proc
                    val bucket = frameCount and 15
                    bandAccum[bucket] += abs(proc)
                    bandCounts[bucket]++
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

        if (frameCount > 0 && isMeterPublisher) {
            val rmsL = sqrt(sumLeftSq / frameCount).toFloat().coerceIn(0f, 1f)
            val rmsR = sqrt(sumRightSq / frameCount).toFloat().coerceIn(0f, 1f)
            val prev = meterSnapshotRef.get()
            val smoothL = (prev.leftLevel * 0.45f + (rmsL * 1.85f).coerceIn(0f, 1f) * 0.55f).coerceIn(0f, 1f)
            val smoothR = (prev.rightLevel * 0.45f + (rmsR * 1.85f).coerceIn(0f, 1f) * 0.55f).coerceIn(0f, 1f)
            val bands = List(16) { idx ->
                val rawBand = if (bandCounts[idx] > 0) (bandAccum[idx] / bandCounts[idx]) * 2.2f else 0f
                val prevVal = prev.spectrumBands.getOrElse(idx) { 0f }
                (prevVal * 0.4f + rawBand.coerceIn(0f, 1f) * 0.6f).coerceIn(0.05f, 1f)
            }
            meterSnapshotRef.set(AudioMeterSnapshot(leftLevel = smoothL, rightLevel = smoothR, spectrumBands = bands))
        }
    }

    override fun onReset() {
        super.onReset()
        resetFilterStates()
        resetMeters()
    }

    companion object {
        val UNITY_COEFFS = BiquadCoefficients(1.0, 0.0, 0.0, 0.0, 0.0)

        fun computeBiquadCoefficients(
            sampleRateHz: Int,
            freqHz: Int,
            gainDb: Float,
            q: Double = 1.41
        ): BiquadCoefficients {
            val clampedGainDb = gainDb.coerceIn(-15.0f, 15.0f)
            if (abs(clampedGainDb) < 0.05f) return UNITY_COEFFS
            val safeRate = sampleRateHz.coerceAtLeast(8000).toDouble()
            val safeFreq = freqHz.toDouble()
            if (safeFreq <= 0.0 || safeFreq >= safeRate * 0.48) return UNITY_COEFFS

            val a = 10.0.pow(clampedGainDb / 40.0)
            val w0 = 2.0 * PI * safeFreq / safeRate
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.25))

            val b0 = 1.0 + alpha * a
            val b1 = -2.0 * cosW0
            val b2 = 1.0 - alpha * a
            val a0 = 1.0 + alpha / a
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
            val w = width.coerceIn(0.0f, 2.0f)
            if (abs(w - 1.0f) < 0.001f) return left to right
            val mid = (left + right) * 0.5f
            val side = (left - right) * 0.5f * w
            return (mid + side) to (mid - side)
        }

        fun computeChannelGains(balance: Float): Pair<Float, Float> {
            val clamped = balance.coerceIn(-1.0f, 1.0f)
            val leftGain = if (clamped > 0f) (1.0f - clamped).coerceIn(0f, 1f) else 1.0f
            val rightGain = if (clamped < 0f) (1.0f + clamped).coerceIn(0f, 1f) else 1.0f
            return leftGain to rightGain
        }

        fun dbToLinear(gainDb: Float): Float {
            val clamped = gainDb.coerceIn(-12.0f, 12.0f)
            if (abs(clamped) < 0.01f) return 1.0f
            return 10.0.pow(clamped / 20.0).toFloat()
        }

        fun softLimit(sample: Float): Float {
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
