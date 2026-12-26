package com.sky22333.skyadb.vehicle

import com.sky22333.skyadb.model.DeviceInfo
import java.io.IOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleReaderTest {
    private val outputs = mapOf(
        "getprop ro.product.manufacturer" to " Great_Wall\n",
        "getprop ro.product.model" to "Motors-CQ9056",
        "getprop ro.product.device" to "g6sa",
        "getprop ro.build.version.release" to "8.1.0",
        "getprop ro.build.version.sdk" to "27",
        "getprop ro.product.cpu.abilist" to "arm64-v8a,armeabi-v7a",
        "getprop ro.board.platform" to "example-board",
        "getprop ro.hardware" to "example-hardware",
        "cat /sys/devices/system/cpu/present" to "0-3,6-7",
        "cat /proc/meminfo" to "MemTotal: 123456 kB\nMemAvailable: 23456 kB",
        "df -k /data" to "Filesystem 1K-blocks Used Available Use% Mounted on\n/dev/test 5000 3000 1500 60% /data",
        "wm size" to "Physical size: 1920x720\nOverride size: 1280x480",
        "wm density" to "Physical density: 160\nOverride density: 120",
        "am get-current-user" to "0",
        "pm list packages -d" to "package:example.one\npackage:example.two\n",
        "settings get global policy_control" to "null",
    )

    @Test fun callsOnlyTheFixedReadOnlyListAndRetainsStructuredResults() = runBlocking {
        val calls = mutableListOf<String>()
        val result = VehicleReader.read(null) { query ->
            calls += query.command
            outputs.getValue(query.command)
        }
        assertEquals(outputs.keys, calls.toSet())
        assertEquals(outputs.size, calls.size)
        assertTrue(result.errors.isEmpty())
        assertTrue(result.fromDeviceInfo.isEmpty())
        assertTrue(result.capturedAtMillis > 0)
        assertTrue(result.elapsedMillis >= 0)
        assertEquals(VehicleProfile.H6, result.profile)
        assertEquals("Great_Wall", result.manufacturer)
        assertEquals(6, result.presentCores)
        assertEquals("23456 kB", result.memoryAvailable)
        assertEquals(5000L, result.storage?.totalKiB)
        assertEquals("1920x720", result.physicalSize)
        assertEquals("1280x480", result.overrideSize)
        assertEquals(160, result.physicalDensity)
        assertEquals(120, result.overrideDensity)
        assertEquals(0, result.currentUser)
        assertEquals(2, result.disabledPackageCount)
        assertEquals("null", result.policyControl)
    }

    @Test fun onlyReusesKnownCompletePropertiesFromTheSameSession() = runBlocking {
        val info = DeviceInfo(
            brand = "Vehicle.Carplay_Carbit",
            manufacturer = "  GREAT_WALL ",
            model = "未知",
            device = "Unknown",
            androidVersion = "8.1.0",
            sdk = "not a number",
            abi = "arm64-v8a",
            buildId = "",
            securityPatch = "",
            resolution = "1920x720",
            battery = "",
        )
        val calls = mutableListOf<VehicleQuery>()
        val result = VehicleReader.read(info) {
            calls += it
            outputs.getValue(it.command)
        }
        assertEquals(setOf(VehicleQuery.MANUFACTURER, VehicleQuery.ANDROID_VERSION), result.fromDeviceInfo)
        assertEquals(VehicleQuery.entries.toSet() - result.fromDeviceInfo, calls.toSet())
        assertEquals("GREAT_WALL", result.manufacturer)
        assertEquals(VehicleProfile.H6, result.profile)
        assertEquals("arm64-v8a,armeabi-v7a", result.abiList)
        assertEquals("1280x480", result.overrideSize)
    }

    @Test fun isolatesTimeoutPermissionFailureAndInvalidOutputPerQuery() = runBlocking {
        val result = VehicleReader.read(null) {
            when (it) {
                VehicleQuery.MODEL -> " \n"
                VehicleQuery.MEMORY -> throw SocketTimeoutException("private log")
                VehicleQuery.STORAGE -> "df: /data: Permission denied"
                VehicleQuery.DENSITY -> throw SecurityException("private account")
                VehicleQuery.CPU_PRESENT -> "7-3"
                VehicleQuery.DISABLED_PACKAGES -> throw IOException("private token")
                else -> outputs.getValue(it.command)
            }
        }
        assertEquals(VehicleProfile.GENERIC, result.profile)
        assertNull(result.memoryTotal)
        assertNull(result.disabledPackageCount)
        assertEquals(VehicleError.UNAVAILABLE, result.errors[VehicleQuery.MODEL])
        assertEquals(VehicleError.TIMEOUT, result.errors[VehicleQuery.MEMORY])
        assertEquals(VehicleError.DENIED, result.errors[VehicleQuery.STORAGE])
        assertEquals(VehicleError.DENIED, result.errors[VehicleQuery.DENSITY])
        assertEquals(VehicleError.INVALID, result.errors[VehicleQuery.CPU_PRESENT])
        assertEquals(VehicleError.FAILED, result.errors[VehicleQuery.DISABLED_PACKAGES])
        assertEquals("1920x720", result.physicalSize)
        assertEquals("null", result.policyControl)
        assertFalse(result.toString().contains("private"))
    }

    @Test fun detectsShellPermissionErrorsWithoutMisclassifyingPackageNames() {
        assertTrue(VehicleReader.isDenied("Security exception: restricted setting"))
        assertTrue(VehicleReader.isDenied("java.lang.SecurityException: missing permission"))
        assertTrue(VehicleReader.isDenied("Permission Denial: requires DUMP"))
        assertTrue(VehicleReader.isDenied("cat: Operation not permitted"))
        assertFalse(VehicleReader.isDenied("package:com.example.securityexception"))
    }

    @Test fun blankOutputCannotIdentifyVehicleAndSuccessfulEmptyListCountsAsZero() = runBlocking {
        val result = VehicleReader.read(null) { "" }
        assertEquals(VehicleProfile.GENERIC, result.profile)
        assertEquals(0, result.disabledPackageCount)
        assertEquals(VehicleQuery.entries.size - 1, result.errors.size)
        assertTrue(result.errors.values.all { it == VehicleError.UNAVAILABLE })
    }

    @Test fun cancellationStopsAllSubsequentReads() {
        val calls = mutableListOf<VehicleQuery>()
        assertThrows(CancellationException::class.java) {
            runBlocking {
                VehicleReader.read(null) {
                    calls += it
                    throw CancellationException()
                }
            }
        }
        assertEquals(listOf(VehicleQuery.MANUFACTURER), calls)
    }

    @Test fun clipboardOnlyContainsApprovedMetricsAndErrorCodes() = runBlocking {
        val result = VehicleReader.read(null) {
            when (it) {
                VehicleQuery.MANUFACTURER -> "account@example.invalid"
                VehicleQuery.MODEL -> "serial_ABCDEF"
                VehicleQuery.ANDROID_VERSION -> "192.0.2.1"
                VehicleQuery.HARDWARE -> "Bearer secret"
                VehicleQuery.POLICY_CONTROL -> "immersive.full=private.app"
                VehicleQuery.STORAGE -> throw IOException("private log")
                else -> outputs.getValue(it.command)
            }
        }
        val summary = result.redactedSummary()
        assertTrue(summary.contains("profile=GENERIC"))
        assertTrue(summary.contains("SDK=27"))
        assertTrue(summary.contains("size=1920x720"))
        assertTrue(summary.contains("STORAGE=FAILED"))
        for (value in listOf("account", "ABCDEF", "192.0.2.1", "secret", "private", "example.one", "g6sa")) {
            assertFalse(value, summary.contains(value))
        }
    }
}
