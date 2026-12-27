package com.sky22333.skyadb.ui.diagnostics

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sky22333.skyadb.diagnostics.DiagnosticLog
import com.sky22333.skyadb.diagnostics.DiagnosticLogger
import com.sky22333.skyadb.diagnostics.LogLevel
import com.sky22333.skyadb.diagnostics.StructuredLogEntry
import com.sky22333.skyadb.diagnostics.StructuredLogFilter
import com.sky22333.skyadb.diagnostics.StructuredLogStore
import com.sky22333.skyadb.diagnostics.TrialLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DiagnosticLogUiState(
    val trialCount: Int = 0,
    val trialFailed: Boolean = false,
    val structuredEntries: List<StructuredLogEntry> = emptyList(),
    val filteredStructuredEntries: List<StructuredLogEntry> = emptyList(),
    val errorLogs: List<DiagnosticLog> = emptyList(),
    val levelFilter: LogLevel? = null,
    val busy: Boolean = false,
    val notice: String? = null,
    val noticeIsError: Boolean = false,
    val showClearDialog: Boolean = false,
    val clearTrialChecked: Boolean = true,
    val clearStructuredChecked: Boolean = true,
    val clearErrorsChecked: Boolean = true,
    val backupBeforeClear: Boolean = true,
) {
    val totalCount: Int
        get() = trialCount + structuredEntries.size + errorLogs.size

    val selectedClearCount: Int
        get() = (if (clearTrialChecked) trialCount else 0) +
            (if (clearStructuredChecked) structuredEntries.size else 0) +
            (if (clearErrorsChecked) errorLogs.size else 0)
}

