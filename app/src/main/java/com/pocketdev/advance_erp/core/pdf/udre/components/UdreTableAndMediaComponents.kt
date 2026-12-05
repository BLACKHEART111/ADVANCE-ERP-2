package com.pocketdev.advance_erp.core.pdf.udre.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.pocketdev.advance_erp.core.pdf.udre.UdreFontWeight
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdreSemanticPair
import com.pocketdev.advance_erp.core.pdf.udre.UdreTypography
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreAtomicBlockNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableBlockNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableCellData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableRowData
import java.io.File

/**
 * Component #11: ProductThumbnailComponent
 * Memory-safe downsampled square product photo loader and rounded-frame Canvas renderer.
 */
object ProductThumbnailComponent {

    fun drawThumbnail(
        canvas: Canvas,
        imagePath: String?,
        destRect: RectF,
        tokens: UdreMasterTokens
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val radius = tokens.radiusAndStroke.thumbnailRadiusPt
        val bmp = loadDownsampledSquare(imagePath, targetPx = 112)
        if (bmp != null) {
            try {
                canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), destRect, paint)
            } finally {
                if (!bmp.isRecycled) bmp.recycle()
            }
        } else {
            paint.style = Paint.Style.FILL
            paint.color = tokens.theme.cardAltBackground
            canvas.drawRoundRect(destRect, radius, radius, paint)
            paint.color = tokens.theme.textMuted
            paint.textSize = 7f
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("—", destRect.centerX(), destRect.centerY() + 2.5f, paint)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = tokens.radiusAndStroke.hairlineStrokePt
        paint.color = tokens.theme.cardBorder
        canvas.drawRoundRect(destRect, radius, radius, paint)
    }

    private fun loadDownsampledSquare(pathOrUri: String?, targetPx: Int): Bitmap? {
        if (pathOrUri.isNullOrBlank()) return null
        val file = File(pathOrUri.removePrefix("file://").trim())
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) return null
            var sample = 1
            while ((w / (sample * 2)) >= targetPx && (h / (sample * 2)) >= targetPx) {
                sample *= 2
            }
            val decoded = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return null
            val side = minOf(decoded.width, decoded.height).coerceAtLeast(1)
            val left = (decoded.width - side) / 2
            val top = (decoded.height - side) / 2
            val square = Bitmap.createBitmap(decoded, left, top, side, side)
            if (square != decoded) decoded.recycle()
            val scaled = if (side > targetPx) Bitmap.createScaledBitmap(square, targetPx, targetPx, true) else square
            if (scaled != square) square.recycle()
            scaled
        } catch (_: Throwable) {
            null
        }
    }
}

/**
 * Component #8: DynamicDataTable
 * Universal theme-aware data table builder delegating pagination & column distribution to Phase 3.
 */
object DynamicDataTable {

    fun buildNode(
        id: String,
        columns: List<UdreColumnSpec>,
        rows: List<UdreTableRowData>,
        tokens: UdreMasterTokens,
        sectionTitleBn: String? = null,
        sectionTitleEn: String? = null,
        emptyMessageBn: String = "কোনো তথ্য পাওয়া যায়নি।",
        emptyMessageEn: String = "No records found."
    ): UdreTableBlockNode {
        val lang = tokens.effectiveLanguage
        val title = if (!sectionTitleBn.isNullOrBlank() || !sectionTitleEn.isNullOrBlank()) {
            UdreLocalizer.text(sectionTitleBn.orEmpty(), sectionTitleEn.orEmpty(), lang)
        } else null
        return UdreTableBlockNode(
            id = id,
            sectionTitle = title,
            columns = columns,
            rows = rows,
            repeatHeaderOnContinuation = tokens.tableStyle.repeatHeaderOnContinuationPages,
            emptyMessage = UdreLocalizer.text(emptyMessageBn, emptyMessageEn, lang)
        )
    }
}

/**
 * Component #9: TransactionLedgerTable
 * Specialized ledger/statement table preserving Debit, Credit, Running Balance, FX subline,
 * and distinct `CANCELLED` / `REVERSED` styling.
 */
data class LedgerTableRowInput(
    val dateText: String,
    val referenceText: String,
    val particularsText: String,
    val fxOrNoteSubline: String? = null,
    val statusText: String? = null,
    val statusPair: UdreSemanticPair? = null,
    val debitText: String = "",
    val creditText: String = "",
    val balanceText: String = "",
    val isCancelledOrReversed: Boolean = false,
    val isTotalRow: Boolean = false
)

object TransactionLedgerTable {

