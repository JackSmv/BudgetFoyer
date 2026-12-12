package com.foyer.budget.ui.history

import com.foyer.budget.R
import androidx.compose.ui.res.stringResource
import com.foyer.budget.ui.components.chartLinkTarget
import com.foyer.budget.ui.components.LinkedChartArea
import com.foyer.budget.data.SavingsOverview
import com.foyer.budget.ui.components.SavingsColor
import com.foyer.budget.ui.components.SavingsMonthCard
import com.foyer.budget.ui.components.CategoryIconDot
import com.foyer.budget.ui.components.subColor
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.foyer.budget.data.TransactionType
import com.foyer.budget.ui.components.BarChart
import com.foyer.budget.ui.components.ChartSeries
import com.foyer.budget.ui.components.LegendItem
import com.foyer.budget.ui.theme.DustyBlue
import com.foyer.budget.ui.theme.DustyBlueDeep
import com.foyer.budget.ui.theme.Mustard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.foyer.budget.data.CategoryKind
import com.foyer.budget.data.CategoryLine
import com.foyer.budget.data.MonthSummary
import com.foyer.budget.ui.components.AmountLine
import com.foyer.budget.ui.components.BudgetOverviewCard
import com.foyer.budget.ui.components.ColorDot
import com.foyer.budget.ui.components.EmptyState
import com.foyer.budget.ui.components.HeroSummaryCard
import com.foyer.budget.ui.components.PreConsumedColor
import com.foyer.budget.ui.components.SectionCard
import com.foyer.budget.ui.components.TransactionRow
import com.foyer.budget.ui.components.balanceColor
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.components.label
import com.foyer.budget.ui.components.toColor
import com.foyer.budget.ui.theme.Negative

/**
 * Full content of a month (income − expenses − balance, budgets, detail per category, transactions),
 * shown in the Overview in "By month" mode.
 */
fun LazyListScope.monthDetailItems(s: MonthSummary, onEdit: (Long) -> Unit, savings: SavingsOverview) {
    item(key = "hero") { HeroSummaryCard(s) }
    item(key = "daily") { DailyFlowCard(s) }
    item(key = "bilan") { BalanceSheetCard(s) }
    item(key = "budget") { BudgetOverviewCard(s) }
    item(key = "income") {
        val lines = s.incomeLines.filter { it.totalCents > 0 }
        SectionCard(title = stringResource(R.string.title_with_amount, stringResource(R.string.income), formatMoney(s.incomeCents))) {
            if (lines.isEmpty()) EmptyState(stringResource(R.string.no_income))
            lines.forEach { CategoryDetail(it, showBudget = false) }
        }
    }
    item(key = "savings") { SavingsMonthCard(savings, s.month) }
    CategoryKind.expenseKinds.forEach { kind ->
        val lines = s.expenseLines.filter { it.kind == kind && (it.totalCents > 0 || it.budgetCents != null) }
        item(key = kind.name) {
            SectionCard(title = stringResource(R.string.title_with_amount, kind.label, formatMoney(lines.sumOf { it.totalCents }))) {
                if (lines.isEmpty()) EmptyState(stringResource(R.string.nothing_this_month))
                lines.forEach { CategoryDetail(it, showBudget = true) }
            }
        }
    }
    item(key = "ops") {
        SectionCard(title = stringResource(R.string.transactions_n, s.transactions.size)) {
            if (s.transactions.isEmpty()) EmptyState(stringResource(R.string.no_transaction))
        }
    }
    items(s.transactions, key = { it.transaction.id }) { TransactionRow(it) { onEdit(it.transaction.id) } }
}

/**
 * Day-by-day flow of the month: income and expenses of each day, and cumulative balance.
 * "Avant" groups what was paid or received before the 1st (already consumed, early salary).
 */
