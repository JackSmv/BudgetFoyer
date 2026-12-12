package com.foyer.budget.ui.components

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

/** Couleur des épargnes (vert sauge soutenu, distinct des revenus et des dépenses). */
val SavingsColor = Color(0xFF3F8F6B)
private val SavingsLight = Color(0xFFBFE8D2)

@Composable
fun SavingsTag() = Tag("Épargne", SavingsColor.copy(alpha = 0.14f), SavingsColor)

private fun SavingsLine.color() = subCategoryColor(category?.colorArgb, index)

/** Couleur des dépenses d'une épargne. */
val SavingsSpentColor = Color(0xFFD9822B)

/**
 * Bloc « Soldes des épargnes » de la carte du haut (Accueil) : uniquement le solde de chaque épargne
 * à la fin du mois affiché. Les épargnes ne sont pas additionnées entre elles.
 */
@Composable
fun HeroSavingsBlock(savings: SavingsOverview, month: YearMonth) {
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
            Text("Soldes des épargnes", color = Color.White, style = MaterialTheme.typography.labelLarge)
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
                    formatMoney(balance),
                    color = if (balance < 0) Color(0xFFFFC9BC) else SavingsLight,
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** En-tête d'une épargne : icône, nom, catégorie, et son solde. */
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

private const val NO_SAVINGS_HINT =
    "Aucun intitulé n'est marqué comme épargne. Cochez « C'est une épargne » dans Réglages › sous-catégorie."

private const val SAVINGS_RULE =
    "Une épargne budgétée est allouée dès le début du mois : son budget est déduit du solde du mois et devient " +
        "le montant alloué à l'épargne. Les dépenses saisies sur cette épargne sont déduites " +
        "de l'épargne seulement. Sans budget, une opération sur l'intitulé d'épargne vaut allocation. " +
        "Chaque épargne a son propre solde."

/** Évolution d'une épargne mois par mois : alloué, dépensé et courbe du solde. */
@Composable
fun FundChart(savings: SavingsOverview, l: SavingsLine, months: List<YearMonth> = savings.monthsOf(l.id)) {
    if (months.isEmpty()) {
        Text("Aucune opération pour cette épargne.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    var selected by remember(l.id, months.size) { mutableStateOf<Int?>(null) }
    val balances = months.map { savings.balance(l.id, it) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LegendItem(SavingsColor, "Alloué")
        LegendItem(SavingsSpentColor, "Dépensé")
        LegendItem(MaterialTheme.colorScheme.primary, "Solde")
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
            "${months[i].label()} : +${formatMoney(savings.allocatedIn(l.id, months[i]))} / " +
                "−${formatMoney(savings.spentIn(l.id, months[i]))} · solde ${formatMoney(balances[i])}",
            style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp).chartLinkTarget(link, i),
        )
    }
    }
}

/** Vue globale › Tous les mois : chaque épargne avec son solde, ses allocations et ses dépenses cumulées. */
@Composable
fun SavingsCumulCard(savings: SavingsOverview) {
    SectionCard(title = "Cumul des épargnes") {
        if (!savings.isEnabled) {
            Text(NO_SAVINGS_HINT, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@SectionCard
        }
        Text(SAVINGS_RULE, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        var chartFund by remember { mutableStateOf<Long?>(null) }
        savings.lines.forEachIndexed { i, l ->
            if (i > 0) HorizontalDivider(Modifier.padding(top = 6.dp))
            FundHeader(l, savings.balance(l.id), "solde")
            FundFlows(savings.totalAllocated(l.id), savings.totalSpent(l.id), "Total alloué", "Total dépensé")
            val open = chartFund == l.id
            androidx.compose.material3.TextButton(
                onClick = { chartFund = if (open) null else l.id },
                modifier = Modifier.padding(start = 30.dp),
            ) { Text(if (open) "Masquer l'évolution" else "Voir l'évolution mois par mois") }
            if (open) FundChart(savings, l)
        }
    }
}

/** Vue globale › Par mois : pour chaque épargne, alloué et dépensé ce mois-ci, et solde à la fin du mois. */
@Composable
fun SavingsMonthCard(savings: SavingsOverview, month: YearMonth) {
    SectionCard(title = "Épargnes") {
        if (!savings.isEnabled) {
            Text(NO_SAVINGS_HINT, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@SectionCard
        }
        savings.lines.forEachIndexed { i, l ->
            if (i > 0) HorizontalDivider(Modifier.padding(top = 6.dp))
            FundHeader(l, savings.balance(l.id, month), "solde à fin ${month.shortLabel()}")
            FundFlows(savings.allocatedIn(l.id, month), savings.spentIn(l.id, month), "Alloué ce mois", "Dépensé ce mois")
        }
        Text(SAVINGS_RULE, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}
