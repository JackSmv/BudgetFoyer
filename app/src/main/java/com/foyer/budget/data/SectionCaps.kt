package com.foyer.budget.data

/** Categories of a Budgets section (savings categories form their own section). */
fun MonthSummary.sectionLines(section: BudgetSection): List<CategoryLine> =
    expenseLines.filter { it.category?.section == section }

/** Sum of the budgets (allocations) of a section. */
fun MonthSummary.sectionAllocatedCents(section: BudgetSection): Long =
    sectionLines(section).sumOf { it.budgetCents ?: 0 }

/**
 * Can a budget of the section go from [oldCents] to [newCents]? The section's allocations
 * ([allocatedCents], old value included) must stay within [capCents] (null: no cap).
 * Lowering a budget is always allowed, even when the section is already over its cap.
 */
fun capAllows(capCents: Long?, allocatedCents: Long, oldCents: Long, newCents: Long): Boolean =
    capCents == null || newCents <= oldCents || allocatedCents - oldCents + newCents <= capCents

/** Result of a copy of the previous month's budgets. */
data class CopyResult(
    val copied: Int,
    /** Budgets not copied because their section cap would have been exceeded. */
    val skipped: Int = 0,
)

/**
 * Chooses which of the previous month's [candidates] can be copied without exceeding the section caps.
 * [current]: this month's budgets (a copied budget replaces the one of its sub-category);
 * [sectionOf]: section of a sub-category; [capOf]: cap of a section in cents (null: none).
 * Candidates are taken in order; one that does not fit is skipped and the next ones are still tried.
 */
fun budgetsWithinCaps(
    candidates: List<Budget>,
    current: List<Budget>,
    sectionOf: (Long) -> BudgetSection?,
    capOf: (BudgetSection) -> Long?,
): List<Budget> {
    val amounts = current.associate { it.subCategoryId to it.limitCents }.toMutableMap()
    fun allocated(section: BudgetSection) = amounts.entries.filter { sectionOf(it.key) == section }.sumOf { it.value }
    return candidates.filter { b ->
        val section = sectionOf(b.subCategoryId)
        val old = amounts[b.subCategoryId] ?: 0
        val ok = section == null || capAllows(capOf(section), allocated(section), old, b.limitCents)
        if (ok) amounts[b.subCategoryId] = b.limitCents
        ok
    }
}
