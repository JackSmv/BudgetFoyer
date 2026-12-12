package com.foyer.budget

import com.foyer.budget.i18n.L10n
import com.foyer.budget.data.Budget
import com.foyer.budget.data.Catalog
import com.foyer.budget.data.Category
import com.foyer.budget.data.CategoryKind
import com.foyer.budget.data.SubCategory
import com.foyer.budget.data.Transaction
import com.foyer.budget.data.TransactionDetails
import com.foyer.budget.data.TransactionType
import com.foyer.budget.data.buildMonthSummary
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MonthSummaryTest {
    private val catalog = Catalog(
        categories = listOf(
            Category(1, "Logement", CategoryKind.FIXED, 0),
            Category(2, "Loisirs", CategoryKind.VARIABLE, 0),
            Category(3, "Salaires", CategoryKind.INCOME, 0),
        ),
        subCategories = listOf(
            SubCategory(10, 1, "Loyer"),
            SubCategory(11, 1, "Électricité"),
            SubCategory(20, 2, "Sorties"),
            SubCategory(30, 3, "Salaire 1"),
        ),
    )

    private fun tx(amount: Long, type: TransactionType, cat: Long?, sub: Long?, pre: Boolean = false) =
        TransactionDetails(
            Transaction(
                amountCents = amount, type = type, categoryId = cat, subCategoryId = sub, memberId = null,
                date = LocalDate.of(2026, 11, 27), budgetMonth = "2026-12", preConsumed = pre,
            ),
            null, null, null, null, null,
        )

    @Test fun preConsumedIsDeductedFromSalary() {
        val s = buildMonthSummary(
            YearMonth.of(2026, 12),
            listOf(
                tx(2_000_000, TransactionType.INCOME, 3, 30),
                tx(300_000, TransactionType.EXPENSE, 2, 20, pre = true), // already consumed
                tx(800_000, TransactionType.EXPENSE, 1, 10),
                tx(100_000, TransactionType.EXPENSE, 1, null), // category without a sub-category
            ),
            catalog,
            listOf(Budget(10, "2026-12", 900_000), Budget(20, "2026-12", 200_000)),
        )
        assertEquals(2_000_000, s.incomeCents)
        assertEquals(300_000, s.preConsumedCents)
        assertEquals(1_700_000, s.netAvailableCents)
        assertEquals(1_200_000, s.expenseCents)
        assertEquals(900_000, s.monthExpenseCents)
        assertEquals(800_000, s.balanceCents)
        assertEquals(900_000, s.fixedCents)
        assertEquals(300_000, s.variableCents)
        assertEquals(1_100_000, s.totalBudgetCents)
        assertEquals(600_000, s.leftToBudgetCents)
        // Loyer + Sorties have a budget: 800 000 + 300 000 spent
        assertEquals(1_100_000, s.budgetedSpentCents)
        val housing = s.expenseLines.first { it.category?.id == 1L }
        assertEquals(listOf("Loyer", "Électricité", L10n.string(R.string.unspecified)), housing.subs.map { it.name })
    }

    @Test fun budgetedSavingsIsAllocatedAndItsSpendingStaysOutOfTheMonth() {
        val cat = catalog.copy(subCategories = catalog.subCategories + SubCategory(21, 2, "Vacances", isSavings = true))
        val s = buildMonthSummary(
            YearMonth.of(2026, 12),
            listOf(
                tx(2_000_000, TransactionType.INCOME, 3, 30),
                tx(800_000, TransactionType.EXPENSE, 1, 10),
                tx(150_000, TransactionType.EXPENSE, 2, 21), // spending from the budgeted savings
            ),
            cat,
            listOf(Budget(21, "2026-12", 400_000)),
        )
        assertEquals(400_000, s.savingsAllocatedCents)
        assertEquals(1_200_000, s.expenseCents) // 800 000 + 400 000 allocated, not the 150 000
        assertEquals(800_000, s.balanceCents)
        assertEquals(400_000, s.allSubLines.first { it.second.sub?.id == 21L }.second.spentCents)
    }

    @Test fun unbudgetedSavingsOperationIsAnAllocation() {
        val cat = catalog.copy(subCategories = catalog.subCategories + SubCategory(21, 2, "Vacances", isSavings = true))
        val s = buildMonthSummary(
            YearMonth.of(2026, 12),
            listOf(tx(2_000_000, TransactionType.INCOME, 3, 30), tx(150_000, TransactionType.EXPENSE, 2, 21)),
            cat,
            emptyList(),
        )
        assertEquals(0, s.savingsAllocatedCents)
        assertEquals(150_000, s.expenseCents)
        assertEquals(1_850_000, s.balanceCents)
    }
}
