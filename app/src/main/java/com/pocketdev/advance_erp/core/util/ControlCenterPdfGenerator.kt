package com.pocketdev.advance_erp.core.util

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.pocketdev.advance_erp.R
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.pdf.udre.adapters.UdreControlCenterAdapter
import com.pocketdev.advance_erp.core.theme.ActiveDocumentTheme
import com.pocketdev.advance_erp.core.theme.DocumentThemeColors
import com.pocketdev.advance_erp.core.theme.DocumentThemePalette
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.data.entity.Customer
import com.pocketdev.advance_erp.data.entity.Product
import com.pocketdev.advance_erp.data.entity.Supplier
import com.pocketdev.advance_erp.domain.model.BusinessSummaryDashboardData
import com.pocketdev.advance_erp.domain.model.ControlCenterFilterState
import com.pocketdev.advance_erp.domain.model.UnifiedTransactionItem
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CustomReportPdfConfig(
    val title: String = "",
    val includeExecutiveKpis: Boolean = true,
    val includeSalesPurchaseSummary: Boolean = true,
    val includeCustomerDues: Boolean = true,
    val includeSupplierDues: Boolean = true,
    val includeExpensesAndProfit: Boolean = true,
    val includeInventorySummary: Boolean = true,
    val includeTransactionsTable: Boolean = true,
    val includeAuthorizedSignature: Boolean = true
)

object ControlCenterPdfGenerator {

    private const val PAGE_WIDTH = 595 // A4 standard width in points
    private const val PAGE_HEIGHT = 842 // A4 standard height in points
    private const val MARGIN = 32f

    fun generateReportPdf(
        context: Context,
        title: String,
        filterState: ControlCenterFilterState,
        summary: BusinessSummaryDashboardData,
        transactions: List<UnifiedTransactionItem>,
        businessProfile: BusinessProfile?,
        canViewProfit: Boolean,
        isBangla: Boolean = false,
        themePreset: ThemePreset = ActiveDocumentTheme.currentPreset
    ): File = runCatching {
        UdreControlCenterAdapter.renderMasterReportToFile(
            context = context,
            title = title,
            filterState = filterState,
            summary = summary,
            transactions = transactions,
            businessProfile = businessProfile,
            canViewProfit = canViewProfit,
            isBangla = isBangla,
            themePreset = themePreset
        ).file
    }.getOrElse {
        generateLegacyReportPdf(
            context, title, filterState, summary, transactions, businessProfile, canViewProfit, isBangla, themePreset
        )
    }

    private fun generateLegacyReportPdf(
        context: Context,
        title: String,
        filterState: ControlCenterFilterState,
        summary: BusinessSummaryDashboardData,
        transactions: List<UnifiedTransactionItem>,
        businessProfile: BusinessProfile?,
        canViewProfit: Boolean,
        isBangla: Boolean = false,
        themePreset: ThemePreset = ActiveDocumentTheme.currentPreset
    ): File {
        val docTheme = DocumentThemePalette.forPreset(themePreset)
        val pdfDir = File(context.cacheDir, "reports_pdf").apply { if (!exists()) mkdirs() }
        val sanitizedTitle = title.lowercase().replace("[^a-z0-9]".toRegex(), "_").take(30)
        val file = File(pdfDir, "${sanitizedTitle}_${System.currentTimeMillis()}.pdf")

        val document = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)
        val timeFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
        val generatedAt = timeFormat.format(Date())

        val (fromMillis, toMillis) = filterState.dateRangeOption.getBoundsMillis(filterState.customStartDate, filterState.customEndDate)
        val periodText = if (filterState.dateRangeOption.name == "ALL_TIME" || fromMillis == 0L) {
            if (isBangla) "সময়কাল: ব্যবসা শুরুর তারিখ থেকে বর্তমান দিন পর্যন্ত (সকল সময়)" else "Period: All Time (Inception to Present)"
        } else {
            val fromStr = dateFormat.format(Date(fromMillis))
            val toStr = dateFormat.format(Date(kotlin.math.min(toMillis, System.currentTimeMillis())))
            if (isBangla) "সময়কাল: $fromStr হতে $toStr" else "Period: $fromStr - $toStr"
        }

        // Layout constants
        val rowHeight = 22f
        val headerHeight = 110f
        val summaryCardHeight = if (canViewProfit) 70f else 50f
        val tableHeaderY_page1 = headerHeight + summaryCardHeight + 20f

