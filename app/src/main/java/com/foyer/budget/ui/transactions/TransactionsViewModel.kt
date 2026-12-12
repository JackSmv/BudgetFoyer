package com.foyer.budget.ui.transactions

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

enum class TypeFilter(val label: String) {
    ALL("Toutes"), EXPENSE("Dépenses"), INCOME("Revenus"), PRE_CONSUMED("Déjà consommé")
}

enum class Grouping(val label: String) { DAY("Par jour"), CATEGORY("Par catégorie") }

/** Filtre « Sans catégorie » dans le choix de catégorie. */
const val NO_CATEGORY = -1L

data class OperationFilters(
    val type: TypeFilter = TypeFilter.ALL,
    val query: String = "",
    /** Rechercher dans tous les mois plutôt que dans le mois affiché. */
    val allMonths: Boolean = false,
    /** null : toutes ; [NO_CATEGORY] : sans catégorie ; sinon id de la catégorie. */
    val categoryId: Long? = null,
    val grouping: Grouping = Grouping.DAY,
) {
    val searchesAllMonths get() = allMonths && query.isNotBlank()
}

/** Opérations d'une catégorie (regroupement « Par catégorie »). */
data class CategoryGroup(
    val categoryId: Long?,
    val name: String,
    val colorArgb: Long?,
    val icon: String?,
    val items: List<TransactionDetails>,
) {
    val totalCents get() = items.sumOf { it.signedCents }
}

/** Effet sur le solde du mois (0 pour une dépense d'une épargne budgétée). */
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
    /** Brouillons de tous les mois (non comptabilisés). */
    val drafts: List<TransactionDetails> = emptyList(),
    /** Catégories proposées dans le filtre (selon le type choisi). */
    val categories: List<Category> = emptyList(),
) {
    val filter get() = filters.type
    val totalCents: Long get() = items.sumOf { it.signedCents }

    val groups: List<CategoryGroup>
        get() = items.groupBy { it.transaction.categoryId }
            .map { (id, list) -> CategoryGroup(id, list.first().categoryName ?: "Sans catégorie", list.first().categoryColor, list.first().categoryIcon, list) }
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
    /** Alerte de plafond à confirmer avant de comptabiliser un brouillon (id du brouillon, alerte). */
    val alert: StateFlow<Pair<Long, BudgetAlert>?> = _alert.asStateFlow()

    fun dismissAlert() { _alert.value = null }

    /** Comptabilise un brouillon, après alerte si le budget de l'intitulé est presque atteint ou dépassé. */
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
