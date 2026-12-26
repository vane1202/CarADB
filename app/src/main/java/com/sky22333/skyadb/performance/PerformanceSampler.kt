package com.sky22333.skyadb.performance

import com.sky22333.skyadb.model.AdbOperationResult
import com.sky22333.skyadb.repository.AdbRepository
import com.sky22333.skyadb.vehicle.VehicleParsers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PerformanceSampler(
    private val adbRepository: AdbRepository,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) {
    suspend fun sample(
        previousCpu: CpuStatSample?,
        cachedCoreCount: Int?,
        sessionId: String?,
    ): Pair<PerformanceSnapshot, CpuStatSample?> = withContext(Dispatchers.IO) {
        val warnings = mutableListOf<String>()

        var coreCount = cachedCoreCount
        if (coreCount == null) {
            when (val res = adbRepository.runShell("cat /sys/devices/system/cpu/present", timeoutMillis = 4_000)) {
                is AdbOperationResult.Success -> {
                    if (res.data.exitCode == 0) {
                        coreCount = VehicleParsers.presentCores(res.data.output)
                    }
                }
                is AdbOperationResult.Failure -> Unit
            }
        }

        val cpuTime = clockMillis()
        val cpuSample = when (val res = adbRepository.runShell("cat /proc/stat", timeoutMillis = 4_000)) {
            is AdbOperationResult.Success -> {
                if (res.data.exitCode == 0) {
                    PerformanceParsers.parseProcStat(res.data.output, cpuTime, coreCount)
                        ?: run { warnings += "/proc/stat 解析失败"; null }
                } else {
                    warnings += "/proc/stat 返回码 ${res.data.exitCode}"
                    null
                }
            }
            is AdbOperationResult.Failure -> {
                warnings += "/proc/stat 读取失败：${res.message}"
                null
            }
        }
        val cpuUsage = PerformanceParsers.computeCpuUsage(previousCpu, cpuSample)

        val memTime = clockMillis()
        val memory = when (val res = adbRepository.runShell("cat /proc/meminfo", timeoutMillis = 4_000)) {
            is AdbOperationResult.Success -> {
                if (res.data.exitCode == 0) {
                    PerformanceParsers.parseMemInfo(res.data.output, memTime)
                        ?: run { warnings += "/proc/meminfo 解析失败"; null }
                } else {
                    warnings += "/proc/meminfo 返回码 ${res.data.exitCode}"
                    null
                }
            }
            is AdbOperationResult.Failure -> {
                warnings += "/proc/meminfo 读取失败：${res.message}"
                null
            }
        }

        val storageTime = clockMillis()
        val storage = when (val res = adbRepository.runShell("df -k /data", timeoutMillis = 4_000)) {
            is AdbOperationResult.Success -> {
                if (res.data.exitCode == 0) {
                    PerformanceParsers.parseDataStorage(res.data.output, storageTime)
                        ?: run { warnings += "df -k /data 解析失败"; null }
                } else {
                    warnings += "df -k /data 返回码 ${res.data.exitCode}"
                    null
                }
            }
            is AdbOperationResult.Failure -> {
                warnings += "df -k /data 读取失败：${res.message}"
                null
            }
        }

        val procTime = clockMillis()
        val processes = readProcesses(procTime, warnings)

        val snapshot = PerformanceSnapshot(
            sessionId = sessionId,
            sampledAtMillis = maxOf(cpuTime, memTime, storageTime, procTime),
            cpu = cpuUsage,
            memory = memory,
            storage = storage,
            processes = processes,
            warnings = warnings,
        )
        snapshot to (cpuSample ?: previousCpu)
    }

    private suspend fun readProcesses(
        sampledAtMillis: Long,
        warnings: MutableList<String>,
    ): ProcessSnapshot? {
        val primary = adbRepository.runShell("ps -A -o PID,RSS,NAME", timeoutMillis = 5_000)
        if (primary is AdbOperationResult.Success && primary.data.exitCode == 0) {
            PerformanceParsers.parseProcesses(
                output = primary.data.output,
                sampledAtMillis = sampledAtMillis,
                source = "ps -A -o PID,RSS,NAME",
            )?.let { return it }
        }
        val fallback = adbRepository.runShell("ps -A", timeoutMillis = 5_000)
        if (fallback is AdbOperationResult.Success && fallback.data.exitCode == 0) {
            PerformanceParsers.parseProcesses(
                output = fallback.data.output,
                sampledAtMillis = sampledAtMillis,
                source = "ps -A",
            )?.let { return it }
        }
        warnings += "进程列表读取或解析失败"
        return null
    }
}
