package com.pocketdev.advance_erp.domain.repository

import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemePreferences
import com.pocketdev.advance_erp.core.theme.ThemePreset
import kotlinx.coroutines.flow.Flow

/**
 * Persists and streams centralized Dynamic Theme Studio preferences.
 */
interface ThemeRepository {
    val themePreferences: Flow<ThemePreferences>
    suspend fun setThemePreset(preset: ThemePreset)
    suspend fun setAppearanceMode(mode: AppearanceMode)
    suspend fun applyTheme(preset: ThemePreset, appearanceMode: AppearanceMode)
    suspend fun resetToDefault()
}
