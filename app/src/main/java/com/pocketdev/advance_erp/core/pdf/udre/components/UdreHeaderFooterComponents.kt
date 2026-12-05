package com.pocketdev.advance_erp.core.pdf.udre.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.UdreFontWeight
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.UdreSemanticPair
import com.pocketdev.advance_erp.core.pdf.udre.UdreTypography
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreAtomicBlockNode
import com.pocketdev.advance_erp.core.theme.DocumentThemePalette

/**
 * Component #3: CompanyBrandingSection
 * Renders aspect-ratio-preserving company logo, mandatory company name, tagline, and contact line.
 */
object CompanyBrandingSection {

    fun drawInHeader(
        context: Context,
        canvas: Canvas,
        branding: UdreResolvedBranding,
        headerRect: RectF,
        leftStartX: Float,
        maxRightX: Float,
        tokens: UdreMasterTokens,
        compact: Boolean = false
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var textX = leftStartX
        val logo = branding.logoBitmap
        if (branding.showLogo && logo != null && !logo.isRecycled && logo.width > 0 && logo.height > 0) {
            val logoH = if (compact) {
                (headerRect.height() - 18f).coerceIn(18f, 24f)
            } else {
                (headerRect.height() - 22f).coerceIn(22f, 32f)
            }
            val aspect = logo.width.toFloat() / logo.height.toFloat()
            val logoW = (logoH * aspect).coerceIn(18f, if (compact) 56f else 74f)
            val logoTop = headerRect.top + (headerRect.height() - logoH) / 2f
            canvas.drawBitmap(
                logo,
                Rect(0, 0, logo.width, logo.height),
                RectF(leftStartX, logoTop, leftStartX + logoW, logoTop + logoH),
                paint
            )
            textX = leftStartX + logoW + 8f
        }

        val availW = (maxRightX - textX).coerceAtLeast(80f)
        val ty = tokens.typography
        val theme = tokens.theme
        val namePaint = UdreTypography.textPaint(
            context = context,
            sizePt = if (compact) (ty.companyNamePt - 1.2f).coerceAtLeast(10f) else ty.companyNamePt,
            color = theme.onHeaderPrimary,
            weight = UdreFontWeight.BOLD
        )
        val subPaint = UdreTypography.textPaint(
            context = context,
            sizePt = ty.metaLabelPt,
            color = theme.onHeaderSecondary,
            weight = UdreFontWeight.REGULAR
        )

        val contactParts = buildList {
            if (branding.phone.isNotBlank()) add(branding.phone)
            if (branding.binOrTaxNumber.isNotBlank()) add("BIN: ${branding.binOrTaxNumber}")
            if (!compact && branding.address.isNotBlank()) add(branding.address)
        }.joinToString("  •  ")

        if (compact) {
            UdreTypography.drawFittedSingleLine(
                canvas, branding.companyName, textX, headerRect.top + headerRect.height() * 0.44f,
                availW, namePaint, Paint.Align.LEFT, ty.minReadableFloorPt
            )
            if (contactParts.isNotBlank()) {
                UdreTypography.drawFittedSingleLine(
                    canvas, contactParts, textX, headerRect.top + headerRect.height() * 0.78f,
                    availW, subPaint, Paint.Align.LEFT, ty.minReadableFloorPt
                )
            }
        } else {
            val hasTagline = branding.tagline.isNotBlank()
            val nameY = headerRect.top + headerRect.height() * if (hasTagline) 0.34f else 0.43f
            UdreTypography.drawFittedSingleLine(
                canvas, branding.companyName, textX, nameY,
                availW, namePaint, Paint.Align.LEFT, ty.minReadableFloorPt
            )
            if (hasTagline) {
                UdreTypography.drawFittedSingleLine(
                    canvas, branding.tagline, textX, headerRect.top + headerRect.height() * 0.58f,
                    availW, subPaint, Paint.Align.LEFT, ty.minReadableFloorPt
                )
            }
            if (contactParts.isNotBlank()) {
                UdreTypography.drawFittedSingleLine(
                    canvas, contactParts, textX, headerRect.top + headerRect.height() * 0.82f,
                    availW, subPaint, Paint.Align.LEFT, ty.minReadableFloorPt
                )
            }
        }
    }

