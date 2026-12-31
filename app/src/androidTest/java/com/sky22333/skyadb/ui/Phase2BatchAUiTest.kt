package com.sky22333.skyadb.ui

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sky22333.skyadb.MainActivity
import com.sky22333.skyadb.R
import com.sky22333.skyadb.i18n.appString
import com.sky22333.skyadb.model.AppInfo
import com.sky22333.skyadb.model.OperationStatus
import com.sky22333.skyadb.ui.apps.AppPendingAction
import com.sky22333.skyadb.ui.apps.AppsContent
import com.sky22333.skyadb.ui.apps.AppsUiState
import com.sky22333.skyadb.ui.shell.ShellContent
import com.sky22333.skyadb.ui.shell.ShellUiState
import com.sky22333.skyadb.ui.theme.AdbManagerTheme
import com.sky22333.skyadb.ui.vehicle.center.VehicleCenterContent
import com.sky22333.skyadb.ui.vehicle.center.VehicleCenterUiState
import com.sky22333.skyadb.vehicle.center.AnimationScaleSnapshot
import com.sky22333.skyadb.vehicle.center.ClassifiedVehicleApp
import com.sky22333.skyadb.vehicle.center.DisplayPolicyDiagnostics
import com.sky22333.skyadb.vehicle.center.ExtendedHardwareDiagnostics
import com.sky22333.skyadb.vehicle.center.FirmwareCapabilityProbe
import com.sky22333.skyadb.vehicle.center.LauncherDisplayDiagnostics
import com.sky22333.skyadb.vehicle.center.ParsedPolicyControl
import com.sky22333.skyadb.vehicle.center.PermissionPosture
import com.sky22333.skyadb.vehicle.center.PolicyControlSnapshot
import com.sky22333.skyadb.vehicle.center.PolicyKeyPresence
import com.sky22333.skyadb.vehicle.center.PolicyWritePreview
import com.sky22333.skyadb.vehicle.center.VehicleAppProtection
import com.sky22333.skyadb.vehicle.center.VehicleCenterSnapshot
import com.sky22333.skyadb.vehicle.library.CapabilityStatus
import com.sky22333.skyadb.vehicle.library.VehicleMatchKind
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase2BatchAUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun appsMutuallyExclusiveStatesAndPendingActionConfirmGuard() {
        val state = mutableStateOf(AppsUiState(connected = false))
        var goConnectClicks = 0
        var retryClicks = 0
        var clearFilterClicks = 0
        var confirmedCount = 0
        var cancelledCount = 0

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AdbManagerTheme {
                        AppsContent(
                            uiState = state.value,
                            onBackClick = {},
                            onGoConnectClick = { goConnectClicks++ },
                            onQueryChanged = {},
                            onFilterChanged = {},
                            onClearFilters = { clearFilterClicks++ },
                            onRefreshClick = { retryClicks++ },
                            loadIcon = { null },
                            onLaunchClick = {},
                            onStopClick = {},
                            onSetEnabledClick = { _, _ -> },
                            onExportClick = {},
                            onUninstallClick = {},
                            onCancelPendingAction = {
                                cancelledCount++
                                state.value = state.value.copy(pendingAction = null)
                            },
                            onConfirmPendingAction = {
                                confirmedCount++
                                state.value = state.value.copy(pendingAction = null)
                            },
                        )
                    }
                }
            }

            // 1. Offline: single prompt only, no "0 apps" or "No apps"
            compose.onNodeWithTag("apps_offline_go_connect").assertIsDisplayed().performClick()
            compose.onNodeWithText(appString(R.string.apps_empty_title)).assertDoesNotExist()
            assertEquals(1, goConnectClicks)

            // 2. Loading
            compose.runOnIdle {
                state.value = AppsUiState(connected = true, loading = true)
            }
            compose.onNodeWithText(appString(R.string.apps_loading_list)).assertIsDisplayed()
            compose.onNodeWithText(appString(R.string.apps_empty_title)).assertDoesNotExist()

            // 3. Load Failed with Retry
            compose.runOnIdle {
                state.value = AppsUiState(
                    connected = true,
                    loading = false,
                    operationStatus = OperationStatus.Failed("ADB error", "Reconnect"),
                )
            }
            compose.onNodeWithTag("apps_retry_btn").assertIsDisplayed().performClick()
            assertEquals(1, retryClicks)

            // 4. True Empty
            compose.runOnIdle {
                state.value = AppsUiState(connected = true, loading = false, apps = emptyList())
            }
            compose.onNodeWithText(appString(R.string.apps_empty_title)).assertIsDisplayed()

            // 5. Filter Empty with Clear Filters
            val app = AppInfo("com.autonavi.amapauto", "高德地图车机版", isSystem = false)
            compose.runOnIdle {
                state.value = AppsUiState(
                    connected = true,
                    loading = false,
                    apps = listOf(app),
                    query = "no-such-app",
                )
            }
            compose.onNodeWithTag("apps_clear_filters_btn").assertIsDisplayed().performClick()
            assertEquals(1, clearFilterClicks)

            // 6. Cancel pending uninstall executes 0 times; confirm executes exactly 1 time
            compose.runOnIdle {
                state.value = AppsUiState(
                    connected = true,
                    apps = listOf(app),
                    pendingAction = AppPendingAction.Uninstall(app.packageName),
                )
            }
            compose.onNodeWithText(appString(R.string.action_cancel)).performClick()
            assertEquals(1, cancelledCount)
            assertEquals(0, confirmedCount)

            compose.runOnIdle {
                state.value = state.value.copy(pendingAction = AppPendingAction.Uninstall(app.packageName))
            }
            compose.onNodeWithText(appString(R.string.action_uninstall)).performClick()
            assertEquals(1, confirmedCount)
        }
    }

    @Test
    fun vehicleCenterTabsOfflineAndWriteProtectionGateWork() {
        val fakeSnap = VehicleCenterSnapshot(
            sessionId = "s1",
            sampledAtMillis = 1_700_000_000_000L,
            probe = FirmwareCapabilityProbe(
                manufacturer = "Great_Wall",
                model = "Motors-CQ9056",
                device = "g6sa",
                androidRelease = "8.1.0",
                sdk = 27,
                boardPlatform = "imx6",
                hardware = "freescale",
                userCount = 1,
                matchedProfileId = "CA-0001",
                matchedProfileTitle = "2021 款哈弗 H6 国潮版",
                matchKind = VehicleMatchKind.EXACT,
                capabilityNotes = listOf("Read-only verified"),
            ),
            extendedHardware = ExtendedHardwareDiagnostics(
                onlineCores = 6,
                cpu0FreqKhz = 1_500_000L,
                thermalCelsius = 42.5,
                uptimeFormatted = "01:12:00",
                usbSystemState = "CONFIGURED",
                externalStorageLine = null,
                sampledAtMillis = 1_700_000_000_000L,
            ),
            displayDiagnostics = DisplayPolicyDiagnostics(
                windowAnimationScale = "1.0",
                transitionAnimationScale = "1.0",
                animatorDurationScale = "1.0",
                policyControl = null,
                physicalSize = "1920x720",
                overrideSize = null,
                physicalDensity = 160,
                overrideDensity = null,
                warnings = emptyList(),
                sampledAtMillis = 1_700_000_000_000L,
            ),
            animationSnapshot = AnimationScaleSnapshot("1.0", "1.0", "1.0", 1_700_000_000_000L),
            launcherDiagnostics = LauncherDisplayDiagnostics(
                foregroundActivity = null,
                resolvedHome = null,
                homeCandidates = emptyList(),
                mainWindowSize = "1920x720",
                mainWindowFullscreen = false,
                immersiveFlags = null,
                overlayWindows = emptyList(),
                visualOverlayReviewPending = false,
                sampledAtMillis = 1_700_000_000_000L,
            ),
            permissionPosture = PermissionPosture(
                shellIdentity = "uid=2000(shell)",
                debuggable = "0",
                adbSecure = "1",
                selinuxMode = "Enforcing",
                buildType = "user",
                buildTags = "release-keys",
                suBinaryPresent = false,
                sampledAtMillis = 1_700_000_000_000L,
            ),
            permissionHelpers = emptyList(),
            policySnapshot = PolicyControlSnapshot(
                sessionId = "s1",
                deviceKey = "g6sa",
                rawValue = null,
                keyPresence = PolicyKeyPresence.MISSING,
                parsed = ParsedPolicyControl.Empty,
                capturedAtMillis = 1_700_000_000_000L,
            ),
            classifiedApps = listOf(
                ClassifiedVehicleApp(
                    packageName = "com.autonavi.amapauto",
                    appName = "高德地图车机版",
                    enabled = true,
                    isSystemApp = false,
                    protection = VehicleAppProtection.KNOWN_OPTIONAL,
                    purposeLabel = "导航",
                    evidenceStatus = CapabilityStatus.VERIFIED,
                    evidenceNote = "第三方导航应用",
                ),
            ),
        )
        val preview = PolicyWritePreview(
            targetPackage = "com.autonavi.amapauto",
            beforeRaw = null,
            afterRaw = "immersive.navigation=com.autonavi.amapauto",
            canApply = true,
            blockReason = null,
            disclaimer = "请确认车辆处于驻车状态",
        )

        val state = mutableStateOf(VehicleCenterUiState(connected = false))
        var goConnectClicks = 0
        var writeCalls = 0

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AdbManagerTheme {
                        VehicleCenterContent(
                            uiState = state.value,
                            onBackClick = {},
                            onGoConnectClick = { goConnectClicks++ },
                            onRefresh = {},
                            onSelectTab = { state.value = state.value.copy(selectedTab = it) },
                            onSelectAppFilter = {},
                            onAppQueryChange = {},
                            onLaunchHelper = {},
                            onOpenVehicleLibrary = {},
                            onToggleControlledMode = {
                                state.value = state.value.copy(controlledWriteMode = !state.value.controlledWriteMode)
                            },
                            onToggleParked = {
                                state.value = state.value.copy(parkedConfirmed = !state.value.parkedConfirmed)
                            },
                            onDismissPolicyPreview = { state.value = state.value.copy(policyPreview = null) },
                            onApplyPolicyPreview = {
                                writeCalls++
                                state.value = state.value.copy(policyPreview = null)
                            },
                        )
                    }
                }
            }

            // Offline Go to Connect
            compose.onNodeWithTag("vc_offline_go_connect").assertIsDisplayed().performClick()
            assertEquals(1, goConnectClicks)

            // Connected tab 1 (Fullscreen shortcut entry) + write gate check
            compose.runOnIdle {
                state.value = VehicleCenterUiState(
                    connected = true,
                    deviceName = "H6 USB",
                    sessionId = "s1",
                    selectedTab = 1,
                    snapshot = fakeSnap,
                    selectedFullscreenPackages = setOf("com.autonavi.amapauto"),
                    policyPreview = preview,
                    controlledWriteMode = false,
                    parkedConfirmed = false,
                )
            }
            // Without controlledWriteMode & parkedConfirmed, write button MUST be disabled!
            compose.onNodeWithTag("vc_policy_confirm_write_btn").assertIsNotEnabled()
            // Cancel invokes write 0 times
            compose.onNodeWithTag("vc_policy_cancel_btn").performClick()
            assertEquals(0, writeCalls)

            // Enable both guards -> write button enabled, clicking triggers exactly 1 call
            compose.runOnIdle {
                state.value = state.value.copy(
                    policyPreview = preview,
                    controlledWriteMode = true,
                    parkedConfirmed = true,
                )
            }
            compose.onNodeWithTag("vc_policy_confirm_write_btn").assertIsEnabled().performClick()
            assertEquals(1, writeCalls)
        }
    }

    @Test
    fun shellPreventsDuplicateExecutionHistoryNeverExecutesAndCopyWorks() {
        val state = mutableStateOf(
            ShellUiState(
                connected = false,
                command = "getprop ro.build.version.sdk",
                executeEnabled = false,
                history = listOf("wm size"),
            ),
        )
        var executeCount = 0
        var copiedText: String? = null

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AdbManagerTheme {
                        ShellContent(
                            uiState = state.value,
                            onBackClick = {},
                            onCommandChanged = { cmd ->
                                state.value = state.value.copy(
                                    command = cmd,
                                    executeEnabled = cmd.isNotBlank() && state.value.connected,
                                )
                            },
                            onExecuteClick = {
                                executeCount++
                                state.value = state.value.copy(
                                    executeEnabled = false,
                                    operationStatus = OperationStatus.Running("Running…"),
                                )
                            },
                            onHistoryCommandClick = { cmd ->
                                state.value = state.value.copy(
                                    command = cmd,
                                    executeEnabled = cmd.isNotBlank() && state.value.connected,
                                )
                            },
                            onCopy = { copiedText = it },
                        )
                    }
                }
            }

            // Offline: Execute button disabled, offline Go to Connect shown
            compose.onNodeWithTag("shell_offline_go_connect").assertIsDisplayed()
            compose.onNodeWithTag("shell_execute_btn").assertIsNotEnabled()

            // Connect & tap history chip -> fills input only, 0 executions!
            compose.runOnIdle {
                state.value = state.value.copy(connected = true, executeEnabled = true)
            }
            compose.onNodeWithText("wm size").performClick()
            assertEquals("wm size", state.value.command)
            assertEquals(0, executeCount)

            // Execute once -> transitions to Running, button immediately disabled so repeat click does nothing!
            compose.onNodeWithTag("shell_execute_btn").assertIsEnabled().performClick()
            assertEquals(1, executeCount)
            compose.onNodeWithTag("shell_execute_btn").assertIsNotEnabled()

            // Finish with output -> copy button copies exact output
            compose.runOnIdle {
                state.value = state.value.copy(
                    output = "Physical size: 1920x720",
                    operationStatus = OperationStatus.Success("Exit 0"),
                    executeEnabled = true,
                )
            }
            compose.onNodeWithTag("shell_top_copy_btn").performClick()
            assertEquals("Physical size: 1920x720", copiedText)
        }
    }

    @Test
    fun aiNarrow320x640At130PercentUsesOverflowMenuAndKeepsComposerAccessible() {
        val vm = com.sky22333.skyadb.ai.AiViewModel(com.sky22333.skyadb.ai.testAiStore())
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f)) {
                        AdbManagerTheme {
                            Box(Modifier.requiredSize(320.dp, 640.dp)) {
                                com.sky22333.skyadb.ui.ai.AiScreen(viewModel = vm)
                            }
                        }
                    }
                }
            }
            compose.onNodeWithContentDescription(appString(R.string.ai_more_actions)).assertIsDisplayed()
            compose.onNodeWithContentDescription(appString(R.string.ai_config)).assertIsDisplayed()
            compose.onNodeWithContentDescription(appString(R.string.ai_send)).assertIsDisplayed()
        }
    }
}
