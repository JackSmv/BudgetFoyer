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
)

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
     * Left to pay. A savings budget is allocated without an operation (nothing tells whether it was set aside):
     * its whole limit stays due.
     */
    val remainingCents: Long get() = budget.limitCents - if (isSavings) 0 else spentCents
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
