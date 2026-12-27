package com.sky22333.skyadb.diagnostics

import com.sky22333.skyadb.vehicle.library.VehicleLibraryValidator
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

    fun record(entry: StructuredLogEntry) {
        val sanitized = entry.copy(
            reason = entry.reason?.let { VehicleLibraryValidator.redactFeedbackNote(it, 200) },
        )
        entriesState.value = (listOf(sanitized) + entriesState.value).take(MAX_ENTRIES)
    }

    fun filter(filter: StructuredLogFilter): List<StructuredLogEntry> {
        return entriesState.value.filter { item ->
            (filter.vehicleProfile.isNullOrBlank() || item.vehicleProfile == filter.vehicleProfile) &&
                (filter.sessionId.isNullOrBlank() || item.sessionId == filter.sessionId) &&
                (filter.level == null || item.level == filter.level)
        }
    }

    fun exportRedactedJson(filter: StructuredLogFilter = StructuredLogFilter()): String {
        return json.encodeToString(filter(filter))
    }

    fun exportRedactedTxt(filter: StructuredLogFilter = StructuredLogFilter()): String {
        val list = filter(filter)
        return buildString {
            appendLine("[CarADB 结构化诊断日志 · 脱敏版] 共 ${list.size} 条")
            list.forEach { e ->
                appendLine(
                    "${e.startedAtMillis} | sid=${e.sessionId} | profile=${e.vehicleProfile ?: "GENERIC"} | " +
                        "${e.category.name}/${e.level.name} | ${e.operation} | ${e.status} (${e.durationMs}ms)" +
                        (e.reason?.let { " | $it" } ?: ""),
                )
            }
        }.trim()
    }

    fun clear() {
        entriesState.value = emptyList()
    }
}
