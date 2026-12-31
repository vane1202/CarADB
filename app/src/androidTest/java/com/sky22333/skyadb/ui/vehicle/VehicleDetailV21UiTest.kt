package com.sky22333.skyadb.ui.vehicle

import android.graphics.Bitmap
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
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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

            // Title appears strictly ONCE on first screen
            compose.onAllNodesWithText("2021 款哈弗 H6 国潮版").assertCountEquals(1)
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
            compose.onNodeWithTag("vl_record_save_btn").performScrollTo().performClick()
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
            compose.onNodeWithTag("vl_stage_connect_verify").assertDoesNotExist()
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
    fun realMainActivityGoConnectFromStage3RestoresExactStageOnReturn() {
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

        // Open Stage 3 before navigating to connect -> Home -> Return to Guide should restore Stage 3!
        scrollDetailToTag("vl_stage_choose_entry")
        compose.onNodeWithTag("vl_stage_choose_entry").performClick()
        scrollDetailToTag("vl_step_ca0001-step-3-dudu")
        compose.onNodeWithTag("vl_step_ca0001-step-3-dudu").assertIsDisplayed()
        compose.onNodeWithTag("vl_go_connect_btn").performClick()

        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("home_return_vehicle_btn")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("home_return_vehicle_btn").performClick()

        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("vl_detail_pane")).fetchSemanticsNodes().isNotEmpty()
        }
        scrollDetailToTag("vl_step_ca0001-step-3-dudu")
        compose.onNodeWithTag("vl_step_ca0001-step-3-dudu").assertIsDisplayed()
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
}
