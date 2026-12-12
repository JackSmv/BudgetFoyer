package com.foyer.budget.ui.budgets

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
import com.foyer.budget.ui.theme.DustyBlue
import com.foyer.budget.ui.theme.DustyBlueDeep
import com.foyer.budget.ui.theme.Mustard
import com.foyer.budget.ui.theme.Negative
import kotlinx.coroutines.launch

@Composable
fun BudgetsScreen(viewModel: BudgetsViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val s = state.summary
    var editing by remember { mutableStateOf<SubLine?>(null) }
    var expanded by rememberSaveable { mutableStateOf(setOf<Long>()) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val report: (Int) -> Unit = { n ->
        scope.launch {
            snackbar.showSnackbar(if (n == 0) "Aucun budget à reprendre du mois précédent" else "$n budget(s) repris du mois précédent")
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader("Budgets", "Plafonds mensuels par intitulé")
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                item { MonthSelector(state.month, viewModel::selectMonth) }
                item { BudgetOverviewCard(s) }
                item {
                    Button(
                        onClick = { viewModel.copyAll(report) },
                        enabled = state.previous.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = DustyBlueDeep),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Reprendre tous les budgets du mois précédent")
                    }
                }
                CategoryKind.expenseKinds.forEach { kind ->
                    val lines = s.expenseLines.filter { it.kind == kind && it.category != null }
                    if (lines.isEmpty()) return@forEach
                    item(key = "k$kind") {
                        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp)) {
                            Text(kind.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            Text(
                                formatMoney(lines.sumOf { it.budgetCents ?: 0 }),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(lines, key = { "c${it.category!!.id}" }) { line ->
                        val id = line.category!!.id
                        CategoryBudgetCard(
                            line = line,
                            previous = state.previous,
                            expanded = id in expanded,
                            onToggle = { expanded = if (id in expanded) expanded - id else expanded + id },
                            onCopyCategory = { viewModel.copyCategory(id, report) },
                            onCopySub = { subId -> viewModel.copySub(subId, report) },
                            onEditSub = { editing = it },
                        )
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    editing?.let { sub ->
        val subId = sub.sub?.id ?: return@let
        var text by remember(sub) { mutableStateOf(sub.budgetCents?.let(::centsToInput) ?: "") }
        var description by remember(sub) { mutableStateOf(sub.budget?.description ?: "") }
        val versions = remember(sub) { parseConflictVersions(sub.budget?.conflictDetails) }
        var resolved by remember(sub) { mutableStateOf(false) }
        val prev = state.previous[subId]
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Budget « ${sub.name} »") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (versions.isNotEmpty()) {
                        ConflictCard(
                            count = sub.budget?.conflictCount ?: 0,
                            versions = versions,
                            resolved = resolved,
                            mergedAmountCents = sub.budgetCents,
                            amountLabel = "Plafond",
                            onKeep = { v ->
                                v.amountCents?.let { text = centsToInput(it) }
                                description = v.description
                                resolved = true
                            },
                            onMarkResolved = { resolved = true },
                            outerPadding = false,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Text("Dépensé ce mois : ${formatMoney(sub.spentCents)}", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = text,
                        onValueChange = { v -> text = v.filter { it.isDigit() || it == ',' || it == '.' } },
                        label = { Text("Plafond mensuel (vide = aucun)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description (facultatif)") },
                        minLines = 2,
                        maxLines = 5,
                    )
                    if (prev != null) {
                        Spacer(Modifier.height(8.dp))
                        AssistChip(
                            onClick = { text = centsToInput(prev) },
                            label = { Text("Mois précédent : ${formatMoney(prev)}") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setLimit(subId, parseMoneyToCents(text), description)
                    editing = null
                }) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Annuler") } },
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
) {
    val color = line.colorArgb.toColor()
    val hasPrevious = line.subs.any { it.sub != null && previous.containsKey(it.sub.id) }
    SectionCard {
        Row(Modifier.fillMaxWidth().clickable(onClick = onToggle), verticalAlignment = Alignment.CenterVertically) {
            CategoryAvatar(line.name, color, icon = line.icon)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(line.name, style = MaterialTheme.typography.titleSmall)
                val outside = line.totalCents - line.budgetedSpentCents
                Text(
                    line.budgetCents?.let { "${formatMoney(line.budgetedSpentCents)} / ${formatMoney(it)}" }
                        ?: "${formatMoney(line.totalCents)} · sans budget",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (line.budgetCents != null && line.budgetedSpentCents > line.budgetCents) Negative else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (line.budgetCents != null && outside > 0) {
                    Text(
                        "+ ${formatMoney(outside)} hors budget",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onCopyCategory, enabled = hasPrevious) {
                Icon(
                    Icons.Outlined.ContentCopy,
                    "Reprendre les budgets de ${line.name} du mois précédent",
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
                    Text("Ajoutez des sous-catégories dans les réglages pour définir un budget.", style = MaterialTheme.typography.bodySmall)
                }
                line.subs.forEach { sub ->
                    HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    SubBudgetRow(sub, sub.sub?.id?.let(previous::get), line.subColor(sub), line.icon, onCopy = { sub.sub?.let { onCopySub(it.id) } }, onClick = { onEditSub(sub) })
                }
            }
        }
    }
}

@Composable
private fun SubBudgetRow(sub: SubLine, previous: Long?, color: androidx.compose.ui.graphics.Color, icon: String, onCopy: () -> Unit, onClick: () -> Unit) {
    val editable = sub.sub != null
    // Épargne budgétée : le budget est alloué en entier, ses dépenses sont suivies sur le solde de l'épargne.
    val isFund = sub.sub?.isSavings == true
    Column(
        Modifier.fillMaxWidth().then(if (editable) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryIconDot(icon, color, 16.dp)
                    Text(sub.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    ConflictTag(sub.budget?.conflictCount ?: 0)
                }
                sub.budget?.description?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    when {
                        isFund && sub.budgetCents != null -> "${formatMoney(sub.budgetCents)} alloués à l'épargne (déduits du solde du mois)"
                        sub.budgetCents != null -> "${formatMoney(sub.spentCents)} / ${formatMoney(sub.budgetCents)}"
                        previous != null -> "${formatMoney(sub.spentCents)} · mois précédent : ${formatMoney(previous)}"
                        else -> "${formatMoney(sub.spentCents)} · touchez pour fixer un plafond"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (previous != null && previous != sub.budgetCents) {
                TextButton(onClick = onCopy) {
                    Icon(Icons.Outlined.ContentCopy, null, Modifier.padding(end = 4.dp).size(18.dp))
                    Text("Reprendre")
                }
            }
        }
        sub.budgetCents?.takeIf { !isFund }?.let { b ->
            Spacer(Modifier.height(6.dp))
            BudgetProgress(sub.spentCents, b, color, compact = true)
        }
    }
}

@Composable
private fun BudgetProgress(spent: Long, budget: Long, color: androidx.compose.ui.graphics.Color, compact: Boolean = false) {
    val ratio = if (budget > 0) spent.toFloat() / budget else 0f
    val over = spent > budget
    ProgressTrack(ratio, if (over) Negative else if (ratio > 0.85f) Mustard else if (compact) color else DustyBlue, height = if (compact) 6.dp else 8.dp)
    Text(
        if (over) "Dépassé de ${formatMoney(spent - budget)}" else "Reste ${formatMoney(budget - spent)}",
        style = MaterialTheme.typography.labelSmall,
        color = if (over) Negative else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 3.dp),
    )
}
