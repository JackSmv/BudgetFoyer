package com.foyer.budget.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY position, name COLLATE NOCASE")
    fun observeCategories(): Flow<List<Category>>

    @Query("SELECT * FROM sub_categories ORDER BY position, name COLLATE NOCASE")
    fun observeSubCategories(): Flow<List<SubCategory>>

    @Query("SELECT * FROM sub_categories WHERE categoryId = :categoryId")
    suspend fun subCategoriesOf(categoryId: Long): List<SubCategory>

    @Query("SELECT * FROM categories WHERE isSavings = 1") suspend fun savingsCategories(): List<Category>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM categories")
    suspend fun nextCategoryPosition(): Int

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM sub_categories WHERE categoryId = :categoryId")
    suspend fun nextSubPosition(categoryId: Long): Int

    @Insert suspend fun insert(category: Category): Long
    @Update suspend fun update(category: Category)
    @Delete suspend fun delete(category: Category)

    @Insert suspend fun insert(sub: SubCategory): Long
    @Update suspend fun update(sub: SubCategory)
    @Delete suspend fun delete(sub: SubCategory)

    @Query("SELECT * FROM categories") suspend fun allCategories(): List<Category>
    @Query("SELECT * FROM sub_categories") suspend fun allSubs(): List<SubCategory>
    @Query("SELECT * FROM categories WHERE uid = :uid") suspend fun categoryByUid(uid: String): Category?
    @Query("SELECT * FROM sub_categories WHERE uid = :uid") suspend fun subByUid(uid: String): SubCategory?
    @Query("SELECT * FROM categories WHERE id = :id") suspend fun categoryById(id: Long): Category?
    @Query("SELECT * FROM sub_categories WHERE id = :id") suspend fun subById(id: Long): SubCategory?

    /** When a sub-category moves to another category, its history follows it. */
    @Query("UPDATE transactions SET categoryId = :categoryId WHERE subCategoryId = :subCategoryId")
    suspend fun moveTransactions(subCategoryId: Long, categoryId: Long)
}

@Dao
interface MemberDao {
    @Query("SELECT * FROM members ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Member>>

    @Query("SELECT * FROM members") suspend fun all(): List<Member>
    @Query("SELECT * FROM members WHERE uid = :uid") suspend fun byUid(uid: String): Member?
    @Query("SELECT * FROM members WHERE id = :id") suspend fun byId(id: Long): Member?

    @Insert suspend fun insert(member: Member): Long
    @Update suspend fun update(member: Member)
    @Delete suspend fun delete(member: Member)
}

/**
 * True (1) when transaction `t` is an expense entered on a savings sub-category budgeted for its month:
 * the budget is the allocation (already deducted from the month balance) and the transaction is spending from those savings.
 */
const val SAVINGS_BUDGET_TX = """(t.type = 'EXPENSE' AND EXISTS (
    SELECT 1 FROM budgets sb JOIN sub_categories ss ON ss.id = sb.subCategoryId
    WHERE ss.isSavings = 1 AND sb.subCategoryId = t.subCategoryId AND sb.yearMonth = t.budgetMonth AND sb.limitCents > 0))"""

@Dao
interface TransactionDao {
    @Query(
        """
        SELECT t.*, c.name AS categoryName, c.colorArgb AS categoryColor, c.kind AS categoryKind, c.icon AS categoryIcon,
               s.name AS subCategoryName, m.name AS memberName,
               COALESCE(s.isSavings, 0) AS subIsSavings,
               $SAVINGS_BUDGET_TX AS fromSavingsBudget
        FROM transactions t
        LEFT JOIN categories c ON c.id = t.categoryId
        LEFT JOIN sub_categories s ON s.id = t.subCategoryId
        LEFT JOIN members m ON m.id = t.memberId
        WHERE t.budgetMonth = :month AND t.draft = 0
        ORDER BY t.date DESC, t.id DESC
        """
    )
    fun observeForMonth(month: String): Flow<List<TransactionDetails>>

