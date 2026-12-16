package com.foyer.budget.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.foyer.budget.BudgetApplication
import com.foyer.budget.ui.analytics.AnalyticsViewModel
import com.foyer.budget.ui.budgets.BudgetsViewModel
import com.foyer.budget.ui.dashboard.DashboardViewModel
import com.foyer.budget.ui.due.DueViewModel
import com.foyer.budget.ui.history.HistoryViewModel
import com.foyer.budget.ui.projects.ProjectsViewModel
import com.foyer.budget.ui.settings.SettingsViewModel
import com.foyer.budget.ui.transactions.EditTransactionViewModel
import com.foyer.budget.ui.transactions.TransactionsViewModel

/** ViewModel factory (manual dependency injection). */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { DashboardViewModel(repository()) }
        initializer { TransactionsViewModel(repository()) }
        initializer { EditTransactionViewModel(createSavedStateHandle(), repository()) }
        initializer { BudgetsViewModel(repository()) }
        initializer { HistoryViewModel(repository()) }
        initializer { AnalyticsViewModel(repository()) }
        initializer { SettingsViewModel(repository()) }
        initializer { ProjectsViewModel(repository()) }
        initializer { DueViewModel(this[APPLICATION_KEY] as BudgetApplication) }
    }
}

private fun CreationExtras.repository() =
    (this[APPLICATION_KEY] as BudgetApplication).repository
