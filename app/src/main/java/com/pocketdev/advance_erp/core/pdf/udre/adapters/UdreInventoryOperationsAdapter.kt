package com.pocketdev.advance_erp.core.pdf.udre.adapters

import android.content.Context
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.UdreBrandingResolver
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.components.MetadataRowItem
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.ReportMetadataData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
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
import com.pocketdev.advance_erp.data.dao.InventoryReconciliationItemWithDetails
import com.pocketdev.advance_erp.data.dao.StockMovementWithDetails
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.data.entity.InventoryReconciliation
import com.pocketdev.advance_erp.domain.repository.InventoryValuationBreakdown
import java.io.File

/**
 * Phase 7 UDRE Adapter for `InventoryPdfGenerator` (`#33` Valuation, `#34` Movement Ledger, `#35` Reconciliation).
 * Renders onto **Template D** (`TemplateDPurchaseOperations`) with unlimited multi-page pagination
 * (eliminating legacy `.take()` drops and 1.6 MB raw-bitmap PDF bloat).
 */
object UdreInventoryOperationsAdapter {

    fun buildValuationRequest(
        context: Context?,
        profile: BusinessProfile?,
        breakdown: InventoryValuationBreakdown,
        language: AppLanguage,
        currency: CurrencyCode,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = appearance,
            appLanguage = language,
            family = UdreDocumentFamily.OPERATIONS_D,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, profile, appearance, loadBitmaps = context != null)
        val fmtMoney = { minor: Long -> UdreFormatters.formatMoneyMinor(minor, currency.code, lang) }
        val fmtNum = { n: Int -> UdreFormatters.formatNumber(n.toLong(), lang) }

        val kpis = listOf(
            UdreKpiCardItem("বিক্রয়যোগ্য মজুদ", "Sellable Stock", fmtMoney(breakdown.sellableValuationMinor), "${fmtNum(breakdown.sellableQuantity)} units", sem.positiveGreen),
            UdreKpiCardItem("ক্ষতিগ্রস্ত মজুদ", "Damaged Stock", fmtMoney(breakdown.damagedValuationMinor), "${fmtNum(breakdown.damagedQuantity)} units", sem.dangerRed),
            UdreKpiCardItem("ট্রানজিটে মজুদ", "In-Transit Stock", fmtMoney(breakdown.inTransitValuationMinor), "${fmtNum(breakdown.inTransitQuantity)} units", sem.warningAmber),
            UdreKpiCardItem("মোট মজুদ মূল্য", "Total Valuation", fmtMoney(breakdown.totalValuationMinor), "${breakdown.warehouseBreakdown.size} warehouses", sem.creditBlue)
        )

        val whCols = listOf(
            UdreColumnSpec("wh", UdreLocalizer.text("গুদাম", "Warehouse", lang), UdreHorizontalAlignment.START, false, 160f, weight = 2.4f),
            UdreColumnSpec("phys", UdreLocalizer.text("মোট স্টক", "Physical Qty", lang), UdreHorizontalAlignment.END, true, 66f, weight = 0.85f, canWrap = false),
            UdreColumnSpec("sell", UdreLocalizer.text("বিক্রয়যোগ্য", "Sellable", lang), UdreHorizontalAlignment.END, true, 66f, weight = 0.85f, canWrap = false),
            UdreColumnSpec("dmg", UdreLocalizer.text("ক্ষতিগ্রস্ত", "Damaged", lang), UdreHorizontalAlignment.END, true, 62f, weight = 0.75f, canWrap = false),
            UdreColumnSpec("val", UdreLocalizer.text("মজুদ মূল্য", "Valuation", lang), UdreHorizontalAlignment.END, true, 96f, weight = 1.1f, canWrap = false)
        )
        val whRows = breakdown.warehouseBreakdown.map { wh ->
            UdreTableRowData(
                listOf(
                    UdreTableCellData(wh.warehouseName, isBold = true),
                    UdreTableCellData(fmtNum(wh.physicalQuantity)),
                    UdreTableCellData(fmtNum(wh.sellableQuantity), textColorArgb = sem.positiveGreen.foreground),
                    UdreTableCellData(fmtNum(wh.damagedQuantity), textColorArgb = if (wh.damagedQuantity > 0) sem.dangerRed.foreground else null),
                    UdreTableCellData(fmtMoney(wh.valuationMinor), isBold = true)
                )
            )
        } + UdreTableRowData(
            listOf(
                UdreTableCellData(UdreLocalizer.text("সর্বমোট (Total)", "Grand Total", lang), isBold = true),
                UdreTableCellData(fmtNum(breakdown.warehouseBreakdown.sumOf { it.physicalQuantity }), isBold = true),
                UdreTableCellData(fmtNum(breakdown.sellableQuantity), isBold = true),
                UdreTableCellData(fmtNum(breakdown.damagedQuantity), isBold = true),
                UdreTableCellData(fmtMoney(breakdown.totalValuationMinor), isBold = true)
            ),
            isTotalRow = true
        )

