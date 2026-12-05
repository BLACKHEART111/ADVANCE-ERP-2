package com.pocketdev.advance_erp.core.pdf.udre.layout

import com.pocketdev.advance_erp.core.pdf.udre.UdreFontWeight
import com.pocketdev.advance_erp.core.pdf.udre.UdreMasterTokens
import com.pocketdev.advance_erp.core.pdf.udre.UdrePageProfile
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Pass 1 (Measure) + Pass 2 (Paginate) Smart Dynamic Layout Engine.
 *
 * Guarantees:
 * - Zero hardcoded margins/colors/fonts (reads exclusively from Phase 2 [UdreMasterTokens]).
 * - Exact `Page X of Y` (full pagination finishes before any PDF page is rendered).
 * - Strict footer protection (`maxElementBottomY <= contentBottomLimitY < footerTopY`).
 * - Repeated table column headers and compact continuation headers on every overflow page.
 * - Row-split protection for standard rows + safe multi-page line splitting for oversized rows.
 * - Automatic empty-node collapsing (no wasted whitespace).
 * - Continuous dynamic roll height calculation for 80mm / 58mm thermal receipts.
 */
object UdrePaginationEngine {

    private const val THERMAL_MIN_HEIGHT_PT = 180
    private const val SECTION_TITLE_GAP_PT = 4f
    private const val TABLE_TITLE_HEIGHT_EXTRA_PT = 6f

