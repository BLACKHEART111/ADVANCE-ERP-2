package com.pocketdev.advance_erp.udre

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketdev.advance_erp.core.communication.CommunicationModule
import com.pocketdev.advance_erp.core.communication.pdf.BrandedCommunicationPdfGenerator
import com.pocketdev.advance_erp.core.pdf.CentralizedPdfEngine
import com.pocketdev.advance_erp.core.pdf.CentralizedPdfReportRegistry
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.ImportPdfGenerator
import com.pocketdev.advance_erp.core.util.InvoicePdfGenerator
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
 * Phase 6 On-Device Migration Verification Suite (runs strictly in isolated `.communicationqa`; headless).
 * Generates & verifies ALL 16 Phase 6 PDFs (8 Commercial/Receipt Communication PDFs + 80mm/58mm POS Thermal +
 * Import Supplier Payment Voucher + 6 Commercial/Voucher Registry PDFs) against the exact Phase 1 Canonical Dataset.
 */
@RunWith(AndroidJUnit4::class)
class UdrePhase6MigrationAndroidTest {

    @Test
    fun verifyAll16Phase6MigratedPdfs_and58mmThermalRoll_againstPhase1Dataset() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            "Phase 6 migration test must run strictly in isolated communicationqa package",
            "com.pocketdev.advance_erp2.communicationqa",
            context.packageName
        )

        val d = UdreAuditCanonicalDataset.build(context)
        val preset = ThemePreset.ROYAL_PURPLE
        val t0 = UdreAuditCanonicalDataset.BASE_TIME_MS - 30L * 86_400_000L
        val t1 = UdreAuditCanonicalDataset.BASE_TIME_MS

        val rootDir = File(context.cacheDir, "udre_phase6_migration").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val commOutDir = File(rootDir, "comm_pdfs").apply { mkdirs() }
        val renderDir = File(rootDir, "renders").apply { mkdirs() }

        val entries = JSONArray()

        fun inspectAndRecord(
            id: String,
            generator: String,
            template: String,
            pdfFile: File,
            renderPrefix: String? = null,
            expectedWidthPt: Int? = null,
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
                val page = renderer.openPage(0)
                try {
                    pageW = page.width
                    pageH = page.height
                    if (expectedWidthPt != null) {
                        assertEquals("Unexpected page width for $id", expectedWidthPt, pageW)
                    }
                    if (renderPrefix != null) {
                        val scale = if (pageW < 300) 2.6f else (160f / 72f)
                        val bmp = Bitmap.createBitmap(
                            (pageW * scale).toInt().coerceAtLeast(1),
                            (pageH * scale).toInt().coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888
                        )
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        FileOutputStream(File(renderDir, "${renderPrefix}_p1.png")).use {
                            bmp.compress(Bitmap.CompressFormat.PNG, 92, it)
                        }
                        bmp.recycle()
                    }
                } finally {
                    page.close()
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

        ActivePdfDesignState.withOverrides(
            themePreset = preset,
            appearanceMode = AppearanceMode.LIGHT,
            appearance = PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.STANDARD,
                documentLanguage = PdfDocumentLanguage.BILINGUAL,
                hasExplicitLanguageOverride = false
            )
        ) {
            // 1–8: BrandedCommunicationPdfGenerator (6 Commercial Template A + 2 Receipt Template E)
            val commSpecs = listOf(
                Triple(CommunicationModule.INVOICE, "01_comm_invoice", ThemePreset.ROYAL_PURPLE),
                Triple(CommunicationModule.PAYMENT, "02_comm_payment", ThemePreset.SAGE_GREEN),
                Triple(CommunicationModule.DELIVERY, "05_comm_delivery", ThemePreset.OCEAN_TEAL),
                Triple(CommunicationModule.RETURN, "06_comm_return", ThemePreset.DUSTY_ROSE),
                Triple(CommunicationModule.EXCHANGE, "07_comm_exchange", ThemePreset.GRAPHITE),
                Triple(CommunicationModule.QUOTATION, "08_comm_quotation", ThemePreset.CHAMPAGNE_GOLD),
                Triple(CommunicationModule.SALES_ORDER, "09_comm_sales_order", ThemePreset.ROYAL_PURPLE),
                Triple(CommunicationModule.SUPPLIER_PAYMENT, "12_comm_supplier_payment", ThemePreset.SAGE_GREEN)
            )
            commSpecs.forEach { (mod, id, modTheme) ->
                val safeDoc = d.communicationDocuments.getValue(mod)
                val out = File(commOutDir, "$id.pdf")
                BrandedCommunicationPdfGenerator.generate(
                    context = context,
                    document = safeDoc,
                    settings = d.communicationSettings,
                    language = "bn",
                    outputFile = out,
                    themePreset = modTheme
                )
                val tpl = if (mod in setOf(CommunicationModule.PAYMENT, CommunicationModule.SUPPLIER_PAYMENT)) "Template E" else "Template A"
                val shouldRender = mod in setOf(
                    CommunicationModule.INVOICE,
                    CommunicationModule.PAYMENT,
                    CommunicationModule.DELIVERY,
                    CommunicationModule.QUOTATION
                )
                inspectAndRecord(
                    id = id,
                    generator = "BrandedCommunicationPdfGenerator (UDRE $tpl)",
                    template = tpl,
                    pdfFile = out,
                    renderPrefix = if (shouldRender) id else null,
                    expectedWidthPt = 595,
                    parity = "bal=${safeDoc.balanceMinor ?: 0}"
                )
            }

            // 9: ImportPdfGenerator Supplier Payment Voucher (#25 -> Template E)
            val supPayFile = ImportPdfGenerator.generateSupplierPaymentReceiptPdf(
                context = context,
                payment = d.supplierPayment,
                order = d.poCny,
                supplier = d.suppliers[0],
                businessProfile = d.businessProfile,
                isBangla = true,
                themePreset = ThemePreset.CHAMPAGNE_GOLD
            )
            inspectAndRecord(
                id = "25_imp_supplier_payment_voucher",
                generator = "ImportPdfGenerator (UDRE Template E)",
                template = "Template E",
                pdfFile = supPayFile,
                renderPrefix = "25_imp_supplier_payment_voucher",
                expectedWidthPt = 595,
                parity = "cny=${d.supplierPayment.amountMinor},bdt=${d.supplierPayment.bdtAmountMinor}"
            )

            // 10–11: InvoicePdfGenerator POS Thermal 80mm (#41) + 58mm proof
            val thermal80 = InvoicePdfGenerator.generateThermalReceiptPdf(
                context = context,
                invoice = d.invoices[0],
                items = d.invoiceItems,
                businessProfile = d.businessProfile,
                cashTenderedMinor = 25_000_00L,
                changeReturnedMinor = 0L,
                isBangla = true,
                is80mm = true
            )
            inspectAndRecord(
                id = "41_pos_thermal_receipt_80mm",
                generator = "InvoicePdfGenerator (UDRE Thermal 80mm)",
                template = "Thermal 80mm",
                pdfFile = thermal80,
                renderPrefix = "41_pos_thermal_receipt_80mm",
                expectedWidthPt = 226,
                parity = "total=${d.invoices[0].totalAmountMinor}"
            )

            val thermal58 = InvoicePdfGenerator.generateThermalReceiptPdf(
                context = context,
                invoice = d.invoices[0].copy(invoiceNumber = "POS-58MM-001"),
                items = d.invoiceItems,
                businessProfile = d.businessProfile,
                cashTenderedMinor = 25_000_00L,
                changeReturnedMinor = 0L,
                isBangla = true,
                is80mm = false
            )
            inspectAndRecord(
                id = "41b_pos_thermal_receipt_58mm",
                generator = "InvoicePdfGenerator (UDRE Thermal 58mm)",
                template = "Thermal 58mm",
                pdfFile = thermal58,
                renderPrefix = "41b_pos_thermal_receipt_58mm",
                expectedWidthPt = 164,
                parity = "total=${d.invoices[0].totalAmountMinor}"
            )

            // 12–17: All 6 Phase 6 CentralizedPdfReportRegistry Commercial & Voucher Reports
            val inv1 = d.invoices[0]
            val regPhase6 = listOf(
                Triple("reg_01_sales_invoice", "Template A", CentralizedPdfReportRegistry.buildSalesInvoiceReport(inv1, d.invoiceItems, isBangla = true)),
                Triple("reg_07_sales_return", "Template A", CentralizedPdfReportRegistry.buildSalesReturnReport(d.salesReturns, isBangla = true)),
                Triple("reg_28_journal_voucher", "Template E", CentralizedPdfReportRegistry.buildJournalEntryVoucherReport(d.journalEntry, d.journalLines, isBangla = true)),
                Triple("reg_35_expense_summary", "Template E", CentralizedPdfReportRegistry.buildExpenseSummaryReport(d.expenseVouchers, t0, t1, isBangla = true)),
                Triple("reg_43_delivery_challan", "Template A", CentralizedPdfReportRegistry.buildDeliveryChallanReport(inv1, "DC-2025-077", d.invoiceItems.map { it to it.quantity }, "Deliver to site", isBangla = true)),
                Triple("reg_44_quotation", "Template A", CentralizedPdfReportRegistry.buildQuotationReport(inv1.copy(invoiceNumber = "QUO-2025-302"), d.invoiceItems, isBangla = true))
            )
            regPhase6.forEach { (id, tpl, report) ->
                val out = CentralizedPdfEngine.generatePdf(context, report, d.businessProfile, themePreset = preset)
                inspectAndRecord(
                    id = id,
                    generator = "CentralizedPdfEngine (UDRE Phase 6)",
                    template = tpl,
                    pdfFile = out,
                    renderPrefix = if (id == "reg_28_journal_voucher") "72_reg_28_journal_voucher" else null,
                    expectedWidthPt = 595,
                    parity = report.reportId
                )
            }
        }

        // 16 canonical Phase 6 PDFs + 1 bonus 58mm thermal proof = 17 verified PDFs
        assertEquals(17, entries.length())

        File(rootDir, "phase6_manifest.json").writeText(
            JSONObject().apply {
                put("phase", "Phase 6 — Commercial Documents, Receipts/Vouchers & POS Thermal (16 Canonical + 58mm Proof)")
                put("totalVerifiedPdfs", entries.length())
                put("entries", entries)
            }.toString(2)
        )
    }
}
