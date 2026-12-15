package com.foyer.budget.data

import android.content.Context
import android.os.Build
import com.foyer.budget.BuildConfig
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID

/** Google Sheets sync configuration. */
data class SyncConfig(val scriptUrl: String = "", val secret: String = "") {
    val isConfigured get() = scriptUrl.isNotBlank() && secret.isNotBlank()

    /**
     * Connection code holding the URL and the key ("budgetfoyer://connect?url=…&key=…"): shown as a QR code
     * by the sheet's setup menu and by a phone already connected, so others join without typing.
     */
    fun toConnectionCode(): String =
        "$CONNECT_PREFIX?url=${URLEncoder.encode(scriptUrl.trim(), "UTF-8")}&key=${URLEncoder.encode(secret.trim(), "UTF-8")}"

    companion object {
        const val CONNECT_PREFIX = "budgetfoyer://connect"

        /** Reads a connection code (scanned or pasted, surrounding text ignored); null if it is not one. */
        fun fromConnectionCode(text: String): SyncConfig? {
            val start = text.indexOf(CONNECT_PREFIX).takeIf { it >= 0 } ?: return null
            val query = text.substring(start + CONNECT_PREFIX.length).trim().substringBefore(' ').removePrefix("?")
            val params = query.split('&').mapNotNull { p ->
                val (k, v) = p.split('=', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
                k to runCatching { URLDecoder.decode(v, "UTF-8") }.getOrNull()
            }.toMap()
            val url = params["url"]?.trim().orEmpty()
            val key = params["key"]?.trim().orEmpty()
            return SyncConfig(url, key).takeIf { url.startsWith("https://") && key.isNotEmpty() }
        }
    }
}

/** Order of the allocated budgets (categories and their sub-categories). */
enum class BudgetSort {
    ALPHABETICAL,
    /** Smallest remaining amount first (overspent budgets first). */
    REMAINING_ASC,
    /** Largest remaining amount first. */
    REMAINING_DESC,
    /** Nearest due date first (budgets without one at the end). */
    DUE_DATE,
}

/** Due-date reminders: on/off and how many days before the due date they start. */
data class ReminderSettings(val enabled: Boolean = true, val daysBefore: Int = SettingsStore.DEFAULT_REMINDER_DAYS)

/** Simple app preferences. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _currency = MutableStateFlow(prefs.getString(KEY_CURRENCY, DEFAULT_CURRENCY) ?: DEFAULT_CURRENCY)
    val currency: StateFlow<String> = _currency.asStateFlow()

    private val _payday = MutableStateFlow(prefs.getInt(KEY_PAYDAY, DEFAULT_PAYDAY))
    /** Day of the month from which next month's salary usually arrives. */
    val payday: StateFlow<Int> = _payday.asStateFlow()

    /** Unique, permanent identifier of this phone. */
    val deviceId: String = prefs.getString(KEY_DEVICE_ID, null) ?: UUID.randomUUID().toString().also {
        prefs.edit { putString(KEY_DEVICE_ID, it) }
    }

    private val _deviceName = MutableStateFlow(prefs.getString(KEY_DEVICE_NAME, null) ?: defaultDeviceName())
    /** Readable device name, saved with every change (traceability). */
    val deviceName: StateFlow<String> = _deviceName.asStateFlow()

    init {
        // New install: connect to the household sheet built into the app (see app/build.gradle.kts).
        // Only when the connection was never set on this phone, so a manual change or disconnection is kept.
        if (!prefs.contains(KEY_SYNC_URL) && BuildConfig.DEFAULT_SYNC_URL.isNotBlank() && BuildConfig.DEFAULT_SYNC_SECRET.isNotBlank()) {
            prefs.edit {
                putString(KEY_SYNC_URL, BuildConfig.DEFAULT_SYNC_URL)
                putString(KEY_SYNC_SECRET, BuildConfig.DEFAULT_SYNC_SECRET)
            }
        }
    }

    private val _sync = MutableStateFlow(
        SyncConfig(prefs.getString(KEY_SYNC_URL, "") ?: "", prefs.getString(KEY_SYNC_SECRET, "") ?: "")
    )

    /** Connection built into this build of the app, if any. */
    val builtInSync: SyncConfig get() = SyncConfig(BuildConfig.DEFAULT_SYNC_URL, BuildConfig.DEFAULT_SYNC_SECRET)
    val syncConfig: StateFlow<SyncConfig> = _sync.asStateFlow()

    /** Server cursor: everything with a higher revision has not been received yet. */
    var lastRev: Long
        get() = prefs.getLong(KEY_LAST_REV, 0)
        set(v) = prefs.edit { putLong(KEY_LAST_REV, v) }

    /**
     * True once the server revisions of rows have been received (v5). Before that, everything is downloaded again
     * to learn each row's version and avoid reporting false conflicts.
     */
    var revisionsKnown: Boolean
        get() = prefs.getBoolean("sync_revisions_known", false)
        set(v) = prefs.edit { putBoolean("sync_revisions_known", v) }

    /** True once all local data has been uploaded at least once. */
    var initialUploadDone: Boolean
        get() = prefs.getBoolean(KEY_INITIAL_UPLOAD, false)
        set(v) = prefs.edit { putBoolean(KEY_INITIAL_UPLOAD, v) }

