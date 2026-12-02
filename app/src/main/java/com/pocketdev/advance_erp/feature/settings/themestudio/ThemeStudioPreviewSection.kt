package com.pocketdev.advance_erp.feature.settings.themestudio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketdev.advance_erp.core.designsystem.AdvanceErpTheme
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.DocumentThemePalette
import com.pocketdev.advance_erp.core.theme.ErpTheme
import com.pocketdev.advance_erp.core.theme.FinancialSemanticStatus
import com.pocketdev.advance_erp.core.theme.LightSemanticColors
import com.pocketdev.advance_erp.core.theme.SemanticStatusChip
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.theme.ThemePreviewTab

/**
 * Interactive multi-layout Live Preview rendered inside an isolated [AdvanceErpTheme]
 * so the user sees exact Light/Dark palette and gentle semantic behaviour before applying.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeStudioPreviewSection(
    previewPreset: ThemePreset,
    previewMode: AppearanceMode,
    activeTab: ThemePreviewTab,
    isBangla: Boolean,
    onSelectTab: (ThemePreviewTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val outerColors = MaterialTheme.colorScheme
    val outerDesign = ErpTheme.design
    val previewDark = when (previewMode) {
        AppearanceMode.DARK -> true
        AppearanceMode.LIGHT -> false
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(outerDesign.space12)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(outerDesign.space8),
            verticalArrangement = Arrangement.spacedBy(outerDesign.space8)
        ) {
            ThemePreviewTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val chipShape = RoundedCornerShape(outerDesign.buttonCornerRadius)
                Surface(
                    modifier = Modifier
                        .defaultMinSize(minHeight = outerDesign.minTouchTarget)
                        .clip(chipShape)
                        .clickable { onSelectTab(tab) }
                        .testTag("studio_preview_tab_${tab.name.lowercase()}"),
                    shape = chipShape,
                    color = if (selected) outerColors.primary else outerColors.surface,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) outerColors.primary else outerColors.outline
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isBangla) tab.titleBn else tab.titleEn,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) outerColors.onPrimary else outerColors.onSurface
                        )
                    }
                }
            }
        }

        // Isolated live theme container previewing the candidate preset & appearance mode
        AdvanceErpTheme(
            darkTheme = previewDark,
            themePreset = previewPreset
        ) {
            val previewColors = MaterialTheme.colorScheme
            val previewDesign = ErpTheme.design

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_live_preview_surface"),
                shape = RoundedCornerShape(previewDesign.heroCardRadius),
                color = previewColors.background,
                border = BorderStroke(1.dp, previewColors.outlineVariant),
                shadowElevation = previewDesign.cardElevationDefault
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(previewDesign.space16),
                    verticalArrangement = Arrangement.spacedBy(previewDesign.space12)
                ) {
                    PreviewMiniTopHeader(
                        presetName = previewPreset.displayName(isBangla),
                        modeLabel = if (isBangla) previewMode.labelBn else previewMode.labelEn,
                        isDark = previewDark
                    )

                    when (activeTab) {
                        ThemePreviewTab.DASHBOARD -> DashboardPreviewSample(isBangla = isBangla)
                        ThemePreviewTab.PURCHASE -> PurchasePreviewSample(isBangla = isBangla)
                        ThemePreviewTab.INVENTORY -> InventoryPreviewSample(isBangla = isBangla)
                        ThemePreviewTab.SALES -> SalesPreviewSample(isBangla = isBangla)
                        ThemePreviewTab.MORE -> MorePreviewSample(isBangla = isBangla)
                    }

                    PreviewMiniBottomNav(activeTab = activeTab, isBangla = isBangla)
                }
            }
        }

        StudioDocumentThemePreviewCard(
            previewPreset = previewPreset,
            isBangla = isBangla
        )
    }
}

@Composable
private fun StudioDocumentThemePreviewCard(
    previewPreset: ThemePreset,
    isBangla: Boolean
) {
    val docColors = DocumentThemePalette.forPreset(previewPreset)
    val outerDesign = ErpTheme.design
    val outerColors = MaterialTheme.colorScheme
    val paidPair = LightSemanticColors.fullyPaid

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_document_preview_card"),
        shape = RoundedCornerShape(outerDesign.cardCornerRadius),
        color = Color(docColors.cardOuterBackdrop),
        border = BorderStroke(1.dp, Color(docColors.sectionBoxBorder))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(outerDesign.space12),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBangla) "ডকুমেন্ট ও ইনভয়েস প্রিভিউ (Print-Safe)" else "Document & Invoice Preview (Print-Safe)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(docColors.brandDeep)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(docColors.sectionBoxAltBg),
                    border = BorderStroke(1.dp, Color(docColors.sectionBoxBorder))
                ) {
                    Text(
                        text = if (isBangla) "PDF ও ছবি" else "PDF & Card",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(docColors.brandPrimary),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // White A4 Paper Sheet Preview
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(docColors.pageWhite),
                border = BorderStroke(1.dp, Color(docColors.sectionBoxBorder)),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(docColors.brandDeep),
                                        Color(docColors.brandPrimary),
                                        Color(docColors.brandBright)
                                    )
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ADVANCE ERP",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(docColors.textOnBrand)
                                )
                                Text(
                                    text = previewPreset.displayName(isBangla),
                                    fontSize = 10.sp,
                                    color = Color(docColors.accentBright)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(docColors.accentPrimary)
                            ) {
                                Text(
                                    text = if (isBangla) "বিক্রয় ইনভয়েস" else "SALES INVOICE",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(docColors.textOnBrand),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color(docColors.accentPrimary))
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(docColors.sectionBoxBg))
                                .border(1.dp, Color(docColors.sectionBoxBorder), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBangla) "রহিম ট্রেডার্স" else "Rahim Traders",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(docColors.textPrimary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "INV-2026-0042 • 01711-000000",
                                    fontSize = 10.sp,
                                    color = Color(docColors.textSecondary)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = paidPair.background,
                                border = BorderStroke(0.8.dp, paidPair.border)
                            ) {
                                Text(
                                    text = if (isBangla) "পরিশোধিত" else "PAID",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = paidPair.foreground,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, Color(docColors.sectionBoxBorder), RoundedCornerShape(8.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color(docColors.tableHeaderStart),
                                                Color(docColors.tableHeaderEnd)
                                            )
                                        )
                                    )
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isBangla) "পণ্যের বিবরণ" else "Item Description",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(docColors.textOnBrand)
                                )
                                Text(
                                    text = if (isBangla) "মোট (৳)" else "Total (৳)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(docColors.textOnBrand)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(docColors.tableRowAltBg))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isBangla) "প্রিমিয়াম আইটেম x ১০ পিস" else "Sample Item x 10 pcs",
                                    fontSize = 10.sp,
                                    color = Color(docColors.textPrimary)
                                )
                                Text(
                                    text = if (isBangla) "৳ ১২,৫০০.০০" else "৳ 12,500.00",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(docColors.brandDeep)
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = if (isBangla) {
                    "সাদা প্রিন্ট-সেফ কাগজে ইনভয়েস, রসিদ, চালান, লেজার ও রিপোর্ট এই থিমে তৈরি হবে।"
                } else {
                    "Invoices, receipts, challans, ledgers, and reports render on crisp white paper in this theme."
                },
                style = MaterialTheme.typography.labelSmall,
                color = outerColors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PreviewMiniTopHeader(
    presetName: String,
    modeLabel: String,
    isDark: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val design = ErpTheme.design
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(design.searchFieldRadius))
            .background(colors.surface)
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(design.searchFieldRadius))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "ADVANCE ERP",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.primary
            )
            Text(
                text = presetName,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = colors.primaryContainer
        ) {
            Text(
                text = if (isDark) "$modeLabel • Dark" else modeLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun DashboardPreviewSample(isBangla: Boolean) {
    val palette = ErpTheme.palette
    val colors = MaterialTheme.colorScheme
    val design = ErpTheme.design

    Column(verticalArrangement = Arrangement.spacedBy(design.space12)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(design.heroCardRadius))
                .background(Brush.horizontalGradient(palette.brandGradientColors))
                .padding(design.space16)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isBangla) "ব্যবসায়িক সারাংশ" else "Business Overview",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.onBrandGradient
                )
                Text(
                    text = if (isBangla) "লাইভ ড্যাশবোর্ড প্রিভিউ" else "Representative live layout",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onBrandGradientMuted
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(design.space8)
        ) {
            PreviewMetricCard(
                title = if (isBangla) "মোট বিক্রয়" else "Total Sales",
                value = if (isBangla) "৳ ৬৪,৩২০" else "৳ 64,320",
                status = FinancialSemanticStatus.FULLY_PAID,
                isBangla = isBangla,
                modifier = Modifier.weight(1f)
            )
            PreviewMetricCard(
                title = if (isBangla) "মোট বকেয়া" else "Receivable",
                value = if (isBangla) "৳ ৩৫,০৮০" else "৳ 35,080",
                status = FinancialSemanticStatus.OUTSTANDING,
                isBangla = isBangla,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PreviewMetricCard(
    title: String,
    value: String,
    status: FinancialSemanticStatus,
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val design = ErpTheme.design
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(design.cardCornerRadius),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(design.space12),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                maxLines = 1
            )
            SemanticStatusChip(
                status = status,
                isBangla = isBangla
            )
        }
    }
}

@Composable
private fun PurchasePreviewSample(isBangla: Boolean) {
    val colors = MaterialTheme.colorScheme
    val design = ErpTheme.design

    Column(verticalArrangement = Arrangement.spacedBy(design.space8)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(design.buttonCornerRadius),
            color = colors.primary
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isBangla) "নতুন ক্রয় আদেশ (PO)" else "New Purchase Order",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onPrimary
                )
            }
        }

        PreviewRowItem(
            title = "PO-2026-003",
            subtitle = if (isBangla) "সরবরাহকারী অর্ডার • CNY 5,082" else "Supplier Order • CNY 5,082",
            status = FinancialSemanticStatus.PARTIALLY_PAID,
            isBangla = isBangla
        )
        PreviewRowItem(
            title = "PO-2026-004",
            subtitle = if (isBangla) "চায়না শিপমেন্ট • অপেক্ষমাণ" else "Import Shipment • Pending",
            status = FinancialSemanticStatus.OUTSTANDING,
            isBangla = isBangla
        )
    }
}

@Composable
private fun InventoryPreviewSample(isBangla: Boolean) {
    val colors = MaterialTheme.colorScheme
    val palette = ErpTheme.palette
    val design = ErpTheme.design

    Column(verticalArrangement = Arrangement.spacedBy(design.space8)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(design.searchFieldRadius))
                .background(colors.surface)
                .border(1.dp, colors.outline, RoundedCornerShape(design.searchFieldRadius))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isBangla) "পণ্য বা SKU খুঁজুন..." else "Search product, SKU...",
                style = MaterialTheme.typography.bodySmall,
                color = palette.disabledText
            )
        }

        PreviewRowItem(
            title = "4D Cloud Insole",
            subtitle = if (isBangla) "মজুদ: ২৬০ ডজন" else "Stock: 260 Dozen",
            status = FinancialSemanticStatus.FULLY_PAID,
            statusLabelOverride = if (isBangla) "পর্যাপ্ত মজুদ" else "In Stock",
            isBangla = isBangla
        )
        PreviewRowItem(
            title = "EVA Height Pad",
            subtitle = if (isBangla) "মজুদ: ৪ জোড়া" else "Stock: 4 Pair",
            status = FinancialSemanticStatus.LOW_STOCK,
            isBangla = isBangla
        )
    }
}

@Composable
private fun SalesPreviewSample(isBangla: Boolean) {
    val colors = MaterialTheme.colorScheme
    val design = ErpTheme.design

    Column(verticalArrangement = Arrangement.spacedBy(design.space8)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PreviewRowItem(
                title = "INV-2026-0005",
                subtitle = if (isBangla) "মোট বিল: ৳ ৫,৫২০" else "Total: ৳ 5,520",
                status = FinancialSemanticStatus.OVERDUE,
                isBangla = isBangla,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(design.space8))
            Surface(
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                color = colors.primary,
                shadowElevation = design.floatingElevationMin
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = colors.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        PreviewRowItem(
            title = "INV-2026-0006",
            subtitle = if (isBangla) "অগ্রিম জমা: ৳ ৫,০০০" else "Credit Balance: ৳ 5,000",
            status = FinancialSemanticStatus.ADVANCE_CREDIT,
            isBangla = isBangla
        )
    }
}

@Composable
private fun MorePreviewSample(isBangla: Boolean) {
    val colors = MaterialTheme.colorScheme
    val palette = ErpTheme.palette
    val design = ErpTheme.design

    Column(verticalArrangement = Arrangement.spacedBy(design.space8)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(design.cardCornerRadius))
                .background(Brush.horizontalGradient(palette.brandGradientColors))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = if (isBangla) "সব মডিউল ও টুলস" else "All Modules & Tools",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.onBrandGradient
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(design.space8)
        ) {
            PreviewModuleTile(
                label = if (isBangla) "পণ্যসমূহ" else "Products",
                icon = Icons.Outlined.Category,
                modifier = Modifier.weight(1f)
            )
            PreviewModuleTile(
                label = if (isBangla) "আমদানি" else "Imports",
                icon = Icons.Outlined.Public,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(design.space8)
        ) {
            PreviewModuleTile(
                label = if (isBangla) "হিসাব" else "Accounts",
                icon = Icons.Outlined.AccountBalance,
                modifier = Modifier.weight(1f)
            )
            PreviewModuleTile(
                label = if (isBangla) "সেটিংস" else "Settings",
                icon = Icons.Outlined.Settings,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PreviewModuleTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val design = ErpTheme.design
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(design.cardCornerRadius),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PreviewRowItem(
    title: String,
    subtitle: String,
    status: FinancialSemanticStatus,
    isBangla: Boolean,
    modifier: Modifier = Modifier,
    statusLabelOverride: String? = null
) {
    val colors = MaterialTheme.colorScheme
    val design = ErpTheme.design
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(design.cardCornerRadius),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            SemanticStatusChip(
                status = status,
                label = statusLabelOverride,
                isBangla = isBangla
            )
        }
    }
}

@Composable
private fun PreviewMiniBottomNav(
    activeTab: ThemePreviewTab,
    isBangla: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val palette = ErpTheme.palette
    val design = ErpTheme.design

    val items = listOf(
        Triple(ThemePreviewTab.DASHBOARD, Icons.Outlined.Home, if (isBangla) "হোম" else "Home"),
        Triple(ThemePreviewTab.PURCHASE, Icons.Outlined.ShoppingCart, if (isBangla) "ক্রয়" else "Buy"),
        Triple(ThemePreviewTab.INVENTORY, Icons.Outlined.Inventory2, if (isBangla) "স্টক" else "Stock"),
        Triple(ThemePreviewTab.SALES, Icons.Outlined.PointOfSale, if (isBangla) "বিক্রয়" else "Sell"),
        Triple(ThemePreviewTab.MORE, Icons.Outlined.MoreHoriz, if (isBangla) "আরও" else "More")
    )

    Column {
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(design.bottomNavRadius),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                items.forEach { (tab, icon, label) ->
                    val selected = tab == activeTab
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) palette.primary else colors.surface
                                )
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) palette.onPrimary else colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) colors.primary else colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
