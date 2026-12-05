package com.pocketdev.advance_erp.udre

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketdev.advance_erp.core.datastore.UserPreferencesRepository
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearanceManager
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.PdfPreviewCacheValidator
import com.pocketdev.advance_erp.core.pdf.udre.UdreBrandingResolver
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreFontWeight
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreSemanticPair
import com.pocketdev.advance_erp.core.pdf.udre.UdreTypography
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.DocumentThemePalette
import com.pocketdev.advance_erp.core.theme.ThemeManager
import com.pocketdev.advance_erp.core.theme.ThemePreferences
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.domain.repository.ThemeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Headless Phase 2 Design System & Theme Synchronization Verification Suite.
 * Runs exclusively in isolated `com.pocketdev.advance_erp2.communicationqa` without touching live `.v2`.
 */
@RunWith(AndroidJUnit4::class)
class UdrePhase2DesignSystemAndroidTest {

    private class DataStoreBackedThemeRepo(
        private val repo: UserPreferencesRepository
    ) : ThemeRepository {
        override val themePreferences: Flow<ThemePreferences> = repo.themePreferences
        override suspend fun setThemePreset(preset: ThemePreset) = repo.setThemePreset(preset)
        override suspend fun setAppearanceMode(mode: AppearanceMode) = repo.setTheme(mode.code)
        override suspend fun applyTheme(preset: ThemePreset, appearanceMode: AppearanceMode) =
            repo.setThemePreferences(preset, appearanceMode)
        override suspend fun resetToDefault() = repo.resetThemeToDefault()
    }

