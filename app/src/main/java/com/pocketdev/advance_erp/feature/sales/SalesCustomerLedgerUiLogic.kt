package com.pocketdev.advance_erp.feature.sales

import com.pocketdev.advance_erp.core.engine.CustomerLedgerAdjustment
import com.pocketdev.advance_erp.core.util.Formatters
import com.pocketdev.advance_erp.data.entity.Customer
import com.pocketdev.advance_erp.data.entity.CustomerPayment
import com.pocketdev.advance_erp.data.entity.InvoiceStatus
import com.pocketdev.advance_erp.data.entity.JournalEntry
import com.pocketdev.advance_erp.data.entity.ReturnRefundOption
import com.pocketdev.advance_erp.data.entity.SalesInvoice
import com.pocketdev.advance_erp.data.entity.SalesReturn
import java.util.Locale
import kotlin.math.abs

enum class CustomerAccountStatus {
    DUE,
    SETTLED,
    ADVANCE_CREDIT
}

enum class CustomerPaymentStatusFilter {
    ALL,
    HAS_DUE,
    SETTLED,
    HAS_CREDIT,
    OVER_CREDIT_LIMIT
}

enum class CustomerLedgerSortOption {
    DUE_HIGH_TO_LOW,
    DUE_LOW_TO_HIGH,
    CREDIT_HIGH_TO_LOW,
    NAME_A_TO_Z,
    NAME_Z_TO_A,
    PURCHASE_HIGH_TO_LOW
}

data class CustomerLedgerFilterState(
    val statusFilter: CustomerPaymentStatusFilter = CustomerPaymentStatusFilter.ALL,
    val sortOption: CustomerLedgerSortOption = CustomerLedgerSortOption.DUE_HIGH_TO_LOW
) {
    val activeBadgeCount: Int
        get() = (if (statusFilter != CustomerPaymentStatusFilter.ALL) 1 else 0) +
            (if (sortOption != CustomerLedgerSortOption.DUE_HIGH_TO_LOW) 1 else 0)
}

data class CustomerLedgerCardMetrics(
    val customer: Customer,
    val initials: String,
    val totalPurchaseMinor: Long,
    val totalPaymentMinor: Long,
    val creditReturnMinor: Long,
    val adjustmentDeltaMinor: Long,
    val outstandingDueMinor: Long,
    val advanceCreditMinor: Long,
    val signedBalanceMinor: Long,
    val creditLimitMinor: Long,
    val isOverCreditLimit: Boolean,
    val status: CustomerAccountStatus,
    val invoiceCount: Int
)

data class CustomerLedgerDirectorySummary(
    val totalCustomers: Int = 0,
    val totalOutstandingDueMinor: Long = 0L,
    val totalCustomerCreditMinor: Long = 0L,
    val dueCustomerCount: Int = 0,
    val settledCustomerCount: Int = 0,
    val creditCustomerCount: Int = 0
)

/**
 * Pure-JVM reconciliation, filtering, sorting, and formatting helpers for the
 * Sales -> Customers & Ledger directory screen.
 */
object SalesCustomerLedgerUiLogic {

