package com.pocketdev.advance_erp.core.designsystem

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.pocketdev.advance_erp.core.theme.DefaultThemeDesignTokens
import com.pocketdev.advance_erp.core.theme.LocalSemanticColors
import com.pocketdev.advance_erp.core.theme.LocalThemeDesignTokens
import com.pocketdev.advance_erp.core.theme.LocalThemePalette
import com.pocketdev.advance_erp.core.theme.ThemeDesignTokens
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.theme.buildMaterialColorScheme
import com.pocketdev.advance_erp.core.theme.buildThemePaletteTokens
import com.pocketdev.advance_erp.core.theme.semanticColorsFor

internal val LightColorScheme = buildMaterialColorScheme(ThemePreset.ROYAL_PURPLE, darkTheme = false)
internal val DarkColorScheme = buildMaterialColorScheme(ThemePreset.ROYAL_PURPLE, darkTheme = true)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun AdvanceErpTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themePreset: ThemePreset = ThemePreset.ROYAL_PURPLE,
    designTokens: ThemeDesignTokens = DefaultThemeDesignTokens,
    content: @Composable () -> Unit
) {
    val paletteTokens = buildThemePaletteTokens(themePreset, darkTheme)
    val colors = buildMaterialColorScheme(themePreset, darkTheme)
    val semanticColors = semanticColorsFor(darkTheme)
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        view.context.findActivity()?.window?.let { window ->
            window.decorView.setBackgroundColor(colors.background.toArgb())
            @Suppress("DEPRECATION")
            window.statusBarColor = colors.surface.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = colors.surface.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    val drawerTokens = drawerTokensFor(themePreset, darkTheme, paletteTokens, semanticColors)
    val settingsTokens = settingsTokensFor(themePreset, darkTheme, paletteTokens)
    val dashboardTokens = dashboardTokensFor(themePreset, darkTheme, paletteTokens, semanticColors)
    CompositionLocalProvider(
        LocalIsDarkTheme provides darkTheme,
        LocalThemePalette provides paletteTokens,
        LocalThemeDesignTokens provides designTokens,
        LocalSemanticColors provides semanticColors,
        LocalDrawerTokens provides drawerTokens,
        LocalSettingsTokens provides settingsTokens,
        LocalDashboardTokens provides dashboardTokens
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = ERPTypography,
            shapes = ERPShapes,
            content = content
        )
    }
}
