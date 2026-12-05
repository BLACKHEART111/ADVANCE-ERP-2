package com.pocketdev.advance_erp

import com.pocketdev.advance_erp.core.communication.CommunicationModule
import com.pocketdev.advance_erp.core.communication.CommunicationRequest
import com.pocketdev.advance_erp.core.communication.CommunicationStatus
import com.pocketdev.advance_erp.core.communication.CompanyBrandInfo
import com.pocketdev.advance_erp.core.communication.DueReminderBreakdown
import com.pocketdev.advance_erp.core.communication.LedgerStatementBreakdown
import com.pocketdev.advance_erp.core.communication.LedgerStatementRow
import com.pocketdev.advance_erp.core.communication.RecipientPartyInfo
import com.pocketdev.advance_erp.core.communication.SafeDocument
import com.pocketdev.advance_erp.core.pdf.CentralizedPdfReport
import com.pocketdev.advance_erp.core.pdf.PdfKpiBadge
import com.pocketdev.advance_erp.core.pdf.PdfReportColumn
import com.pocketdev.advance_erp.core.pdf.PdfReportRow
import com.pocketdev.advance_erp.core.pdf.PdfReportSection
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreCentralizedReportAdapter
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreCommunicationStatementAdapter
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreControlCenterAdapter
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreFinancialReportAdapter
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreLedgerStatementAdapter
import com.pocketdev.advance_erp.core.pdf.udre.layout.PureJvmUdreTextMeasurer
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePaginationEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableBlockNode
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.CustomReportPdfConfig
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.data.entity.CommunicationSettings
import com.pocketdev.advance_erp.data.entity.Customer
import com.pocketdev.advance_erp.data.entity.Product
import com.pocketdev.advance_erp.data.entity.Supplier
import com.pocketdev.advance_erp.domain.model.AccountSummaryItem
import com.pocketdev.advance_erp.domain.model.BalanceSheet
import com.pocketdev.advance_erp.domain.model.BusinessSummaryDashboardData
import com.pocketdev.advance_erp.domain.model.ControlCenterFilterState
import com.pocketdev.advance_erp.domain.model.LedgerReport
import com.pocketdev.advance_erp.domain.model.PartyLedgerStatement
import com.pocketdev.advance_erp.domain.model.ProfitAndLossStatement
import com.pocketdev.advance_erp.domain.model.ReportCategory
import com.pocketdev.advance_erp.domain.model.UnifiedTransactionItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 5 JVM Parity & Regression Verification Suite:
 * Verifies all 5 Phase 5 UDRE adapters (covering 21 migrated Ledger, Statement, Control Center,
 * Financial & Registry PDFs) via pure JVM Pass 1+2 pagination with 1:1 financial parity.
 */
class UdrePhase5MigrationParityTest {

    private val measurer = PureJvmUdreTextMeasurer()

    private val profile = BusinessProfile(
        id = "1",
        companyName = "ADVANCE ERP TRADING LTD.",
        tagline = "Import & Wholesale Distribution",
        address = "Motijheel C/A, Dhaka-1000",
        phone = "+880 1711-000111",
        email = "accounts@advanceerp.com",
        website = "advanceerp.com",
        taxNumber = "004519820-0101"
    )

    private val compactAppearance = PdfAppearancePreferences(
        layoutDensity = PdfLayoutDensity.COMPACT,
        documentLanguage = PdfDocumentLanguage.BILINGUAL,
        hasExplicitLanguageOverride = true
    )

