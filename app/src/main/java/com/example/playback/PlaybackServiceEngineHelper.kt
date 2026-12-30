package com.example.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor

/**
 * Pure engine factory & DSP processor sync helpers extracted from [SonicBloomPlaybackService].
 */
internal object PlaybackServiceEngineHelper {

    fun syncProcessorFromPrimary(
        primary: StereoBalanceAudioProcessor,
        target: StereoBalanceAudioProcessor
    ) {
        target.setBalance(primary.getBalance())
        target.setPreampDb(primary.getPreampDb())
        target.setMonoDownmix(primary.isMonoDownmix())
        target.setDspEqEnabled(primary.isDspEqEnabled())
        target.setCompareBypassActive(primary.isCompareBypassActive())
        target.setDspBandLevelsMb(primary.getDspBandLevelsMb())
        target.setParametricFilters(primary.getParametricFilters(), primary.getParametricPreampDb())
        target.setStereoWidth(primary.getStereoWidth())
        target.setSpatialWidenerStrength(primary.getSpatialWidenerStrength())
        val cfg = primary.getConfigSnapshot()
        target.setCrossfeed(cfg.crossfeedEnabled, cfg.crossfeedStrength)
        target.setNightCompressorEnabled(cfg.nightCompressorEnabled)
        target.setTubeWarmth(cfg.tubeWarmthStrength)
        target.setRoomAmbience(cfg.roomAmbienceStrength)
        target.setLoudnessMatchedEqAb(cfg.loudnessMatchedEqAb)
        target.setSubBassMonoCutoffHz(cfg.subBassMonoCutoffHz)
        target.setTiltEqDb(cfg.tiltEqDb)
        target.setVolumeCapDb(cfg.volumeCapDb)
        target.setStereoSwapChannels(cfg.stereoSwapChannels)
        target.setPhaseInvertEnabled(cfg.phaseInvertEnabled)
    }

    @OptIn(UnstableApi::class)
    fun buildConfiguredPlayer(
        context: Context,
        handleAudioFocus: Boolean,
        audioProcessor: StereoBalanceAudioProcessor?,
        skipSilenceEnabled: Boolean,
        playbackSpeed: Float,
        playbackPitch: Float,
        onRegisterProcessor: (ExoPlayer, StereoBalanceAudioProcessor) -> Unit
    ): ExoPlayer {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                ctx: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                val builder = DefaultAudioSink.Builder(ctx)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                if (audioProcessor != null) {
                    audioProcessor.externalMeterTapActive = true
                    builder.setAudioProcessors(arrayOf(audioProcessor, TeeAudioProcessor(audioProcessor.createMeterTapSink())))
                }
                return builder.build()
            }
        }
        return ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(audioAttributes, handleAudioFocus)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
            .apply {
                this.skipSilenceEnabled = skipSilenceEnabled
                playbackParameters = PlaybackParameters(playbackSpeed, playbackPitch)
                if (audioProcessor != null) onRegisterProcessor(this, audioProcessor)
            }
    }

    fun shouldSkipCrossfadeForAlbum(
        zeroGapAlbumMode: Boolean,
        outgoingAlbum: String?,
        incomingAlbum: String?
    ): Boolean {
        if (!zeroGapAlbumMode) return false
        val outNorm = outgoingAlbum?.trim().orEmpty()
        val inNorm = incomingAlbum?.trim().orEmpty()
        if (outNorm.isEmpty() || inNorm.isEmpty()) return false
        if (outNorm.equals("Single / Unknown Album", ignoreCase = true)) return false
        return outNorm.equals(inNorm, ignoreCase = true)
    }

    /**
     * Determines whether trailing audio energy warrants an early silence-aware transition.
     * Respects minimum remaining time and quiet orchestral codas via strict RMS threshold.
     */
    fun shouldTriggerSilenceAwareAdvance(
        enabled: Boolean,
        remainingMs: Long,
        durationMs: Long,
        peakLinear: Float,
        leftLevel: Float,
        rightLevel: Float
    ): Boolean {
        if (!enabled || durationMs < 20_000L) return false
        if (remainingMs !in 650L..3_200L) return false
        val avgRms = (leftLevel + rightLevel) * 0.5f
        return peakLinear < 0.015f && avgRms < 0.012f
    }
}
