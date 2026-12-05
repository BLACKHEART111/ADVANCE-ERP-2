package com.pocketdev.advance_erp.core.pdf.udre.adapters

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreFontWeight
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreTypography
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreLabelGridPaginator
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.BarcodeGenerator
import com.pocketdev.advance_erp.core.util.LabelSheetFormat
import com.pocketdev.advance_erp.core.util.ProductLabelData
import com.pocketdev.advance_erp.core.util.QrCodeGenerator
import com.pocketdev.advance_erp.core.util.ValidatedSupplierPoExport
import java.io.File
import java.io.FileOutputStream
import java.math.RoundingMode

/**
 * Phase 7 UDRE Adapter for `LabelPrintingEngine` (`#42` 50x30mm Thermal Roll, `#43` A4 Sticker Sheet, `#44` PO Carton Labels).
 * Uses Phase 2 `UdreMasterTokens` (theme-synchronized accents on pure `#FFFFFF` paper), Phase 2 `UdreTypography`,
 * and Phase 3 `UdreLabelGridPaginator` while strictly preserving mandatory barcodes/QR codes on `BARCODE_LABEL` family.
 */
object UdreLabelPrintingAdapter {

    fun generateThermalRollPdf(
        context: Context,
        labelData: ProductLabelData,
        count: Int = 1,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance
    ): File {
        val safeCount = count.coerceAtLeast(1)
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = appearance,
            family = UdreDocumentFamily.BARCODE_LABEL,
            pageProfile = UdrePageProfile.LABEL_THERMAL_50X30
        )
        val grid = UdreLabelGridPaginator.paginate(UdrePageProfile.LABEL_THERMAL_50X30, safeCount)
        val barcodeBmp = runCatching {
            BarcodeGenerator.generateBarcodeBitmap(labelData.barcode, 560, 200, includeText = true)
        }.getOrNull()
        val qrMatrix = runCatching { QrCodeGenerator.generateQrMatrix(labelData.qrPayload) }.getOrNull()