        val rowsPerPageSubsequent = ((PAGE_HEIGHT - 90f - 40f) / rowHeight).toInt()
        val rowsPage1 = ((PAGE_HEIGHT - tableHeaderY_page1 - 60f) / rowHeight).toInt().coerceAtLeast(1)

        val totalTransactions = transactions.size
        val subsequentRows = (totalTransactions - rowsPage1).coerceAtLeast(0)
        val totalPages = 1 + if (subsequentRows > 0) Math.ceil(subsequentRows.toDouble() / rowsPerPageSubsequent).toInt() else 0

        var currentItemIdx = 0

        for (pageIndex in 1..totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            var currentY = 0f

            if (pageIndex == 1) {
                // Header Banner
                drawHeaderBanner(context, canvas, paint, businessProfile, title, periodText, docTheme)
                currentY = headerHeight + 10f

                // Summary KPI Box
                drawSummaryCards(canvas, paint, summary, canViewProfit, currentY, isBangla, docTheme)
                currentY += summaryCardHeight + 10f

                // Table Header
                drawTableHeader(canvas, paint, currentY, isBangla, docTheme)
                currentY += 20f

                // Draw rows for Page 1
                val itemsToDraw = minOf(rowsPage1, totalTransactions - currentItemIdx)
                for (i in 0 until itemsToDraw) {
                    val item = transactions[currentItemIdx]
                    drawTransactionRow(canvas, paint, item, currentY, currentItemIdx % 2 == 1, dateFormat, docTheme)
                    currentY += rowHeight
                    currentItemIdx++
                }
            } else {
                // Subsequent page mini header
                drawSubsequentHeader(canvas, paint, title, periodText, pageIndex, totalPages, docTheme)
                currentY = 50f

                // Table Header
                drawTableHeader(canvas, paint, currentY, isBangla, docTheme)
                currentY += 20f

                // Draw rows
                val itemsToDraw = minOf(rowsPerPageSubsequent, totalTransactions - currentItemIdx)
                for (i in 0 until itemsToDraw) {
                    val item = transactions[currentItemIdx]
                    drawTransactionRow(canvas, paint, item, currentY, currentItemIdx % 2 == 1, dateFormat, docTheme)
                    currentY += rowHeight
                    currentItemIdx++
                }
            }

            // If last page, draw totals footer
            if (pageIndex == totalPages) {
                drawTotalsFooter(canvas, paint, summary, currentY + 10f, isBangla, docTheme)
            }

            // Page Footer
            drawPageFooter(canvas, paint, generatedAt, pageIndex, totalPages, docTheme)

            document.finishPage(page)
        }

        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()
        return file
    }

    private fun drawHeaderBanner(
        context: Context,
        canvas: Canvas,
        paint: Paint,
        businessProfile: BusinessProfile?,
        reportTitle: String,
        periodText: String,
        docTheme: DocumentThemeColors
    ) {
        // Dark Theme Header Background
        paint.color = docTheme.brandDeep
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 95f, paint)

        // Accent strip
        paint.color = docTheme.brandPrimary
        canvas.drawRect(0f, 95f, PAGE_WIDTH * 0.5f, 98f, paint)
        paint.color = docTheme.accentPrimary
        canvas.drawRect(PAGE_WIDTH * 0.5f, 95f, PAGE_WIDTH.toFloat(), 98f, paint)

        // Company Logo
        try {
            val logo = CompanyBrandingHelper.loadCompanyLogoBitmap(context, businessProfile)
            if (logo != null) {
                try {
                    if (logo.height > 0 && logo.width > 0) {
                        val h = 24f
                        val w = h * (logo.width.toFloat() / logo.height.toFloat())
                        canvas.drawBitmap(logo, null, RectF(MARGIN, 16f, (MARGIN + w).coerceAtMost(240f), 16f + h), paint)
                    }
                } finally {
                    logo.recycle()
                }
            }
        } catch (_: Exception) {}

        // Company Name & Info
        paint.color = docTheme.textOnBrand
        paint.textSize = 12f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val compName = businessProfile?.companyName ?: "ADVANCE ERP ENTERPRISE"
        canvas.drawText(compName, MARGIN, 54f, paint)

        paint.color = Color.argb(230, 255, 255, 255)
        paint.textSize = 7.5f
        paint.typeface = Typeface.DEFAULT
        val address = businessProfile?.address ?: "Motijheel C/A, Dhaka-1000, Bangladesh"
        val phone = businessProfile?.phone ?: "+880 1700-000000"
        val bin = businessProfile?.taxNumber ?: "BIN: 001928374-0101"
        canvas.drawText("$address  |  Phone: $phone  |  $bin", MARGIN, 68f, paint)

        // Report Title on Right
        paint.color = docTheme.textOnBrand
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val titleWidth = paint.measureText(reportTitle)
        canvas.drawText(reportTitle, PAGE_WIDTH - MARGIN - titleWidth, 36f, paint)

        paint.color = docTheme.accentBright
        paint.textSize = 8f
        paint.typeface = Typeface.DEFAULT
        val periodWidth = paint.measureText(periodText)
        canvas.drawText(periodText, PAGE_WIDTH - MARGIN - periodWidth, 54f, paint)

        paint.color = Color.argb(210, 255, 255, 255)
        val sysBadge = "ADVANCE BUSINESS CONTROL CENTER"
        val sysWidth = paint.measureText(sysBadge)
        canvas.drawText(sysBadge, PAGE_WIDTH - MARGIN - sysWidth, 68f, paint)
    }

    private fun drawSubsequentHeader(
        canvas: Canvas,
        paint: Paint,
        title: String,
        periodText: String,
        currentPage: Int,
        totalPages: Int,
        docTheme: DocumentThemeColors
    ) {
        paint.color = docTheme.sectionBoxAltBg
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 35f, paint)

        paint.color = docTheme.brandDeep
        paint.textSize = 9f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(title, MARGIN, 22f, paint)

        paint.color = docTheme.textMuted
        paint.textSize = 8f
        paint.typeface = Typeface.DEFAULT
        val txt = "$periodText  |  Page $currentPage of $totalPages"
        val tw = paint.measureText(txt)
        canvas.drawText(txt, PAGE_WIDTH - MARGIN - tw, 22f, paint)

        paint.color = docTheme.sectionBoxBorder
        paint.strokeWidth = 1f
        canvas.drawLine(MARGIN, 35f, PAGE_WIDTH - MARGIN, 35f, paint)
    }

    private fun drawSummaryCards(
        canvas: Canvas,
        paint: Paint,
        summary: BusinessSummaryDashboardData,
        canViewProfit: Boolean,
        startY: Float,
        isBangla: Boolean,
        docTheme: DocumentThemeColors
    ) {
        val boxWidth = (PAGE_WIDTH - (MARGIN * 2) - 15f) / 4f
        val boxHeight = 26f

        fun drawMetric(label: String, amountMinor: Long, col: Int, row: Int, valueColor: Int) {
            val left = MARGIN + col * (boxWidth + 5f)
            val top = startY + row * (boxHeight + 5f)
            val right = left + boxWidth
            val bottom = top + boxHeight

            // Background card
            paint.style = Paint.Style.FILL
            paint.color = docTheme.sectionBoxBg
            canvas.drawRoundRect(RectF(left, top, right, bottom), 4f, 4f, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.5f
            paint.color = docTheme.sectionBoxBorder
            canvas.drawRoundRect(RectF(left, top, right, bottom), 4f, 4f, paint)

            paint.style = Paint.Style.FILL
            paint.color = docTheme.textMuted
            paint.textSize = 6.5f
            paint.typeface = Typeface.DEFAULT
            canvas.drawText(label, left + 6f, top + 10f, paint)

            paint.color = valueColor
            paint.textSize = 8f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val amtText = Formatters.formatMinorUnit(amountMinor)
            canvas.drawText(amtText, left + 6f, top + 21f, paint)
        }

        drawMetric(if (isBangla) "মোট বিক্রয়" else "Total Sales", summary.totalSalesMinor, 0, 0, docTheme.textPrimary)
        drawMetric(if (isBangla) "মোট ক্রয়" else "Total Purchase", summary.totalPurchaseMinor, 1, 0, docTheme.brandPrimary)
        drawMetric(if (isBangla) "মোট গ্রহণ" else "Total Received", summary.totalReceivedMinor, 2, 0, Color.parseColor("#16A34A"))
        drawMetric(if (isBangla) "মোট পরিশোধ" else "Total Paid", summary.totalPaidMinor, 3, 0, docTheme.accentPrimary)

        drawMetric(if (isBangla) "মোট ব্যয়" else "Total Expenses", summary.totalExpensesMinor, 0, 1, Color.parseColor("#D97706"))
        drawMetric(if (isBangla) "পাওনা (Receivable)" else "Customer Due", summary.totalOutstandingReceivableMinor, 1, 1, Color.parseColor("#EA580C"))
        drawMetric(if (isBangla) "দেনা (Payable)" else "Supplier Due", summary.totalOutstandingPayableMinor, 2, 1, Color.parseColor("#DC2626"))

        if (canViewProfit) {
            drawMetric(if (isBangla) "নিট মুনাফা" else "Net Profit", summary.netProfitMinor, 3, 1, if (summary.netProfitMinor >= 0) Color.parseColor("#16A34A") else Color.parseColor("#DC2626"))
        } else {
            drawMetric(if (isBangla) "মুনাফা (গোপনীয়)" else "Profit (Admin)", 0L, 3, 1, docTheme.textMuted)
        }
    }

    private fun drawTableHeader(canvas: Canvas, paint: Paint, y: Float, isBangla: Boolean, docTheme: DocumentThemeColors) {
        paint.color = docTheme.tableHeaderStart
        paint.style = Paint.Style.FILL
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 18f, paint)

        paint.color = docTheme.textOnBrand
        paint.textSize = 7f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        val headerY = y + 12f
        canvas.drawText(if (isBangla) "তারিখ" else "Date", MARGIN + 4f, headerY, paint)
        canvas.drawText(if (isBangla) "রেফারেন্স" else "Ref No.", MARGIN + 58f, headerY, paint)
        canvas.drawText(if (isBangla) "বিবরণ / পার্টি" else "Party / Particulars", MARGIN + 130f, headerY, paint)
        canvas.drawText(if (isBangla) "ক্যাটাগরি" else "Category", MARGIN + 270f, headerY, paint)
        canvas.drawText(if (isBangla) "পেমেন্ট" else "Method", MARGIN + 335f, headerY, paint)
        canvas.drawText(if (isBangla) "স্ট্যাটাস" else "Status", MARGIN + 380f, headerY, paint)

        // Numeric right-aligned
        val debitText = if (isBangla) "ইনফ্লো / ডেবিট" else "Inflow / Debit"
        val creditText = if (isBangla) "আউটফ্লো / ক্রেডিট" else "Outflow / Credit"
        val balanceText = if (isBangla) "ব্যালেন্স" else "Balance"

        canvas.drawText(debitText, MARGIN + 425f, headerY, paint)
        canvas.drawText(creditText, MARGIN + 475f, headerY, paint)
        canvas.drawText(balanceText, PAGE_WIDTH - MARGIN - 4f - paint.measureText(balanceText), headerY, paint)
    }

    private fun drawTransactionRow(
        canvas: Canvas,
        paint: Paint,
        item: UnifiedTransactionItem,
        y: Float,
        isZebra: Boolean,
        dateFormat: SimpleDateFormat,
        docTheme: DocumentThemeColors
    ) {
        if (isZebra) {
            paint.color = docTheme.tableRowAltBg
            paint.style = Paint.Style.FILL
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, paint)
        }

        // Bottom border
        paint.color = docTheme.dividerSubtle
        paint.strokeWidth = 0.5f
        paint.style = Paint.Style.STROKE
        canvas.drawLine(MARGIN, y + 20f, PAGE_WIDTH - MARGIN, y + 20f, paint)

        paint.style = Paint.Style.FILL
        paint.textSize = 6.5f
        paint.typeface = Typeface.DEFAULT
        val textY = y + 13f

        // Date
        paint.color = docTheme.textSecondary
        canvas.drawText(dateFormat.format(Date(item.date)), MARGIN + 4f, textY, paint)

        // Ref No
        paint.color = docTheme.textPrimary
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(item.referenceNumber.take(12), MARGIN + 58f, textY, paint)

        // Party / Particulars
        paint.typeface = Typeface.DEFAULT
        paint.color = docTheme.textPrimary
        val partyAndDesc = "${item.primaryEntityName} - ${item.particulars}".take(32)
        canvas.drawText(partyAndDesc, MARGIN + 130f, textY, paint)

        // Category
        paint.color = docTheme.textMuted
        canvas.drawText(item.category.titleEn.take(11), MARGIN + 270f, textY, paint)

        // Method
        canvas.drawText((item.paymentMethod ?: "-").take(8), MARGIN + 335f, textY, paint)

        // Status Badge
        paint.color = item.statusColorHex.toInt()
        canvas.drawText(item.status.take(8), MARGIN + 380f, textY, paint)

        // Debit / Credit Amounts
        val amtStr = Formatters.formatMinorUnit(item.amountMinor)
        if (item.isInflow) {
            paint.color = Color.parseColor("#16A34A")
            canvas.drawText(amtStr, MARGIN + 425f, textY, paint)
        } else {
            paint.color = Color.parseColor("#DC2626")
            canvas.drawText(amtStr, MARGIN + 475f, textY, paint)
        }

        // Running Balance
        val balStr = item.runningBalanceMinor?.let { Formatters.formatMinorUnit(it) } ?: "—"
        paint.color = docTheme.textPrimary
        val balW = paint.measureText(balStr)
        canvas.drawText(balStr, PAGE_WIDTH - MARGIN - 4f - balW, textY, paint)
    }

    private fun drawTotalsFooter(
        canvas: Canvas,
        paint: Paint,
        summary: BusinessSummaryDashboardData,
        y: Float,
        isBangla: Boolean,
        docTheme: DocumentThemeColors
    ) {
        paint.color = docTheme.sectionBoxAltBg
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 26f), 4f, 4f, paint)

        paint.color = docTheme.brandDeep
        paint.textSize = 8f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        val textY = y + 17f
        val summaryLabel = if (isBangla) "সর্বমোট হিসাব ও সমাপনী ব্যালেন্স" else "SUMMARY TOTALS & CLOSING BALANCE"
        canvas.drawText(summaryLabel, MARGIN + 8f, textY, paint)

        val closingText = "${if (isBangla) "সমাপনী: " else "Closing: "} ${Formatters.formatMinorUnit(summary.closingBalanceMinor)}"
        val cw = paint.measureText(closingText)
        canvas.drawText(closingText, PAGE_WIDTH - MARGIN - 8f - cw, textY, paint)
    }

    private fun drawPageFooter(
        canvas: Canvas,
        paint: Paint,
        generatedAt: String,
        page: Int,
        totalPages: Int,
        docTheme: DocumentThemeColors
    ) {
        val y = PAGE_HEIGHT - 20f
        paint.color = docTheme.dividerSubtle
        paint.strokeWidth = 0.5f
        canvas.drawLine(MARGIN, y - 8f, PAGE_WIDTH - MARGIN, y - 8f, paint)

        paint.color = docTheme.textMuted
        paint.textSize = 6.5f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("Generated by ADVANCE ERP Business Control Center on $generatedAt  •  Strictly Confidential", MARGIN, y, paint)

        val pageStr = "Page $page of $totalPages"
        val pw = paint.measureText(pageStr)
        canvas.drawText(pageStr, PAGE_WIDTH - MARGIN - pw, y, paint)
    }

    /**
     * Generates a modular, part-by-part customizable PDF report inside the Reports Center
     * using centralized single-source-of-truth customer/supplier balances and ledger aggregates.
     */
    fun generateCustomModularReportPdf(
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
        isBangla: Boolean = false,
        themePreset: ThemePreset = ActiveDocumentTheme.currentPreset
    ): File = runCatching {
        UdreControlCenterAdapter.renderCustomModularReportToFile(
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
            themePreset = themePreset
        ).file
    }.getOrElse {
        generateLegacyCustomModularReportPdf(
            context, config, filterState, summary, transactions, customers, suppliers, products, businessProfile, canViewProfit, isBangla, themePreset
        )
    }

    private fun generateLegacyCustomModularReportPdf(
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
        isBangla: Boolean = false,
        themePreset: ThemePreset = ActiveDocumentTheme.currentPreset
    ): File {
        val docTheme = DocumentThemePalette.forPreset(themePreset)
        val pdfDir = File(context.cacheDir, "reports_pdf").apply { if (!exists()) mkdirs() }
        val resolvedTitle = config.title.trim().ifBlank {
            if (isBangla) "কাস্টমায়িজড বিজনেস রিপোর্ট" else "Custom Modular Business Report"
        }
        val safeName = resolvedTitle.lowercase().replace("[^a-z0-9]".toRegex(), "_").take(32).ifBlank { "custom_report" }
        val file = File(pdfDir, "${safeName}_${System.currentTimeMillis()}.pdf")

        val document = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)
        val timeFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
        val generatedAt = timeFormat.format(Date())

        val (fromMillis, toMillis) = filterState.dateRangeOption.getBoundsMillis(filterState.customStartDate, filterState.customEndDate)
        val periodText = if (filterState.dateRangeOption.name == "ALL_TIME" || fromMillis == 0L) {
            if (isBangla) "সময়কাল: সকল সময়" else "Period: All Time"
        } else {
            val fromStr = dateFormat.format(Date(fromMillis))
            val toStr = dateFormat.format(Date(minOf(toMillis, System.currentTimeMillis())))
            if (isBangla) "সময়কাল: $fromStr – $toStr" else "Period: $fromStr - $toStr"
        }

        // Canonical due sources matching Customer/Supplier master & ledger everywhere in the app
        val canonicalCustomerDues = customers.filter { it.isActive && it.outstandingBalanceMinor > 0L }
            .sortedByDescending { it.outstandingBalanceMinor }
        val canonicalSupplierDues = suppliers.filter { it.isActive && it.outstandingPayableMinor > 0L }
            .sortedByDescending { it.outstandingPayableMinor }
        val totalCanonicalCustomerDue = canonicalCustomerDues.sumOf { it.outstandingBalanceMinor }
        val totalCanonicalSupplierDue = canonicalSupplierDues.sumOf { it.outstandingPayableMinor }
        val activeProducts = products.filter { it.isActive }

        var pageIndex = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex).create())
        var canvas = page.canvas
        drawHeaderBanner(context, canvas, paint, businessProfile, resolvedTitle, periodText, docTheme)
        var currentY = 112f

        val maxBodyY = PAGE_HEIGHT - 44f
        fun startNextPage() {
            drawPageFooter(canvas, paint, generatedAt, pageIndex, pageIndex, docTheme)
            document.finishPage(page)
            pageIndex++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex).create())
            canvas = page.canvas
            drawSubsequentHeader(canvas, paint, resolvedTitle, periodText, pageIndex, pageIndex, docTheme)
            currentY = 48f
        }

        fun ensureSpace(neededHeight: Float) {
            if (currentY + neededHeight > maxBodyY) {
                startNextPage()
            }
        }

        fun drawSectionTitle(title: String) {
            ensureSpace(28f)
            paint.style = Paint.Style.FILL
            paint.color = docTheme.brandDeep
            canvas.drawRoundRect(RectF(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY + 18f), 4f, 4f, paint)
            paint.color = docTheme.textOnBrand
            paint.textSize = 8.2f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(title, MARGIN + 8f, currentY + 12.5f, paint)
            currentY += 23f
        }

        fun drawKeyValueLine(
            label: String,
            value: String,
            valueColorHex: String? = null,
            valueColor: Int? = null,
            bold: Boolean = false
        ) {
            ensureSpace(16f)
            paint.style = Paint.Style.FILL
            paint.textSize = 8f
            paint.typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
            paint.color = docTheme.textSecondary
            canvas.drawText(label.take(58), MARGIN + 6f, currentY + 10f, paint)
            paint.color = valueColor ?: valueColorHex?.let { Color.parseColor(it) } ?: docTheme.textPrimary
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val vw = paint.measureText(value)
            canvas.drawText(value, PAGE_WIDTH - MARGIN - 6f - vw, currentY + 10f, paint)
            paint.color = docTheme.dividerSubtle
            paint.strokeWidth = 0.5f
            canvas.drawLine(MARGIN, currentY + 14f, PAGE_WIDTH - MARGIN, currentY + 14f, paint)
            currentY += 15f
        }

        // Part 1: Executive KPIs (uses canonical due totals for receivables & payables)
        if (config.includeExecutiveKpis) {
            ensureSpace(if (canViewProfit) 78f else 56f)
            val syncedSummary = summary.copy(
                totalOutstandingReceivableMinor = totalCanonicalCustomerDue,
                totalOutstandingPayableMinor = totalCanonicalSupplierDue
            )
            drawSummaryCards(canvas, paint, syncedSummary, canViewProfit, currentY, isBangla, docTheme)
            currentY += (if (canViewProfit) 70f else 50f) + 10f
        }

        // Part 2: Sales & Purchase / Import Operations Summary
        if (config.includeSalesPurchaseSummary) {
            drawSectionTitle(if (isBangla) "বিক্রয় ও ক্রয় সারসংক্ষেপ (Sales & Procurement)" else "SALES & PROCUREMENT OVERVIEW")
            drawKeyValueLine(if (isBangla) "মোট বিক্রয় (Sales)" else "Total Sales Revenue", "৳ ${Formatters.formatMinorUnit(summary.totalSalesMinor)}", "#16A34A", bold = true)
            drawKeyValueLine(if (isBangla) "মোট ক্রয় ও আমদানি (Purchases & Import)" else "Total Purchases & Import", "৳ ${Formatters.formatMinorUnit(summary.totalPurchaseMinor)}", valueColor = docTheme.brandPrimary)
            drawKeyValueLine(if (isBangla) "গ্রাহক থেকে আদায় (Received)" else "Collections Received from Customers", "৳ ${Formatters.formatMinorUnit(summary.totalReceivedMinor)}", "#16A34A")
            drawKeyValueLine(if (isBangla) "সরবরাহকারীকে পরিশোধ (Paid)" else "Supplier Payments Disbursed", "৳ ${Formatters.formatMinorUnit(summary.totalPaidMinor)}", valueColor = docTheme.accentPrimary)
            drawKeyValueLine(if (isBangla) "বিক্রয় ফেরত (Sales Returns)" else "Total Sales Returns", "৳ ${Formatters.formatMinorUnit(summary.totalSalesReturnMinor)}", "#D97706")
            currentY += 8f
        }

        // Part 3: Expenses & Profit Overview
        if (config.includeExpensesAndProfit) {
            drawSectionTitle(if (isBangla) "ব্যয়, নগদ ও মুনাফার হিসাব (Expenses & P&L)" else "EXPENSES, CASH POSITION & PROFITABILITY")
            drawKeyValueLine(if (isBangla) "মোট পরিচালন ব্যয় (Operating Expenses)" else "Total Operating Expenses", "৳ ${Formatters.formatMinorUnit(summary.totalExpensesMinor)}", "#DC2626")
            drawKeyValueLine(if (isBangla) "সমাপনী নগদ ও ব্যাংক ব্যালেন্স" else "Closing Cash & Period Balance", "৳ ${Formatters.formatMinorUnit(summary.closingBalanceMinor)}", "#0F172A", bold = true)
            if (canViewProfit) {
                drawKeyValueLine(if (isBangla) "মোট লাভ (Gross Profit)" else "Gross Profit", "৳ ${Formatters.formatMinorUnit(summary.grossProfitMinor)}", "#16A34A")
                drawKeyValueLine(if (isBangla) "নিট মুনাফা (Net Profit)" else "Net Profit", "৳ ${Formatters.formatMinorUnit(summary.netProfitMinor)}", if (summary.netProfitMinor >= 0) "#16A34A" else "#DC2626", bold = true)
            } else {
                drawKeyValueLine(if (isBangla) "মুনাফা (শুধুমাত্র অ্যাডমিন)" else "Profit (Owner/Admin Restricted)", "Hidden", "#64748B")
            }
            currentY += 8f
        }

        // Part 4: Canonical Customer Dues (Single Source of Truth)
        if (config.includeCustomerDues) {
            drawSectionTitle(
                if (isBangla) "কাস্টমার বকেয়া তালিকা (একক কেন্দ্রিক জের: ৳ ${Formatters.formatMinorUnit(totalCanonicalCustomerDue)})"
                else "CUSTOMER RECEIVABLES (CENTRALIZED BALANCE: BDT ${Formatters.formatMinorUnit(totalCanonicalCustomerDue)})"
            )
            if (canonicalCustomerDues.isEmpty()) {
                drawKeyValueLine(if (isBangla) "কোনো বকেয়াধারী কাস্টমার নেই" else "No customers with outstanding balance", "৳ 0.00", "#16A34A")
            } else {
                canonicalCustomerDues.forEachIndexed { idx, cust ->
                    val phonePart = cust.phone.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                    drawKeyValueLine(
                        label = "${idx + 1}. ${cust.name} [${cust.customerCode}]$phonePart",
                        value = "৳ ${Formatters.formatMinorUnit(cust.outstandingBalanceMinor)}",
                        valueColorHex = "#DC2626",
                        bold = idx == 0
                    )
                }
            }
            currentY += 8f
        }

        // Part 5: Canonical Supplier Payables
        if (config.includeSupplierDues) {
            drawSectionTitle(
                if (isBangla) "সরবরাহকারী দেনা তালিকা (মোট: ৳ ${Formatters.formatMinorUnit(totalCanonicalSupplierDue)})"
                else "SUPPLIER PAYABLES (TOTAL: BDT ${Formatters.formatMinorUnit(totalCanonicalSupplierDue)})"
            )
            if (canonicalSupplierDues.isEmpty()) {
                drawKeyValueLine(if (isBangla) "কোনো সরবরাহকারী বকেয়া নেই" else "No pending supplier payables", "৳ 0.00", "#16A34A")
            } else {
                canonicalSupplierDues.forEachIndexed { idx, sup ->
                    val phonePart = sup.phone.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                    drawKeyValueLine(
                        label = "${idx + 1}. ${sup.companyName} [${sup.supplierCode}]$phonePart",
                        value = "৳ ${Formatters.formatMinorUnit(sup.outstandingPayableMinor)}",
                        valueColorHex = "#EA580C"
                    )
                }
            }
            currentY += 8f
        }

        // Part 6: Inventory Summary
        if (config.includeInventorySummary) {
            drawSectionTitle(if (isBangla) "পণ্য ও ইনভেন্টরি সারসংক্ষেপ (Inventory Catalog)" else "INVENTORY & CATALOG OVERVIEW")
            drawKeyValueLine(if (isBangla) "মোট সক্রিয় পণ্য সংখ্যা" else "Total Active Products", "${activeProducts.size} items", "#0F172A", bold = true)
            activeProducts.take(15).forEachIndexed { idx, prod ->
                drawKeyValueLine(
                    label = "${idx + 1}. ${prod.nameEn} (${prod.baseSku}) • Min Alert: ${prod.minStockAlert} ${prod.unit}",
                    value = "Sell: ৳ ${Formatters.formatMinorUnit(prod.sellingPriceMinor)}",
                    valueColorHex = "#334155"
                )
            }
            if (activeProducts.size > 15) {
                drawKeyValueLine(if (isBangla) "... আরও ${activeProducts.size - 15}টি পণ্য" else "... and ${activeProducts.size - 15} more active products", "", "#64748B")
            }
            currentY += 8f
        }

        // Part 7: Detailed Transactions Table
        if (config.includeTransactionsTable) {
            drawSectionTitle(if (isBangla) "লেনদেনের বিস্তারিত বিবরণ (${transactions.size}টি)" else "TRANSACTION REGISTER (${transactions.size} ITEMS)")
            ensureSpace(24f)
            drawTableHeader(canvas, paint, currentY, isBangla, docTheme)
            currentY += 20f
            transactions.forEachIndexed { idx, item ->
                if (currentY + 22f > maxBodyY) {
                    startNextPage()
                    drawTableHeader(canvas, paint, currentY, isBangla, docTheme)
                    currentY += 20f
                }
                drawTransactionRow(canvas, paint, item, currentY, idx % 2 == 1, dateFormat, docTheme)
                currentY += 22f
            }
            ensureSpace(34f)
            drawTotalsFooter(canvas, paint, summary, currentY + 6f, isBangla, docTheme)
            currentY += 36f
        }

        // Part 8: Authorized Signature Block (uses finger-drawn signature saved in Settings)
        if (config.includeAuthorizedSignature) {
            ensureSpace(64f)
            val sigLineY = currentY + 40f
            val sigStartX = PAGE_WIDTH - MARGIN - 165f
            val sigEndX = PAGE_WIDTH - MARGIN - 8f
            CompanyBrandingHelper.drawAuthorizedSignature(context, canvas, sigStartX, sigEndX, sigLineY, paint)
            paint.color = docTheme.dividerSubtle
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1f
            canvas.drawLine(MARGIN + 8f, sigLineY, MARGIN + 170f, sigLineY, paint)
            canvas.drawLine(sigStartX, sigLineY, sigEndX, sigLineY, paint)
            paint.style = Paint.Style.FILL
            paint.color = docTheme.textSecondary
            paint.textSize = 7.8f
            paint.typeface = Typeface.DEFAULT
            canvas.drawText(if (isBangla) "প্রস্তুতকারী / অ্যাকাউন্টস" else "Prepared By / Accounts", MARGIN + 8f, sigLineY + 12f, paint)
            val authText = if (isBangla) "অথরাইজড সিগনেচার ও সিল" else "Authorized Signature & Seal"
            canvas.drawText(authText, sigEndX - paint.measureText(authText), sigLineY + 12f, paint)
        }

        drawPageFooter(canvas, paint, generatedAt, pageIndex, pageIndex, docTheme)
        document.finishPage(page)

        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()
        return file
    }
}
