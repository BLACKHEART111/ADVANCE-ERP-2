package com.pocketdev.advance_erp.core.pdf.udre.adapters

import android.content.Context
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.UdreBrandingResolver
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.components.LedgerTableRowInput
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.PartyInfoData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreSignatureSlot
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import com.pocketdev.advance_erp.core.pdf.udre.templates.LedgerStatementInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateBLedgerStatement
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.domain.model.LedgerReport
import java.io.File

/**
 * Phase 5 UDRE Adapter for `LedgerStatementExporter` (`#15` Customer Statement, `#16` Supplier Statement).
 * Presentation-only mapping onto **Master Layout Template B** (`TemplateBLedgerStatement`):
 * - Preserves 100% of domain opening, debit, credit, closing, running balance, FX, and legacy reconciliation figures.
 * - Guarantees Page-1 top space <= 24%, localized column headers, cancelled-row red strikethrough,
 *   exact `Page X of Y`, and Unicode-safe Bangla/English PDF filenames.
 */
object UdreLedgerStatementAdapter {

    fun resolveTokens(
        bn: Boolean,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance
    ): UdreMasterTokens = UdreDesignSystem.resolve(
        preset = themePreset,
        appearanceMode = ActivePdfDesignState.currentAppearanceMode,
        appearance = appearance,
        appLanguage = if (bn) AppLanguage.BANGLA else AppLanguage.ENGLISH,
        family = UdreDocumentFamily.LEDGER_STATEMENT_B,
        pageProfile = UdrePageProfile.A4_PORTRAIT
    )

    fun buildLayoutRequest(
        context: Context?,
        report: LedgerReport,
        profile: BusinessProfile?,
        bn: Boolean,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val statement = requireNotNull(report.statement) { "LedgerReport.statement must not be null for party statement PDF" }
        val tokens = resolveTokens(bn = bn, themePreset = themePreset, appearance = appearance)
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, profile, appearance, loadBitmaps = context != null)

        val isSupplier = statement.partyType.equals("SUPPLIER", ignoreCase = true)
        val (fromMs, toMs) = report.filter.dateRangeOption.getBoundsMillis(
            report.filter.customStartDate,
            report.filter.customEndDate
        )
        val isAllTime = fromMs == 0L && toMs == Long.MAX_VALUE
        val effectiveStart = if (isAllTime) null else fromMs
        val effectiveEnd = if (isAllTime) null else minOf(toMs, generatedAtMs)

        val fmtMoney = { minor: Long -> UdreFormatters.formatMoneyMinor(minor, "BDT", lang) }

        val closingPair = when {
            statement.closingBalanceMinor > 0L -> sem.dangerRed
            statement.closingBalanceMinor < 0L -> sem.creditBlue
            else -> sem.positiveGreen
        }

        val kpiCards = listOf(
            UdreKpiCardItem("প্রারম্ভিক", "Opening", fmtMoney(statement.openingBalanceMinor), semanticPair = sem.neutralTheme),
            UdreKpiCardItem("মোট ডেবিট", "Total Debit", fmtMoney(statement.totalDebitMinor), semanticPair = sem.creditBlue),
            UdreKpiCardItem("মোট ক্রেডিট", "Total Credit", fmtMoney(statement.totalCreditMinor), semanticPair = sem.positiveGreen),
            UdreKpiCardItem("সমাপনী জের", "Closing Balance", fmtMoney(statement.closingBalanceMinor), semanticPair = closingPair)
        )

        val rows = report.transactions.map { tx ->
            val upperStatus = tx.status.uppercase()
            val isCancelled = upperStatus.contains("CANCEL") || upperStatus.contains("VOID") || upperStatus.contains("REVERS")
            val statusPair = when {
                isCancelled -> sem.dangerRed
                upperStatus.contains("PAID") || upperStatus.contains("SETTLED") || upperStatus.contains("POSTED") || upperStatus.contains("COMPLETED") -> sem.positiveGreen
                upperStatus.contains("PARTIAL") || upperStatus.contains("PENDING") || upperStatus.contains("DUE") -> sem.warningAmber
                else -> sem.creditBlue
            }
            val fxSubline = tx.originalCurrency?.takeIf { it.isNotBlank() }?.let { curr ->
                val origText = UdreFormatters.formatMoneyMinor(tx.originalAmountMinor ?: 0L, curr, lang)
                val rateStr = tx.exchangeRate?.takeIf { it.isNotBlank() } ?: "—"
                "$origText @ $rateStr BDT"
            } ?: tx.paymentMethod?.takeIf { it.isNotBlank() }
            val debitMinor = tx.ledgerDebitMinor ?: 0L
            val creditMinor = tx.ledgerCreditMinor ?: 0L

            LedgerTableRowInput(
                dateText = UdreFormatters.formatDate(tx.date, lang),
                referenceText = tx.referenceNumber,
                particularsText = tx.particulars,
                fxOrNoteSubline = fxSubline,
                statusText = tx.status,
                statusPair = statusPair,
                debitText = if (debitMinor != 0L) fmtMoney(debitMinor) else "",
                creditText = if (creditMinor != 0L) fmtMoney(creditMinor) else "",
                balanceText = tx.runningBalanceMinor?.let(fmtMoney) ?: "—",
                isCancelledOrReversed = isCancelled
            )
        }

