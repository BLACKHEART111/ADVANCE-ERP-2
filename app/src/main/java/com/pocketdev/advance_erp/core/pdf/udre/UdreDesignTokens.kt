package com.pocketdev.advance_erp.core.pdf.udre

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import com.pocketdev.advance_erp.R
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.CompanyBrandingHelper
import com.pocketdev.advance_erp.data.entity.BusinessProfile

/**
 * Spacing, margin, height, and budget tokens in PostScript points (`pt` at 72 DPI),
 * scaled by [PdfLayoutDensity] and [UdrePageProfile].
 */
@Immutable
data class UdreSpacingTokens(
    val density: PdfLayoutDensity,
    val pageProfile: UdrePageProfile,
    val pageMarginHorizontalPt: Float,
    val pageMarginTopPt: Float,
    val pageMarginBottomPt: Float,
    val usableWidthPt: Float,
    val usableHeightPt: Float,
    val sectionGapPt: Float,
    val cardPaddingHorizontalPt: Float,
    val cardPaddingVerticalPt: Float,
    val kpiGapPt: Float,
    val kpiCardHeightPt: Float,
    val tableHeaderHeightPt: Float,
    val tableRowMinHeightPt: Float,
    val tableCellPaddingHorizontalPt: Float,
    val tableCellPaddingVerticalPt: Float,
    val headerBannerMaxHeightPt: Float,
    val continuationHeaderHeightPt: Float,
    val footerHeightPt: Float,
    val ledgerPage1TopMaxRatio: Float = 0.24f
) {
    /** Maximum height budget for Page-1 top branding + party + summary block on Template B ledgers. */
    val ledgerPage1TopBudgetPt: Float
        get() = usableHeightPt * ledgerPage1TopMaxRatio

    companion object {
        fun forDensityAndProfile(
            density: PdfLayoutDensity,
            profile: UdrePageProfile
        ): UdreSpacingTokens {
            if (profile.isContinuousRoll) {
                val marginH = 8f
                val usableW = (profile.widthPt - marginH * 2f).coerceAtLeast(120f)
                return UdreSpacingTokens(
                    density = density,
                    pageProfile = profile,
                    pageMarginHorizontalPt = marginH,
                    pageMarginTopPt = 10f,
                    pageMarginBottomPt = 10f,
                    usableWidthPt = usableW,
                    usableHeightPt = Float.MAX_VALUE,
                    sectionGapPt = 6f,
                    cardPaddingHorizontalPt = 4f,
                    cardPaddingVerticalPt = 4f,
                    kpiGapPt = 4f,
                    kpiCardHeightPt = 28f,
                    tableHeaderHeightPt = 16f,
                    tableRowMinHeightPt = 18f,
                    tableCellPaddingHorizontalPt = 3f,
                    tableCellPaddingVerticalPt = 3f,
                    headerBannerMaxHeightPt = 64f,
                    continuationHeaderHeightPt = 24f,
                    footerHeightPt = 36f
                )
            }

            if (profile == UdrePageProfile.LABEL_THERMAL_50X30) {
                return UdreSpacingTokens(
                    density = density,
                    pageProfile = profile,
                    pageMarginHorizontalPt = 4f,
                    pageMarginTopPt = 4f,
                    pageMarginBottomPt = 4f,
                    usableWidthPt = (profile.widthPt - 8f).coerceAtLeast(100f),
                    usableHeightPt = (profile.heightPt - 8f).coerceAtLeast(60f),
                    sectionGapPt = 2f,
                    cardPaddingHorizontalPt = 3f,
                    cardPaddingVerticalPt = 2f,
                    kpiGapPt = 2f,
                    kpiCardHeightPt = 14f,
                    tableHeaderHeightPt = 12f,
                    tableRowMinHeightPt = 12f,
                    tableCellPaddingHorizontalPt = 2f,
                    tableCellPaddingVerticalPt = 1.5f,
                    headerBannerMaxHeightPt = 18f,
                    continuationHeaderHeightPt = 14f,
                    footerHeightPt = 12f
                )
            }

            val marginH: Float
            val marginTop: Float
            val marginBottom: Float
            val sectionGap: Float
            val cardPadH: Float
            val cardPadV: Float
            val kpiGap: Float
            val kpiH: Float
            val tblHeaderH: Float
            val tblRowMinH: Float
            val cellPadH: Float
            val cellPadV: Float
            val bannerMaxH: Float
            val contHeaderH: Float
            val footerH: Float

            when (density) {
                PdfLayoutDensity.COMPACT -> {
                    marginH = 22f
                    marginTop = 18f
                    marginBottom = 18f
                    sectionGap = 7f
                    cardPadH = 8f
                    cardPadV = 6f
                    kpiGap = 6f
                    kpiH = 34f
                    tblHeaderH = 20f
                    tblRowMinH = 18f
                    cellPadH = 5f
                    cellPadV = 3.5f
                    bannerMaxH = 58f
                    contHeaderH = 30f
                    footerH = 24f
                }

                PdfLayoutDensity.STANDARD -> {
                    marginH = 26f
                    marginTop = 22f
                    marginBottom = 22f
                    sectionGap = 10f
                    cardPadH = 10f
                    cardPadV = 8f
                    kpiGap = 8f
                    kpiH = 40f
                    tblHeaderH = 23f
                    tblRowMinH = 22f
                    cellPadH = 6f
                    cellPadV = 4.5f
                    bannerMaxH = 74f
                    contHeaderH = 34f
                    footerH = 28f
                }

                PdfLayoutDensity.SPACIOUS -> {
                    marginH = 30f
                    marginTop = 26f
                    marginBottom = 26f
                    sectionGap = 13f
                    cardPadH = 12f
                    cardPadV = 10f
                    kpiGap = 10f
                    kpiH = 46f
                    tblHeaderH = 26f
                    tblRowMinH = 25f
                    cellPadH = 7.5f
                    cellPadV = 6f
                    bannerMaxH = 88f
                    contHeaderH = 38f
                    footerH = 32f
                }
            }

            val pageW = profile.widthPt.toFloat()
            val pageH = profile.heightPt.toFloat()
            return UdreSpacingTokens(
                density = density,
                pageProfile = profile,
                pageMarginHorizontalPt = marginH,
                pageMarginTopPt = marginTop,
                pageMarginBottomPt = marginBottom,
                usableWidthPt = (pageW - marginH * 2f).coerceAtLeast(200f),
                usableHeightPt = (pageH - marginTop - marginBottom - footerH).coerceAtLeast(300f),
                sectionGapPt = sectionGap,
                cardPaddingHorizontalPt = cardPadH,
                cardPaddingVerticalPt = cardPadV,
                kpiGapPt = kpiGap,
                kpiCardHeightPt = kpiH,
                tableHeaderHeightPt = tblHeaderH,
                tableRowMinHeightPt = tblRowMinH,
                tableCellPaddingHorizontalPt = cellPadH,
                tableCellPaddingVerticalPt = cellPadV,
                headerBannerMaxHeightPt = bannerMaxH,
                continuationHeaderHeightPt = contHeaderH,
                footerHeightPt = footerH
            )
        }
    }
}

