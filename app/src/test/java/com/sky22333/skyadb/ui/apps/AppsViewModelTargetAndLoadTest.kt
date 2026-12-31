package com.sky22333.skyadb.ui.apps

import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.model.AdbDevice
import com.sky22333.skyadb.model.AdbLinkKind
import com.sky22333.skyadb.model.AdbOperationResult
import com.sky22333.skyadb.model.AppInfo
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.model.DeviceUser
import com.sky22333.skyadb.model.FastbootDeviceSummary
import com.sky22333.skyadb.model.OperationStatus
import com.sky22333.skyadb.model.RebootMode
import com.sky22333.skyadb.model.RemoteFileEntry
import com.sky22333.skyadb.model.ShellCommandResult
import com.sky22333.skyadb.repository.AdbRepository
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppsViewModelTargetAndLoadTest {
    private val sharedPkg = "com.example.shared"
    private val user0App = AppInfo(sharedPkg, "Shared App (U0)", isSystem = false, enabled = true)
    private val user10App = AppInfo(sharedPkg, "Shared App (U10)", isSystem = false, enabled = true)
    private val multiUsers = listOf(DeviceUser(0, "Owner"), DeviceUser(10, "Passenger"))

    private class FakeAppsAdbRepository : AdbRepository {
        val recentFlow = MutableStateFlow<List<AdbDevice>>(emptyList())
        val sessionIdFlow = MutableStateFlow<Long?>(null)
        var kind: AdbSessionKind = AdbSessionKind.UsbAdb
        var usersResult: AdbOperationResult<List<DeviceUser>> = AdbOperationResult.Success(emptyList())
        var allAppsResult: AdbOperationResult<List<AppInfo>> = AdbOperationResult.Success(emptyList())
        val perUserApps = mutableMapOf<Int, AdbOperationResult<List<AppInfo>>>()
        var listGate: CompletableDeferred<Unit>? = null
        var listStarted: CompletableDeferred<Unit>? = null

        val listUsersCalls = AtomicInteger(0)
        val listPackagesCalls = AtomicInteger(0)
        val listPackagesForUserCalls = CopyOnWriteArrayList<Int>()
        val launchCalls = CopyOnWriteArrayList<String>()
        val forceStopCalls = CopyOnWriteArrayList<String>()
        val setEnabledCalls = CopyOnWriteArrayList<Pair<String, Boolean>>()
        val uninstallCalls = CopyOnWriteArrayList<String>()

        override val recentDevices: Flow<List<AdbDevice>> = recentFlow
        override val selectedDeviceInfo: Flow<DeviceInfo> = MutableStateFlow(
            DeviceInfo("", "", "", "", "", "", "", "", "", "", ""),
        )
        override val vehicleSessionId: StateFlow<Long?> = sessionIdFlow.asStateFlow()

        override suspend fun listUsers(): AdbOperationResult<List<DeviceUser>> {
            listUsersCalls.incrementAndGet()
            listStarted?.complete(Unit)
            listGate?.await()
            return usersResult
        }

        override suspend fun listPackages(): AdbOperationResult<List<AppInfo>> {
            listPackagesCalls.incrementAndGet()
            return allAppsResult
        }

        override suspend fun listPackagesForUser(userId: Int): AdbOperationResult<List<AppInfo>> {
            listPackagesForUserCalls.add(userId)
            return perUserApps[userId] ?: AdbOperationResult.Success(emptyList())
        }

        override suspend fun launchApp(packageName: String): AdbOperationResult<Unit> {
            launchCalls.add(packageName)
            return AdbOperationResult.Success(Unit)
        }

        override suspend fun forceStopApp(packageName: String): AdbOperationResult<Unit> {
            forceStopCalls.add(packageName)
            return AdbOperationResult.Success(Unit)
        }

        override suspend fun setAppEnabled(packageName: String, enabled: Boolean): AdbOperationResult<Unit> {
            setEnabledCalls.add(packageName to enabled)
            return AdbOperationResult.Success(Unit)
        }

        override suspend fun uninstall(packageName: String): AdbOperationResult<Unit> {
            uninstallCalls.add(packageName)
            return AdbOperationResult.Success(Unit)
        }

        override suspend fun exportAppApk(packageName: String, localFile: File): AdbOperationResult<File> =
            AdbOperationResult.Success(localFile)

        override fun sessionKind(): AdbSessionKind = kind
        override fun isActiveUsbDevice(deviceName: String): Boolean = false
        override suspend fun readVehicle(sessionId: Long): VehicleSnapshot = VehicleSnapshot(sessionId = sessionId)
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

    private fun device(id: String, name: String, state: ConnectionState = ConnectionState.Connected) =
        AdbDevice(
            id = id,
            name = name,
            host = "192.168.1.10",
            port = 5555,
            connectionState = state,
            linkKind = AdbLinkKind.UsbOtg,
        )

    private fun createVm(repo: FakeAppsAdbRepository, scope: CoroutineScope): AppsViewModel =
        AppsViewModel(
            adbRepository = repo,
            useDeviceProbe = false,
            scopeOverride = scope,
            textResolver = { resId, args -> if (args.isEmpty()) "res:$resId" else "res:$resId:${args.joinToString(",")}" },
        )

    @Test
    fun secondaryUserBlocksAllWriteAndControlActionsWhileUser0OnlyAllowsFreeze() = runBlocking {
        val repo = FakeAppsAdbRepository().apply {
            usersResult = AdbOperationResult.Success(multiUsers)
            allAppsResult = AdbOperationResult.Success(listOf(user0App))
            perUserApps[0] = AdbOperationResult.Success(listOf(user0App))
            perUserApps[10] = AdbOperationResult.Success(listOf(user10App))
            sessionIdFlow.value = 1L
            recentFlow.value = listOf(device("dev-A", "CarUnit-A"))
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = createVm(repo, scope)
            withTimeout(5_000) {
                vm.uiState.first { it.connected && !it.loading && it.apps.isNotEmpty() && it.users.size == 2 }
            }

            // Switch to User 10: ALL write/control actions must be blocked (never silently target User 0 or global)
            vm.onUserSelected(10)
            val user10State = withTimeout(5_000) {
                vm.uiState.first { it.selectedUserId == 10 && !it.loading && it.apps.isNotEmpty() }
            }
            assertFalse(user10State.actionCapabilities.freezeEnabled)
            assertFalse(user10State.actionCapabilities.enableEnabled)
            assertFalse(user10State.actionCapabilities.uninstallEnabled)
            assertFalse(user10State.actionCapabilities.launchEnabled)
            assertFalse(user10State.actionCapabilities.stopEnabled)
            assertNotNull(user10State.actionCapabilities.restrictionReasonRes)

            vm.setAppEnabled(user10App, enabled = false)
            vm.uninstallApp(sharedPkg)
            vm.launchApp(sharedPkg)
            vm.forceStopApp(sharedPkg)
            vm.confirmPendingAction()

            assertNull(vm.uiState.value.pendingAction)
            assertEquals(0, repo.setEnabledCalls.size)
            assertEquals(0, repo.uninstallCalls.size)
            assertEquals(0, repo.launchCalls.size)
            assertEquals(0, repo.forceStopCalls.size)

            // Switch to User 0: Freeze IS bound to --user 0; Uninstall/Enable/Launch/Stop are disabled
            vm.onUserSelected(0)
            val user0State = withTimeout(5_000) {
                vm.uiState.first { it.selectedUserId == 0 && !it.loading && it.apps.isNotEmpty() }
            }
            assertTrue(user0State.actionCapabilities.freezeEnabled)
            assertFalse(user0State.actionCapabilities.uninstallEnabled)
            assertFalse(user0State.actionCapabilities.enableEnabled)
            assertFalse(user0State.actionCapabilities.launchEnabled)
            assertFalse(user0State.actionCapabilities.stopEnabled)

            vm.uninstallApp(sharedPkg)
            assertNull(vm.uiState.value.pendingAction)
            assertEquals(0, repo.uninstallCalls.size)

            // Freeze on User 0 opens pending action bound to exact session + user 0 + package
            vm.setAppEnabled(user0App, enabled = false)
            val pending = vm.uiState.value.pendingAction as? AppPendingAction.SetEnabled
            assertNotNull(pending)
            assertEquals(sharedPkg, pending?.packageName)
            assertEquals("dev-A", pending?.sessionId)
            assertEquals("CarUnit-A", pending?.deviceName)
            assertEquals(0, pending?.selectedUserId)
            assertEquals(user0State.sessionToken, pending?.sessionToken)

            // Cancel -> 0 calls
            vm.cancelPendingAction()
            assertNull(vm.uiState.value.pendingAction)
            assertEquals(0, repo.setEnabledCalls.size)

            // Confirm legitimately -> exactly 1 call with exact target
            vm.setAppEnabled(user0App, enabled = false)
            vm.confirmPendingAction()
            withTimeout(5_000) {
                vm.uiState.first { repo.setEnabledCalls.size == 1 && !it.loading }
            }
            assertEquals(listOf(sharedPkg to false), repo.setEnabledCalls.toList())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun pendingActionCancelledOnUserSwitchDisconnectDeviceSwitchAndSameDeviceReconnect() = runBlocking {
        val repo = FakeAppsAdbRepository().apply {
            usersResult = AdbOperationResult.Success(multiUsers)
            allAppsResult = AdbOperationResult.Success(listOf(user0App))
            perUserApps[0] = AdbOperationResult.Success(listOf(user0App))
            perUserApps[10] = AdbOperationResult.Success(listOf(user10App))
            sessionIdFlow.value = 1L
            recentFlow.value = listOf(device("dev-A", "CarUnit-A"))
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = createVm(repo, scope)
            withTimeout(5_000) {
                vm.uiState.first { it.connected && !it.loading && it.apps.isNotEmpty() }
            }

            // 1. User switch clears pending action
            vm.onUserSelected(0)
            withTimeout(5_000) { vm.uiState.first { it.selectedUserId == 0 && !it.loading } }
            vm.setAppEnabled(user0App, enabled = false)
            assertNotNull(vm.uiState.value.pendingAction)
            vm.onUserSelected(10)
            withTimeout(5_000) { vm.uiState.first { it.selectedUserId == 10 && !it.loading } }
            assertNull(vm.uiState.value.pendingAction)
            vm.confirmPendingAction()
            assertEquals(0, repo.setEnabledCalls.size)

            // 2. Disconnect clears pending action
            vm.onUserSelected(null)
            withTimeout(5_000) { vm.uiState.first { it.selectedUserId == null && !it.loading } }
            vm.uninstallApp(sharedPkg)
            assertNotNull(vm.uiState.value.pendingAction)
            repo.kind = AdbSessionKind.None
            repo.recentFlow.value = listOf(device("dev-A", "CarUnit-A", ConnectionState.Disconnected))
            withTimeout(5_000) { vm.uiState.first { !it.connected } }
            assertNull(vm.uiState.value.pendingAction)
            vm.confirmPendingAction()
            assertEquals(0, repo.uninstallCalls.size)

            // 3. Reconnect SAME device dev-A (same package name) gets new sessionToken and cannot carry old pending action
            repo.kind = AdbSessionKind.UsbAdb
            repo.sessionIdFlow.value = 2L
            repo.recentFlow.value = listOf(device("dev-A", "CarUnit-A", ConnectionState.Connected))
            val tokenAfterReconnect = withTimeout(5_000) {
                vm.uiState.first { it.connected && !it.loading && it.apps.isNotEmpty() }.sessionToken
            }
            vm.uninstallApp(sharedPkg)
            assertNotNull(vm.uiState.value.pendingAction)

            // Same device reconnect via vehicleSessionId bump without intermediate offline frame
            repo.sessionIdFlow.value = 3L
            val tokenAfterSecondReconnect = withTimeout(5_000) {
                vm.uiState.first { it.sessionToken > tokenAfterReconnect && !it.loading && it.apps.isNotEmpty() }.sessionToken
            }
            assertTrue(tokenAfterSecondReconnect > tokenAfterReconnect)
            assertNull(vm.uiState.value.pendingAction)
            vm.confirmPendingAction()
            assertEquals(0, repo.uninstallCalls.size)

            // 4. Switch device dev-A -> dev-B (same package installed on dev-B) clears pending action
            vm.uninstallApp(sharedPkg)
            assertNotNull(vm.uiState.value.pendingAction)
            repo.sessionIdFlow.value = 4L
            repo.recentFlow.value = listOf(device("dev-B", "CarUnit-B", ConnectionState.Connected))
            withTimeout(5_000) {
                vm.uiState.first { it.sessionId == "dev-B" && !it.loading && it.apps.isNotEmpty() }
            }
            assertNull(vm.uiState.value.pendingAction)
            vm.confirmPendingAction()
            assertEquals(0, repo.uninstallCalls.size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun initialLoadDeduplicatesInFlightAndRecompositionWhilePreservingRefreshUserSwitchAndRetry() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val repo = FakeAppsAdbRepository().apply {
            listStarted = started
            listGate = gate
            usersResult = AdbOperationResult.Success(multiUsers)
            allAppsResult = AdbOperationResult.Success(listOf(user0App))
            perUserApps[10] = AdbOperationResult.Success(listOf(user10App))
            sessionIdFlow.value = 1L
            recentFlow.value = listOf(device("dev-A", "CarUnit-A"))
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = createVm(repo, scope)
            withTimeout(5_000) { started.await() }
            assertEquals(1, repo.listUsersCalls.get())

            // Simulate AppsScreen LaunchedEffect calling loadApps(force = false) while load #1 is still in flight
            vm.loadApps(force = false)
            vm.loadApps(force = false)
            gate.complete(Unit)

            withTimeout(5_000) { vm.uiState.first { !it.loading && it.apps.isNotEmpty() } }
            assertEquals("First entry must trigger exactly 1 load round", 1, repo.listUsersCalls.get())
            assertEquals("First entry must fetch packages exactly 1 time", 1, repo.listPackagesCalls.get())

            // Simulate rotation / theme switch calling loadApps(force = false) again -> 0 extra rounds
            vm.loadApps(force = false)
            vm.loadApps(force = false)
            assertEquals(1, repo.listUsersCalls.get())
            assertEquals(1, repo.listPackagesCalls.get())

            // Manual refresh -> +1 round
            repo.listGate = null
            vm.loadApps(force = true)
            withTimeout(5_000) { vm.uiState.first { repo.listPackagesCalls.get() == 2 && !it.loading } }
            assertEquals(2, repo.listUsersCalls.get())
            assertEquals(2, repo.listPackagesCalls.get())

            // User switch -> +1 round for user 10
            vm.onUserSelected(10)
            withTimeout(5_000) { vm.uiState.first { it.selectedUserId == 10 && !it.loading } }
            assertEquals(listOf(10), repo.listPackagesForUserCalls.toList())
            assertEquals(3, repo.listUsersCalls.get())

            // Failure + Retry -> +1 round
            repo.perUserApps[10] = AdbOperationResult.Failure("timeout", "retry")
            vm.loadApps(force = true)
            withTimeout(5_000) { vm.uiState.first { it.operationStatus is OperationStatus.Failed && !it.loading } }
            assertEquals(4, repo.listUsersCalls.get())

            repo.perUserApps[10] = AdbOperationResult.Success(listOf(user10App))
            vm.loadApps(force = true)
            withTimeout(5_000) { vm.uiState.first { it.operationStatus is OperationStatus.Success && !it.loading } }
            assertEquals(5, repo.listUsersCalls.get())
        } finally {
            scope.cancel()
        }
    }
}
