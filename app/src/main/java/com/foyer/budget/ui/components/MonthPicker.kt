package com.foyer.budget.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.foyer.budget.R
import com.foyer.budget.i18n.L10n
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle

/**
 * Dialog to jump straight to any month: a year switcher and the 12 months of that year.
 * The displayed month is filled, the current month is outlined.
 */
@Composable
fun MonthPickerDialog(selected: YearMonth, onPick: (YearMonth) -> Unit, onDismiss: () -> Unit) {
    val today = YearMonth.now()
    var year by rememberSaveable { mutableIntStateOf(selected.year) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_month)) },
        text = {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { year-- }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_year))
                    }
                    Text(
                        year.toString(), Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
                    )
                    IconButton(onClick = { year++ }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_year))
                    }
                }
                Month.entries.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { m ->
                            val ym = YearMonth.of(year, m)
                            MonthCell(
                                label = m.getDisplayName(TextStyle.SHORT_STANDALONE, L10n.locale)
                                    .removeSuffix(".").replaceFirstChar { it.titlecase(L10n.locale) },
                                isSelected = ym == selected,
                                isCurrent = ym == today,
                                modifier = Modifier.weight(1f),
                            ) { onPick(ym) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(today) }) { Text(stringResource(R.string.this_month)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun MonthCell(label: String, isSelected: Boolean, isCurrent: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .height(44.dp)
            .clip(shape)
            .background(if (isSelected) scheme.primary else scheme.surfaceVariant.copy(alpha = 0.5f))
            .then(if (isCurrent && !isSelected) Modifier.border(BorderStroke(2.dp, scheme.primary), shape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (isSelected) scheme.onPrimary else scheme.onSurface,
            fontWeight = if (isSelected || isCurrent) FontWeight.Bold else FontWeight.Normal,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
