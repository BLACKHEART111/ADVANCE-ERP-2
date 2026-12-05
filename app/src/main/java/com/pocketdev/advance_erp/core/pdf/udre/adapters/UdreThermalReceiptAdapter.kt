package com.pocketdev.advance_erp.core.pdf.udre.adapters

import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreFontWeight
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreTypography
import com.pocketdev.advance_erp.core.pdf.udre.components.DynamicDataTable
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreAtomicBlockNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreLayoutNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableCellData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableRowData
import com.pocketdev.advance_erp.core.util.BarcodeGenerator
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.data.entity.SalesInvoice
import com.pocketdev.advance_erp.data.entity.SalesInvoiceItem
import java.io.File

/**
 * Phase 6 UDRE Adapter for `InvoicePdfGenerator.generateThermalReceiptPdf` (`#41`, 80mm & 58mm ESC/POS rolls).
 *
 * Key improvements over legacy `InvoicePdfGenerator`:
 * - Uses Phase 3 **Two-Pass Dynamic Continuous Roll Height** (`THERMAL_80MM` 226pt / `THERMAL_58MM` 164pt):
 *   exact paper height computed dynamically for 1 to 100+ items (zero bottom clipping, zero wasted paper).
 * - Eliminates legacy 20-character item name truncation — long Bangla/English item names wrap cleanly!
 * - Preserves `subtotalMinor`, `discountMinor`, `taxMinor` (when > 0), `totalAmountMinor`, `cashTenderedMinor`,
 *   `changeReturnedMinor`, and crisp Code128 invoice barcode.
 * - Resolves `ActivePdfDesignState` internally so `InvoicePdfGenerator.kt` remains decoupled from `ThemePreset`
 *   (preserving `ThemeMigrationPhase4Test` strict invariant).
 */
object UdreThermalReceiptAdapter {

