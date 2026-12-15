package com.foyer.budget.ui.budgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.foyer.budget.R
import com.foyer.budget.data.BudgetSection
import com.foyer.budget.data.CapMode
import com.foyer.budget.data.SectionCap
import com.foyer.budget.ui.components.centsToInput
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.components.parseMoneyToCents
import com.foyer.budget.ui.theme.Negative
import java.text.NumberFormat

/** "12,5" for 12.5 (percentages: up to two decimals, no trailing zeros). */
fun formatPercent(value: Double): String =
    NumberFormat.getNumberInstance(java.util.Locale.FRANCE).apply { maximumFractionDigits = 2 }.format(value)

/** "12,5" or "12.5" -> 12.5; null if invalid. */
fun parsePercent(input: String): Double? = input.trim().replace(',', '.').toDoubleOrNull()

/**
 * Popup to cap a section of Budgets: a fixed amount, or a percentage of the month's total income.
 * The cap cannot be lower than what is already allocated in the section ([allocatedCents]).
 */
@Composable
fun SectionCapDialog(
    section: BudgetSection,
    current: SectionCap?,
    incomeCents: Long,
    allocatedCents: Long,
    onDismiss: () -> Unit,
    onSave: (mode: CapMode, amountCents: Long?, percent: Double?) -> Unit,
) {
    var mode by remember { mutableStateOf(current?.mode ?: CapMode.AMOUNT) }
    var amount by remember { mutableStateOf(current?.amountCents?.let(::centsToInput) ?: "") }
    var percent by remember { mutableStateOf(current?.percent?.let(::formatPercent) ?: "") }
    val amountCents = parseMoneyToCents(amount)
    val percentValue = parsePercent(percent)
    val capCents: Long? = when (mode) {
        CapMode.AMOUNT -> amountCents?.takeIf { it > 0 }
        CapMode.PERCENT -> percentValue?.takeIf { it > 0 && it <= 100 }?.let {
            SectionCap("", section, CapMode.PERCENT, percent = it).capCents(incomeCents)
        }
    }
    val belowAllocated = capCents != null && capCents < allocatedCents

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.section_cap_of, section.label)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.section_cap_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                ModeOption(stringResource(R.string.cap_fixed_amount), mode == CapMode.AMOUNT) { mode = CapMode.AMOUNT }
                ModeOption(stringResource(R.string.cap_percent_of_income), mode == CapMode.PERCENT) { mode = CapMode.PERCENT }
                Spacer(Modifier.height(8.dp))
                if (mode == CapMode.AMOUNT) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { v -> amount = v.filter { it.isDigit() || it == ',' || it == '.' } },
                        label = { Text(stringResource(R.string.cap_amount)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = percent,
                        onValueChange = { v -> percent = v.filter { it.isDigit() || it == ',' || it == '.' } },
                        label = { Text(stringResource(R.string.cap_percentage)) },
                        suffix = { Text("%") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.cap_income_base, formatMoney(incomeCents)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (incomeCents == 0L) {
                        Text(stringResource(R.string.cap_no_income_yet), style = MaterialTheme.typography.bodySmall, color = Negative)
                    }
                    if (percentValue != null && percentValue > 100) {
                        Text(stringResource(R.string.cap_percent_max), style = MaterialTheme.typography.bodySmall, color = Negative)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (capCents != null) {
                    Text(
                        stringResource(R.string.cap_result, formatMoney(capCents)),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    stringResource(R.string.cap_already_allocated, formatMoney(allocatedCents)),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (belowAllocated) {
                    Text(
                        stringResource(R.string.cap_below_allocated),
                        style = MaterialTheme.typography.bodySmall,
                        color = Negative,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = capCents != null && !belowAllocated,
                onClick = { onSave(mode, amountCents, percentValue) },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ModeOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
