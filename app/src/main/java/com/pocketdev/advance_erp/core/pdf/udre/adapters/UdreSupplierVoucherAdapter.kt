package com.pocketdev.advance_erp.core.pdf.udre.adapters

import android.content.Context
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.UdreBrandingResolver
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.components.FinancialSummaryRow
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.PartyInfoData
import com.pocketdev.advance_erp.core.pdf.udre.components.PaymentDetailsData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreQrBarcodeData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreSignatureSlot
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import com.pocketdev.advance_erp.core.pdf.udre.templates.ReceiptVoucherInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateEReceiptVoucher
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.data.entity.PurchaseOrder
import com.pocketdev.advance_erp.data.entity.Supplier
import com.pocketdev.advance_erp.data.entity.SupplierPayment
import java.io.File

/**
 * Phase 6 UDRE Adapter for `ImportPdfGenerator.generateSupplierPaymentReceiptPdf` (`#25`, **Template E**).
 * Preserves multi-currency remittance amount, exact BDT equivalent, FX rate, linked PO reconciliation,
 * and authorized bank signatory lines 1:1.
 */
object UdreSupplierVoucherAdapter {

    fun buildLayoutRequest(
        context: Context?,
        payment: SupplierPayment,
        order: PurchaseOrder?,
        supplier: Supplier?,
        businessProfile: BusinessProfile?,
        isBangla: Boolean = false,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = appearance,
            appLanguage = if (isBangla) AppLanguage.BANGLA else AppLanguage.ENGLISH,
            family = UdreDocumentFamily.RECEIPT_VOUCHER_E,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = context != null)

        val foreignAmtText = UdreFormatters.formatMoneyMinor(payment.amountMinor, payment.currency, lang)
        val bdtAmtText = UdreFormatters.formatMoneyMinor(payment.bdtAmountMinor, "BDT", lang)
        val fxSummary = "1 ${payment.currency} = ${payment.exchangeRateToBdt} BDT"

        val heroCard = OutstandingBalanceData(
            titleBn = "প্রেরিত বৈদেশিক রেমিট্যান্স",
            titleEn = "Amount Remitted to Supplier",
            amountText = foreignAmtText,
            subtitle = "${UdreLocalizer.text("সমমূল্য", "Equivalent", lang)}: $bdtAmtText  •  $fxSummary",
            semanticPair = sem.positiveGreen
        )

        val party = PartyInfoData(
            sectionTitleBn = "প্রাপক (সরবরাহকারী)",
            sectionTitleEn = "Beneficiary (Supplier)",
            partyName = supplier?.companyName?.ifBlank { "Supplier" } ?: "Foreign Supplier",
            partyCode = supplier?.supplierCode?.takeIf { it.isNotBlank() },
            phone = supplier?.phone?.takeIf { it.isNotBlank() },
            address = supplier?.address?.takeIf { it.isNotBlank() },
            extraLine = order?.let { "Linked PO: ${it.poNumber}" } ?: UdreLocalizer.text("সাধারণ সরবরাহকারী অগ্রিম", "General Supplier Advance", lang)
        )

        val details = PaymentDetailsData(
            paymentMethod = payment.paymentMethod,
            accountName = payment.paymentAccount,
            transactionRef = payment.referenceNumber?.takeIf { it.isNotBlank() } ?: "N/A",
            paymentDateText = UdreFormatters.formatDateTime(payment.paymentDate, lang),
            fxSummaryText = fxSummary
        )

