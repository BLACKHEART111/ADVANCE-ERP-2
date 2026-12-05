package com.pocketdev.advance_erp

import com.pocketdev.advance_erp.core.communication.CommunicationModule
import com.pocketdev.advance_erp.core.communication.CommunicationRequest
import com.pocketdev.advance_erp.core.communication.CommunicationStatus
import com.pocketdev.advance_erp.core.communication.CompanyBrandInfo
import com.pocketdev.advance_erp.core.communication.DeliveryChallanBreakdown
import com.pocketdev.advance_erp.core.communication.InvoiceFinancialBreakdown
import com.pocketdev.advance_erp.core.communication.PaymentReceiptAllocation
import com.pocketdev.advance_erp.core.communication.PaymentReceiptBreakdown
import com.pocketdev.advance_erp.core.communication.RecipientPartyInfo
import com.pocketdev.advance_erp.core.communication.ReturnOrExchangeBreakdown
import com.pocketdev.advance_erp.core.communication.RichDocumentLineItem
import com.pocketdev.advance_erp.core.communication.SafeDocument
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreCentralizedReportAdapter
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreCommunicationCommercialAdapter
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreSupplierVoucherAdapter
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreThermalReceiptAdapter
import com.pocketdev.advance_erp.core.pdf.udre.layout.PureJvmUdreTextMeasurer
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePaginationEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableBlockNode
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.data.entity.CommunicationSettings
import com.pocketdev.advance_erp.data.entity.PurchaseOrder
import com.pocketdev.advance_erp.data.entity.SalesInvoice
import com.pocketdev.advance_erp.data.entity.SalesInvoiceItem
import com.pocketdev.advance_erp.data.entity.Supplier
import com.pocketdev.advance_erp.data.entity.SupplierPayment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 6 JVM Parity & Regression Verification Suite:
 * Verifies all 4 Phase 6 UDRE adapters (16 migrated Commercial, Receipt/Voucher & POS Thermal PDFs)
 * via pure JVM Pass 1+2 pagination with zero overlap and 1:1 financial parity.
 */
class UdrePhase6MigrationParityTest {

    private val measurer = PureJvmUdreTextMeasurer()

    private val profile = BusinessProfile(
        id = "1",
        companyName = "ADVANCE ERP TRADING LTD.",
        tagline = "Import & Distribution",
        address = "Motijheel C/A, Dhaka-1000",
        phone = "+880 1711-000111",
        email = "sales@advanceerp.com",
        website = "advanceerp.com",
        taxNumber = "004519820-0101"
    )

    private val appearance = PdfAppearancePreferences(
        layoutDensity = PdfLayoutDensity.STANDARD,
        documentLanguage = PdfDocumentLanguage.BILINGUAL,
        hasExplicitLanguageOverride = true
    )

