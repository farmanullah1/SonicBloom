package com.example.playback

import android.media.audiofx.Equalizer
import com.example.data.model.EqualizerBandUi
import com.example.data.model.STUDIO_10_BAND_FREQS_HZ
import kotlin.math.roundToInt

/**
 * Pure preset curves and safe hardware band-mapping helpers extracted from AudioEffectManager.
 */
internal object AudioEffectPresets {

    val builtInNames: List<String> = listOf(
        "Flat",
        "Bass Boost",
        "Acoustic",
        "Electronic",
        "Vocal",
        "Late Night"
    )

    fun dspLevelsMbForPreset(presetName: String): List<Int> = when (presetName) {
        "Bass Boost" -> listOf(750, 600, 400, 150, 0, 0, 50, 100, 150, 200)
        "Acoustic" -> listOf(250, 200, 100, 150, 200, 250, 350, 450, 350, 250)
        "Electronic" -> listOf(650, 500, 250, -100, -150, 100, 300, 450, 600, 650)
        "Vocal" -> listOf(-300, -200, 50, 250, 500, 550, 450, 250, 100, -100)
        "Late Night" -> listOf(-350, -200, 100, 250, 300, 250, 150, 50, -150, -300)
        else -> List(STUDIO_10_BAND_FREQS_HZ.size) { 0 }
    }

    fun hardwareNormsForPreset(presetName: String, bandCount: Int): List<Float> = when (presetName) {
        "Bass Boost" -> listOf(0.75f, 0.45f, 0.05f, 0.1f, 0.2f)
        "Acoustic" -> listOf(0.25f, 0.1f, 0.2f, 0.45f, 0.35f)
        "Electronic" -> listOf(0.65f, 0.25f, -0.15f, 0.35f, 0.6f)
        "Vocal" -> listOf(-0.25f, 0.1f, 0.55f, 0.45f, 0.15f)
        "Late Night" -> listOf(-0.35f, 0.15f, 0.3f, 0.2f, -0.25f)
        else -> List(bandCount) { 0f }
    }

    fun sanitizeBandRange(rawRange: ShortArray?): Pair<Int, Int> {
        if (rawRange == null || rawRange.size < 2) return -1500 to 1500
        val rawMin = rawRange[0].toInt()
        val rawMax = rawRange[1].toInt()
        return if (rawMin < rawMax) rawMin to rawMax else -1500 to 1500
    }

    fun applyHardwarePreset(
        eq: Equalizer,
        currentBands: List<EqualizerBandUi>,
        presetName: String,
        minMb: Int,
        maxMb: Int
    ): List<EqualizerBandUi> {
        val targetNorms = hardwareNormsForPreset(presetName, currentBands.size)
        return currentBands.mapIndexed { idx, band ->
            val norm = targetNorms.getOrElse(idx) { 0f }.takeIf { it.isFinite() } ?: 0f
            val level = if (norm >= 0f) {
                (norm * maxMb).roundToInt()
            } else {
                (-norm * minMb).roundToInt()
            }.coerceIn(minMb, maxMb)
            runCatching { eq.setBandLevel(idx.toShort(), level.toShort()) }
            band.copy(levelMb = level)
        }
    }

    fun applyHardwareFromDsp(
        eq: Equalizer,
        currentBands: List<EqualizerBandUi>,
        dspLevelsMb: List<Int>,
        minMb: Int,
        maxMb: Int
    ): List<EqualizerBandUi> = currentBands.mapIndexed { idx, band ->
        val targetLevel = dspLevelsMb.getOrElse(idx * 2) {
            dspLevelsMb.getOrElse(idx) { 0 }
        }.coerceIn(minMb, maxMb)
        runCatching { eq.setBandLevel(idx.toShort(), targetLevel.toShort()) }
        band.copy(levelMb = targetLevel)
    }

    fun buildAttachedBands(
        eq: Equalizer,
        count: Int,
        minMb: Int,
        maxMb: Int,
        isManualOrDevicePreset: Boolean,
        previousBands: List<EqualizerBandUi>
    ): List<EqualizerBandUi> = (0 until count).map { idx ->
        val band = idx.toShort()
        val level = if (isManualOrDevicePreset && previousBands.isNotEmpty()) {
            val preserved = previousBands.getOrNull(idx)?.levelMb?.coerceIn(minMb, maxMb)
                ?: runCatching { eq.getBandLevel(band).toInt() }.getOrDefault(0).coerceIn(minMb, maxMb)
            runCatching { eq.setBandLevel(band, preserved.toShort()) }
            preserved
        } else {
            runCatching { eq.getBandLevel(band).toInt() }.getOrDefault(0).coerceIn(minMb, maxMb)
        }
        EqualizerBandUi(
            index = idx,
            centerFreqHz = runCatching { eq.getCenterFreq(band) / 1000 }.getOrDefault(0),
            levelMb = level
        )
    }
}
