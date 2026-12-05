package com.pocketdev.advance_erp.core.pdf.udre.templates

import android.content.Context
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.components.ChartComponent
import com.pocketdev.advance_erp.core.pdf.udre.components.CompactFinancialKPICards
import com.pocketdev.advance_erp.core.pdf.udre.components.DateRangeSection
import com.pocketdev.advance_erp.core.pdf.udre.components.DynamicDataTable
import com.pocketdev.advance_erp.core.pdf.udre.components.EmptyDataComponent
import com.pocketdev.advance_erp.core.pdf.udre.components.NotesSection
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceCard
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.SignatureSection
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreChartSpec
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreSignatureSlot
import com.pocketdev.advance_erp.core.pdf.udre.components.UniversalHeaderSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreLayoutNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableRowData
import java.io.File

/**
 * Reusable breakdown table descriptor used by [TemplateCBusinessAnalytics].
 */
data class AnalyticsTableSection(
    val id: String,
    val titleBn: String,
    val titleEn: String,
    val columns: List<UdreColumnSpec>,
    val rows: List<UdreTableRowData>
)

/**
 * Presentation-only input model for **Template C — Business Analytics & Reports**.
 * Covers: Dashboard Summary, Monthly Report, Date Range Report, Profit Analysis,
 * Shipment/Product/Variant Profitability, and Import Vault Analytics.
 * Supports clear visual separation of Gross Profit, Net Profit, Net Cash Flow, Purchase Commitment, and Cash Outflow.
 */
data class BusinessAnalyticsInput(
    val titleBn: String,
    val titleEn: String,
    val documentNumber: String? = null,
    val subtitle: String? = null,
    val startDateMs: Long? = null,
    val endDateMs: Long? = null,
    val filterTags: List<String> = emptyList(),
    val kpiCards: List<UdreKpiCardItem>,
    val charts: List<UdreChartSpec> = emptyList(),
    val tableSections: List<AnalyticsTableSection> = emptyList(),
    val highlightCard: OutstandingBalanceData? = null,
    val notes: List<String> = emptyList(),
    val signatureSlots: List<UdreSignatureSlot> = emptyList(),
    val generatedAtMs: Long = System.currentTimeMillis(),
    val footerLeftCaption: String? = null
)

/**
 * **Master Layout Template C — Business Analytics & Reports Template**.
 */
object TemplateCBusinessAnalytics {

    fun buildLayoutRequest(
        context: Context?,
        branding: UdreResolvedBranding,
        input: BusinessAnalyticsInput,
        tokens: UdreMasterTokens
    ): UdreDocumentLayoutRequest {
        val nodes = buildList<UdreLayoutNode> {
            add(
                DateRangeSection.buildNode(
                    context = context,
                    startMs = input.startDateMs,
                    endMs = input.endDateMs,
                    filterTags = input.filterTags,
                    tokens = tokens,
                    id = "template_c_date_range"
                )
            )
            if (input.kpiCards.isNotEmpty()) {
                add(
                    CompactFinancialKPICards.buildNode(
                        context = context,
                        items = input.kpiCards,
                        tokens = tokens,
                        id = "template_c_kpi_cards",
                        maxPerRow = 4
                    )
                )
            }
            var hasAnyBodyContent = false
            input.charts.forEachIndexed { idx, chartSpec ->
                val chartNode = ChartComponent.buildNode(
                    context = context,
                    spec = chartSpec,
                    tokens = tokens,
                    id = "template_c_chart_$idx"
                )
                if (!chartNode.isEmpty) {
                    hasAnyBodyContent = true
                    add(chartNode)
                }
            }
            input.tableSections.forEach { section ->
                if (section.rows.isNotEmpty()) {
                    hasAnyBodyContent = true
                    add(
                        DynamicDataTable.buildNode(
                            id = section.id,
                            columns = section.columns,
                            rows = section.rows,
                            tokens = tokens,
                            sectionTitleBn = section.titleBn,
                            sectionTitleEn = section.titleEn
                        )
                    )
                }
            }
            if (!hasAnyBodyContent && input.kpiCards.isEmpty()) {
                add(
                    EmptyDataComponent.buildNode(
                        context = context,
                        titleBn = "কোনো বিশ্লেষণ তথ্য পাওয়া যায়নি",
                        titleEn = "No Analytics Data Found",
                        subtitleBn = "নির্বাচিত ফিল্টার ও সময়সীমায় কোনো রিপোর্ট ডাটা নেই।",
                        subtitleEn = "No analytics records exist for the selected filters and date range.",
                        tokens = tokens,
                        id = "template_c_empty"
                    )
                )
            }
            input.highlightCard?.let { card ->
                add(
                    OutstandingBalanceCard.buildNode(
                        context = context,
                        data = card,
                        tokens = tokens,
                        id = "template_c_highlight"
                    )
                )
            }
            if (input.notes.isNotEmpty()) {
                add(
                    NotesSection.buildNode(
                        notes = input.notes,
                        tokens = tokens,
                        titleBn = "বিশ্লেষণ নোট ও হিসাবের ব্যাখ্যা",
                        titleEn = "Analytics Notes & Methodology",
                        id = "template_c_notes"
                    )
                )
            }
            if (input.signatureSlots.isNotEmpty()) {
                add(
                    SignatureSection.buildNode(
                        context = context,
                        branding = branding,
                        slots = input.signatureSlots,
                        tokens = tokens,
                        id = "template_c_signature"
                    )
                )
            }
        }

        return UdreTemplateChrome.buildRequest(
            context = context,
            branding = branding,
            headerSpec = UniversalHeaderSpec(
                titleBn = input.titleBn,
                titleEn = input.titleEn,
                documentNumber = input.documentNumber,
                subtitle = input.subtitle,
                compact = false
            ),
            tokens = tokens,
            nodes = nodes,
            generatedAtMs = input.generatedAtMs,
            footerLeftCaption = input.footerLeftCaption
        )
    }

    fun renderToFile(
        context: Context,
        branding: UdreResolvedBranding,
        input: BusinessAnalyticsInput,
        tokens: UdreMasterTokens,
        outputFile: File
    ): UdreRenderResult = UdrePdfRenderEngine.renderToFile(
        context = context,
        request = buildLayoutRequest(context, branding, input, tokens),
        outputFile = outputFile
    )

    suspend fun renderToFileAsync(
        context: Context,
        branding: UdreResolvedBranding,
        input: BusinessAnalyticsInput,
        tokens: UdreMasterTokens,
        outputFile: File
    ): UdreRenderResult = UdrePdfRenderEngine.renderToFileAsync(
        context = context,
        request = buildLayoutRequest(context, branding, input, tokens),
        outputFile = outputFile
    )
}
