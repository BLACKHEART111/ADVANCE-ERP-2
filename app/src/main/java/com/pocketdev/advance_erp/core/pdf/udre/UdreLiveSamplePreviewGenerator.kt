package com.pocketdev.advance_erp.core.pdf.udre

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.pocketdev.advance_erp.core.pdf.udre.components.FinancialSummaryRow
import com.pocketdev.advance_erp.core.pdf.udre.components.LedgerTableRowInput
import com.pocketdev.advance_erp.core.pdf.udre.components.MetadataRowItem
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.PartyInfoData
import com.pocketdev.advance_erp.core.pdf.udre.components.PaymentDetailsData
import com.pocketdev.advance_erp.core.pdf.udre.components.ProductVariantRowInput
import com.pocketdev.advance_erp.core.pdf.udre.components.ReportMetadataData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreChartDataPoint
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreChartSpec
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreChartType
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreQrBarcodeData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreSignatureSlot
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableCellData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableRowData
import com.pocketdev.advance_erp.core.pdf.udre.templates.AnalyticsTableSection
import com.pocketdev.advance_erp.core.pdf.udre.templates.BusinessAnalyticsInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.CommercialDocumentInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.FinancialReportInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.FinancialStatementSection
import com.pocketdev.advance_erp.core.pdf.udre.templates.LedgerStatementInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.OperationsTableSection
import com.pocketdev.advance_erp.core.pdf.udre.templates.PurchaseOperationsInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.ReceiptVoucherInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateACommercialDocument
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateBLedgerStatement
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateCBusinessAnalytics
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateDPurchaseOperations
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateEReceiptVoucher
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateFFinancialReport
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import java.io.File
import java.io.FileOutputStream

/**
 * Representative sample templates selectable in `Settings → Document & PDF Appearance`
 * covering all 6 Master UDRE Templates (`A–F`).
 */
enum class UdreSampleTemplateOption(
    val code: String,
    val labelBn: String,
    val labelEn: String,
    val family: UdreDocumentFamily
) {
    INVOICE_A(
        code = "invoice_a",
        labelBn = "বিক্রয় চালান (A)",
        labelEn = "Sales Invoice (A)",
        family = UdreDocumentFamily.COMMERCIAL_A
    ),
    STATEMENT_B(
        code = "statement_b",
        labelBn = "পার্টি লেজার (B)",
        labelEn = "Party Ledger (B)",
        family = UdreDocumentFamily.LEDGER_STATEMENT_B
    ),
    ANALYTICS_C(
        code = "analytics_c",
        labelBn = "বিজনেস অ্যানালিটিক্স (C)",
        labelEn = "Analytics & Chart (C)",
        family = UdreDocumentFamily.ANALYTICS_C
    ),
    OPERATIONS_D(
        code = "operations_d",
        labelBn = "ইমপোর্ট ও ল্যান্ডেড কস্ট (D)",
        labelEn = "Import & Landed Cost (D)",
        family = UdreDocumentFamily.OPERATIONS_D
    ),
    VOUCHER_E(
        code = "voucher_e",
        labelBn = "পেমেন্ট ভাউচার (E)",
        labelEn = "Payment Voucher (E)",
        family = UdreDocumentFamily.RECEIPT_VOUCHER_E
    ),
    FINANCIAL_F(
        code = "financial_f",
        labelBn = "লাভ-ক্ষতি বিবরণী (F)",
        labelEn = "Profit & Loss (F)",
        family = UdreDocumentFamily.FINANCIAL_REPORT_F
    )
}

/**
 * Generates realistic, instant live preview PDFs inside `cache/udre_previews/` for
 * `Settings → Document & PDF Appearance`. Automatically cleans up stale signature caches
 * while honoring [EffectivePdfDesignState] and optional [BusinessProfile] branding.
 */
object UdreLiveSamplePreviewGenerator {

    private const val SAMPLE_NOW_MS = 1_764_806_400_000L
    private const val DAY_MS = 86_400_000L

    fun generateSamplePreviewPdf(
        context: Context,
        option: UdreSampleTemplateOption,
        state: EffectivePdfDesignState,
        businessProfile: BusinessProfile?
    ): File {
        val effectiveProfile = businessProfile ?: defaultSampleProfile()
        val profileSig = (effectiveProfile.companyName + "|" + effectiveProfile.logoPath.orEmpty())
            .hashCode().toUInt().toString(16)
        val docKey = "udre_live_${option.code}_$profileSig"

        val targetFile = PdfPreviewCacheValidator.buildPreviewFile(
            context = context,
            documentKey = docKey,
            activeSignature = state.cacheSignature
        )
        PdfPreviewCacheValidator.invalidateStalePreviews(context, state.cacheSignature)
        if (PdfPreviewCacheValidator.isPreviewFresh(targetFile, state.cacheSignature)) {
            return targetFile
        }

        return ActivePdfDesignState.withOverrides(
            themePreset = state.themePreset,
            appearanceMode = state.appearanceMode,
            appLanguage = state.appLanguage,
            appearance = state.appearance
        ) {
            val tokens = UdreDesignSystem.resolve(
                preset = state.themePreset,
                appearanceMode = state.appearanceMode,
                appearance = state.appearance,
                appLanguage = state.appLanguage,
                family = option.family,
                pageProfile = UdrePageProfile.A4_PORTRAIT
            )
            val branding = UdreBrandingResolver.resolve(
                context = context,
                businessProfile = effectiveProfile,
                appearance = state.appearance,
                loadBitmaps = true
            )
            try {
                val request = buildSampleRequest(
                    context = context,
                    option = option,
                    branding = branding,
                    tokens = tokens
                )
                UdrePdfRenderEngine.renderToFile(context, request, targetFile).file
            } finally {
                branding.recycleBitmaps()
            }
        }
    }

