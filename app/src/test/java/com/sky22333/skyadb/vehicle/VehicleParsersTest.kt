package com.sky22333.skyadb.vehicle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VehicleParsersTest {
    @Test fun requiresAllThreeIdentifiersAndChecksFirmwareSeparately() {
        fun match(
            manufacturer: String? = " Great_wall ",
            model: String? = "\tMOTORS-cq9056",
            device: String? = "G6Sa\n",
            sdk: Int? = 27,
        ) = VehicleMatcher.match(manufacturer, model, device, sdk)

        assertEquals(VehicleProfile.H6, match())
        assertEquals(VehicleProfile.H6_UNVERIFIED, match(sdk = 28))
        assertEquals(VehicleProfile.H6_UNVERIFIED, match(sdk = null))
        assertEquals(VehicleProfile.GENERIC, match(manufacturer = "another brand"))
        assertEquals(VehicleProfile.GENERIC, match(model = "Vehicle.Carplay_Carbit"))
        assertEquals(VehicleProfile.GENERIC, match(device = "g6sa2"))
        assertEquals(VehicleProfile.GENERIC, match(manufacturer = null))
        assertEquals(VehicleProfile.GENERIC, match(model = " "))
        assertEquals(VehicleProfile.GENERIC, match(device = null))
    }

    @Test fun countsOnlyValidCpuSetsWithoutExpandingHugeRanges() {
        assertEquals(6, VehicleParsers.presentCores("0-3,6-7\n"))
        assertEquals(4, VehicleParsers.presentCores("0, 2-3,5"))
        assertEquals(1, VehicleParsers.presentCores("0"))
        for (malformed in listOf("", "-1", "4-2", "0-3,3", "0,,1", "0-2147483647", "0-999999999999", "Cores: 0")) {
            assertNull(malformed, VehicleParsers.presentCores(malformed))
        }
    }

    @Test fun memoryPreservesUnitsAndNeverSubstitutesFreeMemory() {
        val memory = VehicleParsers.memory("MemFree: 23 kB\nMemTotal: 1234567 kB\nMemAvailable:\t987 KiB")
        assertEquals("1234567 kB", memory?.total)
        assertEquals("987 KiB", memory?.available)
        assertNull(VehicleParsers.memory("MemTotal: 10 MB\nMemFree: 7 MB")?.available)
        assertNull(VehicleParsers.memory("MemFree: 5 kB\nMemTotal: n/a\nMemAvailable: -1 kB"))
        assertNull(VehicleParsers.memory("MemTotal: 15648"))
    }

    @Test fun readsTheDataMountAndUsesNamedColumnsInKiB() {
        val standard = """
            Filesystem      1K-blocks   Used Available Use% Mounted on
            /dev/root             400    300       100  75% /
            /dev/block/dm-1      5000   3000      1500  60% /data
        """.trimIndent()
        val reordered = """
            Filesystem      1024-blocks   Avail   Used  Capacity Mounted on
            /dev/block/platform/long-name
                                5000      1500    3000   60% /data
        """.trimIndent()
        val expected = DataStorage(5000, 3000, 1500)
        assertEquals(expected, VehicleParsers.storage(standard))
        assertEquals(expected, VehicleParsers.storage(reordered))
        assertNull(VehicleParsers.storage(standard.replace("/data", "/data/media")))
        assertNull(VehicleParsers.storage(standard.replace("1K-blocks", "512-blocks")))
        assertNull(VehicleParsers.storage(standard.replace("3000", "5G")))
        assertNull(VehicleParsers.storage(standard.replace("1500", "-1")))
        assertNull(VehicleParsers.storage("/dev/block/dm-1 5000 3000 1500 60% /data"))
    }

    @Test fun wmLabelsKeepOverridesSeparateEvenWhenPhysicalValueIsMissing() {
        val size = VehicleParsers.size("Override size: 1280x480\r\nPhysical size: 1920x720\n")
        val density = VehicleParsers.density("Physical density: 160\nOverride density: 120")
        assertEquals("1920x720", size?.physical)
        assertEquals("1280x480", size?.overridden)
        assertEquals(160, density?.physical)
        assertEquals(120, density?.overridden)
        assertNull(VehicleParsers.size("Override size: 1280x480")?.physical)
        assertNull(VehicleParsers.density("Physical density: 160")?.overridden)
        assertNull(VehicleParsers.size("Physical size: 0x0"))
        assertNull(VehicleParsers.density("Permission denied"))
    }
}