    fun buildNode(
        id: String,
        rows: List<LedgerTableRowInput>,
        tokens: UdreMasterTokens,
        sectionTitleBn: String? = null,
        sectionTitleEn: String? = null,
        includeStatusColumn: Boolean = true
    ): UdreTableBlockNode {
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic

        val columns = buildList {
            add(UdreColumnSpec("date", UdreLocalizer.text("তারিখ", "Date", lang), UdreHorizontalAlignment.START, false, 48f, maxWidthPt = 64f, weight = 0.65f, canWrap = false))
            add(UdreColumnSpec("ref", UdreLocalizer.text("রেফারেন্স", "Ref #", lang), UdreHorizontalAlignment.START, false, 58f, maxWidthPt = 82f, weight = 0.8f))
            add(UdreColumnSpec("desc", UdreLocalizer.text("বিবরণ / পার্টি", "Particulars", lang), UdreHorizontalAlignment.START, false, 115f, weight = 2.6f))
            if (includeStatusColumn) {
                add(UdreColumnSpec("status", UdreLocalizer.text("অবস্থা", "Status", lang), UdreHorizontalAlignment.CENTER, false, 46f, maxWidthPt = 66f, weight = 0.6f, canWrap = false))
            }
            add(UdreColumnSpec("debit", UdreLocalizer.text("ডেবিট", "Debit", lang), UdreHorizontalAlignment.END, true, 62f, maxWidthPt = 90f, weight = 0.9f, canWrap = false))
            add(UdreColumnSpec("credit", UdreLocalizer.text("ক্রেডিট", "Credit", lang), UdreHorizontalAlignment.END, true, 62f, maxWidthPt = 90f, weight = 0.9f, canWrap = false))
            add(UdreColumnSpec("balance", UdreLocalizer.text("ব্যালেন্স", "Balance", lang), UdreHorizontalAlignment.END, true, 68f, maxWidthPt = 96f, weight = 1.0f, canWrap = false))
        }

        val mappedRows = rows.map { r ->
            val cells = buildList {
                add(UdreTableCellData(r.dateText, isBold = r.isTotalRow))
                add(UdreTableCellData(r.referenceText, isBold = r.isTotalRow))
                add(UdreTableCellData(r.particularsText, r.fxOrNoteSubline, isBold = r.isTotalRow))
                if (includeStatusColumn) {
                    add(UdreTableCellData(r.statusText.orEmpty(), badgePair = r.statusPair))
                }
                add(UdreTableCellData(r.debitText, textColorArgb = if (!r.isTotalRow && r.debitText.isNotBlank()) sem.positiveGreen.foreground else null, isBold = r.isTotalRow))
                add(UdreTableCellData(r.creditText, textColorArgb = if (!r.isTotalRow && r.creditText.isNotBlank()) sem.dangerRed.foreground else null, isBold = r.isTotalRow))
                add(UdreTableCellData(r.balanceText, isBold = true))
            }
            UdreTableRowData(
                cells = cells,
                isTotalRow = r.isTotalRow,
                isCancelledOrReversed = r.isCancelledOrReversed
            )
        }

        return DynamicDataTable.buildNode(
            id = id,
            columns = columns,
            rows = mappedRows,
            tokens = tokens,
            sectionTitleBn = sectionTitleBn,
            sectionTitleEn = sectionTitleEn,
            emptyMessageBn = "নির্বাচিত সময়কালে কোনো লেনদেন পাওয়া যায়নি।",
            emptyMessageEn = "No transactions found for the selected period."
        )
    }
}

/**
 * Component #10: ProductVariantTable
 * Specialized commercial & procurement item table supporting SKU, Variant (Color/Size), Carton/Batch,
 * optional [ProductThumbnailComponent] (respecting `appearance.showProductThumbnails`), Qty, Unit Price, Discount, and Line Total.
 */
data class ProductVariantRowInput(
    val serialNo: Int,
    val productName: String,
    val skuOrSubline: String? = null,
    val thumbnailPath: String? = null,
    val variantText: String? = null,
    val cartonOrBatchText: String? = null,
    val quantityText: String,
    val unitPriceText: String? = null,
    val discountText: String? = null,
    val lineTotalText: String? = null
)

object ProductVariantTable {