/**
 * Corner radii, border strokes, divider weights, and thumbnail geometry tokens.
 */
@Immutable
data class UdreRadiusAndStrokeTokens(
    val cardRadiusPt: Float = 6f,
    val kpiRadiusPt: Float = 5f,
    val badgeRadiusPt: Float = 4f,
    val tableRadiusPt: Float = 4f,
    val thumbnailSizePt: Float = 26f,
    val thumbnailRadiusPt: Float = 3f,
    val hairlineStrokePt: Float = 0.55f,
    val borderStrokePt: Float = 0.85f,
    val emphasisStrokePt: Float = 1.25f,
    val accentStripHeightPt: Float = 3f,
    val signatureLineStrokePt: Float = 0.9f
)

/**
 * Print-calibrated typography scale (in points) with strict readability floor enforcement.
 */
@Immutable
data class UdreTypographyScale(
    val minReadableFloorPt: Float,
    val companyNamePt: Float,
    val documentTitlePt: Float,
    val sectionTitlePt: Float,
    val kpiLabelPt: Float,
    val kpiValuePt: Float,
    val heroBalancePt: Float,
    val tableHeaderPt: Float,
    val tableCellPt: Float,
    val tableCellSubPt: Float,
    val summaryLabelPt: Float,
    val summaryTotalPt: Float,
    val metaLabelPt: Float,
    val metaValuePt: Float,
    val badgePt: Float,
    val footerPt: Float,
    val watermarkPt: Float = 42f
) {
    companion object {
        fun forDensityAndProfile(
            density: PdfLayoutDensity,
            profile: UdrePageProfile
        ): UdreTypographyScale {
            if (profile.isContinuousRoll) {
                return UdreTypographyScale(
                    minReadableFloorPt = 6.5f,
                    companyNamePt = if (profile == UdrePageProfile.THERMAL_58MM) 10f else 11.5f,
                    documentTitlePt = 8.5f,
                    sectionTitlePt = 8.0f,
                    kpiLabelPt = 7.0f,
                    kpiValuePt = 8.5f,
                    heroBalancePt = 10.5f,
                    tableHeaderPt = 7.5f,
                    tableCellPt = 7.8f,
                    tableCellSubPt = 6.8f,
                    summaryLabelPt = 8.0f,
                    summaryTotalPt = 9.5f,
                    metaLabelPt = 7.0f,
                    metaValuePt = 7.5f,
                    badgePt = 6.8f,
                    footerPt = 6.8f,
                    watermarkPt = 18f
                )
            }

            if (profile == UdrePageProfile.LABEL_THERMAL_50X30) {
                return UdreTypographyScale(
                    minReadableFloorPt = 6.5f,
                    companyNamePt = 6.5f,
                    documentTitlePt = 7.5f,
                    sectionTitlePt = 7.0f,
                    kpiLabelPt = 6.5f,
                    kpiValuePt = 8.5f,
                    heroBalancePt = 9.5f,
                    tableHeaderPt = 6.5f,
                    tableCellPt = 6.8f,
                    tableCellSubPt = 6.5f,
                    summaryLabelPt = 6.5f,
                    summaryTotalPt = 8.5f,
                    metaLabelPt = 6.5f,
                    metaValuePt = 6.8f,
                    badgePt = 6.5f,
                    footerPt = 6.5f,
                    watermarkPt = 12f
                )
            }

            return when (density) {
                PdfLayoutDensity.COMPACT -> UdreTypographyScale(
                    minReadableFloorPt = 6.8f,
                    companyNamePt = 12.5f,
                    documentTitlePt = 13.0f,
                    sectionTitlePt = 9.2f,
                    kpiLabelPt = 7.2f,
                    kpiValuePt = 9.6f,
                    heroBalancePt = 13.5f,
                    tableHeaderPt = 7.6f,
                    tableCellPt = 7.6f,
                    tableCellSubPt = 6.8f,
                    summaryLabelPt = 8.2f,
                    summaryTotalPt = 9.8f,
                    metaLabelPt = 7.3f,
                    metaValuePt = 7.8f,
                    badgePt = 7.2f,
                    footerPt = 7.0f
                )

                PdfLayoutDensity.STANDARD -> UdreTypographyScale(
                    minReadableFloorPt = 7.0f,
                    companyNamePt = 13.5f,
                    documentTitlePt = 14.5f,
                    sectionTitlePt = 10.0f,
                    kpiLabelPt = 7.6f,
                    kpiValuePt = 10.5f,
                    heroBalancePt = 14.5f,
                    tableHeaderPt = 8.1f,
                    tableCellPt = 8.2f,
                    tableCellSubPt = 7.1f,
                    summaryLabelPt = 8.8f,
                    summaryTotalPt = 10.6f,
                    metaLabelPt = 7.7f,
                    metaValuePt = 8.2f,
                    badgePt = 7.5f,
                    footerPt = 7.3f
                )

                PdfLayoutDensity.SPACIOUS -> UdreTypographyScale(
                    minReadableFloorPt = 7.2f,
                    companyNamePt = 14.5f,
                    documentTitlePt = 15.5f,
                    sectionTitlePt = 10.8f,
                    kpiLabelPt = 8.0f,
                    kpiValuePt = 11.2f,
                    heroBalancePt = 15.5f,
                    tableHeaderPt = 8.6f,
                    tableCellPt = 8.8f,
                    tableCellSubPt = 7.5f,
                    summaryLabelPt = 9.4f,
                    summaryTotalPt = 11.2f,
                    metaLabelPt = 8.1f,
                    metaValuePt = 8.6f,
                    badgePt = 7.8f,
                    footerPt = 7.6f
                )
            }
        }
    }
}