    @Test
    fun verifyEmbeddedFonts_isolatedRestartPersistence_andRenderNineThemeAndDensitySpecimens() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            "Phase 2 audit MUST run ONLY on com.pocketdev.advance_erp2.communicationqa",
            "com.pocketdev.advance_erp2.communicationqa",
            context.packageName
        )

        assertTrue(
            "Embedded Roboto + NotoSansBengaliUI-VF fonts must load from APK assets",
            UdreTypography.hasEmbeddedFontsLoaded(context)
        )

        verifyRestartPersistenceAndCacheInvalidation(context)

        val specimenRoot = File(context.cacheDir, "udre_phase2_specimens").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val pngDir = File(specimenRoot, "specimens").apply { mkdirs() }
        val profile = BusinessProfile(
            companyName = "DELTA APEX TRADING BD (অডিট ডেমো)",
            taxNumber = "BIN-009988776-0102",
            phone = "+880 1700-112233",
            email = "accounts@deltaapex.example.com",
            address = "House 42, Road 11, Tejgaon I/A, Dhaka-1208",
            website = "www.deltaapex.example.com",
            tagline = "Global Sourcing • Wholesale Distribution"
        )

        data class SpecimenCase(
            val fileName: String,
            val preset: ThemePreset,
            val mode: AppearanceMode,
            val appearance: PdfAppearancePreferences,
            val appLang: AppLanguage
        )

        val cases = listOf(
            SpecimenCase("01_theme_royal_purple", ThemePreset.ROYAL_PURPLE, AppearanceMode.LIGHT, PdfAppearancePreferences.DEFAULT, AppLanguage.BANGLA),
            SpecimenCase("02_theme_graphite", ThemePreset.GRAPHITE, AppearanceMode.LIGHT, PdfAppearancePreferences.DEFAULT, AppLanguage.BANGLA),
            SpecimenCase("03_theme_ocean_teal", ThemePreset.OCEAN_TEAL, AppearanceMode.LIGHT, PdfAppearancePreferences.DEFAULT, AppLanguage.BANGLA),
            SpecimenCase("04_theme_dusty_rose", ThemePreset.DUSTY_ROSE, AppearanceMode.LIGHT, PdfAppearancePreferences.DEFAULT, AppLanguage.BANGLA),
            SpecimenCase("05_theme_champagne_gold", ThemePreset.CHAMPAGNE_GOLD, AppearanceMode.LIGHT, PdfAppearancePreferences.DEFAULT, AppLanguage.BANGLA),
            SpecimenCase("06_theme_sage_green", ThemePreset.SAGE_GREEN, AppearanceMode.LIGHT, PdfAppearancePreferences.DEFAULT, AppLanguage.BANGLA),
            SpecimenCase(
                "07_dark_mode_ocean_teal_white_paper",
                ThemePreset.OCEAN_TEAL,
                AppearanceMode.DARK,
                PdfAppearancePreferences.DEFAULT,
                AppLanguage.BANGLA
            ),
            SpecimenCase(
                "08_density_compact_bilingual",
                ThemePreset.ROYAL_PURPLE,
                AppearanceMode.LIGHT,
                PdfAppearancePreferences(
                    layoutDensity = PdfLayoutDensity.COMPACT,
                    documentLanguage = PdfDocumentLanguage.BILINGUAL,
                    hasExplicitLanguageOverride = true
                ),
                AppLanguage.BANGLA
            ),
            SpecimenCase(
                "09_density_spacious_bangla",
                ThemePreset.SAGE_GREEN,
                AppearanceMode.LIGHT,
                PdfAppearancePreferences(
                    layoutDensity = PdfLayoutDensity.SPACIOUS,
                    documentLanguage = PdfDocumentLanguage.BANGLA,
                    hasExplicitLanguageOverride = true
                ),
                AppLanguage.BANGLA
            )
        )

        cases.forEach { c ->
            ActivePdfDesignState.withOverrides(
                themePreset = c.preset,
                appearanceMode = c.mode,
                appLanguage = c.appLang,
                appearance = c.appearance
            ) {
                val tokens = UdreDesignSystem.resolve(
                    family = UdreDocumentFamily.LEDGER_STATEMENT_B,
                    pageProfile = UdrePageProfile.A4_PORTRAIT
                )
                val pdfFile = File(specimenRoot, "${c.fileName}.pdf")
                generateDesignSpecimenPdf(context, tokens, profile, c.mode, pdfFile)
                val pngFile = File(pngDir, "${c.fileName}.png")
                renderPdfPage1ToPng(c.fileName, pdfFile, pngFile)
            }
        }

        val renderedPngs = pngDir.listFiles()?.filter { it.extension == "png" } ?: emptyList()
        assertEquals("Expected 9 rendered specimen PNGs", 9, renderedPngs.size)
    }

    private fun verifyRestartPersistenceAndCacheInvalidation(context: Context) {
        val isolatedDir = File(context.cacheDir, "udre_phase2_isolated_ds_${System.nanoTime()}").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val origPreset = com.pocketdev.advance_erp.core.theme.ActiveDocumentTheme.currentPreset
        val origState = ActivePdfDesignState.currentState()
        try {
            val dsFile = File(isolatedDir, "isolated_user_prefs_${System.nanoTime()}.preferences_pb")

            suspend fun <T> withIsolatedRepo(
                block: suspend (UserPreferencesRepository, ThemeManager, PdfAppearanceManager) -> T
            ): T {
                val dsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                val mgrScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
                val ds = PreferenceDataStoreFactory.create(scope = dsScope) { dsFile }
                val repo = UserPreferencesRepository(ds)
                val themeMgr = ThemeManager(DataStoreBackedThemeRepo(repo), mgrScope)
                val pdfMgr = PdfAppearanceManager(themeMgr.savedPreferences, repo, mgrScope)
                return try {
                    block(repo, themeMgr, pdfMgr)
                } finally {
                    mgrScope.cancel()
                    mgrScope.coroutineContext[Job]?.join()
                    dsScope.cancel()
                    dsScope.coroutineContext[Job]?.join()
                }
            }

            runBlocking {
                // Session 1: persist Ocean Teal + Dark + Spacious + Bilingual + hide signature
                withIsolatedRepo { _, themeMgr1, pdfMgr1 ->
                    themeMgr1.applyTheme(ThemePreset.OCEAN_TEAL, AppearanceMode.DARK)
                    pdfMgr1.updatePreferences(
                        PdfAppearancePreferences(
                            layoutDensity = PdfLayoutDensity.SPACIOUS,
                            documentLanguage = PdfDocumentLanguage.BILINGUAL,
                            hasExplicitLanguageOverride = true,
                            showCompanyLogo = true,
                            showProductThumbnails = true,
                            showQrAndBarcodes = false,
                            showSignatureArea = false,
                            showNotesSection = true
                        )
                    )
                    withTimeout(3_000L) {
                        pdfMgr1.effectiveState.first {
                            it.themePreset == ThemePreset.OCEAN_TEAL &&
                                it.appearanceMode == AppearanceMode.DARK &&
                                it.appearance.layoutDensity == PdfLayoutDensity.SPACIOUS &&
                                it.appearance.documentLanguage == PdfDocumentLanguage.BILINGUAL &&
                                !it.appearance.showSignatureArea
                        }
                    }
                }

                // Session 2: recreate fresh instances from same file (restart survival check)
                withIsolatedRepo { _, _, pdfMgr2 ->
                    val restored = withTimeout(3_000L) {
                        pdfMgr2.effectiveState.first {
                            it.themePreset == ThemePreset.OCEAN_TEAL &&
                                it.appearance.layoutDensity == PdfLayoutDensity.SPACIOUS
                        }
                    }
                    assertEquals(AppearanceMode.DARK, restored.appearanceMode)
                    assertEquals(PdfDocumentLanguage.BILINGUAL, restored.appearance.documentLanguage)
                    assertFalse(restored.appearance.showQrAndBarcodes)
                    assertFalse(restored.appearance.showSignatureArea)

                    // Stale preview cache purge check
                    val previewDir = File(isolatedDir, "previews").apply { mkdirs() }
                    val stale = PdfPreviewCacheValidator.buildPreviewFileInDir(
                        previewDir,
                        "stmt_cust",
                        "royal_purple_light_bn_bn_compact_11111"
                    ).apply { writeText("STALE") }
                    val fresh = PdfPreviewCacheValidator.buildPreviewFileInDir(
                        previewDir,
                        "stmt_cust",
                        restored.cacheSignature
                    ).apply { writeText("FRESH") }

                    val purged = PdfPreviewCacheValidator.invalidateStalePreviewsInDir(previewDir, restored.cacheSignature)
                    assertEquals(1, purged)
                    assertFalse(stale.exists())
                    assertTrue(fresh.exists())
                }
            }
        } finally {
            com.pocketdev.advance_erp.core.theme.ActiveDocumentTheme.updatePreset(origPreset)
            ActivePdfDesignState.updateSyncedState(
                origState.themePreset,
                origState.appearanceMode,
                origState.appLanguage,
                origState.appearance
            )
            isolatedDir.deleteRecursively()
        }
    }

    private fun generateDesignSpecimenPdf(
        context: Context,
        tokens: UdreMasterTokens,
        profile: BusinessProfile,
        mode: AppearanceMode,
        outFile: File
    ) {
        val theme = tokens.theme
        val sp = tokens.spacing
        val ty = tokens.typography
        val rs = tokens.radiusAndStroke
        val lang = tokens.effectiveLanguage
        val marginX = sp.pageMarginHorizontalPt
        val contentRight = tokens.pageProfile.widthPt - marginX
        val contentW = sp.usableWidthPt
        val pageW = tokens.pageProfile.widthPt.toFloat()
        val pageH = tokens.pageProfile.heightPt.toFloat()

        val document = PdfDocument()
        val page = document.startPage(
            PdfDocument.PageInfo.Builder(tokens.pageProfile.widthPt, tokens.pageProfile.heightPt, 1).create()
        )
        val canvas = page.canvas
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val branding = UdreBrandingResolver.resolve(context, profile, tokens.appearance)

        try {
            // 1. White paper background invariant (even in Dark Mode)
            paint.style = Paint.Style.FILL
            paint.color = theme.pageBackground
            canvas.drawRect(0f, 0f, pageW, pageH, paint)

            // 2. Gradient header banner + dual accent bar
            val headerH = sp.headerBannerMaxHeightPt
            paint.shader = LinearGradient(
                0f, 0f, pageW, headerH,
                theme.headerGradientStart, theme.headerGradientEnd,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, pageW, headerH, paint)
            paint.shader = null

            val halfPageW = pageW * 0.55f
            paint.color = theme.headerAccentStripStart
            canvas.drawRect(0f, headerH, halfPageW, headerH + rs.accentStripHeightPt, paint)
            paint.color = theme.headerAccentStripEnd
            canvas.drawRect(halfPageW, headerH, pageW, headerH + rs.accentStripHeightPt, paint)

            // Logo (preserving natural aspect ratio) + Company Info on left
            var leftTextX = marginX
            val logoBmp = branding.logoBitmap
            if (branding.showLogo && logoBmp != null && logoBmp.width > 0 && logoBmp.height > 0) {
                val logoH = (headerH - 22f).coerceIn(20f, 30f)
                val logoW = (logoH * logoBmp.width.toFloat() / logoBmp.height.toFloat()).coerceIn(20f, 76f)
                val logoTop = (headerH - logoH) / 2f
                canvas.drawBitmap(
                    logoBmp,
                    Rect(0, 0, logoBmp.width, logoBmp.height),
                    RectF(marginX, logoTop, marginX + logoW, logoTop + logoH),
                    paint
                )
                leftTextX += logoW + 8f
            }

            val compPaint = UdreTypography.textPaint(context, ty.companyNamePt, theme.onHeaderPrimary, UdreFontWeight.BOLD)
            val contactPaint = UdreTypography.textPaint(context, ty.metaLabelPt, theme.onHeaderSecondary, UdreFontWeight.REGULAR)
            UdreTypography.drawFittedSingleLine(
                canvas, branding.companyName, leftTextX, headerH * 0.44f, contentW * 0.55f, compPaint, Paint.Align.LEFT, ty.minReadableFloorPt
            )
            UdreTypography.drawFittedSingleLine(
                canvas,
                "${branding.phone}  |  ${branding.binOrTaxNumber}",
                leftTextX,
                headerH * 0.72f,
                contentW * 0.55f,
                contactPaint,
                Paint.Align.LEFT,
                ty.minReadableFloorPt
            )

            // Header Right Title + Theme Badge
            val titlePaint = UdreTypography.textPaint(context, ty.documentTitlePt, theme.onHeaderPrimary, UdreFontWeight.BOLD)
            val badgePaint = UdreTypography.textPaint(context, ty.badgePt, theme.accentBright, UdreFontWeight.SEMI_BOLD)
            val headerTitle = UdreLocalizer.text(
                bn = "ডিজাইন সিস্টেম ভেরিফিকেশন (${theme.presetNameBn})",
                en = "UDRE DESIGN SYSTEM (${theme.presetNameEn.uppercase()})",
                language = lang
            )
            UdreTypography.drawFittedSingleLine(
                canvas, headerTitle, contentRight, headerH * 0.42f, contentW * 0.40f, titlePaint, Paint.Align.RIGHT, ty.minReadableFloorPt
            )
            val modeSub = "${mode.name} MODE • ${tokens.effectiveDensity.name} • ${lang.name} • WHITE PAPER #FFFFFF"
            UdreTypography.drawFittedSingleLine(
                canvas, modeSub, contentRight, headerH * 0.72f, contentW * 0.42f, badgePaint, Paint.Align.RIGHT, ty.minReadableFloorPt
            )

            var y = headerH + rs.accentStripHeightPt + sp.sectionGapPt + 4f

            // 3. Resolved Theme Palette Swatches Card
            val swatchSecPaint = UdreTypography.textPaint(context, ty.sectionTitlePt, theme.primaryDeep, UdreFontWeight.BOLD)
            canvas.drawText(
                UdreLocalizer.text("১. স্বয়ংক্রিয় থিম টোকেন প্যালেট", "1. RESOLVED PRINT-SAFE THEME TOKENS", lang),
                marginX,
                y + 10f,
                swatchSecPaint
            )
            y += 16f

            val swatches = listOf(
                "Primary Deep" to theme.primaryDeep,
                "Primary" to theme.primary,
                "Secondary" to theme.secondary,
                "Accent" to theme.accent,
                "Card Bg" to theme.cardBackground,
                "Card Border" to theme.cardBorder,
                "Highlight" to theme.highlightBackground,
                "Table Start" to theme.tableHeaderStart
            )
            val cols = 4
            val gap = sp.kpiGapPt
            val swW = (contentW - gap * (cols - 1)) / cols
            val swH = 34f
            val swLabelPaint = UdreTypography.textPaint(context, ty.metaLabelPt, theme.textPrimary, UdreFontWeight.SEMI_BOLD)
            val swHexPaint = UdreTypography.textPaint(context, ty.metaLabelPt, theme.textMuted, UdreFontWeight.REGULAR, tabularNumbers = true)

            swatches.forEachIndexed { idx, (label, argb) ->
                val row = idx / cols
                val col = idx % cols
                val x = marginX + col * (swW + gap)
                val top = y + row * (swH + gap)
                paint.style = Paint.Style.FILL
                paint.color = theme.cardBackground
                canvas.drawRoundRect(RectF(x, top, x + swW, top + swH), rs.kpiRadiusPt, rs.kpiRadiusPt, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = rs.hairlineStrokePt
                paint.color = theme.cardBorder
                canvas.drawRoundRect(RectF(x, top, x + swW, top + swH), rs.kpiRadiusPt, rs.kpiRadiusPt, paint)

                // Color chip
                paint.style = Paint.Style.FILL
                paint.color = argb
                canvas.drawRoundRect(RectF(x + 6f, top + 6f, x + 26f, top + swH - 6f), 4f, 4f, paint)
                paint.style = Paint.Style.STROKE
                paint.color = theme.tableBorder
                canvas.drawRoundRect(RectF(x + 6f, top + 6f, x + 26f, top + swH - 6f), 4f, 4f, paint)
                paint.style = Paint.Style.FILL

                canvas.drawText(label, x + 32f, top + 14.5f, swLabelPaint)
                canvas.drawText(DocumentThemePalette.toHexRgb(argb), x + 32f, top + 26f, swHexPaint)
            }
            y += 2 * (swH + gap) + sp.sectionGapPt

            // 4. Financial Semantic Invariance Chips
            canvas.drawText(
                UdreLocalizer.text("২. স্থির আর্থিক সিম্যান্টিক রঙ (সব থিমে অপরিবর্তিত)", "2. INVARIANT FINANCIAL SEMANTICS & THEME NEUTRAL", lang),
                marginX,
                y + 10f,
                swatchSecPaint
            )
            y += 16f

            val semantics: List<Pair<String, UdreSemanticPair>> = listOf(
                UdreLocalizer.text("আয় / লাভ", "Paid / Profit", lang) + "\n" + UdreFormatters.formatMoneyMinor(4_540_000L, "BDT", lang) to theme.semantic.positiveGreen,
                UdreLocalizer.text("বকেয়া / সতর্কতা", "Due / Warning", lang) + "\n" + UdreFormatters.formatMoneyMinor(3_950_000L, "BDT", lang) to theme.semantic.warningAmber,
                UdreLocalizer.text("ক্ষতি / বাতিল", "Loss / Cancelled", lang) + "\n" + UdreFormatters.formatMoneyMinor(-19_350_000L, "BDT", lang) to theme.semantic.dangerRed,
                UdreLocalizer.text("অগ্রিম ক্রেডিট", "Advance Credit", lang) + "\n" + UdreFormatters.formatMoneyMinor(550_000L, "BDT", lang) to theme.semantic.creditBlue,
                UdreLocalizer.text("থিম তথ্য", "Theme Info", lang) + "\n" + theme.presetNameEn to theme.semantic.neutralTheme
            )
            val pillCols = semantics.size
            val pillW = (contentW - gap * (pillCols - 1)) / pillCols
            val pillH = sp.kpiCardHeightPt + 4f
            semantics.forEachIndexed { idx, (txt, pair) ->
                val px = marginX + idx * (pillW + gap)
                paint.style = Paint.Style.FILL
                paint.color = pair.background
                canvas.drawRoundRect(RectF(px, y, px + pillW, y + pillH), rs.kpiRadiusPt, rs.kpiRadiusPt, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = rs.borderStrokePt
                paint.color = pair.border
                canvas.drawRoundRect(RectF(px, y, px + pillW, y + pillH), rs.kpiRadiusPt, rs.kpiRadiusPt, paint)
                paint.style = Paint.Style.FILL

                val lines = txt.split("\n")
                val lblP = UdreTypography.textPaint(context, ty.kpiLabelPt, pair.foreground, UdreFontWeight.MEDIUM)
                val valP = UdreTypography.textPaint(context, ty.kpiValuePt - 0.6f, pair.foreground, UdreFontWeight.BOLD, tabularNumbers = true)
                UdreTypography.drawFittedSingleLine(canvas, lines[0], px + 6f, y + pillH * 0.42f, pillW - 12f, lblP, Paint.Align.LEFT, ty.minReadableFloorPt)
                UdreTypography.drawFittedSingleLine(canvas, lines[1], px + 6f, y + pillH * 0.80f, pillW - 12f, valP, Paint.Align.LEFT, ty.minReadableFloorPt)
            }
            y += pillH + sp.sectionGapPt + 6f

            // 5. Embedded Bangla + English Tabular Financial Table Sample
            canvas.drawText(
                UdreLocalizer.text("৩. বাংলা যুক্তাক্ষর, বহু-মুদ্রা ও ট্যাবুলার সংখ্যা পরীক্ষা", "3. BANGLA CONJUNCTS, MULTI-CURRENCY & TABULAR ALIGNMENT", lang),
                marginX,
                y + 10f,
                swatchSecPaint
            )
            y += 16f

            val tblHeaderH = sp.tableHeaderHeightPt + 2f
            paint.shader = LinearGradient(
                marginX, y, contentRight, y + tblHeaderH,
                theme.tableHeaderStart, theme.tableHeaderEnd,
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(RectF(marginX, y, contentRight, y + tblHeaderH), rs.tableRadiusPt, rs.tableRadiusPt, paint)
            paint.shader = null

            val colDescW = contentW * 0.48f
            val colQtyW = contentW * 0.14f
            val colFxW = contentW * 0.18f
            val colAmtW = contentW * 0.20f

            val thPaint = UdreTypography.textPaint(context, ty.tableHeaderPt, theme.tableHeaderText, UdreFontWeight.BOLD)
            val thY = y + tblHeaderH * 0.65f
            canvas.drawText(UdreLocalizer.text("বিবরণ / যুক্তাক্ষর ও পণ্যের তথ্য", "Description / Bangla Shaping", lang), marginX + sp.tableCellPaddingHorizontalPt, thY, thPaint)
            UdreTypography.drawFittedSingleLine(canvas, UdreLocalizer.text("পরিমাণ", "Qty", lang), marginX + colDescW + colQtyW - 4f, thY, colQtyW - 6f, thPaint, Paint.Align.RIGHT, ty.minReadableFloorPt)
            UdreTypography.drawFittedSingleLine(canvas, UdreLocalizer.text("বৈদেশিক মুদ্রা", "Foreign FX", lang), marginX + colDescW + colQtyW + colFxW - 4f, thY, colFxW - 6f, thPaint, Paint.Align.RIGHT, ty.minReadableFloorPt)
            UdreTypography.drawFittedSingleLine(canvas, UdreLocalizer.text("মোট (BDT)", "Total (BDT)", lang), contentRight - sp.tableCellPaddingHorizontalPt, thY, colAmtW - 8f, thPaint, Paint.Align.RIGHT, ty.minReadableFloorPt)
            y += tblHeaderH

            data class SampleRow(val title: String, val sub: String, val qty: String, val fx: String, val bdt: String, val tint: Int)
            val sampleRows = listOf(
                SampleRow(
                    "ইনভয়েস #INV-2025-1001 • মেসার্স আল-নূর ট্রেডিং কর্পোরেশন",
                    "যুক্তাক্ষর যাচাই: ক্ষ্ম, ত্র, জ্ঞ, দ্ধ, ঞ্জ, স্বাক্ষর, চট্টগ্রাম ওয়্যারহাউস",
                    UdreFormatters.formatNumber(15L, lang),
                    "-",
                    UdreFormatters.formatMoneyMinor(6_450_000L, "BDT", lang),
                    theme.textPrimary
                ),
                SampleRow(
                    "চীন আমদানি অর্ডার #PO-CN-2025-018 (Shenzhen Sino-Link)",
                    UdreFormatters.formatExchangeRate("17.0000", "CNY", "BDT"),
                    UdreFormatters.formatNumber(100L, lang),
                    UdreFormatters.formatMoneyMinor(1_500_000L, "CNY", PdfDocumentLanguage.ENGLISH),
                    UdreFormatters.formatMoneyMinor(25_500_000L, "BDT", lang),
                    theme.textPrimary
                ),
                SampleRow(
                    "ইউএসডি সরবরাহকারী ইনভয়েস #PO-US-2025-019",
                    UdreFormatters.formatExchangeRate("120.0000", "USD", "BDT"),
                    UdreFormatters.formatNumber(300L, lang),
                    UdreFormatters.formatMoneyMinor(120_000L, "USD", PdfDocumentLanguage.ENGLISH),
                    UdreFormatters.formatMoneyMinor(14_400_000L, "BDT", lang),
                    theme.textPrimary
                ),
                SampleRow(
                    "বিক্রয় ফেরত / ক্রেডিট সমন্বয় #RET-2025-001",
                    UdreLocalizer.text("সমন্বয়কৃত ফেরত ও কস্ট-রিভার্সাল", "Adjusted sales return & COGS reversal", lang),
                    UdreFormatters.formatNumber(1L, lang),
                    "-",
                    UdreFormatters.formatMoneyMinor(-400_000L, "BDT", lang),
                    theme.semantic.dangerRed.foreground
                )
            )

            val rowTitlePaint = UdreTypography.textPaint(context, ty.tableCellPt, theme.textPrimary, UdreFontWeight.SEMI_BOLD)
            val rowSubPaint = UdreTypography.textPaint(context, ty.tableCellSubPt, theme.textMuted, UdreFontWeight.REGULAR)
            val numPaint = UdreTypography.textPaint(context, ty.tableCellPt, theme.textPrimary, UdreFontWeight.BOLD, tabularNumbers = true)

            sampleRows.forEachIndexed { rIdx, row ->
                val titleH = UdreTypography.measureMultilineHeight(row.title, rowTitlePaint, colDescW - 12f)
                val subH = UdreTypography.measureMultilineHeight(row.sub, rowSubPaint, colDescW - 12f)
                val rowH = (titleH + subH + sp.tableCellPaddingVerticalPt * 2.5f).coerceAtLeast(sp.tableRowMinHeightPt + 12f)

                paint.style = Paint.Style.FILL
                paint.color = if (rIdx % 2 == 1) theme.tableRowOddBg else theme.tableRowEvenBg
                canvas.drawRect(marginX, y, contentRight, y + rowH, paint)

                paint.color = theme.tableBorder
                canvas.drawLine(marginX, y + rowH, contentRight, y + rowH, paint)

                val textEndY = UdreTypography.drawMultiline(
                    canvas, row.title, marginX + sp.tableCellPaddingHorizontalPt, y + sp.tableCellPaddingVerticalPt, colDescW - 12f, rowTitlePaint
                )
                UdreTypography.drawMultiline(
                    canvas, row.sub, marginX + sp.tableCellPaddingHorizontalPt, textEndY + 1f, colDescW - 12f, rowSubPaint
                )

                val valBaseY = y + rowH * 0.56f
                numPaint.color = theme.textPrimary
                UdreTypography.drawFittedSingleLine(canvas, row.qty, marginX + colDescW + colQtyW - 4f, valBaseY, colQtyW - 8f, numPaint, Paint.Align.RIGHT, ty.minReadableFloorPt)
                UdreTypography.drawFittedSingleLine(canvas, row.fx, marginX + colDescW + colQtyW + colFxW - 4f, valBaseY, colFxW - 8f, numPaint, Paint.Align.RIGHT, ty.minReadableFloorPt)
                numPaint.color = row.tint
                UdreTypography.drawFittedSingleLine(canvas, row.bdt, contentRight - sp.tableCellPaddingHorizontalPt, valBaseY, colAmtW - 8f, numPaint, Paint.Align.RIGHT, ty.minReadableFloorPt)

                y += rowH
            }

            // 6. Chart Palette & Cache Signature Box
            y += sp.sectionGapPt + 6f
            val infoBoxH = 48f
            paint.color = theme.highlightBackground
            canvas.drawRoundRect(RectF(marginX, y, contentRight, y + infoBoxH), rs.cardRadiusPt, rs.cardRadiusPt, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = rs.borderStrokePt
            paint.color = theme.highlightBorder
            canvas.drawRoundRect(RectF(marginX, y, contentRight, y + infoBoxH), rs.cardRadiusPt, rs.cardRadiusPt, paint)
            paint.style = Paint.Style.FILL

            val infoBold = UdreTypography.textPaint(context, ty.metaValuePt, theme.primaryDeep, UdreFontWeight.BOLD)
            val infoMuted = UdreTypography.textPaint(context, ty.metaLabelPt, theme.textSecondary, UdreFontWeight.REGULAR)
            val safeFileSample = UdreFormatters.sanitizePdfFileName("ব্যবসা নিয়ন্ত্রণ কেন্দ্র সার্বিক রিপোর্ট", referenceCode = "SPECIMEN")
            val sigLine = "Cache Signature: ${ActivePdfDesignState.currentCacheSignature()}  |  File: $safeFileSample"
            UdreTypography.drawFittedSingleLine(
                canvas,
                sigLine,
                marginX + sp.cardPaddingHorizontalPt,
                y + 18f,
                contentW - sp.cardPaddingHorizontalPt * 2f,
                infoBold,
                Paint.Align.LEFT,
                ty.minReadableFloorPt
            )
            UdreTypography.drawFittedSingleLine(
                canvas,
                "Density: ${tokens.effectiveDensity.labelBn} | Ledger Page-1 Top Budget Ratio: ${(sp.ledgerPage1TopMaxRatio * 100).toInt()}%",
                marginX + sp.cardPaddingHorizontalPt,
                y + 34f,
                contentW - sp.cardPaddingHorizontalPt * 2f - (theme.chartPalette.size * 16f + 12f),
                infoMuted,
                Paint.Align.LEFT,
                ty.minReadableFloorPt
            )
            val dotsStartX = contentRight - (theme.chartPalette.size * 16f) - 6f
            theme.chartPalette.forEachIndexed { idx, c ->
                paint.color = c
                canvas.drawCircle(dotsStartX + idx * 16f, y + 32f, 5.5f, paint)
            }

            // 7. Footer band with Page X of Y
            val footerTop = pageH - sp.footerHeightPt
            paint.shader = LinearGradient(
                0f, footerTop, pageW, pageH,
                theme.footerGradientStart, theme.footerGradientEnd,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, footerTop, pageW, pageH, paint)
            paint.shader = null

            val ftPaint = UdreTypography.textPaint(context, ty.footerPt, theme.onFooterBand, UdreFontWeight.MEDIUM)
            val ftBaseY = footerTop + sp.footerHeightPt * 0.64f
            canvas.drawText("ADVANCE ERP • UDRE Phase 2 Specimen", marginX, ftBaseY, ftPaint)
            UdreTypography.drawFittedSingleLine(
                canvas,
                UdreFormatters.formatPageNumber(1, 1, lang),
                contentRight,
                ftBaseY,
                160f,
                ftPaint,
                Paint.Align.RIGHT,
                ty.minReadableFloorPt
            )

            document.finishPage(page)
            FileOutputStream(outFile).use { fos ->
                document.writeTo(fos)
                fos.flush()
            }
        } finally {
            branding.recycleBitmaps()
            document.close()
        }
    }

    private fun renderPdfPage1ToPng(name: String, pdfFile: File, pngFile: File) {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                assertEquals(1, renderer.pageCount)
                renderer.openPage(0).use { page ->
                    val w = 720
                    val h = ((w.toFloat() * page.height) / page.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                    // Assert white paper in mid-margin (even for dark mode specimen!)
                    val paperPixel = bmp.getPixel(6, h / 2)
                    assertEquals("Margin paper pixel for $name must remain pure white", Color.WHITE, paperPixel)

                    val colors = HashSet<Int>()
                    for (py in 0 until h step (h / 24).coerceAtLeast(1)) {
                        for (px in 0 until w step (w / 24).coerceAtLeast(1)) {
                            colors.add(bmp.getPixel(px, py))
                        }
                    }
                    assertTrue("Rendered specimen $name looks blank (colors=${colors.size})", colors.size > 10)

                    FileOutputStream(pngFile).use { fos ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 90, fos)
                        fos.flush()
                    }
                    bmp.recycle()
                }
            }
        }
    }
}
