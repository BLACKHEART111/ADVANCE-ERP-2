package com.pocketdev.advance_erp

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketdev.advance_erp.core.designsystem.AdvanceErpTheme
import com.pocketdev.advance_erp.core.designsystem.ERPBottomNavigation
import com.pocketdev.advance_erp.core.designsystem.ERPTopBar
import com.pocketdev.advance_erp.core.designsystem.LocalERPOnNavigate
import com.pocketdev.advance_erp.core.designsystem.PrimaryPurple
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.model.Money
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ErpTheme
import com.pocketdev.advance_erp.core.theme.ThemeManager
import com.pocketdev.advance_erp.core.theme.ThemePreferences
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.theme.ThemeViewModel
import com.pocketdev.advance_erp.data.dao.StockItemOverview
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.data.entity.Customer
import com.pocketdev.advance_erp.data.entity.PurchaseOrder
import com.pocketdev.advance_erp.data.entity.Supplier
import com.pocketdev.advance_erp.domain.repository.DashboardSummary
import com.pocketdev.advance_erp.domain.repository.DateWiseMetrics
import com.pocketdev.advance_erp.domain.repository.HistoricalClosingBalances
import com.pocketdev.advance_erp.domain.repository.ThemeRepository
import com.pocketdev.advance_erp.feature.dashboard.DashboardContent
import com.pocketdev.advance_erp.feature.dashboard.DashboardUiState
import com.pocketdev.advance_erp.feature.imports.PoReferenceTheme
import com.pocketdev.advance_erp.feature.imports.poReferenceListItems
import com.pocketdev.advance_erp.feature.inventory.CompactInventorySummary
import com.pocketdev.advance_erp.feature.inventory.CompactStockProductCard
import com.pocketdev.advance_erp.feature.inventory.InventoryUiState
import com.pocketdev.advance_erp.feature.more.MoreHubScreen
import com.pocketdev.advance_erp.feature.sales.CustomerAccountStatus
import com.pocketdev.advance_erp.feature.sales.CustomerLedgerCardMetrics
import com.pocketdev.advance_erp.feature.sales.CustomerLedgerDirectorySummary
import com.pocketdev.advance_erp.feature.sales.CustomerLedgerFilterState
import com.pocketdev.advance_erp.feature.sales.SalesAddCustomerFab
import com.pocketdev.advance_erp.feature.sales.SalesCustomersLedgerTabContent
import com.pocketdev.advance_erp.feature.sales.SalesIntegratedTopSection
import com.pocketdev.advance_erp.feature.settings.themestudio.ThemeStudioScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/**
 * Isolated on-device visual verification suite capturing all 6 theme presets x 2 appearance modes x
 * 5 core screens (60 PNGs) plus 6 Theme Studio interactive captures without touching the live DB or DataStore.
 */
class ThemeStudioVisualMatrixAndroidTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun outputDir(): File =
        File(
            InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,
            "theme-studio-matrix"
        ).apply { mkdirs() }

    private fun capturePng(fileName: String) {
        compose.waitForIdle()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        assertTrue("Captured bitmap width must be > 0", bitmap.width > 0)
        assertTrue("Captured bitmap height must be > 0", bitmap.height > 0)
        val outFile = File(outputDir(), fileName)
        outFile.outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
        assertTrue("Screenshot file missing or empty: ${outFile.name}", outFile.exists() && outFile.length() > 0L)
    }

    @Test
    fun captureSixtyScreenMatrixAcrossAllSixPresetsAndModes() {
        val selectedDate = 1_795_824_000_000L
        val dashboardUiState = DashboardUiState(
            summary = DashboardSummary(
                todaysSales = Money.ofMinor(6_432_000L, CurrencyCode.BDT),
                totalReceivable = Money.ofMinor(16_506_600L, CurrencyCode.BDT),
                totalPayable = Money.ofMinor(5_200_000L, CurrencyCode.BDT),
                stockValuation = Money.ofMinor(87_526_000L, CurrencyCode.BDT),
                productCount = 8,
                lowStockCount = 4,
                customerCount = 128,
                supplierCount = 2,
                recentTransactions = emptyList(),
                isLiveDatabaseData = true,
                dateWiseMetrics = DateWiseMetrics(
                    selectedDateMillis = selectedDate,
                    totalSales = Money.ofMinor(6_432_000L, CurrencyCode.BDT),
                    totalPurchases = Money.ofMinor(10_168_000L, CurrencyCode.BDT),
                    totalCollections = Money.ofMinor(2_500_000L, CurrencyCode.BDT),
                    totalPayments = Money.ofMinor(1_250_000L, CurrencyCode.BDT),
                    totalExpenses = Money.ofMinor(350_000L, CurrencyCode.BDT),
                    totalReturns = Money.ofMinor(0L, CurrencyCode.BDT),
                    stockInUnits = 42,
                    stockOutUnits = 19,
                    netCashFlow = Money.ofMinor(1_250_000L, CurrencyCode.BDT),
                    dailyGrossProfit = Money.ofMinor(1_840_000L, CurrencyCode.BDT),
                    transactionCount = 7
                ),
                closingBalances = HistoricalClosingBalances(
                    asOfDateMillis = selectedDate,
                    closingCashBank = Money.ofMinor(12_850_000L, CurrencyCode.BDT),
                    customerOutstanding = Money.ofMinor(16_506_600L, CurrencyCode.BDT),
                    supplierOutstanding = Money.ofMinor(5_200_000L, CurrencyCode.BDT),
                    inventoryValuation = Money.ofMinor(87_526_000L, CurrencyCode.BDT)
                )
            ),
            selectedDateMillis = selectedDate,
            language = AppLanguage.BANGLA,
            currency = CurrencyCode.BDT,
            canViewProfit = true,
            isLoading = false,
            companyName = "TUKTAK BD"
        )

        val suppliers = listOf(
            Supplier("sup-1", "SUP-01", "Wangdu Jiezu Xian", phone = "+8613800001111", address = "Yiwu, China"),
            Supplier("sup-2", "SUP-02", "Yiwu Beauty Co., Ltd.", phone = "+8613800002222", address = "Yiwu, China")
        )
        val purchaseOrders = listOf(
            PurchaseOrder(
                id = "po-1",
                poNumber = "PO-2026-0049",
                supplierId = "sup-1",
                status = "CONFIRMED",
                totalAmountMinor = 1_538_000L,
                totalBdtAmountMinor = 26_146_000L,
                exchangeRateToBdt = "17.00",
                orderDate = selectedDate,
                expectedArrivalDate = selectedDate + 864_000_000L,
                totalCartons = 8,
                totalGrossWeightKg = "210"
            ),
            PurchaseOrder(
                id = "po-2",
                poNumber = "PO-2026-0048",
                supplierId = "sup-2",
                status = "PARTIALLY_PAID",
                totalAmountMinor = 820_000L,
                totalBdtAmountMinor = 13_940_000L,
                exchangeRateToBdt = "17.00",
                orderDate = selectedDate - 259_200_000L,
                expectedArrivalDate = selectedDate + 604_800_000L,
                totalCartons = 4,
                totalGrossWeightKg = "105"
            ),
            PurchaseOrder(
                id = "po-3",
                poNumber = "PO-2026-0047",
                supplierId = "sup-1",
                status = "DRAFT",
                totalAmountMinor = 410_000L,
                totalBdtAmountMinor = 6_970_000L,
                exchangeRateToBdt = "17.00",
                orderDate = selectedDate - 518_400_000L,
                expectedArrivalDate = selectedDate + 1_209_600_000L,
                totalCartons = 2,
                totalGrossWeightKg = "52"
            )
        )

        val stockItems = listOf(
            StockItemOverview(
                productId = "p-1",
                categoryId = "cat-1",
                variantSkus = "SKU-4D-S,SKU-4D-M",
                productNameEn = "4D Cloud Insole",
                productNameBn = "৪ডি ক্লাউড ইনসোল",
                baseSku = "4CT-4CI-002",
                categoryNameEn = "Insole",
                categoryNameBn = "ইনসোল",
                unit = "DOZEN",
                minStockAlert = 15,
                totalQuantity = 45,
                totalReserved = 3,
                availableQuantity = 42,
                isLowStock = false,
                minCostMinor = 85_000L,
                maxCostMinor = 95_000L
            ),
            StockItemOverview(
                productId = "p-2",
                categoryId = "cat-1",
                variantSkus = "SKU-ORT-L",
                productNameEn = "Orthopedic Heel Cushion",
                productNameBn = "অর্থোপেডিক হিল কুশন",
                baseSku = "4CT-OHC-004",
                categoryNameEn = "Foot Care",
                categoryNameBn = "ফুট কেয়ার",
                unit = "PCS",
                minStockAlert = 15,
                totalQuantity = 8,
                totalReserved = 0,
                availableQuantity = 8,
                isLowStock = true,
                minCostMinor = 18_000L,
                maxCostMinor = 18_000L
            ),
            StockItemOverview(
                productId = "p-3",
                categoryId = "cat-2",
                variantSkus = null,
                productNameEn = "Silicone Arch Support",
                productNameBn = "সিলিকন আর্চ সাপোর্ট",
                baseSku = "4CT-SAS-007",
                categoryNameEn = "Accessories",
                categoryNameBn = "অ্যাকসেসরিজ",
                unit = "PAIR",
                minStockAlert = 10,
                totalQuantity = 0,
                totalReserved = 0,
                availableQuantity = 0,
                isLowStock = true,
                minCostMinor = 22_000L,
                maxCostMinor = 22_000L
            )
        )
        val inventoryState = InventoryUiState(
            stockItems = stockItems,
            lowStockItems = stockItems.filter { it.isLowStock },
            language = AppLanguage.BANGLA,
            currency = CurrencyCode.BDT,
            totalInventoryQuantity = 1093,
            totalSellableStock = 1085,
            totalDamagedStock = 8,
            totalInventoryValueMinor = 248_526_000L,
            canViewCost = true
        )

        val customers = listOf(
            Customer("c-1", "CUST-9668", "Hasan Mojumdar", "01866482142", address = "Dhaka", creditLimitMinor = 5_000_000L, outstandingBalanceMinor = 3_508_000L),
            Customer("c-2", "CUST-1060", "Jahangir Traders", "01758967461", address = "Chattogram", creditLimitMinor = 1_000_000L, outstandingBalanceMinor = 1_450_000L),
            Customer("c-3", "CUST-2044", "Karim Enterprise", "01711002233", address = "Sylhet", creditLimitMinor = 3_000_000L, outstandingBalanceMinor = -520_000L),
            Customer("c-4", "CUST-3099", "Salam Traders", "01911223344", address = "Khulna", creditLimitMinor = 1_500_000L, outstandingBalanceMinor = 0L)
        )
        val customerMetrics = listOf(
            CustomerLedgerCardMetrics(customers[0], "HM", 13_800_000L, 10_292_000L, 0L, 0L, 3_508_000L, 0L, 3_508_000L, 5_000_000L, false, CustomerAccountStatus.DUE, 4),
            CustomerLedgerCardMetrics(customers[1], "JT", 5_890_000L, 4_440_000L, 0L, 0L, 1_450_000L, 0L, 1_450_000L, 1_000_000L, true, CustomerAccountStatus.DUE, 3),
            CustomerLedgerCardMetrics(customers[2], "KE", 4_000_000L, 4_520_000L, 0L, 0L, 0L, 520_000L, -520_000L, 3_000_000L, false, CustomerAccountStatus.ADVANCE_CREDIT, 1),
            CustomerLedgerCardMetrics(customers[3], "ST", 2_500_000L, 2_500_000L, 0L, 0L, 0L, 0L, 0L, 1_500_000L, false, CustomerAccountStatus.SETTLED, 1)
        )
        val ledgerSummary = CustomerLedgerDirectorySummary(
            totalCustomers = 128,
            totalOutstandingDueMinor = 4_958_000L,
            totalCustomerCreditMinor = 520_000L,
            dueCustomerCount = 2,
            settledCustomerCount = 1,
            creditCustomerCount = 1
        )
        val salesTabs = listOf(
            "বিক্রয় চালান" to Icons.Outlined.ReceiptLong,
            "গ্রাহক ও লেজার" to Icons.Outlined.Groups,
            "পেমেন্ট" to Icons.Outlined.Payments,
            "ফেরত" to Icons.Outlined.Replay,
            "রিপোর্ট" to Icons.Outlined.Assessment
        )

        var currentPreset by mutableStateOf(ThemePreset.ROYAL_PURPLE)
        var isDark by mutableStateOf(false)
        var screenIndex by mutableIntStateOf(0)

        compose.setContent {
            val baseConfig = LocalConfiguration.current
            val baseContext = LocalContext.current
            val localizedConfig = remember(baseConfig) {
                Configuration(baseConfig).apply { setLocale(AppLanguage.BANGLA.locale) }
            }
            val localizedContext = remember(baseContext) {
                baseContext.createConfigurationContext(localizedConfig)
            }

            CompositionLocalProvider(
                LocalConfiguration provides localizedConfig,
                LocalContext provides localizedContext,
                LocalERPOnNavigate provides {}
            ) {
                AdvanceErpTheme(
                    darkTheme = isDark,
                    themePreset = currentPreset
                ) {
                    when (screenIndex) {
                        0 -> Scaffold(
                            topBar = {
                                ERPTopBar(
                                    title = "ADVANCE ERP",
                                    subtitle = "TUKTAK BD",
                                    currentLanguage = AppLanguage.BANGLA,
                                    onOpenDrawer = {},
                                    onToggleLanguage = {}
                                )
                            },
                            bottomBar = { ERPBottomNavigation("dashboard", {}, language = AppLanguage.BANGLA) }
                        ) { padding ->
                            DashboardContent(
                                state = dashboardUiState,
                                onSelectPreviousDay = {},
                                onSelectNextDay = {},
                                onSelectToday = {},
                                onSelectDate = {},
                                onGenerateDailySnapshotPdf = {},
                                onGenerateMonthlyPerformancePdf = {},
                                onClearGeneratedPdf = {},
                                onNavigateToAddProduct = {},
                                onNavigateToImports = {},
                                onNavigateToSales = {},
                                onNavigateToTransactions = {},
                                onNavigateToLedger = {},
                                modifier = Modifier.padding(padding)
                            )
                        }

                        1 -> PoReferenceTheme {
                            Scaffold(
                                topBar = {
                                    ERPTopBar(
                                        title = "ADVANCE ERP",
                                        subtitle = "ক্রয় ও আমদানি",
                                        currentLanguage = AppLanguage.BANGLA,
                                        onOpenDrawer = {},
                                        onToggleLanguage = {}
                                    )
                                },
                                bottomBar = { ERPBottomNavigation("purchases", {}, language = AppLanguage.BANGLA) }
                            ) { padding ->
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(padding)
                                        .padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(vertical = 12.dp)
                                ) {
                                    poReferenceListItems(
                                        orders = purchaseOrders,
                                        suppliers = suppliers,
                                        visibleOrders = purchaseOrders,
                                        language = AppLanguage.BANGLA,
                                        query = "",
                                        status = null,
                                        supplierFilter = null,
                                        onQuery = {},
                                        onStatus = {},
                                        onSupplier = {},
                                        onCreate = {},
                                        onPayment = {},
                                        onOpen = {}
                                    )
                                }
                            }
                        }

                        2 -> Scaffold(
                            topBar = {
                                ERPTopBar(
                                    title = "ADVANCE ERP",
                                    subtitle = "মজুদ ও ইনভেন্টরি",
                                    currentLanguage = AppLanguage.BANGLA,
                                    onOpenDrawer = {},
                                    onToggleLanguage = {}
                                )
                            },
                            bottomBar = { ERPBottomNavigation("inventory", {}, language = AppLanguage.BANGLA) },
                            floatingActionButton = {
                                FloatingActionButton(
                                    onClick = {},
                                    containerColor = PrimaryPurple,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    shape = CircleShape,
                                    modifier = Modifier.size(ErpTheme.design.fabSize)
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null)
                                }
                            }
                        ) { padding ->
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(padding)
                                    .padding(horizontal = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 8.dp)
                            ) {
                                item {
                                    CompactInventorySummary(
                                        state = inventoryState,
                                        isExpanded = true,
                                        onToggleExpand = {}
                                    )
                                }
                                items(stockItems, key = { it.productId }) { item ->
                                    CompactStockProductCard(
                                        item = item,
                                        language = AppLanguage.BANGLA,
                                        canViewCost = true,
                                        onClick = {}
                                    )
                                }
                            }
                        }

                        3 -> Scaffold(
                            bottomBar = { ERPBottomNavigation("sales", {}, language = AppLanguage.BANGLA) },
                            floatingActionButton = {
                                SalesAddCustomerFab(isBangla = true, onClick = {})
                            }
                        ) { padding ->
                            Column(modifier = Modifier.padding(padding)) {
                                SalesIntegratedTopSection(
                                    companyName = "TUKTAK BD",
                                    businessProfile = BusinessProfile(
                                        companyName = "TUKTAK BD",
                                        phone = "01700000000",
                                        address = "Dhaka",
                                        tagline = "Your Trusted Sourcing & Wholesale Partner"
                                    ),
                                    selectedTabIndex = 1,
                                    tabs = salesTabs,
                                    dueAlertCount = 2,
                                    isBangla = true,
                                    onOpenDrawer = {},
                                    onToggleLanguage = {},
                                    onDueAlertsClick = {},
                                    onSmartCommClick = {},
                                    onSelectTab = {}
                                )
                                SalesCustomersLedgerTabContent(
                                    metrics = customerMetrics,
                                    summary = ledgerSummary,
                                    searchQuery = "",
                                    filterState = CustomerLedgerFilterState(),
                                    isBangla = true,
                                    onSearchChange = {},
                                    onFilterStateChange = {},
                                    onDialPhone = {},
                                    onOpenWhatsApp = {},
                                    onOpenStatement = {},
                                    onViewLedger = {},
                                    onCollectDue = {},
                                    onSendReminder = {},
                                    onEditCustomer = {},
                                    onUpdatePhoto = {},
                                    onAddNewCustomer = {}
                                )
                            }
                        }

                        else -> Scaffold(
                            topBar = {
                                ERPTopBar(
                                    title = "ADVANCE ERP",
                                    subtitle = "আরও মডিউল",
                                    currentLanguage = AppLanguage.BANGLA,
                                    onOpenDrawer = {},
                                    onToggleLanguage = {}
                                )
                            },
                            bottomBar = { ERPBottomNavigation("more", {}, language = AppLanguage.BANGLA) }
                        ) { padding ->
                            MoreHubScreen(
                                onNavigate = {},
                                modifier = Modifier.padding(padding)
                            )
                        }
                    }
                }
            }
        }

        val screens = listOf(
            0 to "01_dashboard",
            1 to "02_purchase",
            2 to "03_inventory",
            3 to "04_sales",
            4 to "05_more"
        )
        var capturedCount = 0
        ThemePreset.entries.forEach { preset ->
            listOf(false, true).forEach { darkMode ->
                val modeSlug = if (darkMode) "dark" else "light"
                screens.forEach { (idx, screenSlug) ->
                    compose.runOnIdle {
                        currentPreset = preset
                        isDark = darkMode
                        screenIndex = idx
                    }
                    compose.waitForIdle()
                    capturePng("${preset.id}_${modeSlug}_${screenSlug}.png")
                    capturedCount++
                }
            }
        }
        assertEquals(60, capturedCount)
    }

    @Test
    fun themeStudioGridLivePreviewApplyAndResetVerify() {
        val repository = InMemoryThemeRepository()
        val themeManager = ThemeManager(repository)
        val viewModel = ThemeViewModel(themeManager)

        compose.setContent {
            val savedPrefs by themeManager.savedPreferences.collectAsState()
            val darkTheme = when (savedPrefs.appearanceMode) {
                AppearanceMode.DARK -> true
                AppearanceMode.LIGHT, AppearanceMode.SYSTEM -> false
            }
            AdvanceErpTheme(
                darkTheme = darkTheme,
                themePreset = savedPrefs.preset
            ) {
                ThemeStudioScreen(
                    onNavigateBack = {},
                    viewModel = viewModel,
                    language = AppLanguage.BANGLA
                )
            }
        }

        fun scrollToAndClick(tag: String) {
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(tag))
            compose.onNodeWithTag(tag).performClick()
            compose.waitForIdle()
        }

        // 1. Default Royal Purple state
        compose.onNodeWithTag("studio_apply_theme_btn").assertExists()
        capturePng("studio_01_royal_purple_default_light.png")

        // 2. Preview Ocean Teal BEFORE Apply -> saved preset must remain ROYAL_PURPLE
        scrollToAndClick("theme_card_ocean_teal")
        assertEquals(ThemePreset.ROYAL_PURPLE, themeManager.savedPreferences.value.preset)
        scrollToAndClick("studio_preview_tab_sales")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("studio_live_preview_surface"))
        compose.waitForIdle()
        capturePng("studio_02_ocean_teal_live_preview_before_apply.png")

        // 3. Apply Ocean Teal
        compose.onNodeWithTag("studio_apply_theme_btn").performClick()
        compose.waitUntil(5_000) {
            themeManager.savedPreferences.value.preset == ThemePreset.OCEAN_TEAL
        }
        capturePng("studio_03_ocean_teal_applied_light.png")

        // 4. Select Champagne Gold and Apply
        scrollToAndClick("theme_card_champagne_gold")
        compose.onNodeWithTag("studio_apply_theme_btn").performClick()
        compose.waitUntil(5_000) {
            themeManager.savedPreferences.value.preset == ThemePreset.CHAMPAGNE_GOLD
        }
        capturePng("studio_04_champagne_gold_applied_light.png")

        // 5. Switch to Dark mode + Graphite and Apply
        scrollToAndClick("studio_mode_dark")
        scrollToAndClick("theme_card_graphite")
        compose.onNodeWithTag("studio_apply_theme_btn").performClick()
        compose.waitUntil(5_000) {
            themeManager.savedPreferences.value.preset == ThemePreset.GRAPHITE &&
                themeManager.savedPreferences.value.appearanceMode == AppearanceMode.DARK
        }
        capturePng("studio_05_graphite_applied_dark.png")

        // 6. Select Sage Green in Dark mode and Apply
        scrollToAndClick("theme_card_sage_green")
        compose.onNodeWithTag("studio_apply_theme_btn").performClick()
        compose.waitUntil(5_000) {
            themeManager.savedPreferences.value.preset == ThemePreset.SAGE_GREEN &&
                themeManager.savedPreferences.value.appearanceMode == AppearanceMode.DARK
        }
        capturePng("studio_06_sage_green_applied_dark.png")

        // 7. Reset to Default -> Royal Purple + System
        compose.onNodeWithTag("studio_reset_default_btn").performClick()
        compose.waitUntil(5_000) {
            themeManager.savedPreferences.value.preset == ThemePreset.ROYAL_PURPLE &&
                themeManager.savedPreferences.value.appearanceMode == AppearanceMode.SYSTEM
        }
    }

    private class InMemoryThemeRepository : ThemeRepository {
        private val state = MutableStateFlow(ThemePreferences.DEFAULT)
        override val themePreferences: Flow<ThemePreferences> = state.asStateFlow()

        override suspend fun setThemePreset(preset: ThemePreset) {
            state.value = state.value.copy(preset = preset)
        }

        override suspend fun setAppearanceMode(mode: AppearanceMode) {
            state.value = state.value.copy(appearanceMode = mode)
        }

        override suspend fun applyTheme(preset: ThemePreset, appearanceMode: AppearanceMode) {
            state.value = ThemePreferences(preset = preset, appearanceMode = appearanceMode)
        }

        override suspend fun resetToDefault() {
            state.value = ThemePreferences.DEFAULT
        }
    }
}
