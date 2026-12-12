package com.foyer.budget.ui.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.foyer.budget.data.BudgetRepository
import com.foyer.budget.data.MonthSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

data class BudgetsUiState(
    val summary: MonthSummary = MonthSummary(YearMonth.now()),
    /** Plafonds du mois précédent, par intitulé. */
    val previous: Map<Long, Long> = emptyMap(),
) {
    val month get() = summary.month
}

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetsViewModel(private val repo: BudgetRepository) : ViewModel() {

    val uiState: StateFlow<BudgetsUiState> = repo.selectedMonth.flatMapLatest { m ->
        combine(repo.monthSummary(m), repo.budgets(m.minusMonths(1))) { s, prev ->
            BudgetsUiState(s, prev.associate { it.subCategoryId to it.limitCents })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetsUiState())

    private val month get() = uiState.value.month

    fun selectMonth(month: YearMonth) = repo.selectMonth(month)

    fun setLimit(subCategoryId: Long, limitCents: Long?, description: String) = viewModelScope.launch {
        repo.setBudget(subCategoryId, month, limitCents, description)
    }

    fun copyAll(onResult: (Int) -> Unit) = viewModelScope.launch {
        onResult(repo.copyBudgetsFromPreviousMonth(month))
    }

    fun copyCategory(categoryId: Long, onResult: (Int) -> Unit) = viewModelScope.launch {
        onResult(repo.copyCategoryBudgets(categoryId, month))
    }

    fun copySub(subCategoryId: Long, onResult: (Int) -> Unit) = viewModelScope.launch {
        onResult(repo.copyBudgetsFromPreviousMonth(month) { it == subCategoryId })
    }
}
