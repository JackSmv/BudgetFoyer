package com.foyer.budget.ui.budgets

import com.foyer.budget.i18n.L10n
import com.foyer.budget.R
import androidx.compose.ui.res.stringResource
import com.foyer.budget.ui.components.CategoryIconDot
import com.foyer.budget.ui.components.subColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.foyer.budget.ui.components.ConflictTag
import com.foyer.budget.ui.components.ConflictCard
import com.foyer.budget.data.parseConflictVersions
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import com.foyer.budget.ui.components.InfoHint
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.foyer.budget.data.CategoryKind
import com.foyer.budget.data.CategoryLine
import com.foyer.budget.data.SubLine
import com.foyer.budget.ui.AppViewModelProvider
import com.foyer.budget.ui.components.BudgetOverviewCard
import com.foyer.budget.ui.components.CategoryAvatar
import com.foyer.budget.ui.components.MonthSelector
import com.foyer.budget.ui.components.ProgressTrack
import com.foyer.budget.ui.components.ScreenHeader
import com.foyer.budget.ui.components.SectionCard
import com.foyer.budget.ui.components.centsToInput
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.components.parseMoneyToCents
import com.foyer.budget.ui.components.toColor
import com.foyer.budget.ui.components.budgetUsageColor
import com.foyer.budget.ui.theme.Brand
import com.foyer.budget.ui.theme.BrandLine
import com.foyer.budget.ui.theme.Accent
import com.foyer.budget.ui.theme.Negative
import com.foyer.budget.ui.theme.Positive
import androidx.compose.foundation.lazy.LazyListScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import java.text.Collator
import java.util.Locale

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.graphics.vector.ImageVector
import com.foyer.budget.ui.components.label

/** French alphabetical order (accents and case ignored). */
private val frenchCollator: Collator = Collator.getInstance(Locale.FRANCE).apply { strength = Collator.PRIMARY }
private val frenchOrder: Comparator<String> = Comparator { a, b -> frenchCollator.compare(a, b) }