    fun buildCustomerMetricsList(
        customers: List<Customer>,
        invoices: List<SalesInvoice>,
        payments: List<CustomerPayment>,
        returns: List<SalesReturn>,
        customerAdjustments: List<JournalEntry>
    ): List<CustomerLedgerCardMetrics> {
        val postedInvoicesByCust = invoices
            .filter { it.isPosted && it.status != InvoiceStatus.CANCELLED.name && it.customerId.isNotBlank() }
            .groupBy { it.customerId }
        val activePaymentsByCust = payments
            .filter { it.isPosted && !it.isVoided && it.customerId.isNotBlank() }
            .groupBy { it.customerId }
        val creditReturnsByCust = returns
            .filter {
                it.isPosted &&
                    it.refundOption == ReturnRefundOption.CUSTOMER_CREDIT.name &&
                    it.customerId.isNotBlank()
            }
            .groupBy { it.customerId }
        val adjustmentsByCust = customerAdjustments
            .filter { it.isPosted && !it.isReversed && !it.referenceId.isNullOrBlank() }
            .groupBy { it.referenceId!! }

        return customers.map { customer ->
            val custInvoices = postedInvoicesByCust[customer.id].orEmpty()
            val custPayments = activePaymentsByCust[customer.id].orEmpty()
            val custCreditReturns = creditReturnsByCust[customer.id].orEmpty()
            val custAdjustments = adjustmentsByCust[customer.id].orEmpty()

            val totalPurchaseMinor = custInvoices.sumOf { it.totalAmountMinor }
            val totalPaymentMinor = custPayments.sumOf { it.amountMinor }
            val creditReturnMinor = custCreditReturns.sumOf { it.totalReturnAmountMinor }
            val adjustmentDeltaMinor = custAdjustments.sumOf { CustomerLedgerAdjustment.delta(it) }

            val netTransactionsMinor = totalPurchaseMinor - totalPaymentMinor - creditReturnMinor + adjustmentDeltaMinor

            val signedBalanceMinor: Long
            val outstandingDueMinor: Long
            val advanceCreditMinor: Long
            val status: CustomerAccountStatus

            when {
                customer.outstandingBalanceMinor > 0L -> {
                    signedBalanceMinor = customer.outstandingBalanceMinor
                    outstandingDueMinor = customer.outstandingBalanceMinor
                    advanceCreditMinor = 0L
                    status = CustomerAccountStatus.DUE
                }
                customer.outstandingBalanceMinor < 0L -> {
                    signedBalanceMinor = customer.outstandingBalanceMinor
                    outstandingDueMinor = 0L
                    advanceCreditMinor = -customer.outstandingBalanceMinor
                    status = CustomerAccountStatus.ADVANCE_CREDIT
                }
                netTransactionsMinor < 0L -> {
                    signedBalanceMinor = netTransactionsMinor
                    outstandingDueMinor = 0L
                    advanceCreditMinor = -netTransactionsMinor
                    status = CustomerAccountStatus.ADVANCE_CREDIT
                }
                else -> {
                    signedBalanceMinor = 0L
                    outstandingDueMinor = 0L
                    advanceCreditMinor = 0L
                    status = CustomerAccountStatus.SETTLED
                }
            }

            val isOverCreditLimit = customer.creditLimitMinor > 0L && outstandingDueMinor > customer.creditLimitMinor

            CustomerLedgerCardMetrics(
                customer = customer,
                initials = extractInitials(customer.name),
                totalPurchaseMinor = totalPurchaseMinor,
                totalPaymentMinor = totalPaymentMinor,
                creditReturnMinor = creditReturnMinor,
                adjustmentDeltaMinor = adjustmentDeltaMinor,
                outstandingDueMinor = outstandingDueMinor,
                advanceCreditMinor = advanceCreditMinor,
                signedBalanceMinor = signedBalanceMinor,
                creditLimitMinor = customer.creditLimitMinor,
                isOverCreditLimit = isOverCreditLimit,
                status = status,
                invoiceCount = custInvoices.size
            )
        }
    }

    fun computeDirectorySummary(metrics: List<CustomerLedgerCardMetrics>): CustomerLedgerDirectorySummary {
        var totalDue = 0L
        var totalCredit = 0L
        var dueCount = 0
        var settledCount = 0
        var creditCount = 0

        for (item in metrics) {
            totalDue += item.outstandingDueMinor
            totalCredit += item.advanceCreditMinor
            when (item.status) {
                CustomerAccountStatus.DUE -> dueCount++
                CustomerAccountStatus.SETTLED -> settledCount++
                CustomerAccountStatus.ADVANCE_CREDIT -> creditCount++
            }
        }

        return CustomerLedgerDirectorySummary(
            totalCustomers = metrics.size,
            totalOutstandingDueMinor = totalDue,
            totalCustomerCreditMinor = totalCredit,
            dueCustomerCount = dueCount,
            settledCustomerCount = settledCount,
            creditCustomerCount = creditCount
        )
    }

