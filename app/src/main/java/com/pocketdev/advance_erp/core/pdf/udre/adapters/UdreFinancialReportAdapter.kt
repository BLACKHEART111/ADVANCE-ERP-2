package com.pocketdev.advance_erp.core.pdf.udre.adapters

import android.content.Context
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.UdreBrandingResolver
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableCellData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableRowData
import com.pocketdev.advance_erp.core.pdf.udre.templates.FinancialReportInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.FinancialStatementSection
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateFFinancialReport
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.domain.model.BalanceSheet
import com.pocketdev.advance_erp.domain.model.ProfitAndLossStatement
import java.io.File

/**
 * Phase 5 UDRE Adapter for `FinancialPdfGenerator`:
 * - `#19` Profit & Loss Statement -> **Template F** (`TemplateFFinancialReport`)
 * - `#20` Balance Sheet -> **Template F** (`TemplateFFinancialReport`)
 *
 * Eliminates legacy hardcoded single-page clipping & missing footer/page numbers while preserving
 * 100% 1:1 financial parity across every revenue, COGS, expense, FX, asset, liability, and equity line.
 */
object UdreFinancialReportAdapter {

    fun buildProfitAndLossRequest(
        context: Context?,
        pnl: ProfitAndLossStatement,
        businessProfile: BusinessProfile?,
        isBangla: Boolean,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = appearance,
            appLanguage = if (isBangla) AppLanguage.BANGLA else AppLanguage.ENGLISH,
            family = UdreDocumentFamily.FINANCIAL_REPORT_F,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = context != null)
        val fmtMoney = { minor: Long -> UdreFormatters.formatMoneyMinor(minor, "BDT", lang) }

        val cols = listOf(
            UdreColumnSpec("code", UdreLocalizer.text("কোড", "Code", lang), UdreHorizontalAlignment.START, false, 60f, maxWidthPt = 80f, weight = 0.65f, canWrap = false),
            UdreColumnSpec("head", UdreLocalizer.text("অ্যাকাউন্ট খাত / বিবরণ", "Account Head / Particulars", lang), UdreHorizontalAlignment.START, false, 240f, weight = 3.0f),
            UdreColumnSpec("amt", UdreLocalizer.text("পরিমাণ (BDT)", "Amount (BDT)", lang), UdreHorizontalAlignment.END, true, 108f, weight = 1.15f, canWrap = false)
        )

        val revenueSection = FinancialStatementSection(
            id = "pnl_revenue",
            titleBn = "১. পরিচালন আয় (Operating Revenue)",
            titleEn = "1. Operating Revenue",
            columns = cols,
            rows = listOf(
                UdreTableRowData(listOf(UdreTableCellData("4000"), UdreTableCellData(UdreLocalizer.text("মোট বিক্রয় (Gross Sales)", "Gross Sales Revenue", lang)), UdreTableCellData(fmtMoney(pnl.grossSalesMinor)))),
                UdreTableRowData(listOf(UdreTableCellData("4010"), UdreTableCellData(UdreLocalizer.text("বাদ: বিক্রয় ফেরত", "Less: Sales Returns", lang)), UdreTableCellData(fmtMoney(-pnl.salesReturnsMinor), textColorArgb = sem.dangerRed.foreground))),
                UdreTableRowData(listOf(UdreTableCellData("4020"), UdreTableCellData(UdreLocalizer.text("বাদ: বিক্রয় ছাড়", "Less: Sales Discounts", lang)), UdreTableCellData(fmtMoney(-pnl.salesDiscountsMinor), textColorArgb = sem.dangerRed.foreground))),
                UdreTableRowData(listOf(UdreTableCellData(""), UdreTableCellData(UdreLocalizer.text("নিট বিক্রয় আয় (Net Sales Revenue)", "Net Sales Revenue", lang), isBold = true), UdreTableCellData(fmtMoney(pnl.netSalesRevenueMinor), isBold = true)), isSubtotalRow = true)
            )
        )

