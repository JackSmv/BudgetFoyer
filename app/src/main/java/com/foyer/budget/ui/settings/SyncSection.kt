package com.foyer.budget.ui.settings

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
import com.foyer.budget.ui.theme.MustardDeep
import com.foyer.budget.ui.theme.Negative
import com.foyer.budget.ui.theme.Positive
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val syncTimeFormat = DateTimeFormatter.ofPattern("d MMM à HH:mm", Locale.FRANCE)

/** Réglages de la synchronisation partagée (Google Sheets) et identité de l'appareil. */
@Composable
fun SyncSection(viewModel: SettingsViewModel, onMessage: (String) -> Unit) {
    val config by viewModel.syncConfig.collectAsStateWithLifecycle()
    val status by viewModel.syncStatus.collectAsStateWithLifecycle()
    val pending by viewModel.pendingCount.collectAsStateWithLifecycle()
    val deviceName by viewModel.deviceName.collectAsStateWithLifecycle()
    var editConfig by remember { mutableStateOf(false) }
    var editDevice by remember { mutableStateOf(false) }

    val report: (SyncResult) -> Unit = { r ->
        onMessage(
            when (r) {
                is SyncResult.Success -> "Synchronisé : ${r.sent} envoyé(s), ${r.received} reçu(s)"
                is SyncResult.Failure -> "Échec : ${r.message}"
                SyncResult.NotConfigured -> "Synchronisation non configurée"
            }
        )
    }

    SectionCard(title = "Synchronisation Google Sheets") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val (icon, color, text) = when {
                !config.isConfigured -> Triple(Icons.Outlined.CloudOff, MaterialTheme.colorScheme.onSurfaceVariant, "Non configurée : les données restent sur ce téléphone.")
                status.running -> Triple(Icons.Outlined.CloudSync, MaterialTheme.colorScheme.primary, "Synchronisation en cours…")
                status.offline && pending > 0 -> Triple(Icons.Outlined.CloudOff, MustardDeep, "Hors ligne : $pending modification(s) en attente")
                status.offline -> Triple(Icons.Outlined.CloudOff, MustardDeep, "Hors ligne")
                status.lastError != null -> Triple(Icons.Outlined.ErrorOutline, Negative, status.lastError!!)
                pending > 0 -> Triple(Icons.Outlined.CloudSync, MaterialTheme.colorScheme.primary, "$pending modification(s) en attente d'envoi")
                else -> Triple(Icons.Outlined.CloudDone, Positive, "À jour")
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
                        } else "jamais"
                        val extra = when {
                            status.offline && pending > 0 -> " · envoi automatique au retour d'internet"
                            pending > 0 && status.lastError != null -> " · $pending en attente"
                            else -> ""
                        }
                        Text(
                            "Dernière synchronisation : $last$extra",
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
                    Text("Cet appareil", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(deviceName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                IconButton(onClick = { editDevice = true }) { Icon(Icons.Outlined.Edit, "Renommer l'appareil") }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { editConfig = true }, modifier = Modifier.weight(1f)) {
                    Text(if (config.isConfigured) "Configurer" else "Connecter une feuille")
                }
                if (config.isConfigured) {
                    Button(
                        onClick = { viewModel.syncNow(report) },
                        enabled = !status.running,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Sync, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Synchroniser")
                    }
                }
            }
            Text(
                "Les saisies fonctionnent hors ligne : elles sont envoyées automatiquement dès qu'internet revient. " +
                    "Chaque modification est enregistrée dans la feuille avec le nom de l'appareil qui l'a faite (onglet « journal »).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
    if (editDevice) {
        var name by remember { mutableStateOf(deviceName) }
        AlertDialog(
            onDismissRequest = { editDevice = false },
            title = { Text("Nom de cet appareil") },
            text = {
                Column {
                    Text(
                        "Ce nom apparaît dans la feuille à côté de chaque modification faite depuis ce téléphone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Nom") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.setDeviceName(name); editDevice = false }) { Text("Enregistrer") } },
            dismissButton = { TextButton(onClick = { editDevice = false }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun SyncConfigDialog(initial: SyncConfig, onDismiss: () -> Unit, onSave: (SyncConfig) -> Unit) {
    var url by remember { mutableStateOf(initial.scriptUrl) }
    var secret by remember { mutableStateOf(initial.secret) }
    val urlOk = url.isBlank() || url.trim().startsWith("https://") || url.trim().startsWith("http://127.0.0.1")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Feuille partagée") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Collez l'URL de l'application Web Apps Script (se termine par /exec) et la clé secrète " +
                        "définie dans le script. Utilisez les mêmes sur tous les téléphones du foyer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    url, { url = it },
                    label = { Text("URL du script") },
                    placeholder = { Text("https://script.google.com/macros/s/…/exec") },
                    isError = !urlOk,
                    supportingText = if (!urlOk) {
                        { Text("L'adresse doit commencer par https://") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    secret, { secret = it },
                    label = { Text("Clé secrète") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (initial.isConfigured) {
                    Text(
                        "Laissez l'URL vide pour arrêter la synchronisation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Unspecified,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(SyncConfig(url, secret)) },
                enabled = urlOk && (url.isBlank() || secret.isNotBlank()),
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
