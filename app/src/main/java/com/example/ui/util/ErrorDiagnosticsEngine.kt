package com.example.ui.util

import android.os.Build
import com.example.data.model.ErrorCause
import com.example.data.model.ErrorLogEntry
import com.example.data.model.ErrorLogFilter
import com.example.data.model.ErrorSeverity
import com.example.data.model.ErrorStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object PrivacyRedactor {

    private val contentOrFileUriRegex = Regex("""(?i)\b(?:content|file)://[^\s"'<>)\]]+""")
    private val httpUrlRegex = Regex("""(?i)\bhttps?://[^\s"'<>)\]]+""")
    private val storagePathRegex = Regex("""(?:/storage/emulated/\d+|/storage/[^/\s]+|/sdcard|/mnt/[^\s/:]+|/data/(?:user/\d+|data)/[^\s/:]+)(?:/[^\s"'<>)\]]*)?""")
    private val emailRegex = Regex("""\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b""")
    private val bearerOrSecretRegex = Regex("""(?i)\b(bearer\s+[A-Za-z0-9._\-~+/]+=*|(?:api[_-]?key|token|secret|password|auth(?:orization)?)\s*[:=]\s*[^\s,;]+)""")
    private val ipv4Regex = Regex("""\b(?:(?:25[0-5]|2[0-4]\d|[01]?\d\d?)\.){3}(?:25[0-5]|2[0-4]\d|[01]?\d\d?)\b""")
    private val ipv6Regex = Regex("""\b(?:[0-9a-fA-F]{1,4}:){2,7}[0-9a-fA-F]{1,4}\b""")

    fun redact(input: String?, maxLength: Int = 2000): String {
        if (input.isNullOrBlank()) return ""
        var out = input
        out = contentOrFileUriRegex.replace(out, "<uri-redacted>")
        out = httpUrlRegex.replace(out, "<url-redacted>")
        out = storagePathRegex.replace(out, "<path-redacted>")
        out = emailRegex.replace(out, "<email-redacted>")
        out = bearerOrSecretRegex.replace(out, "<secret-redacted>")
        out = ipv4Regex.replace(out, "<ip-redacted>")
        out = ipv6Regex.replace(out, "<ip-redacted>")
        out = out.trim()
        return if (out.length > maxLength) {
            out.take(maxLength) + "\n…[truncated]"
        } else {
            out
        }
    }

    fun redactSteps(steps: List<String>): List<String> {
        return steps
            .map { redact(it, maxLength = 220).replace('\n', ' ').trim() }
            .filter { it.isNotBlank() }
    }

    fun formatThrowableStackTrace(throwable: Throwable?): String {
        if (throwable == null) return ""
        val sw = StringWriter()
        val pw = PrintWriter(sw)
        throwable.printStackTrace(pw)
        pw.flush()
        return redact(sw.toString(), maxLength = 8000)
    }

    fun coarsenDeviceModel(deviceModel: String?): String {
        val raw = deviceModel.orEmpty().trim()
        if (raw.isBlank()) return "Android Device"
        val exactModel = Build.MODEL.orEmpty().trim()
        if (exactModel.isNotBlank() && raw.contains(exactModel, ignoreCase = true)) {
            val brand = Build.MANUFACTURER.orEmpty().trim()
            return if (brand.isNotBlank()) {
                "${brand.replaceFirstChar { ch -> ch.uppercase(Locale.US) }} Device"
            } else {
                "Android Device"
            }
        }
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        return when {
            manufacturer.isNotBlank() && raw.startsWith(manufacturer, ignoreCase = true) ->
                "${manufacturer.replaceFirstChar { ch -> ch.uppercase(Locale.US) }} Device"
            raw.matches(Regex("""^[A-Za-z0-9_-]{1,24} Device$""")) -> raw
            else -> "Android Device"
        }
    }

    fun redactEntry(entry: ErrorLogEntry): ErrorLogEntry {
        return entry.copy(
            deviceModel = coarsenDeviceModel(entry.deviceModel),
            component = redact(entry.component, maxLength = 120),
            errorType = redact(entry.errorType, maxLength = 160),
            message = redact(entry.message, maxLength = 1000),
            stackTrace = redact(entry.stackTrace, maxLength = 8000),
            contextSummary = redact(entry.contextSummary, maxLength = 800),
            stepsToReproduce = redactSteps(entry.stepsToReproduce)
        )
    }
}

