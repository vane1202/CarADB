package com.sky22333.skyadb.ui.vehicle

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
import com.sky22333.skyadb.vehicle.DataStorage
import com.sky22333.skyadb.vehicle.VehicleError
import com.sky22333.skyadb.vehicle.VehicleQuery
import com.sky22333.skyadb.vehicle.VehicleReadPhase
import com.sky22333.skyadb.vehicle.VehicleReadState
import com.sky22333.skyadb.vehicle.VehicleReadStateTracker
import com.sky22333.skyadb.vehicle.VehicleSession
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import com.sky22333.skyadb.vehicle.library.AssetTextSource
import com.sky22333.skyadb.vehicle.library.CapabilityStatus
import com.sky22333.skyadb.vehicle.library.CurrentSessionReadStatus
import com.sky22333.skyadb.vehicle.library.SessionProfileRelation
import com.sky22333.skyadb.vehicle.library.SessionReadOutcome
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLocalState
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLocalStore
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLoader
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import com.sky22333.skyadb.vehicle.library.VehicleLibraryRepository
import com.sky22333.skyadb.vehicle.library.VehicleMatchResult
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleLibrarySessionRefreshTest {
    private fun testDeviceInfo(
        brand: String = "",
        manufacturer: String = "",
        model: String = "",
        device: String = "",
        androidVersion: String = "",
        sdk: String = "",
    ) = DeviceInfo(
        brand = brand,
        manufacturer = manufacturer,
        model = model,
        device = device,
        androidVersion = androidVersion,
        sdk = sdk,
        abi = "",
        buildId = "",
        securityPatch = "",
        resolution = "",
        battery = "",
    )

    private class InMemoryLocalStore : VehicleLibraryLocalStore {
        private val flow = MutableStateFlow(VehicleLibraryLocalState())
        override val state: Flow<VehicleLibraryLocalState> = flow.asStateFlow()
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

    private class FakeAdbRepository(
        private val nowMillis: () -> Long,
    ) : AdbRepository {
        val tracker = VehicleReadStateTracker(nowMillis = nowMillis)
        val recentDevicesFlow = MutableStateFlow<List<AdbDevice>>(emptyList())
        val selectedDeviceInfoFlow = MutableStateFlow(
            DeviceInfo(
                brand = "",
                manufacturer = "",
                model = "",
                device = "",
                androidVersion = "",
                sdk = "",
                abi = "",
                buildId = "",
                securityPatch = "",
                resolution = "",
                battery = "",
            ),
        )
        val sessionIdFlow = MutableStateFlow<Long?>(null)
        val snapshotFlow = MutableStateFlow<VehicleSnapshot?>(null)

        var reader: suspend (Long) -> VehicleSnapshot = { sid ->
            VehicleSnapshot(
                manufacturer = "Great_Wall",
                model = "Motors-CQ9056",
                device = "g6sa",
                androidVersion = "8.1.0",
                sdk = 27,
                capturedAtMillis = nowMillis(),
                sessionId = sid,
            )
        }

        override val recentDevices: Flow<List<AdbDevice>> = recentDevicesFlow
        override val selectedDeviceInfo: Flow<DeviceInfo> = selectedDeviceInfoFlow
        override val vehicleSessionId: StateFlow<Long?> = sessionIdFlow.asStateFlow()
        override val currentVehicleSnapshot: StateFlow<VehicleSnapshot?> = snapshotFlow.asStateFlow()
        override val currentVehicleReadState: StateFlow<VehicleReadState> = tracker.state

        fun connectDevice(sessionId: Long, name: String, info: DeviceInfo) {
            snapshotFlow.value = null
            tracker.onSessionChanged(sessionId)
            sessionIdFlow.value = sessionId
            selectedDeviceInfoFlow.value = info
            recentDevicesFlow.value = listOf(
                AdbDevice(
                    id = "usb-$sessionId",
                    name = name,
                    host = "usb-otg",
                    port = 0,
                    connectionState = ConnectionState.Connected,
                    linkKind = AdbLinkKind.UsbOtg,
                ),
            )
        }

        fun disconnectDevice() {
            sessionIdFlow.value = null
            snapshotFlow.value = null
            tracker.onSessionChanged(null)
            selectedDeviceInfoFlow.value = DeviceInfo(
                brand = "",
                manufacturer = "",
                model = "",
                device = "",
                androidVersion = "",
                sdk = "",
                abi = "",
                buildId = "",
                securityPatch = "",
                resolution = "",
                battery = "",
            )
            recentDevicesFlow.value = emptyList()
        }

        override suspend fun readVehicle(sessionId: Long): VehicleSnapshot {
            val snap = tracker.executeRead(
                sessionId = sessionId,
                isSessionActive = { sessionIdFlow.value == sessionId },
            ) {
                reader(sessionId)
            }
            snapshotFlow.value = snap
            return snap
        }

        // Unused AdbRepository operations in read-only observation tests
        override suspend fun connect(host: String, port: Int) = AdbOperationResult.Failure("unused", "")
        override suspend fun connectUsbOtg(deviceName: String) = AdbOperationResult.Failure("unused", "")
        override suspend fun runFastbootCommand(command: String) = AdbOperationResult.Failure("unused", "")
        override suspend fun reboot(mode: RebootMode, deviceId: String) = AdbOperationResult.Failure("unused", "")
        override suspend fun fastbootSummary(): AdbOperationResult<FastbootDeviceSummary> = AdbOperationResult.Failure("unused", "")
        override suspend fun pair(host: String, port: Int, pairingCode: String): AdbOperationResult<Unit> = AdbOperationResult.Failure("unused", "")
        override suspend fun refreshDeviceInfo(): AdbOperationResult<DeviceInfo> = AdbOperationResult.Failure("unused", "")
        override suspend fun runShell(command: String, timeoutMillis: Long?): AdbOperationResult<ShellCommandResult> = AdbOperationResult.Failure("unused", "")
        override suspend fun install(apkFile: File, onProgress: ((Long, Long) -> Unit)?): AdbOperationResult<Unit> = AdbOperationResult.Failure("unused", "")
        override suspend fun listPackages(): AdbOperationResult<List<AppInfo>> = AdbOperationResult.Failure("unused", "")
        override suspend fun launchApp(packageName: String): AdbOperationResult<Unit> = AdbOperationResult.Failure("unused", "")
        override suspend fun forceStopApp(packageName: String): AdbOperationResult<Unit> = AdbOperationResult.Failure("unused", "")
        override suspend fun setAppEnabled(packageName: String, enabled: Boolean): AdbOperationResult<Unit> = AdbOperationResult.Failure("unused", "")
        override suspend fun exportAppApk(packageName: String, localFile: File): AdbOperationResult<File> = AdbOperationResult.Failure("unused", "")
        override suspend fun uninstall(packageName: String): AdbOperationResult<Unit> = AdbOperationResult.Failure("unused", "")
        override suspend fun listFiles(remotePath: String): AdbOperationResult<List<RemoteFileEntry>> = AdbOperationResult.Failure("unused", "")
        override suspend fun makeDirectory(remotePath: String): AdbOperationResult<Unit> = AdbOperationResult.Failure("unused", "")
        override suspend fun deleteFile(remotePath: String, isDirectory: Boolean): AdbOperationResult<Unit> = AdbOperationResult.Failure("unused", "")
        override suspend fun renameFile(remotePath: String, newName: String): AdbOperationResult<Unit> = AdbOperationResult.Failure("unused", "")
        override suspend fun push(localFile: File, remotePath: String, onProgress: ((Long, Long) -> Unit)?): AdbOperationResult<Unit> = AdbOperationResult.Failure("unused", "")
        override suspend fun pull(remotePath: String, localFile: File): AdbOperationResult<Unit> = AdbOperationResult.Failure("unused", "")
        override suspend fun captureScreenshot(localFile: File): AdbOperationResult<File> = AdbOperationResult.Failure("unused", "")
        override suspend fun disconnect() = disconnectDevice()
        override suspend fun disconnectUsbIfActive(deviceName: String) = false
        override fun sessionKind(): AdbSessionKind = AdbSessionKind.UsbAdb
        override fun isActiveUsbDevice(deviceName: String) = false
    }

    private fun testLibraryRepository(
        loadStarted: CountDownLatch? = null,
        allowLoad: CountDownLatch? = null,
    ): VehicleLibraryRepository {
        val assets = object : AssetTextSource {
            private val files = mapOf(
                "manifest.json" to """
                    {
                      "schemaVersion": 2,
                      "contentVersion": "2026-12-30.2",
                      "profiles": ["profiles/CA-0001.json", "profiles/CA-0002.json"]
                    }
                """.trimIndent(),
                "profiles/CA-0001.json" to """
                    {
                      "schemaVersion": 2,
                      "contentVersion": "2026-12-30.1",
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
                "profiles/CA-0002.json" to """
                    {
                      "schemaVersion": 2,
                      "contentVersion": "2026-12-30.1",
                      "id": "CA-0002",
                      "brand": "长安",
                      "model": "X5 PLUS",
                      "displayTitle": "2026 款第二代长安 X5 PLUS"
                    }
                """.trimIndent(),
            )
            override fun openText(relativePath: String): String? {
                if (relativePath == "manifest.json" && allowLoad != null) {
                    loadStarted?.countDown()
                    assertTrue("Timed out waiting for test load gate", allowLoad.await(5, TimeUnit.SECONDS))
                }
                return files[relativePath]
            }
            override fun exists(relativePath: String): Boolean = files.containsKey(relativePath)
        }
        return VehicleLibraryRepository(loader = VehicleLibraryLoader(assets), localStore = InMemoryLocalStore())
    }

    @Test
    fun sameSessionRefreshLifecycleDistinguishesRefreshingFailureHistoricalAndRetrySuccess() = runBlocking {
        var clock = 1_700_000_000_000L
        val fakeAdb = FakeAdbRepository(nowMillis = { clock })
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = VehicleLibraryViewModel(
                libraryRepository = testLibraryRepository(),
                adbRepository = fakeAdb,
                workScopeOverride = scope,
            )
            // Wait deterministically for offline catalog load to finish and select CA-0001 (without waiting on match result).
            withTimeout(2_000) {
                vm.uiState.first { !it.loading && it.selectedProfileId == "CA-0001" }
            }
            val session = VehicleSession(scope, fakeAdb)

            val h6Info = testDeviceInfo(
                brand = "Great_Wall",
                manufacturer = "Great_Wall",
                model = "Motors-CQ9056",
                device = "g6sa",
                androidVersion = "8.1.0",
                sdk = "27",
            )
            fakeAdb.connectDevice(sessionId = 10L, name = "H6 USB", info = h6Info)
            assertTrue(vm.uiState.value.sessionReadStatus is CurrentSessionReadStatus.WaitingForRead)

            // 1. First read in session #10 succeeds.
            session.refresh()
            val firstState = withTimeout(2_000) {
                vm.uiState.first {
                    !it.loading &&
                        it.selectedProfileId == "CA-0001" &&
                        it.sessionReadStatus is CurrentSessionReadStatus.Available
                }
            }
            val firstStatus = firstState.sessionReadStatus as CurrentSessionReadStatus.Available
            assertEquals(10L, firstStatus.sessionId)
            assertEquals(SessionReadOutcome.SUCCESS, firstStatus.outcome)
            assertEquals(SessionProfileRelation.EXACT_MATCH, firstStatus.relationToSelectedProfile)
            val firstTimestamp = firstStatus.snapshot.capturedAtMillis

            // 2. Second read in SAME session #10 enters REFRESHING, then throws an exception BEFORE writing new snapshot.
            clock += 5_000L
            val startedRefresh = CompletableDeferred<Unit>()
            val releaseFailure = CompletableDeferred<Unit>()
            fakeAdb.reader = {
                startedRefresh.complete(Unit)
                releaseFailure.await()
                throw IOException("transport dropped mid-batch")
            }

            session.refresh()
            startedRefresh.await()

            // While refreshing: MUST NOT mark previous snapshot as current success!
            val refreshing = vm.uiState.value.sessionReadStatus as CurrentSessionReadStatus.Refreshing
            assertEquals(10L, refreshing.sessionId)
            assertNotNull("Historical snapshot should be clearly separated", refreshing.previousSnapshot)
            assertEquals(firstTimestamp, refreshing.previousSnapshot!!.capturedAtMillis)

            // Release the whole-round exception: MUST enter RefreshFailed (NOT Available/SUCCESS!).
            clock += 2_000L
            releaseFailure.complete(Unit)
            val failed = withTimeout(2_000) {
                vm.uiState.first { it.sessionReadStatus is CurrentSessionReadStatus.RefreshFailed }
                    .sessionReadStatus as CurrentSessionReadStatus.RefreshFailed
            }
            assertEquals(10L, failed.sessionId)
            assertEquals(clock, failed.failedAtMillis)
            assertNotNull(failed.previousSnapshot)
            assertEquals(firstTimestamp, failed.previousSnapshot!!.capturedAtMillis)
            assertTrue("VehicleSession must also reflect failed", session.uiState.value.failed)

            // 3. Retry in SAME session #10 succeeds with partial read -> transitions cleanly to Available(PARTIAL).
            clock += 3_000L
            fakeAdb.reader = { sid ->
                VehicleSnapshot(
                    manufacturer = "Great_Wall",
                    model = "Motors-CQ9056",
                    device = "g6sa",
                    androidVersion = "8.1.0",
                    sdk = 27,
                    storage = DataStorage(totalKiB = 5_954_664L, usedKiB = 2_000_000L, availableKiB = 3_954_664L),
                    capturedAtMillis = clock,
                    sessionId = sid,
                    errors = mapOf(VehicleQuery.POLICY_CONTROL to VehicleError.DENIED),
                )
            }
            session.refresh()
            val retriedPartial = withTimeout(2_000) {
                vm.uiState.first { it.sessionReadStatus is CurrentSessionReadStatus.Available }
                    .sessionReadStatus as CurrentSessionReadStatus.Available
            }
            assertEquals(10L, retriedPartial.sessionId)
            assertEquals(SessionReadOutcome.PARTIAL, retriedPartial.outcome)
            assertEquals(SessionProfileRelation.EXACT_MATCH, retriedPartial.relationToSelectedProfile)
            assertEquals(clock, retriedPartial.snapshot.capturedAtMillis)
            assertEquals(1, retriedPartial.failedFields.size)
            assertEquals(VehicleError.DENIED, retriedPartial.failedFields.single().error)

            // 4. Subsequent whole-round failure followed by full-success retry in SAME session #10.
            val partialTimestamp = clock
            clock += 4_000L
            fakeAdb.reader = { throw IOException("transient read error") }
            session.refresh()
            val failedAgain = withTimeout(2_000) {
                vm.uiState.first { it.sessionReadStatus is CurrentSessionReadStatus.RefreshFailed }
                    .sessionReadStatus as CurrentSessionReadStatus.RefreshFailed
            }
            assertEquals(10L, failedAgain.sessionId)
            assertEquals(clock, failedAgain.failedAtMillis)
            assertEquals(partialTimestamp, failedAgain.previousSnapshot?.capturedAtMillis)

            clock += 5_000L
            fakeAdb.reader = { sid ->
                VehicleSnapshot(
                    manufacturer = "Great_Wall",
                    model = "Motors-CQ9056",
                    device = "g6sa",
                    androidVersion = "8.1.0",
                    sdk = 27,
                    storage = DataStorage(totalKiB = 5_954_664L, usedKiB = 2_000_000L, availableKiB = 3_954_664L),
                    capturedAtMillis = clock,
                    sessionId = sid,
                    errors = emptyMap(),
                )
            }
            session.refresh()
            val retriedFull = withTimeout(2_000) {
                vm.uiState.first { it.sessionReadStatus is CurrentSessionReadStatus.Available }
                    .sessionReadStatus as CurrentSessionReadStatus.Available
            }
            assertEquals(10L, retriedFull.sessionId)
            assertEquals(SessionReadOutcome.SUCCESS, retriedFull.outcome)
            assertEquals(SessionProfileRelation.EXACT_MATCH, retriedFull.relationToSelectedProfile)
            assertTrue(retriedFull.failedFields.isEmpty())
            assertEquals(clock, retriedFull.snapshot.capturedAtMillis)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun profilesLoadedAfterInitialReadAutomaticallyMatchWithoutRefreshingAgain() = runBlocking {
        var clock = 1_700_000_050_000L
        val fakeAdb = FakeAdbRepository(nowMillis = { clock })
        val readCount = AtomicInteger(0)
        fakeAdb.reader = { sid ->
            readCount.incrementAndGet()
            VehicleSnapshot(
                manufacturer = "Great_Wall",
                model = "Motors-CQ9056",
                device = "g6sa",
                androidVersion = "8.1.0",
                sdk = 27,
                capturedAtMillis = clock,
                sessionId = sid,
            )
        }

        val loadStarted = CountDownLatch(1)
        val allowLoad = CountDownLatch(1)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = VehicleLibraryViewModel(
                libraryRepository = testLibraryRepository(
                    loadStarted = loadStarted,
                    allowLoad = allowLoad,
                ),
                adbRepository = fakeAdb,
                workScopeOverride = scope,
            )
            assertTrue("Catalog load should start on IO", loadStarted.await(5, TimeUnit.SECONDS))
            assertTrue("Catalog must still be loading while gated", vm.uiState.value.loading)

            // Connect and complete initial device read BEFORE vehicle profiles finish loading.
            val session = VehicleSession(scope, fakeAdb)
            fakeAdb.connectDevice(
                sessionId = 15L,
                name = "H6 USB",
                info = testDeviceInfo(
                    brand = "Great_Wall",
                    manufacturer = "Great_Wall",
                    model = "Motors-CQ9056",
                    device = "g6sa",
                    androidVersion = "8.1.0",
                    sdk = "27",
                ),
            )
            session.refresh()
            val earlyStatus = withTimeout(2_000) {
                vm.uiState.first { it.sessionReadStatus is CurrentSessionReadStatus.Available }
                    .sessionReadStatus as CurrentSessionReadStatus.Available
            }
            assertEquals(15L, earlyStatus.sessionId)
            assertEquals(SessionReadOutcome.SUCCESS, earlyStatus.outcome)
            assertTrue("Catalog should still be loading when first read arrives", vm.uiState.value.loading)
            assertEquals(SessionProfileRelation.DIFFERENT_OR_UNKNOWN_DEVICE, earlyStatus.relationToSelectedProfile)
            assertEquals(1, readCount.get())

            // Now allow catalog loading to complete: ViewModel must re-evaluate match automatically with zero extra reads.
            allowLoad.countDown()
            val settled = withTimeout(2_000) {
                vm.uiState.first {
                    !it.loading &&
                        it.selectedProfileId == "CA-0001" &&
                        it.sessionReadStatus is CurrentSessionReadStatus.Available
                }
            }
            val settledStatus = settled.sessionReadStatus as CurrentSessionReadStatus.Available
            assertEquals(15L, settledStatus.sessionId)
            assertEquals(SessionReadOutcome.SUCCESS, settledStatus.outcome)
            assertEquals(SessionProfileRelation.EXACT_MATCH, settledStatus.relationToSelectedProfile)
            assertTrue(settled.deviceMatch is VehicleMatchResult.Matched)
            assertEquals("CA-0001", (settled.deviceMatch as VehicleMatchResult.Matched).candidate.profile.id)
            assertEquals("Must not trigger an extra ADB read after profiles load", 1, readCount.get())
        } finally {
            allowLoad.countDown()
            scope.cancel()
        }
    }

    @Test
    fun deviceSwitchAndLateOldRequestNeverPolluteNewSession() = runBlocking {
        var clock = 1_700_000_100_000L
        val fakeAdb = FakeAdbRepository(nowMillis = { clock })
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = VehicleLibraryViewModel(
                libraryRepository = testLibraryRepository(),
                adbRepository = fakeAdb,
                workScopeOverride = scope,
            )

            // Device A connects on session #1 and starts a slow read that will reply late.
            fakeAdb.connectDevice(
                sessionId = 1L,
                name = "H6 USB",
                info = testDeviceInfo(manufacturer = "Great_Wall", model = "Motors-CQ9056", device = "g6sa", sdk = "27"),
            )
            val oldStarted = CompletableDeferred<Unit>()
            val allowOldFinish = CompletableDeferred<Unit>()
            fakeAdb.reader = { sid ->
                oldStarted.complete(Unit)
                withContext(NonCancellable) { allowOldFinish.await() }
                VehicleSnapshot(
                    manufacturer = "Great_Wall",
                    model = "Motors-CQ9056",
                    device = "g6sa",
                    androidVersion = "8.1.0",
                    sdk = 27,
                    capturedAtMillis = clock,
                    sessionId = sid,
                )
            }

            val slowOldRead = async(Dispatchers.Default) {
                runCatching { fakeAdb.readVehicle(1L) }
            }
            oldStarted.await()
            assertEquals(VehicleReadPhase.REFRESHING, fakeAdb.currentVehicleReadState.value.phase)

            // Switch immediately to Device B (session #2) before old read finishes.
            clock += 4_000L
            fakeAdb.connectDevice(
                sessionId = 2L,
                name = "X5 USB",
                info = testDeviceInfo(manufacturer = "Changan", model = "X5PLUS", device = "mt8666", sdk = "28"),
            )
            val waitingForB = vm.uiState.value.sessionReadStatus as CurrentSessionReadStatus.WaitingForRead
            assertEquals(2L, waitingForB.sessionId)
            assertNull(fakeAdb.currentVehicleReadState.value.lastSuccessfulSnapshot)

            // Device B reads successfully.
            fakeAdb.reader = { sid ->
                VehicleSnapshot(
                    manufacturer = "Changan",
                    model = "X5PLUS",
                    device = "mt8666",
                    androidVersion = "9.0",
                    sdk = 28,
                    capturedAtMillis = clock,
                    sessionId = sid,
                )
            }
            fakeAdb.readVehicle(2L)
            val deviceBStatus = vm.uiState.value.sessionReadStatus as CurrentSessionReadStatus.Available
            assertEquals(2L, deviceBStatus.sessionId)
            assertEquals("X5PLUS", deviceBStatus.snapshot.model)

            // Now let the stale read from session #1 finish late -> must be rejected and NEVER overwrite session #2!
            allowOldFinish.complete(Unit)
            val oldResult = slowOldRead.await()
            assertTrue("Stale late read must fail with CancellationException", oldResult.exceptionOrNull() is CancellationException)

            val afterLateReply = vm.uiState.value.sessionReadStatus as CurrentSessionReadStatus.Available
            assertEquals(2L, afterLateReply.sessionId)
            assertEquals("X5PLUS", afterLateReply.snapshot.model)
            assertEquals(VehicleReadPhase.READY, fakeAdb.currentVehicleReadState.value.phase)
            assertEquals(2L, fakeAdb.currentVehicleReadState.value.sessionId)

            // Disconnect clears everything immediately.
            fakeAdb.disconnectDevice()
            assertEquals(CurrentSessionReadStatus.Disconnected, vm.uiState.value.sessionReadStatus)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun sameSessionLateOlderRequestCannotOverwriteNewerRefreshResult() = runBlocking {
        var clock = 1_700_000_200_000L
        val fakeAdb = FakeAdbRepository(nowMillis = { clock })
        fakeAdb.connectDevice(
            sessionId = 7L,
            name = "H6 USB",
            info = testDeviceInfo(manufacturer = "Great_Wall", model = "Motors-CQ9056", device = "g6sa", sdk = "27"),
        )

        val attempt1Started = CompletableDeferred<Unit>()
        val releaseAttempt1 = CompletableDeferred<Unit>()
        fakeAdb.reader = { sid ->
            attempt1Started.complete(Unit)
            withContext(NonCancellable) { releaseAttempt1.await() }
            VehicleSnapshot(model = "OLD-STALE", capturedAtMillis = 100L, sessionId = sid)
        }
        val slowFirst = async(Dispatchers.Default) { runCatching { fakeAdb.readVehicle(7L) } }
        attempt1Started.await()

        // Newer attempt in the SAME session #7 succeeds first.
        clock = 1_700_000_205_000L
        fakeAdb.reader = { sid ->
            VehicleSnapshot(model = "NEW-FRESH", capturedAtMillis = clock, sessionId = sid)
        }
        fakeAdb.readVehicle(7L)
        assertEquals("NEW-FRESH", fakeAdb.currentVehicleReadState.value.latestSnapshot?.model)

        // Late attempt 1 finishes after attempt 2 -> must NOT overwrite NEW-FRESH!
        releaseAttempt1.complete(Unit)
        val firstOutcome = slowFirst.await()
        assertTrue(firstOutcome.exceptionOrNull() is CancellationException)
        assertEquals("NEW-FRESH", fakeAdb.currentVehicleReadState.value.latestSnapshot?.model)
        assertEquals(VehicleReadPhase.READY, fakeAdb.currentVehicleReadState.value.phase)
    }

    @Test
    fun unsavedFieldRecordDraftsAreProfileIsolatedInMemoryAndClearedOnCancelOrSave() = runBlocking {
        val addedCount = AtomicInteger(0)
        val trackingStore = object : VehicleLibraryLocalStore {
            private val flow = MutableStateFlow(VehicleLibraryLocalState())
            override val state: Flow<VehicleLibraryLocalState> = flow.asStateFlow()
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
            ) {
                addedCount.incrementAndGet()
            }
            override suspend fun deleteFieldRecord(recordId: String) = Unit
        }
        val loader = VehicleLibraryLoader(
            object : AssetTextSource {
                override fun openText(relativePath: String): String? {
                    val file = File("src/main/assets/vehicle_library/$relativePath")
                    return if (file.exists()) file.readText() else null
                }
                override fun exists(relativePath: String): Boolean =
                    File("src/main/assets/vehicle_library/$relativePath").exists()
            },
        )
        val repo = VehicleLibraryRepository(loader, trackingStore)
        val fakeAdb = FakeAdbRepository(nowMillis = { 1_700_000_000_000L })
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = VehicleLibraryViewModel(
                libraryRepository = repo,
                adbRepository = fakeAdb,
                workScopeOverride = scope,
            )
            withTimeout(5_000L) { vm.uiState.first { !it.loading } }

            // Editing an unsaved draft with sensitive text keeps it strictly in RAM (0 store writes) and isolated by profileId.
            val ca1Draft = FieldRecordDraftState(
                isOpen = true,
                capabilityName = "caradb",
                status = CapabilityStatus.VERIFIED,
                toolVersion = "tool",
                note = "note 192.168.1.9",
            )
            vm.onFieldRecordDraftChanged("CA-0001", ca1Draft)
            assertEquals(ca1Draft, vm.uiState.value.detailFieldRecordDrafts["CA-0001"])
            assertNull(vm.uiState.value.detailFieldRecordDrafts["CA-0003"])
            assertEquals("Unsaved drafts must never write to localStore", 0, addedCount.get())

            // Separate profile draft does not overwrite CA-0001.
            val ca3Draft = FieldRecordDraftState(
                isOpen = true,
                capabilityName = "galaxy",
                status = CapabilityStatus.FAILED,
                toolVersion = "tool3",
                note = "note3",
            )
            vm.onFieldRecordDraftChanged("CA-0003", ca3Draft)
            assertEquals(ca1Draft, vm.uiState.value.detailFieldRecordDrafts["CA-0001"])
            assertEquals(ca3Draft, vm.uiState.value.detailFieldRecordDrafts["CA-0003"])
            assertEquals(0, addedCount.get())

            // Cancel (null) clears only CA-0001 draft and does not persist.
            vm.onFieldRecordDraftChanged("CA-0001", null)
            assertNull(vm.uiState.value.detailFieldRecordDrafts["CA-0001"])
            assertEquals(ca3Draft, vm.uiState.value.detailFieldRecordDrafts["CA-0003"])
            assertEquals(0, addedCount.get())

            // Saving CA-0003 clears its in-memory draft and persists exactly once.
            vm.addFieldRecord("CA-0003", "galaxy", CapabilityStatus.FAILED, "tool3", "note3")
            assertNull(vm.uiState.value.detailFieldRecordDrafts["CA-0003"])
            assertEquals(1, addedCount.get())
        } finally {
            scope.cancel()
        }
    }
}
