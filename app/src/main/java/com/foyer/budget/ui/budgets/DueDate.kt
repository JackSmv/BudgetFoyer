package com.foyer.budget.ui.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.foyer.budget.R
import com.foyer.budget.data.ReminderSettings
import com.foyer.budget.i18n.L10n
import com.foyer.budget.notify.DueReminders
import com.foyer.budget.ui.components.InfoHint
import com.foyer.budget.ui.theme.AccentDeep
import com.foyer.budget.ui.theme.Negative
import com.foyer.budget.ui.theme.Positive
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** "5 déc. 2026": date of a due date or an income. */
@Composable
internal fun LocalDate.shortLabel(withYear: Boolean = true): String {
    val pattern = stringResource(R.string.fmt_short_date) + if (withYear) " yyyy" else ""
    return format(DateTimeFormatter.ofPattern(pattern, L10n.locale))
}

/** Date picker in a dialog; [allowed] limits the selectable days. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickDateDialog(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
    allowed: ((LocalDate) -> Boolean)? = null,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                allowed?.invoke(Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()) ?: true
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onDismiss()
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) { DatePicker(state) }
}

/** Due date field of the budget dialog: choose a date (reminder) or remove it. */
@Composable
internal fun DueDateField(dueDate: LocalDate?, defaultDate: LocalDate, onChange: (LocalDate?) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.due_date), style = MaterialTheme.typography.titleSmall)
        InfoHint(stringResource(R.string.due_date_help), title = stringResource(R.string.due_date))
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { picking = true }, modifier = Modifier.weight(1f)) {
            Icon(Icons.Outlined.Event, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(dueDate?.shortLabel() ?: stringResource(R.string.add_due_date))
        }
        if (dueDate != null) {
            IconButton(onClick = { onChange(null) }) { Icon(Icons.Outlined.Close, stringResource(R.string.remove_due_date)) }
        }
    }
    if (picking) PickDateDialog(dueDate ?: defaultDate, onDismiss = { picking = false }, onPick = onChange)
}

/**
 * Due date of a budget, with its state: paid (nothing left to spend), overdue, soon (within the reminder
 * window) or later.
 */
@Composable
internal fun DueBadge(dueDate: LocalDate, remainingCents: Long, isSavings: Boolean, reminders: ReminderSettings) {
    val today = LocalDate.now()
    val days = ChronoUnit.DAYS.between(today, dueDate)
    val paid = remainingCents <= 0
    val (color, text) = when {
        paid -> Positive to stringResource(R.string.due_paid, dueDate.shortLabel(withYear = false))
        // Savings are set aside by their budget: past the date without an operation, nothing is late.
        isSavings && days < 0 -> MaterialTheme.colorScheme.onSurfaceVariant to stringResource(R.string.due_on, dueDate.shortLabel(withYear = false))
        days < 0 -> Negative to stringResource(R.string.due_badge, dueDate.shortLabel(withYear = false), DueReminders.whenText(days))
        days <= reminders.daysBefore -> AccentDeep to stringResource(R.string.due_badge, dueDate.shortLabel(withYear = false), DueReminders.whenText(days))
        else -> MaterialTheme.colorScheme.onSurfaceVariant to stringResource(R.string.due_on, dueDate.shortLabel(withYear = false))
    }
    val icon = when {
        paid -> Icons.Outlined.TaskAlt
        isSavings && days < 0 -> Icons.Outlined.Event
        days <= reminders.daysBefore -> Icons.Outlined.NotificationsActive
        else -> Icons.Outlined.Event
    }
    Row(
        Modifier
            .padding(top = 3.dp)
            .clip(MaterialTheme.shapes.small)
            .background(if (color == Color.Unspecified) Color.Transparent else color.copy(alpha = 0.12f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(14.dp), tint = color)
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Medium)
    }
}
