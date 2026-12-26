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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.semantics.SemanticsProperties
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
import com.sky22333.skyadb.vehicle.library.ConnectedDeviceIdentity
import com.sky22333.skyadb.vehicle.library.VehicleBrandFilter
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

    @Test
    fun offlineListSearchFilterDetailTabsStepsAndCopyWork() {
        val loaded = loadCatalog()
        val uiState = mutableStateOf(
            VehicleLibraryUiState(
                loading = false,
                profiles = loaded.profiles,
                filteredProfiles = loaded.profiles,
                guides = loaded.guides,
                selectedProfileId = "CA-0001",
            ),
        )
        var connectClicks = 0

        fun updateState(transform: (VehicleLibraryUiState) -> VehicleLibraryUiState) {
            val next = transform(uiState.value)
            uiState.value = next.copy(
                filteredProfiles = VehicleLibraryFilterEngine.filter(
                    next.profiles,
                    next.query,
                    next.brandFilter,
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
                                    onBrandFilterChanged = { b -> updateState { it.copy(brandFilter = b) } },
                                    onStatusFilterChanged = { s -> updateState { it.copy(statusFilter = s) } },
                                    onFavoritesOnlyChanged = { f -> updateState { it.copy(favoritesOnly = f) } },
                                    onClearFilters = {
                                        updateState {
                                            it.copy(
                                                query = "",
                                                brandFilter = VehicleBrandFilter.ALL,
                                                statusFilter = VehicleStatusFilter.ALL,
                                                favoritesOnly = false,
                                            )
                                        }
                                    },
                                    onSelectProfile = { id ->
                                        updateState {
                                            it.copy(
                                                selectedProfileId = id,
                                                localState = VehicleLibraryStateCodec.recordView(it.localState, id, 100L),
                                            )
                                        }
                                    },
                                    onToggleFavorite = { id ->
                                        updateState {
                                            it.copy(localState = VehicleLibraryStateCodec.toggleFavorite(it.localState, id))
                                        }
                                    },
                                    onGoConnectClick = { connectClicks++ },
                                    onToggleStep = { p, stepId ->
                                        updateState {
                                            it.copy(
                                                localState = VehicleLibraryStateCodec.toggleStepChecked(
                                                    it.localState,
                                                    p.id,
                                                    p.contentVersion,
                                                    stepId,
                                                ),
                                            )
                                        }
                                    },
                                    onMarkStepsReviewed = {},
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
                                )
                            }
                        }
                    }
                }
            }

            // VT01: Both offline profiles visible without ADB/network in single-column narrow layout
            scrollToText("2021 款哈弗 H6 国潮版")
            compose.onNodeWithText("2021 款哈弗 H6 国潮版").assertIsDisplayed()
            scrollToText("2026 款第二代长安 X5 PLUS 1.5T 卓越 PRO")
            compose.onNodeWithText("2026 款第二代长安 X5 PLUS 1.5T 卓越 PRO").assertIsDisplayed()

            // VT03: Unlisted brand shows honest empty state & clears
            scrollToText(appString(R.string.vl_brand_other))
            compose.onNodeWithText(appString(R.string.vl_brand_other)).performClick()
            scrollToText(appString(R.string.vl_empty_title))
            compose.onNodeWithText(appString(R.string.vl_empty_title)).assertIsDisplayed()
            scrollToText(appString(R.string.vl_clear_filters))
            compose.onNodeWithText(appString(R.string.vl_clear_filters)).performClick()
            scrollToText("2021 款哈弗 H6 国潮版")
            compose.onNodeWithText("2021 款哈弗 H6 国潮版").assertIsDisplayed()

            // VT02: Search by keyword
            compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("OnStyle")
            scrollToText("2026 款第二代长安 X5 PLUS 1.5T 卓越 PRO")
            compose.onNodeWithText("2026 款第二代长安 X5 PLUS 1.5T 卓越 PRO").assertIsDisplayed()
            compose.onNodeWithText("2021 款哈弗 H6 国潮版").assertDoesNotExist()
            compose.onNodeWithContentDescription(appString(R.string.vl_clear_search)).performClick()

            // VT05/VT06/VT10/VT11: Open H6 detail, copy public info, toggle step & reset, copy read-only cmd
            scrollToText("2021 款哈弗 H6 国潮版")
            compose.onNodeWithText("2021 款哈弗 H6 国潮版").performClick()
            val clipboard = AppServices.context.getSystemService(ClipboardManager::class.java)

            scrollToText(appString(R.string.vl_copy_device_info))
            compose.onNodeWithText(appString(R.string.vl_copy_device_info)).performClick()
            compose.waitUntil(5_000) {
                clipboard.primaryClip?.getItemAt(0)?.text?.toString()?.contains("android=8.1.0") == true
            }
            val copied = clipboard.primaryClip!!.getItemAt(0).text.toString()
            assertFalse(copied.contains("VIN", ignoreCase = true))

            scrollToText(appString(R.string.vl_go_connect))
            compose.onNodeWithText(appString(R.string.vl_go_connect)).performClick()
            assertEquals(1, connectClicks)

            // Check step & reset
            scrollToText("确认停车授权与前置桌面")
            compose.onNodeWithText("确认停车授权与前置桌面", substring = true).performClick()
            compose.runOnIdle {
                assertEquals(setOf("ca0001-step-1"), uiState.value.localState.stepProgress["CA-0001"]?.checkedStepIds)
            }
            scrollToText(appString(R.string.vl_steps_reset))
            compose.onNodeWithText(appString(R.string.vl_steps_reset)).performClick()
            compose.runOnIdle {
                assertTrue(uiState.value.localState.stepProgress["CA-0001"]?.checkedStepIds.isNullOrEmpty())
            }

            // Copy allowlisted read-only command (copy only, never execute)
            scrollToText("getprop ro.product.manufacturer")
            compose.onAllNodes(hasText(appString(R.string.vl_copy_cmd_btn))).onFirst().performClick()
            compose.waitUntil(5_000) {
                clipboard.primaryClip?.getItemAt(0)?.text?.toString() == "getprop ro.product.manufacturer"
            }

            // Switch to Tech guide tab
            scrollToText(appString(R.string.vl_tab_guide))
            compose.onNodeWithText(appString(R.string.vl_tab_guide)).performClick()
            scrollToText(appString(R.string.vl_sources_title))
            compose.onNodeWithText(appString(R.string.vl_sources_title)).assertIsDisplayed()

            // Switch to Test records tab and verify mon231 note
            scrollToText(appString(R.string.vl_tab_records))
            compose.onNodeWithText(appString(R.string.vl_tab_records)).performClick()
            scrollToText("USB ADB / 只读查询")
            compose.onNodeWithText("USB ADB / 只读查询").assertIsDisplayed()

            // Back to list via narrow detail back icon
            compose.onNodeWithContentDescription(appString(R.string.action_back)).performClick()
            scrollToText("2026 款第二代长安 X5 PLUS 1.5T 卓越 PRO")
            compose.onNodeWithText("2026 款第二代长安 X5 PLUS 1.5T 卓越 PRO").assertIsDisplayed()

            // VT08: Simulate exact match banner then clear on disconnect
            compose.runOnIdle {
                val matched = VehicleLibraryMatcher.match(
                    ConnectedDeviceIdentity(manufacturer = "Great_Wall", model = "Motors-CQ9056", device = "g6sa", sdk = 27),
                    loaded.profiles,
                )
                uiState.value = uiState.value.copy(deviceMatch = matched)
            }
            scrollToText(appString(R.string.vl_match_exact, "2021 款哈弗 H6 国潮版"))
            compose.onNodeWithText(appString(R.string.vl_match_exact, "2021 款哈弗 H6 国潮版")).assertIsDisplayed()
            assertTrue(uiState.value.localState.recentViews.any { it.profileId == "CA-0001" })

            compose.runOnIdle {
                uiState.value = uiState.value.copy(deviceMatch = VehicleLibraryMatcher.match(null, loaded.profiles))
            }
            compose.onNodeWithText(appString(R.string.vl_match_exact, "2021 款哈弗 H6 国潮版")).assertDoesNotExist()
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
                                        filteredProfiles = loaded.profiles,
                                        guides = loaded.guides,
                                        selectedProfileId = "CA-0002",
                                        localState = VehicleLibraryLocalState(favoriteIds = setOf("CA-0002")),
                                    ),
                                    onQueryChanged = {},
                                    onBrandFilterChanged = {},
                                    onStatusFilterChanged = {},
                                    onFavoritesOnlyChanged = {},
                                    onClearFilters = {},
                                    onSelectProfile = {},
                                    onToggleFavorite = {},
                                    onGoConnectClick = {},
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
            scrollToText(appString(R.string.vl_copy_device_info), listIndex = -1)
            val copyBounds = compose.onNodeWithText(appString(R.string.vl_copy_device_info)).assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            scrollToText("2021 款哈弗 H6 国潮版", listIndex = 0)
            val listBounds = compose.onNodeWithText("2021 款哈弗 H6 国潮版").assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            assertTrue("Expected right detail pane to sit right of left list pane", copyBounds.left > listBounds.right)

            scrollToText(appString(R.string.vl_tab_quick), listIndex = -1)
            compose.onNodeWithText(appString(R.string.vl_tab_quick)).assertIsDisplayed()
        }
    }

    @Test
    fun realMainActivityTabOpensVehicleLibraryOffline() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        ParcelFileDescriptor.AutoCloseInputStream(
            automation.executeShellCommand("am start -f 0x10008000 -n $mainActivityComponent"),
        ).use { it.readBytes() }
        compose.waitUntil(10_000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithContentDescription(appString(R.string.nav_vehicle_library)).performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("2021 款哈弗 H6 国潮版", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(appString(R.string.vl_title)).assertIsDisplayed()
        compose.onAllNodes(hasText("2021 款哈弗 H6 国潮版", substring = true)).onFirst().assertIsDisplayed()
        compose.onAllNodes(hasText("2026 款第二代长安 X5 PLUS 1.5T 卓越 PRO", substring = true)).onFirst().assertIsDisplayed()
    }
}
