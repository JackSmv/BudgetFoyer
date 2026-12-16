package com.foyer.budget.ui.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.foyer.budget.data.BudgetRepository
import com.foyer.budget.data.Project
import com.foyer.budget.data.ProjectEntry
import com.foyer.budget.data.ProjectSummary
import com.foyer.budget.data.SavingsOverview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProjectsViewModel(private val repo: BudgetRepository) : ViewModel() {
    /** Null until the database has answered (avoids flashing the "no project" state). */
    val projects: StateFlow<List<ProjectSummary>?> = repo.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Savings funds and their balances (a funding can be taken from one of them). */
    val savings: StateFlow<SavingsOverview> = repo.savings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SavingsOverview())

    /** Names of the other funding sources already used (suggestions), most used first. */
    val otherSources: StateFlow<List<String>> = repo.projects.map { list ->
        list.flatMap { it.fundings }
            .filter { it.savingsSubId == null && it.sourceName.isNotBlank() }
            .groupBy { it.sourceName.trim().lowercase() }
            .entries.sortedByDescending { it.value.size }
            .map { it.value.first().sourceName.trim() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveProject(project: Project, then: (Long) -> Unit = {}) = viewModelScope.launch {
        then(repo.saveProject(project))
    }

    fun setClosed(project: Project, closed: Boolean) = viewModelScope.launch {
        repo.saveProject(project.copy(closed = closed))
    }

    fun deleteProject(id: Long) = viewModelScope.launch { repo.deleteProject(id) }

    fun saveEntry(entry: ProjectEntry) = viewModelScope.launch { repo.saveProjectEntry(entry) }

    fun deleteEntry(id: Long) = viewModelScope.launch { repo.deleteProjectEntry(id) }
}
