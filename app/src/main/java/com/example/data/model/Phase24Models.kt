package com.example.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

const val TILT_EQ_MIN_DB = -6.0f
const val TILT_EQ_MAX_DB = 6.0f

fun sanitizeTiltEqDb(db: Float): Float =
    (db.takeIf { it.isFinite() } ?: 0f).coerceIn(TILT_EQ_MIN_DB, TILT_EQ_MAX_DB)

/**
 * Hearing-safe ceiling options in dBFS. `0f` means disabled (Off).
 */
val VOLUME_CAP_OPTIONS_DB: List<Float> = listOf(0f, -3f, -6f, -9f, -12f)

fun sanitizeVolumeCapDb(db: Float): Float {
    if (!db.isFinite()) return 0f
    return VOLUME_CAP_OPTIONS_DB.minByOrNull { abs(it - db) } ?: 0f
}

/**
 * Interactive EQ preset snapshot stored inside Slot A or Slot B so listeners
 * can atomically compare two complete tuning states.
 */
@Immutable
@Serializable
data class EqSnapshotSlot(
    val label: String = "Slot",
    val activePreset: String = "Flat",
    val bandLevelsMb: List<Int> = List(STUDIO_10_BAND_FREQS_HZ.size) { 0 },
    val tiltEqDb: Float = 0f,
    val bassBoostStrength: Int = 0,
    val preampGainDb: Float = 0f,
    val spatialPresetName: String = SpatialSoundstagePreset.OFF.name,
    val crossfeedEnabled: Boolean = false,
    val crossfeedStrength: Float = 0.35f,
    val tubeWarmthStrength: Float = 0f,
    val roomAmbienceStrength: Float = 0f
) {
    fun sanitized(): EqSnapshotSlot = copy(
        label = label.trim().ifBlank { "Slot" }.take(24),
        activePreset = activePreset.trim().ifBlank { "Flat" }.take(40),
        bandLevelsMb = List(STUDIO_10_BAND_FREQS_HZ.size) { idx ->
            bandLevelsMb.getOrElse(idx) { 0 }.coerceIn(-1500, 1500)
        },
        tiltEqDb = sanitizeTiltEqDb(tiltEqDb),
        bassBoostStrength = bassBoostStrength.coerceIn(0, 1000),
        preampGainDb = (preampGainDb.takeIf { it.isFinite() } ?: 0f).coerceIn(-12f, 12f),
        spatialPresetName = SpatialSoundstagePreset.fromStored(spatialPresetName).name,
        crossfeedStrength = (crossfeedStrength.takeIf { it.isFinite() } ?: 0.35f).coerceIn(0f, 1f),
        tubeWarmthStrength = (tubeWarmthStrength.takeIf { it.isFinite() } ?: 0f).coerceIn(0f, 1f),
        roomAmbienceStrength = (roomAmbienceStrength.takeIf { it.isFinite() } ?: 0f).coerceIn(0f, 1f)
    )
}

/**
 * Baseline snapshot of library metadata counts captured at the last backup export.
 */
@Immutable
@Serializable
data class BackupExportBaseline(
    val timestampMs: Long = 0L,
    val favoriteCount: Int = 0,
    val playlistCount: Int = 0,
    val overrideCount: Int = 0,
    val annotationCount: Int = 0,
    val smartPlaylistCount: Int = 0,
    val albumTagCount: Int = 0,
    val themePresetCount: Int = 0,
    val audioMemoryCount: Int = 0
) {
    val totalCount: Int
        get() = favoriteCount + playlistCount + overrideCount + annotationCount +
            smartPlaylistCount + albumTagCount + themePresetCount + audioMemoryCount
}

@Immutable
data class BackupDiffLine(
    val label: String,
    val delta: Int,
    val currentCount: Int
)

@Immutable
data class BackupDiffSummary(
    val isFirstBackup: Boolean,
    val lastBackupTimestampMs: Long,
    val ageDays: Int,
    val totalDelta: Int,
    val isReminderRecommended: Boolean,
    val changedLines: List<BackupDiffLine>
)

