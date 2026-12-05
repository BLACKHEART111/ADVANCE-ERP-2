package com.pocketdev.advance_erp.core.pdf.udre.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.pocketdev.advance_erp.core.pdf.udre.UdreFontWeight
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdreSemanticPair
import com.pocketdev.advance_erp.core.pdf.udre.UdreTypography
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreAtomicBlockNode
import kotlin.math.ceil
import kotlin.math.max

/**
 * Component #15: StatusIndicator
 * Semantic rounded pill badge pairing border, soft background, dot indicator, and high-contrast foreground.
 */
object StatusIndicator {

    fun drawInRect(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        label: String,
        pair: UdreSemanticPair,
        tokens: UdreMasterTokens
    ) {
        if (label.isBlank()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.FILL
        paint.color = pair.background
        canvas.drawRoundRect(rect, tokens.radiusAndStroke.badgeRadiusPt, tokens.radiusAndStroke.badgeRadiusPt, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = tokens.radiusAndStroke.hairlineStrokePt
        paint.color = pair.border
        canvas.drawRoundRect(rect, tokens.radiusAndStroke.badgeRadiusPt, tokens.radiusAndStroke.badgeRadiusPt, paint)
        paint.style = Paint.Style.FILL

        val tp = UdreTypography.textPaint(
            context = context,
            sizePt = tokens.typography.badgePt,
            color = pair.foreground,
            weight = UdreFontWeight.BOLD
        )
        val fm = tp.fontMetrics
        val baseY = rect.top + (rect.height() - (fm.descent + fm.ascent)) / 2f
        UdreTypography.drawFittedSingleLine(
            canvas, label, rect.centerX(), baseY,
            rect.width() - 8f, tp, Paint.Align.CENTER, tokens.typography.minReadableFloorPt
        )
    }
}

/**
 * Component #4: PartyInformationSection
 * Compact customer/supplier/party information model & drawers (zero oversized profile icons).
 */
data class PartyInfoData(
    val sectionTitleBn: String,
    val sectionTitleEn: String,
    val partyName: String,
    val partyCode: String? = null,
    val contactPerson: String? = null,
    val phone: String? = null,
    val address: String? = null,
    val extraLine: String? = null
)

object PartyInformationSection {

    /**
     * Ultra-compact 1-row strip designed for Template B (Ledger & Statements) so Page-1 top height
     * stays strictly within the 20–25% usable height budget while preserving all mandatory party details.
     */
    fun buildCompactStripNode(
        context: Context?,
        party: PartyInfoData,
        dateRangeText: String?,
        tokens: UdreMasterTokens,
        id: String = "party_compact_strip"
    ): UdreAtomicBlockNode {
        val h = 28f
        return UdreAtomicBlockNode(
            id = id,
            heightPt = h,
            isPage1TopMetaBlock = true
        ) { canvas, rect, t ->
            val ctx = context ?: return@UdreAtomicBlockNode
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.style = Paint.Style.FILL
            paint.color = t.theme.cardBackground
            canvas.drawRoundRect(rect, t.radiusAndStroke.kpiRadiusPt, t.radiusAndStroke.kpiRadiusPt, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = t.radiusAndStroke.hairlineStrokePt
            paint.color = t.theme.cardBorder
            canvas.drawRoundRect(rect, t.radiusAndStroke.kpiRadiusPt, t.radiusAndStroke.kpiRadiusPt, paint)
            paint.style = Paint.Style.FILL

            val padH = t.spacing.cardPaddingHorizontalPt
            val nameParts = buildList {
                add(party.partyName)
                if (!party.partyCode.isNullOrBlank()) add("(${party.partyCode})")
            }.joinToString(" ")
            val subParts = buildList {
                if (!party.phone.isNullOrBlank()) add(party.phone)
                if (!party.address.isNullOrBlank()) add(party.address)
                if (!party.extraLine.isNullOrBlank()) add(party.extraLine)
            }.joinToString("  •  ")

            val rightW = if (dateRangeText.isNullOrBlank()) 0f else rect.width() * 0.34f
            val leftW = (rect.width() - padH * 2f - rightW - if (rightW > 0f) 10f else 0f).coerceAtLeast(120f)

            val np = UdreTypography.textPaint(ctx, t.typography.summaryLabelPt, t.theme.primaryDeep, UdreFontWeight.BOLD)
            val sp = UdreTypography.textPaint(ctx, t.typography.metaLabelPt, t.theme.textSecondary, UdreFontWeight.REGULAR)
            UdreTypography.drawFittedSingleLine(canvas, nameParts, rect.left + padH, rect.top + 11.5f, leftW, np, Paint.Align.LEFT, t.typography.minReadableFloorPt)
            if (subParts.isNotBlank()) {
                UdreTypography.drawFittedSingleLine(canvas, subParts, rect.left + padH, rect.top + 22.5f, leftW, sp, Paint.Align.LEFT, t.typography.minReadableFloorPt)
            }
            if (!dateRangeText.isNullOrBlank()) {
                val dp = UdreTypography.textPaint(ctx, t.typography.metaValuePt, t.theme.primary, UdreFontWeight.SEMI_BOLD)
                UdreTypography.drawFittedSingleLine(canvas, dateRangeText, rect.right - padH, rect.centerY() + 3f, rightW, dp, Paint.Align.RIGHT, t.typography.minReadableFloorPt)
            }
        }
    }

    internal fun measureCardHeight(party: PartyInfoData, tokens: UdreMasterTokens): Float {
        val lineCount = 1 +
            (if (!party.partyCode.isNullOrBlank() || !party.contactPerson.isNullOrBlank()) 1 else 0) +
            (if (!party.phone.isNullOrBlank()) 1 else 0) +
            (if (!party.address.isNullOrBlank()) 1 else 0) +
            (if (!party.extraLine.isNullOrBlank()) 1 else 0)
        return tokens.spacing.cardPaddingVerticalPt * 2f + 14f + lineCount * 11.5f
    }

    internal fun drawInCard(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        party: PartyInfoData,
        tokens: UdreMasterTokens
    ) {
        drawRoundedCardFrame(canvas, rect, tokens)
        val padH = tokens.spacing.cardPaddingHorizontalPt
        val padV = tokens.spacing.cardPaddingVerticalPt
        val innerW = (rect.width() - padH * 2f).coerceAtLeast(60f)
        val lang = tokens.effectiveLanguage

        var y = rect.top + padV + 9f
        val hdrP = UdreTypography.textPaint(context, tokens.typography.metaLabelPt, tokens.theme.primary, UdreFontWeight.BOLD)
        UdreTypography.drawFittedSingleLine(
            canvas, UdreLocalizer.text(party.sectionTitleBn, party.sectionTitleEn, lang).uppercase(),
            rect.left + padH, y, innerW, hdrP, Paint.Align.LEFT, tokens.typography.minReadableFloorPt
        )
        y += 12.5f

        val nameP = UdreTypography.textPaint(context, tokens.typography.summaryLabelPt, tokens.theme.textPrimary, UdreFontWeight.BOLD)
        UdreTypography.drawFittedSingleLine(canvas, party.partyName, rect.left + padH, y, innerW, nameP, Paint.Align.LEFT, tokens.typography.minReadableFloorPt)
        y += 11.5f

        val infoP = UdreTypography.textPaint(context, tokens.typography.metaLabelPt, tokens.theme.textSecondary, UdreFontWeight.REGULAR)
        val codeAndAttn = listOfNotNull(
            party.partyCode?.takeIf { it.isNotBlank() }?.let { "${UdreLocalizer.text("কোড", "Code", lang)}: $it" },
            party.contactPerson?.takeIf { it.isNotBlank() }?.let { "${UdreLocalizer.text("প্রতিনিধি", "Attn", lang)}: $it" }
        ).joinToString("  •  ")
        if (codeAndAttn.isNotBlank()) {
            UdreTypography.drawFittedSingleLine(canvas, codeAndAttn, rect.left + padH, y, innerW, infoP, Paint.Align.LEFT, tokens.typography.minReadableFloorPt)
            y += 11f
        }
        party.phone?.takeIf { it.isNotBlank() }?.let {
            UdreTypography.drawFittedSingleLine(canvas, "${UdreLocalizer.text("মোবাইল", "Phone", lang)}: $it", rect.left + padH, y, innerW, infoP, Paint.Align.LEFT, tokens.typography.minReadableFloorPt)
            y += 11f
        }
        party.address?.takeIf { it.isNotBlank() }?.let {
            UdreTypography.drawFittedSingleLine(canvas, it, rect.left + padH, y, innerW, infoP, Paint.Align.LEFT, tokens.typography.minReadableFloorPt)
            y += 11f
        }
        party.extraLine?.takeIf { it.isNotBlank() }?.let {
            UdreTypography.drawFittedSingleLine(canvas, it, rect.left + padH, y, innerW, infoP, Paint.Align.LEFT, tokens.typography.minReadableFloorPt)
        }
    }
}

/**
 * Component #5: ReportMetadataSection
 * Structured key-value document/report metadata block + paired side-by-side layout builder with [PartyInformationSection].
 */
data class MetadataRowItem(
    val labelBn: String,
    val labelEn: String,
    val value: String,
    val valueColorArgb: Int? = null,
    val isBold: Boolean = false
)

data class ReportMetadataData(
    val sectionTitleBn: String,
    val sectionTitleEn: String,
    val rows: List<MetadataRowItem>,
    val statusText: String? = null,
    val statusPair: UdreSemanticPair? = null
)

object ReportMetadataSection {

    fun buildSideBySideWithPartyNode(
        context: Context?,
        party: PartyInfoData?,
        metadata: ReportMetadataData,
        tokens: UdreMasterTokens,
        id: String = "party_and_metadata_pair"
    ): UdreAtomicBlockNode {
        val visibleRows = metadata.rows.filter { it.value.isNotBlank() }
        if (party == null && visibleRows.isEmpty() && metadata.statusText.isNullOrBlank()) {
            return UdreAtomicBlockNode(id = id, heightPt = 0f, isEmpty = true)
        }
        val metaH = measureMetaHeight(visibleRows.size, !metadata.statusText.isNullOrBlank(), tokens)
        val partyH = party?.let { PartyInformationSection.measureCardHeight(it, tokens) } ?: 0f
        val totalH = max(metaH, partyH).coerceAtLeast(48f)

        return UdreAtomicBlockNode(
            id = id,
            heightPt = totalH,
            isPage1TopMetaBlock = true
        ) { canvas, rect, t ->
            val ctx = context ?: return@UdreAtomicBlockNode
            if (party == null) {
                drawMetaCard(ctx, canvas, rect, metadata.copy(rows = visibleRows), t)
            } else {
                val gap = t.spacing.kpiGapPt + 2f
                val leftW = (rect.width() - gap) * 0.52f
                val leftRect = RectF(rect.left, rect.top, rect.left + leftW, rect.bottom)
                val rightRect = RectF(leftRect.right + gap, rect.top, rect.right, rect.bottom)
                PartyInformationSection.drawInCard(ctx, canvas, leftRect, party, t)
                drawMetaCard(ctx, canvas, rightRect, metadata.copy(rows = visibleRows), t)
            }
        }
    }

    private fun measureMetaHeight(rowCount: Int, hasStatus: Boolean, tokens: UdreMasterTokens): Float {
        val lines = rowCount + if (hasStatus) 1 else 0
        return tokens.spacing.cardPaddingVerticalPt * 2f + 14f + lines * 11.5f
    }

    private fun drawMetaCard(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        metadata: ReportMetadataData,
        tokens: UdreMasterTokens
    ) {
        drawRoundedCardFrame(canvas, rect, tokens)
        val padH = tokens.spacing.cardPaddingHorizontalPt
        val padV = tokens.spacing.cardPaddingVerticalPt
        val innerW = (rect.width() - padH * 2f).coerceAtLeast(60f)
        val lang = tokens.effectiveLanguage

        var y = rect.top + padV + 9f
        val hdrP = UdreTypography.textPaint(context, tokens.typography.metaLabelPt, tokens.theme.primary, UdreFontWeight.BOLD)
        UdreTypography.drawFittedSingleLine(
            canvas, UdreLocalizer.text(metadata.sectionTitleBn, metadata.sectionTitleEn, lang).uppercase(),
            rect.left + padH, y, innerW, hdrP, Paint.Align.LEFT, tokens.typography.minReadableFloorPt
        )
        y += 12.5f

        val lblP = UdreTypography.textPaint(context, tokens.typography.metaLabelPt, tokens.theme.textSecondary, UdreFontWeight.REGULAR)
        metadata.rows.forEach { row ->
            val lbl = UdreLocalizer.text(row.labelBn, row.labelEn, lang)
            val valP = UdreTypography.textPaint(
                context = context,
                sizePt = tokens.typography.metaValuePt,
                color = row.valueColorArgb ?: tokens.theme.textPrimary,
                weight = if (row.isBold) UdreFontWeight.BOLD else UdreFontWeight.MEDIUM,
                tabularNumbers = true
            )
            UdreTypography.drawFittedSingleLine(canvas, lbl, rect.left + padH, y, innerW * 0.46f, lblP, Paint.Align.LEFT, tokens.typography.minReadableFloorPt)
            UdreTypography.drawFittedSingleLine(canvas, row.value, rect.right - padH, y, innerW * 0.54f, valP, Paint.Align.RIGHT, tokens.typography.minReadableFloorPt)
            y += 11.5f
        }

        if (!metadata.statusText.isNullOrBlank() && metadata.statusPair != null) {
            UdreTypography.drawFittedSingleLine(
                canvas, UdreLocalizer.text("অবস্থা", "Status", lang),
                rect.left + padH, y, innerW * 0.42f, lblP, Paint.Align.LEFT, tokens.typography.minReadableFloorPt
            )
            val pillW = (innerW * 0.52f).coerceIn(58f, 110f)
            val pillRect = RectF(rect.right - padH - pillW, y - 9.5f, rect.right - padH, y + 3f)
            StatusIndicator.drawInRect(context, canvas, pillRect, metadata.statusText, metadata.statusPair, tokens)
        }
    }
}

/**
 * Component #6: DateRangeSection
 * Crisp theme-tinted pill/bar displaying the active reporting date range and optional filter summary.
 */
object DateRangeSection {

    fun buildNode(
        context: Context?,
        startMs: Long?,
        endMs: Long?,
        filterTags: List<String> = emptyList(),
        tokens: UdreMasterTokens,
        id: String = "date_range_bar"
    ): UdreAtomicBlockNode {
        val lang = tokens.effectiveLanguage
        val rangeLabel = "${UdreLocalizer.text("সময়কাল", "Period", lang)}: ${UdreFormatters.formatDateRange(startMs, endMs, lang)}"
        val cleanTags = filterTags.filter { it.isNotBlank() }
        val h = 20f
        return UdreAtomicBlockNode(
            id = id,
            heightPt = h,
            isPage1TopMetaBlock = true
        ) { canvas, rect, t ->
            val ctx = context ?: return@UdreAtomicBlockNode
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.style = Paint.Style.FILL
            paint.color = t.theme.cardAltBackground
            canvas.drawRoundRect(rect, t.radiusAndStroke.badgeRadiusPt, t.radiusAndStroke.badgeRadiusPt, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = t.radiusAndStroke.hairlineStrokePt
            paint.color = t.theme.cardBorder
            canvas.drawRoundRect(rect, t.radiusAndStroke.badgeRadiusPt, t.radiusAndStroke.badgeRadiusPt, paint)
            paint.style = Paint.Style.FILL

            val padH = t.spacing.cardPaddingHorizontalPt
            val lp = UdreTypography.textPaint(ctx, t.typography.metaValuePt, t.theme.primaryDeep, UdreFontWeight.SEMI_BOLD)
            val rp = UdreTypography.textPaint(ctx, t.typography.metaLabelPt, t.theme.textSecondary, UdreFontWeight.REGULAR)
            val baseY = rect.centerY() + 2.8f
            val rightText = cleanTags.joinToString("  •  ")
            if (rightText.isBlank()) {
                UdreTypography.drawFittedSingleLine(canvas, rangeLabel, rect.left + padH, baseY, rect.width() - padH * 2f, lp, Paint.Align.LEFT, t.typography.minReadableFloorPt)
            } else {
                UdreTypography.drawFittedSingleLine(canvas, rangeLabel, rect.left + padH, baseY, rect.width() * 0.48f, lp, Paint.Align.LEFT, t.typography.minReadableFloorPt)
                UdreTypography.drawFittedSingleLine(canvas, rightText, rect.right - padH, baseY, rect.width() * 0.48f, rp, Paint.Align.RIGHT, t.typography.minReadableFloorPt)
            }
        }
    }
}

/**
 * Component #7: CompactFinancialKPICards
 * Single-row compact KPI strip (up to 5 cards in one crisp row; wraps cleanly into 2 balanced rows if > 5).
 */
data class UdreKpiCardItem(
    val labelBn: String,
    val labelEn: String,
    val valueText: String,
    val subText: String? = null,
    val semanticPair: UdreSemanticPair
)

object CompactFinancialKPICards {

    fun buildNode(
        context: Context?,
        items: List<UdreKpiCardItem>,
        tokens: UdreMasterTokens,
        id: String = "compact_kpi_cards",
        maxPerRow: Int = 5
    ): UdreAtomicBlockNode {
        if (items.isEmpty()) {
            return UdreAtomicBlockNode(id = id, heightPt = 0f, isEmpty = true)
        }
        val cols = when {
            items.size <= maxPerRow -> items.size
            else -> ceil(items.size / 2.0).toInt().coerceAtMost(maxPerRow)
        }
        val rowCount = ceil(items.size.toDouble() / cols).toInt()
        val hasSub = items.any { !it.subText.isNullOrBlank() }
        val cardH = tokens.spacing.kpiCardHeightPt + if (hasSub) 6f else 0f
        val gap = tokens.spacing.kpiGapPt
        val totalH = rowCount * cardH + (rowCount - 1) * gap

        return UdreAtomicBlockNode(
            id = id,
            heightPt = totalH,
            isPage1TopMetaBlock = true
        ) { canvas, rect, t ->
            val ctx = context ?: return@UdreAtomicBlockNode
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val lang = t.effectiveLanguage
            for (r in 0 until rowCount) {
                val start = r * cols
                val end = (start + cols).coerceAtMost(items.size)
                val slice = items.subList(start, end)
                val rowCols = slice.size
                val cardW = (rect.width() - gap * (rowCols - 1)) / rowCols
                val top = rect.top + r * (cardH + gap)

                slice.forEachIndexed { cIdx, item ->
                    val left = rect.left + cIdx * (cardW + gap)
                    val box = RectF(left, top, left + cardW, top + cardH)
                    paint.style = Paint.Style.FILL
                    paint.color = item.semanticPair.background
                    canvas.drawRoundRect(box, t.radiusAndStroke.kpiRadiusPt, t.radiusAndStroke.kpiRadiusPt, paint)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = t.radiusAndStroke.hairlineStrokePt
                    paint.color = item.semanticPair.border
                    canvas.drawRoundRect(box, t.radiusAndStroke.kpiRadiusPt, t.radiusAndStroke.kpiRadiusPt, paint)
                    paint.style = Paint.Style.FILL

                    val pad = 6f
                    val maxW = (cardW - pad * 2f).coerceAtLeast(24f)
                    val lblP = UdreTypography.textPaint(ctx, t.typography.kpiLabelPt, item.semanticPair.foreground, UdreFontWeight.MEDIUM)
                    val valP = UdreTypography.textPaint(ctx, t.typography.kpiValuePt, item.semanticPair.foreground, UdreFontWeight.BOLD, tabularNumbers = true)

                    val lblText = UdreLocalizer.text(item.labelBn, item.labelEn, lang)
                    val lblY = top + cardH * if (hasSub) 0.28f else 0.38f
                    val valY = top + cardH * if (hasSub) 0.64f else 0.80f
                    UdreTypography.drawFittedSingleLine(canvas, lblText, left + pad, lblY, maxW, lblP, Paint.Align.LEFT, t.typography.minReadableFloorPt)
                    UdreTypography.drawFittedSingleLine(canvas, item.valueText, left + pad, valY, maxW, valP, Paint.Align.LEFT, t.typography.minReadableFloorPt)

                    if (!item.subText.isNullOrBlank()) {
                        val subP = UdreTypography.textPaint(ctx, t.typography.tableCellSubPt, t.theme.textSecondary, UdreFontWeight.REGULAR)
                        UdreTypography.drawFittedSingleLine(canvas, item.subText, left + pad, top + cardH * 0.90f, maxW, subP, Paint.Align.LEFT, t.typography.minReadableFloorPt)
                    }
                }
            }
        }
    }
}

/**
 * Component #13: OutstandingBalanceCard
 * Prominent Closing Balance / Total Due / Advance Credit highlight banner.
 */
data class OutstandingBalanceData(
    val titleBn: String,
    val titleEn: String,
    val amountText: String,
    val subtitle: String? = null,
    val statusText: String? = null,
    val semanticPair: UdreSemanticPair
)

object OutstandingBalanceCard {

    fun buildNode(
        context: Context?,
        data: OutstandingBalanceData,
        tokens: UdreMasterTokens,
        id: String = "outstanding_balance_card"
    ): UdreAtomicBlockNode {
        val h = if (!data.subtitle.isNullOrBlank()) 46f else 38f
        return UdreAtomicBlockNode(id = id, heightPt = h) { canvas, rect, t ->
            val ctx = context ?: return@UdreAtomicBlockNode
            drawInRect(ctx, canvas, rect, data, t)
        }
    }

    internal fun drawInRect(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        data: OutstandingBalanceData,
        tokens: UdreMasterTokens
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.FILL
        paint.color = data.semanticPair.background
        canvas.drawRoundRect(rect, tokens.radiusAndStroke.cardRadiusPt, tokens.radiusAndStroke.cardRadiusPt, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = tokens.radiusAndStroke.emphasisStrokePt
        paint.color = data.semanticPair.border
        canvas.drawRoundRect(rect, tokens.radiusAndStroke.cardRadiusPt, tokens.radiusAndStroke.cardRadiusPt, paint)

        // Crisp left semantic accent bar
        paint.style = Paint.Style.FILL
        paint.color = data.semanticPair.foreground
        canvas.drawRoundRect(RectF(rect.left, rect.top, rect.left + 4f, rect.bottom), 2f, 2f, paint)

        val padH = tokens.spacing.cardPaddingHorizontalPt + 4f
        val lang = tokens.effectiveLanguage
        val title = UdreLocalizer.text(data.titleBn, data.titleEn, lang)

        val tp = UdreTypography.textPaint(context, tokens.typography.summaryTotalPt, data.semanticPair.foreground, UdreFontWeight.BOLD)
        val sp = UdreTypography.textPaint(context, tokens.typography.metaLabelPt, tokens.theme.textSecondary, UdreFontWeight.REGULAR)
        val ap = UdreTypography.textPaint(context, tokens.typography.heroBalancePt, data.semanticPair.foreground, UdreFontWeight.BOLD, tabularNumbers = true)

        val hasSub = !data.subtitle.isNullOrBlank()
        val innerFullW = (rect.width() - padH * 2f).coerceAtLeast(80f)

        if (rect.width() < 300f) {
            // Side-by-side compact card layout: stack Title -> Hero Amount -> Subtitle so nothing ellipsizes
            UdreTypography.drawFittedSingleLine(
                canvas, title, rect.left + padH,
                rect.top + rect.height() * 0.26f,
                innerFullW, tp, Paint.Align.LEFT, tokens.typography.minReadableFloorPt
            )
            UdreTypography.drawFittedSingleLine(
                canvas, data.amountText, rect.left + padH,
                rect.top + rect.height() * if (hasSub) 0.58f else 0.66f,
                innerFullW, ap, Paint.Align.LEFT, tokens.typography.minReadableFloorPt
            )
            if (hasSub) {
                UdreTypography.drawFittedSingleLine(
                    canvas, data.subtitle.orEmpty(), rect.left + padH,
                    rect.top + rect.height() * 0.84f,
                    innerFullW, sp, Paint.Align.LEFT, tokens.typography.minReadableFloorPt
                )
            }
        } else {
            // Full-width executive banner layout: generous 66% width for title/subtitle + 32% right-aligned amount
            val amountReserveW = (innerFullW * 0.32f).coerceIn(96f, 165f)
            val leftMaxW = (innerFullW - amountReserveW - 10f).coerceAtLeast(120f)
            UdreTypography.drawFittedSingleLine(
                canvas, title, rect.left + padH,
                rect.top + rect.height() * if (hasSub) 0.42f else 0.58f,
                leftMaxW, tp, Paint.Align.LEFT, tokens.typography.minReadableFloorPt
            )
            if (hasSub) {
                UdreTypography.drawFittedSingleLine(
                    canvas, data.subtitle.orEmpty(), rect.left + padH,
                    rect.top + rect.height() * 0.76f,
                    leftMaxW, sp, Paint.Align.LEFT, tokens.typography.minReadableFloorPt
                )
            }
            UdreTypography.drawFittedSingleLine(
                canvas, data.amountText, rect.right - padH,
                rect.top + rect.height() * 0.60f,
                amountReserveW, ap, Paint.Align.RIGHT, tokens.typography.minReadableFloorPt
            )
        }
    }
}

/**
 * Component #12: FinancialSummarySection
 * Presentation-only summary card (subtotal, discount, additional charges, returns, net total, paid, due).
 * Zero independent accounting calculations — displays pre-validated domain amounts verbatim.
 */
data class FinancialSummaryRow(
    val labelBn: String,
    val labelEn: String,
    val valueText: String,
    val valueColorArgb: Int? = null,
    val isEmphasizedTotal: Boolean = false
)

object FinancialSummarySection {

    fun buildNode(
        context: Context?,
        titleBn: String,
        titleEn: String,
        rows: List<FinancialSummaryRow>,
        sideBalanceCard: OutstandingBalanceData? = null,
        tokens: UdreMasterTokens,
        id: String = "financial_summary_section"
    ): UdreAtomicBlockNode {
        if (rows.isEmpty() && sideBalanceCard == null) {
            return UdreAtomicBlockNode(id = id, heightPt = 0f, isEmpty = true)
        }
        val rowH = 14f
        val summaryH = if (rows.isEmpty()) 0f else tokens.spacing.cardPaddingVerticalPt * 2f + 16f + rows.size * rowH
        val totalH = max(summaryH, if (sideBalanceCard != null) (if (rows.isEmpty()) 46f else 58f) else 0f)

        return UdreAtomicBlockNode(id = id, heightPt = totalH) { canvas, rect, t ->
            val ctx = context ?: return@UdreAtomicBlockNode
            when {
                sideBalanceCard == null -> drawSummaryCard(ctx, canvas, rect, titleBn, titleEn, rows, t)
                rows.isEmpty() -> OutstandingBalanceCard.drawInRect(ctx, canvas, rect, sideBalanceCard, t)
                else -> {
                    val gap = t.spacing.kpiGapPt + 2f
                    val leftW = (rect.width() - gap) * 0.56f
                    val leftRect = RectF(rect.left, rect.top, rect.left + leftW, rect.bottom)
                    val rightRect = RectF(leftRect.right + gap, rect.top, rect.right, rect.bottom)
                    drawSummaryCard(ctx, canvas, leftRect, titleBn, titleEn, rows, t)
                    OutstandingBalanceCard.drawInRect(ctx, canvas, rightRect, sideBalanceCard, t)
                }
            }
        }
    }

    private fun drawSummaryCard(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        titleBn: String,
        titleEn: String,
        rows: List<FinancialSummaryRow>,
        tokens: UdreMasterTokens
    ) {
        drawRoundedCardFrame(canvas, rect, tokens)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val padH = tokens.spacing.cardPaddingHorizontalPt
        val padV = tokens.spacing.cardPaddingVerticalPt
        val innerW = (rect.width() - padH * 2f).coerceAtLeast(60f)
        val lang = tokens.effectiveLanguage

        var y = rect.top + padV + 9f
        val hdrP = UdreTypography.textPaint(context, tokens.typography.metaLabelPt, tokens.theme.primary, UdreFontWeight.BOLD)
        UdreTypography.drawFittedSingleLine(
            canvas, UdreLocalizer.text(titleBn, titleEn, lang).uppercase(),
            rect.left + padH, y, innerW, hdrP, Paint.Align.LEFT, tokens.typography.minReadableFloorPt
        )
        y += 14f

        rows.forEach { row ->
            if (row.isEmphasizedTotal) {
                paint.color = tokens.theme.dividerColor
                paint.strokeWidth = tokens.radiusAndStroke.hairlineStrokePt
                canvas.drawLine(rect.left + padH, y - 10.5f, rect.right - padH, y - 10.5f, paint)
            }
            val lblP = UdreTypography.textPaint(
                context = context,
                sizePt = if (row.isEmphasizedTotal) tokens.typography.summaryTotalPt else tokens.typography.summaryLabelPt,
                color = if (row.isEmphasizedTotal) tokens.theme.primaryDeep else tokens.theme.textSecondary,
                weight = if (row.isEmphasizedTotal) UdreFontWeight.BOLD else UdreFontWeight.REGULAR
            )
            val valP = UdreTypography.textPaint(
                context = context,
                sizePt = if (row.isEmphasizedTotal) tokens.typography.summaryTotalPt else tokens.typography.summaryLabelPt,
                color = row.valueColorArgb ?: if (row.isEmphasizedTotal) tokens.theme.primaryDeep else tokens.theme.textPrimary,
                weight = if (row.isEmphasizedTotal) UdreFontWeight.BOLD else UdreFontWeight.SEMI_BOLD,
                tabularNumbers = true
            )
            val lbl = UdreLocalizer.text(row.labelBn, row.labelEn, lang)
            UdreTypography.drawFittedSingleLine(canvas, lbl, rect.left + padH, y, innerW * 0.56f, lblP, Paint.Align.LEFT, tokens.typography.minReadableFloorPt)
            UdreTypography.drawFittedSingleLine(canvas, row.valueText, rect.right - padH, y, innerW * 0.44f, valP, Paint.Align.RIGHT, tokens.typography.minReadableFloorPt)
            y += 14f
        }
    }
}

/**
 * Component #14: PaymentDetailsSection
 * Structured payment method, bank/cash account, transaction reference, FX conversion & remarks card.
 */
data class PaymentDetailsData(
    val paymentMethod: String,
    val accountName: String? = null,
    val transactionRef: String? = null,
    val paymentDateText: String? = null,
    val fxSummaryText: String? = null,
    val cashTenderedText: String? = null,
    val changeReturnedText: String? = null
)

object PaymentDetailsSection {

    fun buildNode(
        context: Context?,
        details: PaymentDetailsData,
        tokens: UdreMasterTokens,
        id: String = "payment_details_section"
    ): UdreAtomicBlockNode {
        val rows = buildList {
            if (details.paymentMethod.isNotBlank()) add(MetadataRowItem("পেমেন্ট মাধ্যম", "Payment Method", details.paymentMethod, isBold = true))
            details.accountName?.takeIf { it.isNotBlank() }?.let { add(MetadataRowItem("অ্যাকাউন্ট / ব্যাংক", "Account / Bank", it)) }
            details.transactionRef?.takeIf { it.isNotBlank() }?.let { add(MetadataRowItem("ট্রানজ্যাকশন রেফ", "Transaction Ref", it)) }
            details.paymentDateText?.takeIf { it.isNotBlank() }?.let { add(MetadataRowItem("পরিশোধের তারিখ", "Payment Date", it)) }
            details.fxSummaryText?.takeIf { it.isNotBlank() }?.let { add(MetadataRowItem("বৈদেশিক মুদ্রা / হার", "FX Conversion", it)) }
            details.cashTenderedText?.takeIf { it.isNotBlank() }?.let { add(MetadataRowItem("গৃহীত নগদ", "Cash Tendered", it)) }
            details.changeReturnedText?.takeIf { it.isNotBlank() }?.let { add(MetadataRowItem("ফেরত টাকা", "Change Returned", it)) }
        }
        return ReportMetadataSection.buildSideBySideWithPartyNode(
            context = context,
            party = null,
            metadata = ReportMetadataData(
                sectionTitleBn = "পেমেন্ট বিবরণ",
                sectionTitleEn = "Payment Details",
                rows = rows
            ),
            tokens = tokens,
            id = id
        )
    }
}

internal fun drawRoundedCardFrame(canvas: Canvas, rect: RectF, tokens: UdreMasterTokens) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.style = Paint.Style.FILL
    paint.color = tokens.theme.cardBackground
    canvas.drawRoundRect(rect, tokens.radiusAndStroke.cardRadiusPt, tokens.radiusAndStroke.cardRadiusPt, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = tokens.radiusAndStroke.hairlineStrokePt
    paint.color = tokens.theme.cardBorder
    canvas.drawRoundRect(rect, tokens.radiusAndStroke.cardRadiusPt, tokens.radiusAndStroke.cardRadiusPt, paint)
}
