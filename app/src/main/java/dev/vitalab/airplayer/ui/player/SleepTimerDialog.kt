package dev.vitalab.airplayer.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vitalab.airplayer.R
import dev.vitalab.airplayer.player.SleepTimerOption
import dev.vitalab.airplayer.player.SleepTimerState
import dev.vitalab.airplayer.ui.theme.AirTheme
import dev.vitalab.airplayer.ui.theme.neumorphicButton

@Composable
fun SleepTimerDialog(
  sleepTimerState: SleepTimerState,
  onSelectOption: (SleepTimerOption) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = AirTheme.colors

  val statusText =
    when (sleepTimerState.activeOption) {
      SleepTimerOption.OFF -> stringResource(R.string.sleep_timer_subtitle_off)
      SleepTimerOption.END_OF_TRACK -> stringResource(R.string.sleep_timer_subtitle_end_of_track)
      else ->
        stringResource(
          R.string.sleep_timer_subtitle_remaining,
          formatTimeMs(sleepTimerState.remainingSeconds * 1000L),
        )
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = colors.dialogSurface,
    titleContentColor = colors.textPrimary,
    textContentColor = colors.textSecondary,
    icon = {
      Icon(
        imageVector = ImageVector.vectorResource(R.drawable.ic_mat_bedtime),
        contentDescription = null,
        tint = colors.accent,
      )
    },
    title = {
      Text(
        text = stringResource(R.string.sleep_timer_title),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = statusText,
          style = MaterialTheme.typography.bodyMedium,
          color = if (sleepTimerState.isActive) colors.accent else colors.textSecondary,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          SleepTimerOptionButton(
            label = stringResource(R.string.sleep_timer_15_min),
            selected = sleepTimerState.activeOption == SleepTimerOption.MIN_15,
            testTag = "sleep_timer_15",
            onClick = {
              onSelectOption(SleepTimerOption.MIN_15)
              onDismiss()
            },
            modifier = Modifier.weight(1f),
          )
          SleepTimerOptionButton(
            label = stringResource(R.string.sleep_timer_30_min),
            selected = sleepTimerState.activeOption == SleepTimerOption.MIN_30,
            testTag = "sleep_timer_30",
            onClick = {
              onSelectOption(SleepTimerOption.MIN_30)
              onDismiss()
            },
            modifier = Modifier.weight(1f),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          SleepTimerOptionButton(
            label = stringResource(R.string.sleep_timer_45_min),
            selected = sleepTimerState.activeOption == SleepTimerOption.MIN_45,
            testTag = "sleep_timer_45",
            onClick = {
              onSelectOption(SleepTimerOption.MIN_45)
              onDismiss()
            },
            modifier = Modifier.weight(1f),
          )
          SleepTimerOptionButton(
            label = stringResource(R.string.sleep_timer_60_min),
            selected = sleepTimerState.activeOption == SleepTimerOption.MIN_60,
            testTag = "sleep_timer_60",
            onClick = {
              onSelectOption(SleepTimerOption.MIN_60)
              onDismiss()
            },
            modifier = Modifier.weight(1f),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          SleepTimerOptionButton(
            label = stringResource(R.string.sleep_timer_end_of_track),
            selected = sleepTimerState.activeOption == SleepTimerOption.END_OF_TRACK,
            testTag = "sleep_timer_end_track",
            onClick = {
              onSelectOption(SleepTimerOption.END_OF_TRACK)
              onDismiss()
            },
            modifier = Modifier.weight(1f),
          )
          SleepTimerOptionButton(
            label = stringResource(R.string.sleep_timer_off),
            selected = sleepTimerState.activeOption == SleepTimerOption.OFF,
            testTag = "sleep_timer_off",
            onClick = {
              onSelectOption(SleepTimerOption.OFF)
              onDismiss()
            },
            modifier = Modifier.weight(1f),
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("sleep_timer_close_button"),
      ) {
        Text(
          text = stringResource(R.string.dialog_close),
          color = colors.accent,
          style = MaterialTheme.typography.labelLarge,
        )
      }
    },
  )
}

@Composable
private fun SleepTimerOptionButton(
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
        .height(48.dp)
        .neumorphicButton(
          isPressed = selected,
          shape = RoundedCornerShape(16.dp),
          elevation = 2.5.dp,
          blurRadius = 5.5.dp,
          containerColor = colors.dialogSurface,
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = if (selected) colors.accent else colors.textPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}
