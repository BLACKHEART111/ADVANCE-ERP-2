package com.pocketdev.advance_erp.feature.settings.pdfappearance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.PdfViewerDialog
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentDeliveryHelper
import com.pocketdev.advance_erp.core.pdf.udre.UdreSampleTemplateOption
import com.pocketdev.advance_erp.core.theme.ErpTheme
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PdfAppearanceSettingsScreen(
    onNavigateBack: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PdfAppearanceViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val palette = ErpTheme.palette
    val semantic = ErpTheme.semantic
    val design = ErpTheme.design
    val snackbarHostState = remember { SnackbarHostState() }

    val eff = state.effectiveState
    val prefs = eff.appearance
    val isBn = eff.appLanguage == AppLanguage.BANGLA

    var fullScreenPreviewPair by remember { mutableStateOf<Pair<File, String>?>(null) }

    LaunchedEffect(state.userMessage) {
        state.userMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.surface,
                shadowElevation = design.floatingElevationMax
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = colors.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.resetToDefault() },
                            shape = RoundedCornerShape(design.buttonCornerRadius),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pdf_appearance_reset_default")
                        ) {
                            Icon(Icons.Outlined.RestartAlt, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isBn) "ডিফল্টে ফিরুন" else "Reset to Default",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(colors.background, colors.surfaceVariant.copy(alpha = 0.45f))
                    )
                )
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header + Synchronized App Theme Banner
                item(key = "header") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = onNavigateBack) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = if (isBn) "ফিরে যান" else "Back",
                                        tint = palette.primaryText
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isBn) "ডকুমেন্ট ও PDF অ্যাপিয়ারেন্স" else "Document & PDF Appearance",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.primaryText
                                    )
                                    Text(
                                        text = if (isBn) "সকল ৯০টি রিপোর্ট ও ইনভয়েসের ইউনিভার্সাল মাস্টার ডিজাইন" else "Universal design & layout controls for all 90 reports & invoices",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.secondaryText
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.primaryContainer.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.Palette,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isBn) {
                                                "অ্যাপ থিম সিঙ্কড: ${eff.themePreset.displayName(true)}"
                                            } else {
                                                "Synced Theme: ${eff.themePreset.displayName(false)}"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.primaryText
                                        )
                                        Text(
                                            text = if (isBn) {
                                                "ডার্ক মোডেও PDF সাদা প্রিন্ট-সেফ কাগজে রেন্ডার হয়"
                                            } else {
                                                "Print-safe white paper preserved even in Dark Mode"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.secondaryText
                                        )
                                    }
                                    TextButton(onClick = onOpenThemeStudio) {
                                        Text(
                                            text = if (isBn) "থিম পরিবর্তন" else "Change Theme",
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Live 6-Template PDF Preview Card
                item(key = "live_preview") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_appearance_live_preview_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Outlined.PictureAsPdf,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isBn) "লাইভ PDF প্রিভিউ" else "Live PDF Preview",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.primaryText
                                    )
                                }
                                val kb = ((state.previewFileBytes.coerceAtLeast(1L) + 1023L) / 1024L)
                                Text(
                                    text = if (state.previewFile != null) {
                                        if (isBn) "পৃষ্ঠা ${state.previewPageIndex + 1}/${state.previewPageCount} • $kb KB" else "Page ${state.previewPageIndex + 1}/${state.previewPageCount} • $kb KB"
                                    } else {
                                        if (isBn) "প্রস্তুত হচ্ছে..." else "Preparing..."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryText
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                UdreSampleTemplateOption.entries.forEach { option ->
                                    FilterChip(
                                        selected = state.selectedTemplate == option,
                                        onClick = { viewModel.selectTemplate(option) },
                                        label = {
                                            Text(
                                                text = if (isBn) option.labelBn else option.labelEn,
                                                fontSize = 11.5.sp
                                            )
                                        }
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceVariant.copy(alpha = 0.55f))
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val bmp = state.previewBitmap
                                if (bmp != null && !bmp.isRecycled) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color.White,
                                        shadowElevation = 2.dp,
                                        border = BorderStroke(1.dp, colors.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = if (isBn) "লাইভ PDF প্রিভিউ" else "Live PDF Preview",
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(bmp.width.toFloat() / bmp.height.toFloat())
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(260.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(30.dp))
                                    }
                                }

                                if (state.isRendering && bmp != null) {
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.surface.copy(alpha = 0.9f),
                                        shadowElevation = 4.dp,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier
                                                .padding(6.dp)
                                                .size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                    }
                                }
                            }

                            if (state.previewPageCount > 1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = { viewModel.setPreviewPage(state.previewPageIndex - 1) },
                                        enabled = state.previewPageIndex > 0
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, null, modifier = Modifier.size(18.dp))
                                        Text(if (isBn) "আগের পৃষ্ঠা" else "Previous")
                                    }
                                    Text(
                                        text = "${state.previewPageIndex + 1} / ${state.previewPageCount}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    TextButton(
                                        onClick = { viewModel.setPreviewPage(state.previewPageIndex + 1) },
                                        enabled = state.previewPageIndex + 1 < state.previewPageCount
                                    ) {
                                        Text(if (isBn) "পরের পৃষ্ঠা" else "Next")
                                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            val activeFile = state.previewFile
                            val previewTitle = if (isBn) state.selectedTemplate.labelBn else state.selectedTemplate.labelEn
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (activeFile != null && activeFile.exists()) {
                                            fullScreenPreviewPair = activeFile to previewTitle
                                        }
                                    },
                                    enabled = activeFile != null && activeFile.exists(),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(design.buttonCornerRadius),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Outlined.Visibility, null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "বড় প্রিভিউ" else "Full View", fontSize = 11.5.sp, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (activeFile != null && activeFile.exists()) {
                                            UdreDocumentDeliveryHelper.printPdf(context, activeFile, previewTitle)
                                        }
                                    },
                                    enabled = activeFile != null && activeFile.exists(),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(design.buttonCornerRadius),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Outlined.Print, null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "প্রিন্ট" else "Print", fontSize = 11.5.sp, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (activeFile != null && activeFile.exists()) {
                                            UdreDocumentDeliveryHelper.sharePdf(
                                                context = context,
                                                pdfFile = activeFile,
                                                chooserTitle = previewTitle,
                                                subject = previewTitle
                                            )
                                        }
                                    },
                                    enabled = activeFile != null && activeFile.exists(),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(design.buttonCornerRadius),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Outlined.Share, null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "শেয়ার" else "Share", fontSize = 11.5.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Layout Density Selector
                item(key = "layout_density") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.ViewAgenda, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (isBn) "লেআউট ডেনসিটি ও মার্জিন" else "Layout Density & Spacing",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.primaryText
                                    )
                                    Text(
                                        text = if (isBn) "পৃষ্ঠা প্রতি রো সংখ্যা, মার্জিন এবং ফন্ট স্কেল নিয়ন্ত্রণ করুন" else "Controls row density, margins, and typography scale across PDFs",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.secondaryText
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PdfLayoutDensity.entries.forEach { density ->
                                    val selected = prefs.layoutDensity == density
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) colors.primaryContainer else colors.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) colors.primary else colors.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { viewModel.setLayoutDensity(density) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = density.label(eff.appLanguage),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) colors.onPrimaryContainer else palette.primaryText,
                                                maxLines = 1
                                            )
                                            if (selected) {
                                                Icon(
                                                    Icons.Outlined.CheckCircle,
                                                    contentDescription = null,
                                                    tint = colors.primary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Document Language Selector
                item(key = "document_language") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Language, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (isBn) "ডকুমেন্ট ভাষা" else "Document Language",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.primaryText
                                    )
                                    Text(
                                        text = if (isBn) "অ্যাপের ভাষার সাথে স্বয়ংক্রিয় অথবা আলাদা PDF ভাষা নির্ধারণ করুন" else "Follow app language automatically or set an explicit PDF language",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.secondaryText
                                    )
                                }
                            }

                            LanguageChoiceRow(
                                title = if (isBn) "অ্যাপের ভাষা অনুসরণ করুন (${eff.appLanguage.displayName})" else "Follow App Language (${eff.appLanguage.displayName})",
                                subtitle = if (isBn) "অ্যাপের ভাষা বদলালে PDF-ও আপডেট হবে" else "Automatically syncs when app language changes",
                                selected = !prefs.hasExplicitLanguageOverride,
                                onClick = { viewModel.setFollowAppLanguage() }
                            )
                            PdfDocumentLanguage.entries.forEach { langOpt ->
                                LanguageChoiceRow(
                                    title = langOpt.label(eff.appLanguage),
                                    subtitle = when (langOpt) {
                                        PdfDocumentLanguage.BANGLA -> if (isBn) "সব হেডার, লেবেল ও সংখ্যা বাংলায়" else "All labels, headers, and amounts in Bangla"
                                        PdfDocumentLanguage.ENGLISH -> if (isBn) "আন্তর্জাতিক ইংরেজি ফরম্যাট" else "International English business format"
                                        PdfDocumentLanguage.BILINGUAL -> if (isBn) "বাংলা ও ইংরেজি একসাথে (বাংলা + EN)" else "Dual Bangla + English headers & labels"
                                    },
                                    selected = prefs.hasExplicitLanguageOverride && prefs.documentLanguage == langOpt,
                                    onClick = { viewModel.setExplicitDocumentLanguage(langOpt) }
                                )
                            }
                        }
                    }
                }

                // Optional Document Elements (5 switches + Mandatory field notice)
                item(key = "visual_toggles") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Description, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isBn) "দৃশ্যমান ডকুমেন্ট উপাদান" else "Document Visual Elements",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.primaryText
                                )
                            }

                            ToggleRow(
                                icon = Icons.Outlined.Business,
                                title = if (isBn) "কোম্পানি লোগো" else "Company Logo",
                                subtitle = if (isBn) "হেডার ব্যানারে প্রতিষ্ঠানের লোগো প্রদর্শন" else "Show company logo badge in document header",
                                checked = prefs.showCompanyLogo,
                                onCheckedChange = { viewModel.setShowCompanyLogo(it) }
                            )
                            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                            ToggleRow(
                                icon = Icons.Outlined.Image,
                                title = if (isBn) "পণ্যের ছবি (Thumbnails)" else "Product Thumbnails",
                                subtitle = if (isBn) "চালান ও পিও টেবিলে পণ্যের ছবি দেখাবে" else "Show product image thumbnails in line item tables",
                                checked = prefs.showProductThumbnails,
                                onCheckedChange = { viewModel.setShowProductThumbnails(it) }
                            )
                            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                            ToggleRow(
                                icon = Icons.Outlined.QrCode2,
                                title = if (isBn) "QR কোড ও বারকোড" else "QR & Barcodes",
                                subtitle = if (isBn) "লেবেল প্রিন্টে কার্যকরী বারকোড সর্বদা অক্ষত থাকবে" else "Functional product/carton barcode labels always remain scannable",
                                checked = prefs.showQrAndBarcodes,
                                onCheckedChange = { viewModel.setShowQrAndBarcodes(it) }
                            )
                            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                            ToggleRow(
                                icon = Icons.Outlined.Draw,
                                title = if (isBn) "স্বাক্ষর অংশ" else "Signature Area",
                                subtitle = if (isBn) "সংরক্ষিত অনুমোদিত স্বাক্ষর ও স্বাক্ষরের লাইন" else "Include saved authorized signature & sign-off lines",
                                checked = prefs.showSignatureArea,
                                onCheckedChange = { viewModel.setShowSignatureArea(it) }
                            )
                            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                            ToggleRow(
                                icon = Icons.AutoMirrored.Outlined.Notes,
                                title = if (isBn) "নোট ও শর্তাবলি" else "Notes & Terms",
                                subtitle = if (isBn) "নিচে পেমেন্ট নির্দেশনা ও মন্তব্য বক্স" else "Show delivery, payment terms, and notes section",
                                checked = prefs.showNotesSection,
                                onCheckedChange = { viewModel.setShowNotesSection(it) }
                            )

                            Spacer(Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = semantic.fullyPaid.background.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Shield,
                                        contentDescription = null,
                                        tint = semantic.fullyPaid.foreground,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isBn) {
                                            "অডিট সুরক্ষা: কোম্পানি নাম, ডকুমেন্ট নম্বর, তারিখ, পণ্যের তালিকা, মোট হিসাব, বকেয়া ও পৃষ্ঠা নম্বর কখনোই লুকানো যাবে না।"
                                        } else {
                                            "Audit Protection: Company name, doc #, date, line items, totals, closing balance, and page numbers are always preserved."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.primaryText,
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fullScreenPreviewPair?.let { (file, title) ->
        PdfViewerDialog(
            pdfFile = file,
            reportTitle = title,
            isBangla = isBn,
            onDismiss = { fullScreenPreviewPair = null }
        )
    }
}

@Composable
private fun LanguageChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val palette = ErpTheme.palette
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) colors.primaryContainer.copy(alpha = 0.65f) else colors.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) colors.primary else colors.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = palette.primaryText
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryText
                )
            }
            if (selected) {
                Icon(Icons.Outlined.CheckCircle, null, tint = colors.primary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val palette = ErpTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = colors.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.primaryText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondaryText
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
