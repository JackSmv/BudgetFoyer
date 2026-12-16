package com.foyer.budget.data

import com.foyer.budget.i18n.L10n
import com.foyer.budget.R
import androidx.room.withTransaction
import com.foyer.budget.sync.SyncEngine
import com.foyer.budget.sync.SyncTables
import com.foyer.budget.sync.SyncTables.BUDGETS
import com.foyer.budget.sync.SyncTables.CATEGORIES
import com.foyer.budget.sync.SyncTables.DELETE
import com.foyer.budget.sync.SyncTables.MEMBERS
import com.foyer.budget.sync.SyncTables.PROJECTS
import com.foyer.budget.sync.SyncTables.PROJECT_ENTRIES
import com.foyer.budget.sync.SyncTables.SECTION_CAPS
import com.foyer.budget.sync.SyncTables.SUBS
import com.foyer.budget.sync.SyncTables.TRANSACTIONS
import com.foyer.budget.sync.SyncTables.UPSERT
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import java.time.YearMonth

/** Budget of a sub-category and month that Budgets must scroll to and highlight. */
data class BudgetFocus(val subCategoryId: Long, val month: YearMonth)

/** Alert shown when an expense brings a sub-category close to (or over) its limit. */
data class BudgetAlert(
    val subName: String,
    val month: YearMonth,
    val limitCents: Long,
    /** Month total for this sub-category, including the expense being entered. */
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
        /** "Almost reached" alert threshold. */
        const val NEAR_THRESHOLD = 0.8
    }
}

/**
 * Single access point to the data, shared by all screens.
 * Every local change is timestamped, signed by the device and queued
 * for Google Sheets sync ([onLocalChange] triggers the upload as soon as internet is available).
 */
