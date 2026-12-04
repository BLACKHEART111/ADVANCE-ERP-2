package com.pocketdev.advance_erp.feature.sales

import com.pocketdev.advance_erp.core.designsystem.StatusSuccessContainer
import com.pocketdev.advance_erp.core.designsystem.StatusErrorContainer
import androidx.compose.runtime.saveable.rememberSaveable
import com.pocketdev.advance_erp.core.designsystem.StatusSuccess
import com.pocketdev.advance_erp.core.designsystem.StatusError
import com.pocketdev.advance_erp.core.designsystem.ERPSurfaceVariant
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pocketdev.advance_erp.core.designsystem.PosTerminalIcon
import com.pocketdev.advance_erp.core.designsystem.PrimaryPurple
import com.pocketdev.advance_erp.core.designsystem.SecondaryTeal
import com.pocketdev.advance_erp.core.designsystem.TextMuted
import com.pocketdev.advance_erp.core.theme.ErpTheme
import com.pocketdev.advance_erp.core.engine.CustomerLastPriceResolver
import com.pocketdev.advance_erp.core.engine.ResolvedCustomerItemPrice
import com.pocketdev.advance_erp.core.engine.ResolvedPriceSource
import com.pocketdev.advance_erp.core.engine.SalesInvoiceCalculator
import com.pocketdev.advance_erp.core.util.Formatters
import com.pocketdev.advance_erp.core.util.firstInStockVariant
import com.pocketdev.advance_erp.core.util.resolveUnitCostMinorForSale
import com.pocketdev.advance_erp.core.util.sellableStockForProduct
import com.pocketdev.advance_erp.core.util.sellableStockForVariant
import com.pocketdev.advance_erp.data.entity.Customer
import com.pocketdev.advance_erp.data.entity.InventoryCostLayer
import com.pocketdev.advance_erp.data.entity.Product
import com.pocketdev.advance_erp.data.entity.ProductVariant
import com.pocketdev.advance_erp.data.entity.StockBalance
import com.pocketdev.advance_erp.data.entity.Warehouse
import com.pocketdev.advance_erp.domain.repository.InvoiceItemDraft
import com.pocketdev.advance_erp.domain.repository.NewCustomerDraft
import com.pocketdev.advance_erp.domain.repository.SalesInvoiceDraft
import com.pocketdev.advance_erp.feature.inventory.BarcodeQrScannerDialog

