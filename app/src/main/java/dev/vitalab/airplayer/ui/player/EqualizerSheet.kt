package dev.vitalab.airplayer.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vitalab.airplayer.R
import dev.vitalab.airplayer.data.prefs.UserPreferences
import dev.vitalab.airplayer.player.AudioEffectsState
import dev.vitalab.airplayer.ui.theme.AirTheme
import dev.vitalab.airplayer.ui.theme.neumorphicButton
import dev.vitalab.airplayer.ui.theme.neumorphicSurface
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class EqPresetDefinition(
  val id: String,
  val titleRes: Int,
  val presetName: String,
  val bandsMb: List<Int>,
)

object EqPresets {
  const val CUSTOM_PRESET_NAME = "Пользовательский"
  const val RESET_PRESET_NAME = "Сброс"

  val all: List<EqPresetDefinition> =
    listOf(
      EqPresetDefinition("rock", R.string.eq_preset_rock, "Рок", listOf(500, 300, -100, 300, 500)),
      EqPresetDefinition("pop", R.string.eq_preset_pop, "Поп", listOf(-100, 300, 500, 200, -100)),
      EqPresetDefinition("jazz", R.string.eq_preset_jazz, "Джаз", listOf(300, 200, -100, 300, 400)),
      EqPresetDefinition(
        "classic",
        R.string.eq_preset_classic,
        "Классика",
        listOf(400, 300, -100, 200, 400),
      ),
      EqPresetDefinition(
        "electro",
        R.string.eq_preset_electro,
        "Электро",
        listOf(600, 400, 0, 200, 500),
      ),
      EqPresetDefinition("reset", R.string.eq_preset_reset, RESET_PRESET_NAME, listOf(0, 0, 0, 0, 0)),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerSheet(
  bassEnabled: Boolean,
  bassPlusEnabled: Boolean,
  activePreset: String,
  bandLevelsMb: List<Int>,
  freqLabels: List<String>,
  onToggleBass: () -> Unit,
  onToggleBassPlus: () -> Unit,
  onSelectPreset: (EqPresetDefinition) -> Unit,
  onBandLevelChange: (bandIndex: Int, newLevelMb: Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = AirTheme.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val labels =
    remember(freqLabels) {
      if (freqLabels.size == 5) freqLabels else AudioEffectsState.DEFAULT_FREQ_LABELS
    }
  val bandDbs =
    remember(bandLevelsMb) {
      List(5) { idx ->
        (bandLevelsMb.getOrElse(idx) { 0 } / 100f).roundToInt().coerceIn(-12, 12)
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.dialogSurface,
    contentColor = colors.textPrimary,
    dragHandle = null,
    shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .widthIn(max = 600.dp)
          .align(Alignment.CenterHorizontally)
          .verticalScroll(rememberScrollState())
          .windowInsetsPadding(WindowInsets.navigationBars)
          .padding(horizontal = 20.dp, vertical = 16.dp)
          .testTag("equalizer_sheet"),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Header row: icon + title "Эквалайзер" + close button (×)
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(40.dp)
                .neumorphicSurface(
                  shape = CircleShape,
                  elevation = 2.5.dp,
                  blurRadius = 5.dp,
                  containerColor = colors.dialogSurface,
                ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = ImageVector.vectorResource(R.drawable.ic_mat_graphic_eq),
              contentDescription = null,
              tint = colors.accent,
              modifier = Modifier.size(20.dp),
            )
          }
          Text(
            text = stringResource(R.string.eq_title),
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
          )
        }

        Box(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .size(48.dp)
              .neumorphicButton(
                isPressed = false,
                shape = CircleShape,
                elevation = 2.5.dp,
                blurRadius = 5.dp,
                containerColor = colors.dialogSurface,
              )
              .clickable(onClick = onDismiss)
              .testTag("eq_close_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.dialog_close),
            tint = colors.textSecondary,
            modifier = Modifier.size(22.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Independent Bass & Bass+ Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        EqTogglePillButton(
          label = stringResource(R.string.player_bass_label),
          active = bassEnabled,
          accentColor = colors.accent,
          testTag = "eq_bass_button",
          onClick = onToggleBass,
          modifier = Modifier.weight(1f),
        )
        EqTogglePillButton(
          label = stringResource(R.string.player_bass_plus_label),
          active = bassPlusEnabled,
          accentColor = colors.pinkAccent,
          testTag = "eq_bass_plus_button",
          onClick = onToggleBassPlus,
          modifier = Modifier.weight(1f),
        )
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Symmetric 3x2 Preset Grid
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val rows = remember { EqPresets.all.chunked(3) }
        rows.forEach { rowPresets ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            rowPresets.forEach { preset ->
              val isReset = preset.presetName == EqPresets.RESET_PRESET_NAME
              val isSelected = if (isReset) false else activePreset == preset.presetName

              EqPresetPillButton(
                label = stringResource(preset.titleRes),
                selected = isSelected,
                testTag = "eq_preset_${preset.id}",
                onClick = { onSelectPreset(preset) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      // 5 Custom Bipolar Center-Zero Vertical Sliders inside a subtle recessed panel
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .neumorphicSurface(
              shape = RoundedCornerShape(24.dp),
              elevation = 2.5.dp,
              blurRadius = 5.5.dp,
              containerColor = colors.surfaceCard,
            )
            .padding(horizontal = 8.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        for (bandIndex in 0 until 5) {
          val dbValue = bandDbs[bandIndex]
          val freqLabel = labels[bandIndex]
          BipolarVerticalEqBand(
            bandIndex = bandIndex,
            dbValue = dbValue,
            freqLabel = freqLabel,
            onDbChange = { newDb -> onBandLevelChange(bandIndex, newDb * 100) },
            modifier = Modifier.weight(1f),
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@Composable
private fun EqTogglePillButton(
  label: String,
  active: Boolean,
  accentColor: Color,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = AirTheme.colors
  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .height(48.dp)
        .neumorphicButton(
          isPressed = active,
          shape = RoundedCornerShape(50),
          elevation = 2.5.dp,
          blurRadius = 5.5.dp,
          containerColor = colors.dialogSurface,
          pressedContainerColor = colors.surfaceRecessed,
          borderColor = if (active) accentColor.copy(alpha = 0.55f) else colors.borderSubtle,
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(if (active) accentColor else colors.textSecondary.copy(alpha = 0.35f)),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
        color = if (active) accentColor else colors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun EqPresetPillButton(
  label: String,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = AirTheme.colors
  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .height(44.dp)
        .neumorphicButton(
          isPressed = selected,
          shape = RoundedCornerShape(16.dp),
          elevation = 2.5.dp,
          blurRadius = 5.5.dp,
          containerColor = colors.dialogSurface,
          pressedContainerColor = colors.surfaceRecessed,
          borderColor = if (selected) colors.accent.copy(alpha = 0.55f) else colors.borderSubtle,
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 6.dp)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = if (selected) colors.accent else colors.textPrimary,
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun BipolarVerticalEqBand(
  bandIndex: Int,
  dbValue: Int,
  freqLabel: String,
  onDbChange: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = AirTheme.colors
  val density = LocalDensity.current
  val currentOnDbChange by rememberUpdatedState(onDbChange)
  val formattedDb = remember(dbValue) { formatBandDb(dbValue) }

  val trackColor = colors.surfaceRecessed
  val trackBorderColor = colors.borderSubtle
  val zeroTickColor = colors.textSecondary.copy(alpha = 0.45f)
  val thumbFillColor = colors.surfaceElevated
  val thumbBorderColor =
    if (dbValue != 0) colors.accent.copy(alpha = 0.85f) else colors.textSecondary.copy(alpha = 0.4f)
  val thumbDotColor = if (dbValue > 0) colors.pinkAccent else if (dbValue < 0) colors.accent else colors.textSecondary

  // Bipolar center-zero brush: #7C5CE6 at center (0.5f), transitioning to #F072B6 at top & bottom extremes
  val bipolarBrush = remember {
    Brush.verticalGradient(
      0.0f to Color(0xFFF072B6),
      0.5f to Color(0xFF7C5CE6),
      1.0f to Color(0xFFF072B6),
    )
  }
  val thumbShadowBrush = remember(colors.isDark) {
    val shadow = if (colors.isDark) Color(0x8804060D) else Color(0x446E7D9C)
    Brush.radialGradient(listOf(shadow, Color.Transparent))
  }

  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = formattedDb,
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontFeatureSettings = "tnum",
        ),
      fontWeight = if (dbValue != 0) FontWeight.Bold else FontWeight.Medium,
      color = if (dbValue != 0) colors.accent else colors.textSecondary,
      maxLines = 1,
      softWrap = false,
      textAlign = TextAlign.Center,
    )

    Spacer(modifier = Modifier.height(8.dp))

    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(176.dp)
          .semantics { contentDescription = "$freqLabel: $formattedDb" }
          .pointerInput(bandIndex) {
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false)
              down.consume()
              val thumbRadiusPx = with(density) { 12.dp.toPx() }
              val usableHeight = (size.height - thumbRadiusPx * 2f).coerceAtLeast(1f)

              fun emitFromY(yPx: Float) {
                val fraction = ((yPx - thumbRadiusPx) / usableHeight).coerceIn(0f, 1f)
                val rawDb = ((1f - fraction * 2f) * 12f).roundToInt().coerceIn(-12, 12)
                currentOnDbChange(rawDb)
              }

              emitFromY(down.position.y)
              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                  change.consume()
                  break
                }
                change.consume()
                emitFromY(change.position.y)
              }
            }
          }
          .testTag("eq_slider_$bandIndex"),
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val thumbRadius = 11.5.dp.toPx()
        val topY = thumbRadius
        val bottomY = size.height - thumbRadius
        val centerY = (topY + bottomY) * 0.5f
        val halfSpan = (bottomY - topY) * 0.5f
        val trackWidth = 8.dp.toPx()
        val trackRadius = CornerRadius(trackWidth * 0.5f, trackWidth * 0.5f)
        val trackLeft = cx - trackWidth * 0.5f

        // 1. Neutral recessed track background
        drawRoundRect(
          color = trackColor,
          topLeft = Offset(trackLeft, topY),
          size = Size(trackWidth, bottomY - topY),
          cornerRadius = trackRadius,
        )
        drawRoundRect(
          color = trackBorderColor,
          topLeft = Offset(trackLeft, topY),
          size = Size(trackWidth, bottomY - topY),
          cornerRadius = trackRadius,
          style = Stroke(width = 1.dp.toPx()),
        )

        // 2. Center 0 dB reference tick mark
        val tickHalfWidth = trackWidth * 1.15f
        drawLine(
          color = zeroTickColor,
          start = Offset(cx - tickHalfWidth, centerY),
          end = Offset(cx + tickHalfWidth, centerY),
          strokeWidth = 1.5.dp.toPx(),
        )

        // 3. Bipolar fill ONLY when dbValue != 0 (0 dB renders NO colored fill bar)
        val normalized = (dbValue / 12f).coerceIn(-1f, 1f)
        val thumbY = centerY - normalized * halfSpan
        if (dbValue != 0) {
          val fillTop = minOf(centerY, thumbY)
          val fillHeight = abs(thumbY - centerY)
          if (fillHeight > 0.5f) {
            drawRoundRect(
              brush = bipolarBrush,
              topLeft = Offset(trackLeft, fillTop),
              size = Size(trackWidth, fillHeight),
              cornerRadius = trackRadius,
            )
          }
        }

        // 4. Thumb halo + crisp elevated circle + inner accent dot
        drawCircle(
          brush = thumbShadowBrush,
          radius = thumbRadius * 1.45f,
          center = Offset(cx, thumbY + 1.5.dp.toPx()),
        )
        drawCircle(
          color = thumbFillColor,
          radius = thumbRadius,
          center = Offset(cx, thumbY),
        )
        drawCircle(
          color = thumbBorderColor,
          radius = thumbRadius,
          center = Offset(cx, thumbY),
          style = Stroke(width = 1.5.dp.toPx()),
        )
        drawCircle(
          color = thumbDotColor,
          radius = 3.5.dp.toPx(),
          center = Offset(cx, thumbY),
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Text(
      text = freqLabel,
      style = MaterialTheme.typography.labelSmall,
      color = colors.textSecondary,
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}

fun formatBandDb(db: Int): String {
  return when {
    db > 0 -> "+$db dB"
    db < 0 -> "$db dB"
    else -> "0 dB"
  }
}
