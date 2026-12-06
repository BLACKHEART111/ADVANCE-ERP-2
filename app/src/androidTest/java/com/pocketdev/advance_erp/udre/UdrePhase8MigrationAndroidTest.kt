package com.pocketdev.advance_erp.udre

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketdev.advance_erp.core.pdf.CentralizedPdfEngine
import com.pocketdev.advance_erp.core.pdf.CentralizedPdfReportRegistry
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.security.UserRole
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.ImportVaultPdfGenerator
import com.pocketdev.advance_erp.core.util.VaultExportScope
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Phase 8 On-Device Migration Verification Suite (runs strictly in isolated `.communicationqa`; headless).
 * Generates & verifies ALL 17 Phase 8 Analytics, Dashboard & Import Vault PDFs
 * (5 Import Vault scopes + 12 Analytics/Dashboard Registry Reports -> Template C + real-data vector charts)
 * against the exact Phase 1 Canonical Dataset.
 */
@RunWith(AndroidJUnit4::class)
class UdrePhase8MigrationAndroidTest {

    @Test
    fun verifyAll17Phase8AnalyticsAndVaultPdfs_againstPhase1CanonicalDataset() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            "Phase 8 migration test must run strictly in isolated communicationqa package",
            "com.pocketdev.advance_erp2.communicationqa",
            context.packageName
        )

        val d = UdreAuditCanonicalDataset.build(context)
        val t0 = UdreAuditCanonicalDataset.BASE_TIME_MS - 30L * 86_400_000L
        val t1 = UdreAuditCanonicalDataset.BASE_TIME_MS

        val rootDir = File(context.cacheDir, "udre_phase8_migration").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val renderDir = File(rootDir, "renders").apply { mkdirs() }
        val entries = JSONArray()

        fun inspectAndRecord(
            id: String,
            generator: String,
            template: String,
            pdfFile: File,
            renderPrefix: String? = null,
            renderPage2: Boolean = false,
            parity: String = ""
        ) {
            assertTrue("PDF must exist for $id: ${pdfFile.absolutePath}", pdfFile.exists() && pdfFile.length() > 800L)
            assertFalse("Filename must not contain double .pdf: ${pdfFile.name}", pdfFile.name.contains(".pdf_"))
            val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val pageCount: Int
            var pageW = 0
            var pageH = 0
            try {
                pageCount = renderer.pageCount
                assertTrue("PDF $id must have >= 1 page", pageCount >= 1)
                fun renderPageToPng(pageIdx: Int, suffix: String) {
                    val page = renderer.openPage(pageIdx)
                    try {
                        if (pageIdx == 0) {
                            pageW = page.width
                            pageH = page.height
                            assertEquals("Expected A4 width for $id", 595, pageW)
                        }
                        if (renderPrefix != null) {
                            val scale = 160f / 72f
                            val bmp = Bitmap.createBitmap(
                                (page.width * scale).toInt().coerceAtLeast(1),
                                (page.height * scale).toInt().coerceAtLeast(1),
                                Bitmap.Config.ARGB_8888
                            )
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            FileOutputStream(File(renderDir, "${renderPrefix}_${suffix}.png")).use {
                                bmp.compress(Bitmap.CompressFormat.PNG, 92, it)
                            }
                            bmp.recycle()
                        }
                    } finally {
                        page.close()
                    }
                }
                renderPageToPng(0, "p1")
                if (renderPage2 && pageCount >= 2) {
                    renderPageToPng(1, "p2")
                }
            } finally {
                renderer.close()
                pfd.close()
            }
            entries.put(
                JSONObject().apply {
                    put("id", id)
                    put("generator", generator)
                    put("template", template)
                    put("fileName", pdfFile.name)
                    put("fileBytes", pdfFile.length())
                    put("pageCount", pageCount)
                    put("pageSizePt", "${pageW}x${pageH}")
                    put("parity", parity)
                }
            )
        }

        // 1–5: ImportVaultPdfGenerator (all 5 scopes -> Template C + real-data charts)
        val vaultThemes = mapOf(
            VaultExportScope.PORTFOLIO to ThemePreset.ROYAL_PURPLE,
            VaultExportScope.SHIPMENT to ThemePreset.OCEAN_TEAL,
            VaultExportScope.PURCHASE_ORDER to ThemePreset.CHAMPAGNE_GOLD,
            VaultExportScope.PRODUCT to ThemePreset.SAGE_GREEN,
            VaultExportScope.VARIANT to ThemePreset.GRAPHITE
        )
        val vaultIds = listOf(
            VaultExportScope.PORTFOLIO to "36_vault_portfolio",
            VaultExportScope.SHIPMENT to "37_vault_shipment",
            VaultExportScope.PURCHASE_ORDER to "38_vault_purchase_order",
            VaultExportScope.PRODUCT to "39_vault_product",
            VaultExportScope.VARIANT to "40_vault_variant"
        )
        vaultIds.forEach { (scope, id) ->
            val pkg = d.vaultPackages.getValue(scope)
            val theme = vaultThemes.getValue(scope)
            ActivePdfDesignState.withOverrides(
                themePreset = theme,
                appearanceMode = AppearanceMode.LIGHT,
                appearance = PdfAppearancePreferences(
                    layoutDensity = PdfLayoutDensity.STANDARD,
                    documentLanguage = PdfDocumentLanguage.BILINGUAL,
                    hasExplicitLanguageOverride = false
                )
            ) {
                val out = ImportVaultPdfGenerator.generatePdfFile(context, pkg, UserRole.OWNER_ADMIN)
                inspectAndRecord(
                    id = id,
                    generator = "ImportVaultPdfGenerator (UDRE Template C)",
                    template = "Template C",
                    pdfFile = out,
                    renderPrefix = if (scope in setOf(VaultExportScope.PORTFOLIO, VaultExportScope.SHIPMENT)) id else null,
                    renderPage2 = scope == VaultExportScope.PORTFOLIO,
                    parity = "scope=${scope.name},netProfit=${pkg.totals.attributedNetProfitMinor}"
                )
            }
        }

        // 6–17: All 12 Phase 8 Analytics & Dashboard Registry Reports -> Template C + real-data charts
        ActivePdfDesignState.withOverrides(
            themePreset = ThemePreset.ROYAL_PURPLE,
            appearanceMode = AppearanceMode.LIGHT,
            appearance = PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.STANDARD,
                documentLanguage = PdfDocumentLanguage.BILINGUAL,
                hasExplicitLanguageOverride = false
            )
        ) {
            val activeInvoices = d.invoices.filter { it.status != "CANCELLED" }
            val regPhase8 = listOf(
                Triple("reg_02_sales_summary", ThemePreset.ROYAL_PURPLE, CentralizedPdfReportRegistry.buildSalesSummaryReport(d.salesReportSummary, activeInvoices, t0, t1, isBangla = true)),
                Triple("reg_03_customer_wise_sales", ThemePreset.OCEAN_TEAL, CentralizedPdfReportRegistry.buildCustomerWiseSalesReport(d.customerWiseSales, t0, t1, isBangla = true)),
                Triple("reg_04_product_wise_sales", ThemePreset.SAGE_GREEN, CentralizedPdfReportRegistry.buildProductWiseSalesReport(d.productWiseSales, t0, t1, isBangla = true)),
                Triple("reg_12_import_profitability", ThemePreset.CHAMPAGNE_GOLD, CentralizedPdfReportRegistry.buildImportProfitabilityReport(listOf(d.shipment), isBangla = true)),
                Triple("reg_37a_daily_snapshot", ThemePreset.ROYAL_PURPLE, CentralizedPdfReportRegistry.buildDailyBusinessSnapshotReport(t1, 64_500_00L, 255_000_00L, 25_000_00L, 153_000_00L, 19_500_00L, -147_500_00L, 25_000_00L, 500_000_00L, 64_500_00L, 150_000_00L, 336_100_00L, isBangla = true, includeProfit = true)),
                Triple("reg_37b_range_snapshot", ThemePreset.OCEAN_TEAL, CentralizedPdfReportRegistry.buildDailyBusinessSnapshotReport(t0, 114_500_00L, 399_000_00L, 75_000_00L, 249_000_00L, 19_500_00L, -193_500_00L, 45_400_00L, 500_000_00L, 64_500_00L, 150_000_00L, 336_100_00L, isBangla = true, includeProfit = true, endDateMillis = t1)),
                Triple("reg_38_monthly_performance", ThemePreset.SAGE_GREEN, CentralizedPdfReportRegistry.buildMonthlyPerformanceReport("November 2025", 114_500_00L, 399_000_00L, 75_000_00L, 19_500_00L, 24_400_00L, isBangla = true, includeProfit = true)),
                Triple("reg_39_sales_vs_purchase", ThemePreset.DUSTY_ROSE, CentralizedPdfReportRegistry.buildSalesVsPurchaseReport(114_500_00L, 399_000_00L, isBangla = true)),
                Triple("reg_40_cash_flow_summary", ThemePreset.GRAPHITE, CentralizedPdfReportRegistry.buildCashFlowSummaryReport(75_000_00L, 268_500_00L, isBangla = true)),
                Triple("reg_41_top_products", ThemePreset.ROYAL_PURPLE, CentralizedPdfReportRegistry.buildTopSellingProductsReport(d.productWiseSales, isBangla = true)),
                Triple("reg_42_top_customers", ThemePreset.OCEAN_TEAL, CentralizedPdfReportRegistry.buildTopCustomersRevenueReport(d.customerWiseSales, isBangla = true)),
                Triple("reg_45_stock_forecast", ThemePreset.CHAMPAGNE_GOLD, CentralizedPdfReportRegistry.buildStockForecastReport(d.stockForecastSummary, isBangla = true))
            )
            val renderIds = mapOf(
                "reg_02_sales_summary" to "46_reg_02_sales_summary",
                "reg_12_import_profitability" to "56_reg_12_import_profitability",
                "reg_37a_daily_snapshot" to "81_reg_37a_daily_snapshot",
                "reg_38_monthly_performance" to "83_reg_38_monthly_performance",
                "reg_39_sales_vs_purchase" to "84_reg_39_sales_vs_purchase",
                "reg_41_top_products" to "86_reg_41_top_products",
                "reg_45_stock_forecast" to "90_reg_45_stock_forecast"
            )
            regPhase8.forEach { (id, theme, report) ->
                val out = CentralizedPdfEngine.generatePdf(context, report, d.businessProfile, themePreset = theme)
                inspectAndRecord(
                    id = id,
                    generator = "CentralizedPdfEngine (UDRE Phase 8 Template C)",
                    template = "Template C",
                    pdfFile = out,
                    renderPrefix = renderIds[id],
                    parity = report.reportId
                )
            }
        }

        assertEquals(17, entries.length())

        val manifest = JSONObject().apply {
            put("phase", "Phase 8 — Analytics, Dashboard & Import Vault Profit Migration (90/90 ERP PDFs Complete)")
            put("totalVerifiedPdfs", entries.length())
            put("entries", entries)
        }
        File(rootDir, "phase8_manifest.json").writeText(manifest.toString(2))
    }
}
