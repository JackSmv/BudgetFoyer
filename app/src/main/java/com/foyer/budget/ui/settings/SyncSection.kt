package com.foyer.budget.ui.settings

import com.foyer.budget.i18n.L10n
import com.foyer.budget.R
import androidx.compose.ui.res.stringResource
import com.foyer.budget.ui.components.InfoHint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.foyer.budget.data.SyncConfig
import com.foyer.budget.sync.SyncResult
import com.foyer.budget.ui.components.SectionCard
import com.foyer.budget.ui.theme.AccentDeep
import com.foyer.budget.ui.theme.Negative
import com.foyer.budget.ui.theme.Positive
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val syncTimeFormat get() = DateTimeFormatter.ofPattern(L10n.string(R.string.fmt_sync_time), L10n.locale)

/** Shared sync settings (Google Sheets) and device identity. */
@Composable
fun SyncSection(viewModel: SettingsViewModel, onMessage: (String) -> Unit) {
    val config by viewModel.syncConfig.collectAsStateWithLifecycle()
    val status by viewModel.syncStatus.collectAsStateWithLifecycle()
    val pending by viewModel.pendingCount.collectAsStateWithLifecycle()
    val deviceName by viewModel.deviceName.collectAsStateWithLifecycle()
    var editConfig by remember { mutableStateOf(false) }
    var editDevice by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }

    val report: (SyncResult) -> Unit = { r ->
        onMessage(
            when (r) {
                is SyncResult.Success -> L10n.string(R.string.synced_result, r.sent, r.received)
                is SyncResult.Failure -> L10n.string(R.string.failure_message, r.message)
                SyncResult.NotConfigured -> L10n.string(R.string.sync_not_configured)
            }
        )
    }

    SectionCard(
        title = stringResource(R.string.sync_title),
        info = stringResource(R.string.sync_help),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val (icon, color, text) = when {
                !config.isConfigured -> Triple(Icons.Outlined.CloudOff, MaterialTheme.colorScheme.onSurfaceVariant, stringResource(R.string.sync_state_not_configured))
                status.running -> Triple(Icons.Outlined.CloudSync, MaterialTheme.colorScheme.primary, stringResource(R.string.sync_state_running))
                status.offline && pending > 0 -> Triple(Icons.Outlined.CloudOff, AccentDeep, stringResource(R.string.sync_state_offline_pending, pending))
                status.offline -> Triple(Icons.Outlined.CloudOff, AccentDeep, stringResource(R.string.sync_offline))
                status.lastError != null -> Triple(Icons.Outlined.ErrorOutline, Negative, status.lastError!!)
                pending > 0 -> Triple(Icons.Outlined.CloudSync, MaterialTheme.colorScheme.primary, stringResource(R.string.sync_state_pending, pending))
                else -> Triple(Icons.Outlined.CloudDone, Positive, stringResource(R.string.sync_state_up_to_date))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (status.running) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                else Icon(icon, null, tint = color)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = color)
                    if (config.isConfigured) {
                        val last = if (status.lastSyncAt > 0) {
                            Instant.ofEpochMilli(status.lastSyncAt).atZone(ZoneId.systemDefault()).format(syncTimeFormat)
                        } else stringResource(R.string.never)
                        val extra = when {
                            status.offline && pending > 0 -> stringResource(R.string.sync_auto_when_online)
                            pending > 0 && status.lastError != null -> stringResource(R.string.sync_n_pending, pending)
                            else -> ""
                        }
                        Text(
                            stringResource(R.string.last_sync, last, extra),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.PhoneAndroid, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.this_device), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(deviceName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                IconButton(onClick = { editDevice = true }) { Icon(Icons.Outlined.Edit, stringResource(R.string.rename_device)) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { editConfig = true }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(if (config.isConfigured) R.string.configure else R.string.connect_sheet))
                }
                if (config.isConfigured) {
                    Button(
                        onClick = { viewModel.syncNow(report) },
                        enabled = !status.running,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Sync, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.sync_now))
                    }
                }
            }
            if (config.isConfigured) {
                OutlinedButton(onClick = { sharing = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.QrCode2, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.add_a_phone))
                }
            }
        }
    }

    if (editConfig) {
        SyncConfigDialog(
            initial = config,
            onDismiss = { editConfig = false },
            onSave = { newConfig ->
                editConfig = false
                viewModel.saveSyncConfig(newConfig, report)
            },
        )
    }
    if (sharing) ShareConnectionDialog(config) { sharing = false }
    if (editDevice) {
        var name by remember { mutableStateOf(deviceName) }
        AlertDialog(
            onDismissRequest = { editDevice = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.device_name_title))
                    InfoHint(stringResource(R.string.device_name_help))
                }
            },
            text = {
                Column {
                    OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.name)) }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.setDeviceName(name); editDevice = false }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { editDevice = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SyncConfigDialog(initial: SyncConfig, onDismiss: () -> Unit, onSave: (SyncConfig) -> Unit) {
    var url by remember { mutableStateOf(initial.scriptUrl) }
    var secret by remember { mutableStateOf(initial.secret) }
    /** Result of the last scan or paste of a connection code (null: nothing to say). */
    var codeMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val context = LocalContext.current
    val applyCode: (SyncConfig) -> Unit = { c ->
        url = c.scriptUrl
        secret = c.secret
        codeMessage = true to L10n.string(R.string.connection_code_read)
    }
    val urlOk = url.isBlank() || url.trim().startsWith("https://") || url.trim().startsWith("http://127.0.0.1")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.shared_sheet))
                InfoHint(
                    stringResource(R.string.shared_sheet_help) +
                        if (initial.isConfigured) stringResource(R.string.shared_sheet_stop_help) else "",
                )
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Fastest: scan the QR code shown by the sheet's "Budget Foyer" menu or by a connected phone.
                Button(
                    onClick = {
                        scanConnectionCode(context) { config, error ->
                            when {
                                config != null -> applyCode(config)
                                error != null -> codeMessage = false to error
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.QrCodeScanner, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.scan_qr_code))
                }
                codeMessage?.let { (ok, text) ->
                    Text(text, style = MaterialTheme.typography.bodySmall, color = if (ok) Positive else Negative, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    stringResource(R.string.or_paste_code),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    url, { v ->
                        // A pasted connection code fills both fields.
                        val code = SyncConfig.fromConnectionCode(v)
                        if (code != null) applyCode(code) else url = v
                    },
                    label = { Text(stringResource(R.string.script_url)) },
                    placeholder = { Text("https://script.google.com/macros/s/…/exec") },
                    isError = !urlOk,
                    supportingText = if (!urlOk) {
                        { Text(stringResource(R.string.url_must_start_https)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    secret, { secret = it },
                    label = { Text(stringResource(R.string.secret_key)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(SyncConfig(url, secret)) },
                enabled = urlOk && (url.isBlank() || secret.isNotBlank()),
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
