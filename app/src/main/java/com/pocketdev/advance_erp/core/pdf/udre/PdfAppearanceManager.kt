package com.pocketdev.advance_erp.core.pdf.udre

import android.content.Context
import androidx.compose.runtime.Immutable
import com.pocketdev.advance_erp.core.datastore.UserPreferencesRepository
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.theme.ActiveDocumentTheme
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemeManager
import com.pocketdev.advance_erp.core.theme.ThemePreferences
import com.pocketdev.advance_erp.core.theme.ThemePreset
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
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Combined theme + PDF appearance state driving every UDRE render and preview cache key.
 */
@Immutable
data class EffectivePdfDesignState(
    val themePreset: ThemePreset,
    val appearanceMode: AppearanceMode,
    val appLanguage: AppLanguage,
    val appearance: PdfAppearancePreferences,
    val cacheSignature: String
) {
    companion object {
        val DEFAULT: EffectivePdfDesignState = EffectivePdfDesignState(
            themePreset = ThemePreset.DEFAULT,
            appearanceMode = AppearanceMode.SYSTEM,
            appLanguage = AppLanguage.BANGLA,
            appearance = PdfAppearancePreferences.DEFAULT,
            cacheSignature = PdfPreviewCacheValidator.computeSignature(
                preset = ThemePreset.DEFAULT,
                appearanceMode = AppearanceMode.SYSTEM,
                appLanguage = AppLanguage.BANGLA,
                appearance = PdfAppearancePreferences.DEFAULT
            )
        )
    }
}

/**
 * Thread-safe synchronized state mirror read by synchronous/off-main PDF generators.
 * Supports isolated ThreadLocal overrides for parallel unit tests and live Settings previews.
 */
object ActivePdfDesignState {

    @Volatile
    private var syncedThemePreset: ThemePreset? = null

    @Volatile
    private var syncedAppearanceMode: AppearanceMode = AppearanceMode.SYSTEM

    @Volatile
    private var syncedAppLanguage: AppLanguage = AppLanguage.BANGLA

    @Volatile
    private var syncedAppearance: PdfAppearancePreferences = PdfAppearancePreferences.DEFAULT

    private val threadOverride = ThreadLocal<EffectivePdfDesignState?>()

    private val _cacheSignatureFlow = MutableStateFlow(
        PdfPreviewCacheValidator.computeSignature(
            preset = ActiveDocumentTheme.currentPreset,
            appearanceMode = AppearanceMode.SYSTEM,
            appLanguage = AppLanguage.BANGLA,
            appearance = PdfAppearancePreferences.DEFAULT
        )
    )
    val cacheSignatureFlow: StateFlow<String> = _cacheSignatureFlow.asStateFlow()

    val currentPreset: ThemePreset
        get() = threadOverride.get()?.themePreset ?: ActiveDocumentTheme.currentPreset

    val currentAppearanceMode: AppearanceMode
        get() = threadOverride.get()?.appearanceMode ?: syncedAppearanceMode

    val currentAppLanguage: AppLanguage
        get() = threadOverride.get()?.appLanguage ?: syncedAppLanguage

    val currentAppearance: PdfAppearancePreferences
        get() = threadOverride.get()?.appearance ?: syncedAppearance

    fun updateSyncedState(
        themePreset: ThemePreset,
        appearanceMode: AppearanceMode,
        appLanguage: AppLanguage,
        appearance: PdfAppearancePreferences
    ) {
        syncedThemePreset = themePreset
        syncedAppearanceMode = appearanceMode
        syncedAppLanguage = appLanguage
        syncedAppearance = appearance
        _cacheSignatureFlow.value = PdfPreviewCacheValidator.computeSignature(
            preset = themePreset,
            appearanceMode = appearanceMode,
            appLanguage = appLanguage,
            appearance = appearance
        )
    }

