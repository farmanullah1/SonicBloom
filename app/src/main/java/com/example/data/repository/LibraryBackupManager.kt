package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import com.example.data.local.CustomEqPresetEntity
import com.example.data.local.CustomSmartPlaylistEntity
import com.example.data.local.DailyListeningStatEntity
import com.example.data.local.DeviceEqProfileEntity
import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.Phase25PreferencesHelper
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.SonicBloomDao
import com.example.data.local.TrackAnnotationEntity
import com.example.data.local.TrackBookmarkEntity
import com.example.data.local.TrackLyricsEntity
import com.example.data.local.TrackMetadataOverrideEntity
import com.example.data.model.AudioTrack
import com.example.data.model.BackupExportBaseline
import com.example.data.model.BackupPreviewSummary
import com.example.data.model.Phase25BackupCustomizations
import com.example.data.model.Phase26StudioConfig
import com.example.data.model.PlaylistInfo
import com.example.ui.util.BackupRestoreSummary
import com.example.ui.util.LibraryBackupCodec
import com.example.ui.util.M3uPlaylistCodec
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

internal class LibraryBackupManager(
    private val context: Context,
    private val dao: SonicBloomDao,
    private val runInTransaction: suspend (suspend () -> BackupRestoreSummary) -> BackupRestoreSummary,
    private val playlistsProvider: () -> Flow<List<PlaylistInfo>>,
    private val allTracksProvider: () -> Flow<List<AudioTrack>>,
    private val createPlaylist: suspend (String) -> Long,
    private val addTracksToPlaylist: suspend (Long, List<String>) -> Unit,
    private val studioPreferencesSnapshotProvider: (suspend () -> com.example.data.local.PlayerPreferences)? = null,
    private val restoreStudioPreferences: (suspend (
        customThemePresets: List<com.example.data.model.ThemePresetBundle>,
        genreEqBindings: Map<String, String>,
        perTrackAudioMemory: Map<String, com.example.data.model.TrackAudioMemory>,
        collectionThemeOverrides: Map<String, String>,
        savedAbLoops: Map<String, List<com.example.data.model.SavedAbLoop>>,
        bookmarkNotes: Map<String, String>
    ) -> Unit)? = null,
    private val restorePhase18Preferences: (suspend (
        playlistOverrides: Map<Long, com.example.data.model.PlaylistPlaybackOverride>,
        trackLinerNotes: Map<String, String>,
        pinnedPlaylistIds: Set<Long>
    ) -> Unit)? = null,
    private val restorePhase22Preferences: (suspend (
        crossfadeCurvePreset: String?,
        fadeOnPauseEnabled: Boolean?,
        tubeWarmthStrength: Float?,
        roomAmbienceStrength: Float?,
        albumTags: Map<String, List<String>>,
        historyTimestamps: Map<String, Long>,
        silenceAwareTransitionsEnabled: Boolean?
    ) -> Unit)? = null,
    private val restorePhase23Preferences: (suspend (
        loudnessMatchedEqAb: Boolean?,
        subBassMonoCutoffHz: Int?,
        spatialSoundstagePreset: String?
    ) -> Unit)? = null,
    private val restorePhase24Preferences: (suspend (
        tiltEqDb: Float?,
        volumeCapDb: Float?,
        stereoSwapChannels: Boolean?,
        phaseInvertEnabled: Boolean?,
        eqSnapshotSlotA: String?,
        eqSnapshotSlotB: String?,
        radioMoodLock: String?,
        radioSkippedArtists: List<String>
    ) -> Unit)? = null,
    private val restorePhase25Preferences: (suspend (Phase25BackupCustomizations?) -> Unit)? = null,
    private val restorePhase26Preferences: (suspend (Phase26StudioConfig?) -> Unit)? = null,
    private val onBackupExported: (suspend (Long) -> Unit)? = null,
    private val onBackupBaselineExported: (suspend (BackupExportBaseline) -> Unit)? = null
) {
    suspend fun exportPlaylistToM3u(
        targetUri: Uri,
        playlistName: String,
        tracks: List<AudioTrack>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val content = M3uPlaylistCodec.encode(playlistName, tracks)
            context.contentResolver.openOutputStream(targetUri)?.bufferedWriter()?.use { writer ->
                writer.write(content)
            } ?: error("Unable to open destination file for export.")
            tracks.size
        }
    }

    suspend fun importPlaylistFromM3u(
        sourceUri: Uri,
        fallbackName: String
    ): Result<M3uImportOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
                ?.takeIf { it.isNotBlank() }
                ?: error("Selected M3U playlist is empty or unreadable.")
            val document = M3uPlaylistCodec.parse(raw)
            val currentLibrary = allTracksProvider().first()
            val match = M3uPlaylistCodec.matchDocument(document, currentLibrary)
            if (match.matchedTrackIds.isEmpty()) {
                return@runCatching M3uImportOutcome(
                    playlistId = null,
                    playlistName = document.playlistName ?: fallbackName,
                    matchedCount = 0,
                    skippedCount = match.skippedCount
                )
            }

            val baseName = (document.playlistName ?: fallbackName).trim().ifBlank { "Imported M3U" }
            val existingNames = playlistsProvider().first().map { it.name.trim().lowercase() }.toSet()
            var candidateName = baseName
            var suffix = 2
            while (existingNames.contains(candidateName.lowercase())) {
                candidateName = "$baseName ($suffix)"
                suffix++
            }
            val newId = createPlaylist(candidateName)
            addTracksToPlaylist(newId, match.matchedTrackIds)
            M3uImportOutcome(
                playlistId = newId,
                playlistName = candidateName,
                matchedCount = match.matchedTrackIds.size,
                skippedCount = match.skippedCount
            )
        }
    }

    suspend fun exportLibraryBackupJson(targetUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val favs = dao.observeFavorites().first()
            val playlistEntities = dao.observePlaylists().first()
            val refs = dao.observeAllPlaylistTracks().first().groupBy { it.playlistId }
            val playlistPairs = playlistEntities.map { pl ->
                pl.name to refs[pl.id].orEmpty().sortedBy { it.position }.map { it.trackId }
            }
            val history = dao.observePlayHistory().first()
            val bookmarks = dao.getAllBookmarksSnapshot()
            val overrides = dao.observeMetadataOverrides().first()
            val lyrics = dao.getAllLyricsSnapshot()
            val eqPresets = dao.observeCustomEqPresets().first()
            val annotations = dao.getAllTrackAnnotationsSnapshot()
            val smartPlaylists = dao.getAllCustomSmartPlaylistsSnapshot()
            val dailyStats = dao.getAllDailyListeningStatsSnapshot()
            val deviceProfiles = dao.getAllDeviceEqProfilesSnapshot()

            val studioPrefs = studioPreferencesSnapshotProvider?.invoke()
            val snapshot = LibraryBackupCodec.buildSnapshot(
                favorites = favs,
                playlists = playlistPairs,
                playHistory = history,
                bookmarks = bookmarks,
                overrides = overrides,
                lyrics = lyrics,
                eqPresets = eqPresets,
                annotations = annotations,
                smartPlaylists = smartPlaylists,
                dailyStats = dailyStats,
                deviceProfiles = deviceProfiles,
                customThemePresets = studioPrefs?.customThemePresets.orEmpty(),
                genreEqBindings = studioPrefs?.genreEqBindings.orEmpty(),
                perTrackAudioMemory = studioPrefs?.perTrackAudioMemory.orEmpty(),
                collectionThemeOverrides = studioPrefs?.collectionThemeOverrides.orEmpty(),
                savedAbLoops = studioPrefs?.savedAbLoops.orEmpty(),
                bookmarkNotes = studioPrefs?.bookmarkNotes.orEmpty(),
                playlistOverrides = studioPrefs?.playlistOverrides.orEmpty(),
                trackLinerNotes = studioPrefs?.trackLinerNotes.orEmpty(),
                pinnedPlaylistIds = studioPrefs?.pinnedPlaylistIds.orEmpty(),
                crossfadeCurvePreset = studioPrefs?.crossfadeCurvePreset?.name,
                fadeOnPauseEnabled = studioPrefs?.fadeOnPauseEnabled,
                tubeWarmthStrength = studioPrefs?.tubeWarmthStrength,
                roomAmbienceStrength = studioPrefs?.roomAmbienceStrength,
                albumTags = studioPrefs?.albumTags.orEmpty(),
                historyTimestamps = studioPrefs?.historyTimestamps.orEmpty(),
                silenceAwareTransitionsEnabled = studioPrefs?.silenceAwareTransitionsEnabled,
                loudnessMatchedEqAb = studioPrefs?.loudnessMatchedEqAb,
                subBassMonoCutoffHz = studioPrefs?.subBassMonoCutoffHz,
                spatialSoundstagePreset = studioPrefs?.spatialSoundstagePreset?.name,
                tiltEqDb = studioPrefs?.tiltEqDb,
                volumeCapDb = studioPrefs?.volumeCapDb,
                stereoSwapChannels = studioPrefs?.stereoSwapChannels,
                phaseInvertEnabled = studioPrefs?.phaseInvertEnabled,
                eqSnapshotSlotA = studioPrefs?.eqSnapshotSlotA?.let { Json.encodeToString(it.sanitized()) },
                eqSnapshotSlotB = studioPrefs?.eqSnapshotSlotB?.let { Json.encodeToString(it.sanitized()) },
                radioMoodLock = studioPrefs?.radioMoodLock,
                radioSkippedArtists = studioPrefs?.radioSkippedArtists?.toList()?.sorted().orEmpty(),
                phase25Customizations = studioPrefs?.let { Phase25PreferencesHelper.toBackupPayload(it) },
                phase26Customizations = studioPrefs?.studioExt
            )
            val encoded = LibraryBackupCodec.encode(snapshot)
            context.contentResolver.openOutputStream(targetUri)?.bufferedWriter()?.use { writer ->
                writer.write(encoded)
            } ?: error("Unable to open backup destination.")
            val exportTs = System.currentTimeMillis()
            onBackupExported?.invoke(exportTs)
            onBackupBaselineExported?.invoke(
                BackupExportBaseline(
                    timestampMs = exportTs,
                    favoriteCount = favs.size,
                    playlistCount = playlistPairs.size,
                    overrideCount = overrides.size,
                    annotationCount = annotations.size,
                    smartPlaylistCount = smartPlaylists.size,
                    albumTagCount = studioPrefs?.albumTags?.size ?: 0,
                    themePresetCount = studioPrefs?.customThemePresets?.size ?: 0,
                    audioMemoryCount = studioPrefs?.perTrackAudioMemory?.size ?: 0
                )
            )
            playlistPairs.size + favs.size + bookmarks.size + overrides.size + annotations.size +
                smartPlaylists.size + (studioPrefs?.customThemePresets?.size ?: 0) +
                (studioPrefs?.perTrackAudioMemory?.size ?: 0) + (studioPrefs?.genreEqBindings?.size ?: 0) +
                (studioPrefs?.playlistOverrides?.size ?: 0) + (studioPrefs?.trackLinerNotes?.size ?: 0)
        }
    }

    suspend fun inspectLibraryBackupJson(sourceUri: Uri): Result<BackupPreviewSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
                ?.takeIf { it.isNotBlank() }
                ?: error("Backup file is empty or unreadable.")
            val backup = LibraryBackupCodec.decode(raw).getOrThrow()
            LibraryBackupCodec.buildPreviewSummary(backup)
        }
    }

    suspend fun importLibraryBackupJson(sourceUri: Uri): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
                ?.takeIf { it.isNotBlank() }
                ?: error("Backup file is empty or unreadable.")
            val backup = LibraryBackupCodec.decode(raw).getOrThrow()

            runInTransaction {
                backup.favoriteTrackIds.forEach { trackId ->
                    dao.insertFavorite(FavoriteTrackEntity(trackId = trackId))
                }
                val existingPlaylistNames = dao.observePlaylists().first().map { it.name.trim().lowercase() }.toMutableSet()
                var importedPlaylists = 0
                backup.playlists.forEach { entry ->
                    val base = entry.name.trim().ifBlank { "Restored Playlist" }
                    var finalName = base
                    var suffix = 2
                    while (existingPlaylistNames.contains(finalName.lowercase())) {
                        finalName = "$base ($suffix)"
                        suffix++
                    }
                    existingPlaylistNames.add(finalName.lowercase())
                    val pid = dao.insertPlaylist(PlaylistEntity(name = finalName))
                    addTracksToPlaylist(pid, entry.trackIds)
                    importedPlaylists++
                }
                backup.playHistory.forEach { h ->
                    val current = dao.getPlayHistoryForTrack(h.trackId)
                    dao.upsertPlayHistory(
                        PlayHistoryEntity(
                            trackId = h.trackId,
                            playCount = maxOf(current?.playCount ?: 0, h.playCount),
                            lastPlayedAt = maxOf(current?.lastPlayedAt ?: 0L, h.lastPlayedAt)
                        )
                    )
                }
                val existingBookmarks = dao.getAllBookmarksSnapshot()
                    .map { Triple(it.trackId, it.positionMs, it.label.trim()) }
                    .toMutableSet()
                var importedBookmarks = 0
                backup.bookmarks.forEach { bm ->
                    val safeLabel = bm.label.trim().ifBlank { "Bookmark" }
                    val safePos = bm.positionMs.coerceAtLeast(0L)
                    val dedupeKey = Triple(bm.trackId, safePos, safeLabel)
                    if (existingBookmarks.add(dedupeKey)) {
                        dao.insertBookmark(
                            TrackBookmarkEntity(
                                trackId = bm.trackId,
                                positionMs = safePos,
                                label = safeLabel,
                                createdAt = bm.createdAt
                            )
                        )
                        importedBookmarks++
                    }
                }
                backup.metadataOverrides.forEach { ov ->
                    dao.upsertMetadataOverride(
                        TrackMetadataOverrideEntity(
                            trackId = ov.trackId,
                            title = ov.title,
                            artist = ov.artist,
                            album = ov.album,
                            genre = ov.genre,
                            year = ov.year,
                            customArtUri = sanitizeRestoredArtUri(ov.customArtUri)
                        )
                    )
                }
                backup.lyrics.forEach { lyr ->
                    dao.upsertLyrics(
                        TrackLyricsEntity(
                            trackId = lyr.trackId,
                            rawLyrics = lyr.rawLyrics,
                            sourceLabel = lyr.sourceLabel,
                            offsetMs = lyr.offsetMs
                        )
                    )
                }
                backup.customEqPresets.forEach { eq ->
                    dao.upsertCustomEqPreset(
                        CustomEqPresetEntity(
                            name = eq.name,
                            bandLevelsCsv = eq.bandLevelsCsv,
                            bassBoostStrength = eq.bassBoostStrength,
                            virtualizerStrength = eq.virtualizerStrength
                        )
                    )
                }
                backup.trackAnnotations.forEach { ann ->
                    dao.upsertTrackAnnotation(
                        TrackAnnotationEntity(
                            trackId = ann.trackId,
                            rating = ann.rating.coerceIn(0, 5),
                            moodTagsCsv = ann.moodTagsCsv,
                            resumePositionMs = ann.resumePositionMs.coerceAtLeast(0L)
                        )
                    )
                }
                val existingSmartNames = dao.getAllCustomSmartPlaylistsSnapshot()
                    .map { it.name.trim().lowercase() }
                    .toMutableSet()
                var importedSmartPlaylists = 0
                backup.customSmartPlaylists.forEach { sp ->
                    val base = sp.name.trim().ifBlank { "Smart Mix" }
                    var finalName = base
                    var suffix = 2
                    while (existingSmartNames.contains(finalName.lowercase())) {
                        finalName = "$base ($suffix)"
                        suffix++
                    }
                    existingSmartNames.add(finalName.lowercase())
                    dao.upsertCustomSmartPlaylist(
                        CustomSmartPlaylistEntity(
                            name = finalName,
                            rulesJson = sp.rulesJson,
                            createdAt = if (sp.createdAt > 0L) sp.createdAt else System.currentTimeMillis()
                        )
                    )
                    importedSmartPlaylists++
                }
                backup.dailyListeningStats.forEach { stat ->
                    val current = dao.getDailyListeningStat(stat.epochDay)
                    dao.upsertDailyListeningStat(
                        DailyListeningStatEntity(
                            epochDay = stat.epochDay,
                            playCount = maxOf(current?.playCount ?: 0, stat.playCount),
                            listeningMs = maxOf(current?.listeningMs ?: 0L, stat.listeningMs)
                        )
                    )
                }
                backup.deviceEqProfiles.forEach { prof ->
                    dao.upsertDeviceEqProfile(
                        DeviceEqProfileEntity(
                            routeType = prof.routeType,
                            dspBandLevelsCsv = prof.dspBandLevelsCsv,
                            preampDb = prof.preampDb,
                            stereoWidth = prof.stereoWidth,
                            bassBoostStrength = prof.bassBoostStrength,
                            virtualizerStrength = prof.virtualizerStrength,
                            monoDownmix = prof.monoDownmix
                        )
                    )
                }

                restoreStudioPreferences?.invoke(
                    backup.customThemePresets,
                    backup.genreEqBindings,
                    backup.perTrackAudioMemory,
                    backup.collectionThemeOverrides,
                    backup.savedAbLoops,
                    backup.bookmarkNotes
                )
                restorePhase18Preferences?.invoke(
                    backup.playlistOverrides,
                    backup.trackLinerNotes,
                    backup.pinnedPlaylistIds
                )
                restorePhase22Preferences?.invoke(
                    backup.crossfadeCurvePreset,
                    backup.fadeOnPauseEnabled,
                    backup.tubeWarmthStrength,
                    backup.roomAmbienceStrength,
                    backup.albumTags,
                    backup.historyTimestamps,
                    backup.silenceAwareTransitionsEnabled
                )
                restorePhase23Preferences?.invoke(
                    backup.loudnessMatchedEqAb,
                    backup.subBassMonoCutoffHz,
                    backup.spatialSoundstagePreset
                )
                restorePhase24Preferences?.invoke(
                    backup.tiltEqDb,
                    backup.volumeCapDb,
                    backup.stereoSwapChannels,
                    backup.phaseInvertEnabled,
                    backup.eqSnapshotSlotA,
                    backup.eqSnapshotSlotB,
                    backup.radioMoodLock,
                    backup.radioSkippedArtists
                )
                restorePhase25Preferences?.invoke(backup.phase25Customizations)
                restorePhase26Preferences?.invoke(backup.phase26Customizations)

                BackupRestoreSummary(
                    favoriteCount = backup.favoriteTrackIds.size,
                    playlistCount = importedPlaylists,
                    bookmarkCount = importedBookmarks,
                    overrideCount = backup.metadataOverrides.size,
                    lyricsCount = backup.lyrics.size,
                    annotationCount = backup.trackAnnotations.size,
                    smartPlaylistCount = importedSmartPlaylists,
                    themePresetCount = backup.customThemePresets.size,
                    audioMemoryCount = backup.perTrackAudioMemory.size,
                    genreBindingCount = backup.genreEqBindings.size
                )
            }
        }
    }

    private fun sanitizeRestoredArtUri(uriString: String?): String? {
        if (uriString.isNullOrBlank()) return null
        if (uriString.startsWith("/")) {
            return uriString.takeIf { File(it).exists() }
        }
        val uri = runCatching { uriString.toUri() }.getOrNull() ?: return null
        return if (uri.scheme == "file") {
            val path = uri.path
            if (path != null && File(path).exists()) uriString else null
        } else {
            uriString
        }
    }
}