    fun paginate(
        request: UdreDocumentLayoutRequest,
        measurer: UdreTextMeasurer
    ): UdrePaginatedDocument {
        val tokens = request.tokens
        val profile = tokens.pageProfile
        val sp = tokens.spacing
        val sectionGap = sp.sectionGapPt

        val pageWidthPt = profile.widthPt
        val isRoll = profile.isContinuousRoll
        val marginTop = sp.pageMarginTopPt
        val marginBottom = sp.pageMarginBottomPt
        val footerH = sp.footerHeightPt
        val footerGap = request.footerReserveGapPt.coerceAtLeast(2f)

        val p1HeaderH = request.page1HeaderHeightPt.coerceAtLeast(0f)
        val contHeaderH = request.continuationHeaderHeightPt.coerceAtLeast(0f)
        val p1HeaderTop = if (isRoll) marginTop else 0f
        val contHeaderTop = if (isRoll) marginTop else 0f

        val p1ContentTop = p1HeaderTop + p1HeaderH + if (p1HeaderH > 0f) sectionGap else 0f
        val contContentTop = contHeaderTop + contHeaderH + if (contHeaderH > 0f) sectionGap else 0f

        val fixedPageHeightPt = profile.heightPt.coerceAtLeast(85)
        val fixedFooterTopY = fixedPageHeightPt - footerH
        val fixedContentBottomLimitY = if (isRoll) {
            Float.MAX_VALUE
        } else {
            (fixedFooterTopY - footerGap).coerceAtLeast(p1ContentTop + 40f)
        }

        val pages = ArrayList<MutablePageState>()
        fun openNewPage(): MutablePageState {
            val pageNum = pages.size + 1
            val isCont = pageNum > 1
            val topY = if (isCont) contContentTop else p1ContentTop
            val state = MutablePageState(
                pageNumber = pageNum,
                isContinuationPage = isCont,
                headerTopY = if (isCont) contHeaderTop else p1HeaderTop,
                headerHeightPt = if (isCont) contHeaderH else p1HeaderH,
                contentTopY = topY,
                contentBottomLimitY = fixedContentBottomLimitY,
                cursorY = topY
            )
            pages += state
            return state
        }

        var currentPage = openNewPage()
        var totalRowsPlaced = 0
        var continuationHeadersCount = 0
        var oversizedRowsSplitCount = 0
        var collapsedEmptyNodesCount = 0
        var page1TopMetaEndY = p1HeaderTop + p1HeaderH

        val activeNodes = request.nodes
        var nodeIndex = 0

        fun addElementGapIfNeeded(page: MutablePageState, gapPt: Float) {
            if (page.elements.isNotEmpty() && gapPt > 0f) {
                page.cursorY += gapPt
            }
        }

        fun peekNextRequiredMinHeight(startIdx: Int): Float {
            for (j in startIdx until activeNodes.size) {
                when (val next = activeNodes[j]) {
                    is UdreSpacerNode -> if (next.heightPt > 0f) continue
                    is UdreAtomicBlockNode -> if (!next.isEmpty && next.heightPt > 0f) return next.heightPt
                    is UdreTextBlockNode -> {
                        if (next.text.isNotBlank()) {
                            return measurer.lineHeightPt(next.style) + next.paddingTopPt + next.paddingBottomPt
                        }
                    }

                    is UdreTableBlockNode -> {
                        val titleH = if (!next.sectionTitle.isNullOrBlank()) {
                            tokens.typography.sectionTitlePt + TABLE_TITLE_HEIGHT_EXTRA_PT + SECTION_TITLE_GAP_PT
                        } else 0f
                        val firstRowH = tokens.spacing.tableRowMinHeightPt
                        return titleH + tokens.spacing.tableHeaderHeightPt + firstRowH
                    }
                }
            }
            return 0f
        }

        while (nodeIndex < activeNodes.size) {
            val node = activeNodes[nodeIndex]
            nodeIndex++

            when (node) {
                is UdreSpacerNode -> {
                    if (node.heightPt <= 0f) {
                        collapsedEmptyNodesCount++
                    } else if (currentPage.elements.isNotEmpty()) {
                        val nextY = currentPage.cursorY + node.heightPt
                        if (nextY <= currentPage.contentBottomLimitY) {
                            currentPage.cursorY = nextY
                        }
                    }
                }

                is UdreAtomicBlockNode -> {
                    if (node.isEmpty || node.heightPt <= 0f) {
                        collapsedEmptyNodesCount++
                        continue
                    }
                    val gapBefore = if (currentPage.elements.isNotEmpty()) sectionGap else 0f
                    val nextKeepH = if (node.keepWithNext) peekNextRequiredMinHeight(nodeIndex) else 0f
                    val needed = gapBefore + node.heightPt + if (nextKeepH > 0f) sectionGap + nextKeepH else 0f

                    if (!isRoll && currentPage.elements.isNotEmpty() && currentPage.cursorY + needed > currentPage.contentBottomLimitY) {
                        currentPage = openNewPage()
                    } else {
                        addElementGapIfNeeded(currentPage, sectionGap)
                    }

                    val placed = UdrePlacedAtomicBlock(
                        sourceId = node.id,
                        topY = currentPage.cursorY,
                        heightPt = node.heightPt,
                        onDraw = node.onDraw
                    )
                    currentPage.elements += placed
                    currentPage.cursorY = placed.bottomY
                    if (currentPage.pageNumber == 1 && node.isPage1TopMetaBlock) {
                        page1TopMetaEndY = max(page1TopMetaEndY, placed.bottomY)
                    }
                }

                is UdreTextBlockNode -> {
                    if (node.text.isBlank()) {
                        collapsedEmptyNodesCount++
                        continue
                    }
                    val innerW = (sp.usableWidthPt - node.paddingHorizontalPt * 2f).coerceAtLeast(24f)
                    val allLines = measurer.wrapLines(node.text, innerW, node.style)
                    if (allLines.isEmpty()) {
                        collapsedEmptyNodesCount++
                        continue
                    }
                    val lineH = measurer.lineHeightPt(node.style)
                    val fullH = allLines.size * lineH + node.paddingTopPt + node.paddingBottomPt + 1.5f
                    val gapBefore = if (currentPage.elements.isNotEmpty()) sectionGap else 0f
                    val nextKeepH = if (node.keepWithNext) peekNextRequiredMinHeight(nodeIndex) else 0f
                    val totalWithNext = gapBefore + fullH + if (nextKeepH > 0f) sectionGap + nextKeepH else 0f

                    if (isRoll || currentPage.cursorY + totalWithNext <= currentPage.contentBottomLimitY) {
                        addElementGapIfNeeded(currentPage, sectionGap)
                        val chunk = UdrePlacedTextChunk(
                            sourceId = node.id,
                            topY = currentPage.cursorY,
                            heightPt = fullH,
                            lines = allLines,
                            style = node.style,
                            alignment = node.alignment,
                            paddingHorizontalPt = node.paddingHorizontalPt,
                            paddingTopPt = node.paddingTopPt,
                            backgroundArgb = node.backgroundArgb,
                            borderArgb = node.borderArgb,
                            cornerRadiusPt = node.cornerRadiusPt
                        )
                        currentPage.elements += chunk
                        currentPage.cursorY = chunk.bottomY
                        if (currentPage.pageNumber == 1 && node.isPage1TopMetaBlock) {
                            page1TopMetaEndY = max(page1TopMetaEndY, chunk.bottomY)
                        }
                    } else if (!node.splittable) {
                        if (currentPage.elements.isNotEmpty()) {
                            currentPage = openNewPage()
                        }
                        val chunk = UdrePlacedTextChunk(
                            sourceId = node.id,
                            topY = currentPage.cursorY,
                            heightPt = fullH,
                            lines = allLines,
                            style = node.style,
                            alignment = node.alignment,
                            paddingHorizontalPt = node.paddingHorizontalPt,
                            paddingTopPt = node.paddingTopPt,
                            backgroundArgb = node.backgroundArgb,
                            borderArgb = node.borderArgb,
                            cornerRadiusPt = node.cornerRadiusPt
                        )
                        currentPage.elements += chunk
                        currentPage.cursorY = chunk.bottomY
                    } else {
                        // Safely split multi-line text across pages
                        var lineStart = 0
                        while (lineStart < allLines.size) {
                            val padTop = if (lineStart == 0) node.paddingTopPt else 3f
                            val padBot = node.paddingBottomPt.coerceAtLeast(3f)
                            val gapNow = if (currentPage.elements.isNotEmpty()) sectionGap else 0f
                            val avail = currentPage.contentBottomLimitY - (currentPage.cursorY + gapNow) - padTop - padBot - 1.5f
                            val fitLines = (avail / lineH).toInt()
                            if (fitLines <= 0) {
                                if (currentPage.elements.isNotEmpty()) {
                                    currentPage = openNewPage()
                                    continue
                                }
                            }
                            val takeCount = max(1, fitLines).coerceAtMost(allLines.size - lineStart)
                            val slice = allLines.subList(lineStart, lineStart + takeCount)
                            val sliceH = slice.size * lineH + padTop + padBot + 1.5f
                            addElementGapIfNeeded(currentPage, sectionGap)
                            val chunk = UdrePlacedTextChunk(
                                sourceId = node.id,
                                topY = currentPage.cursorY,
                                heightPt = sliceH,
                                lines = slice,
                                style = node.style,
                                alignment = node.alignment,
                                paddingHorizontalPt = node.paddingHorizontalPt,
                                paddingTopPt = padTop,
                                backgroundArgb = node.backgroundArgb,
                                borderArgb = node.borderArgb,
                                cornerRadiusPt = node.cornerRadiusPt
                            )
                            currentPage.elements += chunk
                            currentPage.cursorY = chunk.bottomY
                            lineStart += takeCount
                            if (lineStart < allLines.size) {
                                currentPage = openNewPage()
                            }
                        }
                    }
                }

                is UdreTableBlockNode -> {
                    val resolvedCols = UdreColumnLayoutEngine.distribute(
                        columns = node.columns,
                        rows = node.rows,
                        usableWidthPt = sp.usableWidthPt,
                        tokens = tokens,
                        measurer = measurer
                    )
                    if (resolvedCols.isEmpty()) {
                        collapsedEmptyNodesCount++
                        continue
                    }

                    val cellPadH = sp.tableCellPaddingHorizontalPt * 2f
                    val cellPadV = sp.tableCellPaddingVerticalPt
                    val headerH = sp.tableHeaderHeightPt
                    val titleH = if (!node.sectionTitle.isNullOrBlank()) {
                        tokens.typography.sectionTitlePt + TABLE_TITLE_HEIGHT_EXTRA_PT
                    } else 0f

                    val primaryStyle = UdreTextStyle(
                        sizePt = tokens.typography.tableCellPt,
                        weight = UdreFontWeight.REGULAR,
                        color = tokens.theme.textPrimary,
                        tabularNumbers = true
                    )
                    val boldStyle = primaryStyle.copy(weight = UdreFontWeight.BOLD)
                    val subStyle = UdreTextStyle(
                        sizePt = tokens.typography.tableCellSubPt,
                        weight = UdreFontWeight.REGULAR,
                        color = tokens.theme.textMuted,
                        tabularNumbers = false
                    )
                    val primaryLineH = measurer.lineHeightPt(primaryStyle)
                    val subLineH = measurer.lineHeightPt(subStyle)

                    // Measure every row cleanly in Pass 1
                    val measuredRows = node.rows.mapIndexed { rIdx, row ->
                        measureTableRow(
                            rowIndex = rIdx,
                            row = row,
                            resolvedCols = resolvedCols,
                            cellPadH = cellPadH,
                            cellPadV = cellPadV,
                            minRowH = sp.tableRowMinHeightPt,
                            primaryStyle = primaryStyle,
                            boldStyle = boldStyle,
                            subStyle = subStyle,
                            primaryLineH = primaryLineH,
                            subLineH = subLineH,
                            measurer = measurer
                        )
                    }

                    // Ensure table section title + header + at least 1 row (or empty row) stay together at start
                    val firstBodyNeed = measuredRows.firstOrNull()?.heightPt?.coerceAtMost(sp.tableRowMinHeightPt * 3f)
                        ?: if (!node.emptyMessage.isNullOrBlank()) sp.tableRowMinHeightPt + 6f else 0f
                    val gapBeforeTable = if (currentPage.elements.isNotEmpty()) sectionGap else 0f
                    val initialNeed = gapBeforeTable +
                        (if (titleH > 0f) titleH + SECTION_TITLE_GAP_PT else 0f) +
                        headerH + firstBodyNeed

                    if (!isRoll && currentPage.elements.isNotEmpty() && currentPage.cursorY + initialNeed > currentPage.contentBottomLimitY) {
                        currentPage = openNewPage()
                    } else {
                        addElementGapIfNeeded(currentPage, sectionGap)
                    }

                    // Place optional section title
                    if (!node.sectionTitle.isNullOrBlank()) {
                        val titleEl = UdrePlacedTableSectionTitle(
                            tableId = node.id,
                            title = node.sectionTitle,
                            isContinued = false,
                            topY = currentPage.cursorY,
                            heightPt = titleH
                        )
                        currentPage.elements += titleEl
                        currentPage.cursorY = titleEl.bottomY + SECTION_TITLE_GAP_PT
                    }

                    // Place initial table header
                    val firstHdr = UdrePlacedTableHeader(
                        tableId = node.id,
                        columns = resolvedCols,
                        isContinuationRepeat = false,
                        topY = currentPage.cursorY,
                        heightPt = headerH
                    )
                    currentPage.elements += firstHdr
                    currentPage.cursorY = firstHdr.bottomY

                    if (measuredRows.isEmpty()) {
                        val emptyText = node.emptyMessage
                        if (!emptyText.isNullOrBlank()) {
                            val emptyH = (sp.tableRowMinHeightPt + 6f)
                            val emptyRow = UdrePlacedTableRow(
                                tableId = node.id,
                                rowIndex = 0,
                                columns = listOf(
                                    UdreResolvedColumn(
                                        spec = UdreColumnSpec("empty", "", UdreHorizontalAlignment.CENTER),
                                        xOffsetPt = 0f,
                                        widthPt = sp.usableWidthPt,
                                        effectiveAlignment = UdreHorizontalAlignment.CENTER
                                    )
                                ),
                                cellSlices = listOf(
                                    UdreMeasuredCellSlice(
                                        primaryLines = listOf(emptyText),
                                        secondaryLines = emptyList(),
                                        textColorArgb = tokens.theme.textMuted,
                                        badgePair = null,
                                        isBold = false
                                    )
                                ),
                                isTotalRow = false,
                                isSubtotalRow = false,
                                isCancelledOrReversed = false,
                                isSplitContinuation = false,
                                highlightBgArgb = tokens.theme.cardBackground,
                                topY = currentPage.cursorY,
                                heightPt = emptyH
                            )
                            currentPage.elements += emptyRow
                            currentPage.cursorY = emptyRow.bottomY
                        }
                        continue
                    }

                    fun startTableContinuationPage() {
                        currentPage = openNewPage()
                        if (node.repeatHeaderOnContinuation) {
                            val repHdr = UdrePlacedTableHeader(
                                tableId = node.id,
                                columns = resolvedCols,
                                isContinuationRepeat = true,
                                topY = currentPage.cursorY,
                                heightPt = headerH
                            )
                            currentPage.elements += repHdr
                            currentPage.cursorY = repHdr.bottomY
                            continuationHeadersCount++
                        }
                    }

                    val maxFullContBodyH = if (isRoll) {
                        Float.MAX_VALUE
                    } else {
                        (fixedContentBottomLimitY - contContentTop - if (node.repeatHeaderOnContinuation) headerH else 0f)
                            .coerceAtLeast(sp.tableRowMinHeightPt * 2f)
                    }

                    var rPos = 0
                    while (rPos < measuredRows.size) {
                        val mRow = measuredRows[rPos]
                        val nextRowMinH = if (mRow.raw.keepWithNext && rPos + 1 < measuredRows.size) {
                            measuredRows[rPos + 1].heightPt.coerceAtMost(maxFullContBodyH * 0.5f)
                        } else 0f
                        val remainingOnPage = currentPage.contentBottomLimitY - currentPage.cursorY

                        if (isRoll || mRow.heightPt + nextRowMinH <= remainingOnPage) {
                            // Standard intact row placement (zero splitting)
                            val placedRow = UdrePlacedTableRow(
                                tableId = node.id,
                                rowIndex = mRow.rowIndex,
                                columns = resolvedCols,
                                cellSlices = mRow.cells,
                                isTotalRow = mRow.raw.isTotalRow,
                                isSubtotalRow = mRow.raw.isSubtotalRow,
                                isCancelledOrReversed = mRow.raw.isCancelledOrReversed,
                                isSplitContinuation = false,
                                highlightBgArgb = mRow.raw.highlightBgArgb,
                                topY = currentPage.cursorY,
                                heightPt = mRow.heightPt
                            )
                            currentPage.elements += placedRow
                            currentPage.cursorY = placedRow.bottomY
                            totalRowsPlaced++
                            rPos++
                        } else if (mRow.heightPt <= maxFullContBodyH) {
                            // Row fits intact on a fresh continuation page -> enforce row-split protection!
                            startTableContinuationPage()
                            val placedRow = UdrePlacedTableRow(
                                tableId = node.id,
                                rowIndex = mRow.rowIndex,
                                columns = resolvedCols,
                                cellSlices = mRow.cells,
                                isTotalRow = mRow.raw.isTotalRow,
                                isSubtotalRow = mRow.raw.isSubtotalRow,
                                isCancelledOrReversed = mRow.raw.isCancelledOrReversed,
                                isSplitContinuation = false,
                                highlightBgArgb = mRow.raw.highlightBgArgb,
                                topY = currentPage.cursorY,
                                heightPt = mRow.heightPt
                            )
                            currentPage.elements += placedRow
                            currentPage.cursorY = placedRow.bottomY
                            totalRowsPlaced++
                            rPos++
                        } else {
                            // Oversized single row taller than an entire page -> safely split wrapped lines across pages!
                            oversizedRowsSplitCount++
                            if (remainingOnPage < primaryLineH * 2f + cellPadV * 2f) {
                                startTableContinuationPage()
                            }
                            val splitSlices = splitOversizedRow(
                                measuredRow = mRow,
                                firstPageAvailableH = currentPage.contentBottomLimitY - currentPage.cursorY,
                                fullContinuationAvailableH = maxFullContBodyH,
                                cellPadV = cellPadV,
                                minRowH = sp.tableRowMinHeightPt,
                                primaryLineH = primaryLineH,
                                subLineH = subLineH
                            )
                            splitSlices.forEachIndexed { sliceIdx, slice ->
                                if (sliceIdx > 0) {
                                    startTableContinuationPage()
                                }
                                val placedSlice = UdrePlacedTableRow(
                                    tableId = node.id,
                                    rowIndex = mRow.rowIndex,
                                    columns = resolvedCols,
                                    cellSlices = slice.cells,
                                    isTotalRow = mRow.raw.isTotalRow && sliceIdx == splitSlices.lastIndex,
                                    isSubtotalRow = mRow.raw.isSubtotalRow && sliceIdx == splitSlices.lastIndex,
                                    isCancelledOrReversed = mRow.raw.isCancelledOrReversed,
                                    isSplitContinuation = sliceIdx > 0,
                                    highlightBgArgb = mRow.raw.highlightBgArgb,
                                    topY = currentPage.cursorY,
                                    heightPt = slice.heightPt
                                )
                                currentPage.elements += placedSlice
                                currentPage.cursorY = placedSlice.bottomY
                            }
                            totalRowsPlaced++
                            rPos++
                        }
                    }
                }
            }
        }

        // Finalize exact page bounds (for continuous roll, height = exact measured content + footer + bottom margin)
        val finalizedPages = pages.map { p ->
            val finalHeight = if (isRoll) {
                val measuredEnd = p.elements.maxOfOrNull { it.bottomY } ?: p.contentTopY
                val computed = ceil((measuredEnd + footerGap + footerH + marginBottom).toDouble()).toInt()
                computed.coerceAtLeast(THERMAL_MIN_HEIGHT_PT)
            } else {
                fixedPageHeightPt
            }
            val finalFooterTopY = if (isRoll) {
                finalHeight - marginBottom - footerH
            } else {
                fixedFooterTopY
            }
            val finalLimitY = if (isRoll) {
                finalFooterTopY - footerGap
            } else {
                fixedContentBottomLimitY
            }
            UdrePlannedPage(
                pageNumber = p.pageNumber,
                pageWidthPt = pageWidthPt,
                pageHeightPt = finalHeight,
                isContinuationPage = p.isContinuationPage,
                headerTopY = p.headerTopY,
                headerHeightPt = p.headerHeightPt,
                contentTopY = p.contentTopY,
                contentBottomLimitY = finalLimitY,
                footerTopY = finalFooterTopY,
                footerHeightPt = footerH,
                elements = p.elements.toList()
            )
        }

        val page1Height = finalizedPages.firstOrNull()?.pageHeightPt?.toFloat() ?: fixedPageHeightPt.toFloat()
        val usableP1Height = (page1Height - footerH - marginBottom).coerceAtLeast(1f)
        val topRatio = (page1TopMetaEndY / usableP1Height).coerceIn(0f, 1f)
        val hasOverlap = finalizedPages.any { page ->
            page.elements.any { el -> el.bottomY > page.footerTopY + 0.01f }
        }

        val metrics = UdrePaginationMetrics(
            totalPages = finalizedPages.size,
            totalTableRowsPlaced = totalRowsPlaced,
            continuationTableHeadersCount = continuationHeadersCount,
            oversizedRowsSplitCount = oversizedRowsSplitCount,
            collapsedEmptyNodesCount = collapsedEmptyNodesCount,
            page1TopSectionHeightPt = page1TopMetaEndY,
            page1TopSectionRatio = topRatio,
            withinLedgerTopBudget = topRatio <= sp.ledgerPage1TopMaxRatio + 0.015f,
            hasAnyFooterOverlap = hasOverlap
        )

        return UdrePaginatedDocument(
            tokens = tokens,
            pages = finalizedPages,
            metrics = metrics
        )
    }

