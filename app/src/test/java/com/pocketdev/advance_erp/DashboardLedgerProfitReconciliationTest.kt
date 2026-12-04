package com.pocketdev.advance_erp

import com.pocketdev.advance_erp.core.engine.LedgerReportEngine
import com.pocketdev.advance_erp.data.dao.AccountingDao
import com.pocketdev.advance_erp.data.dao.CustomerDao
import com.pocketdev.advance_erp.data.dao.CustomerPaymentDao
import com.pocketdev.advance_erp.data.dao.ExpenseDao
import com.pocketdev.advance_erp.data.dao.InventoryCostLayerDao
import com.pocketdev.advance_erp.data.dao.ProductDao
import com.pocketdev.advance_erp.data.dao.PurchaseOrderDao
import com.pocketdev.advance_erp.data.dao.SalesDao
import com.pocketdev.advance_erp.data.dao.SalesReturnDao
import com.pocketdev.advance_erp.data.dao.StockBalanceDao
import com.pocketdev.advance_erp.data.dao.StockItemOverview
import com.pocketdev.advance_erp.data.dao.StockMovementDao
import com.pocketdev.advance_erp.data.dao.StockMovementWithDetails
import com.pocketdev.advance_erp.data.dao.SupplierDao
import com.pocketdev.advance_erp.data.dao.SupplierPaymentDao
import com.pocketdev.advance_erp.data.entity.ChartOfAccount
import com.pocketdev.advance_erp.data.entity.CustomerPayment
import com.pocketdev.advance_erp.data.entity.ExpenseVoucher
import com.pocketdev.advance_erp.data.entity.JournalEntry
import com.pocketdev.advance_erp.data.entity.JournalLine
import com.pocketdev.advance_erp.data.entity.PurchaseOrder
import com.pocketdev.advance_erp.data.entity.SalesInvoice
import com.pocketdev.advance_erp.data.entity.SalesReturn
import com.pocketdev.advance_erp.data.entity.SupplierPayment
import com.pocketdev.advance_erp.data.repository.DashboardRepositoryImpl
import com.pocketdev.advance_erp.domain.model.ControlCenterFilterState
import com.pocketdev.advance_erp.domain.model.DateRangeOption
import com.pocketdev.advance_erp.domain.model.ReportCategory
import com.pocketdev.advance_erp.domain.model.UnifiedTransactionItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy
import java.time.LocalDate
import java.time.ZoneId

class DashboardLedgerProfitReconciliationTest {

    private inline fun <reified T> unsupportedProxy(): T =
        Proxy.newProxyInstance(
            T::class.java.classLoader,
            arrayOf(T::class.java)
        ) { _, method, _ ->
            throw UnsupportedOperationException("Unexpected DAO call: ${method.name}")
        } as T

