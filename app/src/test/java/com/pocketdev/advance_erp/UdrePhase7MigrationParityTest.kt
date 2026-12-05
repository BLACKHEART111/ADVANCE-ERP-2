package com.pocketdev.advance_erp

import com.pocketdev.advance_erp.core.communication.CommunicationModule
import com.pocketdev.advance_erp.core.communication.CommunicationRequest
import com.pocketdev.advance_erp.core.communication.CommunicationStatus
import com.pocketdev.advance_erp.core.communication.CompanyBrandInfo
import com.pocketdev.advance_erp.core.communication.RecipientPartyInfo
import com.pocketdev.advance_erp.core.communication.RichDocumentLineItem
import com.pocketdev.advance_erp.core.communication.SafeDocument
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreCentralizedReportAdapter
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreCommunicationOperationsAdapter
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreImportOperationsAdapter
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreInventoryOperationsAdapter
import com.pocketdev.advance_erp.core.pdf.udre.layout.PureJvmUdreTextMeasurer
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePaginationEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableBlockNode
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.data.dao.InventoryReconciliationItemWithDetails
import com.pocketdev.advance_erp.data.dao.StockMovementWithDetails
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.data.entity.CommunicationSettings
import com.pocketdev.advance_erp.data.entity.ImportCostItem
import com.pocketdev.advance_erp.data.entity.ImportShipment
import com.pocketdev.advance_erp.data.entity.InventoryCostLayer
import com.pocketdev.advance_erp.data.entity.InventoryReconciliation
import com.pocketdev.advance_erp.data.entity.LandedCostSnapshot
import com.pocketdev.advance_erp.data.entity.Product
import com.pocketdev.advance_erp.data.entity.PurchaseOrder
import com.pocketdev.advance_erp.data.entity.PurchaseOrderItem
import com.pocketdev.advance_erp.data.entity.PurchaseOrderStatus
import com.pocketdev.advance_erp.data.entity.ReceiptStatus
import com.pocketdev.advance_erp.data.entity.ShipmentCarton
import com.pocketdev.advance_erp.data.entity.ShippingMethod
import com.pocketdev.advance_erp.data.entity.Supplier
import com.pocketdev.advance_erp.data.entity.WarehouseReceipt
import com.pocketdev.advance_erp.data.entity.WarehouseReceiptItem
import com.pocketdev.advance_erp.domain.repository.InventoryValuationBreakdown
import com.pocketdev.advance_erp.domain.repository.WarehouseValuationItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 7 JVM Parity, Confidentiality & Multi-Page Pagination Verification Suite:
 * Verifies all 36 migrated Purchase, Import, Packing, Landed Cost, Inventory & Operations Registry PDFs.
 */
class UdrePhase7MigrationParityTest {

    private val measurer = PureJvmUdreTextMeasurer()
    private val baseMs = 1_764_806_400_000L

    private val profile = BusinessProfile(
        id = "1",
        companyName = "ADVANCE ERP TRADING LTD.",
        tagline = "Import & Distribution",
        address = "Motijheel C/A, Dhaka-1000",
        phone = "+880 1711-000111",
        email = "ops@advanceerp.com",
        website = "advanceerp.com",
        taxNumber = "004519820-0101"
    )

    private val supplier = Supplier(
        id = "sup-cn-1",
        supplierCode = "SUP-CN-01",
        companyName = "Shenzhen Sino-Link Tech Co., Ltd.",
        contactPerson = "Li Wei",
        phone = "+86 755-8899-1122",
        address = "Bao'an District, Shenzhen, China",
        outstandingPayableMinor = 102_000_00L
    )

    private val products = mapOf(
        "prod-1" to Product(
            id = "prod-1",
            categoryId = "cat-elec",
            nameEn = "Industrial Wireless Barcode Scanner Pro",
            nameBn = "ইন্ডাস্ট্রিয়াল ওয়্যারলেস বারকোড স্ক্যানার প্রো",
            baseSku = "SKU-SCN-PRO",
            purchasePriceMinor = 2_400_00L,
            sellingPriceMinor = 3_800_00L
        ),
        "prod-2" to Product(
            id = "prod-2",
            categoryId = "cat-prt",
            nameEn = "80mm Thermal POS Receipt Printer",
            nameBn = "৮০মিমি থার্মাল পস রসিদ প্রিন্টার",
            baseSku = "SKU-PRT-80",
            purchasePriceMinor = 3_100_00L,
            sellingPriceMinor = 4_900_00L
        )
    )

