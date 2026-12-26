package com.sky22333.skyadb.ui.performance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sky22333.skyadb.AppServices
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.performance.CpuStatSample
import com.sky22333.skyadb.performance.PerformanceComparison
import com.sky22333.skyadb.performance.PerformanceParsers
import com.sky22333.skyadb.performance.PerformanceSampler
import com.sky22333.skyadb.performance.PerformanceSnapshot
import com.sky22333.skyadb.repository.AdbRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PerformanceUiState(
    val connected: Boolean = false,
    val deviceName: String = "",
    val sessionId: String? = null,
    val sampling: Boolean = false,
    val autoPollingEnabled: Boolean = true,
    val pollingIntervalSeconds: Int = 3,
    val isForeground: Boolean = true,
    val snapshot: PerformanceSnapshot? = null,
    val baseline: PerformanceSnapshot? = null,
    val comparison: PerformanceComparison? = null,
    val errorMessage: String? = null,
) {
    val isActivelyPolling: Boolean
        get() = connected && autoPollingEnabled && isForeground

    val isPausedInBackground: Boolean
        get() = connected && autoPollingEnabled && !isForeground
}

class PerformanceViewModel(
    private val adbRepository: AdbRepository = AppServices.adbRepository,
    private val sampler: PerformanceSampler = PerformanceSampler(adbRepository),
) : ViewModel() {
    private val state = MutableStateFlow(PerformanceUiState())
    val uiState: StateFlow<PerformanceUiState> = state.asStateFlow()

    private var previousCpuSample: CpuStatSample? = null
    private var cachedCoreCount: Int? = null
    private var pollingJob: Job? = null
    private var manualSampleJob: Job? = null

    init {
        viewModelScope.launch {
            adbRepository.recentDevices.collect { devices ->
                val connected = devices.firstOrNull { it.connectionState == ConnectionState.Connected }
                val previousSession = state.value.sessionId
                val nextSession = connected?.id
                if (connected == null) {
                    stopSamplingJobs()
                    previousCpuSample = null
                    cachedCoreCount = null
                    state.value = state.value.copy(
                        connected = false,
                        deviceName = "",
                        sessionId = null,
                        sampling = false,
                        snapshot = null,
                        baseline = null,
                        comparison = null,
                        errorMessage = null,
                    )
                } else if (nextSession != previousSession || !state.value.connected) {
                    stopSamplingJobs()
                    previousCpuSample = null
                    cachedCoreCount = null
                    state.value = state.value.copy(
                        connected = true,
                        deviceName = connected.name,
                        sessionId = nextSession,
                        sampling = false,
                        snapshot = null,
                        baseline = null,
                        comparison = null,
                        errorMessage = null,
                    )
                    restartPollingIfEligible()
                }
            }
        }
    }

    fun setScreenActive(active: Boolean) {
        if (state.value.isForeground == active) return
        state.value = state.value.copy(isForeground = active)
        if (!active) {
            pollingJob?.cancel()
            pollingJob = null
        } else {
            restartPollingIfEligible()
        }
    }

    fun toggleAutoPolling() {
        val next = !state.value.autoPollingEnabled
        state.value = state.value.copy(autoPollingEnabled = next)
        if (!next) {
            pollingJob?.cancel()
            pollingJob = null
        } else {
            restartPollingIfEligible()
        }
    }

    fun sampleNow() {
        if (!state.value.connected || state.value.sampling) return
        manualSampleJob?.cancel()
        manualSampleJob = viewModelScope.launch {
            executeSingleSample()
        }
    }

    fun pinBaseline() {
        val current = state.value.snapshot ?: return
        state.value = state.value.copy(
            baseline = current,
            comparison = PerformanceParsers.compareSnapshots(current, current),
        )
    }

    fun clearBaseline() {
        state.value = state.value.copy(
            baseline = null,
            comparison = null,
        )
    }

    private fun stopSamplingJobs() {
        pollingJob?.cancel()
        pollingJob = null
        manualSampleJob?.cancel()
        manualSampleJob = null
    }

    private fun restartPollingIfEligible() {
        pollingJob?.cancel()
        pollingJob = null
        if (!state.value.isActivelyPolling) return
        pollingJob = viewModelScope.launch {
            while (isActive && state.value.isActivelyPolling) {
                executeSingleSample()
                delay(state.value.pollingIntervalSeconds * 1_000L)
            }
        }
    }

    private suspend fun executeSingleSample() {
        val activeSession = state.value.sessionId ?: return
        state.value = state.value.copy(sampling = true, errorMessage = null)
        try {
            val (snapshot, nextCpu) = sampler.sample(
                previousCpu = previousCpuSample,
                cachedCoreCount = cachedCoreCount,
                sessionId = activeSession,
            )
            if (state.value.sessionId != activeSession || !state.value.connected) return
            previousCpuSample = nextCpu
            cachedCoreCount = snapshot.cpu?.coreCount ?: cachedCoreCount
            val baseline = state.value.baseline
            val comparison = baseline?.let { PerformanceParsers.compareSnapshots(it, snapshot) }
            state.value = state.value.copy(
                sampling = false,
                snapshot = snapshot,
                comparison = comparison,
            )
        } catch (ce: CancellationException) {
            state.value = state.value.copy(sampling = false)
            throw ce
        } catch (error: Exception) {
            state.value = state.value.copy(
                sampling = false,
                errorMessage = error.message ?: "采样失败",
            )
        }
    }

    fun buildSummaryText(): String? {
        val snap = state.value.snapshot ?: return null
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return buildString {
            appendLine("[CarADB V0.3 性能采样摘要]")
            appendLine("设备=${state.value.deviceName}")
            snap.cpu?.let { cpu ->
                val pct = cpu.usagePercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "等待下次差分"
                appendLine("CPU=$pct | 核心=${cpu.coreCount ?: "未提供"} | 时间=${fmt.format(Date(cpu.sampledAtMillis))} | 来源=${cpu.source}")
            }
            snap.memory?.let { mem ->
                val totalMb = mem.totalKiB?.let { "${it / 1024} MB" } ?: "未提供"
                val availMb = mem.availableKiB?.let { "${it / 1024} MB" } ?: "未提供"
                appendLine("内存=可用 $availMb / 总计 $totalMb | 时间=${fmt.format(Date(mem.sampledAtMillis))} | 来源=${mem.source}")
            }
            snap.storage?.let { st ->
                appendLine("/data存储=可用 ${st.availableKiB / 1024} MB / 总计 ${st.totalKiB / 1024} MB | 时间=${fmt.format(Date(st.sampledAtMillis))} | 来源=${st.source}")
            }
            snap.processes?.let { proc ->
                appendLine("进程总数=${proc.totalCount} | 时间=${fmt.format(Date(proc.sampledAtMillis))} | 来源=${proc.source}")
            }
            state.value.comparison?.let { cmp ->
                val cpuDelta = cmp.cpuDeltaPercent?.let { String.format(Locale.US, "%+.1f%%", it) } ?: "N/A"
                val memDelta = cmp.availableMemoryDeltaKiB?.let { String.format(Locale.US, "%+d MB", it / 1024) } ?: "N/A"
                appendLine("对比基线(${fmt.format(Date(cmp.baseline.sampledAtMillis))})=CPU $cpuDelta, 可用内存 $memDelta")
            }
        }.trim()
    }
}
