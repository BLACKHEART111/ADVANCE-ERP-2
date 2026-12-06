# Deliverable #2 — UDRE Master Architecture Documentation

## 1. Architectural Principles
UDRE (`com.pocketdev.advance_erp.core.pdf.udre`) acts as the single centralized presentation layer for all **90** ERP PDFs and operational/thermal/label prints:
- **Zero Business-Logic Mutation**: Every amount, running balance, FIFO valuation, COGS, return credit, `taxMinor` surcharge, and currency rate originates from domain/repository models.
- **Single Source of Truth Design System**: Typography (`NotoSansBengaliUI-VF.ttf` + `Roboto`), spacing scales (`COMPACT` / `STANDARD` / `SPACIOUS`), radii, print-safe `#FFFFFF` paper backgrounds, and semantic statuses resolve strictly from `UdreDesignSystem`.
- **Automatic Theme Synchronization**: `ThemeManager` & DataStore `PdfAppearancePreferences` feed `PdfAppearanceManager` (`effectiveState`) and synchronous `ActivePdfDesignState` (with reactive `cacheSignatureFlow`). Future `ThemePreset` specs derive print-safe palettes automatically via WCAG contrast clamping in `PdfThemeResolver`.
- **Two-Pass Measure → Paginate → Render Pipeline**: Exact height measurement, dynamic column sizing, right-aligned tabular numbers, repeated continuation table headers, zero footer overlap, and exact `Page X of Y`.

---

## 2. Package Map (`app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/`)

### Core Design, Theme, Appearance & Delivery (`8` files)
- [UdreAppearanceModels.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreAppearanceModels.kt) — `PdfLayoutDensity`, `PdfDocumentLanguage`, `UdreDocumentFamily`, `UdrePageProfile`, `PdfAppearancePreferences`, `UdreMandatoryField`, `UdreMandatoryFieldPolicy`.
- [PdfThemeResolver.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/PdfThemeResolver.kt) — WCAG contrast-clamped palette derivation for built-in and arbitrary future themes + immutable financial `UdreSemanticTokens`.
- [UdreDesignTokens.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreDesignTokens.kt) — `UdreSpacingTokens`, `UdreTypographyScale`, `UdreBrandingResolver`, `UdreDesignSystem.resolve(...)`.
- [UdreTypography.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreTypography.kt) — Bundled `Roboto` (`tnum`) & `NotoSansBengaliUI-VF.ttf` typeface loader + JVM fallback metrics.
- [UdreFormatters.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreFormatters.kt) — `UdreLocalizer`, Bangla/English/Bilingual formatting, multi-currency `BDT` / `CNY` / `USD`, and Unicode-safe `sanitizePdfFileName`.
- [PdfAppearanceManager.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/PdfAppearanceManager.kt) — Hilt `@Singleton` manager, `ActivePdfDesignState` (`cacheSignatureFlow` + `withOverrides`), and `PdfPreviewCacheValidator`.
- [UdreDocumentDeliveryHelper.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreDocumentDeliveryHelper.kt) — Unified `FileProvider`, `ACTION_VIEW` / `ACTION_SEND`, ISO A4 portrait/landscape `PrintManager` adapter, and `PdfRenderer` bitmap preview helper.
- [UdreLiveSamplePreviewGenerator.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreLiveSamplePreviewGenerator.kt) — `UdreSampleTemplateOption` (`A–F`) live preview generator with theme-keyed sample product thumbnails.

### Two-Pass Layout & Pagination Engine (`layout/`, `5` files)
- [UdreTextMeasurer.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/layout/UdreTextMeasurer.kt)
- [UdreColumnLayoutEngine.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/layout/UdreColumnLayoutEngine.kt)
- [UdreLayoutBlocks.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/layout/UdreLayoutBlocks.kt)
- [UdrePaginationEngine.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/layout/UdrePaginationEngine.kt)
- [UdrePdfRenderEngine.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/layout/UdrePdfRenderEngine.kt)

