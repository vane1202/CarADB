package com.sky22333.skyadb.ui.apps

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sky22333.skyadb.MainActivity
import com.sky22333.skyadb.R
import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.i18n.appString
import com.sky22333.skyadb.model.AdbDevice
import com.sky22333.skyadb.model.AdbLinkKind
import com.sky22333.skyadb.model.AdbOperationResult
import com.sky22333.skyadb.model.AppInfo
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.model.DeviceUser
import com.sky22333.skyadb.model.FastbootDeviceSummary
import com.sky22333.skyadb.model.RebootMode
import com.sky22333.skyadb.model.RemoteFileEntry
import com.sky22333.skyadb.model.ShellCommandResult
import com.sky22333.skyadb.repository.AdbRepository
import com.sky22333.skyadb.ui.theme.AdbManagerTheme
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import top.yukonga.miuix.kmp.basic.Scaffold
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppsMultiUserTargetUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    private class FakeMultiUserRepo : AdbRepository {
        val sharedPkg = "com.example.shared"
        val user0App = AppInfo(sharedPkg, "Shared Media", isSystem = false, enabled = true)
        val user10App = AppInfo(sharedPkg, "Shared Media", isSystem = false, enabled = true)

        val recentFlow = MutableStateFlow(
            listOf(
                AdbDevice(
                    id = "car-A",
                    name = "CarUnit-A",
                    host = "192.168.1.20",
                    port = 5555,
                    connectionState = ConnectionState.Connected,
                    linkKind = AdbLinkKind.UsbOtg,
                ),
            ),
        )
        val sessionIdFlow = MutableStateFlow<Long?>(1L)
        var loadDelayMs: Long = 120L
        val listPackagesCalls = AtomicInteger(0)
        val setEnabledCalls = CopyOnWriteArrayList<Pair<String, Boolean>>()
        val uninstallCalls = CopyOnWriteArrayList<String>()

        override val recentDevices: Flow<List<AdbDevice>> = recentFlow
        override val selectedDeviceInfo: Flow<DeviceInfo> = MutableStateFlow(
            DeviceInfo("", "", "", "", "", "", "", "", "", "", ""),
        )
        override val vehicleSessionId: StateFlow<Long?> = sessionIdFlow.asStateFlow()
        override fun sessionKind(): AdbSessionKind = AdbSessionKind.UsbAdb
        override fun isActiveUsbDevice(deviceName: String): Boolean = false
        override suspend fun readVehicle(sessionId: Long): VehicleSnapshot = VehicleSnapshot(sessionId = sessionId)

        override suspend fun listUsers(): AdbOperationResult<List<DeviceUser>> {
            if (loadDelayMs > 0) delay(loadDelayMs)
            return AdbOperationResult.Success(listOf(DeviceUser(0, "Owner"), DeviceUser(10, "Passenger")))
        }

        override suspend fun listPackages(): AdbOperationResult<List<AppInfo>> {
            listPackagesCalls.incrementAndGet()
            return AdbOperationResult.Success(listOf(user0App))
        }

        override suspend fun listPackagesForUser(userId: Int): AdbOperationResult<List<AppInfo>> {
            return AdbOperationResult.Success(if (userId == 10) listOf(user10App) else listOf(user0App))
        }

        override suspend fun setAppEnabled(packageName: String, enabled: Boolean): AdbOperationResult<Unit> {
            setEnabledCalls.add(packageName to enabled)
            return AdbOperationResult.Success(Unit)
        }

        override suspend fun uninstall(packageName: String): AdbOperationResult<Unit> {
            uninstallCalls.add(packageName)
            return AdbOperationResult.Success(Unit)
        }

        override suspend fun launchApp(packageName: String) = AdbOperationResult.Success(Unit)
        override suspend fun forceStopApp(packageName: String) = AdbOperationResult.Success(Unit)
        override suspend fun exportAppApk(packageName: String, localFile: File) = AdbOperationResult.Success(localFile)
        override suspend fun connect(host: String, port: Int) = AdbOperationResult.Failure("stub", "stub")
        override suspend fun connectUsbOtg(deviceName: String) = AdbOperationResult.Failure("stub", "stub")
        override suspend fun runFastbootCommand(command: String) = AdbOperationResult.Failure("stub", "stub")
        override suspend fun reboot(mode: RebootMode, deviceId: String) = AdbOperationResult.Failure("stub", "stub")
        override suspend fun fastbootSummary(): AdbOperationResult<FastbootDeviceSummary> = AdbOperationResult.Failure("stub", "stub")
        override suspend fun pair(host: String, port: Int, pairingCode: String) = AdbOperationResult.Failure("stub", "stub")
        override suspend fun refreshDeviceInfo(): AdbOperationResult<DeviceInfo> = AdbOperationResult.Failure("stub", "stub")
        override suspend fun runShell(command: String, timeoutMillis: Long?): AdbOperationResult<ShellCommandResult> =
            AdbOperationResult.Failure("stub", "stub")
        override suspend fun install(apkFile: File, onProgress: ((Long, Long) -> Unit)?) = AdbOperationResult.Failure("stub", "stub")
        override suspend fun listFiles(remotePath: String): AdbOperationResult<List<RemoteFileEntry>> = AdbOperationResult.Failure("stub", "stub")
        override suspend fun makeDirectory(remotePath: String) = AdbOperationResult.Failure("stub", "stub")
        override suspend fun deleteFile(remotePath: String, isDirectory: Boolean) = AdbOperationResult.Failure("stub", "stub")
        override suspend fun renameFile(remotePath: String, newName: String) = AdbOperationResult.Failure("stub", "stub")
        override suspend fun push(localFile: File, remotePath: String, onProgress: ((Long, Long) -> Unit)?) = AdbOperationResult.Failure("stub", "stub")
        override suspend fun pull(remotePath: String, localFile: File) = AdbOperationResult.Failure("stub", "stub")
        override suspend fun captureScreenshot(localFile: File) = AdbOperationResult.Failure("stub", "stub")
        override suspend fun disconnect() = Unit
        override suspend fun disconnectUsbIfActive(deviceName: String) = false
    }

    @Test
    fun phoneMenuTabletPaneConfirmTargetAndLoadDeduplication() {
        val repo = FakeMultiUserRepo()
        val vm = AppsViewModel(adbRepository = repo, useDeviceProbe = false)
        val darkTheme = mutableStateOf(false)
        val wideLayout = mutableStateOf(false)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AdbManagerTheme(darkTheme = darkTheme.value) {
                        Scaffold {
                            Box(
                                Modifier.requiredSize(
                                    width = if (wideLayout.value) 1000.dp else 390.dp,
                                    height = 760.dp,
                                ),
                            ) {
                                AppsScreen(onBackClick = {}, viewModel = vm)
                            }
                        }
                    }
                }
            }

            // Wait for initial load to finish -> must have run exactly 1 round (not 2!)
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText(repo.sharedPkg).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals("First entry must load exactly once", 1, repo.listPackagesCalls.get())

            // Toggle theme -> 0 extra load rounds
            compose.runOnIdle { darkTheme.value = true }
            compose.waitForIdle()
            assertEquals("Theme switch must add 0 load rounds", 1, repo.listPackagesCalls.get())

            // Switch to User 10 on phone -> list action menu disables Freeze & Uninstall
            compose.onNodeWithText(appString(R.string.apps_filter_user_item, 10)).performClick()
            compose.waitUntil(10_000) {
                vm.uiState.value.selectedUserId == 10 && !vm.uiState.value.loading
            }
            compose.onNodeWithTag("apps_user_scope_notice").assertIsDisplayed()
            compose.onNodeWithContentDescription(appString(R.string.apps_action_menu_desc)).performClick()
            compose.onNodeWithText(appString(R.string.action_freeze)).assertIsDisplayed().assertIsNotEnabled()
            compose.onNodeWithText(appString(R.string.action_uninstall)).assertIsDisplayed().assertIsNotEnabled()
            compose.onNodeWithText(appString(R.string.action_launch)).assertIsDisplayed().assertIsNotEnabled()
            assertEquals(0, repo.setEnabledCalls.size)
            assertEquals(0, repo.uninstallCalls.size)
            // Dismiss menu before switching to tablet pane
            compose.onNodeWithText(appString(R.string.apps_action_inspect)).performClick()
            compose.waitForIdle()

            // Switch to Tablet wide layout in User 10 -> side pane also disables Freeze & Uninstall
            compose.runOnIdle {
                wideLayout.value = true
                vm.onInspectApp(repo.user10App)
            }
            compose.waitForIdle()
            compose.onNodeWithTag("apps_side_toggle_btn").assertIsNotEnabled()
            compose.onNodeWithTag("apps_side_uninstall_btn").assertIsNotEnabled()
            compose.onNodeWithTag("apps_side_export_btn").assertIsEnabled()

            // Switch to User 0 on Tablet -> Freeze enabled, Uninstall still disabled; confirm shows Device + User 0 + Package
            compose.onNodeWithText(appString(R.string.apps_filter_user_item, 0)).performClick()
            compose.waitUntil(10_000) {
                vm.uiState.value.selectedUserId == 0 && !vm.uiState.value.loading
            }
            compose.runOnIdle { vm.onInspectApp(repo.user0App) }
            compose.waitForIdle()
            compose.onNodeWithTag("apps_side_uninstall_btn").assertIsNotEnabled()
            compose.onNodeWithTag("apps_side_toggle_btn").assertIsEnabled().performClick()

            // Confirm dialog displays exact target device, user scope, and package name INSIDE target summary
            compose.onNodeWithTag("apps_confirm_dialog_target").assertIsDisplayed()
            val inTarget = hasAnyAncestor(hasTestTag("apps_confirm_dialog_target"))
            compose.onNode(inTarget and hasText("CarUnit-A")).assertIsDisplayed()
            compose.onNode(inTarget and hasText(appString(R.string.apps_scope_user_fmt, 0))).assertIsDisplayed()
            compose.onNode(inTarget and hasText(repo.sharedPkg)).assertIsDisplayed()
            compose.onNodeWithTag("apps_confirm_cancel_btn").performClick()
            assertEquals(0, repo.setEnabledCalls.size)

            // Confirm legitimately -> exactly 1 execution call with exact package & enabled=false
            compose.onNodeWithTag("apps_side_toggle_btn").performClick()
            compose.onNodeWithTag("apps_confirm_ok_btn").performClick()
            compose.waitUntil(10_000) { repo.setEnabledCalls.size == 1 }
            assertEquals(listOf(repo.sharedPkg to false), repo.setEnabledCalls.toList())
        }
    }
}
