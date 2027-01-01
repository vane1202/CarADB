package com.sky22333.skyadb.ui

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.view.ViewTreeObserver
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.sky22333.skyadb.R
import com.sky22333.skyadb.ui.apps.AppsScreen
import com.sky22333.skyadb.ui.ai.AiScreen
import com.sky22333.skyadb.ui.ai.AiSettingsScreen
import com.sky22333.skyadb.ai.AiViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sky22333.skyadb.ui.components.AppIcons
import com.sky22333.skyadb.ui.device.DeviceScreen
import com.sky22333.skyadb.ui.diagnostics.DiagnosticLogScreen
import com.sky22333.skyadb.ui.discovery.DeviceDiscoveryScreen
import com.sky22333.skyadb.ui.download.OnlineDownloadScreen
import com.sky22333.skyadb.ui.files.FileTransferScreen
import com.sky22333.skyadb.ui.home.HomeScreen
import com.sky22333.skyadb.ui.install.InstallApkScreen
import com.sky22333.skyadb.ui.localapps.LocalAppsScreen
import com.sky22333.skyadb.ui.logs.SystemLogScreen
import com.sky22333.skyadb.ui.mirror.MirrorScreen
import com.sky22333.skyadb.ui.pairing.PairingScreen
import com.sky22333.skyadb.ui.performance.PerformanceScreen
import com.sky22333.skyadb.ui.vehicle.center.VehicleCenterScreen
import com.sky22333.skyadb.ui.remote.RemoteControlScreen
import com.sky22333.skyadb.ui.screenshot.ScreenshotScreen
import com.sky22333.skyadb.ui.settings.SettingsScreen
import com.sky22333.skyadb.ui.shell.ShellScreen
import com.sky22333.skyadb.ui.vehicle.CarLaunchersScreen
import com.sky22333.skyadb.ui.vehicle.VehicleLibraryScreen
import kotlinx.serialization.Serializable
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Messages
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Serializable
private data class Route(val name: String) : NavKey

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TabBackHandler(enabled: Boolean, onBack: () -> Unit) {
    val state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(state = state, isBackEnabled = enabled && !WindowInsets.isImeVisible, onBackCompleted = onBack)
}

