package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.ErrorLogEntity
import com.example.data.local.SonicBloomDao
import com.example.data.model.ErrorCause
import com.example.data.model.ErrorLogEntry
import com.example.data.model.ErrorLogExportFormat
import com.example.data.model.ErrorSeverity
import com.example.data.model.ErrorStatus
import com.example.ui.util.ErrorLogExportCodec
import com.example.ui.util.PrivacyRedactor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import com.example.diagnostics.ErrorLogWriter

class ErrorLogRepository(
    context: Context,
    private val dao: SonicBloomDao
) : ErrorLogWriter {
    private val appContext: Context = context.applicationContext ?: context
    private val json = Json { ignoreUnknownKeys = true }

    val errorLogs: Flow<List<ErrorLogEntry>> = dao.observeErrorLogs().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun getAllSnapshot(): List<ErrorLogEntry> = withContext(Dispatchers.IO) {
        dao.getAllErrorLogsSnapshot().map { it.toDomain() }
    }

    override suspend fun logEntry(entry: ErrorLogEntry): Long = withContext(Dispatchers.IO) {
        val redacted = PrivacyRedactor.redactEntry(entry)
        val cutoffMs = redacted.timestampMs - (MAX_LOG_AGE_DAYS.toLong() * MILLIS_PER_DAY)
        dao.insertErrorLogAndEnforceRetention(
            entity = redacted.toEntity(),
            cutoffMs = cutoffMs,
            keepCount = MAX_LOG_ENTRIES
        )
    }

    suspend fun updateStatus(id: Long, status: ErrorStatus) = withContext(Dispatchers.IO) {
        dao.updateErrorLogStatus(id, status.name)
    }

    suspend fun deleteEntry(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteErrorLogById(id)
    }

    suspend fun clearResolved() = withContext(Dispatchers.IO) {
        dao.deleteErrorLogsByStatus(ErrorStatus.RESOLVED.name)
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        dao.clearAllErrorLogs()
    }

    suspend fun enforceRetention(
        nowMs: Long = System.currentTimeMillis(),
        maxEntries: Int = MAX_LOG_ENTRIES,
        maxAgeDays: Int = MAX_LOG_AGE_DAYS
    ) = withContext(Dispatchers.IO) {
        val cutoffMs = nowMs - (maxAgeDays.toLong() * MILLIS_PER_DAY)
        dao.deleteErrorLogsOlderThan(cutoffMs)
        dao.trimErrorLogsBeyondLimit(maxEntries.coerceAtLeast(1))
    }

    suspend fun writeExportToUri(
        uri: Uri,
        entries: List<ErrorLogEntry>,
        format: ErrorLogExportFormat
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val content = when (format) {
                ErrorLogExportFormat.JSON -> ErrorLogExportCodec.encodeJson(entries)
                ErrorLogExportFormat.TEXT -> ErrorLogExportCodec.encodePlainText(entries)
            }
            appContext.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Unable to open destination file stream.")
        }
    }

    fun cleanupSharedLogsCache() {
        runCatching {
            val shareDir = File(appContext.cacheDir, SHARED_LOGS_DIR)
            if (shareDir.exists()) {
                shareDir.listFiles()?.forEach { old -> old.delete() }
            }
        }
    }

    suspend fun createShareableLogFile(
        entries: List<ErrorLogEntry>,
        format: ErrorLogExportFormat
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            cleanupSharedLogsCache()
            val shareDir = File(appContext.cacheDir, SHARED_LOGS_DIR).apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val outFile = File(shareDir, "sonicbloom_diagnostics_$stamp.${format.extension}")
            val content = when (format) {
                ErrorLogExportFormat.JSON -> ErrorLogExportCodec.encodeJson(entries)
                ErrorLogExportFormat.TEXT -> ErrorLogExportCodec.encodePlainText(entries)
            }
            outFile.writeText(content, Charsets.UTF_8)
            FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                outFile
            )
        }
    }

    private fun ErrorLogEntity.toDomain(): ErrorLogEntry {
        val decodedSteps = runCatching {
            json.decodeFromString<List<String>>(stepsJson)
        }.getOrDefault(emptyList())
        return ErrorLogEntry(
            id = id,
            timestampMs = timestampMs,
            appVersion = appVersion,
            deviceModel = deviceModel,
            osVersion = osVersion,
            severity = runCatching { ErrorSeverity.valueOf(severity) }.getOrDefault(ErrorSeverity.ERROR),
            status = runCatching { ErrorStatus.valueOf(status) }.getOrDefault(ErrorStatus.NEW),
            likelyCause = runCatching { ErrorCause.valueOf(likelyCause) }.getOrDefault(ErrorCause.UNKNOWN),
            component = component,
            errorType = errorType,
            message = message,
            stackTrace = stackTrace,
            contextSummary = contextSummary,
            stepsToReproduce = decodedSteps
        )
    }

    private fun ErrorLogEntry.toEntity(): ErrorLogEntity {
        return ErrorLogEntity(
            id = id,
            timestampMs = timestampMs,
            appVersion = appVersion,
            deviceModel = deviceModel,
            osVersion = osVersion,
            severity = severity.name,
            status = status.name,
            likelyCause = likelyCause.name,
            component = component,
            errorType = errorType,
            message = message,
            stackTrace = stackTrace,
            contextSummary = contextSummary,
            stepsJson = json.encodeToString(stepsToReproduce)
        )
    }

    companion object {
        const val MAX_LOG_ENTRIES = 500
        const val MAX_LOG_AGE_DAYS = 30
        private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
        private const val SHARED_LOGS_DIR = "shared_logs"
    }
}
