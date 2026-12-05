# UDRE Phase 4 — 23 Universal Reusable PDF Components & 6 Master Layout Templates (A–F)

**Date:** 2026-12-05  
**Status:** COMPLETED & VERIFIED (JVM Unit Tests + On-Device `.communicationqa` Specimen Renders)  
**Production Safety:** Live `com.pocketdev.advance_erp2.v2` (`versionCode=3`, `firstInstallTime=2026-12-03 10:38:24`) completely untouched. Legacy PDF generators preserved untouched as fallback until Phases 5–8.

---

## 1. 23 Universal Reusable PDF Components

All 23 components live under `app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/components/` and consume exclusively Phase 2 `UdreMasterTokens` (zero hardcoded colors/fonts/margins) and Phase 3 layout primitives.

| # | Component | File | Purpose & Key Guarantee |
|---|-----------|------|-------------------------|
| 1 | `UniversalDocumentHeader` | `UdreHeaderFooterComponents.kt` | Executive full & compact (Template B) Page-1 banner with strict left/right collision guard |
| 2 | `UniversalDocumentFooter` | `UdreHeaderFooterComponents.kt` | Themed footer band with brand caption, localized timestamp, and exact `Page X of Y` |
| 3 | `CompanyBrandingSection` | `UdreHeaderFooterComponents.kt` | Aspect-ratio logo, mandatory company name, tagline, contact strip (auto-collapses if empty) |
| 4 | `PartyInformationSection` | `UdreMetadataAndCardComponents.kt` | Compact 1-row strip (Template B) and structured card (Templates A, D, E); zero oversized icons |
| 5 | `ReportMetadataSection` | `UdreMetadataAndCardComponents.kt` | Key-value document/report metadata card + side-by-side layout pairing with `PartyInformationSection` |
| 6 | `DateRangeSection` | `UdreMetadataAndCardComponents.kt` | Theme-tinted reporting period & filter tags bar |
| 7 | `CompactFinancialKPICards` | `UdreMetadataAndCardComponents.kt` | Single-row compact KPI strip (up to 5 cards/row; balanced wrap if > 5) with tabular numerals |
| 8 | `DynamicDataTable` | `UdreTableAndMediaComponents.kt` | Universal table builder delegating Pass 1–3 pagination & column distribution to Phase 3 |
| 9 | `TransactionLedgerTable` | `UdreTableAndMediaComponents.kt` | Debit/Credit/Running Balance/FX subline/Status badges + red strikethrough `CANCELLED`/`REVERSED` rows |
| 10 | `ProductVariantTable` | `UdreTableAndMediaComponents.kt` | SKU, Variant, Carton/Batch, optional thumbnails (`showProductThumbnails`), Qty, Rate, Discount, Total, `hidePrices` |
| 11 | `ProductThumbnailComponent` | `UdreTableAndMediaComponents.kt` | Memory-safe downsampled square product image loader & rounded Canvas frame |
| 12 | `FinancialSummarySection` | `UdreMetadataAndCardComponents.kt` | Presentation-only summary card (zero accounting calculations) + optional side-by-side balance card |
| 13 | `OutstandingBalanceCard` | `UdreMetadataAndCardComponents.kt` | Prominent Closing Balance / Due / Net Profit / Amount Received highlight banner (adaptive full & compact modes) |
| 14 | `PaymentDetailsSection` | `UdreMetadataAndCardComponents.kt` | Structured payment method, bank/cash account, transaction ref, FX conversion, cash/change card |
| 15 | `StatusIndicator` | `UdreMetadataAndCardComponents.kt` | Semantic rounded pill badge using WCAG-verified `UdreSemanticPair` |
| 16 | `ChartComponent` | `UdreExtrasAndChartComponents.kt` | Real-data-only vector charts (`HORIZONTAL_BAR`, `COMPARISON_PAIR`, `SEGMENTED_DISTRIBUTION`); collapses to `0pt` when empty/zero |
| 17 | `NotesSection` | `UdreExtrasAndChartComponents.kt` | Optional bulleted terms/notes; auto-collapses when blank or `showNotesSection == false` |
| 18 | `SignatureSection` | `UdreExtrasAndChartComponents.kt` | Multi-slot signature area; embeds only real saved Settings signature, never fabricates fake signatures |
| 19 | `QRBarcodeSection` | `UdreExtrasAndChartComponents.kt` | Offline vector QR (`QrCodeGenerator`) & Code128 barcode (`BarcodeGenerator`); collapses when blank or hidden |
| 20 | `WatermarkComponent` | `UdreHeaderFooterComponents.kt` | Translucent diagonal watermark (`CANCELLED`, `DRAFT`, `PAID`) rendered behind content |
| 21 | `PageNumberComponent` | `UdreHeaderFooterComponents.kt` | Standardized localized `পৃষ্ঠা X/Y • Page X of Y` renderer |
| 22 | `ContinuationPageHeader` | `UdreHeaderFooterComponents.kt` | Compact Page 2..N continuation header preserving company, title, document #, and page count |
| 23 | `EmptyDataComponent` | `UdreTableAndMediaComponents.kt` | Clean theme-tinted empty state card when filtered reports contain zero matching records |

