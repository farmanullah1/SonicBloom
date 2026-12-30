package com.example.playback

import androidx.media3.common.C
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.max

/**
 * Real-time zero-allocation PCM frame processing loop extracted from
 * [StereoBalanceAudioProcessor] to keep both files well under 450 lines.
 */
internal class StereoProcessorSampleLoop(
    private val leftFilters: Array<BiquadState>,
    private val rightFilters: Array<BiquadState>,
    private val leftParametricFilters: Array<BiquadState>,
    private val rightParametricFilters: Array<BiquadState>,
    private val tiltEqStage: TiltEqStage,
    private val crossfeedStage: HeadphoneCrossfeedStage,
    private val nightCompressor: NightCompressorStage,
    private val tubeWarmthStage: TubeWarmthStage,
    private val roomAmbienceStage: RoomAmbienceStage,
    private val subBassMonoStage: SubBassMonoStage,
    private val loudnessMatchTracker: LoudnessMatchTracker,
    private val hearingSafeCapStage: HearingSafeCapStage,
    private val scratchBandAccum: FloatArray,
    private val scratchBandCounts: IntArray
) {
    fun resetAll(meterSlot: StereoBalanceAudioProcessor.SharedMeterSlot) {
        for (i in leftFilters.indices) {
            leftFilters[i].reset(); rightFilters[i].reset()
        }
        for (i in leftParametricFilters.indices) {
            leftParametricFilters[i].reset(); rightParametricFilters[i].reset()
        }
        tiltEqStage.reset()
        crossfeedStage.reset()
        nightCompressor.reset()
        tubeWarmthStage.reset()
        roomAmbienceStage.reset()
        subBassMonoStage.reset()
        loudnessMatchTracker.reset()
        hearingSafeCapStage.reset()
        meterSlot.abLoudnessMatchDb = 0f
        meterSlot.volumeGuardActive = false
    }

    fun configureSampleRate(targetRate: Int, config: StereoBalanceAudioProcessor.DspConfigSnapshot) {
        tiltEqStage.configure(targetRate, config.tiltEqDb)
        crossfeedStage.configureSampleRate(targetRate)
        nightCompressor.configureSampleRate(targetRate)
        roomAmbienceStage.configureSampleRate(targetRate)
        subBassMonoStage.configure(targetRate, config.subBassMonoCutoffHz)
        loudnessMatchTracker.configureSampleRate(targetRate)
        hearingSafeCapStage.configure(targetRate, config.volumeCapDb)
    }

    private fun applyEqStereo(
        inL: Float,
        inR: Float,
        config: StereoBalanceAudioProcessor.DspConfigSnapshot
    ): Pair<Double, Double> {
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

    fun processBuffer(
        inputBuffer: ByteBuffer,
        outBuffer: ByteBuffer,
        config: StereoBalanceAudioProcessor.DspConfigSnapshot,
        channels: Int,
        encoding: Int,
        recordInlineMeters: Boolean,
        meterSlot: StereoBalanceAudioProcessor.SharedMeterSlot
    ) {
        val bypass = config.compareBypassActive
        val width = config.effectiveStereoWidth
        val applyWidth = !bypass && !config.monoDownmix && abs(width - 1.0f) >= 0.001f
        val halfWidth = 0.5f * width
        val useTilt = !bypass && abs(config.tiltEqDb) >= 0.05f
        val useCrossfeed = !bypass && !config.monoDownmix && config.crossfeedEnabled && config.crossfeedStrength > 0.005f
        val useTubeWarmth = !bypass && config.tubeWarmthStrength > 0.005f
        val useRoomAmbience = !bypass && !config.monoDownmix && config.roomAmbienceStrength > 0.005f
        val useSubBassMono = !bypass && !config.monoDownmix && config.subBassMonoCutoffHz > 0
        if (useTilt) tiltEqStage.configure(config.configuredSampleRateHz, config.tiltEqDb)
        if (useSubBassMono) subBassMonoStage.configure(config.configuredSampleRateHz, config.subBassMonoCutoffHz)
        hearingSafeCapStage.configure(config.configuredSampleRateHz, config.volumeCapDb)
        val useNightComp = !bypass && config.nightCompressorEnabled
        val matchLoudness = config.loudnessMatchedEqAb
        val swapChannels = config.stereoSwapChannels && channels == 2
        val polarity = if (config.phaseInvertEnabled) -1.0f else 1.0f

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
            val rawSampleL = if (isPcm16) inputBuffer.short.toFloat() / 32768f else inputBuffer.float.let { if (it.isFinite()) it else 0f }
            val rawSampleR = if (channels == 2) {
                if (isPcm16) inputBuffer.short.toFloat() / 32768f else inputBuffer.float.let { if (it.isFinite()) it else 0f }
            } else rawSampleL

            var sampleL = if (swapChannels) rawSampleR else rawSampleL
            var sampleR = if (swapChannels) rawSampleL else rawSampleR

            if (!bypass && (config.hasActiveEq || config.hasActiveParametric)) {
                val (eqL, eqR) = applyEqStereo(sampleL, sampleR, config)
                sampleL = eqL.toFloat()
                sampleR = if (channels == 2) eqR.toFloat() else eqL.toFloat()
            }

            if (useTilt) {
                tiltEqStage.process(sampleL, sampleR)
                sampleL = tiltEqStage.outLeft
                sampleR = if (channels == 2) tiltEqStage.outRight else tiltEqStage.outLeft
            }

            var baseL: Float
            var baseR: Float
            if (channels == 1) {
                baseL = sampleL; baseR = sampleL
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

            if (useSubBassMono && channels == 2) {
                subBassMonoStage.process(baseL, baseR)
                baseL = subBassMonoStage.outLeft; baseR = subBassMonoStage.outRight
            }
            if (useCrossfeed && channels == 2) {
                crossfeedStage.process(baseL, baseR, config.crossfeedStrength)
                baseL = crossfeedStage.outLeft; baseR = crossfeedStage.outRight
            }
            if (useTubeWarmth) {
                tubeWarmthStage.process(baseL, baseR, config.tubeWarmthStrength)
                baseL = tubeWarmthStage.outLeft
                baseR = if (channels == 2) tubeWarmthStage.outRight else tubeWarmthStage.outLeft
            }
            if (useRoomAmbience && channels == 2) {
                roomAmbienceStage.process(baseL, baseR, config.roomAmbienceStrength)
                baseL = roomAmbienceStage.outLeft; baseR = roomAmbienceStage.outRight
            }

            val compGain = if (useNightComp) nightCompressor.computeGain(baseL, baseR) else 1.0f
            val appliedPreamp = if (bypass) 1.0f else config.effectivePreampLinear
            val abMatchGain = loudnessMatchTracker.updateEnergyAndComputeGain(
                dryL = rawSampleL,
                dryR = rawSampleR,
                wetL = baseL * appliedPreamp,
                wetR = baseR * appliedPreamp,
                bypassActive = bypass,
                matchEnabled = matchLoudness
            )
            val preCapGain = appliedPreamp * compGain * abMatchGain
            val preCapL = baseL * preCapGain * config.leftGain
            val preCapR = if (channels == 2) baseR * preCapGain * config.rightGain else preCapL
            val capGain = hearingSafeCapStage.computeGain(preCapL, preCapR)

            val procL = BiquadDspMath.softLimit(preCapL * capGain * polarity)
            val procR = if (channels == 2) BiquadDspMath.softLimit(preCapR * capGain * polarity) else procL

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
        meterSlot.abLoudnessMatchDb = loudnessMatchTracker.currentMatchDb
        meterSlot.volumeGuardActive = hearingSafeCapStage.isGuardActive

        if (recordInlineMeters && frameCount > 0) {
            MeterSlotPublisher.publishPrimitiveMeters(
                meterSlot, scratchBandAccum, scratchBandCounts,
                sumLeftSq, sumRightSq, blockPeak, frameCount
            )
        }
    }
}