    private fun dayMillis(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        LocalDate.of(year, month, day)
            .atTime(hour, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    @Test
    fun dashboardGrossProfit_reconcilesWithLedgerGrossAndNetProfitRules() = runBlocking {
        val startDate = dayMillis(2026, 11, 1, 0)
        val endDate = dayMillis(2026, 12, 4, 23)
        val txDate1 = dayMillis(2026, 11, 15, 10)
        val txDate2 = dayMillis(2026, 11, 20, 14)
        val txDate3 = dayMillis(2026, 12, 1, 16)

        // 1. Active invoices with fractional FIFO COGS and non-zero additionalCharges (taxMinor)
        val activeInv1 = SalesInvoice(
            id = "inv-1",
            invoiceNumber = "INV-001",
            customerId = "cust-1",
            customerName = "Rahim",
            warehouseId = "wh-1",
            warehouseName = "Main",
            status = "PAID",
            subtotalMinor = 8_000_00L,
            discountMinor = 200_00L,
            taxMinor = 350_00L, // Additional charge
            totalAmountMinor = 8_150_00L,
            paidAmountMinor = 8_150_00L,
            dueAmountMinor = 0L,
            totalCogsMinor = 4_912_34L,
            invoiceDate = txDate1,
            isPosted = true,
            createdAt = txDate1
        )
        val activeInv2 = SalesInvoice(
            id = "inv-2",
            invoiceNumber = "INV-002",
            customerId = "cust-1",
            customerName = "Rahim",
            warehouseId = "wh-1",
            warehouseName = "Main",
            status = "POSTED",
            subtotalMinor = 5_000_00L,
            discountMinor = 0L,
            taxMinor = 150_00L, // Additional charge
            totalAmountMinor = 5_150_00L,
            paidAmountMinor = 0L,
            dueAmountMinor = 5_150_00L,
            totalCogsMinor = 3_111_44L,
            invoiceDate = txDate3,
            isPosted = true,
            createdAt = txDate3
        )
        // Cancelled posted invoice: Dashboard must exclude it just like Ledger reversal offsets it
        val cancelledInv = SalesInvoice(
            id = "inv-cancelled",
            invoiceNumber = "INV-003",
            customerId = "cust-1",
            customerName = "Rahim",
            warehouseId = "wh-1",
            warehouseName = "Main",
            status = "CANCELLED",
            subtotalMinor = 1_500_00L,
            discountMinor = 0L,
            taxMinor = 75_00L,
            totalAmountMinor = 1_575_00L,
            paidAmountMinor = 0L,
            dueAmountMinor = 0L,
            totalCogsMinor = 915_25L,
            invoiceDate = txDate2,
            isPosted = true,
            cancelledAt = txDate2 + 1_000L,
            createdAt = txDate2,
            updatedAt = txDate2 + 1_000L
        )
        val allInvoices = listOf(activeInv1, activeInv2, cancelledInv)

        // 2. Sales return
        val salesReturn = SalesReturn(
            id = "ret-1",
            returnNumber = "SR-001",
            invoiceId = activeInv1.id,
            invoiceNumber = activeInv1.invoiceNumber,
            customerId = "cust-1",
            customerName = "Rahim",
            warehouseId = "wh-1",
            totalReturnAmountMinor = 1_000_00L,
            totalCogsReversalMinor = 600_00L,
            refundOption = "CUSTOMER_CREDIT",
            returnDate = txDate2,
            isPosted = true,
            createdAt = txDate2
        )

        // 3. Operating expenses: one active, one reversed
        val activeExpense = ExpenseVoucher(
            id = "exp-1",
            voucherNumber = "EXP-001",
            category = "RENT_UTILITIES",
            descriptionEn = "Office Rent",
            descriptionBn = "অফিস ভাড়া",
            amountMinor = 1_200_00L,
            bdtAmountMinor = 1_200_00L,
            paymentAccountId = "coa-1010",
            expenseAccountId = "coa-5110",
            voucherDate = txDate3,
            isPosted = true,
            isReversed = false,
            createdAt = txDate3
        )
        val reversedExpense = activeExpense.copy(
            id = "exp-rev",
            voucherNumber = "EXP-002",
            bdtAmountMinor = 500_00L,
            amountMinor = 500_00L,
            isReversed = true,
            reversalJournalEntryId = "je-exp-rev"
        )
        val allExpenses = listOf(activeExpense, reversedExpense)

        // 4. Customer payments: one active, one voided
        val activePayment = CustomerPayment(
            id = "pay-1",
            paymentNumber = "CP-001",
            customerId = "cust-1",
            customerName = "Rahim",
            amountMinor = 8_150_00L,
            paymentDate = txDate1,
            isPosted = true,
            isVoided = false,
            createdAt = txDate1
        )
        val voidedPayment = CustomerPayment(
            id = "pay-void",
            paymentNumber = "CP-002",
            customerId = "cust-1",
            customerName = "Rahim",
            amountMinor = 2_000_00L,
            paymentDate = txDate2,
            isPosted = true,
            isVoided = true,
            voidedAt = txDate2 + 1_000L,
            createdAt = txDate2
        )
        val allPayments = listOf(activePayment, voidedPayment)

        val productDao = object : ProductDao by unsupportedProxy() {
            override fun getProductCount(): Flow<Int> = flowOf(1)
        }
        val customerDao = object : CustomerDao by unsupportedProxy() {
            override fun getTotalReceivableMinor(): Flow<Long> = flowOf(5_150_00L)
            override fun getCustomerCount(): Flow<Int> = flowOf(1)
        }
        val supplierDao = object : SupplierDao by unsupportedProxy() {
            override fun getTotalPayableMinor(): Flow<Long> = flowOf(0L)
            override fun getSupplierCount(): Flow<Int> = flowOf(0)
        }
        val stockBalanceDao = object : StockBalanceDao by unsupportedProxy() {
            override fun getLowStockItems(): Flow<List<StockItemOverview>> = flowOf(emptyList())
        }
        val stockMovementDao = object : StockMovementDao by unsupportedProxy() {
            override fun getMovementsInRange(fromMillis: Long, toMillis: Long): Flow<List<StockMovementWithDetails>> =
                flowOf(emptyList())
        }
        val inventoryCostLayerDao = object : InventoryCostLayerDao by unsupportedProxy() {
            override fun getTotalInventoryValuationMinor(): Flow<Long> = flowOf(0L)
        }
        val accountingDao = object : AccountingDao by unsupportedProxy() {
            override fun getAllJournalEntries(): Flow<List<JournalEntry>> = flowOf(emptyList())
            override suspend fun getLiquidAccountsSync(): List<ChartOfAccount> = emptyList()
            override suspend fun getActivePostedLinesInRange(fromMillis: Long, toMillis: Long): List<JournalLine> = emptyList()
            override suspend fun getActivePostedLinesUpTo(upToMillis: Long): List<JournalLine> = emptyList()
            override suspend fun getAllAccountsSync(): List<ChartOfAccount> = emptyList()
        }
        val expenseDao = object : ExpenseDao by unsupportedProxy() {
            override fun getTotalActiveExpenseBdtMinor(): Flow<Long> =
                flowOf(allExpenses.filter { it.isPosted && !it.isReversed }.sumOf { it.bdtAmountMinor })

            override suspend fun getExpensesByDateRangeSync(startDate: Long, endDate: Long): List<ExpenseVoucher> =
                allExpenses.filter { it.isPosted && !it.isReversed && it.voucherDate in startDate..endDate }
        }
        val salesDao = object : SalesDao by unsupportedProxy() {
            override suspend fun getPostedInvoicesInRange(fromMillis: Long, toMillis: Long): List<SalesInvoice> =
                allInvoices.filter { it.isPosted && it.invoiceDate in fromMillis..toMillis }

            override suspend fun getActivePostedInvoicesInRange(fromMillis: Long, toMillis: Long): List<SalesInvoice> =
                allInvoices.filter { it.isPosted && it.status != "CANCELLED" && it.invoiceDate in fromMillis..toMillis }
        }
        val purchaseOrderDao = object : PurchaseOrderDao by unsupportedProxy() {
            override fun getAllOrders(): Flow<List<PurchaseOrder>> = flowOf(emptyList())
            override suspend fun getOrdersInRange(fromMillis: Long, toMillis: Long): List<PurchaseOrder> = emptyList()
        }
        val customerPaymentDao = object : CustomerPaymentDao by unsupportedProxy() {
            override suspend fun getPaymentsInRange(fromMillis: Long, toMillis: Long): List<CustomerPayment> =
                allPayments.filter { it.isPosted && !it.isVoided && it.paymentDate in fromMillis..toMillis }
        }
        val supplierPaymentDao = object : SupplierPaymentDao by unsupportedProxy() {
            override suspend fun getPaymentsInRange(fromMillis: Long, toMillis: Long): List<SupplierPayment> = emptyList()
        }
        val salesReturnDao = object : SalesReturnDao by unsupportedProxy() {
            override suspend fun getReturnsInRange(fromMillis: Long, toMillis: Long): List<SalesReturn> =
                listOf(salesReturn).filter { it.isPosted && it.returnDate in fromMillis..toMillis }
        }

        val dashboardRepo = DashboardRepositoryImpl(
            productDao = productDao,
            customerDao = customerDao,
            supplierDao = supplierDao,
            stockBalanceDao = stockBalanceDao,
            stockMovementDao = stockMovementDao,
            inventoryCostLayerDao = inventoryCostLayerDao,
            accountingDao = accountingDao,
            expenseDao = expenseDao,
            salesDao = salesDao,
            purchaseOrderDao = purchaseOrderDao,
            customerPaymentDao = customerPaymentDao,
            supplierPaymentDao = supplierPaymentDao,
            salesReturnDao = salesReturnDao
        )

        val dashboardSummary = dashboardRepo.getDashboardSummaryForRange(startDate, endDate).first()
        val dateMetrics = dashboardSummary.dateWiseMetrics!!

        // Build matching Ledger items (mirroring BusinessControlCenterRepositoryImpl projection)
        val ledgerRows = buildList {
            for (inv in allInvoices) {
                val item = UnifiedTransactionItem(
                    id = inv.id,
                    referenceNumber = inv.invoiceNumber,
                    date = inv.invoiceDate,
                    category = ReportCategory.SALES,
                    primaryEntityName = inv.customerName,
                    primaryEntityId = inv.customerId,
                    particulars = "Sales Invoice (${inv.status})",
                    amountMinor = inv.totalAmountMinor,
                    secondaryAmountMinor = inv.dueAmountMinor,
                    isInflow = true,
                    status = inv.status,
                    rawType = "INVOICE",
                    createdAt = inv.createdAt,
                    accountingPosted = inv.isPosted,
                    cogsMinor = inv.totalCogsMinor,
                    profitMinor = inv.totalAmountMinor - inv.totalCogsMinor,
                    discountMinor = inv.discountMinor,
                    taxMinor = inv.taxMinor
                )
                add(item)
                if (inv.isPosted && inv.status == "CANCELLED") {
                    add(
                        item.copy(
                            id = "${item.id}-cancel",
                            sourceId = item.id,
                            rawType = "INVOICE_REVERSAL",
                            date = inv.cancelledAt ?: inv.updatedAt,
                            createdAt = inv.cancelledAt ?: inv.updatedAt,
                            effectSign = -1,
                            status = "REVERSED"
                        )
                    )
                }
            }
            add(
                UnifiedTransactionItem(
                    id = salesReturn.id,
                    referenceNumber = salesReturn.returnNumber,
                    date = salesReturn.returnDate,
                    category = ReportCategory.SALES_RETURN,
                    primaryEntityName = salesReturn.customerName,
                    primaryEntityId = salesReturn.customerId,
                    particulars = "Sales Return",
                    amountMinor = salesReturn.totalReturnAmountMinor,
                    secondaryAmountMinor = salesReturn.totalCogsReversalMinor,
                    isInflow = false,
                    paymentMethod = salesReturn.refundOption,
                    status = "RETURNED",
                    rawType = "RETURN",
                    createdAt = salesReturn.createdAt,
                    accountingPosted = salesReturn.isPosted,
                    cogsMinor = salesReturn.totalCogsReversalMinor,
                    profitMinor = -salesReturn.totalReturnAmountMinor + salesReturn.totalCogsReversalMinor
                )
            )
            for (exp in allExpenses) {
                val item = UnifiedTransactionItem(
                    id = exp.id,
                    referenceNumber = exp.voucherNumber,
                    date = exp.voucherDate,
                    category = ReportCategory.EXPENSE,
                    primaryEntityName = exp.category,
                    particulars = exp.descriptionEn,
                    amountMinor = exp.bdtAmountMinor,
                    isInflow = false,
                    status = if (exp.isReversed) "REVERSED" else "POSTED",
                    rawType = "EXPENSE",
                    createdAt = exp.createdAt,
                    accountingPosted = exp.isPosted
                )
                add(item)
                if (exp.isPosted && exp.isReversed) {
                    add(
                        item.copy(
                            id = "${item.id}-reverse",
                            sourceId = item.id,
                            rawType = "EXPENSE_REVERSAL",
                            date = exp.voucherDate + 1_000L,
                            createdAt = exp.voucherDate + 1_000L,
                            effectSign = -1,
                            status = "REVERSED"
                        )
                    )
                }
            }
            for (pmt in allPayments) {
                val item = UnifiedTransactionItem(
                    id = pmt.id,
                    referenceNumber = pmt.paymentNumber,
                    date = pmt.paymentDate,
                    category = ReportCategory.RECEIPT,
                    primaryEntityName = pmt.customerName,
                    primaryEntityId = pmt.customerId,
                    particulars = "Payment",
                    amountMinor = pmt.amountMinor,
                    isInflow = true,
                    status = if (pmt.isVoided) "VOIDED" else "POSTED",
                    rawType = "PAYMENT",
                    createdAt = pmt.createdAt,
                    accountingPosted = pmt.isPosted
                )
                add(item)
                if (pmt.isPosted && pmt.isVoided) {
                    add(
                        item.copy(
                            id = "${item.id}-void",
                            sourceId = item.id,
                            rawType = "PAYMENT_REVERSAL",
                            date = pmt.voidedAt ?: (pmt.paymentDate + 1_000L),
                            createdAt = pmt.voidedAt ?: (pmt.paymentDate + 1_000L),
                            effectSign = -1,
                            status = "REVERSED"
                        )
                    )
                }
            }
        }

        val ledgerReport = LedgerReportEngine.build(
            all = ledgerRows,
            filter = ControlCenterFilterState(dateRangeOption = DateRangeOption.ALL_TIME),
            party = null,
            now = endDate
        )
        val ledgerSummary = ledgerReport.summary

        // Total sales, collections, expenses, and Gross Profit match 1:1 between Dashboard and Ledger
        assertEquals(ledgerSummary.totalSalesMinor, dateMetrics.totalSales.minorUnits)
        assertEquals(ledgerSummary.totalReceivedMinor, dateMetrics.totalCollections.minorUnits)
        assertEquals(ledgerSummary.totalExpensesMinor, dateMetrics.totalExpenses.minorUnits)
        assertEquals(ledgerSummary.grossProfitMinor, dateMetrics.dailyGrossProfit.minorUnits)

        // Expected exact values:
        // Active sales = 8,150.00 + 5,150.00 = 13,300.00 (1,330,000)
        // Active COGS = 4,912.34 + 3,111.44 = 8,023.78 (802,378)
        // Return net profit impact = -(1,000.00 - 600.00) = -400.00 (-40,000)
        // Gross Profit = 1,330,000 - 802,378 - 40,000 = 487,622 (৳ 4,876.22)
        // Active Additional Charges (taxMinor) = 350.00 + 150.00 = 500.00 (50,000)
        // Active Expenses = 1,200.00 (120,000)
        // Net Profit = 487,622 - 120,000 - 50,000 = 317,622 (৳ 3,176.22)
        assertEquals(487_622L, dateMetrics.dailyGrossProfit.minorUnits)
        assertEquals(487_622L, ledgerSummary.grossProfitMinor)
        assertEquals(317_622L, ledgerSummary.netProfitMinor)
    }
}
