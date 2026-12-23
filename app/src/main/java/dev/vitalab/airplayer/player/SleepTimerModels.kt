package dev.vitalab.airplayer.player

import dev.vitalab.airplayer.data.prefs.RepeatModePreference

enum class SleepTimerOption(val durationMinutes: Int?) {
  OFF(null),
  MIN_15(15),
  MIN_30(30),
  MIN_45(45),
  MIN_60(60),
  END_OF_TRACK(null);

  companion object {
    fun fromName(name: String?): SleepTimerOption =
      entries.firstOrNull { it.name == name } ?: OFF
  }
}

data class SleepTimerState(
  val activeOption: SleepTimerOption = SleepTimerOption.OFF,
  val remainingSeconds: Long = 0L,
) {
  val isActive: Boolean
    get() = activeOption != SleepTimerOption.OFF
}

enum class RepeatShuffleMode {
  OFF,
  REPEAT_ALL,
  REPEAT_ONE,
  SHUFFLE;

  fun next(): RepeatShuffleMode =
    when (this) {
      OFF -> REPEAT_ALL
      REPEAT_ALL -> REPEAT_ONE
      REPEAT_ONE -> SHUFFLE
      SHUFFLE -> OFF
    }

  fun toRepeatModePreference(): RepeatModePreference =
    when (this) {
      OFF -> RepeatModePreference.OFF
      REPEAT_ALL -> RepeatModePreference.ALL
      REPEAT_ONE -> RepeatModePreference.ONE
      SHUFFLE -> RepeatModePreference.ALL
    }

  val isShuffleEnabled: Boolean
    get() = this == SHUFFLE

  companion object {
    fun fromPersisted(
      repeatMode: RepeatModePreference,
      shuffleEnabled: Boolean,
    ): RepeatShuffleMode =
      when {
        shuffleEnabled -> SHUFFLE
        repeatMode == RepeatModePreference.ONE -> REPEAT_ONE
        repeatMode == RepeatModePreference.ALL -> REPEAT_ALL
        else -> OFF
      }
  }
}
