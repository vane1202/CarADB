package com.sky22333.skyadb.ui.device

import com.sky22333.skyadb.diagnostics.HeartbeatMetrics
import com.sky22333.skyadb.diagnostics.HeartbeatState
import com.sky22333.skyadb.performance.CpuUsageSnapshot
import com.sky22333.skyadb.performance.MemorySnapshot
import com.sky22333.skyadb.performance.StorageSnapshot
import com.sky22333.skyadb.vehicle.DataStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceConsoleMetricsTest {

    @Test
    fun parseMemoryToKiBHandlesMeminfoAndHumanUnits() {
        assertEquals(5484032.0, DeviceConsoleMetrics.parseMemoryToKiB("5484032 kB")!!, 0.01)
        assertEquals(512.0 * 1024.0, DeviceConsoleMetrics.parseMemoryToKiB("512 MiB")!!, 0.01)
        assertEquals(5.23 * 1024.0 * 1024.0, DeviceConsoleMetrics.parseMemoryToKiB("5.23 GiB")!!, 1.0)
        assertEquals(0.0, DeviceConsoleMetrics.parseMemoryToKiB("0 kB")!!, 0.001)
        assertNull(DeviceConsoleMetrics.parseMemoryToKiB(null))
        assertNull(DeviceConsoleMetrics.parseMemoryToKiB("unknown"))
    }

    @Test
    fun storageRingCalculatesFractionAndLabelsAndHandlesRealZero() {
        val storage = DataStorage(
            totalKiB = 5_955_911L,
            usedKiB = 3_586_130L,
            availableKiB = 2_369_781L,
        )
        val ring = DeviceConsoleMetrics.storageRing(storage)
        assertEquals("5.68 GiB", ring.totalLabel)
        assertEquals("2.26 GiB", ring.availableLabel)
        assertEquals("3.42 GiB", ring.usedLabel)
        assertNotNull(ring.usedFraction)
        assertEquals(0.602f, ring.usedFraction!!, 0.01f)

        val zeroUsed = DataStorage(totalKiB = 2_097_152L, usedKiB = 0L, availableKiB = 2_097_152L)
        val zeroRing = DeviceConsoleMetrics.storageRing(zeroUsed)
        assertEquals("0 KiB", zeroRing.usedLabel)
        assertEquals(0f, zeroRing.usedFraction!!, 0.0001f)
    }

    @Test
    fun memoryRingCalculatesFractionFromMeminfoStrings() {
        val ring = DeviceConsoleMetrics.memoryRing("5484032 kB", "3177185 kB")
        assertEquals("5.23 GiB", ring.totalLabel)
        assertEquals("3.03 GiB", ring.availableLabel)
        assertEquals("2.20 GiB", ring.usedLabel)
        assertNotNull(ring.usedFraction)
        assertEquals(0.42f, ring.usedFraction!!, 0.02f)
    }

    @Test
    fun performanceRingsDistinguishCpuMemoryStorageAndRealZero() {
        val cpuZero = DeviceConsoleMetrics.cpuRing(
            CpuUsageSnapshot(usagePercent = 0.0, coreCount = 8, sampledAtMillis = 1L, intervalMillis = 1_000L, source = "/proc/stat"),
        )
        assertEquals("0.0%", cpuZero.usageLabel)
        assertEquals(8, cpuZero.coreCount)
        assertEquals(0f, cpuZero.usedFraction!!, 0.0001f)

        val cpuMissing = DeviceConsoleMetrics.cpuRing(
            CpuUsageSnapshot(usagePercent = null, coreCount = 6, sampledAtMillis = 1L, intervalMillis = null, source = "/proc/stat"),
        )
        assertNull(cpuMissing.usageLabel)
        assertNull(cpuMissing.usedFraction)
        assertEquals(6, cpuMissing.coreCount)

        val mem = DeviceConsoleMetrics.performanceMemoryRing(
            MemorySnapshot(
                totalKiB = 4_194_304L,
                availableKiB = 1_048_576L,
                freeKiB = 524_288L,
                sampledAtMillis = 1L,
                source = "/proc/meminfo",
            ),
        )
        assertEquals("4.00 GB", mem.totalLabel)
        assertEquals("1.00 GB", mem.availableLabel)
        assertEquals("3.00 GB", mem.usedLabel)
        assertEquals(0.75f, mem.usedFraction!!, 0.001f)

        val storage = DeviceConsoleMetrics.performanceStorageRing(
            StorageSnapshot(
                totalKiB = 10_485_760L,
                usedKiB = 2_621_440L,
                availableKiB = 7_864_320L,
                sampledAtMillis = 1L,
                source = "df /data",
            ),
        )
        assertEquals("10.00 GB", storage.totalLabel)
        assertEquals("2.50 GB", storage.usedLabel)
        assertEquals("7.50 GB", storage.availableLabel)
        assertEquals(0.25f, storage.usedFraction!!, 0.001f)
    }

    @Test
    fun formatDurationHandlesMinutesAndHours() {
        assertEquals("00:00", DeviceConsoleMetrics.formatDuration(0L))
        assertEquals("12:48", DeviceConsoleMetrics.formatDuration((12 * 60 + 48) * 1000L))
        assertEquals("2:14:38", DeviceConsoleMetrics.formatDuration((2 * 3600 + 14 * 60 + 38) * 1000L))
    }

    @Test
    fun sessionBarsReturnEmptyWhenDisconnectedOrNoSampleAndNormalizeRealSamples() {
        assertTrue(DeviceConsoleMetrics.sessionBars(null, connected = false).isEmpty())
        assertTrue(DeviceConsoleMetrics.sessionBars(38L, connected = false).isEmpty())
        assertTrue(DeviceConsoleMetrics.sessionBars(null, connected = true).isEmpty())

        val zeroLatencyBars = DeviceConsoleMetrics.sessionBars(0L, connected = true)
        assertEquals(6, zeroLatencyBars.size)
        assertTrue(zeroLatencyBars.all { it in 0.1f..1.0f })

        val connectedBars = DeviceConsoleMetrics.sessionBars(38L, connected = true)
        assertEquals(6, connectedBars.size)
        assertTrue(connectedBars.all { it in 0.1f..1.0f })
    }

    @Test
    fun hasRealHeartbeatSampleRejectsDisconnectedStoppedAndStaleSession() {
        val healthy = HeartbeatMetrics(
            sessionId = 5L,
            state = HeartbeatState.HEALTHY,
            connectedAtMillis = 100L,
            lastLatencyMillis = 24L,
        )
        assertTrue(DeviceConsoleMetrics.hasRealHeartbeatSample(healthy, isConnected = true, activeSessionId = 5L))
        assertFalse(DeviceConsoleMetrics.hasRealHeartbeatSample(healthy, isConnected = false, activeSessionId = 5L))
        assertFalse(DeviceConsoleMetrics.hasRealHeartbeatSample(healthy, isConnected = true, activeSessionId = 6L))
        assertFalse(
            DeviceConsoleMetrics.hasRealHeartbeatSample(
                healthy.copy(lastLatencyMillis = null),
                isConnected = true,
                activeSessionId = 5L,
            ),
        )
        assertFalse(
            DeviceConsoleMetrics.hasRealHeartbeatSample(
                healthy.copy(state = HeartbeatState.STOPPED_BY_USER),
                isConnected = true,
                activeSessionId = 5L,
            ),
        )
    }
}
