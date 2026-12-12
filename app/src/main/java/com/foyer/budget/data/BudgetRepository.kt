package com.foyer.budget.data

import androidx.room.withTransaction
import com.foyer.budget.sync.SyncEngine
import com.foyer.budget.sync.SyncTables
import com.foyer.budget.sync.SyncTables.BUDGETS
import com.foyer.budget.sync.SyncTables.CATEGORIES
import com.foyer.budget.sync.SyncTables.DELETE
import com.foyer.budget.sync.SyncTables.MEMBERS
import com.foyer.budget.sync.SyncTables.SUBS
import com.foyer.budget.sync.SyncTables.TRANSACTIONS
import com.foyer.budget.sync.SyncTables.UPSERT
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import java.time.YearMonth

/** Alerte affichée quand une dépense rapproche (ou fait dépasser) le plafond d'un intitulé. */
data class BudgetAlert(
    val subName: String,
    val month: YearMonth,
    val limitCents: Long,
    /** Total du mois pour cet intitulé, dépense en cours comprise. */
    val spentCents: Long,
) {
    enum class Level { NEAR, REACHED, OVER }

    val level: Level
        get() = when {
            spentCents > limitCents -> Level.OVER
            spentCents == limitCents -> Level.REACHED
            else -> Level.NEAR
        }
    val percent: Int get() = (spentCents * 100.0 / limitCents).toInt()

    companion object {
        /** Seuil d'alerte « presque atteint ». */
        const val NEAR_THRESHOLD = 0.8
    }
}

/**
 * Point d'accès unique aux données, partagé par tous les écrans.
 * Chaque modification locale est horodatée, signée par l'appareil et mise en file d'attente
 * pour la synchronisation Google Sheets ([onLocalChange] déclenche l'envoi dès qu'internet est là).
 */