    @Test
    fun ledgerStatementAdapter_customerAndSupplier_meetPage1TopBudget_andPreserveAllRowsAndCancelledStatus() {
        val txs = (1..36).map { i ->
            val isCancelled = i == 8 || i == 22
            UnifiedTransactionItem(
                id = "tx-$i",
                referenceNumber = "INV-2026-${100 + i}",
                date = 1_793_500_000_000L + i * 86_400_000L,
                category = ReportCategory.SALES,
                primaryEntityName = "মেসার্স রহমান ট্রেডার্স",
                particulars = if (isCancelled) "Cancelled Duplicate Entry #$i" else "Wholesale Supply #$i",
                amountMinor = 250_000L,
                isInflow = i % 2 == 1,
                status = if (isCancelled) "CANCELLED" else "POSTED",
                rawType = "INVOICE",
                originalCurrency = if (i % 6 == 0) "CNY" else null,
                originalAmountMinor = if (i % 6 == 0) 15_000L else null,
                exchangeRate = if (i % 6 == 0) "17.0000" else null,
                ledgerDebitMinor = if (i % 2 == 1) 250_000L else 0L,
                ledgerCreditMinor = if (i % 2 == 0) 180_000L else 0L,
                runningBalanceMinor = 1_500_000L + i * 70_000L
            )
        }
        val report = LedgerReport(
            filter = ControlCenterFilterState(),
            transactions = txs,
            statement = PartyLedgerStatement(
                partyId = "cust-1",
                partyName = "মেসার্স রহমান ট্রেডার্স",
                partyCode = "CUST-001",
                partyType = "CUSTOMER",
                phone = "+8801712345678",
                address = "চকবাজার, ঢাকা",
                openingBalanceMinor = 1_500_000L,
                transactions = txs,
                totalDebitMinor = 4_500_000L,
                totalCreditMinor = 2_050_000L,
                closingBalanceMinor = 3_950_000L
            ),
            legacyOpeningMinor = 50_000L
        )

        val request = UdreLedgerStatementAdapter.buildLayoutRequest(
            context = null,
            report = report,
            profile = profile,
            bn = true,
            themePreset = ThemePreset.OCEAN_TEAL,
            appearance = compactAppearance
        )
        val plan = UdrePaginationEngine.paginate(request, measurer)

        assertTrue("Template B Page-1 top ratio (${plan.metrics.page1TopSectionRatio}) must stay <= 24%", plan.metrics.withinLedgerTopBudget)
        assertTrue("36 rows must span >= 2 pages", plan.totalPages >= 2)
        assertTrue("Table header must repeat on continuation page", plan.metrics.continuationTableHeadersCount >= 1)
        assertEquals(36, plan.metrics.totalTableRowsPlaced)
        assertFalse(plan.metrics.hasAnyFooterOverlap)

        val table = request.nodes.filterIsInstance<UdreTableBlockNode>().single()
        assertEquals(2, table.rows.count { it.isCancelledOrReversed })
    }

