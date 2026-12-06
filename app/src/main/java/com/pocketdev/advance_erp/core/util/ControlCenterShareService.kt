package com.pocketdev.advance_erp.core.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.widget.Toast
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentDeliveryHelper
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ControlCenterShareService {

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String = "Share Report via") {
        if (mimeType.equals("application/pdf", ignoreCase = true)) {
            UdreDocumentDeliveryHelper.sharePdf(
                context = context,
                pdfFile = file,
                chooserTitle = chooserTitle,
                subject = file.nameWithoutExtension
            )
            return
        }
        try {
            val uri = UdreDocumentDeliveryHelper.resolveFileProviderUri(context, file)

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
                clipData = ClipData.newUri(context.contentResolver, file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(context, "Error sharing file: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    fun saveToDownloads(context: Context, sourceFile: File): File? {
        return try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadsDir.exists()) downloadsDir.mkdirs()
            val targetFile = File(downloadsDir, sourceFile.name)

            FileInputStream(sourceFile).use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            }
            Toast.makeText(context, "Saved to Downloads: ${targetFile.name}", Toast.LENGTH_LONG).show()
            targetFile
        } catch (e: Exception) {
            Toast.makeText(context, "Saved to cache: ${sourceFile.absolutePath}", Toast.LENGTH_SHORT).show()
            sourceFile
        }
    }

    fun printPdf(context: Context, pdfFile: File, jobName: String = "Advance_ERP_Report") {
        UdreDocumentDeliveryHelper.printPdf(
            context = context,
            pdfFile = pdfFile,
            jobName = jobName
        )
    }
}
