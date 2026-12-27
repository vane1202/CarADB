package com.sky22333.skyadb.usb

enum class UsbConnectionPhase {
    DISCONNECTED,
    DETECTING,
    REQUESTING_PERMISSION,
    ADB_AUTHORIZING,
    CONNECTED,
    COLLECTING,
    READY,
    ERROR,
    CANCELLED,
    RECONNECTING,
}

data class UsbConnectionSnapshot(
    val sessionId: Long,
    val deviceName: String?,
    val phase: UsbConnectionPhase,
    val reason: String? = null,
) {
    val isBusy: Boolean
        get() = phase == UsbConnectionPhase.DETECTING ||
            phase == UsbConnectionPhase.REQUESTING_PERMISSION ||
            phase == UsbConnectionPhase.ADB_AUTHORIZING ||
            phase == UsbConnectionPhase.RECONNECTING
}

/**
 * Pure-Kotlin state machine for USB OTG permission and ADB session lifecycle.
 * Prevents duplicate concurrent attempts and isolates stale callbacks by [sessionId].
 */
class UsbConnectionStateMachine {
    private var nextSessionId: Long = 1L
    var current: UsbConnectionSnapshot = UsbConnectionSnapshot(
        sessionId = 0L,
        deviceName = null,
        phase = UsbConnectionPhase.DISCONNECTED,
    )
        private set

    fun beginDetection(deviceName: String): Long? {
        if (current.isBusy && current.deviceName == deviceName) return null
        val sid = nextSessionId++
        current = UsbConnectionSnapshot(
            sessionId = sid,
            deviceName = deviceName,
            phase = UsbConnectionPhase.DETECTING,
        )
        return sid
    }

    fun requestPermission(sessionId: Long): Boolean {
        if (current.sessionId != sessionId) return false
        current = current.copy(phase = UsbConnectionPhase.REQUESTING_PERMISSION, reason = null)
        return true
    }

    fun beginAdbAuthorizing(sessionId: Long): Boolean {
        if (current.sessionId != sessionId) return false
        current = current.copy(phase = UsbConnectionPhase.ADB_AUTHORIZING, reason = null)
        return true
    }

    fun markConnected(sessionId: Long): Boolean {
        if (current.sessionId != sessionId) return false
        current = current.copy(phase = UsbConnectionPhase.CONNECTED, reason = null)
        return true
    }

    fun markCollecting(sessionId: Long): Boolean {
        if (current.sessionId != sessionId) return false
        current = current.copy(phase = UsbConnectionPhase.COLLECTING, reason = null)
        return true
    }

    fun markReady(sessionId: Long): Boolean {
        if (current.sessionId != sessionId) return false
        current = current.copy(phase = UsbConnectionPhase.READY, reason = null)
        return true
    }

    fun markError(sessionId: Long, reason: String): Boolean {
        if (current.sessionId != sessionId) return false
        current = current.copy(phase = UsbConnectionPhase.ERROR, reason = reason)
        return true
    }

    fun markCancelled(sessionId: Long, reason: String): Boolean {
        if (current.sessionId != sessionId) return false
        current = current.copy(phase = UsbConnectionPhase.CANCELLED, reason = reason)
        return true
    }

    fun onDetached(deviceName: String): Boolean {
        if (current.deviceName != deviceName) return false
        current = UsbConnectionSnapshot(
            sessionId = current.sessionId,
            deviceName = null,
            phase = UsbConnectionPhase.DISCONNECTED,
            reason = "USB detached",
        )
        return true
    }
}