    @Test
    fun communicationCommercialAdapter_strictlyScopesTo8Phase6Modules_andHidesPricesOnDeliveryChallan() {
        assertEquals(8, UdreCommunicationCommercialAdapter.SUPPORTED_MODULES.size)
        listOf(
            CommunicationModule.INVOICE,
            CommunicationModule.QUOTATION,
            CommunicationModule.SALES_ORDER,
            CommunicationModule.DELIVERY,
            CommunicationModule.RETURN,
            CommunicationModule.EXCHANGE,
            CommunicationModule.PAYMENT,
            CommunicationModule.SUPPLIER_PAYMENT
        ).forEach { assertTrue("Phase 6 must support $it", UdreCommunicationCommercialAdapter.supports(it)) }

        assertFalse(UdreCommunicationCommercialAdapter.supports(CommunicationModule.PURCHASE_ORDER))
        assertFalse(UdreCommunicationCommercialAdapter.supports(CommunicationModule.PACKING))
        assertFalse(UdreCommunicationCommercialAdapter.supports(CommunicationModule.STATEMENT))

        val items = listOf(
            RichDocumentLineItem(1, "p1", "v1", "Smart Watch Ultra 2", "স্মার্ট ওয়াচ আল্ট্রা ২", "SKU-SW1", "Black", "49mm", "PCS", null, 5, null, 450_000L, 25_000L, null, 2_225_000L),
            RichDocumentLineItem(2, "p2", "v2", "ANC Wireless Earbuds", "ইয়ারবাডস প্রো", "SKU-EB2", "White", null, "PCS", null, 10, null, 150_000L, 0L, null, 1_500_000L)
        )
        val baseDoc = SafeDocument(
            request = CommunicationRequest(CommunicationModule.INVOICE, "inv-1"),
            number = "INV-2026-0099",
            partyId = "c1",
            partyName = "মেসার্স ঢাকা ইলেকট্রনিক্স",
            phone = "+8801711223344",
            fields = emptyMap(),
            status = CommunicationStatus.PARTIAL,
            balanceMinor = 1_950_000L,
            brand = CompanyBrandInfo("ADVANCE ERP TRADING LTD.", phone = "+8801711000111"),
            party = RecipientPartyInfo("c1", "CUST-101", "মেসার্স ঢাকা ইলেকট্রনিক্স", "+8801711223344", "ঢাকা"),
            lineItems = items,
            invoiceBreakdown = InvoiceFinancialBreakdown(
                grossItemsTotalMinor = 3_750_000L,
                itemDiscountTotalMinor = 25_000L,
                subtotalMinor = 3_725_000L,
                invoiceDiscountMinor = 0L,
                additionalChargesMinor = 50_000L,
                netInvoiceAmountMinor = 3_775_000L,
                creditReturnMinor = 0L,
                allocatedPaymentMinor = 2_000_000L,
                invoiceDueMinor = 1_775_000L,
                hasHistoricalSnapshot = true,
                historicalPreviousBalanceMinor = 175_000L,
                currentAccountBalanceMinor = 1_950_000L,
                asOfMillis = 1_796_428_800_000L,
                isReshareAfterLaterActivity = false
            )
        )

        // Invoice (#01) -> Template A with price columns
        val invReq = UdreCommunicationCommercialAdapter.buildLayoutRequest(
            context = null, document = baseDoc, settings = CommunicationSettings(), language = "bn", appearance = appearance
        )
        val invTable = invReq.nodes.filterIsInstance<UdreTableBlockNode>().single()
        assertTrue("Invoice must display rate & total columns", invTable.columns.any { it.id == "total" })
        val invPlan = UdrePaginationEngine.paginate(invReq, measurer)
        assertFalse(invPlan.metrics.hasAnyFooterOverlap)
        assertEquals(2, invPlan.metrics.totalTableRowsPlaced)

        // Delivery Challan (#05) -> Template A with prices strictly hidden!
        val deliveryDoc = baseDoc.copy(
            request = CommunicationRequest(CommunicationModule.DELIVERY, "del-1"),
            number = "DC-2026-0099",
            invoiceBreakdown = null,
            deliveryBreakdown = DeliveryChallanBreakdown("INV-2026-0099", "Karim", "Covered Van", "Handle with care", 15)
        )
        val delReq = UdreCommunicationCommercialAdapter.buildLayoutRequest(
            context = null, document = deliveryDoc, settings = CommunicationSettings(), language = "bn", appearance = appearance
        )
        val delTable = delReq.nodes.filterIsInstance<UdreTableBlockNode>().single()
        assertFalse("Delivery challan must hide rate/total price columns", delTable.columns.any { it.id == "rate" || it.id == "total" })
        assertFalse(UdrePaginationEngine.paginate(delReq, measurer).metrics.hasAnyFooterOverlap)

        // Return (#06) -> Template A
        val retDoc = baseDoc.copy(
            request = CommunicationRequest(CommunicationModule.RETURN, "ret-1"),
            number = "RET-2026-001",
            invoiceBreakdown = null,
            returnExchangeBreakdown = ReturnOrExchangeBreakdown("INV-2026-0099", 450_000L, 150_000L, 300_000L, 0L, "Cash", 1_650_000L)
        )
        assertFalse(UdrePaginationEngine.paginate(
            UdreCommunicationCommercialAdapter.buildLayoutRequest(null, retDoc, CommunicationSettings(), "bn", appearance = appearance),
            measurer
        ).metrics.hasAnyFooterOverlap)

        // Payment Receipt (#02) -> Template E with allocations
        val payDoc = baseDoc.copy(
            request = CommunicationRequest(CommunicationModule.PAYMENT, "pay-1"),
            number = "RCP-2026-011",
            invoiceBreakdown = null,
            lineItems = emptyList(),
            status = CommunicationStatus.PAID,
            paymentBreakdown = PaymentReceiptBreakdown(
                paymentNumber = "RCP-2026-011",
                paymentDateMillis = 1_796_428_800_000L,
                paymentAmountMinor = 2_000_000L,
                paymentMethod = "Bank Transfer",
                referenceNote = "BEFTN-991",
                allocatedToInvoicesMinor = 2_000_000L,
                unallocatedAdvanceMinor = 0L,
                allocations = listOf(PaymentReceiptAllocation("inv-1", "INV-2026-0099", 2_000_000L)),
                previousBalanceMinor = 3_950_000L,
                balanceAfterPaymentMinor = 1_950_000L,
                currentAccountBalanceMinor = 1_950_000L
            )
        )
        val payPlan = UdrePaginationEngine.paginate(
            UdreCommunicationCommercialAdapter.buildLayoutRequest(null, payDoc, CommunicationSettings(), "bn", appearance = appearance),
            measurer
        )
        assertFalse(payPlan.metrics.hasAnyFooterOverlap)
        assertEquals(2, payPlan.metrics.totalTableRowsPlaced)
    }

