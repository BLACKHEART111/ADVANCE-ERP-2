package com.pocketdev.advance_erp

import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.PdfPreviewCacheValidator
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreMandatoryField
import com.pocketdev.advance_erp.core.pdf.udre.UdreMandatoryFieldPolicy
import com.pocketdev.advance_erp.core.pdf.udre.UdreSampleTemplateOption
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Phase 9 JVM Verification Suite:
 * Verifies PDF appearance preferences, app-theme/language synchronization, cache signature uniqueness,
 * stale preview invalidation, mandatory audit-field protection, and 6-template sample coverage.
 */
class UdrePhase9AppearanceAndPreviewTest {

    @Test
    fun documentLanguageResolution_followsAppLanguageUnlessExplicitlyOverridden() {
        val followApp = PdfAppearancePreferences(hasExplicitLanguageOverride = false)
        assertEquals(PdfDocumentLanguage.BANGLA, followApp.effectiveLanguage(AppLanguage.BANGLA))
        assertEquals(PdfDocumentLanguage.ENGLISH, followApp.effectiveLanguage(AppLanguage.ENGLISH))

        val bilingualOverride = PdfAppearancePreferences(
            documentLanguage = PdfDocumentLanguage.BILINGUAL,
            hasExplicitLanguageOverride = true
        )
        assertEquals(PdfDocumentLanguage.BILINGUAL, bilingualOverride.effectiveLanguage(AppLanguage.BANGLA))
        assertEquals(PdfDocumentLanguage.BILINGUAL, bilingualOverride.effectiveLanguage(AppLanguage.ENGLISH))

        val englishOverride = PdfAppearancePreferences(
            documentLanguage = PdfDocumentLanguage.ENGLISH,
            hasExplicitLanguageOverride = true
        )
        assertEquals(PdfDocumentLanguage.ENGLISH, englishOverride.effectiveLanguage(AppLanguage.BANGLA))
    }

    @Test
    fun cacheSignature_tracksThemeDensityLanguageAndAllFiveTogglesUniquely() {
        val base = PdfAppearancePreferences.DEFAULT
        val sigs = mutableSetOf<String>()

        ThemePreset.entries.forEach { preset ->
            sigs += PdfPreviewCacheValidator.computeSignature(preset, AppearanceMode.LIGHT, AppLanguage.BANGLA, base)
        }
        assertEquals(ThemePreset.entries.size, sigs.size)

        val densitySigs = PdfLayoutDensity.entries.map { d ->
            PdfPreviewCacheValidator.computeSignature(
                ThemePreset.ROYAL_PURPLE, AppearanceMode.LIGHT, AppLanguage.BANGLA,
                base.copy(layoutDensity = d)
            )
        }.toSet()
        assertEquals(PdfLayoutDensity.entries.size, densitySigs.size)

        val langSigs = setOf(
            PdfPreviewCacheValidator.computeSignature(
                ThemePreset.ROYAL_PURPLE, AppearanceMode.LIGHT, AppLanguage.BANGLA,
                base.copy(hasExplicitLanguageOverride = false)
            ),
            PdfPreviewCacheValidator.computeSignature(
                ThemePreset.ROYAL_PURPLE, AppearanceMode.LIGHT, AppLanguage.ENGLISH,
                base.copy(hasExplicitLanguageOverride = false)
            ),
            PdfPreviewCacheValidator.computeSignature(
                ThemePreset.ROYAL_PURPLE, AppearanceMode.LIGHT, AppLanguage.BANGLA,
                base.copy(documentLanguage = PdfDocumentLanguage.BILINGUAL, hasExplicitLanguageOverride = true)
            )
        )
        assertEquals(3, langSigs.size)

        val baseSig = PdfPreviewCacheValidator.computeSignature(ThemePreset.ROYAL_PURPLE, AppearanceMode.LIGHT, AppLanguage.BANGLA, base)
        listOf(
            base.copy(showCompanyLogo = false),
            base.copy(showProductThumbnails = false),
            base.copy(showQrAndBarcodes = false),
            base.copy(showSignatureArea = false),
            base.copy(showNotesSection = false)
        ).forEach { toggled ->
            val tSig = PdfPreviewCacheValidator.computeSignature(ThemePreset.ROYAL_PURPLE, AppearanceMode.LIGHT, AppLanguage.BANGLA, toggled)
            assertNotEquals("Each toggle must invalidate cache signature", baseSig, tSig)
        }
    }

