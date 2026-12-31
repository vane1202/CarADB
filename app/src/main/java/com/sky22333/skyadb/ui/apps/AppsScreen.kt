package com.sky22333.skyadb.ui.apps

import android.content.ClipData
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sky22333.skyadb.R
import com.sky22333.skyadb.apps.AppEnabledFilter
import com.sky22333.skyadb.apps.AppInspectHelpers
import com.sky22333.skyadb.model.AppInfo
import com.sky22333.skyadb.model.DeviceUser
import com.sky22333.skyadb.model.OperationStatus
import com.sky22333.skyadb.ui.components.Button
import com.sky22333.skyadb.ui.components.CarAdbCard
import com.sky22333.skyadb.ui.components.EmptyState
import com.sky22333.skyadb.ui.components.FlatTabRow
import com.sky22333.skyadb.ui.components.HalcyonCompactTopBar
import com.sky22333.skyadb.ui.components.HalcyonFilterChip
import com.sky22333.skyadb.ui.components.HalcyonHeroIconButton
import com.sky22333.skyadb.ui.components.HalcyonPillButton
import com.sky22333.skyadb.ui.components.HalcyonRecessedPanel
import com.sky22333.skyadb.ui.components.HalcyonStatusPill
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.components.TextField
import com.sky22333.skyadb.ui.theme.AdbManagerTheme
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import com.sky22333.skyadb.ui.theme.Warning
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.menu.OverlayIconDropdownMenu
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun AppsScreen(
    bottomPadding: Dp = 0.dp,
    onBackClick: () -> Unit,
    onGoConnectClick: () -> Unit = {},
    viewModel: AppsViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive"),
        onResult = viewModel::exportPendingApp,
    )

    LaunchedEffect(uiState.connected, uiState.sessionToken) {
        if (!uiState.connected) return@LaunchedEffect
        withFrameNanos { }
        viewModel.loadApps(force = false)
    }

    LaunchedEffect(uiState.pendingExportPackage) {
        uiState.pendingExportPackage?.let { packageName ->
            exportLauncher.launch("$packageName.apk")
        }
    }

    AppsContent(
        bottomPadding = bottomPadding,
        uiState = uiState,
        onBackClick = onBackClick,
        onGoConnectClick = onGoConnectClick,
        onQueryChanged = viewModel::onQueryChanged,
        onFilterChanged = viewModel::onFilterChanged,
        onEnabledFilterChanged = viewModel::onEnabledFilterChanged,
        onClearFilters = viewModel::clearFilters,
        onUserSelected = viewModel::onUserSelected,
        onInspectApp = viewModel::onInspectApp,
        onRefreshClick = { viewModel.loadApps(force = true) },
        loadIcon = viewModel::loadIcon,
        onLaunchClick = viewModel::launchApp,
        onStopClick = viewModel::forceStopApp,
        onSetEnabledClick = viewModel::setAppEnabled,
        onExportClick = viewModel::requestExport,
        onUninstallClick = viewModel::uninstallApp,
        onCancelPendingAction = viewModel::cancelPendingAction,
        onConfirmPendingAction = viewModel::confirmPendingAction,
    )
}

