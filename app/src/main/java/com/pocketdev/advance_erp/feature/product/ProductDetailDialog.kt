package com.pocketdev.advance_erp.feature.product

import com.pocketdev.advance_erp.core.designsystem.StatusWarning
import com.pocketdev.advance_erp.core.designsystem.StatusErrorContainer
import androidx.compose.runtime.saveable.rememberSaveable
import com.pocketdev.advance_erp.core.designsystem.ERPSurfaceVariant
import com.pocketdev.advance_erp.core.security.rememberBiometricCostVisibility
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import com.pocketdev.advance_erp.data.entity.InventoryCostLayer
import com.pocketdev.advance_erp.core.util.latestLandedCostMinor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import androidx.compose.runtime.collectAsState
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.pocketdev.advance_erp.R
import com.pocketdev.advance_erp.core.designsystem.BarcodeView
import com.pocketdev.advance_erp.core.designsystem.ERPActionButton
import com.pocketdev.advance_erp.core.designsystem.ERPButtonVariant
import com.pocketdev.advance_erp.core.designsystem.ERPDivider
import com.pocketdev.advance_erp.core.designsystem.FullScreenImageDialog
import com.pocketdev.advance_erp.core.designsystem.PrimaryPurple
import com.pocketdev.advance_erp.core.designsystem.QrCodeView
import com.pocketdev.advance_erp.core.designsystem.SecondaryTeal
import com.pocketdev.advance_erp.core.designsystem.StatusError
import com.pocketdev.advance_erp.core.designsystem.StatusSuccess
import com.pocketdev.advance_erp.core.designsystem.TextMuted
import com.pocketdev.advance_erp.core.designsystem.TextPrimary
import com.pocketdev.advance_erp.core.designsystem.TextSecondary
import com.pocketdev.advance_erp.core.designsystem.rememberImageModel
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.theme.ErpTheme
import com.pocketdev.advance_erp.core.theme.FinancialSemanticStatus
import com.pocketdev.advance_erp.core.util.Formatters
import com.pocketdev.advance_erp.core.util.resolveVariantPhotoUris
import com.pocketdev.advance_erp.core.util.QrCodeGenerator
import com.pocketdev.advance_erp.data.dao.ProductWithDetails
import com.pocketdev.advance_erp.data.entity.ProductImage
import com.pocketdev.advance_erp.data.entity.ProductVariant
import com.pocketdev.advance_erp.data.entity.StockBalance

