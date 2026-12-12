package com.foyer.budget.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.foyer.budget.data.BudgetRepository
import com.foyer.budget.data.MonthSummary
import com.foyer.budget.data.SavingsOverview
import com.foyer.budget.data.toYearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth

data class MonthRow(
    val month: YearMonth,
    val incomeCents: Long = 0,
    val expenseCents: Long = 0,
    val preConsumedCents: Long = 0,
) {
    val balanceCents get() = incomeCents - expenseCents
}

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(private val repo: BudgetRepository) : ViewModel() {

    /** Mois affiché en mode « Par mois » (partagé avec les autres écrans). */
    val month: StateFlow<YearMonth> = repo.selectedMonth
    fun selectMonth(m: YearMonth) = repo.selectMonth(m)

    val monthSummary: StateFlow<MonthSummary> = repo.selectedMonth
        .flatMapLatest { repo.monthSummary(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthSummary(repo.selectedMonth.value))

    val savings: StateFlow<SavingsOverview> = repo.savings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SavingsOverview())

    /** Tous les mois, du premier mois avec des données jusqu'au plus récent (sans trou). */
    val months: StateFlow<List<MonthRow>> = repo.monthlyTotals().map { totals ->
        val byMonth = totals.associateBy { it.month.toYearMonth() }
        if (byMonth.isEmpty()) return@map emptyList()
        val first = byMonth.keys.min()
        val last = maxOf(byMonth.keys.max(), YearMonth.now())
        generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= last }.map { m ->
            byMonth[m]?.let { MonthRow(m, it.incomeCents, it.expenseCents, it.preConsumedCents) } ?: MonthRow(m)
        }.toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
