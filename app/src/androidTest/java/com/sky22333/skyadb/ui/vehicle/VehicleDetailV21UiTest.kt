package com.sky22333.skyadb.ui.vehicle

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import com.sky22333.skyadb.vehicle.VehicleReadPhase
import com.sky22333.skyadb.vehicle.VehicleReadState
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import com.sky22333.skyadb.vehicle.library.CapabilityStatus
import com.sky22333.skyadb.vehicle.library.SessionReadResultEvaluator
import com.sky22333.skyadb.vehicle.library.VehicleLibraryFilterEngine
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLocalState
import com.sky22333.skyadb.vehicle.library.VehicleLibraryStateCodec
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VehicleDetailV21UiTest {
    @get:Rule val compose = createEmptyComposeRule()

    private fun loadCatalog() = runBlocking { AppServices.vehicleLibraryRepository.reload() }

    private fun scrollDetailToTag(tag: String) {
        compose.onAllNodes(
            hasScrollToIndexAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange),
        ).onLast().performScrollToNode(hasTestTag(tag))
    }

    private fun scrollDetailToText(text: String) {
        compose.onAllNodes(
            hasScrollToIndexAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange),
        ).onLast().performScrollToNode(hasText(text, substring = true))
    }

    @Test
    fun ca0001FirstScreenSingleTitleCompactGuideAndExpandDoesNotCheck() {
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

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1f)) {
                        AdbManagerTheme {
                            Box(Modifier.requiredSize(390.dp, 844.dp)) {
                                VehicleLibraryContent(
                                    uiState = uiState.value,
                                    narrowDetailOpen = true,
                                    onQueryChanged = {},
                                    onBrandSelectionChanged = {},
                                    onStatusFilterChanged = {},
                                    onFavoritesOnlyChanged = {},
                                    onClearFilters = {},
                                    onSelectProfile = {},
                                    onDetailTabSelected = { t -> uiState.value = uiState.value.copy(selectedDetailTab = t) },
                                    onToggleFavorite = {},
                                    onGoConnectClick = { _, _ -> },
                                    onToggleStep = { p, sid ->
                                        uiState.value = uiState.value.copy(
                                            localState = VehicleLibraryStateCodec.toggleStepChecked(
                                                uiState.value.localState,
                                                p,
                                                sid,
                                            ),
                                        )
                                    },
                                    onSelectBranch = { pid, gid, bid ->
                                        uiState.value = uiState.value.copy(
                                            localState = VehicleLibraryStateCodec.selectBranch(
                                                uiState.value.localState,
                                                pid,
                                                gid,
                                                bid,
                                            ),
                                        )
                                    },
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

            // Title appears strictly ONCE across the entire first screen (including inside step text) and no duplicate actor prefix
            compose.onAllNodesWithText("2021 款哈弗 H6 国潮版", substring = true).assertCountEquals(1)
            compose.onAllNodesWithText("车机 · 车机", substring = true).assertCountEquals(0)
            // First screen immediately shows access badge, progress 0/7, Stage 1 step, and pinned CTA
            compose.onNodeWithTag("vl_access_evidence_strip").assertIsDisplayed()
            compose.onNodeWithTag("vl_progress_counter").assertIsDisplayed()
            compose.onNodeWithTag("vl_step_ca0001-step-1").assertIsDisplayed()
            compose.onNodeWithTag("vl_step_toggle_ca0001-step-1").assertIsDisplayed()
            compose.onNodeWithTag("vl_go_connect_btn").assertIsDisplayed()

            // Expanding Stage 2 MUST NOT auto-check Step 1, and applicability scope warning remains visible
            scrollDetailToTag("vl_stage_prepare_gear")
            compose.onNodeWithTag("vl_stage_prepare_gear").performClick()
            scrollDetailToTag("vl_step_ca0001-step-2-host")
            compose.onNodeWithTag("vl_step_ca0001-step-2-host").assertIsDisplayed()
            scrollDetailToTag("vl_scope_warning")
            compose.onNodeWithTag("vl_scope_warning").assertIsDisplayed()
            compose.runOnIdle {
                assertTrue(uiState.value.localState.stepProgress["CA-0001"]?.checkedStepIds.isNullOrEmpty())
            }
        }
    }

    @Test
    fun branchSwitchResetCancelFavoriteArchiveDedupAndRecordsAddDeleteWork() {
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

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AdbManagerTheme {
                        Box(Modifier.requiredSize(390.dp, 844.dp)) {
                            VehicleLibraryContent(
                                uiState = uiState.value,
                                narrowDetailOpen = true,
                                onQueryChanged = {},
                                onBrandSelectionChanged = {},
                                onStatusFilterChanged = {},
                                onFavoritesOnlyChanged = {},
                                onClearFilters = {},
                                onSelectProfile = {},
                                onDetailTabSelected = { t -> uiState.value = uiState.value.copy(selectedDetailTab = t) },
                                onToggleFavorite = { id ->
                                    uiState.value = uiState.value.copy(
                                        localState = VehicleLibraryStateCodec.toggleFavorite(uiState.value.localState, id),
                                    )
                                },
                                onGoConnectClick = { _, _ -> },
                                onToggleStep = { p, sid ->
                                    uiState.value = uiState.value.copy(
                                        localState = VehicleLibraryStateCodec.toggleStepChecked(
                                            uiState.value.localState,
                                            p,
                                            sid,
                                        ),
                                    )
                                },
                                onSelectBranch = { pid, gid, bid ->
                                    uiState.value = uiState.value.copy(
                                        localState = VehicleLibraryStateCodec.selectBranch(
                                            uiState.value.localState,
                                            pid,
                                            gid,
                                            bid,
                                        ),
                                    )
                                },
                                onMarkStepsReviewed = {},
                                onResetSteps = { p ->
                                    uiState.value = uiState.value.copy(
                                        localState = VehicleLibraryStateCodec.resetStepChecks(
                                            uiState.value.localState,
                                            p.id,
                                            p.contentVersion,
                                        ),
                                    )
                                },
                                onAddFieldRecord = { id, cap, status, tool, note ->
                                    uiState.value = uiState.value.copy(
                                        localState = VehicleLibraryStateCodec.addFieldRecord(
                                            uiState.value.localState,
                                            id,
                                            cap,
                                            status,
                                            tool,
                                            note,
                                            1000L,
                                            recordId = "rec-1",
                                        ),
                                    )
                                },
                                onDeleteFieldRecord = { rid ->
                                    uiState.value = uiState.value.copy(
                                        localState = VehicleLibraryStateCodec.deleteFieldRecord(
                                            uiState.value.localState,
                                            rid,
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // Toggle favorite
            compose.onNodeWithTag("vl_favorite_btn").performClick()
            compose.runOnIdle { assertTrue("CA-0001" in uiState.value.localState.favoriteIds) }

            // Expand Stage 3 & switch branch to stock_authorized
            scrollDetailToTag("vl_stage_choose_entry")
            compose.onNodeWithTag("vl_stage_choose_entry").performClick()
            scrollDetailToTag("vl_branch_stock_authorized")
            compose.onNodeWithTag("vl_branch_stock_authorized").assertIsDisplayed().performClick()
            scrollDetailToTag("vl_step_ca0001-step-3-stock")
            compose.onNodeWithTag("vl_step_ca0001-step-3-stock").assertIsDisplayed()

            // Check step 3 stock -> then test Reset Cancel (keeps check!) -> then Reset Confirm (clears check, keeps favorite!)
            scrollDetailToTag("vl_step_toggle_ca0001-step-3-stock")
            compose.onNodeWithTag("vl_step_toggle_ca0001-step-3-stock").performClick()
            compose.runOnIdle {
                assertTrue("ca0001-step-3-stock" in uiState.value.localState.stepProgress["CA-0001"]?.checkedStepIds.orEmpty())
            }
            compose.onNodeWithTag("vl_more_menu_btn").performClick()
            compose.onNodeWithTag("vl_steps_reset").performClick()
            compose.onNodeWithTag("vl_reset_cancel_btn").performClick()
            compose.runOnIdle {
                assertTrue("Cancel must keep progress", "ca0001-step-3-stock" in uiState.value.localState.stepProgress["CA-0001"]?.checkedStepIds.orEmpty())
            }
            compose.onNodeWithTag("vl_more_menu_btn").performClick()
            compose.onNodeWithTag("vl_steps_reset").performClick()
            compose.onNodeWithTag("vl_reset_confirm_btn").performClick()
            compose.runOnIdle {
                assertTrue(uiState.value.localState.stepProgress["CA-0001"]?.checkedStepIds.isNullOrEmpty())
                assertTrue("Reset must keep favorite", "CA-0001" in uiState.value.localState.favoriteIds)
            }

            // Tech Archive tab: profile ID shown and Device ID appears strictly once
            compose.onNodeWithTag("vl_tab_guide").performClick()
            compose.onNodeWithText("CA-0001").assertIsDisplayed()
            scrollDetailToText("Great_Wall / Motors-CQ9056 / g6sa")
            compose.onAllNodesWithText("Great_Wall / Motors-CQ9056 / g6sa").assertCountEquals(1)

            // Field Records tab: add & delete local record
            compose.onNodeWithTag("vl_tab_records").performClick()
            scrollDetailToTag("vl_add_record_btn")
            compose.onNodeWithTag("vl_add_record_btn").performClick()
            compose.onNodeWithTag("vl_record_capability_input").performTextReplacement("USB 只读复验")
            compose.onNodeWithTag("vl_record_save_btn").assertIsDisplayed().performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasTestTag("vl_add_record_dialog")).fetchSemanticsNodes().isEmpty()
            }
            scrollDetailToTag("vl_local_record_rec-1")
            compose.onNodeWithTag("vl_local_record_rec-1").assertIsDisplayed()
            compose.onNodeWithTag("vl_delete_record_rec-1").performClick()
            compose.onNodeWithTag("vl_local_record_rec-1").assertDoesNotExist()
        }
    }

    @Test
    fun restrictedCa0010AndIncompleteCa0005AvoidFalseConnectClaims() {
        val loaded = loadCatalog()
        val uiState = mutableStateOf(
            VehicleLibraryUiState(
                loading = false,
                profiles = loaded.profiles,
                availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                filteredProfiles = loaded.profiles,
                guides = loaded.guides,
                selectedProfileId = "CA-0010",
            ),
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AdbManagerTheme {
                        Box(Modifier.requiredSize(390.dp, 844.dp)) {
                            VehicleLibraryContent(
                                uiState = uiState.value,
                                narrowDetailOpen = true,
                                onQueryChanged = {},
                                onBrandSelectionChanged = {},
                                onStatusFilterChanged = {},
                                onFavoritesOnlyChanged = {},
                                onClearFilters = {},
                                onSelectProfile = {},
                                onDetailTabSelected = { t -> uiState.value = uiState.value.copy(selectedDetailTab = t) },
                                onToggleFavorite = {},
                                onGoConnectClick = { _, _ -> },
                                onToggleStep = { _, _ -> },
                                onSelectBranch = { pid, gid, bid ->
                                    uiState.value = uiState.value.copy(
                                        localState = VehicleLibraryStateCodec.selectBranch(
                                            uiState.value.localState,
                                            pid,
                                            gid,
                                            bid,
                                        ),
                                    )
                                },
                                onMarkStepsReviewed = {},
                                onResetSteps = {},
                                onAddFieldRecord = { _, _, _, _, _ -> },
                                onDeleteFieldRecord = {},
                            )
                        }
                    }
                }
            }

            // Switch CA-0010 to Aptiv 403A restricted branch
            scrollDetailToTag("vl_stage_choose_entry")
            compose.onNodeWithTag("vl_stage_choose_entry").performClick()
            scrollDetailToTag("vl_branch_aptiv_403a")
            compose.onNodeWithTag("vl_branch_aptiv_403a").performClick()
            scrollDetailToTag("vl_restricted_branch_notice")
            compose.onNodeWithTag("vl_restricted_branch_notice").assertIsDisplayed()
            compose.onNodeWithTag("vl_restricted_cta_btn").assertIsDisplayed()
            compose.onNodeWithTag("vl_go_connect_btn").assertDoesNotExist()

            // Switch to CA-0005 incomplete profile -> only 2 stages, incomplete CTA
            compose.runOnIdle {
                uiState.value = uiState.value.copy(selectedProfileId = "CA-0005", selectedDetailTab = 0)
            }
            scrollDetailToTag("vl_stage_verify_version")
            compose.onNodeWithTag("vl_stage_verify_version").assertIsDisplayed()
            scrollDetailToTag("vl_stage_prepare_gear")
            compose.onNodeWithTag("vl_stage_prepare_gear").assertIsDisplayed()
            compose.onNodeWithTag("vl_stage_choose_entry").assertDoesNotExist()
            compose.onNodeWithTag("vl_stage_connect_and_verify").assertDoesNotExist()
            compose.onNodeWithTag("vl_incomplete_cta_btn").assertIsDisplayed()
        }
    }

    @Test
    fun shortLandscapeSmallScreenLargeFontAndBreakpointNarrowingWork() {
        val loaded = loadCatalog()
        val viewport = mutableStateOf(Pair(640.dp, 320.dp))
        val fontScale = mutableStateOf(1f)
        val narrowOpen = mutableStateOf(true)
        var connectClicks = 0

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = fontScale.value)) {
                        AdbManagerTheme {
                            Box(Modifier.requiredSize(viewport.value.first, viewport.value.second)) {
                                VehicleLibraryContent(
                                    uiState = VehicleLibraryUiState(
                                        loading = false,
                                        profiles = loaded.profiles,
                                        availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                                        filteredProfiles = loaded.profiles,
                                        guides = loaded.guides,
                                        selectedProfileId = "CA-0001",
                                    ),
                                    narrowDetailOpen = narrowOpen.value,
                                    onNarrowDetailOpenChange = { narrowOpen.value = it },
                                    onQueryChanged = {},
                                    onBrandSelectionChanged = {},
                                    onStatusFilterChanged = {},
                                    onFavoritesOnlyChanged = {},
                                    onClearFilters = {},
                                    onSelectProfile = {},
                                    onToggleFavorite = {},
                                    onGoConnectClick = { _, _ -> connectClicks++ },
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

            // 640x320 short landscape: inline bottom CTA reachable by scrolling and clickable
            scrollDetailToTag("vl_go_connect_btn")
            compose.onNodeWithTag("vl_go_connect_btn").assertIsDisplayed().performClick()
            assertEquals(1, connectClicks)

            // 750x360 short landscape: still scrollable & CTA clickable
            compose.runOnIdle { viewport.value = Pair(750.dp, 360.dp) }
            scrollDetailToTag("vl_go_connect_btn")
            compose.onNodeWithTag("vl_go_connect_btn").assertIsDisplayed().performClick()
            assertEquals(2, connectClicks)

            // 320x640 @ 1.3x font scale: Step 1 & all 4 tabs reachable
            compose.runOnIdle {
                viewport.value = Pair(320.dp, 640.dp)
                fontScale.value = 1.3f
            }
            compose.onNodeWithTag("vl_tab_quick").assertIsDisplayed()
            compose.onNodeWithTag("vl_tab_records").performScrollTo().assertIsDisplayed()

            // Wide tablet with narrowOpen=false -> shrinking to narrow keeps user on list (does NOT force detail)
            compose.runOnIdle {
                fontScale.value = 1f
                narrowOpen.value = false
                viewport.value = Pair(900.dp, 600.dp)
            }
            compose.onNodeWithTag("vl_list_pane").assertIsDisplayed()
            compose.onNodeWithTag("vl_detail_pane").assertIsDisplayed()

            compose.runOnIdle { viewport.value = Pair(390.dp, 700.dp) }
            compose.onNodeWithTag("vl_list_pane").assertIsDisplayed()
            compose.onNodeWithTag("vl_detail_pane").assertDoesNotExist()
        }
    }

    @Test
    fun realMainActivityGoConnectFromStage4Step5RestoresVisibleStepAboveDockOnReturn() {
        runBlocking {
            AppServices.vehicleLibraryRepository.localStore.selectBranch("CA-0001", "entry_path", "dudu_installed")
        }
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        ParcelFileDescriptor.AutoCloseInputStream(
            automation.executeShellCommand("am start -f 0x10008000 -n $mainActivityComponent"),
        ).use { it.readBytes() }
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("home_screen_root")).fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithContentDescription(appString(R.string.nav_vehicle_library)).performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("vl_profile_CA-0001")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("vl_profile_CA-0001").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("vl_detail_pane")).fetchSemanticsNodes().isNotEmpty()
        }

        // Open Stage 4 Step 5 before navigating to connect -> Home -> Return to Guide must restore Step 5
        // directly into the visible viewport WITHOUT manual scrolling and NOT covered by the bottom dock!
        scrollDetailToTag("vl_stage_connect_and_verify")
        compose.onNodeWithTag("vl_stage_connect_and_verify").performClick()
        scrollDetailToTag("vl_step_ca0001-step-5-connect")
        compose.onNodeWithTag("vl_step_ca0001-step-5-connect").assertIsDisplayed()
        compose.onNodeWithTag("vl_go_connect_btn").performClick()

        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("home_return_vehicle_btn")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("home_return_vehicle_btn").performClick()

        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("vl_step_ca0001-step-5-connect")).fetchSemanticsNodes().isNotEmpty()
        }

        // MUST assert visibility & non-overlap BEFORE any manual scroll!
        val stepBounds = compose.onNodeWithTag("vl_step_ca0001-step-5-connect").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val actionBounds = compose.onNodeWithTag("vl_step_action_ca0001-step-5-connect").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val toggleBounds = compose.onNodeWithTag("vl_step_toggle_ca0001-step-5-connect").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val dockBounds = compose.onNodeWithTag("vl_go_connect_btn").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Step 5 core action bottom (${actionBounds.bottom}) must sit above bottom dock top (${dockBounds.top})",
            actionBounds.bottom <= dockBounds.top,
        )
        assertTrue(
            "Step 5 check button bottom (${toggleBounds.bottom}) must sit above bottom dock top (${dockBounds.top})",
            toggleBounds.bottom <= dockBounds.top,
        )
        assertTrue(
            "Step 5 container should be visible inside viewport (${stepBounds.top}..${stepBounds.bottom})",
            stepBounds.top >= 0f && actionBounds.top >= 0f,
        )

        // Return anchor must be consumed strictly once: switching to Stage 1 stays on Stage 1.
        scrollDetailToTag("vl_stage_verify_version")
        compose.onNodeWithTag("vl_stage_verify_version").performClick()
        compose.onNodeWithTag("vl_step_ca0001-step-1").assertIsDisplayed()
    }

    @Test
    fun restrictedAptiv403aHidesConflictingUsbPromptScrollsWirelessAndRestoresAdayo100a() {
        val loaded = loadCatalog()
        val uiState = mutableStateOf(
            VehicleLibraryUiState(
                loading = false,
                profiles = loaded.profiles,
                availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                filteredProfiles = loaded.profiles,
                guides = loaded.guides,
                selectedProfileId = "CA-0010",
            ),
        )
        var connectClicks = 0

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1f)) {
                        AdbManagerTheme {
                            Box(Modifier.requiredSize(390.dp, 844.dp)) {
                                VehicleLibraryContent(
                                    uiState = uiState.value,
                                    narrowDetailOpen = true,
                                    onQueryChanged = {},
                                    onBrandSelectionChanged = {},
                                    onStatusFilterChanged = {},
                                    onFavoritesOnlyChanged = {},
                                    onClearFilters = {},
                                    onSelectProfile = {},
                                    onDetailTabSelected = { t -> uiState.value = uiState.value.copy(selectedDetailTab = t) },
                                    onToggleFavorite = {},
                                    onGoConnectClick = { _, _ -> connectClicks++ },
                                    onToggleStep = { p, sid ->
                                        uiState.value = uiState.value.copy(
                                            localState = VehicleLibraryStateCodec.toggleStepChecked(
                                                uiState.value.localState,
                                                p,
                                                sid,
                                            ),
                                        )
                                    },
                                    onSelectBranch = { pid, gid, bid ->
                                        uiState.value = uiState.value.copy(
                                            localState = VehicleLibraryStateCodec.selectBranch(
                                                uiState.value.localState,
                                                pid,
                                                gid,
                                                bid,
                                            ),
                                        )
                                    },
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

            // First check a step on Adayo 100A so we can verify progress survives round-trip to 403A and back
            scrollDetailToTag("vl_stage_choose_entry")
            compose.onNodeWithTag("vl_stage_choose_entry").performClick()
            scrollDetailToTag("vl_step_toggle_ca0010-step-3-adayo")
            compose.onNodeWithTag("vl_step_toggle_ca0010-step-3-adayo").performClick()
            compose.runOnIdle {
                assertTrue("ca0010-step-3-adayo" in uiState.value.localState.stepProgress["CA-0010"]?.checkedStepIds.orEmpty())
            }

            // Switch to Aptiv 403A restricted branch, then expand Stage 4 (Step 5)
            scrollDetailToTag("vl_branch_aptiv_403a")
            compose.onNodeWithTag("vl_branch_aptiv_403a").performClick()
            scrollDetailToTag("vl_stage_connect_and_verify")
            compose.onNodeWithTag("vl_stage_connect_and_verify").performClick()
            scrollDetailToTag("vl_step_ca0010-step-5-connect")
            compose.onNodeWithTag("vl_step_ca0010-step-5-connect").assertIsDisplayed()

            // Restricted Stage 4 Step 5 must NOT show conflicting "前往连接车机" USB connect instruction or auto-check
            compose.onAllNodesWithText("点击下方「前往连接车机」", substring = true).assertCountEquals(0)
            compose.onNodeWithTag("vl_go_connect_btn").assertDoesNotExist()
            compose.runOnIdle {
                assertFalse("ca0010-step-5-connect" in uiState.value.localState.stepProgress["CA-0010"]?.checkedStepIds.orEmpty())
            }

            // Tap bottom "查看无线说明与排障" -> MUST immediately scroll wireless title & body into viewport WITHOUT manual scroll!
            val dockTop = compose.onNodeWithTag("vl_restricted_cta_btn").assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot.top
            compose.onNodeWithTag("vl_restricted_cta_btn").performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasTestTag("vl_wireless_branch_card")).fetchSemanticsNodes().isNotEmpty()
            }
            val wirelessBounds = compose.onNodeWithTag("vl_wireless_branch_card").assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            val wirelessBodyBounds = compose.onNodeWithText("如车机界面提供无线配对", substring = true).assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Wireless card top (${wirelessBounds.top}) and body (${wirelessBodyBounds.top}) must be visible above dock ($dockTop)",
                wirelessBounds.top < dockTop && wirelessBodyBounds.top < dockTop,
            )

            // Scroll back up to Stage 3 while wireless is ALREADY expanded, then tap CTA again -> MUST scroll back to wireless!
            scrollDetailToTag("vl_stage_choose_entry")
            compose.onNodeWithTag("vl_restricted_cta_btn").performClick()
            compose.waitUntil(5_000) {
                val nodes = compose.onAllNodes(hasTestTag("vl_wireless_branch_card")).fetchSemanticsNodes()
                nodes.isNotEmpty() && nodes.first().boundsInRoot.top < dockTop
            }
            compose.onNodeWithText("如车机界面提供无线配对", substring = true).assertIsDisplayed()
            assertEquals("Restricted branch flow must never trigger connect calls", 0, connectClicks)

            // Switch back to Adayo 100A -> restores USB instructions, go-connect CTA, and original checked progress
            scrollDetailToTag("vl_stage_choose_entry")
            compose.onNodeWithTag("vl_stage_choose_entry").performClick()
            scrollDetailToTag("vl_branch_adayo_100a")
            compose.onNodeWithTag("vl_branch_adayo_100a").performClick()
            compose.onNodeWithTag("vl_go_connect_btn").assertIsDisplayed()
            compose.runOnIdle {
                assertTrue("ca0010-step-3-adayo" in uiState.value.localState.stepProgress["CA-0010"]?.checkedStepIds.orEmpty())
            }
            scrollDetailToTag("vl_stage_connect_and_verify")
            compose.onNodeWithTag("vl_stage_connect_and_verify").performClick()
            scrollDetailToTag("vl_step_ca0010-step-5-connect")
            compose.onNodeWithText("接入已用 U 盘确认的车机数据 USB 口", substring = true).assertIsDisplayed()
        }
    }

    @Test
    fun restrictedAptiv403aStage2AndStage4ShowRawRefOnlyOnDemandAndZeroConnectCalls() {
        val loaded = loadCatalog()
        val uiState = mutableStateOf(
            VehicleLibraryUiState(
                loading = false,
                profiles = loaded.profiles,
                availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                filteredProfiles = loaded.profiles,
                guides = loaded.guides,
                selectedProfileId = "CA-0010",
                localState = VehicleLibraryStateCodec.selectBranch(
                    VehicleLibraryLocalState(),
                    "CA-0010",
                    "vendor_unit",
                    "aptiv_403a",
                ),
            ),
        )
        var connectClicks = 0

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1f)) {
                        AdbManagerTheme {
                            Box(Modifier.requiredSize(390.dp, 844.dp)) {
                                VehicleLibraryContent(
                                    uiState = uiState.value,
                                    narrowDetailOpen = true,
                                    onQueryChanged = {},
                                    onBrandSelectionChanged = {},
                                    onStatusFilterChanged = {},
                                    onFavoritesOnlyChanged = {},
                                    onClearFilters = {},
                                    onSelectProfile = {},
                                    onDetailTabSelected = { t -> uiState.value = uiState.value.copy(selectedDetailTab = t) },
                                    onToggleFavorite = {},
                                    onGoConnectClick = { _, _ -> connectClicks++ },
                                    onToggleStep = { p, sid ->
                                        uiState.value = uiState.value.copy(
                                            localState = VehicleLibraryStateCodec.toggleStepChecked(
                                                uiState.value.localState,
                                                p,
                                                sid,
                                            ),
                                        )
                                    },
                                    onSelectBranch = { pid, gid, bid ->
                                        uiState.value = uiState.value.copy(
                                            localState = VehicleLibraryStateCodec.selectBranch(
                                                uiState.value.localState,
                                                pid,
                                                gid,
                                                bid,
                                            ),
                                        )
                                    },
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

            // Stage 2 under Aptiv 403A is restricted reference only (no USB prep recommendation, no auto-check)
            scrollDetailToTag("vl_stage_prepare_gear")
            compose.onNodeWithTag("vl_stage_prepare_gear").performClick()
            scrollDetailToTag("vl_step_ca0010-step-2-host")
            compose.onNodeWithText(appString(R.string.vl_step_restricted_guidance), substring = true).assertIsDisplayed()
            compose.onNodeWithTag("vl_go_connect_btn").assertDoesNotExist()

            // Stage 4 Step 5: expand raw reference material on demand -> shows applicability disclaimer & original text
            scrollDetailToTag("vl_stage_connect_and_verify")
            compose.onNodeWithTag("vl_stage_connect_and_verify").performClick()
            scrollDetailToTag("vl_step_detail_toggle_ca0010-step-5-connect")
            compose.onNodeWithTag("vl_step_detail_toggle_ca0010-step-5-connect").performClick()
            scrollDetailToText(appString(R.string.vl_step_restricted_raw_notice))
            compose.onNodeWithText(appString(R.string.vl_step_restricted_raw_notice), substring = true).assertIsDisplayed()
            compose.onNodeWithTag("vl_go_connect_btn").assertDoesNotExist()

            // Wireless remains reported/unverified, never promoted to CarADB verified
            compose.onNodeWithTag("vl_restricted_cta_btn").performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasTestTag("vl_wireless_branch_card")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(appString(R.string.vl_status_badge_reported)).assertIsDisplayed()
            compose.onAllNodesWithText(appString(R.string.vl_access_badge_usb_verified)).assertCountEquals(0)

            compose.runOnIdle {
                assertTrue(uiState.value.localState.stepProgress["CA-0010"]?.checkedStepIds.isNullOrEmpty())
                assertEquals(0, connectClicks)
            }
        }
    }

    @Test
    fun smallScreen320x640At13xShowsCoreActionAndVersionWithoutScroll() {
        val loaded = loadCatalog()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f)) {
                        AdbManagerTheme {
                            // 532dp height simulates inside MainActivity (640dp minus 60dp bottom nav & 48dp system nav)
                            Box(Modifier.requiredSize(320.dp, 532.dp)) {
                                VehicleLibraryContent(
                                    uiState = VehicleLibraryUiState(
                                        loading = false,
                                        profiles = loaded.profiles,
                                        availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                                        filteredProfiles = loaded.profiles,
                                        guides = loaded.guides,
                                        selectedProfileId = "CA-0001",
                                    ),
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
            }

            val paneBounds = compose.onNodeWithTag("vl_detail_pane").assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            // WITHOUT any scrolling: Step 1 action + version + stop warning must fit completely inside pane bounds!
            val actionNode = compose.onNodeWithTag("vl_step_action_ca0001-step-1").assertIsDisplayed()
                .fetchSemanticsNode()
            val stopNode = compose.onNodeWithTag("vl_step_stop_ca0001-step-1").assertIsDisplayed()
                .fetchSemanticsNode()
            assertTrue(
                "Step 1 action bottom (${actionNode.boundsInRoot.bottom}) must be visible inside viewport (${paneBounds.bottom})",
                actionNode.boundsInRoot.bottom <= paneBounds.bottom,
            )
            assertTrue(
                "Step 1 stop warning bottom (${stopNode.boundsInRoot.bottom}) must be visible inside viewport (${paneBounds.bottom})",
                stopNode.boundsInRoot.bottom <= paneBounds.bottom,
            )
            compose.onAllNodesWithText("Android 8.1.0", substring = true).onFirst().assertIsDisplayed()
            compose.onNodeWithTag("vl_tab_quick").assertIsDisplayed()
            compose.onNodeWithTag("vl_tab_records").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun breakpointResizePreservesStageStepScrollProgressAndUnselectedList() {
        val loaded = loadCatalog()
        val viewport = mutableStateOf(Pair(390.dp, 844.dp))
        val narrowOpen = mutableStateOf(true)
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

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1f)) {
                        AdbManagerTheme {
                            Box(Modifier.requiredSize(viewport.value.first, viewport.value.second)) {
                                VehicleLibraryContent(
                                    uiState = uiState.value,
                                    narrowDetailOpen = narrowOpen.value,
                                    onNarrowDetailOpenChange = { narrowOpen.value = it },
                                    onQueryChanged = {},
                                    onBrandSelectionChanged = {},
                                    onStatusFilterChanged = {},
                                    onFavoritesOnlyChanged = {},
                                    onClearFilters = {},
                                    onSelectProfile = { id ->
                                        uiState.value = uiState.value.copy(selectedProfileId = id)
                                    },
                                    onDetailTabSelected = { t ->
                                        uiState.value = uiState.value.copy(selectedDetailTab = t)
                                    },
                                    onToggleFavorite = {},
                                    onGoConnectClick = { _, _ -> },
                                    onToggleStep = { p, sid ->
                                        uiState.value = uiState.value.copy(
                                            localState = VehicleLibraryStateCodec.toggleStepChecked(
                                                uiState.value.localState,
                                                p,
                                                sid,
                                            ),
                                        )
                                    },
                                    onSelectBranch = { pid, gid, bid ->
                                        uiState.value = uiState.value.copy(
                                            localState = VehicleLibraryStateCodec.selectBranch(
                                                uiState.value.localState,
                                                pid,
                                                gid,
                                                bid,
                                            ),
                                        )
                                    },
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

            // Check Step 1, then open Stage 4 Step 5 and scroll it into readable position at 390x844
            compose.onNodeWithTag("vl_step_toggle_ca0001-step-1").performClick()
            scrollDetailToTag("vl_stage_connect_and_verify")
            compose.onNodeWithTag("vl_stage_connect_and_verify").performClick()
            scrollDetailToTag("vl_step_ca0001-step-5-connect")
            compose.onNodeWithTag("vl_step_ca0001-step-5-connect").assertIsDisplayed()

            // Resize 390 -> 700 -> 390 dp (height 844 dp): MUST keep CA-0001 Stage 4 Step 5 visible WITHOUT manual scroll!
            compose.runOnIdle { viewport.value = Pair(700.dp, 844.dp) }
            compose.onNodeWithTag("vl_step_ca0001-step-5-connect").assertIsDisplayed()
            compose.onNodeWithText("先将数据线插入车机数据口", substring = true).assertIsDisplayed()

            compose.runOnIdle { viewport.value = Pair(390.dp, 844.dp) }
            compose.onNodeWithTag("vl_step_ca0001-step-5-connect").assertIsDisplayed()
            compose.onNodeWithText("先将数据线插入车机数据口", substring = true).assertIsDisplayed()

            // Also test 679 <-> 680 dp breakpoint boundary
            compose.runOnIdle { viewport.value = Pair(679.dp, 844.dp) }
            compose.onNodeWithTag("vl_step_ca0001-step-5-connect").assertIsDisplayed()
            compose.runOnIdle { viewport.value = Pair(680.dp, 844.dp) }
            compose.onNodeWithTag("vl_list_pane").assertIsDisplayed()
            compose.onNodeWithTag("vl_step_ca0001-step-5-connect").assertIsDisplayed()
            compose.runOnIdle { viewport.value = Pair(679.dp, 844.dp) }
            compose.onNodeWithTag("vl_step_ca0001-step-5-connect").assertIsDisplayed()

            // Checked progress preserved throughout
            compose.runOnIdle {
                assertTrue("ca0001-step-1" in uiState.value.localState.stepProgress["CA-0001"]?.checkedStepIds.orEmpty())
            }

            // Switching to another vehicle (CA-0002) starts cleanly on CA-0002 Stage 1 (does not leak CA-0001 state)
            compose.runOnIdle { uiState.value = uiState.value.copy(selectedProfileId = "CA-0002") }
            compose.onNodeWithTag("vl_step_ca0002-step-1").assertIsDisplayed()
        }
    }

    @Test
    fun landscapeAddRecordDialogKeepsCancelAndSaveAccessibleOn640x320And750x360() {
        val loaded = loadCatalog()
        val viewport = mutableStateOf(Pair(640.dp, 320.dp))
        val uiState = mutableStateOf(
            VehicleLibraryUiState(
                loading = false,
                profiles = loaded.profiles,
                availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                filteredProfiles = loaded.profiles,
                guides = loaded.guides,
                selectedProfileId = "CA-0001",
                selectedDetailTab = 3,
            ),
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1f)) {
                        AdbManagerTheme {
                            Box(Modifier.requiredSize(viewport.value.first, viewport.value.second)) {
                                VehicleLibraryContent(
                                    uiState = uiState.value,
                                    narrowDetailOpen = true,
                                    onQueryChanged = {},
                                    onBrandSelectionChanged = {},
                                    onStatusFilterChanged = {},
                                    onFavoritesOnlyChanged = {},
                                    onClearFilters = {},
                                    onSelectProfile = {},
                                    onDetailTabSelected = { t -> uiState.value = uiState.value.copy(selectedDetailTab = t) },
                                    onToggleFavorite = {},
                                    onGoConnectClick = { _, _ -> },
                                    onToggleStep = { _, _ -> },
                                    onMarkStepsReviewed = {},
                                    onResetSteps = {},
                                    onAddFieldRecord = { id, cap, status, tool, note ->
                                        uiState.value = uiState.value.copy(
                                            localState = VehicleLibraryStateCodec.addFieldRecord(
                                                uiState.value.localState,
                                                id,
                                                cap,
                                                status,
                                                tool,
                                                note,
                                                1000L,
                                                recordId = "land-1",
                                            ),
                                        )
                                    },
                                    onDeleteFieldRecord = {},
                                )
                            }
                        }
                    }
                }
            }

            // 640x320: open dialog, cancel & save buttons immediately visible and clickable
            scrollDetailToTag("vl_add_record_btn")
            compose.onNodeWithTag("vl_add_record_btn").performClick()
            compose.onNodeWithTag("vl_record_cancel_btn").assertIsDisplayed()
            compose.onNodeWithTag("vl_record_save_btn").assertIsDisplayed()
            compose.onNodeWithTag("vl_record_cancel_btn").performClick()
            compose.onNodeWithTag("vl_add_record_dialog").assertDoesNotExist()

            // 750x360: open dialog, enter capability, save succeeds cleanly
            compose.runOnIdle { viewport.value = Pair(750.dp, 360.dp) }
            scrollDetailToTag("vl_add_record_btn")
            compose.onNodeWithTag("vl_add_record_btn").performClick()
            compose.onNodeWithTag("vl_record_capability_input").performTextReplacement("横屏表单复验")
            compose.onNodeWithTag("vl_record_save_btn").assertIsDisplayed().performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasTestTag("vl_add_record_dialog")).fetchSemanticsNodes().isEmpty()
            }
            compose.runOnIdle {
                assertTrue(uiState.value.localState.fieldTestRecords.any { it.id == "land-1" })
            }
        }
    }

    @Test
    fun simulatedRefreshFailureShowsHistoricalTimestampAndDiagnosticsEntry() {
        val loaded = loadCatalog()
        val h6 = loaded.profiles.first { it.id == "CA-0001" }
        val prevSnap = VehicleSnapshot(
            manufacturer = "Great_Wall",
            model = "Motors-CQ9056",
            device = "g6sa",
            androidVersion = "8.1.0",
            sdk = 27,
            presentCores = 6,
            capturedAtMillis = 1_700_000_000_000L,
            sessionId = 18L,
        )
        val failedStatus = SessionReadResultEvaluator.evaluate(
            activeSessionId = 18L,
            isConnected = true,
            connectedDeviceLabel = "H6 USB (Simulated)",
            connectedIdentity = null,
            snapshot = prevSnap,
            selectedProfile = h6,
            allProfiles = loaded.profiles,
            readState = VehicleReadState(
                sessionId = 18L,
                phase = VehicleReadPhase.FAILED,
                latestSnapshot = null,
                lastSuccessfulSnapshot = prevSnap,
                lastSuccessfulAtMillis = prevSnap.capturedAtMillis,
                failedAtMillis = 1_700_000_300_000L,
                failureReason = "Simulated timeout",
            ),
        )
        var diagClicks = 0

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AdbManagerTheme {
                        VehicleLibraryContent(
                            uiState = VehicleLibraryUiState(
                                loading = false,
                                profiles = loaded.profiles,
                                availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                                filteredProfiles = loaded.profiles,
                                guides = loaded.guides,
                                selectedProfileId = "CA-0001",
                                sessionReadStatus = failedStatus,
                            ),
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
                            onOpenDiagnosticsClick = { diagClicks++ },
                        )
                    }
                }
            }

            compose.onNodeWithTag("vl_session_read_card").assertIsDisplayed()
            compose.onNodeWithText(appString(R.string.vl_session_badge_refresh_failed)).assertIsDisplayed()
            compose.onNodeWithText("Great_Wall / Motors-CQ9056 / g6sa").assertIsDisplayed()

            val shot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            if (shot != null) {
                val outFile = File(AppServices.context.getExternalFilesDir(null), "v21_simulated_read_failed.png")
                FileOutputStream(outFile).use { fos ->
                    shot.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
            }

            compose.onNodeWithText(appString(R.string.vl_open_redacted_logs)).performClick()
            compose.runOnIdle { assertEquals(1, diagClicks) }
        }
    }

    @Test
    fun ca0003Stage1ShowsFullGalaxyOsRangeAndAdbSwitchCondition() {
        val loaded = loadCatalog()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1f)) {
                        AdbManagerTheme {
                            Box(Modifier.requiredSize(390.dp, 844.dp)) {
                                VehicleLibraryContent(
                                    uiState = VehicleLibraryUiState(
                                        loading = false,
                                        profiles = loaded.profiles,
                                        availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                                        filteredProfiles = loaded.profiles,
                                        guides = loaded.guides,
                                        selectedProfileId = "CA-0003",
                                    ),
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
            }

            compose.onNodeWithTag("vl_step_action_ca0003-step-1-version")
                .assertIsDisplayed()
                .assertTextContains("银河 OS 2.0.0 及以上、2.0.5 以下且工程模式保留 ADB 开关", substring = true)
            compose.onNodeWithTag("vl_step_stop_ca0003-step-1-version").assertIsDisplayed()
        }
    }

    private fun runUiShell(command: String): String {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().use { it.readText() }
    }

    private fun isSoftKeyboardShown(): Boolean =
        runUiShell("dumpsys input_method").contains("mInputShown=true")

    private fun waitForSoftKeyboard(expectedShown: Boolean, timeoutMs: Long = 4_000L): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            if (isSoftKeyboardShown() == expectedShown) return true
            SystemClock.sleep(100)
        }
        return isSoftKeyboardShown() == expectedShown
    }

    @Test
    fun landscapeAddRecordDialogKeepsRealImeOpenFocusAndFullInputAcrossFields() {
        val prevWmSize = runUiShell("wm size")
        val prevWmDensity = runUiShell("wm density")
        val prevShowIme = runUiShell("settings get secure show_ime_with_hard_keyboard").trim()
        val prevOverrideSize = Regex("Override size:\\s*(\\d+x\\d+)").find(prevWmSize)?.groupValues?.getOrNull(1)
        val prevOverrideDensity = Regex("Override density:\\s*(\\d+)").find(prevWmDensity)?.groupValues?.getOrNull(1)

        try {
            runUiShell("settings put secure show_ime_with_hard_keyboard 1")
            runUiShell("wm density 320")
            runUiShell("wm size 1280x640")
            SystemClock.sleep(600)

            val loaded = loadCatalog()
            val uiState = mutableStateOf(
                VehicleLibraryUiState(
                    loading = false,
                    profiles = loaded.profiles,
                    availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                    filteredProfiles = loaded.profiles,
                    guides = loaded.guides,
                    selectedProfileId = "CA-0001",
                    selectedDetailTab = 3,
                ),
            )
            var savedCount = 0

            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        AdbManagerTheme {
                            VehicleLibraryContent(
                                uiState = uiState.value,
                                narrowDetailOpen = true,
                                onQueryChanged = {},
                                onBrandSelectionChanged = {},
                                onStatusFilterChanged = {},
                                onFavoritesOnlyChanged = {},
                                onClearFilters = {},
                                onSelectProfile = {},
                                onDetailTabSelected = { t -> uiState.value = uiState.value.copy(selectedDetailTab = t) },
                                onToggleFavorite = {},
                                onGoConnectClick = { _, _ -> },
                                onToggleStep = { _, _ -> },
                                onMarkStepsReviewed = {},
                                onResetSteps = {},
                                onAddFieldRecord = { id, cap, status, tool, note ->
                                    savedCount++
                                    uiState.value = uiState.value.copy(
                                        localState = VehicleLibraryStateCodec.addFieldRecord(
                                            uiState.value.localState,
                                            id,
                                            cap,
                                            status,
                                            tool,
                                            note,
                                            2000L + savedCount,
                                            recordId = "ime-$savedCount",
                                        ),
                                    )
                                },
                                onDeleteFieldRecord = {},
                            )
                        }
                    }
                }

                // 1. Open dialog in real 640x320 dp landscape window
                scrollDetailToTag("vl_add_record_btn")
                compose.onNodeWithTag("vl_add_record_btn").performClick()
                compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()

                fun tapHoldAndType(tag: String, value: String) {
                    compose.onNodeWithTag(tag).performScrollTo().performClick()
                    assertTrue("IME did not open for $tag", waitForSoftKeyboard(expectedShown = true))
                    SystemClock.sleep(2_100)
                    assertTrue("IME collapsed within 2s after tapping $tag", isSoftKeyboardShown())
                    compose.onNodeWithTag(tag).assertIsFocused()
                    runUiShell("input text $value")
                    SystemClock.sleep(400)
                    assertTrue("IME collapsed while typing into $tag", isSoftKeyboardShown())
                    compose.onNodeWithTag(tag).assertIsFocused()
                    compose.onNodeWithTag(tag).assertTextContains(value)
                }

                // 2. Tap all 3 inputs in sequence, hold 2s each, type full strings without losing chars
                tapHoldAndType("vl_record_capability_input", "QA3Button")
                tapHoldAndType("vl_record_tool_input", "CarADB12")
                tapHoldAndType("vl_record_note_input", "192.168.1.9")

                // Verify all three fields retained their full strings after switching fields
                compose.onNodeWithTag("vl_record_capability_input").performScrollTo().assertTextContains("QA3Button")
                compose.onNodeWithTag("vl_record_tool_input").performScrollTo().assertTextContains("CarADB12")
                compose.onNodeWithTag("vl_record_note_input").performScrollTo().assertTextContains("192.168.1.9")

                // 3. Dismiss IME via Back key -> dialog stays open, Cancel discards without saving
                runUiShell("input keyevent 4")
                assertTrue("IME did not hide on Back", waitForSoftKeyboard(expectedShown = false))
                compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()
                compose.onNodeWithTag("vl_record_cancel_btn").assertIsDisplayed().performClick()
                compose.onNodeWithTag("vl_add_record_dialog").assertDoesNotExist()
                compose.runOnIdle {
                    assertEquals("Cancel must not save any record", 0, savedCount)
                    assertTrue(uiState.value.localState.fieldTestRecords.isEmpty())
                }

                // 4. Open in portrait (390x844 dp), resize to 750x360 dp landscape, type via real IME, save
                runUiShell("wm size 780x1688")
                SystemClock.sleep(500)
                scrollDetailToTag("vl_add_record_btn")
                compose.onNodeWithTag("vl_add_record_btn").performClick()
                compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()
                runUiShell("wm size 1500x720")
                SystemClock.sleep(600)
                compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()

                tapHoldAndType("vl_record_capability_input", "QA3Button")
                tapHoldAndType("vl_record_tool_input", "CarADB12")
                tapHoldAndType("vl_record_note_input", "192.168.1.9")
                compose.onNodeWithText(appString(R.string.vl_dialog_sensitive_warn)).performScrollTo().assertIsDisplayed()
                runUiShell("input keyevent 4")
                assertTrue("IME did not hide before Save", waitForSoftKeyboard(expectedShown = false))
                compose.onNodeWithTag("vl_record_save_btn").assertIsDisplayed().performClick()
                compose.waitUntil(5_000) {
                    compose.onAllNodes(hasTestTag("vl_add_record_dialog")).fetchSemanticsNodes().isEmpty()
                }
                compose.runOnIdle {
                    assertEquals("Save must persist exactly one record", 1, savedCount)
                    val saved = uiState.value.localState.fieldTestRecords.single()
                    assertEquals("QA3Button", saved.capabilityName)
                    assertEquals("CarADB12", saved.toolVersion)
                    assertFalse("Sensitive IP must be redacted on save", saved.note.contains("192.168.1.9"))
                }
            }
        } finally {
            if (prevOverrideSize != null) runUiShell("wm size $prevOverrideSize") else runUiShell("wm size reset")
            if (prevOverrideDensity != null) runUiShell("wm density $prevOverrideDensity") else runUiShell("wm density reset")
            if (prevShowIme == "0" || prevShowIme == "1") {
                runUiShell("settings put secure show_ime_with_hard_keyboard $prevShowIme")
            }
        }
    }

    @Test
    fun addRecordDialogPreservesUnsavedDraftAcrossPaneSwitchesAndIsolatesByProfile() {
        val loaded = loadCatalog()
        val viewport = mutableStateOf(Pair(679.dp, 844.dp))
        val narrowOpen = mutableStateOf(true)
        val initialLocalState = VehicleLibraryStateCodec.addFieldRecord(
            state = VehicleLibraryLocalState(),
            profileId = "CA-0001",
            capabilityName = "已保存基线记录",
            status = CapabilityStatus.OBSERVED,
            toolVersion = "CarADB 1.1",
            note = "baseline",
            nowMillis = 1000L,
            recordId = "pre-saved-1",
        )
        val uiState = mutableStateOf(
            VehicleLibraryUiState(
                loading = false,
                profiles = loaded.profiles,
                availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                filteredProfiles = loaded.profiles,
                guides = loaded.guides,
                selectedProfileId = "CA-0001",
                selectedDetailTab = 3,
                localState = initialLocalState,
            ),
        )
        var savedCount = 0

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1f)) {
                        AdbManagerTheme {
                            Box(Modifier.requiredSize(viewport.value.first, viewport.value.second)) {
                                VehicleLibraryContent(
                                    uiState = uiState.value,
                                    narrowDetailOpen = narrowOpen.value,
                                    onNarrowDetailOpenChange = { narrowOpen.value = it },
                                    onQueryChanged = {},
                                    onBrandSelectionChanged = {},
                                    onStatusFilterChanged = {},
                                    onFavoritesOnlyChanged = {},
                                    onClearFilters = {},
                                    onSelectProfile = { id ->
                                        uiState.value = uiState.value.copy(selectedProfileId = id)
                                    },
                                    onDetailTabSelected = { t ->
                                        uiState.value = uiState.value.copy(selectedDetailTab = t)
                                    },
                                    onToggleFavorite = {},
                                    onGoConnectClick = { _, _ -> },
                                    onToggleStep = { _, _ -> },
                                    onMarkStepsReviewed = {},
                                    onResetSteps = {},
                                    onAddFieldRecord = { id, cap, status, tool, note ->
                                        savedCount++
                                        uiState.value = uiState.value.copy(
                                            localState = VehicleLibraryStateCodec.addFieldRecord(
                                                uiState.value.localState,
                                                id,
                                                cap,
                                                status,
                                                tool,
                                                note,
                                                3000L + savedCount,
                                                recordId = "draft-saved-$savedCount",
                                            ),
                                        )
                                    },
                                    onDeleteFieldRecord = {},
                                )
                            }
                        }
                    }
                }
            }

            fun dialogStatusNode(labelRes: Int) = compose.onNode(
                hasAnyAncestor(hasTestTag("vl_add_record_dialog")) and hasText(appString(labelRes)),
            )

            // Part A: CA-0001 at 679x844 -> open dialog, enter values + non-default status (VERIFIED)
            scrollDetailToTag("vl_add_record_btn")
            compose.onNodeWithTag("vl_add_record_btn").performClick()
            compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()
            compose.onNodeWithTag("vl_record_capability_input").performTextReplacement("caradb")
            dialogStatusNode(R.string.vl_status_badge_verified).performScrollTo().performClick()
            compose.onNodeWithTag("vl_record_tool_input").performScrollTo().performTextReplacement("tool")
            compose.onNodeWithTag("vl_record_note_input").performScrollTo().performTextReplacement("note")

            // 679 -> 680 dp (single-pane to two-pane): dialog & all inputs MUST remain WITHOUT re-opening
            compose.runOnIdle { viewport.value = Pair(680.dp, 844.dp) }
            compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()
            compose.onNodeWithTag("vl_list_pane").assertIsDisplayed()
            compose.onNodeWithTag("vl_record_capability_input").performScrollTo().assertTextContains("caradb")
            compose.onNodeWithTag("vl_record_tool_input").performScrollTo().assertTextContains("tool")
            compose.onNodeWithTag("vl_record_note_input").performScrollTo().assertTextContains("note")
            compose.runOnIdle { assertEquals("Resize must not auto-save", 0, savedCount) }

            // 680 -> 679 -> 390 -> 700 -> 390 dp: dialog & inputs MUST persist across every transition
            listOf(Pair(679.dp, 844.dp), Pair(390.dp, 844.dp), Pair(700.dp, 844.dp), Pair(390.dp, 844.dp))
                .forEach { size ->
                    compose.runOnIdle { viewport.value = size }
                    compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()
                    compose.onNodeWithTag("vl_record_capability_input").performScrollTo().assertTextContains("caradb")
                    compose.onNodeWithTag("vl_record_tool_input").performScrollTo().assertTextContains("tool")
                    compose.onNodeWithTag("vl_record_note_input").performScrollTo().assertTextContains("note")
                }

            // Cancel discards draft, adds 0 records, keeps pre-existing saved record intact
            compose.onNodeWithTag("vl_record_cancel_btn").assertIsDisplayed().performClick()
            compose.onNodeWithTag("vl_add_record_dialog").assertDoesNotExist()
            compose.runOnIdle {
                assertEquals("Cancel must not save any record", 0, savedCount)
                assertEquals(1, uiState.value.localState.fieldTestRecords.size)
                assertEquals("pre-saved-1", uiState.value.localState.fieldTestRecords.single().id)
            }

            // Re-open starts clean -> enter sensitive data + non-default FAILED -> cross 679 <-> 680 -> Save exact 1
            compose.runOnIdle { viewport.value = Pair(679.dp, 844.dp) }
            scrollDetailToTag("vl_add_record_btn")
            compose.onNodeWithTag("vl_add_record_btn").performClick()
            compose.onNodeWithTag("vl_record_save_btn").assertIsNotEnabled()
            compose.onNodeWithTag("vl_record_capability_input").performTextReplacement("caradb")
            dialogStatusNode(R.string.vl_status_badge_failed).performScrollTo().performClick()
            compose.onNodeWithTag("vl_record_tool_input").performScrollTo().performTextReplacement("tool")
            compose.onNodeWithTag("vl_record_note_input").performScrollTo().performTextReplacement("note 192.168.1.9")
            compose.onNodeWithText(appString(R.string.vl_dialog_sensitive_warn)).performScrollTo().assertIsDisplayed()

            compose.runOnIdle { viewport.value = Pair(680.dp, 844.dp) }
            compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()
            compose.onNodeWithTag("vl_record_capability_input").performScrollTo().assertTextContains("caradb")
            compose.onNodeWithTag("vl_record_tool_input").performScrollTo().assertTextContains("tool")
            compose.onNodeWithTag("vl_record_note_input").performScrollTo().assertTextContains("note 192.168.1.9")
            compose.onNodeWithText(appString(R.string.vl_dialog_sensitive_warn)).performScrollTo().assertIsDisplayed()

            compose.onNodeWithTag("vl_record_save_btn").assertIsDisplayed().performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasTestTag("vl_add_record_dialog")).fetchSemanticsNodes().isEmpty()
            }
            compose.runOnIdle {
                assertEquals("Save must persist exactly one record", 1, savedCount)
                val ca1Records = uiState.value.localState.fieldTestRecords.filter { it.profileId == "CA-0001" }
                assertEquals(2, ca1Records.size)
                assertTrue(ca1Records.any { it.id == "pre-saved-1" })
                val newlySaved = ca1Records.first { it.id == "draft-saved-1" }
                assertEquals("caradb", newlySaved.capabilityName)
                assertEquals(CapabilityStatus.FAILED, newlySaved.status)
                assertEquals("tool", newlySaved.toolVersion)
                assertFalse("Sensitive IP must be redacted on save", newlySaved.note.contains("192.168.1.9"))
            }

            // Part B: CA-0003 1200x800 two-pane (even with narrowOpen=false) -> 390x844 single-pane
            compose.runOnIdle {
                narrowOpen.value = false
                viewport.value = Pair(1200.dp, 800.dp)
                uiState.value = uiState.value.copy(selectedProfileId = "CA-0003", selectedDetailTab = 3)
            }
            scrollDetailToTag("vl_add_record_btn")
            compose.onNodeWithTag("vl_add_record_btn").performClick()
            compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()
            compose.onNodeWithTag("vl_record_capability_input").performTextReplacement("galaxy")
            dialogStatusNode(R.string.vl_status_badge_verified).performScrollTo().performClick()
            compose.onNodeWithTag("vl_record_tool_input").performScrollTo().performTextReplacement("tool3")
            compose.onNodeWithTag("vl_record_note_input").performScrollTo().performTextReplacement("note3")

            compose.runOnIdle { viewport.value = Pair(390.dp, 844.dp) }
            compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()
            compose.onNodeWithTag("vl_list_pane").assertDoesNotExist()
            compose.onNodeWithTag("vl_record_capability_input").performScrollTo().assertTextContains("galaxy")
            compose.onNodeWithTag("vl_record_tool_input").performScrollTo().assertTextContains("tool3")
            compose.onNodeWithTag("vl_record_note_input").performScrollTo().assertTextContains("note3")
            compose.runOnIdle { assertEquals(1, savedCount) }

            // Profile isolation: switching to CA-0002 must NOT display CA-0003's open dialog or draft
            compose.runOnIdle {
                uiState.value = uiState.value.copy(selectedProfileId = "CA-0002", selectedDetailTab = 3)
            }
            compose.onNodeWithTag("vl_add_record_dialog").assertDoesNotExist()
            scrollDetailToTag("vl_add_record_btn")
            compose.onNodeWithTag("vl_add_record_btn").performClick()
            compose.onNodeWithTag("vl_record_save_btn").assertIsNotEnabled()
            compose.onAllNodesWithText("galaxy").assertCountEquals(0)
            compose.onAllNodesWithText("tool3").assertCountEquals(0)
            compose.onAllNodesWithText("note3").assertCountEquals(0)
            compose.onNodeWithTag("vl_record_cancel_btn").performClick()
            compose.onNodeWithTag("vl_add_record_dialog").assertDoesNotExist()

            // Switch back to CA-0003 -> CA-0003 draft & status remain intact and save cleanly as 1 record
            compose.runOnIdle {
                uiState.value = uiState.value.copy(selectedProfileId = "CA-0003", selectedDetailTab = 3)
            }
            compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()
            compose.onNodeWithTag("vl_record_save_btn").assertIsDisplayed().performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasTestTag("vl_add_record_dialog")).fetchSemanticsNodes().isEmpty()
            }
            compose.runOnIdle {
                assertEquals(2, savedCount)
                val ca3Saved = uiState.value.localState.fieldTestRecords.single { it.profileId == "CA-0003" }
                assertEquals("galaxy", ca3Saved.capabilityName)
                assertEquals(CapabilityStatus.VERIFIED, ca3Saved.status)
                assertEquals("tool3", ca3Saved.toolVersion)
                assertEquals("note3", ca3Saved.note)
            }
        }
    }

    @Test
    fun addRecordDialogKeepsDraftAndImeEditingAcrossPaneSwitchAndSystemRotation() {
        val prevWmSize = runUiShell("wm size")
        val prevWmDensity = runUiShell("wm density")
        val prevShowIme = runUiShell("settings get secure show_ime_with_hard_keyboard").trim()
        val prevAccelRot = runUiShell("settings get system accelerometer_rotation").trim()
        val prevUserRot = runUiShell("settings get system user_rotation").trim()
        val prevOverrideSize = Regex("Override size:\\s*(\\d+x\\d+)").find(prevWmSize)?.groupValues?.getOrNull(1)
        val prevOverrideDensity = Regex("Override density:\\s*(\\d+)").find(prevWmDensity)?.groupValues?.getOrNull(1)

        try {
            runUiShell("settings put secure show_ime_with_hard_keyboard 1")
            runUiShell("settings put system accelerometer_rotation 0")
            runUiShell("settings put system user_rotation 0")
            runUiShell("wm density 320")
            // 679x844 dp @ 320 dpi (2x) = 1358x1688 px
            runUiShell("wm size 1358x1688")
            SystemClock.sleep(600)

            val loaded = loadCatalog()
            val uiState = mutableStateOf(
                VehicleLibraryUiState(
                    loading = false,
                    profiles = loaded.profiles,
                    availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                    filteredProfiles = loaded.profiles,
                    guides = loaded.guides,
                    selectedProfileId = "CA-0001",
                    selectedDetailTab = 3,
                ),
            )
            var savedCount = 0

            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        AdbManagerTheme {
                            VehicleLibraryContent(
                                uiState = uiState.value,
                                narrowDetailOpen = true,
                                onQueryChanged = {},
                                onBrandSelectionChanged = {},
                                onStatusFilterChanged = {},
                                onFavoritesOnlyChanged = {},
                                onClearFilters = {},
                                onSelectProfile = {},
                                onDetailTabSelected = { t -> uiState.value = uiState.value.copy(selectedDetailTab = t) },
                                onToggleFavorite = {},
                                onGoConnectClick = { _, _ -> },
                                onToggleStep = { _, _ -> },
                                onMarkStepsReviewed = {},
                                onResetSteps = {},
                                onAddFieldRecord = { id, cap, status, tool, note ->
                                    savedCount++
                                    uiState.value = uiState.value.copy(
                                        localState = VehicleLibraryStateCodec.addFieldRecord(
                                            uiState.value.localState,
                                            id,
                                            cap,
                                            status,
                                            tool,
                                            note,
                                            4000L + savedCount,
                                            recordId = "rot-$savedCount",
                                        ),
                                    )
                                },
                                onDeleteFieldRecord = {},
                            )
                        }
                    }
                }

                // 1. Open dialog at 679x844 dp, fill caradb / tool / note and select non-default VERIFIED
                scrollDetailToTag("vl_add_record_btn")
                compose.onNodeWithTag("vl_add_record_btn").performClick()
                compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()
                compose.onNode(
                    hasAnyAncestor(hasTestTag("vl_add_record_dialog")) and hasText(appString(R.string.vl_status_badge_verified)),
                ).performScrollTo().performClick()
                compose.onNodeWithTag("vl_record_capability_input").performScrollTo().performTextReplacement("caradb")
                compose.onNodeWithTag("vl_record_tool_input").performScrollTo().performTextReplacement("tool")
                compose.onNodeWithTag("vl_record_note_input").performScrollTo().performClick()
                assertTrue("IME did not open at 679dp", waitForSoftKeyboard(expectedShown = true))
                runUiShell("input text note")
                SystemClock.sleep(400)
                compose.onNodeWithTag("vl_record_note_input").assertTextContains("note")

                // 2. While IME is open, cross 679 -> 680 dp (1360x1688 px): dialog stays mounted & editable!
                runUiShell("wm size 1360x1688")
                SystemClock.sleep(700)
                compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()
                compose.onNodeWithTag("vl_list_pane").assertIsDisplayed()
                compose.onNodeWithTag("vl_record_capability_input").performScrollTo().assertTextContains("caradb")
                compose.onNodeWithTag("vl_record_tool_input").performScrollTo().assertTextContains("tool")
                compose.onNodeWithTag("vl_record_note_input").performScrollTo().assertTextContains("note")
                if (!isSoftKeyboardShown()) {
                    compose.onNodeWithTag("vl_record_note_input").performClick()
                    assertTrue("IME did not reopen after 680dp switch", waitForSoftKeyboard(expectedShown = true))
                }
                runUiShell("input text Plus")
                SystemClock.sleep(400)
                compose.onNodeWithTag("vl_record_note_input").assertTextContains("notePlus")

                // 3. System rotation portrait -> landscape -> portrait: dialog & inputs stay intact
                runUiShell("settings put system user_rotation 1")
                SystemClock.sleep(900)
                compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()
                compose.onNodeWithTag("vl_record_capability_input").performScrollTo().assertTextContains("caradb")
                compose.onNodeWithTag("vl_record_tool_input").performScrollTo().assertTextContains("tool")
                compose.onNodeWithTag("vl_record_note_input").performScrollTo().assertTextContains("notePlus")

                runUiShell("settings put system user_rotation 0")
                SystemClock.sleep(900)
                compose.onNodeWithTag("vl_add_record_dialog").assertIsDisplayed()
                compose.runOnIdle { assertEquals("Transitions must not auto-save", 0, savedCount) }

                // 4. Hide IME and save -> exactly 1 record with VERIFIED status and full edited note
                if (isSoftKeyboardShown()) {
                    runUiShell("input keyevent 4")
                    assertTrue("IME did not hide before save", waitForSoftKeyboard(expectedShown = false))
                }
                compose.onNodeWithTag("vl_record_save_btn").assertIsDisplayed().performClick()
                compose.waitUntil(5_000) {
                    compose.onAllNodes(hasTestTag("vl_add_record_dialog")).fetchSemanticsNodes().isEmpty()
                }
                compose.runOnIdle {
                    assertEquals(1, savedCount)
                    val saved = uiState.value.localState.fieldTestRecords.single()
                    assertEquals("caradb", saved.capabilityName)
                    assertEquals(CapabilityStatus.VERIFIED, saved.status)
                    assertEquals("tool", saved.toolVersion)
                    assertEquals("notePlus", saved.note)
                }
            }
        } finally {
            if (prevUserRot == "0" || prevUserRot == "1" || prevUserRot == "2" || prevUserRot == "3") {
                runUiShell("settings put system user_rotation $prevUserRot")
            } else {
                runUiShell("settings put system user_rotation 0")
            }
            if (prevAccelRot == "0" || prevAccelRot == "1") {
                runUiShell("settings put system accelerometer_rotation $prevAccelRot")
            }
            if (prevOverrideSize != null) runUiShell("wm size $prevOverrideSize") else runUiShell("wm size reset")
            if (prevOverrideDensity != null) runUiShell("wm density $prevOverrideDensity") else runUiShell("wm density reset")
            if (prevShowIme == "0" || prevShowIme == "1") {
                runUiShell("settings put secure show_ime_with_hard_keyboard $prevShowIme")
            }
        }
    }
}
