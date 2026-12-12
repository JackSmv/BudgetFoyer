package com.foyer.budget.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils

/**
 * Category palette (adjustable in Settings): 18 well-separated hues, in the spirit of
 * dusty blue & yellow. Two categories may still share a color.
 */
val CategoryPalette = listOf(
    0xFF5B7C99, // dusty blue
    0xFFF2C14E, // yellow
    0xFFC97B63, // terracotta
    0xFF7A9E87, // sage
    0xFF9C89B8, // lavender
    0xFFE59F52, // orange
    0xFF3E5C76, // midnight blue
    0xFF6FA3A0, // turquoise
    0xFFB5838D, // old rose
    0xFF8FB3C9, // sky blue
    0xFFA4B85C, // light olive green
    0xFF8C5E58, // brown
    0xFFD16D8A, // raspberry
    0xFF4E8F72, // forest green
    0xFFB79A3D, // dark mustard
    0xFF6C6FB0, // indigo
    0xFF5FB3D9, // azure
    0xFF8D9AA8, // bluish grey
)

/** Color of a sub-category with no known category. */
val UnknownColor = Color(0xFF9AA5B1)

/**
 * Non-adjustable colors: each sub-category gets a variant of its category's color,
 * clearly different from its neighbours (widely spread lightness, slight hue rotation),
 * to stay recognisable while standing out in charts.
 * [index] is the sub-category's position in its category.
 */
fun subCategoryColor(categoryArgb: Long?, index: Int): Color {
    if (categoryArgb == null) return UnknownColor
    if (index <= 0) return Color(categoryArgb.toInt())
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(categoryArgb.toInt(), hsl)
    // Alternating variants: darker, lighter, darker still… with a shifted hue.
    val steps = listOf(-0.20f to -14f, 0.18f to 14f, -0.32f to 26f, 0.30f to -26f, -0.10f to 40f, 0.08f to -40f)
    val (dl, dh) = steps[(index - 1) % steps.size]
    val round = (index - 1) / steps.size
    val l = (hsl[2] + dl).coerceIn(0.18f, 0.86f)
    val h = (hsl[0] + dh + round * 9f + 360f) % 360f
    val s = (hsl[1] * if (dl > 0) 0.85f else 1.1f).coerceIn(0.18f, 0.9f)
    return Color(ColorUtils.HSLToColor(floatArrayOf(h, s, l)))
}

/** Index of each sub-category within its category (Settings order). */
fun com.foyer.budget.data.Catalog.subColor(subId: Long?): Color {
    val sub = sub(subId) ?: return UnknownColor
    val index = subsOf(sub.categoryId).indexOfFirst { it.id == sub.id }
    return subCategoryColor(category(sub.categoryId)?.colorArgb, index)
}

/** Color variant of a sub-category row in a month summary (grey for "Non précisé"). */
fun com.foyer.budget.data.CategoryLine.subColor(line: com.foyer.budget.data.SubLine): Color =
    if (line.sub == null) UnknownColor
    else subCategoryColor(colorArgb, subs.filter { it.sub != null }.indexOfFirst { it.sub?.id == line.sub.id })

fun Color.toArgbLong(): Long = toArgb().toLong() and 0xFFFFFFFFL

/** Color of a budget progress bar: green, yellow, blue, red (over budget). */
@androidx.compose.runtime.Composable
fun budgetUsageColor(spentCents: Long, budgetCents: Long): Color =
    when (com.foyer.budget.data.budgetUsage(spentCents, budgetCents)) {
        com.foyer.budget.data.BudgetUsage.LOW -> com.foyer.budget.ui.theme.Positive
        com.foyer.budget.data.BudgetUsage.MEDIUM -> com.foyer.budget.ui.theme.Caution
        com.foyer.budget.data.BudgetUsage.HIGH -> com.foyer.budget.ui.theme.Brand
        com.foyer.budget.data.BudgetUsage.OVER -> com.foyer.budget.ui.theme.Negative
    }
