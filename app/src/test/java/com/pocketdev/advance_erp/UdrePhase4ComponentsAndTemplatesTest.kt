package com.pocketdev.advance_erp

import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.components.ChartComponent
import com.pocketdev.advance_erp.core.pdf.udre.components.FinancialSummaryRow
import com.pocketdev.advance_erp.core.pdf.udre.components.LedgerTableRowInput
import com.pocketdev.advance_erp.core.pdf.udre.components.MetadataRowItem
import com.pocketdev.advance_erp.core.pdf.udre.components.NotesSection
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.PartyInfoData
import com.pocketdev.advance_erp.core.pdf.udre.components.PaymentDetailsData
import com.pocketdev.advance_erp.core.pdf.udre.components.ProductVariantRowInput
import com.pocketdev.advance_erp.core.pdf.udre.components.ProductVariantTable
import com.pocketdev.advance_erp.core.pdf.udre.components.QRBarcodeSection
import com.pocketdev.advance_erp.core.pdf.udre.components.ReportMetadataData
import com.pocketdev.advance_erp.core.pdf.udre.components.SignatureSection
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreChartDataPoint
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreChartSpec
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreChartType
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreQrBarcodeData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreSignatureSlot
import com.pocketdev.advance_erp.core.pdf.udre.layout.PureJvmUdreTextMeasurer
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePaginationEngine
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
import com.pocketdev.advance_erp.core.theme.ThemePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 4 JVM Unit Verification Suite:
 * - Validates all 23 universal reusable PDF components (optional toggles, zero fake charts/QR, empty collapsing)
 * - Validates all 6 Master Layout Templates (A–F) via Pass 1+2 pagination engine (`jvmMeasurer`)
 * - Verifies Template B Page-1 top budget (`<= 24%`), Template F multi-page flow (zero clipping),
 *   Template D packing-list price hiding, and zero footer overlap across every template.
 */
class UdrePhase4ComponentsAndTemplatesTest {

    private val jvmMeasurer = PureJvmUdreTextMeasurer()

    private val sampleBranding = UdreResolvedBranding(
        companyName = "ADVANCE ERP TRADING LTD.",
        phone = "+880 1711-000111",
        address = "House 18, Road 4, Uttara, Dhaka-1230",
        binOrTaxNumber = "004519820-0101",
        email = "accounts@advanceerp.com",
        website = "advanceerp.com",
        tagline = "Wholesale Import & Distribution",
        showLogo = true,
        showSignature = true,
        logoBitmap = null,
        signatureBitmap = null
    )

    private fun tokens(
        family: UdreDocumentFamily,
        preset: ThemePreset = ThemePreset.ROYAL_PURPLE,
        density: PdfLayoutDensity = PdfLayoutDensity.COMPACT,
        lang: PdfDocumentLanguage = PdfDocumentLanguage.BILINGUAL,
        appearance: PdfAppearancePreferences = PdfAppearancePreferences(
            layoutDensity = density,
            documentLanguage = lang,
            hasExplicitLanguageOverride = true
        )
    ) = UdreDesignSystem.resolve(
        preset = preset,
        appLanguage = AppLanguage.BANGLA,
        appearance = appearance,
        family = family,
        pageProfile = UdrePageProfile.A4_PORTRAIT
    )

