package com.sky22333.skyadb.ui.device

import android.content.ClipData
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sky22333.skyadb.AppServices
import com.sky22333.skyadb.R
import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.command.CommandRisk
import com.sky22333.skyadb.diagnostics.HeartbeatMetrics
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.model.FastbootDeviceSummary
import com.sky22333.skyadb.model.OperationStatus
import com.sky22333.skyadb.model.RebootMode
import com.sky22333.skyadb.ui.components.AppIcons
import com.sky22333.skyadb.ui.components.Button
import com.sky22333.skyadb.ui.components.CarAdbRiskBadge
import com.sky22333.skyadb.ui.components.EmptyState
import com.sky22333.skyadb.ui.components.HalcyonCurvedHeroBackdrop
import com.sky22333.skyadb.ui.components.HalcyonEditorialTile
import com.sky22333.skyadb.ui.components.HalcyonHeroIconButton
import com.sky22333.skyadb.ui.components.HalcyonMetricRing
import com.sky22333.skyadb.ui.components.HalcyonPillButton
import com.sky22333.skyadb.ui.components.HalcyonRecessedPanel
import com.sky22333.skyadb.ui.components.HalcyonStatusBarSpacer
import com.sky22333.skyadb.ui.components.HalcyonStatusPill
import com.sky22333.skyadb.ui.components.PopupAnchor
import com.sky22333.skyadb.ui.state.ConnectionStatusKind
import com.sky22333.skyadb.ui.state.DeviceSessionPresentation
import com.sky22333.skyadb.ui.state.DeviceSessionPresentationMapper
import com.sky22333.skyadb.ui.state.VehicleMatchStatusKind
import com.sky22333.skyadb.ui.state.VehicleReadStatusKind
import com.sky22333.skyadb.ui.theme.AdbManagerTheme
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import com.sky22333.skyadb.vehicle.VehicleReadState
import com.sky22333.skyadb.vehicle.VehicleSessionState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Download
import top.yukonga.miuix.kmp.icon.extended.Folder
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Notes
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.icon.extended.ScreenCapture
import top.yukonga.miuix.kmp.icon.extended.ScreenMirroring
import top.yukonga.miuix.kmp.menu.OverlayIconDropdownMenu
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun DeviceScreen(
    bottomPadding: Dp = 0.dp,
    onGoConnectClick: () -> Unit = {},
    onAppsClick: () -> Unit = {},
    onLocalAppsClick: () -> Unit = {},
    onInstallClick: () -> Unit = {},
    onDownloadClick: () -> Unit = {},
    onFilesClick: () -> Unit = {},
    onScreenshotClick: () -> Unit = {},
    onShellClick: () -> Unit = {},
    onRemoteClick: () -> Unit = {},
    onMirrorClick: () -> Unit = {},
    onLogsClick: () -> Unit = {},
    onPerformanceClick: () -> Unit = {},
    onVehicleCenterClick: () -> Unit = {},
    onOpenVehicleLibrary: ((String) -> Unit)? = null,
    viewModel: DeviceViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val vehicleState by viewModel.vehicleState.collectAsStateWithLifecycle()
    val readState by viewModel.readState.collectAsStateWithLifecycle()
    val heartbeat by viewModel.heartbeatMetrics.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var fastbootPanel by rememberSaveable { mutableStateOf<FastbootPanel?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setForeground(true)
                Lifecycle.Event.ON_STOP -> viewModel.setForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.setForeground(false)
        }
    }

    DeviceContent(
        bottomPadding = bottomPadding,
        uiState = uiState,
        onGoConnectClick = onGoConnectClick,
        onAppsClick = onAppsClick,
        onLocalAppsClick = onLocalAppsClick,
        onInstallClick = onInstallClick,
        onDownloadClick = onDownloadClick,
        onFilesClick = onFilesClick,
        onScreenshotClick = onScreenshotClick,
        onShellClick = onShellClick,
        onRemoteClick = onRemoteClick,
        onMirrorClick = onMirrorClick,
        onLogsClick = onLogsClick,
        onPerformanceClick = onPerformanceClick,
        onVehicleCenterClick = onVehicleCenterClick,
        onRefreshClick = {
            viewModel.refreshDeviceInfo()
            if (uiState.sessionKind != AdbSessionKind.UsbFastboot && vehicleState.sessionId != null) {
                viewModel.refreshVehicle()
            }
        },
        onReboot = viewModel::reboot,
        onFastbootAction = { fastbootPanel = it },
        vehicleState = vehicleState,
        readState = readState,
        onVehicleRefresh = viewModel::refreshVehicle,
        onOpenVehicleLibrary = onOpenVehicleLibrary,
        heartbeat = heartbeat,
    )
    FastbootActions(
        panel = fastbootPanel,
        currentSlot = uiState.fastbootSummary?.values?.get("current-slot"),
        onClosed = { fastbootPanel = null },
        onRefresh = viewModel::refreshDeviceInfo,
    )
}

