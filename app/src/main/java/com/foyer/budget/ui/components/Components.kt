package com.foyer.budget.ui.components

import com.foyer.budget.i18n.L10n
import com.foyer.budget.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foyer.budget.data.TransactionDetails
import com.foyer.budget.data.TransactionType
import com.foyer.budget.data.key
import com.foyer.budget.data.yearMonth
import com.foyer.budget.ui.theme.AccentDeep
import com.foyer.budget.ui.theme.Negative
import com.foyer.budget.ui.theme.Positive
import java.time.YearMonth

fun Long?.toColor(): Color = if (this == null) Color(0xFF9AA5B1) else Color(this.toInt())

/** "Open settings" action, provided by navigation to every screen. */
val LocalOpenSettings = staticCompositionLocalOf<(() -> Unit)?> { null }

/** Settings button shown at the top of each page (absent on the Settings page itself). */
@Composable
fun SettingsAction() {
    val open = LocalOpenSettings.current ?: return
    IconButton(onClick = open) { Icon(Icons.Outlined.Settings, stringResource(R.string.settings)) }
}

/** "Open projects" action, provided by navigation to every main screen. */
val LocalOpenProjects = staticCompositionLocalOf<(() -> Unit)?> { null }

/** Projects button shown at the top of each main page. */
@Composable
fun ProjectsAction() {
    val open = LocalOpenProjects.current ?: return
    IconButton(onClick = open) { Icon(Icons.Outlined.Flag, stringResource(R.string.projects)) }
}

/** Large screen title with actions on the right (and the Projects, due dates and Settings buttons). */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    /** Explanation shown through a small "i" next to the title. */
    info: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                if (info != null) InfoHint(info, title = title)
            }
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        actions()
        ProjectsAction()
        com.foyer.budget.ui.due.DueBellAction()
        SettingsAction()
    }
}

/** Rounded white card used for each block. */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    action: (@Composable () -> Unit)? = null,
    /** Optional border (e.g. red for a category over budget). */
    border: androidx.compose.foundation.BorderStroke? = null,
    /** Explanation shown through a small "i" next to the title. */
    info: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = MaterialTheme.shapes.large,
        border = border,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        Column(Modifier.padding(18.dp)) {
            if (title != null || action != null || info != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title.orEmpty(), Modifier.weight(1f, fill = info == null), style = MaterialTheme.typography.titleMedium)
                    if (info != null) {
                        InfoHint(info, title = title)
                        Spacer(Modifier.weight(1f))
                    }
                    action?.invoke()
                }
                Spacer(Modifier.height(if (action != null || info != null) 4.dp else 10.dp))
            }
            content()
        }
    }
}

@Composable
fun MonthSelector(month: YearMonth, onChange: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onChange(month.minusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_month), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        // Tapping the month name opens a grid to jump to any month; the arrows still step one month.
        var picking by remember { mutableStateOf(false) }
        Row(
            Modifier.weight(1f).clip(CircleShape).clickable { picking = true }.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                month.label(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Icon(Icons.Outlined.ArrowDropDown, stringResource(R.string.choose_month), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        if (picking) {
            MonthPickerDialog(month, onPick = { picking = false; onChange(it) }, onDismiss = { picking = false })
        }
        IconButton(onClick = { onChange(month.plusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_month), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
fun ColorDot(color: Color, size: Dp = 10.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

/** Round badge with the initial, on the category color. */
@Composable
fun CategoryAvatar(name: String, color: Color, size: Dp = 40.dp, icon: String? = null) {
    Box(
        Modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        val vector = categoryIcon(icon)
        if (vector != null) {
            Icon(vector, null, tint = color, modifier = Modifier.size(size * 0.55f))
            return@Box
        }
        Text(
            name.firstOrNull()?.uppercase() ?: "?",
            color = color,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp,
        )
    }
}

/** Small colored label. */
@Composable
fun Tag(text: String, container: Color = MaterialTheme.colorScheme.secondaryContainer, content: Color = MaterialTheme.colorScheme.onSecondaryContainer) {
    Text(
        text,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(container).padding(horizontal = 6.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = content,
    )
}

private val draftDateFormat get() = java.time.format.DateTimeFormatter.ofPattern(L10n.string(R.string.fmt_short_date), L10n.locale)

@Composable
fun TransactionRow(item: TransactionDetails, onClick: () -> Unit) {
    val t = item.transaction
    val isIncome = t.type == TransactionType.INCOME
    val shifted = t.budgetMonth != t.date.yearMonth.key()
    val subtitle = listOfNotNull(
        t.date.format(draftDateFormat).takeIf { t.draft },
        item.categoryName.takeIf { item.subCategoryName != null },
        item.memberName,
        t.note.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryAvatar(item.title, item.categoryColor.toColor(), icon = item.categoryIcon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ConflictTag(t.conflictCount)
                if (t.draft) Tag(stringResource(R.string.draft), MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                if (shifted) Tag(stringResource(if (isIncome) R.string.tag_early else R.string.already_consumed))
                // Spending from budgeted savings (outside the month balance) / allocation to savings.
                if (item.fromSavingsBudget) Tag(stringResource(R.string.tag_savings_spending), SavingsColor.copy(alpha = 0.14f), SavingsColor)
                else if (item.subIsSavings) Tag(stringResource(R.string.tag_to_savings), SavingsColor.copy(alpha = 0.14f), SavingsColor)
                if (subtitle.isNotEmpty()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            (if (isIncome) "+" else "−") + money(t.amountCents),
            color = when {
                t.draft -> MaterialTheme.colorScheme.onSurfaceVariant
                item.fromSavingsBudget -> SavingsColor
                isIncome -> Positive
                else -> MaterialTheme.colorScheme.onSurface
            },
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

/** Label / value row. */
@Composable
fun AmountLine(label: String, cents: Long, color: Color = Color.Unspecified, bold: Boolean = false, signed: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.SemiBold else null)
        Text(money(cents, signed), style = MaterialTheme.typography.bodyMedium, color = color, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
fun balanceColor(cents: Long): Color = if (cents >= 0) Positive else Negative
val PreConsumedColor: Color @Composable @ReadOnlyComposable get() = AccentDeep

/** Simple dropdown list. */
@Composable
fun <T> SelectorField(
    label: String,
    selected: T,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedCard(onClick = { open = true }, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        options.firstOrNull { it.first == selected }?.second ?: "—",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(Icons.Outlined.ArrowDropDown, null)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { onSelect(value); open = false })
            }
        }
    }
}

