# Deliverable #7 — Financial Data Integrity Test Report

- **Rule Enforced**: UDRE is strictly a presentation layer. No accounting, COGS, return, discount, additional charge (`taxMinor`), running balance, or valuation math is recomputed differently inside PDF renderers.
- **Confirmed `taxMinor` Profit Reconciliation Rule**: Invoice additional charges (`taxMinor`) remain included in Gross Profit (`totalAmountMinor - totalCogsMinor`) and are subtracted in Net Profit (`grossProfit - expenses - additionalCharges`).
- **Verification**: Enforced deterministically in [UdrePhase10FinalVerificationAndroidTest.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/androidTest/java/com/pocketdev/advance_erp/udre/UdrePhase10FinalVerificationAndroidTest.kt) (`t01`) against [financial-baseline-snapshot.md](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase1-audit/financial-baseline-snapshot.md) across all 90 PDF generations.

## 1:1 Canonical Baseline vs Phase 10 Final Parity

| Domain Metric | Minor Units | Formatted Figure | Verification Status |
| :--- | ---: | :--- | :--- |
| Invoice `INV-2025-1001` Subtotal / Inv Discount / Additional Charge (`taxMinor`) | `6,500,000` / `200,000` / `150,000` | `৳ 65,000.00` / `৳ 2,000.00` / `৳ 1,500.00` | `1:1 MATCH` |
| Invoice `INV-2025-1001` Net Total / Paid / Due | `6,450,000` / `2,500,000` / `3,950,000` | `৳ 64,500.00` / `৳ 25,000.00` / `৳ 39,500.00` | `1:1 MATCH` |
| Cancelled Invoice `INV-2025-0999` (`status=CANCELLED`) | `1,550,000` | Excluded from active revenue; red strikethrough badge | `1:1 MATCH` |
| Active Sales Report Net Sales / COGS / Gross Profit | `11,050,000` / `6,510,000` / `4,540,000` | `৳ 110,500.00` / `৳ 65,100.00` / `৳ 45,400.00` | `1:1 MATCH` |
| Control Center Gross Profit vs Net Profit (`taxMinor` subtracted in Net) | `4,540,000` vs `2,440,000` | `৳ 45,400.00` vs `৳ 24,400.00` | `1:1 MATCH` |
| Control Center Cash Flow (Received / Paid / Expenses) | `7,500,000` / `24,900,000` / `1,950,000` | `৳ 75,000.00` / `৳ 249,000.00` / `৳ 19,500.00` | `1:1 MATCH` |
| Multi-Currency `PO-CN-2025-018` (`CNY @ 17.0000`) | `1,500,000` / `25,500,000` | `CNY 15,000.00` / `৳ 255,000.00` (zero BDT leak on supplier commercial PO) | `1:1 MATCH` |
| Multi-Currency `PO-US-2025-019` (`USD @ 120.0000`) | `120,000` / `14,400,000` | `USD 1,200.00` / `৳ 144,000.00` | `1:1 MATCH` |
| FIFO Valuation (Sellable / Damaged / Total) | `33,610,000` / `240,000` / `33,850,000` | `৳ 336,100.00` / `৳ 2,400.00` / `৳ 338,500.00` | `1:1 MATCH` |
| 5-Way Inventory Reconciliation (`RECON-2025-011`) Discrepancy | `0` | `৳ 0.00` (`MATCHED`) | `1:1 MATCH` |
| Profit & Loss Net Profit (`FIN-PNL`) | `2,390,000` | `৳ 23,900.00` | `1:1 MATCH` |
| Balance Sheet Assets / Liabilities / Equity (`FIN-BS`) | `70,000,000` / `16,000,000` / `54,000,000` | `৳ 700,000.00` / `৳ 160,000.00` / `৳ 540,000.00` | `1:1 MATCH` |

## Additional Audit & Security Invariants Verified
- **Real-Data-Only Charts**: `ChartComponent` renders only positive/comparative bars extracted from real dataset totals; no synthetic trends exist.
- **Role Guards Preserved**: `canViewProfit = false` redacts profit sections in `UdreControlCenterAdapter`, and `ImportVaultAccessGuard` enforces role access across all 5 `VaultExportScope` reports.
- **Mandatory Field Policy**: [UdreMandatoryFieldPolicy](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/main/java/com/pocketdev/advance_erp/core/pdf/udre/UdreAppearanceModels.kt) blocks hiding legally/audit-critical fields even when all 5 optional toggles are switched OFF (verified in Phase 9 [03_live_preview_minimal_toggles_off_gold_p1.png](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/docs/udre/phase9-appearance-ui-live-preview/renders/03_live_preview_minimal_toggles_off_gold_p1.png)).
