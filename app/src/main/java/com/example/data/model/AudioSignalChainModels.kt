package com.example.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.abs

const val MAX_ALBUM_TRIMS = 200
const val MAX_TRIM_MS = 120_000L

/**
 * Per-album skip-intro and skip-outro trim offsets (in milliseconds).
 */
@Immutable
@Serializable
data class AlbumTrimConfig(
    val skipIntroMs: Long = 0L,
    val skipOutroMs: Long = 0L
) {
    val isDefault: Boolean
        get() = skipIntroMs <= 0L && skipOutroMs <= 0L

    fun sanitized(): AlbumTrimConfig = copy(
        skipIntroMs = skipIntroMs.coerceIn(0L, MAX_TRIM_MS),
        skipOutroMs = skipOutroMs.coerceIn(0L, MAX_TRIM_MS)
    )
}

/**
 * Headphone ergonomics settings auto-saved per [AudioOutputRoute].
 */
@Immutable
@Serializable
data class RouteErgonomicsProfile(
    val crossfeedEnabled: Boolean = false,
    val crossfeedStrength: Float = 0.35f,
    val nightCompressorEnabled: Boolean = false
) {
    fun sanitized(): RouteErgonomicsProfile = copy(
        crossfeedStrength = crossfeedStrength.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.35f
    )
}

/**
 * Single stage rendered inside the live Audio Signal Chain Inspector sheet.
 */
@Immutable
data class SignalChainStage(
    val id: String,
    val title: String,
    val detail: String,
    val isActive: Boolean
)

/**
 * Builds the ordered DSP pipeline description reflecting the exact active processing order
 * in [com.example.playback.StereoBalanceAudioProcessor] and [com.example.playback.AudioEffectManager].
 */