@Composable
internal fun DeviceContent(
    bottomPadding: Dp = 0.dp,
    uiState: DeviceUiState,
    onGoConnectClick: () -> Unit = {},
    onAppsClick: () -> Unit,
    onLocalAppsClick: () -> Unit,
    onInstallClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onFilesClick: () -> Unit,
    onScreenshotClick: () -> Unit,
    onShellClick: () -> Unit,
    onRemoteClick: () -> Unit,
    onMirrorClick: () -> Unit,
    onLogsClick: () -> Unit,
    onPerformanceClick: () -> Unit = {},
    onVehicleCenterClick: () -> Unit = {},
    onRefreshClick: () -> Unit,
    onReboot: (RebootMode) -> Unit,
    onFastbootAction: (FastbootPanel) -> Unit = {},
    vehicleState: VehicleSessionState = VehicleSessionState(),
    readState: VehicleReadState? = null,
    onVehicleRefresh: () -> Unit = {},
    onOpenVehicleLibrary: ((String) -> Unit)? = null,
    heartbeat: HeartbeatMetrics = HeartbeatMetrics(),
) {
    val colors = CarAdbTheme.colors
    val isConnected = uiState.connectionState == ConnectionState.Connected
    val isFastboot = isConnected && uiState.sessionKind == AdbSessionKind.UsbFastboot

    var showInfoDialog by rememberSaveable { mutableStateOf(false) }
    var specsExpanded by rememberSaveable { mutableStateOf(false) }
    var showVehicleProbe by remember(vehicleState.sessionId) { mutableStateOf(false) }
    var pendingRebootMode by rememberSaveable { mutableStateOf<RebootMode?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(uiState.connectionState) {
        if (!isConnected) {
            showInfoDialog = false
            pendingRebootMode = null
        }
    }

    val hasRealHeartbeat = DeviceConsoleMetrics.hasRealHeartbeatSample(
        heartbeat = heartbeat,
        isConnected = isConnected && !isFastboot,
        activeSessionId = vehicleState.sessionId,
    )

    LaunchedEffect(hasRealHeartbeat, heartbeat.connectedAtMillis) {
        if (hasRealHeartbeat && heartbeat.connectedAtMillis != null) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }

    // Observe offline vehicle library catalog when connected via ADB
    var catalogLoaded by remember { mutableStateOf(false) }
    val profiles = if (isConnected && !isFastboot && onOpenVehicleLibrary != null) {
        LaunchedEffect(Unit) {
            AppServices.vehicleLibraryRepository.loadIfNeeded()
            catalogLoaded = true
        }
        val catalog by AppServices.vehicleLibraryRepository.catalog.collectAsStateWithLifecycle()
        if (catalog.profiles.isNotEmpty()) catalogLoaded = true
        catalog.profiles
    } else {
        emptyList()
    }

    val presentation = remember(
        uiState.connectionState,
        uiState.sessionKind,
        uiState.deviceName,
        uiState.info,
        uiState.fastbootSummary,
        vehicleState.sessionId,
        vehicleState.snapshot,
        readState,
        catalogLoaded,
        profiles,
    ) {
        val connKind = DeviceSessionPresentationMapper.resolveConnectionKind(
            isConnecting = false,
            isAuthFailed = false,
            isLostOrDisconnected = false,
            connectionState = uiState.connectionState,
            sessionKind = uiState.sessionKind,
        )
        DeviceSessionPresentationMapper.map(
            connectionKind = connKind,
            sessionKind = uiState.sessionKind,
            connectedDeviceName = uiState.deviceName,
            deviceInfo = uiState.info,
            fastbootProduct = uiState.fastbootSummary?.values?.get("product"),
            activeSessionId = vehicleState.sessionId,
            readState = readState,
            snapshot = vehicleState.snapshot,
            catalogLoaded = catalogLoaded,
            profiles = profiles,
        )
    }

    val snapshot = presentation.read.snapshot ?: vehicleState.snapshot
    val match = presentation.match

    val heroTitle = when {
        !isConnected -> uiState.deviceName
        isFastboot -> presentation.deviceDisplayName ?: uiState.deviceName
        match.isConfirmedMatch && !match.confirmedProfileTitle.isNullOrBlank() -> match.confirmedProfileTitle
        else -> uiState.deviceName
    }

    val heroSubtitle = when {
        !isConnected -> stringResource(R.string.device_offline_hero_subtitle)
        isFastboot -> buildList {
            uiState.fastbootSummary?.values?.get("current-slot")?.takeIf { it.isNotBlank() }?.let { add("Slot $it") }
            add("USB OTG")
            uiState.fastbootSummary?.values?.get("is-userspace")?.let {
                add(if (it == "yes") "fastbootd" else "Bootloader")
            }
        }.joinToString(" · ")
        else -> buildList {
            if (match.isConfirmedMatch && !match.confirmedProfileId.isNullOrBlank()) {
                add(match.confirmedProfileId)
            }
            val modelText = DeviceSessionPresentationMapper.formatValueOrDash(snapshot?.model ?: uiState.info.model)
            if (modelText != "—" && modelText != uiState.deviceName) add(modelText)
            val androidVer = DeviceSessionPresentationMapper.formatValueOrDash(snapshot?.androidVersion ?: uiState.info.androidVersion)
            val sdkVer = snapshot?.sdk?.toString()
                ?: DeviceSessionPresentationMapper.formatValueOrDash(uiState.info.sdk).takeIf { it != "—" }
            if (androidVer != "—") add("Android $androidVer")
            if (sdkVer != null) add("SDK $sdkVer")
        }.take(4).joinToString(" · ").ifBlank { stringResource(R.string.device_connect_hint) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        HalcyonStatusBarSpacer()

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = AppDimens.ScreenPadding + bottomPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Curved Dark Halcyon Hero + Overlapping Recessed Overview Panel
            item(key = "hero_and_overview") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    HalcyonCurvedHeroBackdrop(height = 194.dp)

                    Column(modifier = Modifier.fillMaxWidth()) {
                        HalcyonHeroHeader(
                            uiState = uiState,
                            heroTitle = heroTitle,
                            heroSubtitle = heroSubtitle,
                            elapsedMillis = snapshot?.elapsedMillis?.takeIf { it > 0L },
                            onTitleClick = if (isConnected) {
                                {
                                    showInfoDialog = true
                                    onRefreshClick()
                                }
                            } else null,
                            onRefreshClick = onRefreshClick,
                            onRebootSelected = { pendingRebootMode = it },
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        HalcyonRecessedPanel(
                            title = stringResource(R.string.device_console_overview),
                            meta = when {
                                hasRealHeartbeat && heartbeat.lastLatencyMillis != null ->
                                    stringResource(R.string.device_console_latency_ms, heartbeat.lastLatencyMillis)
                                snapshot != null && snapshot.elapsedMillis > 0L ->
                                    stringResource(R.string.device_console_cached_ms, snapshot.elapsedMillis)
                                else -> null
                            },
                            modifier = Modifier.padding(horizontal = 12.dp),
                        ) {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val wideLayout = maxWidth >= 640.dp && hasRealHeartbeat
                                if (wideLayout) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        DeviceOverviewCard(
                                            uiState = uiState,
                                            presentation = presentation,
                                            vehicleState = vehicleState,
                                            specsExpanded = specsExpanded,
                                            onToggleSpecs = { specsExpanded = !specsExpanded },
                                            onGoConnectClick = onGoConnectClick,
                                            onVehicleCenterClick = onVehicleCenterClick,
                                            onOpenProfileClick = onOpenVehicleLibrary?.let { open ->
                                                val id = presentation.match.confirmedProfileId
                                                if (presentation.match.isConfirmedMatch && !id.isNullOrBlank()) {
                                                    { open(id) }
                                                } else if (presentation.match.kind == VehicleMatchStatusKind.POSSIBLE_CANDIDATES) {
                                                    { open("") }
                                                } else null
                                            },
                                            onToggleVehicleProbe = {
                                                showVehicleProbe = !showVehicleProbe
                                                if (showVehicleProbe && !vehicleState.loading && vehicleState.snapshot == null && !vehicleState.failed) {
                                                    onVehicleRefresh()
                                                }
                                            },
                                            onRetryRead = onVehicleRefresh,
                                            modifier = Modifier.weight(1.42f),
                                        )
                                        HeartbeatSnapshotCard(
                                            heartbeat = heartbeat,
                                            nowMillis = nowMillis,
                                            onPerformanceClick = onPerformanceClick,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        DeviceOverviewCard(
                                            uiState = uiState,
                                            presentation = presentation,
                                            vehicleState = vehicleState,
                                            specsExpanded = specsExpanded,
                                            onToggleSpecs = { specsExpanded = !specsExpanded },
                                            onGoConnectClick = onGoConnectClick,
                                            onVehicleCenterClick = onVehicleCenterClick,
                                            onOpenProfileClick = onOpenVehicleLibrary?.let { open ->
                                                val id = presentation.match.confirmedProfileId
                                                if (presentation.match.isConfirmedMatch && !id.isNullOrBlank()) {
                                                    { open(id) }
                                                } else if (presentation.match.kind == VehicleMatchStatusKind.POSSIBLE_CANDIDATES) {
                                                    { open("") }
                                                } else null
                                            },
                                            onToggleVehicleProbe = {
                                                showVehicleProbe = !showVehicleProbe
                                                if (showVehicleProbe && !vehicleState.loading && vehicleState.snapshot == null && !vehicleState.failed) {
                                                    onVehicleRefresh()
                                                }
                                            },
                                            onRetryRead = onVehicleRefresh,
                                        )
                                        if (hasRealHeartbeat) {
                                            HeartbeatSnapshotCard(
                                                heartbeat = heartbeat,
                                                nowMillis = nowMillis,
                                                onPerformanceClick = onPerformanceClick,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Reboot / Refresh error status banners
            if (uiState.rebootStatus != OperationStatus.Idle) {
                item(key = "reboot_status") {
                    Box(modifier = Modifier.padding(horizontal = AppDimens.ScreenPadding)) {
                        DeviceRefreshStatus(status = uiState.rebootStatus)
                    }
                }
            }
            if (!showInfoDialog && uiState.refreshStatus is OperationStatus.Failed) {
                item(key = "refresh_error") {
                    Box(modifier = Modifier.padding(horizontal = AppDimens.ScreenPadding)) {
                        DeviceRefreshStatus(status = uiState.refreshStatus)
                    }
                }
            }

            // Expandable Read-Only Vehicle Probe Drawer (preserves full VehicleInfoCard capabilities)
            if (isConnected && !isFastboot && vehicleState.sessionId != null) {
                item(key = "vehicle_probe") {
                    Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                        VehicleInfoCard(
                            state = vehicleState,
                            expanded = showVehicleProbe,
                            onToggle = {
                                showVehicleProbe = !showVehicleProbe
                                if (showVehicleProbe && !vehicleState.loading && vehicleState.snapshot == null && !vehicleState.failed) {
                                    onVehicleRefresh()
                                }
                            },
                            onRefresh = onVehicleRefresh,
                            onOpenVehicleLibrary = onOpenVehicleLibrary,
                        )
                    }
                }
            }

            // Panel 2: Editorial Action Tiles
            if (isFastboot) {
                item(key = "fastboot_actions") {
                    HalcyonRecessedPanel(
                        title = stringResource(R.string.fb_images),
                        meta = stringResource(R.string.fb_device),
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        EditorialActionGrid(
                            actions = listOf(
                                HalcyonActionSpec(
                                    title = stringResource(R.string.fb_flash),
                                    subtitle = stringResource(R.string.device_tile_fb_flash_desc),
                                    icon = AppIcons.Install,
                                    accent = true,
                                    onClick = { onFastbootAction(FastbootPanel.Flash) },
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.fb_boot),
                                    subtitle = stringResource(R.string.device_tile_fb_boot_desc),
                                    icon = AppIcons.Power,
                                    accent = true,
                                    onClick = { onFastbootAction(FastbootPanel.Boot) },
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.fb_archive),
                                    subtitle = stringResource(R.string.device_tile_fb_archive_desc),
                                    icon = MiuixIcons.Folder,
                                    onClick = { onFastbootAction(FastbootPanel.Archive) },
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.fb_slot),
                                    subtitle = stringResource(R.string.device_tile_fb_slot_desc),
                                    icon = MiuixIcons.GridView,
                                    onClick = {
                                        onFastbootAction(FastbootPanel.Slot)
                                        onRefreshClick()
                                    },
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.fastboot_console_title),
                                    subtitle = stringResource(R.string.device_tile_fb_shell_desc),
                                    icon = AppIcons.Terminal,
                                    onClick = onShellClick,
                                ),
                            ),
                        )
                    }
                }
            } else {
                item(key = "quick_actions") {
                    HalcyonRecessedPanel(
                        title = stringResource(R.string.device_console_tools),
                        meta = stringResource(R.string.device_console_tools_hint),
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        EditorialActionGrid(
                            actions = listOf(
                                HalcyonActionSpec(
                                    title = stringResource(R.string.action_apps),
                                    subtitle = stringResource(R.string.device_tile_apps_desc),
                                    icon = MiuixIcons.GridView,
                                    accent = true,
                                    onClick = onAppsClick,
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.action_vehicle_center),
                                    subtitle = stringResource(R.string.device_tile_center_desc),
                                    icon = AppIcons.CarLibrary,
                                    accent = true,
                                    onClick = onVehicleCenterClick,
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.action_performance),
                                    subtitle = stringResource(R.string.device_tile_perf_desc),
                                    icon = AppIcons.Performance,
                                    accent = true,
                                    onClick = onPerformanceClick,
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.nav_shell),
                                    subtitle = stringResource(R.string.device_tile_shell_desc),
                                    icon = AppIcons.Terminal,
                                    onClick = onShellClick,
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.action_file_manage),
                                    subtitle = stringResource(R.string.device_tile_files_desc),
                                    icon = MiuixIcons.Folder,
                                    onClick = onFilesClick,
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.action_install_apk),
                                    subtitle = stringResource(R.string.device_tile_install_desc),
                                    icon = AppIcons.Install,
                                    onClick = onInstallClick,
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.nav_screenshot),
                                    subtitle = stringResource(R.string.device_tile_screenshot_desc),
                                    icon = MiuixIcons.ScreenCapture,
                                    onClick = onScreenshotClick,
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.action_system_log),
                                    subtitle = stringResource(R.string.device_tile_logs_desc),
                                    icon = MiuixIcons.Notes,
                                    onClick = onLogsClick,
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.action_mirror),
                                    subtitle = stringResource(R.string.device_tile_mirror_desc),
                                    icon = MiuixIcons.ScreenMirroring,
                                    onClick = onMirrorClick,
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.action_remote),
                                    subtitle = stringResource(R.string.device_tile_remote_desc),
                                    icon = AppIcons.Remote,
                                    onClick = onRemoteClick,
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.nav_local_apps),
                                    subtitle = stringResource(R.string.device_tile_local_apps_desc),
                                    icon = AppIcons.DeviceApps,
                                    onClick = onLocalAppsClick,
                                ),
                                HalcyonActionSpec(
                                    title = stringResource(R.string.action_download_online),
                                    subtitle = stringResource(R.string.device_tile_download_desc),
                                    icon = MiuixIcons.Download,
                                    onClick = onDownloadClick,
                                ),
                            ),
                        )
                    }
                }
            }
        }
    }

    // Full-system-info dialog accessible from tapping hero title when connected
    DeviceInfoDialog(
        visible = showInfoDialog && isConnected,
        uiState = uiState,
        onDismiss = { showInfoDialog = false },
    )

    // R2 Confirmation Dialog for Reboot actions
    pendingRebootMode?.let { mode ->
        val modeLabel = stringResource(mode.label)
        WindowDialog(
            show = true,
            onDismissRequest = { pendingRebootMode = null },
            title = stringResource(R.string.device_console_reboot_confirm_title, modeLabel),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CarAdbRiskBadge(level = CommandRisk.R2)
                Text(
                    text = stringResource(R.string.device_console_reboot_confirm_body),
                    color = colors.text2,
                    style = MiuixTheme.textStyles.body2,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HalcyonPillButton(
                        text = stringResource(R.string.action_cancel),
                        primary = false,
                        onClick = { pendingRebootMode = null },
                        modifier = Modifier.weight(1f),
                    )
                    HalcyonPillButton(
                        text = stringResource(R.string.device_console_reboot_confirm_action),
                        primary = true,
                        onClick = {
                            pendingRebootMode = null
                            onReboot(mode)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HalcyonHeroHeader(
    uiState: DeviceUiState,
    heroTitle: String,
    heroSubtitle: String,
    elapsedMillis: Long?,
    onTitleClick: (() -> Unit)?,
    onRefreshClick: () -> Unit,
    onRebootSelected: (RebootMode) -> Unit,
) {
    val colors = CarAdbTheme.colors
    val isConnected = uiState.connectionState == ConnectionState.Connected
    val isFastboot = isConnected && uiState.sessionKind == AdbSessionKind.UsbFastboot
    val infoLabel = stringResource(R.string.section_system_info)
    val rebootLabel = stringResource(R.string.fastboot_reboot_to)

    val (pillText, pillFg, pillBg) = when {
        isFastboot -> Triple(
            stringResource(R.string.device_console_status_fastboot),
            Color(0xFFF6C85F),
            Color(0x2AF2B636),
        )
        isConnected && uiState.sessionKind == AdbSessionKind.UsbAdb -> Triple(
            stringResource(R.string.device_console_status_usb_verified),
            Color(0xFF4AE8BC),
            Color(0x2A00C896),
        )
        isConnected -> Triple(
            stringResource(R.string.device_console_status_wifi),
            Color(0xFF4AE8BC),
            Color(0x2A00C896),
        )
        else -> Triple(
            stringResource(R.string.device_console_status_disconnected),
            colors.onHeroSecondary,
            Color(0x249FB0C4),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.device_details_title),
                color = colors.onHeroSecondary,
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.SemiBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                HalcyonHeroIconButton(
                    enabled = !uiState.refreshing && isConnected,
                    onClick = onRefreshClick,
                ) {
                    if (uiState.refreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = MiuixIcons.Refresh,
                            contentDescription = stringResource(R.string.device_refresh_info_desc),
                            tint = colors.onHero.copy(alpha = if (isConnected) 1f else 0.4f),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                if (isConnected && !uiState.rebooting) {
                    val entries = DropdownEntry(
                        RebootMode.entries.map { mode ->
                            DropdownItem(
                                text = stringResource(mode.label),
                                onClick = { onRebootSelected(mode) },
                            )
                        },
                    )
                    PopupAnchor {
                        OverlayIconDropdownMenu(
                            entry = entries,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .semantics { contentDescription = rebootLabel },
                        ) {
                            Box(
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.10f))
                                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Power,
                                        contentDescription = rebootLabel,
                                        tint = colors.onHero,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HalcyonStatusPill(
                text = pillText,
                foregroundColor = pillFg,
                backgroundColor = pillBg,
            )
            if (elapsedMillis != null) {
                Text(
                    text = stringResource(R.string.device_console_cached_ms, elapsedMillis),
                    color = colors.onHeroSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onTitleClick != null) {
                        Modifier.clickable(role = Role.Button, onClickLabel = infoLabel, onClick = onTitleClick)
                    } else {
                        Modifier
                    },
                ),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = heroTitle,
                color = colors.onHero,
                fontSize = 21.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = heroSubtitle,
                color = colors.onHeroSecondary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DeviceOverviewCard(
    uiState: DeviceUiState,
    presentation: DeviceSessionPresentation,
    vehicleState: VehicleSessionState,
    specsExpanded: Boolean,
    onToggleSpecs: () -> Unit,
    onGoConnectClick: () -> Unit,
    onVehicleCenterClick: () -> Unit,
    onOpenProfileClick: (() -> Unit)?,
    onToggleVehicleProbe: () -> Unit,
    onRetryRead: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val isConnected = presentation.isConnected
    val isFastboot = presentation.isFastboot
    val snapshot = presentation.read.snapshot ?: vehicleState.snapshot
    val cardShape = RoundedCornerShape(AppDimens.CardRadius)
    val unavailable = stringResource(R.string.vehicle_unavailable)

    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surface)
            .border(BorderStroke(1.dp, colors.border), cardShape),
    ) {
        if (!isConnected) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    title = stringResource(R.string.device_console_offline_title),
                    message = stringResource(R.string.device_console_offline_desc),
                    actionLabel = stringResource(R.string.halcyon_go_connect),
                    onAction = onGoConnectClick,
                    actionTestTag = "device_offline_go_connect",
                    modifier = Modifier.widthIn(max = 480.dp),
                )
            }
            return@Column
        }

        // Inset Protection / Match / Read-state Tile
        val insetShape = RoundedCornerShape(AppDimens.ControlRadius)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clip(insetShape)
                .background(Brush.verticalGradient(listOf(colors.insetTileTop, colors.insetTileBottom)))
                .border(BorderStroke(1.dp, colors.border), insetShape)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (isFastboot) {
                        stringResource(R.string.device_console_fastboot_guard_title)
                    } else {
                        stringResource(R.string.device_console_guard_title)
                    },
                    color = colors.text,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                CarAdbRiskBadge(level = if (isFastboot) CommandRisk.R3 else CommandRisk.R0)
            }

            Text(
                text = if (isFastboot) {
                    stringResource(R.string.device_console_fastboot_guard_desc)
                } else {
                    stringResource(R.string.device_console_guard_desc)
                },
                color = colors.text2,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )

            // Candidate hint when PossibleMatches (never claims confirmed match)
            if (!isFastboot && presentation.match.kind == VehicleMatchStatusKind.POSSIBLE_CANDIDATES) {
                val names = presentation.match.candidates.take(2).joinToString(" / ") { it.profileTitle }
                    .ifBlank { stringResource(R.string.home_badge_candidates) }
                Text(
                    text = stringResource(R.string.device_match_candidates_hint, names),
                    color = colors.warning,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }

            // Explicit Read State notice (IDLE / REFRESHING / PARTIAL / EMPTY / FAILED)
            if (!isFastboot && vehicleState.sessionId != null) {
                val read = presentation.read
                val readNote = when (read.kind) {
                    VehicleReadStatusKind.IDLE -> stringResource(R.string.device_read_status_idle)
                    VehicleReadStatusKind.REFRESHING -> {
                        val prev = read.lastSuccessfulAtMillis?.let(::formatClockUs)
                        if (prev != null) {
                            stringResource(R.string.device_read_status_refreshing_prev, prev)
                        } else {
                            stringResource(R.string.device_read_status_refreshing)
                        }
                    }
                    VehicleReadStatusKind.READY_PARTIAL -> stringResource(
                        R.string.device_read_status_partial,
                        read.succeededFieldCount,
                        read.failedFieldCount,
                    )
                    VehicleReadStatusKind.READY_NO_VALID_FIELDS -> stringResource(R.string.device_read_status_empty)
                    VehicleReadStatusKind.FAILED -> {
                        val reason = read.failureReason ?: stringResource(R.string.device_read_failed_default)
                        val prev = read.lastSuccessfulAtMillis?.let(::formatClockUs)
                        if (prev != null) {
                            stringResource(R.string.device_read_status_failed_prev, reason, prev)
                        } else {
                            stringResource(R.string.device_read_status_failed, reason)
                        }
                    }
                    VehicleReadStatusKind.READY_SUCCESS,
                    VehicleReadStatusKind.NOT_CONNECTED,
                    -> null
                }
                if (readNote != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = readNote,
                            color = when (read.kind) {
                                VehicleReadStatusKind.FAILED -> colors.danger
                                VehicleReadStatusKind.READY_PARTIAL,
                                VehicleReadStatusKind.READY_NO_VALID_FIELDS,
                                -> colors.warning
                                else -> colors.text2
                            },
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.weight(1f),
                        )
                        if (read.kind == VehicleReadStatusKind.FAILED) {
                            Spacer(modifier = Modifier.width(8.dp))
                            HalcyonPillButton(
                                text = stringResource(R.string.action_retry),
                                onClick = onRetryRead,
                                primary = false,
                            )
                        }
                    }
                }
            }

            if (!isFastboot) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HalcyonPillButton(
                        text = stringResource(R.string.device_console_enter_center),
                        primary = true,
                        onClick = onVehicleCenterClick,
                        modifier = Modifier.weight(1f),
                    )
                    val secondaryLabel = when {
                        onOpenProfileClick != null && presentation.match.isConfirmedMatch ->
                            stringResource(R.string.device_console_open_profile)
                        onOpenProfileClick != null && presentation.match.kind == VehicleMatchStatusKind.POSSIBLE_CANDIDATES ->
                            stringResource(R.string.home_action_choose_profile)
                        else -> stringResource(R.string.device_console_vehicle_detail)
                    }
                    HalcyonPillButton(
                        text = secondaryLabel,
                        primary = false,
                        onClick = onOpenProfileClick ?: onToggleVehicleProbe,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Dual Shared Conic Rings (Data Partition + System Memory) when ADB connected
        if (!isFastboot) {
            val storageRing = remember(snapshot?.storage) { DeviceConsoleMetrics.storageRing(snapshot?.storage) }
            val memoryRing = remember(snapshot?.memoryTotal, snapshot?.memoryAvailable) {
                DeviceConsoleMetrics.memoryRing(snapshot?.memoryTotal, snapshot?.memoryAvailable)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HalcyonMetricRing(
                    title = stringResource(R.string.device_console_data_partition),
                    primaryText = storageRing.totalLabel?.let { stringResource(R.string.device_console_total_fmt, it) }
                        ?: unavailable,
                    secondaryText = storageRing.availableLabel?.let { stringResource(R.string.device_console_available_fmt, it) }
                        ?: "—",
                    fraction = storageRing.usedFraction,
                    dashedTrack = false,
                    modifier = Modifier.weight(1f),
                )
                HalcyonMetricRing(
                    title = stringResource(R.string.device_console_system_memory),
                    primaryText = memoryRing.totalLabel?.let { stringResource(R.string.device_console_total_fmt, it) }
                        ?: unavailable,
                    secondaryText = memoryRing.availableLabel?.let { stringResource(R.string.device_console_available_fmt, it) }
                        ?: "—",
                    fraction = memoryRing.usedFraction,
                    dashedTrack = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Hairline Key-Value Hardware Specs
        val specs: List<Pair<String, String>> = if (isFastboot) {
            val labels = listOf(
                R.string.fastboot_product,
                R.string.fastboot_serial,
                R.string.fastboot_bootloader_version,
                R.string.fastboot_slot,
                R.string.fastboot_mode,
            )
            val fbUnavailable = stringResource(R.string.fastboot_not_provided)
            FastbootDeviceSummary.Variables.zip(labels).map { (key, labelRes) ->
                val raw = uiState.fastbootSummary?.values?.get(key)
                val value = if (key == "is-userspace") {
                    when (raw) {
                        "yes" -> "fastbootd"
                        "no" -> "Bootloader"
                        else -> fbUnavailable
                    }
                } else {
                    raw ?: fbUnavailable
                }
                stringResource(labelRes) to value
            }
        } else {
            val androidVer = DeviceSessionPresentationMapper.formatValueOrDash(snapshot?.androidVersion ?: uiState.info.androidVersion)
            val sdkVer = snapshot?.sdk?.toString()
                ?: DeviceSessionPresentationMapper.formatValueOrDash(uiState.info.sdk).takeIf { it != "—" }
            val androidText = if (sdkVer != null && androidVer != "—") "$androidVer · SDK $sdkVer" else androidVer
            val abiRaw = DeviceSessionPresentationMapper.formatValueOrDash(snapshot?.abiList?.substringBefore(',') ?: uiState.info.abi)
            val abiText = buildString {
                snapshot?.presentCores?.let { append("$it · ") }
                append(abiRaw)
            }
            val resRaw = DeviceSessionPresentationMapper.formatValueOrDash(snapshot?.physicalSize ?: uiState.info.resolution)
            val resText = buildString {
                append(resRaw)
                snapshot?.physicalDensity?.let { append(" · $it dpi") }
            }
            listOf(
                stringResource(R.string.device_info_android_version) to androidText,
                "ABI" to abiText,
                stringResource(R.string.device_info_resolution) to resText,
                stringResource(R.string.device_info_security_patch) to DeviceSessionPresentationMapper.formatValueOrDash(uiState.info.securityPatch),
                stringResource(R.string.device_info_model) to DeviceSessionPresentationMapper.formatValueOrDash(snapshot?.model ?: uiState.info.model),
                stringResource(R.string.device_info_battery) to DeviceSessionPresentationMapper.formatValueOrDash(uiState.info.battery),
                stringResource(R.string.device_info_brand) to DeviceSessionPresentationMapper.formatValueOrDash(uiState.info.brand),
                stringResource(R.string.device_info_manufacturer) to DeviceSessionPresentationMapper.formatValueOrDash(snapshot?.manufacturer ?: uiState.info.manufacturer),
                stringResource(R.string.device_info_device) to DeviceSessionPresentationMapper.formatValueOrDash(snapshot?.device ?: uiState.info.device),
                stringResource(R.string.device_info_build) to DeviceSessionPresentationMapper.formatValueOrDash(uiState.info.buildId),
                "SDK" to (sdkVer ?: "—"),
            )
        }

        val visibleSpecs = if (!isFastboot && !specsExpanded) specs.take(4) else specs
        HorizontalDivider(thickness = 1.dp, color = colors.border)
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp)) {
            visibleSpecs.forEachIndexed { idx, (label, value) ->
                val copiedText = stringResource(R.string.device_console_spec_copied, label, value)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 40.dp)
                        .clickable {
                            scope.launch {
                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, value)))
                                Toast.makeText(context, copiedText, Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = label,
                        color = colors.text2,
                        fontSize = 12.5.sp,
                        modifier = Modifier.weight(0.95f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = value,
                        color = colors.text,
                        fontSize = 12.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (idx == visibleSpecs.lastIndex) FontWeight.SemiBold else FontWeight.Medium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1.25f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (idx < visibleSpecs.lastIndex) {
                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                }
            }
        }

        if (!isFastboot && specs.size > 4) {
            HorizontalDivider(thickness = 1.dp, color = colors.border)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .background(colors.insetTileTop)
                    .clickable(role = Role.Button, onClick = onToggleSpecs)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (specsExpanded) {
                        stringResource(R.string.device_console_collapse_specs)
                    } else {
                        stringResource(R.string.device_console_expand_specs, specs.size)
                    },
                    color = colors.accentText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun HeartbeatSnapshotCard(
    heartbeat: HeartbeatMetrics,
    nowMillis: Long,
    onPerformanceClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.CardRadius)
    val bars = remember(heartbeat.lastLatencyMillis) {
        DeviceConsoleMetrics.sessionBars(heartbeat.lastLatencyMillis, connected = true)
    }
    if (bars.isEmpty()) return

    val durationText = remember(heartbeat.connectedAtMillis, nowMillis) {
        DeviceConsoleMetrics.formatDuration(heartbeat.connectedDurationMillis(nowMillis))
    }
    val latencyText = heartbeat.lastLatencyMillis?.let {
        stringResource(R.string.device_console_latency_ms, it)
    } ?: "—"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(BorderStroke(1.dp, colors.border), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val avgY = size.height * 0.48f
                drawLine(
                    color = colors.border,
                    start = Offset(0f, avgY),
                    end = Offset(size.width, avgY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                )
                val barCount = bars.size
                val slotWidth = size.width / barCount
                val barWidth = (slotWidth * 0.42f).coerceAtMost(24.dp.toPx())
                val usableHeight = size.height - 26.dp.toPx()
                bars.forEachIndexed { index, ratio ->
                    val barHeight = usableHeight * ratio
                    val left = index * slotWidth + (slotWidth - barWidth) / 2f
                    val top = size.height - barHeight
                    val isPeak = index == barCount - 1
                    drawRoundRect(
                        color = if (isPeak) colors.accent else colors.chartGrid,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.heroBottom)
                    .border(1.dp, colors.border.copy(alpha = 0.4f), RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "RTT $latencyText",
                    color = colors.onHero,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = colors.border)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.device_console_snapshot_title),
                    color = colors.text,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.device_console_snapshot_sub, durationText, latencyText),
                    color = colors.text2,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            HalcyonPillButton(
                text = "${stringResource(R.string.device_console_perf_entry)} ↗",
                primary = false,
                onClick = onPerformanceClick,
            )
        }
    }
}

private data class HalcyonActionSpec(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
private fun EditorialActionGrid(actions: List<HalcyonActionSpec>) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 600.dp) 3 else 2
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            actions.chunked(columns).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    rowItems.forEach { item ->
                        HalcyonEditorialTile(
                            title = item.title,
                            subtitle = item.subtitle,
                            icon = item.icon,
                            accent = item.accent,
                            onClick = item.onClick,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceRefreshStatus(status: OperationStatus) {
    when (status) {
        OperationStatus.Idle -> Unit
        is OperationStatus.Running -> Text(
            text = status.text,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            style = MiuixTheme.textStyles.footnote1,
        )
        is OperationStatus.Success -> Text(
            text = status.text,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            style = MiuixTheme.textStyles.footnote1,
        )
        is OperationStatus.Failed -> Text(
            text = stringResource(R.string.device_status_error_format, status.text, status.suggestion),
            color = MiuixTheme.colorScheme.error,
            style = MiuixTheme.textStyles.footnote1,
        )
    }
}

@Composable
private fun DeviceInfoDialog(visible: Boolean, uiState: DeviceUiState, onDismiss: () -> Unit) {
    WindowDialog(
        show = visible,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.section_system_info),
    ) {
        val fastboot = uiState.sessionKind == AdbSessionKind.UsbFastboot
        Column(
            modifier = if (fastboot) Modifier else Modifier.heightIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (fastboot) {
                DeviceRefreshStatus(uiState.refreshStatus)
                val labels = listOf(
                    R.string.fastboot_product,
                    R.string.fastboot_serial,
                    R.string.fastboot_bootloader_version,
                    R.string.fastboot_slot,
                    R.string.fastboot_mode,
                )
                val unavailable = stringResource(R.string.fastboot_not_provided)
                FastbootDeviceSummary.Variables.zip(labels).forEach { (key, label) ->
                    val raw = uiState.fastbootSummary?.values?.get(key)
                    val value = if (key == "is-userspace") {
                        when (raw) {
                            "yes" -> "fastbootd"
                            "no" -> "Bootloader"
                            else -> unavailable
                        }
                    } else {
                        raw ?: unavailable
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            stringResource(label),
                            modifier = Modifier.weight(1f),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.body2,
                        )
                        Text(value, modifier = Modifier.weight(1f), textAlign = TextAlign.End, style = MiuixTheme.textStyles.body2)
                    }
                }
            } else {
                val rows = listOf(
                    stringResource(R.string.device_info_brand) to uiState.info.brand,
                    stringResource(R.string.device_info_manufacturer) to uiState.info.manufacturer,
                    stringResource(R.string.device_info_model) to uiState.info.model,
                    stringResource(R.string.device_info_device) to uiState.info.device,
                    stringResource(R.string.device_info_android_version) to uiState.info.androidVersion,
                    "SDK" to uiState.info.sdk,
                    "ABI" to uiState.info.abi,
                    stringResource(R.string.device_info_build) to uiState.info.buildId,
                    stringResource(R.string.device_info_security_patch) to uiState.info.securityPatch,
                    stringResource(R.string.device_info_resolution) to uiState.info.resolution,
                    stringResource(R.string.device_info_battery) to uiState.info.battery,
                )
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DeviceRefreshStatus(uiState.refreshStatus)
                    rows.forEach { (label, value) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text(
                                label,
                                modifier = Modifier.weight(1f),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                style = MiuixTheme.textStyles.body2,
                            )
                            Text(value, modifier = Modifier.weight(1f), textAlign = TextAlign.End, style = MiuixTheme.textStyles.body2)
                        }
                    }
                }
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_confirm))
            }
        }
    }
}

private fun formatClockUs(millis: Long): String {
    if (millis <= 0L) return "--:--:--"
    return SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(millis))
}

@Preview(name = "Device Offline", showBackground = true, widthDp = 390)
@Composable
private fun DeviceContentOfflinePreview() {
    AdbManagerTheme {
        DeviceContent(
            uiState = DeviceUiState(
                deviceName = "No device selected",
                connectionState = ConnectionState.Disconnected,
                info = DeviceInfo("", "", "", "", "", "", "", "", "", "", ""),
            ),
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
