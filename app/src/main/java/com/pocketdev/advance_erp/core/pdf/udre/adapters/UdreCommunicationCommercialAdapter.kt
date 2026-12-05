package com.pocketdev.advance_erp.core.pdf.udre.adapters

import android.content.Context
import com.pocketdev.advance_erp.core.communication.CommunicationModule
import com.pocketdev.advance_erp.core.communication.CommunicationStatus
import com.pocketdev.advance_erp.core.communication.SafeDocument
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.components.FinancialSummaryRow
import com.pocketdev.advance_erp.core.pdf.udre.components.MetadataRowItem
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.PartyInfoData
import com.pocketdev.advance_erp.core.pdf.udre.components.PaymentDetailsData
import com.pocketdev.advance_erp.core.pdf.udre.components.ProductVariantRowInput
import com.pocketdev.advance_erp.core.pdf.udre.components.ReportMetadataData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreQrBarcodeData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreSignatureSlot
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableCellData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableRowData
import com.pocketdev.advance_erp.core.pdf.udre.templates.CommercialDocumentInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.ReceiptVoucherInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateACommercialDocument
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateEReceiptVoucher
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.CompanyBrandingHelper
import com.pocketdev.advance_erp.data.entity.CommunicationSettings
import java.io.File

/**
 * Phase 6 UDRE Adapter for `BrandedCommunicationPdfGenerator` Commercial & Receipt modules:
 * - **Template A (6 Commercial Documents)**: `INVOICE`, `QUOTATION`, `SALES_ORDER`, `DELIVERY`, `RETURN`, `EXCHANGE`
 * - **Template E (2 Payment Receipts)**: `PAYMENT`, `SUPPLIER_PAYMENT`
 *
 * Strictly presentation-only: renders recipient-safe [SafeDocument] verbatim without altering any
 * financial figures, preserving thumbnails, variant/SKU, historical vs current snapshots, QR verification,
 * and authorized signatures.
 */
object UdreCommunicationCommercialAdapter {

    val COMMERCIAL_MODULES: Set<CommunicationModule> = setOf(
        CommunicationModule.INVOICE,
        CommunicationModule.QUOTATION,
        CommunicationModule.SALES_ORDER,
        CommunicationModule.DELIVERY,
        CommunicationModule.RETURN,
        CommunicationModule.EXCHANGE
    )

    val RECEIPT_MODULES: Set<CommunicationModule> = setOf(
        CommunicationModule.PAYMENT,
        CommunicationModule.SUPPLIER_PAYMENT
    )

    val SUPPORTED_MODULES: Set<CommunicationModule> = COMMERCIAL_MODULES + RECEIPT_MODULES

    fun supports(module: CommunicationModule): Boolean = module in SUPPORTED_MODULES

    fun buildLayoutRequest(
        context: Context?,
        document: SafeDocument,
        settings: CommunicationSettings,
        language: String,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = document.asOfMillis
    ): UdreDocumentLayoutRequest = when (document.request.module) {
        in RECEIPT_MODULES -> buildReceiptVoucherRequest(
            context, document, settings, language, themePreset, appearance, brandingOverride, generatedAtMs
        )
        else -> buildCommercialDocumentRequest(
            context, document, settings, language, themePreset, appearance, brandingOverride, generatedAtMs
        )
    }