    private fun buildSampleRequest(
        context: Context,
        option: UdreSampleTemplateOption,
        branding: UdreResolvedBranding,
        tokens: UdreMasterTokens
    ) = when (option) {
        UdreSampleTemplateOption.INVOICE_A -> buildInvoiceSample(context, branding, tokens)
        UdreSampleTemplateOption.STATEMENT_B -> buildStatementSample(context, branding, tokens)
        UdreSampleTemplateOption.ANALYTICS_C -> buildAnalyticsSample(context, branding, tokens)
        UdreSampleTemplateOption.OPERATIONS_D -> buildOperationsSample(context, branding, tokens)
        UdreSampleTemplateOption.VOUCHER_E -> buildVoucherSample(context, branding, tokens)
        UdreSampleTemplateOption.FINANCIAL_F -> buildFinancialSample(context, branding, tokens)
    }

    private fun buildInvoiceSample(
        context: Context,
        branding: UdreResolvedBranding,
        tokens: UdreMasterTokens
    ): com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest {
        val thumbs = ensureSampleThumbnails(context, tokens)
        return TemplateACommercialDocument.buildLayoutRequest(
        context = context,
        branding = branding,
        tokens = tokens,
        input = CommercialDocumentInput(
            titleBn = "বিক্রয় চালান",
            titleEn = "SALES INVOICE",
            documentNumber = "INV-2026-1042",
            subtitle = UdreLocalizer.text("কর ও ভ্যাট চালান কপি", "Commercial Tax Invoice", tokens.effectiveLanguage),
            statusText = UdreLocalizer.text("আংশিক পরিশোধিত", "PARTIAL", tokens.effectiveLanguage),
            statusPair = tokens.theme.semantic.warningAmber,
            party = PartyInfoData(
                sectionTitleBn = "ক্রেতা / বিল প্রাপক",
                sectionTitleEn = "BILL TO",
                partyName = "মেসার্স আল-নূর ট্রেডিং কর্পোরেশন",
                partyCode = "CUST-108",
                contactPerson = "জনাব মাহমুদ হাসান",
                phone = "+880 1712-558899",
                address = "বাড়ি ১৮, গুলশান এভিনিউ, ঢাকা-১২১২"
            ),
            metadata = ReportMetadataData(
                sectionTitleBn = "চালান তথ্য",
                sectionTitleEn = "Invoice Metadata",
                rows = listOf(
                    MetadataRowItem("চালানের তারিখ", "Invoice Date", UdreFormatters.formatDate(SAMPLE_NOW_MS, tokens.effectiveLanguage)),
                    MetadataRowItem("মেয়াদোত্তীর্ণ তারিখ", "Due Date", UdreFormatters.formatDate(SAMPLE_NOW_MS + 14L * DAY_MS, tokens.effectiveLanguage)),
                    MetadataRowItem("গুদাম", "Warehouse", "Tejgaon Central Hub"),
                    MetadataRowItem("মোট আইটেম", "Total Items", "3 SKUs (16 PCS)")
                ),
                statusText = UdreLocalizer.text("আংশিক পরিশোধিত", "PARTIAL", tokens.effectiveLanguage),
                statusPair = tokens.theme.semantic.warningAmber
            ),
            items = listOf(
                ProductVariantRowInput(
                    serialNo = 1,
                    productName = UdreLocalizer.text("ওয়্যারলেস বারকোড স্ক্যানার প্রো", "Wireless Barcode Scanner Pro 2D", tokens.effectiveLanguage),
                    skuOrSubline = "SKU: SCN-PRO-BLK",
                    thumbnailPath = thumbs[0],
                    variantText = "Matte Black",
                    cartonOrBatchText = "CTN-01",
                    quantityText = "5 PCS",
                    unitPriceText = UdreFormatters.formatMoneyMinor(3_800_00L, "BDT", tokens.effectiveLanguage),
                    discountText = UdreFormatters.formatMoneyMinor(500_00L, "BDT", tokens.effectiveLanguage),
                    lineTotalText = UdreFormatters.formatMoneyMinor(18_500_00L, "BDT", tokens.effectiveLanguage)
                ),
                ProductVariantRowInput(
                    serialNo = 2,
                    productName = UdreLocalizer.text("৮০মিমি থার্মাল ব্লুটুথ পস প্রিন্টার", "80mm Thermal Bluetooth POS Printer", tokens.effectiveLanguage),
                    skuOrSubline = "SKU: PRT-80-GRY",
                    thumbnailPath = thumbs[1],
                    variantText = "Space Grey",
                    cartonOrBatchText = "CTN-02",
                    quantityText = "3 PCS",
                    unitPriceText = UdreFormatters.formatMoneyMinor(4_900_00L, "BDT", tokens.effectiveLanguage),
                    lineTotalText = UdreFormatters.formatMoneyMinor(14_700_00L, "BDT", tokens.effectiveLanguage)
                ),
                ProductVariantRowInput(
                    serialNo = 3,
                    productName = UdreLocalizer.text("থার্মাল পেপার রোল (৮০x৮০মিমি)", "Thermal Receipt Roll Pack", tokens.effectiveLanguage),
                    skuOrSubline = "SKU: PPR-8080",
                    thumbnailPath = thumbs[2],
                    variantText = "White Pack",
                    quantityText = "8 BOX",
                    unitPriceText = UdreFormatters.formatMoneyMinor(650_00L, "BDT", tokens.effectiveLanguage),
                    lineTotalText = UdreFormatters.formatMoneyMinor(5_200_00L, "BDT", tokens.effectiveLanguage)
                )
            ),
            summaryRows = listOf(
                FinancialSummaryRow("মোট পণ্য মূল্য", "Subtotal", UdreFormatters.formatMoneyMinor(38_900_00L, "BDT", tokens.effectiveLanguage)),
                FinancialSummaryRow("পণ্য ছাড়", "Item Discount", "-" + UdreFormatters.formatMoneyMinor(500_00L, "BDT", tokens.effectiveLanguage), tokens.theme.semantic.dangerRed.foreground),
                FinancialSummaryRow("পরিবহন চার্জ", "Delivery Charge", UdreFormatters.formatMoneyMinor(600_00L, "BDT", tokens.effectiveLanguage)),
                FinancialSummaryRow("নিট বিল", "Net Invoice Total", UdreFormatters.formatMoneyMinor(39_000_00L, "BDT", tokens.effectiveLanguage), isEmphasizedTotal = true),
                FinancialSummaryRow("পরিশোধিত", "Paid Amount", UdreFormatters.formatMoneyMinor(25_000_00L, "BDT", tokens.effectiveLanguage), tokens.theme.semantic.positiveGreen.foreground)
            ),
            balanceCard = OutstandingBalanceData(
                titleBn = "সর্বমোট বকেয়া",
                titleEn = "Balance Due",
                amountText = UdreFormatters.formatMoneyMinor(14_000_00L, "BDT", tokens.effectiveLanguage),
                subtitle = UdreLocalizer.text("চালানের বকেয়া ১৪,০০০.০০ ৳", "Invoice Due • 14 Days Credit", tokens.effectiveLanguage),
                semanticPair = tokens.theme.semantic.warningAmber
            ),
            notes = listOf(
                UdreLocalizer.text("পণ্য গ্রহণের ৭ দিনের মধ্যে যেকোনো ত্রুটি জানাতে হবে।", "Inspect delivered goods within 7 days of receipt.", tokens.effectiveLanguage),
                UdreLocalizer.text("ব্যাংক পেমেন্ট: Prime Bank PLC • A/C 1102998811", "Bank Payment: Prime Bank PLC • A/C 1102998811", tokens.effectiveLanguage)
            ),
            qrBarcode = UdreQrBarcodeData(
                qrPayload = "ADVANCE-ERP|INV-2026-1042|39000.00",
                barcodePayload = "INV-2026-1042"
            ),
            generatedAtMs = SAMPLE_NOW_MS,
            footerLeftCaption = "ADVANCE ERP • Live Preview (Template A)"
        )
    )
    }