    fun buildLayoutRequest(
        context: Context?,
        invoice: SalesInvoice,
        items: List<SalesInvoiceItem>,
        businessProfile: BusinessProfile?,
        cashTenderedMinor: Long = invoice.paidAmountMinor,
        changeReturnedMinor: Long = 0L,
        isBangla: Boolean = false,
        is80mm: Boolean = true,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance
    ): UdreDocumentLayoutRequest {
        val profile = if (is80mm) UdrePageProfile.THERMAL_80MM else UdrePageProfile.THERMAL_58MM
        val tokens = UdreDesignSystem.resolve(
            preset = ActivePdfDesignState.currentPreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = appearance,
            appLanguage = if (isBangla) AppLanguage.BANGLA else AppLanguage.ENGLISH,
            family = UdreDocumentFamily.THERMAL_RECEIPT,
            pageProfile = profile
        )
        val lang = tokens.effectiveLanguage
        val fmtMoney = { minor: Long -> UdreFormatters.formatMoneyMinor(minor, "BDT", lang) }

        val companyName = businessProfile?.companyName?.trim()?.takeIf { it.isNotEmpty() } ?: "ADVANCE ERP"
        val address = businessProfile?.address?.trim().orEmpty()
        val phone = businessProfile?.phone?.trim().orEmpty()
        val bin = businessProfile?.taxNumber?.trim().orEmpty()

        val headerLinesCount = 1 +
            (if (address.isNotBlank()) 1 else 0) +
            (if (phone.isNotBlank() || bin.isNotBlank()) 1 else 0)
        val page1HeaderH = 18f + headerLinesCount * 10.5f

        val metaNode = UdreAtomicBlockNode(
            id = "thermal_meta",
            heightPt = 44f,
            isPage1TopMetaBlock = true
        ) { canvas, rect, t ->
            val ctx = context ?: return@UdreAtomicBlockNode
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            drawThermalDashedLine(canvas, rect.left, rect.right, rect.top + 1f, paint, t)

            val titleP = UdreTypography.textPaint(ctx, t.typography.tableHeaderPt, t.theme.textPrimary, UdreFontWeight.BOLD)
            val metaP = UdreTypography.textPaint(ctx, t.typography.metaLabelPt, t.theme.textPrimary, UdreFontWeight.REGULAR, tabularNumbers = true)
            val title = UdreLocalizer.text("নগদ বিক্রয় রসিদ", "RETAIL SALES RECEIPT", lang)
            UdreTypography.drawFittedSingleLine(canvas, title, rect.centerX(), rect.top + 12f, rect.width(), titleP, Paint.Align.CENTER, t.typography.minReadableFloorPt)

            val invLine = "${UdreLocalizer.text("বিল", "Inv", lang)}: ${invoice.invoiceNumber}"
            val dateLine = UdreFormatters.formatDateTime(invoice.invoiceDate, lang)
            UdreTypography.drawFittedSingleLine(canvas, invLine, rect.left, rect.top + 23f, rect.width() * 0.56f, metaP, Paint.Align.LEFT, t.typography.minReadableFloorPt)
            UdreTypography.drawFittedSingleLine(canvas, dateLine, rect.right, rect.top + 23f, rect.width() * 0.44f, metaP, Paint.Align.RIGHT, t.typography.minReadableFloorPt)

            val custLine = "${UdreLocalizer.text("গ্রাহক", "Cust", lang)}: ${invoice.customerName}"
            UdreTypography.drawFittedSingleLine(canvas, custLine, rect.left, rect.top + 34f, rect.width(), metaP, Paint.Align.LEFT, t.typography.minReadableFloorPt)
            drawThermalDashedLine(canvas, rect.left, rect.right, rect.bottom - 1f, paint, t)
        }

        // Dynamic wrapped items table — ZERO 20-char truncation!
        val itemCols = listOf(
            UdreColumnSpec(
                id = "item",
                title = UdreLocalizer.text("পণ্য", "Item", lang),
                alignment = UdreHorizontalAlignment.START,
                isNumeric = false,
                minWidthPt = if (is80mm) 128f else 90f,
                weight = 2.6f,
                canWrap = true
            ),
            UdreColumnSpec(
                id = "total",
                title = UdreLocalizer.text("মোট", "Total", lang),
                alignment = UdreHorizontalAlignment.END,
                isNumeric = true,
                minWidthPt = if (is80mm) 62f else 50f,
                weight = 1.0f,
                canWrap = false
            )
        )
        val itemRows = items.map { item ->
            val name = UdreLocalizer.text(
                item.productNameBn.ifBlank { item.productNameEn },
                item.productNameEn.ifBlank { item.productNameBn },
                lang
            )
            val qtyRate = "${UdreFormatters.formatNumber(item.quantity.toLong(), lang)} x ${fmtMoney(item.unitPriceMinor)}" +
                if (item.discountMinor > 0L) " (-${fmtMoney(item.discountMinor)})" else ""
            UdreTableRowData(
                cells = listOf(
                    UdreTableCellData(primaryText = name, secondaryText = qtyRate, isBold = false),
                    UdreTableCellData(primaryText = fmtMoney(item.lineTotalMinor), isBold = true)
                )
            )
        }
        val itemsTable = DynamicDataTable.buildNode(
            id = "thermal_items_table",
            columns = itemCols,
            rows = itemRows,
            tokens = tokens
        )

        // Totals rows
        val totalLines = buildList {
            add(Triple(UdreLocalizer.text("সাবটোটাল", "Subtotal", lang), fmtMoney(invoice.subtotalMinor), false))
            if (invoice.discountMinor > 0L) {
                add(Triple(UdreLocalizer.text("ছাড়", "Discount", lang), "-${fmtMoney(invoice.discountMinor)}", false))
            }
            if (invoice.taxMinor > 0L) {
                add(Triple(UdreLocalizer.text("ভ্যাট / চার্জ", "Tax / Charges", lang), fmtMoney(invoice.taxMinor), false))
            }
            add(Triple(UdreLocalizer.text("সর্বমোট", "NET TOTAL", lang), fmtMoney(invoice.totalAmountMinor), true))
            add(Triple(UdreLocalizer.text("পরিশোধিত", "Cash Paid", lang), fmtMoney(cashTenderedMinor), false))
            if (changeReturnedMinor > 0L) {
                add(Triple(UdreLocalizer.text("ফেরত", "Change Due", lang), fmtMoney(changeReturnedMinor), false))
            }
            if (invoice.dueAmountMinor > 0L) {
                add(Triple(UdreLocalizer.text("বকেয়া", "Due", lang), fmtMoney(invoice.dueAmountMinor), true))
            }
        }
        val totalsNode = UdreAtomicBlockNode(
            id = "thermal_totals",
            heightPt = 10f + totalLines.size * 12f
        ) { canvas, rect, t ->
            val ctx = context ?: return@UdreAtomicBlockNode
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            drawThermalDashedLine(canvas, rect.left, rect.right, rect.top + 1f, paint, t)
            var y = rect.top + 13f
            totalLines.forEach { (label, amount, isBold) ->
                val lp = UdreTypography.textPaint(
                    ctx,
                    if (isBold) t.typography.summaryTotalPt else t.typography.metaValuePt,
                    t.theme.textPrimary,
                    if (isBold) UdreFontWeight.BOLD else UdreFontWeight.REGULAR,
                    tabularNumbers = true
                )
                UdreTypography.drawFittedSingleLine(canvas, label, rect.left, y, rect.width() * 0.52f, lp, Paint.Align.LEFT, t.typography.minReadableFloorPt)
                UdreTypography.drawFittedSingleLine(canvas, amount, rect.right, y, rect.width() * 0.48f, lp, Paint.Align.RIGHT, t.typography.minReadableFloorPt)
                y += 12f
            }
        }

        val barcodeNode = UdreAtomicBlockNode(
            id = "thermal_barcode",
            heightPt = 44f
        ) { canvas, rect, t ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            drawThermalDashedLine(canvas, rect.left, rect.right, rect.top + 1f, paint, t)
            val bmp = runCatching {
                BarcodeGenerator.generateBarcodeBitmap(
                    content = invoice.invoiceNumber,
                    width = (rect.width().toInt() * 2).coerceAtLeast(180),
                    height = 72,
                    includeText = true
                )
            }.getOrNull()
            if (bmp != null) {
                try {
                    val dest = RectF(rect.left + 4f, rect.top + 6f, rect.right - 4f, rect.bottom - 2f)
                    canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), dest, paint)
                } finally {
                    if (!bmp.isRecycled) bmp.recycle()
                }
            }
        }

        val nodes = listOf<UdreLayoutNode>(metaNode, itemsTable, totalsNode, barcodeNode)

        return UdreDocumentLayoutRequest(
            tokens = tokens,
            page1HeaderHeightPt = page1HeaderH,
            drawPage1Header = { canvas, rect, t ->
                val ctx = context ?: return@UdreDocumentLayoutRequest
                val nameP = UdreTypography.textPaint(ctx, t.typography.companyNamePt, t.theme.textPrimary, UdreFontWeight.BOLD)
                val subP = UdreTypography.textPaint(ctx, t.typography.metaLabelPt, t.theme.textSecondary, UdreFontWeight.REGULAR)
                val maxW = (rect.width() - t.spacing.pageMarginHorizontalPt * 2f).coerceAtLeast(100f)
                var y = rect.top + 12f
                UdreTypography.drawFittedSingleLine(canvas, companyName, rect.centerX(), y, maxW, nameP, Paint.Align.CENTER, t.typography.minReadableFloorPt)
                y += 11f
                if (address.isNotBlank()) {
                    UdreTypography.drawFittedSingleLine(canvas, address, rect.centerX(), y, maxW, subP, Paint.Align.CENTER, t.typography.minReadableFloorPt)
                    y += 10f
                }
                val contact = listOfNotNull(
                    phone.takeIf { it.isNotBlank() }?.let { "Tel: $it" },
                    bin.takeIf { it.isNotBlank() }?.let { "BIN: $it" }
                ).joinToString(" • ")
                if (contact.isNotBlank()) {
                    UdreTypography.drawFittedSingleLine(canvas, contact, rect.centerX(), y, maxW, subP, Paint.Align.CENTER, t.typography.minReadableFloorPt)
                }
            },
            continuationHeaderHeightPt = 0f,
            drawFooter = { canvas, rect, t, _, _ ->
                val ctx = context ?: return@UdreDocumentLayoutRequest
                val fp = UdreTypography.textPaint(ctx, t.typography.footerPt, t.theme.textSecondary, UdreFontWeight.MEDIUM)
                val thanks = UdreLocalizer.text("ধন্যবাদ, আবার আসবেন!", "Thank you for shopping with us!", lang)
                UdreTypography.drawFittedSingleLine(canvas, thanks, rect.centerX(), rect.centerY() + 2.5f, rect.width() - 12f, fp, Paint.Align.CENTER, t.typography.minReadableFloorPt)
            },
            nodes = nodes
        )
    }

    fun renderToFile(
        context: Context,
        invoice: SalesInvoice,
        items: List<SalesInvoiceItem>,
        businessProfile: BusinessProfile?,
        cashTenderedMinor: Long = invoice.paidAmountMinor,
        changeReturnedMinor: Long = 0L,
        isBangla: Boolean = false,
        is80mm: Boolean = true,
        outputFile: File? = null
    ): UdreRenderResult {
        val request = buildLayoutRequest(
            context = context,
            invoice = invoice,
            items = items,
            businessProfile = businessProfile,
            cashTenderedMinor = cashTenderedMinor,
            changeReturnedMinor = changeReturnedMinor,
            isBangla = isBangla,
            is80mm = is80mm
        )
        val target = outputFile ?: run {
            val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
            val safeName = UdreFormatters.sanitizePdfFileName("Receipt_${invoice.invoiceNumber}", "Receipt")
            File(dir, safeName)
        }
        return UdrePdfRenderEngine.renderToFile(context, request, target)
    }

    private fun drawThermalDashedLine(
        canvas: android.graphics.Canvas,
        left: Float,
        right: Float,
        y: Float,
        paint: Paint,
        tokens: UdreMasterTokens
    ) {
        paint.color = tokens.theme.dividerColor
        paint.strokeWidth = 0.7f
        var x = left
        while (x < right) {
            val end = (x + 3.5f).coerceAtMost(right)
            canvas.drawLine(x, y, end, y, paint)
            x += 6f
        }
    }
}
