package com.example

import android.app.Application
import android.content.Context
import com.example.data.local.PreferencesRepository
import com.example.data.local.SonicBloomDatabase
import com.example.data.repository.ErrorLogRepository
import com.example.data.repository.MusicLibraryRepository
import com.example.diagnostics.AppErrorLogger
import com.example.playback.AudioEffectManager
import com.example.playback.PlaybackController
import com.example.playback.StereoBalanceAudioProcessor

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
        database = database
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

class SonicBloomApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        AppErrorLogger.install(this, container.errorLogRepository)
    }
}
