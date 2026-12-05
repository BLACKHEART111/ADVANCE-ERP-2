package com.pocketdev.advance_erp

import com.pocketdev.advance_erp.core.communication.CommunicationModule
import com.pocketdev.advance_erp.core.theme.DocumentThemePalette
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.VaultExportScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UdrePhase1InventoryAuditTest {

    @Test
    fun allTenLegacyPdfGeneratorFilesAndSpecBuildersExistAtExpectedPaths() {
        val requiredFiles = listOf(
            "src/main/java/com/pocketdev/advance_erp/core/pdf/CentralizedPdfEngine.kt",
            "src/main/java/com/pocketdev/advance_erp/core/pdf/CentralizedPdfReportRegistry.kt",
            "src/main/java/com/pocketdev/advance_erp/core/communication/pdf/BrandedCommunicationPdfGenerator.kt",
            "src/main/java/com/pocketdev/advance_erp/core/communication/pdf/BrandedPdfSpecBuilder.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/LedgerStatementExporter.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/ControlCenterPdfGenerator.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/FinancialPdfGenerator.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/ImportPdfGenerator.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/InventoryPdfGenerator.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/ImportVaultPdfGenerator.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/InvoicePdfGenerator.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/LabelPrintingEngine.kt"
        )
        requiredFiles.forEach { relPath ->
            val file = File(relPath)
            assertTrue("Expected legacy PDF source file at ${file.absolutePath}", file.exists() && file.isFile)
        }
    }

    @Test
    fun registryModulesAndVaultScopesMatchAuditedInventoryCounts() {
        assertEquals(14, CommunicationModule.entries.size)
        assertEquals(5, VaultExportScope.entries.size)

        val registryText = File(
            "src/main/java/com/pocketdev/advance_erp/core/pdf/CentralizedPdfReportRegistry.kt"
        ).readText(Charsets.UTF_8)
        val buildFunctions = Regex("""fun\s+(build[A-Za-z0-9_]+)\s*\(""").findAll(registryText)
            .map { it.groupValues[1] }
            .toList()
        assertEquals(45, buildFunctions.size)
    }

    @Test
    fun allSixThemePresetsResolvePrintSafeWhiteCanvasPalettes() {
        assertEquals(6, ThemePreset.entries.size)
        ThemePreset.entries.forEach { preset ->
            val palette = DocumentThemePalette.forPreset(preset)
            assertEquals(DocumentThemePalette.PAGE_WHITE, palette.pageWhite)
            assertTrue(
                "Expected high header contrast for ${preset.name}",
                DocumentThemePalette.wcagContrastRatio(palette.textOnBrand, palette.brandDeep) >= 4.5
            )
        }
    }
}
