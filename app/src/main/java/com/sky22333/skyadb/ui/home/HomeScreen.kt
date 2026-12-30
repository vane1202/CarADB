package com.sky22333.skyadb.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sky22333.skyadb.R
import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.model.AdbDevice
import com.sky22333.skyadb.model.AdbLinkKind
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.model.OperationStatus
import com.sky22333.skyadb.ui.components.AppIcons
import com.sky22333.skyadb.ui.components.AppStatusBadge
import com.sky22333.skyadb.ui.components.CarAdbCard
import com.sky22333.skyadb.ui.components.CarAdbLogoMark
import com.sky22333.skyadb.ui.components.EmptyState
import com.sky22333.skyadb.ui.components.FlatButton
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.components.TextField
import com.sky22333.skyadb.ui.diagnostics.TrialSummaryCard
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import com.sky22333.skyadb.usb.UsbOtgAttachment
import com.sky22333.skyadb.usb.UsbOtgMode
import com.sky22333.skyadb.vehicle.VehicleProfile
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as TopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Link
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.icon.extended.Remove
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HomeScreen(
    bottomPadding: Dp = 0.dp,
    onPairingClick: () -> Unit = {},
    onDiscoveryClick: () -> Unit = {},
    onVehicleCenterClick: () -> Unit = {},
    onPerformanceClick: () -> Unit = {},
    onAppsClick: () -> Unit = {},
    onFullscreenClick: () -> Unit = {},
    onShellClick: () -> Unit = {},
    onDiagnosticsClick: () -> Unit = {},
    discoveredHost: String = "",
    discoveredPort: String = "",
    onDiscoveredEndpointConsumed: () -> Unit = {},
    returnVehicleProfileTitle: String? = null,
    onReturnToVehicleLibrary: () -> Unit = {},
    viewModel: HomeViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(discoveredHost, discoveredPort) {
        if (discoveredHost.isBlank()) return@LaunchedEffect
        val port = discoveredPort.toIntOrNull()
        if (port != null) {
            viewModel.onDiscoveredEndpointSelected(discoveredHost, port)
        } else {
            viewModel.onPairedHostPrepared(discoveredHost)
        }
        onDiscoveredEndpointConsumed()
    }

    Column(modifier = Modifier.fillMaxSize().testTag("home_screen_root")) {
        TopAppBar(
            title = stringResource(R.string.home_title),
            color = MiuixTheme.colorScheme.background,
            navigationIcon = {
                CarAdbLogoMark(
                    size = 28.dp,
                    modifier = Modifier.padding(start = 16.dp),
                )
            },
            actions = {
                IconButton(onClick = viewModel::refreshUsbDevices) {
                    Icon(MiuixIcons.Refresh, contentDescription = stringResource(R.string.home_refresh_usb_desc))
                }
                if (uiState.canDisconnect) {
                    IconButton(onClick = viewModel::onDisconnectClicked) {
                        Icon(MiuixIcons.Remove, contentDescription = stringResource(R.string.action_disconnect))
                    }
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppDimens.ScreenPadding,
                top = AppDimens.ScreenPadding,
                end = AppDimens.ScreenPadding,
                bottom = AppDimens.ScreenPadding + bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(AppDimens.SectionGap),
        ) {
            if (!returnVehicleProfileTitle.isNullOrBlank()) {
                item(key = "return-vehicle-guide") {
                    CarAdbCard(
                        modifier = Modifier.testTag("home_return_vehicle_banner"),
                        borderColor = CarAdbTheme.colors.accent.copy(alpha = 0.55f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.vl_home_return_banner, returnVehicleProfileTitle),
                                modifier = Modifier.weight(1f),
                                style = MiuixTheme.textStyles.footnote1,
                                color = CarAdbTheme.colors.text,
                            )
                            FlatButton(
                                onClick = onReturnToVehicleLibrary,
                                primary = true,
                                modifier = Modifier.testTag("home_return_vehicle_btn"),
                            ) {
                                Text(stringResource(R.string.vl_return_to_guide))
                            }
                        }
                    }
                }
            }

            // 1. Primary Vehicle & Connection Status Hero Card
            item {
                DeviceStatusHeroCard(
                    uiState = uiState,
                    onDisconnectClick = viewModel::onDisconnectClicked,
                    onVehicleCenterClick = onVehicleCenterClick,
                )
            }

            // 2. Quick Shortcuts Card (性能诊断 / 应用管理 / 全屏管理 / Shell)
            item {
                QuickShortcutsCard(
                    connected = uiState.connectionPhase == HomeConnectionPhase.CONNECTED,
                    onPerformanceClick = onPerformanceClick,
                    onAppsClick = onAppsClick,
                    onFullscreenClick = onFullscreenClick,
                    onShellClick = onShellClick,
                )
            }

            // 3. USB OTG Independent Connection Card
            item {
                UsbOtgConnectCard(
                    attachments = uiState.usbAttachments,
                    connectingDeviceName = uiState.connectingUsbDeviceName,
                    onRefreshClick = viewModel::refreshUsbDevices,
                    onConnectClick = viewModel::onUsbConnectClicked,
                )
            }

            // 4. Wireless ADB Independent Connection Card (Manual IP inside)
            item {
                WirelessAdbConnectCard(
                    endpoint = uiState.endpoint,
                    endpointError = uiState.endpointError,
                    connectEnabled = uiState.connectEnabled,
                    operationStatus = uiState.operationStatus,
                    onEndpointChanged = viewModel::onEndpointChanged,
                    onConnectClick = viewModel::onConnectClicked,
                    onPairingClick = onPairingClick,
                    onDiscoveryClick = onDiscoveryClick,
                )
            }

            // 5. Compact Field-Test Log Summary Card (Count, Status, View Entry)
            item {
                TrialSummaryCard(onViewDiagnosticsClick = onDiagnosticsClick)
            }

            // 6. Recent Devices Card
            item {
                RecentDevicesCard(
                    devices = uiState.recentDevices,
                    onDeviceClick = viewModel::onRecentDeviceSelected,
                )
            }
        }
    }
}

