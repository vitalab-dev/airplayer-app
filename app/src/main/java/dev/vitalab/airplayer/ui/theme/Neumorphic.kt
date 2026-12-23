package dev.vitalab.airplayer.ui.theme

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Reusable raised neomorphic surface with clean, tight dual shadows (top-left light, bottom-right
 * cool dark) and a crisp 1.dp border. Placed BEFORE clip/background/clickable.
 */
@Composable
fun Modifier.neumorphicSurface(
  shape: Shape = RoundedCornerShape(22.dp),
  elevation: Dp = 3.dp,
  blurRadius: Dp = 6.dp,
  containerColor: Color = AirTheme.colors.surfaceCard,
  lightShadowColor: Color = AirTheme.colors.shadowLight,
  darkShadowColor: Color = AirTheme.colors.shadowDark,
  borderColor: Color = AirTheme.colors.borderSubtle,
  borderWidth: Dp = 1.dp,
): Modifier {
  val density = LocalDensity.current
  val offsetPx = with(density) { elevation.toPx() }
  val blurPx = with(density) { blurRadius.toPx().coerceAtLeast(1f) }
  val lightArgb = lightShadowColor.toArgb()
  val darkArgb = darkShadowColor.toArgb()

  val lightPaint =
    remember(lightArgb, blurPx) {
      Paint().apply {
        isAntiAlias = true
        color = lightArgb
        style = Paint.Style.FILL
        maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
      }
    }
  val darkPaint =
    remember(darkArgb, blurPx) {
      Paint().apply {
        isAntiAlias = true
        color = darkArgb
        style = Paint.Style.FILL
        maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
      }
    }
  val outlinePath = remember { Path() }

  return this
    .drawBehind {
      val outline = shape.createOutline(size, layoutDirection, this)
      drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        when (outline) {
          is Outline.Rectangle -> {
            val r = outline.rect
            native.drawRect(
              r.left - offsetPx,
              r.top - offsetPx,
              r.right - offsetPx,
              r.bottom - offsetPx,
              lightPaint,
            )
            native.drawRect(
              r.left + offsetPx,
              r.top + offsetPx,
              r.right + offsetPx,
              r.bottom + offsetPx,
              darkPaint,
            )
          }
          is Outline.Rounded -> {
            val rr = outline.roundRect
            val rx = rr.topLeftCornerRadius.x
            val ry = rr.topLeftCornerRadius.y
            native.drawRoundRect(
              rr.left - offsetPx,
              rr.top - offsetPx,
              rr.right - offsetPx,
              rr.bottom - offsetPx,
              rx,
              ry,
              lightPaint,
            )
            native.drawRoundRect(
              rr.left + offsetPx,
              rr.top + offsetPx,
              rr.right + offsetPx,
              rr.bottom + offsetPx,
              rx,
              ry,
              darkPaint,
            )
          }
          is Outline.Generic -> {
            outlinePath.reset()
            outlinePath.addPath(outline.path)
            val androidPath = outlinePath.asAndroidPath()
            native.save()
            native.translate(-offsetPx, -offsetPx)
            native.drawPath(androidPath, lightPaint)
            native.restore()
            native.save()
            native.translate(offsetPx, offsetPx)
            native.drawPath(androidPath, darkPaint)
            native.restore()
          }
        }
      }
    }
    .clip(shape)
    .background(color = containerColor, shape = shape)
    .border(width = borderWidth, color = borderColor, shape = shape)
}

/**
 * True 3D voluminous neomorphic button modifier.
 * - When [isPressed] is false: renders tight dual drop shadows, a top-left-to-bottom-right
 *   surface gradient, and a crisp 1.dp inner top-left specular highlight arc.
 * - When [isPressed] is true: inverts the diagonal gradient (darker top-left, slightly lighter
 *   bottom-right) and draws inner recessed shadows inside the clipped shape.
 * Keep clickable(...) AFTER this modifier so Material ripples respect [shape].
 */
