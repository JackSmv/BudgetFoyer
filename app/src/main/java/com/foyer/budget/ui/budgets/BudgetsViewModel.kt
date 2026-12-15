package com.foyer.budget.ui.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.foyer.budget.data.BudgetRepository
import com.foyer.budget.data.MonthSummary
import com.foyer.budget.data.SubCategory
import com.foyer.budget.data.Transaction
import com.foyer.budget.data.TransactionType
import com.foyer.budget.data.key
import com.foyer.budget.data.yearMonth
import com.foyer.budget.ui.transactions.defaultDateFor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.foyer.budget.data.BudgetFocus
import com.foyer.budget.data.BudgetSort
import com.foyer.budget.data.BudgetSection
import com.foyer.budget.data.CapMode
import com.foyer.budget.data.CopyResult
import com.foyer.budget.data.SectionCap
import com.foyer.budget.data.ReminderSettings
import java.time.LocalDate
import java.time.YearMonth

data class BudgetsUiState(
    val summary: MonthSummary = MonthSummary(YearMonth.now()),
    /** Previous month's limits, per sub-category. */
    val previous: Map<Long, Long> = emptyMap(),
    /** Caps of the sections for the displayed month. */
    val caps: Map<BudgetSection, SectionCap> = emptyMap(),
) {
    val month get() = summary.month

    /** Cap of [section] in cents for the displayed month (null: no cap). */
    fun capCents(section: BudgetSection): Long? = caps[section]?.capCents(summary.incomeCents)
}

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetsViewModel(private val repo: BudgetRepository) : ViewModel() {

    val uiState: StateFlow<BudgetsUiState> = repo.selectedMonth.flatMapLatest { m ->
        combine(repo.monthSummary(m), repo.budgets(m.minusMonths(1)), repo.sectionCaps(m)) { s, prev, caps ->
            BudgetsUiState(s, prev.associate { it.subCategoryId to it.limitCents }, caps.associateBy { it.section })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetsUiState())

    private val month get() = uiState.value.month

    fun selectMonth(month: YearMonth) = repo.selectMonth(month)

    fun setLimit(
        subCategoryId: Long,
        limitCents: Long?,
        description: String,
        unitPriceCents: Long? = null,
        quantity: Double? = null,
        dueDate: LocalDate? = null,
    ) = viewModelScope.launch {
        repo.setBudget(subCategoryId, month, limitCents, description, unitPriceCents, quantity, dueDate)
    }

    /** Budget to scroll to and highlight (opened from a due-date reminder). */
    val focus: StateFlow<BudgetFocus?> = repo.budgetFocus

    fun clearFocus() = repo.clearBudgetFocus()

    /** Order of the allocated budgets (local preference). */
    val sort: StateFlow<Map<BudgetSection, BudgetSort>> = repo.settings.budgetSort

    fun setSort(section: BudgetSection, sort: BudgetSort) = repo.settings.setBudgetSort(section, sort)

    fun setSectionCap(section: BudgetSection, mode: CapMode, amountCents: Long?, percent: Double?) = viewModelScope.launch {
        repo.setSectionCap(month, section, mode, amountCents, percent)
    }

    fun removeSectionCap(section: BudgetSection) = viewModelScope.launch { repo.removeSectionCap(month, section) }

    /** Due-date reminders enabled and how many days ahead (to color the due dates). */
    val reminders: StateFlow<ReminderSettings> = repo.settings.reminders

    /**
     * Records an income received for the displayed budget month: a posted income operation
     * on [categoryId] / [subCategoryId], dated [date] (this month, or the previous one for an early salary).
     */
    fun addIncome(categoryId: Long, subCategoryId: Long?, amountCents: Long, date: LocalDate, note: String) = viewModelScope.launch {
        if (amountCents <= 0) return@launch
        repo.saveTransaction(
            Transaction(
                amountCents = amountCents, type = TransactionType.INCOME,
                categoryId = categoryId, subCategoryId = subCategoryId, memberId = null,
                date = date, budgetMonth = month.key(),
                note = note.trim(),
            )
        )
    }

    /**
     * Sends a posted expense of [amountCents] directly to the transactions
     * on the sub-category (its remaining allocation), dated like a new entry in the displayed month.
     */
    fun sendToOperations(sub: SubCategory, amountCents: Long, note: String) = viewModelScope.launch {
        if (amountCents <= 0) return@launch
        val m = month
        val date = defaultDateFor(m)
        repo.saveTransaction(
            Transaction(
                amountCents = amountCents, type = TransactionType.EXPENSE,
                categoryId = sub.categoryId, subCategoryId = sub.id, memberId = null,
                date = date, budgetMonth = m.key(),
                preConsumed = date.yearMonth != m,
                note = note.trim(),
            )
        )
    }

    fun copyAll(onResult: (CopyResult) -> Unit) = viewModelScope.launch {
        onResult(repo.copyBudgetsFromPreviousMonth(month, withCaps = true))
    }

    fun copyCategory(categoryId: Long, onResult: (CopyResult) -> Unit) = viewModelScope.launch {
        onResult(repo.copyCategoryBudgets(categoryId, month))
    }

    fun copySub(subCategoryId: Long, onResult: (CopyResult) -> Unit) = viewModelScope.launch {
        onResult(repo.copyBudgetsFromPreviousMonth(month) { it == subCategoryId })
    }
}
