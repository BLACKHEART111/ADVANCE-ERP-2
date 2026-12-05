package com.pocketdev.advance_erp.core.pdf.udre.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.pocketdev.advance_erp.core.pdf.udre.UdreFontWeight
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdreMandatoryFieldPolicy
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.UdreTypography
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreAtomicBlockNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTextBlockNode
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTextStyle
import com.pocketdev.advance_erp.core.util.BarcodeGenerator
import com.pocketdev.advance_erp.core.util.QrCodeGenerator
import kotlin.math.abs
import kotlin.math.max

/**
 * Component #16: ChartComponent
 * Real-data-only vector charts rendered directly on PDF Canvas using Phase 2 `chartPalette`.
 * Strictly returns an empty/collapsed `0pt` node when real data points are absent or all zero (never draws fake charts).
 */
enum class UdreChartType {
    HORIZONTAL_BAR,
    COMPARISON_PAIR,
    SEGMENTED_DISTRIBUTION
}

data class UdreChartDataPoint(
    val label: String,
    val numericValue: Double,
    val formattedValue: String,
    val colorOverrideArgb: Int? = null
)

data class UdreChartSpec(
    val titleBn: String,
    val titleEn: String,
    val type: UdreChartType,
    val points: List<UdreChartDataPoint>
)

object ChartComponent {

    fun buildNode(
        context: Context?,
        spec: UdreChartSpec,
        tokens: UdreMasterTokens,
        id: String = "udre_chart_component"
    ): UdreAtomicBlockNode {
        val validPoints = spec.points.filter { it.label.isNotBlank() && it.numericValue != 0.0 }
        if (validPoints.isEmpty()) {
            return UdreAtomicBlockNode(id = id, heightPt = 0f, isEmpty = true)
        }
        val heightPt = when (spec.type) {
            UdreChartType.HORIZONTAL_BAR,
            UdreChartType.COMPARISON_PAIR -> 28f + validPoints.size * 18f + 8f
            UdreChartType.SEGMENTED_DISTRIBUTION -> 66f
        }

        return UdreAtomicBlockNode(id = id, heightPt = heightPt) { canvas, rect, t ->
            val ctx = context ?: return@UdreAtomicBlockNode
            drawRoundedCardFrame(canvas, rect, t)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val padH = t.spacing.cardPaddingHorizontalPt
            val padV = t.spacing.cardPaddingVerticalPt
            val lang = t.effectiveLanguage
            val innerW = (rect.width() - padH * 2f).coerceAtLeast(100f)

            val titleP = UdreTypography.textPaint(ctx, t.typography.sectionTitlePt - 0.6f, t.theme.primaryDeep, UdreFontWeight.BOLD)
            UdreTypography.drawFittedSingleLine(
                canvas, UdreLocalizer.text(spec.titleBn, spec.titleEn, lang),
                rect.left + padH, rect.top + padV + 9f, innerW, titleP, Paint.Align.LEFT, t.typography.minReadableFloorPt
            )

            val palette = t.theme.chartPalette
            val lblP = UdreTypography.textPaint(ctx, t.typography.metaLabelPt, t.theme.textPrimary, UdreFontWeight.MEDIUM)
            val valP = UdreTypography.textPaint(ctx, t.typography.metaValuePt, t.theme.textPrimary, UdreFontWeight.BOLD, tabularNumbers = true)

            when (spec.type) {
                UdreChartType.HORIZONTAL_BAR, UdreChartType.COMPARISON_PAIR -> {
                    val maxAbs = validPoints.maxOf { abs(it.numericValue) }.coerceAtLeast(1.0)
                    val labelW = innerW * 0.34f
                    val valueW = innerW * 0.22f
                    val barAreaW = (innerW - labelW - valueW - 14f).coerceAtLeast(60f)
                    val barStartX = rect.left + padH + labelW + 6f
                    var y = rect.top + padV + 24f

                    validPoints.forEachIndexed { idx, pt ->
                        val barColor = pt.colorOverrideArgb
                            ?: if (pt.numericValue < 0.0) t.theme.semantic.dangerRed.foreground else palette[idx % palette.size]
                        UdreTypography.drawFittedSingleLine(canvas, pt.label, rect.left + padH, y + 6f, labelW, lblP, Paint.Align.LEFT, t.typography.minReadableFloorPt)

                        // Subtle track
                        paint.style = Paint.Style.FILL
                        paint.color = t.theme.cardAltBackground
                        canvas.drawRoundRect(RectF(barStartX, y - 2f, barStartX + barAreaW, y + 8f), 3f, 3f, paint)

                        // Value bar proportional to real magnitude
                        val ratio = (abs(pt.numericValue) / maxAbs).toFloat().coerceIn(0.03f, 1f)
                        paint.color = barColor
                        canvas.drawRoundRect(RectF(barStartX, y - 2f, barStartX + barAreaW * ratio, y + 8f), 3f, 3f, paint)

                        valP.color = if (pt.numericValue < 0.0) t.theme.semantic.dangerRed.foreground else t.theme.textPrimary
                        UdreTypography.drawFittedSingleLine(canvas, pt.formattedValue, rect.right - padH, y + 6f, valueW, valP, Paint.Align.RIGHT, t.typography.minReadableFloorPt)
                        y += 18f
                    }
                }

                UdreChartType.SEGMENTED_DISTRIBUTION -> {
                    val total = validPoints.sumOf { abs(it.numericValue) }.coerceAtLeast(1.0)
                    val barTop = rect.top + padV + 18f
                    val barBottom = barTop + 14f
                    var curX = rect.left + padH
                    paint.style = Paint.Style.FILL

                    validPoints.forEachIndexed { idx, pt ->
                        val frac = (abs(pt.numericValue) / total).toFloat()
                        val segW = (innerW * frac).coerceAtLeast(2f)
                        paint.color = pt.colorOverrideArgb ?: palette[idx % palette.size]
                        canvas.drawRect(curX, barTop, (curX + segW).coerceAtMost(rect.right - padH), barBottom, paint)
                        curX += segW
                    }

                    // Legend strip beneath segmented bar
                    val legendY = barBottom + 14f
                    val slotW = innerW / validPoints.size
                    validPoints.forEachIndexed { idx, pt ->
                        val lx = rect.left + padH + idx * slotW
                        paint.color = pt.colorOverrideArgb ?: palette[idx % palette.size]
                        canvas.drawCircle(lx + 4f, legendY - 2.5f, 3.5f, paint)
                        val pct = (abs(pt.numericValue) * 100.0 / total)
                        val legendText = "${pt.label} (${"%.0f".format(pct)}%)"
                        UdreTypography.drawFittedSingleLine(canvas, legendText, lx + 11f, legendY, (slotW - 14f).coerceAtLeast(24f), lblP, Paint.Align.LEFT, t.typography.minReadableFloorPt)
                    }
                }
            }
        }
    }
}