    /** All drafts, whatever the month. */
    @Query(
        """
        SELECT t.*, c.name AS categoryName, c.colorArgb AS categoryColor, c.kind AS categoryKind, c.icon AS categoryIcon,
               s.name AS subCategoryName, m.name AS memberName,
               COALESCE(s.isSavings, 0) AS subIsSavings,
               $SAVINGS_BUDGET_TX AS fromSavingsBudget
        FROM transactions t
        LEFT JOIN categories c ON c.id = t.categoryId
        LEFT JOIN sub_categories s ON s.id = t.subCategoryId
        LEFT JOIN members m ON m.id = t.memberId
        WHERE t.draft = 1
        ORDER BY t.date DESC, t.id DESC
        """
    )
    fun observeDrafts(): Flow<List<TransactionDetails>>

    /** All posted transactions, across all months (search). */
    @Query(
        """
        SELECT t.*, c.name AS categoryName, c.colorArgb AS categoryColor, c.kind AS categoryKind, c.icon AS categoryIcon,
               s.name AS subCategoryName, m.name AS memberName,
               COALESCE(s.isSavings, 0) AS subIsSavings,
               $SAVINGS_BUDGET_TX AS fromSavingsBudget
        FROM transactions t
        LEFT JOIN categories c ON c.id = t.categoryId
        LEFT JOIN sub_categories s ON s.id = t.subCategoryId
        LEFT JOIN members m ON m.id = t.memberId
        WHERE t.draft = 0
        ORDER BY t.date DESC, t.id DESC
        """
    )
    fun observeAllPosted(): Flow<List<TransactionDetails>>

    @Query(
        """
        SELECT month, SUM(inc) AS incomeCents, SUM(exp) AS expenseCents, SUM(pre) AS preConsumedCents
        FROM (
            SELECT t.budgetMonth AS month,
                   CASE WHEN t.type = 'INCOME' THEN t.amountCents ELSE 0 END AS inc,
                   CASE WHEN t.type = 'EXPENSE' THEN t.amountCents ELSE 0 END AS exp,
                   CASE WHEN t.type = 'EXPENSE' AND t.preConsumed = 1 THEN t.amountCents ELSE 0 END AS pre
            FROM transactions t
            WHERE t.draft = 0 AND NOT $SAVINGS_BUDGET_TX
            UNION ALL
            SELECT b.yearMonth, 0, b.limitCents, 0
            FROM budgets b JOIN sub_categories s ON s.id = b.subCategoryId
            WHERE s.isSavings = 1 AND b.limitCents > 0
        )
        GROUP BY month
        ORDER BY month
        """
    )
    fun observeMonthlyTotals(): Flow<List<MonthTotals>>

    @Query(
        """
        SELECT month, categoryId, subCategoryId, SUM(amount) AS totalCents
        FROM (
            SELECT t.budgetMonth AS month, t.categoryId, t.subCategoryId, t.amountCents AS amount
            FROM transactions t
            WHERE t.type = :type AND t.draft = 0 AND NOT $SAVINGS_BUDGET_TX
            UNION ALL
            SELECT b.yearMonth, s.categoryId, b.subCategoryId, b.limitCents
            FROM budgets b JOIN sub_categories s ON s.id = b.subCategoryId
            WHERE :type = 'EXPENSE' AND s.isSavings = 1 AND b.limitCents > 0
        )
        GROUP BY month, categoryId, subCategoryId
        """
    )
    fun observeAggregates(type: TransactionType): Flow<List<Aggregate>>

    /**
     * Amounts allocated to each savings fund, per month: the savings sub-category's budget when it has one,
     * otherwise the transactions entered on that sub-category.
     */
    @Query(
        """
        SELECT b.yearMonth AS month, b.subCategoryId AS fundId, b.limitCents AS totalCents
        FROM budgets b JOIN sub_categories s ON s.id = b.subCategoryId
        WHERE s.isSavings = 1 AND b.limitCents > 0
        UNION ALL
        SELECT t.budgetMonth AS month, t.subCategoryId AS fundId, SUM(t.amountCents) AS totalCents
        FROM transactions t JOIN sub_categories s ON s.id = t.subCategoryId
        WHERE t.type = 'EXPENSE' AND t.draft = 0 AND s.isSavings = 1 AND NOT $SAVINGS_BUDGET_TX
        GROUP BY t.budgetMonth, t.subCategoryId
        """
    )
    fun observeSavingsAllocations(): Flow<List<SavingsAllocation>>