@Composable
fun ProductDetailDialog(
    product: ProductWithDetails,
    variants: List<ProductVariant>,
    productImages: List<ProductImage> = emptyList(),
    variantStockMap: Map<String, Int> = emptyMap(),
    language: AppLanguage,
    currency: CurrencyCode,
    preSelectedVariantId: String? = null,
    canViewCost: Boolean = true,
    onObserveCostLayers: ((String) -> Flow<List<InventoryCostLayer>>)? = null,
    onLoadVariantImages: (suspend (variantId: String) -> List<ProductImage>)? = null,
    onEditProduct: (() -> Unit)? = null,
    onDeleteProduct: ((productId: String) -> Unit)? = null,
    onViewCostHistory: ((productId: String) -> Unit)? = null,
    onPrintLabels: ((product: ProductWithDetails, variants: List<ProductVariant>) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val costFlow = remember(product.id, canViewCost) {
        if (canViewCost) onObserveCostLayers?.invoke(product.id) ?: flowOf(emptyList()) else flowOf(emptyList())
    }
    val costLayers by costFlow.collectAsState(initial = emptyList())
    val baseCost = latestLandedCostMinor(costLayers, product.id) ?: product.purchasePriceMinor

    var sliderInitialIndex by remember(product.id) { mutableStateOf<Int?>(null) }
    var showDeleteConfirmation by rememberSaveable { mutableStateOf(false) }

    // Map of variantId to their primary image
    val variantImagesMap = remember(product.id) { mutableStateMapOf<String, String>() }

    // Selected hero image uri (defaults to primary product photo or first photo)
    val defaultPrimaryUri = productImages.firstOrNull { it.isPrimary }?.imageUri
        ?: productImages.firstOrNull()?.imageUri
        ?: product.primaryImageUri
    var selectedHeroUri by remember(product.id, defaultPrimaryUri) { mutableStateOf(defaultPrimaryUri) }

    // Load variant images on launch
    LaunchedEffect(product.id, variants) {
        variantImagesMap.clear()
        if (onLoadVariantImages != null) {
            variants.forEach { v ->
                val vImages = onLoadVariantImages(v.id)
                val primary = vImages.firstOrNull { it.isPrimary }?.imageUri ?: vImages.firstOrNull()?.imageUri
                if (primary != null) {
                    variantImagesMap[v.id] = primary
                }
            }
        }
    }

    // Build unified slide items for interactive fullscreen slider
    val baseSlides = remember(product, productImages, language, baseCost) {
        if (productImages.isNotEmpty()) {
            productImages.mapIndexed { idx, img ->
                VariantSlideItem(
                    id = "base_${img.id}",
                    imageUri = img.imageUri,
                    isBaseProduct = true,
                    variant = null,
                    title = if (language == AppLanguage.BANGLA) product.nameBn else product.nameEn,
                    subtitle = if (language == AppLanguage.BANGLA) product.nameEn else product.nameBn,
                    sku = product.baseSku,
                    barcode = product.barcode,
                    priceMinor = product.sellingPriceMinor,
                    costMinor = baseCost,
                    stockQuantity = product.totalStock,
                    unit = product.unit
                )
            }
        } else {
            listOf(
                VariantSlideItem(
                    id = "base_primary",
                    imageUri = product.primaryImageUri,
                    isBaseProduct = true,
                    variant = null,
                    title = if (language == AppLanguage.BANGLA) product.nameBn else product.nameEn,
                    subtitle = if (language == AppLanguage.BANGLA) product.nameEn else product.nameBn,
                    sku = product.baseSku,
                    barcode = product.barcode,
                    priceMinor = product.sellingPriceMinor,
                    costMinor = baseCost,
                    stockQuantity = product.totalStock,
                    unit = product.unit
                )
            )
        }
    }

    // Read snapshot entries during composition: async photo loads must refresh the fullscreen slides too.
    val variantPhotoUris = resolveVariantPhotoUris(variants, variantImagesMap)
    val variantSlides = variants.map { v ->
            val vImageUri = variantPhotoUris[v.id]
            val vStock = variantStockMap[v.id] ?: 0
            val effectiveCost = latestLandedCostMinor(costLayers, product.id, v.id)
                ?: if (v.variantCostMinor > 0L) v.variantCostMinor else product.purchasePriceMinor
            val effectivePrice = if (v.variantPriceMinor > 0L) v.variantPriceMinor else product.sellingPriceMinor
            val variantTitle = buildString {
                if (!v.color.isNullOrBlank()) append(v.color)
                if (!v.size.isNullOrBlank()) {
                    if (isNotEmpty()) append(" / ")
                    append(v.size)
                }
                if (isEmpty()) append(v.sku)
            }
            VariantSlideItem(
                id = "var_${v.id}",
                imageUri = vImageUri,
                isBaseProduct = false,
                variant = v,
                title = variantTitle,
                subtitle = "SKU: ${v.sku}",
                sku = v.sku,
                barcode = v.barcode,
                priceMinor = effectivePrice,
                costMinor = effectiveCost,
                stockQuantity = vStock,
                unit = product.unit
            )
        }

    val allSlides = remember(baseSlides, variantSlides) {
        baseSlides + variantSlides
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .widthIn(max = 640.dp)
                .clip(RoundedCornerShape(20.dp)),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                // Header: Title & Close & Edit
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val primaryName = if (language == AppLanguage.BANGLA) product.nameBn else product.nameEn
                    val secondaryName = if (language == AppLanguage.BANGLA) product.nameEn else product.nameBn
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = primaryName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        if (secondaryName.isNotBlank() && !secondaryName.trim().equals(primaryName.trim(), ignoreCase = true)) {
                            Text(
                                text = secondaryName,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onEditProduct != null) {
                            IconButton(onClick = onEditProduct) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit Product",
                                    tint = PrimaryPurple
                                )
                            }
                        }
                        if (onDeleteProduct != null) {
                            IconButton(onClick = { showDeleteConfirmation = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete Product",
                                    tint = StatusError
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Close",
                                tint = TextSecondary
                            )
                        }
                    }
                }

                HorizontalDivider(color = ERPDivider)

                // Scrollable Content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {

                // Hero Image & Photo Gallery
                if (selectedHeroUri != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ERPSurfaceVariant)
                            .clickable { sliderInitialIndex = 0 }
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(rememberImageModel(selectedHeroUri))
                                .crossfade(true)
                                .build(),
                            contentDescription = "Primary Product Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Fullscreen / Zoom hint badge
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.6f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Fullscreen,
                                    contentDescription = "Expand Fullscreen",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (language == AppLanguage.BANGLA) "বড় করুন" else "Zoom",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Thumbnail Gallery Strip (Base Product Photos)
                    if (productImages.size > 1) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(productImages, key = { _, img -> img.id }) { imgIndex, img ->
                                val isSelected = img.imageUri == selectedHeroUri
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) PrimaryPurple else ERPDivider,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            selectedHeroUri = img.imageUri
                                        }
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(rememberImageModel(img.imageUri))
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = "Gallery Thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Compact placeholder when product has no images
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ERPSurfaceVariant)
                            .border(1.dp, ERPDivider, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = if (language == AppLanguage.BANGLA) "কোনো ছবি যোগ করা হয়নি" else "No photos added",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }

                // Side-by-Side Variant Photos Gallery (পাশাপাশি ভ্যারিয়েন্ট ফটো গ্যালারি)
                if (variants.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Collections,
                                contentDescription = null,
                                tint = PrimaryPurple,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (language == AppLanguage.BANGLA) "ভ্যারিয়েন্ট ফটো গ্যালারি (পাশাপাশি)" else "Variant Gallery (Side-by-Side)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = if (language == AppLanguage.BANGLA) "বড় করতে ট্যাপ করুন" else "Tap to enlarge",
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryPurple,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(variants, key = { _, v -> v.id }) { index, v ->
                            val vImageUri = variantPhotoUris[v.id]
                            val vStock = variantStockMap[v.id] ?: 0
                            val effectivePrice = if (v.variantPriceMinor > 0L) v.variantPriceMinor else product.sellingPriceMinor
                            val isPreselected = v.id == preSelectedVariantId
                            val slideIndex = baseSlides.size + index

                            Box(
                                modifier = Modifier
                                    .width(135.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isPreselected) SecondaryTeal.copy(alpha = 0.08f) else ERPSurfaceVariant)
                                    .border(
                                        width = if (isPreselected) 2.dp else 1.dp,
                                        color = if (isPreselected) SecondaryTeal else ERPDivider,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { sliderInitialIndex = slideIndex }
                                    .padding(8.dp)
                            ) {
                                Column {
                                    // Variant Image Thumbnail
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(95.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                    ) {
                                        if (vImageUri != null) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(rememberImageModel(vImageUri))
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = v.sku,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Outlined.Image,
                                                contentDescription = null,
                                                tint = TextMuted,
                                                modifier = Modifier.align(Alignment.Center).size(24.dp)
                                            )
                                        }

                                        // Mini zoom icon in thumbnail
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.5f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(20.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Fullscreen,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.padding(2.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    // Variant Color/Size Tag
                                    val attrText = buildString {
                                        if (!v.color.isNullOrBlank()) append(v.color)
                                        if (!v.size.isNullOrBlank()) {
                                            if (isNotEmpty()) append(" / ")
                                            append(v.size)
                                        }
                                        if (isEmpty()) append(v.sku)
                                    }
                                    Text(
                                        text = attrText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    // Price
                                    Text(
                                        text = Formatters.formatMoney(effectivePrice, currency, language),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryPurple
                                    )

                                    Spacer(modifier = Modifier.height(4.dp))

                                    // Stock badge
                                    val variantSemantic = ErpTheme.semantic
                                    val vStatus = when {
                                        vStock <= 0 -> FinancialSemanticStatus.OVERDUE
                                        vStock <= 5 -> FinancialSemanticStatus.LOW_STOCK
                                        else -> FinancialSemanticStatus.FULLY_PAID
                                    }
                                    val vPair = variantSemantic.pairFor(vStatus)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(vPair.background)
                                            .border(0.8.dp, vPair.border, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "${Formatters.formatNumber(vStock.toLong(), language)} ${product.unit}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = vPair.foreground
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Badges: Category & Base SKU
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(PrimaryPurple.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (language == AppLanguage.BANGLA) product.categoryNameBn else product.categoryNameEn,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryPurple
                        )
                    }

                    Box(
                        modifier = Modifier
                            .background(SecondaryTeal.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "SKU: ${product.baseSku}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = SecondaryTeal
                        )
                    }
                }

                if (!product.description.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ERPSurfaceVariant)
                            .border(1.dp, ERPDivider, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = product.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Financial Overview: Purchase Price & Selling Price
                val effectivePurchaseDisplay = if (variants.isNotEmpty()) {
                    val costs = variants.map { latestLandedCostMinor(costLayers, product.id, it.id)
                        ?: if (it.variantCostMinor > 0L) it.variantCostMinor else product.purchasePriceMinor }
                    val minC = costs.minOrNull() ?: product.purchasePriceMinor
                    val maxC = costs.maxOrNull() ?: product.purchasePriceMinor
                    if (minC == maxC) Formatters.formatMoney(minC, CurrencyCode.BDT, language)
                    else "${Formatters.formatMoney(minC, CurrencyCode.BDT, language)} – ${Formatters.formatMoney(maxC, CurrencyCode.BDT, language)}"
                } else {
                    Formatters.formatMoney(baseCost, CurrencyCode.BDT, language)
                }

                val effectiveSellingDisplay = if (variants.isNotEmpty()) {
                    val prices = variants.map { if (it.variantPriceMinor > 0L) it.variantPriceMinor else product.sellingPriceMinor }
                    val minP = prices.minOrNull() ?: product.sellingPriceMinor
                    val maxP = prices.maxOrNull() ?: product.sellingPriceMinor
                    if (minP == maxP) Formatters.formatMoney(minP, currency, language)
                    else "${Formatters.formatMoney(minP, currency, language)} – ${Formatters.formatMoney(maxP, currency, language)}"
                } else {
                    Formatters.formatMoney(product.sellingPriceMinor, currency, language)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (canViewCost) DetailCard(
                        title = if (language == AppLanguage.BANGLA) "ক্রয় / ল্যান্ডেড খরচ" else "Buy / Landed cost",
                        value = effectivePurchaseDisplay,
                        color = SecondaryTeal,
                        revealable = true,
                        isBangla = language == AppLanguage.BANGLA,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("product_detail_buy_card")
                    )
                    DetailCard(
                        title = if (language == AppLanguage.BANGLA) "বিক্রয় মূল্য" else stringResource(R.string.selling_price),
                        value = effectiveSellingDisplay,
                        color = PrimaryPurple,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("product_detail_sell_card")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Stock Status
                val isLowStock = product.totalStock <= product.minStockAlert
                val semantic = ErpTheme.semantic
                val stockStatus = when {
                    product.totalStock == 0 -> FinancialSemanticStatus.OVERDUE
                    isLowStock -> FinancialSemanticStatus.LOW_STOCK
                    else -> FinancialSemanticStatus.FULLY_PAID
                }
                val stockPair = semantic.pairFor(stockStatus)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(stockPair.background, RoundedCornerShape(12.dp))
                        .border(1.dp, stockPair.border, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = semantic.iconFor(stockStatus),
                            contentDescription = null,
                            tint = stockPair.foreground,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (language == AppLanguage.BANGLA) "বর্তমান স্টক" else stringResource(R.string.in_stock),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "${Formatters.formatNumber(product.totalStock.toLong(), language)} ${product.unit}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = stockPair.foreground
                            )
                        }
                    }

                    if (isLowStock) {
                        Text(
                            text = if (language == AppLanguage.BANGLA) "স্বল্প মজুদের পণ্য" else stringResource(R.string.low_stock_warning),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = stockPair.foreground
                        )
                    }
                }

                if (onViewCostHistory != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(PrimaryPurple.copy(alpha = 0.08f))
                            .border(1.dp, PrimaryPurple.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                            .clickable { onViewCostHistory(product.id) }
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Layers,
                                    contentDescription = null,
                                    tint = PrimaryPurple,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (language == AppLanguage.BANGLA) "মজুদ ব্যয় ইতিহাস ও ফিফো লেয়ার" else "Cost History & FIFO Layers",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = if (language == AppLanguage.BANGLA) "ব্যাচ ল্যান্ডেড খরচ, অবশিষ্ট লেয়ার ও সমন্বয় দেখুন" else "View batch landed costs, remaining layers & adjustments",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                tint = PrimaryPurple,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Barcode Section (Collapsible, minimized by default)
                val barcodeValue = product.barcode?.ifBlank { null } ?: product.baseSku
                BarcodeView(
                    code = barcodeValue,
                    collapsible = true,
                    title = if (language == AppLanguage.BANGLA) "বারকোড" else stringResource(R.string.barcode),
                    initiallyExpanded = false,
                    modifier = Modifier.testTag("product_detail_barcode_view")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // QR Code Section (Collapsible, minimized by default)
                val qrPayload = product.qrCode?.ifBlank { null }
                    ?: QrCodeGenerator.createProductQrPayload(product.id, product.baseSku)
                QrCodeView(
                    payload = qrPayload,
                    qrSizeDp = 150,
                    collapsible = true,
                    title = if (language == AppLanguage.BANGLA) "কিউআর কোড (QR Code)" else "QR Code",
                    initiallyExpanded = false,
                    modifier = Modifier.testTag("product_detail_qr_view")
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Variants Section
                Text(
                    text = "${if (language == AppLanguage.BANGLA) "ভ্যারিয়েন্টসমূহ" else stringResource(R.string.variants)} (${variants.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (variants.isEmpty()) {
                    Text(
                        text = if (language == AppLanguage.BANGLA) "কোনো ভ্যারিয়েন্ট নেই" else stringResource(R.string.no_variants),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    variants.forEachIndexed { vIndex, v ->
                        val isPreselected = v.id == preSelectedVariantId
                        val vImageUri = variantPhotoUris[v.id]
                        val slideIndex = baseSlides.size + vIndex

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isPreselected) SecondaryTeal.copy(alpha = 0.08f) else ERPSurfaceVariant)
                                .border(
                                    width = if (isPreselected) 2.dp else 1.dp,
                                    color = if (isPreselected) SecondaryTeal else ERPDivider,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { sliderInitialIndex = slideIndex }
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Variant photo (own or another size of the same color).
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .clickable {
                                            sliderInitialIndex = slideIndex
                                        }
                                ) {
                                    if (vImageUri != null) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(rememberImageModel(vImageUri))
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = "Variant Photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Image,
                                            contentDescription = null,
                                            tint = TextMuted,
                                            modifier = Modifier.align(Alignment.Center).size(20.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = v.sku,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (variantStockMap[v.id] != null) {
                                            val stock = variantStockMap[v.id]!!
                                            val rowSemantic = ErpTheme.semantic
                                            val rowStatus = when {
                                                stock <= 0 -> FinancialSemanticStatus.OVERDUE
                                                stock <= 5 -> FinancialSemanticStatus.LOW_STOCK
                                                else -> FinancialSemanticStatus.FULLY_PAID
                                            }
                                            val rowPair = rowSemantic.pairFor(rowStatus)
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(rowPair.background)
                                                    .border(0.8.dp, rowPair.border, RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "$stock ${product.unit}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = rowPair.foreground,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Color: ${v.color ?: "-"} • Size: ${v.size ?: "-"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!v.barcode.isNullOrBlank()) {
                                        Text(
                                            text = "Barcode: ${v.barcode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Column(
                                    horizontalAlignment = Alignment.End
                                ) {
                                    val variantCostVisibility = rememberBiometricCostVisibility(listOf(product.id, v.id), canViewCost, language == AppLanguage.BANGLA)
                                    val variantCostVisible = variantCostVisibility.isVisible
                                    val effectiveCost = latestLandedCostMinor(costLayers, product.id, v.id)
                                        ?: if (v.variantCostMinor > 0L) v.variantCostMinor else product.purchasePriceMinor
                                    if (canViewCost) Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (variantCostVisible) Formatters.formatMoney(effectiveCost, CurrencyCode.BDT, language) else "••••",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SecondaryTeal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        IconButton(onClick = variantCostVisibility.toggle, modifier = Modifier.size(48.dp)) {
                                            Icon(if (variantCostVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                contentDescription = if (language == AppLanguage.BANGLA) {
                                                    if (variantCostVisible) "ক্রয় মূল্য লুকান" else "ক্রয় মূল্য দেখুন"
                                                } else if (variantCostVisible) "Hide buy cost" else "Show buy cost", tint = SecondaryTeal)
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (language == AppLanguage.BANGLA) "বিক্রয়: ${Formatters.formatMoney(v.variantPriceMinor, currency, language)}" else "Sell: ${Formatters.formatMoney(v.variantPriceMinor, currency, language)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryPurple,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Icon(
                                            imageVector = Icons.Outlined.ChevronRight,
                                            contentDescription = "Details",
                                            tint = TextMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = ERPDivider)

            // Fixed Bottom Action Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ERPActionButton(
                    text = if (language == AppLanguage.BANGLA) "বন্ধ করুন" else stringResource(R.string.close),
                    onClick = onDismiss,
                    variant = ERPButtonVariant.OUTLINED,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(if (onPrintLabels != null) 0.38f else 1f)
                        .testTag("product_detail_close_button")
                )

                if (onPrintLabels != null) {
                    ERPActionButton(
                        text = if (language == AppLanguage.BANGLA) "বারকোড ও স্টিকার প্রিন্ট" else "Print Barcode & Labels",
                        onClick = { onPrintLabels(product, variants) },
                        variant = ERPButtonVariant.PRIMARY,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(0.62f)
                            .testTag("product_detail_print_button")
                    )
                }
            }
            }
        }
    }

    // Delete confirmation dialog
    if (showDeleteConfirmation && onDeleteProduct != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = {
                Text(
                    text = if (language == AppLanguage.BANGLA) "পণ্য মুছে ফেলতে চান?" else "Delete Product?",
                    fontWeight = FontWeight.Bold,
                    color = StatusError
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${product.nameEn} (SKU: ${product.baseSku})",
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    if (product.totalStock > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(StatusErrorContainer)
                                .border(1.dp, StatusError.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = if (language == AppLanguage.BANGLA)
                                    "⚠️ সতর্কতা: এই পণ্যের বর্তমানে ${product.totalStock} ${product.unit} মজুদ রয়েছে। পণ্যটি মুছে ফেললে তা সক্রিয় ক্যাটালগ থেকে বাদ দেওয়া হবে।"
                                else
                                    "⚠️ Warning: This product currently has ${product.totalStock} ${product.unit} in stock. Deleting it will remove it from active catalog.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusError
                            )
                        }
                    } else {
                        Text(
                            text = if (language == AppLanguage.BANGLA)
                                "পণ্যটি সক্রিয় ক্যাটালগ ও বিক্রয় তালিকা থেকে মুছে ফেলা হবে। আপনি কি নিশ্চিত?"
                            else
                                "This product will be removed from your active catalog. Are you sure?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDeleteProduct(product.id)
                    }
                ) {
                    Text(
                        text = if (language == AppLanguage.BANGLA) "হ্যাঁ, মুছে ফেলুন" else "Yes, Delete",
                        color = StatusError,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text(
                        text = if (language == AppLanguage.BANGLA) "বাতিল" else "Cancel",
                        color = TextSecondary
                    )
                }
            }
        )
    }

    // Full screen interactive variant photo slider dialog
    if (sliderInitialIndex != null) {
        VariantPhotoSliderDialog(
            slides = allSlides,
            initialIndex = sliderInitialIndex!!,
            canViewCost = canViewCost,
            currency = currency,
            language = language,
            onDismiss = { sliderInitialIndex = null }
        )
    }
}

@Composable
private fun DetailCard(
    title: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
    revealable: Boolean = false,
    isBangla: Boolean = false
) {
    val costVisibility = rememberBiometricCostVisibility(value, revealable, isBangla)
    val revealed = costVisibility.isVisible
    Column(
        modifier = modifier
            .background(color.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 28.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (revealable) {
                IconButton(
                    onClick = costVisibility.toggle,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = if (revealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (isBangla) {
                            if (revealed) "ক্রয় মূল্য লুকান" else "ক্রয় মূল্য দেখুন"
                        } else if (revealed) "Hide buy cost" else "Show buy cost",
                        tint = color,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (!revealable || revealed) value else "••••",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}
