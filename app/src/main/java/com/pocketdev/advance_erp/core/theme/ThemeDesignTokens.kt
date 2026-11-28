package com.pocketdev.advance_erp.core.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

/**
 * Global spacing, corner radii, elevation, touch target, and typography design tokens.
 */
@Immutable
data class ThemeDesignTokens(
    val screenHorizontalPadding: Dp = 16.dp,
    val space4: Dp = 4.dp,
    val space8: Dp = 8.dp,
    val space12: Dp = 12.dp,
    val space16: Dp = 16.dp,
    val space24: Dp = 24.dp,
    val cardCornerRadius: Dp = 20.dp,
    val heroCardRadius: Dp = 24.dp,
    val buttonCornerRadius: Dp = 14.dp,
    val searchFieldRadius: Dp = 16.dp,
    val bottomNavRadius: Dp = 28.dp,
    val dialogRadius: Dp = 24.dp,
    val fabSize: Dp = 56.dp,
    val minTouchTarget: Dp = 48.dp,
    val standardIconSize: Dp = 24.dp,
    val cardElevationMin: Dp = 1.dp,
    val cardElevationDefault: Dp = 2.dp,
    val cardElevationMax: Dp = 3.dp,
    val floatingElevationMin: Dp = 4.dp,
    val floatingElevationDefault: Dp = 5.dp,
    val floatingElevationMax: Dp = 6.dp,
    val bodyTextMin: TextUnit = 14.sp,
    val bodyTextDefault: TextUnit = 15.sp,
    val bodyTextMax: TextUnit = 16.sp,
    val sectionHeadingMin: TextUnit = 18.sp,
    val sectionHeadingMax: TextUnit = 20.sp,
    val screenTitleMin: TextUnit = 22.sp,
    val screenTitleMax: TextUnit = 24.sp
)

val DefaultThemeDesignTokens = ThemeDesignTokens()

/**
 * Theme-derived semantic surface, gradient, text, and border tokens complementing [ColorScheme].
 */
@Immutable
data class ThemePaletteTokens(
    val preset: ThemePreset,
    val isDark: Boolean,
    val primary: Color,
    val onPrimary: Color,
    val accent: Color,
    val onAccent: Color,
    val background: Color,
    val surface: Color,
    val cardSurface: Color,
    val surfaceVariant: Color,
    val container: Color,
    val onContainer: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val disabledText: Color,
    val outline: Color,
    val outlineVariant: Color,
    val brandGradientStart: Color,
    val brandGradientEnd: Color,
    val onBrandGradient: Color,
    val onBrandGradientMuted: Color,
    val surfaceGradientStart: Color,
    val surfaceGradientEnd: Color
) {
    val brandGradientColors: List<Color>
        get() = listOf(brandGradientStart, brandGradientEnd)

    val gentleSurfaceGradientColors: List<Color>
        get() = listOf(surfaceGradientStart, surfaceGradientEnd)
}

/**
 * WCAG 2.1 contrast ratio calculation between two opaque colors.
 */
fun contrastRatio(first: Color, second: Color): Double {
    val l1 = first.luminance().toDouble()
    val l2 = second.luminance().toDouble()
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
}

/**
 * Selects whichever candidate foreground color provides stronger contrast against [background],
 * avoiding unreadable white text on light accents in either Light or Dark mode.
 */
fun accessibleContentColorFor(
    background: Color,
    darkCandidate: Color = SharedThemeTokens.LightPrimaryText,
    lightCandidate: Color = Color.White
): Color {
    val darkContrast = contrastRatio(background, darkCandidate)
    val lightContrast = contrastRatio(background, lightCandidate)
    if (lightContrast >= 4.5 && lightContrast >= darkContrast) {
        return lightCandidate
    }
    if (darkContrast >= 4.5) {
        return darkCandidate
    }
    if (lightContrast >= darkContrast) {
        return lightCandidate
    }
    val deepInk = Color(0xFF0B0E11)
    return if (contrastRatio(background, deepInk) >= 4.5) deepInk else darkCandidate
}

