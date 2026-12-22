package com.example

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import com.example.playback.StereoBalanceAudioProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class StereoBalanceAudioProcessorTest {

    private fun generateStereoSinePcm16(
        freqHz: Double,
        sampleRateHz: Int = 44100,
        frames: Int = 2048,
        amplitude: Float = 0.25f,
        leftScale: Float = 1f,
        rightScale: Float = 1f
    ): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val s = sin(2.0 * PI * freqHz * i / sampleRateHz) * amplitude
            val l = (s * leftScale * 32767.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            val r = (s * rightScale * 32767.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            buffer.putShort(l)
            buffer.putShort(r)
        }
        buffer.flip()
        return buffer
    }

    private fun measureStereoRmsPcm16(buffer: ByteBuffer): Pair<Double, Double> {
        val dup = buffer.slice().order(ByteOrder.nativeOrder())
        var sumL = 0.0
        var sumR = 0.0
        var frames = 0
        // Skip first 512 frames so biquad settles cleanly
        var index = 0
        while (dup.remaining() >= 4) {
            val l = dup.short.toDouble() / 32768.0
            val r = dup.short.toDouble() / 32768.0
            if (index >= 512) {
                sumL += l * l
                sumR += r * r
                frames++
            }
            index++
        }
        return sqrt(sumL / frames.coerceAtLeast(1)) to sqrt(sumR / frames.coerceAtLeast(1))
    }

    @Test
    fun biquad10BandBoostAndCut_altersTargetFrequencyEnergy() {
        val flatProc = StereoBalanceAudioProcessor().apply {
            configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
            flush()
        }
        val boostProc = StereoBalanceAudioProcessor().apply {
            configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
            flush()
            // Band 5 is 1000 Hz; boost +9 dB (+900 mB)
            setDspBandLevelsMb(listOf(0, 0, 0, 0, 0, 900, 0, 0, 0, 0))
        }
        val cutProc = StereoBalanceAudioProcessor().apply {
            configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
            flush()
            // Cut 1000 Hz by -9 dB (-900 mB)
            setDspBandLevelsMb(listOf(0, 0, 0, 0, 0, -900, 0, 0, 0, 0))
        }

        val sine = generateStereoSinePcm16(freqHz = 1000.0, frames = 4096, amplitude = 0.2f)
        flatProc.queueInput(sine.slice().order(ByteOrder.nativeOrder()))
        boostProc.queueInput(sine.slice().order(ByteOrder.nativeOrder()))
        cutProc.queueInput(sine.slice().order(ByteOrder.nativeOrder()))

        val (flatRms, _) = measureStereoRmsPcm16(flatProc.getOutput())
        val (boostRms, _) = measureStereoRmsPcm16(boostProc.getOutput())
        val (cutRms, _) = measureStereoRmsPcm16(cutProc.getOutput())

        assertTrue("Boosted 1kHz RMS ($boostRms) should exceed flat ($flatRms)", boostRms > flatRms * 1.8)
        assertTrue("Cut 1kHz RMS ($cutRms) should be well below flat ($flatRms)", cutRms < flatRms * 0.6)
    }

    @Test
    fun stereoWidth_monoDownmix_balance_preamp_andSoftLimit_processFloatCorrectly() {
        val processor = StereoBalanceAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT))
        processor.flush()

        // 1) Stereo width = 0f collapses L/R differences to identical mid
        processor.setStereoWidth(0.0f)
        val floatBuf = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder()).apply {
            putFloat(0.6f); putFloat(-0.2f)
            putFloat(0.4f); putFloat(0.0f)
            flip()
        }
        processor.queueInput(floatBuf)
        val widthOut = processor.getOutput().order(ByteOrder.nativeOrder())
        val l0 = widthOut.float
        val r0 = widthOut.float
        assertEquals(0.2f, l0, 0.001f)
        assertEquals(0.2f, r0, 0.001f)

        // 2) Stereo width = 2f doubles side energy, balance +0.5 attenuates left by 50%
        processor.flush()
        processor.setStereoWidth(2.0f)
        processor.setBalance(0.5f)
        val wideBuf = ByteBuffer.allocateDirect(8).order(ByteOrder.nativeOrder()).apply {
            putFloat(0.4f); putFloat(0.2f)
            flip()
        }
        processor.queueInput(wideBuf)
        val wideOut = processor.getOutput().order(ByteOrder.nativeOrder())
        val outL = wideOut.float
        val outR = wideOut.float
        // mid = 0.3, side = 0.1 * 2 = 0.2 -> baseL = 0.5, baseR = 0.1; balance +0.5 -> left * 0.5 = 0.25, right = 0.1
        assertEquals(0.25f, outL, 0.001f)
        assertEquals(0.10f, outR, 0.001f)

        // 3) Preamp +12 dB triggers soft tanh limiting keeping sample within [-1.0, 1.0]
        processor.setBalance(0.0f)
        processor.setStereoWidth(1.0f)
        processor.setMonoDownmix(true)
        processor.setPreampDb(12.0f)
        val hotBuf = ByteBuffer.allocateDirect(8).order(ByteOrder.nativeOrder()).apply {
            putFloat(0.95f); putFloat(0.75f)
            flip()
        }
        processor.queueInput(hotBuf)
        val limitedOut = processor.getOutput().order(ByteOrder.nativeOrder())
        val limL = limitedOut.float
        val limR = limitedOut.float
        assertEquals(limL, limR, 0.0001f)
        assertTrue(abs(limL) <= 1.0f && limL > 0.85f)
    }

    @Test
    fun atomicDspSnapshot_updatesAtomically_andTeeSinkComputesSpectrum() {
        val processor = StereoBalanceAudioProcessor().apply {
            isMeterPublisher = true
            externalMeterTapActive = true
        }
        processor.setBalance(-0.4f)
        processor.setPreampDb(3.0f)
        processor.setStereoWidth(1.3f)
        processor.setDspBandLevelsMb(listOf(200, 0, 0, 0, 0, 0, 0, 0, 0, 300))

        val snap = processor.getConfigSnapshot()
        assertEquals(-0.4f, snap.balance, 0.0001f)
        assertEquals(1.0f, snap.leftGain, 0.0001f)
        assertEquals(0.6f, snap.rightGain, 0.0001f)
        assertEquals(3.0f, snap.preampDb, 0.0001f)
        assertTrue(snap.hasActiveEq)

        val tee = TeeAudioProcessor(processor.createMeterTapSink())
        val format = AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        tee.configure(format)
        processor.flush()
        tee.flush()

        val sine = generateStereoSinePcm16(freqHz = 1800.0, frames = 512, amplitude = 0.6f)
        processor.queueInput(sine)
        tee.queueInput(processor.getOutput())

        val meter = processor.getMeterSnapshot()
        assertTrue(meter.leftLevel > 0.1f)
        assertEquals(16, meter.spectrumBands.size)
        // Band 10 corresponds to 1800 Hz center frequency in AudioMeterTapSink
        assertTrue("1800 Hz band should register clear energy", meter.spectrumBands[10] > 0.2f)
    }
}
