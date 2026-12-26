package com.sky22333.skyadb.vehicle.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleLibraryMatcherTest {
    private val profiles = listOf(
        VehicleLibraryProfile(
            id = "CA-0001",
            brand = "哈弗",
            brandEn = "Haval",
            manufacturer = "Great_Wall",
            productModel = "Motors-CQ9056",
            device = "g6sa",
            sdk = 27,
            displayTitle = "2021 款哈弗 H6 国潮版",
        ),
        VehicleLibraryProfile(
            id = "CA-0002",
            brand = "长安",
            brandEn = "Changan",
            platform = "OnStyle 5.2.0",
            sdk = 28,
            displayTitle = "2026 款第二代长安 X5 PLUS 1.5T 卓越 PRO",
        ),
    )

    @Test
    fun distinguishesExactUnverifiedPartialUnknownAndDisconnected() {
        assertEquals(VehicleMatchResult.Disconnected, VehicleLibraryMatcher.match(null, profiles))

        val exact = VehicleLibraryMatcher.match(
            ConnectedDeviceIdentity(
                manufacturer = "great_wall",
                model = "MOTORS-CQ9056",
                device = "g6sa",
                sdk = 27,
            ),
            profiles,
        )
        assertTrue(exact is VehicleMatchResult.Matched)
        assertEquals(VehicleMatchKind.EXACT, (exact as VehicleMatchResult.Matched).candidate.kind)
        assertEquals("CA-0001", exact.candidate.profile.id)

        val unverified = VehicleLibraryMatcher.match(
            ConnectedDeviceIdentity(
                manufacturer = "Great_Wall",
                model = "Motors-CQ9056",
                device = "g6sa",
                sdk = 28,
            ),
            profiles,
        )
        assertTrue(unverified is VehicleMatchResult.Matched)
        assertEquals(VehicleMatchKind.EXACT_FIRMWARE_UNVERIFIED, (unverified as VehicleMatchResult.Matched).candidate.kind)

        val partial = VehicleLibraryMatcher.match(
            ConnectedDeviceIdentity(manufacturer = "Great_Wall", model = "Other", device = "other", sdk = 27),
            profiles,
        )
        assertTrue(partial is VehicleMatchResult.PossibleMatches)
        assertEquals(VehicleMatchKind.POSSIBLE, (partial as VehicleMatchResult.PossibleMatches).candidates.single().kind)

        // Android version/SDK alone must never trigger a match.
        val sdkOnly = VehicleLibraryMatcher.match(
            ConnectedDeviceIdentity(brand = "未知", manufacturer = "Unknown", model = "Pixel", device = "panther", sdk = 27),
            profiles,
        )
        assertEquals(VehicleMatchResult.UnknownDevice, sdkOnly)
    }
}
