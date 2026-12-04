package com.pocketdev.advance_erp.data.repository

import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.model.Money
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
import com.pocketdev.advance_erp.data.dao.StockMovementDao
import com.pocketdev.advance_erp.data.dao.SupplierDao
import com.pocketdev.advance_erp.data.dao.SupplierPaymentDao
import com.pocketdev.advance_erp.data.entity.StockMovementType
import com.pocketdev.advance_erp.domain.repository.DashboardRepository
import com.pocketdev.advance_erp.domain.repository.DashboardSummary
import com.pocketdev.advance_erp.domain.repository.DashboardTransaction
import com.pocketdev.advance_erp.domain.repository.DateWiseMetrics
import com.pocketdev.advance_erp.domain.repository.HistoricalClosingBalances
import com.pocketdev.advance_erp.domain.repository.MonthlyPerformanceMetrics
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DashboardRepositoryImpl @Inject constructor(
    private val productDao: ProductDao,
    private val customerDao: CustomerDao,
    private val supplierDao: SupplierDao,
    private val stockBalanceDao: StockBalanceDao,
    private val stockMovementDao: StockMovementDao,
    private val inventoryCostLayerDao: InventoryCostLayerDao,
    private val accountingDao: AccountingDao,
    private val expenseDao: ExpenseDao,
    private val salesDao: SalesDao,
    private val purchaseOrderDao: PurchaseOrderDao,
    private val customerPaymentDao: CustomerPaymentDao,
    private val supplierPaymentDao: SupplierPaymentDao,
    private val salesReturnDao: SalesReturnDao
) : DashboardRepository {

    override fun getDashboardSummary(): Flow<DashboardSummary> {
        return getDashboardSummaryForDate(System.currentTimeMillis())
    }

    override fun getDashboardSummaryForDate(dateMillis: Long): Flow<DashboardSummary> =
        getDashboardSummaryForRange(dateMillis, dateMillis)

    override fun getDashboardSummaryForRange(startDateMillis: Long, endDateMillis: Long): Flow<DashboardSummary> {
        val rawStart = minOf(startDateMillis, endDateMillis)
        val rawEnd = maxOf(startDateMillis, endDateMillis)

        val startCal = Calendar.getInstance().apply {
            timeInMillis = rawStart
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = startCal.timeInMillis

        val endCal = Calendar.getInstance().apply {
            timeInMillis = rawEnd
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        val endOfDay = endCal.timeInMillis

        val todayStartCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStart = todayStartCal.timeInMillis

        val monthCalendar = Calendar.getInstance().apply { timeInMillis = rawEnd }
        monthCalendar.set(Calendar.DAY_OF_MONTH, 1)
        monthCalendar.set(Calendar.HOUR_OF_DAY, 0)
        monthCalendar.set(Calendar.MINUTE, 0)
        monthCalendar.set(Calendar.SECOND, 0)
        monthCalendar.set(Calendar.MILLISECOND, 0)
        val startOfMonth = monthCalendar.timeInMillis
        monthCalendar.add(Calendar.MONTH, 1)
        monthCalendar.add(Calendar.MILLISECOND, -1)
        val endOfMonth = monthCalendar.timeInMillis

        val dateMillis = rawStart

        val financialsFlow = combine(
            inventoryCostLayerDao.getTotalInventoryValuationMinor(),
            customerDao.getTotalReceivableMinor(),
            supplierDao.getTotalPayableMinor(),
            expenseDao.getTotalActiveExpenseBdtMinor()
        ) { stockVal, rec, pay, exp ->
            listOf(stockVal, rec, pay, exp)
        }

        val countsFlow = combine(
            productDao.getProductCount(),
            customerDao.getCustomerCount(),
            supplierDao.getSupplierCount(),
            stockBalanceDao.getLowStockItems()
        ) { prodCount, custCount, suppCount, lowStock ->
            listOf(prodCount, custCount, suppCount, lowStock.size)
        }

        val ledgerTriggerFlow = combine(
            purchaseOrderDao.getAllOrders(),
            accountingDao.getAllJournalEntries()
        ) { _, _ -> Unit }

        return combine(
            financialsFlow,
            countsFlow,
            stockMovementDao.getMovementsInRange(startOfDay, endOfDay),
            ledgerTriggerFlow
        ) { financials, counts, dayMovements, _ ->
            val stockValuationMinor = financials[0]
            val receivableMinor = financials[1]
            val payableMinor = financials[2]
            val totalExpenseMinor = financials[3]

            val productCount = counts[0] as Int
            val customerCount = counts[1] as Int
            val supplierCount = counts[2] as Int
            val lowStockCount = counts[3] as Int

            // 1. Transactions on selected date
            val transactions = dayMovements.map { mov ->
                val totalAmount = mov.quantity.toLong() * mov.unitCostMinor
                val movType = StockMovementType.fromCode(mov.movementType)
                val isCredit = movType.isIncoming
                val statusText = when (movType) {
                    StockMovementType.PURCHASE_RECEIPT -> "In Stock"
                    StockMovementType.SALE_DISPATCH -> "Dispatched"
                    StockMovementType.SALE_RETURN -> "Returned (+)"
                    StockMovementType.PURCHASE_RETURN -> "Return Out (-)"
                    StockMovementType.STOCK_ADJUSTMENT_IN -> "Adjusted (+)"
                    StockMovementType.STOCK_ADJUSTMENT_OUT -> "Adjusted (-)"
                    StockMovementType.TRANSFER_OUT -> "Transfer Out"
                    StockMovementType.TRANSFER_IN -> "Transfer In"
                    StockMovementType.DAMAGE_WRITE_OFF -> "Damage Write-Off"
                    StockMovementType.SHORTAGE -> "Shortage (-)"
                    StockMovementType.OPENING_STOCK -> "Opening Stock"
                    StockMovementType.INVENTORY_COST_ADJUSTMENT -> "Cost Adjustment"
                }

                DashboardTransaction(
                    id = mov.id,
                    title = "${mov.productNameBn} (${mov.movementNumber})",
                    subtitle = "${mov.warehouseName} • ${mov.quantity} units",
                    amountMinor = totalAmount,
                    currency = CurrencyCode.BDT,
                    isCredit = isCredit,
                    timestamp = mov.createdAt,
                    statusText = statusText,
                    type = mov.movementType
                )
            }

            // 2. Date-wise business metrics calculations
            val postedInvoices = runCatching { salesDao.getActivePostedInvoicesInRange(startOfDay, endOfDay) }.getOrDefault(emptyList())
            val salesMinor = postedInvoices.sumOf { it.totalAmountMinor }
            val cogsMinor = postedInvoices.sumOf { it.totalCogsMinor }

            val orders = runCatching { purchaseOrderDao.getOrdersInRange(startOfDay, endOfDay) }.getOrDefault(emptyList())
            val purchasesMinor = orders.sumOf { it.totalBdtAmountMinor }

            val custPayments = runCatching { customerPaymentDao.getPaymentsInRange(startOfDay, endOfDay) }
                .getOrDefault(emptyList())
                .filter { it.isPosted && !it.isVoided }
            val collectionsMinor = custPayments.sumOf { it.amountMinor }

            val cashBankIds = try {
                accountingDao.getLiquidAccountsSync().map { it.id }.toSet()
            } catch (e: Exception) {
                emptySet()
            }.ifEmpty { setOf("coa-1010", "coa-1020", "coa-1030") }

            val dayLines = runCatching { accountingDao.getActivePostedLinesInRange(startOfDay, endOfDay) }.getOrDefault(emptyList())
            val freightRefTypes = setOf("PO_FREIGHT_PAYMENT", "FREIGHT_DUTY_PAYMENT", "IMPORT_EXPENSE", "POST_FINALIZE_IMPORT_EXPENSE")
            val freightEntryCache = mutableMapOf<String, String?>()
            var freightPaymentsMinor = 0L
            val countedFreightEntryIds = mutableSetOf<String>()
            for (line in dayLines) {
                if (!line.isDebit && line.accountId in cashBankIds) {
                    val refType = freightEntryCache.getOrPut(line.journalEntryId) {
                        runCatching { accountingDao.getJournalEntryById(line.journalEntryId)?.referenceType }.getOrNull()
                    }
                    if (refType in freightRefTypes) {
                        freightPaymentsMinor += line.amountMinor
                        countedFreightEntryIds.add(line.journalEntryId)
                    }
                }
            }

            val suppPayments = runCatching { supplierPaymentDao.getPaymentsInRange(startOfDay, endOfDay) }.getOrDefault(emptyList())
            val paymentsMinor = suppPayments.sumOf { it.bdtAmountMinor } + freightPaymentsMinor

            val expenses = runCatching { expenseDao.getExpensesByDateRangeSync(startOfDay, endOfDay) }
                .getOrDefault(emptyList())
                .filter { it.isPosted && !it.isReversed }
            val dayExpensesMinor = expenses.sumOf { it.bdtAmountMinor }

            val returns = runCatching { salesReturnDao.getReturnsInRange(startOfDay, endOfDay) }.getOrDefault(emptyList())
            val returnsMinor = returns.sumOf { it.totalReturnAmountMinor }
            val returnsCogsReversalMinor = returns.sumOf { it.totalCogsReversalMinor }
            val dailyGrossProfit = (salesMinor - cogsMinor) - (returnsMinor - returnsCogsReversalMinor)

            val stockIn = dayMovements.filter { StockMovementType.fromCode(it.movementType).isIncoming }.sumOf { it.quantity }
            val stockOut = dayMovements.filter { !StockMovementType.fromCode(it.movementType).isIncoming }.sumOf { it.quantity }

            val netCashFlowMinor = collectionsMinor - paymentsMinor - dayExpensesMinor
            val transactionCount = postedInvoices.size + orders.size + custPayments.size + suppPayments.size + expenses.size + returns.size + countedFreightEntryIds.size

            val dateWiseMetrics = DateWiseMetrics(
                selectedDateMillis = dateMillis,
                totalSales = Money.ofMinor(salesMinor, CurrencyCode.BDT),
                totalPurchases = Money.ofMinor(purchasesMinor, CurrencyCode.BDT),
                totalCollections = Money.ofMinor(collectionsMinor, CurrencyCode.BDT),
                totalPayments = Money.ofMinor(paymentsMinor, CurrencyCode.BDT),
                totalExpenses = Money.ofMinor(dayExpensesMinor, CurrencyCode.BDT),
                totalReturns = Money.ofMinor(returnsMinor, CurrencyCode.BDT),
                stockInUnits = stockIn,
                stockOutUnits = stockOut,
                netCashFlow = Money.ofMinor(netCashFlowMinor, CurrencyCode.BDT),
                dailyGrossProfit = Money.ofMinor(dailyGrossProfit, CurrencyCode.BDT),
                transactionCount = transactionCount,
                startDateMillis = rawStart,
                endDateMillis = rawEnd
            )

            // 3. Historical Closing Balances up to endOfDay
            val activeLinesUpTo = try {
                accountingDao.getActivePostedLinesUpTo(endOfDay)
            } catch (e: Exception) {
                emptyList()
            }

            val cashBankLines = activeLinesUpTo.filter { it.accountId in cashBankIds }
            val closingCashBankMinor = cashBankLines.filter { it.isDebit }.sumOf { it.amountMinor } -
                    cashBankLines.filter { !it.isDebit }.sumOf { it.amountMinor }

            // AR & AP balances: always match canonical customer/supplier due for current/future dates
            val arLines = activeLinesUpTo.filter { it.accountId == "coa-1040" }
            val closingArMinor = if (endOfDay < todayStart && arLines.isNotEmpty()) {
                arLines.filter { it.isDebit }.sumOf { it.amountMinor } - arLines.filter { !it.isDebit }.sumOf { it.amountMinor }
            } else {
                receivableMinor
            }

            val apLines = activeLinesUpTo.filter { it.accountId == "coa-2010" }
            val ap2010Minor = if (apLines.isNotEmpty()) {
                (apLines.filter { !it.isDebit }.sumOf { it.amountMinor } - apLines.filter { it.isDebit }.sumOf { it.amountMinor }).coerceAtLeast(0L)
            } else 0L
            val freight2020Lines = activeLinesUpTo.filter { it.accountId == "coa-2020" }
            val accruedFreight2020Minor = if (freight2020Lines.isNotEmpty()) {
                (freight2020Lines.filter { !it.isDebit }.sumOf { it.amountMinor } - freight2020Lines.filter { it.isDebit }.sumOf { it.amountMinor }).coerceAtLeast(0L)
            } else 0L
            val closingApMinor = (if (endOfDay < todayStart && apLines.isNotEmpty()) {
                ap2010Minor
            } else {
                maxOf(payableMinor, ap2010Minor)
            }) + accruedFreight2020Minor

            val invAssetLines = activeLinesUpTo.filter { it.accountId == "coa-1210" }
            val closingInvMinor = if (invAssetLines.isNotEmpty()) {
                invAssetLines.filter { it.isDebit }.sumOf { it.amountMinor } - invAssetLines.filter { !it.isDebit }.sumOf { it.amountMinor }
            } else {
                stockValuationMinor
            }

            val closingBalances = HistoricalClosingBalances(
                asOfDateMillis = endOfDay,
                closingCashBank = Money.ofMinor(closingCashBankMinor, CurrencyCode.BDT),
                customerOutstanding = Money.ofMinor(closingArMinor, CurrencyCode.BDT),
                supplierOutstanding = Money.ofMinor(closingApMinor, CurrencyCode.BDT),
                inventoryValuation = Money.ofMinor(closingInvMinor, CurrencyCode.BDT)
            )

            // Cumulative Profit & Loss metrics from accounting
            val grossSales = activeLinesUpTo.filter { it.accountId == "coa-4010" }
                .sumOf { if (!it.isDebit) it.amountMinor else -it.amountMinor }
            val salesReturnsAcc = activeLinesUpTo.filter { it.accountId == "coa-4020" }
                .sumOf { if (it.isDebit) it.amountMinor else -it.amountMinor }
            val salesDiscounts = activeLinesUpTo.filter { it.accountId == "coa-4030" }
                .sumOf { if (it.isDebit) it.amountMinor else -it.amountMinor }
            val netRevenue = grossSales - salesReturnsAcc - salesDiscounts

            val cogsAcc = activeLinesUpTo.filter { it.accountId == "coa-5010" }
                .sumOf { if (it.isDebit) it.amountMinor else -it.amountMinor }
            val grossProfitMinor = netRevenue - cogsAcc

            val opExpenseIds = accountingDao.getAllAccountsSync()
                .filter { it.accountType == "EXPENSE" && it.accountCode !in setOf("5010", "5090") }
                .map { it.id }
                .toSet()
                .ifEmpty { setOf("coa-5020", "coa-5030", "coa-5040", "coa-5050", "coa-5110", "coa-5120", "coa-5130", "coa-5140", "coa-5150", "coa-5190") }
            val opExpenses = activeLinesUpTo.filter { it.accountId in opExpenseIds }
                .sumOf { if (it.isDebit) it.amountMinor else -it.amountMinor }
            val activeInvoicesUpTo = runCatching { salesDao.getActivePostedInvoicesInRange(0L, endOfDay) }.getOrDefault(emptyList())
            val cumulativeAdditionalCharges = activeInvoicesUpTo.sumOf { it.taxMinor }
            val netProfitMinor = grossProfitMinor - opExpenses - cumulativeAdditionalCharges

            // Monthly report values use actual posted transactions for the selected month.
            val monthInvoices = salesDao.getActivePostedInvoicesInRange(startOfMonth, endOfMonth)
            val monthOrders = purchaseOrderDao.getOrdersInRange(startOfMonth, endOfMonth)
            val monthCollections = customerPaymentDao.getPaymentsInRange(startOfMonth, endOfMonth)
                .filter { it.isPosted && !it.isVoided }
            val monthExpenses = expenseDao.getExpensesByDateRangeSync(startOfMonth, endOfMonth)
                .filter { it.isPosted && !it.isReversed }
            val monthLines = accountingDao.getActivePostedLinesInRange(startOfMonth, endOfMonth)
            val monthGrossSales = monthLines.filter { it.accountId == "coa-4010" }
                .sumOf { if (!it.isDebit) it.amountMinor else -it.amountMinor }
            val monthReturns = monthLines.filter { it.accountId == "coa-4020" }
                .sumOf { if (it.isDebit) it.amountMinor else -it.amountMinor }
            val monthDiscounts = monthLines.filter { it.accountId == "coa-4030" }
                .sumOf { if (it.isDebit) it.amountMinor else -it.amountMinor }
            val monthCogs = monthLines.filter { it.accountId == "coa-5010" }
                .sumOf { if (it.isDebit) it.amountMinor else -it.amountMinor }
            val monthOperatingExpenses = monthLines.filter { it.accountId in opExpenseIds }
                .sumOf { if (it.isDebit) it.amountMinor else -it.amountMinor }
            val monthAdditionalCharges = monthInvoices.sumOf { it.taxMinor }
            val monthlyMetrics = MonthlyPerformanceMetrics(
                totalSales = Money.ofMinor(monthInvoices.sumOf { it.totalAmountMinor }, CurrencyCode.BDT),
                totalPurchases = Money.ofMinor(monthOrders.sumOf { it.totalBdtAmountMinor }, CurrencyCode.BDT),
                totalCollections = Money.ofMinor(monthCollections.sumOf { it.amountMinor }, CurrencyCode.BDT),
                totalExpenses = Money.ofMinor(monthExpenses.sumOf { it.bdtAmountMinor }, CurrencyCode.BDT),
                netProfit = Money.ofMinor(
                    monthGrossSales - monthReturns - monthDiscounts - monthCogs - monthOperatingExpenses - monthAdditionalCharges,
                    CurrencyCode.BDT
                )
            )

            DashboardSummary(
                todaysSales = Money.ofMinor(salesMinor, CurrencyCode.BDT),
                totalReceivable = Money.ofMinor(closingArMinor, CurrencyCode.BDT),
                totalPayable = Money.ofMinor(closingApMinor, CurrencyCode.BDT),
                stockValuation = Money.ofMinor(closingInvMinor, CurrencyCode.BDT),
                productCount = productCount,
                lowStockCount = lowStockCount,
                customerCount = customerCount,
                supplierCount = supplierCount,
                recentTransactions = transactions,
                isLiveDatabaseData = true,
                totalCashBank = Money.ofMinor(closingCashBankMinor, CurrencyCode.BDT),
                totalExpenses = Money.ofMinor(totalExpenseMinor, CurrencyCode.BDT),
                grossProfit = Money.ofMinor(grossProfitMinor, CurrencyCode.BDT),
                netProfit = Money.ofMinor(netProfitMinor, CurrencyCode.BDT),
                dateWiseMetrics = dateWiseMetrics,
                closingBalances = closingBalances,
                monthlyMetrics = monthlyMetrics
            )
        }
    }
}
