package com.example.ui.util

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class ReplayGainMeasurement(
    val integratedLufs: Float,
    val trackGainDb: Float,
    val peakLinear: Float,
    val suggestedHeadroomGainDb: Float
)

/**
 * Pure-Kotlin ITU-R BS.1770-4 / EBU R128 K-weighted integrated loudness & ReplayGain 2.0
 * (`-18 LUFS` target) scanner. Supports both direct PCM arrays (deterministic tests) and
 * streaming `MediaExtractor`/`MediaCodec` scanning across local audio URIs.
 */
object ReplayGainScanner {

    const val REPLAYGAIN_TARGET_LUFS = -18.0
    private const val ABSOLUTE_GATE_LUFS = -70.0
    private const val RELATIVE_GATE_OFFSET_LU = -10.0

    fun formatGainTag(gainDb: Float): String {
        val safe = gainDb.takeIf { it.isFinite() }?.coerceIn(-24.0f, 24.0f) ?: 0f
        return String.format(Locale.US, "%+.2f dB", safe)
    }

    /** Computes K-weighted biquad filter coefficients (Stage 1 pre-filter + Stage 2 RLB high-pass). */
    internal fun buildKWeightingStages(sampleRateHz: Int): Pair<BiquadFilter, BiquadFilter> {
        val fs = sampleRateHz.coerceAtLeast(8000).toDouble()

        // Stage 1: High-shelf (+4 dB acoustic head model, f0 ≈ 1681.97 Hz, Q ≈ 0.707175)
        val db = 3.999843853973347
        val f0Shelf = 1681.974450955533
        val qShelf = 0.7071752369554196
        val k1 = Math.tan(PI * f0Shelf / fs)
        val vh = 10.0.pow(db / 20.0)
        val vb = vh.pow(0.4996667741545416)
        val a0Shelf = 1.0 + k1 / qShelf + k1 * k1
        val stage1 = BiquadFilter(
            b0 = (vh + vb * k1 / qShelf + k1 * k1) / a0Shelf,
            b1 = 2.0 * (k1 * k1 - vh) / a0Shelf,
            b2 = (vh - vb * k1 / qShelf + k1 * k1) / a0Shelf,
            a1 = 2.0 * (k1 * k1 - 1.0) / a0Shelf,
            a2 = (1.0 - k1 / qShelf + k1 * k1) / a0Shelf
        )

        // Stage 2: High-pass RLB weighting (f0 ≈ 38.135 Hz, Q ≈ 0.500327)
        val f0Hp = 38.13547087602444
        val qHp = 0.5003270373238773
        val k2 = Math.tan(PI * f0Hp / fs)
        val a0Hp = 1.0 + k2 / qHp + k2 * k2
        val stage2 = BiquadFilter(
            b0 = 1.0 / a0Hp,
            b1 = -2.0 / a0Hp,
            b2 = 1.0 / a0Hp,
            a1 = 2.0 * (k2 * k2 - 1.0) / a0Hp,
            a2 = (1.0 - k2 / qHp + k2 * k2) / a0Hp
        )
        return stage1 to stage2
    }

    /**
     * Computes integrated BS.1770 loudness and ReplayGain 2.0 adjustment from interleaved
     * normalized floating-point PCM samples (`-1.0f..+1.0f`).
     */
    fun measureInterleavedPcm(
        samples: FloatArray,
        sampleRateHz: Int,
        channelCount: Int
    ): ReplayGainMeasurement? {
        if (samples.isEmpty() || channelCount <= 0) return null
        val frameCount = samples.size / channelCount
        if (frameCount <= 0) return null

        val collector = LoudnessAccumulator(sampleRateHz, channelCount)
        collector.pushInterleaved(samples, frameCount)
        return collector.finish()
    }

    /**
     * Computes album-level ReplayGain from individual track measurements weighted by energy.
     */
    fun computeAlbumGainDb(trackMeasurements: List<ReplayGainMeasurement>): Float? {
        if (trackMeasurements.isEmpty()) return null
        val valid = trackMeasurements.filter { it.integratedLufs.isFinite() && it.integratedLufs > ABSOLUTE_GATE_LUFS.toFloat() }
        if (valid.isEmpty()) return null
        val avgEnergy = valid.map { 10.0.pow((it.integratedLufs.toDouble() + 0.691) / 10.0) }.average()
        if (!avgEnergy.isFinite() || avgEnergy <= 1e-12) return null
        val albumLufs = (-0.691 + 10.0 * log10(avgEnergy)).toFloat()
        val rawGain = (REPLAYGAIN_TARGET_LUFS - albumLufs).toFloat().coerceIn(-18.0f, 12.0f)
        val maxPeak = valid.maxOfOrNull { it.peakLinear } ?: 0f
        val peakHeadroomMax = if (maxPeak > 0.0005f) (-0.5f - 20f * log10(maxPeak)) else 12.0f
        return rawGain.coerceAtMost(peakHeadroomMax).coerceIn(-18.0f, 12.0f)
    }

