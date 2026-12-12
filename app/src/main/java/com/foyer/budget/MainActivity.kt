package com.foyer.budget

import android.content.Context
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
            BudgetFoyerTheme {
                BudgetApp()
            }
        }
    }
}
