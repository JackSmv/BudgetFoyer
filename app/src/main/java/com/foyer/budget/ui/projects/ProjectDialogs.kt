package com.foyer.budget.ui.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.foyer.budget.ui.theme.Brand
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.foyer.budget.R
import com.foyer.budget.data.Project
import com.foyer.budget.data.ProjectEntry
import com.foyer.budget.data.ProjectEntryType
import com.foyer.budget.data.ProjectSummary
import com.foyer.budget.data.SavingsOverview
import com.foyer.budget.ui.budgets.PickDateDialog
import com.foyer.budget.ui.budgets.shortLabel
import com.foyer.budget.ui.components.SavingsColor
import com.foyer.budget.ui.components.centsToInput
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.components.parseMoneyToCents
import com.foyer.budget.ui.theme.AccentDeep
import com.foyer.budget.ui.theme.Negative
import java.time.YearMonth

/** Keeps only what an amount can contain. */
private fun amountInput(v: String) = v.filter { it.isDigit() || it == ',' || it == '.' || it == ' ' }

/** Creates ([project] null) or edits a project: name, total amount needed, note. */
@Composable
fun ProjectDialog(project: Project?, onDismiss: () -> Unit, onSave: (Project) -> Unit) {
    var name by remember { mutableStateOf(project?.name.orEmpty()) }
    var target by remember { mutableStateOf(project?.targetCents?.let(::centsToInput).orEmpty()) }
    var note by remember { mutableStateOf(project?.note.orEmpty()) }
    var icon by remember { mutableStateOf(project?.icon.orEmpty().ifEmpty { "flag" }) }
    val targetCents = parseMoneyToCents(target)?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (project == null) R.string.new_project else R.string.edit_project)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text(stringResource(R.string.project_name)) },
                    placeholder = { Text(stringResource(R.string.project_name_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = target, onValueChange = { target = amountInput(it) },
                    label = { Text(stringResource(R.string.project_total_amount)) },
                    supportingText = { Text(stringResource(R.string.project_total_amount_help)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (targetCents != null) {
                    Text(formatMoney(targetCents), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text(stringResource(R.string.note_optional)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.project_icon), style = MaterialTheme.typography.labelLarge)
                ProjectIconPicker(icon) { icon = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && targetCents != null,
                onClick = {
                    val base = project ?: Project(name = "", targetCents = 0)
                    onSave(base.copy(name = name, targetCents = targetCents ?: 0, note = note, icon = icon))
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * Adds or edits a project movement ([entry] with id 0: new). A funding comes from a savings fund (its balance
 * is shown, and goes down) or from another source named freely; an expense is described by its label.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectEntryDialog(
    entry: ProjectEntry,
    summary: ProjectSummary,
    savings: SavingsOverview,
    otherSources: List<String>,
    onDismiss: () -> Unit,
    onSave: (ProjectEntry) -> Unit,
    onDelete: () -> Unit,
) {
    val isNew = entry.id == 0L
    val funding = entry.type == ProjectEntryType.FUNDING
    var amount by remember { mutableStateOf(if (isNew) "" else centsToInput(entry.amountCents)) }
    var date by remember { mutableStateOf(entry.date) }
    var label by remember { mutableStateOf(entry.label) }
    /** Chosen savings fund; null = another source (see [otherChosen]). */
    var fundId by remember { mutableStateOf(entry.savingsSubId) }
    /** A new funding starts with no source chosen: the user picks one. */
    var otherChosen by remember { mutableStateOf(!isNew && entry.savingsSubId == null) }
    val sourceChosen = !funding || fundId != null || otherChosen
    var otherName by remember { mutableStateOf(if (entry.savingsSubId == null) entry.sourceName else "") }
    var pickingDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val cents = parseMoneyToCents(amount)?.takeIf { it > 0 }
    val fund = savings.line(fundId)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    when {
                        funding && isNew -> R.string.new_funding
                        funding -> R.string.edit_funding
                        isNew -> R.string.new_project_expense
                        else -> R.string.edit_project_expense
                    }
                )
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(summary.project.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = amount, onValueChange = { amount = amountInput(it) },
                    label = { Text(stringResource(R.string.amount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = { pickingDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Event, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(date.shortLabel())
                }
                if (funding) {
                    Text(stringResource(R.string.funding_source), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val upTo = maxOf(YearMonth.now(), YearMonth.from(date))
                        savings.lines.forEach { l ->
                            // Each fund with its balance, so the right one is easy to pick.
                            val balance = savings.balance(l.id, upTo) + (if (!isNew && entry.savingsSubId == l.id) entry.amountCents else 0)
                            SourceChip("${l.sub.name} · ${formatMoney(balance)}", Icons.Outlined.Savings, fundId == l.id) {
                                fundId = l.id; otherChosen = false
                            }
                        }
                        SourceChip(stringResource(R.string.other_source), Icons.Outlined.AccountBalanceWallet, otherChosen) {
                            fundId = null; otherChosen = true
                        }
                    }
                    if (savings.lines.isEmpty()) {
                        Text(stringResource(R.string.no_savings_fund_for_project), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (fund != null) {
                        // Balance before this funding (the edited one is given back to the fund).
                        val upTo = maxOf(YearMonth.now(), YearMonth.from(date))
                        val before = savings.balance(fund.id, upTo) + (if (!isNew && entry.savingsSubId == fund.id) entry.amountCents else 0)
                        Text(
                            stringResource(R.string.fund_balance_now, formatMoney(before)),
                            style = MaterialTheme.typography.bodySmall, color = SavingsColor, fontWeight = FontWeight.SemiBold,
                        )
                        if (cents != null) {
                            val after = before - cents
                            Text(
                                stringResource(R.string.fund_balance_after, formatMoney(after)),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (after < 0) Negative else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (after < 0) {
                                Text(stringResource(R.string.fund_goes_negative), style = MaterialTheme.typography.bodySmall, color = Negative)
                            }
                        }
                    } else if (otherChosen) {
                        OutlinedTextField(
                            value = otherName, onValueChange = { otherName = it },
                            label = { Text(stringResource(R.string.other_source_name)) },
                            placeholder = { Text(stringResource(R.string.other_source_hint)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val suggestions = otherSources.filter { !it.equals(otherName.trim(), ignoreCase = true) }.take(6)
                        if (suggestions.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                suggestions.forEach { s -> SuggestionChip(onClick = { otherName = s }, label = { Text(s) }) }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = label, onValueChange = { label = it },
                    label = { Text(stringResource(if (funding) R.string.note_optional else R.string.project_expense_label)) },
                    placeholder = { if (!funding) Text(stringResource(R.string.project_expense_label_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!funding && cents != null) {
                    // Money still in hand for the project once this expense is paid.
                    val after = summary.availableCents + (if (isNew) 0 else entry.amountCents) - cents
                    Text(
                        stringResource(R.string.project_available_after, formatMoney(after)),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (after < 0) AccentDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (after < 0) {
                        Text(stringResource(R.string.project_expense_over_funds), style = MaterialTheme.typography.bodySmall, color = AccentDeep)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = cents != null && sourceChosen,
                onClick = {
                    onSave(
                        entry.copy(
                            amountCents = cents ?: 0, date = date, label = label,
                            savingsSubId = if (funding) fund?.id else null,
                            sourceName = if (!funding) "" else fund?.sub?.name ?: otherName,
                        )
                    )
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isNew) TextButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.delete), color = Negative) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )

    if (pickingDate) PickDateDialog(date, onDismiss = { pickingDate = false }, onPick = { date = it })
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(if (funding) R.string.delete_funding_title else R.string.delete_project_expense_title)) },
            text = {
                Text(
                    stringResource(
                        if (funding && entry.savingsSubId != null) R.string.delete_funding_savings_message else R.string.delete_entry_message,
                        formatMoney(entry.amountCents),
                    )
                )
            },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text(stringResource(R.string.delete), color = Negative) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Grid of the project icons; the chosen one is filled with the brand color. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectIconPicker(selected: String, onPick: (String) -> Unit) {
    val color = Brand
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ProjectIcons.forEach { (key, vector) ->
            val isSelected = key == selected
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) color else color.copy(alpha = 0.10f))
                    .clickable { onPick(key) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(vector, null, tint = if (isSelected) Color.White else color, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun SourceChip(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text) },
        leadingIcon = { Icon(icon, null, Modifier.size(18.dp)) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondary,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondary,
        ),
    )
}