class BudgetRepository(
    private val db: AppDatabase,
    val settings: SettingsStore,
    private val onLocalChange: () -> Unit = {},
) {
    val sync = SyncEngine(db, settings)

    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    /** Mois budgétaire affiché, partagé entre les écrans. */
    val selectedMonth: StateFlow<YearMonth> = _selectedMonth.asStateFlow()

    fun selectMonth(month: YearMonth) {
        _selectedMonth.value = month
    }

    private val categoryDao = db.categoryDao()
    private val memberDao = db.memberDao()
    private val transactionDao = db.transactionDao()
    private val budgetDao = db.budgetDao()
    private val outbox = db.outboxDao()

    // ---- Traçabilité et file d'attente ----
    private fun now() = System.currentTimeMillis()
    private val device get() = settings.deviceName.value

    private suspend fun queue(entity: String, uid: String, op: String = UPSERT, baseRev: Long = 0) =
        outbox.upsert(OutboxEntry(entity, uid, op, now(), baseRev))

    private suspend fun queueAll(entity: String, uids: List<String>) = uids.forEach { queue(entity, it) }

    /** Exécute une modification locale dans une transaction, puis demande une synchronisation. */
    private suspend fun <T> change(block: suspend () -> T): T {
        val result = db.withTransaction { block() }
        onLocalChange()
        return result
    }

    // ---- Catégories ----
    val catalog: Flow<Catalog> =
        combine(categoryDao.observeCategories(), categoryDao.observeSubCategories(), ::Catalog)

    suspend fun saveCategory(category: Category) = change {
        val c = category.copy(updatedAt = now(), updatedBy = device)
        if (c.id == 0L) categoryDao.insert(c.copy(position = categoryDao.nextCategoryPosition()))
        else categoryDao.update(c)
        queue(CATEGORIES, c.uid)
    }

    suspend fun deleteCategory(category: Category) = change {
        // Les opérations perdent leur catégorie ; les intitulés et leurs budgets disparaissent.
        val txUids = transactionDao.uidsForCategory(category.id)
        categoryDao.subCategoriesOf(category.id).forEach { sub -> queueSubDeletion(sub) }
        categoryDao.delete(category)
        queue(CATEGORIES, category.uid, DELETE)
        queueAll(TRANSACTIONS, txUids)
    }

    suspend fun saveSubCategory(sub: SubCategory, previousCategoryId: Long? = null) = change {
        val s = sub.copy(updatedAt = now(), updatedBy = device)
        if (s.id == 0L) {
            categoryDao.insert(s.copy(position = categoryDao.nextSubPosition(s.categoryId)))
        } else {
            categoryDao.update(s)
            if (previousCategoryId != null && previousCategoryId != s.categoryId) {
                categoryDao.moveTransactions(s.id, s.categoryId)
                queueAll(TRANSACTIONS, transactionDao.uidsForSub(s.id))
            }
        }
        queue(SUBS, s.uid)
    }

    suspend fun deleteSubCategory(sub: SubCategory) = change {
        val txUids = transactionDao.uidsForSub(sub.id)
        queueSubDeletion(sub)
        categoryDao.delete(sub)
        queueAll(TRANSACTIONS, txUids)
    }

    private suspend fun queueSubDeletion(sub: SubCategory) {
        budgetDao.forSub(sub.id).forEach { queue(BUDGETS, SyncTables.budgetUid(sub.uid, it.yearMonth), DELETE) }
        queue(SUBS, sub.uid, DELETE)
    }

    // ---- Membres ----
    fun members(): Flow<List<Member>> = memberDao.observeAll()

    suspend fun saveMember(member: Member) = change {
        val m = member.copy(updatedAt = now(), updatedBy = device)
        if (m.id == 0L) memberDao.insert(m) else memberDao.update(m)
        queue(MEMBERS, m.uid)
    }

    suspend fun deleteMember(member: Member) = change {
        val txUids = transactionDao.uidsForMember(member.id)
        memberDao.delete(member)
        queue(MEMBERS, member.uid, DELETE)
        queueAll(TRANSACTIONS, txUids)
    }

    // ---- Opérations ----
    fun transactions(month: YearMonth) = transactionDao.observeForMonth(month.key())
    fun drafts() = transactionDao.observeDrafts()
    fun allPostedTransactions() = transactionDao.observeAllPosted()
    fun monthlyTotals() = transactionDao.observeMonthlyTotals()
    fun aggregates(type: TransactionType) = transactionDao.observeAggregates(type)

    /** Épargnes (intitulés cochés « épargne ») : allocations (budgets ou opérations) et dépenses de chacune, par mois. */
    val savings: Flow<SavingsOverview> = kotlinx.coroutines.flow.combine(
        catalog, transactionDao.observeSavingsAllocations(), transactionDao.observeSavingsSpending(),
    ) { cat, alloc, spent -> SavingsOverview.build(cat, alloc, spent) }


    suspend fun getTransaction(id: Long) = transactionDao.getById(id)

    suspend fun saveTransaction(transaction: Transaction) = change {
        val t = transaction.copy(updatedAt = now(), updatedBy = device)
        transactionDao.upsert(t)
        queue(TRANSACTIONS, t.uid)
    }

    /** Comptabilise un brouillon : il entre dans les totaux et les budgets. */
    suspend fun postDraft(id: Long) = change {
        transactionDao.getById(id)?.takeIf { it.draft }?.let { t ->
            val posted = t.copy(draft = false, updatedAt = now(), updatedBy = device)
            transactionDao.upsert(posted)
            queue(TRANSACTIONS, posted.uid)
        }
    }

    suspend fun deleteTransaction(id: Long) = change {
        transactionDao.getById(id)?.let { t ->
            transactionDao.deleteById(id)
            queue(TRANSACTIONS, t.uid, DELETE, baseRev = t.syncRev)
        }
    }

    /**
     * Vérifie si une dépense de [amountCents] sur l'intitulé [subCategoryId] approche ou dépasse
     * son plafond du mois. [excludeTransactionId] : l'opération en cours de modification.
     */
    suspend fun budgetAlertFor(
        subCategoryId: Long,
        month: YearMonth,
        amountCents: Long,
        excludeTransactionId: Long,
    ): BudgetAlert? {
        val budget = budgetDao.get(subCategoryId, month.key()) ?: return null
        if (budget.limitCents <= 0) return null
        // Épargne : le budget est une allocation ; ses dépenses sont suivies sur le solde de l'épargne.
        if (categoryDao.subById(subCategoryId)?.isSavings == true) return null
        val spent = transactionDao.spentForSub(subCategoryId, month.key(), excludeTransactionId) + amountCents
        if (spent < budget.limitCents * BudgetAlert.NEAR_THRESHOLD) return null
        val name = categoryDao.subById(subCategoryId)?.name ?: "Cet intitulé"
        return BudgetAlert(name, month, budget.limitCents, spent)
    }

    // ---- Bilan du mois ----
    fun monthSummary(month: YearMonth): Flow<MonthSummary> =
        combine(transactions(month), catalog, budgets(month)) { txs, cat, budgets ->
            buildMonthSummary(month, txs, cat, budgets)
        }

    // ---- Budgets ----
    fun budgets(month: YearMonth) = budgetDao.observeForMonth(month.key())

    /**
     * Fixe (ou supprime si [limitCents] est vide) le plafond d'un intitulé pour un mois, avec sa description.
     * Enregistrer depuis l'écran vaut rectification : un éventuel conflit est marqué comme résolu.
     */
    suspend fun setBudget(subCategoryId: Long, month: YearMonth, limitCents: Long?, description: String = "") = change {
        val sub = categoryDao.subById(subCategoryId) ?: return@change
        val uid = SyncTables.budgetUid(sub.uid, month.key())
        val existing = budgetDao.get(subCategoryId, month.key())
        if (limitCents == null || limitCents <= 0) {
            budgetDao.delete(subCategoryId, month.key())
            queue(BUDGETS, uid, DELETE, baseRev = existing?.syncRev ?: 0)
        } else {
            budgetDao.upsert(
                Budget(
                    subCategoryId, month.key(), limitCents, now(), device,
                    description = description.trim(),
                    syncRev = existing?.syncRev ?: 0,
                    conflictCount = 0,
                    conflictDetails = null,
                )
            )
            queue(BUDGETS, uid)
        }
    }

    /**
     * Reprend les plafonds du mois précédent. [filter] limite la reprise à certains intitulés
     * (une catégorie, un seul intitulé…). Renvoie le nombre de plafonds repris.
     */
    suspend fun copyBudgetsFromPreviousMonth(month: YearMonth, filter: (Long) -> Boolean = { true }): Int = change {
        val previous = budgetDao.getForMonth(month.minusMonths(1).key()).filter { filter(it.subCategoryId) }
        val stamp = now()
        val current = budgetDao.getForMonth(month.key()).associateBy { it.subCategoryId }
        budgetDao.upsertAll(
            previous.map {
                it.copy(
                    yearMonth = month.key(), updatedAt = stamp, updatedBy = device,
                    syncRev = current[it.subCategoryId]?.syncRev ?: 0, conflictCount = 0, conflictDetails = null,
                )
            }
        )
        previous.forEach { b ->
            categoryDao.subById(b.subCategoryId)?.let { queue(BUDGETS, SyncTables.budgetUid(it.uid, month.key())) }
        }
        previous.size
    }

    suspend fun copyCategoryBudgets(categoryId: Long, month: YearMonth): Int {
        val ids = categoryDao.subCategoriesOf(categoryId).map { it.id }.toSet()
        return copyBudgetsFromPreviousMonth(month) { it in ids }
    }
}
