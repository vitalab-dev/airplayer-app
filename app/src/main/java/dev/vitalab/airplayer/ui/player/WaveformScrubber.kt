package dev.vitalab.airplayer.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.vitalab.airplayer.ui.theme.AirTheme
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun WaveformScrubber(
  trackKey: Long?,
  positionMs: Long,
  durationMs: Long,
  enabled: Boolean,
  onSeek: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = AirTheme.colors
  var isDragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(0f) }

  val safeDuration = durationMs.coerceAtLeast(1L)
  val liveFraction =
    if (durationMs > 0L) (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f) else 0f
  val displayFraction = if (isDragging) dragFraction else liveFraction
  val displayPositionMs =
    if (isDragging && durationMs > 0L) (dragFraction * durationMs).toLong() else positionMs

  val barAmplitudes =
    remember(trackKey) {
      val seed = (trackKey ?: 42L).toInt()
      FloatArray(BAR_COUNT) { idx ->
        val p = idx.toFloat() / BAR_COUNT
        val wave1 = abs(sin((idx * 0.43f) + (seed % 17) * 0.37f))
        val wave2 = abs(sin((idx * 0.89f) + (seed % 31) * 0.21f))
        val envelope = 0.55f + 0.45f * sin(p * Math.PI).toFloat()
        (0.24f + (wave1 * 0.46f + wave2 * 0.30f) * envelope).coerceIn(0.20f, 1f)
      }
    }

  val playedBrush =
    remember(colors.isDark) {
      val start = if (colors.isDark) Color(0xFF7D63DB) else Color(0xFF7C5CE6)
      val end = if (colors.isDark) Color(0xFFCA609A) else Color(0xFFF072B6)
      Brush.horizontalGradient(listOf(start, end))
    }

  val unplayedColor =
    remember(colors.textSecondary, colors.isDark) {
      colors.textSecondary.copy(alpha = if (colors.isDark) 0.28f else 0.26f)
    }

  Column(modifier = modifier.fillMaxWidth()) {
    Canvas(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(44.dp)
          .pointerInput(enabled, durationMs) {
            if (!enabled || durationMs <= 0L) return@pointerInput
            detectTapGestures { offset ->
              val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
              onSeek((frac * durationMs).toLong())
            }
          }
          .pointerInput(enabled, durationMs) {
            if (!enabled || durationMs <= 0L) return@pointerInput
            detectHorizontalDragGestures(
              onDragStart = { offset ->
                isDragging = true
                dragFraction =
                  (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
              },
              onHorizontalDrag = { change, _ ->
                change.consume()
                dragFraction =
                  (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
              },
              onDragEnd = {
                val target = (dragFraction * durationMs).toLong()
                isDragging = false
                onSeek(target)
              },
              onDragCancel = {
                isDragging = false
              },
            )
          }
          .testTag("waveform_scrubber"),
    ) {
      val count = barAmplitudes.size
      val gap = 3.dp.toPx()
      val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2.dp.toPx())
      val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
      val maxBarHeight = size.height * 0.88f
      val minBarHeight = 6.dp.toPx()
      val activeX = size.width * displayFraction

      for (i in 0 until count) {
        val left = i * (barWidth + gap)
        val center = left + barWidth * 0.5f
        val barH = (minBarHeight + (maxBarHeight - minBarHeight) * barAmplitudes[i])
        val top = (size.height - barH) * 0.5f

        if (center <= activeX && displayFraction > 0.002f) {
          drawRoundRect(
            brush = playedBrush,
            topLeft = Offset(left, top),
            size = Size(barWidth, barH),
            cornerRadius = corner,
          )
        } else {
          drawRoundRect(
            color = unplayedColor,
            topLeft = Offset(left, top),
            size = Size(barWidth, barH),
            cornerRadius = corner,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = formatTimeMs(displayPositionMs),
        style = MaterialTheme.typography.labelSmall,
        color = colors.textSecondary,
        modifier = Modifier.testTag("time_elapsed"),
      )
      Text(
        text = formatTimeMs(durationMs),
        style = MaterialTheme.typography.labelSmall,
        color = colors.textSecondary,
        modifier = Modifier.testTag("time_total"),
      )
    }
  }
}

fun formatTimeMs(ms: Long): String {
  val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
  val hours = totalSeconds / 3600L
  val minutes = (totalSeconds % 3600L) / 60L
  val seconds = totalSeconds % 60L
  return if (hours > 0L) {
    String.format("%d:%02d:%02d", hours, minutes, seconds)
  } else {
    String.format("%d:%02d", minutes, seconds)
  }
}

private const val BAR_COUNT = 44