    private val poCny = PurchaseOrder(
        id = "po-cn-1",
        poNumber = "PO-CN-2025-018",
        supplierId = supplier.id,
        status = PurchaseOrderStatus.RECEIVED.name,
        currency = "CNY",
        exchangeRateToBdt = "17.0000",
        totalAmountMinor = 15_000_00L,
        totalBdtAmountMinor = 255_000_00L,
        paidAmountMinor = 9_000_00L,
        paidBdtAmountMinor = 153_000_00L
    )

    private val poItems = listOf(
        PurchaseOrderItem("poi-1", poCny.id, "prod-1", null, 60, 120_00L, 7_200_00L, 122_400_00L, 58, 2, 30, "52.000", "48.000", "0.280000"),
        PurchaseOrderItem("poi-2", poCny.id, "prod-2", null, 40, 195_00L, 7_800_00L, 132_600_00L, 40, 1, 40, "32.500", "30.000", "0.200000")
    )

    private val shipment = ImportShipment(
        id = "shp-1",
        shipmentNumber = "SHP-CN-2025-012",
        supplierId = supplier.id,
        purchaseOrderId = poCny.id,
        shippingMethod = ShippingMethod.SEA.name,
        origin = "Shenzhen / Yantian Port, China",
        destination = "Chattogram Port -> Dhaka Warehouse",
        trackingReference = "COSCO-BL-991028",
        shippingLine = "COSCO Shipping Lines",
        shippingDate = baseMs - 20L * 86_400_000L,
        totalCartons = 3,
        totalQuantity = 100,
        totalGrossWeightKg = "84.500",
        totalNetWeightKg = "78.000",
        totalCbm = "0.480000"
    )

    private val cartons = listOf(
        ShipmentCarton("ctn-1", shipment.id, "CTN-001", "prod-1", null, 30, "55.0", "42.0", "35.0", "26.000", "24.000", "0.140000", poCny.id, "poi-1", isMixedCarton = false, totalCartonQuantity = 30, cartonGrossWeightKg = "26.000"),
        ShipmentCarton("ctn-2", shipment.id, "CTN-002", "prod-1", null, 30, "55.0", "42.0", "35.0", "26.000", "24.000", "0.140000", poCny.id, "poi-1", isMixedCarton = false, totalCartonQuantity = 30, cartonGrossWeightKg = "26.000"),
        ShipmentCarton("ctn-3", shipment.id, "CTN-003", "prod-2", null, 40, "60.0", "45.0", "42.0", "32.500", "30.000", "0.200000", poCny.id, "poi-2", isMixedCarton = true, totalCartonQuantity = 40, cartonGrossWeightKg = "32.500")
    )

    private val appearance = PdfAppearancePreferences(
        layoutDensity = PdfLayoutDensity.STANDARD,
        documentLanguage = PdfDocumentLanguage.BILINGUAL,
        hasExplicitLanguageOverride = true
    )

