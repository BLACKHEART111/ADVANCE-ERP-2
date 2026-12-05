package com.pocketdev.advance_erp.core.pdf.udre.templates

import android.content.Context
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.UdreSemanticPair
import com.pocketdev.advance_erp.core.pdf.udre.components.CompactFinancialKPICards
import com.pocketdev.advance_erp.core.pdf.udre.components.DynamicDataTable
import com.pocketdev.advance_erp.core.pdf.udre.components.EmptyDataComponent
import com.pocketdev.advance_erp.core.pdf.udre.components.FinancialSummaryRow
import com.pocketdev.advance_erp.core.pdf.udre.components.FinancialSummarySection
import com.pocketdev.advance_erp.core.pdf.udre.components.NotesSection
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.PartyInfoData
import com.pocketdev.advance_erp.core.pdf.udre.components.ProductVariantRowInput
import com.pocketdev.advance_erp.core.pdf.udre.components.ProductVariantTable
import com.pocketdev.advance_erp.core.pdf.udre.components.QRBarcodeSection
import com.pocketdev.advance_erp.core.pdf.udre.components.ReportMetadataData
import com.pocketdev.advance_erp.core.pdf.udre.components.ReportMetadataSection
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreQrBarcodeData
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
 * Secondary operational table section (e.g., Carton Packing Summary, Landed Cost Breakdown, Stock Layers).
 */
data class OperationsTableSection(
    val id: String,
    val titleBn: String,
    val titleEn: String,
    val columns: List<UdreColumnSpec>,
    val rows: List<UdreTableRowData>
)

/**
 * Presentation-only input model for **Template D — Purchase, Import, Packing & Inventory Operations**.
 * Covers: Purchase Order, Supplier PO, Packing List, Carton Summary, Shipping Mark,
 * Import Shipment Summary, Landed Cost Sheet, Inventory Valuation, Stock Movement, Stock Reconciliation.
 */
data class PurchaseOperationsInput(
    val titleBn: String,
    val titleEn: String,
    val documentNumber: String,
    val subtitle: String? = null,
    val statusText: String? = null,
    val statusPair: UdreSemanticPair? = null,
    val party: PartyInfoData?,
    val metadata: ReportMetadataData,
    val kpiCards: List<UdreKpiCardItem> = emptyList(),
    val primaryItems: List<ProductVariantRowInput> = emptyList(),
    val primaryItemsTitleBn: String = "অর্ডার / প্যাকিং পণ্যের তালিকা",
    val primaryItemsTitleEn: String = "Order / Packing Line Items",
    val currencyCode: String = "BDT",
    val hidePrices: Boolean = false,
    val secondaryTables: List<OperationsTableSection> = emptyList(),
    val summaryTitleBn: String = "খরচ ও ল্যান্ডেড কস্ট সারসংক্ষেপ",
    val summaryTitleEn: String = "Cost & Landed Summary",
    val summaryRows: List<FinancialSummaryRow> = emptyList(),
    val totalHighlightCard: OutstandingBalanceData? = null,
    val notes: List<String> = emptyList(),
    val notesTitleBn: String = "ডেলিভারি, প্যাকিং ও পেমেন্ট নির্দেশনা",
    val notesTitleEn: String = "Delivery, Packing & Payment Instructions",
    val qrBarcode: UdreQrBarcodeData? = null,
    val signatureSlots: List<UdreSignatureSlot> = listOf(
        UdreSignatureSlot("প্রস্তুতকারক", "Prepared By"),
        UdreSignatureSlot("গুদাম / QC", "Warehouse / QC"),
        UdreSignatureSlot("অনুমোদনকারী", "Approved By", embedAuthorizedSignature = true)
    ),
    val watermarkText: String? = null,
    val watermarkIsDanger: Boolean = false,
    val generatedAtMs: Long = System.currentTimeMillis(),
    val footerLeftCaption: String? = null
)

/**
 * **Master Layout Template D — Purchase & Operations Template**.
 */
object TemplateDPurchaseOperations {

