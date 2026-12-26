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
        capabilities = listOf(
            VehicleCapability(id = "usb_adb_readonly", name = "USB ADB", status = CapabilityStatus.VERIFIED),
        ),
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
        capabilities = listOf(
            VehicleCapability(id = "factory_mode", name = "工厂模式", status = CapabilityStatus.REPORTED),
        ),
    )

    private val all = listOf(h6, x5)

    private fun runFilter(
        query: String = "",
        brand: VehicleBrandFilter = VehicleBrandFilter.ALL,
        status: VehicleStatusFilter = VehicleStatusFilter.ALL,
        favoritesOnly: Boolean = false,
        favoriteIds: Set<String> = emptySet(),
    ) = VehicleLibraryFilterEngine.filter(all, query, brand, status, favoritesOnly, favoriteIds).map { it.id }

    @Test
    fun findsH6AndX5ByAllRequiredKeywords() {
        for (q in listOf("哈弗", "H6", "g6sa", "2021", "Motors-CQ9056", "2021 H6")) {
            assertEquals("query=$q", listOf("CA-0001"), runFilter(query = q))
        }
        for (q in listOf("长安", "X5 PLUS", "OnStyle", "2026", "长安 2026")) {
            assertEquals("query=$q", listOf("CA-0002"), runFilter(query = q))
        }
    }

    @Test
    fun filtersByBrandStatusFavoritesAndUnlistedReturnsEmpty() {
        assertEquals(listOf("CA-0001"), runFilter(brand = VehicleBrandFilter.HAVAL))
        assertEquals(listOf("CA-0002"), runFilter(brand = VehicleBrandFilter.CHANGAN))
        assertTrue(runFilter(brand = VehicleBrandFilter.OTHER_UNLISTED).isEmpty())

        assertEquals(listOf("CA-0001"), runFilter(status = VehicleStatusFilter.VERIFIED_ACCESS))
        assertEquals(listOf("CA-0001", "CA-0002"), runFilter(status = VehicleStatusFilter.DOCUMENTED))
        assertEquals(listOf("CA-0002"), runFilter(status = VehicleStatusFilter.PENDING_VERIFICATION))

        assertEquals(listOf("CA-0002"), runFilter(favoritesOnly = true, favoriteIds = setOf("CA-0002")))
        assertTrue(runFilter(query = "比亚迪 汉").isEmpty())
    }
}
