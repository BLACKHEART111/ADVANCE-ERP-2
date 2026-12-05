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
import com.pocketdev.advance_erp.core.pdf.udre.components.MetadataRowItem
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.PartyInfoData
import com.pocketdev.advance_erp.core.pdf.udre.components.ProductVariantRowInput
import com.pocketdev.advance_erp.core.pdf.udre.components.ReportMetadataData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreQrBarcodeData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableCellData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableRowData
import com.pocketdev.advance_erp.core.pdf.udre.templates.OperationsTableSection
import com.pocketdev.advance_erp.core.pdf.udre.templates.PurchaseOperationsInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateDPurchaseOperations
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.PoExportDataBuilder
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.data.entity.ImportCostItem
import com.pocketdev.advance_erp.data.entity.ImportShipment
import com.pocketdev.advance_erp.data.entity.InventoryCostLayer
import com.pocketdev.advance_erp.data.entity.LandedCostSnapshot
import com.pocketdev.advance_erp.data.entity.Product
import com.pocketdev.advance_erp.data.entity.ProductVariant
import com.pocketdev.advance_erp.data.entity.PurchaseOrder
import com.pocketdev.advance_erp.data.entity.PurchaseOrderItem
import com.pocketdev.advance_erp.data.entity.ShipmentCarton
import com.pocketdev.advance_erp.data.entity.Supplier
import com.pocketdev.advance_erp.data.entity.WarehouseReceipt
import com.pocketdev.advance_erp.data.entity.WarehouseReceiptItem
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Phase 7 UDRE Adapter for ALL 11 remaining `ImportPdfGenerator` operational reports -> **Template D**:
 * `#21` Company Internal PO, `#22` Supplier Commercial PO (strict foreign currency, zero BDT leak),
 * `#23` Freight Forwarder Packing List (strict zero prices), `#24` PO Alias, `#26` Shipment Packing List,
 * `#27` Landed Cost Sheet, `#28` Warehouse Receiving QC, `#29` Cost Variance, `#30` Damage & Loss Claim,
 * `#31` FIFO Cost Layers, and `#32` CBM Volume Report.
 */
object UdreImportOperationsAdapter {

    private fun tokens(
        isBangla: Boolean,
        themePreset: ThemePreset,
        appearance: PdfAppearancePreferences
    ) = UdreDesignSystem.resolve(
        preset = themePreset,
        appearanceMode = ActivePdfDesignState.currentAppearanceMode,
        appearance = appearance,
        appLanguage = if (isBangla) AppLanguage.BANGLA else AppLanguage.ENGLISH,
        family = UdreDocumentFamily.OPERATIONS_D,
        pageProfile = UdrePageProfile.A4_PORTRAIT
    )

    private fun renderWithBranding(
        context: Context,
        profile: BusinessProfile?,
        appearance: PdfAppearancePreferences,
        fileStem: String,
        build: (UdreResolvedBranding) -> UdreDocumentLayoutRequest
    ): UdreRenderResult {
        val branding = UdreBrandingResolver.resolve(context, profile, appearance, loadBitmaps = true)
        return try {
            val req = build(branding)
            val dir = File(context.cacheDir, "import_documents").apply { mkdirs() }
            val safeName = UdreFormatters.sanitizePdfFileName(fileStem, "import_doc")
            UdrePdfRenderEngine.renderToFile(context, req, File(dir, safeName))
        } finally {
            branding.recycleBitmaps()
        }
    }

    // -------------------------------------------------------------------------
    // 1. Company Internal PO (#21 & #24)
    // -------------------------------------------------------------------------
    fun buildCompanyInternalOrderRequest(
        context: Context?,
        order: PurchaseOrder,
        items: List<PurchaseOrderItem>,
        productsMap: Map<String, Product>,
        supplier: Supplier?,
        businessProfile: BusinessProfile?,
        isBangla: Boolean = false,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val t = tokens(isBangla, themePreset, appearance)
        val lang = t.effectiveLanguage
        val sem = t.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = context != null)
        val fmtCur = { m: Long -> UdreFormatters.formatMoneyMinor(m, order.currency, lang) }
        val fmtBdt = { m: Long -> UdreFormatters.formatMoneyMinor(m, "BDT", lang) }
        val fmtNum = { n: Int -> UdreFormatters.formatNumber(n.toLong(), lang) }

        val mappedItems = items.mapIndexed { idx, item ->
            val prod = productsMap[item.productId]
            val name = UdreLocalizer.text(prod?.nameBn?.ifBlank { prod.nameEn } ?: item.productId, prod?.nameEn ?: item.productId, lang)
            ProductVariantRowInput(
                serialNo = idx + 1,
                productName = name,
                skuOrSubline = prod?.baseSku?.let { "SKU: $it" },
                cartonOrBatchText = if (item.cartonQuantity > 0) "${item.cartonQuantity} CTN" else null,
                quantityText = "${fmtNum(item.quantity)} ${prod?.unit ?: "PCS"}",
                unitPriceText = fmtCur(item.unitPriceMinor),
                lineTotalText = fmtCur(item.totalAmountMinor)
            )
        }

        val remForeign = (order.totalAmountMinor - order.paidAmountMinor).coerceAtLeast(0L)
        val remBdt = (order.totalBdtAmountMinor - order.paidBdtAmountMinor).coerceAtLeast(0L)

