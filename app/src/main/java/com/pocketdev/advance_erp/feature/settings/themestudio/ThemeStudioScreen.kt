package com.pocketdev.advance_erp.feature.settings.themestudio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.pocketdev.advance_erp.core.designsystem.AutoShrinkSingleLineText
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ErpTheme
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.theme.ThemeViewModel
import kotlinx.coroutines.launch

@Composable
fun ThemeStudioScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ThemeViewModel = hiltViewModel(),
    language: AppLanguage? = null
) {
    val state by viewModel.uiState.collectAsState()
    val colors = MaterialTheme.colorScheme
    val palette = ErpTheme.palette
    val design = ErpTheme.design
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val config = LocalConfiguration.current
    val resolvedLanguage = language ?: if (config.locales.get(0)?.language == "bn") {
        AppLanguage.BANGLA
    } else {
        AppLanguage.ENGLISH
    }
    val isBn = resolvedLanguage == AppLanguage.BANGLA

    val previewDark = when (state.previewMode) {
        AppearanceMode.DARK -> true
        AppearanceMode.LIGHT -> false
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.discardUnappliedPreview()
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
                            .padding(horizontal = design.screenHorizontalPadding, vertical = design.space12),
                        horizontalArrangement = Arrangement.spacedBy(design.space12),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.resetToDefault {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (isBn) "রয়্যাল পার্পল ডিফল্ট থিমে ফিরে এসেছে"
                                            else "Reset to Royal Purple default theme"
                                        )
                                    }
                                }
                            },
                            enabled = !state.isDefaultSelected && !state.isApplying,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = design.minTouchTarget)
                                .testTag("studio_reset_default_btn"),
                            shape = RoundedCornerShape(design.buttonCornerRadius),
                            border = BorderStroke(1.dp, colors.outline),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AutoShrinkSingleLineText(
                                text = if (isBn) "ডিফল্টে ফিরুন" else "Reset to Default",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                minFontSizeSp = 10.5f,
                                keepSpacesNonBreaking = false
                            )
                        }

                        Button(
                            onClick = {
                                viewModel.applySelectedTheme {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (isBn) {
                                                "${state.previewPreset.displayName(true)} থিম প্রয়োগ হয়েছে"
                                            } else {
                                                "Applied ${state.previewPreset.displayName(false)}"
                                            }
                                        )
                                    }
                                }
                            },
                            enabled = state.hasPendingChanges && !state.isApplying,
                            modifier = Modifier
                                .weight(1.15f)
                                .heightIn(min = design.minTouchTarget)
                                .testTag("studio_apply_theme_btn"),
                            shape = RoundedCornerShape(design.buttonCornerRadius),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                                disabledContainerColor = colors.onSurface.copy(alpha = 0.12f),
                                disabledContentColor = palette.disabledText
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AutoShrinkSingleLineText(
                                text = if (isBn) "থিম প্রয়োগ করুন" else "Apply Theme",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                minFontSizeSp = 10.5f,
                                keepSpacesNonBreaking = false
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(palette.gentleSurfaceGradientColors))
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = design.screenHorizontalPadding,
                    vertical = design.space12
                ),
                verticalArrangement = Arrangement.spacedBy(design.space16)
            ) {
                // Studio Hero Banner
                item(key = "studio_header") {
                    ThemeStudioHeaderCard(
                        savedPreset = state.savedPreset,
                        savedMode = state.savedMode,
                        isBangla = isBn,
                        onNavigateBack = onNavigateBack
                    )
                }

                // Light / Dark / System Appearance Selector
                item(key = "studio_mode_selector") {
                    Column(verticalArrangement = Arrangement.spacedBy(design.space8)) {
                        Text(
                            text = if (isBn) "প্রদর্শন মোড (Light / Dark / System)" else "Appearance Mode",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = design.sectionHeadingMin),
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground
                        )
                        StudioAppearanceModeSelector(
                            selectedMode = state.previewMode,
                            isBangla = isBn,
                            onSelectMode = { viewModel.selectPreviewMode(it) }
                        )
                    }
                }

                // 6 Theme Preview Cards in a 2-Column Grid
                item(key = "studio_themes_heading") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isBn) "থিম প্যালেট বেছে নিন (৬টি থিম)" else "Select Theme Palette (6 Presets)",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = design.sectionHeadingMin),
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground
                        )
                        Text(
                            text = if (isBn) "ট্যাপ করে লাইভ প্রিভিউ দেখুন, তারপর Apply করুন" else "Tap any preset to preview live before applying",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                val rows = ThemePreset.entries.chunked(2)
                items(
                    count = rows.size,
                    key = { idx -> "preset_row_$idx" }
                ) { rowIndex ->
                    val pair = rows[rowIndex]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(design.space12)
                    ) {
                        pair.forEach { preset ->
                            ThemePresetGridCard(
                                preset = preset,
                                previewDark = previewDark,
                                isSelectedForPreview = preset == state.previewPreset,
                                isCurrentlyApplied = preset == state.savedPreset,
                                isBangla = isBn,
                                onClick = { viewModel.selectPreviewPreset(preset) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Live Interactive Multi-Screen Preview
                item(key = "studio_live_preview") {
                    Column(verticalArrangement = Arrangement.spacedBy(design.space8)) {
                        Text(
                            text = if (isBn) "লাইভ প্রিভিউ (প্রয়োগের আগে)" else "Live Preview Before Applying",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = design.sectionHeadingMin),
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground
                        )
                        ThemeStudioPreviewSection(
                            previewPreset = state.previewPreset,
                            previewMode = state.previewMode,
                            activeTab = state.activePreviewTab,
                            isBangla = isBn,
                            onSelectTab = { viewModel.selectPreviewTab(it) }
                        )
                    }
                }

                item(key = "studio_bottom_spacer") {
                    Spacer(modifier = Modifier.height(design.space12))
                }
            }
        }
    }
}

