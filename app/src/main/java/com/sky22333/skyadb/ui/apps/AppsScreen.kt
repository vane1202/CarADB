package com.sky22333.skyadb.ui.apps


import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Download
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.icon.extended.Play
import top.yukonga.miuix.kmp.icon.extended.Refresh
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.ClipData
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.sky22333.skyadb.apps.AppEnabledFilter
import com.sky22333.skyadb.apps.AppInspectHelpers
import com.sky22333.skyadb.model.DeviceUser
import com.sky22333.skyadb.ui.theme.Warning
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.sky22333.skyadb.ui.components.Button
import com.sky22333.skyadb.ui.components.FlatTabRow
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.menu.OverlayIconDropdownMenu
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.window.WindowDialog
import com.sky22333.skyadb.ui.components.TextField
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Bitmap
import top.yukonga.miuix.kmp.icon.extended.GridView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sky22333.skyadb.R
import com.sky22333.skyadb.model.AppInfo
import com.sky22333.skyadb.model.OperationStatus
import com.sky22333.skyadb.ui.components.EmptyState
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.theme.AdbManagerTheme
import com.sky22333.skyadb.ui.theme.AppDimens

@Composable
fun AppsScreen(
    bottomPadding: Dp = 0.dp,
    onBackClick: () -> Unit,
    viewModel: AppsViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive"),
        onResult = viewModel::exportPendingApp,
    )

    LaunchedEffect(Unit) {
        withFrameNanos { }
        viewModel.loadApps()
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
        onQueryChanged = viewModel::onQueryChanged,
        onFilterChanged = viewModel::onFilterChanged,
        onEnabledFilterChanged = viewModel::onEnabledFilterChanged,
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
    onQueryChanged: (String) -> Unit,
    onFilterChanged: (AppFilter) -> Unit,
    onEnabledFilterChanged: (AppEnabledFilter) -> Unit = {},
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
    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = stringResource(R.string.apps_title),
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(imageVector = MiuixIcons.Back, contentDescription = stringResource(R.string.action_back))
                }
            },
            actions = {
                IconButton(onClick = onRefreshClick) {
                    Icon(imageVector = MiuixIcons.Refresh, contentDescription = stringResource(R.string.apps_refresh_list_desc))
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
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(AppDimens.CompactGap)) {
                    TextField(
                        value = uiState.query,
                        onValueChange = onQueryChanged,
                        modifier = Modifier.fillMaxWidth(),
                        label = stringResource(R.string.apps_search_label),
                        singleLine = true,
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
                    if (uiState.operationStatus !is OperationStatus.Idle) {
                        AppsStatusMessage(status = uiState.operationStatus)
                    }
                    SectionHeader(
                        title = stringResource(R.string.apps_list_title),
                        description = stringResource(R.string.apps_list_desc_format, filteredApps.size),
                    )
                }
            }
            if (!uiState.loading && filteredApps.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.apps_empty_title),
                        message = stringResource(R.string.apps_empty_message),
                    )
                }
            } else {
                items(
                    items = filteredApps,
                    key = { it.packageName },
                ) { app ->
                    AppItemRow(
                        app = app,
                        iconRevision = uiState.iconRevision,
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

    PendingActionDialog(
        pendingAction = uiState.pendingAction,
        onDismiss = onCancelPendingAction,
        onConfirm = onConfirmPendingAction,
    )
    uiState.inspectApp?.let { app ->
        AppInspectDialog(
            app = app,
            onCopyPackage = { copyPackageName(app.packageName) },
            onDismiss = { onInspectApp(null) },
        )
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppChip(
                label = stringResource(R.string.apps_filter_enabled_all),
                selected = enabledFilter == AppEnabledFilter.All,
                onClick = { onEnabledFilterChanged(AppEnabledFilter.All) },
            )
            AppChip(
                label = stringResource(R.string.apps_filter_enabled_on),
                selected = enabledFilter == AppEnabledFilter.Enabled,
                onClick = { onEnabledFilterChanged(AppEnabledFilter.Enabled) },
            )
            AppChip(
                label = stringResource(R.string.apps_filter_enabled_off),
                selected = enabledFilter == AppEnabledFilter.Disabled,
                onClick = { onEnabledFilterChanged(AppEnabledFilter.Disabled) },
            )
        }
        if (users.size > 1) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppChip(
                    label = stringResource(R.string.apps_filter_user_all),
                    selected = selectedUserId == null,
                    onClick = { onUserSelected(null) },
                )
                users.forEach { user ->
                    AppChip(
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
private fun AppChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.14f) else MiuixTheme.colorScheme.secondaryContainer
    val fg = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .heightIn(min = 30.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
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
            modifier = Modifier.weight(0.9f),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1.3f),
            textAlign = TextAlign.End,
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
private fun PendingActionDialog(
    pendingAction: AppPendingAction?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    if (pendingAction == null) return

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

    WindowDialog(show = true, onDismissRequest = onDismiss, title = title, summary = message) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.action_cancel)) }
            Button(onClick = onConfirm, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColorsPrimary()) { Text(confirmLabel) }
        }
    }
}

