package com.foyer.budget.ui.transactions

import com.foyer.budget.data.TransactionDetails
import java.text.Normalizer

/** Minuscules, sans accents ni espaces superflus : « Épicerie » se trouve en tapant « epicerie ». */
fun normalizeSearch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
        .trim()

/**
 * Une opération correspond à la recherche si chaque mot tapé se retrouve dans son intitulé, sa catégorie,
 * sa description, le membre, l'appareil auteur ou son montant (« 30000 » ou « 30 000 »).
 */
fun TransactionDetails.matches(query: String): Boolean {
    val words = normalizeSearch(query).split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val t = transaction
    val units = (t.amountCents / 100).toString()
    val haystack = normalizeSearch(
        listOfNotNull(subCategoryName, categoryName, memberName, t.note, t.updatedBy, t.date.toString()).joinToString(" ")
    )
    // Des chiffres séparés par des espaces (« 30 000 ») forment un seul montant.
    val digitsOnly = query.replace(Regex("[\\s\\u00A0\\u202F.]"), "")
    if (digitsOnly.isNotEmpty() && digitsOnly.all { it.isDigit() }) {
        if (units.contains(digitsOnly)) return true
    }
    return words.all { w -> haystack.contains(w) || (w.all { it.isDigit() } && units.contains(w)) }
}