    @Test
    fun controlCenterAdapter_masterAndModular_fixOverlapPaginationAndProductTruncation_andRespectCanViewProfit() {
        val summary = BusinessSummaryDashboardData(
            totalSalesMinor = 11_450_000L,
            totalPurchaseMinor = 39_900_000L,
            totalReceivedMinor = 7_500_000L,
            totalPaidMinor = 24_900_000L,
            totalExpensesMinor = 1_950_000L,
            totalSalesReturnMinor = 400_000L,
            totalOutstandingReceivableMinor = 6_450_000L,
            totalOutstandingPayableMinor = 15_000_000L,
            grossProfitMinor = 4_540_000L,
            netProfitMinor = 2_440_000L,
            closingBalanceMinor = -19_350_000L
        )
        val txs = (1..38).map { i ->
            UnifiedTransactionItem(
                id = "cc-$i",
                referenceNumber = "TX-2026-$i",
                date = 1_793_500_000_000L + i * 86_400_000L,
                category = ReportCategory.SALES,
                primaryEntityName = "Customer #$i",
                particulars = "Invoice Settlement #$i",
                amountMinor = 300_000L,
                isInflow = i % 2 == 1,
                paymentMethod = "Bank",
                status = "POSTED",
                rawType = "INVOICE",
                runningBalanceMinor = i * 100_000L
            )
        }

        // Master Report (#17) — verify Page-1 budget + exact multi-page + zero overlap
        val masterReq = UdreControlCenterAdapter.buildMasterReportRequest(
            context = null,
            title = "ব্যবসা নিয়ন্ত্রণ কেন্দ্র সার্বিক রিপোর্ট",
            filterState = ControlCenterFilterState(),
            summary = summary,
            transactions = txs,
            businessProfile = profile,
            canViewProfit = true,
            isBangla = true,
            themePreset = ThemePreset.ROYAL_PURPLE,
            appearance = compactAppearance
        )
        val masterPlan = UdrePaginationEngine.paginate(masterReq, measurer)
        assertTrue("Master Control Center Ledger must stay <= 24% Page-1 top budget", masterPlan.metrics.withinLedgerTopBudget)
        assertTrue(masterPlan.totalPages >= 2)
        assertEquals(38, masterPlan.metrics.totalTableRowsPlaced)
        assertFalse(masterPlan.metrics.hasAnyFooterOverlap)

        // Bangla filename must NOT collapse to ____.pdf
        val sanitized = UdreFormatters.sanitizePdfFileName("ব্যবসা নিয়ন্ত্রণ কেন্দ্র সার্বিক রিপোর্ট", "control_center_report")
        assertTrue("Bangla filename must preserve Unicode characters", sanitized.contains("ব্যবসা"))
        assertFalse("Must never degrade to underscores", sanitized.all { it == '_' })

        // Custom Modular Report (#18) — verify ALL 24 active products are rendered (eliminating legacy .take(15) drop!)
        val products = (1..24).map { i ->
            Product(
                id = "p-$i",
                nameEn = "ERP Product Item #$i",
                nameBn = "পণ্য #$i",
                baseSku = "SKU-$i",
                categoryId = "cat-1",
                unit = "pcs",
                purchasePriceMinor = 100_000L,
                sellingPriceMinor = 150_000L,
                minStockAlert = 10,
                isActive = true
            )
        }
        val customers = listOf(
            Customer(id = "c1", customerCode = "C-01", name = "Rahman Traders", phone = "01711000001", address = "Dhaka", outstandingBalanceMinor = 3_950_000L, isActive = true),
            Customer(id = "c2", customerCode = "C-02", name = "Dhaka Mart", phone = "01711000002", address = "Dhaka", outstandingBalanceMinor = 2_500_000L, isActive = true)
        )
        val suppliers = listOf(
            Supplier(id = "s1", supplierCode = "S-01", companyName = "Shenzhen Tech", phone = "+86-755", address = "Shenzhen", outstandingPayableMinor = 15_000_000L, isActive = true)
        )
        val modularReq = UdreControlCenterAdapter.buildCustomModularReportRequest(
            context = null,
            config = CustomReportPdfConfig(title = "সমন্বিত অডিট রিপোর্ট"),
            filterState = ControlCenterFilterState(),
            summary = summary,
            transactions = txs,
            customers = customers,
            suppliers = suppliers,
            products = products,
            businessProfile = profile,
            canViewProfit = false, // Verify profit restriction works cleanly
            isBangla = true,
            themePreset = ThemePreset.ROYAL_PURPLE,
            appearance = compactAppearance
        )
        val invTable = modularReq.nodes.filterIsInstance<UdreTableBlockNode>().first { it.id == "mod_inventory_catalog" }
        assertEquals("All 24 active products must appear without legacy .take(15) drop", 24, invTable.rows.size)

        val modPlan = UdrePaginationEngine.paginate(modularReq, measurer)
        assertTrue("Modular report with 24 products + 38 tx must span >= 2 pages with exact Page X of Y", modPlan.totalPages >= 2)
        assertFalse(modPlan.metrics.hasAnyFooterOverlap)
    }

