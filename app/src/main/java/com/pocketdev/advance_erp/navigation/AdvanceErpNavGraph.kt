package com.pocketdev.advance_erp.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.pocketdev.advance_erp.core.security.UserRole
import com.pocketdev.advance_erp.domain.model.ReportCategory
import com.pocketdev.advance_erp.feature.accounts.AccountsScreen
import com.pocketdev.advance_erp.feature.accounts.AccountsTab
import com.pocketdev.advance_erp.feature.contacts.ContactsScreen
import com.pocketdev.advance_erp.feature.contacts.ContactsTab
import com.pocketdev.advance_erp.feature.controlcenter.BusinessControlCenterScreen
import com.pocketdev.advance_erp.feature.dashboard.DashboardScreen
import com.pocketdev.advance_erp.feature.imports.ImportManagementScreen
import com.pocketdev.advance_erp.feature.imports.ImportModuleTab
import com.pocketdev.advance_erp.feature.importvault.ImportVaultRootScreen
import com.pocketdev.advance_erp.feature.inventory.InventoryScreen
import com.pocketdev.advance_erp.feature.more.MoreHubScreen
import com.pocketdev.advance_erp.feature.product.ProductListScreen
import com.pocketdev.advance_erp.feature.sales.SalesScreen
import com.pocketdev.advance_erp.feature.settings.SettingsScreen
import com.pocketdev.advance_erp.feature.settings.pdfappearance.PdfAppearanceSettingsScreen
import com.pocketdev.advance_erp.feature.settings.themestudio.ThemeStudioScreen

object Destinations {
    const val DASHBOARD = "dashboard"
    const val PRODUCTS = "products"
    const val INVENTORY = "inventory"
    const val SALES = "sales"
    const val ACCOUNTS = "accounts"
    const val MORE = "more"
    const val PURCHASES = "purchases"
    const val IMPORT_MANAGEMENT = "import_management"
    const val SHIPMENTS = "shipments"
    const val IMPORT_VAULT = "import_vault"
    const val CUSTOMERS = "customers"
    const val SUPPLIERS = "suppliers"
    const val LEDGER = "ledger"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val THEME_STUDIO = "theme_studio"
    const val PDF_APPEARANCE = "pdf_appearance"
}

