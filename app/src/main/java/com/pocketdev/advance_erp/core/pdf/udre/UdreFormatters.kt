package com.pocketdev.advance_erp.core.pdf.udre

import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.util.Formatters
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Centralized bilingual (Bangla / English) string resolver for UDRE headers, columns, and captions.
 */
object UdreLocalizer {

    fun text(
        bn: String,
        en: String,
        language: PdfDocumentLanguage,
        joiner: String = " / "
    ): String = when (language) {
        PdfDocumentLanguage.BANGLA -> bn
        PdfDocumentLanguage.ENGLISH -> en
        PdfDocumentLanguage.BILINGUAL -> if (bn == en) bn else "$bn$joiner$en"
    }

    fun dualLine(
        bn: String,
        en: String,
        language: PdfDocumentLanguage
    ): Pair<String, String?> = when (language) {
        PdfDocumentLanguage.BANGLA -> bn to null
        PdfDocumentLanguage.ENGLISH -> en to null
        PdfDocumentLanguage.BILINGUAL -> if (bn == en) bn to null else bn to en
    }
}

/**
 * Presentation-only formatting utilities for currency, numbers, exchange rates, dates, pagination,
 * and Unicode-safe PDF file naming. Never performs financial or tax math.
 */
object UdreFormatters {

    private val NON_FILENAME_CHARS = Regex("[^\\p{L}\\p{M}\\p{N}._-]+")
    private val MULTI_UNDERSCORE = Regex("_+")

    /**
     * Formats integer minor units (1/100) into currency-prefixed strings (`BDT`, `CNY`, `USD`, or custom).
     * Negative values are explicitly prefixed with `-` before the currency symbol so losses and
     * negative cash flows never lose their sign.
     */
    fun formatMoneyMinor(
        minorUnits: Long,
        currencyCode: String = "BDT",
        language: PdfDocumentLanguage = PdfDocumentLanguage.BANGLA,
        banglaDigitsInBilingual: Boolean = false,
        showPlusSign: Boolean = false
    ): String {
        val normalizedCode = currencyCode.trim().uppercase(Locale.US).ifEmpty { "BDT" }
        val isNegative = minorUnits < 0L
        val absMinor = if (minorUnits == Long.MIN_VALUE) Long.MAX_VALUE else abs(minorUnits)
        val major = absMinor / 100L
        val minor = absMinor % 100L

        val symbols = DecimalFormatSymbols(Locale.US)
        val majorFormatted = DecimalFormat("#,##0", symbols).format(major)
        val asciiNumber = String.format(Locale.US, "%s.%02d", majorFormatted, minor)

        val useBanglaDigits = language == PdfDocumentLanguage.BANGLA ||
            (language == PdfDocumentLanguage.BILINGUAL && banglaDigitsInBilingual)
        val localizedNumber = if (useBanglaDigits) Formatters.toBanglaDigits(asciiNumber) else asciiNumber

        val prefix = when (normalizedCode) {
            CurrencyCode.BDT.code -> "৳"
            CurrencyCode.CNY.code -> "CNY"
            CurrencyCode.USD.code -> "USD"
            else -> normalizedCode
        }
        val sign = when {
            isNegative -> "-"
            showPlusSign && minorUnits > 0L -> "+"
            else -> ""
        }
        return "$sign$prefix $localizedNumber"
    }

    fun formatNumber(
        value: Long,
        language: PdfDocumentLanguage,
        banglaDigitsInBilingual: Boolean = false
    ): String {
        val symbols = DecimalFormatSymbols(Locale.US)
        val ascii = DecimalFormat("#,##0", symbols).format(value)
        val useBangla = language == PdfDocumentLanguage.BANGLA ||
            (language == PdfDocumentLanguage.BILINGUAL && banglaDigitsInBilingual)
        return if (useBangla) Formatters.toBanglaDigits(ascii) else ascii
    }

