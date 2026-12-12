package com.foyer.budget.ui.theme

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.foyer.budget.R

/**
 * App-specific color roles that Material's [ColorScheme] does not cover (charts, hero card, budget states).
 * Every screen reads them through the accessors below so they follow the selected [AppTheme].
 */
@Immutable
data class BrandColors(
    /** Main brand color: income, fixed expenses, high budget usage. */
    val brand: Color,
    /** Trend lines drawn over charts (average, balance); must contrast with the background. */
    val line: Color,
    /** Accent color: expenses, variable expenses, highlights on the hero card. */
    val accent: Color,
    /** Readable accent for text and icons on the background: "already consumed", warnings. */
    val accentDeep: Color,
    /** Budget used between 50 % and 80 %. */
    val caution: Color,
    val positive: Color,
    val negative: Color,
    /** Hero card background gradient, with white text on top. */
    val heroGradient: List<Color>,
    /** Translucent panel inside the hero card. */
    val heroShade: Color,
    /** Icons drawn on top of [accent] inside the hero card. */
    val onHeroAccent: Color,
    val isDark: Boolean,
)

/** Themes offered in Settings. */
enum class AppTheme(val key: String, @StringRes val labelRes: Int) {
    CLASSIC("classic", R.string.theme_classic),
    DARK("dark", R.string.theme_dark),
    VIBRANT("vibrant", R.string.theme_vibrant);

    companion object {
        fun fromKey(key: String?): AppTheme = entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

/** Selected theme, stored in the app preferences; changing it recomposes the UI immediately. */
object ThemeStore {
    private const val PREFS = "settings"
    private const val KEY_THEME = "theme"

    var theme by mutableStateOf(AppTheme.CLASSIC)
        private set

    fun init(context: Context) {
        theme = AppTheme.fromKey(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_THEME, null))
    }

    fun change(context: Context, value: AppTheme) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY_THEME, value.key) }
        theme = value
    }
}

// ---- Classic: dusty blue & yellow ----

private val DustyBlue = Color(0xFF5B7C99)
private val DustyBlueDeep = Color(0xFF3E5C76)
private val DustyBlueLight = Color(0xFFA7BFD3)
private val DustyBlueMist = Color(0xFFDCE6EF)
private val Mustard = Color(0xFFF2C14E)
private val MustardSoft = Color(0xFFFBEBC0)

private val ClassicColors = lightColorScheme(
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
    error = Color(0xFFD0664E),
    errorContainer = Color(0xFFFBE3DD),
    onErrorContainer = Color(0xFF5C1A0C),
)

private val ClassicBrand = BrandColors(
    brand = DustyBlue,
    line = DustyBlueDeep,
    accent = Mustard,
    accentDeep = Color(0xFFB8860B),
    caution = Mustard,
    positive = Color(0xFF4E8F72),
    negative = Color(0xFFD0664E),
    heroGradient = listOf(DustyBlueDeep, DustyBlue, Color(0xFF7D9BB5)),
    heroShade = DustyBlueDeep.copy(alpha = 0.45f),
    onHeroAccent = DustyBlueDeep,
    isDark = false,
)

// ---- Dark: night blue with the same yellow accent ----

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
    onBackground = Color(0xFFE3E8EE),
    surface = Color(0xFF10151B),
    onSurface = Color(0xFFE3E8EE),
    surfaceVariant = Color(0xFF26313C),
    onSurfaceVariant = Color(0xFFA9B6C3),
    surfaceContainerLowest = Color(0xFF1A222C),
    surfaceContainerLow = Color(0xFF161D25),
    surfaceContainer = Color(0xFF1A222C),
    surfaceContainerHigh = Color(0xFF212B36),
    surfaceContainerHighest = Color(0xFF2A3541),
    outline = Color(0xFF4A5866),
    outlineVariant = Color(0xFF2E3A46),
    error = Color(0xFFF0947F),
    onError = Color(0xFF4A1206),
    errorContainer = Color(0xFF5C2216),
    onErrorContainer = Color(0xFFFBE3DD),
)

