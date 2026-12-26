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
import com.sky22333.skyadb.vehicle.center.ClassifiedVehicleApp
import com.sky22333.skyadb.vehicle.center.DisplayPolicyDiagnostics
import com.sky22333.skyadb.vehicle.center.FirmwareCapabilityProbe
import com.sky22333.skyadb.vehicle.center.LauncherDisplayDiagnostics
import com.sky22333.skyadb.vehicle.center.PermissionHelperStatus
import com.sky22333.skyadb.vehicle.center.PermissionPosture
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
                    ClassifiedAppCard(app = app)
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
private fun ClassifiedAppCard(app: ClassifiedVehicleApp) {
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
        }
    }
}

private fun formatDiagTime(millis: Long): String {
    if (millis <= 0L) return "--:--:--"
    return SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(millis))
}