    /** Optional compact contact strip below the main banner (auto-collapses if all contact fields are empty). */
    fun buildContactStripNode(
        context: Context?,
        branding: UdreResolvedBranding,
        tokens: UdreMasterTokens,
        id: String = "company_contact_strip"
    ): UdreAtomicBlockNode {
        val parts = buildList {
            if (branding.address.isNotBlank()) add(branding.address)
            if (branding.phone.isNotBlank()) add(branding.phone)
            if (branding.website.isNotBlank()) add(branding.website)
            if (branding.email.isNotBlank()) add(branding.email)
            if (branding.binOrTaxNumber.isNotBlank()) add("BIN: ${branding.binOrTaxNumber}")
        }
        if (parts.isEmpty()) {
            return UdreAtomicBlockNode(id = id, heightPt = 0f, isEmpty = true)
        }
        val text = parts.joinToString("   |   ")
        return UdreAtomicBlockNode(
            id = id,
            heightPt = 18f,
            isPage1TopMetaBlock = true
        ) { canvas, rect, t ->
            val ctx = context ?: return@UdreAtomicBlockNode
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = t.theme.cardBackground
            canvas.drawRoundRect(rect, t.radiusAndStroke.badgeRadiusPt, t.radiusAndStroke.badgeRadiusPt, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = t.radiusAndStroke.hairlineStrokePt
            paint.color = t.theme.cardBorder
            canvas.drawRoundRect(rect, t.radiusAndStroke.badgeRadiusPt, t.radiusAndStroke.badgeRadiusPt, paint)
            paint.style = Paint.Style.FILL

            val tp = UdreTypography.textPaint(ctx, t.typography.metaLabelPt, t.theme.textSecondary, UdreFontWeight.REGULAR)
            UdreTypography.drawFittedSingleLine(
                canvas, text, rect.centerX(), rect.centerY() + 2.8f,
                rect.width() - 12f, tp, Paint.Align.CENTER, t.typography.minReadableFloorPt
            )
        }
    }
}

/**
 * Component #1: UniversalDocumentHeader
 * Theme-synchronized executive Page-1 banner supporting full and compact (Template B) heights
 * with strict collision prevention between left company branding and right document title/badges.
 */
data class UniversalHeaderSpec(
    val titleBn: String,
    val titleEn: String,
    val documentNumber: String? = null,
    val subtitle: String? = null,
    val statusText: String? = null,
    val statusPair: UdreSemanticPair? = null,
    val compact: Boolean = false
)

object UniversalDocumentHeader {

    fun heightFor(tokens: UdreMasterTokens, compact: Boolean): Float {
        if (tokens.pageProfile.isContinuousRoll) return 46f
        val base = if (compact) {
            (tokens.spacing.headerBannerMaxHeightPt * 0.78f).coerceIn(44f, 54f)
        } else {
            tokens.spacing.headerBannerMaxHeightPt.coerceIn(58f, 82f)
        }
        return base + tokens.radiusAndStroke.accentStripHeightPt
    }

