package com.foyer.budget

import com.foyer.budget.data.Project
import com.foyer.budget.data.ProjectEntry
import com.foyer.budget.data.ProjectEntryType.EXPENSE
import com.foyer.budget.data.ProjectEntryType.FUNDING
import com.foyer.budget.data.buildProjectSummaries
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ProjectSummaryTest {
    private val house = Project(id = 1, name = "Maison", targetCents = 10_000_000_00)
    private val trip = Project(id = 2, name = "Voyage", targetCents = 2_000_000_00)

    private fun entry(id: Long, project: Long, type: com.foyer.budget.data.ProjectEntryType, amount: Long, day: Int, fund: Long? = null, source: String = "") =
        ProjectEntry(id = id, projectId = project, type = type, amountCents = amount, date = LocalDate.of(2026, 12, day), savingsSubId = fund, sourceName = source)

    private val entries = listOf(
        entry(1, 1, FUNDING, 3_000_000_00, 1, fund = 7, source = "Épargne"),
        entry(2, 1, FUNDING, 1_000_000_00, 3, source = "Prêt banque"),
        entry(3, 1, FUNDING, 500_000_00, 5, source = " prêt BANQUE "),
        entry(4, 1, FUNDING, 2_000_000_00, 8, fund = 7, source = "Épargne maison"), // fund renamed since
        entry(5, 1, EXPENSE, 4_000_000_00, 9),
        entry(6, 2, EXPENSE, 300_000_00, 2),
        entry(7, 99, FUNDING, 1_00, 2), // unknown project: ignored
    )

    private val summaries = buildProjectSummaries(listOf(house, trip), entries)

    @Test fun totalsAgainstTheTarget() {
        val s = summaries.first { it.project.id == 1L }
        assertEquals(6_500_000_00L, s.fundedCents)
        assertEquals(4_000_000_00L, s.spentCents)
        assertEquals(2_500_000_00L, s.availableCents)
        assertEquals(3_500_000_00L, s.toFundCents)
        assertEquals(6_000_000_00L, s.leftToSpendCents)
        // Latest first.
        assertEquals(listOf(5L, 4L, 3L, 2L, 1L), s.entries.map { it.id })
    }

    @Test fun sourcesAreCumulatedPerFundAndPerName() {
        val sources = summaries.first { it.project.id == 1L }.sources
        assertEquals(2, sources.size)
        assertEquals(5_000_000_00L, sources[0].totalCents)
        assertEquals(7L, sources[0].savingsSubId)
        assertEquals("Épargne maison", sources[0].name) // most recent name of the fund
        assertEquals(1_500_000_00L, sources[1].totalCents) // "Prêt banque" whatever the case and spaces
        assertEquals(null, sources[1].savingsSubId)
    }

    @Test fun projectWithoutFundingIsOverspent() {
        val s = summaries.first { it.project.id == 2L }
        assertEquals(0L, s.fundedCents)
        assertEquals(-300_000_00L, s.availableCents)
        assertEquals(2_000_000_00L, s.toFundCents)
        assertEquals(0, s.sources.size)
    }

    @Test fun spendingOverTheTargetIsNegativeLeftToSpend() {
        val s = buildProjectSummaries(listOf(trip), listOf(entry(1, 2, EXPENSE, 2_500_000_00, 1))).single()
        assertEquals(-500_000_00L, s.leftToSpendCents)
    }
}
