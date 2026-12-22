package com.example.data.repository

import com.example.data.local.AutoEqProfileEntity
import com.example.data.local.BluetoothDeviceEqBindingEntity
import com.example.data.local.CustomEqPresetEntity
import com.example.data.local.CustomSmartPlaylistEntity
import com.example.data.local.DeviceEqProfileEntity
import com.example.data.local.QueueSnapshotEntity
import com.example.data.local.SessionQueueEntryEntity
import com.example.data.local.SonicBloomDao
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AutoEqFilterSpec
import com.example.data.model.AutoEqProfile
import com.example.data.model.BluetoothDeviceEqBinding
import com.example.data.model.CustomEqPresetUndoSnapshot
import com.example.data.model.DeviceEqProfile
import com.example.data.model.SmartPlaylistRuleSet
import com.example.ui.util.ListeningAnalytics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal class LibraryEqAndSessionStore(
    private val dao: SonicBloomDao
) {
    suspend fun saveCustomEqPreset(
        name: String,
        bandLevelsMb: List<Int>,
        bassBoostStrength: Int,
        virtualizerStrength: Int
    ) {
        dao.upsertCustomEqPreset(
            CustomEqPresetEntity(
                name = name.trim(),
                bandLevelsCsv = Json.encodeToString(bandLevelsMb),
                bassBoostStrength = bassBoostStrength.coerceIn(0, 1000),
                virtualizerStrength = virtualizerStrength.coerceIn(0, 1000)
            )
        )
    }

    suspend fun deleteCustomEqPreset(name: String) {
        dao.deleteCustomEqPreset(name)
    }

    suspend fun getCustomEqPresetSnapshot(name: String): CustomEqPresetUndoSnapshot? =
        withContext(Dispatchers.IO) {
            dao.getCustomEqPreset(name)?.let {
                CustomEqPresetUndoSnapshot(
                    name = it.name,
                    bandLevelsCsv = it.bandLevelsCsv,
                    bassBoostStrength = it.bassBoostStrength,
                    virtualizerStrength = it.virtualizerStrength,
                    createdAt = it.createdAt
                )
            }
        }

    suspend fun restoreCustomEqPreset(snapshot: CustomEqPresetUndoSnapshot) =
        withContext(Dispatchers.IO) {
            dao.upsertCustomEqPreset(
                CustomEqPresetEntity(
                    name = snapshot.name,
                    bandLevelsCsv = snapshot.bandLevelsCsv,
                    bassBoostStrength = snapshot.bassBoostStrength,
                    virtualizerStrength = snapshot.virtualizerStrength,
                    createdAt = snapshot.createdAt
                )
            )
        }

    suspend fun getCustomSmartPlaylistSnapshot(id: Long): CustomSmartPlaylistEntity? =
        withContext(Dispatchers.IO) {
            dao.getAllCustomSmartPlaylistsSnapshot().firstOrNull { it.id == id }
        }

    suspend fun restoreCustomSmartPlaylist(entity: CustomSmartPlaylistEntity): Long =
        withContext(Dispatchers.IO) {
            dao.upsertCustomSmartPlaylist(entity.copy(id = 0L))
        }

    suspend fun saveQueueSnapshot(
        name: String,
        trackIds: List<String>,
        pinnedTrackIds: Set<String>,
        currentIndex: Int
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cleanName = name.trim().ifBlank { "Workspace" }
        dao.upsertQueueSnapshot(
            QueueSnapshotEntity(
                name = cleanName,
                trackIdsCsv = trackIds.joinToString(","),
                pinnedTrackIdsCsv = pinnedTrackIds.joinToString(","),
                currentIndex = currentIndex.coerceIn(0, (trackIds.size - 1).coerceAtLeast(0)),
                trackCount = trackIds.size,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun getQueueSnapshotEntity(id: Long): QueueSnapshotEntity? = withContext(Dispatchers.IO) {
        dao.getQueueSnapshotById(id)
    }

    suspend fun restoreQueueSnapshotEntity(entity: QueueSnapshotEntity): Long = withContext(Dispatchers.IO) {
        dao.upsertQueueSnapshot(entity)
    }

    suspend fun deleteQueueSnapshot(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteQueueSnapshot(id)
    }

    suspend fun saveAutoEqProfile(profile: AutoEqProfile) = withContext(Dispatchers.IO) {
        val cleanName = profile.name.trim().ifBlank { "AutoEq Profile" }
        dao.upsertAutoEqProfile(
            AutoEqProfileEntity(
                name = cleanName,
                sourceFormat = profile.sourceFormat,
                filtersJson = Json.encodeToString(profile.filters),
                preampDb = profile.preampDb.takeIf { it.isFinite() }?.coerceIn(-24f, 12f) ?: 0f
            )
        )
    }

    suspend fun getAutoEqProfile(name: String): AutoEqProfile? = withContext(Dispatchers.IO) {
        dao.getAutoEqProfile(name)?.toDomainAutoEqProfile()
    }

    suspend fun deleteAutoEqProfile(name: String) = withContext(Dispatchers.IO) {
        dao.deleteAutoEqProfileAndUnbind(name)
    }

    suspend fun recordDailyListening(durationMs: Long, incrementPlay: Boolean = true) {
        val today = ListeningAnalytics.currentEpochDay()
        dao.recordDailyListeningTransaction(today, durationMs, incrementPlay)
    }

    suspend fun saveCustomSmartPlaylist(id: Long = 0L, name: String, ruleSet: SmartPlaylistRuleSet): Long {
        val cleanName = name.trim().ifBlank { "Smart Mix" }
        val encoded = Json.encodeToString(ruleSet)
        return dao.upsertCustomSmartPlaylist(
            CustomSmartPlaylistEntity(
                id = id,
                name = cleanName,
                rulesJson = encoded
            )
        )
    }

    suspend fun deleteCustomSmartPlaylist(id: Long) {
        dao.deleteCustomSmartPlaylist(id)
    }

    suspend fun getDeviceEqProfile(route: AudioOutputRoute): DeviceEqProfile? {
        val entity = dao.getDeviceEqProfile(route.name) ?: return null
        val levels = entity.dspBandLevelsCsv.split(',').mapNotNull { it.trim().toIntOrNull() }
        return DeviceEqProfile(
            route = route,
            dspBandLevelsMb = List(10) { idx -> levels.getOrElse(idx) { 0 }.coerceIn(-1500, 1500) },
            preampDb = entity.preampDb.takeIf { it.isFinite() }?.coerceIn(-12f, 12f) ?: 0f,
            stereoWidth = entity.stereoWidth.takeIf { it.isFinite() }?.coerceIn(0f, 2f) ?: 1f,
            bassBoostStrength = entity.bassBoostStrength.coerceIn(0, 1000),
            virtualizerStrength = entity.virtualizerStrength.coerceIn(0, 1000),
            monoDownmix = entity.monoDownmix,
            autoEqProfileName = entity.autoEqProfileName?.takeIf { it.isNotBlank() }
        )
    }

    suspend fun saveDeviceEqProfile(profile: DeviceEqProfile) {
        val normalized = List(10) { idx -> profile.dspBandLevelsMb.getOrElse(idx) { 0 }.coerceIn(-1500, 1500) }
        val safePreamp = profile.preampDb.takeIf { it.isFinite() }?.coerceIn(-12f, 12f) ?: 0f
        val safeWidth = profile.stereoWidth.takeIf { it.isFinite() }?.coerceIn(0f, 2f) ?: 1f
        dao.upsertDeviceEqProfile(
            DeviceEqProfileEntity(
                routeType = profile.route.name,
                dspBandLevelsCsv = normalized.joinToString(","),
                preampDb = safePreamp,
                stereoWidth = safeWidth,
                bassBoostStrength = profile.bassBoostStrength.coerceIn(0, 1000),
                virtualizerStrength = profile.virtualizerStrength.coerceIn(0, 1000),
                monoDownmix = profile.monoDownmix,
                autoEqProfileName = profile.autoEqProfileName?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
    }

    suspend fun setRouteAutoEqBinding(route: AudioOutputRoute, profileName: String?) = withContext(Dispatchers.IO) {
        val existing = getDeviceEqProfile(route) ?: DeviceEqProfile(route = route)
        saveDeviceEqProfile(existing.copy(autoEqProfileName = profileName?.trim()?.takeIf { it.isNotEmpty() }))
    }

    suspend fun getBluetoothEqBinding(deviceLabel: String): BluetoothDeviceEqBinding? = withContext(Dispatchers.IO) {
        val key = BluetoothDeviceEqBinding.normalizeDeviceKey(deviceLabel)
        if (key.isEmpty()) return@withContext null
        dao.getBluetoothEqBinding(key)?.toDomainBluetoothEqBinding()
    }

    suspend fun saveBluetoothEqBinding(binding: BluetoothDeviceEqBinding) = withContext(Dispatchers.IO) {
        val key = BluetoothDeviceEqBinding.normalizeDeviceKey(binding.deviceKey.ifBlank { binding.displayName })
        if (key.isEmpty()) return@withContext
        val normalized = List(10) { idx -> binding.dspBandLevelsMb.getOrElse(idx) { 0 }.coerceIn(-1500, 1500) }
        val safePreamp = binding.preampDb.takeIf { it.isFinite() }?.coerceIn(-12f, 12f) ?: 0f
        val safeWidth = binding.stereoWidth.takeIf { it.isFinite() }?.coerceIn(0f, 2f) ?: 1f
        dao.upsertBluetoothEqBinding(
            BluetoothDeviceEqBindingEntity(
                deviceKey = key,
                displayName = binding.displayName.trim().ifBlank { key },
                autoEqProfileName = binding.autoEqProfileName?.trim()?.takeIf { it.isNotEmpty() },
                dspBandLevelsCsv = normalized.joinToString(","),
                preampDb = safePreamp,
                stereoWidth = safeWidth,
                bassBoostStrength = binding.bassBoostStrength.coerceIn(0, 1000),
                virtualizerStrength = binding.virtualizerStrength.coerceIn(0, 1000),
                monoDownmix = binding.monoDownmix,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteBluetoothEqBinding(deviceKey: String) = withContext(Dispatchers.IO) {
        val key = BluetoothDeviceEqBinding.normalizeDeviceKey(deviceKey)
        if (key.isEmpty()) return@withContext
        dao.deleteBluetoothEqBinding(key)
    }

    suspend fun saveSessionQueue(
        queueTrackIds: List<String>,
        historyTrackIds: List<String>
    ) = withContext(Dispatchers.IO) {
        val queueEntities = queueTrackIds.mapIndexed { index, id ->
            SessionQueueEntryEntity(listKind = KIND_QUEUE, position = index, trackId = id)
        }
        val historyEntities = historyTrackIds.mapIndexed { index, id ->
            SessionQueueEntryEntity(listKind = KIND_HISTORY, position = index, trackId = id)
        }
        dao.replaceSessionQueue(queueEntities + historyEntities)
    }

    suspend fun getSessionQueueSnapshot(): Pair<List<String>, List<String>> = withContext(Dispatchers.IO) {
        val queueIds = dao.getSessionQueueEntries(KIND_QUEUE)
        val historyIds = dao.getSessionQueueEntries(KIND_HISTORY)
        queueIds to historyIds
    }

    companion object {
        const val KIND_QUEUE = "QUEUE"
        const val KIND_HISTORY = "HISTORY"

        internal fun AutoEqProfileEntity.toDomainAutoEqProfile(): AutoEqProfile {
            val parsedFilters = runCatching {
                Json.decodeFromString<List<AutoEqFilterSpec>>(filtersJson)
            }.getOrDefault(emptyList())
            return AutoEqProfile(
                name = name,
                sourceFormat = sourceFormat,
                preampDb = preampDb.takeIf { it.isFinite() }?.coerceIn(-24f, 12f) ?: 0f,
                filters = parsedFilters
            )
        }

        internal fun BluetoothDeviceEqBindingEntity.toDomainBluetoothEqBinding(): BluetoothDeviceEqBinding {
            val levels = dspBandLevelsCsv.split(',').mapNotNull { it.trim().toIntOrNull() }
            return BluetoothDeviceEqBinding(
                deviceKey = deviceKey,
                displayName = displayName,
                autoEqProfileName = autoEqProfileName?.takeIf { it.isNotBlank() },
                dspBandLevelsMb = List(10) { idx -> levels.getOrElse(idx) { 0 }.coerceIn(-1500, 1500) },
                preampDb = preampDb.takeIf { it.isFinite() }?.coerceIn(-12f, 12f) ?: 0f,
                stereoWidth = stereoWidth.takeIf { it.isFinite() }?.coerceIn(0f, 2f) ?: 1f,
                bassBoostStrength = bassBoostStrength.coerceIn(0, 1000),
                virtualizerStrength = virtualizerStrength.coerceIn(0, 1000),
                monoDownmix = monoDownmix,
                updatedAt = updatedAt
            )
        }
    }
}