@Composable
fun Modifier.neumorphicButton(
  isPressed: Boolean,
  shape: Shape = RoundedCornerShape(18.dp),
  elevation: Dp = 2.5.dp,
  blurRadius: Dp = 5.5.dp,
  containerColor: Color = AirTheme.colors.surfaceCard,
  pressedContainerColor: Color = AirTheme.colors.surfaceRecessed,
  accentGradient: Brush? = null,
  lightShadowColor: Color = AirTheme.colors.shadowLight,
  darkShadowColor: Color = AirTheme.colors.shadowDark,
  borderColor: Color = AirTheme.colors.borderSubtle,
  borderWidth: Dp = 1.dp,
): Modifier {
  val isDark = AirTheme.colors.isDark
  val density = LocalDensity.current
  val offsetPx = with(density) { elevation.toPx() }
  val blurPx = with(density) { blurRadius.toPx().coerceAtLeast(1f) }
  val innerStrokePx = with(density) { (elevation * 1.4f).toPx().coerceAtLeast(3f) }
  val specularStrokePx = with(density) { 2.dp.toPx() }
  val lightArgb = lightShadowColor.toArgb()
  val darkArgb = darkShadowColor.toArgb()

  val outerLightPaint =
    remember(lightArgb, blurPx) {
      Paint().apply {
        isAntiAlias = true
        color = lightArgb
        style = Paint.Style.FILL
        maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
      }
    }
  val outerDarkPaint =
    remember(darkArgb, blurPx) {
      Paint().apply {
        isAntiAlias = true
        color = darkArgb
        style = Paint.Style.FILL
        maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
      }
    }
  val innerDarkPaint =
    remember(darkArgb, blurPx, innerStrokePx) {
      Paint().apply {
        isAntiAlias = true
        color = darkArgb
        style = Paint.Style.STROKE
        strokeWidth = innerStrokePx
        maskFilter = BlurMaskFilter((blurPx * 0.75f).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
      }
    }
  val innerLightPaint =
    remember(lightArgb, blurPx, innerStrokePx) {
      Paint().apply {
        isAntiAlias = true
        color = lightArgb
        style = Paint.Style.STROKE
        strokeWidth = innerStrokePx
        maskFilter = BlurMaskFilter((blurPx * 0.75f).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
      }
    }

  val raisedSurfaceBrush =
    remember(accentGradient, containerColor, isDark) {
      accentGradient
        ?: Brush.linearGradient(
          colors =
            listOf(
              lerp(containerColor, Color.White, if (isDark) 0.08f else 0.40f),
              lerp(containerColor, Color.Black, if (isDark) 0.22f else 0.06f),
            ),
        )
    }

  val recessedSurfaceBrush =
    remember(pressedContainerColor, isDark) {
      Brush.linearGradient(
        colors =
          listOf(
            lerp(pressedContainerColor, Color.Black, if (isDark) 0.28f else 0.11f),
            lerp(pressedContainerColor, Color.White, if (isDark) 0.05f else 0.24f),
          ),
      )
    }

  val raisedSpecularBrush =
    remember(isDark) {
      Brush.linearGradient(
        0.0f to Color.White.copy(alpha = if (isDark) 0.22f else 0.68f),
        0.52f to Color.Transparent,
        1.0f to Color.Transparent,
      )
    }

  val recessedCatchlightBrush =
    remember(isDark, lightShadowColor) {
      Brush.linearGradient(
        0.0f to Color.Transparent,
        0.55f to Color.Transparent,
        1.0f to lightShadowColor.copy(alpha = if (isDark) 0.30f else 0.55f),
      )
    }

  val specularStroke = remember(specularStrokePx) { Stroke(width = specularStrokePx) }
  val clipPath = remember { Path() }

  val base =
    if (!isPressed) {
      this.drawBehind {
        val outline = shape.createOutline(size, layoutDirection, this)
        drawIntoCanvas { canvas ->
          val native = canvas.nativeCanvas
          when (outline) {
            is Outline.Rectangle -> {
              val r = outline.rect
              native.drawRect(
                r.left - offsetPx,
                r.top - offsetPx,
                r.right - offsetPx,
                r.bottom - offsetPx,
                outerLightPaint,
              )
              native.drawRect(
                r.left + offsetPx,
                r.top + offsetPx,
                r.right + offsetPx,
                r.bottom + offsetPx,
                outerDarkPaint,
              )
            }
            is Outline.Rounded -> {
              val rr = outline.roundRect
              val rx = rr.topLeftCornerRadius.x
              val ry = rr.topLeftCornerRadius.y
              native.drawRoundRect(
                rr.left - offsetPx,
                rr.top - offsetPx,
                rr.right - offsetPx,
                rr.bottom - offsetPx,
                rx,
                ry,
                outerLightPaint,
              )
              native.drawRoundRect(
                rr.left + offsetPx,
                rr.top + offsetPx,
                rr.right + offsetPx,
                rr.bottom + offsetPx,
                rx,
                ry,
                outerDarkPaint,
              )
            }
            is Outline.Generic -> {
              clipPath.reset()
              clipPath.addPath(outline.path)
              val androidPath = clipPath.asAndroidPath()
              native.save()
              native.translate(-offsetPx, -offsetPx)
              native.drawPath(androidPath, outerLightPaint)
              native.restore()
              native.save()
              native.translate(offsetPx, offsetPx)
              native.drawPath(androidPath, outerDarkPaint)
              native.restore()
            }
          }
        }
      }
    } else {
      this
    }

  val surfaceBrush = if (isPressed) recessedSurfaceBrush else raisedSurfaceBrush
  val bgModifier = base.clip(shape).background(brush = surfaceBrush, shape = shape)

  val innerDepthModifier =
    if (isPressed) {
      bgModifier.drawWithContent {
        drawContent()
        val outline = shape.createOutline(size, layoutDirection, this)
        drawIntoCanvas { canvas ->
          val native = canvas.nativeCanvas
          clipPath.reset()
          when (outline) {
            is Outline.Rectangle -> clipPath.addRect(outline.rect)
            is Outline.Rounded -> clipPath.addRoundRect(outline.roundRect)
            is Outline.Generic -> clipPath.addPath(outline.path)
          }
          native.save()
          native.clipPath(clipPath.asAndroidPath())
          when (outline) {
            is Outline.Rectangle -> {
              val r = outline.rect
              native.drawRect(
                r.left + offsetPx * 0.65f,
                r.top + offsetPx * 0.65f,
                r.right + offsetPx * 0.65f,
                r.bottom + offsetPx * 0.65f,
                innerDarkPaint,
              )
              native.drawRect(
                r.left - offsetPx * 0.65f,
                r.top - offsetPx * 0.65f,
                r.right - offsetPx * 0.65f,
                r.bottom - offsetPx * 0.65f,
                innerLightPaint,
              )
            }
            is Outline.Rounded -> {
              val rr = outline.roundRect
              val rx = rr.topLeftCornerRadius.x
              val ry = rr.topLeftCornerRadius.y
              native.drawRoundRect(
                rr.left + offsetPx * 0.65f,
                rr.top + offsetPx * 0.65f,
                rr.right + offsetPx * 0.65f,
                rr.bottom + offsetPx * 0.65f,
                rx,
                ry,
                innerDarkPaint,
              )
              native.drawRoundRect(
                rr.left - offsetPx * 0.65f,
                rr.top - offsetPx * 0.65f,
                rr.right - offsetPx * 0.65f,
                rr.bottom - offsetPx * 0.65f,
                rx,
                ry,
                innerLightPaint,
              )
            }
            is Outline.Generic -> {
              val androidPath = clipPath.asAndroidPath()
              native.save()
              native.translate(offsetPx * 0.65f, offsetPx * 0.65f)
              native.drawPath(androidPath, innerDarkPaint)
              native.restore()
              native.save()
              native.translate(-offsetPx * 0.65f, -offsetPx * 0.65f)
              native.drawPath(androidPath, innerLightPaint)
              native.restore()
            }
          }
          native.restore()
        }
        drawOutline(
          outline = outline,
          brush = recessedCatchlightBrush,
          style = specularStroke,
        )
      }
    } else {
      bgModifier.drawWithContent {
        drawContent()
        val outline = shape.createOutline(size, layoutDirection, this)
        drawOutline(
          outline = outline,
          brush = raisedSpecularBrush,
          style = specularStroke,
        )
      }
    }

  return innerDepthModifier.border(width = borderWidth, color = borderColor, shape = shape)
}
