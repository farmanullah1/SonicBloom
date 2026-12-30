package com.example.ui.viewmodel

import com.example.data.local.PreferencesRepository
import com.example.data.model.EqSnapshotSlot
import com.example.data.model.SpatialSoundstagePreset
import com.example.data.model.normalizeArtistSkipKey
import com.example.data.model.sanitizeTiltEqDb
import com.example.data.model.sanitizeVolumeCapDb
import com.example.playback.AudioEffectManager
import com.example.playback.PlaybackController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Coordinates Phase 24 audio DSP controls (Tilt EQ, Hearing-Safe Volume Cap,
 * L/R channel swap, 180° phase invert, EQ A/B snapshot slots) and Smart Radio
 * steering (mood lock & artist skip list with Undo).
 */
internal class Phase24StudioDelegate(
    private val scope: CoroutineScope,
    private val preferencesRepository: PreferencesRepository,
    private val audioEffectManager: AudioEffectManager,
    private val playbackController: PlaybackController,
    private val libraryStateProvider: () -> LibraryUiState,
    private val emitEvent: suspend (UiEvent) -> Unit,
    private val tryEmitEvent: (UiEvent) -> Unit
) {
    fun setTiltEqDb(db: Float) {
        val safe = sanitizeTiltEqDb(db)
        audioEffectManager.setTiltEqDb(safe)
        scope.launch { preferencesRepository.setTiltEqDb(safe) }
    }

    fun setVolumeCapDb(db: Float) {
        val safe = sanitizeVolumeCapDb(db)
        audioEffectManager.setVolumeCapDb(safe)
        scope.launch { preferencesRepository.setVolumeCapDb(safe) }
    }

    fun setStereoSwapChannels(enabled: Boolean) {
        audioEffectManager.setStereoSwapChannels(enabled)
        scope.launch { preferencesRepository.setStereoSwapChannels(enabled) }
    }

    fun setPhaseInvertEnabled(enabled: Boolean) {
        audioEffectManager.setPhaseInvertEnabled(enabled)
        scope.launch { preferencesRepository.setPhaseInvertEnabled(enabled) }
    }

    fun saveEqSnapshotSlot(isSlotA: Boolean) {
        val eqState = audioEffectManager.state.value
        val libState = libraryStateProvider()
        val label = if (isSlotA) "Slot A" else "Slot B"
        val snapshot = EqSnapshotSlot(
            label = label,
            activePreset = eqState.activePreset,
            bandLevelsMb = eqState.dspBands.map { it.levelMb },
            tiltEqDb = libState.tiltEqDb,
            bassBoostStrength = eqState.bassBoostStrength,
            preampGainDb = playbackController.uiState.value.preampGainDb,
            spatialPresetName = libState.spatialSoundstagePreset.name,
            crossfeedEnabled = libState.crossfeedEnabled,
            crossfeedStrength = libState.crossfeedStrength,
            tubeWarmthStrength = libState.tubeWarmthStrength,
            roomAmbienceStrength = libState.roomAmbienceStrength
        ).sanitized()
        scope.launch {
            preferencesRepository.setEqSnapshotSlot(isSlotA, snapshot)
            emitEvent(UiEvent.ShowMessage("Saved current sound to $label."))
        }
    }

    fun loadEqSnapshotSlot(isSlotA: Boolean) {
        val libState = libraryStateProvider()
        val slot = (if (isSlotA) libState.eqSnapshotSlotA else libState.eqSnapshotSlotB)?.sanitized() ?: return
        val label = if (isSlotA) "Slot A" else "Slot B"
        audioEffectManager.setDspBandLevels(slot.bandLevelsMb, presetName = slot.activePreset)
        audioEffectManager.setBassBoost(slot.bassBoostStrength)
        audioEffectManager.setTiltEqDb(slot.tiltEqDb)
        audioEffectManager.setCrossfeed(slot.crossfeedEnabled, slot.crossfeedStrength)
        audioEffectManager.setTubeWarmth(slot.tubeWarmthStrength)
        audioEffectManager.setRoomAmbience(slot.roomAmbienceStrength)
        playbackController.setPreampGainDb(slot.preampGainDb)
        val spatialPreset = SpatialSoundstagePreset.fromStored(slot.spatialPresetName)
        scope.launch {
            preferencesRepository.setDspBandLevelsMb(slot.bandLevelsMb)
            preferencesRepository.setEqSettings(
                enabled = audioEffectManager.state.value.isEnabled,
                presetName = slot.activePreset,
                bassBoostStrength = slot.bassBoostStrength,
                virtualizerStrength = audioEffectManager.state.value.virtualizerStrength
            )
            preferencesRepository.setTiltEqDb(slot.tiltEqDb)
            preferencesRepository.setCrossfeedEnabled(slot.crossfeedEnabled)
            preferencesRepository.setCrossfeedStrength(slot.crossfeedStrength)
            preferencesRepository.setTubeWarmthStrength(slot.tubeWarmthStrength)
            preferencesRepository.setRoomAmbienceStrength(slot.roomAmbienceStrength)
            preferencesRepository.setSpatialSoundstagePreset(spatialPreset)
            emitEvent(UiEvent.ShowMessage("Recalled $label (${slot.activePreset})."))
        }
    }

    fun clearEqSnapshotSlot(isSlotA: Boolean) {
        val label = if (isSlotA) "Slot A" else "Slot B"
        scope.launch {
            preferencesRepository.setEqSnapshotSlot(isSlotA, null)
            emitEvent(UiEvent.ShowMessage("Cleared $label."))
        }
    }

    fun setRadioMoodLock(mood: String?) {
        val clean = mood?.trim()?.takeIf { it.isNotEmpty() }
        scope.launch {
            preferencesRepository.setRadioMoodLock(clean)
            tryEmitEvent(
                UiEvent.ShowMessage(
                    if (clean != null) "Radio locked to \"$clean\" mood." else "Radio mood lock cleared."
                )
            )
        }
    }

    fun toggleRadioSkippedArtist(artist: String) {
        val clean = artist.trim()
        if (clean.isEmpty()) return
        val key = normalizeArtistSkipKey(clean)
        val previous = libraryStateProvider().radioSkippedArtists
        val exists = previous.any { normalizeArtistSkipKey(it) == key }
        val updated = if (exists) {
            previous.filterNot { normalizeArtistSkipKey(it) == key }.toSet()
        } else {
            previous + clean
        }
        scope.launch {
            preferencesRepository.setRadioSkippedArtists(updated)
            emitEvent(
                UiEvent.ShowMessage(
                    message = if (exists) "Removed $clean from radio skips." else "Skipping $clean in Infinite Radio.",
                    actionLabel = "Undo",
                    onAction = {
                        scope.launch { preferencesRepository.setRadioSkippedArtists(previous) }
                    }
                )
            )
        }
    }

    fun clearRadioSkippedArtists() {
        val previous = libraryStateProvider().radioSkippedArtists
        if (previous.isEmpty()) return
        scope.launch {
            preferencesRepository.setRadioSkippedArtists(emptySet())
            emitEvent(
                UiEvent.ShowMessage(
                    message = "Cleared ${previous.size} skipped radio artist${if (previous.size == 1) "" else "s"}.",
                    actionLabel = "Undo",
                    onAction = {
                        scope.launch { preferencesRepository.setRadioSkippedArtists(previous) }
                    }
                )
            )
        }
    }
}
