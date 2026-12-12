package com.foyer.budget.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils

/**
 * Palette des catégories (réglable dans les Réglages) : 18 teintes bien séparées, dans l'esprit
 * dusty blue & jaune. Deux catégories peuvent tout de même partager une couleur.
 */
val CategoryPalette = listOf(
    0xFF5B7C99, // bleu poussiéreux
    0xFFF2C14E, // jaune
    0xFFC97B63, // terre cuite
    0xFF7A9E87, // sauge
    0xFF9C89B8, // lavande
    0xFFE59F52, // orange
    0xFF3E5C76, // bleu nuit
    0xFF6FA3A0, // turquoise
    0xFFB5838D, // vieux rose
    0xFF8FB3C9, // bleu ciel
    0xFFA4B85C, // vert olive clair
    0xFF8C5E58, // brun
    0xFFD16D8A, // framboise
    0xFF4E8F72, // vert forêt
    0xFFB79A3D, // moutarde foncée
    0xFF6C6FB0, // indigo
    0xFF5FB3D9, // azur
    0xFF8D9AA8, // gris bleuté
)

/** Couleur d'une sous-catégorie sans catégorie connue. */
val UnknownColor = Color(0xFF9AA5B1)

/**
 * Couleurs non réglables : chaque sous-catégorie prend une variante de la couleur de sa catégorie,
 * nettement différente de ses voisines (luminosité très écartée, légère rotation de teinte),
 * pour rester reconnaissable tout en se distinguant dans les graphiques.
 * [index] est la position de la sous-catégorie dans sa catégorie.
 */
fun subCategoryColor(categoryArgb: Long?, index: Int): Color {
    if (categoryArgb == null) return UnknownColor
    if (index <= 0) return Color(categoryArgb.toInt())
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(categoryArgb.toInt(), hsl)
    // Variantes alternées : plus sombre, plus claire, plus sombre encore… avec une teinte décalée.
    val steps = listOf(-0.20f to -14f, 0.18f to 14f, -0.32f to 26f, 0.30f to -26f, -0.10f to 40f, 0.08f to -40f)
    val (dl, dh) = steps[(index - 1) % steps.size]
    val round = (index - 1) / steps.size
    val l = (hsl[2] + dl).coerceIn(0.18f, 0.86f)
    val h = (hsl[0] + dh + round * 9f + 360f) % 360f
    val s = (hsl[1] * if (dl > 0) 0.85f else 1.1f).coerceIn(0.18f, 0.9f)
    return Color(ColorUtils.HSLToColor(floatArrayOf(h, s, l)))
}

/** Index de chaque sous-catégorie dans sa catégorie (ordre des Réglages). */
fun com.foyer.budget.data.Catalog.subColor(subId: Long?): Color {
    val sub = sub(subId) ?: return UnknownColor
    val index = subsOf(sub.categoryId).indexOfFirst { it.id == sub.id }
    return subCategoryColor(category(sub.categoryId)?.colorArgb, index)
}

/** Variante de couleur d'une ligne d'intitulé dans le bilan d'un mois (gris pour « Non précisé »). */
fun com.foyer.budget.data.CategoryLine.subColor(line: com.foyer.budget.data.SubLine): Color =
    if (line.sub == null) UnknownColor
    else subCategoryColor(colorArgb, subs.filter { it.sub != null }.indexOfFirst { it.sub?.id == line.sub.id })

fun Color.toArgbLong(): Long = toArgb().toLong() and 0xFFFFFFFFL

/** Couleur de la barre de progression d'un budget : vert, jaune, bleu, rouge (dépassement). */
fun budgetUsageColor(spentCents: Long, budgetCents: Long): Color =
    when (com.foyer.budget.data.budgetUsage(spentCents, budgetCents)) {
        com.foyer.budget.data.BudgetUsage.LOW -> com.foyer.budget.ui.theme.Positive
        com.foyer.budget.data.BudgetUsage.MEDIUM -> com.foyer.budget.ui.theme.Mustard
        com.foyer.budget.data.BudgetUsage.HIGH -> com.foyer.budget.ui.theme.DustyBlue
        com.foyer.budget.data.BudgetUsage.OVER -> com.foyer.budget.ui.theme.Negative
    }
