package com.foyer.budget.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Church
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Icônes proposées pour les catégories. La clé (texte) est enregistrée et synchronisée (colonne `icone`) ;
 * toutes les sous-catégories reprennent l'icône de leur catégorie.
 */
val CategoryIcons: List<Pair<String, ImageVector>> = listOf(
    "home" to Icons.Outlined.Home,
    "bolt" to Icons.Outlined.Bolt,
    "water" to Icons.Outlined.WaterDrop,
    "restaurant" to Icons.Outlined.Restaurant,
    "coffee" to Icons.Outlined.LocalCafe,
    "cart" to Icons.Outlined.ShoppingCart,
    "shopping" to Icons.Outlined.ShoppingBag,
    "clothes" to Icons.Outlined.Checkroom,
    "car" to Icons.Outlined.DirectionsCar,
    "moto" to Icons.Outlined.TwoWheeler,
    "bus" to Icons.Outlined.DirectionsBus,
    "fuel" to Icons.Outlined.LocalGasStation,
    "cleaning" to Icons.Outlined.CleaningServices,
    "build" to Icons.Outlined.Build,
    "family" to Icons.Outlined.FamilyRestroom,
    "child" to Icons.Outlined.ChildCare,
    "church" to Icons.Outlined.Church,
    "gift" to Icons.Outlined.CardGiftcard,
    "phone" to Icons.Outlined.PhoneAndroid,
    "wifi" to Icons.Outlined.Wifi,
    "health" to Icons.Outlined.MedicalServices,
    "spa" to Icons.Outlined.Spa,
    "sport" to Icons.Outlined.FitnessCenter,
    "school" to Icons.Outlined.School,
    "pets" to Icons.Outlined.Pets,
    "savings" to Icons.Outlined.Savings,
    "bank" to Icons.Outlined.AccountBalance,
    "celebration" to Icons.Outlined.Celebration,
    "movie" to Icons.Outlined.Movie,
    "travel" to Icons.Outlined.Flight,
    "warning" to Icons.Outlined.ReportProblem,
    "payments" to Icons.Outlined.Payments,
    "work" to Icons.Outlined.Work,
    "trending" to Icons.AutoMirrored.Outlined.TrendingUp,
    "category" to Icons.Outlined.Category,
)

private val iconsByKey = CategoryIcons.toMap()

fun categoryIcon(key: String?): ImageVector? = key?.let(iconsByKey::get)

/** Icône de la catégorie dans sa couleur (ou pastille de couleur si la catégorie n'a pas d'icône). */
@Composable
fun CategoryIconDot(icon: String?, color: Color, size: Dp = 18.dp) {
    val vector = categoryIcon(icon)
    if (vector == null) ColorDot(color, (size.value * 0.6f).dp)
    else Icon(vector, null, tint = color, modifier = Modifier.size(size))
}

/** Icône sur un fond rond de la couleur, en petit (listes, menus). */
@Composable
fun CategoryIconBadge(icon: String?, color: Color, size: Dp = 28.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        CategoryIconDot(icon, color, size * 0.62f)
    }
}
