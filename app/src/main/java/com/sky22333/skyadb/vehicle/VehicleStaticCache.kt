package com.sky22333.skyadb.vehicle

/**
 * Per-device static capability cache to avoid repeating slow static queries (SIZE, DENSITY, ABI_LIST)
 * while isolating caches strictly by [deviceKey] and never caching dynamic memory/storage/policy values.
 */
class VehicleStaticCache {
    data class Entry(
        val deviceKey: String,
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

    fun get(deviceKey: String): Entry? {
        val entry = currentEntry ?: return null
        return if (entry.deviceKey == deviceKey) entry else null
    }

    fun put(entry: Entry) {
        currentEntry = entry
    }

    fun invalidate(deviceKey: String? = null) {
        if (deviceKey == null || currentEntry?.deviceKey == deviceKey) {
            currentEntry = null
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

    data class BatchResult(
        val sizeOutput: String?,
        val densityOutput: String?,
        val coresOutput: String?,
        val userOutput: String?,
    )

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
