package com.foyer.budget.ui.analytics

import com.foyer.budget.ui.components.percent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.width
import com.foyer.budget.ui.components.chartLinkTarget
import com.foyer.budget.ui.components.LinkedChartArea
import com.foyer.budget.ui.components.FundChart
import com.foyer.budget.ui.components.SavingsColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.foyer.budget.data.CategoryKind
import com.foyer.budget.data.TransactionType
import com.foyer.budget.ui.AppViewModelProvider
import com.foyer.budget.ui.components.BarChart
import com.foyer.budget.ui.components.ChartSeries
import com.foyer.budget.ui.components.DonutChart
import com.foyer.budget.ui.components.EmptyState
import com.foyer.budget.ui.components.LegendItem
import com.foyer.budget.ui.components.PercentBarRow
import com.foyer.budget.ui.components.ScreenHeader
import com.foyer.budget.ui.components.SectionCard
import com.foyer.budget.ui.components.SelectorField
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.components.label
import com.foyer.budget.ui.components.shortLabel
import com.foyer.budget.ui.components.toColor
import com.foyer.budget.ui.theme.DustyBlue
import com.foyer.budget.ui.theme.DustyBlueDeep
import com.foyer.budget.ui.theme.Mustard

@Composable
fun AnalyticsScreen(viewModel: AnalyticsViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sel = state.selection
    val savingsMode = sel.mode == AnalyticsMode.SAVINGS
    val barColor = when (sel.mode) {
        AnalyticsMode.EXPENSE -> Mustard
        AnalyticsMode.INCOME -> DustyBlue
        AnalyticsMode.SAVINGS -> SavingsColor
    }
    var selectedIndex by remember(state.months.size, sel) { mutableStateOf<Int?>(null) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Analyses", "Évolution des dépenses, revenus et épargnes")
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    AnalyticsMode.entries.forEachIndexed { i, m ->
                        val label = m.label
                        SegmentedButton(
                            selected = sel.mode == m,
                            onClick = { viewModel.setMode(m) },
                            shape = SegmentedButtonDefaults.itemShape(i, AnalyticsMode.entries.size),
                            colors = SegmentedButtonDefaults.colors(activeContainerColor = MaterialTheme.colorScheme.secondary, activeContentColor = DustyBlueDeep),
                        ) { Text(label) }
                    }
                }
            }
            item {
                val categories = state.categories
                val catOptions = listOf<Pair<Long?, String>>(null to "Toutes") + categories.map {
                    it.id to (if (it.kind == CategoryKind.INCOME) it.name else "${it.name} · ${if (it.kind == CategoryKind.FIXED) "fixe" else "variable"}")
                }
                val subOptions = listOf<Pair<Long?, String>>(null to "Toutes") +
                    (sel.categoryId?.let(state.catalog::subsOf).orEmpty().map { it.id to it.name })
                if (savingsMode) {
                    if (state.savings.isEnabled) {
                        SelectorField(
                            "Épargne", sel.fundId, state.savings.lines.map { it.id to it.sub.name }, viewModel::setFund,
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
                    return@item
                }
                Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectorField("Catégorie", sel.categoryId, catOptions, viewModel::setCategory, Modifier.weight(1f))
                    if (sel.categoryId != null) {
                        SelectorField("Sous-catégorie", sel.subCategoryId, subOptions, viewModel::setSub, Modifier.weight(1f))
                    }
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Period.entries.forEach { p ->
                        FilterChip(
                            selected = sel.period == p,
                            onClick = { viewModel.setPeriod(p) },
                            label = { Text(p.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
            }
            item {
                SectionCard(title = state.title) {
                    if (savingsMode) {
                        val fund = state.fund
                        if (fund == null) {
                            Text(
                                "Aucun intitulé n'est marqué comme épargne. Cochez « C'est une épargne » dans Réglages › sous-catégorie.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            return@SectionCard
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Stat("Solde actuel", formatMoney(state.savings.balance(fund.id)))
                            Stat("Alloué (période)", formatMoney(state.fundAllocatedCents))
                            Stat("Dépensé (période)", formatMoney(state.fundSpentCents))
                        }
                        Spacer(Modifier.height(14.dp))
                        FundChart(state.savings, fund, state.months)
                        Text(
                            "Allocations : opérations sur l'intitulé « ${fund.sub.name} » (déduites du solde du mois). " +
                                "Dépenses : opérations saisies sur cette épargne les mois où elle est budgétée (déduites de l'épargne).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        return@SectionCard
                    }
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Stat("Total", formatMoney(state.totalCents))
                        Stat("Moyenne / mois", formatMoney(state.averageCents))
                        state.maxIndex?.takeIf { state.values[it] > 0 }?.let { Stat("Mois max", state.months[it].shortLabel()) }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        LegendItem(barColor, sel.mode.label)
                        LegendItem(DustyBlueDeep, "Moyenne", dashed = true)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinkedChartArea { link ->
                        BarChart(
                            labels = state.months.map { it.shortLabel() },
                            series = listOf(ChartSeries(barColor, state.values)),
                            average = state.averageCents.takeIf { it > 0 },
                            averageColor = DustyBlueDeep,
                            selectedIndex = selectedIndex,
                            onSelect = { selectedIndex = it },
                            link = link,
                        )
                        selectedIndex?.let { i ->
                            Text(
                                "${state.months[i].label()} : ${formatMoney(state.values[i])}",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(top = 10.dp).chartLinkTarget(link, i),
                            )
                        }
                    }
                }
            }
            if (sel.subCategoryId == null && (!savingsMode || state.fund != null)) {
                item {
                    SectionCard(
                        title = when {
                            savingsMode -> "Dépenses de cette épargne"
                            sel.categoryId == null -> "Répartition par catégorie"
                            else -> "Répartition par sous-catégorie"
                        },
                    ) {
                        if (state.breakdown.isEmpty()) {
                            EmptyState(if (savingsMode) "Aucune dépense sur cette épargne sur la période." else "Aucune donnée sur la période.")
                            return@SectionCard
                        }
                        var slice by remember(state.breakdown) { mutableStateOf<Int?>(null) }
                        LinkedChartArea { link ->
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                DonutChart(
                                    state.breakdown.map { it.colorArgb.toColor() to it.totalCents }, Modifier.size(150.dp),
                                    selectedIndex = slice, onSelect = { slice = it }, link = link,
                                )
                                val picked = slice?.let(state.breakdown::getOrNull)
                                Column(Modifier.width(90.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        picked?.name ?: "Sur la période", style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        picked?.let { "${percent(it.totalCents, state.breakdownTotal)} %" } ?: formatMoney(state.breakdownTotal),
                                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                if (savingsMode) "Touchez l'anneau pour repérer une dépense."
                                else "Touchez l'anneau pour repérer une ligne, une ligne pour voir son évolution.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            state.breakdown.forEachIndexed { i, b ->
                                val drillable = !savingsMode && (if (sel.categoryId == null) b.categoryId != null else b.subCategoryId != null)
                                PercentBarRow(
                                    label = b.name,
                                    color = b.colorArgb.toColor(),
                                    value = b.totalCents,
                                    total = state.breakdownTotal,
                                    onClick = if (drillable) ({ viewModel.drill(b) }) else null,
                                    highlighted = slice == i,
                                    modifier = Modifier.chartLinkTarget(link, i),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}
