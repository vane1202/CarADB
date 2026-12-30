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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.sky22333.skyadb.ui.components.PopupAnchor
import com.sky22333.skyadb.ui.theme.AdbManagerTheme
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import com.sky22333.skyadb.vehicle.VehicleProfile
import com.sky22333.skyadb.vehicle.VehicleSessionState
import com.sky22333.skyadb.vehicle.library.ConnectedDeviceIdentity
import com.sky22333.skyadb.vehicle.library.VehicleLibraryMatcher
import com.sky22333.skyadb.vehicle.library.VehicleMatchResult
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

    LaunchedEffect(isConnected, heartbeat.connectedAtMillis) {
        if (isConnected && heartbeat.connectedAtMillis != null) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }

    // Match connected vehicle against offline library when snapshot or device info is available.
    val snapshot = vehicleState.snapshot
    var matchedProfileId by remember { mutableStateOf<String?>(null) }
    var matchedProfileTitle by remember { mutableStateOf<String?>(null) }
    if (isConnected && !isFastboot && onOpenVehicleLibrary != null) {
        LaunchedEffect(Unit) { AppServices.vehicleLibraryRepository.loadIfNeeded() }
        val catalog by AppServices.vehicleLibraryRepository.catalog.collectAsStateWithLifecycle()
        val matchResult = remember(snapshot, uiState.info, catalog.profiles) {
            val mfr = snapshot?.manufacturer ?: uiState.info.manufacturer.takeUnless { it.isBlank() }
            val mdl = snapshot?.model ?: uiState.info.model.takeUnless { it.isBlank() }
            val dev = snapshot?.device ?: uiState.info.device.takeUnless { it.isBlank() }
            val rel = snapshot?.androidVersion ?: uiState.info.androidVersion.takeUnless { it.isBlank() }
            val sdkInt = snapshot?.sdk ?: uiState.info.sdk.toIntOrNull()
            VehicleLibraryMatcher.match(
                connected = ConnectedDeviceIdentity(
                    manufacturer = mfr,
                    model = mdl,
                    device = dev,
                    androidRelease = rel,
                    sdk = sdkInt,
                ),
                profiles = catalog.profiles,
            )
        }
        when (matchResult) {
            is VehicleMatchResult.Matched -> {
                matchedProfileId = matchResult.candidate.profile.id
                matchedProfileTitle = matchResult.candidate.profile.displayTitle
            }
            is VehicleMatchResult.PossibleMatches -> {
                matchedProfileId = matchResult.candidates.firstOrNull()?.profile?.id
                matchedProfileTitle = null
            }
            VehicleMatchResult.Disconnected, VehicleMatchResult.UnknownDevice -> {
                matchedProfileId = null
                matchedProfileTitle = null
            }
        }
    } else {
        matchedProfileId = null
        matchedProfileTitle = null
    }

    val heroTitle = when {
        !isConnected -> uiState.deviceName
        isFastboot -> uiState.fastbootSummary?.values?.get("product")?.takeIf { it.isNotBlank() }
            ?: uiState.deviceName
        !matchedProfileTitle.isNullOrBlank() -> matchedProfileTitle!!
        snapshot?.profile == VehicleProfile.H6 -> stringResource(R.string.vehicle_h6)
        else -> uiState.deviceName
    }

    val heroSubtitle = remember(isConnected, isFastboot, uiState, snapshot, matchedProfileId) {
        when {
            !isConnected -> ""
            isFastboot -> buildList {
                uiState.fastbootSummary?.values?.get("current-slot")?.takeIf { it.isNotBlank() }?.let { add("Slot $it") }
                add("USB OTG")
                uiState.fastbootSummary?.values?.get("is-userspace")?.let {
                    add(if (it == "yes") "fastbootd" else "Bootloader")
                }
            }.joinToString(" · ")
            else -> buildList {
                matchedProfileId?.let { add(it) }
                val modelText = snapshot?.model ?: uiState.info.model
                if (modelText.isNotBlank() && modelText != uiState.deviceName) add(modelText)
                val androidVer = snapshot?.androidVersion ?: uiState.info.androidVersion
                val sdkVer = snapshot?.sdk?.toString() ?: uiState.info.sdk
                if (androidVer.isNotBlank()) add("Android $androidVer")
                if (sdkVer.isNotBlank()) add("SDK $sdkVer")
            }.take(4).joinToString(" · ")
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
        contentPadding = PaddingValues(bottom = AppDimens.ScreenPadding + bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Curved Dark Halcyon Hero + Overlapping Recessed Overview Panel
        item(key = "hero_and_overview") {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Dark curved backdrop extending under status bar and top edge of panel 1
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(254.dp)
                        .clip(
                            RoundedCornerShape(
                                bottomStart = AppDimens.HeroBottomRadius,
                                bottomEnd = AppDimens.HeroBottomRadius,
                            ),
                        )
                        .background(
                            Brush.verticalGradient(listOf(colors.heroTop, colors.heroBottom)),
                        )
                        .drawBehind {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        colors.accent.copy(alpha = 0.18f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(size.width * 0.18f, size.height * 0.10f),
                                    radius = size.width * 0.78f,
                                ),
                            )
                        },
                )

                Column(modifier = Modifier.fillMaxWidth()) {
                    // Hero foreground content
                    HalcyonHeroHeader(
                        uiState = uiState,
                        heroTitle = heroTitle,
                        heroSubtitle = heroSubtitle.ifBlank { stringResource(R.string.device_connect_hint) },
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

                    Spacer(modifier = Modifier.height(14.dp))

                    // Panel 1: Recessed Device & Hardware Overview overlapping curved Hero
                    HalcyonRecessedPanel(
                        title = stringResource(R.string.device_console_overview),
                        meta = when {
                            heartbeat.lastLatencyMillis != null && isConnected && !isFastboot ->
                                stringResource(R.string.device_console_latency_ms, heartbeat.lastLatencyMillis)
                            snapshot != null && snapshot.elapsedMillis > 0L ->
                                stringResource(R.string.device_console_cached_ms, snapshot.elapsedMillis)
                            else -> null
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val wideLayout = maxWidth >= 640.dp && isConnected && !isFastboot
                            if (wideLayout) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    DeviceOverviewCard(
                                        uiState = uiState,
                                        vehicleState = vehicleState,
                                        matchedProfileId = matchedProfileId,
                                        specsExpanded = specsExpanded,
                                        onToggleSpecs = { specsExpanded = !specsExpanded },
                                        onVehicleCenterClick = onVehicleCenterClick,
                                        onOpenProfileClick = matchedProfileId?.let { id ->
                                            { onOpenVehicleLibrary?.invoke(id) }
                                        },
                                        onToggleVehicleProbe = {
                                            showVehicleProbe = !showVehicleProbe
                                            if (showVehicleProbe && !vehicleState.loading && vehicleState.snapshot == null && !vehicleState.failed) {
                                                onVehicleRefresh()
                                            }
                                        },
                                        modifier = Modifier.weight(1.42f),
                                    )
                                    HeartbeatSnapshotCard(
                                        isConnected = isConnected,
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
                                        vehicleState = vehicleState,
                                        matchedProfileId = matchedProfileId,
                                        specsExpanded = specsExpanded,
                                        onToggleSpecs = { specsExpanded = !specsExpanded },
                                        onVehicleCenterClick = onVehicleCenterClick,
                                        onOpenProfileClick = matchedProfileId?.let { id ->
                                            { onOpenVehicleLibrary?.invoke(id) }
                                        },
                                        onToggleVehicleProbe = {
                                            showVehicleProbe = !showVehicleProbe
                                            if (showVehicleProbe && !vehicleState.loading && vehicleState.snapshot == null && !vehicleState.failed) {
                                                onVehicleRefresh()
                                            }
                                        },
                                    )
                                    if (!isFastboot) {
                                        HeartbeatSnapshotCard(
                                            isConnected = isConnected,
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

        // Panel 2: Editorial Action Tiles (Halcyon Shortcuts)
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

    // Legacy full-system-info dialog accessible from tapping hero title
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
            .statusBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Top bar row inside Hero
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroActionIconButton(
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
                            modifier = Modifier.semantics { contentDescription = rebootLabel },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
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

        // Status pill row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(AppDimens.PillRadius))
                    .background(pillBg)
                    .border(1.dp, pillFg.copy(alpha = 0.3f), RoundedCornerShape(AppDimens.PillRadius))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(pillFg),
                )
                Text(
                    text = pillText,
                    color = pillFg,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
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

        // Vehicle / Device Headline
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
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = heroSubtitle,
                color = colors.onHeroSecondary,
                fontSize = 12.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HeroActionIconButton(
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun HalcyonRecessedPanel(
    title: String,
    modifier: Modifier = Modifier,
    meta: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.PanelRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceSunk)
            .border(BorderStroke(1.dp, colors.border), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
            )
            if (!meta.isNullOrBlank()) {
                Text(
                    text = meta,
                    color = colors.text3,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        content()
    }
}

@Composable
private fun DeviceOverviewCard(
    uiState: DeviceUiState,
    vehicleState: VehicleSessionState,
    matchedProfileId: String?,
    specsExpanded: Boolean,
    onToggleSpecs: () -> Unit,
    onVehicleCenterClick: () -> Unit,
    onOpenProfileClick: (() -> Unit)?,
    onToggleVehicleProbe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val isConnected = uiState.connectionState == ConnectionState.Connected
    val isFastboot = isConnected && uiState.sessionKind == AdbSessionKind.UsbFastboot
    val snapshot = vehicleState.snapshot
    val cardShape = RoundedCornerShape(AppDimens.CardRadius)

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
        // Halcyon Inset Status Tile (billing-tile pattern)
        val insetShape = RoundedCornerShape(AppDimens.ControlRadius)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clip(insetShape)
                .background(Brush.verticalGradient(listOf(colors.insetTileTop, colors.insetTileBottom)))
                .border(BorderStroke(1.dp, colors.border), insetShape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = when {
                        isFastboot -> stringResource(R.string.device_console_fastboot_guard_title)
                        isConnected -> stringResource(R.string.device_console_guard_title)
                        else -> stringResource(R.string.device_console_offline_title)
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
                text = when {
                    isFastboot -> stringResource(R.string.device_console_fastboot_guard_desc)
                    isConnected -> stringResource(R.string.device_console_guard_desc)
                    else -> stringResource(R.string.device_console_offline_desc)
                },
                color = colors.text2,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            if (isConnected && !isFastboot) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HalcyonPillButton(
                        text = stringResource(R.string.device_console_enter_center),
                        primary = true,
                        onClick = onVehicleCenterClick,
                        modifier = Modifier.weight(1f),
                    )
                    HalcyonPillButton(
                        text = if (onOpenProfileClick != null && matchedProfileId != null) {
                            stringResource(R.string.device_console_open_profile)
                        } else {
                            stringResource(R.string.device_console_vehicle_detail)
                        },
                        primary = false,
                        onClick = onOpenProfileClick ?: onToggleVehicleProbe,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Dual Conic Rings (Data Partition + System Memory)
        if (isConnected && !isFastboot) {
            val storageRing = remember(snapshot?.storage) { DeviceConsoleMetrics.storageRing(snapshot?.storage) }
            val memoryRing = remember(snapshot?.memoryTotal, snapshot?.memoryAvailable) {
                DeviceConsoleMetrics.memoryRing(snapshot?.memoryTotal, snapshot?.memoryAvailable)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HalcyonMetricRingItem(
                    title = stringResource(R.string.device_console_data_partition),
                    summary = storageRing,
                    dashedTrack = false,
                    modifier = Modifier.weight(1f),
                )
                HalcyonMetricRingItem(
                    title = stringResource(R.string.device_console_system_memory),
                    summary = memoryRing,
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
            val unavailable = stringResource(R.string.fastboot_not_provided)
            FastbootDeviceSummary.Variables.zip(labels).map { (key, labelRes) ->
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
                stringResource(labelRes) to value
            }
        } else {
            val androidText = buildString {
                append(snapshot?.androidVersion ?: uiState.info.androidVersion)
                val sdkText = snapshot?.sdk?.toString() ?: uiState.info.sdk
                if (sdkText.isNotBlank()) append(" · SDK $sdkText")
            }
            val abiText = buildString {
                val cores = snapshot?.presentCores
                if (cores != null) append("$cores · ")
                append(snapshot?.abiList?.substringBefore(',') ?: uiState.info.abi)
            }
            val resText = buildString {
                append(snapshot?.physicalSize ?: uiState.info.resolution)
                val dpi = snapshot?.physicalDensity
                if (dpi != null) append(" · $dpi dpi")
            }
            listOf(
                stringResource(R.string.device_info_android_version) to androidText,
                "ABI" to abiText,
                stringResource(R.string.device_info_resolution) to resText,
                stringResource(R.string.device_info_security_patch) to uiState.info.securityPatch,
                stringResource(R.string.device_info_model) to (snapshot?.model ?: uiState.info.model),
                stringResource(R.string.device_info_battery) to uiState.info.battery,
                stringResource(R.string.device_info_brand) to uiState.info.brand,
                stringResource(R.string.device_info_manufacturer) to (snapshot?.manufacturer ?: uiState.info.manufacturer),
                stringResource(R.string.device_info_device) to (snapshot?.device ?: uiState.info.device),
                stringResource(R.string.device_info_build) to uiState.info.buildId,
                "SDK" to (snapshot?.sdk?.toString() ?: uiState.info.sdk),
            )
        }

        if (isConnected) {
            val visibleSpecs = if (!isFastboot && !specsExpanded) specs.take(6) else specs
            HorizontalDivider(thickness = 1.dp, color = colors.border)
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp)) {
                visibleSpecs.forEachIndexed { idx, (label, value) ->
                    val copiedText = stringResource(R.string.device_console_spec_copied, label, value)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, value)))
                                    Toast.makeText(context, copiedText, Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(vertical = 9.dp),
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

            if (!isFastboot && specs.size > 6) {
                HorizontalDivider(thickness = 1.dp, color = colors.border)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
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
}

@Composable
private fun HalcyonMetricRingItem(
    title: String,
    summary: MetricRingSummary,
    dashedTrack: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val unavailable = stringResource(R.string.vehicle_unavailable)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(modifier = Modifier.size(50.dp)) {
            val strokePx = 6.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = colors.border,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(
                    width = strokePx,
                    pathEffect = if (dashedTrack) PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) else null,
                ),
            )
            val fraction = summary.usedFraction
            if (fraction != null && fraction > 0f) {
                drawArc(
                    color = colors.accent,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = summary.totalLabel?.let { stringResource(R.string.device_console_total_fmt, it) } ?: unavailable,
                color = colors.text2,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = summary.availableLabel?.let { stringResource(R.string.device_console_available_fmt, it) } ?: "--",
                color = colors.text3,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HeartbeatSnapshotCard(
    isConnected: Boolean,
    heartbeat: HeartbeatMetrics,
    nowMillis: Long,
    onPerformanceClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.CardRadius)
    val bars = remember(heartbeat.lastLatencyMillis, isConnected) {
        DeviceConsoleMetrics.sessionBars(heartbeat.lastLatencyMillis, isConnected)
    }
    val durationText = remember(heartbeat.connectedAtMillis, nowMillis) {
        DeviceConsoleMetrics.formatDuration(heartbeat.connectedDurationMillis(nowMillis))
    }
    val latencyText = heartbeat.lastLatencyMillis?.let {
        stringResource(R.string.device_console_latency_ms, it)
    } ?: "--"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(BorderStroke(1.dp, colors.border), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Mini bar chart with dashed average line & floating dark tooltip pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp),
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
                    val isPeak = index == barCount - 1 && isConnected
                    drawRoundRect(
                        color = if (isPeak) colors.accent else colors.chartGrid,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                }
            }
            if (isConnected) {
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
                    text = if (isConnected) {
                        stringResource(R.string.device_console_snapshot_sub, durationText, latencyText)
                    } else {
                        stringResource(R.string.device_console_snapshot_idle)
                    },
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

@Composable
private fun HalcyonPillButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.PillRadius)
    val bg = if (primary) colors.brand else colors.surface
    val fg = if (primary) colors.onBrand else colors.text
    Box(
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(shape)
            .background(bg)
            .then(if (!primary) Modifier.border(BorderStroke(1.dp, colors.border), shape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
                        HalcyonActionTile(
                            spec = item,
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
private fun HalcyonActionTile(
    spec: HalcyonActionSpec,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.CardRadius)
    Column(
        modifier = modifier
            .heightIn(min = 104.dp)
            .clip(shape)
            .background(colors.surface)
            .border(BorderStroke(1.dp, colors.border), shape)
            .clickable(role = Role.Button, onClick = spec.onClick)
            .padding(13.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (spec.accent) colors.accentContainer else colors.surface2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = spec.icon,
                contentDescription = null,
                tint = if (spec.accent) colors.accentText else colors.text,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = spec.title,
                    color = colors.text,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = spec.subtitle,
                    color = colors.text2,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "↗",
                color = colors.text3,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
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

@Preview(name = "设备详情 - 未连接", showBackground = true, widthDp = 390)
@Composable
private fun DeviceContentDisconnectedPreview() {
    AdbManagerTheme {
        DeviceContent(
            uiState = DeviceUiState(),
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
            onPerformanceClick = {},
            onRefreshClick = {},
            onReboot = {},
        )
    }
}

@Preview(name = "设备详情 - 已连接", showBackground = true, widthDp = 390)
@Composable
private fun DeviceContentConnectedPreview() {
    AdbManagerTheme {
        DeviceContent(
            uiState = DeviceUiState(
                deviceName = "2021 款哈弗 H6 国潮版",
                connectionState = ConnectionState.Connected,
                sessionKind = AdbSessionKind.UsbAdb,
                info = DeviceInfo(
                    brand = "Great_Wall",
                    manufacturer = "Great_Wall",
                    model = "Motors-CQ9056",
                    device = "g6sa",
                    androidVersion = "8.1.0",
                    sdk = "27",
                    abi = "arm64-v8a",
                    securityPatch = "2020-08-05",
                    resolution = "1920 x 720",
                    battery = "ACC 供电",
                ),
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
            onPerformanceClick = {},
            onRefreshClick = {},
            onReboot = {},
        )
    }
}
