package com.pocketdev.advance_erp.core.theme

import androidx.compose.runtime.Immutable
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Print-safe document color palette derived from [ThemePreset] for PDFs,
 * WhatsApp HD image cards, internal reports, labels, and Excel exports.
 *
 * Uses pure Kotlin ARGB integer math (no `android.graphics.Color` calls) so
 * spec builders and pure-JVM unit tests remain 100% framework-independent.
 */
@Immutable
data class DocumentThemeColors(
    val preset: ThemePreset,
    val brandDeep: Int,
    val brandPrimary: Int,
    val brandBright: Int,
    val accentPrimary: Int,
    val accentBright: Int,
    val waveHighlight: Int,
    val pageWhite: Int = 0xFFFFFFFF.toInt(),
    val cardOuterBackdrop: Int,
    val sectionBoxBg: Int,
    val sectionBoxAltBg: Int,
    val sectionBoxBorder: Int,
    val tableHeaderStart: Int,
    val tableHeaderEnd: Int,
    val tableRowAltBg: Int,
    val dividerSubtle: Int,
    val textPrimary: Int = 0xFF1E232B.toInt(),
    val textSecondary: Int = 0xFF4B5262.toInt(),
    val textMuted: Int = 0xFF687082.toInt(),
    val textOnBrand: Int = 0xFFFFFFFF.toInt()
)

object DocumentThemePalette {

    const val PAGE_WHITE: Int = 0xFFFFFFFF.toInt()

    private val royalPurple = buildPalette(
        preset = ThemePreset.ROYAL_PURPLE,
        brandDeep = 0xFF3B0E68.toInt(),
        brandPrimary = 0xFF6A1B9A.toInt(),
        brandBright = 0xFF8E24AA.toInt(),
        accentPrimary = 0xFF299DB2.toInt(),
        accentBright = 0xFF4DD0E1.toInt(),
        waveHighlight = 0xFFD1B3FF.toInt(),
        tableHeaderStart = 0xFF5B168C.toInt(),
        tableHeaderEnd = 0xFF8A2BE2.toInt(),
        cardOuterBackdrop = 0xFFF5F0FA.toInt(),
        sectionBoxBg = 0xFFF7F4FC.toInt(),
        sectionBoxAltBg = 0xFFF1EBF9.toInt(),
        sectionBoxBorder = 0xFFE5DBF3.toInt(),
        tableRowAltBg = 0xFFFAF8FD.toInt(),
        dividerSubtle = 0xFFE8E2F2.toInt(),
        textPrimary = 0xFF1E1B2E.toInt(),
        textSecondary = 0xFF4B445C.toInt(),
        textMuted = 0xFF6E6782.toInt()
    )

    private val graphite = buildPalette(
        preset = ThemePreset.GRAPHITE,
        brandDeep = 0xFF1E2530.toInt(),
        brandPrimary = 0xFF303945.toInt(),
        brandBright = 0xFF475569.toInt(),
        accentPrimary = 0xFF52657A.toInt(),
        accentBright = 0xFF93A8C1.toInt(),
        waveHighlight = 0xFFB0BBC9.toInt(),
        tableHeaderStart = 0xFF232B36.toInt(),
        tableHeaderEnd = 0xFF435061.toInt()
    )

    private val oceanTeal = buildPalette(
        preset = ThemePreset.OCEAN_TEAL,
        brandDeep = 0xFF153B36.toInt(),
        brandPrimary = 0xFF265750.toInt(),
        brandBright = 0xFF33736A.toInt(),
        accentPrimary = 0xFF2B7A8B.toInt(),
        accentBright = 0xFF7AD3C8.toInt(),
        waveHighlight = 0xFF83C5BA.toInt(),
        tableHeaderStart = 0xFF1A433D.toInt(),
        tableHeaderEnd = 0xFF316E65.toInt()
    )

    private val dustyRose = buildPalette(
        preset = ThemePreset.DUSTY_ROSE,
        brandDeep = 0xFF4E2D40.toInt(),
        brandPrimary = 0xFF70485F.toInt(),
        brandBright = 0xFF885773.toInt(),
        accentPrimary = 0xFF9A6683.toInt(),
        accentBright = 0xFFE2B6CE.toInt(),
        waveHighlight = 0xFFD5A5C0.toInt(),
        tableHeaderStart = 0xFF583348.toInt(),
        tableHeaderEnd = 0xFF855470.toInt()
    )

    private val champagneGold = buildPalette(
        preset = ThemePreset.CHAMPAGNE_GOLD,
        brandDeep = 0xFF43331E.toInt(),
        brandPrimary = 0xFF624D32.toInt(),
        brandBright = 0xFF7C623F.toInt(),
        accentPrimary = 0xFF96784B.toInt(),
        accentBright = 0xFFE5CA99.toInt(),
        waveHighlight = 0xFFD9BC8D.toInt(),
        tableHeaderStart = 0xFF4E3B24.toInt(),
        tableHeaderEnd = 0xFF7A5F3D.toInt()
    )

