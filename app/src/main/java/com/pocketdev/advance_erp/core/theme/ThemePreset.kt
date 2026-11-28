package com.pocketdev.advance_erp.core.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Appearance mode supporting Light, Dark, and System-following rendering.
 */
enum class AppearanceMode(
    val code: String,
    val labelEn: String,
    val labelBn: String
) {
    LIGHT("light", "Light", "লাইট"),
    DARK("dark", "Dark", "ডার্ক"),
    SYSTEM("system", "System", "সিস্টেম");

    companion object {
        fun fromCode(raw: String?): AppearanceMode {
            val normalized = raw?.trim()?.lowercase() ?: return SYSTEM
            return entries.firstOrNull { it.code == normalized } ?: SYSTEM
        }
    }
}

/**
 * Light mode exact specification tokens for a theme preset.
 */
@Immutable
data class ThemeLightSpec(
    val primary: Color,
    val accent: Color,
    val background: Color,
    val container: Color
)

/**
 * Dark mode exact specification tokens for a theme preset.
 */
@Immutable
data class ThemeDarkSpec(
    val background: Color,
    val surface: Color,
    val accent: Color,
    val container: Color
)

/**
 * Shared neutral Light and Dark tokens applied uniformly across all six presets.
 */
object SharedThemeTokens {
    // Shared Light Tokens
    val LightCardSurface = Color(0xFFFFFFFF)
    val LightPrimaryText = Color(0xFF20232A)
    val LightSecondaryText = Color(0xFF626875)
    val LightDisabledText = Color(0xFF9298A1)
    val LightOutline = Color(0xFFD5D9DF)

    // Shared Dark Tokens
    val DarkPrimaryText = Color(0xFFF2F3F5)
    val DarkSecondaryText = Color(0xFFB8BEC8)
    val DarkDisabledText = Color(0xFF858D99)
    val DarkOutline = Color(0xFF49515D)
}

/**
 * Exactly six built-in Dynamic Theme Studio V1.0 presets with exact specified HEX palettes.
 */
enum class ThemePreset(
    val id: String,
    val nameEn: String,
    val nameBn: String,
    val subtitleEn: String,
    val subtitleBn: String,
    val light: ThemeLightSpec,
    val dark: ThemeDarkSpec,
    val isDefault: Boolean = false
) {
    ROYAL_PURPLE(
        id = "royal_purple",
        nameEn = "Royal Purple",
        nameBn = "রয়্যাল পার্পল",
        subtitleEn = "Original Default",
        subtitleBn = "অরিজিনাল ডিফল্ট",
        light = ThemeLightSpec(
            primary = Color(0xFF50216F),
            accent = Color(0xFF8136A5),
            background = Color(0xFFF6F2FA),
            container = Color(0xFFE9DDF5)
        ),
        dark = ThemeDarkSpec(
            background = Color(0xFF191421),
            surface = Color(0xFF272033),
            accent = Color(0xFFC6A2E4),
            container = Color(0xFF39284B)
        ),
        isDefault = true
    ),
    GRAPHITE(
        id = "graphite",
        nameEn = "Graphite",
        nameBn = "গ্রাফাইট",
        subtitleEn = "Executive Slate",
        subtitleBn = "এক্সিকিউটিভ স্লেট",
        light = ThemeLightSpec(
            primary = Color(0xFF303945),
            accent = Color(0xFF687483),
            background = Color(0xFFF4F5F7),
            container = Color(0xFFE1E4E9)
        ),
        dark = ThemeDarkSpec(
            background = Color(0xFF171B21),
            surface = Color(0xFF242A32),
            accent = Color(0xFFB0BBC9),
            container = Color(0xFF353E49)
        )
    ),
    OCEAN_TEAL(
        id = "ocean_teal",
        nameEn = "Ocean Teal",
        nameBn = "ওশান টিল",
        subtitleEn = "Fresh Maritime",
        subtitleBn = "প্রশান্ত টিল",
        light = ThemeLightSpec(
            primary = Color(0xFF265750),
            accent = Color(0xFF488D85),
            background = Color(0xFFF1F8F7),
            container = Color(0xFFDCEEEA)
        ),
        dark = ThemeDarkSpec(
            background = Color(0xFF122321),
            surface = Color(0xFF1D3430),
            accent = Color(0xFF83C5BA),
            container = Color(0xFF294B45)
        )
    ),
    DUSTY_ROSE(
        id = "dusty_rose",
        nameEn = "Dusty Rose",
        nameBn = "ডাস্টি রোজ",
        subtitleEn = "Soft Velvet",
        subtitleBn = "কোমল রোজ",
        light = ThemeLightSpec(
            primary = Color(0xFF70485F),
            accent = Color(0xFFA67591),
            background = Color(0xFFFBF5F8),
            container = Color(0xFFEFDFE8)
        ),
        dark = ThemeDarkSpec(
            background = Color(0xFF241A21),
            surface = Color(0xFF352731),
            accent = Color(0xFFD5A5C0),
            container = Color(0xFF4D3445)
        )
    ),
    CHAMPAGNE_GOLD(
        id = "champagne_gold",
        nameEn = "Champagne Gold",
        nameBn = "শ্যাম্পেইন গোল্ড",
        subtitleEn = "Warm Prestige",
        subtitleBn = "প্রিমিয়াম গোল্ড",
        light = ThemeLightSpec(
            primary = Color(0xFF624D32),
            accent = Color(0xFFA68758),
            background = Color(0xFFFBF8F2),
            container = Color(0xFFF0E4D2)
        ),
        dark = ThemeDarkSpec(
            background = Color(0xFF231E17),
            surface = Color(0xFF342C22),
            accent = Color(0xFFD9BC8D),
            container = Color(0xFF4B3D2C)
        )
    ),
    SAGE_GREEN(
        id = "sage_green",
        nameEn = "Sage Green",
        nameBn = "সেজ গ্রিন",
        subtitleEn = "Calm Botanical",
        subtitleBn = "শান্ত সবুজ",
        light = ThemeLightSpec(
            primary = Color(0xFF354F3B),
            accent = Color(0xFF68896F),
            background = Color(0xFFF5F7F2),
            container = Color(0xFFE0EBDD)
        ),
        dark = ThemeDarkSpec(
            background = Color(0xFF19221B),
            surface = Color(0xFF263329),
            accent = Color(0xFFA5C3A5),
            container = Color(0xFF354A38)
        )
    );

    fun displayName(isBangla: Boolean): String = if (isBangla) nameBn else nameEn

    fun displaySubtitle(isBangla: Boolean): String = if (isBangla) subtitleBn else subtitleEn

    companion object {
        val DEFAULT: ThemePreset = ROYAL_PURPLE

        /**
         * Safely resolves a stored preset identifier; falls back to [ROYAL_PURPLE] if missing or invalid.
         */
        fun fromId(raw: String?): ThemePreset {
            val cleaned = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return DEFAULT
            return entries.firstOrNull {
                it.id.equals(cleaned, ignoreCase = true) ||
                    it.name.equals(cleaned, ignoreCase = true)
            } ?: DEFAULT
        }
    }
}
