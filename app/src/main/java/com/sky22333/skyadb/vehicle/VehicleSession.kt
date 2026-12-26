package com.sky22333.skyadb.vehicle

import com.sky22333.skyadb.diagnostics.TrialEvent
import com.sky22333.skyadb.diagnostics.TrialLog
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
