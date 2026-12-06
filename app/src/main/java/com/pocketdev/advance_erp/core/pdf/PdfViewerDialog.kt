package com.pocketdev.advance_erp.core.pdf

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pocketdev.advance_erp.core.pdf.udre.RenderedPdfPreviewPage
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentDeliveryHelper
import com.pocketdev.advance_erp.core.theme.ErpTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PdfViewerDialog(
    pdfFile: File,
    reportTitle: String,
    isBangla: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val palette = ErpTheme.palette
    val semantic = ErpTheme.semantic
    val design = ErpTheme.design

    var pageIndex by remember(pdfFile.absolutePath, pdfFile.lastModified()) { mutableIntStateOf(0) }
    var renderedPage by remember(pdfFile.absolutePath, pdfFile.lastModified()) {
        mutableStateOf<RenderedPdfPreviewPage?>(null)
    }
    var isRendering by remember(pdfFile.absolutePath, pdfFile.lastModified()) { mutableStateOf(true) }

    LaunchedEffect(pdfFile.absolutePath, pdfFile.lastModified(), pageIndex) {
        isRendering = true
        val rendered = withContext(Dispatchers.IO) {
            UdreDocumentDeliveryHelper.renderPreviewPage(
                pdfFile = pdfFile,
                pageIndex = pageIndex,
                targetWidthPx = 960
            )
        }
        renderedPage = rendered
        isRendering = false
    }

    DisposableEffect(renderedPage) {
        val current = renderedPage
        onDispose {
            val bmp = current?.bitmap
            if (bmp != null && !bmp.isRecycled) {
                bmp.recycle()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(design.dialogRadius)),
            shape = RoundedCornerShape(design.dialogRadius),
            color = colors.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(semantic.fullyPaid.background),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.PictureAsPdf,
                                contentDescription = "PDF",
                                tint = semantic.fullyPaid.foreground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = reportTitle.ifBlank {
                                    if (isBangla) "পিডিএফ প্রিভিউ" else "PDF Preview"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${pdfFile.name} • ${(pdfFile.length().coerceAtLeast(1L) + 1023L) / 1024} KB",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = palette.secondaryText)
                    }
                }

                HorizontalDivider(color = palette.outline.copy(alpha = 0.4f))

                // Page pager controls if multi-page
                val totalPages = renderedPage?.pageCount ?: 1
                if (totalPages > 1) {
                    Surface(
                        color = colors.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { pageIndex = (pageIndex - 1).coerceAtLeast(0) },
                                enabled = pageIndex > 0,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, null, modifier = Modifier.size(16.dp))
                                Text(if (isBangla) "আগে" else "Prev", fontSize = 12.sp)
                            }
                            Text(
                                text = if (isBangla) "পৃষ্ঠা ${pageIndex + 1} / $totalPages" else "Page ${pageIndex + 1} / $totalPages",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primaryText
                            )
                            TextButton(
                                onClick = { pageIndex = (pageIndex + 1).coerceAtMost(totalPages - 1) },
                                enabled = pageIndex + 1 < totalPages,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(if (isBangla) "পরে" else "Next", fontSize = 12.sp)
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Inline live PDF page canvas (print-safe crisp white paper)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 240.dp, max = 440.dp)
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    val page = renderedPage
                    when {
                        page != null && !page.bitmap.isRecycled -> {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.45f)),
                                shadowElevation = 2.dp,
                                color = Color.White,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Image(
                                    bitmap = page.bitmap.asImageBitmap(),
                                    contentDescription = if (isBangla) "পিডিএফ পৃষ্ঠা প্রিভিউ" else "PDF Page Preview",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(page.bitmap.width.toFloat() / page.bitmap.height.toFloat())
                                )
                            }
                        }
                        isRendering -> {
                            Column(
                                modifier = Modifier.padding(vertical = 48.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                Text(
                                    text = if (isBangla) "পিডিএফ প্রিভিউ রেন্ডার হচ্ছে..." else "Rendering PDF preview...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText
                                )
                            }
                        }
                        else -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isBangla) "ফাইল: ${pdfFile.absolutePath}" else "File: ${pdfFile.absolutePath}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }

                // Unified Actions: External View, Print, Share
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (!pdfFile.exists()) {
                                Toast.makeText(context, if (isBangla) "ফাইল পাওয়া যায়নি" else "PDF file not found", Toast.LENGTH_SHORT).show()
                            } else {
                                UdreDocumentDeliveryHelper.openPdfExternally(context, pdfFile, reportTitle)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(design.buttonCornerRadius),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isBangla) "খুলুন" else "Open", fontSize = 12.sp, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            UdreDocumentDeliveryHelper.printPdf(
                                context = context,
                                pdfFile = pdfFile,
                                jobName = reportTitle.ifBlank { pdfFile.nameWithoutExtension }
                            )
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(design.buttonCornerRadius),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary)
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isBangla) "প্রিন্ট" else "Print", fontSize = 12.sp, maxLines = 1)
                    }

                    Button(
                        onClick = {
                            UdreDocumentDeliveryHelper.sharePdf(
                                context = context,
                                pdfFile = pdfFile,
                                chooserTitle = if (isBangla) "PDF শেয়ার করুন" else "Share PDF Report",
                                subject = reportTitle.ifBlank { pdfFile.nameWithoutExtension }
                            )
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(design.buttonCornerRadius),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        )
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isBangla) "শেয়ার" else "Share", fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}
