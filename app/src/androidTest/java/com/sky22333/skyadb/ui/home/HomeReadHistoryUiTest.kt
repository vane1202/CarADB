package com.sky22333.skyadb.ui.home

import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sky22333.skyadb.MainActivity
import com.sky22333.skyadb.R
import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.i18n.appString
import com.sky22333.skyadb.model.AdbDevice
import com.sky22333.skyadb.model.AdbLinkKind
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.ui.state.ConnectionStatusKind
import com.sky22333.skyadb.ui.state.DeviceSessionPresentationMapper
import com.sky22333.skyadb.ui.theme.AdbManagerTheme
import com.sky22333.skyadb.vehicle.VehicleError
import com.sky22333.skyadb.vehicle.VehicleQuery
import com.sky22333.skyadb.vehicle.VehicleReadPhase
import com.sky22333.skyadb.vehicle.VehicleReadState
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import java.util.Calendar
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.yukonga.miuix.kmp.basic.Scaffold

@RunWith(AndroidJUnit4::class)
class HomeReadHistoryUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    private fun clockMillis(hour: Int, minute: Int, second: Int = 0): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 31)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, second)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun blankInfo(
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

    private fun buildConnectedState(
        sessionId: Long,
        deviceName: String,
        deviceInfo: DeviceInfo,
        readState: VehicleReadState,
        snapshot: VehicleSnapshot? = readState.latestSnapshot,
        connectDurationMillis: Long? = 42L,
        profiles: List<VehicleLibraryProfile> = emptyList(),
    ): HomeUiState {
        val device = AdbDevice(
            id = "dev-$sessionId",
            name = deviceName,
            host = "192.168.1.$sessionId",
            port = 5555,
            connectionState = ConnectionState.Connected,
            linkKind = AdbLinkKind.UsbOtg,
        )
        val presentation = DeviceSessionPresentationMapper.map(
            connectionKind = ConnectionStatusKind.CONNECTED_ADB,
            sessionKind = AdbSessionKind.UsbAdb,
            connectedDeviceName = deviceName,
            deviceInfo = deviceInfo,
            activeSessionId = sessionId,
            readState = readState,
            snapshot = snapshot,
            catalogLoaded = true,
            profiles = profiles,
        )
        return HomeUiState(
            canDisconnect = true,
            connectionPhase = HomeConnectionPhase.CONNECTED,
            connectedDevice = device,
            deviceInfo = deviceInfo,
            vehicleSnapshot = snapshot,
            connectDurationMillis = connectDurationMillis,
            vehicleSessionId = sessionId,
            sessionKind = AdbSessionKind.UsbAdb,
            sessionPresentation = presentation,
        )
    }

    @Test
    fun homeAnnotatesStaleSnapshotTimestampsHandlesFailuresPartialZeroSwitchAndCandidates() {
        val t1000 = clockMillis(10, 0, 0)
        val t1005 = clockMillis(10, 5, 0)

        val snapA = VehicleSnapshot(
            sessionId = 1L,
            capturedAtMillis = t1000,
            model = "Car-A",
            androidVersion = "12",
            sdk = 31,
            presentCores = 8,
        )

        // 1. 10:00 success -> 10:05 refresh failed (shows historical 10:00 timestamp + failure status)
        val failedWithPrev = buildConnectedState(
            sessionId = 1L,
            deviceName = "HeadUnit-A",
            deviceInfo = blankInfo(model = "Car-A"),
            readState = VehicleReadState(
                sessionId = 1L,
                phase = VehicleReadPhase.FAILED,
                latestSnapshot = null,
                lastSuccessfulSnapshot = snapA,
                lastSuccessfulAtMillis = t1000,
                failedAtMillis = t1005,
                failureReason = "timeout",
            ),
            snapshot = null,
        )

        val state = mutableStateOf(failedWithPrev)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AdbManagerTheme {
                        Scaffold {
                            HomeContent(uiState = state.value)
                        }
                    }
                }
            }

            // Scenario 1: 10:05 refresh failed after 10:00 success -> displays 10:00 + failure notice alongside old metrics
            compose.onNodeWithTag("home_read_status_notice").assertIsDisplayed()
            compose.onNode(
                hasAnyAncestor(hasTestTag("home_read_status_notice")) and hasText("10:00", substring = true),
            ).assertIsDisplayed()
            compose.onNode(
                hasAnyAncestor(hasTestTag("home_read_status_notice")) and hasText("timeout", substring = true),
            ).assertIsDisplayed()
            compose.onNode(
                hasAnyAncestor(hasTestTag("home_metric_android")) and hasText("12 · SDK 31"),
            ).assertIsDisplayed()
            compose.onNode(
                hasAnyAncestor(hasTestTag("home_metric_cpu_cores")) and hasText(appString(R.string.home_cores_fmt, 8)),
            ).assertIsDisplayed()

            // Scenario 2: 10:05 refreshing after 10:00 success -> displays 10:00 + refreshing notice
            compose.runOnIdle {
                state.value = buildConnectedState(
                    sessionId = 1L,
                    deviceName = "HeadUnit-A",
                    deviceInfo = blankInfo(model = "Car-A"),
                    readState = VehicleReadState(
                        sessionId = 1L,
                        phase = VehicleReadPhase.REFRESHING,
                        lastSuccessfulSnapshot = snapA,
                        lastSuccessfulAtMillis = t1000,
                    ),
                    snapshot = null,
                )
            }
            compose.onNode(
                hasAnyAncestor(hasTestTag("home_read_status_notice")) and hasText("10:00", substring = true),
            ).assertIsDisplayed()

            // Scenario 3: First read failed (no previous snapshot) -> keeps independent basic DeviceInfo, no 10:00, CPU = "—"
            compose.runOnIdle {
                state.value = buildConnectedState(
                    sessionId = 1L,
                    deviceName = "HeadUnit-A",
                    deviceInfo = blankInfo(model = "Car-A", androidVersion = "9", sdk = "28"),
                    readState = VehicleReadState(
                        sessionId = 1L,
                        phase = VehicleReadPhase.FAILED,
                        lastSuccessfulSnapshot = null,
                        lastSuccessfulAtMillis = null,
                        failedAtMillis = t1005,
                        failureReason = "offline",
                    ),
                    snapshot = null,
                )
            }
            compose.onNode(
                hasAnyAncestor(hasTestTag("home_read_status_notice")) and hasText("offline", substring = true),
            ).assertIsDisplayed()
            compose.onNode(
                hasAnyAncestor(hasTestTag("home_read_status_notice")) and hasText("10:00", substring = true),
            ).assertDoesNotExist()
            compose.onNode(
                hasAnyAncestor(hasTestTag("home_metric_android")) and hasText("9 · SDK 28"),
            ).assertIsDisplayed()
            compose.onNode(
                hasAnyAncestor(hasTestTag("home_metric_cpu_cores")) and hasText("—"),
            ).assertIsDisplayed()

            // Scenario 4: Partial read + real 0 (0 cores, 0 ms) vs unknown Android ("—")
            val partialSnap = VehicleSnapshot(
                sessionId = 1L,
                capturedAtMillis = t1005,
                presentCores = 0,
                errors = mapOf(VehicleQuery.MODEL to VehicleError.DENIED),
            )
            compose.runOnIdle {
                state.value = buildConnectedState(
                    sessionId = 1L,
                    deviceName = "HeadUnit-A",
                    deviceInfo = blankInfo(),
                    readState = VehicleReadState(
                        sessionId = 1L,
                        phase = VehicleReadPhase.READY,
                        latestSnapshot = partialSnap,
                        lastSuccessfulSnapshot = partialSnap,
                        lastSuccessfulAtMillis = t1005,
                    ),
                    snapshot = partialSnap,
                    connectDurationMillis = 0L,
                )
            }
            compose.onNodeWithTag("home_read_status_notice").assertIsDisplayed()
            compose.onNode(
                hasAnyAncestor(hasTestTag("home_metric_android")) and hasText("—"),
            ).assertIsDisplayed()
            compose.onNode(
                hasAnyAncestor(hasTestTag("home_metric_cpu_cores")) and hasText(appString(R.string.home_cores_fmt, 0)),
            ).assertIsDisplayed()
            compose.onNode(
                hasAnyAncestor(hasTestTag("home_metric_handshake")) and hasText("0 ms"),
            ).assertIsDisplayed()

            // Scenario 5: Switch Device A (session 1) -> Device B (session 2) while stale session 1 result arrives late
            compose.runOnIdle {
                state.value = buildConnectedState(
                    sessionId = 2L,
                    deviceName = "HeadUnit-B",
                    deviceInfo = blankInfo(model = "Car-B"),
                    readState = VehicleReadState(
                        sessionId = 1L, // Stale session 1 arriving during session 2!
                        phase = VehicleReadPhase.READY,
                        latestSnapshot = snapA,
                        lastSuccessfulSnapshot = snapA,
                        lastSuccessfulAtMillis = t1000,
                    ),
                    snapshot = snapA,
                    connectDurationMillis = 18L,
                )
            }
            compose.onNode(
                hasAnyAncestor(hasTestTag("home_metric_android")) and hasText("12 · SDK 31"),
            ).assertDoesNotExist()
            compose.onNode(
                hasAnyAncestor(hasTestTag("home_metric_cpu_cores")) and hasText("—"),
            ).assertIsDisplayed()

            // Scenario 6: Disconnect -> connected overview metrics gone
            compose.runOnIdle {
                state.value = HomeUiState(
                    canDisconnect = false,
                    connectionPhase = HomeConnectionPhase.DISCONNECTED,
                    deviceInfo = blankInfo(),
                )
            }
            compose.onNodeWithTag("home_metric_android").assertDoesNotExist()
            compose.onNodeWithTag("home_read_status_notice").assertDoesNotExist()

            // Scenario 7: Candidate vehicle match never auto-promotes to confirmed profile
            val candidateProfile = VehicleLibraryProfile(
                id = "CA-9001",
                brand = "DemoBrand",
                model = "SUV",
                displayTitle = "Candidate SUV",
                manufacturer = "DemoBrand",
                productModel = "OtherModel",
                device = "other_dev",
                sdk = 30,
            )
            compose.runOnIdle {
                state.value = buildConnectedState(
                    sessionId = 3L,
                    deviceName = "DemoBrand Unit",
                    deviceInfo = blankInfo(manufacturer = "DemoBrand", model = "UnknownTrim"),
                    readState = VehicleReadState(sessionId = 3L, phase = VehicleReadPhase.IDLE),
                    snapshot = null,
                    profiles = listOf(candidateProfile),
                )
            }
            compose.onNodeWithText(appString(R.string.home_badge_candidates)).assertIsDisplayed()
            compose.onNodeWithText(appString(R.string.home_action_choose_profile)).assertIsDisplayed()
        }
    }
}
