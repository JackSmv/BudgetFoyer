package com.foyer.budget.data

import java.time.YearMonth

/** Toutes les catégories et intitulés, avec quelques accès pratiques. */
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
    /** Plafond complet (description, conflit) quand il existe. */
    val budget: Budget? = null,
) {
    /** Reste de l'allocation (null sans budget, jamais négatif). */
    val remainingCents: Long? get() = budgetCents?.let { (it - spentCents).coerceAtLeast(0) }
    /** Plafond dépassé (une épargne budgétée est une allocation, pas un plafond). */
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
    /** Dépenses des intitulés qui ont un budget (pour comparer à [budgetCents]). */
    val budgetedSpentCents: Long = subs.filter { it.budgetCents != null }.sumOf { it.spentCents }
}

/** Bilan complet d'un mois budgétaire. */
data class MonthSummary(
    val month: YearMonth,
    val incomeCents: Long = 0,
    val expenseCents: Long = 0,
    val preConsumedCents: Long = 0,
    /** Budgets des épargnes : montants alloués aux épargnes (inclus dans [expenseCents]). */
    val savingsAllocatedCents: Long = 0,
    val incomeLines: List<CategoryLine> = emptyList(),
    val expenseLines: List<CategoryLine> = emptyList(),
    val transactions: List<TransactionDetails> = emptyList(),
) {
    /** Revenus réellement disponibles une fois le « déjà consommé » déduit. */
    val netAvailableCents get() = incomeCents - preConsumedCents
    /** Dépenses faites pendant le mois (hors déjà consommé). */
    val monthExpenseCents get() = expenseCents - preConsumedCents
    val balanceCents get() = incomeCents - expenseCents

    val fixedCents get() = expenseLines.filter { it.kind == CategoryKind.FIXED }.sumOf { it.totalCents }
    val variableCents get() = expenseLines.filter { it.kind == CategoryKind.VARIABLE }.sumOf { it.totalCents }

    val totalBudgetCents get() = expenseLines.sumOf { it.budgetCents ?: 0 }
    val budgetedSpentCents get() = expenseLines.sumOf { it.budgetedSpentCents }
    /** Ce qui reste à répartir dans les budgets après déduction du déjà consommé. */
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
    val byCategoryOnly = HashMap<Long, Long>()
    var uncategorizedExpense = 0L
    var uncategorizedIncome = 0L
    var income = 0L
    var expense = 0L
    var preConsumed = 0L

    // Épargne budgétée = allouée : son budget sort du solde du mois (comme une dépense de l'intitulé).
    val savingsBudgets = budgets.filter { it.limitCents > 0 && catalog.sub(it.subCategoryId)?.isSavings == true }
    val budgetedFunds = savingsBudgets.map { it.subCategoryId }.toSet()
    savingsBudgets.forEach { bySub.merge(it.subCategoryId, it.limitCents, Long::plus) }
    val savingsAllocated = savingsBudgets.sumOf { it.limitCents }
    expense += savingsAllocated

    for (d in transactions) {
        val t = d.transaction
        // Dépense d'une épargne budgétée : déduite de l'épargne, pas du solde ni des dépenses du mois.
        if (t.type == TransactionType.EXPENSE && t.subCategoryId in budgetedFunds) continue
        if (t.type == TransactionType.INCOME) income += t.amountCents else expense += t.amountCents
        if (t.preConsumed && t.type == TransactionType.EXPENSE) preConsumed += t.amountCents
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
                SubLine(s, s.name, bySub[s.id] ?: 0, budgetBySub[s.id], budgetRows[s.id])
            }.toMutableList()
            byCategoryOnly[c.id]?.let { subs += SubLine(null, "Non précisé", it, null) }
            CategoryLine(c, c.name, c.colorArgb, c.kind, subs)
        }
        return if (uncategorized > 0) {
            lines + CategoryLine(
                null, "Sans catégorie", null, kinds.last(),
                listOf(SubLine(null, "Sans catégorie", uncategorized, null)),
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

/** Niveau de consommation d'un budget, qui donne la couleur de sa barre de progression. */
enum class BudgetUsage {
    /** Moins de 60 % consommé (vert). */
    LOW,
    /** De 60 % à moins de 90 % (jaune). */
    MEDIUM,
    /** De 90 % à 100 % inclus (bleu). */
    HIGH,
    /** Dépassement (rouge). */
    OVER,
}

fun budgetUsage(spentCents: Long, budgetCents: Long): BudgetUsage = when {
    spentCents > budgetCents -> BudgetUsage.OVER
    budgetCents <= 0 -> BudgetUsage.LOW
    spentCents * 100 < budgetCents * 60 -> BudgetUsage.LOW
    spentCents * 100 < budgetCents * 90 -> BudgetUsage.MEDIUM
    else -> BudgetUsage.HIGH
}