    private val sageGreen = buildPalette(
        preset = ThemePreset.SAGE_GREEN,
        brandDeep = 0xFF213626.toInt(),
        brandPrimary = 0xFF354F3B.toInt(),
        brandBright = 0xFF486B50.toInt(),
        accentPrimary = 0xFF587C60.toInt(),
        accentBright = 0xFFB5D3B5.toInt(),
        waveHighlight = 0xFFA5C3A5.toInt(),
        tableHeaderStart = 0xFF263E2C.toInt(),
        tableHeaderEnd = 0xFF44654B.toInt()
    )

    fun forPreset(preset: ThemePreset = ActiveDocumentTheme.currentPreset): DocumentThemeColors =
        when (preset) {
            ThemePreset.ROYAL_PURPLE -> royalPurple
            ThemePreset.GRAPHITE -> graphite
            ThemePreset.OCEAN_TEAL -> oceanTeal
            ThemePreset.DUSTY_ROSE -> dustyRose
            ThemePreset.CHAMPAGNE_GOLD -> champagneGold
            ThemePreset.SAGE_GREEN -> sageGreen
        }

    fun current(): DocumentThemeColors = forPreset(ActiveDocumentTheme.currentPreset)

    fun withAlpha(argb: Int, alpha: Int): Int {
        val clamped = alpha.coerceIn(0, 255)
        return (argb and 0x00FFFFFF) or (clamped shl 24)
    }

    fun argbRed(argb: Int): Int = (argb ushr 16) and 0xFF

    fun argbGreen(argb: Int): Int = (argb ushr 8) and 0xFF

    fun argbBlue(argb: Int): Int = argb and 0xFF

    fun toHexRgb(argb: Int): String = String.format(
        Locale.US,
        "#%02X%02X%02X",
        argbRed(argb),
        argbGreen(argb),
        argbBlue(argb)
    )

    fun toExcelArgb(argb: Int): String = String.format(
        Locale.US,
        "FF%02X%02X%02X",
        argbRed(argb),
        argbGreen(argb),
        argbBlue(argb)
    )

    fun wcagContrastRatio(foregroundArgb: Int, backgroundArgb: Int): Double {
        val l1 = relativeLuminance(foregroundArgb)
        val l2 = relativeLuminance(backgroundArgb)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(argb: Int): Double {
        fun channel(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(argbRed(argb)) +
            0.7152 * channel(argbGreen(argb)) +
            0.0722 * channel(argbBlue(argb))
    }

    private fun blendRgb(baseArgb: Int, tintArgb: Int, tintFraction: Float): Int {
        val t = tintFraction.coerceIn(0f, 1f)
        val inv = 1f - t
        val r = (argbRed(baseArgb) * inv + argbRed(tintArgb) * t).roundToInt().coerceIn(0, 255)
        val g = (argbGreen(baseArgb) * inv + argbGreen(tintArgb) * t).roundToInt().coerceIn(0, 255)
        val b = (argbBlue(baseArgb) * inv + argbBlue(tintArgb) * t).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun buildPalette(
        preset: ThemePreset,
        brandDeep: Int,
        brandPrimary: Int,
        brandBright: Int,
        accentPrimary: Int,
        accentBright: Int,
        waveHighlight: Int,
        tableHeaderStart: Int,
        tableHeaderEnd: Int,
        cardOuterBackdrop: Int = blendRgb(PAGE_WHITE, brandPrimary, 0.065f),
        sectionBoxBg: Int = blendRgb(PAGE_WHITE, brandPrimary, 0.042f),
        sectionBoxAltBg: Int = blendRgb(PAGE_WHITE, brandPrimary, 0.088f),
        sectionBoxBorder: Int = blendRgb(PAGE_WHITE, brandPrimary, 0.22f),
        tableRowAltBg: Int = blendRgb(PAGE_WHITE, brandPrimary, 0.03f),
        dividerSubtle: Int = blendRgb(PAGE_WHITE, brandPrimary, 0.14f),
        textPrimary: Int = 0xFF1E232B.toInt(),
        textSecondary: Int = 0xFF4B5262.toInt(),
        textMuted: Int = 0xFF687082.toInt()
    ): DocumentThemeColors = DocumentThemeColors(
        preset = preset,
        brandDeep = brandDeep,
        brandPrimary = brandPrimary,
        brandBright = brandBright,
        accentPrimary = accentPrimary,
        accentBright = accentBright,
        waveHighlight = waveHighlight,
        pageWhite = PAGE_WHITE,
        cardOuterBackdrop = cardOuterBackdrop,
        sectionBoxBg = sectionBoxBg,
        sectionBoxAltBg = sectionBoxAltBg,
        sectionBoxBorder = sectionBoxBorder,
        tableHeaderStart = tableHeaderStart,
        tableHeaderEnd = tableHeaderEnd,
        tableRowAltBg = tableRowAltBg,
        dividerSubtle = dividerSubtle,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        textMuted = textMuted,
        textOnBrand = 0xFFFFFFFF.toInt()
    )
}

/**
 * Thread-safe active saved theme state read by synchronous PDF/Image/Excel generators.
 * Synchronized automatically by [ThemeManager].
 */
object ActiveDocumentTheme {
    @Volatile
    var currentPreset: ThemePreset = ThemePreset.DEFAULT
        private set

    fun updatePreset(preset: ThemePreset) {
        currentPreset = preset
    }
}