    @Test
    fun communicationOperationsAdapter_supportsOnlyPoAndPacking_andStrictlyHidesPricesOnPacking() {
        assertEquals(2, UdreCommunicationOperationsAdapter.SUPPORTED_MODULES.size)
        assertTrue(UdreCommunicationOperationsAdapter.supports(CommunicationModule.PURCHASE_ORDER))
        assertTrue(UdreCommunicationOperationsAdapter.supports(CommunicationModule.PACKING))
        assertFalse(UdreCommunicationOperationsAdapter.supports(CommunicationModule.INVOICE))
        assertFalse(UdreCommunicationOperationsAdapter.supports(CommunicationModule.STATEMENT))

        val lineItems = listOf(
            RichDocumentLineItem(1, "prod-1", null, "Wireless Barcode Scanner", "বারকোড স্ক্যানার", "SKU-SCN", "Black", null, "PCS", "CTN-001", 60, null, 12_000L, 0L, null, 720_000L),
            RichDocumentLineItem(2, "prod-2", null, "Thermal Printer 80mm", "থার্মাল প্রিন্টার", "SKU-PRT", "Gray", null, "PCS", "CTN-003", 40, null, 19_500L, 0L, null, 780_000L)
        )

        val poDoc = SafeDocument(
            request = CommunicationRequest(CommunicationModule.PURCHASE_ORDER, poCny.id),
            number = poCny.poNumber,
            partyId = supplier.id,
            partyName = supplier.companyName,
            phone = supplier.phone,
            fields = mapOf("Currency" to "CNY", "Status" to "RECEIVED"),
            status = CommunicationStatus.PARTIAL,
            balanceMinor = 102_000_00L,
            brand = CompanyBrandInfo(profile.companyName, phone = profile.phone),
            party = RecipientPartyInfo(supplier.id, supplier.supplierCode, supplier.companyName, supplier.phone, supplier.address),
            lineItems = lineItems
        )
        val poReq = UdreCommunicationOperationsAdapter.buildLayoutRequest(null, poDoc, CommunicationSettings(), "bn", appearance = appearance)
        val poTable = poReq.nodes.filterIsInstance<UdreTableBlockNode>().single()
        assertTrue("PO must include price/amount columns", poTable.columns.any { it.id == "total" || it.id == "rate" })
        val poPlan = UdrePaginationEngine.paginate(poReq, measurer)
        assertFalse(poPlan.metrics.hasAnyFooterOverlap)
        assertEquals(2, poPlan.metrics.totalTableRowsPlaced)

        val packingDoc = poDoc.copy(
            request = CommunicationRequest(CommunicationModule.PACKING, shipment.id),
            number = shipment.shipmentNumber,
            balanceMinor = null
        )
        val packReq = UdreCommunicationOperationsAdapter.buildLayoutRequest(null, packingDoc, CommunicationSettings(), "bn", appearance = appearance)
        val packTable = packReq.nodes.filterIsInstance<UdreTableBlockNode>().single()
        assertFalse("Packing list MUST hide rate/total price columns", packTable.columns.any { it.id == "rate" || it.id == "total" })
        val packPlan = UdrePaginationEngine.paginate(packReq, measurer)
        assertFalse(packPlan.metrics.hasAnyFooterOverlap)
    }

