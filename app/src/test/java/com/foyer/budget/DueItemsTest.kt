package com.foyer.budget

import com.foyer.budget.data.Budget
import com.foyer.budget.data.DueRow
import com.foyer.budget.notify.unpaidDueItems
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DueItemsTest {
    private val today = LocalDate.of(2026, 12, 14)

    private fun row(name: String, due: LocalDate, limit: Long, spent: Long, savings: Boolean = false) = DueRow(
        Budget(subCategoryId = name.hashCode().toLong(), yearMonth = "2026-12", limitCents = limit, dueDate = due),
        subName = name, isSavings = savings, categoryName = "Cat", categoryIcon = "", categoryColor = 0, spentCents = spent,
    )

    @Test
    fun keepsUnpaidSortedByDueDate() {
        val items = unpaidDueItems(
            listOf(
                row("Starlink", today.plusDays(10), 226_000, 0),
                row("Loyer", today.plusDays(1), 750_000, 0),
                row("Électricité", today.minusDays(2), 100_000, 40_000),
            ),
            today,
        )
        assertEquals(listOf("Électricité", "Loyer", "Starlink"), items.map { it.name })
        assertEquals(60_000L, items[0].remainingCents)
        assertEquals(listOf(-2L, 1L, 10L), items.map { it.daysLeft })
        assertEquals(listOf(true, true, false), items.map { it.isUrgent(3) })
    }

    @Test
    fun dropsPaidTooOldAndPastSavings() {
        val items = unpaidDueItems(
            listOf(
                row("Payé", today.plusDays(1), 100_000, 100_000),
                row("Ancien", today.minusDays(8), 100_000, 0),
                row("Épargne passée", today.minusDays(1), 50_000, 0, savings = true),
                row("Épargne à venir", today.plusDays(2), 50_000, 20_000, savings = true),
                // A savings instalment fully paid by an operation on the fund is settled.
                row("Échéance payée", today.plusDays(1), 673_000, 673_000, savings = true),
            ),
            today,
        )
        // Savings stay due until their date, minus the operations already made on them.
        assertEquals(listOf("Épargne à venir"), items.map { it.name })
        assertEquals(30_000L, items[0].remainingCents)
    }
}
