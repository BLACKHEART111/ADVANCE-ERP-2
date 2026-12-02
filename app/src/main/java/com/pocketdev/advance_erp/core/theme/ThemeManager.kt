package com.pocketdev.advance_erp.core.theme

import com.pocketdev.advance_erp.domain.repository.ThemeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Application-scoped reactive coordinator for saved and live-preview theme state.
 */
@Singleton
class ThemeManager internal constructor(
    private val repository: ThemeRepository,
    scope: CoroutineScope
) {
    @Inject
    constructor(repository: ThemeRepository) : this(
        repository = repository,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    )

    private val _previewPreferences = MutableStateFlow<ThemePreferences?>(null)

    /** Persisted theme preferences applied at the root application level. */
    val savedPreferences: StateFlow<ThemePreferences> = repository.themePreferences
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = ThemePreferences.DEFAULT
        )

    init {
        scope.launch {
            savedPreferences.collect { prefs ->
                ActiveDocumentTheme.updatePreset(prefs.preset)
            }
        }
    }

    /** Ephemeral preview override inside Theme Studio before pressing Apply. */
    val previewPreferences: StateFlow<ThemePreferences?> = _previewPreferences.asStateFlow()

    /** Effective preview-or-saved preferences for live studio previewing. */
    val activePreferences: StateFlow<ThemePreferences> =
        combine(savedPreferences, _previewPreferences) { saved, preview ->
            preview ?: saved
        }.stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = ThemePreferences.DEFAULT
        )

    fun setPreview(preset: ThemePreset, appearanceMode: AppearanceMode) {
        _previewPreferences.value = ThemePreferences(preset = preset, appearanceMode = appearanceMode)
    }

    fun clearPreview() {
        _previewPreferences.value = null
    }

    suspend fun applyTheme(preset: ThemePreset, appearanceMode: AppearanceMode) {
        ActiveDocumentTheme.updatePreset(preset)
        repository.applyTheme(preset, appearanceMode)
        _previewPreferences.value = null
    }

    suspend fun setAppearanceMode(mode: AppearanceMode) {
        repository.setAppearanceMode(mode)
    }

    suspend fun resetToDefault() {
        ActiveDocumentTheme.updatePreset(ThemePreset.DEFAULT)
        repository.resetToDefault()
        _previewPreferences.value = null
    }
}
