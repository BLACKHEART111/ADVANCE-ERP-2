package com.pocketdev.advance_erp.feature.settings.pdfappearance

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.pdf.udre.EffectivePdfDesignState
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearanceManager
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.pdf.udre.UdreDocumentDeliveryHelper
import com.pocketdev.advance_erp.core.pdf.udre.UdreLiveSamplePreviewGenerator
import com.pocketdev.advance_erp.core.pdf.udre.UdreSampleTemplateOption
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@Immutable
data class PdfAppearanceUiState(
    val effectiveState: EffectivePdfDesignState = EffectivePdfDesignState.DEFAULT,
    val selectedTemplate: UdreSampleTemplateOption = UdreSampleTemplateOption.INVOICE_A,
    val previewFile: File? = null,
    val previewBitmap: Bitmap? = null,
    val previewPageIndex: Int = 0,
    val previewPageCount: Int = 1,
    val previewFileBytes: Long = 0L,
    val isRendering: Boolean = true,
    val userMessage: String? = null
)

@HiltViewModel
class PdfAppearanceViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pdfAppearanceManager: PdfAppearanceManager,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _selectedTemplate = MutableStateFlow(UdreSampleTemplateOption.INVOICE_A)
    private val _previewPageIndex = MutableStateFlow(0)
    private val _uiState = MutableStateFlow(
        PdfAppearanceUiState(effectiveState = pdfAppearanceManager.effectiveState.value)
    )
    val uiState: StateFlow<PdfAppearanceUiState> = _uiState.asStateFlow()

    private var renderJob: Job? = null
    private var retiredBitmap: Bitmap? = null

    init {
        viewModelScope.launch {
            combine(
                pdfAppearanceManager.effectiveState,
                settingsRepository.getBusinessProfile(),
                _selectedTemplate,
                _previewPageIndex
            ) { designState, profile, template, pageIdx ->
                RenderInput(designState, profile, template, pageIdx)
            }.collect { input ->
                triggerPreviewRender(input)
            }
        }
    }

    private fun triggerPreviewRender(input: RenderInput) {
        renderJob?.cancel()
        _uiState.update {
            it.copy(
                effectiveState = input.designState,
                selectedTemplate = input.template,
                previewPageIndex = input.pageIndex,
                isRendering = true
            )
        }
        renderJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val pdf = UdreLiveSamplePreviewGenerator.generateSamplePreviewPdf(
                    context = context,
                    option = input.template,
                    state = input.designState,
                    businessProfile = input.profile
                )
                val rendered = UdreDocumentDeliveryHelper.renderPreviewPage(
                    pdfFile = pdf,
                    pageIndex = input.pageIndex,
                    targetWidthPx = 920
                )
                pdf to rendered
            }
            val (pdfFile, rendered) = result
            val previousActive = _uiState.value.previewBitmap
            val oldRetired = retiredBitmap
            retiredBitmap = previousActive
            if (oldRetired != null && oldRetired !== rendered?.bitmap && !oldRetired.isRecycled) {
                oldRetired.recycle()
            }
            _uiState.update { current ->
                current.copy(
                    effectiveState = input.designState,
                    selectedTemplate = input.template,
                    previewFile = pdfFile,
                    previewBitmap = rendered?.bitmap ?: current.previewBitmap,
                    previewPageIndex = rendered?.pageIndex ?: 0,
                    previewPageCount = rendered?.pageCount ?: 1,
                    previewFileBytes = rendered?.fileSizeBytes ?: pdfFile.length(),
                    isRendering = false
                )
            }
        }
    }

    fun selectTemplate(option: UdreSampleTemplateOption) {
        _previewPageIndex.value = 0
        _selectedTemplate.value = option
    }

    fun setPreviewPage(index: Int) {
        val maxIdx = (_uiState.value.previewPageCount - 1).coerceAtLeast(0)
        _previewPageIndex.value = index.coerceIn(0, maxIdx)
    }

    fun setLayoutDensity(density: PdfLayoutDensity) {
        viewModelScope.launch {
            pdfAppearanceManager.setLayoutDensity(density)
        }
    }

    fun setFollowAppLanguage() {
        viewModelScope.launch {
            pdfAppearanceManager.clearDocumentLanguageOverride()
        }
    }

    fun setExplicitDocumentLanguage(language: PdfDocumentLanguage) {
        viewModelScope.launch {
            pdfAppearanceManager.setDocumentLanguage(language)
        }
    }

    fun setShowCompanyLogo(show: Boolean) {
        viewModelScope.launch {
            pdfAppearanceManager.setShowCompanyLogo(show)
        }
    }

    fun setShowProductThumbnails(show: Boolean) {
        viewModelScope.launch {
            pdfAppearanceManager.setShowProductThumbnails(show)
        }
    }

    fun setShowQrAndBarcodes(show: Boolean) {
        viewModelScope.launch {
            pdfAppearanceManager.setShowQrAndBarcodes(show)
        }
    }

    fun setShowSignatureArea(show: Boolean) {
        viewModelScope.launch {
            pdfAppearanceManager.setShowSignatureArea(show)
        }
    }

    fun setShowNotesSection(show: Boolean) {
        viewModelScope.launch {
            pdfAppearanceManager.setShowNotesSection(show)
        }
    }

    fun resetToDefault() {
        viewModelScope.launch {
            pdfAppearanceManager.resetToDefault()
            val isBn = _uiState.value.effectiveState.appLanguage == AppLanguage.BANGLA
            _uiState.update {
                it.copy(
                    userMessage = if (isBn) {
                        "PDF অ্যাপিয়ারেন্স ডিফল্ট সেটিংসে ফেরত নেওয়া হয়েছে।"
                    } else {
                        "PDF Appearance reset to default settings."
                    }
                )
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(userMessage = null) }
    }

    override fun onCleared() {
        renderJob?.cancel()
        retiredBitmap?.let { if (!it.isRecycled) it.recycle() }
        retiredBitmap = null
        super.onCleared()
    }

    private data class RenderInput(
        val designState: EffectivePdfDesignState,
        val profile: BusinessProfile?,
        val template: UdreSampleTemplateOption,
        val pageIndex: Int
    )
}