@Composable
internal fun AppsContent(
    bottomPadding: Dp = 0.dp,
    uiState: AppsUiState,
    onBackClick: () -> Unit,
    onGoConnectClick: () -> Unit = {},
    onQueryChanged: (String) -> Unit,
    onFilterChanged: (AppFilter) -> Unit,
    onEnabledFilterChanged: (AppEnabledFilter) -> Unit = {},
    onClearFilters: () -> Unit = {
        onQueryChanged("")
        onFilterChanged(AppFilter.All)
        onEnabledFilterChanged(AppEnabledFilter.All)
    },
    onUserSelected: (Int?) -> Unit = {},
    onInspectApp: (AppInfo?) -> Unit = {},
    onRefreshClick: () -> Unit,
    loadIcon: suspend (String) -> Bitmap?,
    onLaunchClick: (String) -> Unit,
    onStopClick: (String) -> Unit,
    onSetEnabledClick: (AppInfo, Boolean) -> Unit,
    onExportClick: (String) -> Unit,
    onUninstallClick: (String) -> Unit,
    onCancelPendingAction: () -> Unit,
    onConfirmPendingAction: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val filteredApps = remember(uiState.apps, uiState.filter, uiState.enabledFilter, uiState.query) { uiState.filteredApps }
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pkgCopiedMsg = stringResource(R.string.apps_pkg_copied)

    fun copyPackageName(packageName: String) {
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(packageName, packageName)))
            Toast.makeText(context, pkgCopiedMsg, Toast.LENGTH_SHORT).show()
        }
    }

    // Keep inspected app strictly synchronized with the current device's loaded list
    val activeInspectApp = remember(uiState.inspectApp, uiState.apps, uiState.connected) {
        if (!uiState.connected) null
        else uiState.inspectApp?.let { selected ->
            uiState.apps.firstOrNull { it.packageName == selected.packageName }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .testTag("apps_screen_root"),
    ) {
        HalcyonCompactTopBar(
            title = stringResource(R.string.apps_title),
            subtitle = if (uiState.connected) {
                uiState.deviceName.takeIf { it.isNotBlank() }
                    ?: if (uiState.apps.isNotEmpty()) stringResource(R.string.apps_list_desc_format, filteredApps.size) else null
            } else {
                null
            },
            onBackClick = onBackClick,
            status = {
                if (!uiState.connected) {
                    HalcyonStatusPill(
                        text = stringResource(R.string.perf_offline_meta),
                        foregroundColor = colors.onHeroSecondary,
                        backgroundColor = Color(0x249FB0C4),
                    )
                }
            },
            actions = {
                HalcyonHeroIconButton(
                    onClick = onRefreshClick,
                    enabled = uiState.connected && !uiState.loading,
                ) {
                    if (uiState.loading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = MiuixIcons.Refresh,
                            contentDescription = stringResource(R.string.apps_refresh_list_desc),
                            tint = colors.onHero.copy(alpha = if (uiState.connected) 1f else 0.4f),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            },
        )

        // Mutually exclusive state 1: Offline (single prompt with Go to Connect; scrollable & compact on short landscape)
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
                                title = stringResource(R.string.apps_offline_title),
                                message = stringResource(R.string.apps_offline_desc),
                                actionLabel = stringResource(R.string.halcyon_go_connect),
                                onAction = onGoConnectClick,
                                actionTestTag = "apps_offline_go_connect",
                                compact = true,
                            )
                        }
                    } else {
                        HalcyonRecessedPanel(
                            title = stringResource(R.string.apps_title),
                            meta = stringResource(R.string.perf_offline_meta),
                            modifier = Modifier.widthIn(max = 520.dp),
                        ) {
                            CarAdbCard {
                                EmptyState(
                                    title = stringResource(R.string.apps_offline_title),
                                    message = stringResource(R.string.apps_offline_desc),
                                    actionLabel = stringResource(R.string.halcyon_go_connect),
                                    onAction = onGoConnectClick,
                                    actionTestTag = "apps_offline_go_connect",
                                )
                            }
                        }
                    }
                }
            }
            return@Column
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val isWide = maxWidth >= 840.dp

            val listContent: @Composable (Modifier) -> Unit = { listMod ->
                LazyColumn(
                    modifier = listMod,
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        top = 12.dp,
                        end = 12.dp,
                        bottom = AppDimens.ScreenPadding + bottomPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "apps_search_panel") {
                        HalcyonRecessedPanel(
                            title = stringResource(R.string.apps_panel_search),
                            meta = if (uiState.apps.isNotEmpty()) "${filteredApps.size} / ${uiState.apps.size}" else null,
                        ) {
                            CarAdbCard {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TextField(
                                        value = uiState.query,
                                        onValueChange = onQueryChanged,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("apps_search_input"),
                                        label = stringResource(R.string.apps_search_label),
                                        singleLine = true,
                                        trailingIcon = if (uiState.query.isNotEmpty()) {
                                            {
                                                IconButton(
                                                    onClick = { onQueryChanged("") },
                                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = MiuixIcons.Close,
                                                        contentDescription = stringResource(R.string.vl_clear_search),
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        } else null,
                                    )
                                    AppFilterRow(
                                        selected = uiState.filter,
                                        apps = uiState.apps,
                                        onFilterChanged = onFilterChanged,
                                    )
                                    AppEnabledAndUserFilterRow(
                                        enabledFilter = uiState.enabledFilter,
                                        onEnabledFilterChanged = onEnabledFilterChanged,
                                        users = uiState.users,
                                        selectedUserId = uiState.selectedUserId,
                                        onUserSelected = onUserSelected,
                                    )
                                    UserScopeRestrictionBanner(
                                        selectedUserId = uiState.selectedUserId,
                                        capabilities = uiState.actionCapabilities,
                                    )
                                    if (uiState.operationStatus !is OperationStatus.Idle &&
                                        !(uiState.apps.isEmpty() && uiState.operationStatus is OperationStatus.Failed)
                                    ) {
                                        AppsStatusMessage(status = uiState.operationStatus)
                                    }
                                }
                            }
                        }
                    }

                    // Mutually exclusive content states (Loading / Load Failed / True Empty / Filter Empty / List)
                    when {
                        uiState.loading && uiState.apps.isEmpty() -> {
                            item(key = "apps_loading") {
                                CarAdbCard {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                        Text(
                                            text = stringResource(R.string.apps_loading_list),
                                            style = MiuixTheme.textStyles.body2,
                                            color = colors.text2,
                                        )
                                    }
                                }
                            }
                        }
                        !uiState.loading && uiState.apps.isEmpty() && uiState.operationStatus is OperationStatus.Failed -> {
                            val failed = uiState.operationStatus
                            item(key = "apps_load_failed") {
                                CarAdbCard {
                                    EmptyState(
                                        title = stringResource(R.string.apps_load_failed_title),
                                        message = stringResource(R.string.device_status_error_format, failed.text, failed.suggestion),
                                        actionLabel = stringResource(R.string.action_retry),
                                        onAction = onRefreshClick,
                                        actionTestTag = "apps_retry_btn",
                                    )
                                }
                            }
                        }
                        !uiState.loading && uiState.apps.isEmpty() -> {
                            item(key = "apps_true_empty") {
                                CarAdbCard {
                                    EmptyState(
                                        title = stringResource(R.string.apps_empty_title),
                                        message = stringResource(R.string.apps_empty_message),
                                        actionLabel = stringResource(R.string.action_refresh),
                                        onAction = onRefreshClick,
                                        actionTestTag = "apps_empty_refresh_btn",
                                    )
                                }
                            }
                        }
                        !uiState.loading && filteredApps.isEmpty() -> {
                            item(key = "apps_filter_empty") {
                                CarAdbCard {
                                    EmptyState(
                                        title = stringResource(R.string.apps_filter_empty_title),
                                        message = stringResource(R.string.apps_filter_empty_desc),
                                        actionLabel = stringResource(R.string.apps_clear_filters),
                                        onAction = onClearFilters,
                                        actionTestTag = "apps_clear_filters_btn",
                                    )
                                }
                            }
                        }
                        else -> {
                            item(key = "apps_list_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.apps_list_title),
                                        color = colors.text,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = stringResource(R.string.apps_list_desc_format, filteredApps.size),
                                        color = colors.text3,
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                            }
                            items(
                                items = filteredApps,
                                key = { it.packageName },
                            ) { app ->
                                AppItemRow(
                                    app = app,
                                    selected = isWide && activeInspectApp?.packageName == app.packageName,
                                    iconRevision = uiState.iconRevision,
                                    actionCapabilities = uiState.actionCapabilities,
                                    loadIcon = loadIcon,
                                    onInspectClick = { onInspectApp(app) },
                                    onCopyPackageClick = { copyPackageName(app.packageName) },
                                    onLaunchClick = onLaunchClick,
                                    onStopClick = onStopClick,
                                    onSetEnabledClick = onSetEnabledClick,
                                    onExportClick = onExportClick,
                                    onUninstallClick = onUninstallClick,
                                )
                            }
                        }
                    }
                }
            }

            if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    listContent(Modifier.weight(0.56f).fillMaxHeight())
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(colors.border),
                    )
                    AppInspectSidePane(
                        app = activeInspectApp,
                        selectedUserId = uiState.selectedUserId,
                        actionCapabilities = uiState.actionCapabilities,
                        onCopyPackage = { app -> copyPackageName(app.packageName) },
                        onLaunchClick = onLaunchClick,
                        onStopClick = onStopClick,
                        onSetEnabledClick = onSetEnabledClick,
                        onExportClick = onExportClick,
                        onUninstallClick = onUninstallClick,
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight(),
                    )
                }
            } else {
                listContent(Modifier.fillMaxSize())
            }
        }
    }

    PendingActionDialog(
        pendingAction = uiState.pendingAction,
        fallbackDeviceName = uiState.deviceName.ifBlank { uiState.sessionId.orEmpty() },
        onDismiss = onCancelPendingAction,
        onConfirm = onConfirmPendingAction,
    )

    // On narrow screens, open detail dialog; on wide screens, detail renders inline on the right pane.
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth < 840.dp) {
            activeInspectApp?.let { app ->
                AppInspectDialog(
                    app = app,
                    onCopyPackage = { copyPackageName(app.packageName) },
                    onDismiss = { onInspectApp(null) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppInspectSidePane(
    app: AppInfo?,
    selectedUserId: Int?,
    actionCapabilities: AppActionCapabilities,
    onCopyPackage: (AppInfo) -> Unit,
    onLaunchClick: (String) -> Unit,
    onStopClick: (String) -> Unit,
    onSetEnabledClick: (AppInfo, Boolean) -> Unit,
    onExportClick: (String) -> Unit,
    onUninstallClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    if (app == null) {
        Box(
            modifier = modifier.padding(AppDimens.ScreenPadding),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(
                title = stringResource(R.string.apps_detail_title),
                message = stringResource(R.string.apps_select_detail_hint),
            )
        }
        return
    }

    val unknown = stringResource(R.string.unknown)
    val sizeText = AppInspectHelpers.formatApkSize(app.apkSizeBytes).ifEmpty { unknown }
    val minSdkText = app.minSdkVersion?.let { "API $it" } ?: unknown
    val versionText = app.versionName?.takeIf(String::isNotBlank) ?: unknown
    val typeText = stringResource(if (app.isSystem) R.string.app_status_system else R.string.app_status_user)
    val stateText = stringResource(app.statusLabelRes)

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HalcyonRecessedPanel(
            title = app.label,
            meta = stateText,
        ) {
            CarAdbCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InspectRow(stringResource(R.string.apps_detail_pkg), app.packageName)
                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    InspectRow(stringResource(R.string.apps_detail_type), typeText)
                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    InspectRow(stringResource(R.string.apps_detail_state), stateText)
                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    InspectRow(stringResource(R.string.apps_detail_size), sizeText)
                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    InspectRow(stringResource(R.string.apps_detail_min_sdk), minSdkText)
                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    InspectRow(stringResource(R.string.apps_detail_version), versionText)

                    if (app.isSystem) {
                        Text(
                            text = stringResource(R.string.apps_detail_system_notice),
                            style = MiuixTheme.textStyles.footnote1,
                            color = Warning,
                        )
                    }
                    UserScopeRestrictionBanner(
                        selectedUserId = selectedUserId,
                        capabilities = actionCapabilities,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        HalcyonPillButton(
                            text = stringResource(R.string.apps_action_copy_pkg),
                            onClick = { onCopyPackage(app) },
                            primary = true,
                        )
                        HalcyonPillButton(
                            text = stringResource(R.string.action_launch),
                            onClick = { onLaunchClick(app.packageName) },
                            enabled = app.enabled && actionCapabilities.launchEnabled,
                            modifier = Modifier.testTag("apps_side_launch_btn"),
                        )
                        HalcyonPillButton(
                            text = stringResource(R.string.action_stop),
                            onClick = { onStopClick(app.packageName) },
                            enabled = app.enabled && actionCapabilities.stopEnabled,
                            modifier = Modifier.testTag("apps_side_stop_btn"),
                        )
                        HalcyonPillButton(
                            text = stringResource(if (app.enabled) R.string.action_freeze else R.string.action_enable),
                            onClick = { onSetEnabledClick(app, !app.enabled) },
                            enabled = if (app.enabled) actionCapabilities.freezeEnabled else actionCapabilities.enableEnabled,
                            modifier = Modifier.testTag("apps_side_toggle_btn"),
                        )
                        HalcyonPillButton(
                            text = stringResource(R.string.action_export),
                            onClick = { onExportClick(app.packageName) },
                            modifier = Modifier.testTag("apps_side_export_btn"),
                        )
                        HalcyonPillButton(
                            text = stringResource(R.string.action_uninstall),
                            onClick = { onUninstallClick(app.packageName) },
                            enabled = actionCapabilities.uninstallEnabled,
                            danger = true,
                            modifier = Modifier.testTag("apps_side_uninstall_btn"),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppEnabledAndUserFilterRow(
    enabledFilter: AppEnabledFilter,
    onEnabledFilterChanged: (AppEnabledFilter) -> Unit,
    users: List<DeviceUser>,
    selectedUserId: Int?,
    onUserSelected: (Int?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            HalcyonFilterChip(
                label = stringResource(R.string.apps_filter_enabled_all),
                selected = enabledFilter == AppEnabledFilter.All,
                onClick = { onEnabledFilterChanged(AppEnabledFilter.All) },
            )
            HalcyonFilterChip(
                label = stringResource(R.string.apps_filter_enabled_on),
                selected = enabledFilter == AppEnabledFilter.Enabled,
                onClick = { onEnabledFilterChanged(AppEnabledFilter.Enabled) },
            )
            HalcyonFilterChip(
                label = stringResource(R.string.apps_filter_enabled_off),
                selected = enabledFilter == AppEnabledFilter.Disabled,
                onClick = { onEnabledFilterChanged(AppEnabledFilter.Disabled) },
            )
        }
        if (users.size > 1) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                HalcyonFilterChip(
                    label = stringResource(R.string.apps_filter_user_all),
                    selected = selectedUserId == null,
                    onClick = { onUserSelected(null) },
                )
                users.forEach { user ->
                    HalcyonFilterChip(
                        label = stringResource(R.string.apps_filter_user_item, user.id),
                        selected = selectedUserId == user.id,
                        onClick = { onUserSelected(user.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppInspectDialog(
    app: AppInfo,
    onCopyPackage: () -> Unit,
    onDismiss: () -> Unit,
) {
    val unknown = stringResource(R.string.unknown)
    val sizeText = AppInspectHelpers.formatApkSize(app.apkSizeBytes).ifEmpty { unknown }
    val minSdkText = app.minSdkVersion?.let { "API $it" } ?: unknown
    val versionText = app.versionName?.takeIf(String::isNotBlank) ?: unknown
    val typeText = stringResource(if (app.isSystem) R.string.app_status_system else R.string.app_status_user)
    val stateText = stringResource(app.statusLabelRes)

    WindowDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = app.label,
        summary = stringResource(R.string.apps_detail_title),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InspectRow(stringResource(R.string.apps_detail_pkg), app.packageName)
            InspectRow(stringResource(R.string.apps_detail_type), typeText)
            InspectRow(stringResource(R.string.apps_detail_state), stateText)
            InspectRow(stringResource(R.string.apps_detail_size), sizeText)
            InspectRow(stringResource(R.string.apps_detail_min_sdk), minSdkText)
            InspectRow(stringResource(R.string.apps_detail_version), versionText)
            if (app.isSystem) {
                Text(
                    text = stringResource(R.string.apps_detail_system_notice),
                    style = MiuixTheme.textStyles.footnote1,
                    color = Warning,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onCopyPackage, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.apps_action_copy_pkg))
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            }
        }
    }
}

@Composable
private fun InspectRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = label,
            modifier = Modifier.weight(0.85f),
            style = MiuixTheme.textStyles.body2,
            color = CarAdbTheme.colors.text2,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1.35f),
            textAlign = TextAlign.End,
            fontFamily = FontFamily.Monospace,
            style = MiuixTheme.textStyles.body2,
        )
    }
}

@Composable
internal fun AppFilterRow(
    selected: AppFilter,
    apps: List<AppInfo>,
    onFilterChanged: (AppFilter) -> Unit,
) {
    val userCount = apps.count { !it.isSystem }
    val systemCount = apps.count { it.isSystem }
    val counts = mapOf(
        AppFilter.All to apps.size,
        AppFilter.User to userCount,
        AppFilter.System to systemCount,
    )

    FlatTabRow(
        tabs = AppFilter.entries.map { "${stringResource(it.labelRes)} ${counts[it] ?: 0}" },
        selectedTabIndex = AppFilter.entries.indexOf(selected),
        onTabSelected = { onFilterChanged(AppFilter.entries[it]) },
        maxWidth = 120.dp,
    )
}

@Composable
private fun UserScopeRestrictionBanner(
    selectedUserId: Int?,
    capabilities: AppActionCapabilities,
) {
    val reasonRes = capabilities.restrictionReasonRes ?: return
    val colors = CarAdbTheme.colors
    val text = if (selectedUserId != null && selectedUserId != 0) {
        stringResource(reasonRes, selectedUserId)
    } else {
        stringResource(reasonRes)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.warningContainer)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("apps_user_scope_notice"),
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote1,
            color = colors.warning,
        )
    }
}

@Composable
private fun PendingActionDialog(
    pendingAction: AppPendingAction?,
    fallbackDeviceName: String = "",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    if (pendingAction == null) return

    val colors = CarAdbTheme.colors
    val title = stringResource(
        when (pendingAction) {
            is AppPendingAction.Uninstall -> R.string.apps_confirm_uninstall_title
            is AppPendingAction.SetEnabled -> {
                if (pendingAction.enabled) R.string.apps_confirm_enable_title else R.string.apps_confirm_freeze_title
            }
        },
    )
    val message = when (pendingAction) {
        is AppPendingAction.Uninstall ->
            stringResource(R.string.apps_uninstall_message_format, pendingAction.packageName)
        is AppPendingAction.SetEnabled -> when {
            pendingAction.enabled ->
                stringResource(R.string.apps_enable_message_format, pendingAction.packageName)
            pendingAction.isSystem -> stringResource(R.string.apps_freeze_system_warning)
            else -> stringResource(R.string.apps_freeze_message_format, pendingAction.packageName)
        }
    }
    val confirmLabel = stringResource(
        when (pendingAction) {
            is AppPendingAction.Uninstall -> R.string.action_uninstall
            is AppPendingAction.SetEnabled -> if (pendingAction.enabled) R.string.action_enable else R.string.action_freeze
        },
    )
    val deviceLabel = pendingAction.deviceName.ifBlank {
        pendingAction.sessionId.orEmpty().ifBlank { fallbackDeviceName.ifBlank { stringResource(R.string.unknown) } }
    }
    val userScopeLabel = when {
        pendingAction.selectedUserId != null -> stringResource(R.string.apps_scope_user_fmt, pendingAction.selectedUserId!!)
        pendingAction is AppPendingAction.SetEnabled && !pendingAction.enabled -> stringResource(R.string.apps_scope_user_zero_only)
        else -> stringResource(R.string.apps_scope_all_users_global)
    }

    WindowDialog(show = true, onDismissRequest = onDismiss, title = title, summary = message) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("apps_confirm_dialog_target"),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                InspectRow(stringResource(R.string.apps_confirm_target_device), deviceLabel)
                InspectRow(stringResource(R.string.apps_confirm_target_user), userScopeLabel)
                InspectRow(stringResource(R.string.apps_confirm_target_pkg), pendingAction.packageName)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).testTag("apps_confirm_cancel_btn"),
                ) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f).testTag("apps_confirm_ok_btn"),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) { Text(confirmLabel) }
            }
        }
    }
}

