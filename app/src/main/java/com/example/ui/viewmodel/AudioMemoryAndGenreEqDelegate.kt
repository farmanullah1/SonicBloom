package com.example.ui.viewmodel

import com.example.data.local.PreferencesRepository
import com.example.data.model.AudioTrack
import com.example.data.model.TrackAudioMemory
import com.example.data.model.normalizeGenreKey
import com.example.playback.PlaybackController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Coordinates per-track playback/preamp memory, per-genre automatic EQ switching,
 * and active playlist context tracking for persistent Now Playing theme overrides.
 */
internal class AudioMemoryAndGenreEqDelegate(
    private val scope: CoroutineScope,
    private val preferencesRepository: PreferencesRepository,
    private val playbackController: PlaybackController,
    private val libraryStateProvider: () -> LibraryUiState,
    private val currentTrackProvider: () -> AudioTrack?,
    private val currentSpeedProvider: () -> Float,
    private val currentPitchProvider: () -> Float,
    private val currentPreampProvider: () -> Float,
    private val applyEqPreset: (String) -> Unit,
    private val emitEvent: suspend (UiEvent) -> Unit
) {
    private val _activePlaylistContextId = MutableStateFlow<Long?>(null)
    val activePlaylistContextId: StateFlow<Long?> = _activePlaylistContextId.asStateFlow()

    @Volatile
    private var lastHandledTrackId: String? = null

    @Volatile
    private var lastAutoAppliedGenrePreset: String? = null

    fun setActivePlaylistContext(playlistId: Long?) {
        _activePlaylistContextId.value = playlistId
    }

    fun setCollectionThemeOverridesEnabled(enabled: Boolean) {
        scope.launch { preferencesRepository.setCollectionThemeOverridesEnabled(enabled) }
    }

    fun setPerTrackAudioMemoryEnabled(enabled: Boolean) {
        scope.launch { preferencesRepository.setPerTrackAudioMemoryEnabled(enabled) }
    }

    fun setAutoSwitchGenreEqEnabled(enabled: Boolean) {
        scope.launch { preferencesRepository.setAutoSwitchGenreEqEnabled(enabled) }
    }

    fun setGenreEqBinding(genre: String, presetName: String?) {
        scope.launch {
            preferencesRepository.setGenreEqBinding(genre, presetName)
            val clean = presetName?.trim()?.takeIf { it.isNotEmpty() }
            if (clean != null) {
                emitEvent(UiEvent.ShowMessage("Bound $genre EQ to $clean"))
            } else {
                emitEvent(UiEvent.ShowMessage("Cleared $genre EQ binding"))
            }
        }
    }

    fun recordSpeedChange(speed: Float) {
        persistCurrentTrackMemory(speed = speed)
    }

    fun recordPitchChange(pitch: Float) {
        persistCurrentTrackMemory(pitch = pitch)
    }

    fun recordPreampChange(preampGainDb: Float) {
        persistCurrentTrackMemory(preampGainDb = preampGainDb)
    }

    fun clearMemoryForCurrentTrack() {
        val track = currentTrackProvider() ?: return
        scope.launch {
            preferencesRepository.clearTrackAudioMemory(track.id)
            playbackController.setPlaybackSpeed(1.0f)
            playbackController.setPlaybackPitch(1.0f)
            playbackController.setPreampGainDb(0.0f)
            emitEvent(UiEvent.ShowMessage("Reset saved audio memory for ${track.title}"))
        }
    }

    private fun persistCurrentTrackMemory(
        speed: Float = currentSpeedProvider(),
        pitch: Float = currentPitchProvider(),
        preampGainDb: Float = currentPreampProvider()
    ) {
        val state = libraryStateProvider()
        if (!state.perTrackAudioMemoryEnabled) return
        val trackId = currentTrackProvider()?.id ?: return
        val memory = TrackAudioMemory(speed = speed, pitch = pitch, preampGainDb = preampGainDb).sanitized()
        scope.launch {
            preferencesRepository.saveTrackAudioMemory(trackId, memory)
        }
    }

    /** Called whenever the playing track ID changes to restore per-track memory and genre EQ. */
    fun onActiveTrackChanged(track: AudioTrack?) {
        if (track == null || track.id == lastHandledTrackId) return
        lastHandledTrackId = track.id
        val state = libraryStateProvider()

        if (state.perTrackAudioMemoryEnabled) {
            val saved = state.perTrackAudioMemory[track.id]
            if (saved != null) {
                playbackController.setPlaybackSpeed(saved.speed)
                playbackController.setPlaybackPitch(saved.pitch)
                playbackController.setPreampGainDb(saved.preampGainDb)
            }
        }

        if (state.autoSwitchGenreEqEnabled) {
            val genreKey = normalizeGenreKey(track.genre)
            val boundPreset = if (genreKey.isNotEmpty()) state.genreEqBindings[genreKey] else null
            if (!boundPreset.isNullOrBlank() && !boundPreset.equals(lastAutoAppliedGenrePreset, ignoreCase = true)) {
                lastAutoAppliedGenrePreset = boundPreset
                applyEqPreset(boundPreset)
            }
        }
    }
}
