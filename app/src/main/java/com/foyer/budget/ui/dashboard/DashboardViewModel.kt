package com.foyer.budget.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.foyer.budget.data.BudgetRepository
import com.foyer.budget.data.MonthSummary
import com.foyer.budget.data.SavingsOverview
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(private val repo: BudgetRepository) : ViewModel() {

    val summary: StateFlow<MonthSummary> = repo.selectedMonth
        .flatMapLatest { repo.monthSummary(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthSummary(YearMonth.now()))

    val savings: StateFlow<SavingsOverview> = repo.savings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SavingsOverview())

    /** Amounts of the balance card hidden (eye button). */
    val hideAmounts: StateFlow<Boolean> = repo.settings.hideHomeAmounts

    fun toggleHideAmounts() = repo.settings.setHideHomeAmounts(!hideAmounts.value)

    fun selectMonth(month: YearMonth) = repo.selectMonth(month)
}
