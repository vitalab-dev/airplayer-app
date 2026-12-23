package dev.vitalab.airplayer.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vitalab.airplayer.R
import dev.vitalab.airplayer.ui.theme.AirTheme

@Composable
fun LevitatingVinylDisc(
  albumArt: ImageBitmap?,
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
  maxDiscSize: Dp = 280.dp,
) {
  val colors = AirTheme.colors
  val isDark = colors.isDark

  var discRotationDeg by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(isPlaying) {
    if (!isPlaying) return@LaunchedEffect
    var lastFrameNanos = 0L
    while (true) {
      withFrameNanos { frameNanos ->
        if (lastFrameNanos != 0L) {
          val dt = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
          discRotationDeg = (discRotationDeg + dt * 24f) % 360f
        }
        lastFrameNanos = frameNanos
      }
    }
  }

  val vinylRingBrush =
    remember(isDark) {
      if (isDark) {
        Brush.sweepGradient(
          listOf(
            Color(0xFF564B8C),
            Color(0xFF42527A),
            Color(0xFF64589C),
            Color(0xFF3C4B72),
            Color(0xFF564B8C),
          )
        )
      } else {
        Brush.sweepGradient(
          listOf(
            Color(0xFF9E8CEB),
            Color(0xFF7B93CA),
            Color(0xFFB6A8F0),
            Color(0xFF6F86BF),
            Color(0xFF9E8CEB),
          )
        )
      }
    }

  val staticSheenBrush =
    remember(isDark) {
      val hi = if (isDark) 0.14f else 0.26f
      val mid = if (isDark) 0.05f else 0.09f
      Brush.linearGradient(
        0.0f to Color.White.copy(alpha = hi),
        0.35f to Color.Transparent,
        0.65f to Color.White.copy(alpha = mid),
        1.0f to Color.Transparent,
      )
    }

  val centerLabelBrush =
    remember(isDark) {
      if (isDark) {
        Brush.radialGradient(listOf(Color(0xFF7B57B8), Color(0xFF463578)))
      } else {
        Brush.radialGradient(listOf(Color(0xFFF072B6), Color(0xFF7C5CE6)))
      }
    }

  val grooveColor =
    remember(isDark) {
      if (isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.18f)
    }
  val bezelColor = if (isDark) Color(0xFFE1E6F2) else Color.White

  BoxWithConstraints(
    modifier = modifier.testTag("levitating_vinyl_disc"),
    contentAlignment = Alignment.Center,
  ) {
    val maxContainer = minOf(maxWidth, maxHeight)
    val discDp = (maxContainer - 16.dp).coerceIn(132.dp, maxDiscSize)
    val innerBezelDp = discDp * 0.56f

    Box(
      modifier = Modifier.size(discDp),
      contentAlignment = Alignment.Center,
    ) {
      // 1. Rotating Vinyl Outer Ring + Inner White Bezel + Cover Art / Center Label
      Box(
        modifier =
          Modifier
            .size(discDp)
            .graphicsLayer { rotationZ = discRotationDeg }
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        // Metallic lavender-to-steel-blue outer ring with subtle concentric grooves
        Canvas(modifier = Modifier.fillMaxSize()) {
          val radius = size.minDimension * 0.5f
          drawCircle(
            brush = vinylRingBrush,
            radius = radius,
          )
          val grooveFractions = floatArrayOf(0.92f, 0.85f, 0.78f, 0.71f, 0.64f)
          val grooveWidth = 0.85.dp.toPx()
          for (f in grooveFractions) {
            drawCircle(
              color = grooveColor,
              radius = radius * f,
              style = Stroke(width = grooveWidth),
            )
          }
        }

        // Crisp white inner bezel + embedded artwork OR clean vinyl center label
        Box(
          modifier =
            Modifier
              .size(innerBezelDp)
              .clip(CircleShape)
              .background(bezelColor)
              .padding(4.dp)
              .clip(CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          if (albumArt != null) {
            Image(
              bitmap = albumArt,
              contentDescription = stringResource(R.string.cd_album_art),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
            // Subtle spindle center ring over cover art
            Box(
              modifier =
                Modifier
                  .size(16.dp)
                  .clip(CircleShape)
                  .background(bezelColor.copy(alpha = 0.92f))
                  .border(1.dp, colors.textSecondary.copy(alpha = 0.25f), CircleShape),
            )
          } else {
            Box(
              modifier =
                Modifier
                  .fillMaxSize()
                  .background(centerLabelBrush, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier =
                  Modifier
                    .fillMaxSize(0.68f)
                    .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
              )
              Box(
                modifier =
                  Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(bezelColor)
                    .border(2.dp, colors.surfaceCard, CircleShape),
              )
            }
          }
        }
      }

      // 2. Static diagonal light sheen (never rotates with the disc)
      Box(
        modifier =
          Modifier
            .size(discDp)
            .clip(CircleShape)
            .background(staticSheenBrush),
      )
    }
  }
}

@Composable
fun MiniDiscThumbnail(
  albumArt: ImageBitmap?,
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = AirTheme.colors
  var rotationDeg by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(isPlaying) {
    if (!isPlaying) return@LaunchedEffect
    var lastNanos = 0L
    while (true) {
      withFrameNanos { nanos ->
        if (lastNanos != 0L) {
          val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
          rotationDeg = (rotationDeg + dt * 36f) % 360f
        }
        lastNanos = nanos
      }
    }
  }

  val fallbackBrush =
    remember(colors.isDark) {
      if (colors.isDark) {
        Brush.linearGradient(listOf(Color(0xFF6B53BA), Color(0xFF475782)))
      } else {
        Brush.linearGradient(listOf(Color(0xFF9E8CEB), Color(0xFFF072B6)))
      }
    }

  Box(
    modifier =
      modifier
        .aspectRatio(1f)
        .graphicsLayer { rotationZ = rotationDeg }
        .clip(CircleShape)
        .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    if (albumArt != null) {
      Image(
        bitmap = albumArt,
        contentDescription = stringResource(R.string.cd_album_art),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().clip(CircleShape),
      )
    } else {
      Box(
        modifier = Modifier.fillMaxSize().background(fallbackBrush, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier
              .size(10.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.9f)),
        )
      }
    }
  }
}
