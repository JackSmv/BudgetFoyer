package com.foyer.budget.ui.components

import com.foyer.budget.R
import androidx.compose.ui.res.stringResource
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
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.foyer.budget.data.MonthSummary
import com.foyer.budget.ui.theme.Brand
import com.foyer.budget.ui.theme.LocalBrandColors
import com.foyer.budget.ui.theme.Accent
import com.foyer.budget.ui.theme.Negative
import com.foyer.budget.ui.theme.Positive

/** Placeholder shown instead of an amount when the user hides the balances. */
private const val HIDDEN_AMOUNT = "••••••"

/** [cents] formatted, or a placeholder when [hidden]. */
fun maskedMoney(cents: Long, hidden: Boolean, signed: Boolean = false): String =
    if (hidden) HIDDEN_AMOUNT else formatMoney(cents, signed)

/** True while the user hides the amounts of the page (Home eye button): every amount below is masked. */
val LocalAmountsHidden = compositionLocalOf { false }

/** [formatMoney], masked when [LocalAmountsHidden] is set. */
@Composable
fun money(cents: Long, signed: Boolean = false): String = maskedMoney(cents, LocalAmountsHidden.current, signed)

/**
 * Large blue gradient card with the balance, income, expenses and "already consumed".
 * With [onToggleHidden], an eye button hides or shows every amount of the card ([hidden]).
 */
@Composable
fun HeroSummaryCard(
    s: MonthSummary,
    modifier: Modifier = Modifier,
    savings: SavingsOverview? = null,
    hidden: Boolean = LocalAmountsHidden.current,
    onToggleHidden: (() -> Unit)? = null,
) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(LocalBrandColors.current.heroGradient))
            .padding(22.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.month_balance), color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f),
                )
                if (onToggleHidden != null) {
                    IconButton(onClick = onToggleHidden, modifier = Modifier.size(36.dp)) {
                        Icon(
                            if (hidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                            stringResource(if (hidden) R.string.show_amounts else R.string.hide_amounts),
                            tint = Color.White,
                        )
                    }
                }
            }
            Text(
                maskedMoney(s.balanceCents, hidden),
                color = if (s.balanceCents >= 0) Color.White else Color(0xFFFFC9BC),
                style = MaterialTheme.typography.headlineLarge,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeroStat(stringResource(R.string.income), maskedMoney(s.incomeCents, hidden), Icons.Outlined.ArrowDownward, Modifier.weight(1f))
                HeroStat(stringResource(R.string.expenses), maskedMoney(s.expenseCents, hidden), Icons.Outlined.ArrowUpward, Modifier.weight(1f))
            }
            if (s.preConsumedCents > 0) {
                Spacer(Modifier.height(12.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(LocalBrandColors.current.heroShade)
                        .border(1.dp, Accent.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.HourglassBottom, null, tint = Accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.already_consumed_before_month), color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text(if (hidden) HIDDEN_AMOUNT else "−" + formatMoney(s.preConsumedCents), color = Accent, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row {
                        Text(stringResource(R.string.net_available_income), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(maskedMoney(s.netAvailableCents, hidden), color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (savings != null && savings.isEnabled) {
                Spacer(Modifier.height(12.dp))
                HeroSavingsBlock(savings, s.month, hidden)
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, amount: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.14f)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(Accent), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = LocalBrandColors.current.onHeroAccent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
            Text(amount, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** Budget progress and amount left to allocate. */
@Composable
fun BudgetOverviewCard(s: MonthSummary, onOpen: (() -> Unit)? = null) {
    SectionCard(
        title = stringResource(R.string.month_budgets),
        action = onOpen?.let { { TextButton(onClick = it) { Text(stringResource(R.string.manage)) } } },
    ) {
        if (s.totalBudgetCents == 0L) {
            Text(
                stringResource(R.string.no_budget_this_month),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }
        val ratio = s.budgetedSpentCents.toFloat() / s.totalBudgetCents
        Row(verticalAlignment = Alignment.Bottom) {
            Text(money(s.budgetedSpentCents), style = MaterialTheme.typography.titleLarge)
            Text(
                "  / " + money(s.totalBudgetCents),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.percent_value, percent(s.budgetedSpentCents, s.totalBudgetCents)), fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        ProgressTrack(ratio, budgetUsageColor(s.budgetedSpentCents, s.totalBudgetCents), height = 10.dp)
        Spacer(Modifier.height(12.dp))
        AmountLine(stringResource(R.string.net_available_income), s.netAvailableCents)
        AmountLine(stringResource(R.string.total_budgeted), s.totalBudgetCents)
        if (s.preConsumedBudgetCents > 0) {
            // Budgets paid before the month are already deducted from the income above.
            Text(
                stringResource(R.string.total_budgeted_excludes_consumed, money(s.preConsumedBudgetCents)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 3.dp),
            )
        }
        AmountLine(
            stringResource(if (s.leftToBudgetCents >= 0) R.string.left_to_allocate else R.string.budgets_over_income),
            s.leftToBudgetCents,
            color = if (s.leftToBudgetCents >= 0) Positive else Negative,
            bold = true,
        )
    }
}
