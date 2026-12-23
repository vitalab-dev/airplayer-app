package dev.vitalab.airplayer.ui.theme

enum class ThemeMode(val storageKey: String) {
  LIGHT("LIGHT"),
  DARK("DARK"),
  SYSTEM("SYSTEM");

  companion object {
    fun fromKey(key: String?): ThemeMode =
      entries.firstOrNull { it.storageKey == key } ?: SYSTEM
  }
}
