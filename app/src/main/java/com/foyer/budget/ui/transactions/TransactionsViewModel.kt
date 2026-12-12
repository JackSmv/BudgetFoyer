package com.foyer.budget.ui.transactions

import androidx.annotation.StringRes
import com.foyer.budget.i18n.L10n
import com.foyer.budget.R
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.foyer.budget.data.BudgetAlert
import com.foyer.budget.data.BudgetRepository
import com.foyer.budget.data.Category
import com.foyer.budget.data.TransactionDetails
import com.foyer.budget.data.TransactionType
import com.foyer.budget.data.toYearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

enum class TypeFilter(@StringRes val labelRes: Int) {
    ALL(R.string.filter_all), EXPENSE(R.string.expenses), INCOME(R.string.income), PRE_CONSUMED(R.string.already_consumed);

    val label: String get() = L10n.string(labelRes)
}

enum class Grouping(@StringRes val labelRes: Int) {
    DAY(R.string.by_day), CATEGORY(R.string.by_category);

    val label: String get() = L10n.string(labelRes)
}

/** "Sans catégorie" filter in the category choice. */
const val NO_CATEGORY = -1L

data class OperationFilters(
    val type: TypeFilter = TypeFilter.ALL,
    val query: String = "",
    /** Search across all months rather than the displayed month. */
    val allMonths: Boolean = false,
    /** null: all; [NO_CATEGORY]: uncategorized; otherwise the category id. */
    val categoryId: Long? = null,
    val grouping: Grouping = Grouping.DAY,
) {
    val searchesAllMonths get() = allMonths && query.isNotBlank()
}

/** Transactions of one category ("Par catégorie" grouping). */
data class CategoryGroup(
    val categoryId: Long?,
    val name: String,
    val colorArgb: Long?,
    val icon: String?,
    val items: List<TransactionDetails>,
) {
    val totalCents get() = items.sumOf { it.signedCents }
}

/** Effect on the month balance (0 for spending from budgeted savings). */
val TransactionDetails.signedCents: Long
    get() = when {
        fromSavingsBudget -> 0
        transaction.type == TransactionType.INCOME -> transaction.amountCents
        else -> -transaction.amountCents
    }

data class TransactionsUiState(
    val month: YearMonth = YearMonth.now(),
    val filters: OperationFilters = OperationFilters(),
    val items: List<TransactionDetails> = emptyList(),
    /** Drafts from all months (not posted). */
    val drafts: List<TransactionDetails> = emptyList(),
    /** Categories offered in the filter (depending on the chosen type). */
    val categories: List<Category> = emptyList(),
) {
    val filter get() = filters.type
    val totalCents: Long get() = items.sumOf { it.signedCents }

    val groups: List<CategoryGroup>
        get() = items.groupBy { it.transaction.categoryId }
            .map { (id, list) -> CategoryGroup(id, list.first().categoryName ?: L10n.string(R.string.uncategorized), list.first().categoryColor, list.first().categoryIcon, list) }
            .sortedByDescending { kotlin.math.abs(it.totalCents) }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionsViewModel(private val repo: BudgetRepository) : ViewModel() {
    private val filters = MutableStateFlow(OperationFilters())

    private val source = combine(repo.selectedMonth, filters.map { it.searchesAllMonths }.distinctUntilChanged()) { m, all -> m to all }
        .flatMapLatest { (m, all) ->
            (if (all) repo.allPostedTransactions() else repo.transactions(m)).map { m to it }
        }

    val uiState: StateFlow<TransactionsUiState> = combine(source, filters, repo.drafts(), repo.catalog) { (month, items), f, drafts, catalog ->
        fun keep(d: TransactionDetails): Boolean {
            val t = d.transaction
            val typeOk = when (f.type) {
                TypeFilter.ALL -> true
                TypeFilter.EXPENSE -> t.type == TransactionType.EXPENSE
                TypeFilter.INCOME -> t.type == TransactionType.INCOME
                TypeFilter.PRE_CONSUMED -> t.preConsumed
            }
            val categoryOk = when (f.categoryId) {
                null -> true
                NO_CATEGORY -> t.categoryId == null
                else -> t.categoryId == f.categoryId
            }
            return typeOk && categoryOk && d.matches(f.query)
        }
        TransactionsUiState(
            month = month,
            filters = f,
            drafts = drafts.filter(::keep),
            items = items.filter(::keep),
            categories = when (f.type) {
                TypeFilter.INCOME -> catalog.ofType(TransactionType.INCOME)
                TypeFilter.EXPENSE, TypeFilter.PRE_CONSUMED -> catalog.ofType(TransactionType.EXPENSE)
                TypeFilter.ALL -> catalog.categories.sortedBy { it.kind.ordinal }
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TransactionsUiState())

    fun selectMonth(month: YearMonth) = repo.selectMonth(month)
    fun setFilter(f: TypeFilter) = filters.update { it.copy(type = f) }
    fun setQuery(q: String) = filters.update { it.copy(query = q) }
    fun setAllMonths(v: Boolean) = filters.update { it.copy(allMonths = v) }
    fun setCategory(id: Long?) = filters.update { it.copy(categoryId = id) }
    fun setGrouping(g: Grouping) = filters.update { it.copy(grouping = g) }

    private val _alert = MutableStateFlow<Pair<Long, BudgetAlert>?>(null)
    /** Limit alert to confirm before posting a draft (draft id, alert). */
    val alert: StateFlow<Pair<Long, BudgetAlert>?> = _alert.asStateFlow()

    fun dismissAlert() { _alert.value = null }

    /** Posts a draft, after an alert if the sub-category's budget is almost reached or exceeded. */
    fun post(draft: TransactionDetails, force: Boolean = false) = viewModelScope.launch {
        val t = draft.transaction
        if (!force && t.type == TransactionType.EXPENSE && t.subCategoryId != null) {
            val a = repo.budgetAlertFor(t.subCategoryId, t.budgetMonth.toYearMonth(), t.amountCents, t.id)
            if (a != null) {
                _alert.value = t.id to a
                return@launch
            }
        }
        _alert.value = null
        repo.postDraft(t.id)
    }

    fun delete(id: Long) = viewModelScope.launch { repo.deleteTransaction(id) }
}
