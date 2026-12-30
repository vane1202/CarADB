package com.sky22333.skyadb.vehicle

import com.sky22333.skyadb.diagnostics.TrialEvent
import com.sky22333.skyadb.diagnostics.TrialLog
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** A new, process-local generation for every ADB connection, including a reused USB address. */
interface VehicleRepository {
    val vehicleSessionId: StateFlow<Long?>
    suspend fun readVehicle(sessionId: Long): VehicleSnapshot
}

enum class VehicleReadPhase {
    IDLE,
    REFRESHING,
    READY,
    FAILED,
}

/**
 * Shared read lifecycle state for the active ADB session so observers such as VehicleLibrary
 * distinguish refreshing, whole-round failure, and historical snapshots from current success.
 */
data class VehicleReadState(
    val sessionId: Long? = null,
    val phase: VehicleReadPhase = VehicleReadPhase.IDLE,
    val latestSnapshot: VehicleSnapshot? = null,
    val lastSuccessfulSnapshot: VehicleSnapshot? = null,
    val lastSuccessfulAtMillis: Long? = null,
    val failedAtMillis: Long? = null,
    val failureReason: String? = null,
)

/**
 * Tracks session-scoped read attempts, rejecting late replies from superseded or closed sessions
 * and preserving same-session historical snapshots only as explicitly labeled fallback context.
 */
internal class VehicleReadStateTracker(
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val stateFlow = MutableStateFlow(VehicleReadState())
    val state: StateFlow<VehicleReadState> = stateFlow.asStateFlow()
    private val attemptSeq = AtomicLong(0L)

    fun onSessionChanged(sessionId: Long?) {
        attemptSeq.incrementAndGet()
        stateFlow.value = VehicleReadState(sessionId = sessionId, phase = VehicleReadPhase.IDLE)
    }

    suspend fun executeRead(
        sessionId: Long,
        isSessionActive: () -> Boolean,
        reader: suspend () -> VehicleSnapshot,
    ): VehicleSnapshot {
        if (!isSessionActive()) {
            throw CancellationException("ADB session changed")
        }
        val attemptId = attemptSeq.incrementAndGet()
        val previous = stateFlow.value
        val previousSuccess = previous
            .takeIf { it.sessionId == sessionId }
            ?.lastSuccessfulSnapshot
            ?.takeIf { it.sessionId == sessionId }
        val previousSuccessAt = previous
            .takeIf { it.sessionId == sessionId }
            ?.lastSuccessfulAtMillis
            ?: previousSuccess?.capturedAtMillis

        stateFlow.value = VehicleReadState(
            sessionId = sessionId,
            phase = VehicleReadPhase.REFRESHING,
            latestSnapshot = null,
            lastSuccessfulSnapshot = previousSuccess,
            lastSuccessfulAtMillis = previousSuccessAt,
            failedAtMillis = null,
            failureReason = null,
        )

        return try {
            val raw = reader()
            if (!isSessionActive() || attemptSeq.get() != attemptId) {
                throw CancellationException("Stale vehicle read result ignored")
            }
            val stamped = if (raw.sessionId == sessionId) raw else raw.copy(sessionId = sessionId)
            val completedAt = stamped.capturedAtMillis.takeIf { it > 0L } ?: nowMillis()
            val hasUsefulData = stamped.hasAnyReadableField()
            stateFlow.value = VehicleReadState(
                sessionId = sessionId,
                phase = VehicleReadPhase.READY,
                latestSnapshot = stamped,
                lastSuccessfulSnapshot = if (hasUsefulData) stamped else previousSuccess,
                lastSuccessfulAtMillis = if (hasUsefulData) completedAt else previousSuccessAt,
                failedAtMillis = null,
                failureReason = null,
            )
            stamped
        } catch (cancelled: CancellationException) {
            if (isSessionActive() && attemptSeq.get() == attemptId) {
                stateFlow.value = VehicleReadState(
                    sessionId = sessionId,
                    phase = VehicleReadPhase.FAILED,
                    latestSnapshot = null,
                    lastSuccessfulSnapshot = previousSuccess,
                    lastSuccessfulAtMillis = previousSuccessAt,
                    failedAtMillis = nowMillis(),
                    failureReason = "读取已中断",
                )
            }
            throw cancelled
        } catch (error: Throwable) {
            if (isSessionActive() && attemptSeq.get() == attemptId) {
                stateFlow.value = VehicleReadState(
                    sessionId = sessionId,
                    phase = VehicleReadPhase.FAILED,
                    latestSnapshot = null,
                    lastSuccessfulSnapshot = previousSuccess,
                    lastSuccessfulAtMillis = previousSuccessAt,
                    failedAtMillis = nowMillis(),
                    failureReason = "读取发生异常",
                )
            }
            throw error
        }
    }

    private fun VehicleSnapshot.hasAnyReadableField(): Boolean {
        return !manufacturer.isNullOrBlank() ||
            !model.isNullOrBlank() ||
            !device.isNullOrBlank() ||
            !androidVersion.isNullOrBlank() ||
            sdk != null ||
            !abiList.isNullOrBlank() ||
            !boardPlatform.isNullOrBlank() ||
            !hardware.isNullOrBlank() ||
            presentCores != null ||
            !memoryTotal.isNullOrBlank() ||
            !memoryAvailable.isNullOrBlank() ||
            storage != null ||
            !physicalSize.isNullOrBlank() ||
            physicalDensity != null ||
            currentUser != null ||
            disabledPackageCount != null ||
            !policyControl.isNullOrBlank()
    }
}

data class VehicleSessionState(
    val sessionId: Long? = null,
    val loading: Boolean = false,
    val snapshot: VehicleSnapshot? = null,
    val failed: Boolean = false,
)

/** Confine refresh and connection changes to the main dispatcher. */
internal class VehicleSession(
    private val scope: CoroutineScope,
    private val repository: VehicleRepository,
    private val autoRead: () -> Boolean = { false },
) {
    private val state = MutableStateFlow(VehicleSessionState())
    val uiState = state.asStateFlow()
    private var request: Job? = null

    init {
        scope.launch {
            repository.vehicleSessionId.collect { next ->
                if (next != state.value.sessionId) {
                    request?.cancel()
                    state.value = VehicleSessionState(next)
                    if (next != null && autoRead()) refresh(automatic = true)
                }
            }
        }
    }

    fun refresh(automatic: Boolean = false) {
        val id = state.value.sessionId ?: return
        if (state.value.loading || id != repository.vehicleSessionId.value) return
        state.value = VehicleSessionState(id, loading = true)
        request = scope.launch {
            val start = System.nanoTime()
            TrialLog.record(if (automatic) TrialEvent.AUTO else TrialEvent.REFRESH)
            var snapshot: VehicleSnapshot? = null
            var cancelledRead = false
            try {
                snapshot = repository.readVehicle(id)
            } catch (cancelled: CancellationException) {
                cancelledRead = true
                throw cancelled
            } catch (_: Exception) {
                // Never surface a raw transport error to the card.
            } finally {
                val current = id == repository.vehicleSessionId.value && id == state.value.sessionId
                val elapsed = (System.nanoTime() - start) / 1_000_000
                when {
                    !current || cancelledRead -> TrialLog.record(TrialEvent.STOP, millis = elapsed)
                    snapshot == null -> TrialLog.record(TrialEvent.READ_FAILED, millis = elapsed)
                    else -> TrialLog.record(TrialEvent.SNAPSHOT, millis = elapsed, snapshot = snapshot)
                }
                if (current) {
                    state.value = VehicleSessionState(id, snapshot = snapshot, failed = snapshot == null)
                }
            }
        }
    }
}
