package com.talha.atamed.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.talha.atamed.data.prefs.ThemeMode

val LocalAtaMedExtendedColors = staticCompositionLocalOf { DarkExtendedColors }

/**
 * Convenience accessors backed by the active Material 3 ColorScheme (including full
 * dynamic surfaceContainerLowest..Highest roles when Material You is enabled) plus
 * invariant semantic and neutral-substrate card isolation tokens.
 */
object AtaMedColors {
    val IsDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalAtaMedExtendedColors.current.isDark
    val IsDynamicActive: Boolean
        @Composable @ReadOnlyComposable get() = LocalAtaMedExtendedColors.current.isDynamicActive

    val Background: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.background
    val Surface: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerLow
    val SurfaceContainerLowest: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerLowest
    val SurfaceContainerLow: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerLow
    val SurfaceContainer: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainer
    val SurfaceContainerHigh: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerHigh
    val SurfaceContainerHighest: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerHighest
    val SurfaceElevated: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerHigh

    val Border: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outlineVariant
    val NavDivider: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outlineVariant
    val RailLine: Color
        @Composable @ReadOnlyComposable get() = LocalAtaMedExtendedColors.current.railLine

    val TextPrimary: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurface
    val TextSecondary: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant
    val TextMuted: Color
        @Composable @ReadOnlyComposable get() = LocalAtaMedExtendedColors.current.textMuted

    // Hue-neutral text inside lecture cards (isolated from Material You wallpaper tint)
    val LessonTextPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalAtaMedExtendedColors.current.lessonTextPrimary
    val LessonTextSecondary: Color
        @Composable @ReadOnlyComposable get() = LocalAtaMedExtendedColors.current.lessonTextSecondary
    val LessonTextMuted: Color
        @Composable @ReadOnlyComposable get() = LocalAtaMedExtendedColors.current.lessonTextMuted

    val AccentGreen: Color
        @Composable @ReadOnlyComposable get() = LocalAtaMedExtendedColors.current.accentGreen
    val AccentBlue: Color
        @Composable @ReadOnlyComposable get() = LocalAtaMedExtendedColors.current.accentBlue
    val WarningAmber: Color
        @Composable @ReadOnlyComposable get() = LocalAtaMedExtendedColors.current.warningAmber
    val WarningContainer: Color
        @Composable @ReadOnlyComposable get() = LocalAtaMedExtendedColors.current.warningContainer
    val OnWarningContainer: Color
        @Composable @ReadOnlyComposable get() = LocalAtaMedExtendedColors.current.onWarningContainer
    val ErrorRed: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.error
    val ErrorContainer: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.errorContainer
    val OnErrorContainer: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onErrorContainer

    val ChromePrimary: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary
    val ChromeOnPrimary: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onPrimary
    val ChromePrimaryContainer: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primaryContainer
    val ChromeOnPrimaryContainer: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onPrimaryContainer

    /**
     * Structured-inspired tonal card fill:
     * - 0.14f Light / 0.17f Dark (active: 0.19f Light / 0.23f Dark)
     * - Under Material You, composites onto hue-neutral #18181B (Dark) / #FFFFFF (Light)
     *   so blue/green departments never turn muddy brown over warm/amber wallpaper palettes.
     */
    @Composable
    @ReadOnlyComposable
    fun lessonTonalFill(accent: Color, isActive: Boolean = false): Color {
        val ext = LocalAtaMedExtendedColors.current
        val alpha = when {
            ext.isDark && isActive -> 0.23f
            ext.isDark -> 0.17f
            isActive -> 0.19f
            else -> 0.14f
        }
        val base = if (ext.isDynamicActive) ext.neutralCardBase else MaterialTheme.colorScheme.surfaceContainerLow
        return accent.copy(alpha = alpha).compositeOver(base)
    }

    /**
     * Separation border for lecture cards:
     * - Under Material You: crisp 1dp departmentColor @ 0.30f so amber/ochre cards stand out
     *   cleanly against amber-tinted dynamic backgrounds.
     * - Under Static Light: subtle #ECE7DF hairline.
     * - Under Static Dark: borderless.
     */
    @Composable
    @ReadOnlyComposable
    fun lessonCardBorder(accent: Color): BorderStroke? {
        val ext = LocalAtaMedExtendedColors.current
        return when {
            ext.isDynamicActive -> BorderStroke(1.dp, accent.copy(alpha = 0.30f))
            !ext.isDark -> BorderStroke(1.dp, ext.staticLightCardHairline)
            else -> null
        }
    }
}

object AtaMedDimens {
    val CardRadius = 18.dp
    val SectionCardRadius = 18.dp
    val SquircleNodeSize = 36.dp
    val SquircleNodeRadius = 11.dp
    val WeekPillRadius = 14.dp
    val PillRadius = 8.dp
    val BorderWidth = 1.dp
    val AccentBarWidth = 4.dp
}

private val ThemeAnimSpec = tween<Color>(durationMillis = 180, easing = FastOutSlowInEasing)

@Composable
fun resolveIsDark(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
}

@Composable
fun AtaMedTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    useDynamicColor: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    animateThemeChanges: Boolean = true,
    content: @Composable () -> Unit,
) {
    val isDark = resolveIsDark(themeMode)
    val context = LocalContext.current
    val supportsDynamic = useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val targetScheme: ColorScheme = when {
        supportsDynamic && isDark -> dynamicDarkColorScheme(context)
        supportsDynamic -> dynamicLightColorScheme(context)
        isDark -> StaticDarkColorScheme
        else -> StaticLightColorScheme
    }

    val baseExtended = if (isDark) DarkExtendedColors else LightExtendedColors
    val extended = if (supportsDynamic) {
        baseExtended.copy(
            isDynamicActive = true,
            errorRed = targetScheme.error,
            railLine = targetScheme.outlineVariant,
        )
    } else {
        baseExtended
    }

    // Animate only the 7 core canvas/container/ink tokens to keep recomposition light on older devices.
    val resolvedScheme = if (animateThemeChanges) {
        val background = animateColorAsState(targetScheme.background, ThemeAnimSpec, label = "themeBg").value
        val surface = animateColorAsState(targetScheme.surface, ThemeAnimSpec, label = "themeSurface").value
        val surfaceContainerLow = animateColorAsState(
            targetScheme.surfaceContainerLow,
            ThemeAnimSpec,
            label = "themeSurfaceLow",
        ).value
        val surfaceContainer = animateColorAsState(
            targetScheme.surfaceContainer,
            ThemeAnimSpec,
            label = "themeSurfaceContainer",
        ).value
        val surfaceContainerHigh = animateColorAsState(
            targetScheme.surfaceContainerHigh,
            ThemeAnimSpec,
            label = "themeSurfaceHigh",
        ).value
        val onSurface = animateColorAsState(targetScheme.onSurface, ThemeAnimSpec, label = "themeOnSurface").value
        val primary = animateColorAsState(targetScheme.primary, ThemeAnimSpec, label = "themePrimary").value

        targetScheme.copy(
            background = background,
            surface = surface,
            surfaceContainerLow = surfaceContainerLow,
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            onSurface = onSurface,
            primary = primary,
        )
    } else {
        targetScheme
    }

    CompositionLocalProvider(LocalAtaMedExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = resolvedScheme,
            typography = AtaMedTypography,
            content = content,
        )
    }
}
