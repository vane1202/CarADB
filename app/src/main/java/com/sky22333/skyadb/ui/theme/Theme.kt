package com.sky22333.skyadb.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

object CarAdbTheme {
    val colors: CarAdbColorScheme
        @Composable get() = LocalCarAdbColors.current
}

@Composable
fun AdbManagerTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val carAdbColors = if (darkTheme) CarAdbDarkColors else CarAdbLightColors
    val miuixColors = if (darkTheme) {
        darkColorScheme().copy(
            primary = carAdbColors.accent,
            onPrimary = carAdbColors.onAccent,
            secondaryContainer = carAdbColors.accentContainer,
            onSecondaryContainer = carAdbColors.accentText,
            background = carAdbColors.bg,
            onBackground = carAdbColors.text,
            surface = carAdbColors.surface,
            onSurface = carAdbColors.text,
            surfaceContainer = carAdbColors.surface,
            surfaceContainerHigh = carAdbColors.surface2,
            onSurfaceVariantSummary = carAdbColors.text2,
            outline = carAdbColors.border,
            dividerLine = carAdbColors.border,
            error = carAdbColors.danger,
            errorContainer = carAdbColors.dangerContainer,
            onErrorContainer = carAdbColors.danger,
            windowDimming = Color.Black.copy(alpha = 0.35f),
        )
    } else {
        lightColorScheme().copy(
            primary = carAdbColors.brand,
            onPrimary = carAdbColors.onBrand,
            secondaryContainer = carAdbColors.accentContainer,
            onSecondaryContainer = carAdbColors.accentText,
            background = carAdbColors.bg,
            onBackground = carAdbColors.text,
            surface = carAdbColors.surface,
            onSurface = carAdbColors.text,
            surfaceContainer = carAdbColors.surface,
            surfaceContainerHigh = carAdbColors.surface2,
            onSurfaceVariantSummary = carAdbColors.text2,
            outline = carAdbColors.border,
            dividerLine = carAdbColors.border,
            error = carAdbColors.danger,
            errorContainer = carAdbColors.dangerContainer,
            onErrorContainer = carAdbColors.danger,
            windowDimming = Color.Black.copy(alpha = 0.10f),
        )
    }
    CompositionLocalProvider(LocalCarAdbColors provides carAdbColors) {
        MiuixTheme(colors = miuixColors, content = content)
    }
}
