package com.sky22333.skyadb.vehicle

import com.sky22333.skyadb.model.DeviceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Snapshot of static cache hit/miss/invalidation telemetry for diagnostics and exported reports.
 */
data class VehicleCacheMetrics(
    val hits: Long = 0L,
    val misses: Long = 0L,
    val invalidations: Long = 0L,
    val lastInvalidationReason: String? = null,
    val lastCapturedAtMillis: Long? = null,
)

/**
 * Process-wide read-only telemetry for vehicle static cache and capture timestamps.
 */
object VehicleCacheTelemetry {
    private val metricsState = MutableStateFlow(VehicleCacheMetrics())
    val metrics: StateFlow<VehicleCacheMetrics> = metricsState.asStateFlow()

    fun recordHit(capturedAtMillis: Long? = null) {
        val current = metricsState.value
        metricsState.value = current.copy(
            hits = current.hits + 1,
            lastCapturedAtMillis = capturedAtMillis ?: current.lastCapturedAtMillis,
        )
    }

    fun recordMiss(capturedAtMillis: Long? = null) {
        val current = metricsState.value
        metricsState.value = current.copy(
            misses = current.misses + 1,
            lastCapturedAtMillis = capturedAtMillis ?: current.lastCapturedAtMillis,
        )
    }

    fun recordInvalidation(reason: String) {
        val current = metricsState.value
        metricsState.value = current.copy(
            invalidations = current.invalidations + 1,
            lastInvalidationReason = reason,
        )
    }

    fun recordCaptureTime(capturedAtMillis: Long) {
        metricsState.value = metricsState.value.copy(lastCapturedAtMillis = capturedAtMillis)
    }

    fun reset() {
        metricsState.value = VehicleCacheMetrics()
    }
}

/**
 * Per-device static capability cache to avoid repeating slow static queries (SIZE, DENSITY, ABI_LIST,
 * DISABLED_PACKAGES) while isolating caches strictly by [deviceKey] (including firmware version and
 * configuration fingerprint) and never caching dynamic memory/storage/policy values.
 */
class VehicleStaticCache(
    private val ttlMillis: Long = DEFAULT_TTL_MILLIS,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) {
    data class Entry(
        val deviceKey: String,
        val configVersion: Long = 0L,
        val abiList: String? = null,
        val boardPlatform: String? = null,
        val hardware: String? = null,
        val presentCores: Int? = null,
        val physicalSize: String? = null,
        val overrideSize: String? = null,
        val physicalDensity: Int? = null,
        val overrideDensity: Int? = null,
        val disabledPackageCount: Int? = null,
        val cachedAtMillis: Long,
    )

    private var currentEntry: Entry? = null
    private var configVersion: Long = 0L

    fun currentConfigVersion(): Long = configVersion

    /**
     * Bumps the configuration version (e.g. after package enable/disable or display override changes)
     * so stale cached entries are invalidated on next read.
     */
    fun bumpConfigVersion(reason: String = "config_changed") {
        configVersion++
        if (currentEntry != null) {
            VehicleCacheTelemetry.recordInvalidation(reason)
        }
        currentEntry = null
    }

    fun get(deviceKey: String, expectedConfigVersion: Long = configVersion): Entry? {
        val entry = currentEntry ?: return null
        if (entry.deviceKey != deviceKey) {
            VehicleCacheTelemetry.recordInvalidation("device_or_firmware_changed")
            return null
        }
        if (entry.configVersion != expectedConfigVersion) {
            VehicleCacheTelemetry.recordInvalidation("config_changed")
            return null
        }
        if (ttlMillis > 0 && clockMillis() - entry.cachedAtMillis > ttlMillis) {
            VehicleCacheTelemetry.recordInvalidation("ttl_expired")
            currentEntry = null
            return null
        }
        return entry
    }

    fun put(entry: Entry) {
        currentEntry = entry.copy(configVersion = configVersion)
    }

    fun invalidate(deviceKey: String? = null, reason: String = "manual_refresh") {
        if (deviceKey == null || currentEntry?.deviceKey == deviceKey) {
            if (currentEntry != null) {
                VehicleCacheTelemetry.recordInvalidation(reason)
            }
            currentEntry = null
        }
    }

    companion object {
        const val DEFAULT_TTL_MILLIS = 10 * 60 * 1000L

        /**
         * Builds an isolation key combining device identity, Android/SDK version, firmware build,
         * security patch, and ABI so caches are never reused across different devices or firmware builds.
         */
        fun buildDeviceKey(info: DeviceInfo?): String? {
            if (info == null) return null
            val parts = listOfNotNull(
                info.manufacturer.trim().takeIf { it.isNotEmpty() && !it.equals("未知", true) && !it.equals("unknown", true) },
                info.model.trim().takeIf { it.isNotEmpty() && !it.equals("未知", true) && !it.equals("unknown", true) },
                info.device.trim().takeIf { it.isNotEmpty() && !it.equals("未知", true) && !it.equals("unknown", true) },
                info.sdk.trim().takeIf { it.isNotEmpty() && !it.equals("未知", true) && !it.equals("unknown", true) },
                info.androidVersion.trim().takeIf { it.isNotEmpty() && !it.equals("未知", true) && !it.equals("unknown", true) },
                info.buildId.trim().takeIf { it.isNotEmpty() && !it.equals("未知", true) && !it.equals("unknown", true) },
                info.securityPatch.trim().takeIf { it.isNotEmpty() && !it.equals("未知", true) && !it.equals("unknown", true) },
                info.abi.trim().takeIf { it.isNotEmpty() && !it.equals("未知", true) && !it.equals("unknown", true) },
            )
            return parts.joinToString("|").takeIf { it.isNotBlank() }
        }
    }
}

