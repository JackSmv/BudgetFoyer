package com.foyer.budget.ui.transactions

import com.foyer.budget.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.foyer.budget.data.BudgetAlert
import com.foyer.budget.ui.components.ProgressTrack
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.components.label
import com.foyer.budget.ui.theme.MustardDeep
import com.foyer.budget.ui.theme.Negative

/** Alert message shown when saving an expense close to or over the limit. */
@Composable
fun BudgetAlertDialog(
    alert: BudgetAlert,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmLabel: String = stringResource(R.string.save_anyway),
    dismissLabel: String = stringResource(R.string.edit),
) {
    val (title, color, icon) = when (alert.level) {
        BudgetAlert.Level.NEAR -> Triple(stringResource(R.string.budget_almost_reached), MustardDeep, Icons.Filled.WarningAmber)
        BudgetAlert.Level.REACHED -> Triple(stringResource(R.string.budget_reached), Color(0xFFD08A2E), Icons.Filled.ReportProblem)
        BudgetAlert.Level.OVER -> Triple(stringResource(R.string.budget_exceeded), Negative, Icons.Filled.ErrorOutline)
    }
    val remaining = alert.limitCents - alert.spentCents
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(icon, null, tint = color) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.budget_alert_message, alert.subName, alert.percent, alert.month.label()),
                )
                ProgressTrack(alert.spentCents.toFloat() / alert.limitCents, color, height = 10.dp)
                Line(stringResource(R.string.spent), formatMoney(alert.spentCents), color)
                Line(stringResource(R.string.limit), formatMoney(alert.limitCents), MaterialTheme.colorScheme.onSurface)
                if (remaining >= 0) {
                    Line(stringResource(R.string.remaining_available), formatMoney(remaining), MaterialTheme.colorScheme.onSurface)
                } else {
                    Line(stringResource(R.string.overrun), formatMoney(-remaining), Negative)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } },
    )
}

@Composable
private fun Line(label: String, value: String, color: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = color)
    }
}
