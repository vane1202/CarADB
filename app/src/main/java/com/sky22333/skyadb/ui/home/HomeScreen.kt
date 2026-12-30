package com.sky22333.skyadb.ui.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.sky22333.skyadb.command.CommandRisk
import com.sky22333.skyadb.model.AdbDevice
import com.sky22333.skyadb.model.AdbLinkKind
import com.sky22333.skyadb.model.OperationStatus
import com.sky22333.skyadb.ui.components.AppIcons
import com.sky22333.skyadb.ui.components.AppStatusBadge
import com.sky22333.skyadb.ui.components.CarAdbCard
import com.sky22333.skyadb.ui.components.CarAdbLogoMark
import com.sky22333.skyadb.ui.components.CarAdbRiskBadge
import com.sky22333.skyadb.ui.components.EmptyState
import com.sky22333.skyadb.ui.components.HalcyonCurvedHeroBackdrop
import com.sky22333.skyadb.ui.components.HalcyonEditorialTile
import com.sky22333.skyadb.ui.components.HalcyonHeroIconButton
import com.sky22333.skyadb.ui.components.HalcyonPillButton
import com.sky22333.skyadb.ui.components.HalcyonRecessedPanel
import com.sky22333.skyadb.ui.components.HalcyonStatusPill
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.components.TextField
import com.sky22333.skyadb.ui.diagnostics.TrialSummaryCard
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import com.sky22333.skyadb.usb.UsbOtgAttachment
import com.sky22333.skyadb.usb.UsbOtgMode
import com.sky22333.skyadb.vehicle.VehicleProfile
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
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
    val colors = CarAdbTheme.colors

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

    val isConnected = uiState.connectionPhase == HomeConnectionPhase.CONNECTED

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .testTag("home_screen_root"),
        contentPadding = PaddingValues(bottom = AppDimens.ScreenPadding + bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Curved Dark Halcyon Hero + Overlapping Recessed Status & Shortcuts Panel
        item(key = "home_hero_and_overview") {
            Box(modifier = Modifier.fillMaxWidth()) {
                HalcyonCurvedHeroBackdrop(height = 250.dp)

                Column(modifier = Modifier.fillMaxWidth()) {
                    HomeHalcyonHeroHeader(
                        uiState = uiState,
                        onRefreshUsbClick = viewModel::refreshUsbDevices,
                        onDisconnectClick = viewModel::onDisconnectClicked,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    if (!returnVehicleProfileTitle.isNullOrBlank()) {
                        ReturnVehicleGuideBanner(
                            profileTitle = returnVehicleProfileTitle,
                            onReturnClick = onReturnToVehicleLibrary,
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                        )
                    }

                    HalcyonRecessedPanel(
                        title = "连接状态与快捷入口",
                        meta = if (isConnected) {
                            uiState.connectDurationMillis?.let { "握手 $it ms" }
                        } else {
                            "R0 默认只读"
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        DeviceStatusOverviewCard(
                            uiState = uiState,
                            onDisconnectClick = viewModel::onDisconnectClicked,
                            onVehicleCenterClick = onVehicleCenterClick,
                        )
                        QuickShortcutsGrid(
                            onPerformanceClick = onPerformanceClick,
                            onAppsClick = onAppsClick,
                            onFullscreenClick = onFullscreenClick,
                            onShellClick = onShellClick,
                        )
                    }
                }
            }
        }

        // 2. Recessed Connection Methods Panel (USB OTG & Wireless ADB)
        item(key = "home_connect_methods") {
            HalcyonRecessedPanel(
                title = "接入方式",
                meta = "USB OTG · 无线 ADB",
                modifier = Modifier.padding(horizontal = 12.dp),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth >= 640.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            UsbOtgConnectCard(
                                attachments = uiState.usbAttachments,
                                connectingDeviceName = uiState.connectingUsbDeviceName,
                                onRefreshClick = viewModel::refreshUsbDevices,
                                onConnectClick = viewModel::onUsbConnectClicked,
                                modifier = Modifier.weight(1f),
                            )
                            WirelessAdbConnectCard(
                                endpoint = uiState.endpoint,
                                endpointError = uiState.endpointError,
                                connectEnabled = uiState.connectEnabled,
                                operationStatus = uiState.operationStatus,
                                onEndpointChanged = viewModel::onEndpointChanged,
                                onConnectClick = viewModel::onConnectClicked,
                                onPairingClick = onPairingClick,
                                onDiscoveryClick = onDiscoveryClick,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            UsbOtgConnectCard(
                                attachments = uiState.usbAttachments,
                                connectingDeviceName = uiState.connectingUsbDeviceName,
                                onRefreshClick = viewModel::refreshUsbDevices,
                                onConnectClick = viewModel::onUsbConnectClicked,
                            )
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
                    }
                }
            }
        }

        // 3. Recessed Diagnostics & Recent Devices Panel
        item(key = "home_logs_and_recent") {
            HalcyonRecessedPanel(
                title = "实车日志与历史设备",
                meta = "${uiState.recentDevices.size} 台历史设备",
                modifier = Modifier.padding(horizontal = 12.dp),
            ) {
                TrialSummaryCard(onViewDiagnosticsClick = onDiagnosticsClick)
                RecentDevicesCard(
                    devices = uiState.recentDevices,
                    onDeviceClick = viewModel::onRecentDeviceSelected,
                )
            }
        }
    }
}

