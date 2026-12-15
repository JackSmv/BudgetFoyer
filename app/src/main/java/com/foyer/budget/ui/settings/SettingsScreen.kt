package com.foyer.budget.ui.settings

import androidx.compose.ui.platform.LocalContext
import android.app.Activity
import com.foyer.budget.i18n.AppLanguage
import com.foyer.budget.i18n.L10n
import com.foyer.budget.ui.theme.AppTheme
import com.foyer.budget.ui.theme.ThemeStore
import com.foyer.budget.R
import androidx.compose.ui.res.stringResource
import com.foyer.budget.ui.components.InfoHint
import com.foyer.budget.ui.components.SavingsTag
import com.foyer.budget.data.TransactionType
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.foyer.budget.ui.components.CategoryIcons
import com.foyer.budget.ui.components.CategoryIconDot
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import com.foyer.budget.ui.components.subCategoryColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.foyer.budget.data.Catalog
import com.foyer.budget.data.Category
import com.foyer.budget.data.CategoryKind
import com.foyer.budget.data.Member
import com.foyer.budget.data.SubCategory
import com.foyer.budget.ui.AppViewModelProvider
import com.foyer.budget.ui.components.CategoryAvatar
import com.foyer.budget.ui.components.CategoryPalette
import com.foyer.budget.ui.components.ColorDot
import com.foyer.budget.ui.components.MoneySettings
import com.foyer.budget.ui.components.SectionCard
import com.foyer.budget.ui.components.SelectorField
import com.foyer.budget.ui.components.toColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val payday by viewModel.payday.collectAsStateWithLifecycle()
    var editCategory by remember { mutableStateOf<Category?>(null) }
    var editSub by remember { mutableStateOf<SubCategory?>(null) }
    var editMember by remember { mutableStateOf<Member?>(null) }
    var expanded by rememberSaveable { mutableStateOf(setOf<Long>()) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            windowInsets = WindowInsets(0.dp),
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            title = { Text(stringResource(R.string.settings)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
        )
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                SyncSection(viewModel) { msg -> scope.launch { snackbar.showSnackbar(msg) } }
            }
            item { LanguageSection() }
            item { ThemeSection() }
            item {
                SectionCard(title = stringResource(R.string.currency)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MoneySettings.choices.forEach { (code, label) ->
                            FilterChip(
                                selected = currency == code,
                                onClick = { viewModel.setCurrency(code) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                                ),
                            )
                        }
                    }
                }
            }
            item {
                SectionCard(
                    title = stringResource(R.string.salary_arrival),
                    info = stringResource(R.string.salary_arrival_help),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.from_day), Modifier.weight(1f))
                        FilledTonalIconButton(onClick = { viewModel.setPayday(payday - 1) }) { Icon(Icons.Outlined.Remove, stringResource(R.string.minus)) }
                        Text("$payday", Modifier.width(44.dp), style = MaterialTheme.typography.titleLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        FilledTonalIconButton(onClick = { viewModel.setPayday(payday + 1) }) { Icon(Icons.Outlined.Add, stringResource(R.string.plus)) }
                    }
                }
            }
            item { RemindersSection(viewModel) { msg -> scope.launch { snackbar.showSnackbar(msg) } } }
            item {
                SectionCard(
                    title = stringResource(R.string.household_members),
                    action = { IconButton(onClick = { editMember = Member(name = "") }) { Icon(Icons.Outlined.Add, stringResource(R.string.add_member)) } },
                ) {
                    if (members.isEmpty()) {
                        Text(stringResource(R.string.add_members_hint), style = MaterialTheme.typography.bodySmall)
                    }
                    members.forEach { m ->
                        Row(
                            Modifier.fillMaxWidth().clickable { editMember = m }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Person, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text(m.name)
                        }
                    }
                }
            }
            CategoryKind.entries.forEach { kind ->
                item(key = kind.name) {
                    SectionCard(
                        title = kind.label,
                        action = {
                            IconButton(onClick = {
                                editCategory = Category(
                                    name = "", kind = kind,
                                    // First free color of the palette.
                                    colorArgb = CategoryPalette.firstOrNull { p -> catalog.categories.none { it.colorArgb == p } }
                                        ?: CategoryPalette[catalog.categories.size % CategoryPalette.size],
                                )
                            }) { Icon(Icons.Outlined.Add, stringResource(R.string.add_category)) }
                        },
                    ) {
                        catalog.ofKind(kind).forEachIndexed { i, c ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            CategoryBlock(
                                category = c,
                                subs = catalog.subsOf(c.id),
                                expanded = c.id in expanded,
                                onToggle = { expanded = if (c.id in expanded) expanded - c.id else expanded + c.id },
                                onEdit = { editCategory = c },
                                onEditSub = { editSub = it },
                                onAddSub = { editSub = SubCategory(categoryId = c.id, name = "") },
                            )
                        }
                    }
                }
            }
        }
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    editCategory?.let { c ->
        CategoryDialog(
            initial = c,
            onDismiss = { editCategory = null },
            usedColors = catalog.categories.filter { it.id != c.id }.groupBy({ it.colorArgb }, { it.name }),
            onSave = { viewModel.saveCategory(it); editCategory = null },
            onDelete = if (c.id != 0L) ({ viewModel.deleteCategory(c); editCategory = null }) else null,
        )
    }
    editSub?.let { s ->
        SubCategoryDialog(
            initial = s,
            catalog = catalog,
            onDismiss = { editSub = null },
            onSave = { viewModel.saveSub(it, s.categoryId); editSub = null },
            onDelete = if (s.id != 0L) ({ viewModel.deleteSub(s); editSub = null }) else null,
        )
    }
    editMember?.let { m ->
        NameDialog(
            title = stringResource(if (m.id == 0L) R.string.new_member else R.string.edit_member),
            label = stringResource(R.string.first_name),
            initial = m.name,
            onDismiss = { editMember = null },
            onSave = { viewModel.saveMember(m.copy(name = it)); editMember = null },
            onDelete = if (m.id != 0L) ({ viewModel.deleteMember(m); editMember = null }) else null,
        )
    }
}

