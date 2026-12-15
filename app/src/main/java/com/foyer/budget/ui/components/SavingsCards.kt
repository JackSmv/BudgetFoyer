package com.foyer.budget.ui.components

import com.foyer.budget.i18n.L10n
import com.foyer.budget.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.foyer.budget.data.SavingsLine
import com.foyer.budget.data.SavingsOverview
import com.foyer.budget.ui.theme.Negative
import java.time.YearMonth

/** Savings color (deep sage green, distinct from income and expenses). */
val SavingsColor = Color(0xFF3F8F6B)
private val SavingsLight = Color(0xFFBFE8D2)

@Composable
fun SavingsTag() = Tag(stringResource(R.string.savings), SavingsColor.copy(alpha = 0.14f), SavingsColor)

private fun SavingsLine.color() = subCategoryColor(category?.colorArgb, index)

/** Color of a fund's spending. */
val SavingsSpentColor = Color(0xFFD9822B)

/**
 * "Soldes des épargnes" block of the top card (Home): only each fund's balance
 * at the end of the displayed month. Funds are not added together.
 */
@Composable
fun HeroSavingsBlock(savings: SavingsOverview, month: YearMonth, hidden: Boolean = LocalAmountsHidden.current) {
    if (!savings.isEnabled) return
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .border(1.dp, SavingsLight.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Savings, null, tint = SavingsLight, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.savings_balances), color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
        savings.lines.forEach { l ->
            val balance = savings.balance(l.id, month)
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIconDot(l.category?.icon, SavingsLight, 14.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    l.sub.name, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Text(
                    maskedMoney(balance, hidden),
                    color = if (balance < 0) Color(0xFFFFC9BC) else SavingsLight,
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** Header of a savings fund: icon, name, category, and its balance. */
@Composable
private fun FundHeader(l: SavingsLine, balance: Long, balanceLabel: String) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        CategoryIconBadge(l.category?.icon, l.color(), 32.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(l.sub.name, style = MaterialTheme.typography.titleSmall)
            l.category?.let { Text(it.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(formatMoney(balance), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (balance < 0) Negative else SavingsColor)
            Text(balanceLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FundFlows(allocated: Long, spent: Long, allocatedLabel: String, spentLabel: String) {
    Row(Modifier.fillMaxWidth().padding(start = 42.dp, top = 2.dp, bottom = 4.dp)) {
        Column(Modifier.weight(1f)) {
            Text(allocatedLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("+" + formatMoney(allocated), style = MaterialTheme.typography.bodyMedium, color = SavingsColor, fontWeight = FontWeight.Medium)
        }
        Column(Modifier.weight(1f)) {
            Text(spentLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("−" + formatMoney(spent), style = MaterialTheme.typography.bodyMedium, color = SavingsSpentColor, fontWeight = FontWeight.Medium)
        }
    }
}

private val NO_SAVINGS_HINT get() = L10n.string(R.string.no_savings_hint)

private val SAVINGS_RULE get() = L10n.string(R.string.savings_rule)

/** Month-by-month evolution of a fund: allocated, spent and balance line. */
@Composable
fun FundChart(savings: SavingsOverview, l: SavingsLine, months: List<YearMonth> = savings.monthsOf(l.id)) {
    if (months.isEmpty()) {
        Text(stringResource(R.string.no_transaction_for_savings), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    var selected by remember(l.id, months.size) { mutableStateOf<Int?>(null) }
    val balances = months.map { savings.balance(l.id, it) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LegendItem(SavingsColor, stringResource(R.string.allocated))
        LegendItem(SavingsSpentColor, stringResource(R.string.spent))
        LegendItem(MaterialTheme.colorScheme.primary, stringResource(R.string.balance))
    }
    Spacer(Modifier.height(8.dp))
    LinkedChartArea { link ->
    BarChart(
        labels = months.map { it.shortLabel() },
        series = listOf(
            ChartSeries(SavingsColor, months.map { savings.allocatedIn(l.id, it) }),
            ChartSeries(SavingsSpentColor, months.map { savings.spentIn(l.id, it) }),
        ),
        line = balances,
        lineColor = MaterialTheme.colorScheme.primary,
        selectedIndex = selected,
        onSelect = { selected = it },
        height = 180.dp,
        link = link,
    )
    selected?.let { i ->
        Text(
            stringResource(
                R.string.savings_month_detail, months[i].label(), formatMoney(savings.allocatedIn(l.id, months[i])),
                formatMoney(savings.spentIn(l.id, months[i])), formatMoney(balances[i]),
            ),
            style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp).chartLinkTarget(link, i),
        )
    }
    }
}

/** Overview › All months: each fund with its balance, cumulative allocations and spending. */
@Composable
fun SavingsCumulCard(savings: SavingsOverview) {
    SectionCard(title = stringResource(R.string.savings_cumulative), info = SAVINGS_RULE) {
        if (!savings.isEnabled) {
            Text(NO_SAVINGS_HINT, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@SectionCard
        }
        var chartFund by remember { mutableStateOf<Long?>(null) }
        savings.lines.forEachIndexed { i, l ->
            if (i > 0) HorizontalDivider(Modifier.padding(top = 6.dp))
            FundHeader(l, savings.balance(l.id), stringResource(R.string.balance_lower))
            FundFlows(savings.totalAllocated(l.id), savings.totalSpent(l.id), stringResource(R.string.total_allocated), stringResource(R.string.total_spent))
            val open = chartFund == l.id
            androidx.compose.material3.TextButton(
                onClick = { chartFund = if (open) null else l.id },
                modifier = Modifier.padding(start = 30.dp),
            ) { Text(stringResource(if (open) R.string.hide_evolution else R.string.show_evolution)) }
            if (open) FundChart(savings, l)
        }
    }
}

/** Overview › By month: for each fund, allocated and spent this month, and balance at month end. */
@Composable
fun SavingsMonthCard(savings: SavingsOverview, month: YearMonth) {
    SectionCard(title = stringResource(R.string.savings_plural), info = SAVINGS_RULE) {
        if (!savings.isEnabled) {
            Text(NO_SAVINGS_HINT, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@SectionCard
        }
        savings.lines.forEachIndexed { i, l ->
            if (i > 0) HorizontalDivider(Modifier.padding(top = 6.dp))
            FundHeader(l, savings.balance(l.id, month), stringResource(R.string.balance_end_of, month.shortLabel()))
            FundFlows(savings.allocatedIn(l.id, month), savings.spentIn(l.id, month), stringResource(R.string.allocated_this_month), stringResource(R.string.spent_this_month))
        }
    }
}
