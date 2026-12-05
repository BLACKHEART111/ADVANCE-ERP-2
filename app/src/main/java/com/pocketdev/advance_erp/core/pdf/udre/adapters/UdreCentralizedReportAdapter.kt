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
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableCellData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableRowData
import com.pocketdev.advance_erp.core.pdf.udre.templates.FinancialReportInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.FinancialStatementSection
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateFFinancialReport
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import java.io.File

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

    val MIGRATED_REPORT_IDS: Set<String> = PHASE5_ALL_REPORT_IDS + PHASE6_ALL_REPORT_IDS + PHASE7_OPERATIONS_REPORT_IDS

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
            val pair = when (idx % 4) {
                0 -> sem.creditBlue
                1 -> sem.positiveGreen
                2 -> sem.warningAmber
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
                    minWidthPt = (col.widthWeight * 42f).coerceIn(36f, 130f),
                    weight = col.widthWeight.coerceAtLeast(0.35f),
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