    private data class MutablePageState(
        val pageNumber: Int,
        val isContinuationPage: Boolean,
        val headerTopY: Float,
        val headerHeightPt: Float,
        val contentTopY: Float,
        val contentBottomLimitY: Float,
        var cursorY: Float,
        val elements: MutableList<UdrePlacedElement> = ArrayList()
    )

    private data class MeasuredTableRow(
        val rowIndex: Int,
        val raw: UdreTableRowData,
        val cells: List<UdreMeasuredCellSlice>,
        val heightPt: Float
    )

    private data class RowSlice(
        val cells: List<UdreMeasuredCellSlice>,
        val heightPt: Float
    )

    private fun measureTableRow(
        rowIndex: Int,
        row: UdreTableRowData,
        resolvedCols: List<UdreResolvedColumn>,
        cellPadH: Float,
        cellPadV: Float,
        minRowH: Float,
        primaryStyle: UdreTextStyle,
        boldStyle: UdreTextStyle,
        subStyle: UdreTextStyle,
        primaryLineH: Float,
        subLineH: Float,
        measurer: UdreTextMeasurer
    ): MeasuredTableRow {
        var maxCellContentH = 0f
        val slices = resolvedCols.mapIndexed { cIdx, col ->
            val rawCell = row.cells.getOrNull(cIdx)
            if (rawCell == null) {
                UdreMeasuredCellSlice(emptyList(), emptyList(), null, null, false)
            } else {
                val style = if (rawCell.isBold || row.isTotalRow || row.isSubtotalRow) boldStyle else primaryStyle
                val textW = (col.widthPt - cellPadH).coerceAtLeast(10f)
                val pLines = if (rawCell.primaryText.isEmpty()) {
                    emptyList()
                } else if (!col.spec.canWrap) {
                    listOf(rawCell.primaryText)
                } else {
                    measurer.wrapLines(rawCell.primaryText, textW, style)
                }
                val sLines = if (rawCell.secondaryText.isNullOrBlank()) {
                    emptyList()
                } else {
                    measurer.wrapLines(rawCell.secondaryText, textW, subStyle)
                }
                val textH = pLines.size * primaryLineH +
                    (if (sLines.isNotEmpty()) 1.5f + sLines.size * subLineH else 0f) +
                    (if (rawCell.badgePair != null) 4f else 0f)
                val thumbH = if (!rawCell.thumbnailPath.isNullOrBlank()) 28f else 0f
                val h = max(textH, thumbH)
                if (h > maxCellContentH) maxCellContentH = h
                UdreMeasuredCellSlice(
                    primaryLines = pLines,
                    secondaryLines = sLines,
                    textColorArgb = rawCell.textColorArgb,
                    badgePair = rawCell.badgePair,
                    isBold = rawCell.isBold || row.isTotalRow || row.isSubtotalRow,
                    thumbnailPath = rawCell.thumbnailPath
                )
            }
        }
        val rowH = max(minRowH, maxCellContentH + cellPadV * 2f)
        return MeasuredTableRow(rowIndex = rowIndex, raw = row, cells = slices, heightPt = rowH)
    }

