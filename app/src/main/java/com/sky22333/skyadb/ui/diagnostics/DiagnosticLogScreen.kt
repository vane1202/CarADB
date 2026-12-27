package com.sky22333.skyadb.ui.diagnostics

import android.content.ClipData
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sky22333.skyadb.R
import com.sky22333.skyadb.diagnostics.DiagnosticFormatter
import com.sky22333.skyadb.diagnostics.DiagnosticLog
import com.sky22333.skyadb.diagnostics.LogLevel
import com.sky22333.skyadb.diagnostics.StructuredLogEntry
import com.sky22333.skyadb.diagnostics.TrialLog
import com.sky22333.skyadb.ui.components.CarAdbCard
import com.sky22333.skyadb.ui.components.EmptyState
import com.sky22333.skyadb.ui.components.FlatButton
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as TopAppBar
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.SwitchDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.menu.OverlayIconDropdownMenu
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun DiagnosticLogScreen(
    bottomPadding: Dp = 0.dp,
    onBackClick: () -> Unit,
    viewModel: DiagnosticLogViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exportTxtPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            viewModel.exportToUri(context, uri, formatLabel = "TXT", isJson = false)
        } else {
            viewModel.showNotice("已取消导出 TXT。", isError = false)
        }
    }
    val exportJsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            viewModel.exportToUri(context, uri, formatLabel = "JSON", isJson = true)
        } else {
            viewModel.showNotice("已取消导出 JSON。", isError = false)
        }
    }
    val clearBackupPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            viewModel.executeClear(context = context, backupUri = uri)
        } else {
            viewModel.showNotice("已取消清理前备份，未执行清理。", isError = false)
        }
    }

    DiagnosticLogContent(
        bottomPadding = bottomPadding,
        uiState = uiState,
        onBackClick = onBackClick,
        onCopyAllClick = {
            if (uiState.totalCount == 0) {
                viewModel.showNotice("当前三类日志均为空，无可复制内容。", isError = false)
                return@DiagnosticLogContent
            }
            scope.launch {
                try {
                    val text = viewModel.buildAllRedactedTxt()
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("caradb-all-logs", text)))
                    viewModel.showNotice("已复制全部脱敏日志（共 ${uiState.totalCount} 条）。", isError = false)
                    Toast.makeText(context, "已复制全部脱敏日志", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    viewModel.showNotice("复制失败：${e.message ?: "未知错误"}", isError = true)
                }
            }
        },
        onExportTxtClick = {
            if (uiState.totalCount == 0) {
                viewModel.showNotice("当前三类日志均为空，无可导出内容。", isError = false)
            } else {
                exportTxtPicker.launch(TrialLog.filename())
            }
        },
        onExportJsonClick = {
            if (uiState.totalCount == 0) {
                viewModel.showNotice("当前三类日志均为空，无可导出内容。", isError = false)
            } else {
                exportJsonPicker.launch(TrialLog.filename().replace(".txt", ".json"))
            }
        },
        onOpenClearClick = viewModel::openClearDialog,
        onLevelFilterChange = viewModel::setLevelFilter,
    )

    if (uiState.showClearDialog) {
        ClearLogsDialog(
            uiState = uiState,
            onToggleTrial = viewModel::toggleClearTrial,
            onToggleStructured = viewModel::toggleClearStructured,
            onToggleErrors = viewModel::toggleClearErrors,
            onToggleBackup = viewModel::toggleBackupBeforeClear,
            onConfirm = {
                if (uiState.backupBeforeClear) {
                    clearBackupPicker.launch(TrialLog.filename())
                } else {
                    viewModel.executeClear()
                }
            },
            onDismiss = { viewModel.dismissClearDialog(cancelled = true) },
        )
    }
}

