package com.sky22333.skyadb.ui.diagnostics

import com.sky22333.skyadb.diagnostics.DiagnosticLogger
import com.sky22333.skyadb.diagnostics.DiagnosticModule
import com.sky22333.skyadb.diagnostics.LogCategory
import com.sky22333.skyadb.diagnostics.LogLevel
import com.sky22333.skyadb.diagnostics.StructuredLogEntry
import com.sky22333.skyadb.diagnostics.StructuredLogStore
import com.sky22333.skyadb.diagnostics.TrialLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DiagnosticLogViewModelTest {
    private lateinit var testScope: CoroutineScope

    @Before
    fun setUp() {
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        StructuredLogStore.clear()
        DiagnosticLogger.clear()
        runBlocking { TrialLog.clear() }
    }

    @After
    fun tearDown() {
        StructuredLogStore.clear()
        DiagnosticLogger.clear()
        runBlocking { TrialLog.clear() }
        testScope.cancel()
    }

    @Test
    fun allLogsEmptyStateAndOpenClearDialogFeedback() {
        val vm = DiagnosticLogViewModel(workScopeOverride = testScope)
        assertEquals(0, vm.uiState.value.totalCount)
        assertEquals(0, vm.uiState.value.errorLogs.size)
        assertEquals(0, vm.uiState.value.structuredEntries.size)

        vm.openClearDialog()
        assertFalse(vm.uiState.value.showClearDialog)
        assertTrue(vm.uiState.value.notice.orEmpty().contains("为空"))
    }

    @Test
    fun onlyStructuredLogsPresentAndFilteredByLevel() {
        StructuredLogStore.record(
            StructuredLogEntry(
                id = "s-info",
                sessionId = "s-1",
                category = LogCategory.USB,
                level = LogLevel.INFO,
                operation = "USB_ENUMERATION",
                startedAtMillis = 1000L,
                endedAtMillis = 1005L,
                durationMs = 5L,
                status = "CHANGED",
                clientVersion = "1.0.0",
            ),
        )
        StructuredLogStore.record(
            StructuredLogEntry(
                id = "s-err",
                sessionId = "s-1",
                category = LogCategory.AI,
                level = LogLevel.ERROR,
                operation = "AI_REQUEST",
                startedAtMillis = 2000L,
                endedAtMillis = 2500L,
                durationMs = 500L,
                status = "FAILED",
                reason = "model=gpt-test, ip=192.168.1.99, token=sk-secret123456",
                clientVersion = "1.0.0",
            ),
        )

        val vm = DiagnosticLogViewModel(workScopeOverride = testScope)
        assertEquals(2, vm.uiState.value.totalCount)
        assertEquals(0, vm.uiState.value.errorLogs.size)
        assertEquals(2, vm.uiState.value.filteredStructuredEntries.size)

        vm.setLevelFilter(LogLevel.ERROR)
        assertEquals(1, vm.uiState.value.filteredStructuredEntries.size)
        assertEquals("s-err", vm.uiState.value.filteredStructuredEntries.first().id)

        vm.setLevelFilter(LogLevel.INFO)
        assertEquals(1, vm.uiState.value.filteredStructuredEntries.size)
        assertEquals("s-info", vm.uiState.value.filteredStructuredEntries.first().id)
    }

    @Test
    fun onlyErrorLogsPresentAndUnifiedRedactedExportSanitizesSensitiveData() = runBlocking {
        DiagnosticLogger.record(
            module = DiagnosticModule.WifiAdb,
            operation = "连接设备",
            target = "192.168.10.25:5555",
            message = "连接失败 sk-mysecretkey12345",
            suggestion = "请检查网络",
        )

        val vm = DiagnosticLogViewModel(workScopeOverride = testScope)
        assertEquals(1, vm.uiState.value.errorLogs.size)
        assertEquals(1, vm.uiState.value.totalCount)

        val txt = vm.buildAllRedactedTxt()
        assertFalse(txt.contains("192.168.10.25"))
        assertFalse(txt.contains("sk-mysecretkey12345"))
        assertTrue(txt.contains("[IP]"))
        assertTrue(txt.contains("[KEY]"))

        val json = vm.buildAllRedactedJson()
        assertFalse(json.contains("192.168.10.25"))
        assertFalse(json.contains("sk-mysecretkey12345"))
    }

    @Test
    fun scopedClearCancelAndSelectiveErrorClearWorkCorrectly() = runBlocking {
        StructuredLogStore.record(
            StructuredLogEntry(
                id = "s-1",
                sessionId = "s-1",
                category = LogCategory.POLICY,
                level = LogLevel.INFO,
                operation = "POLICY_READ",
                startedAtMillis = 1000L,
                endedAtMillis = 1010L,
                durationMs = 10L,
                status = "SUCCESS",
                clientVersion = "1.0.0",
            ),
        )
        DiagnosticLogger.record(
            module = DiagnosticModule.Shell,
            operation = "执行命令",
            message = "超时",
            suggestion = "重试",
        )

        val vm = DiagnosticLogViewModel(workScopeOverride = testScope)
        vm.openClearDialog()
        assertTrue(vm.uiState.value.showClearDialog)

        // Cancel clear preserves all logs and sets cancel notice
        vm.dismissClearDialog(cancelled = true)
        assertFalse(vm.uiState.value.showClearDialog)
        assertEquals(2, vm.uiState.value.totalCount)
        assertTrue(vm.uiState.value.notice.orEmpty().contains("取消"))

        // Selectively clear only error logs (uncheck structured logs)
        vm.openClearDialog()
        vm.toggleClearStructured()
        vm.toggleBackupBeforeClear()
        vm.executeClear()

        assertEquals(0, vm.uiState.value.errorLogs.size)
        // Structured log keeps original entry + 1 audit entry for cleared errors
        assertEquals(2, vm.uiState.value.structuredEntries.size)
        assertEquals(LogCategory.AUDIT, vm.uiState.value.structuredEntries.first().category)
        assertEquals(0, TrialLog.verifyPersistedCount())
    }
}