@Composable
fun BudgetsScreen(
    /** Opens a new prefilled transaction: sub-category and suggested amount (remaining allocation). */
    onNewOperation: (subId: Long, amountCents: Long?) -> Unit,
    viewModel: BudgetsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val s = state.summary
    var editing by remember { mutableStateOf<SubLine?>(null) }
    var sending by remember { mutableStateOf<SubLine?>(null) }
    var expanded by rememberSaveable { mutableStateOf(setOf<Long>()) }
    /** Expense kinds whose unallocated categories are currently shown. */
    var showUnallocatedKinds by rememberSaveable { mutableStateOf(setOf<String>()) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val report: (Int) -> Unit = { n ->
        scope.launch {
            snackbar.showSnackbar(if (n == 0) L10n.string(R.string.no_budget_to_copy) else L10n.string(R.string.budgets_copied, n))
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                stringResource(R.string.nav_budgets),
                stringResource(R.string.budgets_subtitle),
                info = stringResource(R.string.budgets_help),
            )
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                item { MonthSelector(state.month, viewModel::selectMonth) }
                item { BudgetOverviewCard(s) }
                item {
                    Button(
                        onClick = { viewModel.copyAll(report) },
                        enabled = state.previous.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.copy_all_budgets))
                    }
                }
                CategoryKind.expenseKinds.forEach { kind ->
                    // Allocated categories first, then the unallocated ones (collapsed by default), each in alphabetical order.
                    val lines = s.expenseLines.filter { it.kind == kind && it.category != null }.sortedWith(compareBy(frenchOrder) { it.name })
                    if (lines.isEmpty()) return@forEach
                    val allocated = lines.filter { it.budgetCents != null }
                    val unallocated = lines.filter { it.budgetCents == null }
                    val showUnallocated = kind.name in showUnallocatedKinds
                    val toggleUnallocated = {
                        showUnallocatedKinds = if (showUnallocated) showUnallocatedKinds - kind.name else showUnallocatedKinds + kind.name
                    }
                    item(key = "k$kind") {
                        KindHeader(
                            label = kind.label,
                            allocatedCents = lines.sumOf { it.budgetCents ?: 0 },
                            spentCents = lines.sumOf { it.totalCents },
                        )
                    }
                    val card: LazyListScope.(List<CategoryLine>) -> Unit = { group ->
                        items(group, key = { "c${it.category!!.id}" }) { line ->
                            val id = line.category!!.id
                            CategoryBudgetCard(
                                line = line,
                                previous = state.previous,
                                expanded = id in expanded,
                                onToggle = { expanded = if (id in expanded) expanded - id else expanded + id },
                                onCopyCategory = { viewModel.copyCategory(id, report) },
                                onCopySub = { subId -> viewModel.copySub(subId, report) },
                                onEditSub = { editing = it },
                                onAdjustSub = { sub -> sub.sub?.let { onNewOperation(it.id, sub.remainingCents) } },
                                onSendSub = { sending = it },
                            )
                        }
                    }
                    card(allocated)
                    if (unallocated.isNotEmpty()) {
                        // Separator between the two groups; repeated at the end when the unallocated ones are shown.
                        item(key = "u$kind") {
                            UnallocatedSeparator(showUnallocated, unallocated.size, toggleUnallocated)
                        }
                        if (showUnallocated) {
                            card(unallocated)
                            item(key = "u2$kind") {
                                UnallocatedToggle(
                                    shown = true,
                                    showLabel = "",
                                    hideLabel = stringResource(R.string.hide_unallocated_categories),
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    onToggle = toggleUnallocated,
                                )
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    sending?.let { line ->
        val sub = line.sub ?: return@let
        val amount = line.remainingCents ?: return@let
        AlertDialog(
            onDismissRequest = { sending = null },
            title = { Text(stringResource(R.string.send_to_transactions_q)) },
            text = {
                Column {
                    Text(
                        stringResource(R.string.send_expense_message, line.name, formatMoney(amount), state.month.label()),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (line.spentCents > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.send_remaining_detail, formatMoney(line.spentCents), formatMoney(line.budgetCents ?: 0)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.sendToOperations(sub, amount, line.budget?.description.orEmpty())
                    sending = null
                    scope.launch { snackbar.showSnackbar(L10n.string(R.string.amount_sent, formatMoney(amount))) }
                }) { Text(stringResource(R.string.send)) }
            },
            dismissButton = { TextButton(onClick = { sending = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    editing?.let { sub ->
        val subId = sub.sub?.id ?: return@let
        var text by remember(sub) { mutableStateOf(sub.budgetCents?.let(::centsToInput) ?: "") }
        var description by remember(sub) { mutableStateOf(sub.budget?.description ?: "") }
        // Budget as a quantity: unit price × quantity = limit.
        var byQuantity by remember(sub) { mutableStateOf(sub.budget?.isQuantity == true) }
        var unitPrice by remember(sub) { mutableStateOf(sub.budget?.unitPriceCents?.let(::centsToInput) ?: "") }
        var quantity by remember(sub) { mutableStateOf(sub.budget?.quantity?.let(::formatQuantity) ?: "") }
        val unitPriceCents = parseMoneyToCents(unitPrice)
        val quantityValue = parseQuantity(quantity)
        val quantityTotal = if (unitPriceCents != null && quantityValue != null) Math.round(unitPriceCents * quantityValue) else null
        val versions = remember(sub) { parseConflictVersions(sub.budget?.conflictDetails) }
        var resolved by remember(sub) { mutableStateOf(false) }
        val prev = state.previous[subId]
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(stringResource(R.string.budget_of, sub.name)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (versions.isNotEmpty()) {
                        ConflictCard(
                            count = sub.budget?.conflictCount ?: 0,
                            versions = versions,
                            resolved = resolved,
                            mergedAmountCents = sub.budgetCents,
                            amountLabel = stringResource(R.string.limit),
                            onKeep = { v ->
                                v.amountCents?.let { text = centsToInput(it) }
                                byQuantity = false
                                description = v.description
                                resolved = true
                            },
                            onMarkResolved = { resolved = true },
                            outerPadding = false,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(stringResource(R.string.spent_this_month_amount, formatMoney(sub.spentCents)), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { byQuantity = !byQuantity },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = byQuantity, onCheckedChange = { byQuantity = it })
                        Text(stringResource(R.string.is_quantity), fontWeight = FontWeight.Medium)
                        InfoHint(
                            stringResource(R.string.quantity_help),
                            title = stringResource(R.string.quantity_budget),
                        )
                    }
                    if (byQuantity) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = unitPrice,
                                onValueChange = { v -> unitPrice = v.filter { it.isDigit() || it == ',' || it == '.' } },
                                label = { Text(stringResource(R.string.unit_price)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1.4f),
                            )
                            OutlinedTextField(
                                value = quantity,
                                onValueChange = { v -> quantity = v.filter { it.isDigit() || it == ',' || it == '.' } },
                                label = { Text(stringResource(R.string.quantity)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (quantityTotal != null) stringResource(R.string.limit_computed, formatMoney(unitPriceCents!!), quantity, formatMoney(quantityTotal))
                            else stringResource(R.string.limit_enter_values),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        OutlinedTextField(
                            value = text,
                            onValueChange = { v -> text = v.filter { it.isDigit() || it == ',' || it == '.' } },
                            label = { Text(stringResource(R.string.monthly_limit_empty_none)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(stringResource(R.string.description_optional)) },
                        minLines = 2,
                        maxLines = 5,
                    )
                    if (prev != null && !byQuantity) {
                        Spacer(Modifier.height(8.dp))
                        AssistChip(
                            onClick = { text = centsToInput(prev) },
                            label = { Text(stringResource(R.string.previous_month_amount, formatMoney(prev))) },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    // As a quantity, both values are required (to remove the limit, untick and clear the field).
                    enabled = !byQuantity || (quantityTotal != null && quantityTotal > 0),
                    onClick = {
                        if (byQuantity) viewModel.setLimit(subId, quantityTotal, description, unitPriceCents, quantityValue)
                        else viewModel.setLimit(subId, parseMoneyToCents(text), description)
                        editing = null
                    },
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun CategoryBudgetCard(
    line: CategoryLine,
    previous: Map<Long, Long>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onCopyCategory: () -> Unit,
    onCopySub: (Long) -> Unit,
    onEditSub: (SubLine) -> Unit,
    onAdjustSub: (SubLine) -> Unit,
    onSendSub: (SubLine) -> Unit,
) {
    val color = line.colorArgb.toColor()
    val hasPrevious = line.subs.any { it.sub != null && previous.containsKey(it.sub.id) }
    val over = line.subs.any { it.isOverBudget } || (line.budgetCents != null && line.budgetedSpentCents > line.budgetCents)
    SectionCard(border = if (over) BorderStroke(2.dp, Negative) else null) {
        // Header tinted with the category color, with a side stripe, to tell categories apart.
        Row(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(color.copy(alpha = 0.16f))
                .clickable(onClick = onToggle)
                .padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(5.dp).height(64.dp).background(color))
            Spacer(Modifier.width(10.dp))
            CategoryAvatar(line.name, color, icon = line.icon)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(line.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                val outside = line.totalCents - line.budgetedSpentCents
                Text(
                    line.budgetCents?.let { "${formatMoney(line.budgetedSpentCents)} / ${formatMoney(it)}" }
                        ?: stringResource(R.string.no_budget_suffix, formatMoney(line.totalCents)),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (line.budgetCents != null && line.budgetedSpentCents > line.budgetCents) Negative else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (line.budgetCents != null && outside > 0) {
                    Text(
                        stringResource(R.string.outside_budget, formatMoney(outside)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onCopyCategory, enabled = hasPrevious) {
                Icon(
                    Icons.Outlined.ContentCopy,
                    stringResource(R.string.copy_category_budgets, line.name),
                    Modifier.size(20.dp),
                    tint = if (hasPrevious) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                )
            }
            Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
        }
        line.budgetCents?.let { b ->
            Spacer(Modifier.height(10.dp))
            BudgetProgress(line.budgetedSpentCents, b, color)
        }
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(top = 8.dp)) {
                if (line.subs.isEmpty()) {
                    Text(stringResource(R.string.add_subcategories_for_budget), style = MaterialTheme.typography.bodySmall)
                }
                // Allocated first, then unallocated, each in alphabetical order ("Non précisé" last).
                // Beyond 3 sub-categories, the unallocated ones are collapsed.
                val sorted = remember(line.subs) {
                    line.subs.sortedWith(
                        compareBy<SubLine> { it.budgetCents == null }.thenBy { it.sub == null }.thenBy(frenchOrder) { it.name },
                    )
                }
                val allocated = sorted.filter { it.budgetCents != null }
                val unallocated = sorted.filter { it.budgetCents == null }
                val collapsible = sorted.size > 3 && unallocated.isNotEmpty()
                var showUnallocated by rememberSaveable(line.category?.id) { mutableStateOf(false) }
                val row: @Composable (SubLine) -> Unit = { sub ->
                    HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    SubBudgetRow(
                        sub, sub.sub?.id?.let(previous::get), line.subColor(sub), line.icon,
                        onCopy = { sub.sub?.let { onCopySub(it.id) } },
                        onClick = { onEditSub(sub) },
                        onAdjust = { onAdjustSub(sub) },
                        onSend = { onSendSub(sub) },
                    )
                }
                val toggle: @Composable () -> Unit = {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    UnallocatedToggle(
                        shown = showUnallocated,
                        showLabel = stringResource(R.string.show_unallocated, unallocated.size),
                        hideLabel = stringResource(R.string.hide_unallocated),
                    ) { showUnallocated = !showUnallocated }
                }
                allocated.forEach { row(it) }
                if (!collapsible) unallocated.forEach { row(it) }
                else {
                    // Button right after the allocated ones, repeated at the end of the list when it is expanded.
                    toggle()
                    if (showUnallocated) {
                        unallocated.forEach { row(it) }
                        toggle()
                    }
                }
            }
        }
    }
}

/** Expense-kind heading with its allocated, spent and balance totals. */
@Composable
private fun KindHeader(label: String, allocatedCents: Long, spentCents: Long) {
    val balance = allocatedCents - spentCents
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            KindTotal(stringResource(R.string.allocated), allocatedCents, MaterialTheme.colorScheme.onSurface)
            KindTotal(stringResource(R.string.expenses), spentCents, MaterialTheme.colorScheme.onSurface)
            KindTotal(stringResource(R.string.balance), balance, if (balance >= 0) Positive else Negative)
        }
    }
}

@Composable
private fun RowScope.KindTotal(label: String, cents: Long, color: androidx.compose.ui.graphics.Color) {
    Column(Modifier.weight(1f)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(formatMoney(cents), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1)
    }
}

/** Divider line with the show/hide button, between allocated and unallocated categories. */
@Composable
private fun UnallocatedSeparator(shown: Boolean, count: Int, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        UnallocatedToggle(
            shown = shown,
            showLabel = stringResource(R.string.show_unallocated_categories, count),
            hideLabel = stringResource(R.string.hide_unallocated_categories),
            onToggle = onToggle,
        )
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Shows or hides unallocated entries (categories of a kind, or sub-categories of a category). */
@Composable
private fun UnallocatedToggle(shown: Boolean, showLabel: String, hideLabel: String, modifier: Modifier = Modifier, onToggle: () -> Unit) {
    TextButton(onClick = onToggle, modifier = modifier) {
        Icon(if (shown) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(if (shown) hideLabel else showLabel)
    }
}

@Composable
private fun SubBudgetRow(
    sub: SubLine,
    previous: Long?,
    color: androidx.compose.ui.graphics.Color,
    icon: String,
    onCopy: () -> Unit,
    onClick: () -> Unit,
    onAdjust: () -> Unit,
    onSend: () -> Unit,
) {
    val editable = sub.sub != null
    // Budgeted savings: the budget is fully allocated, its spending is tracked against the savings balance.
    val isFund = sub.sub?.isSavings == true
    val over = sub.isOverBudget
    // Direct or adjusted send: only if some allocation remains (and not for savings, already allocated).
    val canSend = editable && !isFund && (sub.remainingCents ?: 0) > 0
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (over) Modifier.clip(MaterialTheme.shapes.small).background(Negative.copy(alpha = 0.10f)) else Modifier)
            .then(if (editable) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 6.dp, horizontal = if (over) 6.dp else 0.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryIconDot(icon, color, 16.dp)
                    Text(
                        sub.name, style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (over) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (over) Negative else MaterialTheme.colorScheme.onSurface,
                    )
                    ConflictTag(sub.budget?.conflictCount ?: 0)
                }
                sub.budget?.takeIf { it.isQuantity }?.let { b ->
                    Text(
                        "${formatQuantity(b.quantity!!)} × ${formatMoney(b.unitPriceCents!!)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                sub.budget?.description?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    when {
                        isFund && sub.budgetCents != null -> stringResource(R.string.allocated_to_savings, formatMoney(sub.budgetCents))
                        sub.budgetCents != null -> "${formatMoney(sub.spentCents)} / ${formatMoney(sub.budgetCents)}"
                        previous != null -> stringResource(R.string.spent_prev_month, formatMoney(sub.spentCents), formatMoney(previous))
                        else -> stringResource(R.string.spent_tap_to_set, formatMoney(sub.spentCents))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (previous != null && previous != sub.budgetCents) {
                TextButton(onClick = onCopy) {
                    Icon(Icons.Outlined.ContentCopy, null, Modifier.padding(end = 4.dp).size(18.dp))
                    Text(stringResource(R.string.copy))
                }
            }
        }
        sub.budgetCents?.takeIf { !isFund }?.let { b ->
            Spacer(Modifier.height(6.dp))
            BudgetProgress(sub.spentCents, b, color, compact = true)
        }
        if (editable) {
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SubAction(Icons.Outlined.Tune, stringResource(R.string.allocation), onClick)
                SubAction(Icons.Outlined.EditNote, stringResource(R.string.edit), onAdjust, enabled = canSend)
                SubAction(Icons.AutoMirrored.Outlined.Send, stringResource(R.string.send_all), onSend, enabled = canSend)
            }
        }
    }
}

/** Small action button of a sub-category (allocation, adjusted entry, direct send). */
@Composable
private fun RowScope.SubAction(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        modifier = Modifier.weight(1f).height(36.dp),
    ) {
        Icon(icon, null, Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BudgetProgress(spent: Long, budget: Long, color: androidx.compose.ui.graphics.Color, compact: Boolean = false) {
    val ratio = if (budget > 0) spent.toFloat() / budget else 0f
    val over = spent > budget
    ProgressTrack(ratio, budgetUsageColor(spent, budget), height = if (compact) 6.dp else 8.dp)
    Text(
        if (over) stringResource(R.string.exceeded_by, formatMoney(spent - budget)) else stringResource(R.string.remaining_amount, formatMoney(budget - spent)),
        style = MaterialTheme.typography.labelSmall,
        color = if (over) Negative else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 3.dp),
    )
}

/** Entered quantity (comma or dot as decimal separator), strictly positive. */
private fun parseQuantity(text: String): Double? = text.replace(',', '.').trim().toDoubleOrNull()?.takeIf { it > 0 }

/** 3.0 → "3", 2.5 → "2,5". */
private fun formatQuantity(q: Double): String =
    if (q == Math.floor(q)) q.toLong().toString() else q.toString().replace('.', ',')
