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

        val oemCar = VehicleCenterParsers.classifyApp(
            AppInfo(packageName = "com.android.car", label = "CarService", isSystem = true),
        )
        assertEquals(VehicleAppProtection.PROTECTED_CORE, oemCar.protection)

        val oemNavi = VehicleCenterParsers.classifyApp(
            AppInfo(packageName = "cn.loopon.app.navi", label = "原厂导航", isSystem = true),
        )
        assertEquals(VehicleAppProtection.PROTECTED_CORE, oemNavi.protection)

        val oemSettings = VehicleCenterParsers.classifyApp(
            AppInfo(packageName = "com.chinatsp.settings", label = "原厂设置", isSystem = true),
        )
        assertEquals(VehicleAppProtection.PROTECTED_CORE, oemSettings.protection)
    }

    @Test
    fun parsesPermissionPostureAndE4LauncherDisplayFixture() {
        val posture = VehicleCenterParsers.parsePermissionPosture(
            idOutput = "uid=2000(shell) gid=2000(shell)",
            debuggable = "1",
            buildType = "user",
            buildTags = "test-keys",
            adbSecure = "0",
            selinuxMode = "Permissive",
            suLsOutput = "/system/xbin/su",
            sampledAtMillis = 12_000L,
        )
        assertEquals("uid=2000(shell) gid=2000(shell)", posture.shellIdentity)
        assertEquals("1", posture.debuggable)
        assertEquals("0", posture.adbSecure)
        assertEquals("Permissive", posture.selinuxMode)
        assertEquals(true, posture.suBinaryPresent)

        val resolveHome = """
            priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true
            cn.loopon.app.navi/.main.activity.MainActivity
        """.trimIndent()
        val queryHome = """
            Activity #0:
              cn.loopon.app.navi/.main.activity.MainActivity
              com.sfcar.launcher/.splash.SplashActivity
              com.android.settings/.FallbackHome
        """.trimIndent()
        val dumpsysWindows = """
            Window #0 Window{1111 u0 com.sfcar.launcher/com.sfcar.launcher.themes.draggable.DraggableLauncher}:
              mDisplayId=0 package=com.sfcar.launcher ty=BASE_APPLICATION
              frame=[0,0][1920,720] isVisible=true vsysui=HIDE_NAVIGATION FULLSCREEN IMMERSIVE_STICKY
            Window #1 Window{2222 u0 com.sfcar.launcher}:
              mDisplayId=0 package=com.sfcar.launcher ty=APPLICATION_OVERLAY
              frame=[0,111][69,180] isVisible=true
            Window #2 Window{3333 u0 TopRightStatusBar}:
              mDisplayId=0 package=com.android.systemui ty=APPLICATION_OVERLAY
              frame=[940,0][1920,70] isVisible=true
            Window #3 Window{4444 u0 mSwipeView}:
              mDisplayId=0 package=com.android.systemui ty=APPLICATION_OVERLAY
              frame=[8,280][14,440] isVisible=true
        """.trimIndent()
        val dumpsysActivities = "mResumedActivity: ActivityRecord{aaa u0 com.sfcar.launcher/.themes.draggable.DraggableLauncher t12}"

        val diag = VehicleCenterParsers.parseLauncherDisplayDiagnostics(
            resolveHomeOutput = resolveHome,
            queryHomeOutput = queryHome,
            dumpsysWindowsOutput = dumpsysWindows,
            dumpsysActivitiesOutput = dumpsysActivities,
            sampledAtMillis = 12_000L,
        )
        assertEquals("cn.loopon.app.navi/.main.activity.MainActivity", diag.resolvedHome)
        assertEquals(3, diag.homeCandidates.size)
        assertEquals("com.sfcar.launcher/.themes.draggable.DraggableLauncher", diag.foregroundActivity)
        assertEquals("1920x720", diag.mainWindowSize)
        assertTrue(diag.mainWindowFullscreen)
        assertTrue(diag.visualOverlayReviewPending)
        assertEquals(3, diag.overlayWindows.size)
        assertTrue(diag.overlayWindows.any { it.frame == "[0,111][69,180]" })
        assertTrue(diag.overlayWindows.any { it.windowName == "TopRightStatusBar" })
        assertTrue(diag.overlayWindows.any { it.windowName == "mSwipeView" })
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
