package com.foyer.budget.ui.history

import androidx.annotation.StringRes
import com.foyer.budget.R
import androidx.compose.ui.res.stringResource
import com.foyer.budget.ui.components.chartLinkTarget
import com.foyer.budget.ui.components.LinkedChartArea
import com.foyer.budget.ui.components.SavingsCumulCard
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.foyer.budget.ui.AppViewModelProvider
import com.foyer.budget.ui.components.AmountLine
import com.foyer.budget.ui.components.BarChart
import com.foyer.budget.ui.components.ChartSeries
import com.foyer.budget.ui.components.EmptyState
import com.foyer.budget.ui.components.LegendItem
import com.foyer.budget.ui.components.MonthSelector
import com.foyer.budget.ui.components.PreConsumedColor
import com.foyer.budget.ui.components.ScreenHeader
import com.foyer.budget.ui.components.SectionCard
import com.foyer.budget.ui.components.balanceColor
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.components.label
import com.foyer.budget.ui.components.shortLabel
import com.foyer.budget.ui.theme.DustyBlue
import com.foyer.budget.ui.theme.DustyBlueDeep
import com.foyer.budget.ui.theme.Mustard
import java.time.YearMonth

private enum class HistoryMode(@StringRes val labelRes: Int) { ALL(R.string.all_months), MONTH(R.string.by_month) }

@Composable
fun HistoryScreen(
    onEdit: (Long) -> Unit,
    viewModel: HistoryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val months by viewModel.months.collectAsStateWithLifecycle()
    val month by viewModel.month.collectAsStateWithLifecycle()
    val summary by viewModel.monthSummary.collectAsStateWithLifecycle()
    val savings by viewModel.savings.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableStateOf(HistoryMode.ALL) }
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    val sel = selected?.let(months::getOrNull) ?: months.lastOrNull()
    val selIndex = sel?.let(months::indexOf)
    val openMonth: (YearMonth) -> Unit = { viewModel.selectMonth(it); mode = HistoryMode.MONTH }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            stringResource(R.string.nav_overview),
            if (mode == HistoryMode.ALL) stringResource(R.string.flow_all_months) else stringResource(R.string.full_summary_of, month.label()),
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            HistoryMode.entries.forEachIndexed { i, m ->
                SegmentedButton(
                    selected = mode == m,
                    onClick = { mode = m },
                    shape = SegmentedButtonDefaults.itemShape(i, HistoryMode.entries.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.secondary,
                        activeContentColor = DustyBlueDeep,
                    ),
                ) { Text(stringResource(m.labelRes)) }
            }
        }
        if (mode == HistoryMode.MONTH) {
            MonthSelector(month, viewModel::selectMonth)
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                monthDetailItems(summary, onEdit, savings)
            }
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (months.isEmpty()) {
                item { EmptyState(stringResource(R.string.no_transaction_recorded)) }
                return@LazyColumn
            }
            item {
                SectionCard(title = stringResource(R.string.monthly_flows)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        LegendItem(DustyBlue, stringResource(R.string.income))
                        LegendItem(Mustard, stringResource(R.string.expenses))
                        LegendItem(DustyBlueDeep, stringResource(R.string.balance))
                    }
                    Spacer(Modifier.height(12.dp))
                    LinkedChartArea { link ->
                    BarChart(
                        labels = months.map { it.month.shortLabel() },
                        series = listOf(
                            ChartSeries(DustyBlue, months.map { it.incomeCents }),
                            ChartSeries(Mustard, months.map { it.expenseCents }),
                        ),
                        line = months.map { it.balanceCents },
                        lineColor = DustyBlueDeep,
                        selectedIndex = selIndex,
                        onSelect = { selected = it },
                        height = 220.dp,
                        link = link,
                    )
                    if (sel != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(sel.month.label(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.chartLinkTarget(link, selIndex ?: -1))
                        AmountLine(stringResource(R.string.income), sel.incomeCents)
                        AmountLine(stringResource(R.string.expenses), sel.expenseCents)
                        if (sel.preConsumedCents > 0) AmountLine(stringResource(R.string.of_which_already_consumed), sel.preConsumedCents, PreConsumedColor)
                        AmountLine(stringResource(R.string.balance), sel.balanceCents, balanceColor(sel.balanceCents), bold = true)
                        Spacer(Modifier.height(8.dp))
                        FilledTonalButton(onClick = { openMonth(sel.month) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.see_month_overview))
                        }
                    }
                    }
                }
            }
            item {
                val withData = months.filter { it.incomeCents != 0L || it.expenseCents != 0L }
                val income = months.sumOf { it.incomeCents }
                val expense = months.sumOf { it.expenseCents }
                SectionCard(title = stringResource(R.string.cumulative)) {
                    AmountLine(stringResource(R.string.total_income), income)
                    AmountLine(stringResource(R.string.total_expenses), expense)
                    AmountLine(stringResource(R.string.cumulative_balance), income - expense, balanceColor(income - expense), bold = true)
                    if (withData.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        AmountLine(stringResource(R.string.average_expense_month), expense / withData.size)
                        AmountLine(stringResource(R.string.average_balance_month), (income - expense) / withData.size)
                    }
                }
            }
            item { SavingsCumulCard(savings) }
            item {
                Text(
                    stringResource(R.string.detail_by_month),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 4.dp),
                )
            }
            items(months.reversed(), key = { it.month.toString() }) { row ->
                MonthCard(row) { openMonth(row.month) }
            }
        }
    }
}

@Composable
private fun MonthCard(row: MonthRow, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(row.month.label(), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Small(stringResource(R.string.income), formatMoney(row.incomeCents))
                    Small(stringResource(R.string.expenses), formatMoney(row.expenseCents))
                }
                if (row.preConsumedCents > 0) {
                    Text(
                        stringResource(R.string.of_which_already_consumed_amount, formatMoney(row.preConsumedCents)),
                        style = MaterialTheme.typography.labelSmall,
                        color = PreConsumedColor,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(stringResource(R.string.balance), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatMoney(row.balanceCents), color = balanceColor(row.balanceCents), fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Small(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}