    fun buildLayoutRequest(
        context: Context?,
        branding: UdreResolvedBranding,
        input: PurchaseOperationsInput,
        tokens: UdreMasterTokens
    ): UdreDocumentLayoutRequest {
        val nodes = buildList<UdreLayoutNode> {
            add(
                ReportMetadataSection.buildSideBySideWithPartyNode(
                    context = context,
                    party = input.party,
                    metadata = input.metadata,
                    tokens = tokens,
                    id = "template_d_party_meta"
                )
            )
            if (input.kpiCards.isNotEmpty()) {
                add(
                    CompactFinancialKPICards.buildNode(
                        context = context,
                        items = input.kpiCards,
                        tokens = tokens,
                        id = "template_d_kpi_cards",
                        maxPerRow = 5
                    )
                )
            }
            var hasTableContent = false
            if (input.primaryItems.isNotEmpty()) {
                hasTableContent = true
                add(
                    ProductVariantTable.buildNode(
                        id = "template_d_primary_items",
                        items = input.primaryItems,
                        tokens = tokens,
                        sectionTitleBn = input.primaryItemsTitleBn,
                        sectionTitleEn = input.primaryItemsTitleEn,
                        currencyCode = input.currencyCode,
                        hidePrices = input.hidePrices
                    )
                )
            }
            input.secondaryTables.forEach { sec ->
                if (sec.rows.isNotEmpty()) {
                    hasTableContent = true
                    add(
                        DynamicDataTable.buildNode(
                            id = sec.id,
                            columns = sec.columns,
                            rows = sec.rows,
                            tokens = tokens,
                            sectionTitleBn = sec.titleBn,
                            sectionTitleEn = sec.titleEn
                        )
                    )
                }
            }
            if (!hasTableContent) {
                add(
                    EmptyDataComponent.buildNode(
                        context = context,
                        titleBn = "কোনো অপারেশনাল আইটেম নেই",
                        titleEn = "No Operational Items Found",
                        subtitleBn = "এই শিপমেন্ট বা রিপোর্টে কোনো পণ্যের সারি নেই।",
                        subtitleEn = "No product or carton rows are available for this document.",
                        tokens = tokens,
                        id = "template_d_empty"
                    )
                )
            }
            if (input.summaryRows.isNotEmpty() || input.totalHighlightCard != null) {
                add(
                    FinancialSummarySection.buildNode(
                        context = context,
                        titleBn = input.summaryTitleBn,
                        titleEn = input.summaryTitleEn,
                        rows = input.summaryRows,
                        sideBalanceCard = input.totalHighlightCard,
                        tokens = tokens,
                        id = "template_d_summary"
                    )
                )
            }
            if (input.notes.isNotEmpty()) {
                add(
                    NotesSection.buildNode(
                        notes = input.notes,
                        tokens = tokens,
                        titleBn = input.notesTitleBn,
                        titleEn = input.notesTitleEn,
                        id = "template_d_notes"
                    )
                )
            }
            add(
                QRBarcodeSection.buildCombinedWithSignatureNode(
                    context = context,
                    branding = branding,
                    qrData = input.qrBarcode,
                    signatureSlots = input.signatureSlots,
                    tokens = tokens,
                    id = "template_d_qr_signature"
                )
            )
        }

        return UdreTemplateChrome.buildRequest(
            context = context,
            branding = branding,
            headerSpec = UniversalHeaderSpec(
                titleBn = input.titleBn,
                titleEn = input.titleEn,
                documentNumber = input.documentNumber,
                subtitle = input.subtitle,
                statusText = input.statusText,
                statusPair = input.statusPair,
                compact = false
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
        input: PurchaseOperationsInput,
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
        input: PurchaseOperationsInput,
        tokens: UdreMasterTokens,
        outputFile: File
    ): UdreRenderResult = UdrePdfRenderEngine.renderToFileAsync(
        context = context,
        request = buildLayoutRequest(context, branding, input, tokens),
        outputFile = outputFile
    )
}