    @Test
    fun importOperationsAdapter_enforcesSupplierCurrencyOnly_forwarderZeroPrices_andMultiPageFifoLayers() {
        // 1. Company Internal PO (#21)
        val internalReq = UdreImportOperationsAdapter.buildCompanyInternalOrderRequest(
            null, poCny, poItems, products, supplier, profile, isBangla = true, appearance = appearance
        )
        assertFalse(UdrePaginationEngine.paginate(internalReq, measurer).metrics.hasAnyFooterOverlap)

        // 2. Supplier Commercial PO (#22) — STRICT foreign currency (CNY), ZERO BDT / ৳ leak!
        val supReq = UdreImportOperationsAdapter.buildSupplierCommercialOrderRequest(
            null, poCny, poItems, products, supplier, profile, cartons = cartons, appearance = appearance
        )
        val supTables = supReq.nodes.filterIsInstance<UdreTableBlockNode>()
        assertTrue("Supplier Commercial PO should render product + carton tables", supTables.size >= 2)
        val allSupCellTexts = supTables.flatMap { t -> t.rows.flatMap { r -> r.cells.map { it.primaryText + " " + (it.secondaryText ?: "") } } }
        assertTrue("Supplier Commercial PO must display foreign currency CNY/¥", allSupCellTexts.any { it.contains("CNY") || it.contains("¥") })
        assertFalse("Supplier Commercial PO must NEVER leak BDT/৳", allSupCellTexts.any { it.contains("৳") || it.contains("BDT") })
        assertFalse(UdrePaginationEngine.paginate(supReq, measurer).metrics.hasAnyFooterOverlap)

        // 3. Freight Forwarder Packing List (#23) — STRICT ZERO PRICES!
        val fwdReq = UdreImportOperationsAdapter.buildFreightForwarderPackingListRequest(
            null, poCny, poItems, products, supplier, profile, cartons = cartons, appearance = appearance
        )
        val fwdTables = fwdReq.nodes.filterIsInstance<UdreTableBlockNode>()
        assertTrue(fwdTables.isNotEmpty())
        fwdTables.forEach { tbl ->
            assertFalse("Forwarder packing list must NEVER have price/rate/amount columns", tbl.columns.any { it.id in setOf("rate", "total", "price", "amount") })
            val texts = tbl.rows.flatMap { r -> r.cells.map { it.primaryText + " " + (it.secondaryText ?: "") } }
            assertFalse("Forwarder packing list must NEVER leak currency/prices", texts.any { it.contains("৳") || it.contains("BDT") || it.contains("CNY") || it.contains("USD") })
        }
        assertFalse(UdrePaginationEngine.paginate(fwdReq, measurer).metrics.hasAnyFooterOverlap)

        // 4. Shipment Packing List (#26), CBM (#32), Landed Cost (#27), Warehouse Receiving (#28), Variance (#29), Damage (#30)
        val packPlan = UdrePaginationEngine.paginate(
            UdreImportOperationsAdapter.buildShipmentCartonReportRequest(null, shipment, cartons, products, supplier, profile, isCbmFocus = false, isBangla = true, appearance = appearance),
            measurer
        )
        val cbmPlan = UdrePaginationEngine.paginate(
            UdreImportOperationsAdapter.buildShipmentCartonReportRequest(null, shipment, cartons, products, null, profile, isCbmFocus = true, isBangla = false, appearance = appearance),
            measurer
        )
        val snapshots = listOf(
            LandedCostSnapshot("lcs-1", shipment.id, "prod-1", null, poCny.id, "poi-1", "Wireless Barcode Scanner", "বারকোড স্ক্যানার", "SKU-SCN", 58, 122_400_00L, 16_800_00L, 139_200_00L, 2_400_00L, baseMs, true),
            LandedCostSnapshot("lcs-2", shipment.id, "prod-2", null, poCny.id, "poi-2", "Thermal Printer 80mm", "থার্মাল প্রিন্টার", "SKU-PRT", 40, 108_000_00L, 16_000_00L, 124_000_00L, 3_100_00L, baseMs, true)
        )
        val costs = listOf(
            ImportCostItem("ic-1", shipment.id, "SEA_FREIGHT", "Sea Freight", 1_100_00L, "CNY", "17.0000", 18_700_00L, baseMs),
            ImportCostItem("ic-2", shipment.id, "CUSTOMS_DUTY", "Customs Duty", 22_500_00L, "BDT", "1.0000", 22_500_00L, baseMs)
        )
        val landedPlan = UdrePaginationEngine.paginate(
            UdreImportOperationsAdapter.buildLandedCostReportRequest(null, shipment, snapshots, costs, profile, isBangla = true, appearance = appearance),
            measurer
        )
        val wr = WarehouseReceipt("wr-1", "WR-2025-044", shipment.id, "wh-main", baseMs, ReceiptStatus.POSTED.name, "Md. Kamrul", true, true, "1 damaged, 1 missing", poCny.id)
        val wrItems = listOf(
            WarehouseReceiptItem("wri-1", wr.id, "ctn-1", "prod-1", null, poCny.id, "poi-1", 60, 58, damagedQuantity = 1, missingQuantity = 1, unitLandedCostMinor = 2_400_00L, goodQuantity = 58),
            WarehouseReceiptItem("wri-2", wr.id, "ctn-3", "prod-2", null, poCny.id, "poi-2", 40, 40, damagedQuantity = 0, missingQuantity = 0, unitLandedCostMinor = 3_100_00L, goodQuantity = 40)
        )
        val recvPlan = UdrePaginationEngine.paginate(
            UdreImportOperationsAdapter.buildReceivingOrDamageRequest(null, wr, shipment, wrItems, products, profile, isDamageClaim = false, isBangla = true, appearance = appearance),
            measurer
        )
        val dmgPlan = UdrePaginationEngine.paginate(
            UdreImportOperationsAdapter.buildReceivingOrDamageRequest(null, wr, shipment, wrItems, products, profile, isDamageClaim = true, isBangla = false, appearance = appearance),
            measurer
        )
        val varPlan = UdrePaginationEngine.paginate(
            UdreImportOperationsAdapter.buildCostVarianceRequest(null, shipment, 3_500_00L, 37_700_00L, 41_200_00L, "Port demurrage adjustment", profile, appearance = appearance),
            measurer
        )
        listOf(packPlan, cbmPlan, landedPlan, recvPlan, dmgPlan, varPlan).forEach {
            assertFalse(it.metrics.hasAnyFooterOverlap)
        }

        // 5. FIFO Cost Layers (#31) stress test: 32 layers -> clean multi-page pagination with zero drop!
        val manyLayers = (1..32).map { i ->
            InventoryCostLayer("icl-$i", if (i % 2 == 0) "prod-1" else "prod-2", null, "wh-main", shipment.id, shipment.shipmentNumber, wr.id, "WR-2025-%03d".format(i), 50, 25 + (i % 10), 2_400_00L + i * 10_00L, "CNY", 120_00L, "17.0000", 360_00L, baseMs, true)
        }
        val layerPlan = UdrePaginationEngine.paginate(
            UdreImportOperationsAdapter.buildInventoryCostLayerRequest(null, manyLayers, products, profile, appearance = appearance),
            measurer
        )
        assertTrue("32 FIFO layers must paginate across >= 2 pages", layerPlan.totalPages >= 2)
        assertEquals("All 32 FIFO layers + total row must be placed", 33, layerPlan.metrics.totalTableRowsPlaced)
        assertFalse(layerPlan.metrics.hasAnyFooterOverlap)
    }

