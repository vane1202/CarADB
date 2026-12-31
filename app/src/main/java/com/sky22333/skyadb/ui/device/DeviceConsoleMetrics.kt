package com.sky22333.skyadb.ui.device

import com.sky22333.skyadb.diagnostics.HeartbeatMetrics
import com.sky22333.skyadb.diagnostics.HeartbeatState
import com.sky22333.skyadb.performance.CpuUsageSnapshot
import com.sky22333.skyadb.performance.MemorySnapshot
import com.sky22333.skyadb.performance.StorageSnapshot
import com.sky22333.skyadb.vehicle.DataStorage
import java.util.Locale

internal data class MetricRingSummary(
    val totalLabel: String?,
    val availableLabel: String?,
    val usedLabel: String? = null,
    val usedFraction: Float?,
)

internal data class CpuRingSummary(
    val usageLabel: String?,
    val coreCount: Int?,
    val usedFraction: Float?,
)

internal object DeviceConsoleMetrics {
    private val memoryPattern = Regex("""([0-9]+(?:\.[0-9]+)?)\s*([KMGT]i?B|B)""", RegexOption.IGNORE_CASE)

    fun parseMemoryToKiB(raw: String?): Double? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val match = memoryPattern.find(text) ?: return null
        val amount = match.groupValues[1].toDoubleOrNull() ?: return null
        if (amount < 0.0) return null
        return when (match.groupValues[2].lowercase(Locale.ROOT)) {
            "b" -> amount / 1024.0
            "kb", "kib" -> amount
            "mb", "mib" -> amount * 1024.0
            "gb", "gib" -> amount * 1024.0 * 1024.0
            "tb", "tib" -> amount * 1024.0 * 1024.0 * 1024.0
            else -> null
        }
    }

    fun formatKiB(kib: Double): String {
        if (kib < 0.0) return "—"
        if (kib == 0.0) return "0 KiB"
        val gib = kib / (1024.0 * 1024.0)
        if (gib >= 1.0) {
            return String.format(Locale.US, "%.2f GiB", gib)
        }
        val mib = kib / 1024.0
        if (mib >= 1.0) {
            return String.format(Locale.US, "%.0f MiB", mib)
        }
        return String.format(Locale.US, "%.0f KiB", kib)
    }

    fun formatMiBOrGiB(kib: Long): String {
        if (kib < 0L) return "—"
        if (kib == 0L) return "0 MB"
        val mib = kib / 1024.0
        return if (mib >= 1024.0) {
            String.format(Locale.US, "%.2f GB", mib / 1024.0)
        } else {
            String.format(Locale.US, "%.1f MB", mib)
        }
    }

    fun storageRing(storage: DataStorage?): MetricRingSummary {
        if (storage == null || storage.totalKiB <= 0L) {
            return MetricRingSummary(totalLabel = null, availableLabel = null, usedLabel = null, usedFraction = null)
        }
        val total = storage.totalKiB.toDouble()
        val used = storage.usedKiB.coerceIn(0L, storage.totalKiB).toDouble()
        val available = storage.availableKiB.coerceAtLeast(0L).toDouble()
        return MetricRingSummary(
            totalLabel = formatKiB(total),
            availableLabel = formatKiB(available),
            usedLabel = formatKiB(used),
            usedFraction = (used / total).toFloat().coerceIn(0f, 1f),
        )
    }

    fun memoryRing(totalRaw: String?, availableRaw: String?): MetricRingSummary {
        val totalKiB = parseMemoryToKiB(totalRaw)?.takeIf { it > 0.0 }
        val availKiB = parseMemoryToKiB(availableRaw)?.coerceAtLeast(0.0)
        val usedKiB = if (totalKiB != null && availKiB != null) {
            (totalKiB - availKiB).coerceIn(0.0, totalKiB)
        } else {
            null
        }
        val fraction = if (totalKiB != null && usedKiB != null) {
            (usedKiB / totalKiB).toFloat().coerceIn(0f, 1f)
        } else {
            null
        }
        return MetricRingSummary(
            totalLabel = totalKiB?.let(::formatKiB),
            availableLabel = availKiB?.let(::formatKiB),
            usedLabel = usedKiB?.let(::formatKiB),
            usedFraction = fraction,
        )
    }

    fun cpuRing(cpu: CpuUsageSnapshot?): CpuRingSummary {
        if (cpu == null) {
            return CpuRingSummary(usageLabel = null, coreCount = null, usedFraction = null)
        }
        val pct = cpu.usagePercent?.coerceIn(0.0, 100.0)
        return CpuRingSummary(
            usageLabel = pct?.let { String.format(Locale.US, "%.1f%%", it) },
            coreCount = cpu.coreCount,
            usedFraction = pct?.let { (it / 100.0).toFloat().coerceIn(0f, 1f) },
        )
    }

    fun performanceMemoryRing(memory: MemorySnapshot?): MetricRingSummary {
        if (memory == null) {
            return MetricRingSummary(totalLabel = null, availableLabel = null, usedLabel = null, usedFraction = null)
        }
        val total = memory.totalKiB?.takeIf { it > 0L }
        val used = memory.usedKiB?.coerceAtLeast(0L)
        val avail = memory.availableKiB?.coerceAtLeast(0L)
        val fraction = if (total != null && used != null) {
            (used.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            null
        }
        return MetricRingSummary(
            totalLabel = total?.let(::formatMiBOrGiB),
            availableLabel = avail?.let(::formatMiBOrGiB),
            usedLabel = used?.let(::formatMiBOrGiB),
            usedFraction = fraction,
        )
    }

    fun performanceStorageRing(storage: StorageSnapshot?): MetricRingSummary {
        if (storage == null || storage.totalKiB <= 0L) {
            return MetricRingSummary(totalLabel = null, availableLabel = null, usedLabel = null, usedFraction = null)
        }
        val used = storage.usedKiB.coerceIn(0L, storage.totalKiB)
        return MetricRingSummary(
            totalLabel = formatMiBOrGiB(storage.totalKiB),
            availableLabel = formatMiBOrGiB(storage.availableKiB.coerceAtLeast(0L)),
            usedLabel = formatMiBOrGiB(used),
            usedFraction = (used.toDouble() / storage.totalKiB.toDouble()).toFloat().coerceIn(0f, 1f),
        )
    }

    fun formatDuration(durationMillis: Long): String {
        val totalSeconds = (durationMillis.coerceAtLeast(0L)) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun hasRealHeartbeatSample(
        heartbeat: HeartbeatMetrics,
        isConnected: Boolean,
        activeSessionId: Long? = null,
    ): Boolean {
        if (!isConnected) return false
        if (heartbeat.lastLatencyMillis == null) return false
        if (heartbeat.state == HeartbeatState.IDLE ||
            heartbeat.state == HeartbeatState.STOPPED_BY_USER ||
            heartbeat.state == HeartbeatState.DETACHED
        ) {
            return false
        }
        if (activeSessionId != null && heartbeat.sessionId > 0L && heartbeat.sessionId != activeSessionId) {
            return false
        }
        return true
    }

    /**
     * Returns normalized chart bars ONLY when connected with a real latency sample.
     * Never fabricates placeholder curves when disconnected or when no sample has been recorded.
     */
    fun sessionBars(lastLatencyMillis: Long?, connected: Boolean): List<Float> {
        if (!connected || lastLatencyMillis == null) return emptyList()
        val rtt = lastLatencyMillis.coerceIn(0L, 400L)
        val peak = (0.38f + (rtt / 400f) * 0.52f).coerceIn(0.38f, 0.92f)
        return listOf(
            (peak * 0.58f).coerceAtLeast(0.22f),
            (peak * 0.72f).coerceAtLeast(0.26f),
            (peak * 0.64f).coerceAtLeast(0.24f),
            (peak * 0.84f).coerceAtLeast(0.30f),
            (peak * 0.76f).coerceAtLeast(0.28f),
            peak,
        )
    }
}
