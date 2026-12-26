package com.sky22333.skyadb.ui.home

import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sky22333.skyadb.AppServices
import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.diagnostics.DiagnosticLogger
import com.sky22333.skyadb.diagnostics.UsbDiagnostics
import com.sky22333.skyadb.diagnostics.UsbStage
import com.sky22333.skyadb.model.AdbDevice
import com.sky22333.skyadb.model.AdbOperationResult
import com.sky22333.skyadb.model.OperationStatus
import com.sky22333.skyadb.repository.AdbRepository
import com.sky22333.skyadb.usb.UsbOtgActions
import com.sky22333.skyadb.usb.UsbOtgAttachment
import com.sky22333.skyadb.usb.UsbOtgHost
import com.sky22333.skyadb.usb.UsbOtgMode
import java.net.SocketTimeoutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Inject permission events locally. No permission dialog or real ADB connection is opened. */
@RunWith(AndroidJUnit4::class)
class UsbPermissionFlowTest {
    @Test fun denialRequiresRetryAndOnlyTheActiveDeviceCanDisconnect() = runBlocking {
        val actions = UsbOtgActions(UsbOtgHost(AppServices.context))
        val requests = mutableListOf<String>()
        actions.requestPermission = { requests += it }
        val connects = mutableListOf<String>()
        var active: String? = null
        val repository = object : AdbRepository by AppServices.adbRepository {
            override val recentDevices = MutableStateFlow(emptyList<AdbDevice>())
            override fun sessionKind() = if (active == null) AdbSessionKind.None else AdbSessionKind.UsbAdb
            override suspend fun connectUsbOtg(deviceName: String): AdbOperationResult<String> {
                connects += deviceName
                active = deviceName
                return AdbOperationResult.Success("test")
            }
            override suspend fun disconnectUsbIfActive(deviceName: String): Boolean {
                if (deviceName != active) return false
                active = null
                return true
            }
        }
        val devices = MutableStateFlow(listOf(UsbOtgAttachment("test", 1, 2, UsbOtgMode.Adb, false)))
        withTimeout(5_000) {
            withContext(Dispatchers.Main) {
                val home = HomeViewModel(repository, usbActions = actions, attachments = devices)
                try {
                    home.uiState.first { it.usbAttachments.isNotEmpty() }
                    repeat(2) { home.onUsbConnectClicked("test") }
                    assertEquals(listOf("test"), requests)
                    actions.onPermissionDenied("test")
                    home.uiState.first { it.operationStatus is OperationStatus.Failed }
                    actions.onPermissionGranted("test")
                    yield()
                    assertTrue(connects.isEmpty())
                    repeat(3) {
                        home.onUsbConnectClicked("test")
                        actions.onPermissionGranted("test")
                        home.uiState.first { it.canDisconnect }
                        actions.onDeviceDetached("other")
                        yield()
                        assertEquals("test", active)
                        actions.onDeviceDetached("test")
                        home.uiState.first { !it.canDisconnect }
                        assertNull(active)
                    }
                    assertEquals(3, connects.size)
                    assertEquals(4, requests.size)
                } finally {
                    home.viewModelScope.cancel()
                }
            }
        }
    }

    @Test fun timeoutLogHasNoRawErrorOrWifiAdvice() {
        val error = SocketTimeoutException("192.0.2.1 secret-token")
        val result = UsbDiagnostics(UsbStage.Handshake).failure(error)
        val log = DiagnosticLogger.logs.value.first()
        assertEquals(result.message, log.message)
        assertNull(log.target)
        assertNull(log.errorMessage)
        assertFalse(log.toString().contains("secret-token"))
        assertFalse(log.toString().contains("192.0.2.1"))
        for (word in listOf("Wi-Fi", "port", "端口", "連接埠")) {
            assertFalse(result.suggestion.contains(word, ignoreCase = true))
        }
    }
}
