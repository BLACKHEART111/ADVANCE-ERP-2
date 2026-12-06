# Deliverable #10 — Known Issues, Limitations & Future Roadmap

## 1. Intentional Safety Retentions & Current Limitations
1. **Legacy `runCatching { ... }.getOrElse { renderLegacyPdf(...) }` Fallbacks Retained**:
   - All legacy generator methods (`BrandedCommunicationPdfGenerator`, `LedgerStatementExporter`, `ControlCenterPdfGenerator`, `FinancialPdfGenerator`, `ImportPdfGenerator`, `InventoryPdfGenerator`, `ImportVaultPdfGenerator`, `InvoicePdfGenerator`, `LabelPrintingEngine`, `CentralizedPdfEngine`) preserve their internal legacy Canvas implementation strictly as `runCatching` emergency fallbacks while routing 100% of normal traffic through the 13 UDRE adapters.
   - **Retirement Criteria**: Once zero fallback telemetry is observed in field builds for 2–4 release cycles, those private `renderLegacy*` helpers can be deleted safely without touching any public API or screen call site.
2. **43 Pre-Built Registry Reports Without Active UI Buttons**:
   - All **46** `CentralizedPdfReportRegistry` reports are migrated onto UDRE Templates `A–F` (`MIGRATED_REPORT_IDS.size == 46`) and verified in automated suites, while currently only Daily/Range/Monthly Snapshots (`DashboardViewModel`) have live UI launch buttons. Future screens can wire the remaining 43 builders in 1–2 lines via `CentralizedPdfEngine.generatePdf(...)`.
3. **`PoShareDialog` Custom Inline Preview**:
   - [PoShareDialog.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/imports/PoShareDialog.kt) still hosts its specialized `InAppPdfPreviewDialog` with "Save to Downloads" + PO multi-attachment email/share options alongside UDRE's `ActivePdfDesignState.cacheSignatureFlow` invalidation and unified `ControlCenterShareService` -> `UdreDocumentDeliveryHelper` delegation. It can be unified into `PdfViewerDialog` if optional multi-attachment callbacks are added to `PdfViewerDialog` later.
4. **Device OEM Background Throttling (ColorOS HANS)**:
   - On ColorOS devices, background headless `am instrument` processes exceeding ~5 seconds of continuous CPU without foreground UI may be frozen in `/sys/fs/cgroup/apps/uid_*/pid_*/cgroup.freeze`. Interactive UI PDF generation runs in the foreground process (and on `Dispatchers.IO` within `<1s` for 1,000+ rows), so end users are unaffected.
5. **Minor Deprecation Warnings in Unchanged / Adjacent UI Files**:
   - Kotlin compilation reports a few upstream K2/Material3 warnings (e.g., `Icons.Outlined.Label` in `PoShareDialog.kt`, `@param:` target hints on `@Inject` / `@ApplicationContext` constructor parameters), none impacting runtime behavior or functionality.

---

## 2. Recommended Next-Step Enhancements
1. Expose dedicated shortcut buttons in `Business Control Center` and `Inventory` screens for the 43 already-migrated `CentralizedPdfReportRegistry` reports (AR Aging, Slow-Moving Stock, Supplier-Wise Purchase, Physical Count Sheet, Trial Balance, Cash Flow).
2. Add user-configurable **Watermark presets** (e.g., `"DRAFT"`, `"CONFIDENTIAL"`, `"AUDIT COPY"`) inside [PdfAppearanceSettingsScreen.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/feature/settings/pdfappearance/PdfAppearanceSettingsScreen.kt) backed by UDRE's existing `WatermarkComponent`.
3. Add a scheduled WorkManager monthly Business Snapshot PDF export using Template C for owner WhatsApp/email archiving.
