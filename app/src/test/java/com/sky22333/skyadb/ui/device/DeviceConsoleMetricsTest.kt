package com.sky22333.skyadb.ui.device

import com.sky22333.skyadb.vehicle.DataStorage
import org.junit.Assert.assertEquals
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
        assertNull(DeviceConsoleMetrics.parseMemoryToKiB(null))
        assertNull(DeviceConsoleMetrics.parseMemoryToKiB("unknown"))
    }

    @Test
    fun storageRingCalculatesFractionAndLabels() {
        val storage = DataStorage(
            totalKiB = 5_955_911L,
            usedKiB = 3_586_130L,
            availableKiB = 2_369_781L,
        )
        val ring = DeviceConsoleMetrics.storageRing(storage)
        assertEquals("5.68 GiB", ring.totalLabel)
        assertEquals("2.26 GiB", ring.availableLabel)
        assertNotNull(ring.usedFraction)
        assertEquals(0.602f, ring.usedFraction!!, 0.01f)
    }

    @Test
    fun memoryRingCalculatesFractionFromMeminfoStrings() {
        val ring = DeviceConsoleMetrics.memoryRing("5484032 kB", "3177185 kB")
        assertEquals("5.23 GiB", ring.totalLabel)
        assertEquals("3.03 GiB", ring.availableLabel)
        assertNotNull(ring.usedFraction)
        assertEquals(0.42f, ring.usedFraction!!, 0.02f)
    }

    @Test
    fun formatDurationHandlesMinutesAndHours() {
        assertEquals("00:00", DeviceConsoleMetrics.formatDuration(0L))
        assertEquals("12:48", DeviceConsoleMetrics.formatDuration((12 * 60 + 48) * 1000L))
        assertEquals("2:14:38", DeviceConsoleMetrics.formatDuration((2 * 3600 + 14 * 60 + 38) * 1000L))
    }

    @Test
    fun sessionBarsAlwaysStayNormalized() {
        val connectedBars = DeviceConsoleMetrics.sessionBars(38L, connected = true)
        assertEquals(6, connectedBars.size)
        assertTrue(connectedBars.all { it in 0.1f..1.0f })
        val idleBars = DeviceConsoleMetrics.sessionBars(null, connected = false)
        assertEquals(6, idleBars.size)
        assertTrue(idleBars.all { it in 0.1f..1.0f })
    }
}
