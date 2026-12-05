package com.pocketdev.advance_erp.core.pdf.udre.adapters

import android.content.Context
import com.pocketdev.advance_erp.core.communication.CommunicationModule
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
import com.pocketdev.advance_erp.core.pdf.udre.components.LedgerTableRowInput
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.PartyInfoData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreSignatureSlot
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import com.pocketdev.advance_erp.core.pdf.udre.templates.LedgerStatementInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateBLedgerStatement
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.CompanyBrandingHelper
import com.pocketdev.advance_erp.data.entity.CommunicationSettings
import java.io.File

/**
 * Phase 5 UDRE Adapter for `BrandedCommunicationPdfGenerator` Statement / Ledger / Reminder modules ONLY:
 * - `#03` `CommunicationModule.LEDGER` -> **Template B**
 * - `#04` `CommunicationModule.REMINDER` -> **Template B**
 * - `#13` `CommunicationModule.STATEMENT` -> **Template B**
 * - `#14` `CommunicationModule.SUPPLIER_STATEMENT` -> **Template B**
 *
 * Strictly presentation-only (consumes recipient-safe [SafeDocument] verbatim without altering any figures).
 */
object UdreCommunicationStatementAdapter {

    val SUPPORTED_MODULES: Set<CommunicationModule> = setOf(
        CommunicationModule.LEDGER,
        CommunicationModule.REMINDER,
        CommunicationModule.STATEMENT,
        CommunicationModule.SUPPLIER_STATEMENT
    )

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
            family = UdreDocumentFamily.LEDGER_STATEMENT_B,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic

        val branding = brandingOverride ?: resolveCommunicationBranding(context, document, effectiveAppearance)
        val module = document.request.module
        val isSupplier = document.supplier || module.isSupplierModule()
        val currency = document.statementBreakdown?.currencyCode ?: document.brand?.currencyCode ?: "BDT"
        val fmtMoney = { minor: Long -> UdreFormatters.formatMoneyMinor(minor, currency, lang) }

        val sb = document.statementBreakdown
        val rb = document.reminderBreakdown
        val closingMinor = sb?.closingBalanceMinor ?: rb?.currentTotalDueMinor ?: document.balanceMinor ?: 0L
        val closingPair = when {
            closingMinor > 0L -> sem.dangerRed
            closingMinor < 0L -> sem.creditBlue
            else -> sem.positiveGreen
        }

        val kpiCards = when {
            sb != null -> listOf(
                UdreKpiCardItem("প্রারম্ভিক", "Opening", fmtMoney(sb.openingBalanceMinor), semanticPair = sem.neutralTheme),
                UdreKpiCardItem(if (isSupplier) "ক্রয়" else "বিক্রয়", if (isSupplier) "Purchases" else "Sales", fmtMoney(sb.totalSalesOrPurchasesMinor), semanticPair = sem.creditBlue),
                UdreKpiCardItem("পেমেন্ট", "Payments", fmtMoney(sb.totalPaymentMinor), semanticPair = sem.positiveGreen),
                UdreKpiCardItem("ফেরত/সমন্বয়", "Ret./Adj.", fmtMoney(sb.totalReturnMinor + sb.netAdjustmentMinor), semanticPair = sem.warningAmber),
                UdreKpiCardItem("সমাপনী জের", "Closing", fmtMoney(sb.closingBalanceMinor), semanticPair = closingPair)
            )

            rb != null -> listOf(
                UdreKpiCardItem("পূর্ববর্তী বকেয়া", "Prior Balance", fmtMoney(rb.priorBalanceMinor), semanticPair = sem.neutralTheme),
                UdreKpiCardItem("অপরিশোধিত বিল", "Unpaid Bills", UdreFormatters.formatNumber(rb.unpaidInvoiceCount.toLong(), lang), semanticPair = sem.warningAmber),
                UdreKpiCardItem("সর্বশেষ পেমেন্ট", "Last Payment", fmtMoney(rb.latestPaymentAmountMinor ?: 0L), semanticPair = sem.positiveGreen),
                UdreKpiCardItem("মোট বকেয়া", "Total Due", fmtMoney(rb.currentTotalDueMinor), semanticPair = closingPair)
            )

            else -> listOf(
                UdreKpiCardItem("পূর্ববর্তী জের", "Previous", fmtMoney(document.previousMinor ?: 0L), semanticPair = sem.neutralTheme),
                UdreKpiCardItem("বর্তমান জের", "Current Balance", fmtMoney(closingMinor), semanticPair = closingPair)
            )
        }

