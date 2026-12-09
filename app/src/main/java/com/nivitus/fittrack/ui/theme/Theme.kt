package com.nivitus.fittrack.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape

/** Fixed colours for nutrients, used consistently across every screen. */
object NutrientColors {
    val Calories = Color(0xFFF08A24)
    val Protein = Color(0xFF4F7CFF)
    val Carbs = Color(0xFFF5B700)
    val Fat = Color(0xFFE5484D)
    val Fibre = Color(0xFF2E9E6B)
    val Sugar = Color(0xFFB45BD6)
}

private val Light = lightColorScheme(
    primary = Color(0xFF1E6B52),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBDD),
    onPrimaryContainer = Color(0xFF0B2E22),
    secondary = Color(0xFFF08A24),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE6CC),
    onSecondaryContainer = Color(0xFF4A2500),
    tertiary = Color(0xFF4F7CFF),
    onTertiary = Color.White,
    background = Color(0xFFF5F7F6),
    onBackground = Color(0xFF15201B),
    surface = Color(0xFFF5F7F6),
    onSurface = Color(0xFF15201B),
    surfaceVariant = Color(0xFFE6EDE9),
    onSurfaceVariant = Color(0xFF56655E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF0F4F2),
    surfaceContainerHighest = Color(0xFFE9EFEC),
    outline = Color(0xFFC3CFC9),
    outlineVariant = Color(0xFFDDE5E1),
    error = Color(0xFFD93A3A),
    onError = Color.White,
    errorContainer = Color(0xFFFFE1DE),
    onErrorContainer = Color(0xFF5C0B0B),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF7FD4AF),
    onPrimary = Color(0xFF003826),
    primaryContainer = Color(0xFF1E6B52),
    onPrimaryContainer = Color(0xFFCDEBDD),
    secondary = Color(0xFFFFB26B),
    onSecondary = Color(0xFF4A2500),
    secondaryContainer = Color(0xFF6B3A00),
    onSecondaryContainer = Color(0xFFFFE6CC),
    tertiary = Color(0xFF9DB5FF),
    onTertiary = Color(0xFF0A2A80),
    background = Color(0xFF0F1513),
    onBackground = Color(0xFFE1E8E4),
    surface = Color(0xFF0F1513),
    onSurface = Color(0xFFE1E8E4),
    surfaceVariant = Color(0xFF2A3430),
    onSurfaceVariant = Color(0xFFA9B8B1),
    surfaceContainerLowest = Color(0xFF0B100E),
    surfaceContainerLow = Color(0xFF171E1B),
    surfaceContainer = Color(0xFF1A2220),
    surfaceContainerHigh = Color(0xFF222B28),
    surfaceContainerHighest = Color(0xFF2B3531),
    outline = Color(0xFF4A5752),
    outlineVariant = Color(0xFF333D39),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF5C0B0B),
    errorContainer = Color(0xFF7A1D1D),
    onErrorContainer = Color(0xFFFFE1DE),
)

private val AppTypography = Typography().run {
    copy(
        displaySmall = displaySmall.copy(fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

/** Small caps-style label above sections. */
val SectionLabel = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun FitTrackTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
