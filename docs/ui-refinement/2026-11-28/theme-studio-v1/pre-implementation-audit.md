# ADVANCE ERP — Dynamic Theme Studio V1.0: Pre-Implementation Audit

**Audit Date:** 2026-11-28  
**Target Package:** `com.pocketdev.advance_erp2` (Room schema v16 untouched)  
**Baseline Commit:** `82b783b`

---

## 1. Current Theme Architecture Summary

- **`Theme.kt` (`core/designsystem/Theme.kt`)**:
  - Exposes `AdvanceErpTheme(darkTheme: Boolean, content: @Composable () -> Unit)` with a single static `LightColorScheme` and `DarkColorScheme` (Royal Purple + Teal).
  - Provides `LocalIsDarkTheme`, `LocalDrawerTokens`, `LocalSettingsTokens`, and `LocalDashboardTokens`.
- **`Color.kt` (`core/designsystem/Color.kt`)**:
  - Provides composable getters for `PrimaryPurple`, `SecondaryTeal`, `ERPBackground`, `ERPSurface`, `TextPrimary`, `TextSecondary` reading `MaterialTheme.colorScheme`.
  - Contains hardcoded `StatusSuccess`, `StatusWarning`, `StatusInfo` colors using surface luminance checks rather than centralized gentle semantic tokens.
  - Still holds static constants (`PrimaryPurpleDark`, `DeepNavy*`, `Drawer*`).
- **`DashboardThemeTokens.kt`, `DrawerThemeTokens.kt`, `SettingsThemeTokens.kt`**:
  - Define immutable screen-specific token classes with static `Light*Tokens` and `Dark*Tokens` instances (350 hardcoded `Color(0x...)` references across the three files).
- **`UserPreferencesRepository.kt` (`core/datastore/UserPreferencesRepository.kt`) & `MainActivity.kt`**:
  - Persists only `"app_theme"` (`"system"`, `"light"`, `"dark"`). No preset ID, `ThemeManager`, `ThemeRepository`, `ThemeViewModel`, `ThemeDesignTokens`, or `SemanticColors` exist yet.
- **`BackupArchiveContract.kt` (`core/database/BackupArchiveContract.kt`)**:
  - Serializes `PortableBackupPreferences` (`preferences.json`) in backup ZIPs; currently captures `appTheme` (`system`/`light`/`dark`) without `themePresetId`.

---

## 2. Hardcoded Color Audit (`app/src/main/java/com/pocketdev/advance_erp/`)

### A. UI & Design System Files Requiring Centralized Theme Migration (38 files, 918 occurrences)

| File | Occurrences | Migration Phase |
|---|---:|---|
| `core/designsystem/DrawerThemeTokens.kt` | 132 | Phase 1 (dynamic builder) + Phase 2 |
| `core/designsystem/DashboardThemeTokens.kt` | 128 | Phase 1 (dynamic builder) + Phase 3 |
| `feature/sales/SalesInvoiceDesignComponents.kt` | 113 | Phase 4 |
| `feature/sales/SalesCustomersLedgerSection.kt` | 99 | Phase 4 |
| `core/designsystem/SettingsThemeTokens.kt` | 90 | Phase 1 (dynamic builder) + Phase 4 |
| `feature/product/AddProductDesignComponents.kt` | 60 | Phase 3 |
| `feature/contacts/ContactsPremiumComponents.kt` | 50 | Phase 4 |
| `feature/sales/CustomerLookupDialog.kt` | 33 | Phase 4 |
| `core/designsystem/Color.kt` | 24 | Phase 1–2 |
| `core/designsystem/Theme.kt` | 22 | Phase 1 |
| `feature/more/MoreHubScreen.kt` | 19 | Phase 4 |
| `feature/imports/PoReferenceComponents.kt` | 15 | Phase 3 |
| `feature/imports/PremiumPurchaseOrderUi.kt` | 14 | Phase 3 |
| `feature/importvault/ImportVaultComponents.kt` | 13 | Phase 4 |
| `feature/importvault/ImportVaultHomeScreen.kt` | 11 | Phase 4 |
| `core/designsystem/BrandConfig.kt` | 11 | Phase 1–2 (brand defaults preserved) |
| `feature/settings/components/SelectiveDataClearDialog.kt` | 10 | Phase 4 |
| `feature/imports/PoShareDialog.kt` | 8 | Phase 3 |
| `feature/dashboard/components/DashboardPremiumComponents.kt` | 7 | Phase 3 |
| `feature/sales/CustomerLedgerDialog.kt` | 6 | Phase 4 |
| `feature/inventory/InventoryScreen.kt` | 6 | Phase 3 |
| `feature/importvault/ImportVaultProductDrillDownScreen.kt` | 4 | Phase 4 |
| `feature/imports/ImportManagementScreen.kt` | 4 | Phase 3 |
| `feature/product/ProductListScreen.kt` | 3 | Phase 3 |
| `feature/importvault/ImportVaultDetailScreen.kt` | 3 | Phase 4 |
| `feature/communication/CommunicationSharePreviewSheet.kt` | 3 | Phase 4 |
| `feature/communication/CommunicationDialog.kt` | 3 | Phase 4 |
| `navigation/MainAppScaffold.kt` | 2 | Phase 2 |
| `feature/settings/SettingsScreen.kt` | 2 | Phase 2 & Phase 4 |
| `feature/imports/PurchaseOrderDetailDialog.kt` | 2 | Phase 3 |
| `feature/accounts/AccountsScreen.kt` | 2 | Phase 4 |
| `core/designsystem/ERPCard.kt` | 2 | Phase 2 |
| `core/designsystem/ERPBottomNavigation.kt` | 2 | Phase 2 |
| `feature/settings/components/SettingsAccordionComponents.kt` | 1 | Phase 4 |
| `feature/inventory/BarcodeQrScannerDialog.kt` | 1 | Phase 3 |
| `feature/importvault/ImportVaultProfitScreen.kt` | 1 | Phase 4 |
| `feature/imports/CreatePurchaseOrderDialog.kt` | 1 | Phase 3 |
| `feature/controlcenter/BusinessControlCenterScreen.kt` | 1 | Phase 4 |

### B. Intentionally Theme-Independent Business Document & Export Engines (Preserved Unchanged)

Per specification Section 8, approved Invoice PDF, Premium Image Card, XLSX, and Label printing branding must stay independent of UI theme changes:
- `core/communication/graphics/BrandedDocumentPalette.kt`
- `core/communication/pdf/BrandedCommunicationPdfGenerator.kt`
- `core/communication/image/BrandedImageCardGenerator.kt`
- `core/pdf/CentralizedPdfEngine.kt` (9 `Color(0x...)` occurrences)
- `core/util/ImportPdfGenerator.kt` (179 occurrences)
- `core/util/ControlCenterPdfGenerator.kt` (59 occurrences)
- `core/util/InventoryPdfGenerator.kt` (54 occurrences)
- `core/util/LabelPrintingEngine.kt` (20 occurrences)
- `core/util/FinancialPdfGenerator.kt` (9 occurrences)
- `core/util/ImportExcelGenerator.kt` (7 occurrences)
- `core/util/InvoicePdfGenerator.kt`

---

## 3. Baseline Read-Only ADB Captures (Before Implementation)

Captured from live `com.pocketdev.advance_erp2` on `emulator-5554` (`CPH2745`, Royal Purple Light Mode):
- `baseline_01_dashboard.png`
- `baseline_02_purchase.png`
- `baseline_03_inventory.png`
- `baseline_04_sales.png`
- `baseline_05_more.png`
