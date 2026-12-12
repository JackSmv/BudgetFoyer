package com.foyer.budget.ui.components

import com.foyer.budget.data.SavingsOverview
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.foyer.budget.data.MonthSummary
import com.foyer.budget.ui.theme.DustyBlue
import com.foyer.budget.ui.theme.DustyBlueDeep
import com.foyer.budget.ui.theme.Mustard
import com.foyer.budget.ui.theme.Negative
import com.foyer.budget.ui.theme.Positive

/** Grande carte dégradée bleu avec le solde, les revenus, les dépenses et le « déjà consommé ». */
@Composable
fun HeroSummaryCard(s: MonthSummary, modifier: Modifier = Modifier, savings: SavingsOverview? = null) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(DustyBlueDeep, DustyBlue, Color(0xFF7D9BB5))))
            .padding(22.dp),
    ) {
        Column {
            Text("Solde du mois", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelLarge)
            Text(
                formatMoney(s.balanceCents),
                color = if (s.balanceCents >= 0) Color.White else Color(0xFFFFC9BC),
                style = MaterialTheme.typography.headlineLarge,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeroStat("Revenus", s.incomeCents, Icons.Outlined.ArrowDownward, Modifier.weight(1f))
                HeroStat("Dépenses", s.expenseCents, Icons.Outlined.ArrowUpward, Modifier.weight(1f))
            }
            if (s.preConsumedCents > 0) {
                Spacer(Modifier.height(12.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DustyBlueDeep.copy(alpha = 0.45f))
                        .border(1.dp, Mustard.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.HourglassBottom, null, tint = Mustard, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Déjà consommé avant le mois", color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text("−" + formatMoney(s.preConsumedCents), color = Mustard, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row {
                        Text("Revenus nets disponibles", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(formatMoney(s.netAvailableCents), color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (savings != null && savings.isEnabled) {
                Spacer(Modifier.height(12.dp))
                HeroSavingsBlock(savings, s.month)
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, cents: Long, icon: ImageVector, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.14f)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(Mustard), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = DustyBlueDeep, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
            Text(formatMoney(cents), color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** Avancement des budgets et reste à affecter. */
@Composable
fun BudgetOverviewCard(s: MonthSummary, onOpen: (() -> Unit)? = null) {
    SectionCard(
        title = "Budgets du mois",
        action = onOpen?.let { { TextButton(onClick = it) { Text("Gérer") } } },
    ) {
        if (s.totalBudgetCents == 0L) {
            Text(
                "Aucun budget défini pour ce mois. Fixez un plafond par intitulé, ou reprenez ceux du mois précédent en un clic.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }
        val ratio = s.budgetedSpentCents.toFloat() / s.totalBudgetCents
        Row(verticalAlignment = Alignment.Bottom) {
            Text(formatMoney(s.budgetedSpentCents), style = MaterialTheme.typography.titleLarge)
            Text(
                "  / " + formatMoney(s.totalBudgetCents),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            Text("${percent(s.budgetedSpentCents, s.totalBudgetCents)} %", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        ProgressTrack(ratio, if (ratio > 1f) Negative else if (ratio > 0.85f) Mustard else DustyBlue, height = 10.dp)
        Spacer(Modifier.height(12.dp))
        AmountLine("Revenus nets disponibles", s.netAvailableCents)
        AmountLine("Total budgété", s.totalBudgetCents)
        AmountLine(
            if (s.leftToBudgetCents >= 0) "Reste à affecter" else "Budgets au-delà des revenus",
            s.leftToBudgetCents,
            color = if (s.leftToBudgetCents >= 0) Positive else Negative,
            bold = true,
        )
    }
}
