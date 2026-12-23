package dev.vitalab.airplayer.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.vitalab.airplayer.ui.theme.ThemeMode
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.airDataStore: DataStore<Preferences> by preferencesDataStore(name = "airplayer_prefs")

enum class RepeatModePreference(val code: Int, val storageKey: String) {
  OFF(0, "OFF"),
  ALL(1, "ALL"),
  ONE(2, "ONE");

  companion object {
    fun fromCode(code: Int?): RepeatModePreference =
      entries.firstOrNull { it.code == code } ?: OFF

    fun fromKey(key: String?): RepeatModePreference =
      entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: OFF
  }
}

data class UserPreferences(
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val repeatMode: RepeatModePreference = RepeatModePreference.OFF,
  val shuffleEnabled: Boolean = false,
  val bassEnabled: Boolean = false,
  val bassPlusEnabled: Boolean = false,
  val eqPreset: String = DEFAULT_EQ_PRESET,
  val eqBands: List<Int> = DEFAULT_EQ_BANDS,
  val lastTrackId: Long? = null,
  val lastPositionMs: Long = 0L,
) {
  companion object {
    const val DEFAULT_EQ_PRESET = "Обычный"
    val DEFAULT_EQ_BANDS = listOf(0, 0, 0, 0, 0)
  }
}

class UserPreferencesRepository(context: Context) {
  private val dataStore = context.applicationContext.airDataStore

  val preferencesFlow: Flow<UserPreferences> =
    dataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(emptyPreferences())
        } else {
          throw exception
        }
      }
      .map { prefs ->
        val rawBands = prefs[KEY_EQ_BANDS]
        val parsedBands = parseEqBands(rawBands)
        val rawLastTrackId = prefs[KEY_LAST_TRACK_ID] ?: -1L
        val resolvedRepeatMode =
          if (prefs.contains(KEY_REPEAT_MODE_STATE)) {
            RepeatModePreference.fromCode(prefs[KEY_REPEAT_MODE_STATE])
          } else if (prefs[LEGACY_KEY_REPEAT_MODE] == true) {
            RepeatModePreference.ALL
          } else {
            RepeatModePreference.OFF
          }
        UserPreferences(
          themeMode = ThemeMode.fromKey(prefs[KEY_THEME_MODE]),
          repeatMode = resolvedRepeatMode,
          shuffleEnabled = prefs[KEY_SHUFFLE_ENABLED] ?: false,
          bassEnabled = prefs[KEY_BASS_ENABLED] ?: false,
          bassPlusEnabled = prefs[KEY_BASS_PLUS_ENABLED] ?: false,
          eqPreset = prefs[KEY_EQ_PRESET] ?: UserPreferences.DEFAULT_EQ_PRESET,
          eqBands = parsedBands,
          lastTrackId = if (rawLastTrackId > 0L) rawLastTrackId else null,
          lastPositionMs = (prefs[KEY_LAST_POSITION_MS] ?: 0L).coerceAtLeast(0L),
        )
      }

  suspend fun setThemeMode(mode: ThemeMode) {
    dataStore.edit { prefs -> prefs[KEY_THEME_MODE] = mode.storageKey }
  }

  suspend fun setRepeatMode(mode: RepeatModePreference) {
    dataStore.edit { prefs ->
      prefs[KEY_REPEAT_MODE_STATE] = mode.code
      prefs.remove(LEGACY_KEY_REPEAT_MODE)
    }
  }

  suspend fun setShuffleEnabled(enabled: Boolean) {
    dataStore.edit { prefs -> prefs[KEY_SHUFFLE_ENABLED] = enabled }
  }

  suspend fun setRepeatAndShuffle(mode: RepeatModePreference, shuffleEnabled: Boolean) {
    dataStore.edit { prefs ->
      prefs[KEY_REPEAT_MODE_STATE] = mode.code
      prefs[KEY_SHUFFLE_ENABLED] = shuffleEnabled
      prefs.remove(LEGACY_KEY_REPEAT_MODE)
    }
  }

  suspend fun setBassEnabled(enabled: Boolean) {
    dataStore.edit { prefs -> prefs[KEY_BASS_ENABLED] = enabled }
  }

  suspend fun setBassPlusEnabled(enabled: Boolean) {
    dataStore.edit { prefs -> prefs[KEY_BASS_PLUS_ENABLED] = enabled }
  }

  suspend fun setEqPresetAndBands(preset: String, bands: List<Int>) {
    val normalized = normalizeBands(bands)
    dataStore.edit { prefs ->
      prefs[KEY_EQ_PRESET] = preset
      prefs[KEY_EQ_BANDS] = normalized.joinToString(",")
    }
  }

  suspend fun setEqBands(bands: List<Int>) {
    val normalized = normalizeBands(bands)
    dataStore.edit { prefs -> prefs[KEY_EQ_BANDS] = normalized.joinToString(",") }
  }

  suspend fun setPlaybackPosition(trackId: Long?, positionMs: Long) {
    dataStore.edit { prefs ->
      prefs[KEY_LAST_TRACK_ID] = trackId ?: -1L
      prefs[KEY_LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
    }
  }

  suspend fun restoreFromBackup(
    themeMode: ThemeMode,
    repeatMode: RepeatModePreference,
    shuffleEnabled: Boolean,
    bassEnabled: Boolean,
    bassPlusEnabled: Boolean,
    eqPreset: String,
    eqBands: List<Int>,
  ) {
    val normalized = normalizeBands(eqBands)
    dataStore.edit { prefs ->
      prefs[KEY_THEME_MODE] = themeMode.storageKey
      prefs[KEY_REPEAT_MODE_STATE] = repeatMode.code
      prefs[KEY_SHUFFLE_ENABLED] = shuffleEnabled
      prefs.remove(LEGACY_KEY_REPEAT_MODE)
      prefs[KEY_BASS_ENABLED] = bassEnabled
      prefs[KEY_BASS_PLUS_ENABLED] = bassPlusEnabled
      prefs[KEY_EQ_PRESET] = eqPreset.ifBlank { UserPreferences.DEFAULT_EQ_PRESET }
      prefs[KEY_EQ_BANDS] = normalized.joinToString(",")
    }
  }

  private fun parseEqBands(raw: String?): List<Int> {
    if (raw.isNullOrBlank()) return UserPreferences.DEFAULT_EQ_BANDS
    val parts = raw.split(',').mapNotNull { it.trim().toIntOrNull() }
    return if (parts.size == 5) parts else UserPreferences.DEFAULT_EQ_BANDS
  }

  private fun normalizeBands(bands: List<Int>): List<Int> {
    return List(5) { idx -> bands.getOrElse(idx) { 0 } }
  }

  private companion object {
    val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    val KEY_REPEAT_MODE_STATE = intPreferencesKey("repeat_mode_state")
    val LEGACY_KEY_REPEAT_MODE = booleanPreferencesKey("repeat_mode")
    val KEY_SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
    val KEY_BASS_ENABLED = booleanPreferencesKey("bass_enabled")
    val KEY_BASS_PLUS_ENABLED = booleanPreferencesKey("bass_plus_enabled")
    val KEY_EQ_PRESET = stringPreferencesKey("eq_preset")
    val KEY_EQ_BANDS = stringPreferencesKey("eq_bands")
    val KEY_LAST_TRACK_ID = longPreferencesKey("last_track_id")
    val KEY_LAST_POSITION_MS = longPreferencesKey("last_position_ms")
  }
}
