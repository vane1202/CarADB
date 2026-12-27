package com.sky22333.skyadb.ui.diagnostics

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sky22333.skyadb.BuildConfig
import com.sky22333.skyadb.R
import com.sky22333.skyadb.diagnostics.StructuredLogStore
import com.sky22333.skyadb.diagnostics.TrialLog
import com.sky22333.skyadb.ui.components.Button
import com.sky22333.skyadb.ui.components.CarAdbCard
import com.sky22333.skyadb.ui.components.FlatButton
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
internal fun TrialSummaryCard(onViewDiagnosticsClick: () -> Unit) {
    val state by TrialLog.status.collectAsState()
    val colors = CarAdbTheme.colors
    val statusText = when {
        !BuildConfig.DEBUG -> "仅 Debug 构建记录实车调试事件"
        state.failed -> "记录写入异常（时间线可能不完整）"
        state.count > 0 -> "实车记录正常"
        else -> "等待采集连接与诊断事件"
    }
    CarAdbCard {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "实车日志 · ${state.count} 条",
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                )
                Text(
                    text = statusText,
                    style = MiuixTheme.textStyles.footnote1,
                    color = if (state.failed) colors.danger else colors.text2,
                )
            }
            FlatButton(onClick = onViewDiagnosticsClick, primary = true) {
                Text("查看日志")
            }
        }
    }
}

@Composable
internal fun TrialPanel(details: Boolean = false) {
    if (!BuildConfig.DEBUG) return
    val state by TrialLog.status.collectAsState()
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    var clearAfterExport by remember { mutableStateOf(false) }

    fun save(uri: Uri?, thenClear: Boolean = false) {
        busy = true
        scope.launch {
            try {
                val name = TrialLog.export(uri)
                if (thenClear) {
                    val deleted = TrialLog.clear()
                    StructuredLogStore.recordAudit(
                        operation = "MANUAL_LOG_CLEAR_TRIAL",
                        clearedCount = deleted,
                        backedUp = true,
                        success = true,
                    )
                    message = resources.getString(R.string.trial_exported_and_cleared, name)
                } else {
                    message = if (uri == null) resources.getString(R.string.trial_saved, name)
                        else resources.getString(R.string.trial_done)
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (thenClear) {
                    StructuredLogStore.recordAudit(
                        operation = "MANUAL_LOG_CLEAR_TRIAL",
                        clearedCount = 0,
                        backedUp = false,
                        success = false,
                    )
                }
                message = resources.getString(R.string.trial_error)
            } finally {
                busy = false
                clearAfterExport = false
            }
        }
    }

    fun clearOnly() {
        busy = true
        scope.launch {
            try {
                val deleted = TrialLog.clear()
                StructuredLogStore.recordAudit(
                    operation = "MANUAL_LOG_CLEAR_TRIAL",
                    clearedCount = deleted,
                    backedUp = false,
                    success = true,
                )
                message = resources.getString(R.string.trial_cleared_count, deleted)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                StructuredLogStore.recordAudit(
                    operation = "MANUAL_LOG_CLEAR_TRIAL",
                    clearedCount = 0,
                    backedUp = false,
                    success = false,
                )
                message = resources.getString(R.string.trial_clear_error)
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) {
        if (it != null) save(it, thenClear = clearAfterExport) else clearAfterExport = false
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.trial_title), stringResource(R.string.trial_count, state.count))
        if (state.failed) Text(stringResource(R.string.trial_warning))
        if (details) state.recent.forEach { Text(it, style = MiuixTheme.textStyles.body2) }
        Button(modifier = Modifier.fillMaxWidth(), enabled = !busy && state.count > 0, onClick = {
            clearAfterExport = false
            if (Build.VERSION.SDK_INT >= 29) save(null) else picker.launch(TrialLog.filename())
        }) { Text(stringResource(if (busy) R.string.trial_busy else R.string.trial_export)) }
        FlatButton(
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy && state.count > 0,
            onClick = { showClearConfirm = true },
        ) {
            Text(stringResource(R.string.trial_clear_button), color = MiuixTheme.colorScheme.error)
        }
        if (message.isNotEmpty()) Text(message, color = MiuixTheme.colorScheme.primary)
    }

    WindowDialog(
        show = showClearConfirm,
        onDismissRequest = { showClearConfirm = false },
        title = stringResource(R.string.trial_clear_dialog_title),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.trial_clear_dialog_message, state.count),
                style = MiuixTheme.textStyles.body2,
            )
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    showClearConfirm = false
                    if (Build.VERSION.SDK_INT >= 29) {
                        save(null, thenClear = true)
                    } else {
                        clearAfterExport = true
                        picker.launch(TrialLog.filename())
                    }
                },
            ) {
                Text(stringResource(R.string.trial_clear_export_first))
            }
            FlatButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    showClearConfirm = false
                    clearOnly()
                },
            ) {
                Text(stringResource(R.string.trial_clear_confirm_only), color = MiuixTheme.colorScheme.error)
            }
            FlatButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { showClearConfirm = false },
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    }
}
