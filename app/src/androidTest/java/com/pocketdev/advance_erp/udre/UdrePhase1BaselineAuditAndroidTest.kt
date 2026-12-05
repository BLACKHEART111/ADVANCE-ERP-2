package com.pocketdev.advance_erp.udre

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
import com.pocketdev.advance_erp.core.security.UserRole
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Headless Phase 1 Baseline PDF Audit Runner.
 * Runs exclusively in isolated `com.pocketdev.advance_erp2.communicationqa` with NO Activity launch
 * so the live production `com.pocketdev.advance_erp2.v2` app and device UI are untouched.
 */
@RunWith(AndroidJUnit4::class)
class UdrePhase1BaselineAuditAndroidTest {

    private data class AuditEntry(
        val index: Int,
        val id: String,
        val generatorFile: String,
        val method: String,
        val templateTarget: String,
        val migrationPhase: String,
        val entryPoint: String,
        val pdfFileName: String,
        val pdfBytes: Long,
        val pageCount: Int,
        val pageWidthPt: Int,
        val pageHeightPt: Int,
        val renderedPngs: List<String>,
        val keyFinancialFigures: String
    )

    @Test
    fun generateAndRenderAllExisting90BaselinePdfs() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            "Headless Phase 1 audit MUST run ONLY on com.pocketdev.advance_erp2.communicationqa",
            "com.pocketdev.advance_erp2.communicationqa",
            context.packageName
        )

        val d = UdreAuditCanonicalDataset.build(context)
        val outRoot = File(context.cacheDir, "udre_phase1_baseline").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val pngDir = File(outRoot, "before-pdfs").apply { mkdirs() }
        val commOutDir = File(outRoot, "raw_comm_pdfs").apply { mkdirs() }
        val entries = mutableListOf<AuditEntry>()
        val t0 = UdreAuditCanonicalDataset.BASE_TIME_MS - 30L * 86_400_000L
        val t1 = UdreAuditCanonicalDataset.BASE_TIME_MS
        val preset = ThemePreset.ROYAL_PURPLE

        fun recordPdf(
            id: String,
            generatorFile: String,
            method: String,
            templateTarget: String,
            migrationPhase: String,
            entryPoint: String,
            pdfFile: File,
            renderExtraPages: Boolean = false,
            keyFinancialFigures: String = ""
        ) {
            val idx = entries.size + 1
            assertTrue("Generated PDF missing or empty for $id: ${pdfFile.absolutePath}", pdfFile.exists() && pdfFile.length() > 0L)
            val pngNames = mutableListOf<String>()
            var pages = 0
            var wPt = 0
            var hPt = 0

            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pages = renderer.pageCount
                    assertTrue("PDF $id has 0 pages", pages >= 1)
                    val pagesToRender = if (renderExtraPages && pages > 1) listOf(0, 1) else listOf(0)
                    for (pIdx in pagesToRender) {
                        renderer.openPage(pIdx).use { page ->
                            if (pIdx == 0) {
                                wPt = page.width
                                hPt = page.height
                            }
                            val targetW = if (page.width <= 260) 450 else 720
                            val targetH = ((targetW.toFloat() * page.height) / page.width.coerceAtLeast(1))
                                .toInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            assertNonBlankBitmap(id, pIdx + 1, bmp)

                            val pngName = "${"%02d".format(idx)}_${id}_p${pIdx + 1}.png"
                            FileOutputStream(File(pngDir, pngName)).use { fos ->
                                bmp.compress(Bitmap.CompressFormat.PNG, 85, fos)
                            }
                            bmp.recycle()
                            pngNames += pngName
                        }
                    }
                }
            }

            entries += AuditEntry(
                index = idx,
                id = id,
                generatorFile = generatorFile,
                method = method,
                templateTarget = templateTarget,
                migrationPhase = migrationPhase,
                entryPoint = entryPoint,
                pdfFileName = pdfFile.name,
                pdfBytes = pdfFile.length(),
                pageCount = pages,
                pageWidthPt = wPt,
                pageHeightPt = hPt,
                renderedPngs = pngNames,
                keyFinancialFigures = keyFinancialFigures
            )
        }

        // 1-14: Smart Communication PDFs (BrandedCommunicationPdfGenerator)
        val commTargets = mapOf(
            CommunicationModule.INVOICE to ("Template A" to "SalesViewModel / CommunicationDialog"),
            CommunicationModule.QUOTATION to ("Template A" to "SalesViewModel / CommunicationDialog"),
            CommunicationModule.SALES_ORDER to ("Template A" to "SalesViewModel / CommunicationDialog"),
            CommunicationModule.DELIVERY to ("Template A" to "SalesViewModel / CommunicationDialog"),
            CommunicationModule.RETURN to ("Template A" to "SalesViewModel / CommunicationDialog"),
            CommunicationModule.EXCHANGE to ("Template A" to "SalesViewModel / CommunicationDialog"),
            CommunicationModule.LEDGER to ("Template B" to "Contacts & Sales / CommunicationDialog"),
            CommunicationModule.STATEMENT to ("Template B" to "Contacts & CC / CommunicationDialog"),
            CommunicationModule.SUPPLIER_STATEMENT to ("Template B" to "Contacts & Import / CommunicationDialog"),
            CommunicationModule.REMINDER to ("Template B" to "Contacts & Sales / CommunicationDialog"),
            CommunicationModule.PAYMENT to ("Template E" to "Sales Payment / CommunicationDialog"),
            CommunicationModule.SUPPLIER_PAYMENT to ("Template E" to "Import PO Payment / CommunicationDialog"),
            CommunicationModule.PURCHASE_ORDER to ("Template D" to "Import PO / CommunicationDialog"),
            CommunicationModule.PACKING to ("Template D" to "Import Packing / CommunicationDialog")
        )
        CommunicationModule.entries.forEach { mod ->
            val safeDoc = d.communicationDocuments.getValue(mod)
            val outFile = File(commOutDir, "comm_${mod.name.lowercase()}.pdf")
            BrandedCommunicationPdfGenerator.generate(
                context = context,
                document = safeDoc,
                settings = d.communicationSettings,
                language = "bn",
                outputFile = outFile,
                themePreset = preset
            )
            val (tpl, ep) = commTargets.getValue(mod)
            recordPdf(
                id = "comm_${mod.name.lowercase()}",
                generatorFile = "BrandedCommunicationPdfGenerator.kt",
                method = "generate(${mod.name})",
                templateTarget = tpl,
                migrationPhase = if (tpl in setOf("Template A", "Template E")) "Phase 6" else if (tpl == "Template B") "Phase 5" else "Phase 7",
                entryPoint = ep,
                pdfFile = outFile,
                renderExtraPages = mod in setOf(CommunicationModule.STATEMENT, CommunicationModule.LEDGER),
                keyFinancialFigures = "bal=${safeDoc.balanceMinor ?: 0}"
            )
        }

        // 15-16: LedgerStatementExporter (Customer & Supplier Statements in Control Center)
        recordPdf(
            id = "cc_party_statement_customer",
            generatorFile = "LedgerStatementExporter.kt",
            method = "pdf(CUSTOMER)",
            templateTarget = "Template B",
            migrationPhase = "Phase 5",
            entryPoint = "BusinessControlCenterViewModel",
            pdfFile = LedgerStatementExporter.pdf(context, d.customerStatementReport, d.businessProfile, bn = true, themePreset = preset),
            renderExtraPages = true,
            keyFinancialFigures = "open=1500000,close=3950000"
        )
        recordPdf(
            id = "cc_party_statement_supplier",
            generatorFile = "LedgerStatementExporter.kt",
            method = "pdf(SUPPLIER)",
            templateTarget = "Template B",
            migrationPhase = "Phase 5",
            entryPoint = "BusinessControlCenterViewModel",
            pdfFile = LedgerStatementExporter.pdf(context, d.supplierStatementReport, d.businessProfile, bn = true, themePreset = preset),
            renderExtraPages = true,
            keyFinancialFigures = "open=0,close=10200000"
        )

        // 17-18: ControlCenterPdfGenerator
        recordPdf(
            id = "cc_master_ledger_report",
            generatorFile = "ControlCenterPdfGenerator.kt",
            method = "generateReportPdf",
            templateTarget = "Template B",
            migrationPhase = "Phase 5",
            entryPoint = "BusinessControlCenterViewModel",
            pdfFile = ControlCenterPdfGenerator.generateReportPdf(
                context = context,
                title = "ব্যবসা নিয়ন্ত্রণ কেন্দ্র সার্বিক রিপোর্ট",
                filterState = d.controlCenterFilter,
                summary = d.controlCenterSummary,
                transactions = d.controlCenterTransactions,
                businessProfile = d.businessProfile,
                canViewProfit = true,
                isBangla = true,
                themePreset = preset
            ),
            renderExtraPages = true,
            keyFinancialFigures = "sales=11450000,gp=4540000,np=2440000"
        )
        recordPdf(
            id = "cc_custom_modular_report",
            generatorFile = "ControlCenterPdfGenerator.kt",
            method = "generateCustomModularReportPdf",
            templateTarget = "Template B / F",
            migrationPhase = "Phase 5",
            entryPoint = "BusinessControlCenterViewModel",
            pdfFile = ControlCenterPdfGenerator.generateCustomModularReportPdf(
                context = context,
                config = d.customReportConfig,
                filterState = d.controlCenterFilter,
                summary = d.controlCenterSummary,
                transactions = d.controlCenterTransactions,
                customers = d.customers,
                suppliers = d.suppliers,
                products = d.products,
                businessProfile = d.businessProfile,
                canViewProfit = true,
                isBangla = true,
                themePreset = preset
            ),
            renderExtraPages = true,
            keyFinancialFigures = "ar=6450000,ap=15000000,gp=4540000,np=2440000"
        )

        // 19-20: FinancialPdfGenerator
        recordPdf(
            id = "fin_profit_and_loss",
            generatorFile = "FinancialPdfGenerator.kt",
            method = "generateProfitAndLossPdf",
            templateTarget = "Template F",
            migrationPhase = "Phase 5",
            entryPoint = "AccountsViewModel",
            pdfFile = FinancialPdfGenerator.generateProfitAndLossPdf(context, d.profitAndLoss, d.businessProfile, isBangla = true, themePreset = preset),
            keyFinancialFigures = "netRev=11050000,gp=4540000,opEx=${d.profitAndLoss.totalOperatingExpensesMinor},np=${d.profitAndLoss.netProfitMinor}"
        )
        recordPdf(
            id = "fin_balance_sheet",
            generatorFile = "FinancialPdfGenerator.kt",
            method = "generateBalanceSheetPdf",
            templateTarget = "Template F",
            migrationPhase = "Phase 5",
            entryPoint = "AccountsViewModel",
            pdfFile = FinancialPdfGenerator.generateBalanceSheetPdf(context, d.balanceSheet, d.businessProfile, isBangla = false, themePreset = preset),
            keyFinancialFigures = "assets=70000000,liab=16000000,eq=54000000"
        )

        // 21-32: ImportPdfGenerator (all 12 methods)
        recordPdf(
            id = "imp_company_internal_po",
            generatorFile = "ImportPdfGenerator.kt",
            method = "generateCompanyInternalOrderPdf",
            templateTarget = "Template D",
            migrationPhase = "Phase 7",
            entryPoint = "PoShareDialog",
            pdfFile = ImportPdfGenerator.generateCompanyInternalOrderPdf(context, d.poCny, d.poCnyItems, d.productsMap, d.suppliers[0], d.businessProfile, isBangla = true, themePreset = preset)
        )
        recordPdf(
            id = "imp_supplier_commercial_po",
            generatorFile = "ImportPdfGenerator.kt",
            method = "generateSupplierCommercialOrderPdf",
            templateTarget = "Template D",
            migrationPhase = "Phase 7",
            entryPoint = "PoShareDialog",
            pdfFile = ImportPdfGenerator.generateSupplierCommercialOrderPdf(context, d.poCny, d.poCnyItems, d.productsMap, d.suppliers[0], d.businessProfile, d.variantsMap, d.itemImagePaths, d.cartons, themePreset = preset),
            keyFinancialFigures = "cny=1500000,bdt=25500000"
        )
        recordPdf(
            id = "imp_forwarder_packing_list",
            generatorFile = "ImportPdfGenerator.kt",
            method = "generateFreightForwarderPackingListPdf",
            templateTarget = "Template D",
            migrationPhase = "Phase 7",
            entryPoint = "PoShareDialog",
            pdfFile = ImportPdfGenerator.generateFreightForwarderPackingListPdf(context, d.poCny, d.poCnyItems, d.productsMap, d.suppliers[0], d.businessProfile, d.variantsMap, d.itemImagePaths, d.cartons, themePreset = preset)
        )
        recordPdf(
            id = "imp_purchase_order_alias",
            generatorFile = "ImportPdfGenerator.kt",
            method = "generatePurchaseOrderPdf",
            templateTarget = "Template D",
            migrationPhase = "Phase 7",
            entryPoint = "ImportViewModel",
            pdfFile = ImportPdfGenerator.generatePurchaseOrderPdf(context, d.poUsd, d.poUsdItems, d.productsMap, d.suppliers[1], d.businessProfile, isBangla = false, themePreset = preset),
            keyFinancialFigures = "usd=120000,bdt=14400000"
        )
        recordPdf(
            id = "imp_supplier_payment_voucher",
            generatorFile = "ImportPdfGenerator.kt",
            method = "generateSupplierPaymentReceiptPdf",
            templateTarget = "Template E",
            migrationPhase = "Phase 6 / 7",
            entryPoint = "ImportViewModel",
            pdfFile = ImportPdfGenerator.generateSupplierPaymentReceiptPdf(context, d.supplierPayment, d.poCny, d.suppliers[0], d.businessProfile, isBangla = true, themePreset = preset)
        )
        recordPdf(
            id = "imp_shipment_packing_list",
            generatorFile = "ImportPdfGenerator.kt",
            method = "generatePackingListPdf",
            templateTarget = "Template D",
            migrationPhase = "Phase 7",
            entryPoint = "ImportViewModel",
            pdfFile = ImportPdfGenerator.generatePackingListPdf(context, d.shipment, d.cartons, d.productsMap, d.suppliers[0], d.businessProfile, isBangla = true, themePreset = preset)
        )
        recordPdf(
            id = "imp_landed_cost_report",
            generatorFile = "ImportPdfGenerator.kt",
            method = "generateLandedCostReportPdf",
            templateTarget = "Template D",
            migrationPhase = "Phase 7",
            entryPoint = "ImportViewModel",
            pdfFile = ImportPdfGenerator.generateLandedCostReportPdf(context, d.shipment, d.landedSnapshots, d.importCosts, d.businessProfile, isBangla = true, themePreset = preset)
        )
        recordPdf(
            id = "imp_warehouse_receiving",
            generatorFile = "ImportPdfGenerator.kt",
            method = "generateWarehouseReceivingReportPdf",
            templateTarget = "Template D",
            migrationPhase = "Phase 7",
            entryPoint = "ImportViewModel",
            pdfFile = ImportPdfGenerator.generateWarehouseReceivingReportPdf(context, d.warehouseReceipt, d.warehouseReceiptItems, d.productsMap, d.businessProfile, isBangla = true, themePreset = preset)
        )
        recordPdf(
            id = "imp_cost_variance",
            generatorFile = "ImportPdfGenerator.kt",
            method = "generateCostVarianceReportPdf",
            templateTarget = "Template D",
            migrationPhase = "Phase 7",
            entryPoint = "ImportViewModel",
            pdfFile = ImportPdfGenerator.generateCostVarianceReportPdf(context, d.shipment, 3_500_00L, 37_700_00L, 41_200_00L, "Port demurrage adjustment", d.businessProfile, themePreset = preset)
        )
        recordPdf(
            id = "imp_damage_loss",
            generatorFile = "ImportPdfGenerator.kt",
            method = "generateDamageLossReportPdf",
            templateTarget = "Template D",
            migrationPhase = "Phase 7",
            entryPoint = "ImportViewModel",
            pdfFile = ImportPdfGenerator.generateDamageLossReportPdf(context, d.warehouseReceipt, d.shipment, d.warehouseReceiptItems, d.productsMap, d.businessProfile, themePreset = preset)
        )
        recordPdf(
            id = "imp_inventory_cost_layers",
            generatorFile = "ImportPdfGenerator.kt",
            method = "generateInventoryCostLayerReportPdf",
            templateTarget = "Template D",
            migrationPhase = "Phase 7",
            entryPoint = "ImportViewModel",
            pdfFile = ImportPdfGenerator.generateInventoryCostLayerReportPdf(context, d.costLayers, d.productsMap, d.businessProfile, themePreset = preset)
        )
        recordPdf(
            id = "imp_cbm_volume_report",
            generatorFile = "ImportPdfGenerator.kt",
            method = "generateCbmReportPdf",
            templateTarget = "Template D",
            migrationPhase = "Phase 7",
            entryPoint = "ImportViewModel",
            pdfFile = ImportPdfGenerator.generateCbmReportPdf(context, d.shipment, d.cartons, d.productsMap, d.businessProfile, themePreset = preset)
        )

        // 33-35: InventoryPdfGenerator (3 methods)
        recordPdf(
            id = "inv_valuation_report",
            generatorFile = "InventoryPdfGenerator.kt",
            method = "generateValuationPdf",
            templateTarget = "Template D",
            migrationPhase = "Phase 7",
            entryPoint = "InventoryViewModel",
            pdfFile = InventoryPdfGenerator.generateValuationPdf(context, d.businessProfile, d.valuationBreakdown, AppLanguage.BANGLA, CurrencyCode.BDT, themePreset = preset)
        )
        recordPdf(
            id = "inv_movement_ledger",
            generatorFile = "InventoryPdfGenerator.kt",
            method = "generateMovementLedgerPdf",
            templateTarget = "Template D",
            migrationPhase = "Phase 7",
            entryPoint = "InventoryViewModel",
            pdfFile = InventoryPdfGenerator.generateMovementLedgerPdf(context, d.businessProfile, d.stockMovementDetails, AppLanguage.BANGLA, CurrencyCode.BDT, themePreset = preset)
        )
        recordPdf(
            id = "inv_reconciliation_audit",
            generatorFile = "InventoryPdfGenerator.kt",
            method = "generateReconciliationPdf",
            templateTarget = "Template D",
            migrationPhase = "Phase 7",
            entryPoint = "InventoryViewModel",
            pdfFile = InventoryPdfGenerator.generateReconciliationPdf(context, d.businessProfile, d.reconciliation, d.reconciliationItems, AppLanguage.BANGLA, CurrencyCode.BDT, themePreset = preset)
        )

        // 36-40: ImportVaultPdfGenerator (all 5 scopes)
        VaultExportScope.entries.forEach { scope ->
            val pkg = d.vaultPackages.getValue(scope)
            recordPdf(
                id = "vault_${scope.name.lowercase()}",
                generatorFile = "ImportVaultPdfGenerator.kt",
                method = "generatePdfFile(${scope.name})",
                templateTarget = "Template C",
                migrationPhase = "Phase 8",
                entryPoint = "ImportVaultViewModel",
                pdfFile = ImportVaultPdfGenerator.generatePdfFile(context, pkg, UserRole.OWNER_ADMIN),
                renderExtraPages = scope == VaultExportScope.PORTFOLIO,
                keyFinancialFigures = "invested=${pkg.totals.totalInvestedCapitalMinor},netRev=${pkg.totals.netSalesRevenueMinor},profit=${pkg.totals.attributedNetProfitMinor}"
            )
        }

        // 41: InvoicePdfGenerator (80mm POS Thermal Receipt)
        recordPdf(
            id = "pos_thermal_receipt_80mm",
            generatorFile = "InvoicePdfGenerator.kt",
            method = "generateThermalReceiptPdf",
            templateTarget = "Thermal 80mm",
            migrationPhase = "Phase 6",
            entryPoint = "SalesViewModel",
            pdfFile = InvoicePdfGenerator.generateThermalReceiptPdf(
                context = context,
                invoice = d.invoices[0],
                items = d.invoiceItems,
                businessProfile = d.businessProfile,
                cashTenderedMinor = 25_000_00L,
                changeReturnedMinor = 0L,
                isBangla = true,
                is80mm = true
            )
        )

        // 42-44: LabelPrintingEngine (3 methods)
        recordPdf(
            id = "lbl_thermal_roll_50x30",
            generatorFile = "LabelPrintingEngine.kt",
            method = "generateThermalRollPdf",
            templateTarget = "Label Thermal",
            migrationPhase = "Phase 7",
            entryPoint = "ProductLabelPrintDialog",
            pdfFile = LabelPrintingEngine.generateThermalRollPdf(context, d.labelData, count = 2, themePreset = preset)
        )
        recordPdf(
            id = "lbl_a4_sticker_sheet",
            generatorFile = "LabelPrintingEngine.kt",
            method = "generateA4StickerSheetPdf",
            templateTarget = "Label A4 Sheet",
            migrationPhase = "Phase 7",
            entryPoint = "ProductLabelPrintDialog",
            pdfFile = LabelPrintingEngine.generateA4StickerSheetPdf(context, d.labelData, LabelSheetFormat.A4_24_LABELS, totalLabelsToPrint = 6, themePreset = preset)
        )
        recordPdf(
            id = "lbl_po_carton_labels",
            generatorFile = "LabelPrintingEngine.kt",
            method = "generatePoCartonLabelsPdf",
            templateTarget = "Label Carton",
            migrationPhase = "Phase 7",
            entryPoint = "PoShareDialog",
            pdfFile = LabelPrintingEngine.generatePoCartonLabelsPdf(context, d.validatedSupplierPoExport, themePreset = preset)
        )

        // 45-89: All 45 builders in CentralizedPdfReportRegistry rendered via CentralizedPdfEngine
        val inv1 = d.invoices[0]
        val activeInvoices = d.invoices.filter { it.status != InvoiceStatus.CANCELLED.name }
        val registryReports = listOf(
            Triple("reg_01_sales_invoice", "Template A", "Phase 6") to CentralizedPdfReportRegistry.buildSalesInvoiceReport(inv1, d.invoiceItems, isBangla = true),
            Triple("reg_02_sales_summary", "Template C", "Phase 8") to CentralizedPdfReportRegistry.buildSalesSummaryReport(d.salesReportSummary, activeInvoices, t0, t1, isBangla = true),
            Triple("reg_03_customer_wise_sales", "Template C", "Phase 8") to CentralizedPdfReportRegistry.buildCustomerWiseSalesReport(d.customerWiseSales, t0, t1, isBangla = true),
            Triple("reg_04_product_wise_sales", "Template C", "Phase 8") to CentralizedPdfReportRegistry.buildProductWiseSalesReport(d.productWiseSales, t0, t1, isBangla = true),
            Triple("reg_05_sales_due", "Template B", "Phase 5") to CentralizedPdfReportRegistry.buildSalesDueReport(d.customers, isBangla = true),
            Triple("reg_06_customer_ledger", "Template B", "Phase 5") to CentralizedPdfReportRegistry.buildCustomerLedgerReport(d.customers[0], d.customerLedgerEntries, isBangla = true),
            Triple("reg_07_sales_return", "Template A", "Phase 6") to CentralizedPdfReportRegistry.buildSalesReturnReport(d.salesReturns, isBangla = true),
            Triple("reg_08_po_doc", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildPurchaseOrderDocReport(d.poCny, d.poCnyItems, d.suppliers[0], isBangla = true),
            Triple("reg_09_purchase_summary", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildPurchaseSummaryReport(d.purchaseOrders, t0, t1, isBangla = true),
            Triple("reg_10_supplier_wise_purchase", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildSupplierWisePurchaseReport(d.suppliers, d.purchaseOrders, isBangla = true),
            Triple("reg_11_landed_cost_sheet", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildLandedCostSheetReport(d.shipment, d.costLayers, isBangla = true),
            Triple("reg_12_import_profitability", "Template C", "Phase 8") to CentralizedPdfReportRegistry.buildImportProfitabilityReport(listOf(d.shipment), isBangla = true),
            Triple("reg_13_supplier_ledger", "Template B", "Phase 5") to CentralizedPdfReportRegistry.buildSupplierLedgerReport(d.suppliers[0], listOf(d.poCny), isBangla = true),
            Triple("reg_14_stock_summary_all", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildStockSummaryAllReport(d.stockOverviews, isBangla = true),
            Triple("reg_15_warehouse_stock", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildWarehouseWiseStockReport("Tejgaon Central Warehouse", d.stockOverviews, isBangla = true),
            Triple("reg_16_product_stock_card", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildProductStockCardReport(d.products[0].nameEn, d.products[0].baseSku, d.stockMovements, isBangla = true),
            Triple("reg_17_low_stock_alert", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildLowStockAlertReport(d.stockOverviews, isBangla = true),
            Triple("reg_18_out_of_stock", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildOutOfStockReport(d.stockOverviews, isBangla = true),
            Triple("reg_19_overstock", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildOverstockReport(d.stockOverviews, isBangla = true),
            Triple("reg_20_slow_moving", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildSlowMovingReport(d.stockOverviews, isBangla = true),
            Triple("reg_21_stock_valuation", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildStockValuationReport(d.costLayers, isBangla = true),
            Triple("reg_22_stock_transfer_challan", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildStockTransferChallanReport("TRF-2025-004", "Tejgaon Central", "Chattogram Hub", d.stockMovements.take(2), isBangla = true),
            Triple("reg_23_stock_adjustment", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildStockAdjustmentReport(d.stockMovements.filter { it.movementType.contains("ADJUST") }, isBangla = true),
            Triple("reg_24_damaged_stock", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildDamagedStockReport(d.stockMovements.filter { it.movementType.contains("DAMAGE") }, isBangla = true),
            Triple("reg_25_physical_count_sheet", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildPhysicalCountSheetReport("Tejgaon Central Warehouse", d.stockOverviews, isBangla = true),
            Triple("reg_26_inventory_reconciliation", "Template D", "Phase 7") to CentralizedPdfReportRegistry.buildInventoryReconciliationReport(d.stockMovements, isBangla = true),
            Triple("reg_27_chart_of_accounts", "Template F", "Phase 5") to CentralizedPdfReportRegistry.buildChartOfAccountsReport(d.coaTriples, isBangla = true),
            Triple("reg_28_journal_voucher", "Template E", "Phase 6") to CentralizedPdfReportRegistry.buildJournalEntryVoucherReport(d.journalEntry, d.journalLines, isBangla = true),
            Triple("reg_29_general_ledger", "Template B", "Phase 5") to CentralizedPdfReportRegistry.buildGeneralLedgerReport("1020", "Prime Bank PLC - Current", d.journalLines, isBangla = true),
            Triple("reg_30_trial_balance", "Template F", "Phase 5") to CentralizedPdfReportRegistry.buildTrialBalanceReport(d.trialBalance, t1, isBangla = true),
            Triple("reg_31_profit_and_loss", "Template F", "Phase 5") to CentralizedPdfReportRegistry.buildProfitAndLossReport(110_500_00L, 65_100_00L, 45_400_00L, 21_000_00L, 24_400_00L, t0, t1, isBangla = true),
            Triple("reg_32_balance_sheet", "Template F", "Phase 5") to CentralizedPdfReportRegistry.buildBalanceSheetReport(364_000_00L, 336_100_00L, 160_000_00L, 540_000_00L, t1, isBangla = true),
            Triple("reg_33_cash_flow", "Template F", "Phase 5") to CentralizedPdfReportRegistry.buildCashFlowStatementReport(75_000_00L, 249_000_00L, 19_500_00L, -193_500_00L, t0, t1, isBangla = true),
            Triple("reg_34_cash_bank_register", "Template F", "Phase 5") to CentralizedPdfReportRegistry.buildCashBankRegisterReport(d.journalLines, isBangla = true),
            Triple("reg_35_expense_summary", "Template E", "Phase 6") to CentralizedPdfReportRegistry.buildExpenseSummaryReport(d.expenseVouchers, t0, t1, isBangla = true),
            Triple("reg_36_ar_aging", "Template F", "Phase 5") to CentralizedPdfReportRegistry.buildArAgingReport(d.customers, isBangla = true),
            Triple("reg_37a_daily_snapshot", "Template C", "Phase 8") to CentralizedPdfReportRegistry.buildDailyBusinessSnapshotReport(t1, 64_500_00L, 255_000_00L, 25_000_00L, 153_000_00L, 19_500_00L, -147_500_00L, 25_000_00L, 500_000_00L, 64_500_00L, 150_000_00L, 336_100_00L, isBangla = true, includeProfit = true),
            Triple("reg_37b_range_snapshot", "Template C", "Phase 8") to CentralizedPdfReportRegistry.buildDailyBusinessSnapshotReport(t0, 114_500_00L, 399_000_00L, 75_000_00L, 249_000_00L, 19_500_00L, -193_500_00L, 45_400_00L, 500_000_00L, 64_500_00L, 150_000_00L, 336_100_00L, isBangla = true, includeProfit = true, endDateMillis = t1),
            Triple("reg_38_monthly_performance", "Template C", "Phase 8") to CentralizedPdfReportRegistry.buildMonthlyPerformanceReport("November 2025", 114_500_00L, 399_000_00L, 75_000_00L, 19_500_00L, 24_400_00L, isBangla = true, includeProfit = true),
            Triple("reg_39_sales_vs_purchase", "Template C", "Phase 8") to CentralizedPdfReportRegistry.buildSalesVsPurchaseReport(114_500_00L, 399_000_00L, isBangla = true),
            Triple("reg_40_cash_flow_summary", "Template C", "Phase 8") to CentralizedPdfReportRegistry.buildCashFlowSummaryReport(75_000_00L, 268_500_00L, isBangla = true),
            Triple("reg_41_top_products", "Template C", "Phase 8") to CentralizedPdfReportRegistry.buildTopSellingProductsReport(d.productWiseSales, isBangla = true),
            Triple("reg_42_top_customers", "Template C", "Phase 8") to CentralizedPdfReportRegistry.buildTopCustomersRevenueReport(d.customerWiseSales, isBangla = true),
            Triple("reg_43_delivery_challan", "Template A", "Phase 6") to CentralizedPdfReportRegistry.buildDeliveryChallanReport(inv1, "DC-2025-077", d.invoiceItems.map { it to it.quantity }, "Deliver to site", isBangla = true),
            Triple("reg_44_quotation", "Template A", "Phase 6") to CentralizedPdfReportRegistry.buildQuotationReport(inv1.copy(invoiceNumber = "QUO-2025-302"), d.invoiceItems, isBangla = true),
            Triple("reg_45_stock_forecast", "Template C", "Phase 8") to CentralizedPdfReportRegistry.buildStockForecastReport(d.stockForecastSummary, isBangla = true)
        )

        registryReports.forEach { (meta, report) ->
            val (id, tpl, phase) = meta
            val entryPoint = if (id.startsWith("reg_37") || id == "reg_38_monthly_performance") {
                "DashboardViewModel / CentralizedPdfReportRegistry"
            } else {
                "CentralizedPdfReportRegistry (No live UI caller)"
            }
            val file = CentralizedPdfEngine.generatePdf(context, report, d.businessProfile, themePreset = preset)
            recordPdf(
                id = id,
                generatorFile = "CentralizedPdfEngine.kt / Registry",
                method = report.reportId,
                templateTarget = tpl,
                migrationPhase = phase,
                entryPoint = entryPoint,
                pdfFile = file
            )
        }

        assertEquals("Expected 90 baseline PDFs (14 comm + 2 stmt + 2 CC + 2 fin + 12 imp + 3 inv + 5 vault + 1 thermal + 3 lbl + 46 registry invocations incl. range)", 90, entries.size)
        writeManifestJson(File(outRoot, "baseline_manifest.json"), entries)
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

    private fun writeManifestJson(file: File, entries: List<AuditEntry>) {
        fun esc(s: String): String = buildString {
            for (ch in s) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"generatedAtPhase\": \"Phase 1 Baseline Audit\",\n")
        sb.append("  \"totalPdfsGenerated\": ").append(entries.size).append(",\n")
        sb.append("  \"totalPngsRendered\": ").append(entries.sumOf { it.renderedPngs.size }).append(",\n")
        sb.append("  \"items\": [\n")
        entries.forEachIndexed { idx, e ->
            sb.append("    {\n")
            sb.append("      \"index\": ").append(e.index).append(",\n")
            sb.append("      \"id\": \"").append(esc(e.id)).append("\",\n")
            sb.append("      \"generatorFile\": \"").append(esc(e.generatorFile)).append("\",\n")
            sb.append("      \"method\": \"").append(esc(e.method)).append("\",\n")
            sb.append("      \"templateTarget\": \"").append(esc(e.templateTarget)).append("\",\n")
            sb.append("      \"migrationPhase\": \"").append(esc(e.migrationPhase)).append("\",\n")
            sb.append("      \"entryPoint\": \"").append(esc(e.entryPoint)).append("\",\n")
            sb.append("      \"pdfFileName\": \"").append(esc(e.pdfFileName)).append("\",\n")
            sb.append("      \"pdfBytes\": ").append(e.pdfBytes).append(",\n")
            sb.append("      \"pageCount\": ").append(e.pageCount).append(",\n")
            sb.append("      \"pageWidthPt\": ").append(e.pageWidthPt).append(",\n")
            sb.append("      \"pageHeightPt\": ").append(e.pageHeightPt).append(",\n")
            sb.append("      \"renderedPngs\": [").append(e.renderedPngs.joinToString(", ") { "\"${esc(it)}\"" }).append("],\n")
            sb.append("      \"keyFinancialFigures\": \"").append(esc(e.keyFinancialFigures)).append("\"\n")
            sb.append("    }").append(if (idx < entries.lastIndex) "," else "").append("\n")
        }
        sb.append("  ]\n")
        sb.append("}\n")
        file.writeText(sb.toString(), Charsets.UTF_8)
    }
}
