package com.foyer.budget

import com.foyer.budget.data.BudgetSort
import com.foyer.budget.ui.budgets.sortAllocated
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class BudgetSortTest {
    /** Name and remaining amount (limit − spent; negative = overspent). */
    private val items = listOf("Électricité" to 20_000L, "Loyer" to 0L, "alimentation" to 150_000L, "Eau" to -5_000L, "Gaz" to 20_000L)

    /** Due dates: Loyer the 5th, Eau and Gaz the 10th, the others none. */
    private val due = mapOf("Loyer" to LocalDate.of(2026, 12, 5), "Gaz" to LocalDate.of(2026, 12, 10), "Eau" to LocalDate.of(2026, 12, 10))

    private fun names(sort: BudgetSort) = sortAllocated(items, sort, { it.first }, { due[it.first] }) { it.second }.map { it.first }

    @Test
    fun nearestDueDateFirstWithoutDueDateLast() {
        assertEquals(listOf("Loyer", "Eau", "Gaz", "alimentation", "Électricité"), names(BudgetSort.DUE_DATE))
    }

    @Test
    fun alphabeticalIgnoresAccentsAndCase() {
        assertEquals(listOf("alimentation", "Eau", "Électricité", "Gaz", "Loyer"), names(BudgetSort.ALPHABETICAL))
    }

    @Test
    fun leastRemainingFirstPutsOverspentOnTop() {
        assertEquals(listOf("Eau", "Loyer", "Électricité", "Gaz", "alimentation"), names(BudgetSort.REMAINING_ASC))
    }

    @Test
    fun mostRemainingFirstTiesAlphabetical() {
        assertEquals(listOf("alimentation", "Électricité", "Gaz", "Loyer", "Eau"), names(BudgetSort.REMAINING_DESC))
    }
}