@Composable
private fun CategoryBlock(
    category: Category,
    subs: List<SubCategory>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onEditSub: (SubCategory) -> Unit,
    onAddSub: () -> Unit,
) {
    Column {
        Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CategoryAvatar(category.name, category.colorArgb.toColor(), 36.dp, icon = category.icon)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(category.name, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f, fill = false))
                    if (category.isSavings) {
                        Spacer(Modifier.width(8.dp))
                        SavingsTag()
                    }
                }
                Text(stringResource(R.string.subcategories_n, subs.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (expanded && subs.size > 1) {
                InfoHint(stringResource(R.string.subcategory_icon_help))
            }
            IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit_named, category.name)) }
            Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
        }
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(start = 48.dp, bottom = 6.dp)) {
                subs.forEachIndexed { i, s ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onEditSub(s) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryIconDot(category.icon, subCategoryColor(category.colorArgb, i), 18.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(s.name, style = MaterialTheme.typography.bodyMedium)
                        if (s.isSavings) {
                            Spacer(Modifier.width(8.dp))
                            SavingsTag()
                        }
                    }
                }
                TextButton(onClick = onAddSub) {
                    Icon(Icons.Outlined.Add, null)
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.add_subcategory))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryDialog(
    initial: Category,
    /** Colors already used by other categories (color → names). */
    usedColors: Map<Long, List<String>>,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initial.name) }
    var kind by remember { mutableStateOf(initial.kind) }
    var color by remember { mutableLongStateOf(initial.colorArgb) }
    var icon by remember { mutableStateOf(initial.icon) }
    var isSavings by remember { mutableStateOf(initial.isSavings) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial.id == 0L) R.string.new_category else R.string.edit_category)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true)
                // An expense category can switch between fixed and variable, but cannot become income.
                if (initial.kind != CategoryKind.INCOME) {
                    SingleChoiceSegmentedButtonRow {
                        CategoryKind.expenseKinds.forEachIndexed { i, k ->
                            SegmentedButton(
                                selected = kind == k,
                                onClick = { kind = k },
                                shape = SegmentedButtonDefaults.itemShape(i, 2),
                            ) { Text(stringResource(if (k == CategoryKind.FIXED) R.string.fixed else R.string.variable)) }
                        }
                    }
                    // Savings category: its own section in Budgets, all its sub-categories are savings.
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { isSavings = !isSavings },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = isSavings, onCheckedChange = { isSavings = it })
                        Text(stringResource(R.string.is_savings), fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        InfoHint(stringResource(R.string.category_savings_help), title = stringResource(R.string.savings))
                    }
                    if (isSavings && !initial.isSavings && initial.id != 0L) {
                        Text(
                            stringResource(R.string.category_savings_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(stringResource(R.string.icon_label), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CategoryIcons.forEach { (key, vector) ->
                        val selected = key == icon
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (selected) color.toColor() else color.toColor().copy(alpha = 0.10f))
                                .clickable { icon = key },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(vector, null, tint = if (selected) Color.White else color.toColor(), modifier = Modifier.size(22.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.color_label), Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge)
                    InfoHint(stringResource(R.string.color_dot_help))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (CategoryPalette + listOf(initial.colorArgb).filter { it !in CategoryPalette }).forEach { c ->
                        Box(
                            Modifier
                                .border(if (c == color) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                .padding(3.dp)
                                .clip(CircleShape)
                                .clickable { color = c },
                            contentAlignment = Alignment.Center,
                        ) {
                            ColorDot(c.toColor(), 30.dp)
                            // Color already used by another category: small white dot.
                            if (c in usedColors) Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)))
                        }
                    }
                }
                usedColors[color]?.let { names ->
                    Text(
                        stringResource(R.string.color_used_by, names.joinToString()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (onDelete != null) {
                    Text(
                        stringResource(R.string.delete_category_warning),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onSave(initial.copy(name = name.trim(), kind = kind, colorArgb = color, icon = icon, isSavings = isSavings && initial.kind != CategoryKind.INCOME)) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

@Composable
private fun SubCategoryDialog(
    initial: SubCategory,
    catalog: Catalog,
    onDismiss: () -> Unit,
    onSave: (SubCategory) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initial.name) }
    var categoryId by remember { mutableLongStateOf(initial.categoryId) }
    var isSavings by remember { mutableStateOf(initial.isSavings) }
    val type = catalog.category(initial.categoryId)?.kind?.transactionType
    // In a savings category every sub-category is savings: the box is ticked and locked.
    val savingsCategory = catalog.category(categoryId)?.isSavings == true
    val options = catalog.categories.filter { it.kind.transactionType == type }.map { it.id to it.name }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial.id == 0L) R.string.new_subcategory else R.string.edit_subcategory)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.item)) }, singleLine = true)
                SelectorField(stringResource(R.string.category), categoryId, options, { categoryId = it })
                if (type == TransactionType.EXPENSE) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(enabled = !savingsCategory) { isSavings = !isSavings }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = isSavings || savingsCategory, onCheckedChange = { isSavings = it }, enabled = !savingsCategory)
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.is_savings), fontWeight = FontWeight.Medium)
                            InfoHint(
                                stringResource(R.string.is_savings_help),
                                title = stringResource(R.string.savings),
                            )
                        }
                    }
                    if (savingsCategory) {
                        Text(
                            stringResource(R.string.sub_savings_forced, catalog.category(categoryId)?.name.orEmpty()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (onDelete != null) {
                    Text(
                        stringResource(R.string.delete_subcategory_warning),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onSave(initial.copy(name = name.trim(), categoryId = categoryId, isSavings = (isSavings || savingsCategory) && type == TransactionType.EXPENSE)) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

@Composable
private fun NameDialog(
    title: String,
    label: String,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, label = { Text(label) }, singleLine = true) },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(name.trim()) }) { Text(stringResource(R.string.save)) } },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

/** Theme choice: applied immediately, no restart needed. */
@Composable
private fun ThemeSection() {
    val context = LocalContext.current
    SectionCard(title = stringResource(R.string.theme)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTheme.entries.forEach { theme ->
                FilterChip(
                    selected = ThemeStore.theme == theme,
                    onClick = { ThemeStore.change(context, theme) },
                    label = { Text(stringResource(theme.labelRes)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                )
            }
        }
    }
}

/** Language choice: the screen restarts in the chosen language. */
@Composable
private fun LanguageSection() {
    val activity = LocalContext.current as? Activity
    SectionCard(title = stringResource(R.string.language)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.entries.forEach { lang ->
                FilterChip(
                    selected = L10n.language == lang,
                    onClick = { if (L10n.language != lang && activity != null) L10n.change(activity, lang) },
                    label = { Text(lang.nativeName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                )
            }
        }
    }
}
