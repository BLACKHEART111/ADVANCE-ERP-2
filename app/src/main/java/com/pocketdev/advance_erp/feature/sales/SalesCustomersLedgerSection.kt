@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.pocketdev.advance_erp.feature.sales

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.pocketdev.advance_erp.R
import com.pocketdev.advance_erp.core.designsystem.AdvanceErpLogo
import com.pocketdev.advance_erp.core.designsystem.AutoShrinkSingleLineText
import com.pocketdev.advance_erp.core.designsystem.BrandConfig
import com.pocketdev.advance_erp.core.designsystem.LocalIsDarkTheme
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.data.entity.Customer
import java.io.File

@Immutable
internal data class SalesCustomersThemeTokens(
    val isDark: Boolean,
    val topBarBg: Color,
    val pageBgTop: Color,
    val pageBgBottom: Color,
    val surfaceCardBg: Color,
    val surfaceCardBorder: Color,
    val headerTitleText: Color,
    val headerSubText: Color,
    val bellTint: Color,
    val langPillBorder: Color,
    val langPillBg: Color,
    val heroColors: List<Color>,
    val overlapBg: Color,
    val smartBtnBgTop: Color,
    val smartBtnBgBottom: Color,
    val smartBtnBorder: Color,
    val smartBtnText: Color,
    val tabBarStart: Color,
    val tabBarEnd: Color,
    val tabSelectedStart: Color,
    val tabSelectedEnd: Color,
    val tabSelectedBorder: Color,
    val searchBg: Color,
    val searchBorder: Color,
    val searchHint: Color,
    val summaryLabel: Color,
    val summaryNeutralValue: Color,
    val dueRed: Color,
    val dueTintBg: Color,
    val settledGreen: Color,
    val settledTintBg: Color,
    val creditBlue: Color,
    val creditTintBg: Color,
    val avatarBg: Color,
    val avatarText: Color,
    val metricsStripBg: Color,
    val metricsStripDivider: Color,
    val actionOutlineBg: Color,
    val actionOutlineBorder: Color,
    val actionOutlineText: Color,
    val primaryPurple: Color,
    val expandedTrayBg: Color
)

@Composable
internal fun rememberSalesCustomersTokens(): SalesCustomersThemeTokens {
    val isDark = LocalIsDarkTheme.current
    return remember(isDark) {
        if (!isDark) {
            SalesCustomersThemeTokens(
                isDark = false,
                topBarBg = Color(0xFFF5EFFB),
                pageBgTop = Color(0xFFF4EEFB),
                pageBgBottom = Color(0xFFECE2F7),
                surfaceCardBg = Color(0xFFFFFFFF),
                surfaceCardBorder = Color(0xFFE7DAF5),
                headerTitleText = Color(0xFF21183A),
                headerSubText = Color(0xFF5D5173),
                bellTint = Color(0xFF3E1868),
                langPillBorder = Color(0xFFCBB6E8),
                langPillBg = Color(0xFFFFFFFF),
                heroColors = listOf(Color(0xFF380E5C), Color(0xFF691A99), Color(0xFF9E2EB7)),
                overlapBg = Color(0xFFFAF6FE),
                smartBtnBgTop = Color(0xFFF3E8FD),
                smartBtnBgBottom = Color(0xFFE7D6FA),
                smartBtnBorder = Color(0xFFB57EE6),
                smartBtnText = Color(0xFF2A1845),
                tabBarStart = Color(0xFF23293A),
                tabBarEnd = Color(0xFF31384D),
                tabSelectedStart = Color(0xFFA734D8),
                tabSelectedEnd = Color(0xFF641597),
                tabSelectedBorder = Color(0xFFE2A7FF),
                searchBg = Color(0xFFFFFFFF),
                searchBorder = Color(0xFFDFD2EE),
                searchHint = Color(0xFF786C8C),
                summaryLabel = Color(0xFF5D5370),
                summaryNeutralValue = Color(0xFF1D152B),
                dueRed = Color(0xFFD91E36),
                dueTintBg = Color(0xFFFDEAF0),
                settledGreen = Color(0xFF15803D),
                settledTintBg = Color(0xFFE6F6EC),
                creditBlue = Color(0xFF1D4ED8),
                creditTintBg = Color(0xFFE8F0FE),
                avatarBg = Color(0xFFE6D5FA),
                avatarText = Color(0xFF421970),
                metricsStripBg = Color(0xFFF5EFFC),
                metricsStripDivider = Color(0xFFE2D6F2),
                actionOutlineBg = Color(0xFFFFFFFF),
                actionOutlineBorder = Color(0xFFDCCEEC),
                actionOutlineText = Color(0xFF271D3C),
                primaryPurple = Color(0xFF6A1B9A),
                expandedTrayBg = Color(0xFFF8F4FD)
            )
        } else {
            SalesCustomersThemeTokens(
                isDark = true,
                topBarBg = Color(0xFF140F21),
                pageBgTop = Color(0xFF120E1D),
                pageBgBottom = Color(0xFF1A1429),
                surfaceCardBg = Color(0xFF1E172E),
                surfaceCardBorder = Color(0xFF392B56),
                headerTitleText = Color(0xFFF6F0FF),
                headerSubText = Color(0xFFB7ACD0),
                bellTint = Color(0xFFDAB6FC),
                langPillBorder = Color(0xFF4E3A73),
                langPillBg = Color(0xFF1F1830),
                heroColors = listOf(Color(0xFF1E0B36), Color(0xFF41156D), Color(0xFF6920A6)),
                overlapBg = Color(0xFF171225),
                smartBtnBgTop = Color(0xFF2B1C47),
                smartBtnBgBottom = Color(0xFF201536),
                smartBtnBorder = Color(0xFF9F5CE8),
                smartBtnText = Color(0xFFF3EBFF),
                tabBarStart = Color(0xFF181C2B),
                tabBarEnd = Color(0xFF22283B),
                tabSelectedStart = Color(0xFF9C30CF),
                tabSelectedEnd = Color(0xFF5D178E),
                tabSelectedBorder = Color(0xFFD598FA),
                searchBg = Color(0xFF1D172B),
                searchBorder = Color(0xFF3C2E59),
                searchHint = Color(0xFF9D91B8),
                summaryLabel = Color(0xFFB9AED0),
                summaryNeutralValue = Color(0xFFF5EEFF),
                dueRed = Color(0xFFFF6B81),
                dueTintBg = Color(0xFF381928),
                settledGreen = Color(0xFF34D399),
                settledTintBg = Color(0xFF133328),
                creditBlue = Color(0xFF60A5FA),
                creditTintBg = Color(0xFF162B4D),
                avatarBg = Color(0xFF392459),
                avatarText = Color(0xFFECD8FF),
                metricsStripBg = Color(0xFF261E3A),
                metricsStripDivider = Color(0xFF3E305C),
                actionOutlineBg = Color(0xFF231B36),
                actionOutlineBorder = Color(0xFF433364),
                actionOutlineText = Color(0xFFEFE7FC),
                primaryPurple = Color(0xFFD08BFF),
                expandedTrayBg = Color(0xFF241B37)
            )
        }
    }
}

