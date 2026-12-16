package com.foyer.budget.ui.analytics

import androidx.annotation.StringRes
import com.foyer.budget.i18n.L10n
import com.foyer.budget.R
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

enum class Period(@StringRes val labelRes: Int, val months: Int?) {
    THREE(R.string.period_3_months, 3), SIX(R.string.period_6_months, 6), TWELVE(R.string.period_12_months, 12), ALL(R.string.period_all, null);

    val label: String get() = L10n.string(labelRes)
}

/** Analytics menus: expenses, income, or a savings fund (each fund is analysed separately). */
enum class AnalyticsMode(@StringRes val labelRes: Int, val type: TransactionType) {
    EXPENSE(R.string.expenses, TransactionType.EXPENSE),
    INCOME(R.string.income, TransactionType.INCOME),
    SAVINGS(R.string.savings_plural, TransactionType.EXPENSE);

    val label: String get() = L10n.string(labelRes)
}

data class Selection(
    val mode: AnalyticsMode = AnalyticsMode.EXPENSE,
    val categoryId: Long? = null,
    val subCategoryId: Long? = null,
    /** Savings fund being analysed (Savings mode); null = the first one. */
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
    // ---- Savings mode (one fund at a time) ----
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

    /** Months of the chosen period, not going back before [dataStart] (empty months would skew the average). */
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
                BreakdownItem(cat.sub(subId)?.name ?: L10n.string(R.string.unspecified), cat.subColor(subId).toArgbLong(), v.sumOf { it.totalCents }, sel.categoryId, subId)
            }.sortedByDescending { it.totalCents }
            else -> matching.groupBy { it.categoryId }.map { (catId, v) ->
                val c = cat.category(catId)
                BreakdownItem(c?.name ?: L10n.string(R.string.uncategorized), c?.colorArgb, v.sumOf { it.totalCents }, catId, null)
            }.sortedByDescending { it.totalCents }
        }

        val typeLabel = L10n.string(if (sel.mode == AnalyticsMode.INCOME) R.string.all_income else R.string.all_expenses)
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

    /** A savings fund: allocated and spent over the period, balance, and the fund's spending (per category, plus projects). */
    private fun buildSavings(sel: Selection, cat: Catalog, sv: SavingsOverview): AnalyticsUiState {
        val fund = sv.line(sel.fundId) ?: sv.lines.firstOrNull()
            ?: return AnalyticsUiState(selection = sel, catalog = cat, savings = sv, title = L10n.string(R.string.savings_plural))
        val fundMonths = sv.monthsOf(fund.id)
        val months = periodMonths(sel.period, fundMonths.firstOrNull(), fundMonths.lastOrNull())
        val range = months.firstOrNull()?.let { it..months.last() }
        val spending = sv.spendingDetail.filter { it.fundId == fund.id && range != null && it.month.toYearMonth() in range }
        val toProjects = sv.projectFundings.filter { it.fundId == fund.id && range != null && it.month.toYearMonth() in range }
            .sumOf { it.totalCents }
        val breakdown = (spending.groupBy { it.categoryId }.map { (catId, v) ->
            val c = cat.category(catId)
            BreakdownItem(c?.name ?: L10n.string(R.string.uncategorized), c?.colorArgb, v.sumOf { it.totalCents }, catId, null)
        } + listOfNotNull(
            // Money the fund gave to projects: one slice, outside the categories.
            BreakdownItem(L10n.string(R.string.projects), ProjectsColorArgb, toProjects, null, null).takeIf { toProjects > 0 },
        )).sortedByDescending { it.totalCents }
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

/** Color of the "Projects" slice in a fund's spending. */
private const val ProjectsColorArgb = 0xFF7E6BA8
