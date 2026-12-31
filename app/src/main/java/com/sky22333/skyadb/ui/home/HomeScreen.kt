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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.sky22333.skyadb.ui.components.HalcyonStatusBarSpacer
import com.sky22333.skyadb.ui.components.HalcyonStatusPill
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.components.TextField
import com.sky22333.skyadb.ui.diagnostics.TrialSummaryCard
import com.sky22333.skyadb.ui.state.ConnectionStatusKind
import com.sky22333.skyadb.ui.state.DeviceSessionPresentationMapper
import com.sky22333.skyadb.ui.state.TransportLinkKind
import com.sky22333.skyadb.ui.state.VehicleMatchStatusKind
import com.sky22333.skyadb.ui.state.VehicleReadStatusKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import com.sky22333.skyadb.usb.UsbOtgAttachment
import com.sky22333.skyadb.usb.UsbOtgMode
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
    onOpenDeviceClick: () -> Unit = {},
    onOpenVehicleLibrary: (String) -> Unit = {},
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

    HomeContent(
        uiState = uiState,
        bottomPadding = bottomPadding,
        onPairingClick = onPairingClick,
        onDiscoveryClick = onDiscoveryClick,
        onVehicleCenterClick = onVehicleCenterClick,
        onPerformanceClick = onPerformanceClick,
        onAppsClick = onAppsClick,
        onFullscreenClick = onFullscreenClick,
        onShellClick = onShellClick,
        onDiagnosticsClick = onDiagnosticsClick,
        onOpenDeviceClick = onOpenDeviceClick,
        onOpenVehicleLibrary = onOpenVehicleLibrary,
        onRefreshUsbClick = viewModel::refreshUsbDevices,
        onUsbConnectClick = viewModel::onUsbConnectClicked,
        onEndpointChanged = viewModel::onEndpointChanged,
        onConnectClick = viewModel::onConnectClicked,
        onDisconnectClick = viewModel::onDisconnectClicked,
        onRecentDeviceSelected = viewModel::onRecentDeviceSelected,
        returnVehicleProfileTitle = returnVehicleProfileTitle,
        onReturnToVehicleLibrary = onReturnToVehicleLibrary,
    )
}

