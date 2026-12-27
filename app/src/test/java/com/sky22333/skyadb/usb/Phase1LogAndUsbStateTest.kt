package com.sky22333.skyadb.usb

import com.sky22333.skyadb.diagnostics.TrialLog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase1LogAndUsbStateTest {
    @Test
    fun usbStateMachineEnforcesSessionIsolationAndLifecycleTransitions() {
        val sm = UsbConnectionStateMachine()
        assertEquals(UsbConnectionPhase.DISCONNECTED, sm.current.phase)

        val sid1 = sm.beginDetection("/dev/bus/usb/001/002")
        assertNotNull(sid1)
        assertEquals(UsbConnectionPhase.DETECTING, sm.current.phase)

        // Duplicate click on same busy device is rejected
        assertNull(sm.beginDetection("/dev/bus/usb/001/002"))

        assertTrue(sm.requestPermission(sid1!!))
        assertEquals(UsbConnectionPhase.REQUESTING_PERMISSION, sm.current.phase)

        assertTrue(sm.beginAdbAuthorizing(sid1))
        assertEquals(UsbConnectionPhase.ADB_AUTHORIZING, sm.current.phase)

        assertTrue(sm.markConnected(sid1))
        assertTrue(sm.markCollecting(sid1))
        assertTrue(sm.markReady(sid1))
        assertEquals(UsbConnectionPhase.READY, sm.current.phase)

        // Detach resets phase and clears active device
        assertTrue(sm.onDetached("/dev/bus/usb/001/002"))
        assertEquals(UsbConnectionPhase.DISCONNECTED, sm.current.phase)

        // New plug-in gets a distinct sessionId; stale callbacks for sid1 are rejected
        val sid2 = sm.beginDetection("/dev/bus/usb/001/003")
        assertNotNull(sid2)
        assertNotEquals(sid1, sid2)
        assertFalse(sm.markReady(sid1))
        assertTrue(sm.markCancelled(sid2!!, "USB permission timeout"))
        assertEquals(UsbConnectionPhase.CANCELLED, sm.current.phase)
    }

    @Test
    fun trialLogClearResetsStateSafelyWhenUninitialized() = runBlocking {
        val deleted = TrialLog.clear()
        assertEquals(0, deleted)
        assertEquals(0, TrialLog.status.value.count)
        assertTrue(TrialLog.status.value.recent.isEmpty())
    }
}