@Composable
fun AdbManagerApp(aiViewModel: AiViewModel? = null, aiListState: LazyListState = rememberLazyListState()) {
    val stack = rememberNavBackStack<Route>(Route(RootRoute))
    var selectedTab by rememberSaveable { mutableStateOf(AppDestination.Home.route) }
    val current = (stack.lastOrNull() as? Route)?.name ?: RootRoute
    val showBottomBar = current == RootRoute
    val aiFollowsBottom = rememberSaveable { mutableStateOf(true) }
    var aiVisited by rememberSaveable { mutableStateOf(selectedTab == AppDestination.Ai.route) }
    val sharedAiViewModel = if (aiVisited) aiViewModel ?: viewModel<AiViewModel>() else null
    val showNavigation = showBottomBar
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val pageFocusRequester = remember { FocusRequester() }
    val activity = LocalActivity.current
    val systemBarBackground = when (current) {
        MirrorRoute -> Color.Black
        AppDestination.Files.route -> MiuixTheme.colorScheme.surface
        else -> MiuixTheme.colorScheme.background
    }
    val lightSystemBarIcons = current != MirrorRoute && MiuixTheme.colorScheme.background.luminance() > 0.5f
    val darkHeroActive = current in setOf(
        PerformanceRoute,
        AppDestination.Apps.route,
        VehicleCenterRoute,
        AppDestination.Shell.route,
    ) || (
        current == RootRoute && selectedTab in setOf(
            AppDestination.Home.route,
            AppDestination.Device.route,
            AppDestination.VehicleLibrary.route,
            AppDestination.Ai.route,
            AppDestination.Settings.route,
        )
    )
    val lightStatusBarIcons = lightSystemBarIcons && !darkHeroActive
    val configuration = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val windowFocused = LocalWindowInfo.current.isWindowFocused

    fun applySystemBarAppearance() {
        activity?.window?.let { window ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            window.decorView.setBackgroundColor(systemBarBackground.toArgb())
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = lightStatusBarIcons
                isAppearanceLightNavigationBars = lightSystemBarIcons
            }
        }
    }

    SideEffect {
        applySystemBarAppearance()
    }
    DisposableEffect(
        activity,
        lifecycleOwner,
        systemBarBackground,
        lightStatusBarIcons,
        lightSystemBarIcons,
        configuration,
        windowFocused,
    ) {
        applySystemBarAppearance()
        val window = activity?.window
        val decorView = window?.decorView
        val focusListener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            if (hasFocus) applySystemBarAppearance()
        }
        val layoutListener = ViewTreeObserver.OnGlobalLayoutListener {
            applySystemBarAppearance()
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                applySystemBarAppearance()
            }
        }
        decorView?.viewTreeObserver?.addOnWindowFocusChangeListener(focusListener)
        decorView?.viewTreeObserver?.addOnGlobalLayoutListener(layoutListener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            if (decorView?.viewTreeObserver?.isAlive == true) {
                decorView.viewTreeObserver.removeOnWindowFocusChangeListener(focusListener)
                decorView.viewTreeObserver.removeOnGlobalLayoutListener(layoutListener)
            }
        }
    }
    var homeHost by rememberSaveable { mutableStateOf("") }
    var homePort by rememberSaveable { mutableStateOf("") }
    var pairingHost by rememberSaveable { mutableStateOf("") }
    var pairingPort by rememberSaveable { mutableStateOf("") }
    var pendingVehicleLibraryId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingVehicleReturnStepId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingVehicleReturnTab by rememberSaveable { mutableStateOf<Int?>(null) }
    var vehicleLibraryDetailOpen by rememberSaveable { mutableStateOf(false) }
    var returnVehicleProfileId by rememberSaveable { mutableStateOf<String?>(null) }
    var returnVehicleProfileTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var returnVehicleStepId by rememberSaveable { mutableStateOf<String?>(null) }
    var returnVehicleTab by rememberSaveable { mutableIntStateOf(0) }
    var vehicleCenterInitialTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(current, selectedTab) {
        focusManager.clearFocus(force = true)
        pageFocusRequester.requestFocus()
        keyboard?.hide()
    }

    fun selectTab(route: String) {
        if (route == AppDestination.Ai.route) aiVisited = true
        selectedTab = route
    }
    fun navigate(route: String) {
        val key = Route(route)
        val index = stack.indexOf(key)
        if (index >= 0) {
            while (stack.lastIndex > index) stack.removeAt(stack.lastIndex)
        } else {
            stack.add(key)
        }
    }
    fun back() {
        val topRoute = (stack.lastOrNull() as? Route)?.name
        if (topRoute == RootRoute) {
            if (selectedTab == AppDestination.Home.route) activity?.finish()
            else selectTab(AppDestination.Home.route)
        } else if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
        }
    }

    val interceptTabBack = showBottomBar &&
        selectedTab != AppDestination.Home.route &&
        !(selectedTab == AppDestination.VehicleLibrary.route && vehicleLibraryDetailOpen)
    TabBackHandler(interceptTabBack) { selectTab(AppDestination.Home.route) }

    val bottomNavigationHeight = 60.dp
    Scaffold(
        modifier = Modifier.focusRequester(pageFocusRequester).focusable(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MiuixTheme.colorScheme.background,
        bottomBar = {
            AnimatedVisibility(
                visible = showNavigation,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(120)),
            ) {
                CarAdbBottomNavigationBar(
                    selectedRoute = selectedTab,
                    onSelect = ::selectTab,
                )
            }
        },
    ) { _ ->
        val systemBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val rootBottomPadding = bottomNavigationHeight + systemBottom
        Box(Modifier.fillMaxSize()) {
        if (aiVisited) {
            val chatVisible = selectedTab == AppDestination.Ai.route && current == RootRoute
            val chatAlpha by animateFloatAsState(if (chatVisible) 1f else 0f, tween(220), label = "chat-tab")
            Box(Modifier.fillMaxSize().zIndex(if (chatVisible) 1f else -1f).alpha(chatAlpha)
                .then(if (!chatVisible) Modifier.clearAndSetSemantics {} else Modifier)
                .windowInsetsPadding(
                    if (chatVisible) WindowInsets.ime.union(WindowInsets(bottom = rootBottomPadding))
                    else WindowInsets(bottom = rootBottomPadding)
                )
                .background(MiuixTheme.colorScheme.background)) {
                AiScreen(viewModel = checkNotNull(sharedAiViewModel), onSettingsClick = { navigate(AiSettingsRoute) },
                    listState = aiListState, followState = aiFollowsBottom, visible = chatVisible)
            }
        }
        NavDisplay(
            backStack = stack,
            onBack = ::back,
            modifier = Modifier.fillMaxSize(),
            transition = PageTransition,
            effects = NavDisplayEffects(enableCornerClip = false, dimAmount = 0f),
        ) {
            entry<Route> { route ->
                val pageModifier = Modifier.fillMaxSize().background(
                    when (route.name) {
                        MirrorRoute -> Color.Black
                        AppDestination.Files.route -> MiuixTheme.colorScheme.surface
                        RootRoute -> Color.Transparent
                        else -> MiuixTheme.colorScheme.background
                    },
                ).then(
                    if (route.name != RootRoute && route.name != MirrorRoute) Modifier.navigationBarsPadding() else Modifier,
                )
                Box(pageModifier) {
                when (route.name) {
                    RootRoute -> Crossfade(
                        targetState = selectedTab,
                        animationSpec = tween(220),
                        modifier = Modifier.fillMaxSize(),
                        label = "bottom-tab",
                    ) { tab ->
                        Box(Modifier.fillMaxSize().then(
                            if (tab == AppDestination.Ai.route) Modifier.windowInsetsPadding(
                                WindowInsets.ime.union(WindowInsets(bottom = rootBottomPadding))
                            ) else Modifier.padding(bottom = rootBottomPadding)
                        ).background(if (tab == AppDestination.Ai.route) Color.Transparent else MiuixTheme.colorScheme.background)) {
                            when (tab) {
                                AppDestination.Home.route -> HomeScreen(
                                    bottomPadding = 0.dp,
                                    onPairingClick = { navigate(AppDestination.Pairing.route) },
                                    onDiscoveryClick = { navigate(AppDestination.Discovery.route) },
                                    onVehicleCenterClick = {
                                        vehicleCenterInitialTab = 0
                                        navigate(VehicleCenterRoute)
                                    },
                                    onPerformanceClick = { navigate(PerformanceRoute) },
                                    onAppsClick = { navigate(AppDestination.Apps.route) },
                                    onFullscreenClick = {
                                        vehicleCenterInitialTab = 1
                                        navigate(VehicleCenterRoute)
                                    },
                                    onShellClick = { navigate(AppDestination.Shell.route) },
                                    onDiagnosticsClick = { navigate(DiagnosticsRoute) },
                                    onOpenDeviceClick = { selectTab(AppDestination.Device.route) },
                                    onOpenVehicleLibrary = { profileId ->
                                        if (profileId.isNotBlank()) {
                                            pendingVehicleLibraryId = profileId
                                        }
                                        selectTab(AppDestination.VehicleLibrary.route)
                                    },
                                    discoveredHost = homeHost,
                                    discoveredPort = homePort,
                                    onDiscoveredEndpointConsumed = { homeHost = ""; homePort = "" },
                                    returnVehicleProfileTitle = returnVehicleProfileTitle,
                                    onReturnToVehicleLibrary = {
                                        val targetId = returnVehicleProfileId
                                        val targetStep = returnVehicleStepId
                                        val targetTab = returnVehicleTab
                                        returnVehicleProfileId = null
                                        returnVehicleProfileTitle = null
                                        returnVehicleStepId = null
                                        returnVehicleTab = 0
                                        if (!targetId.isNullOrBlank()) {
                                            pendingVehicleLibraryId = targetId
                                            pendingVehicleReturnStepId = targetStep
                                            pendingVehicleReturnTab = targetTab
                                            vehicleLibraryDetailOpen = true
                                        }
                                        selectTab(AppDestination.VehicleLibrary.route)
                                    },
                                )
                                AppDestination.Device.route -> DeviceScreen(
                                    bottomPadding = 0.dp,
                                    onGoConnectClick = { selectTab(AppDestination.Home.route) },
                                    onAppsClick = { navigate(AppDestination.Apps.route) },
                                    onLocalAppsClick = { navigate(AppDestination.LocalApps.route) },
                                    onInstallClick = { navigate(AppDestination.Install.route) },
                                    onDownloadClick = { navigate(AppDestination.Download.route) },
                                    onFilesClick = { navigate(AppDestination.Files.route) },
                                    onScreenshotClick = { navigate(AppDestination.Screenshot.route) },
                                    onShellClick = { navigate(AppDestination.Shell.route) },
                                    onRemoteClick = { navigate(RemoteRoute) },
                                    onMirrorClick = { navigate(MirrorRoute) },
                                    onLogsClick = { navigate(LogsRoute) },
                                    onPerformanceClick = { navigate(PerformanceRoute) },
                                    onVehicleCenterClick = {
                                        vehicleCenterInitialTab = 0
                                        navigate(VehicleCenterRoute)
                                    },
                                    onOpenVehicleLibrary = { profileId ->
                                        if (profileId.isNotBlank()) {
                                            pendingVehicleLibraryId = profileId
                                        }
                                        selectTab(AppDestination.VehicleLibrary.route)
                                    },
                                )
                                AppDestination.VehicleLibrary.route -> VehicleLibraryScreen(
                                    bottomPadding = 0.dp,
                                    initialProfileId = pendingVehicleLibraryId,
                                    initialStepId = pendingVehicleReturnStepId,
                                    initialTab = pendingVehicleReturnTab,
                                    onInitialProfileConsumed = {
                                        pendingVehicleLibraryId = null
                                        pendingVehicleReturnStepId = null
                                        pendingVehicleReturnTab = null
                                    },
                                    narrowDetailOpen = vehicleLibraryDetailOpen,
                                    onNarrowDetailVisibleChanged = { vehicleLibraryDetailOpen = it },
                                    onGoConnectClick = { profileId, profileTitle, fromStepId ->
                                        // Keep selected profile, step anchor & tab so returning restores exact guide spot.
                                        returnVehicleProfileId = profileId
                                        returnVehicleProfileTitle = profileTitle
                                        returnVehicleStepId = fromStepId
                                        returnVehicleTab = 0
                                        selectTab(AppDestination.Home.route)
                                    },
                                    onOpenDeviceClick = { selectTab(AppDestination.Device.route) },
                                    onOpenLaunchersClick = { navigate(CarLaunchersRoute) },
                                    onOpenDiagnosticsClick = { navigate(DiagnosticsRoute) },
                                )
                                AppDestination.Settings.route -> SettingsScreen(
                                    bottomPadding = 0.dp,
                                    onDiagnosticsClick = { navigate(DiagnosticsRoute) },
                                )
                                AppDestination.Ai.route -> Unit
                            }
                        }
                    }
                    AiSettingsRoute -> AiSettingsScreen(viewModel = checkNotNull(sharedAiViewModel), onDismiss = ::back)
                    AppDestination.Pairing.route -> PairingScreen(
                        bottomPadding = 0.dp,
                        onBackClick = ::back,
                        onContinueToConnect = { host, port ->
                            homeHost = host
                            homePort = port?.toString().orEmpty()
                            selectTab(AppDestination.Home.route)
                            while (stack.size > 1) {
                                stack.removeAt(stack.lastIndex)
                            }
                        },
                        discoveredHost = pairingHost,
                        discoveredPort = pairingPort,
                        onDiscoveredEndpointConsumed = { pairingHost = ""; pairingPort = "" },
                    )
                    AppDestination.Discovery.route -> DeviceDiscoveryScreen(
                        bottomPadding = 0.dp,
                        onBackClick = ::back,
                        onUseEndpoint = { host, port ->
                            if ((stack.getOrNull(stack.lastIndex - 1) as? Route)?.name == AppDestination.Pairing.route) {
                                pairingHost = host; pairingPort = port.toString()
                            } else {
                                homeHost = host; homePort = port.toString()
                            }
                            back()
                        },
                        onPairEndpoint = { host, port ->
                            pairingHost = host; pairingPort = port.toString()
                            navigate(AppDestination.Pairing.route)
                        },
                    )
                    AppDestination.Shell.route -> ShellScreen(
                        bottomPadding = 0.dp,
                        onBackClick = ::back,
                        onGoConnectClick = {
                            selectTab(AppDestination.Home.route)
                            while (stack.size > 1) stack.removeAt(stack.lastIndex)
                        },
                    )
                    AppDestination.Apps.route -> AppsScreen(
                        bottomPadding = 0.dp,
                        onBackClick = ::back,
                        onGoConnectClick = {
                            selectTab(AppDestination.Home.route)
                            while (stack.size > 1) stack.removeAt(stack.lastIndex)
                        },
                    )
                    AppDestination.LocalApps.route -> LocalAppsScreen(bottomPadding = 0.dp, onBackClick = ::back)
                    AppDestination.Download.route -> OnlineDownloadScreen(bottomPadding = 0.dp, onBackClick = ::back)
                    AppDestination.Install.route -> InstallApkScreen(bottomPadding = 0.dp, onBackClick = ::back)
                    AppDestination.Files.route -> FileTransferScreen(bottomPadding = 0.dp, onBackClick = ::back)
                    AppDestination.Screenshot.route -> ScreenshotScreen(bottomPadding = 0.dp, onBackClick = ::back)
                    RemoteRoute -> RemoteControlScreen(bottomPadding = 0.dp, onBackClick = ::back)
                    MirrorRoute -> MirrorScreen(onBackClick = ::back)
                    LogsRoute -> SystemLogScreen(bottomPadding = 0.dp, onBackClick = ::back)
                    PerformanceRoute -> PerformanceScreen(
                        bottomPadding = 0.dp,
                        onBackClick = ::back,
                        onGoConnectClick = {
                            selectTab(AppDestination.Home.route)
                            while (stack.size > 1) stack.removeAt(stack.lastIndex)
                        },
                    )
                    VehicleCenterRoute -> VehicleCenterScreen(
                        bottomPadding = 0.dp,
                        initialTab = vehicleCenterInitialTab,
                        onBackClick = ::back,
                        onGoConnectClick = {
                            selectTab(AppDestination.Home.route)
                            while (stack.size > 1) stack.removeAt(stack.lastIndex)
                        },
                        onOpenVehicleLibrary = { profileId ->
                            pendingVehicleLibraryId = profileId
                            selectTab(AppDestination.VehicleLibrary.route)
                            while (stack.size > 1) stack.removeAt(stack.lastIndex)
                        },
                    )
                    CarLaunchersRoute -> CarLaunchersScreen(bottomPadding = 0.dp, onBackClick = ::back)
                    DiagnosticsRoute -> DiagnosticLogScreen(bottomPadding = 0.dp, onBackClick = ::back)
                }
                }
            }
        }
        }
    }
}

