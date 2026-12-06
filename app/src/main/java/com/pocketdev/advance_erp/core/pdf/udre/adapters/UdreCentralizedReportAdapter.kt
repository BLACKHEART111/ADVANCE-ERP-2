package com.pocketdev.advance_erp.core.pdf.udre.adapters

import android.content.Context
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.CentralizedPdfReport
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.UdreBrandingResolver
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreChartDataPoint
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreChartSpec
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreChartType
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableCellData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableRowData
import com.pocketdev.advance_erp.core.pdf.udre.templates.AnalyticsTableSection
import com.pocketdev.advance_erp.core.pdf.udre.templates.BusinessAnalyticsInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.FinancialReportInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.FinancialStatementSection
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateCBusinessAnalytics
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateFFinancialReport
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import java.io.File
import kotlin.math.abs

/**
 * Phase 5 UDRE Adapter for the 11 Ledger & Financial Reports in `CentralizedPdfEngine`:
 * - Template B family (4 reports): `RPT-05-SALES-DUE`, `RPT-06-CUSTOMER-LEDGER`, `RPT-13-SUPPLIER-LEDGER`, `RPT-29-GENERAL-LEDGER`
 * - Template F family (7 reports): `RPT-27-CHART-OF-ACCOUNTS`, `RPT-30-TRIAL-BALANCE`, `RPT-31-PROFIT-AND-LOSS`,
 *   `RPT-32-BALANCE-SHEET`, `RPT-33-CASH-FLOW`, `RPT-34-CASH-BANK-REGISTER`, `RPT-36-AR-AGING`
 *
 * Eliminates legacy `CentralizedPdfEngine` KPI horizontal overflow and 20pt single-line truncation
 * while preserving 100% of section rows, summary rows, filters, and report IDs.
 */
object UdreCentralizedReportAdapter {

    val PHASE5_LEDGER_REPORT_IDS: Set<String> = setOf(
        "RPT-05-SALES-DUE",
        "RPT-06-CUSTOMER-LEDGER",
        "RPT-13-SUPPLIER-LEDGER",
        "RPT-29-GENERAL-LEDGER"
    )

    val PHASE5_FINANCIAL_REPORT_IDS: Set<String> = setOf(
        "RPT-27-CHART-OF-ACCOUNTS",
        "RPT-30-TRIAL-BALANCE",
        "RPT-31-PROFIT-AND-LOSS",
        "RPT-32-BALANCE-SHEET",
        "RPT-33-CASH-FLOW",
        "RPT-34-CASH-BANK-REGISTER",
        "RPT-36-AR-AGING"
    )

    val PHASE5_ALL_REPORT_IDS: Set<String> = PHASE5_LEDGER_REPORT_IDS + PHASE5_FINANCIAL_REPORT_IDS

    val PHASE6_COMMERCIAL_REPORT_IDS: Set<String> = setOf(
        "RPT-01-SALES-INVOICE",
        "RPT-07-SALES-RETURN",
        "RPT-43-DELIVERY-CHALLAN",
        "RPT-44-QUOTATION"
    )

    val PHASE6_VOUCHER_REPORT_IDS: Set<String> = setOf(
        "RPT-28-JOURNAL-VOUCHER",
        "RPT-35-EXPENSE-SUMMARY"
    )

    val PHASE6_ALL_REPORT_IDS: Set<String> = PHASE6_COMMERCIAL_REPORT_IDS + PHASE6_VOUCHER_REPORT_IDS

    val PHASE7_OPERATIONS_REPORT_IDS: Set<String> = setOf(
        "RPT-08-PURCHASE-ORDER",
        "RPT-09-PURCHASE-SUMMARY",
        "RPT-10-SUPPLIER-WISE-PURCHASE",
        "RPT-11-LANDED-COST-SHEET",
        "RPT-14-STOCK-SUMMARY-ALL",
        "RPT-15-WAREHOUSE-STOCK",
        "RPT-16-STOCK-CARD",
        "RPT-17-LOW-STOCK-ALERT",
        "RPT-18-OUT-OF-STOCK",
        "RPT-19-OVERSTOCK",
        "RPT-20-SLOW-MOVING",
        "RPT-21-STOCK-VALUATION",
        "RPT-22-STOCK-TRANSFER-CHALLAN",
        "RPT-23-STOCK-ADJUSTMENT",
        "RPT-24-DAMAGED-STOCK",
        "RPT-25-PHYSICAL-COUNT-SHEET",
        "RPT-26-INVENTORY-RECONCILIATION"
    )