        val document = PdfDocument()
        try {
            val slotsByPage = grid.slots.groupBy { it.pageIndex }
            for (pageIdx in 0 until grid.totalPages) {
                val page = document.startPage(
                    PdfDocument.PageInfo.Builder(grid.pageWidthPt, grid.pageHeightPt, pageIdx + 1).create()
                )
                val canvas = page.canvas
                canvas.drawColor(tokens.theme.pageBackground)
                slotsByPage[pageIdx].orEmpty().forEach { cell ->
                    drawProductLabelCell(
                        context = context,
                        canvas = canvas,
                        rect = RectF(cell.leftPt, cell.topPt, cell.leftPt + cell.widthPt, cell.topPt + cell.heightPt),
                        data = labelData,
                        barcodeBmp = barcodeBmp,
                        qrMatrix = qrMatrix,
                        isThermal = true,
                        tokens = tokens
                    )
                }
                document.finishPage(page)
            }
            val dir = File(context.cacheDir, "labels").apply { mkdirs() }
            val safeSku = UdreFormatters.sanitizePdfFileName("Label_${labelData.sku}_${System.currentTimeMillis()}", "Label")
            val outFile = File(dir, safeSku)
            FileOutputStream(outFile).use { document.writeTo(it) }
            return outFile
        } finally {
            document.close()
            barcodeBmp?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    fun generateA4StickerSheetPdf(
        context: Context,
        labelData: ProductLabelData,
        format: LabelSheetFormat = LabelSheetFormat.A4_24_LABELS,
        totalLabelsToPrint: Int = 24,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance
    ): File {
        val safeTotal = totalLabelsToPrint.coerceAtLeast(1)
        val profile = when (format) {
            LabelSheetFormat.THERMAL_50X30 -> UdrePageProfile.LABEL_THERMAL_50X30
            LabelSheetFormat.A4_24_LABELS -> UdrePageProfile.LABEL_A4_STICKER_24
            LabelSheetFormat.A4_30_LABELS -> UdrePageProfile.LABEL_A4_STICKER_30
        }
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = appearance,
            family = UdreDocumentFamily.BARCODE_LABEL,
            pageProfile = profile
        )
        val grid = UdreLabelGridPaginator.paginate(profile, safeTotal)
        val barcodeBmp = runCatching {
            BarcodeGenerator.generateBarcodeBitmap(labelData.barcode, 560, 200, includeText = true)
        }.getOrNull()
        val qrMatrix = runCatching { QrCodeGenerator.generateQrMatrix(labelData.qrPayload) }.getOrNull()

        val document = PdfDocument()
        try {
            val slotsByPage = grid.slots.groupBy { it.pageIndex }
            for (pageIdx in 0 until grid.totalPages) {
                val page = document.startPage(
                    PdfDocument.PageInfo.Builder(grid.pageWidthPt, grid.pageHeightPt, pageIdx + 1).create()
                )
                val canvas = page.canvas
                canvas.drawColor(tokens.theme.pageBackground)
                slotsByPage[pageIdx].orEmpty().forEach { cell ->
                    drawProductLabelCell(
                        context = context,
                        canvas = canvas,
                        rect = RectF(cell.leftPt, cell.topPt, cell.leftPt + cell.widthPt, cell.topPt + cell.heightPt),
                        data = labelData,
                        barcodeBmp = barcodeBmp,
                        qrMatrix = qrMatrix,
                        isThermal = profile == UdrePageProfile.LABEL_THERMAL_50X30,
                        tokens = tokens
                    )
                }
                document.finishPage(page)
            }
            val dir = File(context.cacheDir, "labels").apply { mkdirs() }
            val safeName = UdreFormatters.sanitizePdfFileName("Sheet_${labelData.sku}_${System.currentTimeMillis()}", "LabelSheet")
            val outFile = File(dir, safeName)
            FileOutputStream(outFile).use { document.writeTo(it) }
            return outFile
        } finally {
            document.close()
            barcodeBmp?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    fun generatePoCartonLabelsPdf(
        context: Context,
        exportData: ValidatedSupplierPoExport,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance
    ): File {
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = appearance,
            family = UdreDocumentFamily.BARCODE_LABEL,
            pageProfile = UdrePageProfile.LABEL_CARTON_A4
        )
        val cartons = exportData.exportedCartons.ifEmpty { exportData.allCartons }
        val document = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val pageW = UdrePageProfile.LABEL_CARTON_A4.widthPt
        val pageH = UdrePageProfile.LABEL_CARTON_A4.heightPt
        val marginX = 28f
        val marginY = 24f
        val cardW = pageW - marginX * 2f

        try {
            var pageNo = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
            var canvas = page.canvas
            canvas.drawColor(tokens.theme.pageBackground)
            var cursorY = marginY

            cartons.forEachIndexed { idx, ctn ->
                val markLines = ctn.shippingMark.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(exportData.defaultShippingMark) }
                val cardH = 112f + ctn.lines.size * 18f + markLines.size * 13f
                if (cursorY + cardH > pageH - marginY && cursorY > marginY + 10f) {
                    document.finishPage(page)
                    pageNo++
                    page = document.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
                    canvas = page.canvas
                    canvas.drawColor(tokens.theme.pageBackground)
                    cursorY = marginY
                }

                val cardRect = RectF(marginX, cursorY, marginX + cardW, cursorY + cardH)
                paint.style = Paint.Style.FILL
                paint.color = tokens.theme.pageBackground
                canvas.drawRoundRect(cardRect, 8f, 8f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.1f
                paint.color = tokens.theme.primary
                canvas.drawRoundRect(cardRect, 8f, 8f, paint)
                paint.style = Paint.Style.FILL

                // Header band inside carton label card
                val hdrRect = RectF(cardRect.left, cardRect.top, cardRect.right, cardRect.top + 32f)
                paint.color = tokens.theme.primaryDeep
                canvas.drawRoundRect(hdrRect, 8f, 8f, paint)
                canvas.drawRect(hdrRect.left, hdrRect.bottom - 8f, hdrRect.right, hdrRect.bottom, paint)

                val hdrTitleP = UdreTypography.textPaint(context, 10.5f, tokens.theme.onHeaderPrimary, UdreFontWeight.BOLD)
                val hdrSubP = UdreTypography.textPaint(context, 8.5f, tokens.theme.accentBright, UdreFontWeight.SEMI_BOLD)
                UdreTypography.drawFittedSingleLine(canvas, "${exportData.companyName}  •  PO: ${exportData.poNumber}", cardRect.left + 12f, cardRect.top + 20f, cardW * 0.65f, hdrTitleP, Paint.Align.LEFT, 7f)
                UdreTypography.drawFittedSingleLine(canvas, "CTN ${ctn.cartonNumber} (${idx + 1}/${cartons.size})", cardRect.right - 12f, cardRect.top + 20f, cardW * 0.30f, hdrSubP, Paint.Align.RIGHT, 7f)

                var y = hdrRect.bottom + 14f
                val lineP = UdreTypography.textPaint(context, 8.4f, tokens.theme.textPrimary, UdreFontWeight.MEDIUM)
                val subP = UdreTypography.textPaint(context, 8f, tokens.theme.textSecondary, UdreFontWeight.REGULAR)
                val qtyP = UdreTypography.textPaint(context, 8.6f, tokens.theme.primaryDeep, UdreFontWeight.BOLD, tabularNumbers = true)

                ctn.lines.forEach { line ->
                    val label = "${line.productName} (${line.sku})"
                    val variant = listOf(line.color, line.size).filter { it.isNotBlank() }.joinToString(" / ")
                    UdreTypography.drawFittedSingleLine(canvas, label, cardRect.left + 12f, y, cardW * 0.56f, lineP, Paint.Align.LEFT, 6.8f)
                    if (variant.isNotBlank()) {
                        UdreTypography.drawFittedSingleLine(canvas, variant, cardRect.left + cardW * 0.60f, y, cardW * 0.24f, subP, Paint.Align.LEFT, 6.8f)
                    }
                    UdreTypography.drawFittedSingleLine(canvas, "${line.quantity} PCS", cardRect.right - 12f, y, cardW * 0.14f, qtyP, Paint.Align.RIGHT, 6.8f)
                    y += 18f
                }

                // Weight & CBM summary bar
                val statsRect = RectF(cardRect.left + 10f, y - 4f, cardRect.right - 10f, y + 18f)
                paint.color = tokens.theme.semantic.warningAmber.background
                canvas.drawRoundRect(statsRect, 4f, 4f, paint)
                val gw = ctn.grossWeightKg.setScale(1, RoundingMode.HALF_UP).toPlainString()
                val nw = ctn.netWeightKg.setScale(1, RoundingMode.HALF_UP).toPlainString()
                val cbm = ctn.cbm.setScale(3, RoundingMode.HALF_UP).toPlainString()
                val statP = UdreTypography.textPaint(context, 8f, tokens.theme.semantic.warningAmber.foreground, UdreFontWeight.BOLD, tabularNumbers = true)
                UdreTypography.drawFittedSingleLine(
                    canvas,
                    "QTY: ${ctn.totalQty} PCS   |   G.W.: $gw KG   |   N.W.: $nw KG   |   DIM: ${ctn.dimensionsDisplay} cm   |   CBM: $cbm m³",
                    statsRect.left + 8f, statsRect.top + 14f, statsRect.width() - 16f, statP, Paint.Align.LEFT, 6.8f
                )
                y += 26f

                // Dashed divider
                paint.style = Paint.Style.STROKE
                paint.color = tokens.theme.dividerColor
                paint.strokeWidth = 0.8f
                paint.pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
                canvas.drawLine(cardRect.left + 10f, y, cardRect.right - 10f, y, paint)
                paint.pathEffect = null
                paint.style = Paint.Style.FILL
                y += 8f

                // Shipping Mark + Barcode side by side
                val markH = 12f + markLines.size * 13f
                val markRect = RectF(cardRect.left + 10f, y, cardRect.right - 150f, y + markH.coerceAtLeast(36f))
                paint.color = if (ctn.isCustomShippingMark) tokens.theme.semantic.positiveGreen.background else tokens.theme.cardAltBackground
                canvas.drawRoundRect(markRect, 5f, 5f, paint)
                val mkP = UdreTypography.textPaint(
                    context,
                    8.2f,
                    if (ctn.isCustomShippingMark) tokens.theme.semantic.positiveGreen.foreground else tokens.theme.textPrimary,
                    UdreFontWeight.BOLD
                )
                var my = markRect.top + 13f
                markLines.forEach { ml ->
                    UdreTypography.drawFittedSingleLine(canvas, ml, markRect.left + 8f, my, markRect.width() - 16f, mkP, Paint.Align.LEFT, 6.8f)
                    my += 13f
                }

                // Carton Code128 Barcode on right
                val codeContent = "${exportData.poNumber}-${ctn.cartonNumber}"
                val barBmp = runCatching { BarcodeGenerator.generateBarcodeBitmap(codeContent, 360, 100, includeText = true) }.getOrNull()
                if (barBmp != null) {
                    try {
                        val barRect = RectF(markRect.right + 8f, y, cardRect.right - 10f, y + markRect.height())
                        canvas.drawBitmap(barBmp, Rect(0, 0, barBmp.width, barBmp.height), barRect, paint)
                    } finally {
                        if (!barBmp.isRecycled) barBmp.recycle()
                    }
                }

                cursorY += cardH + 14f
            }

            document.finishPage(page)
            val dir = File(context.cacheDir, "labels").apply { mkdirs() }
            val safeName = UdreFormatters.sanitizePdfFileName("CartonLabels_${exportData.poNumber}_${System.currentTimeMillis()}", "CartonLabels")
            val outFile = File(dir, safeName)
            FileOutputStream(outFile).use { document.writeTo(it) }
            return outFile
        } finally {
            document.close()
        }
    }

    private fun drawProductLabelCell(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        data: ProductLabelData,
        barcodeBmp: Bitmap?,
        qrMatrix: Array<BooleanArray>?,
        isThermal: Boolean,
        tokens: UdreMasterTokens
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.6f
        paint.color = tokens.theme.cardBorder
        canvas.drawRoundRect(rect, 3f, 3f, paint)
        paint.style = Paint.Style.FILL

        // Top subtle theme accent strip
        paint.color = tokens.theme.primary
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + 2.2f, paint)

        val pad = if (isThermal) 4f else 5f
        val innerW = (rect.width() - pad * 2f).coerceAtLeast(40f)

        val compP = UdreTypography.textPaint(context, if (isThermal) 5.8f else 6.4f, tokens.theme.primaryDeep, UdreFontWeight.BOLD)
        val nameP = UdreTypography.textPaint(context, if (isThermal) 6.8f else 7.4f, tokens.theme.textPrimary, UdreFontWeight.BOLD)
        val skuP = UdreTypography.textPaint(context, if (isThermal) 5.8f else 6.4f, tokens.theme.textSecondary, UdreFontWeight.MEDIUM)
        val priceP = UdreTypography.textPaint(context, if (isThermal) 7.6f else 8.4f, tokens.theme.primaryDeep, UdreFontWeight.BOLD, tabularNumbers = true)

        UdreTypography.drawFittedSingleLine(canvas, data.companyName, rect.left + pad, rect.top + 9.5f, innerW * 0.62f, compP, Paint.Align.LEFT, 5.2f)
        val priceText = UdreFormatters.formatMoneyMinor(data.priceMinor, "BDT", tokens.effectiveLanguage)
        UdreTypography.drawFittedSingleLine(canvas, priceText, rect.right - pad, rect.top + 9.5f, innerW * 0.38f, priceP, Paint.Align.RIGHT, 5.5f)

        UdreTypography.drawFittedSingleLine(canvas, data.productName, rect.left + pad, rect.top + 18.5f, innerW, nameP, Paint.Align.LEFT, 5.5f)
        val skuLine = listOfNotNull(data.sku.takeIf { it.isNotBlank() }, data.variantDescription?.takeIf { it.isNotBlank() }).joinToString(" • ")
        UdreTypography.drawFittedSingleLine(canvas, skuLine, rect.left + pad, rect.top + 26.5f, innerW, skuP, Paint.Align.LEFT, 5.2f)

        val mediaTop = rect.top + 30f
        val mediaBottom = rect.bottom - 3f
        val mediaH = (mediaBottom - mediaTop).coerceAtLeast(22f)
        val qrSide = if (qrMatrix != null) mediaH.coerceAtMost(rect.width() * 0.28f) else 0f

        if (barcodeBmp != null && !barcodeBmp.isRecycled) {
            val barRight = if (qrSide > 0f) rect.right - pad - qrSide - 4f else rect.right - pad
            val barRect = RectF(rect.left + pad, mediaTop, barRight.coerceAtLeast(rect.left + pad + 40f), mediaBottom)
            canvas.drawBitmap(barcodeBmp, Rect(0, 0, barcodeBmp.width, barcodeBmp.height), barRect, paint)
        }

        if (qrMatrix != null && qrSide > 8f) {
            val qrLeft = rect.right - pad - qrSide
            val qrTop = mediaTop + (mediaH - qrSide) / 2f
            val n = qrMatrix.size.coerceAtLeast(1)
            val cell = qrSide / n.toFloat()
            paint.color = tokens.theme.textPrimary
            for (r in 0 until n) {
                for (c in 0 until n) {
                    if (qrMatrix[r][c]) {
                        canvas.drawRect(qrLeft + c * cell, qrTop + r * cell, qrLeft + (c + 1) * cell + 0.1f, qrTop + (r + 1) * cell + 0.1f, paint)
                    }
                }
            }
        }
    }
}
