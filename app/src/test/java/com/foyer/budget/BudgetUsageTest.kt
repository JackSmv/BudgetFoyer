package com.foyer.budget

import com.foyer.budget.data.BudgetUsage
import com.foyer.budget.data.budgetUsage
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetUsageTest {
    private val budget = 100_000_00L

    @Test
    fun thresholds() {
        assertEquals(BudgetUsage.LOW, budgetUsage(0, budget))
        assertEquals(BudgetUsage.LOW, budgetUsage(59_999_00, budget))
        assertEquals(BudgetUsage.MEDIUM, budgetUsage(60_000_00, budget))
        assertEquals(BudgetUsage.MEDIUM, budgetUsage(89_999_00, budget))
        assertEquals(BudgetUsage.HIGH, budgetUsage(90_000_00, budget))
        assertEquals(BudgetUsage.HIGH, budgetUsage(100_000_00, budget))
        assertEquals(BudgetUsage.OVER, budgetUsage(100_000_01, budget))
    }

    @Test
    fun zeroBudget() {
        assertEquals(BudgetUsage.LOW, budgetUsage(0, 0))
        assertEquals(BudgetUsage.OVER, budgetUsage(1, 0))
    }

    @Test
    fun noOverflowOnLargeAmounts() {
        assertEquals(BudgetUsage.MEDIUM, budgetUsage(7_000_000_000_00, 10_000_000_000_00))
    }
}