        val notes = buildList {
            add(
                if (bn) "উপরোক্ত ব্যালেন্স সম্পূর্ণ সময়সীমার; নিচে নির্বাচিত ফিল্টার অনুযায়ী লেনদেন প্রদর্শিত হয়েছে।"
                else "Summary balances reflect the full period; table rows below follow the active filters."
            )
            if (report.legacyOpeningMinor != 0L) {
                add(
                    if (bn) "প্রারম্ভিক জেরে লিগ্যাসি / সমন্বয় পার্থক্য (${fmtMoney(report.legacyOpeningMinor)}) অন্তর্ভুক্ত আছে। উৎস জের যাচাই করুন।"
                    else "Opening includes legacy/reconciliation difference: ${fmtMoney(report.legacyOpeningMinor)}. Verify source opening balance."
                )
            }
        }

        val closingLabelBn = if (isSupplier) "সমাপনী সরবরাহকারী দেনা / জের" else "সমাপনী গ্রাহক বকেয়া / জের"
        val closingLabelEn = if (isSupplier) "Closing Supplier Payable / Balance" else "Closing Customer Balance"

        val input = LedgerStatementInput(
            titleBn = if (isSupplier) "সরবরাহকারী লেজার স্টেটমেন্ট" else "গ্রাহক লেজার স্টেটমেন্ট",
            titleEn = if (isSupplier) "SUPPLIER STATEMENT" else "CUSTOMER STATEMENT",
            documentNumber = statement.partyCode.takeIf { it.isNotBlank() },
            party = PartyInfoData(
                sectionTitleBn = if (isSupplier) "সরবরাহকারী" else "গ্রাহক",
                sectionTitleEn = if (isSupplier) "Supplier" else "Customer",
                partyName = statement.partyName,
                partyCode = statement.partyCode.takeIf { it.isNotBlank() },
                phone = statement.phone?.takeIf { it.isNotBlank() },
                address = statement.address?.takeIf { it.isNotBlank() },
                extraLine = statement.partyType
            ),
            startDateMs = effectiveStart,
            endDateMs = effectiveEnd,
            kpiCards = kpiCards,
            rows = rows,
            tableTitleBn = "লেনদেন বিবরণী",
            tableTitleEn = "Transaction Ledger",
            includeStatusColumn = true,
            closingBalanceCard = OutstandingBalanceData(
                titleBn = closingLabelBn,
                titleEn = closingLabelEn,
                amountText = fmtMoney(statement.closingBalanceMinor),
                subtitle = if (bn) "মোট ${report.transactions.size}টি লেনদেন • BDT" else "${report.transactions.size} ledger entries • BDT",
                semanticPair = closingPair
            ),
            notes = notes,
            signatureSlots = listOf(
                UdreSignatureSlot("পার্টির নিশ্চিতকরণ", "Party Confirmation"),
                UdreSignatureSlot("হিসাব বিভাগ", "Accounts Department", embedAuthorizedSignature = true)
            ),
            generatedAtMs = generatedAtMs
        )

        return TemplateBLedgerStatement.buildLayoutRequest(
            context = context,
            branding = branding,
            input = input,
            tokens = tokens
        )
    }

    fun renderToFile(
        context: Context,
        report: LedgerReport,
        profile: BusinessProfile?,
        bn: Boolean,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        outputFile: File? = null
    ): UdreRenderResult {
        val statement = requireNotNull(report.statement)
        val branding = UdreBrandingResolver.resolve(context, profile, appearance, loadBitmaps = true)
        return try {
            val request = buildLayoutRequest(
                context = context,
                report = report,
                profile = profile,
                bn = bn,
                themePreset = themePreset,
                appearance = appearance,
                brandingOverride = branding
            )
            val target = outputFile ?: run {
                val outDir = File(context.cacheDir, "reports_pdf").apply { mkdirs() }
                val safeName = UdreFormatters.sanitizePdfFileName(
                    "party_statement_${statement.partyName}_${System.currentTimeMillis()}",
                    "party_statement_${System.currentTimeMillis()}"
                )
                File(outDir, safeName)
            }
            UdrePdfRenderEngine.renderToFile(context, request, target)
        } finally {
            branding.recycleBitmaps()
        }
    }
}
