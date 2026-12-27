package com.sky22333.skyadb.vehicle.center

import com.sky22333.skyadb.command.CommandRegistry
import com.sky22333.skyadb.command.CommandRisk
import com.sky22333.skyadb.command.CommandSessionContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PolicyControlAndCommandTest {
    @Test
    fun distinguishesMissingEmptyAndLiteralNullPolicyKey() {
        val missingPresence = PolicyControlEngine.hasPolicyControlKey("device_name=X5\nwindow_animation_scale=1.0")
        assertEquals(PolicyKeyPresence.MISSING, missingPresence)
        assertEquals(ParsedPolicyControl.KeyMissing, PolicyControlEngine.parse("null", missingPresence))

        val presentPresence = PolicyControlEngine.hasPolicyControlKey("policy_control=null\nwindow_animation_scale=1.0")
        assertEquals(PolicyKeyPresence.PRESENT, presentPresence)
        assertEquals(ParsedPolicyControl.LiteralNull, PolicyControlEngine.parse("null", presentPresence))
        assertEquals(ParsedPolicyControl.Empty, PolicyControlEngine.parse("", presentPresence))
    }

    @Test
    fun mergesAndDeduplicatesSingleAndMultiPackageNavigationRules() {
        val snap = PolicyControlSnapshot(
            sessionId = "s1",
            deviceKey = "Great_Wall|Motors-CQ9056|g6sa",
            rawValue = "immersive.status=com.foo.bar:immersive.navigation=com.dudu.launcher",
            keyPresence = PolicyKeyPresence.PRESENT,
            parsed = PolicyControlEngine.parse(
                "immersive.status=com.foo.bar:immersive.navigation=com.dudu.launcher",
                PolicyKeyPresence.PRESENT,
            ),
            capturedAtMillis = 1_000L,
        )

        val preview = PolicyControlEngine.previewAddNavigationPackage(
            snapshot = snap,
            packageName = "com.tencent.qqmusiccar",
            protection = VehicleAppProtection.KNOWN_OPTIONAL,
        )
        assertTrue(preview.canApply)
        assertEquals(
            "immersive.status=com.foo.bar:immersive.navigation=com.dudu.launcher,com.tencent.qqmusiccar",
            preview.afterRaw,
        )
    }

    @Test
    fun blocksWildcardUnknownAndProtectedPackages() {
        val wildcardSnap = PolicyControlSnapshot(
            sessionId = "s1",
            deviceKey = "d1",
            rawValue = "immersive.full=*",
            keyPresence = PolicyKeyPresence.PRESENT,
            parsed = PolicyControlEngine.parse("immersive.full=*", PolicyKeyPresence.PRESENT),
            capturedAtMillis = 1_000L,
        )
        val blockedWildcard = PolicyControlEngine.previewAddNavigationPackage(
            wildcardSnap,
            "com.tencent.qqmusiccar",
            VehicleAppProtection.KNOWN_OPTIONAL,
        )
        assertFalse(blockedWildcard.canApply)

        val cleanSnap = PolicyControlSnapshot(
            sessionId = "s1",
            deviceKey = "d1",
            rawValue = null,
            keyPresence = PolicyKeyPresence.MISSING,
            parsed = ParsedPolicyControl.KeyMissing,
            capturedAtMillis = 1_000L,
        )
        assertFalse(
            PolicyControlEngine.previewAddNavigationPackage(
                cleanSnap,
                "cn.loopon.app.navi",
                VehicleAppProtection.PROTECTED_CORE,
            ).canApply,
        )
        assertFalse(
            PolicyControlEngine.previewAddNavigationPackage(
                cleanSnap,
                "com.unknown.pkg",
                VehicleAppProtection.UNKNOWN_PROTECTED,
            ).canApply,
        )
        assertFalse(
            PolicyControlEngine.previewAddNavigationPackage(
                cleanSnap,
                "*",
                VehicleAppProtection.KNOWN_OPTIONAL,
            ).canApply,
        )
        assertFalse(
            PolicyControlEngine.previewAddNavigationPackage(
                cleanSnap,
                "apps",
                VehicleAppProtection.KNOWN_OPTIONAL,
            ).canApply,
        )
    }

    @Test
    fun detectsExternalConflictAndSelectsExactRollbackCommand() {
        val missingOrig = PolicyControlSnapshot(
            sessionId = "s1",
            deviceKey = "d1",
            rawValue = null,
            keyPresence = PolicyKeyPresence.MISSING,
            parsed = ParsedPolicyControl.KeyMissing,
            capturedAtMillis = 1_000L,
        )
        val conflict = PolicyControlEngine.planRollback(
            originalSnapshot = missingOrig,
            expectedAppliedRaw = "immersive.navigation=com.sfcar.launcher",
            liveRawValue = "immersive.full=*",
            liveKeyPresence = PolicyKeyPresence.PRESENT,
        )
        assertFalse(conflict.canRollback)
        assertNotNull(conflict.conflictReason)

        val deletePlan = PolicyControlEngine.planRollback(
            originalSnapshot = missingOrig,
            expectedAppliedRaw = "immersive.navigation=com.sfcar.launcher",
            liveRawValue = "immersive.navigation=com.sfcar.launcher",
            liveKeyPresence = PolicyKeyPresence.PRESENT,
        )
        assertTrue(deletePlan.canRollback)
        assertEquals("DISP-08", deletePlan.commandId)
        assertNull(deletePlan.restoreValue)
    }

    @Test
    fun validatesCommandRegistryRisksSessionAndAnimationPresets() {
        assertEquals(CommandRisk.R0, CommandRegistry.find("DISP-01")?.risk)
        assertEquals(CommandRisk.R2, CommandRegistry.find("DISP-06")?.risk)
        assertEquals(CommandRisk.R3, CommandRegistry.find("SYS-R3-UNINSTALL")?.risk)

        val s1 = CommandSessionContext("sess-1", "Great_Wall|H6", 0)
        val s2 = CommandSessionContext("sess-2", "Great_Wall|H6", 0)
        val s1User10 = CommandSessionContext("sess-1", "Great_Wall|H6", 10)
        assertTrue(CommandRegistry.isSameSession(s1, s1))
        assertFalse(CommandRegistry.isSameSession(s1, s2))
        assertFalse(CommandRegistry.isSameSession(s1, s1User10))

        assertTrue(AnimationTransactionEngine.isAllowedPreset("0"))
        assertTrue(AnimationTransactionEngine.isAllowedPreset("0.5"))
        assertTrue(AnimationTransactionEngine.isAllowedPreset("1"))
        assertFalse(AnimationTransactionEngine.isAllowedPreset("5.0"))
    }

    @Test
    fun targetNavigationPreviewPreservesUnlistedPackagesAndOtherSegments() {
        val raw = "immersive.status=com.oem.status:immersive.navigation=com.unlisted.nav,com.autonavi.amapauto"
        val snap = PolicyControlSnapshot(
            sessionId = "s1",
            deviceKey = "Great_Wall|Motors-CQ9056|g6sa",
            rawValue = raw,
            keyPresence = PolicyKeyPresence.PRESENT,
            parsed = PolicyControlEngine.parse(raw, PolicyKeyPresence.PRESENT),
            capturedAtMillis = 1_000L,
        )
        val operable = setOf("com.autonavi.amapauto", "cn.kuwo.kwmusiccar")
        val protections = mapOf(
            "com.autonavi.amapauto" to VehicleAppProtection.KNOWN_OPTIONAL,
            "cn.kuwo.kwmusiccar" to VehicleAppProtection.KNOWN_OPTIONAL,
        )
        // Turn off com.autonavi.amapauto and turn on cn.kuwo.kwmusiccar; com.unlisted.nav & immersive.status must be preserved.
        val preview = PolicyControlEngine.previewTargetNavigationPackages(
            snapshot = snap,
            selectedOperablePackages = setOf("cn.kuwo.kwmusiccar"),
            operablePackages = operable,
            appProtections = protections,
        )
        assertTrue(preview.canApply)
        assertEquals(
            "immersive.status=com.oem.status:immersive.navigation=com.unlisted.nav,cn.kuwo.kwmusiccar",
            preview.afterRaw,
        )
    }
}
