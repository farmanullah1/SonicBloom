package com.example

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.PreferencesRepository
import com.example.data.local.SonicBloomDatabase
import com.example.data.repository.BackupPreferenceHooks
import com.example.data.repository.ErrorLogRepository
import com.example.data.repository.MusicLibraryRepository
import com.example.diagnostics.AppErrorLogger
import com.example.playback.AudioEffectManager
import com.example.playback.PlaybackController
import com.example.playback.StereoBalanceAudioProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

class AppContainer(application: Application) {
    val appContext: Context = application.applicationContext
    val database: SonicBloomDatabase = SonicBloomDatabase.getInstance(application)
    val preferencesRepository: PreferencesRepository = PreferencesRepository(application)
    val errorLogRepository: ErrorLogRepository = ErrorLogRepository(
        context = application,
        dao = database.sonicBloomDao()
    )
    val musicLibraryRepository: MusicLibraryRepository = MusicLibraryRepository(
        context = application,
        dao = database.sonicBloomDao(),
        database = database,
        backupHooks = BackupPreferenceHooks(
            snapshotProvider = { preferencesRepository.preferences.first() },
            restoreStudio = { presets, genreBindings, audioMemory, collectionOverrides, savedLoops, bookmarkNotes ->
                preferencesRepository.restoreStudioPreferencesFromBackup(
                    customThemePresets = presets,
                    genreEqBindings = genreBindings,
                    perTrackAudioMemory = audioMemory,
                    collectionThemeOverrides = collectionOverrides,
                    savedAbLoops = savedLoops,
                    bookmarkNotes = bookmarkNotes
                )
            },
            restorePhase18 = { playlistOverrides, trackLinerNotes, pinnedPlaylistIds ->
                preferencesRepository.restoreStudioPreferencesFromBackup(
                    customThemePresets = emptyList(),
                    genreEqBindings = emptyMap(),
                    perTrackAudioMemory = emptyMap(),
                    collectionThemeOverrides = emptyMap(),
                    savedAbLoops = emptyMap(),
                    bookmarkNotes = emptyMap(),
                    playlistOverrides = playlistOverrides,
                    trackLinerNotes = trackLinerNotes,
                    pinnedPlaylistIds = pinnedPlaylistIds
                )
            },
            restorePhase22 = { curve, fadeOnPause, tube, room, tags, historyTs, silenceAware ->
                preferencesRepository.restorePhase22PreferencesFromBackup(
                    crossfadeCurvePreset = curve,
                    fadeOnPauseEnabled = fadeOnPause,
                    tubeWarmthStrength = tube,
                    roomAmbienceStrength = room,
                    albumTags = tags,
                    historyTimestamps = historyTs,
                    silenceAwareTransitionsEnabled = silenceAware
                )
            },
            restorePhase23 = { loudnessMatched, subBassCutoffHz, spatialPreset ->
                preferencesRepository.restorePhase23PreferencesFromBackup(
                    loudnessMatchedEqAb = loudnessMatched,
                    subBassMonoCutoffHz = subBassCutoffHz,
                    spatialSoundstagePreset = spatialPreset
                )
            },
            restorePhase24 = { tiltEqDb, volumeCapDb, swapChannels, phaseInvert, slotA, slotB, moodLock, skippedArtists ->
                preferencesRepository.restorePhase24PreferencesFromBackup(
                    tiltEqDb = tiltEqDb,
                    volumeCapDb = volumeCapDb,
                    stereoSwapChannels = swapChannels,
                    phaseInvertEnabled = phaseInvert,
                    eqSnapshotSlotA = slotA,
                    eqSnapshotSlotB = slotB,
                    radioMoodLock = moodLock,
                    radioSkippedArtists = skippedArtists
                )
            },
            restorePhase25 = { payload ->
                preferencesRepository.restorePhase25PreferencesFromBackup(payload)
            },
            restorePhase26 = { payload ->
                preferencesRepository.restorePhase26PreferencesFromBackup(payload)
            },
            onBackupExported = { ts -> preferencesRepository.setLastBackupTimestampMs(ts) },
            onBackupBaselineExported = { baseline -> preferencesRepository.setBackupExportBaseline(baseline) }
        )
    )
    val stereoBalanceAudioProcessor: StereoBalanceAudioProcessor = StereoBalanceAudioProcessor()
    val audioEffectManager: AudioEffectManager = AudioEffectManager(stereoBalanceAudioProcessor)
    val playbackController: PlaybackController = PlaybackController(
        context = application,
        libraryRepository = musicLibraryRepository,
        preferencesRepository = preferencesRepository,
        stereoBalanceAudioProcessor = stereoBalanceAudioProcessor,
        audioEffectManager = audioEffectManager
    )
}

class SonicBloomApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        AppErrorLogger.install(this, container.errorLogRepository)
        appScope.launch {
            container.errorLogRepository.cleanupSharedLogsCache()
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.18)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, COIL_DISK_CACHE_DIR))
                    .maxSizeBytes(COIL_DISK_CACHE_MAX_BYTES)
                    .build()
            }
            .respectCacheHeaders(false)
            .build()
    }

    companion object {
        const val COIL_DISK_CACHE_DIR = "coil_image_cache"
        private const val COIL_DISK_CACHE_MAX_BYTES = 48L * 1024L * 1024L
    }
}
