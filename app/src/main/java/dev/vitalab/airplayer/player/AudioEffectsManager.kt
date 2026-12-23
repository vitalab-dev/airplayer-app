package dev.vitalab.airplayer.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioEffectsState(
  val audioSessionId: Int = 0,
  val isAttached: Boolean = false,
  val bassEnabled: Boolean = false,
  val bassPlusEnabled: Boolean = false,
  val bandCount: Int = 5,
  val minBandLevelMb: Int = -1500,
  val maxBandLevelMb: Int = 1500,
  val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
  val centerFreqLabels: List<String> = DEFAULT_FREQ_LABELS,
) {
  companion object {
    val DEFAULT_FREQ_LABELS = listOf("60 Гц", "230 Гц", "910 Гц", "3.6 кГц", "14 кГц")
  }
}

class AudioEffectsManager {
  private val lock = Any()

  private var currentSessionId: Int = 0
  private var bassBoost: BassBoost? = null
  private var loudnessEnhancer: LoudnessEnhancer? = null
  private var equalizer: Equalizer? = null

  private val _state = MutableStateFlow(AudioEffectsState())
  val state: StateFlow<AudioEffectsState> = _state.asStateFlow()

  fun bindToSession(audioSessionId: Int) {
    if (audioSessionId <= 0) return
    synchronized(lock) {
      if (currentSessionId == audioSessionId && equalizer != null) {
        return
      }
      releaseLocked()
      currentSessionId = audioSessionId

      val eq =
        runCatching { Equalizer(0, audioSessionId) }
          .getOrNull()
      val bass =
        runCatching { BassBoost(0, audioSessionId) }
          .getOrNull()
      val loudness =
        runCatching { LoudnessEnhancer(audioSessionId) }
          .getOrNull()

      equalizer = eq
      bassBoost = bass
      loudnessEnhancer = loudness

      val bandCount = eq?.numberOfBands?.toInt()?.coerceIn(1, 5) ?: 5
      val range = runCatching { eq?.bandLevelRange }.getOrNull()
      val minLevel = range?.getOrNull(0)?.toInt() ?: -1500
      val maxLevel = range?.getOrNull(1)?.toInt() ?: 1500
      val freqLabels =
        if (eq != null) {
          List(bandCount) { idx ->
            val mHz = runCatching { eq.getCenterFreq(idx.toShort()) }.getOrDefault(0)
            formatFreqHz(mHz / 1000)
          }
        } else {
          AudioEffectsState.DEFAULT_FREQ_LABELS
        }

      _state.value =
        _state.value.copy(
          audioSessionId = audioSessionId,
          isAttached = eq != null || bass != null || loudness != null,
          bandCount = bandCount,
          minBandLevelMb = minLevel,
          maxBandLevelMb = maxLevel,
          centerFreqLabels = freqLabels,
        )

      applyEffectsLocked()
    }
  }

  fun setBassEnabled(enabled: Boolean) {
    synchronized(lock) {
      _state.value = _state.value.copy(bassEnabled = enabled)
      applyBassLocked(enabled)
    }
  }

  fun setBassPlusEnabled(enabled: Boolean) {
    synchronized(lock) {
      _state.value = _state.value.copy(bassPlusEnabled = enabled)
      applyBassPlusLocked(enabled)
    }
  }

  fun setEqualizerBands(bands: List<Int>) {
    synchronized(lock) {
      val current = _state.value
      val clamped =
        List(5) { idx ->
          bands.getOrElse(idx) { 0 }.coerceIn(MIN_LOGICAL_MB, MAX_LOGICAL_MB)
        }
      _state.value = current.copy(bandLevelsMb = clamped)
      applyEqualizerLocked(clamped)
    }
  }

  fun applyPreferences(
    bassEnabled: Boolean,
    bassPlusEnabled: Boolean,
    eqBands: List<Int>,
  ) {
    synchronized(lock) {
      val current = _state.value
      val clamped =
        List(5) { idx ->
          eqBands.getOrElse(idx) { 0 }.coerceIn(MIN_LOGICAL_MB, MAX_LOGICAL_MB)
        }
      _state.value =
        current.copy(
          bassEnabled = bassEnabled,
          bassPlusEnabled = bassPlusEnabled,
          bandLevelsMb = clamped,
        )
      applyEffectsLocked()
    }
  }

  fun release() {
    synchronized(lock) {
      releaseLocked()
      currentSessionId = 0
      _state.value = _state.value.copy(audioSessionId = 0, isAttached = false)
    }
  }

  private fun applyEffectsLocked() {
    val snapshot = _state.value
    applyBassLocked(snapshot.bassEnabled)
    applyBassPlusLocked(snapshot.bassPlusEnabled)
    applyEqualizerLocked(snapshot.bandLevelsMb)
  }

  private fun applyBassLocked(enabled: Boolean) {
    val bass = bassBoost ?: return
    runCatching {
      if (bass.strengthSupported) {
        bass.setStrength(if (enabled) BASS_STRENGTH_MB else 0)
      }
      bass.enabled = enabled
    }
  }

  private fun applyBassPlusLocked(enabled: Boolean) {
    val loudness = loudnessEnhancer ?: return
    runCatching {
      loudness.setTargetGain(if (enabled) BASS_PLUS_GAIN_MB else 0)
      loudness.enabled = enabled
    }
  }

  private fun applyEqualizerLocked(bands: List<Int>) {
    val eq = equalizer ?: return
    runCatching {
      val count = eq.numberOfBands.toInt().coerceAtMost(bands.size)
      val range = eq.bandLevelRange
      val minLevel = range[0].toInt()
      val maxLevel = range[1].toInt()
      val hasActiveBand = bands.any { it != 0 }
      eq.enabled = hasActiveBand
      for (i in 0 until count) {
        val mapped = mapLogicalMbToHardware(bands[i], minLevel, maxLevel).toShort()
        eq.setBandLevel(i.toShort(), mapped)
      }
    }
  }

  private fun releaseLocked() {
    runCatching { bassBoost?.release() }
    runCatching { loudnessEnhancer?.release() }
    runCatching { equalizer?.release() }
    bassBoost = null
    loudnessEnhancer = null
    equalizer = null
  }

  private fun formatFreqHz(hz: Int): String {
    return when {
      hz <= 0 -> "—"
      hz >= 1000 -> {
        val khz = hz / 1000f
        if (khz % 1f == 0f) "${khz.toInt()} кГц"
        else String.format(java.util.Locale.US, "%.1f кГц", khz)
      }
      else -> "$hz Гц"
    }
  }

  companion object {
    const val MIN_LOGICAL_MB: Int = -1200
    const val MAX_LOGICAL_MB: Int = 1200
    private const val BASS_STRENGTH_MB: Short = 750
    private const val BASS_PLUS_GAIN_MB: Int = 650

    fun mapLogicalMbToHardware(logicalMb: Int, minLevelMb: Int, maxLevelMb: Int): Int {
      val clamped = logicalMb.coerceIn(MIN_LOGICAL_MB, MAX_LOGICAL_MB)
      if (clamped == 0) return 0
      val normalized = clamped / MAX_LOGICAL_MB.toFloat()
      val scaled =
        if (normalized > 0f) {
          (normalized * maxLevelMb).toInt()
        } else {
          (-normalized * minLevelMb).toInt()
        }
      return scaled.coerceIn(minLevelMb, maxLevelMb)
    }
  }
}
