package com.pocketdev.advance_erp.core.pdf.udre.layout

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.TextPaint
import com.pocketdev.advance_erp.core.pdf.udre.UdreFontWeight
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdreTableHeaderFill
import com.pocketdev.advance_erp.core.pdf.udre.UdreTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.File
import java.io.FileOutputStream

/**
 * Result returned by Pass 3 ([UdrePdfRenderEngine]) containing the written file and pagination telemetry.
 */
data class UdreRenderResult(
    val file: File,
    val totalPages: Int,
    val fileBytes: Long,
    val metrics: UdrePaginationMetrics,
    val renderDurationMs: Long
)

/**
 * Pass 3 (Render) PDF streaming writer for [UdrePaginatedDocument].
 *
 * - Renders strictly from Phase 2 [UdreMasterTokens] + [UdreTypography] (zero hardcoded colors/fonts).
 * - Preserves pure `#FFFFFF` paper background invariant on every page (even in Dark Mode).
 * - Guarantees exact `Page X of Y` passed into both `drawContinuationHeader` and `drawFooter`.
 * - Cooperative coroutine yielding (`renderToFileAsync`) prevents UI freeze / ANR on 1,000+ row reports.
 * - Atomic temporary-file write prevents corrupt half-written PDFs.
 */
object UdrePdfRenderEngine {

    fun renderToFile(
        context: Context,
        request: UdreDocumentLayoutRequest,
        outputFile: File
    ): UdreRenderResult {
        val startNs = System.nanoTime()
        val measurer = AndroidUdreTextMeasurer(context)
        val plan = UdrePaginationEngine.paginate(request, measurer)
        return writePlanToPdf(
            context = context,
            request = request,
            plan = plan,
            measurer = measurer,
            outputFile = outputFile,
            startNs = startNs
        )
    }

    suspend fun renderToFileAsync(
        context: Context,
        request: UdreDocumentLayoutRequest,
        outputFile: File
    ): UdreRenderResult = withContext(Dispatchers.Default) {
        val startNs = System.nanoTime()
        val measurer = AndroidUdreTextMeasurer(context)
        val plan = UdrePaginationEngine.paginate(request, measurer)
        yield()
        renderPlanCooperatively(
            context = context,
            request = request,
            plan = plan,
            measurer = measurer,
            outputFile = outputFile,
            startNs = startNs
        )
    }

    private suspend fun renderPlanCooperatively(
        context: Context,
        request: UdreDocumentLayoutRequest,
        plan: UdrePaginatedDocument,
        measurer: AndroidUdreTextMeasurer,
        outputFile: File,
        startNs: Long
    ): UdreRenderResult {
        val document = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val totalPages = plan.totalPages
        val tokens = plan.tokens

        try {
            plan.pages.forEachIndexed { idx, plannedPage ->
                if (idx > 0 && idx % 4 == 0) yield()
                renderSinglePage(
                    context = context,
                    document = document,
                    paint = paint,
                    measurer = measurer,
                    request = request,
                    plannedPage = plannedPage,
                    totalPages = totalPages,
                    tokens = tokens
                )
            }
            withContext(Dispatchers.IO) {
                writeDocumentAtomically(document, outputFile)
            }
        } finally {
            document.close()
        }

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        return UdreRenderResult(
            file = outputFile,
            totalPages = totalPages,
            fileBytes = outputFile.length(),
            metrics = plan.metrics,
            renderDurationMs = elapsedMs
        )
    }

    private fun writePlanToPdf(
        context: Context,
        request: UdreDocumentLayoutRequest,
        plan: UdrePaginatedDocument,
        measurer: AndroidUdreTextMeasurer,
        outputFile: File,
        startNs: Long
    ): UdreRenderResult {
        val document = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val totalPages = plan.totalPages
        val tokens = plan.tokens

        try {
            plan.pages.forEach { plannedPage ->
                renderSinglePage(
                    context = context,
                    document = document,
                    paint = paint,
                    measurer = measurer,
                    request = request,
                    plannedPage = plannedPage,
                    totalPages = totalPages,
                    tokens = tokens
                )
            }
            writeDocumentAtomically(document, outputFile)
        } finally {
            document.close()
        }

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        return UdreRenderResult(
            file = outputFile,
            totalPages = totalPages,
            fileBytes = outputFile.length(),
            metrics = plan.metrics,
            renderDurationMs = elapsedMs
        )
    }