        val input = PurchaseOperationsInput(
            titleBn = "অভ্যন্তরীণ ক্রয় আদেশ (Internal PO)",
            titleEn = "COMPANY INTERNAL PURCHASE ORDER",
            documentNumber = order.poNumber,
            subtitle = "Internal Management & Accounting Copy",
            statusText = order.status,
            statusPair = sem.creditBlue,
            party = PartyInfoData(
                "সরবরাহকারী", "Supplier",
                supplier?.companyName ?: "Supplier",
                supplier?.supplierCode,
                phone = supplier?.phone,
                address = supplier?.address
            ),
            metadata = ReportMetadataData(
                "অর্ডার ও বিনিময় হার", "Order & FX Metadata",
                listOf(
                    MetadataRowItem("তারিখ", "Order Date", UdreFormatters.formatDate(order.orderDate, lang)),
                    MetadataRowItem("মুদ্রা ও হার", "Currency / FX", "1 ${order.currency} = ${order.exchangeRateToBdt} BDT", isBold = true),
                    MetadataRowItem("মোট কার্টন / CBM", "Cartons / CBM", "${order.totalCartons} CTNs • ${order.totalCbm} m³"),
                    MetadataRowItem("মোট ওজন", "Gross / Net Wt", "${order.totalGrossWeightKg} / ${order.totalNetWeightKg} kg")
                ),
                statusText = order.status,
                statusPair = sem.creditBlue
            ),
            kpiCards = listOf(
                UdreKpiCardItem("মোট ইউনিট", "Total Qty", fmtNum(items.sumOf { it.quantity }), semanticPair = sem.neutralTheme),
                UdreKpiCardItem("অর্ডার (${order.currency})", "Foreign Total", fmtCur(order.totalAmountMinor), semanticPair = sem.creditBlue),
                UdreKpiCardItem("সমমূল্য (BDT)", "Total BDT", fmtBdt(order.totalBdtAmountMinor), semanticPair = sem.positiveGreen),
                UdreKpiCardItem("বকেয়া (BDT)", "Remaining BDT", fmtBdt(remBdt), semanticPair = if (remBdt > 0L) sem.dangerRed else sem.positiveGreen)
            ),
            primaryItems = mappedItems,
            currencyCode = order.currency,
            summaryRows = listOf(
                FinancialSummaryRow("মোট অর্ডার (${order.currency})", "PO Total (${order.currency})", fmtCur(order.totalAmountMinor)),
                FinancialSummaryRow("পরিশোধিত (${order.currency})", "Paid (${order.currency})", fmtCur(order.paidAmountMinor), sem.positiveGreen.foreground),
                FinancialSummaryRow("বকেয়া (${order.currency})", "Due (${order.currency})", fmtCur(remForeign), if (remForeign > 0L) sem.dangerRed.foreground else sem.positiveGreen.foreground),
                FinancialSummaryRow("মোট সমমূল্য (BDT)", "Grand Total (BDT)", fmtBdt(order.totalBdtAmountMinor), isEmphasizedTotal = true)
            ),
            totalHighlightCard = OutstandingBalanceData(
                titleBn = "অবশিষ্ট প্রদেয় (BDT)",
                titleEn = "Remaining Payable (BDT)",
                amountText = fmtBdt(remBdt),
                subtitle = "FX: 1 ${order.currency} = ${order.exchangeRateToBdt} BDT • Paid: ${fmtBdt(order.paidBdtAmountMinor)}",
                semanticPair = if (remBdt > 0L) sem.warningAmber else sem.positiveGreen
            ),
            notes = listOfNotNull(order.notes?.takeIf { it.isNotBlank() }),
            qrBarcode = UdreQrBarcodeData(barcodePayload = order.poNumber),
            generatedAtMs = generatedAtMs
        )
        return TemplateDPurchaseOperations.buildLayoutRequest(context, branding, input, t)
    }

    fun renderCompanyInternalOrderToFile(
        context: Context,
        order: PurchaseOrder,
        items: List<PurchaseOrderItem>,
        productsMap: Map<String, Product>,
        supplier: Supplier?,
        businessProfile: BusinessProfile?,
        isBangla: Boolean = false,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset
    ): UdreRenderResult = renderWithBranding(context, businessProfile, ActivePdfDesignState.currentAppearance, "Internal_PO_${order.poNumber}") { b ->
        buildCompanyInternalOrderRequest(context, order, items, productsMap, supplier, businessProfile, isBangla, themePreset, brandingOverride = b)
    }

    // -------------------------------------------------------------------------
    // 2. Supplier Commercial PO (#22) — STRICT FOREIGN CURRENCY ONLY (ZERO BDT LEAK!)
    // -------------------------------------------------------------------------
    fun buildSupplierCommercialOrderRequest(
        context: Context?,
        order: PurchaseOrder,
        items: List<PurchaseOrderItem>,
        productsMap: Map<String, Product>,
        supplier: Supplier?,
        businessProfile: BusinessProfile?,
        variantsMap: Map<String, ProductVariant> = emptyMap(),
        itemImagePaths: Map<String, String> = emptyMap(),
        cartons: List<ShipmentCarton> = emptyList(),
        selectedCartonNumbers: Set<String>? = null,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val export = PoExportDataBuilder.build(order, items, productsMap, supplier, businessProfile, variantsMap, itemImagePaths, cartons, selectedCartonNumbers)
        // Supplier Commercial PO is always international English (or follows explicit override)
        val t = tokens(isBangla = false, themePreset = themePreset, appearance = appearance)
        val lang = t.effectiveLanguage
        val sem = t.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = context != null)
        val fmtCur = { m: Long -> UdreFormatters.formatMoneyMinor(m, export.currency, lang) }

        val mappedItems = export.items.map { row ->
            val variant = listOf(row.color, row.size).filter { it.isNotBlank() }.joinToString(" / ").takeIf { it.isNotBlank() }
            ProductVariantRowInput(
                serialNo = row.index,
                productName = row.productName,
                skuOrSubline = row.sku.takeIf { it.isNotBlank() }?.let { "SKU: $it" },
                thumbnailPath = row.imagePath,
                variantText = variant,
                cartonOrBatchText = row.cartonDisplay.takeIf { it.isNotBlank() },
                quantityText = "${row.quantity} PCS",
                unitPriceText = fmtCur(row.unitPriceMinor),
                lineTotalText = fmtCur(row.lineTotalMinor)
            )
        }

        val summaryRows = buildList {
            add(FinancialSummaryRow("আইটেম সাবটোটাল", "Items Subtotal (${export.currency})", fmtCur(export.poItemsSubtotalMinor)))
            if (export.supplierChinaDeliveryMinor > 0L) {
                add(FinancialSummaryRow("সাপ্লায়ার ডেলিভারি", "Supplier Local Delivery (${export.currency})", fmtCur(export.supplierChinaDeliveryMinor)))
            }
            add(FinancialSummaryRow("সর্বমোট অর্ডার মূল্য", "Grand Total (${export.currency})", fmtCur(export.poGrandTotalMinor), isEmphasizedTotal = true))
        }

        val activeCartons = export.exportedCartons.ifEmpty { export.allCartons }
        val cartonSecondaryTables = if (activeCartons.isNotEmpty()) {
            val ctnCols = listOf(
                UdreColumnSpec("ctn", "CTN #", UdreHorizontalAlignment.START, false, 56f, maxWidthPt = 76f, weight = 0.7f, canWrap = false),
                UdreColumnSpec("contents", "Packed Contents & Shipping Mark", UdreHorizontalAlignment.START, false, 180f, weight = 2.6f),
                UdreColumnSpec("qty", "Qty", UdreHorizontalAlignment.END, true, 46f, weight = 0.55f, canWrap = false),
                UdreColumnSpec("wt", "G.W. / N.W.", UdreHorizontalAlignment.END, true, 76f, weight = 0.9f, canWrap = false),
                UdreColumnSpec("cbm", "Dims / CBM", UdreHorizontalAlignment.END, true, 82f, weight = 0.95f, canWrap = false)
            )
            val ctnRows = activeCartons.map { c ->
                val contentSummary = c.lines.joinToString("; ") { "${it.productName} (${it.quantity})" }
                UdreTableRowData(
                    listOf(
                        UdreTableCellData(c.cartonNumber, if (c.isMixed) "MIXED" else "STD", isBold = true),
                        UdreTableCellData(contentSummary, c.shippingMark.replace('\n', ' ')),
                        UdreTableCellData("${c.totalQty}", isBold = true),
                        UdreTableCellData("${c.grossWeightKg.setScale(1, RoundingMode.HALF_UP)} / ${c.netWeightKg.setScale(1, RoundingMode.HALF_UP)} kg"),
                        UdreTableCellData("${c.cbm.setScale(3, RoundingMode.HALF_UP)} m³", "${c.dimensionsDisplay} cm")
                    )
                )
            } + listOf(
                UdreTableRowData(
                    listOf(
                        UdreTableCellData("TOTAL", isBold = true),
                        UdreTableCellData("${export.exportedCartonCount} Cartons", isBold = true),
                        UdreTableCellData("${export.exportedPackedQuantity}", isBold = true),
                        UdreTableCellData("${export.exportedGrossWeightKg.setScale(1, RoundingMode.HALF_UP)} / ${export.exportedNetWeightKg.setScale(1, RoundingMode.HALF_UP)} kg", isBold = true),
                        UdreTableCellData("${export.exportedCbm.setScale(3, RoundingMode.HALF_UP)} m³", isBold = true)
                    ),
                    isTotalRow = true
                )
            )
            listOf(
                OperationsTableSection(
                    id = "supplier_po_cartons",
                    titleBn = "কার্টন প্যাকিং সারাংশ",
                    titleEn = "Carton Allocation & Packing Summary",
                    columns = ctnCols,
                    rows = ctnRows
                )
            )
        } else emptyList()

        val input = PurchaseOperationsInput(
            titleBn = "সাপ্লায়ার ক্রয় আদেশ",
            titleEn = "COMMERCIAL PURCHASE ORDER",
            documentNumber = export.poNumber,
            subtitle = "Supplier Official Order (${export.currency})",
            statusText = export.status,
            statusPair = sem.creditBlue,
            party = PartyInfoData(
                "সরবরাহকারী", "Supplier",
                export.supplierName,
                contactPerson = export.supplierContactPerson.takeIf { it.isNotBlank() },
                phone = export.supplierPhone.takeIf { it.isNotBlank() },
                address = listOf(export.supplierAddress, export.supplierCountry).filter { it.isNotBlank() }.joinToString(", ").takeIf { it.isNotBlank() }
            ),
            metadata = ReportMetadataData(
                "অর্ডার ও ডেলিভারি তথ্য", "Order & Shipping Info",
                listOf(
                    MetadataRowItem("তারিখ", "Order Date", export.orderDateFormatted),
                    MetadataRowItem("মুদ্রা", "Order Currency", export.currency, isBold = true),
                    MetadataRowItem("মোট কার্টন", "Total Cartons", "${export.poTotalCartons} CTNs"),
                    MetadataRowItem("পেমেন্ট শর্ত", "Payment Terms", export.paymentTerms)
                ),
                statusText = export.status,
                statusPair = sem.creditBlue
            ),
            kpiCards = listOf(
                UdreKpiCardItem("মোট কার্টন", "Cartons", "${export.poTotalCartons} CTNs", semanticPair = sem.neutralTheme),
                UdreKpiCardItem("মোট ইউনিট", "Total Qty", "${export.poTotalQuantity} PCS", semanticPair = sem.creditBlue),
                UdreKpiCardItem("মোট ওজন", "Gross Wt", "${export.poTotalGrossWeightKg.setScale(1, RoundingMode.HALF_UP)} KG", semanticPair = sem.warningAmber),
                UdreKpiCardItem("সর্বমোট (${export.currency})", "Grand Total", fmtCur(export.poGrandTotalMinor), semanticPair = sem.positiveGreen)
            ),
            primaryItems = mappedItems,
            primaryItemsTitleBn = "অর্ডারকৃত পণ্যের তালিকা",
            primaryItemsTitleEn = "Purchase Order Line Items (${export.currency})",
            currencyCode = export.currency,
            hidePrices = false,
            secondaryTables = cartonSecondaryTables,
            summaryRows = summaryRows,
            totalHighlightCard = OutstandingBalanceData(
                titleBn = "সর্বমোট অর্ডার মূল্য",
                titleEn = "Total Purchase Order (${export.currency})",
                amountText = fmtCur(export.poGrandTotalMinor),
                subtitle = "Delivery: ${export.deliveryAddress} • CBM: ${export.poTotalCbm.setScale(3, RoundingMode.HALF_UP)} m³",
                semanticPair = sem.positiveGreen
            ),
            notes = listOfNotNull(
                "Shipping Mark: ${export.defaultShippingMark}".takeIf { export.defaultShippingMark.isNotBlank() },
                export.userNotes.takeIf { it.isNotBlank() }
            ),
            qrBarcode = UdreQrBarcodeData(barcodePayload = export.poNumber),
            generatedAtMs = generatedAtMs,
            footerLeftCaption = "ADVANCE ERP • Commercial Purchase Order"
        )
        return TemplateDPurchaseOperations.buildLayoutRequest(context, branding, input, t)
    }

    fun renderSupplierCommercialOrderToFile(
        context: Context,
        order: PurchaseOrder,
        items: List<PurchaseOrderItem>,
        productsMap: Map<String, Product>,
        supplier: Supplier?,
        businessProfile: BusinessProfile?,
        variantsMap: Map<String, ProductVariant> = emptyMap(),
        itemImagePaths: Map<String, String> = emptyMap(),
        cartons: List<ShipmentCarton> = emptyList(),
        selectedCartonNumbers: Set<String>? = null,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset
    ): UdreRenderResult = renderWithBranding(context, businessProfile, ActivePdfDesignState.currentAppearance, "Supplier_PO_${order.poNumber}") { b ->
        buildSupplierCommercialOrderRequest(context, order, items, productsMap, supplier, businessProfile, variantsMap, itemImagePaths, cartons, selectedCartonNumbers, themePreset, brandingOverride = b)
    }

    // -------------------------------------------------------------------------
    // 3. Freight Forwarder Packing List (#23) — STRICT ZERO PRICES!
    // -------------------------------------------------------------------------
    fun buildFreightForwarderPackingListRequest(
        context: Context?,
        order: PurchaseOrder,
        items: List<PurchaseOrderItem>,
        productsMap: Map<String, Product>,
        supplier: Supplier?,
        businessProfile: BusinessProfile?,
        variantsMap: Map<String, ProductVariant> = emptyMap(),
        itemImagePaths: Map<String, String> = emptyMap(),
        cartons: List<ShipmentCarton> = emptyList(),
        selectedCartonNumbers: Set<String>? = null,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val export = PoExportDataBuilder.build(order, items, productsMap, supplier, businessProfile, variantsMap, itemImagePaths, cartons, selectedCartonNumbers)
        val t = tokens(isBangla = false, themePreset = themePreset, appearance = appearance)
        val sem = t.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = context != null)

        val mappedItems = export.items.map { row ->
            val variant = listOf(row.color, row.size).filter { it.isNotBlank() }.joinToString(" / ").takeIf { it.isNotBlank() }
            ProductVariantRowInput(
                serialNo = row.index,
                productName = row.productName,
                skuOrSubline = row.sku.takeIf { it.isNotBlank() }?.let { "SKU: $it" },
                thumbnailPath = row.imagePath,
                variantText = variant,
                cartonOrBatchText = row.cartonDisplay.takeIf { it.isNotBlank() },
                quantityText = "${row.quantity} PCS"
            )
        }

        val ctnCols = listOf(
            UdreColumnSpec("ctn", "CTN #", UdreHorizontalAlignment.START, false, 56f, maxWidthPt = 76f, weight = 0.7f, canWrap = false),
            UdreColumnSpec("contents", "Packed Contents & Shipping Mark", UdreHorizontalAlignment.START, false, 180f, weight = 2.6f),
            UdreColumnSpec("qty", "Qty", UdreHorizontalAlignment.END, true, 46f, weight = 0.55f, canWrap = false),
            UdreColumnSpec("wt", "G.W. / N.W.", UdreHorizontalAlignment.END, true, 76f, weight = 0.9f, canWrap = false),
            UdreColumnSpec("cbm", "Dims / CBM", UdreHorizontalAlignment.END, true, 82f, weight = 0.95f, canWrap = false)
        )
        val activeCartons = export.exportedCartons.ifEmpty { export.allCartons }
        val ctnRows = activeCartons.map { c ->
            val contentSummary = c.lines.joinToString("; ") { "${it.productName} (${it.quantity})" }
            UdreTableRowData(
                listOf(
                    UdreTableCellData(c.cartonNumber, if (c.isMixed) "MIXED" else "STD", isBold = true),
                    UdreTableCellData(contentSummary, c.shippingMark.replace('\n', ' ')),
                    UdreTableCellData("${c.totalQty}", isBold = true),
                    UdreTableCellData("${c.grossWeightKg.setScale(1, RoundingMode.HALF_UP)} / ${c.netWeightKg.setScale(1, RoundingMode.HALF_UP)} kg"),
                    UdreTableCellData("${c.cbm.setScale(3, RoundingMode.HALF_UP)} m³", "${c.dimensionsDisplay} cm")
                )
            )
        } + if (activeCartons.isNotEmpty()) {
            listOf(
                UdreTableRowData(
                    listOf(
                        UdreTableCellData("TOTAL", isBold = true),
                        UdreTableCellData("${export.exportedCartonCount} Cartons", isBold = true),
                        UdreTableCellData("${export.exportedPackedQuantity}", isBold = true),
                        UdreTableCellData("${export.exportedGrossWeightKg.setScale(1, RoundingMode.HALF_UP)} / ${export.exportedNetWeightKg.setScale(1, RoundingMode.HALF_UP)} kg", isBold = true),
                        UdreTableCellData("${export.exportedCbm.setScale(3, RoundingMode.HALF_UP)} m³", isBold = true)
                    ),
                    isTotalRow = true
                )
            )
        } else emptyList()

        val input = PurchaseOperationsInput(
            titleBn = "প্যাকিং লিস্ট (Freight Forwarder)",
            titleEn = "FREIGHT FORWARDER PACKING LIST",
            documentNumber = "PL-${export.poNumber}",
            subtitle = "Zero-Price Logistics & Carton Manifest",
            party = PartyInfoData(
                "সরবরাহকারী / শিপার", "Shipper / Supplier",
                export.supplierName,
                contactPerson = export.supplierContactPerson.takeIf { it.isNotBlank() },
                phone = export.supplierPhone.takeIf { it.isNotBlank() },
                address = listOf(export.supplierAddress, export.supplierCountry).filter { it.isNotBlank() }.joinToString(", ").takeIf { it.isNotBlank() }
            ),
            metadata = ReportMetadataData(
                "শিপিং বিবরণ", "Logistics Metadata",
                listOf(
                    MetadataRowItem("পিও নম্বর", "PO Reference", export.poNumber, isBold = true),
                    MetadataRowItem("তারিখ", "Date", export.orderDateFormatted),
                    MetadataRowItem("মোট কার্টন", "Total Cartons", "${export.exportedCartonCount} CTNs", isBold = true),
                    MetadataRowItem("গন্তব্য", "Delivery Hub", export.deliveryAddress)
                )
            ),
            kpiCards = listOf(
                UdreKpiCardItem("কার্টন", "Cartons", "${export.exportedCartonCount} CTNs", semanticPair = sem.creditBlue),
                UdreKpiCardItem("মোট পরিমাণ", "Total Qty", "${export.exportedPackedQuantity} PCS", semanticPair = sem.positiveGreen),
                UdreKpiCardItem("গ্রস ওজন", "Gross Weight", "${export.exportedGrossWeightKg.setScale(1, RoundingMode.HALF_UP)} KG", semanticPair = sem.warningAmber),
                UdreKpiCardItem("মোট ভলিউম", "Total CBM", "${export.exportedCbm.setScale(3, RoundingMode.HALF_UP)} m³", semanticPair = sem.neutralTheme)
            ),
            primaryItems = mappedItems,
            primaryItemsTitleBn = "প্যাককৃত পণ্যের তালিকা",
            primaryItemsTitleEn = "Packed Item Summary (No Pricing)",
            hidePrices = true,
            secondaryTables = if (ctnRows.isNotEmpty()) {
                listOf(OperationsTableSection("ff_cartons", "কার্টন অনুযায়ী প্যাকিং তালিকা", "Carton-by-Carton Packing Breakdown", ctnCols, ctnRows))
            } else emptyList(),
            notes = listOfNotNull(
                "Shipping Mark: ${export.defaultShippingMark}".takeIf { export.defaultShippingMark.isNotBlank() },
                export.userNotes.takeIf { it.isNotBlank() }
            ),
            qrBarcode = UdreQrBarcodeData(barcodePayload = "PL-${export.poNumber}"),
            generatedAtMs = generatedAtMs,
            footerLeftCaption = "ADVANCE ERP • Freight Forwarder Packing List"
        )
        return TemplateDPurchaseOperations.buildLayoutRequest(context, branding, input, t)
    }

    fun renderFreightForwarderPackingListToFile(
        context: Context,
        order: PurchaseOrder,
        items: List<PurchaseOrderItem>,
        productsMap: Map<String, Product>,
        supplier: Supplier?,
        businessProfile: BusinessProfile?,
        variantsMap: Map<String, ProductVariant> = emptyMap(),
        itemImagePaths: Map<String, String> = emptyMap(),
        cartons: List<ShipmentCarton> = emptyList(),
        selectedCartonNumbers: Set<String>? = null,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset
    ): UdreRenderResult = renderWithBranding(context, businessProfile, ActivePdfDesignState.currentAppearance, "PackingList_${order.poNumber}") { b ->
        buildFreightForwarderPackingListRequest(context, order, items, productsMap, supplier, businessProfile, variantsMap, itemImagePaths, cartons, selectedCartonNumbers, themePreset, brandingOverride = b)
    }

    // -------------------------------------------------------------------------
    // 4. Shipment Packing List (#26) & CBM Report (#32)
    // -------------------------------------------------------------------------
    fun renderShipmentPackingListToFile(
        context: Context,
        shipment: ImportShipment,
        cartons: List<ShipmentCarton>,
        productsMap: Map<String, Product>,
        supplier: Supplier?,
        businessProfile: BusinessProfile?,
        isBangla: Boolean = false,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset
    ): UdreRenderResult = renderWithBranding(context, businessProfile, ActivePdfDesignState.currentAppearance, "Shipment_Packing_${shipment.shipmentNumber}") { b ->
        buildShipmentCartonReportRequest(context, shipment, cartons, productsMap, supplier, businessProfile, isBangla, isCbmFocus = false, themePreset = themePreset, brandingOverride = b)
    }

    fun renderCbmReportToFile(
        context: Context,
        shipment: ImportShipment,
        cartons: List<ShipmentCarton>,
        productsMap: Map<String, Product>,
        businessProfile: BusinessProfile?,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset
    ): UdreRenderResult = renderWithBranding(context, businessProfile, ActivePdfDesignState.currentAppearance, "CBM_Report_${shipment.shipmentNumber}") { b ->
        buildShipmentCartonReportRequest(context, shipment, cartons, productsMap, null, businessProfile, isBangla = false, isCbmFocus = true, themePreset = themePreset, brandingOverride = b)
    }

    fun buildShipmentCartonReportRequest(
        context: Context?,
        shipment: ImportShipment,
        cartons: List<ShipmentCarton>,
        productsMap: Map<String, Product>,
        supplier: Supplier?,
        businessProfile: BusinessProfile?,
        isBangla: Boolean,
        isCbmFocus: Boolean,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val t = tokens(isBangla, themePreset, appearance)
        val lang = t.effectiveLanguage
        val sem = t.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = context != null)

        val totalCbm = cartons.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.cbm.toBigDecimalOrNull() ?: BigDecimal.ZERO) }
        val totalGw = cartons.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.grossWeightKg.toBigDecimalOrNull() ?: BigDecimal.ZERO) }
        val totalNw = cartons.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.netWeightKg.toBigDecimalOrNull() ?: BigDecimal.ZERO) }
        val totalQty = cartons.sumOf { it.quantity }

        val cols = listOf(
            UdreColumnSpec("ctn", "CTN #", UdreHorizontalAlignment.START, false, 56f, weight = 0.7f, canWrap = false),
            UdreColumnSpec("prod", UdreLocalizer.text("পণ্য / SKU", "Product / SKU", lang), UdreHorizontalAlignment.START, false, 150f, weight = 2.3f),
            UdreColumnSpec("dims", UdreLocalizer.text("পরিমাপ (cm)", "Dimensions (cm)", lang), UdreHorizontalAlignment.CENTER, false, 76f, weight = 0.9f, canWrap = false),
            UdreColumnSpec("qty", UdreLocalizer.text("পরিমাণ", "Qty", lang), UdreHorizontalAlignment.END, true, 44f, weight = 0.55f, canWrap = false),
            UdreColumnSpec("gw", UdreLocalizer.text("G.W. / N.W.", "G.W. / N.W.", lang), UdreHorizontalAlignment.END, true, 72f, weight = 0.85f, canWrap = false),
            UdreColumnSpec("cbm", if (isCbmFocus) "CBM (Share)" else "CBM", UdreHorizontalAlignment.END, true, 72f, weight = 0.85f, canWrap = false)
        )
        val rows = cartons.map { c ->
            val p = productsMap[c.productId]
            val cbmVal = c.cbm.toBigDecimalOrNull() ?: BigDecimal.ZERO
            val shareStr = if (isCbmFocus && totalCbm > BigDecimal.ZERO) {
                val pct = cbmVal.multiply(BigDecimal(100)).divide(totalCbm, 1, RoundingMode.HALF_UP)
                "${cbmVal.setScale(3, RoundingMode.HALF_UP)} ($pct%)"
            } else "${cbmVal.setScale(3, RoundingMode.HALF_UP)} m³"
            UdreTableRowData(
                listOf(
                    UdreTableCellData(c.cartonNumber, if (c.isMixedCarton) "MIXED" else null, isBold = true),
                    UdreTableCellData(p?.nameEn ?: c.productId, p?.baseSku),
                    UdreTableCellData("${c.lengthCm}×${c.widthCm}×${c.heightCm}"),
                    UdreTableCellData("${c.quantity}", isBold = true),
                    UdreTableCellData("${c.grossWeightKg} / ${c.netWeightKg} kg"),
                    UdreTableCellData(shareStr, isBold = isCbmFocus)
                )
            )
        } + UdreTableRowData(
            listOf(
                UdreTableCellData("TOTAL", isBold = true),
                UdreTableCellData("${cartons.size} Cartons", isBold = true),
                UdreTableCellData("—"),
                UdreTableCellData("$totalQty", isBold = true),
                UdreTableCellData("${totalGw.setScale(1, RoundingMode.HALF_UP)} / ${totalNw.setScale(1, RoundingMode.HALF_UP)} kg", isBold = true),
                UdreTableCellData("${totalCbm.setScale(3, RoundingMode.HALF_UP)} m³", isBold = true)
            ),
            isTotalRow = true
        )

        val input = PurchaseOperationsInput(
            titleBn = if (isCbmFocus) "CBM ভলিউম ও ওজন রিপোর্ট" else "শিপমেন্ট প্যাকিং লিস্ট",
            titleEn = if (isCbmFocus) "CBM VOLUME & WEIGHT REPORT" else "SHIPMENT PACKING LIST",
            documentNumber = shipment.shipmentNumber,
            subtitle = "${shipment.origin} → ${shipment.destination}",
            statusText = shipment.status,
            statusPair = sem.creditBlue,
            party = supplier?.let { PartyInfoData("সরবরাহকারী", "Supplier", it.companyName, it.supplierCode, phone = it.phone, address = it.address) },
            metadata = ReportMetadataData(
                "শিপমেন্ট তথ্য", "Shipment Details",
                listOf(
                    MetadataRowItem("মাধ্যম", "Method", shipment.shippingMethod, isBold = true),
                    MetadataRowItem("ট্র্যাকিং", "Tracking / Line", listOfNotNull(shipment.shippingLine, shipment.trackingReference).joinToString(" • ").ifBlank { "—" }),
                    MetadataRowItem("শিপিং তারিখ", "Shipped Date", UdreFormatters.formatDate(shipment.shippingDate, lang)),
                    MetadataRowItem("ETA", "Est. Arrival", UdreFormatters.formatDate(shipment.estimatedArrivalDate, lang))
                )
            ),
            kpiCards = listOf(
                UdreKpiCardItem("কার্টন", "Cartons", "${cartons.size}", semanticPair = sem.creditBlue),
                UdreKpiCardItem("মোট ইউনিট", "Total Qty", "$totalQty PCS", semanticPair = sem.positiveGreen),
                UdreKpiCardItem("মোট গ্রস ওজন", "Gross Wt", "${totalGw.setScale(1, RoundingMode.HALF_UP)} KG", semanticPair = sem.warningAmber),
                UdreKpiCardItem("মোট CBM", "Total Volume", "${totalCbm.setScale(3, RoundingMode.HALF_UP)} m³", semanticPair = sem.neutralTheme)
            ),
            secondaryTables = listOf(
                OperationsTableSection("shp_cartons", "কার্টন বিবরণী", "Carton Manifest & Dimensions", cols, rows)
            ),
            qrBarcode = UdreQrBarcodeData(barcodePayload = shipment.shipmentNumber),
            generatedAtMs = generatedAtMs
        )
        return TemplateDPurchaseOperations.buildLayoutRequest(context, branding, input, t)
    }

    // -------------------------------------------------------------------------
    // 5. Landed Cost Report (#27)
    // -------------------------------------------------------------------------
    fun buildLandedCostReportRequest(
        context: Context?,
        shipment: ImportShipment,
        snapshots: List<LandedCostSnapshot>,
        costItems: List<ImportCostItem>,
        businessProfile: BusinessProfile?,
        isBangla: Boolean = false,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val t = tokens(isBangla, themePreset, appearance)
        val lang = t.effectiveLanguage
        val sem = t.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = context != null)
        val fmtBdt = { m: Long -> UdreFormatters.formatMoneyMinor(m, "BDT", lang) }

        val totalPurchase = snapshots.sumOf { it.totalPurchaseCostBdtMinor }
        val totalAlloc = snapshots.sumOf { it.totalAllocatedCostsBdtMinor }
        val totalLanded = snapshots.sumOf { it.totalLandedCostBdtMinor }

        val snapCols = listOf(
            UdreColumnSpec("prod", UdreLocalizer.text("পণ্য / SKU", "Product / SKU", lang), UdreHorizontalAlignment.START, false, 145f, weight = 2.3f),
            UdreColumnSpec("qty", UdreLocalizer.text("পরিমাণ", "Qty", lang), UdreHorizontalAlignment.END, true, 44f, weight = 0.55f, canWrap = false),
            UdreColumnSpec("fob", UdreLocalizer.text("ক্রয় মূল্য", "Purchase BDT", lang), UdreHorizontalAlignment.END, true, 76f, weight = 0.9f, canWrap = false),
            UdreColumnSpec("alloc", UdreLocalizer.text("বরাদ্দ খরচ", "Allocated", lang), UdreHorizontalAlignment.END, true, 72f, weight = 0.85f, canWrap = false),
            UdreColumnSpec("tot", UdreLocalizer.text("মোট ল্যান্ডেড", "Total Landed", lang), UdreHorizontalAlignment.END, true, 82f, weight = 0.95f, canWrap = false),
            UdreColumnSpec("unit", UdreLocalizer.text("একক দর", "Unit Cost", lang), UdreHorizontalAlignment.END, true, 68f, weight = 0.8f, canWrap = false)
        )
        val snapRows = snapshots.map { s ->
            val name = UdreLocalizer.text(s.productNameBn.ifBlank { s.productNameEn }, s.productNameEn.ifBlank { s.productNameBn }, lang)
            UdreTableRowData(
                listOf(
                    UdreTableCellData(name, s.sku, isBold = true),
                    UdreTableCellData("${s.totalReceivedQuantity}"),
                    UdreTableCellData(fmtBdt(s.totalPurchaseCostBdtMinor)),
                    UdreTableCellData(fmtBdt(s.totalAllocatedCostsBdtMinor), textColorArgb = sem.warningAmber.foreground),
                    UdreTableCellData(fmtBdt(s.totalLandedCostBdtMinor), isBold = true),
                    UdreTableCellData(fmtBdt(s.unitLandedCostBdtMinor), textColorArgb = sem.positiveGreen.foreground, isBold = true)
                )
            )
        } + UdreTableRowData(
            listOf(
                UdreTableCellData(UdreLocalizer.text("মোট ল্যান্ডেড কস্ট", "Total Landed Cost", lang), isBold = true),
                UdreTableCellData("${snapshots.sumOf { it.totalReceivedQuantity }}", isBold = true),
                UdreTableCellData(fmtBdt(totalPurchase), isBold = true),
                UdreTableCellData(fmtBdt(totalAlloc), isBold = true),
                UdreTableCellData(fmtBdt(totalLanded), isBold = true),
                UdreTableCellData("—")
            ),
            isTotalRow = true
        )

        val costCols = listOf(
            UdreColumnSpec("cat", UdreLocalizer.text("খরচের খাত", "Cost Category", lang), UdreHorizontalAlignment.START, false, 120f, weight = 1.5f),
            UdreColumnSpec("desc", UdreLocalizer.text("বিবরণ", "Description", lang), UdreHorizontalAlignment.START, false, 150f, weight = 2.0f),
            UdreColumnSpec("method", UdreLocalizer.text("বণ্টন পদ্ধতি", "Allocation", lang), UdreHorizontalAlignment.START, false, 78f, weight = 0.9f),
            UdreColumnSpec("bdt", UdreLocalizer.text("পরিমাণ (BDT)", "Amount (BDT)", lang), UdreHorizontalAlignment.END, true, 88f, weight = 1.0f, canWrap = false)
        )
        val costRows = costItems.map { ci ->
            UdreTableRowData(
                listOf(
                    UdreTableCellData(ci.costCategory, isBold = true),
                    UdreTableCellData(ci.description, "${ci.currency} @ ${ci.exchangeRateToBdt}"),
                    UdreTableCellData(ci.allocationMethod),
                    UdreTableCellData(fmtBdt(ci.bdtAmountMinor), isBold = true)
                )
            )
        }

        val tables = buildList {
            add(OperationsTableSection("lc_snapshots", "পণ্য ভিত্তিক ল্যান্ডেড কস্ট", "Product Landed Cost Allocation", snapCols, snapRows))
            if (costRows.isNotEmpty()) {
                add(OperationsTableSection("lc_items", "আমদানি খরচের বিবরণ", "Import Cost Components", costCols, costRows))
            }
        }

        val input = PurchaseOperationsInput(
            titleBn = "ল্যান্ডেড কস্ট প্রতিবেদন",
            titleEn = "LANDED COST ALLOCATION REPORT",
            documentNumber = "LC-${shipment.shipmentNumber}",
            subtitle = "${shipment.origin} → ${shipment.destination}",
            statusText = shipment.status,
            statusPair = sem.positiveGreen,
            party = null,
            metadata = ReportMetadataData(
                "শিপমেন্ট ও কস্ট তথ্য", "Shipment Metadata",
                listOf(
                    MetadataRowItem("শিপমেন্ট", "Shipment #", shipment.shipmentNumber, isBold = true),
                    MetadataRowItem("শিপিং মাধ্যম", "Method", shipment.shippingMethod),
                    MetadataRowItem("খরচ খাত", "Expense Lines", "${costItems.size}")
                )
            ),
            kpiCards = listOf(
                UdreKpiCardItem("ক্রয় মূল্য", "Purchase FOB", fmtBdt(totalPurchase), semanticPair = sem.creditBlue),
                UdreKpiCardItem("মোট আমদানি খরচ", "Allocated Costs", fmtBdt(totalAlloc), semanticPair = sem.warningAmber),
                UdreKpiCardItem("মোট ল্যান্ডেড কস্ট", "Total Landed", fmtBdt(totalLanded), semanticPair = sem.positiveGreen)
            ),
            secondaryTables = tables,
            totalHighlightCard = OutstandingBalanceData(
                titleBn = "সর্বমোট ল্যান্ডেড কস্ট (BDT)",
                titleEn = "Total Final Landed Cost (BDT)",
                amountText = fmtBdt(totalLanded),
                subtitle = "Purchase: ${fmtBdt(totalPurchase)} + Allocated Import Costs: ${fmtBdt(totalAlloc)}",
                semanticPair = sem.positiveGreen
            ),
            generatedAtMs = generatedAtMs
        )
        return TemplateDPurchaseOperations.buildLayoutRequest(context, branding, input, t)
    }

    fun renderLandedCostReportToFile(
        context: Context,
        shipment: ImportShipment,
        snapshots: List<LandedCostSnapshot>,
        costItems: List<ImportCostItem>,
        businessProfile: BusinessProfile?,
        isBangla: Boolean = false,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset
    ): UdreRenderResult = renderWithBranding(context, businessProfile, ActivePdfDesignState.currentAppearance, "LandedCost_${shipment.shipmentNumber}") { b ->
        buildLandedCostReportRequest(context, shipment, snapshots, costItems, businessProfile, isBangla, themePreset, brandingOverride = b)
    }

    // -------------------------------------------------------------------------
    // 6. Warehouse Receiving (#28) & Damage/Loss (#30)
    // -------------------------------------------------------------------------
    fun renderWarehouseReceivingToFile(
        context: Context,
        receipt: WarehouseReceipt,
        items: List<WarehouseReceiptItem>,
        productsMap: Map<String, Product>,
        businessProfile: BusinessProfile?,
        isBangla: Boolean = false,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset
    ): UdreRenderResult = renderWithBranding(context, businessProfile, ActivePdfDesignState.currentAppearance, "Receiving_${receipt.receiptNumber}") { b ->
        buildReceivingOrDamageRequest(context, receipt, null, items, productsMap, businessProfile, isBangla, isDamageClaim = false, themePreset = themePreset, brandingOverride = b)
    }

    fun renderDamageLossToFile(
        context: Context,
        receipt: WarehouseReceipt,
        shipment: ImportShipment,
        items: List<WarehouseReceiptItem>,
        productsMap: Map<String, Product>,
        businessProfile: BusinessProfile?,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset
    ): UdreRenderResult = renderWithBranding(context, businessProfile, ActivePdfDesignState.currentAppearance, "DamageLoss_${receipt.receiptNumber}") { b ->
        buildReceivingOrDamageRequest(context, receipt, shipment, items, productsMap, businessProfile, isBangla = false, isDamageClaim = true, themePreset = themePreset, brandingOverride = b)
    }

    fun buildReceivingOrDamageRequest(
        context: Context?,
        receipt: WarehouseReceipt,
        shipment: ImportShipment?,
        items: List<WarehouseReceiptItem>,
        productsMap: Map<String, Product>,
        businessProfile: BusinessProfile?,
        isBangla: Boolean,
        isDamageClaim: Boolean,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val t = tokens(isBangla, themePreset, appearance)
        val lang = t.effectiveLanguage
        val sem = t.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = context != null)
        val fmtBdt = { m: Long -> UdreFormatters.formatMoneyMinor(m, "BDT", lang) }

        val targetItems = if (isDamageClaim) items.filter { it.damagedQuantity > 0 || it.missingQuantity > 0 }.ifEmpty { items } else items
        val totalDamaged = targetItems.sumOf { it.damagedQuantity }
        val totalMissing = targetItems.sumOf { it.missingQuantity }
        val totalLossBdt = targetItems.sumOf { (it.damagedQuantity + it.missingQuantity).toLong() * it.unitLandedCostMinor }

        val cols = if (isDamageClaim) {
            listOf(
                UdreColumnSpec("prod", "Product / SKU", UdreHorizontalAlignment.START, false, 155f, weight = 2.4f),
                UdreColumnSpec("dmg", "Damaged", UdreHorizontalAlignment.END, true, 52f, weight = 0.65f, canWrap = false),
                UdreColumnSpec("miss", "Missing", UdreHorizontalAlignment.END, true, 52f, weight = 0.65f, canWrap = false),
                UdreColumnSpec("unit", "Unit Cost", UdreHorizontalAlignment.END, true, 76f, weight = 0.9f, canWrap = false),
                UdreColumnSpec("loss", "Claim Value", UdreHorizontalAlignment.END, true, 88f, weight = 1.0f, canWrap = false)
            )
        } else {
            listOf(
                UdreColumnSpec("prod", UdreLocalizer.text("পণ্য / SKU", "Product / SKU", lang), UdreHorizontalAlignment.START, false, 155f, weight = 2.4f),
                UdreColumnSpec("exp", UdreLocalizer.text("প্রত্যাশিত", "Expected", lang), UdreHorizontalAlignment.END, true, 52f, weight = 0.65f, canWrap = false),
                UdreColumnSpec("rec", UdreLocalizer.text("প্রাপ্ত", "Received", lang), UdreHorizontalAlignment.END, true, 52f, weight = 0.65f, canWrap = false),
                UdreColumnSpec("good", UdreLocalizer.text("ভালো", "Good", lang), UdreHorizontalAlignment.END, true, 48f, weight = 0.6f, canWrap = false),
                UdreColumnSpec("dmg", UdreLocalizer.text("ক্ষতি/ঘাটতি", "Dmg/Miss", lang), UdreHorizontalAlignment.END, true, 62f, weight = 0.75f, canWrap = false)
            )
        }

        val rows = targetItems.map { item ->
            val p = productsMap[item.productId]
            val name = p?.nameEn ?: item.productId
            if (isDamageClaim) {
                val loss = (item.damagedQuantity + item.missingQuantity).toLong() * item.unitLandedCostMinor
                UdreTableRowData(
                    listOf(
                        UdreTableCellData(name, item.conditionNotes ?: p?.baseSku, isBold = true),
                        UdreTableCellData("${item.damagedQuantity}", textColorArgb = if (item.damagedQuantity > 0) sem.dangerRed.foreground else null),
                        UdreTableCellData("${item.missingQuantity}", textColorArgb = if (item.missingQuantity > 0) sem.warningAmber.foreground else null),
                        UdreTableCellData(fmtBdt(item.unitLandedCostMinor)),
                        UdreTableCellData(fmtBdt(loss), textColorArgb = sem.dangerRed.foreground, isBold = true)
                    )
                )
            } else {
                UdreTableRowData(
                    listOf(
                        UdreTableCellData(name, item.conditionNotes ?: p?.baseSku, isBold = true),
                        UdreTableCellData("${item.expectedQuantity}"),
                        UdreTableCellData("${item.receivedQuantity}", isBold = true),
                        UdreTableCellData("${item.goodQuantity}", textColorArgb = sem.positiveGreen.foreground),
                        UdreTableCellData("${item.damagedQuantity}/${item.missingQuantity}", textColorArgb = if (item.damagedQuantity + item.missingQuantity > 0) sem.dangerRed.foreground else null)
                    )
                )
            }
        }

        val input = PurchaseOperationsInput(
            titleBn = if (isDamageClaim) "ক্ষয়ক্ষতি ও ঘাটতি দাবি প্রতিবেদন" else "গুদাম রিসিভিং ও QC প্রতিবেদন",
            titleEn = if (isDamageClaim) "DAMAGE & LOSS CLAIM REPORT" else "WAREHOUSE RECEIVING & QC REPORT",
            documentNumber = receipt.receiptNumber,
            subtitle = shipment?.let { "Shipment: ${it.shipmentNumber}" },
            party = null,
            metadata = ReportMetadataData(
                "রিসিভিং তথ্য", "Receipt Metadata",
                listOf(
                    MetadataRowItem("রিসিভ তারিখ", "Receipt Date", UdreFormatters.formatDate(receipt.receiptDate, lang)),
                    MetadataRowItem("শিপমেন্ট", "Shipment", shipment?.shipmentNumber ?: receipt.shipmentId),
                    MetadataRowItem("গুদাম", "Warehouse", receipt.warehouseId)
                )
            ),
            kpiCards = if (isDamageClaim) {
                listOf(
                    UdreKpiCardItem("ক্ষতিগ্রস্ত", "Damaged", "$totalDamaged PCS", semanticPair = sem.dangerRed),
                    UdreKpiCardItem("ঘাটতি", "Missing", "$totalMissing PCS", semanticPair = sem.warningAmber),
                    UdreKpiCardItem("মোট ক্ষতির মূল্য", "Estimated Claim", fmtBdt(totalLossBdt), semanticPair = sem.dangerRed)
                )
            } else {
                listOf(
                    UdreKpiCardItem("প্রত্যাশিত", "Expected", "${items.sumOf { it.expectedQuantity }}", semanticPair = sem.neutralTheme),
                    UdreKpiCardItem("প্রাপ্ত", "Received", "${items.sumOf { it.receivedQuantity }}", semanticPair = sem.creditBlue),
                    UdreKpiCardItem("ভালো স্টক", "Good QC", "${items.sumOf { it.goodQuantity }}", semanticPair = sem.positiveGreen),
                    UdreKpiCardItem("ক্ষতি / ঘাটতি", "Dmg / Miss", "$totalDamaged / $totalMissing", semanticPair = if (totalDamaged + totalMissing > 0) sem.dangerRed else sem.positiveGreen)
                )
            },
            secondaryTables = listOf(OperationsTableSection("wr_items", if (isDamageClaim) "ক্ষতিগ্রস্ত ও ঘাটতি পণ্যের তালিকা" else "রিসিভকৃত পণ্যের QC বিবরণ", if (isDamageClaim) "Damaged & Missing Items" else "Warehouse QC Verification", cols, rows)),
            totalHighlightCard = if (isDamageClaim) {
                OutstandingBalanceData("মোট ক্ষতিপূরণ দাবি (BDT)", "Total Claimable Loss (BDT)", fmtBdt(totalLossBdt), "Damaged: $totalDamaged • Missing: $totalMissing", semanticPair = sem.dangerRed)
            } else null,
            generatedAtMs = generatedAtMs
        )
        return TemplateDPurchaseOperations.buildLayoutRequest(context, branding, input, t)
    }

    // -------------------------------------------------------------------------
    // 7. Cost Variance Report (#29)
    // -------------------------------------------------------------------------
    fun buildCostVarianceRequest(
        context: Context?,
        shipment: ImportShipment,
        costVarianceBdtMinor: Long,
        oldTotalExpenseBdtMinor: Long,
        newTotalExpenseBdtMinor: Long,
        reason: String,
        businessProfile: BusinessProfile?,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val t = tokens(isBangla = false, themePreset = themePreset, appearance = appearance)
        val lang = t.effectiveLanguage
        val sem = t.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = context != null)
        val fmtBdt = { m: Long -> UdreFormatters.formatMoneyMinor(m, "BDT", lang) }
        val varPair = if (costVarianceBdtMinor > 0L) sem.dangerRed else sem.positiveGreen

        val cols = listOf(
            UdreColumnSpec("metric", "Cost Reconciliation Metric", UdreHorizontalAlignment.START, false, 240f, weight = 2.6f),
            UdreColumnSpec("val", "Amount (BDT)", UdreHorizontalAlignment.END, true, 120f, weight = 1.2f, canWrap = false)
        )
        val rows = listOf(
            UdreTableRowData(listOf(UdreTableCellData("Previous / Estimated Total Expense"), UdreTableCellData(fmtBdt(oldTotalExpenseBdtMinor)))),
            UdreTableRowData(listOf(UdreTableCellData("Revised / Actual Final Expense", isBold = true), UdreTableCellData(fmtBdt(newTotalExpenseBdtMinor), isBold = true))),
            UdreTableRowData(listOf(UdreTableCellData("Net Cost Variance (Δ)", isBold = true), UdreTableCellData(fmtBdt(costVarianceBdtMinor), textColorArgb = varPair.foreground, isBold = true)), isTotalRow = true)
        )

        val input = PurchaseOperationsInput(
            titleBn = "আমদানি খরচ পার্থক্য প্রতিবেদন",
            titleEn = "IMPORT COST VARIANCE REPORT",
            documentNumber = "VAR-${shipment.shipmentNumber}",
            subtitle = "${shipment.origin} → ${shipment.destination}",
            party = null,
            metadata = ReportMetadataData(
                "ভ্যারিয়েন্স তথ্য", "Variance Metadata",
                listOf(
                    MetadataRowItem("শিপমেন্ট", "Shipment #", shipment.shipmentNumber, isBold = true),
                    MetadataRowItem("তারিখ", "Report Date", UdreFormatters.formatDate(generatedAtMs, lang)),
                    MetadataRowItem("কারণ", "Adjustment Reason", reason.ifBlank { "Actual invoice reconciliation" })
                )
            ),
            kpiCards = listOf(
                UdreKpiCardItem("পূর্ববর্তী খরচ", "Estimated", fmtBdt(oldTotalExpenseBdtMinor), semanticPair = sem.neutralTheme),
                UdreKpiCardItem("চূড়ান্ত খরচ", "Actual Final", fmtBdt(newTotalExpenseBdtMinor), semanticPair = sem.creditBlue),
                UdreKpiCardItem("খরচের পার্থক্য", "Net Variance", fmtBdt(costVarianceBdtMinor), semanticPair = varPair)
            ),
            secondaryTables = listOf(OperationsTableSection("cv_table", "খরচ সমন্বয় তুলনা", "Estimated vs Actual Expense Breakdown", cols, rows)),
            totalHighlightCard = OutstandingBalanceData("নিট কস্ট ভ্যারিয়েন্স", "Net Cost Variance (BDT)", fmtBdt(costVarianceBdtMinor), "Reason: $reason", semanticPair = varPair),
            notes = listOfNotNull(reason.takeIf { it.isNotBlank() }),
            generatedAtMs = generatedAtMs
        )
        return TemplateDPurchaseOperations.buildLayoutRequest(context, branding, input, t)
    }

    fun renderCostVarianceToFile(
        context: Context,
        shipment: ImportShipment,
        costVarianceBdtMinor: Long,
        oldTotalExpenseBdtMinor: Long,
        newTotalExpenseBdtMinor: Long,
        reason: String,
        businessProfile: BusinessProfile?,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset
    ): UdreRenderResult = renderWithBranding(context, businessProfile, ActivePdfDesignState.currentAppearance, "CostVariance_${shipment.shipmentNumber}") { b ->
        buildCostVarianceRequest(context, shipment, costVarianceBdtMinor, oldTotalExpenseBdtMinor, newTotalExpenseBdtMinor, reason, businessProfile, themePreset, brandingOverride = b)
    }

    // -------------------------------------------------------------------------
    // 8. FIFO Inventory Cost Layer Report (#31)
    // -------------------------------------------------------------------------
    fun buildInventoryCostLayerRequest(
        context: Context?,
        layers: List<InventoryCostLayer>,
        productsMap: Map<String, Product>,
        businessProfile: BusinessProfile?,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val t = tokens(isBangla = false, themePreset = themePreset, appearance = appearance)
        val lang = t.effectiveLanguage
        val sem = t.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = context != null)
        val fmtBdt = { m: Long -> UdreFormatters.formatMoneyMinor(m, "BDT", lang) }

        val totalRemQty = layers.sumOf { it.remainingQuantity }
        val totalRemVal = layers.sumOf { it.remainingQuantity.toLong() * it.unitLandedCostBdtMinor }

        val cols = listOf(
            UdreColumnSpec("prod", "Product / SKU", UdreHorizontalAlignment.START, false, 140f, weight = 2.2f),
            UdreColumnSpec("ref", "Receipt / Shp", UdreHorizontalAlignment.START, false, 88f, weight = 1.0f),
            UdreColumnSpec("qty", "Rem / Init", UdreHorizontalAlignment.END, true, 56f, weight = 0.7f, canWrap = false),
            UdreColumnSpec("unit", "Unit Landed", UdreHorizontalAlignment.END, true, 76f, weight = 0.9f, canWrap = false),
            UdreColumnSpec("val", "Layer Value", UdreHorizontalAlignment.END, true, 86f, weight = 1.0f, canWrap = false)
        )
        val rows = layers.map { l ->
            val p = productsMap[l.productId]
            val layerVal = l.remainingQuantity.toLong() * l.unitLandedCostBdtMinor
            UdreTableRowData(
                listOf(
                    UdreTableCellData(p?.nameEn ?: l.productId, p?.baseSku, isBold = true),
                    UdreTableCellData(l.receiptNumber, l.shipmentNumber),
                    UdreTableCellData("${l.remainingQuantity} / ${l.initialQuantity}"),
                    UdreTableCellData(fmtBdt(l.unitLandedCostBdtMinor)),
                    UdreTableCellData(fmtBdt(layerVal), isBold = true)
                )
            )
        } + UdreTableRowData(
            listOf(
                UdreTableCellData("TOTAL ACTIVE FIFO LAYERS", isBold = true),
                UdreTableCellData("${layers.size} layers", isBold = true),
                UdreTableCellData("$totalRemQty", isBold = true),
                UdreTableCellData("—"),
                UdreTableCellData(fmtBdt(totalRemVal), isBold = true)
            ),
            isTotalRow = true
        )

        val input = PurchaseOperationsInput(
            titleBn = "FIFO কস্ট লেয়ার মূল্যায়ন",
            titleEn = "FIFO COST LAYER VALUATION",
            documentNumber = "ICL-${generatedAtMs % 10000}",
            party = null,
            metadata = ReportMetadataData(
                "অডিট বিবরণ", "Layer Valuation Info",
                listOf(
                    MetadataRowItem("তারিখ", "As of Date", UdreFormatters.formatDate(generatedAtMs, lang)),
                    MetadataRowItem("মোট লেয়ার", "Active Layers", "${layers.size}", isBold = true)
                )
            ),
            kpiCards = listOf(
                UdreKpiCardItem("সক্রিয় লেয়ার", "FIFO Layers", "${layers.size}", semanticPair = sem.neutralTheme),
                UdreKpiCardItem("অবশিষ্ট ইউনিট", "Remaining Qty", "$totalRemQty PCS", semanticPair = sem.creditBlue),
                UdreKpiCardItem("মোট FIFO মূল্য", "Total Layer Value", fmtBdt(totalRemVal), semanticPair = sem.positiveGreen)
            ),
            secondaryTables = listOf(OperationsTableSection("fifo_layers", "বিস্তারিত FIFO লেয়ার", "FIFO Cost Layer Ledger", cols, rows)),
            totalHighlightCard = OutstandingBalanceData("মোট FIFO মজুদ মূল্য", "Total FIFO Remaining Valuation", fmtBdt(totalRemVal), "${layers.size} layers • $totalRemQty units remaining", semanticPair = sem.positiveGreen),
            generatedAtMs = generatedAtMs
        )
        return TemplateDPurchaseOperations.buildLayoutRequest(context, branding, input, t)
    }

    fun renderInventoryCostLayerToFile(
        context: Context,
        layers: List<InventoryCostLayer>,
        productsMap: Map<String, Product>,
        businessProfile: BusinessProfile?,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset
    ): UdreRenderResult = renderWithBranding(context, businessProfile, ActivePdfDesignState.currentAppearance, "FIFO_Cost_Layers_${System.currentTimeMillis()}") { b ->
        buildInventoryCostLayerRequest(context, layers, productsMap, businessProfile, themePreset, brandingOverride = b)
    }
}