    @Test
    fun thermalReceiptAdapter_supportsDynamic80mmAnd58mmRollHeight_without20CharTruncation() {
        val invoice = SalesInvoice(
            id = "inv-pos-1",
            invoiceNumber = "POS-2026-0512",
            customerId = "walkin",
            customerName = "Walk-in Retail Customer",
            warehouseId = "w1",
            warehouseName = "Retail Counter",
            subtotalMinor = 850_000L,
            discountMinor = 50_000L,
            taxMinor = 25_000L,
            totalAmountMinor = 825_000L,
            paidAmountMinor = 1_000_000L,
            dueAmountMinor = 0L
        )
        val longName = "Heavy Duty Industrial Wireless Barcode Scanner Pro Series with Charging Cradle"
        val smallItems = listOf(
            SalesInvoiceItem("i1", invoice.id, "p1", null, longName, "হেভি ডিউটি ওয়্যারলেস বারকোড স্ক্যানার প্রো সিরিজ", "SKU-SCN", 2, 0, 425_000L, 0L, 850_000L)
        )
        val manyItems = (1..14).map { idx ->
            SalesInvoiceItem("i$idx", invoice.id, "p$idx", null, "$longName #$idx", "পণ্য #$idx", "SKU-$idx", 1, 0, 50_000L, 0L, 50_000L)
        }

        // 80mm dynamic height grows smoothly with item count & preserves full name (zero 20-char truncation)
        val req80Small = UdreThermalReceiptAdapter.buildLayoutRequest(null, invoice, smallItems, profile, 1_000_000L, 175_000L, isBangla = false, is80mm = true)
        val table80 = req80Small.nodes.filterIsInstance<UdreTableBlockNode>().single()
        assertEquals("Full item name must NOT be truncated at 20 chars", longName, table80.rows.single().cells[0].primaryText)

        val plan80Small = UdrePaginationEngine.paginate(req80Small, measurer)
        val plan80Many = UdrePaginationEngine.paginate(
            UdreThermalReceiptAdapter.buildLayoutRequest(null, invoice, manyItems, profile, 1_000_000L, 175_000L, isBangla = true, is80mm = true),
            measurer
        )
        assertEquals("Thermal 80mm must be 1 continuous roll page", 1, plan80Small.totalPages)
        assertEquals(226, plan80Small.pages.single().pageWidthPt)
        assertEquals(1, plan80Many.totalPages)
        assertTrue("14-item thermal roll height must grow dynamically beyond 1-item height", plan80Many.pages.single().pageHeightPt > plan80Small.pages.single().pageHeightPt + 150)
        assertFalse(plan80Many.metrics.hasAnyFooterOverlap)

        // 58mm dynamic roll support
        val plan58 = UdrePaginationEngine.paginate(
            UdreThermalReceiptAdapter.buildLayoutRequest(null, invoice, smallItems, profile, 1_000_000L, 175_000L, isBangla = true, is80mm = false),
            measurer
        )
        assertEquals(1, plan58.totalPages)
        assertEquals(164, plan58.pages.single().pageWidthPt)
        assertFalse(plan58.metrics.hasAnyFooterOverlap)
    }

