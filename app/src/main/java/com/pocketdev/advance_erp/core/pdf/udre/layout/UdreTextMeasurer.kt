package com.pocketdev.advance_erp.core.pdf.udre.layout

import android.content.Context
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.pocketdev.advance_erp.core.pdf.udre.UdreFontWeight
import com.pocketdev.advance_erp.core.pdf.udre.UdreTypography
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

/**
 * Horizontal alignment for text blocks and table columns.
 */
enum class UdreHorizontalAlignment {
    START,
    CENTER,
    END
}

/**
 * Styling descriptor consumed by [UdreTextMeasurer] and [UdrePdfRenderEngine].
 * Colors and font sizes must originate from Phase 2 `UdreMasterTokens`.
 */
data class UdreTextStyle(
    val sizePt: Float,
    val weight: UdreFontWeight = UdreFontWeight.REGULAR,
    val color: Int,
    val tabularNumbers: Boolean = false,
    val lineSpacingMult: Float = 1.15f
)

/**
 * Abstraction over text width/height measurement and multi-line wrapping so Pass 1 (Measure)
 * and Pass 2 (Paginate) run identically on Android (HarfBuzz `StaticLayout`) and in pure-JVM tests.
 */
interface UdreTextMeasurer {
    fun measureSingleLineWidth(text: String, style: UdreTextStyle): Float

    fun wrapLines(
        text: String,
        maxWidthPt: Float,
        style: UdreTextStyle,
        maxLines: Int = Int.MAX_VALUE
    ): List<String>

    fun measureTextHeight(
        text: String,
        maxWidthPt: Float,
        style: UdreTextStyle,
        maxLines: Int = Int.MAX_VALUE
    ): Float

    fun lineHeightPt(style: UdreTextStyle): Float
}

/**
 * Android HarfBuzz-backed measurer powered by Phase 2 [UdreTypography] (`Roboto` + `NotoSansBengaliUI-VF.ttf`).
 * Caches [TextPaint] instances per `(sizePt, weight, tabularNumbers)` to avoid per-row allocations on 1,000+ row PDFs.
 */
class AndroidUdreTextMeasurer(
    private val context: Context
) : UdreTextMeasurer {

    private data class PaintKey(
        val sizeDeciPt: Int,
        val weight: UdreFontWeight,
        val tabularNumbers: Boolean
    )

    private val paintPool = ConcurrentHashMap<PaintKey, TextPaint>()

    fun paintFor(style: UdreTextStyle): TextPaint {
        val key = PaintKey(
            sizeDeciPt = (style.sizePt * 10f).toInt(),
            weight = style.weight,
            tabularNumbers = style.tabularNumbers
        )
        val cached = paintPool.getOrPut(key) {
            UdreTypography.textPaint(
                context = context,
                sizePt = style.sizePt,
                color = style.color,
                weight = style.weight,
                tabularNumbers = style.tabularNumbers
            )
        }
        // Return a lightweight copy sharing the cached Typeface when color differs
        return if (cached.color == style.color) {
            cached
        } else {
            TextPaint(cached).apply { color = style.color }
        }
    }

    override fun measureSingleLineWidth(text: String, style: UdreTextStyle): Float {
        if (text.isEmpty()) return 0f
        return paintFor(style).measureText(text)
    }

    override fun wrapLines(
        text: String,
        maxWidthPt: Float,
        style: UdreTextStyle,
        maxLines: Int
    ): List<String> {
        if (text.isEmpty()) return emptyList()
        val layout = buildStaticLayout(text, maxWidthPt, style, maxLines)
        val out = ArrayList<String>(layout.lineCount)
        for (i in 0 until layout.lineCount) {
            val start = layout.getLineStart(i)
            val end = layout.getLineEnd(i)
            out += text.substring(start, end).trimEnd('\n', '\r')
        }
        return out
    }

    override fun measureTextHeight(
        text: String,
        maxWidthPt: Float,
        style: UdreTextStyle,
        maxLines: Int
    ): Float {
        if (text.isEmpty()) return 0f
        return buildStaticLayout(text, maxWidthPt, style, maxLines).height.toFloat()
    }

    override fun lineHeightPt(style: UdreTextStyle): Float {
        val fm = paintFor(style).fontMetrics
        val raw = (fm.descent - fm.ascent) * style.lineSpacingMult
        return raw.coerceAtLeast(style.sizePt * style.lineSpacingMult)
    }

    private fun buildStaticLayout(
        text: String,
        maxWidthPt: Float,
        style: UdreTextStyle,
        maxLines: Int
    ): StaticLayout {
        val safeWidth = ceil(maxWidthPt.toDouble()).toInt().coerceAtLeast(8)
        return UdreTypography.layoutMultiline(
            text = text,
            paint = paintFor(style),
            maxWidthPt = safeWidth.toFloat(),
            alignment = Layout.Alignment.ALIGN_NORMAL,
            lineSpacingMult = style.lineSpacingMult,
            maxLines = maxLines
        )
    }
}

