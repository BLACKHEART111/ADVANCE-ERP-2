package com.pocketdev.advance_erp

import androidx.compose.ui.graphics.Color
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.pocketdev.advance_erp.core.database.BackupArchiveContract
import com.pocketdev.advance_erp.core.database.PortableBackupPreferences
import com.pocketdev.advance_erp.core.datastore.UserPreferencesRepository
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.PdfPreviewCacheValidator
import com.pocketdev.advance_erp.core.pdf.udre.PdfThemeResolver
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdreMandatoryField
import com.pocketdev.advance_erp.core.pdf.udre.UdreMandatoryFieldPolicy
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.DocumentThemePalette
import com.pocketdev.advance_erp.core.theme.FinancialSemanticStatus
import com.pocketdev.advance_erp.core.theme.ThemeDarkSpec
import com.pocketdev.advance_erp.core.theme.ThemeLightSpec
import com.pocketdev.advance_erp.core.theme.ThemePreset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

@OptIn(ExperimentalCoroutinesApi::class)
class UdrePhase2DesignSystemTest {

    @Test
    fun allSixThemes_resolveDistinctPrintSafeTokens_whitePaperEvenInDarkMode_andWcagContrast() {
        val lightTokens = ThemePreset.entries.map { PdfThemeResolver.resolve(it, AppearanceMode.LIGHT) }
        val darkTokens = ThemePreset.entries.map { PdfThemeResolver.resolve(it, AppearanceMode.DARK) }

        assertEquals(6, lightTokens.size)
        assertEquals(6, lightTokens.map { it.primary }.toSet().size)
        assertEquals(6, lightTokens.map { it.primaryDeep }.toSet().size)

        (lightTokens + darkTokens).forEach { tokens ->
            assertEquals(
                "Preset ${tokens.presetId} must stay white-background print-safe",
                DocumentThemePalette.PAGE_WHITE,
                tokens.pageBackground
            )

            val headerStartContrast = PdfThemeResolver.wcagContrastRatio(tokens.onHeaderPrimary, tokens.headerGradientStart)
            val headerEndContrast = PdfThemeResolver.wcagContrastRatio(tokens.onHeaderPrimary, tokens.headerGradientEnd)
            val tableStartContrast = PdfThemeResolver.wcagContrastRatio(tokens.tableHeaderText, tokens.tableHeaderStart)
            val tableEndContrast = PdfThemeResolver.wcagContrastRatio(tokens.tableHeaderText, tokens.tableHeaderEnd)
            val bodyContrast = PdfThemeResolver.wcagContrastRatio(tokens.textPrimary, tokens.pageBackground)

            assertTrue("Header start contrast too low for ${tokens.presetId}: $headerStartContrast", headerStartContrast >= 4.5)
            assertTrue("Header end contrast too low for ${tokens.presetId}: $headerEndContrast", headerEndContrast >= 4.5)
            assertTrue("Table start contrast too low for ${tokens.presetId}: $tableStartContrast", tableStartContrast >= 4.5)
            assertTrue("Table end contrast too low for ${tokens.presetId}: $tableEndContrast", tableEndContrast >= 4.5)
            assertTrue("Body text contrast too low for ${tokens.presetId}: $bodyContrast", bodyContrast >= 7.0)
            assertEquals(6, tokens.chartPalette.size)
        }
    }

