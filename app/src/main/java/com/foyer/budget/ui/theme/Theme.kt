package com.foyer.budget.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// Palette « dusty blue » & jaune
val DustyBlue = Color(0xFF5B7C99)
val DustyBlueDeep = Color(0xFF3E5C76)
val DustyBlueLight = Color(0xFFA7BFD3)
val DustyBlueMist = Color(0xFFDCE6EF)
val Mustard = Color(0xFFF2C14E)
val MustardSoft = Color(0xFFFBEBC0)
val MustardDeep = Color(0xFFB8860B)

val Positive = Color(0xFF4E8F72)
val Negative = Color(0xFFD0664E)

private val LightColors = lightColorScheme(
    primary = DustyBlue,
    onPrimary = Color.White,
    primaryContainer = DustyBlueMist,
    onPrimaryContainer = Color(0xFF1E3347),
    secondary = Mustard,
    onSecondary = Color(0xFF3D2E00),
    secondaryContainer = MustardSoft,
    onSecondaryContainer = Color(0xFF3D2E00),
    tertiary = Color(0xFF7A9E87),
    background = Color(0xFFF2F5F8),
    onBackground = Color(0xFF1D2733),
    surface = Color(0xFFF2F5F8),
    onSurface = Color(0xFF1D2733),
    surfaceVariant = Color(0xFFE3E9EF),
    onSurfaceVariant = Color(0xFF5E6B78),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEDF1F5),
    surfaceContainerHighest = Color(0xFFE6ECF2),
    outline = Color(0xFFB9C5D1),
    outlineVariant = Color(0xFFDDE4EB),
    error = Negative,
    errorContainer = Color(0xFFFBE3DD),
    onErrorContainer = Color(0xFF5C1A0C),
)

private val DarkColors = darkColorScheme(
    primary = DustyBlueLight,
    onPrimary = Color(0xFF1E3347),
    primaryContainer = Color(0xFF34495E),
    onPrimaryContainer = DustyBlueMist,
    secondary = Mustard,
    onSecondary = Color(0xFF3D2E00),
    secondaryContainer = Color(0xFF5A4710),
    onSecondaryContainer = MustardSoft,
    tertiary = Color(0xFFA3C4AE),
    background = Color(0xFF10151B),
    surface = Color(0xFF10151B),
    surfaceVariant = Color(0xFF26313C),
    onSurfaceVariant = Color(0xFFA9B6C3),
    surfaceContainerLowest = Color(0xFF18202A),
    surfaceContainerLow = Color(0xFF18202A),
    surfaceContainer = Color(0xFF18202A),
    surfaceContainerHigh = Color(0xFF212B36),
    surfaceContainerHighest = Color(0xFF2A3541),
    outline = Color(0xFF4A5866),
    outlineVariant = Color(0xFF2E3A46),
    error = Color(0xFFF0947F),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val AppTypography = Typography().let { t ->
    t.copy(
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.Bold),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun BudgetFoyerTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = AppShapes,
        typography = AppTypography,
        content = content,
    )
}
