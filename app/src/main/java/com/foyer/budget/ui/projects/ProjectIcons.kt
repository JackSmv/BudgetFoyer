package com.foyer.budget.ui.projects

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Agriculture
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Chair
import androidx.compose.material.icons.outlined.ChildFriendly
import androidx.compose.material.icons.outlined.Church
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.Cottage
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Roofing
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Icons offered for projects. The key (text) is stored and synced (`icone` column of `projets`);
 * an empty or unknown key shows the default flag.
 */
val ProjectIcons: List<Pair<String, ImageVector>> = listOf(
    "flag" to Icons.Outlined.Flag,
    "house" to Icons.Outlined.Home,
    "cottage" to Icons.Outlined.Cottage,
    "construction" to Icons.Outlined.Construction,
    "roof" to Icons.Outlined.Roofing,
    "furniture" to Icons.Outlined.Chair,
    "kitchen" to Icons.Outlined.Kitchen,
    "wedding" to Icons.Outlined.Favorite,
    "party" to Icons.Outlined.Celebration,
    "church" to Icons.Outlined.Church,
    "baby" to Icons.Outlined.ChildFriendly,
    "school" to Icons.Outlined.School,
    "travel" to Icons.Outlined.Flight,
    "holiday" to Icons.Outlined.BeachAccess,
    "car" to Icons.Outlined.DirectionsCar,
    "moto" to Icons.Outlined.TwoWheeler,
    "computer" to Icons.Outlined.Computer,
    "phone" to Icons.Outlined.PhoneAndroid,
    "business" to Icons.Outlined.Storefront,
    "farm" to Icons.Outlined.Agriculture,
    "health" to Icons.Outlined.MedicalServices,
    "pets" to Icons.Outlined.Pets,
    "savings" to Icons.Outlined.Savings,
)

private val projectIconsByKey = ProjectIcons.toMap()

/** Icon of a project (the flag when none was chosen). */
fun projectIcon(key: String?): ImageVector = key?.let(projectIconsByKey::get) ?: Icons.Outlined.Flag