    @Test
    fun futureCustomThemeSpecs_deriveContrastyPrintSafeTokensAutomatically() {
        // Extreme overly bright pastel primary + neon accent (tests algorithmic clamping)
        val pastelTheme = PdfThemeResolver.resolveFromThemeSpecs(
            id = "future_pastel_sunburst",
            nameEn = "Sunburst",
            nameBn = "সানবার্স্ট",
            light = ThemeLightSpec(
                primary = Color(0xFFFFD54F),
                accent = Color(0xFFA7F3D0),
                background = Color(0xFFFFFBEB),
                container = Color(0xFFFEF3C7)
            ),
            dark = ThemeDarkSpec(
                background = Color(0xFF1F1B12),
                surface = Color(0xFF2D2719),
                accent = Color(0xFFFDE68A),
                container = Color(0xFF433822)
            )
        )

        // Deep midnight sapphire theme
        val midnightTheme = PdfThemeResolver.resolveFromThemeSpecs(
            id = "future_midnight_blue",
            nameEn = "Midnight Sapphire",
            nameBn = "মিডনাইট নীল",
            light = ThemeLightSpec(
                primary = Color(0xFF1E3A8A),
                accent = Color(0xFF0284C7),
                background = Color(0xFFF0F6FF),
                container = Color(0xFFDBEAFE)
            ),
            dark = ThemeDarkSpec(
                background = Color(0xFF0F172A),
                surface = Color(0xFF1E293B),
                accent = Color(0xFF38BDF8),
                container = Color(0xFF1E3A5F)
            )
        )

        listOf(pastelTheme, midnightTheme).forEach { tokens ->
            assertEquals(DocumentThemePalette.PAGE_WHITE, tokens.pageBackground)
            assertTrue(PdfThemeResolver.wcagContrastRatio(tokens.onHeaderPrimary, tokens.headerGradientStart) >= 4.5)
            assertTrue(PdfThemeResolver.wcagContrastRatio(tokens.onHeaderPrimary, tokens.headerGradientEnd) >= 4.5)
            assertTrue(PdfThemeResolver.wcagContrastRatio(tokens.tableHeaderText, tokens.tableHeaderStart) >= 4.5)
            assertTrue(PdfThemeResolver.wcagContrastRatio(tokens.textPrimary, tokens.pageBackground) >= 7.0)
            assertEquals(6, tokens.chartPalette.size)
        }
        assertNotEquals(pastelTheme.primary, midnightTheme.primary)
        assertNotEquals(pastelTheme.accent, midnightTheme.accent)
    }

    @Test
    fun financialSemanticColors_stayInvariantAcrossThemes_whileNeutralBadgeFollowsTheme() {
        val purple = PdfThemeResolver.resolve(ThemePreset.ROYAL_PURPLE).semantic
        val teal = PdfThemeResolver.resolve(ThemePreset.OCEAN_TEAL).semantic
        val gold = PdfThemeResolver.resolve(ThemePreset.CHAMPAGNE_GOLD).semantic

        // Green / Amber / Red / Blue remain identical across themes
        assertEquals(purple.positiveGreen, teal.positiveGreen)
        assertEquals(purple.warningAmber, teal.warningAmber)
        assertEquals(purple.dangerRed, teal.dangerRed)
        assertEquals(purple.creditBlue, gold.creditBlue)

        // Signed helper maps profit/positive -> Green, loss/negative/cancelled -> Red, zero -> neutral theme
        assertEquals(purple.positiveGreen, purple.forSignedFinancialMetric(125_000L))
        assertEquals(purple.dangerRed, purple.forSignedFinancialMetric(-45_000L))
        assertEquals(purple.dangerRed, purple.forSignedFinancialMetric(125_000L, isCancelledOrReversed = true))
        assertEquals(purple.neutralTheme, purple.forSignedFinancialMetric(0L))
        assertEquals(teal.warningAmber, teal.forFinancialStatus(FinancialSemanticStatus.OUTSTANDING))

        // Neutral badge changes dynamically with active theme
        assertNotEquals(purple.neutralTheme.foreground, teal.neutralTheme.foreground)
    }

