package com.sky22333.skyadb.ui.device

import com.sky22333.skyadb.vehicle.DataStorage
import java.util.Locale

internal data class MetricRingSummary(
    val totalLabel: String?,
    val availableLabel: String?,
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
        if (kib < 0.0) return "--"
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

    fun storageRing(storage: DataStorage?): MetricRingSummary {
        if (storage == null || storage.totalKiB <= 0L) {
            return MetricRingSummary(totalLabel = null, availableLabel = null, usedFraction = null)
        }
        val total = storage.totalKiB.toDouble()
        val used = storage.usedKiB.coerceIn(0L, storage.totalKiB).toDouble()
        val available = storage.availableKiB.coerceAtLeast(0L).toDouble()
        return MetricRingSummary(
            totalLabel = formatKiB(total),
            availableLabel = formatKiB(available),
            usedFraction = (used / total).toFloat().coerceIn(0f, 1f),
        )
    }

    fun memoryRing(totalRaw: String?, availableRaw: String?): MetricRingSummary {
        val totalKiB = parseMemoryToKiB(totalRaw)?.takeIf { it > 0.0 }
        val availKiB = parseMemoryToKiB(availableRaw)?.coerceAtLeast(0.0)
        val fraction = if (totalKiB != null && availKiB != null) {
            ((totalKiB - availKiB).coerceIn(0.0, totalKiB) / totalKiB).toFloat().coerceIn(0f, 1f)
        } else {
            null
        }
        return MetricRingSummary(
            totalLabel = totalKiB?.let(::formatKiB),
            availableLabel = availKiB?.let(::formatKiB),
            usedFraction = fraction,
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

    fun sessionBars(lastLatencyMillis: Long?, connected: Boolean): List<Float> {
        if (!connected) return listOf(0.18f, 0.22f, 0.16f, 0.20f, 0.18f, 0.22f)
        val rtt = lastLatencyMillis?.coerceIn(8L, 400L) ?: 36L
        val peak = (0.38f + (rtt / 400f) * 0.52f).coerceIn(0.42f, 0.92f)
        return listOf(
            (peak * 0.58f).coerceAtLeast(0.24f),
            (peak * 0.72f).coerceAtLeast(0.28f),
            (peak * 0.64f).coerceAtLeast(0.26f),
            (peak * 0.84f).coerceAtLeast(0.32f),
            (peak * 0.76f).coerceAtLeast(0.30f),
            peak,
        )
    }
}
