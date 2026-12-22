package com.example.data.repository

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import com.example.SonicBloomApplication
import com.example.data.local.SonicBloomDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.yield

class WaveformPreIndexWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val repo = (applicationContext as? SonicBloomApplication)?.container?.musicLibraryRepository
            ?: run {
                val db = SonicBloomDatabase.getInstance(applicationContext)
                MusicLibraryRepository(applicationContext, db.sonicBloomDao(), db)
            }

        val tracks = repo.allTracks.first()
        if (tracks.isEmpty()) return Result.success()

        val cachedIds = repo.getCachedWaveformTrackIds().toSet()
        val pending = tracks.filterNot { cachedIds.contains(it.id) }.take(90)
        if (pending.isEmpty()) return Result.success()

        for (track in pending) {
            kotlin.coroutines.coroutineContext.ensureActive()
            if (isStopped) return Result.retry()
            if (repo.isBackgroundIndexingConstrained()) {
                return Result.retry()
            }
            repo.getOrExtractWaveform(track)
            yield()
            delay(300L)
        }
        return Result.success()
    }

    companion object {
        const val UNIQUE_WORK_NAME = "waveform_preindex"

        fun buildConstraints(): Constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .setRequiresCharging(true)
            .build()

        fun buildWorkRequest(): OneTimeWorkRequest =
            OneTimeWorkRequestBuilder<WaveformPreIndexWorker>()
                .setConstraints(buildConstraints())
                .build()
    }
}
