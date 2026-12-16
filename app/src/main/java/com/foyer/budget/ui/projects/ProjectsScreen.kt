package com.foyer.budget.ui.projects

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.foyer.budget.R
import com.foyer.budget.data.ProjectEntry
import com.foyer.budget.data.ProjectEntryType
import com.foyer.budget.data.ProjectSource
import com.foyer.budget.data.ProjectSummary
import com.foyer.budget.ui.AppViewModelProvider
import com.foyer.budget.ui.budgets.shortLabel
import com.foyer.budget.ui.components.EmptyState
import com.foyer.budget.ui.components.InfoHint
import com.foyer.budget.ui.components.ProgressTrack
import com.foyer.budget.ui.components.SavingsColor
import com.foyer.budget.ui.components.SectionCard
import com.foyer.budget.ui.components.SettingsAction
import com.foyer.budget.ui.components.SplitBar
import com.foyer.budget.ui.components.Tag
import com.foyer.budget.ui.components.balanceColor
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.components.percent
import com.foyer.budget.ui.components.subCategoryColor
import com.foyer.budget.ui.due.DueBellAction
import com.foyer.budget.ui.theme.Brand
import com.foyer.budget.ui.theme.Negative
import com.foyer.budget.ui.theme.Positive

/** Top bar of the project pages: back, title with an optional "i", the page's actions, due dates and Settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProjectsTopBar(
    title: String,
    onBack: () -> Unit,
    info: String? = null,
    /** Bell and Settings buttons (left out where the page's own actions need the room). */
    withAppActions: Boolean = true,
    actions: @Composable () -> Unit = {},
) {
    TopAppBar(
        windowInsets = WindowInsets(0.dp),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (info != null) InfoHint(info, title = title)
            }
        },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
        actions = {
            actions()
            if (withAppActions) {
                DueBellAction()
                SettingsAction()
            }
        },
    )
}

// ---------------------------------------------------------------- List

/** Projects page: every project with its funding and spending progress; finished ones are folded away. */
@Composable
fun ProjectsScreen(
    onBack: () -> Unit,
    onOpen: (Long) -> Unit,
    viewModel: ProjectsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var showClosed by rememberSaveable { mutableStateOf(false) }
    val open = projects.orEmpty().filterNot { it.project.closed }
    val closed = projects.orEmpty().filter { it.project.closed }

    Column(Modifier.fillMaxSize()) {
        ProjectsTopBar(stringResource(R.string.projects), onBack, info = stringResource(R.string.projects_help))
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Button(
                    onClick = { creating = true },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                ) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.new_project))
                }
            }
            if (projects != null && open.isEmpty()) {
                item { EmptyState(stringResource(if (closed.isEmpty()) R.string.no_projects else R.string.no_open_projects)) }
            }
            items(open, key = { it.project.id }) { s -> ProjectCard(s) { onOpen(s.project.id) } }
            if (closed.isNotEmpty()) {
                item {
                    TextButton(onClick = { showClosed = !showClosed }, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Icon(if (showClosed) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.closed_projects, closed.size))
                    }
                }
                if (showClosed) items(closed, key = { it.project.id }) { s -> ProjectCard(s) { onOpen(s.project.id) } }
            }
        }
    }

    if (creating) {
        ProjectDialog(
            project = null,
            onDismiss = { creating = false },
            onSave = { p ->
                creating = false
                viewModel.saveProject(p) { id -> onOpen(id) }
            },
        )
    }
}

@Composable
private fun ProjectCard(s: ProjectSummary, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(projectIcon(s.project.icon), Brand, 40)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.project.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.project_target_value, formatMoney(s.project.targetCents)),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (s.project.closed) Tag(stringResource(R.string.project_closed_tag))
                Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            ProgressLine(stringResource(R.string.project_funded), s.fundedCents, s.project.targetCents, Positive)
            Spacer(Modifier.height(8.dp))
            ProgressLine(stringResource(R.string.project_spent), s.spentCents, s.project.targetCents, Brand)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.project_available), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(
                    formatMoney(s.availableCents), style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold, color = balanceColor(s.availableCents),
                )
            }
        }
    }
}