data class PosCartItem(
    val product: Product,
    val variant: ProductVariant? = null,
    var quantity: Int = 1,
    var unitPriceMinor: Long,
    var discountMinor: Long = 0L,
    val isPriceManuallyEdited: Boolean = false
) {
    val lineGrossMinor: Long get() = quantity * unitPriceMinor
    val lineTotalMinor: Long get() = (lineGrossMinor - discountMinor).coerceAtLeast(0L)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosDialog(
    products: List<Product>,
    variants: List<ProductVariant>,
    warehouses: List<Warehouse>,
    customers: List<Customer>,
    costLayers: List<InventoryCostLayer> = emptyList(),
    stockBalances: List<StockBalance> = emptyList(),
    salesViewModel: SalesViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedWarehouse by remember { mutableStateOf(warehouses.firstOrNull()) }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var isWalkInSelected by rememberSaveable { mutableStateOf(false) }
    var isWholesale by rememberSaveable { mutableStateOf(false) }
    val posUiState by salesViewModel.uiState.collectAsState()
    val isPosBangla = posUiState.language == com.pocketdev.advance_erp.core.model.AppLanguage.BANGLA
    val canViewPosCost = com.pocketdev.advance_erp.core.security.SecurityManager.canViewCost(posUiState.userRole)
    val canViewPosProfit = com.pocketdev.advance_erp.core.security.SecurityManager.canViewProfit(posUiState.userRole)
    val canViewPosCostOrProfit = canViewPosCost || canViewPosProfit
    val posCostProfitVisibility = com.pocketdev.advance_erp.core.security.rememberBiometricCostVisibility(
        key = "pos-cost-profit",
        allowed = canViewPosCostOrProfit,
        isBangla = isPosBangla,
        promptTitle = if (isPosBangla) "ক্রয়মূল্য ও লাভ দেখুন" else "View Cost & Profit",
        promptSubtitle = if (isPosBangla) "ক্রয়মূল্য ও লাভ দেখতে ফিঙ্গারপ্রিন্ট দিয়ে যাচাই করুন" else "Verify your fingerprint to view purchase price & profit"
    )
    val showCostAndProfit = posCostProfitVisibility.isVisible

    val cartItems = remember { mutableStateListOf<PosCartItem>() }
    var barcodeInput by rememberSaveable { mutableStateOf("") }
    var showScannerDialog by rememberSaveable { mutableStateOf(false) }

    var overallDiscountPercent by rememberSaveable { mutableStateOf(false) }
    var overallDiscountText by rememberSaveable { mutableStateOf("0") }
    var cashTenderedText by rememberSaveable { mutableStateOf("") }
    var autoPrintReceipt by rememberSaveable { mutableStateOf(true) }
    var isCheckingOut by rememberSaveable { mutableStateOf(false) }
    var checkoutError by rememberSaveable { mutableStateOf<String?>(null) }
    var lastCreatedReceiptNote by remember { mutableStateOf<String?>(null) }

    // Computations
    val subtotalMinor = cartItems.sumOf { it.lineTotalMinor }
    val discountVal = Formatters.normalizeAsciiNumberInput(overallDiscountText).toLongOrNull() ?: 0L
    val invoiceDiscountMinor = if (overallDiscountPercent) {
        val pct = discountVal.coerceIn(0L, 100L)
        (subtotalMinor * pct) / 100L
    } else {
        (discountVal * 100L).coerceAtMost(subtotalMinor)
    }
    val netTotalMinor = (subtotalMinor - invoiceDiscountMinor).coerceAtLeast(0L)
    val tenderedMinor = Formatters.normalizeAsciiNumberInput(cashTenderedText)
        .toBigDecimalOrNull()
        ?.multiply(java.math.BigDecimal("100"))
        ?.setScale(0, java.math.RoundingMode.HALF_UP)
        ?.toLong()
        ?.coerceAtLeast(0L) ?: 0L
    val changeDueMinor = (tenderedMinor - netTotalMinor).coerceAtLeast(0L)

    val variantsByProduct = remember(variants) { variants.groupBy { it.productId } }

    LaunchedEffect(selectedCustomer?.id) {
        salesViewModel.loadCustomerSummary(selectedCustomer?.id.orEmpty())
    }

    val activePosCustomerHistory = remember(
        selectedCustomer?.id,
        posUiState.selectedCustomerIdForPrices,
        posUiState.selectedCustomerPriceHistory
    ) {
        val custId = selectedCustomer?.id
        if (!custId.isNullOrBlank() && posUiState.selectedCustomerIdForPrices == custId) {
            posUiState.selectedCustomerPriceHistory
        } else {
            emptyList()
        }
    }

    fun resolvePosPriceInfo(prod: Product, variant: ProductVariant?): ResolvedCustomerItemPrice {
        return CustomerLastPriceResolver.resolvePrice(
            customer = selectedCustomer,
            product = prod,
            selectedVariant = variant,
            allVariantsOfProduct = variantsByProduct[prod.id].orEmpty(),
            historyRecords = activePosCustomerHistory
        )
    }

    fun defaultPosPriceMinor(prod: Product, variant: ProductVariant?): Long {
        val resolved = resolvePosPriceInfo(prod, variant)
        if (resolved.isFromCustomerHistory) return resolved.unitPriceMinor
        val basePrice = resolved.catalogPriceMinor
        return if (isWholesale) (basePrice * 90L) / 100L else basePrice
    }

    LaunchedEffect(selectedCustomer?.id, posUiState.selectedCustomerIdForPrices, posUiState.selectedCustomerPriceHistory) {
        val custId = selectedCustomer?.id
        val ready = custId.isNullOrBlank() || posUiState.selectedCustomerIdForPrices == custId
        if (!ready) return@LaunchedEffect
        for (i in cartItems.indices) {
            val item = cartItems[i]
            if (!item.isPriceManuallyEdited) {
                cartItems[i] = item.copy(unitPriceMinor = defaultPosPriceMinor(item.product, item.variant))
            }
        }
    }

    fun addOrIncrementBarcode(rawCode: String) {
        checkoutError = null
        val code = rawCode.trim()
        if (code.isBlank()) return
        val whId = selectedWarehouse?.id.orEmpty()

        // 1. Search variants
        val matchedVariant = variants.find {
            it.barcode.equals(code, ignoreCase = true) || it.sku.equals(code, ignoreCase = true)
        }

        if (matchedVariant != null) {
            val prod = products.find { it.id == matchedVariant.productId }
            if (prod != null) {
                if (sellableStockForVariant(stockBalances, whId, prod.id, matchedVariant.id) <= 0) {
                    checkoutError = "নির্বাচিত ভেরিয়েন্টটি স্টকে নেই (Stock Out)"
                    return
                }
                val existing = cartItems.find { it.variant?.id == matchedVariant.id }
                if (existing != null) {
                    val idx = cartItems.indexOf(existing)
                    cartItems[idx] = existing.copy(quantity = existing.quantity + 1)
                } else {
                    val price = defaultPosPriceMinor(prod, matchedVariant)
                    cartItems.add(PosCartItem(prod, matchedVariant, 1, price, isPriceManuallyEdited = false))
                }
                barcodeInput = ""
                return
            }
        }

        // 2. Search products
        val matchedProduct = products.find {
            it.barcode?.equals(code, ignoreCase = true) == true || it.baseSku.equals(code, ignoreCase = true)
        }

        if (matchedProduct != null) {
            val pVars = variantsByProduct[matchedProduct.id].orEmpty()
            if (pVars.isNotEmpty()) {
                val inStockVariant = firstInStockVariant(stockBalances, whId, matchedProduct.id, pVars)
                if (inStockVariant == null) {
                    checkoutError = "পণ্যটি স্টকে নেই (Stock Out)"
                    return
                }
                val existing = cartItems.find { it.variant?.id == inStockVariant.id }
                if (existing != null) {
                    val idx = cartItems.indexOf(existing)
                    cartItems[idx] = existing.copy(quantity = existing.quantity + 1)
                } else {
                    val price = defaultPosPriceMinor(matchedProduct, inStockVariant)
                    cartItems.add(PosCartItem(matchedProduct, inStockVariant, 1, price, isPriceManuallyEdited = false))
                }
                barcodeInput = ""
                return
            }
            if (sellableStockForProduct(stockBalances, whId, matchedProduct.id, emptyList()) <= 0) {
                checkoutError = "পণ্যটি স্টকে নেই (Stock Out)"
                return
            }
            val existing = cartItems.find { it.product.id == matchedProduct.id && it.variant == null }
            if (existing != null) {
                val idx = cartItems.indexOf(existing)
                cartItems[idx] = existing.copy(quantity = existing.quantity + 1)
            } else {
                val price = defaultPosPriceMinor(matchedProduct, null)
                cartItems.add(PosCartItem(matchedProduct, null, 1, price, isPriceManuallyEdited = false))
            }
            barcodeInput = ""
        }
    }

    val dueMinor = (netTotalMinor - tenderedMinor).coerceAtLeast(0L)
    val hasCustomerChoice = selectedCustomer != null || isWalkInSelected
    val isWalkIn = selectedCustomer == null && isWalkInSelected
    val canCheckout = hasCustomerChoice && cartItems.isNotEmpty() && !isCheckingOut && selectedWarehouse != null &&
        (!isWalkIn || dueMinor == 0L)
    var customerMenu by rememberSaveable { mutableStateOf(false) }
    var warehouseMenu by rememberSaveable { mutableStateOf(false) }

    val suggestions = remember(barcodeInput, products) {
        val q = barcodeInput.trim()
        if (q.length < 2) emptyList()
        else products.filter {
            it.nameEn.contains(q, ignoreCase = true) || it.baseSku.contains(q, ignoreCase = true)
        }.take(5)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.98f).fillMaxHeight(0.96f),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                // Compact header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        val posPalette = ErpTheme.palette
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(colors = posPalette.brandGradientColors)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(PosTerminalIcon, contentDescription = null, tint = posPalette.onBrandGradient, modifier = Modifier.size(21.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("দ্রুত বিক্রয় কাউন্টার (POS)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text("কাউন্টার ক্যাশ সেল ও রসিদ প্রিন্ট", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                    FilterChip(
                        selected = isWholesale,
                        onClick = {
                            isWholesale = !isWholesale
                            for (i in cartItems.indices) {
                                val item = cartItems[i]
                                if (!item.isPriceManuallyEdited) {
                                    cartItems[i] = item.copy(unitPriceMinor = defaultPosPriceMinor(item.product, item.variant))
                                }
                            }
                        },
                        label = { Text(if (isWholesale) "পাইকারি" else "খুচরা", maxLines = 1) }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    if (canViewPosCostOrProfit) {
                        IconButton(
                            onClick = posCostProfitVisibility.toggle,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (showCostAndProfit) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                contentDescription = "Cost & Profit Visibility",
                                tint = if (showCostAndProfit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, contentDescription = "Close") }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                // Everything scrolls vertically (phone-friendly single column)
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Customer & warehouse
                    ExposedDropdownMenuBox(expanded = customerMenu, onExpandedChange = { customerMenu = it }) {
                        OutlinedTextField(
                            value = when {
                                selectedCustomer != null -> "${selectedCustomer!!.name} (${selectedCustomer!!.phone})"
                                isWalkInSelected -> if (isPosBangla) "নগদ ক্রেতা (Walk-in Cash Customer)" else "Walk-in Cash Customer"
                                else -> if (isPosBangla) "গ্রাহক / ক্রেতা নির্বাচন করুন *" else "Select Customer *"
                            },
                            onValueChange = {}, readOnly = true,
                            isError = !hasCustomerChoice && cartItems.isNotEmpty(),
                            label = { Text("Customer / ক্রেতা *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerMenu) },
                            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = customerMenu, onDismissRequest = { customerMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Walk-in Cash Customer (নগদ ক্রেতা)") },
                                onClick = {
                                    selectedCustomer = null
                                    isWalkInSelected = true
                                    checkoutError = null
                                    customerMenu = false
                                }
                            )
                            customers.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text("${c.name} • ${c.phone}") },
                                    onClick = {
                                        selectedCustomer = c
                                        isWalkInSelected = false
                                        checkoutError = null
                                        customerMenu = false
                                    }
                                )
                            }
                        }
                    }
                    if (warehouses.size > 1) {
                        ExposedDropdownMenuBox(expanded = warehouseMenu, onExpandedChange = { warehouseMenu = it }) {
                            OutlinedTextField(
                                value = selectedWarehouse?.name ?: "", onValueChange = {}, readOnly = true,
                                label = { Text("Warehouse / গুদাম") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = warehouseMenu) },
                                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = warehouseMenu, onDismissRequest = { warehouseMenu = false }) {
                                warehouses.forEach { w ->
                                    DropdownMenuItem(text = { Text(w.name) }, onClick = { selectedWarehouse = w; warehouseMenu = false })
                                }
                            }
                        }
                    }

                    // Scan / search
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = barcodeInput,
                            onValueChange = {
                                barcodeInput = it
                                if (it.endsWith("\n") || (it.length in 8..14 && it.all { ch -> ch.isDigit() })) {
                                    addOrIncrementBarcode(it.trim())
                                }
                            },
                            label = { Text("Barcode / SKU / পণ্যের নাম") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { addOrIncrementBarcode(barcodeInput) })
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = { showScannerDialog = true },
                            modifier = Modifier.size(52.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
                        ) {
                            Icon(Icons.Outlined.QrCodeScanner, contentDescription = "Scan", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                    val washedColor = TextMuted.copy(alpha = 0.42f)
                    suggestions.forEach { p ->
                        val pVars = variantsByProduct[p.id].orEmpty()
                        val prodStock = sellableStockForProduct(
                            stockBalances = stockBalances,
                            warehouseId = selectedWarehouse?.id.orEmpty(),
                            productId = p.id,
                            productVariants = pVars
                        )
                        val isProdInStock = prodStock > 0
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isProdInStock) 0.5f else 0.18f))
                                .clickable(enabled = isProdInStock) {
                                    addOrIncrementBarcode(p.baseSku.ifBlank { p.barcode ?: "" })
                                }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${p.nameEn} (${p.baseSku})",
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                maxLines = 1,
                                color = if (isProdInStock) Color.Unspecified else washedColor
                            )
                            val previewVariant = if (pVars.isNotEmpty()) {
                                firstInStockVariant(stockBalances, selectedWarehouse?.id.orEmpty(), p.id, pVars)
                            } else null
                            val resolvedSugPrice = resolvePosPriceInfo(p, previewVariant)
                            Text(
                                text = when {
                                    !isProdInStock -> "স্টক নেই"
                                    resolvedSugPrice.isFromCustomerHistory ->
                                        "পূর্বের: ৳${Formatters.formatMinorUnit(resolvedSugPrice.unitPriceMinor)} • ক্যাটালগ: ৳${Formatters.formatMinorUnit(resolvedSugPrice.catalogPriceMinor)} • স্টক: $prodStock"
                                    else ->
                                        "৳${Formatters.formatMinorUnit(resolvedSugPrice.catalogPriceMinor)} • স্টক: $prodStock"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isProdInStock) FontWeight.SemiBold else FontWeight.Normal,
                                color = when {
                                    !isProdInStock -> washedColor
                                    resolvedSugPrice.isFromCustomerHistory -> PrimaryPurple
                                    else -> Color.Unspecified
                                }
                            )
                        }
                    }

                    // Cart
                    if (cartItems.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Cart is empty / কার্ট খালি", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Scan barcode or search a product", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                            }
                        }
                    } else {
                        cartItems.toList().forEach { item ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.product.nameEn, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            val sub = item.variant?.let { "${it.color ?: ""} ${it.size ?: ""} | SKU: ${it.sku}" } ?: "SKU: ${item.product.baseSku}"
                                            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        }
                                        IconButton(onClick = { cartItems.remove(item) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        IconButton(onClick = {
                                            checkoutError = null
                                            val idx = cartItems.indexOf(item)
                                            if (idx >= 0) { if (item.quantity > 1) cartItems[idx] = item.copy(quantity = item.quantity - 1) else cartItems.removeAt(idx) }
                                        }, modifier = Modifier.size(32.dp)) { Icon(Icons.Outlined.Remove, contentDescription = "Decrease") }
                                        // Editable quantity
                                        OutlinedTextField(
                                            value = item.quantity.toString(),
                                            onValueChange = { t ->
                                                checkoutError = null
                                                val q = Formatters.normalizeAsciiNumberInput(t).filter { it.isDigit() }.toIntOrNull()
                                                val idx = cartItems.indexOf(item)
                                                if (idx >= 0 && q != null && q > 0) cartItems[idx] = item.copy(quantity = q)
                                            },
                                            label = { Text("Qty") }, singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.width(80.dp)
                                        )
                                        IconButton(onClick = {
                                            checkoutError = null
                                            val idx = cartItems.indexOf(item)
                                            if (idx >= 0) cartItems[idx] = item.copy(quantity = item.quantity + 1)
                                        }, modifier = Modifier.size(32.dp)) { Icon(Icons.Outlined.Add, contentDescription = "Increase") }
                                        // Editable unit price
                                        var priceText by remember(item.product.id, item.variant?.id) {
                                            mutableStateOf(SalesInvoiceCalculator.formatMajorEditable(item.unitPriceMinor))
                                        }
                                        LaunchedEffect(item.unitPriceMinor) {
                                            val parsedFieldMinor = Formatters.normalizeAsciiNumberInput(priceText)
                                                .toDoubleOrNull()
                                                ?.let { Math.round(it * 100) }
                                            if (parsedFieldMinor != item.unitPriceMinor) {
                                                priceText = SalesInvoiceCalculator.formatMajorEditable(item.unitPriceMinor)
                                            }
                                        }
                                        OutlinedTextField(
                                            value = priceText,
                                            onValueChange = { t ->
                                                checkoutError = null
                                                priceText = t
                                                val v = Formatters.normalizeAsciiNumberInput(t).toDoubleOrNull()
                                                val idx = cartItems.indexOf(item)
                                                if (idx >= 0) {
                                                    val newMinor = if (v != null && v >= 0) Math.round(v * 100) else cartItems[idx].unitPriceMinor
                                                    cartItems[idx] = cartItems[idx].copy(
                                                        unitPriceMinor = newMinor,
                                                        isPriceManuallyEdited = true
                                                    )
                                                }
                                            },
                                            label = { Text("Price ৳") }, singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Text("Line total: ৳${Formatters.formatMinorUnit(item.lineTotalMinor)}", fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.End))

                                    val posResolvedPrice = resolvePosPriceInfo(item.product, item.variant)
                                    val posUnitCostMinor = resolveUnitCostMinorForSale(
                                        layers = costLayers,
                                        productId = item.product.id,
                                        variantId = item.variant?.id,
                                        warehouseId = selectedWarehouse?.id,
                                        variantCostMinor = item.variant?.variantCostMinor,
                                        productPurchasePriceMinor = item.product.purchasePriceMinor
                                    )
                                    if (posResolvedPrice.isFromCustomerHistory) {
                                        val isAtLastRate = item.unitPriceMinor == posResolvedPrice.unitPriceMinor
                                        val catalogRateMinor = if (isWholesale) (posResolvedPrice.catalogPriceMinor * 90L) / 100L else posResolvedPrice.catalogPriceMinor
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(PrimaryPurple.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (isAtLastRate) {
                                                    val srcTag = if (posResolvedPrice.source == ResolvedPriceSource.CUSTOMER_SAME_PRODUCT_VARIANT) "একই পণ্য • " else ""
                                                    "${srcTag}পূর্বের দর • ক্যাটালগ: ৳${Formatters.formatMinorUnit(catalogRateMinor)}"
                                                } else {
                                                    "পূর্বের দর: ৳${Formatters.formatMinorUnit(posResolvedPrice.unitPriceMinor)}"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PrimaryPurple,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (!isAtLastRate) {
                                                Text(
                                                    text = "পূর্বের দর বসান",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = PrimaryPurple,
                                                    modifier = Modifier
                                                        .clickable {
                                                            val idx = cartItems.indexOf(item)
                                                            if (idx >= 0) {
                                                                cartItems[idx] = cartItems[idx].copy(
                                                                    unitPriceMinor = posResolvedPrice.unitPriceMinor,
                                                                    isPriceManuallyEdited = false
                                                                )
                                                            }
                                                        }
                                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            } else if (item.unitPriceMinor != catalogRateMinor) {
                                                Text(
                                                    text = "ক্যাটালগ দর",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = PrimaryPurple,
                                                    modifier = Modifier
                                                        .clickable {
                                                            val idx = cartItems.indexOf(item)
                                                            if (idx >= 0) {
                                                                cartItems[idx] = cartItems[idx].copy(
                                                                    unitPriceMinor = catalogRateMinor,
                                                                    isPriceManuallyEdited = true
                                                                )
                                                            }
                                                        }
                                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (CustomerLastPriceResolver.isBelowUnitCost(item.unitPriceMinor, posUnitCostMinor)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(StatusErrorContainer, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = if (showCostAndProfit && canViewPosCost) {
                                                    "⚠️ সতর্কতা: বিক্রয় দর (৳${Formatters.formatMinorUnit(item.unitPriceMinor)}) বর্তমান কেনা খরচের (৳${Formatters.formatMinorUnit(posUnitCostMinor)}) চেয়ে কম!"
                                                } else {
                                                    "⚠️ সতর্কতা: এই বিক্রয় দর বর্তমান কেনা খরচের চেয়ে কম!"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = StatusError
                                            )
                                        }
                                    }

                                    if (showCostAndProfit && (canViewPosCost || canViewPosProfit)) {
                                        val unitCostMinor = posUnitCostMinor
                                        val lineCostMinor = unitCostMinor * item.quantity
                                        val lineProfitMinor = item.lineTotalMinor - lineCostMinor
                                        val profitColor = if (lineProfitMinor >= 0) StatusSuccess else StatusError

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(ERPSurfaceVariant, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (canViewPosCost) {
                                                Text(
                                                    text = "কেনা: ৳${Formatters.formatMinorUnit(unitCostMinor)}/pc",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (canViewPosProfit) {
                                                Text(
                                                    text = "লাভ: ৳${Formatters.formatMinorUnit(lineProfitMinor)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = profitColor
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()
                    Text("Payment & Settlement", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal:", style = MaterialTheme.typography.bodyMedium)
                        Text("৳${Formatters.formatMinorUnit(subtotalMinor)}", fontWeight = FontWeight.SemiBold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Discount:")
                            Spacer(modifier = Modifier.width(6.dp))
                            FilterChip(
                                selected = overallDiscountPercent,
                                onClick = { overallDiscountPercent = !overallDiscountPercent },
                                label = { Text(if (overallDiscountPercent) "%" else "৳") }
                            )
                        }
                        OutlinedTextField(
                            value = overallDiscountText,
                            onValueChange = { overallDiscountText = it.filter { ch -> ch.isDigit() } },
                            modifier = Modifier.width(110.dp), singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f), RoundedCornerShape(8.dp)).padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("NET PAYABLE:", fontWeight = FontWeight.Bold)
                        Text("৳${Formatters.formatMinorUnit(netTotalMinor)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }

                    if (showCostAndProfit && canViewPosProfit && cartItems.isNotEmpty()) {
                        val totalCostMinor = cartItems.sumOf { item ->
                            val unitCost = resolveUnitCostMinorForSale(
                                layers = costLayers,
                                productId = item.product.id,
                                variantId = item.variant?.id,
                                warehouseId = selectedWarehouse?.id,
                                variantCostMinor = item.variant?.variantCostMinor,
                                productPurchasePriceMinor = item.product.purchasePriceMinor
                            )
                            unitCost * item.quantity
                        }
                        val totalProfitMinor = netTotalMinor - totalCostMinor
                        val totalProfitColor = if (totalProfitMinor >= 0) StatusSuccess else StatusError
                        val marginPct = if (netTotalMinor > 0) (totalProfitMinor.toDouble() / netTotalMinor.toDouble()) * 100 else 0.0

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StatusSuccessContainer, RoundedCornerShape(8.dp))
                                .border(1.dp, StatusSuccessContainer, RoundedCornerShape(8.dp))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("মোট আনুমানিক লাভ:", fontWeight = FontWeight.Bold, color = StatusSuccess)
                            Text(
                                "৳${Formatters.formatMinorUnit(totalProfitMinor)} (${String.format(java.util.Locale.US, "%.1f", marginPct)}%)",
                                fontWeight = FontWeight.Bold,
                                color = totalProfitColor
                            )
                        }
                    }

                    Text("Quick Cash Tender:", style = MaterialTheme.typography.labelSmall)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Exact" to (netTotalMinor / 100.0), "৳500" to 500.0, "৳1000" to 1000.0, "৳2000" to 2000.0).forEach { (btnLabel, amt) ->
                            Button(
                                onClick = {
                                    checkoutError = null
                                    cashTenderedText = String.format(java.util.Locale.US, "%.0f", amt)
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                            ) { Text(btnLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) }
                        }
                    }
                    OutlinedTextField(
                        value = cashTenderedText,
                        onValueChange = {
                            checkoutError = null
                            cashTenderedText = it
                        },
                        label = { Text("Cash Received / গৃহীত টাকা (৳)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    Box(modifier = Modifier.fillMaxWidth().background(StatusSuccessContainer, RoundedCornerShape(8.dp)).border(1.dp, StatusSuccessContainer, RoundedCornerShape(8.dp)).padding(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Change / ফেরত:", fontWeight = FontWeight.SemiBold, color = StatusSuccess)
                            Text("৳${Formatters.formatMinorUnit(changeDueMinor)}", fontWeight = FontWeight.Bold, color = StatusSuccess)
                        }
                    }
                    if (dueMinor > 0L) {
                        Box(modifier = Modifier.fillMaxWidth().background(StatusErrorContainer, RoundedCornerShape(8.dp)).border(1.dp, StatusError, RoundedCornerShape(8.dp)).padding(10.dp)) {
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Due / বকেয়া:", fontWeight = FontWeight.SemiBold, color = StatusError)
                                    Text("৳${Formatters.formatMinorUnit(dueMinor)}", fontWeight = FontWeight.Bold, color = StatusError)
                                }
                                if (isWalkIn) {
                                    Text("বকেয়া বিক্রির জন্য একজন ক্রেতা নির্বাচন করুন / Select a customer to sell on credit", style = MaterialTheme.typography.bodySmall, color = StatusError)
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = autoPrintReceipt, onCheckedChange = { autoPrintReceipt = it })
                        Text("Auto-print Thermal Receipt", style = MaterialTheme.typography.bodySmall)
                    }
                    lastCreatedReceiptNote?.let { Text(it, color = StatusSuccess, fontWeight = FontWeight.SemiBold) }
                    if (!hasCustomerChoice && cartItems.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StatusErrorContainer, RoundedCornerShape(8.dp))
                                .border(1.dp, StatusError, RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = if (isPosBangla) {
                                    "বিক্রি সম্পন্ন করতে অনুগ্রহ করে গ্রাহক অথবা নগদ ক্রেতা (Walk-in) নির্বাচন করুন"
                                } else {
                                    "Please select a customer or Walk-in Cash Customer to complete sale"
                                },
                                color = StatusError,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    checkoutError?.let { errMsg ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StatusErrorContainer, RoundedCornerShape(8.dp))
                                .border(1.dp, StatusError, RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Text(errMsg, color = StatusError, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val wh = selectedWarehouse ?: return@Button
                        if (!canCheckout) return@Button
                        checkoutError = null
                        isCheckingOut = true
                        val itemDrafts = cartItems.map {
                            InvoiceItemDraft(
                                productId = it.product.id, variantId = it.variant?.id,
                                quantity = it.quantity, unitPriceMinor = it.unitPriceMinor, discountMinor = it.discountMinor
                            )
                        }
                        val paidAmount = tenderedMinor.coerceAtMost(netTotalMinor)
                        val draft = SalesInvoiceDraft(
                            customerId = selectedCustomer?.id ?: "",
                            warehouseId = wh.id,
                            discountMinor = invoiceDiscountMinor,
                            paidAmountMinor = paidAmount,
                            paymentMethod = "CASH",
                            items = itemDrafts,
                            newCustomerDraft = if (selectedCustomer == null) {
                                NewCustomerDraft(name = "Walk-in Customer", phone = "0000000000", address = "Counter")
                            } else null,
                            salesType = if (isWholesale) "WHOLESALE" else "RETAIL"
                        )
                        val changeNow = changeDueMinor
                        val dueNow = dueMinor
                        salesViewModel.createAndConfirmInvoice(
                            draft = draft,
                            onSuccess = {
                                isCheckingOut = false
                                checkoutError = null
                                cartItems.clear()
                                cashTenderedText = ""
                                overallDiscountText = "0"
                                selectedCustomer = null
                                isWalkInSelected = false
                                lastCreatedReceiptNote = if (dueNow > 0L) "Sale saved. Due: ৳${Formatters.formatMinorUnit(dueNow)}"
                                    else "Sale completed! Change: ৳${Formatters.formatMinorUnit(changeNow)}"
                            },
                            onError = { errMsg ->
                                isCheckingOut = false
                                checkoutError = errMsg
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    enabled = canCheckout,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess)
                ) {
                    Text(
                        if (isCheckingOut) "Processing..." else "COMPLETE SALE / বিক্রি সম্পন্ন (৳${Formatters.formatMinorUnit(netTotalMinor)})",
                        fontWeight = FontWeight.Bold, maxLines = 1
                    )
                }
            }
        }
    }

    if (showScannerDialog) {
        BarcodeQrScannerDialog(
            language = com.pocketdev.advance_erp.core.model.AppLanguage.BANGLA,
            onDismiss = { showScannerDialog = false },
            onCodeScanned = { code ->
                showScannerDialog = false
                addOrIncrementBarcode(code)
            }
        )
    }
}
