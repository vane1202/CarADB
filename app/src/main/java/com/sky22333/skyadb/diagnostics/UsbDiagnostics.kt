package com.sky22333.skyadb.diagnostics

import androidx.annotation.StringRes
import com.sky22333.skyadb.R
import com.sky22333.skyadb.i18n.appString
import com.sky22333.skyadb.model.AdbOperationResult
import java.net.SocketTimeoutException

/** Kadb opens its USB transport lazily during feature negotiation. */
internal enum class UsbStage(@param:StringRes val title: Int, @param:StringRes val hint: Int) {
    Discovery(R.string.usb_stage_discovery, R.string.repo_usb_device_disconnected_suggestion),
    Mode(R.string.usb_stage_discovery, R.string.repo_usb_mode_unknown_suggestion),
    HostPermission(R.string.usb_stage_permission, R.string.repo_usb_permission_missing_suggestion),
    Interface(R.string.usb_stage_interface, R.string.usb_retry_interface),
    Handshake(R.string.usb_stage_handshake, R.string.usb_retry_adb),
    FirstCommand(R.string.usb_stage_command, R.string.usb_connection_hint),
    DeviceInfo(R.string.usb_stage_info, R.string.kadb_read_device_info_suggestion),
}

internal class UsbDiagnostics(initial: UsbStage) {
    @Volatile var stage = initial
        set(value) {
            complete()
            field = value
            stageStart = System.nanoTime()
            TrialLog.record(TrialEvent.STAGE, value)
        }
    private var stageStart = System.nanoTime()
    init { TrialLog.record(TrialEvent.STAGE, initial) }

    fun complete() {
        TrialLog.record(TrialEvent.OK, stage, (System.nanoTime() - stageStart) / 1_000_000)
    }

    private val startNanos = System.nanoTime()

    fun failure(
        cause: Throwable? = null,
        @StringRes reason: Int = when (cause) {
            is SocketTimeoutException -> R.string.usb_result_timeout
            is SecurityException -> R.string.usb_result_denied
            else -> R.string.kadb_usb_otg_connect_failed
        },
    ): AdbOperationResult.Failure {
        val failedAt = stage
        val event = when {
            cause is SocketTimeoutException -> TrialEvent.TIMEOUT
            cause is SecurityException || reason == R.string.home_usb_permission_denied ||
                reason == R.string.repo_usb_permission_missing -> TrialEvent.DENIED
            else -> TrialEvent.FAILED
        }
        TrialLog.record(event, failedAt, (System.nanoTime() - stageStart) / 1_000_000)
        val title = appString(failedAt.title)
        val elapsed = (System.nanoTime() - startNanos) / 1_000_000
        val message = appString(R.string.usb_failure_detail, title, appString(reason), elapsed)
        val hint = appString(failedAt.hint)
        // Never send raw exceptions, endpoints or bus paths to the diagnostic log.
        DiagnosticLogger.record(DiagnosticModule.UsbOtg, title, message = message, suggestion = hint)
        return AdbOperationResult.Failure(message, hint, cause)
    }
}
