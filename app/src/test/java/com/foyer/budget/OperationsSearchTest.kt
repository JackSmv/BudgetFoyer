package com.foyer.budget

import com.foyer.budget.data.Transaction
import com.foyer.budget.data.TransactionDetails
import com.foyer.budget.data.TransactionType
import com.foyer.budget.ui.transactions.matches
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OperationsSearchTest {
    private val op = TransactionDetails(
        transaction = Transaction(
            type = TransactionType.EXPENSE, amountCents = 3_000_000, categoryId = 2, subCategoryId = 4, memberId = null,
            date = LocalDate.of(2026, 12, 12), budgetMonth = "2026-12", note = "Épicerie du coin",
        ),
        categoryName = "Alimentation", categoryColor = null, categoryKind = "FIXED",
        subCategoryName = "Repas journalier", memberName = "Nasolo",
    )

    @Test fun textWithoutAccentsOrCase() {
        assertTrue(op.matches("epicerie"))
        assertTrue(op.matches("REPAS"))
        assertTrue(op.matches("alim nasolo"))
        assertFalse(op.matches("alim transport"))
    }

    @Test fun amountWithOrWithoutSpaces() {
        assertTrue(op.matches("30000"))
        assertTrue(op.matches("30 000"))
        assertFalse(op.matches("45000"))
    }

    @Test fun emptyQueryKeepsEverything() = assertTrue(op.matches("  "))
}
