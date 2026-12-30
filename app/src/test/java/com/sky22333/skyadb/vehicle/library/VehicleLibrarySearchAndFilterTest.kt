package com.sky22333.skyadb.vehicle.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleLibrarySearchAndFilterTest {
    private val h6 = VehicleLibraryProfile(
        id = "CA-0001",
        brand = "哈弗",
        brandEn = "Haval",
        model = "H6 国潮版",
        year = "2021",
        trim = "国潮版",
        displayTitle = "2021 款哈弗 H6 国潮版",
        aliases = listOf("H6", "g6sa", "Motors-CQ9056", "Great_Wall"),
        androidRelease = "8.1.0",
        sdk = 27,
        manufacturer = "Great_Wall",
        productModel = "Motors-CQ9056",
        device = "g6sa",
        guidePath = "guides/CA-0001.md",
        completeness = ProfileCompleteness.ACTIONABLE,
        usbEvidence = ChannelEvidence(status = CapabilityStatus.VERIFIED),
        wirelessEvidence = ChannelEvidence(status = CapabilityStatus.UNKNOWN),
    )

    private val x5 = VehicleLibraryProfile(
        id = "CA-0002",
        brand = "长安",
        brandEn = "Changan",
        model = "第二代 X5 PLUS",
        year = "2026",
        trim = "1.5T 卓越 PRO",
        displayTitle = "2026 款第二代长安 X5 PLUS 1.5T 卓越 PRO",
        aliases = listOf("OnStyle", "OnStyle 5.2.0", "X5 PLUS"),
        platform = "OnStyle 5.2.0",
        androidRelease = "9.0",
        sdk = 28,
        guidePath = "guides/CA-0002.md",
        firmwareIdentifiers = mapOf("主机固件" to "SWC.2509.2617B3164"),
        completeness = ProfileCompleteness.ACTIONABLE,
        usbEvidence = ChannelEvidence(status = CapabilityStatus.VERIFIED),
        wirelessEvidence = ChannelEvidence(status = CapabilityStatus.UNKNOWN),
    )

    private val monjaro = VehicleLibraryProfile(
        id = "CA-0003",
        brand = "吉利",
        brandEn = "Geely",
        model = "星越 L",
        year = "2024",
        trim = "燃油版",
        displayTitle = "2024 款吉利星越 L",
        aliases = listOf("星越L", "银河OS", "8155"),
        platform = "银河 OS 2.0",
        guidePath = "guides/CA-0003.md",
        completeness = ProfileCompleteness.ACTIONABLE,
        usbEvidence = ChannelEvidence(status = CapabilityStatus.REPORTED, versionStatus = VersionApplicabilityStatus.VERSION_MISMATCH_RISK),
        wirelessEvidence = ChannelEvidence(status = CapabilityStatus.UNKNOWN),
    )

    private val tiggo8 = VehicleLibraryProfile(
        id = "CA-0009",
        brand = "奇瑞",
        brandEn = "Chery",
        model = "瑞虎 8 PLUS",
        year = "2021–2024",
        trim = "燃油版",
        displayTitle = "2021–2024 款奇瑞瑞虎 8 PLUS",
        aliases = listOf("雄狮智云", "Lion 5.0"),
        platform = "雄狮智云 Lion 4.0 / 5.0",
        guidePath = "guides/CA-0009.md",
        completeness = ProfileCompleteness.INCOMPLETE,
        missingGaps = listOf("缺少完整 ADB 实测链路"),
        usbEvidence = ChannelEvidence(status = CapabilityStatus.REPORTED),
        wirelessEvidence = ChannelEvidence(status = CapabilityStatus.UNKNOWN),
    )

    private val all = listOf(h6, x5, monjaro, tiggo8)

    private fun runFilter(
        query: String = "",
        brand: VehicleBrandSelection = VehicleBrandSelection.All,
        status: VehicleStatusFilter = VehicleStatusFilter.ALL,
        favoritesOnly: Boolean = false,
        favoriteIds: Set<String> = emptySet(),
    ) = VehicleLibraryFilterEngine.filter(all, query, brand, status, favoritesOnly, favoriteIds).map { it.id }

    @Test
    fun derivesBrandsDynamicallyAndSearchesAliasesYearsFirmwareAndIds() {
        assertEquals(listOf("哈弗", "长安", "吉利", "奇瑞"), VehicleLibraryFilterEngine.availableBrands(all))

        for (q in listOf("哈弗", "H6", "g6sa", "Motors-CQ9056", "2021 H6", "CA-0001")) {
            assertEquals("query=$q", listOf("CA-0001"), runFilter(query = q))
        }
        assertEquals(listOf("CA-0001", "CA-0009"), runFilter(query = "2021"))
        for (q in listOf("长安", "X5 PLUS", "OnStyle", "2026", "SWC.2509.2617B3164", "卓越 PRO")) {
            assertEquals("query=$q", listOf("CA-0002"), runFilter(query = q))
        }
        assertEquals(listOf("CA-0003"), runFilter(query = "星越L 8155"))
        assertEquals(listOf("CA-0009"), runFilter(query = "雄狮智云"))
    }

    @Test
    fun filtersByDynamicBrandStatusIncompleteFavoritesAndUnlisted() {
        assertEquals(listOf("CA-0001"), runFilter(brand = VehicleBrandSelection.Brand("哈弗")))
        assertEquals(listOf("CA-0002"), runFilter(brand = VehicleBrandSelection.Brand("长安")))
        assertEquals(listOf("CA-0003"), runFilter(brand = VehicleBrandSelection.Brand("吉利")))
        assertEquals(listOf("CA-0009"), runFilter(brand = VehicleBrandSelection.Brand("奇瑞")))
        assertTrue(runFilter(brand = VehicleBrandSelection.Unlisted).isEmpty())

        assertEquals(listOf("CA-0001", "CA-0002"), runFilter(status = VehicleStatusFilter.VERIFIED_ACCESS))
        assertEquals(listOf("CA-0001", "CA-0002", "CA-0003"), runFilter(status = VehicleStatusFilter.DOCUMENTED))
        assertEquals(listOf("CA-0009"), runFilter(status = VehicleStatusFilter.INCOMPLETE))
        assertEquals(listOf("CA-0003", "CA-0009"), runFilter(status = VehicleStatusFilter.PENDING_VERIFICATION))

        assertEquals(listOf("CA-0003"), runFilter(favoritesOnly = true, favoriteIds = setOf("CA-0003")))
        assertTrue(runFilter(query = "比亚迪 汉").isEmpty())
    }
}
