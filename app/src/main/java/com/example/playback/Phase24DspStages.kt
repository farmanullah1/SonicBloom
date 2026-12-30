package com.example.playback

import com.example.data.model.sanitizeTiltEqDb
import com.example.data.model.sanitizeVolumeCapDb
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Dual complementary 2nd-order RBJ shelf EQ pivoting around 1 kHz.
 * Negative tilt boosts lows / cuts highs (warmer); positive tilt cuts lows / boosts highs (brighter).
 * Zero allocations in the real-time audio path.
 */
internal class TiltEqStage {
    private var sampleRateHz: Int = 44100
    private var tiltDb: Float = 0f
    private var lowShelf = StereoBalanceAudioProcessor.BiquadCoefficients(1.0, 0.0, 0.0, 0.0, 0.0)
    private var highShelf = StereoBalanceAudioProcessor.BiquadCoefficients(1.0, 0.0, 0.0, 0.0, 0.0)

    private val lowStateL = BiquadState()
    private val lowStateR = BiquadState()
    private val highStateL = BiquadState()
    private val highStateR = BiquadState()

    var outLeft: Float = 0f
        private set
    var outRight: Float = 0f
        private set

    fun configure(sampleRateHz: Int, tiltDb: Float) {
        val safeRate = sampleRateHz.coerceIn(8000, 384000)
        val safeTilt = sanitizeTiltEqDb(tiltDb)
        if (safeRate == this.sampleRateHz && abs(safeTilt - this.tiltDb) < 0.01f) return
        this.sampleRateHz = safeRate
        this.tiltDb = safeTilt
        if (abs(safeTilt) < 0.05f) {
            lowShelf = BiquadDspMath.UNITY_COEFFS
            highShelf = BiquadDspMath.UNITY_COEFFS
            return
        }
        val halfGain = safeTilt * 0.5
        lowShelf = computeShelfCoefficients(safeRate, PIVOT_FREQ_HZ, -halfGain, isHighShelf = false)
        highShelf = computeShelfCoefficients(safeRate, PIVOT_FREQ_HZ, halfGain, isHighShelf = true)
    }

    fun reset() {
        lowStateL.reset()
        lowStateR.reset()
        highStateL.reset()
        highStateR.reset()
        outLeft = 0f
        outRight = 0f
    }

    fun process(left: Float, right: Float) {
        if (lowShelf.isUnity && highShelf.isUnity) {
            outLeft = left
            outRight = right
            return
        }
        var l = lowStateL.process(left.toDouble(), lowShelf)
        l = highStateL.process(l, highShelf)
        var r = lowStateR.process(right.toDouble(), lowShelf)
        r = highStateR.process(r, highShelf)
        outLeft = l.toFloat()
        outRight = r.toFloat()
    }

    companion object {
        private const val PIVOT_FREQ_HZ = 1000.0
        private const val SHELF_SLOPE = 0.65

        internal fun computeShelfCoefficients(
            sampleRateHz: Int,
            freqHz: Double,
            gainDb: Double,
            isHighShelf: Boolean
        ): StereoBalanceAudioProcessor.BiquadCoefficients {
            if (!gainDb.isFinite() || abs(gainDb) < 0.02) return BiquadDspMath.UNITY_COEFFS
            val nyquist = sampleRateHz * 0.45
            val f0 = freqHz.coerceIn(40.0, nyquist)
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * Math.PI * f0 / sampleRateHz.toDouble()
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = (sinW0 / 2.0) * sqrt((a + 1.0 / a) * (1.0 / SHELF_SLOPE - 1.0) + 2.0)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

            val b0: Double
            val b1: Double
            val b2: Double
            val a0: Double
            val a1: Double
            val a2: Double
            if (isHighShelf) {
                b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
                b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
                b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
                a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
                a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
                a2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
            } else {
                b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
                b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
                b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
                a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
                a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
                a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
            }
            if (!a0.isFinite() || abs(a0) < 1e-9) return BiquadDspMath.UNITY_COEFFS
            return StereoBalanceAudioProcessor.BiquadCoefficients(
                b0 = b0 / a0,
                b1 = b1 / a0,
                b2 = b2 / a0,
                a1 = a1 / a0,
                a2 = a2 / a0
            )
        }
    }
}

/**
 * Hearing-safe volume ceiling limiter enforcing a smooth peak ceiling in dBFS.
 * Reports [isGuardActive] with a short hold window so the UI can display an amber indicator.
 */
internal class HearingSafeCapStage {
    private var capDb: Float = 0f
    private var ceilingLinear: Float = 1.0f
    private var envelopeGain: Float = 1.0f
    private var guardHoldSamples: Int = 0
    private var sampleRateHz: Int = 44100

    val isGuardActive: Boolean
        get() = capDb < -0.5f && guardHoldSamples > 0

    fun configure(sampleRateHz: Int, volumeCapDb: Float) {
        this.sampleRateHz = sampleRateHz.coerceIn(8000, 384000)
        val safeCap = sanitizeVolumeCapDb(volumeCapDb)
        capDb = safeCap
        ceilingLinear = if (safeCap < -0.5f) {
            10.0.pow(safeCap / 20.0).toFloat().coerceIn(0.1f, 1.0f)
        } else {
            1.0f
        }
        if (safeCap >= -0.5f) {
            envelopeGain = 1.0f
            guardHoldSamples = 0
        }
    }

    fun reset() {
        envelopeGain = 1.0f
        guardHoldSamples = 0
    }

    fun computeGain(left: Float, right: Float): Float {
        if (capDb >= -0.5f) return 1.0f
        val peak = max(abs(left), abs(right))
        val targetGain = if (peak > ceilingLinear && peak > 1e-6f) {
            guardHoldSamples = (sampleRateHz * 0.45f).toInt().coerceAtLeast(1024)
            (ceilingLinear / peak).coerceIn(0.05f, 1.0f)
        } else {
            if (guardHoldSamples > 0) guardHoldSamples--
            1.0f
        }
        val coeff = if (targetGain < envelopeGain) 0.45f else 0.008f
        envelopeGain += (targetGain - envelopeGain) * coeff
        return envelopeGain
    }
}
