# ADVANCE ERP — UDRE Phase 2: Master PDF Design System & Dynamic Theme Integration

**Completion Date:** 2026-12-05  
**Base Commit:** `f0a7d63` (UDRE Phase 1)  
**Scope:** Centralized `core/pdf/udre/` Master Design System, Dynamic App Theme Synchronization, Embedded Bangla/English Typography, Multi-Currency/Date/Unicode-Safe Formatters, `PdfAppearancePreferences` Persistence + Portable Backup + Stale Preview Cache Invalidation. Existing legacy PDF generators remain intact as safe fallbacks until Phases 5–8.

---

## 1. Centralized Architecture (`core/pdf/udre/`)

| Module | File | Responsibility |
| :--- | :--- | :--- |
| Appearance & Policy | [`UdreAppearanceModels.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreAppearanceModels.kt) | `PdfLayoutDensity` (`Compact` default, `Standard`, `Spacious`), `PdfDocumentLanguage` (`Bangla`, `English`, `Bilingual`), `UdreDocumentFamily`, `UdrePageProfile` (`A4 Portrait/Landscape`, `80mm/58mm Thermal`, `Label 50x30 / A4 Stickers / Carton`), `PdfAppearancePreferences`, `UdreMandatoryFieldPolicy` |
| Theme Resolver | [`PdfThemeResolver.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/PdfThemeResolver.kt) | Synchronizes `ThemePreset` / future `ThemeLightSpec`+`ThemeDarkSpec` -> `UdreThemeTokens` with WCAG 2.1 contrast clamping, white paper invariant (`#FFFFFF`), 6-color `chartPalette`, and immutable financial semantic tokens |
| Design Tokens & Branding | [`UdreDesignTokens.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreDesignTokens.kt) | `UdreSpacingTokens` (including `ledgerPage1TopMaxRatio = 0.24f`), `UdreRadiusAndStrokeTokens`, `UdreTypographyScale` (`minReadableFloorPt >= 6.8pt` on A4), `UdreIconTokens`, `UdreTableStyleTokens`, `UdreBrandingResolver`, `UdreDesignSystem.resolve(...)` |
| Embedded Typography | [`UdreTypography.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreTypography.kt) | Bundles `Roboto` (`400`/`500`/`700`, `tnum` tabular figures) + `NotoSansBengaliUI-VF.ttf` (`wght` `400`/`500`/`600`/`700`), HarfBuzz `StaticLayout` measurement/drawing, and floor-clamped `drawFittedSingleLine` |
| Localization & Formatters | [`UdreFormatters.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreFormatters.kt) | `UdreLocalizer`, presentation-only `BDT`/`CNY`/`USD` currency formatting (preserving negative signs), 4-decimal FX rate display, date/range/page formatters, and Unicode-safe `sanitizePdfFileName` preventing `_____.pdf` |
| Lifecycle & Cache Control | [`PdfAppearanceManager.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/PdfAppearanceManager.kt) | `@Singleton` coordinator injected in `AdvanceErpApplication`, `ActivePdfDesignState` mirror (reading `ActiveDocumentTheme.currentPreset`), and `PdfPreviewCacheValidator` invalidating stale preview PDFs in `cache/udre_previews/` on theme/appearance changes |

---

## 2. Dynamic Theme Synchronization Pipeline

```text
User Theme Selection (ThemeManager / DataStore / ThemePreset)
  + App Language + PdfAppearancePreferences (UserPreferencesRepository)
        │
        ▼
  PdfAppearanceManager ──▶ ActiveDocumentTheme + ActivePdfDesignState
        │
        ▼
  PdfThemeResolver.resolve(preset, appearanceMode)
  [or resolveFromThemeSpecs(id, nameEn, nameBn, light, dark) for future themes]
        │
        ▼
  UdreDesignSystem.resolve(...) ──▶ UdreMasterTokens
  (White paper #FFFFFF invariant even in Dark Mode; WCAG >= 4.5 headers & >= 7.0 body)
        │
        ▼
  PdfPreviewCacheValidator (invalidates stale `cache/udre_previews/`, never exported files)
```

### Invariant Financial Semantic Rules Across Every Theme