    /**
     * Scans a local audio URI via `MediaExtractor` + `MediaCodec` using K-weighted BS.1770 gating.
     */
    suspend fun scanAudioUri(
        context: Context,
        uri: Uri,
        durationMs: Long
    ): ReplayGainMeasurement? = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioIndex = i
                    format = fmt
                    break
                }
            }
            if (audioIndex < 0 || format == null) return@withContext null
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return@withContext null
            val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            } else 44100
            var channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 8)
            } else 2
            var pcmEncoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else AudioFormat.ENCODING_PCM_16BIT

            val formatDurationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION)
            } else durationMs * 1000L

            extractor.selectTrack(audioIndex)
            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(format, null, null, 0)
                start()
            }

            val accumulator = LoudnessAccumulator(sampleRate, channels)
            val bufferInfo = MediaCodec.BufferInfo()
            var eosInput = false
            var eosOutput = false
            var iterations = 0
            // Cap decoding work for very long podcasts/mixes by sampling up to ~90 seconds if > 4 min.
            val maxFramesToProcess = (sampleRate.toLong() * 90L).coerceAtLeast(sampleRate.toLong() * 30L)
            val shouldStrideLongTrack = formatDurationUs > 240_000_000L

            if (shouldStrideLongTrack) {
                val windows = 18
                for (w in 0 until windows) {
                    coroutineContext.ensureActive()
                    val seekUs = ((w.toDouble() + 0.15) / windows.toDouble() * formatDurationUs).toLong()
                        .coerceIn(0L, (formatDurationUs - 100_000L).coerceAtLeast(0L))
                    extractor.seekTo(seekUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    codec.flush()
                    var windowFrames = 0L
                    val targetWindowFrames = sampleRate.toLong() * 4L
                    var localIter = 0
                    while (windowFrames < targetWindowFrames && localIter < 180) {
                        coroutineContext.ensureActive()
                        localIter++
                        val inIdx = codec.dequeueInputBuffer(4_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                val size = extractor.readSampleData(inBuf, 0)
                                if (size < 0) break
                                codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                        val outIdx = codec.dequeueOutputBuffer(bufferInfo, 4_000L)
                        if (outIdx >= 0) {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                windowFrames += accumulator.pushBuffer(outBuf, pcmEncoding, channels)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                        } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                            val outFmt = codec.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                                pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            }
                            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 8)
                            }
                        }
                    }
                }
            } else {
                while (!eosOutput && accumulator.totalFrames < maxFramesToProcess && iterations < 20_000) {
                    coroutineContext.ensureActive()
                    iterations++
                    if (!eosInput) {
                        val inIdx = codec.dequeueInputBuffer(5_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                val size = extractor.readSampleData(inBuf, 0)
                                if (size < 0) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    eosInput = true
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }
                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 5_000L)
                    if (outIdx >= 0) {
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            eosOutput = true
                        }
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            accumulator.pushBuffer(outBuf, pcmEncoding, channels)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                    } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 8)
                        }
                    }
                }
            }
            accumulator.finish()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    internal class BiquadFilter(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double
    ) {
        private var z1 = 0.0
        private var z2 = 0.0

        fun process(input: Double): Double {
            val out = b0 * input + z1
            z1 = b1 * input - a1 * out + z2
            z2 = b2 * input - a2 * out
            return out
        }

        fun copy(): BiquadFilter = BiquadFilter(b0, b1, b2, a1, a2)
    }

    private class LoudnessAccumulator(
        sampleRateHz: Int,
        private val initialChannels: Int
    ) {
        private val stages = buildKWeightingStages(sampleRateHz)
        private val baseStage1 = stages.first
        private val baseStage2 = stages.second
        private val stage1PerChannel = Array(8) { baseStage1.copy() }
        private val stage2PerChannel = Array(8) { baseStage2.copy() }
        private val stepFrames = (sampleRateHz * 0.1).toInt().coerceAtLeast(1) // 100 ms hop
        private val subBlockMeanSquares = ArrayList<Double>()
        private var currentStepSum = 0.0
        private var currentStepFrames = 0
        private var peakLinear = 0f
        var totalFrames = 0L
            private set

        fun pushInterleaved(samples: FloatArray, frameCount: Int) {
            val chCount = initialChannels.coerceIn(1, 8)
            var idx = 0
            for (f in 0 until frameCount) {
                var frameEnergy = 0.0
                for (ch in 0 until chCount) {
                    val raw = samples[idx++].let { if (it.isFinite()) it.coerceIn(-2f, 2f) else 0f }
                    val absVal = abs(raw)
                    if (absVal > peakLinear) peakLinear = absVal
                    val filtered = stage2PerChannel[ch].process(stage1PerChannel[ch].process(raw.toDouble()))
                    val weight = if (ch == 3 && chCount >= 5) 0.0 else if (ch >= 4) 1.41 else 1.0
                    frameEnergy += weight * filtered * filtered
                }
                accumulateFrameEnergy(frameEnergy)
            }
        }

        fun pushBuffer(buffer: ByteBuffer, encoding: Int, rawChannels: Int): Long {
            val chCount = rawChannels.coerceIn(1, 8)
            val slice = buffer.slice().order(ByteOrder.LITTLE_ENDIAN)
            var pushedFrames = 0L
            when (encoding) {
                AudioFormat.ENCODING_PCM_FLOAT -> {
                    val fb = slice.asFloatBuffer()
                    while (fb.remaining() >= chCount) {
                        var frameEnergy = 0.0
                        for (ch in 0 until chCount) {
                            val raw = fb.get().let { if (it.isFinite()) it.coerceIn(-2f, 2f) else 0f }
                            val absVal = abs(raw)
                            if (absVal > peakLinear) peakLinear = absVal
                            val filtered = stage2PerChannel[ch].process(stage1PerChannel[ch].process(raw.toDouble()))
                            val weight = if (ch == 3 && chCount >= 5) 0.0 else if (ch >= 4) 1.41 else 1.0
                            frameEnergy += weight * filtered * filtered
                        }
                        accumulateFrameEnergy(frameEnergy)
                        pushedFrames++
                    }
                }
                else -> {
                    val sb = slice.asShortBuffer()
                    while (sb.remaining() >= chCount) {
                        var frameEnergy = 0.0
                        for (ch in 0 until chCount) {
                            val raw = sb.get() / 32768.0
                            val absVal = abs(raw).toFloat()
                            if (absVal > peakLinear) peakLinear = absVal
                            val filtered = stage2PerChannel[ch].process(stage1PerChannel[ch].process(raw))
                            val weight = if (ch == 3 && chCount >= 5) 0.0 else if (ch >= 4) 1.41 else 1.0
                            frameEnergy += weight * filtered * filtered
                        }
                        accumulateFrameEnergy(frameEnergy)
                        pushedFrames++
                    }
                }
            }
            return pushedFrames
        }

        private fun accumulateFrameEnergy(frameEnergy: Double) {
            currentStepSum += frameEnergy
            currentStepFrames++
            totalFrames++
            if (currentStepFrames >= stepFrames) {
                subBlockMeanSquares.add(currentStepSum / currentStepFrames)
                currentStepSum = 0.0
                currentStepFrames = 0
            }
        }

        fun finish(): ReplayGainMeasurement? {
            if (currentStepFrames > stepFrames / 2) {
                subBlockMeanSquares.add(currentStepSum / currentStepFrames)
            }
            if (totalFrames <= 0L) return null

            // Build 400 ms overlapping gating blocks (4 consecutive 100 ms steps)
            val blockEnergies = if (subBlockMeanSquares.size >= 4) {
                ArrayList<Double>(subBlockMeanSquares.size - 3).apply {
                    for (i in 0..subBlockMeanSquares.size - 4) {
                        add(
                            (subBlockMeanSquares[i] +
                                subBlockMeanSquares[i + 1] +
                                subBlockMeanSquares[i + 2] +
                                subBlockMeanSquares[i + 3]) / 4.0
                        )
                    }
                }
            } else if (subBlockMeanSquares.isNotEmpty()) {
                listOf(subBlockMeanSquares.average())
            } else {
                listOf(currentStepSum / totalFrames.coerceAtLeast(1L))
            }

            // Absolute gate (-70 LKFS)
            val absGated = blockEnergies.filter { e ->
                e > 1e-12 && (-0.691 + 10.0 * log10(e)) > ABSOLUTE_GATE_LUFS
            }
            if (absGated.isEmpty()) {
                return ReplayGainMeasurement(
                    integratedLufs = -70f,
                    trackGainDb = 0f,
                    peakLinear = peakLinear,
                    suggestedHeadroomGainDb = 0f
                )
            }
            val ungatedMean = absGated.average()
            val relativeGateLufs = (-0.691 + 10.0 * log10(ungatedMean)) + RELATIVE_GATE_OFFSET_LU

            val relGated = absGated.filter { e ->
                (-0.691 + 10.0 * log10(e)) >= relativeGateLufs
            }
            val finalMean = if (relGated.isNotEmpty()) relGated.average() else ungatedMean
            val integratedLufs = (-0.691 + 10.0 * log10(finalMean)).toFloat()
            val rawGain = (REPLAYGAIN_TARGET_LUFS - integratedLufs).toFloat().coerceIn(-18.0f, 12.0f)
            val peakHeadroomMax = if (peakLinear > 0.0005f) (-0.5f - 20f * log10(peakLinear)) else 12.0f
            val clampedGain = rawGain.coerceAtMost(peakHeadroomMax).coerceIn(-18.0f, 12.0f)
            return ReplayGainMeasurement(
                integratedLufs = integratedLufs,
                trackGainDb = clampedGain,
                peakLinear = peakLinear,
                suggestedHeadroomGainDb = clampedGain
            )
        }
    }
}