@Composable
private fun ThemeStudioHeaderCard(
    savedPreset: ThemePreset,
    savedMode: AppearanceMode,
    isBangla: Boolean,
    onNavigateBack: () -> Unit
) {
    val palette = ErpTheme.palette
    val design = ErpTheme.design
    val shape = RoundedCornerShape(design.heroCardRadius)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(palette.brandGradientColors))
            .padding(design.space16)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(design.space12)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .size(design.minTouchTarget)
                        .clip(CircleShape)
                        .background(palette.onBrandGradient.copy(alpha = 0.14f))
                        .testTag("studio_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = if (isBangla) "ফিরে যান" else "Back",
                        tint = palette.onBrandGradient,
                        modifier = Modifier.size(design.standardIconSize)
                    )
                }

                Spacer(modifier = Modifier.width(design.space12))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBangla) "থিম স্টুডিও" else "Theme Studio",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = design.screenTitleMin,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.onBrandGradient
                    )
                    Text(
                        text = if (isBangla) "সম্পূর্ণ অ্যাপের ডায়নামিক রঙ ও মোড" else "Global app palette & appearance",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onBrandGradientMuted
                    )
                }

                Icon(
                    imageVector = Icons.Outlined.Palette,
                    contentDescription = null,
                    tint = palette.onBrandGradient,
                    modifier = Modifier.size(28.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.onBrandGradient.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, palette.onBrandGradient.copy(alpha = 0.28f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = palette.onBrandGradient,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isBangla) {
                            "বর্তমান থিম: ${savedPreset.displayName(true)} (${savedMode.labelBn})"
                        } else {
                            "Active Theme: ${savedPreset.displayName(false)} (${savedMode.labelEn})"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onBrandGradient,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioAppearanceModeSelector(
    selectedMode: AppearanceMode,
    isBangla: Boolean,
    onSelectMode: (AppearanceMode) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val design = ErpTheme.design

    val options = listOf(
        Triple(AppearanceMode.LIGHT, if (isBangla) "লাইট" else "Light", Icons.Outlined.LightMode),
        Triple(AppearanceMode.DARK, if (isBangla) "ডার্ক" else "Dark", Icons.Outlined.DarkMode),
        Triple(AppearanceMode.SYSTEM, if (isBangla) "সিস্টেম" else "System", Icons.Outlined.DesktopWindows)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(design.space8)
    ) {
        options.forEach { (mode, label, icon) ->
            val selected = mode == selectedMode
            val shape = RoundedCornerShape(design.buttonCornerRadius)
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = design.minTouchTarget)
                    .clip(shape)
                    .clickable { onSelectMode(mode) }
                    .testTag("studio_mode_${mode.code}"),
                shape = shape,
                color = if (selected) colors.primaryContainer else colors.surface,
                border = BorderStroke(
                    width = if (selected) 1.6.dp else 1.dp,
                    color = if (selected) colors.primary else colors.outline
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemePresetGridCard(
    preset: ThemePreset,
    previewDark: Boolean,
    isSelectedForPreview: Boolean,
    isCurrentlyApplied: Boolean,
    isBangla: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val design = ErpTheme.design
    val shape = RoundedCornerShape(design.cardCornerRadius)

    val swatches = if (previewDark) {
        listOf(preset.dark.background, preset.dark.surface, preset.dark.accent, preset.dark.container)
    } else {
        listOf(preset.light.primary, preset.light.accent, preset.light.background, preset.light.container)
    }
    val previewBrush = if (previewDark) {
        Brush.horizontalGradient(
            listOf(preset.dark.container, lerp(preset.dark.container, preset.dark.accent, 0.35f))
        )
    } else {
        Brush.horizontalGradient(
            listOf(preset.light.primary, preset.light.accent)
        )
    }

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = design.minTouchTarget)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("theme_card_${preset.id}"),
        shape = shape,
        color = if (isSelectedForPreview) lerp(colors.surface, colors.primaryContainer, 0.45f) else colors.surface,
        border = BorderStroke(
            width = if (isSelectedForPreview) 2.dp else 1.dp,
            color = if (isSelectedForPreview) colors.primary else colors.outlineVariant
        ),
        shadowElevation = if (isSelectedForPreview) design.cardElevationMax else design.cardElevationMin
    ) {
        Column(
            modifier = Modifier.padding(design.space12),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(previewBrush),
                contentAlignment = Alignment.TopEnd
            ) {
                if (isCurrentlyApplied) {
                    Surface(
                        modifier = Modifier.padding(6.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = colors.surface.copy(alpha = 0.92f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isBangla) "বর্তমান" else "Current",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                        }
                    }
                }
            }

            // 4-Swatch Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                swatches.forEach { swatchColor ->
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(1.dp, colors.outline.copy(alpha = 0.65f), CircleShape)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = preset.displayName(isBangla),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = preset.displaySubtitle(isBangla),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
