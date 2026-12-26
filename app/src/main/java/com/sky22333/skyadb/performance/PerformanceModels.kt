package com.sky22333.skyadb.performance

data class CpuStatSample(
    val totalTicks: Long,
    val idleTicks: Long,
    val coreCount: Int? = null,
    val sampledAtMillis: Long,
    val source: String = "/proc/stat",
)

data class CpuUsageSnapshot(
    val usagePercent: Double?,
    val coreCount: Int?,
    val sampledAtMillis: Long,
    val intervalMillis: Long?,
    val source: String = "/proc/stat 差分",
)

data class MemorySnapshot(
    val totalKiB: Long?,
    val availableKiB: Long?,
    val freeKiB: Long?,
    val sampledAtMillis: Long,
    val source: String = "/proc/meminfo",
) {
    val usedKiB: Long?
        get() = if (totalKiB != null && availableKiB != null && totalKiB >= availableKiB) {
            totalKiB - availableKiB
        } else {
            null
        }
}

data class StorageSnapshot(
    val totalKiB: Long,
    val usedKiB: Long,
    val availableKiB: Long,
    val sampledAtMillis: Long,
    val source: String = "df -k /data",
)

data class ProcessEntry(
    val pid: Int,
    val rssKiB: Long,
    val name: String,
)

data class ProcessSnapshot(
    val totalCount: Int,
    val topProcesses: List<ProcessEntry>,
    val sampledAtMillis: Long,
    val source: String,
)

data class PerformanceSnapshot(
    val sessionId: String? = null,
    val sampledAtMillis: Long = 0L,
    val cpu: CpuUsageSnapshot? = null,
    val memory: MemorySnapshot? = null,
    val storage: StorageSnapshot? = null,
    val processes: ProcessSnapshot? = null,
    val warnings: List<String> = emptyList(),
)

data class ProcessDiffEntry(
    val pid: Int,
    val name: String,
    val baselineRssKiB: Long?,
    val currentRssKiB: Long?,
    val deltaRssKiB: Long?,
)

data class PerformanceComparison(
    val baseline: PerformanceSnapshot,
    val current: PerformanceSnapshot,
    val cpuDeltaPercent: Double?,
    val availableMemoryDeltaKiB: Long?,
    val availableStorageDeltaKiB: Long?,
    val processCountDelta: Int?,
    val topProcessChanges: List<ProcessDiffEntry>,
)
