package com.pocketdev.advance_erp.core.pdf.udre.templates

import android.content.Context
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.components.CompactFinancialKPICards
import com.pocketdev.advance_erp.core.pdf.udre.components.DateRangeSection
import com.pocketdev.advance_erp.core.pdf.udre.components.DynamicDataTable
import com.pocketdev.advance_erp.core.pdf.udre.components.EmptyDataComponent
import com.pocketdev.advance_erp.core.pdf.udre.components.NotesSection
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceCard
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.SignatureSection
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
 * Single financial statement section (e.g., Revenue, COGS, Operating Expenses, Assets, Liabilities, Equity).
 * Paginates cleanly across unlimited pages with repeated column headers (eliminating legacy single-page clipping).
 */
data class FinancialStatementSection(
    val id: String,
    val titleBn: String,
    val titleEn: String,
    val columns: List<UdreColumnSpec>,
    val rows: List<UdreTableRowData>
)

/**
 * Presentation-only input model for **Template F — Financial & Accounting Statement**.
 * Covers: Profit & Loss, Balance Sheet, Cash Flow, Trial Balance, Receivables, Payables,
 * Capital Statement, and Chart of Accounts.
 */
data class FinancialReportInput(
    val titleBn: String,
    val titleEn: String,
    val documentNumber: String? = null,
    val subtitle: String? = null,
    val startDateMs: Long? = null,
    val endDateMs: Long? = null,
    val filterTags: List<String> = emptyList(),
    val kpiCards: List<UdreKpiCardItem> = emptyList(),
    val sections: List<FinancialStatementSection>,
    val bottomResultCard: OutstandingBalanceData? = null,
    val notes: List<String> = emptyList(),
    val signatureSlots: List<UdreSignatureSlot> = listOf(
        UdreSignatureSlot("প্রস্তুতকারক", "Prepared By"),
        UdreSignatureSlot("পরীক্ষক", "Reviewed By"),
        UdreSignatureSlot("অনুমোদিত স্বাক্ষর", "Approved By", embedAuthorizedSignature = true)
    ),
    val generatedAtMs: Long = System.currentTimeMillis(),
    val footerLeftCaption: String? = null
)

/**
 * **Master Layout Template F — Financial & Accounting Report Template**.
 */
object TemplateFFinancialReport {

    fun buildLayoutRequest(
        context: Context?,
        branding: UdreResolvedBranding,
        input: FinancialReportInput,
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
                    id = "template_f_date_range"
                )
            )
            if (input.kpiCards.isNotEmpty()) {
                add(
                    CompactFinancialKPICards.buildNode(
                        context = context,
                        items = input.kpiCards,
                        tokens = tokens,
                        id = "template_f_kpi_cards",
                        maxPerRow = 4
                    )
                )
            }
            var hasRows = false
            input.sections.forEach { section ->
                if (section.rows.isNotEmpty()) {
                    hasRows = true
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
            if (!hasRows) {
                add(
                    EmptyDataComponent.buildNode(
                        context = context,
                        titleBn = "কোনো আর্থিক তথ্য পাওয়া যায়নি",
                        titleEn = "No Financial Records Found",
                        subtitleBn = "নির্বাচিত হিসাবকালে কোনো লেজার ব্যালেন্স পাওয়া যায়নি।",
                        subtitleEn = "No account balances were found for the selected reporting period.",
                        tokens = tokens,
                        id = "template_f_empty"
                    )
                )
            }
            input.bottomResultCard?.let { resultCard ->
                add(
                    OutstandingBalanceCard.buildNode(
                        context = context,
                        data = resultCard,
                        tokens = tokens,
                        id = "template_f_bottom_result"
                    )
                )
            }
            if (input.notes.isNotEmpty()) {
                add(
                    NotesSection.buildNode(
                        notes = input.notes,
                        tokens = tokens,
                        titleBn = "অ্যাকাউন্টিং নোট ও ডিসক্লোজার",
                        titleEn = "Accounting Notes & Disclosures",
                        id = "template_f_notes"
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
                        id = "template_f_signature"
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
        input: FinancialReportInput,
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
        input: FinancialReportInput,
        tokens: UdreMasterTokens,
        outputFile: File
    ): UdreRenderResult = UdrePdfRenderEngine.renderToFileAsync(
        context = context,
        request = buildLayoutRequest(context, branding, input, tokens),
        outputFile = outputFile
    )
}
