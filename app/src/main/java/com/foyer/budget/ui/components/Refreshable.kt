package com.foyer.budget.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.foyer.budget.BudgetApplication
import com.foyer.budget.sync.SyncResult
import kotlinx.coroutines.launch

/**
 * Tirer vers le bas quand la page est tout en haut : synchronise avec Google Sheets (envoie les saisies
 * en attente, reçoit celles des autres téléphones). Les écrans se mettent à jour d'eux-mêmes ensuite.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Refreshable(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            if (refreshing) return@PullToRefreshBox
            refreshing = true
            scope.launch {
                val repo = (context.applicationContext as BudgetApplication).repository
                val message = when (val r = repo.sync.sync()) {
                    is SyncResult.Success ->
                        if (r.sent == 0 && r.received == 0) "Données à jour"
                        else "Mis à jour : ${r.sent} envoyé(s), ${r.received} reçu(s)"
                    is SyncResult.Failure -> "Échec de la mise à jour : ${r.message}"
                    SyncResult.NotConfigured -> "Données à jour (synchronisation non configurée)"
                }
                refreshing = false
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) { content() }
}