class DiagnosticLogViewModel(
    private val workScopeOverride: CoroutineScope? = null,
) : ViewModel() {
    private val workScope: CoroutineScope
        get() = workScopeOverride ?: viewModelScope

    val logs: StateFlow<List<DiagnosticLog>> = DiagnosticLogger.logs

    private val localState = MutableStateFlow(DiagnosticLogUiState())

    val uiState: StateFlow<DiagnosticLogUiState> = combine(
        TrialLog.status,
        StructuredLogStore.entries,
        DiagnosticLogger.logs,
        localState,
    ) { trial, structured, errors, local ->
        val filtered = StructuredLogStore.filter(StructuredLogFilter(level = local.levelFilter))
        local.copy(
            trialCount = trial.count,
            trialFailed = trial.failed,
            structuredEntries = structured,
            filteredStructuredEntries = filtered,
            errorLogs = errors,
        )
    }.stateIn(
        scope = workScope,
        started = SharingStarted.Eagerly,
        initialValue = DiagnosticLogUiState(
            trialCount = TrialLog.status.value.count,
            trialFailed = TrialLog.status.value.failed,
            structuredEntries = StructuredLogStore.entries.value,
            filteredStructuredEntries = StructuredLogStore.entries.value,
            errorLogs = DiagnosticLogger.logs.value,
        ),
    )

    fun setLevelFilter(level: LogLevel?) {
        localState.value = localState.value.copy(levelFilter = level)
    }

    fun clear() {
        DiagnosticLogger.clear()
    }

    fun showNotice(message: String, isError: Boolean = false) {
        localState.value = localState.value.copy(notice = message, noticeIsError = isError)
    }

    fun openClearDialog() {
        val current = uiState.value
        if (current.totalCount == 0) {
            showNotice("当前三类日志均为空，无需清理。", isError = false)
            return
        }
        localState.value = localState.value.copy(
            showClearDialog = true,
            clearTrialChecked = current.trialCount > 0,
            clearStructuredChecked = current.structuredEntries.isNotEmpty(),
            clearErrorsChecked = current.errorLogs.isNotEmpty(),
        )
    }

    fun dismissClearDialog(cancelled: Boolean = false) {
        localState.value = localState.value.copy(
            showClearDialog = false,
            notice = if (cancelled) "已取消清理操作。" else localState.value.notice,
            noticeIsError = if (cancelled) false else localState.value.noticeIsError,
        )
    }

    fun toggleClearTrial() {
        localState.value = localState.value.copy(clearTrialChecked = !localState.value.clearTrialChecked)
    }

    fun toggleClearStructured() {
        localState.value = localState.value.copy(clearStructuredChecked = !localState.value.clearStructuredChecked)
    }

    fun toggleClearErrors() {
        localState.value = localState.value.copy(clearErrorsChecked = !localState.value.clearErrorsChecked)
    }

    fun toggleBackupBeforeClear() {
        localState.value = localState.value.copy(backupBeforeClear = !localState.value.backupBeforeClear)
    }

    suspend fun buildAllRedactedTxt(filter: StructuredLogFilter = StructuredLogFilter(level = localState.value.levelFilter)): String {
        val trialEntries = TrialLog.readAllEntries()
        return StructuredLogStore.exportAllRedactedTxt(
            trialEntries = trialEntries,
            errorLogs = DiagnosticLogger.logs.value,
            filter = filter,
        )
    }

    suspend fun buildAllRedactedJson(filter: StructuredLogFilter = StructuredLogFilter(level = localState.value.levelFilter)): String {
        val trialEntries = TrialLog.readAllEntries()
        return StructuredLogStore.exportAllRedactedJson(
            trialEntries = trialEntries,
            errorLogs = DiagnosticLogger.logs.value,
            filter = filter,
        )
    }

    fun exportToUri(context: Context, uri: Uri, formatLabel: String, isJson: Boolean) {
        if (localState.value.busy) return
        localState.value = localState.value.copy(busy = true)
        workScope.launch {
            try {
                val content = if (isJson) buildAllRedactedJson() else buildAllRedactedTxt()
                withContext(Dispatchers.IO) {
                    val out = requireNotNull(context.contentResolver.openOutputStream(uri, "wt")) {
                        "无法打开目标导出文件"
                    }
                    out.bufferedWriter(Charsets.UTF_8).use { it.write(content) }
                }
                localState.value = localState.value.copy(
                    busy = false,
                    notice = "已导出脱敏 $formatLabel 诊断日志。",
                    noticeIsError = false,
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                localState.value = localState.value.copy(
                    busy = false,
                    notice = "导出 $formatLabel 失败：${e.message ?: "写入异常"}",
                    noticeIsError = true,
                )
            }
        }
    }

    fun executeClear(context: Context? = null, backupUri: Uri? = null) {
        val current = uiState.value
        if (current.busy) return
        if (current.selectedClearCount == 0) {
            showNotice("请至少选择一项有记录的日志范围。", isError = true)
            return
        }
        val clearTrial = current.clearTrialChecked && current.trialCount > 0
        val clearStructured = current.clearStructuredChecked && current.structuredEntries.isNotEmpty()
        val clearErrors = current.clearErrorsChecked && current.errorLogs.isNotEmpty()
        val doBackup = current.backupBeforeClear && backupUri != null && context != null

        localState.value = localState.value.copy(busy = true, showClearDialog = false)
        workScope.launch {
            try {
                var backedUp = false
                if (doBackup) {
                    val txt = buildAllRedactedTxt(StructuredLogFilter())
                    withContext(Dispatchers.IO) {
                        val out = requireNotNull(context.contentResolver.openOutputStream(backupUri, "wt")) {
                            "无法打开备份文件"
                        }
                        out.bufferedWriter(Charsets.UTF_8).use { it.write(txt) }
                    }
                    backedUp = true
                }

                var deletedTrial = 0
                var trialPersistedAfter = 0
                if (clearTrial) {
                    deletedTrial = TrialLog.clear()
                    trialPersistedAfter = TrialLog.verifyPersistedCount()
                    StructuredLogStore.recordAudit(
                        operation = "MANUAL_LOG_CLEAR_TRIAL",
                        clearedCount = deletedTrial,
                        backedUp = backedUp,
                        success = trialPersistedAfter == 0,
                    )
                }

                var deletedErrors = 0
                if (clearErrors) {
                    deletedErrors = DiagnosticLogger.logs.value.size
                    DiagnosticLogger.clear()
                    StructuredLogStore.recordAudit(
                        operation = "MANUAL_LOG_CLEAR_ERRORS",
                        clearedCount = deletedErrors,
                        backedUp = backedUp,
                        success = DiagnosticLogger.logs.value.isEmpty(),
                    )
                }

                var deletedStructured = 0
                if (clearStructured) {
                    deletedStructured = StructuredLogStore.clearWithAudit(backedUp = backedUp)
                }

                val summary = buildString {
                    append("清理完成：")
                    val parts = buildList {
                        if (clearTrial) add("实车测试 $deletedTrial 条（持久化校验剩余 $trialPersistedAfter 条）")
                        if (clearStructured) add("结构化 $deletedStructured 条（已记审计事件）")
                        if (clearErrors) add("错误日志 $deletedErrors 条")
                    }
                    append(parts.joinToString("，"))
                    if (backedUp) append("；已先导出备份")
                }
                localState.value = localState.value.copy(
                    busy = false,
                    notice = summary,
                    noticeIsError = trialPersistedAfter != 0,
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                localState.value = localState.value.copy(
                    busy = false,
                    notice = "清理失败：${e.message ?: "操作异常"}",
                    noticeIsError = true,
                )
            }
        }
    }
}
