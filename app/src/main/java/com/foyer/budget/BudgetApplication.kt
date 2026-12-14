package com.foyer.budget

import android.app.Application
import com.foyer.budget.data.AppDatabase
import com.foyer.budget.data.BudgetRepository
import com.foyer.budget.data.SettingsStore
import com.foyer.budget.i18n.L10n
import com.foyer.budget.notify.DueReminders
import com.foyer.budget.sync.SyncScheduler
import com.foyer.budget.ui.components.MoneySettings
import com.foyer.budget.ui.theme.ThemeStore

class BudgetApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.build(this) }

    val repository: BudgetRepository by lazy {
        val settings = SettingsStore(this)
        BudgetRepository(database, settings) {
            if (settings.syncConfig.value.isConfigured) SyncScheduler.requestSync(this)
        }
    }

    override fun onCreate() {
        super.onCreate()
        L10n.init(this)
        ThemeStore.init(this)
        MoneySettings.currencyCode = repository.settings.currency.value
        DueReminders.createChannel(this)
        DueReminders.schedule(this)
        if (repository.settings.syncConfig.value.isConfigured) {
            SyncScheduler.schedulePeriodic(this)
            SyncScheduler.requestSync(this, delaySeconds = 0)
        }
    }
}
