package com.sky22333.skyadb.diagnostics

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class HeartbeatState {
    IDLE,
    HEALTHY,
    DEGRADED,
    RECONNECTING,
    PAUSED_BACKGROUND,
    STOPPED_BY_USER,
    DETACHED,
}

data class HeartbeatMetrics(
    val sessionId: Long = 0L,
    val state: HeartbeatState = HeartbeatState.IDLE,
    val connectedAtMillis: Long? = null,
    val lastSuccessAtMillis: Long? = null,
    val lastLatencyMillis: Long? = null,
    val consecutiveFailures: Int = 0,
    val totalFailures: Int = 0,
    val reconnectAttempts: Int = 0,
    val lastReconnectResult: String? = null,
) {
    fun connectedDurationMillis(nowMillis: Long): Long =
        connectedAtMillis?.let { (nowMillis - it).coerceAtLeast(0L) } ?: 0L
}

/**
 * Lightweight read-only ADB heartbeat with bounded exponential-backoff reconnect.
 * Never auto-reconnects after user disconnect or USB detach, and pauses in background.
 */
class AdbHeartbeatMonitor(
    private val scope: CoroutineScope,
    private val intervalMillis: Long = 15_000L,
    private val failureThreshold: Int = 2,
    private val maxReconnectAttempts: Int = 3,
    private val clockMillis: () -> Long = System::currentTimeMillis,
    private val ping: suspend () -> Boolean,
    private val isShellBusy: () -> Boolean = { false },
    private val reconnect: suspend () -> Boolean = { false },
) {
    private val state = MutableStateFlow(HeartbeatMetrics())
    val metrics: StateFlow<HeartbeatMetrics> = state.asStateFlow()

    private var job: Job? = null
    private var isForeground: Boolean = true
    private var stoppedByUser: Boolean = false
    private var detached: Boolean = false

    fun onSessionStarted(sessionId: Long) {
        stoppedByUser = false
        detached = false
        val now = clockMillis()
        state.value = HeartbeatMetrics(
            sessionId = sessionId,
            state = HeartbeatState.HEALTHY,
            connectedAtMillis = now,
            lastSuccessAtMillis = now,
        )
        restartLoop()
    }

    fun onUserDisconnected() {
        stoppedByUser = true
        job?.cancel()
        job = null
        state.value = state.value.copy(state = HeartbeatState.STOPPED_BY_USER)
    }

    fun onUsbDetached() {
        detached = true
        job?.cancel()
        job = null
        state.value = state.value.copy(state = HeartbeatState.DETACHED)
    }

    fun setForeground(foreground: Boolean) {
        if (isForeground == foreground) return
        isForeground = foreground
        if (!foreground) {
            job?.cancel()
            job = null
            if (state.value.sessionId > 0L && !stoppedByUser && !detached) {
                state.value = state.value.copy(state = HeartbeatState.PAUSED_BACKGROUND)
            }
        } else if (state.value.sessionId > 0L && !stoppedByUser && !detached) {
            state.value = state.value.copy(state = HeartbeatState.HEALTHY)
            restartLoop()
        }
    }

    suspend fun probeOnce(): Boolean {
        val current = state.value
        if (current.sessionId <= 0L || stoppedByUser || detached) return false
        if (isShellBusy()) return true

        val started = clockMillis()
        val ok = try {
            ping()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            false
        }
        val latency = (clockMillis() - started).coerceAtLeast(0L)
        if (ok) {
            state.value = state.value.copy(
                state = HeartbeatState.HEALTHY,
                lastSuccessAtMillis = clockMillis(),
                lastLatencyMillis = latency,
                consecutiveFailures = 0,
            )
            return true
        }

        val failures = state.value.consecutiveFailures + 1
        state.value = state.value.copy(
            state = HeartbeatState.DEGRADED,
            consecutiveFailures = failures,
            totalFailures = state.value.totalFailures + 1,
        )
        if (failures >= failureThreshold) {
            attemptBoundedReconnect()
        }
        return false
    }

    private suspend fun attemptBoundedReconnect() {
        if (stoppedByUser || detached) return
        var attempt = 0
        var backoffMs = 2_000L
        while (attempt < maxReconnectAttempts && !stoppedByUser && !detached) {
            attempt++
            state.value = state.value.copy(
                state = HeartbeatState.RECONNECTING,
                reconnectAttempts = state.value.reconnectAttempts + 1,
            )
            val success = try {
                reconnect()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                false
            }
            if (success && !stoppedByUser && !detached) {
                state.value = state.value.copy(
                    state = HeartbeatState.HEALTHY,
                    consecutiveFailures = 0,
                    lastSuccessAtMillis = clockMillis(),
                    lastReconnectResult = "第 $attempt 次重连成功",
                )
                return
            }
            state.value = state.value.copy(
                lastReconnectResult = "第 $attempt 次重连失败",
            )
            if (attempt < maxReconnectAttempts && !stoppedByUser && !detached) {
                delay(backoffMs)
                backoffMs = (backoffMs * 2L).coerceAtMost(8_000L)
            }
        }
        if (!stoppedByUser && !detached) {
            state.value = state.value.copy(state = HeartbeatState.DEGRADED)
        }
    }

    private fun restartLoop() {
        job?.cancel()
        if (!isForeground || stoppedByUser || detached || state.value.sessionId <= 0L) return
        job = scope.launch {
            while (isActive && isForeground && !stoppedByUser && !detached) {
                delay(intervalMillis)
                probeOnce()
            }
        }
    }
}
