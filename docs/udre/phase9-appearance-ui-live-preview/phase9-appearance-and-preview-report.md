# UDRE Phase 9 Report — Settings UI, Live 6-Template PDF Preview, Reactive Cache Invalidation & Unified Print/Share

- **Date**: 2026-12-06
- **Scope**: Phase 9 of 10 (`Settings → Document & PDF Appearance` studio, real-time 6-template preview, reactive cache invalidation across ViewModels, and unified Print/Share/`FileProvider` delivery via `PdfViewerDialog` & `UdreDocumentDeliveryHelper`).
- **Pre-existing Live App Safety**: Production package `com.pocketdev.advance_erp2.v2` (`versionCode=3`, `versionName=1.0-v2`, `firstInstallTime=2026-12-03 10:38:24`) remained untouched; all on-device execution ran headlessly strictly inside `com.pocketdev.advance_erp2.communicationqa`.

---

## 1. Delivered Components & Architecture

### A. Unified Print, Share, `FileProvider` & Page Bitmap Renderer
- Created [UdreDocumentDeliveryHelper.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreDocumentDeliveryHelper.kt):
  - `resolveFileProviderUri(context, file)` resolving `${context.packageName}.fileprovider`.
  - `createViewPdfIntent` and `createSharePdfIntent` attaching `ClipData` and `Intent.FLAG_GRANT_READ_URI_PERMISSION`.
  - `openPdfExternally`, `sharePdf`, and `printPdf` (Android `PrintManager` + `PdfRenderer`-based portrait/landscape ISO A4 media size auto-detection).
  - `renderPreviewPage` returning `RenderedPdfPreviewPage` (`bitmap`, `pageIndex`, `pageCount`, `fileSizeBytes`) on opaque white `ARGB_8888`.
- Upgraded [PdfViewerDialog.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/PdfViewerDialog.kt):
  - Preserved exact composable signature while replacing metadata-only card with inline multi-page live `PdfRenderer` preview (`Dispatchers.IO`), previous/next page navigation, and Open / Print / Share delivery via `UdreDocumentDeliveryHelper`.
  - Zero hardcoded hex literals (`ThemeMigrationPhase4Test` compliant).

### B. Real-Time 6-Template Sample Generator & Appearance Manager
- Extended [PdfAppearanceManager.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/PdfAppearanceManager.kt) with `suspend fun clearDocumentLanguageOverride()` for the **"Follow App Language"** mode while preserving both `internal` and `@Inject` constructors.
- Created [UdreLiveSamplePreviewGenerator.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreLiveSamplePreviewGenerator.kt):
  - Defines `UdreSampleTemplateOption` covering all 6 master templates (`INVOICE_A`, `STATEMENT_B`, `ANALYTICS_C`, `OPERATIONS_D`, `VOUCHER_E`, `FINANCIAL_F`).
  - Generates cached preview PDFs under `cache/udre_previews/` keyed by `state.cacheSignature` and automatically cleans stale files via `PdfPreviewCacheValidator.invalidateStalePreviews(...)`.
  - Generates theme-tinted sample product thumbnails (`sample_item_${tokens.theme.presetId}_$idx.png`) under `cache/udre_preview_assets/` so theme switches immediately update thumbnail accents.

### C. `Settings → Document & PDF Appearance` UI & Navigation Wiring
- Created [PdfAppearanceViewModel.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/settings/pdfappearance/PdfAppearanceViewModel.kt):
  - Combines `pdfAppearanceManager.effectiveState`, `settingsRepository.getBusinessProfile()`, `_selectedTemplate`, and `_previewPageIndex` to re-render preview pages on `Dispatchers.IO` with safe two-slot bitmap retirement.
- Created [PdfAppearanceSettingsScreen.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/settings/pdfappearance/PdfAppearanceSettingsScreen.kt):
  - Synced active app-theme indicator banner, 6-template preview switcher with Full View / Print / Share controls, `PdfLayoutDensity` selector (`Compact`, `Standard`, `Spacious`), `PdfDocumentLanguage` selector (including Follow App Language), 5 optional visual element toggles with audit-safety notice (`UdreMandatoryFieldPolicy`), and sticky **Reset to Default** action.
  - Zero hardcoded hex colors (`ThemeMigrationPhase4Test` compliant).