/**
 * Vector icon sizing tokens used in PDF headers, KPI cards, and status badges.
 */
@Immutable
data class UdreIconTokens(
    val sectionIconSizePt: Float = 10f,
    val badgeIconSizePt: Float = 8.5f,
    val kpiIconSizePt: Float = 11f,
    val contactIconSizePt: Float = 8.5f,
    val iconStrokePt: Float = 1.1f
)

/**
 * Centralized table rendering & numeric alignment policy.
 */
@Immutable
data class UdreTableStyleTokens(
    val rightAlignNumericColumns: Boolean = true,
    val useZebraStriping: Boolean = true,
    val showVerticalColumnDividers: Boolean = false,
    val repeatHeaderOnContinuationPages: Boolean = true,
    val highlightTotalRows: Boolean = true,
    val strikethroughCancelledRows: Boolean = true,
    val headerFillMode: UdreTableHeaderFill = UdreTableHeaderFill.THEME_GRADIENT
)

enum class UdreTableHeaderFill {
    THEME_GRADIENT,
    SOLID_PRIMARY,
    LIGHT_TINTED
}

/**
 * Resolved business identity metadata (always preserves mandatory company name).
 */
data class UdreResolvedBranding(
    val companyName: String,
    val phone: String,
    val address: String,
    val binOrTaxNumber: String,
    val email: String,
    val website: String,
    val tagline: String,
    val showLogo: Boolean,
    val showSignature: Boolean,
    val logoBitmap: Bitmap? = null,
    val signatureBitmap: Bitmap? = null
) {
    fun recycleBitmaps() {
        logoBitmap?.let { if (!it.isRecycled) it.recycle() }
        signatureBitmap?.let { if (!it.isRecycled) it.recycle() }
    }
}

