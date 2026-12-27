package com.example.playback

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max

/**
 * Zero-allocation headphone ergonomics DSP stages:
 * 1. Bauer-style low-pass crossfeed blending opposite channels below ~700 Hz so hard-panned
 *    stereo mixes sound more natural on IEMs and headphones without muddying treble detail.
 * 2. Late-night dynamic range leveling compressor that gently tames loud peaks and lifts quiet
 *    passages with smooth attack/release envelopes.
 */
class HeadphoneCrossfeedStage {
    private var lpLeft = 0f
    private var lpRight = 0f
    private var lastSampleRateHz = 44100
    private var lpAlpha = computeAlpha(44100)

    var outLeft: Float = 0f
        private set
    var outRight: Float = 0f
        private set

    fun configureSampleRate(sampleRateHz: Int) {
        val safe = sampleRateHz.coerceAtLeast(8000)
        if (safe != lastSampleRateHz) {
            lastSampleRateHz = safe
            lpAlpha = computeAlpha(safe)
        }
    }

    fun reset() {
        lpLeft = 0f
        lpRight = 0f
        outLeft = 0f
        outRight = 0f
    }

    fun process(left: Float, right: Float, strength: Float) {
        val safeL = if (left.isFinite()) left else 0f
        val safeR = if (right.isFinite()) right else 0f
        val clamped = strength.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        if (clamped < 0.005f) {
            outLeft = safeL
            outRight = safeR
            return
        }
        // Single-pole low-pass at ~700 Hz isolates directional warmth for opposite-ear feed
        lpLeft += lpAlpha * (safeL - lpLeft)
        lpRight += lpAlpha * (safeR - lpRight)
        val crossGain = clamped * MAX_CROSSFEED_GAIN
        val directGain = 1.0f - (crossGain * 0.45f)
        outLeft = safeL * directGain + lpRight * crossGain
        outRight = safeR * directGain + lpLeft * crossGain
    }

    companion object {
        private const val CUTOFF_HZ = 700.0
        private const val MAX_CROSSFEED_GAIN = 0.34f

        private fun computeAlpha(sampleRateHz: Int): Float {
            val dt = 1.0 / sampleRateHz.coerceAtLeast(8000)
            val rc = 1.0 / (2.0 * PI * CUTOFF_HZ)
            return (dt / (rc + dt)).toFloat().coerceIn(0.01f, 0.99f)
        }
    }
}

/**
 * Smooth late-night dynamic range leveling compressor (zero-allocation per sample).
 * Uses a fast attack / slow release peak envelope follower and gentle makeup gain.
 */
class NightCompressorStage {
    private var envelope = 0f
    private var lastSampleRateHz = 44100
    private var attackCoeff = computeCoeff(44100, ATTACK_MS)
    private var releaseCoeff = computeCoeff(44100, RELEASE_MS)

    var currentGainMultiplier: Float = 1.0f
        private set

    fun configureSampleRate(sampleRateHz: Int) {
        val safe = sampleRateHz.coerceAtLeast(8000)
        if (safe != lastSampleRateHz) {
            lastSampleRateHz = safe
            attackCoeff = computeCoeff(safe, ATTACK_MS)
            releaseCoeff = computeCoeff(safe, RELEASE_MS)
        }
    }

    fun reset() {
        envelope = 0f
        currentGainMultiplier = 1.0f
    }

    fun computeGain(left: Float, right: Float): Float {
        val detector = max(abs(if (left.isFinite()) left else 0f), abs(if (right.isFinite()) right else 0f))
        envelope = if (detector > envelope) {
            attackCoeff * envelope + (1f - attackCoeff) * detector
        } else {
            releaseCoeff * envelope + (1f - releaseCoeff) * detector
        }
        val gain = if (envelope > THRESHOLD_LINEAR) {
            val overshoot = envelope / THRESHOLD_LINEAR
            // 3.5:1 compression ratio approximation in linear domain: (env / thresh)^(1/ratio - 1)
            val reduction = Math.pow(overshoot.toDouble(), -0.71).toFloat()
            (reduction * MAKEUP_GAIN).coerceIn(0.25f, MAKEUP_GAIN)
        } else {
            // Subtle lift for quiet passages without amplifying silence floor
            val liftFactor = (envelope / THRESHOLD_LINEAR).coerceIn(0f, 1f)
            1.0f + (MAKEUP_GAIN - 1.0f) * liftFactor
        }
        currentGainMultiplier = gain
        return gain
    }

    companion object {
        private const val ATTACK_MS = 12.0
        private const val RELEASE_MS = 180.0
        private const val THRESHOLD_LINEAR = 0.28f // ~ -11 dBFS
        private const val MAKEUP_GAIN = 1.38f      // ~ +2.8 dB gentle lift

        private fun computeCoeff(sampleRateHz: Int, timeMs: Double): Float {
            val samples = sampleRateHz.coerceAtLeast(8000) * (timeMs / 1000.0)
            return exp(-1.0 / samples).toFloat().coerceIn(0.0f, 0.9999f)
        }
    }
}