/** "Funded   3 000 000 Ar · 60 %" over a progress bar towards the target. */
@Composable
private fun ProgressLine(label: String, cents: Long, targetCents: Long, color: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(formatMoney(cents), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        if (targetCents > 0) {
            Text(
                "  " + stringResource(R.string.percent_value, percent(cents, targetCents)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Spacer(Modifier.height(4.dp))
    ProgressTrack(if (targetCents > 0) cents.toFloat() / targetCents else 0f, color)
}

@Composable
private fun RoundIcon(icon: ImageVector, color: Color, sizeDp: Int) {
    Box(
        Modifier.size(sizeDp.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = color, modifier = Modifier.size((sizeDp * 0.55f).dp)) }
}

// ---------------------------------------------------------------- Detail

private enum class EntryFilter(val labelRes: Int) {
    ALL(R.string.filter_all_movements),
    EXPENSES(R.string.project_expenses),
    FUNDINGS(R.string.project_fundings),
}

/** A project: totals against the target, cumulative funding sources, and its ledger. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectDetailScreen(
    projectId: Long,
    onBack: () -> Unit,
    viewModel: ProjectsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val savings by viewModel.savings.collectAsStateWithLifecycle()
    val otherSources by viewModel.otherSources.collectAsStateWithLifecycle()
    val s = projects?.firstOrNull { it.project.id == projectId }

    var editingProject by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    /** Entry being added (id 0) or edited. */
    var entry by remember { mutableStateOf<ProjectEntry?>(null) }
    var filter by rememberSaveable { mutableStateOf(EntryFilter.ALL) }

    Column(Modifier.fillMaxSize()) {
        // The full project name is the heading of the summary card: the bar keeps a short title.
        ProjectsTopBar(stringResource(R.string.project), onBack, withAppActions = false) {
            if (s != null) {
                IconButton(onClick = { editingProject = true }) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit_project)) }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_actions)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(if (s.project.closed) R.string.reopen_project else R.string.close_project)) },
                            leadingIcon = { Icon(if (s.project.closed) Icons.Outlined.Undo else Icons.Outlined.TaskAlt, null) },
                            onClick = { menu = false; viewModel.setClosed(s.project, !s.project.closed) },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete_project), color = Negative) },
                            leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = Negative) },
                            onClick = { menu = false; confirmDelete = true },
                        )
                    }
                }
            }
        }
        if (s == null) {
            // Deleted (here or on another phone), or not loaded yet.
            if (projects != null) EmptyState(stringResource(R.string.project_not_found))
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { ProjectTotalsCard(s) }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { entry = newEntry(s, ProjectEntryType.FUNDING) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Positive, contentColor = Color.White),
                    ) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.add_funding), maxLines = 1)
                    }
                    Button(
                        onClick = { entry = newEntry(s, ProjectEntryType.EXPENSE) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Brand, contentColor = Color.White),
                    ) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.add_project_expense), maxLines = 1)
                    }
                }
            }
            item { SourcesCard(s) }
            item {
                SectionCard(title = stringResource(R.string.project_ledger)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EntryFilter.entries.forEach { f ->
                            FilterChip(
                                selected = filter == f,
                                onClick = { filter = f },
                                label = { Text(stringResource(f.labelRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                                ),
                            )
                        }
                    }
                    val shown = when (filter) {
                        EntryFilter.ALL -> s.entries
                        EntryFilter.EXPENSES -> s.expenses
                        EntryFilter.FUNDINGS -> s.fundings
                    }
                    if (shown.isEmpty()) {
                        EmptyState(stringResource(R.string.no_project_entries))
                    }
                    shown.forEachIndexed { i, e ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        EntryRow(e) { entry = e }
                    }
                }
            }
        }
    }

    if (editingProject && s != null) {
        ProjectDialog(
            project = s.project,
            onDismiss = { editingProject = false },
            onSave = { editingProject = false; viewModel.saveProject(it) },
        )
    }
    if (confirmDelete && s != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_project_title, s.project.name)) },
            text = { Text(stringResource(R.string.delete_project_message, s.entries.size)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteProject(s.project.id)
                    onBack()
                }) { Text(stringResource(R.string.delete), color = Negative) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    entry?.let { e ->
        if (s == null) return@let
        ProjectEntryDialog(
            entry = e,
            summary = s,
            savings = savings,
            otherSources = otherSources,
            onDismiss = { entry = null },
            onSave = { entry = null; viewModel.saveEntry(it) },
            onDelete = { entry = null; viewModel.deleteEntry(e.id) },
        )
    }
}

/** New movement of today; a funding's source is left for the user to choose. */
private fun newEntry(s: ProjectSummary, type: ProjectEntryType) = ProjectEntry(
    projectId = s.project.id,
    type = type,
    amountCents = 0,
    date = java.time.LocalDate.now(),
)