### 23 Universal Reusable Components (`components/`, `4` files)
- [UdreHeaderFooterComponents.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/components/UdreHeaderFooterComponents.kt)
- [UdreMetadataAndCardComponents.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/components/UdreMetadataAndCardComponents.kt)
- [UdreTableAndMediaComponents.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/components/UdreTableAndMediaComponents.kt)
- [UdreExtrasAndChartComponents.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/components/UdreExtrasAndChartComponents.kt)

### 6 Master Layout Templates (`templates/`, `7` files)
- [UdreTemplateChrome.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/templates/UdreTemplateChrome.kt)
- [TemplateACommercialDocument.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/templates/TemplateACommercialDocument.kt) — Sales Invoice, Quotation, Sales Order, Challan, Return, Exchange
- [TemplateBLedgerStatement.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/templates/TemplateBLedgerStatement.kt) — Statements, Ledgers, Control Center (`topRatio <= 24%`)
- [TemplateCBusinessAnalytics.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/templates/TemplateCBusinessAnalytics.kt) — Dashboard, Import Vault Profit, Analytics + vector charts
- [TemplateDPurchaseOperations.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/templates/TemplateDPurchaseOperations.kt) — POs, Packing Lists, Landed Cost, Receiving, Inventory
- [TemplateEReceiptVoucher.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/templates/TemplateEReceiptVoucher.kt) — Payment Receipts & Expense/Journal Vouchers
- [TemplateFFinancialReport.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/templates/TemplateFFinancialReport.kt) — P&L, Balance Sheet, Cash Flow, Trial Balance, COA, AR Aging

### 13 Feature & Engine Adapters (`adapters/`, `13` files) + UI Studio
- [UdreCommunicationCommercialAdapter.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/adapters/UdreCommunicationCommercialAdapter.kt), [UdreCommunicationStatementAdapter.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/adapters/UdreCommunicationStatementAdapter.kt), [UdreCommunicationOperationsAdapter.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/adapters/UdreCommunicationOperationsAdapter.kt)
- [UdreLedgerStatementAdapter.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/adapters/UdreLedgerStatementAdapter.kt), [UdreControlCenterAdapter.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/adapters/UdreControlCenterAdapter.kt), [UdreFinancialReportAdapter.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/adapters/UdreFinancialReportAdapter.kt)
- [UdreImportOperationsAdapter.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/adapters/UdreImportOperationsAdapter.kt), [UdreInventoryOperationsAdapter.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/adapters/UdreInventoryOperationsAdapter.kt), [UdreImportVaultAdapter.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/adapters/UdreImportVaultAdapter.kt)
- [UdreSupplierVoucherAdapter.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/adapters/UdreSupplierVoucherAdapter.kt), [UdreThermalReceiptAdapter.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/adapters/UdreThermalReceiptAdapter.kt), [UdreLabelPrintingAdapter.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/adapters/UdreLabelPrintingAdapter.kt), [UdreCentralizedReportAdapter.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/adapters/UdreCentralizedReportAdapter.kt)
- Settings Studio & Delivery: [PdfAppearanceSettingsScreen.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/settings/pdfappearance/PdfAppearanceSettingsScreen.kt), [PdfAppearanceViewModel.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/settings/pdfappearance/PdfAppearanceViewModel.kt), [PdfViewerDialog.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/PdfViewerDialog.kt).

---

## 3. Adding a New Report in UDRE (4 Steps)
1. Pick one of the 6 families (`COMMERCIAL_A`..`FINANCIAL_REPORT_F`) in [UdreAppearanceModels.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreAppearanceModels.kt).
2. Resolve tokens once via `UdreDesignSystem.resolve(...)` and branding via `UdreBrandingResolver.resolve(...)`.
3. Map already-validated domain/repository DTOs into the matching template input (`TemplateA..F`) — zero raw `Canvas` drawing needed.
4. Render to `File` via `UdrePdfRenderEngine` and preview/share/print with [UdreDocumentDeliveryHelper.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreDocumentDeliveryHelper.kt) or [PdfViewerDialog.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/PdfViewerDialog.kt).