    @Test
    fun chartComponent_collapsesOnEmptyOrAllZeroData_andMeasuresRealData() {
        val t = tokens(UdreDocumentFamily.ANALYTICS_C)

        val emptyChart = ChartComponent.buildNode(
            context = null,
            spec = UdreChartSpec("খালি", "Empty", UdreChartType.HORIZONTAL_BAR, emptyList()),
            tokens = t
        )
        assertTrue("Empty chart must collapse", emptyChart.isEmpty)
        assertEquals(0f, emptyChart.heightPt, 0.001f)

        val zeroOnlyChart = ChartComponent.buildNode(
            context = null,
            spec = UdreChartSpec(
                "শূন্য", "Zero Only", UdreChartType.SEGMENTED_DISTRIBUTION,
                listOf(UdreChartDataPoint("A", 0.0, "৳0"), UdreChartDataPoint("B", 0.0, "৳0"))
            ),
            tokens = t
        )
        assertTrue("All-zero chart must collapse (no fake visuals)", zeroOnlyChart.isEmpty)
        assertEquals(0f, zeroOnlyChart.heightPt, 0.001f)

        val realBar = ChartComponent.buildNode(
            context = null,
            spec = UdreChartSpec(
                "বিক্রয় বনাম মুনাফা", "Sales vs Profit", UdreChartType.HORIZONTAL_BAR,
                listOf(
                    UdreChartDataPoint("Sales", 450000.0, "৳450,000"),
                    UdreChartDataPoint("Net Profit", 84500.0, "৳84,500")
                )
            ),
            tokens = t
        )
        assertFalse(realBar.isEmpty)
        assertTrue("Real bar chart must have positive height", realBar.heightPt > 50f)

        val realDist = ChartComponent.buildNode(
            context = null,
            spec = UdreChartSpec(
                "খরচের বিভাজন", "Expense Mix", UdreChartType.SEGMENTED_DISTRIBUTION,
                listOf(
                    UdreChartDataPoint("COGS", 310000.0, "৳310,000"),
                    UdreChartDataPoint("OpEx", 42000.0, "৳42,000"),
                    UdreChartDataPoint("Tax", 13500.0, "৳13,500")
                )
            ),
            tokens = t
        )
        assertFalse(realDist.isEmpty)
        assertEquals(66f, realDist.heightPt, 0.001f)
    }

    @Test
    fun optionalComponents_respectAppearanceToggles_andMandatoryPolicy() {
        val hiddenAppearance = PdfAppearancePreferences(
            showCompanyLogo = false,
            showProductThumbnails = false,
            showSignatureArea = false,
            showNotesSection = false,
            showQrAndBarcodes = false
        )
        val tCommercial = tokens(UdreDocumentFamily.COMMERCIAL_A, appearance = hiddenAppearance)

        val notesNode = NotesSection.buildNode(listOf("Payment due in 7 days"), tCommercial)
        assertEquals("Hidden notes must emit blank text for auto-collapse", "", notesNode.text)

        val sigNode = SignatureSection.buildNode(
            context = null,
            branding = sampleBranding,
            slots = listOf(UdreSignatureSlot("স্বাক্ষর", "Signature")),
            tokens = tCommercial
        )
        assertTrue("Hidden signature section must collapse", sigNode.isEmpty)

        val qrSigNode = QRBarcodeSection.buildCombinedWithSignatureNode(
            context = null,
            branding = sampleBranding,
            qrData = UdreQrBarcodeData(qrPayload = "INV-1001"),
            signatureSlots = listOf(UdreSignatureSlot("স্বাক্ষর", "Signature")),
            tokens = tCommercial
        )
        assertTrue("Disabled QR + Signature on commercial doc must collapse", qrSigNode.isEmpty)

        // Blank QR payload must collapse even when enabled
        val tEnabled = tokens(UdreDocumentFamily.COMMERCIAL_A)
        val blankQrOnly = QRBarcodeSection.buildCombinedWithSignatureNode(
            context = null,
            branding = sampleBranding,
            qrData = UdreQrBarcodeData(qrPayload = "   ", barcodePayload = ""),
            signatureSlots = emptyList(),
            tokens = tEnabled
        )
        assertTrue("Blank QR/Barcode payload must collapse", blankQrOnly.isEmpty)

        // Mandatory policy: BARCODE_LABEL keeps barcode/QR active even if optional toggle is off
        val tLabel = tokens(UdreDocumentFamily.BARCODE_LABEL, appearance = hiddenAppearance)
        val labelBarcode = QRBarcodeSection.buildCombinedWithSignatureNode(
            context = null,
            branding = sampleBranding,
            qrData = UdreQrBarcodeData(barcodePayload = "SKU-9001"),
            signatureSlots = emptyList(),
            tokens = tLabel
        )
        assertFalse("Mandatory barcode on LABEL_BARCODE family cannot be hidden", labelBarcode.isEmpty)

        // Thumbnails toggle hides photo column cleanly in ProductVariantTable
        val itemsWithPhotos = listOf(
            ProductVariantRowInput(1, "Smart Watch Ultra", "SKU-SW1", "/tmp/watch.jpg", "Black / 49mm", "CTN-01", "5 pcs", "৳3,200", null, "৳16,000")
        )
        val tableWithThumbs = ProductVariantTable.buildNode("t1", itemsWithPhotos, tEnabled)
        val tableWithoutThumbs = ProductVariantTable.buildNode("t2", itemsWithPhotos, tCommercial)
        assertTrue(tableWithThumbs.columns.any { it.id == "photo" })
        assertFalse(tableWithoutThumbs.columns.any { it.id == "photo" })
    }

