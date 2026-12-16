package com.foyer.budget.data

import androidx.annotation.StringRes
import com.foyer.budget.i18n.L10n
import com.foyer.budget.R
import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.util.UUID

/** Global identifier, the same on every device (used for sync). */
fun newUid(): String = UUID.randomUUID().toString()

enum class TransactionType { EXPENSE, INCOME }

/** Category type: expenses are either fixed or variable. */
enum class CategoryKind(@StringRes val labelRes: Int) {
    FIXED(R.string.fixed_expenses),
    VARIABLE(R.string.variable_expenses),
    INCOME(R.string.income_plural);

    val label: String get() = L10n.string(labelRes)

    val transactionType: TransactionType
        get() = if (this == INCOME) TransactionType.INCOME else TransactionType.EXPENSE

    companion object {
        val expenseKinds = listOf(FIXED, VARIABLE)
    }
}

@Entity(tableName = "categories", indices = [Index(value = ["uid"], unique = true)])
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: CategoryKind,
    val colorArgb: Long,
    val position: Int = 0,
    @ColumnInfo(defaultValue = "") val uid: String = newUid(),
    /** Icon key (see CategoryIcons), shared by all its sub-categories; empty = initial letter. */
    @ColumnInfo(defaultValue = "") val icon: String = "",
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    val updatedBy: String? = null,
    /**
     * Savings category (expense kinds only): all its sub-categories are savings, and it is shown in the
     * "Savings" section of Budgets instead of its fixed / variable section.
     */
    @ColumnInfo(defaultValue = "0") val isSavings: Boolean = false,
) {
    /** Section of Budgets the category belongs to (null: income). */
    val section: BudgetSection?
        get() = when {
            kind == CategoryKind.INCOME -> null
            isSavings -> BudgetSection.SAVINGS
            kind == CategoryKind.FIXED -> BudgetSection.FIXED
            else -> BudgetSection.VARIABLE
        }
}

/** Expense sections of Budgets, in display order (just below the income). */
enum class BudgetSection(@StringRes val labelRes: Int) {
    SAVINGS(R.string.savings_plural),
    FIXED(R.string.fixed_expenses),
    VARIABLE(R.string.variable_expenses);

    val label: String get() = L10n.string(labelRes)
}

/** How a section cap is entered: a fixed amount, or a percentage of the month's total income. */
enum class CapMode { AMOUNT, PERCENT }

/**
 * Cap of a Budgets section for a month: the allocations (budgets) of the section must not add up to more.
 * Either [amountCents] ([CapMode.AMOUNT]) or [percent] of the month's total income ([CapMode.PERCENT]).
 */
@Entity(tableName = "section_caps", primaryKeys = ["yearMonth", "section"])
data class SectionCap(
    val yearMonth: String,
    val section: BudgetSection,
    val mode: CapMode,
    val amountCents: Long? = null,
    val percent: Double? = null,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    val updatedBy: String? = null,
) {
    /** Cap in cents for a month whose total income is [incomeCents]. */
    fun capCents(incomeCents: Long): Long = when (mode) {
        CapMode.AMOUNT -> amountCents ?: 0
        CapMode.PERCENT -> Math.round(incomeCents * (percent ?: 0.0) / 100.0)
    }

    /** Identifier shared with the sheet: "FIXED_2026-12". */
    val uid: String get() = "${section.name}_$yearMonth"
}

