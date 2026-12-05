package com.pocketdev.advance_erp.core.pdf.udre.adapters

import android.content.Context
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.UdreBrandingResolver
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.components.LedgerTableRowInput
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.PartyInfoData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreSignatureSlot
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableCellData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableRowData
import com.pocketdev.advance_erp.core.pdf.udre.templates.FinancialReportInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.FinancialStatementSection
import com.pocketdev.advance_erp.core.pdf.udre.templates.LedgerStatementInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateBLedgerStatement
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateFFinancialReport
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.CustomReportPdfConfig
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.data.entity.Customer
import com.pocketdev.advance_erp.data.entity.Product
import com.pocketdev.advance_erp.data.entity.Supplier
import com.pocketdev.advance_erp.domain.model.BusinessSummaryDashboardData
import com.pocketdev.advance_erp.domain.model.ControlCenterFilterState
import com.pocketdev.advance_erp.domain.model.UnifiedTransactionItem
import java.io.File

/**
 * Phase 5 UDRE Adapter for `ControlCenterPdfGenerator`:
 * - `#17` Master Business Control Center Report -> **Template B** (`TemplateBLedgerStatement`)
 * - `#18` Custom Modular Business Report -> **Template F** (`TemplateFFinancialReport`)
 *
 * Fixes all verified Phase 1 defects:
 * - Eliminates `Page N of N` pagination bug via Two-Pass pagination (`Page 1 of M .. Page M of M`).
 * - Eliminates right-column Debit/Credit/Balance collision via `UdreColumnLayoutEngine`.
 * - Eliminates Bangla `_____.pdf` filename corruption via `UdreFormatters.sanitizePdfFileName`.
 * - Eliminates silent `activeProducts.take(15)` data drop in modular inventory overview.
 * - Preserves `canViewProfit` access gate and canonical customer/supplier due totals 1:1.
 */
object UdreControlCenterAdapter {

    fun buildMasterReportRequest(
        context: Context?,
        title: String,
        filterState: ControlCenterFilterState,
        summary: BusinessSummaryDashboardData,
        transactions: List<UnifiedTransactionItem>,
        businessProfile: BusinessProfile?,
        canViewProfit: Boolean,
        isBangla: Boolean,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = appearance,
            appLanguage = if (isBangla) AppLanguage.BANGLA else AppLanguage.ENGLISH,
            family = UdreDocumentFamily.LEDGER_STATEMENT_B,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = context != null)
        val fmtMoney = { minor: Long -> UdreFormatters.formatMoneyMinor(minor, "BDT", lang) }

        val (fromMs, toMs) = filterState.dateRangeOption.getBoundsMillis(filterState.customStartDate, filterState.customEndDate)
        val isAllTime = filterState.dateRangeOption.name == "ALL_TIME" || fromMs == 0L
        val effectiveStart = if (isAllTime) null else fromMs
        val effectiveEnd = if (isAllTime) null else minOf(toMs, generatedAtMs)

        // Single-row compact KPI strip keeps Page-1 top <= 24% budget while surfacing core metrics
        val kpiCards = buildList {
            add(UdreKpiCardItem("মোট বিক্রয়", "Total Sales", fmtMoney(summary.totalSalesMinor), semanticPair = sem.creditBlue))
            add(UdreKpiCardItem("মোট ক্রয়", "Total Purchase", fmtMoney(summary.totalPurchaseMinor), semanticPair = sem.neutralTheme))
            add(UdreKpiCardItem("গ্রহণ / পরিশোধ", "Received", fmtMoney(summary.totalReceivedMinor), semanticPair = sem.positiveGreen))
            add(UdreKpiCardItem("মোট ব্যয়", "Expenses", fmtMoney(summary.totalExpensesMinor), semanticPair = sem.warningAmber))
            if (canViewProfit) {
                val profitPair = if (summary.netProfitMinor >= 0L) sem.positiveGreen else sem.dangerRed
                add(UdreKpiCardItem("নিট মুনাফা", "Net Profit", fmtMoney(summary.netProfitMinor), semanticPair = profitPair))
            } else {
                add(UdreKpiCardItem("পাওনা (AR)", "Receivable", fmtMoney(summary.totalOutstandingReceivableMinor), semanticPair = sem.dangerRed))
            }
        }

