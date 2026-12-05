# ADVANCE ERP — UDRE Phase 1: Financial Baseline Snapshot & Production Backup Integrity Report

**Captured At:** 2026-12-05  
**Git Tag:** `udre-pre-phase1-baseline` (`7c0ccb9`)  
**Rule Enforced:** UDRE redesign changes **only** presentation/rendering. All accounting, COGS, ledger, return, discount, additional charge (`taxMinor`), multi-currency, and valuation figures below serve as the immutable **1:1 baseline** for Phases 5–10 verification.

---

## 1. Live Production Safety Backup Verification (`com.pocketdev.advance_erp2.v2`)

> Raw database, DataStore, and private user media are stored **outside** this Git repository for data security and privacy.

| Verification Item | Observed Value |
| :--- | :--- |
| Live Package | `com.pocketdev.advance_erp2.v2` (`versionCode=3`, `firstInstallTime=2026-12-03 10:38:24`) |
| Offline Backup Archive (Host) | `/data/user/0/ai.antigem/files/home/.backups/udre-pre-phase1-2026-12-05/v2_live_readonly_backup.tar.gz` |
| Phone Download Copy | `/sdcard/Download/AdvanceERP_UDRE_PrePhase1_SafetyBackup_20261205.tar.gz` |
| Archive Size / Members | `15,201,089` bytes / `73` tar members |
| Archive SHA-256 | `f5a783bfae2c13b88baecdd797ec51cd954a828a50f4abc120a294abcd4bde48` |
| SQLite Schema Version (`PRAGMA user_version`) | `16` (untouched) |
| `PRAGMA quick_check` | `ok` |
| `PRAGMA foreign_key_check` | `0` violations |
| User Tables / Total Rows | `63` tables / `1,124` total rows |

### Non-Sensitive Live Aggregate Parity Checksums (Read-Only)

| Domain Aggregate | Live Count / Value | Minor Units |
| :--- | ---: | ---: |
| Active Posted Sales Invoices (`isPosted=1 AND status!='CANCELLED'`) | `9` of `10` total | `11,642,000` (`৳ 116,420.00`) |
| Active Posted COGS | — | `7,065,878` (`৳ 70,658.78`) |
| Active Posted Additional Charges (`taxMinor`) | — | `0` (`৳ 0.00`) |
| Sales Returns | `0` | `0` (`৳ 0.00`) |
| Customers Outstanding Receivable Sum | `8` customers | `15,466,500` (`৳ 154,665.00`) |
| Suppliers Outstanding Payable Sum | `2` suppliers | `7,116,000` (`৳ 71,160.00`) |
| Active Inventory FIFO Layers (`remainingQuantity > 0`) | `24` layers / `1,006` pcs | `43,328,682` (`৳ 433,286.82`) |
| Purchase Orders (Total BDT / Paid BDT) | `3` POs | `45,974,000` / `38,858,000` |

---

## 2. Deterministic Canonical Audit Dataset (`UdreAuditCanonicalDataset`)

All 90 `Before` baseline PDFs in Phase 1 (and all migrated `After` PDFs in Phases 5–10) are driven by [`UdreAuditCanonicalDataset.kt`](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/androidTest/java/com/pocketdev/advance_erp/udre/UdreAuditCanonicalDataset.kt) at fixed base timestamp `1764806400000L` (`2025-12-04T00:00:00Z`).

### 2.1 Sales, Invoice, Returns & Profit Separation