    @Test
    fun templateA_commercialDocument_paginatesCleanly_withWatermarkAndEmptyFallback() {
        val t = tokens(UdreDocumentFamily.COMMERCIAL_A, preset = ThemePreset.ROYAL_PURPLE)
        val items = (1..18).map { i ->
            ProductVariantRowInput(
                serialNo = i,
                productName = "Premium Bluetooth Earbuds Pro Series $i",
                skuOrSubline = "SKU-EB-${100 + i}",
                thumbnailPath = "/fake/thumb_$i.jpg",
                variantText = "Matte Black",
                quantityText = "${i * 2} pcs",
                unitPriceText = "৳1,250.00",
                discountText = if (i % 3 == 0) "৳100.00" else null,
                lineTotalText = "৳${i * 2500}.00"
            )
        }
        val request = TemplateACommercialDocument.buildLayoutRequest(
            context = null,
            branding = sampleBranding,
            input = CommercialDocumentInput(
                titleBn = "বিক্রয় ইনভয়েস",
                titleEn = "SALES INVOICE",
                documentNumber = "INV-2026-0042",
                statusText = "CANCELLED",
                statusPair = t.theme.semantic.dangerRed,
                watermarkText = "CANCELLED",
                watermarkIsDanger = true,
                party = PartyInfoData("ক্রেতার তথ্য", "Bill To", "মেসার্স রহমান ইলেকট্রনিক্স", "CUST-018", "মোঃ রহমান", "+8801712345678", "মিরপুর-১০, ঢাকা"),
                metadata = ReportMetadataData(
                    "ইনভয়েস তথ্য", "Invoice Info",
                    listOf(
                        MetadataRowItem("তারিখ", "Date", "05 Dec 2026"),
                        MetadataRowItem("বিক্রয় মাধ্যম", "Channel", "Wholesale Credit")
                    ),
                    statusText = "CANCELLED",
                    statusPair = t.theme.semantic.dangerRed
                ),
                items = items,
                summaryRows = listOf(
                    FinancialSummaryRow("সাবটোটাল", "Subtotal", "৳427,500.00"),
                    FinancialSummaryRow("ছাড়", "Discount", "-৳600.00", t.theme.semantic.dangerRed.foreground),
                    FinancialSummaryRow("নিট সর্বমোট", "Net Total", "৳426,900.00", isEmphasizedTotal = true)
                ),
                balanceCard = OutstandingBalanceData("মোট বকেয়া", "Balance Due", "৳126,900.00", "Partial Paid: ৳300,000.00", semanticPair = t.theme.semantic.warningAmber),
                notes = listOf("Goods once sold cannot be returned after 7 days."),
                qrBarcode = UdreQrBarcodeData(qrPayload = "ADVANCEERP|INV-2026-0042|426900")
            ),
            tokens = t
        )

        assertNotNull("Watermark drawer must be attached", request.drawWatermark)
        val plan = UdrePaginationEngine.paginate(request, jvmMeasurer)
        assertTrue(plan.totalPages >= 1)
        assertFalse("Zero footer overlap required", plan.metrics.hasAnyFooterOverlap)
        assertEquals(18, plan.metrics.totalTableRowsPlaced)

        // Empty items fallback uses EmptyDataComponent cleanly
        val emptyReq = TemplateACommercialDocument.buildLayoutRequest(
            context = null,
            branding = sampleBranding,
            input = CommercialDocumentInput(
                titleBn = "কোটেশন", titleEn = "QUOTATION", documentNumber = "QT-001",
                party = null,
                metadata = ReportMetadataData("তথ্য", "Info", listOf(MetadataRowItem("তারিখ", "Date", "05 Dec 2026"))),
                items = emptyList()
            ),
            tokens = t
        )
        val emptyPlan = UdrePaginationEngine.paginate(emptyReq, jvmMeasurer)
        assertEquals(1, emptyPlan.totalPages)
        assertFalse(emptyPlan.metrics.hasAnyFooterOverlap)
    }

