package com.pocketdev.advance_erp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ThemeMigrationPhase3Test {

    @Test
    fun phase3FeatureModules_containZeroHardcodedHexColorsOrLegacyNavyConstants() {
        val targetDirs = listOf(
            "src/main/java/com/pocketdev/advance_erp/feature/dashboard",
            "src/main/java/com/pocketdev/advance_erp/feature/imports",
            "src/main/java/com/pocketdev/advance_erp/feature/inventory",
            "src/main/java/com/pocketdev/advance_erp/feature/product"
        )
        val hexRegex = Regex("""Color\(0x|#[0-9A-Fa-f]{6}""")
        val legacyTokens = Regex("""\b(DeepNavy|DeepNavyDark|DeepNavyLight|DeepNavySurface|SecondaryTealLight|PoPurpleLight|PoTealLight|PoNavyDark|PoPurpleDark|PoTealDark)\b""")

        val kotlinFiles = targetDirs
            .map { File(it) }
            .flatMap { dir ->
                assertTrue("Expected directory to exist: ${dir.absolutePath}", dir.exists())
                dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
            }

        assertTrue("Expected Kotlin source files in Phase 3 directories", kotlinFiles.isNotEmpty())

        kotlinFiles.forEach { file ->
            val content = file.readText(Charsets.UTF_8)
            val hexMatch = hexRegex.find(content)
            assertTrue(
                "Unexpected hardcoded hex literal '${hexMatch?.value}' in ${file.path}",
                hexMatch == null
            )
            val legacyMatch = legacyTokens.find(content)
            assertTrue(
                "Unexpected legacy color reference '${legacyMatch?.value}' in ${file.path}",
                legacyMatch == null
            )
        }
    }

    @Test
    fun poReferenceTheme_inheritsRootMaterialThemeInsteadOfOverridingColorScheme() {
        val poRefFile = File("src/main/java/com/pocketdev/advance_erp/feature/imports/PoReferenceComponents.kt")
        assertTrue("Expected PoReferenceComponents.kt to exist", poRefFile.exists())
        val content = poRefFile.readText(Charsets.UTF_8)
        assertFalse(
            "PoReferenceComponents.kt must not override MaterialTheme(colorScheme = ...)",
            content.contains("MaterialTheme(colorScheme")
        )
    }
}