        val cogsSection = FinancialStatementSection(
            id = "pnl_cogs",
            titleBn = "২. বিক্রিত পণ্যের ব্যয় ও গ্রস মুনাফা",
            titleEn = "2. Cost of Goods Sold & Gross Profit",
            columns = cols,
            rows = listOf(
                UdreTableRowData(listOf(UdreTableCellData("5000"), UdreTableCellData(UdreLocalizer.text("বিক্রিত পণ্যের ব্যয় (COGS)", "Cost of Goods Sold (COGS)", lang)), UdreTableCellData(fmtMoney(-pnl.costOfGoodsSoldMinor), textColorArgb = sem.warningAmber.foreground))),
                UdreTableRowData(listOf(UdreTableCellData(""), UdreTableCellData(UdreLocalizer.text("মোট লাভ / গ্রস মুনাফা (Gross Profit)", "Gross Profit", lang), isBold = true), UdreTableCellData(fmtMoney(pnl.grossProfitMinor), textColorArgb = if (pnl.grossProfitMinor >= 0L) sem.positiveGreen.foreground else sem.dangerRed.foreground, isBold = true)), isTotalRow = true)
            )
        )

        val opexRows = pnl.operatingExpenses.map { item ->
            val label = UdreLocalizer.text(item.nameBn.ifBlank { item.nameEn }, item.nameEn.ifBlank { item.nameBn }, lang)
            UdreTableRowData(listOf(UdreTableCellData(item.accountCode), UdreTableCellData(label), UdreTableCellData(fmtMoney(item.amountMinor))))
        } + listOf(
            UdreTableRowData(listOf(UdreTableCellData(""), UdreTableCellData(UdreLocalizer.text("মোট পরিচালন ব্যয় (Total Operating Expenses)", "Total Operating Expenses", lang), isBold = true), UdreTableCellData(fmtMoney(pnl.totalOperatingExpensesMinor), textColorArgb = sem.dangerRed.foreground, isBold = true)), isSubtotalRow = true),
            UdreTableRowData(listOf(UdreTableCellData(""), UdreTableCellData(UdreLocalizer.text("পরিচালন মুনাফা (Operating Profit)", "Operating Profit", lang), isBold = true), UdreTableCellData(fmtMoney(pnl.operatingProfitMinor), isBold = true)), isTotalRow = true)
        )

        val opexSection = FinancialStatementSection(
            id = "pnl_opex",
            titleBn = "৩. পরিচালন ব্যয় (Operating Expenses)",
            titleEn = "3. Operating Expenses",
            columns = cols,
            rows = opexRows
        )

        val otherSection = FinancialStatementSection(
            id = "pnl_other",
            titleBn = "৪. অন্যান্য আর্থিক খাত (Other Financial Items)",
            titleEn = "4. Other Financial Items",
            columns = cols,
            rows = listOf(
                UdreTableRowData(
                    listOf(
                        UdreTableCellData("7000"),
                        UdreTableCellData(UdreLocalizer.text("বৈদেশিক মুদ্রা বিনিময় লাভ / (ক্ষতি)", "Realized Foreign Exchange Gain / (Loss)", lang)),
                        UdreTableCellData(
                            fmtMoney(pnl.foreignExchangeGainLossMinor),
                            textColorArgb = if (pnl.foreignExchangeGainLossMinor >= 0L) sem.positiveGreen.foreground else sem.dangerRed.foreground
                        )
                    )
                )
            )
        )

        val netPair = if (pnl.netProfitMinor >= 0L) sem.positiveGreen else sem.dangerRed
        val kpiCards = listOf(
            UdreKpiCardItem("নিট বিক্রয়", "Net Sales", fmtMoney(pnl.netSalesRevenueMinor), semanticPair = sem.creditBlue),
            UdreKpiCardItem("গ্রস মুনাফা", "Gross Profit", fmtMoney(pnl.grossProfitMinor), semanticPair = sem.positiveGreen),
            UdreKpiCardItem("পরিচালন ব্যয়", "Operating Exp.", fmtMoney(pnl.totalOperatingExpensesMinor), semanticPair = sem.warningAmber),
            UdreKpiCardItem("নিট মুনাফা", "Net Profit", fmtMoney(pnl.netProfitMinor), semanticPair = netPair)
        )

        val input = FinancialReportInput(
            titleBn = "লাভ-ক্ষতি বিবরণী",
            titleEn = "PROFIT & LOSS STATEMENT",
            documentNumber = "FIN-PNL",
            subtitle = UdreLocalizer.text("আর্থিক বিবরণী", "Financial Statement", lang),
            startDateMs = pnl.fromDate,
            endDateMs = pnl.toDate,
            filterTags = listOf("BDT", "General Ledger"),
            kpiCards = kpiCards,
            sections = listOf(revenueSection, cogsSection, opexSection, otherSection),
            bottomResultCard = OutstandingBalanceData(
                titleBn = "নিট মুনাফা / (ক্ষতি)",
                titleEn = "NET PROFIT / (LOSS)",
                amountText = fmtMoney(pnl.netProfitMinor),
                subtitle = "${UdreLocalizer.text("পরিচালন মুনাফা", "Operating Profit", lang)}: ${fmtMoney(pnl.operatingProfitMinor)}  •  ${UdreLocalizer.text("বৈদেশিক মুদ্রা", "FX Gain/Loss", lang)}: ${fmtMoney(pnl.foreignExchangeGainLossMinor)}",
                semanticPair = netPair
            ),
            generatedAtMs = generatedAtMs,
            footerLeftCaption = "ADVANCE ERP Financial Statements"
        )

