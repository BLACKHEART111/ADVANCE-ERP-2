@file:OptIn(ExperimentalLayoutApi::class)

package com.pocketdev.advance_erp

import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketdev.advance_erp.core.designsystem.AdvanceErpTheme
import com.pocketdev.advance_erp.core.designsystem.LocalDashboardTokens
import com.pocketdev.advance_erp.core.designsystem.dashboardTokensFor
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ErpTheme
import com.pocketdev.advance_erp.core.theme.FinancialSemanticStatus
import com.pocketdev.advance_erp.core.theme.SemanticStatusChip
import com.pocketdev.advance_erp.core.theme.ThemeManager
import com.pocketdev.advance_erp.core.theme.ThemePreferences
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.theme.ThemeViewModel
import com.pocketdev.advance_erp.data.entity.Customer
import com.pocketdev.advance_erp.domain.repository.ThemeRepository
import com.pocketdev.advance_erp.feature.contacts.ContactsDueAlertsSheet
import com.pocketdev.advance_erp.feature.contacts.ContactsTab
import com.pocketdev.advance_erp.feature.sales.CustomerAccountStatus
import com.pocketdev.advance_erp.feature.sales.CustomerLedgerCardMetrics
import com.pocketdev.advance_erp.feature.sales.CustomerLedgerDirectorySummary
import com.pocketdev.advance_erp.feature.sales.CustomerLedgerFilterState
import com.pocketdev.advance_erp.feature.sales.CustomerLookupDialog
import com.pocketdev.advance_erp.feature.sales.SalesCustomersLedgerTabContent
import com.pocketdev.advance_erp.feature.settings.themestudio.ThemeStudioScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.IOException

/**
 * Isolated on-device edge-case verification for Dynamic Theme Studio V1.0.
 * Never reads or mutates the user's live Room database, live DataStore, or device system settings.
 */
