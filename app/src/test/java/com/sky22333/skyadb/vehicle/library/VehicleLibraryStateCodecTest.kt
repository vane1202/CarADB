package com.sky22333.skyadb.vehicle.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleLibraryStateCodecTest {
    @Test
    fun favoritesAndRecentViewsDeduplicateAndPersist() {
        var state = VehicleLibraryLocalState()
        state = VehicleLibraryStateCodec.toggleFavorite(state, "CA-0001")
        state = VehicleLibraryStateCodec.toggleFavorite(state, "CA-0002")
        state = VehicleLibraryStateCodec.toggleFavorite(state, "CA-0001")
        assertEquals(setOf("CA-0002"), state.favoriteIds)

        state = VehicleLibraryStateCodec.recordView(state, "CA-0001", 100L)
        state = VehicleLibraryStateCodec.recordView(state, "CA-0002", 200L)
        state = VehicleLibraryStateCodec.recordView(state, "CA-0001", 300L)
        assertEquals(listOf("CA-0001", "CA-0002"), state.recentViews.map { it.profileId })

        val roundTrip = VehicleLibraryStateCodec.decode(VehicleLibraryStateCodec.encode(state))
        assertEquals(state, roundTrip)
    }

    @Test
    fun stepChecksIsolateProfilesDetectVersionUpdatesAndReset() {
        var state = VehicleLibraryLocalState()
        state = VehicleLibraryStateCodec.toggleStepChecked(state, "CA-0001", "v1", "step-1")
        state = VehicleLibraryStateCodec.toggleStepChecked(state, "CA-0002", "v1", "step-2")

        assertEquals(setOf("step-1"), state.stepProgress["CA-0001"]?.checkedStepIds)
        assertEquals(setOf("step-2"), state.stepProgress["CA-0002"]?.checkedStepIds)
        assertFalse(VehicleLibraryStateCodec.needsReview(state.stepProgress["CA-0001"], "v1"))
        assertTrue(VehicleLibraryStateCodec.needsReview(state.stepProgress["CA-0001"], "v2"))

        state = VehicleLibraryStateCodec.acknowledgeReviewed(state, "CA-0001", "v2")
        assertFalse(VehicleLibraryStateCodec.needsReview(state.stepProgress["CA-0001"], "v2"))

        state = VehicleLibraryStateCodec.resetStepChecks(state, "CA-0001", "v2")
        assertTrue(state.stepProgress["CA-0001"]?.checkedStepIds.isNullOrEmpty())
        assertEquals(setOf("step-2"), state.stepProgress["CA-0002"]?.checkedStepIds)
    }

    @Test
    fun fieldRecordsRedactSensitiveTextAndCorruptedJsonFallsBack() {
        var state = VehicleLibraryLocalState()
        state = VehicleLibraryStateCodec.addFieldRecord(
            state = state,
            profileId = "CA-0002",
            capabilityName = "USB ADB",
            status = CapabilityStatus.FAILED,
            toolVersion = "CarADB 1.0",
            note = "ip 192.168.1.25 mail a@b.com vin LSVAU2180N2183291 key sk-1234567890",
            nowMillis = 1_700_000_000_000L,
            recordId = "r1",
        )
        val note = state.fieldTestRecords.single().note
        assertFalse(note.contains("192.168.1.25"))
        assertFalse(note.contains("a@b.com"))
        assertFalse(note.contains("LSVAU2180N2183291"))
        assertFalse(note.contains("sk-1234567890"))

        val feedback = buildRedactedFieldFeedback(
            VehicleLibraryProfile(id = "CA-0002", contentVersion = "v1", displayTitle = "X5 PLUS", brand = "长安"),
            state.fieldTestRecords,
        )
        assertTrue(feedback.contains("localRecords=1"))
        assertFalse(feedback.contains("192.168.1.25"))

        val deleted = VehicleLibraryStateCodec.deleteFieldRecord(state, "r1")
        assertTrue(deleted.fieldTestRecords.isEmpty())

        assertEquals(VehicleLibraryLocalState(), VehicleLibraryStateCodec.decode("{broken-json"))
    }
}