object VehicleBatchQuery {
    private const val MARKER_SIZE = "__CARADB_SIZE__"
    private const val MARKER_DENSITY = "__CARADB_DENSITY__"
    private const val MARKER_CORES = "__CARADB_CORES__"
    private const val MARKER_USER = "__CARADB_USER__"

    val mergedCommand: String =
        "echo $MARKER_SIZE; wm size; echo $MARKER_DENSITY; wm density; echo $MARKER_CORES; cat /sys/devices/system/cpu/present; echo $MARKER_USER; am get-current-user"

    /**
     * Merged display query combining `wm size` and `wm density` into a single shell invocation
     * to avoid repeated shell initialization overhead (~800ms+ saved on H6 Android 8.1).
     */
    val mergedDisplayCommand: String =
        "echo $MARKER_SIZE; wm size; echo $MARKER_DENSITY; wm density"

    data class BatchResult(
        val sizeOutput: String?,
        val densityOutput: String?,
        val coresOutput: String?,
        val userOutput: String?,
    )

    data class DisplayBatchResult(
        val sizeOutput: String?,
        val densityOutput: String?,
    )

    fun parseDisplayMerged(output: String): DisplayBatchResult {
        fun section(startMarker: String, endMarker: String?): String? {
            val startIdx = output.indexOf(startMarker)
            if (startIdx < 0) return null
            val contentStart = startIdx + startMarker.length
            val endIdx = if (endMarker != null) output.indexOf(endMarker, contentStart) else output.length
            val slice = if (endIdx > contentStart) output.substring(contentStart, endIdx) else output.substring(contentStart)
            return slice.trim().takeIf(String::isNotEmpty)
        }
        return DisplayBatchResult(
            sizeOutput = section(MARKER_SIZE, MARKER_DENSITY),
            densityOutput = section(MARKER_DENSITY, null),
        )
    }

    fun parseMerged(output: String): BatchResult {
        fun section(startMarker: String, endMarker: String?): String? {
            val startIdx = output.indexOf(startMarker)
            if (startIdx < 0) return null
            val contentStart = startIdx + startMarker.length
            val endIdx = if (endMarker != null) output.indexOf(endMarker, contentStart) else output.length
            val slice = if (endIdx > contentStart) output.substring(contentStart, endIdx) else output.substring(contentStart)
            return slice.trim().takeIf(String::isNotEmpty)
        }
        return BatchResult(
            sizeOutput = section(MARKER_SIZE, MARKER_DENSITY),
            densityOutput = section(MARKER_DENSITY, MARKER_CORES),
            coresOutput = section(MARKER_CORES, MARKER_USER),
            userOutput = section(MARKER_USER, null),
        )
    }
}
