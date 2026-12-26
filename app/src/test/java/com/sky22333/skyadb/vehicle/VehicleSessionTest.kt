package com.sky22333.skyadb.vehicle

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleSessionTest {
    private class FakeRepository : VehicleRepository {
        override val vehicleSessionId = MutableStateFlow<Long?>(null)
        val calls = mutableListOf<Long>()
        var read: suspend (Long) -> VehicleSnapshot = { VehicleSnapshot(model = "model-$it") }

        override suspend fun readVehicle(sessionId: Long): VehicleSnapshot {
            calls += sessionId
            return read(sessionId)
        }
    }

    private fun withSession(block: suspend (FakeRepository, VehicleSession) -> Unit) = runBlocking {
        val repository = FakeRepository()
        val scope = CoroutineScope(coroutineContext + Job())
        try {
            withTimeout(3_000) { block(repository, VehicleSession(scope, repository)) }
        } finally {
            scope.cancel()
        }
    }

    @Test fun automaticCaptureRunsOncePerUsbConnectionEvenWithoutAnOpenCard() = runBlocking {
        val repo = FakeRepository()
        val scope = CoroutineScope(coroutineContext + Job())
        try {
            var usb = false
            val session = VehicleSession(scope, repo) { usb }
            withTimeout(3000) {
                repo.vehicleSessionId.value = 1
                session.uiState.first { it.sessionId == 1L }
                assertTrue(repo.calls.isEmpty())
                usb = true
                for (id in 2L..4L) {
                    repo.vehicleSessionId.value = id
                    session.uiState.first { it.snapshot?.model == "model-$id" }
                    repo.vehicleSessionId.value = null
                    session.uiState.first { it.sessionId == null }
                }
                assertEquals(listOf(2L, 3L, 4L), repo.calls)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test fun onlyReadsOnDemandAndCoalescesRefreshUntilComplete() = withSession { repo, session ->
        session.refresh()
        repo.vehicleSessionId.value = 1
        session.uiState.first { it.sessionId == 1L }
        assertTrue(repo.calls.isEmpty())
        repeat(4) { session.refresh() }
        assertTrue(session.uiState.value.loading)
        assertEquals("model-1", session.uiState.first { !it.loading }.snapshot?.model)
        assertEquals(listOf(1L), repo.calls)
        session.refresh()
        session.uiState.first { !it.loading }
        assertEquals(listOf(1L, 1L), repo.calls)
    }

    @Test fun disconnectCancelsBlockedReadAndReconnectDoesNotReplayIt() = withSession { repo, session ->
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        repo.read = {
            started.complete(Unit)
            try { awaitCancellation() } finally { cancelled.complete(Unit) }
        }
        repo.vehicleSessionId.value = 1
        session.uiState.first { it.sessionId == 1L }
        session.refresh()
        started.await()
        repo.vehicleSessionId.value = null
        cancelled.await()
        assertEquals(VehicleSessionState(), session.uiState.value)
        repo.vehicleSessionId.value = 2
        assertEquals(VehicleSessionState(2), session.uiState.first { it.sessionId == 2L })
        assertEquals(listOf(1L), repo.calls)
    }

    @Test fun lateReplyFromOldClientCannotOverwriteTheNewDevice() = withSession { repo, session ->
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val returned = CompletableDeferred<Unit>()
        repo.read = { id ->
            if (id == 1L) {
                started.complete(Unit)
                withContext(NonCancellable) { finish.await() }
                returned.complete(Unit)
            }
            VehicleSnapshot(model = "model-$id")
        }
        repo.vehicleSessionId.value = 1
        session.uiState.first { it.sessionId == 1L }
        session.refresh()
        started.await()
        // No intervening null emission, as with a quick reconnect to the same USB port.
        repo.vehicleSessionId.value = 2
        session.uiState.first { it.sessionId == 2L }
        session.refresh()
        session.uiState.first { !it.loading }
        finish.complete(Unit)
        returned.await()
        yield()
        assertEquals("model-2", session.uiState.value.snapshot?.model)
        repo.vehicleSessionId.value = null
        assertNull(session.uiState.first { it.sessionId == null }.snapshot)
    }

    @Test fun cancelledReadOnLiveConnectionDoesNotLeaveSpinnerRunning() = withSession { repo, session ->
        repo.vehicleSessionId.value = 1
        session.uiState.first { it.sessionId == 1L }
        repo.read = { throw CancellationException() }
        session.refresh()
        assertTrue(session.uiState.first { !it.loading }.failed)
        repo.read = { VehicleSnapshot() }
        session.refresh()
        assertFalse(session.uiState.first { !it.loading }.failed)
    }

    @Test fun aFailureRequiresManualRetryAndExposesNoExceptionText() = withSession { repo, session ->
        repo.vehicleSessionId.value = 1
        session.uiState.first { it.sessionId == 1L }
        repo.read = { throw IOException("sensitive") }
        session.refresh()
        val failure = session.uiState.first { it.failed }
        assertFalse(failure.toString().contains("sensitive"))
        assertEquals(listOf(1L), repo.calls)
        repo.read = { VehicleSnapshot() }
        session.refresh()
        assertFalse(session.uiState.first { !it.loading }.failed)
    }
}
