package com.example.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import com.example.data.model.AudioMeterSnapshot
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sqrt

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
        var blockPeak = 0f
        var frameCount = 0

        if (encoding == C.ENCODING_PCM_16BIT) {
            if (channelCount == 2) {
                while (dup.remaining() >= 4) {
                    val l = dup.short.toFloat() / 32768f
                    val r = dup.short.toFloat() / 32768f
                    sumLeftSq += l * l
                    sumRightSq += r * r
                    blockPeak = max(blockPeak, max(abs(l), abs(r)))
                    pushMonoAnalysisSample((l + r) * 0.5)
                    frameCount++
                }
            } else {
                while (dup.remaining() >= 2) {
                    val m = dup.short.toFloat() / 32768f
                    sumLeftSq += m * m
                    sumRightSq += m * m
                    blockPeak = max(blockPeak, abs(m))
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
                    blockPeak = max(blockPeak, max(abs(l), abs(r)))
                    pushMonoAnalysisSample((l + r) * 0.5)
                    frameCount++
                }
            } else {
                while (dup.remaining() >= 4) {
                    val rawM = dup.float
                    val m = if (rawM.isFinite()) rawM else 0f
                    sumLeftSq += m * m
                    sumRightSq += m * m
                    blockPeak = max(blockPeak, abs(m))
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
            val prevPeak = meterSlot.peakLinear.let { if (it.isFinite()) it else 0f }
            val safePeak = if (blockPeak.isFinite()) blockPeak.coerceIn(0f, 2f) else 0f
            meterSlot.peakLinear = max(safePeak, prevPeak * 0.88f)
            if (safePeak >= CLIP_THRESHOLD_LINEAR) {
                meterSlot.clipHoldFrames = CLIP_HOLD_BLOCKS
            } else if (meterSlot.clipHoldFrames > 0) {
                meterSlot.clipHoldFrames--
            }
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
        internal const val CLIP_THRESHOLD_LINEAR = 0.96f // ~ -0.35 dBFS
        internal const val CLIP_HOLD_BLOCKS = 12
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
