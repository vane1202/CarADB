package com.sky22333.skyadb.ui.vehicle.center

import android.content.ClipData
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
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
import com.sky22333.skyadb.ui.components.CarAdbCard
import com.sky22333.skyadb.ui.components.CarAdbRiskBadge
import com.sky22333.skyadb.ui.components.EmptyState
import com.sky22333.skyadb.ui.components.FlatButton
import com.sky22333.skyadb.ui.components.FlatTabRow
import com.sky22333.skyadb.ui.components.HalcyonCompactTopBar
import com.sky22333.skyadb.ui.components.HalcyonFilterChip
import com.sky22333.skyadb.ui.components.HalcyonHeroIconButton
import com.sky22333.skyadb.ui.components.HalcyonPillButton
import com.sky22333.skyadb.ui.components.HalcyonRecessedPanel
import com.sky22333.skyadb.ui.components.HalcyonStatusPill
import com.sky22333.skyadb.ui.components.PackageAppIcon
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.components.TextField
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import com.sky22333.skyadb.vehicle.center.AnimationScaleSnapshot
import com.sky22333.skyadb.vehicle.center.AnimationTransactionEngine
import com.sky22333.skyadb.vehicle.center.ClassifiedVehicleApp
import com.sky22333.skyadb.vehicle.center.DisplayPolicyDiagnostics
import com.sky22333.skyadb.vehicle.center.ExtendedHardwareDiagnostics
import com.sky22333.skyadb.vehicle.center.FirmwareCapabilityProbe
import com.sky22333.skyadb.vehicle.center.LargeFileEntry
import com.sky22333.skyadb.vehicle.center.LauncherDisplayDiagnostics
import com.sky22333.skyadb.vehicle.center.ParsedPolicyControl
import com.sky22333.skyadb.vehicle.center.PermissionHelperStatus
import com.sky22333.skyadb.vehicle.center.PermissionPosture
import com.sky22333.skyadb.vehicle.center.PolicyControlEngine
import com.sky22333.skyadb.vehicle.center.PolicyKeyPresence
import com.sky22333.skyadb.vehicle.center.VehicleAppFilter
import com.sky22333.skyadb.vehicle.center.VehicleAppProtection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as TopAppBar
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.SwitchDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun VehicleCenterScreen(
    bottomPadding: Dp = 0.dp,
    initialTab: Int = 0,
    onBackClick: () -> Unit,
    onGoConnectClick: () -> Unit = {},
    onOpenVehicleLibrary: (String) -> Unit = {},
    viewModel: VehicleCenterViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(initialTab) {
        if (initialTab in 0..2) {
            viewModel.selectTab(initialTab)
        }
    }

    VehicleCenterContent(
        bottomPadding = bottomPadding,
        uiState = uiState,
        onBackClick = onBackClick,
        onGoConnectClick = onGoConnectClick,
        onRefresh = viewModel::refresh,
        onSelectTab = viewModel::selectTab,
        onSelectAppFilter = viewModel::setAppFilter,
        onAppQueryChange = viewModel::setAppQuery,
        onLaunchHelper = viewModel::launchVerifiedHelper,
        onOpenVehicleLibrary = onOpenVehicleLibrary,
        onToggleControlledMode = viewModel::toggleControlledWriteMode,
        onToggleParked = viewModel::toggleParkedConfirmed,
        onPreviewNavigationPolicy = viewModel::previewNavigationPolicy,
        onDismissPolicyPreview = viewModel::dismissPolicyPreview,
        onApplyPolicyPreview = viewModel::applyPreviewedPolicy,
        onRollbackPolicy = viewModel::rollbackPolicy,
        onConfirmPolicyVisualVerified = viewModel::confirmPolicyVisualVerified,
        onApplyAnimationPreset = viewModel::applyAnimationPreset,
        onRollbackAnimation = viewModel::rollbackAnimationPreset,
        onSetFullscreenPackage = viewModel::setFullscreenPackage,
        onPreviewBatchFullscreen = viewModel::previewBatchNavigationPolicy,
        onBackupPolicy = viewModel::backupCurrentPolicy,
        onScanLargeFiles = viewModel::scanLargeFiles,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VehicleCenterContent(
    bottomPadding: Dp = 0.dp,
    uiState: VehicleCenterUiState,
    onBackClick: () -> Unit,
    onGoConnectClick: () -> Unit = {},
    onRefresh: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onSelectAppFilter: (VehicleAppFilter) -> Unit,
    onAppQueryChange: (String) -> Unit,
    onLaunchHelper: (String) -> Unit,
    onOpenVehicleLibrary: (String) -> Unit,
    onToggleControlledMode: () -> Unit = {},
    onToggleParked: () -> Unit = {},
    onPreviewNavigationPolicy: (ClassifiedVehicleApp) -> Unit = {},
    onDismissPolicyPreview: () -> Unit = {},
    onApplyPolicyPreview: () -> Unit = {},
    onRollbackPolicy: () -> Unit = {},
    onConfirmPolicyVisualVerified: () -> Unit = {},
    onApplyAnimationPreset: (String) -> Unit = {},
    onRollbackAnimation: () -> Unit = {},
    onSetFullscreenPackage: (String, Boolean) -> Unit = { _, _ -> },
    onPreviewBatchFullscreen: () -> Unit = {},
    onBackupPolicy: () -> Unit = {},
    onScanLargeFiles: () -> Unit = {},
) {
    val colors = CarAdbTheme.colors
    val headerSubtitle = if (uiState.connected) {
        val probe = uiState.snapshot?.probe
        listOfNotNull(
            uiState.deviceName.takeIf { it.isNotBlank() },
            probe?.matchedProfileTitle ?: probe?.model,
        ).distinct().joinToString(" · ").takeIf { it.isNotBlank() }
    } else {
        null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .testTag("vc_screen_root"),
    ) {
        HalcyonCompactTopBar(
            title = stringResource(R.string.vc_title),
            subtitle = headerSubtitle,
            onBackClick = onBackClick,
            status = {
                HalcyonStatusPill(
                    text = stringResource(if (uiState.connected) R.string.vc_status_online else R.string.vc_status_offline),
                    foregroundColor = if (uiState.connected) Color(0xFF4AE8BC) else colors.onHeroSecondary,
                    backgroundColor = if (uiState.connected) Color(0x2A00C896) else Color(0x249FB0C4),
                )
            },
            actions = {
                HalcyonHeroIconButton(
                    onClick = onRefresh,
                    enabled = uiState.connected && !uiState.loading && !uiState.writing,
                ) {
                    if (uiState.loading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = MiuixIcons.Refresh,
                            contentDescription = stringResource(R.string.vc_refresh),
                            tint = colors.onHero.copy(alpha = if (uiState.connected) 1f else 0.4f),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            },
        )

        if (!uiState.connected) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val isShortHeight = maxHeight < 300.dp
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            horizontal = AppDimens.ScreenPadding,
                            vertical = if (isShortHeight) 8.dp else AppDimens.ScreenPadding,
                        ),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (isShortHeight) {
                        CarAdbCard(modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
                            EmptyState(
                                title = stringResource(R.string.vc_disconnected_title),
                                message = stringResource(R.string.vc_disconnected_desc),
                                actionLabel = stringResource(R.string.halcyon_go_connect),
                                onAction = onGoConnectClick,
                                actionTestTag = "vc_offline_go_connect",
                                compact = true,
                            )
                        }
                    } else {
                        HalcyonRecessedPanel(
                            title = stringResource(R.string.vc_title),
                            meta = stringResource(R.string.vc_status_offline),
                            modifier = Modifier.widthIn(max = 520.dp),
                        ) {
                            CarAdbCard {
                                EmptyState(
                                    title = stringResource(R.string.vc_disconnected_title),
                                    message = stringResource(R.string.vc_disconnected_desc),
                                    actionLabel = stringResource(R.string.halcyon_go_connect),
                                    onAction = onGoConnectClick,
                                    actionTestTag = "vc_offline_go_connect",
                                )
                            }
                        }
                    }
                }
            }
            return@Column
        }

        val tabs = listOf(
            stringResource(R.string.vc_tab_overview),
            stringResource(R.string.vc_tab_fullscreen),
            stringResource(R.string.vc_tab_apps),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .padding(horizontal = AppDimens.ScreenPadding, vertical = 8.dp),
        ) {
            FlatTabRow(
                tabs = tabs,
                selectedTabIndex = uiState.selectedTab,
                onTabSelected = onSelectTab,
                modifier = Modifier.fillMaxWidth().testTag("vc_tabs"),
            )
        }
        HorizontalDivider(color = colors.border, thickness = 1.dp)

        val snapshot = uiState.snapshot
        val showFullscreenFooter = snapshot != null && uiState.selectedTab == 1
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 840.dp
            val contentHPad = if (isWide) 20.dp else 12.dp
            if (isWide && snapshot != null && uiState.selectedTab == 1) {
                val optionalApps = snapshot.classifiedApps.filter { it.protection == VehicleAppProtection.KNOWN_OPTIONAL }
                val protectedApps = snapshot.classifiedApps.filter { it.protection != VehicleAppProtection.KNOWN_OPTIONAL }
                val operableSet = optionalApps.map { it.packageName }.toSet()
                val allPolicyPackages = PolicyControlEngine.extractAllPackages(snapshot.policySnapshot.parsed)
                val unlistedPackages = (allPolicyPackages - operableSet).sorted()

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = contentHPad, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    LazyColumn(
                        modifier = Modifier.weight(0.56f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!uiState.errorMessage.isNullOrBlank()) {
                            item {
                                Text(
                                    text = uiState.errorMessage,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.error,
                                )
                            }
                        }
                        if (!uiState.actionMessage.isNullOrBlank()) {
                            item {
                                Text(
                                    text = uiState.actionMessage,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = colors.accentText,
                                )
                            }
                        }
                        item {
                            HalcyonRecessedPanel(title = stringResource(R.string.vc_group_fullscreen_apps)) {
                                OperableFullscreenAppsCard(
                                    optionalApps = optionalApps,
                                    activePackages = uiState.activeFullscreenPackages,
                                    selectedPackages = uiState.selectedFullscreenPackages,
                                    onSetFullscreenPackage = onSetFullscreenPackage,
                                )
                                if (protectedApps.isNotEmpty()) {
                                    ProtectedCoreAppsCard(protectedApps = protectedApps)
                                }
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(0.44f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            HalcyonRecessedPanel(title = stringResource(R.string.vc_group_policy_status)) {
                                FullscreenStatsRow(
                                    selectedCount = uiState.selectedFullscreenPackages.size,
                                    optionalCount = optionalApps.size,
                                    protectedCount = protectedApps.size,
                                )
                                PolicySummaryCard(
                                    uiState = uiState,
                                    onBackupPolicy = onBackupPolicy,
                                    onConfirmPolicyVisualVerified = onConfirmPolicyVisualVerified,
                                )
                                if (unlistedPackages.isNotEmpty() || snapshot.policySnapshot.parsed is ParsedPolicyControl.Unparseable) {
                                    UnlistedPolicyPackagesCard(
                                        unlistedPackages = unlistedPackages,
                                        parsed = snapshot.policySnapshot.parsed,
                                    )
                                }
                                SoftwareManagerPlanCard()
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = contentHPad,
                        top = 12.dp,
                        end = contentHPad,
                        bottom = AppDimens.ScreenPadding + if (showFullscreenFooter) 12.dp else bottomPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!uiState.errorMessage.isNullOrBlank()) {
                        item {
                            Text(
                                text = uiState.errorMessage,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.error,
                            )
                        }
                    }
                    if (!uiState.actionMessage.isNullOrBlank()) {
                        item {
                            Text(
                                text = uiState.actionMessage,
                                style = MiuixTheme.textStyles.footnote1,
                                color = colors.accentText,
                            )
                        }
                    }

                    if (snapshot == null) {
                        item {
                            CarAdbCard {
                                Text(
                                    text = stringResource(R.string.vc_probing),
                                    style = MiuixTheme.textStyles.body2,
                                    color = colors.text2,
                                )
                            }
                        }
                        return@LazyColumn
                    }

                    if (uiState.selectedTab == 0) {
                        if (isWide) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        HalcyonRecessedPanel(title = stringResource(R.string.vc_group_device_hardware)) {
                                            FirmwareProbeCard(probe = snapshot.probe, onOpenVehicleLibrary = onOpenVehicleLibrary)
                                            ExtendedHardwareCard(
                                                hardware = snapshot.extendedHardware,
                                                largeFiles = uiState.largeFiles,
                                                scanning = uiState.scanningLargeFiles,
                                                onScanLargeFiles = onScanLargeFiles,
                                            )
                                        }
                                        HalcyonRecessedPanel(title = stringResource(R.string.vc_group_permissions)) {
                                            PermissionPostureCard(posture = snapshot.permissionPosture)
                                            PermissionHelpersCard(helpers = snapshot.permissionHelpers, onLaunchHelper = onLaunchHelper)
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        HalcyonRecessedPanel(title = stringResource(R.string.vc_group_display_system)) {
                                            DisplayDiagnosticsCard(diagnostics = snapshot.displayDiagnostics)
                                            AnimationOptimizationCard(
                                                uiState = uiState,
                                                animation = snapshot.animationSnapshot,
                                                onToggleControlledMode = onToggleControlledMode,
                                                onToggleParked = onToggleParked,
                                                onApplyAnimationPreset = onApplyAnimationPreset,
                                                onRollbackAnimation = onRollbackAnimation,
                                            )
                                            LauncherDisplayDiagnosticsCard(diagnostics = snapshot.launcherDiagnostics)
                                        }
                                    }
                                }
                            }
                        } else {
                            item {
                                HalcyonRecessedPanel(title = stringResource(R.string.vc_group_device_hardware)) {
                                    FirmwareProbeCard(
                                        probe = snapshot.probe,
                                        onOpenVehicleLibrary = onOpenVehicleLibrary,
                                    )
                                    ExtendedHardwareCard(
                                        hardware = snapshot.extendedHardware,
                                        largeFiles = uiState.largeFiles,
                                        scanning = uiState.scanningLargeFiles,
                                        onScanLargeFiles = onScanLargeFiles,
                                    )
                                }
                            }
                            item {
                                HalcyonRecessedPanel(title = stringResource(R.string.vc_group_display_system)) {
                                    DisplayDiagnosticsCard(diagnostics = snapshot.displayDiagnostics)
                                    AnimationOptimizationCard(
                                        uiState = uiState,
                                        animation = snapshot.animationSnapshot,
                                        onToggleControlledMode = onToggleControlledMode,
                                        onToggleParked = onToggleParked,
                                        onApplyAnimationPreset = onApplyAnimationPreset,
                                        onRollbackAnimation = onRollbackAnimation,
                                    )
                                    LauncherDisplayDiagnosticsCard(diagnostics = snapshot.launcherDiagnostics)
                                }
                            }
                            item {
                                HalcyonRecessedPanel(title = stringResource(R.string.vc_group_permissions)) {
                                    PermissionPostureCard(posture = snapshot.permissionPosture)
                                    PermissionHelpersCard(
                                        helpers = snapshot.permissionHelpers,
                                        onLaunchHelper = onLaunchHelper,
                                    )
                                }
                            }
                        }
                    } else if (uiState.selectedTab == 1) {
                        val optionalApps = snapshot.classifiedApps.filter { it.protection == VehicleAppProtection.KNOWN_OPTIONAL }
                        val protectedApps = snapshot.classifiedApps.filter { it.protection != VehicleAppProtection.KNOWN_OPTIONAL }
                        val operableSet = optionalApps.map { it.packageName }.toSet()
                        val allPolicyPackages = PolicyControlEngine.extractAllPackages(snapshot.policySnapshot.parsed)
                        val unlistedPackages = (allPolicyPackages - operableSet).sorted()

                        item {
                            HalcyonRecessedPanel(title = stringResource(R.string.vc_group_policy_status)) {
                                PolicySummaryCard(
                                    uiState = uiState,
                                    onBackupPolicy = onBackupPolicy,
                                    onConfirmPolicyVisualVerified = onConfirmPolicyVisualVerified,
                                )
                                if (unlistedPackages.isNotEmpty() || snapshot.policySnapshot.parsed is ParsedPolicyControl.Unparseable) {
                                    UnlistedPolicyPackagesCard(
                                        unlistedPackages = unlistedPackages,
                                        parsed = snapshot.policySnapshot.parsed,
                                    )
                                }
                                FullscreenStatsRow(
                                    selectedCount = uiState.selectedFullscreenPackages.size,
                                    optionalCount = optionalApps.size,
                                    protectedCount = protectedApps.size,
                                )
                            }
                        }

                        item {
                            HalcyonRecessedPanel(title = stringResource(R.string.vc_group_fullscreen_apps)) {
                                OperableFullscreenAppsCard(
                                    optionalApps = optionalApps,
                                    activePackages = uiState.activeFullscreenPackages,
                                    selectedPackages = uiState.selectedFullscreenPackages,
                                    onSetFullscreenPackage = onSetFullscreenPackage,
                                )
                                if (protectedApps.isNotEmpty()) {
                                    ProtectedCoreAppsCard(protectedApps = protectedApps)
                                }
                                SoftwareManagerPlanCard()
                            }
                        }
                    } else {
                        item {
                            HalcyonRecessedPanel(title = stringResource(R.string.vc_tab_apps)) {
                                CarAdbCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextField(
                                            value = uiState.appQuery,
                                            onValueChange = onAppQueryChange,
                                            label = stringResource(R.string.vc_app_search_hint),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            FilterChip(
                                                label = stringResource(R.string.vc_filter_all),
                                                selected = uiState.appFilter == VehicleAppFilter.ALL,
                                                onClick = { onSelectAppFilter(VehicleAppFilter.ALL) },
                                            )
                                            FilterChip(
                                                label = stringResource(R.string.vc_filter_protected),
                                                selected = uiState.appFilter == VehicleAppFilter.PROTECTED_CORE,
                                                onClick = { onSelectAppFilter(VehicleAppFilter.PROTECTED_CORE) },
                                            )
                                            FilterChip(
                                                label = stringResource(R.string.vc_filter_optional),
                                                selected = uiState.appFilter == VehicleAppFilter.KNOWN_OPTIONAL,
                                                onClick = { onSelectAppFilter(VehicleAppFilter.KNOWN_OPTIONAL) },
                                            )
                                            FilterChip(
                                                label = stringResource(R.string.vc_filter_unknown),
                                                selected = uiState.appFilter == VehicleAppFilter.UNKNOWN_PROTECTED,
                                                onClick = { onSelectAppFilter(VehicleAppFilter.UNKNOWN_PROTECTED) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        items(items = uiState.filteredApps, key = { it.packageName }) { app ->
                            ClassifiedAppCard(
                                app = app,
                                canPreviewFullscreen = uiState.controlledWriteMode &&
                                    uiState.parkedConfirmed &&
                                    app.protection == VehicleAppProtection.KNOWN_OPTIONAL,
                                onPreviewFullscreen = { onPreviewNavigationPolicy(app) },
                            )
                        }
                    }
                }
            }
        }

        if (showFullscreenFooter) {
            FullscreenBottomActionBar(
                bottomPadding = bottomPadding,
                canRollback = uiState.appliedPolicyOriginal != null && !uiState.writing,
                canPreview = !uiState.writing && (
                    uiState.selectedFullscreenPackages != uiState.activeFullscreenPackages ||
                        uiState.selectedFullscreenPackages.isNotEmpty()
                    ),
                onRollbackPolicy = onRollbackPolicy,
                onPreviewClick = onPreviewBatchFullscreen,
            )
        }
    }

    uiState.policyPreview?.let { preview ->
        PolicyConfirmDialog(
            preview = preview,
            controlledWriteMode = uiState.controlledWriteMode,
            parkedConfirmed = uiState.parkedConfirmed,
            writing = uiState.writing,
            hasBackup = uiState.policyBackupSnapshot != null || uiState.snapshot?.policySnapshot != null,
            onToggleControlledMode = onToggleControlledMode,
            onToggleParked = onToggleParked,
            onConfirmWrite = onApplyPolicyPreview,
            onDismiss = onDismissPolicyPreview,
        )
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    HalcyonFilterChip(label = label, selected = selected, onClick = onClick)
}

@Composable
private fun FirmwareProbeCard(
    probe: FirmwareCapabilityProbe,
    onOpenVehicleLibrary: (String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(title = stringResource(R.string.vc_probe_title))
            Text(
                text = "${probe.manufacturer ?: "--"} / ${probe.model ?: "--"} (${probe.device ?: "--"})",
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "Android ${probe.androidRelease ?: "--"} · SDK ${probe.sdk ?: "--"} · Users ${probe.userCount ?: "--"}",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            probe.matchedProfileId?.let { profileId ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.vc_matched_profile, probe.matchedProfileTitle ?: profileId),
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.primary,
                    )
                    FlatButton(onClick = { onOpenVehicleLibrary(profileId) }, primary = true) {
                        Text(stringResource(R.string.vc_open_profile))
                    }
                }
            }
            probe.capabilityNotes.forEach { note ->
                Text(
                    text = "• $note",
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
        }
    }
}

@Composable
private fun ExtendedHardwareCard(
    hardware: ExtendedHardwareDiagnostics,
    largeFiles: List<LargeFileEntry>,
    scanning: Boolean,
    onScanLargeFiles: () -> Unit,
) {
    val timeText = formatDiagTime(hardware.sampledAtMillis)
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(title = stringResource(R.string.vc_hw_title))
            Text(
                text = "在线核心：${hardware.onlineCores ?: "不支持"} · CPU0 频率：${hardware.cpu0FreqKhz?.let { "${it / 1000} MHz" } ?: "不支持/权限不足"}",
                style = MiuixTheme.textStyles.footnote1,
            )
            Text(
                text = "温度：${hardware.thermalCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "不支持"} · 运行时长：${hardware.uptimeFormatted ?: "未提供"}",
                style = MiuixTheme.textStyles.footnote1,
            )
            Text(
                text = "USB 状态：${hardware.usbSystemState ?: "未提供"} · 外部存储：${hardware.externalStorageLine ?: "未挂载/未提供"}",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            FlatButton(onClick = onScanLargeFiles, enabled = !scanning) {
                Text(if (scanning) "正在扫描大文件…" else "按需扫描 /sdcard 大文件 (>50MB)")
            }
            largeFiles.forEach { file ->
                Text(
                    text = "• ${file.sizeLabel}  ${file.path}",
                    style = MiuixTheme.textStyles.footnote1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = stringResource(R.string.vc_sampled_at, timeText),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun DisplayDiagnosticsCard(diagnostics: DisplayPolicyDiagnostics) {
    val timeText = formatDiagTime(diagnostics.sampledAtMillis)
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(title = stringResource(R.string.vc_display_title))
            Text(
                text = "window=${diagnostics.windowAnimationScale ?: "--"} · transition=${diagnostics.transitionAnimationScale ?: "--"} · animator=${diagnostics.animatorDurationScale ?: "--"}",
                style = MiuixTheme.textStyles.footnote1,
            )
            Text(
                text = "policy_control=${diagnostics.policyControl ?: "未设置 (null)"}",
                style = MiuixTheme.textStyles.body2,
            )
            Text(
                text = "分辨率：物理 ${diagnostics.physicalSize ?: "--"} / 覆盖 ${diagnostics.overrideSize ?: "无"} · DPI：物理 ${diagnostics.physicalDensity ?: "--"} / 覆盖 ${diagnostics.overrideDensity ?: "无"}",
                style = MiuixTheme.textStyles.footnote1,
            )
            diagnostics.warnings.forEach { warn ->
                Text(
                    text = warn,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            Text(
                text = stringResource(R.string.vc_sampled_at, timeText),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun LauncherDisplayDiagnosticsCard(diagnostics: LauncherDisplayDiagnostics) {
    val timeText = formatDiagTime(diagnostics.sampledAtMillis)
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(title = stringResource(R.string.vc_launcher_title))
            Text(
                text = "当前前台：${diagnostics.foregroundActivity ?: "未提供"}",
                style = MiuixTheme.textStyles.footnote1,
            )
            Text(
                text = "默认 HOME 解析：${diagnostics.resolvedHome ?: "未确认"}",
                style = MiuixTheme.textStyles.body2,
            )
            if (diagnostics.homeCandidates.isNotEmpty()) {
                Text(
                    text = "HOME 候选：${diagnostics.homeCandidates.joinToString("、")}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            val fullscreenState = if (diagnostics.mainWindowFullscreen) "主窗口已全屏" else "主窗口非全屏/未确认"
            val overlayState = if (diagnostics.visualOverlayReviewPending) {
                "存在 ${diagnostics.overlayWindows.size} 个独立悬浮层（视觉无遮挡待核实）"
            } else {
                "未发现独立悬浮层"
            }
            Text(
                text = "窗口状态：${diagnostics.mainWindowSize ?: "--"} · $fullscreenState · $overlayState",
                style = MiuixTheme.textStyles.footnote1,
                color = if (diagnostics.visualOverlayReviewPending) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            diagnostics.overlayWindows.take(6).forEach { win ->
                Text(
                    text = "• [Display ${win.displayId ?: "?"}] ${win.windowName} (${win.packageName ?: "--"}) ${win.frame ?: ""}",
                    style = MiuixTheme.textStyles.footnote1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = stringResource(R.string.vc_sampled_at, timeText),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun PermissionPostureCard(posture: PermissionPosture) {
    val timeText = formatDiagTime(posture.sampledAtMillis)
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(
                title = stringResource(R.string.vc_posture_title),
                description = stringResource(R.string.vc_posture_hint),
            )
            Text(
                text = "Shell 身份：${posture.shellIdentity ?: "未提供"}",
                style = MiuixTheme.textStyles.footnote1,
            )
            Text(
                text = "ro.debuggable=${posture.debuggable ?: "--"} · ro.adb.secure=${posture.adbSecure ?: "--"} · SELinux=${posture.selinuxMode ?: "--"}",
                style = MiuixTheme.textStyles.footnote1,
            )
            val suState = when (posture.suBinaryPresent) {
                true -> "存在 su 二进制（仅只读观察，不自动调用）"
                false -> "未检测到 su 二进制"
                null -> "未确认"
            }
            Text(
                text = "build=${posture.buildType ?: "--"} (${posture.buildTags ?: "--"}) · $suState",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = stringResource(R.string.vc_sampled_at, timeText),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun PermissionHelpersCard(
    helpers: List<PermissionHelperStatus>,
    onLaunchHelper: (String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(
                title = stringResource(R.string.vc_helpers_title),
                description = stringResource(R.string.vc_helpers_hint),
            )
            helpers.forEach { helper ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = helper.displayName,
                                style = MiuixTheme.textStyles.body2,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "${helper.packageName} · v${helper.versionName ?: "--"}",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (helper.verifiedForManualEntry) {
                            FlatButton(onClick = { onLaunchHelper(helper.packageName) }, primary = true) {
                                Text(stringResource(R.string.vc_open_helper))
                            }
                        }
                    }
                    Text(
                        text = helper.statusNote,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

@Composable
private fun PolicySummaryCard(
    uiState: VehicleCenterUiState,
    onBackupPolicy: () -> Unit,
    onConfirmPolicyVisualVerified: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val policySnap = uiState.snapshot?.policySnapshot ?: return
    val rawText = policySnap.rawValue
    var rawExpanded by remember { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val presenceLabel = when (policySnap.keyPresence) {
        PolicyKeyPresence.PRESENT -> "键存在"
        PolicyKeyPresence.MISSING -> "原键缺失"
        PolicyKeyPresence.UNKNOWN -> "读取受限/未知"
    }
    val visualStatusLabel = when {
        uiState.policyRestored -> "已恢复原值"
        uiState.policyVerification == null -> "未写入"
        uiState.policyVerification.visualConfirmed -> "实车验证通过"
        uiState.policyVerification.writeSuccess -> "待实车视觉验证"
        else -> "写入未生效"
    }

    CarAdbCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "当前全屏策略（policy_control）",
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                CarAdbRiskBadge(level = CommandRisk.R2)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusPill(label = "读取：$presenceLabel", fg = colors.info, bg = colors.infoContainer)
                StatusPill(
                    label = "验证：$visualStatusLabel",
                    fg = if (uiState.policyVerification?.visualConfirmed == true) colors.success else colors.warning,
                    bg = if (uiState.policyVerification?.visualConfirmed == true) colors.successContainer else colors.warningContainer,
                )
            }

            // Collapsible raw policy_control string
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppDimens.ControlRadius))
                    .background(colors.surface2)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (rawText.isNullOrBlank()) {
                            "原始策略：未设置 (null)"
                        } else {
                            "原始策略字符串（已折叠，共 ${rawText.length} 字符）"
                        },
                        style = MiuixTheme.textStyles.footnote1,
                        color = colors.text2,
                        modifier = Modifier.weight(1f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!rawText.isNullOrBlank()) {
                            FlatButton(onClick = { rawExpanded = !rawExpanded }) {
                                Text(if (rawExpanded) "收起" else "展开")
                            }
                        }
                        FlatButton(
                            onClick = {
                                val textToCopy = rawText ?: "null"
                                scope.launch {
                                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("policy_control", textToCopy)))
                                    Toast.makeText(context, "已复制 policy_control 原始值", Toast.LENGTH_SHORT).show()
                                }
                            },
                        ) {
                            Text("复制")
                        }
                    }
                }
                if (rawExpanded && !rawText.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.code)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = rawText,
                            color = colors.codeText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            // Backup & Verification actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (uiState.policyBackupSnapshot != null) {
                        "已保留快照备份（${formatDiagTime(uiState.policyBackupSnapshot.capturedAtMillis)}）"
                    } else {
                        "写入前将自动备份原值，也可手动立即备份"
                    },
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.text2,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                FlatButton(onClick = onBackupPolicy) {
                    Text("备份当前策略")
                }
            }

            uiState.policyVerification?.let { ver ->
                Text(
                    text = "回读校验：${if (ver.readbackMatched) "一致" else "不一致"} · ${ver.summary}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = if (ver.readbackMatched) colors.accentText else colors.danger,
                )
                if (ver.writeSuccess && !ver.visualConfirmed) {
                    FlatButton(onClick = onConfirmPolicyVisualVerified, primary = true) {
                        Text("确认实车视觉生效")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(label: String, fg: androidx.compose.ui.graphics.Color, bg: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(AppDimens.PillRadius))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            color = fg,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun UnlistedPolicyPackagesCard(
    unlistedPackages: List<String>,
    parsed: ParsedPolicyControl,
) {
    val colors = CarAdbTheme.colors
    CarAdbCard(borderColor = colors.warning.copy(alpha = 0.45f)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(
                title = "系统策略只读保留项",
                description = "以下策略或包名不在本页可操作第三方应用列表中，预览与写入时将只读保留，绝不静默忽略或覆盖。",
            )
            if (parsed is ParsedPolicyControl.Unparseable) {
                Text(
                    text = "• 当前策略不可安全解析：${parsed.reason}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.danger,
                )
            }
            unlistedPackages.forEach { pkg ->
                Text(
                    text = "• $pkg（系统策略中已存在，只读保留）",
                    style = MiuixTheme.textStyles.footnote1,
                    fontFamily = FontFamily.Monospace,
                    color = colors.text2,
                )
            }
        }
    }
}

@Composable
private fun FullscreenStatsRow(
    selectedCount: Int,
    optionalCount: Int,
    protectedCount: Int,
) {
    val colors = CarAdbTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusPill(label = "已选 $selectedCount", fg = colors.accentText, bg = colors.accentContainer)
        StatusPill(label = "第三方应用 $optionalCount", fg = colors.text, bg = colors.surface2)
        StatusPill(label = "已排除原厂 $protectedCount", fg = colors.text2, bg = colors.surface2)
    }
}

@Composable
private fun OperableFullscreenAppsCard(
    optionalApps: List<ClassifiedVehicleApp>,
    activePackages: Set<String>,
    selectedPackages: Set<String>,
    onSetFullscreenPackage: (String, Boolean) -> Unit,
) {
    val colors = CarAdbTheme.colors
    CarAdbCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(
                title = "第三方应用全屏开关",
                description = "区分当前系统已生效策略与用户待提交变更，禁止全应用通配沉浸。",
            )
            if (optionalApps.isEmpty()) {
                Text(
                    text = "当前未检测到已知可操作第三方应用。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.text2,
                )
            } else {
                optionalApps.forEachIndexed { index, app ->
                    if (index > 0) HorizontalDivider(color = colors.border, thickness = 1.dp)
                    val isActive = app.packageName in activePackages
                    val isSelected = app.packageName in selectedPackages
                    val displayTitle = app.appName.takeIf { it.isNotBlank() && it != app.packageName }
                        ?: "未知名称应用"
                    val stateLabel = when {
                        isActive && isSelected -> "已生效" to colors.accentText
                        !isActive && isSelected -> "待启用" to colors.info
                        isActive && !isSelected -> "待移除" to colors.warning
                        else -> null
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PackageAppIcon(
                            packageName = app.packageName,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surface2),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = displayTitle,
                                    style = MiuixTheme.textStyles.body2,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                stateLabel?.let { (label, fg) ->
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = fg,
                                    )
                                }
                            }
                            Text(
                                text = app.packageName,
                                style = MiuixTheme.textStyles.footnote1,
                                fontFamily = FontFamily.Monospace,
                                color = colors.text2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Switch(
                            checked = isSelected,
                            onCheckedChange = { checked -> onSetFullscreenPackage(app.packageName, checked) },
                            colors = SwitchDefaults.switchColors(
                                checkedThumbColor = colors.onAccent,
                                checkedTrackColor = colors.accent,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtectedCoreAppsCard(protectedApps: List<ClassifiedVehicleApp>) {
    val colors = CarAdbTheme.colors
    CarAdbCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(
                title = "原厂受保护应用（禁止修改）",
                description = "涉及倒车影像、空调、仪表及未知系统组件，已强制锁定只读。",
            )
            protectedApps.take(12).forEachIndexed { index, app ->
                if (index > 0) HorizontalDivider(color = colors.border, thickness = 1.dp)
                val displayTitle = app.appName.takeIf { it.isNotBlank() && it != app.packageName }
                    ?: "系统或未命名组件"
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PackageAppIcon(
                        packageName = app.packageName,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surface2),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = displayTitle,
                            style = MiuixTheme.textStyles.body2,
                            color = colors.text2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = app.packageName,
                            style = MiuixTheme.textStyles.footnote1,
                            fontFamily = FontFamily.Monospace,
                            color = colors.text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    StatusPill(label = "原厂保护", fg = colors.warning, bg = colors.warningContainer)
                }
            }
        }
    }
}

@Composable
private fun SoftwareManagerPlanCard() {
    val colors = CarAdbTheme.colors
    var showPlanDialog by remember { mutableStateOf(false) }
    CarAdbCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showPlanDialog = true },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "软件管家公签版技术方案",
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "预留入口 · 实车未完成验证前禁止自动安装或绕过签名机制",
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.text2,
                )
            }
            StatusPill(label = "待验证", fg = colors.warning, bg = colors.warningContainer)
        }
    }

    WindowDialog(
        show = showPlanDialog,
        onDismissRequest = { showPlanDialog = false },
        title = "软件管家公签版技术方案（待验证）",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "1. 当前处于技术方案预留阶段，尚未在 H6 CA-0001 及目标车机完成实车验证。\n" +
                    "2. 严格遵守安全边界：不自动下发安装包、不绕过厂商系统签名与白名单校验。\n" +
                    "3. 后续实测通过并归档后，再开放受控验证入口。",
                style = MiuixTheme.textStyles.body2,
            )
            FlatButton(onClick = { showPlanDialog = false }, primary = true, modifier = Modifier.fillMaxWidth()) {
                Text("我知道了")
            }
        }
    }
}

@Composable
private fun FullscreenBottomActionBar(
    bottomPadding: Dp,
    canRollback: Boolean,
    canPreview: Boolean,
    onRollbackPolicy: () -> Unit,
    onPreviewClick: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface),
    ) {
        HorizontalDivider(color = colors.border, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = AppDimens.ScreenPadding,
                    end = AppDimens.ScreenPadding,
                    top = 10.dp,
                    bottom = 10.dp + bottomPadding,
                ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HalcyonPillButton(
                text = "恢复原值",
                onClick = onRollbackPolicy,
                enabled = canRollback,
                primary = false,
                modifier = Modifier.weight(1f).testTag("vc_fullscreen_rollback_btn"),
            )
            HalcyonPillButton(
                text = "预览并确认",
                onClick = onPreviewClick,
                enabled = canPreview,
                primary = true,
                modifier = Modifier.weight(1.3f).testTag("vc_fullscreen_preview_btn"),
            )
        }
    }
}

@Composable
private fun PolicyConfirmDialog(
    preview: com.sky22333.skyadb.vehicle.center.PolicyWritePreview,
    controlledWriteMode: Boolean,
    parkedConfirmed: Boolean,
    writing: Boolean = false,
    hasBackup: Boolean,
    onToggleControlledMode: () -> Unit,
    onToggleParked: () -> Unit,
    onConfirmWrite: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    WindowDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = "全屏策略预览与安全确认",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CarAdbRiskBadge(level = CommandRisk.R2)
            Text(
                text = if (hasBackup) "备份状态：写入前已就绪（支持一键恢复原值）" else "备份状态：未备份",
                style = MiuixTheme.textStyles.footnote1,
                color = colors.accentText,
            )
            Text(
                text = "写入前原值：${preview.beforeRaw ?: "未设置 (null)"}",
                style = MiuixTheme.textStyles.footnote1,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                text = "写入后目标：${preview.afterRaw ?: "已阻断（${preview.blockReason ?: "不可写入"}）"}",
                style = MiuixTheme.textStyles.footnote1,
                fontFamily = FontFamily.Monospace,
                color = if (preview.canApply) colors.text else colors.danger,
            )
            Text(
                text = preview.disclaimer,
                style = MiuixTheme.textStyles.footnote1,
                color = colors.warning,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface2)
                    .clickable(onClick = onToggleControlledMode)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("启用受控系统写入模式", style = MiuixTheme.textStyles.footnote1, modifier = Modifier.weight(1f))
                Switch(
                    checked = controlledWriteMode,
                    onCheckedChange = { onToggleControlledMode() },
                    colors = SwitchDefaults.switchColors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface2)
                    .clickable(enabled = controlledWriteMode, onClick = onToggleParked)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("确认当前车辆已安全停放", style = MiuixTheme.textStyles.footnote1, modifier = Modifier.weight(1f))
                Switch(
                    checked = parkedConfirmed,
                    onCheckedChange = { if (controlledWriteMode) onToggleParked() },
                    enabled = controlledWriteMode,
                    colors = SwitchDefaults.switchColors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HalcyonPillButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    enabled = !writing,
                    primary = false,
                    modifier = Modifier.weight(1f).testTag("vc_policy_cancel_btn"),
                )
                HalcyonPillButton(
                    text = "确认写入并校验",
                    onClick = onConfirmWrite,
                    enabled = !writing && preview.canApply && controlledWriteMode && parkedConfirmed,
                    primary = true,
                    modifier = Modifier.weight(1.3f).testTag("vc_policy_confirm_write_btn"),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnimationOptimizationCard(
    uiState: VehicleCenterUiState,
    animation: AnimationScaleSnapshot,
    onToggleControlledMode: () -> Unit,
    onToggleParked: () -> Unit,
    onApplyAnimationPreset: (String) -> Unit,
    onRollbackAnimation: () -> Unit,
) {
    CarAdbCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(
                title = "系统优化 · 动画缩放管理",
                description = "已从全屏管理独立拆分；调整窗口/过渡/动画缩放需先确认安全停放。",
            )
            Text(
                text = "当前动画缩放：window=${animation.windowScale ?: "--"} · transition=${animation.transitionScale ?: "--"} · animator=${animation.animatorScale ?: "--"}",
                style = MiuixTheme.textStyles.footnote1,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlatButton(onClick = onToggleControlledMode, primary = uiState.controlledWriteMode) {
                    Text(if (uiState.controlledWriteMode) "已启用受控写入" else "启用受控写入")
                }
                if (uiState.controlledWriteMode) {
                    FlatButton(onClick = onToggleParked, primary = uiState.parkedConfirmed) {
                        Text(if (uiState.parkedConfirmed) "已确认停车" else "确认当前已停车")
                    }
                }
            }
            if (uiState.controlledWriteMode && uiState.parkedConfirmed) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnimationTransactionEngine.allowedPresets.forEach { preset ->
                        FlatButton(onClick = { onApplyAnimationPreset(preset) }) {
                            Text("动画设为 $preset")
                        }
                    }
                    if (uiState.savedAnimationOriginal != null) {
                        FlatButton(onClick = onRollbackAnimation, primary = true) {
                            Text("恢复动画原值")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassifiedAppCard(
    app: ClassifiedVehicleApp,
    canPreviewFullscreen: Boolean = false,
    onPreviewFullscreen: () -> Unit = {},
) {
    val protectionLabel = when (app.protection) {
        VehicleAppProtection.PROTECTED_CORE -> stringResource(R.string.vc_badge_protected)
        VehicleAppProtection.KNOWN_OPTIONAL -> stringResource(R.string.vc_badge_optional)
        VehicleAppProtection.UNKNOWN_PROTECTED -> stringResource(R.string.vc_badge_unknown_protected)
    }
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = app.appName.ifBlank { app.packageName },
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = protectionLabel,
                    style = MiuixTheme.textStyles.footnote1,
                    color = if (app.protection == VehicleAppProtection.KNOWN_OPTIONAL) {
                        MiuixTheme.colorScheme.primary
                    } else {
                        MiuixTheme.colorScheme.error
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = "${app.packageName} · ${if (app.enabled) "已启用" else "已停用"} · ${app.purposeLabel}",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = app.evidenceNote,
                style = MiuixTheme.textStyles.footnote1,
            )
            if (canPreviewFullscreen) {
                FlatButton(onClick = onPreviewFullscreen) {
                    Text("单应用导航沉浸预览")
                }
            }
        }
    }
}

private fun formatDiagTime(millis: Long): String {
    if (millis <= 0L) return "--:--:--"
    return SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(millis))
}
