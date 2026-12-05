package com.pocketdev.advance_erp.core.pdf.udre.templates

import android.content.Context
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.UdreSemanticPair
import com.pocketdev.advance_erp.core.pdf.udre.components.CompanyBrandingSection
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
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreQrBarcodeData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreSignatureSlot
import com.pocketdev.advance_erp.core.pdf.udre.components.UniversalHeaderSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreLayoutNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import java.io.File

/**
 * Presentation-only input model for **Template A — Commercial Document**.
 * Covers: Sales Invoice, Quotation, Sales Order, Delivery Challan, Sales Return, Exchange.
 * Zero accounting calculations occur inside this template; all figures are pre-validated domain outputs.
 */
data class CommercialDocumentInput(
    val titleBn: String,
    val titleEn: String,
    val documentNumber: String,
    val subtitle: String? = null,
    val statusText: String? = null,
    val statusPair: UdreSemanticPair? = null,
    val watermarkText: String? = null,
    val watermarkIsDanger: Boolean = false,
    val showContactStrip: Boolean = true,
    val party: PartyInfoData?,
    val metadata: ReportMetadataData,
    val items: List<ProductVariantRowInput>,
    val itemsSectionTitleBn: String = "পণ্যের বিবরণ",
    val itemsSectionTitleEn: String = "Item Details",
    val currencyCode: String = "BDT",
    val hidePrices: Boolean = false,
    val summaryTitleBn: String = "আর্থিক সারসংক্ষেপ",
    val summaryTitleEn: String = "Financial Summary",
    val summaryRows: List<FinancialSummaryRow> = emptyList(),
    val balanceCard: OutstandingBalanceData? = null,
    val notes: List<String> = emptyList(),
    val notesTitleBn: String = "শর্তাবলী ও নোট",
    val notesTitleEn: String = "Terms & Notes",
    val qrBarcode: UdreQrBarcodeData? = null,
    val signatureSlots: List<UdreSignatureSlot> = listOf(
        UdreSignatureSlot("ক্রেতার স্বাক্ষর", "Customer Signature"),
        UdreSignatureSlot("অনুমোদিত স্বাক্ষর", "Authorized Signature", embedAuthorizedSignature = true)
    ),
    val generatedAtMs: Long = System.currentTimeMillis(),
    val footerLeftCaption: String? = null
)

/**
 * **Master Layout Template A — Commercial Document Template**.
 */
object TemplateACommercialDocument {

    fun buildLayoutRequest(
        context: Context?,
        branding: UdreResolvedBranding,
        input: CommercialDocumentInput,
        tokens: UdreMasterTokens
    ): UdreDocumentLayoutRequest {
        val nodes = buildList<UdreLayoutNode> {
            if (input.showContactStrip) {
                add(CompanyBrandingSection.buildContactStripNode(context, branding, tokens))
            }
            add(
                ReportMetadataSection.buildSideBySideWithPartyNode(
                    context = context,
                    party = input.party,
                    metadata = input.metadata,
                    tokens = tokens,
                    id = "template_a_party_meta"
                )
            )
            if (input.items.isNotEmpty()) {
                add(
                    ProductVariantTable.buildNode(
                        id = "template_a_items_table",
                        items = input.items,
                        tokens = tokens,
                        sectionTitleBn = input.itemsSectionTitleBn,
                        sectionTitleEn = input.itemsSectionTitleEn,
                        currencyCode = input.currencyCode,
                        hidePrices = input.hidePrices
                    )
                )
            } else {
                add(
                    EmptyDataComponent.buildNode(
                        context = context,
                        titleBn = "কোনো পণ্য তালিকাভুক্ত নেই",
                        titleEn = "No Line Items",
                        subtitleBn = "এই ডকুমেন্টে কোনো পণ্য যোগ করা হয়নি।",
                        subtitleEn = "No product line items are attached to this document.",
                        tokens = tokens,
                        id = "template_a_empty_items"
                    )
                )
            }
            if (input.summaryRows.isNotEmpty() || input.balanceCard != null) {
                add(
                    FinancialSummarySection.buildNode(
                        context = context,
                        titleBn = input.summaryTitleBn,
                        titleEn = input.summaryTitleEn,
                        rows = input.summaryRows,
                        sideBalanceCard = input.balanceCard,
                        tokens = tokens,
                        id = "template_a_summary"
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
                        id = "template_a_notes"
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
                    id = "template_a_qr_signature"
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
        input: CommercialDocumentInput,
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
        input: CommercialDocumentInput,
        tokens: UdreMasterTokens,
        outputFile: File
    ): UdreRenderResult = UdrePdfRenderEngine.renderToFileAsync(
        context = context,
        request = buildLayoutRequest(context, branding, input, tokens),
        outputFile = outputFile
    )
}
