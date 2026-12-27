package com.sky22333.skyadb.ui.vehicle.center

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sky22333.skyadb.R
import com.sky22333.skyadb.ui.components.EmptyState
import com.sky22333.skyadb.ui.components.FlatButton
import com.sky22333.skyadb.ui.components.FlatTabRow
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.components.TextField
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.vehicle.center.AnimationScaleSnapshot
import com.sky22333.skyadb.vehicle.center.AnimationTransactionEngine
import com.sky22333.skyadb.vehicle.center.ClassifiedVehicleApp
import com.sky22333.skyadb.vehicle.center.DisplayPolicyDiagnostics
import com.sky22333.skyadb.vehicle.center.ExtendedHardwareDiagnostics
import com.sky22333.skyadb.vehicle.center.FirmwareCapabilityProbe
import com.sky22333.skyadb.vehicle.center.LargeFileEntry
import com.sky22333.skyadb.vehicle.center.LauncherDisplayDiagnostics
import com.sky22333.skyadb.vehicle.center.PermissionHelperStatus
import com.sky22333.skyadb.vehicle.center.PermissionPosture
import com.sky22333.skyadb.vehicle.center.PolicyVerificationResult
import com.sky22333.skyadb.vehicle.center.PolicyWritePreview
import com.sky22333.skyadb.vehicle.center.VehicleAppFilter
import com.sky22333.skyadb.vehicle.center.VehicleAppProtection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as TopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun VehicleCenterScreen(
    bottomPadding: Dp = 0.dp,
    onBackClick: () -> Unit,
    onOpenVehicleLibrary: (String) -> Unit = {},
    viewModel: VehicleCenterViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    VehicleCenterContent(
        bottomPadding = bottomPadding,
        uiState = uiState,
        onBackClick = onBackClick,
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
        onToggleFullscreenPackage = viewModel::toggleFullscreenPackage,
        onPreviewBatchFullscreen = viewModel::previewBatchNavigationPolicy,
        onScanLargeFiles = viewModel::scanLargeFiles,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VehicleCenterContent(
    bottomPadding: Dp = 0.dp,
    uiState: VehicleCenterUiState,
    onBackClick: () -> Unit,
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
    onToggleFullscreenPackage: (String) -> Unit = {},
    onPreviewBatchFullscreen: () -> Unit = {},
    onScanLargeFiles: () -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = stringResource(R.string.vc_title),
            color = MiuixTheme.colorScheme.background,
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = MiuixIcons.Back,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = onRefresh,
                    enabled = uiState.connected && !uiState.loading,
                    modifier = Modifier.size(36.dp),
                ) {
                    if (uiState.loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = MiuixIcons.Refresh,
                            contentDescription = stringResource(R.string.vc_refresh),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            },
        )

        if (!uiState.connected) {
            EmptyState(
                title = stringResource(R.string.vc_disconnected_title),
                message = stringResource(R.string.vc_disconnected_desc),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AppDimens.ScreenPadding),
            )
            return@Column
        }

        val tabs = listOf(
            stringResource(R.string.vc_tab_overview),
            stringResource(R.string.vc_tab_fullscreen),
            stringResource(R.string.vc_tab_apps),
        )
        FlatTabRow(
            tabs = tabs,
            selectedTabIndex = uiState.selectedTab,
            onTabSelected = onSelectTab,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppDimens.ScreenPadding, vertical = 6.dp),
        )

        val snapshot = uiState.snapshot
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppDimens.ScreenPadding,
                top = 8.dp,
                end = AppDimens.ScreenPadding,
                bottom = AppDimens.ScreenPadding + bottomPadding,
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
                        color = MiuixTheme.colorScheme.primary,
                    )
                }
            }

            if (snapshot == null) {
                item {
                    Text(
                        text = stringResource(R.string.vc_probing),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                return@LazyColumn
            }

            if (uiState.selectedTab == 0) {
                item {
                    FirmwareProbeCard(
                        probe = snapshot.probe,
                        onOpenVehicleLibrary = onOpenVehicleLibrary,
                    )
                }
                item {
                    ExtendedHardwareCard(
                        hardware = snapshot.extendedHardware,
                        largeFiles = uiState.largeFiles,
                        scanning = uiState.scanningLargeFiles,
                        onScanLargeFiles = onScanLargeFiles,
                    )
                }
                item {
                    DisplayDiagnosticsCard(diagnostics = snapshot.displayDiagnostics)
                }
                item {
                    LauncherDisplayDiagnosticsCard(diagnostics = snapshot.launcherDiagnostics)
                }
                item {
                    PermissionPostureCard(posture = snapshot.permissionPosture)
                }
                item {
                    PermissionHelpersCard(
                        helpers = snapshot.permissionHelpers,
                        onLaunchHelper = onLaunchHelper,
                    )
                }
            } else if (uiState.selectedTab == 1) {
                item {
                    ControlledFullscreenAndAnimationCard(
                        uiState = uiState,
                        animation = snapshot.animationSnapshot,
                        onToggleControlledMode = onToggleControlledMode,
                        onToggleParked = onToggleParked,
                        onDismissPolicyPreview = onDismissPolicyPreview,
                        onApplyPolicyPreview = onApplyPolicyPreview,
                        onRollbackPolicy = onRollbackPolicy,
                        onConfirmPolicyVisualVerified = onConfirmPolicyVisualVerified,
                        onApplyAnimationPreset = onApplyAnimationPreset,
                        onRollbackAnimation = onRollbackAnimation,
                    )
                }
                val optionalApps = snapshot.classifiedApps.filter { it.protection == VehicleAppProtection.KNOWN_OPTIONAL }
                item {
                    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(
                                title = "普通第三方应用批量全屏（已选 ${uiState.selectedFullscreenPackages.size} 项）",
                                description = "仅展示已确认非核心第三方应用；核心保护与未知包已自动屏蔽。",
                            )
                            if (optionalApps.isEmpty()) {
                                Text("当前未检测到已知可选第三方应用。", style = MiuixTheme.textStyles.footnote1)
                            } else {
                                optionalApps.forEach { app ->
                                    val selected = app.packageName in uiState.selectedFullscreenPackages
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(app.appName.ifBlank { app.packageName }, style = MiuixTheme.textStyles.body2)
                                            Text(app.packageName, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                        }
                                        FlatButton(
                                            onClick = { onToggleFullscreenPackage(app.packageName) },
                                            primary = selected,
                                        ) {
                                            Text(if (selected) "已勾选" else "勾选")
                                        }
                                    }
                                }
                                FlatButton(
                                    onClick = onPreviewBatchFullscreen,
                                    enabled = uiState.controlledWriteMode && uiState.parkedConfirmed && uiState.selectedFullscreenPackages.isNotEmpty(),
                                    primary = true,
                                ) {
                                    Text("生成批量全屏预览")
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextField(
                            value = uiState.appQuery,
                            onValueChange = onAppQueryChange,
                            label = stringResource(R.string.vc_app_search_hint),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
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

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FlatButton(onClick = onClick, primary = selected) {
        Text(label)
    }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlledFullscreenAndAnimationCard(
    uiState: VehicleCenterUiState,
    animation: AnimationScaleSnapshot,
    onToggleControlledMode: () -> Unit,
    onToggleParked: () -> Unit,
    onDismissPolicyPreview: () -> Unit,
    onApplyPolicyPreview: () -> Unit,
    onRollbackPolicy: () -> Unit,
    onConfirmPolicyVisualVerified: () -> Unit,
    onApplyAnimationPreset: (String) -> Unit,
    onRollbackAnimation: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(
                title = "受控全屏与动画管理（默认只读）",
                description = "需先开启受控验证并确认车辆处于停车状态，方可在「应用用途与保护」中对已知可选应用发起单包导航沉浸预览与回滚。",
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlatButton(onClick = onToggleControlledMode, primary = uiState.controlledWriteMode) {
                    Text(if (uiState.controlledWriteMode) "已启用受控验证" else "启用受控验证")
                }
                if (uiState.controlledWriteMode) {
                    FlatButton(onClick = onToggleParked, primary = uiState.parkedConfirmed) {
                        Text(if (uiState.parkedConfirmed) "已确认停车" else "确认当前已停车")
                    }
                }
                if (uiState.appliedPolicyOriginal != null) {
                    FlatButton(onClick = onRollbackPolicy, primary = true) {
                        Text("恢复 policy_control 原值")
                    }
                }
            }
            Text(
                text = "当前系统策略：${uiState.snapshot?.policySnapshot?.rawValue ?: "未设置 (null)"}",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            uiState.policyPreview?.let { preview ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("用户待应用策略（${preview.targetPackage}）：${preview.afterRaw ?: "已阻断"}", style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.SemiBold)
                    Text("写入前原值：${preview.beforeRaw ?: "未设置"}", style = MiuixTheme.textStyles.footnote1)
                    Text(preview.disclaimer, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.error)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (preview.canApply && uiState.controlledWriteMode && uiState.parkedConfirmed) {
                            FlatButton(onClick = onApplyPolicyPreview, primary = true) {
                                Text("确认写入（含写前重读）")
                            }
                        }
                        FlatButton(onClick = onDismissPolicyPreview) {
                            Text("取消")
                        }
                    }
                }
            }
            if (uiState.policyRestored) {
                Text("状态：已恢复原值", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.primary)
            }
            uiState.policyVerification?.let { ver ->
                val writeStatus = if (ver.writeSuccess) "写入成功" else "写入失败"
                val visualStatus = if (ver.visualConfirmed) "实车验证通过" else "待实车视觉验证"
                Text(
                    text = "状态：$writeStatus · 回读一致=${ver.readbackMatched} · $visualStatus",
                    style = MiuixTheme.textStyles.footnote1,
                    color = if (ver.writeSuccess) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.error,
                )
                Text(ver.summary, style = MiuixTheme.textStyles.footnote1)
                if (ver.writeSuccess && !ver.visualConfirmed) {
                    FlatButton(onClick = onConfirmPolicyVisualVerified, primary = true) {
                        Text("确认实车视觉生效")
                    }
                }
            }
            Text(
                text = "待研究方案：软件管家公签版（未实测验证，不自动安装、不绕过厂商签名机制）。",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = "动画缩放原值：window=${animation.windowScale ?: "--"} · transition=${animation.transitionScale ?: "--"} · animator=${animation.animatorScale ?: "--"}",
                style = MiuixTheme.textStyles.footnote1,
            )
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