        val rows: List<LedgerTableRowInput> = when {
            sb != null && sb.transactions.isNotEmpty() -> sb.transactions.map { row ->
                val typeUpper = row.transactionType.uppercase()
                val descUpper = row.description.uppercase()
                val isCancelled = typeUpper.contains("CANCEL") || typeUpper.contains("VOID") || typeUpper.contains("REVERS") ||
                    descUpper.contains("CANCELLED") || descUpper.contains("REVERSED")
                val statusPair = when {
                    isCancelled -> sem.dangerRed
                    typeUpper.contains("PAY") || typeUpper.contains("RECEIPT") -> sem.positiveGreen
                    typeUpper.contains("RETURN") || typeUpper.contains("REFUND") -> sem.warningAmber
                    else -> sem.creditBlue
                }
                LedgerTableRowInput(
                    dateText = UdreFormatters.formatDate(row.dateMillis, lang),
                    referenceText = row.referenceNumber,
                    particularsText = row.description,
                    statusText = if (isCancelled) "CANCELLED" else row.transactionType,
                    statusPair = statusPair,
                    debitText = if (row.debitMinor != 0L) fmtMoney(row.debitMinor) else "",
                    creditText = if (row.creditMinor != 0L) fmtMoney(row.creditMinor) else "",
                    balanceText = fmtMoney(row.runningBalanceMinor),
                    isCancelledOrReversed = isCancelled
                )
            }

            rb != null -> buildList {
                add(
                    LedgerTableRowInput(
                        dateText = UdreFormatters.formatDate(rb.asOfMillis, lang),
                        referenceText = "OPENING",
                        particularsText = UdreLocalizer.text("পূর্ববর্তী বকেয়া জের", "Prior Outstanding Balance", lang),
                        statusText = "PRIOR",
                        statusPair = sem.neutralTheme,
                        debitText = if (rb.priorBalanceMinor > 0L) fmtMoney(rb.priorBalanceMinor) else "",
                        creditText = if (rb.priorBalanceMinor < 0L) fmtMoney(-rb.priorBalanceMinor) else "",
                        balanceText = fmtMoney(rb.priorBalanceMinor)
                    )
                )
                rb.latestInvoiceNumber?.takeIf { it.isNotBlank() }?.let { invNo ->
                    val amt = rb.latestInvoiceAmountMinor ?: 0L
                    add(
                        LedgerTableRowInput(
                            dateText = rb.latestInvoiceDateMillis?.let { UdreFormatters.formatDate(it, lang) } ?: "—",
                            referenceText = invNo,
                            particularsText = UdreLocalizer.text("সর্বশেষ বিক্রয় ইনভয়েস", "Latest Sales Invoice", lang),
                            statusText = "INVOICE",
                            statusPair = sem.creditBlue,
                            debitText = fmtMoney(amt),
                            creditText = "",
                            balanceText = "—"
                        )
                    )
                }
                rb.latestPaymentNumber?.takeIf { it.isNotBlank() }?.let { payNo ->
                    val amt = rb.latestPaymentAmountMinor ?: 0L
                    add(
                        LedgerTableRowInput(
                            dateText = rb.latestPaymentDateMillis?.let { UdreFormatters.formatDate(it, lang) } ?: "—",
                            referenceText = payNo,
                            particularsText = UdreLocalizer.text("সর্বশেষ পরিশোধ / রসিদ", "Latest Payment Received", lang),
                            statusText = "PAYMENT",
                            statusPair = sem.positiveGreen,
                            debitText = "",
                            creditText = fmtMoney(amt),
                            balanceText = "—"
                        )
                    )
                }
                if (rb.otherNetAdjustmentMinor != 0L) {
                    add(
                        LedgerTableRowInput(
                            dateText = UdreFormatters.formatDate(rb.asOfMillis, lang),
                            referenceText = "ADJ",
                            particularsText = UdreLocalizer.text("অন্যান্য নিট সমন্বয়", "Other Net Adjustments", lang),
                            statusText = "ADJ",
                            statusPair = sem.warningAmber,
                            debitText = if (rb.otherNetAdjustmentMinor > 0L) fmtMoney(rb.otherNetAdjustmentMinor) else "",
                            creditText = if (rb.otherNetAdjustmentMinor < 0L) fmtMoney(-rb.otherNetAdjustmentMinor) else "",
                            balanceText = fmtMoney(rb.currentTotalDueMinor)
                        )
                    )
                }
                add(
                    LedgerTableRowInput(
                        dateText = UdreFormatters.formatDate(rb.asOfMillis, lang),
                        referenceText = "TOTAL",
                        particularsText = UdreLocalizer.text("বর্তমান মোট বকেয়া", "Current Total Due", lang),
                        statusText = document.status.title(language),
                        statusPair = closingPair,
                        balanceText = fmtMoney(rb.currentTotalDueMinor),
                        isTotalRow = true
                    )
                )
            }

            else -> document.rows.map { r ->
                LedgerTableRowInput(
                    dateText = r.getOrNull(0).orEmpty(),
                    referenceText = r.getOrNull(1).orEmpty(),
                    particularsText = r.getOrNull(2).orEmpty(),
                    debitText = r.getOrNull(3).orEmpty(),
                    creditText = r.getOrNull(4).orEmpty(),
                    balanceText = r.getOrNull(5).orEmpty()
                )
            }
        }