    @Test
    fun stalePreviewInvalidation_deletesOnlyStaleCachesAndKeepsActiveSignature() {
        val tmpDir = Files.createTempDirectory("udre_phase9_cache_test_").toFile()
        try {
            val sigA = PdfPreviewCacheValidator.computeSignature(
                ThemePreset.ROYAL_PURPLE, AppearanceMode.LIGHT, AppLanguage.BANGLA,
                PdfAppearancePreferences.DEFAULT
            )
            val sigB = PdfPreviewCacheValidator.computeSignature(
                ThemePreset.OCEAN_TEAL, AppearanceMode.DARK, AppLanguage.BANGLA,
                PdfAppearancePreferences.DEFAULT.copy(layoutDensity = PdfLayoutDensity.SPACIOUS)
            )

            val staleFile = PdfPreviewCacheValidator.buildPreviewFileInDir(tmpDir, "udre_live_invoice_a", sigA).apply {
                writeText("STALE_PDF")
            }
            val freshFile = PdfPreviewCacheValidator.buildPreviewFileInDir(tmpDir, "udre_live_invoice_a", sigB).apply {
                writeText("FRESH_PDF")
            }

            assertFalse(PdfPreviewCacheValidator.isPreviewFresh(staleFile, sigB))
            assertTrue(PdfPreviewCacheValidator.isPreviewFresh(freshFile, sigB))

            val deletedCount = PdfPreviewCacheValidator.invalidateStalePreviewsInDir(tmpDir, sigB)
            assertEquals(1, deletedCount)
            assertFalse("Stale preview must be deleted", staleFile.exists())
            assertTrue("Active fresh preview must be preserved", freshFile.exists())
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun mandatoryFieldPolicy_andSixSampleTemplates_preserveAuditSafetyEvenWithAllOptionalTogglesOff() {
        val allOff = PdfAppearancePreferences(
            layoutDensity = PdfLayoutDensity.COMPACT,
            documentLanguage = PdfDocumentLanguage.BILINGUAL,
            hasExplicitLanguageOverride = true,
            showCompanyLogo = false,
            showProductThumbnails = false,
            showQrAndBarcodes = false,
            showSignatureArea = false,
            showNotesSection = false
        )

        UdreMandatoryField.entries.forEach { field ->
            assertTrue("Mandatory field $field must remain visible", UdreMandatoryFieldPolicy.isMandatoryVisible(field, allOff))
        }
        assertFalse(UdreMandatoryFieldPolicy.shouldShowQrOrBarcode(UdreDocumentFamily.COMMERCIAL_A, allOff))
        assertTrue(
            "Functional barcode labels must still render barcode even if decorative QRs are turned off",
            UdreMandatoryFieldPolicy.shouldShowQrOrBarcode(UdreDocumentFamily.BARCODE_LABEL, allOff)
        )

        // All 6 Master Templates must be represented in live preview switcher
        assertEquals(6, UdreSampleTemplateOption.entries.size)
        val families = UdreSampleTemplateOption.entries.map { it.family }.toSet()
        assertEquals(6, families.size)

        // Typography & spacing scales must respond to density changes on white paper
        val compactTokens = UdreDesignSystem.resolve(ThemePreset.ROYAL_PURPLE, AppearanceMode.DARK, allOff)
        val spaciousTokens = UdreDesignSystem.resolve(ThemePreset.ROYAL_PURPLE, AppearanceMode.DARK, allOff.copy(layoutDensity = PdfLayoutDensity.SPACIOUS))
        assertTrue(spaciousTokens.typography.tableCellPt > compactTokens.typography.tableCellPt)
        assertTrue(spaciousTokens.spacing.sectionGapPt > compactTokens.spacing.sectionGapPt)
        assertEquals(compactTokens.theme.pageBackground, spaciousTokens.theme.pageBackground)
    }
}
