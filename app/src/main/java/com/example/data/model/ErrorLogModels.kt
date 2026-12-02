package com.example.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ErrorSeverity(val displayName: String) {
    FATAL("Fatal"),
    ERROR("Error"),
    WARNING("Warning")
}

@Serializable
enum class ErrorCause(val displayName: String) {
    APP("App"),
    DEVICE("Device"),
    NETWORK("Network"),
    THIRD_PARTY_SERVICE("3rd-Party Service"),
    UNKNOWN("Unknown")
}

@Serializable
enum class ErrorStatus(val displayName: String) {
    NEW("New"),
    OPEN("Open"),
    RESOLVED("Resolved"),
    IGNORED("Ignored")
}

enum class ErrorLogExportFormat(
    val displayName: String,
    val mimeType: String,
    val extension: String
) {
    JSON("JSON (.json)", "application/json", "json"),
    TEXT("Plain Text (.txt)", "text/plain", "txt")
}

@Serializable
data class ErrorLogEntry(
    val id: Long = 0L,
    val timestampMs: Long,
    val appVersion: String,
    val deviceModel: String,
    val osVersion: String,
    val severity: ErrorSeverity,
    val status: ErrorStatus = ErrorStatus.NEW,
    val likelyCause: ErrorCause,
    val component: String,
    val errorType: String,
    val message: String,
    val stackTrace: String,
    val contextSummary: String,
    val stepsToReproduce: List<String> = emptyList()
) {
    val isUnresolved: Boolean
        get() = status == ErrorStatus.NEW || status == ErrorStatus.OPEN
}

data class ErrorLogFilter(
    val query: String = "",
    val severity: ErrorSeverity? = null,
    val status: ErrorStatus? = null,
    val likelyCause: ErrorCause? = null
) {
    val hasActiveFilters: Boolean
        get() = query.isNotBlank() || severity != null || status != null || likelyCause != null
}