private val DarkBrand = BrandColors(
    brand = Color(0xFF7FA3C4),
    line = DustyBlueMist,
    accent = Mustard,
    accentDeep = Color(0xFFE8B84A),
    caution = Mustard,
    positive = Color(0xFF6CC49A),
    negative = Color(0xFFF0947F),
    heroGradient = listOf(Color(0xFF1B2C3D), Color(0xFF2B4560), Color(0xFF3F5F7E)),
    heroShade = Color(0xFF0E1822).copy(alpha = 0.55f),
    onHeroAccent = Color(0xFF1E3347),
    isDark = true,
)

// ---- Vibrant: electric violet, coral pink and mint ----

private val Violet = Color(0xFF7048E8)
private val VioletDeep = Color(0xFF4C2BC2)
private val Coral = Color(0xFFFF6B8B)

private val VibrantColors = lightColorScheme(
    primary = Violet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E3FF),
    onPrimaryContainer = Color(0xFF22105E),
    secondary = Coral,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE0E7),
    onSecondaryContainer = Color(0xFF5E0F24),
    tertiary = Color(0xFF12B886),
    background = Color(0xFFF7F5FF),
    onBackground = Color(0xFF1E1A33),
    surface = Color(0xFFF7F5FF),
    onSurface = Color(0xFF1E1A33),
    surfaceVariant = Color(0xFFECE8FA),
    onSurfaceVariant = Color(0xFF615C7A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFAFF),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF1EEFC),
    surfaceContainerHighest = Color(0xFFEAE6FA),
    outline = Color(0xFFC3BCE0),
    outlineVariant = Color(0xFFE4DFF5),
    error = Color(0xFFE8384F),
    errorContainer = Color(0xFFFFE1E5),
    onErrorContainer = Color(0xFF5E0A16),
)

private val VibrantBrand = BrandColors(
    brand = Violet,
    line = Color(0xFF2D1A7A),
    accent = Coral,
    accentDeep = Color(0xFFE8590C),
    caution = Color(0xFFFFB703),
    positive = Color(0xFF0CA678),
    negative = Color(0xFFE8384F),
    heroGradient = listOf(VioletDeep, Violet, Color(0xFFD65DB1)),
    heroShade = VioletDeep.copy(alpha = 0.45f),
    onHeroAccent = Color.White,
    isDark = false,
)

private fun AppTheme.colorScheme(): ColorScheme = when (this) {
    AppTheme.CLASSIC -> ClassicColors
    AppTheme.DARK -> DarkColors
    AppTheme.VIBRANT -> VibrantColors
}

private fun AppTheme.brandColors(): BrandColors = when (this) {
    AppTheme.CLASSIC -> ClassicBrand
    AppTheme.DARK -> DarkBrand
    AppTheme.VIBRANT -> VibrantBrand
}

val LocalBrandColors = staticCompositionLocalOf { ClassicBrand }

// Short accessors for the current theme's roles.
val Brand: Color @Composable @ReadOnlyComposable get() = LocalBrandColors.current.brand
val BrandLine: Color @Composable @ReadOnlyComposable get() = LocalBrandColors.current.line
val Accent: Color @Composable @ReadOnlyComposable get() = LocalBrandColors.current.accent
val AccentDeep: Color @Composable @ReadOnlyComposable get() = LocalBrandColors.current.accentDeep
val Caution: Color @Composable @ReadOnlyComposable get() = LocalBrandColors.current.caution
val Positive: Color @Composable @ReadOnlyComposable get() = LocalBrandColors.current.positive
val Negative: Color @Composable @ReadOnlyComposable get() = LocalBrandColors.current.negative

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
fun BudgetFoyerTheme(theme: AppTheme = ThemeStore.theme, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalBrandColors provides theme.brandColors()) {
        MaterialTheme(
            colorScheme = theme.colorScheme(),
            shapes = AppShapes,
            typography = AppTypography,
            content = content,
        )
    }
}