    val PHASE8_ANALYTICS_REPORT_IDS: Set<String> = setOf(
        "RPT-02-SALES-SUMMARY",
        "RPT-03-CUSTOMER-WISE-SALES",
        "RPT-04-PRODUCT-WISE-SALES",
        "RPT-12-IMPORT-PROFITABILITY",
        "RPT-37-DAILY-SNAPSHOT",
        "RPT-37-RANGE-SNAPSHOT",
        "RPT-38-MONTHLY-PERFORMANCE",
        "RPT-39-SALES-VS-PURCHASE",
        "RPT-40-CASH-FLOW-SUMMARY",
        "RPT-41-TOP-SELLING-PRODUCTS",
        "RPT-42-TOP-CUSTOMERS",
        "RPT-45-AI-STOCK-FORECAST"
    )

    private val COMPARISON_ANALYTICS_IDS: Set<String> = setOf(
        "RPT-37-DAILY-SNAPSHOT",
        "RPT-37-RANGE-SNAPSHOT",
        "RPT-38-MONTHLY-PERFORMANCE",
        "RPT-39-SALES-VS-PURCHASE",
        "RPT-40-CASH-FLOW-SUMMARY"
    )

    val MIGRATED_REPORT_IDS: Set<String> =
        PHASE5_ALL_REPORT_IDS + PHASE6_ALL_REPORT_IDS + PHASE7_OPERATIONS_REPORT_IDS + PHASE8_ANALYTICS_REPORT_IDS

    fun supportsPhase5(reportId: String): Boolean = reportId in PHASE5_ALL_REPORT_IDS

    fun supportsMigrated(reportId: String): Boolean = reportId in MIGRATED_REPORT_IDS

    fun buildLayoutRequest(
        context: Context?,
        report: CentralizedPdfReport,
        businessProfile: BusinessProfile?,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val family = when (report.reportId) {
            in PHASE5_LEDGER_REPORT_IDS -> UdreDocumentFamily.LEDGER_STATEMENT_B
            in PHASE6_COMMERCIAL_REPORT_IDS -> UdreDocumentFamily.COMMERCIAL_A
            in PHASE6_VOUCHER_REPORT_IDS -> UdreDocumentFamily.RECEIPT_VOUCHER_E
            in PHASE7_OPERATIONS_REPORT_IDS -> UdreDocumentFamily.OPERATIONS_D
            in PHASE8_ANALYTICS_REPORT_IDS -> UdreDocumentFamily.ANALYTICS_C
            else -> UdreDocumentFamily.FINANCIAL_REPORT_F
        }
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = appearance,
            appLanguage = if (report.isBangla) AppLanguage.BANGLA else AppLanguage.ENGLISH,
            family = family,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = context != null)

        val kpiCards = report.kpiBadges.mapIndexed { idx, badge ->
            val parsedVal = parseSignedNumeric(badge.value)
            val lblCheck = "${badge.labelEn} ${badge.labelBn.orEmpty()}"
            val pair = when {
                parsedVal != null && parsedVal < 0.0 -> sem.dangerRed
                lblCheck.contains("Dead", ignoreCase = true) || lblCheck.contains("অচল") || lblCheck.contains("Loss", ignoreCase = true) -> sem.warningAmber
                idx % 4 == 0 -> sem.creditBlue
                idx % 4 == 1 -> sem.positiveGreen
                idx % 4 == 2 -> sem.warningAmber
                else -> sem.neutralTheme
            }
            UdreKpiCardItem(
                labelBn = badge.labelBn?.takeIf { it.isNotBlank() } ?: badge.labelEn,
                labelEn = badge.labelEn,
                valueText = badge.value,
                semanticPair = pair
            )
        }