    private fun renderSinglePage(
        context: Context,
        document: PdfDocument,
        paint: Paint,
        measurer: AndroidUdreTextMeasurer,
        request: UdreDocumentLayoutRequest,
        plannedPage: UdrePlannedPage,
        totalPages: Int,
        tokens: UdreMasterTokens
    ) {
        val pageInfo = PdfDocument.PageInfo.Builder(
            plannedPage.pageWidthPt,
            plannedPage.pageHeightPt,
            plannedPage.pageNumber
        ).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas
        val pageW = plannedPage.pageWidthPt.toFloat()
        val pageH = plannedPage.pageHeightPt.toFloat()
        val marginX = tokens.spacing.pageMarginHorizontalPt
        val usableW = tokens.spacing.usableWidthPt
        val theme = tokens.theme

        // 1. Crisp white paper invariant
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.FILL
        paint.color = theme.pageBackground
        canvas.drawRect(0f, 0f, pageW, pageH, paint)

        // 2. Optional watermark behind content
        request.drawWatermark?.invoke(canvas, RectF(0f, 0f, pageW, pageH), tokens)

        // 3. Page 1 full/compact header vs Continuation compact header
        val headerRect = RectF(0f, plannedPage.headerTopY, pageW, plannedPage.headerTopY + plannedPage.headerHeightPt)
        if (!plannedPage.isContinuationPage) {
            request.drawPage1Header(canvas, headerRect, tokens)
        } else {
            request.drawContinuationHeader(canvas, headerRect, tokens, plannedPage.pageNumber, totalPages)
        }

        // 4. Placed elements (strictly above footerTopY)
        plannedPage.elements.forEach { element ->
            when (element) {
                is UdrePlacedAtomicBlock -> {
                    val rect = RectF(marginX, element.topY, marginX + usableW, element.bottomY)
                    element.onDraw(canvas, rect, tokens)
                }

                is UdrePlacedTextChunk -> {
                    drawTextChunk(canvas, paint, measurer, element, marginX, usableW)
                }

                is UdrePlacedTableSectionTitle -> {
                    drawTableSectionTitle(context, canvas, element, marginX, tokens)
                }

                is UdrePlacedTableHeader -> {
                    drawTableHeader(context, canvas, paint, element, marginX, usableW, tokens)
                }

                is UdrePlacedTableRow -> {
                    drawTableRow(canvas, paint, measurer, element, marginX, usableW, tokens)
                }
            }
        }

        // 5. Footer band with exact Page X of Y
        val footerRect = RectF(0f, plannedPage.footerTopY, pageW, plannedPage.footerTopY + plannedPage.footerHeightPt)
        request.drawFooter(canvas, footerRect, tokens, plannedPage.pageNumber, totalPages)

        document.finishPage(page)
    }

    private fun drawTextChunk(
        canvas: Canvas,
        paint: Paint,
        measurer: AndroidUdreTextMeasurer,
        chunk: UdrePlacedTextChunk,
        marginX: Float,
        usableW: Float
    ) {
        val box = RectF(marginX, chunk.topY, marginX + usableW, chunk.bottomY)
        if (chunk.backgroundArgb != null) {
            paint.style = Paint.Style.FILL
            paint.color = chunk.backgroundArgb
            if (chunk.cornerRadiusPt > 0f) {
                canvas.drawRoundRect(box, chunk.cornerRadiusPt, chunk.cornerRadiusPt, paint)
            } else {
                canvas.drawRect(box, paint)
            }
        }
        if (chunk.borderArgb != null) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.75f
            paint.color = chunk.borderArgb
            if (chunk.cornerRadiusPt > 0f) {
                canvas.drawRoundRect(box, chunk.cornerRadiusPt, chunk.cornerRadiusPt, paint)
            } else {
                canvas.drawRect(box, paint)
            }
            paint.style = Paint.Style.FILL
        }

        val tp = measurer.paintFor(chunk.style)
        val innerX = marginX + chunk.paddingHorizontalPt
        val innerW = (usableW - chunk.paddingHorizontalPt * 2f).coerceAtLeast(12f)
        val lineH = measurer.lineHeightPt(chunk.style)
        val fm = tp.fontMetrics
        var lineTopY = chunk.topY + chunk.paddingTopPt

