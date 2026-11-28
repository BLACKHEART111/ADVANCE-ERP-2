package com.pocketdev.advance_erp

import com.pocketdev.advance_erp.core.engine.CustomerLedgerAdjustment
import com.pocketdev.advance_erp.data.entity.Customer
import com.pocketdev.advance_erp.data.entity.CustomerPayment
import com.pocketdev.advance_erp.data.entity.JournalEntry
import com.pocketdev.advance_erp.data.entity.ReturnRefundOption
import com.pocketdev.advance_erp.data.entity.SalesInvoice
import com.pocketdev.advance_erp.data.entity.SalesReturn
import com.pocketdev.advance_erp.feature.sales.CustomerAccountStatus
import com.pocketdev.advance_erp.feature.sales.CustomerLedgerFilterState
import com.pocketdev.advance_erp.feature.sales.CustomerLedgerSortOption
import com.pocketdev.advance_erp.feature.sales.CustomerPaymentStatusFilter
import com.pocketdev.advance_erp.feature.sales.SalesCustomerLedgerUiLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SalesCustomerLedgerUiLogicTest {

    private fun makeCustomer(
        id: String,
        code: String,
        name: String,
        phone: String,
        outstandingMinor: Long,
        creditLimitMinor: Long = 0L
    ) = Customer(
        id = id,
        customerCode = code,
        name = name,
        phone = phone,
        address = "Dhaka",
        creditLimitMinor = creditLimitMinor,
        outstandingBalanceMinor = outstandingMinor
    )

    private fun makeInvoice(
        id: String,
        customerId: String,
        totalMinor: Long,
        paidMinor: Long = 0L,
        status: String = "POSTED",
        isPosted: Boolean = true
    ) = SalesInvoice(
        id = id,
        invoiceNumber = "INV-$id",
        customerId = customerId,
        customerName = "Customer $customerId",
        warehouseId = "wh-1",
        warehouseName = "Main",
        status = status,
        subtotalMinor = totalMinor,
        totalAmountMinor = totalMinor,
        paidAmountMinor = paidMinor,
        dueAmountMinor = (totalMinor - paidMinor).coerceAtLeast(0L),
        isPosted = isPosted
    )

    private fun makePayment(
        id: String,
        customerId: String,
        amountMinor: Long,
        isVoided: Boolean = false
    ) = CustomerPayment(
        id = id,
        paymentNumber = "PAY-$id",
        customerId = customerId,
        customerName = "Customer $customerId",
        amountMinor = amountMinor,
        paymentMethod = "CASH",
        accountId = "coa-1010",
        isPosted = true,
        isVoided = isVoided
    )

    @Test
    fun reconciliationAndSummary_computePurchasePaymentDueCreditAndSettledAccurately() {
        val cDue = makeCustomer("c1", "CUST-9668", "Hasan Mojumdar", "01866482142", 3_508_000L, creditLimitMinor = 3_000_000L)
        val cSettled = makeCustomer("c2", "CUST-1060", "Jahangir mama", "+8801758967461", 0L, creditLimitMinor = 2_000_000L)
        val cCreditMaster = makeCustomer("c3", "CUST-2001", "Karim Traders", "01711002233", -500_000L)
        val cCreditNet = makeCustomer("c4", "CUST-3002", "Noor Enterprise", "01911223344", 0L)

        val invoices = listOf(
            makeInvoice("i1", "c1", 13_800_000L),
            makeInvoice("i2", "c1", 500_000L, status = "CANCELLED", isPosted = true),
            makeInvoice("i3", "c1", 900_000L, status = "DRAFT", isPosted = false),
            makeInvoice("i4", "c2", 5_890_000L),
            makeInvoice("i5", "c4", 2_000_000L)
        )
        val payments = listOf(
            makePayment("p1", "c1", 10_292_000L),
            makePayment("p2", "c1", 100_000L, isVoided = true),
            makePayment("p3", "c2", 5_890_000L),
            makePayment("p4", "c4", 2_500_000L)
        )
        val returns = listOf(
            SalesReturn(
                id = "r1",
                returnNumber = "RET-1",
                invoiceId = "i4",
                invoiceNumber = "INV-i4",
                customerId = "c2",
                customerName = "Jahangir mama",
                warehouseId = "wh-1",
                totalReturnAmountMinor = 0L,
                totalCogsReversalMinor = 0L,
                refundOption = ReturnRefundOption.CUSTOMER_CREDIT.name,
                isPosted = true
            )
        )
        val adjustments = listOf(
            JournalEntry(
                id = "adj-1",
                entryNumber = "JE-1",
                entryDate = 1000L,
                descriptionEn = "Opening Due",
                descriptionBn = "পূর্বের বকেয়া",
                referenceType = CustomerLedgerAdjustment.DEBIT,
                referenceId = "c1",
                totalDebitMinor = 0L,
                totalCreditMinor = 0L,
                isPosted = true,
                isReversed = false
            )
        )

        val metrics = SalesCustomerLedgerUiLogic.buildCustomerMetricsList(
            customers = listOf(cDue, cSettled, cCreditMaster, cCreditNet),
            invoices = invoices,
            payments = payments,
            returns = returns,
            customerAdjustments = adjustments
        )
        val byId = metrics.associateBy { it.customer.id }

        val m1 = byId["c1"]!!
        assertEquals("HM", m1.initials)
        assertEquals(13_800_000L, m1.totalPurchaseMinor)
        assertEquals(10_292_000L, m1.totalPaymentMinor)
        assertEquals(3_508_000L, m1.outstandingDueMinor)
        assertEquals(0L, m1.advanceCreditMinor)
        assertEquals(CustomerAccountStatus.DUE, m1.status)
        assertTrue(m1.isOverCreditLimit)

        val m2 = byId["c2"]!!
        assertEquals("JM", m2.initials)
        assertEquals(5_890_000L, m2.totalPurchaseMinor)
        assertEquals(5_890_000L, m2.totalPaymentMinor)
        assertEquals(0L, m2.outstandingDueMinor)
        assertEquals(0L, m2.advanceCreditMinor)
        assertEquals(CustomerAccountStatus.SETTLED, m2.status)
        assertFalse(m2.isOverCreditLimit)

        val m3 = byId["c3"]!!
        assertEquals(CustomerAccountStatus.ADVANCE_CREDIT, m3.status)
        assertEquals(500_000L, m3.advanceCreditMinor)

        val m4 = byId["c4"]!!
        assertEquals(CustomerAccountStatus.ADVANCE_CREDIT, m4.status)
        assertEquals(500_000L, m4.advanceCreditMinor)

        val summary = SalesCustomerLedgerUiLogic.computeDirectorySummary(metrics)
        assertEquals(4, summary.totalCustomers)
        assertEquals(3_508_000L, summary.totalOutstandingDueMinor)
        assertEquals(1_000_000L, summary.totalCustomerCreditMinor)
        assertEquals(1, summary.dueCustomerCount)
        assertEquals(1, summary.settledCustomerCount)
        assertEquals(2, summary.creditCustomerCount)
    }

    @Test
    fun searchFilterAndSort_supportNameCodeBanglaEnglishPhonesAndAllStatuses() {
        val customers = listOf(
            makeCustomer("1", "CUST-9668", "Hasan Mojumdar", "01866482142", 3_508_000L, 5_000_000L),
            makeCustomer("2", "CUST-1060", "Jahangir mama", "+8801758967461", 1_090_000L, 1_000_000L),
            makeCustomer("3", "CUST-2002", "Alpha Settled", "01911000111", 0L, 500_000L),
            makeCustomer("4", "CUST-3003", "Beta Advance", "01611000222", -250_000L, 800_000L)
        )
        val invoices = listOf(
            makeInvoice("i1", "1", 13_800_000L),
            makeInvoice("i2", "2", 5_890_000L),
            makeInvoice("i3", "3", 2_000_000L)
        )
        val metrics = SalesCustomerLedgerUiLogic.buildCustomerMetricsList(
            customers = customers,
            invoices = invoices,
            payments = emptyList(),
            returns = emptyList(),
            customerAdjustments = emptyList()
        )

        // Search by name
        assertEquals(
            listOf("2"),
            SalesCustomerLedgerUiLogic.filterAndSort(metrics, "jahangir", CustomerLedgerFilterState()).map { it.customer.id }
        )
        // Search by customer code
        assertEquals(
            listOf("1"),
            SalesCustomerLedgerUiLogic.filterAndSort(metrics, "9668", CustomerLedgerFilterState()).map { it.customer.id }
        )
        // Search by local phone matching +880 stored number
        assertEquals(
            listOf("2"),
            SalesCustomerLedgerUiLogic.filterAndSort(metrics, "01758967461", CustomerLedgerFilterState()).map { it.customer.id }
        )
        // Search using Bangla digits
        assertEquals(
            listOf("1"),
            SalesCustomerLedgerUiLogic.filterAndSort(metrics, "০১৮৬৬", CustomerLedgerFilterState()).map { it.customer.id }
        )

        // Filter tests
        assertEquals(
            listOf("1", "2"),
            SalesCustomerLedgerUiLogic.filterAndSort(
                metrics,
                "",
                CustomerLedgerFilterState(statusFilter = CustomerPaymentStatusFilter.HAS_DUE)
            ).map { it.customer.id }
        )
        assertEquals(
            listOf("3"),
            SalesCustomerLedgerUiLogic.filterAndSort(
                metrics,
                "",
                CustomerLedgerFilterState(statusFilter = CustomerPaymentStatusFilter.SETTLED)
            ).map { it.customer.id }
        )
        assertEquals(
            listOf("4"),
            SalesCustomerLedgerUiLogic.filterAndSort(
                metrics,
                "",
                CustomerLedgerFilterState(statusFilter = CustomerPaymentStatusFilter.HAS_CREDIT)
            ).map { it.customer.id }
        )
        assertEquals(
            listOf("2"),
            SalesCustomerLedgerUiLogic.filterAndSort(
                metrics,
                "",
                CustomerLedgerFilterState(statusFilter = CustomerPaymentStatusFilter.OVER_CREDIT_LIMIT)
            ).map { it.customer.id }
        )

        // Sort tests
        assertEquals(
            listOf("3", "4", "1", "2"),
            SalesCustomerLedgerUiLogic.filterAndSort(
                metrics,
                "",
                CustomerLedgerFilterState(sortOption = CustomerLedgerSortOption.NAME_A_TO_Z)
            ).map { it.customer.id }
        )
        assertEquals(
            listOf("4", "1", "2", "3"),
            SalesCustomerLedgerUiLogic.filterAndSort(
                metrics,
                "",
                CustomerLedgerFilterState(sortOption = CustomerLedgerSortOption.CREDIT_HIGH_TO_LOW)
            ).map { it.customer.id }
        )
    }

    @Test
    fun formattingAndInitials_matchIndianBdtGrouping() {
        assertEquals("৳\u00A04,85,260.00", SalesCustomerLedgerUiLogic.formatBdtIndian(48_526_000L, alwaysShowDecimals = true))
        assertEquals("৳\u00A01,38,000", SalesCustomerLedgerUiLogic.formatBdtIndian(13_800_000L, alwaysShowDecimals = false))
        assertEquals("৳\u00A035,080.00", SalesCustomerLedgerUiLogic.formatBdtIndian(3_508_000L, alwaysShowDecimals = true))
        assertEquals("HM", SalesCustomerLedgerUiLogic.extractInitials("Hasan Mojumdar"))
        assertEquals("JM", SalesCustomerLedgerUiLogic.extractInitials("Jahangir mama"))
        assertEquals("RA", SalesCustomerLedgerUiLogic.extractInitials("Rana"))
    }
}