    fun formatExchangeRate(
        rate: String,
        foreignCurrency: String,
        baseCurrency: String = "BDT"
    ): String {
        val fc = foreignCurrency.trim().uppercase(Locale.US).ifEmpty { "CNY" }
        val bc = baseCurrency.trim().uppercase(Locale.US).ifEmpty { "BDT" }
        return "$fc @ ${Formatters.toEnglishDigits(rate.trim())} $bc"
    }

    fun formatDate(
        timestampMs: Long,
        language: PdfDocumentLanguage
    ): String {
        val appLang = if (language == PdfDocumentLanguage.BANGLA) AppLanguage.BANGLA else AppLanguage.ENGLISH
        return Formatters.formatDate(timestampMs, appLang)
    }

    fun formatDateTime(
        timestampMs: Long,
        language: PdfDocumentLanguage
    ): String {
        val appLang = if (language == PdfDocumentLanguage.BANGLA) AppLanguage.BANGLA else AppLanguage.ENGLISH
        return "${Formatters.formatDate(timestampMs, appLang)}, ${Formatters.formatTime(timestampMs, appLang)}"
    }

    fun formatDateRange(
        startMs: Long?,
        endMs: Long?,
        language: PdfDocumentLanguage
    ): String {
        if (startMs == null || endMs == null) {
            return UdreLocalizer.text("সকল সময়", "All Time", language)
        }
        val start = formatDate(startMs, language)
        val end = formatDate(endMs, language)
        return if (start == end) start else "$start — $end"
    }

    fun formatPageNumber(
        currentPage: Int,
        totalPages: Int,
        language: PdfDocumentLanguage
    ): String {
        val safeCur = currentPage.coerceAtLeast(1)
        val safeTotal = totalPages.coerceAtLeast(safeCur)
        return when (language) {
            PdfDocumentLanguage.BANGLA ->
                "পৃষ্ঠা ${Formatters.toBanglaDigits(safeCur.toString())} / ${Formatters.toBanglaDigits(safeTotal.toString())}"

            PdfDocumentLanguage.ENGLISH ->
                "Page $safeCur of $safeTotal"

            PdfDocumentLanguage.BILINGUAL ->
                "পৃষ্ঠা ${Formatters.toBanglaDigits(safeCur.toString())}/${Formatters.toBanglaDigits(safeTotal.toString())} • Page $safeCur of $safeTotal"
        }
    }

    /**
     * Produces a safe filesystem basename while preserving Bangla Unicode letters and combining marks (`\p{M}`)
     * so Bangla report titles do not collapse into underscores (`_____.pdf`).
     */
    fun sanitizePdfFileName(
        rawTitle: String,
        fallbackPrefix: String = "ERP_Report",
        referenceCode: String? = null,
        timestampMs: Long? = null
    ): String {
        fun cleanToken(raw: String): String = raw
            .trim()
            .replace(NON_FILENAME_CHARS, "_")
            .replace(MULTI_UNDERSCORE, "_")
            .trim('_')

        fun safePrefix(text: String, maxChars: Int): String {
            if (text.length <= maxChars) return text
            var cut = maxChars
            while (cut < text.length && cut > 0) {
                val type = Character.getType(text[cut])
                val isMark = type == Character.NON_SPACING_MARK.toInt() ||
                    type == Character.COMBINING_SPACING_MARK.toInt() ||
                    type == Character.ENCLOSING_MARK.toInt()
                if (!isMark) break
                cut++
            }
            return text.substring(0, cut.coerceAtMost(text.length))
        }

        val titlePart = safePrefix(cleanToken(rawTitle), 64).trim('_')
        val hasLetterOrDigit = titlePart.any { it.isLetterOrDigit() }
        val base = if (hasLetterOrDigit) titlePart else cleanToken(fallbackPrefix).ifEmpty { "ERP_Report" }
        val refPart = referenceCode?.let { cleanToken(it) }?.takeIf { it.isNotBlank() }
        val timePart = timestampMs?.let {
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(it))
        }

        val combined = listOfNotNull(base, refPart, timePart).joinToString("_")
        return "$combined.pdf"
    }
}
