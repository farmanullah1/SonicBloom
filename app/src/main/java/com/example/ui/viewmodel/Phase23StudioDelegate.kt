package com.example.ui.viewmodel

import android.net.Uri
import com.example.data.local.PreferencesRepository
import com.example.data.model.BackupPreviewState
import com.example.data.model.CrossfadeCurvePreset
import com.example.data.model.SpatialSoundstagePreset
import com.example.data.model.sanitizeSubBassMonoCutoffHz
import com.example.data.repository.MusicLibraryRepository
import com.example.diagnostics.AppErrorLogger
import com.example.playback.AudioEffectManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Coordinates Phase 21-23 studio DSP features (loudness-matched EQ A/B, sub-bass mono maker,
 * spatial soundstage presets, tube warmth, room ambience, crossfade curves), album mood tags,
 * recently played history clear + Undo, and two-step backup restore preview.
 */
internal class Phase23StudioDelegate(
    private val scope: CoroutineScope,
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val audioEffectManager: AudioEffectManager,
    private val libraryStateProvider: () -> LibraryUiState,
    private val emitEvent: suspend (UiEvent) -> Unit,
    private val tryEmitEvent: (UiEvent) -> Unit,
    private val onRestoreBackupConfirmed: (Uri) -> Unit
) {
    private val _eqCompareBypassActive = MutableStateFlow(false)
    val eqCompareBypassActive: StateFlow<Boolean> = _eqCompareBypassActive.asStateFlow()

    private val _abLoudnessMatchDb = MutableStateFlow(0f)
    val abLoudnessMatchDb: StateFlow<Float> = _abLoudnessMatchDb.asStateFlow()

    private val _selectedAlbumMoodTag = MutableStateFlow<String?>(null)
    val selectedAlbumMoodTag: StateFlow<String?> = _selectedAlbumMoodTag.asStateFlow()

    private val _backupPreviewState = MutableStateFlow<BackupPreviewState>(BackupPreviewState.Idle)
    val backupPreviewState: StateFlow<BackupPreviewState> = _backupPreviewState.asStateFlow()

    init {
        scope.launch {
            while (true) {
                val db = audioEffectManager.getAbLoudnessMatchDb()
                if (db != _abLoudnessMatchDb.value) {
                    _abLoudnessMatchDb.value = db
                }
                delay(250L)
            }
        }
    }

    fun setCrossfadeCurvePreset(preset: CrossfadeCurvePreset) {
        scope.launch { preferencesRepository.setCrossfadeCurvePreset(preset) }
    }

    fun setFadeOnPauseEnabled(enabled: Boolean) {
        scope.launch { preferencesRepository.setFadeOnPauseEnabled(enabled) }
    }

    fun setSilenceAwareTransitionsEnabled(enabled: Boolean) {
        scope.launch { preferencesRepository.setSilenceAwareTransitionsEnabled(enabled) }
    }

    fun setTubeWarmthStrength(strength: Float) {
        val clamped = strength.coerceIn(0f, 1f)
        audioEffectManager.setTubeWarmth(clamped)
        scope.launch { preferencesRepository.setTubeWarmthStrength(clamped) }
    }

    fun setRoomAmbienceStrength(strength: Float) {
        val clamped = strength.coerceIn(0f, 1f)
        audioEffectManager.setRoomAmbience(clamped)
        scope.launch { preferencesRepository.setRoomAmbienceStrength(clamped) }
        syncDerivedSpatialPreset(roomAmbience = clamped)
    }

    fun setLoudnessMatchedEqAb(enabled: Boolean) {
        audioEffectManager.setLoudnessMatchedEqAb(enabled)
        scope.launch { preferencesRepository.setLoudnessMatchedEqAb(enabled) }
    }

    fun setSubBassMonoCutoffHz(cutoffHz: Int) {
        val safe = sanitizeSubBassMonoCutoffHz(cutoffHz)
        audioEffectManager.setSubBassMonoCutoffHz(safe)
        scope.launch { preferencesRepository.setSubBassMonoCutoffHz(safe) }
    }

    fun applySpatialSoundstagePreset(preset: SpatialSoundstagePreset) {
        if (preset == SpatialSoundstagePreset.CUSTOM) return
        audioEffectManager.setStereoWidth(preset.stereoWidth)
        audioEffectManager.setCrossfeed(preset.crossfeedEnabled, preset.crossfeedStrength)
        audioEffectManager.setRoomAmbience(preset.roomAmbience)
        scope.launch {
            preferencesRepository.applySpatialSoundstagePreset(preset)
        }
        tryEmitEvent(UiEvent.ShowMessage("Soundstage preset: ${preset.displayName}"))
    }

    fun syncDerivedSpatialPreset(
        stereoWidth: Float? = null,
        crossfeedEnabled: Boolean? = null,
        crossfeedStrength: Float? = null,
        roomAmbience: Float? = null
    ) {
        val state = libraryStateProvider()
        val resolved = SpatialSoundstagePreset.resolveFromParams(
            stereoWidth = stereoWidth ?: audioEffectManager.state.value.stereoWidth,
            crossfeedEnabled = crossfeedEnabled ?: state.crossfeedEnabled,
            crossfeedStrength = crossfeedStrength ?: state.crossfeedStrength,
            roomAmbience = roomAmbience ?: state.roomAmbienceStrength
        )
        if (resolved != state.spatialSoundstagePreset) {
            scope.launch { preferencesRepository.setSpatialSoundstagePreset(resolved) }
        }
    }

    fun setAlbumTags(albumKey: String, tags: List<String>) {
        scope.launch { preferencesRepository.setAlbumTags(albumKey, tags) }
    }

    fun toggleEqCompareBypass() {
        val next = !_eqCompareBypassActive.value
        _eqCompareBypassActive.value = next
        audioEffectManager.setCompareBypassActive(next)
        _abLoudnessMatchDb.value = audioEffectManager.getAbLoudnessMatchDb()
    }

    fun clearEqCompareBypass() {
        if (_eqCompareBypassActive.value) {
            _eqCompareBypassActive.value = false
            audioEffectManager.setCompareBypassActive(false)
        }
    }

    fun setSelectedAlbumMoodTag(tag: String?) {
        _selectedAlbumMoodTag.value = tag?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun clearHistoryTimeline() {
        scope.launch {
            val snapshot = preferencesRepository.clearHistoryTimestamps()
            if (snapshot.isNotEmpty()) {
                emitEvent(
                    UiEvent.ShowMessage(
                        message = "Cleared listening timeline (${snapshot.size} entries).",
                        actionLabel = "Undo",
                        onAction = {
                            scope.launch {
                                preferencesRepository.restoreHistoryTimestamps(snapshot)
                                emitEvent(UiEvent.ShowMessage("Restored listening timeline."))
                            }
                        }
                    )
                )
            } else {
                emitEvent(UiEvent.ShowMessage("Listening timeline is already empty."))
            }
        }
    }

    fun inspectLibraryBackupJson(sourceUri: Uri) {
        _backupPreviewState.value = BackupPreviewState.Inspecting
        scope.launch {
            libraryRepository.inspectLibraryBackupJson(sourceUri)
                .onSuccess { summary ->
                    _backupPreviewState.value = BackupPreviewState.Ready(
                        uriString = sourceUri.toString(),
                        summary = summary
                    )
                }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "BackupPreview",
                        message = err.localizedMessage ?: "Could not inspect backup file.",
                        throwable = err
                    )
                    _backupPreviewState.value = BackupPreviewState.Error(
                        err.localizedMessage ?: "Selected file is not a valid SonicBloom backup."
                    )
                }
        }
    }

    fun confirmPendingBackupRestore() {
        val current = _backupPreviewState.value
        if (current is BackupPreviewState.Ready) {
            _backupPreviewState.value = BackupPreviewState.Idle
            onRestoreBackupConfirmed(Uri.parse(current.uriString))
        }
    }

    fun dismissBackupPreview() {
        _backupPreviewState.value = BackupPreviewState.Idle
    }
}