object ErrorCauseClassifier {

    fun classify(
        throwable: Throwable? = null,
        errorCodeHint: String = "",
        component: String = "",
        message: String = "",
        stackTrace: String = ""
    ): ErrorCause {
        val combined = buildString {
            append(throwable?.javaClass?.name.orEmpty()).append(' ')
            append(throwable?.cause?.javaClass?.name.orEmpty()).append(' ')
            append(errorCodeHint).append(' ')
            append(component).append(' ')
            append(message).append(' ')
            append(stackTrace.take(1500))
        }.lowercase(Locale.US)

        if (combined.contains("unknownhostexception") ||
            combined.contains("sockettimeoutexception") ||
            combined.contains("connectexception") ||
            combined.contains("sslexception") ||
            combined.contains("network") ||
            combined.contains("http_") ||
            combined.contains("error_code_io_network")
        ) {
            return ErrorCause.NETWORK
        }

        if (combined.contains("mediacodec") ||
            combined.contains("audiotrack") ||
            combined.contains("audiomanager") ||
            combined.contains("audioeffect") ||
            combined.contains("equalizer") ||
            combined.contains("bassboost") ||
            combined.contains("virtualizer") ||
            combined.contains("loudnessenhancer") ||
            combined.contains("outofmemoryerror") ||
            combined.contains("enospc") ||
            combined.contains("no space left") ||
            combined.contains("securityexception") ||
            combined.contains("io_no_permission") ||
            combined.contains("io_file_not_found") ||
            combined.contains("audio hardware") ||
            combined.contains("bluetooth")
        ) {
            return ErrorCause.DEVICE
        }

        if (combined.contains("deadobjectexception") ||
            combined.contains("remoteexception") ||
            combined.contains("androidx.media3") ||
            combined.contains("coil") ||
            combined.contains("mediastore") ||
            combined.contains("mediadrm") ||
            combined.contains("serviceconnection") ||
            combined.contains("error_code_decoding")
        ) {
            return ErrorCause.THIRD_PARTY_SERVICE
        }

        if (throwable is NullPointerException ||
            throwable is IllegalStateException ||
            throwable is IllegalArgumentException ||
            throwable is IndexOutOfBoundsException ||
            throwable is ConcurrentModificationException ||
            combined.contains("sqliteexception") ||
            combined.contains("serializationexception") ||
            combined.contains("com.example.") ||
            combined.contains("com.sonicbloom.player.") ||
            combined.contains("nullpointerexception") ||
            combined.contains("illegalstateexception") ||
            combined.contains("illegalargumentexception")
        ) {
            return ErrorCause.APP
        }

        return ErrorCause.UNKNOWN
    }
}

class BreadcrumbRecorder(private val maxSteps: Int = 15) {
    private val lock = Any()
    private val steps = ArrayDeque<String>(maxSteps)

    fun record(action: String) {
        val sanitized = PrivacyRedactor.redact(action, maxLength = 200)
            .replace('\n', ' ')
            .trim()
        if (sanitized.isBlank()) return
        val timestamp = formatShortTime(System.currentTimeMillis())
        val entry = "$timestamp — $sanitized"
        synchronized(lock) {
            if (steps.size >= maxSteps) {
                steps.removeFirst()
            }
            steps.addLast(entry)
        }
    }

    fun snapshot(): List<String> = synchronized(lock) {
        steps.toList()
    }

    fun clear() {
        synchronized(lock) {
            steps.clear()
        }
    }

    private fun formatShortTime(timestampMs: Long): String {
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        return fmt.format(Date(timestampMs))
    }
}

object ErrorEnvironmentInfo {
    fun deviceModel(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val coarse = if (manufacturer.isBlank()) {
            "Android Device"
        } else {
            "${manufacturer.replaceFirstChar { ch -> ch.uppercase(Locale.US) }} Device"
        }
        return PrivacyRedactor.redact(coarse, maxLength = 80)
    }

