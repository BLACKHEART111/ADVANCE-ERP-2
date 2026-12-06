package com.pocketdev.advance_erp

import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.CentralizedPdfReportRegistry
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreCentralizedReportAdapter
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreImportVaultAdapter
import com.pocketdev.advance_erp.core.pdf.udre.layout.PureJvmUdreTextMeasurer
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreAtomicBlockNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePaginationEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableBlockNode
import com.pocketdev.advance_erp.core.security.UserRole
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.VaultExportExpenseRow
import com.pocketdev.advance_erp.core.util.VaultExportPackage
import com.pocketdev.advance_erp.core.util.VaultExportReceivableRow
import com.pocketdev.advance_erp.core.util.VaultExportScope
import com.pocketdev.advance_erp.core.util.VaultExportSummaryTotals
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.domain.model.AgingSummary
import com.pocketdev.advance_erp.domain.model.ExpectedRemainingProfitEstimate
import com.pocketdev.advance_erp.domain.model.ExpenseAllocationMode
import com.pocketdev.advance_erp.domain.model.ProductVaultRow
import com.pocketdev.advance_erp.domain.model.StockAgingBucket
import com.pocketdev.advance_erp.domain.model.VariantVaultRow
import com.pocketdev.advance_erp.domain.repository.CustomerWiseSalesItem
import com.pocketdev.advance_erp.domain.repository.ProductWiseSalesItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 8 JVM Parity, Role Guard, Real-Data Chart & Unlimited Pagination Verification Suite:
 * Verifies all 17 Phase 8 Analytics, Dashboard & Import Vault PDFs (completing 90/90 ERP PDFs on UDRE).
 */
class UdrePhase8MigrationParityTest {

    private val measurer = PureJvmUdreTextMeasurer()
    private val baseMs = 1_764_806_400_000L

    private val profile = BusinessProfile(
        id = "1",
        companyName = "ADVANCE ERP TRADING LTD.",
        tagline = "Import & Distribution",
        address = "Motijheel C/A, Dhaka-1000",
        phone = "+880 1711-000111",
        email = "exec@advanceerp.com",
        website = "advanceerp.com",
        taxNumber = "004519820-0101"
    )

    private val appearance = PdfAppearancePreferences(
        layoutDensity = PdfLayoutDensity.STANDARD,
        documentLanguage = PdfDocumentLanguage.BILINGUAL,
        hasExplicitLanguageOverride = true
    )

