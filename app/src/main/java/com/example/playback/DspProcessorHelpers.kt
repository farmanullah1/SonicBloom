package com.example.playback

import com.example.data.model.AutoEqFilterSpec
import com.example.data.model.STUDIO_10_BAND_FREQS_HZ
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Shared immutable DSP snapshot and lock-free meter slot primitives used by
 * [StereoBalanceAudioProcessor]. Extracted to keep the real-time audio processor concise.
 */
internal class BiquadState {
    var x1 = 0.0
    var x2 = 0.0
    var y1 = 0.0
    var y2 = 0.0

    fun reset() {
        x1 = 0.0; x2 = 0.0; y1 = 0.0; y2 = 0.0
    }

    fun process(input: Double, c: StereoBalanceAudioProcessor.BiquadCoefficients): Double {
        if (!input.isFinite()) { reset(); return 0.0 }
        if (c.isUnity) return input
        val y = c.b0 * input + c.b1 * x1 + c.b2 * x2 - c.a1 * y1 - c.a2 * y2
        if (!y.isFinite()) { reset(); return input.coerceIn(-1.5, 1.5) }
        x2 = x1; x1 = input; y2 = y1; y1 = y
        return y
    }
}

internal object MeterSlotPublisher {
    fun publishPrimitiveMeters(
        meterSlot: StereoBalanceAudioProcessor.SharedMeterSlot,
        scratchBandAccum: FloatArray,
        scratchBandCounts: IntArray,
        sumLeftSq: Double,
        sumRightSq: Double,
        blockPeak: Float,
        frameCount: Int
    ) {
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
}

internal fun dSnapshotEquals(
    a: StereoBalanceAudioProcessor.DspConfigSnapshot,
    other: Any?
): Boolean {
    if (a === other) return true
    if (other !is StereoBalanceAudioProcessor.DspConfigSnapshot) return false
    return a.balance == other.balance &&
        a.leftGain == other.leftGain &&
        a.rightGain == other.rightGain &&
        a.preampDb == other.preampDb &&
        a.preampLinear == other.preampLinear &&
        a.monoDownmix == other.monoDownmix &&
        a.stereoWidth == other.stereoWidth &&
        a.spatialWidenerStrength == other.spatialWidenerStrength &&
        a.dspEqEnabled == other.dspEqEnabled &&
        a.compareBypassActive == other.compareBypassActive &&
        a.configuredSampleRateHz == other.configuredSampleRateHz &&
        a.hasActiveEq == other.hasActiveEq &&
        a.dspBandLevelsMb.contentEquals(other.dspBandLevelsMb) &&
        a.bandCoefficients.contentEquals(other.bandCoefficients) &&
        a.parametricFilters == other.parametricFilters &&
        a.parametricCoefficients.contentEquals(other.parametricCoefficients) &&
        a.parametricPreampDb == other.parametricPreampDb &&
        a.hasActiveParametric == other.hasActiveParametric &&
        a.effectivePreampLinear == other.effectivePreampLinear &&
        a.crossfeedEnabled == other.crossfeedEnabled &&
        a.crossfeedStrength == other.crossfeedStrength &&
        a.nightCompressorEnabled == other.nightCompressorEnabled &&
        a.tubeWarmthStrength == other.tubeWarmthStrength &&
        a.roomAmbienceStrength == other.roomAmbienceStrength &&
        a.loudnessMatchedEqAb == other.loudnessMatchedEqAb &&
        a.subBassMonoCutoffHz == other.subBassMonoCutoffHz &&
        a.tiltEqDb == other.tiltEqDb &&
        a.volumeCapDb == other.volumeCapDb &&
        a.stereoSwapChannels == other.stereoSwapChannels &&
        a.phaseInvertEnabled == other.phaseInvertEnabled
}

internal fun dSnapshotHashCode(a: StereoBalanceAudioProcessor.DspConfigSnapshot): Int {
    var result = a.balance.hashCode()
    result = 31 * result + a.preampDb.hashCode()
    result = 31 * result + a.parametricPreampDb.hashCode()
    result = 31 * result + a.monoDownmix.hashCode()
    result = 31 * result + a.stereoWidth.hashCode()
    result = 31 * result + a.spatialWidenerStrength
    result = 31 * result + a.dspEqEnabled.hashCode()
    result = 31 * result + a.compareBypassActive.hashCode()
    result = 31 * result + a.configuredSampleRateHz
    result = 31 * result + a.dspBandLevelsMb.contentHashCode()
    result = 31 * result + a.parametricFilters.hashCode()
    result = 31 * result + a.crossfeedEnabled.hashCode()
    result = 31 * result + a.crossfeedStrength.hashCode()
    result = 31 * result + a.nightCompressorEnabled.hashCode()
    result = 31 * result + a.tubeWarmthStrength.hashCode()
    result = 31 * result + a.roomAmbienceStrength.hashCode()
    result = 31 * result + a.loudnessMatchedEqAb.hashCode()
    result = 31 * result + a.subBassMonoCutoffHz
    result = 31 * result + a.tiltEqDb.hashCode()
    result = 31 * result + a.volumeCapDb.hashCode()
    result = 31 * result + a.stereoSwapChannels.hashCode()
    result = 31 * result + a.phaseInvertEnabled.hashCode()
    return result
}
