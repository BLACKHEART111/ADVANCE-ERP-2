package com.pocketdev.advance_erp.core.theme

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Representative application surfaces shown in Theme Studio live preview.
 */
enum class ThemePreviewTab(
    val titleEn: String,
    val titleBn: String
) {
    DASHBOARD("Dashboard", "ড্যাশবোর্ড"),
    PURCHASE("Purchase", "ক্রয়"),
    INVENTORY("Inventory", "মজুদ"),
    SALES("Sales", "বিক্রয়"),
    MORE("More", "আরও")
}

@Immutable
data class ThemeStudioUiState(
    val savedPreset: ThemePreset = ThemePreset.ROYAL_PURPLE,
    val savedMode: AppearanceMode = AppearanceMode.SYSTEM,
    val previewPreset: ThemePreset = ThemePreset.ROYAL_PURPLE,
    val previewMode: AppearanceMode = AppearanceMode.SYSTEM,
    val activePreviewTab: ThemePreviewTab = ThemePreviewTab.DASHBOARD,
    val isApplying: Boolean = false
) {
    val hasPendingChanges: Boolean
        get() = previewPreset != savedPreset || previewMode != savedMode

    val isDefaultSelected: Boolean
        get() = savedPreset == ThemePreset.ROYAL_PURPLE &&
            savedMode == AppearanceMode.SYSTEM &&
            previewPreset == ThemePreset.ROYAL_PURPLE &&
            previewMode == AppearanceMode.SYSTEM
}

@HiltViewModel
class ThemeViewModel @Inject constructor(
    private val themeManager: ThemeManager
) : ViewModel() {

    private val _activePreviewTab = MutableStateFlow(ThemePreviewTab.DASHBOARD)
    private val _isApplying = MutableStateFlow(false)

    val savedPreferences: StateFlow<ThemePreferences> = themeManager.savedPreferences

    val uiState: StateFlow<ThemeStudioUiState> = combine(
        themeManager.savedPreferences,
        themeManager.previewPreferences,
        _activePreviewTab,
        _isApplying
    ) { saved, preview, previewTab, isApplying ->
        val effectivePreview = preview ?: saved
        ThemeStudioUiState(
            savedPreset = saved.preset,
            savedMode = saved.appearanceMode,
            previewPreset = effectivePreview.preset,
            previewMode = effectivePreview.appearanceMode,
            activePreviewTab = previewTab,
            isApplying = isApplying
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ThemeStudioUiState()
    )

    fun selectPreviewPreset(preset: ThemePreset) {
        val currentMode = uiState.value.previewMode
        themeManager.setPreview(preset = preset, appearanceMode = currentMode)
    }

    fun selectPreviewMode(mode: AppearanceMode) {
        val currentPreset = uiState.value.previewPreset
        themeManager.setPreview(preset = currentPreset, appearanceMode = mode)
    }

    fun selectPreviewTab(tab: ThemePreviewTab) {
        _activePreviewTab.value = tab
    }

    fun applySelectedTheme(onApplied: (() -> Unit)? = null) {
        val current = uiState.value
        if (_isApplying.value) return
        viewModelScope.launch {
            _isApplying.value = true
            try {
                themeManager.applyTheme(
                    preset = current.previewPreset,
                    appearanceMode = current.previewMode
                )
                onApplied?.invoke()
            } finally {
                _isApplying.value = false
            }
        }
    }

    fun resetToDefault(onReset: (() -> Unit)? = null) {
        if (_isApplying.value) return
        viewModelScope.launch {
            _isApplying.value = true
            try {
                themeManager.resetToDefault()
                onReset?.invoke()
            } finally {
                _isApplying.value = false
            }
        }
    }

    fun discardUnappliedPreview() {
        themeManager.clearPreview()
    }
}
