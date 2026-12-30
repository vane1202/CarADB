package com.sky22333.skyadb.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ThemeTokensTest {

    @Test
    fun brandColorsMatchDesignSystem10() {
        assertEquals(Color(0xFF0B1F3A), BrandNavy)
        assertEquals(Color(0xFF00C896), SignalMint)
        assertEquals(Color(0xFFFFFFFF), BrandWhite)
    }

    @Test
    fun lightAndDarkThemesHaveDistinctSurfacesAndReadableText() {
        assertEquals(Color(0xFFF4F6F9), CarAdbLightColors.bg)
        assertEquals(Color(0xFF07121F), CarAdbDarkColors.bg)
        assertNotEquals(CarAdbLightColors.bg, CarAdbDarkColors.bg)
        assertNotEquals(CarAdbLightColors.text, CarAdbLightColors.surface)
        assertNotEquals(CarAdbDarkColors.text, CarAdbDarkColors.surface)
        assertEquals(Color(0xFF00875F), CarAdbLightColors.accentText)
        assertEquals(Color(0xFF3DDBAE), CarAdbDarkColors.accentText)
        assertNotEquals(CarAdbLightColors.surfaceSunk, CarAdbLightColors.surface)
        assertNotEquals(CarAdbDarkColors.surfaceSunk, CarAdbDarkColors.surface)
        assertNotEquals(CarAdbLightColors.heroBottom, CarAdbLightColors.onHero)
        assertNotEquals(CarAdbDarkColors.heroBottom, CarAdbDarkColors.onHero)
    }
}
