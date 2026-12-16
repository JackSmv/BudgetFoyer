package com.foyer.budget

import com.foyer.budget.data.Catalog
import com.foyer.budget.data.Category
import com.foyer.budget.data.CategoryKind
import com.foyer.budget.data.ProjectFunding
import com.foyer.budget.data.SavingsAllocation
import com.foyer.budget.data.SavingsOverview
import com.foyer.budget.data.SavingsSpending
import com.foyer.budget.data.SubCategory
import com.foyer.budget.data.Transaction
import com.foyer.budget.data.TransactionDetails
import com.foyer.budget.data.TransactionType
import com.foyer.budget.data.buildMonthSummary
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SavingsOverviewTest {
    private val catalog = Catalog(
        categories = listOf(
            Category(id = 8, name = "Épargne", kind = CategoryKind.FIXED, colorArgb = 0xFF9C89B8),
            Category(id = 11, name = "Imprévus", kind = CategoryKind.VARIABLE, colorArgb = 0xFFB5838D),
        ),
        subCategories = listOf(
            SubCategory(id = 1, categoryId = 8, name = "Épargne", isSavings = true),
            SubCategory(id = 2, categoryId = 8, name = "Provision"),
            SubCategory(id = 3, categoryId = 8, name = "Échéance", isSavings = true),
            SubCategory(id = 30, categoryId = 11, name = "Réparations"),
        ),
    )
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)

    private val overview = SavingsOverview.build(
        catalog,
        allocations = listOf(
            SavingsAllocation("2026-10", 1, 100_000_00),
            SavingsAllocation("2026-11", 1, 50_000_00),
            SavingsAllocation("2026-12", 3, 20_000_00),
        ),
        spending = listOf(SavingsSpending("2026-12", 1, 11, 30, 30_000_00)),
    )

    @Test fun eachFundHasItsOwnBalance() {
        assertEquals(listOf(1L, 3L), overview.lines.map { it.id })
        assertEquals(150_000_00L, overview.balance(1, nov))
        assertEquals(120_000_00L, overview.balance(1, dec)) // 150 000 allocated − 30 000 spent
        assertEquals(20_000_00L, overview.balance(3, dec))  // the other fund is not affected
        assertEquals(30_000_00L, overview.spentIn(1, dec))
        assertEquals(0L, overview.spentIn(3, dec))
        assertEquals(YearMonth.of(2026, 10), overview.monthsOf(1).first())
    }

    @Test fun allocationLowersMonthBalanceButSavingsSpendingDoesNot() {
        fun op(id: Long, amount: Long, type: TransactionType, sub: Long?, cat: Long?) = TransactionDetails(
            Transaction(id = id, amountCents = amount, type = type, categoryId = cat, subCategoryId = sub, memberId = null,
                date = LocalDate.of(2026, 12, 5), budgetMonth = "2026-12"),
            null, null, null, null, null,
        )
        val ops = listOf(
            op(1, 1_000_000_00, TransactionType.INCOME, null, null),
            op(2, 30_000_00, TransactionType.EXPENSE, 1, 8), // transaction on the "Épargne" fund
            op(3, 50_000_00, TransactionType.EXPENSE, 30, 11),
        )
        // Without a budget: the transaction on the savings sub-category is an allocation, deducted from the month.
        val unbudgeted = buildMonthSummary(dec, ops, catalog, emptyList())
        assertEquals(80_000_00L, unbudgeted.expenseCents)
        assertEquals(920_000_00L, unbudgeted.balanceCents)
        // Budgeted at 100 000: the budget is deducted from the month, the transaction is spending from the savings.
        val budgeted = buildMonthSummary(dec, ops, catalog, listOf(com.foyer.budget.data.Budget(1, "2026-12", 100_000_00)))
        assertEquals(150_000_00L, budgeted.expenseCents)
        assertEquals(850_000_00L, budgeted.balanceCents)
    }

    @Test fun projectFundingIsDeductedFromItsFundOnly() {
        val withProject = SavingsOverview.build(
            catalog,
            allocations = listOf(SavingsAllocation("2026-11", 1, 150_000_00), SavingsAllocation("2026-12", 3, 20_000_00)),
            spending = listOf(SavingsSpending("2026-12", 1, 11, 30, 30_000_00)),
            projectFundings = listOf(ProjectFunding("2026-12", 1, 70_000_00)),
        )
        assertEquals(150_000_00L, withProject.balance(1, nov))
        assertEquals(50_000_00L, withProject.balance(1, dec)) // 150 000 − 30 000 spent − 70 000 to the project
        assertEquals(100_000_00L, withProject.spentIn(1, dec))
        assertEquals(20_000_00L, withProject.balance(3, dec))
        // The category detail keeps only the fund's own spending; project fundings are listed apart.
        assertEquals(30_000_00L, withProject.spendingDetail.sumOf { it.totalCents })
        assertEquals(70_000_00L, withProject.projectFundings.sumOf { it.totalCents })
    }
}
