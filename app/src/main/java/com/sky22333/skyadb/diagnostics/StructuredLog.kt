package com.sky22333.skyadb.diagnostics

import com.sky22333.skyadb.BuildConfig
import com.sky22333.skyadb.vehicle.VehicleCacheTelemetry
import com.sky22333.skyadb.vehicle.library.VehicleLibraryValidator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class LogLevel {
    INFO,
    WARN,
    ERROR,
}

@Serializable
enum class LogCategory {
    CLIENT,
    VEHICLE,
    USB,
    HEARTBEAT,
    COMMAND,
    AI,
    POLICY,
    AUDIT,
}

@Serializable
data class StructuredLogEntry(
    val id: String,
    val sessionId: String,
    val profileId: String? = null,
    val vehicleProfile: String? = null,
    val category: LogCategory,
    val level: LogLevel,
    val operation: String,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val durationMs: Long,
    val status: String,
    val reason: String? = null,
    val clientVersion: String,
    val targetAndroid: String? = null,
    val targetSdk: Int? = null,
)

@Serializable
data class ReportMetadata(
    val appVersion: String = BuildConfig.VERSION_NAME,
    val versionCode: Int = BuildConfig.VERSION_CODE,
    val gitCommit: String = BuildConfig.GIT_COMMIT,
    val sessionId: String? = null,
    val cacheHits: Long = 0L,
    val cacheMisses: Long = 0L,
    val cacheInvalidations: Long = 0L,
    val capturedAtMillis: Long? = null,
)

@Serializable
data class RedactedLogReport(
    val metadata: ReportMetadata,
    val entries: List<StructuredLogEntry>,
)

@Serializable
data class RedactedErrorSummary(
    val timeMillis: Long,
    val module: String,
    val operation: String,
    val target: String? = null,
    val message: String,
    val suggestion: String,
    val errorClass: String? = null,
)

@Serializable
data class UnifiedRedactedLogReport(
    val metadata: ReportMetadata,
    val trialEntries: List<String>,
    val structuredEntries: List<StructuredLogEntry>,
    val errorLogs: List<RedactedErrorSummary>,
)

object ReportContextTracker {
    @Volatile
    private var activeSessionId: String? = null

    fun updateSessionId(sessionId: String?) {
        activeSessionId = sessionId
    }

    fun currentSessionId(): String? = activeSessionId
}

data class StructuredLogFilter(
    val vehicleProfile: String? = null,
    val sessionId: String? = null,
    val level: LogLevel? = null,
)

object StructuredLogStore {
    private const val MAX_ENTRIES = 1000
    private val json = Json { prettyPrint = true }
    private val entriesState = MutableStateFlow<List<StructuredLogEntry>>(emptyList())
    val entries: StateFlow<List<StructuredLogEntry>> = entriesState.asStateFlow()

    fun currentMetadata(sessionIdOverride: String? = null): ReportMetadata {
        val cache = VehicleCacheTelemetry.metrics.value
        val resolvedSession = sessionIdOverride
            ?: ReportContextTracker.currentSessionId()
            ?: entriesState.value.firstOrNull()?.sessionId
        return ReportMetadata(
            appVersion = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            gitCommit = BuildConfig.GIT_COMMIT,
            sessionId = resolvedSession,
            cacheHits = cache.hits,
            cacheMisses = cache.misses,
            cacheInvalidations = cache.invalidations,
            capturedAtMillis = cache.lastCapturedAtMillis,
        )
    }

    fun record(entry: StructuredLogEntry) {
        val sanitized = entry.copy(
            reason = entry.reason?.let { VehicleLibraryValidator.redactFeedbackNote(it, 200) },
        )
        entriesState.value = (listOf(sanitized) + entriesState.value).take(MAX_ENTRIES)
    }

    fun recordAudit(
        operation: String,
        clearedCount: Int,
        backedUp: Boolean,
        success: Boolean,
        sessionId: String? = null,
    ) {
        val now = System.currentTimeMillis()
        record(
            StructuredLogEntry(
                id = "audit-$now",
                sessionId = sessionId ?: ReportContextTracker.currentSessionId() ?: "local",
                category = LogCategory.AUDIT,
                level = if (success) LogLevel.INFO else LogLevel.ERROR,
                operation = operation,
                startedAtMillis = now,
                endedAtMillis = now,
                durationMs = 0L,
                status = if (success) "SUCCESS" else "FAILED",
                reason = "cleared=$clearedCount, backedUp=$backedUp, result=${if (success) "OK" else "ERROR"}",
                clientVersion = BuildConfig.VERSION_NAME,
            ),
        )
    }

    fun filter(filter: StructuredLogFilter): List<StructuredLogEntry> {
        return entriesState.value.filter { item ->
            (filter.vehicleProfile.isNullOrBlank() || item.vehicleProfile == filter.vehicleProfile) &&
                (filter.sessionId.isNullOrBlank() || item.sessionId == filter.sessionId) &&
                (filter.level == null || item.level == filter.level)
        }
    }

