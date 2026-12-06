# Deliverable #8 — ADB / On-Device Verification & Safe Live `v2` Update Report

- **Device**: `emulator-5554` (`PMX110`, Android SDK 37 target)
- **Safety Isolation Enforced Throughout All 10 Phases**:
  - All headless instrumentation ran strictly against isolated `com.pocketdev.advance_erp2.communicationqa` / `.communicationqa.test` (`task` exit codes `0`, no Activity launches so host session remained uninterrupted).
  - Never uninstalled `com.pocketdev.advance_erp2.v2`, never cleared user data, and never inserted test transactions into the live database.

---

## 1. Phase 10 Headless On-Device Suite (`UdrePhase10FinalVerificationAndroidTest`)

ColorOS HANS enforces a ~5-second kernel background CPU freeze (`cgroup.freeze = 1`) on monolithic multi-minute background instrumentation runs. Splitting [UdrePhase10FinalVerificationAndroidTest.kt](file:///data/user/0/ai.antigem/files/home/ADVANCE-ERP-2/app/src/androidTest/java/com/pocketdev/advance_erp/udre/UdrePhase10FinalVerificationAndroidTest.kt) cleanly into 5 sequential AOT speed-compiled invocations allowed every batch to finish well under HANS limits:

| Invocation | Verification Scope | Wall Time | Result |
| :--- | :--- | ---: | :--- |
| `t01_financialParity_and14CommunicationPdfs` | Financial 1:1 parity assertions + 14 Communication PDFs + PNGs #01–02 | `3.759s` | `OK (1 test)` |
| `t02_ledgerControlFinancialVaultThermal12Pdfs` | 2 Ledger + 2 CC + 2 Fin + 5 Vault + 1 Thermal 80mm PDF + PNGs #03–06, #09–10 | `2.467s` | `OK (1 test)` |
| `t03_importInventoryLabels18Pdfs` | 12 Import + 3 Inventory + 3 Label PDFs + PNGs #07–08 | `1.656s` | `OK (1 test)` |
| `t04_registry46Pdfs_andMerge90PdfManifest` | All 46 `CentralizedPdfReportRegistry` reports + sorted `90/90` merge (`phase10_90pdf_manifest.json`) | `4.005s` | `OK (1 test)` |
| `t05_themeMatrix_1050RowStress_andDeliveryCleanup` | 6 Themes × 3 Langs × Dark `#FFFFFF` pixel checks + `1-row` & `1,050-row` statement (`911ms`, `56p`, `730,569 B`) + `FileProvider` & cache cleanup (`phase10_theme_and_stress_manifest.json`) | `3.151s` | `OK (1 test)` |
| **Total On-Device Verification** | **90/90 PDFs (`%PDF-` + `PdfRenderer` + PNG visual checks) + Matrix + Stress** | **`15.038s`** | **`5/5 OK`** |

All 16 pulled PNG renders under `docs/udre/phase10-final-verification/renders/` were directly inspected via `read_file` with zero visual overlap, clipping, missing glyphs, or Dark Mode inversion.

---

## 2. Safe In-Place Update of Live Production App (`com.pocketdev.advance_erp2.v2`)

Executed **strictly in-place** (`adb -s emulator-5554 install -r --no-streaming app/build/outputs/apk/v2/app-v2.apk`) after all verification checks passed:

| Property / Protected User Data File | Pre-Update (`versionCode=3`) | Post-Update (`versionCode=4`) | Status |
| :--- | :--- | :--- | :--- |
| Package & Version | `com.pocketdev.advance_erp2.v2` (`versionCode=3`, `1.0-v2`) | `com.pocketdev.advance_erp2.v2` (`versionCode=4`, `1.0-v2`) | Upgraded in-place (`Success`) |
| `firstInstallTime` | `2026-12-03 10:38:24` | `2026-12-03 10:38:24` | Identical (Zero uninstall/reinstall) |
| Signing Certificate | `signatures:[2a19d3e4]` | `signatures:[2a19d3e4]` | Identical |
| `databases/advance_erp.db` (`-shm`, `-wal`) | `1,912,832 B` (`32,768 B`, `524,288 B`) | `1,912,832 B` (`32,768 B`, `524,288 B`) | 100% Preserved |
| `files/datastore/user_preferences.preferences_pb` | `480 B` | `480 B` | 100% Preserved |
| `files/company_logo/company_logo_1795458065721.png` | `794,017 B` | `794,017 B` | 100% Preserved |
| `files/company_signature/authorized_signature.png` | `12,196 B` | `12,196 B` | 100% Preserved |
| `files/product_images` file count | `53` files | `53` files | 100% Preserved |
| Phone Installer Export | — | `/sdcard/Download/Advance_ERP_Pro_v2.apk` (`119,150,030 B`) | Pushed & Verified |
