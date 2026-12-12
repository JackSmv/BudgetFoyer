package com.foyer.budget

import com.foyer.budget.data.CategoryKind
import com.foyer.budget.data.Transaction
import com.foyer.budget.data.TransactionDetails
import com.foyer.budget.data.TransactionType
import com.foyer.budget.ui.transactions.GroupDim
import com.foyer.budget.ui.transactions.groupOperations
import com.foyer.budget.ui.transactions.kind
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class OperationGroupsTest {
    private fun op(id: Long, type: TransactionType, cents: Long, categoryId: Long?, kind: String?, day: Int) = TransactionDetails(
        transaction = Transaction(
            id = id, type = type, amountCents = cents, categoryId = categoryId, subCategoryId = null, memberId = null,
            date = LocalDate.of(2026, 12, day), budgetMonth = "2026-12",
        ),
        categoryName = categoryId?.let { "C$it" }, categoryColor = null, categoryKind = kind,
        subCategoryName = null, memberName = null,
    )

    private val ops = listOf(
        op(1, TransactionType.EXPENSE, 500, 1, "VARIABLE", 12),
        op(2, TransactionType.INCOME, 9000, null, null, 11),
        op(3, TransactionType.EXPENSE, 100, 2, "FIXED", 11),
        op(4, TransactionType.EXPENSE, 700, 1, "VARIABLE", 10),
        op(5, TransactionType.EXPENSE, 50, null, null, 10),
    )

    @Test fun uncategorizedIncomeCountsAsIncome() {
        assertEquals(CategoryKind.INCOME, ops[1].kind)
        assertEquals(null, ops[4].kind)
    }

    @Test fun kindsInNaturalOrderThenCategoriesThenDays() {
        val g = groupOperations(ops, listOf(GroupDim.KIND, GroupDim.CATEGORY, GroupDim.DAY))
        assertEquals(listOf(listOf(3L), listOf(1L, 4L), listOf(2L), listOf(5L)), g.map { k -> k.items.map { it.transaction.id } })
        val variable = g[1]
        assertEquals(1, variable.children.size)
        assertEquals(listOf(12, 10), variable.children[0].children.map { it.day!!.dayOfMonth })
        assertEquals(-1200L, variable.totalCents)
    }

    @Test fun keysAreUniqueAcrossLevels() {
        val g = groupOperations(ops, listOf(GroupDim.CATEGORY, GroupDim.DAY))
        val keys = g.flatMap { listOf(it.key) + it.children.map { c -> c.key } }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test fun shareIsMeasuredAgainstTheSameType() {
        val g = groupOperations(ops, listOf(GroupDim.KIND, GroupDim.CATEGORY))
        // Expenses 1 350 (fixed 100, variable 1 200, uncategorized 50); income 9 000.
        assertEquals(listOf(1350L, 1350L, 9000L, 1350L), g.map { it.shareBaseCents })
        assertEquals(1200L, g[1].children.single().shareBaseCents)
    }

    @Test fun noLevelsNoGroups() = assertEquals(0, groupOperations(ops, emptyList()).size)
}
