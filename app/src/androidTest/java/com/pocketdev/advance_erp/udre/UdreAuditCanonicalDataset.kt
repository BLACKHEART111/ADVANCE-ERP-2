package com.pocketdev.advance_erp.udre

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.pocketdev.advance_erp.core.ai.StockForecastItem
import com.pocketdev.advance_erp.core.ai.StockForecastSummary
import com.pocketdev.advance_erp.core.ai.StockVelocityLevel
import com.pocketdev.advance_erp.core.communication.CommunicationModule
import com.pocketdev.advance_erp.core.communication.CommunicationRequest
import com.pocketdev.advance_erp.core.communication.CommunicationStatus
import com.pocketdev.advance_erp.core.communication.CompanyBrandInfo
import com.pocketdev.advance_erp.core.communication.DeliveryChallanBreakdown
import com.pocketdev.advance_erp.core.communication.DueReminderBreakdown
import com.pocketdev.advance_erp.core.communication.InvoiceFinancialBreakdown
import com.pocketdev.advance_erp.core.communication.LedgerStatementBreakdown
import com.pocketdev.advance_erp.core.communication.LedgerStatementRow
import com.pocketdev.advance_erp.core.communication.PaymentReceiptAllocation
import com.pocketdev.advance_erp.core.communication.PaymentReceiptBreakdown
import com.pocketdev.advance_erp.core.communication.RecipientPartyInfo
import com.pocketdev.advance_erp.core.communication.ReturnOrExchangeBreakdown
import com.pocketdev.advance_erp.core.communication.RichDocumentLineItem
import com.pocketdev.advance_erp.core.communication.SafeDocument
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.security.UserRole
import com.pocketdev.advance_erp.core.util.CompanyBrandingHelper
import com.pocketdev.advance_erp.core.util.CustomReportPdfConfig
import com.pocketdev.advance_erp.core.util.LabelSheetFormat
import com.pocketdev.advance_erp.core.util.PoExportDataBuilder
import com.pocketdev.advance_erp.core.util.ProductLabelData
import com.pocketdev.advance_erp.core.util.ValidatedSupplierPoExport
import com.pocketdev.advance_erp.core.util.VaultExportPackage
import com.pocketdev.advance_erp.core.util.ImportVaultExportBuilder
import com.pocketdev.advance_erp.core.util.VaultExportRequest
import com.pocketdev.advance_erp.core.util.VaultExportScope
import com.pocketdev.advance_erp.data.dao.InventoryReconciliationItemWithDetails
import com.pocketdev.advance_erp.data.dao.StockItemOverview
import com.pocketdev.advance_erp.data.dao.StockMovementWithDetails
import com.pocketdev.advance_erp.data.entity.AdditionalCostCategory
import com.pocketdev.advance_erp.data.entity.AdditionalProductCost
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.data.entity.CommunicationSettings
import com.pocketdev.advance_erp.data.entity.Customer
import com.pocketdev.advance_erp.data.entity.CustomerPayment
import com.pocketdev.advance_erp.data.entity.ExpenseVoucher
import com.pocketdev.advance_erp.data.entity.ImportCostItem
import com.pocketdev.advance_erp.data.entity.ImportShipment
import com.pocketdev.advance_erp.data.entity.InventoryCostLayer
import com.pocketdev.advance_erp.data.entity.InventoryReconciliation
import com.pocketdev.advance_erp.data.entity.InvoiceStatus
import com.pocketdev.advance_erp.data.entity.JournalEntry
import com.pocketdev.advance_erp.data.entity.JournalLine
import com.pocketdev.advance_erp.data.entity.LandedCostSnapshot
import com.pocketdev.advance_erp.data.entity.PaymentAllocation
import com.pocketdev.advance_erp.data.entity.Product
import com.pocketdev.advance_erp.data.entity.ProductCategory
import com.pocketdev.advance_erp.data.entity.ProductVariant
import com.pocketdev.advance_erp.data.entity.PurchaseOrder
import com.pocketdev.advance_erp.data.entity.PurchaseOrderItem
import com.pocketdev.advance_erp.data.entity.PurchaseOrderStatus
import com.pocketdev.advance_erp.data.entity.ReceiptStatus
import com.pocketdev.advance_erp.data.entity.ReturnRefundOption
import com.pocketdev.advance_erp.data.entity.SaleLayerAllocation
import com.pocketdev.advance_erp.data.entity.SalesInvoice
import com.pocketdev.advance_erp.data.entity.SalesInvoiceItem
import com.pocketdev.advance_erp.data.entity.SalesReturn
import com.pocketdev.advance_erp.data.entity.SalesReturnLayerAllocation
import com.pocketdev.advance_erp.data.entity.ShipmentCarton
import com.pocketdev.advance_erp.data.entity.ShipmentStatus
import com.pocketdev.advance_erp.data.entity.ShippingMethod
import com.pocketdev.advance_erp.data.entity.StockMovement
import com.pocketdev.advance_erp.data.entity.Supplier
import com.pocketdev.advance_erp.data.entity.SupplierPayment
import com.pocketdev.advance_erp.data.entity.Warehouse
import com.pocketdev.advance_erp.data.entity.WarehouseReceipt
import com.pocketdev.advance_erp.data.entity.WarehouseReceiptItem
import com.pocketdev.advance_erp.domain.model.AccountSummaryItem
import com.pocketdev.advance_erp.domain.model.BalanceSheet
import com.pocketdev.advance_erp.domain.model.BusinessSummaryDashboardData
import com.pocketdev.advance_erp.domain.model.ControlCenterFilterState
import com.pocketdev.advance_erp.domain.model.DateRangeOption
import com.pocketdev.advance_erp.domain.model.ImportVaultDataset
import com.pocketdev.advance_erp.domain.model.ImportVaultFilter
import com.pocketdev.advance_erp.domain.model.LedgerReport
import com.pocketdev.advance_erp.domain.model.PartyLedgerStatement
import com.pocketdev.advance_erp.domain.model.ProfitAndLossStatement
import com.pocketdev.advance_erp.domain.model.ReportCategory
import com.pocketdev.advance_erp.domain.model.UnifiedTransactionItem
import com.pocketdev.advance_erp.domain.repository.CustomerLedgerEntry
import com.pocketdev.advance_erp.domain.repository.CustomerWiseSalesItem
import com.pocketdev.advance_erp.domain.repository.InventoryValuationBreakdown
import com.pocketdev.advance_erp.domain.repository.ProductWiseSalesItem
import com.pocketdev.advance_erp.domain.repository.SalesReportSummary
import com.pocketdev.advance_erp.domain.repository.WarehouseValuationItem
import java.io.File
import java.io.FileOutputStream

/**
 * Deterministic, synthetic ERP canonical dataset for UDRE Phase 1 baseline PDF capture and
 * Phases 5-10 1:1 financial & visual verification.
 * Runs ONLY inside isolated `com.pocketdev.advance_erp2.communicationqa`.
 */
object UdreAuditCanonicalDataset {

    const val BASE_TIME_MS: Long = 1_764_806_400_000L // Fixed deterministic timestamp (2025-12-04T00:00:00Z)
    private const val DAY_MS: Long = 86_400_000L

    data class Bundle(
        val logoPath: String,
        val thumbPathA: String,
        val thumbPathB: String,
        val businessProfile: BusinessProfile,
        val companyBrand: CompanyBrandInfo,
        val communicationSettings: CommunicationSettings,
        val customers: List<Customer>,
        val suppliers: List<Supplier>,
        val products: List<Product>,
        val productsMap: Map<String, Product>,
        val variants: List<ProductVariant>,
        val variantsMap: Map<String, ProductVariant>,
        val itemImagePaths: Map<String, String>,
        val invoices: List<SalesInvoice>,
        val invoiceItems: List<SalesInvoiceItem>,
        val salesReturns: List<SalesReturn>,
        val salesReportSummary: SalesReportSummary,
        val customerWiseSales: List<CustomerWiseSalesItem>,
        val productWiseSales: List<ProductWiseSalesItem>,
        val customerLedgerEntries: List<CustomerLedgerEntry>,
        val purchaseOrders: List<PurchaseOrder>,
        val poCny: PurchaseOrder,
        val poCnyItems: List<PurchaseOrderItem>,
        val poUsd: PurchaseOrder,
        val poUsdItems: List<PurchaseOrderItem>,
        val supplierPayment: SupplierPayment,
        val shipment: ImportShipment,
        val cartons: List<ShipmentCarton>,
        val importCosts: List<ImportCostItem>,
        val landedSnapshots: List<LandedCostSnapshot>,
        val warehouseReceipt: WarehouseReceipt,
        val warehouseReceiptItems: List<WarehouseReceiptItem>,
        val costLayers: List<InventoryCostLayer>,
        val stockOverviews: List<StockItemOverview>,
        val stockMovements: List<StockMovement>,
        val stockMovementDetails: List<StockMovementWithDetails>,
        val valuationBreakdown: InventoryValuationBreakdown,
        val reconciliation: InventoryReconciliation,
        val reconciliationItems: List<InventoryReconciliationItemWithDetails>,
        val coaTriples: List<Pair<String, Triple<String, String, String>>>,
        val journalEntry: JournalEntry,
        val journalLines: List<JournalLine>,
        val trialBalance: List<Triple<String, String, Long>>,
        val profitAndLoss: ProfitAndLossStatement,
        val balanceSheet: BalanceSheet,
        val expenseVouchers: List<ExpenseVoucher>,
        val stockForecastSummary: StockForecastSummary,
        val controlCenterFilter: ControlCenterFilterState,
        val controlCenterSummary: BusinessSummaryDashboardData,
        val controlCenterTransactions: List<UnifiedTransactionItem>,
        val customReportConfig: CustomReportPdfConfig,
        val customerStatementReport: LedgerReport,
        val supplierStatementReport: LedgerReport,
        val vaultPackages: Map<VaultExportScope, VaultExportPackage>,
        val communicationDocuments: Map<CommunicationModule, SafeDocument>,
        val validatedSupplierPoExport: ValidatedSupplierPoExport,
        val labelData: ProductLabelData
    )

