package com.pocketdev.advance_erp

import com.pocketdev.advance_erp.core.communication.graphics.BrandedDocumentPalette
import com.pocketdev.advance_erp.core.theme.ActiveDocumentTheme
import com.pocketdev.advance_erp.core.theme.DocumentThemePalette
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.data.entity.Customer
import com.pocketdev.advance_erp.data.entity.SalesInvoice
import com.pocketdev.advance_erp.feature.sales.filterSalesInvoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DocumentThemeAndSelectionSafetyTest {

    @Test
    fun documentThemePalette_allSixPresetsStayPrintSafeWithDistinctBrandAndWcagContrast() {
        val palettes = ThemePreset.entries.map { DocumentThemePalette.forPreset(it) }

        assertEquals(6, palettes.size)
        assertEquals(6, palettes.map { it.brandPrimary }.toSet().size)
        assertEquals(6, palettes.map { it.brandDeep }.toSet().size)

        palettes.forEach { palette ->
            assertEquals(
                "Preset ${palette.preset} must preserve pure white paper",
                DocumentThemePalette.PAGE_WHITE,
                palette.pageWhite
            )
            val excelHex = DocumentThemePalette.toExcelArgb(palette.brandPrimary)
            assertEquals("Expected 8-char Excel ARGB for ${palette.preset}: $excelHex", 8, excelHex.length)
            assertTrue("Expected opaque FF alpha in $excelHex", excelHex.startsWith("FF"))

            val headerContrast = DocumentThemePalette.wcagContrastRatio(
                DocumentThemePalette.PAGE_WHITE,
                palette.brandDeep
            )
            assertTrue(
                "Preset ${palette.preset} header white-on-brand contrast ($headerContrast) must be >= 4.5",
                headerContrast >= 4.5
            )

            val bodyContrast = DocumentThemePalette.wcagContrastRatio(
                palette.textPrimary,
                DocumentThemePalette.PAGE_WHITE
            )
            assertTrue(
                "Preset ${palette.preset} body text contrast ($bodyContrast) must be >= 7.0",
                bodyContrast >= 7.0
            )
        }
    }

    @Test
    fun brandedDocumentPalette_withPresetOverridesThreadLocallyAndRestoresPreviousState() {
        val originalPreset = ActiveDocumentTheme.currentPreset
        try {
            ActiveDocumentTheme.updatePreset(ThemePreset.ROYAL_PURPLE)
            val purplePrimary = BrandedDocumentPalette.BrandPurplePrimary

            ThemePreset.entries.forEach { preset ->
                BrandedDocumentPalette.withPreset(preset) {
                    assertEquals(0xFFFFFFFF.toInt(), BrandedDocumentPalette.PageWhite)
                    assertEquals(
                        DocumentThemePalette.forPreset(preset).brandPrimary,
                        BrandedDocumentPalette.BrandPurplePrimary
                    )
                }
            }

            BrandedDocumentPalette.withPreset(ThemePreset.OCEAN_TEAL) {
                val tealExpected = DocumentThemePalette.forPreset(ThemePreset.OCEAN_TEAL).brandPrimary
                assertEquals(tealExpected, BrandedDocumentPalette.BrandPurplePrimary)
                assertNotEquals(purplePrimary, BrandedDocumentPalette.BrandPurplePrimary)
            }

            assertEquals(ThemePreset.ROYAL_PURPLE, ActiveDocumentTheme.currentPreset)
            assertEquals(purplePrimary, BrandedDocumentPalette.BrandPurplePrimary)
        } finally {
            ActiveDocumentTheme.updatePreset(originalPreset)
        }
    }

    @Test
    fun filterSalesInvoices_matchesEnglishBanglaPhoneNameCodeInvoiceNumberAndStatus() {
        val customer = Customer(
            id = "c1",
            customerCode = "CUST-101",
            name = "Rahim Traders",
            phone = "01711223344",
            address = "Dhaka"
        )
        val invoice = SalesInvoice(
            id = "i1",
            invoiceNumber = "INV-2026-001",
            customerId = "c1",
            customerName = "Rahim Traders",
            warehouseId = "w1",
            warehouseName = "Main",
            status = "ISSUED"
        )
        val invoices = listOf(invoice)
        val customersById = mapOf(customer.id to customer)

        assertEquals(1, filterSalesInvoices(invoices, customersById, "01711", "ALL").size)
        assertEquals(1, filterSalesInvoices(invoices, customersById, "০১৭১১", "ALL").size)
        assertEquals(1, filterSalesInvoices(invoices, customersById, "CUST-101", "ALL").size)
        assertEquals(1, filterSalesInvoices(invoices, customersById, "Rahim", "ALL").size)
        assertEquals(1, filterSalesInvoices(invoices, customersById, "০০১", "ISSUED").size)
        assertEquals(0, filterSalesInvoices(invoices, customersById, "০০১", "PAID").size)
    }

    @Test
    fun creationAndPaymentDialogs_enforceExplicitPartyAndItemSelectionWithoutAutoDefaults() {
        val partySelectionDialogs = listOf(
            "src/main/java/com/pocketdev/advance_erp/feature/sales/CreateInvoiceDialog.kt",
            "src/main/java/com/pocketdev/advance_erp/feature/sales/RecordCustomerPaymentDialog.kt",
            "src/main/java/com/pocketdev/advance_erp/feature/sales/PosDialog.kt",
            "src/main/java/com/pocketdev/advance_erp/feature/imports/CreatePurchaseOrderDialog.kt",
            "src/main/java/com/pocketdev/advance_erp/feature/imports/RecordSupplierPaymentDialog.kt",
            "src/main/java/com/pocketdev/advance_erp/feature/imports/CreateShipmentDialog.kt",
            "src/main/java/com/pocketdev/advance_erp/feature/imports/ShipmentWorkspaceDialog.kt"
        )

        partySelectionDialogs.forEach { path ->
            val file = File(path)
            assertTrue("Expected dialog file to exist: ${file.absolutePath}", file.exists())
            val content = file.readText(Charsets.UTF_8)
            assertFalse(
                "${file.name} must not auto-select customers.firstOrNull()",
                content.contains("customers.firstOrNull()")
            )
            assertFalse(
                "${file.name} must not auto-select suppliers.firstOrNull()",
                content.contains("suppliers.firstOrNull()")
            )
        }

        val createInvoiceContent = File(
            "src/main/java/com/pocketdev/advance_erp/feature/sales/CreateInvoiceDialog.kt"
        ).readText(Charsets.UTF_8)
        assertFalse(
            "CreateInvoiceDialog.kt must not auto-populate createDefaultItemDraft",
            createInvoiceContent.contains("createDefaultItemDraft")
        )
    }

    @Test
    fun salesScreen_displaysCustomerNameInBoldAcrossInvoicesAndReturnsCards() {
        val salesScreen = File(
            "src/main/java/com/pocketdev/advance_erp/feature/sales/SalesScreen.kt"
        ).readText(Charsets.UTF_8)

        assertTrue(
            "SalesScreen InvoicesTab must render inv.customerName with FontWeight.Bold",
            Regex("""inv\.customerName[\s\S]{0,180}FontWeight\.Bold""").containsMatchIn(salesScreen)
        )
        assertTrue(
            "SalesScreen ReturnsTab must render ret.customerName with FontWeight.Bold",
            Regex("""ret\.customerName[\s\S]{0,180}FontWeight\.Bold""").containsMatchIn(salesScreen)
        )
    }
}