        val startMs = when {
            sb != null && !sb.isAllTime -> sb.fromMillis
            document.request.from != null -> document.request.from
            else -> null
        }
        val endMs = when {
            sb != null && !sb.isAllTime -> sb.toMillis
            document.request.to != null -> document.request.to
            else -> null
        }

        val notes = buildList {
            if (module == CommunicationModule.REMINDER) {
                rb?.earliestDueDateMillis?.let { dueMs ->
                    add("${UdreLocalizer.text("মেয়াদোত্তীর্ণ তারিখ", "Earliest Due Date", lang)}: ${UdreFormatters.formatDate(dueMs, lang)}")
                }
                add(
                    if (isBn) "বকেয়া পরিশোধের জন্য আন্তরিক অনুরোধ রইল। ইতোমধ্যে পরিশোধ করে থাকলে এই স্মরণিকা উপেক্ষা করুন।"
                    else "Kindly arrange payment at your earliest convenience. Please disregard if already settled."
                )
            }
            document.warnings.filter { it.isNotBlank() }.forEach { add(it) }
            if (settings.includeInstructions) {
                settings.paymentInstructions.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
                settings.bankDetails.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
            }
            settings.defaultPaymentTerms.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
        }

        val partyInfo = PartyInfoData(
            sectionTitleBn = if (isSupplier) "সরবরাহকারী" else "গ্রাহক",
            sectionTitleEn = if (isSupplier) "Supplier" else "Customer",
            partyName = document.party?.name?.ifBlank { document.partyName } ?: document.partyName,
            partyCode = document.party?.code?.takeIf { it.isNotBlank() },
            phone = (document.party?.phone?.ifBlank { document.phone } ?: document.phone).takeIf { it.isNotBlank() },
            address = document.party?.address?.takeIf { it.isNotBlank() }
        )

        val closingTitleBn = when (module) {
            CommunicationModule.REMINDER -> "বর্তমান মোট বকেয়া"
            CommunicationModule.SUPPLIER_STATEMENT -> "সমাপনী সরবরাহকারী ব্যালেন্স"
            else -> "সমাপনী অ্যাকাউন্ট ব্যালেন্স"
        }
        val closingTitleEn = when (module) {
            CommunicationModule.REMINDER -> "Current Total Due"
            CommunicationModule.SUPPLIER_STATEMENT -> "Closing Supplier Balance"
            else -> "Closing Account Balance"
        }

        val input = LedgerStatementInput(
            titleBn = module.bn,
            titleEn = module.en.uppercase(),
            documentNumber = document.number.takeIf { it.isNotBlank() },
            party = partyInfo,
            startDateMs = startMs,
            endDateMs = endMs,
            kpiCards = kpiCards,
            rows = rows,
            tableTitleBn = if (module == CommunicationModule.REMINDER) "বকেয়া সারসংক্ষেপ বিবরণী" else "লেনদেন বিবরণী",
            tableTitleEn = if (module == CommunicationModule.REMINDER) "Due Breakdown Summary" else "Transaction Statement",
            includeStatusColumn = true,
            closingBalanceCard = OutstandingBalanceData(
                titleBn = closingTitleBn,
                titleEn = closingTitleEn,
                amountText = fmtMoney(closingMinor),
                subtitle = "${document.status.title(language)} • ${UdreLocalizer.text("তারিখ", "As of", lang)}: ${UdreFormatters.formatDate(document.asOfMillis, lang)}",
                semanticPair = closingPair
            ),
            notes = notes,
            signatureSlots = if (effectiveAppearance.showSignatureArea) {
                listOf(
                    UdreSignatureSlot("গ্রাহক / পার্টি", "Party Acknowledgement"),
                    UdreSignatureSlot("অনুমোদিত স্বাক্ষর", "Authorized Signature", embedAuthorizedSignature = true)
                )
            } else emptyList(),
            generatedAtMs = generatedAtMs
        )

        return TemplateBLedgerStatement.buildLayoutRequest(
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
            showSignatureArea = appearance.showSignatureArea && settings.includeSignature,
            showQrAndBarcodes = appearance.showQrAndBarcodes && settings.showQrCode
        )
        val branding = resolveCommunicationBranding(context, document, effectiveAppearance)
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

    private fun resolveCommunicationBranding(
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