    fun osVersion(): String {
        val release = Build.VERSION.RELEASE.orEmpty().ifBlank { "Unknown" }
        return "Android $release (API ${Build.VERSION.SDK_INT})"
    }
}

object ErrorLogFilterEngine {
    fun filter(entries: List<ErrorLogEntry>, filter: ErrorLogFilter): List<ErrorLogEntry> {
        val query = filter.query.trim().lowercase(Locale.US)
        return entries.filter { entry ->
            val matchesSeverity = filter.severity == null || entry.severity == filter.severity
            val matchesStatus = filter.status == null || entry.status == filter.status
            val matchesCause = filter.likelyCause == null || entry.likelyCause == filter.likelyCause
            val matchesQuery = query.isEmpty() ||
                entry.message.lowercase(Locale.US).contains(query) ||
                entry.component.lowercase(Locale.US).contains(query) ||
                entry.errorType.lowercase(Locale.US).contains(query) ||
                entry.contextSummary.lowercase(Locale.US).contains(query) ||
                entry.stackTrace.lowercase(Locale.US).contains(query) ||
                entry.stepsToReproduce.any { it.lowercase(Locale.US).contains(query) }
            matchesSeverity && matchesStatus && matchesCause && matchesQuery
        }
    }
}

@Serializable
private data class ErrorLogExportBundle(
    val exportedAtUtc: String,
    val totalEntries: Int,
    val entries: List<ErrorLogEntry>
)

object ErrorLogExportCodec {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    fun formatTimestampUtc(timestampMs: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(timestampMs))
    }

    fun encodeJson(entries: List<ErrorLogEntry>, exportedAtMs: Long = System.currentTimeMillis()): String {
        val redacted = entries.map { PrivacyRedactor.redactEntry(it) }
        val bundle = ErrorLogExportBundle(
            exportedAtUtc = formatTimestampUtc(exportedAtMs),
            totalEntries = redacted.size,
            entries = redacted
        )
        return json.encodeToString(bundle)
    }

    fun encodePlainText(entries: List<ErrorLogEntry>, exportedAtMs: Long = System.currentTimeMillis()): String {
        val redacted = entries.map { PrivacyRedactor.redactEntry(it) }
        return buildString {
            appendLine("SonicBloom Offline Diagnostics Report")
            appendLine("Exported (UTC): ${formatTimestampUtc(exportedAtMs)}")
            appendLine("Entries: ${redacted.size}")
            appendLine("Privacy: Device models coarsened; file paths, content URIs, URLs, emails, IPs, and tokens redacted.")
            appendLine("============================================================")
            if (redacted.isEmpty()) {
                appendLine("No matching error log entries.")
            }
            redacted.forEachIndexed { idx, entry ->
                appendLine()
                appendLine("[#${idx + 1}] ${entry.severity.displayName.uppercase(Locale.US)} • ${entry.status.displayName} • Cause: ${entry.likelyCause.displayName}")
                appendLine("Timestamp (UTC): ${formatTimestampUtc(entry.timestampMs)}")
                appendLine("Component: ${entry.component} | Type: ${entry.errorType}")
                appendLine("App Version: ${entry.appVersion} | OS: ${entry.osVersion} | Device: ${entry.deviceModel}")
                appendLine("Message: ${entry.message}")
                if (entry.contextSummary.isNotBlank()) {
                    appendLine("Context: ${entry.contextSummary}")
                }
                if (entry.stepsToReproduce.isNotEmpty()) {
                    appendLine("Steps to Reproduce:")
                    entry.stepsToReproduce.forEachIndexed { stepIdx, step ->
                        appendLine("  ${stepIdx + 1}. $step")
                    }
                }
                if (entry.stackTrace.isNotBlank()) {
                    appendLine("Stack Trace:")
                    appendLine(entry.stackTrace)
                }
                appendLine("------------------------------------------------------------")
            }
        }.trimEnd()
    }
}
