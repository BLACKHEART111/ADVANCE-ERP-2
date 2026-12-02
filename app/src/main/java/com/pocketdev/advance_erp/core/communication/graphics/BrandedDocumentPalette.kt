package com.pocketdev.advance_erp.core.communication.graphics

import com.pocketdev.advance_erp.core.communication.CommunicationStatus
import com.pocketdev.advance_erp.core.theme.ActiveDocumentTheme
import com.pocketdev.advance_erp.core.theme.DocumentThemeColors
import com.pocketdev.advance_erp.core.theme.DocumentThemePalette
import com.pocketdev.advance_erp.core.theme.ThemePreset

/**
 * Shared print-safe document export color palette and semantic financial tokens.
 * Resolves brand/surface colors dynamically from the active [ThemePreset] via
 * [DocumentThemePalette] while keeping paper white (`#FFFFFF`) and financial
 * semantic colors consistent across A4 PDFs and HD PNG Image Cards.
 */
object BrandedDocumentPalette {

    private val threadPresetOverride = ThreadLocal<ThemePreset?>()

    fun currentColors(): DocumentThemeColors =
        DocumentThemePalette.forPreset(threadPresetOverride.get() ?: ActiveDocumentTheme.currentPreset)

    fun <T> withPreset(preset: ThemePreset, block: () -> T): T {
        val prev = threadPresetOverride.get()
        threadPresetOverride.set(preset)
        return try {
            block()
        } finally {
            if (prev == null) threadPresetOverride.remove() else threadPresetOverride.set(prev)
        }
    }

    // Dynamic Brand Identity (Print-Safe Theme Studio Integration)
    val BrandPurpleDeep: Int get() = currentColors().brandDeep
    val BrandPurplePrimary: Int get() = currentColors().brandPrimary
    val BrandPurpleBright: Int get() = currentColors().brandBright
    val BrandTealAccent: Int get() = currentColors().accentPrimary
    val BrandTealBright: Int get() = currentColors().accentBright
    val BrandLavenderWave: Int get() = currentColors().waveHighlight

    // Document Surfaces & Cards (White paper invariant)
    const val PageWhite = DocumentThemePalette.PAGE_WHITE
    val CardOuterBackdrop: Int get() = currentColors().cardOuterBackdrop
    val SectionBoxBg: Int get() = currentColors().sectionBoxBg
    val SectionBoxAltBg: Int get() = currentColors().sectionBoxAltBg
    val SectionBoxBorder: Int get() = currentColors().sectionBoxBorder
    val TableHeaderStart: Int get() = currentColors().tableHeaderStart
    val TableHeaderEnd: Int get() = currentColors().tableHeaderEnd
    val TableRowAltBg: Int get() = currentColors().tableRowAltBg
    val DividerSubtle: Int get() = currentColors().dividerSubtle

    // Semantic Financial Colors
    val PaymentGreenText = 0xFF15803D.toInt()
    val PaymentGreenBg = 0xFFDCFCE7.toInt()
    val PaymentGreenBorder = 0xFF86EFAC.toInt()

    val DueRedText = 0xFFC62828.toInt()
    val DueRedBg = 0xFFFEE2E2.toInt()
    val DueRedBorder = 0xFFFCA5A5.toInt()
    val DueHeroBoxBg = 0xFFFCE8EE.toInt()

    val CreditBlueText = 0xFF1D4ED8.toInt()
    val CreditBlueBg = 0xFFDBEAFE.toInt()
    val CreditBlueBorder = 0xFF93C5FD.toInt()

    val PartialAmberText = 0xFFB45309.toInt()
    val PartialAmberBg = 0xFFFEF3C7.toInt()
    val PartialAmberBorder = 0xFFFCD34D.toInt()

    // Typography Colors
    val TextPrimary: Int get() = currentColors().textPrimary
    val TextSecondary: Int get() = currentColors().textSecondary
    val TextMuted: Int get() = currentColors().textMuted
    val TextOnPurple: Int get() = currentColors().textOnBrand

