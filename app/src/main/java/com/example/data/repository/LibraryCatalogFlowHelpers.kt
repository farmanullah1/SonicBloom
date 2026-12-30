package com.example.data.repository

import com.example.data.local.CustomEqPresetEntity
import com.example.data.local.DeviceEqProfileEntity
import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.ImportedTrackEntity
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.local.QueueSnapshotEntity
import com.example.data.local.TrackAnnotationEntity
import com.example.data.local.TrackMetadataOverrideEntity
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.CustomEqPreset
import com.example.data.model.DeviceEqProfile
import com.example.data.model.PlaylistInfo
import com.example.data.model.QueueSnapshotSummary
import com.example.data.model.TrackAnnotation
import kotlinx.serialization.json.Json

internal object LibraryCatalogFlowHelpers {

    fun mergeBaseTracks(
        scanned: List<AudioTrack>,
        imported: List<ImportedTrackEntity>,
        favorites: List<FavoriteTrackEntity>,
        history: List<PlayHistoryEntity>,
        overrides: List<TrackMetadataOverrideEntity>
    ): List<AudioTrack> {
        val favIds = favorites.map { it.trackId }.toSet()
        val historyMap = history.associateBy { it.trackId }
        val overrideMap = overrides.associateBy { it.trackId }
        val importedTracks = imported.map { entity ->
            AudioTrack(
                id = entity.id,
                contentUri = entity.contentUri,
                title = entity.title,
                artist = entity.artist,
                album = entity.album,
                albumId = -1L,
                durationMs = entity.durationMs,
                albumArtUri = entity.albumArtUri,
                folderName = entity.folderName,
                mimeType = entity.mimeType,
                bitrateKbps = entity.bitrateKbps,
                sizeBytes = entity.sizeBytes,
                dateAddedSec = entity.addedAt / 1000L,
                isImported = true,
                relativeFolderPath = if (entity.folderName != "Imported Files") entity.folderName else ""
            )
        }
        return (scanned + importedTracks).distinctBy { it.contentUri }.map { track ->
            val hist = historyMap[track.id]
            val tagOverride = overrideMap[track.id]
            val customArt = tagOverride?.customArtUri?.takeIf { it.isNotBlank() }
            track.copy(
                title = tagOverride?.title?.takeIf { it.isNotBlank() } ?: track.title,
                artist = tagOverride?.artist?.takeIf { it.isNotBlank() } ?: track.artist,
                album = tagOverride?.album?.takeIf { it.isNotBlank() } ?: track.album,
                genre = tagOverride?.genre?.takeIf { it.isNotBlank() } ?: track.genre,
                year = tagOverride?.year?.takeIf { it > 1900 } ?: track.year,
                albumArtUri = customArt ?: track.albumArtUri,
                hasCustomArtwork = customArt != null,
                isFavorite = favIds.contains(track.id),
                playCount = hist?.playCount ?: 0,
                lastPlayedAt = hist?.lastPlayedAt ?: 0L,
                isMetadataOverridden = tagOverride != null
            )
        }
    }

    fun mapAnnotations(entities: List<TrackAnnotationEntity>): Map<String, TrackAnnotation> =
        entities.associate { entity ->
            val moods = entity.moodTagsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            entity.trackId to TrackAnnotation(
                trackId = entity.trackId,
                rating = entity.rating.coerceIn(0, 5),
                moodTags = moods,
                resumePositionMs = entity.resumePositionMs.coerceAtLeast(0L),
                updatedAt = entity.updatedAt
            )
        }

    fun mapDeviceProfiles(entities: List<DeviceEqProfileEntity>): Map<AudioOutputRoute, DeviceEqProfile> =
        entities.mapNotNull { e ->
            val route = runCatching { AudioOutputRoute.valueOf(e.routeType) }.getOrNull() ?: return@mapNotNull null
            val levels = e.dspBandLevelsCsv.split(',').mapNotNull { it.trim().toIntOrNull() }
            route to DeviceEqProfile(
                route = route,
                dspBandLevelsMb = List(10) { idx -> levels.getOrElse(idx) { 0 }.coerceIn(-1500, 1500) },
                preampDb = e.preampDb.takeIf { it.isFinite() }?.coerceIn(-12f, 12f) ?: 0f,
                stereoWidth = e.stereoWidth.takeIf { it.isFinite() }?.coerceIn(0f, 2f) ?: 1f,
                bassBoostStrength = e.bassBoostStrength.coerceIn(0, 1000),
                virtualizerStrength = e.virtualizerStrength.coerceIn(0, 1000),
                monoDownmix = e.monoDownmix,
                autoEqProfileName = e.autoEqProfileName?.takeIf { it.isNotBlank() }
            )
        }.toMap()

    fun mapPlaylists(
        entities: List<PlaylistEntity>,
        crossRefs: List<PlaylistTrackCrossRef>,
        tracks: List<AudioTrack>
    ): List<PlaylistInfo> {
        val tracksById = tracks.associateBy { it.id }
        val refsByPlaylist = crossRefs.groupBy { it.playlistId }
        return entities.map { entity ->
            val validTrackIds = refsByPlaylist[entity.id].orEmpty().mapNotNull { ref ->
                if (tracksById.containsKey(ref.trackId)) ref.trackId else null
            }
            PlaylistInfo(
                id = entity.id,
                name = entity.name,
                trackIds = validTrackIds,
                coverArtUri = validTrackIds.firstOrNull()?.let { tracksById[it]?.albumArtUri }
            )
        }
    }

    fun mapCustomEqPresets(entities: List<CustomEqPresetEntity>): List<CustomEqPreset> =
        entities.map { entity ->
            val levels = runCatching {
                Json.decodeFromString<List<Int>>(entity.bandLevelsCsv)
            }.getOrElse {
                entity.bandLevelsCsv.split(',').mapNotNull { it.trim().toIntOrNull() }
            }
            CustomEqPreset(entity.name, levels, entity.bassBoostStrength, entity.virtualizerStrength)
        }

    fun mapQueueSnapshots(entities: List<QueueSnapshotEntity>): List<QueueSnapshotSummary> =
        entities.map { entity ->
            val trackIds = entity.trackIdsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            val pinnedIds = entity.pinnedTrackIdsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            QueueSnapshotSummary(
                id = entity.id,
                name = entity.name,
                trackIds = trackIds,
                pinnedTrackIds = pinnedIds,
                currentIndex = entity.currentIndex.coerceAtLeast(0),
                trackCount = entity.trackCount.takeIf { it > 0 } ?: trackIds.size,
                updatedAt = entity.updatedAt
            )
        }
}
