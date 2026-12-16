package com.foyer.budget.data

/** Funding source of a project, with what it brought in total. [savingsSubId]: the fund, null for another source. */
data class ProjectSource(
    val key: String,
    /** Name of the fund or of the other source; empty for an unnamed other source. */
    val name: String,
    val savingsSubId: Long?,
    val totalCents: Long,
)

/**
 * A project and its ledger, with the running totals:
 * - **funded**: everything put into the project (savings or other sources);
 * - **spent**: the project's expenses;
 * - **available**: funded − spent, the money still in hand for the project.
 */
data class ProjectSummary(val project: Project, val entries: List<ProjectEntry>) {
    val fundings: List<ProjectEntry> get() = entries.filter { it.type == ProjectEntryType.FUNDING }
    val expenses: List<ProjectEntry> get() = entries.filter { it.type == ProjectEntryType.EXPENSE }

    val fundedCents: Long = entries.filter { it.type == ProjectEntryType.FUNDING }.sumOf { it.amountCents }
    val spentCents: Long = entries.filter { it.type == ProjectEntryType.EXPENSE }.sumOf { it.amountCents }
    val availableCents: Long get() = fundedCents - spentCents

    /** Still to raise to reach the target (never negative). */
    val toFundCents: Long get() = (project.targetCents - fundedCents).coerceAtLeast(0)
    /** Target minus what was spent: negative when the project costs more than planned. */
    val leftToSpendCents: Long get() = project.targetCents - spentCents

    /**
     * Cumulative total of each funding source, largest first. A savings fund is one source whatever its
     * current name; other sources are grouped by name, ignoring case and surrounding spaces.
     */
    val sources: List<ProjectSource>
        get() = fundings
            .groupBy { e -> e.savingsSubId?.let { "fund:$it" } ?: ("other:" + e.sourceName.trim().lowercase()) }
            .map { (key, list) ->
                // The most recent name wins (a fund may have been renamed since).
                val latest = list.maxBy { it.date }
                ProjectSource(key, latest.sourceName.trim(), latest.savingsSubId, list.sumOf { it.amountCents })
            }
            .sortedByDescending { it.totalCents }
}

/** Projects with their ledgers; entries of an unknown project are ignored. */
fun buildProjectSummaries(projects: List<Project>, entries: List<ProjectEntry>): List<ProjectSummary> {
    val byProject = entries.groupBy { it.projectId }
    return projects.map { p -> ProjectSummary(p, byProject[p.id].orEmpty().sortedWith(compareByDescending<ProjectEntry> { it.date }.thenByDescending { it.id })) }
}

/** Amount a project took from a savings fund in a month (deducted from that fund's balance). */
data class ProjectFunding(val month: String, val fundId: Long, val totalCents: Long)
