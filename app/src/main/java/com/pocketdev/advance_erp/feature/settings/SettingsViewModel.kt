package com.pocketdev.advance_erp.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketdev.advance_erp.core.datastore.UserPreferencesRepository
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.pdf.udre.PdfAppearancePreferences
import com.pocketdev.advance_erp.core.security.BiometricHelper
import com.pocketdev.advance_erp.core.security.PinSecurityHelper
import com.pocketdev.advance_erp.core.security.UserRole
import com.pocketdev.advance_erp.core.theme.ThemePreset
import com.pocketdev.advance_erp.core.worker.FridayBackupScheduler
import com.pocketdev.advance_erp.data.entity.BackupRecord
import com.pocketdev.advance_erp.data.entity.BusinessProfile
import com.pocketdev.advance_erp.domain.model.DataClearImpactPreview
import com.pocketdev.advance_erp.domain.model.DataClearModule
import com.pocketdev.advance_erp.domain.model.SelectiveDataClearRequest
import com.pocketdev.advance_erp.domain.repository.BackupRepository
import com.pocketdev.advance_erp.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class SettingsUiState(
    val themeMode: String = "system",
    val language: AppLanguage = AppLanguage.BANGLA,
    val currency: CurrencyCode = CurrencyCode.BDT,
    val profile: BusinessProfile? = null,
    val companyLogoPath: String? = null,
    val isAppLockEnabled: Boolean = false,
    val pinCodeHash: String? = null,
    val pinSalt: String? = null,
    val isBiometricEnabled: Boolean = false,
    val isBiometricSupported: Boolean = false,
    val isFridayAutoBackupEnabled: Boolean = true,
    val lastAutoBackupTime: Long? = null,
    val backupFolderUri: String? = null,
    val backupRecords: List<BackupRecord> = emptyList(),
    val userMessage: String? = null,
    val userRole: UserRole = UserRole.OWNER_ADMIN,
    val dataClearPreview: DataClearImpactPreview? = null,
    val activeThemePreset: ThemePreset = ThemePreset.ROYAL_PURPLE,
    val pdfAppearance: PdfAppearancePreferences = PdfAppearancePreferences.DEFAULT
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val backupRepository: BackupRepository
) : ViewModel() {

    private val _userMessage = MutableStateFlow<String?>(null)
    private val _dataClearPreview = MutableStateFlow<DataClearImpactPreview?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.selectedLanguage,
        preferencesRepository.selectedCurrency,
        settingsRepository.getBusinessProfile(),
        preferencesRepository.companyLogoPath,
        preferencesRepository.isAppLockEnabled,
        preferencesRepository.pinCodeHash,
        preferencesRepository.pinSalt,
        preferencesRepository.isBiometricEnabled,
        preferencesRepository.isFridayAutoBackupEnabled,
        preferencesRepository.lastAutoBackupTime,
        preferencesRepository.backupFolderUri,
        backupRepository.getAllBackupRecords(),
        _userMessage,
        preferencesRepository.selectedTheme,
        preferencesRepository.selectedUserRole,
        _dataClearPreview,
        preferencesRepository.selectedThemePreset,
        preferencesRepository.pdfAppearancePreferences
    ) { args: Array<Any?> ->
        val profile = args[2] as? BusinessProfile
        val prefLogoPath = args[3] as? String
        val effectiveLogoPath = prefLogoPath ?: profile?.logoPath
        SettingsUiState(
            themeMode = args[13] as String,
            language = args[0] as AppLanguage,
            currency = args[1] as CurrencyCode,
            profile = profile?.copy(logoPath = effectiveLogoPath) ?: profile,
            companyLogoPath = effectiveLogoPath,
            isAppLockEnabled = args[4] as Boolean,
            pinCodeHash = args[5] as? String,
            pinSalt = args[6] as? String,
            isBiometricEnabled = args[7] as Boolean,
            isBiometricSupported = BiometricHelper.isBiometricAvailable(context),
            isFridayAutoBackupEnabled = args[8] as Boolean,
            lastAutoBackupTime = args[9] as? Long,
            backupFolderUri = args[10] as? String,
            backupRecords = (args[11] as? List<*>)?.filterIsInstance<BackupRecord>() ?: emptyList(),
            userMessage = args[12] as? String,
            userRole = (args[14] as? UserRole) ?: UserRole.OWNER_ADMIN,
            dataClearPreview = args[15] as? DataClearImpactPreview,
            activeThemePreset = (args[16] as? ThemePreset) ?: ThemePreset.ROYAL_PURPLE,
            pdfAppearance = (args[17] as? PdfAppearancePreferences) ?: PdfAppearancePreferences.DEFAULT
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState(isBiometricSupported = BiometricHelper.isBiometricAvailable(context))
    )

    fun onThemeSelected(mode: String) {
        viewModelScope.launch { preferencesRepository.setTheme(mode) }
    }

    fun onLanguageSelected(language: AppLanguage) {
        viewModelScope.launch {
            settingsRepository.updateLanguage(language)
            _userMessage.value = "Language changed to ${language.displayName}"
        }
    }

    fun onCurrencySelected(currency: CurrencyCode) {
        viewModelScope.launch {
            settingsRepository.updateCurrency(currency)
            _userMessage.value = "Currency updated to ${currency.code}"
        }
    }

    fun updateProfile(
        name: String,
        taxNumber: String?,
        phone: String,
        email: String?,
        address: String,
        website: String? = uiState.value.profile?.website,
        tagline: String? = uiState.value.profile?.tagline
    ) {
        viewModelScope.launch {
            val currentLogo = uiState.value.companyLogoPath ?: uiState.value.profile?.logoPath
            val updated = BusinessProfile(
                id = "default_profile",
                companyName = name.trim(),
                taxNumber = taxNumber?.trim()?.ifBlank { null },
                phone = phone.trim(),
                email = email?.trim()?.ifBlank { null },
                address = address.trim(),
                website = website?.trim()?.ifBlank { null },
                tagline = tagline?.trim()?.ifBlank { null },
                defaultCurrency = uiState.value.currency.code,
                logoPath = currentLogo,
                updatedAt = System.currentTimeMillis()
            )
            settingsRepository.updateBusinessProfile(updated)
            _userMessage.value = "Business profile saved"
        }
    }

    fun updateCompanyLogo(logoPath: String?) {
        viewModelScope.launch {
            preferencesRepository.setCompanyLogoPath(logoPath)
            val profile = uiState.value.profile
            if (profile != null) {
                settingsRepository.updateBusinessProfile(profile.copy(logoPath = logoPath))
            }
            _userMessage.value = if (logoPath != null) "কোম্পানি লোগো সংরক্ষিত হয়েছে।" else "কোম্পানি লোগো সরানো হয়েছে।"
        }
    }

    fun setAppLock(pin: String) {
        viewModelScope.launch {
            val salt = PinSecurityHelper.generateSalt()
            val hash = PinSecurityHelper.hashPin(pin, salt)
            preferencesRepository.setAppLock(enabled = true, pinHash = hash, salt = salt)
            _userMessage.value = "নিরাপত্তা পিন কোড সফলভাবে সেট করা হয়েছে।"
        }
    }

    fun changePin(newPin: String) {
        viewModelScope.launch {
            val salt = PinSecurityHelper.generateSalt()
            val hash = PinSecurityHelper.hashPin(newPin, salt)
            preferencesRepository.setAppLock(enabled = true, pinHash = hash, salt = salt)
            _userMessage.value = "পিন কোড সফলভাবে পরিবর্তন করা হয়েছে।"
        }
    }

    fun disableAppLock() {
        viewModelScope.launch {
            preferencesRepository.setAppLock(enabled = false)
            _userMessage.value = "অ্যাপ নিরাপত্তা লক নিষ্ক্রিয় করা হয়েছে।"
        }
    }

    fun toggleBiometric(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBiometricEnabled(enabled)
            _userMessage.value = if (enabled) "ফিঙ্গারপ্রিন্ট আনলক সক্রিয় করা হয়েছে।" else "ফিঙ্গারপ্রিন্ট আনলক নিষ্ক্রিয় করা হয়েছে।"
        }
    }

    fun toggleFridayAutoBackup(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setFridayAutoBackupEnabled(enabled)
            if (enabled) {
                FridayBackupScheduler.schedule(context)
                _userMessage.value = "প্রতি শুক্রবারের স্বয়ংক্রিয় ব্যাকআপ সক্রিয় করা হয়েছে।"
            } else {
                FridayBackupScheduler.cancel(context)
                _userMessage.value = "স্বয়ংক্রিয় ব্যাকআপ বন্ধ করা হয়েছে।"
            }
        }
    }

    fun setBackupFolderUri(uri: Uri?) {
        viewModelScope.launch {
            if (uri != null) {
                try {
                    val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    context.contentResolver.takePersistableUriPermission(uri, flags)
                } catch (_: Exception) {
                }
                preferencesRepository.setBackupFolderUri(uri.toString())
                _userMessage.value = "ব্যাকআপ ফোল্ডার সফলভাবে নির্বাচন করা হয়েছে! এখন থেকে শুক্রবারের অটো ব্যাকআপ ও ম্যানুয়াল ব্যাকআপ এই ফোল্ডারে সেভ হবে।"
            } else {
                preferencesRepository.setBackupFolderUri(null)
                _userMessage.value = "ডিফল্ট ব্যাকআপ ফোল্ডার (Downloads/AdvanceERP_Backups) সেট করা হয়েছে।"
            }
        }
    }



    fun createInstantBackup(onFinished: () -> Unit) {
        viewModelScope.launch {
            try {
                val record = backupRepository.createBackup(
                    isAutomatic = false,
                    notes = "Settings Manual Backup"
                )
                _userMessage.value = "ব্যাকআপ সফল: ${record.fileName}"
            } catch (e: Exception) {
                _userMessage.value = "ব্যাকআপ তৈরি ব্যর্থ হয়েছে: ${e.localizedMessage}"
            } finally {
                onFinished()
            }
        }
    }

    fun restoreBackup(file: File) {
        viewModelScope.launch {
            try {
                val res = backupRepository.restoreBackup(file)
                if (res.isSuccess) {
                    _userMessage.value = "রিস্টোর প্রস্তুত। প্রয়োগ করতে অ্যাপ বন্ধ করে পুনরায় খুলুন।"
                } else {
                    _userMessage.value = "রিস্টোর ব্যর্থ: ${res.exceptionOrNull()?.message}"
                }
            } catch (e: Exception) {
                _userMessage.value = "রিস্টোর ব্যর্থ: ${e.localizedMessage}"
            }
        }
    }

    fun restoreFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val res = backupRepository.restoreFromUri(context, uri)
                if (res.isSuccess) {
                    _userMessage.value = "ব্যাকআপ যাচাই সম্পন্ন। রিস্টোর প্রয়োগ করতে অ্যাপ বন্ধ করে পুনরায় খুলুন।"
                } else {
                    _userMessage.value = "রিস্টোর ব্যর্থ: ${res.exceptionOrNull()?.message}"
                }
            } catch (e: Exception) {
                _userMessage.value = "রিস্টোর ত্রুটি: ${e.localizedMessage}"
            }
        }
    }

    fun shareBackup(file: File) {
        viewModelScope.launch {
            try {
                backupRepository.shareBackup(context, file)
            } catch (e: Exception) {
                _userMessage.value = "ফাইল শেয়ার ত্রুটি: ${e.localizedMessage}"
            }
        }
    }

    fun deleteBackup(recordId: String) {
        viewModelScope.launch {
            val deleted = backupRepository.deleteBackup(recordId)
            if (deleted) {
                _userMessage.value = "ব্যাকআপ ফাইল মুছে ফেলা হয়েছে।"
            }
        }
    }

    fun resetTestDataKeepProductsAndContacts(onFinished: () -> Unit) {
        viewModelScope.launch {
            val isBn = uiState.value.language == AppLanguage.BANGLA
            try {
                val res = backupRepository.resetTestTransactionsKeepMasters()
                if (res.isSuccess) {
                    _userMessage.value = if (isBn) {
                        "সকল প্রোডাক্ট, ছবি, কাস্টমার ও সাপ্লায়ার অক্ষত রেখে বাকি সব টেস্ট লেনদেন ও স্টক (০) ক্লিয়ার করা হয়েছে!"
                    } else {
                        "Cleared all test transactions and reset stock to 0 while keeping products, photos, and contacts!"
                    }
                } else {
                    _userMessage.value = if (isBn) {
                        "টেস্ট ডাটা রিসেট ব্যর্থ: ${res.exceptionOrNull()?.message}"
                    } else {
                        "Test data reset failed: ${res.exceptionOrNull()?.message}"
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _userMessage.value = if (isBn) {
                    "টেস্ট ডাটা রিসেট ব্যর্থ: ${e.localizedMessage}"
                } else {
                    "Test data reset failed: ${e.localizedMessage}"
                }
            } finally {
                onFinished()
            }
        }
    }

    fun refreshDataClearPreview() {
        viewModelScope.launch {
            _dataClearPreview.value = runCatching { backupRepository.getDataClearImpactPreview() }.getOrNull()
        }
    }

    fun executeSelectiveDataClear(
        selectedModules: Set<DataClearModule>,
        createSafetyBackup: Boolean,
        onFinished: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val state = uiState.value
            val isBn = state.language == AppLanguage.BANGLA
            var success = false
            try {
                val res = backupRepository.executeSelectiveDataClear(
                    SelectiveDataClearRequest(
                        selectedModules = selectedModules,
                        createSafetyBackup = createSafetyBackup,
                        operatorRole = state.userRole
                    )
                )
                if (res.isSuccess) {
                    success = true
                    val outcome = res.getOrThrow()
                    val backupNote = outcome.safetyBackupFileName?.let { fileName ->
                        if (isBn) "\nসেফটি ব্যাকআপ: $fileName" else "\nSafety backup: $fileName"
                    }.orEmpty()
                    _userMessage.value = (if (isBn) outcome.summaryBn else outcome.summaryEn) + backupNote
                    _dataClearPreview.value = runCatching { backupRepository.getDataClearImpactPreview() }.getOrNull()
                } else {
                    _userMessage.value = if (isBn) {
                        "মডিউল রিসেট ব্যর্থ: ${res.exceptionOrNull()?.message}"
                    } else {
                        "Selective reset failed: ${res.exceptionOrNull()?.message}"
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _userMessage.value = if (isBn) {
                    "মডিউল রিসেট ব্যর্থ: ${e.localizedMessage}"
                } else {
                    "Selective reset failed: ${e.localizedMessage}"
                }
            } finally {
                onFinished(success)
            }
        }
    }

    fun clearMessage() {
        _userMessage.value = null
    }
}
