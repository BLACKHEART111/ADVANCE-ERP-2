package com.pocketdev.advance_erp.core.pdf.udre.templates

import android.content.Context
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.UdreSemanticPair
import com.pocketdev.advance_erp.core.pdf.udre.components.DynamicDataTable
import com.pocketdev.advance_erp.core.pdf.udre.components.FinancialSummaryRow
import com.pocketdev.advance_erp.core.pdf.udre.components.FinancialSummarySection
import com.pocketdev.advance_erp.core.pdf.udre.components.MetadataRowItem
import com.pocketdev.advance_erp.core.pdf.udre.components.NotesSection
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceCard
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.PartyInfoData
import com.pocketdev.advance_erp.core.pdf.udre.components.PaymentDetailsData
import com.pocketdev.advance_erp.core.pdf.udre.components.QRBarcodeSection
import com.pocketdev.advance_erp.core.pdf.udre.components.ReportMetadataData
import com.pocketdev.advance_erp.core.pdf.udre.components.ReportMetadataSection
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
 * Presentation-only input model for **Template E — Payment Receipt & Voucher**.
 * Covers: Customer Payment Receipt, Supplier Payment Voucher, Due Collection Receipt,
 * Expense Voucher, Cash Receipt, and Journal Voucher.
 */
data class ReceiptVoucherInput(
    val titleBn: String,
    val titleEn: String,
    val voucherNumber: String,
    val subtitle: String? = null,
    val statusText: String? = null,
    val statusPair: UdreSemanticPair? = null,
    val heroAmountCard: OutstandingBalanceData,
    val party: PartyInfoData?,
    val paymentDetails: PaymentDetailsData? = null,
    val customMetadata: ReportMetadataData? = null,
    val allocationTitleBn: String? = "ইনভয়েস / খাত বরাদ্দ",
    val allocationTitleEn: String? = "Invoice / Line Allocation",
    val allocationColumns: List<UdreColumnSpec> = emptyList(),
    val allocationRows: List<UdreTableRowData> = emptyList(),
    val balanceImpactTitleBn: String = "ব্যালেন্স প্রভাব",
    val balanceImpactTitleEn: String = "Balance Impact",
    val balanceImpactRows: List<FinancialSummaryRow> = emptyList(),
    val notes: List<String> = emptyList(),
    val qrBarcode: UdreQrBarcodeData? = null,
    val signatureSlots: List<UdreSignatureSlot> = listOf(
        UdreSignatureSlot("প্রদানকারী / গ্রাহক", "Payer / Party"),
        UdreSignatureSlot("হিসাবরক্ষক", "Accountant"),
        UdreSignatureSlot("অনুমোদিত স্বাক্ষর", "Authorized By", embedAuthorizedSignature = true)
    ),
    val watermarkText: String? = null,
    val watermarkIsDanger: Boolean = false,
    val generatedAtMs: Long = System.currentTimeMillis(),
    val footerLeftCaption: String? = null
)

/**
 * **Master Layout Template E — Receipt & Voucher Template**.
 */
object TemplateEReceiptVoucher {

    fun buildLayoutRequest(
        context: Context?,
        branding: UdreResolvedBranding,
        input: ReceiptVoucherInput,
        tokens: UdreMasterTokens
    ): UdreDocumentLayoutRequest {
        val resolvedMetadata = input.customMetadata ?: buildPaymentMetadata(input.paymentDetails, input.statusText, input.statusPair)

        val nodes = buildList<UdreLayoutNode> {
            add(
                OutstandingBalanceCard.buildNode(
                    context = context,
                    data = input.heroAmountCard,
                    tokens = tokens,
                    id = "template_e_hero_amount"
                )
            )
            add(
                ReportMetadataSection.buildSideBySideWithPartyNode(
                    context = context,
                    party = input.party,
                    metadata = resolvedMetadata,
                    tokens = tokens,
                    id = "template_e_party_payment"
                )
            )
            if (input.allocationColumns.isNotEmpty() && input.allocationRows.isNotEmpty()) {
                add(
                    DynamicDataTable.buildNode(
                        id = "template_e_allocation_table",
                        columns = input.allocationColumns,
                        rows = input.allocationRows,
                        tokens = tokens,
                        sectionTitleBn = input.allocationTitleBn,
                        sectionTitleEn = input.allocationTitleEn
                    )
                )
            }
            if (input.balanceImpactRows.isNotEmpty()) {
                add(
                    FinancialSummarySection.buildNode(
                        context = context,
                        titleBn = input.balanceImpactTitleBn,
                        titleEn = input.balanceImpactTitleEn,
                        rows = input.balanceImpactRows,
                        sideBalanceCard = null,
                        tokens = tokens,
                        id = "template_e_balance_impact"
                    )
                )
            }
            if (input.notes.isNotEmpty()) {
                add(
                    NotesSection.buildNode(
                        notes = input.notes,
                        tokens = tokens,
                        titleBn = "ভাউচার নোট / মন্তব্য",
                        titleEn = "Voucher Remarks",
                        id = "template_e_notes"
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
                    id = "template_e_qr_signature"
                )
            )
        }

        return UdreTemplateChrome.buildRequest(
            context = context,
            branding = branding,
            headerSpec = UniversalHeaderSpec(
                titleBn = input.titleBn,
                titleEn = input.titleEn,
                documentNumber = input.voucherNumber,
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

    private fun buildPaymentMetadata(
        details: PaymentDetailsData?,
        statusText: String?,
        statusPair: UdreSemanticPair?
    ): ReportMetadataData {
        val rows = buildList {
            if (details != null) {
                if (details.paymentMethod.isNotBlank()) add(MetadataRowItem("পেমেন্ট মাধ্যম", "Payment Method", details.paymentMethod, isBold = true))
                details.accountName?.takeIf { it.isNotBlank() }?.let { add(MetadataRowItem("অ্যাকাউন্ট / ব্যাংক", "Account / Bank", it)) }
                details.transactionRef?.takeIf { it.isNotBlank() }?.let { add(MetadataRowItem("ট্রানজ্যাকশন রেফ", "Transaction Ref", it)) }
                details.paymentDateText?.takeIf { it.isNotBlank() }?.let { add(MetadataRowItem("তারিখ", "Date", it)) }
                details.fxSummaryText?.takeIf { it.isNotBlank() }?.let { add(MetadataRowItem("বৈদেশিক মুদ্রা / হার", "FX Conversion", it)) }
                details.cashTenderedText?.takeIf { it.isNotBlank() }?.let { add(MetadataRowItem("গৃহীত নগদ", "Cash Tendered", it)) }
                details.changeReturnedText?.takeIf { it.isNotBlank() }?.let { add(MetadataRowItem("ফেরত", "Change", it)) }
            }
        }
        return ReportMetadataData(
            sectionTitleBn = "পেমেন্ট বিবরণ",
            sectionTitleEn = "Payment Details",
            rows = rows,
            statusText = statusText,
            statusPair = statusPair
        )
    }

    fun renderToFile(
        context: Context,
        branding: UdreResolvedBranding,
        input: ReceiptVoucherInput,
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
        input: ReceiptVoucherInput,
        tokens: UdreMasterTokens,
        outputFile: File
    ): UdreRenderResult = UdrePdfRenderEngine.renderToFileAsync(
        context = context,
        request = buildLayoutRequest(context, branding, input, tokens),
        outputFile = outputFile
    )
}
