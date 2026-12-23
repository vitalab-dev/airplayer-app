package dev.vitalab.airplayer.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import dev.vitalab.airplayer.data.db.FolderNodeEntity
import dev.vitalab.airplayer.ui.theme.AirTheme

enum class LibraryTab {
  ALL,
  FAVORITES,
  PLAYLISTS,
  FOLDERS,
}

data class FolderTreeRow(
  val folder: FolderNodeEntity,
  val depth: Int,
  val hasChildren: Boolean,
  val isExpanded: Boolean,
  val directTrackCount: Int,
  val recursiveTrackCount: Int,
)

@Immutable
data class LibraryPanelColors(
  val raisedBrush: Brush,
  val raisedSolid: Color,
  val recessedSolid: Color,
  val lightShadow: Color,
  val darkShadow: Color,
  val borderRaised: Color,
  val borderRecessed: Color,
  val badgeSurface: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val iconTint: Color,
  val pinkHeart: Color,
)

@Composable
fun rememberLibraryPanelColors(): LibraryPanelColors {
  val isDark = AirTheme.colors.isDark
  return remember(isDark) {
    if (isDark) {
      LibraryPanelColors(
        raisedBrush = Brush.linearGradient(listOf(Color(0xFF4C3A84), Color(0xFF3E2E70))),
        raisedSolid = Color(0xFF45347A),
        recessedSolid = Color(0xFF2A1E52),
        lightShadow = Color(0xFF8E74E8).copy(alpha = 0.35f),
        darkShadow = Color(0xFF1E1340).copy(alpha = 0.60f),
        borderRaised = Color(0xFF8E74E8).copy(alpha = 0.34f),
        borderRecessed = Color(0xFF8E74E8).copy(alpha = 0.52f),
        badgeSurface = Color(0xFF3A2B6B),
        textPrimary = Color.White,
        textSecondary = Color(0xFFEAE4FF).copy(alpha = 0.82f),
        iconTint = Color(0xFFEAE4FF),
        pinkHeart = Color(0xFFFF88CA),
      )
    } else {
      LibraryPanelColors(
        raisedBrush = Brush.linearGradient(listOf(Color(0xFF8B6EE8), Color(0xFF7A5CE0))),
        raisedSolid = Color(0xFF8365E4),
        recessedSolid = Color(0xFF5D40C2),
        lightShadow = Color(0xFF8E74E8).copy(alpha = 0.35f),
        darkShadow = Color(0xFF1E1340).copy(alpha = 0.60f),
        borderRaised = Color(0xFFB19BF5).copy(alpha = 0.48f),
        borderRecessed = Color(0xFFB19BF5).copy(alpha = 0.68f),
        badgeSurface = Color(0xFF6B4ED1),
        textPrimary = Color.White,
        textSecondary = Color(0xFFEAE4FF),
        iconTint = Color.White,
        pinkHeart = Color(0xFFFF88CA),
      )
    }
  }
}

fun matchesSearchQuery(
  query: String,
  vararg fields: String,
): Boolean {
  val trimmed = query.trim()
  if (trimmed.isEmpty()) return true
  val safeRegex =
    Regex(
      pattern = Regex.escape(trimmed),
      options = setOf(RegexOption.IGNORE_CASE),
    )
  return fields.any { field -> safeRegex.containsMatchIn(field) }
}
