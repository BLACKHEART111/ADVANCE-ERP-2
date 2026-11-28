package com.pocketdev.advance_erp

import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemeManager
import com.pocketdev.advance_erp.core.theme.ThemePreferences
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.theme.ThemePreviewTab
import com.pocketdev.advance_erp.core.theme.ThemeViewModel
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
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ThemeStudioPhase2Test {

    @Test
    fun allSixPresets_provideDistinctSwatchesAndBilingualLabels() {
        assertEquals(6, ThemePreset.entries.size)
        val lightSignatures = ThemePreset.entries.map {
            listOf(it.light.primary, it.light.accent, it.light.background, it.light.container)
        }.toSet()
        val darkSignatures = ThemePreset.entries.map {
            listOf(it.dark.background, it.dark.surface, it.dark.accent, it.dark.container)
        }.toSet()

        assertEquals(6, lightSignatures.size)
        assertEquals(6, darkSignatures.size)
        assertEquals(ThemePreset.ROYAL_PURPLE, ThemePreset.DEFAULT)

        ThemePreset.entries.forEach { preset ->
            assertTrue(preset.displayName(isBangla = false).isNotBlank())
            assertTrue(preset.displayName(isBangla = true).isNotBlank())
            assertTrue(preset.displaySubtitle(isBangla = false).isNotBlank())
            assertTrue(preset.displaySubtitle(isBangla = true).isNotBlank())
        }
    }

    @Test
    fun previewTabs_coverAllFiveRepresentativeLayoutsAndSwitchCleanly() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val repo = InMemoryThemeRepository()
            val manager = ThemeManager(repo, TestScope(dispatcher))
            val viewModel = ThemeViewModel(manager)

            val expectedTabs = listOf(
                ThemePreviewTab.DASHBOARD,
                ThemePreviewTab.PURCHASE,
                ThemePreviewTab.INVENTORY,
                ThemePreviewTab.SALES,
                ThemePreviewTab.MORE
            )
            assertEquals(expectedTabs, ThemePreviewTab.entries)

            expectedTabs.forEach { tab ->
                assertTrue(tab.titleEn.isNotBlank())
                assertTrue(tab.titleBn.isNotBlank())
                viewModel.selectPreviewTab(tab)
                assertEquals(tab, viewModel.uiState.value.activePreviewTab)
            }

            // Navigating away without Apply discards preview and preserves saved preset/mode
            viewModel.selectPreviewPreset(ThemePreset.SAGE_GREEN)
            viewModel.selectPreviewMode(AppearanceMode.DARK)
            assertTrue(viewModel.uiState.value.hasPendingChanges)
            assertEquals(ThemePreset.ROYAL_PURPLE, viewModel.uiState.value.savedPreset)

            viewModel.discardUnappliedPreview()
            assertFalse(viewModel.uiState.value.hasPendingChanges)
            assertEquals(ThemePreset.ROYAL_PURPLE, viewModel.uiState.value.previewPreset)
            assertEquals(AppearanceMode.SYSTEM, viewModel.uiState.value.previewMode)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun phase2MigratedFiles_containZeroHardcodedHexColorLiterals() {
        val files = listOf(
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/ERPBottomNavigation.kt",
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/ERPCard.kt",
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/ERPSearchBar.kt",
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/ERPActionButton.kt",
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/ERPTopBar.kt",
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/ERPCalendar.kt",
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/ERPStatCard.kt",
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/ERPTransactionItem.kt",
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/ERPEmptyState.kt",
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/ERPLoadingState.kt",
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/ERPSectionHeader.kt",
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/ERPFullScreenEditor.kt",
            "src/main/java/com/pocketdev/advance_erp/navigation/MainAppScaffold.kt",
            "src/main/java/com/pocketdev/advance_erp/feature/settings/components/AppLockScreen.kt",
            "src/main/java/com/pocketdev/advance_erp/feature/settings/components/SettingsAccordionComponents.kt",
            "src/main/java/com/pocketdev/advance_erp/feature/settings/themestudio/ThemeStudioScreen.kt",
            "src/main/java/com/pocketdev/advance_erp/feature/settings/themestudio/ThemeStudioPreviewSection.kt"
        )
        val hexRegex = Regex("""Color\(0x|#[0-9A-Fa-f]{6}""")

        files.forEach { relPath ->
            val file = File(relPath)
            assertTrue("Expected file to exist: ${file.absolutePath}", file.exists())
            val content = file.readText(Charsets.UTF_8)
            val match = hexRegex.find(content)
            assertTrue(
                "Unexpected hardcoded hex literal '${match?.value}' found in $relPath",
                match == null
            )
        }
    }

    private class InMemoryThemeRepository : ThemeRepository {
        private val flow = MutableStateFlow(ThemePreferences.DEFAULT)
        override val themePreferences: Flow<ThemePreferences> = flow.asStateFlow()

        override suspend fun setThemePreset(preset: ThemePreset) {
            flow.value = flow.value.copy(preset = preset)
        }

        override suspend fun setAppearanceMode(mode: AppearanceMode) {
            flow.value = flow.value.copy(appearanceMode = mode)
        }

        override suspend fun applyTheme(preset: ThemePreset, appearanceMode: AppearanceMode) {
            flow.value = ThemePreferences(preset = preset, appearanceMode = appearanceMode)
        }

        override suspend fun resetToDefault() {
            flow.value = ThemePreferences.DEFAULT
        }
    }
}
