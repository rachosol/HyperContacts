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

private val HyperLightColorScheme =
  lightColorScheme(
    primary = HyperBlue,
    onPrimary = Color.White,
    primaryContainer = HyperBlueContainerLight,
    onPrimaryContainer = Color(0xFF0A2A7A),
    secondary = HyperCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F4FC),
    onSecondaryContainer = Color(0xFF003B57),
    tertiary = HyperEmerald,
    onTertiary = Color.White,
    tertiaryContainer = HyperEmeraldContainer,
    onTertiaryContainer = Color(0xFF004D30),
    error = HyperRed,
    onError = Color.White,
    errorContainer = HyperRedContainer,
    onErrorContainer = Color(0xFF780B1B),
    background = HyperCanvasLight,
    onBackground = HyperTextPrimaryLight,
    surface = HyperSurfaceLight,
    onSurface = HyperTextPrimaryLight,
    surfaceVariant = HyperSurfaceVariantLight,
    onSurfaceVariant = HyperTextSecondaryLight,
    outline = HyperOutlineLight,
    outlineVariant = Color(0xFFEAEEF5),
  )

private val HyperDarkColorScheme =
  darkColorScheme(
    primary = HyperBlueLight,
    onPrimary = Color(0xFF061B52),
    primaryContainer = HyperBlueContainerDark,
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = HyperCyan,
    onSecondary = Color(0xFF002538),
    secondaryContainer = Color(0xFF0F3549),
    onSecondaryContainer = Color(0xFFC5EBFF),
    tertiary = HyperEmerald,
    onTertiary = Color(0xFF00331E),
    tertiaryContainer = Color(0xFF0C3B2A),
    onTertiaryContainer = Color(0xFFB3F2D6),
    error = Color(0xFFFF6B7E),
    onError = Color(0xFF4A030E),
    errorContainer = Color(0xFF4E141D),
    onErrorContainer = Color(0xFFFFD5DA),
    background = HyperCanvasDark,
    onBackground = HyperTextPrimaryDark,
    surface = HyperSurfaceDark,
    onSurface = HyperTextPrimaryDark,
    surfaceVariant = HyperSurfaceVariantDark,
    onSurfaceVariant = HyperTextSecondaryDark,
    outline = HyperOutlineDark,
    outlineVariant = Color(0xFF1F2737),
  )

val HyperShapes =
  Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

@Composable
fun HyperContactsTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) HyperDarkColorScheme else HyperLightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = HyperTypography,
    shapes = HyperShapes,
    content = content,
  )
}