        val reconciliationRows = buildList {
            if (order != null) {
                val fmtOrd = { minor: Long -> UdreFormatters.formatMoneyMinor(minor, order.currency, lang) }
                val rem = (order.totalAmountMinor - order.paidAmountMinor).coerceAtLeast(0L)
                add(FinancialSummaryRow("মোট ক্রয় আদেশ মূল্য (${order.currency})", "Total Purchase Order Value (${order.currency})", fmtOrd(order.totalAmountMinor)))
                add(FinancialSummaryRow("সর্বমোট পরিশোধিত (${order.currency})", "Total Cumulative Paid (${order.currency})", fmtOrd(order.paidAmountMinor), sem.positiveGreen.foreground))
                add(
                    FinancialSummaryRow(
                        "অবশিষ্ট বকেয়া (${order.currency})",
                        "Remaining Outstanding (${order.currency})",
                        fmtOrd(rem),
                        if (rem == 0L) sem.positiveGreen.foreground else sem.dangerRed.foreground,
                        isEmphasizedTotal = true
                    )
                )
            } else {
                val outstanding = supplier?.outstandingPayableMinor ?: 0L
                add(
                    FinancialSummaryRow(
                        "সরবরাহকারীর বর্তমান বকেয়া (BDT)",
                        "Supplier Current Outstanding Payable",
                        UdreFormatters.formatMoneyMinor(outstanding, "BDT", lang),
                        if (outstanding > 0L) sem.dangerRed.foreground else sem.positiveGreen.foreground,
                        isEmphasizedTotal = true
                    )
                )
            }
        }

        val input = ReceiptVoucherInput(
            titleBn = "বৈদেশিক পেমেন্ট ভাউচার",
            titleEn = "SUPPLIER PAYMENT VOUCHER",
            voucherNumber = payment.paymentNumber,
            subtitle = order?.let { "PO: ${it.poNumber}" } ?: "Supplier Remittance",
            statusText = UdreLocalizer.text("প্রেরিত", "REMITTED", lang),
            statusPair = sem.positiveGreen,
            heroAmountCard = heroCard,
            party = party,
            paymentDetails = details,
            balanceImpactTitleBn = "আর্থিক সমন্বয় সারসংক্ষেপ",
            balanceImpactTitleEn = "Financial Reconciliation Summary",
            balanceImpactRows = reconciliationRows,
            notes = listOfNotNull(payment.notes?.trim()?.takeIf { it.isNotEmpty() }),
            qrBarcode = UdreQrBarcodeData(qrPayload = "ADVANCEERP|SUP_PAY|${payment.paymentNumber}|${payment.amountMinor}|${payment.currency}"),
            signatureSlots = listOf(
                UdreSignatureSlot("রেমিট্যান্স অফিসার / ক্যাশিয়ার", "Remittance Officer / Cashier"),
                UdreSignatureSlot("অনুমোদিত ব্যাংক স্বাক্ষরকারী", "CFO / Authorized Bank Signatory", embedAuthorizedSignature = true)
            ),
            generatedAtMs = generatedAtMs,
            footerLeftCaption = "ADVANCE ERP Import Remittance Voucher"
        )

        return TemplateEReceiptVoucher.buildLayoutRequest(
            context = context,
            branding = branding,
            input = input,
            tokens = tokens
        )
    }

    fun renderToFile(
        context: Context,
        payment: SupplierPayment,
        order: PurchaseOrder?,
        supplier: Supplier?,
        businessProfile: BusinessProfile?,
        isBangla: Boolean = false,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        outputFile: File? = null
    ): UdreRenderResult {
        val branding = UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = true)
        return try {
            val request = buildLayoutRequest(
                context = context,
                payment = payment,
                order = order,
                supplier = supplier,
                businessProfile = businessProfile,
                isBangla = isBangla,
                themePreset = themePreset,
                appearance = appearance,
                brandingOverride = branding
            )
            val target = outputFile ?: run {
                val dir = File(context.cacheDir, "import_documents").apply { mkdirs() }
                val safeName = UdreFormatters.sanitizePdfFileName(payment.paymentNumber, "supplier_payment")
                File(dir, safeName)
            }
            UdrePdfRenderEngine.renderToFile(context, request, target)
        } finally {
            branding.recycleBitmaps()
        }
    }
}
