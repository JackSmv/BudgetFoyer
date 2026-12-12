package com.foyer.budget

import android.content.Context
import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.LaunchedEffect
import com.foyer.budget.ui.theme.AppTheme
import com.foyer.budget.ui.theme.ThemeStore
import android.os.Bundle
import com.foyer.budget.i18n.L10n
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.foyer.budget.ui.BudgetApp
import com.foyer.budget.ui.theme.BudgetFoyerTheme

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(L10n.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                BudgetApp()
            }
        }
    }
}
