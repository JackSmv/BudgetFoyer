package com.foyer.budget.ui.due

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.foyer.budget.BudgetApplication
import com.foyer.budget.data.ReminderSettings
import com.foyer.budget.notify.DueItem
import com.foyer.budget.notify.DueReminders
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

/** Unpaid due budgets, split by urgency, for the bell next to Settings. */
data class DueState(val items: List<DueItem> = emptyList(), val daysBefore: Int = 3) {
    val overdue get() = items.filter { it.daysLeft < 0 }
    val soon get() = items.filter { it.daysLeft >= 0 && it.isUrgent(daysBefore) }
    val later get() = items.filter { !it.isUrgent(daysBefore) }
    /** Shown on the bell badge: overdue or within the reminder window. */
    val urgentCount get() = overdue.size + soon.size
}

class DueViewModel(private val app: BudgetApplication) : ViewModel() {
    private val settings = app.repository.settings

    val state: StateFlow<DueState> = combine(
        DueReminders.observeUpcoming(app.database, LocalDate.now()), settings.reminders,
    ) { items, r: ReminderSettings -> DueState(items, r.daysBefore) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DueState())

    /** Shows the budget of [item] in Budgets: its month, scrolled to and highlighted. */
    fun focus(item: DueItem) =
        app.repository.focusBudget(item.budget.subCategoryId, YearMonth.parse(item.budget.yearMonth))
}
