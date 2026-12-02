package com.pocketdev.advance_erp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ThemeMigrationPhase4Test {

    @Test
    fun allFeatureNavigationAndPdfDialogFiles_containZeroHardcodedHexColorsExceptSignaturePadInk() {
        val directories = listOf(
            "src/main/java/com/pocketdev/advance_erp/feature",
            "src/main/java/com/pocketdev/advance_erp/navigation"
        )
        val individualFiles = listOf(
            "src/main/java/com/pocketdev/advance_erp/core/pdf/PdfViewerDialog.kt",
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/Color.kt"
        )
        val hexRegex = Regex("""Color\(0x|#[0-9A-Fa-f]{6}""")

        val kotlinFiles = buildList {
            directories.forEach { path ->
                val dir = File(path)
                assertTrue("Expected directory to exist: ${dir.absolutePath}", dir.exists())
                addAll(dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList())
            }
            individualFiles.forEach { path ->
                val file = File(path)
                assertTrue("Expected file to exist: ${file.absolutePath}", file.exists())
                add(file)
            }
        }

        assertTrue("Expected Kotlin source files in Phase 4 targets", kotlinFiles.isNotEmpty())

        kotlinFiles.forEach { file ->
            val normalizedPath = file.invariantSeparatorsPath
            val isSettingsScreen = normalizedPath.endsWith("feature/settings/SettingsScreen.kt")
            file.readLines(Charsets.UTF_8).forEachIndexed { index, line ->
                val match = hexRegex.find(line) ?: return@forEachIndexed
                val isSignaturePadInk = isSettingsScreen &&
                    (line.contains("0xFF0F172A") || line.contains("#0F172A"))
                assertTrue(
                    "Unexpected hardcoded hex literal '${match.value}' in ${file.path}:${index + 1}",
                    isSignaturePadInk
                )
            }
        }
    }

    @Test
    fun allUiAndDesignSystemFiles_containZeroDeletedLegacyStaticConstants() {
        val directories = listOf(
            "src/main/java/com/pocketdev/advance_erp/feature",
            "src/main/java/com/pocketdev/advance_erp/navigation",
            "src/main/java/com/pocketdev/advance_erp/ui"
        )
        val individualFiles = listOf(
            "src/main/java/com/pocketdev/advance_erp/core/pdf/PdfViewerDialog.kt",
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/Color.kt"
        )
        val deletedConstants = Regex(
            """\b(PrimaryPurpleDark|PrimaryPurpleLight|SecondaryTealDark|SecondaryTealLight|DeepNavy|DeepNavyDark|DeepNavyLight|DeepNavySurface|DrawerNavyHeader|DrawerNavyHeaderDark|DrawerTeal|DrawerTealDark|DrawerTealLight|DrawerEditBadge|DrawerDivider|DrawerTextMuted|DrawerIconTint|TextOnDark|WhatsAppCtaGreen|VAULT_CHART_PALETTE|CARD_ACCENT_COLORS)\b"""
        )

        val kotlinFiles = buildList {
            directories.forEach { path ->
                val dir = File(path)
                if (dir.exists()) {
                    addAll(dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList())
                }
            }
            individualFiles.forEach { path ->
                val file = File(path)
                assertTrue("Expected file to exist: ${file.absolutePath}", file.exists())
                add(file)
            }
        }

        kotlinFiles.forEach { file ->
            val match = deletedConstants.find(file.readText(Charsets.UTF_8))
            assertTrue(
                "Unexpected deleted legacy constant '${match?.value}' in ${file.path}",
                match == null
            )
        }
    }

    @Test
    fun ordinaryDueDisplays_useGentleSemanticOutstandingToken() {
        val gentleDueFiles = listOf(
            "src/main/java/com/pocketdev/advance_erp/feature/sales/SalesCustomersLedgerSection.kt",
            "src/main/java/com/pocketdev/advance_erp/feature/sales/CustomerLedgerDialog.kt",
            "src/main/java/com/pocketdev/advance_erp/feature/sales/CustomerSummaryCard.kt",
            "src/main/java/com/pocketdev/advance_erp/feature/sales/InvoiceDetailDialog.kt",
            "src/main/java/com/pocketdev/advance_erp/feature/contacts/ContactsPremiumComponents.kt"
        )

        gentleDueFiles.forEach { path ->
            val file = File(path)
            assertTrue("Expected file to exist: ${file.absolutePath}", file.exists())
            val content = file.readText(Charsets.UTF_8)
            val outstandingRegex = Regex("""\b\w*[sS]emantic(?:Colors)?\.outstanding\b""")
            assertTrue(
                "Expected gentle outstanding semantic color token in ${file.path}",
                outstandingRegex.containsMatchIn(content)
            )
            assertFalse(
                "Unexpected raw Color.Red in ${file.path}",
                content.contains("Color.Red")
            )
        }
    }

    @Test
    fun businessDocumentAndBrandFiles_remainDecoupledFromDynamicThemeStudio() {
        val strictlyProtectedFiles = listOf(
            "src/main/java/com/pocketdev/advance_erp/core/communication/pdf/BrandedPdfSpecBuilder.kt",
            "src/main/java/com/pocketdev/advance_erp/core/communication/image/BrandedImageCardSpecBuilder.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/InvoicePdfGenerator.kt",
            "src/main/java/com/pocketdev/advance_erp/core/pdf/CentralizedPdfReportRegistry.kt",
            "src/main/java/com/pocketdev/advance_erp/core/designsystem/BrandConfig.kt"
        )

        strictlyProtectedFiles.forEach { path ->
            val file = File(path)
            assertTrue("Expected protected file to exist: ${file.absolutePath}", file.exists())
            val content = file.readText(Charsets.UTF_8)
            assertFalse(
                "${file.path} must remain independent from ErpTheme",
                content.contains("ErpTheme")
            )
            assertFalse(
                "${file.path} must remain independent from ThemeManager",
                content.contains("ThemeManager")
            )
            assertFalse(
                "${file.path} must remain independent from ThemePreset",
                content.contains("ThemePreset")
            )
        }

        val printSafeThemedDocumentFiles = listOf(
            "src/main/java/com/pocketdev/advance_erp/core/communication/pdf/BrandedCommunicationPdfGenerator.kt",
            "src/main/java/com/pocketdev/advance_erp/core/communication/image/BrandedImageCardGenerator.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/LabelPrintingEngine.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/ControlCenterPdfGenerator.kt",
            "src/main/java/com/pocketdev/advance_erp/core/pdf/CentralizedPdfEngine.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/InventoryPdfGenerator.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/FinancialPdfGenerator.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/LedgerStatementExporter.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/ImportPdfGenerator.kt",
            "src/main/java/com/pocketdev/advance_erp/core/util/ImportExcelGenerator.kt"
        )

        printSafeThemedDocumentFiles.forEach { path ->
            val file = File(path)
            assertTrue("Expected themed document file to exist: ${file.absolutePath}", file.exists())
            val content = file.readText(Charsets.UTF_8)
            assertFalse(
                "${file.path} must not use Compose UI ErpTheme directly (must stay print-safe)",
                content.contains("ErpTheme")
            )
            assertFalse(
                "${file.path} must not inject Compose ThemeManager directly",
                content.contains("ThemeManager")
            )
            assertTrue(
                "${file.path} must use print-safe DocumentThemePalette or BrandedDocumentPalette",
                content.contains("DocumentThemePalette") || content.contains("BrandedDocumentPalette")
            )
        }
    }
}
