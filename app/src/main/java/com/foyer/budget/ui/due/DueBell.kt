package com.foyer.budget.ui.due

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.foyer.budget.R
import com.foyer.budget.i18n.L10n
import com.foyer.budget.notify.DueItem
import com.foyer.budget.notify.DueReminders
import com.foyer.budget.ui.components.CategoryAvatar
import com.foyer.budget.ui.components.EmptyState
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.components.label
import com.foyer.budget.ui.components.toColor
import com.foyer.budget.ui.theme.AccentDeep
import com.foyer.budget.ui.theme.Negative
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** Bell next to Settings: number of urgent due dates and what opens the list. Null: no bell. */
class DueBell(val urgentCount: Int, val onClick: () -> Unit)

val LocalDueBell = compositionLocalOf<DueBell?> { null }

/** Bell button with a badge counting overdue and soon-due budgets. */
@Composable
fun DueBellAction() {
    val bell = LocalDueBell.current ?: return
    val n = bell.urgentCount
    IconButton(onClick = bell.onClick) {
        BadgedBox(badge = {
            if (n > 0) Badge(containerColor = Negative, contentColor = Color.White) { Text(if (n > 9) "9+" else "$n") }
        }) {
            Icon(
                if (n > 0) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsNone,
                stringResource(R.string.upcoming_due_dates),
            )
        }
    }
}

/** List of unpaid due budgets (overdue, soon, later); a row opens Budgets on its month. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DueSheet(state: DueState, onDismiss: () -> Unit, onOpen: (DueItem) -> Unit, onSettings: (() -> Unit)?) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Notifications, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.upcoming_due_dates), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            }
            Text(
                stringResource(R.string.upcoming_due_dates_sub),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.items.isEmpty()) {
                EmptyState(stringResource(R.string.no_upcoming_due))
            }
            DueGroup(stringResource(R.string.due_group_overdue), state.overdue, Negative, onOpen)
            DueGroup(stringResource(R.string.due_group_soon, state.daysBefore), state.soon, AccentDeep, onOpen)
            DueGroup(stringResource(R.string.due_group_later), state.later, MaterialTheme.colorScheme.onSurfaceVariant, onOpen)
            if (onSettings != null) {
                TextButton(onClick = onSettings, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.reminder_settings))
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DueGroup(title: String, items: List<DueItem>, color: Color, onOpen: (DueItem) -> Unit) {
    if (items.isEmpty()) return
    Text(title, style = MaterialTheme.typography.titleSmall, color = color, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
    val fmt = DateTimeFormatter.ofPattern(stringResource(R.string.fmt_short_date), L10n.locale)
    items.forEachIndexed { i, item ->
        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        val month = YearMonth.parse(item.budget.yearMonth)
        Row(
            Modifier.fillMaxWidth().clickable { onOpen(item) }.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryAvatar(item.row.categoryName, item.row.categoryColor.toColor(), size = 36.dp, icon = item.row.categoryIcon)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(R.string.due_line, item.budget.dueDate!!.format(fmt), DueReminders.whenText(item.daysLeft), month.label()),
                    style = MaterialTheme.typography.bodySmall, color = color,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(formatMoney(item.remainingCents), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.left_to_pay), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