@Composable
fun AdvanceErpNavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    userRole: UserRole = UserRole.OWNER_ADMIN,
    companyName: String = "ADVANCE ERP",
    onOpenDrawer: () -> Unit = {},
    onToggleLanguage: () -> Unit = {}
) {
    androidx.compose.runtime.CompositionLocalProvider(com.pocketdev.advance_erp.core.designsystem.LocalERPOnNavigate provides { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.startDestinationId) { saveState=true }
            launchSingleTop=true
            restoreState=true
        }
    }) {
    NavHost(
        navController = navController,
        startDestination = Destinations.DASHBOARD,
        modifier = modifier
    ) {
        composable(Destinations.DASHBOARD) {
            val navigateSingleTop: (String) -> Unit = { route ->
                navController.navigate(route) { launchSingleTop = true }
            }
            DashboardScreen(
                viewModel = hiltViewModel(),
                onNavigateToAddProduct = { navigateSingleTop("${Destinations.PRODUCTS}?action=add") },
                onNavigateToStockAdjust = { navigateSingleTop("${Destinations.INVENTORY}?action=adjust") },
                onNavigateToLedger = { navigateSingleTop(Destinations.LEDGER) },
                onNavigateToImports = { navigateSingleTop(Destinations.PURCHASES) },
                onNavigateToSales = { navigateSingleTop(Destinations.SALES) },
                onNavigateToTransactions = { navigateSingleTop("${Destinations.REPORTS}?tab=transactions") }
            )
        }

        composable("${Destinations.PRODUCTS}?action={action}", arguments = listOf(navArgument("action") { type = NavType.StringType; defaultValue = "" })) { entry ->
            ProductListScreen(viewModel = hiltViewModel(), initialAction = entry.arguments?.getString("action").orEmpty())
        }

        composable("${Destinations.INVENTORY}?action={action}", arguments = listOf(navArgument("action") { type = NavType.StringType; defaultValue = "" })) { entry ->
            InventoryScreen(viewModel = hiltViewModel(), initialAction = entry.arguments?.getString("action").orEmpty())
        }

        composable(Destinations.SALES) {
            SalesScreen(
                companyName = companyName,
                onOpenDrawer = onOpenDrawer,
                onToggleLanguage = onToggleLanguage
            )
        }

        composable(Destinations.ACCOUNTS) {
            AccountsScreen()
        }

        composable(Destinations.MORE) {
            MoreHubScreen(
                onNavigate = { route -> navController.navigate(route) },
                userRole = userRole
            )
        }

        composable(Destinations.PURCHASES) {
            ImportManagementScreen(initialTab = ImportModuleTab.PURCHASE_ORDERS)
        }

        composable(Destinations.IMPORT_MANAGEMENT) {
            ImportManagementScreen(initialTab = ImportModuleTab.OVERVIEW)
        }

        composable(Destinations.SHIPMENTS) {
            ImportManagementScreen(initialTab = ImportModuleTab.SHIPMENTS)
        }

        composable(Destinations.IMPORT_VAULT) {
            ImportVaultRootScreen(
                onNavigateToRoute = { route ->
                    navController.navigate(route) { launchSingleTop = true }
                },
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Destinations.CUSTOMERS) {
            ContactsScreen(
                viewModel = hiltViewModel(),
                initialTab = ContactsTab.CUSTOMERS,
                companyName = companyName,
                onOpenDrawer = onOpenDrawer,
                onToggleLanguage = onToggleLanguage,
                onSwitchTabRoute = { tab ->
                    val target = if (tab == ContactsTab.CUSTOMERS) Destinations.CUSTOMERS else Destinations.SUPPLIERS
                    navController.navigate(target) {
                        popUpTo(Destinations.CUSTOMERS) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Destinations.SUPPLIERS) {
            ContactsScreen(
                viewModel = hiltViewModel(),
                initialTab = ContactsTab.SUPPLIERS,
                companyName = companyName,
                onOpenDrawer = onOpenDrawer,
                onToggleLanguage = onToggleLanguage,
                onSwitchTabRoute = { tab ->
                    val target = if (tab == ContactsTab.CUSTOMERS) Destinations.CUSTOMERS else Destinations.SUPPLIERS
                    navController.navigate(target) {
                        popUpTo(Destinations.SUPPLIERS) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Destinations.LEDGER) {
            BusinessControlCenterScreen(
                viewModel = hiltViewModel(),
                initialCategory = ReportCategory.CUSTOMER_LEDGER
            )
        }

        composable(
            route = "${Destinations.REPORTS}?tab={tab}",
            arguments = listOf(navArgument("tab") { type = NavType.StringType; defaultValue = "" })
        ) { entry ->
            val initialTab = if (entry.arguments?.getString("tab") == "transactions") {
                com.pocketdev.advance_erp.feature.controlcenter.CentralLedgerTab.TRANSACTIONS
            } else {
                com.pocketdev.advance_erp.feature.controlcenter.CentralLedgerTab.SUMMARY
            }
            BusinessControlCenterScreen(
                viewModel = hiltViewModel(),
                initialTab = initialTab
            )
        }

        composable(Destinations.SETTINGS) {
            SettingsScreen(
                viewModel = hiltViewModel(),
                onOpenThemeStudio = {
                    navController.navigate(Destinations.THEME_STUDIO) { launchSingleTop = true }
                },
                onOpenPdfAppearance = {
                    navController.navigate(Destinations.PDF_APPEARANCE) { launchSingleTop = true }
                }
            )
        }

        composable(Destinations.THEME_STUDIO) {
            ThemeStudioScreen(
                viewModel = hiltViewModel(),
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Destinations.PDF_APPEARANCE) {
            PdfAppearanceSettingsScreen(
                viewModel = hiltViewModel(),
                onNavigateBack = { navController.popBackStack() },
                onOpenThemeStudio = {
                    navController.navigate(Destinations.THEME_STUDIO) { launchSingleTop = true }
                }
            )
        }
    }
    }
}