fun computeBackupDiff(
    baseline: BackupExportBaseline?,
    current: BackupExportBaseline,
    nowMs: Long = System.currentTimeMillis()
): BackupDiffSummary {
    if (baseline == null || baseline.timestampMs <= 0L) {
        val currentTotal = current.totalCount
        val lines = buildList {
            if (current.favoriteCount > 0) add(BackupDiffLine("Favorites", current.favoriteCount, current.favoriteCount))
            if (current.playlistCount > 0) add(BackupDiffLine("Playlists", current.playlistCount, current.playlistCount))
            if (current.overrideCount > 0) add(BackupDiffLine("Tag Edits", current.overrideCount, current.overrideCount))
            if (current.smartPlaylistCount > 0) add(BackupDiffLine("Smart Mixes", current.smartPlaylistCount, current.smartPlaylistCount))
            if (current.albumTagCount > 0) add(BackupDiffLine("Album Tags", current.albumTagCount, current.albumTagCount))
            if (current.themePresetCount > 0) add(BackupDiffLine("Themes", current.themePresetCount, current.themePresetCount))
            if (current.audioMemoryCount > 0) add(BackupDiffLine("Audio Memory", current.audioMemoryCount, current.audioMemoryCount))
        }
        return BackupDiffSummary(
            isFirstBackup = true,
            lastBackupTimestampMs = 0L,
            ageDays = 0,
            totalDelta = currentTotal,
            isReminderRecommended = currentTotal >= 3,
            changedLines = lines
        )
    }

    val ageDays = ((nowMs - baseline.timestampMs).coerceAtLeast(0L) / 86_400_000L).toInt()
    val candidates = listOf(
        BackupDiffLine("Favorites", current.favoriteCount - baseline.favoriteCount, current.favoriteCount),
        BackupDiffLine("Playlists", current.playlistCount - baseline.playlistCount, current.playlistCount),
        BackupDiffLine("Tag Edits", current.overrideCount - baseline.overrideCount, current.overrideCount),
        BackupDiffLine("Ratings/Moods", current.annotationCount - baseline.annotationCount, current.annotationCount),
        BackupDiffLine("Smart Mixes", current.smartPlaylistCount - baseline.smartPlaylistCount, current.smartPlaylistCount),
        BackupDiffLine("Album Tags", current.albumTagCount - baseline.albumTagCount, current.albumTagCount),
        BackupDiffLine("Themes", current.themePresetCount - baseline.themePresetCount, current.themePresetCount),
        BackupDiffLine("Audio Memory", current.audioMemoryCount - baseline.audioMemoryCount, current.audioMemoryCount)
    )
    val changed = candidates.filter { it.delta != 0 }
    val totalAbsDelta = changed.sumOf { abs(it.delta) }
    val recommended = totalAbsDelta >= 5 || (ageDays >= 14 && current.totalCount > 0)
    return BackupDiffSummary(
        isFirstBackup = false,
        lastBackupTimestampMs = baseline.timestampMs,
        ageDays = ageDays,
        totalDelta = totalAbsDelta,
        isReminderRecommended = recommended,
        changedLines = changed
    )
}

@Immutable
data class YearBucket(
    val year: Int,
    val albumCount: Int,
    val trackCount: Int
)

@Immutable
data class DecadeBucket(
    val decadeStart: Int, // e.g. 1990, 2000, 2010, 2020; 0 for Undated
    val label: String,
    val albumCount: Int,
    val trackCount: Int,
    val years: List<YearBucket>
)

fun groupAlbumsByDecade(albums: List<AlbumSummary>): List<DecadeBucket> {
    if (albums.isEmpty()) return emptyList()
    val grouped = albums.groupBy { album ->
        if (album.year in 1900..2100) (album.year / 10) * 10 else 0
    }
    val dated = grouped.entries
        .filter { it.key > 0 }
        .sortedByDescending { it.key }
        .map { (decadeStart, list) ->
            val yearBuckets = list.groupBy { it.year }
                .entries
                .sortedByDescending { it.key }
                .map { (year, yearAlbums) ->
                    YearBucket(
                        year = year,
                        albumCount = yearAlbums.size,
                        trackCount = yearAlbums.sumOf { it.trackCount }
                    )
                }
            DecadeBucket(
                decadeStart = decadeStart,
                label = "${decadeStart}s",
                albumCount = list.size,
                trackCount = list.sumOf { it.trackCount },
                years = yearBuckets
            )
        }
    val undated = grouped[0]
    return if (undated.isNullOrEmpty()) {
        dated
    } else {
        dated + DecadeBucket(
            decadeStart = 0,
            label = "Undated",
            albumCount = undated.size,
            trackCount = undated.sumOf { it.trackCount },
            years = emptyList()
        )
    }
}