    fun filterAndSort(
        metrics: List<CustomerLedgerCardMetrics>,
        query: String,
        filterState: CustomerLedgerFilterState
    ): List<CustomerLedgerCardMetrics> {
        val normQuery = Formatters.toEnglishDigits(query).trim().lowercase(Locale.US)
        val phoneToken = compactPhoneDigits(query)

        val filtered = metrics.filter { item ->
            val cust = item.customer
            val matchesQuery = normQuery.isEmpty() ||
                Formatters.toEnglishDigits(cust.name).lowercase(Locale.US).contains(normQuery) ||
                Formatters.toEnglishDigits(cust.customerCode).lowercase(Locale.US).contains(normQuery) ||
                matchesPhone(cust.phone, normQuery, phoneToken) ||
                Formatters.toEnglishDigits(cust.address).lowercase(Locale.US).contains(normQuery)

            val matchesStatus = when (filterState.statusFilter) {
                CustomerPaymentStatusFilter.ALL -> true
                CustomerPaymentStatusFilter.HAS_DUE -> item.status == CustomerAccountStatus.DUE
                CustomerPaymentStatusFilter.SETTLED -> item.status == CustomerAccountStatus.SETTLED
                CustomerPaymentStatusFilter.HAS_CREDIT -> item.status == CustomerAccountStatus.ADVANCE_CREDIT
                CustomerPaymentStatusFilter.OVER_CREDIT_LIMIT -> item.isOverCreditLimit
            }

            matchesQuery && matchesStatus
        }

        val comparator = when (filterState.sortOption) {
            CustomerLedgerSortOption.DUE_HIGH_TO_LOW ->
                compareByDescending<CustomerLedgerCardMetrics> { it.outstandingDueMinor }
                    .thenBy { it.customer.name.lowercase(Locale.US) }
            CustomerLedgerSortOption.DUE_LOW_TO_HIGH ->
                compareBy<CustomerLedgerCardMetrics> { it.outstandingDueMinor }
                    .thenBy { it.customer.name.lowercase(Locale.US) }
            CustomerLedgerSortOption.CREDIT_HIGH_TO_LOW ->
                compareByDescending<CustomerLedgerCardMetrics> { it.advanceCreditMinor }
                    .thenByDescending { it.creditLimitMinor }
                    .thenBy { it.customer.name.lowercase(Locale.US) }
            CustomerLedgerSortOption.NAME_A_TO_Z ->
                compareBy<CustomerLedgerCardMetrics> { it.customer.name.lowercase(Locale.US) }
                    .thenBy { it.customer.customerCode.lowercase(Locale.US) }
            CustomerLedgerSortOption.NAME_Z_TO_A ->
                compareByDescending<CustomerLedgerCardMetrics> { it.customer.name.lowercase(Locale.US) }
                    .thenBy { it.customer.customerCode.lowercase(Locale.US) }
            CustomerLedgerSortOption.PURCHASE_HIGH_TO_LOW ->
                compareByDescending<CustomerLedgerCardMetrics> { it.totalPurchaseMinor }
                    .thenBy { it.customer.name.lowercase(Locale.US) }
        }

        return filtered.sortedWith(comparator)
    }

    private fun compactPhoneDigits(raw: String): String =
        Formatters.toEnglishDigits(raw)
            .replace(" ", "")
            .replace("-", "")
            .replace("(", "")
            .replace(")", "")
            .replace("+", "")
            .trim()
            .lowercase(Locale.US)

    private fun matchesPhone(phone: String, normQuery: String, phoneToken: String): Boolean {
        val normalizedRaw = Formatters.toEnglishDigits(phone).lowercase(Locale.US)
        if (normalizedRaw.contains(normQuery)) return true
        if (phoneToken.isEmpty()) return false
        val strippedPhone = compactPhoneDigits(phone)
        if (strippedPhone.contains(phoneToken)) return true
        val strippedQueryLocal = if (phoneToken.startsWith("880") && phoneToken.length > 3) {
            "0" + phoneToken.drop(3)
        } else {
            phoneToken
        }
        val strippedPhoneLocal = if (strippedPhone.startsWith("880") && strippedPhone.length > 3) {
            "0" + strippedPhone.drop(3)
        } else {
            strippedPhone
        }
        return strippedPhoneLocal.contains(strippedQueryLocal) || strippedPhone.contains(strippedQueryLocal)
    }

    fun extractInitials(name: String): String {
        val words = name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        if (words.isEmpty()) return "C"
        if (words.size == 1) {
            return words[0].take(2).uppercase(Locale.US)
        }
        val first = words[0].firstOrNull()?.uppercaseChar() ?: 'C'
        val second = words[1].firstOrNull()?.uppercaseChar() ?: 'U'
        return "$first$second"
    }

    fun formatBdtIndian(
        minorUnits: Long,
        alwaysShowDecimals: Boolean = true,
        includeSignForNegative: Boolean = false
    ): String {
        val isNegative = minorUnits < 0L
        val absMinor = abs(minorUnits)
        val major = absMinor / 100L
        val minor = absMinor % 100L
        val groupedMajor = formatIndianGrouping(major)
        val numericText = if (alwaysShowDecimals || minor != 0L) {
            String.format(Locale.US, "%s.%02d", groupedMajor, minor)
        } else {
            groupedMajor
        }
        val sign = if (isNegative && includeSignForNegative) "-" else ""
        return "$sign৳\u00A0$numericText"
    }

    private fun formatIndianGrouping(value: Long): String {
        val digits = abs(value).toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val pairs = StringBuilder()
        var idx = remaining.length
        while (idx > 0) {
            val start = (idx - 2).coerceAtLeast(0)
            if (pairs.isNotEmpty()) pairs.insert(0, ',')
            pairs.insert(0, remaining.substring(start, idx))
            idx = start
        }
        return "$pairs,$lastThree"
    }
}