@Composable
internal fun DiagnosticLogContent(
    bottomPadding: Dp = 0.dp,
    uiState: DiagnosticLogUiState,
    onBackClick: () -> Unit,
    onCopyAllClick: () -> Unit,
    onExportTxtClick: () -> Unit,
    onExportJsonClick: () -> Unit,
    onOpenClearClick: () -> Unit,
    onLevelFilterChange: (LogLevel?) -> Unit,
) {
    val dsColors = CarAdbTheme.colors
    val hasAnyLog = uiState.totalCount > 0

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = stringResource(R.string.settings_diagnostics_title),
            color = MiuixTheme.colorScheme.background,
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(MiuixIcons.Back, contentDescription = stringResource(R.string.action_back))
                }
            },
            actions = {
                val menuEntries = DropdownEntry(
                    listOf(
                        DropdownItem(
                            text = "复制全部脱敏日志",
                            enabled = hasAnyLog && !uiState.busy,
                            onClick = onCopyAllClick,
                        ),
                        DropdownItem(
                            text = "导出脱敏 TXT",
                            enabled = hasAnyLog && !uiState.busy,
                            onClick = onExportTxtClick,
                        ),
                        DropdownItem(
                            text = "导出脱敏 JSON",
                            enabled = hasAnyLog && !uiState.busy,
                            onClick = onExportJsonClick,
                        ),
                        DropdownItem(
                            text = "清理日志…",
                            enabled = hasAnyLog && !uiState.busy,
                            onClick = onOpenClearClick,
                        ),
                    ),
                )
                OverlayIconDropdownMenu(
                    entry = menuEntries,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = MiuixIcons.More,
                        contentDescription = "更多日志操作",
                        modifier = Modifier.size(20.dp),
                    )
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
            // 1. Unified Log Summary & Action Feedback Card
            item {
                CarAdbCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = "诊断日志总览（共 ${uiState.totalCount} 条）",
                            description = "统一管理实车测试记录、结构化诊断日志与最近错误日志，所有复制与导出均已脱敏。",
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LogStatPill(
                                label = "实车测试",
                                count = uiState.trialCount,
                                isAlert = uiState.trialFailed,
                                modifier = Modifier.weight(1f),
                            )
                            LogStatPill(
                                label = "结构化日志",
                                count = uiState.structuredEntries.size,
                                modifier = Modifier.weight(1f),
                            )
                            LogStatPill(
                                label = "错误日志",
                                count = uiState.errorLogs.size,
                                isAlert = uiState.errorLogs.isNotEmpty(),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (!uiState.notice.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (uiState.noticeIsError) dsColors.dangerContainer else dsColors.accentContainer)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = uiState.notice,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = if (uiState.noticeIsError) dsColors.danger else dsColors.accentText,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlatButton(
                                onClick = onCopyAllClick,
                                enabled = hasAnyLog && !uiState.busy,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("复制全部")
                            }
                            FlatButton(
                                onClick = onExportTxtClick,
                                enabled = hasAnyLog && !uiState.busy,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("导出 TXT")
                            }
                            FlatButton(
                                onClick = onOpenClearClick,
                                enabled = hasAnyLog && !uiState.busy,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("清理…", color = if (hasAnyLog) dsColors.danger else dsColors.text3)
                            }
                        }
                    }
                }
            }

            // 2. Field-test Trial Panel
            item { TrialPanel(details = true) }

            // 3. Structured Diagnostic Logs (Filter + Detail List)
            item {
                CarAdbCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = "结构化诊断日志（${uiState.filteredStructuredEntries.size} / ${uiState.structuredEntries.size} 条）",
                            description = "按日志级别筛选结构化事件详情（已排除密钥、IP、VIN 等敏感标识）。",
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlatButton(onClick = { onLevelFilterChange(null) }, primary = uiState.levelFilter == null) { Text("全部") }
                            FlatButton(onClick = { onLevelFilterChange(LogLevel.INFO) }, primary = uiState.levelFilter == LogLevel.INFO) { Text("INFO") }
                            FlatButton(onClick = { onLevelFilterChange(LogLevel.WARN) }, primary = uiState.levelFilter == LogLevel.WARN) { Text("WARN") }
                            FlatButton(onClick = { onLevelFilterChange(LogLevel.ERROR) }, primary = uiState.levelFilter == LogLevel.ERROR) { Text("ERROR") }
                        }
                    }
                }
            }

            if (uiState.filteredStructuredEntries.isEmpty()) {
                item {
                    EmptyState(
                        title = if (uiState.structuredEntries.isEmpty()) "暂无结构化诊断日志" else "暂无符合该级别的结构化日志",
                        message = "连接握手、车型采集、AI 请求与全屏策略操作会自动记录在此。",
                    )
                }
            } else {
                items(uiState.filteredStructuredEntries, key = { it.id }) { entry ->
                    StructuredLogRow(entry = entry)
                }
            }

            // 4. Recent Error Logs (explicit message when empty)
            item {
                SectionHeader(
                    title = stringResource(R.string.diagnostics_recent_errors_title),
                    description = stringResource(R.string.diagnostics_count_format, uiState.errorLogs.size),
                )
            }
            if (uiState.errorLogs.isEmpty()) {
                item {
                    EmptyState(
                        title = "暂无错误日志",
                        message = "当前仅表示未记录到异常错误，实车测试记录与结构化诊断日志请查看上方分区。",
                    )
                }
            } else {
                items(uiState.errorLogs, key = { it.id }) { log ->
                    DiagnosticLogRow(log)
                }
            }
        }
    }
}

@Composable
private fun LogStatPill(
    label: String,
    count: Int,
    isAlert: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(AppDimens.ControlRadius))
            .background(if (isAlert) colors.dangerContainer else colors.surface2)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = if (isAlert) colors.danger else colors.text2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "$count 条",
            fontFamily = FontFamily.Monospace,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isAlert) colors.danger else colors.text,
        )
    }
}

