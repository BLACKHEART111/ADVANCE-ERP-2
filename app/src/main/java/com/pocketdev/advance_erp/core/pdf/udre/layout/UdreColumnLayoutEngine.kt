package com.pocketdev.advance_erp.core.pdf.udre.layout

import com.pocketdev.advance_erp.core.pdf.udre.UdreFontWeight
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import kotlin.math.max
import kotlin.math.min

/**
 * Declarative column specification for dynamic table layout.
 */
data class UdreColumnSpec(
    val id: String,
    val title: String,
    val alignment: UdreHorizontalAlignment = UdreHorizontalAlignment.START,
    val isNumeric: Boolean = false,
    val minWidthPt: Float = 32f,
    val preferredWidthPt: Float? = null,
    val maxWidthPt: Float = Float.MAX_VALUE,
    val weight: Float = 1f,
    val canWrap: Boolean = true
)

/**
 * Resolved column geometry guaranteed to fit strictly inside `usableWidthPt` with zero overlap.
 */
data class UdreResolvedColumn(
    val spec: UdreColumnSpec,
    val xOffsetPt: Float,
    val widthPt: Float,
    val effectiveAlignment: UdreHorizontalAlignment
) {
    val rightOffsetPt: Float get() = xOffsetPt + widthPt
}

/**
 * Content-aware column width distributor preventing column collisions (such as the legacy
 * ControlCenter Outflow/Balance overlap) and enforcing right-aligned numeric columns.
 */
object UdreColumnLayoutEngine {

    private const val SAMPLE_SCAN_CAP = 250

    fun distribute(
        columns: List<UdreColumnSpec>,
        rows: List<UdreTableRowData>,
        usableWidthPt: Float,
        tokens: UdreMasterTokens,
        measurer: UdreTextMeasurer
    ): List<UdreResolvedColumn> {
        if (columns.isEmpty()) return emptyList()
        val safeUsableW = usableWidthPt.coerceAtLeast(columns.size * 16f)
        val cellPadH = tokens.spacing.tableCellPaddingHorizontalPt * 2f

        val headerStyle = UdreTextStyle(
            sizePt = tokens.typography.tableHeaderPt,
            weight = UdreFontWeight.BOLD,
            color = tokens.theme.tableHeaderText,
            tabularNumbers = false
        )
        val cellStyle = UdreTextStyle(
            sizePt = tokens.typography.tableCellPt,
            weight = UdreFontWeight.REGULAR,
            color = tokens.theme.textPrimary,
            tabularNumbers = true
        )
        val boldCellStyle = cellStyle.copy(weight = UdreFontWeight.BOLD)

        // Scan first SAMPLE_SCAN_CAP rows plus longest-string outliers across the full dataset
        val maxContentWidth = FloatArray(columns.size)
        columns.forEachIndexed { colIdx, col ->
            val hdrW = measurer.measureSingleLineWidth(col.title, headerStyle) + cellPadH + 2f
            maxContentWidth[colIdx] = hdrW
        }

        val scanIndices = buildScanIndices(rows, columns.size)
        for (rowIdx in scanIndices) {
            val row = rows[rowIdx]
            val limit = min(row.cells.size, columns.size)
            for (c in 0 until limit) {
                val cell = row.cells[c]
                val style = if (cell.isBold || row.isTotalRow || row.isSubtotalRow) boldCellStyle else cellStyle
                val primaryW = measurer.measureSingleLineWidth(cell.primaryText, style) + cellPadH +
                    if (cell.badgePair != null) 10f else 2f
                if (primaryW > maxContentWidth[c]) {
                    maxContentWidth[c] = primaryW
                }
            }
        }

        // Compute target intrinsic width per column
        val widths = FloatArray(columns.size)
        val mins = FloatArray(columns.size)
        val maxs = FloatArray(columns.size)

        columns.forEachIndexed { i, col ->
            val hardMin = col.minWidthPt.coerceAtLeast(18f)
            val numericFloor = if (col.isNumeric) {
                min(maxContentWidth[i], safeUsableW * 0.24f)
            } else {
                hardMin
            }
            val effectiveMin = max(hardMin, numericFloor)
            val effectiveMax = max(effectiveMin, col.maxWidthPt.coerceAtMost(safeUsableW))
            val intrinsic = col.preferredWidthPt ?: if (col.isNumeric || !col.canWrap) {
                maxContentWidth[i]
            } else {
                min(maxContentWidth[i], safeUsableW * 0.42f)
            }
            mins[i] = effectiveMin
            maxs[i] = effectiveMax
            widths[i] = intrinsic.coerceIn(effectiveMin, effectiveMax)
        }

        val currentTotal = widths.sum()
        if (currentTotal > safeUsableW) {
            shrinkToFit(widths, mins, columns, safeUsableW)
        } else if (currentTotal < safeUsableW) {
            expandToFill(widths, maxs, columns, safeUsableW)
        }

        // Normalize rounding drift on the widest flexible column so total == safeUsableW exactly
        val drift = safeUsableW - widths.sum()
        if (kotlin.math.abs(drift) > 0.001f) {
            val targetIdx = columns.indices
                .filter { !columns[it].isNumeric }
                .maxByOrNull { widths[it] }
                ?: widths.indices.maxByOrNull { widths[it] }
                ?: 0
            widths[targetIdx] = (widths[targetIdx] + drift).coerceAtLeast(12f)
        }

        var cursorX = 0f
        return columns.mapIndexed { idx, col ->
            val w = widths[idx]
            val align = if (col.isNumeric && tokens.tableStyle.rightAlignNumericColumns) {
                UdreHorizontalAlignment.END
            } else {
                col.alignment
            }
            val resolved = UdreResolvedColumn(
                spec = col,
                xOffsetPt = cursorX,
                widthPt = w,
                effectiveAlignment = align
            )
            cursorX += w
            resolved
        }
    }

