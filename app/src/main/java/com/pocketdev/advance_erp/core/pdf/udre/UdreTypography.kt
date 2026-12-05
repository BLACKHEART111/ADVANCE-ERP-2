package com.pocketdev.advance_erp.core.pdf.udre

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.graphics.fonts.FontStyle
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.annotation.RequiresApi
import java.util.concurrent.ConcurrentHashMap

/**
 * Font weights mapped explicitly onto Roboto (`Regular`/`Medium`/`Bold`) and
 * variable `NotoSansBengaliUI-VF.ttf` (`wght` axis 400/500/600/700).
 */
enum class UdreFontWeight(val weight: Int) {
    REGULAR(400),
    MEDIUM(500),
    SEMI_BOLD(600),
    BOLD(700)
}

/**
 * Centralized typography engine for all UDRE PDFs.
 * Bundles Roboto (Latin + numerals) with embedded `NotoSansBengaliUI-VF.ttf` custom fallback so
 * Bengali conjuncts, matras, and the Taka sign (`৳`) render cleanly offline across devices.
 */
object UdreTypography {

    private val typefaceCache = ConcurrentHashMap<UdreFontWeight, Typeface>()

    fun typeface(
        context: Context,
        weight: UdreFontWeight = UdreFontWeight.REGULAR
    ): Typeface {
        return typefaceCache.getOrPut(weight) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { buildEmbeddedTypefaceApi29(context, weight) }.getOrNull()
            } else {
                null
            } ?: fallbackSystemTypeface(weight)
        }
    }

    /** Reports whether embedded custom fonts initialized cleanly rather than falling back. */
    fun hasEmbeddedFontsLoaded(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching { buildEmbeddedTypefaceApi29(context, UdreFontWeight.REGULAR) }.isSuccess
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun buildEmbeddedTypefaceApi29(
        context: Context,
        weight: UdreFontWeight
    ): Typeface {
        val assets = context.assets
        val robotoRegular = Font.Builder(assets, "fonts/Roboto-Regular.ttf")
            .setWeight(400)
            .setSlant(FontStyle.FONT_SLANT_UPRIGHT)
            .build()
        val robotoMedium = Font.Builder(assets, "fonts/Roboto-Medium.ttf")
            .setWeight(500)
            .setSlant(FontStyle.FONT_SLANT_UPRIGHT)
            .build()
        val robotoBold = Font.Builder(assets, "fonts/Roboto-Bold.ttf")
            .setWeight(700)
            .setSlant(FontStyle.FONT_SLANT_UPRIGHT)
            .build()
        val robotoFamily = FontFamily.Builder(robotoRegular)
            .addFont(robotoMedium)
            .addFont(robotoBold)
            .build()

        val bn400 = Font.Builder(assets, "fonts/NotoSansBengaliUI-VF.ttf")
            .setFontVariationSettings("'wght' 400")
            .setWeight(400)
            .setSlant(FontStyle.FONT_SLANT_UPRIGHT)
            .build()
        val bn500 = Font.Builder(assets, "fonts/NotoSansBengaliUI-VF.ttf")
            .setFontVariationSettings("'wght' 500")
            .setWeight(500)
            .setSlant(FontStyle.FONT_SLANT_UPRIGHT)
            .build()
        val bn600 = Font.Builder(assets, "fonts/NotoSansBengaliUI-VF.ttf")
            .setFontVariationSettings("'wght' 600")
            .setWeight(600)
            .setSlant(FontStyle.FONT_SLANT_UPRIGHT)
            .build()
        val bn700 = Font.Builder(assets, "fonts/NotoSansBengaliUI-VF.ttf")
            .setFontVariationSettings("'wght' 700")
            .setWeight(700)
            .setSlant(FontStyle.FONT_SLANT_UPRIGHT)
            .build()
        val bengaliFamily = FontFamily.Builder(bn400)
            .addFont(bn500)
            .addFont(bn600)
            .addFont(bn700)
            .build()

        return Typeface.CustomFallbackBuilder(robotoFamily)
            .addCustomFallback(bengaliFamily)
            .setSystemFallback("sans-serif")
            .setStyle(FontStyle(weight.weight, FontStyle.FONT_SLANT_UPRIGHT))
            .build()
    }

    private fun fallbackSystemTypeface(weight: UdreFontWeight): Typeface =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(Typeface.SANS_SERIF, weight.weight, false)
        } else {
            val style = if (weight.weight >= 600) Typeface.BOLD else Typeface.NORMAL
            Typeface.create(Typeface.SANS_SERIF, style)
        }

    fun textPaint(
        context: Context,
        sizePt: Float,
        color: Int,
        weight: UdreFontWeight = UdreFontWeight.REGULAR,
        tabularNumbers: Boolean = false
    ): TextPaint = TextPaint(
        Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG
    ).apply {
        textSize = sizePt
        this.color = color
        typeface = typeface(context, weight)
        if (tabularNumbers) {
            fontFeatureSettings = "tnum"
        }
    }

    fun layoutMultiline(
        text: CharSequence,
        paint: TextPaint,
        maxWidthPt: Float,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        lineSpacingMult: Float = 1.15f,
        maxLines: Int = Int.MAX_VALUE
    ): StaticLayout {
        val safeW = maxWidthPt.toInt().coerceAtLeast(1)
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, safeW)
            .setAlignment(alignment)
            .setLineSpacing(0f, lineSpacingMult)
            .setIncludePad(true)
        if (maxLines < Int.MAX_VALUE) {
            builder.setMaxLines(maxLines.coerceAtLeast(1))
            builder.setEllipsize(TextUtils.TruncateAt.END)
        }
        return builder.build()
    }

    fun measureMultilineHeight(
        text: CharSequence,
        paint: TextPaint,
        maxWidthPt: Float,
        lineSpacingMult: Float = 1.15f,
        maxLines: Int = Int.MAX_VALUE
    ): Float {
        if (text.isEmpty()) return 0f
        return layoutMultiline(
            text = text,
            paint = paint,
            maxWidthPt = maxWidthPt,
            lineSpacingMult = lineSpacingMult,
            maxLines = maxLines
        ).height.toFloat()
    }

    fun drawMultiline(
        canvas: Canvas,
        text: CharSequence,
        x: Float,
        topY: Float,
        maxWidthPt: Float,
        paint: TextPaint,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        lineSpacingMult: Float = 1.15f,
        maxLines: Int = Int.MAX_VALUE
    ): Float {
        if (text.isEmpty()) return topY
        val layout = layoutMultiline(
            text = text,
            paint = paint,
            maxWidthPt = maxWidthPt,
            alignment = alignment,
            lineSpacingMult = lineSpacingMult,
            maxLines = maxLines
        )
        canvas.save()
        canvas.translate(x, topY)
        layout.draw(canvas)
        canvas.restore()
        return topY + layout.height
    }

    /**
     * Draws single-line text scaled only down to [minFloorPt] so numeric/headline values
     * remain legible and never clip outside [maxWidthPt]. If still wider at [minFloorPt],
     * applies safe ellipsis inside [maxWidthPt].
     */
    fun drawFittedSingleLine(
        canvas: Canvas,
        text: String,
        x: Float,
        baselineY: Float,
        maxWidthPt: Float,
        paint: TextPaint,
        align: Paint.Align = Paint.Align.LEFT,
        minFloorPt: Float = 6.8f
    ) {
        if (text.isEmpty()) return
        val origSize = paint.textSize
        val origAlign = paint.textAlign
        try {
            paint.textAlign = align
            val safeMax = maxWidthPt.coerceAtLeast(8f)
            var currentSize = origSize
            val floor = minFloorPt.coerceAtMost(origSize)
            while (currentSize > floor && paint.measureText(text) > safeMax) {
                currentSize = (currentSize - 0.35f).coerceAtLeast(floor)
                paint.textSize = currentSize
            }
            val finalStr = if (paint.measureText(text) <= safeMax) {
                text
            } else {
                TextUtils.ellipsize(text, paint, safeMax, TextUtils.TruncateAt.END).toString()
            }
            canvas.drawText(finalStr, x, baselineY, paint)
        } finally {
            paint.textSize = origSize
            paint.textAlign = origAlign
        }
    }
}
