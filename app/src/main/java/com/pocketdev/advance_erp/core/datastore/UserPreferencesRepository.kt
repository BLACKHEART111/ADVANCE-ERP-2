package com.pocketdev.advance_erp.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pocketdev.advance_erp.core.database.BackupArchiveContract
import com.pocketdev.advance_erp.core.database.PortableBackupPreferences
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.pdf.udre.PdfDocumentLanguage
import com.pocketdev.advance_erp.core.pdf.udre.PdfLayoutDensity
import com.pocketdev.advance_erp.core.theme.AppearanceMode
import com.pocketdev.advance_erp.core.theme.ThemePreferences
import com.pocketdev.advance_erp.core.theme.ThemePreset
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

@Singleton
class UserPreferencesRepository internal constructor(
    private val dataStore: DataStore<Preferences>
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(context.dataStore)

    private val keyTheme = stringPreferencesKey("app_theme")
    private val keyThemePreset = stringPreferencesKey("theme_preset_id")

    val selectedTheme: Flow<String> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[keyTheme]?.takeIf { mode -> mode in setOf("system", "light", "dark") } ?: "system" }

    val selectedThemePreset: Flow<ThemePreset> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { ThemePreset.fromId(it[keyThemePreset]) }

    val themePreferences: Flow<ThemePreferences> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { prefs ->
            ThemePreferences(
                preset = ThemePreset.fromId(prefs[keyThemePreset]),
                appearanceMode = AppearanceMode.fromCode(prefs[keyTheme])
            )
        }

    suspend fun setTheme(mode: String) {
        require(mode in setOf("system", "light", "dark"))
        dataStore.edit { it[keyTheme] = mode }
    }

    suspend fun setThemePreset(preset: ThemePreset) {
        dataStore.edit { it[keyThemePreset] = preset.id }
    }

    suspend fun setThemePreferences(preset: ThemePreset, mode: AppearanceMode) {
        dataStore.edit {
            it[keyThemePreset] = preset.id
            it[keyTheme] = mode.code
        }
    }

    suspend fun resetThemeToDefault() {
        dataStore.edit {
            it[keyThemePreset] = ThemePreset.ROYAL_PURPLE.id
            it[keyTheme] = AppearanceMode.SYSTEM.code
        }
    }

    private val keyLanguage = stringPreferencesKey("app_language")
    private val keyCurrency = stringPreferencesKey("app_currency")
    private val keyProfilePhotoUri = stringPreferencesKey("profile_photo_uri")
    private val keyCompanyLogoPath = stringPreferencesKey("company_logo_path")
    private val keyUserName = stringPreferencesKey("user_profile_name")
    private val keyUserRole = stringPreferencesKey("user_role")

    // UDRE PDF Appearance Keys (no color theme key — synchronized automatically from ThemePreset)
    private val keyPdfLayoutDensity = stringPreferencesKey("pdf_layout_density")
    private val keyPdfDocumentLanguage = stringPreferencesKey("pdf_document_language")
    private val keyPdfLanguageExplicit = booleanPreferencesKey("pdf_language_explicit")
    private val keyPdfShowCompanyLogo = booleanPreferencesKey("pdf_show_company_logo")
    private val keyPdfShowProductThumbnails = booleanPreferencesKey("pdf_show_product_thumbnails")
    private val keyPdfShowQrBarcodes = booleanPreferencesKey("pdf_show_qr_barcodes")
    private val keyPdfShowSignatureArea = booleanPreferencesKey("pdf_show_signature_area")
    private val keyPdfShowNotesSection = booleanPreferencesKey("pdf_show_notes_section")

    // Security & App Lock Keys
    private val keyAppLockEnabled = booleanPreferencesKey("app_lock_enabled")
    private val keyPinCodeHash = stringPreferencesKey("pin_code_hash")
    private val keyPinSalt = stringPreferencesKey("pin_salt")
    private val keyBiometricEnabled = booleanPreferencesKey("biometric_enabled")

    // Automatic Friday Backup Keys
    private val keyFridayAutoBackup = booleanPreferencesKey("friday_auto_backup_enabled")
    private val keyLastAutoBackupTime = longPreferencesKey("last_auto_backup_time")
    private val keyBackupFolderUri = stringPreferencesKey("backup_folder_uri")
    private val keyBackupPassphrase = stringPreferencesKey("backup_passphrase")

    val pdfAppearancePreferences: Flow<PdfAppearancePreferences> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { prefs ->
            val appLang = AppLanguage.fromCode(prefs[keyLanguage] ?: "bn")
            val hasExplicitLang = prefs[keyPdfLanguageExplicit] ?: false
            val resolvedDocLang = if (hasExplicitLang) {
                PdfDocumentLanguage.fromCode(
                    prefs[keyPdfDocumentLanguage],
                    fallback = PdfDocumentLanguage.fromAppLanguage(appLang)
                )
            } else {
                PdfDocumentLanguage.fromAppLanguage(appLang)
            }
            PdfAppearancePreferences(
                layoutDensity = PdfLayoutDensity.fromCode(prefs[keyPdfLayoutDensity]),
                documentLanguage = resolvedDocLang,
                hasExplicitLanguageOverride = hasExplicitLang,
                showCompanyLogo = prefs[keyPdfShowCompanyLogo] ?: true,
                showProductThumbnails = prefs[keyPdfShowProductThumbnails] ?: true,
                showQrAndBarcodes = prefs[keyPdfShowQrBarcodes] ?: true,
                showSignatureArea = prefs[keyPdfShowSignatureArea] ?: true,
                showNotesSection = prefs[keyPdfShowNotesSection] ?: true
            )
        }

    val isAppLockEnabled: Flow<Boolean> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[keyAppLockEnabled] ?: false }

    val pinCodeHash: Flow<String?> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[keyPinCodeHash] }

    val pinSalt: Flow<String?> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[keyPinSalt] }

    val isBiometricEnabled: Flow<Boolean> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[keyBiometricEnabled] ?: false }

    val isFridayAutoBackupEnabled: Flow<Boolean> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[keyFridayAutoBackup] ?: true }

    val lastAutoBackupTime: Flow<Long?> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[keyLastAutoBackupTime] }

    val backupFolderUri: Flow<String?> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[keyBackupFolderUri] }

    val backupPassphrase: Flow<String?> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[keyBackupPassphrase] }

    val selectedUserRole: Flow<com.pocketdev.advance_erp.core.security.UserRole> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val code = preferences[keyUserRole] ?: com.pocketdev.advance_erp.core.security.UserRole.OWNER_ADMIN.code
            com.pocketdev.advance_erp.core.security.UserRole.fromCode(code)
        }

    val selectedLanguage: Flow<AppLanguage> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val code = preferences[keyLanguage] ?: "bn"
            AppLanguage.fromCode(code)
        }

    val selectedCurrency: Flow<CurrencyCode> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val code = preferences[keyCurrency] ?: "BDT"
            CurrencyCode.fromCode(code)
        }

    val profilePhotoUri: Flow<String?> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[keyProfilePhotoUri]
        }

    val companyLogoPath: Flow<String?> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[keyCompanyLogoPath]
        }

    val userName: Flow<String?> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[keyUserName]
        }

    suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { preferences ->
            preferences[keyLanguage] = language.code
        }
    }

    suspend fun setCurrency(currency: CurrencyCode) {
        dataStore.edit { preferences ->
            preferences[keyCurrency] = currency.code
        }
    }

    suspend fun setProfilePhotoUri(uri: String?) {
        dataStore.edit { preferences ->
            if (uri != null) {
                preferences[keyProfilePhotoUri] = uri
            } else {
                preferences.remove(keyProfilePhotoUri)
            }
        }
    }

    suspend fun setCompanyLogoPath(path: String?) {
        dataStore.edit { preferences ->
            if (path != null) {
                preferences[keyCompanyLogoPath] = path
            } else {
                preferences.remove(keyCompanyLogoPath)
            }
        }
    }

    suspend fun setUserName(name: String?) {
        dataStore.edit { preferences ->
            if (!name.isNullOrBlank()) {
                preferences[keyUserName] = name
            } else {
                preferences.remove(keyUserName)
            }
        }
    }

    suspend fun setUserRole(role: com.pocketdev.advance_erp.core.security.UserRole) {
        dataStore.edit { preferences ->
            preferences[keyUserRole] = role.code
        }
    }

    suspend fun setAppLock(enabled: Boolean, pinHash: String? = null, salt: String? = null) {
        dataStore.edit { preferences ->
            preferences[keyAppLockEnabled] = enabled
            if (pinHash != null && salt != null) {
                preferences[keyPinCodeHash] = pinHash
                preferences[keyPinSalt] = salt
            } else if (!enabled) {
                preferences.remove(keyPinCodeHash)
                preferences.remove(keyPinSalt)
                preferences[keyBiometricEnabled] = false
            }
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[keyBiometricEnabled] = enabled
        }
    }

    suspend fun setFridayAutoBackupEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[keyFridayAutoBackup] = enabled
        }
    }

    suspend fun setLastAutoBackupTime(time: Long) {
        dataStore.edit { preferences ->
            preferences[keyLastAutoBackupTime] = time
        }
    }

    suspend fun setBackupFolderUri(uri: String?) {
        dataStore.edit { preferences ->
            if (!uri.isNullOrBlank()) {
                preferences[keyBackupFolderUri] = uri
            } else {
                preferences.remove(keyBackupFolderUri)
            }
        }
    }

    suspend fun setBackupPassphrase(passphrase: String?) {
        dataStore.edit { preferences ->
            if (!passphrase.isNullOrBlank()) {
                preferences[keyBackupPassphrase] = passphrase.trim()
            } else {
                preferences.remove(keyBackupPassphrase)
            }
        }
    }

    suspend fun updatePdfAppearancePreferences(prefs: PdfAppearancePreferences) {
        dataStore.edit { mutable ->
            mutable[keyPdfLayoutDensity] = prefs.layoutDensity.code
            if (prefs.hasExplicitLanguageOverride) {
                mutable[keyPdfDocumentLanguage] = prefs.documentLanguage.code
                mutable[keyPdfLanguageExplicit] = true
            } else {
                mutable.remove(keyPdfDocumentLanguage)
                mutable[keyPdfLanguageExplicit] = false
            }
            mutable[keyPdfShowCompanyLogo] = prefs.showCompanyLogo
            mutable[keyPdfShowProductThumbnails] = prefs.showProductThumbnails
            mutable[keyPdfShowQrBarcodes] = prefs.showQrAndBarcodes
            mutable[keyPdfShowSignatureArea] = prefs.showSignatureArea
            mutable[keyPdfShowNotesSection] = prefs.showNotesSection
        }
    }

    suspend fun setPdfLayoutDensity(density: PdfLayoutDensity) {
        dataStore.edit { it[keyPdfLayoutDensity] = density.code }
    }

    suspend fun setPdfDocumentLanguage(language: PdfDocumentLanguage) {
        dataStore.edit {
            it[keyPdfDocumentLanguage] = language.code
            it[keyPdfLanguageExplicit] = true
        }
    }

    suspend fun clearPdfDocumentLanguageOverride() {
        dataStore.edit {
            it.remove(keyPdfDocumentLanguage)
            it[keyPdfLanguageExplicit] = false
        }
    }

    suspend fun setPdfShowCompanyLogo(show: Boolean) {
        dataStore.edit { it[keyPdfShowCompanyLogo] = show }
    }

    suspend fun setPdfShowProductThumbnails(show: Boolean) {
        dataStore.edit { it[keyPdfShowProductThumbnails] = show }
    }

    suspend fun setPdfShowQrAndBarcodes(show: Boolean) {
        dataStore.edit { it[keyPdfShowQrBarcodes] = show }
    }

    suspend fun setPdfShowSignatureArea(show: Boolean) {
        dataStore.edit { it[keyPdfShowSignatureArea] = show }
    }

    suspend fun setPdfShowNotesSection(show: Boolean) {
        dataStore.edit { it[keyPdfShowNotesSection] = show }
    }

    suspend fun resetPdfAppearanceToDefault() {
        updatePdfAppearancePreferences(PdfAppearancePreferences.DEFAULT)
    }

    /**
     * Atomically restores portable UI/profile preferences from a validated backup while preserving
     * device-bound security secrets (PIN lock, biometric flag, legacy passphrase) and SAF URIs.
     */
    suspend fun applyRestoredPortablePreferences(
        prefs: PortableBackupPreferences,
        targetFilesDirPath: String,
        restoredDbLogoPath: String?,
        fallbackAvatarPath: String?
    ) {
        fun existingFileOrNull(rawPath: String?): String? {
            val cleaned = rawPath?.trim()?.let {
                if (it.startsWith("file://", ignoreCase = true)) it.substring(7).trim() else it
            }?.takeIf { it.isNotBlank() } ?: return null
            return cleaned.takeIf { File(it).isFile }
        }

        dataStore.edit { mutablePrefs ->
            if (!prefs.legacyMode) {
                prefs.appTheme?.takeIf { it in setOf("system", "light", "dark") }?.let {
                    mutablePrefs[keyTheme] = it
                }
                prefs.themePresetId?.takeIf { it.isNotBlank() }?.let { rawPresetId ->
                    mutablePrefs[keyThemePreset] = ThemePreset.fromId(rawPresetId).id
                }
                prefs.appLanguage?.takeIf { it.isNotBlank() }?.let {
                    mutablePrefs[keyLanguage] = AppLanguage.fromCode(it).code
                }
                prefs.appCurrency?.takeIf { it.isNotBlank() }?.let {
                    mutablePrefs[keyCurrency] = CurrencyCode.fromCode(it).code
                }
                val trimmedUserName = prefs.userName?.trim()?.takeIf { it.isNotBlank() }
                if (trimmedUserName != null) {
                    mutablePrefs[keyUserName] = trimmedUserName
                } else {
                    mutablePrefs.remove(keyUserName)
                }
                prefs.userRole?.takeIf { it.isNotBlank() }?.let {
                    mutablePrefs[keyUserRole] = com.pocketdev.advance_erp.core.security.UserRole.fromCode(it).code
                }
                prefs.fridayAutoBackupEnabled?.let {
                    mutablePrefs[keyFridayAutoBackup] = it
                }
                prefs.pdfLayoutDensity?.takeIf { it.isNotBlank() }?.let {
                    mutablePrefs[keyPdfLayoutDensity] = PdfLayoutDensity.fromCode(it).code
                }
                val rawPdfLang = prefs.pdfDocumentLanguage?.takeIf { it.isNotBlank() }
                if (rawPdfLang != null) {
                    mutablePrefs[keyPdfDocumentLanguage] = PdfDocumentLanguage.fromCode(rawPdfLang).code
                    mutablePrefs[keyPdfLanguageExplicit] = true
                } else {
                    mutablePrefs.remove(keyPdfDocumentLanguage)
                    mutablePrefs[keyPdfLanguageExplicit] = false
                }
                prefs.pdfShowCompanyLogo?.let { mutablePrefs[keyPdfShowCompanyLogo] = it }
                prefs.pdfShowProductThumbnails?.let { mutablePrefs[keyPdfShowProductThumbnails] = it }
                prefs.pdfShowQrBarcodes?.let { mutablePrefs[keyPdfShowQrBarcodes] = it }
                prefs.pdfShowSignatureArea?.let { mutablePrefs[keyPdfShowSignatureArea] = it }
                prefs.pdfShowNotesSection?.let { mutablePrefs[keyPdfShowNotesSection] = it }

                val resolvedProfilePhoto = existingFileOrNull(
                    BackupArchiveContract.anchorManagedRelativePath(
                        prefs.profilePhotoRelativePath,
                        targetFilesDirPath
                    )
                ) ?: existingFileOrNull(fallbackAvatarPath)
                if (resolvedProfilePhoto != null) {
                    mutablePrefs[keyProfilePhotoUri] = resolvedProfilePhoto
                } else {
                    mutablePrefs.remove(keyProfilePhotoUri)
                }

                val resolvedCompanyLogo = existingFileOrNull(
                    BackupArchiveContract.anchorManagedRelativePath(
                        prefs.companyLogoRelativePath,
                        targetFilesDirPath
                    )
                ) ?: existingFileOrNull(restoredDbLogoPath)
                if (resolvedCompanyLogo != null) {
                    mutablePrefs[keyCompanyLogoPath] = resolvedCompanyLogo
                } else {
                    mutablePrefs.remove(keyCompanyLogoPath)
                }
            } else {
                val validDbLogo = existingFileOrNull(restoredDbLogoPath)
                if (validDbLogo != null) {
                    mutablePrefs[keyCompanyLogoPath] = validDbLogo
                } else if (existingFileOrNull(mutablePrefs[keyCompanyLogoPath]) == null) {
                    mutablePrefs.remove(keyCompanyLogoPath)
                }

                if (existingFileOrNull(mutablePrefs[keyProfilePhotoUri]) == null) {
                    val validFallbackAvatar = existingFileOrNull(fallbackAvatarPath)
                    if (validFallbackAvatar != null) {
                        mutablePrefs[keyProfilePhotoUri] = validFallbackAvatar
                    }
                }
            }
        }
    }
}
