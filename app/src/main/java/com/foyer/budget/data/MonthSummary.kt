package com.foyer.budget.data

import com.foyer.budget.i18n.L10n
import com.foyer.budget.R
import java.time.YearMonth

/** All categories and sub-categories, with a few convenient accessors. */
data class Catalog(
    val categories: List<Category> = emptyList(),
    val subCategories: List<SubCategory> = emptyList(),
) {
    private val subsByCategory = subCategories.groupBy { it.categoryId }
    private val categoryById = categories.associateBy { it.id }
    private val subById = subCategories.associateBy { it.id }

    fun subsOf(categoryId: Long): List<SubCategory> = subsByCategory[categoryId].orEmpty()
    fun category(id: Long?): Category? = id?.let(categoryById::get)
    fun sub(id: Long?): SubCategory? = id?.let(subById::get)
    fun ofKind(kind: CategoryKind) = categories.filter { it.kind == kind }
    fun ofType(type: TransactionType) = categories.filter { it.kind.transactionType == type }
}

data class SubLine(
    val sub: SubCategory?,
    val name: String,
    val spentCents: Long,
    val budgetCents: Long?,
    /** Full limit (description, conflict) when it exists. */
    val budget: Budget? = null,
    /** Part of [spentCents] marked "already consumed" (paid with the previous month's salary). */
    val preConsumedCents: Long = 0,
    /**
     * Budgeted savings: operations of the month on it (spending from the fund). Not in [spentCents],
     * which is the allocation; they tell whether a due payment on the fund was made.
     */
    val fundSpentCents: Long = 0,
) {
    /** Left to pay before the due date: savings are paid by their operations, other budgets by their spending. */
    val dueRemainingCents: Long
        get() = (budgetCents ?: 0) - if (sub?.isSavings == true && budgetCents != null) fundSpentCents else spentCents

    /**
     * Budget already paid before the month ("already consumed", capped at the budget): it is
     * deducted from the income, so it must not be counted again in the total budgeted.
     */
    val preConsumedBudgetCents: Long
        get() = if (budgetCents == null || sub?.isSavings == true) 0 else preConsumedCents.coerceIn(0, budgetCents.coerceAtLeast(0))
    /** Remaining allocation (null without a budget, never negative). */
    val remainingCents: Long? get() = budgetCents?.let { (it - spentCents).coerceAtLeast(0) }
    /** Limit exceeded (a budgeted savings fund is an allocation, not a limit). */
    val isOverBudget: Boolean get() = budgetCents != null && sub?.isSavings != true && spentCents > budgetCents
}

data class CategoryLine(
    val category: Category?,
    val name: String,
    val colorArgb: Long?,
    val kind: CategoryKind,
    val subs: List<SubLine>,
) {
    val icon: String get() = category?.icon.orEmpty()
    val totalCents: Long = subs.sumOf { it.spentCents }
    val budgetCents: Long? = subs.mapNotNull { it.budgetCents }.takeIf { it.isNotEmpty() }?.sum()
    /** Nearest due date among its sub-categories' budgets still to pay (null: none). */
    val earliestDueDate: java.time.LocalDate? = subs.filter { it.dueRemainingCents > 0 }.mapNotNull { it.budget?.dueDate }.minOrNull()
    /** Spending of the sub-categories that have a budget (to compare with [budgetCents]). */
    val budgetedSpentCents: Long = subs.filter { it.budgetCents != null }.sumOf { it.spentCents }
}

/** Full summary of a budget month. */
data class MonthSummary(
    val month: YearMonth,
    val incomeCents: Long = 0,
    val expenseCents: Long = 0,
    val preConsumedCents: Long = 0,
    /** Savings budgets: amounts allocated to savings (included in [expenseCents]). */
    val savingsAllocatedCents: Long = 0,
    val incomeLines: List<CategoryLine> = emptyList(),
    val expenseLines: List<CategoryLine> = emptyList(),
    val transactions: List<TransactionDetails> = emptyList(),
) {
    /** Income actually available once "already consumed" is deducted. */
    val netAvailableCents get() = incomeCents - preConsumedCents
    /** Expenses made during the month (excluding already consumed). */
    val monthExpenseCents get() = expenseCents - preConsumedCents
    val balanceCents get() = incomeCents - expenseCents

    val fixedCents get() = expenseLines.filter { it.kind == CategoryKind.FIXED }.sumOf { it.totalCents }
    val variableCents get() = expenseLines.filter { it.kind == CategoryKind.VARIABLE }.sumOf { it.totalCents }

    /** Budgets already paid before the month: left out of [totalBudgetCents] (already deducted from income). */
    val preConsumedBudgetCents get() = allSubLines.sumOf { it.second.preConsumedBudgetCents }
    /** Sum of the budgets, without the part already consumed before the month. */
    val totalBudgetCents get() = expenseLines.sumOf { it.budgetCents ?: 0 } - preConsumedBudgetCents
    /** Spending on budgeted sub-categories, without the part already consumed (compared with [totalBudgetCents]). */
    val budgetedSpentCents get() = expenseLines.sumOf { it.budgetedSpentCents } - preConsumedBudgetCents
    /** What is left to distribute among budgets after deducting already consumed. */
    val leftToBudgetCents get() = netAvailableCents - totalBudgetCents

    val allSubLines: List<Pair<CategoryLine, SubLine>>
        get() = expenseLines.flatMap { c -> c.subs.map { c to it } }
}