    fun draw(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        branding: UdreResolvedBranding,
        spec: UniversalHeaderSpec,
        tokens: UdreMasterTokens
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val theme = tokens.theme
        val ty = tokens.typography
        val rs = tokens.radiusAndStroke
        val marginX = tokens.spacing.pageMarginHorizontalPt
        val lang = tokens.effectiveLanguage
        val titleText = UdreLocalizer.text(spec.titleBn, spec.titleEn, lang)

        if (tokens.pageProfile.isContinuousRoll) {
            val cp = UdreTypography.textPaint(context, ty.companyNamePt, theme.textPrimary, UdreFontWeight.BOLD)
            val tp = UdreTypography.textPaint(context, ty.metaLabelPt, theme.textSecondary, UdreFontWeight.REGULAR)
            UdreTypography.drawFittedSingleLine(canvas, branding.companyName, rect.centerX(), rect.top + 13f, rect.width() - 12f, cp, Paint.Align.CENTER, ty.minReadableFloorPt)
            UdreTypography.drawFittedSingleLine(canvas, titleText, rect.centerX(), rect.top + 26f, rect.width() - 12f, tp, Paint.Align.CENTER, ty.minReadableFloorPt)
            val meta = listOfNotNull(spec.documentNumber, spec.subtitle).joinToString(" • ")
            if (meta.isNotBlank()) {
                UdreTypography.drawFittedSingleLine(canvas, meta, rect.centerX(), rect.top + 38f, rect.width() - 12f, tp, Paint.Align.CENTER, ty.minReadableFloorPt)
            }
            return
        }

        val stripH = rs.accentStripHeightPt
        val bannerRect = RectF(rect.left, rect.top, rect.right, rect.bottom - stripH)

        paint.shader = LinearGradient(
            bannerRect.left, bannerRect.top, bannerRect.right, bannerRect.bottom,
            theme.headerGradientStart, theme.headerGradientEnd,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(bannerRect, paint)
        paint.shader = null

        // Dual accent divider strip directly beneath banner
        val midX = rect.left + rect.width() * 0.56f
        paint.color = theme.headerAccentStripStart
        canvas.drawRect(rect.left, bannerRect.bottom, midX, rect.bottom, paint)
        paint.color = theme.headerAccentStripEnd
        canvas.drawRect(midX, bannerRect.bottom, rect.right, rect.bottom, paint)

        val usableW = (rect.width() - marginX * 2f).coerceAtLeast(200f)
        val rightReserveW = usableW * 0.41f
        val leftMaxRightX = rect.right - marginX - rightReserveW - 12f

        CompanyBrandingSection.drawInHeader(
            context = context,
            canvas = canvas,
            branding = branding,
            headerRect = bannerRect,
            leftStartX = rect.left + marginX,
            maxRightX = leftMaxRightX,
            tokens = tokens,
            compact = spec.compact
        )

        val rightAnchorX = rect.right - marginX
        val titlePaint = UdreTypography.textPaint(
            context = context,
            sizePt = if (spec.compact) (ty.documentTitlePt - 1.5f).coerceAtLeast(10.5f) else ty.documentTitlePt,
            color = theme.onHeaderPrimary,
            weight = UdreFontWeight.BOLD
        )
        val subPaint = UdreTypography.textPaint(
            context = context,
            sizePt = ty.badgePt,
            color = theme.accentBright,
            weight = UdreFontWeight.SEMI_BOLD
        )

        val hasDocNo = !spec.documentNumber.isNullOrBlank()
        val hasSub = !spec.subtitle.isNullOrBlank()
        val hasStatusPill = !spec.statusText.isNullOrBlank() && spec.statusPair != null && !spec.compact && !hasSub
        val titleY = bannerRect.top + bannerRect.height() * when {
            spec.compact -> 0.44f
            hasDocNo && (hasSub || hasStatusPill) -> 0.30f
            hasDocNo || hasSub || hasStatusPill -> 0.42f
            else -> 0.56f
        }
        UdreTypography.drawFittedSingleLine(
            canvas, titleText, rightAnchorX, titleY,
            rightReserveW, titlePaint, Paint.Align.RIGHT, ty.minReadableFloorPt
        )

        if (hasDocNo) {
            val docNoText = spec.documentNumber.orEmpty()
            val docNoY = bannerRect.top + bannerRect.height() * when {
                spec.compact -> 0.78f
                hasStatusPill -> 0.56f
                hasSub -> 0.60f
                else -> 0.75f
            }
            UdreTypography.drawFittedSingleLine(
                canvas, docNoText, rightAnchorX, docNoY,
                rightReserveW, subPaint, Paint.Align.RIGHT, ty.minReadableFloorPt
            )
        }

        if (hasSub && !spec.compact) {
            val mutedPaint = UdreTypography.textPaint(context, ty.metaLabelPt, theme.onHeaderSecondary, UdreFontWeight.REGULAR)
            UdreTypography.drawFittedSingleLine(
                canvas, spec.subtitle.orEmpty(), rightAnchorX, bannerRect.top + bannerRect.height() * 0.84f,
                rightReserveW, mutedPaint, Paint.Align.RIGHT, ty.minReadableFloorPt
            )
        }

        val statusPair = spec.statusPair
        if (hasStatusPill && statusPair != null) {
            val pillH = 13f
            val pillW = 78f.coerceAtMost(rightReserveW)
            val pillRect = RectF(rightAnchorX - pillW, bannerRect.bottom - pillH - 4.5f, rightAnchorX, bannerRect.bottom - 4.5f)
            StatusIndicator.drawInRect(context, canvas, pillRect, spec.statusText.orEmpty(), statusPair, tokens)
        }
    }
}

/**
 * Component #21: PageNumberComponent
 * Standardized localized `Page X of Y` text renderer using Phase 2 [UdreFormatters.formatPageNumber].
 */
object PageNumberComponent {

