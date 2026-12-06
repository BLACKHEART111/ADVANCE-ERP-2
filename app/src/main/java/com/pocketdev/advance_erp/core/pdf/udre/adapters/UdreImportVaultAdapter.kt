package com.pocketdev.advance_erp.core.pdf.udre.adapters

import android.content.Context
import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.pdf.udre.ActivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.UdreBrandingResolver
import com.pocketdev.advance_erp.core.pdf.udre.UdreDesignSystem
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentFamily
import com.pocketdev.advance_erp.core.pdf.udre.UdreFormatters
import com.pocketdev.advance_erp.core.pdf.udre.UdreLocalizer
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import com.pocketdev.advance_erp.core.pdf.udre.UdreResolvedBranding
import com.pocketdev.advance_erp.core.pdf.udre.components.OutstandingBalanceData
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreChartDataPoint
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreChartSpec
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreChartType
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreKpiCardItem
import com.pocketdev.advance_erp.core.pdf.udre.components.UdreSignatureSlot
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreColumnSpec
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreDocumentLayoutRequest
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreHorizontalAlignment
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdrePdfRenderEngine
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreRenderResult
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableCellData
import com.pocketdev.advance_erp.core.pdf.udre.layout.UdreTableRowData
import com.pocketdev.advance_erp.core.pdf.udre.templates.AnalyticsTableSection
import com.pocketdev.advance_erp.core.pdf.udre.templates.BusinessAnalyticsInput
import com.pocketdev.advance_erp.core.pdf.udre.templates.TemplateCBusinessAnalytics
import com.pocketdev.advance_erp.core.security.ImportVaultAccessGuard
import com.pocketdev.advance_erp.core.security.UserRole
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.util.ControlCenterExcelGenerator
import com.pocketdev.advance_erp.core.util.Formatters
import com.pocketdev.advance_erp.core.util.ImportVaultAttachmentFileStore
import com.pocketdev.advance_erp.core.util.VaultExportPackage
import com.pocketdev.advance_erp.domain.model.StockAgingBucket
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Phase 8 UDRE Adapter for `ImportVaultPdfGenerator` (all 5 `VaultExportScope` scopes -> **Template C**):
 * - Enforces `ImportVaultAccessGuard.requireVaultAccess(role)` strictly.
 * - Eliminates ALL legacy `.take(35)` / `.take(20)` / `.take(15)` / `.take(28)` drops across
 *   variants, products, expenses, receivables, and document registers via unlimited two-pass pagination.
 * - Renders real-data-only vector charts (Capital & Profit Comparison + Stock Aging / Top Performer Bars).
 * - Preserves 100% of reconciled Import Vault totals, assumptions, warnings, and profit labels.
 */
object UdreImportVaultAdapter {

