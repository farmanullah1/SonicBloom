package com.example.diagnostics

import android.content.Context
import com.example.BuildConfig
import com.example.data.model.ErrorCause
import com.example.data.model.ErrorLogEntry
import com.example.data.model.ErrorSeverity
import com.example.data.model.ErrorStatus
import com.example.data.repository.ErrorLogRepository
import com.example.ui.util.BreadcrumbRecorder
import com.example.ui.util.ErrorCauseClassifier
import com.example.ui.util.ErrorEnvironmentInfo
import com.example.ui.util.PrivacyRedactor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

interface ErrorLogWriter {
    suspend fun logEntry(entry: ErrorLogEntry): Long
}

object AppErrorLogger {

    private const val PENDING_CRASH_FILE = "pending_crash_log.json"

    private val breadcrumbs = BreadcrumbRecorder(maxSteps = 15)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Volatile
    private var crashFilesDir: File? = null

    @Volatile
    private var errorLogWriter: ErrorLogWriter? = null

    @Volatile
    private var crashHandlerInstalled = false

    @Volatile
    private var previousHandler: Thread.UncaughtExceptionHandler? = null

    fun install(
        context: Context,
        errorLogRepository: ErrorLogRepository,
        installCrashHandler: Boolean = true
    ) {
        val cleanContext = context.applicationContext ?: context
        crashFilesDir = cleanContext.filesDir
        errorLogWriter = errorLogRepository

        scope.launch {
            promotePendingCrashIfPresent(cleanContext, errorLogRepository)
            runCatching { errorLogRepository.enforceRetention() }
        }

        if (installCrashHandler && !crashHandlerInstalled) {
            synchronized(this) {
                if (!crashHandlerInstalled) {
                    previousHandler = Thread.getDefaultUncaughtExceptionHandler()
                    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                        handleUncaughtException(thread, throwable, delegateToPrevious = true)
                    }
                    crashHandlerInstalled = true
                }
            }
        }
        recordBreadcrumb("App initialized (v${BuildConfig.VERSION_NAME})")
    }

    fun recordBreadcrumb(action: String) {
        breadcrumbs.record(action)
    }

    fun currentBreadcrumbs(): List<String> = breadcrumbs.snapshot()

    fun clearBreadcrumbsForTest() {
        breadcrumbs.clear()
    }

    fun logNonFatal(
        component: String,
        message: String,
        throwable: Throwable? = null,
        severity: ErrorSeverity = ErrorSeverity.ERROR,
        contextSummary: String = "",
        errorCodeHint: String = "",
        likelyCauseOverride: ErrorCause? = null
    ) {
        val entry = buildEntry(
            severity = severity,
            component = component,
            message = message,
            throwable = throwable,
            contextSummary = contextSummary,
            errorCodeHint = errorCodeHint,
            likelyCauseOverride = likelyCauseOverride
        )
        val writer = errorLogWriter ?: return
        scope.launch {
            runCatching { writer.logEntry(entry) }
        }
    }

    fun handleUncaughtException(
        thread: Thread,
        throwable: Throwable,
        delegateToPrevious: Boolean = true
    ) {
        val threadContext = "Uncaught exception on thread '${thread.name}'"
        val entry = buildEntry(
            severity = ErrorSeverity.FATAL,
            component = "UncaughtCrash",
            message = throwable.localizedMessage?.takeIf { it.isNotBlank() }
                ?: throwable.javaClass.simpleName
                ?: "Uncaught fatal exception",
            throwable = throwable,
            contextSummary = threadContext,
            errorCodeHint = throwable.javaClass.name
        )

        val filesDir = crashFilesDir
        val fallbackFile = filesDir?.let { File(it, PENDING_CRASH_FILE) }
        val encoded = runCatching { json.encodeToString(entry) }.getOrNull()
        if (fallbackFile != null && encoded != null) {
            runCatching {
                val tmpFile = File(filesDir, "$PENDING_CRASH_FILE.tmp")
                tmpFile.writeText(encoded, Charsets.UTF_8)
                if (!tmpFile.renameTo(fallbackFile)) {
                    fallbackFile.writeText(encoded, Charsets.UTF_8)
                    runCatching { tmpFile.delete() }
                }
            }
        }

        val writer = errorLogWriter
        if (writer != null) {
            scope.launch {
                val persisted = runCatching {
                    writer.logEntry(entry)
                    true
                }.getOrDefault(false)
                if (persisted) {
                    runCatching { fallbackFile?.delete() }
                }
            }
        }

        if (delegateToPrevious) {
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    suspend fun promotePendingCrashIfPresent(
        context: Context,
        repo: ErrorLogRepository
    ): Boolean {
        val pendingFile = File(context.filesDir, PENDING_CRASH_FILE)
        if (!pendingFile.exists()) return false
        return runCatching {
            val raw = pendingFile.readText(Charsets.UTF_8)
            val parsed = json.decodeFromString<ErrorLogEntry>(raw)
            repo.logEntry(PrivacyRedactor.redactEntry(parsed))
            pendingFile.delete()
            true
        }.getOrElse {
            runCatching { pendingFile.delete() }
            false
        }
    }

    internal fun buildEntry(
        severity: ErrorSeverity,
        component: String,
        message: String,
        throwable: Throwable? = null,
        contextSummary: String = "",
        errorCodeHint: String = "",
        likelyCauseOverride: ErrorCause? = null,
        timestampMs: Long = System.currentTimeMillis()
    ): ErrorLogEntry {
        val cleanMessage = PrivacyRedactor.redact(
            message.ifBlank { throwable?.javaClass?.simpleName ?: "Unknown error" },
            maxLength = 1000
        )
        val stackTrace = PrivacyRedactor.formatThrowableStackTrace(throwable)
        val cleanContext = PrivacyRedactor.redact(contextSummary, maxLength = 800)
        val cleanComponent = PrivacyRedactor.redact(component.ifBlank { "App" }, maxLength = 120)
        val errorType = throwable?.javaClass?.simpleName?.takeIf { it.isNotBlank() }
            ?: errorCodeHint.ifBlank { severity.displayName }

        val likelyCause = likelyCauseOverride ?: ErrorCauseClassifier.classify(
            throwable = throwable,
            errorCodeHint = errorCodeHint,
            component = cleanComponent,
            message = cleanMessage,
            stackTrace = stackTrace
        )

        val steps = breadcrumbs.snapshot().ifEmpty {
            listOfNotNull(
                cleanContext.takeIf { it.isNotBlank() }?.let { "Context: $it" }
            )
        }

        val entry = ErrorLogEntry(
            timestampMs = timestampMs,
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            deviceModel = ErrorEnvironmentInfo.deviceModel(),
            osVersion = ErrorEnvironmentInfo.osVersion(),
            severity = severity,
            status = ErrorStatus.NEW,
            likelyCause = likelyCause,
            component = cleanComponent,
            errorType = PrivacyRedactor.redact(errorType, maxLength = 160),
            message = cleanMessage,
            stackTrace = stackTrace,
            contextSummary = cleanContext,
            stepsToReproduce = PrivacyRedactor.redactSteps(steps)
        )
        return PrivacyRedactor.redactEntry(entry)
    }
}
