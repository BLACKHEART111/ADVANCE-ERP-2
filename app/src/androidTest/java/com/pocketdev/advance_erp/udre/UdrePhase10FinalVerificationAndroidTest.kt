package com.pocketdev.advance_erp.udre

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketdev.advance_erp.core.communication.CommunicationModule
import com.pocketdev.advance_erp.core.communication.pdf.BrandedCommunicationPdfGenerator
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.pdf.CentralizedPdfEngine
import com.pocketdev.advance_erp.core.pdf.CentralizedPdfReportRegistry
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.PdfPreviewCacheValidator
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentDeliveryHelper
import com.pocketdev.advance_erp.core.security.UserRole
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.ControlCenterPdfGenerator
import com.pocketdev.advance_erp.core.util.FinancialPdfGenerator
import com.pocketdev.advance_erp.core.util.ImportPdfGenerator
import com.pocketdev.advance_erp.core.util.ImportVaultPdfGenerator
import com.pocketdev.advance_erp.core.util.InventoryPdfGenerator
import com.pocketdev.advance_erp.core.util.InvoicePdfGenerator
import com.pocketdev.advance_erp.core.util.LabelPrintingEngine
import com.pocketdev.advance_erp.core.util.LabelSheetFormat
import com.pocketdev.advance_erp.core.util.LedgerStatementExporter
import com.pocketdev.advance_erp.core.util.VaultExportScope
import com.pocketdev.advance_erp.data.entity.InvoiceStatus
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * UDRE Phase 10 Final Headless Verification Suite (split into 5 fast <3s invocations
 * to stay comfortably within ColorOS HANS background execution quotas per `am instrument` call):
 * - t01: Financial baseline parity + 14 Communication PDFs + After PNGs #01, #02
 * - t02: LedgerStatement (2) + ControlCenter (2) + Financial (2) + ImportVault (5) + Thermal (1) + PNGs #03..06, #09, #10
 * - t03: ImportPdf (12) + InventoryPdf (3) + LabelPrinting (3) + PNGs #07, #08
 * - t04: CentralizedPdfReportRegistry (46) + merges all 90 verified entries into `phase10_90pdf_manifest.json`
 * - t05: 6-Theme x 3-Lang x Dark Mode (#FFFFFF paper) Matrix + 1/1,050-row stress + FileProvider & Cache cleanup
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class UdrePhase10FinalVerificationAndroidTest {

    private fun requireQaContext(): Context {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            "Phase 10 final verification MUST run strictly in isolated communicationqa",
            "com.pocketdev.advance_erp2.communicationqa",
            context.packageName
        )
        return context
    }

    private fun outRoot(context: Context): File =
        File(context.cacheDir, "udre_phase10_final").apply { mkdirs() }

    private fun renderDir(context: Context): File =
        File(outRoot(context), "renders").apply { mkdirs() }

    private fun commOutDir(context: Context): File =
        File(outRoot(context), "raw_comm_pdfs").apply { mkdirs() }

    private fun assertValidPdfAndRender(
        renderDir: File,
        pdfFile: File,
        targetWidthPx: Int = 900,
        pngName: String? = null,
        secondPagePngName: String? = null,
        assertDarkWhitePaper: Boolean = false
    ): Triple<Int, Int, Int> {
        assertTrue("Missing or tiny PDF: ${pdfFile.absolutePath}", pdfFile.exists() && pdfFile.length() > 500L)
        assertFalse("Sanitized Bangla filename must not become underscores: ${pdfFile.name}", pdfFile.name.startsWith("____"))
        assertFalse("Duplicate .pdf.pdf suffix forbidden: ${pdfFile.name}", pdfFile.name.endsWith(".pdf.pdf"))

        val header = ByteArray(5)
        FileInputStream(pdfFile).use { it.read(header) }
        assertEquals("Invalid PDF header in ${pdfFile.name}", "%PDF-", String(header, Charsets.US_ASCII))

        var pageCount = 0
        var wPt = 0
        var hPt = 0
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { r ->
                pageCount = r.pageCount
                assertTrue("PDF ${pdfFile.name} must have >= 1 page", pageCount >= 1)
                r.openPage(0).use { p ->
                    wPt = p.width
                    hPt = p.height
                }
            }
        }

        if (pngName != null || assertDarkWhitePaper) {
            val rendered = UdreDocumentDeliveryHelper.renderPreviewPage(pdfFile, pageIndex = 0, targetWidthPx = targetWidthPx)
            assertNotNull("Failed to render page 1 for ${pdfFile.name}", rendered)
            val bmp = rendered!!.bitmap
            assertNonBlankBitmap(pdfFile.name, 1, bmp)
            if (assertDarkWhitePaper) {
                val marginPixel = bmp.getPixel(bmp.width - 8, bmp.height / 2)
                assertEquals(
                    "Dark Mode PDF must keep crisp white paper (#FFFFFF), got #${Integer.toHexString(marginPixel)}",
                    Color.WHITE,
                    marginPixel
                )
            }
            if (pngName != null) {
                FileOutputStream(File(renderDir, pngName)).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
            }
            if (!bmp.isRecycled) bmp.recycle()
        }

        if (secondPagePngName != null) {
            assertTrue("Expected >= 2 pages for $secondPagePngName in ${pdfFile.name}, got $pageCount", pageCount >= 2)
            val rendered2 = UdreDocumentDeliveryHelper.renderPreviewPage(pdfFile, pageIndex = 1, targetWidthPx = targetWidthPx)
            assertNotNull("Failed to render page 2 for ${pdfFile.name}", rendered2)
            assertNonBlankBitmap(pdfFile.name, 2, rendered2!!.bitmap)
            FileOutputStream(File(renderDir, secondPagePngName)).use { rendered2.bitmap.compress(Bitmap.CompressFormat.PNG, 90, it) }
            if (!rendered2.bitmap.isRecycled) rendered2.bitmap.recycle()
        }

        return Triple(pageCount, wPt, hPt)
    }

    private fun makeEntry(
        index: Int,
        id: String,
        templateTarget: String,
        pdfFile: File,
        pageInfo: Triple<Int, Int, Int>
    ): JSONObject = JSONObject().apply {
        put("index", index)
        put("id", id)
        put("templateTarget", templateTarget)
        put("pdfFileName", pdfFile.name)
        put("pdfBytes", pdfFile.length())
        put("pageCount", pageInfo.first)
        put("pageWidthPt", pageInfo.second)
        put("pageHeightPt", pageInfo.third)
    }

    @Test
    fun t01_financialParity_and14CommunicationPdfs() {
        val context = requireQaContext()
        val root = File(context.cacheDir, "udre_phase10_final").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val rDir = File(root, "renders").apply { mkdirs() }
        val commDir = File(root, "raw_comm_pdfs").apply { mkdirs() }
        val d = UdreAuditCanonicalDataset.build(context)

        // Enforce 1:1 Financial Integrity Baseline Parity (incl. taxMinor Gross vs Net Profit rule)
        val inv1 = d.invoices[0]
        assertEquals(6_500_000L, inv1.subtotalMinor)
        assertEquals(200_000L, inv1.discountMinor)
        assertEquals(150_000L, inv1.taxMinor)
        assertEquals(6_450_000L, inv1.totalAmountMinor)
        assertEquals(2_500_000L, inv1.paidAmountMinor)
        assertEquals(3_950_000L, inv1.dueAmountMinor)
        assertEquals(11_050_000L, d.salesReportSummary.totalNetSalesMinor)
        assertEquals(6_510_000L, d.salesReportSummary.totalCogsMinor)
        assertEquals(4_540_000L, d.salesReportSummary.totalGrossProfitMinor)
        assertEquals(4_540_000L, d.controlCenterSummary.grossProfitMinor)
        assertEquals(2_440_000L, d.controlCenterSummary.netProfitMinor)
        assertEquals(7_500_000L, d.controlCenterSummary.totalReceivedMinor)
        assertEquals(24_900_000L, d.controlCenterSummary.totalPaidMinor)
        assertEquals(1_950_000L, d.controlCenterSummary.totalExpensesMinor)
        assertEquals(1_500_000L, d.poCny.totalAmountMinor)
        assertEquals(25_500_000L, d.poCny.totalBdtAmountMinor)
        assertEquals(120_000L, d.poUsd.totalAmountMinor)
        assertEquals(14_400_000L, d.poUsd.totalBdtAmountMinor)
        assertEquals(33_610_000L, d.valuationBreakdown.sellableValuationMinor)
        assertEquals(240_000L, d.valuationBreakdown.damagedValuationMinor)
        assertEquals(33_850_000L, d.valuationBreakdown.totalValuationMinor)
        assertEquals(0L, d.reconciliation.valuationDiscrepancyMinor)
        assertEquals(2_390_000L, d.profitAndLoss.netProfitMinor)
        assertEquals(70_000_000L, d.balanceSheet.totalAssetsMinor)
        assertEquals(16_000_000L, d.balanceSheet.totalLiabilitiesMinor)
        assertEquals(54_000_000L, d.balanceSheet.totalEquityMinor)

        val entries = JSONArray()
        val commTargets = mapOf(
            CommunicationModule.INVOICE to "Template A",
            CommunicationModule.QUOTATION to "Template A",
            CommunicationModule.SALES_ORDER to "Template A",
            CommunicationModule.DELIVERY to "Template A",
            CommunicationModule.RETURN to "Template A",
            CommunicationModule.EXCHANGE to "Template A",
            CommunicationModule.LEDGER to "Template B",
            CommunicationModule.STATEMENT to "Template B",
            CommunicationModule.SUPPLIER_STATEMENT to "Template B",
            CommunicationModule.REMINDER to "Template B",
            CommunicationModule.PAYMENT to "Template E",
            CommunicationModule.SUPPLIER_PAYMENT to "Template E",
            CommunicationModule.PURCHASE_ORDER to "Template D",
            CommunicationModule.PACKING to "Template D"
        )

        ActivePdfDesignState.withOverrides(
            themePreset = ThemePreset.ROYAL_PURPLE,
            appearanceMode = AppearanceMode.LIGHT,
            appLanguage = AppLanguage.BANGLA,
            appearance = PdfAppearancePreferences.DEFAULT
        ) {
            CommunicationModule.entries.forEachIndexed { i, mod ->
                val outFile = File(commDir, "comm_${mod.name.lowercase()}.pdf")
                BrandedCommunicationPdfGenerator.generate(
                    context = context,
                    document = d.communicationDocuments.getValue(mod),
                    settings = d.communicationSettings,
                    language = "bn",
                    outputFile = outFile,
                    themePreset = ThemePreset.ROYAL_PURPLE
                )
                val png = when (mod) {
                    CommunicationModule.INVOICE -> "01_after_comm_invoice_p1.png"
                    CommunicationModule.STATEMENT -> "02_after_comm_statement_p1.png"
                    else -> null
                }
                val info = assertValidPdfAndRender(rDir, outFile, pngName = png)
                entries.put(makeEntry(i + 1, "comm_${mod.name.lowercase()}", commTargets.getValue(mod), outFile, info))
            }
        }
        assertEquals(14, entries.length())
        File(root, "part_01.json").writeText(entries.toString(2), Charsets.UTF_8)
    }

    @Test
    fun t02_ledgerControlFinancialVaultThermal12Pdfs() {
        val context = requireQaContext()
        val root = outRoot(context)
        val rDir = renderDir(context)
        val d = UdreAuditCanonicalDataset.build(context)
        val preset = ThemePreset.ROYAL_PURPLE
        val entries = JSONArray()

        ActivePdfDesignState.withOverrides(
            themePreset = preset,
            appearanceMode = AppearanceMode.LIGHT,
            appLanguage = AppLanguage.BANGLA,
            appearance = PdfAppearancePreferences.DEFAULT
        ) {
            fun add(idx: Int, id: String, tpl: String, file: File, png: String? = null, png2: String? = null, w: Int = 900) {
                val info = assertValidPdfAndRender(rDir, file, targetWidthPx = w, pngName = png, secondPagePngName = png2)
                entries.put(makeEntry(idx, id, tpl, file, info))
            }

            add(15, "cc_party_statement_customer", "Template B",
                LedgerStatementExporter.pdf(context, d.customerStatementReport, d.businessProfile, bn = true, themePreset = preset),
                png = "03_after_cc_party_statement_customer_p1.png")
            add(16, "cc_party_statement_supplier", "Template B",
                LedgerStatementExporter.pdf(context, d.supplierStatementReport, d.businessProfile, bn = true, themePreset = preset))
            add(17, "cc_master_ledger_report", "Template B",
                ControlCenterPdfGenerator.generateReportPdf(context, "ব্যবসা নিয়ন্ত্রণ কেন্দ্র সার্বিক রিপোর্ট", d.controlCenterFilter, d.controlCenterSummary, d.controlCenterTransactions, d.businessProfile, canViewProfit = true, isBangla = true, themePreset = preset))
            add(18, "cc_custom_modular_report", "Template B / F",
                ControlCenterPdfGenerator.generateCustomModularReportPdf(context, d.customReportConfig, d.controlCenterFilter, d.controlCenterSummary, d.controlCenterTransactions, d.customers, d.suppliers, d.products, d.businessProfile, canViewProfit = true, isBangla = true, themePreset = preset),
                png = "04_after_cc_custom_modular_report_p1.png")
            add(19, "fin_profit_and_loss", "Template F",
                FinancialPdfGenerator.generateProfitAndLossPdf(context, d.profitAndLoss, d.businessProfile, isBangla = true, themePreset = preset))
            add(20, "fin_balance_sheet", "Template F",
                FinancialPdfGenerator.generateBalanceSheetPdf(context, d.balanceSheet, d.businessProfile, isBangla = false, themePreset = preset),
                png = "05_after_fin_balance_sheet_p1.png", png2 = "06_after_fin_balance_sheet_p2.png")

            VaultExportScope.entries.forEachIndexed { idx, scope ->
                val pkg = d.vaultPackages.getValue(scope)
                add(36 + idx, "vault_${scope.name.lowercase()}", "Template C",
                    ImportVaultPdfGenerator.generatePdfFile(context, pkg, UserRole.OWNER_ADMIN),
                    png = if (scope == VaultExportScope.PORTFOLIO) "09_after_vault_portfolio_p1.png" else null)
            }

            add(41, "pos_thermal_receipt_80mm", "Thermal 80mm",
                InvoicePdfGenerator.generateThermalReceiptPdf(context, d.invoices[0], d.invoiceItems, d.businessProfile, 25_000_00L, 0L, isBangla = true, is80mm = true),
                png = "10_after_pos_thermal_receipt_80mm_p1.png", w = 520)
        }
        assertEquals(12, entries.length())
        File(root, "part_02.json").writeText(entries.toString(2), Charsets.UTF_8)
    }

    @Test
    fun t03_importInventoryLabels18Pdfs() {
        val context = requireQaContext()
        val root = outRoot(context)
        val rDir = renderDir(context)
        val d = UdreAuditCanonicalDataset.build(context)
        val preset = ThemePreset.ROYAL_PURPLE
        val entries = JSONArray()

        ActivePdfDesignState.withOverrides(
            themePreset = preset,
            appearanceMode = AppearanceMode.LIGHT,
            appLanguage = AppLanguage.BANGLA,
            appearance = PdfAppearancePreferences.DEFAULT
        ) {
            fun add(idx: Int, id: String, tpl: String, file: File, png: String? = null, w: Int = 900) {
                val info = assertValidPdfAndRender(rDir, file, targetWidthPx = w, pngName = png)
                entries.put(makeEntry(idx, id, tpl, file, info))
            }

            add(21, "imp_company_internal_po", "Template D", ImportPdfGenerator.generateCompanyInternalOrderPdf(context, d.poCny, d.poCnyItems, d.productsMap, d.suppliers[0], d.businessProfile, isBangla = true, themePreset = preset))
            add(22, "imp_supplier_commercial_po", "Template D", ImportPdfGenerator.generateSupplierCommercialOrderPdf(context, d.poCny, d.poCnyItems, d.productsMap, d.suppliers[0], d.businessProfile, d.variantsMap, d.itemImagePaths, d.cartons, themePreset = preset), png = "07_after_imp_supplier_commercial_po_p1.png")
            add(23, "imp_forwarder_packing_list", "Template D", ImportPdfGenerator.generateFreightForwarderPackingListPdf(context, d.poCny, d.poCnyItems, d.productsMap, d.suppliers[0], d.businessProfile, d.variantsMap, d.itemImagePaths, d.cartons, themePreset = preset))
            add(24, "imp_purchase_order_alias", "Template D", ImportPdfGenerator.generatePurchaseOrderPdf(context, d.poUsd, d.poUsdItems, d.productsMap, d.suppliers[1], d.businessProfile, isBangla = false, themePreset = preset))
            add(25, "imp_supplier_payment_voucher", "Template E", ImportPdfGenerator.generateSupplierPaymentReceiptPdf(context, d.supplierPayment, d.poCny, d.suppliers[0], d.businessProfile, isBangla = true, themePreset = preset))
            add(26, "imp_shipment_packing_list", "Template D", ImportPdfGenerator.generatePackingListPdf(context, d.shipment, d.cartons, d.productsMap, d.suppliers[0], d.businessProfile, isBangla = true, themePreset = preset))
            add(27, "imp_landed_cost_report", "Template D", ImportPdfGenerator.generateLandedCostReportPdf(context, d.shipment, d.landedSnapshots, d.importCosts, d.businessProfile, isBangla = true, themePreset = preset))
            add(28, "imp_warehouse_receiving", "Template D", ImportPdfGenerator.generateWarehouseReceivingReportPdf(context, d.warehouseReceipt, d.warehouseReceiptItems, d.productsMap, d.businessProfile, isBangla = true, themePreset = preset))
            add(29, "imp_cost_variance", "Template D", ImportPdfGenerator.generateCostVarianceReportPdf(context, d.shipment, 3_500_00L, 37_700_00L, 41_200_00L, "Port demurrage adjustment", d.businessProfile, themePreset = preset))
            add(30, "imp_damage_loss", "Template D", ImportPdfGenerator.generateDamageLossReportPdf(context, d.warehouseReceipt, d.shipment, d.warehouseReceiptItems, d.productsMap, d.businessProfile, themePreset = preset))
            add(31, "imp_inventory_cost_layers", "Template D", ImportPdfGenerator.generateInventoryCostLayerReportPdf(context, d.costLayers, d.productsMap, d.businessProfile, themePreset = preset))
            add(32, "imp_cbm_volume_report", "Template D", ImportPdfGenerator.generateCbmReportPdf(context, d.shipment, d.cartons, d.productsMap, d.businessProfile, themePreset = preset))

            add(33, "inv_valuation_report", "Template D", InventoryPdfGenerator.generateValuationPdf(context, d.businessProfile, d.valuationBreakdown, AppLanguage.BANGLA, CurrencyCode.BDT, themePreset = preset), png = "08_after_inv_valuation_report_p1.png")
            add(34, "inv_movement_ledger", "Template D", InventoryPdfGenerator.generateMovementLedgerPdf(context, d.businessProfile, d.stockMovementDetails, AppLanguage.BANGLA, CurrencyCode.BDT, themePreset = preset))
            add(35, "inv_reconciliation_audit", "Template D", InventoryPdfGenerator.generateReconciliationPdf(context, d.businessProfile, d.reconciliation, d.reconciliationItems, AppLanguage.BANGLA, CurrencyCode.BDT, themePreset = preset))

            add(42, "lbl_thermal_roll_50x30", "Label Thermal 50x30mm", LabelPrintingEngine.generateThermalRollPdf(context, d.labelData, count = 2, themePreset = preset), w = 420)
            add(43, "lbl_a4_sticker_sheet", "Label A4 Sheet", LabelPrintingEngine.generateA4StickerSheetPdf(context, d.labelData, LabelSheetFormat.A4_24_LABELS, totalLabelsToPrint = 6, themePreset = preset))
            add(44, "lbl_po_carton_labels", "Label Carton A4", LabelPrintingEngine.generatePoCartonLabelsPdf(context, d.validatedSupplierPoExport, themePreset = preset))
        }
        assertEquals(18, entries.length())
        File(root, "part_03.json").writeText(entries.toString(2), Charsets.UTF_8)
    }

    @Test
    fun t04_registry46Pdfs_andMerge90PdfManifest() {
        val context = requireQaContext()
        val root = outRoot(context)
        val rDir = renderDir(context)
        val d = UdreAuditCanonicalDataset.build(context)
        val preset = ThemePreset.ROYAL_PURPLE
        val t0 = UdreAuditCanonicalDataset.BASE_TIME_MS - 30L * 86_400_000L
        val t1 = UdreAuditCanonicalDataset.BASE_TIME_MS
        val inv1 = d.invoices[0]
        val activeInvoices = d.invoices.filter { it.status != InvoiceStatus.CANCELLED.name }
        val entries = JSONArray()

        ActivePdfDesignState.withOverrides(
            themePreset = preset,
            appearanceMode = AppearanceMode.LIGHT,
            appLanguage = AppLanguage.BANGLA,
            appearance = PdfAppearancePreferences.DEFAULT
        ) {
            val registryReports = listOf(
                ("reg_01_sales_invoice" to "Template A") to CentralizedPdfReportRegistry.buildSalesInvoiceReport(inv1, d.invoiceItems, isBangla = true),
                ("reg_02_sales_summary" to "Template C") to CentralizedPdfReportRegistry.buildSalesSummaryReport(d.salesReportSummary, activeInvoices, t0, t1, isBangla = true),
                ("reg_03_customer_wise_sales" to "Template C") to CentralizedPdfReportRegistry.buildCustomerWiseSalesReport(d.customerWiseSales, t0, t1, isBangla = true),
                ("reg_04_product_wise_sales" to "Template C") to CentralizedPdfReportRegistry.buildProductWiseSalesReport(d.productWiseSales, t0, t1, isBangla = true),
                ("reg_05_sales_due" to "Template B") to CentralizedPdfReportRegistry.buildSalesDueReport(d.customers, isBangla = true),
                ("reg_06_customer_ledger" to "Template B") to CentralizedPdfReportRegistry.buildCustomerLedgerReport(d.customers[0], d.customerLedgerEntries, isBangla = true),
                ("reg_07_sales_return" to "Template A") to CentralizedPdfReportRegistry.buildSalesReturnReport(d.salesReturns, isBangla = true),
                ("reg_08_po_doc" to "Template D") to CentralizedPdfReportRegistry.buildPurchaseOrderDocReport(d.poCny, d.poCnyItems, d.suppliers[0], isBangla = true),
                ("reg_09_purchase_summary" to "Template D") to CentralizedPdfReportRegistry.buildPurchaseSummaryReport(d.purchaseOrders, t0, t1, isBangla = true),
                ("reg_10_supplier_wise_purchase" to "Template D") to CentralizedPdfReportRegistry.buildSupplierWisePurchaseReport(d.suppliers, d.purchaseOrders, isBangla = true),
                ("reg_11_landed_cost_sheet" to "Template D") to CentralizedPdfReportRegistry.buildLandedCostSheetReport(d.shipment, d.costLayers, isBangla = true),
                ("reg_12_import_profitability" to "Template C") to CentralizedPdfReportRegistry.buildImportProfitabilityReport(listOf(d.shipment), isBangla = true),
                ("reg_13_supplier_ledger" to "Template B") to CentralizedPdfReportRegistry.buildSupplierLedgerReport(d.suppliers[0], listOf(d.poCny), isBangla = true),
                ("reg_14_stock_summary_all" to "Template D") to CentralizedPdfReportRegistry.buildStockSummaryAllReport(d.stockOverviews, isBangla = true),
                ("reg_15_warehouse_stock" to "Template D") to CentralizedPdfReportRegistry.buildWarehouseWiseStockReport("Tejgaon Central Warehouse", d.stockOverviews, isBangla = true),
                ("reg_16_product_stock_card" to "Template D") to CentralizedPdfReportRegistry.buildProductStockCardReport(d.products[0].nameEn, d.products[0].baseSku, d.stockMovements, isBangla = true),
                ("reg_17_low_stock_alert" to "Template D") to CentralizedPdfReportRegistry.buildLowStockAlertReport(d.stockOverviews, isBangla = true),
                ("reg_18_out_of_stock" to "Template D") to CentralizedPdfReportRegistry.buildOutOfStockReport(d.stockOverviews, isBangla = true),
                ("reg_19_overstock" to "Template D") to CentralizedPdfReportRegistry.buildOverstockReport(d.stockOverviews, isBangla = true),
                ("reg_20_slow_moving" to "Template D") to CentralizedPdfReportRegistry.buildSlowMovingReport(d.stockOverviews, isBangla = true),
                ("reg_21_stock_valuation" to "Template D") to CentralizedPdfReportRegistry.buildStockValuationReport(d.costLayers, isBangla = true),
                ("reg_22_stock_transfer_challan" to "Template D") to CentralizedPdfReportRegistry.buildStockTransferChallanReport("TRF-2025-004", "Tejgaon Central", "Chattogram Hub", d.stockMovements.take(2), isBangla = true),
                ("reg_23_stock_adjustment" to "Template D") to CentralizedPdfReportRegistry.buildStockAdjustmentReport(d.stockMovements.filter { it.movementType.contains("ADJUST") }, isBangla = true),
                ("reg_24_damaged_stock" to "Template D") to CentralizedPdfReportRegistry.buildDamagedStockReport(d.stockMovements.filter { it.movementType.contains("DAMAGE") }, isBangla = true),
                ("reg_25_physical_count_sheet" to "Template D") to CentralizedPdfReportRegistry.buildPhysicalCountSheetReport("Tejgaon Central Warehouse", d.stockOverviews, isBangla = true),
                ("reg_26_inventory_reconciliation" to "Template D") to CentralizedPdfReportRegistry.buildInventoryReconciliationReport(d.stockMovements, isBangla = true),
                ("reg_27_chart_of_accounts" to "Template F") to CentralizedPdfReportRegistry.buildChartOfAccountsReport(d.coaTriples, isBangla = true),
                ("reg_28_journal_voucher" to "Template E") to CentralizedPdfReportRegistry.buildJournalEntryVoucherReport(d.journalEntry, d.journalLines, isBangla = true),
                ("reg_29_general_ledger" to "Template B") to CentralizedPdfReportRegistry.buildGeneralLedgerReport("1020", "Prime Bank PLC - Current", d.journalLines, isBangla = true),
                ("reg_30_trial_balance" to "Template F") to CentralizedPdfReportRegistry.buildTrialBalanceReport(d.trialBalance, t1, isBangla = true),
                ("reg_31_profit_and_loss" to "Template F") to CentralizedPdfReportRegistry.buildProfitAndLossReport(110_500_00L, 65_100_00L, 45_400_00L, 21_000_00L, 24_400_00L, t0, t1, isBangla = true),
                ("reg_32_balance_sheet" to "Template F") to CentralizedPdfReportRegistry.buildBalanceSheetReport(364_000_00L, 336_100_00L, 160_000_00L, 540_000_00L, t1, isBangla = true),
                ("reg_33_cash_flow" to "Template F") to CentralizedPdfReportRegistry.buildCashFlowStatementReport(75_000_00L, 249_000_00L, 19_500_00L, -193_500_00L, t0, t1, isBangla = true),
                ("reg_34_cash_bank_register" to "Template F") to CentralizedPdfReportRegistry.buildCashBankRegisterReport(d.journalLines, isBangla = true),
                ("reg_35_expense_summary" to "Template E") to CentralizedPdfReportRegistry.buildExpenseSummaryReport(d.expenseVouchers, t0, t1, isBangla = true),
                ("reg_36_ar_aging" to "Template F") to CentralizedPdfReportRegistry.buildArAgingReport(d.customers, isBangla = true),
                ("reg_37a_daily_snapshot" to "Template C") to CentralizedPdfReportRegistry.buildDailyBusinessSnapshotReport(t1, 64_500_00L, 255_000_00L, 25_000_00L, 153_000_00L, 19_500_00L, -147_500_00L, 25_000_00L, 500_000_00L, 64_500_00L, 150_000_00L, 336_100_00L, isBangla = true, includeProfit = true),
                ("reg_37b_range_snapshot" to "Template C") to CentralizedPdfReportRegistry.buildDailyBusinessSnapshotReport(t0, 114_500_00L, 399_000_00L, 75_000_00L, 249_000_00L, 19_500_00L, -193_500_00L, 45_400_00L, 500_000_00L, 64_500_00L, 150_000_00L, 336_100_00L, isBangla = true, includeProfit = true, endDateMillis = t1),
                ("reg_38_monthly_performance" to "Template C") to CentralizedPdfReportRegistry.buildMonthlyPerformanceReport("November 2025", 114_500_00L, 399_000_00L, 75_000_00L, 19_500_00L, 24_400_00L, isBangla = true, includeProfit = true),
                ("reg_39_sales_vs_purchase" to "Template C") to CentralizedPdfReportRegistry.buildSalesVsPurchaseReport(114_500_00L, 399_000_00L, isBangla = true),
                ("reg_40_cash_flow_summary" to "Template C") to CentralizedPdfReportRegistry.buildCashFlowSummaryReport(75_000_00L, 268_500_00L, isBangla = true),
                ("reg_41_top_products" to "Template C") to CentralizedPdfReportRegistry.buildTopSellingProductsReport(d.productWiseSales, isBangla = true),
                ("reg_42_top_customers" to "Template C") to CentralizedPdfReportRegistry.buildTopCustomersRevenueReport(d.customerWiseSales, isBangla = true),
                ("reg_43_delivery_challan" to "Template A") to CentralizedPdfReportRegistry.buildDeliveryChallanReport(inv1, "DC-2025-077", d.invoiceItems.map { it to it.quantity }, "Deliver to site", isBangla = true),
                ("reg_44_quotation" to "Template A") to CentralizedPdfReportRegistry.buildQuotationReport(inv1.copy(invoiceNumber = "QUO-2025-302"), d.invoiceItems, isBangla = true),
                ("reg_45_stock_forecast" to "Template C") to CentralizedPdfReportRegistry.buildStockForecastReport(d.stockForecastSummary, isBangla = true)
            )
            registryReports.forEachIndexed { idx, (meta, report) ->
                val (id, tpl) = meta
                val file = CentralizedPdfEngine.generatePdf(context, report, d.businessProfile, themePreset = preset)
                val info = assertValidPdfAndRender(rDir, file)
                entries.put(makeEntry(45 + idx, id, tpl, file, info))
            }
        }
        assertEquals(46, entries.length())

        // Merge parts 01..03 + 04 into canonical sorted 1..90 manifest
        val allObjects = mutableListOf<JSONObject>()
        listOf("part_01.json", "part_02.json", "part_03.json").forEach { name ->
            val arr = JSONArray(File(root, name).readText(Charsets.UTF_8))
            for (i in 0 until arr.length()) allObjects += arr.getJSONObject(i)
        }
        for (i in 0 until entries.length()) allObjects += entries.getJSONObject(i)
        allObjects.sortBy { it.getInt("index") }
        assertEquals("Expected all 90/90 ERP PDFs merged cleanly", 90, allObjects.size)

        val merged = JSONArray()
        allObjects.forEachIndexed { i, obj ->
            assertEquals("Expected contiguous index ${i + 1}", i + 1, obj.getInt("index"))
            merged.put(obj)
        }
        File(root, "phase10_90pdf_manifest.json").writeText(
            JSONObject().apply {
                put("phase", "Phase 10 — Complete 90/90 ERP PDF Parity & Verification")
                put("totalVerifiedPdfs", merged.length())
                put("items", merged)
            }.toString(2),
            Charsets.UTF_8
        )
    }

    @Test
    fun t05_themeMatrix_1050RowStress_andDeliveryCleanup() {
        val context = requireQaContext()
        val root = outRoot(context)
        val rDir = renderDir(context)
        val commDir = commOutDir(context)
        val d = UdreAuditCanonicalDataset.build(context)
        val matrixEntries = JSONArray()

        data class MatrixCase(
            val id: String,
            val preset: ThemePreset,
            val mode: AppearanceMode,
            val appLang: AppLanguage,
            val docLang: PdfDocumentLanguage,
            val density: PdfLayoutDensity,
            val pngName: String? = null,
            val produce: () -> File
        )

        val matrixCases = listOf(
            MatrixCase(
                id = "matrix_royal_purple_light_bn_compact",
                preset = ThemePreset.ROYAL_PURPLE,
                mode = AppearanceMode.LIGHT,
                appLang = AppLanguage.BANGLA,
                docLang = PdfDocumentLanguage.BANGLA,
                density = PdfLayoutDensity.COMPACT
            ) {
                File(commDir, "matrix_purple.pdf").also {
                    BrandedCommunicationPdfGenerator.generate(context, d.communicationDocuments.getValue(CommunicationModule.INVOICE), d.communicationSettings, "bn", it, ThemePreset.ROYAL_PURPLE)
                }
            },
            MatrixCase(
                id = "matrix_ocean_teal_light_bilingual_spacious",
                preset = ThemePreset.OCEAN_TEAL,
                mode = AppearanceMode.LIGHT,
                appLang = AppLanguage.BANGLA,
                docLang = PdfDocumentLanguage.BILINGUAL,
                density = PdfLayoutDensity.SPACIOUS,
                pngName = "11_matrix_ocean_teal_bilingual_spacious_p1.png"
            ) {
                File(commDir, "matrix_teal.pdf").also {
                    BrandedCommunicationPdfGenerator.generate(context, d.communicationDocuments.getValue(CommunicationModule.INVOICE), d.communicationSettings, "bn", it, ThemePreset.OCEAN_TEAL)
                }
            },
            MatrixCase(
                id = "matrix_sage_green_light_bilingual_analytics",
                preset = ThemePreset.SAGE_GREEN,
                mode = AppearanceMode.LIGHT,
                appLang = AppLanguage.BANGLA,
                docLang = PdfDocumentLanguage.BILINGUAL,
                density = PdfLayoutDensity.STANDARD,
                pngName = "12_matrix_sage_green_analytics_bilingual_p1.png"
            ) {
                ImportVaultPdfGenerator.generatePdfFile(context, d.vaultPackages.getValue(VaultExportScope.PORTFOLIO), UserRole.OWNER_ADMIN)
            },
            MatrixCase(
                id = "matrix_dusty_rose_light_bn_voucher",
                preset = ThemePreset.DUSTY_ROSE,
                mode = AppearanceMode.LIGHT,
                appLang = AppLanguage.BANGLA,
                docLang = PdfDocumentLanguage.BANGLA,
                density = PdfLayoutDensity.STANDARD,
                pngName = "13_matrix_dusty_rose_voucher_bn_p1.png"
            ) {
                File(commDir, "matrix_rose_voucher.pdf").also {
                    BrandedCommunicationPdfGenerator.generate(context, d.communicationDocuments.getValue(CommunicationModule.PAYMENT), d.communicationSettings, "bn", it, ThemePreset.DUSTY_ROSE)
                }
            },
            MatrixCase(
                id = "matrix_champagne_gold_dark_en_invoice",
                preset = ThemePreset.CHAMPAGNE_GOLD,
                mode = AppearanceMode.DARK,
                appLang = AppLanguage.ENGLISH,
                docLang = PdfDocumentLanguage.ENGLISH,
                density = PdfLayoutDensity.STANDARD,
                pngName = "14_matrix_champagne_gold_dark_en_p1.png"
            ) {
                File(commDir, "matrix_gold_dark.pdf").also {
                    BrandedCommunicationPdfGenerator.generate(context, d.communicationDocuments.getValue(CommunicationModule.INVOICE), d.communicationSettings, "en", it, ThemePreset.CHAMPAGNE_GOLD)
                }
            },
            MatrixCase(
                id = "matrix_graphite_dark_bn_compact_pnl",
                preset = ThemePreset.GRAPHITE,
                mode = AppearanceMode.DARK,
                appLang = AppLanguage.BANGLA,
                docLang = PdfDocumentLanguage.BANGLA,
                density = PdfLayoutDensity.COMPACT
            ) {
                FinancialPdfGenerator.generateProfitAndLossPdf(context, d.profitAndLoss, d.businessProfile, isBangla = true, themePreset = ThemePreset.GRAPHITE)
            }
        )

        matrixCases.forEach { mc ->
            val appearance = PdfAppearancePreferences(
                layoutDensity = mc.density,
                documentLanguage = mc.docLang,
                hasExplicitLanguageOverride = true
            )
            ActivePdfDesignState.withOverrides(
                themePreset = mc.preset,
                appearanceMode = mc.mode,
                appLanguage = mc.appLang,
                appearance = appearance
            ) {
                val file = mc.produce()
                val (pages, wPt, hPt) = assertValidPdfAndRender(
                    renderDir = rDir,
                    pdfFile = file,
                    targetWidthPx = 900,
                    pngName = mc.pngName,
                    assertDarkWhitePaper = mc.mode == AppearanceMode.DARK
                )
                matrixEntries.put(
                    JSONObject().apply {
                        put("id", mc.id)
                        put("themePreset", mc.preset.id)
                        put("appearanceMode", mc.mode.name)
                        put("effectiveLanguage", mc.docLang.code)
                        put("density", mc.density.code)
                        put("pdfFileName", file.name)
                        put("pdfBytes", file.length())
                        put("pageCount", pages)
                        put("pageSizePt", "${wPt}x${hPt}")
                    }
                )
            }
        }

        // 1-Row & 1,050-Row Statement Stress + Delivery & Cache Cleanup
        ActivePdfDesignState.withOverrides(
            themePreset = ThemePreset.ROYAL_PURPLE,
            appearanceMode = AppearanceMode.LIGHT,
            appLanguage = AppLanguage.BANGLA,
            appearance = PdfAppearancePreferences.DEFAULT
        ) {
            val baseTx = d.customerStatementReport.transactions
            val oneRowTx = baseTx.take(1)
            val oneRowReport = d.customerStatementReport.copy(
                transactions = oneRowTx,
                statement = d.customerStatementReport.statement!!.copy(transactions = oneRowTx),
                periodRecordCount = 1
            )
            val oneRowFile = LedgerStatementExporter.pdf(context, oneRowReport, d.businessProfile, bn = true, themePreset = ThemePreset.ROYAL_PURPLE)
            val (onePages, _, _) = assertValidPdfAndRender(rDir, oneRowFile)
            assertEquals("1-row statement must fit on 1 page", 1, onePages)

            val stressTx = (1..1_050).map { idx ->
                val template = baseTx[(idx - 1) % baseTx.size]
                template.copy(
                    id = "stress-$idx",
                    referenceNumber = "TXN-${idx.toString().padStart(4, '0')}"
                )
            }
            val stressReport = d.customerStatementReport.copy(
                transactions = stressTx,
                statement = d.customerStatementReport.statement!!.copy(transactions = stressTx),
                periodRecordCount = stressTx.size
            )
            val startStressMs = System.currentTimeMillis()
            val stressFile = LedgerStatementExporter.pdf(context, stressReport, d.businessProfile, bn = true, themePreset = ThemePreset.ROYAL_PURPLE)
            val stressElapsedMs = System.currentTimeMillis() - startStressMs

            val (stressPages, stressW, stressH) = assertValidPdfAndRender(
                renderDir = rDir,
                pdfFile = stressFile,
                targetWidthPx = 900,
                pngName = "15_stress_1050rows_ledger_p1.png"
            )
            assertTrue("1,050-row LedgerStatement must span >= 20 pages, got $stressPages", stressPages >= 20)
            val lastRendered = UdreDocumentDeliveryHelper.renderPreviewPage(stressFile, pageIndex = stressPages - 1, targetWidthPx = 900)
            assertNotNull("Final stress page must render cleanly", lastRendered)
            assertNonBlankBitmap("stress_1050_last", stressPages, lastRendered!!.bitmap)
            FileOutputStream(File(rDir, "16_stress_1050rows_ledger_last.png")).use {
                lastRendered.bitmap.compress(Bitmap.CompressFormat.PNG, 90, it)
            }
            if (!lastRendered.bitmap.isRecycled) lastRendered.bitmap.recycle()

            val uri = UdreDocumentDeliveryHelper.resolveFileProviderUri(context, stressFile)
            assertEquals("com.pocketdev.advance_erp2.communicationqa.fileprovider", uri.authority)
            assertTrue((UdreDocumentDeliveryHelper.createViewPdfIntent(context, stressFile).flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
            assertTrue((UdreDocumentDeliveryHelper.createSharePdfIntent(context, stressFile, "Stress").flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)

            val previewCacheDir = File(context.cacheDir, "udre_previews").apply { mkdirs() }
            val sigOld = PdfPreviewCacheValidator.computeSignature(ThemePreset.ROYAL_PURPLE, AppearanceMode.LIGHT, AppLanguage.BANGLA, PdfAppearancePreferences.DEFAULT)
            val sigNew = PdfPreviewCacheValidator.computeSignature(ThemePreset.OCEAN_TEAL, AppearanceMode.DARK, AppLanguage.ENGLISH, PdfAppearancePreferences.DEFAULT.copy(layoutDensity = PdfLayoutDensity.SPACIOUS))
            val staleTmp = PdfPreviewCacheValidator.buildPreviewFileInDir(previewCacheDir, "p10_cache_probe", sigOld).apply { writeText("OLD") }
            PdfPreviewCacheValidator.invalidateStalePreviews(context, sigNew)
            assertFalse("Stale preview file must be removed upon signature switch", staleTmp.exists())

            matrixEntries.put(
                JSONObject().apply {
                    put("id", "stress_1050rows_ledger_statement")
                    put("rowCount", 1_050)
                    put("elapsedMs", stressElapsedMs)
                    put("pdfFileName", stressFile.name)
                    put("pdfBytes", stressFile.length())
                    put("pageCount", stressPages)
                    put("pageSizePt", "${stressW}x${stressH}")
                }
            )
        }

        File(root, "phase10_theme_and_stress_manifest.json").writeText(
            JSONObject().apply {
                put("phase", "Phase 10 — 6-Theme Matrix & 1,050-Row Stress Results")
                put("entries", matrixEntries)
            }.toString(2),
            Charsets.UTF_8
        )
    }

    private fun assertNonBlankBitmap(id: String, pageNo: Int, bmp: Bitmap) {
        val uniqueColors = HashSet<Int>()
        val stepY = (bmp.height / 24).coerceAtLeast(1)
        val stepX = (bmp.width / 24).coerceAtLeast(1)
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                uniqueColors.add(bmp.getPixel(x, y))
                x += stepX
            }
            y += stepY
        }
        assertTrue(
            "Rendered PNG for $id page $pageNo looks blank (unique sampled colors=${uniqueColors.size})",
            uniqueColors.size > 3
        )
    }
}