    private fun buildStressVaultPackage(variantCount: Int, expenseCount: Int, receivableCount: Int): VaultExportPackage {
        val aging = AgingSummary(
            bucketQuantities = mapOf(
                StockAgingBucket.DAYS_0_30 to 40,
                StockAgingBucket.DAYS_31_60 to 25,
                StockAgingBucket.DAYS_61_90 to 10
            ),
            bucketValuesMinor = mapOf(
                StockAgingBucket.DAYS_0_30 to 96_000_00L,
                StockAgingBucket.DAYS_31_60 to 62_000_00L,
                StockAgingBucket.DAYS_61_90 to 24_000_00L
            ),
            oldestAgeDays = 74
        )
        val est = ExpectedRemainingProfitEstimate(75, 182_000_00L, 260_000_00L, 78_000_00L, "Selling Price", baseMs, 0)
        val variants = (1..variantCount).map { i ->
            val v = VariantVaultRow(
                productId = "p-$i",
                variantId = "v-$i",
                sku = "SKU-V-$i",
                variantLabel = "Color $i / Std",
                uom = "PCS",
                purchaseOrderId = "po-1",
                shipmentId = "shp-1",
                receivedGoodQty = 20,
                netSoldQty = 12,
                returnedGoodQty = 0,
                returnedDamagedQty = 0,
                writeOffLossQty = 0,
                remainingGoodQty = 8,
                remainingInTransitTransferQty = 0,
                unitLandedCostMinor = 2_000_00L,
                netSalesRevenueMinor = 36_000_00L + i * 500_00L,
                cogsMinor = 24_000_00L,
                grossProfitMinor = 12_000_00L + i * 500_00L,
                grossMarginPercent = 33.3,
                inventoryLossMinor = 0L,
                directExpensesMinor = 1_500_00L,
                allocatedSharedOverheadMinor = 500_00L,
                attributedNetProfitMinor = 10_000_00L + i * 500_00L,
                netMarginPercent = 27.8,
                lockedInventoryCostMinor = 16_000_00L,
                sellThroughPercent = 60.0,
                profitContributionToProduct = null,
                profitContributionToParentScope = null,
                agingSummary = aging,
                expectedRemainingProfit = est
            )
            val p = ProductVaultRow(
                productId = "p-$i",
                productNameEn = "Import Vault Product #$i",
                productNameBn = "ইমপোর্ট ভল্ট পণ্য #$i",
                baseSku = "SKU-$i",
                uom = "PCS",
                variants = listOf(v),
                receivedGoodQty = 20,
                netSoldQty = 12,
                returnedGoodQty = 0,
                returnedDamagedQty = 0,
                writeOffLossQty = 0,
                remainingGoodQty = 8,
                remainingInTransitTransferQty = 0,
                averageUnitLandedCostMinor = 2_000_00L,
                netSalesRevenueMinor = v.netSalesRevenueMinor,
                cogsMinor = v.cogsMinor,
                grossProfitMinor = v.grossProfitMinor,
                grossMarginPercent = 33.3,
                inventoryLossMinor = 0L,
                directExpensesMinor = v.directExpensesMinor,
                allocatedSharedOverheadMinor = v.allocatedSharedOverheadMinor,
                attributedNetProfitMinor = v.attributedNetProfitMinor,
                netMarginPercent = 27.8,
                lockedInventoryCostMinor = v.lockedInventoryCostMinor,
                sellThroughPercent = 60.0,
                profitContributionToParentScope = null,
                agingSummary = aging,
                expectedRemainingProfit = est
            )
            p to v
        }
        val expenses = (1..expenseCount).map { i ->
            VaultExportExpenseRow("DIRECT", "exp-$i", "EXP-$i", baseMs, "Freight", "Port charge #$i", "Direct", "shp-1", 1_500_00L, "")
        }
        val receivables = (1..receivableCount).map { i ->
            VaultExportReceivableRow("INV-$i", baseMs, "Customer #$i", 20_000_00L, 12_000_00L, 8_000_00L, 14 + i, "")
        }
        return VaultExportPackage(
            scope = VaultExportScope.PORTFOLIO,
            titleEn = "Import Vault Executive Portfolio Profitability",
            titleBn = "ইমপোর্ট ভল্ট নির্বাহী পোর্টফোলিও মুনাফা বিশ্লেষণ",
            scopeReference = "PORTFOLIO-ALL-2025",
            currencyCode = "BDT",
            asOfMillis = baseMs,
            filterSummary = "All Shipments · Finalized + Provisional",
            assumptions = listOf("FIFO landed cost basis", "Shared overhead allocated by net revenue"),
            warnings = listOf("1 shipment has provisional customs entry"),
            totals = VaultExportSummaryTotals(
                totalInvestedCapitalMinor = 520_000_00L,
                lockedInventoryCapitalMinor = 182_000_00L,
                netSalesRevenueMinor = 480_000_00L,
                cogsMinor = 310_000_00L,
                grossProfitMinor = 170_000_00L,
                directAttributedExpensesMinor = 25_000_00L,
                allocatedSharedOverheadMinor = 12_000_00L,
                unallocatedSharedOverheadMinor = 3_000_00L,
                inventoryLossesMinor = 2_400_00L,
                attributedNetProfitMinor = 130_600_00L,
                attributableCashCollectedMinor = 395_000_00L,
                attributableReceivableMinor = 85_000_00L,
                unrecoveredCapitalMinor = 125_000_00L,
                unattributedRevenueMinor = 0L,
                unattributedCogsMinor = 0L,
                unattributedInventoryCostMinor = 0L,
                unattributedCollectionsMinor = 0L,
                openingDueReceivableMinor = 0L,
                nonMerchandiseAdditionalChargesMinor = 0L,
                expectedRemainingRevenueMinor = 260_000_00L,
                expectedRemainingGrossProfitMinor = 78_000_00L,
                missingPriceSkuCount = 0,
                profitLabel = "Attributed Net Profit",
                priceBasisLabel = "Current Selling Price",
                costFinalizationStatusLabel = "Provisional (1 pending)",
                hasPendingReceiving = false,
                expenseAllocationMode = ExpenseAllocationMode.ALLOCATED
            ),
            products = variants.map { it.first },
            variants = variants,
            salesAllocations = emptyList(),
            expenses = expenses,
            stockLayers = emptyList(),
            receivables = receivables,
            documentsIndex = emptyList(),
            shipmentsIncluded = emptyList(),
            purchaseOrdersIncluded = emptyList(),
            agingSummary = aging,
            businessProfile = profile,
            language = AppLanguage.BANGLA
        )
    }

