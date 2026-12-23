package dev.vitalab.airplayer.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Light palette tokens
val LightSurfaceTop = Color(0xFFEDF2FA)
val LightSurfaceBottom = Color(0xFFDCE5F2)
val LightSurfaceCard = Color(0xFFE6EDF7)
val LightSurfaceElevated = Color(0xFFEBF0F8)
val LightSurfaceRecessed = Color(0xFFDCE4F0)
val LightTextPrimary = Color(0xFF1E2430)
val LightTextSecondary = Color(0xFF5C687E)
val LightPlaylistStart = Color(0xFF9375EB)
val LightPlaylistEnd = Color(0xFF6E4FD0)
val LightAccent = Color(0xFF7C5CE6)
val LightPinkAccent = Color(0xFFF072B6)
val LightShadowTopLeft = Color(0xD9FFFFFF)
val LightShadowBottomRight = Color(0x8CB8C6DB)
val LightBorderSubtle = Color(0xB8FFFFFF)
val LightDialogSurface = Color(0xFFEEF3FB)

// Dark palette tokens
val DarkSurfaceTop = Color(0xFF1D2230)
val DarkSurfaceBottom = Color(0xFF151924)
val DarkSurfaceCard = Color(0xFF191E2B)
val DarkSurfaceElevated = Color(0xFF202636)
val DarkSurfaceRecessed = Color(0xFF141822)
val DarkTextPrimary = Color(0xFFEEF2FA)
val DarkTextSecondary = Color(0xFF98A4BC)
val DarkPlaylistStart = Color(0xFF4B388C)
val DarkPlaylistEnd = Color(0xFF2C205C)
val DarkAccent = Color(0xFF8C72EE)
val DarkPinkAccent = Color(0xFFD1659F)
val DarkDiscAccent = Color(0xFF634CB8)
val DarkWaveAccent = Color(0xFFC45C97)
val DarkShadowTopLeft = Color(0x732D354A)
val DarkShadowBottomRight = Color(0xB30B0E17)
val DarkBorderSubtle = Color(0x3DFFFFFF)
val DarkDialogSurface = Color(0xFF222838)

@Immutable
data class AirColors(
  val isDark: Boolean,
  val backgroundTop: Color,
  val backgroundBottom: Color,
  val surfaceCard: Color,
  val surfaceElevated: Color,
  val surfaceRecessed: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val playlistPanelStart: Color,
  val playlistPanelEnd: Color,
  val accent: Color,
  val pinkAccent: Color,
  val discAccent: Color,
  val waveAccent: Color,
  val shadowLight: Color,
  val shadowDark: Color,
  val borderSubtle: Color,
  val dialogSurface: Color,
)

val LightAirColors =
  AirColors(
    isDark = false,
    backgroundTop = LightSurfaceTop,
    backgroundBottom = LightSurfaceBottom,
    surfaceCard = LightSurfaceCard,
    surfaceElevated = LightSurfaceElevated,
    surfaceRecessed = LightSurfaceRecessed,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    playlistPanelStart = LightPlaylistStart,
    playlistPanelEnd = LightPlaylistEnd,
    accent = LightAccent,
    pinkAccent = LightPinkAccent,
    discAccent = LightAccent,
    waveAccent = LightPinkAccent,
    shadowLight = LightShadowTopLeft,
    shadowDark = LightShadowBottomRight,
    borderSubtle = LightBorderSubtle,
    dialogSurface = LightDialogSurface,
  )

val DarkAirColors =
  AirColors(
    isDark = true,
    backgroundTop = DarkSurfaceTop,
    backgroundBottom = DarkSurfaceBottom,
    surfaceCard = DarkSurfaceCard,
    surfaceElevated = DarkSurfaceElevated,
    surfaceRecessed = DarkSurfaceRecessed,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    playlistPanelStart = DarkPlaylistStart,
    playlistPanelEnd = DarkPlaylistEnd,
    accent = DarkAccent,
    pinkAccent = DarkPinkAccent,
    discAccent = DarkDiscAccent,
    waveAccent = DarkWaveAccent,
    shadowLight = DarkShadowTopLeft,
    shadowDark = DarkShadowBottomRight,
    borderSubtle = DarkBorderSubtle,
    dialogSurface = DarkDialogSurface,
  )
