package com.pocketdev.advance_erp

import com.pocketdev.advance_erp.core.communication.CommunicationModule
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreSampleTemplateOption
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreCentralizedReportAdapter
import com.pocketdev.advance_erp.core.pdf.udre.layout.PureJvmUdreTextMeasurer
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreAtomicBlockNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePaginationEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePlacedAtomicBlock
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePlacedTableHeader
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePlacedTableRow
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableBlockNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableCellData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableRowData
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.VaultExportScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * UDRE Phase 10 Final Regression Suite (JVM):
 * Verifies complete 90-PDF pathway coverage, 6-theme x Light/Dark white-paper & semantic invariance,
 * reactive cacheSignatureFlow state updates, and 1 / 25 / 1,050-row multi-page pagination stability.
 */
class UdrePhase10FinalRegressionTest {

    private val measurer = PureJvmUdreTextMeasurer()

    @Test
    fun completeEcosystemMigrationCoverage_all90ReportPathwaysRegistered() {
        val p5 = UdreCentralizedReportAdapter.PHASE5_ALL_REPORT_IDS
        val p6 = UdreCentralizedReportAdapter.PHASE6_ALL_REPORT_IDS
        val p7 = UdreCentralizedReportAdapter.PHASE7_OPERATIONS_REPORT_IDS
        val p8 = UdreCentralizedReportAdapter.PHASE8_ANALYTICS_REPORT_IDS

        assertEquals(11, p5.size)
        assertEquals(6, p6.size)
        assertEquals(17, p7.size)
        assertEquals(12, p8.size)
        assertTrue((p5 intersect p6).isEmpty())
        assertTrue((p5 intersect p7).isEmpty())
        assertTrue((p5 intersect p8).isEmpty())
        assertTrue((p6 intersect p7).isEmpty())
        assertTrue((p6 intersect p8).isEmpty())
        assertTrue((p7 intersect p8).isEmpty())

        assertEquals(46, UdreCentralizedReportAdapter.MIGRATED_REPORT_IDS.size)
        assertEquals(14, CommunicationModule.entries.size)
        assertEquals(5, VaultExportScope.entries.size)
        assertEquals(6, UdreSampleTemplateOption.entries.size)

        // 14 Communication + 2 LedgerExporter + 2 ControlCenter + 2 Financial + 12 Import +
        // 3 Inventory + 5 ImportVault + 1 POS Thermal + 3 Label + 46 CentralizedRegistry == 90
        val totalCanonicalPathways =
            CommunicationModule.entries.size +
                2 +
                2 +
                2 +
                12 +
                3 +
                VaultExportScope.entries.size +
                1 +
                3 +
                UdreCentralizedReportAdapter.MIGRATED_REPORT_IDS.size
        assertEquals(90, totalCanonicalPathways)
    }

    @Test
    fun allSixThemes_darkModeWhitePaper_semanticInvariance_andReactiveCacheSignatureFlow() {
        val baselineSemantic = UdreDesignSystem.resolve(
            preset = ThemePreset.ROYAL_PURPLE,
            appearanceMode = AppearanceMode.LIGHT,
            appearance = PdfAppearancePreferences.DEFAULT,
            appLanguage = AppLanguage.BANGLA,
            family = UdreDocumentFamily.LEDGER_STATEMENT_B,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        ).theme.semantic

        ThemePreset.entries.forEach { preset ->
            AppearanceMode.entries.forEach { mode ->
                val resolved = UdreDesignSystem.resolve(
                    preset = preset,
                    appearanceMode = mode,
                    appearance = PdfAppearancePreferences.DEFAULT,
                    appLanguage = AppLanguage.BANGLA,
                    family = UdreDocumentFamily.COMMERCIAL_A,
                    pageProfile = UdrePageProfile.A4_PORTRAIT
                )
                assertEquals(
                    "PDF page background must stay crisp white (#FFFFFF) for $preset in $mode",
                    -1,
                    resolved.theme.pageBackground
                )
                assertEquals(baselineSemantic.positiveGreen, resolved.theme.semantic.positiveGreen)
                assertEquals(baselineSemantic.warningAmber, resolved.theme.semantic.warningAmber)
                assertEquals(baselineSemantic.dangerRed, resolved.theme.semantic.dangerRed)
                assertEquals(baselineSemantic.creditBlue, resolved.theme.semantic.creditBlue)
            }
        }

        val initialSig = ActivePdfDesignState.cacheSignatureFlow.value
        try {
            ActivePdfDesignState.updateSyncedState(
                themePreset = ThemePreset.OCEAN_TEAL,
                appearanceMode = AppearanceMode.DARK,
                appLanguage = AppLanguage.ENGLISH,
                appearance = PdfAppearancePreferences(
                    layoutDensity = PdfLayoutDensity.SPACIOUS,
                    documentLanguage = PdfDocumentLanguage.BILINGUAL,
                    hasExplicitLanguageOverride = true
                )
            )
            val updatedSig = ActivePdfDesignState.cacheSignatureFlow.value
            assertNotEquals("cacheSignatureFlow must emit immediately on theme/appearance sync", initialSig, updatedSig)
        } finally {
            ActivePdfDesignState.updateSyncedState(
                themePreset = ThemePreset.DEFAULT,
                appearanceMode = AppearanceMode.SYSTEM,
                appLanguage = AppLanguage.BANGLA,
                appearance = PdfAppearancePreferences.DEFAULT
            )
        }
    }

