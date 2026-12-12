package com.foyer.budget.ui.transactions

import com.foyer.budget.ui.components.InfoHint
import com.foyer.budget.ui.components.CategoryIconDot
import com.foyer.budget.ui.components.CategoryIconBadge
import com.foyer.budget.data.SubCategory
import com.foyer.budget.data.Category
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenuBox
import com.foyer.budget.ui.components.subCategoryColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material3.AlertDialog
import com.foyer.budget.ui.theme.Negative
import com.foyer.budget.ui.components.ConflictCard
import androidx.compose.foundation.BorderStroke
import com.foyer.budget.ui.components.SettingsAction
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.foyer.budget.data.CategoryKind
import com.foyer.budget.data.TransactionType
import com.foyer.budget.ui.AppViewModelProvider
import com.foyer.budget.ui.components.ColorDot
import com.foyer.budget.ui.components.MoneySettings
import com.foyer.budget.ui.components.SectionCard
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.components.label
import com.foyer.budget.ui.components.toColor
import com.foyer.budget.ui.theme.DustyBlueDeep
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditTransactionScreen(
    onDone: () -> Unit,
    viewModel: EditTransactionViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val alert by viewModel.alert.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val isExpense = form.type == TransactionType.EXPENSE
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    )

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            windowInsets = WindowInsets(0.dp),
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            title = {
                Text(
                    when {
                        form.isNew -> "Nouvelle opération"
                        form.draft -> "Brouillon"
                        else -> "Modifier l'opération"
                    }
                )
            },
            navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") } },
            actions = {
                if (!form.isNew) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, "Supprimer") }
                SettingsAction()
            },
        )

        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            val versions = remember(form.id, form.syncRev) { viewModel.conflictVersions }
            if (versions.isNotEmpty() || form.conflictCount > 0) {
                ConflictCard(
                    count = form.conflictCount,
                    versions = versions,
                    resolved = form.conflictCount == 0,
                    mergedAmountCents = versions.mapNotNull { it.amountCents }.takeIf { it.isNotEmpty() }?.sum(),
                    onKeep = viewModel::keepVersion,
                    onMarkResolved = viewModel::markResolved,
                )
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                listOf(TransactionType.EXPENSE to "Dépense", TransactionType.INCOME to "Revenu")
                    .forEachIndexed { i, (type, label) ->
                        SegmentedButton(
                            selected = form.type == type,
                            onClick = { viewModel.setType(type) },
                            shape = SegmentedButtonDefaults.itemShape(i, 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.secondary,
                                activeContentColor = DustyBlueDeep,
                            ),
                        ) { Text(label) }
                    }
            }

            SectionCard {
                OutlinedTextField(
                    value = form.amount,
                    onValueChange = { v -> viewModel.update { it.copy(amount = v.filter { c -> c.isDigit() || c == ',' || c == '.' }) } },
                    label = { Text("Montant") },
                    suffix = { Text(if (MoneySettings.currencyCode == "MGA") "Ar" else MoneySettings.currencyCode) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = form.amount.isNotEmpty() && !form.isValid,
                    modifier = Modifier.fillMaxWidth(),
                )
                form.amountCents?.takeIf { it > 0 }?.let {
                    Text(formatMoney(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, start = 4.dp))
                }
                OutlinedTextField(
                    value = form.note,
                    onValueChange = { v -> viewModel.update { it.copy(note = v) } },
                    label = { Text("Description (facultatif)") },
                    minLines = 2,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }

            SectionCard(title = if (isExpense) "Type de charge et intitulé" else "Intitulé") {
                val kind = if (!isExpense) CategoryKind.INCOME
                    else form.expenseKind ?: catalog.category(form.categoryId)?.kind ?: CategoryKind.FIXED
                if (isExpense) {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                        CategoryKind.expenseKinds.forEachIndexed { i, k ->
                            SegmentedButton(
                                selected = kind == k,
                                onClick = { viewModel.selectKind(k) },
                                shape = SegmentedButtonDefaults.itemShape(i, 2),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = MaterialTheme.colorScheme.primary,
                                    activeContentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) { Text(k.label) }
                        }
                    }
                }
                SubCategoryDropdown(
                    categories = catalog.ofKind(kind),
                    subsOf = catalog::subsOf,
                    selectedCategoryId = form.categoryId,
                    selectedSubId = form.subCategoryId,
                    onSelectSub = viewModel::selectSub,
                    onSelectCategory = viewModel::selectCategory,
                )
            }

            SectionCard(title = "Date et mois budgétaire") {
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.CalendarMonth, null)
                    Spacer(Modifier.width(8.dp))
                    Text(form.date.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE)))
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(if (form.nextMonth) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.HourglassBottom, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(Modifier.width(10.dp))
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (isExpense) "Déjà consommé" else "Salaire anticipé",
                            fontWeight = FontWeight.SemiBold,
                        )
                        InfoHint(
                            if (isExpense) "Dépense payée avec le salaire du mois suivant : elle sera déduite de ce salaire."
                            else "Revenu reçu en avance, destiné au budget du mois suivant.",
                            title = if (isExpense) "Déjà consommé" else "Salaire anticipé",
                        )
                    }
                    Switch(checked = form.nextMonth, onCheckedChange = { v -> viewModel.update { it.copy(nextMonth = v) } })
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Imputé sur le budget de : ${form.budgetMonth.label()}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (isExpense && !form.nextMonth && form.date.dayOfMonth >= viewModel.payday) {
                    Text(
                        "Le salaire est arrivé ? Si cette dépense puise dans le salaire du mois prochain, activez « Déjà consommé ».",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            if (members.isNotEmpty()) {
                SectionCard(title = if (isExpense) "Payé par" else "Reçu par") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        members.forEach { m ->
                            FilterChip(
                                selected = form.memberId == m.id,
                                onClick = { viewModel.update { it.copy(memberId = if (it.memberId == m.id) null else m.id) } },
                                label = { Text(m.name) },
                                colors = chipColors,
                            )
                        }
                    }
                }
            }

            if (form.canBeDraft) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfoHint(
                        "Un brouillon reste visible dans Opérations mais n'entre ni dans les totaux ni dans les budgets " +
                            "tant qu'il n'est pas comptabilisé.",
                        title = "Brouillon",
                    )
                    OutlinedButton(
                        onClick = { viewModel.save(onDone, asDraft = true) },
                        enabled = form.isValid,
                        modifier = Modifier.weight(1f).height(52.dp),
                    ) {
                        Icon(Icons.Outlined.EditNote, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Brouillon", style = MaterialTheme.typography.titleSmall)
                    }
                    Button(
                        onClick = { viewModel.save(onDone) },
                        enabled = form.isValid,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.weight(1f).height(52.dp),
                    ) {
                        Icon(Icons.Outlined.TaskAlt, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Comptabiliser", style = MaterialTheme.typography.titleSmall)
                    }
                }
            } else {
                Button(
                    onClick = { viewModel.save(onDone) },
                    enabled = form.isValid,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).height(52.dp),
                ) { Text("Enregistrer", style = MaterialTheme.typography.titleMedium) }
            }
            if (!form.isNew) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Negative),
                    border = BorderStroke(1.dp, Negative.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(48.dp),
                ) {
                    Icon(Icons.Outlined.Delete, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (form.draft) "Supprimer le brouillon" else "Supprimer l'opération")
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = form.date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        val date = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        viewModel.update { it.copy(date = date) }
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Annuler") } },
        ) { DatePicker(pickerState) }
    }

    alert?.let { a ->
        BudgetAlertDialog(
            alert = a,
            onConfirm = { viewModel.save(onDone, force = true) },
            onDismiss = viewModel::dismissAlert,
            confirmLabel = if (form.canBeDraft) "Comptabiliser quand même" else "Enregistrer quand même",
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Supprimer cette opération ?") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; viewModel.delete(onDone) }) { Text("Supprimer") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annuler") } },
        )
    }
}

