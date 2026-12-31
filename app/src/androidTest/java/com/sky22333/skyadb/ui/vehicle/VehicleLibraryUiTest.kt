package com.sky22333.skyadb.ui.vehicle

import android.content.ClipboardManager
import android.os.ParcelFileDescriptor
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sky22333.skyadb.AppServices
import com.sky22333.skyadb.MainActivity
import com.sky22333.skyadb.R
import com.sky22333.skyadb.i18n.appString
import com.sky22333.skyadb.mainActivityComponent
import com.sky22333.skyadb.ui.theme.AdbManagerTheme
import com.sky22333.skyadb.vehicle.VehicleError
import com.sky22333.skyadb.vehicle.VehicleQuery
import com.sky22333.skyadb.vehicle.VehicleReadPhase
import com.sky22333.skyadb.vehicle.VehicleReadState
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import com.sky22333.skyadb.vehicle.library.ConnectedDeviceIdentity
import com.sky22333.skyadb.vehicle.library.CurrentSessionReadStatus
import com.sky22333.skyadb.vehicle.library.SessionReadResultEvaluator
import com.sky22333.skyadb.vehicle.library.VehicleBrandSelection
import com.sky22333.skyadb.vehicle.library.VehicleLibraryFilterEngine
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLocalState
import com.sky22333.skyadb.vehicle.library.VehicleLibraryMatcher
import com.sky22333.skyadb.vehicle.library.VehicleLibraryStateCodec
import com.sky22333.skyadb.vehicle.library.VehicleStatusFilter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VehicleLibraryUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    private fun loadCatalog() = runBlocking { AppServices.vehicleLibraryRepository.reload() }

    private fun verticalScrollables() = compose.onAllNodes(
        hasScrollToIndexAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange),
    )

    private fun scrollToText(text: String, listIndex: Int = -1) {
        val list = if (listIndex < 0) verticalScrollables().onLast() else verticalScrollables()[listIndex]
        list.performScrollToNode(hasText(text, substring = true))
    }

    private fun scrollToTag(tag: String, listIndex: Int = -1) {
        val list = if (listIndex < 0) verticalScrollables().onLast() else verticalScrollables()[listIndex]
        list.performScrollToNode(hasTestTag(tag))
    }

    @Test
    fun offlineListSearchFilterDetailTabsStepsAndCopyWork() {
        val loaded = loadCatalog()
        val uiState = mutableStateOf(
            VehicleLibraryUiState(
                loading = false,
                profiles = loaded.profiles,
                availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                filteredProfiles = loaded.profiles,
                guides = loaded.guides,
                selectedProfileId = "CA-0001",
            ),
        )
        var connectClicks = 0
        var diagClicks = 0

        fun updateState(transform: (VehicleLibraryUiState) -> VehicleLibraryUiState) {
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

        val narrowOpen = mutableStateOf(false)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f)) {
                        AdbManagerTheme {
                            Box(Modifier.requiredSize(360.dp, 640.dp)) {
                                VehicleLibraryContent(
                                    uiState = uiState.value,
                                    narrowDetailOpen = narrowOpen.value,
                                    onNarrowDetailOpenChange = { narrowOpen.value = it },
                                    onQueryChanged = { q -> updateState { it.copy(query = q) } },
                                    onBrandSelectionChanged = { b -> updateState { it.copy(brandSelection = b) } },
                                    onStatusFilterChanged = { s -> updateState { it.copy(statusFilter = s) } },
                                    onFavoritesOnlyChanged = { f -> updateState { it.copy(favoritesOnly = f) } },
                                    onClearFilters = {
                                        updateState {
                                            it.copy(
                                                query = "",
                                                brandSelection = VehicleBrandSelection.All,
                                                statusFilter = VehicleStatusFilter.ALL,
                                                favoritesOnly = false,
                                            )
                                        }
                                    },
                                    onSelectProfile = { id ->
                                        updateState {
                                            it.copy(
                                                selectedProfileId = id,
                                                selectedDetailTab = 0,
                                                localState = VehicleLibraryStateCodec.recordView(it.localState, id, 100L),
                                            )
                                        }
                                    },
                                    onDetailTabSelected = { tab -> updateState { it.copy(selectedDetailTab = tab) } },
                                    onToggleFavorite = { id ->
                                        updateState {
                                            it.copy(localState = VehicleLibraryStateCodec.toggleFavorite(it.localState, id))
                                        }
                                    },
                                    onGoConnectClick = { _, _ -> connectClicks++ },
                                    onToggleStep = { p, stepId ->
                                        updateState {
                                            it.copy(
                                                localState = VehicleLibraryStateCodec.toggleStepChecked(
                                                    it.localState,
                                                    p,
                                                    stepId,
                                                ),
                                            )
                                        }
                                    },
                                    onSelectBranch = { pid, gid, bid ->
                                        updateState {
                                            it.copy(
                                                localState = VehicleLibraryStateCodec.selectBranch(it.localState, pid, gid, bid),
                                            )
                                        }
                                    },
                                    onMarkStepsReviewed = { p ->
                                        updateState {
                                            it.copy(localState = VehicleLibraryStateCodec.acknowledgeReviewed(it.localState, p))
                                        }
                                    },
                                    onResetSteps = { p ->
                                        updateState {
                                            it.copy(
                                                localState = VehicleLibraryStateCodec.resetStepChecks(
                                                    it.localState,
                                                    p.id,
                                                    p.contentVersion,
                                                ),
                                            )
                                        }
                                    },
                                    onAddFieldRecord = { id, cap, status, tool, note ->
                                        updateState {
                                            it.copy(
                                                localState = VehicleLibraryStateCodec.addFieldRecord(
                                                    it.localState,
                                                    id,
                                                    cap,
                                                    status,
                                                    tool,
                                                    note,
                                                    200L,
                                                ),
                                            )
                                        }
                                    },
                                    onDeleteFieldRecord = {},
                                    onOpenDiagnosticsClick = { diagClicks++ },
                                )
                            }
                        }
                    }
                }
            }

            // VT01: Offline built-in profiles (including H6, X5 PLUS, Geely, Chery) visible without ADB/network
            // On compact 360x640 @ 1.3x, first profile CA-0001 must be immediately visible above the fold!
            compose.onNodeWithTag("vl_profile_CA-0001").assertIsDisplayed()
            scrollToTag("vl_profile_CA-0002")
            compose.onNodeWithTag("vl_profile_CA-0002").assertIsDisplayed()

            // Expand collapsible filters panel, then select Geely brand
            scrollToTag("vl_filter_toggle")
            compose.onNodeWithTag("vl_filter_toggle").performClick()
            scrollToTag("vl_brand_吉利")
            compose.onNodeWithTag("vl_brand_吉利").performClick()
            scrollToTag("vl_profile_CA-0003")
            compose.onNodeWithTag("vl_profile_CA-0003").assertIsDisplayed()
            compose.onNodeWithTag("vl_profile_CA-0001").assertDoesNotExist()

            // VT03: Unlisted brand shows honest empty state + generic help & clears
            scrollToTag("vl_brand_other")
            compose.onNodeWithTag("vl_brand_other").performClick()
            scrollToText(appString(R.string.vl_empty_title))
            compose.onNodeWithText(appString(R.string.vl_empty_title)).assertIsDisplayed()
            scrollToTag("vl_unknown_help_card")
            compose.onNodeWithTag("vl_unknown_help_card").assertIsDisplayed()
            scrollToTag("vl_filter_clear")
            compose.onNodeWithTag("vl_filter_clear").performClick()
            scrollToTag("vl_profile_CA-0001")
            compose.onNodeWithTag("vl_profile_CA-0001").assertIsDisplayed()

            // VT02: Search by keyword
            scrollToTag("vl_search_input")
            compose.onNodeWithTag("vl_search_input").performTextReplacement("OnStyle")
            scrollToTag("vl_profile_CA-0002")
            compose.onNodeWithTag("vl_profile_CA-0002").assertIsDisplayed()
            compose.onNodeWithTag("vl_profile_CA-0001").assertDoesNotExist()
            scrollToTag("vl_search_input")
            compose.onNodeWithContentDescription(appString(R.string.vl_clear_search)).performClick()

            // VT05/VT06/VT10/VT11: Open H6 detail, copy public info via header more menu, click go-connect, toggle step by stable ID & confirm reset, copy cmd
            scrollToTag("vl_profile_CA-0001")
            compose.onNodeWithTag("vl_profile_CA-0001").performClick()
            val clipboard = AppServices.context.getSystemService(ClipboardManager::class.java)

            compose.onNodeWithTag("vl_more_menu_btn").performClick()
            compose.onNodeWithTag("vl_copy_info_btn").performClick()
            compose.waitUntil(5_000) {
                clipboard.primaryClip?.getItemAt(0)?.text?.toString()?.contains("android=8.1.0") == true
            }
            val copied = clipboard.primaryClip!!.getItemAt(0).text.toString()
            assertFalse(copied.contains("VIN", ignoreCase = true))

            compose.onNodeWithTag("vl_go_connect_btn").assertIsDisplayed().performClick()
            assertEquals(1, connectClicks)

            // Toggle step by stable step ID & reset via more menu secondary confirmation
            scrollToTag("vl_step_toggle_ca0001-step-1")
            compose.onNodeWithTag("vl_step_toggle_ca0001-step-1").performClick()
            compose.runOnIdle {
                assertEquals(setOf("ca0001-step-1"), uiState.value.localState.stepProgress["CA-0001"]?.checkedStepIds)
            }
            compose.onNodeWithTag("vl_more_menu_btn").performClick()
            compose.onNodeWithTag("vl_steps_reset").performClick()
            compose.onNodeWithTag("vl_reset_confirm_btn").performClick()
            compose.runOnIdle {
                assertTrue(uiState.value.localState.stepProgress["CA-0001"]?.checkedStepIds.isNullOrEmpty())
            }

            // Persistent recovery card visible
            scrollToTag("vl_recovery_card")
            compose.onNodeWithTag("vl_recovery_card").assertIsDisplayed()

            // Expand read-only commands and copy allowlisted command (copy only, never execute)
            scrollToTag("vl_readonly_cmds_card")
            compose.onNodeWithTag("vl_readonly_cmds_card").performClick()
            scrollToText("getprop ro.product.manufacturer")
            compose.onAllNodes(hasText(appString(R.string.vl_copy_cmd_btn))).onFirst().performClick()
            compose.waitUntil(5_000) {
                clipboard.primaryClip?.getItemAt(0)?.text?.toString() == "getprop ro.product.manufacturer"
            }

            // Switch to Tech archive tab via stable testTag
            compose.onNodeWithTag("vl_tab_guide").performClick()
            scrollToText(appString(R.string.vl_sources_title))
            compose.onNodeWithText(appString(R.string.vl_sources_title)).assertIsDisplayed()

            // Switch to Troubleshooting tab and verify log entry callback
            compose.onNodeWithTag("vl_tab_troubleshoot").performClick()
            scrollToTag("vl_troubleshoot_charge_only")
            compose.onNodeWithTag("vl_troubleshoot_charge_only").assertIsDisplayed()
            scrollToTag("vl_troubleshoot_logs_charge_only")
            compose.onNodeWithTag("vl_troubleshoot_logs_charge_only").performClick()
            compose.runOnIdle { assertEquals(1, diagClicks) }

            // Switch to Test records tab and verify built-in baseline
            compose.onNodeWithTag("vl_tab_records").performClick()
            scrollToText("USB ADB / 只读查询")
            compose.onNodeWithText("USB ADB / 只读查询").assertIsDisplayed()

            // Back to list via narrow detail back icon
            compose.onNodeWithTag("vl_narrow_back").performClick()
            scrollToTag("vl_profile_CA-0002")
            compose.onNodeWithTag("vl_profile_CA-0002").assertIsDisplayed()

            // VT08: Simulate exact match banner then clear on disconnect
            compose.runOnIdle {
                val matched = VehicleLibraryMatcher.match(
                    ConnectedDeviceIdentity(manufacturer = "Great_Wall", model = "Motors-CQ9056", device = "g6sa", sdk = 27),
                    loaded.profiles,
                )
                uiState.value = uiState.value.copy(deviceMatch = matched)
            }
            scrollToTag("vl_match_banner")
            compose.onNodeWithText(appString(R.string.vl_match_exact, "2021 款哈弗 H6 国潮版")).assertIsDisplayed()
            assertTrue(uiState.value.localState.recentViews.any { it.profileId == "CA-0001" })

            compose.runOnIdle {
                uiState.value = uiState.value.copy(deviceMatch = VehicleLibraryMatcher.match(null, loaded.profiles))
            }
            compose.onNodeWithTag("vl_match_banner").assertDoesNotExist()
        }
    }

    @Test
    fun sessionReadCardShowsPartialReadAndClearsOnDisconnect() {
        val loaded = loadCatalog()
        val h6 = loaded.profiles.first { it.id == "CA-0001" }
        val snap = VehicleSnapshot(
            manufacturer = "Great_Wall",
            model = "Motors-CQ9056",
            device = "g6sa",
            androidVersion = "8.1.0",
            sdk = 27,
            presentCores = 6,
            sessionId = 9L,
            errors = mapOf(VehicleQuery.POLICY_CONTROL to VehicleError.DENIED),
        )
        val initialRead = SessionReadResultEvaluator.evaluate(
            activeSessionId = 9L,
            isConnected = true,
            connectedDeviceLabel = "H6 USB",
            connectedIdentity = ConnectedDeviceIdentity(manufacturer = "Great_Wall", model = "Motors-CQ9056", device = "g6sa", sdk = 27),
            snapshot = snap,
            selectedProfile = h6,
            allProfiles = loaded.profiles,
        )
        val uiState = mutableStateOf(
            VehicleLibraryUiState(
                loading = false,
                profiles = loaded.profiles,
                availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                filteredProfiles = loaded.profiles,
                guides = loaded.guides,
                selectedProfileId = "CA-0001",
                sessionReadStatus = initialRead,
            ),
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AdbManagerTheme {
                        Box(Modifier.requiredSize(360.dp, 640.dp)) {
                            VehicleLibraryContent(
                                uiState = uiState.value,
                                narrowDetailOpen = true,
                                onQueryChanged = {},
                                onBrandSelectionChanged = {},
                                onStatusFilterChanged = {},
                                onFavoritesOnlyChanged = {},
                                onClearFilters = {},
                                onSelectProfile = {},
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

            scrollToTag("vl_session_read_card")
            compose.onNodeWithTag("vl_session_read_card").assertIsDisplayed()
            compose.onNodeWithText(appString(R.string.vl_session_succeeded_items)).assertIsDisplayed()
            compose.onNodeWithText(appString(R.string.vl_session_failed_items)).assertIsDisplayed()
            compose.onNodeWithText("DENIED").assertIsDisplayed()

            // Disconnect must immediately clear old read results
            compose.runOnIdle {
                uiState.value = uiState.value.copy(sessionReadStatus = CurrentSessionReadStatus.Disconnected)
            }
            compose.onNodeWithText(appString(R.string.vl_bottom_disconnected)).assertIsDisplayed()
            compose.onNodeWithText("DENIED").assertDoesNotExist()
        }
    }

    @Test
    fun sessionReadCardDistinguishesRefreshingAndRefreshFailureWithHistoricalLabel() {
        val loaded = loadCatalog()
        val h6 = loaded.profiles.first { it.id == "CA-0001" }
        val prevSnap = VehicleSnapshot(
            manufacturer = "Great_Wall",
            model = "Motors-CQ9056",
            device = "g6sa",
            androidVersion = "8.1.0",
            sdk = 27,
            capturedAtMillis = 1_700_000_000_000L,
            sessionId = 12L,
        )
        val refreshingStatus = SessionReadResultEvaluator.evaluate(
            activeSessionId = 12L,
            isConnected = true,
            connectedDeviceLabel = "H6 USB",
            connectedIdentity = null,
            snapshot = prevSnap,
            selectedProfile = h6,
            allProfiles = loaded.profiles,
            readState = VehicleReadState(
                sessionId = 12L,
                phase = VehicleReadPhase.REFRESHING,
                latestSnapshot = null,
                lastSuccessfulSnapshot = prevSnap,
                lastSuccessfulAtMillis = prevSnap.capturedAtMillis,
            ),
        )
        val failedStatus = SessionReadResultEvaluator.evaluate(
            activeSessionId = 12L,
            isConnected = true,
            connectedDeviceLabel = "H6 USB",
            connectedIdentity = null,
            snapshot = prevSnap,
            selectedProfile = h6,
            allProfiles = loaded.profiles,
            readState = VehicleReadState(
                sessionId = 12L,
                phase = VehicleReadPhase.FAILED,
                latestSnapshot = null,
                lastSuccessfulSnapshot = prevSnap,
                lastSuccessfulAtMillis = prevSnap.capturedAtMillis,
                failedAtMillis = 1_700_000_005_000L,
                failureReason = "读取发生异常",
            ),
        )
        val uiState = mutableStateOf(
            VehicleLibraryUiState(
                loading = false,
                profiles = loaded.profiles,
                availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                filteredProfiles = loaded.profiles,
                guides = loaded.guides,
                selectedProfileId = "CA-0001",
                sessionReadStatus = refreshingStatus,
            ),
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AdbManagerTheme {
                        Box(Modifier.requiredSize(360.dp, 640.dp)) {
                            VehicleLibraryContent(
                                uiState = uiState.value,
                                narrowDetailOpen = true,
                                onQueryChanged = {},
                                onBrandSelectionChanged = {},
                                onStatusFilterChanged = {},
                                onFavoritesOnlyChanged = {},
                                onClearFilters = {},
                                onSelectProfile = {},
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

            scrollToTag("vl_session_read_card")
            compose.onNodeWithText(appString(R.string.vl_session_badge_refreshing)).assertIsDisplayed()

            compose.runOnIdle {
                uiState.value = uiState.value.copy(sessionReadStatus = failedStatus)
            }
            compose.onNodeWithText(appString(R.string.vl_session_badge_refresh_failed)).assertIsDisplayed()
            compose.onNodeWithText(appString(R.string.vl_open_redacted_logs)).assertIsDisplayed()
        }
    }

    @Test
    fun wideTabletTwoPaneRendersAtLargeFontScale() {
        val loaded = loadCatalog()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f)) {
                        AdbManagerTheme(darkTheme = true) {
                            Box(Modifier.requiredSize(840.dp, 560.dp)) {
                                VehicleLibraryContent(
                                    uiState = VehicleLibraryUiState(
                                        loading = false,
                                        profiles = loaded.profiles,
                                        availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                                        filteredProfiles = loaded.profiles,
                                        guides = loaded.guides,
                                        selectedProfileId = "CA-0002",
                                        localState = VehicleLibraryLocalState(favoriteIds = setOf("CA-0002")),
                                    ),
                                    onQueryChanged = {},
                                    onBrandSelectionChanged = {},
                                    onStatusFilterChanged = {},
                                    onFavoritesOnlyChanged = {},
                                    onClearFilters = {},
                                    onSelectProfile = {},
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
            compose.onNodeWithText(appString(R.string.vl_title)).assertIsDisplayed()
            val detailBounds = compose.onNodeWithTag("vl_detail_pane").assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            scrollToTag("vl_profile_CA-0001", listIndex = 0)
            val listBounds = compose.onNodeWithTag("vl_profile_CA-0001").assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            assertTrue("Expected right detail pane to sit right of left list pane", detailBounds.left >= listBounds.right)

            compose.onNodeWithTag("vl_tab_quick").assertIsDisplayed()
        }
    }

    @Test
    fun realMainActivityGoConnectPreservesGuideAndReturns() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        ParcelFileDescriptor.AutoCloseInputStream(
            automation.executeShellCommand("am start -f 0x10008000 -n $mainActivityComponent"),
        ).use { it.readBytes() }
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("home_screen_root")).fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithContentDescription(appString(R.string.nav_vehicle_library)).performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("vl_profile_CA-0001")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(appString(R.string.vl_title)).assertIsDisplayed()
        compose.onNodeWithTag("vl_profile_CA-0001").performClick()

        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("vl_detail_pane")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("vl_go_connect_btn").assertIsDisplayed().performClick()

        // Home screen shows return banner and returns right back to CA-0001 detail
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("home_return_vehicle_banner")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("home_return_vehicle_btn").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("vl_detail_pane")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("vl_detail_pane").assertIsDisplayed()
    }
}
