package com.sky22333.skyadb.vehicle.center

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3HardwareAndFullscreenTest {
    @Test
    fun parsesExtendedHardwareMetricsGracefully() {
        assertEquals(1800000L, HardwareExtendedParsers.parseFreqKhz("1800000\n"))
        assertNull(HardwareExtendedParsers.parseFreqKhz("Permission denied"))
        assertEquals(42.5, HardwareExtendedParsers.parseThermalCelsius("42500")!!, 0.01)
        assertEquals("1h 1m 5s", HardwareExtendedParsers.parseUptimeSeconds("3665.42 1200.00"))
        val ext = HardwareExtendedParsers.parseExternalStorageLine(
            "Filesystem Size Used Avail Use% Mounted on\n/dev/fuse 24G 5G 19G 21% /sdcard",
        )
        assertTrue(ext!!.endsWith("/sdcard"))
    }

    @Test
    fun batchFullscreenPreviewProtectsCoreAndAllowsMultipleOptionalApps() {
        val snap = PolicyControlSnapshot(
            sessionId = "s1",
            deviceKey = "H6",
            rawValue = "immersive.status=com.foo.bar",
            keyPresence = PolicyKeyPresence.PRESENT,
            parsed = PolicyControlEngine.parse("immersive.status=com.foo.bar", PolicyKeyPresence.PRESENT),
            capturedAtMillis = 1_000L,
        )
        val protections = mapOf(
            "com.sfcar.launcher" to VehicleAppProtection.KNOWN_OPTIONAL,
            "com.tencent.qqmusiccar" to VehicleAppProtection.KNOWN_OPTIONAL,
            "cn.loopon.app.navi" to VehicleAppProtection.PROTECTED_CORE,
        )

        val okPreview = PolicyControlEngine.previewBatchNavigationPackages(
            snapshot = snap,
            selectedPackages = setOf("com.sfcar.launcher", "com.tencent.qqmusiccar"),
            appProtections = protections,
        )
        assertTrue(okPreview.canApply)
        assertEquals(
            "immersive.status=com.foo.bar:immersive.navigation=com.sfcar.launcher,com.tencent.qqmusiccar",
            okPreview.afterRaw,
        )

        val blocked = PolicyControlEngine.previewBatchNavigationPackages(
            snapshot = snap,
            selectedPackages = setOf("com.sfcar.launcher", "cn.loopon.app.navi"),
            appProtections = protections,
        )
        assertFalse(blocked.canApply)
    }
}