class ThemeStudioPhase6EdgeCaseAndroidTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun outputDir(): File =
        File(
            InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,
            "theme-studio-phase6"
        ).apply { mkdirs() }

    private fun savePng(node: SemanticsNodeInteraction, fileName: String) {
        compose.waitForIdle()
        val bitmap = node.captureToImage().asAndroidBitmap()
        assertTrue("Bitmap width must be > 0", bitmap.width > 0)
        assertTrue("Bitmap height must be > 0", bitmap.height > 0)
        val outFile = File(outputDir(), fileName)
        outFile.outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
        assertTrue("Saved file missing: ${outFile.name}", outFile.exists() && outFile.length() > 0L)
    }

    private fun saveProcessWindowsPng(fileName: String) {
        compose.waitForIdle()
        SystemClock.sleep(400)
        compose.waitForIdle()
        lateinit var bitmap: Bitmap
        compose.runOnIdle {
            val views = WindowInspector.getGlobalWindowViews()
                .filter { it.isAttachedToWindow && it.isShown && it.width > 0 && it.height > 0 }
            assertTrue("Expected at least one visible window view", views.isNotEmpty())
            val base = views.first()
            val baseLoc = IntArray(2).also { base.getLocationOnScreen(it) }
            val bmp = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            views.forEach { v ->
                val loc = IntArray(2).also { v.getLocationOnScreen(it) }
                val checkpoint = canvas.save()
                canvas.translate((loc[0] - baseLoc[0]).toFloat(), (loc[1] - baseLoc[1]).toFloat())
                v.draw(canvas)
                canvas.restoreToCount(checkpoint)
            }
            bitmap = bmp
        }
        val outFile = File(outputDir(), fileName)
        outFile.outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
        assertTrue("Saved file missing: ${outFile.name}", outFile.exists() && outFile.length() > 0L)
    }

    @Test
    fun realDataStorePersistenceResetAndCorruptFallbackAcrossManagerRecreation() {
        val dsFile = File(
            InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,
            "phase6_theme_prefs_${System.nanoTime()}.preferences_pb"
        )

        suspend fun <T> withIsolatedStore(block: suspend (DataStore<Preferences>, CoroutineScope) -> T): T {
            val dsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val dataStore = PreferenceDataStoreFactory.create(
                scope = dsScope,
                produceFile = { dsFile }
            )
            return try {
                block(dataStore, dsScope)
            } finally {
                dsScope.cancel()
                dsScope.coroutineContext[Job]?.join()
            }
        }

        try {
            runBlocking {
                // Session 1: Apply Ocean Teal + Dark Mode and exit
                withIsolatedStore { dataStore, _ ->
                    val repo = DataStoreBackedTestThemeRepository(dataStore)
                    val mgrScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
                    try {
                        val manager = ThemeManager(repo, mgrScope)
                        manager.applyTheme(ThemePreset.OCEAN_TEAL, AppearanceMode.DARK)
                        withTimeout(3_000L) {
                            while (manager.savedPreferences.value != ThemePreferences(ThemePreset.OCEAN_TEAL, AppearanceMode.DARK)) {
                                delay(20L)
                            }
                        }
                    } finally {
                        mgrScope.cancel()
                    }
                }

                // Session 2: Cold recreate DataStore + ThemeManager -> must restore Ocean Teal + Dark
                withIsolatedStore { dataStore, _ ->
                    val repo = DataStoreBackedTestThemeRepository(dataStore)
                    val mgrScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
                    try {
                        val restoredManager = ThemeManager(repo, mgrScope)
                        withTimeout(3_000L) {
                            while (restoredManager.savedPreferences.value != ThemePreferences(ThemePreset.OCEAN_TEAL, AppearanceMode.DARK)) {
                                delay(20L)
                            }
                        }
                        assertEquals(ThemePreset.OCEAN_TEAL, restoredManager.savedPreferences.value.preset)
                        assertEquals(AppearanceMode.DARK, restoredManager.savedPreferences.value.appearanceMode)

                        // Reset to Default -> must restore Royal Purple + System
                        restoredManager.resetToDefault()
                        withTimeout(3_000L) {
                            while (restoredManager.savedPreferences.value != ThemePreferences.DEFAULT) {
                                delay(20L)
                            }
                        }
                    } finally {
                        mgrScope.cancel()
                    }
                }

                // Session 3: Cold recreate after Reset -> must persist Royal Purple + System, and handle corrupt IDs safely
                withIsolatedStore { dataStore, _ ->
                    val repo = DataStoreBackedTestThemeRepository(dataStore)
                    val mgrScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
                    try {
                        val afterResetManager = ThemeManager(repo, mgrScope)
                        withTimeout(3_000L) {
                            while (afterResetManager.savedPreferences.value != ThemePreferences.DEFAULT) {
                                delay(20L)
                            }
                        }
                        assertEquals(ThemePreset.ROYAL_PURPLE, afterResetManager.savedPreferences.value.preset)
                        assertEquals(AppearanceMode.SYSTEM, afterResetManager.savedPreferences.value.appearanceMode)

                        dataStore.edit { prefs ->
                            prefs[stringPreferencesKey("theme_preset_id")] = "corrupt_v99"
                            prefs[stringPreferencesKey("app_theme")] = "invalid_mode"
                        }
                        delay(50L)
                        assertEquals(ThemePreset.ROYAL_PURPLE, afterResetManager.savedPreferences.value.preset)
                        assertEquals(AppearanceMode.SYSTEM, afterResetManager.savedPreferences.value.appearanceMode)
                    } finally {
                        mgrScope.cancel()
                    }
                }
            }
        } finally {
            dsFile.delete()
        }
    }

    @Test
    fun systemAppearanceModeFollowsLightAndDarkSystemConfig() {
        val repository = InMemoryThemeRepository(
            ThemePreferences(
                preset = ThemePreset.CHAMPAGNE_GOLD,
                appearanceMode = AppearanceMode.SYSTEM
            )
        )
        val manager = ThemeManager(repository)
        val viewModel = ThemeViewModel(manager)
        var systemNight by mutableStateOf(false)
        var observedIsDark = false
        var observedBgHex: Int? = null

        compose.setContent {
            val baseConfig = LocalConfiguration.current
            val baseContext = LocalContext.current
            val nightConfig = remember(baseConfig, systemNight) {
                Configuration(baseConfig).apply {
                    uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                        if (systemNight) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
                    setLocale(AppLanguage.BANGLA.locale)
                }
            }
            val nightContext = remember(baseContext, nightConfig) {
                baseContext.createConfigurationContext(nightConfig)
            }

            CompositionLocalProvider(
                LocalConfiguration provides nightConfig,
                LocalContext provides nightContext
            ) {
                val savedPrefs by manager.savedPreferences.collectAsState()
                val effectiveDark = when (savedPrefs.appearanceMode) {
                    AppearanceMode.LIGHT -> false
                    AppearanceMode.DARK -> true
                    AppearanceMode.SYSTEM -> isSystemInDarkTheme()
                }
                AdvanceErpTheme(
                    darkTheme = effectiveDark,
                    themePreset = savedPrefs.preset
                ) {
                    observedIsDark = ErpTheme.palette.isDark
                    observedBgHex = ErpTheme.palette.background.value.toInt()
                    ThemeStudioScreen(
                        onNavigateBack = {},
                        viewModel = viewModel,
                        language = AppLanguage.BANGLA
                    )
                }
            }
        }

        compose.waitForIdle()
        assertFalse("System light config must resolve isDark=false", observedIsDark)
        assertEquals(ThemePreset.CHAMPAGNE_GOLD.light.background.value.toInt(), observedBgHex)
        savePng(compose.onRoot(), "phase6_01_system_light_champagne.png")

        compose.runOnIdle { systemNight = true }
        compose.waitForIdle()
        assertTrue("System dark config must resolve isDark=true", observedIsDark)
        assertEquals(ThemePreset.CHAMPAGNE_GOLD.dark.background.value.toInt(), observedBgHex)
        savePng(compose.onRoot(), "phase6_02_system_dark_champagne.png")
    }

    @Test
    fun bilingualFontScalingDisplaySizesAndSemanticReadability() {
        val repository = InMemoryThemeRepository(ThemePreferences.DEFAULT)
        val manager = ThemeManager(repository)
        val viewModel = ThemeViewModel(manager)

        var scenario by mutableIntStateOf(0)
        var currentLanguage by mutableStateOf(AppLanguage.BANGLA)
        var currentPreset by mutableStateOf(ThemePreset.ROYAL_PURPLE)
        var isDark by mutableStateOf(false)
        var fontScale by mutableFloatStateOf(1.30f)
        var densityScale by mutableFloatStateOf(1.12f)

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

        compose.setContent {
            val baseConfig = LocalConfiguration.current
            val baseContext = LocalContext.current
            val baseDensity = LocalDensity.current
            val localizedConfig = remember(baseConfig, currentLanguage) {
                Configuration(baseConfig).apply { setLocale(currentLanguage.locale) }
            }
            val localizedContext = remember(baseContext, localizedConfig) {
                baseContext.createConfigurationContext(localizedConfig)
            }
            val scaledDensity = remember(baseDensity, fontScale, densityScale) {
                Density(
                    density = baseDensity.density * densityScale,
                    fontScale = fontScale
                )
            }

            CompositionLocalProvider(
                LocalConfiguration provides localizedConfig,
                LocalContext provides localizedContext,
                LocalDensity provides scaledDensity
            ) {
                AdvanceErpTheme(
                    darkTheme = isDark,
                    themePreset = currentPreset
                ) {
                    if (scenario == 0) {
                        ThemeStudioScreen(
                            onNavigateBack = {},
                            viewModel = viewModel,
                            language = currentLanguage
                        )
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = ErpTheme.palette.background
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FinancialSemanticStatus.entries.forEach { status ->
                                        SemanticStatusChip(
                                            status = status,
                                            isBangla = currentLanguage == AppLanguage.BANGLA
                                        )
                                    }
                                }
                                SalesCustomersLedgerTabContent(
                                    metrics = customerMetrics,
                                    summary = ledgerSummary,
                                    searchQuery = "",
                                    filterState = CustomerLedgerFilterState(),
                                    isBangla = currentLanguage == AppLanguage.BANGLA,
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
                                    onAddNewCustomer = {},
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Case A: Bangla + fontScale 1.30x + compact display scaling -> bottom button labels stay crisp
        compose.waitForIdle()
        compose.onNodeWithText("ডিফল্টে ফিরুন", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("থিম প্রয়োগ করুন", useUnmergedTree = true).assertIsDisplayed()
        savePng(compose.onRoot(), "phase6_03_bn_font130_studio.png")

        // Case B: English + large/wide display scaling + Ocean Teal
        compose.runOnIdle {
            currentLanguage = AppLanguage.ENGLISH
            currentPreset = ThemePreset.OCEAN_TEAL
            fontScale = 1.0f
            densityScale = 0.85f
            manager.setPreview(ThemePreset.OCEAN_TEAL, AppearanceMode.LIGHT)
        }
        compose.waitForIdle()
        compose.onNodeWithText("Reset to Default", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Apply Theme", useUnmergedTree = true).assertIsDisplayed()
        savePng(compose.onRoot(), "phase6_04_en_large_display_studio.png")

        // Case C: Dark Mode Sales Customer Pills + all 7 Financial Semantic Chips in Bangla
        compose.runOnIdle {
            scenario = 1
            currentLanguage = AppLanguage.BANGLA
            currentPreset = ThemePreset.SAGE_GREEN
            isDark = true
            fontScale = 1.15f
            densityScale = 1.0f
        }
        compose.waitForIdle()
        compose.onAllNodes(hasText("বকেয়া আছে")).onFirst().assertIsDisplayed()
        compose.onAllNodes(hasText("অগ্রিম ক্রেডিট")).onFirst().assertIsDisplayed()
        compose.onNodeWithText("স্বল্প মজুদ").assertIsDisplayed()
        compose.onNodeWithText("বাতিল").assertIsDisplayed()
        savePng(compose.onRoot(), "phase6_05_dark_sales_fixed_pills.png")
    }

    @Test
    fun dialogsBottomSheetsAndUnsavedFormPreservationOnLiveThemeSwitch() {
        var surfaceMode by mutableIntStateOf(0)
        var currentPreset by mutableStateOf(ThemePreset.ROYAL_PURPLE)
        var isDark by mutableStateOf(false)

        val customers = listOf(
            Customer("c-1", "CUST-9668", "Hasan Mojumdar", "01866482142", address = "Dhaka", creditLimitMinor = 5_000_000L, outstandingBalanceMinor = 3_508_000L)
        )

        compose.setContent {
            val baseConfig = LocalConfiguration.current
            val baseContext = LocalContext.current
            val bnConfig = remember(baseConfig) {
                Configuration(baseConfig).apply { setLocale(AppLanguage.BANGLA.locale) }
            }
            val bnContext = remember(baseContext) {
                baseContext.createConfigurationContext(bnConfig)
            }

            CompositionLocalProvider(
                LocalConfiguration provides bnConfig,
                LocalContext provides bnContext,
                LocalActivityResultRegistryOwner provides compose.activity
            ) {
                AdvanceErpTheme(
                    darkTheme = isDark,
                    themePreset = currentPreset
                ) {
                    val semantic = ErpTheme.semantic
                    val palette = ErpTheme.palette
                    CompositionLocalProvider(
                        LocalDashboardTokens provides dashboardTokensFor(currentPreset, isDark, palette, semantic)
                    ) {
                        if (surfaceMode == 0) {
                            CustomerLookupDialog(
                                customers = customers,
                                selectedCustomerId = customers.first().id,
                                isBangla = true,
                                onDismiss = {},
                                onSelectCustomer = {},
                                onCreateNewCustomer = {}
                            )
                        } else {
                            ContactsDueAlertsSheet(
                                selectedTab = ContactsTab.CUSTOMERS,
                                dueCustomers = customers,
                                dueSuppliers = emptyList(),
                                currency = CurrencyCode.BDT,
                                language = AppLanguage.BANGLA,
                                onDismiss = {},
                                onRemindCustomer = {},
                                onOpenSupplierLedger = {}
                            )
                        }
                    }
                }
            }
        }

        // Open New Customer form and type unsaved draft inputs
        compose.onNodeWithText("নতুন গ্রাহক — তৈরি ও চালিয়ে যান").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("গ্রাহকের নাম *").performScrollTo().performTextInput("Arif Enterprise")
        compose.onNodeWithText("মোবাইল নম্বর *").performScrollTo().performTextInput("01712345678")
        compose.onNodeWithText("ঠিকানা (ঐচ্ছিক)").performScrollTo().performTextInput("Mirpur-10, Dhaka")
        compose.waitForIdle()

        // Live-switch presets and Light/Dark modes without dismissing the dialog
        listOf(
            ThemePreset.SAGE_GREEN to true,
            ThemePreset.DUSTY_ROSE to false,
            ThemePreset.CHAMPAGNE_GOLD to true
        ).forEach { (preset, dark) ->
            compose.runOnIdle {
                currentPreset = preset
                isDark = dark
            }
            compose.waitForIdle()
            compose.onNodeWithText("Arif Enterprise").assertExists()
            compose.onNodeWithText("01712345678").assertExists()
            compose.onNodeWithText("Mirpur-10, Dhaka").assertExists()
        }

        val dialogNode = compose.onAllNodes(isDialog()).onFirst()
        savePng(dialogNode, "phase6_06_dialog_unsaved_form_dark.png")

        // Switch to ModalBottomSheet due alerts in Ocean Teal Dark Mode
        compose.runOnIdle {
            surfaceMode = 1
            currentPreset = ThemePreset.OCEAN_TEAL
            isDark = true
        }
        compose.waitForIdle()
        compose.onNodeWithText("বকেয়া তাগাদা সতর্কতা").assertIsDisplayed()
        compose.onNodeWithText("Hasan Mojumdar").assertIsDisplayed()
        saveProcessWindowsPng("phase6_07_bottom_sheet_due_alerts_dark.png")
    }

    private class DataStoreBackedTestThemeRepository(
        private val dataStore: DataStore<Preferences>
    ) : ThemeRepository {
        private val keyPreset = stringPreferencesKey("theme_preset_id")
        private val keyMode = stringPreferencesKey("app_theme")

        override val themePreferences: Flow<ThemePreferences> = dataStore.data
            .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
            .map { prefs ->
                ThemePreferences(
                    preset = ThemePreset.fromId(prefs[keyPreset]),
                    appearanceMode = AppearanceMode.fromCode(prefs[keyMode])
                )
            }

        override suspend fun setThemePreset(preset: ThemePreset) {
            dataStore.edit { it[keyPreset] = preset.id }
        }

        override suspend fun setAppearanceMode(mode: AppearanceMode) {
            dataStore.edit { it[keyMode] = mode.code }
        }

        override suspend fun applyTheme(preset: ThemePreset, appearanceMode: AppearanceMode) {
            dataStore.edit {
                it[keyPreset] = preset.id
                it[keyMode] = appearanceMode.code
            }
        }

        override suspend fun resetToDefault() {
            dataStore.edit {
                it[keyPreset] = ThemePreset.ROYAL_PURPLE.id
                it[keyMode] = AppearanceMode.SYSTEM.code
            }
        }
    }

    private class InMemoryThemeRepository(
        initial: ThemePreferences
    ) : ThemeRepository {
        private val state = MutableStateFlow(initial)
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
