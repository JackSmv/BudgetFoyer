package com.foyer.budget.ui.transactions

import com.foyer.budget.i18n.L10n
import com.foyer.budget.R
import androidx.compose.ui.res.stringResource
import com.foyer.budget.ui.components.CategoryIconDot
import com.foyer.budget.ui.components.CategoryIconBadge
import com.foyer.budget.ui.components.percent
import com.foyer.budget.ui.components.toColor
import com.foyer.budget.ui.components.ColorDot
import com.foyer.budget.data.CategoryKind
import com.foyer.budget.data.Category
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.foyer.budget.data.TransactionDetails
import com.foyer.budget.data.TransactionType
import com.foyer.budget.ui.AppViewModelProvider
import com.foyer.budget.ui.components.EmptyState
import com.foyer.budget.ui.components.MonthSelector
import com.foyer.budget.ui.components.ScreenHeader
import com.foyer.budget.ui.components.SectionCard
import com.foyer.budget.ui.components.TransactionRow
import com.foyer.budget.ui.components.balanceColor
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.theme.Negative
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayHeader get() = DateTimeFormatter.ofPattern(L10n.string(R.string.fmt_day_header), L10n.locale)
private val dayHeaderWithYear get() = DateTimeFormatter.ofPattern(L10n.string(R.string.fmt_day_header_year), L10n.locale)

@Composable
private fun selectedChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.secondary,
    selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondary,
)