    /** Spending of each savings fund, per month and category: transactions on a savings sub-category budgeted that month. */
    @Query(
        """
        SELECT t.budgetMonth AS month, t.subCategoryId AS fundId,
               t.categoryId, t.subCategoryId, SUM(t.amountCents) AS totalCents
        FROM transactions t
        WHERE t.draft = 0 AND $SAVINGS_BUDGET_TX
        GROUP BY t.budgetMonth, t.subCategoryId, t.categoryId
        """
    )
    fun observeSavingsSpending(): Flow<List<SavingsSpending>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): Transaction?

    @Query("SELECT * FROM transactions WHERE uid = :uid") suspend fun byUid(uid: String): Transaction?
    @Query("SELECT * FROM transactions") suspend fun all(): List<Transaction>
    @Query("SELECT uid FROM transactions WHERE subCategoryId = :subCategoryId")
    suspend fun uidsForSub(subCategoryId: Long): List<String>

    @Query("SELECT uid FROM transactions WHERE categoryId = :categoryId")
    suspend fun uidsForCategory(categoryId: Long): List<String>

    @Query("SELECT uid FROM transactions WHERE memberId = :memberId")
    suspend fun uidsForMember(memberId: Long): List<String>

    /** Expenses already charged to a sub-category for a month, excluding transaction [excludeId]. */
    @Query(
        """
        SELECT COALESCE(SUM(amountCents), 0) FROM transactions
        WHERE subCategoryId = :subCategoryId AND budgetMonth = :month AND type = 'EXPENSE' AND draft = 0 AND id != :excludeId
        """
    )
    suspend fun spentForSub(subCategoryId: Long, month: String, excludeId: Long): Long

    /** Posted income of a budget month (the base of a section cap in percent). */
    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM transactions WHERE budgetMonth = :month AND type = 'INCOME' AND draft = 0")
    suspend fun incomeForMonth(month: String): Long

    @Upsert suspend fun upsert(transaction: Transaction): Long

    @Query("UPDATE transactions SET syncRev = :rev WHERE uid = :uid")
    suspend fun setSyncRev(uid: String, rev: Long)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE yearMonth = :month")
    fun observeForMonth(month: String): Flow<List<Budget>>

    @Query("SELECT * FROM budgets WHERE yearMonth = :month")
    suspend fun getForMonth(month: String): List<Budget>

    @Query("SELECT * FROM budgets WHERE subCategoryId = :subCategoryId AND yearMonth = :month")
    suspend fun get(subCategoryId: Long, month: String): Budget?

    @Query("SELECT * FROM budgets") suspend fun all(): List<Budget>

    /**
     * Budgets due between [from] and [to] (epoch days, inclusive), with their sub-category, category and
     * the posted expenses of their month on that sub-category. Observed: updates when an expense is entered.
     */
    @Query(
        """
        SELECT b.*, s.name AS subName, s.isSavings AS isSavings, c.name AS categoryName, c.icon AS categoryIcon,
               c.colorArgb AS categoryColor,
               (SELECT COALESCE(SUM(t.amountCents), 0) FROM transactions t
                WHERE t.subCategoryId = b.subCategoryId AND t.budgetMonth = b.yearMonth
                  AND t.type = 'EXPENSE' AND t.draft = 0) AS spentCents
        FROM budgets b JOIN sub_categories s ON s.id = b.subCategoryId JOIN categories c ON c.id = s.categoryId
        WHERE b.dueDate IS NOT NULL AND b.dueDate BETWEEN :from AND :to
        ORDER BY b.dueDate, s.name
        """
    )
    fun observeDue(from: Long, to: Long): Flow<List<DueRow>>
    @Query("SELECT * FROM budgets WHERE subCategoryId = :subCategoryId") suspend fun forSub(subCategoryId: Long): List<Budget>

    @Upsert suspend fun upsert(budget: Budget)