    fun buildNode(
        id: String,
        items: List<ProductVariantRowInput>,
        tokens: UdreMasterTokens,
        sectionTitleBn: String? = "পণ্যের বিবরণ",
        sectionTitleEn: String? = "Item Details",
        currencyCode: String = "BDT",
        hidePrices: Boolean = false
    ): UdreTableBlockNode {
        val lang = tokens.effectiveLanguage
        val showThumbs = tokens.appearance.showProductThumbnails && items.any { !it.thumbnailPath.isNullOrBlank() }
        val showVariant = items.any { !it.variantText.isNullOrBlank() }
        val showCarton = items.any { !it.cartonOrBatchText.isNullOrBlank() }
        val showDiscount = !hidePrices && items.any { !it.discountText.isNullOrBlank() }

        val columns = buildList {
            add(UdreColumnSpec("sl", "#", UdreHorizontalAlignment.CENTER, false, 20f, maxWidthPt = 26f, weight = 0.22f, canWrap = false))
            if (showThumbs) {
                add(UdreColumnSpec("photo", UdreLocalizer.text("ছবি", "Img", lang), UdreHorizontalAlignment.CENTER, false, 38f, maxWidthPt = 44f, weight = 0.38f, canWrap = false))
            }
            add(UdreColumnSpec("product", UdreLocalizer.text("পণ্য / SKU", "Product / SKU", lang), UdreHorizontalAlignment.START, false, 110f, weight = 2.5f))
            if (showVariant) {
                add(UdreColumnSpec("variant", UdreLocalizer.text("ভ্যারিয়েন্ট", "Variant", lang), UdreHorizontalAlignment.START, false, 64f, maxWidthPt = 92f, weight = 0.92f))
            }
            if (showCarton) {
                add(UdreColumnSpec("ctn", UdreLocalizer.text("কার্টন", "CTN", lang), UdreHorizontalAlignment.START, false, 52f, maxWidthPt = 76f, weight = 0.72f))
            }
            add(UdreColumnSpec("qty", UdreLocalizer.text("পরিমাণ", "Qty", lang), UdreHorizontalAlignment.END, true, 46f, maxWidthPt = 66f, weight = 0.65f, canWrap = false))
            if (!hidePrices) {
                add(UdreColumnSpec("rate", "${UdreLocalizer.text("দর", "Rate", lang)} ($currencyCode)", UdreHorizontalAlignment.END, true, 58f, maxWidthPt = 84f, weight = 0.85f, canWrap = false))
                if (showDiscount) {
                    add(UdreColumnSpec("disc", UdreLocalizer.text("ছাড়", "Disc.", lang), UdreHorizontalAlignment.END, true, 48f, maxWidthPt = 72f, weight = 0.7f, canWrap = false))
                }
                add(UdreColumnSpec("total", "${UdreLocalizer.text("মোট", "Total", lang)} ($currencyCode)", UdreHorizontalAlignment.END, true, 66f, maxWidthPt = 92f, weight = 0.95f, canWrap = false))
            }
        }

        val mappedRows = items.map { item ->
            val cells = buildList {
                add(UdreTableCellData("${item.serialNo}"))
                if (showThumbs) {
                    add(UdreTableCellData(primaryText = "", thumbnailPath = item.thumbnailPath))
                }
                add(UdreTableCellData(item.productName, item.skuOrSubline, isBold = true))
                if (showVariant) {
                    add(UdreTableCellData(item.variantText ?: "—"))
                }
                if (showCarton) {
                    add(UdreTableCellData(item.cartonOrBatchText ?: "—", textColorArgb = tokens.theme.primary))
                }
                add(UdreTableCellData(item.quantityText, isBold = true))
                if (!hidePrices) {
                    add(UdreTableCellData(item.unitPriceText ?: "—"))
                    if (showDiscount) {
                        add(UdreTableCellData(item.discountText ?: "—", textColorArgb = tokens.theme.semantic.dangerRed.foreground))
                    }
                    add(UdreTableCellData(item.lineTotalText ?: "—", textColorArgb = tokens.theme.primaryDeep, isBold = true))
                }
            }
            UdreTableRowData(cells = cells)
        }

        return DynamicDataTable.buildNode(
            id = id,
            columns = columns,
            rows = mappedRows,
            tokens = tokens,
            sectionTitleBn = sectionTitleBn,
            sectionTitleEn = sectionTitleEn,
            emptyMessageBn = "কোনো পণ্য তালিকাভুক্ত নেই।",
            emptyMessageEn = "No line items available."
        )
    }
}

/**
 * Component #23: EmptyDataComponent
 * Clean theme-tinted empty state card shown when a filtered report has zero matching records.
 */
object EmptyDataComponent {

    fun buildNode(
        context: Context?,
        titleBn: String = "কোনো তথ্য পাওয়া যায়নি",
        titleEn: String = "No Data Available",
        subtitleBn: String = "নির্বাচিত ফিল্টার বা সময়সীমার মধ্যে কোনো রেকর্ড নেই।",
        subtitleEn: String = "No matching records exist for the selected filter or date range.",
        tokens: UdreMasterTokens,
        id: String = "empty_data_state"
    ): UdreAtomicBlockNode = UdreAtomicBlockNode(id = id, heightPt = 54f) { canvas, rect, t ->
        val ctx = context ?: return@UdreAtomicBlockNode
        drawRoundedCardFrame(canvas, rect, t)
        val lang = t.effectiveLanguage
        val tp = UdreTypography.textPaint(ctx, t.typography.summaryLabelPt, t.theme.primaryDeep, UdreFontWeight.BOLD)
        val sp = UdreTypography.textPaint(ctx, t.typography.metaLabelPt, t.theme.textMuted, UdreFontWeight.REGULAR)
        UdreTypography.drawFittedSingleLine(
            canvas, UdreLocalizer.text(titleBn, titleEn, lang),
            rect.centerX(), rect.top + 22f, rect.width() - 24f, tp, Paint.Align.CENTER, t.typography.minReadableFloorPt
        )
        UdreTypography.drawFittedSingleLine(
            canvas, UdreLocalizer.text(subtitleBn, subtitleEn, lang),
            rect.centerX(), rect.top + 38f, rect.width() - 24f, sp, Paint.Align.CENTER, t.typography.minReadableFloorPt
        )
    }
}