@Composable
private fun HomeHalcyonHeroHeader(
    uiState: HomeUiState,
    onRefreshUsbClick: () -> Unit,
    onDisconnectClick: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val phase = uiState.connectionPhase

    val (pillText, pillFg, pillBg) = when (phase) {
        HomeConnectionPhase.CONNECTED -> Triple("已连接 · 就绪", Color(0xFF4AE8BC), Color(0x2A00C896))
        HomeConnectionPhase.CONNECTING -> Triple("连接中", Color(0xFF7BB2FF), Color(0x2A2F6FDB))
        HomeConnectionPhase.AUTH_FAILED -> Triple("授权失败", Color(0xFFFF7A7A), Color(0x2AD93B3B))
        HomeConnectionPhase.LOST_OR_DISCONNECTED -> Triple("连接已断开", Color(0xFFF6C85F), Color(0x2AF2B636))
        HomeConnectionPhase.DISCONNECTED -> Triple("未连接 · 待接入", colors.onHeroSecondary, Color(0x249FB0C4))
    }

    val linkLabel = when (uiState.sessionKind) {
        AdbSessionKind.UsbAdb -> "USB ADB"
        AdbSessionKind.UsbFastboot -> "USB Fastboot"
        AdbSessionKind.Wifi -> "无线 ADB"
        AdbSessionKind.None -> when (uiState.connectedDevice?.linkKind) {
            AdbLinkKind.UsbOtg -> "USB OTG"
            AdbLinkKind.Wifi -> "无线 ADB"
            null -> "USB OTG / Wi-Fi"
        }
    }

    val snap = uiState.vehicleSnapshot
    val info = uiState.deviceInfo
    val isH6 = snap?.profile == VehicleProfile.H6 || uiState.matchedProfileId == "CA-0001"
    val heroTitle = when (phase) {
        HomeConnectionPhase.CONNECTED -> when {
            !uiState.matchedProfileTitle.isNullOrBlank() -> uiState.matchedProfileTitle
            isH6 -> "哈弗 H6 车机"
            else -> listOf(info.manufacturer, info.model)
                .filter { it.isNotBlank() && it != "未知" }
                .joinToString(" ")
                .ifBlank { uiState.connectedDevice?.name ?: "已连接车机设备" }
        }
        HomeConnectionPhase.CONNECTING -> "正在建立 ADB 会话…"
        HomeConnectionPhase.AUTH_FAILED -> "车机授权未通过"
        HomeConnectionPhase.LOST_OR_DISCONNECTED -> "车机会话已断开"
        HomeConnectionPhase.DISCONNECTED -> "CarADB 车机控制台"
    }

    val heroSubtitle = when (phase) {
        HomeConnectionPhase.CONNECTED -> buildList {
            uiState.matchedProfileId?.let { add(it) } ?: if (isH6) add("CA-0001") else Unit
            add(linkLabel)
            uiState.vehicleSessionId?.let { add("Session #$it") }
        }.joinToString(" · ")
        HomeConnectionPhase.CONNECTING -> uiState.statusDetail ?: "等待车机确认调试授权…"
        HomeConnectionPhase.AUTH_FAILED -> uiState.statusDetail ?: "请检查 USB 权限或在车机端允许调试"
        HomeConnectionPhase.LOST_OR_DISCONNECTED -> uiState.statusDetail ?: "可通过下方 USB OTG 或无线地址重新连接"
        HomeConnectionPhase.DISCONNECTED -> "连接 USB OTG 车机或输入无线 ADB 地址开始诊断"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                CarAdbLogoMark(
                    size = 24.dp,
                    primaryColor = colors.onHero,
                    accentColor = colors.accent,
                )
                Text(
                    text = stringResource(R.string.home_title),
                    color = colors.onHeroSecondary,
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HalcyonHeroIconButton(onClick = onRefreshUsbClick) {
                    Icon(
                        imageVector = MiuixIcons.Refresh,
                        contentDescription = stringResource(R.string.home_refresh_usb_desc),
                        tint = colors.onHero,
                        modifier = Modifier.size(17.dp),
                    )
                }
                if (uiState.canDisconnect) {
                    HalcyonHeroIconButton(onClick = onDisconnectClick) {
                        Icon(
                            imageVector = MiuixIcons.Remove,
                            contentDescription = stringResource(R.string.action_disconnect),
                            tint = Color(0xFFFF8A8A),
                            modifier = Modifier.size(17.dp),
                        )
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
            Text(
                text = linkLabel,
                color = colors.onHeroSecondary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = heroTitle,
                color = colors.onHero,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                maxLines = 1,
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
private fun ReturnVehicleGuideBanner(
    profileTitle: String,
    onReturnClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    CarAdbCard(
        modifier = modifier.testTag("home_return_vehicle_banner"),
        borderColor = colors.accent.copy(alpha = 0.55f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.vl_home_return_banner, profileTitle),
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.footnote1,
                color = colors.text,
            )
            HalcyonPillButton(
                text = stringResource(R.string.vl_return_to_guide),
                onClick = onReturnClick,
                primary = true,
                modifier = Modifier.testTag("home_return_vehicle_btn"),
            )
        }
    }
}

@Composable
private fun DeviceStatusOverviewCard(
    uiState: HomeUiState,
    onDisconnectClick: () -> Unit,
    onVehicleCenterClick: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val phase = uiState.connectionPhase
    val cardShape = RoundedCornerShape(AppDimens.CardRadius)
    val insetShape = RoundedCornerShape(AppDimens.ControlRadius)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surface)
            .border(
                BorderStroke(
                    1.dp,
                    if (phase == HomeConnectionPhase.CONNECTED) colors.accent.copy(alpha = 0.45f) else colors.border,
                ),
                cardShape,
            ),
    ) {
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

            // Halcyon inset vehicle identity tile
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .clip(insetShape)
                    .background(Brush.verticalGradient(listOf(colors.insetTileTop, colors.insetTileBottom)))
                    .border(BorderStroke(1.dp, colors.border), insetShape)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "已识别目标车机",
                            fontSize = 11.5.sp,
                            color = colors.text3,
                        )
                        Text(
                            text = vehicleName,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HalcyonPillButton(
                        text = "进入车机中心",
                        onClick = onVehicleCenterClick,
                        primary = true,
                        modifier = Modifier.weight(1.35f),
                    )
                    HalcyonPillButton(
                        text = "断开连接",
                        onClick = onDisconnectClick,
                        danger = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = colors.border)

            // 3-column monospace telemetry strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HeroMetricItem(
                    label = "Android 版本",
                    value = androidVer,
                    modifier = Modifier.weight(1.2f),
                )
                HeroMetricItem(
                    label = "CPU 核心",
                    value = cpuCores,
                    modifier = Modifier.weight(0.75f),
                )
                HeroMetricItem(
                    label = "握手耗时",
                    value = connectTime,
                    modifier = Modifier.weight(0.85f),
                )
            }
        } else {
            // Disconnected / Connecting / Auth Failed / Lost inset status tile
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
                        text = when (phase) {
                            HomeConnectionPhase.CONNECTING -> "正在握手连接"
                            HomeConnectionPhase.AUTH_FAILED -> "授权未通过"
                            HomeConnectionPhase.LOST_OR_DISCONNECTED -> "会话已断开"
                            else -> "未连接车机"
                        },
                        color = colors.text,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    CarAdbRiskBadge(
                        level = if (phase == HomeConnectionPhase.AUTH_FAILED) CommandRisk.R2 else CommandRisk.R0,
                    )
                }
                Text(
                    text = when (phase) {
                        HomeConnectionPhase.CONNECTING -> uiState.statusDetail ?: "正在建立 ADB 会话与授权握手…"
                        HomeConnectionPhase.AUTH_FAILED -> uiState.statusDetail ?: "USB 权限或 ADB 授权未通过，请重新确认"
                        HomeConnectionPhase.LOST_OR_DISCONNECTED -> uiState.statusDetail ?: "会话已断开，可通过下方卡片重新连接"
                        else -> "请连接 USB OTG 车机或输入无线 ADB 地址，默认仅执行只读探测。"
                    },
                    color = colors.text2,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                if (phase == HomeConnectionPhase.CONNECTING) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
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
            fontSize = 11.sp,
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
private fun QuickShortcutsGrid(
    onPerformanceClick: () -> Unit,
    onAppsClick: () -> Unit,
    onFullscreenClick: () -> Unit,
    onShellClick: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 600.dp
        if (wide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                HalcyonEditorialTile(
                    title = "性能诊断",
                    subtitle = "CPU、内存与存储",
                    icon = AppIcons.Performance,
                    accent = true,
                    onClick = onPerformanceClick,
                    modifier = Modifier.weight(1f),
                )
                HalcyonEditorialTile(
                    title = "应用管理",
                    subtitle = "只读清单与卸载",
                    icon = MiuixIcons.GridView,
                    accent = true,
                    onClick = onAppsClick,
                    modifier = Modifier.weight(1f),
                )
                HalcyonEditorialTile(
                    title = "全屏管理",
                    subtitle = "第三方全屏策略",
                    icon = AppIcons.CarLibrary,
                    onClick = onFullscreenClick,
                    modifier = Modifier.weight(1f),
                )
                HalcyonEditorialTile(
                    title = "Shell",
                    subtitle = "R0–R3 风险终端",
                    icon = AppIcons.Terminal,
                    onClick = onShellClick,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    HalcyonEditorialTile(
                        title = "性能诊断",
                        subtitle = "CPU、内存与存储",
                        icon = AppIcons.Performance,
                        accent = true,
                        onClick = onPerformanceClick,
                        modifier = Modifier.weight(1f),
                    )
                    HalcyonEditorialTile(
                        title = "应用管理",
                        subtitle = "只读清单与卸载",
                        icon = MiuixIcons.GridView,
                        accent = true,
                        onClick = onAppsClick,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    HalcyonEditorialTile(
                        title = "全屏管理",
                        subtitle = "第三方全屏策略",
                        icon = AppIcons.CarLibrary,
                        onClick = onFullscreenClick,
                        modifier = Modifier.weight(1f),
                    )
                    HalcyonEditorialTile(
                        title = "Shell",
                        subtitle = "R0–R3 风险终端",
                        icon = AppIcons.Terminal,
                        onClick = onShellClick,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun UsbOtgConnectCard(
    attachments: List<UsbOtgAttachment>,
    connectingDeviceName: String?,
    onRefreshClick: () -> Unit,
    onConnectClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    CarAdbCard(modifier = modifier) {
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
                val emptyShape = RoundedCornerShape(AppDimens.ControlRadius)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(emptyShape)
                        .background(colors.insetTileBottom)
                        .border(BorderStroke(1.dp, colors.border), emptyShape)
                        .padding(12.dp),
                ) {
                    Text(
                        text = "暂未检测到 USB ADB / Fastboot 设备，请检查 OTG 线缆或车机开发者调试开关。",
                        style = MiuixTheme.textStyles.footnote1,
                        color = colors.text2,
                    )
                }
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
    val colors = CarAdbTheme.colors
    val modeLabel = when (attachment.mode) {
        UsbOtgMode.Adb -> "USB ADB"
        UsbOtgMode.Fastboot -> "USB Fastboot"
    }
    val rowShape = RoundedCornerShape(AppDimens.ControlRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(colors.insetTileBottom)
            .border(BorderStroke(1.dp, colors.border), rowShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(colors.accentContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MiuixIcons.Link,
                contentDescription = null,
                tint = colors.accentText,
                modifier = Modifier.size(18.dp),
            )
        }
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
                color = colors.text2,
                style = MiuixTheme.textStyles.footnote1,
            )
        }
        HalcyonPillButton(
            text = stringResource(if (connecting) R.string.action_connecting else R.string.action_connect),
            onClick = onConnectClick,
            primary = true,
            enabled = !connecting,
        )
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
    modifier: Modifier = Modifier,
) {
    CarAdbCard(modifier = modifier) {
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
                HalcyonPillButton(
                    text = stringResource(R.string.action_connect),
                    onClick = onConnectClick,
                    primary = true,
                    enabled = connectEnabled,
                )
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
    val colors = CarAdbTheme.colors
    CarAdbCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionHeader(title = stringResource(R.string.home_recent_devices_title))

            if (devices.isEmpty()) {
                EmptyState(title = stringResource(R.string.home_no_recent_devices))
            } else {
                devices.forEachIndexed { index, device ->
                    RecentDeviceRow(
                        device = device,
                        onClick = { onDeviceClick(device) },
                    )
                    if (index < devices.lastIndex) {
                        HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    }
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
    val colors = CarAdbTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppDimens.ControlRadius))
            .clickable(onClick = onClick)
            .padding(vertical = AppDimens.CompactGap),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = device.name,
                style = MiuixTheme.textStyles.subtitle,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = when (device.linkKind) {
                    AdbLinkKind.Wifi -> "${device.host}:${device.port}"
                    AdbLinkKind.UsbOtg -> device.linkKind.label
                },
                color = colors.text2,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AppStatusBadge(state = device.connectionState)
    }
}