- Wired Settings & Navigation:
  - [SettingsViewModel.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/settings/SettingsViewModel.kt): Exposes `pdfAppearance: PdfAppearancePreferences` in `SettingsUiState`.
  - [SettingsScreen.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/settings/SettingsScreen.kt): Added dedicated launch card (`settings_open_pdf_appearance`) and Communication Hub shortcut (`settings_hub_pdf_appearance`).
  - [AdvanceErpNavGraph.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/navigation/AdvanceErpNavGraph.kt): Added `Destinations.PDF_APPEARANCE = "pdf_appearance"`.

### D. Reactive Stale-Cache Invalidation Across ViewModels
- [CommunicationViewModel.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/communication/CommunicationViewModel.kt): Observes `pdfAppearanceManager.effectiveState.map { it.cacheSignature }.distinctUntilChanged().drop(1)` to invalidate and regenerate active PDF / Image Cards on theme, density, language, or visual toggle changes.
- [DashboardViewModel.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/dashboard/DashboardViewModel.kt) and [BusinessControlCenterViewModel.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/controlcenter/BusinessControlCenterViewModel.kt): Observe `(selectedThemePreset, selectedLanguage, pdfAppearancePreferences)` changes and automatically clear cached generated/preview PDF state so stale renders are never re-opened.

---

## 2. Verification Results

### JVM Verification (`:app:testCommunicationqaUnitTest`)
- **Result**: **`112` suites, `592/592` tests passed (`0` failures, `0` errors, `0` skipped)**.
- Covers new [UdrePhase9AppearanceAndPreviewTest.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/test/java/com/pocketdev/advance_erp/UdrePhase9AppearanceAndPreviewTest.kt) (`4/4` passed: language override resolution, unique cache signatures across all theme presets/densities/languages/5 toggles, stale preview invalidation, mandatory audit field preservation + 6 template coverage) and [ThemeMigrationPhase4Test.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/test/java/com/pocketdev/advance_erp/ThemeMigrationPhase4Test.kt) (`4/4` passed, confirming zero hex color regressions).

### Headless On-Device Verification (`.communicationqa`)
- Executed [UdrePhase9LivePreviewAndroidTest.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/androidTest/java/com/pocketdev/advance_erp/udre/UdrePhase9LivePreviewAndroidTest.kt) on `emulator-5554` (`PMX110`) -> **`OK (1 test)` in `2.296s`**.
- [phase9_manifest.json](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase9-appearance-ui-live-preview/phase9_manifest.json) verified **`8/8` renders** across all 6 master templates (`INVOICE_A`, `STATEMENT_B`, `ANALYTICS_C`, `OPERATIONS_D`, `VOUCHER_E`, `FINANCIAL_F`), plus automatic stale-cache deletion (`firstFile` deleted upon `st2`, `secondFile` deleted upon `st3`) and `FileProvider` View/Share intents.
- Visually inspected all **5** pulled PNG renders via `read_file`:
  1. [01_live_preview_default_compact_bn_purple_p1.png](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase9-appearance-ui-live-preview/renders/01_live_preview_default_compact_bn_purple_p1.png) — Royal Purple, Compact, Bangla (`212,953 B` PDF): crisp header, theme-tinted sample thumbnails, QR & signature aligned cleanly.
  2. [02_live_preview_spacious_bilingual_teal_p1.png](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase9-appearance-ui-live-preview/renders/02_live_preview_spacious_bilingual_teal_p1.png) — Ocean Teal, Spacious, Bilingual (`195,599 B` PDF): spacious multi-line bilingual table rows, teal-tinted sample thumbnails, zero clipping.
  3. [03_live_preview_minimal_toggles_off_gold_p1.png](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase9-appearance-ui-live-preview/renders/03_live_preview_minimal_toggles_off_gold_p1.png) — Champagne Gold Dark Mode check, Standard, English, all 5 optional toggles OFF (`91,419 B` PDF): crisp white paper even under `AppearanceMode.DARK`, optional sections collapsed with zero blank boxes, all mandatory totals/billing fields intact.
  4. [04_live_preview_analytics_c_sage_p1.png](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase9-appearance-ui-live-preview/renders/04_live_preview_analytics_c_sage_p1.png) — Sage Green, Standard, Bilingual, Template C (`165,859 B` PDF): KPI grid, vector comparison bars, profitability table, green Net Profit banner.
  5. [05_live_preview_financial_f_graphite_p1.png](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase9-appearance-ui-live-preview/renders/05_live_preview_financial_f_graphite_p1.png) — Graphite Dark Mode check, Compact, Bangla, Template F (`186,862 B` PDF): crisp white paper, multi-section P&L statement, audited Net Profit margin callout, 3-column signature bar.