| Metric | Minor Units | Formatted Amount | Source Entity / Field |
| :--- | ---: | ---: | :--- |
| Invoice `INV-2025-1001` Gross Line Items (`10×4,000 + 5×5,200`) | `6,600,000` | `৳ 66,000.00` | `invBreakdown.grossItemsTotalMinor` |
| Invoice `INV-2025-1001` Item Discount | `100,000` | `৳ 1,000.00` | `sii-1.discountMinor` |
| Invoice `INV-2025-1001` Subtotal | `6,500,000` | `৳ 65,000.00` | `inv-1.subtotalMinor` |
| Invoice `INV-2025-1001` Invoice Discount | `200,000` | `৳ 2,000.00` | `inv-1.discountMinor` |
| Invoice `INV-2025-1001` Additional Charges | `150,000` | `৳ 1,500.00` | `inv-1.taxMinor` |
| Invoice `INV-2025-1001` Net Invoice Total | `6,450,000` | `৳ 64,500.00` | `inv-1.totalAmountMinor` |
| Invoice `INV-2025-1001` Paid / Due | `2,500,000` / `3,950,000` | `৳ 25,000.00` / `৳ 39,500.00` | `inv-1.paidAmountMinor` / `dueAmountMinor` |
| Cancelled Invoice `INV-2025-0999` (Excluded from Active Totals) | `1,550,000` | `৳ 15,500.00` | `inv-cancel` (`status=CANCELLED`) |
| Sales Return `RET-2025-001` (Amount / COGS Reversal) | `400,000` / `240,000` | `৳ 4,000.00` / `৳ 2,400.00` | `ret-1` |
| Sales Report Summary: Net Sales / COGS / Gross Profit | `11,050,000` / `6,510,000` / `4,540,000` | `৳ 110,500.00` / `৳ 65,100.00` / `৳ 45,400.00` | `SalesReportSummary` (`41.09%`) |
| Control Center Summary: Gross Profit vs Net Profit | `4,540,000` vs `2,440,000` | `৳ 45,400.00` vs `৳ 24,400.00` | `ccSummary` (`grossProfitMinor` vs `netProfitMinor`) |
| Control Center Cash Flow: Received / Paid / Expenses | `7,500,000` / `24,900,000` / `1,950,000` | `৳ 75,000.00` / `৳ 249,000.00` / `৳ 19,500.00` | `ccSummary` (`Purchase != Cash Outflow`) |

### 2.2 Multi-Currency Purchases, Import & Inventory Valuation

| Metric | Foreign / Quantity | BDT Minor Units | Formatted BDT |
| :--- | :--- | ---: | ---: |
| `PO-CN-2025-018` Total (`CNY @ 17.0000`) | `CNY 15,000.00` (Paid `9,000.00`) | `25,500,000` (Paid `15,300,000`) | `৳ 255,000.00` (Paid `৳ 153,000.00`) |
| `PO-US-2025-019` Total (`USD @ 120.0000`) | `USD 1,200.00` (Paid `800.00`) | `14,400,000` (Paid `9,600,000`) | `৳ 144,000.00` (Paid `৳ 96,000.00`) |
| Combined Purchase Orders | `2` Orders | `39,900,000` | `৳ 399,000.00` |
| Supplier `SUP-CN-01` Closing Payable (`Customer/Supplier Statement`) | `12` txns shown | `10,200,000` | `৳ 102,000.00` |
| Customer `CUST-101` Statement Opening / Closing Balance | `36` txns (`CC`) / `22` (`Comm`) | `1,500,000` -> `3,950,000` | `৳ 15,000.00` -> `৳ 39,500.00` |
| Inventory Valuation: Sellable / Damaged / Total (`FIFO`) | `371` good / `1` dmg | `33,610,000` / `240,000` / `33,850,000` | `৳ 336,100.00` / `৳ 2,400.00` / `৳ 338,500.00` |
| 5-Way Inventory Reconciliation (`RECON-2025-011`) | `371` units, `MATCHED` | `33,610,000` vs GL `1210` `33,610,000` | `৳ 336,100.00` (`0` discrepancy) |

### 2.3 Financial Statements (P&L & Balance Sheet)

| Statement Line | Minor Units | Formatted BDT |
| :--- | ---: | ---: |
| P&L Gross Sales / Returns / Discounts | `11,750,000` / `400,000` / `300,000` | `৳ 117,500.00` / `৳ 4,000.00` / `৳ 3,000.00` |
| P&L Net Sales / COGS / Gross Profit | `11,050,000` / `6,510,000` / `4,540,000` | `৳ 110,500.00` / `৳ 65,100.00` / `৳ 45,400.00` |
| P&L Operating Expenses (`14` accounts) / FX Gain-Loss | `2,030,000` / `-120,000` | `৳ 20,300.00` / `-৳ 1,200.00` |
| P&L Net Profit (`gp - opEx + fx`) | `2,390,000` | `৳ 23,900.00` |
| Balance Sheet Assets (`14` accounts) | `70,000,000` | `৳ 700,000.00` |
| Balance Sheet Liabilities (`8` accounts) + Equity (`Capital + Retained`) | `16,000,000` + `54,000,000` | `৳ 160,000.00` + `৳ 540,000.00` (`৳ 700,000.00`) |