@Composable
private fun AppItemRow(
    app: AppInfo,
    selected: Boolean,
    iconRevision: Long,
    actionCapabilities: AppActionCapabilities = AppActionCapabilities.AllAllowed,
    loadIcon: suspend (String) -> Bitmap?,
    onInspectClick: () -> Unit,
    onCopyPackageClick: () -> Unit,
    onLaunchClick: (String) -> Unit,
    onStopClick: (String) -> Unit,
    onSetEnabledClick: (AppInfo, Boolean) -> Unit,
    onExportClick: (String) -> Unit,
    onUninstallClick: (String) -> Unit,
) {
    val colors = CarAdbTheme.colors
    val metadataLine = listOfNotNull(
        AppInspectHelpers.formatApkSize(app.apkSizeBytes).takeIf(String::isNotEmpty),
        app.minSdkVersion?.let { "API $it" },
        app.versionName?.takeIf(String::isNotBlank)?.let { "v$it" },
    ).joinToString(" · ")

    CarAdbCard(
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onInspectClick),
        borderColor = if (selected) colors.accent else null,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val icon by produceState<Bitmap?>(null, app.packageName, loadIcon, iconRevision) {
                value = loadIcon(app.packageName)
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2),
                contentAlignment = Alignment.Center,
            ) {
                val bitmap = icon
                if (bitmap != null) Image(bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
                else Icon(MiuixIcons.GridView, contentDescription = null, modifier = Modifier.size(20.dp), tint = colors.text2)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = app.label,
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = app.packageName,
                    color = colors.text2,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (metadataLine.isNotEmpty()) {
                    Text(
                        text = metadataLine,
                        color = colors.text3,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(AppDimens.PillRadius))
                    .background(if (!app.enabled) colors.warningContainer else colors.surface2)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = stringResource(app.statusLabelRes),
                    fontSize = 11.sp,
                    color = if (!app.enabled) colors.warning else colors.text2,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
            AppActionMenu(
                app = app,
                actionCapabilities = actionCapabilities,
                onLaunchClick = onLaunchClick,
                onStopClick = onStopClick,
                onSetEnabledClick = onSetEnabledClick,
                onExportClick = onExportClick,
                onUninstallClick = onUninstallClick,
                onInspectClick = onInspectClick,
                onCopyPackageClick = onCopyPackageClick,
            )
        }
    }
}

