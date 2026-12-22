package com.example.data.repository

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.core.net.toUri
import com.example.data.local.SonicBloomDao
import com.example.data.local.WaveformPeakEntity
import com.example.data.model.AudioTrack
import com.example.data.model.WaveformData
import com.example.ui.util.AudioTagInspector
import com.example.ui.util.WaveformExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlin.coroutines.coroutineContext

internal class WaveformIndexer(
    private val context: Context,
    private val dao: SonicBloomDao
) {
    suspend fun getOrExtractWaveform(track: AudioTrack): WaveformData = withContext(Dispatchers.IO) {
        val signature = "${track.sizeBytes}_${track.durationMs}"
        val cached = dao.getWaveformPeak(track.id)
        val parsedUri = track.contentUri.takeIf { it.isNotBlank() }?.let { runCatching { it.toUri() }.getOrNull() }
        if (cached != null && cached.fileSignature == signature) {
            val decoded = WaveformExtractor.decodePeaksCsv(cached.peaksCsv)
            if (decoded.isNotEmpty()) {
                val albumGain = parsedUri?.let { uri ->
                    runCatching {
                        AudioTagInspector.extractReplayGainAndFormat(context, uri).albumReplayGainDb
                    }.getOrNull()
                }
                val safeReplay = cached.replayGainDb?.takeIf { it.isFinite() }
                val safeSuggested = WaveformExtractor.resolveEffectiveGainDb(
                    safeReplay,
                    cached.suggestedGainDb
                )
                return@withContext WaveformData(
                    trackId = track.id,
                    amplitudes = decoded,
                    isRealPcm = true,
                    suggestedGainDb = safeSuggested,
                    replayGainDb = safeReplay,
                    sampleRateHz = cached.sampleRateHz.takeIf { it > 0 },
                    channelCount = cached.channelCount.takeIf { it > 0 },
                    albumReplayGainDb = albumGain?.takeIf { it.isFinite() }
                )
            }
        }

        val extracted = parsedUri?.let { uri ->
            WaveformExtractor.extractFromAudioUri(
                context = context,
                uri = uri,
                durationMs = track.durationMs
            )
        }
        if (extracted != null && extracted.amplitudes.isNotEmpty()) {
            val safeGain = extracted.suggestedGainDb.takeIf { it.isFinite() } ?: 0f
            val safeReplay = extracted.replayGainDb?.takeIf { it.isFinite() }
            dao.upsertWaveformPeak(
                WaveformPeakEntity(
                    trackId = track.id,
                    fileSignature = signature,
                    peaksCsv = WaveformExtractor.encodePeaksCsv(extracted.amplitudes),
                    suggestedGainDb = safeGain,
                    replayGainDb = safeReplay,
                    sampleRateHz = extracted.sampleRateHz ?: 0,
                    channelCount = extracted.channelCount ?: 0
                )
            )
            WaveformData(
                trackId = track.id,
                amplitudes = extracted.amplitudes,
                isRealPcm = true,
                suggestedGainDb = safeGain,
                replayGainDb = safeReplay,
                sampleRateHz = extracted.sampleRateHz,
                channelCount = extracted.channelCount,
                albumReplayGainDb = extracted.albumReplayGainDb?.takeIf { it.isFinite() }
            )
        } else {
            val techInfo = parsedUri?.let { uri ->
                AudioTagInspector.extractReplayGainAndFormat(
                    context = context,
                    uri = uri
                )
            }
            val safeReplay = techInfo?.replayGainDb?.takeIf { it.isFinite() }
            WaveformData(
                trackId = track.id,
                amplitudes = WaveformExtractor.fallbackAmplitudes(track.id),
                isRealPcm = false,
                suggestedGainDb = safeReplay ?: 0f,
                replayGainDb = safeReplay,
                sampleRateHz = techInfo?.sampleRateHz,
                channelCount = techInfo?.channelCount,
                albumReplayGainDb = techInfo?.albumReplayGainDb?.takeIf { it.isFinite() }
            )
        }
    }

    suspend fun getCachedGainsForAlbumTracks(trackIds: List<String>): List<Float> = withContext(Dispatchers.IO) {
        if (trackIds.isEmpty()) return@withContext emptyList()
        trackIds.mapNotNull { id ->
            dao.getWaveformPeak(id)?.let { peak ->
                WaveformExtractor.resolveEffectiveGainDb(peak.replayGainDb, peak.suggestedGainDb)
            }
        }
    }

    suspend fun getTrackNormalizationGainDb(trackId: String): Float = withContext(Dispatchers.IO) {
        val peak = dao.getWaveformPeak(trackId) ?: return@withContext 0f
        WaveformExtractor.resolveEffectiveGainDb(peak.replayGainDb, peak.suggestedGainDb)
    }

    fun isBackgroundIndexingConstrained(): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        if (powerManager.isPowerSaveMode) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (powerManager.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE) {
                return true
            }
        }
        return false
    }

    suspend fun runIdleWaveformPreIndex(
        tracks: List<AudioTrack>,
        shouldPause: () -> Boolean,
        onStatusChanged: (isRunning: Boolean) -> Unit
    ) = withContext(Dispatchers.IO) {
        if (tracks.isEmpty()) return@withContext
        val cachedIds = dao.getCachedWaveformTrackIds().toSet()
        val pending = tracks.filter { !cachedIds.contains(it.id) }.take(90)
        if (pending.isEmpty()) return@withContext

        onStatusChanged(true)
        try {
            delay(1200L)
            for (track in pending) {
                coroutineContext.ensureActive()
                while (shouldPause() || isBackgroundIndexingConstrained()) {
                    coroutineContext.ensureActive()
                    delay(if (isBackgroundIndexingConstrained()) 2000L else 500L)
                }
                getOrExtractWaveform(track)
                yield()
                delay(450L)
            }
        } finally {
            onStatusChanged(false)
        }
    }
}