@Immutable
data class ThrowbackMemory(
    val title: String,
    val subtitle: String,
    val tracks: List<AudioTrack>,
    val isExactAnniversary: Boolean
)

/**
 * Finds tracks played on this calendar month/day in a prior year, falling back
 * gracefully to tracks unplayed for 30+ days so the card remains useful on new libraries.
 */
fun computeOnThisDayMemories(
    allTracks: List<AudioTrack>,
    historyTimestamps: Map<String, Long>,
    nowMs: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault()
): ThrowbackMemory? {
    if (allTracks.isEmpty()) return null
    val calNow = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
    val curYear = calNow.get(Calendar.YEAR)
    val curMonth = calNow.get(Calendar.MONTH)
    val curDay = calNow.get(Calendar.DAY_OF_MONTH)

    val calTmp = Calendar.getInstance(timeZone)
    val anniversaryTracks = allTracks.filter { track ->
        val ts = historyTimestamps[track.id] ?: track.lastPlayedAt.takeIf { it > 0L } ?: return@filter false
        calTmp.timeInMillis = ts
        calTmp.get(Calendar.YEAR) < curYear &&
            calTmp.get(Calendar.MONTH) == curMonth &&
            calTmp.get(Calendar.DAY_OF_MONTH) == curDay
    }.sortedByDescending { track -> historyTimestamps[track.id] ?: track.lastPlayedAt }

    if (anniversaryTracks.isNotEmpty()) {
        val oldestYear = anniversaryTracks.mapNotNull { track ->
            val ts = historyTimestamps[track.id] ?: track.lastPlayedAt.takeIf { it > 0L }
            ts?.let {
                calTmp.timeInMillis = it
                calTmp.get(Calendar.YEAR)
            }
        }.minOrNull() ?: (curYear - 1)
        val yearsAgo = (curYear - oldestYear).coerceAtLeast(1)
        val yearLabel = if (yearsAgo == 1) "1 year ago today" else "$yearsAgo years ago today"
        return ThrowbackMemory(
            title = "On This Day",
            subtitle = "$yearLabel • ${anniversaryTracks.size} track${if (anniversaryTracks.size == 1) "" else "s"}",
            tracks = anniversaryTracks.take(16),
            isExactAnniversary = true
        )
    }

    val thirtyDaysAgo = nowMs - (30L * 86_400_000L)
    val throwbackTracks = allTracks.filter { track ->
        val ts = historyTimestamps[track.id] ?: track.lastPlayedAt
        ts in 1L..thirtyDaysAgo
    }.sortedBy { track -> historyTimestamps[track.id] ?: track.lastPlayedAt }

    if (throwbackTracks.size >= 2) {
        return ThrowbackMemory(
            title = "Throwback Picks",
            subtitle = "Not spun in 30+ days • ${throwbackTracks.size} tracks",
            tracks = throwbackTracks.take(16),
            isExactAnniversary = false
        )
    }

    return null
}

fun normalizeArtistSkipKey(artist: String): String =
    artist.trim().lowercase().replace(Regex("\\s+"), " ")

/**
 * Selects the next Infinite Radio track while honoring an optional mood lock
 * and artist skip list. Falls back cleanly if strict filtering empties the pool.
 */
fun pickSmartRadioTrack(
    candidates: List<AudioTrack>,
    recentIds: Set<String>,
    moodLock: String?,
    skippedArtists: Set<String>,
    annotations: Map<String, TrackAnnotation>
): AudioTrack? {
    if (candidates.isEmpty()) return null
    val normalizedSkipped = skippedArtists.map(::normalizeArtistSkipKey).filter { it.isNotEmpty() }.toSet()
    val notSkipped = candidates.filter { normalizeArtistSkipKey(it.artist) !in normalizedSkipped }
    val basePool = if (notSkipped.isNotEmpty()) notSkipped else candidates
    val freshPool = basePool.filterNot { it.id in recentIds }.ifEmpty { basePool }

    val cleanMood = moodLock?.trim()?.takeIf { it.isNotEmpty() }
    if (cleanMood != null) {
        val moodMatched = freshPool.filter { track ->
            annotations[track.id]?.moodTags.orEmpty().any { it.equals(cleanMood, ignoreCase = true) }
        }
        if (moodMatched.isNotEmpty()) return moodMatched.first()
    }
    return freshPool.firstOrNull()
}