    fun currentState(): EffectivePdfDesignState {
        threadOverride.get()?.let { return it }
        val preset = currentPreset
        val mode = currentAppearanceMode
        val lang = currentAppLanguage
        val app = currentAppearance
        return EffectivePdfDesignState(
            themePreset = preset,
            appearanceMode = mode,
            appLanguage = lang,
            appearance = app,
            cacheSignature = PdfPreviewCacheValidator.computeSignature(
                preset = preset,
                appearanceMode = mode,
                appLanguage = lang,
                appearance = app
            )
        )
    }

    fun currentCacheSignature(): String = currentState().cacheSignature

    fun <T> withOverrides(
        themePreset: ThemePreset = currentPreset,
        appearanceMode: AppearanceMode = currentAppearanceMode,
        appLanguage: AppLanguage = currentAppLanguage,
        appearance: PdfAppearancePreferences = currentAppearance,
        block: () -> T
    ): T {
        val prev = threadOverride.get()
        val sig = PdfPreviewCacheValidator.computeSignature(
            preset = themePreset,
            appearanceMode = appearanceMode,
            appLanguage = appLanguage,
            appearance = appearance
        )
        threadOverride.set(
            EffectivePdfDesignState(
                themePreset = themePreset,
                appearanceMode = appearanceMode,
                appLanguage = appLanguage,
                appearance = appearance,
                cacheSignature = sig
            )
        )
        return try {
            block()
        } finally {
            if (prev == null) threadOverride.remove() else threadOverride.set(prev)
        }
    }
}

/**
 * Validates and invalidates cached preview PDFs when theme or PDF appearance changes.
 * Operates strictly inside `cache/udre_previews/` so previously exported/shared PDFs remain untouched.
 */
object PdfPreviewCacheValidator {

    private const val PREVIEW_CACHE_SUBDIR = "udre_previews"
    private const val SIG_PREFIX = "__sig_"
    private const val SIG_SUFFIX = "__"

    fun computeSignature(
        preset: ThemePreset,
        appearanceMode: AppearanceMode,
        appLanguage: AppLanguage,
        appearance: PdfAppearancePreferences
    ): String {
        val effectiveLang = appearance.effectiveLanguage(appLanguage)
        val flags = buildString(5) {
            append(if (appearance.showCompanyLogo) '1' else '0')
            append(if (appearance.showProductThumbnails) '1' else '0')
            append(if (appearance.showQrAndBarcodes) '1' else '0')
            append(if (appearance.showSignatureArea) '1' else '0')
            append(if (appearance.showNotesSection) '1' else '0')
        }
        return "${preset.id}_${appearanceMode.code}_${appLanguage.code}_${effectiveLang.code}_${appearance.layoutDensity.code}_$flags"
    }

    fun previewCacheDir(context: Context): File =
        File(context.cacheDir, PREVIEW_CACHE_SUBDIR).apply {
            if (!exists()) mkdirs()
        }

    fun buildPreviewFile(
        context: Context,
        documentKey: String,
        activeSignature: String = ActivePdfDesignState.currentCacheSignature()
    ): File = buildPreviewFileInDir(previewCacheDir(context), documentKey, activeSignature)

    fun buildPreviewFileInDir(
        cacheDir: File,
        documentKey: String,
        activeSignature: String = ActivePdfDesignState.currentCacheSignature()
    ): File {
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val safeKey = documentKey
            .trim()
            .replace(Regex("[^a-zA-Z0-9._-]+"), "_")
            .trim('_')
            .ifEmpty { "document" }
        return File(cacheDir, "${safeKey}${SIG_PREFIX}${activeSignature}${SIG_SUFFIX}.pdf")
    }

    fun isPreviewFresh(
        previewFile: File?,
        activeSignature: String = ActivePdfDesignState.currentCacheSignature()
    ): Boolean {
        if (previewFile == null || !previewFile.exists() || !previewFile.isFile || previewFile.length() <= 0L) {
            return false
        }
        return previewFile.name.contains("${SIG_PREFIX}${activeSignature}${SIG_SUFFIX}")
    }

    fun invalidateStalePreviews(
        context: Context,
        activeSignature: String = ActivePdfDesignState.currentCacheSignature()
    ): Int = invalidateStalePreviewsInDir(
        cacheDir = File(context.cacheDir, PREVIEW_CACHE_SUBDIR),
        activeSignature = activeSignature
    )