/** Specific line item (e.g. "Loyer") attached to a category (e.g. "Logement & énergie"). */
@Entity(
    tableName = "sub_categories",
    foreignKeys = [
        ForeignKey(Category::class, ["id"], ["categoryId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("categoryId"), Index(value = ["uid"], unique = true)],
)
data class SubCategory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val name: String,
    val position: Int = 0,
    @ColumnInfo(defaultValue = "") val uid: String = newUid(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    val updatedBy: String? = null,
    /**
     * Savings sub-category: its transactions are expenses like any other (money set aside is
     * considered already spent), but they are also tracked and accumulated separately.
     */
    @ColumnInfo(defaultValue = "0") val isSavings: Boolean = false,
)

/** Household member (who paid / who received). */
@Entity(tableName = "members", indices = [Index(value = ["uid"], unique = true)])
data class Member(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "") val uid: String = newUid(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    val updatedBy: String? = null,
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(Category::class, ["id"], ["categoryId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(SubCategory::class, ["id"], ["subCategoryId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(Member::class, ["id"], ["memberId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [
        Index("categoryId"), Index("subCategoryId"), Index("memberId"), Index("budgetMonth"),
        Index(value = ["uid"], unique = true),
    ],
)
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Amount in cents, always positive; the direction is given by [type]. */
    val amountCents: Long,
    val type: TransactionType,
    val categoryId: Long?,
    val subCategoryId: Long?,
    val memberId: Long?,
    /** Actual date of the transaction. */
    val date: LocalDate,
    /**
     * Budget month the transaction is charged to ("yyyy-MM").
     * Usually the month of [date]; the following month for a salary received early
     * or an expense "already consumed" from that salary.
     */
    val budgetMonth: String,
    /** Expense made before the start of the month with that month's salary ("Déjà consommé"). */
    val preConsumed: Boolean = false,
    val note: String = "",
    /** Draft: visible in Operations but excluded from totals and budgets until it is posted. */
    @ColumnInfo(defaultValue = "0") val draft: Boolean = false,
    /**
     * Column inherited from the former "paid from savings" option (removed): kept in the database
     * and the sheet so their structure does not change, it is no longer read by any calculation.
     */
    val savingsSubId: Long? = null,
    /** Server revision of the known version (used to detect conflicts). */
    @ColumnInfo(defaultValue = "0") val syncRev: Long = 0,
    /** Number of merged conflicts not yet corrected (0 = none). */
    @ColumnInfo(defaultValue = "0") val conflictCount: Int = 0,
    /** Conflicting versions (JSON: device, date, amount, description). */
    val conflictDetails: String? = null,
    @ColumnInfo(defaultValue = "") val uid: String = newUid(),
    /** Time of the last change (ms) and the device that made it. */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    val updatedBy: String? = null,
)

/** Monthly limit for a sub-category. [yearMonth] in "yyyy-MM" format. */
@Entity(
    tableName = "budgets",
    primaryKeys = ["subCategoryId", "yearMonth"],
    foreignKeys = [
        ForeignKey(SubCategory::class, ["id"], ["subCategoryId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class Budget(
    val subCategoryId: Long,
    val yearMonth: String,
    val limitCents: Long,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    val updatedBy: String? = null,
    @ColumnInfo(defaultValue = "") val description: String = "",
    @ColumnInfo(defaultValue = "0") val syncRev: Long = 0,
    @ColumnInfo(defaultValue = "0") val conflictCount: Int = 0,
    val conflictDetails: String? = null,
    /** Budget entered as a quantity: unit price × quantity = [limitCents]. Null otherwise. */
    val unitPriceCents: Long? = null,
    val quantity: Double? = null,
    /** Due date of the payment (rent, subscription…): reminders are sent before it while unpaid. Null: none. */
    val dueDate: LocalDate? = null,
) {
    val isQuantity: Boolean get() = unitPriceCents != null && quantity != null
}

/**
 * Household project (building, wedding, trip…) with its own ledger: a target amount, fundings and expenses.
 * Project expenses never count in the monthly budget; they are paid from the project's fundings.
 */
@Entity(tableName = "projects", indices = [Index(value = ["uid"], unique = true)])
data class Project(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Total amount the project needs. */
    val targetCents: Long,
    val note: String = "",
    /** Finished project: shown apart, its ledger stays readable and editable. */
    val closed: Boolean = false,
    val uid: String = newUid(),
    /** Icon key (see ProjectIcons); empty = default flag. */
    @ColumnInfo(defaultValue = "") val icon: String = "",
    val updatedAt: Long = 0,
    val updatedBy: String? = null,
)

/** A project movement: money put into the project, or spent on it. */
enum class ProjectEntryType { EXPENSE, FUNDING }

@Entity(
    tableName = "project_entries",
    foreignKeys = [
        ForeignKey(Project::class, ["id"], ["projectId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(SubCategory::class, ["id"], ["savingsSubId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("projectId"), Index("savingsSubId"), Index(value = ["uid"], unique = true)],
)
data class ProjectEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val type: ProjectEntryType,
    /** Always positive; the direction is given by [type]. */
    val amountCents: Long,
    val date: LocalDate,
    /** What was bought, or a note on the funding. */
    val label: String = "",
    /**
     * Funding taken from a savings fund (savings sub-category): it is deducted from that fund's balance.
     * Null for an expense or a funding from another source.
     */
    val savingsSubId: Long? = null,
    /** Name of the funding source: the fund's name when it was chosen, or a free text (loan, gift…). */
    val sourceName: String = "",
    val uid: String = newUid(),
    val updatedAt: Long = 0,
    val updatedBy: String? = null,
)

/**
 * Queue of local changes not yet sent to Google Sheets.
 * A single entry per modified row: the most recent one.
 */
@Entity(tableName = "sync_outbox", primaryKeys = ["entity", "uid"])
data class OutboxEntry(
    val entity: String,
    val uid: String,
    /** "upsert" or "delete". */
    val op: String,
    val queuedAt: Long,
    /** Server revision known at the time of a deletion. */
    @ColumnInfo(defaultValue = "0") val baseRev: Long = 0,
)

// ---- Query projections ----

data class TransactionDetails(
    @Embedded val transaction: Transaction,
    val categoryName: String?,
    val categoryColor: Long?,
    val categoryKind: String?,
    val subCategoryName: String?,
    val memberName: String?,
    val categoryIcon: String? = null,
    /** The sub-category is savings: the transaction is an allocation to those savings. */
    val subIsSavings: Boolean = false,
    /**
     * Expense entered on a savings sub-category budgeted that month: the budget has already been allocated
     * (deducted from the month balance), the transaction is deducted from the savings.
     */
    val fromSavingsBudget: Boolean = false,
) {
    /** Main label: the sub-category if any, otherwise the category. */
    val title: String get() = subCategoryName ?: categoryName ?: L10n.string(R.string.uncategorized)
}

/** Budget with a due date, its sub-category and what was already spent on it that month. */
data class DueRow(
    @Embedded val budget: Budget,
    val subName: String,
    val isSavings: Boolean,
    val categoryName: String,
    val categoryIcon: String,
    val categoryColor: Long,
    val spentCents: Long,
) {
    /**
     * Left to pay: the limit minus the month's operations on it. For savings too: an operation on the fund
     * (e.g. the instalment itself, paid from the reserve) settles the due payment.
     */
    val remainingCents: Long get() = budget.limitCents - spentCents
}

/** Allocations (amounts set aside) of a savings fund for a month. */
data class SavingsAllocation(val month: String, val fundId: Long, val totalCents: Long)

/** Spending of a budgeted savings fund, per month and per category / sub-category. */
data class SavingsSpending(
    val month: String,
    val fundId: Long,
    val categoryId: Long?,
    val subCategoryId: Long?,
    val totalCents: Long,
)

data class MonthTotals(
    val month: String,
    val incomeCents: Long,
    val expenseCents: Long,
    val preConsumedCents: Long,
)

data class Aggregate(
    val month: String,
    val categoryId: Long?,
    val subCategoryId: Long?,
    val totalCents: Long,
)