        val input = PurchaseOperationsInput(
            titleBn = "মজুদ মূল্যায়ন প্রতিবেদন",
            titleEn = "INVENTORY VALUATION REPORT",
            documentNumber = "VAL-${generatedAtMs % 1000000}",
            subtitle = "FIFO / Weighted Audit Valuation",
            party = null,
            metadata = ReportMetadataData(
                "প্রতিবেদন তথ্য", "Report Metadata",
                listOf(
                    MetadataRowItem("তারিখ", "As of Date", UdreFormatters.formatDateTime(generatedAtMs, lang)),
                    MetadataRowItem("মুদ্রা", "Currency", currency.code, isBold = true),
                    MetadataRowItem("গুদাম সংখ্যা", "Warehouses", fmtNum(breakdown.warehouseBreakdown.size))
                )
            ),
            kpiCards = kpis,
            secondaryTables = listOf(
                OperationsTableSection(
                    id = "inv_valuation_wh_table",
                    titleBn = "গুদাম ভিত্তিক মজুদ মূল্যায়ন",
                    titleEn = "Warehouse-Wise Inventory Valuation",
                    columns = whCols,
                    rows = whRows
                )
            ),
            totalHighlightCard = OutstandingBalanceData(
                titleBn = "সর্বমোট ইনভেন্টরি মূল্যায়ন",
                titleEn = "Total Inventory Valuation",
                amountText = fmtMoney(breakdown.totalValuationMinor),
                subtitle = "Sellable: ${fmtNum(breakdown.sellableQuantity)} • Damaged: ${fmtNum(breakdown.damagedQuantity)} • In-Transit: ${fmtNum(breakdown.inTransitQuantity)}",
                semanticPair = sem.creditBlue
            ),
            generatedAtMs = generatedAtMs,
            footerLeftCaption = "ADVANCE ERP • GAAP Compliant Inventory Engine"
        )
        return TemplateDPurchaseOperations.buildLayoutRequest(context, branding, input, tokens)
    }

    fun renderValuationToFile(
        context: Context,
        profile: BusinessProfile?,
        breakdown: InventoryValuationBreakdown,
        language: AppLanguage,
        currency: CurrencyCode,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance
    ): UdreRenderResult {
        val branding = UdreBrandingResolver.resolve(context, profile, appearance, loadBitmaps = true)
        return try {
            val req = buildValuationRequest(context, profile, breakdown, language, currency, themePreset, appearance, branding)
            val dir = File(context.cacheDir, "inventory_reports").apply { mkdirs() }
            UdrePdfRenderEngine.renderToFile(context, req, File(dir, "Inventory_Valuation_${System.currentTimeMillis()}.pdf"))
        } finally {
            branding.recycleBitmaps()
        }
    }

    fun buildMovementLedgerRequest(
        context: Context?,
        profile: BusinessProfile?,
        movements: List<StockMovementWithDetails>,
        language: AppLanguage,
        currency: CurrencyCode,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = appearance,
            appLanguage = language,
            family = UdreDocumentFamily.OPERATIONS_D,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, profile, appearance, loadBitmaps = context != null)
        val fmtMoney = { minor: Long -> UdreFormatters.formatMoneyMinor(minor, currency.code, lang) }
        val fmtNum = { n: Int -> UdreFormatters.formatNumber(n.toLong(), lang) }

        val totalIn = movements.filter { it.quantity > 0 }.sumOf { it.quantity }
        val totalOut = movements.filter { it.quantity < 0 }.sumOf { -it.quantity }

        val kpis = listOf(
            UdreKpiCardItem("মোট মুভমেন্ট", "Entries", fmtNum(movements.size), semanticPair = sem.neutralTheme),
            UdreKpiCardItem("মোট ইন (+)", "Stock In", "+${fmtNum(totalIn)}", semanticPair = sem.positiveGreen),
            UdreKpiCardItem("মোট আউট (-)", "Stock Out", "-${fmtNum(totalOut)}", semanticPair = sem.dangerRed),
            UdreKpiCardItem("নিট পরিবর্তন", "Net Change", fmtNum(totalIn - totalOut), semanticPair = sem.creditBlue)
        )

        val cols = listOf(
            UdreColumnSpec("no", UdreLocalizer.text("নম্বর", "Ref #", lang), UdreHorizontalAlignment.START, false, 64f, maxWidthPt = 86f, weight = 0.85f),
            UdreColumnSpec("prod", UdreLocalizer.text("পণ্য / গুদাম", "Product / Warehouse", lang), UdreHorizontalAlignment.START, false, 145f, weight = 2.4f),
            UdreColumnSpec("type", UdreLocalizer.text("ধরন", "Type", lang), UdreHorizontalAlignment.CENTER, false, 62f, maxWidthPt = 84f, weight = 0.8f),
            UdreColumnSpec("qty", UdreLocalizer.text("পরিমাণ", "Qty", lang), UdreHorizontalAlignment.END, true, 46f, maxWidthPt = 64f, weight = 0.6f, canWrap = false),
            UdreColumnSpec("bal", UdreLocalizer.text("ব্যালেন্স", "Bal", lang), UdreHorizontalAlignment.END, true, 46f, maxWidthPt = 64f, weight = 0.6f, canWrap = false),
            UdreColumnSpec("cost", UdreLocalizer.text("খরচ প্রভাব", "Cost Impact", lang), UdreHorizontalAlignment.END, true, 76f, maxWidthPt = 98f, weight = 0.95f, canWrap = false)
        )

        // Zero `.take()` truncation — ALL movement rows rendered across unlimited pages!
        val rows = movements.map { m ->
            val name = UdreLocalizer.text(m.productNameBn.ifBlank { m.productNameEn }, m.productNameEn.ifBlank { m.productNameBn }, lang)
            val sub = listOfNotNull(m.variantSku ?: m.baseSku, m.warehouseName).joinToString(" • ")
            val isIn = m.quantity >= 0
            UdreTableRowData(
                listOf(
                    UdreTableCellData(m.movementNumber, m.referenceType),
                    UdreTableCellData(name, sub),
                    UdreTableCellData(m.movementType, badgePair = if (isIn) sem.positiveGreen else sem.warningAmber),
                    UdreTableCellData(if (isIn) "+${fmtNum(m.quantity)}" else fmtNum(m.quantity), textColorArgb = if (isIn) sem.positiveGreen.foreground else sem.dangerRed.foreground, isBold = true),
                    UdreTableCellData(fmtNum(m.balanceAfterMovement), isBold = true),
                    UdreTableCellData(fmtMoney(m.totalCostImpactMinor))
                )
            )
        }

        val input = PurchaseOperationsInput(
            titleBn = "স্টক মুভমেন্ট লেজার",
            titleEn = "STOCK MOVEMENT LEDGER",
            documentNumber = "MOV-${generatedAtMs % 1000000}",
            party = null,
            metadata = ReportMetadataData(
                "লেজার বিবরণ", "Ledger Metadata",
                listOf(
                    MetadataRowItem("তারিখ", "Generated", UdreFormatters.formatDateTime(generatedAtMs, lang)),
                    MetadataRowItem("মোট এন্ট্রি", "Total Movements", fmtNum(movements.size), isBold = true)
                )
            ),
            kpiCards = kpis,
            secondaryTables = listOf(
                OperationsTableSection(
                    id = "inv_movement_table",
                    titleBn = "বিস্তারিত স্টক মুভমেন্ট (${movements.size}টি)",
                    titleEn = "Detailed Stock Movements (${movements.size} Entries)",
                    columns = cols,
                    rows = rows
                )
            ),
            generatedAtMs = generatedAtMs,
            footerLeftCaption = "ADVANCE ERP • Stock Movement Audit"
        )
        return TemplateDPurchaseOperations.buildLayoutRequest(context, branding, input, tokens)
    }

    fun renderMovementLedgerToFile(
        context: Context,
        profile: BusinessProfile?,
        movements: List<StockMovementWithDetails>,
        language: AppLanguage,
        currency: CurrencyCode,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance
    ): UdreRenderResult {
        val branding = UdreBrandingResolver.resolve(context, profile, appearance, loadBitmaps = true)
        return try {
            val req = buildMovementLedgerRequest(context, profile, movements, language, currency, themePreset, appearance, branding)
            val dir = File(context.cacheDir, "inventory_reports").apply { mkdirs() }
            UdrePdfRenderEngine.renderToFile(context, req, File(dir, "Stock_Movements_${System.currentTimeMillis()}.pdf"))
        } finally {
            branding.recycleBitmaps()
        }
    }

    fun buildReconciliationRequest(
        context: Context?,
        profile: BusinessProfile?,
        reconciliation: InventoryReconciliation,
        items: List<InventoryReconciliationItemWithDetails>,
        language: AppLanguage,
        currency: CurrencyCode,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = appearance,
            appLanguage = language,
            family = UdreDocumentFamily.OPERATIONS_D,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, profile, appearance, loadBitmaps = context != null)
        val fmtMoney = { minor: Long -> UdreFormatters.formatMoneyMinor(minor, currency.code, lang) }
        val fmtNum = { n: Int -> UdreFormatters.formatNumber(n.toLong(), lang) }

        val isMatched = reconciliation.status.equals("MATCHED", ignoreCase = true)
        val statusPair = if (isMatched) sem.positiveGreen else sem.dangerRed

        val kpis = listOf(
            UdreKpiCardItem("ব্যালেন্স স্টক", "Stock Bal", fmtNum(reconciliation.totalStockBalanceQty), semanticPair = sem.creditBlue),
            UdreKpiCardItem("FIFO স্টক", "FIFO Qty", fmtNum(reconciliation.totalFifoRemainingQty), semanticPair = sem.neutralTheme),
            UdreKpiCardItem("FIFO মূল্য", "FIFO Value", fmtMoney(reconciliation.totalFifoValuationMinor), semanticPair = sem.positiveGreen),
            UdreKpiCardItem("পার্থক্য (Δ)", "Variance", fmtMoney(reconciliation.valuationDiscrepancyMinor), "Qty Δ: ${reconciliation.quantityDiscrepancy}", statusPair)
        )

        val cols = listOf(
            UdreColumnSpec("prod", UdreLocalizer.text("পণ্য / গুদাম", "Product / Warehouse", lang), UdreHorizontalAlignment.START, false, 150f, weight = 2.4f),
            UdreColumnSpec("bal", UdreLocalizer.text("স্টক", "Stock", lang), UdreHorizontalAlignment.END, true, 48f, weight = 0.65f, canWrap = false),
            UdreColumnSpec("mov", UdreLocalizer.text("মুভমেন্ট", "Mov Net", lang), UdreHorizontalAlignment.END, true, 50f, weight = 0.65f, canWrap = false),
            UdreColumnSpec("fifo", UdreLocalizer.text("FIFO", "FIFO", lang), UdreHorizontalAlignment.END, true, 48f, weight = 0.65f, canWrap = false),
            UdreColumnSpec("val", UdreLocalizer.text("FIFO মূল্য", "FIFO Value", lang), UdreHorizontalAlignment.END, true, 82f, weight = 1.0f, canWrap = false),
            UdreColumnSpec("st", UdreLocalizer.text("অবস্থা", "Audit", lang), UdreHorizontalAlignment.CENTER, false, 56f, weight = 0.7f, canWrap = false)
        )

        val rows = items.map { item ->
            val name = UdreLocalizer.text(item.productNameBn.ifBlank { item.productNameEn }, item.productNameEn.ifBlank { item.productNameBn }, lang)
            val sub = listOfNotNull(item.variantSku ?: item.baseSku, item.warehouseName).joinToString(" • ")
            UdreTableRowData(
                listOf(
                    UdreTableCellData(name, sub),
                    UdreTableCellData(fmtNum(item.stockBalanceQty)),
                    UdreTableCellData(fmtNum(item.movementNetQty)),
                    UdreTableCellData(fmtNum(item.fifoRemainingQty)),
                    UdreTableCellData(fmtMoney(item.fifoValuationMinor), isBold = true),
                    UdreTableCellData(
                        if (item.qtyMismatch) UdreLocalizer.text("অমিল", "MISMATCH", lang) else UdreLocalizer.text("সঠিক", "OK", lang),
                        badgePair = if (item.qtyMismatch) sem.dangerRed else sem.positiveGreen
                    )
                )
            )
        }

        val input = PurchaseOperationsInput(
            titleBn = "স্টক রিকনসিলিয়েশন অডিট",
            titleEn = "STOCK RECONCILIATION AUDIT",
            documentNumber = reconciliation.reconciliationNumber,
            statusText = reconciliation.status,
            statusPair = statusPair,
            party = null,
            metadata = ReportMetadataData(
                "অডিট তথ্য", "Reconciliation Audit Info",
                listOf(
                    MetadataRowItem("অডিট তারিখ", "Audit Date", UdreFormatters.formatDateTime(reconciliation.createdAt, lang)),
                    MetadataRowItem("অডিটর", "Reconciled By", reconciliation.reconciledBy),
                    MetadataRowItem("অ্যাকাউন্ট ১২১০ জের", "GL Acc 1210", fmtMoney(reconciliation.account1210BalanceMinor), isBold = true)
                ),
                statusText = reconciliation.status,
                statusPair = statusPair
            ),
            kpiCards = kpis,
            secondaryTables = listOf(
                OperationsTableSection(
                    id = "inv_recon_table",
                    titleBn = "আইটেম ভিত্তিক রিকনসিলিয়েশন (${items.size}টি)",
                    titleEn = "Item-Level Reconciliation (${items.size} Items)",
                    columns = cols,
                    rows = rows
                )
            ),
            totalHighlightCard = OutstandingBalanceData(
                titleBn = "রিকনসিলিয়েশন চূড়ান্ত ফলাফল",
                titleEn = "Reconciliation Verdict",
                amountText = if (isMatched) UdreLocalizer.text("সমন্বিত ✓", "MATCHED ✓", lang) else fmtMoney(reconciliation.valuationDiscrepancyMinor),
                subtitle = "FIFO: ${fmtMoney(reconciliation.totalFifoValuationMinor)} vs GL 1210: ${fmtMoney(reconciliation.account1210BalanceMinor)} • Qty Δ: ${reconciliation.quantityDiscrepancy}",
                semanticPair = statusPair
            ),
            notes = listOfNotNull(reconciliation.notes?.takeIf { it.isNotBlank() }),
            generatedAtMs = generatedAtMs,
            footerLeftCaption = "ADVANCE ERP • Inventory Audit Engine"
        )
        return TemplateDPurchaseOperations.buildLayoutRequest(context, branding, input, tokens)
    }

    fun renderReconciliationToFile(
        context: Context,
        profile: BusinessProfile?,
        reconciliation: InventoryReconciliation,
        items: List<InventoryReconciliationItemWithDetails>,
        language: AppLanguage,
        currency: CurrencyCode,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance
    ): UdreRenderResult {
        val branding = UdreBrandingResolver.resolve(context, profile, appearance, loadBitmaps = true)
        return try {
            val req = buildReconciliationRequest(context, profile, reconciliation, items, language, currency, themePreset, appearance, branding)
            val dir = File(context.cacheDir, "inventory_reports").apply { mkdirs() }
            val safeName = UdreFormatters.sanitizePdfFileName(
                "Reconciliation_${reconciliation.reconciliationNumber}",
                "Reconciliation"
            )
            UdrePdfRenderEngine.renderToFile(context, req, File(dir, safeName))
        } finally {
            branding.recycleBitmaps()
        }
    }
}