    fun build(context: Context): Bundle {
        require(context.packageName == "com.pocketdev.advance_erp2.communicationqa") {
            "Canonical audit assets must ONLY be generated inside isolated com.pocketdev.advance_erp2.communicationqa"
        }

        val assetDir = File(context.cacheDir, "udre_audit_assets").apply { mkdirs() }
        val logoFile = File(assetDir, "udre_test_logo.png")
        val thumbFileA = File(assetDir, "udre_thumb_a.png")
        val thumbFileB = File(assetDir, "udre_thumb_b.png")
        writeSamplePng(logoFile, width = 280, height = 96, bgHex = 0xFF2D1B4E.toInt(), accentHex = 0xFF299DB2.toInt())
        writeSamplePng(thumbFileA, width = 140, height = 140, bgHex = 0xFFEDE9FE.toInt(), accentHex = 0xFF6A1B9A.toInt())
        writeSamplePng(thumbFileB, width = 140, height = 140, bgHex = 0xFFE0F2FE.toInt(), accentHex = 0xFF0369A1.toInt())
        writeSampleSignature(context)

        val profile = BusinessProfile(
            id = "default_profile",
            companyName = "DELTA APEX TRADING BD (অডিট ডেমো)",
            taxNumber = "BIN-009988776-0102",
            phone = "+880 1700-112233",
            email = "accounts@deltaapex.example.com",
            address = "House 42, Road 11, Tejgaon I/A, Dhaka-1208",
            defaultCurrency = "BDT",
            logoPath = logoFile.absolutePath,
            updatedAt = BASE_TIME_MS,
            website = "www.deltaapex.example.com",
            tagline = "Global Sourcing • Wholesale Distribution"
        )
        val brand = CompanyBrandInfo(
            companyName = profile.companyName,
            tagline = profile.tagline,
            address = profile.address,
            phone = profile.phone,
            email = profile.email,
            website = profile.website,
            binNumber = profile.taxNumber,
            currencyCode = "BDT",
            logoPath = logoFile.absolutePath
        )
        val commSettings = CommunicationSettings(
            includePdf = true,
            includePreviousDue = true,
            includeInvoiceAmount = true,
            includePaymentDetails = true,
            includeInvoiceDue = true,
            includeOutstanding = true,
            includeMethodReference = true,
            includeInstructions = true,
            includeReminder = true,
            includeSignature = true,
            defaultLanguage = "bn",
            paymentInstructions = "Payable via Bank Transfer / bKash Merchant within 7 working days.",
            bankDetails = "Prime Bank PLC · A/C 2104-998877-01 · Tejgaon Br.",
            showProductPhoto = true,
            showVariantSku = true,
            showQrCode = true,
            defaultPaymentTerms = "7 Days Net Credit"
        )

        val customers = listOf(
            Customer(
                id = "cust-1",
                customerCode = "CUST-101",
                name = "মেসার্স আল-নূর ট্রেডিং কর্পোরেশন (Al-Noor Corporation)",
                phone = "01711-000101",
                email = "alnoor@example.com",
                address = "45 Nawabpur Road, Old Dhaka",
                creditLimitMinor = 500_000_00L,
                outstandingBalanceMinor = 39_500_00L,
                createdAt = BASE_TIME_MS - 60L * DAY_MS
            ),
            Customer(
                id = "cust-2",
                customerCode = "CUST-102",
                name = "বসুন্ধরা ইলেকট্রনিক্স অ্যান্ড হার্ডওয়্যার হাব",
                phone = "01812-000102",
                email = "bashundhara@example.com",
                address = "Sector 7, Uttara, Dhaka-1230",
                creditLimitMinor = 300_000_00L,
                outstandingBalanceMinor = 25_000_00L,
                createdAt = BASE_TIME_MS - 50L * DAY_MS
            ),
            Customer(
                id = "cust-3",
                customerCode = "CUST-103",
                name = "চট্টগ্রাম মেগা সুপারস্টোর লিমিটেড",
                phone = "01913-000103",
                address = "Agrabad Commercial Area, Chattogram",
                creditLimitMinor = 200_000_00L,
                outstandingBalanceMinor = -4_500_00L,
                createdAt = BASE_TIME_MS - 40L * DAY_MS
            )
        )

        val suppliers = listOf(
            Supplier(
                id = "sup-1",
                supplierCode = "SUP-CN-01",
                companyName = "Shenzhen Sino-Link Smart Hardware Co., Ltd.",
                contactPerson = "Mr. Wei Zhang",
                phone = "+86 755-8899-1100",
                email = "wei@sinolink.example.cn",
                address = "Bldg 14, Bao'an Industrial Zone, Shenzhen, China",
                country = "China",
                currency = "CNY",
                outstandingPayableMinor = 102_000_00L,
                createdAt = BASE_TIME_MS - 90L * DAY_MS
            ),
            Supplier(
                id = "sup-2",
                supplierCode = "SUP-US-02",
                companyName = "Guangzhou Apex Industrial Components Co.",
                contactPerson = "Ms. Lin Mei",
                phone = "+86 20-3344-5566",
                address = "Baiyun Logistics Hub, Guangzhou, China",
                country = "China",
                currency = "USD",
                outstandingPayableMinor = 48_000_00L,
                createdAt = BASE_TIME_MS - 80L * DAY_MS
            )
        )

        val products = listOf(
            Product(
                id = "prod-1",
                categoryId = "cat-elec",
                nameEn = "Heavy Duty Industrial Wireless Barcode Scanner Pro Series with Charging Cradle",
                nameBn = "হ্যাভি ডিউটি ইন্ডাস্ট্রিয়াল ওয়্যারলেস বারকোড স্ক্যানার প্রো ও চার্জিং ডক",
                baseSku = "SKU-SCN-PRO",
                barcode = "8901234560012",
                qrCode = "ADV|PROD|SKU-SCN-PRO",
                unit = "PCS",
                purchasePriceMinor = 2_400_00L,
                sellingPriceMinor = 4_000_00L,
                minStockAlert = 15,
                createdAt = BASE_TIME_MS - 70L * DAY_MS,
                updatedAt = BASE_TIME_MS - 1L * DAY_MS
            ),
            Product(
                id = "prod-2",
                categoryId = "cat-prt",
                nameEn = "Thermal Bluetooth POS Receipt Printer 80mm High Speed Auto-Cutter",
                nameBn = "থার্মাল ব্লুটুথ পজ রিসিট প্রিন্টার ৮০মিমি অটো-কাটার",
                baseSku = "SKU-PRT-80",
                barcode = "8901234560029",
                qrCode = "ADV|PROD|SKU-PRT-80",
                unit = "PCS",
                purchasePriceMinor = 3_100_00L,
                sellingPriceMinor = 5_200_00L,
                minStockAlert = 10,
                createdAt = BASE_TIME_MS - 65L * DAY_MS,
                updatedAt = BASE_TIME_MS - 1L * DAY_MS
            ),
            Product(
                id = "prod-3",
                categoryId = "cat-acc",
                nameEn = "Stainless Vacuum Insulated Flask 750ml Gift Pack",
                nameBn = "স্টেইনলেস ভ্যাকুয়াম ইনসুলেটেড ফ্লাস্ক ৭৫০মিলি",
                baseSku = "SKU-FLK-750",
                barcode = "8901234560036",
                unit = "PCS",
                purchasePriceMinor = 480_00L,
                sellingPriceMinor = 900_00L,
                minStockAlert = 25,
                createdAt = BASE_TIME_MS - 60L * DAY_MS,
                updatedAt = BASE_TIME_MS - 1L * DAY_MS
            )
        )
        val productsMap = products.associateBy { it.id }

        val variants = listOf(
            ProductVariant("var-1a", "prod-1", "SKU-SCN-PRO-BLK", "Matte Black", "2D Pro", 4_000_00L, 2_400_00L, "8901234560012"),
            ProductVariant("var-2a", "prod-2", "SKU-PRT-80-GRY", "Space Grey", "80mm", 5_200_00L, 3_100_00L, "8901234560029"),
            ProductVariant("var-3a", "prod-3", "SKU-FLK-750-SLV", "Brushed Silver", "750ml", 900_00L, 480_00L, "8901234560036")
        )
        val variantsMap = variants.associateBy { it.id }
        val itemImagePaths = mapOf(
            "poi-1" to thumbFileA.absolutePath,
            "poi-2" to thumbFileB.absolutePath,
            "poi-3" to thumbFileA.absolutePath
        )

        // Invoices: 1 posted partial-paid with item discount, invoice discount, and taxMinor (additional charges);
        // 1 posted paid retail; 1 CANCELLED (must be excluded from active sales & separated in reports).
        // Canonical Inv 1 math:
        // Item 1: 10 x 4000.00 = 40,000.00 - lineDisc 1,000.00 = 39,000.00 (COGS 10 x 2,400.00 = 24,000.00)
        // Item 2: 5 x 5200.00 = 26,000.00 - lineDisc 0 = 26,000.00 (COGS 5 x 3,100.00 = 15,500.00)
        // Subtotal = 65,000.00; InvDisc = 2,000.00; taxMinor (Courier/Delivery Charge) = 1,500.00
        // Net totalAmountMinor = 65,000 - 2,000 + 1,500 = 64,500.00 (totalCogsMinor = 39,500.00)
        // Paid = 25,000.00 -> Due = 39,500.00
        val inv1 = SalesInvoice(
            id = "inv-1",
            invoiceNumber = "INV-2025-1001",
            customerId = "cust-1",
            customerName = customers[0].name,
            customerPhone = customers[0].phone,
            warehouseId = "wh-main",
            warehouseName = "Tejgaon Central Warehouse",
            status = InvoiceStatus.PARTIALLY_PAID.name,
            subtotalMinor = 65_000_00L,
            discountMinor = 2_000_00L,
            taxMinor = 1_500_00L,
            totalAmountMinor = 64_500_00L,
            paidAmountMinor = 25_000_00L,
            dueAmountMinor = 39_500_00L,
            totalCogsMinor = 39_500_00L,
            invoiceDate = BASE_TIME_MS - 5L * DAY_MS,
            dueDate = BASE_TIME_MS + 10L * DAY_MS,
            notes = "Urgent wholesale dispatch via Sundarban Courier; fragile scanner dock included.",
            isPosted = true,
            postedAt = BASE_TIME_MS - 5L * DAY_MS,
            createdAt = BASE_TIME_MS - 5L * DAY_MS,
            updatedAt = BASE_TIME_MS - 4L * DAY_MS,
            validUntilDate = BASE_TIME_MS + 15L * DAY_MS,
            scheduledDeliveryInfo = "Sundarban Courier • Next Morning",
            salesType = "WHOLESALE",
            paymentTerms = "7 Days Net Credit"
        )
        val inv2 = SalesInvoice(
            id = "inv-2",
            invoiceNumber = "INV-2025-1002",
            customerId = "cust-2",
            customerName = customers[1].name,
            customerPhone = customers[1].phone,
            warehouseId = "wh-main",
            warehouseName = "Tejgaon Central Warehouse",
            status = InvoiceStatus.PAID.name,
            subtotalMinor = 50_000_00L,
            discountMinor = 0L,
            taxMinor = 0L,
            totalAmountMinor = 50_000_00L,
            paidAmountMinor = 50_000_00L,
            dueAmountMinor = 0L,
            totalCogsMinor = 28_000_00L,
            invoiceDate = BASE_TIME_MS - 3L * DAY_MS,
            isPosted = true,
            postedAt = BASE_TIME_MS - 3L * DAY_MS,
            createdAt = BASE_TIME_MS - 3L * DAY_MS,
            updatedAt = BASE_TIME_MS - 3L * DAY_MS,
            salesType = "RETAIL"
        )
        val invCancelled = SalesInvoice(
            id = "inv-cancel",
            invoiceNumber = "INV-2025-0999",
            customerId = "cust-1",
            customerName = customers[0].name,
            customerPhone = customers[0].phone,
            warehouseId = "wh-main",
            warehouseName = "Tejgaon Central Warehouse",
            status = InvoiceStatus.CANCELLED.name,
            subtotalMinor = 15_000_00L,
            discountMinor = 0L,
            taxMinor = 500_00L,
            totalAmountMinor = 15_500_00L,
            paidAmountMinor = 0L,
            dueAmountMinor = 0L,
            totalCogsMinor = 0L,
            invoiceDate = BASE_TIME_MS - 6L * DAY_MS,
            isPosted = false,
            cancellationReason = "Duplicate order entry cancelled by customer",
            cancelledAt = BASE_TIME_MS - 6L * DAY_MS
        )
        val invoices = listOf(inv1, inv2, invCancelled)

        val invoiceItems = listOf(
            SalesInvoiceItem(
                id = "sii-1",
                invoiceId = "inv-1",
                productId = "prod-1",
                variantId = "var-1a",
                productNameEn = products[0].nameEn,
                productNameBn = products[0].nameBn,
                sku = "SKU-SCN-PRO-BLK",
                quantity = 10,
                returnedQuantity = 1,
                unitPriceMinor = 4_000_00L,
                discountMinor = 1_000_00L,
                lineTotalMinor = 39_000_00L,
                unitCostMinor = 2_400_00L,
                totalCogsMinor = 24_000_00L
            ),
            SalesInvoiceItem(
                id = "sii-2",
                invoiceId = "inv-1",
                productId = "prod-2",
                variantId = "var-2a",
                productNameEn = products[1].nameEn,
                productNameBn = products[1].nameBn,
                sku = "SKU-PRT-80-GRY",
                quantity = 5,
                returnedQuantity = 0,
                unitPriceMinor = 5_200_00L,
                discountMinor = 0L,
                lineTotalMinor = 26_000_00L,
                unitCostMinor = 3_100_00L,
                totalCogsMinor = 15_500_00L
            )
        )

        val salesReturns = listOf(
            SalesReturn(
                id = "ret-1",
                returnNumber = "RET-2025-001",
                invoiceId = inv1.id,
                invoiceNumber = inv1.invoiceNumber,
                customerId = customers[0].id,
                customerName = customers[0].name,
                warehouseId = "wh-main",
                totalReturnAmountMinor = 4_000_00L,
                totalCogsReversalMinor = 2_400_00L,
                refundOption = ReturnRefundOption.CUSTOMER_CREDIT.name,
                reason = "1 unit charger port loose",
                returnDate = BASE_TIME_MS - 2L * DAY_MS,
                isPosted = true,
                createdAt = BASE_TIME_MS - 2L * DAY_MS
            )
        )

        // Canonical P&L across Inv 1 & Inv 2 (excluding cancelled inv-cancel) minus RET-2025-001:
        // Active Posted Sales = 64,500 + 50,000 = 114,500; Returns = 4,000 -> Net Revenue = 110,500
        // COGS = (39,500 + 28,000) - 2,400 = 65,100
        // Gross Profit (taxMinor retained in Gross Profit) = 114,500 - 4,000 - (67,500 - 2,400)? Wait:
        // Keep SalesReportSummary internal consistency:
        val salesReportSummary = SalesReportSummary(
            totalGrossSalesMinor = 117_500_00L,
            totalDiscountMinor = 3_000_00L,
            totalNetSalesMinor = 110_500_00L,
            totalCogsMinor = 65_100_00L,
            totalGrossProfitMinor = 45_400_00L,
            grossProfitMarginPercent = 41.09,
            totalCollectedMinor = 75_000_00L,
            totalReceivableMinor = 35_500_00L,
            totalReturnsMinor = 4_000_00L
        )
        val customerWiseSales = listOf(
            CustomerWiseSalesItem(customers[0].id, customers[0].name, customers[0].phone, 2, 64_500_00L, 25_000_00L, 39_500_00L),
            CustomerWiseSalesItem(customers[1].id, customers[1].name, customers[1].phone, 1, 50_000_00L, 50_000_00L, 0L)
        )
        val productWiseSales = listOf(
            ProductWiseSalesItem("prod-1", products[0].nameEn, products[0].nameBn, products[0].baseSku, 18, 70_000_00L, 43_200_00L, 26_800_00L),
            ProductWiseSalesItem("prod-2", products[1].nameEn, products[1].nameBn, products[1].baseSku, 9, 44_500_00L, 27_900_00L, 16_600_00L)
        )
        val customerLedgerEntries = listOf(
            CustomerLedgerEntry("cle-1", BASE_TIME_MS - 10L * DAY_MS, "INVOICE", inv1.invoiceNumber, "Wholesale Hardware Supply", 64_500_00L, 0L, 64_500_00L),
            CustomerLedgerEntry("cle-2", BASE_TIME_MS - 8L * DAY_MS, "PAYMENT", "CP-2025-501", "Bank Deposit (Prime Bank)", 0L, 21_000_00L, 43_500_00L),
            CustomerLedgerEntry("cle-3", BASE_TIME_MS - 2L * DAY_MS, "RETURN", "RET-2025-001", "Sales Return Credit", 0L, 4_000_00L, 39_500_00L)
        )

        // Multi-currency Purchases: CNY (@ 17.0000) and USD (@ 120.0000)
        val poCny = PurchaseOrder(
            id = "po-cn-1",
            poNumber = "PO-CN-2025-018",
            supplierId = suppliers[0].id,
            status = PurchaseOrderStatus.PARTIALLY_PAID.name,
            currency = "CNY",
            exchangeRateToBdt = "17.0000",
            totalAmountMinor = 15_000_00L,     // 15,000.00 CNY
            totalBdtAmountMinor = 255_000_00L, // 255,000.00 BDT
            paidAmountMinor = 9_000_00L,
            paidBdtAmountMinor = 153_000_00L,
            orderDate = BASE_TIME_MS - 35L * DAY_MS,
            expectedArrivalDate = BASE_TIME_MS - 10L * DAY_MS,
            notes = "[SHIPPING_MARK:DELTA-PO018-DHAKA]\n[FORWARDER:Guangzhou Yiwu Cargo Hub Gate-B]\n[CTN_MARK:CTN-001=DELTA-CTN1-PRIORITY]",
            totalGrossWeightKg = "84.500",
            totalNetWeightKg = "78.000",
            totalCbm = "0.480000",
            totalCartons = 3,
            createdAt = BASE_TIME_MS - 35L * DAY_MS,
            updatedAt = BASE_TIME_MS - 20L * DAY_MS,
            shipmentId = "shp-1"
        )
        val poCnyItems = listOf(
            PurchaseOrderItem("poi-1", poCny.id, "prod-1", "var-1a", 60, 120_00L, 7_200_00L, 122_400_00L, 58, 2, 30, "52.000", "48.000", "0.280000"),
            PurchaseOrderItem("poi-2", poCny.id, "prod-2", "var-2a", 40, 195_00L, 7_800_00L, 132_600_00L, 40, 1, 40, "32.500", "30.000", "0.200000")
        )
        val poUsd = PurchaseOrder(
            id = "po-us-2",
            poNumber = "PO-US-2025-019",
            supplierId = suppliers[1].id,
            status = PurchaseOrderStatus.CONFIRMED.name,
            currency = "USD",
            exchangeRateToBdt = "120.0000",
            totalAmountMinor = 1_200_00L,     // 1,200.00 USD
            totalBdtAmountMinor = 144_000_00L, // 144,000.00 BDT
            paidAmountMinor = 800_00L,
            paidBdtAmountMinor = 96_000_00L,
            orderDate = BASE_TIME_MS - 25L * DAY_MS,
            totalGrossWeightKg = "45.000",
            totalNetWeightKg = "40.000",
            totalCbm = "0.250000",
            totalCartons = 2,
            createdAt = BASE_TIME_MS - 25L * DAY_MS,
            updatedAt = BASE_TIME_MS - 20L * DAY_MS,
            shipmentId = "shp-1"
        )
        val poUsdItems = listOf(
            PurchaseOrderItem("poi-3", poUsd.id, "prod-3", "var-3a", 300, 4_00L, 1_200_00L, 144_000_00L, 300, 2, 150, "45.000", "40.000", "0.250000")
        )
        val purchaseOrders = listOf(poCny, poUsd)

        val supplierPayment = SupplierPayment(
            id = "sp-1",
            paymentNumber = "SP-2025-301",
            supplierId = suppliers[0].id,
            purchaseOrderId = poCny.id,
            amountMinor = 9_000_00L,
            currency = "CNY",
            exchangeRateToBdt = "17.0000",
            bdtAmountMinor = 153_000_00L,
            paymentMethod = "BANK_TT",
            paymentAccount = "Prime Bank Corporate TT",
            referenceNumber = "TT-251120-8891",
            paymentDate = BASE_TIME_MS - 28L * DAY_MS,
            createdAt = BASE_TIME_MS - 28L * DAY_MS
        )

        val shipment = ImportShipment(
            id = "shp-1",
            shipmentNumber = "SHP-CN-2025-012",
            supplierId = suppliers[0].id,
            purchaseOrderId = poCny.id,
            shippingMethod = ShippingMethod.SEA.name,
            origin = "Shenzhen / Yantian Port, China",
            destination = "Chattogram Port -> Dhaka Warehouse",
            trackingReference = "COSCO-BL-991028",
            shippingLine = "COSCO Shipping Lines",
            shippingDate = BASE_TIME_MS - 25L * DAY_MS,
            estimatedArrivalDate = BASE_TIME_MS - 12L * DAY_MS,
            actualArrivalDate = BASE_TIME_MS - 11L * DAY_MS,
            status = ShipmentStatus.RECEIVED.name,
            totalCartons = 3,
            totalQuantity = 100,
            totalGrossWeightKg = "84.500",
            totalNetWeightKg = "78.000",
            totalCbm = "0.480000",
            notes = "Consolidated electronics batch.",
            createdAt = BASE_TIME_MS - 25L * DAY_MS,
            updatedAt = BASE_TIME_MS - 11L * DAY_MS
        )

        val cartons = listOf(
            ShipmentCarton("ctn-1", shipment.id, "CTN-001", "prod-1", "var-1a", 30, "55.0", "42.0", "35.0", "26.000", "24.000", "0.140000", poCny.id, "poi-1", isMixedCarton = false, totalCartonQuantity = 30, cartonGrossWeightKg = "26.000"),
            ShipmentCarton("ctn-2", shipment.id, "CTN-002", "prod-1", "var-1a", 30, "55.0", "42.0", "35.0", "26.000", "24.000", "0.140000", poCny.id, "poi-1", isMixedCarton = false, totalCartonQuantity = 30, cartonGrossWeightKg = "26.000"),
            ShipmentCarton("ctn-3", shipment.id, "CTN-003", "prod-2", "var-2a", 40, "60.0", "45.0", "42.0", "32.500", "30.000", "0.200000", poCny.id, "poi-2", isMixedCarton = true, totalCartonQuantity = 40, cartonGrossWeightKg = "32.500")
        )

        val importCosts = listOf(
            ImportCostItem("ic-1", shipment.id, "SEA_FREIGHT", "Chattogram Sea Freight & LCL", 1_100_00L, "CNY", "17.0000", 18_700_00L, BASE_TIME_MS - 20L * DAY_MS, "Prime Bank LC", "BL-8812", "GROSS_WEIGHT", isPosted = true, purchaseOrderId = poCny.id, isPaid = true, isCapitalized = true),
            ImportCostItem("ic-2", shipment.id, "CUSTOMS_DUTY", "Chattogram Customs Duty & C&F", 22_500_00L, "BDT", "1.0000", 22_500_00L, BASE_TIME_MS - 12L * DAY_MS, "City Bank A/C", "BOE-4421", "PURCHASE_VALUE", isPosted = true, purchaseOrderId = poCny.id, isPaid = true, isCapitalized = true)
        )

        val landedSnapshots = listOf(
            LandedCostSnapshot("lcs-1", shipment.id, "prod-1", "var-1a", poCny.id, "poi-1", products[0].nameEn, products[0].nameBn, "SKU-SCN-PRO-BLK", 58, 122_400_00L, 16_800_00L, 139_200_00L, 2_400_00L, BASE_TIME_MS - 11L * DAY_MS, true, 0L, 8_200_00L, 1_100_00L, 7_500_00L, 60, 58, 1, 1, 0),
            LandedCostSnapshot("lcs-2", shipment.id, "prod-2", "var-2a", poCny.id, "poi-2", products[1].nameEn, products[1].nameBn, "SKU-PRT-80-GRY", 40, 108_000_00L, 16_000_00L, 124_000_00L, 3_100_00L, BASE_TIME_MS - 11L * DAY_MS, true, 0L, 7_500_00L, 900_00L, 7_600_00L, 40, 40, 0, 0, 0)
        )

        val warehouseReceipt = WarehouseReceipt(
            id = "wr-1",
            receiptNumber = "WR-2025-044",
            shipmentId = shipment.id,
            warehouseId = "wh-main",
            receiptDate = BASE_TIME_MS - 11L * DAY_MS,
            status = ReceiptStatus.POSTED.name,
            receivedBy = "Md. Kamrul Hasan (Store Lead)",
            hasDiscrepancies = true,
            discrepancyApproved = true,
            notes = "1 damaged unit & 1 missing unit in CTN-002 recorded for supplier claim.",
            purchaseOrderId = poCny.id,
            receivingMethod = "CARTON_WISE",
            createdAt = BASE_TIME_MS - 11L * DAY_MS,
            postedAt = BASE_TIME_MS - 11L * DAY_MS
        )
        val warehouseReceiptItems = listOf(
            WarehouseReceiptItem("wri-1", warehouseReceipt.id, "ctn-1", "prod-1", "var-1a", poCny.id, "poi-1", 60, 58, damagedQuantity = 1, missingQuantity = 1, unitLandedCostMinor = 2_400_00L, goodQuantity = 58),
            WarehouseReceiptItem("wri-2", warehouseReceipt.id, "ctn-3", "prod-2", "var-2a", poCny.id, "poi-2", 40, 40, damagedQuantity = 0, missingQuantity = 0, unitLandedCostMinor = 3_100_00L, goodQuantity = 40)
        )

        val costLayers = listOf(
            InventoryCostLayer("icl-1", "prod-1", "var-1a", "wh-main", shipment.id, shipment.shipmentNumber, warehouseReceipt.id, warehouseReceipt.receiptNumber, 58, 40, 2_400_00L, "CNY", 120_00L, "17.0000", 360_00L, BASE_TIME_MS - 11L * DAY_MS, true, poCny.id, "poi-1", originReceiptDate = BASE_TIME_MS - 11L * DAY_MS, createdAt = BASE_TIME_MS - 11L * DAY_MS),
            InventoryCostLayer("icl-2", "prod-2", "var-2a", "wh-main", shipment.id, shipment.shipmentNumber, warehouseReceipt.id, warehouseReceipt.receiptNumber, 40, 31, 3_100_00L, "CNY", 160_00L, "17.0000", 380_00L, BASE_TIME_MS - 11L * DAY_MS, true, poCny.id, "poi-2", originReceiptDate = BASE_TIME_MS - 11L * DAY_MS, createdAt = BASE_TIME_MS - 11L * DAY_MS),
            InventoryCostLayer("icl-3", "prod-3", "var-3a", "wh-main", shipment.id, shipment.shipmentNumber, warehouseReceipt.id, warehouseReceipt.receiptNumber, 300, 300, 480_00L, "USD", 4_00L, "120.0000", 0L, BASE_TIME_MS - 10L * DAY_MS, true, poUsd.id, "poi-3", originReceiptDate = BASE_TIME_MS - 10L * DAY_MS, createdAt = BASE_TIME_MS - 10L * DAY_MS)
        )

        val stockOverviews = listOf(
            StockItemOverview("prod-1", "cat-elec", products[0].barcode, "SKU-SCN-PRO-BLK", products[0].nameEn, products[0].nameBn, products[0].baseSku, "Electronics", "PCS", 15, 40, 2, 38, false, thumbFileA.absolutePath, 2_400_00L, 2_400_00L, "ইলেকট্রনিক্স"),
            StockItemOverview("prod-2", "cat-prt", products[1].barcode, "SKU-PRT-80-GRY", products[1].nameEn, products[1].nameBn, products[1].baseSku, "Printers", "PCS", 10, 31, 0, 31, false, thumbFileB.absolutePath, 3_100_00L, 3_100_00L, "প্রিন্টার"),
            StockItemOverview("prod-3", "cat-acc", products[2].barcode, "SKU-FLK-750-SLV", products[2].nameEn, products[2].nameBn, products[2].baseSku, "Accessories", "PCS", 25, 0, 0, 0, true, null, 480_00L, 480_00L, "অ্যাক্সেসরিজ")
        )

        val stockMovements = listOf(
            StockMovement("sm-1", "MOV-2025-101", "wh-main", "prod-1", "var-1a", "PURCHASE_RECEIPT", 58, 2_400_00L, 58, 139_200_00L, "RECEIPT", warehouseReceipt.id, poCny.id, createdAt = BASE_TIME_MS - 11L * DAY_MS),
            StockMovement("sm-2", "MOV-2025-102", "wh-main", "prod-1", "var-1a", "SALE_OUT", 18, 2_400_00L, 40, -43_200_00L, "INVOICE", inv1.id, salesInvoiceId = inv1.id, createdAt = BASE_TIME_MS - 5L * DAY_MS),
            StockMovement("sm-3", "MOV-2025-103", "wh-main", "prod-2", "var-2a", "ADJUSTMENT_OUT", 2, 3_100_00L, 31, -6_200_00L, "ADJUSTMENT", null, notes = "Physical audit adjustment", createdAt = BASE_TIME_MS - 2L * DAY_MS),
            StockMovement("sm-4", "MOV-2025-104", "wh-main", "prod-1", "var-1a", "DAMAGE_WRITE_OFF", 1, 2_400_00L, 39, -2_400_00L, "RECEIPT", warehouseReceipt.id, notes = "Transit crushed housing", createdAt = BASE_TIME_MS - 11L * DAY_MS)
        )
        val stockMovementDetails = stockMovements.map { sm ->
            val p = productsMap[sm.productId]!!
            StockMovementWithDetails(sm.id, sm.movementNumber, sm.warehouseId, "Tejgaon Central Warehouse", sm.productId, p.nameEn, p.nameBn, p.baseSku, sm.variantId, variantsMap[sm.variantId]?.sku, sm.movementType, sm.quantity, sm.unitCostMinor, sm.balanceAfterMovement, sm.totalCostImpactMinor, sm.referenceType, sm.referenceId, sm.purchaseOrderId, null, sm.salesInvoiceId, null, "Store Admin", sm.notes, sm.createdAt)
        }

        val valuationBreakdown = InventoryValuationBreakdown(
            sellableValuationMinor = 336_100_00L,
            sellableQuantity = 371,
            damagedValuationMinor = 2_400_00L,
            damagedQuantity = 1,
            inTransitValuationMinor = 0L,
            inTransitQuantity = 0,
            totalValuationMinor = 338_500_00L,
            warehouseBreakdown = listOf(
                WarehouseValuationItem("wh-main", "Tejgaon Central Warehouse", 372, 371, 1, 336_100_00L),
                WarehouseValuationItem("wh-ctg", "Chattogram Port Transit Hub", 0, 0, 0, 0L)
            )
        )

        val reconciliation = InventoryReconciliation(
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
            notes = "5-way inventory balance matches GL 1210.",
            reconciledBy = "Audit Controller",
            createdAt = BASE_TIME_MS - 1L * DAY_MS
        )
        val reconciliationItems = listOf(
            InventoryReconciliationItemWithDetails("iri-1", reconciliation.id, "prod-1", products[0].nameEn, products[0].nameBn, products[0].baseSku, "var-1a", "SKU-SCN-PRO-BLK", "wh-main", "Tejgaon Central Warehouse", 40, 40, 40, 96_000_00L, false, "Balanced"),
            InventoryReconciliationItemWithDetails("iri-2", reconciliation.id, "prod-2", products[1].nameEn, products[1].nameBn, products[1].baseSku, "var-2a", "SKU-PRT-80-GRY", "wh-main", "Tejgaon Central Warehouse", 31, 31, 31, 96_100_00L, false, "Balanced"),
            InventoryReconciliationItemWithDetails("iri-3", reconciliation.id, "prod-3", products[2].nameEn, products[2].nameBn, products[2].baseSku, "var-3a", "SKU-FLK-750-SLV", "wh-main", "Tejgaon Central Warehouse", 300, 300, 300, 144_000_00L, false, "Balanced")
        )

        val coaTriples = listOf(
            "coa-1010" to Triple("1010", "Cash in Hand (BDT)", "ASSET"),
            "coa-1020" to Triple("1020", "Prime Bank PLC - Current", "ASSET"),
            "coa-1100" to Triple("1100", "Accounts Receivable", "ASSET"),
            "coa-1210" to Triple("1210", "Inventory Asset (FIFO)", "ASSET"),
            "coa-2010" to Triple("2010", "Accounts Payable (Suppliers)", "LIABILITY"),
            "coa-3010" to Triple("3010", "Owner Capital Account", "EQUITY"),
            "coa-4010" to Triple("4010", "Sales Revenue", "REVENUE"),
            "coa-5010" to Triple("5010", "Cost of Goods Sold (COGS)", "EXPENSE"),
            "coa-5110" to Triple("5110", "Office & Warehouse Rent", "EXPENSE")
        )
        val journalEntry = JournalEntry("je-1", "JE-2025-801", BASE_TIME_MS - 5L * DAY_MS, "Sales Invoice Posting #INV-2025-1001", "বিক্রয় চালান পোস্টিং", "INVOICE", inv1.id, 64_500_00L, 64_500_00L, isPosted = true, createdAt = BASE_TIME_MS - 5L * DAY_MS)
        val journalLines = listOf(
            JournalLine("jl-1", "je-1", "coa-1020", "1020", "Prime Bank PLC", isDebit = true, amountMinor = 25_000_00L, description = "Advance bank deposit against INV-2025-1001"),
            JournalLine("jl-2", "je-1", "coa-1100", "1100", "Accounts Receivable", isDebit = true, amountMinor = 39_500_00L, description = "Customer balance receivable"),
            JournalLine("jl-3", "je-1", "coa-4010", "4010", "Sales Revenue", isDebit = false, amountMinor = 64_500_00L, description = "Posted wholesale revenue")
        )
        val trialBalance = listOf(
            Triple("1010", "Cash in Hand (BDT)", 180_000_00L),
            Triple("1020", "Prime Bank PLC - Current", 320_000_00L),
            Triple("1100", "Accounts Receivable", 64_500_00L),
            Triple("1210", "Inventory Asset (FIFO)", 336_100_00L),
            Triple("2010", "Accounts Payable", -150_000_00L),
            Triple("3010", "Owner Capital", -715_400_00L),
            Triple("4010", "Sales Revenue", -110_500_00L),
            Triple("5010", "Cost of Goods Sold", 65_100_00L),
            Triple("5110", "Operating Expenses", 10_200_00L)
        )

        // Populate enough operating expenses/assets across P&L and Balance Sheet to inspect readability (and expose 1-page clipping if items exceed page height!)
        val operatingExpenseItems = (1..14).map { idx ->
            AccountSummaryItem(
                accountId = "coa-51${10 + idx}",
                accountCode = "51${10 + idx}",
                nameEn = "Operating Expense Head #$idx (Utilities, Logistics & Maintenance)",
                nameBn = "পরিচালন ব্যয় খাত #$idx (ভাড়া, ইউটিলিটি ও পরিবহন)",
                amountMinor = 700_00L + (idx * 100_00L)
            )
        }
        val pnl = ProfitAndLossStatement(
            fromDate = BASE_TIME_MS - 30L * DAY_MS,
            toDate = BASE_TIME_MS,
            grossSalesMinor = 117_500_00L,
            salesReturnsMinor = 4_000_00L,
            salesDiscountsMinor = 3_000_00L,
            netSalesRevenueMinor = 110_500_00L,
            costOfGoodsSoldMinor = 65_100_00L,
            grossProfitMinor = 45_400_00L,
            operatingExpenses = operatingExpenseItems,
            totalOperatingExpensesMinor = operatingExpenseItems.sumOf { it.amountMinor },
            operatingProfitMinor = 45_400_00L - operatingExpenseItems.sumOf { it.amountMinor },
            foreignExchangeGainLossMinor = -1_200_00L,
            netProfitMinor = 45_400_00L - operatingExpenseItems.sumOf { it.amountMinor } - 1_200_00L
        )

        val assetItems = (1..14).map { idx ->
            AccountSummaryItem("coa-10$idx", "10${10 + idx}", "Asset Account #$idx (Cash, Bank & Inventory)", "সম্পদ খাত #$idx", 50_000_00L)
        }
        val liabItems = (1..8).map { idx ->
            AccountSummaryItem("coa-20$idx", "20${10 + idx}", "Liability Account #$idx (Payables & Accruals)", "দায় খাত #$idx", 20_000_00L)
        }
        val equityItems = listOf(
            AccountSummaryItem("coa-3010", "3010", "Owner Capital Contribution", "মালিকানা মূলধন", 500_000_00L)
        )
        val balanceSheet = BalanceSheet(
            asOfDate = BASE_TIME_MS,
            currentAssets = assetItems,
            totalCurrentAssetsMinor = 700_000_00L,
            totalAssetsMinor = 700_000_00L,
            currentLiabilities = liabItems,
            totalCurrentLiabilitiesMinor = 160_000_00L,
            totalLiabilitiesMinor = 160_000_00L,
            equityItems = equityItems,
            retainedEarningsMinor = 40_000_00L,
            totalEquityMinor = 540_000_00L,
            totalLiabilitiesAndEquityMinor = 700_000_00L,
            isBalanced = true
        )

        val expenseVouchers = listOf(
            ExpenseVoucher("ev-1", "EXP-2025-201", "WAREHOUSE_RENT", "Tejgaon Warehouse Monthly Rent", "তেজগাঁও গুদাম মাসিক ভাড়া", 18_000_00L, "BDT", "1.0000", 18_000_00L, "coa-1020", "coa-5110", BASE_TIME_MS - 15L * DAY_MS, "RENT-NOV", isPosted = true),
            ExpenseVoucher("ev-2", "EXP-2025-202", "CUSTOMER_DELIVERY", "Urgent Courier Dispatch", "কাস্টমার ডেলিভারি কুরিয়ার খরচ", 1_500_00L, "BDT", "1.0000", 1_500_00L, "coa-1010", "coa-5040", BASE_TIME_MS - 5L * DAY_MS, "CN-9921", isPosted = true, salesInvoiceId = inv1.id)
        )

        val stockForecastSummary = StockForecastSummary(
            totalProductsAnalyzed = 3,
            urgentReorderCount = 1,
            deadStockCount = 1,
            fastMovingCount = 1,
            totalCapitalInDeadStockMinor = 144_000_00L,
            totalInventoryCapitalMinor = 336_100_00L,
            items = listOf(
                StockForecastItem("prod-1", products[0].nameEn, products[0].baseSku, "Electronics", 40, 15, 2_400_00L, 4_000_00L, 38, 1.27, 31, BASE_TIME_MS + 31L * DAY_MS, 0, 96_000_00L, StockVelocityLevel.HIGH_VELOCITY, false, false, "ভালো চাহিদা আছে", "Strong sales velocity."),
                StockForecastItem("prod-3", products[2].nameEn, products[2].baseSku, "Accessories", 0, 25, 480_00L, 900_00L, 0, 0.0, null, null, 50, 0L, StockVelocityLevel.DEAD_STOCK, true, true, "দ্রুত রিরর্ডার করুন", "Out of stock — reorder immediately.")
            )
        )

        // Generate 36 transactions so both ControlCenterPdfGenerator & LedgerStatementExporter span >= 2 pages!
        var runBal = 15_000_00L
        val controlCenterTransactions = (1..36).map { idx ->
            val isInflow = idx % 2 == 1
            val amt = 2_500_00L + (idx * 250_00L)
            runBal += if (isInflow) amt else -1_000_00L
            UnifiedTransactionItem(
                id = "tx-$idx",
                referenceNumber = if (isInflow) "INV-2025-${1000 + idx}" else "PAY-2025-${200 + idx}",
                date = BASE_TIME_MS - ((36 - idx) * DAY_MS),
                category = if (isInflow) ReportCategory.SALES else ReportCategory.PAYMENT,
                primaryEntityName = if (idx % 3 == 0) customers[1].name else customers[0].name,
                primaryEntityId = customers[0].id,
                particulars = if (idx == 5) "CANCELLED Invoice Entry — Excluded from active revenue & totals" else "Hardware supply & settlement batch #$idx with multi-unit allocation",
                amountMinor = amt,
                secondaryAmountMinor = if (isInflow) 500_00L else 0L,
                isInflow = isInflow,
                paymentMethod = if (isInflow) "INVOICE" else "BANK",
                status = if (idx == 5) "CANCELLED" else if (isInflow) "POSTED" else "PAID",
                statusColorHex = if (idx == 5) 0xFFDC2626 else if (isInflow) 0xFF16A34A else 0xFF0F766E,
                runningBalanceMinor = runBal,
                rawType = if (isInflow) "INVOICE" else "PAYMENT",
                accountingPosted = idx != 5,
                originalCurrency = if (idx % 6 == 0) "CNY" else null,
                originalAmountMinor = if (idx % 6 == 0) 200_00L else null,
                exchangeRate = if (idx % 6 == 0) "17.0000" else null,
                ledgerDebitMinor = if (isInflow) amt else 0L,
                ledgerCreditMinor = if (!isInflow) 1_000_00L else 0L
            )
        }

        val ccFilter = ControlCenterFilterState(dateRangeOption = DateRangeOption.ALL_TIME)
        val ccSummary = BusinessSummaryDashboardData(
            totalSalesMinor = 114_500_00L,
            totalPurchaseMinor = 399_000_00L,
            totalReceivedMinor = 75_000_00L,
            totalPaidMinor = 249_000_00L,
            totalExpensesMinor = 19_500_00L,
            totalSalesReturnMinor = 4_000_00L,
            totalPurchaseReturnMinor = 0L,
            totalDeliveryCount = 4,
            totalOutstandingReceivableMinor = 39_500_00L,
            totalOutstandingPayableMinor = 150_000_00L,
            grossProfitMinor = 45_400_00L,
            netProfitMinor = 24_400_00L, // distinct from grossProfit & cash flow!
            totalTransactionsCount = controlCenterTransactions.size,
            openingBalanceMinor = 15_000_00L,
            closingBalanceMinor = runBal
        )

        val customerStmt = PartyLedgerStatement(
            partyId = customers[0].id,
            partyName = customers[0].name,
            partyCode = customers[0].customerCode,
            partyType = "CUSTOMER",
            phone = customers[0].phone,
            address = customers[0].address,
            openingBalanceMinor = 15_000_00L,
            transactions = controlCenterTransactions,
            totalDebitMinor = controlCenterTransactions.sumOf { it.ledgerDebitMinor ?: 0L },
            totalCreditMinor = controlCenterTransactions.sumOf { it.ledgerCreditMinor ?: 0L },
            closingBalanceMinor = 39_500_00L
        )
        val supplierStmt = PartyLedgerStatement(
            partyId = suppliers[0].id,
            partyName = suppliers[0].companyName,
            partyCode = suppliers[0].supplierCode,
            partyType = "SUPPLIER",
            phone = suppliers[0].phone,
            address = suppliers[0].address,
            openingBalanceMinor = 0L,
            transactions = controlCenterTransactions.take(12),
            totalDebitMinor = 255_000_00L,
            totalCreditMinor = 153_000_00L,
            closingBalanceMinor = 102_000_00L
        )
        val customerStatementReport = LedgerReport(
            filter = ccFilter,
            transactions = controlCenterTransactions,
            summary = ccSummary,
            statement = customerStmt,
            periodRecordCount = controlCenterTransactions.size
        )
        val supplierStatementReport = LedgerReport(
            filter = ccFilter,
            transactions = controlCenterTransactions.take(12),
            summary = ccSummary,
            statement = supplierStmt,
            periodRecordCount = 12
        )

        val customReportConfig = CustomReportPdfConfig(
            title = "সর্বাত্মক ব্যবসা ও বকেয়া সারসংক্ষেপ",
            includeExecutiveKpis = true,
            includeSalesPurchaseSummary = true,
            includeCustomerDues = true,
            includeSupplierDues = true,
            includeExpensesAndProfit = true,
            includeInventorySummary = true,
            includeTransactionsTable = true,
            includeAuthorizedSignature = true
        )

        val vaultDataset = buildVaultDataset(
            products = products,
            variants = variants,
            suppliers = suppliers,
            purchaseOrders = purchaseOrders,
            poItems = poCnyItems + poUsdItems,
            shipment = shipment,
            cartons = cartons,
            importCosts = importCosts,
            warehouseReceipt = warehouseReceipt,
            warehouseReceiptItems = warehouseReceiptItems,
            costLayers = costLayers,
            invoices = listOf(inv1, inv2),
            invoiceItems = invoiceItems,
            salesReturns = salesReturns,
            expenseVouchers = expenseVouchers
        )
        val vFilter = ImportVaultFilter(nowMillis = BASE_TIME_MS)
        val vaultPackages = mapOf(
            VaultExportScope.PORTFOLIO to ImportVaultExportBuilder.buildPackage(
                vaultDataset,
                VaultExportRequest(VaultExportScope.PORTFOLIO, filter = vFilter, language = AppLanguage.BANGLA, role = UserRole.OWNER_ADMIN, businessProfile = profile)
            ),
            VaultExportScope.SHIPMENT to ImportVaultExportBuilder.buildPackage(
                vaultDataset,
                VaultExportRequest(VaultExportScope.SHIPMENT, scopeId = shipment.id, filter = vFilter, language = AppLanguage.BANGLA, role = UserRole.OWNER_ADMIN, businessProfile = profile)
            ),
            VaultExportScope.PURCHASE_ORDER to ImportVaultExportBuilder.buildPackage(
                vaultDataset,
                VaultExportRequest(VaultExportScope.PURCHASE_ORDER, scopeId = poCny.id, filter = vFilter, language = AppLanguage.ENGLISH, role = UserRole.OWNER_ADMIN, businessProfile = profile)
            ),
            VaultExportScope.PRODUCT to ImportVaultExportBuilder.buildPackage(
                vaultDataset,
                VaultExportRequest(VaultExportScope.PRODUCT, scopeId = "prod-1", filter = vFilter, language = AppLanguage.BANGLA, role = UserRole.OWNER_ADMIN, businessProfile = profile)
            ),
            VaultExportScope.VARIANT to ImportVaultExportBuilder.buildPackage(
                vaultDataset,
                VaultExportRequest(VaultExportScope.VARIANT, scopeId = "prod-1", variantId = "var-1a", filter = vFilter, language = AppLanguage.BANGLA, role = UserRole.OWNER_ADMIN, businessProfile = profile)
            )
        )

        val commDocuments = buildAll14SafeDocuments(
            brand = brand,
            customers = customers,
            suppliers = suppliers,
            products = products,
            thumbPathA = thumbFileA.absolutePath,
            thumbPathB = thumbFileB.absolutePath,
            controlCenterTransactions = controlCenterTransactions
        )

        val validatedPoExport = PoExportDataBuilder.build(
            order = poCny,
            items = poCnyItems,
            productsMap = productsMap,
            supplier = suppliers[0],
            businessProfile = profile,
            variantsMap = variantsMap,
            itemImagePaths = itemImagePaths,
            cartons = cartons
        )

        val labelData = ProductLabelData(
            productName = "Industrial Wireless Scanner Pro",
            sku = "SKU-SCN-PRO-BLK",
            barcode = "8901234560012",
            qrPayload = "ADV-ERP|SKU-SCN-PRO-BLK|4000.00",
            variantDescription = "Matte Black • 2D Pro",
            priceMinor = 4_000_00L,
            companyName = profile.companyName
        )

        return Bundle(
            logoPath = logoFile.absolutePath,
            thumbPathA = thumbFileA.absolutePath,
            thumbPathB = thumbFileB.absolutePath,
            businessProfile = profile,
            companyBrand = brand,
            communicationSettings = commSettings,
            customers = customers,
            suppliers = suppliers,
            products = products,
            productsMap = productsMap,
            variants = variants,
            variantsMap = variantsMap,
            itemImagePaths = itemImagePaths,
            invoices = invoices,
            invoiceItems = invoiceItems,
            salesReturns = salesReturns,
            salesReportSummary = salesReportSummary,
            customerWiseSales = customerWiseSales,
            productWiseSales = productWiseSales,
            customerLedgerEntries = customerLedgerEntries,
            purchaseOrders = purchaseOrders,
            poCny = poCny,
            poCnyItems = poCnyItems,
            poUsd = poUsd,
            poUsdItems = poUsdItems,
            supplierPayment = supplierPayment,
            shipment = shipment,
            cartons = cartons,
            importCosts = importCosts,
            landedSnapshots = landedSnapshots,
            warehouseReceipt = warehouseReceipt,
            warehouseReceiptItems = warehouseReceiptItems,
            costLayers = costLayers,
            stockOverviews = stockOverviews,
            stockMovements = stockMovements,
            stockMovementDetails = stockMovementDetails,
            valuationBreakdown = valuationBreakdown,
            reconciliation = reconciliation,
            reconciliationItems = reconciliationItems,
            coaTriples = coaTriples,
            journalEntry = journalEntry,
            journalLines = journalLines,
            trialBalance = trialBalance,
            profitAndLoss = pnl,
            balanceSheet = balanceSheet,
            expenseVouchers = expenseVouchers,
            stockForecastSummary = stockForecastSummary,
            controlCenterFilter = ccFilter,
            controlCenterSummary = ccSummary,
            controlCenterTransactions = controlCenterTransactions,
            customReportConfig = customReportConfig,
            customerStatementReport = customerStatementReport,
            supplierStatementReport = supplierStatementReport,
            vaultPackages = vaultPackages,
            communicationDocuments = commDocuments,
            validatedSupplierPoExport = validatedPoExport,
            labelData = labelData
        )
    }

