package com.example

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.PreferencesRepository
import com.example.data.local.SonicBloomDatabase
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
        studioPreferencesSnapshotProvider = { preferencesRepository.preferences.first() },
        restoreStudioPreferences = { presets, genreBindings, audioMemory, collectionOverrides, savedLoops, bookmarkNotes ->
            preferencesRepository.restoreStudioPreferencesFromBackup(
                customThemePresets = presets,
                genreEqBindings = genreBindings,
                perTrackAudioMemory = audioMemory,
                collectionThemeOverrides = collectionOverrides,
                savedAbLoops = savedLoops,
                bookmarkNotes = bookmarkNotes
            )
        },
        restorePhase18Preferences = { playlistOverrides, trackLinerNotes, pinnedPlaylistIds ->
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
        onBackupExported = { ts -> preferencesRepository.setLastBackupTimestampMs(ts) }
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
