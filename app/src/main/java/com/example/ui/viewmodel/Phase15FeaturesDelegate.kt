package com.example.ui.viewmodel

import android.content.Context
import androidx.core.net.toUri
import com.example.data.local.PreferencesRepository
import com.example.data.model.ListeningInsights
import com.example.data.model.SavedAbLoop
import com.example.data.model.TrackAnnotation
import com.example.data.model.TrackBookmark
import com.example.data.repository.MusicLibraryRepository
import com.example.playback.AudioEffectManager
import com.example.playback.PlaybackController
import com.example.ui.util.CueSheetSharer
import com.example.ui.util.ListeningAnalytics
import com.example.ui.util.ListeningRecapCardRenderer
import com.example.ui.util.MissingCoverGroup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Modular delegate handling headphone ergonomics DSP toggles, named A-B loops,
 * bookmark notes, `.cue` export sharing, missing-cover batch assignment, and
 * Listening Recap PNG card sharing.
 */
internal class Phase15FeaturesDelegate(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val playbackController: PlaybackController,
    private val audioEffectManager: AudioEffectManager,
    private val emitMessage: (String) -> Unit
) {
    fun setCrossfeedEnabled(enabled: Boolean, currentStrength: Float) {
        audioEffectManager.setCrossfeed(enabled, currentStrength)
        scope.launch { preferencesRepository.setCrossfeedEnabled(enabled) }
    }

    fun setCrossfeedStrength(strength: Float) {
        val safe = strength.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.35f
        audioEffectManager.setCrossfeed(true, safe)
        scope.launch { preferencesRepository.setCrossfeedStrength(safe) }
    }

    fun setNightCompressorEnabled(enabled: Boolean) {
        audioEffectManager.setNightCompressorEnabled(enabled)
        scope.launch { preferencesRepository.setNightCompressorEnabled(enabled) }
    }

    fun saveActiveAbLoop(trackId: String, label: String, startMs: Long, endMs: Long) {
        if (trackId.isBlank() || endMs <= startMs) return
        val loop = SavedAbLoop(
            id = "${startMs}_${endMs}_${System.currentTimeMillis()}",
            label = label.trim().ifBlank { "Loop" },
            startMs = startMs,
            endMs = endMs
        ).sanitized()
        scope.launch {
            preferencesRepository.saveAbLoop(trackId, loop)
            emitMessage("Saved loop \"${loop.label}\".")
        }
    }

    fun applySavedAbLoop(loop: SavedAbLoop) {
        playbackController.seekTo(loop.startMs)
        playbackController.setAbLoopRange(loop.startMs, loop.endMs)
        emitMessage("Looping \"${loop.label}\".")
    }

    fun deleteSavedAbLoop(trackId: String, loopId: String) {
        scope.launch {
            preferencesRepository.deleteAbLoop(trackId, loopId)
            emitMessage("Removed saved loop.")
        }
    }

    fun saveBookmarkNote(trackId: String, positionMs: Long, note: String?) {
        scope.launch {
            preferencesRepository.setBookmarkNote(trackId, positionMs, note)
            emitMessage(if (note.isNullOrBlank()) "Note cleared." else "Chapter note saved.")
        }
    }

    fun exportCueSheetForTrack(
        trackTitle: String,
        bookmarks: List<TrackBookmark>,
        notesByKey: Map<String, String>
    ) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                CueSheetSharer.shareCueSheet(appContext, trackTitle, bookmarks, notesByKey)
            }
            result.onFailure { emitMessage(it.message ?: "Unable to export .cue file.") }
        }
    }

    fun applyMatchedCoverGroups(groups: List<MissingCoverGroup>) {
        val actionable = groups.filter { it.suggestedArtUri != null }
        if (actionable.isEmpty()) return
        scope.launch {
            var updatedCount = 0
            withContext(Dispatchers.IO) {
                actionable.forEach { group ->
                    val artUri = group.suggestedArtUri ?: return@forEach
                    runCatching {
                        val result = libraryRepository.saveCustomArtworkFromPicker(
                            tracks = group.tracksMissingArt,
                            sourceUri = artUri.toUri()
                        )
                        if (result.isSuccess) {
                            updatedCount += group.tracksMissingArt.size
                        }
                    }
                }
            }
            emitMessage(
                if (updatedCount > 0) "Assigned cover art to $updatedCount track(s)."
                else "No compatible sibling artwork could be copied."
            )
        }
    }

    fun shareListeningRecapCard(
        insights: ListeningInsights,
        tracks: List<com.example.data.model.AudioTrack>,
        annotations: Map<String, TrackAnnotation>
    ) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val breakdown = ListeningAnalytics.computeLibraryBreakdown(tracks, annotations)
                ListeningRecapCardRenderer.shareRecapCard(appContext, insights, breakdown)
            }
            result.onFailure { emitMessage(it.message ?: "Unable to generate recap card.") }
        }
    }
}
