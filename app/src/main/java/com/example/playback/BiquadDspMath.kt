package com.example.playback

import com.example.data.model.AutoEqFilterSpec
import com.example.data.model.AutoEqFilterType
import com.example.data.model.STUDIO_10_BAND_FREQS_HZ
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Pure biquad filter math, RBJ cookbook coefficients, stereo width/balance helpers,
 * and soft-limiting functions extracted from [StereoBalanceAudioProcessor].
 */
object BiquadDspMath {

    const val MAX_PARAMETRIC_FILTERS = 24
    val UNITY_COEFFS = StereoBalanceAudioProcessor.BiquadCoefficients(1.0, 0.0, 0.0, 0.0, 0.0)

    internal fun buildCoefficientsArray(
        sampleRateHz: Int,
        levelsMb: IntArray
    ): Array<StereoBalanceAudioProcessor.BiquadCoefficients> {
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
    ): Array<StereoBalanceAudioProcessor.BiquadCoefficients> {
        if (filters.isEmpty()) return emptyArray()
        val safeRate = sampleRateHz.coerceAtLeast(8000)
        return Array(filters.size.coerceAtMost(MAX_PARAMETRIC_FILTERS)) { idx ->
            computeParametricBiquadCoefficients(safeRate, filters[idx])
        }
    }

    internal fun hasNonUnityCoeff(coeffs: Array<StereoBalanceAudioProcessor.BiquadCoefficients>): Boolean {
        for (i in coeffs.indices) {
            if (!coeffs[i].isUnity) return true
        }
        return false
    }

    fun computeParametricBiquadCoefficients(
        sampleRateHz: Int,
        filter: AutoEqFilterSpec
    ): StereoBalanceAudioProcessor.BiquadCoefficients {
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
        return StereoBalanceAudioProcessor.BiquadCoefficients(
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
    ): StereoBalanceAudioProcessor.BiquadCoefficients {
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

        return StereoBalanceAudioProcessor.BiquadCoefficients(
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

    fun linearPeakToDb(linearPeak: Float): Float {
        val safe = linearPeak.takeIf { it.isFinite() && it > 0.0001f } ?: return -60.0f
        return (20.0 * log10(safe.toDouble())).toFloat().coerceIn(-60.0f, 6.0f)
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
