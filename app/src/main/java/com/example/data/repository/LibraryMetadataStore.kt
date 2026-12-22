package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.graphics.scale
import androidx.core.net.toUri
import com.example.data.local.SonicBloomDao
import com.example.data.local.TrackBookmarkEntity
import com.example.data.local.TrackLyricsEntity
import com.example.data.local.TrackMetadataOverrideEntity
import com.example.data.local.WaveformPeakEntity
import com.example.data.model.AudioTrack
import com.example.data.model.TrackBookmark
import com.example.data.model.TrackLyrics
import com.example.ui.util.AudioTagWriter
import com.example.ui.util.BatchFileWriteSummary
import com.example.ui.util.FileTagPayload
import com.example.ui.util.LyricsParser
import com.example.ui.util.WaveformExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

internal class LibraryMetadataStore(
    private val context: Context,
    private val dao: SonicBloomDao
) {
    private fun safeParseUri(raw: String?): Uri? {
        if (raw.isNullOrBlank()) return null
        return runCatching { raw.toUri() }.getOrNull()
    }

    suspend fun saveTrackMetadataOverride(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        genre: String = "",
        year: Int = 0
    ) {
        val existing = dao.observeMetadataOverrides().first().find { it.trackId == trackId }
        dao.upsertMetadataOverride(
            TrackMetadataOverrideEntity(
                trackId = trackId,
                title = title.trim(),
                artist = artist.trim(),
                album = album.trim(),
                genre = genre.trim(),
                year = year,
                customArtUri = existing?.customArtUri
            )
        )
    }

    suspend fun snapshotMetadataOverrides(trackIds: List<String>): Map<String, TrackMetadataOverrideEntity?> =
        withContext(Dispatchers.IO) {
            if (trackIds.isEmpty()) return@withContext emptyMap()
            val existingMap = dao.observeMetadataOverrides().first().associateBy { it.trackId }
            trackIds.associateWith { existingMap[it] }
        }

    suspend fun restoreMetadataOverrides(snapshots: Map<String, TrackMetadataOverrideEntity?>) =
        withContext(Dispatchers.IO) {
            if (snapshots.isEmpty()) return@withContext
            dao.restoreMetadataOverridesTransaction(snapshots)
        }

    suspend fun saveBatchMetadataOverrides(
        tracks: List<AudioTrack>,
        artist: String?,
        album: String?,
        genre: String?,
        year: Int?
    ) {
        val existingMap = dao.observeMetadataOverrides().first().associateBy { it.trackId }
        tracks.forEach { track ->
            val existing = existingMap[track.id]
            dao.upsertMetadataOverride(
                TrackMetadataOverrideEntity(
                    trackId = track.id,
                    title = existing?.title?.takeIf { it.isNotBlank() } ?: track.title,
                    artist = artist?.trim()?.takeIf { it.isNotBlank() } ?: existing?.artist ?: track.artist,
                    album = album?.trim()?.takeIf { it.isNotBlank() } ?: existing?.album ?: track.album,
                    genre = genre?.trim()?.takeIf { it.isNotBlank() } ?: existing?.genre ?: track.genre,
                    year = year?.takeIf { it > 1900 } ?: existing?.year ?: track.year,
                    customArtUri = existing?.customArtUri
                )
            )
        }
    }

    suspend fun saveCustomArtworkFromPicker(
        tracks: List<AudioTrack>,
        sourceUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val customDir = File(context.filesDir, "custom_artwork").apply { mkdirs() }
            val maxDim = 960
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            } ?: error("Unable to open selected image.")
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                error("Selected file is not a supported image.")
            }
            var sampleSize = 1
            val largestSide = maxOf(bounds.outWidth, bounds.outHeight)
            while (largestSide / sampleSize > maxDim * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: error("Selected file is not a supported image.")
            val scaled = if (decoded.width > maxDim || decoded.height > maxDim) {
                val ratio = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height)
                decoded.scale(
                    width = (decoded.width * ratio).toInt().coerceAtLeast(1),
                    height = (decoded.height * ratio).toInt().coerceAtLeast(1),
                    filter = true
                ).also { if (it !== decoded) decoded.recycle() }
            } else {
                decoded
            }
            val fileName = "custom_${System.currentTimeMillis()}_${sourceUri.toString().hashCode().toUInt()}.jpg"
            val outFile = File(customDir, fileName)
            outFile.outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            scaled.recycle()
            val storedUri = Uri.fromFile(outFile).toString()

            val existingMap = dao.observeMetadataOverrides().first().associateBy { it.trackId }
            tracks.forEach { track ->
                val existing = existingMap[track.id]
                dao.upsertMetadataOverride(
                    TrackMetadataOverrideEntity(
                        trackId = track.id,
                        title = existing?.title ?: track.title,
                        artist = existing?.artist ?: track.artist,
                        album = existing?.album ?: track.album,
                        genre = existing?.genre ?: track.genre,
                        year = existing?.year ?: track.year,
                        customArtUri = storedUri
                    )
                )
            }
            cleanupOrphanedCustomArtworkFiles()
            storedUri
        }
    }

    suspend fun clearCustomArtwork(trackId: String) {
        val existing = dao.observeMetadataOverrides().first().find { it.trackId == trackId } ?: return
        if (existing.title.isBlank() && existing.artist.isBlank() && existing.album.isBlank() && existing.genre.isBlank() && existing.year <= 0) {
            dao.deleteMetadataOverride(trackId)
        } else {
            dao.upsertMetadataOverride(existing.copy(customArtUri = null))
        }
        cleanupOrphanedCustomArtworkFiles()
    }

    suspend fun clearTrackMetadataOverride(trackId: String) {
        dao.deleteMetadataOverride(trackId)
        cleanupOrphanedCustomArtworkFiles()
    }

    suspend fun writeTagsToAudioFiles(
        tracks: List<AudioTrack>,
        payloadProvider: (AudioTrack) -> FileTagPayload
    ): BatchFileWriteSummary = withContext(Dispatchers.IO) {
        AudioTagWriter.writeTagsBatch(context, tracks, payloadProvider)
    }

    private suspend fun cleanupOrphanedCustomArtworkFiles() {
        val customDir = File(context.filesDir, "custom_artwork")
        if (!customDir.exists()) return
        val activePaths = dao.observeMetadataOverrides().first()
            .mapNotNull { it.customArtUri }
            .mapNotNull { uriStr ->
                when {
                    uriStr.startsWith("/") -> File(uriStr).absolutePath
                    else -> runCatching { uriStr.toUri().path?.let { File(it).absolutePath } }.getOrNull()
                }
            }
            .toSet()
        customDir.listFiles()?.forEach { file ->
            if (file.isFile && !activePaths.contains(file.absolutePath)) {
                runCatching { file.delete() }
            }
        }
    }

    suspend fun saveMeasuredReplayGain(track: AudioTrack, gainDb: Float) = withContext(Dispatchers.IO) {
        val safeGain = gainDb.takeIf { it.isFinite() }?.coerceIn(-18.0f, 12.0f) ?: return@withContext
        val existing = dao.getWaveformPeak(track.id)
        val peaksCsv = existing?.peaksCsv ?: WaveformExtractor.encodePeaksCsv(
            WaveformExtractor.fallbackAmplitudes(track.id)
        )
        dao.upsertWaveformPeak(
            WaveformPeakEntity(
                trackId = track.id,
                fileSignature = existing?.fileSignature ?: "${track.sizeBytes}:${track.durationMs}",
                peaksCsv = peaksCsv,
                suggestedGainDb = safeGain,
                replayGainDb = safeGain,
                sampleRateHz = existing?.sampleRateHz ?: track.sampleRateHz ?: 0,
                channelCount = existing?.channelCount ?: track.channelCount ?: 0,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getRawLyricsText(trackId: String): String? = withContext(Dispatchers.IO) {
        dao.observeLyricsForTrack(trackId).first()?.rawLyrics?.takeIf { it.isNotBlank() }
    }

    fun observeTrackLyrics(trackId: String): Flow<TrackLyrics?> {
        return dao.observeLyricsForTrack(trackId).map { entity ->
            entity?.let {
                LyricsParser.parse(
                    rawText = it.rawLyrics,
                    trackId = it.trackId,
                    sourceLabel = it.sourceLabel
                ).copy(offsetMs = it.offsetMs)
            }
        }
    }

    suspend fun saveLyricsOffset(track: AudioTrack, currentLyrics: TrackLyrics?, offsetMs: Int) {
        val clamped = offsetMs.coerceIn(-30_000, 30_000)
        val existing = dao.observeLyricsForTrack(track.id).first()
        if (existing != null) {
            dao.updateLyricsOffset(track.id, clamped)
        } else if (currentLyrics != null) {
            val raw = safeParseUri(track.contentUri)?.let { uri ->
                LyricsParser.extractEmbeddedId3Lyrics(context, uri)
            }
                ?: currentLyrics.lines.joinToString("\n") { line ->
                    val ts = line.timestampMs
                    if (ts != null) {
                        val m = ts / 60_000L
                        val s = (ts % 60_000L) / 1000L
                        val cs = (ts % 1000L) / 10L
                        String.format(Locale.US, "[%02d:%02d.%02d]%s", m, s, cs, line.text)
                    } else {
                        line.text
                    }
                }
            dao.upsertLyrics(
                TrackLyricsEntity(
                    trackId = track.id,
                    rawLyrics = raw,
                    sourceLabel = currentLyrics.sourceLabel,
                    offsetMs = clamped
                )
            )
        }
    }

    suspend fun importLyricsFile(trackId: String, uri: Uri): Result<TrackLyrics> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?.takeIf { it.isNotBlank() }
                ?: error("Selected lyrics file is empty or unreadable.")
            val parsed = LyricsParser.parse(raw, trackId, "Imported .lrc")
            dao.upsertLyrics(
                TrackLyricsEntity(
                    trackId = trackId,
                    rawLyrics = raw,
                    sourceLabel = if (parsed.isSynced) "Synced .lrc" else "Text File",
                    offsetMs = 0
                )
            )
            parsed
        }
    }

    suspend fun loadEmbeddedLyricsIfAvailable(track: AudioTrack): TrackLyrics? = withContext(Dispatchers.IO) {
        val uri = safeParseUri(track.contentUri) ?: return@withContext null
        val raw = LyricsParser.extractEmbeddedId3Lyrics(context, uri)
            ?: return@withContext null
        LyricsParser.parse(raw, track.id, "Embedded ID3")
    }

    suspend fun clearTrackLyrics(trackId: String) {
        dao.deleteLyrics(trackId)
    }

    suspend fun saveEditedLyrics(trackId: String, rawLrcText: String, isSynced: Boolean) {
        dao.upsertLyrics(
            TrackLyricsEntity(
                trackId = trackId,
                rawLyrics = rawLrcText,
                sourceLabel = if (isSynced) "Synced .lrc" else "Studio Text",
                offsetMs = 0
            )
        )
    }

    suspend fun exportLyricsToUri(rawLrcText: String, targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(targetUri)?.bufferedWriter()?.use { writer ->
                writer.write(rawLrcText)
            } ?: error("Unable to open lyrics export destination.")
        }
    }

    suspend fun setTrackRating(trackId: String, rating: Int) {
        dao.updateTrackRatingTransaction(trackId, rating)
    }

    suspend fun setTrackMoodTags(trackId: String, moodTags: List<String>) {
        val csv = moodTags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(",")
        dao.updateTrackMoodTagsTransaction(trackId, csv)
    }

    suspend fun saveTrackResumePosition(trackId: String, positionMs: Long) {
        dao.updateTrackResumePositionTransaction(trackId, positionMs)
    }

    fun observeBookmarksForTrack(trackId: String): Flow<List<TrackBookmark>> {
        return dao.observeBookmarksForTrack(trackId).map { list ->
            list.map {
                TrackBookmark(
                    id = it.id,
                    trackId = it.trackId,
                    positionMs = it.positionMs,
                    label = it.label,
                    createdAt = it.createdAt
                )
            }
        }
    }

    suspend fun addTrackBookmark(trackId: String, positionMs: Long, label: String): Long {
        val safeLabel = label.trim().ifBlank { "Bookmark" }
        return dao.insertBookmark(
            TrackBookmarkEntity(
                trackId = trackId,
                positionMs = positionMs.coerceAtLeast(0L),
                label = safeLabel
            )
        )
    }

    suspend fun deleteTrackBookmark(bookmarkId: Long) {
        dao.deleteBookmark(bookmarkId)
    }
}