    @Test
    fun importVaultAdapter_enforcesOwnerRoleGuard_eliminatesAllTakeDrops_andRendersRealCharts() {
        val pkg = buildStressVaultPackage(variantCount = 45, expenseCount = 25, receivableCount = 18)

        // Role guard must strictly block non-owner roles
        assertThrows(SecurityException::class.java) {
            UdreImportVaultAdapter.buildLayoutRequest(null, pkg, role = UserRole.SALES_OPERATOR)
        }

        val req = UdreImportVaultAdapter.buildLayoutRequest(
            context = null,
            pkg = pkg,
            role = UserRole.OWNER_ADMIN,
            themePreset = ThemePreset.ROYAL_PURPLE,
            appearance = appearance
        )
        // Must contain both real-data charts (Capital/Profit Comparison + Stock Aging Segmented Distribution)
        val chartNodes = req.nodes.filterIsInstance<UdreAtomicBlockNode>().filter { it.id.startsWith("template_c_chart_") }
        assertEquals("Import Vault with real totals & aging must emit 2 real-data charts", 2, chartNodes.size)

        // Verify ZERO .take(35)/.take(20)/.take(15) drops!
        val variantTable = req.nodes.filterIsInstance<UdreTableBlockNode>().first { it.id == "vault_products_variants" }
        assertEquals("All 45 variants must be included (no .take(35) drop)", 45, variantTable.rows.size)

        val regTable = req.nodes.filterIsInstance<UdreTableBlockNode>().first { it.id == "vault_register" }
        assertEquals("All 25 expenses + 18 receivables = 43 register rows (no .take(20)/.take(15) drop)", 43, regTable.rows.size)

        val plan = UdrePaginationEngine.paginate(req, measurer)
        assertTrue("45 variants + 43 register rows + recon must span >= 3 pages", plan.totalPages >= 3)
        assertFalse("Zero footer overlap across multi-page Import Vault", plan.metrics.hasAnyFooterOverlap)
    }

