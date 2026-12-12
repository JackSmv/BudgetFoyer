package com.foyer.budget.data

import org.json.JSONArray
import java.math.BigDecimal
import java.math.RoundingMode

/** Une des versions réunies lors d'un conflit de synchronisation. */
data class ConflictVersion(
    val device: String,
    val atMillis: Long,
    /** Montant de cette version (null pour une demande de suppression). */
    val amountCents: Long?,
    val description: String,
    val deleted: Boolean,
)

/** Lit le JSON « conflit_details » produit par le script Google. */
fun parseConflictVersions(json: String?): List<ConflictVersion> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val deleted = o.optString("action") == "suppression"
            ConflictVersion(
                device = o.optString("appareil").ifBlank { "Appareil inconnu" },
                atMillis = o.optLong("maj_ms"),
                amountCents = if (deleted || !o.has("montant")) null else
                    BigDecimal(o.optString("montant", "0").replace(',', '.')).movePointRight(2)
                        .setScale(0, RoundingMode.HALF_UP).toLong(),
                description = o.optString("description"),
                deleted = deleted,
            )
        }
    }.getOrDefault(emptyList())
}