fun buildThemePaletteTokens(preset: ThemePreset, darkTheme: Boolean): ThemePaletteTokens {
    return if (!darkTheme) {
        val spec = preset.light
        val onPrimary = accessibleContentColorFor(
            background = spec.primary,
            darkCandidate = SharedThemeTokens.LightPrimaryText,
            lightCandidate = Color.White
        )
        val onAccent = accessibleContentColorFor(
            background = spec.accent,
            darkCandidate = preset.dark.background,
            lightCandidate = Color.White
        )
        val onContainer = accessibleContentColorFor(
            background = spec.container,
            darkCandidate = spec.primary,
            lightCandidate = Color.White
        ).let { candidate ->
            if (contrastRatio(spec.container, candidate) >= 4.5) candidate else SharedThemeTokens.LightPrimaryText
        }
        val surfaceVariant = lerp(spec.background, spec.container, 0.55f)
        val outlineVariant = lerp(SharedThemeTokens.LightOutline, SharedThemeTokens.LightCardSurface, 0.35f)
        ThemePaletteTokens(
            preset = preset,
            isDark = false,
            primary = spec.primary,
            onPrimary = onPrimary,
            accent = spec.accent,
            onAccent = onAccent,
            background = spec.background,
            surface = SharedThemeTokens.LightCardSurface,
            cardSurface = SharedThemeTokens.LightCardSurface,
            surfaceVariant = surfaceVariant,
            container = spec.container,
            onContainer = onContainer,
            primaryText = SharedThemeTokens.LightPrimaryText,
            secondaryText = SharedThemeTokens.LightSecondaryText,
            disabledText = SharedThemeTokens.LightDisabledText,
            outline = SharedThemeTokens.LightOutline,
            outlineVariant = outlineVariant,
            brandGradientStart = spec.primary,
            brandGradientEnd = spec.accent,
            onBrandGradient = Color.White,
            onBrandGradientMuted = Color.White.copy(alpha = 0.88f),
            surfaceGradientStart = spec.container,
            surfaceGradientEnd = spec.background
        )
    } else {
        val spec = preset.dark
        val onPrimary = accessibleContentColorFor(
            background = spec.accent,
            darkCandidate = spec.background,
            lightCandidate = SharedThemeTokens.DarkPrimaryText
        )
        val surfaceVariant = lerp(spec.surface, spec.container, 0.55f)
        val outlineVariant = lerp(SharedThemeTokens.DarkOutline, spec.surface, 0.45f)
        // Dark branded gradients stay deep so light/white hero text preserves high contrast.
        val heroStart = lerp(spec.background, spec.container, 0.65f)
        val heroEnd = lerp(spec.container, preset.light.primary, 0.42f)
        val onBrand = accessibleContentColorFor(
            background = heroEnd,
            darkCandidate = spec.background,
            lightCandidate = SharedThemeTokens.DarkPrimaryText
        )
        ThemePaletteTokens(
            preset = preset,
            isDark = true,
            primary = spec.accent,
            onPrimary = onPrimary,
            accent = spec.accent,
            onAccent = onPrimary,
            background = spec.background,
            surface = spec.surface,
            cardSurface = spec.surface,
            surfaceVariant = surfaceVariant,
            container = spec.container,
            onContainer = SharedThemeTokens.DarkPrimaryText,
            primaryText = SharedThemeTokens.DarkPrimaryText,
            secondaryText = SharedThemeTokens.DarkSecondaryText,
            disabledText = SharedThemeTokens.DarkDisabledText,
            outline = SharedThemeTokens.DarkOutline,
            outlineVariant = outlineVariant,
            brandGradientStart = heroStart,
            brandGradientEnd = heroEnd,
            onBrandGradient = onBrand,
            onBrandGradientMuted = onBrand.copy(alpha = 0.82f),
            surfaceGradientStart = spec.container,
            surfaceGradientEnd = spec.surface
        )
    }
}

fun buildMaterialColorScheme(preset: ThemePreset, darkTheme: Boolean): ColorScheme {
    val tokens = buildThemePaletteTokens(preset, darkTheme)
    val semantic = semanticColorsFor(darkTheme)
    return if (!darkTheme) {
        val secondaryContainer = lerp(tokens.container, tokens.cardSurface, 0.35f)
        val tertiary = lerp(tokens.primary, tokens.accent, 0.45f)
        val onTertiary = accessibleContentColorFor(
            background = tertiary,
            darkCandidate = tokens.primaryText,
            lightCandidate = Color.White
        )
        lightColorScheme(
            primary = tokens.primary,
            onPrimary = tokens.onPrimary,
            primaryContainer = tokens.container,
            onPrimaryContainer = tokens.onContainer,
            secondary = tokens.accent,
            onSecondary = tokens.onAccent,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = tokens.primaryText,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tokens.container,
            onTertiaryContainer = tokens.onContainer,
            background = tokens.background,
            onBackground = tokens.primaryText,
            surface = tokens.surface,
            onSurface = tokens.primaryText,
            surfaceVariant = tokens.surfaceVariant,
            onSurfaceVariant = tokens.secondaryText,
            surfaceTint = tokens.primary,
            outline = tokens.outline,
            outlineVariant = tokens.outlineVariant,
            error = semantic.overdue.foreground,
            onError = Color.White,
            errorContainer = semantic.overdue.background,
            onErrorContainer = semantic.overdue.foreground
        )
    } else {
        val secondary = lerp(tokens.accent, SharedThemeTokens.DarkPrimaryText, 0.16f)
        val onSecondary = accessibleContentColorFor(
            background = secondary,
            darkCandidate = tokens.background,
            lightCandidate = SharedThemeTokens.DarkPrimaryText
        )
        val secondaryContainer = lerp(tokens.surface, tokens.container, 0.65f)
        darkColorScheme(
            primary = tokens.primary,
            onPrimary = tokens.onPrimary,
            primaryContainer = tokens.container,
            onPrimaryContainer = tokens.onContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = tokens.primaryText,
            tertiary = tokens.accent,
            onTertiary = tokens.onAccent,
            tertiaryContainer = tokens.container,
            onTertiaryContainer = tokens.onContainer,
            background = tokens.background,
            onBackground = tokens.primaryText,
            surface = tokens.surface,
            onSurface = tokens.primaryText,
            surfaceVariant = tokens.surfaceVariant,
            onSurfaceVariant = tokens.secondaryText,
            surfaceTint = tokens.primary,
            outline = tokens.outline,
            outlineVariant = tokens.outlineVariant,
            error = semantic.overdue.foreground,
            onError = preset.dark.background,
            errorContainer = semantic.overdue.background,
            onErrorContainer = semantic.overdue.foreground
        )
    }
}

val LocalThemeDesignTokens = staticCompositionLocalOf { DefaultThemeDesignTokens }
val LocalThemePalette = staticCompositionLocalOf {
    buildThemePaletteTokens(ThemePreset.ROYAL_PURPLE, darkTheme = false)
}

/**
 * Convenience entry point for Compose screens to read centralized tokens consistently.
 */
object ErpTheme {
    val palette: ThemePaletteTokens
        @Composable @ReadOnlyComposable get() = LocalThemePalette.current

    val semantic: SemanticColors
        @Composable @ReadOnlyComposable get() = LocalSemanticColors.current

    val design: ThemeDesignTokens
        @Composable @ReadOnlyComposable get() = LocalThemeDesignTokens.current

    val colorScheme
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme
}
