package com.pocketdev.advance_erp

import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreFontWeight
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.layout.PureJvmUdreTextMeasurer
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreAtomicBlockNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnLayoutEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreLabelGridPaginator
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePaginationEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePlacedAtomicBlock
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePlacedTableHeader
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePlacedTableRow
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreSpacerNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableBlockNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableCellData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableRowData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTextBlockNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTextStyle
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class UdrePhase3LayoutPaginationTest {

    private val measurer = PureJvmUdreTextMeasurer()

    private fun ledgerColumns() = listOf(
        UdreColumnSpec("date", "তারিখ", UdreHorizontalAlignment.START, isNumeric = false, minWidthPt = 52f, maxWidthPt = 68f, weight = 0.6f, canWrap = false),
        UdreColumnSpec("ref", "রেফারেন্স", UdreHorizontalAlignment.START, isNumeric = false, minWidthPt = 64f, maxWidthPt = 84f, weight = 0.8f),
        UdreColumnSpec("party", "বিবরণ / পার্টি", UdreHorizontalAlignment.START, isNumeric = false, minWidthPt = 110f, weight = 2.6f),
        UdreColumnSpec("status", "স্ট্যাটাস", UdreHorizontalAlignment.CENTER, isNumeric = false, minWidthPt = 50f, maxWidthPt = 68f, weight = 0.6f, canWrap = false),
        UdreColumnSpec("debit", "ডেবিট / ইনফ্লো", UdreHorizontalAlignment.END, isNumeric = true, minWidthPt = 66f, maxWidthPt = 92f, weight = 0.9f, canWrap = false),
        UdreColumnSpec("credit", "ক্রেডিট / আউটফ্লো", UdreHorizontalAlignment.END, isNumeric = true, minWidthPt = 66f, maxWidthPt = 92f, weight = 0.9f, canWrap = false),
        UdreColumnSpec("balance", "ব্যালেন্স", UdreHorizontalAlignment.END, isNumeric = true, minWidthPt = 72f, maxWidthPt = 98f, weight = 1.0f, canWrap = false)
    )

    private fun sampleRow(idx: Int): UdreTableRowData {
        val isCredit = idx % 2 == 1
        val isCancelled = idx > 0 && idx % 25 == 0
        val debitStr = if (!isCredit) UdreFormatters.formatMoneyMinor((idx + 1) * 125_000L, "BDT", PdfDocumentLanguage.BANGLA) else ""
        val creditStr = if (isCredit) UdreFormatters.formatMoneyMinor((idx + 1) * 95_000L, "BDT", PdfDocumentLanguage.BANGLA) else ""
        val balStr = UdreFormatters.formatMoneyMinor((idx + 1) * 350_000L, "BDT", PdfDocumentLanguage.BANGLA)
        return UdreTableRowData(
            cells = listOf(
                UdreTableCellData("04 Dec 2025"),
                UdreTableCellData("INV-2025-${1000 + idx}"),
                UdreTableCellData(
                    primaryText = "মেসার্স আল-নূর ট্রেডিং কর্পোরেশন • ব্যাচ #${idx + 1}",
                    secondaryText = if (idx % 5 == 0) "CNY @ 17.0000 BDT • চট্টগ্রাম ওয়্যারহাউস" else null
                ),
                UdreTableCellData(if (isCancelled) "বাতিল" else if (isCredit) "পরিশোধিত" else "পোস্টেড"),
                UdreTableCellData(debitStr),
                UdreTableCellData(creditStr),
                UdreTableCellData(balStr, isBold = true)
            ),
            isCancelledOrReversed = isCancelled
        )
    }

    @Test
    fun columnDistribution_preventsOverlap_enforcesRightAlignedNumerics_andMatchesUsableWidth() {
        val portraitTokens = UdreDesignSystem.resolve(
            preset = ThemePreset.ROYAL_PURPLE,
            appearance = PdfAppearancePreferences.DEFAULT,
            family = UdreDocumentFamily.LEDGER_STATEMENT_B,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val landscapeTokens = UdreDesignSystem.resolve(
            preset = ThemePreset.OCEAN_TEAL,
            appearance = PdfAppearancePreferences.DEFAULT,
            family = UdreDocumentFamily.LEDGER_STATEMENT_B,
            pageProfile = UdrePageProfile.A4_LANDSCAPE
        )

        val rows = (0 until 320).map { sampleRow(it) } + UdreTableRowData(
            cells = listOf(
                UdreTableCellData("04 Dec 2025"),
                UdreTableCellData("INV-BIG-999"),
                UdreTableCellData("অত্যন্ত বড় কর্পোরেট সাপ্লাইয়ার ও লজিস্টিকস"),
                UdreTableCellData("পোস্টেড"),
                UdreTableCellData("৳ ৯,৯৯,৯৯,৯৯৯.০০"),
                UdreTableCellData("৳ ৮,৮৮,৮৮,৮৮৮.০০"),
                UdreTableCellData("৳ ১,১১,১১,১১১.০০", isBold = true)
            )
        )

        listOf(portraitTokens, landscapeTokens).forEach { tokens ->
            val resolved = UdreColumnLayoutEngine.distribute(
                columns = ledgerColumns(),
                rows = rows,
                usableWidthPt = tokens.spacing.usableWidthPt,
                tokens = tokens,
                measurer = measurer
            )
            assertEquals(7, resolved.size)
            val totalW = resolved.sumOf { it.widthPt.toDouble() }.toFloat()
            assertTrue(
                "Sum of column widths ($totalW) must match usableWidth (${tokens.spacing.usableWidthPt})",
                abs(totalW - tokens.spacing.usableWidthPt) < 0.05f
            )

            // Zero overlap: contiguous strictly increasing column boundaries
            for (i in 0 until resolved.lastIndex) {
                assertEquals(resolved[i].rightOffsetPt, resolved[i + 1].xOffsetPt, 0.01f)
            }
            // Numeric columns strictly right-aligned
            resolved.filter { it.spec.isNumeric }.forEach { col ->
                assertEquals(UdreHorizontalAlignment.END, col.effectiveAlignment)
                assertTrue("Numeric column ${col.spec.id} too narrow: ${col.widthPt}", col.widthPt >= col.spec.minWidthPt)
            }
        }
    }

    @Test
    fun emptyNodesCollapse_keepWithNextPreventsOrphans_andLedgerTopBudgetTracked() {
        val tokens = UdreDesignSystem.resolve(
            preset = ThemePreset.OCEAN_TEAL,
            appearance = PdfAppearancePreferences.DEFAULT,
            family = UdreDocumentFamily.LEDGER_STATEMENT_B,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val bodyStyle = UdreTextStyle(tokens.typography.metaValuePt, UdreFontWeight.REGULAR, tokens.theme.textPrimary)

        val request = UdreDocumentLayoutRequest(
            tokens = tokens,
            page1HeaderHeightPt = 52f,
            nodes = listOf(
                UdreAtomicBlockNode("party_compact", heightPt = 44f, isPage1TopMetaBlock = true),
                UdreAtomicBlockNode("kpi_single_row", heightPt = 34f, isPage1TopMetaBlock = true),
                UdreAtomicBlockNode("empty_optional_logo", heightPt = 28f, isEmpty = true),
                UdreTextBlockNode("empty_notes", text = "   ", style = bodyStyle),
                UdreSpacerNode("zero_spacer", heightPt = 0f),
                UdreTableBlockNode(
                    id = "ledger_tbl",
                    columns = ledgerColumns(),
                    rows = (0 until 20).map { sampleRow(it) }
                ),
                UdreAtomicBlockNode("summary_heading", heightPt = 18f, keepWithNext = true),
                UdreAtomicBlockNode("summary_card", heightPt = 92f)
            )
        )

        val doc = UdrePaginationEngine.paginate(request, measurer)
        assertEquals(3, doc.metrics.collapsedEmptyNodesCount)
        assertFalse("No element may overlap footer", doc.metrics.hasAnyFooterOverlap)
        assertTrue(
            "Compact ledger top ratio (${doc.metrics.page1TopSectionRatio}) should fit 20-25% budget",
            doc.metrics.withinLedgerTopBudget
        )

        // Ensure summary_heading and summary_card are placed on the exact same page (no orphan heading!)
        val headingPage = doc.pages.first { p -> p.elements.any { it is UdrePlacedAtomicBlock && it.sourceId == "summary_heading" } }.pageNumber
        val cardPage = doc.pages.first { p -> p.elements.any { it is UdrePlacedAtomicBlock && it.sourceId == "summary_card" } }.pageNumber
        assertEquals("keepWithNext heading must stay with its summary card", headingPage, cardPage)
    }

    @Test
    fun standardRowsNeverSplit_andOversizedSingleRowSplitsSafelyAcrossPagesWithRepeatedHeader() {
        val tokens = UdreDesignSystem.resolve(
            preset = ThemePreset.ROYAL_PURPLE,
            appearance = PdfAppearancePreferences.DEFAULT,
            family = UdreDocumentFamily.LEDGER_STATEMENT_B,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )

        // 1. Standard multi-page rows -> row-split protection (zero split continuations)
        val normalRows = (0 until 60).map { sampleRow(it) }
        val normalDoc = UdrePaginationEngine.paginate(
            UdreDocumentLayoutRequest(
                tokens = tokens,
                page1HeaderHeightPt = 56f,
                nodes = listOf(UdreTableBlockNode("normal_tbl", columns = ledgerColumns(), rows = normalRows))
            ),
            measurer
        )
        assertTrue(normalDoc.totalPages >= 2)
        assertEquals(60, normalDoc.metrics.totalTableRowsPlaced)
        assertEquals(0, normalDoc.metrics.oversizedRowsSplitCount)
        assertFalse(normalDoc.metrics.hasAnyFooterOverlap)
        assertTrue(normalDoc.metrics.continuationTableHeadersCount >= normalDoc.totalPages - 1)
        normalDoc.pages.forEach { page ->
            val rowsOnPage = page.elements.filterIsInstance<UdrePlacedTableRow>()
            assertTrue(rowsOnPage.none { it.isSplitContinuation })
            if (page.isContinuationPage) {
                assertTrue(
                    "Continuation page ${page.pageNumber} must repeat table header",
                    page.elements.any { it is UdrePlacedTableHeader && it.isContinuationRepeat }
                )
            }
        }

        // 2. Oversized single row (85 wrapped lines taller than an entire A4 page)
        val massiveMemo = (1..85).joinToString("\n") { line ->
            "লাইন #$line: দীর্ঘ বিবরণ — ওভারসাইজড ট্রানজ্যাকশন ব্যাচ ও কাস্টমস ক্লিয়ারেন্স নোট"
        }
        val oversizedRow = UdreTableRowData(
            cells = listOf(
                UdreTableCellData("04 Dec 2025"),
                UdreTableCellData("INV-MEGA-001"),
                UdreTableCellData(primaryText = massiveMemo),
                UdreTableCellData("পোস্টেড"),
                UdreTableCellData("৳ ৫০,০০,০০০.০০"),
                UdreTableCellData(""),
                UdreTableCellData("৳ ৫০,০০,০০০.০০", isBold = true)
            )
        )
        val splitDoc = UdrePaginationEngine.paginate(
            UdreDocumentLayoutRequest(
                tokens = tokens,
                page1HeaderHeightPt = 56f,
                nodes = listOf(UdreTableBlockNode("mega_tbl", columns = ledgerColumns(), rows = listOf(oversizedRow)))
            ),
            measurer
        )
        assertTrue("Oversized row must span >= 2 pages", splitDoc.totalPages >= 2)
        assertEquals(1, splitDoc.metrics.oversizedRowsSplitCount)
        assertEquals(1, splitDoc.metrics.totalTableRowsPlaced)
        assertFalse("Oversized split slices must never overlap footer", splitDoc.metrics.hasAnyFooterOverlap)
        val allSlices = splitDoc.pages.flatMap { it.elements.filterIsInstance<UdrePlacedTableRow>() }
        assertTrue(allSlices.size >= 2)
        assertTrue(allSlices.any { it.isSplitContinuation })
        // Every single line from the 85-line memo must be preserved across slices
        val totalRenderedPrimaryLines = allSlices.sumOf { it.cellSlices[2].primaryLines.size }
        assertTrue("Expected all >= 85 wrapped lines preserved, got $totalRenderedPrimaryLines", totalRenderedPrimaryLines >= 85)
    }

    @Test
    fun thermalRollDynamicHeight_andPhysicalLabelGridProfiles_preserveExactDimensions() {
        // 80mm & 58mm continuous rolls grow dynamically with zero clipping and 1 page
        listOf(UdrePageProfile.THERMAL_80MM to 226, UdrePageProfile.THERMAL_58MM to 164).forEach { (profile, expectedW) ->
            val tokens = UdreDesignSystem.resolve(
                preset = ThemePreset.GRAPHITE,
                appearance = PdfAppearancePreferences.DEFAULT,
                family = UdreDocumentFamily.THERMAL_RECEIPT,
                pageProfile = profile
            )
            val cols = listOf(
                UdreColumnSpec("item", "পণ্য", UdreHorizontalAlignment.START, isNumeric = false, minWidthPt = 70f, weight = 2.5f),
                UdreColumnSpec("total", "মোট", UdreHorizontalAlignment.END, isNumeric = true, minWidthPt = 48f, weight = 1f, canWrap = false)
            )
            val shortRows = listOf(
                UdreTableRowData(listOf(UdreTableCellData("Wireless Scanner Pro", "2 x ৳4,000.00"), UdreTableCellData("৳8,000.00")))
            )
            val longRows = (1..30).map { i ->
                UdreTableRowData(
                    listOf(
                        UdreTableCellData("হাই-স্পিড ইন্ডাস্ট্রিয়াল প্রিন্টার ও বারকোড কিট #$i", "3 x ৳5,200.00"),
                        UdreTableCellData("৳15,600.00")
                    )
                )
            }

            val shortPlan = UdrePaginationEngine.paginate(
                UdreDocumentLayoutRequest(tokens = tokens, page1HeaderHeightPt = 50f, nodes = listOf(UdreTableBlockNode("t", columns = cols, rows = shortRows))),
                measurer
            )
            val longPlan = UdrePaginationEngine.paginate(
                UdreDocumentLayoutRequest(tokens = tokens, page1HeaderHeightPt = 50f, nodes = listOf(UdreTableBlockNode("t", columns = cols, rows = longRows))),
                measurer
            )
            assertEquals(1, shortPlan.totalPages)
            assertEquals(1, longPlan.totalPages)
            assertEquals(expectedW, shortPlan.pages[0].pageWidthPt)
            assertEquals(expectedW, longPlan.pages[0].pageWidthPt)
            assertTrue("Long receipt must dynamically grow taller than short receipt", longPlan.pages[0].pageHeightPt > shortPlan.pages[0].pageHeightPt + 400)
            assertFalse(longPlan.metrics.hasAnyFooterOverlap)
        }

        // Physical label grids preserve exact existing mm/pt dimensions
        val roll50x30 = UdreLabelGridPaginator.paginate(UdrePageProfile.LABEL_THERMAL_50X30, totalLabels = 5)
        assertEquals(142, roll50x30.pageWidthPt)
        assertEquals(85, roll50x30.pageHeightPt)
        assertEquals(5, roll50x30.totalPages)
        assertEquals(5, roll50x30.slots.size)

        val a4x24 = UdreLabelGridPaginator.paginate(UdrePageProfile.LABEL_A4_STICKER_24, totalLabels = 50)
        assertEquals(595, a4x24.pageWidthPt)
        assertEquals(842, a4x24.pageHeightPt)
        assertEquals(3, a4x24.totalPages)
        assertEquals(50, a4x24.slots.size)

        val a4x30 = UdreLabelGridPaginator.paginate(UdrePageProfile.LABEL_A4_STICKER_30, totalLabels = 60)
        assertEquals(2, a4x30.totalPages)

        val cartons = UdreLabelGridPaginator.paginate(UdrePageProfile.LABEL_CARTON_A4, totalLabels = 5)
        assertEquals(3, cartons.totalPages)
    }

    @Test
    fun stressScale_1To1200Rows_paginatesFastWithZeroDrops_exactTotalPages_andZeroFooterOverlap() {
        val tokens = UdreDesignSystem.resolve(
            preset = ThemePreset.SAGE_GREEN,
            appearance = PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.COMPACT,
                documentLanguage = PdfDocumentLanguage.BANGLA,
                hasExplicitLanguageOverride = true
            ),
            appLanguage = AppLanguage.BANGLA,
            appearanceMode = AppearanceMode.DARK,
            family = UdreDocumentFamily.LEDGER_STATEMENT_B,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )

        listOf(1, 35, 250, 1_200).forEach { count ->
            val rows = (0 until count).map { sampleRow(it) }
            val startMs = System.currentTimeMillis()
            val plan = UdrePaginationEngine.paginate(
                UdreDocumentLayoutRequest(
                    tokens = tokens,
                    page1HeaderHeightPt = 54f,
                    nodes = listOf(
                        UdreAtomicBlockNode("party_header", heightPt = 40f, isPage1TopMetaBlock = true),
                        UdreAtomicBlockNode("kpi_strip", heightPt = 34f, isPage1TopMetaBlock = true),
                        UdreTableBlockNode(
                            id = "stress_tbl_$count",
                            sectionTitle = "লেনদেন তালিকা ($count টি)",
                            columns = ledgerColumns(),
                            rows = rows
                        ),
                        UdreAtomicBlockNode("closing_summary", heightPt = 76f)
                    )
                ),
                measurer
            )
            val elapsedMs = System.currentTimeMillis() - startMs

            assertEquals("Every row must be placed for count=$count", count, plan.metrics.totalTableRowsPlaced)
            assertFalse("Zero footer overlap allowed for count=$count", plan.metrics.hasAnyFooterOverlap)
            assertEquals(plan.totalPages, plan.pages.last().pageNumber)
            if (count == 1) {
                assertEquals(1, plan.totalPages)
            } else if (count >= 1_200) {
                assertTrue("1,200 rows should span >= 25 pages, got ${plan.totalPages}", plan.totalPages >= 25)
                assertTrue("1,200 row pagination took too long (${elapsedMs}ms)", elapsedMs < 5_000L)
            }
            // Verify closing_summary sits cleanly on the last page above footerTopY
            val lastPage = plan.pages.last()
            val closing = lastPage.elements.filterIsInstance<UdrePlacedAtomicBlock>().firstOrNull { it.sourceId == "closing_summary" }
            assertTrue("Closing summary must be placed on final page for count=$count", closing != null)
            assertTrue("Closing summary must not touch footer", closing!!.bottomY <= lastPage.footerTopY)
        }
    }
}