---

## 2. 6 Master Layout Templates (A–F)

All 6 Master Templates live under `app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/templates/` with shared chrome wiring in `UdreTemplateChrome.kt`. Each exposes `buildLayoutRequest(...)`, `renderToFile(...)`, and `renderToFileAsync(...)`.

| Template | File | Covered ERP Documents | Active Theme Tested | Pages | Page-1 Top Ratio | Render Time | Footer Overlap |
|----------|------|-----------------------|---------------------|-------|------------------|-------------|----------------|
| **Template A** | `TemplateACommercialDocument.kt` | Invoice, Quotation, Sales Order, Challan, Return, Exchange | Royal Purple (Bilingual) | 1 | 25.6% | 275 ms | `false` |
| **Template B** | `TemplateBLedgerStatement.kt` | Customer/Supplier Statement, Party/Account Ledger, Due, Payment History | Ocean Teal (Compact, Bilingual) | 2 | **15.53%** (`<= 24%` PASS) | 162 ms | `false` |
| **Template C** | `TemplateCBusinessAnalytics.kt` | Dashboard, Monthly, Date Range, Profit, Shipment/Product Profitability, Import Vault | Graphite (Bilingual, Vector Charts) | 1 | 16.9% | 108 ms | `false` |
| **Template D** | `TemplateDPurchaseOperations.kt` | PO, Supplier PO, Packing List, Carton Summary, Import Shipment, Landed Cost, Inventory | Champagne Gold (CNY/BDT FX, Code128) | 1 | 24.1% | 135 ms | `false` |
| **Template E** | `TemplateEReceiptVoucher.kt` | Payment Receipt, Supplier Voucher, Due Collection, Expense, Cash, Journal Voucher | Sage Green (Hero Card, QR) | 1 | 29.1% | 108 ms | `false` |
| **Template F** | `TemplateFFinancialReport.kt` | Profit & Loss, Balance Sheet, Cash Flow, Trial Balance, Receivables, Payables, Capital, COA | Dusty Rose (Dark Mode -> `#FFFFFF` paper) | 2 | 16.1% | 120 ms | `false` |

---

## 3. Verification Proof

1. **JVM Unit Tests (`:app:testCommunicationqaUnitTest` & `:app:testDebugUnitTest`)**:
   - **107 suites, 575/575 tests PASSED (`0` failures, `0` errors, `0` skipped)** including `UdrePhase4ComponentsAndTemplatesTest` (5/5 passed in `0.076s`) and `ThemeMigrationPhase4Test`.
   - Zero Kotlin compilation warnings across all Phase 4 files.
2. **On-Device Headless Android Specimen Suite (`UdrePhase4TemplatesSpecimenAndroidTest`)**:
   - Executed strictly inside isolated `com.pocketdev.advance_erp2.communicationqa`: **`OK (1 test)` in `1.578s`**.
   - Generated & visually inspected all 8 rendered 160-DPI PNGs in `docs/udre/phase4-components-templates/renders/`:
     - `01_template_a_commercial_invoice_p1.png`
     - `02_template_b_ledger_statement_p1.png`, `02_template_b_ledger_statement_p2.png`
     - `03_template_c_business_analytics_p1.png`
     - `04_template_d_purchase_operations_p1.png`
     - `05_template_e_receipt_voucher_p1.png`
     - `06_template_f_financial_report_p1.png`, `06_template_f_financial_report_p2.png`
   - Confirmed visually: zero text overlap, zero footer overlap, zero single-page financial clipping, crisp Bangla + English tabular numerals, real product thumbnails, real vector QR & Code128 barcode, real-data vector charts, and pure `#FFFFFF` paper in Dark Mode.
