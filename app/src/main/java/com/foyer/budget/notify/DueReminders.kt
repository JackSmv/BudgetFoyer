package com.foyer.budget.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.foyer.budget.BudgetApplication
import com.foyer.budget.MainActivity
import com.foyer.budget.R
import com.foyer.budget.data.AppDatabase
import com.foyer.budget.data.Budget
import com.foyer.budget.data.DueRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.foyer.budget.i18n.L10n
import com.foyer.budget.ui.components.formatMoney
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

/** A budget whose due date is near (or just passed) and that is not fully paid yet. */
data class DueItem(val row: DueRow, val daysLeft: Long) {
    val budget: Budget get() = row.budget
    val name: String get() = row.subName
    val remainingCents: Long get() = row.remainingCents

    /** Within the reminder window (or overdue): counted on the bell and sent as a notification. */
    fun isUrgent(daysBefore: Int) = daysLeft <= daysBefore
}

/**
 * Unpaid due budgets among [rows], seen on [today]: overdue for less than [DueReminders.OVERDUE_DAYS] days
 * (except savings, only reminded until their due date) or due later. Sorted by due date.
 */
fun unpaidDueItems(rows: List<DueRow>, today: LocalDate): List<DueItem> = rows.mapNotNull { r ->
    val due = r.budget.dueDate ?: return@mapNotNull null
    val daysLeft = ChronoUnit.DAYS.between(today, due)
    when {
        r.budget.limitCents <= 0 || r.remainingCents <= 0 -> null
        daysLeft < -DueReminders.OVERDUE_DAYS -> null
        r.isSavings && daysLeft < 0 -> null
        else -> DueItem(r, daysLeft)
    }
}.sortedBy { it.daysLeft }

/**
 * Due-date reminders of budgets: once a day (from [NOTIFY_FROM_HOUR]), a notification lists the budgets
 * due within the chosen number of days, or overdue for less than [OVERDUE_DAYS] days, that are still unpaid
 * (expenses of the month below the limit).
 */
object DueReminders {
    const val CHANNEL_ID = "due_reminders"
    private const val NOTIFICATION_ID = 1001
    private const val WORK_NAME = "due-reminders"
    /** Reminders are not posted before this hour. */
    private const val NOTIFY_FROM_HOUR = 8
    /** An unpaid overdue budget is still reminded during this many days. */
    const val OVERDUE_DAYS = 7
    /** Intent extras: open the Budgets tab on the given month. */
    const val EXTRA_OPEN = "open"
    const val EXTRA_MONTH = "month"
    /** Sub-category of the budget to scroll to (the most urgent one). */
    const val EXTRA_SUB = "sub"
    const val OPEN_BUDGETS = "budgets"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID, L10n.string(R.string.reminders_channel), NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = L10n.string(R.string.reminders_channel_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Checks every few hours; the notification itself is posted at most once a day. */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<DueReminderWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Days ahead listed under the bell (beyond the reminder window, as "later"). */
    const val UPCOMING_DAYS = 31

    /** Unpaid budgets due from [OVERDUE_DAYS] days ago to [UPCOMING_DAYS] days after [today], kept up to date. */
    fun observeUpcoming(db: AppDatabase, today: LocalDate): Flow<List<DueItem>> =
        db.budgetDao().observeDue(
            today.minusDays(OVERDUE_DAYS.toLong()).toEpochDay(),
            today.plusDays(UPCOMING_DAYS.toLong()).toEpochDay(),
        ).map { unpaidDueItems(it, today) }

    /** Unpaid budgets due between [OVERDUE_DAYS] days ago and [daysBefore] days from [today]: the notification. */
    suspend fun dueItems(db: AppDatabase, today: LocalDate, daysBefore: Int): List<DueItem> =
        observeUpcoming(db, today).first().filter { it.isUrgent(daysBefore) }

    fun whenText(daysLeft: Long): String = when {
        daysLeft < 0 -> L10n.string(R.string.due_overdue_days, -daysLeft)
        daysLeft == 0L -> L10n.string(R.string.due_today)
        daysLeft == 1L -> L10n.string(R.string.due_tomorrow)
        else -> L10n.string(R.string.due_in_days, daysLeft)
    }

    fun post(context: Context, items: List<DueItem>) {
        if (items.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val lines = items.map { "${it.name} : ${whenText(it.daysLeft)} — ${formatMoney(it.remainingCents)}" }
        val title = if (items.size == 1) L10n.string(R.string.due_notification_title_one, items[0].name)
        else L10n.string(R.string.due_notification_title_many, items.size)
        val text = if (items.size == 1) L10n.string(R.string.due_notification_one, whenText(items[0].daysLeft), formatMoney(items[0].remainingCents))
        else lines.joinToString(" · ")
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_OPEN, OPEN_BUDGETS)
            .putExtra(EXTRA_MONTH, items.first().budget.yearMonth)
            .putExtra(EXTRA_SUB, items.first().budget.subCategoryId)
        val pending = PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val style = NotificationCompat.InboxStyle().also { s -> lines.forEach(s::addLine) }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF34597F.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(if (items.size == 1) NotificationCompat.BigTextStyle().bigText(text) else style)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Notifications refused by the user.
        }
    }

    /** Daily check: posts the reminder once a day, from [NOTIFY_FROM_HOUR]. */
    suspend fun runDaily(context: Context) {
        val app = context.applicationContext as BudgetApplication
        val settings = app.repository.settings
        val prefs = settings.reminders.value
        if (!prefs.enabled) return
        val today = LocalDate.now()
        if (settings.lastReminderDay == today.toEpochDay() || LocalTime.now().hour < NOTIFY_FROM_HOUR) return
        val items = dueItems(app.database, today, prefs.daysBefore)
        settings.lastReminderDay = today.toEpochDay()
        post(context, items)
    }
}

class DueReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        DueReminders.runDaily(applicationContext)
        return Result.success()
    }
}
