package com.example.playback

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Zero-allocation Mid/Side sub-bass mono maker.
 * Applies a 2nd-order Butterworth high-pass filter strictly to the Side (L-R) channel so
 * sub-bass energy below [cutoffHz] stays phase-coherent and dead-center without collapsing
 * upper bass, midrange, or stereo treble detail.
 */
class SubBassMonoStage {
    private var sampleRateHz = 44100
    private var activeCutoffHz = 0
    private var sideState = BiquadState()
    private var coeffs = BiquadDspMath.UNITY_COEFFS

    var outLeft: Float = 0f
        private set
    var outRight: Float = 0f
        private set

    fun configure(sampleRateHz: Int, cutoffHz: Int) {
        val safeRate = sampleRateHz.coerceAtLeast(8000)
        val safeCutoff = if (cutoffHz in listOf(60, 90, 120)) cutoffHz else 0
        if (safeRate != this.sampleRateHz || safeCutoff != activeCutoffHz) {
            this.sampleRateHz = safeRate
            activeCutoffHz = safeCutoff
            coeffs = computeSideHighPassCoefficients(safeRate, safeCutoff)
            if (safeCutoff == 0) sideState.reset()
        }
    }

    fun reset() {
        sideState.reset()
        outLeft = 0f
        outRight = 0f
    }

    fun process(left: Float, right: Float) {
        val safeL = if (left.isFinite()) left else 0f
        val safeR = if (right.isFinite()) right else 0f
        if (activeCutoffHz == 0 || coeffs.isUnity) {
            outLeft = safeL
            outRight = safeR
            return
        }
        val mid = (safeL + safeR) * 0.5
        val side = (safeL - safeR) * 0.5
        val hpSide = sideState.process(side, coeffs)
        outLeft = (mid + hpSide).toFloat()
        outRight = (mid - hpSide).toFloat()
    }

    companion object {
        private const val BUTTERWORTH_Q = 0.7071067811865475

        /**
         * RBJ Audio EQ Cookbook 2nd-order Butterworth high-pass coefficients.
         */
        fun computeSideHighPassCoefficients(
            sampleRateHz: Int,
            cutoffHz: Int
        ): StereoBalanceAudioProcessor.BiquadCoefficients {
            if (cutoffHz <= 0) return BiquadDspMath.UNITY_COEFFS
            val safeRate = sampleRateHz.coerceAtLeast(8000).toDouble()
            val safeFc = cutoffHz.toDouble().coerceIn(20.0, safeRate * 0.45)
            val omega = 2.0 * PI * safeFc / safeRate
            val cosW = cos(omega)
            val sinW = sin(omega)
            val alpha = sinW / (2.0 * BUTTERWORTH_Q)
            val a0 = 1.0 + alpha
            val b0 = ((1.0 + cosW) * 0.5) / a0
            val b1 = (-(1.0 + cosW)) / a0
            val b2 = ((1.0 + cosW) * 0.5) / a0
            val a1 = (-2.0 * cosW) / a0
            val a2 = (1.0 - alpha) / a0
            return StereoBalanceAudioProcessor.BiquadCoefficients(b0, b1, b2, a1, a2)
        }
    }
}

/**
 * Parallel dry/wet RMS loudness matcher for fair EQ A/B comparison.
 * Tracks smoothed energy while EQ is active, locks the captured offset during Raw bypass so
 * the dry signal matches the EQ'd loudness, and slews gain smoothly to avoid clicks.
 */
class LoudnessMatchTracker {
    private var dryMeanSq = 0.0
    private var wetMeanSq = 0.0
    private var envCoeff = computeCoeff(44100, ENERGY_TIME_MS)
    private var slewCoeff = computeCoeff(44100, SLEW_TIME_MS)
    private var lastSampleRateHz = 44100

    var currentMatchDb: Float = 0f
        private set
    var currentBypassGain: Float = 1f
        private set

    fun configureSampleRate(sampleRateHz: Int) {
        val safe = sampleRateHz.coerceAtLeast(8000)
        if (safe != lastSampleRateHz) {
            lastSampleRateHz = safe
            envCoeff = computeCoeff(safe, ENERGY_TIME_MS)
            slewCoeff = computeCoeff(safe, SLEW_TIME_MS)
        }
    }

    fun reset() {
        dryMeanSq = 0.0
        wetMeanSq = 0.0
        currentMatchDb = 0f
        currentBypassGain = 1f
    }

    fun updateEnergyAndComputeGain(
        dryL: Float,
        dryR: Float,
        wetL: Float,
        wetR: Float,
        bypassActive: Boolean,
        matchEnabled: Boolean
    ): Float {
        if (!bypassActive) {
            val dL = if (dryL.isFinite()) dryL.toDouble() else 0.0
            val dR = if (dryR.isFinite()) dryR.toDouble() else 0.0
            val wL = if (wetL.isFinite()) wetL.toDouble() else 0.0
            val wR = if (wetR.isFinite()) wetR.toDouble() else 0.0
            val drySq = (dL * dL + dR * dR) * 0.5
            val wetSq = (wL * wL + wR * wR) * 0.5
            dryMeanSq = envCoeff * dryMeanSq + (1.0 - envCoeff) * drySq
            wetMeanSq = envCoeff * wetMeanSq + (1.0 - envCoeff) * wetSq
            currentMatchDb = computeMatchDb(dryMeanSq, wetMeanSq)
        }
        val targetGain = if (bypassActive && matchEnabled) {
            10.0.pow((currentMatchDb / 20.0)).toFloat().coerceIn(MIN_GAIN_LINEAR, MAX_GAIN_LINEAR)
        } else {
            1.0f
        }
        currentBypassGain = slewCoeff * currentBypassGain + (1f - slewCoeff) * targetGain
        return if (bypassActive && matchEnabled) currentBypassGain else 1.0f
    }

    companion object {
        const val MIN_MATCH_DB = -12.0f
        const val MAX_MATCH_DB = 12.0f
        private const val MIN_GAIN_LINEAR = 0.25118864f // -12 dB
        private const val MAX_GAIN_LINEAR = 3.9810717f  // +12 dB
        private const val ENERGY_TIME_MS = 280.0
        private const val SLEW_TIME_MS = 25.0
        private const val SILENCE_FLOOR_SQ = 1e-7

        fun computeMatchDb(dryMeanSq: Double, wetMeanSq: Double): Float {
            if (dryMeanSq < SILENCE_FLOOR_SQ || wetMeanSq < SILENCE_FLOOR_SQ) return 0f
            val ratioDb = 10.0 * log10(wetMeanSq / dryMeanSq)
            return if (ratioDb.isFinite()) ratioDb.toFloat().coerceIn(MIN_MATCH_DB, MAX_MATCH_DB) else 0f
        }

        private fun computeCoeff(sampleRateHz: Int, timeMs: Double): Float {
            val samples = sampleRateHz.coerceAtLeast(8000) * (timeMs / 1000.0)
            return exp(-1.0 / samples).toFloat().coerceIn(0.0f, 0.9999f)
        }
    }
}