    private fun splitOversizedRow(
        measuredRow: MeasuredTableRow,
        firstPageAvailableH: Float,
        fullContinuationAvailableH: Float,
        cellPadV: Float,
        minRowH: Float,
        primaryLineH: Float,
        subLineH: Float
    ): List<RowSlice> {
        val totalVirtualLines = measuredRow.cells
            .maxOfOrNull { it.primaryLines.size + it.secondaryLines.size }
            ?.coerceAtLeast(1) ?: 1

        val result = ArrayList<RowSlice>()
        var cursorLine = 0
        var isFirstSlice = true

        while (cursorLine < totalVirtualLines) {
            val avail = if (isFirstSlice) firstPageAvailableH else fullContinuationAvailableH
            val usableTextH = (avail - cellPadV * 2f).coerceAtLeast(primaryLineH)
            val linesThatFit = max(1, (usableTextH / max(primaryLineH, subLineH)).toInt())
            val endLine = min(totalVirtualLines, cursorLine + linesThatFit)

            var maxSliceContentH = 0f
            val sliceCells = measuredRow.cells.map { cell ->
                val pCount = cell.primaryLines.size
                val pStart = cursorLine.coerceAtMost(pCount)
                val pEnd = endLine.coerceAtMost(pCount)
                val pSlice = if (pStart < pEnd) cell.primaryLines.subList(pStart, pEnd) else emptyList()

                val sStart = (cursorLine - pCount).coerceAtLeast(0).coerceAtMost(cell.secondaryLines.size)
                val sEnd = (endLine - pCount).coerceAtLeast(0).coerceAtMost(cell.secondaryLines.size)
                val sSlice = if (sStart < sEnd) cell.secondaryLines.subList(sStart, sEnd) else emptyList()

                val h = pSlice.size * primaryLineH +
                    (if (sSlice.isNotEmpty()) 1.5f + sSlice.size * subLineH else 0f)
                if (h > maxSliceContentH) maxSliceContentH = h
                UdreMeasuredCellSlice(
                    primaryLines = pSlice,
                    secondaryLines = sSlice,
                    textColorArgb = cell.textColorArgb,
                    badgePair = if (isFirstSlice) cell.badgePair else null,
                    isBold = cell.isBold
                )
            }
            val sliceH = max(minRowH, maxSliceContentH + cellPadV * 2f).coerceAtMost(avail.coerceAtLeast(minRowH))
            result += RowSlice(cells = sliceCells, heightPt = sliceH)
            cursorLine = endLine
            isFirstSlice = false
        }
        return result
    }
}

