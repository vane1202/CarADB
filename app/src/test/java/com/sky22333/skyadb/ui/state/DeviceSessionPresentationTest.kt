package com.sky22333.skyadb.ui.state

import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.vehicle.DataStorage
import com.sky22333.skyadb.vehicle.VehicleError
import com.sky22333.skyadb.vehicle.VehicleQuery
import com.sky22333.skyadb.vehicle.VehicleReadPhase
import com.sky22333.skyadb.vehicle.VehicleReadState
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceSessionPresentationTest {
    private val h6Profile = VehicleLibraryProfile(
        id = "CA-0001",
        brand = "哈弗",
        model = "H6 国潮版",
        displayTitle = "2021 款哈弗 H6 国潮版",
        manufacturer = "Great_Wall",
        productModel = "Motors-CQ9056",
        device = "g6sa",
        sdk = 27,
    )

    private val x5Profile = VehicleLibraryProfile(
        id = "CA-0002",
        brand = "长安",
        model = "X5 PLUS",
        displayTitle = "2026 款第二代长安 X5 PLUS",
        manufacturer = "Changan",
        productModel = "X5PLUS-HU",
        device = "mt8666",
        sdk = 28,
    )

    private val profiles = listOf(h6Profile, x5Profile)

    private fun emptyInfo() = DeviceInfo(
        brand = "",
        manufacturer = "",
        model = "",
        device = "",
        androidVersion = "",
        sdk = "",
        abi = "",
        buildId = "",
        securityPatch = "",
        resolution = "",
        battery = "",
    )

    @Test
    fun offlineConnectingAuthFailedAndLostClearMatchAndReadAndDisallowReboot() {
        val staleSnap = VehicleSnapshot(
            manufacturer = "Great_Wall",
            model = "Motors-CQ9056",
            device = "g6sa",
            sdk = 27,
            capturedAtMillis = 1_700_000_000_000L,
            sessionId = 9L,
        )
        listOf(
            ConnectionStatusKind.DISCONNECTED,
            ConnectionStatusKind.CONNECTING,
            ConnectionStatusKind.AUTH_FAILED,
            ConnectionStatusKind.LOST_OR_DISCONNECTED,
        ).forEach { kind ->
            val mapped = DeviceSessionPresentationMapper.map(
                connectionKind = kind,
                sessionKind = AdbSessionKind.None,
                connectedDeviceName = "H6 USB",
                deviceInfo = emptyInfo().copy(manufacturer = "Great_Wall", model = "Motors-CQ9056", device = "g6sa"),
                activeSessionId = 9L,
                snapshot = staleSnap,
                catalogLoaded = true,
                profiles = profiles,
            )
            assertEquals(kind, mapped.connectionKind)
            assertFalse(mapped.isConnected)
            assertFalse(mapped.allowsRebootControl)
            assertNull(mapped.deviceDisplayName)
            assertEquals(VehicleMatchStatusKind.NONE, mapped.match.kind)
            assertNull(mapped.match.confirmedProfileId)
            assertEquals(VehicleReadStatusKind.NOT_CONNECTED, mapped.read.kind)
            assertNull(mapped.read.snapshot)
        }
    }

    @Test
    fun adbConnectedDistinguishesCatalogLoadingPendingIdentityAndUnmatched() {
        val genericInfo = emptyInfo().copy(manufacturer = "Acme", model = "HeadUnit-99", device = "hu99")

        // 1. Catalog still loading -> CATALOG_LOADING ("待识别"), never claims confirmed match
        val loading = DeviceSessionPresentationMapper.map(
            connectionKind = ConnectionStatusKind.CONNECTED_ADB,
            sessionKind = AdbSessionKind.UsbAdb,
            connectedDeviceName = "USB Device",
            deviceInfo = genericInfo,
            activeSessionId = 1L,
            catalogLoaded = false,
            profiles = emptyList(),
        )
        assertEquals(VehicleMatchStatusKind.CATALOG_LOADING, loading.match.kind)
        assertFalse(loading.match.isConfirmedMatch)
        assertEquals("Acme HeadUnit-99", loading.deviceDisplayName)

        // 2. Catalog loaded, identity empty -> PENDING_IDENTITY ("待识别")
        val pending = DeviceSessionPresentationMapper.map(
            connectionKind = ConnectionStatusKind.CONNECTED_ADB,
            sessionKind = AdbSessionKind.Wifi,
            connectedDeviceName = "192.168.1.50:5555",
            deviceInfo = emptyInfo(),
            activeSessionId = 2L,
            catalogLoaded = true,
            profiles = profiles,
        )
        assertEquals(VehicleMatchStatusKind.PENDING_IDENTITY, pending.match.kind)
        assertEquals("192.168.1.50:5555", pending.deviceDisplayName)

        // 3. Catalog loaded, unknown hardware -> UNMATCHED ("未匹配车型")
        val unmatched = DeviceSessionPresentationMapper.map(
            connectionKind = ConnectionStatusKind.CONNECTED_ADB,
            sessionKind = AdbSessionKind.UsbAdb,
            connectedDeviceName = "Generic HU",
            deviceInfo = genericInfo,
            activeSessionId = 3L,
            catalogLoaded = true,
            profiles = profiles,
        )
        assertEquals(VehicleMatchStatusKind.UNMATCHED, unmatched.match.kind)
        assertFalse(unmatched.match.isConfirmedMatch)
        assertNull(unmatched.match.confirmedProfileId)
    }

    @Test
    fun possibleMatchesAndLegacyH6ClueNeverPromoteToConfirmedMatch() {
        // Partial match: only manufacturer matches Great_Wall, model/device differ -> PossibleMatches
        val partialInfo = emptyInfo().copy(manufacturer = "Great_Wall", model = "OtherModel", device = "other")
        val possible = DeviceSessionPresentationMapper.map(
            connectionKind = ConnectionStatusKind.CONNECTED_ADB,
            sessionKind = AdbSessionKind.UsbAdb,
            connectedDeviceName = "GWM Device",
            deviceInfo = partialInfo,
            activeSessionId = 4L,
            catalogLoaded = true,
            profiles = profiles,
        )
        assertEquals(VehicleMatchStatusKind.POSSIBLE_CANDIDATES, possible.match.kind)
        assertFalse(possible.match.isConfirmedMatch)
        assertNull(possible.match.confirmedProfileId)
        assertEquals(1, possible.match.candidates.size)
        assertEquals("CA-0001", possible.match.candidates.first().profileId)

        // Legacy H6 clue while catalog not loaded -> CATALOG_LOADING with hasLegacyH6Clue, NEVER confirmed CA-0001!
        val h6Snap = VehicleSnapshot(
            manufacturer = "Great_Wall",
            model = "Motors-CQ9056",
            device = "g6sa",
            sdk = 27,
            sessionId = 5L,
        )
        val legacyBeforeCatalog = DeviceSessionPresentationMapper.map(
            connectionKind = ConnectionStatusKind.CONNECTED_ADB,
            sessionKind = AdbSessionKind.UsbAdb,
            connectedDeviceName = "H6 USB",
            deviceInfo = emptyInfo(),
            activeSessionId = 5L,
            snapshot = h6Snap,
            catalogLoaded = false,
            profiles = emptyList(),
        )
        assertEquals(VehicleMatchStatusKind.CATALOG_LOADING, legacyBeforeCatalog.match.kind)
        assertFalse(legacyBeforeCatalog.match.isConfirmedMatch)
        assertNull(legacyBeforeCatalog.match.confirmedProfileId)
        assertTrue(legacyBeforeCatalog.match.hasLegacyH6Clue)

        // Legacy H6 clue when catalog loaded without CA-0001 -> POSSIBLE_CANDIDATES, NEVER hardcoded CA-0001!
        val legacyWithoutCatalogEntry = DeviceSessionPresentationMapper.map(
            connectionKind = ConnectionStatusKind.CONNECTED_ADB,
            sessionKind = AdbSessionKind.UsbAdb,
            connectedDeviceName = "H6 USB",
            deviceInfo = emptyInfo(),
            activeSessionId = 5L,
            snapshot = h6Snap,
            catalogLoaded = true,
            profiles = listOf(x5Profile),
        )
        assertEquals(VehicleMatchStatusKind.POSSIBLE_CANDIDATES, legacyWithoutCatalogEntry.match.kind)
        assertFalse(legacyWithoutCatalogEntry.match.isConfirmedMatch)
        assertNull(legacyWithoutCatalogEntry.match.confirmedProfileId)
        assertTrue(legacyWithoutCatalogEntry.match.hasLegacyH6Clue)
    }

    @Test
    fun exactAndFirmwareUnverifiedMatchExposeConsistentProfileIdAndTitle() {
        val exact = DeviceSessionPresentationMapper.map(
            connectionKind = ConnectionStatusKind.CONNECTED_ADB,
            sessionKind = AdbSessionKind.UsbAdb,
            deviceInfo = emptyInfo().copy(
                manufacturer = "Great_Wall",
                model = "Motors-CQ9056",
                device = "g6sa",
                sdk = "27",
            ),
            activeSessionId = 6L,
            catalogLoaded = true,
            profiles = profiles,
        )
        assertEquals(VehicleMatchStatusKind.MATCHED_EXACT, exact.match.kind)
        assertTrue(exact.match.isConfirmedMatch)
        assertEquals("CA-0001", exact.match.confirmedProfileId)
        assertEquals("2021 款哈弗 H6 国潮版", exact.match.confirmedProfileTitle)

        val unverifiedFw = DeviceSessionPresentationMapper.map(
            connectionKind = ConnectionStatusKind.CONNECTED_ADB,
            sessionKind = AdbSessionKind.UsbAdb,
            deviceInfo = emptyInfo().copy(
                manufacturer = "Great_Wall",
                model = "Motors-CQ9056",
                device = "g6sa",
                sdk = "28",
            ),
            activeSessionId = 6L,
            catalogLoaded = true,
            profiles = profiles,
        )
        assertEquals(VehicleMatchStatusKind.MATCHED_FIRMWARE_UNVERIFIED, unverifiedFw.match.kind)
        assertTrue(unverifiedFw.match.isConfirmedMatch)
        assertEquals("CA-0001", unverifiedFw.match.confirmedProfileId)
    }

    @Test
    fun readStatesDistinguishIdleRefreshingReadyPartialNoFieldsFailedAndRealZero() {
        val prevSuccessAt = 1_700_000_000_000L
        val failedAt = 1_700_000_010_000L
        val prevSnap = VehicleSnapshot(
            manufacturer = "Great_Wall",
            model = "Motors-CQ9056",
            device = "g6sa",
            currentUser = 0,
            disabledPackageCount = 0,
            storage = DataStorage(totalKiB = 1024L, usedKiB = 0L, availableKiB = 1024L),
            capturedAtMillis = prevSuccessAt,
            sessionId = 10L,
        )

        // IDLE
        val idle = DeviceSessionPresentationMapper.resolveRead(
            isAdbConnected = true,
            activeSessionId = 10L,
            readState = VehicleReadState(sessionId = 10L, phase = VehicleReadPhase.IDLE),
            snapshot = null,
        )
        assertEquals(VehicleReadStatusKind.IDLE, idle.kind)
        assertFalse(idle.hasLiveData)

        // REFRESHING with same-session previous success
        val refreshing = DeviceSessionPresentationMapper.resolveRead(
            isAdbConnected = true,
            activeSessionId = 10L,
            readState = VehicleReadState(
                sessionId = 10L,
                phase = VehicleReadPhase.REFRESHING,
                lastSuccessfulSnapshot = prevSnap,
                lastSuccessfulAtMillis = prevSuccessAt,
            ),
            snapshot = prevSnap,
        )
        assertEquals(VehicleReadStatusKind.REFRESHING, refreshing.kind)
        assertTrue(refreshing.hasHistoricalSuccess)
        assertEquals(prevSuccessAt, refreshing.lastSuccessfulAtMillis)

        // READY full success + real zero preserved
        val readyFull = DeviceSessionPresentationMapper.resolveRead(
            isAdbConnected = true,
            activeSessionId = 10L,
            readState = VehicleReadState(
                sessionId = 10L,
                phase = VehicleReadPhase.READY,
                latestSnapshot = prevSnap,
                lastSuccessfulSnapshot = prevSnap,
                lastSuccessfulAtMillis = prevSuccessAt,
            ),
            snapshot = prevSnap,
        )
        assertEquals(VehicleReadStatusKind.READY_SUCCESS, readyFull.kind)
        assertEquals("0", DeviceSessionPresentationMapper.formatIntOrDash(readyFull.snapshot?.currentUser))
        assertEquals("0", DeviceSessionPresentationMapper.formatIntOrDash(readyFull.snapshot?.disabledPackageCount))
        assertEquals("—", DeviceSessionPresentationMapper.formatIntOrDash(null))
        assertEquals("—", DeviceSessionPresentationMapper.formatValueOrDash("unknown"))
        assertEquals("0", DeviceSessionPresentationMapper.formatValueOrDash("0"))

        // READY partial
        val partialSnap = prevSnap.copy(errors = mapOf(VehicleQuery.POLICY_CONTROL to VehicleError.DENIED))
        val readyPartial = DeviceSessionPresentationMapper.resolveRead(
            isAdbConnected = true,
            activeSessionId = 10L,
            readState = VehicleReadState(
                sessionId = 10L,
                phase = VehicleReadPhase.READY,
                latestSnapshot = partialSnap,
            ),
            snapshot = partialSnap,
        )
        assertEquals(VehicleReadStatusKind.READY_PARTIAL, readyPartial.kind)
        assertEquals(1, readyPartial.failedFieldCount)
        assertTrue(readyPartial.succeededFieldCount > 0)

        // READY with zero valid fields
        val emptySnap = VehicleSnapshot(
            sessionId = 10L,
            errors = mapOf(VehicleQuery.MODEL to VehicleError.TIMEOUT),
        )
        val readyEmpty = DeviceSessionPresentationMapper.resolveRead(
            isAdbConnected = true,
            activeSessionId = 10L,
            readState = VehicleReadState(
                sessionId = 10L,
                phase = VehicleReadPhase.READY,
                latestSnapshot = emptySnap,
            ),
            snapshot = emptySnap,
        )
        assertEquals(VehicleReadStatusKind.READY_NO_VALID_FIELDS, readyEmpty.kind)
        assertFalse(readyEmpty.hasLiveData)

        // FAILED preserves same-session lastSuccessfulAtMillis and keeps failedAtMillis separate
        val failed = DeviceSessionPresentationMapper.resolveRead(
            isAdbConnected = true,
            activeSessionId = 10L,
            readState = VehicleReadState(
                sessionId = 10L,
                phase = VehicleReadPhase.FAILED,
                lastSuccessfulSnapshot = prevSnap,
                lastSuccessfulAtMillis = prevSuccessAt,
                failedAtMillis = failedAt,
                failureReason = "读取超时",
            ),
            snapshot = prevSnap,
        )
        assertEquals(VehicleReadStatusKind.FAILED, failed.kind)
        assertEquals(prevSuccessAt, failed.lastSuccessfulAtMillis)
        assertEquals(failedAt, failed.failedAtMillis)
        assertEquals("读取超时", failed.failureReason)
        assertTrue(failed.hasHistoricalSuccess)
    }

    @Test
    fun switchingDeviceAtoBRejectsStaleSessionSnapshotAndReadState() {
        val snapFromSessionA = VehicleSnapshot(
            manufacturer = "Great_Wall",
            model = "Motors-CQ9056",
            device = "g6sa",
            sdk = 27,
            capturedAtMillis = 1_700_000_000_000L,
            sessionId = 1L,
        )
        val readStateFromSessionA = VehicleReadState(
            sessionId = 1L,
            phase = VehicleReadPhase.READY,
            latestSnapshot = snapFromSessionA,
            lastSuccessfulSnapshot = snapFromSessionA,
            lastSuccessfulAtMillis = 1_700_000_000_000L,
        )

        // Active session is now #2 (Device B), while stale session #1 objects arrive late
        val mappedB = DeviceSessionPresentationMapper.map(
            connectionKind = ConnectionStatusKind.CONNECTED_ADB,
            sessionKind = AdbSessionKind.UsbAdb,
            connectedDeviceName = "Device B",
            deviceInfo = emptyInfo().copy(manufacturer = "Changan", model = "X5PLUS-HU", device = "mt8666", sdk = "28"),
            activeSessionId = 2L,
            readState = readStateFromSessionA,
            snapshot = snapFromSessionA,
            catalogLoaded = true,
            profiles = profiles,
        )
        assertEquals(VehicleReadStatusKind.IDLE, mappedB.read.kind)
        assertNull(mappedB.read.snapshot)
        assertNull(mappedB.read.lastSuccessfulAtMillis)
        assertEquals(VehicleMatchStatusKind.MATCHED_EXACT, mappedB.match.kind)
        assertEquals("CA-0002", mappedB.match.confirmedProfileId)
    }

    @Test
    fun usbFastbootIsRestrictedModeAndNeverClaimsAdbReadyOrMatch() {
        val fastboot = DeviceSessionPresentationMapper.map(
            connectionKind = ConnectionStatusKind.CONNECTED_FASTBOOT,
            sessionKind = AdbSessionKind.UsbFastboot,
            connectedDeviceName = "Fastboot OTG",
            fastbootProduct = "g6sa",
            activeSessionId = null,
            catalogLoaded = true,
            profiles = profiles,
        )
        assertTrue(fastboot.isConnected)
        assertTrue(fastboot.isFastboot)
        assertFalse(fastboot.isAdbConnected)
        assertFalse(fastboot.allowsAdbActions)
        assertEquals(TransportLinkKind.USB_FASTBOOT, fastboot.linkKind)
        assertEquals("g6sa", fastboot.deviceDisplayName)
        assertEquals(VehicleMatchStatusKind.NONE, fastboot.match.kind)
        assertEquals(VehicleReadStatusKind.NOT_CONNECTED, fastboot.read.kind)
    }
}