/**
 * Deterministic, Unicode-aware pure-JVM text measurer for unit-testing pagination, column distribution,
 * wrapping, oversized-row splitting, and 1,000+ row stress scenarios without Android framework dependencies.
 */
class PureJvmUdreTextMeasurer : UdreTextMeasurer {

    override fun measureSingleLineWidth(text: String, style: UdreTextStyle): Float {
        if (text.isEmpty()) return 0f
        val boldFactor = if (style.weight.weight >= 600) 1.06f else 1.0f
        var width = 0f
        for (ch in text) {
            width += charWidthFactor(ch) * style.sizePt * boldFactor
        }
        return width
    }

    override fun wrapLines(
        text: String,
        maxWidthPt: Float,
        style: UdreTextStyle,
        maxLines: Int
    ): List<String> {
        if (text.isEmpty()) return emptyList()
        val safeW = maxWidthPt.coerceAtLeast(style.sizePt * 2f)
        val result = ArrayList<String>()
        val paragraphs = text.split('\n')

        for (para in paragraphs) {
            if (result.size >= maxLines) break
            val trimmed = para.trimEnd('\r')
            if (trimmed.isEmpty()) {
                result += ""
                continue
            }
            val words = trimmed.split(Regex("(?<=\\s)|(?=\\s)")).filter { it.isNotEmpty() }
            var current = ""
            for (token in words) {
                if (result.size >= maxLines) break
                val word = if (current.isEmpty()) token.trimStart() else token
                if (word.isEmpty()) continue
                val candidate = current + word
                if (measureSingleLineWidth(candidate, style) <= safeW) {
                    current = candidate
                } else {
                    if (current.isNotBlank()) {
                        result += current.trimEnd()
                        current = ""
                        if (result.size >= maxLines) break
                    }
                    val cleanWord = word.trimStart()
                    if (cleanWord.isEmpty()) continue
                    if (measureSingleLineWidth(cleanWord, style) <= safeW) {
                        current = cleanWord
                    } else {
                        // Break long unspaced token safely by grapheme clusters (never splitting combining marks)
                        val clusters = splitGraphemeClusters(cleanWord)
                        var chunk = ""
                        for (cluster in clusters) {
                            if (result.size >= maxLines) break
                            val next = chunk + cluster
                            if (chunk.isEmpty() || measureSingleLineWidth(next, style) <= safeW) {
                                chunk = next
                            } else {
                                result += chunk
                                if (result.size >= maxLines) {
                                    chunk = ""
                                    break
                                }
                                chunk = cluster
                            }
                        }
                        current = chunk
                    }
                }
            }
            if (current.isNotEmpty() && result.size < maxLines) {
                result += current.trimEnd()
            }
        }
        return if (result.size > maxLines) result.take(maxLines) else result
    }

    override fun measureTextHeight(
        text: String,
        maxWidthPt: Float,
        style: UdreTextStyle,
        maxLines: Int
    ): Float {
        if (text.isEmpty()) return 0f
        val lines = wrapLines(text, maxWidthPt, style, maxLines).size.coerceAtLeast(1)
        return lines * lineHeightPt(style) + 1.5f
    }

    override fun lineHeightPt(style: UdreTextStyle): Float =
        (style.sizePt * 1.24f * style.lineSpacingMult).coerceAtLeast(style.sizePt + 2f)

    private fun charWidthFactor(ch: Char): Float {
        val type = Character.getType(ch)
        if (type == Character.NON_SPACING_MARK.toInt() || type == Character.ENCLOSING_MARK.toInt()) {
            return 0.0f
        }
        return when {
            ch == ' ' -> 0.28f
            ch in '0'..'9' || ch in '\u09E6'..'\u09EF' -> 0.58f
            ch == '৳' || ch == '$' || ch == '¥' -> 0.62f
            ch in 'A'..'Z' -> 0.64f
            ch in 'a'..'z' -> 0.52f
            ch in '\u0980'..'\u09FF' -> 0.66f // Bengali block
            ch == '.' || ch == ',' || ch == ':' || ch == '-' || ch == '/' -> 0.30f
            else -> 0.60f
        }
    }

    private fun splitGraphemeClusters(word: String): List<String> {
        val out = ArrayList<String>(word.length)
        var i = 0
        while (i < word.length) {
            val start = i
            i++
            while (i < word.length) {
                val t = Character.getType(word[i])
                val isMark = t == Character.NON_SPACING_MARK.toInt() ||
                    t == Character.COMBINING_SPACING_MARK.toInt() ||
                    t == Character.ENCLOSING_MARK.toInt()
                if (!isMark) break
                i++
            }
            out += word.substring(start, i)
        }
        return out
    }
}