/**
 * Component #17: NotesSection
 * Optional bulleted notes / terms & conditions section; collapses automatically when empty or hidden in preferences.
 */
object NotesSection {

    fun buildNode(
        notes: List<String>,
        tokens: UdreMasterTokens,
        titleBn: String = "গুরুত্বপূর্ণ নোট ও শর্তাবলী",
        titleEn: String = "Notes & Terms",
        id: String = "notes_section"
    ): UdreTextBlockNode {
        val cleanNotes = notes.map { it.trim() }.filter { it.isNotEmpty() }
        if (!tokens.appearance.showNotesSection || cleanNotes.isEmpty()) {
            return UdreTextBlockNode(
                id = id,
                text = "",
                style = UdreTextStyle(tokens.typography.metaLabelPt, color = tokens.theme.textSecondary)
            )
        }
        val header = UdreLocalizer.text(titleBn, titleEn, tokens.effectiveLanguage)
        val body = buildString {
            append(header)
            append('\n')
            cleanNotes.forEachIndexed { idx, line ->
                append("• ").append(line)
                if (idx < cleanNotes.lastIndex) append('\n')
            }
        }
        return UdreTextBlockNode(
            id = id,
            text = body,
            style = UdreTextStyle(
                sizePt = tokens.typography.metaLabelPt,
                weight = UdreFontWeight.REGULAR,
                color = tokens.theme.textSecondary,
                lineSpacingMult = 1.22f
            ),
            alignment = UdreHorizontalAlignment.START,
            paddingHorizontalPt = tokens.spacing.cardPaddingHorizontalPt,
            paddingTopPt = tokens.spacing.cardPaddingVerticalPt,
            paddingBottomPt = tokens.spacing.cardPaddingVerticalPt,
            splittable = true,
            backgroundArgb = tokens.theme.cardBackground,
            borderArgb = tokens.theme.cardBorder,
            cornerRadiusPt = tokens.radiusAndStroke.cardRadiusPt
        )
    }
}

/**
 * Component #18: SignatureSection
 * Authorized / Prepared / Received signature slots. Embeds real saved signature from `CompanyBrandingHelper`
 * when present and never fabricates fake signatures; collapses when `appearance.showSignatureArea == false`.
 */
