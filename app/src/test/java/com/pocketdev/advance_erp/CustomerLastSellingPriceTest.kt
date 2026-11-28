package com.pocketdev.advance_erp

import com.pocketdev.advance_erp.core.engine.CustomerHistoricalSaleRecord
import com.pocketdev.advance_erp.core.engine.CustomerLastPriceResolver
import com.pocketdev.advance_erp.core.engine.ResolvedPriceSource
import com.pocketdev.advance_erp.data.entity.Customer
import com.pocketdev.advance_erp.data.entity.Product
import com.pocketdev.advance_erp.data.entity.ProductVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerLastSellingPriceTest {

    private val regularCustomer = Customer(
        id = "cust-1",
        customerCode = "CUST-1001",
        name = "Karim Footwear",
        phone = "01711112222",
        address = "Dhaka"
    )

    private val walkInCustomer = Customer(
        id = "cust-walkin",
        customerCode = "CUST-9999",
        name = "Walk-in Customer",
        phone = "0000000000",
        address = "Counter"
    )

    private val productInsole = Product(
        id = "prod-1",
        categoryId = "cat-1",
        nameEn = "4D Cloud Insole",
        nameBn = "৪ডি ইনসোল",
        baseSku = "INS-001",
        purchasePriceMinor = 8_000L, // ৳80.00
        sellingPriceMinor = 13_000L  // ৳130.00
    )

    private val varSize36 = ProductVariant(
        id = "var-36",
        productId = "prod-1",
        sku = "INS-001-36",
        color = "Black",
        size = "35-36",
        variantPriceMinor = 13_000L,
        variantCostMinor = 8_000L
    )

    private val varSize40 = ProductVariant(
        id = "var-40",
        productId = "prod-1",
        sku = "INS-001-40",
        color = "Black",
        size = "39-40",
        variantPriceMinor = 13_000L, // Same catalog price as 35-36
        variantCostMinor = 8_000L
    )

    private val varPremiumBox = ProductVariant(
        id = "var-prem",
        productId = "prod-1",
        sku = "INS-001-PREM",
        color = "Gold",
        size = "Special",
        variantPriceMinor = 18_000L, // Different catalog price
        variantCostMinor = 10_000L
    )

    private val allVariants = listOf(varSize36, varSize40, varPremiumBox)

    @Test
    fun resolvePrice_picksNewestPostedExactVariantSaleOverOlderOnes() {
        val history = listOf(
            CustomerHistoricalSaleRecord("inv-old", "INV-001", invoiceDate = 1000L, createdAt = 1000L, productId = "prod-1", variantId = "var-36", unitPriceMinor = 12_000L, quantity = 10),
            CustomerHistoricalSaleRecord("inv-new", "INV-005", invoiceDate = 5000L, createdAt = 5000L, productId = "prod-1", variantId = "var-36", unitPriceMinor = 11_000L, quantity = 20)
        )

        val resolved = CustomerLastPriceResolver.resolvePrice(
            customer = regularCustomer,
            product = productInsole,
            selectedVariant = varSize36,
            allVariantsOfProduct = allVariants,
            historyRecords = history
        )

        assertEquals(11_000L, resolved.unitPriceMinor)
        assertEquals(13_000L, resolved.catalogPriceMinor)
        assertEquals(ResolvedPriceSource.CUSTOMER_EXACT_VARIANT, resolved.source)
        assertEquals("INV-005", resolved.lastInvoiceNumber)
        assertTrue(resolved.isFromCustomerHistory)
        assertTrue(resolved.differsFromCatalog)
    }

    @Test
    fun resolvePrice_sameProductVariantFallback_matchesOnlyEqualCatalogPriceVariants() {
        val history = listOf(
            CustomerHistoricalSaleRecord("inv-1", "INV-010", invoiceDate = 2000L, createdAt = 2000L, productId = "prod-1", variantId = "var-36", unitPriceMinor = 11_500L, quantity = 15)
        )

        // New size 39-40 shares ৳130 catalog price with 35-36 -> reuses customer's ৳115 rate
        val sameTier = CustomerLastPriceResolver.resolvePrice(
            customer = regularCustomer,
            product = productInsole,
            selectedVariant = varSize40,
            allVariantsOfProduct = allVariants,
            historyRecords = history
        )
        assertEquals(11_500L, sameTier.unitPriceMinor)
        assertEquals(ResolvedPriceSource.CUSTOMER_SAME_PRODUCT_VARIANT, sameTier.source)
        assertTrue(sameTier.isFromCustomerHistory)

        // Special Gold variant has ৳180 catalog price (differs from ৳130) -> falls back to ৳180 catalog
        val diffTier = CustomerLastPriceResolver.resolvePrice(
            customer = regularCustomer,
            product = productInsole,
            selectedVariant = varPremiumBox,
            allVariantsOfProduct = allVariants,
            historyRecords = history
        )
        assertEquals(18_000L, diffTier.unitPriceMinor)
        assertEquals(18_000L, diffTier.catalogPriceMinor)
        assertEquals(ResolvedPriceSource.CATALOG, diffTier.source)
        assertFalse(diffTier.isFromCustomerHistory)
    }

    @Test
    fun resolvePrice_ignoresWalkInCustomersAndExcludedEditingInvoice() {
        val history = listOf(
            CustomerHistoricalSaleRecord("inv-editing", "INV-020", invoiceDate = 9000L, createdAt = 9000L, productId = "prod-1", variantId = "var-36", unitPriceMinor = 10_500L, quantity = 5),
            CustomerHistoricalSaleRecord("inv-prior", "INV-012", invoiceDate = 3000L, createdAt = 3000L, productId = "prod-1", variantId = "var-36", unitPriceMinor = 11_200L, quantity = 10)
        )

        // Walk-in null & synthetic walk-in always receive catalog price
        assertEquals(
            ResolvedPriceSource.CATALOG,
            CustomerLastPriceResolver.resolvePrice(null, productInsole, varSize36, allVariants, history).source
        )
        assertEquals(
            ResolvedPriceSource.CATALOG,
            CustomerLastPriceResolver.resolvePrice(walkInCustomer, productInsole, varSize36, allVariants, history).source
        )

        // Editing INV-020 excludes INV-020 itself and resolves to INV-012's ৳112 rate
        val edited = CustomerLastPriceResolver.resolvePrice(
            customer = regularCustomer,
            product = productInsole,
            selectedVariant = varSize36,
            allVariantsOfProduct = allVariants,
            historyRecords = history,
            excludeInvoiceId = "inv-editing"
        )
        assertEquals(11_200L, edited.unitPriceMinor)
        assertEquals("INV-012", edited.lastInvoiceNumber)
    }

    @Test
    fun isBelowUnitCost_triggersOnlyWhenPositiveSellingPriceIsBelowPositiveCost() {
        assertTrue(CustomerLastPriceResolver.isBelowUnitCost(unitPriceMinor = 10_000L, unitCostMinor = 10_500L))
        assertFalse(CustomerLastPriceResolver.isBelowUnitCost(unitPriceMinor = 10_500L, unitCostMinor = 10_500L))
        assertFalse(CustomerLastPriceResolver.isBelowUnitCost(unitPriceMinor = 11_000L, unitCostMinor = 10_500L))
        assertFalse(CustomerLastPriceResolver.isBelowUnitCost(unitPriceMinor = 0L, unitCostMinor = 10_500L))
        assertFalse(CustomerLastPriceResolver.isBelowUnitCost(unitPriceMinor = 10_000L, unitCostMinor = 0L))
    }
}