    @Query("UPDATE budgets SET syncRev = :rev WHERE subCategoryId = :subCategoryId AND yearMonth = :month")
    suspend fun setSyncRev(subCategoryId: Long, month: String, rev: Long)
    @Upsert suspend fun upsertAll(budgets: List<Budget>)

    @Query("DELETE FROM budgets WHERE subCategoryId = :subCategoryId AND yearMonth = :month")
    suspend fun delete(subCategoryId: Long, month: String)
}

@Dao
interface OutboxDao {
    @Upsert suspend fun upsert(entry: OutboxEntry)
    @Upsert suspend fun upsertAll(entries: List<OutboxEntry>)

    @Query("SELECT * FROM sync_outbox ORDER BY queuedAt")
    suspend fun all(): List<OutboxEntry>

    @Query("SELECT COUNT(*) FROM sync_outbox")
    fun observeCount(): Flow<Int>

    @Query("SELECT EXISTS(SELECT 1 FROM sync_outbox WHERE entity = :entity AND uid = :uid)")
    suspend fun isPending(entity: String, uid: String): Boolean

    /** Removes the entry only if it has not been modified in the meantime. */
    @Query("DELETE FROM sync_outbox WHERE entity = :entity AND uid = :uid AND queuedAt = :queuedAt")
    suspend fun remove(entity: String, uid: String, queuedAt: Long)
}

@Dao
interface SectionCapDao {
    @Query("SELECT * FROM section_caps WHERE yearMonth = :month")
    fun observeForMonth(month: String): Flow<List<SectionCap>>

    @Query("SELECT * FROM section_caps WHERE yearMonth = :month")
    suspend fun getForMonth(month: String): List<SectionCap>

    @Query("SELECT * FROM section_caps WHERE yearMonth = :month AND section = :section")
    suspend fun get(month: String, section: BudgetSection): SectionCap?

    @Query("SELECT * FROM section_caps") suspend fun all(): List<SectionCap>

    @Upsert suspend fun upsert(cap: SectionCap)

    @Query("DELETE FROM section_caps WHERE yearMonth = :month AND section = :section")
    suspend fun delete(month: String, section: BudgetSection)
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY closed, name COLLATE NOCASE")
    fun observeProjects(): Flow<List<Project>>

    @Query("SELECT * FROM project_entries")
    fun observeEntries(): Flow<List<ProjectEntry>>

    /** Fundings taken from each savings fund, per month of their date (dates are stored as epoch days). */
    @Query(
        """
        SELECT strftime('%Y-%m', e.date * 86400, 'unixepoch') AS month, e.savingsSubId AS fundId, SUM(e.amountCents) AS totalCents
        FROM project_entries e
        WHERE e.type = 'FUNDING' AND e.savingsSubId IS NOT NULL
        GROUP BY month, e.savingsSubId
        """
    )
    fun observeSavingsFundings(): Flow<List<ProjectFunding>>

    @Query("SELECT * FROM projects") suspend fun allProjects(): List<Project>
    @Query("SELECT * FROM project_entries") suspend fun allEntries(): List<ProjectEntry>
    @Query("SELECT * FROM projects WHERE id = :id") suspend fun projectById(id: Long): Project?
    @Query("SELECT * FROM projects WHERE uid = :uid") suspend fun projectByUid(uid: String): Project?
    @Query("SELECT * FROM project_entries WHERE id = :id") suspend fun entryById(id: Long): ProjectEntry?
    @Query("SELECT * FROM project_entries WHERE uid = :uid") suspend fun entryByUid(uid: String): ProjectEntry?
    @Query("SELECT * FROM project_entries WHERE projectId = :projectId") suspend fun entriesOf(projectId: Long): List<ProjectEntry>
    @Query("SELECT uid FROM project_entries WHERE savingsSubId = :subId") suspend fun entryUidsForFund(subId: Long): List<String>

    @Insert suspend fun insert(project: Project): Long
    @Update suspend fun update(project: Project)
    @Delete suspend fun delete(project: Project)

    @Upsert suspend fun upsert(entry: ProjectEntry): Long
    @Query("DELETE FROM project_entries WHERE id = :id") suspend fun deleteEntry(id: Long)
}
