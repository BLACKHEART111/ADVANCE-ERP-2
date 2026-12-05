package com.pocketdev.advance_erp.core.pdf.udre.templates

import android.content.Context
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.components.ContinuationPageHeader
import com.pocketdev.advance_erp.core.pdf.udre.components.UniversalDocumentFooter
import com.pocketdev.advance_erp.core.pdf.udre.components.UniversalDocumentHeader
import com.pocketdev.advance_erp.core.pdf.udre.components.UniversalHeaderSpec
import com.pocketdev.advance_erp.core.pdf.udre.components.WatermarkComponent
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreLayoutNode

/**
 * Shared chrome wiring for all 6 UDRE Master Layout Templates (A–F).
 * Centralizes Page-1 header, compact continuation header, footer with exact `Page X of Y`,
 * and optional translucent diagonal watermark so no template duplicates page-chrome code.
 */
internal object UdreTemplateChrome {

    fun buildRequest(
        context: Context?,
        branding: UdreResolvedBranding,
        headerSpec: UniversalHeaderSpec,
        tokens: UdreMasterTokens,
        nodes: List<UdreLayoutNode>,
        generatedAtMs: Long,
        footerLeftCaption: String? = null,
        watermarkText: String? = null,
        watermarkIsDanger: Boolean = false
    ): UdreDocumentLayoutRequest {
        val page1HeaderH = UniversalDocumentHeader.heightFor(tokens, compact = headerSpec.compact)
        return UdreDocumentLayoutRequest(
            tokens = tokens,
            page1HeaderHeightPt = page1HeaderH,
            drawPage1Header = { canvas, rect, t ->
                val ctx = context ?: return@UdreDocumentLayoutRequest
                UniversalDocumentHeader.draw(
                    context = ctx,
                    canvas = canvas,
                    rect = rect,
                    branding = branding,
                    spec = headerSpec,
                    tokens = t
                )
            },
            continuationHeaderHeightPt = tokens.spacing.continuationHeaderHeightPt,
            drawContinuationHeader = { canvas, rect, t, pageNo, totalPages ->
                val ctx = context ?: return@UdreDocumentLayoutRequest
                ContinuationPageHeader.draw(
                    context = ctx,
                    canvas = canvas,
                    rect = rect,
                    companyName = branding.companyName,
                    titleBn = headerSpec.titleBn,
                    titleEn = headerSpec.titleEn,
                    documentNumber = headerSpec.documentNumber,
                    pageNumber = pageNo,
                    totalPages = totalPages,
                    tokens = t
                )
            },
            drawFooter = { canvas, rect, t, pageNo, totalPages ->
                val ctx = context ?: return@UdreDocumentLayoutRequest
                UniversalDocumentFooter.draw(
                    context = ctx,
                    canvas = canvas,
                    rect = rect,
                    pageNumber = pageNo,
                    totalPages = totalPages,
                    generatedAtMs = generatedAtMs,
                    leftCaption = footerLeftCaption,
                    tokens = t
                )
            },
            drawWatermark = watermarkText?.trim()?.takeIf { it.isNotEmpty() }?.let { wmText ->
                { canvas, pageRect, t ->
                    val ctx = context ?: return@let
                    WatermarkComponent.draw(
                        context = ctx,
                        canvas = canvas,
                        pageRect = pageRect,
                        text = wmText,
                        tokens = t,
                        isDangerTone = watermarkIsDanger
                    )
                }
            },
            nodes = nodes
        )
    }
}