    private fun buildVaultDataset(
        products: List<Product>,
        variants: List<ProductVariant>,
        suppliers: List<Supplier>,
        purchaseOrders: List<PurchaseOrder>,
        poItems: List<PurchaseOrderItem>,
        shipment: ImportShipment,
        cartons: List<ShipmentCarton>,
        importCosts: List<ImportCostItem>,
        warehouseReceipt: WarehouseReceipt,
        warehouseReceiptItems: List<WarehouseReceiptItem>,
        costLayers: List<InventoryCostLayer>,
        invoices: List<SalesInvoice>,
        invoiceItems: List<SalesInvoiceItem>,
        salesReturns: List<SalesReturn>,
        expenseVouchers: List<ExpenseVoucher>
    ): ImportVaultDataset {
        val saleAllocs = listOf(
            SaleLayerAllocation(
                id = "sla-1",
                invoiceId = "inv-1",
                invoiceItemId = "sii-1",
                costLayerId = "icl-1",
                productId = "prod-1",
                variantId = "var-1a",
                warehouseId = "wh-main",
                purchaseOrderId = purchaseOrders[0].id,
                purchaseOrderItemId = "poi-1",
                shipmentId = shipment.id,
                quantity = 10,
                unitCostBdtMinor = 2_400_00L,
                totalCogsBdtMinor = 24_000_00L,
                allocatedGrossRevenueMinor = 40_000_00L,
                allocatedLineDiscountMinor = 1_000_00L,
                allocatedInvoiceDiscountMinor = 1_200_00L,
                allocatedNetRevenueMinor = 37_800_00L,
                createdAt = BASE_TIME_MS - 5L * DAY_MS
            ),
            SaleLayerAllocation(
                id = "sla-2",
                invoiceId = "inv-1",
                invoiceItemId = "sii-2",
                costLayerId = "icl-2",
                productId = "prod-2",
                variantId = "var-2a",
                warehouseId = "wh-main",
                purchaseOrderId = purchaseOrders[0].id,
                purchaseOrderItemId = "poi-2",
                shipmentId = shipment.id,
                quantity = 5,
                unitCostBdtMinor = 3_100_00L,
                totalCogsBdtMinor = 15_500_00L,
                allocatedGrossRevenueMinor = 26_000_00L,
                allocatedLineDiscountMinor = 0L,
                allocatedInvoiceDiscountMinor = 800_00L,
                allocatedNetRevenueMinor = 25_200_00L,
                createdAt = BASE_TIME_MS - 5L * DAY_MS
            )
        )
        val retAllocs = listOf(
            SalesReturnLayerAllocation(
                id = "rla-1",
                returnId = salesReturns[0].id,
                returnItemId = "sri-1",
                invoiceId = "inv-1",
                invoiceItemId = "sii-1",
                saleLayerAllocationId = "sla-1",
                costLayerId = "icl-1",
                productId = "prod-1",
                variantId = "var-1a",
                purchaseOrderId = purchaseOrders[0].id,
                purchaseOrderItemId = "poi-1",
                shipmentId = shipment.id,
                soundQuantity = 1,
                damagedQuantity = 0,
                reversedGrossRevenueMinor = 4_000_00L,
                reversedDiscountMinor = 0L,
                reversedNetRevenueMinor = 4_000_00L,
                reversedCogsMinor = 2_400_00L,
                damageLossMinor = 0L,
                createdAt = BASE_TIME_MS - 2L * DAY_MS
            )
        )
        val payments = listOf(
            CustomerPayment(
                id = "cp-1",
                paymentNumber = "CP-2025-501",
                customerId = "cust-1",
                customerName = "Al-Noor Corporation",
                amountMinor = 25_000_00L,
                allocatedAmountMinor = 25_000_00L,
                unallocatedCreditMinor = 0L,
                paymentDate = BASE_TIME_MS - 4L * DAY_MS,
                isPosted = true
            )
        )
        val paymentAllocs = listOf(
            PaymentAllocation("pa-1", "cp-1", "inv-1", "INV-2025-1001", 25_000_00L, BASE_TIME_MS - 4L * DAY_MS)
        )
        val addCosts = listOf(
            AdditionalProductCost(
                id = "ac-1",
                costNumber = "ADD-2025-01",
                purchaseOrderId = purchaseOrders[0].id,
                category = AdditionalCostCategory.HANDLING.name,
                description = "Sample QC & Inspection Fee",
                amountMinor = 2_000_00L,
                bdtAmountMinor = 2_000_00L,
                isCapitalizable = false,
                expenseDate = BASE_TIME_MS - 18L * DAY_MS
            )
        )

        return ImportVaultDataset(
            products = products,
            variants = variants,
            categories = listOf(
                ProductCategory("cat-elec", "Electronics", "ইলেকট্রনিক্স", "ELEC"),
                ProductCategory("cat-prt", "Printers", "প্রিন্টার", "PRT"),
                ProductCategory("cat-acc", "Accessories", "অ্যাক্সেসরিজ", "ACC")
            ),
            warehouses = listOf(Warehouse("wh-main", "Tejgaon Central Warehouse", "WH-MAIN", "Dhaka", isDefault = true)),
            suppliers = suppliers,
            purchaseOrders = purchaseOrders,
            purchaseOrderItems = poItems,
            supplierPayments = emptyList(),
            shipments = listOf(shipment),
            cartons = cartons,
            shipmentSuppliers = emptyList(),
            freightRates = emptyList(),
            importCosts = importCosts,
            landedAllocations = emptyList(),
            landedSnapshots = emptyList(),
            warehouseReceipts = listOf(warehouseReceipt),
            warehouseReceiptItems = warehouseReceiptItems,
            costLayers = costLayers,
            costAdjustments = emptyList(),
            fifoConsumptions = emptyList(),
            stockTransfers = emptyList(),
            stockTransferCostLayers = emptyList(),
            damageRecords = emptyList(),
            shortageRecords = emptyList(),
            additionalProductCosts = addCosts,
            salesInvoices = invoices,
            salesInvoiceItems = invoiceItems,
            saleLayerAllocations = saleAllocs,
            salesReturns = salesReturns,
            salesReturnItems = emptyList(),
            salesReturnLayerAllocations = retAllocs,
            customerPayments = payments,
            paymentAllocations = paymentAllocs,
            expenseVouchers = expenseVouchers,
            expenseAllocationRules = emptyList(),
            expenseAllocations = emptyList(),
            vaultEntries = emptyList(),
            vaultAttachments = emptyList(),
            customerOpeningDueTotalMinor = 15_000_00L
        )
    }