    private fun buildCommercialDocumentRequest(
        context: Context?,
        document: SafeDocument,
        settings: CommunicationSettings,
        language: String,
        themePreset: ThemePreset,
        appearance: PdfAppearancePreferences,
        brandingOverride: UdreResolvedBranding?,
        generatedAtMs: Long
    ): UdreDocumentLayoutRequest {
        val isBn = language.equals("bn", ignoreCase = true)
        val effectiveAppearance = appearance.copy(
            showProductThumbnails = appearance.showProductThumbnails && settings.showProductPhoto,
            showSignatureArea = appearance.showSignatureArea && settings.includeSignature,
            showQrAndBarcodes = appearance.showQrAndBarcodes && settings.showQrCode
        )
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = effectiveAppearance,
            appLanguage = if (isBn) AppLanguage.BANGLA else AppLanguage.ENGLISH,
            family = UdreDocumentFamily.COMMERCIAL_A,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val branding = brandingOverride ?: resolveBranding(context, document, effectiveAppearance)
        val module = document.request.module
        val currency = document.lineItems.firstOrNull()?.currencyCode ?: document.brand?.currencyCode ?: "BDT"
        val fmtMoney = { minor: Long -> UdreFormatters.formatMoneyMinor(minor, currency, lang) }

        val statusPair = resolveStatusPair(document.status, sem)
        val statusText = document.status.title(language)
        val docDateMs = document.documentDateMillis ?: document.asOfMillis

        val ib = document.invoiceBreakdown
        val db = document.deliveryBreakdown
        val reb = document.returnExchangeBreakdown
        val hidePrices = module == CommunicationModule.DELIVERY

        val metaRows = buildList {
            add(MetadataRowItem("তারিখ", "Date", UdreFormatters.formatDate(docDateMs, lang)))
            document.validUntilMillis?.let {
                add(MetadataRowItem("মেয়াদ", "Valid Until", UdreFormatters.formatDate(it, lang)))
            }
            ib?.dueDateMillis?.let {
                add(MetadataRowItem("পরিশোধের তারিখ", "Due Date", UdreFormatters.formatDate(it, lang)))
            }
            ib?.salesType?.takeIf { it.isNotBlank() }?.let {
                add(MetadataRowItem("বিক্রয় ধরন", "Sales Type", it))
            }
            db?.invoiceNumber?.takeIf { it.isNotBlank() }?.let {
                add(MetadataRowItem("রেফারেন্স ইনভয়েস", "Ref. Invoice", it, isBold = true))
            }
            db?.deliveryPerson?.takeIf { it.isNotBlank() }?.let {
                add(MetadataRowItem("ডেলিভারি প্রতিনিধি", "Delivery Person", it))
            }
            db?.transportInfo?.takeIf { it.isNotBlank() }?.let {
                add(MetadataRowItem("পরিবহন", "Transport", it))
            }
            db?.let {
                add(MetadataRowItem("মোট প্রেরিত পরিমাণ", "Total Dispatched", UdreFormatters.formatNumber(it.totalDispatchedQuantity.toLong(), lang), isBold = true))
            }
            reb?.referenceInvoiceNumber?.takeIf { it.isNotBlank() }?.let {
                add(MetadataRowItem("মূল ইনভয়েস", "Ref. Invoice", it, isBold = true))
            }
            reb?.refundOrPaymentMethod?.takeIf { it.isNotBlank() }?.let {
                add(MetadataRowItem("পেমেন্ট/রিফান্ড মাধ্যম", "Method", it))
            }
            document.scheduledDeliveryInfo?.takeIf { it.isNotBlank() }?.let {
                add(MetadataRowItem("ডেলিভারি তথ্য", "Delivery", it))
            }
        }

        val items = document.lineItems.mapIndexed { idx, item ->
            val title = UdreLocalizer.text(
                item.titleBn.ifBlank { item.titleEn },
                item.titleEn.ifBlank { item.titleBn },
                lang
            )
            val skuSub = if (settings.showVariantSku) {
                item.sku?.takeIf { it.isNotBlank() }?.let { "SKU: $it" }
            } else null
            val variantStr = listOfNotNull(
                item.color?.takeIf { it.isNotBlank() },
                item.size?.takeIf { it.isNotBlank() }
            ).joinToString(" / ").takeIf { it.isNotBlank() }
            val qtyStr = "${UdreFormatters.formatNumber(item.quantity.toLong(), lang)} ${item.unit}"

            ProductVariantRowInput(
                serialNo = if (item.index > 0) item.index else idx + 1,
                productName = title,
                skuOrSubline = skuSub,
                thumbnailPath = item.thumbnailPath,
                variantText = variantStr,
                cartonOrBatchText = item.secondaryQuantityText?.takeIf { it.isNotBlank() },
                quantityText = qtyStr,
                unitPriceText = if (hidePrices) null else fmtMoney(item.unitPriceMinor),
                discountText = if (!hidePrices && item.discountMinor > 0L) "-${fmtMoney(item.discountMinor)}" else null,
                lineTotalText = if (hidePrices) null else fmtMoney(item.lineTotalMinor)
            )
        }

        val summaryRows = buildList {
            when {
                ib != null -> {
                    add(FinancialSummaryRow("সাবটোটাল", "Subtotal", fmtMoney(ib.grossItemsTotalMinor)))
                    if (ib.itemDiscountTotalMinor > 0L) {
                        add(FinancialSummaryRow("পণ্য ছাড়", "Item Discount", "-${fmtMoney(ib.itemDiscountTotalMinor)}", sem.dangerRed.foreground))
                    }
                    if (ib.invoiceDiscountMinor > 0L) {
                        add(FinancialSummaryRow("ইনভয়েস ছাড়", "Invoice Discount", "-${fmtMoney(ib.invoiceDiscountMinor)}", sem.dangerRed.foreground))
                    }
                    if (ib.additionalChargesMinor != 0L) {
                        add(FinancialSummaryRow("অতিরিক্ত চার্জ / ভ্যাট", "Additional Charges / Tax", fmtMoney(ib.additionalChargesMinor)))
                    }
                    add(FinancialSummaryRow("নিট সর্বমোট", "Net Invoice Total", fmtMoney(ib.netInvoiceAmountMinor), isEmphasizedTotal = true))
                    if (ib.creditReturnMinor > 0L) {
                        add(FinancialSummaryRow("বিক্রয় ফেরত ক্রেডিট", "Return Credit", "-${fmtMoney(ib.creditReturnMinor)}", sem.warningAmber.foreground))
                    }
                    if (ib.allocatedPaymentMinor > 0L) {
                        add(FinancialSummaryRow("পরিশোধিত", "Paid Amount", fmtMoney(ib.allocatedPaymentMinor), sem.positiveGreen.foreground))
                    }
                    if (settings.includeInvoiceDue) {
                        add(FinancialSummaryRow("ইনভয়েস বকেয়া", "Invoice Due", fmtMoney(ib.invoiceDueMinor), if (ib.invoiceDueMinor > 0L) sem.dangerRed.foreground else sem.positiveGreen.foreground))
                    }
                }

                reb != null -> {
                    if (reb.returnAmountMinor != 0L) {
                        add(FinancialSummaryRow("ফেরত পণ্যের মূল্য", "Return Amount", fmtMoney(reb.returnAmountMinor), isEmphasizedTotal = true))
                    }
                    if (reb.cashOrBankRefundMinor != 0L) {
                        add(FinancialSummaryRow("নগদ/ব্যাংক রিফান্ড", "Cash / Bank Refund", fmtMoney(reb.cashOrBankRefundMinor), sem.warningAmber.foreground))
                    }
                    if (reb.creditedToAccountMinor != 0L) {
                        add(FinancialSummaryRow("অ্যাকাউন্টে সমন্বয়", "Credited to Account", fmtMoney(reb.creditedToAccountMinor), sem.positiveGreen.foreground))
                    }
                    if (reb.netPriceDifferenceMinor != 0L) {
                        add(FinancialSummaryRow("নিট মূল্যের পার্থক্য", "Net Price Difference", fmtMoney(reb.netPriceDifferenceMinor), isEmphasizedTotal = true))
                    }
                }

                !hidePrices && document.lineItems.isNotEmpty() -> {
                    val gross = document.lineItems.sumOf { it.unitPriceMinor * it.quantity }
                    val disc = document.lineItems.sumOf { it.discountMinor }
                    val net = document.lineItems.sumOf { it.lineTotalMinor }
                    add(FinancialSummaryRow("সাবটোটাল", "Subtotal", fmtMoney(gross)))
                    if (disc > 0L) {
                        add(FinancialSummaryRow("মোট ছাড়", "Total Discount", "-${fmtMoney(disc)}", sem.dangerRed.foreground))
                    }
                    add(FinancialSummaryRow("আনুমানিক সর্বমোট", "Estimated Total", fmtMoney(net), isEmphasizedTotal = true))
                }
            }
        }

        val balanceCard: OutstandingBalanceData? = when {
            hidePrices -> null
            ib != null && settings.includeOutstanding -> {
                val dueMinor = ib.currentAccountBalanceMinor
                val pair = when {
                    dueMinor > 0L -> sem.dangerRed
                    dueMinor < 0L -> sem.creditBlue
                    else -> sem.positiveGreen
                }
                val sub = buildList {
                    if (ib.hasHistoricalSnapshot && ib.historicalPreviousBalanceMinor != null && settings.includePreviousDue) {
                        add("${UdreLocalizer.text("পূর্বের জের", "Prev", lang)}: ${fmtMoney(ib.historicalPreviousBalanceMinor)}")
                    }
                    add("${UdreLocalizer.text("বিল বকেয়া", "Bill Due", lang)}: ${fmtMoney(ib.invoiceDueMinor)}")
                }.joinToString(" • ")
                OutstandingBalanceData(
                    titleBn = if (dueMinor < 0L) "অগ্রিম ক্রেডিট জের" else "বর্তমান মোট বকেয়া",
                    titleEn = if (dueMinor < 0L) "Advance Credit Balance" else "Current Account Balance",
                    amountText = fmtMoney(dueMinor),
                    subtitle = sub,
                    semanticPair = pair
                )
            }

            reb != null -> {
                val bal = reb.currentAccountBalanceMinor
                OutstandingBalanceData(
                    titleBn = "সমন্বয় পরবর্তী জের",
                    titleEn = "Current Account Balance",
                    amountText = fmtMoney(bal),
                    subtitle = statusText,
                    semanticPair = if (bal > 0L) sem.dangerRed else sem.positiveGreen
                )
            }

            document.balanceMinor != null -> {
                val bal = document.balanceMinor
                OutstandingBalanceData(
                    titleBn = "অ্যাকাউন্ট জের",
                    titleEn = "Account Balance",
                    amountText = fmtMoney(bal),
                    subtitle = statusText,
                    semanticPair = if (bal > 0L) sem.dangerRed else sem.positiveGreen
                )
            }

            else -> null
        }

        val notes = buildList {
            ib?.notes?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
            ib?.paymentTerms?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
            db?.notes?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
            if (settings.includeInstructions) {
                settings.paymentInstructions.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
                settings.bankDetails.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
            }
            settings.defaultPaymentTerms.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
            document.warnings.filter { it.isNotBlank() }.forEach { add(it) }
        }.distinct()

        val qrPayload = ib?.qrVerificationPayload?.takeIf { it.isNotBlank() }
            ?: "ADVANCEERP|${module.name}|${document.number}|${document.balanceMinor ?: 0L}"

        val watermark = when {
            document.status == CommunicationStatus.PAID && module == CommunicationModule.INVOICE -> "PAID" to false
            else -> null
        }

        val party = PartyInfoData(
            sectionTitleBn = if (document.supplier) "সরবরাহকারী" else "ক্রেতার তথ্য",
            sectionTitleEn = if (document.supplier) "Supplier" else "Bill To",
            partyName = document.party?.name?.ifBlank { document.partyName } ?: document.partyName,
            partyCode = document.party?.code?.takeIf { it.isNotBlank() },
            phone = (document.party?.phone?.ifBlank { document.phone } ?: document.phone).takeIf { it.isNotBlank() },
            address = document.party?.address?.takeIf { it.isNotBlank() }
        )

        val input = CommercialDocumentInput(
            titleBn = module.bn,
            titleEn = module.en.uppercase(),
            documentNumber = document.number,
            statusText = statusText,
            statusPair = statusPair,
            watermarkText = watermark?.first,
            watermarkIsDanger = watermark?.second ?: false,
            showContactStrip = true,
            party = party,
            metadata = ReportMetadataData(
                sectionTitleBn = "ডকুমেন্ট বিবরণ",
                sectionTitleEn = "Document Details",
                rows = metaRows,
                statusText = statusText,
                statusPair = statusPair
            ),
            items = items,
            itemsSectionTitleBn = if (hidePrices) "ডেলিভারি পণ্যের তালিকা" else "পণ্যের বিবরণ",
            itemsSectionTitleEn = if (hidePrices) "Dispatched Items" else "Item Details",
            currencyCode = currency,
            hidePrices = hidePrices,
            summaryRows = summaryRows,
            balanceCard = balanceCard,
            notes = notes,
            qrBarcode = if (effectiveAppearance.showQrAndBarcodes) UdreQrBarcodeData(qrPayload = qrPayload) else null,
            signatureSlots = if (effectiveAppearance.showSignatureArea) {
                listOf(
                    UdreSignatureSlot(if (hidePrices) "গ্রহণকারীর স্বাক্ষর" else "ক্রেতার স্বাক্ষর", if (hidePrices) "Receiver Signature" else "Customer Signature"),
                    UdreSignatureSlot("অনুমোদিত স্বাক্ষর", "Authorized Signature", embedAuthorizedSignature = true)
                )
            } else emptyList(),
            generatedAtMs = generatedAtMs
        )

        return TemplateACommercialDocument.buildLayoutRequest(
            context = context,
            branding = branding,
            input = input,
            tokens = tokens
        )
    }

