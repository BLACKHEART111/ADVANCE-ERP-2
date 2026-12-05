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
import com.pocketdev.advance_erp.core.pdf.udre.components.FinancialSummaryRow
import com.pocketdev.advance_erp.core.pdf.udre.components.MetadataRowItem
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.PartyInfoData
import com.pocketdev.advance_erp.core.pdf.udre.components.ProductVariantRowInput
import com.pocketdev.advance_erp.core.pdf.udre.components.ReportMetadataData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreQrBarcodeData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreSignatureSlot
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import com.pocketdev.advance_erp.core.pdf.udre.templates.PurchaseOperationsInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateDPurchaseOperations
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.CompanyBrandingHelper
import com.pocketdev.advance_erp.data.entity.CommunicationSettings
import java.io.File

/**
 * Phase 7 UDRE Adapter for `BrandedCommunicationPdfGenerator` Purchase & Packing modules:
 * - `#10` `CommunicationModule.PURCHASE_ORDER` -> **Template D**
 * - `#11` `CommunicationModule.PACKING` -> **Template D** (strictly price-hidden packing list)
 */
object UdreCommunicationOperationsAdapter {

    val SUPPORTED_MODULES: Set<CommunicationModule> = setOf(
        CommunicationModule.PURCHASE_ORDER,
        CommunicationModule.PACKING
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
            showProductThumbnails = appearance.showProductThumbnails && settings.showProductPhoto,
            showSignatureArea = appearance.showSignatureArea && settings.includeSignature,
            showQrAndBarcodes = appearance.showQrAndBarcodes && settings.showQrCode
        )
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = effectiveAppearance,
            appLanguage = if (isBn) AppLanguage.BANGLA else AppLanguage.ENGLISH,
            family = UdreDocumentFamily.OPERATIONS_D,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val branding = brandingOverride ?: resolveBranding(context, document, effectiveAppearance)
        val module = document.request.module
        val isPacking = module == CommunicationModule.PACKING
        val currency = document.lineItems.firstOrNull()?.currencyCode ?: document.brand?.currencyCode ?: "CNY"
        val fmtMoney = { minor: Long -> UdreFormatters.formatMoneyMinor(minor, currency, lang) }

        val totalQty = document.lineItems.sumOf { it.quantity }
        val totalForeignMinor = document.lineItems.sumOf { it.lineTotalMinor }

        val items = document.lineItems.mapIndexed { idx, item ->
            val title = UdreLocalizer.text(
                item.titleBn.ifBlank { item.titleEn },
                item.titleEn.ifBlank { item.titleBn },
                lang
            )
            val skuSub = if (settings.showVariantSku) item.sku?.takeIf { it.isNotBlank() }?.let { "SKU: $it" } else null
            val variantStr = listOfNotNull(
                item.color?.takeIf { it.isNotBlank() },
                item.size?.takeIf { it.isNotBlank() }
            ).joinToString(" / ").takeIf { it.isNotBlank() }

            ProductVariantRowInput(
                serialNo = if (item.index > 0) item.index else idx + 1,
                productName = title,
                skuOrSubline = skuSub,
                thumbnailPath = item.thumbnailPath,
                variantText = variantStr,
                cartonOrBatchText = item.secondaryQuantityText?.takeIf { it.isNotBlank() },
                quantityText = "${UdreFormatters.formatNumber(item.quantity.toLong(), lang)} ${item.unit}",
                unitPriceText = if (isPacking) null else fmtMoney(item.unitPriceMinor),
                discountText = if (!isPacking && item.discountMinor > 0L) "-${fmtMoney(item.discountMinor)}" else null,
                lineTotalText = if (isPacking) null else fmtMoney(item.lineTotalMinor)
            )
        }

        val party = PartyInfoData(
            sectionTitleBn = "সরবরাহকারী",
            sectionTitleEn = "Supplier",
            partyName = document.party?.name?.ifBlank { document.partyName } ?: document.partyName,
            partyCode = document.party?.code?.takeIf { it.isNotBlank() },
            phone = (document.party?.phone?.ifBlank { document.phone } ?: document.phone).takeIf { it.isNotBlank() },
            address = document.party?.address?.takeIf { it.isNotBlank() }
        )