data class UdreSignatureSlot(
    val labelBn: String,
    val labelEn: String,
    val subLabel: String? = null,
    val embedAuthorizedSignature: Boolean = false
)

object SignatureSection {

    fun buildNode(
        context: Context?,
        branding: UdreResolvedBranding,
        slots: List<UdreSignatureSlot>,
        tokens: UdreMasterTokens,
        id: String = "signature_section"
    ): UdreAtomicBlockNode {
        if (!tokens.appearance.showSignatureArea || slots.isEmpty()) {
            return UdreAtomicBlockNode(id = id, heightPt = 0f, isEmpty = true)
        }
        val h = 52f
        return UdreAtomicBlockNode(id = id, heightPt = h) { canvas, rect, t ->
            val ctx = context ?: return@UdreAtomicBlockNode
            drawInRect(ctx, canvas, rect, branding, slots, t)
        }
    }

    internal fun drawInRect(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        branding: UdreResolvedBranding,
        slots: List<UdreSignatureSlot>,
        tokens: UdreMasterTokens
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val count = slots.size
        val gap = 22f
        val slotW = ((rect.width() - gap * (count - 1)) / count).coerceAtLeast(70f)
        val lineY = rect.top + rect.height() - 18f
        val lang = tokens.effectiveLanguage

        val lblP = UdreTypography.textPaint(context, tokens.typography.metaValuePt, tokens.theme.textPrimary, UdreFontWeight.SEMI_BOLD)
        val subP = UdreTypography.textPaint(context, tokens.typography.tableCellSubPt, tokens.theme.textMuted, UdreFontWeight.REGULAR)

        slots.forEachIndexed { idx, slot ->
            val left = rect.left + idx * (slotW + gap)
            val right = left + slotW

            // Embed ONLY real user-drawn signature from Settings (never fabricated!)
            val sigBmp = branding.signatureBitmap
            if (slot.embedAuthorizedSignature && sigBmp != null && !sigBmp.isRecycled && sigBmp.width > 0 && sigBmp.height > 0) {
                val maxSigH = (lineY - rect.top - 4f).coerceIn(14f, 28f)
                val aspect = sigBmp.width.toFloat() / sigBmp.height.toFloat()
                var drawH = maxSigH
                var drawW = drawH * aspect
                val maxSigW = (slotW - 12f).coerceAtLeast(36f)
                if (drawW > maxSigW) {
                    drawW = maxSigW
                    drawH = (drawW / aspect).coerceAtLeast(10f)
                }
                val sLeft = left + (slotW - drawW) / 2f
                canvas.drawBitmap(
                    sigBmp,
                    Rect(0, 0, sigBmp.width, sigBmp.height),
                    RectF(sLeft, lineY - drawH - 2f, sLeft + drawW, lineY - 2f),
                    paint
                )
            }

            paint.color = tokens.theme.dividerColor
            paint.strokeWidth = tokens.radiusAndStroke.signatureLineStrokePt
            canvas.drawLine(left + 6f, lineY, right - 6f, lineY, paint)

            val label = UdreLocalizer.text(slot.labelBn, slot.labelEn, lang)
            UdreTypography.drawFittedSingleLine(canvas, label, (left + right) / 2f, lineY + 10f, slotW - 4f, lblP, Paint.Align.CENTER, tokens.typography.minReadableFloorPt)
            if (!slot.subLabel.isNullOrBlank()) {
                UdreTypography.drawFittedSingleLine(canvas, slot.subLabel, (left + right) / 2f, lineY + 18f, slotW - 4f, subP, Paint.Align.CENTER, tokens.typography.minReadableFloorPt)
            }
        }
    }
}

/**
 * Component #19: QRBarcodeSection
 * Real offline vector QR (via [QrCodeGenerator.generateQrMatrix]) & Code128 Barcode (via [BarcodeGenerator]).
 * Strictly collapses if payload is blank or disabled by [UdreMandatoryFieldPolicy.shouldShowQrOrBarcode].
 */
data class UdreQrBarcodeData(
    val qrPayload: String? = null,
    val qrCaptionBn: String = "যাচাই স্ক্যান",
    val qrCaptionEn: String = "Scan Verify",
    val barcodePayload: String? = null
)

object QRBarcodeSection {

