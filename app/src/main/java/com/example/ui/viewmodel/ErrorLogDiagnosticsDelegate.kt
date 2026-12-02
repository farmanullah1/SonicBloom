package com.example.ui.viewmodel

import android.net.Uri
import com.example.data.model.ErrorCause
import com.example.data.model.ErrorLogEntry
import com.example.data.model.ErrorLogExportFormat
import com.example.data.model.ErrorLogFilter
import com.example.data.model.ErrorSeverity
import com.example.data.model.ErrorStatus
import com.example.data.repository.ErrorLogRepository
import com.example.diagnostics.AppErrorLogger
import com.example.ui.util.ErrorLogExportCodec
import com.example.ui.util.ErrorLogFilterEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal class ErrorLogDiagnosticsDelegate(
    private val scope: CoroutineScope,
    private val errorLogRepository: ErrorLogRepository,
    private val emitEvent: suspend (UiEvent) -> Unit
) {
    private val filterFlow = MutableStateFlow(ErrorLogFilter())
    val errorLogFilter: StateFlow<ErrorLogFilter> = filterFlow.asStateFlow()

    val errorLogs: StateFlow<List<ErrorLogEntry>> = errorLogRepository.errorLogs
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val filteredErrorLogs: StateFlow<List<ErrorLogEntry>> = combine(
        errorLogs,
        filterFlow
    ) { logs, filter ->
        ErrorLogFilterEngine.filter(logs, filter)
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val unresolvedErrorCount: StateFlow<Int> = errorLogs
        .map { logs -> logs.count { it.isUnresolved } }
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = 0
        )

    fun updateSearchQuery(query: String) {
        filterFlow.value = filterFlow.value.copy(query = query)
    }

    fun toggleSeverityFilter(severity: ErrorSeverity?) {
        val current = filterFlow.value.severity
        filterFlow.value = filterFlow.value.copy(
            severity = if (current == severity) null else severity
        )
    }

    fun toggleStatusFilter(status: ErrorStatus?) {
        val current = filterFlow.value.status
        filterFlow.value = filterFlow.value.copy(
            status = if (current == status) null else status
        )
    }

    fun toggleCauseFilter(cause: ErrorCause?) {
        val current = filterFlow.value.likelyCause
        filterFlow.value = filterFlow.value.copy(
            likelyCause = if (current == cause) null else cause
        )
    }

    fun clearFilters() {
        filterFlow.value = ErrorLogFilter()
    }

    fun updateStatus(id: Long, status: ErrorStatus) {
        scope.launch {
            runCatching { errorLogRepository.updateStatus(id, status) }
                .onSuccess {
                    emitEvent(UiEvent.ShowMessage("Marked error log as ${status.displayName}."))
                }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "ErrorLog",
                        message = "Failed to update error log status.",
                        throwable = err,
                        severity = ErrorSeverity.WARNING
                    )
                }
        }
    }

    fun deleteEntry(id: Long) {
        scope.launch {
            runCatching { errorLogRepository.deleteEntry(id) }
                .onSuccess { emitEvent(UiEvent.ShowMessage("Deleted error log entry.")) }
        }
    }

    fun clearResolved() {
        scope.launch {
            runCatching { errorLogRepository.clearResolved() }
                .onSuccess { emitEvent(UiEvent.ShowMessage("Cleared resolved error logs.")) }
        }
    }

    fun clearAll() {
        scope.launch {
            runCatching { errorLogRepository.clearAll() }
                .onSuccess { emitEvent(UiEvent.ShowMessage("Cleared all error logs.")) }
        }
    }

    fun formatForClipboard(entries: List<ErrorLogEntry>): String {
        return ErrorLogExportCodec.encodePlainText(entries)
    }

    fun exportToUri(
        entries: List<ErrorLogEntry>,
        format: ErrorLogExportFormat,
        targetUri: Uri
    ) {
        scope.launch {
            errorLogRepository.writeExportToUri(targetUri, entries, format)
                .onSuccess {
                    emitEvent(UiEvent.ShowMessage("Exported ${entries.size} redacted log entry(s)."))
                }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "ErrorLogExport",
                        message = err.localizedMessage ?: "Failed to export error logs.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    emitEvent(
                        UiEvent.ShowMessage(
                            err.localizedMessage ?: "Failed to export error log file.",
                            isError = true
                        )
                    )
                }
        }
    }

    fun prepareShareUri(
        entries: List<ErrorLogEntry>,
        format: ErrorLogExportFormat,
        onReady: (Uri, ErrorLogExportFormat) -> Unit
    ) {
        scope.launch {
            errorLogRepository.createShareableLogFile(entries, format)
                .onSuccess { uri -> onReady(uri, format) }
                .onFailure { err ->
                    AppErrorLogger.logNonFatal(
                        component = "ErrorLogShare",
                        message = err.localizedMessage ?: "Failed to create shareable error log.",
                        throwable = err,
                        severity = ErrorSeverity.ERROR
                    )
                    emitEvent(
                        UiEvent.ShowMessage(
                            err.localizedMessage ?: "Could not prepare log file for sharing.",
                            isError = true
                        )
                    )
                }
        }
    }
}