        val sections = report.sections.mapIndexed { sIdx, sec ->
            val cols = sec.columns.mapIndexed { cIdx, col ->
                val title = UdreLocalizer.text(
                    col.titleBn?.takeIf { it.isNotBlank() } ?: col.titleEn,
                    col.titleEn,
                    lang
                )
                UdreColumnSpec(
                    id = "s${sIdx}_c$cIdx",
                    title = title,
                    alignment = if (col.isRightAligned) UdreHorizontalAlignment.END else UdreHorizontalAlignment.START,
                    isNumeric = col.isRightAligned,
                    minWidthPt = (col.widthWeight * 50f).coerceIn(48f, 130f),
                    weight = col.widthWeight.coerceAtLeast(0.4f),
                    canWrap = !col.isRightAligned
                )
            }
            val bodyRows = sec.rows.map { r ->
                val normalizedCells = (0 until sec.columns.size).map { cIdx ->
                    UdreTableCellData(
                        primaryText = r.cells.getOrNull(cIdx).orEmpty(),
                        isBold = r.isSummary || r.isEmphasized
                    )
                }
                UdreTableRowData(
                    cells = normalizedCells,
                    isTotalRow = r.isSummary,
                    isSubtotalRow = r.isEmphasized && !r.isSummary
                )
            }
            val summaryRows = sec.summaryRows.map { r ->
                val normalizedCells = (0 until sec.columns.size).map { cIdx ->
                    UdreTableCellData(
                        primaryText = r.cells.getOrNull(cIdx).orEmpty(),
                        isBold = true
                    )
                }
                UdreTableRowData(cells = normalizedCells, isTotalRow = true)
            }
            FinancialStatementSection(
                id = "${report.reportId}_sec_$sIdx",
                titleBn = sec.titleBn?.takeIf { it.isNotBlank() } ?: sec.titleEn.orEmpty(),
                titleEn = sec.titleEn?.takeIf { it.isNotBlank() } ?: sec.titleBn.orEmpty(),
                columns = cols,
                rows = bodyRows + summaryRows
            )
        }

        val filterTags = buildList {
            report.dateRangeText?.takeIf { it.isNotBlank() }?.let { add(it) }
            report.filterText?.takeIf { it.isNotBlank() }?.let { add(it) }
            if (report.category.isNotBlank()) add(report.category)
        }

        val notes = report.additionalNotes?.trim()?.takeIf { it.isNotEmpty() }?.let { listOf(it) } ?: emptyList()

        if (family == UdreDocumentFamily.ANALYTICS_C) {
            val analyticsSections = sections.map { sec ->
                AnalyticsTableSection(
                    id = sec.id,
                    titleBn = sec.titleBn,
                    titleEn = sec.titleEn,
                    columns = sec.columns,
                    rows = sec.rows
                )
            }
            val charts = extractAnalyticsCharts(report, tokens)
            val highlightCard = report.kpiBadges.lastOrNull()?.let { badge ->
                val parsed = parseSignedNumeric(badge.value)
                val lblCheck = "${badge.labelEn} ${badge.labelBn.orEmpty()}"
                val isWarningMetric = lblCheck.contains("Dead", ignoreCase = true) ||
                    lblCheck.contains("অচল") ||
                    lblCheck.contains("Purchase", ignoreCase = true) ||
                    lblCheck.contains("Expense", ignoreCase = true) ||
                    lblCheck.contains("Due", ignoreCase = true) ||
                    lblCheck.contains("বকেয়া")
                val pair = when {
                    parsed != null && parsed < 0.0 -> sem.dangerRed
                    isWarningMetric -> sem.warningAmber
                    parsed != null && parsed > 0.0 -> sem.positiveGreen
                    else -> sem.creditBlue
                }
                OutstandingBalanceData(
                    titleBn = badge.labelBn?.takeIf { it.isNotBlank() } ?: badge.labelEn,
                    titleEn = badge.labelEn,
                    amountText = badge.value,
                    subtitle = report.dateRangeText ?: report.category,
                    semanticPair = pair
                )
            }
            val analyticsInput = BusinessAnalyticsInput(
                titleBn = report.titleBn.ifBlank { report.titleEn },
                titleEn = report.titleEn.ifBlank { report.titleBn },
                documentNumber = report.reportId,
                subtitle = report.category.takeIf { it.isNotBlank() },
                startDateMs = null,
                endDateMs = null,
                filterTags = filterTags,
                kpiCards = kpiCards,
                charts = charts,
                tableSections = analyticsSections,
                highlightCard = highlightCard,
                notes = notes,
                signatureSlots = emptyList(),
                generatedAtMs = generatedAtMs,
                footerLeftCaption = "ADVANCE ERP • ${report.reportId}"
            )
            return TemplateCBusinessAnalytics.buildLayoutRequest(
                context = context,
                branding = branding,
                input = analyticsInput,
                tokens = tokens
            )
        }