        val rows = transactions.map { item ->
            val upperStatus = item.status.uppercase()
            val isCancelled = upperStatus.contains("CANCEL") || upperStatus.contains("VOID") || upperStatus.contains("REVERS")
            val statusPair = when {
                isCancelled -> sem.dangerRed
                upperStatus.contains("PAID") || upperStatus.contains("COMPLETED") || upperStatus.contains("POSTED") -> sem.positiveGreen
                upperStatus.contains("PARTIAL") || upperStatus.contains("DUE") || upperStatus.contains("PENDING") -> sem.warningAmber
                else -> sem.creditBlue
            }
            val metaSub = buildList {
                add(item.category.titleEn)
                item.paymentMethod?.takeIf { it.isNotBlank() }?.let { add(it) }
            }.joinToString(" • ")

            LedgerTableRowInput(
                dateText = UdreFormatters.formatDate(item.date, lang),
                referenceText = item.referenceNumber,
                particularsText = "${item.primaryEntityName} — ${item.particulars}",
                fxOrNoteSubline = metaSub,
                statusText = item.status,
                statusPair = statusPair,
                debitText = if (item.isInflow) fmtMoney(item.amountMinor) else "",
                creditText = if (!item.isInflow) fmtMoney(item.amountMinor) else "",
                balanceText = item.runningBalanceMinor?.let(fmtMoney) ?: "—",
                isCancelledOrReversed = isCancelled
            )
        }

        val closingSubtitle = buildList {
            add("${UdreLocalizer.text("পরিশোধ", "Paid", lang)}: ${fmtMoney(summary.totalPaidMinor)}")
            add("${UdreLocalizer.text("পাওনা", "AR", lang)}: ${fmtMoney(summary.totalOutstandingReceivableMinor)}")
            add("${UdreLocalizer.text("দেনা", "AP", lang)}: ${fmtMoney(summary.totalOutstandingPayableMinor)}")
            if (canViewProfit) {
                add("${UdreLocalizer.text("গ্রস লাভ", "GP", lang)}: ${fmtMoney(summary.grossProfitMinor)}")
            }
        }.joinToString("  •  ")

        val resolvedTitle = title.trim().ifBlank {
            if (isBangla) "বিজনেস কন্ট্রোল সেন্টার লেজার" else "Business Control Center Ledger"
        }

        val input = LedgerStatementInput(
            titleBn = resolvedTitle,
            titleEn = resolvedTitle,
            documentNumber = "BCC-${transactions.size}",
            party = PartyInfoData(
                sectionTitleBn = "রিপোর্ট",
                sectionTitleEn = "Report",
                partyName = "ADVANCE BUSINESS CONTROL CENTER",
                extraLine = if (isBangla) "${transactions.size}টি লেনদেন" else "${transactions.size} transactions"
            ),
            startDateMs = effectiveStart,
            endDateMs = effectiveEnd,
            kpiCards = kpiCards,
            rows = rows,
            tableTitleBn = "লেনদেন নিবন্ধন (Transaction Register)",
            tableTitleEn = "Transaction Register",
            includeStatusColumn = true,
            closingBalanceCard = OutstandingBalanceData(
                titleBn = "সর্বমোট সমাপনী ব্যালেন্স",
                titleEn = "Closing Period Balance",
                amountText = fmtMoney(summary.closingBalanceMinor),
                subtitle = closingSubtitle,
                semanticPair = if (summary.closingBalanceMinor >= 0L) sem.positiveGreen else sem.dangerRed
            ),
            notes = listOf(
                if (canViewProfit) {
                    "Gross Profit: ${fmtMoney(summary.grossProfitMinor)} | Net Profit (after OpEx & invoice tax): ${fmtMoney(summary.netProfitMinor)} | Receivables: ${fmtMoney(summary.totalOutstandingReceivableMinor)} | Payables: ${fmtMoney(summary.totalOutstandingPayableMinor)}"
                } else {
                    "Receivables: ${fmtMoney(summary.totalOutstandingReceivableMinor)} | Payables: ${fmtMoney(summary.totalOutstandingPayableMinor)} | Profit visibility restricted to Admin/Owner."
                }
            ),
            generatedAtMs = generatedAtMs,
            footerLeftCaption = "ADVANCE Business Control Center • Confidential"
        )