    fun invalidateStalePreviewsInDir(
        cacheDir: File,
        activeSignature: String = ActivePdfDesignState.currentCacheSignature()
    ): Int {
        if (!cacheDir.exists() || !cacheDir.isDirectory) return 0
        val marker = "${SIG_PREFIX}${activeSignature}${SIG_SUFFIX}"
        var deleted = 0
        cacheDir.listFiles()?.forEach { file ->
            if (file.isFile && !file.name.contains(marker) && file.delete()) {
                deleted++
            }
        }
        return deleted
    }
}

/**
 * Application-scoped reactive coordinator unifying saved theme, app language, and [PdfAppearancePreferences].
 * Guarantees persisted settings take effect automatically immediately after app restarts.
 */
@Singleton
class PdfAppearanceManager internal constructor(
    themePrefsFlow: StateFlow<ThemePreferences>,
    private val preferencesRepository: UserPreferencesRepository,
    scope: CoroutineScope
) {
    @Inject
    constructor(
        themeManager: ThemeManager,
        preferencesRepository: UserPreferencesRepository
    ) : this(
        themePrefsFlow = themeManager.savedPreferences,
        preferencesRepository = preferencesRepository,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    )

    val appearancePreferences: StateFlow<PdfAppearancePreferences> =
        preferencesRepository.pdfAppearancePreferences.stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = PdfAppearancePreferences.DEFAULT
        )

    val effectiveState: StateFlow<EffectivePdfDesignState> = combine(
        themePrefsFlow,
        preferencesRepository.selectedLanguage,
        preferencesRepository.pdfAppearancePreferences
    ) { themePrefs, appLang, pdfPrefs ->
        val signature = PdfPreviewCacheValidator.computeSignature(
            preset = themePrefs.preset,
            appearanceMode = themePrefs.appearanceMode,
            appLanguage = appLang,
            appearance = pdfPrefs
        )
        EffectivePdfDesignState(
            themePreset = themePrefs.preset,
            appearanceMode = themePrefs.appearanceMode,
            appLanguage = appLang,
            appearance = pdfPrefs,
            cacheSignature = signature
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = EffectivePdfDesignState.DEFAULT
    )

    init {
        scope.launch {
            effectiveState.collect { state ->
                ActiveDocumentTheme.updatePreset(state.themePreset)
                ActivePdfDesignState.updateSyncedState(
                    themePreset = state.themePreset,
                    appearanceMode = state.appearanceMode,
                    appLanguage = state.appLanguage,
                    appearance = state.appearance
                )
            }
        }
    }

    suspend fun updatePreferences(prefs: PdfAppearancePreferences) {
        preferencesRepository.updatePdfAppearancePreferences(prefs)
    }

    suspend fun setLayoutDensity(density: PdfLayoutDensity) {
        preferencesRepository.setPdfLayoutDensity(density)
    }

    suspend fun setDocumentLanguage(language: PdfDocumentLanguage) {
        preferencesRepository.setPdfDocumentLanguage(language)
    }

    suspend fun clearDocumentLanguageOverride() {
        preferencesRepository.clearPdfDocumentLanguageOverride()
    }

    suspend fun setShowCompanyLogo(show: Boolean) {
        preferencesRepository.setPdfShowCompanyLogo(show)
    }

    suspend fun setShowProductThumbnails(show: Boolean) {
        preferencesRepository.setPdfShowProductThumbnails(show)
    }

    suspend fun setShowQrAndBarcodes(show: Boolean) {
        preferencesRepository.setPdfShowQrAndBarcodes(show)
    }

    suspend fun setShowSignatureArea(show: Boolean) {
        preferencesRepository.setPdfShowSignatureArea(show)
    }

    suspend fun setShowNotesSection(show: Boolean) {
        preferencesRepository.setPdfShowNotesSection(show)
    }

    suspend fun resetToDefault() {
        preferencesRepository.resetPdfAppearanceToDefault()
    }
}