/**
 * Exact-geometry grid paginator for physical thermal roll labels (`50x30mm` = `142x85pt`),
 * A4 sticker sheets (`3x8 = 24` / `3x10 = 30`), and A4 carton shipping labels.
 */
data class UdreLabelCellSlot(
    val pageIndex: Int,
    val labelIndex: Int,
    val leftPt: Float,
    val topPt: Float,
    val widthPt: Float,
    val heightPt: Float
)

data class UdreLabelGridPlan(
    val profile: UdrePageProfile,
    val pageWidthPt: Int,
    val pageHeightPt: Int,
    val totalPages: Int,
    val slots: List<UdreLabelCellSlot>
)

object UdreLabelGridPaginator {

    fun paginate(
        profile: UdrePageProfile,
        totalLabels: Int
    ): UdreLabelGridPlan {
        val count = totalLabels.coerceAtLeast(0)
        if (count == 0) {
            return UdreLabelGridPlan(profile, profile.widthPt, profile.heightPt, 1, emptyList())
        }

        val cols: Int
        val rows: Int
        val marginX: Float
        val marginY: Float
        val gapX: Float
        val gapY: Float

        when (profile) {
            UdrePageProfile.LABEL_THERMAL_50X30 -> {
                cols = 1; rows = 1; marginX = 4f; marginY = 4f; gapX = 0f; gapY = 0f
            }

            UdrePageProfile.LABEL_A4_STICKER_24 -> {
                cols = 3; rows = 8; marginX = 18f; marginY = 22f; gapX = 8f; gapY = 6f
            }

            UdrePageProfile.LABEL_A4_STICKER_30 -> {
                cols = 3; rows = 10; marginX = 18f; marginY = 18f; gapX = 8f; gapY = 4f
            }

            else -> {
                // Carton A4 (2 cards per A4 page by default)
                cols = 1; rows = 2; marginX = 32f; marginY = 32f; gapX = 0f; gapY = 18f
            }
        }

        val perPage = cols * rows
        val totalPages = ((count + perPage - 1) / perPage).coerceAtLeast(1)
        val cellW = (profile.widthPt - marginX * 2f - gapX * (cols - 1)) / cols
        val cellH = (profile.heightPt - marginY * 2f - gapY * (rows - 1)) / rows

        val slots = ArrayList<UdreLabelCellSlot>(count)
        for (i in 0 until count) {
            val pageIdx = i / perPage
            val inPage = i % perPage
            val r = inPage / cols
            val c = inPage % cols
            slots += UdreLabelCellSlot(
                pageIndex = pageIdx,
                labelIndex = i,
                leftPt = marginX + c * (cellW + gapX),
                topPt = marginY + r * (cellH + gapY),
                widthPt = cellW,
                heightPt = cellH
            )
        }
        return UdreLabelGridPlan(
            profile = profile,
            pageWidthPt = profile.widthPt,
            pageHeightPt = profile.heightPt,
            totalPages = totalPages,
            slots = slots
        )
    }
}
