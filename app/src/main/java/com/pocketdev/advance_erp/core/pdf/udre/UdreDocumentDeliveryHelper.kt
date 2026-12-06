package com.pocketdev.advance_erp.core.pdf.udre

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * In-memory rendered page snapshot returned by [UdreDocumentDeliveryHelper.renderPreviewPage].
 */
data class RenderedPdfPreviewPage(
    val bitmap: Bitmap,
    val pageIndex: Int,
    val pageCount: Int,
    val fileSizeBytes: Long
)

/**
 * Unified UDRE Document Delivery, Print & Preview Helper.
 * Centralizes FileProvider URI resolution, external viewer intent, share intent, Android PrintManager
 * print adapter (auto-detecting portrait/landscape from rendered PDF dimensions), and safe PdfRenderer
 * page preview bitmap generation.
 */
object UdreDocumentDeliveryHelper {

    fun resolveFileProviderUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun createViewPdfIntent(context: Context, pdfFile: File): Intent {
        val uri = resolveFileProviderUri(context, pdfFile)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            clipData = ClipData.newUri(context.contentResolver, pdfFile.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun createSharePdfIntent(
        context: Context,
        pdfFile: File,
        subject: String? = null
    ): Intent {
        val uri = resolveFileProviderUri(context, pdfFile)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject ?: pdfFile.nameWithoutExtension)
            clipData = ClipData.newUri(context.contentResolver, pdfFile.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun openPdfExternally(
        context: Context,
        pdfFile: File,
        chooserTitle: String = "Open PDF"
    ) {
        try {
            val viewIntent = createViewPdfIntent(context, pdfFile)
            val chooser = Intent.createChooser(viewIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "No PDF viewer available: ${e.localizedMessage ?: e.javaClass.simpleName}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun sharePdf(
        context: Context,
        pdfFile: File,
        chooserTitle: String = "Share PDF",
        subject: String? = null
    ) {
        try {
            val shareIntent = createSharePdfIntent(context, pdfFile, subject)
            val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Error sharing PDF: ${e.localizedMessage ?: e.javaClass.simpleName}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun printPdf(
        context: Context,
        pdfFile: File,
        jobName: String = pdfFile.nameWithoutExtension
    ) {
        try {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            if (printManager == null) {
                Toast.makeText(context, "Print service is not available on this device", Toast.LENGTH_SHORT).show()
                return
            }

            var detectedPageCount = PrintDocumentInfo.PAGE_COUNT_UNKNOWN
            var isLandscape = false
            runCatching {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (renderer.pageCount > 0) {
                            detectedPageCount = renderer.pageCount
                            renderer.openPage(0).use { first ->
                                isLandscape = first.width > first.height
                            }
                        }
                    }
                }
            }

            val adapter = object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes?,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback?,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onLayoutCancelled()
                        return
                    }
                    val builder = PrintDocumentInfo.Builder(jobName.ifBlank { "Advance_ERP_Document" })
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    if (detectedPageCount > 0) {
                        builder.setPageCount(detectedPageCount)
                    }
                    callback?.onLayoutFinished(builder.build(), true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor?,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onWriteCancelled()
                        return
                    }
                    val fd = destination?.fileDescriptor
                    if (fd == null) {
                        callback?.onWriteFailed("Invalid print destination")
                        return
                    }
                    try {
                        FileInputStream(pdfFile).use { input ->
                            FileOutputStream(fd).use { output ->
                                input.copyTo(output)
                                output.flush()
                            }
                        }
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback?.onWriteFailed(e.localizedMessage ?: "Write error")
                    }
                }
            }

            val mediaSize = if (isLandscape) {
                PrintAttributes.MediaSize.ISO_A4.asLandscape()
            } else {
                PrintAttributes.MediaSize.ISO_A4.asPortrait()
            }
            val attributes = PrintAttributes.Builder()
                .setMediaSize(mediaSize)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .build()

            printManager.print(jobName.ifBlank { "Advance_ERP_Document" }, adapter, attributes)
        } catch (e: Exception) {
            Toast.makeText(context, "Print error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Renders [pageIndex] (clamped safely) of [pdfFile] onto an opaque white `ARGB_8888` Bitmap
     * scaled cleanly to [targetWidthPx].
     */
    fun renderPreviewPage(
        pdfFile: File,
        pageIndex: Int = 0,
        targetWidthPx: Int = 1080
    ): RenderedPdfPreviewPage? {
        if (!pdfFile.exists() || !pdfFile.isFile || pdfFile.length() <= 0L) return null
        return runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val pageCount = renderer.pageCount
                    if (pageCount <= 0) return@use null
                    val clampedIndex = pageIndex.coerceIn(0, pageCount - 1)
                    renderer.openPage(clampedIndex).use { page ->
                        val pageW = page.width.coerceAtLeast(1)
                        val pageH = page.height.coerceAtLeast(1)
                        val outW = targetWidthPx.coerceIn(240, 1600)
                        val scale = outW.toFloat() / pageW.toFloat()
                        val outH = (pageH * scale).roundToInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        RenderedPdfPreviewPage(
                            bitmap = bmp,
                            pageIndex = clampedIndex,
                            pageCount = pageCount,
                            fileSizeBytes = pdfFile.length()
                        )
                    }
                }
            }
        }.getOrNull()
    }
}
