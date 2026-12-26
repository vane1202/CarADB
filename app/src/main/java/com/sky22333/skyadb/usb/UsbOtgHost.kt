package com.sky22333.skyadb.usb

import com.sky22333.skyadb.diagnostics.TrialEvent
import com.sky22333.skyadb.diagnostics.TrialLog
import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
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
    private var suppressedZeroScans: Int = 0

    val attachments: StateFlow<List<UsbOtgAttachment>> = state.asStateFlow()
    val totalUsbDevices: StateFlow<Int> = totalDeviceCount.asStateFlow()

    fun refresh() {
        val rawDevices = usbManager.deviceList.values
        totalDeviceCount.value = rawDevices.size
        state.value = rawDevices
            .mapNotNull(::toAttachment)
            .sortedBy { it.deviceName }
        val adbCount = state.value.count { it.mode == UsbOtgMode.Adb }
        if (adbCount == 0 && lastLoggedAdbCount == 0) {
            suppressedZeroScans++
            return
        }
        if (suppressedZeroScans > 0 && adbCount > 0) {
            TrialLog.record(TrialEvent.SCAN, count = 0)
            suppressedZeroScans = 0
        }
        lastLoggedAdbCount = adbCount
        TrialLog.record(TrialEvent.SCAN, count = adbCount)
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
