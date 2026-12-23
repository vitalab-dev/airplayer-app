package dev.vitalab.airplayer.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val LocalAirColors = staticCompositionLocalOf { LightAirColors }

object AirTheme {
  val colors: AirColors
    @Composable get() = LocalAirColors.current

  val backgroundBrush: Brush
    @Composable
    get() {
      val c = colors
      return Brush.verticalGradient(listOf(c.backgroundTop, c.backgroundBottom))
    }

  val playlistPanelBrush: Brush
    @Composable
    get() {
      val c = colors
      return Brush.verticalGradient(listOf(c.playlistPanelStart, c.playlistPanelEnd))
    }
}

private val LightColorScheme =
  lightColorScheme(
    primary = LightAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3DCFA),
    onPrimaryContainer = LightTextPrimary,
    secondary = LightPinkAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE0F0),
    onSecondaryContainer = LightTextPrimary,
    background = LightSurfaceTop,
    onBackground = LightTextPrimary,
    surface = LightSurfaceCard,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceRecessed,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurfaceTop,
    surfaceContainerLow = LightSurfaceElevated,
    surfaceContainer = LightDialogSurface,
    surfaceContainerHigh = LightDialogSurface,
    surfaceContainerHighest = LightSurfaceBottom,
    outline = Color(0xFFB5C1D6),
    outlineVariant = Color(0xFFD0D9E8),
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = DarkAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF33275C),
    onPrimaryContainer = DarkTextPrimary,
    secondary = DarkPinkAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF47253B),
    onSecondaryContainer = DarkTextPrimary,
    background = DarkSurfaceTop,
    onBackground = DarkTextPrimary,
    surface = DarkSurfaceCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceRecessed,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkSurfaceBottom,
    surfaceContainerLow = DarkSurfaceCard,
    surfaceContainer = DarkDialogSurface,
    surfaceContainerHigh = DarkDialogSurface,
    surfaceContainerHighest = DarkSurfaceElevated,
    outline = Color(0xFF3C465E),
    outlineVariant = Color(0xFF2B3347),
  )

private val AirShapes =
  Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

@Composable
fun AirPlayerTheme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val isDark =
    when (themeMode) {
      ThemeMode.LIGHT -> false
      ThemeMode.DARK -> true
      ThemeMode.SYSTEM -> systemDark
    }

  val airColors = if (isDark) DarkAirColors else LightAirColors
  val colorScheme = if (isDark) DarkColorScheme else LightColorScheme

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      val controller = WindowCompat.getInsetsController(window, view)
      controller.isAppearanceLightStatusBars = !isDark
      controller.isAppearanceLightNavigationBars = !isDark
    }
  }

  CompositionLocalProvider(LocalAirColors provides airColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = AirTypography,
      shapes = AirShapes,
      content = content,
    )
  }
}
