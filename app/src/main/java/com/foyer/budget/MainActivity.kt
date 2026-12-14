package com.foyer.budget

import android.content.Context
import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.LaunchedEffect
import com.foyer.budget.ui.theme.AppTheme
import com.foyer.budget.ui.theme.ThemeStore
import android.os.Bundle
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.foyer.budget.ui.OpenRequest
import com.foyer.budget.i18n.L10n
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.foyer.budget.ui.BudgetApp
import com.foyer.budget.ui.theme.BudgetFoyerTheme

class MainActivity : ComponentActivity() {
    /** Page requested by a notification (due-date reminder): consumed by [BudgetApp]. */
    private var openRequest by mutableStateOf<OpenRequest?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(L10n.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openRequest = OpenRequest.from(intent)
        enableEdgeToEdge()
        setContent {
            val dark = ThemeStore.theme == AppTheme.DARK
            // Status/navigation bar icons must stay readable on the theme's background.
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            BudgetFoyerTheme {
                BudgetApp(openRequest = openRequest, onOpenHandled = { openRequest = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        OpenRequest.from(intent)?.let { openRequest = it }
    }
}
