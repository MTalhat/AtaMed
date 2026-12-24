package com.talha.atamed.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Semantic & isolation tokens that stay hue-stable even when Material You is enabled,
 * guaranteeing crisp contrast and zero wallpaper-hue collision inside department cards.
 */
@Immutable
data class AtaMedExtendedColors(
    val isDark: Boolean,
    val isDynamicActive: Boolean,
    val textMuted: Color,
    val railLine: Color,
    val accentGreen: Color,
    val accentBlue: Color,
    val warningAmber: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val errorRed: Color,
    // Hue-neutral substrate & text tokens used inside lecture cards when Material You is active
    val neutralCardBase: Color,
    val lessonTextPrimary: Color,
    val lessonTextSecondary: Color,
    val lessonTextMuted: Color,
    val staticLightCardHairline: Color,
)

internal val DarkExtendedColors = AtaMedExtendedColors(
    isDark = true,
    isDynamicActive = false,
    textMuted = Color(0xFFAFA69B),
    railLine = Color(0xFF2C2C34),
    accentGreen = Color(0xFF7FD19C),
    accentBlue = Color(0xFF93B8F5),
    warningAmber = Color(0xFFF6C978),
    warningContainer = Color(0xFF3E3016),
    onWarningContainer = Color(0xFFFCE3B3),
    errorRed = Color(0xFFF4877B),
    neutralCardBase = Color(0xFF18181B),
    lessonTextPrimary = Color(0xFFF4F1EC),
    lessonTextSecondary = Color(0xFFE0DAD1),
    lessonTextMuted = Color(0xFFAFA69B),
    staticLightCardHairline = Color.Transparent,
)

internal val LightExtendedColors = AtaMedExtendedColors(
    isDark = false,
    isDynamicActive = false,
    textMuted = Color(0xFF595149),
    railLine = Color(0xFFE2DCD2),
    accentGreen = Color(0xFF1E5F3E),
    accentBlue = Color(0xFF234B8A),
    warningAmber = Color(0xFF8C5308),
    warningContainer = Color(0xFFFBF0DA),
    onWarningContainer = Color(0xFF5E3705),
    errorRed = Color(0xFFAD2B22),
    neutralCardBase = Color(0xFFFFFFFF),
    lessonTextPrimary = Color(0xFF1F1C19),
    lessonTextSecondary = Color(0xFF3B342E),
    lessonTextMuted = Color(0xFF595149),
    staticLightCardHairline = Color(0xFFECE7DF),
)

internal val StaticDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFF08870),
    onPrimary = Color(0xFF26100A),
    primaryContainer = Color(0xFF4A251D),
    onPrimaryContainer = Color(0xFFFCDDD5),
    secondary = Color(0xFFCBBBA8),
    onSecondary = Color(0xFF241E18),
    secondaryContainer = Color(0xFF2E2A26),
    onSecondaryContainer = Color(0xFFEAE2D7),
    tertiary = Color(0xFFA2D5B3),
    onTertiary = Color(0xFF0E2B1A),
    tertiaryContainer = Color(0xFF1C3B28),
    onTertiaryContainer = Color(0xFFD5F2DE),
    background = Color(0xFF111113),
    onBackground = Color(0xFFF4F1EC),
    surface = Color(0xFF111113),
    onSurface = Color(0xFFF4F1EC),
    surfaceVariant = Color(0xFF28282F),
    onSurfaceVariant = Color(0xFFE0DAD1),
    surfaceContainerLowest = Color(0xFF0B0B0D),
    surfaceContainerLow = Color(0xFF19191D),
    surfaceContainer = Color(0xFF202025),
    surfaceContainerHigh = Color(0xFF28282F),
    surfaceContainerHighest = Color(0xFF32323A),
    outline = Color(0xFF44444F),
    outlineVariant = Color(0xFF2C2C34),
    error = Color(0xFFF4877B),
    onError = Color(0xFF3E0E0A),
    errorContainer = Color(0xFF4E201D),
    onErrorContainer = Color(0xFFFDDAD6),
)

internal val StaticLightColorScheme: ColorScheme = lightColorScheme(
    // Richer terracotta so crisp #FFFFFF onPrimary passes WCAG AA (~4.65:1)
    primary = Color(0xFFBD4B33),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFBE4DE),
    onPrimaryContainer = Color(0xFF3D160E),
    secondary = Color(0xFF6B5F53),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECE6DC),
    onSecondaryContainer = Color(0xFF2A241E),
    tertiary = Color(0xFF2B6043),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD7ECDF),
    onTertiaryContainer = Color(0xFF123020),
    background = Color(0xFFFAF8F5),
    onBackground = Color(0xFF1F1C19),
    surface = Color(0xFFFAF8F5),
    onSurface = Color(0xFF1F1C19),
    surfaceVariant = Color(0xFFEAE4DA),
    onSurfaceVariant = Color(0xFF3B342E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF3EFE8),
    surfaceContainerHigh = Color(0xFFEAE4DA),
    surfaceContainerHighest = Color(0xFFE0D9CD),
    outline = Color(0xFFCBC2B4),
    outlineVariant = Color(0xFFE5DFD5),
    error = Color(0xFFAD2B22),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE4E1),
    onErrorContainer = Color(0xFF691510),
)
