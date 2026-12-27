package com.um66scale.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.um66scale.app.domain.BmiCategory

val TealPrimary = Color(0xFF0D9488)
val TealPrimaryLight = Color(0xFF2DD4BF)
val TealContainerLight = Color(0xFFCCFBF1)
val TealContainerDark = Color(0xFF134E4A)
val SlateSecondary = Color(0xFF475569)
val SlateSecondaryDark = Color(0xFF94A3B8)
val IndigoAccent = Color(0xFF6366F1)
val AmberWarn = Color(0xFFD97706)
val RoseAlert = Color(0xFFE11D48)
val EmeraldOk = Color(0xFF059669)
val BlueInfo = Color(0xFF0284C7)

val ProfileAvatarColors = listOf(
    0xFF0D9488L, // Teal
    0xFF2563EBL, // Blue
    0xFF7C3AEDL, // Violet
    0xFFDB2777L, // Pink
    0xFFEA580CL, // Orange
    0xFF059669L  // Emerald
)

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = SlateSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF0F172A),
    tertiary = IndigoAccent,
    onTertiary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = RoseAlert,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = TealPrimaryLight,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = TealContainerDark,
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = SlateSecondaryDark,
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFF818CF8),
    onTertiary = Color(0xFF1E1B4B),
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF111827),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155),
    error = Color(0xFFFB7185),
    onError = Color(0xFF4C0519)
)

fun bmiCategoryColor(category: BmiCategory): Color {
    return when (category) {
        BmiCategory.UNDERWEIGHT -> BlueInfo
        BmiCategory.NORMAL -> EmeraldOk
        BmiCategory.OVERWEIGHT -> AmberWarn
        BmiCategory.OBESE_I -> Color(0xFFEA580C)
        BmiCategory.OBESE_II -> RoseAlert
        BmiCategory.OBESE_III -> Color(0xFF9F1239)
    }
}

@Composable
fun UM66ScaleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content
    )
}