        val origAlign = tp.textAlign
        try {
            tp.textAlign = when (chunk.alignment) {
                UdreHorizontalAlignment.START -> Paint.Align.LEFT
                UdreHorizontalAlignment.CENTER -> Paint.Align.CENTER
                UdreHorizontalAlignment.END -> Paint.Align.RIGHT
            }
            val anchorX = when (chunk.alignment) {
                UdreHorizontalAlignment.START -> innerX
                UdreHorizontalAlignment.CENTER -> innerX + innerW / 2f
                UdreHorizontalAlignment.END -> innerX + innerW
            }
            chunk.lines.forEach { line ->
                if (line.isNotEmpty()) {
                    canvas.drawText(line, anchorX, lineTopY - fm.ascent, tp)
                }
                lineTopY += lineH
            }
        } finally {
            tp.textAlign = origAlign
        }
    }

    private fun drawTableSectionTitle(
        context: Context,
        canvas: Canvas,
        el: UdrePlacedTableSectionTitle,
        marginX: Float,
        tokens: UdreMasterTokens
    ) {
        val tp = UdreTypography.textPaint(
            context = context,
            sizePt = tokens.typography.sectionTitlePt,
            color = tokens.theme.primaryDeep,
            weight = UdreFontWeight.BOLD
        )
        val display = if (el.isContinued) {
            "${el.title} (${UdreLocalizer.text("চলমান", "Continued", tokens.effectiveLanguage)})"
        } else {
            el.title
        }
        val baseline = el.topY + el.heightPt * 0.76f
        canvas.drawText(display, marginX, baseline, tp)
    }

    private fun drawTableHeader(
        context: Context,
        canvas: Canvas,
        paint: Paint,
        hdr: UdrePlacedTableHeader,
        marginX: Float,
        usableW: Float,
        tokens: UdreMasterTokens
    ) {
        val theme = tokens.theme
        val rs = tokens.radiusAndStroke
        val padH = tokens.spacing.tableCellPaddingHorizontalPt
        val rect = RectF(marginX, hdr.topY, marginX + usableW, hdr.bottomY)

        paint.style = Paint.Style.FILL
        val headerTextColor: Int
        when (tokens.tableStyle.headerFillMode) {
            UdreTableHeaderFill.THEME_GRADIENT -> {
                paint.shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    theme.tableHeaderStart, theme.tableHeaderEnd,
                    Shader.TileMode.CLAMP
                )
                if (rs.tableRadiusPt > 0f) {
                    canvas.drawRoundRect(rect, rs.tableRadiusPt, rs.tableRadiusPt, paint)
                } else {
                    canvas.drawRect(rect, paint)
                }
                paint.shader = null
                headerTextColor = theme.tableHeaderText
            }

            UdreTableHeaderFill.SOLID_PRIMARY -> {
                paint.color = theme.primary
                canvas.drawRect(rect, paint)
                headerTextColor = theme.tableHeaderText
            }

            UdreTableHeaderFill.LIGHT_TINTED -> {
                paint.color = theme.cardAltBackground
                canvas.drawRect(rect, paint)
                paint.color = theme.tableBorder
                canvas.drawLine(rect.left, rect.bottom, rect.right, rect.bottom, paint)
                headerTextColor = theme.primaryDeep
            }
        }

        val thPaint = UdreTypography.textPaint(
            context = context,
            sizePt = tokens.typography.tableHeaderPt,
            color = headerTextColor,
            weight = UdreFontWeight.BOLD
        )
        val fm = thPaint.fontMetrics
        val baselineY = hdr.topY + (hdr.heightPt - (fm.descent + fm.ascent)) / 2f

        hdr.columns.forEach { col ->
            val colLeft = marginX + col.xOffsetPt
            val colRight = colLeft + col.widthPt
            val maxTextW = (col.widthPt - padH * 2f).coerceAtLeast(8f)
            val (anchorX, align) = when (col.effectiveAlignment) {
                UdreHorizontalAlignment.START -> (colLeft + padH) to Paint.Align.LEFT
                UdreHorizontalAlignment.CENTER -> ((colLeft + colRight) / 2f) to Paint.Align.CENTER
                UdreHorizontalAlignment.END -> (colRight - padH) to Paint.Align.RIGHT
            }
            UdreTypography.drawFittedSingleLine(
                canvas = canvas,
                text = col.spec.title,
                x = anchorX,
                baselineY = baselineY,
                maxWidthPt = maxTextW,
                paint = thPaint,
                align = align,
                minFloorPt = tokens.typography.minReadableFloorPt
            )
        }
    }

    private fun drawTableRow(
        canvas: Canvas,
        paint: Paint,
        measurer: AndroidUdreTextMeasurer,
        row: UdrePlacedTableRow,
        marginX: Float,
        usableW: Float,
        tokens: UdreMasterTokens
    ) {
        val theme = tokens.theme
        val sp = tokens.spacing
        val padH = sp.tableCellPaddingHorizontalPt
        val padV = sp.tableCellPaddingVerticalPt
        val rect = RectF(marginX, row.topY, marginX + usableW, row.bottomY)

        // Row background fill
        paint.style = Paint.Style.FILL
        val bgColor = when {
            row.highlightBgArgb != null -> row.highlightBgArgb
            row.isCancelledOrReversed -> theme.semantic.dangerRed.background
            row.isTotalRow && tokens.tableStyle.highlightTotalRows -> theme.tableTotalRowBg
            row.isSubtotalRow && tokens.tableStyle.highlightTotalRows -> theme.cardBackground
            tokens.tableStyle.useZebraStriping && row.rowIndex % 2 == 1 -> theme.tableRowOddBg
            else -> theme.tableRowEvenBg
        }
        paint.color = bgColor
        canvas.drawRect(rect, paint)

        // Top emphasis rule for total row & bottom hairline divider
        paint.color = if (row.isTotalRow) theme.primary else theme.tableBorder
        paint.strokeWidth = if (row.isTotalRow) tokens.radiusAndStroke.emphasisStrokePt else tokens.radiusAndStroke.hairlineStrokePt
        if (row.isTotalRow) {
            canvas.drawLine(rect.left, rect.top, rect.right, rect.top, paint)
        }
        canvas.drawLine(rect.left, rect.bottom, rect.right, rect.bottom, paint)

        val primaryStyle = UdreTextStyle(
            sizePt = tokens.typography.tableCellPt,
            weight = UdreFontWeight.REGULAR,
            color = theme.textPrimary,
            tabularNumbers = true
        )
        val boldStyle = primaryStyle.copy(weight = UdreFontWeight.BOLD)
        val subStyle = UdreTextStyle(
            sizePt = tokens.typography.tableCellSubPt,
            weight = UdreFontWeight.REGULAR,
            color = theme.textMuted,
            tabularNumbers = false
        )
        val primaryLineH = measurer.lineHeightPt(primaryStyle)
        val subLineH = measurer.lineHeightPt(subStyle)

        row.columns.forEachIndexed { cIdx, col ->
            val cell = row.cellSlices.getOrNull(cIdx) ?: return@forEachIndexed
            val colLeft = marginX + col.xOffsetPt
            val colRight = colLeft + col.widthPt
            val innerW = (col.widthPt - padH * 2f).coerceAtLeast(8f)

            val resolvedColor = when {
                cell.badgePair != null -> cell.badgePair.foreground
                row.isCancelledOrReversed -> theme.semantic.dangerRed.foreground
                cell.textColorArgb != null -> cell.textColorArgb
                row.isTotalRow -> theme.primaryDeep
                else -> theme.textPrimary
            }
            val pStyle = (if (cell.isBold || row.isTotalRow || row.isSubtotalRow) boldStyle else primaryStyle)
                .copy(color = resolvedColor)
            val pPaint = TextPaint(measurer.paintFor(pStyle)).apply {
                if (row.isCancelledOrReversed && tokens.tableStyle.strikethroughCancelledRows && cell.badgePair == null) {
                    isStrikeThruText = true
                }
            }

            // Optional embedded square product thumbnail cell
            if (!cell.thumbnailPath.isNullOrBlank()) {
                val side = tokens.radiusAndStroke.thumbnailSizePt.coerceAtMost(minOf(col.widthPt - 4f, row.heightPt - 4f))
                val tLeft = colLeft + (col.widthPt - side) / 2f
                val tTop = row.topY + (row.heightPt - side) / 2f
                com.pocketdev.advance_erp.core.pdf.udre.components.ProductThumbnailComponent.drawThumbnail(
                    canvas = canvas,
                    imagePath = cell.thumbnailPath,
                    destRect = RectF(tLeft, tTop, tLeft + side, tTop + side),
                    tokens = tokens
                )
                return@forEachIndexed
            }

            // Optional semantic status pill badge inside cell
            val badge = cell.badgePair
            if (badge != null && cell.primaryLines.isNotEmpty()) {
                val badgeText = cell.primaryLines.first()
                val textW = pPaint.measureText(badgeText).coerceAtMost(innerW - 8f)
                val pillW = (textW + 8f).coerceAtMost(innerW)
                val pillH = (primaryLineH + 3f).coerceAtMost(row.heightPt - 4f)
                val pillTop = row.topY + (row.heightPt - pillH) / 2f
                val pillLeft = when (col.effectiveAlignment) {
                    UdreHorizontalAlignment.START -> colLeft + padH
                    UdreHorizontalAlignment.CENTER -> colLeft + (col.widthPt - pillW) / 2f
                    UdreHorizontalAlignment.END -> colRight - padH - pillW
                }
                val pillRect = RectF(pillLeft, pillTop, pillLeft + pillW, pillTop + pillH)
                paint.style = Paint.Style.FILL
                paint.color = badge.background
                canvas.drawRoundRect(pillRect, tokens.radiusAndStroke.badgeRadiusPt, tokens.radiusAndStroke.badgeRadiusPt, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = tokens.radiusAndStroke.hairlineStrokePt
                paint.color = badge.border
                canvas.drawRoundRect(pillRect, tokens.radiusAndStroke.badgeRadiusPt, tokens.radiusAndStroke.badgeRadiusPt, paint)
                paint.style = Paint.Style.FILL

                val fm = pPaint.fontMetrics
                val baseY = pillTop + (pillH - (fm.descent + fm.ascent)) / 2f
                UdreTypography.drawFittedSingleLine(
                    canvas = canvas,
                    text = badgeText,
                    x = pillRect.centerX(),
                    baselineY = baseY,
                    maxWidthPt = pillW - 6f,
                    paint = pPaint,
                    align = Paint.Align.CENTER,
                    minFloorPt = tokens.typography.minReadableFloorPt
                )
                return@forEachIndexed
            }

            val totalLinesH = cell.primaryLines.size * primaryLineH +
                if (cell.secondaryLines.isNotEmpty()) 1.5f + cell.secondaryLines.size * subLineH else 0f
            var curTopY = if (cell.primaryLines.size <= 1 && cell.secondaryLines.isEmpty()) {
                row.topY + ((row.heightPt - totalLinesH) / 2f).coerceAtLeast(padV)
            } else {
                row.topY + padV
            }

            val align = when (col.effectiveAlignment) {
                UdreHorizontalAlignment.START -> Paint.Align.LEFT
                UdreHorizontalAlignment.CENTER -> Paint.Align.CENTER
                UdreHorizontalAlignment.END -> Paint.Align.RIGHT
            }
            val anchorX = when (col.effectiveAlignment) {
                UdreHorizontalAlignment.START -> colLeft + padH
                UdreHorizontalAlignment.CENTER -> (colLeft + colRight) / 2f
                UdreHorizontalAlignment.END -> colRight - padH
            }

            val pFm = pPaint.fontMetrics
            cell.primaryLines.forEach { line ->
                if (line.isNotEmpty()) {
                    val baseline = curTopY - pFm.ascent
                    if (col.spec.isNumeric || !col.spec.canWrap) {
                        UdreTypography.drawFittedSingleLine(
                            canvas = canvas,
                            text = line,
                            x = anchorX,
                            baselineY = baseline,
                            maxWidthPt = innerW,
                            paint = pPaint,
                            align = align,
                            minFloorPt = tokens.typography.minReadableFloorPt
                        )
                    } else {
                        val orig = pPaint.textAlign
                        pPaint.textAlign = align
                        canvas.drawText(line, anchorX, baseline, pPaint)
                        pPaint.textAlign = orig
                    }
                }
                curTopY += primaryLineH
            }

            if (cell.secondaryLines.isNotEmpty()) {
                curTopY += 1.5f
                val sPaint = measurer.paintFor(subStyle)
                val sFm = sPaint.fontMetrics
                val origAlign = sPaint.textAlign
                try {
                    sPaint.textAlign = align
                    cell.secondaryLines.forEach { sLine ->
                        if (sLine.isNotEmpty()) {
                            canvas.drawText(sLine, anchorX, curTopY - sFm.ascent, sPaint)
                        }
                        curTopY += subLineH
                    }
                } finally {
                    sPaint.textAlign = origAlign
                }
            }
        }
    }

    private fun writeDocumentAtomically(document: PdfDocument, outputFile: File) {
        outputFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val tmpFile = File(outputFile.parentFile, "${outputFile.name}.tmp_${System.nanoTime()}")
        try {
            FileOutputStream(tmpFile).use { fos ->
                document.writeTo(fos)
                fos.flush()
            }
            if (outputFile.exists() && !outputFile.delete()) {
                // Fallback direct overwrite if atomic replace cannot unlink target
                FileOutputStream(outputFile).use { fos ->
                    tmpFile.inputStream().use { it.copyTo(fos) }
                    fos.flush()
                }
                tmpFile.delete()
            } else if (!tmpFile.renameTo(outputFile)) {
                FileOutputStream(outputFile).use { fos ->
                    tmpFile.inputStream().use { it.copyTo(fos) }
                    fos.flush()
                }
                tmpFile.delete()
            }
        } catch (t: Throwable) {
            tmpFile.delete()
            throw t
        }
    }
}
