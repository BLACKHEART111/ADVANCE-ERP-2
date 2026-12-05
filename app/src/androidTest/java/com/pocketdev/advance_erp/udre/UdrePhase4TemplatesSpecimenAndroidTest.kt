package com.pocketdev.advance_erp.udre

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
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
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemePreset
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Phase 4 On-Device Verification Suite (runs ONLY inside isolated `.communicationqa` app; headless, no Activity launch).
 * Renders real specimen PDFs & 160-DPI PNGs for ALL 6 Master Layout Templates (A–F) using all 6 ERP theme presets,
 * real thumbnails, real vector QR, real-data vector charts, authorized signature, Bangla + English localization,
 * Dark Mode white-paper `#FFFFFF` invariant, and multi-page pagination.
 */
@RunWith(AndroidJUnit4::class)
class UdrePhase4TemplatesSpecimenAndroidTest {

    @Test
    fun renderAllSixMasterTemplates_andVerifyQualityInvariants() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            "Phase 4 specimen test must run strictly in isolated communicationqa package",
            "com.pocketdev.advance_erp2.communicationqa",
            context.packageName
        )

        val rootDir = File(context.cacheDir, "udre_phase4_templates").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val pdfDir = File(rootDir, "pdfs").apply { mkdirs() }
        val renderDir = File(rootDir, "renders").apply { mkdirs() }
        val assetDir = File(rootDir, "assets").apply { mkdirs() }

        // Isolated test-only thumbnail, logo, and signature assets (never touches production DB or Settings)
        val logoBmp = createTestLogoBitmap()
        val sigBmp = createTestSignatureBitmap()
        val thumb1 = createTestThumbnailFile(File(assetDir, "thumb_watch.png"), Color.parseColor("#4338CA"), "SW")
        val thumb2 = createTestThumbnailFile(File(assetDir, "thumb_buds.png"), Color.parseColor("#0F766E"), "EB")
        val thumb3 = createTestThumbnailFile(File(assetDir, "thumb_gan.png"), Color.parseColor("#B45309"), "65W")

        val branding = UdreResolvedBranding(
            companyName = "ADVANCE ERP TRADING LTD.",
            phone = "+880 1711-000111",
            address = "House 18, Road 4, Sector 7, Uttara, Dhaka-1230",
            binOrTaxNumber = "004519820-0101",
            email = "accounts@advanceerp.com",
            website = "www.advanceerp.com",
            tagline = "Global Import, Wholesale & Smart Distribution",
            showLogo = true,
            showSignature = true,
            logoBitmap = logoBmp,
            signatureBitmap = sigBmp
        )

        val summaryEntries = JSONArray()
        val fixedTimestamp = 1_796_464_800_000L // 05 Dec 2026
        val periodStart = 1_793_491_200_000L
        val periodEnd = 1_796_428_800_000L

        // =====================================================================
        // 1. TEMPLATE A — COMMERCIAL INVOICE (Royal Purple, Bilingual, Thumbnails, QR, Signature)
        // =====================================================================
        val tokensA = UdreDesignSystem.resolve(
            preset = ThemePreset.ROYAL_PURPLE,
            appLanguage = AppLanguage.BANGLA,
            appearance = PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.STANDARD,
                documentLanguage = PdfDocumentLanguage.BILINGUAL,
                hasExplicitLanguageOverride = true
            ),
            family = UdreDocumentFamily.COMMERCIAL_A,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val pdfA = File(pdfDir, "01_template_a_commercial_invoice.pdf")
        val resA = TemplateACommercialDocument.renderToFile(
            context = context,
            branding = branding,
            input = CommercialDocumentInput(
                titleBn = "বিক্রয় ইনভয়েস",
                titleEn = "SALES INVOICE",
                documentNumber = "INV-2026-0184",
                subtitle = "Tax & Commercial Copy",
                statusText = "PARTIAL PAID",
                statusPair = tokensA.theme.semantic.warningAmber,
                party = PartyInfoData(
                    sectionTitleBn = "ক্রেতার তথ্য",
                    sectionTitleEn = "Bill To",
                    partyName = "মেসার্স রহমান ইলেকট্রনিক্স (Rahman Electronics)",
                    partyCode = "CUST-018",
                    contactPerson = "মোঃ আব্দুর রহমান",
                    phone = "+880 1712-345678",
                    address = "দোকান ৪২, মিরপুর-১০ সুপার মার্কেট, ঢাকা"
                ),
                metadata = ReportMetadataData(
                    sectionTitleBn = "ইনভয়েস বিবরণ",
                    sectionTitleEn = "Invoice Details",
                    rows = listOf(
                        MetadataRowItem("ইনভয়েস তারিখ", "Invoice Date", "05 Dec 2026"),
                        MetadataRowItem("মেয়াদ উত্তীর্ণ", "Due Date", "15 Dec 2026"),
                        MetadataRowItem("গুদাম", "Warehouse", "Dhaka Central Hub"),
                        MetadataRowItem("বিক্রয় প্রতিনিধি", "Sales Rep", "Tariqul Islam")
                    ),
                    statusText = "PARTIAL PAID",
                    statusPair = tokensA.theme.semantic.warningAmber
                ),
                items = listOf(
                    ProductVariantRowInput(1, "Smart Watch Ultra 2 AMOLED", "SKU-SWU2 • Warranty 12m", thumb1.absolutePath, "Titanium / 49mm", "CTN-04", "10 pcs", "৳4,500.00", "৳1,000.00", "৳44,000.00"),
                    ProductVariantRowInput(2, "ANC Wireless Earbuds Pro", "SKU-ANC9 • BT 5.4", thumb2.absolutePath, "Matte Black", "CTN-09", "25 pcs", "৳1,650.00", "৳1,250.00", "৳40,000.00"),
                    ProductVariantRowInput(3, "GaN 65W Fast Charger 3-Port", "SKU-GN65 • UK 3-Pin", thumb3.absolutePath, "Pearl White", "CTN-12", "30 pcs", "৳1,100.00", null, "৳33,000.00"),
                    ProductVariantRowInput(4, "Magnetic MagSafe PowerBank 10000mAh", "SKU-MPB10 • PD 20W", thumb1.absolutePath, "Graphite", "CTN-15", "15 pcs", "৳2,200.00", "৳500.00", "৳32,500.00")
                ),
                summaryRows = listOf(
                    FinancialSummaryRow("সাবটোটাল", "Subtotal", "৳152,250.00"),
                    FinancialSummaryRow("পণ্য ছাড়", "Item Discount", "-৳2,750.00", tokensA.theme.semantic.dangerRed.foreground),
                    FinancialSummaryRow("ডেলিভারি চার্জ", "Delivery Charge", "৳500.00"),
                    FinancialSummaryRow("ইনভয়েস ভ্যাট / কর", "Invoice Tax", "৳2,500.00"),
                    FinancialSummaryRow("নিট সর্বমোট", "Grand Total", "৳152,500.00", isEmphasizedTotal = true),
                    FinancialSummaryRow("পরিশোধিত", "Paid Amount", "৳100,000.00", tokensA.theme.semantic.positiveGreen.foreground)
                ),
                balanceCard = OutstandingBalanceData(
                    titleBn = "বর্তমান বকেয়া",
                    titleEn = "Balance Due",
                    amountText = "৳52,500.00",
                    subtitle = "Paid: ৳100,000.00 • Due by 15 Dec 2026",
                    semanticPair = tokensA.theme.semantic.dangerRed
                ),
                notes = listOf(
                    "বিক্রিত পণ্য ৭ দিনের মধ্যে অক্ষত প্যাকেজিং সহ পরিবর্তনযোগ্য।",
                    "Please reference INV-2026-0184 on all bank or MFS settlements."
                ),
                qrBarcode = UdreQrBarcodeData(qrPayload = "ADVANCEERP|INV-2026-0184|152500|BDT"),
                generatedAtMs = fixedTimestamp
            ),
            tokens = tokensA,
            outputFile = pdfA
        )
        assertFalse(resA.metrics.hasAnyFooterOverlap)
        renderPagesToPng(pdfA, renderDir, "01_template_a_commercial_invoice", maxPages = 1)
        summaryEntries.put(metricsJson("Template A — Commercial Invoice", resA))

        // =====================================================================
        // 2. TEMPLATE B — LEDGER STATEMENT (Ocean Teal, Compact, Page-1 Top <= 24%, Cancelled Row, 2 Pages)
        // =====================================================================
        val tokensB = UdreDesignSystem.resolve(
            preset = ThemePreset.OCEAN_TEAL,
            appLanguage = AppLanguage.BANGLA,
            appearance = PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.COMPACT,
                documentLanguage = PdfDocumentLanguage.BILINGUAL,
                hasExplicitLanguageOverride = true
            ),
            family = UdreDocumentFamily.LEDGER_STATEMENT_B,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val ledgerRows = (1..38).map { i ->
            val isCancelled = i == 7 || i == 23
            val isPayment = i % 3 == 0 && !isCancelled
            LedgerTableRowInput(
                dateText = "${((i - 1) % 28) + 1} Nov 26",
                referenceText = if (isPayment) "RCP-26-${200 + i}" else "INV-26-${300 + i}",
                particularsText = when {
                    isCancelled -> "বাতিলকৃত এন্ট্রি — Duplicate Invoice #$i (Reversed)"
                    isPayment -> "ব্যাংক রসিদ — City Bank BEFTN Settlement"
                    else -> "পাইকারি বিক্রয় — Batch Shipment #$i"
                },
                fxOrNoteSubline = if (i % 5 == 0) "Ref: CHQ-${8800 + i} • Verified" else null,
                statusText = when {
                    isCancelled -> "CANCELLED"
                    isPayment -> "PAID"
                    else -> "POSTED"
                },
                statusPair = when {
                    isCancelled -> tokensB.theme.semantic.dangerRed
                    isPayment -> tokensB.theme.semantic.positiveGreen
                    else -> tokensB.theme.semantic.creditBlue
                },
                debitText = if (!isPayment) "৳24,500.00" else "",
                creditText = if (isPayment) "৳30,000.00" else "",
                balanceText = "৳${145_000 + i * 2_400}.00",
                isCancelledOrReversed = isCancelled
            )
        }
        val pdfB = File(pdfDir, "02_template_b_ledger_statement.pdf")
        val resB = TemplateBLedgerStatement.renderToFile(
            context = context,
            branding = branding,
            input = LedgerStatementInput(
                titleBn = "কাস্টমার লেজার স্টেটমেন্ট",
                titleEn = "CUSTOMER STATEMENT",
                documentNumber = "STMT-2026-018",
                party = PartyInfoData("গ্রাহক", "Customer", "আল-মদিনা এন্টারপ্রাইজ", "CUST-024", phone = "+880 1811-223344", address = "চকবাজার, ঢাকা"),
                startDateMs = periodStart,
                endDateMs = periodEnd,
                kpiCards = listOf(
                    UdreKpiCardItem("প্রারম্ভিক", "Opening", "৳145,000", semanticPair = tokensB.theme.semantic.neutralTheme),
                    UdreKpiCardItem("মোট ডেবিট", "Total Debit", "৳637,000", semanticPair = tokensB.theme.semantic.creditBlue),
                    UdreKpiCardItem("মোট ক্রেডিট", "Total Credit", "৳360,000", semanticPair = tokensB.theme.semantic.positiveGreen),
                    UdreKpiCardItem("সমন্বয়", "Cancelled", "৳49,000", semanticPair = tokensB.theme.semantic.warningAmber),
                    UdreKpiCardItem("সমাপনী বকেয়া", "Closing Due", "৳236,200", semanticPair = tokensB.theme.semantic.dangerRed)
                ),
                rows = ledgerRows,
                closingBalanceCard = OutstandingBalanceData(
                    titleBn = "সমাপনী বকেয়া ব্যালেন্স",
                    titleEn = "Closing Outstanding Balance",
                    amountText = "৳236,200.00",
                    subtitle = "38 ledger entries • 2 cancelled entries excluded from payable total",
                    semanticPair = tokensB.theme.semantic.dangerRed
                ),
                notes = listOf("কোনো অসঙ্গতি থাকলে ৭ কর্মদিবসের মধ্যে হিসাব বিভাগে অবহিত করুন।"),
                signatureSlots = listOf(
                    UdreSignatureSlot("গ্রাহকের নিশ্চিতকরণ", "Customer Confirmation"),
                    UdreSignatureSlot("হিসাবরক্ষণ কর্মকর্তা", "Accounts Officer", embedAuthorizedSignature = true)
                ),
                generatedAtMs = fixedTimestamp
            ),
            tokens = tokensB,
            outputFile = pdfB
        )
        assertTrue("Template B Page-1 top must stay within 24% budget", resB.metrics.withinLedgerTopBudget)
        assertTrue("Template B must paginate across >= 2 pages", resB.totalPages >= 2)
        assertTrue("Template B must repeat table header", resB.metrics.continuationTableHeadersCount >= 1)
        assertFalse(resB.metrics.hasAnyFooterOverlap)
        renderPagesToPng(pdfB, renderDir, "02_template_b_ledger_statement", maxPages = 2)
        summaryEntries.put(metricsJson("Template B — Ledger Statement", resB))

        // =====================================================================
        // 3. TEMPLATE C — BUSINESS ANALYTICS (Graphite, Gross/Net Profit/Cash Flow KPIs, Real-Data Vector Charts)
        // =====================================================================
        val tokensC = UdreDesignSystem.resolve(
            preset = ThemePreset.GRAPHITE,
            appLanguage = AppLanguage.ENGLISH,
            appearance = PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.COMPACT,
                documentLanguage = PdfDocumentLanguage.BILINGUAL,
                hasExplicitLanguageOverride = true
            ),
            family = UdreDocumentFamily.ANALYTICS_C,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val pdfC = File(pdfDir, "03_template_c_business_analytics.pdf")
        val resC = TemplateCBusinessAnalytics.renderToFile(
            context = context,
            branding = branding,
            input = BusinessAnalyticsInput(
                titleBn = "ব্যবসায়িক মুনাফা ও অ্যানালিটিক্স",
                titleEn = "EXECUTIVE PROFIT ANALYTICS",
                documentNumber = "ANL-2026-12",
                subtitle = "Gross Profit, Net Profit & Cash Flow Breakdown",
                startDateMs = periodStart,
                endDateMs = periodEnd,
                filterTags = listOf("All Channels", "Import Vault Included", "BDT"),
                kpiCards = listOf(
                    UdreKpiCardItem("মোট বিক্রয়", "Total Revenue", "৳2,480,000", "+14.2% vs last mo", tokensC.theme.semantic.creditBlue),
                    UdreKpiCardItem("গ্রস লাভ", "Gross Profit", "৳615,000", "24.8% margin", tokensC.theme.semantic.positiveGreen),
                    UdreKpiCardItem("নিট লাভ (কর বাদে)", "Net Profit", "৳412,500", "After OpEx & Tax", tokensC.theme.semantic.positiveGreen),
                    UdreKpiCardItem("নিট ক্যাশ ফ্লো", "Net Cash Flow", "৳285,000", "Cash In - Outflow", tokensC.theme.semantic.neutralTheme)
                ),
                charts = listOf(
                    UdreChartSpec(
                        titleBn = "শীর্ষ শিপমেন্ট ভিত্তিক নিট মুনাফা",
                        titleEn = "Net Profit by Import Shipment",
                        type = UdreChartType.HORIZONTAL_BAR,
                        points = listOf(
                            UdreChartDataPoint("SHP-2611 (Shenzhen Tech)", 168_000.0, "৳168,000"),
                            UdreChartDataPoint("SHP-2610 (Yiwu Accessories)", 124_500.0, "৳124,500"),
                            UdreChartDataPoint("SHP-2609 (Guangzhou Audio)", 89_000.0, "৳89,000"),
                            UdreChartDataPoint("SHP-2608 (Sample Clearance)", -12_000.0, "-৳12,000")
                        )
                    ),
                    UdreChartSpec(
                        titleBn = "ব্যয় ও মুনাফা বণ্টন (Revenue Allocation)",
                        titleEn = "Revenue Allocation Breakdown",
                        type = UdreChartType.SEGMENTED_DISTRIBUTION,
                        points = listOf(
                            UdreChartDataPoint("COGS", 1_865_000.0, "৳1,865,000"),
                            UdreChartDataPoint("OpEx", 164_500.0, "৳164,500"),
                            UdreChartDataPoint("Invoice Tax", 38_000.0, "৳38,000"),
                            UdreChartDataPoint("Net Profit", 412_500.0, "৳412,500")
                        )
                    )
                ),
                tableSections = listOf(
                    AnalyticsTableSection(
                        id = "product_profit_table",
                        titleBn = "শীর্ষ পণ্যের লাভ-ক্ষতি বিশ্লেষণ",
                        titleEn = "Top Product Profitability",
                        columns = listOf(
                            UdreColumnSpec("prod", "Product / SKU", UdreHorizontalAlignment.START, false, 150f, weight = 2.4f),
                            UdreColumnSpec("qty", "Sold", UdreHorizontalAlignment.END, true, 46f, weight = 0.6f, canWrap = false),
                            UdreColumnSpec("rev", "Revenue", UdreHorizontalAlignment.END, true, 76f, weight = 0.9f, canWrap = false),
                            UdreColumnSpec("cogs", "COGS", UdreHorizontalAlignment.END, true, 72f, weight = 0.9f, canWrap = false),
                            UdreColumnSpec("profit", "Net Profit", UdreHorizontalAlignment.END, true, 76f, weight = 0.95f, canWrap = false),
                            UdreColumnSpec("margin", "Margin", UdreHorizontalAlignment.END, true, 48f, weight = 0.65f, canWrap = false)
                        ),
                        rows = listOf(
                            UdreTableRowData(listOf(UdreTableCellData("Smart Watch Ultra 2", "SKU-SWU2"), UdreTableCellData("180"), UdreTableCellData("৳810,000"), UdreTableCellData("৳585,000"), UdreTableCellData("৳178,500", textColorArgb = tokensC.theme.semantic.positiveGreen.foreground, isBold = true), UdreTableCellData("22.0%"))),
                            UdreTableRowData(listOf(UdreTableCellData("ANC Earbuds Pro", "SKU-ANC9"), UdreTableCellData("420"), UdreTableCellData("৳693,000"), UdreTableCellData("৳512,000"), UdreTableCellData("৳134,000", textColorArgb = tokensC.theme.semantic.positiveGreen.foreground, isBold = true), UdreTableCellData("19.3%"))),
                            UdreTableRowData(listOf(UdreTableCellData("GaN 65W Fast Charger", "SKU-GN65"), UdreTableCellData("540"), UdreTableCellData("৳594,000"), UdreTableCellData("৳468,000"), UdreTableCellData("৳100,000", textColorArgb = tokensC.theme.semantic.positiveGreen.foreground, isBold = true), UdreTableCellData("16.8%"))),
                            UdreTableRowData(listOf(UdreTableCellData("মোট (Total)", isBold = true), UdreTableCellData("1,140", isBold = true), UdreTableCellData("৳2,097,000", isBold = true), UdreTableCellData("৳1,565,000", isBold = true), UdreTableCellData("৳412,500", isBold = true), UdreTableCellData("19.7%", isBold = true)), isTotalRow = true)
                        )
                    )
                ),
                notes = listOf("Gross Profit includes invoice tax; Net Profit deducts both operating expenses and invoice tax per verified ERP accounting rule."),
                generatedAtMs = fixedTimestamp
            ),
            tokens = tokensC,
            outputFile = pdfC
        )
        assertFalse(resC.metrics.hasAnyFooterOverlap)
        renderPagesToPng(pdfC, renderDir, "03_template_c_business_analytics", maxPages = 1)
        summaryEntries.put(metricsJson("Template C — Business Analytics", resC))

        // =====================================================================
        // 4. TEMPLATE D — PURCHASE & IMPORT OPERATIONS (Champagne Gold, Multi-Currency CNY/BDT, Thumbnails, CTN)
        // =====================================================================
        val tokensD = UdreDesignSystem.resolve(
            preset = ThemePreset.CHAMPAGNE_GOLD,
            appLanguage = AppLanguage.ENGLISH,
            appearance = PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.COMPACT,
                documentLanguage = PdfDocumentLanguage.BILINGUAL,
                hasExplicitLanguageOverride = true
            ),
            family = UdreDocumentFamily.OPERATIONS_D,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val pdfD = File(pdfDir, "04_template_d_purchase_operations.pdf")
        val resD = TemplateDPurchaseOperations.renderToFile(
            context = context,
            branding = branding,
            input = PurchaseOperationsInput(
                titleBn = "ইমপোর্ট ক্রয় ও ল্যান্ডেড শিট",
                titleEn = "IMPORT PO & PACKING",
                documentNumber = "PO-CN-2026-089",
                subtitle = "Shenzhen Sea/Air Consolidated",
                statusText = "IN TRANSIT",
                statusPair = tokensD.theme.semantic.creditBlue,
                party = PartyInfoData(
                    "সাপ্লায়ার তথ্য", "Supplier",
                    "Shenzhen Horizon Electronics Co., Ltd.",
                    "SUP-CN-014", "Kevin Zhang", "+86 755-8822-9100", "Bao'an District, Shenzhen, China"
                ),
                metadata = ReportMetadataData(
                    "শিপমেন্ট ও মুদ্রা বিবরণ", "Shipment & FX Metadata",
                    listOf(
                        MetadataRowItem("শিপমেন্ট কোড", "Shipment #", "SHP-2612-SZ"),
                        MetadataRowItem("বিনিময় হার", "FX Rate", "1 CNY = 17.0000 BDT", isBold = true),
                        MetadataRowItem("মোট কার্টন", "Total Cartons", "18 CTNs (262.5 kg)"),
                        MetadataRowItem("গন্তব্য গুদাম", "Destination", "Dhaka Central Hub")
                    ),
                    statusText = "IN TRANSIT",
                    statusPair = tokensD.theme.semantic.creditBlue
                ),
                kpiCards = listOf(
                    UdreKpiCardItem("মোট কার্টন", "Total CTN", "18 CTNs", semanticPair = tokensD.theme.semantic.neutralTheme),
                    UdreKpiCardItem("মোট ইউনিট", "Total Qty", "1,400 pcs", semanticPair = tokensD.theme.semantic.creditBlue),
                    UdreKpiCardItem("FOB (CNY)", "Foreign Cost", "¥68,500.00", semanticPair = tokensD.theme.semantic.warningAmber),
                    UdreKpiCardItem("ল্যান্ডেড (BDT)", "Landed Total", "৳1,349,500", semanticPair = tokensD.theme.semantic.positiveGreen)
                ),
                primaryItems = listOf(
                    ProductVariantRowInput(1, "Smart Watch Ultra 2", "SKU-SWU2 • HS 8517.62", thumb1.absolutePath, "Titanium", "CTN 1-6", "300 pcs", "¥115.00", null, "¥34,500.00"),
                    ProductVariantRowInput(2, "ANC Wireless Earbuds", "SKU-ANC9 • HS 8518.30", thumb2.absolutePath, "Matte Black", "CTN 7-12", "500 pcs", "¥44.00", null, "¥22,000.00"),
                    ProductVariantRowInput(3, "GaN 65W Charger UK", "SKU-GN65 • HS 8504.40", thumb3.absolutePath, "White", "CTN 13-18", "600 pcs", "¥20.00", null, "¥12,000.00")
                ),
                currencyCode = "CNY",
                secondaryTables = listOf(
                    OperationsTableSection(
                        id = "landed_cost_breakdown",
                        titleBn = "ল্যান্ডেড কস্ট ও কার্টন সারসংক্ষেপ",
                        titleEn = "Landed Cost & Carton Allocation",
                        columns = listOf(
                            UdreColumnSpec("head", "Cost Component", UdreHorizontalAlignment.START, false, 180f, weight = 2.4f),
                            UdreColumnSpec("basis", "Allocation Basis", UdreHorizontalAlignment.START, false, 110f, weight = 1.2f),
                            UdreColumnSpec("bdt", "Amount (BDT)", UdreHorizontalAlignment.END, true, 90f, weight = 1.0f, canWrap = false)
                        ),
                        rows = listOf(
                            UdreTableRowData(listOf(UdreTableCellData("FOB Supplier Value (¥68,500 @ 17.0000)"), UdreTableCellData("Direct Value"), UdreTableCellData("৳1,164,500.00"))),
                            UdreTableRowData(listOf(UdreTableCellData("Air/Sea Freight & Forwarding"), UdreTableCellData("By Gross Weight"), UdreTableCellData("৳115,000.00"))),
                            UdreTableRowData(listOf(UdreTableCellData("Customs Duty & Clearing"), UdreTableCellData("By Value"), UdreTableCellData("৳70,000.00"))),
                            UdreTableRowData(listOf(UdreTableCellData("মোট ল্যান্ডেড কস্ট (Total Landed Cost)", isBold = true), UdreTableCellData("18 CTNs", isBold = true), UdreTableCellData("৳1,349,500.00", isBold = true)), isTotalRow = true)
                        )
                    )
                ),
                notes = listOf("Shipping Mark: ADV-DHAKA-2612 / CTN NO: 1-18 / MADE IN CHINA."),
                qrBarcode = UdreQrBarcodeData(barcodePayload = "PO-CN-2026-089"),
                generatedAtMs = fixedTimestamp
            ),
            tokens = tokensD,
            outputFile = pdfD
        )
        assertFalse(resD.metrics.hasAnyFooterOverlap)
        renderPagesToPng(pdfD, renderDir, "04_template_d_purchase_operations", maxPages = 1)
        summaryEntries.put(metricsJson("Template D — Purchase & Operations", resD))

        // =====================================================================
        // 5. TEMPLATE E — PAYMENT RECEIPT / VOUCHER (Sage Green, Hero Amount Card, Allocation Table, QR + Signature)
        // =====================================================================
        val tokensE = UdreDesignSystem.resolve(
            preset = ThemePreset.SAGE_GREEN,
            appLanguage = AppLanguage.BANGLA,
            appearance = PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.STANDARD,
                documentLanguage = PdfDocumentLanguage.BILINGUAL,
                hasExplicitLanguageOverride = true
            ),
            family = UdreDocumentFamily.RECEIPT_VOUCHER_E,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val pdfE = File(pdfDir, "05_template_e_receipt_voucher.pdf")
        val resE = TemplateEReceiptVoucher.renderToFile(
            context = context,
            branding = branding,
            input = ReceiptVoucherInput(
                titleBn = "পেমেন্ট রসিদ",
                titleEn = "PAYMENT RECEIPT",
                voucherNumber = "RCP-2026-0412",
                subtitle = "Official Money Receipt",
                statusText = "VERIFIED",
                statusPair = tokensE.theme.semantic.positiveGreen,
                heroAmountCard = OutstandingBalanceData(
                    titleBn = "মোট গৃহীত অর্থ (Amount Received)",
                    titleEn = "Total Amount Received",
                    amountText = "৳125,000.00",
                    subtitle = "কথায়: এক লক্ষ পঁচিশ হাজার টাকা মাত্র (One Hundred Twenty-Five Thousand BDT Only)",
                    semanticPair = tokensE.theme.semantic.positiveGreen
                ),
                party = PartyInfoData(
                    "যার নিকট হতে প্রাপ্ত", "Received From",
                    "মেসার্স ঢাকা ডিজিটাল মার্ট", "CUST-007", "মোঃ কামরুল হাসান", "+880 1911-445566", "মতিঝিল বা/এ, ঢাকা-১০০০"
                ),
                paymentDetails = PaymentDetailsData(
                    paymentMethod = "Bank Transfer (RTGS)",
                    accountName = "The City Bank PLC — Main A/C",
                    transactionRef = "RTGS-20261205-8841",
                    paymentDateText = "05 Dec 2026, 11:45 AM"
                ),
                allocationColumns = listOf(
                    UdreColumnSpec("inv", "ইনভয়েস # / Invoice #", UdreHorizontalAlignment.START, false, 115f, weight = 1.4f),
                    UdreColumnSpec("date", "তারিখ / Date", UdreHorizontalAlignment.START, false, 78f, weight = 0.9f, canWrap = false),
                    UdreColumnSpec("total", "বিল / Bill", UdreHorizontalAlignment.END, true, 82f, weight = 0.95f, canWrap = false),
                    UdreColumnSpec("paid", "বরাদ্দ / Allocated", UdreHorizontalAlignment.END, true, 90f, weight = 1.0f, canWrap = false)
                ),
                allocationRows = listOf(
                    UdreTableRowData(listOf(UdreTableCellData("INV-2026-0142"), UdreTableCellData("18 Nov 2026"), UdreTableCellData("৳75,000.00"), UdreTableCellData("৳75,000.00", textColorArgb = tokensE.theme.semantic.positiveGreen.foreground, isBold = true))),
                    UdreTableRowData(listOf(UdreTableCellData("INV-2026-0169"), UdreTableCellData("29 Nov 2026"), UdreTableCellData("৳80,000.00"), UdreTableCellData("৳50,000.00", textColorArgb = tokensE.theme.semantic.positiveGreen.foreground, isBold = true))),
                    UdreTableRowData(listOf(UdreTableCellData("মোট সমন্বয় (Total Allocated)", isBold = true), UdreTableCellData(""), UdreTableCellData("৳155,000.00", isBold = true), UdreTableCellData("৳125,000.00", isBold = true)), isTotalRow = true)
                ),
                balanceImpactRows = listOf(
                    FinancialSummaryRow("পূর্ববর্তী বকেয়া", "Previous Outstanding", "৳155,000.00"),
                    FinancialSummaryRow("বর্তমান পরিশোধ", "Paid Today", "-৳125,000.00", tokensE.theme.semantic.positiveGreen.foreground),
                    FinancialSummaryRow("অবশিষ্ট বকেয়া", "Remaining Due", "৳30,000.00", tokensE.theme.semantic.dangerRed.foreground, isEmphasizedTotal = true)
                ),
                notes = listOf("ব্যাংক ক্লিয়ারেন্স সাপেক্ষে এই রসিদ কার্যকর বলে গণ্য হবে।"),
                qrBarcode = UdreQrBarcodeData(qrPayload = "ADVANCEERP|RCP-2026-0412|125000|BDT"),
                generatedAtMs = fixedTimestamp
            ),
            tokens = tokensE,
            outputFile = pdfE
        )
        assertFalse(resE.metrics.hasAnyFooterOverlap)
        renderPagesToPng(pdfE, renderDir, "05_template_e_receipt_voucher", maxPages = 1)
        summaryEntries.put(metricsJson("Template E — Payment Receipt", resE))

        // =====================================================================
        // 6. TEMPLATE F — MULTI-PAGE FINANCIAL REPORT (Dusty Rose, Dark Mode -> White Paper `#FFFFFF`, Zero Clipping!)
        // =====================================================================
        val tokensF = UdreDesignSystem.resolve(
            preset = ThemePreset.DUSTY_ROSE,
            appearanceMode = AppearanceMode.DARK,
            appLanguage = AppLanguage.ENGLISH,
            appearance = PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.COMPACT,
                documentLanguage = PdfDocumentLanguage.BILINGUAL,
                hasExplicitLanguageOverride = true
            ),
            family = UdreDocumentFamily.FINANCIAL_REPORT_F,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        assertEquals("PDF paper must stay pure white #FFFFFF", Color.WHITE, tokensF.theme.pageBackground)

        val finCols = listOf(
            UdreColumnSpec("code", "কোড / Code", UdreHorizontalAlignment.START, false, 62f, maxWidthPt = 78f, weight = 0.7f, canWrap = false),
            UdreColumnSpec("head", "অ্যাকাউন্ট খাত / Account Head", UdreHorizontalAlignment.START, false, 210f, weight = 2.8f),
            UdreColumnSpec("note", "ধরন / Group", UdreHorizontalAlignment.START, false, 86f, maxWidthPt = 115f, weight = 1.0f),
            UdreColumnSpec("amt", "পরিমাণ / Amount (BDT)", UdreHorizontalAlignment.END, true, 98f, weight = 1.1f, canWrap = false)
        )
        val revRows = (1..14).map { i ->
            UdreTableRowData(listOf(UdreTableCellData("40${10 + i}"), UdreTableCellData("বিক্রয় আয় খাত #$i — Wholesale Channel $i"), UdreTableCellData("Operating Income"), UdreTableCellData("৳175,000.00")))
        } + UdreTableRowData(listOf(UdreTableCellData(""), UdreTableCellData("মোট পরিচালন আয় (Total Revenue)", isBold = true), UdreTableCellData(""), UdreTableCellData("৳2,450,000.00", isBold = true)), isTotalRow = true)

        val cogsRows = (1..8).map { i ->
            UdreTableRowData(listOf(UdreTableCellData("50${10 + i}"), UdreTableCellData("পণ্য ক্রয় ও আমদানি ব্যয় #$i — Landed COGS"), UdreTableCellData("Direct COGS"), UdreTableCellData("৳220,000.00")))
        } + UdreTableRowData(listOf(UdreTableCellData(""), UdreTableCellData("মোট বিক্রিত পণ্যের ব্যয় (Total COGS)", isBold = true), UdreTableCellData(""), UdreTableCellData("৳1,760,000.00", isBold = true)), isSubtotalRow = true)

        val opexRows = (1..18).map { i ->
            UdreTableRowData(listOf(UdreTableCellData("60${10 + i}"), UdreTableCellData("পরিচালন ব্যয় খাত #$i — Admin, Rent & Logistics"), UdreTableCellData("Operating Exp."), UdreTableCellData("৳14,000.00")))
        } + UdreTableRowData(listOf(UdreTableCellData("6990"), UdreTableCellData("ইনভয়েস ভ্যাট / কর সমন্বয় (Invoice Tax Deducted in Net Profit)"), UdreTableCellData("Tax Expense"), UdreTableCellData("৳38,000.00"))) +
            UdreTableRowData(listOf(UdreTableCellData(""), UdreTableCellData("মোট পরিচালন ও কর ব্যয় (Total OpEx & Tax)", isBold = true), UdreTableCellData(""), UdreTableCellData("৳290,000.00", isBold = true)), isTotalRow = true)

        val pdfF = File(pdfDir, "06_template_f_financial_report.pdf")
        val resF = TemplateFFinancialReport.renderToFile(
            context = context,
            branding = branding,
            input = FinancialReportInput(
                titleBn = "লাভ-ক্ষতি বিবরণী",
                titleEn = "PROFIT & LOSS STATEMENT",
                documentNumber = "FIN-PL-2026-Q4",
                subtitle = "Audited Internal Management Accounts",
                startDateMs = periodStart,
                endDateMs = periodEnd,
                filterTags = listOf("Accrual Basis", "Multi-Page Verified", "BDT"),
                kpiCards = listOf(
                    UdreKpiCardItem("মোট আয়", "Total Revenue", "৳2,450,000", semanticPair = tokensF.theme.semantic.creditBlue),
                    UdreKpiCardItem("মোট COGS", "Total COGS", "৳1,760,000", semanticPair = tokensF.theme.semantic.warningAmber),
                    UdreKpiCardItem("গ্রস মুনাফা", "Gross Profit", "৳690,000", semanticPair = tokensF.theme.semantic.positiveGreen),
                    UdreKpiCardItem("নিট মুনাফা", "Net Profit", "৳400,000", semanticPair = tokensF.theme.semantic.positiveGreen)
                ),
                sections = listOf(
                    FinancialStatementSection("pl_rev", "১. পরিচালন আয় (Revenue)", "1. Operating Revenue", finCols, revRows),
                    FinancialStatementSection("pl_cogs", "২. বিক্রিত পণ্যের ব্যয় (Cost of Goods Sold)", "2. Cost of Goods Sold", finCols, cogsRows),
                    FinancialStatementSection("pl_opex", "৩. পরিচালন ব্যয় ও কর (Operating Expenses & Tax)", "3. Operating Expenses & Tax", finCols, opexRows)
                ),
                bottomResultCard = OutstandingBalanceData(
                    titleBn = "নিট মুনাফা (Net Profit After Tax)",
                    titleEn = "Net Profit (Post-Tax)",
                    amountText = "৳400,000.00",
                    subtitle = "Gross Profit ৳690,000 − OpEx ৳252,000 − Invoice Tax ৳38,000 = ৳400,000 (16.3% Net Margin)",
                    semanticPair = tokensF.theme.semantic.positiveGreen
                ),
                notes = listOf(
                    "Confirmed Profit Rule: Invoice taxMinor remains in Gross Profit and is deducted cleanly in Net Profit.",
                    "Multi-page pagination verified with zero bottom clipping and exact Page X of Y numbering."
                ),
                generatedAtMs = fixedTimestamp
            ),
            tokens = tokensF,
            outputFile = pdfF
        )
        assertTrue("Template F must span >= 2 pages cleanly", resF.totalPages >= 2)
        assertFalse("Template F must have zero footer overlap", resF.metrics.hasAnyFooterOverlap)
        renderPagesToPng(pdfF, renderDir, "06_template_f_financial_report", maxPages = 2)
        summaryEntries.put(metricsJson("Template F — Financial Report (P&L)", resF))

        File(rootDir, "summary.json").writeText(
            JSONObject().apply {
                put("phase", "Phase 4 — 23 Components & 6 Master Layout Templates (A-F)")
                put("templates", summaryEntries)
            }.toString(2)
        )

        logoBmp.recycle()
        sigBmp.recycle()
    }

    private fun metricsJson(name: String, res: com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult) = JSONObject().apply {
        put("name", name)
        put("file", res.file.name)
        put("totalPages", res.totalPages)
        put("fileBytes", res.fileBytes)
        put("renderDurationMs", res.renderDurationMs)
        put("totalTableRowsPlaced", res.metrics.totalTableRowsPlaced)
        put("continuationTableHeadersCount", res.metrics.continuationTableHeadersCount)
        put("page1TopSectionRatio", res.metrics.page1TopSectionRatio.toDouble())
        put("withinLedgerTopBudget", res.metrics.withinLedgerTopBudget)
        put("hasAnyFooterOverlap", res.metrics.hasAnyFooterOverlap)
    }

    private fun renderPagesToPng(pdfFile: File, outDir: File, prefix: String, maxPages: Int) {
        val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        try {
            val count = minOf(renderer.pageCount, maxPages)
            for (i in 0 until count) {
                val page = renderer.openPage(i)
                try {
                    val scale = 160f / 72f
                    val bmp = Bitmap.createBitmap(
                        (page.width * scale).toInt().coerceAtLeast(1),
                        (page.height * scale).toInt().coerceAtLeast(1),
                        Bitmap.Config.ARGB_8888
                    )
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    val out = File(outDir, "${prefix}_p${i + 1}.png")
                    FileOutputStream(out).use { fos ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 92, fos)
                    }
                    bmp.recycle()
                } finally {
                    page.close()
                }
            }
        } finally {
            renderer.close()
            pfd.close()
        }
    }

    private fun createTestLogoBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE
        c.drawRoundRect(RectF(8f, 8f, 152f, 152f), 28f, 28f, p)
        p.color = Color.parseColor("#4F46E5")
        p.textSize = 66f
        p.isFakeBoldText = true
        p.textAlign = Paint.Align.CENTER
        c.drawText("AE", 80f, 102f, p)
        return bmp
    }

    private fun createTestSignatureBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(260, 84, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            style = Paint.Style.STROKE
            strokeWidth = 4.2f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path = Path().apply {
            moveTo(24f, 58f)
            cubicTo(48f, 12f, 76f, 68f, 104f, 34f)
            cubicTo(126f, 10f, 146f, 66f, 176f, 36f)
            cubicTo(196f, 18f, 214f, 52f, 240f, 44f)
        }
        c.drawPath(path, p)
        return bmp
    }

    private fun createTestThumbnailFile(file: File, bgColor: Int, code: String): File {
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = bgColor
        c.drawRoundRect(RectF(0f, 0f, 128f, 128f), 16f, 16f, p)
        p.color = Color.WHITE
        p.textSize = 40f
        p.isFakeBoldText = true
        p.textAlign = Paint.Align.CENTER
        c.drawText(code, 64f, 78f, p)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bmp.recycle()
        return file
    }
}