/** Header of a group (day or category) with its total. */
@Composable
private fun GroupHeader(title: String, totalCents: Long, caption: String? = null, color: Color? = null, icon: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (color != null) {
            CategoryIconBadge(icon, color, 30.dp)
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            caption?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Text(formatMoney(totalCents, signed = true), style = MaterialTheme.typography.labelLarge, color = balanceColor(totalCents), fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Header of a category when grouping by category: banner tinted with its color,
 * separated from the previous group by a gap and a line, to tell categories apart.
 */
@Composable
private fun CategoryGroupHeader(title: String, totalCents: Long, caption: String, color: Color, icon: String?, first: Boolean) {
    Column(Modifier.fillMaxWidth()) {
        if (!first) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 2.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(color.copy(alpha = 0.16f))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(4.dp).height(32.dp).clip(MaterialTheme.shapes.small).background(color))
            Spacer(Modifier.width(8.dp))
            CategoryIconBadge(icon, color, 30.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(formatMoney(totalCents, signed = true), style = MaterialTheme.typography.titleSmall, color = balanceColor(totalCents), fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Choice of a category (or all / uncategorized) in a menu. */
@Composable
private fun CategoryFilterChip(categories: List<Category>, selected: Long?, onSelect: (Long?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = categories.firstOrNull { it.id == selected }
    Box {
        FilterChip(
            selected = selected != null,
            onClick = { open = true },
            label = {
                Text(
                    when (selected) {
                        null -> stringResource(R.string.all_categories)
                        NO_CATEGORY -> stringResource(R.string.uncategorized)
                        else -> current?.name ?: stringResource(R.string.category)
                    },
                    maxLines = 1,
                )
            },
            leadingIcon = current?.let { c -> { CategoryIconDot(c.icon, c.colorArgb.toColor(), 18.dp) } },
            trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, null, Modifier.size(18.dp)) },
            colors = selectedChipColors(),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.all_categories)) }, onClick = { onSelect(null); open = false })
            var lastKind: CategoryKind? = null
            categories.forEach { c ->
                if (c.kind != lastKind) {
                    lastKind = c.kind
                    HorizontalDivider()
                    Text(
                        c.kind.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                DropdownMenuItem(
                    text = { Text(c.name) },
                    leadingIcon = { CategoryIconDot(c.icon, c.colorArgb.toColor(), 20.dp) },
                    onClick = { onSelect(c.id); open = false },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(text = { Text(stringResource(R.string.uncategorized)) }, onClick = { onSelect(NO_CATEGORY); open = false })
        }
    }
}

@Composable
fun TransactionsScreen(
    onEdit: (Long) -> Unit,
    viewModel: TransactionsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val alert by viewModel.alert.collectAsStateWithLifecycle()
    val f = state.filters
    var confirmDelete by remember { mutableStateOf<TransactionDetails?>(null) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val dayFormat = if (f.searchesAllMonths) dayHeaderWithYear else dayHeader

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            stringResource(R.string.nav_transactions),
            stringResource(R.string.transactions_count_total, state.items.size, formatMoney(state.totalCents, signed = true)) +
                if (f.searchesAllMonths) stringResource(R.string.suffix_all_months) else "",
            info = stringResource(R.string.transactions_help),
        ) {
            IconButton(onClick = {
                if (searchOpen) viewModel.setQuery("")
                searchOpen = !searchOpen
            }) {
                Icon(if (searchOpen) Icons.Outlined.SearchOff else Icons.Outlined.Search, stringResource(R.string.search))
            }
        }
        if (searchOpen || f.query.isNotEmpty()) {
            val focus = remember { FocusRequester() }
            OutlinedTextField(
                value = f.query,
                onValueChange = viewModel::setQuery,
                placeholder = { Text(stringResource(R.string.search_placeholder)) },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = {
                    if (f.query.isNotEmpty()) IconButton(onClick = { viewModel.setQuery("") }) { Icon(Icons.Outlined.Close, stringResource(R.string.clear)) }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).focusRequester(focus),
            )
            LaunchedEffect(Unit) { if (f.query.isEmpty()) focus.requestFocus() }
        }
        if (!f.searchesAllMonths) MonthSelector(state.month, viewModel::selectMonth)
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TypeFilter.entries.forEach { t ->
                FilterChip(
                    selected = f.type == t,
                    onClick = { viewModel.setFilter(t) },
                    label = { Text(t.label) },
                    colors = selectedChipColors(),
                )
            }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryFilterChip(state.categories, f.categoryId, viewModel::setCategory)
            FilterChip(
                selected = f.grouping == Grouping.CATEGORY,
                onClick = { viewModel.setGrouping(if (f.grouping == Grouping.CATEGORY) Grouping.DAY else Grouping.CATEGORY) },
                label = { Text(stringResource(R.string.group_by_category)) },
                leadingIcon = { Icon(Icons.Outlined.Category, null, Modifier.size(18.dp)) },
                colors = selectedChipColors(),
            )
            if (f.query.isNotBlank()) {
                FilterChip(
                    selected = f.allMonths,
                    onClick = { viewModel.setAllMonths(!f.allMonths) },
                    label = { Text(stringResource(R.string.all_months)) },
                    colors = selectedChipColors(),
                )
            }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
            if (state.drafts.isNotEmpty()) {
                item(key = "drafts") {
                    DraftsCard(
                        drafts = state.drafts,
                        onEdit = onEdit,
                        onPost = { viewModel.post(it) },
                        onDelete = { confirmDelete = it },
                    )
                }
            }
            val filtered = f.query.isNotBlank() || f.categoryId != null
            if (state.items.isEmpty()) item(key = "empty") {
                EmptyState(
                    if (filtered) stringResource(R.string.no_matching_transaction) +
                        (if (f.query.isNotBlank() && !f.allMonths) stringResource(R.string.try_all_months) else "")
                    else stringResource(R.string.no_posted_transaction_month)
                )
            }
            val row: LazyListScope.(List<TransactionDetails>) -> Unit = { list ->
                items(list, key = { it.transaction.id }) { item ->
                    SwipeToDelete(onDelete = { confirmDelete = item }) {
                        TransactionRow(item) { onEdit(item.transaction.id) }
                    }
                }
            }
            when (f.grouping) {
                Grouping.DAY -> state.items.groupBy { it.transaction.date }.forEach { (day, items) ->
                    item(key = "h$day") {
                        GroupHeader(
                            title = day.format(dayFormat).replaceFirstChar { it.titlecase(Locale.FRANCE) },
                            totalCents = items.sumOf { it.signedCents },
                        )
                    }
                    row(items)
                }
                Grouping.CATEGORY -> state.groups.forEachIndexed { i, g ->
                    item(key = "c${g.categoryId}") {
                        CategoryGroupHeader(
                            title = g.name,
                            totalCents = g.totalCents,
                            caption = stringResource(
                                R.string.group_caption, g.items.size,
                                percent(g.items.sumOf { it.transaction.amountCents }, state.items.sumOf { it.transaction.amountCents }),
                            ),
                            color = g.colorArgb.toColor(),
                            icon = g.icon,
                            first = i == 0,
                        )
                    }
                    row(g.items)
                }
            }
        }
    }

    alert?.let { (id, a) ->
        BudgetAlertDialog(
            alert = a,
            onConfirm = { state.drafts.firstOrNull { it.transaction.id == id }?.let { viewModel.post(it, force = true) } ?: viewModel.dismissAlert() },
            onDismiss = viewModel::dismissAlert,
            confirmLabel = stringResource(R.string.post_anyway),
            dismissLabel = stringResource(R.string.cancel),
        )
    }
    confirmDelete?.let { d ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(if (d.transaction.draft) R.string.delete_draft_q else R.string.delete_transaction_q)) },
            text = { Text("${d.title} · ${formatMoney(d.transaction.amountCents)}") },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(d.transaction.id); confirmDelete = null }) { Text(stringResource(R.string.delete), color = Negative) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Drafts from all months, with their actions. They do not count in totals. */
@Composable
private fun DraftsCard(
    drafts: List<TransactionDetails>,
    onEdit: (Long) -> Unit,
    onPost: (TransactionDetails) -> Unit,
    onDelete: (TransactionDetails) -> Unit,
) {
    SectionCard(
        title = stringResource(R.string.drafts_title, drafts.size),
        info = stringResource(R.string.drafts_help),
    ) {
        drafts.forEachIndexed { i, d ->
            if (i > 0) HorizontalDivider(Modifier.padding(vertical = 2.dp))
            // Cancels the card's inner padding to align the row with the other lists.
            Column(Modifier.layout { m, c ->
                val extra = 36.dp.roundToPx()
                val p = m.measure(c.copy(maxWidth = c.maxWidth + extra, minWidth = c.minWidth + extra))
                layout(p.width - extra, p.height) { p.place(-extra / 2, 0) }
            }) {
                TransactionRow(d) { onEdit(d.transaction.id) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onEdit(d.transaction.id) }) {
                    Icon(Icons.Outlined.Edit, stringResource(R.string.edit), tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onDelete(d) }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete), tint = Negative) }
                Spacer(Modifier.width(6.dp))
                FilledTonalButton(onClick = { onPost(d) }) {
                    Icon(Icons.Outlined.TaskAlt, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.post), maxLines = 1)
                }
            }
        }
    }
}

/** Swiping left shows the deletion confirmation (the row returns to its place). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDelete(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onDelete()
            false
        },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Row(
                Modifier.fillMaxSize().background(Negative.copy(alpha = 0.9f)).padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.delete), color = Color.White, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Outlined.Delete, null, tint = Color.White)
            }
        },
    ) {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) { content() }
    }
}
