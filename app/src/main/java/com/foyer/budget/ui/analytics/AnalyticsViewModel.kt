package com.foyer.budget.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.foyer.budget.data.Aggregate
import com.foyer.budget.data.BudgetRepository
import com.foyer.budget.data.Catalog
import com.foyer.budget.data.SavingsLine
import com.foyer.budget.data.SavingsOverview
import com.foyer.budget.data.TransactionType
import com.foyer.budget.data.toYearMonth
import com.foyer.budget.ui.components.subColor
import com.foyer.budget.ui.components.toArgbLong
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.YearMonth

enum class Period(val label: String, val months: Int?) {
    THREE("3 mois", 3), SIX("6 mois", 6), TWELVE("12 mois", 12), ALL("Tout", null)
}

/** Menus d'Analyses : dépenses, revenus, ou une épargne (chaque épargne est analysée séparément). */
enum class AnalyticsMode(val label: String, val type: TransactionType) {
    EXPENSE("Dépenses", TransactionType.EXPENSE),
    INCOME("Revenus", TransactionType.INCOME),
    SAVINGS("Épargnes", TransactionType.EXPENSE),
}

data class Selection(
    val mode: AnalyticsMode = AnalyticsMode.EXPENSE,
    val categoryId: Long? = null,
    val subCategoryId: Long? = null,
    /** Épargne analysée (mode Épargnes) ; null = la première. */
    val fundId: Long? = null,
    val period: Period = Period.TWELVE,
)

data class BreakdownItem(
    val name: String,
    val colorArgb: Long?,
    val totalCents: Long,
    val categoryId: Long?,
    val subCategoryId: Long?,
)

