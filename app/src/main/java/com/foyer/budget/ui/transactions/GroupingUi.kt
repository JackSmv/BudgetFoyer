package com.foyer.budget.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.foyer.budget.R
import com.foyer.budget.data.CategoryKind
import com.foyer.budget.data.TransactionType
import com.foyer.budget.ui.components.CategoryIconBadge
import com.foyer.budget.ui.components.balanceColor
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.components.percent
import com.foyer.budget.ui.components.toColor
import com.foyer.budget.ui.theme.Accent
import com.foyer.budget.ui.theme.Brand
import com.foyer.budget.ui.theme.Positive

/** Indentation of one nesting level. */
val LevelIndent: Dp = 14.dp

val GroupDim.icon: ImageVector
    get() = when (this) {
        GroupDim.KIND -> Icons.Outlined.Layers
        GroupDim.CATEGORY -> Icons.Outlined.Category
        GroupDim.DAY -> Icons.Outlined.CalendarMonth
    }

/** Kind and category groups fold; day groups are only separators. */
val OperationGroup.collapsible get() = dim != GroupDim.DAY

/** Color identifying a group: the category's own color, a theme role for a charge kind. */
@Composable
fun OperationGroup.color(): Color = when (dim) {
    GroupDim.CATEGORY -> colorArgb.toColor()
    GroupDim.KIND -> when (kind) {
        CategoryKind.FIXED -> Brand
        CategoryKind.VARIABLE -> Accent
        CategoryKind.INCOME -> Positive
        null -> MaterialTheme.colorScheme.outline
    }
    GroupDim.DAY -> MaterialTheme.colorScheme.primary
}

/** "21 opération(s) · 46 % des dépenses", or "· 33 % de Charges fixes" inside another group. */
@Composable
fun OperationGroup.caption(parent: OperationGroup?): String {
    val share = percent(amountCents, shareBaseCents)
    val shareText = when {
        parent != null -> stringResource(R.string.share_of_group, share, parent.title)
        type == TransactionType.INCOME -> stringResource(R.string.share_of_income, share)
        else -> stringResource(R.string.share_of_expenses, share)
    }
    return stringResource(R.string.group_operations, items.size) + " · " + shareText
}

/** Short summary of the grouping, shown on the chip that opens the sheet. */
@Composable
fun groupingSummary(dims: List<GroupDim>): String =
    stringResource(R.string.group_chip, dims.joinToString(" › ") { it.shortLabel })

/**
 * Shifts [content] right under its [ancestors], drawing one continuous guide line per level (like a
 * tree): colored for a charge kind or a category, neutral for a day.
 */
@Composable
fun Nested(ancestors: List<OperationGroup>, content: @Composable () -> Unit) {
    if (ancestors.isEmpty()) return content()
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Spacer(Modifier.width(18.dp))
        ancestors.forEach { a ->
            val c = if (a.dim == GroupDim.DAY) MaterialTheme.colorScheme.outlineVariant else a.color().copy(alpha = 0.55f)
            Box(Modifier.width(3.dp).fillMaxHeight().background(c))
            Spacer(Modifier.width(LevelIndent - 3.dp))
        }
        Box(Modifier.weight(1f)) { content() }
    }
}

/** Chevron telling whether a group is open. */
@Composable
private fun Chevron(expanded: Boolean) = Icon(
    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
    stringResource(if (expanded) R.string.collapse else R.string.expand),
    tint = MaterialTheme.colorScheme.onSurfaceVariant,
)

/**
 * Outermost kind or category group: banner tinted with its color, separated from the previous group
 * by a gap and a line. Tapping it opens or folds the group.
 */
@Composable
fun BannerGroupHeader(g: OperationGroup, caption: String, first: Boolean, expanded: Boolean?, onToggle: () -> Unit) {
    val color = g.color()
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
                .clickable(enabled = expanded != null, onClick = onToggle)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(4.dp).height(32.dp).clip(MaterialTheme.shapes.small).background(color))
            Spacer(Modifier.width(8.dp))
            if (g.dim == GroupDim.CATEGORY) CategoryIconBadge(g.icon, color, 30.dp)
            else Box(Modifier.size(30.dp).clip(CircleShape).background(color.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                Icon(g.dim.icon, null, Modifier.size(18.dp), tint = color)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(g.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(formatMoney(g.totalCents, signed = true), style = MaterialTheme.typography.titleSmall, color = balanceColor(g.totalCents), fontWeight = FontWeight.SemiBold)
            if (expanded != null) Chevron(expanded)
        }
    }
}