        return TemplateFFinancialReport.buildLayoutRequest(
            context = context,
            branding = branding,
            input = input,
            tokens = tokens
        )
    }

    fun renderProfitAndLossToFile(
        context: Context,
        pnl: ProfitAndLossStatement,
        businessProfile: BusinessProfile?,
        isBangla: Boolean,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        outputFile: File? = null
    ): UdreRenderResult {
        val branding = UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = true)
        return try {
            val request = buildProfitAndLossRequest(
                context = context,
                pnl = pnl,
                businessProfile = businessProfile,
                isBangla = isBangla,
                themePreset = themePreset,
                appearance = appearance,
                brandingOverride = branding
            )
            val target = outputFile ?: run {
                val outDir = File(context.cacheDir, "financial_reports").apply { mkdirs() }
                File(outDir, "pnl_report_${System.currentTimeMillis()}.pdf")
            }
            UdrePdfRenderEngine.renderToFile(context, request, target)
        } finally {
            branding.recycleBitmaps()
        }
    }

    fun buildBalanceSheetRequest(
        context: Context?,
        bs: BalanceSheet,
        businessProfile: BusinessProfile?,
        isBangla: Boolean,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = appearance,
            appLanguage = if (isBangla) AppLanguage.BANGLA else AppLanguage.ENGLISH,
            family = UdreDocumentFamily.FINANCIAL_REPORT_F,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = context != null)
        val fmtMoney = { minor: Long -> UdreFormatters.formatMoneyMinor(minor, "BDT", lang) }

        val cols = listOf(
            UdreColumnSpec("code", UdreLocalizer.text("কোড", "Code", lang), UdreHorizontalAlignment.START, false, 60f, maxWidthPt = 80f, weight = 0.65f, canWrap = false),
            UdreColumnSpec("head", UdreLocalizer.text("অ্যাকাউন্ট খাত", "Account Head", lang), UdreHorizontalAlignment.START, false, 240f, weight = 3.0f),
            UdreColumnSpec("amt", UdreLocalizer.text("পরিমাণ (BDT)", "Amount (BDT)", lang), UdreHorizontalAlignment.END, true, 108f, weight = 1.15f, canWrap = false)
        )

        val assetsRows = bs.currentAssets.map { item ->
            UdreTableRowData(listOf(UdreTableCellData(item.accountCode), UdreTableCellData(UdreLocalizer.text(item.nameBn.ifBlank { item.nameEn }, item.nameEn.ifBlank { item.nameBn }, lang)), UdreTableCellData(fmtMoney(item.amountMinor))))
        } + UdreTableRowData(listOf(UdreTableCellData(""), UdreTableCellData(UdreLocalizer.text("মোট সম্পদ (TOTAL ASSETS)", "TOTAL ASSETS", lang), isBold = true), UdreTableCellData(fmtMoney(bs.totalAssetsMinor), isBold = true)), isTotalRow = true)

        val liabRows = bs.currentLiabilities.map { item ->
            UdreTableRowData(listOf(UdreTableCellData(item.accountCode), UdreTableCellData(UdreLocalizer.text(item.nameBn.ifBlank { item.nameEn }, item.nameEn.ifBlank { item.nameBn }, lang)), UdreTableCellData(fmtMoney(item.amountMinor))))
        } + UdreTableRowData(listOf(UdreTableCellData(""), UdreTableCellData(UdreLocalizer.text("মোট দায় (TOTAL LIABILITIES)", "TOTAL LIABILITIES", lang), isBold = true), UdreTableCellData(fmtMoney(bs.totalLiabilitiesMinor), isBold = true)), isTotalRow = true)

        val equityRows = bs.equityItems.map { item ->
            UdreTableRowData(listOf(UdreTableCellData(item.accountCode), UdreTableCellData(UdreLocalizer.text(item.nameBn.ifBlank { item.nameEn }, item.nameEn.ifBlank { item.nameBn }, lang)), UdreTableCellData(fmtMoney(item.amountMinor))))
        } + listOf(
            UdreTableRowData(listOf(UdreTableCellData("3900"), UdreTableCellData(UdreLocalizer.text("সংরক্ষিত মুনাফা (Retained Earnings)", "Retained Earnings (Accumulated Net Profit)", lang)), UdreTableCellData(fmtMoney(bs.retainedEarningsMinor)))),
            UdreTableRowData(listOf(UdreTableCellData(""), UdreTableCellData(UdreLocalizer.text("মোট মূলধন (TOTAL EQUITY)", "TOTAL EQUITY", lang), isBold = true), UdreTableCellData(fmtMoney(bs.totalEquityMinor), isBold = true)), isTotalRow = true)
        )

        val eqCheckPair = if (bs.isBalanced) sem.positiveGreen else sem.dangerRed
        val kpiCards = listOf(
            UdreKpiCardItem("মোট সম্পদ", "Total Assets", fmtMoney(bs.totalAssetsMinor), semanticPair = sem.creditBlue),
            UdreKpiCardItem("মোট দায়", "Total Liabilities", fmtMoney(bs.totalLiabilitiesMinor), semanticPair = sem.warningAmber),
            UdreKpiCardItem("মোট মূলধন", "Total Equity", fmtMoney(bs.totalEquityMinor), semanticPair = sem.positiveGreen),
            UdreKpiCardItem("সমীকরণ যাচাই", "Balance Check", if (bs.isBalanced) UdreLocalizer.text("সমন্বিত ✓", "Balanced ✓", lang) else UdreLocalizer.text("অসমন্বিত", "Imbalanced", lang), semanticPair = eqCheckPair)
        )

        val asOfText = UdreFormatters.formatDate(bs.asOfDate, lang)
        val input = FinancialReportInput(
            titleBn = "উদ্বৃত্তপত্র / ব্যালেন্স শিট",
            titleEn = "BALANCE SHEET",
            documentNumber = "FIN-BS",
            subtitle = "${UdreLocalizer.text("তারিখ পর্যন্ত", "As of", lang)}: $asOfText",
            startDateMs = bs.asOfDate,
            endDateMs = bs.asOfDate,
            filterTags = listOf("BDT", if (bs.isBalanced) "Assets = Liabilities + Equity ✓" else "Check Required"),
            kpiCards = kpiCards,
            sections = listOf(
                FinancialStatementSection("bs_assets", "১. সম্পদ (ASSETS)", "1. Assets", cols, assetsRows),
                FinancialStatementSection("bs_liabilities", "২. দায়সমূহ (LIABILITIES)", "2. Liabilities", cols, liabRows),
                FinancialStatementSection("bs_equity", "৩. মালিকানা স্বত্ব / মূলধন (EQUITY)", "3. Equity", cols, equityRows)
            ),
            bottomResultCard = OutstandingBalanceData(
                titleBn = "মোট দায় ও মূলধন",
                titleEn = "TOTAL LIABILITIES & EQUITY",
                amountText = fmtMoney(bs.totalLiabilitiesAndEquityMinor),
                subtitle = "${UdreLocalizer.text("মোট সম্পদ", "Total Assets", lang)}: ${fmtMoney(bs.totalAssetsMinor)}  •  ${if (bs.isBalanced) "Accounting Equation Verified (Balanced)" else "Difference: ${fmtMoney(bs.totalAssetsMinor - bs.totalLiabilitiesAndEquityMinor)}"}",
                semanticPair = eqCheckPair
            ),
            generatedAtMs = generatedAtMs,
            footerLeftCaption = "ADVANCE ERP Financial Statements"
        )

        return TemplateFFinancialReport.buildLayoutRequest(
            context = context,
            branding = branding,
            input = input,
            tokens = tokens
        )
    }

    fun renderBalanceSheetToFile(
        context: Context,
        bs: BalanceSheet,
        businessProfile: BusinessProfile?,
        isBangla: Boolean,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        outputFile: File? = null
    ): UdreRenderResult {
        val branding = UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = true)
        return try {
            val request = buildBalanceSheetRequest(
                context = context,
                bs = bs,
                businessProfile = businessProfile,
                isBangla = isBangla,
                themePreset = themePreset,
                appearance = appearance,
                brandingOverride = branding
            )
            val target = outputFile ?: run {
                val outDir = File(context.cacheDir, "financial_reports").apply { mkdirs() }
                File(outDir, "balance_sheet_${System.currentTimeMillis()}.pdf")
            }
            UdrePdfRenderEngine.renderToFile(context, request, target)
        } finally {
            branding.recycleBitmaps()
        }
    }
}