    @Test
    fun centralizedReportAdapter_migratesAll46RegistryReports_andBuildsRealDataChartsOnlyForPhase8() {
        assertEquals(12, UdreCentralizedReportAdapter.PHASE8_ANALYTICS_REPORT_IDS.size)
        assertEquals(46, UdreCentralizedReportAdapter.MIGRATED_REPORT_IDS.size)

        UdreCentralizedReportAdapter.PHASE8_ANALYTICS_REPORT_IDS.forEach { rptId ->
            assertTrue("Phase 8 must migrate $rptId", UdreCentralizedReportAdapter.supportsMigrated(rptId))
        }

        // Verify Bangla & English numeric parsing for chart extraction
        assertEquals(114500.0, UdreCentralizedReportAdapter.parseSignedNumeric("৳114,500.00")!!, 0.01)
        assertEquals(-147500.0, UdreCentralizedReportAdapter.parseSignedNumeric("-৳147,500.00")!!, 0.01)
        assertEquals(45400.0, UdreCentralizedReportAdapter.parseSignedNumeric("৳ ৪৫,৪০০.০০")!!, 0.01)
        assertNull(UdreCentralizedReportAdapter.parseSignedNumeric(""))

        // Daily Business Snapshot (RPT-37-DAILY-SNAPSHOT) -> Template C with real-data COMPARISON_PAIR chart
        val snapReport = CentralizedPdfReportRegistry.buildDailyBusinessSnapshotReport(
            dateMillis = baseMs,
            totalSalesMinor = 64_500_00L,
            totalPurchasesMinor = 255_000_00L,
            totalCollectionsMinor = 25_000_00L,
            totalPaymentsMinor = 153_000_00L,
            totalExpensesMinor = 19_500_00L,
            netCashFlowMinor = -147_500_00L,
            dailyProfitMinor = 25_000_00L,
            closingCashBankMinor = 500_000_00L,
            closingArMinor = 64_500_00L,
            closingApMinor = 150_000_00L,
            closingInventoryMinor = 336_100_00L,
            isBangla = true,
            includeProfit = true
        )
        val snapReq = UdreCentralizedReportAdapter.buildLayoutRequest(null, snapReport, profile, ThemePreset.OCEAN_TEAL, appearance)
        val snapCharts = snapReq.nodes.filterIsInstance<UdreAtomicBlockNode>().filter { it.id.startsWith("template_c_chart_") }
        assertEquals("Daily Snapshot with real metrics must include 1 comparison chart", 1, snapCharts.size)
        assertFalse(UdrePaginationEngine.paginate(snapReq, measurer).metrics.hasAnyFooterOverlap)

        // Top Selling Products (RPT-41-TOP-SELLING-PRODUCTS) -> Template C with HORIZONTAL_BAR chart
        val prodSales = listOf(
            ProductWiseSalesItem("p1", "Wireless Barcode Scanner", "বারকোড স্ক্যানার", "SKU-1", 40, 152_000_00L, 96_000_00L, 56_000_00L),
            ProductWiseSalesItem("p2", "Thermal POS Printer", "থার্মাল প্রিন্টার", "SKU-2", 25, 122_500_00L, 77_500_00L, 45_000_00L),
            ProductWiseSalesItem("p3", "Steel Flask 750ml", "ফ্লাস্ক", "SKU-3", 60, 48_000_00L, 28_800_00L, 19_200_00L)
        )
        val topProdReport = CentralizedPdfReportRegistry.buildTopSellingProductsReport(prodSales, isBangla = true)
        val topProdReq = UdreCentralizedReportAdapter.buildLayoutRequest(null, topProdReport, profile, ThemePreset.ROYAL_PURPLE, appearance)
        val topProdCharts = topProdReq.nodes.filterIsInstance<UdreAtomicBlockNode>().filter { it.id.startsWith("template_c_chart_") }
        assertEquals("Top Products with real rows must include 1 bar chart", 1, topProdCharts.size)
        assertFalse(UdrePaginationEngine.paginate(topProdReq, measurer).metrics.hasAnyFooterOverlap)

        // Real-data-only invariant: empty dataset MUST emit ZERO charts!
        val emptyCustReport = CentralizedPdfReportRegistry.buildTopCustomersRevenueReport(emptyList<CustomerWiseSalesItem>(), isBangla = true)
        val emptyReq = UdreCentralizedReportAdapter.buildLayoutRequest(null, emptyCustReport, profile, ThemePreset.GRAPHITE, appearance)
        val emptyCharts = emptyReq.nodes.filterIsInstance<UdreAtomicBlockNode>().filter { it.id.startsWith("template_c_chart_") }
        assertEquals("Empty analytics dataset must NEVER fabricate charts", 0, emptyCharts.size)
        assertFalse(UdrePaginationEngine.paginate(emptyReq, measurer).metrics.hasAnyFooterOverlap)
    }
}
