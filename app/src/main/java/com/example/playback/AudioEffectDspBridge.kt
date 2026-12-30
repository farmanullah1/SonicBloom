package com.example.playback

import com.example.data.model.EqualizerState
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Thin DSP forwarding bridge extracted from [AudioEffectManager] to keep both classes concise.
 */
internal class AudioEffectDspBridge(
    private val stereoProcessor: StereoBalanceAudioProcessor?,
    private val stateFlow: MutableStateFlow<EqualizerState>
) {
    fun setStereoWidth(width: Float) {
        val clamped = width.takeIf { it.isFinite() }?.coerceIn(0.0f, 2.0f) ?: 1.0f
        stereoProcessor?.setStereoWidth(clamped)
        stateFlow.value = stateFlow.value.copy(stereoWidth = clamped)
    }

    fun setCrossfeed(enabled: Boolean, strength: Float) {
        stereoProcessor?.setCrossfeed(enabled, strength)
    }

    fun setNightCompressorEnabled(enabled: Boolean) {
        stereoProcessor?.setNightCompressorEnabled(enabled)
    }

    fun setTubeWarmth(strength: Float) {
        stereoProcessor?.setTubeWarmth(strength)
    }

    fun setRoomAmbience(strength: Float) {
        stereoProcessor?.setRoomAmbience(strength)
    }

    fun setCompareBypassActive(bypass: Boolean) {
        stereoProcessor?.setCompareBypassActive(bypass)
    }

    fun isCompareBypassActive(): Boolean = stereoProcessor?.isCompareBypassActive() ?: false

    fun setLoudnessMatchedEqAb(enabled: Boolean) {
        stereoProcessor?.setLoudnessMatchedEqAb(enabled)
    }

    fun isLoudnessMatchedEqAb(): Boolean = stereoProcessor?.isLoudnessMatchedEqAb() ?: true

    fun getAbLoudnessMatchDb(): Float = stereoProcessor?.getAbLoudnessMatchDb() ?: 0f

    fun setSubBassMonoCutoffHz(cutoffHz: Int) {
        stereoProcessor?.setSubBassMonoCutoffHz(cutoffHz)
    }

    fun setTiltEqDb(db: Float) {
        stereoProcessor?.setTiltEqDb(db)
    }

    fun getTiltEqDb(): Float = stereoProcessor?.getTiltEqDb() ?: 0f

    fun setVolumeCapDb(db: Float) {
        stereoProcessor?.setVolumeCapDb(db)
    }

    fun getVolumeCapDb(): Float = stereoProcessor?.getVolumeCapDb() ?: 0f

    fun isVolumeGuardActive(): Boolean = stereoProcessor?.isVolumeGuardActive() ?: false

    fun setStereoSwapChannels(enabled: Boolean) {
        stereoProcessor?.setStereoSwapChannels(enabled)
    }

    fun isStereoSwapChannels(): Boolean = stereoProcessor?.isStereoSwapChannels() ?: false

    fun setPhaseInvertEnabled(enabled: Boolean) {
        stereoProcessor?.setPhaseInvertEnabled(enabled)
    }

    fun isPhaseInvertEnabled(): Boolean = stereoProcessor?.isPhaseInvertEnabled() ?: false
}
