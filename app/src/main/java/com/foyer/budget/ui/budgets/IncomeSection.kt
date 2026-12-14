package com.foyer.budget.ui.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.foyer.budget.R
import com.foyer.budget.data.CategoryLine
import com.foyer.budget.data.MonthSummary
import com.foyer.budget.data.SubLine
import com.foyer.budget.data.TransactionDetails
import com.foyer.budget.data.TransactionType
import com.foyer.budget.data.yearMonth
import com.foyer.budget.ui.components.CategoryAvatar
import com.foyer.budget.ui.components.CategoryIconDot
import com.foyer.budget.ui.components.SectionCard
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.components.label
import com.foyer.budget.ui.components.parseMoneyToCents
import com.foyer.budget.ui.components.subColor
import com.foyer.budget.ui.components.toColor
import com.foyer.budget.ui.theme.Positive
import com.foyer.budget.ui.transactions.defaultDateFor
import java.time.LocalDate
import java.time.YearMonth

/** Where a new income goes: an income category and, if it has some, one of its sub-categories. */
internal data class IncomeTarget(val categoryId: Long, val subCategoryId: Long?, val name: String)

/**
 * "Revenus" section of Budgets, above the fixed expenses: what was received this month, per income
 * sub-category, with its operations; "Saisir" records a new income straight into the operations.
 */
internal fun androidx.compose.foundation.lazy.LazyListScope.incomeSection(
    s: MonthSummary,
    onAdd: (IncomeTarget) -> Unit,
    onOpen: (Long) -> Unit,
) {
    val incomes = s.transactions.filter { it.transaction.type == TransactionType.INCOME }
    item(key = "income-header") {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp)) {
            Text(stringResource(R.string.income_plural), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.received_this_month), Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(formatMoney(s.incomeCents), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Positive)
            }
        }
    }
    item(key = "income-card") {
        val lines = s.incomeLines
        SectionCard {
            if (lines.isEmpty()) {
                Text(stringResource(R.string.no_income_category), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@SectionCard
            }
            lines.forEachIndexed { i, line ->
                if (i > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                IncomeCategory(line, s.month, incomes, onAdd, onOpen)
            }
        }
    }
}

@Composable
private fun IncomeCategory(
    line: CategoryLine,
    month: YearMonth,
    incomes: List<TransactionDetails>,
    onAdd: (IncomeTarget) -> Unit,
    onOpen: (Long) -> Unit,
) {
    val color = line.colorArgb?.toColor() ?: MaterialTheme.colorScheme.outline
    val category = line.category
    Row(verticalAlignment = Alignment.CenterVertically) {
        CategoryAvatar(line.name, color, size = 32.dp, icon = line.icon)
        Spacer(Modifier.width(10.dp))
        Text(line.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(formatMoney(line.totalCents), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
    // A category without sub-categories receives its income directly.
    if (category != null && line.subs.none { it.sub != null }) {
        val own = incomes.filter { it.transaction.categoryId == category.id && it.transaction.subCategoryId == null }
        IncomeEntries(own, month, onOpen)
        AddIncomeButton { onAdd(IncomeTarget(category.id, null, line.name)) }
        return
    }
    line.subs.forEach { sub ->
        val entries = when {
            sub.sub != null -> incomes.filter { it.transaction.subCategoryId == sub.sub.id }
            category != null -> incomes.filter { it.transaction.categoryId == category.id && it.transaction.subCategoryId == null }
            else -> incomes.filter { it.categoryName == null && it.subCategoryName == null }
        }
        IncomeSubRow(
            sub, line.subColor(sub), line.icon, entries, month, onOpen,
            onAdd = if (category != null && sub.sub != null) ({ onAdd(IncomeTarget(category.id, sub.sub.id, sub.name)) }) else null,
        )
    }
}

@Composable
private fun IncomeSubRow(
    sub: SubLine,
    color: androidx.compose.ui.graphics.Color,
    icon: String,
    entries: List<TransactionDetails>,
    month: YearMonth,
    onOpen: (Long) -> Unit,
    onAdd: (() -> Unit)?,
) {
    Column(Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIconDot(icon, color, 16.dp)
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Text(sub.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                    if (sub.spentCents > 0) stringResource(R.string.received_amount, formatMoney(sub.spentCents))
                    else stringResource(R.string.nothing_received),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (sub.spentCents > 0) Positive else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onAdd != null) AddIncomeButton(onAdd)
        }
        IncomeEntries(entries, month, onOpen)
    }
}

@Composable
private fun AddIncomeButton(onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), modifier = Modifier.height(36.dp)) {
        Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(stringResource(R.string.enter_income), style = MaterialTheme.typography.labelLarge)
    }
}

/** Income operations of a line: date, amount and description; tap to edit the operation. */
@Composable
private fun IncomeEntries(entries: List<TransactionDetails>, month: YearMonth, onOpen: (Long) -> Unit) {
    if (entries.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(start = 22.dp, top = 4.dp)) {
        entries.sortedBy { it.transaction.date }.forEach { d ->
            val t = d.transaction
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onOpen(t.id) }
                    .padding(vertical = 4.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t.date.shortLabel(withYear = false), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (t.date.yearMonth != month) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Outlined.HourglassBottom, stringResource(R.string.early_salary), Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (t.note.isNotBlank()) {
                        Text(
                            t.note, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text("+" + formatMoney(t.amountCents), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Positive)
                Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Entry of an income for budget month [month]: amount, date (this month, or the previous one for a salary
 * received early) and description. Saved as a posted income operation.
 */
@Composable
internal fun IncomeDialog(
    target: IncomeTarget,
    month: YearMonth,
    onDismiss: () -> Unit,
    onSave: (amountCents: Long, date: LocalDate, note: String) -> Unit,
) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(defaultDateFor(month).takeIf { it.yearMonth == month || it.yearMonth == month.minusMonths(1) } ?: month.atDay(1)) }
    var picking by remember { mutableStateOf(false) }
    val cents = parseMoneyToCents(amount)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.income_of, target.name)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.income_for_month, month.label()), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = amount,
                    onValueChange = { v -> amount = v.filter { it.isDigit() || it == ',' || it == '.' } },
                    label = { Text(stringResource(R.string.amount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.received_on, date.shortLabel()))
                }
                if (date.yearMonth != month) {
                    Box(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.secondaryContainer).padding(8.dp),
                    ) {
                        Text(
                            stringResource(R.string.early_salary_counted_in, month.label()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.description_optional)) },
                    minLines = 1,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = (cents ?: 0) > 0, onClick = { onSave(cents!!, date, note) }) { Text(stringResource(R.string.add_to_transactions)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    if (picking) {
        // The budget month is this month: the date is in it, or in the previous month (salary received early).
        PickDateDialog(date, onDismiss = { picking = false }, onPick = { date = it }) { d ->
            d.yearMonth == month || d.yearMonth == month.minusMonths(1)
        }
    }
}