@Composable
private fun DailyFlowCard(s: MonthSummary) {
    val first = s.month.atDay(1)
    val days = s.month.lengthOfMonth()
    // Expenses deducted from savings do not affect the month balance.
    val txs = s.transactions.filter { !it.fromSavingsBudget }.map { it.transaction }
    val hasBefore = txs.any { it.date < first }
    val before = stringResource(R.string.before_short)
    val labels = buildList {
        if (hasBefore) add(before)
        for (d in 1..days) add(d.toString())
    }
    fun index(date: java.time.LocalDate): Int = when {
        date < first -> 0
        else -> (minOf(date.dayOfMonth, days) - 1) + if (hasBefore) 1 else 0
    }
    val income = LongArray(labels.size)
    val expense = LongArray(labels.size)
    txs.forEach { t ->
        val i = index(t.date)
        if (t.type == TransactionType.INCOME) income[i] += t.amountCents else expense[i] += t.amountCents
    }
    // Budgeted savings: allocated from the 1st of the month.
    expense[index(first)] += s.savingsAllocatedCents
    var running = 0L
    val cumulative = labels.indices.map { running += income[it] - expense[it]; running }
    var selected by rememberSaveable(s.month) { mutableStateOf<Int?>(null) }

    SectionCard(title = stringResource(R.string.daily_flow)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendItem(DustyBlue, stringResource(R.string.income))
            LegendItem(Mustard, stringResource(R.string.expenses))
            LegendItem(DustyBlueDeep, stringResource(R.string.cumulative_balance))
        }
        Spacer(Modifier.height(12.dp))
        if (txs.isEmpty() && s.savingsAllocatedCents == 0L) {
            EmptyState(stringResource(R.string.no_transaction_month))
        } else {
            LinkedChartArea { link ->
            BarChart(
                labels = labels,
                series = listOf(ChartSeries(DustyBlue, income.toList()), ChartSeries(Mustard, expense.toList())),
                line = cumulative,
                lineColor = DustyBlueDeep,
                selectedIndex = selected,
                onSelect = { selected = it },
                height = 200.dp,
                // Current month: show up to today; past month: up to the end of the month.
                scrollToIndex = java.time.LocalDate.now().takeIf { java.time.YearMonth.from(it) == s.month }?.let(::index),
                link = link,
            )
            selected?.let { i ->
                Spacer(Modifier.height(10.dp))
                Text(
                    if (hasBefore && i == 0) stringResource(R.string.before_the_1st) else stringResource(R.string.day_of_month, labels[i], s.month.label()),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.chartLinkTarget(link, i),
                )
                AmountLine(stringResource(R.string.income), income[i])
                AmountLine(stringResource(R.string.expenses), expense[i])
                AmountLine(stringResource(R.string.cumulative_balance), cumulative[i], balanceColor(cumulative[i]), bold = true)
            }
            }
        }
    }
}

@Composable
private fun BalanceSheetCard(s: MonthSummary) {
    SectionCard(title = stringResource(R.string.balance_sheet_title)) {
        AmountLine(stringResource(R.string.income), s.incomeCents)
        if (s.preConsumedCents > 0) {
            AmountLine(stringResource(R.string.minus_already_consumed), -s.preConsumedCents, PreConsumedColor)
            AmountLine(stringResource(R.string.equals_net_available), s.netAvailableCents, bold = true)
        }
        AmountLine(stringResource(if (s.preConsumedCents > 0) R.string.minus_month_expenses else R.string.minus_expenses), -s.monthExpenseCents)
        if (s.savingsAllocatedCents > 0) {
            AmountLine(stringResource(R.string.of_which_savings_allocated), -s.savingsAllocatedCents, SavingsColor)
        }
        HorizontalDivider(Modifier.padding(vertical = 6.dp))
        AmountLine(stringResource(R.string.balance), s.balanceCents, balanceColor(s.balanceCents), bold = true)
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(if (s.preConsumedCents > 0) R.string.expense_split_incl_consumed else R.string.expense_split),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AmountLine(stringResource(R.string.fixed_expenses), s.fixedCents)
        AmountLine(stringResource(R.string.variable_expenses), s.variableCents)
    }
}

@Composable
private fun CategoryDetail(line: CategoryLine, showBudget: Boolean) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIconDot(line.icon, line.colorArgb.toColor(), 18.dp)
            Spacer(Modifier.width(8.dp))
            Text(line.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(formatMoney(line.totalCents), fontWeight = FontWeight.SemiBold)
        }
        if (showBudget && line.budgetCents != null) {
            Text(
                stringResource(R.string.budget_amount, formatMoney(line.budgetCents)),
                style = MaterialTheme.typography.labelSmall,
                color = if (line.budgetedSpentCents > line.budgetCents) Negative else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp),
            )
        }
        line.subs.filter { it.spentCents > 0 || (showBudget && it.budgetCents != null) }.forEach { sub ->
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                CategoryIconDot(line.icon, line.subColor(sub), 14.dp)
                Spacer(Modifier.width(6.dp))
                Text(sub.name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                val over = sub.budgetCents != null && sub.spentCents > sub.budgetCents
                Text(
                    if (showBudget && sub.budgetCents != null) "${formatMoney(sub.spentCents)} / ${formatMoney(sub.budgetCents)}"
                    else formatMoney(sub.spentCents),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (over) Negative else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}
