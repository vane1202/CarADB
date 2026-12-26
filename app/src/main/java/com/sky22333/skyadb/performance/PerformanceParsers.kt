package com.sky22333.skyadb.performance

import com.sky22333.skyadb.vehicle.VehicleParsers
import kotlin.math.abs

object PerformanceParsers {
    private val whitespace = Regex("""\s+""")
    private val memInfoLine = Regex("""^(MemTotal|MemAvailable|MemFree):\s*([0-9]+)\s*k?b$""", RegexOption.IGNORE_CASE)

    fun parseProcStat(
        output: String,
        sampledAtMillis: Long,
        coreCount: Int? = null,
    ): CpuStatSample? {
        val cpuLine = output.lineSequence()
            .map(String::trim)
            .firstOrNull { it.startsWith("cpu ") || it.startsWith("cpu\t") }
            ?: return null
        val parts = cpuLine.split(whitespace)
        if (parts.size < 5) return null
        val ticks = parts.drop(1).mapNotNull { it.toLongOrNull() }
        if (ticks.size < 4 || ticks.any { it < 0L }) return null
        val total = ticks.sum()
        val idle = ticks[3] + (ticks.getOrNull(4) ?: 0L)
        if (total <= 0L) return null
        return CpuStatSample(
            totalTicks = total,
            idleTicks = idle,
            coreCount = coreCount,
            sampledAtMillis = sampledAtMillis,
            source = "/proc/stat",
        )
    }

    fun computeCpuUsage(
        previous: CpuStatSample?,
        current: CpuStatSample?,
    ): CpuUsageSnapshot? {
        if (current == null) return null
        if (previous == null) {
            return CpuUsageSnapshot(
                usagePercent = null,
                coreCount = current.coreCount,
                sampledAtMillis = current.sampledAtMillis,
                intervalMillis = null,
                source = "/proc/stat 差分",
            )
        }
        val totalDelta = current.totalTicks - previous.totalTicks
        val idleDelta = current.idleTicks - previous.idleTicks
        val usagePercent = if (totalDelta > 0L && idleDelta >= 0L) {
            (((totalDelta - idleDelta).toDouble() / totalDelta.toDouble()) * 100.0).coerceIn(0.0, 100.0)
        } else {
            null
        }
        val interval = (current.sampledAtMillis - previous.sampledAtMillis).takeIf { it > 0L }
        return CpuUsageSnapshot(
            usagePercent = usagePercent,
            coreCount = current.coreCount ?: previous.coreCount,
            sampledAtMillis = current.sampledAtMillis,
            intervalMillis = interval,
            source = "/proc/stat 差分",
        )
    }

    fun parseMemInfo(output: String, sampledAtMillis: Long): MemorySnapshot? {
        var totalKiB: Long? = null
        var availableKiB: Long? = null
        var freeKiB: Long? = null
        for (rawLine in output.lineSequence()) {
            val match = memInfoLine.matchEntire(rawLine.trim()) ?: continue
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[2].toLongOrNull() ?: continue
            when (key) {
                "memtotal" -> if (value > 0L) totalKiB = value
                "memavailable" -> availableKiB = value
                "memfree" -> freeKiB = value
            }
        }
        if (totalKiB == null && availableKiB == null && freeKiB == null) return null
        return MemorySnapshot(
            totalKiB = totalKiB,
            availableKiB = availableKiB,
            freeKiB = freeKiB,
            sampledAtMillis = sampledAtMillis,
            source = "/proc/meminfo",
        )
    }

    fun parseDataStorage(output: String, sampledAtMillis: Long): StorageSnapshot? {
        val parsed = VehicleParsers.storage(output) ?: return null
        return StorageSnapshot(
            totalKiB = parsed.totalKiB,
            usedKiB = parsed.usedKiB,
            availableKiB = parsed.availableKiB,
            sampledAtMillis = sampledAtMillis,
            source = "df -k /data",
        )
    }

