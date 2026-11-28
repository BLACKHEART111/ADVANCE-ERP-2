package com.pocketdev.advance_erp.core.engine

import com.pocketdev.advance_erp.data.entity.Customer
import com.pocketdev.advance_erp.data.entity.Product
import com.pocketdev.advance_erp.data.entity.ProductVariant

data class CustomerHistoricalSaleRecord(
    val invoiceId: String,
    val invoiceNumber: String,
    val invoiceDate: Long,
    val createdAt: Long,
    val productId: String,
    val variantId: String?,
    val unitPriceMinor: Long,
    val quantity: Int
)

enum class ResolvedPriceSource {
    CUSTOMER_EXACT_VARIANT,
    CUSTOMER_SAME_PRODUCT_VARIANT,
    CATALOG
}

data class ResolvedCustomerItemPrice(
    val unitPriceMinor: Long,
    val catalogPriceMinor: Long,
    val source: ResolvedPriceSource,
    val lastInvoiceNumber: String? = null,
    val lastInvoiceDate: Long? = null
) {
    val isFromCustomerHistory: Boolean
        get() = source != ResolvedPriceSource.CATALOG

    val differsFromCatalog: Boolean
        get() = unitPriceMinor != catalogPriceMinor
}

object CustomerLastPriceResolver {

    fun isWalkInCustomer(customer: Customer?): Boolean {
        if (customer == null) return true
        val trimmedName = customer.name.trim()
        if (trimmedName.equals("Walk-in Customer", ignoreCase = true) ||
            trimmedName.equals("Walk-in Cash Customer", ignoreCase = true) ||
            trimmedName.contains("নগদ ক্রেতা")
        ) {
            return true
        }
        val digitsOnly = customer.phone.filter { it.isDigit() }
        if (digitsOnly.isNotEmpty() && digitsOnly.all { it == '0' }) {
            return true
        }
        return false
    }

    fun resolvePrice(
        customer: Customer?,
        product: Product,
        selectedVariant: ProductVariant?,
        allVariantsOfProduct: List<ProductVariant>,
        historyRecords: List<CustomerHistoricalSaleRecord>,
        excludeInvoiceId: String? = null
    ): ResolvedCustomerItemPrice {
        val catalogPriceMinor = selectedVariant?.variantPriceMinor ?: product.sellingPriceMinor
        if (isWalkInCustomer(customer) || historyRecords.isEmpty()) {
            return ResolvedCustomerItemPrice(
                unitPriceMinor = catalogPriceMinor,
                catalogPriceMinor = catalogPriceMinor,
                source = ResolvedPriceSource.CATALOG
            )
        }

        val sortedProductHistory = historyRecords
            .asSequence()
            .filter { it.invoiceId != excludeInvoiceId && it.productId == product.id && it.unitPriceMinor > 0L }
            .sortedWith(
                compareByDescending<CustomerHistoricalSaleRecord> { it.invoiceDate }
                    .thenByDescending { it.createdAt }
            )
            .toList()

        if (sortedProductHistory.isEmpty()) {
            return ResolvedCustomerItemPrice(
                unitPriceMinor = catalogPriceMinor,
                catalogPriceMinor = catalogPriceMinor,
                source = ResolvedPriceSource.CATALOG
            )
        }

        val selectedVariantId = selectedVariant?.id

        // Priority 1: Exact product + variant match
        val exactMatch = sortedProductHistory.firstOrNull { it.variantId == selectedVariantId }
        if (exactMatch != null) {
            return ResolvedCustomerItemPrice(
                unitPriceMinor = exactMatch.unitPriceMinor,
                catalogPriceMinor = catalogPriceMinor,
                source = ResolvedPriceSource.CUSTOMER_EXACT_VARIANT,
                lastInvoiceNumber = exactMatch.invoiceNumber,
                lastInvoiceDate = exactMatch.invoiceDate
            )
        }

        // Priority 2: Same product, different variant with identical catalog selling price
        if (selectedVariant != null) {
            val variantCatalogById = allVariantsOfProduct.associate { it.id to it.variantPriceMinor }
            val samePriceVariantMatch = sortedProductHistory.firstOrNull { record ->
                (record.variantId != null && variantCatalogById[record.variantId] == selectedVariant.variantPriceMinor) ||
                    (record.variantId == null && product.sellingPriceMinor == selectedVariant.variantPriceMinor)
            }
            if (samePriceVariantMatch != null) {
                return ResolvedCustomerItemPrice(
                    unitPriceMinor = samePriceVariantMatch.unitPriceMinor,
                    catalogPriceMinor = catalogPriceMinor,
                    source = ResolvedPriceSource.CUSTOMER_SAME_PRODUCT_VARIANT,
                    lastInvoiceNumber = samePriceVariantMatch.invoiceNumber,
                    lastInvoiceDate = samePriceVariantMatch.invoiceDate
                )
            }
        }

        // Priority 3: Fallback to catalog default selling price
        return ResolvedCustomerItemPrice(
            unitPriceMinor = catalogPriceMinor,
            catalogPriceMinor = catalogPriceMinor,
            source = ResolvedPriceSource.CATALOG
        )
    }

    fun isBelowUnitCost(unitPriceMinor: Long, unitCostMinor: Long): Boolean =
        unitPriceMinor > 0L && unitCostMinor > 0L && unitPriceMinor < unitCostMinor
}
