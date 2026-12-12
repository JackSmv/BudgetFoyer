package com.foyer.budget

import com.foyer.budget.data.BudgetAlert
import com.foyer.budget.sync.SyncEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

class BudgetAlertTest {
    private fun alert(spent: Long) = BudgetAlert("Essence moto", YearMonth.of(2026, 12), 90_000_00, spent)

    @Test
    fun levels() {
        assertEquals(BudgetAlert.Level.NEAR, alert(87_000_00).level)
        assertEquals(96, alert(87_000_00).percent)
        assertEquals(BudgetAlert.Level.REACHED, alert(90_000_00).level)
        assertEquals(BudgetAlert.Level.OVER, alert(97_000_00).level)
        assertEquals(107, alert(97_000_00).percent)
    }

    @Test
    fun budgetUidRoundTrip() {
        assertEquals("seed-sub-8" to "2026-12", SyncEngine.splitBudgetUid("seed-sub-8_2026-12"))
        assertEquals("a_b" to "2026-01", SyncEngine.splitBudgetUid("a_b_2026-01"))
        assertNull(SyncEngine.splitBudgetUid("sans-mois"))
        assertEquals(1250.5, SyncEngine.centsToUnits(125050), 0.0)
    }
}