@Composable
private fun AppItemRow(
    app: AppInfo,
    iconRevision: Long,
    loadIcon: suspend (String) -> Bitmap?,
    onInspectClick: () -> Unit,
    onCopyPackageClick: () -> Unit,
    onLaunchClick: (String) -> Unit,
    onStopClick: (String) -> Unit,
    onSetEnabledClick: (AppInfo, Boolean) -> Unit,
    onExportClick: (String) -> Unit,
    onUninstallClick: (String) -> Unit,
) {
    val metadataLine = listOfNotNull(
        AppInspectHelpers.formatApkSize(app.apkSizeBytes).takeIf(String::isNotEmpty),
        app.minSdkVersion?.let { "API $it" },
        app.versionName?.takeIf(String::isNotBlank)?.let { "v$it" },
    ).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .clickable(role = Role.Button, onClick = onInspectClick)
            .padding(vertical = AppDimens.CompactGap),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon by produceState<Bitmap?>(null, app.packageName, loadIcon, iconRevision) {
            value = loadIcon(app.packageName)
        }
        Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            val bitmap = icon
            if (bitmap != null) Image(bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
            else Icon(MiuixIcons.GridView, contentDescription = null, modifier = Modifier.size(20.dp), tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                style = MiuixTheme.textStyles.subtitle,
                maxLines = 1,
            )
            Text(
                text = app.packageName,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.footnote1,
                maxLines = 1,
            )
            if (metadataLine.isNotEmpty()) {
                Text(
                    text = metadataLine,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote1,
                    maxLines = 1,
                )
            }
        }
        Text(stringResource(app.statusLabelRes), style = MiuixTheme.textStyles.footnote1)
        AppActionMenu(
            app = app,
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
) {
    val entries = DropdownEntry(
        listOf(
            DropdownItem(text = stringResource(R.string.apps_action_inspect), onClick = onInspectClick),
            DropdownItem(text = stringResource(R.string.apps_action_copy_pkg), onClick = onCopyPackageClick),
            DropdownItem(text = stringResource(R.string.action_launch), enabled = app.enabled, onClick = { onLaunchClick(app.packageName) }),
            DropdownItem(text = stringResource(R.string.action_stop), enabled = app.enabled, onClick = { onStopClick(app.packageName) }),
            DropdownItem(text = stringResource(if (app.enabled) R.string.action_freeze else R.string.action_enable), onClick = { onSetEnabledClick(app, !app.enabled) }),
            DropdownItem(text = stringResource(R.string.action_export), onClick = { onExportClick(app.packageName) }),
            DropdownItem(text = stringResource(R.string.action_uninstall), onClick = { onUninstallClick(app.packageName) }),
        ),
    )
    OverlayIconDropdownMenu(entry = entries, modifier = Modifier.size(36.dp)) {
        Icon(
            imageVector = MiuixIcons.More,
            contentDescription = stringResource(R.string.apps_action_menu_desc),
            modifier = Modifier.size(18.dp),
        )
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
        is OperationStatus.Success -> Text(text = status.text, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, style = MiuixTheme.textStyles.footnote1)
        is OperationStatus.Failed -> Text(
            text = stringResource(R.string.device_status_error_format, status.text, status.suggestion),
            color = MiuixTheme.colorScheme.error,
            style = MiuixTheme.textStyles.footnote1,
        )
    }
}

@Preview(name = "应用管理 - 列表", showBackground = true, widthDp = 390)
@Composable
private fun AppsContentPreview() {
    AdbManagerTheme() {
        AppsContent(
            uiState = AppsUiState(
                apps = listOf(
                    AppInfo("com.android.tv.settings", "settings", true),
                    AppInfo("com.example.player", "player", false),
                ),
                operationStatus = OperationStatus.Success("已读取 2 个应用"),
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
