package com.foyer.budget.ui.components

import com.foyer.budget.i18n.L10n
import com.foyer.budget.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CallMerge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.foyer.budget.data.ConflictVersion
import com.foyer.budget.ui.theme.Negative
import com.foyer.budget.ui.theme.Positive
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val versionTime get() = DateTimeFormatter.ofPattern(L10n.string(R.string.fmt_version_time), L10n.locale)

/** Color of the "Conflit" badge. */
val ConflictColor = Color(0xFFC0392B)

/** "Conflit" badge ("Conflit ×2" when there were several). */
@Composable
fun ConflictTag(count: Int) {
    if (count <= 0) return
    Tag(if (count > 1) stringResource(R.string.conflict_times, count) else stringResource(R.string.conflict), ConflictColor.copy(alpha = 0.14f), ConflictColor)
}

/**
 * Explains a merged conflict (amounts added up, descriptions combined) and lets the user fix it:
 * keep one of the versions, or keep the current values.
 */
@Composable
fun ConflictCard(
    count: Int,
    versions: List<ConflictVersion>,
    resolved: Boolean,
    mergedAmountCents: Long?,
    onKeep: (ConflictVersion) -> Unit,
    onMarkResolved: () -> Unit,
    modifier: Modifier = Modifier,
    amountLabel: String = L10n.string(R.string.amount),
    /** False inside a dialog, which already has its own margins. */
    outerPadding: Boolean = true,
) {
    if (versions.isEmpty() && !resolved && count == 0) return
    Card(
        modifier = modifier.fillMaxWidth().then(if (outerPadding) Modifier.padding(horizontal = 16.dp, vertical = 6.dp) else Modifier),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (resolved) Positive.copy(alpha = 0.08f) else ConflictColor.copy(alpha = 0.06f),
        ),
        border = BorderStroke(1.dp, if (resolved) Positive.copy(alpha = 0.5f) else ConflictColor.copy(alpha = 0.5f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (resolved) Icons.Outlined.CheckCircle else Icons.Outlined.CallMerge, null,
                    tint = if (resolved) Positive else ConflictColor,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (resolved) stringResource(R.string.conflict_resolved_save)
                    else if (count > 1) stringResource(R.string.sync_conflicts_n, count) else stringResource(R.string.sync_conflict),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (resolved) Positive else ConflictColor,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!resolved) {
                    InfoHint(
                        stringResource(R.string.conflict_help, mergedAmountCents?.let { " (${formatMoney(it)})" } ?: ""),
                        title = stringResource(R.string.sync_conflict),
                    )
                }
            }
            if (!resolved) {
                versions.forEachIndexed { i, v ->
                    if (i > 0) HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(v.device, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            if (v.atMillis > 0) {
                                Text(
                                    Instant.ofEpochMilli(v.atMillis).atZone(ZoneId.systemDefault()).format(versionTime),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                if (v.deleted) stringResource(R.string.deleted_this_row)
                                else "$amountLabel : ${v.amountCents?.let(::formatMoney) ?: "—"}" +
                                    if (v.description.isNotBlank()) " · ${v.description}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (v.deleted) Negative else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (!v.deleted) {
                            OutlinedButton(onClick = { onKeep(v) }) { Text(stringResource(R.string.keep)) }
                        }
                    }
                }
                FilledTonalButton(onClick = onMarkResolved, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.CheckCircle, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.keep_current_values))
                }
            }
        }
    }
}
