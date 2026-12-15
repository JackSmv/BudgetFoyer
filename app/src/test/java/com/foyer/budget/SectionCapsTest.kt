package com.foyer.budget

import com.foyer.budget.data.Budget
import com.foyer.budget.data.BudgetSection
import com.foyer.budget.data.CapMode
import com.foyer.budget.data.Catalog
import com.foyer.budget.data.Category
import com.foyer.budget.data.CategoryKind
import com.foyer.budget.data.SectionCap
import com.foyer.budget.data.SubCategory
import com.foyer.budget.data.Transaction
import com.foyer.budget.data.TransactionDetails
import com.foyer.budget.data.TransactionType
import com.foyer.budget.data.budgetsWithinCaps
import com.foyer.budget.data.buildMonthSummary
import com.foyer.budget.data.capAllows
import com.foyer.budget.data.sectionAllocatedCents
import com.foyer.budget.data.sectionLines
import com.foyer.budget.sync.SyncEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SectionCapsTest {
    private val catalog = Catalog(
        categories = listOf(
            Category(1, "Logement", CategoryKind.FIXED, 0),
            Category(2, "Courses", CategoryKind.VARIABLE, 0),
            Category(3, "Salaires", CategoryKind.INCOME, 0),
            Category(8, "Épargne - réserves", CategoryKind.FIXED, 0, isSavings = true),
        ),
        subCategories = listOf(
            SubCategory(10, 1, "Loyer"),
            SubCategory(20, 2, "Courses"),
            SubCategory(30, 3, "Salaire"),
            SubCategory(80, 8, "Épargne", isSavings = true),
            SubCategory(81, 8, "Marges mensuelles", isSavings = true),
        ),
    )

    private fun income(amount: Long) = TransactionDetails(
        Transaction(
            amountCents = amount, type = TransactionType.INCOME, categoryId = 3, subCategoryId = 30, memberId = null,
            date = LocalDate.of(2026, 12, 3), budgetMonth = "2026-12",
        ),
        null, null, null, null, null,
    )

    @Test fun categorySectionFollowsSavingsFlagThenKind() {
        assertEquals(BudgetSection.SAVINGS, catalog.category(8)!!.section)
        assertEquals(BudgetSection.FIXED, catalog.category(1)!!.section)
        assertEquals(BudgetSection.VARIABLE, catalog.category(2)!!.section)
        assertNull(catalog.category(3)!!.section)
        // Income never becomes savings, even if flagged.
        assertNull(Category(9, "x", CategoryKind.INCOME, 0, isSavings = true).section)
        // Display order: savings first (just below the income), then fixed, then variable.
        assertEquals(listOf(BudgetSection.SAVINGS, BudgetSection.FIXED, BudgetSection.VARIABLE), BudgetSection.entries)
    }

    @Test fun savingsCategoryLeavesTheFixedSection() {
        val s = buildMonthSummary(
            YearMonth.of(2026, 12), listOf(income(6_322_400)), catalog,
            listOf(Budget(10, "2026-12", 500_000), Budget(80, "2026-12", 1_000_000), Budget(81, "2026-12", 200_000), Budget(20, "2026-12", 300_000)),
        )
        assertEquals(listOf("Épargne - réserves"), s.sectionLines(BudgetSection.SAVINGS).map { it.name })
        assertEquals(listOf("Logement"), s.sectionLines(BudgetSection.FIXED).map { it.name })
        assertEquals(1_200_000, s.sectionAllocatedCents(BudgetSection.SAVINGS))
        assertEquals(500_000, s.sectionAllocatedCents(BudgetSection.FIXED))
        assertEquals(300_000, s.sectionAllocatedCents(BudgetSection.VARIABLE))
    }

    @Test fun capInAmountOrPercentOfTotalIncome() {
        val amount = SectionCap("2026-12", BudgetSection.FIXED, CapMode.AMOUNT, amountCents = 2_500_000)
        assertEquals(2_500_000, amount.capCents(6_322_400))
        // December 2026 real total income: 6 322 400 Ar; 40 % = 2 528 960 Ar.
        val percent = SectionCap("2026-12", BudgetSection.FIXED, CapMode.PERCENT, percent = 40.0)
        assertEquals(2_528_960, percent.capCents(6_322_400))
        assertEquals(1_264_480, SectionCap("2026-12", BudgetSection.SAVINGS, CapMode.PERCENT, percent = 20.0).capCents(6_322_400))
        // No income yet: a percentage cap is 0.
        assertEquals(0, percent.capCents(0))
        assertEquals("FIXED_2026-12", percent.uid)
    }

    @Test fun allocationsMustStayWithinTheCap() {
        // No cap: anything goes.
        assertTrue(capAllows(null, 9_000_000, 0, 1_000_000))
        // 1 500 000 allocated, cap 2 000 000: a new budget of 500 000 fits exactly, 500 001 does not.
        assertTrue(capAllows(2_000_000, 1_500_000, 0, 500_000))
        assertFalse(capAllows(2_000_000, 1_500_000, 0, 500_001))
        // Changing an existing budget: its old value is replaced, not added.
        assertTrue(capAllows(2_000_000, 1_500_000, 400_000, 900_000))
        assertFalse(capAllows(2_000_000, 1_500_000, 400_000, 900_001))
        // Lowering or removing a budget is always allowed, even over the cap (income went down).
        assertTrue(capAllows(1_000_000, 1_500_000, 400_000, 300_000))
        assertTrue(capAllows(1_000_000, 1_500_000, 400_000, 0))
        // Percentage cap with no income yet: nothing new can be allocated.
        assertFalse(capAllows(0, 0, 0, 1))
    }

    @Test fun copySkipsBudgetsThatWouldExceedTheirSectionCap() {
        val sections = mapOf(10L to BudgetSection.FIXED, 11L to BudgetSection.FIXED, 20L to BudgetSection.VARIABLE)
        val previous = listOf(Budget(10, "2026-11", 600_000), Budget(11, "2026-11", 500_000), Budget(20, "2026-11", 900_000))
        val current = listOf(Budget(20, "2026-12", 100_000))
        val kept = budgetsWithinCaps(
            previous, current, { sections[it] },
            { if (it == BudgetSection.FIXED) 1_000_000L else null },
        )
        // Fixed: 600 000 fits, then 500 000 would make 1 100 000 > 1 000 000 → skipped. Variable has no cap.
        assertEquals(listOf(10L, 20L), kept.map { it.subCategoryId })
    }

    @Test fun copiedBudgetReplacesTheCurrentOneOfItsSubCategory() {
        val kept = budgetsWithinCaps(
            listOf(Budget(10, "2026-11", 800_000)),
            listOf(Budget(10, "2026-12", 700_000), Budget(11, "2026-12", 200_000)),
            { BudgetSection.FIXED }, { 1_000_000L },
        )
        // 200 000 + 800 000 (replaces 700 000) = 1 000 000: allowed.
        assertEquals(1, kept.size)
    }

    @Test fun capUidRoundTrip() {
        assertEquals(BudgetSection.SAVINGS to "2026-12", SyncEngine.splitCapUid("SAVINGS_2026-12"))
        assertNull(SyncEngine.splitCapUid("OTHER_2026-12"))
        assertNull(SyncEngine.splitCapUid("FIXED_"))
    }
}