@Composable
internal fun AppActionMenu(
    app: AppInfo,
    onLaunchClick: (String) -> Unit,
    onStopClick: (String) -> Unit,
    onSetEnabledClick: (AppInfo, Boolean) -> Unit,
    onExportClick: (String) -> Unit,
    onUninstallClick: (String) -> Unit,
    onInspectClick: () -> Unit = {},
    onCopyPackageClick: () -> Unit = {},
    actionCapabilities: AppActionCapabilities = AppActionCapabilities.AllAllowed,
) {
    val toggleEnabled = if (app.enabled) actionCapabilities.freezeEnabled else actionCapabilities.enableEnabled
    val entries = DropdownEntry(
        listOf(
            DropdownItem(text = stringResource(R.string.apps_action_inspect), onClick = onInspectClick),
            DropdownItem(text = stringResource(R.string.apps_action_copy_pkg), onClick = onCopyPackageClick),
            DropdownItem(text = stringResource(R.string.action_launch), enabled = app.enabled && actionCapabilities.launchEnabled, onClick = { onLaunchClick(app.packageName) }),
            DropdownItem(text = stringResource(R.string.action_stop), enabled = app.enabled && actionCapabilities.stopEnabled, onClick = { onStopClick(app.packageName) }),
            DropdownItem(text = stringResource(if (app.enabled) R.string.action_freeze else R.string.action_enable), enabled = toggleEnabled, onClick = { onSetEnabledClick(app, !app.enabled) }),
            DropdownItem(text = stringResource(R.string.action_export), onClick = { onExportClick(app.packageName) }),
            DropdownItem(text = stringResource(R.string.action_uninstall), enabled = actionCapabilities.uninstallEnabled, onClick = { onUninstallClick(app.packageName) }),
        ),
    )
    OverlayIconDropdownMenu(
        entry = entries,
        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
    ) {
        Box(
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MiuixIcons.More,
                contentDescription = stringResource(R.string.apps_action_menu_desc),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private val AppInfo.statusLabelRes: Int
    get() = when {
        !enabled && isSystem -> R.string.app_status_system_frozen
        !enabled -> R.string.app_status_frozen
        isSystem -> R.string.app_status_system
        else -> R.string.app_status_user
    }

@Composable
private fun AppsStatusMessage(status: OperationStatus) {
    when (status) {
        OperationStatus.Idle -> Unit
        is OperationStatus.Running -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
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

@Preview(name = "Apps List", showBackground = true, widthDp = 390)
@Composable
private fun AppsContentPreview() {
    AdbManagerTheme {
        AppsContent(
            uiState = AppsUiState(
                connected = true,
                apps = listOf(
                    AppInfo("com.android.tv.settings", "settings", true),
                    AppInfo("com.example.player", "player", false),
                ),
                operationStatus = OperationStatus.Success("Loaded 2 apps"),
            ),
            onBackClick = {},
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
    }
}
