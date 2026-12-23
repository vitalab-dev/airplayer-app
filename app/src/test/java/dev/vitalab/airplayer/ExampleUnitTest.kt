package dev.vitalab.airplayer

import dev.vitalab.airplayer.player.RepeatShuffleMode
import dev.vitalab.airplayer.player.SleepTimerOption
import dev.vitalab.airplayer.ui.player.formatTimeMs
import dev.vitalab.airplayer.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun themeModeRoundTrip() {
    assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("LIGHT"))
    assertEquals(ThemeMode.DARK, ThemeMode.fromKey("DARK"))
    assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("SYSTEM"))
    assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(null))
  }

  @Test
  fun repeatShuffleCyclesCleanly() {
    assertEquals(RepeatShuffleMode.REPEAT_ALL, RepeatShuffleMode.OFF.next())
    assertEquals(RepeatShuffleMode.REPEAT_ONE, RepeatShuffleMode.REPEAT_ALL.next())
    assertEquals(RepeatShuffleMode.SHUFFLE, RepeatShuffleMode.REPEAT_ONE.next())
    assertEquals(RepeatShuffleMode.OFF, RepeatShuffleMode.SHUFFLE.next())
  }

  @Test
  fun repeatAndShufflePersistenceRoundTrip() {
    for (mode in RepeatShuffleMode.entries) {
      val restored =
        RepeatShuffleMode.fromPersisted(
          repeatMode = mode.toRepeatModePreference(),
          shuffleEnabled = mode.isShuffleEnabled,
        )
      assertEquals(mode, restored)
    }
    assertEquals(
      dev.vitalab.airplayer.data.prefs.RepeatModePreference.OFF,
      dev.vitalab.airplayer.data.prefs.RepeatModePreference.fromCode(99),
    )
    assertEquals(
      dev.vitalab.airplayer.data.prefs.RepeatModePreference.ONE,
      dev.vitalab.airplayer.data.prefs.RepeatModePreference.fromKey("ONE"),
    )
  }

  @Test
  fun sleepTimerAndTimeFormatting() {
    assertEquals(SleepTimerOption.MIN_30, SleepTimerOption.fromName("MIN_30"))
    assertEquals(SleepTimerOption.OFF, SleepTimerOption.fromName("INVALID"))
    assertEquals("0:00", formatTimeMs(0L))
    assertEquals("3:45", formatTimeMs(225_000L))
    assertEquals("1:02:05", formatTimeMs(3_725_000L))
  }

  @Test
  fun librarySearchMatchesCaseInsensitiveAndSpecialChars() {
    assertEquals(
      true,
      dev.vitalab.airplayer.ui.library.matchesSearchQuery("музыка", "Моя Музыка", "Исполнитель"),
    )
    assertEquals(
      true,
      dev.vitalab.airplayer.ui.library.matchesSearchQuery("[remix]", "Track [Remix]", "Artist"),
    )
    assertEquals(
      false,
      dev.vitalab.airplayer.ui.library.matchesSearchQuery("rock", "Классика", "Бетховен"),
    )
    assertEquals(
      true,
      dev.vitalab.airplayer.ui.library.matchesSearchQuery("   ", "Any", "Any"),
    )
  }

  @Test
  fun equalizerMappingAndDbFormatting() {
    assertEquals("0 dB", dev.vitalab.airplayer.ui.player.formatBandDb(0))
    assertEquals("+3 dB", dev.vitalab.airplayer.ui.player.formatBandDb(3))
    assertEquals("-12 dB", dev.vitalab.airplayer.ui.player.formatBandDb(-12))

    assertEquals(
      0,
      dev.vitalab.airplayer.player.AudioEffectsManager.mapLogicalMbToHardware(0, -1500, 1500),
    )
    assertEquals(
      1500,
      dev.vitalab.airplayer.player.AudioEffectsManager.mapLogicalMbToHardware(1200, -1500, 1500),
    )
    assertEquals(
      -1500,
      dev.vitalab.airplayer.player.AudioEffectsManager.mapLogicalMbToHardware(-1200, -1500, 1500),
    )
    assertEquals(
      500,
      dev.vitalab.airplayer.player.AudioEffectsManager.mapLogicalMbToHardware(600, -1000, 1000),
    )
  }

  @Test
  fun safAudioDetectionRecognizesMimeAndExtensions() {
    assertEquals(true, dev.vitalab.airplayer.player.MediaLibraryScanner.isAudioFile("audio/mpeg", "track.bin"))
    assertEquals(true, dev.vitalab.airplayer.player.MediaLibraryScanner.isAudioFile("application/ogg", "song.dat"))
    assertEquals(true, dev.vitalab.airplayer.player.MediaLibraryScanner.isAudioFile("application/octet-stream", "Live.FLAC"))
    assertEquals(true, dev.vitalab.airplayer.player.MediaLibraryScanner.isAudioFile(null, "mix.opus"))
    assertEquals(true, dev.vitalab.airplayer.player.MediaLibraryScanner.isAudioFile("", "lossless.alac"))
    assertEquals(false, dev.vitalab.airplayer.player.MediaLibraryScanner.isAudioFile("image/jpeg", "cover.jpg"))
    assertEquals(false, dev.vitalab.airplayer.player.MediaLibraryScanner.isAudioFile(null, "readme.txt"))
  }

  @Test
  fun widgetSizeTierSelectionCoversAllHeights() {
    assertEquals(
      dev.vitalab.airplayer.widget.WidgetSizeTier.COMPACT_4X1,
      dev.vitalab.airplayer.widget.AirPlayerWidgetProvider.resolveWidgetTier(48),
    )
    assertEquals(
      dev.vitalab.airplayer.widget.WidgetSizeTier.COMPACT_4X1,
      dev.vitalab.airplayer.widget.AirPlayerWidgetProvider.resolveWidgetTier(99),
    )
    assertEquals(
      dev.vitalab.airplayer.widget.WidgetSizeTier.MEDIUM_4X2,
      dev.vitalab.airplayer.widget.AirPlayerWidgetProvider.resolveWidgetTier(100),
    )
    assertEquals(
      dev.vitalab.airplayer.widget.WidgetSizeTier.MEDIUM_4X2,
      dev.vitalab.airplayer.widget.AirPlayerWidgetProvider.resolveWidgetTier(169),
    )
    assertEquals(
      dev.vitalab.airplayer.widget.WidgetSizeTier.LARGE_4X3,
      dev.vitalab.airplayer.widget.AirPlayerWidgetProvider.resolveWidgetTier(170),
    )
    assertEquals(
      dev.vitalab.airplayer.widget.WidgetSizeTier.LARGE_4X3,
      dev.vitalab.airplayer.widget.AirPlayerWidgetProvider.resolveWidgetTier(250),
    )
  }
}
