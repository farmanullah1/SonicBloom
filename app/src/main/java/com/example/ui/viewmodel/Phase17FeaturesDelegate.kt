package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import com.example.data.local.PreferencesRepository
import com.example.data.model.AudioTrack
import com.example.data.model.PlaylistInfo
import com.example.data.model.PlaylistPlaybackOverride
import com.example.data.model.SmartMixTemplate
import com.example.data.repository.MusicLibraryRepository
import com.example.playback.AudioEffectManager
import com.example.playback.PlaybackController
import com.example.ui.util.BulkM3uExporter
import com.example.ui.util.EqPresetJsonCodec
import com.example.ui.util.EqPresetJsonPayload
import com.example.ui.util.TitleCleanupSuggestion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Coordinates Phase 17 features: per-playlist playback overrides, track liner notes,
 * batch title cleanup, starter Smart Mix templates, bulk `.m3u8` ZIP export,
 * 10-band EQ JSON preset sharing/import, and clipping preamp auto-trim.
 */
internal class Phase17FeaturesDelegate(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val playbackController: PlaybackController,
    private val audioEffectManager: AudioEffectManager,
    private val libraryStateProvider: () -> LibraryUiState,
    private val currentPreampProvider: () -> Float,
    private val emitMessage: (String) -> Unit
) {
    fun setPlaylistOverride(playlistId: Long, override: PlaylistPlaybackOverride) {
        scope.launch {
            preferencesRepository.setPlaylistOverride(playlistId, override)
            val msg = if (override.isDefault) {
                "Reset playback override for playlist."
            } else {
                "Saved playlist playback override."
            }
            emitMessage(msg)
        }
    }

    fun applyPlaylistOverrideOnPlay(playlistId: Long) {
        val override = libraryStateProvider().playlistOverrides[playlistId] ?: return
        override.crossfadeSeconds?.let { seconds ->
            scope.launch { preferencesRepository.setCrossfadeSeconds(seconds) }
        }
        override.playbackSpeed?.let { speed ->
            playbackController.setPlaybackSpeed(speed)
        }
    }

    fun setTrackLinerNote(trackId: String, note: String) {
        scope.launch {
            preferencesRepository.setTrackLinerNote(trackId, note)
            emitMessage(if (note.isBlank()) "Cleared liner note." else "Saved liner note.")
        }
    }

    fun applyTitleCleanups(suggestions: List<TitleCleanupSuggestion>) {
        if (suggestions.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            var updated = 0
            suggestions.forEach { item ->
                val t = item.track
                libraryRepository.saveTrackMetadataOverride(
                    trackId = t.id,
                    title = item.cleanedTitle,
                    artist = t.artist,
                    album = t.album,
                    genre = t.genre,
                    year = t.year
                )
                updated++
            }
            emitMessage("Cleaned $updated track title(s).")
        }
    }

    fun createSmartMixFromTemplate(template: SmartMixTemplate) {
        scope.launch {
            libraryRepository.saveCustomSmartPlaylist(
                id = 0L,
                name = template.name,
                ruleSet = template.ruleSet
            )
            emitMessage("Created Smart Mix \"${template.name}\".")
        }
    }

    fun exportAllPlaylistsZip(
        playlists: List<PlaylistInfo>,
        tracksForPlaylist: (Long) -> List<AudioTrack>
    ) {
        scope.launch(Dispatchers.IO) {
            val payload = playlists.map { it to tracksForPlaylist(it.id) }
            val result = BulkM3uExporter.shareAllPlaylistsZip(appContext, payload)
            withContext(Dispatchers.Main) {
                result.onSuccess { count ->
                    emitMessage("Exported $count playlist(s) to .m3u8 ZIP.")
                }.onFailure { err ->
                    emitMessage(err.message ?: "No playlists ready to export.")
                }
            }
        }
    }

    fun shareCurrentEqPresetJson() {
        val eq = audioEffectManager.state.value
        val state = libraryStateProvider()
        val payload = EqPresetJsonPayload(
            name = eq.activePreset.ifBlank { "Custom Curve" },
            dspBandsMb = eq.dspBands.sortedBy { it.index }.map { it.levelMb },
            preampGainDb = currentPreampProvider(),
            bassBoostStrength = eq.bassBoostStrength,
            virtualizerStrength = eq.virtualizerStrength,
            stereoWidth = eq.stereoWidth,
            crossfeedEnabled = state.crossfeedEnabled,
            crossfeedStrength = state.crossfeedStrength,
            nightCompressorEnabled = state.nightCompressorEnabled
        )
        EqPresetJsonCodec.sharePresetJson(appContext, payload)
            .onFailure { emitMessage("Could not share EQ preset JSON.") }
    }

    fun importEqPresetJson(uri: Uri) {
        scope.launch(Dispatchers.IO) {
            val raw = runCatching {
                appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (raw.isNullOrBlank()) {
                emitMessage("Could not read EQ preset file.")
                return@launch
            }
            val parsed = EqPresetJsonCodec.decode(raw)
            parsed.onSuccess { payload ->
                withContext(Dispatchers.Main) {
                    audioEffectManager.setEnabled(true)
                    audioEffectManager.setDspBandLevels(payload.dspBandsMb, payload.name)
                    audioEffectManager.setBassBoost(payload.bassBoostStrength)
                    audioEffectManager.setVirtualizerStrength(payload.virtualizerStrength)
                    audioEffectManager.setStereoWidth(payload.stereoWidth)
                    audioEffectManager.setCrossfeed(payload.crossfeedEnabled, payload.crossfeedStrength)
                    audioEffectManager.setNightCompressorEnabled(payload.nightCompressorEnabled)
                    playbackController.setPreampGainDb(payload.preampGainDb)
                }
                preferencesRepository.setEqSettings(
                    enabled = true,
                    presetName = payload.name,
                    bassBoostStrength = payload.bassBoostStrength,
                    virtualizerStrength = payload.virtualizerStrength
                )
                preferencesRepository.setDspBandLevelsMb(payload.dspBandsMb)
                preferencesRepository.setStereoWidth(payload.stereoWidth)
                preferencesRepository.setCrossfeedEnabled(payload.crossfeedEnabled)
                preferencesRepository.setCrossfeedStrength(payload.crossfeedStrength)
                preferencesRepository.setNightCompressorEnabled(payload.nightCompressorEnabled)
                emitMessage("Imported EQ curve \"${payload.name}\".")
            }.onFailure { err ->
                emitMessage(err.message ?: "Invalid EQ preset JSON.")
            }
        }
    }

    fun autoTrimPreampForClipping(): Float {
        val current = currentPreampProvider()
        val trimmed = (current - 2.0f).coerceIn(-12.0f, 12.0f)
        playbackController.setPreampGainDb(trimmed)
        emitMessage(String.format(java.util.Locale.US, "Trimmed preamp to %+.1f dB to prevent clipping.", trimmed))
        return trimmed
    }

    fun togglePinnedPlaylist(playlistId: Long) {
        scope.launch {
            val isNowPinned = !libraryStateProvider().pinnedPlaylistIds.contains(playlistId)
            preferencesRepository.togglePinnedPlaylist(playlistId)
            emitMessage(if (isNowPinned) "Pinned playlist to top." else "Unpinned playlist.")
        }
    }
}
