package com.pocketdev.advance_erp.core.pdf.udre

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.pocketdev.advance_erp.core.theme.ActiveDocumentTheme
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.DocumentThemeColors
import com.pocketdev.advance_erp.core.theme.DocumentThemePalette
import com.pocketdev.advance_erp.core.theme.FinancialSemanticStatus
import com.pocketdev.advance_erp.core.theme.SharedThemeTokens
import com.pocketdev.advance_erp.core.theme.ThemeDarkSpec
import com.pocketdev.advance_erp.core.theme.ThemeLightSpec
import com.pocketdev.advance_erp.core.theme.ThemePreset
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Immutable foreground/background/border ARGB pair for financial and audit status indicators.
 */
@Immutable
data class UdreSemanticPair(
    val foreground: Int,
    val background: Int,
    val border: Int
)

/**
 * Fixed financial semantic tokens preserved across every application theme, paired with a
 * theme-derived neutral info badge so accounting meaning never shifts when themes change.
 */
@Immutable
data class UdreSemanticTokens(
    val positiveGreen: UdreSemanticPair = UdreSemanticPair(
        foreground = 0xFF15803D.toInt(),
        background = 0xFFDCFCE7.toInt(),
        border = 0xFF86EFAC.toInt()
    ),
    val warningAmber: UdreSemanticPair = UdreSemanticPair(
        foreground = 0xFFB45309.toInt(),
        background = 0xFFFEF3C7.toInt(),
        border = 0xFFFCD34D.toInt()
    ),
    val dangerRed: UdreSemanticPair = UdreSemanticPair(
        foreground = 0xFFB91C1C.toInt(),
        background = 0xFFFEE2E2.toInt(),
        border = 0xFFFCA5A5.toInt()
    ),
    val creditBlue: UdreSemanticPair = UdreSemanticPair(
        foreground = 0xFF1D4ED8.toInt(),
        background = 0xFFDBEAFE.toInt(),
        border = 0xFF93C5FD.toInt()
    ),
    val neutralTheme: UdreSemanticPair
) {
    fun forFinancialStatus(status: FinancialSemanticStatus): UdreSemanticPair = when (status) {
        FinancialSemanticStatus.FULLY_PAID -> positiveGreen
        FinancialSemanticStatus.OUTSTANDING,
        FinancialSemanticStatus.PARTIALLY_PAID,
        FinancialSemanticStatus.LOW_STOCK -> warningAmber
        FinancialSemanticStatus.OVERDUE,
        FinancialSemanticStatus.CANCELLED -> dangerRed
        FinancialSemanticStatus.ADVANCE_CREDIT -> creditBlue
    }

    fun forSignedFinancialMetric(
        amountMinor: Long,
        isCancelledOrReversed: Boolean = false
    ): UdreSemanticPair = when {
        isCancelledOrReversed -> dangerRed
        amountMinor > 0L -> positiveGreen
        amountMinor < 0L -> dangerRed
        else -> neutralTheme
    }
}

/**
 * Complete print-safe document token set resolved from the active application theme.
 * Always keeps white paper (`#FFFFFF`) regardless of Light/Dark mode.
 */
@Immutable
data class UdreThemeTokens(
    val presetId: String,
    val presetNameEn: String,
    val presetNameBn: String,
    val pageBackground: Int = DocumentThemePalette.PAGE_WHITE,
    val primaryDeep: Int,
    val primary: Int,
    val secondary: Int,
    val accent: Int,
    val accentBright: Int,
    val headerGradientStart: Int,
    val headerGradientEnd: Int,
    val headerAccentStripStart: Int,
    val headerAccentStripEnd: Int,
    val onHeaderPrimary: Int,
    val onHeaderSecondary: Int,
    val footerGradientStart: Int,
    val footerGradientEnd: Int,
    val footerText: Int,
    val onFooterBand: Int,
    val tableHeaderStart: Int,
    val tableHeaderEnd: Int,
    val tableHeaderText: Int,
    val tableRowEvenBg: Int,
    val tableRowOddBg: Int,
    val tableBorder: Int,
    val tableTotalRowBg: Int,
    val cardBackground: Int,
    val cardAltBackground: Int,
    val cardBorder: Int,
    val highlightBackground: Int,
    val highlightBorder: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textMuted: Int,
    val dividerColor: Int,
    val chartPalette: List<Int>,
    val semantic: UdreSemanticTokens
)

