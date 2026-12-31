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
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sky22333.skyadb.MainActivity
import com.sky22333.skyadb.R
import com.sky22333.skyadb.ai.AiViewModel
import com.sky22333.skyadb.ai.testAiStore
import com.sky22333.skyadb.i18n.appString
import com.sky22333.skyadb.ui.ai.AiScreen
import com.sky22333.skyadb.ui.apps.AppsContent
import com.sky22333.skyadb.ui.apps.AppsUiState
import com.sky22333.skyadb.ui.components.HalcyonRecessedPanel
import com.sky22333.skyadb.ui.theme.AdbManagerTheme
import com.sky22333.skyadb.ui.vehicle.center.VehicleCenterContent
import com.sky22333.skyadb.ui.vehicle.center.VehicleCenterUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text

@RunWith(AndroidJUnit4::class)
class ShortLandscapeRepairUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun offlineAppsAndVehicleCenterGoConnectReachableIn640x320At130Percent() {
        val showVc = mutableStateOf(false)
        val darkTheme = mutableStateOf(true)
        var appsConnectClicks = 0
        var vcConnectClicks = 0

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f)) {
                        AdbManagerTheme(darkTheme = darkTheme.value) {
                            Scaffold {
                                // Simulate 640x320 dp short landscape minus system nav bar (~272 dp usable height)
                                Box(Modifier.requiredSize(640.dp, 272.dp)) {
                                    if (!showVc.value) {
                                        AppsContent(
                                            uiState = AppsUiState(connected = false),
                                            onBackClick = {},
                                            onGoConnectClick = { appsConnectClicks++ },
                                            onQueryChanged = {},
                                            onFilterChanged = {},
                                            onRefreshClick = {},
                                            loadIcon = { null },
                                            onLaunchClick = {},
                                            onStopClick = {},
                                            onSetEnabledClick = { _, _ -> },
                                            onExportClick = {},
                                            onUninstallClick = {},
                                            onCancelPendingAction = {},
                                            onConfirmPendingAction = {},
                                        )
                                    } else {
                                        VehicleCenterContent(
                                            uiState = VehicleCenterUiState(connected = false),
                                            onBackClick = {},
                                            onGoConnectClick = { vcConnectClicks++ },
                                            onRefresh = {},
                                            onSelectTab = {},
                                            onSelectAppFilter = {},
                                            onAppQueryChange = {},
                                            onLaunchHelper = {},
                                            onOpenVehicleLibrary = {},
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            compose.onNodeWithText(appString(R.string.apps_offline_title)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("apps_offline_go_connect").performScrollTo().assertIsDisplayed().performClick()
            assertEquals(1, appsConnectClicks)

            compose.runOnIdle { showVc.value = true }
            compose.onNodeWithText(appString(R.string.vc_disconnected_title)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("vc_offline_go_connect").performScrollTo().assertIsDisplayed().performClick()
            assertEquals(1, vcConnectClicks)
        }
    }

    @Test
    fun aiComposerRemainsEditableWithFullHeightInShortLandscapeAboveIme() {
        val vm = AiViewModel(testAiStore())
        runBlocking { withTimeout(10_000) { vm.uiState.first { !it.historyLoading } } }
        val viewportHeight = mutableStateOf(115.dp) // 640x320 dp above real LatinIME

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f)) {
                        AdbManagerTheme {
                            Scaffold {
                                Box(Modifier.requiredSize(640.dp, viewportHeight.value)) {
                                    AiScreen(viewModel = vm)
                                }
                            }
                        }
                    }
                }
            }

            val inputNode = compose.onNodeWithTag("ai_composer_input")
            inputNode.assertIsDisplayed()
            val bounds = inputNode.fetchSemanticsNode().boundsInRoot
            assertTrue("Composer must not be squished into a thin line: height=${bounds.height}", bounds.height >= 48f)
            inputNode.performTextReplacement("CarADBtest\nline2")
            compose.waitUntil(5_000) { vm.uiState.value.draft == "CarADBtest\nline2" }
            compose.onNodeWithContentDescription(appString(R.string.ai_attach)).assertIsDisplayed().assertIsEnabled()
            compose.onNodeWithContentDescription(appString(R.string.ai_send)).assertIsDisplayed().assertIsEnabled()

            // Expand back (keyboard closed) -> draft preserved and top bar restored
            compose.runOnIdle { viewportHeight.value = 320.dp }
            compose.onNodeWithText(appString(R.string.ai_title)).assertIsDisplayed()
            assertEquals("CarADBtest\nline2", vm.uiState.value.draft)
        }
    }

    @Test
    fun recessedPanelHeaderStacksMetaAt320dpLargeFontSoEnglishTitleNeverTruncates() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f)) {
                        AdbManagerTheme {
                            Box(Modifier.requiredSize(320.dp, 240.dp)) {
                                HalcyonRecessedPanel(
                                    title = "Connection methods",
                                    meta = "USB OTG · Wireless ADB",
                                ) {
                                    Text("Body")
                                }
                            }
                        }
                    }
                }
            }

            val titleBounds = compose.onNodeWithText("Connection methods").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val metaBounds = compose.onNodeWithText("USB OTG · Wireless ADB").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Title should have full width above stacked meta at 320dp @ 1.3x: title=$titleBounds meta=$metaBounds",
                metaBounds.top >= titleBounds.bottom - 2f && titleBounds.width >= 150f,
            )
        }
    }
}