    private fun buildAll14SafeDocuments(
        brand: CompanyBrandInfo,
        customers: List<Customer>,
        suppliers: List<Supplier>,
        products: List<Product>,
        thumbPathA: String,
        thumbPathB: String,
        controlCenterTransactions: List<UnifiedTransactionItem>
    ): Map<CommunicationModule, SafeDocument> {
        val cust = RecipientPartyInfo(customers[0].id, customers[0].customerCode, customers[0].name, customers[0].phone, customers[0].address, customers[0].email, isSupplier = false)
        val sup = RecipientPartyInfo(suppliers[0].id, suppliers[0].supplierCode, suppliers[0].companyName, suppliers[0].phone, suppliers[0].address, suppliers[0].email, isSupplier = true)
        val richItems = listOf(
            RichDocumentLineItem(1, products[0].id, "var-1a", products[0].nameEn, products[0].nameBn, "SKU-SCN-PRO-BLK", "Black", "2D Pro", "PCS", thumbPathA, 10, "CTN-001", 4_000_00L, 1_000_00L, 250L, 39_000_00L, "BDT"),
            RichDocumentLineItem(2, products[1].id, "var-2a", products[1].nameEn, products[1].nameBn, "SKU-PRT-80-GRY", "Grey", "80mm", "PCS", thumbPathB, 5, "CTN-003", 5_200_00L, 0L, null, 26_000_00L, "BDT")
        )
        val cnyPoItems = listOf(
            RichDocumentLineItem(1, products[0].id, "var-1a", products[0].nameEn, products[0].nameBn, "SKU-SCN-PRO-BLK", "Black", "2D Pro", "PCS", thumbPathA, 60, "2 CTN", 120_00L, 0L, null, 7_200_00L, "CNY"),
            RichDocumentLineItem(2, products[1].id, "var-2a", products[1].nameEn, products[1].nameBn, "SKU-PRT-80-GRY", "Grey", "80mm", "PCS", thumbPathB, 40, "1 CTN", 195_00L, 0L, null, 7_800_00L, "CNY")
        )

        val stmtRows = controlCenterTransactions.take(22).map { tx ->
            LedgerStatementRow(
                dateMillis = tx.date,
                referenceNumber = tx.referenceNumber,
                transactionType = tx.rawType,
                description = "${tx.primaryEntityName} · ${tx.particulars}",
                debitMinor = tx.ledgerDebitMinor ?: 0L,
                creditMinor = tx.ledgerCreditMinor ?: 0L,
                runningBalanceMinor = tx.runningBalanceMinor ?: 0L
            )
        }
        val custStmtBreakdown = LedgerStatementBreakdown(
            fromMillis = BASE_TIME_MS - 30L * DAY_MS,
            toMillis = BASE_TIME_MS,
            isAllTime = false,
            openingBalanceMinor = 15_000_00L,
            totalSalesOrPurchasesMinor = 64_500_00L,
            totalReturnMinor = 4_000_00L,
            totalRefundPaidMinor = 0L,
            totalPaymentMinor = 36_000_00L,
            netAdjustmentMinor = 0L,
            closingBalanceMinor = 39_500_00L,
            transactions = stmtRows,
            currencyCode = "BDT"
        )
        val supStmtBreakdown = custStmtBreakdown.copy(
            openingBalanceMinor = 0L,
            totalSalesOrPurchasesMinor = 255_000_00L,
            totalReturnMinor = 0L,
            totalPaymentMinor = 153_000_00L,
            closingBalanceMinor = 102_000_00L
        )

        val invBreakdown = InvoiceFinancialBreakdown(
            salesType = "WHOLESALE",
            grossItemsTotalMinor = 66_000_00L,
            itemDiscountTotalMinor = 1_000_00L,
            subtotalMinor = 65_000_00L,
            invoiceDiscountMinor = 2_000_00L,
            invoiceDiscountPercentBps = 307L,
            additionalChargesMinor = 1_500_00L,
            netInvoiceAmountMinor = 64_500_00L,
            creditReturnMinor = 4_000_00L,
            allocatedPaymentMinor = 25_000_00L,
            invoiceDueMinor = 35_500_00L,
            dueDateMillis = BASE_TIME_MS + 10L * DAY_MS,
            paymentTerms = "7 Days Net Credit",
            notes = "Urgent wholesale dispatch via Sundarban Courier",
            qrVerificationPayload = "ADV-ERP|INV|INV-2025-1001|64500.00",
            hasHistoricalSnapshot = true,
            historicalAsOfMillis = BASE_TIME_MS - 5L * DAY_MS,
            historicalPreviousBalanceMinor = 4_000_00L,
            historicalAllocatedPaymentMinor = 25_000_00L,
            historicalInvoiceDueMinor = 39_500_00L,
            historicalClosingBalanceMinor = 43_500_00L,
            currentAccountBalanceMinor = 39_500_00L,
            asOfMillis = BASE_TIME_MS,
            isReshareAfterLaterActivity = false
        )

        val custPayBreakdown = PaymentReceiptBreakdown(
            paymentNumber = "CP-2025-501",
            paymentDateMillis = BASE_TIME_MS - 4L * DAY_MS,
            paymentAmountMinor = 25_000_00L,
            paymentMethod = "Bank Deposit (Prime Bank)",
            referenceNote = "TRX-991827",
            allocatedToInvoicesMinor = 25_000_00L,
            unallocatedAdvanceMinor = 0L,
            allocations = listOf(PaymentReceiptAllocation("inv-1", "INV-2025-1001", 25_000_00L)),
            previousBalanceMinor = 64_500_00L,
            balanceAfterPaymentMinor = 39_500_00L,
            currentAccountBalanceMinor = 39_500_00L,
            currencyCode = "BDT"
        )
        val supPayBreakdown = custPayBreakdown.copy(
            paymentNumber = "SP-2025-301",
            paymentAmountMinor = 9_000_00L,
            paymentMethod = "Bank TT Remittance",
            referenceNote = "TT-251120-8891",
            allocatedToInvoicesMinor = 9_000_00L,
            allocations = listOf(PaymentReceiptAllocation("po-cn-1", "PO-CN-2025-018", 9_000_00L)),
            previousBalanceMinor = 15_000_00L,
            balanceAfterPaymentMinor = 6_000_00L,
            currentAccountBalanceMinor = 6_000_00L,
            currencyCode = "CNY"
        )

        fun doc(
            module: CommunicationModule,
            num: String,
            status: CommunicationStatus,
            isSupplier: Boolean = false,
            items: List<RichDocumentLineItem> = richItems,
            fields: Map<String, String> = emptyMap(),
            balance: Long? = 39_500_00L,
            invBd: InvoiceFinancialBreakdown? = null,
            payBd: PaymentReceiptBreakdown? = null,
            remBd: DueReminderBreakdown? = null,
            stmtBd: LedgerStatementBreakdown? = null,
            retBd: ReturnOrExchangeBreakdown? = null,
            delBd: DeliveryChallanBreakdown? = null
        ) = SafeDocument(
            request = CommunicationRequest(module, "doc-${module.name.lowercase()}"),
            number = num,
            partyId = if (isSupplier) sup.id else cust.id,
            partyName = if (isSupplier) sup.name else cust.name,
            phone = if (isSupplier) sup.phone else cust.phone,
            supplier = isSupplier,
            fields = fields,
            status = status,
            balanceMinor = balance,
            documentDateMillis = BASE_TIME_MS,
            asOfMillis = BASE_TIME_MS,
            brand = brand,
            party = if (isSupplier) sup else cust,
            lineItems = items,
            invoiceBreakdown = invBd,
            paymentBreakdown = payBd,
            reminderBreakdown = remBd,
            statementBreakdown = stmtBd,
            returnExchangeBreakdown = retBd,
            deliveryBreakdown = delBd
        )

        return mapOf(
            CommunicationModule.INVOICE to doc(CommunicationModule.INVOICE, "INV-2025-1001", CommunicationStatus.PARTIAL, invBd = invBreakdown),
            CommunicationModule.PAYMENT to doc(CommunicationModule.PAYMENT, "CP-2025-501", CommunicationStatus.PAID, payBd = custPayBreakdown),
            CommunicationModule.LEDGER to doc(CommunicationModule.LEDGER, "LED-CUST-101", CommunicationStatus.UNPAID, items = emptyList(), stmtBd = custStmtBreakdown),
            CommunicationModule.REMINDER to doc(
                module = CommunicationModule.REMINDER,
                num = "REM-CUST-101",
                status = CommunicationStatus.OVERDUE,
                items = emptyList(),
                remBd = DueReminderBreakdown(
                    currentTotalDueMinor = 39_500_00L,
                    earliestDueDateMillis = BASE_TIME_MS - 3L * DAY_MS,
                    unpaidInvoiceCount = 2,
                    priorBalanceMinor = 4_000_00L,
                    latestInvoiceNumber = "INV-2025-1001",
                    latestInvoiceDateMillis = BASE_TIME_MS - 5L * DAY_MS,
                    latestInvoiceAmountMinor = 64_500_00L,
                    latestPaymentNumber = "CP-2025-501",
                    latestPaymentDateMillis = BASE_TIME_MS - 4L * DAY_MS,
                    latestPaymentAmountMinor = 25_000_00L,
                    asOfMillis = BASE_TIME_MS
                )
            ),
            CommunicationModule.DELIVERY to doc(
                module = CommunicationModule.DELIVERY,
                num = "DC-2025-077",
                status = CommunicationStatus.GENERAL,
                fields = mapOf("total_quantity" to "15"),
                delBd = DeliveryChallanBreakdown("INV-2025-1001", "Md. Arif Hossain", "Covered Van DH-11-4421", "Deliver before 5 PM", 15)
            ),
            CommunicationModule.RETURN to doc(
                module = CommunicationModule.RETURN,
                num = "RET-2025-001",
                status = CommunicationStatus.SETTLED,
                items = richItems.take(1).map { it.copy(quantity = 1, lineTotalMinor = 4_000_00L) },
                retBd = ReturnOrExchangeBreakdown("INV-2025-1001", 4_000_00L, 0L, 4_000_00L, 0L, "Customer Credit", 39_500_00L)
            ),
            CommunicationModule.EXCHANGE to doc(
                module = CommunicationModule.EXCHANGE,
                num = "EXC-2025-014",
                status = CommunicationStatus.PARTIAL,
                items = richItems.map { it.copy(quantity = 1) },
                retBd = ReturnOrExchangeBreakdown("INV-2025-1001", 4_000_00L, 1_200_00L, 0L, 1_200_00L, "Cash Difference", 40_700_00L)
            ),
            CommunicationModule.QUOTATION to doc(
                module = CommunicationModule.QUOTATION,
                num = "QUO-2025-302",
                status = CommunicationStatus.GENERAL,
                fields = mapOf("subtotal_amount" to "৳ 65,000.00", "discount_amount" to "৳ 2,000.00", "additional_charges" to "৳ 1,500.00", "document_amount" to "৳ 64,500.00", "sales_type" to "WHOLESALE", "payment_terms" to "50% Advance on Confirmation")
            ),
            CommunicationModule.SALES_ORDER to doc(
                module = CommunicationModule.SALES_ORDER,
                num = "SO-2025-415",
                status = CommunicationStatus.GENERAL,
                fields = mapOf("subtotal_amount" to "৳ 65,000.00", "discount_amount" to "৳ 2,000.00", "additional_charges" to "৳ 1,500.00", "document_amount" to "৳ 64,500.00", "sales_type" to "WHOLESALE", "payment_terms" to "Cash on Dispatch")
            ),
            CommunicationModule.PURCHASE_ORDER to doc(
                module = CommunicationModule.PURCHASE_ORDER,
                num = "PO-CN-2025-018",
                status = CommunicationStatus.PARTIAL,
                isSupplier = true,
                items = cnyPoItems,
                balance = 102_000_00L
            ),
            CommunicationModule.PACKING to doc(
                module = CommunicationModule.PACKING,
                num = "PO-CN-2025-018",
                status = CommunicationStatus.GENERAL,
                isSupplier = true,
                items = cnyPoItems.mapIndexed { idx, it -> it.copy(secondaryQuantityText = if (idx == 0) "CTN-001..002" else "CTN-003") },
                fields = mapOf("total_quantity" to "100", "total_carton" to "3", "gross_weight" to "84.500 kg", "total_cbm" to "0.480 m³"),
                balance = 102_000_00L
            ),
            CommunicationModule.SUPPLIER_PAYMENT to doc(
                module = CommunicationModule.SUPPLIER_PAYMENT,
                num = "SP-2025-301",
                status = CommunicationStatus.PAID,
                isSupplier = true,
                items = emptyList(),
                balance = 102_000_00L,
                payBd = supPayBreakdown
            ),
            CommunicationModule.STATEMENT to doc(
                module = CommunicationModule.STATEMENT,
                num = "STMT-CUST-101",
                status = CommunicationStatus.UNPAID,
                items = emptyList(),
                stmtBd = custStmtBreakdown
            ),
            CommunicationModule.SUPPLIER_STATEMENT to doc(
                module = CommunicationModule.SUPPLIER_STATEMENT,
                num = "STMT-SUP-CN-01",
                status = CommunicationStatus.PARTIAL,
                isSupplier = true,
                items = emptyList(),
                balance = 102_000_00L,
                stmtBd = supStmtBreakdown
            )
        )
    }

    private fun writeSamplePng(file: File, width: Int, height: Int, bgHex: Int, accentHex: Int) {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(bgHex)
        p.color = accentHex
        canvas.drawCircle(width * 0.5f, height * 0.5f, minOf(width, height) * 0.28f, p)
        p.color = Color.WHITE
        p.textSize = minOf(width, height) * 0.28f
        p.textAlign = Paint.Align.CENTER
        canvas.drawText("AE", width * 0.5f, height * 0.6f, p)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bmp.recycle()
    }

    private fun writeSampleSignature(context: Context) {
        val bmp = Bitmap.createBitmap(260, 80, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path = Path().apply {
            moveTo(24f, 52f)
            cubicTo(60f, 18f, 92f, 66f, 128f, 34f)
            cubicTo(160f, 12f, 195f, 62f, 236f, 30f)
        }
        canvas.drawPath(path, p)
        CompanyBrandingHelper.saveAuthorizedSignatureBitmap(context, bmp)
        bmp.recycle()
    }
}
