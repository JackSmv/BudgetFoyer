package com.foyer.budget.ui.components

import com.foyer.budget.i18n.L10n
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

/** Display currency, observable by Compose (the screen updates when it changes). */
object MoneySettings {
    var currencyCode by mutableStateOf("MGA")

    val choices = listOf("MGA" to "Ariary (Ar)", "EUR" to "Euro (€)", "USD" to "Dollar ($)")
}

/** Formats an amount in cents. Ariary is shown without decimals: "1 250 000 Ar". */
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

/** Short version for axes and small spaces: "1,2 M", "350 k". */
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

/** "12,50" or "150 000" -> cents. Returns null if the input is invalid. */
fun parseMoneyToCents(input: String): Long? =
    input.trim().replace(" ", "").replace(" ", "").replace(" ", "").replace(',', '.')
        .toBigDecimalOrNull()
        ?.setScale(2, RoundingMode.HALF_UP)
        ?.movePointRight(2)
        ?.toLong()

/** 1250 -> "12.5" to prefill an input field. */
fun centsToInput(cents: Long): String =
    BigDecimal(cents).movePointLeft(2).stripTrailingZeros().toPlainString()

fun percent(part: Long, total: Long): Int =
    if (total <= 0) 0 else (part * 100.0 / total).let { kotlin.math.round(it).toInt() }

// Month names follow the app language (the activity restarts when it changes).
private val monthFormatter get() = DateTimeFormatter.ofPattern("MMMM yyyy", L10n.locale)
private val shortMonthFormatter get() = DateTimeFormatter.ofPattern("MMM yy", L10n.locale)

fun YearMonth.label(): String = format(monthFormatter).replaceFirstChar { it.titlecase(L10n.locale) }
fun YearMonth.shortLabel(): String = format(shortMonthFormatter).replace(".", "")