@Composable
private fun StructuredLogRow(entry: StructuredLogEntry) {
    val colors = CarAdbTheme.colors
    val (levelFg, levelBg) = when (entry.level) {
        LogLevel.INFO -> colors.info to colors.infoContainer
        LogLevel.WARN -> colors.warning to colors.warningContainer
        LogLevel.ERROR -> colors.danger to colors.dangerContainer
    }
    CarAdbCard(
        borderColor = if (entry.level == LogLevel.ERROR) colors.danger.copy(alpha = 0.35f) else null,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(AppDimens.PillRadius))
                            .background(levelBg)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "${entry.category.name}/${entry.level.name}",
                            color = levelFg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = entry.operation,
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${entry.status} · ${entry.durationMs}ms",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = colors.text2,
                )
            }
            Text(
                text = "会话=${entry.sessionId} · 车型=${entry.vehicleProfile ?: "GENERIC"}",
                style = MiuixTheme.textStyles.footnote1,
                fontFamily = FontFamily.Monospace,
                color = colors.text2,
            )
            entry.reason?.takeIf { it.isNotBlank() }?.let { reason ->
                Text(
                    text = reason,
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.text,
                )
            }
            Text(
                text = DiagnosticFormatter.formatTime(entry.startedAtMillis),
                style = MiuixTheme.textStyles.footnote2,
                fontFamily = FontFamily.Monospace,
                color = colors.text3,
            )
        }
    }
}

@Composable
private fun ClearLogsDialog(
    uiState: DiagnosticLogUiState,
    onToggleTrial: () -> Unit,
    onToggleStructured: () -> Unit,
    onToggleErrors: () -> Unit,
    onToggleBackup: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    WindowDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = "选择清理日志范围",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "请勾选要清理的日志类型；清理操作不可撤销，建议先备份脱敏报告。",
                style = MiuixTheme.textStyles.footnote1,
                color = colors.text2,
            )
            ClearScopeRow(
                label = "实车测试记录（${uiState.trialCount} 条）",
                checked = uiState.clearTrialChecked && uiState.trialCount > 0,
                enabled = uiState.trialCount > 0,
                onToggle = onToggleTrial,
            )
            ClearScopeRow(
                label = "结构化诊断日志（${uiState.structuredEntries.size} 条）",
                checked = uiState.clearStructuredChecked && uiState.structuredEntries.isNotEmpty(),
                enabled = uiState.structuredEntries.isNotEmpty(),
                onToggle = onToggleStructured,
            )
            ClearScopeRow(
                label = "最近错误日志（${uiState.errorLogs.size} 条）",
                checked = uiState.clearErrorsChecked && uiState.errorLogs.isNotEmpty(),
                enabled = uiState.errorLogs.isNotEmpty(),
                onToggle = onToggleErrors,
            )
            ClearScopeRow(
                label = "清理前先导出脱敏 TXT 备份",
                checked = uiState.backupBeforeClear,
                enabled = uiState.selectedClearCount > 0,
                onToggle = onToggleBackup,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlatButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("取消")
                }
                FlatButton(
                    onClick = onConfirm,
                    enabled = uiState.selectedClearCount > 0 && !uiState.busy,
                    primary = true,
                    modifier = Modifier.weight(1.3f),
                ) {
                    Text("确认清理 (${uiState.selectedClearCount})")
                }
            }
        }
    }
}

@Composable
private fun ClearScopeRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface2)
            .clickable(enabled = enabled, onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = if (enabled) colors.text else colors.text3,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Switch(
            checked = checked,
            onCheckedChange = { if (enabled) onToggle() },
            enabled = enabled,
            colors = SwitchDefaults.switchColors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent,
            ),
        )
    }
}

@Composable
private fun DiagnosticLogRow(log: DiagnosticLog) {
    val dsColors = CarAdbTheme.colors
    CarAdbCard(borderColor = dsColors.danger.copy(alpha = 0.30f)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "${stringResource(log.module.labelRes)} · ${log.operation}",
                style = MiuixTheme.textStyles.subtitle,
            )
            log.target?.let {
                Text(
                    text = it,
                    color = dsColors.text2,
                    style = MiuixTheme.textStyles.footnote1.copy(fontFamily = FontFamily.Monospace),
                )
            }
            Text(
                text = log.message,
                color = dsColors.danger,
                style = MiuixTheme.textStyles.body2,
            )
            Text(
                text = log.suggestion,
                color = dsColors.text2,
                style = MiuixTheme.textStyles.footnote1,
            )
            log.errorMessage?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    color = dsColors.text3,
                    style = MiuixTheme.textStyles.footnote1.copy(fontFamily = FontFamily.Monospace),
                )
            }
            Text(
                text = DiagnosticFormatter.formatTime(log.timeMillis),
                color = dsColors.text3,
                style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
            )
        }
    }
}
