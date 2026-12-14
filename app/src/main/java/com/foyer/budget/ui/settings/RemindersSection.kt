package com.foyer.budget.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.foyer.budget.R
import com.foyer.budget.i18n.L10n
import com.foyer.budget.ui.components.SectionCard
import kotlinx.coroutines.launch

/** Choices of "how many days before the due date" for reminders. */
private val reminderDays = listOf(0 to R.string.remind_same_day, 1 to R.string.remind_1_day, 3 to R.string.remind_3_days, 7 to R.string.remind_7_days)

/** Due-date reminders of budgets: on/off, how early, and a button to see them right away. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemindersSection(viewModel: SettingsViewModel, onMessage: (String) -> Unit) {
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun askPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    SectionCard(title = stringResource(R.string.due_reminders), info = stringResource(R.string.due_reminders_help)) {
        Row(
            Modifier.fillMaxWidth().clickable { viewModel.setReminders(reminders.copy(enabled = !reminders.enabled)) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.remind_unpaid_due_dates), Modifier.weight(1f))
            Switch(checked = reminders.enabled, onCheckedChange = {
                viewModel.setReminders(reminders.copy(enabled = it))
                if (it) askPermission()
            })
        }
        if (reminders.enabled) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.remind_from), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                reminderDays.forEach { (days, label) ->
                    FilterChip(
                        selected = reminders.daysBefore == days,
                        onClick = { viewModel.setReminders(reminders.copy(daysBefore = days)) },
                        label = { Text(stringResource(label)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = {
                    askPermission()
                    scope.launch {
                        val n = viewModel.remindNow(context)
                        onMessage(if (n == 0) L10n.string(R.string.no_due_soon) else L10n.string(R.string.due_reminder_sent, n))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.NotificationsActive, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.show_due_now))
            }
        }
    }
}
