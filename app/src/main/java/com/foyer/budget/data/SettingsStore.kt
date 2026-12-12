package com.foyer.budget.data

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/** Google Sheets sync configuration. */
data class SyncConfig(val scriptUrl: String = "", val secret: String = "") {
    val isConfigured get() = scriptUrl.isNotBlank() && secret.isNotBlank()
}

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

    private val _sync = MutableStateFlow(
        SyncConfig(prefs.getString(KEY_SYNC_URL, "") ?: "", prefs.getString(KEY_SYNC_SECRET, "") ?: "")
    )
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
    }
}
