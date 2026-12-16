package com.foyer.budget.data

import java.time.YearMonth

/** A sub-category flagged "savings" in Settings. [index]: its position in its category (color). */
data class SavingsLine(val sub: SubCategory, val category: Category?, val index: Int) {
    val id get() = sub.id
}

/**
 * Savings funds, each tracked separately (two funds are never added together):
 * - an **allocation** is the savings sub-category's budget for the month (otherwise, without a budget, a transaction
 *   entered on that sub-category): it is deducted from the month balance;
 * - **savings spending** is a transaction entered on a savings sub-category budgeted that month:
 *   it is deducted from the savings, not from the month balance;
 * - a **project funding** taken from a fund is spending of that fund too (it never touches the month balance);
 * - the **balance** of a fund = its cumulative allocations − its cumulative spending.
 */
data class SavingsOverview(
    val lines: List<SavingsLine> = emptyList(),
    /** Fund → (month → allocated amount). */
    private val allocated: Map<Long, Map<YearMonth, Long>> = emptyMap(),
    /** Fund → (month → spent amount), project fundings included. */
    private val spent: Map<Long, Map<YearMonth, Long>> = emptyMap(),
    /** Detail of savings spending (category / sub-category), project fundings excluded. */
    val spendingDetail: List<SavingsSpending> = emptyList(),
    /** Amounts each fund gave to projects, per month (part of [spent]). */
    val projectFundings: List<ProjectFunding> = emptyList(),
) {
    val isEnabled get() = lines.isNotEmpty()

    fun line(fundId: Long?): SavingsLine? = lines.firstOrNull { it.id == fundId }

    fun allocatedIn(fundId: Long, month: YearMonth): Long = allocated[fundId]?.get(month) ?: 0
    fun spentIn(fundId: Long, month: YearMonth): Long = spent[fundId]?.get(month) ?: 0

    /** Total allocated up to [upTo] inclusive (whole history if null). */
    fun totalAllocated(fundId: Long, upTo: YearMonth? = null): Long =
        allocated[fundId].orEmpty().filterKeys { upTo == null || it <= upTo }.values.sum()

    fun totalSpent(fundId: Long, upTo: YearMonth? = null): Long =
        spent[fundId].orEmpty().filterKeys { upTo == null || it <= upTo }.values.sum()

    /** Fund balance at the end of [upTo] (today if null). */
    fun balance(fundId: Long, upTo: YearMonth? = null): Long = totalAllocated(fundId, upTo) - totalSpent(fundId, upTo)

    /** Months from this fund's first transaction to the most recent one (at least the current month). */
    fun monthsOf(fundId: Long): List<YearMonth> {
        val keys = allocated[fundId].orEmpty().keys + spent[fundId].orEmpty().keys
        if (keys.isEmpty()) return emptyList()
        val last = maxOf(keys.max(), YearMonth.now())
        return generateSequence(keys.min()) { it.plusMonths(1) }.takeWhile { it <= last }.toList()
    }

    companion object {
        fun build(
            catalog: Catalog,
            allocations: List<SavingsAllocation>,
            spending: List<SavingsSpending>,
            projectFundings: List<ProjectFunding> = emptyList(),
        ): SavingsOverview {
            val lines = catalog.categories.flatMap { c ->
                catalog.subsOf(c.id).mapIndexedNotNull { i, s -> if (s.isSavings) SavingsLine(s, c, i) else null }
            }
            val ids = lines.map { it.id }.toSet()
            val alloc = allocations.filter { it.fundId in ids }.groupBy { it.fundId }
                .mapValues { (_, v) -> v.groupBy { it.month.toYearMonth() }.mapValues { (_, m) -> m.sumOf { it.totalCents } } }
            // An unflagged fund keeps its past spending in the detail, but is no longer displayed.
            val outflows = spending.map { Triple(it.fundId, it.month, it.totalCents) } +
                projectFundings.map { Triple(it.fundId, it.month, it.totalCents) }
            val spentByFund = outflows.groupBy { it.first }
                .mapValues { (_, v) -> v.groupBy { it.second.toYearMonth() }.mapValues { (_, m) -> m.sumOf { it.third } } }
            return SavingsOverview(lines, alloc, spentByFund, spending.filter { it.fundId in ids }, projectFundings.filter { it.fundId in ids })
        }
    }
}