    private fun shrinkToFit(
        widths: FloatArray,
        mins: FloatArray,
        columns: List<UdreColumnSpec>,
        targetTotal: Float
    ) {
        var excess = widths.sum() - targetTotal
        if (excess <= 0f) return

        // First shrink wrappable non-numeric columns down toward their minWidth
        val wrappableSlack = columns.indices.sumOf { i ->
            if (!columns[i].isNumeric && columns[i].canWrap) (widths[i] - mins[i]).coerceAtLeast(0f).toDouble() else 0.0
        }.toFloat()

        if (wrappableSlack > 0.01f) {
            val take = min(excess, wrappableSlack)
            for (i in columns.indices) {
                if (!columns[i].isNumeric && columns[i].canWrap) {
                    val slack = (widths[i] - mins[i]).coerceAtLeast(0f)
                    widths[i] -= take * (slack / wrappableSlack)
                }
            }
            excess = widths.sum() - targetTotal
        }

        // Second shrink any remaining columns down to hard floor
        if (excess > 0.01f) {
            val allSlack = columns.indices.sumOf { i ->
                (widths[i] - columns[i].minWidthPt.coerceAtLeast(16f)).coerceAtLeast(0f).toDouble()
            }.toFloat()
            if (allSlack > 0.01f) {
                val take = min(excess, allSlack)
                for (i in columns.indices) {
                    val slack = (widths[i] - columns[i].minWidthPt.coerceAtLeast(16f)).coerceAtLeast(0f)
                    widths[i] -= take * (slack / allSlack)
                }
                excess = widths.sum() - targetTotal
            }
        }

        // Last resort proportional scale if caller defined more minWidths than usableWidthPt
        if (excess > 0.01f) {
            val sumNow = widths.sum().coerceAtLeast(1f)
            val ratio = targetTotal / sumNow
            for (i in widths.indices) {
                widths[i] = (widths[i] * ratio).coerceAtLeast(12f)
            }
        }
    }

    private fun expandToFill(
        widths: FloatArray,
        maxs: FloatArray,
        columns: List<UdreColumnSpec>,
        targetTotal: Float
    ) {
        var remaining = targetTotal - widths.sum()
        if (remaining <= 0.01f) return

        // Prefer expanding wrappable text columns first according to weight
        val flexIndices = columns.indices.filter { !columns[it].isNumeric && columns[it].canWrap && widths[it] < maxs[it] }
        remaining = distributeSurplus(widths, maxs, columns, flexIndices, remaining)

        if (remaining > 0.01f) {
            val anyIndices = columns.indices.filter { widths[it] < maxs[it] }
            distributeSurplus(widths, maxs, columns, anyIndices, remaining)
        }
    }

    private fun distributeSurplus(
        widths: FloatArray,
        maxs: FloatArray,
        columns: List<UdreColumnSpec>,
        indices: List<Int>,
        surplus: Float
    ): Float {
        if (indices.isEmpty() || surplus <= 0.01f) return surplus
        var left = surplus
        var active = indices
        repeat(4) {
            if (left <= 0.01f || active.isEmpty()) return@repeat
            val totalWeight = active.sumOf { columns[it].weight.coerceAtLeast(0.1f).toDouble() }.toFloat()
            if (totalWeight <= 0f) return@repeat
            var spent = 0f
            val nextActive = ArrayList<Int>(active.size)
            for (i in active) {
                val share = left * (columns[i].weight.coerceAtLeast(0.1f) / totalWeight)
                val room = (maxs[i] - widths[i]).coerceAtLeast(0f)
                val add = min(share, room)
                widths[i] += add
                spent += add
                if (maxs[i] - widths[i] > 0.05f) {
                    nextActive += i
                }
            }
            left -= spent
            active = nextActive
            if (spent <= 0.01f) return@repeat
        }
        return left
    }

    private fun buildScanIndices(rows: List<UdreTableRowData>, colCount: Int): List<Int> {
        if (rows.size <= SAMPLE_SCAN_CAP) return rows.indices.toList()
        val selected = LinkedHashSet<Int>(SAMPLE_SCAN_CAP + colCount * 2)
        for (i in 0 until SAMPLE_SCAN_CAP) selected += i
        // Always include the longest cell in every column across the entire dataset (e.g., row #999 totals)
        val maxLenIdx = IntArray(colCount) { -1 }
        val maxLenVal = IntArray(colCount) { -1 }
        rows.forEachIndexed { rIdx, row ->
            val limit = min(row.cells.size, colCount)
            for (c in 0 until limit) {
                val len = row.cells[c].primaryText.length
                if (len > maxLenVal[c]) {
                    maxLenVal[c] = len
                    maxLenIdx[c] = rIdx
                }
            }
        }
        maxLenIdx.forEach { if (it >= 0) selected += it }
        selected += rows.lastIndex
        return selected.toList()
    }
}
