package com.sky22333.skyadb.vehicle.library

import com.sky22333.skyadb.vehicle.DataStorage
import com.sky22333.skyadb.vehicle.VehicleError
import com.sky22333.skyadb.vehicle.VehicleQuery
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleSessionReadEvaluatorTest {
    private val h6 = VehicleLibraryProfile(
        id = "CA-0001",
        brand = "哈弗",
        manufacturer = "Great_Wall",
        productModel = "Motors-CQ9056",
        device = "g6sa",
        sdk = 27,
        displayTitle = "2021 款哈弗 H6 国潮版",
    )
    private val x5 = VehicleLibraryProfile(
        id = "CA-0002",
        brand = "长安",
        displayTitle = "2026 款第二代长安 X5 PLUS",
    )
    private val profiles = listOf(h6, x5)

    @Test
    fun disconnectedAndStaleSessionNeverDisplayOldReadResults() {
        val staleSnap = VehicleSnapshot(
            manufacturer = "Great_Wall",
            model = "Motors-CQ9056",
            device = "g6sa",
            androidVersion = "8.1.0",
            sdk = 27,
            sessionId = 1L,
        )

        // Disconnected always clears immediately.
        assertEquals(
            CurrentSessionReadStatus.Disconnected,
            SessionReadResultEvaluator.evaluate(
                activeSessionId = null,
                isConnected = false,
                connectedDeviceLabel = null,
                connectedIdentity = null,
                snapshot = staleSnap,
                selectedProfile = h6,
                allProfiles = profiles,
            ),
        )

        // Session switched to #2 while snapshot still belongs to #1 -> WaitingForRead (never reuse stale success!).
        val waiting = SessionReadResultEvaluator.evaluate(
            activeSessionId = 2L,
            isConnected = true,
            connectedDeviceLabel = "USB ADB",
            connectedIdentity = null,
            snapshot = staleSnap,
            selectedProfile = h6,
            allProfiles = profiles,
        )
        assertTrue(waiting is CurrentSessionReadStatus.WaitingForRead)
        assertEquals(2L, (waiting as CurrentSessionReadStatus.WaitingForRead).sessionId)
    }

    @Test
    fun partialReadListsSucceededAndFailedFieldsAndDetectsDeviceMismatch() {
        val partialSnap = VehicleSnapshot(
            manufacturer = "Great_Wall",
            model = "Motors-CQ9056",
            device = "g6sa",
            androidVersion = "8.1.0",
            sdk = 27,
            presentCores = 6,
            storage = DataStorage(totalKiB = 5_954_664L, usedKiB = 2_000_000L, availableKiB = 3_954_664L),
            sessionId = 5L,
            errors = mapOf(
                VehicleQuery.POLICY_CONTROL to VehicleError.DENIED,
                VehicleQuery.DISABLED_PACKAGES to VehicleError.TIMEOUT,
            ),
        )

        // Viewing H6 while connected to H6 -> EXACT_MATCH + PARTIAL
        val forH6 = SessionReadResultEvaluator.evaluate(
            activeSessionId = 5L,
            isConnected = true,
            connectedDeviceLabel = "H6 USB",
            connectedIdentity = ConnectedDeviceIdentity(manufacturer = "Great_Wall", model = "Motors-CQ9056", device = "g6sa", sdk = 27),
            snapshot = partialSnap,
            selectedProfile = h6,
            allProfiles = profiles,
        ) as CurrentSessionReadStatus.Available
        assertEquals(SessionReadOutcome.PARTIAL, forH6.outcome)
        assertEquals(SessionProfileRelation.EXACT_MATCH, forH6.relationToSelectedProfile)
        assertTrue(forH6.succeededFields.any { it.label == "Android / SDK" && it.value == "8.1.0 / SDK 27" })
        assertTrue(forH6.succeededFields.any { it.label == "/data 分区" && it.value.contains("5954664 KiB") })
        assertEquals(2, forH6.failedFields.size)
        assertTrue(forH6.failedFields.any { it.query == VehicleQuery.POLICY_CONTROL && it.error == VehicleError.DENIED })

        // Viewing X5 while connected to H6 -> DIFFERENT_OR_UNKNOWN_DEVICE
        val forX5 = SessionReadResultEvaluator.evaluate(
            activeSessionId = 5L,
            isConnected = true,
            connectedDeviceLabel = "H6 USB",
            connectedIdentity = ConnectedDeviceIdentity(manufacturer = "Great_Wall", model = "Motors-CQ9056", device = "g6sa", sdk = 27),
            snapshot = partialSnap,
            selectedProfile = x5,
            allProfiles = profiles,
        ) as CurrentSessionReadStatus.Available
        assertEquals(SessionProfileRelation.DIFFERENT_OR_UNKNOWN_DEVICE, forX5.relationToSelectedProfile)
    }

    @Test
    fun troubleshootingCatalogCoversAllEightMandatoryScenarios() {
        val ids = VehicleTroubleshootingCatalog.standardItems.map { it.id }.toSet()
        val required = setOf(
            "charge_only",
            "usb_not_detected",
            "no_adb_interface",
            "dual_permissions",
            "connection_dropped",
            "readonly_query_failed",
            "firmware_changed",
            "wireless_pairing_failed",
        )
        assertEquals(required, ids)
        VehicleTroubleshootingCatalog.standardItems.forEach { item ->
            assertTrue(item.symptom.isNotBlank())
            assertTrue(item.firstChecks.isNotEmpty())
            assertTrue(item.nextSteps.isNotEmpty())
            assertTrue(item.stopConditions.isNotBlank())
            assertTrue(item.showRedactedLogEntry)
        }
    }
}
