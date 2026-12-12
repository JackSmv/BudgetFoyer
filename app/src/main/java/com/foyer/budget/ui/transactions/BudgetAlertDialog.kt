package com.foyer.budget.ui.transactions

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

/** Message d'alerte affiché à la validation d'une dépense proche ou au-delà du plafond. */
@Composable
fun BudgetAlertDialog(
    alert: BudgetAlert,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmLabel: String = "Enregistrer quand même",
    dismissLabel: String = "Modifier",
) {
    val (title, color, icon) = when (alert.level) {
        BudgetAlert.Level.NEAR -> Triple("Budget presque atteint", MustardDeep, Icons.Filled.WarningAmber)
        BudgetAlert.Level.REACHED -> Triple("Budget atteint", Color(0xFFD08A2E), Icons.Filled.ReportProblem)
        BudgetAlert.Level.OVER -> Triple("Budget dépassé", Negative, Icons.Filled.ErrorOutline)
    }
    val remaining = alert.limitCents - alert.spentCents
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(icon, null, tint = color) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Avec cette dépense, « ${alert.subName} » atteint ${alert.percent} % " +
                        "de son budget de ${alert.month.label()}.",
                )
                ProgressTrack(alert.spentCents.toFloat() / alert.limitCents, color, height = 10.dp)
                Line("Dépensé", formatMoney(alert.spentCents), color)
                Line("Plafond", formatMoney(alert.limitCents), MaterialTheme.colorScheme.onSurface)
                if (remaining >= 0) {
                    Line("Reste disponible", formatMoney(remaining), MaterialTheme.colorScheme.onSurface)
                } else {
                    Line("Dépassement", formatMoney(-remaining), Negative)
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
