package com.example.playback

import kotlin.math.PI
import kotlin.math.tanh

/**
 * Zero-allocation analog coloration & acoustic ambience DSP stages:
 * 1. [TubeWarmthStage]: subtle asymmetric triode-inspired harmonic warmth paired with
 *    a first-order DC blocker so low-end headroom stays clean and free of offset drift.
 * 2. [RoomAmbienceStage]: prime-spaced stereo early-reflection diffuser with warm
 *    low-pass damping to give dry headphone/IEM mixes a subtle open-room bloom.
 */
class TubeWarmthStage {
    private var dcPrevInL = 0f
    private var dcPrevOutL = 0f
    private var dcPrevInR = 0f
    private var dcPrevOutR = 0f

    var outLeft: Float = 0f
        private set
    var outRight: Float = 0f
        private set

    fun reset() {
        dcPrevInL = 0f
        dcPrevOutL = 0f
        dcPrevInR = 0f
        dcPrevOutR = 0f
        outLeft = 0f
        outRight = 0f
    }

    fun process(left: Float, right: Float, strength: Float) {
        val safeL = if (left.isFinite()) left else 0f
        val safeR = if (right.isFinite()) right else 0f
        val mix = strength.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        if (mix < 0.005f) {
            outLeft = safeL
            outRight = safeR
            return
        }
        val drive = 1.0 + mix * 1.45
        val bias = 0.06 * mix
        val rawWetL = ((tanh((safeL * drive) + bias) - tanh(bias)) / tanh(drive)).toFloat()
        val rawWetR = ((tanh((safeR * drive) + bias) - tanh(bias)) / tanh(drive)).toFloat()

        // First-order DC blocker (R = 0.995) removes even-harmonic DC bias cleanly
        val cleanL = (rawWetL - dcPrevInL) + DC_BLOCK_R * dcPrevOutL
        dcPrevInL = rawWetL
        dcPrevOutL = cleanL

        val cleanR = (rawWetR - dcPrevInR) + DC_BLOCK_R * dcPrevOutR
        dcPrevInR = rawWetR
        dcPrevOutR = cleanR

        outLeft = safeL * (1f - mix) + cleanL * mix
        outRight = safeR * (1f - mix) + cleanR * mix
    }

    companion object {
        private const val DC_BLOCK_R = 0.995f
    }
}

/**
 * Lightweight stereo early-reflection room ambience diffuser using pre-allocated
 * prime-spaced delay buffers and single-pole high-frequency damping.
 */
class RoomAmbienceStage {
    private var sampleRateHz = 44100
    private var maxDelaySamples = 4096
    private var bufL = FloatArray(maxDelaySamples)
    private var bufR = FloatArray(maxDelaySamples)
    private var writeIdx = 0
    private var tap1 = 485
    private var tap2 = 838
    private var tap3 = 1279
    private var tap4 = 1896
    private var dampL = 0f
    private var dampR = 0f
    private var dampAlpha = computeDampAlpha(44100)

    var outLeft: Float = 0f
        private set
    var outRight: Float = 0f
        private set

    init {
        configureSampleRate(44100)
    }

    fun configureSampleRate(newRateHz: Int) {
        val safe = newRateHz.coerceIn(8000, 192000)
        if (safe == sampleRateHz && bufL.size >= ((safe * 0.055f).toInt() + 16)) return
        sampleRateHz = safe
        val needed = (safe * 0.055f).toInt() + 16
        if (needed > maxDelaySamples) {
            maxDelaySamples = needed
            bufL = FloatArray(maxDelaySamples)
            bufR = FloatArray(maxDelaySamples)
            writeIdx = 0
        }
        tap1 = ((safe * 0.011f).toInt()).coerceIn(1, maxDelaySamples - 1)
        tap2 = ((safe * 0.019f).toInt()).coerceIn(1, maxDelaySamples - 1)
        tap3 = ((safe * 0.029f).toInt()).coerceIn(1, maxDelaySamples - 1)
        tap4 = ((safe * 0.043f).toInt()).coerceIn(1, maxDelaySamples - 1)
        dampAlpha = computeDampAlpha(safe)
    }

    fun reset() {
        bufL.fill(0f)
        bufR.fill(0f)
        writeIdx = 0
        dampL = 0f
        dampR = 0f
        outLeft = 0f
        outRight = 0f
    }

    fun process(left: Float, right: Float, strength: Float) {
        val safeL = if (left.isFinite()) left else 0f
        val safeR = if (right.isFinite()) right else 0f
        val amt = strength.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        if (amt < 0.005f) {
            outLeft = safeL
            outRight = safeR
            return
        }

        bufL[writeIdx] = safeL
        bufR[writeIdx] = safeR

        // Cross-coupled prime early reflections for gentle stereo width without flutter echo
        val rL1 = readDelay(bufL, tap1)
        val rR2 = readDelay(bufR, tap2)
        val rL3 = readDelay(bufL, tap3)
        val rR4 = readDelay(bufR, tap4)

        val rR1 = readDelay(bufR, tap1)
        val rL2 = readDelay(bufL, tap2)
        val rR3 = readDelay(bufR, tap3)
        val rL4 = readDelay(bufL, tap4)

        val earlyL = rL1 * 0.42f + rR2 * 0.28f + rL3 * 0.18f + rR4 * 0.12f
        val earlyR = rR1 * 0.42f + rL2 * 0.28f + rR3 * 0.18f + rL4 * 0.12f

        dampL += dampAlpha * (earlyL - dampL)
        dampR += dampAlpha * (earlyR - dampR)

        val wetGain = amt * MAX_WET_GAIN
        outLeft = safeL + dampL * wetGain
        outRight = safeR + dampR * wetGain

        writeIdx = (writeIdx + 1) % maxDelaySamples
    }

    private fun readDelay(buffer: FloatArray, delaySamples: Int): Float {
        var idx = writeIdx - delaySamples
        if (idx < 0) idx += maxDelaySamples
        return buffer[idx]
    }

    companion object {
        private const val DAMP_CUTOFF_HZ = 3600.0
        private const val MAX_WET_GAIN = 0.26f

        private fun computeDampAlpha(sampleRateHz: Int): Float {
            val dt = 1.0 / sampleRateHz.coerceAtLeast(8000)
            val rc = 1.0 / (2.0 * PI * DAMP_CUTOFF_HZ)
            return (dt / (rc + dt)).toFloat().coerceIn(0.05f, 0.95f)
        }
    }
}