    private fun buildStatementSample(
        context: Context,
        branding: UdreResolvedBranding,
        tokens: UdreMasterTokens
    ): com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest {
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val fmt = { m: Long -> UdreFormatters.formatMoneyMinor(m, "BDT", lang) }
        return TemplateBLedgerStatement.buildLayoutRequest(
            context = context,
            branding = branding,
            tokens = tokens,
            input = LedgerStatementInput(
                titleBn = "গ্রাহক হিসাব বিবরণী",
                titleEn = "CUSTOMER LEDGER STATEMENT",
                documentNumber = "STMT-CUST-108",
                party = PartyInfoData(
                    sectionTitleBn = "গ্রাহক",
                    sectionTitleEn = "Customer",
                    partyName = "মেসার্স আল-নূর ট্রেডিং কর্পোরেশন",
                    partyCode = "CUST-108",
                    phone = "+880 1712-558899",
                    address = "গুলশান এভিনিউ, ঢাকা-১২১২"
                ),
                startDateMs = SAMPLE_NOW_MS - 30L * DAY_MS,
                endDateMs = SAMPLE_NOW_MS,
                kpiCards = listOf(
                    UdreKpiCardItem("প্রারম্ভিক জের", "Opening", fmt(10_000_00L), semanticPair = sem.neutralTheme),
                    UdreKpiCardItem("মোট ডেবিট", "Total Debit", fmt(64_500_00L), semanticPair = sem.creditBlue),
                    UdreKpiCardItem("মোট ক্রেডিট", "Total Credit", fmt(40_000_00L), semanticPair = sem.positiveGreen),
                    UdreKpiCardItem("সমাপনী বকেয়া", "Closing Due", fmt(34_500_00L), semanticPair = sem.warningAmber)
                ),
                rows = listOf(
                    LedgerTableRowInput("05 Nov", "OPENING", UdreLocalizer.text("প্রারম্ভিক জের", "Opening Balance", lang), debitText = fmt(10_000_00L), creditText = "—", balanceText = fmt(10_000_00L)),
                    LedgerTableRowInput("12 Nov", "INV-2026-1001", UdreLocalizer.text("বিক্রয় চালান", "Sales Invoice", lang), statusText = "DUE", statusPair = sem.warningAmber, debitText = fmt(39_000_00L), creditText = "—", balanceText = fmt(49_000_00L)),
                    LedgerTableRowInput("18 Nov", "RCP-2026-412", UdreLocalizer.text("ব্যাংক কালেকশন", "Bank Payment Received", lang), statusText = "PAID", statusPair = sem.positiveGreen, debitText = "—", creditText = fmt(25_000_00L), balanceText = fmt(24_000_00L)),
                    LedgerTableRowInput("29 Nov", "INV-2026-1028", UdreLocalizer.text("অতিরিক্ত চালান", "Sales Invoice #2", lang), statusText = "DUE", statusPair = sem.warningAmber, debitText = fmt(25_500_00L), creditText = "—", balanceText = fmt(49_500_00L)),
                    LedgerTableRowInput("03 Dec", "RCP-2026-489", UdreLocalizer.text("নগদ পরিশোধ", "Cash Collection", lang), statusText = "PAID", statusPair = sem.positiveGreen, debitText = "—", creditText = fmt(15_000_00L), balanceText = fmt(34_500_00L)),
                    LedgerTableRowInput("", "TOTAL", UdreLocalizer.text("সর্বমোট সারসংক্ষেপ", "Statement Totals", lang), debitText = fmt(74_500_00L), creditText = fmt(40_000_00L), balanceText = fmt(34_500_00L), isTotalRow = true)
                ),
                closingBalanceCard = OutstandingBalanceData(
                    titleBn = "বর্তমান সমাপনী বকেয়া",
                    titleEn = "Current Closing Receivable",
                    amountText = fmt(34_500_00L),
                    subtitle = UdreLocalizer.text("গ্রাহকের নিকট মোট পাওনা", "Net Amount Receivable", lang),
                    semanticPair = sem.warningAmber
                ),
                notes = listOf(UdreLocalizer.text("কোনো অসঙ্গতি থাকলে ৭ দিনের মধ্যে হিসাব বিভাগে যোগাযোগ করুন।", "Report any discrepancy within 7 days.", lang)),
                signatureSlots = listOf(
                    UdreSignatureSlot("হিসাবরক্ষক", "Accountant"),
                    UdreSignatureSlot("অনুমোদিত স্বাক্ষর", "Authorized By", embedAuthorizedSignature = true)
                ),
                generatedAtMs = SAMPLE_NOW_MS,
                footerLeftCaption = "ADVANCE ERP • Live Preview (Template B)"
            )
        )
    }