@Composable
private fun CarAdbBottomNavigationBar(
    selectedRoute: String,
    onSelect: (String) -> Unit,
) {
    val colors = CarAdbTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(color = colors.border, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            bottomDestinations.forEach { destination ->
                val selected = selectedRoute == destination.route
                val itemColor = if (selected) colors.accentText else colors.text2
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(destination.route) },
                        )
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) colors.accentContainer else Color.Transparent)
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = stringResource(destination.labelRes),
                            tint = if (selected) colors.accent else colors.text2,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = stringResource(destination.labelRes),
                        color = itemColor,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private val bottomDestinations = listOf(
    BottomDestination(AppDestination.Home.route, R.string.nav_devices, AppIcons.Device),
    BottomDestination(AppDestination.Device.route, R.string.nav_details, MiuixIcons.GridView),
    BottomDestination(AppDestination.VehicleLibrary.route, R.string.nav_vehicle_library, AppIcons.CarLibrary),
    BottomDestination(AppDestination.Ai.route, R.string.ai_nav, MiuixIcons.Messages),
    BottomDestination(AppDestination.Settings.route, R.string.nav_settings, MiuixIcons.Settings),
)

private data class BottomDestination(
    val route: String,
    @param:StringRes val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private sealed class AppDestination(val route: String) {
    data object Home : AppDestination("home")
    data object Device : AppDestination("device")
    data object VehicleLibrary : AppDestination("vehicle_library")
    data object Ai : AppDestination("ai")
    data object Settings : AppDestination("settings")
    data object Pairing : AppDestination("pairing")
    data object Discovery : AppDestination("discovery")
    data object Shell : AppDestination("shell")
    data object Apps : AppDestination("apps")
    data object LocalApps : AppDestination("local_apps")
    data object Download : AppDestination("download")
    data object Install : AppDestination("install")
    data object Files : AppDestination("files")
    data object Screenshot : AppDestination("screenshot")
}

private const val RootRoute = "root"
private val PageTransition = object : NavTransition by NavTransitions.MiuixDefault {
    override val motion = NavMotion(
        commit = NavSettleSpec.Spring(stiffness = 600f),
        cancel = NavSettleSpec.Spring(stiffness = 600f),
        programmatic = (NavMotion.Default.programmatic as NavSettleSpec.Tween).copy(durationMillis = 220),
    )
}
private const val AiSettingsRoute = "ai-settings"
private const val RemoteRoute = "remote"
private const val MirrorRoute = "mirror"
private const val LogsRoute = "logs"
private const val PerformanceRoute = "performance"
private const val VehicleCenterRoute = "vehicle-center"
private const val CarLaunchersRoute = "car-launchers"
private const val DiagnosticsRoute = "diagnostics"