@Composable
private fun ProjectTotalsCard(s: ProjectSummary) {
    SectionCard {
        // Full name (it may wrap), with the explanation at the far right.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(projectIcon(s.project.icon), Brand, 44)
            Spacer(Modifier.width(12.dp))
            Text(s.project.name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            InfoHint(stringResource(R.string.project_summary_help), title = s.project.name)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.project_target), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(formatMoney(s.project.targetCents), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        if (s.project.closed) Tag(stringResource(R.string.project_closed_tag))
        Spacer(Modifier.height(12.dp))
        ProgressLine(stringResource(R.string.project_funded), s.fundedCents, s.project.targetCents, Positive)
        Spacer(Modifier.height(10.dp))
        ProgressLine(stringResource(R.string.project_spent), s.spentCents, s.project.targetCents, Brand)
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        TotalLine(stringResource(R.string.project_available), s.availableCents, balanceColor(s.availableCents), bold = true)
        TotalLine(stringResource(R.string.project_to_fund), s.toFundCents)
        TotalLine(
            stringResource(R.string.project_left_to_spend), s.leftToSpendCents,
            if (s.leftToSpendCents < 0) Negative else Color.Unspecified,
        )
        if (s.leftToSpendCents < 0) {
            Text(
                stringResource(R.string.project_over_target, formatMoney(-s.leftToSpendCents)),
                style = MaterialTheme.typography.bodySmall, color = Negative,
            )
        }
        if (s.project.note.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(s.project.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TotalLine(label: String, cents: Long, color: Color = Color.Unspecified, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.SemiBold else null)
        Text(formatMoney(cents), style = MaterialTheme.typography.bodyMedium, color = color, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}

/** Colors of the sources: shades of the savings green for funds, of the brand color for other sources. */
@Composable
private fun sourceColors(sources: List<ProjectSource>): List<Color> {
    val brand = Brand.toArgb().toLong() and 0xFFFFFFFFL
    var funds = 0
    var others = 0
    return sources.map { src ->
        if (src.savingsSubId != null) subCategoryColor(SavingsColor.toArgb().toLong() and 0xFFFFFFFFL, funds++)
        else subCategoryColor(brand, others++)
    }
}

/** "Funding sources": cumulative amount brought by each fund or other source, and its share. */
@Composable
private fun SourcesCard(s: ProjectSummary) {
    SectionCard(title = stringResource(R.string.funding_sources), info = stringResource(R.string.funding_sources_help)) {
        val sources = s.sources
        if (sources.isEmpty()) {
            Text(stringResource(R.string.no_funding_yet), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@SectionCard
        }
        val colors = sourceColors(sources)
        SplitBar(sources.mapIndexed { i, src -> colors[i] to src.totalCents })
        Spacer(Modifier.height(8.dp))
        sources.forEachIndexed { i, src ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(if (src.savingsSubId != null) Icons.Outlined.Savings else Icons.Outlined.AccountBalanceWallet, colors[i], 32)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        src.name.ifBlank { stringResource(R.string.other_source) },
                        style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(if (src.savingsSubId != null) R.string.source_is_savings else R.string.source_is_other),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (src.savingsSubId != null) SavingsColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatMoney(src.totalCents), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.share_of_funding, percent(src.totalCents, s.fundedCents)),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 6.dp))
        TotalLine(stringResource(R.string.total_funded), s.fundedCents, bold = true)
    }
}

@Composable
private fun EntryRow(e: ProjectEntry, onClick: () -> Unit) {
    val funding = e.type == ProjectEntryType.FUNDING
    val source = e.sourceName.ifBlank { stringResource(R.string.other_source) }
    val title = e.label.ifBlank { if (funding) source else stringResource(R.string.project_expense) }
    val subtitle = listOfNotNull(
        e.date.shortLabel(),
        stringResource(R.string.funding_from, source).takeIf { funding && e.label.isNotBlank() },
    ).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = when {
            !funding -> Icons.Outlined.ShoppingCart
            e.savingsSubId != null -> Icons.Outlined.Savings
            else -> Icons.Outlined.AccountBalanceWallet
        }
        RoundIcon(icon, if (funding) Positive else Brand, 36)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text(
            (if (funding) "+" else "−") + formatMoney(e.amountCents),
            color = if (funding) Positive else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
        )
    }
}
