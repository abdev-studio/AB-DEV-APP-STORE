package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = AbEmeraldBright,
    onPrimary = Color(0xFF002415),
    primaryContainer = AbEmeraldContainerDark,
    onPrimaryContainer = Color(0xFF8FF5C5),
    secondary = AbCyanBright,
    onSecondary = Color(0xFF002438),
    secondaryContainer = Color(0xFF0A304A),
    onSecondaryContainer = Color(0xFFBDE8FF),
    tertiary = AbWarning,
    onTertiary = Color.White,
    tertiaryContainer = AbWarningContainerDark,
    onTertiaryContainer = Color(0xFFFDE68A),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = AbDangerContainerDark,
    onErrorContainer = Color(0xFFFECACA),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutline.copy(alpha = 0.6f)
)

private val LightColorScheme = lightColorScheme(
    primary = AbEmerald,
    onPrimary = Color.White,
    primaryContainer = AbEmeraldContainerLight,
    onPrimaryContainer = Color(0xFF003D23),
    secondary = AbCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF082F49),
    tertiary = AbWarning,
    onTertiary = Color.White,
    tertiaryContainer = AbWarningContainerLight,
    onTertiaryContainer = Color(0xFF78350F),
    error = AbDanger,
    onError = Color.White,
    errorContainer = AbDangerContainerLight,
    onErrorContainer = Color(0xFF7F1D1D),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutline.copy(alpha = 0.7f)
)

val AbStoreShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AbDevStoreTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AbStoreTypography,
        shapes = AbStoreShapes,
        content = content
    )
}
