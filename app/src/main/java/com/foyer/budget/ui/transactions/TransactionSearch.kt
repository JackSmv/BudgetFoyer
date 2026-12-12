package com.foyer.budget.ui.transactions

import com.foyer.budget.data.TransactionDetails
import java.text.Normalizer

/** Lowercase, without accents or extra spaces: "Épicerie" is found by typing "epicerie". */
fun normalizeSearch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
        .trim()

/**
 * A transaction matches the search if every typed word is found in its sub-category, category,
 * description, member, author device or amount ("30000" or "30 000").
 */
fun TransactionDetails.matches(query: String): Boolean {
    val words = normalizeSearch(query).split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val t = transaction
    val units = (t.amountCents / 100).toString()
    val haystack = normalizeSearch(
        listOfNotNull(subCategoryName, categoryName, memberName, t.note, t.updatedBy, t.date.toString()).joinToString(" ")
    )
    // Digits separated by spaces ("30 000") form a single amount.
    val digitsOnly = query.replace(Regex("[\\s\\u00A0\\u202F.]"), "")
    if (digitsOnly.isNotEmpty() && digitsOnly.all { it.isDigit() }) {
        if (units.contains(digitsOnly)) return true
    }
    return words.all { w -> haystack.contains(w) || (w.all { it.isDigit() } && units.contains(w)) }
}