    enum class BalanceSemanticTone {
        DUE_RED,
        CREDIT_BLUE,
        SETTLED_GREEN
    }

    data class StatusBadgeSpec(
        val text: String,
        val textColor: Int,
        val bgColor: Int,
        val borderColor: Int,
        val isCheckIcon: Boolean,
        val isAlertIcon: Boolean
    )

    fun resolveBalanceTone(minor: Long): BalanceSemanticTone = when {
        minor > 0L -> BalanceSemanticTone.DUE_RED
        minor < 0L -> BalanceSemanticTone.CREDIT_BLUE
        else -> BalanceSemanticTone.SETTLED_GREEN
    }

    fun textColorForTone(tone: BalanceSemanticTone): Int = when (tone) {
        BalanceSemanticTone.DUE_RED -> DueRedText
        BalanceSemanticTone.CREDIT_BLUE -> CreditBlueText
        BalanceSemanticTone.SETTLED_GREEN -> PaymentGreenText
    }

    fun resolveStatusBadge(status: CommunicationStatus, isBangla: Boolean): StatusBadgeSpec = when (status) {
        CommunicationStatus.UNPAID -> StatusBadgeSpec(
            text = if (isBangla) "বকেয়া (UNPAID)" else "UNPAID",
            textColor = DueRedText,
            bgColor = DueRedBg,
            borderColor = DueRedBorder,
            isCheckIcon = false,
            isAlertIcon = true
        )
        CommunicationStatus.OVERDUE -> StatusBadgeSpec(
            text = if (isBangla) "মেয়াদোত্তীর্ণ (OVERDUE)" else "OVERDUE",
            textColor = DueRedText,
            bgColor = DueRedBg,
            borderColor = DueRedBorder,
            isCheckIcon = false,
            isAlertIcon = true
        )
        CommunicationStatus.PAID -> StatusBadgeSpec(
            text = if (isBangla) "পরিশোধিত (PAID)" else "PAID",
            textColor = PaymentGreenText,
            bgColor = PaymentGreenBg,
            borderColor = PaymentGreenBorder,
            isCheckIcon = true,
            isAlertIcon = false
        )
        CommunicationStatus.PARTIAL -> StatusBadgeSpec(
            text = if (isBangla) "আংশিক পরিশোধিত" else "PARTIALLY PAID",
            textColor = PartialAmberText,
            bgColor = PartialAmberBg,
            borderColor = PartialAmberBorder,
            isCheckIcon = false,
            isAlertIcon = false
        )
        CommunicationStatus.SETTLED -> StatusBadgeSpec(
            text = if (isBangla) "নিষ্পত্তিকৃত" else "SETTLED",
            textColor = PaymentGreenText,
            bgColor = PaymentGreenBg,
            borderColor = PaymentGreenBorder,
            isCheckIcon = true,
            isAlertIcon = false
        )
        CommunicationStatus.CREDIT -> StatusBadgeSpec(
            text = if (isBangla) "অগ্রিম ক্রেডিট" else "ADVANCE CREDIT",
            textColor = CreditBlueText,
            bgColor = CreditBlueBg,
            borderColor = CreditBlueBorder,
            isCheckIcon = false,
            isAlertIcon = false
        )
        CommunicationStatus.PREVIOUS_DUE -> StatusBadgeSpec(
            text = if (isBangla) "বকেয়া আছে" else "DUE BALANCE",
            textColor = DueRedText,
            bgColor = DueRedBg,
            borderColor = DueRedBorder,
            isCheckIcon = false,
            isAlertIcon = true
        )
        CommunicationStatus.GENERAL -> StatusBadgeSpec(
            text = if (isBangla) "সাধারণ" else "GENERAL",
            textColor = BrandPurplePrimary,
            bgColor = SectionBoxAltBg,
            borderColor = SectionBoxBorder,
            isCheckIcon = false,
            isAlertIcon = false
        )
    }
}