@Composable
internal fun SalesIntegratedTopSection(
    companyName: String,
    businessProfile: BusinessProfile?,
    selectedTabIndex: Int,
    tabs: List<Pair<String, ImageVector>>,
    dueAlertCount: Int,
    isBangla: Boolean,
    onOpenDrawer: () -> Unit,
    onToggleLanguage: () -> Unit,
    onDueAlertsClick: () -> Unit,
    onSmartCommClick: () -> Unit,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = rememberSalesCustomersTokens()
    val context = LocalContext.current
    val resolvedCompany = businessProfile?.companyName?.trim()?.takeIf { it.isNotEmpty() } ?: companyName
    val resolvedTagline = businessProfile?.tagline?.trim()?.takeIf { it.isNotEmpty() }
        ?: if (isBangla) "Your Trusted Sourcing & Wholesale Partner" else "Your Trusted Sourcing & Wholesale Partner"
    val logoPath = businessProfile?.logoPath?.trim()?.takeIf { it.isNotEmpty() && File(it).exists() }

    val (heroIcon, heroTitleBn, heroTitleEn, heroSubtitle) = when (selectedTabIndex) {
        0 -> Quadruple(Icons.Outlined.ReceiptLong, "বিক্রয় ও চালান", "Sales & Invoices", "Invoices & Quick POS")
        1 -> Quadruple(
            Icons.Outlined.Groups,
            "বিক্রয় ও গ্রাহক",
            "Customers & Ledger",
            if (isBangla) "Customers & Ledger" else "Directory, Balances & Statements"
        )
        2 -> Quadruple(Icons.Outlined.Payments, "পেমেন্ট ও কালেকশন", "Payments & Collections", "Receipts & Collections")
        3 -> Quadruple(Icons.Outlined.Replay, "বিক্রয় ফেরত", "Sales Returns", "Returns & Credit Notes")
        else -> Quadruple(Icons.Outlined.Assessment, "রিপোর্ট ও লাভ", "Reports & Profit", "Sales Analytics")
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(tokens.topBarBg)
            .statusBarsPadding()
    ) {
        // 1. Top Brand Header matching reference with compact Smart Communication button beside language switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Menu,
                    contentDescription = stringResource(R.string.menu_drawer_open),
                    tint = tokens.headerTitleText,
                    modifier = Modifier.size(22.dp)
                )
            }

            if (logoPath != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(File(logoPath))
                        .crossfade(true)
                        .build(),
                    contentDescription = resolvedCompany,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(31.dp)
                        .clip(RoundedCornerShape(9.dp))
                )
            } else {
                AdvanceErpLogo(
                    variant = BrandConfig.LogoVariant.SYMBOL,
                    modifier = Modifier.size(31.dp)
                )
            }

            Spacer(modifier = Modifier.width(5.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resolvedCompany,
                    color = tokens.headerTitleText,
                    fontSize = 14.5.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AutoShrinkSingleLineText(
                    text = resolvedTagline,
                    style = TextStyle(
                        fontSize = 8.5.sp,
                        lineHeight = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = tokens.headerSubText
                    ),
                    minFontSizeSp = 6.0f,
                    keepSpacesNonBreaking = false
                )
            }

            Box(
                modifier = Modifier
                    .size(width = 34.dp, height = 44.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onDueAlertsClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsNone,
                    contentDescription = if (isBangla) "বকেয়া সতর্কতা" else "Due Alerts",
                    tint = tokens.bellTint,
                    modifier = Modifier.size(20.dp)
                )
                if (dueAlertCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 9.dp, end = 5.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFF2D55))
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .clickable(role = Role.Button, onClick = onSmartCommClick)
                    .testTag("sales_smart_communication_btn"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, tokens.smartBtnBorder),
                    shadowElevation = if (tokens.isDark) 0.dp else 2.dp,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(tokens.smartBtnBgTop, tokens.smartBtnBgBottom))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = if (isBangla) "স্মার্ট যোগাযোগ / WhatsApp" else "Smart Communication / WhatsApp",
                            tint = tokens.primaryPurple,
                            modifier = Modifier
                                .size(16.dp)
                                .offset(x = 1.dp, y = (-1).dp)
                                .rotate(-25f)
                        )
                    }
                }
            }

            // Segmented Language Pill: বাং | EN
            Surface(
                onClick = onToggleLanguage,
                shape = RoundedCornerShape(50),
                color = tokens.langPillBg,
                border = BorderStroke(1.dp, tokens.langPillBorder),
                shadowElevation = if (tokens.isDark) 0.dp else 1.dp,
                modifier = Modifier
                    .height(31.dp)
                    .padding(end = 3.dp)
                    .testTag("sales_language_toggle_pill")
            ) {
                Row(
                    modifier = Modifier.padding(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activeBrush = Brush.horizontalGradient(
                        listOf(Color(0xFF4F137C), Color(0xFF8B2FC9))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .then(if (isBangla) Modifier.background(activeBrush) else Modifier)
                            .padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "বাং",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isBangla) Color.White else tokens.headerTitleText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .then(if (!isBangla) Modifier.background(activeBrush) else Modifier)
                            .padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "EN",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (!isBangla) Color.White else tokens.headerTitleText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // 2. Purple Gradient Wave Banner + Compact Curved Overlap Cap directly above tabs
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(Brush.horizontalGradient(tokens.heroColors))
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    val backWave = Path().apply {
                        moveTo(w * 0.36f, h)
                        cubicTo(w * 0.56f, h * 0.38f, w * 0.78f, h * 0.12f, w, h * 0.22f)
                        lineTo(w, h)
                        close()
                    }
                    drawPath(
                        path = backWave,
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color(0xFFC550EE).copy(alpha = if (tokens.isDark) 0.18f else 0.24f),
                                Color(0xFFF37EE0).copy(alpha = if (tokens.isDark) 0.24f else 0.34f)
                            )
                        )
                    )
                    val frontWave = Path().apply {
                        moveTo(w * 0.52f, h)
                        cubicTo(w * 0.70f, h * 0.50f, w * 0.85f, h * 0.34f, w, h * 0.45f)
                        lineTo(w, h)
                        close()
                    }
                    drawPath(
                        path = frontWave,
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color(0xFFB541E3).copy(alpha = if (tokens.isDark) 0.20f else 0.26f),
                                Color(0xFFFF8BE0).copy(alpha = if (tokens.isDark) 0.28f else 0.38f)
                            )
                        )
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 16.dp, top = 10.dp, bottom = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = heroIcon,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.90f),
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(11.dp))
                    Column {
                        Text(
                            text = if (isBangla) heroTitleBn else heroTitleEn,
                            color = Color.White,
                            fontSize = 18.sp,
                            lineHeight = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = heroSubtitle,
                            color = Color.White.copy(alpha = 0.86f),
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Soft Lavender Curved Overlap Cap directly transitioning into Sales tabs
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(tokens.overlapBg)
            )
        }

        // 3. Redesigned Dark Pill Sales Tab Bar with glowing purple active tab
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.overlapBg)
                .padding(top = 2.dp, bottom = 5.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(tokens.tabBarStart, tokens.tabBarEnd)))
                    .padding(horizontal = 6.dp, vertical = 5.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { index, (title, icon) ->
                        val selected = selectedTabIndex == index
                        val pillShape = RoundedCornerShape(12.dp)
                        Box(
                            modifier = Modifier
                                .then(
                                    if (selected) {
                                        Modifier
                                            .shadow(
                                                elevation = 8.dp,
                                                shape = pillShape,
                                                ambientColor = Color(0xFF9C27B0),
                                                spotColor = Color(0xFF9C27B0)
                                            )
                                            .clip(pillShape)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(tokens.tabSelectedStart, tokens.tabSelectedEnd)
                                                )
                                            )
                                            .border(1.dp, tokens.tabSelectedBorder, pillShape)
                                    } else {
                                        Modifier.clip(pillShape)
                                    }
                                )
                                .clickable(role = Role.Tab) { onSelectTab(index) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) Color.White else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = title,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
internal fun SalesCustomersLedgerTabContent(
    metrics: List<CustomerLedgerCardMetrics>,
    summary: CustomerLedgerDirectorySummary,
    searchQuery: String,
    filterState: CustomerLedgerFilterState,
    isBangla: Boolean,
    onSearchChange: (String) -> Unit,
    onFilterStateChange: (CustomerLedgerFilterState) -> Unit,
    onDialPhone: (String) -> Unit,
    onOpenWhatsApp: (CustomerLedgerCardMetrics) -> Unit,
    onOpenStatement: (Customer) -> Unit,
    onViewLedger: (Customer) -> Unit,
    onCollectDue: (Customer) -> Unit,
    onSendReminder: (Customer) -> Unit,
    onEditCustomer: (Customer) -> Unit,
    onUpdatePhoto: (Customer) -> Unit,
    onAddNewCustomer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = rememberSalesCustomersTokens()
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }

    val filteredMetrics = remember(metrics, searchQuery, filterState) {
        SalesCustomerLedgerUiLogic.filterAndSort(
            metrics = metrics,
            query = searchQuery,
            filterState = filterState
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(tokens.pageBgTop, tokens.pageBgBottom)))
    ) {
        // Subtle soft bottom lavender wave matching reference screenshot
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(110.dp)
        ) {
            val w = size.width
            val h = size.height
            val wave = Path().apply {
                moveTo(0f, h * 0.25f)
                cubicTo(w * 0.30f, h * 0.85f, w * 0.72f, h * 0.05f, w, h * 0.40f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = wave,
                brush = Brush.horizontalGradient(
                    listOf(
                        Color(0xFF9C27B0).copy(alpha = if (tokens.isDark) 0.16f else 0.18f),
                        Color(0xFF7B1FA2).copy(alpha = if (tokens.isDark) 0.22f else 0.24f)
                    )
                )
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("sales_customers_lazy_list"),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Real-Time Search Bar + Filter/Sort Pill
            item(key = "customers_search_filter_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val searchShape = RoundedCornerShape(50)
                    Surface(
                        shape = searchShape,
                        color = tokens.searchBg,
                        border = BorderStroke(1.dp, tokens.searchBorder),
                        shadowElevation = if (tokens.isDark) 0.dp else 2.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = tokens.primaryPurple,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                if (searchQuery.isEmpty()) {
                    AutoShrinkSingleLineText(
                        text = if (isBangla) {
                            "গ্রাহকের নাম, কোড বা মোবাইল নম্বর দিয়ে খুঁজুন..."
                        } else {
                            "Search customer name, code or mobile..."
                        },
                        style = TextStyle(
                            color = tokens.searchHint,
                            fontSize = 11.5.sp
                        ),
                        minFontSizeSp = 8.5f,
                        keepSpacesNonBreaking = false
                    )
                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchChange,
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = tokens.summaryNeutralValue,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    cursorBrush = SolidColor(tokens.primaryPurple),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("sales_customers_search_input")
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchChange("") },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = if (isBangla) "মুছুন" else "Clear",
                                        tint = tokens.searchHint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    Box {
                        val badgeCount = filterState.activeBadgeCount
                        Surface(
                            onClick = { showFilterSheet = true },
                            shape = RoundedCornerShape(21.dp),
                            color = if (badgeCount > 0) tokens.primaryPurple.copy(alpha = 0.14f) else tokens.searchBg,
                            border = BorderStroke(
                                1.dp,
                                if (badgeCount > 0) tokens.primaryPurple else tokens.searchBorder
                            ),
                            shadowElevation = if (tokens.isDark) 0.dp else 2.dp,
                            modifier = Modifier
                                .size(width = 48.dp, height = 42.dp)
                                .testTag("sales_customers_filter_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.FilterAlt,
                                    contentDescription = if (isBangla) "ফিল্টার ও সাজান" else "Filter & Sort",
                                    tint = tokens.primaryPurple,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (badgeCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 2.dp, y = (-2).dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(tokens.primaryPurple),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = badgeCount.toString(),
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // 2. Active Filter / Sort Pills
            if (filterState.activeBadgeCount > 0) {
                item(key = "active_filter_chips") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (filterState.statusFilter != CustomerPaymentStatusFilter.ALL) {
                            ActiveChipPill(
                                label = paymentStatusFilterLabel(filterState.statusFilter, isBangla),
                                tokens = tokens,
                                onClick = {
                                    onFilterStateChange(filterState.copy(statusFilter = CustomerPaymentStatusFilter.ALL))
                                }
                            )
                        }
                        if (filterState.sortOption != CustomerLedgerSortOption.DUE_HIGH_TO_LOW) {
                            ActiveChipPill(
                                label = sortOptionLabel(filterState.sortOption, isBangla),
                                tokens = tokens,
                                onClick = {
                                    onFilterStateChange(filterState.copy(sortOption = CustomerLedgerSortOption.DUE_HIGH_TO_LOW))
                                }
                            )
                        }
                        Surface(
                            onClick = { onFilterStateChange(CustomerLedgerFilterState()) },
                            shape = RoundedCornerShape(50),
                            color = tokens.dueTintBg,
                            border = BorderStroke(0.8.dp, tokens.dueRed.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = if (isBangla) "রিসেট" else "Reset",
                                color = tokens.dueRed,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // 3. Dynamic 3 Summary Cards (Total Customers | Total Outstanding Due | Total Customer Credit)
            item(key = "customers_summary_cards") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                        .testTag("sales_customers_summary_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SummaryMetricTile(
                        title = if (isBangla) "মোট গ্রাহক" else "Total Customers",
                        value = summary.totalCustomers.toString(),
                        valueColor = tokens.summaryNeutralValue,
                        selected = false,
                        tokens = tokens,
                        onClick = { onFilterStateChange(CustomerLedgerFilterState()) },
                        iconContent = {
                            Icon(
                                imageVector = Icons.Outlined.Groups,
                                contentDescription = null,
                                tint = tokens.primaryPurple,
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        modifier = Modifier
                            .weight(if (isBangla) 0.78f else 0.94f)
                            .fillMaxHeight()
                    )

                    SummaryMetricTile(
                        title = if (isBangla) "মোট বকেয়া" else "Total Due",
                        value = SalesCustomerLedgerUiLogic.formatBdtIndian(
                            summary.totalOutstandingDueMinor,
                            alwaysShowDecimals = true
                        ),
                        valueColor = tokens.dueRed,
                        selected = filterState.statusFilter == CustomerPaymentStatusFilter.HAS_DUE,
                        tokens = tokens,
                        onClick = {
                            val next = if (filterState.statusFilter == CustomerPaymentStatusFilter.HAS_DUE) {
                                CustomerPaymentStatusFilter.ALL
                            } else {
                                CustomerPaymentStatusFilter.HAS_DUE
                            }
                            onFilterStateChange(filterState.copy(statusFilter = next))
                        },
                        iconContent = {
                            StackedCoinsIcon(
                                tint = tokens.primaryPurple,
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        modifier = Modifier
                            .weight(if (isBangla) 1.18f else 1.08f)
                            .fillMaxHeight()
                    )

                    SummaryMetricTile(
                        title = if (isBangla) "মোট ক্রেডিট" else "Total Credit",
                        value = SalesCustomerLedgerUiLogic.formatBdtIndian(
                            summary.totalCustomerCreditMinor,
                            alwaysShowDecimals = true
                        ),
                        valueColor = tokens.creditBlue,
                        selected = filterState.statusFilter == CustomerPaymentStatusFilter.HAS_CREDIT,
                        tokens = tokens,
                        onClick = {
                            val next = if (filterState.statusFilter == CustomerPaymentStatusFilter.HAS_CREDIT) {
                                CustomerPaymentStatusFilter.ALL
                            } else {
                                CustomerPaymentStatusFilter.HAS_CREDIT
                            }
                            onFilterStateChange(filterState.copy(statusFilter = next))
                        },
                        iconContent = {
                            Icon(
                                imageVector = Icons.Outlined.AccountBalanceWallet,
                                contentDescription = null,
                                tint = tokens.primaryPurple,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier
                            .weight(if (isBangla) 1.04f else 0.98f)
                            .fillMaxHeight()
                    )
                }
            }

            // 4. Empty States or Compact Customer Cards
            if (metrics.isEmpty()) {
                item(key = "empty_customers_state") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = tokens.surfaceCardBg,
                        border = BorderStroke(1.dp, tokens.surfaceCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Groups,
                                contentDescription = null,
                                tint = tokens.primaryPurple,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = if (isBangla) "এখনও কোনো গ্রাহক যোগ করা হয়নি" else "No Customers Found",
                                fontWeight = FontWeight.Bold,
                                color = tokens.summaryNeutralValue
                            )
                            Button(
                                onClick = onAddNewCustomer,
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.primaryPurple)
                            ) {
                                Text(if (isBangla) "+ নতুন গ্রাহক" else "+ Add Customer")
                            }
                        }
                    }
                }
            } else if (filteredMetrics.isEmpty()) {
                item(key = "filtered_empty_customers") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = tokens.surfaceCardBg,
                        border = BorderStroke(1.dp, tokens.surfaceCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = tokens.searchHint,
                                modifier = Modifier.size(38.dp)
                            )
                            Text(
                                text = if (isBangla) "মিলে যায় এমন কোনো গ্রাহক পাওয়া যায়নি" else "No matching customers",
                                fontWeight = FontWeight.Bold,
                                color = tokens.summaryNeutralValue
                            )
                            TextButton(
                                onClick = {
                                    onSearchChange("")
                                    onFilterStateChange(CustomerLedgerFilterState())
                                }
                            ) {
                                Text(
                                    text = if (isBangla) "অনুসন্ধান ও ফিল্টার মুছুন" else "Clear Search & Filters",
                                    color = tokens.primaryPurple,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else {
                items(
                    items = filteredMetrics,
                    key = { it.customer.id }
                ) { itemMetrics ->
                    SalesPremiumCustomerCard(
                        metrics = itemMetrics,
                        isBangla = isBangla,
                        tokens = tokens,
                        onDialPhone = { onDialPhone(itemMetrics.customer.phone) },
                        onOpenWhatsApp = { onOpenWhatsApp(itemMetrics) },
                        onOpenStatement = { onOpenStatement(itemMetrics.customer) },
                        onViewLedger = { onViewLedger(itemMetrics.customer) },
                        onCollectDue = { onCollectDue(itemMetrics.customer) },
                        onSendReminder = { onSendReminder(itemMetrics.customer) },
                        onEditCustomer = { onEditCustomer(itemMetrics.customer) },
                        onAvatarClick = { onUpdatePhoto(itemMetrics.customer) }
                    )
                }
            }
        }
    }

    if (showFilterSheet) {
        SalesCustomerFilterSortSheet(
            currentState = filterState,
            isBangla = isBangla,
            tokens = tokens,
            onDismiss = { showFilterSheet = false },
            onApply = { updated ->
                onFilterStateChange(updated)
                showFilterSheet = false
            }
        )
    }
}

@Composable
private fun SummaryMetricTile(
    title: String,
    value: String,
    valueColor: Color,
    selected: Boolean,
    tokens: SalesCustomersThemeTokens,
    onClick: () -> Unit,
    iconContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = tokens.surfaceCardBg,
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = if (selected) tokens.primaryPurple.copy(alpha = 0.72f) else tokens.surfaceCardBorder
        ),
        shadowElevation = if (tokens.isDark) 0.dp else 2.5.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 5.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier.size(19.dp),
                contentAlignment = Alignment.Center
            ) {
                iconContent()
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                AutoShrinkSingleLineText(
                    text = title,
                    style = TextStyle(
                        fontSize = 9.5.sp,
                        lineHeight = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = tokens.summaryLabel
                    ),
                    minFontSizeSp = 6.5f,
                    keepSpacesNonBreaking = false
                )
                AutoShrinkSingleLineText(
                    text = value,
                    style = TextStyle(
                        fontSize = 12.5.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = valueColor
                    ),
                    minFontSizeSp = 6.5f
                )
            }
        }
    }
}

@Composable
private fun SalesPremiumCustomerCard(
    metrics: CustomerLedgerCardMetrics,
    isBangla: Boolean,
    tokens: SalesCustomersThemeTokens,
    onDialPhone: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onOpenStatement: () -> Unit,
    onViewLedger: () -> Unit,
    onCollectDue: () -> Unit,
    onSendReminder: () -> Unit,
    onEditCustomer: () -> Unit,
    onAvatarClick: () -> Unit
) {
    val context = LocalContext.current
    val cust = metrics.customer
    var expanded by rememberSaveable(cust.id) { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        label = "customer_card_chevron"
    )

    // Strict semantic status colors: Red = Due, Green = Settled, Blue = Advance Credit
    val (statusColor, statusTintBg, statusIcon, statusLabel, rightBalanceLabel, rightBalanceMinor) = when (metrics.status) {
        CustomerAccountStatus.DUE -> Sextuple(
            tokens.dueRed,
            tokens.dueTintBg,
            Icons.Outlined.Schedule,
            if (isBangla) "বকেয়া আছে" else "Due",
            if (isBangla) "মোট বকেয়া" else "Outstanding",
            metrics.outstandingDueMinor
        )
        CustomerAccountStatus.SETTLED -> Sextuple(
            tokens.settledGreen,
            tokens.settledTintBg,
            Icons.Outlined.CheckCircle,
            if (isBangla) "পরিশোধিত" else "Settled",
            if (isBangla) "পরিশোধিত" else "Settled",
            0L
        )
        CustomerAccountStatus.ADVANCE_CREDIT -> Sextuple(
            tokens.creditBlue,
            tokens.creditTintBg,
            Icons.Outlined.AccountBalanceWallet,
            if (isBangla) "অগ্রিম ক্রেডিট" else "Advance",
            if (isBangla) "অগ্রিম ক্রেডিট" else "Advance",
            metrics.advanceCreditMinor
        )
    }

    val cardShape = RoundedCornerShape(18.dp)
    Surface(
        shape = cardShape,
        color = tokens.surfaceCardBg,
        border = BorderStroke(1.dp, tokens.surfaceCardBorder),
        shadowElevation = if (tokens.isDark) 0.dp else 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sales_customer_card_${cust.customerCode}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // 1. Header Row: Avatar | Name + Code + Credit Limit + Phone | Status Badge + Expand Chevron
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .testTag("sales_customer_header_${cust.customerCode}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val photoPath = cust.profileImagePath?.trim()?.takeIf { it.isNotEmpty() && File(it).exists() }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(tokens.avatarBg)
                        .border(1.dp, tokens.surfaceCardBorder, CircleShape)
                        .clickable(role = Role.Button, onClick = onAvatarClick),
                    contentAlignment = Alignment.Center
                ) {
                    if (photoPath != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(File(photoPath))
                                .crossfade(true)
                                .build(),
                            contentDescription = cust.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Text(
                            text = metrics.initials,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = tokens.avatarText
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = cust.name,
                        fontSize = 14.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = tokens.summaryNeutralValue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    AutoShrinkSingleLineText(
                        text = if (metrics.creditLimitMinor > 0L) {
                            "Code: ${cust.customerCode} • " +
                                (if (isBangla) "লিমিট: " else "Limit: ") +
                                SalesCustomerLedgerUiLogic.formatBdtIndian(
                                    metrics.creditLimitMinor,
                                    alwaysShowDecimals = false
                                )
                        } else {
                            "Code: ${cust.customerCode}"
                        },
                        style = TextStyle(
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = if (metrics.isOverCreditLimit) FontWeight.Bold else FontWeight.Medium,
                            color = if (metrics.isOverCreditLimit) tokens.dueRed else tokens.summaryLabel
                        ),
                        minFontSizeSp = 7.5f,
                        keepSpacesNonBreaking = false
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = cust.phone.isNotBlank()) { onDialPhone() }
                            .padding(vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = null,
                            tint = tokens.primaryPurple,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = cust.phone.ifBlank { "-" },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.summaryNeutralValue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Dynamic Status Pill + Expand Chevron
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(statusColor)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = statusLabel,
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { expanded = !expanded }
                            .testTag("sales_customer_expand_${cust.customerCode}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = if (isBangla) "অতিরিক্ত অপশন" else "More Actions",
                            tint = tokens.primaryPurple,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(chevronRotation)
                        )
                    }
                }
            }

            // 2. Middle 3-Column Financial Metrics Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max)
                    .clip(RoundedCornerShape(13.dp))
                    .background(tokens.metricsStripBg),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricCell(
                    icon = Icons.Outlined.ShoppingCart,
                    iconTint = tokens.primaryPurple,
                    label = if (isBangla) "মোট ক্রয়" else "Total Purchase",
                    value = SalesCustomerLedgerUiLogic.formatBdtIndian(
                        metrics.totalPurchaseMinor,
                        alwaysShowDecimals = false
                    ),
                    valueColor = tokens.summaryNeutralValue,
                    labelColor = tokens.summaryLabel,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .padding(vertical = 10.dp)
                        .background(tokens.metricsStripDivider)
                )

                MetricCell(
                    icon = Icons.Outlined.CreditCard,
                    iconTint = tokens.primaryPurple,
                    label = if (isBangla) "মোট পরিশোধ" else "Total Payment",
                    value = SalesCustomerLedgerUiLogic.formatBdtIndian(
                        metrics.totalPaymentMinor,
                        alwaysShowDecimals = false
                    ),
                    valueColor = tokens.summaryNeutralValue,
                    labelColor = tokens.summaryLabel,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .weight(1.12f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(13.dp))
                        .background(statusTintBg)
                ) {
                    MetricCell(
                        icon = Icons.Outlined.Balance,
                        iconTint = tokens.primaryPurple,
                        label = rightBalanceLabel,
                        value = SalesCustomerLedgerUiLogic.formatBdtIndian(
                            rightBalanceMinor,
                            alwaysShowDecimals = true
                        ),
                        valueColor = statusColor,
                        labelColor = tokens.summaryLabel,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // 3. Primary 4 Action Buttons Row (Call | WhatsApp | Statement | View Ledger >)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ActionOutlineButton(
                    icon = Icons.Outlined.Call,
                    iconTint = tokens.primaryPurple,
                    label = if (isBangla) "কল" else "Call",
                    tokens = tokens,
                    onClick = onDialPhone,
                    modifier = Modifier.weight(0.68f)
                )
                ActionOutlineButton(
                    icon = Icons.AutoMirrored.Filled.Send,
                    iconTint = Color(0xFF1FAF54),
                    label = "WhatsApp",
                    tokens = tokens,
                    onClick = onOpenWhatsApp,
                    leadingContent = {
                        WhatsAppBubbleIcon(
                            tint = Color(0xFF1FAF54),
                            modifier = Modifier.size(13.dp)
                        )
                    },
                    modifier = Modifier.weight(1.04f)
                )
                ActionOutlineButton(
                    icon = Icons.Outlined.Description,
                    iconTint = tokens.primaryPurple,
                    label = if (isBangla) "স্টেটমেন্ট" else "Statement",
                    tokens = tokens,
                    onClick = onOpenStatement,
                    modifier = Modifier.weight(1.00f)
                )

                val ledgerShape = RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier
                        .weight(1.30f)
                        .height(32.dp)
                        .clip(ledgerShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF5D168B), Color(0xFF9327B7))
                            )
                        )
                        .clickable(role = Role.Button, onClick = onViewLedger)
                        .padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MenuBook,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        AutoShrinkSingleLineText(
                            text = if (isBangla) "লেজার দেখুন" else "View Ledger",
                            style = TextStyle(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            ),
                            minFontSizeSp = 7.5f,
                            keepSpacesNonBreaking = false,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            // 4. Expandable Secondary Actions Tray (Collect Due, Due Reminder, Edit, Credit Limit)
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.expandedTrayBg,
                    border = BorderStroke(0.8.dp, tokens.surfaceCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sales_customer_expanded_tray_${cust.customerCode}")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = (if (isBangla) "ক্রেডিট লিমিট: " else "Credit Limit: ") +
                                    SalesCustomerLedgerUiLogic.formatBdtIndian(
                                        metrics.creditLimitMinor,
                                        alwaysShowDecimals = true
                                    ),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (metrics.isOverCreditLimit) tokens.dueRed else tokens.summaryLabel
                            )
                            if (cust.address.isNotBlank()) {
                                Text(
                                    text = cust.address,
                                    fontSize = 10.5.sp,
                                    color = tokens.summaryLabel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .padding(start = 8.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SecondaryPillAction(
                                icon = Icons.Outlined.Payments,
                                label = if (isBangla) "বকেয়া আদায়" else "Collect Due",
                                bgColor = tokens.settledGreen,
                                textColor = Color.White,
                                onClick = onCollectDue,
                                modifier = Modifier.weight(1.1f)
                            )
                            SecondaryPillAction(
                                icon = Icons.Outlined.NotificationsActive,
                                label = if (isBangla) "বকেয়া তাগাদা" else "Due Reminder",
                                bgColor = if (metrics.outstandingDueMinor > 0L) tokens.dueRed else tokens.primaryPurple,
                                textColor = Color.White,
                                onClick = onSendReminder,
                                modifier = Modifier.weight(1.1f)
                            )
                            SecondaryPillAction(
                                icon = Icons.Outlined.Edit,
                                label = if (isBangla) "এডিট" else "Edit",
                                bgColor = tokens.surfaceCardBg,
                                textColor = tokens.primaryPurple,
                                borderColor = tokens.surfaceCardBorder,
                                onClick = onEditCustomer,
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class Sextuple<A, B, C, D, E, F>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E,
    val sixth: F
)

@Composable
private fun MetricCell(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    valueColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(16.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            AutoShrinkSingleLineText(
                text = label,
                style = TextStyle(
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = labelColor
                ),
                minFontSizeSp = 8f,
                keepSpacesNonBreaking = false
            )
            AutoShrinkSingleLineText(
                text = value,
                style = TextStyle(
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = valueColor
                ),
                minFontSizeSp = 8.5f
            )
        }
    }
}

@Composable
private fun ActionOutlineButton(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    tokens: SalesCustomersThemeTokens,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingContent: (@Composable () -> Unit)? = null
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = tokens.actionOutlineBg,
        border = BorderStroke(1.dp, tokens.actionOutlineBorder),
        modifier = modifier.height(32.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingContent != null) {
                leadingContent()
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(13.dp)
                )
            }
            Spacer(modifier = Modifier.width(3.dp))
            AutoShrinkSingleLineText(
                text = label,
                style = TextStyle(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.actionOutlineText
                ),
                minFontSizeSp = 8.5f,
                keepSpacesNonBreaking = false
            )
        }
    }
}

@Composable
private fun WhatsAppBubbleIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val bubblePath = Path().apply {
            moveTo(w * 0.18f, h * 0.72f)
            lineTo(w * 0.12f, h * 0.89f)
            lineTo(w * 0.30f, h * 0.82f)
        }
        drawCircle(
            color = tint,
            radius = w * 0.39f,
            center = Offset(w * 0.52f, h * 0.48f),
            style = stroke
        )
        drawPath(path = bubblePath, color = tint, style = stroke)
        val handsetPath = Path().apply {
            moveTo(w * 0.39f, h * 0.34f)
            cubicTo(w * 0.36f, h * 0.48f, w * 0.52f, h * 0.64f, w * 0.66f, h * 0.61f)
        }
        drawPath(path = handsetPath, color = tint, style = stroke)
    }
}

@Composable
private fun SecondaryPillAction(
    icon: ImageVector,
    label: String,
    bgColor: Color,
    textColor: Color,
    borderColor: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = bgColor,
        border = borderColor?.let { BorderStroke(1.dp, it) },
        modifier = modifier.height(32.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            AutoShrinkSingleLineText(
                text = label,
                style = TextStyle(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                ),
                minFontSizeSp = 8.5f,
                keepSpacesNonBreaking = false
            )
        }
    }
}

@Composable
private fun ActiveChipPill(
    label: String,
    tokens: SalesCustomersThemeTokens,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = tokens.primaryPurple.copy(alpha = 0.12f),
        border = BorderStroke(0.8.dp, tokens.primaryPurple.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = tokens.primaryPurple
            )
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = null,
                tint = tokens.primaryPurple,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
private fun StackedCoinsIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.08f)

        // Left stack
        drawOval(
            color = tint,
            topLeft = Offset(w * 0.12f, h * 0.18f),
            size = Size(w * 0.44f, h * 0.18f),
            style = stroke
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.12f, h * 0.27f),
            size = Size(w * 0.44f, h * 0.44f),
            cornerRadius = CornerRadius(w * 0.08f, h * 0.08f),
            style = stroke
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.12f, h * 0.42f),
            end = Offset(w * 0.56f, h * 0.42f),
            strokeWidth = w * 0.07f
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.12f, h * 0.56f),
            end = Offset(w * 0.56f, h * 0.56f),
            strokeWidth = w * 0.07f
        )

        // Right shorter stack
        drawOval(
            color = tint,
            topLeft = Offset(w * 0.48f, h * 0.42f),
            size = Size(w * 0.40f, h * 0.16f),
            style = stroke
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.48f, h * 0.50f),
            size = Size(w * 0.40f, h * 0.30f),
            cornerRadius = CornerRadius(w * 0.08f, h * 0.08f),
            style = stroke
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.48f, h * 0.65f),
            end = Offset(w * 0.88f, h * 0.65f),
            strokeWidth = w * 0.07f
        )
    }
}

