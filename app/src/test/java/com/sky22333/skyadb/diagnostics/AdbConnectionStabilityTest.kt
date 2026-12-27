package com.sky22333.skyadb.diagnostics

import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.vehicle.VehicleBatchQuery
import com.sky22333.skyadb.vehicle.VehicleCacheTelemetry
import com.sky22333.skyadb.vehicle.VehicleQuery
import com.sky22333.skyadb.vehicle.VehicleReader
import com.sky22333.skyadb.vehicle.VehicleStaticCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdbConnectionStabilityTest {
    @Test
    fun longDurationHeartbeatMaintainsHealthAcrossHoursAndRecoversFromTransientBlip() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var now = 1_000_000L
        var pingOk = true
        var reconnectCalls = 0
        val monitor = AdbHeartbeatMonitor(
            scope = scope,
            intervalMillis = 60_000L,
            failureThreshold = 2,
            maxReconnectAttempts = 3,
            clockMillis = { now },
            ping = { pingOk },
            reconnect = {
                reconnectCalls++
                true
            },
        )

        monitor.onSessionStarted(sessionId = 1L)
        // Simulate 2 hours (480 probes at 15s intervals)
        repeat(480) { step ->
            now += 15_000L
            // Inject a single transient failure at step 200 (below failureThreshold=2)
            pingOk = step != 200
            val ok = monitor.probeOnce()
            if (step == 200) {
                assertFalse(ok)
                assertEquals(1, monitor.metrics.value.consecutiveFailures)
            } else {
                assertTrue(ok)
                assertEquals(HeartbeatState.HEALTHY, monitor.metrics.value.state)
                assertEquals(0, monitor.metrics.value.consecutiveFailures)
            }
        }
        assertEquals(7_200_000L, monitor.metrics.value.connectedDurationMillis(now))
        assertEquals(0, reconnectCalls)
        assertEquals(1, monitor.metrics.value.totalFailures)

        scope.cancel()
    }

    @Test
    fun repeatedConnectAndDisconnectCyclesIsolateSessionsAndPreventStaleReconnect() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var now = 10_000L
        var pingOk = true
        var reconnectCalls = 0
        val monitor = AdbHeartbeatMonitor(
            scope = scope,
            intervalMillis = 60_000L,
            failureThreshold = 2,
            maxReconnectAttempts = 2,
            clockMillis = { now },
            ping = { pingOk },
            reconnect = {
                reconnectCalls++
                false
            },
        )

        repeat(25) { cycle ->
            val sid = (cycle + 1).toLong()
            pingOk = true
            monitor.onSessionStarted(sid)
            assertEquals(sid, monitor.metrics.value.sessionId)
            assertTrue(monitor.probeOnce())
            assertEquals(HeartbeatState.HEALTHY, monitor.metrics.value.state)

            now += 5_000L
            if (cycle % 2 == 0) {
                monitor.onUserDisconnected()
                assertEquals(HeartbeatState.STOPPED_BY_USER, monitor.metrics.value.state)
            } else {
                monitor.onUsbDetached()
                assertEquals(HeartbeatState.DETACHED, monitor.metrics.value.state)
            }
            // Probes after disconnect/detach must never trigger ping or auto-reconnect
            pingOk = false
            assertFalse(monitor.probeOnce())
        }

        assertEquals(0, reconnectCalls)
        scope.cancel()
    }

    @Test
    fun staticCacheInvalidatesOnFirmwareOrConfigChangeAndMergesDisplayQuery() = runBlocking {
        VehicleCacheTelemetry.reset()
        var now = 100_000L
        val cache = VehicleStaticCache(ttlMillis = 600_000L, clockMillis = { now })

        val h6FirmwareA = DeviceInfo(
            brand = "Haval",
            manufacturer = "Great_Wall",
            model = "Motors-CQ9056",
            device = "g6sa",
            androidVersion = "8.1.0",
            sdk = "27",
            abi = "arm64-v8a",
            buildId = "FW-A",
            securityPatch = "2020-01-01",
            resolution = "1920x720",
            battery = "未知",
        )
        val h6FirmwareB = h6FirmwareA.copy(buildId = "FW-B")

        var mergedCalls = 0
        val individualQueries = mutableListOf<VehicleQuery>()

        suspend fun fakeMergedDisplay(cmd: String): String {
            assertEquals(VehicleBatchQuery.mergedDisplayCommand, cmd)
            mergedCalls++
            return "__CARADB_SIZE__\nPhysical size: 1920x720\n__CARADB_DENSITY__\nPhysical density: 160\n"
        }

        suspend fun fakeQuery(q: VehicleQuery): String {
            individualQueries += q
            return when (q) {
                VehicleQuery.ABI_LIST -> "arm64-v8a"
                VehicleQuery.BOARD_PLATFORM -> "mtk"
                VehicleQuery.HARDWARE -> "g6sa"
                VehicleQuery.CPU_PRESENT -> "0-5"
                VehicleQuery.MEMORY -> "MemTotal: 4096000 kB\nMemAvailable: 2048000 kB"
                VehicleQuery.STORAGE -> "Filesystem 1K-blocks Used Available Use% Mounted on\n/dev/dm-0 5954664 3000000 2954664 51% /data"
                VehicleQuery.CURRENT_USER -> "0"
                VehicleQuery.DISABLED_PACKAGES -> "package:com.example.one"
                VehicleQuery.POLICY_CONTROL -> "null"
                else -> ""
            }
        }

        // First read: uses merged display query once (SIZE & DENSITY never called individually)
        val first = VehicleReader.readOptimized(
            info = h6FirmwareA,
            cache = cache,
            mergedDisplayQuery = ::fakeMergedDisplay,
            query = ::fakeQuery,
        )
        assertEquals("1920x720", first.physicalSize)
        assertEquals(160, first.physicalDensity)
        assertEquals(1, first.disabledPackageCount)
        assertEquals(1, mergedCalls)
        assertFalse(VehicleQuery.SIZE in individualQueries)
        assertFalse(VehicleQuery.DENSITY in individualQueries)

        // Second read on same H6 & firmware: hits static cache (SIZE, DENSITY, DISABLED_PACKAGES skipped)
        individualQueries.clear()
        val second = VehicleReader.readOptimized(
            info = h6FirmwareA,
            cache = cache,
            mergedDisplayQuery = ::fakeMergedDisplay,
            query = ::fakeQuery,
        )
        assertEquals(1, second.disabledPackageCount)
        assertEquals(1, mergedCalls)
        assertFalse(VehicleQuery.DISABLED_PACKAGES in individualQueries)
        assertFalse(VehicleQuery.ABI_LIST in individualQueries)

        // Config change bumps configVersion -> invalidates cache
        cache.bumpConfigVersion("app_enabled_changed")
        individualQueries.clear()
        VehicleReader.readOptimized(
            info = h6FirmwareA,
            cache = cache,
            mergedDisplayQuery = ::fakeMergedDisplay,
            query = ::fakeQuery,
        )
        assertEquals(2, mergedCalls)
        assertTrue(VehicleQuery.DISABLED_PACKAGES in individualQueries)

        // Firmware change (FW-A -> FW-B) -> must NOT reuse FW-A cache
        individualQueries.clear()
        VehicleReader.readOptimized(
            info = h6FirmwareB,
            cache = cache,
            mergedDisplayQuery = ::fakeMergedDisplay,
            query = ::fakeQuery,
        )
        assertEquals(3, mergedCalls)
        assertTrue(VehicleQuery.ABI_LIST in individualQueries)
        assertTrue(VehicleCacheTelemetry.metrics.value.invalidations >= 2)
    }

    @Test
    fun manualClearRecordsAuditEventAndReportIncludesMetadata() {
        StructuredLogStore.clear()
        VehicleCacheTelemetry.reset()
        VehicleCacheTelemetry.recordHit(capturedAtMillis = 1_700_000_000_000L)
        VehicleCacheTelemetry.recordMiss()
        ReportContextTracker.updateSessionId("s-42")

        StructuredLogStore.record(
            StructuredLogEntry(
                id = "1",
                sessionId = "s-42",
                profileId = "CA-0001",
                vehicleProfile = "H6",
                category = LogCategory.VEHICLE,
                level = LogLevel.INFO,
                operation = "VEHICLE_IDENTIFIED",
                startedAtMillis = 1000L,
                endedAtMillis = 1157L,
                durationMs = 157L,
                status = "OK",
                clientVersion = "1.0.0",
            ),
        )

        val txtBeforeClear = StructuredLogStore.exportRedactedTxt()
        assertTrue(txtBeforeClear.contains("会话ID=s-42"))
        assertTrue(txtBeforeClear.contains("1 hits / 1 misses"))
        assertTrue(txtBeforeClear.contains("Build "))

        val cleared = StructuredLogStore.clearWithAudit(backedUp = true, sessionId = "s-42")
        assertEquals(1, cleared)
        val entries = StructuredLogStore.entries.value
        assertEquals(1, entries.size)
        val audit = entries.first()
        assertEquals(LogCategory.AUDIT, audit.category)
        assertEquals("MANUAL_LOG_CLEAR_STRUCTURED", audit.operation)
        assertEquals("SUCCESS", audit.status)
        assertNotNull(audit.reason)
        assertTrue(audit.reason!!.contains("cleared=1"))
        assertTrue(audit.reason!!.contains("backedUp=true"))
    }
}
