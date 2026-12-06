package com.pocketdev.advance_erp.feature.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketdev.advance_erp.core.datastore.UserPreferencesRepository
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.model.CurrencyCode
import com.pocketdev.advance_erp.core.model.Money
import com.pocketdev.advance_erp.core.pdf.CentralizedPdfEngine
import com.pocketdev.advance_erp.core.pdf.CentralizedPdfReportRegistry
import com.pocketdev.advance_erp.data.dao.BusinessProfileDao
import com.pocketdev.advance_erp.domain.repository.DashboardRepository
import com.pocketdev.advance_erp.domain.repository.DashboardSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar
import javax.inject.Inject

data class DashboardUiState(
    val summary: DashboardSummary? = null,
    val selectedDateMillis: Long = System.currentTimeMillis(),
    val selectedEndDateMillis: Long = selectedDateMillis,
    val isCustomRange: Boolean = false,
    val language: AppLanguage = AppLanguage.BANGLA,
    val currency: CurrencyCode = CurrencyCode.BDT,
    val generatedPdf: File? = null,
    val generatedPdfTitle: String = "",
    val canViewProfit: Boolean = true,
    val isLoading: Boolean = true,
    val companyName: String = "My Business"
)

private data class DashboardDateSelection(
    val startMillis: Long,
    val endMillis: Long,
    val isCustomRange: Boolean = false
)

