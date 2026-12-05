# ADVANCE ERP — UDRE Phase 3: Smart Dynamic Layout & Two-Pass Pagination Engine

**Completion Date:** 2026-12-05  
**Base Commit:** `153a000` (UDRE Phase 2 Master Design System)  
**Scope:** Strictly built on Phase 2 `core/pdf/udre/` tokens (`UdreMasterTokens`, `UdreTypography`, `UdreFormatters`, `UdreLocalizer`, `PdfThemeResolver`). Implements the `Measure -> Paginate -> Render` Two-Pass Layout & Pagination Engine across `A4 Portrait`, `A4 Landscape`, `Thermal (80mm/58mm)`, and `Label` profiles, verified up to `1,200` rows on JVM and `1,050` rows on-device via ADB.

---

## 1. Architecture (`core/pdf/udre/layout/`)

| Module | File | Responsibility |
| :--- | :--- | :--- |
| Text Measurement | [`UdreTextMeasurer.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/layout/UdreTextMeasurer.kt) | `UdreTextMeasurer` abstraction with `AndroidUdreTextMeasurer` (HarfBuzz `StaticLayout` + cached `TextPaint` pool backed by Phase 2 `UdreTypography`) and deterministic `PureJvmUdreTextMeasurer` (Unicode/Bangla grapheme-safe wrapping for JVM tests) |
| Smart Column Engine | [`UdreColumnLayoutEngine.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/layout/UdreColumnLayoutEngine.kt) | Content-aware width distribution scanning initial rows + dataset-wide max-length outliers; guarantees right-aligned numeric columns (`END`), exact sum == `usableWidthPt`, and zero column collision |
| Layout Block IR | [`UdreLayoutBlocks.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/layout/UdreLayoutBlocks.kt) | `UdreSpacerNode`, `UdreAtomicBlockNode`, `UdreTextBlockNode`, `UdreTableBlockNode`, `UdreDocumentLayoutRequest`, `UdrePaginatedDocument`, and `UdrePaginationMetrics` |
| Pass 1 & 2 Paginator | [`UdrePaginationEngine.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/layout/UdrePaginationEngine.kt) | `UdrePaginationEngine.paginate(...)` enforcing footer reservation (`hasAnyFooterOverlap == false`), empty-node collapsing, `keepWithNext` orphan protection, repeated table headers on continuation pages, row-split protection, safe oversized-row splitting, continuous dynamic roll sizing (`80mm`/`58mm`), and `UdreLabelGridPaginator` (`50x30mm`, `A4 24/30 Stickers`, `Carton A4`) |
| Pass 3 PDF Renderer | [`UdrePdfRenderEngine.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/layout/UdrePdfRenderEngine.kt) | Streams `UdrePaginatedDocument` into Android `PdfDocument` with pure `#FFFFFF` paper invariant, exact `Page X of Y`, cooperative coroutine yielding (`renderToFileAsync` on `Dispatchers.Default` + `Dispatchers.IO`), semantic cancelled/reversed styling, and atomic temp-file writes |

---

## 2. Verified On-Device Benchmarks & Visual Renders (`com.pocketdev.advance_erp2.communicationqa`)

Measured on `OPPO PMX110` (`emulator-5554`) via [`UdrePhase3PaginationStressAndroidTest.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/androidTest/java/com/pocketdev/advance_erp/udre/UdrePhase3PaginationStressAndroidTest.kt) (`OK (1 test)` in `2.405s`, metrics saved in [`phase3_stress_metrics.json`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase3-layout-engine/phase3_stress_metrics.json)):

| Scenario | Profile / Theme | Pages | Rows / Splits | Render Time | PDF Size | Key Verification | Rendered Proof |
| :--- | :--- | ---: | :--- | ---: | ---: | :--- | :--- |
| Compact Ledger (42 + Total) | A4 Portrait / Ocean Teal | 2 | 43 rows (0 splits) | 199 ms | 160.6 KB | `page1TopRatio = 11.4%` (`<= 25%` target), repeated header, 0 footer overlap | [`01_ledger_compact_p1.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase3-layout-engine/renders/01_ledger_compact_p1.png) / [`p2.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase3-layout-engine/renders/01_ledger_compact_p2.png) |
| Wide 8-Column Analytics | A4 Landscape / Royal Purple / Bilingual | 2 | 28 rows | 82 ms | 75.9 KB | Exact `842×595 pt`, 8 columns with zero collision | [`02_landscape_wide_p1.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase3-layout-engine/renders/02_landscape_wide_p1.png) / [`p2.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase3-layout-engine/renders/02_landscape_wide_p2.png) |
| Oversized 72-Line Single Row | A4 Portrait / Champagne Gold | 3 | 1 row -> 3 slices | 77 ms | — | Safe line-preserving multi-page split + repeated headers | [`03_oversized_split_p1.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase3-layout-engine/renders/03_oversized_split_p1.png) / [`p2.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase3-layout-engine/renders/03_oversized_split_p2.png) |
| Dynamic 80mm Thermal Roll | Thermal 80mm (`226pt`) / Graphite | 1 | 12 long wrapped items + Total | 61 ms | 80.8 KB | Full multi-line Bangla wrap (zero 20-char truncation) & exact dynamic height | [`04_thermal_80mm_p1.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase3-layout-engine/renders/04_thermal_80mm_p1.png) |
| **1,050-Row Async Stress** | A4 Portrait / Sage Green / Dark Mode (`#FFFFFF`) | **32** | **1,050 rows** (`31` cont. headers) | **847 ms** | **598.7 KB** | Zero UI freeze, exact `পৃষ্ঠা ৩২ / ৩২`, Closing card cleanly above footer | [`05_stress_1050_rows_p1.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase3-layout-engine/renders/05_stress_1050_rows_p1.png) / [`last.png`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase3-layout-engine/renders/05_stress_1050_rows_last.png) |

---

## 3. Regression & Production Safety Verification

- **JVM Unit Tests (`:app:testDebugUnitTest`)**: **`106` suites, `570/570` passed (`0` failures, `0` skipped)** including [`UdrePhase3LayoutPaginationTest.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/test/java/com/pocketdev/advance_erp/UdrePhase3LayoutPaginationTest.kt) (covering `1`–`1,200` rows, column distribution, empty-node collapse, `keepWithNext`, oversized row splitting, Thermal 80mm/58mm, and Label `50x30` / `A4 24/30` / `Carton` grid paginators).
- **Visual Inspection Polish**: Fixed `CANCELLED`/`REVERSED` row foreground priority in `UdrePdfRenderEngine` so cancelled debit cells render in red ink rather than retaining green debit ink on a red background.
- **Live Production App Untouched**: `com.pocketdev.advance_erp2.v2` (`versionCode=3`, `firstInstallTime=2026-12-03 10:38:24`) completely preserved with zero legacy generators altered.
