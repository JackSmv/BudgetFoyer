package com.foyer.budget.data

import java.time.YearMonth

/** Un intitulé coché « épargne » dans les Réglages. [index] : sa position dans sa catégorie (couleur). */
data class SavingsLine(val sub: SubCategory, val category: Category?, val index: Int) {
    val id get() = sub.id
}

/**
 * Épargnes, chacune suivie séparément (on n'additionne jamais deux épargnes) :
 * - une **allocation** est le budget de l'intitulé d'épargne pour le mois (sinon, sans budget, une opération
 *   saisie sur cet intitulé) : elle est déduite du solde du mois ;
 * - une **dépense de l'épargne** est une opération saisie sur l'intitulé d'une épargne budgétée ce mois-là :
 *   elle est déduite de l'épargne, pas du solde du mois ;
 * - le **solde** d'une épargne = ses allocations cumulées − ses dépenses cumulées.
 */
data class SavingsOverview(
    val lines: List<SavingsLine> = emptyList(),
    /** Épargne → (mois → montant alloué). */
    private val allocated: Map<Long, Map<YearMonth, Long>> = emptyMap(),
    /** Épargne → (mois → montant dépensé). */
    private val spent: Map<Long, Map<YearMonth, Long>> = emptyMap(),
    /** Détail des dépenses des épargnes (catégorie / intitulé). */
    val spendingDetail: List<SavingsSpending> = emptyList(),
) {
    val isEnabled get() = lines.isNotEmpty()

    fun line(fundId: Long?): SavingsLine? = lines.firstOrNull { it.id == fundId }

    fun allocatedIn(fundId: Long, month: YearMonth): Long = allocated[fundId]?.get(month) ?: 0
    fun spentIn(fundId: Long, month: YearMonth): Long = spent[fundId]?.get(month) ?: 0

    /** Total alloué jusqu'à [upTo] inclus (tout l'historique si null). */
    fun totalAllocated(fundId: Long, upTo: YearMonth? = null): Long =
        allocated[fundId].orEmpty().filterKeys { upTo == null || it <= upTo }.values.sum()

    fun totalSpent(fundId: Long, upTo: YearMonth? = null): Long =
        spent[fundId].orEmpty().filterKeys { upTo == null || it <= upTo }.values.sum()

    /** Solde de l'épargne à la fin de [upTo] (aujourd'hui si null). */
    fun balance(fundId: Long, upTo: YearMonth? = null): Long = totalAllocated(fundId, upTo) - totalSpent(fundId, upTo)

    /** Mois de la première opération de cette épargne jusqu'au plus récent (au moins le mois courant). */
    fun monthsOf(fundId: Long): List<YearMonth> {
        val keys = allocated[fundId].orEmpty().keys + spent[fundId].orEmpty().keys
        if (keys.isEmpty()) return emptyList()
        val last = maxOf(keys.max(), YearMonth.now())
        return generateSequence(keys.min()) { it.plusMonths(1) }.takeWhile { it <= last }.toList()
    }

    companion object {
        fun build(catalog: Catalog, allocations: List<SavingsAllocation>, spending: List<SavingsSpending>): SavingsOverview {
            val lines = catalog.categories.flatMap { c ->
                catalog.subsOf(c.id).mapIndexedNotNull { i, s -> if (s.isSavings) SavingsLine(s, c, i) else null }
            }
            val ids = lines.map { it.id }.toSet()
            val alloc = allocations.filter { it.fundId in ids }.groupBy { it.fundId }
                .mapValues { (_, v) -> v.groupBy { it.month.toYearMonth() }.mapValues { (_, m) -> m.sumOf { it.totalCents } } }
            // Une épargne décochée garde ses dépenses passées dans le détail, mais n'est plus affichée.
            val spentByFund = spending.groupBy { it.fundId }
                .mapValues { (_, v) -> v.groupBy { it.month.toYearMonth() }.mapValues { (_, m) -> m.sumOf { it.totalCents } } }
            return SavingsOverview(lines, alloc, spentByFund, spending.filter { it.fundId in ids })
        }
    }
}
