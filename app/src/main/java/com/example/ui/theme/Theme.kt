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

private val LightColorScheme = lightColorScheme(
    primary = MundiEmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = MundiMintLight,
    onPrimaryContainer = MundiEmeraldDeep,
    secondary = MundiSaffronSecondary,
    onSecondary = Color.White,
    secondaryContainer = MundiSaffronContainer,
    onSecondaryContainer = Color(0xFF5A3000),
    tertiary = MundiTerracottaTertiary,
    onTertiary = Color.White,
    tertiaryContainer = MundiTerracottaContainer,
    onTertiaryContainer = Color(0xFF5D190A),
    background = MundiCanvasLight,
    onBackground = MundiOnSurfaceLight,
    surface = MundiSurfaceLight,
    onSurface = MundiOnSurfaceLight,
    surfaceVariant = MundiSurfaceVariantLight,
    onSurfaceVariant = MundiOnSurfaceMutedLight,
    outline = MundiOutlineLight,
    error = MundiErrorRed,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = MundiEmeraldBright,
    onPrimary = MundiEmeraldDeep,
    primaryContainer = Color(0xFF0E4931),
    onPrimaryContainer = MundiMintLight,
    secondary = MundiStarGold,
    onSecondary = Color(0xFF3A2000),
    secondaryContainer = Color(0xFF533300),
    onSecondaryContainer = MundiSaffronContainer,
    tertiary = Color(0xFFFF8A70),
    onTertiary = Color(0xFF4F1406),
    tertiaryContainer = Color(0xFF6B2212),
    onTertiaryContainer = MundiTerracottaContainer,
    background = MundiCanvasDark,
    onBackground = MundiOnSurfaceDark,
    surface = MundiSurfaceDark,
    onSurface = MundiOnSurfaceDark,
    surfaceVariant = MundiSurfaceVariantDark,
    onSurfaceVariant = MundiOnSurfaceMutedDark,
    outline = MundiOutlineDark,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

/** Soft kit-style radii: 14dp buttons/chips, 16dp inputs, 20dp cards, 26dp sheets. */
val MundiShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun MundiFoodTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MundiTypography,
        shapes = MundiShapes,
        content = content
    )
}