        val input = FinancialReportInput(
            titleBn = report.titleBn.ifBlank { report.titleEn },
            titleEn = report.titleEn.ifBlank { report.titleBn },
            documentNumber = report.reportId,
            subtitle = report.category.takeIf { it.isNotBlank() },
            startDateMs = null,
            endDateMs = null,
            filterTags = filterTags,
            kpiCards = kpiCards,
            sections = sections,
            bottomResultCard = null,
            notes = notes,
            signatureSlots = emptyList(),
            generatedAtMs = generatedAtMs,
            footerLeftCaption = "ADVANCE ERP • ${report.reportId}"
        )

        return TemplateFFinancialReport.buildLayoutRequest(
            context = context,
            branding = branding,
            input = input,
            tokens = tokens
        )
    }

    /**
     * Real-data-only chart extractor for Phase 8 Template C Analytics & Dashboard reports.
     * Parses actual row metrics directly from `report.sections` (never fabricates placeholder numbers).
     */
    private fun extractAnalyticsCharts(
        report: CentralizedPdfReport,
        tokens: com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
    ): List<UdreChartSpec> {
        val primarySection = report.sections.firstOrNull { it.rows.isNotEmpty() && it.columns.size >= 2 } ?: return emptyList()
        val isComparison = report.reportId in COMPARISON_ANALYTICS_IDS

        // Prefer primary revenue/total/profit/capital right-aligned metric column (avoiding trailing "Due" column when "Total" exists)
        val primaryKeywords = listOf("total", "revenue", "sales", "profit", "capital", "amount", "value")
        val metricColIdx = primarySection.columns.indexOfFirst { col ->
            col.isRightAligned && primaryKeywords.any { kw -> col.titleEn.contains(kw, ignoreCase = true) }
        }.takeIf { it >= 1 }
            ?: primarySection.columns.indexOfLast { it.isRightAligned }.takeIf { it >= 1 }
            ?: primarySection.columns.lastIndex

        // Pick label column: skip pure serial/rank column (# / 1 / 2) when column 1 is textual
        val firstColTitle = primarySection.columns.first().titleEn.trim()
        val labelColIdx = if (
            primarySection.columns.size >= 3 &&
            (firstColTitle == "#" || firstColTitle.equals("No", ignoreCase = true) || firstColTitle.equals("Rank", ignoreCase = true))
        ) 1 else 0

        if (isComparison) {
            val points = mutableListOf<UdreChartDataPoint>()
            for (row in primarySection.rows) {
                val rawLabel = row.cells.getOrNull(labelColIdx)?.trim().orEmpty()
                val rawVal = row.cells.getOrNull(metricColIdx)?.trim().orEmpty()
                if (rawLabel.isBlank() || rawVal.isBlank()) continue
                // Skip non-monetary ratio rows (e.g. "0.29 : 1.00") from currency comparison bars
                if (rawVal.contains(":") || rawLabel.contains("Ratio", ignoreCase = true) || rawLabel.contains("অনুপাত")) continue
                // Stop before historical closing balances sub-header in Daily/Range snapshot so flow metrics stay crisp
                if (rawLabel.startsWith("  •") || rawLabel.contains("HISTORICAL CLOSING", ignoreCase = true)) break
                val parsed = parseSignedNumeric(rawVal) ?: continue
                if (parsed == 0.0) continue
                val cleanLabel = cleanBilingualChartLabel(rawLabel, report.isBangla)
                val color = when {
                    parsed < 0.0 -> tokens.theme.semantic.dangerRed.foreground
                    rawLabel.contains("Profit", ignoreCase = true) || rawLabel.contains("লাভ") -> tokens.theme.semantic.positiveGreen.foreground
                    rawLabel.contains("Sales", ignoreCase = true) || rawLabel.contains("Revenue", ignoreCase = true) -> tokens.theme.primary
                    rawLabel.contains("Purchase", ignoreCase = true) || rawLabel.contains("Procurement", ignoreCase = true) -> tokens.theme.semantic.warningAmber.foreground
                    rawLabel.contains("Expense", ignoreCase = true) || rawLabel.contains("Payment", ignoreCase = true) || rawLabel.contains("Outflow", ignoreCase = true) -> tokens.theme.semantic.dangerRed.foreground
                    else -> null
                }
                points += UdreChartDataPoint(
                    label = cleanLabel,
                    numericValue = parsed,
                    formattedValue = rawVal,
                    colorOverrideArgb = color
                )
                if (points.size >= 7) break
            }
            if (points.size < 2) return emptyList()
            return listOf(
                UdreChartSpec(
                    titleBn = "মূল আর্থিক প্রবাহ ও মুনাফা তুলনা",
                    titleEn = "Key Financial Flow & Profit Comparison",
                    type = UdreChartType.COMPARISON_PAIR,
                    points = points
                )
            )
        } else {
            val candidatePoints = primarySection.rows
                .filterNot { it.isSummary }
                .mapNotNull { row ->
                    val rawLabel = row.cells.getOrNull(labelColIdx)?.trim().orEmpty()
                    val rawVal = row.cells.getOrNull(metricColIdx)?.trim().orEmpty()
                    if (rawLabel.isBlank() || rawVal.isBlank()) return@mapNotNull null
                    val parsed = parseSignedNumeric(rawVal) ?: return@mapNotNull null
                    if (parsed == 0.0) return@mapNotNull null
                    UdreChartDataPoint(
                        label = cleanBilingualChartLabel(rawLabel, report.isBangla),
                        numericValue = parsed,
                        formattedValue = rawVal
                    )
                }
                .sortedByDescending { abs(it.numericValue) }
                .take(6)

            if (candidatePoints.isEmpty()) return emptyList()
            return listOf(
                UdreChartSpec(
                    titleBn = "শীর্ষ বিশ্লেষণ সূচক",
                    titleEn = "Top Analytics Breakdown",
                    type = UdreChartType.HORIZONTAL_BAR,
                    points = candidatePoints
                )
            )
        }
    }

    private fun cleanBilingualChartLabel(raw: String, isBangla: Boolean): String {
        val trimmed = raw.trim().removePrefix("•").trim()
        val parts = trimmed.split(" / ")
        return if (parts.size == 2) {
            if (isBangla) parts[1].trim() else parts[0].trim()
        } else {
            trimmed
        }
    }

    internal fun parseSignedNumeric(raw: String): Double? {
        if (raw.isBlank()) return null
        val normalized = buildString(raw.length) {
            for (ch in raw) {
                append(
                    when (ch) {
                        '০' -> '0'
                        '১' -> '1'
                        '২' -> '2'
                        '৩' -> '3'
                        '৪' -> '4'
                        '৫' -> '5'
                        '৬' -> '6'
                        '৭' -> '7'
                        '৮' -> '8'
                        '৯' -> '9'
                        else -> ch
                    }
                )
            }
        }
        val isNegative = normalized.contains("-") || (normalized.trim().startsWith("(") && normalized.trim().endsWith(")"))
        val match = Regex("""\d[\d,]*(?:\.\d+)?""").find(normalized) ?: return null
        val value = match.value.replace(",", "").toDoubleOrNull() ?: return null
        return if (isNegative) -value else value
    }

    fun renderToFile(
        context: Context,
        report: CentralizedPdfReport,
        businessProfile: BusinessProfile?,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        outputFile: File? = null
    ): UdreRenderResult {
        val branding = UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = true)
        return try {
            val request = buildLayoutRequest(
                context = context,
                report = report,
                businessProfile = businessProfile,
                themePreset = themePreset,
                appearance = appearance,
                brandingOverride = branding
            )
            val target = outputFile ?: run {
                val dir = File(context.cacheDir, "erp_reports").apply { mkdirs() }
                val safeName = UdreFormatters.sanitizePdfFileName(
                    "${report.reportId}_${System.currentTimeMillis()}",
                    "erp_report_${System.currentTimeMillis()}"
                )
                File(dir, safeName)
            }
            UdrePdfRenderEngine.renderToFile(context, request, target)
        } finally {
            branding.recycleBitmaps()
        }
    }
}