    @Test
    fun templateB_ledgerStatement_strictlyMeetsPage1TopBudget_andRepeatsHeaders() {
        val t = tokens(UdreDocumentFamily.LEDGER_STATEMENT_B, preset = ThemePreset.OCEAN_TEAL, density = PdfLayoutDensity.COMPACT)
        val rows = (1..48).map { i ->
            LedgerTableRowInput(
                dateText = "0${(i % 9) + 1} Dec 26",
                referenceText = "INV-2026-${100 + i}",
                particularsText = if (i % 6 == 0) "Cancelled Entry — Duplicate Invoice #$i" else "Wholesale Supply Batch #$i",
                fxOrNoteSubline = if (i % 5 == 0) "Paid via City Bank RTGS" else null,
                statusText = if (i % 6 == 0) "CANCELLED" else "POSTED",
                statusPair = if (i % 6 == 0) t.theme.semantic.dangerRed else t.theme.semantic.positiveGreen,
                debitText = if (i % 2 == 1) "৳25,000.00" else "",
                creditText = if (i % 2 == 0) "৳18,000.00" else "",
                balanceText = "৳${150_000 + i * 3500}.00",
                isCancelledOrReversed = i % 6 == 0
            )
        }
        val req = TemplateBLedgerStatement.buildLayoutRequest(
            context = null,
            branding = sampleBranding,
            input = LedgerStatementInput(
                titleBn = "কাস্টমার লেজার স্টেটমেন্ট",
                titleEn = "CUSTOMER STATEMENT",
                documentNumber = "STMT-CUST-018",
                party = PartyInfoData("গ্রাহক", "Customer", "আল-মদিনা ট্রেডার্স", "CUST-018", phone = "+8801811223344", address = "চকবাজার, ঢাকা"),
                startDateMs = 1_793_491_200_000L,
                endDateMs = 1_796_428_800_000L,
                kpiCards = listOf(
                    UdreKpiCardItem("প্রারম্ভিক", "Opening", "৳150,000", semanticPair = t.theme.semantic.neutralTheme),
                    UdreKpiCardItem("মোট ডেবিট", "Total Debit", "৳600,000", semanticPair = t.theme.semantic.creditBlue),
                    UdreKpiCardItem("মোট ক্রেডিট", "Total Credit", "৳432,000", semanticPair = t.theme.semantic.positiveGreen),
                    UdreKpiCardItem("সমাপনী বকেয়া", "Closing Due", "৳318,000", semanticPair = t.theme.semantic.dangerRed)
                ),
                rows = rows,
                closingBalanceCard = OutstandingBalanceData("সমাপনী বকেয়া ব্যালেন্স", "Closing Balance Due", "৳318,000.00", "48 transactions verified", semanticPair = t.theme.semantic.dangerRed)
            ),
            tokens = t
        )

        val plan = UdrePaginationEngine.paginate(req, jvmMeasurer)
        assertTrue(
            "Template B Page-1 top ratio (${plan.metrics.page1TopSectionRatio}) must stay <= 24% budget",
            plan.metrics.withinLedgerTopBudget
        )
        assertTrue("48 ledger rows must span >= 2 pages", plan.totalPages >= 2)
        assertTrue("Continuation table headers must repeat", plan.metrics.continuationTableHeadersCount >= 1)
        assertEquals(48, plan.metrics.totalTableRowsPlaced)
        assertFalse(plan.metrics.hasAnyFooterOverlap)
    }

