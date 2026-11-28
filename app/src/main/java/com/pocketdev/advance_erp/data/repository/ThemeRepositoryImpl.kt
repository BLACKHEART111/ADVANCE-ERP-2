package com.pocketdev.advance_erp.data.repository

import com.pocketdev.advance_erp.core.datastore.UserPreferencesRepository
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemePreferences
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.domain.repository.ThemeRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ThemeRepositoryImpl @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository
) : ThemeRepository {

    override val themePreferences: Flow<ThemePreferences> =
        preferencesRepository.themePreferences

    override suspend fun setThemePreset(preset: ThemePreset) {
        preferencesRepository.setThemePreset(preset)
    }

    override suspend fun setAppearanceMode(mode: AppearanceMode) {
        preferencesRepository.setTheme(mode.code)
    }

    override suspend fun applyTheme(preset: ThemePreset, appearanceMode: AppearanceMode) {
        preferencesRepository.setThemePreferences(preset, appearanceMode)
    }

    override suspend fun resetToDefault() {
        preferencesRepository.resetThemeToDefault()
    }
}
