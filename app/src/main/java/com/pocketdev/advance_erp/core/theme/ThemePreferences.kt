package com.pocketdev.advance_erp.core.theme

import androidx.compose.runtime.Immutable

/**
 * Immutable persisted theme configuration combining preset identity and appearance mode.
 */
@Immutable
data class ThemePreferences(
    val preset: ThemePreset = ThemePreset.DEFAULT,
    val appearanceMode: AppearanceMode = AppearanceMode.SYSTEM
) {
    companion object {
        val DEFAULT = ThemePreferences(
            preset = ThemePreset.ROYAL_PURPLE,
            appearanceMode = AppearanceMode.SYSTEM
        )
    }
}