/**
 * Resolves print-safe UDRE theme tokens automatically from the application's active [ThemePreset]
 * or any arbitrary future [ThemeLightSpec] / [ThemeDarkSpec] without manual color lookups.
 */
object PdfThemeResolver {

    private const val PAGE_WHITE: Int = DocumentThemePalette.PAGE_WHITE
    private const val DEEP_INK: Int = 0xFF0B0E11.toInt()
    private const val HEADER_MUTED_LIGHT: Int = 0xFFE2E8F0.toInt()

    /**
     * Resolves synchronized tokens for [preset]. [appearanceMode] does not alter paper whiteness;
     * PDFs always remain white-background and print-friendly even when the app is in Dark Mode.
     */
    @Suppress("UNUSED_PARAMETER")
    fun resolve(
        preset: ThemePreset = ActiveDocumentTheme.currentPreset,
        appearanceMode: AppearanceMode = AppearanceMode.LIGHT
    ): UdreThemeTokens {
        val docColors: DocumentThemeColors = DocumentThemePalette.forPreset(preset)
        return fromDocumentColors(
            presetId = preset.id,
            nameEn = preset.nameEn,
            nameBn = preset.nameBn,
            docColors = docColors,
            lightSpec = preset.light
        )
    }

    /**
     * Algorithmic resolver for arbitrary or future [ThemeLightSpec] + [ThemeDarkSpec] definitions.
     * Guarantees white paper background, high-contrast header/table fills, and accessible ink tokens
     * without requiring hardcoded additions per theme.
     */
    fun resolveFromThemeSpecs(
        id: String,
        nameEn: String,
        nameBn: String,
        light: ThemeLightSpec,
        dark: ThemeDarkSpec
    ): UdreThemeTokens {
        val rawPrimary = composeColorToArgb(light.primary)
        val rawAccent = composeColorToArgb(light.accent)
        val rawDarkAccent = composeColorToArgb(dark.accent)

        val primary = darkenUntilWhiteContrast(rawPrimary, minContrast = 4.5)
        val primaryDeep = darkenUntilWhiteContrast(blendArgb(primary, DEEP_INK, 0.32f), minContrast = 5.5)
        val accent = darkenUntilContrastOnWhite(rawAccent, minContrast = 3.2)
        val secondary = darkenUntilWhiteContrast(blendArgb(primary, accent, 0.35f), minContrast = 4.5)
        val accentBright = blendArgb(rawDarkAccent, PAGE_WHITE, 0.14f)

        val textPrimary = composeColorToArgb(SharedThemeTokens.LightPrimaryText)
        val textSecondary = darkenUntilContrastOnWhite(
            composeColorToArgb(SharedThemeTokens.LightSecondaryText),
            minContrast = 4.8
        )
        val textMuted = darkenUntilContrastOnWhite(0xFF5A6270.toInt(), minContrast = 4.5)

        val headerStart = primaryDeep
        val headerEnd = darkenUntilWhiteContrast(blendArgb(primary, accent, 0.22f), minContrast = 4.5)
        val tableHeaderStart = darkenUntilWhiteContrast(blendArgb(primaryDeep, primary, 0.40f), minContrast = 4.5)
        val tableHeaderEnd = darkenUntilWhiteContrast(blendArgb(primary, secondary, 0.35f), minContrast = 4.5)

        val cardBackground = blendArgb(PAGE_WHITE, primary, 0.045f)
        val cardAltBackground = blendArgb(PAGE_WHITE, primary, 0.085f)
        val cardBorder = blendArgb(PAGE_WHITE, primary, 0.22f)
        val tableRowOddBg = blendArgb(PAGE_WHITE, primary, 0.030f)
        val tableBorder = blendArgb(PAGE_WHITE, primary, 0.16f)
        val dividerColor = blendArgb(PAGE_WHITE, primary, 0.14f)
        val highlightBackground = blendArgb(PAGE_WHITE, accent, 0.12f)
        val highlightBorder = blendArgb(PAGE_WHITE, accent, 0.38f)
        val neutralBorder = blendArgb(PAGE_WHITE, primary, 0.30f)

        val semantic = UdreSemanticTokens(
            neutralTheme = UdreSemanticPair(
                foreground = primary,
                background = cardAltBackground,
                border = neutralBorder
            )
        )

        val onHeaderSecondary = ensureMinContrastOnDark(HEADER_MUTED_LIGHT, headerEnd, minContrast = 4.5)

        return UdreThemeTokens(
            presetId = id,
            presetNameEn = nameEn,
            presetNameBn = nameBn,
            pageBackground = PAGE_WHITE,
            primaryDeep = primaryDeep,
            primary = primary,
            secondary = secondary,
            accent = accent,
            accentBright = accentBright,
            headerGradientStart = headerStart,
            headerGradientEnd = headerEnd,
            headerAccentStripStart = accent,
            headerAccentStripEnd = secondary,
            onHeaderPrimary = PAGE_WHITE,
            onHeaderSecondary = onHeaderSecondary,
            footerGradientStart = headerStart,
            footerGradientEnd = headerEnd,
            footerText = textMuted,
            onFooterBand = PAGE_WHITE,
            tableHeaderStart = tableHeaderStart,
            tableHeaderEnd = tableHeaderEnd,
            tableHeaderText = PAGE_WHITE,
            tableRowEvenBg = PAGE_WHITE,
            tableRowOddBg = tableRowOddBg,
            tableBorder = tableBorder,
            tableTotalRowBg = cardAltBackground,
            cardBackground = cardBackground,
            cardAltBackground = cardAltBackground,
            cardBorder = cardBorder,
            highlightBackground = highlightBackground,
            highlightBorder = highlightBorder,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            textMuted = textMuted,
            dividerColor = dividerColor,
            chartPalette = buildChartPalette(primary, accent, secondary, primaryDeep),
            semantic = semantic
        )
    }

