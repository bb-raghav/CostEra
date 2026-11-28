package com.costera.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = CosteraLightPrimary,
    onPrimary = CosteraLightOnPrimary,
    primaryContainer = CosteraLightPrimaryContainer,
    onPrimaryContainer = CosteraLightOnPrimaryContainer,
    secondary = ColorTokens.lightSecondary,
    onSecondary = CosteraLightOnPrimary,
    secondaryContainer = CosteraLightSurfaceVariant,
    onSecondaryContainer = CosteraLightTextPrimary,
    tertiary = CosteraLightPrimary,
    onTertiary = CosteraLightOnPrimary,
    background = CosteraLightBackground,
    onBackground = CosteraLightTextPrimary,
    surface = CosteraLightSurface,
    onSurface = CosteraLightTextPrimary,
    surfaceVariant = CosteraLightSurfaceVariant,
    onSurfaceVariant = CosteraLightTextSecondary,
    outline = CosteraLightOutline,
    outlineVariant = ColorTokens.lightOutlineVariant,
    error = ColorTokens.lightError,
    surfaceContainerLowest = ColorTokens.lightLowest,
    surfaceContainerLow = ColorTokens.lightSurfaceLow,
    surfaceContainer = ColorTokens.lightSurfaceContainer,
    surfaceContainerHigh = ColorTokens.lightSurfaceHigh
)

private val DarkColorScheme = darkColorScheme(
    primary = CosteraAqua,
    onPrimary = CosteraGraphiteBackground,
    primaryContainer = ColorTokens.darkPrimaryContainer,
    onPrimaryContainer = ColorTokens.darkOnPrimaryContainer,
    secondary = CosteraTextSecondary,
    onSecondary = CosteraGraphiteBackground,
    secondaryContainer = CosteraGraphiteHigher,
    onSecondaryContainer = CosteraTextPrimary,
    tertiary = CosteraAqua,
    onTertiary = CosteraGraphiteBackground,
    background = CosteraGraphiteBackground,
    onBackground = CosteraTextPrimary,
    surface = CosteraGraphiteSurface,
    onSurface = CosteraTextPrimary,
    surfaceVariant = CosteraGraphiteElevated,
    onSurfaceVariant = CosteraTextSecondary,
    outline = CosteraOutline,
    outlineVariant = ColorTokens.darkOutlineVariant,
    error = CosteraError,
    surfaceContainerLowest = ColorTokens.darkLowest,
    surfaceContainerLow = CosteraGraphiteSurface,
    surfaceContainer = CosteraGraphiteElevated,
    surfaceContainerHigh = CosteraGraphiteHigher
)

private val CosteraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private object ColorTokens {
    val lightSecondary = androidx.compose.ui.graphics.Color(0xFF4C615C)
    val lightOutlineVariant = androidx.compose.ui.graphics.Color(0xFFD2D6D1)
    val lightError = androidx.compose.ui.graphics.Color(0xFFBA1A1A)
    val lightLowest = androidx.compose.ui.graphics.Color(0xFFF0EFEA)
    val lightSurfaceLow = androidx.compose.ui.graphics.Color(0xFFF8F7F3)
    val lightSurfaceContainer = androidx.compose.ui.graphics.Color(0xFFF0EFEA)
    val lightSurfaceHigh = androidx.compose.ui.graphics.Color(0xFFE7E8E3)
    val darkPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF16413B)
    val darkOnPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFD4FFF6)
    val darkOutlineVariant = androidx.compose.ui.graphics.Color(0xFF353A3D)
    val darkLowest = androidx.compose.ui.graphics.Color(0xFF0C0D0E)
}

@Composable
fun CostEraTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        shapes = CosteraShapes,
        content = content
    )
}