    fun draw(
        context: Context,
        canvas: Canvas,
        pageNumber: Int,
        totalPages: Int,
        anchorRightX: Float,
        baselineY: Float,
        maxWidthPt: Float,
        colorArgb: Int,
        tokens: UdreMasterTokens
    ) {
        val text = UdreFormatters.formatPageNumber(pageNumber, totalPages, tokens.effectiveLanguage)
        val tp = UdreTypography.textPaint(
            context = context,
            sizePt = tokens.typography.footerPt,
            color = colorArgb,
            weight = UdreFontWeight.MEDIUM,
            tabularNumbers = true
        )
        UdreTypography.drawFittedSingleLine(
            canvas, text, anchorRightX, baselineY,
            maxWidthPt, tp, Paint.Align.RIGHT, tokens.typography.minReadableFloorPt
        )
    }
}

/**
 * Component #22: ContinuationPageHeader
 * Compact header rendered automatically on Page 2..N so long reports preserve context without wasting vertical space.
 */
object ContinuationPageHeader {

    fun draw(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        companyName: String,
        titleBn: String,
        titleEn: String,
        documentNumber: String?,
        pageNumber: Int,
        totalPages: Int,
        tokens: UdreMasterTokens
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val theme = tokens.theme
        val marginX = tokens.spacing.pageMarginHorizontalPt
        val lang = tokens.effectiveLanguage

        paint.color = theme.cardAltBackground
        canvas.drawRect(rect, paint)
        paint.color = theme.primary
        canvas.drawRect(rect.left, rect.bottom - 1.5f, rect.right, rect.bottom, paint)

        val title = UdreLocalizer.text(titleBn, titleEn, lang)
        val leftText = buildList {
            add(companyName)
            add(title)
            if (!documentNumber.isNullOrBlank()) add(documentNumber)
        }.joinToString("  •  ")

        val lp = UdreTypography.textPaint(
            context = context,
            sizePt = (tokens.typography.sectionTitlePt - 0.5f).coerceAtLeast(8f),
            color = theme.primaryDeep,
            weight = UdreFontWeight.BOLD
        )
        val fm = lp.fontMetrics
        val baseY = rect.top + (rect.height() - (fm.descent + fm.ascent)) / 2f
        val pageReserveW = 135f
        val leftMaxW = (rect.width() - marginX * 2f - pageReserveW - 10f).coerceAtLeast(120f)
        UdreTypography.drawFittedSingleLine(
            canvas, leftText, rect.left + marginX, baseY,
            leftMaxW, lp, Paint.Align.LEFT, tokens.typography.minReadableFloorPt
        )

        PageNumberComponent.draw(
            context = context,
            canvas = canvas,
            pageNumber = pageNumber,
            totalPages = totalPages,
            anchorRightX = rect.right - marginX,
            baselineY = baseY,
            maxWidthPt = pageReserveW,
            colorArgb = theme.textSecondary,
            tokens = tokens
        )
    }
}

/**
 * Component #2: UniversalDocumentFooter
 * Print-friendly themed footer band with left brand caption, center generation timestamp, and exact `Page X of Y`.
 */
object UniversalDocumentFooter {

