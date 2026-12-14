package com.foyer.budget.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import com.foyer.budget.BudgetApplication
import com.foyer.budget.data.ReminderSettings
import com.foyer.budget.notify.DueReminders
import java.time.LocalDate
import androidx.lifecycle.viewModelScope
import com.foyer.budget.data.BudgetRepository
import com.foyer.budget.data.Catalog
import com.foyer.budget.data.Category
import com.foyer.budget.data.Member
import com.foyer.budget.data.SubCategory
import com.foyer.budget.data.SyncConfig
import com.foyer.budget.sync.SyncResult
import com.foyer.budget.sync.SyncStatus
import com.foyer.budget.ui.components.MoneySettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val repo: BudgetRepository) : ViewModel() {
    val catalog: StateFlow<Catalog> =
        repo.catalog.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Catalog())
    val members: StateFlow<List<Member>> =
        repo.members().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val currency: StateFlow<String> = repo.settings.currency
    val payday: StateFlow<Int> = repo.settings.payday
    val syncConfig: StateFlow<SyncConfig> = repo.settings.syncConfig
    val deviceName: StateFlow<String> = repo.settings.deviceName
    val syncStatus: StateFlow<SyncStatus> = repo.sync.status
    val pendingCount: StateFlow<Int> =
        repo.sync.pendingCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun setDeviceName(name: String) = repo.settings.setDeviceName(name)

    /** Saves the configuration then starts a first sync. */
    fun saveSyncConfig(config: SyncConfig, onResult: (SyncResult) -> Unit) {
        repo.settings.setSyncConfig(config)
        if (config.scriptUrl.isBlank()) return
        syncNow(onResult)
    }

    fun syncNow(onResult: (SyncResult) -> Unit) = viewModelScope.launch { onResult(repo.sync.sync()) }

    fun setCurrency(code: String) {
        repo.settings.setCurrency(code)
        MoneySettings.currencyCode = code
    }

    fun setPayday(day: Int) = repo.settings.setPayday(day)

    val reminders: StateFlow<ReminderSettings> = repo.settings.reminders

    fun setReminders(settings: ReminderSettings) = repo.settings.setReminders(settings)

    /** Posts the due-date reminder right away; returns the number of budgets in it. */
    suspend fun remindNow(context: Context): Int {
        val app = context.applicationContext as BudgetApplication
        val items = DueReminders.dueItems(app.database, LocalDate.now(), repo.settings.reminders.value.daysBefore)
        DueReminders.post(context, items)
        return items.size
    }

    fun saveCategory(category: Category) = viewModelScope.launch { repo.saveCategory(category) }
    fun deleteCategory(category: Category) = viewModelScope.launch { repo.deleteCategory(category) }

    fun saveSub(sub: SubCategory, previousCategoryId: Long?) =
        viewModelScope.launch { repo.saveSubCategory(sub, previousCategoryId) }
    fun deleteSub(sub: SubCategory) = viewModelScope.launch { repo.deleteSubCategory(sub) }

    fun saveMember(member: Member) = viewModelScope.launch { repo.saveMember(member) }
    fun deleteMember(member: Member) = viewModelScope.launch { repo.deleteMember(member) }
}