    private fun fromDocumentColors(
        presetId: String,
        nameEn: String,
        nameBn: String,
        docColors: DocumentThemeColors,
        lightSpec: ThemeLightSpec
    ): UdreThemeTokens {
        val primary = darkenUntilWhiteContrast(docColors.brandPrimary, minContrast = 4.5)
        val primaryDeep = darkenUntilWhiteContrast(docColors.brandDeep, minContrast = 5.5)
        val accent = docColors.accentPrimary
        val secondary = darkenUntilWhiteContrast(
            blendArgb(docColors.brandPrimary, docColors.accentPrimary, 0.32f),
            minContrast = 4.5
        )
        val textPrimary = darkenUntilContrastOnWhite(docColors.textPrimary, minContrast = 7.0)
        val textSecondary = darkenUntilContrastOnWhite(docColors.textSecondary, minContrast = 4.8)
        val textMuted = darkenUntilContrastOnWhite(docColors.textMuted, minContrast = 4.5)

        val headerStart = primaryDeep
        val headerEnd = primary
        val tableHeaderStart = darkenUntilWhiteContrast(docColors.tableHeaderStart, minContrast = 4.5)
        val tableHeaderEnd = darkenUntilWhiteContrast(docColors.tableHeaderEnd, minContrast = 4.5)
        val highlightBg = blendArgb(PAGE_WHITE, accent, 0.10f)
        val highlightBorder = blendArgb(PAGE_WHITE, accent, 0.35f)
        val onHeaderSecondary = ensureMinContrastOnDark(HEADER_MUTED_LIGHT, headerEnd, minContrast = 4.5)
        val lightAccentArgb = composeColorToArgb(lightSpec.accent)

        val semantic = UdreSemanticTokens(
            neutralTheme = UdreSemanticPair(
                foreground = primary,
                background = docColors.sectionBoxAltBg,
                border = docColors.sectionBoxBorder
            )
        )

        return UdreThemeTokens(
            presetId = presetId,
            presetNameEn = nameEn,
            presetNameBn = nameBn,
            pageBackground = PAGE_WHITE,
            primaryDeep = primaryDeep,
            primary = primary,
            secondary = secondary,
            accent = accent,
            accentBright = docColors.accentBright,
            headerGradientStart = headerStart,
            headerGradientEnd = headerEnd,
            headerAccentStripStart = accent,
            headerAccentStripEnd = darkenUntilContrastOnWhite(lightAccentArgb, 3.0),
            onHeaderPrimary = PAGE_WHITE,
            onHeaderSecondary = onHeaderSecondary,
            footerGradientStart = headerStart,
            footerGradientEnd = headerEnd,
            footerText = textMuted,
            onFooterBand = PAGE_WHITE,
            tableHeaderStart = tableHeaderStart,
            tableHeaderEnd = tableHeaderEnd,
            tableHeaderText = PAGE_WHITE,
            tableRowEvenBg = PAGE_WHITE,
            tableRowOddBg = docColors.tableRowAltBg,
            tableBorder = docColors.sectionBoxBorder,
            tableTotalRowBg = docColors.sectionBoxAltBg,
            cardBackground = docColors.sectionBoxBg,
            cardAltBackground = docColors.sectionBoxAltBg,
            cardBorder = docColors.sectionBoxBorder,
            highlightBackground = highlightBg,
            highlightBorder = highlightBorder,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            textMuted = textMuted,
            dividerColor = docColors.dividerSubtle,
            chartPalette = buildChartPalette(primary, accent, secondary, primaryDeep),
            semantic = semantic
        )
    }

