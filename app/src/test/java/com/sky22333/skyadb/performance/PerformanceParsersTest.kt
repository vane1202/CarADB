package com.sky22333.skyadb.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceParsersTest {
    @Test
    fun computesDifferentialCpuUsageBetweenSamples() {
        val firstRaw = """
            cpu  1000 100 500 8400 0 0 0 0 0 0
            cpu0 500 50 250 4200 0 0 0 0 0 0
        """.trimIndent()
        val secondRaw = """
            cpu  1200 100 600 9100 0 0 0 0 0 0
            cpu0 600 50 300 4550 0 0 0 0 0 0
        """.trimIndent()

        val s1 = PerformanceParsers.parseProcStat(firstRaw, sampledAtMillis = 1_000L, coreCount = 6)
        val s2 = PerformanceParsers.parseProcStat(secondRaw, sampledAtMillis = 4_000L, coreCount = 6)
        assertNotNull(s1)
        assertNotNull(s2)

        val firstUsage = PerformanceParsers.computeCpuUsage(previous = null, current = s1)
        assertNotNull(firstUsage)
        assertNull(firstUsage!!.usagePercent)
        assertEquals("/proc/stat 差分", firstUsage.source)
        assertEquals(1_000L, firstUsage.sampledAtMillis)

        // total delta = 11000 - 10000 = 1000, idle delta = 9100 - 8400 = 700 -> 30.0%
        val secondUsage = PerformanceParsers.computeCpuUsage(previous = s1, current = s2)
        assertNotNull(secondUsage)
        assertEquals(30.0, secondUsage!!.usagePercent!!, 0.01)
        assertEquals(3_000L, secondUsage.intervalMillis)
        assertEquals(6, secondUsage.coreCount)
    }

    @Test
    fun parsesMemInfoWithoutSubstitutedMemFree() {
        val withAvail = """
            MemTotal:        4096000 kB
            MemFree:          204800 kB
            MemAvailable:    1024000 kB
        """.trimIndent()
        val parsed = PerformanceParsers.parseMemInfo(withAvail, sampledAtMillis = 2_000L)
        assertNotNull(parsed)
        assertEquals(4096000L, parsed!!.totalKiB)
        assertEquals(1024000L, parsed.availableKiB)
        assertEquals(204800L, parsed.freeKiB)
        assertEquals(3072000L, parsed.usedKiB)
        assertEquals("/proc/meminfo", parsed.source)

        val withoutAvail = """
            MemTotal:        4096000 kB
            MemFree:          204800 kB
        """.trimIndent()
        val missing = PerformanceParsers.parseMemInfo(withoutAvail, sampledAtMillis = 3_000L)
        assertNotNull(missing)
        assertNull(missing!!.availableKiB)
        assertNull(missing.usedKiB)
        assertEquals(204800L, missing.freeKiB)
    }

    @Test
    fun parsesDataStorageAndProcessesInBothFormats() {
        val dfOutput = """
            Filesystem     1K-blocks    Used Available Use% Mounted on
            /dev/block/dm-0  5954664 3100000   2854664  53% /data
        """.trimIndent()
        val storage = PerformanceParsers.parseDataStorage(dfOutput, sampledAtMillis = 5_000L)
        assertNotNull(storage)
        assertEquals(5954664L, storage!!.totalKiB)
        assertEquals(2854664L, storage.availableKiB)
        assertEquals("df -k /data", storage.source)

        val psCompact = """
            PID   RSS NAME
            101 12000 com.tencent.qqmusiccar
            102 64000 com.dudu.launcher
            103  8000 system_server
        """.trimIndent()
        val procCompact = PerformanceParsers.parseProcesses(psCompact, sampledAtMillis = 6_000L, source = "ps -A -o PID,RSS,NAME")
        assertNotNull(procCompact)
        assertEquals(3, procCompact!!.totalCount)
        assertEquals("com.dudu.launcher", procCompact.topProcesses.first().name)
        assertEquals(64000L, procCompact.topProcesses.first().rssKiB)

        val psStandard = """
            USER           PID  PPID     VSZ    RSS WCHAN            ADDR S NAME
            system        2001   500 1200000  95000 SyS_epoll_wait      0 S com.autonavi.amapauto
            u0_a12        2002   500  800000  42000 SyS_epoll_wait      0 S com.android.systemui
        """.trimIndent()
        val procStandard = PerformanceParsers.parseProcesses(psStandard, sampledAtMillis = 7_000L, source = "ps -A")
        assertNotNull(procStandard)
        assertEquals(2, procStandard!!.totalCount)
        assertEquals(2001, procStandard.topProcesses.first().pid)
    }

    @Test
    fun comparesBaselineAndCurrentSnapshotsForAppSwitching() {
        val baseline = PerformanceSnapshot(
            sessionId = "usb-1",
            sampledAtMillis = 10_000L,
            cpu = CpuUsageSnapshot(15.0, 6, 10_000L, 3_000L),
            memory = MemorySnapshot(4_000_000L, 1_500_000L, 300_000L, 10_000L),
            storage = StorageSnapshot(5_000_000L, 2_500_000L, 2_500_000L, 10_000L),
            processes = ProcessSnapshot(
                totalCount = 120,
                topProcesses = listOf(
                    ProcessEntry(100, 80_000L, "com.dudu.launcher"),
                    ProcessEntry(200, 50_000L, "com.tencent.qqmusiccar"),
                ),
                sampledAtMillis = 10_000L,
                source = "ps -A",
            ),
        )
        val current = PerformanceSnapshot(
            sessionId = "usb-1",
            sampledAtMillis = 16_000L,
            cpu = CpuUsageSnapshot(42.5, 6, 16_000L, 3_000L),
            memory = MemorySnapshot(4_000_000L, 1_100_000L, 200_000L, 16_000L),
            storage = StorageSnapshot(5_000_000L, 2_502_000L, 2_498_000L, 16_000L),
            processes = ProcessSnapshot(
                totalCount = 123,
                topProcesses = listOf(
                    ProcessEntry(100, 80_000L, "com.dudu.launcher"),
                    ProcessEntry(200, 140_000L, "com.tencent.qqmusiccar"),
                    ProcessEntry(300, 110_000L, "com.autonavi.amapauto"),
                ),
                sampledAtMillis = 16_000L,
                source = "ps -A",
            ),
        )

        val diff = PerformanceParsers.compareSnapshots(baseline, current)
        assertEquals(27.5, diff.cpuDeltaPercent!!, 0.01)
        assertEquals(-400_000L, diff.availableMemoryDeltaKiB)
        assertEquals(-2_000L, diff.availableStorageDeltaKiB)
        assertEquals(3, diff.processCountDelta)
        assertTrue(diff.topProcessChanges.any { it.name == "com.autonavi.amapauto" && it.deltaRssKiB == 110_000L })
        assertTrue(diff.topProcessChanges.any { it.name == "com.tencent.qqmusiccar" && it.deltaRssKiB == 90_000L })
    }
}
