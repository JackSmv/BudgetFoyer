package com.foyer.budget.ui.history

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
 * Contenu complet d'un mois (revenus − dépenses − solde, budgets, détail par catégorie, opérations),
 * affiché dans la Vue globale en mode « Par mois ».
 */
fun LazyListScope.monthDetailItems(s: MonthSummary, onEdit: (Long) -> Unit, savings: SavingsOverview) {
    item(key = "hero") { HeroSummaryCard(s) }
    item(key = "daily") { DailyFlowCard(s) }
    item(key = "bilan") { BalanceSheetCard(s) }
    item(key = "budget") { BudgetOverviewCard(s) }
    item(key = "income") {
        val lines = s.incomeLines.filter { it.totalCents > 0 }
        SectionCard(title = "Revenus · ${formatMoney(s.incomeCents)}") {
            if (lines.isEmpty()) EmptyState("Aucun revenu.")
            lines.forEach { CategoryDetail(it, showBudget = false) }
        }
    }
    item(key = "savings") { SavingsMonthCard(savings, s.month) }
    CategoryKind.expenseKinds.forEach { kind ->
        val lines = s.expenseLines.filter { it.kind == kind && (it.totalCents > 0 || it.budgetCents != null) }
        item(key = kind.name) {
            SectionCard(title = "${kind.label} · ${formatMoney(lines.sumOf { it.totalCents })}") {
                if (lines.isEmpty()) EmptyState("Rien ce mois-ci.")
                lines.forEach { CategoryDetail(it, showBudget = true) }
            }
        }
    }
    item(key = "ops") {
        SectionCard(title = "Opérations (${s.transactions.size})") {
            if (s.transactions.isEmpty()) EmptyState("Aucune opération.")
        }
    }
    items(s.transactions, key = { it.transaction.id }) { TransactionRow(it) { onEdit(it.transaction.id) } }
}

/**
 * Flux du mois jour par jour : revenus et dépenses de chaque jour, et solde cumulé.
 * « Avant » regroupe ce qui a été payé ou reçu avant le 1er (déjà consommé, salaire anticipé).
 */
@Composable
private fun DailyFlowCard(s: MonthSummary) {
    val first = s.month.atDay(1)
    val days = s.month.lengthOfMonth()
    // Les dépenses déduites d'une épargne ne touchent pas le solde du mois.
    val txs = s.transactions.filter { !it.fromSavingsBudget }.map { it.transaction }
    val hasBefore = txs.any { it.date < first }
    val labels = buildList {
        if (hasBefore) add("Avant")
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
    // Épargnes budgétées : allouées dès le 1er du mois.
    expense[index(first)] += s.savingsAllocatedCents
    var running = 0L
    val cumulative = labels.indices.map { running += income[it] - expense[it]; running }
    var selected by rememberSaveable(s.month) { mutableStateOf<Int?>(null) }

    SectionCard(title = "Flux du mois, jour par jour") {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendItem(DustyBlue, "Revenus")
            LegendItem(Mustard, "Dépenses")
            LegendItem(DustyBlueDeep, "Solde cumulé")
        }
        Spacer(Modifier.height(12.dp))
        if (txs.isEmpty() && s.savingsAllocatedCents == 0L) {
            EmptyState("Aucune opération ce mois-ci.")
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
                // Mois en cours : afficher jusqu'à aujourd'hui ; mois passé : la fin du mois.
                scrollToIndex = java.time.LocalDate.now().takeIf { java.time.YearMonth.from(it) == s.month }?.let(::index),
                link = link,
            )
            selected?.let { i ->
                Spacer(Modifier.height(10.dp))
                Text(
                    if (labels[i] == "Avant") "Avant le 1er" else "${labels[i]} ${s.month.label()}",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.chartLinkTarget(link, i),
                )
                AmountLine("Revenus", income[i])
                AmountLine("Dépenses", expense[i])
                AmountLine("Solde cumulé", cumulative[i], balanceColor(cumulative[i]), bold = true)
            }
            }
        }
    }
}

@Composable
private fun BalanceSheetCard(s: MonthSummary) {
    SectionCard(title = "Bilan : revenus − dépenses") {
        AmountLine("Revenus", s.incomeCents)
        if (s.preConsumedCents > 0) {
            AmountLine("− Déjà consommé (avant le mois)", -s.preConsumedCents, PreConsumedColor)
            AmountLine("= Revenus nets disponibles", s.netAvailableCents, bold = true)
        }
        AmountLine(if (s.preConsumedCents > 0) "− Dépenses du mois" else "− Dépenses", -s.monthExpenseCents)
        if (s.savingsAllocatedCents > 0) {
            AmountLine("    dont épargnes allouées (budgets)", -s.savingsAllocatedCents, SavingsColor)
        }
        HorizontalDivider(Modifier.padding(vertical = 6.dp))
        AmountLine("Solde", s.balanceCents, balanceColor(s.balanceCents), bold = true)
        Spacer(Modifier.height(10.dp))
        Text(
            "Répartition des dépenses" + if (s.preConsumedCents > 0) " (déjà consommé inclus)" else "",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AmountLine("Charges fixes", s.fixedCents)
        AmountLine("Charges variables", s.variableCents)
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
                "Budget ${formatMoney(line.budgetCents)}",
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