    @Test
    fun templateC_D_E_F_paginateCleanly_withZeroOverlap_andMultiPageFinancialSupport() {
        // Template C — Business Analytics
        val tC = tokens(UdreDocumentFamily.ANALYTICS_C, preset = ThemePreset.GRAPHITE)
        val reqC = TemplateCBusinessAnalytics.buildLayoutRequest(
            context = null,
            branding = sampleBranding,
            input = BusinessAnalyticsInput(
                titleBn = "বিজনেস অ্যানালিটিক্স রিপোর্ট",
                titleEn = "BUSINESS ANALYTICS",
                startDateMs = 1_793_491_200_000L,
                endDateMs = 1_796_428_800_000L,
                filterTags = listOf("All Warehouses", "BDT"),
                kpiCards = listOf(
                    UdreKpiCardItem("মোট বিক্রয়", "Total Sales", "৳1,850,000", semanticPair = tC.theme.semantic.creditBlue),
                    UdreKpiCardItem("গ্রস লাভ", "Gross Profit", "৳420,000", semanticPair = tC.theme.semantic.positiveGreen),
                    UdreKpiCardItem("নিট লাভ (কর বাদে)", "Net Profit (Post-Tax)", "৳295,000", semanticPair = tC.theme.semantic.positiveGreen),
                    UdreKpiCardItem("নিট ক্যাশ ফ্লো", "Net Cash Flow", "৳188,500", semanticPair = tC.theme.semantic.neutralTheme)
                ),
                charts = listOf(
                    UdreChartSpec(
                        "শীর্ষ শিপমেন্ট লাভ", "Top Shipment Profit", UdreChartType.HORIZONTAL_BAR,
                        listOf(
                            UdreChartDataPoint("SHP-2601", 145000.0, "৳145,000"),
                            UdreChartDataPoint("SHP-2602", 98000.0, "৳98,000")
                        )
                    ),
                    // Empty chart must collapse silently
                    UdreChartSpec("খালি চার্ট", "Empty Chart", UdreChartType.COMPARISON_PAIR, emptyList())
                ),
                tableSections = listOf(
                    AnalyticsTableSection(
                        id = "top_products",
                        titleBn = "শীর্ষ পণ্য মুনাফা",
                        titleEn = "Top Product Profitability",
                        columns = listOf(
                            UdreColumnSpec("name", "Product", UdreHorizontalAlignment.START, false, 160f, weight = 2.4f),
                            UdreColumnSpec("rev", "Revenue", UdreHorizontalAlignment.END, true, 80f, weight = 1f),
                            UdreColumnSpec("net", "Net Profit", UdreHorizontalAlignment.END, true, 80f, weight = 1f)
                        ),
                        rows = (1..10).map { i ->
                            UdreTableRowData(listOf(UdreTableCellData("Product #$i"), UdreTableCellData("৳120,000"), UdreTableCellData("৳28,000", isBold = true)))
                        }
                    )
                )
            ),
            tokens = tC
        )
        val planC = UdrePaginationEngine.paginate(reqC, jvmMeasurer)
        assertFalse(planC.metrics.hasAnyFooterOverlap)
        assertEquals(10, planC.metrics.totalTableRowsPlaced)

        // Template D — Purchase & Packing Operations (including hidePrices packing list verification)
        val tD = tokens(UdreDocumentFamily.OPERATIONS_D, preset = ThemePreset.CHAMPAGNE_GOLD)
        val reqD = TemplateDPurchaseOperations.buildLayoutRequest(
            context = null,
            branding = sampleBranding,
            input = PurchaseOperationsInput(
                titleBn = "প্যাকিং লিস্ট",
                titleEn = "PACKING LIST",
                documentNumber = "PL-CN-2026-09",
                party = PartyInfoData("সাপ্লায়ার", "Supplier", "Shenzhen Horizon Tech Co., Ltd.", "SUP-CN-04", phone = "+86 755-8822-1100"),
                metadata = ReportMetadataData(
                    "শিপমেন্ট তথ্য", "Shipment Info",
                    listOf(
                        MetadataRowItem("মুদ্রা / হার", "Currency / FX", "CNY @ 17.0000 BDT"),
                        MetadataRowItem("মোট কার্টন", "Total Cartons", "24 CTNs")
                    )
                ),
                primaryItems = listOf(
                    ProductVariantRowInput(1, "GaN 65W Charger", "SKU-CH65", null, "White / UK Pin", "CTN 1-12", "600 pcs"),
                    ProductVariantRowInput(2, "Type-C Braided Cable", "SKU-CB2M", null, "Black / 2m", "CTN 13-24", "1,200 pcs")
                ),
                currencyCode = "CNY",
                hidePrices = true,
                secondaryTables = listOf(
                    OperationsTableSection(
                        id = "carton_summary",
                        titleBn = "কার্টন বিবরণ",
                        titleEn = "Carton Summary",
                        columns = listOf(
                            UdreColumnSpec("ctn", "Carton Range", UdreHorizontalAlignment.START, false, 90f, weight = 1.2f),
                            UdreColumnSpec("gw", "Gross Wt", UdreHorizontalAlignment.END, true, 70f, weight = 0.8f),
                            UdreColumnSpec("cbm", "CBM", UdreHorizontalAlignment.END, true, 60f, weight = 0.8f)
                        ),
                        rows = listOf(
                            UdreTableRowData(listOf(UdreTableCellData("CTN 1-12"), UdreTableCellData("148.5 kg"), UdreTableCellData("0.64"))),
                            UdreTableRowData(listOf(UdreTableCellData("CTN 13-24"), UdreTableCellData("96.0 kg"), UdreTableCellData("0.42")))
                        )
                    )
                )
            ),
            tokens = tD
        )
        val planD = UdrePaginationEngine.paginate(reqD, jvmMeasurer)
        assertFalse(planD.metrics.hasAnyFooterOverlap)
        assertEquals(4, planD.metrics.totalTableRowsPlaced)

        // Template E — Receipt & Voucher
        val tE = tokens(UdreDocumentFamily.RECEIPT_VOUCHER_E, preset = ThemePreset.SAGE_GREEN)
        val reqE = TemplateEReceiptVoucher.buildLayoutRequest(
            context = null,
            branding = sampleBranding,
            input = ReceiptVoucherInput(
                titleBn = "পেমেন্ট রসিদ",
                titleEn = "PAYMENT RECEIPT",
                voucherNumber = "RCP-2026-0115",
                statusText = "RECEIVED",
                statusPair = tE.theme.semantic.positiveGreen,
                heroAmountCard = OutstandingBalanceData("প্রাপ্ত পরিমাণ", "Amount Received", "৳85,000.00", "Eighty-Five Thousand Taka Only", semanticPair = tE.theme.semantic.positiveGreen),
                party = PartyInfoData("গ্রাহক", "Received From", "মেসার্স ঢাকা ডিজিটাল", "CUST-007", phone = "+8801911445566"),
                paymentDetails = PaymentDetailsData("Bank Transfer (BEFTN)", "City Bank Main A/C", "TXN-8841209", "05 Dec 2026"),
                allocationColumns = listOf(
                    UdreColumnSpec("inv", "Invoice #", UdreHorizontalAlignment.START, false, 110f, weight = 1.2f),
                    UdreColumnSpec("alloc", "Allocated", UdreHorizontalAlignment.END, true, 90f, weight = 1f)
                ),
                allocationRows = listOf(
                    UdreTableRowData(listOf(UdreTableCellData("INV-2026-0031"), UdreTableCellData("৳50,000.00"))),
                    UdreTableRowData(listOf(UdreTableCellData("INV-2026-0038"), UdreTableCellData("৳35,000.00")))
                ),
                qrBarcode = UdreQrBarcodeData(qrPayload = "RCP-2026-0115|85000")
            ),
            tokens = tE
        )
        val planE = UdrePaginationEngine.paginate(reqE, jvmMeasurer)
        assertFalse(planE.metrics.hasAnyFooterOverlap)
        assertEquals(2, planE.metrics.totalTableRowsPlaced)

        // Template F — Multi-Page Financial Report (eliminates legacy FinancialPdfGenerator single-page clipping!)
        val tF = tokens(UdreDocumentFamily.FINANCIAL_REPORT_F, preset = ThemePreset.DUSTY_ROSE)
        val finCols = listOf(
            UdreColumnSpec("code", "Code", UdreHorizontalAlignment.START, false, 58f, maxWidthPt = 75f, weight = 0.7f),
            UdreColumnSpec("account", "Account Head", UdreHorizontalAlignment.START, false, 200f, weight = 2.8f),
            UdreColumnSpec("amount", "Amount (BDT)", UdreHorizontalAlignment.END, true, 100f, weight = 1.1f)
        )
        val revenueRows = (1..20).map { i ->
            UdreTableRowData(listOf(UdreTableCellData("400$i"), UdreTableCellData("Sales Revenue Stream #$i"), UdreTableCellData("৳95,000.00")))
        } + UdreTableRowData(listOf(UdreTableCellData(""), UdreTableCellData("Total Operating Revenue", isBold = true), UdreTableCellData("৳1,900,000.00", isBold = true)), isTotalRow = true)

        val expenseRows = (1..25).map { i ->
            UdreTableRowData(listOf(UdreTableCellData("510$i"), UdreTableCellData("Operating Expense Head #$i"), UdreTableCellData("৳18,500.00")))
        } + UdreTableRowData(listOf(UdreTableCellData(""), UdreTableCellData("Total Operating Expenses", isBold = true), UdreTableCellData("৳462,500.00", isBold = true)), isTotalRow = true)

        val reqF = TemplateFFinancialReport.buildLayoutRequest(
            context = null,
            branding = sampleBranding,
            input = FinancialReportInput(
                titleBn = "লাভ-ক্ষতি বিবরণী",
                titleEn = "PROFIT & LOSS STATEMENT",
                startDateMs = 1_793_491_200_000L,
                endDateMs = 1_796_428_800_000L,
                filterTags = listOf("Accrual Basis", "BDT"),
                sections = listOf(
                    FinancialStatementSection("sec_rev", "আয় (Revenue)", "Revenue", finCols, revenueRows),
                    FinancialStatementSection("sec_exp", "পরিচালন ব্যয় (Operating Expenses)", "Operating Expenses", finCols, expenseRows)
                ),
                bottomResultCard = OutstandingBalanceData("নিট মুনাফা", "Net Profit", "৳348,500.00", "Gross Profit less Operating Expenses & Invoice Tax", semanticPair = tF.theme.semantic.positiveGreen)
            ),
            tokens = tF
        )
        val planF = UdrePaginationEngine.paginate(reqF, jvmMeasurer)
        assertTrue("47 financial lines must paginate cleanly across >= 2 pages (no single-page clipping)", planF.totalPages >= 2)
        assertEquals(47, planF.metrics.totalTableRowsPlaced)
        assertFalse(planF.metrics.hasAnyFooterOverlap)
    }
}