/**
 * Sub-category dropdown: grouped under their category (icon and color), with type-to-search.
 * Choosing a sub-category also selects its category; a category without sub-categories is chosen as is.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubCategoryDropdown(
    categories: List<Category>,
    subsOf: (Long) -> List<SubCategory>,
    selectedCategoryId: Long?,
    selectedSubId: Long?,
    onSelectSub: (SubCategory) -> Unit,
    onSelectCategory: (Long) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId }
    val selectedSubs = selectedCategory?.let { subsOf(it.id) }.orEmpty()
    val selectedIndex = selectedSubs.indexOfFirst { it.id == selectedSubId }
    val selectedSub = selectedSubs.getOrNull(selectedIndex)
    val display = when {
        selectedSub != null -> selectedSub.name
        selectedCategory != null -> "${selectedCategory.name} (sans intitulé)"
        else -> ""
    }
    val q = normalizeSearch(query)

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it; if (!it) query = "" },
        modifier = Modifier.padding(top = 8.dp),
    ) {
        OutlinedTextField(
            value = if (expanded) query else display,
            onValueChange = { query = it; expanded = true },
            label = { Text("Intitulé") },
            placeholder = { Text(if (expanded) "Rechercher…" else "Choisir un intitulé") },
            supportingText = selectedCategory?.takeIf { !expanded }?.let { c -> { Text("Catégorie : ${c.name}") } },
            leadingIcon = selectedCategory?.takeIf { !expanded }?.let { c ->
                { CategoryIconBadge(c.icon, subCategoryColor(c.colorArgb, selectedIndex.coerceAtLeast(0))) }
            },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false; query = "" }) {
            var shown = 0
            categories.forEach { c ->
                val subs = subsOf(c.id).withIndex().filter { (_, sc) ->
                    q.isEmpty() || normalizeSearch(sc.name).contains(q) || normalizeSearch(c.name).contains(q)
                }
                val categoryMatches = q.isEmpty() || normalizeSearch(c.name).contains(q)
                if (subs.isEmpty() && !(subsOf(c.id).isEmpty() && categoryMatches)) return@forEach
                // Category header.
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryIconDot(c.icon, c.colorArgb.toColor(), 16.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(c.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                if (subs.isEmpty()) {
                    shown++
                    DropdownMenuItem(
                        text = { Text(c.name) },
                        leadingIcon = { CategoryIconBadge(c.icon, c.colorArgb.toColor()) },
                        trailingIcon = if (selectedCategoryId == c.id && selectedSubId == null) ({ Icon(Icons.Outlined.Check, null) }) else null,
                        onClick = {
                            if (!(selectedCategoryId == c.id && selectedSubId == null)) onSelectCategory(c.id)
                            expanded = false; query = ""
                        },
                    )
                }
                subs.forEach { (i, sc) ->
                    shown++
                    DropdownMenuItem(
                        text = { Text(sc.name) },
                        leadingIcon = { CategoryIconBadge(c.icon, subCategoryColor(c.colorArgb, i)) },
                        trailingIcon = if (sc.id == selectedSubId) ({ Icon(Icons.Outlined.Check, null) }) else null,
                        onClick = {
                            if (sc.id != selectedSubId) onSelectSub(sc)
                            expanded = false; query = ""
                        },
                        contentPadding = PaddingValues(start = 20.dp, end = 12.dp),
                    )
                }
            }
            if (shown == 0) {
                Text(
                    "Aucun intitulé ne correspond.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}
