package com.sky22333.skyadb.ui

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import com.sky22333.skyadb.ui.device.DeviceContent
import com.sky22333.skyadb.ui.device.DeviceUiState
import com.sky22333.skyadb.ui.home.HomeConnectionPhase
import com.sky22333.skyadb.ui.home.HomeContent
import com.sky22333.skyadb.ui.home.HomeUiState
import com.sky22333.skyadb.ui.performance.PerformanceContent
import com.sky22333.skyadb.ui.performance.PerformanceUiState
import com.sky22333.skyadb.ui.state.ConnectionStatusKind
import com.sky22333.skyadb.ui.state.DeviceSessionPresentation
import com.sky22333.skyadb.ui.state.TransportLinkKind
import com.sky22333.skyadb.ui.state.VehicleCandidateSummary
import com.sky22333.skyadb.ui.state.VehicleMatchPresentation
import com.sky22333.skyadb.ui.state.VehicleMatchStatusKind
import com.sky22333.skyadb.ui.theme.AdbManagerTheme
import com.sky22333.skyadb.ui.vehicle.VehicleLibraryContent
import com.sky22333.skyadb.ui.vehicle.VehicleLibraryUiState
import com.sky22333.skyadb.vehicle.library.VehicleBrandSelection
import com.sky22333.skyadb.vehicle.library.VehicleLibraryFilterEngine
import com.sky22333.skyadb.vehicle.library.VehicleStatusFilter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase1HalcyonUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun deviceOfflineShowsGoConnectAndHidesRebootHintAndFakeHeartbeat() {
        var goConnectClicks = 0
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AdbManagerTheme {
                        DeviceContent(
                            uiState = DeviceUiState(
                                deviceName = appString(R.string.device_no_device_selected),
                                connectionState = ConnectionState.Disconnected,
                            ),
                            onGoConnectClick = { goConnectClicks++ },
                            onAppsClick = {},
                            onLocalAppsClick = {},
                            onInstallClick = {},
                            onDownloadClick = {},
                            onFilesClick = {},
                            onScreenshotClick = {},
                            onShellClick = {},
                            onRemoteClick = {},
                            onMirrorClick = {},
                            onLogsClick = {},
                            onRefreshClick = {},
                            onReboot = {},
                        )
                    }
                }
            }
            compose.onNodeWithText(appString(R.string.device_connect_hint)).assertDoesNotExist()
            compose.onNodeWithText(appString(R.string.device_console_snapshot_title)).assertDoesNotExist()
            compose.onNodeWithTag("device_offline_go_connect").assertIsDisplayed().performClick()
            assertEquals(1, goConnectClicks)
        }
    }

    @Test
    fun performanceOfflineMergesPromptAndTriggersGoConnect() {
        var goConnectClicks = 0
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AdbManagerTheme {
                        PerformanceContent(
                            uiState = PerformanceUiState(connected = false),
                            onBackClick = {},
                            onGoConnectClick = { goConnectClicks++ },
                            onSampleNow = {},
                            onTogglePolling = {},
                            onPinBaseline = {},
                            onClearBaseline = {},
                            onCopySummary = {},
                        )
                    }
                }
            }
            compose.onAllNodesWithText(appString(R.string.perf_disconnected_desc)).assertCountEquals(1)
            compose.onNodeWithTag("perf_offline_go_connect").assertIsDisplayed().performClick()
            assertEquals(1, goConnectClicks)
        }
    }

    @Test
    fun homeDistinguishesUnmatchedCandidatesAndFastbootWithoutFakeMatch() {
        val state = mutableStateOf(
            HomeUiState(
                connectionPhase = HomeConnectionPhase.CONNECTED,
                sessionKind = AdbSessionKind.UsbAdb,
                deviceInfo = DeviceInfo(manufacturer = "Acme", model = "HU-900", device = "hu900"),
                sessionPresentation = DeviceSessionPresentation(
                    connectionKind = ConnectionStatusKind.CONNECTED_ADB,
                    linkKind = TransportLinkKind.USB_ADB,
                    deviceDisplayName = "Acme HU-900",
                    match = VehicleMatchPresentation(kind = VehicleMatchStatusKind.UNMATCHED),
                ),
            ),
        )
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AdbManagerTheme {
                        HomeContent(uiState = state.value)
                    }
                }
            }
            compose.onNodeWithText(appString(R.string.home_match_unmatched)).assertIsDisplayed()
            compose.onNodeWithText(appString(R.string.home_match_confirmed)).assertDoesNotExist()

            // Switch to PossibleMatches -> shows candidate prompt, NOT confirmed match
            compose.runOnIdle {
                state.value = state.value.copy(
                    sessionPresentation = state.value.sessionPresentation.copy(
                        match = VehicleMatchPresentation(
                            kind = VehicleMatchStatusKind.POSSIBLE_CANDIDATES,
                            candidates = listOf(VehicleCandidateSummary("CA-0001", "2021 款哈弗 H6 国潮版")),
                        ),
                    ),
                )
            }
            compose.onNodeWithText(appString(R.string.home_action_choose_profile)).assertIsDisplayed()
            compose.onNodeWithText(appString(R.string.home_match_confirmed)).assertDoesNotExist()

            // Switch to USB Fastboot -> restricted mode
            compose.runOnIdle {
                state.value = state.value.copy(
                    sessionKind = AdbSessionKind.UsbFastboot,
                    sessionPresentation = DeviceSessionPresentation(
                        connectionKind = ConnectionStatusKind.CONNECTED_FASTBOOT,
                        linkKind = TransportLinkKind.USB_FASTBOOT,
                        deviceDisplayName = "g6sa",
                    ),
                )
            }
            compose.onNodeWithText(appString(R.string.home_match_fastboot)).assertIsDisplayed()
            compose.onNodeWithText(appString(R.string.home_status_connected_adb)).assertDoesNotExist()
        }
    }

    @Test
    fun vehicleLibrary320x640At130PercentShowsFirstProfileAboveFoldAndSingleTitle() {
        val loaded = runBlocking { AppServices.vehicleLibraryRepository.reload() }
        val uiState = mutableStateOf(
            VehicleLibraryUiState(
                loading = false,
                profiles = loaded.profiles,
                availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                filteredProfiles = loaded.profiles,
                guides = loaded.guides,
                selectedProfileId = loaded.profiles.firstOrNull()?.id,
            ),
        )
        val narrowOpen = mutableStateOf(false)

        fun update(transform: (VehicleLibraryUiState) -> VehicleLibraryUiState) {
            val next = transform(uiState.value)
            uiState.value = next.copy(
                filteredProfiles = VehicleLibraryFilterEngine.filter(
                    next.profiles,
                    next.query,
                    next.brandSelection,
                    next.statusFilter,
                    next.favoritesOnly,
                    next.localState.favoriteIds,
                ),
            )
        }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f)) {
                        AdbManagerTheme {
                            Box(Modifier.requiredSize(320.dp, 640.dp)) {
                                VehicleLibraryContent(
                                    uiState = uiState.value,
                                    narrowDetailOpen = narrowOpen.value,
                                    onNarrowDetailOpenChange = { narrowOpen.value = it },
                                    onQueryChanged = { q -> update { it.copy(query = q) } },
                                    onBrandSelectionChanged = { b -> update { it.copy(brandSelection = b) } },
                                    onStatusFilterChanged = { s -> update { it.copy(statusFilter = s) } },
                                    onFavoritesOnlyChanged = { f -> update { it.copy(favoritesOnly = f) } },
                                    onClearFilters = {
                                        update {
                                            it.copy(
                                                query = "",
                                                brandSelection = VehicleBrandSelection.All,
                                                statusFilter = VehicleStatusFilter.ALL,
                                                favoritesOnly = false,
                                            )
                                        }
                                    },
                                    onSelectProfile = { id -> update { it.copy(selectedProfileId = id) } },
                                    onToggleFavorite = {},
                                    onGoConnectClick = { _, _ -> },
                                    onToggleStep = { _, _ -> },
                                    onMarkStepsReviewed = {},
                                    onResetSteps = {},
                                    onAddFieldRecord = { _, _, _, _, _ -> },
                                    onDeleteFieldRecord = {},
                                )
                            }
                        }
                    }
                }
            }

            // Title appears exactly once, and first profile is visible & clickable without scrolling!
            compose.onAllNodesWithText(appString(R.string.vl_title)).assertCountEquals(1)
            compose.onNodeWithTag("vl_profile_CA-0001").assertIsDisplayed().performClick()
            compose.onNodeWithTag("vl_narrow_back").assertIsDisplayed().performClick()
            compose.onNodeWithTag("vl_profile_CA-0001").assertIsDisplayed()
        }
    }
}