@Composable
private fun DeviceStatusHeroCard(
    uiState: HomeUiState,
    onDisconnectClick: () -> Unit,
    onVehicleCenterClick: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val phase = uiState.connectionPhase
    val (dotColor, statusTitle, badgeBg, badgeFg) = when (phase) {
        HomeConnectionPhase.CONNECTED -> Quad(colors.accent, "已连接 · 就绪", colors.accentContainer, colors.accentText)
        HomeConnectionPhase.CONNECTING -> Quad(colors.info, "连接中", colors.infoContainer, colors.info)
        HomeConnectionPhase.AUTH_FAILED -> Quad(colors.danger, "授权失败", colors.dangerContainer, colors.danger)
        HomeConnectionPhase.LOST_OR_DISCONNECTED -> Quad(colors.warning, "连接已断开", colors.warningContainer, colors.warning)
        HomeConnectionPhase.DISCONNECTED -> Quad(colors.text3, "未连接", colors.surface2, colors.text2)
    }

    val linkLabel = when (uiState.sessionKind) {
        AdbSessionKind.UsbAdb -> "USB ADB"
        AdbSessionKind.UsbFastboot -> "USB Fastboot"
        AdbSessionKind.Wifi -> "无线 ADB"
        AdbSessionKind.None -> when (uiState.connectedDevice?.linkKind) {
            AdbLinkKind.UsbOtg -> "USB OTG"
            AdbLinkKind.Wifi -> "无线 ADB"
            null -> "尚未建立连接"
        }
    }

    CarAdbCard(
        borderColor = if (phase == HomeConnectionPhase.CONNECTED) colors.accent.copy(alpha = 0.55f) else null,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (uiState.sessionKind == AdbSessionKind.Wifi) AppIcons.Wifi else AppIcons.CarLibrary,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Text(
                            text = statusTitle,
                            style = MiuixTheme.textStyles.subtitle,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.text,
                        )
                    }
                    val subtitle = when (phase) {
                        HomeConnectionPhase.CONNECTED -> {
                            val sid = uiState.vehicleSessionId?.let { " · 会话 #$it" }.orEmpty()
                            "$linkLabel$sid"
                        }
                        HomeConnectionPhase.CONNECTING -> uiState.statusDetail ?: "正在建立 ADB 会话与授权握手…"
                        HomeConnectionPhase.AUTH_FAILED -> uiState.statusDetail ?: "USB 权限或 ADB 授权未通过，请重新确认"
                        HomeConnectionPhase.LOST_OR_DISCONNECTED -> uiState.statusDetail ?: "会话已断开，可通过下方卡片重新连接"
                        HomeConnectionPhase.DISCONNECTED -> "请连接 USB OTG 车机或输入无线 ADB 地址"
                    }
                    Text(
                        text = subtitle,
                        style = MiuixTheme.textStyles.footnote1,
                        color = colors.text2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (phase == HomeConnectionPhase.CONNECTING) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (phase == HomeConnectionPhase.CONNECTED) {
                val snap = uiState.vehicleSnapshot
                val info = uiState.deviceInfo
                val isH6 = snap?.profile == VehicleProfile.H6 || uiState.matchedProfileId == "CA-0001"
                val vehicleName = when {
                    !uiState.matchedProfileTitle.isNullOrBlank() -> uiState.matchedProfileTitle
                    isH6 -> "哈弗 H6 车机"
                    else -> listOf(info.manufacturer, info.model)
                        .filter { it.isNotBlank() && it != "未知" }
                        .joinToString(" ")
                        .ifBlank { uiState.connectedDevice?.name ?: "已连接 Android 设备" }
                }
                val profileCode = uiState.matchedProfileId ?: if (isH6) "CA-0001" else "通用设备"
                val androidVer = buildString {
                    val ver = snap?.androidVersion ?: info.androidVersion.takeIf { it.isNotBlank() && it != "未知" }
                    val sdk = snap?.sdk?.toString() ?: info.sdk.takeIf { it.isNotBlank() && it != "未知" }
                    append(ver ?: "--")
                    if (sdk != null) append(" · SDK ").append(sdk)
                }
                val cpuCores = snap?.presentCores?.let { "$it 核" } ?: "--"
                val connectTime = uiState.connectDurationMillis?.let { "$it ms" } ?: "--"

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AppDimens.ControlRadius))
                        .background(colors.surface2)
                        .padding(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "车型识别",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = colors.text3,
                                )
                                Text(
                                    text = vehicleName,
                                    style = MiuixTheme.textStyles.body1,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.text,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(AppDimens.PillRadius))
                                    .background(colors.accentContainer)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = profileCode,
                                    color = colors.accentText,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            HeroMetricItem(
                                label = "Android 版本",
                                value = androidVer,
                                modifier = Modifier.weight(1f),
                            )
                            HeroMetricItem(
                                label = "CPU 核心",
                                value = cpuCores,
                                modifier = Modifier.weight(0.7f),
                            )
                            HeroMetricItem(
                                label = "连接耗时",
                                value = connectTime,
                                modifier = Modifier.weight(0.8f),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlatButton(
                        onClick = onDisconnectClick,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("断开连接", color = colors.danger)
                    }
                    FlatButton(
                        onClick = onVehicleCenterClick,
                        primary = true,
                        modifier = Modifier.weight(1.4f),
                    ) {
                        Text("进入车机中心")
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = colors.text3,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickShortcutsCard(
    connected: Boolean,
    onPerformanceClick: () -> Unit,
    onAppsClick: () -> Unit,
    onFullscreenClick: () -> Unit,
    onShellClick: () -> Unit,
) {
    CarAdbCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(
                title = "快捷入口",
                description = if (connected) "已连接设备可直接进入高频调试模块" else "连接车机后可对目标设备执行诊断与管理",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ShortcutTile(
                    icon = AppIcons.Performance,
                    label = "性能诊断",
                    onClick = onPerformanceClick,
                    modifier = Modifier.weight(1f),
                )
                ShortcutTile(
                    icon = MiuixIcons.GridView,
                    label = "应用管理",
                    onClick = onAppsClick,
                    modifier = Modifier.weight(1f),
                )
                ShortcutTile(
                    icon = AppIcons.CarLibrary,
                    label = "全屏管理",
                    onClick = onFullscreenClick,
                    modifier = Modifier.weight(1f),
                )
                ShortcutTile(
                    icon = AppIcons.Terminal,
                    label = "Shell",
                    onClick = onShellClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ShortcutTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(AppDimens.ControlRadius))
            .background(colors.surface2)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.brand,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun UsbOtgConnectCard(
    attachments: List<UsbOtgAttachment>,
    connectingDeviceName: String?,
    onRefreshClick: () -> Unit,
    onConnectClick: (String) -> Unit,
) {
    CarAdbCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionHeader(
                title = "USB OTG 连接",
                description = "通过有线 OTG 直连车机 ADB / Fastboot 接口",
                trailing = {
                    IconButton(
                        onClick = onRefreshClick,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Refresh,
                            contentDescription = stringResource(R.string.home_refresh_usb_desc),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
            )

            if (attachments.isEmpty()) {
                Text(
                    text = "暂未检测到 USB ADB / Fastboot 设备，请检查 OTG 线缆或车机开发者调试开关。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = CarAdbTheme.colors.text2,
                )
            } else {
                attachments.forEach { attachment ->
                    UsbOtgDeviceRow(
                        attachment = attachment,
                        connecting = attachment.deviceName == connectingDeviceName,
                        onConnectClick = { onConnectClick(attachment.deviceName) },
                    )
                }
            }
        }
    }
}

@Composable
private fun UsbOtgDeviceRow(
    attachment: UsbOtgAttachment,
    connecting: Boolean,
    onConnectClick: () -> Unit,
) {
    val modeLabel = when (attachment.mode) {
        UsbOtgMode.Adb -> "USB ADB"
        UsbOtgMode.Fastboot -> "USB Fastboot"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppDimens.ControlRadius))
            .background(CarAdbTheme.colors.surface2)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = MiuixIcons.Link,
            contentDescription = null,
            tint = CarAdbTheme.colors.accent,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = modeLabel,
                style = MiuixTheme.textStyles.subtitle,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(
                    if (attachment.hasPermission) R.string.device_authorized else R.string.device_unauthorized,
                ),
                color = CarAdbTheme.colors.text2,
                style = MiuixTheme.textStyles.footnote1,
            )
        }
        FlatButton(onClick = onConnectClick, enabled = !connecting, primary = true) {
            Text(stringResource(if (connecting) R.string.action_connecting else R.string.action_connect))
        }
    }
}

@Composable
private fun WirelessAdbConnectCard(
    endpoint: String,
    endpointError: String?,
    connectEnabled: Boolean,
    operationStatus: OperationStatus,
    onEndpointChanged: (String) -> Unit,
    onConnectClick: () -> Unit,
    onPairingClick: () -> Unit,
    onDiscoveryClick: () -> Unit,
) {
    CarAdbCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionHeader(
                title = "无线 ADB 连接",
                description = "手动输入车机 IP 与端口，或通过局域网发现 / 无线配对连接",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = onPairingClick, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = AppIcons.Wifi,
                                contentDescription = stringResource(R.string.action_wireless_pairing),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(onClick = onDiscoveryClick, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = MiuixIcons.Search,
                                contentDescription = stringResource(R.string.action_discover_devices),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
            )
            TextField(
                value = endpoint,
                onValueChange = onEndpointChanged,
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.home_endpoint_label),
                singleLine = true,
            )
            endpointError?.let {
                Text(it, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.error)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                FlatButton(onClick = onConnectClick, enabled = connectEnabled, primary = true) {
                    Text(stringResource(R.string.action_connect))
                }
            }
            OperationStatusMessage(status = operationStatus)
        }
    }
}