fun buildMonthSummary(
    month: YearMonth,
    transactions: List<TransactionDetails>,
    catalog: Catalog,
    budgets: List<Budget>,
): MonthSummary {
    val budgetBySub = budgets.associate { it.subCategoryId to it.limitCents }
    val budgetRows = budgets.associateBy { it.subCategoryId }
    val bySub = HashMap<Long, Long>()
    val preConsumedBySub = HashMap<Long, Long>()
    val fundSpentBySub = HashMap<Long, Long>()
    val byCategoryOnly = HashMap<Long, Long>()
    var uncategorizedExpense = 0L
    var uncategorizedIncome = 0L
    var income = 0L
    var expense = 0L
    var preConsumed = 0L

    // Budgeted savings = allocated: its budget leaves the month balance (like an expense on the sub-category).
    val savingsBudgets = budgets.filter { it.limitCents > 0 && catalog.sub(it.subCategoryId)?.isSavings == true }
    val budgetedFunds = savingsBudgets.map { it.subCategoryId }.toSet()
    savingsBudgets.forEach { bySub.merge(it.subCategoryId, it.limitCents, Long::plus) }
    val savingsAllocated = savingsBudgets.sumOf { it.limitCents }
    expense += savingsAllocated

    for (d in transactions) {
        val t = d.transaction
        // Spending from budgeted savings: deducted from the savings, not from the month balance or expenses.
        if (t.type == TransactionType.EXPENSE && t.subCategoryId in budgetedFunds) {
            fundSpentBySub.merge(t.subCategoryId!!, t.amountCents, Long::plus)
            continue
        }
        if (t.type == TransactionType.INCOME) income += t.amountCents else expense += t.amountCents
        if (t.preConsumed && t.type == TransactionType.EXPENSE) {
            preConsumed += t.amountCents
            t.subCategoryId?.let { preConsumedBySub.merge(it, t.amountCents, Long::plus) }
        }
        val subId = t.subCategoryId
        val catId = t.categoryId
        when {
            subId != null && catalog.sub(subId) != null -> bySub.merge(subId, t.amountCents, Long::plus)
            catId != null && catalog.category(catId) != null -> byCategoryOnly.merge(catId, t.amountCents, Long::plus)
            t.type == TransactionType.INCOME -> uncategorizedIncome += t.amountCents
            else -> uncategorizedExpense += t.amountCents
        }
    }

    fun linesFor(kinds: List<CategoryKind>, uncategorized: Long): List<CategoryLine> {
        val lines = catalog.categories.filter { it.kind in kinds }.map { c ->
            val subs = catalog.subsOf(c.id).map { s ->
                SubLine(s, s.name, bySub[s.id] ?: 0, budgetBySub[s.id], budgetRows[s.id], preConsumedBySub[s.id] ?: 0, fundSpentBySub[s.id] ?: 0)
            }.toMutableList()
            byCategoryOnly[c.id]?.let { subs += SubLine(null, L10n.string(R.string.unspecified), it, null) }
            CategoryLine(c, c.name, c.colorArgb, c.kind, subs)
        }
        return if (uncategorized > 0) {
            lines + CategoryLine(
                null, L10n.string(R.string.uncategorized), null, kinds.last(),
                listOf(SubLine(null, L10n.string(R.string.uncategorized), uncategorized, null)),
            )
        } else lines
    }

    return MonthSummary(
        month = month,
        incomeCents = income,
        expenseCents = expense,
        preConsumedCents = preConsumed,
        savingsAllocatedCents = savingsAllocated,
        incomeLines = linesFor(listOf(CategoryKind.INCOME), uncategorizedIncome),
        expenseLines = linesFor(CategoryKind.expenseKinds, uncategorizedExpense),
        transactions = transactions,
    )
}

/** Usage level of a budget, which gives the color of its progress bar. */
enum class BudgetUsage {
    /** Less than 60 % used (green). */
    LOW,
    /** From 60 % to less than 90 % (yellow). */
    MEDIUM,
    /** From 90 % to 100 % inclusive (blue). */
    HIGH,
    /** Over budget (red). */
    OVER,
}

fun budgetUsage(spentCents: Long, budgetCents: Long): BudgetUsage = when {
    spentCents > budgetCents -> BudgetUsage.OVER
    budgetCents <= 0 -> BudgetUsage.LOW
    spentCents * 100 < budgetCents * 60 -> BudgetUsage.LOW
    spentCents * 100 < budgetCents * 90 -> BudgetUsage.MEDIUM
    else -> BudgetUsage.HIGH
}