| Financial / Audit Meaning | Fixed Color Family | Token | Foreground / Background / Border |
| :--- | :--- | :--- | :--- |
| Payment received / Positive profit / Settled | **Green** (Immutable) | `positiveGreen` | `#15803D` / `#DCFCE7` / `#86EFAC` |
| Outstanding / Partial payment / Low stock / Warning | **Amber** (Immutable) | `warningAmber` | `#B45309` / `#FEF3C7` / `#FCD34D` |
| Loss / Negative cash flow / Overdue / Cancelled / Reversed | **Red** (Immutable) | `dangerRed` | `#B91C1C` / `#FEE2E2` / `#FCA5A5` |
| Advance customer/supplier credit | **Blue** (Immutable) | `creditBlue` | `#1D4ED8` / `#DBEAFE` / `#93C5FD` |
| Neutral informational highlight / active theme pill | **Theme-based** | `neutralTheme` | Follows active `theme.primary` & tinted surface |

---

## 3. Persistence & Portable Backup Schema

- [`UserPreferencesRepository.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/datastore/UserPreferencesRepository.kt) stores `pdf_layout_density`, `pdf_document_language`, `pdf_language_explicit`, `pdf_show_company_logo`, `pdf_show_product_thumbnails`, `pdf_show_qr_barcodes`, `pdf_show_signature_area`, and `pdf_show_notes_section` (with NO independent PDF color theme selector).
- When `pdf_language_explicit` is `false`, `pdfAppearancePreferences` tracks the user's active `AppLanguage`.
- [`BackupArchiveContract.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/database/BackupArchiveContract.kt) and [`BackupRepositoryImpl.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/data/repository/BackupRepositoryImpl.kt) serialize/restore the 7 PDF appearance preferences inside `PortableBackupPreferences` while remaining backwards-compatible with pre-UDRE backup JSON.

---

## 4. Verification Summary & 6-Theme Specimen Matrix

- **JVM Unit Tests (`:app:testDebugUnitTest`)**: **`105` suites, `565/565` passed (`0` failures, `0` skipped)** including [`UdrePhase2DesignSystemTest.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/test/java/com/pocketdev/advance_erp/UdrePhase2DesignSystemTest.kt), `ThemeMigrationPhase4Test`, `DocumentThemeAndSelectionSafetyTest`, `ThemeEnginePhase1Test`, and `BackupAndRestoreValidationTest`.
- **On-Device Headless Instrumentation (`com.pocketdev.advance_erp2.communicationqa`)**: [`UdrePhase2DesignSystemAndroidTest.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/androidTest/java/com/pocketdev/advance_erp/udre/UdrePhase2DesignSystemAndroidTest.kt) passed **`OK (1 test)` in `2.936s`**:
  - Verified embedded `Roboto` + `NotoSansBengaliUI-VF.ttf` font loading.
  - Verified DataStore restart survival across recreated `ThemeManager` & `PdfAppearanceManager` scopes and stale preview purging.
  - Verified live `com.pocketdev.advance_erp2.v2` (`versionCode=3`, `firstInstallTime=2026-12-03 10:38:24`) untouched.

| Specimen | Mode / Density / Lang | Cache Signature / Verified Artifact |
| :--- | :--- | :--- |
| Royal Purple | Light / Compact / Bangla | [`01_theme_royal_purple.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase2-design-system/specimens/01_theme_royal_purple.png) |
| Graphite | Light / Compact / Bangla | [`02_theme_graphite.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase2-design-system/specimens/02_theme_graphite.png) |
| Ocean Teal | Light / Compact / Bangla | [`03_theme_ocean_teal.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase2-design-system/specimens/03_theme_ocean_teal.png) |
| Dusty Rose | Light / Compact / Bangla | [`04_theme_dusty_rose.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase2-design-system/specimens/04_theme_dusty_rose.png) |
| Champagne Gold | Light / Compact / Bangla | [`05_theme_champagne_gold.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase2-design-system/specimens/05_theme_champagne_gold.png) |
| Sage Green | Light / Compact / Bangla | [`06_theme_sage_green.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase2-design-system/specimens/06_theme_sage_green.png) |
| Ocean Teal Dark Mode | Dark / Compact / White Paper (`#FFFFFF`) | [`07_dark_mode_ocean_teal_white_paper.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase2-design-system/specimens/07_dark_mode_ocean_teal_white_paper.png) |
| Compact Bilingual | Royal Purple / Light / Compact / Bilingual | [`08_density_compact_bilingual.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase2-design-system/specimens/08_density_compact_bilingual.png) |
| Spacious Bangla | Sage Green / Light / Spacious / Bangla | [`09_density_spacious_bangla.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase2-design-system/specimens/09_density_spacious_bangla.png) |

> **Phase 4 Header Constraint Note:** Visual inspection of `09_density_spacious_bangla.png` confirmed that `UniversalDocumentHeader` (Phase 4) should always cap the left company title box width strictly by `rightReserveStartX - leftTextX - gap` so large `SPACIOUS` titles never touch right-aligned document titles.