    fun buildCombinedWithSignatureNode(
        context: Context?,
        branding: UdreResolvedBranding,
        qrData: UdreQrBarcodeData?,
        signatureSlots: List<UdreSignatureSlot>,
        tokens: UdreMasterTokens,
        id: String = "qr_and_signature_row"
    ): UdreAtomicBlockNode {
        val activeQr = qrData?.takeIf {
            (!it.qrPayload.isNullOrBlank() || !it.barcodePayload.isNullOrBlank()) &&
                UdreMandatoryFieldPolicy.shouldShowQrOrBarcode(tokens.documentFamily, tokens.appearance)
        }
        val allowSig = tokens.appearance.showSignatureArea && signatureSlots.isNotEmpty()

        if (activeQr == null && !allowSig) {
            return UdreAtomicBlockNode(id = id, heightPt = 0f, isEmpty = true)
        }
        val heightPt = max(if (activeQr != null) 68f else 0f, if (allowSig) 56f else 0f)

        return UdreAtomicBlockNode(id = id, heightPt = heightPt) { canvas, rect, t ->
            val ctx = context ?: return@UdreAtomicBlockNode
            if (activeQr != null && allowSig) {
                val qrBoxW = if (!activeQr.barcodePayload.isNullOrBlank() && activeQr.qrPayload.isNullOrBlank()) 170f else 98f
                val qrRect = RectF(rect.left, rect.top, rect.left + qrBoxW, rect.bottom)
                val sigRect = RectF(qrRect.right + 16f, rect.top, rect.right, rect.bottom)
                drawQrOrBarcode(ctx, canvas, qrRect, activeQr, t)
                SignatureSection.drawInRect(ctx, canvas, sigRect, branding, signatureSlots, t)
            } else if (activeQr != null) {
                drawQrOrBarcode(ctx, canvas, rect, activeQr, t)
            } else {
                SignatureSection.drawInRect(ctx, canvas, rect, branding, signatureSlots, t)
            }
        }
    }

    fun drawQrOrBarcode(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        data: UdreQrBarcodeData,
        tokens: UdreMasterTokens
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val lang = tokens.effectiveLanguage

        val qrText = data.qrPayload?.trim()?.takeIf { it.isNotEmpty() }
        if (qrText != null) {
            val matrix = QrCodeGenerator.generateQrMatrix(qrText)
            val size = matrix.size.coerceAtLeast(1)
            val qrSide = (rect.height() - 16f).coerceIn(36f, 54f).coerceAtMost(rect.width() - 8f)
            val qrLeft = rect.left + (rect.width() - qrSide) / 2f
            val qrTop = rect.top + 2f

            // White quiet zone frame
            paint.style = Paint.Style.FILL
            paint.color = tokens.theme.pageBackground
            canvas.drawRoundRect(RectF(qrLeft - 3f, qrTop - 3f, qrLeft + qrSide + 3f, qrTop + qrSide + 3f), 3f, 3f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = tokens.radiusAndStroke.hairlineStrokePt
            paint.color = tokens.theme.cardBorder
            canvas.drawRoundRect(RectF(qrLeft - 3f, qrTop - 3f, qrLeft + qrSide + 3f, qrTop + qrSide + 3f), 3f, 3f, paint)

            // Vector-crisp QR modules
            paint.style = Paint.Style.FILL
            paint.color = tokens.theme.textPrimary
            val cell = qrSide / size.toFloat()
            for (r in 0 until size) {
                for (c in 0 until size) {
                    if (matrix[r][c]) {
                        canvas.drawRect(
                            qrLeft + c * cell,
                            qrTop + r * cell,
                            qrLeft + (c + 1) * cell + 0.15f,
                            qrTop + (r + 1) * cell + 0.15f,
                            paint
                        )
                    }
                }
            }

            val capP = UdreTypography.textPaint(context, tokens.typography.tableCellSubPt, tokens.theme.textSecondary, UdreFontWeight.MEDIUM)
            UdreTypography.drawFittedSingleLine(
                canvas, UdreLocalizer.text(data.qrCaptionBn, data.qrCaptionEn, lang),
                rect.centerX(), qrTop + qrSide + 11f, rect.width(), capP, Paint.Align.CENTER, tokens.typography.minReadableFloorPt
            )
            return
        }

        val barText = data.barcodePayload?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val bmp = runCatching {
            BarcodeGenerator.generateBarcodeBitmap(content = barText, width = 480, height = 120, includeText = true)
        }.getOrNull() ?: return
        try {
            val destW = rect.width().coerceAtMost(180f)
            val destH = (rect.height() - 6f).coerceIn(28f, 48f)
            val left = rect.left + (rect.width() - destW) / 2f
            val top = rect.top + (rect.height() - destH) / 2f
            canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), RectF(left, top, left + destW, top + destH), paint)
        } finally {
            if (!bmp.isRecycled) bmp.recycle()
        }
    }
}