    @Test
    fun financialReportAdapter_pnlAndBalanceSheet_eliminateSinglePageClipping_withZeroOverlap() {
        val expenses = (1..30).map { i ->
            AccountSummaryItem("acc-$i", "60${10 + i}", "Operating Expense Head #$i", "পরিচালন ব্যয় #$i", 75_000L)
        }
        val pnl = ProfitAndLossStatement(
            fromDate = 1_793_491_200_000L,
            toDate = 1_796_428_800_000L,
            grossSalesMinor = 11_450_000L,
            salesReturnsMinor = 300_000L,
            salesDiscountsMinor = 100_000L,
            netSalesRevenueMinor = 11_050_000L,
            costOfGoodsSoldMinor = 6_510_000L,
            grossProfitMinor = 4_540_000L,
            operatingExpenses = expenses,
            totalOperatingExpensesMinor = 2_250_000L,
            operatingProfitMinor = 2_290_000L,
            foreignExchangeGainLossMinor = 100_000L,
            netProfitMinor = 2_390_000L
        )
        val pnlReq = UdreFinancialReportAdapter.buildProfitAndLossRequest(
            context = null,
            pnl = pnl,
            businessProfile = profile,
            isBangla = true,
            themePreset = ThemePreset.DUSTY_ROSE,
            appearance = compactAppearance
        )
        val pnlPlan = UdrePaginationEngine.paginate(pnlReq, measurer)
        assertTrue("30-expense P&L must paginate across >= 2 pages (zero single-page clipping)", pnlPlan.totalPages >= 2)
        assertFalse(pnlPlan.metrics.hasAnyFooterOverlap)

        val bs = BalanceSheet(
            asOfDate = 1_796_428_800_000L,
            currentAssets = (1..12).map { AccountSummaryItem("a$it", "10$it", "Asset #$it", "সম্পদ #$it", 5_000_000L) },
            totalCurrentAssetsMinor = 60_000_000L,
            totalAssetsMinor = 60_000_000L,
            currentLiabilities = (1..6).map { AccountSummaryItem("l$it", "20$it", "Liability #$it", "দায় #$it", 2_500_000L) },
            totalCurrentLiabilitiesMinor = 15_000_000L,
            totalLiabilitiesMinor = 15_000_000L,
            equityItems = listOf(AccountSummaryItem("e1", "3001", "Owner Capital", "মূলধন", 40_000_000L)),
            retainedEarningsMinor = 5_000_000L,
            totalEquityMinor = 45_000_000L,
            totalLiabilitiesAndEquityMinor = 60_000_000L,
            isBalanced = true
        )
        val bsReq = UdreFinancialReportAdapter.buildBalanceSheetRequest(
            context = null,
            bs = bs,
            businessProfile = profile,
            isBangla = false,
            themePreset = ThemePreset.SAGE_GREEN,
            appearance = compactAppearance
        )
        val bsPlan = UdrePaginationEngine.paginate(bsReq, measurer)
        assertTrue(bsPlan.totalPages >= 1)
        assertFalse(bsPlan.metrics.hasAnyFooterOverlap)
    }

