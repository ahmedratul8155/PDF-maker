package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode { DARK, LIGHT, SYSTEM }

@Immutable
data class PdflyExtendedColors(
    val neonBlue: Color,
    val softPink: Color,
    val electricPurple: Color,
    val mintSuccess: Color,
    val amberGlow: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val isDark: Boolean
)

val LocalPdflyColors = staticCompositionLocalOf {
    PdflyExtendedColors(
        neonBlue = NeonBlue,
        softPink = SoftPink,
        electricPurple = ElectricViolet,
        mintSuccess = MintSuccess,
        amberGlow = AmberGlow,
        glassSurface = IndigoCard,
        glassBorder = IndigoOutline,
        isDark = true
    )
}

private val PdflyDarkColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2B1D5E),
    onPrimaryContainer = SoftLavender,
    secondary = NeonBlue,
    onSecondary = Color(0xFF042235),
    secondaryContainer = Color(0xFF0D334D),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = SoftPink,
    onTertiary = Color(0xFF3E0A24),
    tertiaryContainer = Color(0xFF4B1536),
    onTertiaryContainer = Color(0xFFFBCFE8),
    background = MidnightBg,
    onBackground = TextPrimaryDark,
    surface = IndigoSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = IndigoCard,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = IndigoSurface,
    surfaceContainer = IndigoCard,
    surfaceContainerHigh = IndigoCardElevated,
    outline = IndigoOutline,
    outlineVariant = Color(0xFF28224D),
    error = CoralError,
    onError = Color(0xFF3D0614)
)

private val PdflyLightColorScheme = lightColorScheme(
    primary = DeepVioletPrimary,
    onPrimary = Color.White,
    primaryContainer = LightCardElevated,
    onPrimaryContainer = DeepVioletPrimary,
    secondary = SkyBlueAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0369A1),
    tertiary = PinkAccentLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFCE7F3),
    onTertiaryContainer = Color(0xFF9D174D),
    background = LavenderBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightCardAlt,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightCardAlt,
    surfaceContainerHigh = LightCardElevated,
    outline = LightOutline,
    outlineVariant = Color(0xFFE6E0FA),
    error = Color(0xFFE11D48),
    onError = Color.White
)

private val PdflyShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PdflyTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) PdflyDarkColorScheme else PdflyLightColorScheme
    val extendedColors = if (isDark) {
        PdflyExtendedColors(
            neonBlue = NeonBlue,
            softPink = SoftPink,
            electricPurple = ElectricViolet,
            mintSuccess = MintSuccess,
            amberGlow = AmberGlow,
            glassSurface = IndigoCard.copy(alpha = 0.78f),
            glassBorder = IndigoOutline.copy(alpha = 0.75f),
            isDark = true
        )
    } else {
        PdflyExtendedColors(
            neonBlue = SkyBlueAccent,
            softPink = PinkAccentLight,
            electricPurple = DeepVioletPrimary,
            mintSuccess = Color(0xFF059669),
            amberGlow = Color(0xFFD97706),
            glassSurface = LightSurface.copy(alpha = 0.88f),
            glassBorder = LightOutline.copy(alpha = 0.85f),
            isDark = false
        )
    }

    CompositionLocalProvider(LocalPdflyColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PdflyTypography,
            shapes = PdflyShapes,
            content = content
        )
    }
}
