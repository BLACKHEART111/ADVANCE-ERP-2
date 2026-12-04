package com.pocketdev.advance_erp

import android.app.ActivityManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.ContactPage
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.window.DialogWindowProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketdev.advance_erp.core.designsystem.*
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.model.Money
import com.pocketdev.advance_erp.core.util.EditorDraftStore
import com.pocketdev.advance_erp.data.dao.ProductWithDetails
import com.pocketdev.advance_erp.data.entity.*
import com.pocketdev.advance_erp.domain.repository.DashboardSummary
import com.pocketdev.advance_erp.domain.repository.DateWiseMetrics
import com.pocketdev.advance_erp.domain.repository.HistoricalClosingBalances
import com.pocketdev.advance_erp.feature.dashboard.DashboardContent
import com.pocketdev.advance_erp.feature.dashboard.DashboardUiState
import com.pocketdev.advance_erp.feature.imports.CreatePurchaseOrderDialog
import com.pocketdev.advance_erp.feature.more.MoreHubScreen
import com.pocketdev.advance_erp.feature.product.ProductDetailDialog
import com.pocketdev.advance_erp.feature.sales.CustomerAccountStatus
import com.pocketdev.advance_erp.feature.sales.CustomerLedgerCardMetrics
import com.pocketdev.advance_erp.feature.sales.CustomerLedgerDirectorySummary
import com.pocketdev.advance_erp.feature.sales.CustomerLedgerFilterState
import com.pocketdev.advance_erp.feature.sales.SalesAddCustomerFab
import com.pocketdev.advance_erp.feature.sales.SalesCustomersLedgerTabContent
import com.pocketdev.advance_erp.feature.sales.SalesIntegratedTopSection
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class PremiumUiRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun purchaseNavigationIsSelectedForShipmentAndAccountsRemainInMore() {
        compose.setContent {
            AdvanceErpTheme(darkTheme = true) { ERPBottomNavigation("shipments", {}) }
        }
        compose.onAllNodes(isSelectable()).assertCountEquals(5)
        compose.onAllNodes(isSelected()).assertCountEquals(1)
        assertTrue(BottomNavDestination.PURCHASES.contains("shipments"))
        assertTrue(BottomNavDestination.MORE.contains("accounts"))
        assertFalse(BottomNavDestination.MORE.contains("purchases"))
    }

    @Test fun moreHubShowsEveryModuleAndOpensItsRealRoute() {
        var openedRoute: String? = null
        compose.setContent {
            AdvanceErpTheme(darkTheme = false) {
                MoreHubScreen(onNavigate = { openedRoute = it })
            }
        }
        val strings = compose.activity.resources
        val modules = listOf(
            R.string.nav_products to "products",
            R.string.nav_import_management to "import_management",
            R.string.nav_purchases to "purchases",
            R.string.nav_shipments to "shipments",
            R.string.nav_customers to "customers",
            R.string.nav_suppliers to "suppliers",
            R.string.accounts_ledger to "accounts",
            R.string.nav_reports to "reports",
            R.string.nav_settings to "settings"
        )
        modules.forEach { (id, route) ->
            val label = strings.getString(id)
            compose.onNode(hasScrollToNodeAction())
                .performScrollToNode(hasText(label))
            val card = compose.onNodeWithText(label, useUnmergedTree = true)
            card.assertExists().performClick()
            compose.runOnIdle { assertEquals(route, openedRoute) }
        }
        compose.onNodeWithText(strings.getString(R.string.nav_ledger), useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test fun incompletePurchaseDraftSurvivesRecreationAndExplicitSave() {
        val restoration = StateRestorationTester(compose)
        var visible by mutableStateOf(true)
        val context = compose.activity
        val store = EditorDraftStore(context)
        // Unique order ID: tests never read/write the user's purchase:new buffer.
        val order = PurchaseOrder("premium-test", "PO-TEST", "s", currency = "CNY", exchangeRateToBdt = "17.00")
        val key = "purchase:premium-test"
        store.remove(key)
        try {
            restoration.setContent {
                AdvanceErpTheme(darkTheme = true) {
                    if (visible) CreatePurchaseOrderDialog(
                        suppliers = listOf(Supplier("s", "S", "TEST SUPPLIER", phone = "", address = "")),
                        products = emptyList(), editingOrder = order,
                        onDismiss = { visible = false }, onSavePo = { _,_,_,_,_,_,_,_,_,_,_,_,_,_,_,_ -> fail("Editor draft must not post an order") }
                    )
                }
            }
            fun scrollToExchangeRate() {
                // The editor is a lazy vertical form. After state restoration the saved
                // scroll offset returns to the top, so bring the tagged field back into
                // composition before asserting its value.
                compose.onNodeWithTag("po_exchange_rate", useUnmergedTree = true).performScrollTo()
                compose.waitForIdle()
            }
            scrollToExchangeRate()
            compose.onNodeWithTag("po_exchange_rate", useUnmergedTree = true)
                .performTextReplacement("18.25")
            restoration.emulateSavedInstanceStateRestore()
            scrollToExchangeRate()
            compose.onNodeWithTag("po_exchange_rate", useUnmergedTree = true)
                .assertTextContains("18.25")
            compose.onNodeWithContentDescription("Close").performClick()
            compose.onNodeWithText("Save your changes?").assertExists()
            compose.onNodeWithText("Continue editing").performClick()
            compose.onNodeWithTag("po_exchange_rate", useUnmergedTree = true)
                .assertTextContains("18.25")
            compose.onNodeWithContentDescription("Close").performClick()
            compose.onNodeWithText("Save draft").performClick()
            compose.waitUntil(5000) { !visible }
            assertEquals("18.25", store.read(key)!!.getString("rate"))
            compose.runOnIdle { visible = true }
            compose.onNodeWithText("Resumed saved draft").assertExists()
            scrollToExchangeRate()
            compose.onNodeWithTag("po_exchange_rate", useUnmergedTree = true)
                .assertTextContains("18.25")
        } finally { store.remove(key) }
    }

    @Test fun dashboardBusinessOverviewBelowDateSelectorAndFabMenuNavigates() {
        val selectedDate = 1_795_142_400_000L
        val baseSummary = DashboardSummary(
            todaysSales = Money.ofMinor(50_000L, CurrencyCode.BDT),
            totalReceivable = Money.ofMinor(25_000L, CurrencyCode.BDT),
            totalPayable = Money.ofMinor(10_000L, CurrencyCode.BDT),
            stockValuation = Money.ofMinor(120_000L, CurrencyCode.BDT),
            productCount = 12,
            lowStockCount = 2,
            customerCount = 8,
            supplierCount = 5,
            recentTransactions = emptyList(),
            isLiveDatabaseData = true,
            dateWiseMetrics = DateWiseMetrics(
                selectedDateMillis = selectedDate,
                totalSales = Money.ofMinor(50_000L, CurrencyCode.BDT),
                totalPurchases = Money.ofMinor(30_000L, CurrencyCode.BDT),
                totalCollections = Money.ofMinor(20_000L, CurrencyCode.BDT),
                totalPayments = Money.ofMinor(10_000L, CurrencyCode.BDT),
                totalExpenses = Money.ofMinor(5_000L, CurrencyCode.BDT),
                totalReturns = Money.ofMinor(0L, CurrencyCode.BDT),
                stockInUnits = 15,
                stockOutUnits = 5,
                netCashFlow = Money.ofMinor(10_000L, CurrencyCode.BDT),
                dailyGrossProfit = Money.ofMinor(15_000L, CurrencyCode.BDT),
                transactionCount = 3
            ),
            closingBalances = HistoricalClosingBalances(
                asOfDateMillis = selectedDate,
                closingCashBank = Money.ofMinor(100_000L, CurrencyCode.BDT),
                customerOutstanding = Money.ofMinor(25_000L, CurrencyCode.BDT),
                supplierOutstanding = Money.ofMinor(10_000L, CurrencyCode.BDT),
                inventoryValuation = Money.ofMinor(120_000L, CurrencyCode.BDT)
            )
        )

        var currentLanguage by mutableStateOf(AppLanguage.BANGLA)
        var poClicks = 0
        var salesClicks = 0
        var addProductClicks = 0
        var ledgerClicks = 0
        var prevDayClicks = 0
        var nextDayClicks = 0
        var todayClicks = 0
        var dailyPdfClicks = 0
        var monthlyPdfClicks = 0

        compose.setContent {
            val baseConfig = LocalConfiguration.current
            val baseContext = LocalContext.current
            val localizedConfig = remember(currentLanguage, baseConfig) {
                Configuration(baseConfig).apply { setLocale(currentLanguage.locale) }
            }
            val localizedContext = remember(currentLanguage, baseContext) {
                baseContext.createConfigurationContext(localizedConfig)
            }
            val uiState = remember(currentLanguage) {
                DashboardUiState(
                    summary = baseSummary,
                    selectedDateMillis = selectedDate,
                    language = currentLanguage,
                    currency = CurrencyCode.BDT,
                    canViewProfit = true,
                    isLoading = false
                )
            }

            CompositionLocalProvider(
                LocalConfiguration provides localizedConfig,
                LocalContext provides localizedContext
            ) {
                AdvanceErpTheme(darkTheme = false) {
                    Scaffold(
                        topBar = {
                            ERPTopBar(
                                title = stringResource(R.string.nav_dashboard),
                                subtitle = "My Business",
                                currentLanguage = currentLanguage,
                                onOpenDrawer = {},
                                onToggleLanguage = {
                                    currentLanguage = if (currentLanguage == AppLanguage.BANGLA) {
                                        AppLanguage.ENGLISH
                                    } else {
                                        AppLanguage.BANGLA
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            ERPBottomNavigation(
                                currentRoute = "dashboard",
                                onNavigate = {},
                                modifier = Modifier.testTag("dashboard_test_bottom_nav")
                            )
                        }
                    ) { padding ->
                        DashboardContent(
                            state = uiState,
                            onSelectPreviousDay = { prevDayClicks++ },
                            onSelectNextDay = { nextDayClicks++ },
                            onSelectToday = { todayClicks++ },
                            onSelectDate = {},
                            onGenerateDailySnapshotPdf = { dailyPdfClicks++ },
                            onGenerateMonthlyPerformancePdf = { monthlyPdfClicks++ },
                            onClearGeneratedPdf = {},
                            onNavigateToAddProduct = { addProductClicks++ },
                            onNavigateToImports = { poClicks++ },
                            onNavigateToSales = { salesClicks++ },
                            onNavigateToTransactions = {},
                            onNavigateToLedger = { ledgerClicks++ },
                            modifier = Modifier.padding(padding)
                        )
                    }
                }
            }
        }

        fun saveScreenCapture(fileName: String) {
            compose.waitForIdle()
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
            File(dir, fileName).outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bitmap.recycle()
        }

        val activity = compose.activity
        compose.onAllNodesWithText("ব্যবসায়িক পর্যালোচনা").assertCountEquals(1)

        // Old top quick action buttons are removed
        compose.onNodeWithText("ক্রয়াদেশ").assertDoesNotExist()
        compose.onNodeWithText("নতুন বিক্রয়").assertDoesNotExist()
        compose.onNodeWithText("পণ্য যোগ").assertDoesNotExist()
        compose.onNodeWithText("লেজার").assertDoesNotExist()

        // Vertical order: Date Selector -> Business Overview -> Daily Business Information
        val dateBounds = compose.onNodeWithTag("dashboard_date_selector").fetchSemanticsNode().boundsInRoot
        val overviewBounds = compose.onNodeWithTag("dashboard_business_overview").fetchSemanticsNode().boundsInRoot
        val dailyMetricsBounds = compose.onNodeWithTag("dashboard_daily_metrics").fetchSemanticsNode().boundsInRoot
        assertTrue("Business Overview must sit below Date Selector", dateBounds.bottom <= overviewBounds.top)
        assertTrue("Daily Business Information must sit below Business Overview", overviewBounds.bottom <= dailyMetricsBounds.top)

        // All four Business Overview metrics render
        compose.onNodeWithText("পণ্যসমূহ").assertExists()
        compose.onNodeWithText("স্বল্প মজুদের পণ্য").assertExists()
        compose.onNodeWithText("গ্রাহকবৃন্দ").assertExists()
        compose.onNodeWithText("সরবরাহকারীগণ").assertExists()
        compose.onNodeWithText("১২").assertExists()
        compose.onNodeWithText("২").assertExists()
        compose.onNodeWithText("৮").assertExists()
        compose.onNodeWithText("৫").assertExists()

        // FAB does not overlap Bottom Navigation
        val fabBounds = compose.onNodeWithTag("dashboard_fab_main").fetchSemanticsNode().boundsInRoot
        val bottomNavBounds = compose.onNodeWithTag("dashboard_test_bottom_nav").fetchSemanticsNode().boundsInRoot
        assertTrue("FAB must sit above Bottom Navigation", fabBounds.bottom <= bottomNavBounds.top)

        val fabItemSpecs = listOf(
            Triple("dashboard_fab_action_po", "ক্রয় আদেশ", { poClicks }),
            Triple("dashboard_fab_action_sales", "বিক্রয়", { salesClicks }),
            Triple("dashboard_fab_action_add_product", "নতুন পণ্য", { addProductClicks }),
            Triple("dashboard_fab_action_ledger", "লেজার", { ledgerClicks })
        )

        // Collapsed initially — capture unobstructed screenshot
        compose.onNodeWithTag("dashboard_fab_menu").assertDoesNotExist()
        fabItemSpecs.forEach { (tag, _, _) ->
            compose.onNodeWithTag(tag).assertDoesNotExist()
        }
        saveScreenCapture("dashboard_fab_collapsed.png")

        // Expand FAB — capture unobstructed screenshot, then collapse by tapping "+" again
        compose.onNodeWithContentDescription("Quick Actions").performClick()
        compose.onNodeWithTag("dashboard_fab_menu").assertExists()
        fabItemSpecs.forEach { (tag, label, _) ->
            compose.onNodeWithTag(tag).assertExists().assertTextEquals(label)
        }
        saveScreenCapture("dashboard_fab_expanded.png")
        compose.onNodeWithContentDescription("Quick Actions").performClick()
        compose.onNodeWithTag("dashboard_fab_menu").assertDoesNotExist()

        // Expand FAB and collapse via outside scrim tap
        compose.onNodeWithContentDescription("Quick Actions").performClick()
        compose.onNodeWithTag("dashboard_fab_menu").assertExists()
        compose.onNodeWithTag("dashboard_fab_scrim").performClick()
        compose.onNodeWithTag("dashboard_fab_menu").assertDoesNotExist()

        // Expand FAB and collapse via Back button
        compose.onNodeWithContentDescription("Quick Actions").performClick()
        compose.onNodeWithTag("dashboard_fab_menu").assertExists()
        compose.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("dashboard_fab_menu").assertDoesNotExist()

        // Verify all four FAB menu actions collapse menu and invoke callbacks
        fabItemSpecs.forEach { (tag, label, counter) ->
            compose.onNodeWithContentDescription("Quick Actions").performClick()
            compose.onNodeWithTag(tag).assertTextEquals(label).performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("dashboard_fab_menu").assertDoesNotExist()
            assertEquals("Callback for $label must trigger once", 1, counter())
        }

        // Verify Date Selector controls & ERPCalendar toggle
        compose.onNodeWithContentDescription("Prev Day").performClick()
        compose.onNodeWithContentDescription("Next Day").performClick()
        compose.onNodeWithText("আজ").performClick()
        assertEquals(1, prevDayClicks)
        assertEquals(1, nextDayClicks)
        assertEquals(1, todayClicks)

        compose.onNode(hasText("তারিখ:", substring = true)).performClick()
        compose.onNodeWithText("রবি").assertExists()
        compose.onNode(hasText("তারিখ:", substring = true)).performClick()
        compose.onNodeWithText("রবি").assertDoesNotExist()

        // Scroll through remaining sections (Inventory Summary, Report Actions, Closing Position, Recent Transactions)
        compose.onNodeWithTag("dashboard_scroll_list").performScrollToIndex(2)
        compose.onNodeWithText("স্টক ইন").assertExists()
        compose.onNodeWithText("স্টক আউট").assertExists()
        compose.onNodeWithText("লেনদেন সংখ্যা").assertExists()

        compose.onNodeWithTag("dashboard_scroll_list").performScrollToIndex(3)
        compose.onNodeWithText("দৈনিক পিডিএফ চিত্র").performClick()
        compose.onNodeWithText("মাসিক রিপোর্ট").performClick()
        assertEquals(1, dailyPdfClicks)
        assertEquals(1, monthlyPdfClicks)

        compose.onNodeWithTag("dashboard_scroll_list").performScrollToIndex(4)
        compose.onNodeWithTag("dashboard_closing_position_header").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("সমাপনী নগদ ও ব্যাংক").assertExists()
        compose.onNodeWithText("গ্রাহক বকেয়া (পাওনা)").assertExists()
        compose.onNodeWithText("সরবরাহকারী দেনা").assertExists()
        compose.onNodeWithText("মজুদ সম্পদ মূল্যায়ন").assertExists()

        compose.onNodeWithTag("dashboard_scroll_list").performScrollToIndex(5)
        compose.onNodeWithText("এই তারিখে কোনো লেনদেন নেই").assertExists()
        compose.onNodeWithTag("dashboard_fab_main").assertIsDisplayed()

        // Toggle language to English and verify section order remains intact
        compose.onNodeWithContentDescription("Language").performClick()
        compose.onNodeWithTag("dashboard_scroll_list").performScrollToIndex(0)
        compose.waitForIdle()
        compose.onAllNodesWithText("Business Overview").assertCountEquals(1)
        val enDateBounds = compose.onNodeWithTag("dashboard_date_selector").fetchSemanticsNode().boundsInRoot
        val enOverviewBounds = compose.onNodeWithTag("dashboard_business_overview").fetchSemanticsNode().boundsInRoot
        val enDailyMetricsBounds = compose.onNodeWithTag("dashboard_daily_metrics").fetchSemanticsNode().boundsInRoot
        assertTrue("English Business Overview must sit below Date Selector", enDateBounds.bottom <= enOverviewBounds.top)
        assertTrue("English Daily Metrics must sit below Business Overview", enOverviewBounds.bottom <= enDailyMetricsBounds.top)
    }

    @Test fun productDetailDialogEqualPriceBoxHeightsAndCollapsibleCodes() {
        val product = ProductWithDetails(
            id = "prod-doc-1",
            categoryId = "cat-1",
            categoryNameEn = "SHOES ACCESSORIES",
            categoryNameBn = "SHOES ACCESSORIES",
            nameEn = "DOCTOR INSOLE",
            nameBn = "DOCTOR INSOLE",
            baseSku = "SAB-DOC-001",
            barcode = "200389661276",
            qrCode = "ADV-ERP|PRODUCT|prod-doc-1|SAB-DOC-001",
            description = null,
            unit = "PCS",
            purchasePriceMinor = 0L,
            sellingPriceMinor = 0L,
            minStockAlert = 5,
            isActive = true,
            createdAt = 0L,
            totalStock = 0,
            variantCount = 2
        )
        val variants = listOf("S", "M").map { size ->
            ProductVariant(
                id = "var-$size",
                productId = "prod-doc-1",
                sku = "SAB-DOC-001-$size",
                color = "MASTER",
                size = size,
                variantPriceMinor = 0L,
                variantCostMinor = 0L
            )
        }

        compose.setContent {
            val baseConfig = LocalConfiguration.current
            val baseContext = LocalContext.current
            val localizedConfig = remember(baseConfig) {
                Configuration(baseConfig).apply { setLocale(AppLanguage.BANGLA.locale) }
            }
            val localizedContext = remember(baseContext, localizedConfig) {
                baseContext.createConfigurationContext(localizedConfig)
            }
            CompositionLocalProvider(
                LocalConfiguration provides localizedConfig,
                LocalContext provides localizedContext
            ) {
                AdvanceErpTheme(darkTheme = false) {
                    ProductDetailDialog(
                        product = product,
                        variants = variants,
                        language = AppLanguage.BANGLA,
                        currency = CurrencyCode.BDT,
                        canViewCost = true,
                        onViewCostHistory = {},
                        onPrintLabels = { _, _ -> },
                        onEditProduct = {},
                        onDeleteProduct = {},
                        onDismiss = {}
                    )
                }
            }
        }

        fun captureDialog(fileName: String) {
            compose.waitForIdle()
            compose.runOnIdle {
                val activity = compose.activity
                activity.getSystemService(ActivityManager::class.java).appTasks
                    .firstOrNull { it.taskInfo?.taskId == activity.taskId }?.moveToFront()
            }
            fun findWindow(view: View): Window? {
                if (view is DialogWindowProvider) return view.window
                if (view is ViewGroup) {
                    for (index in 0 until view.childCount) {
                        findWindow(view.getChildAt(index))?.let { return it }
                    }
                }
                return null
            }
            fun copyVisibleDialog(): Bitmap? {
                val ready = CountDownLatch(1)
                var bitmap: Bitmap? = null
                var copyResult = PixelCopy.ERROR_SOURCE_NO_DATA
                compose.runOnIdle {
                    val window = WindowInspector.getGlobalWindowViews()
                        .mapNotNull { findWindow(it) }
                        .lastOrNull {
                            val decor = it.decorView
                            decor.isAttachedToWindow && decor.isShown && decor.width > 0 && decor.height > 0
                        }
                    if (window == null) {
                        ready.countDown()
                        return@runOnIdle
                    }
                    val decor = window.decorView
                    val image = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
                    bitmap = image
                    try {
                        PixelCopy.request(window, image, { result ->
                            copyResult = result
                            ready.countDown()
                        }, Handler(Looper.getMainLooper()))
                    } catch (_: IllegalArgumentException) {
                        ready.countDown()
                    }
                }
                assertTrue("Dialog PixelCopy timed out", ready.await(5, TimeUnit.SECONDS))
                if (copyResult == PixelCopy.SUCCESS) return bitmap
                bitmap?.recycle()
                return null
            }
            val bitmap = requireNotNull((1..8).firstNotNullOfOrNull {
                SystemClock.sleep(150)
                copyVisibleDialog()
            }) { "ProductDetailDialog had no copyable backing surface" }
            val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
            File(dir, fileName).outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bitmap.recycle()
        }

        // 1. Header deduplication & compact empty image placeholder
        compose.onAllNodesWithText("DOCTOR INSOLE").assertCountEquals(1)
        compose.onNodeWithText("কোনো ছবি যোগ করা হয়নি").assertExists()

        // 2. Equal height Buying and Selling price cards
        val buyBounds = compose.onNodeWithTag("product_detail_buy_card").fetchSemanticsNode().boundsInRoot
        val sellBounds = compose.onNodeWithTag("product_detail_sell_card").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Buying and Selling price cards must have equal height (buy=${buyBounds.height}, sell=${sellBounds.height})",
            abs(buyBounds.height - sellBounds.height) <= 2f
        )

        // 3. Localized cost history subtitle & side-by-side bottom action buttons
        compose.onNodeWithText("ব্যাচ ল্যান্ডেড খরচ, অবশিষ্ট লেয়ার ও সমন্বয় দেখুন").assertExists()
        val closeBounds = compose.onNodeWithText("বন্ধ করুন").fetchSemanticsNode().boundsInRoot
        val printBounds = compose.onNodeWithText("বারকোড ও স্টিকার প্রিন্ট").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Bottom buttons must be side-by-side",
            abs(closeBounds.top - printBounds.top) <= 6f && closeBounds.right <= printBounds.left
        )

        captureDialog("product_detail_top.png")

        // 4. Barcode & QR Code minimized by default with right-aligned Copy & Share
        compose.onNodeWithTag("product_detail_barcode_view").performScrollTo()
        compose.onNodeWithTag("product_detail_qr_view").performScrollTo()
        compose.onNodeWithContentDescription("Expand Barcode").assertExists()
        compose.onNodeWithContentDescription("Collapse Barcode").assertDoesNotExist()
        compose.onNodeWithContentDescription("Expand QR Code").assertExists()
        compose.onNodeWithContentDescription("Collapse QR Code").assertDoesNotExist()

        val barcodeCodeBounds = compose.onNodeWithText("200389661276", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val barcodeCopyBounds = compose.onNodeWithContentDescription("Copy Barcode").fetchSemanticsNode().boundsInRoot
        val barcodeShareBounds = compose.onNodeWithContentDescription("Share Barcode").fetchSemanticsNode().boundsInRoot
        assertTrue("Copy icon must sit to the right of barcode text", barcodeCopyBounds.left >= barcodeCodeBounds.right)
        assertTrue("Share icon must sit to the right of copy icon", barcodeShareBounds.left >= barcodeCopyBounds.right)

        val qrTextBounds = compose.onNodeWithText("ADV-ERP|PRODUCT|prod-doc-1|SAB-DOC-001", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val qrCopyBounds = compose.onNodeWithContentDescription("Copy QR Data").fetchSemanticsNode().boundsInRoot
        val qrShareBounds = compose.onNodeWithContentDescription("Share QR Code").fetchSemanticsNode().boundsInRoot
        assertTrue("Copy icon must sit to the right of QR payload", qrCopyBounds.left >= qrTextBounds.right)
        assertTrue("Share icon must sit to the right of QR copy icon", qrShareBounds.left >= qrCopyBounds.right)

        captureDialog("product_detail_codes_collapsed.png")

        // 5. Expand both Barcode and QR Code on tap, then collapse back on tap
        compose.onNodeWithTag("product_detail_barcode_view").performScrollTo()
        compose.onNodeWithContentDescription("Expand Barcode").performClick()
        compose.onNodeWithContentDescription("Collapse Barcode").assertExists()
        compose.onNodeWithTag("product_detail_qr_view").performScrollTo()
        compose.onNodeWithContentDescription("Expand QR Code").performClick()
        compose.onNodeWithContentDescription("Collapse QR Code").assertExists()
        compose.onNodeWithTag("product_detail_qr_view").performScrollTo()
        captureDialog("product_detail_codes_expanded.png")

        compose.onNodeWithContentDescription("Collapse QR Code").performClick()
        compose.onNodeWithContentDescription("Expand QR Code").assertExists()
        compose.onNodeWithTag("product_detail_barcode_view").performScrollTo()
        compose.onNodeWithContentDescription("Collapse Barcode").performClick()
        compose.onNodeWithContentDescription("Expand Barcode").assertExists()
    }

    @Test fun salesCustomersLedgerCompactTopBarSmartCommAndCardsVerify() {
        val customers = listOf(
            Customer("c1", "CUST-9668", "Hasan Mojumdar", "01866482142", address = "Dhaka", creditLimitMinor = 5_000_000L, outstandingBalanceMinor = 3_508_000L),
            Customer("c2", "CUST-1060", "Jahangir mama", "+8801758967461", address = "Chattogram", creditLimitMinor = 2_000_000L, outstandingBalanceMinor = 1_090_000L),
            Customer("c3", "CUST-2044", "Karim Enterprise", "01711002233", address = "Sylhet", creditLimitMinor = 3_000_000L, outstandingBalanceMinor = -520_000L),
            Customer("c4", "CUST-3099", "Salam Traders", "01911223344", address = "Khulna", creditLimitMinor = 1_500_000L, outstandingBalanceMinor = 0L)
        )
        val metrics = listOf(
            CustomerLedgerCardMetrics(customers[0], "HM", 13_800_000L, 10_292_000L, 0L, 0L, 3_508_000L, 0L, 3_508_000L, 5_000_000L, false, CustomerAccountStatus.DUE, 4),
            CustomerLedgerCardMetrics(customers[1], "JM", 5_890_000L, 4_800_000L, 0L, 0L, 1_090_000L, 0L, 1_090_000L, 2_000_000L, false, CustomerAccountStatus.DUE, 2),
            CustomerLedgerCardMetrics(customers[2], "KE", 4_000_000L, 4_520_000L, 0L, 0L, 0L, 520_000L, -520_000L, 3_000_000L, false, CustomerAccountStatus.ADVANCE_CREDIT, 1),
            CustomerLedgerCardMetrics(customers[3], "ST", 2_500_000L, 2_500_000L, 0L, 0L, 0L, 0L, 0L, 1_500_000L, false, CustomerAccountStatus.SETTLED, 1)
        )
        val summary = CustomerLedgerDirectorySummary(
            totalCustomers = 128,
            totalOutstandingDueMinor = 48_526_000L,
            totalCustomerCreditMinor = 5_200_000L,
            dueCustomerCount = 2,
            settledCustomerCount = 1,
            creditCustomerCount = 1
        )
        var isDark by mutableStateOf(false)
        var isBangla by mutableStateOf(true)
        var smartCommClicks = 0
        var collectDueClicks = 0
        var reminderClicks = 0
        var statementClicks = 0
        var ledgerClicks = 0
        var searchQuery by mutableStateOf("")
        var filterState by mutableStateOf(CustomerLedgerFilterState())

        compose.setContent {
            val lang = if (isBangla) AppLanguage.BANGLA else AppLanguage.ENGLISH
            val baseConfig = LocalConfiguration.current
            val baseContext = LocalContext.current
            val localizedConfig = remember(lang, baseConfig) {
                Configuration(baseConfig).apply { setLocale(lang.locale) }
            }
            val localizedContext = remember(lang, baseContext) {
                baseContext.createConfigurationContext(localizedConfig)
            }
            val tabs = listOf(
                Pair(if (isBangla) "বিক্রয় চালান" else "Invoices", Icons.Outlined.ReceiptLong),
                Pair(if (isBangla) "গ্রাহক ও লেজার" else "Customers", Icons.Outlined.Groups),
                Pair(if (isBangla) "পেমেন্ট ও কালেকশন" else "Payments", Icons.Outlined.Payments),
                Pair(if (isBangla) "বিক্রয় ফেরত" else "Returns", Icons.Outlined.Replay),
                Pair(if (isBangla) "রিপোর্ট ও লাভ" else "Reports", Icons.Outlined.Assessment)
            )
            CompositionLocalProvider(
                LocalConfiguration provides localizedConfig,
                LocalContext provides localizedContext
            ) {
                AdvanceErpTheme(darkTheme = isDark) {
                    Scaffold(
                        bottomBar = { ERPBottomNavigation("sales", {}, language = lang) },
                        floatingActionButton = {
                            SalesAddCustomerFab(isBangla = isBangla, onClick = {})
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
                                tabs = tabs,
                                dueAlertCount = 2,
                                isBangla = isBangla,
                                onOpenDrawer = {},
                                onToggleLanguage = { isBangla = !isBangla },
                                onDueAlertsClick = {},
                                onSmartCommClick = { smartCommClicks++ },
                                onSelectTab = {}
                            )
                            SalesCustomersLedgerTabContent(
                                metrics = metrics,
                                summary = summary,
                                searchQuery = searchQuery,
                                filterState = filterState,
                                isBangla = isBangla,
                                onSearchChange = { searchQuery = it },
                                onFilterStateChange = { filterState = it },
                                onDialPhone = {},
                                onOpenWhatsApp = {},
                                onOpenStatement = { statementClicks++ },
                                onViewLedger = { ledgerClicks++ },
                                onCollectDue = { collectDueClicks++ },
                                onSendReminder = { reminderClicks++ },
                                onEditCustomer = {},
                                onUpdatePhoto = {},
                                onAddNewCustomer = {}
                            )
                        }
                    }
                }
            }
        }

        fun saveCapture(fileName: String) {
            compose.waitForIdle()
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
            File(dir, fileName).outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bitmap.recycle()
        }

        compose.waitForIdle()
        // 1. Dedicated full-width Smart Communication row must be gone
        compose.onAllNodesWithText("স্মার্ট যোগাযোগ / WhatsApp").assertCountEquals(0)

        // 2. Compact top-bar Smart Communication button exists, >= 48dp target, beside language switcher
        val smartBtnNode = compose.onNodeWithTag("sales_smart_communication_btn").assertIsDisplayed()
        val smartBounds = smartBtnNode.fetchSemanticsNode().boundsInRoot
        val langBounds = compose.onNodeWithTag("sales_language_toggle_pill").fetchSemanticsNode().boundsInRoot
        val density = compose.activity.resources.displayMetrics.density
        assertTrue(
            "Smart Communication touch target width must be >= 48dp (was ${smartBounds.width / density}dp)",
            (smartBounds.width / density) >= 47.5f
        )
        assertTrue(
            "Smart Communication touch target height must be >= 48dp (was ${smartBounds.height / density}dp)",
            (smartBounds.height / density) >= 47.5f
        )
        assertTrue(
            "Smart Communication button must sit beside the language switcher (smartRight=${smartBounds.right}, langLeft=${langBounds.left})",
            smartBounds.right <= langBounds.left + 4f && abs(smartBounds.top - langBounds.top) <= 30f * density
        )

        // Capture default BN Light state before triggering click ripple
        saveCapture("after_compact_comm_bn_light.png")

        smartBtnNode.performClick()
        compose.runOnIdle { assertEquals(1, smartCommClicks) }

        // 3. Expand first customer card to inspect & test secondary actions (Collect Due, Due Reminder, Edit)
        compose.onNodeWithTag("sales_customer_expand_CUST-9668").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("sales_customer_expanded_tray_CUST-9668").assertIsDisplayed()
        compose.onNodeWithText("বকেয়া আদায়").assertIsDisplayed()
        compose.onNodeWithText("বকেয়া তাগাদা").assertIsDisplayed()
        saveCapture("after_compact_comm_expanded_bn_light.png")

        compose.onNodeWithText("বকেয়া আদায়").performClick()
        compose.onNodeWithText("বকেয়া তাগাদা").performClick()
        compose.runOnIdle {
            assertEquals(1, collectDueClicks)
            assertEquals(1, reminderClicks)
        }

        // Collapse back before scrolling to Credit & Settled cards
        compose.onNodeWithTag("sales_customer_expand_CUST-9668").performClick()
        compose.waitForIdle()

        // 4. Scroll down to verify Blue Advance Credit & Green Settled customer cards
        compose.onNodeWithTag("sales_customers_lazy_list")
            .performScrollToNode(hasTestTag("sales_customer_card_CUST-3099"))
        compose.waitForIdle()
        compose.onAllNodesWithText("অগ্রিম ক্রেডিট").onFirst().assertIsDisplayed()
        compose.onAllNodesWithText("পরিশোধিত").onFirst().assertIsDisplayed()
        saveCapture("after_compact_comm_credit_settled_bn_light.png")

        compose.onNodeWithTag("sales_customers_lazy_list").performScrollToIndex(0)
        compose.waitForIdle()

        // 5. Switch to English + Light mode
        compose.onNodeWithTag("sales_language_toggle_pill").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Smart Communication / WhatsApp").assertCountEquals(0)
        compose.onAllNodesWithText("Customers & Ledger").onFirst().assertIsDisplayed()
        saveCapture("after_compact_comm_en_light.png")

        // 6. Switch back to Bangla + Dark mode
        compose.runOnIdle {
            isBangla = true
            isDark = true
        }
        compose.waitForIdle()
        compose.onNodeWithText("বিক্রয় ও গ্রাহক").assertIsDisplayed()
        saveCapture("after_compact_comm_bn_dark.png")
    }
}