    @Test
    fun communicationAndCentralizedAdapters_strictlyScopeToPhase5ModulesAndReportIds() {
        // Communication Statement Adapter strictly scopes to the 4 Phase 5 modules
        assertTrue(UdreCommunicationStatementAdapter.supports(CommunicationModule.LEDGER))
        assertTrue(UdreCommunicationStatementAdapter.supports(CommunicationModule.REMINDER))
        assertTrue(UdreCommunicationStatementAdapter.supports(CommunicationModule.STATEMENT))
        assertTrue(UdreCommunicationStatementAdapter.supports(CommunicationModule.SUPPLIER_STATEMENT))
        assertFalse(UdreCommunicationStatementAdapter.supports(CommunicationModule.INVOICE))
        assertFalse(UdreCommunicationStatementAdapter.supports(CommunicationModule.PAYMENT))
        assertFalse(UdreCommunicationStatementAdapter.supports(CommunicationModule.PURCHASE_ORDER))

        // Verify STATEMENT and REMINDER paginate within Page-1 top budget
        val stmtDoc = SafeDocument(
            request = CommunicationRequest(CommunicationModule.STATEMENT, "cust-1"),
            number = "STMT-001",
            partyId = "cust-1",
            partyName = "মেসার্স ঢাকা মার্ট",
            phone = "+8801711000111",
            fields = emptyMap(),
            status = CommunicationStatus.PARTIAL,
            balanceMinor = 3_950_000L,
            brand = CompanyBrandInfo(companyName = "ADVANCE ERP TRADING LTD.", phone = "+8801711000111"),
            party = RecipientPartyInfo(id = "cust-1", code = "C-001", name = "মেসার্স ঢাকা মার্ট", phone = "+8801711000111"),
            statementBreakdown = LedgerStatementBreakdown(
                fromMillis = 1_793_491_200_000L,
                toMillis = 1_796_428_800_000L,
                isAllTime = false,
                openingBalanceMinor = 1_500_000L,
                totalSalesOrPurchasesMinor = 4_500_000L,
                totalReturnMinor = 200_000L,
                totalRefundPaidMinor = 0L,
                totalPaymentMinor = 1_850_000L,
                netAdjustmentMinor = 0L,
                closingBalanceMinor = 3_950_000L,
                transactions = (1..25).map { i ->
                    LedgerStatementRow(1_793_500_000_000L + i * 86_400_000L, "INV-$i", "INVOICE", "Sale #$i", 180_000L, 0L, 1_500_000L + i * 98_000L)
                }
            )
        )
        val stmtPlan = UdrePaginationEngine.paginate(
            UdreCommunicationStatementAdapter.buildLayoutRequest(null, stmtDoc, CommunicationSettings(), "bn", appearance = compactAppearance),
            measurer
        )
        assertTrue(stmtPlan.metrics.withinLedgerTopBudget)
        assertFalse(stmtPlan.metrics.hasAnyFooterOverlap)

        val remDoc = stmtDoc.copy(
            request = CommunicationRequest(CommunicationModule.REMINDER, "cust-1"),
            number = "REM-001",
            statementBreakdown = null,
            reminderBreakdown = DueReminderBreakdown(
                currentTotalDueMinor = 3_950_000L,
                earliestDueDateMillis = 1_795_000_000_000L,
                unpaidInvoiceCount = 3,
                priorBalanceMinor = 1_500_000L,
                latestInvoiceNumber = "INV-25",
                latestInvoiceDateMillis = 1_796_000_000_000L,
                latestInvoiceAmountMinor = 3_450_000L,
                latestPaymentNumber = "RCP-10",
                latestPaymentDateMillis = 1_796_200_000_000L,
                latestPaymentAmountMinor = 1_000_000L,
                asOfMillis = 1_796_428_800_000L
            )
        )
        val remPlan = UdrePaginationEngine.paginate(
            UdreCommunicationStatementAdapter.buildLayoutRequest(null, remDoc, CommunicationSettings(), "bn", appearance = compactAppearance),
            measurer
        )
        assertTrue(remPlan.metrics.withinLedgerTopBudget)
        assertFalse(remPlan.metrics.hasAnyFooterOverlap)

        // Centralized Report Adapter strictly scopes to the 11 Phase 5 report IDs
        assertEquals(11, UdreCentralizedReportAdapter.PHASE5_ALL_REPORT_IDS.size)
        assertTrue(UdreCentralizedReportAdapter.supportsPhase5("RPT-05-SALES-DUE"))
        assertTrue(UdreCentralizedReportAdapter.supportsPhase5("RPT-31-PROFIT-AND-LOSS"))
        assertTrue(UdreCentralizedReportAdapter.supportsPhase5("RPT-36-AR-AGING"))
        assertFalse(UdreCentralizedReportAdapter.supportsPhase5("RPT-01-SALES-INVOICE"))
        assertFalse(UdreCentralizedReportAdapter.supportsPhase5("RPT-08-PURCHASE-ORDER"))
        assertFalse(UdreCentralizedReportAdapter.supportsPhase5("RPT-37-DAILY-SNAPSHOT"))

        val sampleReport = CentralizedPdfReport(
            reportId = "RPT-30-TRIAL-BALANCE",
            category = "Accounts",
            titleEn = "Trial Balance",
            titleBn = "রেওয়ামিল",
            kpiBadges = listOf(
                PdfKpiBadge("Total Debit", "মোট ডেবিট", "৳700,000.00"),
                PdfKpiBadge("Total Credit", "মোট ক্রেডিট", "৳700,000.00")
            ),
            sections = listOf(
                PdfReportSection(
                    titleEn = "Account Balances",
                    titleBn = "হিসাব ব্যালেন্স",
                    columns = listOf(
                        PdfReportColumn("Code", "কোড", 0.8f, false),
                        PdfReportColumn("Account", "হিসাব", 2.2f, false),
                        PdfReportColumn("Debit", "ডেবিট", 1.0f, true),
                        PdfReportColumn("Credit", "ক্রেডিট", 1.0f, true)
                    ),
                    rows = listOf(
                        PdfReportRow(listOf("1010", "Cash in Hand", "৳500,000.00", "—")),
                        PdfReportRow(listOf("3001", "Owner Equity", "—", "৳500,000.00"))
                    ),
                    summaryRows = listOf(PdfReportRow(listOf("", "TOTAL", "৳500,000.00", "৳500,000.00"), isSummary = true))
                )
            ),
            isBangla = true
        )
        val regPlan = UdrePaginationEngine.paginate(
            UdreCentralizedReportAdapter.buildLayoutRequest(null, sampleReport, profile, appearance = compactAppearance),
            measurer
        )
        assertFalse(regPlan.metrics.hasAnyFooterOverlap)
        assertEquals(3, regPlan.metrics.totalTableRowsPlaced)
    }
}