    private fun buildChartPalette(
        primary: Int,
        accent: Int,
        secondary: Int,
        primaryDeep: Int
    ): List<Int> = listOf(
        primary,
        accent,
        secondary,
        0xFF15803D.toInt(),
        0xFFB45309.toInt(),
        primaryDeep
    )

    fun composeColorToArgb(color: Color): Int {
        val a = (color.alpha * 255f).roundToInt().coerceIn(0, 255)
        val r = (color.red * 255f).roundToInt().coerceIn(0, 255)
        val g = (color.green * 255f).roundToInt().coerceIn(0, 255)
        val b = (color.blue * 255f).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun wcagContrastRatio(foregroundArgb: Int, backgroundArgb: Int): Double =
        DocumentThemePalette.wcagContrastRatio(foregroundArgb, backgroundArgb)

    fun blendArgb(baseArgb: Int, overlayArgb: Int, fraction: Float): Int {
        val t = fraction.coerceIn(0f, 1f)
        val inv = 1f - t
        val r = (DocumentThemePalette.argbRed(baseArgb) * inv + DocumentThemePalette.argbRed(overlayArgb) * t)
            .roundToInt().coerceIn(0, 255)
        val g = (DocumentThemePalette.argbGreen(baseArgb) * inv + DocumentThemePalette.argbGreen(overlayArgb) * t)
            .roundToInt().coerceIn(0, 255)
        val b = (DocumentThemePalette.argbBlue(baseArgb) * inv + DocumentThemePalette.argbBlue(overlayArgb) * t)
            .roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun darkenUntilWhiteContrast(argb: Int, minContrast: Double = 4.5): Int {
        var current = argb or (0xFF shl 24)
        if (wcagContrastRatio(PAGE_WHITE, current) >= minContrast) return current
        var step = 0.05f
        while (step <= 1.0f) {
            current = blendArgb(argb or (0xFF shl 24), DEEP_INK, step)
            if (wcagContrastRatio(PAGE_WHITE, current) >= minContrast) return current
            step += 0.05f
        }
        return DEEP_INK
    }

    fun darkenUntilContrastOnWhite(argb: Int, minContrast: Double = 4.5): Int {
        var current = argb or (0xFF shl 24)
        if (wcagContrastRatio(current, PAGE_WHITE) >= minContrast) return current
        var step = 0.05f
        while (step <= 1.0f) {
            current = blendArgb(argb or (0xFF shl 24), DEEP_INK, step)
            if (wcagContrastRatio(current, PAGE_WHITE) >= minContrast) return current
            step += 0.05f
        }
        return DEEP_INK
    }

    private fun ensureMinContrastOnDark(fgArgb: Int, darkBgArgb: Int, minContrast: Double): Int {
        if (wcagContrastRatio(fgArgb, darkBgArgb) >= minContrast) return fgArgb
        return PAGE_WHITE
    }

    @Suppress("unused")
    private fun channelLuminance(component: Int): Double {
        val s = component / 255.0
        return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }
}
