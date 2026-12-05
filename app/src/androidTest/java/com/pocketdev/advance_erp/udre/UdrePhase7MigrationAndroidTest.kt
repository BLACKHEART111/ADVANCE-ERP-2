package com.pocketdev.advance_erp.udre

import android.content.Context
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
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.ImportPdfGenerator
import com.pocketdev.advance_erp.core.util.InventoryPdfGenerator
import com.pocketdev.advance_erp.core.util.LabelPrintingEngine
import com.pocketdev.advance_erp.core.util.LabelSheetFormat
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
 * Phase 7 On-Device Migration Verification Suite (runs strictly in isolated `.communicationqa`; headless).
 * Generates & verifies ALL 36 Phase 7 PDFs (2 Comm Operations + 11 Import Operations + 3 Inventory +
 * 3 Barcode/Carton Labels + 17 Operations Registry Reports) against the exact Phase 1 Canonical Dataset.
 */
@RunWith(AndroidJUnit4::class)
class UdrePhase7MigrationAndroidTest {

    @Test
    fun verifyAll36Phase7MigratedPdfs_againstPhase1CanonicalDataset() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            "Phase 7 migration test must run strictly in isolated communicationqa package",
            "com.pocketdev.advance_erp2.communicationqa",
            context.packageName
        )

        val d = UdreAuditCanonicalDataset.build(context)
        val preset = ThemePreset.ROYAL_PURPLE
        val t0 = UdreAuditCanonicalDataset.BASE_TIME_MS - 30L * 86_400_000L
        val t1 = UdreAuditCanonicalDataset.BASE_TIME_MS

        val rootDir = File(context.cacheDir, "udre_phase7_migration").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val commOutDir = File(rootDir, "comm_pdfs").apply { mkdirs() }
        val renderDir = File(rootDir, "renders").apply { mkdirs() }

        val entries = JSONArray()

        fun inspectAndRecord(
            id: String,
            generator: String,
            template: String,
            pdfFile: File,
            renderPrefix: String? = null,
            expectedWidthPt: Int? = null,
            expectedHeightPt: Int? = null,
            expectedPageCount: Int? = null,
            maxFileBytes: Long? = null,
            parity: String = ""
        ) {
            assertTrue("PDF must exist for $id: ${pdfFile.absolutePath}", pdfFile.exists() && pdfFile.length() > 800L)
            assertFalse("Filename must not contain double .pdf: ${pdfFile.name}", pdfFile.name.contains(".pdf_"))
            if (maxFileBytes != null) {
                assertTrue(
                    "PDF $id size ${pdfFile.length()} bytes exceeded compact threshold $maxFileBytes bytes",
                    pdfFile.length() <= maxFileBytes
                )
            }
            val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val pageCount: Int
            var pageW = 0
            var pageH = 0
            try {
                pageCount = renderer.pageCount
                assertTrue("PDF $id must have >= 1 page", pageCount >= 1)
                if (expectedPageCount != null) {
                    assertEquals("Unexpected page count for $id", expectedPageCount, pageCount)
                }
                val page = renderer.openPage(0)
                try {
                    pageW = page.width
                    pageH = page.height
                    if (expectedWidthPt != null) {
                        assertEquals("Unexpected page width for $id", expectedWidthPt, pageW)
                    }
                    if (expectedHeightPt != null) {
                        assertEquals("Unexpected page height for $id", expectedHeightPt, pageH)
                    }
                    if (renderPrefix != null) {
                        val scale = if (pageW < 250) 4.0f else (160f / 72f)
                        val bmp = Bitmap.createBitmap(
                            (pageW * scale).toInt().coerceAtLeast(1),
                            (pageH * scale).toInt().coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888
                        )
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        FileOutputStream(File(renderDir, "${renderPrefix}_p1.png")).use {
                            bmp.compress(Bitmap.CompressFormat.PNG, 92, it)
                        }
                        bmp.recycle()
                    }
                } finally {
                    page.close()
                }
            } finally {
                renderer.close()
                pfd.close()
            }
            entries.put(
                JSONObject().apply {
                    put("id", id)
                    put("generator", generator)
                    put("template", template)
                    put("fileName", pdfFile.name)
                    put("fileBytes", pdfFile.length())
                    put("pageCount", pageCount)
                    put("pageSizePt", "${pageW}x${pageH}")
                    put("parity", parity)
                }
            )
        }

        ActivePdfDesignState.withOverrides(
            themePreset = preset,
            appearanceMode = AppearanceMode.LIGHT,
            appearance = PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.STANDARD,
                documentLanguage = PdfDocumentLanguage.BILINGUAL,
                hasExplicitLanguageOverride = false
            )
        ) {
            // 1–2: BrandedCommunicationPdfGenerator (#10 PURCHASE_ORDER, #11 PACKING -> Template D)
            listOf(
                Triple(CommunicationModule.PURCHASE_ORDER, "10_comm_purchase_order", ThemePreset.ROYAL_PURPLE),
                Triple(CommunicationModule.PACKING, "11_comm_packing", ThemePreset.OCEAN_TEAL)
            ).forEach { (mod, id, modTheme) ->
                val safeDoc = d.communicationDocuments.getValue(mod)
                val out = File(commOutDir, "$id.pdf")
                BrandedCommunicationPdfGenerator.generate(
                    context = context,
                    document = safeDoc,
                    settings = d.communicationSettings,
                    language = "bn",
                    outputFile = out,
                    themePreset = modTheme
                )
                inspectAndRecord(
                    id = id,
                    generator = "BrandedCommunicationPdfGenerator (UDRE Template D)",
                    template = "Template D",
                    pdfFile = out,
                    renderPrefix = if (mod == CommunicationModule.PURCHASE_ORDER) id else null,
                    expectedWidthPt = 595,
                    parity = "items=${safeDoc.lineItems.size}"
                )
            }

            // 3–13: ImportPdfGenerator (all 11 Phase 7 methods -> Template D)
            inspectAndRecord(
                id = "21_imp_company_internal_po",
                generator = "ImportPdfGenerator (UDRE Template D)",
                template = "Template D",
                pdfFile = ImportPdfGenerator.generateCompanyInternalOrderPdf(
                    context, d.poCny, d.poCnyItems, d.productsMap, d.suppliers[0], d.businessProfile, isBangla = true, themePreset = ThemePreset.ROYAL_PURPLE
                ),
                expectedWidthPt = 595,
                parity = "po=${d.poCny.poNumber}"
            )
            inspectAndRecord(
                id = "22_imp_supplier_commercial_po",
                generator = "ImportPdfGenerator (UDRE Template D)",
                template = "Template D",
                pdfFile = ImportPdfGenerator.generateSupplierCommercialOrderPdf(
                    context, d.poCny, d.poCnyItems, d.productsMap, d.suppliers[0], d.businessProfile, d.variantsMap, d.itemImagePaths, d.cartons, themePreset = ThemePreset.CHAMPAGNE_GOLD
                ),
                renderPrefix = "22_imp_supplier_commercial_po",
                expectedWidthPt = 595,
                parity = "cnyOnly=${d.poCny.totalAmountMinor}"
            )
            inspectAndRecord(
                id = "23_imp_forwarder_packing_list",
                generator = "ImportPdfGenerator (UDRE Template D)",
                template = "Template D",
                pdfFile = ImportPdfGenerator.generateFreightForwarderPackingListPdf(
                    context, d.poCny, d.poCnyItems, d.productsMap, d.suppliers[0], d.businessProfile, d.variantsMap, d.itemImagePaths, d.cartons, themePreset = ThemePreset.OCEAN_TEAL
                ),
                renderPrefix = "23_imp_forwarder_packing_list",
                expectedWidthPt = 595,
                parity = "zeroPrices,cartons=${d.cartons.size}"
            )
            inspectAndRecord(
                id = "24_imp_purchase_order_alias",
                generator = "ImportPdfGenerator (UDRE Template D)",
                template = "Template D",
                pdfFile = ImportPdfGenerator.generatePurchaseOrderPdf(
                    context, d.poUsd, d.poUsdItems, d.productsMap, d.suppliers[1], d.businessProfile, isBangla = false, themePreset = ThemePreset.GRAPHITE
                ),
                expectedWidthPt = 595,
                parity = "po=${d.poUsd.poNumber}"
            )
            inspectAndRecord(
                id = "26_imp_shipment_packing_list",
                generator = "ImportPdfGenerator (UDRE Template D)",
                template = "Template D",
                pdfFile = ImportPdfGenerator.generatePackingListPdf(
                    context, d.shipment, d.cartons, d.productsMap, d.suppliers[0], d.businessProfile, isBangla = true, themePreset = preset
                ),
                expectedWidthPt = 595,
                parity = "shp=${d.shipment.shipmentNumber}"
            )
            inspectAndRecord(
                id = "27_imp_landed_cost_report",
                generator = "ImportPdfGenerator (UDRE Template D)",
                template = "Template D",
                pdfFile = ImportPdfGenerator.generateLandedCostReportPdf(
                    context, d.shipment, d.landedSnapshots, d.importCosts, d.businessProfile, isBangla = true, themePreset = ThemePreset.SAGE_GREEN
                ),
                renderPrefix = "27_imp_landed_cost_report",
                expectedWidthPt = 595,
                parity = "snapshots=${d.landedSnapshots.size},costs=${d.importCosts.size}"
            )
            inspectAndRecord(
                id = "28_imp_warehouse_receiving",
                generator = "ImportPdfGenerator (UDRE Template D)",
                template = "Template D",
                pdfFile = ImportPdfGenerator.generateWarehouseReceivingReportPdf(
                    context, d.warehouseReceipt, d.warehouseReceiptItems, d.productsMap, d.businessProfile, isBangla = true, themePreset = preset
                ),
                expectedWidthPt = 595,
                parity = "wr=${d.warehouseReceipt.receiptNumber}"
            )
            inspectAndRecord(
                id = "29_imp_cost_variance",
                generator = "ImportPdfGenerator (UDRE Template D)",
                template = "Template D",
                pdfFile = ImportPdfGenerator.generateCostVarianceReportPdf(
                    context, d.shipment, 3_500_00L, 37_700_00L, 41_200_00L, "Port demurrage adjustment", d.businessProfile, themePreset = preset
                ),
                expectedWidthPt = 595,
                parity = "variance=350000"
            )
            inspectAndRecord(
                id = "30_imp_damage_loss_claim",
                generator = "ImportPdfGenerator (UDRE Template D)",
                template = "Template D",
                pdfFile = ImportPdfGenerator.generateDamageLossReportPdf(
                    context, d.warehouseReceipt, d.shipment, d.warehouseReceiptItems, d.productsMap, d.businessProfile, themePreset = ThemePreset.DUSTY_ROSE
                ),
                expectedWidthPt = 595,
                parity = "wr=${d.warehouseReceipt.receiptNumber}"
            )
            inspectAndRecord(
                id = "31_imp_fifo_cost_layers",
                generator = "ImportPdfGenerator (UDRE Template D)",
                template = "Template D",
                pdfFile = ImportPdfGenerator.generateInventoryCostLayerReportPdf(
                    context, d.costLayers, d.productsMap, d.businessProfile, themePreset = preset
                ),
                expectedWidthPt = 595,
                parity = "layers=${d.costLayers.size}"
            )
            inspectAndRecord(
                id = "32_imp_cbm_volume_report",
                generator = "ImportPdfGenerator (UDRE Template D)",
                template = "Template D",
                pdfFile = ImportPdfGenerator.generateCbmReportPdf(
                    context, d.shipment, d.cartons, d.productsMap, d.businessProfile, themePreset = preset
                ),
                expectedWidthPt = 595,
                parity = "cbm=${d.shipment.totalCbm}"
            )

            // 14–16: InventoryPdfGenerator (3 methods -> Template D; verify compact size vs legacy 1.6 MB raw-bitmap bloat!)
            inspectAndRecord(
                id = "33_inv_valuation_report",
                generator = "InventoryPdfGenerator (UDRE Template D)",
                template = "Template D",
                pdfFile = InventoryPdfGenerator.generateValuationPdf(
                    context, d.businessProfile, d.valuationBreakdown, AppLanguage.BANGLA, CurrencyCode.BDT, themePreset = ThemePreset.ROYAL_PURPLE
                ),
                renderPrefix = "33_inv_valuation_report",
                expectedWidthPt = 595,
                maxFileBytes = 400_000L,
                parity = "totalVal=${d.valuationBreakdown.totalValuationMinor}"
            )
            inspectAndRecord(
                id = "34_inv_movement_ledger",
                generator = "InventoryPdfGenerator (UDRE Template D)",
                template = "Template D",
                pdfFile = InventoryPdfGenerator.generateMovementLedgerPdf(
                    context, d.businessProfile, d.stockMovementDetails, AppLanguage.BANGLA, CurrencyCode.BDT, themePreset = ThemePreset.OCEAN_TEAL
                ),
                expectedWidthPt = 595,
                maxFileBytes = 400_000L,
                parity = "rows=${d.stockMovementDetails.size}"
            )
            inspectAndRecord(
                id = "35_inv_reconciliation_audit",
                generator = "InventoryPdfGenerator (UDRE Template D)",
                template = "Template D",
                pdfFile = InventoryPdfGenerator.generateReconciliationPdf(
                    context, d.businessProfile, d.reconciliation, d.reconciliationItems, AppLanguage.BANGLA, CurrencyCode.BDT, themePreset = ThemePreset.SAGE_GREEN
                ),
                expectedWidthPt = 595,
                maxFileBytes = 400_000L,
                parity = "recon=${d.reconciliation.reconciliationNumber}"
            )

            // 17–19: LabelPrintingEngine (3 methods -> UDRE Label Grid & Carton Shipping Marks)
            inspectAndRecord(
                id = "42_lbl_thermal_roll_50x30",
                generator = "LabelPrintingEngine (UDRE Label 50x30mm)",
                template = "Label 50x30mm",
                pdfFile = LabelPrintingEngine.generateThermalRollPdf(
                    context, d.labelData, count = 2, themePreset = preset
                ),
                renderPrefix = "42_lbl_thermal_roll_50x30",
                expectedWidthPt = 142,
                expectedHeightPt = 85,
                expectedPageCount = 2,
                parity = "sku=${d.labelData.sku}"
            )
            inspectAndRecord(
                id = "43_lbl_a4_sticker_sheet",
                generator = "LabelPrintingEngine (UDRE A4 Label Grid)",
                template = "Label A4 Grid",
                pdfFile = LabelPrintingEngine.generateA4StickerSheetPdf(
                    context, d.labelData, LabelSheetFormat.A4_24_LABELS, totalLabelsToPrint = 9, themePreset = ThemePreset.OCEAN_TEAL
                ),
                renderPrefix = "43_lbl_a4_sticker_sheet",
                expectedWidthPt = 595,
                expectedHeightPt = 842,
                expectedPageCount = 1,
                parity = "labels=9,grid=3x8"
            )
            inspectAndRecord(
                id = "44_lbl_po_carton_labels",
                generator = "LabelPrintingEngine (UDRE Carton Labels)",
                template = "Carton Labels",
                pdfFile = LabelPrintingEngine.generatePoCartonLabelsPdf(
                    context, d.validatedSupplierPoExport, themePreset = ThemePreset.ROYAL_PURPLE
                ),
                renderPrefix = "44_lbl_po_carton_labels",
                expectedWidthPt = 595,
                expectedHeightPt = 842,
                parity = "cartons=${d.validatedSupplierPoExport.exportedCartons.size}"
            )

            // 20–36: All 17 Phase 7 CentralizedPdfReportRegistry Operations Reports -> Template D
            val regPhase7 = listOf(
                "reg_08_po_doc" to CentralizedPdfReportRegistry.buildPurchaseOrderDocReport(d.poCny, d.poCnyItems, d.suppliers[0], isBangla = true),
                "reg_09_purchase_summary" to CentralizedPdfReportRegistry.buildPurchaseSummaryReport(d.purchaseOrders, t0, t1, isBangla = true),
                "reg_10_supplier_wise_purchase" to CentralizedPdfReportRegistry.buildSupplierWisePurchaseReport(d.suppliers, d.purchaseOrders, isBangla = true),
                "reg_11_landed_cost_sheet" to CentralizedPdfReportRegistry.buildLandedCostSheetReport(d.shipment, d.costLayers, isBangla = true),
                "reg_14_stock_summary_all" to CentralizedPdfReportRegistry.buildStockSummaryAllReport(d.stockOverviews, isBangla = true),
                "reg_15_warehouse_stock" to CentralizedPdfReportRegistry.buildWarehouseWiseStockReport("Tejgaon Central Warehouse", d.stockOverviews, isBangla = true),
                "reg_16_product_stock_card" to CentralizedPdfReportRegistry.buildProductStockCardReport(d.products[0].nameEn, d.products[0].baseSku, d.stockMovements, isBangla = true),
                "reg_17_low_stock_alert" to CentralizedPdfReportRegistry.buildLowStockAlertReport(d.stockOverviews, isBangla = true),
                "reg_18_out_of_stock" to CentralizedPdfReportRegistry.buildOutOfStockReport(d.stockOverviews, isBangla = true),
                "reg_19_overstock" to CentralizedPdfReportRegistry.buildOverstockReport(d.stockOverviews, isBangla = true),
                "reg_20_slow_moving" to CentralizedPdfReportRegistry.buildSlowMovingReport(d.stockOverviews, isBangla = true),
                "reg_21_stock_valuation" to CentralizedPdfReportRegistry.buildStockValuationReport(d.costLayers, isBangla = true),
                "reg_22_stock_transfer_challan" to CentralizedPdfReportRegistry.buildStockTransferChallanReport("TRF-2025-004", "Tejgaon Central", "Chattogram Hub", d.stockMovements.take(2), isBangla = true),
                "reg_23_stock_adjustment" to CentralizedPdfReportRegistry.buildStockAdjustmentReport(d.stockMovements.filter { it.movementType.contains("ADJUST") }, isBangla = true),
                "reg_24_damaged_stock" to CentralizedPdfReportRegistry.buildDamagedStockReport(d.stockMovements.filter { it.movementType.contains("DAMAGE") }, isBangla = true),
                "reg_25_physical_count_sheet" to CentralizedPdfReportRegistry.buildPhysicalCountSheetReport("Tejgaon Central Warehouse", d.stockOverviews, isBangla = true),
                "reg_26_inventory_reconciliation" to CentralizedPdfReportRegistry.buildInventoryReconciliationReport(d.stockMovements, isBangla = true)
            )
            regPhase7.forEach { (id, report) ->
                val out = CentralizedPdfEngine.generatePdf(context, report, d.businessProfile, themePreset = preset)
                inspectAndRecord(
                    id = id,
                    generator = "CentralizedPdfEngine (UDRE Phase 7)",
                    template = "Template D",
                    pdfFile = out,
                    renderPrefix = if (id == "reg_14_stock_summary_all") "58_reg_14_stock_summary_all" else null,
                    expectedWidthPt = 595,
                    parity = report.reportId
                )
            }
        }

        assertEquals(36, entries.length())

        val manifest = JSONObject().apply {
            put("phase", "Phase 7 — Purchase, Import, Packing, Landed Cost, Inventory & Label Migration")
            put("totalVerifiedPdfs", entries.length())
            put("entries", entries)
        }
        File(rootDir, "phase7_manifest.json").writeText(manifest.toString(2))
    }
}