        return TemplateBLedgerStatement.buildLayoutRequest(
            context = context,
            branding = branding,
            input = input,
            tokens = tokens
        )
    }

    fun renderMasterReportToFile(
        context: Context,
        title: String,
        filterState: ControlCenterFilterState,
        summary: BusinessSummaryDashboardData,
        transactions: List<UnifiedTransactionItem>,
        businessProfile: BusinessProfile?,
        canViewProfit: Boolean,
        isBangla: Boolean,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        outputFile: File? = null
    ): UdreRenderResult {
        val branding = UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = true)
        return try {
            val request = buildMasterReportRequest(
                context = context,
                title = title,
                filterState = filterState,
                summary = summary,
                transactions = transactions,
                businessProfile = businessProfile,
                canViewProfit = canViewProfit,
                isBangla = isBangla,
                themePreset = themePreset,
                appearance = appearance,
                brandingOverride = branding
            )
            val target = outputFile ?: run {
                val pdfDir = File(context.cacheDir, "reports_pdf").apply { mkdirs() }
                val safeName = UdreFormatters.sanitizePdfFileName(
                    "${title.trim().ifBlank { "control_center_report" }}_${System.currentTimeMillis()}",
                    "control_center_report_${System.currentTimeMillis()}"
                )
                File(pdfDir, safeName)
            }
            UdrePdfRenderEngine.renderToFile(context, request, target)
        } finally {
            branding.recycleBitmaps()
        }
    }

    fun buildCustomModularReportRequest(
        context: Context?,
        config: CustomReportPdfConfig,
        filterState: ControlCenterFilterState,
        summary: BusinessSummaryDashboardData,
        transactions: List<UnifiedTransactionItem>,
        customers: List<Customer>,
        suppliers: List<Supplier>,
        products: List<Product>,
        businessProfile: BusinessProfile?,
        canViewProfit: Boolean,
        isBangla: Boolean,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        val effectiveAppearance = appearance.copy(showSignatureArea = config.includeAuthorizedSignature && appearance.showSignatureArea)
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = effectiveAppearance,
            appLanguage = if (isBangla) AppLanguage.BANGLA else AppLanguage.ENGLISH,
            family = UdreDocumentFamily.FINANCIAL_REPORT_F,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val lang = tokens.effectiveLanguage
        val sem = tokens.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(context, businessProfile, effectiveAppearance, loadBitmaps = context != null)
        val fmtMoney = { minor: Long -> UdreFormatters.formatMoneyMinor(minor, "BDT", lang) }

        val resolvedTitle = config.title.trim().ifBlank {
            if (isBangla) "কাস্টমাইজড বিজনেস রিপোর্ট" else "Custom Modular Business Report"
        }

        val (fromMs, toMs) = filterState.dateRangeOption.getBoundsMillis(filterState.customStartDate, filterState.customEndDate)
        val isAllTime = filterState.dateRangeOption.name == "ALL_TIME" || fromMs == 0L
        val effectiveStart = if (isAllTime) null else fromMs
        val effectiveEnd = if (isAllTime) null else minOf(toMs, generatedAtMs)

        // Canonical single-source-of-truth customer & supplier dues (100% identical to legacy)
        val canonicalCustomerDues = customers.filter { it.isActive && it.outstandingBalanceMinor > 0L }
            .sortedByDescending { it.outstandingBalanceMinor }
        val canonicalSupplierDues = suppliers.filter { it.isActive && it.outstandingPayableMinor > 0L }
            .sortedByDescending { it.outstandingPayableMinor }
        val totalCanonicalCustomerDue = canonicalCustomerDues.sumOf { it.outstandingBalanceMinor }
        val totalCanonicalSupplierDue = canonicalSupplierDues.sumOf { it.outstandingPayableMinor }
        val activeProducts = products.filter { it.isActive }

        val kpiCards = if (config.includeExecutiveKpis) {
            buildList {
                add(UdreKpiCardItem("মোট বিক্রয়", "Total Sales", fmtMoney(summary.totalSalesMinor), semanticPair = sem.creditBlue))
                add(UdreKpiCardItem("মোট ক্রয়", "Total Purchase", fmtMoney(summary.totalPurchaseMinor), semanticPair = sem.neutralTheme))
                add(UdreKpiCardItem("মোট গ্রহণ", "Total Received", fmtMoney(summary.totalReceivedMinor), semanticPair = sem.positiveGreen))
                add(UdreKpiCardItem("মোট পরিশোধ", "Total Paid", fmtMoney(summary.totalPaidMinor), semanticPair = sem.neutralTheme))
                add(UdreKpiCardItem("মোট ব্যয়", "Expenses", fmtMoney(summary.totalExpensesMinor), semanticPair = sem.warningAmber))
                add(UdreKpiCardItem("গ্রাহক পাওনা", "Customer Due", fmtMoney(totalCanonicalCustomerDue), semanticPair = sem.warningAmber))
                add(UdreKpiCardItem("সরবরাহকারী দেনা", "Supplier Due", fmtMoney(totalCanonicalSupplierDue), semanticPair = sem.dangerRed))
                if (canViewProfit) {
                    add(UdreKpiCardItem("নিট মুনাফা", "Net Profit", fmtMoney(summary.netProfitMinor), semanticPair = if (summary.netProfitMinor >= 0L) sem.positiveGreen else sem.dangerRed))
                } else {
                    add(UdreKpiCardItem("মুনাফা (গোপনীয়)", "Profit (Admin)", "—", semanticPair = sem.neutralTheme))
                }
            }
        } else emptyList()

        val kvColumns = listOf(
            UdreColumnSpec("metric", UdreLocalizer.text("বিবরণ / খাত", "Metric / Particulars", lang), UdreHorizontalAlignment.START, false, 240f, weight = 3.0f),
            UdreColumnSpec("val", UdreLocalizer.text("পরিমাণ (BDT)", "Amount / Value", lang), UdreHorizontalAlignment.END, true, 120f, weight = 1.2f, canWrap = false)
        )

        val sections = buildList {
            if (config.includeSalesPurchaseSummary) {
                add(
                    FinancialStatementSection(
                        id = "mod_sales_purchase",
                        titleBn = "বিক্রয় ও ক্রয় সারসংক্ষেপ",
                        titleEn = "Sales & Procurement Overview",
                        columns = kvColumns,
                        rows = listOf(
                            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("মোট বিক্রয়", "Total Sales Revenue", lang), isBold = true), UdreTableCellData(fmtMoney(summary.totalSalesMinor), textColorArgb = sem.positiveGreen.foreground, isBold = true))),
                            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("মোট ক্রয় ও আমদানি", "Total Purchases & Import", lang)), UdreTableCellData(fmtMoney(summary.totalPurchaseMinor), textColorArgb = tokens.theme.primary))),
                            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("গ্রাহক থেকে আদায়", "Collections Received", lang)), UdreTableCellData(fmtMoney(summary.totalReceivedMinor), textColorArgb = sem.positiveGreen.foreground))),
                            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("সরবরাহকারীকে পরিশোধ", "Supplier Payments Disbursed", lang)), UdreTableCellData(fmtMoney(summary.totalPaidMinor)))),
                            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("বিক্রয় ফেরত", "Total Sales Returns", lang)), UdreTableCellData(fmtMoney(summary.totalSalesReturnMinor), textColorArgb = sem.warningAmber.foreground)))
                        )
                    )
                )
            }

            if (config.includeExpensesAndProfit) {
                val plRows = buildList {
                    add(UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("মোট পরিচালন ব্যয়", "Total Operating Expenses", lang)), UdreTableCellData(fmtMoney(summary.totalExpensesMinor), textColorArgb = sem.dangerRed.foreground))))
                    add(UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("সমাপনী নগদ ও পিরিয়ড ব্যালেন্স", "Closing Cash & Period Balance", lang), isBold = true), UdreTableCellData(fmtMoney(summary.closingBalanceMinor), isBold = true))))
                    if (canViewProfit) {
                        add(UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("মোট লাভ (Gross Profit)", "Gross Profit", lang)), UdreTableCellData(fmtMoney(summary.grossProfitMinor), textColorArgb = sem.positiveGreen.foreground))))
                        add(UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("নিট মুনাফা (Net Profit)", "Net Profit", lang), isBold = true), UdreTableCellData(fmtMoney(summary.netProfitMinor), textColorArgb = if (summary.netProfitMinor >= 0L) sem.positiveGreen.foreground else sem.dangerRed.foreground, isBold = true)), isTotalRow = true))
                    } else {
                        add(UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("মুনাফা (শুধুমাত্র অ্যাডমিন)", "Profit (Owner/Admin Restricted)", lang)), UdreTableCellData("Hidden"))))
                    }
                }
                add(
                    FinancialStatementSection(
                        id = "mod_expenses_profit",
                        titleBn = "ব্যয়, নগদ ও মুনাফার হিসাব",
                        titleEn = "Expenses, Cash Position & Profitability",
                        columns = kvColumns,
                        rows = plRows
                    )
                )
            }

            if (config.includeCustomerDues) {
                val custCols = listOf(
                    UdreColumnSpec("sl", "#", UdreHorizontalAlignment.CENTER, false, 24f, maxWidthPt = 32f, weight = 0.25f, canWrap = false),
                    UdreColumnSpec("name", UdreLocalizer.text("গ্রাহক ও কোড", "Customer & Code", lang), UdreHorizontalAlignment.START, false, 190f, weight = 2.4f),
                    UdreColumnSpec("phone", UdreLocalizer.text("মোবাইল", "Phone", lang), UdreHorizontalAlignment.START, false, 95f, weight = 1.0f, canWrap = false),
                    UdreColumnSpec("due", UdreLocalizer.text("বকেয়া (BDT)", "Outstanding Due", lang), UdreHorizontalAlignment.END, true, 95f, weight = 1.0f, canWrap = false)
                )
                val rows = if (canonicalCustomerDues.isEmpty()) {
                    listOf(UdreTableRowData(listOf(UdreTableCellData("—"), UdreTableCellData(UdreLocalizer.text("কোনো বকেয়াধারী গ্রাহক নেই", "No customers with outstanding balance", lang)), UdreTableCellData("—"), UdreTableCellData(fmtMoney(0L), textColorArgb = sem.positiveGreen.foreground))))
                } else {
                    canonicalCustomerDues.mapIndexed { idx, c ->
                        UdreTableRowData(listOf(UdreTableCellData("${idx + 1}"), UdreTableCellData(c.name, c.customerCode, isBold = idx == 0), UdreTableCellData(c.phone.ifBlank { "—" }), UdreTableCellData(fmtMoney(c.outstandingBalanceMinor), textColorArgb = sem.dangerRed.foreground, isBold = idx == 0)))
                    } + UdreTableRowData(listOf(UdreTableCellData(""), UdreTableCellData(UdreLocalizer.text("মোট গ্রাহক পাওনা", "Total Customer Receivables", lang), isBold = true), UdreTableCellData("${canonicalCustomerDues.size}"), UdreTableCellData(fmtMoney(totalCanonicalCustomerDue), isBold = true)), isTotalRow = true)
                }
                add(
                    FinancialStatementSection(
                        id = "mod_customer_dues",
                        titleBn = "গ্রাহক বকেয়া তালিকা",
                        titleEn = "Customer Receivables (Centralized Balance)",
                        columns = custCols,
                        rows = rows
                    )
                )
            }

            if (config.includeSupplierDues) {
                val supCols = listOf(
                    UdreColumnSpec("sl", "#", UdreHorizontalAlignment.CENTER, false, 24f, maxWidthPt = 32f, weight = 0.25f, canWrap = false),
                    UdreColumnSpec("name", UdreLocalizer.text("সরবরাহকারী ও কোড", "Supplier & Code", lang), UdreHorizontalAlignment.START, false, 190f, weight = 2.4f),
                    UdreColumnSpec("phone", UdreLocalizer.text("মোবাইল", "Phone", lang), UdreHorizontalAlignment.START, false, 95f, weight = 1.0f, canWrap = false),
                    UdreColumnSpec("due", UdreLocalizer.text("দেনা (BDT)", "Payable Balance", lang), UdreHorizontalAlignment.END, true, 95f, weight = 1.0f, canWrap = false)
                )
                val rows = if (canonicalSupplierDues.isEmpty()) {
                    listOf(UdreTableRowData(listOf(UdreTableCellData("—"), UdreTableCellData(UdreLocalizer.text("কোনো সরবরাহকারী দেনা নেই", "No pending supplier payables", lang)), UdreTableCellData("—"), UdreTableCellData(fmtMoney(0L), textColorArgb = sem.positiveGreen.foreground))))
                } else {
                    canonicalSupplierDues.mapIndexed { idx, s ->
                        UdreTableRowData(listOf(UdreTableCellData("${idx + 1}"), UdreTableCellData(s.companyName, s.supplierCode), UdreTableCellData(s.phone.ifBlank { "—" }), UdreTableCellData(fmtMoney(s.outstandingPayableMinor), textColorArgb = sem.warningAmber.foreground)))
                    } + UdreTableRowData(listOf(UdreTableCellData(""), UdreTableCellData(UdreLocalizer.text("মোট সরবরাহকারী দেনা", "Total Supplier Payables", lang), isBold = true), UdreTableCellData("${canonicalSupplierDues.size}"), UdreTableCellData(fmtMoney(totalCanonicalSupplierDue), isBold = true)), isTotalRow = true)
                }
                add(
                    FinancialStatementSection(
                        id = "mod_supplier_dues",
                        titleBn = "সরবরাহকারী দেনা তালিকা",
                        titleEn = "Supplier Payables",
                        columns = supCols,
                        rows = rows
                    )
                )
            }

            if (config.includeInventorySummary) {
                val invCols = listOf(
                    UdreColumnSpec("sl", "#", UdreHorizontalAlignment.CENTER, false, 24f, maxWidthPt = 32f, weight = 0.25f, canWrap = false),
                    UdreColumnSpec("prod", UdreLocalizer.text("পণ্য / SKU", "Product / SKU", lang), UdreHorizontalAlignment.START, false, 190f, weight = 2.4f),
                    UdreColumnSpec("alert", UdreLocalizer.text("সতর্কতা স্তর", "Min Alert", lang), UdreHorizontalAlignment.END, true, 75f, weight = 0.8f, canWrap = false),
                    UdreColumnSpec("price", UdreLocalizer.text("বিক্রয় দর", "Selling Price", lang), UdreHorizontalAlignment.END, true, 95f, weight = 1.0f, canWrap = false)
                )
                // Full active catalog — eliminates legacy silent `.take(15)` drop!
                val prodRows = activeProducts.mapIndexed { idx, p ->
                    UdreTableRowData(listOf(UdreTableCellData("${idx + 1}"), UdreTableCellData(p.nameEn, p.baseSku), UdreTableCellData("${p.minStockAlert} ${p.unit}"), UdreTableCellData(fmtMoney(p.sellingPriceMinor))))
                }
                if (prodRows.isNotEmpty()) {
                    add(
                        FinancialStatementSection(
                            id = "mod_inventory_catalog",
                            titleBn = "সক্রিয় পণ্য ও ইনভেন্টরি তালিকা (${activeProducts.size}টি)",
                            titleEn = "Inventory & Active Catalog (${activeProducts.size} Items)",
                            columns = invCols,
                            rows = prodRows
                        )
                    )
                }
            }

            if (config.includeTransactionsTable && transactions.isNotEmpty()) {
                val txCols = listOf(
                    UdreColumnSpec("date", UdreLocalizer.text("তারিখ", "Date", lang), UdreHorizontalAlignment.START, false, 52f, maxWidthPt = 68f, weight = 0.65f, canWrap = false),
                    UdreColumnSpec("ref", UdreLocalizer.text("রেফারেন্স", "Ref #", lang), UdreHorizontalAlignment.START, false, 64f, maxWidthPt = 86f, weight = 0.85f),
                    UdreColumnSpec("desc", UdreLocalizer.text("পার্টি / বিবরণ", "Party / Particulars", lang), UdreHorizontalAlignment.START, false, 130f, weight = 2.4f),
                    UdreColumnSpec("in", UdreLocalizer.text("ইনফ্লো", "Inflow", lang), UdreHorizontalAlignment.END, true, 64f, maxWidthPt = 88f, weight = 0.85f, canWrap = false),
                    UdreColumnSpec("out", UdreLocalizer.text("আউটফ্লো", "Outflow", lang), UdreHorizontalAlignment.END, true, 64f, maxWidthPt = 88f, weight = 0.85f, canWrap = false),
                    UdreColumnSpec("bal", UdreLocalizer.text("ব্যালেন্স", "Balance", lang), UdreHorizontalAlignment.END, true, 68f, maxWidthPt = 92f, weight = 0.9f, canWrap = false)
                )
                val txRows = transactions.map { item ->
                    val upperStatus = item.status.uppercase()
                    val isCancelled = upperStatus.contains("CANCEL") || upperStatus.contains("VOID") || upperStatus.contains("REVERS")
                    UdreTableRowData(
                        cells = listOf(
                            UdreTableCellData(UdreFormatters.formatDate(item.date, lang)),
                            UdreTableCellData(item.referenceNumber, item.status),
                            UdreTableCellData("${item.primaryEntityName} — ${item.particulars}", item.category.titleEn),
                            UdreTableCellData(if (item.isInflow) fmtMoney(item.amountMinor) else "", textColorArgb = sem.positiveGreen.foreground),
                            UdreTableCellData(if (!item.isInflow) fmtMoney(item.amountMinor) else "", textColorArgb = sem.dangerRed.foreground),
                            UdreTableCellData(item.runningBalanceMinor?.let(fmtMoney) ?: "—", isBold = true)
                        ),
                        isCancelledOrReversed = isCancelled
                    )
                }
                add(
                    FinancialStatementSection(
                        id = "mod_transactions",
                        titleBn = "বিস্তারিত লেনদেন নিবন্ধন (${transactions.size}টি)",
                        titleEn = "Transaction Register (${transactions.size} Items)",
                        columns = txCols,
                        rows = txRows
                    )
                )
            }
        }

        val input = FinancialReportInput(
            titleBn = resolvedTitle,
            titleEn = resolvedTitle,
            documentNumber = "MOD-${sections.size}",
            subtitle = "ADVANCE Business Control Center",
            startDateMs = effectiveStart,
            endDateMs = effectiveEnd,
            filterTags = listOf("BDT", "Centralized Balances"),
            kpiCards = kpiCards,
            sections = sections,
            bottomResultCard = OutstandingBalanceData(
                titleBn = "সর্বমোট সমাপনী ব্যালেন্স",
                titleEn = "Closing Balance",
                amountText = fmtMoney(summary.closingBalanceMinor),
                subtitle = "${UdreLocalizer.text("পাওনা", "AR", lang)}: ${fmtMoney(totalCanonicalCustomerDue)}  •  ${UdreLocalizer.text("দেনা", "AP", lang)}: ${fmtMoney(totalCanonicalSupplierDue)}",
                semanticPair = if (summary.closingBalanceMinor >= 0L) sem.positiveGreen else sem.dangerRed
            ),
            signatureSlots = if (config.includeAuthorizedSignature) {
                listOf(
                    UdreSignatureSlot("প্রস্তুতকারী / অ্যাকাউন্টস", "Prepared By / Accounts"),
                    UdreSignatureSlot("অথরাইজড সিগনেচার ও সিল", "Authorized Signature & Seal", embedAuthorizedSignature = true)
                )
            } else emptyList(),
            generatedAtMs = generatedAtMs,
            footerLeftCaption = "ADVANCE Business Control Center • Strictly Confidential"
        )

        return TemplateFFinancialReport.buildLayoutRequest(
            context = context,
            branding = branding,
            input = input,
            tokens = tokens
        )
    }

    fun renderCustomModularReportToFile(
        context: Context,
        config: CustomReportPdfConfig,
        filterState: ControlCenterFilterState,
        summary: BusinessSummaryDashboardData,
        transactions: List<UnifiedTransactionItem>,
        customers: List<Customer>,
        suppliers: List<Supplier>,
        products: List<Product>,
        businessProfile: BusinessProfile?,
        canViewProfit: Boolean,
        isBangla: Boolean,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        outputFile: File? = null
    ): UdreRenderResult {
        val branding = UdreBrandingResolver.resolve(context, businessProfile, appearance, loadBitmaps = true)
        return try {
            val request = buildCustomModularReportRequest(
                context = context,
                config = config,
                filterState = filterState,
                summary = summary,
                transactions = transactions,
                customers = customers,
                suppliers = suppliers,
                products = products,
                businessProfile = businessProfile,
                canViewProfit = canViewProfit,
                isBangla = isBangla,
                themePreset = themePreset,
                appearance = appearance,
                brandingOverride = branding
            )
            val target = outputFile ?: run {
                val pdfDir = File(context.cacheDir, "reports_pdf").apply { mkdirs() }
                val rawTitle = config.title.trim().ifBlank { "custom_report" }
                val safeName = UdreFormatters.sanitizePdfFileName(
                    "${rawTitle}_${System.currentTimeMillis()}",
                    "custom_report_${System.currentTimeMillis()}"
                )
                File(pdfDir, safeName)
            }
            UdrePdfRenderEngine.renderToFile(context, request, target)
        } finally {
            branding.recycleBitmaps()
        }
    }
}
