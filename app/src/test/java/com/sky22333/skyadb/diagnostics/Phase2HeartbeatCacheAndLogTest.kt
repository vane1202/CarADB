package com.sky22333.skyadb.diagnostics

import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.vehicle.VehicleBatchQuery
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase2HeartbeatCacheAndLogTest {
    @Test
    fun heartbeatTracksHealthStopsOnUserDisconnectAndPausesInBackground() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var pingOk = true
        var reconnectCalls = 0
        val monitor = AdbHeartbeatMonitor(
            scope = scope,
            intervalMillis = 60_000L,
            failureThreshold = 2,
            maxReconnectAttempts = 2,
            ping = { pingOk },
            reconnect = {
                reconnectCalls++
                false
            },
        )

        monitor.onSessionStarted(101L)
        assertTrue(monitor.probeOnce())
        assertEquals(HeartbeatState.HEALTHY, monitor.metrics.value.state)

        // Background pause stops polling
        monitor.setForeground(false)
        assertEquals(HeartbeatState.PAUSED_BACKGROUND, monitor.metrics.value.state)
        monitor.setForeground(true)
        assertEquals(HeartbeatState.HEALTHY, monitor.metrics.value.state)

        // Consecutive failures trigger bounded reconnect attempts
        pingOk = false
        assertFalse(monitor.probeOnce())
        assertEquals(1, monitor.metrics.value.consecutiveFailures)
        assertFalse(monitor.probeOnce())
        assertEquals(2, reconnectCalls)

        // User disconnect stops further probes & auto-reconnect
        monitor.onUserDisconnected()
        assertEquals(HeartbeatState.STOPPED_BY_USER, monitor.metrics.value.state)
        assertFalse(monitor.probeOnce())

        scope.cancel()
    }

    @Test
    fun staticCacheIsolatesVehiclesAndBatchQueryParsesMergedOutput() = runBlocking {
        val cache = VehicleStaticCache()
        var queryCount = 0
        val h6Info = DeviceInfo(
            brand = "Haval",
            manufacturer = "Great_Wall",
            model = "Motors-CQ9056",
            device = "g6sa",
            androidVersion = "8.1.0",
            sdk = "27",
            abi = "arm64-v8a",
            buildId = "B1",
            securityPatch = "2020-01-01",
            resolution = "1920x720",
            battery = "未知",
        )

        suspend fun fakeQuery(q: VehicleQuery): String {
            queryCount++
            return when (q) {
                VehicleQuery.ABI_LIST -> "arm64-v8a"
                VehicleQuery.BOARD_PLATFORM -> "mtk"
                VehicleQuery.HARDWARE -> "g6sa"
                VehicleQuery.CPU_PRESENT -> "0-5"
                VehicleQuery.MEMORY -> "MemTotal: 4096000 kB\nMemAvailable: 2048000 kB"
                VehicleQuery.STORAGE -> "Filesystem 1K-blocks Used Available Use% Mounted on\n/dev/dm-0 5954664 3000000 2954664 51% /data"
                VehicleQuery.SIZE -> "Physical size: 1920x720"
                VehicleQuery.DENSITY -> "Physical density: 160"
                VehicleQuery.CURRENT_USER -> "0"
                VehicleQuery.DISABLED_PACKAGES -> "package:com.test.disabled"
                VehicleQuery.POLICY_CONTROL -> "null"
                else -> ""
            }
        }

        val first = VehicleReader.readOptimized(h6Info, cache, includeDisabledPackages = false, query = ::fakeQuery)
        assertEquals("1920x720", first.physicalSize)
        assertNull(first.disabledPackageCount)
        val firstQueries = queryCount

        // Second read on same H6 reuses static cache (fewer queries)
        queryCount = 0
        val second = VehicleReader.readOptimized(h6Info, cache, includeDisabledPackages = false, query = ::fakeQuery)
        assertEquals("1920x720", second.physicalSize)
        assertTrue(queryCount < firstQueries)

        // Switching to X5 PLUS must NOT reuse H6's cache
        val x5Info = DeviceInfo(
            brand = "Changan",
            manufacturer = "Changan",
            model = "X5PLUS",
            device = "spm8666",
            androidVersion = "9.0",
            sdk = "28",
            abi = "arm64-v8a",
            buildId = "B2",
            securityPatch = "2025-09-26",
            resolution = "1920x720",
            battery = "未知",
        )
        assertNull(cache.get("Changan|X5PLUS|spm8666|28"))
        assertEquals("X5PLUS", x5Info.model)

        val merged = """
            __CARADB_SIZE__
            Physical size: 1920x720
            __CARADB_DENSITY__
            Physical density: 160
            __CARADB_CORES__
            0-7
            __CARADB_USER__
            0
        """.trimIndent()
        val parsed = VehicleBatchQuery.parseMerged(merged)
        assertEquals("Physical size: 1920x720", parsed.sizeOutput)
        assertEquals("Physical density: 160", parsed.densityOutput)
        assertEquals("0-7", parsed.coresOutput)
        assertEquals("0", parsed.userOutput)
    }

    @Test
    fun structuredLogFiltersAndRedactsSensitiveFields() {
        StructuredLogStore.clear()
        StructuredLogStore.record(
            StructuredLogEntry(
                id = "1",
                sessionId = "s-h6",
                profileId = "CA-0001",
                vehicleProfile = "H6",
                category = LogCategory.USB,
                level = LogLevel.INFO,
                operation = "CONNECT",
                startedAtMillis = 1_000L,
                endedAtMillis = 1_103L,
                durationMs = 103L,
                status = "OK",
                reason = "ip 192.168.1.50 sk-secret12345678",
                clientVersion = "V0.4",
                targetAndroid = "8.1.0",
                targetSdk = 27,
            ),
        )
        StructuredLogStore.record(
            StructuredLogEntry(
                id = "2",
                sessionId = "s-x5",
                profileId = "CA-0002",
                vehicleProfile = "CA-0002",
                category = LogCategory.HEARTBEAT,
                level = LogLevel.ERROR,
                operation = "PING",
                startedAtMillis = 2_000L,
                endedAtMillis = 5_000L,
                durationMs = 3_000L,
                status = "TIMEOUT",
                clientVersion = "V0.4",
            ),
        )

        val h6Only = StructuredLogStore.filter(StructuredLogFilter(vehicleProfile = "H6"))
        assertEquals(1, h6Only.size)
        val json = StructuredLogStore.exportRedactedJson(StructuredLogFilter(vehicleProfile = "H6"))
        assertFalse(json.contains("192.168.1.50"))
        assertFalse(json.contains("sk-secret12345678"))
        assertTrue(json.contains("[IP]"))
        assertTrue(json.contains("[KEY]"))
    }
}
