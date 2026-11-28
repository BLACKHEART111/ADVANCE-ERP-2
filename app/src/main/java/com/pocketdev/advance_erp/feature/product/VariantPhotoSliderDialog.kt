package com.pocketdev.advance_erp.feature.product

import com.pocketdev.advance_erp.core.designsystem.TextPrimary
import com.pocketdev.advance_erp.core.theme.DarkSemanticColors
import com.pocketdev.advance_erp.core.theme.ErpTheme
import com.pocketdev.advance_erp.core.theme.SharedThemeTokens
import com.pocketdev.advance_erp.core.security.rememberBiometricCostVisibility
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.pocketdev.advance_erp.core.designsystem.PrimaryPurple
import com.pocketdev.advance_erp.core.designsystem.SecondaryTeal
import com.pocketdev.advance_erp.core.designsystem.StatusError
import com.pocketdev.advance_erp.core.designsystem.StatusSuccess
import com.pocketdev.advance_erp.core.designsystem.rememberImageModel
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.util.Formatters
import com.pocketdev.advance_erp.data.entity.ProductVariant
import kotlinx.coroutines.launch

/**
 * Slide item containing photo and metadata for base product or a specific variant.
 */
data class VariantSlideItem(
    val id: String,
    val imageUri: String?,
    val isBaseProduct: Boolean = false,
    val variant: ProductVariant? = null,
    val title: String,
    val subtitle: String,
    val sku: String,
    val barcode: String? = null,
    val priceMinor: Long,
    val costMinor: Long,
    val stockQuantity: Int,
    val unit: String = "pcs"
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VariantPhotoSliderDialog(
    slides: List<VariantSlideItem>,
    initialIndex: Int = 0,
    currency: CurrencyCode,
    language: AppLanguage,
    canViewCost: Boolean = true,
    onDismiss: () -> Unit
) {
    if (slides.isEmpty()) {
        onDismiss()
        return
    }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val safeInitial = initialIndex.coerceIn(0, slides.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { slides.size })
    val thumbnailListState = rememberLazyListState()

    // Auto-scroll thumbnail bar when slide page changes
    LaunchedEffect(pagerState.currentPage) {
        thumbnailListState.animateScrollToItem(pagerState.currentPage)
    }

    val currentSlide = slides.getOrNull(pagerState.currentPage) ?: slides[0]
    val costVisibility = rememberBiometricCostVisibility(currentSlide.id, canViewCost, language == AppLanguage.BANGLA)
    val costVisible = costVisibility.isVisible

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(TextPrimary) // Rich deep dark navy/slate
                .safeDrawingPadding()
        ) {
            // Top Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Badge (Base Product / Variant)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (currentSlide.isBaseProduct) PrimaryPurple else SecondaryTeal
                    ) {
                        Text(
                            text = if (currentSlide.isBaseProduct) {
                                if (language == AppLanguage.BANGLA) "বেস পণ্য" else "Base Product"
                            } else {
                                if (language == AppLanguage.BANGLA) "ভ্যারিয়েন্ট" else "Variant"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    // Slide indicator (e.g., 2 / 5)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = "${Formatters.formatNumber((pagerState.currentPage + 1).toLong(), language)} / ${Formatters.formatNumber(slides.size.toLong(), language)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Close Button
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.2f), CircleShape)
                        .size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Main Photo Horizontal Pager with Left/Right Arrows
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                HorizontalPager(
                    state = pagerState,
                    key = { page -> slides[page].id },
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val slide = slides[page]
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!slide.imageUri.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(rememberImageModel(slide.imageUri))
                                    .crossfade(true)
                                    .build(),
                                contentDescription = slide.title,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Image,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(64.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (language == AppLanguage.BANGLA) "কোনো ছবি যুক্ত করা হয়নি" else "No image available",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }

                if (pagerState.currentPage > 0) {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 12.dp)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                            .size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Previous Photo",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                if (pagerState.currentPage < slides.lastIndex) {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 12.dp)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                            .size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Next Photo",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Bottom Information Card & Thumbnail Strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                TextPrimary.copy(alpha = 0.85f),
                                TextPrimary
                            )
                        )
                    )
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp)
            ) {
                // Info Card with Live Price & Stock
                val sliderPalette = ErpTheme.palette
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = sliderPalette.preset.dark.surface.copy(alpha = 0.95f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SharedThemeTokens.DarkOutline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp)
                    ) {
                        // Title & SKU Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentSlide.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SharedThemeTokens.DarkPrimaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "SKU: ${currentSlide.sku}${if (!currentSlide.barcode.isNullOrBlank()) " • Barcode: ${currentSlide.barcode}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SharedThemeTokens.DarkSecondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Stock Quantity Badge
                            val stock = currentSlide.stockQuantity
                            val stockPair = when {
                                stock <= 0 -> DarkSemanticColors.overdue
                                stock <= 5 -> DarkSemanticColors.lowStock
                                else -> DarkSemanticColors.fullyPaid
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = stockPair.background,
                                border = androidx.compose.foundation.BorderStroke(1.dp, stockPair.border),
                                modifier = Modifier.padding(start = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Inventory2,
                                        contentDescription = null,
                                        tint = stockPair.foreground,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${Formatters.formatNumber(stock.toLong(), language)} ${currentSlide.unit}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = stockPair.foreground
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Price Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Selling Price
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (language == AppLanguage.BANGLA) "বিক্রয় মূল্য" else "Selling Price",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SharedThemeTokens.DarkSecondaryText
                                )
                                Text(
                                    text = Formatters.formatMoney(currentSlide.priceMinor, currency, language),
                                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DarkSemanticColors.advanceCredit.foreground
                                )
                            }

                            // Cost / Purchase Price
                            if (canViewCost) Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (language == AppLanguage.BANGLA) "ক্রয় / ল্যান্ডেড" else "Buy / Landed",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SharedThemeTokens.DarkSecondaryText,
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.End
                                    )
                                    IconButton(onClick = costVisibility.toggle, modifier = Modifier.size(48.dp)) {
                                        Icon(if (costVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = if (language == AppLanguage.BANGLA) {
                                                if (costVisible) "ক্রয় মূল্য লুকান" else "ক্রয় মূল্য দেখুন"
                                            } else if (costVisible) "Hide buy cost" else "Show buy cost",
                                            tint = DarkSemanticColors.fullyPaid.foreground)
                                    }
                                }
                                Text(
                                    text = if (costVisible) Formatters.formatMoney(currentSlide.costMinor, CurrencyCode.BDT, language) else "••••",
                                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkSemanticColors.fullyPaid.foreground
                                )
                            }

                        }
                    }
                }

                // Thumbnail Strip (if more than 1 slide)
                if (slides.size > 1) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        state = thumbnailListState,
                        contentPadding = PaddingValues(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(slides) { index, slide ->
                            val isSelected = index == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(TextPrimary)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) sliderPalette.preset.dark.accent else Color.White.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(index)
                                        }
                                    }
                            ) {
                                if (!slide.imageUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(rememberImageModel(slide.imageUri))
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = slide.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Image,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.4f),
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