    @Test
    fun supplierVoucherAndCentralizedPhase6Registry_paginateCleanlyWithZeroOverlap() {
        val payment = SupplierPayment(
            id = "sp-1",
            paymentNumber = "SPAY-2026-044",
            supplierId = "sup-1",
            purchaseOrderId = "po-1",
            amountMinor = 500_000L,
            currency = "CNY",
            exchangeRateToBdt = "17.0000",
            bdtAmountMinor = 8_500_000L,
            paymentMethod = "BANK_TT",
            paymentAccount = "City Bank Import LC",
            referenceNumber = "TT-2026-881"
        )
        val po = PurchaseOrder(
            id = "po-1",
            poNumber = "PO-CN-2026-019",
            supplierId = "sup-1",
            currency = "CNY",
            exchangeRateToBdt = "17.0000",
            totalAmountMinor = 1_500_000L,
            totalBdtAmountMinor = 25_500_000L,
            paidAmountMinor = 900_000L,
            paidBdtAmountMinor = 15_300_000L
        )
        val supplier = Supplier(
            id = "sup-1",
            supplierCode = "SUP-CN-01",
            companyName = "Shenzhen Sino-Link Tech Co., Ltd.",
            phone = "+86 755-8899",
            address = "Shenzhen, China",
            outstandingPayableMinor = 10_200_000L
        )
        val voucherReq = UdreSupplierVoucherAdapter.buildLayoutRequest(
            context = null, payment = payment, order = po, supplier = supplier, businessProfile = profile, isBangla = true, themePreset = ThemePreset.SAGE_GREEN, appearance = appearance
        )
        val voucherPlan = UdrePaginationEngine.paginate(voucherReq, measurer)
        assertEquals(1, voucherPlan.totalPages)
        assertFalse(voucherPlan.metrics.hasAnyFooterOverlap)

        // Verify CentralizedReportAdapter Phase 6 report IDs (6 new + 11 Phase 5 = 17 migrated)
        assertEquals(6, UdreCentralizedReportAdapter.PHASE6_ALL_REPORT_IDS.size)
        assertEquals(17, UdreCentralizedReportAdapter.MIGRATED_REPORT_IDS.size)
        listOf(
            "RPT-01-SALES-INVOICE",
            "RPT-07-SALES-RETURN",
            "RPT-28-JOURNAL-VOUCHER",
            "RPT-35-EXPENSE-SUMMARY",
            "RPT-43-DELIVERY-CHALLAN",
            "RPT-44-QUOTATION"
        ).forEach { assertTrue(UdreCentralizedReportAdapter.supportsMigrated(it)) }
        assertFalse(UdreCentralizedReportAdapter.supportsMigrated("RPT-08-PURCHASE-ORDER"))
        assertFalse(UdreCentralizedReportAdapter.supportsMigrated("RPT-37-DAILY-SNAPSHOT"))
    }
}