    private fun buildReceiptVoucherRequest(
        context: Context?,
        document: SafeDocument,
        settings: CommunicationSettings,
        language: String,
        themePreset: ThemePreset,
        appearance: PdfAppearancePreferences,
        brandingOverride: UdreResolvedBranding?,
        generatedAtMs: Long
    ): UdreDocumentLayoutRequest {
        val isBn = language.equals("bn", ignoreCase = true)
        val effectiveAppearance = appearance.copy(
            showSignatureArea = appearance.showSignatureArea && settings.includeSignature,
            showQrAndBarcodes = appearance.showQrAndBarcodes && settings.showQrCode
        )
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = effectiveAppearance,
            appLanguage = if (isBn) AppLanguage.BANGLA else AppLanguage.ENGLISH,
            family = UdreDocumentFamily.RECEIPT_VOUCHER_E,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val branding = brandingOverride ?: resolveBranding(context, document, effectiveAppearance)
        val module = document.request.module
        val isSupplier = module == CommunicationModule.SUPPLIER_PAYMENT || document.supplier
        val pb = document.paymentBreakdown
        val currency = pb?.currencyCode ?: document.brand?.currencyCode ?: "BDT"
        val fmtMoney = { minor: Long -> UdreFormatters.formatMoneyMinor(minor, currency, lang) }

        val paidMinor = pb?.paymentAmountMinor ?: 0L
        val statusPair = resolveStatusPair(document.status, sem)
        val statusText = document.status.title(language)

        val heroCard = OutstandingBalanceData(
            titleBn = if (isSupplier) "সরবরাহকারীকে পরিশোধিত অর্থ" else "মোট গৃহীত অর্থ",
            titleEn = if (isSupplier) "Amount Paid to Supplier" else "Total Amount Received",
            amountText = fmtMoney(paidMinor),
            subtitle = "${pb?.paymentMethod ?: "Cash/Bank"} • ${UdreFormatters.formatDate(pb?.paymentDateMillis ?: document.asOfMillis, lang)}",
            semanticPair = sem.positiveGreen
        )

        val party = PartyInfoData(
            sectionTitleBn = if (isSupplier) "যাকে পরিশোধ করা হয়েছে" else "যার নিকট হতে প্রাপ্ত",
            sectionTitleEn = if (isSupplier) "Paid To (Supplier)" else "Received From",
            partyName = document.party?.name?.ifBlank { document.partyName } ?: document.partyName,
            partyCode = document.party?.code?.takeIf { it.isNotBlank() },
            phone = (document.party?.phone?.ifBlank { document.phone } ?: document.phone).takeIf { it.isNotBlank() },
            address = document.party?.address?.takeIf { it.isNotBlank() }
        )

        val paymentDetails = PaymentDetailsData(
            paymentMethod = pb?.paymentMethod ?: "Cash",
            transactionRef = pb?.referenceNote?.takeIf { it.isNotBlank() },
            paymentDateText = UdreFormatters.formatDateTime(pb?.paymentDateMillis ?: document.asOfMillis, lang)
        )

        val allocCols = listOf(
            UdreColumnSpec("sl", "#", UdreHorizontalAlignment.CENTER, false, 24f, maxWidthPt = 32f, weight = 0.25f, canWrap = false),
            UdreColumnSpec("ref", UdreLocalizer.text("ইনভয়েস / পিও নম্বর", "Invoice / PO Number", lang), UdreHorizontalAlignment.START, false, 180f, weight = 2.4f),
            UdreColumnSpec("amt", UdreLocalizer.text("সমন্বয়কৃত পরিমাণ", "Allocated Amount", lang), UdreHorizontalAlignment.END, true, 100f, weight = 1.1f, canWrap = false)
        )
        val allocRows = if (pb != null && pb.allocations.isNotEmpty()) {
            pb.allocations.mapIndexed { idx, alloc ->
                UdreTableRowData(
                    listOf(
                        UdreTableCellData("${idx + 1}"),
                        UdreTableCellData(alloc.invoiceNumber, isBold = true),
                        UdreTableCellData(fmtMoney(alloc.amountMinor), textColorArgb = sem.positiveGreen.foreground, isBold = true)
                    )
                )
            } + UdreTableRowData(
                listOf(
                    UdreTableCellData(""),
                    UdreTableCellData(UdreLocalizer.text("মোট বরাদ্দকৃত", "Total Allocated", lang), isBold = true),
                    UdreTableCellData(fmtMoney(pb.allocatedToInvoicesMinor), isBold = true)
                ),
                isTotalRow = true
            )
        } else emptyList()

        val balanceImpactRows = buildList {
            pb?.previousBalanceMinor?.let {
                add(FinancialSummaryRow("পূর্ববর্তী জের", "Previous Balance", fmtMoney(it)))
            }
            add(FinancialSummaryRow(if (isSupplier) "বর্তমান পরিশোধ" else "বর্তমান প্রাপ্তি", if (isSupplier) "Amount Paid" else "Amount Received", "-${fmtMoney(paidMinor)}", sem.positiveGreen.foreground))
            if (pb != null && pb.unallocatedAdvanceMinor > 0L) {
                add(FinancialSummaryRow("অবরাদ্দকৃত অগ্রিম", "Unallocated Advance", fmtMoney(pb.unallocatedAdvanceMinor), sem.creditBlue.foreground))
            }
            val closing = pb?.balanceAfterPaymentMinor ?: pb?.currentAccountBalanceMinor ?: document.balanceMinor ?: 0L
            add(
                FinancialSummaryRow(
                    "বর্তমান অবশিষ্ট জের",
                    "Current Remaining Balance",
                    fmtMoney(closing),
                    if (closing > 0L) sem.dangerRed.foreground else sem.positiveGreen.foreground,
                    isEmphasizedTotal = true
                )
            )
        }

        val notes = buildList {
            pb?.referenceNote?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
            if (pb?.hasLaterActivityAfterPayment == true) {
                add(
                    if (isBn) "এই পেমেন্টের পরে অতিরিক্ত লেনদেন হয়েছে; বর্তমান মোট জের: ${fmtMoney(pb.currentAccountBalanceMinor)}"
                    else "Additional account activity occurred after this payment; current total balance: ${fmtMoney(pb.currentAccountBalanceMinor)}"
                )
            }
            document.warnings.filter { it.isNotBlank() }.forEach { add(it) }
        }

        val qrPayload = "ADVANCEERP|${module.name}|${pb?.paymentNumber ?: document.number}|$paidMinor|$currency"

        val input = ReceiptVoucherInput(
            titleBn = module.bn,
            titleEn = module.en.uppercase(),
            voucherNumber = pb?.paymentNumber?.ifBlank { document.number } ?: document.number,
            statusText = statusText,
            statusPair = statusPair,
            heroAmountCard = heroCard,
            party = party,
            paymentDetails = paymentDetails,
            allocationColumns = allocCols,
            allocationRows = allocRows,
            balanceImpactRows = balanceImpactRows,
            notes = notes,
            qrBarcode = if (effectiveAppearance.showQrAndBarcodes) UdreQrBarcodeData(qrPayload = qrPayload) else null,
            signatureSlots = if (effectiveAppearance.showSignatureArea) {
                listOf(
                    UdreSignatureSlot(if (isSupplier) "সরবরাহকারী / প্রাপক" else "গ্রাহক / প্রদানকারী", if (isSupplier) "Beneficiary" else "Payer / Party"),
                    UdreSignatureSlot("হিসাবরক্ষক", "Accountant"),
                    UdreSignatureSlot("অনুমোদিত স্বাক্ষর", "Authorized By", embedAuthorizedSignature = true)
                )
            } else emptyList(),
            generatedAtMs = generatedAtMs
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
        document: SafeDocument,
        settings: CommunicationSettings,
        language: String,
        outputFile: File,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance
    ): UdreRenderResult {
        val effectiveAppearance = appearance.copy(
            showProductThumbnails = appearance.showProductThumbnails && settings.showProductPhoto,
            showSignatureArea = appearance.showSignatureArea && settings.includeSignature,
            showQrAndBarcodes = appearance.showQrAndBarcodes && settings.showQrCode
        )
        val branding = resolveBranding(context, document, effectiveAppearance)
        return try {
            val request = buildLayoutRequest(
                context = context,
                document = document,
                settings = settings,
                language = language,
                themePreset = themePreset,
                appearance = appearance,
                brandingOverride = branding
            )
            UdrePdfRenderEngine.renderToFile(context, request, outputFile)
        } finally {
            branding.recycleBitmaps()
        }
    }

    private fun resolveStatusPair(
        status: CommunicationStatus,
        sem: com.pocketdev.advance_erp.core.pdf.udre.UdreSemanticTokens
    ) = when (status) {
        CommunicationStatus.PAID, CommunicationStatus.SETTLED -> sem.positiveGreen
        CommunicationStatus.PARTIAL, CommunicationStatus.PREVIOUS_DUE -> sem.warningAmber
        CommunicationStatus.UNPAID, CommunicationStatus.OVERDUE -> sem.dangerRed
        CommunicationStatus.CREDIT -> sem.creditBlue
        CommunicationStatus.GENERAL -> sem.neutralTheme
    }

    private fun resolveBranding(
        context: Context?,
        document: SafeDocument,
        appearance: PdfAppearancePreferences
    ): UdreResolvedBranding {
        val b = document.brand
        val logoBitmap = if (context != null && appearance.showCompanyLogo) {
            CompanyBrandingHelper.loadCompanyLogoBitmap(context, businessProfile = null)
        } else null
        val sigBitmap = if (context != null && appearance.showSignatureArea) {
            CompanyBrandingHelper.loadAuthorizedSignatureBitmap(context)
        } else null
        return UdreResolvedBranding(
            companyName = b?.companyName?.trim()?.takeIf { it.isNotEmpty() } ?: "ADVANCE ERP",
            phone = b?.phone?.trim().orEmpty(),
            address = b?.address?.trim().orEmpty(),
            binOrTaxNumber = b?.binNumber?.trim().orEmpty(),
            email = b?.email?.trim().orEmpty(),
            website = b?.website?.trim().orEmpty(),
            tagline = b?.tagline?.trim().orEmpty(),
            showLogo = appearance.showCompanyLogo,
            showSignature = appearance.showSignatureArea,
            logoBitmap = logoBitmap,
            signatureBitmap = sigBitmap
        )
    }
}