/** Header of a day, or of a category nested in a charge kind; [expanded] null: not foldable. */
@Composable
fun GroupHeader(
    title: String,
    totalCents: Long,
    caption: String? = null,
    color: Color? = null,
    icon: String? = null,
    expanded: Boolean? = null,
    onToggle: () -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = expanded != null, onClick = onToggle)
            .padding(start = 20.dp, end = if (expanded != null) 12.dp else 20.dp, top = 14.dp, bottom = 2.dp),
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
        if (expanded != null) Chevron(expanded)
    }
}

/**
 * Sheet choosing the grouping levels. Changes apply at once (the list behind updates) and a preview
 * built from the displayed operations shows how they nest.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupingSheet(
    selected: List<GroupDim>,
    groups: List<OperationGroup>,
    dayLabel: (OperationGroup) -> String,
    onToggle: (GroupDim) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 12.dp).navigationBarsPadding(),
        ) {
            Text(stringResource(R.string.grouping_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(R.string.grouping_subtitle), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
            GroupDim.entries.forEach { d ->
                val order = selected.indexOf(d)
                // The only remaining level cannot be turned off.
                LevelRow(d, order.takeIf { it >= 0 }?.plus(1), locked = selected == listOf(d)) { onToggle(d) }
            }
            Text(
                stringResource(R.string.preview), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
            )
            GroupingPreview(selected, groups, dayLabel)
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (selected != DEFAULT_GROUPING) TextButton(onClick = onReset) { Text(stringResource(R.string.group_by_default)) }
                Spacer(Modifier.width(8.dp))
                Button(onClick = onDismiss) { Text(stringResource(R.string.show_operations)) }
            }
        }
    }
}

/** One level: its order in the nesting (or an empty circle), icon, name, example and switch. */
@Composable
private fun LevelRow(dim: GroupDim, order: Int?, locked: Boolean, onToggle: () -> Unit) {
    val on = order != null
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .clickable(enabled = !locked, onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .then(
                    if (on) Modifier.background(MaterialTheme.colorScheme.primary)
                    else Modifier.border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (order != null) Text("$order", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Icon(dim.icon, null, tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(dim.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(stringResource(dim.exampleRes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = on, onCheckedChange = { onToggle() }, enabled = !locked)
    }
}

/** First branch of the real tree (group › sub-group › operation) and how many groups follow. */
@Composable
private fun GroupingPreview(selected: List<GroupDim>, groups: List<OperationGroup>, dayLabel: (OperationGroup) -> String) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .padding(12.dp),
    ) {
        if (groups.isEmpty()) {
            Text(
                stringResource(R.string.preview_empty),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        var level: List<OperationGroup> = groups
        var depth = 0
        while (level.isNotEmpty()) {
            val g = level.first()
            PreviewLine(depth, g.dim.icon, g.color(), if (g.dim == GroupDim.DAY) dayLabel(g) else g.title, g.totalCents)
            if (g.children.isEmpty()) {
                g.items.firstOrNull()?.let { PreviewLine(depth + 1, Icons.Outlined.ReceiptLong, MaterialTheme.colorScheme.onSurfaceVariant, it.title, it.signedCents, light = true) }
            }
            level = g.children
            depth++
        }
        val others = groups.size - 1
        if (others > 0) {
            Text(
                stringResource(R.string.preview_more, others, selected.first().label.lowercase()),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun PreviewLine(depth: Int, icon: ImageVector, color: Color, text: String, cents: Long, light: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(start = LevelIndent * depth, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        if (depth > 0) Text("└ ", color = MaterialTheme.colorScheme.outline, style = MaterialTheme.typography.bodyMedium)
        Icon(icon, null, Modifier.size(18.dp), tint = color)
        Spacer(Modifier.width(8.dp))
        Text(
            text, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (light) FontWeight.Normal else FontWeight.Medium,
            color = if (light) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        Text(formatMoney(cents, signed = true), style = MaterialTheme.typography.bodySmall, color = balanceColor(cents))
    }
}
