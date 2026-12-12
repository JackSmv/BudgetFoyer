package com.foyer.budget.ui.transactions

import androidx.annotation.StringRes
import com.foyer.budget.R
import com.foyer.budget.data.CategoryKind
import com.foyer.budget.data.TransactionDetails
import com.foyer.budget.data.TransactionType
import com.foyer.budget.i18n.L10n
import java.time.LocalDate

/**
 * A level the operations list can be grouped by. Several can be combined: they nest in
 * declaration order (charge kind, then category, then day).
 */
enum class GroupDim(
    @StringRes val labelRes: Int,
    /** Lowercase name used in the chip summary ("Par type › catégorie"). */
    @StringRes val shortRes: Int,
    /** What the level contains, shown in the grouping sheet. */
    @StringRes val exampleRes: Int,
) {
    KIND(R.string.charge_kind, R.string.charge_kind_short, R.string.group_kind_example),
    CATEGORY(R.string.category, R.string.category_short, R.string.group_category_example),
    DAY(R.string.day, R.string.day_short, R.string.group_day_example);

    val label: String get() = L10n.string(labelRes)
    val shortLabel: String get() = L10n.string(shortRes)
}

/** One group of operations; [children] holds the next grouping level, if any. */
data class OperationGroup(
    /** Unique within the whole list (path of the parent groups). */
    val key: String,
    val dim: GroupDim,
    val title: String,
    val colorArgb: Long? = null,
    val icon: String? = null,
    val day: LocalDate? = null,
    val items: List<TransactionDetails>,
    val children: List<OperationGroup> = emptyList(),
    /** Operation type of the group (the most frequent one): its share is measured against the same type. */
    val type: TransactionType = TransactionType.EXPENSE,
    /** Amount of the parent's operations of the same [type] (whole list for an outermost group). */
    val shareBaseCents: Long = 0,
    /** Charge kind of a [GroupDim.KIND] group (null: uncategorized). */
    val kind: CategoryKind? = null,
) {
    val totalCents get() = items.sumOf { it.signedCents }
    val amountCents get() = items.sumOf { it.transaction.amountCents }
}

/** Charge kind of an operation; an uncategorized income still counts as income. */
val TransactionDetails.kind: CategoryKind?
    get() = categoryKind?.let { k -> CategoryKind.entries.firstOrNull { it.name == k } }
        ?: CategoryKind.INCOME.takeIf { transaction.type == TransactionType.INCOME }

/**
 * Groups [items] (already sorted newest first) level by level following [dims].
 * Kinds keep their natural order, categories are sorted by weight, days stay newest first.
 */
fun groupOperations(items: List<TransactionDetails>, dims: List<GroupDim>, parentKey: String = ""): List<OperationGroup> {
    val dim = dims.firstOrNull() ?: return emptyList()
    val rest = dims.drop(1)
    fun group(id: Any?, list: List<TransactionDetails>, title: String, color: Long? = null, icon: String? = null, day: LocalDate? = null, kind: CategoryKind? = null): OperationGroup {
        val key = "$parentKey/${dim.name}:$id"
        val type = list.groupingBy { it.transaction.type }.eachCount().maxByOrNull { it.value }!!.key
        val base = items.filter { it.transaction.type == type }.sumOf { it.transaction.amountCents }
        return OperationGroup(key, dim, title, color, icon, day, list, groupOperations(list, rest, key), type, base, kind)
    }
    val uncategorized = L10n.string(R.string.uncategorized)
    return when (dim) {
        GroupDim.KIND -> items.groupBy { it.kind }.entries
            .sortedBy { it.key?.ordinal ?: Int.MAX_VALUE }
            .map { (kind, list) -> group(kind, list, kind?.label ?: uncategorized, kind = kind) }
        GroupDim.CATEGORY -> items.groupBy { it.transaction.categoryId }
            .map { (id, list) -> group(id, list, list.first().categoryName ?: uncategorized, list.first().categoryColor, list.first().categoryIcon) }
            .sortedByDescending { kotlin.math.abs(it.totalCents) }
        GroupDim.DAY -> items.groupBy { it.transaction.date }
            .map { (day, list) -> group(day, list, day.toString(), day = day) }
    }
}

/** Every group of the tree, outermost first (depth-first). */
fun List<OperationGroup>.flatten(): List<OperationGroup> = flatMap { listOf(it) + it.children.flatten() }
