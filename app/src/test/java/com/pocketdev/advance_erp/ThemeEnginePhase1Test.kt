package com.pocketdev.advance_erp

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketdev.advance_erp.core.database.BackupArchiveContract
import com.pocketdev.advance_erp.core.database.PortableBackupPreferences
import com.pocketdev.advance_erp.core.designsystem.dashboardTokensFor
import com.pocketdev.advance_erp.core.designsystem.drawerTokensFor
import com.pocketdev.advance_erp.core.designsystem.settingsTokensFor
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.DarkSemanticColors
import com.pocketdev.advance_erp.core.theme.DefaultThemeDesignTokens
import com.pocketdev.advance_erp.core.theme.FinancialSemanticStatus
import com.pocketdev.advance_erp.core.theme.LightSemanticColors
import com.pocketdev.advance_erp.core.theme.SharedThemeTokens
import com.pocketdev.advance_erp.core.theme.ThemeManager
import com.pocketdev.advance_erp.core.theme.ThemePreferences
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.theme.ThemePreviewTab
import com.pocketdev.advance_erp.core.theme.ThemeViewModel
import com.pocketdev.advance_erp.core.theme.buildMaterialColorScheme
import com.pocketdev.advance_erp.core.theme.buildThemePaletteTokens
import com.pocketdev.advance_erp.core.theme.contrastRatio
import com.pocketdev.advance_erp.domain.repository.ThemeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ThemeEnginePhase1Test {

    @Test
    fun builtInPresets_matchExactSixThemesAndExactHexSpecifications() {
        assertEquals(6, ThemePreset.entries.size)
        assertEquals(ThemePreset.ROYAL_PURPLE, ThemePreset.DEFAULT)
        assertTrue(ThemePreset.ROYAL_PURPLE.isDefault)
        assertEquals(1, ThemePreset.entries.count { it.isDefault })

        // Royal Purple
        assertEquals(Color(0xFF50216F), ThemePreset.ROYAL_PURPLE.light.primary)
        assertEquals(Color(0xFF8136A5), ThemePreset.ROYAL_PURPLE.light.accent)
        assertEquals(Color(0xFFF6F2FA), ThemePreset.ROYAL_PURPLE.light.background)
        assertEquals(Color(0xFFE9DDF5), ThemePreset.ROYAL_PURPLE.light.container)
        assertEquals(Color(0xFF191421), ThemePreset.ROYAL_PURPLE.dark.background)
        assertEquals(Color(0xFF272033), ThemePreset.ROYAL_PURPLE.dark.surface)
        assertEquals(Color(0xFFC6A2E4), ThemePreset.ROYAL_PURPLE.dark.accent)
        assertEquals(Color(0xFF39284B), ThemePreset.ROYAL_PURPLE.dark.container)

        // Graphite
        assertEquals(Color(0xFF303945), ThemePreset.GRAPHITE.light.primary)
        assertEquals(Color(0xFF687483), ThemePreset.GRAPHITE.light.accent)
        assertEquals(Color(0xFFF4F5F7), ThemePreset.GRAPHITE.light.background)
        assertEquals(Color(0xFFE1E4E9), ThemePreset.GRAPHITE.light.container)
        assertEquals(Color(0xFF171B21), ThemePreset.GRAPHITE.dark.background)
        assertEquals(Color(0xFF242A32), ThemePreset.GRAPHITE.dark.surface)
        assertEquals(Color(0xFFB0BBC9), ThemePreset.GRAPHITE.dark.accent)
        assertEquals(Color(0xFF353E49), ThemePreset.GRAPHITE.dark.container)

        // Ocean Teal
        assertEquals(Color(0xFF265750), ThemePreset.OCEAN_TEAL.light.primary)
        assertEquals(Color(0xFF488D85), ThemePreset.OCEAN_TEAL.light.accent)
        assertEquals(Color(0xFFF1F8F7), ThemePreset.OCEAN_TEAL.light.background)
        assertEquals(Color(0xFFDCEEEA), ThemePreset.OCEAN_TEAL.light.container)
        assertEquals(Color(0xFF122321), ThemePreset.OCEAN_TEAL.dark.background)
        assertEquals(Color(0xFF1D3430), ThemePreset.OCEAN_TEAL.dark.surface)
        assertEquals(Color(0xFF83C5BA), ThemePreset.OCEAN_TEAL.dark.accent)
        assertEquals(Color(0xFF294B45), ThemePreset.OCEAN_TEAL.dark.container)

        // Dusty Rose
        assertEquals(Color(0xFF70485F), ThemePreset.DUSTY_ROSE.light.primary)
        assertEquals(Color(0xFFA67591), ThemePreset.DUSTY_ROSE.light.accent)
        assertEquals(Color(0xFFFBF5F8), ThemePreset.DUSTY_ROSE.light.background)
        assertEquals(Color(0xFFEFDFE8), ThemePreset.DUSTY_ROSE.light.container)
        assertEquals(Color(0xFF241A21), ThemePreset.DUSTY_ROSE.dark.background)
        assertEquals(Color(0xFF352731), ThemePreset.DUSTY_ROSE.dark.surface)
        assertEquals(Color(0xFFD5A5C0), ThemePreset.DUSTY_ROSE.dark.accent)
        assertEquals(Color(0xFF4D3445), ThemePreset.DUSTY_ROSE.dark.container)

        // Champagne Gold
        assertEquals(Color(0xFF624D32), ThemePreset.CHAMPAGNE_GOLD.light.primary)
        assertEquals(Color(0xFFA68758), ThemePreset.CHAMPAGNE_GOLD.light.accent)
        assertEquals(Color(0xFFFBF8F2), ThemePreset.CHAMPAGNE_GOLD.light.background)
        assertEquals(Color(0xFFF0E4D2), ThemePreset.CHAMPAGNE_GOLD.light.container)
        assertEquals(Color(0xFF231E17), ThemePreset.CHAMPAGNE_GOLD.dark.background)
        assertEquals(Color(0xFF342C22), ThemePreset.CHAMPAGNE_GOLD.dark.surface)
        assertEquals(Color(0xFFD9BC8D), ThemePreset.CHAMPAGNE_GOLD.dark.accent)
        assertEquals(Color(0xFF4B3D2C), ThemePreset.CHAMPAGNE_GOLD.dark.container)

        // Sage Green
        assertEquals(Color(0xFF354F3B), ThemePreset.SAGE_GREEN.light.primary)
        assertEquals(Color(0xFF68896F), ThemePreset.SAGE_GREEN.light.accent)
        assertEquals(Color(0xFFF5F7F2), ThemePreset.SAGE_GREEN.light.background)
        assertEquals(Color(0xFFE0EBDD), ThemePreset.SAGE_GREEN.light.container)
        assertEquals(Color(0xFF19221B), ThemePreset.SAGE_GREEN.dark.background)
        assertEquals(Color(0xFF263329), ThemePreset.SAGE_GREEN.dark.surface)
        assertEquals(Color(0xFFA5C3A5), ThemePreset.SAGE_GREEN.dark.accent)
        assertEquals(Color(0xFF354A38), ThemePreset.SAGE_GREEN.dark.container)

        // Shared Light & Dark Tokens
        assertEquals(Color(0xFFFFFFFF), SharedThemeTokens.LightCardSurface)
        assertEquals(Color(0xFF20232A), SharedThemeTokens.LightPrimaryText)
        assertEquals(Color(0xFF626875), SharedThemeTokens.LightSecondaryText)
        assertEquals(Color(0xFF9298A1), SharedThemeTokens.LightDisabledText)
        assertEquals(Color(0xFFD5D9DF), SharedThemeTokens.LightOutline)

        assertEquals(Color(0xFFF2F3F5), SharedThemeTokens.DarkPrimaryText)
        assertEquals(Color(0xFFB8BEC8), SharedThemeTokens.DarkSecondaryText)
        assertEquals(Color(0xFF858D99), SharedThemeTokens.DarkDisabledText)
        assertEquals(Color(0xFF49515D), SharedThemeTokens.DarkOutline)
    }

    @Test
    fun semanticColors_matchExactLightAndDarkHexSpecificationsAndContrast() {
        // Light Mode
        assertEquals(Color(0xFFFFF4DF), LightSemanticColors.outstanding.background)
        assertEquals(Color(0xFF855B1D), LightSemanticColors.outstanding.foreground)
        assertEquals(Color(0xFFEDE7FA), LightSemanticColors.partiallyPaid.background)
        assertEquals(Color(0xFF69478C), LightSemanticColors.partiallyPaid.foreground)
        assertEquals(Color(0xFFE5F4EB), LightSemanticColors.fullyPaid.background)
        assertEquals(Color(0xFF286847), LightSemanticColors.fullyPaid.foreground)
        assertEquals(Color(0xFFE6EFFB), LightSemanticColors.advanceCredit.background)
        assertEquals(Color(0xFF365D92), LightSemanticColors.advanceCredit.foreground)
        assertEquals(Color(0xFFFFF0F3), LightSemanticColors.overdue.background)
        assertEquals(Color(0xFFA13F58), LightSemanticColors.overdue.foreground)
        assertEquals(Color(0xFFFAEDE5), LightSemanticColors.lowStock.background)
        assertEquals(Color(0xFF93583D), LightSemanticColors.lowStock.foreground)
        assertEquals(Color(0xFFF0F1F4), LightSemanticColors.cancelled.background)
        assertEquals(Color(0xFF555D68), LightSemanticColors.cancelled.foreground)

        // Dark Mode
        assertEquals(Color(0xFF40331F), DarkSemanticColors.outstanding.background)
        assertEquals(Color(0xFFE8C483), DarkSemanticColors.outstanding.foreground)
        assertEquals(Color(0xFF392E4D), DarkSemanticColors.partiallyPaid.background)
        assertEquals(Color(0xFFCDB5EF), DarkSemanticColors.partiallyPaid.foreground)
        assertEquals(Color(0xFF203B2D), DarkSemanticColors.fullyPaid.background)
        assertEquals(Color(0xFF91D3AE), DarkSemanticColors.fullyPaid.foreground)
        assertEquals(Color(0xFF24384F), DarkSemanticColors.advanceCredit.background)
        assertEquals(Color(0xFFA4C7F5), DarkSemanticColors.advanceCredit.foreground)
        assertEquals(Color(0xFF472A35), DarkSemanticColors.overdue.background)
        assertEquals(Color(0xFFF1A8BA), DarkSemanticColors.overdue.foreground)
        assertEquals(Color(0xFF432F25), DarkSemanticColors.lowStock.background)
        assertEquals(Color(0xFFE9B69B), DarkSemanticColors.lowStock.foreground)
        assertEquals(Color(0xFF303640), DarkSemanticColors.cancelled.background)
        assertEquals(Color(0xFFC0C6D0), DarkSemanticColors.cancelled.foreground)

        // Ensure readable >= 4.5:1 contrast & non-empty BN/EN labels for all semantic statuses
        for (status in FinancialSemanticStatus.entries) {
            val lightPair = LightSemanticColors.pairFor(status)
            val darkPair = DarkSemanticColors.pairFor(status)
            assertTrue(
                "Light semantic contrast too low for $status",
                contrastRatio(lightPair.background, lightPair.foreground) >= 4.5
            )
            assertTrue(
                "Dark semantic contrast too low for $status",
                contrastRatio(darkPair.background, darkPair.foreground) >= 4.5
            )
            assertTrue(LightSemanticColors.defaultLabel(status, isBangla = true).isNotBlank())
            assertTrue(LightSemanticColors.defaultLabel(status, isBangla = false).isNotBlank())
        }
    }

    @Test
    fun designTokens_matchExactGlobalMetrics() {
        val t = DefaultThemeDesignTokens
        assertEquals(16.dp, t.screenHorizontalPadding)
        assertEquals(4.dp, t.space4)
        assertEquals(8.dp, t.space8)
        assertEquals(12.dp, t.space12)
        assertEquals(16.dp, t.space16)
        assertEquals(24.dp, t.space24)
        assertEquals(20.dp, t.cardCornerRadius)
        assertEquals(24.dp, t.heroCardRadius)
        assertEquals(14.dp, t.buttonCornerRadius)
        assertEquals(16.dp, t.searchFieldRadius)
        assertEquals(28.dp, t.bottomNavRadius)
        assertEquals(24.dp, t.dialogRadius)
        assertEquals(56.dp, t.fabSize)
        assertEquals(48.dp, t.minTouchTarget)
        assertEquals(24.dp, t.standardIconSize)
        assertEquals(1.dp, t.cardElevationMin)
        assertEquals(3.dp, t.cardElevationMax)
        assertEquals(4.dp, t.floatingElevationMin)
        assertEquals(6.dp, t.floatingElevationMax)
        assertEquals(14.sp, t.bodyTextMin)
        assertEquals(16.sp, t.bodyTextMax)
        assertEquals(18.sp, t.sectionHeadingMin)
        assertEquals(20.sp, t.sectionHeadingMax)
        assertEquals(22.sp, t.screenTitleMin)
        assertEquals(24.sp, t.screenTitleMax)
    }

    @Test
    fun allSixThemes_enforceAccessibleContrastAndAvoidWhiteTextOnLightAccents() {
        for (preset in ThemePreset.entries) {
            for (darkTheme in listOf(false, true)) {
                val scheme = buildMaterialColorScheme(preset, darkTheme)
                val palette = buildThemePaletteTokens(preset, darkTheme)

                assertTrue(
                    "${preset.id} (dark=$darkTheme) primary/onPrimary contrast < 4.5",
                    contrastRatio(scheme.primary, scheme.onPrimary) >= 4.5
                )
                assertTrue(
                    "${preset.id} (dark=$darkTheme) secondary/onSecondary contrast < 4.5",
                    contrastRatio(scheme.secondary, scheme.onSecondary) >= 4.5
                )
                assertTrue(
                    "${preset.id} (dark=$darkTheme) primaryContainer/onPrimaryContainer contrast < 4.5",
                    contrastRatio(scheme.primaryContainer, scheme.onPrimaryContainer) >= 4.5
                )
                assertTrue(
                    "${preset.id} (dark=$darkTheme) background/onBackground contrast < 4.5",
                    contrastRatio(scheme.background, scheme.onBackground) >= 4.5
                )
                assertTrue(
                    "${preset.id} (dark=$darkTheme) surface/onSurface contrast < 4.5",
                    contrastRatio(scheme.surface, scheme.onSurface) >= 4.5
                )

                if (darkTheme) {
                    // Pastel accents in Dark mode must never use white text foregrounds
                    assertNotEquals(Color.White, scheme.onPrimary)
                    assertNotEquals(Color.White, palette.onAccent)
                    assertTrue(scheme.onPrimary.luminance() < 0.1f)
                }

                // Dynamic screen token builders remain readable and non-black
                val dash = dashboardTokensFor(preset, darkTheme)
                val drawer = drawerTokensFor(preset, darkTheme)
                val settings = settingsTokensFor(preset, darkTheme)
                assertEquals(darkTheme, dash.isDark)
                assertEquals(darkTheme, drawer.isDark)
                assertEquals(darkTheme, settings.isDark)
                assertTrue(contrastRatio(dash.cardBgStart, dash.cardValueText) >= 7.0)
                assertTrue(contrastRatio(drawer.drawerBackground, drawer.menuItemText) >= 7.0)
                assertTrue(contrastRatio(settings.cardBg, settings.titleText) >= 7.0)
            }
        }

        // Light Champagne Gold accent (#A68758) must not pair with white foreground
        val goldLightScheme = buildMaterialColorScheme(ThemePreset.CHAMPAGNE_GOLD, darkTheme = false)
        assertNotEquals(Color.White, goldLightScheme.onSecondary)
    }

    @Test
    fun invalidThemeIdsAndModes_safelyFallbackToRoyalPurpleAndSystem() {
        assertEquals(ThemePreset.ROYAL_PURPLE, ThemePreset.fromId(null))
        assertEquals(ThemePreset.ROYAL_PURPLE, ThemePreset.fromId(""))
        assertEquals(ThemePreset.ROYAL_PURPLE, ThemePreset.fromId("   "))
        assertEquals(ThemePreset.ROYAL_PURPLE, ThemePreset.fromId("custom_neon_999"))
        assertEquals(ThemePreset.OCEAN_TEAL, ThemePreset.fromId("OCEAN_TEAL"))
        assertEquals(ThemePreset.SAGE_GREEN, ThemePreset.fromId("sage_green"))

        assertEquals(AppearanceMode.SYSTEM, AppearanceMode.fromCode(null))
        assertEquals(AppearanceMode.SYSTEM, AppearanceMode.fromCode("invalid_mode"))
        assertEquals(AppearanceMode.DARK, AppearanceMode.fromCode("DARK"))
        assertEquals(AppearanceMode.LIGHT, AppearanceMode.fromCode("light"))
    }

    @Test
    fun themeManagerAndViewModel_supportPreviewIsolationApplyAndReset() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val fakeRepo = FakeThemeRepository()
            val manager = ThemeManager(fakeRepo, TestScope(dispatcher))
            val viewModel = ThemeViewModel(manager)

            assertEquals(ThemePreset.ROYAL_PURPLE, manager.savedPreferences.value.preset)
            assertEquals(AppearanceMode.SYSTEM, manager.savedPreferences.value.appearanceMode)
            assertFalse(viewModel.uiState.value.hasPendingChanges)

            // Previewing Ocean Teal + Dark does not mutate persisted savedPreferences
            viewModel.selectPreviewPreset(ThemePreset.OCEAN_TEAL)
            viewModel.selectPreviewMode(AppearanceMode.DARK)
            viewModel.selectPreviewTab(ThemePreviewTab.INVENTORY)

            assertEquals(ThemePreset.OCEAN_TEAL, viewModel.uiState.value.previewPreset)
            assertEquals(AppearanceMode.DARK, viewModel.uiState.value.previewMode)
            assertEquals(ThemePreviewTab.INVENTORY, viewModel.uiState.value.activePreviewTab)
            assertTrue(viewModel.uiState.value.hasPendingChanges)
            assertEquals(ThemePreset.ROYAL_PURPLE, manager.savedPreferences.value.preset)
            assertEquals(AppearanceMode.SYSTEM, manager.savedPreferences.value.appearanceMode)

            // Applying commits immediately to repository and clears pending state
            var callbackFired = false
            viewModel.applySelectedTheme { callbackFired = true }
            assertTrue(callbackFired)
            assertEquals(ThemePreset.OCEAN_TEAL, manager.savedPreferences.value.preset)
            assertEquals(AppearanceMode.DARK, manager.savedPreferences.value.appearanceMode)
            assertFalse(viewModel.uiState.value.hasPendingChanges)
            assertNull(manager.previewPreferences.value)

            // Discarding preview keeps saved theme intact
            viewModel.selectPreviewPreset(ThemePreset.CHAMPAGNE_GOLD)
            assertTrue(viewModel.uiState.value.hasPendingChanges)
            viewModel.discardUnappliedPreview()
            assertEquals(ThemePreset.OCEAN_TEAL, viewModel.uiState.value.previewPreset)
            assertFalse(viewModel.uiState.value.hasPendingChanges)

            // Reset to default restores Royal Purple + System
            var resetFired = false
            viewModel.resetToDefault { resetFired = true }
            assertTrue(resetFired)
            assertEquals(ThemePreset.ROYAL_PURPLE, manager.savedPreferences.value.preset)
            assertEquals(AppearanceMode.SYSTEM, manager.savedPreferences.value.appearanceMode)
            assertTrue(viewModel.uiState.value.isDefaultSelected)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun backupPreferencesContract_roundTripsThemePresetIdAndHandlesLegacyJson() {
        val prefs = PortableBackupPreferences(
            appTheme = "dark",
            appLanguage = "bn",
            appCurrency = "BDT",
            themePresetId = ThemePreset.DUSTY_ROSE.id
        )
        val encoded = BackupArchiveContract.encodePreferencesJson(prefs)
        val decoded = BackupArchiveContract.decodePreferencesJson(encoded)
        assertEquals(prefs, decoded)
        assertEquals("dusty_rose", decoded.themePresetId)

        val legacyJson = """{"appTheme":"light","appLanguage":"en"}"""
        val legacyDecoded = BackupArchiveContract.decodePreferencesJson(legacyJson)
        assertNull(legacyDecoded.themePresetId)
        assertEquals(ThemePreset.ROYAL_PURPLE, ThemePreset.fromId(legacyDecoded.themePresetId))
    }

    private class FakeThemeRepository : ThemeRepository {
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