    @Test
    fun densityAndPageProfiles_preserveReadableFloors_andMandatoryFieldPolicy() {
        val compactLedger = UdreDesignSystem.resolve(
            preset = ThemePreset.OCEAN_TEAL,
            appearance = PdfAppearancePreferences.DEFAULT,
            family = UdreDocumentFamily.LEDGER_STATEMENT_B,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val spaciousLedger = UdreDesignSystem.resolve(
            preset = ThemePreset.OCEAN_TEAL,
            appearance = PdfAppearancePreferences.DEFAULT.copy(layoutDensity = PdfLayoutDensity.SPACIOUS),
            family = UdreDocumentFamily.LEDGER_STATEMENT_B,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )

        assertEquals(PdfLayoutDensity.COMPACT, PdfAppearancePreferences.DEFAULT.layoutDensity)
        assertEquals(0.24f, compactLedger.spacing.ledgerPage1TopMaxRatio, 0.0001f)
        assertTrue(compactLedger.typography.minReadableFloorPt >= 6.8f)
        assertTrue(compactLedger.typography.tableCellPt >= compactLedger.typography.minReadableFloorPt)
        assertTrue(spaciousLedger.spacing.tableRowMinHeightPt > compactLedger.spacing.tableRowMinHeightPt)

        // Mandatory fields cannot be hidden even if all optional appearance toggles are turned off
        val minimalistPrefs = PdfAppearancePreferences(
            showCompanyLogo = false,
            showProductThumbnails = false,
            showQrAndBarcodes = false,
            showSignatureArea = false,
            showNotesSection = false
        )
        UdreMandatoryField.entries.forEach { field ->
            assertTrue(
                "Mandatory field $field must remain visible",
                UdreMandatoryFieldPolicy.isMandatoryVisible(field, minimalistPrefs)
            )
        }
        assertFalse(UdreMandatoryFieldPolicy.shouldShowQrOrBarcode(UdreDocumentFamily.COMMERCIAL_A, minimalistPrefs))
        assertTrue(UdreMandatoryFieldPolicy.shouldShowQrOrBarcode(UdreDocumentFamily.BARCODE_LABEL, minimalistPrefs))
    }

    @Test
    fun formattersAndLocalizer_handleMultiCurrency_bilingualLabels_andBanglaFilenames() {
        assertEquals("৳ ১,২৩৪.৫০", UdreFormatters.formatMoneyMinor(123_450L, "BDT", PdfDocumentLanguage.BANGLA))
        assertEquals("-৳ ১,২০০.০০", UdreFormatters.formatMoneyMinor(-120_000L, "BDT", PdfDocumentLanguage.BANGLA))
        assertEquals("CNY 15,000.00", UdreFormatters.formatMoneyMinor(1_500_000L, "CNY", PdfDocumentLanguage.ENGLISH))
        assertEquals("USD 1,200.00", UdreFormatters.formatMoneyMinor(120_000L, "USD", PdfDocumentLanguage.BILINGUAL))
        assertEquals("CNY @ 17.0000 BDT", UdreFormatters.formatExchangeRate("১৭.০০০০", "CNY", "BDT"))

        assertEquals("পৃষ্ঠা ১ / ৩", UdreFormatters.formatPageNumber(1, 3, PdfDocumentLanguage.BANGLA))
        assertEquals("Page 2 of 5", UdreFormatters.formatPageNumber(2, 5, PdfDocumentLanguage.ENGLISH))
        assertTrue(UdreFormatters.formatPageNumber(1, 2, PdfDocumentLanguage.BILINGUAL).contains("Page 1 of 2"))

        assertEquals(
            "লেনদেনের বিবরণ / Transaction Details",
            UdreLocalizer.text("লেনদেনের বিবরণ", "Transaction Details", PdfDocumentLanguage.BILINGUAL)
        )

        // Regression test for legacy ControlCenterPdfGenerator ____.pdf Bangla filename bug
        val safeBanglaName = UdreFormatters.sanitizePdfFileName(
            rawTitle = "ব্যবসা নিয়ন্ত্রণ কেন্দ্র সার্বিক রিপোর্ট",
            referenceCode = "INV-2025-1001"
        )
        assertTrue("Expected non-underscore Bangla filename: $safeBanglaName", safeBanglaName.contains("ব্যবসা_নিয়ন্ত্রণ_কেন্দ্র"))
        assertTrue(safeBanglaName.endsWith("_INV-2025-1001.pdf"))
        assertFalse(safeBanglaName.startsWith("____"))
    }

    @Test
    fun preferencesPersistence_previewCacheInvalidation_andBackupRoundTrip() = runTest {
        val tempDir = Files.createTempDirectory("udre_phase2_prefs_test").toFile()
        try {
            val dsFile = File(tempDir, "test_prefs.preferences_pb")
            val ds = PreferenceDataStoreFactory.create(scope = backgroundScope) { dsFile }
            val repo = UserPreferencesRepository(ds)

            // Default state follows AppLanguage (BANGLA) and COMPACT density
            assertEquals(PdfAppearancePreferences.DEFAULT, repo.pdfAppearancePreferences.first())

            // App language change updates derived PDF language when no explicit override was set
            repo.setLanguage(AppLanguage.ENGLISH)
            val afterAppLangChange = repo.pdfAppearancePreferences.first()
            assertEquals(PdfDocumentLanguage.ENGLISH, afterAppLangChange.documentLanguage)
            assertFalse(afterAppLangChange.hasExplicitLanguageOverride)

            // Explicit PDF appearance edits persist
            repo.setPdfLayoutDensity(PdfLayoutDensity.SPACIOUS)
            repo.setPdfDocumentLanguage(PdfDocumentLanguage.BILINGUAL)
            repo.setPdfShowCompanyLogo(false)
            repo.setPdfShowProductThumbnails(false)
            repo.setPdfShowQrAndBarcodes(false)
            repo.setPdfShowSignatureArea(false)
            repo.setPdfShowNotesSection(false)

            val saved = repo.pdfAppearancePreferences.first()
            assertEquals(PdfLayoutDensity.SPACIOUS, saved.layoutDensity)
            assertEquals(PdfDocumentLanguage.BILINGUAL, saved.documentLanguage)
            assertTrue(saved.hasExplicitLanguageOverride)
            assertFalse(saved.showCompanyLogo)
            assertFalse(saved.showProductThumbnails)
            assertFalse(saved.showQrAndBarcodes)
            assertFalse(saved.showSignatureArea)
            assertFalse(saved.showNotesSection)

            // Backup round-trip + staged preference restore preserves every PDF option
            val portable = PortableBackupPreferences(
                appTheme = AppearanceMode.DARK.code,
                appLanguage = AppLanguage.BANGLA.code,
                themePresetId = ThemePreset.OCEAN_TEAL.id,
                pdfLayoutDensity = saved.layoutDensity.code,
                pdfDocumentLanguage = saved.documentLanguage.code,
                pdfShowCompanyLogo = saved.showCompanyLogo,
                pdfShowProductThumbnails = saved.showProductThumbnails,
                pdfShowQrBarcodes = saved.showQrAndBarcodes,
                pdfShowSignatureArea = saved.showSignatureArea,
                pdfShowNotesSection = saved.showNotesSection
            )
            val encoded = BackupArchiveContract.encodePreferencesJson(portable)
            val decoded = BackupArchiveContract.decodePreferencesJson(encoded)
            assertEquals(portable, decoded)

            repo.resetPdfAppearanceToDefault()
            assertEquals(
                PdfAppearancePreferences.DEFAULT.copy(
                    documentLanguage = PdfDocumentLanguage.ENGLISH,
                    hasExplicitLanguageOverride = false
                ),
                repo.pdfAppearancePreferences.first()
            )
            repo.setLanguage(AppLanguage.BANGLA)
            assertEquals(PdfAppearancePreferences.DEFAULT, repo.pdfAppearancePreferences.first())

            repo.applyRestoredPortablePreferences(
                prefs = decoded,
                targetFilesDirPath = tempDir.absolutePath,
                restoredDbLogoPath = null,
                fallbackAvatarPath = null
            )
            assertEquals(saved, repo.pdfAppearancePreferences.first())

            // Stale preview cache invalidation on theme switch leaves exported PDFs untouched
            val previewDir = File(tempDir, "udre_previews").apply { mkdirs() }
            val exportedPdf = File(tempDir, "exported_invoice.pdf").apply { writeText("EXPORTED") }

            val sigPurple = PdfPreviewCacheValidator.computeSignature(
                preset = ThemePreset.ROYAL_PURPLE,
                appearanceMode = AppearanceMode.LIGHT,
                appLanguage = AppLanguage.BANGLA,
                appearance = PdfAppearancePreferences.DEFAULT
            )
            val sigTeal = PdfPreviewCacheValidator.computeSignature(
                preset = ThemePreset.OCEAN_TEAL,
                appearanceMode = AppearanceMode.LIGHT,
                appLanguage = AppLanguage.BANGLA,
                appearance = PdfAppearancePreferences.DEFAULT
            )
            assertNotEquals(sigPurple, sigTeal)

            val stalePreview = PdfPreviewCacheValidator.buildPreviewFileInDir(previewDir, "inv_1001", sigPurple).apply {
                writeText("OLD_PREVIEW")
            }
            val freshPreview = PdfPreviewCacheValidator.buildPreviewFileInDir(previewDir, "inv_1001", sigTeal).apply {
                writeText("NEW_PREVIEW")
            }

            assertFalse(PdfPreviewCacheValidator.isPreviewFresh(stalePreview, sigTeal))
            assertTrue(PdfPreviewCacheValidator.isPreviewFresh(freshPreview, sigTeal))
            val removed = PdfPreviewCacheValidator.invalidateStalePreviewsInDir(previewDir, sigTeal)
            assertEquals(1, removed)
            assertFalse(stalePreview.exists())
            assertTrue(freshPreview.exists())
            assertTrue(exportedPdf.exists())

            // ActivePdfDesignState ThreadLocal isolation check
            val sigOverride = ActivePdfDesignState.withOverrides(
                themePreset = ThemePreset.CHAMPAGNE_GOLD,
                appearanceMode = AppearanceMode.DARK
            ) {
                ActivePdfDesignState.currentCacheSignature()
            }
            assertTrue(sigOverride.startsWith("champagne_gold_dark_"))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
