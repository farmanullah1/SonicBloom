package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.PlayerPreferences
import com.example.data.local.SonicBloomDao
import com.example.data.model.AudioTrack
import com.example.data.model.BackupExportBaseline
import com.example.data.model.BackupPreviewSummary
import com.example.data.model.PlaylistInfo
import com.example.data.model.Phase25BackupCustomizations
import com.example.data.model.Phase26StudioConfig
import com.example.data.model.PlaylistPlaybackOverride
import com.example.data.model.SavedAbLoop
import com.example.data.model.ThemePresetBundle
import com.example.data.model.TrackAudioMemory
import com.example.ui.util.BackupRestoreSummary
import kotlinx.coroutines.flow.Flow

data class BackupPreferenceHooks(
    val snapshotProvider: (suspend () -> PlayerPreferences)? = null,
    val restoreStudio: (suspend (
        customThemePresets: List<ThemePresetBundle>,
        genreEqBindings: Map<String, String>,
        perTrackAudioMemory: Map<String, TrackAudioMemory>,
        collectionThemeOverrides: Map<String, String>,
        savedAbLoops: Map<String, List<SavedAbLoop>>,
        bookmarkNotes: Map<String, String>
    ) -> Unit)? = null,
    val restorePhase18: (suspend (
        playlistOverrides: Map<Long, PlaylistPlaybackOverride>,
        trackLinerNotes: Map<String, String>,
        pinnedPlaylistIds: Set<Long>
    ) -> Unit)? = null,
    val restorePhase22: (suspend (
        crossfadeCurvePreset: String?,
        fadeOnPauseEnabled: Boolean?,
        tubeWarmthStrength: Float?,
        roomAmbienceStrength: Float?,
        albumTags: Map<String, List<String>>,
        historyTimestamps: Map<String, Long>,
        silenceAwareTransitionsEnabled: Boolean?
    ) -> Unit)? = null,
    val restorePhase23: (suspend (
        loudnessMatchedEqAb: Boolean?,
        subBassMonoCutoffHz: Int?,
        spatialSoundstagePreset: String?
    ) -> Unit)? = null,
    val restorePhase24: (suspend (
        tiltEqDb: Float?,
        volumeCapDb: Float?,
        stereoSwapChannels: Boolean?,
        phaseInvertEnabled: Boolean?,
        eqSnapshotSlotA: String?,
        eqSnapshotSlotB: String?,
        radioMoodLock: String?,
        radioSkippedArtists: List<String>
    ) -> Unit)? = null,
    val restorePhase25: (suspend (Phase25BackupCustomizations?) -> Unit)? = null,
    val restorePhase26: (suspend (Phase26StudioConfig?) -> Unit)? = null,
    val onBackupExported: (suspend (Long) -> Unit)? = null,
    val onBackupBaselineExported: (suspend (BackupExportBaseline) -> Unit)? = null
)

internal class LibraryBackupCoordinator(
    context: Context,
    dao: SonicBloomDao,
    runInTransaction: suspend (suspend () -> BackupRestoreSummary) -> BackupRestoreSummary,
    playlistsProvider: () -> Flow<List<PlaylistInfo>>,
    allTracksProvider: () -> Flow<List<AudioTrack>>,
    createPlaylist: suspend (String) -> Long,
    addTracksToPlaylist: suspend (Long, List<String>) -> Unit,
    hooks: BackupPreferenceHooks
) {
    private val manager = LibraryBackupManager(
        context = context,
        dao = dao,
        runInTransaction = runInTransaction,
        playlistsProvider = playlistsProvider,
        allTracksProvider = allTracksProvider,
        createPlaylist = createPlaylist,
        addTracksToPlaylist = addTracksToPlaylist,
        studioPreferencesSnapshotProvider = hooks.snapshotProvider,
        restoreStudioPreferences = hooks.restoreStudio,
        restorePhase18Preferences = hooks.restorePhase18,
        restorePhase22Preferences = hooks.restorePhase22,
        restorePhase23Preferences = hooks.restorePhase23,
        restorePhase24Preferences = hooks.restorePhase24,
        restorePhase25Preferences = hooks.restorePhase25,
        restorePhase26Preferences = hooks.restorePhase26,
        onBackupExported = hooks.onBackupExported,
        onBackupBaselineExported = hooks.onBackupBaselineExported
    )

    suspend fun exportPlaylistToM3u(targetUri: Uri, playlistName: String, tracks: List<AudioTrack>): Result<Int> =
        manager.exportPlaylistToM3u(targetUri, playlistName, tracks)

    suspend fun importPlaylistFromM3u(sourceUri: Uri, fallbackName: String): Result<M3uImportOutcome> =
        manager.importPlaylistFromM3u(sourceUri, fallbackName)

    suspend fun exportLibraryBackupJson(targetUri: Uri): Result<Int> =
        manager.exportLibraryBackupJson(targetUri)

    suspend fun inspectLibraryBackupJson(sourceUri: Uri): Result<BackupPreviewSummary> =
        manager.inspectLibraryBackupJson(sourceUri)

    suspend fun importLibraryBackupJson(sourceUri: Uri): Result<BackupRestoreSummary> =
        manager.importLibraryBackupJson(sourceUri)
}
