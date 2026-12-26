package com.sky22333.skyadb.ui.device

import android.content.ClipboardManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sky22333.skyadb.AppServices
import com.sky22333.skyadb.MainActivity
import com.sky22333.skyadb.R
import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.i18n.appString
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.ui.theme.AdbManagerTheme
import com.sky22333.skyadb.vehicle.VehicleError
import com.sky22333.skyadb.vehicle.VehicleQuery
import com.sky22333.skyadb.vehicle.VehicleSessionState
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VehicleInfoCardTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val sample = VehicleSnapshot(
        manufacturer = "Great_Wall",
        model = "Motors-CQ9056",
        device = "g6sa",
        androidVersion = "8.1.0",
        sdk = 27,
        physicalSize = "1920x720",
        overrideSize = "1600x600",
        abiList = "arm64-v8a,armeabi-v7a,armeabi",
        errors = mapOf(VehicleQuery.POLICY_CONTROL to VehicleError.DENIED),
    )

    @Test
    fun expandingReadsOnceAndSessionChangeCollapsesWithoutReading() {
        val state = mutableStateOf(VehicleSessionState(sessionId = 1L))
        var reads = 0
        val opened = mutableListOf<Int>()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AdbManagerTheme {
                        DeviceContent(
                            uiState = DeviceUiState(
                                deviceName = "Vehicle.Carplay_Carbit",
                                connectionState = ConnectionState.Connected,
                                sessionKind = AdbSessionKind.UsbAdb,
                                info = DeviceInfo(buildId = "用于测试系统信息弹窗滚动和关闭的超长系统版本号".repeat(12)),
                            ),
                            onAppsClick = { opened += R.string.action_apps }, onLocalAppsClick = {}, onInstallClick = {},
                            onDownloadClick = {}, onFilesClick = { opened += R.string.action_file_manage }, onScreenshotClick = {},
                            onShellClick = { opened += R.string.nav_shell }, onRemoteClick = {}, onMirrorClick = {},
                            onLogsClick = {}, onRefreshClick = {}, onReboot = {},
                            vehicleState = state.value,
                            onVehicleRefresh = {
                                reads++
                                state.value = state.value.copy(loading = true, failed = false)
                            },
                        )
                    }
                }
            }
            val title = compose.onNodeWithText(appString(R.string.vehicle_title))
            title.assertIsDisplayed()
            compose.onNodeWithText("Vehicle.Carplay_Carbit").performClick()
            compose.onNodeWithText(appString(R.string.device_info_battery)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText(appString(R.string.action_confirm)).assertIsDisplayed().performClick()
            title.assertIsDisplayed()
            assertEquals(0, reads)
            title.performClick()
            compose.onNodeWithText(appString(R.string.vehicle_loading)).assertExists()
            compose.runOnIdle {
                assertEquals(1, reads)
                state.value = VehicleSessionState(sessionId = 1L, failed = true)
            }
            compose.onNodeWithText(appString(R.string.action_retry)).performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals(2, reads)
                state.value = VehicleSessionState(sessionId = 1L, snapshot = sample)
            }
            compose.onNodeWithText(appString(R.string.vehicle_h6)).assertExists()
            title.performScrollTo().performClick()
            title.performClick()
            compose.onNodeWithText(appString(R.string.vehicle_copy)).performScrollTo().assertHasClickAction().performClick()
            val clipboard = AppServices.context.getSystemService(ClipboardManager::class.java)
            compose.waitUntil(5_000) {
                clipboard.primaryClip?.getItemAt(0)?.text?.toString() == sample.redactedSummary()
            }
            compose.onNodeWithText(appString(R.string.action_refresh)).performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals(3, reads)
                state.value = VehicleSessionState(sessionId = 2L)
            }
            compose.onNodeWithText(appString(R.string.action_expand)).assertIsDisplayed()
            compose.onNodeWithText(appString(R.string.vehicle_h6)).assertDoesNotExist()
            compose.onNodeWithText(appString(R.string.vehicle_loading)).assertDoesNotExist()
            val actions = listOf(R.string.action_apps, R.string.action_file_manage, R.string.nav_shell)
            actions.forEach { compose.onNodeWithText(appString(it)).performScrollTo().performClick() }
            assertEquals(actions, opened)
            compose.runOnIdle {
                assertEquals(3, reads)
                state.value = VehicleSessionState()
            }
            title.assertDoesNotExist()
        }
    }

    @Test
    fun narrowAndWideCardsAllowScrollingAndClosingAtLargeFontScale() {
        val wide = mutableStateOf(false)
        val expanded = mutableStateOf(true)
        val state = VehicleSessionState(sessionId = 1L, snapshot = sample.copy(sdk = 28))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f)) {
                        AdbManagerTheme(darkTheme = wide.value) {
                            Column(
                                Modifier.requiredSize(
                                    width = if (wide.value) 680.dp else 320.dp,
                                    height = if (wide.value) 300.dp else 480.dp,
                                ).verticalScroll(rememberScrollState()),
                            ) {
                                VehicleInfoCard(
                                    state = state,
                                    expanded = expanded.value,
                                    onToggle = { expanded.value = !expanded.value },
                                    onRefresh = {},
                                )
                            }
                        }
                    }
                }
            }
            for (landscape in listOf(false, true)) {
                compose.runOnIdle {
                    wide.value = landscape
                    expanded.value = true
                }
                compose.onNodeWithText(appString(R.string.vehicle_unverified)).performScrollTo().assertIsDisplayed()
                compose.onNodeWithText(appString(R.string.vehicle_denied_hint)).performScrollTo().assertIsDisplayed()
                val system = compose.onNodeWithText(appString(R.string.vehicle_system))
                val display = compose.onNodeWithText(appString(R.string.vehicle_display))
                val first = system.performScrollTo().fetchSemanticsNode().boundsInRoot
                if (landscape) {
                    val second = display.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                    assertTrue(second.left > first.right)
                    assertEquals(first.top, second.top, 1f)
                } else {
                    val second = display.performScrollTo().fetchSemanticsNode().boundsInRoot
                    assertEquals(first.left, second.left, 1f)
                }
                compose.onNodeWithText("1920x720").performScrollTo().assertIsDisplayed()
                compose.onNodeWithText("1600x600").performScrollTo().assertIsDisplayed()
                compose.onNodeWithText(appString(R.string.vehicle_denied)).performScrollTo().assertIsDisplayed()
                compose.onNodeWithText(appString(R.string.vehicle_disabled_hint)).performScrollTo().assertIsDisplayed()
                compose.onNodeWithText(appString(R.string.action_collapse)).performScrollTo().performClick()
                system.assertDoesNotExist()
            }
        }
    }
}
