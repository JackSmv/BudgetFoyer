package com.foyer.budget.ui.budgets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.foyer.budget.R
import com.foyer.budget.data.BudgetSort
import androidx.compose.material.icons.outlined.Event
import java.text.Collator
import java.time.LocalDate
import java.util.Locale

/** French alphabetical order (accents and case ignored). */
private val frenchCollator: Collator = Collator.getInstance(Locale.FRANCE).apply { strength = Collator.PRIMARY }
internal val frenchOrder: Comparator<String> = Comparator { a, b -> frenchCollator.compare(a, b) }

/**
 * Orders allocated budgets: alphabetically, by remaining amount ([remaining] = limit − spent, negative when
 * overspent) or by due date ([dueDate], none at the end); ties broken alphabetically.
 */
internal fun <T> sortAllocated(
    items: List<T>,
    sort: BudgetSort,
    name: (T) -> String,
    dueDate: (T) -> LocalDate?,
    remaining: (T) -> Long,
): List<T> {
    val byName = compareBy(frenchOrder, name)
    return when (sort) {
        BudgetSort.ALPHABETICAL -> items.sortedWith(byName)
        BudgetSort.REMAINING_ASC -> items.sortedWith(compareBy(remaining).then(byName))
        BudgetSort.REMAINING_DESC -> items.sortedWith(compareByDescending(remaining).then(byName))
        BudgetSort.DUE_DATE -> items.sortedWith(compareBy<T, LocalDate?>(nullsLast()) { dueDate(it) }.then(byName))
    }
}

private val BudgetSort.icon: ImageVector
    get() = when (this) {
        BudgetSort.ALPHABETICAL -> Icons.Outlined.SortByAlpha
        BudgetSort.REMAINING_ASC -> Icons.AutoMirrored.Outlined.TrendingDown
        BudgetSort.REMAINING_DESC -> Icons.AutoMirrored.Outlined.TrendingUp
        BudgetSort.DUE_DATE -> Icons.Outlined.Event
    }

private val BudgetSort.labelRes: Int
    get() = when (this) {
        BudgetSort.ALPHABETICAL -> R.string.sort_alphabetical
        BudgetSort.REMAINING_ASC -> R.string.sort_remaining_asc
        BudgetSort.REMAINING_DESC -> R.string.sort_remaining_desc
        BudgetSort.DUE_DATE -> R.string.sort_due_date
    }

private val BudgetSort.descriptionRes: Int
    get() = when (this) {
        BudgetSort.ALPHABETICAL -> R.string.sort_alphabetical_desc
        BudgetSort.REMAINING_ASC -> R.string.sort_remaining_asc_desc
        BudgetSort.REMAINING_DESC -> R.string.sort_remaining_desc_desc
        BudgetSort.DUE_DATE -> R.string.sort_due_date_desc
    }

/** "Order of allocated budgets" line, with a menu describing each order. */
@Composable
internal fun BudgetSortBar(sort: BudgetSort, onSort: (BudgetSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Outlined.Sort, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text(
            stringResource(R.string.sort_allocated_budgets), Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        androidx.compose.foundation.layout.Box {
            OutlinedButton(onClick = { open = true }) {
                Icon(sort.icon, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(sort.labelRes))
                Icon(Icons.Outlined.ArrowDropDown, null)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                BudgetSort.entries.forEach { option ->
                    DropdownMenuItem(
                        leadingIcon = { Icon(option.icon, null) },
                        trailingIcon = if (option == sort) ({ Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary) }) else null,
                        text = {
                            Column(Modifier.padding(vertical = 4.dp)) {
                                Text(stringResource(option.labelRes), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(option.descriptionRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        onClick = { onSort(option); open = false },
                    )
                }
            }
        }
    }
}