    fun draw(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        pageNumber: Int,
        totalPages: Int,
        generatedAtMs: Long,
        leftCaption: String? = null,
        tokens: UdreMasterTokens
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val theme = tokens.theme
        val ty = tokens.typography
        val marginX = tokens.spacing.pageMarginHorizontalPt
        val lang = tokens.effectiveLanguage

        if (tokens.pageProfile.isContinuousRoll) {
            val tp = UdreTypography.textPaint(context, ty.footerPt, theme.textSecondary, UdreFontWeight.MEDIUM)
            val thanks = UdreLocalizer.text("ধন্যবাদ, আবার আসবেন!", "Thank you for your business!", lang)
            UdreTypography.drawFittedSingleLine(canvas, thanks, rect.centerX(), rect.centerY() + 2.5f, rect.width() - 12f, tp, Paint.Align.CENTER, ty.minReadableFloorPt)
            return
        }

        paint.shader = LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            theme.footerGradientStart, theme.footerGradientEnd,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(rect, paint)
        paint.shader = null

        val fp = UdreTypography.textPaint(context, ty.footerPt, theme.onFooterBand, UdreFontWeight.MEDIUM)
        val fm = fp.fontMetrics
        val baseY = rect.top + (rect.height() - (fm.descent + fm.ascent)) / 2f
        val leftText = leftCaption?.takeIf { it.isNotBlank() } ?: "Powered by ADVANCE ERP"
        val timestampText = "${UdreLocalizer.text("তৈরি", "Generated", lang)}: ${UdreFormatters.formatDateTime(generatedAtMs, lang)}"

        val usableW = (rect.width() - marginX * 2f).coerceAtLeast(200f)
        UdreTypography.drawFittedSingleLine(
            canvas, leftText, rect.left + marginX, baseY,
            usableW * 0.34f, fp, Paint.Align.LEFT, ty.minReadableFloorPt
        )
        UdreTypography.drawFittedSingleLine(
            canvas, timestampText, rect.centerX(), baseY,
            usableW * 0.38f, fp, Paint.Align.CENTER, ty.minReadableFloorPt
        )
        PageNumberComponent.draw(
            context = context,
            canvas = canvas,
            pageNumber = pageNumber,
            totalPages = totalPages,
            anchorRightX = rect.right - marginX,
            baselineY = baseY,
            maxWidthPt = usableW * 0.28f,
            colorArgb = theme.onFooterBand,
            tokens = tokens
        )
    }
}

/**
 * Component #20: WatermarkComponent
 * Subtle diagonal translucent watermark (`CANCELLED`, `DRAFT`, `PAID`, `DUPLICATE`, `CONFIDENTIAL`)
 * rendered behind page content without impairing tabular readability.
 */
object WatermarkComponent {

    fun draw(
        context: Context,
        canvas: Canvas,
        pageRect: RectF,
        text: String?,
        tokens: UdreMasterTokens,
        isDangerTone: Boolean = false
    ) {
        val label = text?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val baseColor = if (isDangerTone) tokens.theme.semantic.dangerRed.foreground else tokens.theme.primary
        val watermarkColor = DocumentThemePalette.withAlpha(baseColor, 24)
        val tp = UdreTypography.textPaint(
            context = context,
            sizePt = tokens.typography.watermarkPt,
            color = watermarkColor,
            weight = UdreFontWeight.BOLD
        )
        canvas.save()
        canvas.translate(pageRect.centerX(), pageRect.centerY())
        canvas.rotate(-34f)
        tp.textAlign = Paint.Align.CENTER
        canvas.drawText(label.uppercase(), 0f, 0f, tp)
        canvas.restore()
    }
}