        val metaRows = buildList {
            add(MetadataRowItem("তারিখ", "Date", UdreFormatters.formatDate(document.documentDateMillis ?: document.asOfMillis, lang)))
            if (!isPacking) {
                add(MetadataRowItem("মুদ্রা", "Currency", currency, isBold = true))
            }
            add(MetadataRowItem("মোট আইটেম", "Line Items", UdreFormatters.formatNumber(document.lineItems.size.toLong(), lang)))
            add(MetadataRowItem("মোট পরিমাণ", "Total Qty", "${UdreFormatters.formatNumber(totalQty.toLong(), lang)} PCS", isBold = true))
            document.fields.entries.take(3).forEach { (k, v) ->
                if (v.isNotBlank() && (!isPacking || !k.contains("amount", true) && !k.contains("price", true))) {
                    add(MetadataRowItem(k, k, v))
                }
            }
        }

        val kpis = buildList {
            add(UdreKpiCardItem("মোট লাইন", "SKUs", UdreFormatters.formatNumber(document.lineItems.size.toLong(), lang), semanticPair = sem.neutralTheme))
            add(UdreKpiCardItem("মোট ইউনিট", "Total Qty", UdreFormatters.formatNumber(totalQty.toLong(), lang), semanticPair = sem.creditBlue))
            if (!isPacking) {
                add(UdreKpiCardItem("মোট অর্ডার ($currency)", "Order Total", fmtMoney(totalForeignMinor), semanticPair = sem.positiveGreen))
            }
        }

        val summaryRows = if (!isPacking && document.lineItems.isNotEmpty()) {
            listOf(
                FinancialSummaryRow("মোট পণ্য মূল্য ($currency)", "Order Total ($currency)", fmtMoney(totalForeignMinor), isEmphasizedTotal = true)
            )
        } else emptyList()

        val highlightCard = if (!isPacking && document.balanceMinor != null) {
            val bal = document.balanceMinor
            OutstandingBalanceData(
                titleBn = "সরবরাহকারী বকেয়া (BDT)",
                titleEn = "Supplier Payable Balance",
                amountText = UdreFormatters.formatMoneyMinor(bal, "BDT", lang),
                subtitle = document.status.title(language),
                semanticPair = if (bal > 0L) sem.warningAmber else sem.positiveGreen
            )
        } else null

        val notes = buildList {
            document.warnings.filter { it.isNotBlank() }.forEach { add(it) }
            settings.defaultPaymentTerms.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
        }.distinct()

        val input = PurchaseOperationsInput(
            titleBn = module.bn,
            titleEn = module.en.uppercase(),
            documentNumber = document.number,
            statusText = document.status.title(language),
            statusPair = sem.creditBlue,
            party = party,
            metadata = ReportMetadataData("অর্ডার / প্যাকিং তথ্য", "Order / Packing Info", metaRows),
            kpiCards = kpis,
            primaryItems = items,
            primaryItemsTitleBn = if (isPacking) "প্যাকিং পণ্যের তালিকা" else "ক্রয় আদেশ পণ্যের তালিকা",
            primaryItemsTitleEn = if (isPacking) "Packing List Items" else "Purchase Order Items",
            currencyCode = currency,
            hidePrices = isPacking,
            summaryRows = summaryRows,
            totalHighlightCard = highlightCard,
            notes = notes,
            qrBarcode = if (effectiveAppearance.showQrAndBarcodes) UdreQrBarcodeData(barcodePayload = document.number) else null,
            signatureSlots = if (effectiveAppearance.showSignatureArea) {
                listOf(
                    UdreSignatureSlot("প্রস্তুতকারক", "Prepared By"),
                    UdreSignatureSlot("সরবরাহকারী / গুদাম", "Supplier / Warehouse"),
                    UdreSignatureSlot("অনুমোদিত স্বাক্ষর", "Authorized By", embedAuthorizedSignature = true)
                )
            } else emptyList(),
            generatedAtMs = generatedAtMs
        )

        return TemplateDPurchaseOperations.buildLayoutRequest(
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
