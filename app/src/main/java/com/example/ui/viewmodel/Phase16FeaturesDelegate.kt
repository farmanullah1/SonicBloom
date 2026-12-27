package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Color
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.local.PreferencesRepository
import com.example.data.model.AlbumTrimConfig
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.RouteErgonomicsProfile
import com.example.data.model.collectionThemeKeyForAlbum
import com.example.data.repository.MusicLibraryRepository
import com.example.playback.AudioEffectManager
import com.example.playback.PlaybackController
import com.example.ui.util.FilenameTagSuggestion
import com.example.ui.util.LyricQuoteCardRenderer
import com.example.ui.util.PlaylistHygieneHelper
import com.example.ui.util.PlaylistSmartSortMode
import com.example.ui.util.TagCasingField
import com.example.ui.util.TagCasingGroup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Modular delegate for album intro/outro trims, per-route headphone ergonomics memory,
 * fine A-B loop nudging, library hygiene batch fixes, playlist deduplication/smart sort,
 * and offline lyric quote PNG card sharing.
 */
internal class Phase16FeaturesDelegate(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val playbackController: PlaybackController,
    private val audioEffectManager: AudioEffectManager,
    private val libraryStateProvider: () -> LibraryUiState,
    private val emitMessage: (String) -> Unit
) {
    private var lastAppliedIntroTrackId: String? = null
    private var lastAppliedOutroTrackId: String? = null
    private var lastObservedRoute: AudioOutputRoute? = null

    fun setAlbumTrim(albumKey: String, config: AlbumTrimConfig) {
        val clean = config.sanitized()
        scope.launch {
            preferencesRepository.setAlbumTrim(albumKey, clean)
            emitMessage(
                if (clean.isDefault) "Cleared album intro/outro trim."
                else "Trim saved (${clean.skipIntroMs / 1000}s intro / ${clean.skipOutroMs / 1000}s outro)."
            )
        }
    }

    /**
     * Enforces per-album skip-intro and skip-outro trims during active playback.
     */
    fun checkAlbumTrimDuringPlayback(track: AudioTrack?, positionMs: Long, durationMs: Long, isPlaying: Boolean) {
        if (track == null || !isPlaying || durationMs <= 0L) return
        val key = collectionThemeKeyForAlbum(track.album, track.artist)
        val trim = libraryStateProvider().albumTrims[key] ?: return
        if (trim.isDefault) return

        if (trim.skipIntroMs > 0L && lastAppliedIntroTrackId != track.id && positionMs < 1_500L) {
            val target = trim.skipIntroMs.coerceAtMost((durationMs - 2_000L).coerceAtLeast(0L))
            if (target > positionMs + 250L) {
                lastAppliedIntroTrackId = track.id
                playbackController.seekTo(target)
            }
        }
        if (trim.skipOutroMs > 0L && lastAppliedOutroTrackId != track.id) {
            val cutoff = (durationMs - trim.skipOutroMs).coerceAtLeast(trim.skipIntroMs + 2_000L)
            if (durationMs > cutoff && positionMs >= cutoff) {
                lastAppliedOutroTrackId = track.id
                playbackController.skipNext()
            }
        }
    }

    fun onTrackChangedForTrim(trackId: String?) {
        if (trackId != lastAppliedIntroTrackId) lastAppliedIntroTrackId = null
        if (trackId != lastAppliedOutroTrackId) lastAppliedOutroTrackId = null
    }

    fun saveErgonomicsForActiveRoute(
        crossfeedEnabled: Boolean,
        crossfeedStrength: Float,
        nightCompressorEnabled: Boolean
    ) {
        val route = audioEffectManager.state.value.activeOutputRoute
        val profile = RouteErgonomicsProfile(
            crossfeedEnabled = crossfeedEnabled,
            crossfeedStrength = crossfeedStrength,
            nightCompressorEnabled = nightCompressorEnabled
        ).sanitized()
        scope.launch {
            preferencesRepository.setRouteErgonomicsProfile(route.name, profile)
        }
    }

    fun onOutputRouteChanged(route: AudioOutputRoute) {
        if (lastObservedRoute == null) {
            lastObservedRoute = route
            return
        }
        if (lastObservedRoute == route) return
        lastObservedRoute = route
        val profile = libraryStateProvider().routeErgonomicsProfiles[route.name] ?: return
        audioEffectManager.setCrossfeed(profile.crossfeedEnabled, profile.crossfeedStrength)
        audioEffectManager.setNightCompressorEnabled(profile.nightCompressorEnabled)
        scope.launch {
            preferencesRepository.setCrossfeedEnabled(profile.crossfeedEnabled)
            preferencesRepository.setCrossfeedStrength(profile.crossfeedStrength)
            preferencesRepository.setNightCompressorEnabled(profile.nightCompressorEnabled)
        }
        emitMessage("Restored ergonomics for ${route.displayName}.")
    }

    fun nudgeAbLoopStart(deltaMs: Long) = playbackController.nudgeAbLoopStart(deltaMs)
    fun nudgeAbLoopEnd(deltaMs: Long) = playbackController.nudgeAbLoopEnd(deltaMs)

    fun applyFilenameTagSuggestions(suggestions: List<FilenameTagSuggestion>) {
        if (suggestions.isEmpty()) return
        scope.launch {
            var count = 0
            withContext(Dispatchers.IO) {
                suggestions.forEach { s ->
                    runCatching {
                        libraryRepository.saveTrackMetadataOverride(
                            trackId = s.track.id,
                            title = s.suggestedTitle,
                            artist = s.suggestedArtist.ifBlank { s.track.artist },
                            album = s.track.album,
                            genre = s.track.genre,
                            year = s.track.year
                        )
                        count++
                    }
                }
            }
            emitMessage("Applied filename tags to $count track(s).")
        }
    }

    fun applyCasingGroups(groups: List<TagCasingGroup>) {
        if (groups.isEmpty()) return
        scope.launch {
            var count = 0
            withContext(Dispatchers.IO) {
                groups.forEach { group ->
                    group.affectedTracks.forEach { track ->
                        val nextArtist = if (group.field == TagCasingField.ARTIST) group.canonicalValue else track.artist
                        val nextAlbum = if (group.field == TagCasingField.ALBUM) group.canonicalValue else track.album
                        runCatching {
                            libraryRepository.saveTrackMetadataOverride(
                                trackId = track.id,
                                title = track.title,
                                artist = nextArtist,
                                album = nextAlbum,
                                genre = track.genre,
                                year = track.year
                            )
                            count++
                        }
                    }
                }
            }
            emitMessage("Normalized casing across $count track(s).")
        }
    }

    fun deduplicatePlaylist(playlistId: Long, tracks: List<AudioTrack>) {
        val unique = PlaylistHygieneHelper.uniqueTracks(tracks)
        val removed = tracks.size - unique.size
        if (removed <= 0) {
            emitMessage("No duplicate tracks in this playlist.")
            return
        }
        scope.launch {
            val snapshot = unique.mapIndexed { index, track ->
                PlaylistTrackCrossRef(
                    playlistId = playlistId,
                    trackId = track.id,
                    position = index
                )
            }
            libraryRepository.restorePlaylistTracksSnapshot(playlistId, snapshot)
            emitMessage("Removed $removed duplicate track(s).")
        }
    }

    fun smartSortPlaylist(playlistId: Long, tracks: List<AudioTrack>, mode: PlaylistSmartSortMode) {
        if (tracks.size <= 1) return
        val sorted = PlaylistHygieneHelper.smartSort(tracks, mode)
        scope.launch {
            libraryRepository.reorderPlaylistTracks(playlistId, sorted.map { it.id })
            emitMessage("Sorted playlist by ${mode.label}.")
        }
    }

    fun shareLyricQuoteCard(
        quoteText: String,
        trackTitle: String,
        artistName: String,
        accentColorInt: Int = Color.rgb(255, 128, 96)
    ) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                LyricQuoteCardRenderer.shareQuoteCard(
                    context = appContext,
                    quoteText = quoteText,
                    trackTitle = trackTitle,
                    artistName = artistName,
                    accentColorInt = accentColorInt
                )
            }
            result.onFailure { emitMessage(it.message ?: "Unable to share lyric card.") }
        }
    }
}
