package com.sky22333.skyadb.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val BrandNavy = Color(0xFF0B1F3A)
val SignalMint = Color(0xFF00C896)
val BrandWhite = Color(0xFFFFFFFF)

val Success = Color(0xFF12A150)
val Warning = Color(0xFFB7791F)

@Immutable
data class CarAdbColorScheme(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val text: Color,
    val text2: Color,
    val text3: Color,
    val border: Color,
    val brand: Color,
    val onBrand: Color,
    val accent: Color,
    val accentText: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val code: Color,
    val codeText: Color,
    val chart: Color,
    val chartGrid: Color,
    val surfaceSunk: Color,
    val heroTop: Color,
    val heroBottom: Color,
    val onHero: Color,
    val onHeroSecondary: Color,
    val insetTileTop: Color,
    val insetTileBottom: Color,
)

val CarAdbLightColors = CarAdbColorScheme(
    bg = Color(0xFFF4F6F9),
    surface = BrandWhite,
    surface2 = Color(0xFFEEF2F6),
    text = BrandNavy,
    text2 = Color(0xFF4A5A70),
    text3 = Color(0xFF8492A6),
    border = Color(0xFFDCE3EB),
    brand = BrandNavy,
    onBrand = BrandWhite,
    accent = SignalMint,
    accentText = Color(0xFF00875F),
    onAccent = Color(0xFF03261B),
    accentContainer = Color(0xFFDDF7EE),
    success = Success,
    successContainer = Color(0xFFE2F6EA),
    warning = Warning,
    warningContainer = Color(0xFFFDF1DC),
    danger = Color(0xFFD93B3B),
    dangerContainer = Color(0xFFFDE6E6),
    info = Color(0xFF2F6FDB),
    infoContainer = Color(0xFFE5EEFC),
    code = Color(0xFF0E1B2C),
    codeText = Color(0xFFD7E1EE),
    chart = SignalMint,
    chartGrid = Color(0xFFE6EBF1),
    surfaceSunk = Color(0xFFEAECEF),
    heroTop = Color(0xFF13294B),
    heroBottom = BrandNavy,
    onHero = Color(0xFFF4F7FA),
    onHeroSecondary = Color(0xFF9FB0C4),
    insetTileTop = Color(0xFFFBFBFD),
    insetTileBottom = Color(0xFFF0F2F6),
)

val CarAdbDarkColors = CarAdbColorScheme(
    bg = Color(0xFF07121F),
    surface = Color(0xFF0E1D30),
    surface2 = Color(0xFF152840),
    text = Color(0xFFE8EEF5),
    text2 = Color(0xFFA9B6C7),
    text3 = Color(0xFF6F7F94),
    border = Color(0xFF22364F),
    brand = BrandWhite,
    onBrand = BrandNavy,
    accent = SignalMint,
    accentText = Color(0xFF3DDBAE),
    onAccent = Color(0xFF03261B),
    accentContainer = Color(0xFF0F3B33),
    success = Color(0xFF2BC46D),
    successContainer = Color(0xFF10331F),
    warning = Color(0xFFF2B636),
    warningContainer = Color(0xFF3A2C0C),
    danger = Color(0xFFF05A5A),
    dangerContainer = Color(0xFF3D1416),
    info = Color(0xFF6EA2FF),
    infoContainer = Color(0xFF13284A),
    code = Color(0xFF040B14),
    codeText = Color(0xFFD7E1EE),
    chart = SignalMint,
    chartGrid = Color(0xFF1C2F47),
    surfaceSunk = Color(0xFF0A1626),
    heroTop = Color(0xFF10243E),
    heroBottom = Color(0xFF07121F),
    onHero = Color(0xFFF2F6FA),
    onHeroSecondary = Color(0xFF8EA3BC),
    insetTileTop = Color(0xFF13253D),
    insetTileBottom = Color(0xFF0E1E33),
)

val LocalCarAdbColors = staticCompositionLocalOf { CarAdbLightColors }
