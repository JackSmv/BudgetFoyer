package com.foyer.budget.ui.dashboard

import com.foyer.budget.R
import androidx.compose.ui.res.stringResource
import com.foyer.budget.ui.components.CategoryIconDot
import com.foyer.budget.ui.components.subColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.foyer.budget.ui.components.LocalAmountsHidden
import com.foyer.budget.ui.components.money
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import com.foyer.budget.ui.components.LinkedChartArea
import com.foyer.budget.ui.components.chartLinkTarget
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.foyer.budget.data.MonthSummary
import com.foyer.budget.ui.AppViewModelProvider
import com.foyer.budget.ui.components.BudgetOverviewCard
import com.foyer.budget.ui.components.ColorDot
import com.foyer.budget.ui.components.DonutChart
import com.foyer.budget.ui.components.EmptyState
import com.foyer.budget.ui.components.HeroSummaryCard
import com.foyer.budget.ui.components.MonthSelector
import com.foyer.budget.ui.components.PercentBarRow
import com.foyer.budget.ui.components.ScreenHeader
import com.foyer.budget.ui.components.SectionCard
import com.foyer.budget.ui.components.SplitBar
import com.foyer.budget.ui.components.TransactionRow
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.components.percent
import com.foyer.budget.ui.components.toColor
import com.foyer.budget.ui.theme.Brand
import com.foyer.budget.ui.theme.Accent

@Composable
fun DashboardScreen(
    onSeeAll: () -> Unit,
    onOpenBudgets: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: DashboardViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by viewModel.summary.collectAsStateWithLifecycle()
    val savings by viewModel.savings.collectAsStateWithLifecycle()
    val hideAmounts by viewModel.hideAmounts.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.app_name), stringResource(R.string.dashboard))
        // The eye button of the top card masks every amount of the page, down to the last operations.
        CompositionLocalProvider(LocalAmountsHidden provides hideAmounts) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item { MonthSelector(s.month, viewModel::selectMonth) }
            item { HeroSummaryCard(s, savings = savings, onToggleHidden = viewModel::toggleHideAmounts) }
            item { BudgetOverviewCard(s, onOpenBudgets) }
            item { FixedVariableCard(s) }
            item { CategoryShareCard(s) }
            item { SubCategoryShareCard(s) }
            item {
                SectionCard(title = stringResource(R.string.latest_transactions), action = { TextButton(onClick = onSeeAll) { Text(stringResource(R.string.see_all)) } }) {
                    if (s.transactions.isEmpty()) EmptyState(stringResource(R.string.no_transaction_month_add))
                    Column {
                        s.transactions.take(5).forEach { item ->
                            Box(Modifier.layout { m, c ->
                                // The row overflows into the card's inner padding to keep its own indent.
                                val extra = 18.dp.roundToPx() * 2
                                val p = m.measure(c.copy(maxWidth = c.maxWidth + extra, minWidth = c.minWidth + extra))
                                layout(c.maxWidth, p.height) { p.place(-extra / 2, 0) }
                            }) {
                                TransactionRow(item) { onEdit(item.transaction.id) }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun FixedVariableCard(s: MonthSummary) {
    if (s.expenseCents == 0L) return
    SectionCard(title = stringResource(R.string.fixed_variable_expenses)) {
        SplitBar(listOf(Brand to s.fixedCents, Accent to s.variableCents))
        Spacer(Modifier.height(12.dp))
        Row(Modifier, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            KindStat(stringResource(R.string.fixed_expenses), s.fixedCents, s.expenseCents, Brand)
            KindStat(stringResource(R.string.variable_expenses), s.variableCents, s.expenseCents, Accent)
        }
    }
}

@Composable
private fun KindStat(label: String, value: Long, total: Long, color: androidx.compose.ui.graphics.Color) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ColorDot(color)
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(stringResource(R.string.percent_value, percent(value, total)), style = MaterialTheme.typography.titleLarge)
        Text(money(value), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CategoryShareCard(s: MonthSummary) {
    val lines = s.expenseLines.filter { it.totalCents > 0 }.sortedByDescending { it.totalCents }
    SectionCard(title = stringResource(R.string.expenses_by_category_pct)) {
        if (lines.isEmpty()) {
            EmptyState(stringResource(R.string.no_expense_month))
            return@SectionCard
        }
        var selected by remember(lines) { mutableStateOf<Int?>(null) }
        LinkedChartArea { link ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center) {
                    DonutChart(
                        lines.map { it.colorArgb.toColor() to it.totalCents }, Modifier.size(140.dp),
                        selectedIndex = selected, onSelect = { selected = it }, link = link,
                    )
                    val sel = selected?.let(lines::getOrNull)
                    Column(Modifier.width(80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            sel?.name ?: stringResource(R.string.total), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        // The legend already gives each share: the center shows the amount behind it.
                        val amount = money(sel?.totalCents ?: s.expenseCents)
                        Text(
                            amount,
                            style = if (amount.length > 11) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                        )
                    }
                }
                Spacer(Modifier.width(18.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    lines.forEachIndexed { i, c ->
                        val color = c.colorArgb.toColor()
                        Row(
                            Modifier
                                .chartLinkTarget(link, i)
                                .clip(MaterialTheme.shapes.small)
                                .then(if (selected == i) Modifier.background(color.copy(alpha = 0.16f)) else Modifier)
                                .clickable { selected = if (selected == i) null else i }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CategoryIconDot(c.icon, color, 16.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                c.name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selected == i) FontWeight.Bold else null,
                            )
                            Text(stringResource(R.string.percent_value, percent(c.totalCents, s.expenseCents)), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubCategoryShareCard(s: MonthSummary) {
    val subs = s.allSubLines.filter { it.second.spentCents > 0 }.sortedByDescending { it.second.spentCents }
    if (subs.isEmpty()) return
    var showAll by rememberSaveable { mutableStateOf(false) }
    val visible = if (showAll) subs else subs.take(8)
    SectionCard(
        title = stringResource(R.string.expenses_by_subcategory_pct),
        action = if (subs.size > 8) {
            { TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) stringResource(R.string.collapse) else stringResource(R.string.all_n, subs.size)) } }
        } else null,
    ) {
        visible.forEach { (cat, sub) ->
            PercentBarRow(
                label = sub.name,
                caption = cat.name,
                color = cat.subColor(sub),
                value = sub.spentCents,
                total = s.expenseCents,
            )
        }
    }
}