/**
 * Resolves company branding details and optional logo/signature bitmaps centrally.
 */
object UdreBrandingResolver {
    fun resolve(
        context: Context?,
        businessProfile: BusinessProfile?,
        appearance: PdfAppearancePreferences,
        loadBitmaps: Boolean = context != null
    ): UdreResolvedBranding {
        val companyName = businessProfile?.companyName?.trim()?.takeIf { it.isNotEmpty() } ?: "ADVANCE ERP"
        val logoBitmap = if (loadBitmaps && context != null && appearance.showCompanyLogo) {
            CompanyBrandingHelper.loadCompanyLogoBitmap(
                context = context,
                businessProfile = businessProfile,
                fallbackDrawableRes = R.drawable.logo_compact_white
            )
        } else null

        val signatureBitmap = if (loadBitmaps && context != null && appearance.showSignatureArea) {
            CompanyBrandingHelper.loadAuthorizedSignatureBitmap(context)
        } else null

        return UdreResolvedBranding(
            companyName = companyName,
            phone = businessProfile?.phone?.trim().orEmpty(),
            address = businessProfile?.address?.trim().orEmpty(),
            binOrTaxNumber = businessProfile?.taxNumber?.trim().orEmpty(),
            email = businessProfile?.email?.trim().orEmpty(),
            website = businessProfile?.website?.trim().orEmpty(),
            tagline = businessProfile?.tagline?.trim().orEmpty(),
            showLogo = appearance.showCompanyLogo,
            showSignature = appearance.showSignatureArea,
            logoBitmap = logoBitmap,
            signatureBitmap = signatureBitmap
        )
    }
}

/**
 * Complete resolved design token bundle consumed by UDRE components, templates, and renderers.
 */
@Immutable
data class UdreMasterTokens(
    val theme: UdreThemeTokens,
    val spacing: UdreSpacingTokens,
    val radiusAndStroke: UdreRadiusAndStrokeTokens,
    val typography: UdreTypographyScale,
    val icons: UdreIconTokens,
    val tableStyle: UdreTableStyleTokens,
    val appearance: PdfAppearancePreferences,
    val effectiveLanguage: PdfDocumentLanguage,
    val effectiveDensity: PdfLayoutDensity,
    val documentFamily: UdreDocumentFamily,
    val pageProfile: UdrePageProfile
)

/**
 * Single source of truth for resolving all PDF design tokens in UDRE.
 */
object UdreDesignSystem {
    fun resolve(
        preset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearanceMode: AppearanceMode = ActivePdfDesignState.currentAppearanceMode,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        appLanguage: AppLanguage = ActivePdfDesignState.currentAppLanguage,
        family: UdreDocumentFamily = UdreDocumentFamily.COMMERCIAL_A,
        pageProfile: UdrePageProfile = UdrePageProfile.A4_PORTRAIT
    ): UdreMasterTokens {
        val effectiveDensity = appearance.effectiveDensity(family)
        val effectiveLang = appearance.effectiveLanguage(appLanguage)
        val theme = PdfThemeResolver.resolve(preset = preset, appearanceMode = appearanceMode)
        val spacing = UdreSpacingTokens.forDensityAndProfile(effectiveDensity, pageProfile)
        val typography = UdreTypographyScale.forDensityAndProfile(effectiveDensity, pageProfile)
        val radiusAndStroke = if (pageProfile.isContinuousRoll || pageProfile == UdrePageProfile.LABEL_THERMAL_50X30) {
            UdreRadiusAndStrokeTokens(
                cardRadiusPt = 2f,
                kpiRadiusPt = 2f,
                badgeRadiusPt = 2f,
                tableRadiusPt = 0f,
                thumbnailSizePt = 18f,
                thumbnailRadiusPt = 2f
            )
        } else {
            UdreRadiusAndStrokeTokens()
        }
        val tableStyle = UdreTableStyleTokens(
            headerFillMode = if (pageProfile.isContinuousRoll) {
                UdreTableHeaderFill.LIGHT_TINTED
            } else {
                UdreTableHeaderFill.THEME_GRADIENT
            }
        )
        return UdreMasterTokens(
            theme = theme,
            spacing = spacing,
            radiusAndStroke = radiusAndStroke,
            typography = typography,
            icons = UdreIconTokens(),
            tableStyle = tableStyle,
            appearance = appearance,
            effectiveLanguage = effectiveLang,
            effectiveDensity = effectiveDensity,
            documentFamily = family,
            pageProfile = pageProfile
        )
    }
}