class BudgetRepository(
    private val db: AppDatabase,
    val settings: SettingsStore,
    private val onLocalChange: () -> Unit = {},
) {
    val sync = SyncEngine(db, settings)

    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    /** Budget month being displayed, shared between screens. */
    val selectedMonth: StateFlow<YearMonth> = _selectedMonth.asStateFlow()

    fun selectMonth(month: YearMonth) {
        _selectedMonth.value = month
    }

    private val _budgetFocus = MutableStateFlow<BudgetFocus?>(null)
    /** Budget to show in Budgets (opened from a due-date reminder), until that screen has scrolled to it. */
    val budgetFocus: StateFlow<BudgetFocus?> = _budgetFocus.asStateFlow()

    /** Shows [month] and asks Budgets to scroll to the budget of [subCategoryId] and highlight it. */
    fun focusBudget(subCategoryId: Long, month: YearMonth) {
        selectMonth(month)
        _budgetFocus.value = BudgetFocus(subCategoryId, month)
    }

    fun clearBudgetFocus() {
        _budgetFocus.value = null
    }

    private val categoryDao = db.categoryDao()
    private val memberDao = db.memberDao()
    private val transactionDao = db.transactionDao()
    private val budgetDao = db.budgetDao()
    private val outbox = db.outboxDao()
    private val capDao = db.sectionCapDao()
    private val projectDao = db.projectDao()

    // ---- Traceability and queue ----
    private fun now() = System.currentTimeMillis()
    private val device get() = settings.deviceName.value

    /** Set when the current [change] queued something to send. */
    private var queued = false

    private suspend fun queue(entity: String, uid: String, op: String = UPSERT, baseRev: Long = 0) {
        outbox.upsert(OutboxEntry(entity, uid, op, now(), baseRev))
        queued = true
    }

    private suspend fun queueAll(entity: String, uids: List<String>) = uids.forEach { queue(entity, it) }

    /**
     * Runs a local change in a transaction, then requests a sync, only if something was queued:
     * an action that changes nothing (copy with nothing to copy, budget refused by a cap…) sends nothing.
     */
    private suspend fun <T> change(block: suspend () -> T): T {
        var sent = false
        val result = db.withTransaction {
            queued = false
            block().also { sent = queued }
        }
        if (sent) onLocalChange()
        return result
    }

    // ---- Categories ----
    val catalog: Flow<Catalog> =
        combine(categoryDao.observeCategories(), categoryDao.observeSubCategories(), ::Catalog)

    suspend fun saveCategory(category: Category) = change {
        // Income cannot be savings.
        val c = category.copy(updatedAt = now(), updatedBy = device, isSavings = category.isSavings && category.kind != CategoryKind.INCOME)
        val id = if (c.id == 0L) categoryDao.insert(c.copy(position = categoryDao.nextCategoryPosition()))
        else c.id.also { categoryDao.update(c) }
        queue(CATEGORIES, c.uid)
        // A savings category makes all its sub-categories savings.
        if (c.isSavings) {
            categoryDao.subCategoriesOf(id).filterNot { it.isSavings }.forEach { s ->
                categoryDao.update(s.copy(isSavings = true, updatedAt = now(), updatedBy = device))
                queue(SUBS, s.uid)
            }
        }
    }

    suspend fun deleteCategory(category: Category) = change {
        // Transactions lose their category; sub-categories and their budgets are removed.
        val txUids = transactionDao.uidsForCategory(category.id)
        val subs = categoryDao.subCategoriesOf(category.id)
        val fundingUids = subs.flatMap { projectDao.entryUidsForFund(it.id) }
        subs.forEach { sub -> queueSubDeletion(sub) }
        categoryDao.delete(category)
        queueAll(PROJECT_ENTRIES, fundingUids)
        queue(CATEGORIES, category.uid, DELETE)
        queueAll(TRANSACTIONS, txUids)
    }

    suspend fun saveSubCategory(sub: SubCategory, previousCategoryId: Long? = null) = change {
        // Every sub-category of a savings category is savings.
        val forced = categoryDao.categoryById(sub.categoryId)?.isSavings == true
        val s = sub.copy(updatedAt = now(), updatedBy = device, isSavings = sub.isSavings || forced)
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
        val fundingUids = projectDao.entryUidsForFund(sub.id)
        queueSubDeletion(sub)
        categoryDao.delete(sub)
        queueAll(TRANSACTIONS, txUids)
        // Project fundings keep the fund's name as a plain source.
        queueAll(PROJECT_ENTRIES, fundingUids)
    }

    private suspend fun queueSubDeletion(sub: SubCategory) {
        budgetDao.forSub(sub.id).forEach { queue(BUDGETS, SyncTables.budgetUid(sub.uid, it.yearMonth), DELETE) }
        queue(SUBS, sub.uid, DELETE)
    }

    // ---- Members ----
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

    // ---- Transactions ----
    fun transactions(month: YearMonth) = transactionDao.observeForMonth(month.key())
    fun drafts() = transactionDao.observeDrafts()
    fun allPostedTransactions() = transactionDao.observeAllPosted()
    fun monthlyTotals() = transactionDao.observeMonthlyTotals()
    fun aggregates(type: TransactionType) = transactionDao.observeAggregates(type)

    /** Savings (sub-categories flagged "savings"): allocations (budgets or transactions) and spending of each, per month. */
    val savings: Flow<SavingsOverview> = kotlinx.coroutines.flow.combine(
        catalog, transactionDao.observeSavingsAllocations(), transactionDao.observeSavingsSpending(),
        projectDao.observeSavingsFundings(),
    ) { cat, alloc, spent, projects -> SavingsOverview.build(cat, alloc, spent, projects) }


    suspend fun getTransaction(id: Long) = transactionDao.getById(id)

    suspend fun saveTransaction(transaction: Transaction) = change {
        val t = transaction.copy(updatedAt = now(), updatedBy = device)
        transactionDao.upsert(t)
        queue(TRANSACTIONS, t.uid)
    }

    /** Posts a draft: it now counts in totals and budgets. */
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
     * Checks whether an expense of [amountCents] on sub-category [subCategoryId] approaches or exceeds
     * its monthly limit. [excludeTransactionId]: the transaction being edited.
     */
    suspend fun budgetAlertFor(
        subCategoryId: Long,
        month: YearMonth,
        amountCents: Long,
        excludeTransactionId: Long,
    ): BudgetAlert? {
        val budget = budgetDao.get(subCategoryId, month.key()) ?: return null
        if (budget.limitCents <= 0) return null
        // Savings: the budget is an allocation; its spending is tracked against the savings balance.
        if (categoryDao.subById(subCategoryId)?.isSavings == true) return null
        val spent = transactionDao.spentForSub(subCategoryId, month.key(), excludeTransactionId) + amountCents
        if (spent < budget.limitCents * BudgetAlert.NEAR_THRESHOLD) return null
        val name = categoryDao.subById(subCategoryId)?.name ?: L10n.string(R.string.this_item)
        return BudgetAlert(name, month, budget.limitCents, spent)
    }

    // ---- Projects ----
    /** Every project with its ledger (open projects first, then by name). */
    val projects: Flow<List<ProjectSummary>> =
        combine(projectDao.observeProjects(), projectDao.observeEntries(), ::buildProjectSummaries)

    /** Creates or updates a project. Returns its id. */
    suspend fun saveProject(project: Project): Long = change {
        val p = project.copy(name = project.name.trim(), note = project.note.trim(), updatedAt = now(), updatedBy = device)
        val id = if (p.id == 0L) projectDao.insert(p) else p.id.also { projectDao.update(p) }
        queue(PROJECTS, p.uid)
        id
    }

    /** Deletes a project and its whole ledger (savings fundings go back to their fund). */
    suspend fun deleteProject(projectId: Long) = change {
        val p = projectDao.projectById(projectId) ?: return@change
        projectDao.entriesOf(p.id).forEach { queue(PROJECT_ENTRIES, it.uid, DELETE) }
        projectDao.delete(p)
        queue(PROJECTS, p.uid, DELETE)
    }

    suspend fun saveProjectEntry(entry: ProjectEntry) = change {
        val e = entry.copy(
            label = entry.label.trim(),
            sourceName = entry.sourceName.trim(),
            savingsSubId = entry.savingsSubId.takeIf { entry.type == ProjectEntryType.FUNDING },
            updatedAt = now(), updatedBy = device,
        )
        projectDao.upsert(e)
        queue(PROJECT_ENTRIES, e.uid)
    }

    suspend fun deleteProjectEntry(id: Long) = change {
        projectDao.entryById(id)?.let { e ->
            projectDao.deleteEntry(id)
            queue(PROJECT_ENTRIES, e.uid, DELETE)
        }
    }

    // ---- Month summary ----
    fun monthSummary(month: YearMonth): Flow<MonthSummary> =
        combine(transactions(month), catalog, budgets(month)) { txs, cat, budgets ->
            buildMonthSummary(month, txs, cat, budgets)
        }

    // ---- Budgets ----
    fun budgets(month: YearMonth) = budgetDao.observeForMonth(month.key())

    /**
     * Sets (or removes when [limitCents] is empty) a sub-category's limit for a month, with its description.
     * Saving from the screen counts as a correction: any conflict is marked as resolved.
     */
    /** [unitPriceCents] and [quantity]: budget entered as a quantity (the limit is then their product). */
    suspend fun setBudget(
        subCategoryId: Long,
        month: YearMonth,
        limitCents: Long?,
        description: String = "",
        unitPriceCents: Long? = null,
        quantity: Double? = null,
        dueDate: java.time.LocalDate? = null,
    ): Boolean = change {
        val sub = categoryDao.subById(subCategoryId) ?: return@change false
        val uid = SyncTables.budgetUid(sub.uid, month.key())
        val existing = budgetDao.get(subCategoryId, month.key())
        // The section's allocations must stay within its cap (the screen already prevents it).
        if (limitCents != null && limitCents > 0) {
            val sections = sectionResolver()
            val section = sections(subCategoryId)
            if (section != null) {
                val allocated = budgetDao.getForMonth(month.key()).filter { sections(it.subCategoryId) == section }.sumOf { it.limitCents }
                if (!capAllows(capCents(month, section), allocated, existing?.limitCents ?: 0, limitCents)) return@change false
            }
        }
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
                    unitPriceCents = unitPriceCents?.takeIf { quantity != null },
                    quantity = quantity?.takeIf { unitPriceCents != null },
                    dueDate = dueDate,
                )
            )
            queue(BUDGETS, uid)
        }
        true
    }

    /** Section of each sub-category (from its category), read from the database. */
    private suspend fun sectionResolver(): (Long) -> BudgetSection? {
        val categories = categoryDao.allCategories().associateBy { it.id }
        val subs = categoryDao.allSubs().associate { it.id to categories[it.categoryId]?.section }
        return { subs[it] }
    }

    /** Cap of [section] for [month] in cents, or null without a cap. */
    private suspend fun capCents(month: YearMonth, section: BudgetSection): Long? =
        capDao.get(month.key(), section)?.capCents(transactionDao.incomeForMonth(month.key()))

    // ---- Section caps ----
    fun sectionCaps(month: YearMonth): Flow<List<SectionCap>> = capDao.observeForMonth(month.key())

    /** Sets the cap of a section for a month (fixed amount or percentage of the month's income). */
    suspend fun setSectionCap(month: YearMonth, section: BudgetSection, mode: CapMode, amountCents: Long?, percent: Double?) = change {
        val cap = SectionCap(
            month.key(), section, mode,
            amountCents = amountCents.takeIf { mode == CapMode.AMOUNT },
            percent = percent.takeIf { mode == CapMode.PERCENT },
            updatedAt = now(), updatedBy = device,
        )
        capDao.upsert(cap)
        queue(SECTION_CAPS, cap.uid)
    }

    suspend fun removeSectionCap(month: YearMonth, section: BudgetSection) = change {
        capDao.delete(month.key(), section)
        queue(SECTION_CAPS, SectionCap(month.key(), section, CapMode.AMOUNT).uid, DELETE)
    }

    /**
     * Copies the previous month's limits. [filter] restricts the copy to some sub-categories
     * (one category, a single sub-category…). Returns the number of limits copied.
     */
    suspend fun copyBudgetsFromPreviousMonth(
        month: YearMonth,
        /** Also copies the section caps (the "copy all" button). */
        withCaps: Boolean = false,
        filter: (Long) -> Boolean = { true },
    ): CopyResult = change {
        val stamp = now()
        if (withCaps) {
            capDao.getForMonth(month.minusMonths(1).key()).forEach { c ->
                val copy = c.copy(yearMonth = month.key(), updatedAt = stamp, updatedBy = device)
                capDao.upsert(copy)
                queue(SECTION_CAPS, copy.uid)
            }
        }
        val candidates = budgetDao.getForMonth(month.minusMonths(1).key()).filter { filter(it.subCategoryId) }
        val currentList = budgetDao.getForMonth(month.key())
        val income = transactionDao.incomeForMonth(month.key())
        val caps = capDao.getForMonth(month.key()).associate { it.section to it.capCents(income) }
        // Budgets that would push their section over its cap are not copied.
        val previous = budgetsWithinCaps(candidates, currentList, sectionResolver()) { caps[it] }
        val current = currentList.associateBy { it.subCategoryId }
        budgetDao.upsertAll(
            previous.map {
                it.copy(
                    yearMonth = month.key(), updatedAt = stamp, updatedBy = device,
                    // Same day of the following month (clamped to its length: 31 → 30, 28…).
                    dueDate = it.dueDate?.plusMonths(1),
                    syncRev = current[it.subCategoryId]?.syncRev ?: 0, conflictCount = 0, conflictDetails = null,
                )
            }
        )
        previous.forEach { b ->
            categoryDao.subById(b.subCategoryId)?.let { queue(BUDGETS, SyncTables.budgetUid(it.uid, month.key())) }
        }
        CopyResult(previous.size, candidates.size - previous.size)
    }

    suspend fun copyCategoryBudgets(categoryId: Long, month: YearMonth): CopyResult {
        val ids = categoryDao.subCategoriesOf(categoryId).map { it.id }.toSet()
        return copyBudgetsFromPreviousMonth(month) { it in ids }
    }
}
