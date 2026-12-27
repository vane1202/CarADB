package com.sky22333.skyadb.usb

import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import com.sky22333.skyadb.BuildConfig
import com.sky22333.skyadb.diagnostics.LogCategory
import com.sky22333.skyadb.diagnostics.LogLevel
import com.sky22333.skyadb.diagnostics.ReportContextTracker
import com.sky22333.skyadb.diagnostics.StructuredLogEntry
import com.sky22333.skyadb.diagnostics.StructuredLogStore
import com.sky22333.skyadb.diagnostics.TrialEvent
import com.sky22333.skyadb.diagnostics.TrialLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UsbOtgAttachment(
    val deviceName: String,
    val vendorId: Int,
    val productId: Int,
    val mode: UsbOtgMode,
    val hasPermission: Boolean,
)

class UsbOtgHost(context: Context) {
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private val state = MutableStateFlow<List<UsbOtgAttachment>>(emptyList())
    private val totalDeviceCount = MutableStateFlow(0)
    private var lastLoggedAdbCount: Int? = null
    private var lastLoggedSignature: List<UsbOtgAttachment>? = null
    private var suppressedZeroScans: Int = 0

    val attachments: StateFlow<List<UsbOtgAttachment>> = state.asStateFlow()
    val totalUsbDevices: StateFlow<Int> = totalDeviceCount.asStateFlow()

    fun refresh() {
        val rawDevices = usbManager.deviceList.values
        totalDeviceCount.value = rawDevices.size
        val nextAttachments = rawDevices
            .mapNotNull(::toAttachment)
            .sortedBy { it.deviceName }
        state.value = nextAttachments

        val adbCount = nextAttachments.count { it.mode == UsbOtgMode.Adb }
        // Deduplicate repeated USB enumeration scans when device list, mode, and permission state have not changed.
        if (lastLoggedSignature == nextAttachments) {
            return
        }
        if (adbCount == 0 && lastLoggedAdbCount == 0) {
            suppressedZeroScans++
            lastLoggedSignature = nextAttachments
            return
        }
        if (suppressedZeroScans > 0 && adbCount > 0) {
            TrialLog.record(TrialEvent.SCAN, count = 0)
            suppressedZeroScans = 0
        }
        lastLoggedSignature = nextAttachments
        lastLoggedAdbCount = adbCount
        TrialLog.record(TrialEvent.SCAN, count = adbCount)

        val now = System.currentTimeMillis()
        StructuredLogStore.record(
            StructuredLogEntry(
                id = "usb-scan-$now",
                sessionId = ReportContextTracker.currentSessionId() ?: "usb-host",
                category = LogCategory.USB,
                level = LogLevel.INFO,
                operation = "USB_ENUMERATION",
                startedAtMillis = now,
                endedAtMillis = now,
                durationMs = 0L,
                status = "CHANGED",
                reason = "adbCount=$adbCount, total=${rawDevices.size}, modes=${nextAttachments.joinToString(",") { "${it.mode.name}:perm=${it.hasPermission}" }.ifEmpty { "none" }}",
                clientVersion = BuildConfig.VERSION_NAME,
            ),
        )
    }

    fun getDevice(deviceName: String): UsbDevice? = usbManager.deviceList[deviceName]

    fun hasPermission(device: UsbDevice): Boolean = usbManager.hasPermission(device)

    fun requestPermission(device: UsbDevice, permissionIntent: android.app.PendingIntent) {
        usbManager.requestPermission(device, permissionIntent)
    }

    fun usbManager(): UsbManager = usbManager

    private fun toAttachment(device: UsbDevice): UsbOtgAttachment? {
        val mode = AndroidUsbInterface.modeOf(device) ?: return null
        return UsbOtgAttachment(
            deviceName = device.deviceName,
            vendorId = device.vendorId,
            productId = device.productId,
            mode = mode,
            hasPermission = usbManager.hasPermission(device),
        )
    }
}
