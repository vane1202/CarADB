package com.sky22333.skyadb.vehicle.center

import com.sky22333.skyadb.model.AppInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleCenterParsersTest {
    @Test
    fun protectsCoreVehicleAndUnknownPackagesByDefault() {
        val voice = VehicleCenterParsers.classifyApp(
            AppInfo(packageName = "com.iflytek.autofly.voice", label = "原车语音", isSystem = true),
        )
        assertEquals(VehicleAppProtection.PROTECTED_CORE, voice.protection)

        val reverse = VehicleCenterParsers.classifyApp(
            AppInfo(packageName = "com.gwm.reversecamera", label = "倒车影像", isSystem = true),
        )
        assertEquals(VehicleAppProtection.PROTECTED_CORE, reverse.protection)

        val unknown = VehicleCenterParsers.classifyApp(
            AppInfo(packageName = "com.vendor.mysteryservice", label = "VendorService", isSystem = true),
        )
        assertEquals(VehicleAppProtection.UNKNOWN_PROTECTED, unknown.protection)

        val nav = VehicleCenterParsers.classifyApp(
            AppInfo(packageName = "com.autonavi.amapauto", label = "高德地图车机版", isSystem = false),
        )
        assertEquals(VehicleAppProtection.KNOWN_OPTIONAL, nav.protection)
    }

    @Test
    fun verifiesPermissionHelperOnlyWhenPackageSourceAndServiceAreConfirmed() {
        val notRunning = VehicleCenterParsers.parsePermissionHelper(
            displayName = "权限狗",
            packageName = "com.web1n.permissiondog",
            installed = true,
            dumpsysPackageOutput = "versionName=1.5.2 installerPackageName=com.android.packageinstaller",
            psOutput = "100 12000 system_server",
        )
        assertTrue(notRunning.installed)
        assertFalse(notRunning.serviceRunning)
        assertFalse(notRunning.verifiedForManualEntry)

        val verified = VehicleCenterParsers.parsePermissionHelper(
            displayName = "权限狗",
            packageName = "com.web1n.permissiondog",
            installed = true,
            dumpsysPackageOutput = "versionName=1.5.2 installerPackageName=com.android.packageinstaller",
            psOutput = "u0_a55 1882 500 100000 32000 S com.web1n.permissiondog",
        )
        assertTrue(verified.installed)
        assertTrue(verified.serviceRunning)
        assertTrue(verified.verifiedForManualEntry)
        assertEquals("com.android.packageinstaller", verified.installerSource)
        assertEquals("1.5.2", verified.versionName)
    }

    @Test
    fun diagnosesImmersivePolicyControlAndOverrideDisplay() {
        val diag = VehicleCenterParsers.buildDisplayDiagnostics(
            windowAnim = "1.0\n",
            transitionAnim = "1.0\n",
            animatorDuration = "0.5\n",
            policyControl = "immersive.full=*\n",
            wmSizeOutput = "Physical size: 1920x720\nOverride size: 1600x720",
            wmDensityOutput = "Physical density: 160\nOverride density: 160",
            sampledAtMillis = 9_000L,
        )
        assertEquals("1.0", diag.windowAnimationScale)
        assertEquals("immersive.full=*", diag.policyControl)
        assertEquals("1920x720", diag.physicalSize)
        assertEquals("1600x720", diag.overrideSize)
        assertEquals(2, diag.warnings.size)
        assertTrue(diag.warnings.any { "沉浸策略" in it })
        assertTrue(diag.warnings.any { "分辨率存在覆盖值" in it })

        val clean = VehicleCenterParsers.buildDisplayDiagnostics(
            windowAnim = "null",
            transitionAnim = "1.0",
            animatorDuration = "1.0",
            policyControl = "null",
            wmSizeOutput = "Physical size: 1920x720",
            wmDensityOutput = "Physical density: 160",
            sampledAtMillis = 10_000L,
        )
        assertNull(clean.windowAnimationScale)
        assertNull(clean.policyControl)
        assertTrue(clean.warnings.isEmpty())
    }
}