    @Test
    fun paginationStress_1Row_25Rows_and1050Rows_preserveHeadersAndZeroFooterOverlap() {
        val tokens = UdreDesignSystem.resolve(
            preset = ThemePreset.ROYAL_PURPLE,
            appearanceMode = AppearanceMode.DARK,
            appearance = PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.COMPACT,
                documentLanguage = PdfDocumentLanguage.BANGLA,
                hasExplicitLanguageOverride = true
            ),
            appLanguage = AppLanguage.BANGLA,
            family = UdreDocumentFamily.LEDGER_STATEMENT_B,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val cols = listOf(
            UdreColumnSpec("date", "তারিখ", UdreHorizontalAlignment.START, isNumeric = false, minWidthPt = 54f, maxWidthPt = 70f, weight = 0.7f, canWrap = false),
            UdreColumnSpec("ref", "রেফারেন্স", UdreHorizontalAlignment.START, isNumeric = false, minWidthPt = 70f, maxWidthPt = 90f, weight = 0.9f),
            UdreColumnSpec("details", "বিবরণ", UdreHorizontalAlignment.START, isNumeric = false, minWidthPt = 120f, weight = 2.4f),
            UdreColumnSpec("debit", "ডেবিট", UdreHorizontalAlignment.END, isNumeric = true, minWidthPt = 70f, maxWidthPt = 96f, weight = 1.0f, canWrap = false),
            UdreColumnSpec("balance", "ব্যালেন্স", UdreHorizontalAlignment.END, isNumeric = true, minWidthPt = 74f, maxWidthPt = 98f, weight = 1.0f, canWrap = false)
        )

        listOf(1, 25, 1_050).forEach { count ->
            val rows = (1..count).map { idx ->
                UdreTableRowData(
                    cells = listOf(
                        UdreTableCellData("04 Dec 2025"),
                        UdreTableCellData("TXN-${idx.toString().padStart(4, '0')}"),
                        UdreTableCellData("পাইকারি চালান ও কিস্তি সমন্বয় #$idx"),
                        UdreTableCellData("৳ ২,৫০০.০০"),
                        UdreTableCellData("৳ ${(idx * 500)}.০০", isBold = true)
                    )
                )
            }
            val plan = UdrePaginationEngine.paginate(
                UdreDocumentLayoutRequest(
                    tokens = tokens,
                    page1HeaderHeightPt = 54f,
                    nodes = listOf(
                        UdreAtomicBlockNode("party_meta", heightPt = 42f, isPage1TopMetaBlock = true),
                        UdreAtomicBlockNode("kpi_strip", heightPt = 34f, isPage1TopMetaBlock = true),
                        UdreTableBlockNode("tbl_$count", sectionTitle = "লেনদেন ($count)", columns = cols, rows = rows),
                        UdreAtomicBlockNode("closing_summary", heightPt = 72f)
                    )
                ),
                measurer
            )

            assertEquals("All $count rows must be placed", count, plan.metrics.totalTableRowsPlaced)
            assertFalse("Zero footer overlap allowed for $count rows", plan.metrics.hasAnyFooterOverlap)
            if (count == 1) {
                assertEquals(1, plan.totalPages)
            } else if (count >= 1_050) {
                assertTrue("1,050 rows must span >= 15 pages, got ${plan.totalPages}", plan.totalPages >= 15)
            }

            plan.pages.forEachIndexed { idx, page ->
                assertEquals(idx + 1, page.pageNumber)
                val hasTableRows = page.elements.any { it is UdrePlacedTableRow }
                if (page.isContinuationPage && hasTableRows) {
                    assertTrue(
                        "Continuation page ${page.pageNumber} with rows must repeat table header",
                        page.elements.any { it is UdrePlacedTableHeader && it.isContinuationRepeat }
                    )
                }
                page.elements.forEach { placed ->
                    assertTrue(
                        "Element on page ${page.pageNumber} overlaps footer (${placed.bottomY} > ${page.footerTopY})",
                        placed.bottomY <= page.footerTopY
                    )
                }
            }

            val lastPage = plan.pages.last()
            assertTrue(
                "Final closing summary must appear on last page",
                lastPage.elements.any { it is UdrePlacedAtomicBlock && it.sourceId == "closing_summary" }
            )
        }
    }
}
