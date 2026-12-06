# Deliverable #5 — Theme Synchronization & Appearance Verification Matrix

## 1. On-Device 6-Theme × Light/Dark × Language × Density Matrix (`phase10_theme_and_stress_manifest.json`)

Every application theme resolves dynamically through [PdfThemeResolver.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/PdfThemeResolver.kt) with **immutable financial semantic colors** (`positiveGreen`, `warningAmber`, `dangerRed`, `creditBlue`) and strict **`#FFFFFF` crisp white paper** in both Light and Dark modes:

| Preset | Mode | App Lang | Doc Lang | Density | Verified Document | Pages / Bytes | Paper Background Check |
| :--- | :---: | :---: | :---: | :---: | :--- | ---: | :--- |
| `royal_purple` | `LIGHT` | `bn` | `bn` | `compact` | Template A Invoice (`INV-2025-1001`) | 1p / 708,895 B | `#FFFFFF` (`-1`) verified |
| `ocean_teal` | `LIGHT` | `bn` | `bilingual` | `spacious` | Template A Invoice (`INV-2025-1001`) | 2p / 692,316 B | `#FFFFFF` (`-1`) + [11_matrix_ocean_teal_bilingual_spacious_p1.png](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase10-final-verification/renders/11_matrix_ocean_teal_bilingual_spacious_p1.png) |
| `sage_green` | `LIGHT` | `bn` | `bilingual` | `standard` | Template C Import Vault Portfolio | 3p / 315,243 B | `#FFFFFF` (`-1`) + [12_matrix_sage_green_analytics_bilingual_p1.png](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase10-final-verification/renders/12_matrix_sage_green_analytics_bilingual_p1.png) |
| `dusty_rose` | `LIGHT` | `bn` | `bn` | `standard` | Template E Payment Receipt (`CP-2025-501`) | 1p / 696,037 B | `#FFFFFF` (`-1`) + [13_matrix_dusty_rose_voucher_bn_p1.png](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase10-final-verification/renders/13_matrix_dusty_rose_voucher_bn_p1.png) |
| `champagne_gold` | **`DARK`** | `en` | `en` | `standard` | Template A Invoice (`INV-2025-1001`) | 1p / 593,419 B | **Pixel `#FFFFFF` asserted** + [14_matrix_champagne_gold_dark_en_p1.png](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase10-final-verification/renders/14_matrix_champagne_gold_dark_en_p1.png) |
| `graphite` | **`DARK`** | `bn` | `bn` | `compact` | Template F Profit & Loss (`FIN-PNL`) | 2p / 198,497 B | **Pixel `#FFFFFF` asserted** |

---

## 2. Dynamic Future-Theme Support, Settings Persistence & Cache Invalidation

1. **No Independent PDF Theme Selector**: PDF color branding strictly tracks the app's single source of truth (`ThemeManager` / `UserPreferencesRepository.selectedThemePreset`).
2. **Future Themes Supported Automatically**: `PdfThemeResolver.resolveFromThemeSpecs(ThemeLightSpec, ThemeDarkSpec)` derives luminance-clamped `primaryDeep`, `primary`, `secondary`, `accent`, header/footer gradients, table headers, borders, and neutral info badges dynamically for any new `ThemePreset` without duplicating theme switch blocks.
3. **Persistence Across App Restart & Backup/Restore**: `PdfAppearancePreferences` (`layoutDensity`, `documentLanguage`, `hasExplicitLanguageOverride`, `showCompanyLogo`, `showProductThumbnails`, `showQrAndBarcodes`, `showSignatureArea`, `showNotesSection`) persists in DataStore and portable backups (`BackupArchiveContract.kt`, `BackupRepositoryImpl.kt`).
4. **Zero-Hex Compose UI Compliance**: `ThemeMigrationPhase4Test` (`4/4` passed) verifies zero hardcoded hex literals in `feature/`, `navigation/`, and `PdfViewerDialog.kt`.
5. **Reactive Stale-Preview Invalidation**: Verified across [PdfAppearanceManager.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/PdfAppearanceManager.kt) (`ActivePdfDesignState.cacheSignatureFlow` + `PdfPreviewCacheValidator.invalidateStalePreviews`), [CommunicationViewModel.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/communication/CommunicationViewModel.kt), [DashboardViewModel.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/dashboard/DashboardViewModel.kt), [BusinessControlCenterViewModel.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/controlcenter/BusinessControlCenterViewModel.kt), [PoShareDialog.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/imports/PoShareDialog.kt), and [ImportVaultRootScreen.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/importvault/ImportVaultRootScreen.kt).