@Composable
private fun OperationStatusMessage(status: OperationStatus) {
    when (status) {
        OperationStatus.Idle -> Unit
        is OperationStatus.Running -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
                text = status.text,
                color = CarAdbTheme.colors.text2,
                style = MiuixTheme.textStyles.footnote1,
            )
        }
        is OperationStatus.Success -> Text(
            text = status.text,
            color = CarAdbTheme.colors.accentText,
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
private fun RecentDevicesCard(
    devices: List<AdbDevice>,
    onDeviceClick: (AdbDevice) -> Unit,
) {
    CarAdbCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionHeader(title = stringResource(R.string.home_recent_devices_title))

            if (devices.isEmpty()) {
                EmptyState(title = stringResource(R.string.home_no_recent_devices))
            } else {
                devices.forEach { device ->
                    RecentDeviceRow(
                        device = device,
                        onClick = { onDeviceClick(device) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentDeviceRow(
    device: AdbDevice,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppDimens.ControlRadius))
            .clickable(onClick = onClick)
            .padding(vertical = AppDimens.CompactGap),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                style = MiuixTheme.textStyles.subtitle,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = when (device.linkKind) {
                    AdbLinkKind.Wifi -> "${device.host}:${device.port}"
                    AdbLinkKind.UsbOtg -> device.linkKind.label
                },
                color = CarAdbTheme.colors.text2,
                style = MiuixTheme.textStyles.footnote1,
            )
        }
        AppStatusBadge(state = device.connectionState)
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