    fun exportRedactedJson(
        filter: StructuredLogFilter = StructuredLogFilter(),
        metadata: ReportMetadata = currentMetadata(),
    ): String {
        return json.encodeToString(RedactedLogReport(metadata = metadata, entries = filter(filter)))
    }

    fun exportRedactedTxt(
        filter: StructuredLogFilter = StructuredLogFilter(),
        metadata: ReportMetadata = currentMetadata(),
    ): String {
        val list = filter(filter)
        val captureTime = metadata.capturedAtMillis?.let {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(it))
        } ?: "未采集"
        return buildString {
            appendLine("[CarADB 结构化诊断日志 · 脱敏版] 共 ${list.size} 条")
            appendLine("应用版本=${metadata.appVersion} (Build ${metadata.versionCode}) | Commit=${metadata.gitCommit} | 会话ID=${metadata.sessionId ?: "none"}")
            appendLine("缓存命中=${metadata.cacheHits} hits / ${metadata.cacheMisses} misses / ${metadata.cacheInvalidations} invalidations | 采集时间=$captureTime")
            list.forEach { e ->
                appendLine(
                    "${e.startedAtMillis} | sid=${e.sessionId} | profile=${e.vehicleProfile ?: "GENERIC"} | " +
                        "${e.category.name}/${e.level.name} | ${e.operation} | ${e.status} (${e.durationMs}ms)" +
                        (e.reason?.let { " | $it" } ?: ""),
                )
            }
        }.trim()
    }

    fun exportAllRedactedJson(
        trialEntries: List<String>,
        errorLogs: List<DiagnosticLog>,
        filter: StructuredLogFilter = StructuredLogFilter(),
        metadata: ReportMetadata = currentMetadata(),
    ): String {
        val redactedErrors = errorLogs.map { log ->
            RedactedErrorSummary(
                timeMillis = log.timeMillis,
                module = log.module.name,
                operation = log.operation,
                target = log.target?.let { VehicleLibraryValidator.redactFeedbackNote(it, 160) },
                message = VehicleLibraryValidator.redactFeedbackNote(log.message, 400),
                suggestion = VehicleLibraryValidator.redactFeedbackNote(log.suggestion, 400),
                errorClass = log.errorClass,
            )
        }
        return json.encodeToString(
            UnifiedRedactedLogReport(
                metadata = metadata,
                trialEntries = trialEntries.map { VehicleLibraryValidator.redactFeedbackNote(it, 500) },
                structuredEntries = filter(filter),
                errorLogs = redactedErrors,
            ),
        )
    }

    fun exportAllRedactedTxt(
        trialEntries: List<String>,
        errorLogs: List<DiagnosticLog>,
        filter: StructuredLogFilter = StructuredLogFilter(),
        metadata: ReportMetadata = currentMetadata(),
    ): String {
        val captureTime = metadata.capturedAtMillis?.let {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(it))
        } ?: "未采集"
        val structured = filter(filter)
        return buildString {
            appendLine("[CarADB 统一诊断日志 · 脱敏版]")
            appendLine("应用版本=${metadata.appVersion} (Build ${metadata.versionCode}) | Commit=${metadata.gitCommit} | 会话ID=${metadata.sessionId ?: "none"}")
            appendLine("缓存命中=${metadata.cacheHits} hits / ${metadata.cacheMisses} misses / ${metadata.cacheInvalidations} invalidations | 采集时间=$captureTime")
            appendLine("统计：实车测试=${trialEntries.size} 条 | 结构化诊断=${structured.size} 条 | 最近错误=${errorLogs.size} 条")
            appendLine()
            appendLine("=== 1. 实车测试记录 (${trialEntries.size} 条) ===")
            if (trialEntries.isEmpty()) {
                appendLine("暂无实车测试记录")
            } else {
                trialEntries.forEach { appendLine(VehicleLibraryValidator.redactFeedbackNote(it, 500)) }
            }
            appendLine()
            appendLine("=== 2. 结构化诊断日志 (${structured.size} 条) ===")
            if (structured.isEmpty()) {
                appendLine("暂无结构化诊断日志")
            } else {
                structured.forEach { e ->
                    appendLine(
                        "${e.startedAtMillis} | sid=${e.sessionId} | profile=${e.vehicleProfile ?: "GENERIC"} | " +
                            "${e.category.name}/${e.level.name} | ${e.operation} | ${e.status} (${e.durationMs}ms)" +
                            (e.reason?.let { " | $it" } ?: ""),
                    )
                }
            }
            appendLine()
            appendLine("=== 3. 最近错误日志 (${errorLogs.size} 条) ===")
            appendLine(DiagnosticFormatter.formatRedacted(errorLogs))
        }.trim()
    }

    fun clear() {
        entriesState.value = emptyList()
    }

    fun clearWithAudit(
        backedUp: Boolean = false,
        sessionId: String? = null,
    ): Int {
        val clearedCount = entriesState.value.size
        entriesState.value = emptyList()
        recordAudit(
            operation = "MANUAL_LOG_CLEAR_STRUCTURED",
            clearedCount = clearedCount,
            backedUp = backedUp,
            success = true,
            sessionId = sessionId,
        )
        return clearedCount
    }
}
