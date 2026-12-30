package com.sky22333.skyadb.vehicle.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleLibraryStateCodecTest {
    private val v2Profile = VehicleLibraryProfile(
        id = "CA-0001",
        contentVersion = "2026-12-30.1",
        displayTitle = "2021 款哈弗 H6 国潮版",
        brand = "哈弗",
        branchOptions = listOf(
            VehicleBranchOption(groupId = "entry", branchId = "dudu", label = "嘟嘟桌面", defaultSelected = true),
            VehicleBranchOption(groupId = "entry", branchId = "stock", label = "原厂授权", defaultSelected = false),
        ),
        quickSteps = listOf(
            VehicleQuickStep(id = "ca0001-step-1", stepNumber = 1, title = "安全停车", stepContentVersion = "2"),
            VehicleQuickStep(id = "ca0001-step-2-host", stepNumber = 2, title = "准备线材", stepContentVersion = "1"),
            VehicleQuickStep(id = "ca0001-step-3-dudu", stepNumber = 3, title = "嘟嘟入口", branchGroup = "entry", branchId = "dudu", stepContentVersion = "1"),
            VehicleQuickStep(id = "ca0001-step-3-stock", stepNumber = 3, title = "原厂入口", branchGroup = "entry", branchId = "stock", stepContentVersion = "1"),
            VehicleQuickStep(id = "ca0001-step-7-verify", stepNumber = 7, title = "核对采集结果", stepContentVersion = "1"),
        ),
    )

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
    fun migratesLegacyProgressByStableIdAndStepVersionWithoutOrdinalInheritanceOrHistoryLoss() {
        // Simulate V1 persisted state: user checked old step-1 (concept updated to v2) and old step-7 (QQ Music, removed from quick steps).
        val legacyState = VehicleLibraryLocalState(
            favoriteIds = setOf("CA-0001"),
            stepProgress = mapOf(
                "CA-0001" to VehicleStepProgress(
                    contentVersion = "2026-12-26.4",
                    checkedStepIds = setOf("ca0001-step-1", "ca0001-step-7"),
                ),
            ),
            fieldTestRecords = listOf(
                LocalFieldTestRecord(
                    id = "rec-1",
                    profileId = "CA-0001",
                    capabilityName = "USB ADB",
                    status = CapabilityStatus.VERIFIED,
                    date = "2026-12-25",
                    note = "历史实车记录保留",
                ),
            ),
        )

        val resolved = VehicleLibraryStateCodec.resolveStepProgress(legacyState.stepProgress["CA-0001"], v2Profile)
        // Step-1 retained & flagged for review; old step-7 must NOT inherit onto new step-7 ("ca0001-step-7-verify").
        assertEquals(setOf("ca0001-step-1"), resolved.activeCheckedIds)
        assertFalse("ca0001-step-7-verify" in resolved.activeCheckedIds)
        assertEquals(setOf("ca0001-step-1"), resolved.reviewNeededStepIds)
        assertEquals(setOf("ca0001-step-7"), resolved.obsoleteCheckedStepIds)
        assertTrue(resolved.needsReview)
        // Mutually exclusive branches expose only 1 branch at a time (4 steps total, never 5).
        assertEquals(4, resolved.visibleSteps.size)
        assertTrue(resolved.visibleSteps.any { it.id == "ca0001-step-3-dudu" })
        assertFalse(resolved.visibleSteps.any { it.id == "ca0001-step-3-stock" })

        // Acknowledge review preserves unchanged/valid checkmarks, refreshes versions, and never wipes history.
        val reviewedState = VehicleLibraryStateCodec.acknowledgeReviewed(legacyState, v2Profile)
        assertEquals(setOf("CA-0001"), reviewedState.favoriteIds)
        assertEquals(1, reviewedState.fieldTestRecords.size)
        val afterReview = VehicleLibraryStateCodec.resolveStepProgress(reviewedState.stepProgress["CA-0001"], v2Profile)
        assertEquals(setOf("ca0001-step-1"), afterReview.activeCheckedIds)
        assertFalse(afterReview.needsReview)

        // Switching branch changes visible step without losing step-1 check.
        val stockState = VehicleLibraryStateCodec.selectBranch(reviewedState, "CA-0001", "entry", "stock")
        val stockResolved = VehicleLibraryStateCodec.resolveStepProgress(stockState.stepProgress["CA-0001"], v2Profile)
        assertEquals(4, stockResolved.visibleSteps.size)
        assertTrue(stockResolved.visibleSteps.any { it.id == "ca0001-step-3-stock" })
        assertEquals(setOf("ca0001-step-1"), stockResolved.activeCheckedIds)
    }

    @Test
    fun unchangedStepsKeepProgressWithoutReviewPromptWhenStepVersionMatches() {
        var state = VehicleLibraryLocalState()
        state = VehicleLibraryStateCodec.toggleStepChecked(state, v2Profile, "ca0001-step-2-host")
        val updatedProfile = v2Profile.copy(
            contentVersion = "2026-12-31.1",
            quickSteps = v2Profile.quickSteps.map { step ->
                if (step.id == "ca0001-step-1") step.copy(stepContentVersion = "3") else step
            },
        )
        val resolved = VehicleLibraryStateCodec.resolveStepProgress(state.stepProgress["CA-0001"], updatedProfile)
        assertEquals(setOf("ca0001-step-2-host"), resolved.activeCheckedIds)
        assertFalse("Unchanged step should not trigger review", resolved.needsReview)
    }

    @Test
    fun togglingAnotherStepAfterUpgradePreservesPendingReviewForUnreviewedLegacySteps() {
        // Repro 1: CA-0001 legacy progress (2026-12-26.4, only ca0001-step-1 checked, no stepVersions).
        var h6State = VehicleLibraryLocalState(
            favoriteIds = setOf("CA-0001"),
            stepProgress = mapOf(
                "CA-0001" to VehicleStepProgress(
                    contentVersion = "2026-12-26.4",
                    checkedStepIds = setOf("ca0001-step-1"),
                ),
            ),
        )
        val initialH6 = VehicleLibraryStateCodec.resolveStepProgress(h6State.stepProgress["CA-0001"], v2Profile)
        assertEquals(setOf("ca0001-step-1"), initialH6.activeCheckedIds)
        assertEquals(setOf("ca0001-step-1"), initialH6.reviewNeededStepIds)

        // Check step 2 WITHOUT clicking "已复核": step 1 must STILL remain pending review!
        h6State = VehicleLibraryStateCodec.toggleStepChecked(h6State, v2Profile, "ca0001-step-2-host")
        val afterStep2 = VehicleLibraryStateCodec.resolveStepProgress(h6State.stepProgress["CA-0001"], v2Profile)
        assertEquals(setOf("ca0001-step-1", "ca0001-step-2-host"), afterStep2.activeCheckedIds)
        assertEquals(setOf("ca0001-step-1"), afterStep2.reviewNeededStepIds)
        assertTrue(afterStep2.needsReview)

        // Persist (encode -> decode) must keep step 1 pending review and step 2 reviewed.
        val reloadedH6 = VehicleLibraryStateCodec.decode(VehicleLibraryStateCodec.encode(h6State))
        val afterReload = VehicleLibraryStateCodec.resolveStepProgress(reloadedH6.stepProgress["CA-0001"], v2Profile)
        assertEquals(setOf("ca0001-step-1", "ca0001-step-2-host"), afterReload.activeCheckedIds)
        assertEquals(setOf("ca0001-step-1"), afterReload.reviewNeededStepIds)

        // Switching mutually exclusive branches must preserve pending review for step 1.
        val switchedBranch = VehicleLibraryStateCodec.selectBranch(reloadedH6, "CA-0001", "entry", "stock")
        val afterBranchSwitch = VehicleLibraryStateCodec.resolveStepProgress(switchedBranch.stepProgress["CA-0001"], v2Profile)
        assertEquals(setOf("ca0001-step-1"), afterBranchSwitch.reviewNeededStepIds)

        // Explicitly toggling step 1 itself clears review ONLY for step 1; explicit acknowledge clears remaining.
        val acknowledged = VehicleLibraryStateCodec.acknowledgeReviewed(switchedBranch, v2Profile)
        val afterAck = VehicleLibraryStateCodec.resolveStepProgress(acknowledged.stepProgress["CA-0001"], v2Profile)
        assertEquals(setOf("ca0001-step-1", "ca0001-step-2-host"), afterAck.activeCheckedIds)
        assertTrue(afterAck.reviewNeededStepIds.isEmpty())
        assertFalse(afterAck.needsReview)

        // Reset clears all checkmarks and review state without affecting favorites.
        val reset = VehicleLibraryStateCodec.resetStepChecks(reloadedH6, "CA-0001", v2Profile.contentVersion)
        val afterReset = VehicleLibraryStateCodec.resolveStepProgress(reset.stepProgress["CA-0001"], v2Profile)
        assertTrue(afterReset.activeCheckedIds.isEmpty())
        assertTrue(afterReset.reviewNeededStepIds.isEmpty())
        assertEquals(setOf("CA-0001"), reset.favoriteIds)

        // Repro 2: CA-0002 legacy progress (2026-12-26.3, only ca0002-step-1 checked, no stepVersions).
        val x5V2 = VehicleLibraryProfile(
            id = "CA-0002",
            contentVersion = "2026-12-30.1",
            displayTitle = "2026 款第二代长安 X5 PLUS 1.5T 卓越 PRO",
            brand = "长安",
            quickSteps = listOf(
                VehicleQuickStep(id = "ca0002-step-1", stepNumber = 1, title = "核对系统版本", stepContentVersion = "2"),
                VehicleQuickStep(id = "ca0002-step-2-host", stepNumber = 2, title = "准备线材", stepContentVersion = "1"),
            ),
        )
        var x5State = VehicleLibraryLocalState(
            stepProgress = mapOf(
                "CA-0002" to VehicleStepProgress(
                    contentVersion = "2026-12-26.3",
                    checkedStepIds = setOf("ca0002-step-1"),
                ),
            ),
        )
        assertEquals(
            setOf("ca0002-step-1"),
            VehicleLibraryStateCodec.resolveStepProgress(x5State.stepProgress["CA-0002"], x5V2).reviewNeededStepIds,
        )
        x5State = VehicleLibraryStateCodec.toggleStepChecked(x5State, x5V2, "ca0002-step-2-host")
        val x5Reloaded = VehicleLibraryStateCodec.decode(VehicleLibraryStateCodec.encode(x5State))
        val x5Resolved = VehicleLibraryStateCodec.resolveStepProgress(x5Reloaded.stepProgress["CA-0002"], x5V2)
        assertEquals(setOf("ca0002-step-1", "ca0002-step-2-host"), x5Resolved.activeCheckedIds)
        assertEquals(setOf("ca0002-step-1"), x5Resolved.reviewNeededStepIds)
        assertTrue(x5Resolved.needsReview)
    }

    @Test
    fun stepChecksIsolateProfilesAndResetOnlySelectedProfile() {
        var state = VehicleLibraryLocalState()
        state = VehicleLibraryStateCodec.toggleStepChecked(state, "CA-0001", "v1", "step-1")
        state = VehicleLibraryStateCodec.toggleStepChecked(state, "CA-0002", "v1", "step-2")

        assertEquals(setOf("step-1"), state.stepProgress["CA-0001"]?.checkedStepIds)
        assertEquals(setOf("step-2"), state.stepProgress["CA-0002"]?.checkedStepIds)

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