    fun parseProcesses(
        output: String,
        sampledAtMillis: Long,
        source: String = "ps -A",
        limit: Int = 20,
    ): ProcessSnapshot? {
        val lines = output.lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .toList()
        if (lines.isEmpty()) return null

        val headerTokens = lines.first().split(whitespace).map { it.uppercase() }
        val hasHeader = "PID" in headerTokens && "RSS" in headerTokens
        val pidIndex = if (hasHeader) headerTokens.indexOf("PID") else 1
        val rssIndex = if (hasHeader) headerTokens.indexOf("RSS") else 4
        val nameIndex = if (hasHeader) {
            headerTokens.indexOfFirst { it == "NAME" || it == "ARGS" || it == "CMD" }.takeIf { it >= 0 }
                ?: headerTokens.lastIndex
        } else {
            -1
        }

        val dataLines = if (hasHeader) lines.drop(1) else lines
        val entries = mutableListOf<ProcessEntry>()
        for (line in dataLines) {
            val cols = line.split(whitespace)
            val minCols = maxOf(pidIndex, rssIndex, if (nameIndex >= 0) nameIndex else 5) + 1
            if (cols.size < minCols) continue
            val pid = cols.getOrNull(pidIndex)?.toIntOrNull() ?: continue
            val rss = cols.getOrNull(rssIndex)?.toLongOrNull()?.takeIf { it >= 0L } ?: continue
            val name = if (nameIndex >= 0) {
                cols.subList(nameIndex, cols.size).joinToString(" ")
            } else {
                cols.last()
            }.trim()
            if (name.isEmpty()) continue
            entries += ProcessEntry(pid = pid, rssKiB = rss, name = name)
        }
        if (entries.isEmpty()) return null
        val sorted = entries.sortedWith(compareByDescending<ProcessEntry> { it.rssKiB }.thenBy { it.pid })
        return ProcessSnapshot(
            totalCount = sorted.size,
            topProcesses = sorted.take(limit),
            sampledAtMillis = sampledAtMillis,
            source = source,
        )
    }

    fun compareSnapshots(
        baseline: PerformanceSnapshot,
        current: PerformanceSnapshot,
        limit: Int = 10,
    ): PerformanceComparison {
        val cpuDelta = if (baseline.cpu?.usagePercent != null && current.cpu?.usagePercent != null) {
            current.cpu.usagePercent - baseline.cpu.usagePercent
        } else {
            null
        }
        val memDelta = if (baseline.memory?.availableKiB != null && current.memory?.availableKiB != null) {
            current.memory.availableKiB - baseline.memory.availableKiB
        } else {
            null
        }
        val storageDelta = if (baseline.storage != null && current.storage != null) {
            current.storage.availableKiB - baseline.storage.availableKiB
        } else {
            null
        }
        val procCountDelta = if (baseline.processes != null && current.processes != null) {
            current.processes.totalCount - baseline.processes.totalCount
        } else {
            null
        }

        val baseMap = baseline.processes?.topProcesses.orEmpty().associateBy { it.pid to it.name }
        val currMap = current.processes?.topProcesses.orEmpty().associateBy { it.pid to it.name }
        val allKeys = (baseMap.keys + currMap.keys).distinct()
        val diffs = allKeys.mapNotNull { key ->
            val baseEntry = baseMap[key]
            val currEntry = currMap[key]
            val baseRss = baseEntry?.rssKiB
            val currRss = currEntry?.rssKiB
            val delta = when {
                baseRss != null && currRss != null -> currRss - baseRss
                currRss != null -> currRss
                baseRss != null -> -baseRss
                else -> null
            }
            if (delta == 0L) return@mapNotNull null
            ProcessDiffEntry(
                pid = key.first,
                name = key.second,
                baselineRssKiB = baseRss,
                currentRssKiB = currRss,
                deltaRssKiB = delta,
            )
        }
            .sortedByDescending { abs(it.deltaRssKiB ?: 0L) }
            .take(limit)

        return PerformanceComparison(
            baseline = baseline,
            current = current,
            cpuDeltaPercent = cpuDelta,
            availableMemoryDeltaKiB = memDelta,
            availableStorageDeltaKiB = storageDelta,
            processCountDelta = procCountDelta,
            topProcessChanges = diffs,
        )
    }
}