    fun buildLayoutRequest(
        context: Context?,
        pkg: VaultExportPackage,
        role: UserRole = UserRole.OWNER_ADMIN,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance,
        brandingOverride: UdreResolvedBranding? = null,
        generatedAtMs: Long = System.currentTimeMillis()
    ): UdreDocumentLayoutRequest {
        ImportVaultAccessGuard.requireVaultAccess(role)
        val tokens = UdreDesignSystem.resolve(
            preset = themePreset,
            appearanceMode = ActivePdfDesignState.currentAppearanceMode,
            appearance = appearance,
            appLanguage = pkg.language,
            family = UdreDocumentFamily.ANALYTICS_C,
            pageProfile = UdrePageProfile.A4_PORTRAIT
        )
        val lang = tokens.effectiveLanguage
        val isBn = pkg.isBangla
        val sem = tokens.theme.semantic
        val branding = brandingOverride ?: UdreBrandingResolver.resolve(
            context,
            pkg.businessProfile,
            appearance,
            loadBitmaps = context != null
        )
        val dateOnlyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fun money(minor: Long): String = Formatters.formatMoney(minor, CurrencyCode.BDT, pkg.language)

        val t = pkg.totals
        val profitPair = if (t.attributedNetProfitMinor >= 0L) sem.positiveGreen else sem.dangerRed

        val kpiCards = listOf(
            UdreKpiCardItem("মোট বিনিয়োগ", "Total Invested", money(t.totalInvestedCapitalMinor), semanticPair = sem.creditBlue),
            UdreKpiCardItem("নিট বিক্রয় আয়", "Net Revenue", money(t.netSalesRevenueMinor), semanticPair = sem.neutralTheme),
            UdreKpiCardItem(t.profitLabel, t.profitLabel, money(t.attributedNetProfitMinor), semanticPair = profitPair),
            UdreKpiCardItem("বাকি স্টক মূলধন", "Locked Stock", money(t.lockedInventoryCapitalMinor), semanticPair = sem.warningAmber)
        )

        // Real-data-only vector charts (zero fabricated points)
        val charts = buildList {
            val capitalPoints = listOf(
                UdreChartDataPoint(UdreLocalizer.text("বিনিয়োগকৃত মূলধন", "Invested Capital", lang), t.totalInvestedCapitalMinor / 100.0, money(t.totalInvestedCapitalMinor), sem.creditBlue.foreground),
                UdreChartDataPoint(UdreLocalizer.text("নিট বিক্রয় আয়", "Net Revenue", lang), t.netSalesRevenueMinor / 100.0, money(t.netSalesRevenueMinor), tokens.theme.primary),
                UdreChartDataPoint(UdreLocalizer.text("অ্যাট্রিবউটেড COGS", "Attributed COGS", lang), t.cogsMinor / 100.0, money(t.cogsMinor), sem.warningAmber.foreground),
                UdreChartDataPoint(UdreLocalizer.text("গ্রস মুনাফা", "Gross Profit", lang), t.grossProfitMinor / 100.0, money(t.grossProfitMinor), sem.positiveGreen.foreground),
                UdreChartDataPoint(t.profitLabel, t.attributedNetProfitMinor / 100.0, money(t.attributedNetProfitMinor), profitPair.foreground),
                UdreChartDataPoint(UdreLocalizer.text("বাকি স্টক মূলধন", "Locked Stock", lang), t.lockedInventoryCapitalMinor / 100.0, money(t.lockedInventoryCapitalMinor), tokens.theme.accent)
            ).filter { it.numericValue != 0.0 }
            if (capitalPoints.size >= 2) {
                add(
                    UdreChartSpec(
                        titleBn = "মূলধন, আয় ও মুনাফা তুলনা (BDT)",
                        titleEn = "Capital, Revenue & Profit Breakdown (BDT)",
                        type = UdreChartType.COMPARISON_PAIR,
                        points = capitalPoints
                    )
                )
            }

            val agingPoints = StockAgingBucket.entries.mapNotNull { bucket ->
                val v = pkg.agingSummary.bucketValuesMinor[bucket] ?: 0L
                if (v <= 0L) null else UdreChartDataPoint(
                    label = if (isBn) bucket.labelBn else bucket.labelEn,
                    numericValue = v / 100.0,
                    formattedValue = money(v)
                )
            }
            if (agingPoints.size >= 2) {
                add(
                    UdreChartSpec(
                        titleBn = "বাকি স্টকের বয়স-ভিত্তিক মূলধন বণ্টন",
                        titleEn = "Locked Stock Capital Aging Distribution",
                        type = UdreChartType.SEGMENTED_DISTRIBUTION,
                        points = agingPoints
                    )
                )
            } else {
                val topItemPoints = if (pkg.variants.isNotEmpty()) {
                    pkg.variants
                        .filter { it.second.netSalesRevenueMinor != 0L }
                        .sortedByDescending { abs(it.second.netSalesRevenueMinor) }
                        .take(6)
                        .map { (prod, v) ->
                            val lbl = if (isBn) "${prod.productNameBn} (${v.variantLabel})" else "${prod.productNameEn} (${v.variantLabel})"
                            UdreChartDataPoint(lbl, v.netSalesRevenueMinor / 100.0, money(v.netSalesRevenueMinor))
                        }
                } else {
                    pkg.products
                        .filter { it.netSalesRevenueMinor != 0L }
                        .sortedByDescending { abs(it.netSalesRevenueMinor) }
                        .take(6)
                        .map { prod ->
                            val lbl = if (isBn) prod.productNameBn else prod.productNameEn
                            UdreChartDataPoint(lbl, prod.netSalesRevenueMinor / 100.0, money(prod.netSalesRevenueMinor))
                        }
                }
                if (topItemPoints.isNotEmpty()) {
                    add(
                        UdreChartSpec(
                            titleBn = "শীর্ষ পণ্য / ভ্যারিয়েন্ট বিক্রয় আয়",
                            titleEn = "Top Products / Variants Revenue",
                            type = UdreChartType.HORIZONTAL_BAR,
                            points = topItemPoints
                        )
                    )
                }
            }
        }

        val tableSections = mutableListOf<AnalyticsTableSection>()

        // Section 1: Scope, Filters, As-Of, Currency, Cost Finalization
        val metaRows = mutableListOf(
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("রিপোর্ট শিরোনাম", "Report Title", lang)), UdreTableCellData(if (isBn) pkg.titleBn else pkg.titleEn, isBold = true))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("স্কোপ ও রেফারেন্স", "Scope & Ref", lang)), UdreTableCellData("${pkg.scope.name} · ${pkg.scopeReference}"))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("অ্যাস-অফ তারিখ ও মুদ্রা", "As-Of Date & Currency", lang)), UdreTableCellData("${dateOnlyFmt.format(Date(pkg.asOfMillis))} · ${pkg.currencyCode}"))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("সক্রিয় ফিল্টার", "Applied Filters", lang)), UdreTableCellData(pkg.filterSummary))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("খরচ চূড়ান্তকরণ", "Cost Finalization", lang)), UdreTableCellData(t.costFinalizationStatusLabel, isBold = true)))
        )
        tableSections += AnalyticsTableSection(
            id = "vault_scope_meta",
            titleBn = "স্কোপ, ফিল্টার ও হিসাবের ভিত্তি",
            titleEn = "Scope, Filters & Accounting Basis",
            columns = listOf(
                UdreColumnSpec("attr", UdreLocalizer.text("বিবরণ", "Attribute", lang), UdreHorizontalAlignment.START, false, 115f, weight = 1.2f),
                UdreColumnSpec("val", UdreLocalizer.text("মান / নীতিমালা", "Value / Policy", lang), UdreHorizontalAlignment.START, false, 260f, weight = 2.8f)
            ),
            rows = metaRows
        )

        // Section 2: Financial, Capital & Aging Reconciliation (1:1 parity)
        val finRows = mutableListOf(
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("মোট বিনিয়োগকৃত মূলধন", "Total Invested Capital", lang)), UdreTableCellData(money(t.totalInvestedCapitalMinor)))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("বাকি স্টকে আটকা মূলধন", "Locked Stock Capital", lang)), UdreTableCellData(money(t.lockedInventoryCapitalMinor)))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("অ্যাট্রিবউটেড নিট আয়", "Attributed Net Revenue", lang)), UdreTableCellData(money(t.netSalesRevenueMinor)))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("অ্যাট্রিবউটেড COGS", "Attributed COGS", lang)), UdreTableCellData(money(t.cogsMinor)))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("গ্রস মুনাফা", "Attributed Gross Profit", lang), isBold = true), UdreTableCellData(money(t.grossProfitMinor), isBold = true)), isSubtotalRow = true),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("সরাসরি অপারেটিং খরচ", "Direct Attributed Expenses", lang)), UdreTableCellData(money(t.directAttributedExpensesMinor)))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("বন্টিত শেয়ার্ড ওভারহেড", "Allocated Shared Overhead", lang)), UdreTableCellData(money(t.allocatedSharedOverheadMinor)))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("ইনভেন্টরি ক্ষতি / ঘাটতি", "Inventory Losses / Damage", lang)), UdreTableCellData(money(t.inventoryLossesMinor)))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("অ্যাট্রিবউটেড ক্যাশ কালেকশন", "Attributable Cash Collected", lang)), UdreTableCellData(money(t.attributableCashCollectedMinor)))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("বাকি পাওনা (Receivable)", "Attributable Receivable", lang)), UdreTableCellData(money(t.attributableReceivableMinor)))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("অপুনরুদ্ধার মূলধন", "Unrecovered Capital", lang)), UdreTableCellData(money(t.unrecoveredCapitalMinor)))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("অবন্টিত শেয়ার্ড ওভারহেড", "Unallocated Shared Overhead", lang)), UdreTableCellData(money(t.unallocatedSharedOverheadMinor)))),
            UdreTableRowData(listOf(UdreTableCellData(UdreLocalizer.text("সম্ভাব্য অবশিষ্ট গ্রস লাভ", "Expected Remaining Gross Profit", lang)), UdreTableCellData("${money(t.expectedRemainingGrossProfitMinor)} (${t.priceBasisLabel})")))
        )
        StockAgingBucket.entries.forEach { bucket ->
            val q = pkg.agingSummary.bucketQuantities[bucket] ?: 0
            val v = pkg.agingSummary.bucketValuesMinor[bucket] ?: 0L
            finRows += UdreTableRowData(
                listOf(
                    UdreTableCellData(if (isBn) "স্টক এজিং (${bucket.labelBn})" else "Stock Aging (${bucket.labelEn})"),
                    UdreTableCellData("$q qty · ${money(v)}")
                )
            )
        }
        finRows += UdreTableRowData(
            listOf(
                UdreTableCellData(t.profitLabel, isBold = true),
                UdreTableCellData(money(t.attributedNetProfitMinor), isBold = true, textColorArgb = profitPair.foreground)
            ),
            isTotalRow = true
        )
        tableSections += AnalyticsTableSection(
            id = "vault_financial_recon",
            titleBn = "আর্থিক, মূলধন ও এজিং সমন্বয়",
            titleEn = "Financial, Capital & Aging Reconciliation",
            columns = listOf(
                UdreColumnSpec("line", UdreLocalizer.text("হিসাবের খাত", "Financial Line Item", lang), UdreHorizontalAlignment.START, false, 220f, weight = 2.4f),
                UdreColumnSpec("amt", UdreLocalizer.text("টাকা / তথ্য", "Amount / Summary", lang), UdreHorizontalAlignment.END, true, 140f, weight = 1.6f, canWrap = false)
            ),
            rows = finRows
        )

        // Section 3: Products & Variants Breakdown — UNLIMITED (zero .take(35) drop!)
        if (pkg.variants.isNotEmpty() || pkg.products.isNotEmpty()) {
            val itemRows = if (pkg.variants.isNotEmpty()) {
                pkg.variants.map { (prod, v) ->
                    val name = if (isBn) "${prod.productNameBn} (${v.variantLabel})" else "${prod.productNameEn} (${v.variantLabel})"
                    UdreTableRowData(
                        listOf(
                            UdreTableCellData(name),
                            UdreTableCellData("${v.netSoldQty} / ${v.remainingGoodQty}"),
                            UdreTableCellData(money(v.netSalesRevenueMinor)),
                            UdreTableCellData(money(v.cogsMinor)),
                            UdreTableCellData(
                                money(v.attributedNetProfitMinor),
                                isBold = true,
                                textColorArgb = if (v.attributedNetProfitMinor >= 0L) sem.positiveGreen.foreground else sem.dangerRed.foreground
                            )
                        )
                    )
                }
            } else {
                pkg.products.map { prod ->
                    val name = if (isBn) prod.productNameBn else prod.productNameEn
                    UdreTableRowData(
                        listOf(
                            UdreTableCellData(name),
                            UdreTableCellData("${prod.netSoldQty} / ${prod.remainingGoodQty}"),
                            UdreTableCellData(money(prod.netSalesRevenueMinor)),
                            UdreTableCellData(money(prod.cogsMinor)),
                            UdreTableCellData(
                                money(prod.attributedNetProfitMinor),
                                isBold = true,
                                textColorArgb = if (prod.attributedNetProfitMinor >= 0L) sem.positiveGreen.foreground else sem.dangerRed.foreground
                            )
                        )
                    )
                }
            }
            tableSections += AnalyticsTableSection(
                id = "vault_products_variants",
                titleBn = "প্রোডাক্ট ও ভ্যারিয়েন্ট ফলাফল (${itemRows.size})",
                titleEn = "Products & Variants Performance (${itemRows.size})",
                columns = listOf(
                    UdreColumnSpec("item", UdreLocalizer.text("পণ্য / ভ্যারিয়েন্ট", "Product / Variant", lang), UdreHorizontalAlignment.START, false, 145f, weight = 2.0f),
                    UdreColumnSpec("qty", UdreLocalizer.text("বিক্রয়/বাকি", "Sold/Rem", lang), UdreHorizontalAlignment.END, true, 54f, weight = 0.75f, canWrap = false),
                    UdreColumnSpec("rev", UdreLocalizer.text("আয়", "Revenue", lang), UdreHorizontalAlignment.END, true, 76f, weight = 1.05f, canWrap = false),
                    UdreColumnSpec("cogs", UdreLocalizer.text("খরচ", "COGS", lang), UdreHorizontalAlignment.END, true, 76f, weight = 1.05f, canWrap = false),
                    UdreColumnSpec("prof", UdreLocalizer.text("নিট লাভ", "Net Profit", lang), UdreHorizontalAlignment.END, true, 78f, weight = 1.1f, canWrap = false)
                ),
                rows = itemRows
            )
        }

        // Section 4: Expenses, Receivables & Documents Register — UNLIMITED (zero .take(20)/.take(15) drop!)
        val registerRows = mutableListOf<UdreTableRowData>()
        pkg.expenses.forEach { exp ->
            registerRows += UdreTableRowData(
                listOf(
                    UdreTableCellData("EXP · ${exp.expenseType}"),
                    UdreTableCellData("${exp.referenceNumber} · ${exp.description}"),
                    UdreTableCellData(money(exp.amountBdtMinor), isBold = true)
                )
            )
        }
        pkg.receivables.forEach { rec ->
            registerRows += UdreTableRowData(
                listOf(
                    UdreTableCellData("DUE · ${rec.invoiceNumber}"),
                    UdreTableCellData("${rec.customerName} (${rec.ageDays}d)"),
                    UdreTableCellData(money(rec.receivableMinor), isBold = true, textColorArgb = sem.warningAmber.foreground)
                )
            )
        }
        pkg.documentsIndex.forEach { doc ->
            val tag = when {
                doc.isLiveRegeneratedReport -> "LIVE"
                doc.isImmutableSnapshot -> "SNAPSHOT"
                doc.attachmentId != null -> "FILE"
                else -> doc.category.name
            }
            registerRows += UdreTableRowData(
                listOf(
                    UdreTableCellData("DOC · $tag"),
                    UdreTableCellData(if (isBn) doc.titleBn else doc.titleEn),
                    UdreTableCellData(doc.amountMinor?.let { money(it) } ?: doc.referenceNumber)
                )
            )
        }
        if (registerRows.isNotEmpty()) {
            tableSections += AnalyticsTableSection(
                id = "vault_register",
                titleBn = "খরচ, পাওনা ও ডকুমেন্ট তালিকা (${registerRows.size})",
                titleEn = "Expenses, Receivables & Documents Index (${registerRows.size})",
                columns = listOf(
                    UdreColumnSpec("type", UdreLocalizer.text("ধরন", "Type", lang), UdreHorizontalAlignment.START, false, 84f, weight = 1.15f),
                    UdreColumnSpec("desc", UdreLocalizer.text("রেফারেন্স ও বিবরণ", "Reference & Description", lang), UdreHorizontalAlignment.START, false, 195f, weight = 2.6f),
                    UdreColumnSpec("val", UdreLocalizer.text("মান / রেফ", "Value / Ref", lang), UdreHorizontalAlignment.END, true, 92f, weight = 1.25f, canWrap = false)
                ),
                rows = registerRows
            )
        }

        val notes = buildList {
            pkg.assumptions.forEachIndexed { idx, a -> add("${UdreLocalizer.text("অনুমান", "Assumption", lang)} ${idx + 1}: $a") }
            pkg.warnings.forEachIndexed { idx, w -> add("${UdreLocalizer.text("সতর্কতা", "Warning", lang)} ${idx + 1}: $w") }
        }

        val input = BusinessAnalyticsInput(
            titleBn = pkg.titleBn.ifBlank { pkg.titleEn },
            titleEn = pkg.titleEn.ifBlank { pkg.titleBn },
            documentNumber = "VAULT-${pkg.scope.name}",
            subtitle = pkg.scopeReference.takeIf { it.isNotBlank() },
            startDateMs = null,
            endDateMs = null,
            filterTags = listOf(
                "As-Of: ${dateOnlyFmt.format(Date(pkg.asOfMillis))}",
                pkg.scopeReference,
                pkg.currencyCode
            ).filter { it.isNotBlank() },
            kpiCards = kpiCards,
            charts = charts,
            tableSections = tableSections,
            highlightCard = OutstandingBalanceData(
                titleBn = t.profitLabel,
                titleEn = t.profitLabel,
                amountText = money(t.attributedNetProfitMinor),
                subtitle = "Gross: ${money(t.grossProfitMinor)} • Cash: ${money(t.attributableCashCollectedMinor)} • Locked: ${money(t.lockedInventoryCapitalMinor)}",
                semanticPair = profitPair
            ),
            notes = notes,
            signatureSlots = listOf(
                UdreSignatureSlot("প্রস্তুতকারক", "Prepared By"),
                UdreSignatureSlot("হিসাবরক্ষণ / নিরীক্ষা", "Accounts / Audit"),
                UdreSignatureSlot("স্বত্বাধিকারী / অনুমোদন", "Owner / Approved By", embedAuthorizedSignature = true)
            ),
            generatedAtMs = generatedAtMs,
            footerLeftCaption = "ADVANCE ERP • Import Vault Analytics (${pkg.scope.name})"
        )

        return TemplateCBusinessAnalytics.buildLayoutRequest(
            context = context,
            branding = branding,
            input = input,
            tokens = tokens
        )
    }

    fun renderToFile(
        context: Context,
        pkg: VaultExportPackage,
        role: UserRole = UserRole.OWNER_ADMIN,
        themePreset: ThemePreset = ActivePdfDesignState.currentPreset,
        appearance: PdfAppearancePreferences = ActivePdfDesignState.currentAppearance
    ): UdreRenderResult {
        ImportVaultAccessGuard.requireVaultAccess(role)
        val branding = UdreBrandingResolver.resolve(context, pkg.businessProfile, appearance, loadBitmaps = true)
        return try {
            val request = buildLayoutRequest(
                context = context,
                pkg = pkg,
                role = role,
                themePreset = themePreset,
                appearance = appearance,
                brandingOverride = branding
            )
            val slug = ControlCenterExcelGenerator.sanitizeExportFileSlug(
                pkg.scopeReference,
                pkg.scope.name.lowercase(Locale.US)
            )
            val exportDir = ImportVaultAttachmentFileStore.resolveExportCacheDir(context.cacheDir)
            val safeName = UdreFormatters.sanitizePdfFileName(
                "vault_${pkg.scope.name.lowercase(Locale.US)}_${slug}_${System.currentTimeMillis()}",
                "vault_report_${System.currentTimeMillis()}"
            )
            UdrePdfRenderEngine.renderToFile(context, request, File(exportDir, safeName))
        } finally {
            branding.recycleBitmaps()
        }
    }
}