    private val _hideHomeAmounts = MutableStateFlow(prefs.getBoolean(KEY_HIDE_HOME_AMOUNTS, false))
    /** Amounts of the home balance card hidden (privacy). Local to this phone. */
    val hideHomeAmounts: StateFlow<Boolean> = _hideHomeAmounts.asStateFlow()

    fun setHideHomeAmounts(hide: Boolean) {
        prefs.edit { putBoolean(KEY_HIDE_HOME_AMOUNTS, hide) }
        _hideHomeAmounts.value = hide
    }

    private fun readSort(key: String): BudgetSort? =
        prefs.getString(key, null)?.let { runCatching { BudgetSort.valueOf(it) }.getOrNull() }

    private val _budgetSort = MutableStateFlow(
        BudgetSection.entries.associateWith { section ->
            // Before one order per section, a single order applied to all: it is their starting value.
            // FIXED / VARIABLE keep the keys of the former per-kind orders (same names).
            readSort("${KEY_BUDGET_SORT}_${section.name}") ?: readSort(KEY_BUDGET_SORT) ?: BudgetSort.ALPHABETICAL
        }
    )
    /** Order of the allocated budgets in each section of Budgets. Local to this phone. */
    val budgetSort: StateFlow<Map<BudgetSection, BudgetSort>> = _budgetSort.asStateFlow()

    fun setBudgetSort(section: BudgetSection, sort: BudgetSort) {
        prefs.edit { putString("${KEY_BUDGET_SORT}_${section.name}", sort.name) }
        _budgetSort.value = _budgetSort.value + (section to sort)
    }

    private val _reminders = MutableStateFlow(
        ReminderSettings(prefs.getBoolean(KEY_REMINDERS_ON, true), prefs.getInt(KEY_REMINDER_DAYS, DEFAULT_REMINDER_DAYS))
    )
    /** Due-date reminders of budgets. Local to this phone. */
    val reminders: StateFlow<ReminderSettings> = _reminders.asStateFlow()

    fun setReminders(settings: ReminderSettings) {
        prefs.edit {
            putBoolean(KEY_REMINDERS_ON, settings.enabled)
            putInt(KEY_REMINDER_DAYS, settings.daysBefore)
        }
        _reminders.value = settings
    }

    /** Last day (epoch day) the due-date reminders were posted, so they are sent once a day. */
    var lastReminderDay: Long
        get() = prefs.getLong(KEY_LAST_REMINDER_DAY, 0)
        set(v) = prefs.edit { putLong(KEY_LAST_REMINDER_DAY, v) }

    /** Grouping levels chosen in Opérations, comma-separated (null: never chosen). Local to this phone. */
    var operationsGrouping: String?
        get() = prefs.getString("operations_grouping", null)
        set(v) = prefs.edit { putString("operations_grouping", v) }

    var lastSyncAt: Long
        get() = prefs.getLong(KEY_LAST_SYNC_AT, 0)
        set(v) = prefs.edit { putLong(KEY_LAST_SYNC_AT, v) }

    fun setCurrency(code: String) {
        prefs.edit { putString(KEY_CURRENCY, code) }
        _currency.value = code
    }

    fun setPayday(day: Int) {
        val d = day.coerceIn(1, 31)
        prefs.edit { putInt(KEY_PAYDAY, d) }
        _payday.value = d
    }

    fun setDeviceName(name: String) {
        val n = name.trim().ifEmpty { defaultDeviceName() }
        prefs.edit { putString(KEY_DEVICE_NAME, n) }
        _deviceName.value = n
    }

    /** Switching sheets starts over: everything will be sent again and re-read. */
    fun setSyncConfig(config: SyncConfig) {
        val trimmed = SyncConfig(config.scriptUrl.trim(), config.secret.trim())
        if (trimmed.scriptUrl != _sync.value.scriptUrl) {
            lastRev = 0
            initialUploadDone = false
        }
        prefs.edit {
            putString(KEY_SYNC_URL, trimmed.scriptUrl)
            putString(KEY_SYNC_SECRET, trimmed.secret)
        }
        _sync.value = trimmed
    }

    private fun defaultDeviceName(): String =
        "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".trim()

    companion object {
        const val DEFAULT_CURRENCY = "MGA"
        const val DEFAULT_PAYDAY = 25
        private const val KEY_CURRENCY = "currency"
        private const val KEY_PAYDAY = "payday"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_DEVICE_NAME = "device_name"
        private const val KEY_SYNC_URL = "sync_url"
        private const val KEY_SYNC_SECRET = "sync_secret"
        private const val KEY_LAST_REV = "sync_last_rev"
        private const val KEY_INITIAL_UPLOAD = "sync_initial_upload"
        private const val KEY_LAST_SYNC_AT = "sync_last_at"
        private const val KEY_HIDE_HOME_AMOUNTS = "hide_home_amounts"
        private const val KEY_BUDGET_SORT = "budget_sort"
        private const val KEY_REMINDERS_ON = "reminders_on"
        private const val KEY_REMINDER_DAYS = "reminder_days"
        private const val KEY_LAST_REMINDER_DAY = "reminder_last_day"
        const val DEFAULT_REMINDER_DAYS = 3
    }
}