internal fun maskDashboardSummaryForRole(
    rawSummary: DashboardSummary,
    canViewProfit: Boolean,
    currency: CurrencyCode
): DashboardSummary {
    if (canViewProfit) return rawSummary
    return rawSummary.copy(
        grossProfit = Money.ofMinor(0L, currency),
        netProfit = Money.ofMinor(0L, currency),
        dateWiseMetrics = rawSummary.dateWiseMetrics?.copy(dailyGrossProfit = Money.ofMinor(0L, currency)),
        monthlyMetrics = rawSummary.monthlyMetrics?.copy(netProfit = Money.ofMinor(0L, currency))
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val dashboardRepository: DashboardRepository,
    private val businessProfileDao: BusinessProfileDao,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _dateSelection = MutableStateFlow(
        System.currentTimeMillis().let { DashboardDateSelection(it, it, isCustomRange = false) }
    )
    private val _generatedPdf = MutableStateFlow<File?>(null)
    private val _generatedPdfTitle = MutableStateFlow("")

    init {
        viewModelScope.launch {
            combine(
                preferencesRepository.selectedThemePreset,
                preferencesRepository.selectedLanguage,
                preferencesRepository.pdfAppearancePreferences
            ) { t, l, p -> Triple(t, l, p) }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    _generatedPdf.value = null
                    _generatedPdfTitle.value = ""
                }
        }
    }

    private val _streamA = _dateSelection.flatMapLatest { sel ->
        if (sel.isCustomRange) {
            dashboardRepository.getDashboardSummaryForRange(sel.startMillis, sel.endMillis)
        } else {
            dashboardRepository.getDashboardSummaryForDate(sel.startMillis)
        }
    }

    private val _streamB = combine(
        preferencesRepository.selectedLanguage,
        preferencesRepository.selectedCurrency,
        preferencesRepository.selectedUserRole,
        _generatedPdf,
        _generatedPdfTitle
    ) { lang, curr, role, pdf, title ->
        listOf(lang, curr, role, pdf, title)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        _streamA,
        _dateSelection,
        _streamB,
        businessProfileDao.getProfile().onStart { emit(null) }
    ) { rawSummary, dateSel, extra, businessProfile ->
        val lang = extra[0] as AppLanguage
        val curr = extra[1] as CurrencyCode
        val role = extra[2] as com.pocketdev.advance_erp.core.security.UserRole
        val pdf = extra[3] as? File
        val title = extra[4] as String

        val canViewProfit = com.pocketdev.advance_erp.core.security.SecurityManager.canViewProfit(role)
        val safeSummary = maskDashboardSummaryForRole(
            rawSummary = rawSummary,
            canViewProfit = canViewProfit,
            currency = curr
        )

        DashboardUiState(
            summary = safeSummary,
            selectedDateMillis = dateSel.startMillis,
            selectedEndDateMillis = dateSel.endMillis,
            isCustomRange = dateSel.isCustomRange,
            language = lang,
            currency = curr,
            generatedPdf = pdf,
            generatedPdfTitle = title,
            canViewProfit = canViewProfit,
            isLoading = false,
            companyName = businessProfile?.companyName?.ifBlank { null } ?: "My Business"
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState(isLoading = true)
    )

    fun selectDate(millis: Long) {
        _dateSelection.value = DashboardDateSelection(millis, millis, isCustomRange = false)
    }

    fun selectDateRange(startMillis: Long, endMillis: Long) {
        val s = minOf(startMillis, endMillis)
        val e = maxOf(startMillis, endMillis)
        _dateSelection.value = DashboardDateSelection(s, e, isCustomRange = true)
    }

    fun selectPreviousDay() {
        val cal = Calendar.getInstance().apply {
            timeInMillis = _dateSelection.value.startMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val day = cal.timeInMillis
        _dateSelection.value = DashboardDateSelection(day, day, isCustomRange = false)
    }

    fun selectNextDay() {
        val cal = Calendar.getInstance().apply {
            timeInMillis = _dateSelection.value.startMillis
            add(Calendar.DAY_OF_YEAR, 1)
        }
        val day = cal.timeInMillis
        _dateSelection.value = DashboardDateSelection(day, day, isCustomRange = false)
    }

    fun selectToday() {
        val now = System.currentTimeMillis()
        _dateSelection.value = DashboardDateSelection(now, now, isCustomRange = false)
    }

    fun clearGeneratedPdf() {
        _generatedPdf.value = null
        _generatedPdfTitle.value = ""
    }

    fun generateDailySnapshotPdf(context: Context) {
        viewModelScope.launch {
            val currentState = uiState.value
            val summary = currentState.summary ?: return@launch
            val metrics = summary.dateWiseMetrics
            val closing = summary.closingBalances
            val profile = businessProfileDao.getProfile().first()
            val isBangla = currentState.language == AppLanguage.BANGLA

            val report = CentralizedPdfReportRegistry.buildDailyBusinessSnapshotReport(
                dateMillis = currentState.selectedDateMillis,
                totalSalesMinor = metrics?.totalSales?.minorUnits ?: summary.todaysSales.minorUnits,
                totalPurchasesMinor = metrics?.totalPurchases?.minorUnits ?: 0L,
                totalCollectionsMinor = metrics?.totalCollections?.minorUnits ?: 0L,
                totalPaymentsMinor = metrics?.totalPayments?.minorUnits ?: 0L,
                totalExpensesMinor = metrics?.totalExpenses?.minorUnits ?: summary.totalExpenses.minorUnits,
                netCashFlowMinor = metrics?.netCashFlow?.minorUnits ?: 0L,
                dailyProfitMinor = if (currentState.canViewProfit) {
                    metrics?.dailyGrossProfit?.minorUnits ?: summary.grossProfit.minorUnits
                } else {
                    0L
                },
                closingCashBankMinor = closing?.closingCashBank?.minorUnits ?: summary.totalCashBank.minorUnits,
                closingArMinor = closing?.customerOutstanding?.minorUnits ?: summary.totalReceivable.minorUnits,
                closingApMinor = closing?.supplierOutstanding?.minorUnits ?: summary.totalPayable.minorUnits,
                closingInventoryMinor = closing?.inventoryValuation?.minorUnits ?: summary.stockValuation.minorUnits,
                isBangla = isBangla,
                includeProfit = currentState.canViewProfit,
                endDateMillis = if (currentState.isCustomRange) currentState.selectedEndDateMillis else null
            )

            val file = CentralizedPdfEngine.generatePdf(context, report, profile)
            _generatedPdfTitle.value = if (currentState.isCustomRange) {
                if (isBangla) "নির্ধারিত সময়ের ব্যবসায়িক চিত্র" else "Range Business Snapshot"
            } else {
                if (isBangla) "দৈনিক ব্যবসায়িক চিত্র প্রতিবেদন" else "Daily Business Snapshot"
            }
            _generatedPdf.value = file
        }
    }

    fun generateMonthlyPerformancePdf(context: Context) {
        viewModelScope.launch {
            val currentState = uiState.value
            val summary = currentState.summary ?: return@launch
            val profile = businessProfileDao.getProfile().first()
            val isBangla = currentState.language == AppLanguage.BANGLA

            val monthFormat = SimpleDateFormat(
                "MMMM yyyy",
                if (isBangla) Locale("bn", "BD") else Locale.US
            )
            val monthName = monthFormat.format(Date(currentState.selectedDateMillis))
            val monthMetrics = summary.monthlyMetrics ?: return@launch

            val report = CentralizedPdfReportRegistry.buildMonthlyPerformanceReport(
                monthName = monthName,
                salesMinor = monthMetrics.totalSales.minorUnits,
                purchasesMinor = monthMetrics.totalPurchases.minorUnits,
                collectionsMinor = monthMetrics.totalCollections.minorUnits,
                expensesMinor = monthMetrics.totalExpenses.minorUnits,
                netProfitMinor = if (currentState.canViewProfit) monthMetrics.netProfit.minorUnits else 0L,
                isBangla = isBangla,
                includeProfit = currentState.canViewProfit
            )

            val file = CentralizedPdfEngine.generatePdf(context, report, profile)
            _generatedPdfTitle.value = if (isBangla) "মাসিক পারফরম্যান্স রিপোর্ট" else "Monthly Performance Report"
            _generatedPdf.value = file
        }
    }
}