@Composable
internal fun HomeContent(
    uiState: HomeUiState,
    bottomPadding: Dp = 0.dp,
    onPairingClick: () -> Unit = {},
    onDiscoveryClick: () -> Unit = {},
    onVehicleCenterClick: () -> Unit = {},
    onPerformanceClick: () -> Unit = {},
    onAppsClick: () -> Unit = {},
    onFullscreenClick: () -> Unit = {},
    onShellClick: () -> Unit = {},
    onDiagnosticsClick: () -> Unit = {},
    onOpenDeviceClick: () -> Unit = {},
    onOpenVehicleLibrary: (String) -> Unit = {},
    onRefreshUsbClick: () -> Unit = {},
    onUsbConnectClick: (String) -> Unit = {},
    onEndpointChanged: (String) -> Unit = {},
    onConnectClick: () -> Unit = {},
    onDisconnectClick: () -> Unit = {},
    onRecentDeviceSelected: (AdbDevice) -> Unit = {},
    returnVehicleProfileTitle: String? = null,
    onReturnToVehicleLibrary: () -> Unit = {},
) {
    val colors = CarAdbTheme.colors
    val presentation = uiState.sessionPresentation
    val isConnected = presentation.isConnected

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .testTag("home_screen_root"),
    ) {
        HalcyonStatusBarSpacer()

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = AppDimens.ScreenPadding + bottomPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (isConnected) {
                // Connected: Hero + Session Overview & Shortcuts first, then Connection Methods
                item(key = "home_hero_connected") {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        HalcyonCurvedHeroBackdrop(height = 200.dp)

                        Column(modifier = Modifier.fillMaxWidth()) {
                            HomeHalcyonHeroHeader(
                                uiState = uiState,
                                onRefreshUsbClick = onRefreshUsbClick,
                                onDisconnectClick = onDisconnectClick,
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            if (!returnVehicleProfileTitle.isNullOrBlank()) {
                                ReturnVehicleGuideBanner(
                                    profileTitle = returnVehicleProfileTitle,
                                    onReturnClick = onReturnToVehicleLibrary,
                                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                )
                            }

                            HalcyonRecessedPanel(
                                title = stringResource(R.string.home_panel_status_shortcuts),
                                meta = uiState.connectDurationMillis?.let {
                                    stringResource(R.string.home_handshake_ms, it)
                                } ?: stringResource(R.string.halcyon_ro_default_meta),
                                modifier = Modifier.padding(horizontal = 12.dp),
                            ) {
                                DeviceStatusOverviewCard(
                                    uiState = uiState,
                                    onDisconnectClick = onDisconnectClick,
                                    onVehicleCenterClick = onVehicleCenterClick,
                                    onOpenDeviceClick = onOpenDeviceClick,
                                    onOpenVehicleLibrary = onOpenVehicleLibrary,
                                )
                                if (presentation.allowsAdbActions) {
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
                }

                item(key = "home_connect_methods") {
                    ConnectionMethodsPanel(
                        uiState = uiState,
                        onRefreshUsbClick = onRefreshUsbClick,
                        onUsbConnectClick = onUsbConnectClick,
                        onEndpointChanged = onEndpointChanged,
                        onConnectClick = onConnectClick,
                        onPairingClick = onPairingClick,
                        onDiscoveryClick = onDiscoveryClick,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            } else {
                // Offline: Hero + Connection Methods FIRST above the fold on 390 dp phone
                item(key = "home_hero_offline") {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        HalcyonCurvedHeroBackdrop(height = 194.dp)

                        Column(modifier = Modifier.fillMaxWidth()) {
                            HomeHalcyonHeroHeader(
                                uiState = uiState,
                                onRefreshUsbClick = onRefreshUsbClick,
                                onDisconnectClick = onDisconnectClick,
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            if (!returnVehicleProfileTitle.isNullOrBlank()) {
                                ReturnVehicleGuideBanner(
                                    profileTitle = returnVehicleProfileTitle,
                                    onReturnClick = onReturnToVehicleLibrary,
                                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                )
                            }

                            ConnectionMethodsPanel(
                                uiState = uiState,
                                onRefreshUsbClick = onRefreshUsbClick,
                                onUsbConnectClick = onUsbConnectClick,
                                onEndpointChanged = onEndpointChanged,
                                onConnectClick = onConnectClick,
                                onPairingClick = onPairingClick,
                                onDiscoveryClick = onDiscoveryClick,
                                showStatusTile = presentation.connectionKind != ConnectionStatusKind.DISCONNECTED,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }
                    }
                }

                item(key = "home_quick_shortcuts_offline") {
                    HalcyonRecessedPanel(
                        title = stringResource(R.string.home_panel_shortcuts_only),
                        meta = stringResource(R.string.halcyon_ro_default_meta),
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        QuickShortcutsGrid(
                            onPerformanceClick = onPerformanceClick,
                            onAppsClick = onAppsClick,
                            onFullscreenClick = onFullscreenClick,
                            onShellClick = onShellClick,
                        )
                    }
                }
            }

            // Diagnostics & Recent Devices Panel
            item(key = "home_logs_and_recent") {
                HalcyonRecessedPanel(
                    title = stringResource(R.string.home_panel_logs_recent),
                    meta = stringResource(R.string.home_recent_count_meta, uiState.recentDevices.size),
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    TrialSummaryCard(onViewDiagnosticsClick = onDiagnosticsClick)
                    RecentDevicesCard(
                        devices = uiState.recentDevices,
                        onDeviceClick = onRecentDeviceSelected,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectionMethodsPanel(
    uiState: HomeUiState,
    onRefreshUsbClick: () -> Unit,
    onUsbConnectClick: (String) -> Unit,
    onEndpointChanged: (String) -> Unit,
    onConnectClick: () -> Unit,
    onPairingClick: () -> Unit,
    onDiscoveryClick: () -> Unit,
    modifier: Modifier = Modifier,
    showStatusTile: Boolean = false,
) {
    HalcyonRecessedPanel(
        title = stringResource(R.string.home_panel_connect_methods),
        meta = stringResource(R.string.home_panel_connect_meta),
        modifier = modifier,
    ) {
        if (showStatusTile) {
            OfflineStatusBanner(uiState = uiState)
        }
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 640.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    UsbOtgConnectCard(
                        attachments = uiState.usbAttachments,
                        connectingDeviceName = uiState.connectingUsbDeviceName,
                        onRefreshClick = onRefreshUsbClick,
                        onConnectClick = onUsbConnectClick,
                        modifier = Modifier.weight(1f),
                    )
                    WirelessAdbConnectCard(
                        endpoint = uiState.endpoint,
                        endpointError = uiState.endpointError,
                        connectEnabled = uiState.connectEnabled,
                        operationStatus = uiState.operationStatus,
                        onEndpointChanged = onEndpointChanged,
                        onConnectClick = onConnectClick,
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
                        onRefreshClick = onRefreshUsbClick,
                        onConnectClick = onUsbConnectClick,
                    )
                    WirelessAdbConnectCard(
                        endpoint = uiState.endpoint,
                        endpointError = uiState.endpointError,
                        connectEnabled = uiState.connectEnabled,
                        operationStatus = uiState.operationStatus,
                        onEndpointChanged = onEndpointChanged,
                        onConnectClick = onConnectClick,
                        onPairingClick = onPairingClick,
                        onDiscoveryClick = onDiscoveryClick,
                    )
                }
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
    val presentation = uiState.sessionPresentation
    val connKind = presentation.connectionKind
    val match = presentation.match

    val (pillText, pillFg, pillBg) = when (connKind) {
        ConnectionStatusKind.CONNECTED_ADB -> Triple(
            stringResource(R.string.home_status_connected_adb),
            Color(0xFF4AE8BC),
            Color(0x2A00C896),
        )
        ConnectionStatusKind.CONNECTED_FASTBOOT -> Triple(
            stringResource(R.string.home_status_connected_fastboot),
            Color(0xFFF6C85F),
            Color(0x2AF2B636),
        )
        ConnectionStatusKind.CONNECTING -> Triple(
            stringResource(R.string.home_status_connecting),
            Color(0xFF7BB2FF),
            Color(0x2A2F6FDB),
        )
        ConnectionStatusKind.AUTH_FAILED -> Triple(
            stringResource(R.string.home_status_auth_failed),
            Color(0xFFFF7A7A),
            Color(0x2AD93B3B),
        )
        ConnectionStatusKind.LOST_OR_DISCONNECTED -> Triple(
            stringResource(R.string.home_status_disconnected_lost),
            Color(0xFFF6C85F),
            Color(0x2AF2B636),
        )
        ConnectionStatusKind.DISCONNECTED -> Triple(
            stringResource(R.string.home_status_offline),
            colors.onHeroSecondary,
            Color(0x249FB0C4),
        )
    }

    val linkLabel = when (presentation.linkKind) {
        TransportLinkKind.USB_ADB -> "USB ADB"
        TransportLinkKind.USB_FASTBOOT -> "USB Fastboot"
        TransportLinkKind.WIFI_ADB -> "Wi-Fi ADB"
        TransportLinkKind.NONE -> "USB OTG / Wi-Fi"
    }

    val heroTitle = when (connKind) {
        ConnectionStatusKind.CONNECTED_ADB -> when {
            match.isConfirmedMatch && !match.confirmedProfileTitle.isNullOrBlank() ->
                match.confirmedProfileTitle
            !presentation.deviceDisplayName.isNullOrBlank() ->
                presentation.deviceDisplayName
            else -> stringResource(R.string.home_hero_title_generic_device)
        }
        ConnectionStatusKind.CONNECTED_FASTBOOT ->
            presentation.deviceDisplayName ?: stringResource(R.string.home_match_fastboot)
        ConnectionStatusKind.CONNECTING -> stringResource(R.string.home_hero_title_connecting)
        ConnectionStatusKind.AUTH_FAILED -> stringResource(R.string.home_hero_title_auth_failed)
        ConnectionStatusKind.LOST_OR_DISCONNECTED -> stringResource(R.string.home_hero_title_lost)
        ConnectionStatusKind.DISCONNECTED -> stringResource(R.string.home_hero_title_offline)
    }

    val heroSubtitle = when (connKind) {
        ConnectionStatusKind.CONNECTED_ADB -> buildList {
            if (match.isConfirmedMatch && !match.confirmedProfileId.isNullOrBlank()) {
                add(match.confirmedProfileId)
            }
            add(linkLabel)
            uiState.vehicleSessionId?.let { add("Session #$it") }
        }.joinToString(" · ")
        ConnectionStatusKind.CONNECTED_FASTBOOT -> "$linkLabel · Bootloader"
        ConnectionStatusKind.CONNECTING ->
            uiState.statusDetail ?: stringResource(R.string.home_hero_sub_connecting)
        ConnectionStatusKind.AUTH_FAILED ->
            uiState.statusDetail ?: stringResource(R.string.home_hero_sub_auth_failed)
        ConnectionStatusKind.LOST_OR_DISCONNECTED ->
            uiState.statusDetail ?: stringResource(R.string.home_hero_sub_lost)
        ConnectionStatusKind.DISCONNECTED ->
            stringResource(R.string.home_hero_sub_offline)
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
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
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
                fontSize = 21.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                maxLines = 1,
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
private fun OfflineStatusBanner(uiState: HomeUiState) {
    val colors = CarAdbTheme.colors
    val kind = uiState.sessionPresentation.connectionKind
    val insetShape = RoundedCornerShape(AppDimens.ControlRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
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
                text = when (kind) {
                    ConnectionStatusKind.CONNECTING -> stringResource(R.string.home_status_connecting)
                    ConnectionStatusKind.AUTH_FAILED -> stringResource(R.string.home_status_auth_failed)
                    ConnectionStatusKind.LOST_OR_DISCONNECTED -> stringResource(R.string.home_status_disconnected_lost)
                    else -> stringResource(R.string.home_offline_card_title)
                },
                color = colors.text,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            CarAdbRiskBadge(
                level = if (kind == ConnectionStatusKind.AUTH_FAILED) CommandRisk.R2 else CommandRisk.R0,
            )
        }
        Text(
            text = when (kind) {
                ConnectionStatusKind.CONNECTING ->
                    uiState.statusDetail ?: stringResource(R.string.home_hero_sub_connecting)
                ConnectionStatusKind.AUTH_FAILED ->
                    uiState.statusDetail ?: stringResource(R.string.home_hero_sub_auth_failed)
                ConnectionStatusKind.LOST_OR_DISCONNECTED ->
                    uiState.statusDetail ?: stringResource(R.string.home_hero_sub_lost)
                else -> stringResource(R.string.home_offline_card_desc)
            },
            color = colors.text2,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
        if (kind == ConnectionStatusKind.CONNECTING) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun DeviceStatusOverviewCard(
    uiState: HomeUiState,
    onDisconnectClick: () -> Unit,
    onVehicleCenterClick: () -> Unit,
    onOpenDeviceClick: () -> Unit,
    onOpenVehicleLibrary: (String) -> Unit,
) {
    val colors = CarAdbTheme.colors
    val presentation = uiState.sessionPresentation
    val match = presentation.match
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
                    if (presentation.isFastboot) colors.warning.copy(alpha = 0.55f)
                    else colors.accent.copy(alpha = 0.45f),
                ),
                cardShape,
            ),
    ) {
        if (presentation.isFastboot) {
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
                            text = stringResource(R.string.home_match_fastboot),
                            fontSize = 11.5.sp,
                            color = colors.warning,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = presentation.deviceDisplayName ?: stringResource(R.string.fb_device),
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
                            .background(colors.warningContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_badge_fastboot),
                            color = colors.warning,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.home_match_fastboot_desc),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = colors.text2,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HalcyonPillButton(
                        text = stringResource(R.string.home_action_open_device_tab),
                        onClick = onOpenDeviceClick,
                        primary = true,
                        modifier = Modifier.weight(1.3f),
                    )
                    HalcyonPillButton(
                        text = stringResource(R.string.action_disconnect),
                        onClick = onDisconnectClick,
                        danger = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            return@Column
        }

        val read = presentation.read
        val snap = read.snapshot
        val info = uiState.deviceInfo

        val statusLabel = when (match.kind) {
            VehicleMatchStatusKind.MATCHED_EXACT -> stringResource(R.string.home_match_confirmed)
            VehicleMatchStatusKind.MATCHED_FIRMWARE_UNVERIFIED -> stringResource(R.string.home_match_confirmed_unverified_fw)
            VehicleMatchStatusKind.POSSIBLE_CANDIDATES -> if (match.candidates.isNotEmpty()) {
                stringResource(R.string.home_match_candidates, match.candidates.size)
            } else {
                stringResource(R.string.home_match_candidates_clue)
            }
            VehicleMatchStatusKind.CATALOG_LOADING,
            VehicleMatchStatusKind.PENDING_IDENTITY,
            -> stringResource(R.string.home_match_pending)
            VehicleMatchStatusKind.UNMATCHED,
            VehicleMatchStatusKind.NONE,
            -> stringResource(R.string.home_match_unmatched)
        }

        val vehicleTitle = when {
            match.isConfirmedMatch && !match.confirmedProfileTitle.isNullOrBlank() ->
                match.confirmedProfileTitle
            !presentation.deviceDisplayName.isNullOrBlank() ->
                presentation.deviceDisplayName
            else -> stringResource(R.string.home_hero_title_generic_device)
        }

        val (badgeText, badgeFg, badgeBg) = when (match.kind) {
            VehicleMatchStatusKind.MATCHED_EXACT -> Triple(
                match.confirmedProfileId ?: "—",
                colors.accentText,
                colors.accentContainer,
            )
            VehicleMatchStatusKind.MATCHED_FIRMWARE_UNVERIFIED -> Triple(
                match.confirmedProfileId ?: "—",
                colors.warning,
                colors.warningContainer,
            )
            VehicleMatchStatusKind.POSSIBLE_CANDIDATES -> Triple(
                stringResource(R.string.home_badge_candidates),
                colors.warning,
                colors.warningContainer,
            )
            VehicleMatchStatusKind.CATALOG_LOADING,
            VehicleMatchStatusKind.PENDING_IDENTITY,
            -> Triple(
                stringResource(R.string.home_badge_pending),
                colors.info,
                colors.infoContainer,
            )
            VehicleMatchStatusKind.UNMATCHED,
            VehicleMatchStatusKind.NONE,
            -> Triple(
                stringResource(R.string.home_badge_unmatched),
                colors.text2,
                colors.surface2,
            )
        }

        val androidVer = buildString {
            val ver = DeviceSessionPresentationMapper.formatValueOrDash(snap?.androidVersion ?: info.androidVersion)
            val sdk = snap?.sdk?.toString()
                ?: DeviceSessionPresentationMapper.formatValueOrDash(info.sdk).takeIf { it != "—" }
            append(ver)
            if (sdk != null) append(" · SDK ").append(sdk)
        }
        val cpuCores = snap?.presentCores?.let { stringResource(R.string.home_cores_fmt, it) } ?: "—"
        val connectTime = uiState.connectDurationMillis?.let { "$it ms" } ?: "—"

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
                        text = statusLabel,
                        fontSize = 11.5.sp,
                        color = colors.text3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = vehicleTitle,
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
                        .background(badgeBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = badgeText,
                        color = badgeFg,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (match.kind == VehicleMatchStatusKind.POSSIBLE_CANDIDATES) {
                val candidateSummary = match.candidates.take(2).joinToString(" / ") { "${it.profileId} ${it.profileTitle}" }
                if (candidateSummary.isNotBlank()) {
                    Text(
                        text = candidateSummary,
                        fontSize = 12.sp,
                        color = colors.warning,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HalcyonPillButton(
                        text = stringResource(R.string.home_action_choose_profile),
                        onClick = { onOpenVehicleLibrary("") },
                        primary = true,
                        modifier = Modifier.weight(1.35f),
                    )
                    HalcyonPillButton(
                        text = stringResource(R.string.action_disconnect),
                        onClick = onDisconnectClick,
                        danger = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HalcyonPillButton(
                        text = stringResource(R.string.device_console_enter_center),
                        onClick = onVehicleCenterClick,
                        primary = true,
                        modifier = Modifier.weight(1.35f),
                    )
                    if (match.isConfirmedMatch && !match.confirmedProfileId.isNullOrBlank()) {
                        HalcyonPillButton(
                            text = stringResource(R.string.home_action_view_profile),
                            onClick = { onOpenVehicleLibrary(match.confirmedProfileId) },
                            primary = false,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        HalcyonPillButton(
                            text = stringResource(R.string.action_disconnect),
                            onClick = onDisconnectClick,
                            danger = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = colors.border)

        val readNote = when (read.kind) {
            VehicleReadStatusKind.IDLE -> stringResource(R.string.device_read_status_idle)
            VehicleReadStatusKind.REFRESHING -> {
                val prev = read.lastSuccessfulAtMillis?.let(::formatHomeReadClockUs)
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
                val prev = read.lastSuccessfulAtMillis?.let(::formatHomeReadClockUs)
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
            val noteBg = when (read.kind) {
                VehicleReadStatusKind.FAILED -> colors.dangerContainer
                VehicleReadStatusKind.READY_PARTIAL,
                VehicleReadStatusKind.READY_NO_VALID_FIELDS,
                -> colors.warningContainer
                else -> colors.surface2
            }
            val noteFg = when (read.kind) {
                VehicleReadStatusKind.FAILED -> colors.danger
                VehicleReadStatusKind.READY_PARTIAL,
                VehicleReadStatusKind.READY_NO_VALID_FIELDS,
                -> colors.warning
                else -> colors.text2
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(noteBg)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("home_read_status_notice"),
            ) {
                Text(
                    text = readNote,
                    color = noteFg,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 16.sp,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeroMetricItem(
                label = stringResource(R.string.home_metric_android),
                value = androidVer,
                modifier = Modifier.weight(1.2f).testTag("home_metric_android"),
            )
            HeroMetricItem(
                label = stringResource(R.string.home_metric_cpu_cores),
                value = cpuCores,
                modifier = Modifier.weight(0.75f).testTag("home_metric_cpu_cores"),
            )
            HeroMetricItem(
                label = stringResource(R.string.home_metric_handshake),
                value = connectTime,
                modifier = Modifier.weight(0.85f).testTag("home_metric_handshake"),
            )
        }
    }
}

private fun formatHomeReadClockUs(millis: Long): String {
    if (millis <= 0L) return "--:--:--"
    return SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(millis))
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
                    title = stringResource(R.string.action_performance),
                    subtitle = stringResource(R.string.home_tile_perf_sub),
                    icon = AppIcons.Performance,
                    accent = true,
                    onClick = onPerformanceClick,
                    modifier = Modifier.weight(1f),
                )
                HalcyonEditorialTile(
                    title = stringResource(R.string.action_apps),
                    subtitle = stringResource(R.string.home_tile_apps_sub),
                    icon = MiuixIcons.GridView,
                    accent = true,
                    onClick = onAppsClick,
                    modifier = Modifier.weight(1f),
                )
                HalcyonEditorialTile(
                    title = stringResource(R.string.home_tile_fullscreen_title),
                    subtitle = stringResource(R.string.home_tile_fullscreen_sub),
                    icon = AppIcons.CarLibrary,
                    onClick = onFullscreenClick,
                    modifier = Modifier.weight(1f),
                )
                HalcyonEditorialTile(
                    title = stringResource(R.string.nav_shell),
                    subtitle = stringResource(R.string.home_tile_shell_sub),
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
                        title = stringResource(R.string.action_performance),
                        subtitle = stringResource(R.string.home_tile_perf_sub),
                        icon = AppIcons.Performance,
                        accent = true,
                        onClick = onPerformanceClick,
                        modifier = Modifier.weight(1f),
                    )
                    HalcyonEditorialTile(
                        title = stringResource(R.string.action_apps),
                        subtitle = stringResource(R.string.home_tile_apps_sub),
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
                        title = stringResource(R.string.home_tile_fullscreen_title),
                        subtitle = stringResource(R.string.home_tile_fullscreen_sub),
                        icon = AppIcons.CarLibrary,
                        onClick = onFullscreenClick,
                        modifier = Modifier.weight(1f),
                    )
                    HalcyonEditorialTile(
                        title = stringResource(R.string.nav_shell),
                        subtitle = stringResource(R.string.home_tile_shell_sub),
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
                title = stringResource(R.string.home_usb_card_title),
                description = stringResource(R.string.home_usb_card_desc),
                trailing = {
                    IconButton(
                        onClick = onRefreshClick,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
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
                        text = stringResource(R.string.home_usb_empty_hint),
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
            .padding(horizontal = 12.dp, vertical = 8.dp),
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
                title = stringResource(R.string.home_wireless_card_title),
                description = stringResource(R.string.home_wireless_card_desc),
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = onPairingClick,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.Wifi,
                                contentDescription = stringResource(R.string.action_wireless_pairing),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = onDiscoveryClick,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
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
            .defaultMinSize(minHeight = 48.dp)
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
