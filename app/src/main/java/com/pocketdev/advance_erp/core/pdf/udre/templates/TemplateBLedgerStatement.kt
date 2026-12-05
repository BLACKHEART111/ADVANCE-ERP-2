package com.pocketdev.advance_erp.core.pdf.udre.templates

import android.content.Context
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.components.CompactFinancialKPICards
import com.pocketdev.advance_erp.core.pdf.udre.components.EmptyDataComponent
import com.pocketdev.advance_erp.core.pdf.udre.components.LedgerTableRowInput
import com.pocketdev.advance_erp.core.pdf.udre.components.NotesSection
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceCard
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.PartyInfoData
import com.pocketdev.advance_erp.core.pdf.udre.components.PartyInformationSection
import com.pocketdev.advance_erp.core.pdf.udre.components.SignatureSection
import com.pocketdev.advance_erp.core.pdf.udre.components.TransactionLedgerTable
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreSignatureSlot
import com.pocketdev.advance_erp.core.pdf.udre.components.UniversalHeaderSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreLayoutNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import java.io.File

/**
 * Presentation-only input model for **Template B — Ledger & Statement**.
 * Covers: Customer Statement, Supplier Statement, Party Ledger, Account Ledger, Due Statement, Payment History.
 * Strictly engineered so Page-1 top chrome (compact banner + party strip + 1-row KPI cards) stays
 * within `<= 24%` of usable Page-1 height, dedicating ~76–82% of Page 1 directly to transaction rows.
 */
data class LedgerStatementInput(
    val titleBn: String,
    val titleEn: String,
    val documentNumber: String? = null,
    val party: PartyInfoData,
    val startDateMs: Long? = null,
    val endDateMs: Long? = null,
    val customDateRangeText: String? = null,
    val kpiCards: List<UdreKpiCardItem>,
    val rows: List<LedgerTableRowInput>,
    val tableTitleBn: String? = "লেনদেন বিবরণী",
    val tableTitleEn: String? = "Transaction Ledger",
    val includeStatusColumn: Boolean = true,
    val closingBalanceCard: OutstandingBalanceData? = null,
    val notes: List<String> = emptyList(),
    val signatureSlots: List<UdreSignatureSlot> = emptyList(),
    val watermarkText: String? = null,
    val watermarkIsDanger: Boolean = false,
    val generatedAtMs: Long = System.currentTimeMillis(),
    val footerLeftCaption: String? = null
)

/**
 * **Master Layout Template B — Ledger & Statement Template**.
 */
object TemplateBLedgerStatement {

    fun buildLayoutRequest(
        context: Context?,
        branding: UdreResolvedBranding,
        input: LedgerStatementInput,
        tokens: UdreMasterTokens
    ): UdreDocumentLayoutRequest {
        val lang = tokens.effectiveLanguage
        val resolvedDateRange = input.customDateRangeText?.takeIf { it.isNotBlank() }
            ?: "${UdreLocalizer.text("সময়কাল", "Period", lang)}: ${UdreFormatters.formatDateRange(input.startDateMs, input.endDateMs, lang)}"

        val nodes = buildList<UdreLayoutNode> {
            add(
                PartyInformationSection.buildCompactStripNode(
                    context = context,
                    party = input.party,
                    dateRangeText = resolvedDateRange,
                    tokens = tokens,
                    id = "template_b_party_strip"
                )
            )
            if (input.kpiCards.isNotEmpty()) {
                add(
                    CompactFinancialKPICards.buildNode(
                        context = context,
                        items = input.kpiCards,
                        tokens = tokens,
                        id = "template_b_kpi_row",
                        maxPerRow = 5
                    )
                )
            }
            if (input.rows.isNotEmpty()) {
                add(
                    TransactionLedgerTable.buildNode(
                        id = "template_b_ledger_table",
                        rows = input.rows,
                        tokens = tokens,
                        sectionTitleBn = input.tableTitleBn,
                        sectionTitleEn = input.tableTitleEn,
                        includeStatusColumn = input.includeStatusColumn
                    )
                )
            } else {
                add(
                    EmptyDataComponent.buildNode(
                        context = context,
                        titleBn = "কোনো লেনদেন পাওয়া যায়নি",
                        titleEn = "No Transactions Found",
                        subtitleBn = "নির্বাচিত সময়কালে এই অ্যাকাউন্টে কোনো লেনদেন রেকর্ড নেই।",
                        subtitleEn = "No ledger entries exist for the selected date range.",
                        tokens = tokens,
                        id = "template_b_empty_ledger"
                    )
                )
            }
            input.closingBalanceCard?.let { balance ->
                add(
                    OutstandingBalanceCard.buildNode(
                        context = context,
                        data = balance,
                        tokens = tokens,
                        id = "template_b_closing_balance"
                    )
                )
            }
            if (input.notes.isNotEmpty()) {
                add(
                    NotesSection.buildNode(
                        notes = input.notes,
                        tokens = tokens,
                        id = "template_b_notes"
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
                        id = "template_b_signature"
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
                compact = true
            ),
            tokens = tokens,
            nodes = nodes,
            generatedAtMs = input.generatedAtMs,
            footerLeftCaption = input.footerLeftCaption,
            watermarkText = input.watermarkText,
            watermarkIsDanger = input.watermarkIsDanger
        )
    }

    fun renderToFile(
        context: Context,
        branding: UdreResolvedBranding,
        input: LedgerStatementInput,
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
        input: LedgerStatementInput,
        tokens: UdreMasterTokens,
        outputFile: File
    ): UdreRenderResult = UdrePdfRenderEngine.renderToFileAsync(
        context = context,
        request = buildLayoutRequest(context, branding, input, tokens),
        outputFile = outputFile
    )
}
