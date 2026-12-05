package com.pocketdev.advance_erp.udre

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreFontWeight
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreTypography
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreAtomicBlockNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableBlockNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableCellData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableRowData
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemePreset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Headless Phase 3 Two-Pass Layout, Dynamic Pagination, Multi-Profile & 1,050-Row Stress Test.
 * Runs exclusively inside isolated `com.pocketdev.advance_erp2.communicationqa` without touching live `.v2`.
 */
@RunWith(AndroidJUnit4::class)
class UdrePhase3PaginationStressAndroidTest {

    @Test
    fun verifyTwoPassPagination_landscape_oversizedSplit_thermalRoll_and1050RowAsyncStress() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            "Phase 3 verification MUST run ONLY on com.pocketdev.advance_erp2.communicationqa",
            "com.pocketdev.advance_erp2.communicationqa",
            context.packageName
        )

        val outRoot = File(context.cacheDir, "udre_phase3_verification").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val pngDir = File(outRoot, "renders").apply { mkdirs() }
        val metricsLines = mutableListOf<String>()

        // 1. Compact A4 Portrait Ledger (42 rows, Ocean Teal, Page-1 Top <= 25% budget)
        val ledgerTokens = ActivePdfDesignState.withOverrides(
            themePreset = ThemePreset.OCEAN_TEAL,
            appearanceMode = AppearanceMode.LIGHT,
            appLanguage = AppLanguage.BANGLA,
            appearance = PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.COMPACT,
                documentLanguage = PdfDocumentLanguage.BANGLA,
                hasExplicitLanguageOverride = true
            )
        ) {
            UdreDesignSystem.resolve(
                family = UdreDocumentFamily.LEDGER_STATEMENT_B,
                pageProfile = UdrePageProfile.A4_PORTRAIT
            )
        }
        val ledgerRows = (0 until 42).map { idx -> buildLedgerRow(idx, ledgerTokens) } + buildTotalRow(ledgerTokens)
        val ledgerPdf = File(outRoot, "01_ledger_compact.pdf")
        val ledgerRes = UdrePdfRenderEngine.renderToFile(
            context = context,
            request = buildStandardRequest(
                context = context,
                tokens = ledgerTokens,
                titleBn = "গ্রাহক লেজার ও লেনদেন স্টেটমেন্ট",
                titleEn = "Customer Ledger Statement",
                subtitle = "মেসার্স আল-নূর ট্রেডিং কর্পোরেশন • CUST-101 • ০৪ নভে ২০২৫ — ০৪ ডিসে ২০২৫",
                page1HeaderH = 50f,
                nodes = listOf(
                    buildCompactKpiStripNode(context, ledgerTokens),
                    UdreTableBlockNode(
                        id = "ledger_42",
                        columns = buildLedgerColumns(ledgerTokens.effectiveLanguage),
                        rows = ledgerRows
                    ),
                    buildClosingSummaryNode(context, ledgerTokens, "৳ ৩৯,৫০০.০০")
                )
            ),
            outputFile = ledgerPdf
        )
        assertTrue("Expected multi-page ledger, got ${ledgerRes.totalPages}", ledgerRes.totalPages >= 2)
        assertFalse("Zero footer overlap allowed on ledger", ledgerRes.metrics.hasAnyFooterOverlap)
        assertTrue(
            "Ledger Page-1 top ratio (${ledgerRes.metrics.page1TopSectionRatio}) must stay <= 25.5%",
            ledgerRes.metrics.withinLedgerTopBudget
        )
        renderPagesToPng(ledgerPdf, pngDir, "01_ledger_compact", listOf(0, 1))
        metricsLines += "\"ledger42\": {\"pages\": ${ledgerRes.totalPages}, \"rows\": ${ledgerRes.metrics.totalTableRowsPlaced}, \"topRatio\": ${"%.3f".format(ledgerRes.metrics.page1TopSectionRatio)}, \"ms\": ${ledgerRes.renderDurationMs}, \"bytes\": ${ledgerRes.fileBytes}}"

        // 2. A4 Landscape Wide 8-Column Table (28 rows, Royal Purple, Bilingual)
        val landscapeTokens = UdreDesignSystem.resolve(
            preset = ThemePreset.ROYAL_PURPLE,
            appearanceMode = AppearanceMode.LIGHT,
            appearance = PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.STANDARD,
                documentLanguage = PdfDocumentLanguage.BILINGUAL,
                hasExplicitLanguageOverride = true
            ),
            appLanguage = AppLanguage.BANGLA,
            family = UdreDocumentFamily.ANALYTICS_C,
            pageProfile = UdrePageProfile.A4_LANDSCAPE
        )
        val landscapeCols = listOf(
            UdreColumnSpec("date", "Date", UdreHorizontalAlignment.START, false, 58f, maxWidthPt = 74f, weight = 0.7f, canWrap = false),
            UdreColumnSpec("ref", "Ref #", UdreHorizontalAlignment.START, false, 72f, maxWidthPt = 92f, weight = 0.8f),
            UdreColumnSpec("party", "Party / Item", UdreHorizontalAlignment.START, false, 150f, weight = 2.4f),
            UdreColumnSpec("wh", "Warehouse", UdreHorizontalAlignment.START, false, 76f, maxWidthPt = 104f, weight = 0.9f),
            UdreColumnSpec("status", "Status", UdreHorizontalAlignment.CENTER, false, 62f, maxWidthPt = 82f, weight = 0.7f, canWrap = false),
            UdreColumnSpec("fx", "FX Amount", UdreHorizontalAlignment.END, true, 76f, maxWidthPt = 104f, weight = 0.9f, canWrap = false),
            UdreColumnSpec("inflow", "Inflow (BDT)", UdreHorizontalAlignment.END, true, 80f, maxWidthPt = 110f, weight = 1.0f, canWrap = false),
            UdreColumnSpec("balance", "Balance (BDT)", UdreHorizontalAlignment.END, true, 84f, maxWidthPt = 116f, weight = 1.0f, canWrap = false)
        )
        val landscapeRows = (0 until 28).map { i ->
            UdreTableRowData(
                cells = listOf(
                    UdreTableCellData("04 Dec 2025"),
                    UdreTableCellData("SHP-2025-${100 + i}"),
                    UdreTableCellData("Shenzhen Sino-Link Smart Hardware Co. • Batch #${i + 1}", "2D Barcode Scanner Pro + 80mm Auto-Cutter"),
                    UdreTableCellData("Tejgaon WH"),
                    UdreTableCellData(
                        primaryText = if (i % 7 == 0) "DUE" else "PAID",
                        badgePair = if (i % 7 == 0) landscapeTokens.theme.semantic.warningAmber else landscapeTokens.theme.semantic.positiveGreen
                    ),
                    UdreTableCellData("CNY ${(i + 1) * 500}.00"),
                    UdreTableCellData(UdreFormatters.formatMoneyMinor((i + 1) * 850_000L, "BDT", PdfDocumentLanguage.BILINGUAL)),
                    UdreTableCellData(UdreFormatters.formatMoneyMinor((i + 1) * 1_250_000L, "BDT", PdfDocumentLanguage.BILINGUAL), isBold = true)
                )
            )
        }
        val landscapePdf = File(outRoot, "02_landscape_wide.pdf")
        val landscapeRes = UdrePdfRenderEngine.renderToFile(
            context = context,
            request = buildStandardRequest(
                context = context,
                tokens = landscapeTokens,
                titleBn = "আমদানি ও ল্যান্ডেড কস্ট ল্যান্ডস্কেপ রিপোর্ট",
                titleEn = "Import & Landed Cost Landscape Report",
                subtitle = "A4 Landscape (842×595 pt) • 8-Column Wide Layout",
                page1HeaderH = 54f,
                nodes = listOf(UdreTableBlockNode("land_28", columns = landscapeCols, rows = landscapeRows))
            ),
            outputFile = landscapePdf
        )
        assertTrue(landscapeRes.totalPages >= 2)
        assertFalse(landscapeRes.metrics.hasAnyFooterOverlap)
        renderPagesToPng(landscapePdf, pngDir, "02_landscape_wide", listOf(0, 1))
        metricsLines += "\"landscape28\": {\"pages\": ${landscapeRes.totalPages}, \"ms\": ${landscapeRes.renderDurationMs}, \"bytes\": ${landscapeRes.fileBytes}}"

        // 3. Oversized Single Row Safe Multi-Page Split (Champagne Gold)
        val goldTokens = UdreDesignSystem.resolve(
            preset = ThemePreset.CHAMPAGNE_GOLD,
            appearance = PdfAppearancePreferences.DEFAULT,
            family = UdreDocumentFamily.OPERATIONS_D,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val longLines = (1..72).joinToString("\n") { n ->
            "আইটেম লাইন #$n: কনটেইনার কার্টন CTN-${"%03d".format(n)} — ইন্ডাস্ট্রিয়াল স্ক্যানার ও পাওয়ার অ্যাডাপ্টার প্যাকিং লিস্ট"
        }
        val splitPdf = File(outRoot, "03_oversized_split.pdf")
        val splitRes = UdrePdfRenderEngine.renderToFile(
            context = context,
            request = buildStandardRequest(
                context = context,
                tokens = goldTokens,
                titleBn = "বৃহৎ সারি নিরাপদ বিভাজন পরীক্ষা",
                titleEn = "Oversized Row Safe Split Test",
                subtitle = "72-Line Single Transaction Row Across Continuation Pages",
                page1HeaderH = 52f,
                nodes = listOf(
                    UdreTableBlockNode(
                        id = "split_tbl",
                        columns = buildLedgerColumns(goldTokens.effectiveLanguage),
                        rows = listOf(
                            UdreTableRowData(
                                cells = listOf(
                                    UdreTableCellData("04 Dec 2025"),
                                    UdreTableCellData("PKL-2025-77"),
                                    UdreTableCellData(longLines),
                                    UdreTableCellData("পোস্টেড", badgePair = goldTokens.theme.semantic.positiveGreen),
                                    UdreTableCellData("৳ ২৫,৫০,০০০.০০"),
                                    UdreTableCellData("-"),
                                    UdreTableCellData("৳ ২৫,৫০,০০০.০০", isBold = true)
                                )
                            )
                        )
                    )
                )
            ),
            outputFile = splitPdf
        )
        assertTrue("Oversized row must split across >= 2 pages", splitRes.totalPages >= 2)
        assertEquals(1, splitRes.metrics.oversizedRowsSplitCount)
        assertFalse(splitRes.metrics.hasAnyFooterOverlap)
        renderPagesToPng(splitPdf, pngDir, "03_oversized_split", listOf(0, 1))
        metricsLines += "\"oversizedSplit\": {\"pages\": ${splitRes.totalPages}, \"splits\": ${splitRes.metrics.oversizedRowsSplitCount}, \"ms\": ${splitRes.renderDurationMs}}"

        // 4. 80mm Continuous Dynamic Thermal Receipt (12 long wrapped items, zero 20-char clipping)
        val thermalTokens = UdreDesignSystem.resolve(
            preset = ThemePreset.GRAPHITE,
            appearance = PdfAppearancePreferences.DEFAULT,
            family = UdreDocumentFamily.THERMAL_RECEIPT,
            pageProfile = UdrePageProfile.THERMAL_80MM
        )
        val thermalCols = listOf(
            UdreColumnSpec("item", "পণ্যের বিবরণ", UdreHorizontalAlignment.START, false, 118f, weight = 2.6f),
            UdreColumnSpec("amt", "মোট", UdreHorizontalAlignment.END, true, 64f, weight = 1.0f, canWrap = false)
        )
        val thermalRows = (1..12).map { i ->
            UdreTableRowData(
                cells = listOf(
                    UdreTableCellData(
                        primaryText = "$i. হেভি ডিউটি ইন্ডাস্ট্রিয়াল ওয়্যারলেস বারকোড স্ক্যানার প্রো মডেল #$i",
                        secondaryText = "2 × ৳ ৪,০০০.০০"
                    ),
                    UdreTableCellData("৳ ৮,০০০.০০", isBold = true)
                )
            )
        } + UdreTableRowData(
            cells = listOf(UdreTableCellData("সর্বমোট বিল", isBold = true), UdreTableCellData("৳ ৯৬,০০০.০০", isBold = true)),
            isTotalRow = true
        )
        val thermalPdf = File(outRoot, "04_thermal_80mm.pdf")
        val thermalRes = UdrePdfRenderEngine.renderToFile(
            context = context,
            request = buildStandardRequest(
                context = context,
                tokens = thermalTokens,
                titleBn = "নগদ বিক্রয় রসিদ (80mm)",
                titleEn = "POS Cash Receipt (80mm)",
                subtitle = "INV-2025-1001 • 226pt Dynamic Roll",
                page1HeaderH = 44f,
                nodes = listOf(UdreTableBlockNode("thermal_12", columns = thermalCols, rows = thermalRows))
            ),
            outputFile = thermalPdf
        )
        assertEquals(1, thermalRes.totalPages)
        assertFalse(thermalRes.metrics.hasAnyFooterOverlap)
        renderPagesToPng(thermalPdf, pngDir, "04_thermal_80mm", listOf(0), targetWidthPx = 450)
        metricsLines += "\"thermal80mm\": {\"pages\": ${thermalRes.totalPages}, \"ms\": ${thermalRes.renderDurationMs}, \"bytes\": ${thermalRes.fileBytes}}"

        // 5. 1,050-Row Cooperative Async Stress Test (Sage Green + Dark Mode white-paper invariant)
        val stressTokens = UdreDesignSystem.resolve(
            preset = ThemePreset.SAGE_GREEN,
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
        val stressRows = (0 until 1_050).map { idx -> buildLedgerRow(idx, stressTokens) }
        val stressPdf = File(outRoot, "05_stress_1050_rows.pdf")
        val stressRes = runBlocking {
            UdrePdfRenderEngine.renderToFileAsync(
                context = context,
                request = buildStandardRequest(
                    context = context,
                    tokens = stressTokens,
                    titleBn = "১,০৫০ ট্রানজ্যাকশন স্ট্রেস ও পেজিনেশন রিপোর্ট",
                    titleEn = "1,050-Row Stress & Pagination Report",
                    subtitle = "Sage Green • Dark Mode White Paper (#FFFFFF) • Compact Density",
                    page1HeaderH = 50f,
                    nodes = listOf(
                        buildCompactKpiStripNode(context, stressTokens),
                        UdreTableBlockNode(
                            id = "stress_1050",
                            columns = buildLedgerColumns(stressTokens.effectiveLanguage),
                            rows = stressRows
                        ),
                        buildClosingSummaryNode(context, stressTokens, "৳ ৩,৬৭,৫০,০০০.০০")
                    )
                ),
                outputFile = stressPdf
            )
        }
        assertEquals(1_050, stressRes.metrics.totalTableRowsPlaced)
        assertTrue("1,050 rows must span >= 20 pages, got ${stressRes.totalPages}", stressRes.totalPages >= 20)
        assertFalse("Zero footer overlap allowed across all ${stressRes.totalPages} pages", stressRes.metrics.hasAnyFooterOverlap)
        assertTrue(stressRes.fileBytes > 20_000L)
        renderPagesToPng(stressPdf, pngDir, "05_stress_1050_rows", listOf(0, stressRes.totalPages - 1))
        metricsLines += "\"stress1050\": {\"pages\": ${stressRes.totalPages}, \"rows\": ${stressRes.metrics.totalTableRowsPlaced}, \"contHeaders\": ${stressRes.metrics.continuationTableHeadersCount}, \"ms\": ${stressRes.renderDurationMs}, \"bytes\": ${stressRes.fileBytes}}"

        File(outRoot, "phase3_stress_metrics.json").writeText(
            "{\n  ${metricsLines.joinToString(",\n  ")}\n}\n",
            Charsets.UTF_8
        )
    }

    private fun buildLedgerColumns(lang: PdfDocumentLanguage) = listOf(
        UdreColumnSpec("date", UdreLocalizer.text("তারিখ", "Date", lang), UdreHorizontalAlignment.START, false, 48f, maxWidthPt = 64f, weight = 0.6f, canWrap = false),
        UdreColumnSpec("ref", UdreLocalizer.text("রেফারেন্স", "Ref #", lang), UdreHorizontalAlignment.START, false, 62f, maxWidthPt = 80f, weight = 0.8f),
        UdreColumnSpec("desc", UdreLocalizer.text("বিবরণ / পার্টি", "Details / Party", lang), UdreHorizontalAlignment.START, false, 120f, weight = 2.6f),
        UdreColumnSpec("status", UdreLocalizer.text("অবস্থা", "Status", lang), UdreHorizontalAlignment.CENTER, false, 48f, maxWidthPt = 66f, weight = 0.6f, canWrap = false),
        UdreColumnSpec("debit", UdreLocalizer.text("ডেবিট", "Debit", lang), UdreHorizontalAlignment.END, true, 64f, maxWidthPt = 88f, weight = 0.9f, canWrap = false),
        UdreColumnSpec("credit", UdreLocalizer.text("ক্রেডিট", "Credit", lang), UdreHorizontalAlignment.END, true, 64f, maxWidthPt = 88f, weight = 0.9f, canWrap = false),
        UdreColumnSpec("bal", UdreLocalizer.text("ব্যালেন্স", "Balance", lang), UdreHorizontalAlignment.END, true, 70f, maxWidthPt = 94f, weight = 1.0f, canWrap = false)
    )

    private fun buildLedgerRow(idx: Int, tokens: UdreMasterTokens): UdreTableRowData {
        val isCredit = idx % 2 == 1
        val isCancelled = idx > 0 && idx % 17 == 0
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val statusText = when {
            isCancelled -> "বাতিল"
            isCredit -> "আদায়"
            else -> "পোস্টেড"
        }
        val statusBadge = when {
            isCancelled -> sem.dangerRed
            isCredit -> sem.positiveGreen
            else -> sem.neutralTheme
        }
        return UdreTableRowData(
            cells = listOf(
                UdreTableCellData("04 Dec 25"),
                UdreTableCellData("INV-${1001 + idx}"),
                UdreTableCellData(
                    primaryText = if (idx % 3 == 0) {
                        "মেসার্স আল-নূর ট্রেডিং কর্পোরেশন • ব্যাচ #${idx + 1}"
                    } else {
                        "বসুন্ধরা ইলেকট্রনিক্স অ্যান্ড হার্ডওয়্যার হাব #${idx + 1}"
                    },
                    secondaryText = if (idx % 6 == 0) "CNY @ 17.0000 BDT • চালান সমন্বয়" else null
                ),
                UdreTableCellData(statusText, badgePair = statusBadge),
                UdreTableCellData(
                    primaryText = if (!isCredit) UdreFormatters.formatMoneyMinor((idx + 1) * 125_000L, "BDT", lang) else "",
                    textColorArgb = sem.positiveGreen.foreground
                ),
                UdreTableCellData(
                    primaryText = if (isCredit) UdreFormatters.formatMoneyMinor((idx + 1) * 95_000L, "BDT", lang) else "",
                    textColorArgb = sem.dangerRed.foreground
                ),
                UdreTableCellData(
                    primaryText = UdreFormatters.formatMoneyMinor((idx + 1) * 350_000L, "BDT", lang),
                    isBold = true
                )
            ),
            isCancelledOrReversed = isCancelled
        )
    }

    private fun buildTotalRow(tokens: UdreMasterTokens): UdreTableRowData {
        val lang = tokens.effectiveLanguage
        return UdreTableRowData(
            cells = listOf(
                UdreTableCellData(""),
                UdreTableCellData("সর্বমোট", isBold = true),
                UdreTableCellData("৪২টি সক্রিয় লেনদেনের সারসংক্ষেপ", isBold = true),
                UdreTableCellData(""),
                UdreTableCellData(UdreFormatters.formatMoneyMinor(12_600_000L, "BDT", lang), isBold = true),
                UdreTableCellData(UdreFormatters.formatMoneyMinor(8_650_000L, "BDT", lang), isBold = true),
                UdreTableCellData(UdreFormatters.formatMoneyMinor(3_950_000L, "BDT", lang), isBold = true)
            ),
            isTotalRow = true
        )
    }

    private fun buildCompactKpiStripNode(context: Context, tokens: UdreMasterTokens): UdreAtomicBlockNode {
        val h = tokens.spacing.kpiCardHeightPt
        return UdreAtomicBlockNode(
            id = "compact_kpi_strip",
            heightPt = h,
            isPage1TopMetaBlock = true
        ) { canvas, rect, t ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val items = listOf(
                Triple("প্রারম্ভিক জের", "৳ ১৫,০০০.০০", t.theme.semantic.neutralTheme),
                Triple("মোট ডেবিট", "৳ ১,২৬,০০০.০০", t.theme.semantic.positiveGreen),
                Triple("মোট ক্রেডিট", "৳ ৮৬,৫০০.০০", t.theme.semantic.warningAmber),
                Triple("সমাপনী বকেয়া", "৳ ৩৯,৫০০.০০", t.theme.semantic.dangerRed)
            )
            val gap = t.spacing.kpiGapPt
            val cardW = (rect.width() - gap * (items.size - 1)) / items.size
            items.forEachIndexed { idx, (lbl, value, sem) ->
                val left = rect.left + idx * (cardW + gap)
                val box = RectF(left, rect.top, left + cardW, rect.bottom)
                paint.style = Paint.Style.FILL
                paint.color = sem.background
                canvas.drawRoundRect(box, t.radiusAndStroke.kpiRadiusPt, t.radiusAndStroke.kpiRadiusPt, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = t.radiusAndStroke.hairlineStrokePt
                paint.color = sem.border
                canvas.drawRoundRect(box, t.radiusAndStroke.kpiRadiusPt, t.radiusAndStroke.kpiRadiusPt, paint)
                paint.style = Paint.Style.FILL

                val lp = UdreTypography.textPaint(context, t.typography.kpiLabelPt, sem.foreground, UdreFontWeight.MEDIUM)
                val vp = UdreTypography.textPaint(context, t.typography.kpiValuePt, sem.foreground, UdreFontWeight.BOLD, tabularNumbers = true)
                UdreTypography.drawFittedSingleLine(canvas, lbl, left + 6f, rect.top + h * 0.38f, cardW - 12f, lp, Paint.Align.LEFT, t.typography.minReadableFloorPt)
                UdreTypography.drawFittedSingleLine(canvas, value, left + 6f, rect.top + h * 0.80f, cardW - 12f, vp, Paint.Align.LEFT, t.typography.minReadableFloorPt)
            }
        }
    }

    private fun buildClosingSummaryNode(context: Context, tokens: UdreMasterTokens, closingText: String): UdreAtomicBlockNode =
        UdreAtomicBlockNode(id = "closing_summary", heightPt = 44f) { canvas, rect, t ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.style = Paint.Style.FILL
            paint.color = t.theme.highlightBackground
            canvas.drawRoundRect(rect, t.radiusAndStroke.cardRadiusPt, t.radiusAndStroke.cardRadiusPt, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = t.radiusAndStroke.borderStrokePt
            paint.color = t.theme.highlightBorder
            canvas.drawRoundRect(rect, t.radiusAndStroke.cardRadiusPt, t.radiusAndStroke.cardRadiusPt, paint)
            paint.style = Paint.Style.FILL

            val lp = UdreTypography.textPaint(context, t.typography.summaryLabelPt, t.theme.primaryDeep, UdreFontWeight.BOLD)
            val vp = UdreTypography.textPaint(context, t.typography.heroBalancePt, t.theme.primaryDeep, UdreFontWeight.BOLD, tabularNumbers = true)
            canvas.drawText("সমাপনী জের / Closing Balance (ফুটার ওভারল্যাপমুক্ত রিজার্ভেশন)", rect.left + 10f, rect.centerY() + 3f, lp)
            UdreTypography.drawFittedSingleLine(canvas, closingText, rect.right - 10f, rect.centerY() + 4f, 160f, vp, Paint.Align.RIGHT, t.typography.minReadableFloorPt)
        }

    private fun buildStandardRequest(
        context: Context,
        tokens: UdreMasterTokens,
        titleBn: String,
        titleEn: String,
        subtitle: String,
        page1HeaderH: Float,
        nodes: List<com.pocketdev.advance_erp.core.pdf.udre.layout.UdreLayoutNode>
    ): UdreDocumentLayoutRequest {
        val marginX = tokens.spacing.pageMarginHorizontalPt
        val lang = tokens.effectiveLanguage
        val isRoll = tokens.pageProfile.isContinuousRoll
        val title = UdreLocalizer.text(titleBn, titleEn, lang)

        return UdreDocumentLayoutRequest(
            tokens = tokens,
            page1HeaderHeightPt = page1HeaderH,
            drawPage1Header = { canvas, rect, t ->
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                if (isRoll) {
                    val cp = UdreTypography.textPaint(context, t.typography.companyNamePt, t.theme.textPrimary, UdreFontWeight.BOLD)
                    val tp = UdreTypography.textPaint(context, t.typography.metaLabelPt, t.theme.textSecondary, UdreFontWeight.REGULAR)
                    UdreTypography.drawFittedSingleLine(canvas, "DELTA APEX TRADING BD", rect.centerX(), rect.top + 14f, rect.width() - 16f, cp, Paint.Align.CENTER, t.typography.minReadableFloorPt)
                    UdreTypography.drawFittedSingleLine(canvas, title, rect.centerX(), rect.top + 28f, rect.width() - 16f, tp, Paint.Align.CENTER, t.typography.minReadableFloorPt)
                    UdreTypography.drawFittedSingleLine(canvas, subtitle, rect.centerX(), rect.top + 40f, rect.width() - 16f, tp, Paint.Align.CENTER, t.typography.minReadableFloorPt)
                } else {
                    paint.shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        t.theme.headerGradientStart, t.theme.headerGradientEnd,
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(rect, paint)
                    paint.shader = null

                    val rightReserveW = rect.width() * 0.42f
                    val leftMaxW = (rect.width() - marginX * 2f - rightReserveW - 12f).coerceAtLeast(120f)
                    val compP = UdreTypography.textPaint(context, t.typography.companyNamePt, t.theme.onHeaderPrimary, UdreFontWeight.BOLD)
                    val subP = UdreTypography.textPaint(context, t.typography.metaLabelPt, t.theme.onHeaderSecondary, UdreFontWeight.REGULAR)
                    val titleP = UdreTypography.textPaint(context, t.typography.documentTitlePt, t.theme.onHeaderPrimary, UdreFontWeight.BOLD)

                    UdreTypography.drawFittedSingleLine(canvas, "DELTA APEX TRADING BD (অডিট ডেমো)", marginX, rect.top + rect.height() * 0.44f, leftMaxW, compP, Paint.Align.LEFT, t.typography.minReadableFloorPt)
                    UdreTypography.drawFittedSingleLine(canvas, subtitle, marginX, rect.top + rect.height() * 0.78f, leftMaxW + 40f, subP, Paint.Align.LEFT, t.typography.minReadableFloorPt)
                    UdreTypography.drawFittedSingleLine(canvas, title, rect.right - marginX, rect.top + rect.height() * 0.48f, rightReserveW, titleP, Paint.Align.RIGHT, t.typography.minReadableFloorPt)
                }
            },
            drawContinuationHeader = { canvas, rect, t, pageNo, totalPages ->
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                paint.color = t.theme.cardAltBackground
                canvas.drawRect(rect, paint)
                paint.color = t.theme.primary
                canvas.drawRect(rect.left, rect.bottom - 1.5f, rect.right, rect.bottom, paint)

                val lp = UdreTypography.textPaint(context, t.typography.sectionTitlePt, t.theme.primaryDeep, UdreFontWeight.BOLD)
                val rp = UdreTypography.textPaint(context, t.typography.metaLabelPt, t.theme.textSecondary, UdreFontWeight.MEDIUM)
                val baseY = rect.top + rect.height() * 0.64f
                UdreTypography.drawFittedSingleLine(canvas, "DELTA APEX TRADING BD • $title", marginX, baseY, rect.width() * 0.65f, lp, Paint.Align.LEFT, t.typography.minReadableFloorPt)
                UdreTypography.drawFittedSingleLine(canvas, UdreFormatters.formatPageNumber(pageNo, totalPages, lang), rect.right - marginX, baseY, rect.width() * 0.28f, rp, Paint.Align.RIGHT, t.typography.minReadableFloorPt)
            },
            drawFooter = { canvas, rect, t, pageNo, totalPages ->
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                if (isRoll) {
                    val fp = UdreTypography.textPaint(context, t.typography.footerPt, t.theme.textSecondary, UdreFontWeight.MEDIUM)
                    UdreTypography.drawFittedSingleLine(canvas, "ধন্যবাদ, আবার আসবেন! • ADVANCE ERP", rect.centerX(), rect.centerY() + 3f, rect.width() - 16f, fp, Paint.Align.CENTER, t.typography.minReadableFloorPt)
                } else {
                    paint.shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        t.theme.footerGradientStart, t.theme.footerGradientEnd,
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(rect, paint)
                    paint.shader = null
                    val fp = UdreTypography.textPaint(context, t.typography.footerPt, t.theme.onFooterBand, UdreFontWeight.MEDIUM)
                    val baseY = rect.top + rect.height() * 0.64f
                    canvas.drawText("ADVANCE ERP • UDRE Phase 3 Two-Pass Engine", marginX, baseY, fp)
                    UdreTypography.drawFittedSingleLine(canvas, UdreFormatters.formatPageNumber(pageNo, totalPages, lang), rect.right - marginX, baseY, 170f, fp, Paint.Align.RIGHT, t.typography.minReadableFloorPt)
                }
            },
            nodes = nodes
        )
    }

    private fun renderPagesToPng(
        pdfFile: File,
        pngDir: File,
        prefix: String,
        pageIndices: List<Int>,
        targetWidthPx: Int = 720
    ) {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                pageIndices.distinct().forEach { idx ->
                    assertTrue("Page index $idx out of bounds (${renderer.pageCount}) for $prefix", idx in 0 until renderer.pageCount)
                    renderer.openPage(idx).use { page ->
                        val h = ((targetWidthPx.toFloat() * page.height) / page.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(targetWidthPx, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        // Assert pure white margin paper invariant
                        assertEquals("Margin paper must be white for $prefix p${idx + 1}", Color.WHITE, bmp.getPixel(4, h / 2))

                        val suffix = if (idx == renderer.pageCount - 1 && idx > 1) "last" else "p${idx + 1}"
                        FileOutputStream(File(pngDir, "${prefix}_${suffix}.png")).use { fos ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 88, fos)
                            fos.flush()
                        }
                        bmp.recycle()
                    }
                }
            }
        }
    }
}