@Composable
internal fun SalesAddCustomerFab(
    isBangla: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = rememberSalesCustomersTokens()
    val gradient = Brush.verticalGradient(
        listOf(Color(0xFFA033D5), Color(0xFF631796))
    )
    Box(
        modifier = modifier
            .size(64.dp)
            .shadow(
                elevation = if (tokens.isDark) 12.dp else 8.dp,
                shape = CircleShape,
                ambientColor = Color(0xFF8E24AA),
                spotColor = Color(0xFF8E24AA)
            )
            .clip(CircleShape)
            .background(gradient)
            .border(1.2.dp, Color.White.copy(alpha = 0.32f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("sales_add_customer_fab"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = if (isBangla) "নতুন গ্রাহক" else "Add Customer",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = if (isBangla) "নতুন গ্রাহক" else "Add New",
                color = Color.White,
                fontSize = 8.5.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun SalesCustomerFilterSortSheet(
    currentState: CustomerLedgerFilterState,
    isBangla: Boolean,
    tokens: SalesCustomersThemeTokens,
    onDismiss: () -> Unit,
    onApply: (CustomerLedgerFilterState) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draftStatus by remember(currentState) { mutableStateOf(currentState.statusFilter) }
    var draftSort by remember(currentState) { mutableStateOf(currentState.sortOption) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.surfaceCardBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBangla) "ফিল্টার ও সাজান" else "Filter & Sort Customers",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = tokens.summaryNeutralValue
                )
                TextButton(
                    onClick = { onApply(CustomerLedgerFilterState()) }
                ) {
                    Text(
                        text = if (isBangla) "রিসেট" else "Reset All",
                        color = tokens.dueRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = if (isBangla) "পেমেন্ট স্ট্যাটাস" else "Payment Status",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = tokens.summaryNeutralValue
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CustomerPaymentStatusFilter.entries.forEach { option ->
                    val selected = draftStatus == option
                    Surface(
                        onClick = { draftStatus = option },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) tokens.primaryPurple.copy(alpha = 0.14f) else tokens.metricsStripBg,
                        border = BorderStroke(
                            1.dp,
                            if (selected) tokens.primaryPurple else tokens.surfaceCardBorder
                        ),
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = paymentStatusFilterLabel(option, isBangla),
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) tokens.primaryPurple else tokens.summaryNeutralValue
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = tokens.surfaceCardBorder)

            Text(
                text = if (isBangla) "তালিকা সাজানোর ধরন" else "Sort By",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = tokens.summaryNeutralValue
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CustomerLedgerSortOption.entries.forEach { option ->
                    val selected = draftSort == option
                    Surface(
                        onClick = { draftSort = option },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) tokens.primaryPurple.copy(alpha = 0.13f) else tokens.metricsStripBg,
                        border = BorderStroke(
                            1.dp,
                            if (selected) tokens.primaryPurple else tokens.surfaceCardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = sortOptionLabel(option, isBangla),
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) tokens.primaryPurple else tokens.summaryNeutralValue
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = tokens.primaryPurple,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                ) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
                Box(
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF5D168B), Color(0xFF9327B7))
                            )
                        )
                        .clickable(role = Role.Button) {
                            onApply(
                                CustomerLedgerFilterState(
                                    statusFilter = draftStatus,
                                    sortOption = draftSort
                                )
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isBangla) "প্রয়োগ করুন" else "Apply",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
internal fun SalesCustomerDueAlertsSheet(
    dueMetrics: List<CustomerLedgerCardMetrics>,
    isBangla: Boolean,
    onDismiss: () -> Unit,
    onSendReminder: (Customer) -> Unit,
    onCollectDue: (Customer) -> Unit
) {
    val tokens = rememberSalesCustomersTokens()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.surfaceCardBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 500.dp)
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isBangla) "বকেয়া গ্রাহক তালিকা (${dueMetrics.size})" else "Customers with Due (${dueMetrics.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = tokens.summaryNeutralValue
            )

            if (dueMetrics.isEmpty()) {
                Text(
                    text = if (isBangla) "বর্তমানে কোনো গ্রাহকের নিকট বকেয়া নেই।" else "No customer dues pending.",
                    color = tokens.summaryLabel
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(dueMetrics, key = { it.customer.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = tokens.metricsStripBg,
                            border = BorderStroke(0.8.dp, tokens.surfaceCardBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.customer.name,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.summaryNeutralValue,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.customer.customerCode} • ${item.customer.phone}",
                                        fontSize = 11.sp,
                                        color = tokens.summaryLabel,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = SalesCustomerLedgerUiLogic.formatBdtIndian(
                                        item.outstandingDueMinor,
                                        alwaysShowDecimals = true
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    color = tokens.dueRed,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                SecondaryPillAction(
                                    icon = Icons.Outlined.Payments,
                                    label = if (isBangla) "আদায়" else "Collect",
                                    bgColor = tokens.settledGreen,
                                    textColor = Color.White,
                                    onClick = { onDismiss(); onCollectDue(item.customer) },
                                    modifier = Modifier.width(68.dp)
                                )
                                SecondaryPillAction(
                                    icon = Icons.AutoMirrored.Filled.Send,
                                    label = if (isBangla) "তাগাদা" else "Remind",
                                    bgColor = tokens.primaryPurple,
                                    textColor = Color.White,
                                    onClick = { onDismiss(); onSendReminder(item.customer) },
                                    modifier = Modifier.width(72.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun paymentStatusFilterLabel(option: CustomerPaymentStatusFilter, isBangla: Boolean): String =
    when (option) {
        CustomerPaymentStatusFilter.ALL -> if (isBangla) "সব গ্রাহক" else "All Customers"
        CustomerPaymentStatusFilter.HAS_DUE -> if (isBangla) "বকেয়া আছে" else "Outstanding Due"
        CustomerPaymentStatusFilter.SETTLED -> if (isBangla) "পরিশোধিত" else "Settled"
        CustomerPaymentStatusFilter.HAS_CREDIT -> if (isBangla) "অগ্রিম ক্রেডিট" else "Advance Credit"
        CustomerPaymentStatusFilter.OVER_CREDIT_LIMIT -> if (isBangla) "লিমিট অতিক্রম" else "Over Credit Limit"
    }

private fun sortOptionLabel(option: CustomerLedgerSortOption, isBangla: Boolean): String =
    when (option) {
        CustomerLedgerSortOption.DUE_HIGH_TO_LOW -> if (isBangla) "বকেয়া (সর্বোচ্চ → সর্বনিম্ন)" else "Outstanding Due (High → Low)"
        CustomerLedgerSortOption.DUE_LOW_TO_HIGH -> if (isBangla) "বকেয়া (সর্বনিম্ন → সর্বোচ্চ)" else "Outstanding Due (Low → High)"
        CustomerLedgerSortOption.CREDIT_HIGH_TO_LOW -> if (isBangla) "ক্রেডিট / লিমিট (সর্বোচ্চ → সর্বনিম্ন)" else "Credit Balance (High → Low)"
        CustomerLedgerSortOption.NAME_A_TO_Z -> if (isBangla) "নাম (A → Z)" else "Customer Name (A → Z)"
        CustomerLedgerSortOption.NAME_Z_TO_A -> if (isBangla) "নাম (Z → A)" else "Customer Name (Z → A)"
        CustomerLedgerSortOption.PURCHASE_HIGH_TO_LOW -> if (isBangla) "মোট ক্রয় (সর্বোচ্চ → সর্বনিম্ন)" else "Total Purchase (High → Low)"
    }