    @Test
    fun inventoryOperationsAdapter_paginatesUnlimitedRows_withZeroTruncationOrOverlap() {
        val breakdown = InventoryValuationBreakdown(
            sellableValuationMinor = 336_100_00L,
            sellableQuantity = 371,
            damagedValuationMinor = 2_400_00L,
            damagedQuantity = 1,
            inTransitValuationMinor = 0L,
            inTransitQuantity = 0,
            totalValuationMinor = 338_500_00L,
            warehouseBreakdown = listOf(
                WarehouseValuationItem("wh-main", "Tejgaon Central Warehouse", 372, 371, 1, 336_100_00L),
                WarehouseValuationItem("wh-ctg", "Chattogram Port Transit Hub", 12, 12, 0, 28_800_00L)
            )
        )
        val valPlan = UdrePaginationEngine.paginate(
            UdreInventoryOperationsAdapter.buildValuationRequest(null, profile, breakdown, AppLanguage.BANGLA, CurrencyCode.BDT, ThemePreset.ROYAL_PURPLE, appearance),
            measurer
        )
        assertFalse(valPlan.metrics.hasAnyFooterOverlap)

        // 40 stock movements -> multi-page audit trail with zero drop
        val movements = (1..40).map { i ->
            StockMovementWithDetails(
                id = "sm-$i",
                movementNumber = "MOV-2025-%03d".format(i),
                warehouseId = "wh-main",
                warehouseName = "Tejgaon Central Warehouse",
                productId = if (i % 2 == 0) "prod-1" else "prod-2",
                productNameEn = if (i % 2 == 0) "Industrial Wireless Barcode Scanner Pro" else "80mm Thermal POS Receipt Printer",
                productNameBn = "পণ্য #$i",
                baseSku = "SKU-$i",
                variantId = null,
                variantSku = null,
                movementType = if (i % 3 == 0) "PURCHASE_RECEIPT" else "SALE_OUT",
                quantity = 5 + (i % 7),
                unitCostMinor = 2_400_00L,
                balanceAfterMovement = 100 + i,
                totalCostImpactMinor = 12_000_00L,
                referenceType = "INVOICE",
                referenceId = "ref-$i",
                purchaseOrderId = null,
                salesInvoiceId = "inv-$i",
                operatorName = "Store Admin",
                notes = null,
                createdAt = baseMs - i * 3_600_000L
            )
        }
        val movPlan = UdrePaginationEngine.paginate(
            UdreInventoryOperationsAdapter.buildMovementLedgerRequest(null, profile, movements, AppLanguage.BANGLA, CurrencyCode.BDT, ThemePreset.OCEAN_TEAL, appearance),
            measurer
        )
        assertTrue("40 movements must span >= 2 pages", movPlan.totalPages >= 2)
        assertEquals("All 40 movements must be rendered (zero drop)", 40, movPlan.metrics.totalTableRowsPlaced)
        assertFalse(movPlan.metrics.hasAnyFooterOverlap)

        // 28 reconciliation items -> multi-page reconciliation audit with zero truncation
        val recon = InventoryReconciliation(
            id = "rec-1",
            reconciliationNumber = "RECON-2025-011",
            warehouseId = "wh-main",
            status = "MATCHED",
            totalStockBalanceQty = 371,
            totalMovementQty = 371,
            totalFifoRemainingQty = 371,
            totalFifoValuationMinor = 336_100_00L,
            account1210BalanceMinor = 336_100_00L,
            quantityDiscrepancy = 0,
            valuationDiscrepancyMinor = 0L,
            notes = "5-way audit matched",
            createdAt = baseMs
        )
        val reconItems = (1..28).map { i ->
            InventoryReconciliationItemWithDetails(
                id = "iri-$i",
                reconciliationId = recon.id,
                productId = "prod-$i",
                productNameEn = "Reconciled Product Item #$i",
                productNameBn = "আইটেম #$i",
                baseSku = "SKU-REC-$i",
                variantId = null,
                variantSku = null,
                warehouseId = "wh-main",
                warehouseName = "Tejgaon Central Warehouse",
                stockBalanceQty = 20 + i,
                movementNetQty = 20 + i,
                fifoRemainingQty = 20 + i,
                fifoValuationMinor = (20 + i) * 1_000_00L,
                qtyMismatch = false,
                details = "Balanced"
            )
        }
        val recPlan = UdrePaginationEngine.paginate(
            UdreInventoryOperationsAdapter.buildReconciliationRequest(null, profile, recon, reconItems, AppLanguage.BANGLA, CurrencyCode.BDT, ThemePreset.SAGE_GREEN, appearance),
            measurer
        )
        assertTrue("28 reconciliation items must span >= 2 pages", recPlan.totalPages >= 2)
        assertEquals("All 28 reconciliation items must be placed", 28, recPlan.metrics.totalTableRowsPlaced)
        assertFalse(recPlan.metrics.hasAnyFooterOverlap)
    }

    @Test
    fun centralizedReportAdapter_migratesAll17Phase7OperationalReports_andLeavesPhase8Untouched() {
        assertEquals(17, UdreCentralizedReportAdapter.PHASE7_OPERATIONS_REPORT_IDS.size)
        assertEquals(34, UdreCentralizedReportAdapter.MIGRATED_REPORT_IDS.size)

        UdreCentralizedReportAdapter.PHASE7_OPERATIONS_REPORT_IDS.forEach { rptId ->
            assertTrue("Phase 7 must migrate $rptId", UdreCentralizedReportAdapter.supportsMigrated(rptId))
        }

        // Phase 8 Analytics reports must remain unmigrated until Phase 8
        listOf(
            "RPT-02-SALES-SUMMARY",
            "RPT-12-IMPORT-PROFITABILITY",
            "RPT-37-DAILY-SNAPSHOT",
            "RPT-45-STOCK-FORECAST"
        ).forEach { rptId ->
            assertFalse("Phase 8 report $rptId must NOT be marked migrated in Phase 7", UdreCentralizedReportAdapter.supportsMigrated(rptId))
        }
    }
}
