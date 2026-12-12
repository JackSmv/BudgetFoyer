package com.foyer.budget.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

private val FR = Locale.FRANCE

/** Devise d'affichage, observable par Compose (l'écran se met à jour quand elle change). */
object MoneySettings {
    var currencyCode by mutableStateOf("MGA")

    val choices = listOf("MGA" to "Ariary (Ar)", "EUR" to "Euro (€)", "USD" to "Dollar ($)")
}

/** Formate un montant en centimes. L'Ariary s'affiche sans décimales : « 1 250 000 Ar ». */
fun formatMoney(cents: Long, signed: Boolean = false): String {
    val value = BigDecimal(cents).movePointLeft(2)
    val code = MoneySettings.currencyCode
    val text = if (code == "MGA") {
        NumberFormat.getIntegerInstance(FR).format(value.setScale(0, RoundingMode.HALF_UP)) + " Ar"
    } else {
        NumberFormat.getCurrencyInstance(FR).apply { currency = Currency.getInstance(code) }.format(value)
    }
    val clean = text.replace('-', '\u2212')
    return if (signed && cents > 0) "+$clean" else clean
}

/** Version courte pour les axes et petits espaces : « 1,2 M », « 350 k ». */
fun formatCompact(cents: Long): String {
    val units = cents / 100.0
    val abs = kotlin.math.abs(units)
    val nf = NumberFormat.getNumberInstance(FR).apply { maximumFractionDigits = 1 }
    return when {
        abs >= 1_000_000 -> nf.format(units / 1_000_000) + " M"
        abs >= 1_000 -> nf.format(units / 1_000) + " k"
        else -> nf.format(units)
    }
}

/** "12,50" ou "150 000" -> centimes. Renvoie null si la saisie est invalide. */
fun parseMoneyToCents(input: String): Long? =
    input.trim().replace(" ", "").replace(" ", "").replace(" ", "").replace(',', '.')
        .toBigDecimalOrNull()
        ?.setScale(2, RoundingMode.HALF_UP)
        ?.movePointRight(2)
        ?.toLong()

/** 1250 -> "12.5" pour pré-remplir un champ de saisie. */
fun centsToInput(cents: Long): String =
    BigDecimal(cents).movePointLeft(2).stripTrailingZeros().toPlainString()

fun percent(part: Long, total: Long): Int =
    if (total <= 0) 0 else (part * 100.0 / total).let { kotlin.math.round(it).toInt() }

private val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", FR)
private val shortMonthFormatter = DateTimeFormatter.ofPattern("MMM yy", FR)

fun YearMonth.label(): String = format(monthFormatter).replaceFirstChar { it.titlecase(FR) }
fun YearMonth.shortLabel(): String = format(shortMonthFormatter).replace(".", "")
