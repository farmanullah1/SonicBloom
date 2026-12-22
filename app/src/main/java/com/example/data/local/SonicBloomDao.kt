package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SonicBloomDao {
    @Query("SELECT * FROM favorite_tracks ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(entity: FavoriteTrackEntity)

    @Query("DELETE FROM favorite_tracks WHERE trackId = :trackId")
    suspend fun deleteFavorite(trackId: String)

    @Query("SELECT * FROM play_history ORDER BY lastPlayedAt DESC")
    fun observePlayHistory(): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history WHERE trackId = :trackId LIMIT 1")
    suspend fun getPlayHistoryForTrack(trackId: String): PlayHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayHistory(entity: PlayHistoryEntity)

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT * FROM playlist_tracks ORDER BY position ASC, addedAt ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackCrossRef>>

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getMaxPlaylistPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistTrack(crossRef: PlaylistTrackCrossRef)

    @Query("UPDATE playlist_tracks SET position = :position WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun updatePlaylistTrackPosition(playlistId: Long, trackId: String, position: Int)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)

    @Query("SELECT * FROM imported_tracks ORDER BY addedAt DESC")
    fun observeImportedTracks(): Flow<List<ImportedTrackEntity>>

    @Query("SELECT * FROM imported_tracks ORDER BY addedAt DESC")
    suspend fun getAllImportedTracksSnapshot(): List<ImportedTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportedTrack(entity: ImportedTrackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportedTracks(entities: List<ImportedTrackEntity>)

    @Query("DELETE FROM imported_tracks WHERE id = :trackId")
    suspend fun deleteImportedTrack(trackId: String)

    @Query("DELETE FROM playlist_tracks WHERE trackId = :trackId")
    suspend fun removeTrackFromAllPlaylists(trackId: String)

    @Query("SELECT * FROM track_lyrics WHERE trackId = :trackId LIMIT 1")
    fun observeLyricsForTrack(trackId: String): Flow<TrackLyricsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(entity: TrackLyricsEntity)

    @Query("DELETE FROM track_lyrics WHERE trackId = :trackId")
    suspend fun deleteLyrics(trackId: String)

    @Query("SELECT * FROM track_metadata_overrides")
    fun observeMetadataOverrides(): Flow<List<TrackMetadataOverrideEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetadataOverride(entity: TrackMetadataOverrideEntity)

    @Query("DELETE FROM track_metadata_overrides WHERE trackId = :trackId")
    suspend fun deleteMetadataOverride(trackId: String)

    @Query("SELECT * FROM custom_eq_presets ORDER BY createdAt ASC")
    fun observeCustomEqPresets(): Flow<List<CustomEqPresetEntity>>

    @Query("SELECT * FROM custom_eq_presets WHERE name = :name LIMIT 1")
    suspend fun getCustomEqPreset(name: String): CustomEqPresetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomEqPreset(entity: CustomEqPresetEntity)

    @Query("DELETE FROM custom_eq_presets WHERE name = :name")
    suspend fun deleteCustomEqPreset(name: String)

    @Query("SELECT * FROM waveform_peaks")
    fun observeAllWaveformPeaks(): Flow<List<WaveformPeakEntity>>

    @Query("SELECT trackId FROM waveform_peaks")
    suspend fun getCachedWaveformTrackIds(): List<String>

    @Query("SELECT * FROM waveform_peaks WHERE trackId = :trackId LIMIT 1")
    suspend fun getWaveformPeak(trackId: String): WaveformPeakEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWaveformPeak(entity: WaveformPeakEntity)

    @Query("UPDATE track_lyrics SET offsetMs = :offsetMs WHERE trackId = :trackId")
    suspend fun updateLyricsOffset(trackId: String, offsetMs: Int)

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC, addedAt ASC")
    suspend fun getPlaylistTracksSnapshot(playlistId: Long): List<PlaylistTrackCrossRef>

    @Query("SELECT * FROM track_bookmarks WHERE trackId = :trackId ORDER BY positionMs ASC, createdAt ASC")
    fun observeBookmarksForTrack(trackId: String): Flow<List<TrackBookmarkEntity>>

    @Query("SELECT * FROM track_bookmarks ORDER BY trackId ASC, positionMs ASC")
    suspend fun getAllBookmarksSnapshot(): List<TrackBookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(entity: TrackBookmarkEntity): Long

    @Query("DELETE FROM track_bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmark(bookmarkId: Long)

    @Query("SELECT * FROM track_lyrics")
    suspend fun getAllLyricsSnapshot(): List<TrackLyricsEntity>

    @Query("SELECT trackId FROM track_lyrics")
    suspend fun getAllLyricsTrackIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLyricsIfMissing(entity: TrackLyricsEntity): Long

    @Query("SELECT * FROM track_annotations")
    fun observeTrackAnnotations(): Flow<List<TrackAnnotationEntity>>

    @Query("SELECT * FROM track_annotations WHERE trackId = :trackId LIMIT 1")
    suspend fun getTrackAnnotation(trackId: String): TrackAnnotationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackAnnotation(entity: TrackAnnotationEntity)

    @Query("SELECT * FROM track_annotations")
    suspend fun getAllTrackAnnotationsSnapshot(): List<TrackAnnotationEntity>

    @Query("SELECT * FROM custom_smart_playlists ORDER BY createdAt DESC")
    fun observeCustomSmartPlaylists(): Flow<List<CustomSmartPlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomSmartPlaylist(entity: CustomSmartPlaylistEntity): Long

    @Query("DELETE FROM custom_smart_playlists WHERE id = :id")
    suspend fun deleteCustomSmartPlaylist(id: Long)

    @Query("SELECT * FROM custom_smart_playlists ORDER BY createdAt DESC")
    suspend fun getAllCustomSmartPlaylistsSnapshot(): List<CustomSmartPlaylistEntity>

    @Query("SELECT * FROM daily_listening_stats ORDER BY epochDay ASC")
    fun observeDailyListeningStats(): Flow<List<DailyListeningStatEntity>>

    @Query("SELECT * FROM daily_listening_stats WHERE epochDay = :epochDay LIMIT 1")
    suspend fun getDailyListeningStat(epochDay: Long): DailyListeningStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyListeningStat(entity: DailyListeningStatEntity)

    @Query("SELECT * FROM daily_listening_stats ORDER BY epochDay ASC")
    suspend fun getAllDailyListeningStatsSnapshot(): List<DailyListeningStatEntity>

    @Query("SELECT * FROM device_eq_profiles")
    fun observeDeviceEqProfiles(): Flow<List<DeviceEqProfileEntity>>

    @Query("SELECT * FROM device_eq_profiles WHERE routeType = :routeType LIMIT 1")
    suspend fun getDeviceEqProfile(routeType: String): DeviceEqProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeviceEqProfile(entity: DeviceEqProfileEntity)

    @Query("SELECT * FROM device_eq_profiles")
    suspend fun getAllDeviceEqProfilesSnapshot(): List<DeviceEqProfileEntity>

    @Query("SELECT * FROM error_logs ORDER BY timestampMs DESC, id DESC")
    fun observeErrorLogs(): Flow<List<ErrorLogEntity>>

    @Query("SELECT * FROM error_logs ORDER BY timestampMs DESC, id DESC")
    suspend fun getAllErrorLogsSnapshot(): List<ErrorLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertErrorLog(entity: ErrorLogEntity): Long

    @Query("UPDATE error_logs SET status = :status WHERE id = :id")
    suspend fun updateErrorLogStatus(id: Long, status: String)

    @Query("DELETE FROM error_logs WHERE id = :id")
    suspend fun deleteErrorLogById(id: Long)

    @Query("DELETE FROM error_logs WHERE status = :status")
    suspend fun deleteErrorLogsByStatus(status: String)

    @Query("DELETE FROM error_logs")
    suspend fun clearAllErrorLogs()

    @Query("DELETE FROM error_logs WHERE timestampMs < :cutoffMs")
    suspend fun deleteErrorLogsOlderThan(cutoffMs: Long)

    @Query(
        "DELETE FROM error_logs WHERE id NOT IN (SELECT id FROM error_logs ORDER BY timestampMs DESC, id DESC LIMIT :keepCount)"
    )
    suspend fun trimErrorLogsBeyondLimit(keepCount: Int)

    @Query("SELECT trackId FROM queue_entries WHERE listKind = :listKind ORDER BY position ASC")
    suspend fun getSessionQueueEntries(listKind: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionQueueEntries(entries: List<SessionQueueEntryEntity>)

    @Query("DELETE FROM queue_entries WHERE listKind = :listKind")
    suspend fun deleteSessionQueueEntriesByKind(listKind: String)

    @Query("DELETE FROM queue_entries")
    suspend fun clearAllSessionQueueEntries()

    @Transaction
    suspend fun replaceSessionQueue(entries: List<SessionQueueEntryEntity>) {
        clearAllSessionQueueEntries()
        if (entries.isNotEmpty()) {
            insertSessionQueueEntries(entries)
        }
    }

    @Query("SELECT * FROM queue_snapshots ORDER BY updatedAt DESC, id DESC")
    fun observeQueueSnapshots(): Flow<List<QueueSnapshotEntity>>

    @Query("SELECT * FROM queue_snapshots WHERE id = :id LIMIT 1")
    suspend fun getQueueSnapshotById(id: Long): QueueSnapshotEntity?

    @Query("SELECT * FROM queue_snapshots ORDER BY updatedAt DESC, id DESC")
    suspend fun getAllQueueSnapshotsSnapshot(): List<QueueSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQueueSnapshot(entity: QueueSnapshotEntity): Long

    @Query("DELETE FROM queue_snapshots WHERE id = :id")
    suspend fun deleteQueueSnapshot(id: Long)

    @Query("SELECT * FROM autoeq_profiles ORDER BY createdAt ASC")
    fun observeAutoEqProfiles(): Flow<List<AutoEqProfileEntity>>

    @Query("SELECT * FROM autoeq_profiles WHERE name = :name LIMIT 1")
    suspend fun getAutoEqProfile(name: String): AutoEqProfileEntity?

    @Query("SELECT * FROM autoeq_profiles ORDER BY createdAt ASC")
    suspend fun getAllAutoEqProfilesSnapshot(): List<AutoEqProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAutoEqProfile(entity: AutoEqProfileEntity)

    @Query("DELETE FROM autoeq_profiles WHERE name = :name")
    suspend fun deleteAutoEqProfile(name: String)

    @Query("SELECT * FROM bluetooth_device_eq_bindings ORDER BY updatedAt DESC")
    fun observeBluetoothEqBindings(): Flow<List<BluetoothDeviceEqBindingEntity>>

    @Query("SELECT * FROM bluetooth_device_eq_bindings WHERE deviceKey = :deviceKey LIMIT 1")
    suspend fun getBluetoothEqBinding(deviceKey: String): BluetoothDeviceEqBindingEntity?

    @Query("SELECT * FROM bluetooth_device_eq_bindings ORDER BY updatedAt DESC")
    suspend fun getAllBluetoothEqBindingsSnapshot(): List<BluetoothDeviceEqBindingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBluetoothEqBinding(entity: BluetoothDeviceEqBindingEntity)

    @Query("DELETE FROM bluetooth_device_eq_bindings WHERE deviceKey = :deviceKey")
    suspend fun deleteBluetoothEqBinding(deviceKey: String)

    @Query("UPDATE bluetooth_device_eq_bindings SET autoEqProfileName = NULL WHERE autoEqProfileName = :profileName")
    suspend fun clearBluetoothAutoEqProfileReference(profileName: String)

    @Query("UPDATE device_eq_profiles SET autoEqProfileName = NULL WHERE autoEqProfileName = :profileName")
    suspend fun clearRouteAutoEqProfileReference(profileName: String)

    @Transaction
    suspend fun deleteAutoEqProfileAndUnbind(name: String) {
        clearRouteAutoEqProfileReference(name)
        clearBluetoothAutoEqProfileReference(name)
        deleteAutoEqProfile(name)
    }

    @Transaction
    suspend fun restoreMetadataOverridesTransaction(
        snapshots: Map<String, TrackMetadataOverrideEntity?>
    ) {
        snapshots.forEach { (trackId, previous) ->
            if (previous == null) {
                deleteMetadataOverride(trackId)
            } else {
                upsertMetadataOverride(previous)
            }
        }
    }

    @Query("DELETE FROM imported_tracks WHERE id IN (:trackIds)")
    suspend fun deleteImportedTracksByIds(trackIds: List<String>)

    @Transaction
    suspend fun recordPlaybackTransaction(trackId: String, nowMs: Long) {
        val existing = getPlayHistoryForTrack(trackId)
        upsertPlayHistory(
            PlayHistoryEntity(
                trackId = trackId,
                playCount = (existing?.playCount ?: 0) + 1,
                lastPlayedAt = nowMs
            )
        )
    }

    @Transaction
    suspend fun deletePlaylistWithTracks(playlistId: Long) {
        val existing = getPlaylistTracksSnapshot(playlistId)
        existing.forEach { removeTrackFromPlaylist(playlistId, it.trackId) }
        deletePlaylist(playlistId)
    }

    @Transaction
    suspend fun addTracksToPlaylistTransaction(playlistId: Long, trackIds: List<String>) {
        var pos = getMaxPlaylistPosition(playlistId) + 1
        for (trackId in trackIds) {
            insertPlaylistTrack(
                PlaylistTrackCrossRef(
                    playlistId = playlistId,
                    trackId = trackId,
                    position = pos++
                )
            )
        }
    }

    @Transaction
    suspend fun restorePlaylistTracksTransaction(
        playlistId: Long,
        snapshot: List<PlaylistTrackCrossRef>
    ) {
        snapshot.forEach { ref ->
            insertPlaylistTrack(
                PlaylistTrackCrossRef(
                    playlistId = playlistId,
                    trackId = ref.trackId,
                    position = ref.position,
                    addedAt = ref.addedAt
                )
            )
            updatePlaylistTrackPosition(playlistId, ref.trackId, ref.position)
        }
    }

    @Transaction
    suspend fun reorderPlaylistTracksTransaction(playlistId: Long, orderedTrackIds: List<String>) {
        orderedTrackIds.forEachIndexed { index, trackId ->
            updatePlaylistTrackPosition(playlistId, trackId, index)
        }
    }

    @Transaction
    suspend fun removeImportedTracksCascade(trackIds: List<String>) {
        trackIds.forEach { id ->
            deleteImportedTrack(id)
            removeTrackFromAllPlaylists(id)
            deleteFavorite(id)
            deleteMetadataOverride(id)
            deleteLyrics(id)
        }
    }

    @Transaction
    suspend fun updateTrackRatingTransaction(trackId: String, rating: Int) {
        val current = getTrackAnnotation(trackId)
        upsertTrackAnnotation(
            TrackAnnotationEntity(
                trackId = trackId,
                rating = rating.coerceIn(0, 5),
                moodTagsCsv = current?.moodTagsCsv.orEmpty(),
                resumePositionMs = current?.resumePositionMs ?: 0L
            )
        )
    }

    @Transaction
    suspend fun updateTrackMoodTagsTransaction(trackId: String, csv: String) {
        val current = getTrackAnnotation(trackId)
        upsertTrackAnnotation(
            TrackAnnotationEntity(
                trackId = trackId,
                rating = current?.rating ?: 0,
                moodTagsCsv = csv,
                resumePositionMs = current?.resumePositionMs ?: 0L
            )
        )
    }

    @Transaction
    suspend fun updateTrackResumePositionTransaction(trackId: String, positionMs: Long) {
        val current = getTrackAnnotation(trackId)
        upsertTrackAnnotation(
            TrackAnnotationEntity(
                trackId = trackId,
                rating = current?.rating ?: 0,
                moodTagsCsv = current?.moodTagsCsv.orEmpty(),
                resumePositionMs = positionMs.coerceAtLeast(0L)
            )
        )
    }

    @Transaction
    suspend fun recordDailyListeningTransaction(
        epochDay: Long,
        durationMs: Long,
        incrementPlay: Boolean
    ) {
        val current = getDailyListeningStat(epochDay)
        upsertDailyListeningStat(
            DailyListeningStatEntity(
                epochDay = epochDay,
                playCount = (current?.playCount ?: 0) + if (incrementPlay) 1 else 0,
                listeningMs = (current?.listeningMs ?: 0L) + durationMs.coerceAtLeast(0L)
            )
        )
    }

    @Transaction
    suspend fun insertErrorLogAndEnforceRetention(
        entity: ErrorLogEntity,
        cutoffMs: Long,
        keepCount: Int
    ): Long {
        val rowId = insertErrorLog(entity)
        deleteErrorLogsOlderThan(cutoffMs)
        trimErrorLogsBeyondLimit(keepCount)
        return rowId
    }
}