data class AnalyticsUiState(
    val selection: Selection = Selection(),
    val catalog: Catalog = Catalog(),
    val title: String = "",
    val months: List<YearMonth> = emptyList(),
    val values: List<Long> = emptyList(),
    val breakdown: List<BreakdownItem> = emptyList(),
    val categories: List<com.foyer.budget.data.Category> = emptyList(),
    // ---- Mode Épargnes (une seule épargne à la fois) ----
    val savings: SavingsOverview = SavingsOverview(),
    val fund: SavingsLine? = null,
    val fundAllocatedCents: Long = 0,
    val fundSpentCents: Long = 0,
) {
    val totalCents get() = values.sum()
    val averageCents get() = if (values.isEmpty()) 0 else totalCents / values.size
    val maxIndex get() = values.indices.maxByOrNull { values[it] }
    val breakdownTotal get() = breakdown.sumOf { it.totalCents }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModel(private val repo: BudgetRepository) : ViewModel() {
    private val selection = MutableStateFlow(Selection())

    val uiState: StateFlow<AnalyticsUiState> = selection.flatMapLatest { sel ->
        if (sel.mode == AnalyticsMode.SAVINGS) {
            combine(repo.savings, repo.catalog) { sv, cat -> buildSavings(sel, cat, sv) }
        } else {
            combine(repo.aggregates(sel.mode.type), repo.catalog) { ag, cat -> build(sel, cat, ag) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsUiState())

    fun setMode(mode: AnalyticsMode) = selection.update { Selection(mode = mode, period = it.period, fundId = it.fundId) }
    fun setCategory(id: Long?) = selection.update { it.copy(categoryId = id, subCategoryId = null) }
    fun setSub(id: Long?) = selection.update { it.copy(subCategoryId = id) }
    fun setFund(id: Long?) = selection.update { it.copy(fundId = id) }
    fun setPeriod(p: Period) = selection.update { it.copy(period = p) }

    fun drill(item: BreakdownItem) = selection.update {
        if (it.mode == AnalyticsMode.SAVINGS) it
        else if (it.categoryId == null) it.copy(categoryId = item.categoryId, subCategoryId = null)
        else it.copy(subCategoryId = item.subCategoryId)
    }

    /** Mois de la période choisie, sans remonter avant [dataStart] (les mois vides fausseraient la moyenne). */
    private fun periodMonths(period: Period, dataStart: YearMonth?, dataEnd: YearMonth?): List<YearMonth> {
        val last = maxOf(YearMonth.now(), dataEnd ?: YearMonth.now())
        val start = dataStart ?: last
        val first = period.months?.let { maxOf(last.minusMonths(it - 1L), start) } ?: start
        return generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= last }.toList()
    }

    private fun build(sel: Selection, cat: Catalog, all: List<Aggregate>): AnalyticsUiState {
        val dataMonths = all.map { it.month.toYearMonth() }
        val months = periodMonths(sel.period, dataMonths.minOrNull(), dataMonths.maxOrNull())
        val inRange = all.filter { months.isNotEmpty() && it.month.toYearMonth() in months.first()..months.last() }

        val matching = inRange.filter { a ->
            when {
                sel.subCategoryId != null -> a.subCategoryId == sel.subCategoryId
                sel.categoryId != null -> a.categoryId == sel.categoryId
                else -> true
            }
        }
        val byMonth = matching.groupBy { it.month.toYearMonth() }.mapValues { (_, v) -> v.sumOf { it.totalCents } }

        val breakdown = when {
            sel.subCategoryId != null -> emptyList()
            sel.categoryId != null -> matching.groupBy { it.subCategoryId }.map { (subId, v) ->
                BreakdownItem(cat.sub(subId)?.name ?: "Non précisé", cat.subColor(subId).toArgbLong(), v.sumOf { it.totalCents }, sel.categoryId, subId)
            }.sortedByDescending { it.totalCents }
            else -> matching.groupBy { it.categoryId }.map { (catId, v) ->
                val c = cat.category(catId)
                BreakdownItem(c?.name ?: "Sans catégorie", c?.colorArgb, v.sumOf { it.totalCents }, catId, null)
            }.sortedByDescending { it.totalCents }
        }

        val typeLabel = if (sel.mode == AnalyticsMode.INCOME) "Tous les revenus" else "Toutes les dépenses"
        val title = cat.sub(sel.subCategoryId)?.name ?: cat.category(sel.categoryId)?.name ?: typeLabel

        return AnalyticsUiState(
            selection = sel,
            catalog = cat,
            title = title,
            months = months,
            values = months.map { byMonth[it] ?: 0L },
            breakdown = breakdown,
            categories = cat.ofType(sel.mode.type),
        )
    }

    /** Une épargne : alloué et dépensé sur la période, solde, et les dépenses de l'épargne (par catégorie). */
    private fun buildSavings(sel: Selection, cat: Catalog, sv: SavingsOverview): AnalyticsUiState {
        val fund = sv.line(sel.fundId) ?: sv.lines.firstOrNull()
            ?: return AnalyticsUiState(selection = sel, catalog = cat, savings = sv, title = "Épargnes")
        val fundMonths = sv.monthsOf(fund.id)
        val months = periodMonths(sel.period, fundMonths.firstOrNull(), fundMonths.lastOrNull())
        val range = months.firstOrNull()?.let { it..months.last() }
        val spending = sv.spendingDetail.filter { it.fundId == fund.id && range != null && it.month.toYearMonth() in range }
        val breakdown = spending.groupBy { it.categoryId }.map { (catId, v) ->
            val c = cat.category(catId)
            BreakdownItem(c?.name ?: "Sans catégorie", c?.colorArgb, v.sumOf { it.totalCents }, catId, null)
        }.sortedByDescending { it.totalCents }
        return AnalyticsUiState(
            selection = sel.copy(fundId = fund.id),
            catalog = cat,
            title = fund.sub.name,
            months = months,
            values = months.map { sv.allocatedIn(fund.id, it) },
            breakdown = breakdown,
            savings = sv,
            fund = fund,
            fundAllocatedCents = months.sumOf { sv.allocatedIn(fund.id, it) },
            fundSpentCents = months.sumOf { sv.spentIn(fund.id, it) },
        )
    }
}
