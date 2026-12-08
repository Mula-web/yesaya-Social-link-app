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

private val LightColors = lightColorScheme(
    primary = YesayaSolarOrange,
    onPrimary = Color.White,
    primaryContainer = YesayaPeachAccent,
    onPrimaryContainer = Color(0xFF5A1800),
    secondary = YesayaCharcoal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF2ECE7),
    onSecondaryContainer = YesayaCharcoal,
    tertiary = YesayaGoldenAmber,
    onTertiary = YesayaCharcoal,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = ErrorRed
)

private val DarkColors = darkColorScheme(
    primary = YesayaSolarDark,
    onPrimary = Color(0xFF2B0B00),
    primaryContainer = Color(0xFF52200D),
    onPrimaryContainer = YesayaPeachAccent,
    secondary = YesayaGoldenAmber,
    onSecondary = Color(0xFF291A00),
    secondaryContainer = Color(0xFF33261A),
    onSecondaryContainer = Color(0xFFFFE5B4),
    tertiary = YesayaGoldenAmber,
    onTertiary = YesayaCharcoal,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = Color(0xFFF87171),
    onError = Color(0xFF2B0505),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFCA5A5)
)

val YesayaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun YesayaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        typography = YesayaTypography,
        shapes = YesayaShapes,
        content = content
    )
}
