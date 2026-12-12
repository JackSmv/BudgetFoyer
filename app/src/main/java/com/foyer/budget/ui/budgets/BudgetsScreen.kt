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
import com.foyer.budget.ui.components.budgetUsageColor
import com.foyer.budget.ui.theme.DustyBlue
import com.foyer.budget.ui.theme.DustyBlueDeep
import com.foyer.budget.ui.theme.Mustard
import com.foyer.budget.ui.theme.Negative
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

/** Tri alphabétique français (accents et majuscules ignorés). */
private val frenchCollator: Collator = Collator.getInstance(Locale.FRANCE).apply { strength = Collator.PRIMARY }
private val frenchOrder: Comparator<String> = Comparator { a, b -> frenchCollator.compare(a, b) }

@Composable
fun BudgetsScreen(
    /** Ouvre une nouvelle opération préremplie : intitulé et montant proposé (reste de l'allocation). */
    onNewOperation: (subId: Long, amountCents: Long?) -> Unit,
    viewModel: BudgetsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val s = state.summary
    var editing by remember { mutableStateOf<SubLine?>(null) }
    var sending by remember { mutableStateOf<SubLine?>(null) }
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
                            onAdjustSub = { sub -> sub.sub?.let { onNewOperation(it.id, sub.remainingCents) } },
                            onSendSub = { sending = it },
                        )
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
            title = { Text("Envoyer vers les opérations ?") },
            text = {
                Column {
                    Text(
                        "Une dépense « ${line.name} » de ${formatMoney(amount)} sera comptabilisée sur ${state.month.label()}.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (line.spentCents > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "C'est le reste de l'allocation : ${formatMoney(line.spentCents)} déjà dépensés sur ${formatMoney(line.budgetCents ?: 0)}.",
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
                    scope.launch { snackbar.showSnackbar("${formatMoney(amount)} envoyés dans les opérations") }
                }) { Text("Envoyer") }
            },
            dismissButton = { TextButton(onClick = { sending = null }) { Text("Annuler") } },
        )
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
    onAdjustSub: (SubLine) -> Unit,
    onSendSub: (SubLine) -> Unit,
) {
    val color = line.colorArgb.toColor()
    val hasPrevious = line.subs.any { it.sub != null && previous.containsKey(it.sub.id) }
    val over = line.subs.any { it.isOverBudget } || (line.budgetCents != null && line.budgetedSpentCents > line.budgetCents)
    SectionCard(border = if (over) BorderStroke(2.dp, Negative) else null) {
        // En-tête teinté de la couleur de la catégorie, avec un liseré, pour bien distinguer les catégories.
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
                // Allouées d'abord, puis non allouées, chacune par ordre alphabétique (« Non précisé » en dernier).
                // Au-delà de 3 intitulés, les non allouées sont repliées.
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
                    UnallocatedToggle(showUnallocated, unallocated.size) { showUnallocated = !showUnallocated }
                }
                allocated.forEach { row(it) }
                if (!collapsible) unallocated.forEach { row(it) }
                else {
                    // Bouton juste après les allouées, et répété en fin de liste quand elle est dépliée.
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

/** Affiche ou masque les sous-catégories non allouées d'une catégorie. */
@Composable
private fun UnallocatedToggle(shown: Boolean, count: Int, onToggle: () -> Unit) {
    TextButton(onClick = onToggle) {
        Icon(if (shown) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(if (shown) "Masquer les sous-catégories non allouées" else "Afficher $count sous-catégorie(s) non allouée(s)")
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
    // Épargne budgétée : le budget est alloué en entier, ses dépenses sont suivies sur le solde de l'épargne.
    val isFund = sub.sub?.isSavings == true
    val over = sub.isOverBudget
    // Envoi direct ou ajusté : seulement s'il reste une allocation (et pas pour une épargne, déjà allouée).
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
        if (editable) {
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SubAction(Icons.Outlined.Tune, "Allocation", onClick)
                SubAction(Icons.Outlined.EditNote, "Modifier", onAdjust, enabled = canSend)
                SubAction(Icons.AutoMirrored.Outlined.Send, "Tout envoyer", onSend, enabled = canSend)
            }
        }
    }
}

/** Petit bouton d'action d'un intitulé (allocation, saisie ajustée, envoi direct). */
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
        if (over) "Dépassé de ${formatMoney(spent - budget)}" else "Reste ${formatMoney(budget - spent)}",
        style = MaterialTheme.typography.labelSmall,
        color = if (over) Negative else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 3.dp),
    )
}
