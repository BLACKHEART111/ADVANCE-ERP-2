package com.pocketdev.advance_erp.udre

import android.content.Context
import android.content.Intent
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.udre.EffectivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.PdfPreviewCacheValidator
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentDeliveryHelper
import com.pocketdev.advance_erp.core.pdf.udre.UdreLiveSamplePreviewGenerator
import com.pocketdev.advance_erp.core.pdf.udre.UdreSampleTemplateOption
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemePreset
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Phase 9 On-Device Live Preview, Appearance Toggles, Stale Cache Invalidation & Delivery Suite.
 * Runs 100% headless strictly inside isolated `com.pocketdev.advance_erp2.communicationqa`.
 */
@RunWith(AndroidJUnit4::class)
class UdrePhase9LivePreviewAndroidTest {

    private fun buildState(
        preset: ThemePreset,
        mode: AppearanceMode,
        appLang: AppLanguage,
        appearance: PdfAppearancePreferences
    ) = EffectivePdfDesignState(
        themePreset = preset,
        appearanceMode = mode,
        appLanguage = appLang,
        appearance = appearance,
        cacheSignature = PdfPreviewCacheValidator.computeSignature(preset, mode, appLang, appearance)
    )

    @Test
    fun verifyLive6TemplatePreviews_toggles_cacheInvalidation_andUnifiedDelivery() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            "Phase 9 live preview test must run strictly in isolated communicationqa package",
            "com.pocketdev.advance_erp2.communicationqa",
            context.packageName
        )

        val d = UdreAuditCanonicalDataset.build(context)
        val outRoot = File(context.cacheDir, "udre_phase9_live_preview").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val renderDir = File(outRoot, "renders").apply { mkdirs() }
        val entries = JSONArray()

        fun renderAndValidate(
            id: String,
            option: UdreSampleTemplateOption,
            state: EffectivePdfDesignState,
            renderPngName: String? = null
        ): File {
            val pdfFile = UdreLiveSamplePreviewGenerator.generateSamplePreviewPdf(
                context = context,
                option = option,
                state = state,
                businessProfile = d.businessProfile
            )
            assertTrue("Sample PDF must exist for $id", pdfFile.exists() && pdfFile.length() > 1000L)
            assertTrue("Filename must encode active cacheSignature for $id", PdfPreviewCacheValidator.isPreviewFresh(pdfFile, state.cacheSignature))

            // Verify unified FileProvider URI & View/Share intents
            val contentUri = UdreDocumentDeliveryHelper.resolveFileProviderUri(context, pdfFile)
            assertEquals("com.pocketdev.advance_erp2.communicationqa.fileprovider", contentUri.authority)
            assertEquals("content", contentUri.scheme)
            val shareIntent = UdreDocumentDeliveryHelper.createSharePdfIntent(context, pdfFile, id)
            assertTrue((shareIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
            val viewIntent = UdreDocumentDeliveryHelper.createViewPdfIntent(context, pdfFile)
            assertTrue((viewIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)

            val rendered = UdreDocumentDeliveryHelper.renderPreviewPage(pdfFile, pageIndex = 0, targetWidthPx = 1080)
            assertNotNull("Rendered bitmap preview must succeed for $id", rendered)
            val pageCount: Int
            var widthPt = 0
            var heightPt = 0
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { r ->
                    pageCount = r.pageCount
                    r.openPage(0).use { p ->
                        widthPt = p.width
                        heightPt = p.height
                    }
                }
            }
            if (renderPngName != null && rendered != null) {
                FileOutputStream(File(renderDir, renderPngName)).use {
                    rendered.bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 92, it)
                }
            }
            rendered?.bitmap?.let { if (!it.isRecycled) it.recycle() }

            entries.put(
                JSONObject().apply {
                    put("id", id)
                    put("templateOption", option.name)
                    put("themePreset", state.themePreset.id)
                    put("density", state.appearance.layoutDensity.code)
                    put("effectiveLanguage", state.appearance.effectiveLanguage(state.appLanguage).code)
                    put("fileName", pdfFile.name)
                    put("fileBytes", pdfFile.length())
                    put("pageCount", pageCount)
                    put("pageSizePt", "${widthPt}x${heightPt}")
                }
            )
            return pdfFile
        }

        // 1. Default Compact Bangla Royal Purple Invoice (all 5 visual elements ON)
        val st1 = buildState(
            ThemePreset.ROYAL_PURPLE, AppearanceMode.LIGHT, AppLanguage.BANGLA,
            PdfAppearancePreferences.DEFAULT
        )
        val firstFile = renderAndValidate(
            "01_live_invoice_compact_bn_purple",
            UdreSampleTemplateOption.INVOICE_A,
            st1,
            "01_live_preview_default_compact_bn_purple_p1.png"
        )

        // 2. Spacious Bilingual Ocean Teal Invoice -> stale firstFile must automatically be invalidated!
        val st2 = buildState(
            ThemePreset.OCEAN_TEAL, AppearanceMode.LIGHT, AppLanguage.BANGLA,
            PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.SPACIOUS,
                documentLanguage = PdfDocumentLanguage.BILINGUAL,
                hasExplicitLanguageOverride = true
            )
        )
        val secondFile = renderAndValidate(
            "02_live_invoice_spacious_bilingual_teal",
            UdreSampleTemplateOption.INVOICE_A,
            st2,
            "02_live_preview_spacious_bilingual_teal_p1.png"
        )
        val secondFileBytes = secondFile.length()
        assertFalse("Old cached preview must be deleted after state change", firstFile.exists())
        assertTrue(secondFile.exists())

        // 3. Minimal Mode (all 5 optional switches OFF, Standard English, Champagne Gold) -> zero blank boxes!
        val st3 = buildState(
            ThemePreset.CHAMPAGNE_GOLD, AppearanceMode.DARK, AppLanguage.ENGLISH,
            PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.STANDARD,
                documentLanguage = PdfDocumentLanguage.ENGLISH,
                hasExplicitLanguageOverride = true,
                showCompanyLogo = false,
                showProductThumbnails = false,
                showQrAndBarcodes = false,
                showSignatureArea = false,
                showNotesSection = false
            )
        )
        val minimalFile = renderAndValidate(
            "03_live_invoice_minimal_toggles_off_gold",
            UdreSampleTemplateOption.INVOICE_A,
            st3,
            "03_live_preview_minimal_toggles_off_gold_p1.png"
        )
        assertFalse("Stale secondFile must also be cleaned up when minimal state activates", secondFile.exists())
        assertTrue("Minimal mode PDF must remain valid & leaner than rich bilingual mode ($secondFileBytes B)", minimalFile.length() in 1_000L until secondFileBytes)

        // 4. Analytics (Template C) — Sage Green Bilingual
        val st4 = buildState(
            ThemePreset.SAGE_GREEN, AppearanceMode.LIGHT, AppLanguage.BANGLA,
            PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.STANDARD,
                documentLanguage = PdfDocumentLanguage.BILINGUAL,
                hasExplicitLanguageOverride = true
            )
        )
        renderAndValidate(
            "04_live_analytics_c_sage",
            UdreSampleTemplateOption.ANALYTICS_C,
            st4,
            "04_live_preview_analytics_c_sage_p1.png"
        )

        // 5. Financial P&L (Template F) — Graphite Dark Mode (must remain crisp #FFFFFF paper!)
        val st5 = buildState(
            ThemePreset.GRAPHITE, AppearanceMode.DARK, AppLanguage.BANGLA,
            PdfAppearancePreferences.DEFAULT
        )
        renderAndValidate(
            "05_live_financial_f_graphite",
            UdreSampleTemplateOption.FINANCIAL_F,
            st5,
            "05_live_preview_financial_f_graphite_p1.png"
        )

        // 6–8: Verify remaining 3 Master Templates (Statement B, Operations D, Voucher E) so all 6 are proven on-device!
        renderAndValidate("06_live_statement_b", UdreSampleTemplateOption.STATEMENT_B, st1)
        renderAndValidate("07_live_operations_d", UdreSampleTemplateOption.OPERATIONS_D, st1)
        renderAndValidate("08_live_voucher_e", UdreSampleTemplateOption.VOUCHER_E, st1)

        assertEquals(8, entries.length())
        val manifest = JSONObject().apply {
            put("phase", "Phase 9 — Document & PDF Appearance UI, Live 6-Template Preview & Delivery")
            put("totalVerifiedRenders", entries.length())
            put("entries", entries)
        }
        File(outRoot, "phase9_manifest.json").writeText(manifest.toString(2))
    }
}