fun buildAudioSignalChain(
    track: AudioTrack?,
    equalizerState: EqualizerState,
    preampGainDb: Float,
    stereoBalance: Float,
    monoDownmixEnabled: Boolean,
    volumeNormalizationEnabled: Boolean,
    crossfeedEnabled: Boolean,
    crossfeedStrength: Float,
    nightCompressorEnabled: Boolean,
    albumTrim: AlbumTrimConfig? = null,
    tubeWarmthStrength: Float = 0f,
    roomAmbienceStrength: Float = 0f
): List<SignalChainStage> {
    val sourceDetail = if (track != null) {
        buildList {
            add(track.codecShortName)
            track.sampleRateLabel?.let { add(it) }
            track.bitrateKbps?.takeIf { it > 0 }?.let { add("$it kbps") }
            track.channelLayoutLabel?.let { add(it) }
        }.joinToString(" • ")
    } else {
        "No track loaded"
    }

    val rgDb = track?.replayGainDb
    val rgDetail = when {
        !volumeNormalizationEnabled -> "Off"
        rgDb != null -> String.format(Locale.US, "%+.1f dB tag gain", rgDb)
        else -> "Auto loudness leveling"
    }

    val preampDetail = if (abs(preampGainDb) >= 0.05f) {
        String.format(Locale.US, "%+.1f dB", preampGainDb)
    } else {
        "0.0 dB (unity)"
    }

    val autoEqName = equalizerState.activeAutoEqProfileName
    val autoEqDetail = if (!autoEqName.isNullOrBlank()) {
        String.format(Locale.US, "%s (%+.1f dB preamp)", autoEqName, equalizerState.autoEqPreampDb)
    } else {
        "Bypassed"
    }

    val activeDspBands = equalizerState.dspBands.count { it.levelMb != 0 }
    val dspDetail = if (equalizerState.isEnabled && activeDspBands > 0) {
        "${equalizerState.activePreset} • $activeDspBands band(s) active"
    } else if (!equalizerState.isEnabled) {
        "Master EQ bypassed"
    } else {
        "Flat (0 dB)"
    }

    val hwFxActive = equalizerState.isEnabled && (equalizerState.bassBoostStrength > 0 || equalizerState.virtualizerStrength > 0)
    val hwFxDetail = if (hwFxActive) {
        "Bass ${equalizerState.bassBoostStrength / 10}% • Virt ${equalizerState.virtualizerStrength / 10}%"
    } else {
        "Bypassed"
    }

    val crossfeedPct = (crossfeedStrength.coerceIn(0f, 1f) * 100f).toInt()
    val crossfeedDetail = if (crossfeedEnabled) "700 Hz blend • $crossfeedPct%" else "Bypassed"

    val spatialParts = buildList {
        if (monoDownmixEnabled) add("Mono sum")
        if (abs(stereoBalance) >= 0.02f) {
            val side = if (stereoBalance < 0f) "L" else "R"
            add(String.format(Locale.US, "Bal %s%.0f%%", side, abs(stereoBalance) * 100f))
        }
        if (abs(equalizerState.stereoWidth - 1.0f) >= 0.02f) {
            add(String.format(Locale.US, "Width %.0f%%", equalizerState.stereoWidth * 100f))
        }
    }
    val spatialDetail = if (spatialParts.isEmpty()) "Natural stereo (100%)" else spatialParts.joinToString(" • ")

    val trimActive = albumTrim != null && !albumTrim.isDefault
    val trimDetail = if (trimActive) {
        "Intro ${albumTrim!!.skipIntroMs / 1000}s • Outro ${albumTrim.skipOutroMs / 1000}s"
    } else {
        "Full track playback"
    }

    val tubePct = (tubeWarmthStrength.coerceIn(0f, 1f) * 100f).toInt()
    val tubeActive = tubeWarmthStrength > 0.01f
    val roomPct = (roomAmbienceStrength.coerceIn(0f, 1f) * 100f).toInt()
    val roomActive = roomAmbienceStrength > 0.01f

    return listOf(
        SignalChainStage("source", "Decoder & Source", sourceDetail, track != null),
        SignalChainStage("trim", "Album Intro / Outro Trim", trimDetail, trimActive),
        SignalChainStage("replaygain", "ReplayGain Normalization", rgDetail, volumeNormalizationEnabled),
        SignalChainStage("preamp", "Studio Preamp", preampDetail, abs(preampGainDb) >= 0.05f),
        SignalChainStage("autoeq", "Parametric AutoEq", autoEqDetail, !autoEqName.isNullOrBlank()),
        SignalChainStage("dsp10", "10-Band Precision DSP EQ", dspDetail, equalizerState.isEnabled && activeDspBands > 0),
        SignalChainStage("hwfx", "Bass Boost & Virtualizer", hwFxDetail, hwFxActive),
        SignalChainStage("crossfeed", "Headphone Crossfeed", crossfeedDetail, crossfeedEnabled),
        SignalChainStage("tube", "Analog Tube Warmth", if (tubeActive) "Triode harmonic drive • $tubePct%" else "Bypassed", tubeActive),
        SignalChainStage("room", "Room Ambience", if (roomActive) "Early-reflection bloom • $roomPct%" else "Bypassed", roomActive),
        SignalChainStage("night", "Late-Night Leveler", if (nightCompressorEnabled) "3.5:1 gentle comp active" else "Bypassed", nightCompressorEnabled),
        SignalChainStage("spatial", "Stereo Stage & Balance", spatialDetail, spatialParts.isNotEmpty()),
        SignalChainStage("limiter", "Soft-Clip Safety Limiter", "Always guarding 0 dBFS headroom", true)
    )
}

/**
 * Compact dynamic range / loudness label derived from ReplayGain tag metadata.
 */
fun AudioTrack.dynamicRangeBadgeLabel(): String? {
    val rg = replayGainDb ?: return null
    return when {
        rg <= -4.0f -> "LOUD"
        rg >= 1.5f -> "DYN"
        else -> "BAL"
    }
}
