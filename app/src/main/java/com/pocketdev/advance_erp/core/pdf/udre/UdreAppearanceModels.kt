package com.pocketdev.advance_erp.core.pdf.udre

import androidx.compose.runtime.Immutable
import com.pocketdev.advance_erp.core.model.AppLanguage

/**
 * Controls vertical/horizontal breathing room and row heights across UDRE PDF templates.
 * Default is [COMPACT] so dense ledger, statement, and transaction tables maximize data per page.
 */
enum class PdfLayoutDensity(
    val code: String,
    val labelEn: String,
    val labelBn: String
) {
    COMPACT("compact", "Compact", "কমপ্যাক্ট"),
    STANDARD("standard", "Standard", "স্ট্যান্ডার্ড"),
    SPACIOUS("spacious", "Spacious", "প্রশস্ত");

    fun label(language: AppLanguage): String = if (language == AppLanguage.BANGLA) labelBn else labelEn

    companion object {
        fun fromCode(raw: String?, fallback: PdfLayoutDensity = COMPACT): PdfLayoutDensity {
            val cleaned = raw?.trim()?.lowercase() ?: return fallback
            return entries.firstOrNull {
                it.code.equals(cleaned, ignoreCase = true) ||
                    it.name.equals(cleaned, ignoreCase = true)
            } ?: fallback
        }
    }
}

/**
 * Controls document text localization independently or following [AppLanguage].
 */
enum class PdfDocumentLanguage(
    val code: String,
    val labelEn: String,
    val labelBn: String
) {
    BANGLA("bn", "Bangla", "বাংলা"),
    ENGLISH("en", "English", "English"),
    BILINGUAL("bilingual", "Bilingual (বাংলা + EN)", "দ্বিভাষিক (বাংলা + EN)");

    fun label(appLanguage: AppLanguage): String =
        if (appLanguage == AppLanguage.BANGLA) labelBn else labelEn

    companion object {
        fun fromAppLanguage(appLanguage: AppLanguage): PdfDocumentLanguage = when (appLanguage) {
            AppLanguage.BANGLA -> BANGLA
            AppLanguage.ENGLISH -> ENGLISH
        }

        fun fromCode(
            raw: String?,
            fallback: PdfDocumentLanguage = BANGLA
        ): PdfDocumentLanguage {
            val cleaned = raw?.trim()?.lowercase() ?: return fallback
            return entries.firstOrNull {
                it.code.equals(cleaned, ignoreCase = true) ||
                    it.name.equals(cleaned, ignoreCase = true)
            } ?: fallback
        }
    }
}

/**
 * Master template family taxonomy for every PDF generated in ADVANCE ERP.
 */
enum class UdreDocumentFamily {
    COMMERCIAL_A,
    LEDGER_STATEMENT_B,
    ANALYTICS_C,
    OPERATIONS_D,
    RECEIPT_VOUCHER_E,
    FINANCIAL_REPORT_F,
    THERMAL_RECEIPT,
    BARCODE_LABEL
}

/**
 * Physical paper and continuous roll geometry profiles (in PostScript points at 72 DPI).
 */
enum class UdrePageProfile(
    val widthPt: Int,
    val heightPt: Int,
    val isContinuousRoll: Boolean = false,
    val isPhysicalLabel: Boolean = false
) {
    A4_PORTRAIT(widthPt = 595, heightPt = 842),
    A4_LANDSCAPE(widthPt = 842, heightPt = 595),
    THERMAL_80MM(widthPt = 226, heightPt = 0, isContinuousRoll = true),
    THERMAL_58MM(widthPt = 164, heightPt = 0, isContinuousRoll = true),
    LABEL_THERMAL_50X30(widthPt = 142, heightPt = 85, isPhysicalLabel = true),
    LABEL_A4_STICKER_24(widthPt = 595, heightPt = 842, isPhysicalLabel = true),
    LABEL_A4_STICKER_30(widthPt = 595, heightPt = 842, isPhysicalLabel = true),
    LABEL_CARTON_A4(widthPt = 595, heightPt = 842, isPhysicalLabel = true)
}

/**
 * User-configurable appearance options for all UDRE documents.
 * Deliberately excludes independent color theme selection so PDFs always synchronize with
 * the active application theme preset.
 */
@Immutable
data class PdfAppearancePreferences(
    val layoutDensity: PdfLayoutDensity = PdfLayoutDensity.COMPACT,
    val documentLanguage: PdfDocumentLanguage = PdfDocumentLanguage.BANGLA,
    val hasExplicitLanguageOverride: Boolean = false,
    val showCompanyLogo: Boolean = true,
    val showProductThumbnails: Boolean = true,
    val showQrAndBarcodes: Boolean = true,
    val showSignatureArea: Boolean = true,
    val showNotesSection: Boolean = true
) {
    /**
     * Resolves document language: follows explicit PDF language preference when chosen in Settings,
     * otherwise follows the active app language.
     */
    fun effectiveLanguage(appLanguage: AppLanguage = AppLanguage.BANGLA): PdfDocumentLanguage =
        if (hasExplicitLanguageOverride) documentLanguage else PdfDocumentLanguage.fromAppLanguage(appLanguage)

    /**
     * Resolves effective density for [family], defaulting ledger and transaction reports to [PdfLayoutDensity.COMPACT].
     */
    fun effectiveDensity(family: UdreDocumentFamily): PdfLayoutDensity = when (family) {
        UdreDocumentFamily.LEDGER_STATEMENT_B,
        UdreDocumentFamily.FINANCIAL_REPORT_F -> layoutDensity
        else -> layoutDensity
    }

    companion object {
        val DEFAULT = PdfAppearancePreferences()
    }
}

/**
 * Mandatory legal, accounting, and audit fields that cannot be hidden regardless of [PdfAppearancePreferences].
 */
enum class UdreMandatoryField {
    COMPANY_NAME,
    DOCUMENT_NUMBER,
    DOCUMENT_DATE,
    PARTY_IDENTITY,
    LINE_ITEMS,
    SUBTOTAL,
    DISCOUNT,
    ADDITIONAL_CHARGES,
    NET_TOTAL,
    PAID_AMOUNT,
    CLOSING_OR_DUE_BALANCE,
    CURRENCY_AND_FX,
    CANCELLED_OR_REVERSED_STATUS,
    PAGE_NUMBERS
}

/**
 * Enforces business/legal visibility invariants over optional user appearance toggles.
 */
object UdreMandatoryFieldPolicy {
    @Suppress("UNUSED_PARAMETER")
    fun isMandatoryVisible(
        field: UdreMandatoryField,
        prefs: PdfAppearancePreferences
    ): Boolean = true

    /**
     * Barcode labels always render their functional barcode/QR payload even if decorative QRs
     * are disabled on commercial/statement PDFs.
     */
    fun shouldShowQrOrBarcode(
        family: UdreDocumentFamily,
        prefs: PdfAppearancePreferences
    ): Boolean = when (family) {
        UdreDocumentFamily.BARCODE_LABEL -> true
        else -> prefs.showQrAndBarcodes
    }
}