    private fun buildAnalyticsSample(
        context: Context,
        branding: UdreResolvedBranding,
        tokens: UdreMasterTokens
    ): com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest {
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val fmt = { m: Long -> UdreFormatters.formatMoneyMinor(m, "BDT", lang) }
        return TemplateCBusinessAnalytics.buildLayoutRequest(
            context = context,
            branding = branding,
            tokens = tokens,
            input = BusinessAnalyticsInput(
                titleBn = "ব্যবসায়িক বিশ্লেষণ ও মুনাফা",
                titleEn = "BUSINESS ANALYTICS & PROFIT",
                documentNumber = "ANL-2026-Q4",
                subtitle = "Import Vault & Executive KPI Overview",
                startDateMs = SAMPLE_NOW_MS - 30L * DAY_MS,
                endDateMs = SAMPLE_NOW_MS,
                filterTags = listOf("Portfolio: All Shipments", "Currency: BDT"),
                kpiCards = listOf(
                    UdreKpiCardItem("বিক্রয় আয়", "Net Revenue", fmt(480_000_00L), semanticPair = sem.creditBlue),
                    UdreKpiCardItem("গ্রস মুনাফা", "Gross Profit", fmt(170_000_00L), semanticPair = sem.positiveGreen),
                    UdreKpiCardItem("পরিচালন ব্যয়", "Operating Cost", fmt(39_400_00L), semanticPair = sem.warningAmber),
                    UdreKpiCardItem("নিট মুনাফা", "Net Profit", fmt(130_600_00L), semanticPair = sem.positiveGreen)
                ),
                charts = listOf(
                    UdreChartSpec(
                        titleBn = "আয়, ব্যয় ও মুনাফা তুলনা (BDT)",
                        titleEn = "Revenue, Cost & Profit Breakdown",
                        type = UdreChartType.COMPARISON_PAIR,
                        points = listOf(
                            UdreChartDataPoint(UdreLocalizer.text("বিক্রয় আয়", "Net Revenue", lang), 480_000.0, fmt(480_000_00L), tokens.theme.primary),
                            UdreChartDataPoint(UdreLocalizer.text("COGS", "COGS", lang), 310_000.0, fmt(310_000_00L), sem.warningAmber.foreground),
                            UdreChartDataPoint(UdreLocalizer.text("গ্রস মুনাফা", "Gross Profit", lang), 170_000.0, fmt(170_000_00L), sem.creditBlue.foreground),
                            UdreChartDataPoint(UdreLocalizer.text("নিট মুনাফা", "Net Profit", lang), 130_600.0, fmt(130_600_00L), sem.positiveGreen.foreground)
                        )
                    )
                ),
                tableSections = listOf(
                    AnalyticsTableSection(
                        id = "preview_analytics_tbl",
                        titleBn = "শীর্ষ পণ্যের লাভজনকতা",
                        titleEn = "Top Product Profitability",
                        columns = listOf(
                            UdreColumnSpec("p", UdreLocalizer.text("পণ্য", "Product", lang), UdreHorizontalAlignment.START, false, 160f, weight = 2.1f),
                            UdreColumnSpec("rev", UdreLocalizer.text("আয়", "Revenue", lang), UdreHorizontalAlignment.END, true, 86f, weight = 1.0f, canWrap = false),
                            UdreColumnSpec("prof", UdreLocalizer.text("নিট মুনাফা", "Net Profit", lang), UdreHorizontalAlignment.END, true, 86f, weight = 1.0f, canWrap = false)
                        ),
                        rows = listOf(
                            UdreTableRowData(listOf(UdreTableCellData("Barcode Scanner Pro 2D"), UdreTableCellData(fmt(265_000_00L)), UdreTableCellData(fmt(78_400_00L), isBold = true, textColorArgb = sem.positiveGreen.foreground))),
                            UdreTableRowData(listOf(UdreTableCellData("Thermal Bluetooth Printer 80mm"), UdreTableCellData(fmt(215_000_00L)), UdreTableCellData(fmt(52_200_00L), isBold = true, textColorArgb = sem.positiveGreen.foreground))),
                            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("মোট", "Total", lang), isBold = true), UdreTableCellData(fmt(480_000_00L), isBold = true), UdreTableCellData(fmt(130_600_00L), isBold = true)), isTotalRow = true)
                        )
                    )
                ),
                highlightCard = OutstandingBalanceData(
                    titleBn = "নিট সমন্বিত মুনাফা (Margin 27.2%)",
                    titleEn = "Attributed Net Profit (Margin 27.2%)",
                    amountText = fmt(130_600_00L),
                    subtitle = "FIFO Landed Cost • Tax Adjusted",
                    semanticPair = sem.positiveGreen
                ),
                notes = listOf(UdreLocalizer.text("সব পরিসংখ্যান যাচাইকৃত FIFO ল্যান্ডেড কস্ট অনুযায়ী প্রদর্শিত।", "All figures follow verified FIFO landed cost.", lang)),
                signatureSlots = listOf(
                    UdreSignatureSlot("প্রস্তুতকারক", "Prepared By"),
                    UdreSignatureSlot("স্বত্বাধিকারী", "Owner / Approved", embedAuthorizedSignature = true)
                ),
                generatedAtMs = SAMPLE_NOW_MS,
                footerLeftCaption = "ADVANCE ERP • Live Preview (Template C)"
            )
        )
    }

    private fun buildOperationsSample(
        context: Context,
        branding: UdreResolvedBranding,
        tokens: UdreMasterTokens
    ): com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest {
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val thumbs = ensureSampleThumbnails(context, tokens)
        return TemplateDPurchaseOperations.buildLayoutRequest(
            context = context,
            branding = branding,
            tokens = tokens,
            input = PurchaseOperationsInput(
                titleBn = "ইমপোর্ট পিও ও ল্যান্ডেড কস্ট",
                titleEn = "IMPORT PO & LANDED COST",
                documentNumber = "PO-CN-2026-018",
                subtitle = "SHP-CN-2026-012 • CNY @ 17.00 BDT",
                statusText = UdreLocalizer.text("গৃহীত", "RECEIVED", lang),
                statusPair = sem.positiveGreen,
                party = PartyInfoData(
                    sectionTitleBn = "সরবরাহকারী",
                    sectionTitleEn = "Supplier",
                    partyName = "Shenzhen Sino-Link Smart Tech Ltd.",
                    partyCode = "SUP-CN-01",
                    contactPerson = "Mr. Wei Zhang",
                    phone = "+86 755-8899-1100",
                    address = "Bao'an Industrial Zone, Shenzhen, China"
                ),
                metadata = ReportMetadataData(
                    sectionTitleBn = "শিপমেন্ট ও কস্ট তথ্য",
                    sectionTitleEn = "Shipment & FX Info",
                    rows = listOf(
                        MetadataRowItem("শিপমেন্ট", "Shipment", "SHP-CN-2026-012", isBold = true),
                        MetadataRowItem("পদ্ধতি / CBM", "Method / CBM", "SEA • 0.480 m³"),
                        MetadataRowItem("মোট কার্টন", "Total Cartons", "3 CTNs (100 PCS)")
                    ),
                    statusText = "RECEIVED",
                    statusPair = sem.positiveGreen
                ),
                kpiCards = listOf(
                    UdreKpiCardItem("মোট অর্ডার", "FOB (CNY)", "CNY 15,000.00", semanticPair = sem.creditBlue),
                    UdreKpiCardItem("আমদানি খরচ", "Duty & Freight", UdreFormatters.formatMoneyMinor(32_800_00L, "BDT", lang), semanticPair = sem.warningAmber),
                    UdreKpiCardItem("মোট ল্যান্ডেড", "Total Landed", UdreFormatters.formatMoneyMinor(287_800_00L, "BDT", lang), semanticPair = sem.positiveGreen)
                ),
                primaryItems = listOf(
                    ProductVariantRowInput(1, "Wireless Barcode Scanner Pro", "SKU-SCN-PRO-BLK", thumbs[0], "Matte Black", "CTN-001..002", "60 PCS", "CNY 120.00", lineTotalText = "CNY 7,200.00"),
                    ProductVariantRowInput(2, "Thermal POS Printer 80mm", "SKU-PRT-80-GRY", thumbs[1], "Space Grey", "CTN-003", "40 PCS", "CNY 195.00", lineTotalText = "CNY 7,800.00")
                ),
                currencyCode = "CNY",
                secondaryTables = listOf(
                    OperationsTableSection(
                        id = "preview_landed_summary",
                        titleBn = "আমদানি খরচের খাতসমূহ (BDT)",
                        titleEn = "Import Cost Breakdown (BDT)",
                        columns = listOf(
                            UdreColumnSpec("cat", UdreLocalizer.text("খরচের খাত", "Cost Head", lang), UdreHorizontalAlignment.START, false, 150f, weight = 2.0f),
                            UdreColumnSpec("alloc", UdreLocalizer.text("বন্টন পদ্ধতি", "Allocation", lang), UdreHorizontalAlignment.START, false, 100f, weight = 1.1f),
                            UdreColumnSpec("amt", UdreLocalizer.text("পরিমাণ", "Amount", lang), UdreHorizontalAlignment.END, true, 90f, weight = 1.0f, canWrap = false)
                        ),
                        rows = listOf(
                            UdreTableRowData(listOf(UdreTableCellData("Sea Freight (Shenzhen -> CTG)"), UdreTableCellData("GROSS_WEIGHT"), UdreTableCellData(UdreFormatters.formatMoneyMinor(18_700_00L, "BDT", lang)))),
                            UdreTableRowData(listOf(UdreTableCellData("Chattogram Customs Duty & C&F"), UdreTableCellData("PURCHASE_VALUE"), UdreTableCellData(UdreFormatters.formatMoneyMinor(22_500_00L, "BDT", lang))))
                        )
                    )
                ),
                totalHighlightCard = OutstandingBalanceData(
                    titleBn = "সর্বমোট ল্যান্ডেড কস্ট (BDT)",
                    titleEn = "Total Landed Cost (BDT)",
                    amountText = UdreFormatters.formatMoneyMinor(296_200_00L, "BDT", lang),
                    subtitle = "1 USD/CNY Audited • QC Approved",
                    semanticPair = sem.positiveGreen
                ),
                notes = listOf("Warehouse receiving QC completed with 0 shortage."),
                qrBarcode = UdreQrBarcodeData(barcodePayload = "PO-CN-2026-018"),
                generatedAtMs = SAMPLE_NOW_MS,
                footerLeftCaption = "ADVANCE ERP • Live Preview (Template D)"
            )
        )
    }

    private fun buildVoucherSample(
        context: Context,
        branding: UdreResolvedBranding,
        tokens: UdreMasterTokens
    ): com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest {
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val fmt = { m: Long -> UdreFormatters.formatMoneyMinor(m, "BDT", lang) }
        return TemplateEReceiptVoucher.buildLayoutRequest(
            context = context,
            branding = branding,
            tokens = tokens,
            input = ReceiptVoucherInput(
                titleBn = "পেমেন্ট রসিদ",
                titleEn = "PAYMENT RECEIPT",
                voucherNumber = "RCP-2026-0412",
                subtitle = UdreLocalizer.text("অফিশিয়াল মানি রসিদ", "Official Money Receipt", lang),
                statusText = UdreLocalizer.text("নিশ্চিতকৃত", "PAID", lang),
                statusPair = sem.positiveGreen,
                heroAmountCard = OutstandingBalanceData(
                    titleBn = "মোট প্রাপ্ত অর্থ",
                    titleEn = "Total Amount Received",
                    amountText = fmt(25_000_00L),
                    subtitle = "Prime Bank PLC • Ref: BEFTN-88412",
                    semanticPair = sem.positiveGreen
                ),
                party = PartyInfoData(
                    sectionTitleBn = "প্রদানকারী (গ্রাহক)",
                    sectionTitleEn = "Received From",
                    partyName = "মেসার্স আল-নূর ট্রেডিং কর্পোরেশন",
                    partyCode = "CUST-108",
                    phone = "+880 1712-558899",
                    address = "গুলশান এভিনিউ, ঢাকা-১২১২"
                ),
                paymentDetails = PaymentDetailsData(
                    paymentMethod = "Bank Transfer (BEFTN)",
                    accountName = "Prime Bank PLC - Current",
                    transactionRef = "BEFTN-88412",
                    paymentDateText = UdreFormatters.formatDate(SAMPLE_NOW_MS, lang)
                ),
                allocationColumns = listOf(
                    UdreColumnSpec("inv", UdreLocalizer.text("চালান নম্বর", "Invoice #", lang), UdreHorizontalAlignment.START, false, 140f, weight = 1.6f),
                    UdreColumnSpec("amt", UdreLocalizer.text("সমন্বিত টাকা", "Allocated Amount", lang), UdreHorizontalAlignment.END, true, 120f, weight = 1.2f, canWrap = false)
                ),
                allocationRows = listOf(
                    UdreTableRowData(listOf(UdreTableCellData("INV-2026-1001"), UdreTableCellData(fmt(20_000_00L), isBold = true))),
                    UdreTableRowData(listOf(UdreTableCellData("INV-2026-1028"), UdreTableCellData(fmt(5_000_00L), isBold = true))),
                    UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("মোট সমন্বয়", "Total Allocated", lang), isBold = true), UdreTableCellData(fmt(25_000_00L), isBold = true)), isTotalRow = true)
                ),
                balanceImpactRows = listOf(
                    FinancialSummaryRow("পূর্ববর্তী বকেয়া", "Previous Balance", fmt(39_000_00L)),
                    FinancialSummaryRow("বর্তমান পরিশোধ", "This Receipt", "-" + fmt(25_000_00L), sem.positiveGreen.foreground),
                    FinancialSummaryRow("অবশিষ্ট বকেয়া", "Remaining Balance", fmt(14_000_00L), isEmphasizedTotal = true)
                ),
                notes = listOf(UdreLocalizer.text("ব্যাংক ক্লিয়ারিং সাপেক্ষে রসিদ বৈধ।", "Valid subject to bank clearing.", lang)),
                qrBarcode = UdreQrBarcodeData(qrPayload = "ADVANCE-ERP|RCP-2026-0412|25000.00"),
                generatedAtMs = SAMPLE_NOW_MS,
                footerLeftCaption = "ADVANCE ERP • Live Preview (Template E)"
            )
        )
    }

    private fun buildFinancialSample(
        context: Context,
        branding: UdreResolvedBranding,
        tokens: UdreMasterTokens
    ): com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest {
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val fmt = { m: Long -> UdreFormatters.formatMoneyMinor(m, "BDT", lang) }
        val cols = listOf(
            UdreColumnSpec("acct", UdreLocalizer.text("হিসাবের খাত", "Account Head", lang), UdreHorizontalAlignment.START, false, 230f, weight = 2.6f),
            UdreColumnSpec("amt", UdreLocalizer.text("পরিমাণ (BDT)", "Amount (BDT)", lang), UdreHorizontalAlignment.END, true, 120f, weight = 1.4f, canWrap = false)
        )
        return TemplateFFinancialReport.buildLayoutRequest(
            context = context,
            branding = branding,
            tokens = tokens,
            input = FinancialReportInput(
                titleBn = "আয় ও লাভ-ক্ষতি বিবরণী",
                titleEn = "PROFIT & LOSS STATEMENT",
                documentNumber = "FIN-PNL-2026",
                subtitle = UdreLocalizer.text("নিরীক্ষিত আয় বিবরণী", "GAAP Income Statement", lang),
                startDateMs = SAMPLE_NOW_MS - 30L * DAY_MS,
                endDateMs = SAMPLE_NOW_MS,
                filterTags = listOf("Accrual Basis", "Currency: BDT"),
                kpiCards = listOf(
                    UdreKpiCardItem("নিট বিক্রয়", "Revenue", fmt(480_000_00L), semanticPair = sem.creditBlue),
                    UdreKpiCardItem("গ্রস লাভ", "Gross Profit", fmt(170_000_00L), semanticPair = sem.neutralTheme),
                    UdreKpiCardItem("পরিচালন ব্যয়", "Expenses", fmt(42_000_00L), semanticPair = sem.warningAmber),
                    UdreKpiCardItem("নিট মুনাফা", "Net Profit", fmt(128_000_00L), semanticPair = sem.positiveGreen)
                ),
                sections = listOf(
                    FinancialStatementSection(
                        id = "preview_pnl_rev",
                        titleBn = "আয় ও গ্রস লাভ",
                        titleEn = "Revenue & Gross Margin",
                        columns = cols,
                        rows = listOf(
                            UdreTableRowData(listOf(UdreTableCellData("4010 • Sales Revenue"), UdreTableCellData(fmt(480_000_00L)))),
                            UdreTableRowData(listOf(UdreTableCellData("5010 • Less: Cost of Goods Sold (FIFO COGS)"), UdreTableCellData("-" + fmt(310_000_00L), textColorArgb = sem.dangerRed.foreground))),
                            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("মোট গ্রস মুনাফা", "Gross Profit", lang), isBold = true), UdreTableCellData(fmt(170_000_00L), isBold = true)), isSubtotalRow = true)
                        )
                    ),
                    FinancialStatementSection(
                        id = "preview_pnl_opex",
                        titleBn = "পরিচালন ব্যয় ও নিট লাভ",
                        titleEn = "Operating Expenses & Net Income",
                        columns = cols,
                        rows = listOf(
                            UdreTableRowData(listOf(UdreTableCellData("5110 • Warehouse & Office Rent"), UdreTableCellData(fmt(24_000_00L)))),
                            UdreTableRowData(listOf(UdreTableCellData("5120 • Staff & Logistics Operations"), UdreTableCellData(fmt(18_000_00L)))),
                            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("সর্বমোট নিট মুনাফা", "Net Profit", lang), isBold = true), UdreTableCellData(fmt(128_000_00L), isBold = true, textColorArgb = sem.positiveGreen.foreground)), isTotalRow = true)
                        )
                    )
                ),
                bottomResultCard = OutstandingBalanceData(
                    titleBn = "সমাপনী নিট মুনাফা (২৬.৭% মার্জিন)",
                    titleEn = "Closing Net Profit (26.7% Margin)",
                    amountText = fmt(128_000_00L),
                    subtitle = UdreLocalizer.text("নিরীক্ষিত ফলাফল", "Audited Financial Statement", lang),
                    semanticPair = sem.positiveGreen
                ),
                notes = listOf(UdreLocalizer.text("ভ্যাট (Tax) গ্রস লাভে অপরিবর্তিত রেখে নিট মুনাফা থেকে সমন্বিত।", "Prepared per ADVANCE ERP GL accounting standards.", lang)),
                generatedAtMs = SAMPLE_NOW_MS,
                footerLeftCaption = "ADVANCE ERP • Live Preview (Template F)"
            )
        )
    }

    private fun ensureSampleThumbnails(
        context: Context,
        tokens: UdreMasterTokens
    ): List<String> {
        val dir = File(context.cacheDir, "udre_preview_assets").apply { if (!exists()) mkdirs() }
        val accents = listOf(
            tokens.theme.primary,
            tokens.theme.accent,
            tokens.theme.semantic.creditBlue.foreground
        )
        return (0 until 3).map { idx ->
            val file = File(dir, "sample_item_${tokens.theme.presetId}_$idx.png")
            if (!file.exists() || file.length() == 0L) {
                val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                paint.color = android.graphics.Color.rgb(241, 245, 249)
                canvas.drawRoundRect(RectF(2f, 2f, 62f, 62f), 12f, 12f, paint)
                paint.color = accents[idx]
                when (idx) {
                    0 -> {
                        canvas.drawRoundRect(RectF(16f, 14f, 48f, 34f), 6f, 6f, paint)
                        canvas.drawRoundRect(RectF(26f, 34f, 38f, 52f), 4f, 4f, paint)
                    }
                    1 -> {
                        canvas.drawRoundRect(RectF(14f, 20f, 50f, 48f), 6f, 6f, paint)
                        paint.color = android.graphics.Color.WHITE
                        canvas.drawRect(22f, 14f, 42f, 24f, paint)
                    }
                    else -> {
                        canvas.drawCircle(32f, 32f, 17f, paint)
                        paint.color = android.graphics.Color.WHITE
                        canvas.drawCircle(32f, 32f, 6f, paint)
                    }
                }
                FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
                bmp.recycle()
            }
            file.absolutePath
        }
    }

    private fun defaultSampleProfile(): BusinessProfile = BusinessProfile(
        id = "sample_preview_profile",
        companyName = "ADVANCE ERP TRADING LTD.",
        tagline = "Global Sourcing • Wholesale Distribution",
        address = "House 42, Road 11, Banani, Dhaka-1213",
        phone = "+880 1700-112233",
        email = "accounts@advanceerp.com",
        website = "advanceerp.com",
        taxNumber = "BIN-004519820-0101"
    )
}
