package com.sky22333.skyadb.ui.home

import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.model.AdbDevice
import com.sky22333.skyadb.model.AdbLinkKind
import com.sky22333.skyadb.model.AdbOperationResult
import com.sky22333.skyadb.model.AppInfo
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.model.FastbootDeviceSummary
import com.sky22333.skyadb.model.RebootMode
import com.sky22333.skyadb.model.RemoteFileEntry
import com.sky22333.skyadb.model.ShellCommandResult
import com.sky22333.skyadb.repository.AdbRepository
import com.sky22333.skyadb.ui.state.ConnectionStatusKind
import com.sky22333.skyadb.ui.state.VehicleMatchStatusKind
import com.sky22333.skyadb.vehicle.VehicleReadState
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import com.sky22333.skyadb.vehicle.library.AssetTextSource
import com.sky22333.skyadb.vehicle.library.CapabilityStatus
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLocalState
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLocalStore
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLoader
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import com.sky22333.skyadb.vehicle.library.VehicleLibraryRepository
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeViewModelPresentationTest {
    private fun blankInfo(
        brand: String = "",
        manufacturer: String = "",
        model: String = "",
        device: String = "",
        sdk: String = "",
    ) = DeviceInfo(
        brand = brand,
        manufacturer = manufacturer,
        model = model,
        device = device,
        androidVersion = "",
        sdk = sdk,
        abi = "",
        buildId = "",
        securityPatch = "",
        resolution = "",
        battery = "",
    )

    private class InMemoryLocalStore : VehicleLibraryLocalStore {
        override val state: Flow<VehicleLibraryLocalState> = MutableStateFlow(VehicleLibraryLocalState())
        override suspend fun toggleFavorite(profileId: String) = Unit
        override suspend fun recordView(profileId: String, nowMillis: Long) = Unit
        override suspend fun toggleStepChecked(profile: VehicleLibraryProfile, stepId: String) = Unit
        override suspend fun selectBranch(profileId: String, groupId: String, branchId: String) = Unit
        override suspend fun acknowledgeStepsReviewed(profile: VehicleLibraryProfile) = Unit
        override suspend fun resetStepChecks(profile: VehicleLibraryProfile) = Unit
        override suspend fun addFieldRecord(
            profileId: String,
            capabilityName: String,
            status: CapabilityStatus,
            toolVersion: String,
            note: String,
            nowMillis: Long,
        ) = Unit
        override suspend fun deleteFieldRecord(recordId: String) = Unit
    }

    private class FakeHomeAdbRepository : AdbRepository {
        val recentFlow = MutableStateFlow<List<AdbDevice>>(emptyList())
        val infoFlow = MutableStateFlow(
            DeviceInfo("", "", "", "", "", "", "", "", "", "", ""),
        )
        val sidFlow = MutableStateFlow<Long?>(null)
        val snapFlow = MutableStateFlow<VehicleSnapshot?>(null)
        val readStateFlow = MutableStateFlow(VehicleReadState())
        var kind: AdbSessionKind = AdbSessionKind.None
        val probeCalls = AtomicInteger(0)

        override val recentDevices: Flow<List<AdbDevice>> = recentFlow
        override val selectedDeviceInfo: Flow<DeviceInfo> = infoFlow
        override val vehicleSessionId: StateFlow<Long?> = sidFlow.asStateFlow()
        override val currentVehicleSnapshot: StateFlow<VehicleSnapshot?> = snapFlow.asStateFlow()
        override val currentVehicleReadState: StateFlow<VehicleReadState> = readStateFlow.asStateFlow()

        override fun sessionKind(): AdbSessionKind = kind
        override fun isActiveUsbDevice(deviceName: String): Boolean = false
        override suspend fun readVehicle(sessionId: Long): VehicleSnapshot {
            probeCalls.incrementAndGet()
            return VehicleSnapshot(sessionId = sessionId)
        }
        override suspend fun refreshDeviceInfo(): AdbOperationResult<DeviceInfo> {
            probeCalls.incrementAndGet()
            return AdbOperationResult.Failure("unused", "")
        }
        override suspend fun connect(host: String, port: Int) = AdbOperationResult.Failure("unused", "")
        override suspend fun connectUsbOtg(deviceName: String) = AdbOperationResult.Failure("unused", "")
        override suspend fun runFastbootCommand(command: String) = AdbOperationResult.Failure("unused", "")
        override suspend fun reboot(mode: RebootMode, deviceId: String) = AdbOperationResult.Failure("unused", "")
        override suspend fun fastbootSummary(): AdbOperationResult<FastbootDeviceSummary> = AdbOperationResult.Failure("unused", "")
        override suspend fun pair(host: String, port: Int, pairingCode: String) = AdbOperationResult.Failure("unused", "")
        override suspend fun runShell(command: String, timeoutMillis: Long?) = AdbOperationResult.Failure("unused", "")
        override suspend fun install(apkFile: File, onProgress: ((Long, Long) -> Unit)?) = AdbOperationResult.Failure("unused", "")
        override suspend fun listPackages(): AdbOperationResult<List<AppInfo>> = AdbOperationResult.Failure("unused", "")
        override suspend fun launchApp(packageName: String) = AdbOperationResult.Failure("unused", "")
        override suspend fun forceStopApp(packageName: String) = AdbOperationResult.Failure("unused", "")
        override suspend fun setAppEnabled(packageName: String, enabled: Boolean) = AdbOperationResult.Failure("unused", "")
        override suspend fun exportAppApk(packageName: String, localFile: File) = AdbOperationResult.Failure("unused", "")
        override suspend fun uninstall(packageName: String) = AdbOperationResult.Failure("unused", "")
        override suspend fun listFiles(remotePath: String): AdbOperationResult<List<RemoteFileEntry>> = AdbOperationResult.Failure("unused", "")
        override suspend fun makeDirectory(remotePath: String) = AdbOperationResult.Failure("unused", "")
        override suspend fun deleteFile(remotePath: String, isDirectory: Boolean) = AdbOperationResult.Failure("unused", "")
        override suspend fun renameFile(remotePath: String, newName: String) = AdbOperationResult.Failure("unused", "")
        override suspend fun push(localFile: File, remotePath: String, onProgress: ((Long, Long) -> Unit)?) = AdbOperationResult.Failure("unused", "")
        override suspend fun pull(remotePath: String, localFile: File) = AdbOperationResult.Failure("unused", "")
        override suspend fun captureScreenshot(localFile: File) = AdbOperationResult.Failure("unused", "")
        override suspend fun disconnect() {
            kind = AdbSessionKind.None
            sidFlow.value = null
            snapFlow.value = null
            recentFlow.value = emptyList()
        }
        override suspend fun disconnectUsbIfActive(deviceName: String) = false
    }

    private fun testCatalog(
        loadStarted: CountDownLatch? = null,
        allowLoad: CountDownLatch? = null,
    ): VehicleLibraryRepository {
        val source = object : AssetTextSource {
            private val files = mapOf(
                "manifest.json" to """{"schemaVersion":2,"profiles":["profiles/CA-0001.json"]}""",
                "profiles/CA-0001.json" to """
                    {
                      "schemaVersion": 2,
                      "id": "CA-0001",
                      "brand": "哈弗",
                      "model": "H6 国潮版",
                      "displayTitle": "2021 款哈弗 H6 国潮版",
                      "manufacturer": "Great_Wall",
                      "productModel": "Motors-CQ9056",
                      "device": "g6sa",
                      "sdk": 27
                    }
                """.trimIndent(),
            )
            override fun openText(relativePath: String): String? {
                if (relativePath == "manifest.json" && allowLoad != null) {
                    loadStarted?.countDown()
                    assertTrue(allowLoad.await(5, TimeUnit.SECONDS))
                }
                return files[relativePath]
            }
            override fun exists(relativePath: String) = files.containsKey(relativePath)
        }
        return VehicleLibraryRepository(VehicleLibraryLoader(source), InMemoryLocalStore())
    }

    @Test
    fun delayedCatalogLoadUpdatesMatchWithoutExtraProbesAndNeverPromotesPossibleMatches() = runBlocking {
        val loadStarted = CountDownLatch(1)
        val allowLoad = CountDownLatch(1)
        val adb = FakeHomeAdbRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = HomeViewModel(
                adbRepository = adb,
                settingsStore = null,
                usbActions = null,
                attachments = MutableStateFlow(emptyList()),
                vehicleLibraryRepository = testCatalog(loadStarted, allowLoad),
                workScopeOverride = scope,
                initialState = HomeUiState(deviceInfo = blankInfo()),
            )
            assertTrue(loadStarted.await(5, TimeUnit.SECONDS))

            // Connect H6 before catalog finishes loading -> must be CATALOG_LOADING, NOT hardcoded CA-0001
            adb.kind = AdbSessionKind.UsbAdb
            adb.sidFlow.value = 1L
            adb.infoFlow.value = blankInfo(
                manufacturer = "Great_Wall",
                model = "Motors-CQ9056",
                device = "g6sa",
                sdk = "27",
            )
            adb.recentFlow.value = listOf(
                AdbDevice("usb-1", "H6 USB", "usb", 0, ConnectionState.Connected, AdbLinkKind.UsbOtg),
            )
            assertEquals(VehicleMatchStatusKind.CATALOG_LOADING, vm.uiState.value.sessionPresentation.match.kind)
            assertNull(vm.uiState.value.matchedProfileId)

            // Release catalog load -> match updates passively with 0 extra device probes
            allowLoad.countDown()
            val matched = withTimeout(2_000) {
                vm.uiState.first { it.sessionPresentation.match.kind == VehicleMatchStatusKind.MATCHED_EXACT }
            }
            assertEquals("CA-0001", matched.matchedProfileId)
            assertEquals(0, adb.probeCalls.get())

            // Switch to partial-match device (only manufacturer matches) -> POSSIBLE_CANDIDATES, old CA-0001 cleared!
            adb.sidFlow.value = 2L
            adb.infoFlow.value = blankInfo(manufacturer = "Great_Wall", model = "Unknown-X", device = "x99", sdk = "30")
            adb.recentFlow.value = listOf(
                AdbDevice("usb-2", "GWM Test", "usb", 0, ConnectionState.Connected, AdbLinkKind.UsbOtg),
            )
            val possible = vm.uiState.value.sessionPresentation.match
            assertEquals(VehicleMatchStatusKind.POSSIBLE_CANDIDATES, possible.kind)
            assertNull(vm.uiState.value.matchedProfileId)
            assertEquals(1, possible.candidates.size)

            // Switch to USB Fastboot -> restricted fastboot mode, no match
            adb.kind = AdbSessionKind.UsbFastboot
            adb.sidFlow.value = null
            adb.infoFlow.value = blankInfo()
            adb.recentFlow.value = listOf(
                AdbDevice("fb-1", "Fastboot OTG", "usb", 0, ConnectionState.Connected, AdbLinkKind.UsbOtg),
            )
            assertEquals(ConnectionStatusKind.CONNECTED_FASTBOOT, vm.uiState.value.sessionPresentation.connectionKind)
            assertEquals(VehicleMatchStatusKind.NONE, vm.uiState.value.sessionPresentation.match.kind)
            assertNull(vm.uiState.value.matchedProfileId)
        } finally {
            allowLoad.countDown()
            scope.cancel()
        }
    }
}
